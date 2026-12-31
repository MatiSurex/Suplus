package io.github.lector81.suplus.core

import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BillsTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun bill(due: String, every: Int, cents: Long? = 1000) = Bill(1, "Prąd", cents, d(due), every)

    @Test
    fun placenie() {
        var b = bill("2027-01-31", 1)
        b = b.pay(d("2027-01-28"))
        assertEquals(d("2027-02-28"), b.due)
        b = b.pay(d("2027-02-28"))
        assertEquals(d("2027-03-31"), b.due)                                      // po lutym wraca na 31
        assertEquals(Paid(d("2027-02-28"), d("2027-02-28"), 1000), b.paid.last())
        assertEquals(bill("2027-01-31", 1), b.undo().undo())
        assertEquals(bill("2027-01-31", 1), bill("2027-01-31", 1).undo())
        assertEquals(d("2028-01-31"), bill("2027-01-31", 12).pay(d("2027-01-01")).due)
        assertEquals(Bill.KEEP, (1..40).fold(bill("2027-01-31", 1)) { x, _ -> x.pay(d("2027-01-01")) }.paid.size)
    }

    /** Przeglad auta zrobiony wczesniej: rok od dnia przegladu. */
    @Test
    fun odDzis() {
        val b = bill("2027-01-31", 12)
        val c = b.pay(d("2027-01-12"), fresh = true)
        assertEquals(d("2028-01-12") to 12, c.due to c.day)
        assertEquals(b, c.undo())
        val feb = b.copy(due = d("2027-02-28"))                                   // dzien 31 przezywa cofniecie
        assertEquals(31, feb.pay(d("2027-02-28")).undo().day)
        assertEquals(listOf("Termin: za 30 dni.", "Termin: za 7 dni."), listOf(1, 24).map { n -> LocalDate.of(2027, 1, n).let { billReminders(listOf(b), 30, it.minusDays(1), it, "Termin").single().second } })
        assertEquals(emptyList(), billReminders(listOf(b), 30, d("2027-01-01"), d("2027-01-02")))
    }

    @Test
    fun jednorazowy() {
        val b = bill("2027-01-10", 0).pay(d("2027-01-09"))
        assertEquals(true, b.done)
        assertEquals(emptyList(), unpaid(listOf(b)))
        assertNull(b.dueIn(YearMonth.of(2027, 1)))
        assertEquals(false, b.undo().done)
    }

    @Test
    fun miesiace() {
        val b = bill("2027-01-31", 2)
        assertEquals(listOf(null, d("2027-01-31"), null, d("2027-03-31"), d("2027-11-30")), listOf(YearMonth.of(2026, 12), YearMonth.of(2027, 1), YearMonth.of(2027, 2), YearMonth.of(2027, 3), YearMonth.of(2027, 11)).map(b::dueIn))
        assertNull(bill("2027-01-31", 0).dueIn(YearMonth.of(2027, 2)))
        assertEquals(b, b.copy(due = d("2027-02-28")).move(d("2027-02-28")).copy(due = b.due))        // bez zmiany terminu dzien 31 zostaje
        assertEquals(5, b.move(d("2027-02-05")).day)
    }

    @Test
    fun kwoty() {
        assertEquals(listOf(12990L, 123450L, 8990L, 5000L, 0L), listOf("129,90", "1 234,50", "89.9 zł", "50", "0").map(::parseMoney))
        assertEquals(List(6) { null }, listOf("", "abc", "1.234,50", "-5", "12,345", "99999999").map(::parseMoney))
        assertEquals("1\u00a0234\u00a0567,05\u00a0zł", money(123456705))
        assertEquals("0,50\u00a0zł", money(50))
        assertEquals(123456705L, parseMoney(money(123456705)))
    }

    @Test
    fun terminy() = assertEquals(listOf("za 3 dni", "jutro", "dziś", "1 dzień po terminie", "12 dni po terminie"), listOf(7, 9, 10, 11, 22).map { billDays(d("2027-01-10"), LocalDate.of(2027, 1, it)) })

    @Test
    fun przypomnienia() {
        val l = listOf(bill("2027-01-10", 1))
        fun on(day: Int, told: Int = day - 1) = billReminders(l, 3, LocalDate.of(2027, 1, told), LocalDate.of(2027, 1, day)).map { it.second }
        assertEquals(emptyList(), on(6))
        assertEquals(listOf("Termin płatności: za 3 dni."), on(7))
        assertEquals(emptyList(), on(8))
        assertEquals(listOf("Termin płatności: dziś."), on(10))
        assertEquals(listOf("Termin minął: 1 dzień po terminie."), on(11))
        assertEquals(emptyList(), on(12))
        assertEquals(listOf("Termin płatności: za 2 dni."), on(8, told = 5))      // tablet byl wylaczony w dniu przypomnienia
        assertEquals(emptyList(), billReminders(l.map { it.pay(d("2027-01-07")) }, 3, d("2027-01-09"), d("2027-01-10")))
    }
}
