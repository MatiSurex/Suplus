package io.github.lector81.suplus.core

import kotlin.test.Test
import kotlin.test.assertEquals

class CameraBoxTest {
    private val blinds = HomeBox(1, "ROLETY", 0, 0, 2, 5)
    private val sensors = HomeBox(2, "CZUJNIKI", 2, 0, 2, 4)
    private val all = listOf(blinds, sensors)
    private fun List<HomeBox>.at(title: String) = first { it.title == title }.let { listOf(it.x, it.y, it.w) }

    @Test
    fun szerokosc() {
        val two = Boxes.cameras(all, 2)
        assertEquals(listOf(0, 0, 2), two.at("KAMERY"))
        assertEquals(listOf(2, 0, 2), two.at("CZUJNIKI"))                         // obok kamer
        assertEquals(listOf(0, 3, 2), two.at("ROLETY"))
        assertEquals(listOf(1, 3, 4, 4), listOf(1, 3, 4, 9).map { Boxes.cameras(all, it).at("KAMERY")[2] })
    }

    /** Zapisany uklad: wlasna wielkosc zostaje, dopoki nie zmieni sie liczba kamer. */
    @Test
    fun zapisany() {
        val big = Boxes.read(Boxes.write(Boxes.cameras(all, 2).map { if (it.cameras != null) it.copy(h = 2) else it }))
        assertEquals(big, Boxes.cameras(big, 2))
        assertEquals(listOf(0, 0, 3), Boxes.cameras(big, 3).at("KAMERY"))
        assertEquals(1, Boxes.cameras(big, 3).count { it.cameras != null })
    }

    /** Bez kamer, np. poza domem, reszta wraca na gore. */
    @Test
    fun bezKamer() {
        assertEquals(all, Boxes.cameras(all, 0))
        assertEquals(all, Boxes.cameras(Boxes.cameras(all, 2), 0))
        assertEquals(all, Boxes.cameras(Boxes.cameras(all, 4), 0))
    }
}
