package io.github.lector81.suplus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.lector81.suplus.core.Waste
import io.github.lector81.suplus.core.WasteKind
import io.github.lector81.suplus.core.inDays
import io.github.lector81.suplus.core.kind
import io.github.lector81.suplus.core.title
import io.github.lector81.suplus.core.wasteDays
import java.time.LocalDate

private const val OVER = "Harmonogram się skończył. Wczytaj nowy: Integracje → Wywóz śmieci."

internal fun wasteColor(w: Waste): Color = when (w.kind()) {
    WasteKind.MIXED -> Color(0xFF9AA5AE)
    WasteKind.BIO -> Color(0xFFB5813A)
    WasteKind.GLASS -> Color(0xFF3DBB5E)
    WasteKind.PLASTIC -> Color(0xFFFFD23F)
    WasteKind.PAPER -> Color(0xFF5B8CFF)
    WasteKind.BULKY -> Color(0xFF3FD0D4)
    WasteKind.TEXTILE -> Color(0xFFE05BD0)
    WasteKind.ASH -> Color(0xFF6F7780)
    WasteKind.OTHER -> C.Mut
}

internal fun shortDay(d: LocalDate) = "%d.%02d".format(d.dayOfMonth, d.monthValue)
internal fun dayText(d: LocalDate) = "${DAYS[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"

@Composable
private fun Names(l: List<Waste>, style: TextStyle, modifier: Modifier = Modifier) = Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (style == T.s24) 22.dp else 14.dp)) {
    // zweza sie tylko ostatnia nazwa
    for ((i, w) in l.withIndex()) Row(if (i == l.lastIndex) Modifier.weight(1f, fill = false) else Modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(if (style == T.s24) 18.dp else 14.dp).background(wasteColor(w), CircleShape))
        Txt(w.title(), style, lines = 1)
    }
}

/** Szeroki, niski kafelek na ekranie Dom. */
@Composable
internal fun HomeTile(icon: ImageVector, tint: Color, label: String, modifier: Modifier, open: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier.ring(shape).clip(shape).background(C.Card).clickable(onClickLabel = label) { open() }.height(76.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(icon, null, Modifier.size(28.dp), tint = tint)
        content()
    }
}

/** Nazwy z najblizszego wywozu mieszcza sie w jednej trzeciej ekranu. */
internal fun wasteFits(ui: UiState): Boolean = wasteDays(ui.settings.waste, ui.now.toLocalDate()).firstOrNull()?.second?.let { l -> l.sumOf { it.title().length + 3 } <= 18 } ?: false

/** Kafelek na ekranie Dom: zawsze najblizszy wywoz. [row] = ile kafelkow stoi w wierszu. */
@Composable
internal fun WasteTile(ui: UiState, row: Int, modifier: Modifier = Modifier, open: () -> Unit) {
    val narrow = row > 1
    val today = ui.now.toLocalDate()
    val next = wasteDays(ui.settings.waste, today).firstOrNull()
    HomeTile(ROOM_ICONS.getValue("trash").value, next?.let { wasteColor(it.second[0]) } ?: C.TabOff, "otwórz harmonogram", modifier, open) {
        if (next == null) return@HomeTile Txt(OVER, if (narrow) T.s16 else T.s20, C.Orange, Modifier.weight(1f), lines = 2)
        if (narrow) Column(Modifier.weight(1f)) {
            Txt("WYWÓZ · ${if (row > 2) shortDay(next.first) else dayText(next.first)}", T.s16, C.Mut, lines = 1)
            Names(next.second, T.s16, Modifier.padding(top = 4.dp))
        } else {
            Column(Modifier.width(250.dp)) {
                Txt("NAJBLIŻSZY WYWÓZ", T.s16, C.Mut, lines = 1)
                Txt(dayText(next.first), T.s20, lines = 1)
            }
            Names(next.second, T.s20, Modifier.weight(1f))
        }
        Txt(inDays(next.first, today), if (narrow) T.s20 else T.s24, if (next.first == today) C.Green else C.Fg, lines = 1)
    }
}

@Composable
internal fun WastePage(ui: UiState) {
    val today = ui.now.toLocalDate()
    val days = wasteDays(ui.settings.waste, today)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (days.isEmpty()) return@Column Card("WYWÓZ ŚMIECI") { Txt(OVER, T.s20, C.Orange) }
        val (day, kinds) = days[0]
        val narrow = LocalNarrow.current
        val big = if (narrow) T.s24 else T.s36
        Card("NAJBLIŻSZY WYWÓZ") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(dayText(day).replaceFirstChar { it.uppercase() }, big, modifier = Modifier.weight(1f), lines = 1)
                Txt(inDays(day, today), big, if (day == today) C.Green else C.Fg, lines = 1)
            }
            Names(kinds, if (narrow) T.s20 else T.s24)
        }
        if (days.size > 1) Card("NASTĘPNE") {
            for ((d, l) in days.drop(1)) if (narrow) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Txt(dayText(d), T.s20, lines = 1)
                    Names(l, T.s16)
                }
                Txt(inDays(d, today), T.s16, C.Mut, lines = 1)
            } else Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Txt(dayText(d), T.s20, modifier = Modifier.width(290.dp), lines = 1)
                Names(l, T.s20, Modifier.weight(1f))
                Txt(inDays(d, today), T.s16, C.Mut, lines = 1)
            }
        } else Txt("To ostatni termin w harmonogramie. Wczytaj nowy: Integracje → Wywóz śmieci.", T.s16, C.Mut, Modifier.padding(horizontal = 20.dp))
    }
}

@Composable
internal fun WasteSetup(ui: UiState, actions: Actions) = Card("WYWÓZ ŚMIECI") {
    val s = ui.settings
    Txt("Wczytaj harmonogram z pliku PDF od firmy wywozowej. Panel rozpoznaje tabelę z kolumną „Frakcja” i miesiącami, taką jak w harmonogramach COM-D. Plik jest czytany na tym urządzeniu, bez internetu.", T.s16, C.Mut)
    Btn(actions::pickWaste, Modifier.height(56.dp), if (s.waste.isEmpty()) "Wczytaj harmonogram PDF" else "Wczytaj nowy harmonogram PDF", bg = C.Acc, fg = C.OnAcc)
    if (s.wasteNote.isNotEmpty()) Txt(s.wasteNote, T.s20, C.Orange)
    if (s.waste.isEmpty()) return@Card
    val last = s.waste.flatMap { it.dates }.maxOrNull()
    if (last != null) Txt("Ostatni termin: ${dayText(last)} ${last.year}. Nowy plik zastępuje terminy od swojego pierwszego dnia, więc możesz go wczytać wcześniej.", T.s16, C.Mut)
    Txt("Porównaj terminy z plikiem i wyłącz to, co Ciebie nie dotyczy.", T.s20)
    for (w in s.waste) {
        val next = w.dates.filter { it >= ui.now.toLocalDate() }
        val hint = listOf(w.note, if (next.isEmpty()) "brak kolejnych terminów" else next.take(6).joinToString { "${it.dayOfMonth}.${"%02d".format(it.monthValue)}" } + if (next.size > 6) "..." else "").filter { it.isNotEmpty() }.joinToString(" · ")
        Switch(w.title(), w.on, hint) { v -> actions.change { c -> c.copy(waste = c.waste.map { if (it.name == w.name && it.note == w.note) it.copy(on = v) else it }) } }
    }
    Switch("Kafelek na ekranie Dom", s.wasteHome, "Zawsze pokazuje najbliższy wywóz.") { v -> actions.change { it.copy(wasteHome = v) } }
    Btn({ actions.change { it.copy(waste = emptyList(), wasteNote = "") } }, Modifier.height(48.dp), "Usuń harmonogram", style = T.s16, fg = C.Orange)
}
