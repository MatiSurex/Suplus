package io.github.lector81.suplus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.lector81.suplus.Hour
import io.github.lector81.suplus.core.fmt
import java.time.Duration
import java.time.LocalDate
import kotlin.math.roundToInt

private val SHORT = listOf("pn", "wt", "śr", "cz", "pt", "so", "nd")

/** Prognoza na tydzien: dni do wyboru, a pod nimi wszystkie godziny wybranego dnia naraz, bez przewijania. */
@Composable
internal fun ForecastBox(ui: UiState, close: () -> Unit) = Shade(close) {
    val narrow = LocalNarrow.current
    val today = ui.now.toLocalDate()
    val now = ui.now.withMinute(0).withSecond(0).withNano(0)
    val hours = ui.weather?.hours.orEmpty().filter { it.at >= now }.groupBy { it.at.toLocalDate() }
    val days = ui.weather?.days.orEmpty().filter { it.date in hours }
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    val day = days.firstOrNull { it.date == picked } ?: days.firstOrNull()
    Column(
        Modifier.width(1180.dp).background(C.Card, RoundedCornerShape(28.dp)).keepTaps().verticalScroll(rememberScrollState()).padding(if (narrow) 18.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f)) {
                Txt(ui.settings.city, T.s24, lines = 1)
                if (day != null) {
                    val rain = hours.getValue(day.date).mapNotNull { it.rain }.sum()
                    Txt("${DAYS[day.date.dayOfWeek.value - 1]}, ${day.date.dayOfMonth} ${MONTHS[day.date.monthValue - 1]}" + if (rain >= 0.1) " · opady ${fmt("%.1f", rain)} mm" else " · bez opadów", T.s16, C.Mut, lines = 1)
                }
            }
            if (day?.rise != null && day.set != null) {
                val long = Duration.between(day.rise, day.set).toMinutes()
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(if (narrow) 12.dp else 20.dp)) { SunTime(day.rise, true); SunTime(day.set, false) }
                    if (long > 0) Txt("dzień ${long / 60} h ${long % 60} min", T.s16.copy(fontSize = T.s16.fontSize * 0.9f), C.Mut, lines = 1)
                }
            }
            Btn(close, Modifier.size(52.dp), icon = Icons.Close, label = "Zamknij")
        }
        if (day == null) {
            Txt("Prognoza jeszcze się nie pobrała. Sprawdź połączenie z internetem.", T.s20, C.Mut)
            return@Column
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (narrow) 6.dp else 10.dp)) {
            for (d in days) {
                val shape = RoundedCornerShape(14.dp)
                val on = d == day
                Column(
                    Modifier.weight(1f).ring(shape).clip(shape).background(if (on) C.Btn else C.Tile).then(if (on) Modifier.border(2.dp, C.Acc, shape) else Modifier)
                        .clickable(role = Role.Tab) { picked = d.date }.semantics { selected = on }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Txt(if (d.date == today) "Dziś" else if (narrow) SHORT[d.date.dayOfWeek.value - 1] else DAYS[d.date.dayOfWeek.value - 1], T.s16, C.Mut, lines = 1)
                    WeatherIcon(d.sky, true, Modifier.size(40.dp, 30.dp), if (on) C.Btn else C.Tile)
                    if (narrow) { Txt("${d.high.roundToInt()}°", T.s16, lines = 1); Txt("${d.low.roundToInt()}°", T.s16, C.Mut, lines = 1) }
                    else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Txt("${d.high.roundToInt()}°", T.s20, lines = 1); Txt("${d.low.roundToInt()}°", T.s20, C.Mut, lines = 1) }
                }
            }
        }
        val line = if (narrow) 6 else 12
        for (row in hours.getValue(day.date).chunked(line)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (h in row) HourCell(h, h.at == now, Modifier.weight(1f))
            if (row.size < line) for (i in row.size until line) Spacer(Modifier.weight(1f))
        }
        Txt("Procenty to szansa opadów. Wiatr w km/h.", T.s16, C.Mut)
    }
}

@Composable
private fun HourCell(h: Hour, now: Boolean, modifier: Modifier) = Column(
    modifier.background(C.Tile, RoundedCornerShape(12.dp)).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
) {
    val small = T.s16.copy(fontSize = T.s16.fontSize * 0.9f)
    Txt(if (now) "Teraz" else "%d:00".format(h.at.hour), small, if (now) C.Green else C.Mut, lines = 1)
    WeatherIcon(h.sky, h.day, Modifier.size(40.dp, 30.dp), C.Tile)
    Txt("${h.temp.roundToInt()}°", T.s20, lines = 1)
    Txt(h.chance?.let { "$it%" } ?: "–", small, if ((h.chance ?: 0) >= 30) C.Blue else C.Mut, lines = 1)
    Txt(h.wind?.let { "${it.roundToInt()} km/h" } ?: "–", small, C.Mut, lines = 1)
}
