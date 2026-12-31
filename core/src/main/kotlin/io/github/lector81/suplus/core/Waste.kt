package io.github.lector81.suplus.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Znak z pliku PDF: [x]..[end] w poziomie i linia tekstu [y], liczone od lewego gornego rogu strony. */
class Glyph(val text: String, val x: Float, val end: Float, val y: Float) { val mid get() = (x + end) / 2 }

/** Rodzaj odpadow z harmonogramu. [note] = dopisek z tabeli, np. zabudowa jednorodzinna; [on] = pokazywany. */
data class Waste(val name: String, val note: String, val dates: List<LocalDate>, val on: Boolean = true)

/** Odczytana tabela. [skipped] = pola z datami, ktorych nie udalo sie zrozumiec: trzeba o nich powiedziec. */
class WastePlan(val list: List<Waste>, val from: LocalDate, val to: LocalDate, val skipped: List<String>)

enum class WasteKind(val title: String) { MIXED("Zmieszane"), BIO("Bio"), GLASS("Szkło"), PLASTIC("Metale i tworzywa"), PAPER("Papier"), BULKY("Wielkogabaryty"), TEXTILE("Tekstylia"), ASH("Popiół"), OTHER("") }

fun Waste.kind(): WasteKind = plain("$name $note").let { t ->
    fun has(vararg w: String) = w.any { it in t }
    when {
        has("wielkogab", "gabaryt") -> WasteKind.BULKY
        has("tekstyl", "odziez") -> WasteKind.TEXTILE
        has("zmiesz") -> WasteKind.MIXED
        has("bio", "zielone") -> WasteKind.BIO
        has("szkl") -> WasteKind.GLASS
        has("tworzyw", "metal", "plastik") -> WasteKind.PLASTIC
        has("papier") -> WasteKind.PAPER
        has("popiol") -> WasteKind.ASH
        else -> WasteKind.OTHER
    }
}

fun Waste.title(): String = kind().title.ifEmpty { name.replaceFirstChar { it.uppercase() } }

/** Najblizsze dni wywozu, liczac od [today]; w kazdym rodzaje bez powtorzen. */
fun wasteDays(list: List<Waste>, today: LocalDate): List<Pair<LocalDate, List<Waste>>> =
    list.filter { it.on }.flatMap { w -> w.dates.filter { it >= today }.map { it to w } }.groupBy({ it.first }, { it.second }).toSortedMap().map { (d, l) -> d to l.distinctBy { it.title() } }

fun inDays(day: LocalDate, today: LocalDate): String = when (val n = ChronoUnit.DAYS.between(today, day)) { 0L -> "dziś"; 1L -> "jutro"; else -> "za $n dni" }

/** Nowy harmonogram zastepuje stary od swojego pierwszego dnia, wiec plik na nastepny rok mozna wczytac wczesniej. */
fun mergeWaste(old: List<Waste>, plan: WastePlan): List<Waste> {
    val left = old.map { w -> w.copy(dates = w.dates.filter { it < plan.from }) }
    val fresh = plan.list.map { n ->
        val o = left.firstOrNull { it.name == n.name && it.note == n.note }
        if (o == null) n else n.copy(dates = (o.dates + n.dates).distinct().sorted(), on = o.on)
    }
    return fresh + left.filter { o -> o.dates.isNotEmpty() && fresh.none { it.name == o.name && it.note == o.note } }
}

private val MONTH = Regex("(sty|lut|mar|kwi|maj|cze|lip|sie|wrz|paz|lis|gru)[a-z]*\\.?(20\\d\\d)")
private val MONTHS = listOf("sty", "lut", "mar", "kwi", "maj", "cze", "lip", "sie", "wrz", "paz", "lis", "gru")
private val DAYS = Regex("\\d{1,2}(-[A-Za-z]+)?(,\\d{1,2}(-[A-Za-z]+)?)*")

/**
 * Tabela „Frakcja | Częstotliwość | ... | wrz 2026 | paź 2026 ...” (m.in. COM-D). Naglowki sa wysrodkowane, wiec z ich srodkow wynikaja granice kolumn.
 * null = na zadnej stronie nie ma takiej tabeli.
 */
fun readWaste(pages: List<List<Glyph>>): WastePlan? {
    val list = ArrayList<Waste>()
    val skipped = ArrayList<String>()
    var from: LocalDate? = null
    var to: LocalDate? = null
    for (page in pages) {
        val inked = page.filter { it.text.isNotBlank() }
        val head = lines(inked).firstNotNullOfOrNull { l -> header(l)?.let { l[0].y to it } } ?: continue
        val (top, h) = head
        for (m in h.months) {
            if (from == null || m.first < from) from = m.first
            m.first.plusMonths(1).minusDays(1).let { if (to == null || it > to!!) to = it }
        }
        val below = page.filter { it.y > top + 3 }
        // wiersze wyznacza kolumna z nazwa frakcji; stopka jest daleko pod tabela
        val rows = ArrayList<Float>()
        for (l in lines(below.filter { it.text.isNotBlank() && it.mid in h.name })) {
            if (rows.isNotEmpty() && l[0].y - rows.last() > 2.5f * (rows[0] - top)) break
            rows += l[0].y
        }
        val reach = (rows.zipWithNext { a, b -> b - a }.minOrNull() ?: 14f) * 0.5f
        for (y in rows) {
            val row = below.filter { kotlin.math.abs(it.y - y) < reach }
            fun cell(r: ClosedFloatingPointRange<Float>) = row.filter { it.mid in r }.sortedBy { it.x }.joinToString("") { it.text }.replace(Regex("\\s+"), " ").trim()
            val name = cell(h.name)
            val dates = ArrayList<LocalDate>()
            for ((first, r) in h.months) {
                val t = cell(r).replace(Regex("\\([^)]*\\)?"), "").replace(" ", "")
                if (t.isEmpty()) continue
                val days = if (DAYS.matches(t)) t.split(',').map { it.takeWhile(Char::isDigit).toInt() } else emptyList()
                if (days.isEmpty() || days.any { it !in 1..first.lengthOfMonth() }) skipped += "$name, ${MONTHS[first.monthValue - 1]} ${first.year}"
                else dates += days.map(first::withDayOfMonth)
            }
            if (dates.isNotEmpty()) list += Waste(name, cell(h.note), dates.distinct().sorted())
        }
    }
    if (list.isEmpty()) return null
    // przy dwoch wierszach tej samej frakcji zabudowa wielorodzinna (bloki) jest na poczatku wylaczona
    val houses = list.filter { "jednorodzin" in plain(it.note) }.map { it.name }.toSet()
    return WastePlan(list.map { if (it.name in houses && "wielorodzin" in plain(it.note)) it.copy(on = false) else it }, from!!, to!!, skipped)
}

private class Header(val name: ClosedFloatingPointRange<Float>, val note: ClosedFloatingPointRange<Float>, val months: List<Pair<LocalDate, ClosedFloatingPointRange<Float>>>)

private fun lines(l: List<Glyph>): List<List<Glyph>> {
    val out = ArrayList<MutableList<Glyph>>()
    for (g in l.sortedBy { it.y }) if (out.isNotEmpty() && g.y - out.last()[0].y < 3f) out.last() += g else out += mutableListOf(g)
    return out
}

private fun header(line: List<Glyph>): Header? {
    val l = line.sortedBy { it.x }
    val at = ArrayList<Glyph>()                               // litera tekstu -> znak na stronie
    // „|” rozdziela naglowki, zeby „cze” z „Częstotliwość” nie zlaczylo sie z rokiem z nastepnej kolumny
    val text = buildString {
        for ((i, g) in l.withIndex()) {
            if (i > 0 && g.x - l[i - 1].end > 5) { append('|'); at += g }
            for (c in plain(g.text)) if (!c.isWhitespace()) { append(c); at += g }
        }
    }
    fun center(r: IntRange) = (at[r.first].x + at[r.last].end) / 2
    val name = Regex("frakcja").find(text)?.range ?: return null
    val months = MONTH.findAll(text).map { m -> LocalDate.of(m.groupValues[2].toInt(), MONTHS.indexOf(m.groupValues[1]) + 1, 1) to center(m.range) }.toList()
    if (months.isEmpty()) return null
    val half = if (months.size > 1) (months[1].second - months[0].second) / 2 else 90f
    val cols = months.map { (d, c) -> d to (c - half)..(c + half) }.map { (d, r) -> d to r }
    // od pierwszego miesiaca w lewo: srodek naglowka i prawa krawedz daja lewa krawedz
    val between = listOf("czestotliwosc", "dzien", "tydz.").mapNotNull { w -> text.indexOf(w, name.last).takeIf { it >= 0 }?.let { it until it + w.length } }
    var edge = if (months.size > 1) cols[0].second.start else (at[maxOf(0, MONTH.find(text)!!.range.first - 2)].end + 2)
    var note = edge..edge
    for ((i, r) in between.withIndex().reversed()) {
        val before = at[(between.getOrNull(i - 1) ?: name).last].end
        // gdy kolumny nie przylegaja do siebie, granica jest w polowie odstepu miedzy naglowkami
        val left = (2 * center(r) - edge).takeIf { it >= before } ?: ((before + at[r.first].x) / 2)
        note = left..edge
        edge = left
    }
    val c = center(name)
    return Header((2 * c - edge)..edge, note, cols)
}
