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

class FitTest {
    /** Nizszy boks zwalnia miejsce, a wyzszy je zabiera; kolumny sa niezalezne. */
    @Test
    fun wysokoscWedlugTresci() {
        val all = listOf(HomeBox(1, "A", 0, 0, 2, 5), HomeBox(2, "B", 2, 0, 2, 5), HomeBox(3, "C", 0, 5, 2, 3), HomeBox(4, "D", 2, 5, 2, 3))
        val out = Boxes.fit(all) { if (it.id == 2) 2 else if (it.id == 1) 6 else it.h }.associate { it.title to listOf(it.x, it.y, it.h) }
        assertEquals(mapOf("A" to listOf(0, 0, 6), "B" to listOf(2, 0, 2), "C" to listOf(0, 6, 3), "D" to listOf(2, 2, 3)), out)
    }

    /** Pion: szerokie na cala szerokosc, waskie parami, samotny waski rosnie, kamery po dwie w rzedzie. */
    @Test
    fun dwieKolumnyWPionie() {
        val cams = listOf(BoxItem(ItemKind.CAMERAS, 4))
        val all = listOf(HomeBox(9, "K", 0, 0, 4, 3, cams), HomeBox(1, "A", 0, 3, 2, 5), HomeBox(2, "B", 2, 3, 1, 2), HomeBox(3, "C", 3, 3, 1, 4), HomeBox(4, "D", 0, 8, 1, 2), HomeBox(5, "E", 1, 8, 3, 2))
        assertEquals(listOf("K 0 0 2 6", "A 0 1 2 5", "B 0 2 1 2", "C 1 2 1 4", "D 0 3 2 2", "E 0 4 2 2"), Boxes.narrow(all).map { "${it.title} ${it.x} ${it.y} ${it.w} ${it.h}" })
    }
}
