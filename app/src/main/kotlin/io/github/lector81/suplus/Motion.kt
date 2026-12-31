package io.github.lector81.suplus

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import org.json.JSONException
import org.json.JSONObject

/** Co widziala kamera: [camera] = jej numer, [smart] = rozpoznane przez nia osoby, pojazdy itp. (puste = zwykly ruch). */
class Seen(val event: String, val camera: String, val smart: List<String>)

/** Ostatni ruch: [seq] rosnie z kazdym, [at] = kiedy. [state] = opis nasluchu do ustawien, [ok] = dziala. */
data class MotionState(val seq: Int = 0, val camera: String = "", val at: Long = 0, val state: String = "", val ok: Boolean = false)

/** Wiadomosc z /subscribe/events; null = nie dotyczy ruchu przed kamera. Koniec i zmiany znanego zdarzenia nie maja kamery albo powtarzaja jego numer. */
fun parseMotion(json: String): Seen? = try {
    val item = JSONObject(json).takeIf { it.optString("type") == "add" || it.optString("type") == "update" }?.optJSONObject("item")
    fun text(k: String) = item?.optString(k)?.takeIf { it.isNotEmpty() && it != "null" }
    val id = text("id")
    val camera = text("device")
    val smart = text("type") == "smartDetectZone" || text("type") == "smartDetectLine"
    if (id == null || camera == null || text("modelKey") != "event" || !smart && text("type") != "motion") null
    else Seen(id, camera, if (!smart) emptyList() else item?.optJSONArray("smartDetectTypes")?.let { a -> (0 until a.length()).map { a.optString(it) } }?.ifEmpty { null } ?: listOf(""))
} catch (_: JSONException) { null }

private val KINDS = mapOf("person" to "osoba", "vehicle" to "pojazd", "animal" to "zwierzę", "package" to "paczka", "licensePlate" to "tablica rejestracyjna", "face" to "twarz")

fun motionText(smart: List<String>): String = smart.mapNotNull { KINDS[it] }.distinct().let { if (it.isEmpty()) "Wykryto ruch." else "Wykryto: ${it.joinToString()}." }

/** Czuwa nad kamerami, gdy panel jest zamkniety. Android wymaga do tego stalego powiadomienia; samym nasluchem zajmuje sie [Panel]. */
class MotionService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val panel = (application as SuplusApp).panel
        try {
            manager(this).createNotificationChannel(NotificationChannel(WATCH, "Czuwanie nad kamerami", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
            val n = Notification.Builder(this, WATCH).setSmallIcon(R.drawable.kamera).setContentTitle("Kamery").setContentText("OneHome powiadomi o ruchu.").setContentIntent(open(this)).setOngoing(true).build()
            ServiceCompat.startForeground(this, 1, n, if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
        } catch (e: RuntimeException) {                      // Android nie zawsze pozwala wznowic usluge w tle
            Log.w("Suplus", "czuwanie", e)
            stopSelf()
            return START_NOT_STICKY
        }
        running = this
        if (!panel.guard(true)) stopSelf()                   // panel zdazyl wrocic na ekran
        return START_STICKY
    }

    override fun onDestroy() {
        if (running === this) running = null
        (application as SuplusApp).panel.guard(false)
        super.onDestroy()
    }

    companion object {
        private const val WATCH = "czuwanie"
        private const val MOTION = "ruch"
        @SuppressLint("StaticFieldLeak")
        private var running: MotionService? = null

        private fun manager(c: Context) = c.getSystemService(NotificationManager::class.java)
        private fun open(c: Context) = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)

        fun wanted(c: Context, s: Settings) = s.hasCameras && s.camMotion > 0 && s.camAway && Reminders.allowed(c)

        fun start(c: Context) { runCatching { c.startForegroundService(Intent(c, MotionService::class.java)) }.onFailure { Log.w("Suplus", "czuwanie", it) } }

        /** Konczy tylko dzialajaca usluge: przerwanie jej w trakcie startu Android uznaje za blad aplikacji. */
        fun stop() { running?.stopSelf() }

        /** Jedno powiadomienie na kamere; nowszy ruch zastepuje poprzedni. */
        @SuppressLint("NotificationPermission")
        fun show(c: Context, camera: String, name: String, text: String) {
            manager(c).createNotificationChannel(NotificationChannel(MOTION, "Ruch przed kamerami", NotificationManager.IMPORTANCE_HIGH))
            manager(c).notify(camera.hashCode(), Notification.Builder(c, MOTION).setSmallIcon(R.drawable.kamera).setContentTitle(name).setContentText(text).setContentIntent(open(c)).setAutoCancel(true).setShowWhen(true).build())
        }
    }
}
