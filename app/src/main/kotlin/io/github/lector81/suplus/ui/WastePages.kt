package io.github.lector81.suplus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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

private fun dayText(d: LocalDate) = "${DAYS[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"

@Composable
private fun Names(l: List<Waste>, big: Boolean, modifier: Modifier = Modifier) = Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (big) 22.dp else 16.dp)) {
    for (w in l) Row(Modifier.weight(1f, fill = false), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(if (big) 18.dp else 14.dp).background(wasteColor(w), CircleShape))
        Txt(w.title(), if (big) T.s24 else T.s20, lines = 1)
    }
}

/** Kafelek na ekranie Dom: zawsze najblizszy wywoz. */
@Composable
internal fun WasteTile(ui: UiState, open: () -> Unit) {
    val today = ui.now.toLocalDate()
    val next = wasteDays(ui.settings.waste, today).firstOrNull()
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().ring(shape).clip(shape).background(C.Card).clickable(onClickLabel = "otwórz harmonogram") { open() }.heightIn(min = 72.dp).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(ROOM_ICONS.getValue("trash").value, null, Modifier.size(28.dp), tint = next?.let { wasteColor(it.second[0]) } ?: C.TabOff)
        if (next == null) Txt(OVER, T.s20, C.Orange, Modifier.weight(1f))
        else {
            Column(Modifier.width(250.dp)) {
                Txt("NAJBLIŻSZY WYWÓZ", T.s16, C.Mut, lines = 1)
                Txt(dayText(next.first), T.s20, lines = 1)
            }
            Names(next.second, false, Modifier.weight(1f))
            Txt(inDays(next.first, today), T.s24, if (next.first == today) C.Green else C.Fg, lines = 1)
        }
    }
}

@Composable
internal fun WastePage(ui: UiState) {
    val today = ui.now.toLocalDate()
    val days = wasteDays(ui.settings.waste, today)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (days.isEmpty()) return@Column Card("WYWÓZ ŚMIECI") { Txt(OVER, T.s20, C.Orange) }
        val (day, kinds) = days[0]
        Card("NAJBLIŻSZY WYWÓZ") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(dayText(day).replaceFirstChar { it.uppercase() }, T.s36, modifier = Modifier.weight(1f), lines = 1)
                Txt(inDays(day, today), T.s36, if (day == today) C.Green else C.Fg, lines = 1)
            }
            Names(kinds, true)
        }
        if (days.size > 1) Card("NASTĘPNE") {
            for ((d, l) in days.drop(1)) Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Txt(dayText(d), T.s20, modifier = Modifier.width(290.dp), lines = 1)
                Names(l, false, Modifier.weight(1f))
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
