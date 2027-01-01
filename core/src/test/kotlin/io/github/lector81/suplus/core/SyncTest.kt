package io.github.lector81.suplus.core

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncTest {
    private fun both(a: SyncLog, b: SyncLog) = a.merge(b).also { assertEquals(it, b.merge(a)); assertEquals(it, it.merge(a).merge(b)) }

    @Test
    fun zmianyObuStron() {
        val start = SyncLog().note(mapOf("a" to "1", "b" to "1"), 10)
        val x = start.note(mapOf("a" to "2", "b" to "1", "c" to "x"), 20)
        val y = start.note(mapOf("a" to "1"), 30)                                                                   // tu usunieto b
        assertEquals(mapOf("a" to "2", "b" to null, "c" to "x"), both(x, y).all.mapValues { it.value.value })
        assertEquals(start, start.note(mapOf("a" to "1", "b" to "1"), 99))                                         // bez zmian nie ma nowego czasu
    }

    @Test
    fun zlyZegarITenSamCzas() {
        val seen = SyncLog(mapOf("a" to Entry(5_000, "stare")))
        val edit = seen.note(mapOf("a" to "nowe"), 100)                                                             // zegar spozniony wzgledem drugiego
        assertEquals("nowe", both(seen, edit).all["a"]!!.value)
        assertEquals("dluzszy", both(SyncLog(mapOf("a" to Entry(1, "krotki"))), SyncLog(mapOf("a" to Entry(1, "dluzszy")))).all["a"]!!.value)
        assertEquals("x", both(SyncLog(mapOf("a" to Entry(1, null))), SyncLog(mapOf("a" to Entry(1, "x")))).all["a"]!!.value)
    }

    @Test
    fun parowanieISzyfr() {
        val key = Seal.key()
        val host = ShareServer(port = 0, secret = 7, verb = PairKeys.VERB, text = { PairKeys().give(it, key) }) {}
        val me = PairKeys()
        assertFailsWith<IOException> { fetchShared("127.0.0.1", 7, host.port) }                                     // kod polaczenia nie dziala w "Odbierz wyglad"
        assertContentEquals(key, me.take(fetchShared("127.0.0.1", 7, host.port, verb = PairKeys.VERB, more = me.open)))
        assertNull(me.take("cos innego"))
        assertNull(me.take("cos"))
        val s = Seal.close(key, "żółw".toByteArray(), "x")
        assertEquals("żółw", String(Seal.open(key, s, "x")!!))
        assertNull(Seal.open(key, s, "y"))
        assertNull(Seal.open(Seal.key(), s, "x"))
        assertNull(Seal.open(key, s.also { it[20] = (it[20] + 1).toByte() }, "x"))
    }

    @Test
    fun rozmowa() {
        val key = Seal.key()
        val got = ArrayList<String>()
        SyncServer(key, 0) { _, t -> got += t; if (t == "blad") error("zly tekst") else "odp $t" }.use { s ->
            assertEquals("odp ala", syncAsk("127.0.0.1", key, "ala", s.port))
            assertFailsWith<IOException> { syncAsk("127.0.0.1", Seal.key(), "obcy", s.port) }
            assertFailsWith<IOException> { syncAsk("127.0.0.1", key, "blad", s.port) }
            java.net.Socket("127.0.0.1", s.port).use { it.getOutputStream().write(ByteArray(4) { 127 }) }          // smieci z sieci
            assertEquals("odp dalej", syncAsk("127.0.0.1", key, "dalej", s.port))
            assertEquals(listOf("ala", "blad", "dalej"), got)
            assertTrue("127.0.0.1" in neighbours("127.0.0.77", s.port))
        }
    }
}
