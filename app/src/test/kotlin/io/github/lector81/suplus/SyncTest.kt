package io.github.lector81.suplus

import io.github.lector81.suplus.core.Bill
import io.github.lector81.suplus.core.Entry
import io.github.lector81.suplus.core.Seal
import io.github.lector81.suplus.core.SyncLog
import io.github.lector81.suplus.core.Waste
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.ServerSocket
import java.time.LocalDate

/** Dwa urzadzenia rozmawiaja przez prawdziwe gniazda. */
@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class SyncTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val app = RuntimeEnvironment.getApplication()
    private val ports = List(2) { ServerSocket(0) }.map { s -> s.localPort.also { s.close() } }
    private val tabletStore = SettingsStore(app, "tablet")
    private val phoneStore = SettingsStore(app, "telefon")
    private val tablet = Sync(tabletStore, scope, { "Tablet" }, { "127.0.0.1" }, ports[0], ports[1], 60_000)
    private val phone = Sync(phoneStore, scope, { "Telefon" }, { "127.0.0.1" }, ports[1], ports[0], 60_000)
    private val day = LocalDate.of(2026, 10, 5)
    private fun bill(id: Long, name: String) = Bill(id, name, 1000, day, 1)
    private fun names(s: SettingsStore) = s.value.bills.map { it.name }.sorted()

    private fun until(what: String, ok: () -> Boolean) {
        val end = System.nanoTime() + 10_000_000_000
        while (!ok()) { if (System.nanoTime() > end) throw AssertionError("$what: ${names(tabletStore)} / ${names(phoneStore)} / ${tablet.flow.value} / ${phone.flow.value}"); Thread.sleep(20) }
    }

    private fun pair() {
        val key = Seal.key()
        tablet.opened(key)
        tablet.run(true)
        phone.run(true)
        runBlocking { assertTrue(phone.joined(key, "127.0.0.1")) }
    }

    @After fun end() { tablet.run(false); phone.run(false); scope.cancel() }

    @Test
    fun laczenieIZmiany() {
        val paid = bill(5, "Woda").pay(day)
        tabletStore.update { it.copy(bills = listOf(bill(1, "Prąd"), bill(2, "Woda").copy(due = paid.due)), checks = listOf(bill(1, "Kominiarz")), waste = listOf(Waste("zmieszane", "", listOf(day)))) }
        tabletStore.update { s -> s.copy(bills = s.bills + bill(3, "Gaz")) }
        tabletStore.update { s -> s.copy(bills = s.bills.filter { it.id != 3L }) }
        // ten sam rachunek za wode wpisany recznie, z zaplacona rata; gaz usuniety na tablecie ma tu zostac
        phoneStore.update { it.copy(bills = listOf(paid, bill(3, "Gaz"), bill(6, "Internet")), waste = listOf(Waste("bio", "", listOf(day, day.plusDays(9))))) }
        pair()
        until("pierwsze") { names(tabletStore) == listOf("Gaz", "Internet", "Prąd", "Woda") && names(phoneStore) == names(tabletStore) }
        assertEquals(1, tabletStore.value.bills.first { it.name == "Woda" }.paid.size)
        assertEquals(listOf("Kominiarz"), phoneStore.value.checks.map { it.name })
        until("smieci") { tabletStore.value.waste.map { it.name } == listOf("bio") }                                 // siega dalej
        assertEquals(listOf("Telefon") to listOf("Tablet"), tablet.flow.value.peers.map { it.name } to phone.flow.value.peers.map { it.name })

        // zmiana na kazdym z nich pojawia sie na drugim sama
        phoneStore.update { s -> s.copy(bills = s.bills.map { if (it.name == "Prąd") it.pay(day) else it }) }
        until("zaplata") { tabletStore.value.bills.first { it.name == "Prąd" }.paid.size == 1 }
        tabletStore.update { s -> s.copy(bills = s.bills.filter { it.name != "Gaz" }) }
        until("usuniecie") { names(phoneStore) == listOf("Internet", "Prąd", "Woda") }

        // zmiany bez polaczenia, potem znowu razem; pozostale ustawienia sa osobne
        phone.run(false)
        phoneStore.update { s -> s.copy(bills = s.bills + bill(9, "Telefon"), billsBefore = 3) }
        tabletStore.update { s -> s.copy(bills = s.bills.map { if (it.name == "Internet") it.copy(cents = 7900) else it }) }
        phone.run(true)
        until("po przerwie") { "Telefon" in names(tabletStore) && phoneStore.value.bills.first { it.name == "Internet" }.cents == 7900L }
        assertEquals(7, tabletStore.value.billsBefore)
        assertEquals(tabletStore.value.bills.toSet(), phoneStore.value.bills.toSet())

        // wyczyszczenie telefonu nie czysci tabletu
        phone.leave()
        phoneStore.erase()
        tablet.now(false)
        Thread.sleep(1500)
        assertEquals(4, names(tabletStore).size)
        assertEquals(emptyList<String>(), names(phoneStore))
        assertFalse(phone.flow.value.on)
    }

    @Test
    fun nowyAdres() {
        tabletStore.update { it.copy(bills = listOf(bill(1, "Prąd"))) }
        pair()
        until("pierwsze") { names(phoneStore) == listOf("Prąd") }
        phone.run(false)
        phoneStore.syncPeers = phoneStore.syncPeers.replace("127.0.0.1", "127.0.0.0")
        val again = Sync(phoneStore, scope, { "Telefon" }, { "127.0.0.250" }, ports[1], ports[0], 60_000)
        tabletStore.update { s -> s.copy(bills = s.bills + bill(2, "Gaz")) }
        again.run(true)
        until("po zmianie adresu") { names(phoneStore) == listOf("Gaz", "Prąd") }
        again.run(false)
    }

    @Test
    fun zapisIZleWpisy() {
        tabletStore.update { it.copy(bills = listOf(bill(1, "Prąd"), bill(2, "Gaz"))) }
        tabletStore.update { s -> s.copy(bills = s.bills.take(1)) }
        assertEquals(tabletStore.log, SettingsStore(app, "tablet").log)
        assertEquals(tabletStore.log, SyncFile.read(JSONObject(SyncFile.write(tabletStore.log).toString())))
        val late = Long.MAX_VALUE / 5
        val bad = JSONObject().put("o1", org.json.JSONArray().put(late).put("{zle")).put("x7", org.json.JSONArray().put(late).put("a"))
            .put("o5", org.json.JSONArray().put(Long.MAX_VALUE).put(JSONObject.NULL)).put("s", org.json.JSONArray().put(late).put("{}"))
        assertEquals(SyncLog(), SyncFile.read(bad))
        assertEquals(SyncLog(mapOf("o1" to Entry(9, null))), SyncFile.read(JSONObject("{\"o1\":[9,null]}")))
        // rachunek, ktorego nie da sie odczytac z ustawien, nie staje sie usunieciem na drugim urzadzeniu
        app.getSharedPreferences("tablet", 0).edit().putString("bills", "[{\"i\":1}]").commit()
        SettingsStore(app, "tablet").let { s -> s.update { it.copy(bills = it.bills + bill(4, "Nowy")) }; assertFalse("o1" in s.log.all) }
    }
}
