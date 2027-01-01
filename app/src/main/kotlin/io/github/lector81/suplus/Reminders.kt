package io.github.lector81.suplus

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import io.github.lector81.suplus.core.Bill
import io.github.lector81.suplus.core.billReminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Przypomnienia o oplatach i przegladach. Raz dziennie po 8:00: otwarty panel pokazuje je sam, zamkniety wysyla powiadomienie Androida. */
object Reminders {
    const val HOUR = 8
    private const val CHANNEL = "terminy"

    /** Przypomnienia, ktorych jeszcze nie bylo; zapamietuje, ze dzisiejsze sa juz pokazane. */
    fun take(store: SettingsStore, now: LocalDateTime): List<Pair<Bill, String>> {
        val today = now.toLocalDate()
        if (now.hour < HOUR) return emptyList()
        val told = runCatching { LocalDate.parse(store.billsTold) }.getOrNull()?.takeIf { it <= today } ?: today.minusDays(1)
        if (told == today) return emptyList()
        store.billsTold = "$today"
        val s = store.value
        return (if (s.billsTab && s.billsRemind) billReminders(s.bills, s.billsBefore, told, today) else emptyList()) +
            if (s.checksTab && s.checksRemind) billReminders(s.checks, s.checksBefore, told, today, "Termin") else emptyList()
    }

    /** Nastepna pobudka. Android moze ja opoznic, gdy telefon spi. */
    fun schedule(context: Context, now: LocalDateTime = LocalDateTime.now()) {
        val at = now.toLocalDate().atTime(HOUR, 5).let { if (it > now) it else it.plusDays(1) }
        val intent = PendingIntent.getBroadcast(context, 0, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        runCatching { context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), intent) }
            .onFailure { Log.w("Suplus", "przypomnienia", it) }
    }

    fun allowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    @SuppressLint("NotificationPermission")
    fun show(context: Context, list: List<Pair<Bill, String>>) {
        val m = context.getSystemService(NotificationManager::class.java)
        m.createNotificationChannel(NotificationChannel(CHANNEL, "Opłaty i przeglądy", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        for ((b, text) in list) m.notify("${b.name}${b.id}".hashCode(), Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.termin).setContentTitle(b.name).setContentText(text).setContentIntent(open).setAutoCancel(true).build())
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reminders.schedule(context)
        val panel = (context.applicationContext as? SuplusApp)?.panel ?: return
        // otwarty panel przypomina sam; bez zgody na powiadomienia przypomnienie czeka na otwarcie panelu
        if (panel.open || !Reminders.allowed(context)) return
        val show = { if (!panel.open) Reminders.show(context, Reminders.take(panel.store, LocalDateTime.now())) }
        if (!panel.sync.flow.value.on) return show()
        // najpierw zmiany z drugiego urzadzenia, zeby nie przypominac o rachunku, ktory tam oznaczono jako zaplacony
        val later = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try { panel.sync.once(6_000); show() } finally { later?.finish() }
        }
    }
}
