package io.github.lector81.suplus.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WasteTest {
    private val page = ArrayList<Glyph>()
    private fun put(center: Float, y: Float, s: String, w: Float = 4f) = s.forEachIndexed { i, c -> (center - s.length * w / 2 + i * w).let { page += Glyph("$c", it, it + w, y) } }
    private val cols = listOf(140f, 210f, 265f, 295f, 370f, 490f, 610f)          // srodki; granice: 105, 175, 245, 285, 305(310), 430, 550, 670

    private fun table(vararg rows: List<String>): List<Glyph> {
        page.clear()
        put(300f, 40f, "Harmonogram odbioru")
        listOf("Frakcja", "Częstotliwość", "Dzień", "Tydz.", "lis 2026", "gru 2026", "sty 2027").forEachIndexed { i, s -> put(cols[i], 90f, s) }
        rows.forEachIndexed { r, row -> row.forEachIndexed { i, s -> put(cols[i], 104f + 14 * r + if (i == 1) 1f else 0f, s, if (s.length > 16) 2f else 4f) } }
        put(150f, 500f, "Dokument wygenerowany automatycznie")
        put(610f, 500f, "Strona 1/1")
        return page.toList()
    }

    @Test
    fun tabela() {
        val p = readWaste(listOf(table(
            listOf("zmieszane", "1x w tyg.", "pt", "", "06, 13", "04, 29(za 25)", "08"),
            listOf("papier", "zabudowa wielorodzinna", "", "", "07, 21", "", "02"),
            listOf("papier", "zabudowa jednorodzinna", "", "TP", "14", "30-TNP(za 25)", ""),
            listOf("inne", "tekstylia", "", "", "", "co piątek", "31"),
        )))!!
        assertEquals(LocalDate.of(2026, 11, 1) to LocalDate.of(2027, 1, 31), p.from to p.to)
        assertEquals(listOf("2026-11-06", "2026-11-13", "2026-12-04", "2026-12-29", "2027-01-08"), p.list[0].dates.map { "$it" })
        assertEquals(listOf(true, false, true, true), p.list.map { it.on })
        assertEquals(listOf("2026-11-14", "2026-12-30"), p.list[2].dates.map { "$it" })
        assertEquals("zabudowa jednorodzinna", p.list[2].note)
        assertEquals(listOf("inne, gru 2026"), p.skipped)                         // nie zgadujemy
        assertEquals("Tekstylia", p.list[3].title())
        assertNull(readWaste(listOf(page.filter { it.y != 90f })))
        assertNull(readWaste(emptyList()))
    }

    /** Waskie kolumny calego roku: pola lamia sie na linie, daty sa u gory wiersza, a nazwa posrodku. */
    @Test
    fun polaWKilkuLiniach() {
        page.clear()
        listOf("Frakcja", "Częstotliwość", "Dzień", "Tydz.", "lis 2026", "gru 2026", "sty 2027").forEachIndexed { i, s -> put(cols[i], 90f, s) }
        fun cell(i: Int, y: Float, vararg l: String) = l.forEachIndexed { n, t -> put(cols[i], y + 11 * n, t) }
        cell(0, 104f, "szkło"); cell(4, 104f, "20"); cell(6, 104f, "15")
        cell(0, 134.5f, "zmieszane"); cell(4, 118f, "06, 13,", "20, 27"); cell(5, 118f, "04, 11,", "18, 29(za", "25 gru),", "31"); cell(6, 118f, "08")
        cell(0, 181.5f, "bio"); cell(4, 165f, "07"); cell(5, 165f, "05, 12,", "19, 30-TNP", "(za 25", "gru)"); cell(6, 165f, "09, 16,", "23")
        cell(0, 212f, "papier"); cell(4, 212f, "14"); cell(6, 212f, "02, 30")
        put(610f, 500f, "Strona 1/1")
        val p = readWaste(listOf(page))!!
        assertEquals(emptyList(), p.skipped)
        val want = listOf("szkło" to "11-20 01-15", "zmieszane" to "11-06 11-13 11-20 11-27 12-04 12-11 12-18 12-29 12-31 01-08", "bio" to "11-07 12-05 12-12 12-19 12-30 01-09 01-16 01-23", "papier" to "11-14 01-02 01-30")
        assertEquals(want, p.list.map { w -> w.name to w.dates.joinToString(" ") { "$it".drop(5) } })
    }

    /** Dwa pola w jednym miejscu: nie wiadomo, ktore jest wlasciwe, wiec panel to zglasza. */
    @Test
    fun niejasnePole() {
        table(listOf("szkło", "", "", "", "06", "05", ""))
        put(cols[4], 115f, "13")
        val p = readWaste(listOf(page))!!
        assertEquals(listOf("szkło, lis 2026"), p.skipped)
        assertEquals(listOf(d("2026-12-05")), p.list[0].dates)
    }

    @Test
    fun zlyDzien() = assertEquals(listOf("szkło, lis 2026"), readWaste(listOf(table(listOf("szkło", "", "", "", "31", "05", ""))))!!.skipped)

    @Test
    fun jedenMiesiac() {
        page.clear()
        listOf("Frakcja", "Częstotliwość", "gru 2026").forEachIndexed { i, s -> put(listOf(140f, 230f, 400f)[i], 90f, s) }
        listOf("bio", "co tydzień", "04, 11").forEachIndexed { i, s -> put(listOf(140f, 230f, 400f)[i], 104f, s) }
        assertEquals(listOf(Waste("bio", "co tydzień", listOf(d("2026-12-04"), d("2026-12-11")))), readWaste(listOf(page))!!.list)
    }

    private fun d(s: String) = LocalDate.parse(s)

    @Test
    fun najblizsze() {
        val l = listOf(Waste("zmieszane", "", listOf(d("2026-12-29"), d("2027-01-08"))), Waste("szkło", "", listOf(d("2027-01-08"))), Waste("papier", "bloki", listOf(d("2027-01-02")), on = false))
        assertEquals(listOf(d("2027-01-08") to listOf("Zmieszane", "Szkło")), wasteDays(l, d("2026-12-30")).map { (a, b) -> a to b.map { it.title() } })
        assertEquals(d("2026-12-29"), wasteDays(l, d("2026-12-29"))[0].first)     // w dniu wywozu jeszcze go widac
        assertEquals(listOf("dziś", "jutro", "za 10 dni"), listOf("2026-12-29", "2026-12-30", "2027-01-08").map { inDays(d(it), d("2026-12-29")) })
        assertEquals(emptyList(), wasteDays(l, d("2027-02-01")))
    }

    @Test
    fun nastepnyRok() {
        val old = listOf(Waste("bio", "", listOf(d("2026-12-31"), d("2027-01-05"))), Waste("papier", "bloki", listOf(d("2026-12-31")), on = false), Waste("popiół", "", listOf(d("2027-02-01"))))
        val new = WastePlan(listOf(Waste("bio", "", listOf(d("2027-01-07"))), Waste("papier", "bloki", listOf(d("2027-01-09")))), d("2027-01-01"), d("2027-06-30"), emptyList())
        val m = mergeWaste(old, new)
        assertEquals(listOf(d("2026-12-31"), d("2027-01-07")), m[0].dates)        // koniec starego roku zostaje, reszta z nowego pliku
        assertEquals(false, m[1].on)
        assertEquals(2, m.size)
    }
}
