package io.github.lector81.suplus

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import io.github.lector81.suplus.core.Bill
import io.github.lector81.suplus.core.Paid
import io.github.lector81.suplus.core.Waste
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Przypomnienia przy zamknietym panelu i kopia terminow. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RemindersTest {
    private val app = RuntimeEnvironment.getApplication() as SuplusApp
    private val store = app.panel.store
    private val shown get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.map { it.extras.getString("android.title") + ": " + it.extras.getString("android.text") }
    private val today = LocalDate.of(2027, 3, 1)
    private fun at(day: LocalDate, hour: Int = 9) = Reminders.take(store, day.atTime(hour, 0)).map { (b, t) -> b.name + " " + t }

    @Test
    fun trzyTygodnieWczesniej() {
        store.update { it.copy(checks = listOf(Bill(1, "Przegląd auta", null, today.plusDays(21), 12)), bills = listOf(Bill(2, "Prąd", 100, today.plusDays(7), 1))) }
        assertEquals(emptyList<String>(), at(today, hour = 7))                    // w nocy i rano cisza, przypomnienie nie przepada
        assertEquals(listOf("Prąd Termin płatności: za 7 dni.", "Przegląd auta Termin: za 21 dni."), at(today))
        assertEquals(emptyList<String>(), at(today, hour = 20))                   // raz dziennie
        assertEquals(listOf("Przegląd auta Termin: za 7 dni."), at(today.plusDays(14)).filter { "auta" in it })
        assertEquals(listOf("Przegląd auta Termin: dziś."), at(today.plusDays(21)).filter { "auta" in it })
    }

    @Test
    fun wylaczone() {
        store.update { it.copy(checks = listOf(Bill(1, "Kominiarz", null, today.plusDays(21), 12)), checksRemind = false) }
        assertEquals(emptyList<String>(), at(today))
    }

    @Test
    fun powiadomienieAndroida() {
        Reminders.show(app, listOf(Bill(1, "Kominiarz", 20000, today, 12) to "Termin: za 21 dni.", Bill(2, "OC", null, today, 12) to "Termin: jutro."))
        assertEquals(listOf("Kominiarz: Termin: za 21 dni.", "OC: Termin: jutro."), shown.sorted())
    }

    /** Bez zgody przypomnienie czeka na otwarcie panelu. */
    @Test
    fun zgoda() {
        val day = LocalDate.now()
        store.update { it.copy(checks = listOf(Bill(1, "Kominiarz", null, day, 12))) }
        ReminderReceiver().onReceive(app, Intent())
        assertEquals("", store.billsTold)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ReminderReceiver().onReceive(app, Intent())
        assertEquals(if (LocalDateTime.now().hour >= Reminders.HOUR) listOf("Kominiarz: Termin: dziś.") else emptyList<String>(), shown)
    }

    /** Panel na ekranie przypomina sam; zaraz po zejsciu z niego robi to juz Android. */
    @Test
    fun otwartyIZamkniety() {
        assertEquals(false, app.panel.open)
        app.panel.show()
        assertEquals(true, app.panel.open)
        app.panel.hide()
        assertEquals(false, app.panel.open)
    }

    @Test
    fun pobudka() {
        fun next(now: LocalDateTime): LocalDateTime {
            Reminders.schedule(app, now)
            return LocalDateTime.ofInstant(Instant.ofEpochMilli(shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.single().triggerAtMs), ZoneId.systemDefault())
        }
        assertEquals(today.atTime(8, 5), next(today.atTime(6, 0)))
        assertEquals(today.plusDays(1).atTime(8, 5), next(today.atTime(8, 5)))
    }

    @Test
    fun kopia() {
        val s = Settings(bills = listOf(Bill(1, "Prąd", 100, today, 1, paid = listOf(Paid(today.minusMonths(1), today, null)))), checks = listOf(Bill(2, "OC", null, today, 12)), waste = listOf(Waste("bio", "", listOf(today))))
        val c = DatesCopy.read(DatesCopy.write(s))!!
        assertEquals(listOf(s.bills, s.checks, s.waste), listOf(c.bills, c.checks, c.waste))
        assertNull(DatesCopy.read("{}"))
        assertNull(DatesCopy.read("abc"))
        assertNull(DatesCopy.read(DatesCopy.write(s).replace("\"d\":\"2027-03-01\",\"e\"", "\"d\":\"x\",\"e\"")))   // uszkodzony wpis
        app.panel.store.update { s }
        app.panel.loadDates("zly plik")
        assertEquals(s.bills, store.value.bills)
    }

    /** Zamkniety panel: usluga czuwa i ruch jest powiadomieniem Androida, raz na minute z kamery. Otwarty panel pokazuje go sam. */
    @Test
    fun ruchPrzyZamknietymPanelu() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val panel = app.panel
        val a = Camera("a", "Podjazd", true)
        panel.show()
        panel.hide()
        assertNull(shadowOf(app).nextStartedService)                              // bez kamer nie ma czego pilnowac
        store.update { it.copy(camHost = "192.168.1.1", camKey = "klucz") }
        panel.show()
        panel.hide()
        assertEquals(MotionService::class.java.name, shadowOf(app).nextStartedService.component!!.className)
        val service = org.robolectric.Robolectric.buildService(MotionService::class.java).create().startCommand(0, 1)
        panel.moved(a, Seen("1", "a", emptyList()))
        panel.moved(a, Seen("2", "a", listOf("person")))
        panel.moved(Camera("b", "Ogród", true), Seen("3", "b", listOf("person", "vehicle")))
        assertEquals(listOf("Kamery: OneHome powiadomi o ruchu.", "Ogród: Wykryto: osoba, pojazd.", "Podjazd: Wykryto ruch."), shown.sorted())
        panel.show()
        assertEquals(true, shadowOf(service.get()).isStoppedBySelf)
        service.destroy()
        panel.moved(Camera("c", "Taras", true), Seen("4", "c", emptyList()))
        assertEquals("Taras" to "Wykryto ruch.", panel.history.value.first().let { it.title to it.text })
        assertEquals(false, shown.any { "Taras" in it })
        panel.hide()
    }
}
