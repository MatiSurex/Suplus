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
