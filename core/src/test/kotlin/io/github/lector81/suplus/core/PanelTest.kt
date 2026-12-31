package io.github.lector81.suplus.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PanelTest {
    private fun ch(id: Int, func: Int, parent: Int = 0) = viewOf(SuplaChannel(id, func, online = true, parentId = parent), false) { null }

    @Test
    fun ostrzezenie() {
        val w = OpenWarn()
        w.feed(mapOf(1 to Event.ON, 2 to Event.OFF), 0)
        assertTrue(w.active(599, 10).isEmpty())
        assertEquals(listOf(1 to 10L), w.active(600, 10))
        w.feed(mapOf(1 to Event.NONE, 2 to Event.OFF), 700)                      // brak lacznosci: cisza, ale czas biegnie
        assertTrue(w.active(700, 10).isEmpty())
        w.feed(mapOf(2 to Event.OFF, 1 to Event.PARTIAL), 720)
        assertEquals(listOf(1 to 12L), w.active(720, 10))
        w.mute(720, 10)
        w.feed(mapOf(1 to Event.ON), 800)
        assertTrue(w.active(800, 10).isEmpty())
        w.feed(mapOf(1 to Event.OFF), 900)
        w.feed(mapOf(1 to Event.ON), 1000)
        assertTrue(w.active(1500, 10).isEmpty())
        assertEquals(1, w.active(1600, 10).size)
    }

    @Test
    fun ciszaNocnaITeksty() {
        assertTrue(inQuiet(23 * 60, 22 * 60, 6 * 60) && inQuiet(60, 22 * 60, 6 * 60) && !inQuiet(12 * 60, 22 * 60, 6 * 60))
        assertTrue(!inQuiet(0, 0, 0) && inQuiet(13 * 60, 12 * 60, 14 * 60))
        assertEquals("od 14 min", sinceText(14))
        assertEquals("od 1 h 05 min", sinceText(65))
    }

    @Test
    fun wersje() {
        assertTrue(compareVersions("v1.10.0", "1.9.0") > 0)
        assertEquals(0, compareVersions("0.1", "0.1.0"))
        assertTrue(compareVersions("0.1.0", "0.1.1") < 0)
    }

    @Test
    fun zakladki() {
        val all = listOf(ch(1, 20), ch(2, 60, parent = 1), ch(3, 110), ch(4, 40), ch(5, 140), ch(6, 0))
        assertEquals(setOf(Tab.HOME, Tab.PANEL, Tab.GATES, Tab.SHUTTERS, Tab.CLIMATE, Tab.LIGHTS), visibleTabs(all, emptySet()))
        assertEquals(listOf(1, 3, 5, 4), channelsFor(Tab.HOME, all, null, emptySet()).map { it.id })
        assertEquals(emptyList(), channelsFor(Tab.HOME, all, emptyList(), emptySet()))   // wszystko odznaczone
        assertEquals(listOf(5, 1), channelsFor(Tab.HOME, all, listOf(5, 99, 1, 3), setOf(3)).map { it.id })
        assertEquals(listOf(3), channelsFor(Tab.SHUTTERS, all, listOf(5), emptySet()).map { it.id })
    }

    @Test
    fun kolejnoscWZakladkach() {
        val all = listOf(ch(1, 140), ch(2, 110), ch(3, 140), ch(4, 60, parent = 1), ch(5, 140), ch(6, 110))
        fun lights(o: List<Int>) = channelsFor(Tab.LIGHTS, ordered(all, o), emptyList(), emptySet()).map { it.id }
        assertEquals(listOf(1, 3, 5), lights(emptyList()))
        val one = moved(all, emptyList(), 5, -1, false)          // przeskakuje rolete i czujnik podrzedny
        assertEquals(listOf(1, 5, 3), lights(one))
        val two = moved(all, one, 5, -1, false)
        assertEquals(listOf(5, 1, 3), lights(two))
        assertEquals(two, moved(all, two, 5, -1, false))         // juz pierwszy
        assertEquals(two, moved(all, two, 99, 1, false))
        assertEquals(listOf(2, 6), channelsFor(Tab.SHUTTERS, ordered(all, two), emptyList(), emptySet()).map { it.id })
        // nowy kanal trafia na koniec, a chwilowo niewidoczny nie traci wpisu
        assertEquals(listOf(5, 1, 3, 7), ordered(all + ch(7, 140), two).filter { it.func == 140 }.map { it.id })
        assertTrue(6 in moved(all.dropLast(1), two, 1, 1, false))
    }

    @Test
    fun szukanie() {
        assertTrue(matches("swiatlo", "Światło w holu") && matches("ŁAZIENKA", "łazienka") && matches("", "x") && matches("  sal  rol ", "Salon", "Roleta"))
        assertTrue(!matches("salon", "Sypialnia") && !matches("salon brama", "Salon", "Roleta"))
        assertEquals("zazolc gesla jazn", plain("Zażółć gęślą jaźń"))
    }

    @Test
    fun gniazdkaOsobnoOdSwiatel() {
        val tabs = mapOf(130 to Tab.POWER, 960 to Tab.POWER, 970 to Tab.POWER, 140 to Tab.LIGHTS, 300 to Tab.LIGHTS, 180 to Tab.LIGHTS, 200 to Tab.LIGHTS, 500 to Tab.OTHER)
        for ((func, tab) in tabs) assertEquals(tab, tabOf(ch(1, func)), "funkcja $func")
        assertEquals(Section.POWER, sectionOf(ch(1, 130), true))
        assertEquals(Section.SWITCH, sectionOf(ch(1, 140), true))
        assertEquals(Section.VALVE, sectionOf(ch(1, 510), true))
    }

    @Test
    fun temperaturaZadana() {
        assertEquals(215, stepSetpoint(420, 210, 5))
        assertEquals(350, stepSetpoint(420, 350, 5))
        assertEquals(545, stepSetpoint(426, 550, -5))                             // woda uzytkowa: bez skoku do 35 stopni
        assertEquals(400, stepSetpoint(420, 400, 5))
        assertEquals(395, stepSetpoint(420, 400, -5))
    }

    @Test
    fun uszkodzoneDane() {
        assertFailsWith<ProtocolException> { PacketReader().feed(ByteArray(40)) {} }
        val short = encodePacket(29, 1, P.CHANNEL_PACK_E, byteArrayOf(5, 0, 0, 0, 0, 0, 0, 0, 1))
        assertFailsWith<ProtocolException> { SuplaSession(29) {}.receive(short) }
        val huge = encodePacket(29, 1, 1, ByteArray(0)).also { it[17] = 0x7F }
        assertFailsWith<ProtocolException> { PacketReader().feed(huge) {} }
    }

    @Test
    fun sygnaly() {
        assertEquals(3400 * 16, Signals.render(0).size)
        assertEquals(4 * 1080 * 16, Signals.render(1).size)
        assertEquals(80000, Signals.render(2).size)
        for (k in 0..2) assertTrue(Signals.render(k).maxOf { it.toInt() } in 10000..32767)
    }

    @Test
    fun adresSerwera() = assertEquals("svr5.supla.org", cleanHost(" HTTPS://svr5.supla.org:2016/x "))
}
