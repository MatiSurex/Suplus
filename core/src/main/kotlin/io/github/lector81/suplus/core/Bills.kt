package io.github.lector81.suplus.core

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Zaplacona rata: termin, dzien zaplaty i kwota w groszach. */
data class Paid(val due: LocalDate, val on: LocalDate, val cents: Long?)

/**
 * Rachunek. [due] = najblizszy niezaplacony termin, [every] = co ile miesiecy (0 = jednorazowo),
 * [day] = dzien miesiaca z pierwszego terminu, zeby po lutym 31 wrocilo na 31.
 */
data class Bill(val id: Long, val name: String, val cents: Long?, val due: LocalDate, val every: Int, val day: Int = due.dayOfMonth, val paid: List<Paid> = emptyList()) {
    /** Jednorazowy i juz zaplacony. */
    val done get() = every == 0 && paid.isNotEmpty()

    /** [fresh] = nastepny termin liczony od dzis, a nie od poprzedniego terminu, np. po przegladzie auta. */
    fun pay(today: LocalDate, fresh: Boolean = false): Bill {
        val from = if (fresh) copy(day = today.dayOfMonth) else this
        return from.copy(due = nextDue(today, fresh), paid = (paid + Paid(due, today, cents)).takeLast(KEEP))
    }
    fun nextDue(today: LocalDate, fresh: Boolean): LocalDate = if (every == 0) due else if (fresh) copy(day = today.dayOfMonth).next(today) else next(due)
    fun undo() = paid.lastOrNull()?.let { p -> copy(due = p.due, day = if (p.due.dayOfMonth == minOf(day, p.due.lengthOfMonth())) day else p.due.dayOfMonth, paid = paid.dropLast(1)) } ?: this
    fun move(to: LocalDate) = if (to == due) this else copy(due = to, day = to.dayOfMonth)

    private fun next(d: LocalDate): LocalDate = YearMonth.from(d).plusMonths(every.toLong()).let { it.atDay(minOf(day, it.lengthOfMonth())) }

    /** Niezaplacone terminy w miesiacu, takze przyszle powtorzenia. */
    fun dueIn(m: YearMonth): LocalDate? {
        if (done) return null
        var d = due
        while (every > 0 && YearMonth.from(d) < m) d = next(d)
        return d.takeIf { YearMonth.from(it) == m }
    }

    companion object { const val KEEP = 24 }
}

val BILL_EVERY = listOf(1 to "co miesiąc", 2 to "co 2 miesiące", 3 to "co kwartał", 6 to "co pół roku", 12 to "co rok", 0 to "jednorazowo")

val CHECK_EVERY = listOf(12 to "co rok", 24 to "co 2 lata", 36 to "co 3 lata", 60 to "co 5 lat", 6 to "co pół roku", 3 to "co kwartał", 0 to "jednorazowo")

fun unpaid(l: List<Bill>): List<Bill> = l.filter { !it.done }.sortedWith(compareBy({ it.due }, { it.name.lowercase() }))

fun billDays(due: LocalDate, today: LocalDate): String {
    val late = ChronoUnit.DAYS.between(due, today)
    return if (late <= 0) inDays(due, today) else if (late == 1L) "1 dzień po terminie" else "$late dni po terminie"
}

/** Kwota z pola: „1 234,50”, „89.9 zł”. null = to nie jest kwota. */
fun parseMoney(s: String): Long? {
    val m = Regex("(\\d{1,7})(?:[.,](\\d{1,2}))?").matchEntire(s.lowercase().removeSuffix("zł").filterNot { it.isWhitespace() || it == '\u00a0' }) ?: return null
    return m.groupValues[1].toLong() * 100 + m.groupValues[2].padEnd(2, '0').toLong()
}

fun money(cents: Long): String = (cents / 100).toString().reversed().chunked(3).joinToString("\u00a0").reversed() + "," + "%02d".format(cents % 100) + "\u00a0zł"

/** Przypomnienia, ktore wypadly po dniu [told] i najpozniej [today]: [before] dni przed terminem (przy dluzszym takze tydzien), w dniu terminu i dzien po nim. */
fun billReminders(l: List<Bill>, before: Int, told: LocalDate, today: LocalDate, what: String = "Termin płatności"): List<Pair<Bill, String>> = unpaid(l).filter { b ->
    listOf(b.due.minusDays(before.toLong()), b.due.minusDays(minOf(before, 7).toLong()), b.due, b.due.plusDays(1)).any { it > told && it <= today }
}.map { b -> b to if (b.due < today) "Termin minął: ${billDays(b.due, today)}." else "$what: ${inDays(b.due, today)}." }
