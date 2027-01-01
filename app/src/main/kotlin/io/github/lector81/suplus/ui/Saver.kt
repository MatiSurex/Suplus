package io.github.lector81.suplus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Wygaszacz: zegar, zegar z pogoda albo z prognoza. Co minute lekko sie przesuwa, zeby nie wypalic ekranu. */
@Composable
internal fun Saver(ui: UiState) = Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
    val today = ui.now.toLocalDate()
    val days = if (ui.settings.saver == 3) ui.weather?.days.orEmpty().filter { it.date >= today } else emptyList()
    val weather = ui.settings.saver >= 2
    val narrow = LocalNarrow.current
    val size = if (narrow) 170 else if (days.isNotEmpty()) 180 else if (weather) 250 else 300
    val m = ui.now.hour * 60 + ui.now.minute
    val n = unread(ui)
    if (n > 0) Row(Modifier.align(Alignment.TopEnd).padding(36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Bell, null, Modifier.size(34.dp), tint = C.Red)
        Txt("$n", T.s36, C.Red, lines = 1)
    }
    Column(Modifier.offset(((m * 3 % 7 - 3) * 8).dp, ((m * 2 % 5 - 2) * 8).dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Txt("%02d:%02d".format(ui.now.hour, ui.now.minute), T.s60.copy(fontSize = size.sp, lineHeight = size.sp), lines = 1)
        Spacer(Modifier.height(12.dp))
        Txt("${DAYS[ui.now.dayOfWeek.value - 1]}, ${ui.now.dayOfMonth} ${MONTHS[ui.now.monthValue - 1]}", T.s36.copy(fontSize = (size / 7 + 4).sp, lineHeight = (size / 6 + 4).sp), C.Mut, lines = 1)
        if (weather) Line(ui)
        if (days.isNotEmpty()) Row(Modifier.padding(top = 38.dp), horizontalArrangement = Arrangement.spacedBy(if (narrow) 8.dp else 14.dp)) {
            for (d in days.take(5)) Column(
                Modifier.width(if (narrow) 96.dp else 196.dp).background(Color(0xFF0E1419), RoundedCornerShape(20.dp)).padding(vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Txt(if (d.date == today) (if (narrow) "Dziś" else "Dzisiaj") else if (narrow) listOf("pn", "wt", "śr", "cz", "pt", "so", "nd")[d.date.dayOfWeek.value - 1] else DAYS[d.date.dayOfWeek.value - 1], T.s20, C.Mut, lines = 1)
                WeatherIcon(d.sky, true, Modifier.size(70.dp, 52.dp), Color(0xFF0E1419))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Txt("${d.high.roundToInt()}°", T.s24, lines = 1)
                    Txt("${d.low.roundToInt()}°", T.s24, C.Mut, lines = 1)
                }
            }
        }
    }
}

@Composable
private fun Line(ui: UiState) {
    val o = outside(ui)
    val w = ui.weather
    if (ui.settings.city.isEmpty() && o.temp == null) return
    val narrow = LocalNarrow.current
    if (narrow && ui.settings.city.isNotEmpty()) Txt(ui.settings.city, T.s36, modifier = Modifier.padding(top = 34.dp).widthIn(max = 520.dp), lines = 1)
    Row(Modifier.padding(top = if (narrow) 12.dp else 34.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        if (!narrow && ui.settings.city.isNotEmpty()) Txt(ui.settings.city, T.s36.copy(fontSize = 40.sp), modifier = Modifier.widthIn(max = 520.dp), lines = 1)
        if (o.text.isNotEmpty()) Txt(o.text, T.s24.copy(fontSize = 28.sp), C.Mut, lines = 1)
        if (w != null) WeatherIcon(w.sky, w.day, Modifier.size(80.dp, 60.dp), Color.Black)
        else if (o.temp != null) Icon(Icons.Thermo, null, Modifier.size(32.dp, 50.dp), tint = if (o.old == null) C.Blue else C.Mut)
        if (o.temp != null) Txt(degrees(o.temp), T.s36.copy(fontSize = 52.sp), if (o.old == null) C.Fg else C.Mut, lines = 1)
    }
}
