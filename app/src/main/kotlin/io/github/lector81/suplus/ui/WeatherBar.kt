package io.github.lector81.suplus.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lector81.suplus.Sky
import io.github.lector81.suplus.core.Old
import io.github.lector81.suplus.core.fmt
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal class Outside(val temp: Double?, val old: Old?, val text: String)

/** Temperatura i opis: wlasny termometr, potem pogoda, na koncu ostatni odczyt termometru. */
internal fun outside(ui: UiState): Outside {
    val out = ui.channels.firstOrNull { it.id == ui.settings.outdoor }
    val w = ui.weather
    val own = out?.temp
    val old = if (own == null && w == null) out?.old else null
    return Outside(own ?: w?.temp ?: old?.temp, old, w?.text ?: if (old != null) seenText(old, ui.now) else if (own != null) "na zewnątrz" else "")
}

internal fun degrees(t: Double) = fmt("%.1f°", if (abs(t) < 0.05) 0.0 else t)

/** Nazwa z kilku wyrazow w dwoch mozliwie rownych liniach. */
fun cityLines(name: String): String {
    val w = name.trim().split(Regex("\\s+"))
    if (w.size < 2) return name.trim()
    return (1 until w.size).map { w.take(it).joinToString(" ") to w.drop(it).joinToString(" ") }
        .minBy { maxOf(it.first.length, it.second.length) }.let { "${it.first}\n${it.second}" }
}

/**
 * Miasto, opis pogody, ikona i temperatura na srodku wolnego miejsca. Temperatura jest z pogody, chyba ze wskazano wlasny termometr;
 * gdy ten milczy, wraca temperatura z pogody. Gdy brakuje miejsca, znika opis, a potem wschod i zachod slonca.
 */
@Composable
fun WeatherBar(ui: UiState, modifier: Modifier, open: () -> Unit = {}) {
    val w = ui.weather
    val o = outside(ui)
    val old = o.old
    val temp = o.temp
    val text = o.text
    val city = cityLines(ui.settings.city)
    val two = '\n' in city
    val long = city.lines().maxOf { it.length } > 14
    val size = if (two) (if (long) 24 else 30) else if (long) 28 else 36

    val sun = w?.days?.firstOrNull { it.date == ui.now.toLocalDate() }
    // bez wybranego miasta nie ma prognozy, wiec nie ma czego otwierac
    val tap = if (city.isEmpty()) Modifier else RoundedCornerShape(14.dp).let { Modifier.ring(it).clip(it).clickable(onClickLabel = "Prognoza godzinowa", role = Role.Button, onClick = open) }
    Layout(modifier = modifier.then(tap), content = {
        Box { if (city.isNotEmpty()) Txt(city, T.s36.copy(fontSize = size.sp, lineHeight = (size * 1.2f).sp), lines = 2, align = TextAlign.Center) }
        Box { if (text.isNotEmpty()) Txt(text, T.s24, C.Mut, lines = 1) }
        Box {
            if (w != null) WeatherIcon(w.sky, w.day, Modifier.size(64.dp, 48.dp))
            else if (temp != null) Icon(Icons.Thermo, null, Modifier.size(28.dp, 44.dp), tint = if (old == null) C.Blue else C.Mut)
        }
        Box { if (temp != null) Txt(degrees(temp), T.s36.copy(fontSize = 46.sp), if (old == null) C.Fg else C.Mut, lines = 1) }
        Box { if (sun?.rise != null && sun.set != null) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { SunTime(sun.rise, true); SunTime(sun.set, false) } }
    }) { m, c ->
        val gaps = listOf(36.dp, 14.dp, 12.dp, 22.dp).map { it.roundToPx() }
        val want = m.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        fun total(use: List<Int>) = use.sumOf { want[it] } + use.dropLast(1).sumOf { gaps[it] }
        val all = m.indices.filter { want[it] > 0 }
        val use = listOf(all, all - 1, all - 4).firstOrNull { total(it) <= c.maxWidth } ?: (all - 1 - 4)
        val room = c.maxWidth - (total(use) - (if (0 in use) want[0] else 0))
        val p = use.map { it to m[it].measure(Constraints()) }
        val height = p.maxOfOrNull { it.second.height } ?: 0
        val k = if (want[0] > 0) (room.toFloat() / want[0]).coerceIn(0.5f, 1f) else 1f      // dluga nazwa maleje, zamiast sie urywac
        fun wide(i: Int, w: Int) = if (i == 0) (w * k).toInt() else w
        layout(c.maxWidth, height) {
            var x = (c.maxWidth - p.sumOf { wide(it.first, it.second.width) } - use.dropLast(1).sumOf { gaps[it] }).coerceAtLeast(0) / 2
            for ((i, b) in p) {
                if (i == 0) b.placeWithLayer(x, (height - b.height) / 2) {
                    scaleX = k
                    scaleY = k
                    transformOrigin = TransformOrigin(0f, 0.5f)
                } else b.place(x, (height - b.height) / 2)
                x += wide(i, b.width) + gaps.getOrElse(i) { 0 }
            }
        }
    }
}

/** Godzina wschodu (zolte, strzalka w gore) albo zachodu (pomaranczowe, w dol). */
@Composable
internal fun SunTime(at: LocalTime, up: Boolean) {
    val time = "%d:%02d".format(at.hour, at.minute)
    Row(
        Modifier.semantics { contentDescription = (if (up) "Wschód" else "Zachód") + " słońca" }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(Modifier.size(24.dp, 22.dp)) {
            val c = if (up) C.Yellow else C.Orange
            val u = size.width / 24
            fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(c, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), 1.8f * u, StrokeCap.Round)
            drawArc(c, 180f, 180f, true, Offset(6 * u, 11 * u), Size(12 * u, 12 * u))
            line(1f, 20.5f, 23f, 20.5f)
            line(1.5f, 14f, 3.5f, 14.8f)
            line(22.5f, 14f, 20.5f, 14.8f)
            line(12f, 1f, 12f, 8f)
            val (tip, wing) = if (up) 1f to 4f else 8f to 5f
            line(9f, wing, 12f, tip)
            line(15f, wing, 12f, tip)
        }
        Txt(time, T.s16, lines = 1)
    }
}

/** Wlasne rysunki pogody w polu 64 x 48. */
@Composable
fun WeatherIcon(sky: Sky, day: Boolean, modifier: Modifier, back: Color = C.Bg) = Canvas(modifier) {
    scale(size.width / 64f, size.height / 48f, Offset.Zero) {
        when (sky) {
            Sky.CLEAR -> if (day) sun(32f, 24f, 1f) else moon(32f, 24f, 1f)
            Sky.PARTLY -> {
                if (day) sun(44f, 16f, 0.72f, behind = true) else moon(45f, 15f, 0.72f)
                translate(2f, 11f) { scale(0.82f, 0.82f, Offset.Zero) { cloud(back, 3f); cloud(C.Blue) } }
            }
            Sky.CLOUDY -> cloud(C.Blue)
            Sky.FOG -> for ((i, l) in listOf(18f to 46f, 10f to 54f, 14f to 50f, 20f to 42f).withIndex()) line(C.Mut, l.first, 10f + 10 * i, l.second, 10f + 10 * i)
            Sky.RAIN, Sky.SNOW, Sky.STORM -> {
                translate(6f, -3f) { scale(0.8f, 0.8f, Offset.Zero) { cloud(C.Blue) } }
                when (sky) {
                    Sky.RAIN -> for (x in listOf(20f, 32f, 44f)) line(C.Blue, x + 1.5f, 36f, x - 2f, 45f)
                    Sky.SNOW -> for ((x, y) in listOf(19f to 37f, 32f to 41f, 45f to 37f, 25f to 46f, 39f to 46f)) drawCircle(C.Fg, 2.3f, Offset(x, y))
                    else -> drawPath(Path().apply { moveTo(35f, 25f); lineTo(25f, 38f); lineTo(32f, 38f); lineTo(28f, 48f); lineTo(41f, 34f); lineTo(33.5f, 34f); lineTo(38f, 25f); close() }, C.Yellow)
                }
            }
        }
    }
}

private fun DrawScope.line(color: Color, x1: Float, y1: Float, x2: Float, y2: Float, width: Float = 3.4f) =
    drawLine(color, Offset(x1, y1), Offset(x2, y2), width, StrokeCap.Round)

/** behind = za chmura, ktora zaslania promienie z lewej i z dolu. */
private fun DrawScope.sun(x: Float, y: Float, k: Float, behind: Boolean = false) {
    drawCircle(C.Yellow, 10f * k, Offset(x, y))
    for (i in 0 until 8) {
        if (behind && i in 2..4) continue
        val a = Math.PI * i / 4
        val dx = cos(a).toFloat()
        val dy = sin(a).toFloat()
        line(C.Yellow, x + dx * 15.5f * k, y + dy * 15.5f * k, x + dx * 20.5f * k, y + dy * 20.5f * k, 3.6f * k)
    }
}

internal fun DrawScope.moon(x: Float, y: Float, k: Float, color: Color = C.Yellow) {
    fun disc(cx: Float, cy: Float, r: Float) = Path().apply { addOval(Rect(Offset(cx, cy), r)) }
    drawPath(Path.combine(PathOperation.Difference, disc(x, y, 17f * k), disc(x + 9f * k, y - 7f * k, 14.5f * k)), color)
}

/** grow > 0: wiekszy cien w kolorze tla, ktory oddziela chmure od slonca. */
internal fun DrawScope.cloud(color: Color, grow: Float = 0f) {
    drawCircle(color, 11f + grow, Offset(17f, 31f))
    drawCircle(color, 15f + grow, Offset(31f, 22f))
    drawCircle(color, 11.5f + grow, Offset(47f, 30.5f))
    drawRoundRect(color, Offset(8f - grow, 24f - grow), Size(49f + 2 * grow, 18f + 2 * grow), CornerRadius(9f + grow))
}
