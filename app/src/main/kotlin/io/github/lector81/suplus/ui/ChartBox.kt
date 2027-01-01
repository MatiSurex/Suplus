package io.github.lector81.suplus.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lector81.suplus.ChartData
import io.github.lector81.suplus.core.ChannelView
import io.github.lector81.suplus.core.ChartKey
import io.github.lector81.suplus.core.CounterRef
import io.github.lector81.suplus.core.Range
import io.github.lector81.suplus.core.Series
import io.github.lector81.suplus.core.chartTicks
import io.github.lector81.suplus.core.chartUnit
import io.github.lector81.suplus.core.chartValue
import io.github.lector81.suplus.core.dayShort
import io.github.lector81.suplus.core.monthShort
import io.github.lector81.suplus.core.rangeText
import io.github.lector81.suplus.core.seriesOf
import io.github.lector81.suplus.core.slotText
import io.github.lector81.suplus.core.tickText
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs

/** Wykres z historii SUPLA Cloud: zuzycie w slupkach, temperatura i wilgotnosc jako linia. */
@Composable
internal fun ChartBox(v: ChannelView, ref: CounterRef, ui: UiState, actions: Actions, close: () -> Unit) {
    var range by remember { mutableStateOf(Range.DAY) }
    var back by remember { mutableStateOf(0) }               // o ile okresow wstecz
    val key = ChartKey(ref.id, range, back)
    val kinds = seriesOf(ref.func)
    var kind by remember { mutableStateOf(kinds[0]) }
    DisposableEffect(key) {
        actions.chart(ref to key)
        onDispose { actions.chart(null) }
    }
    var phase by remember { mutableStateOf(0) }              // 0 = razem
    val all = ui.charts[key]
    val data = if (phase == 0) all else all?.copy(lines = all.phases[phase].orEmpty())
    val values = data?.lines?.get(kind)
    val given = data?.lines?.get(Series.GIVEN)
    var chosen by remember(key, kind, phase, all?.edges) { mutableStateOf<Int?>(null) }
    val narrow = LocalNarrow.current
    val series = @Composable {
        if (given != null) for ((color, name) in listOf(C.Green to "Pobrana", C.Blue to "Oddana")) {
            Box(Modifier.size(14.dp).background(color, RoundedCornerShape(4.dp)))
            Txt(name, T.s16, lines = 1)
            Box(Modifier.width(4.dp))
        }
        if (kinds.size > 1) for (k in kinds) Choice(k.title, k == kind, 150) { kind = k }
        if (all?.phases.orEmpty().isNotEmpty() || phase != 0) {
            Choice("Razem", phase == 0, if (narrow) 76 else 92) { phase = 0 }
            for (n in 1..3) if (phase == n || n in all?.phases.orEmpty()) Choice("L$n", phase == n, if (narrow) 52 else 64) { phase = n }
        }
    }
    Column(
        Modifier.padding(vertical = 16.dp).width(1120.dp).background(C.Card, RoundedCornerShape(28.dp)).keepTaps().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Txt(v.name, T.s24, lines = 1)
                val per = if (kind != Series.USE) "" else if (range == Range.DAY) " na godzinę" else if (range == Range.YEAR) " na miesiąc" else " na dzień"
                Txt((if (given != null) "Energia" else kind.title) + per + chartUnit(ref, kind).let { if (it.isEmpty()) "" else " · $it" }, T.s16, C.Mut, lines = 1)
            }
            if (!narrow) for (r in Range.entries) Choice(r.title, r == range, 92) { range = r; back = 0 }
        }
        if (narrow) Flow(8.dp) { for (r in Range.entries) Choice(r.title, r == range, 92) { range = r; back = 0 } }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn({ back++ }, Modifier.size(56.dp, 48.dp), icon = Icons.Left, label = "wcześniejszy okres", enabled = back < 400, pad = PaddingValues(0.dp))
            Txt(rangeText(range, back, ui.now.toLocalDate()), T.s20, modifier = Modifier.width(200.dp), lines = 1, align = TextAlign.Center)
            Btn({ back-- }, Modifier.size(56.dp, 48.dp), icon = Icons.Right, label = "późniejszy okres", enabled = back > 0, pad = PaddingValues(0.dp))
            if (!narrow) { Box(Modifier.weight(1f)); series() }
        }
        if (narrow) Flow(8.dp) { series() }
        // na niskim ekranie maleje tylko wykres, zeby przyciski i podpisy zostaly widoczne
        Box(Modifier.weight(1f, fill = false).fillMaxWidth().height(380.dp), contentAlignment = Alignment.Center) {
            if (values != null && values.any { it != null }) Plot(ref, kind, range, data, values, given, ui.now, chosen) { chosen = it }
            else Txt(
                data?.error?.ifEmpty { null } ?: if (data == null) "Pobieram historię z SUPLA Cloud..." else "Brak zapisów z tego okresu w SUPLA Cloud.",
                T.s20, if (data?.error.isNullOrEmpty()) C.Mut else C.Orange,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt(if (values == null || data == null) " " else readout(ref, kind, range, data, values, ui.now, chosen), T.s20, lines = 2)
            Txt(
                if (values != null && !data?.error.isNullOrEmpty()) data!!.error + " Wykres może być nieaktualny."
                else "Dotknij wykresu, aby zobaczyć wartość. Historię zapisuje SUPLA Cloud co 10 minut.",
                T.s16, if (values != null && !data?.error.isNullOrEmpty()) C.Orange else C.Mut, lines = if (narrow) 2 else 1,
            )
        }
        Btn(close, Modifier.fillMaxWidth().height(52.dp), "Wróć", style = T.s24, bg = C.Acc, fg = C.OnAcc)
    }
}

@Composable
private fun Choice(text: String, on: Boolean, width: Int, click: () -> Unit) =
    Btn(click, Modifier.size(width.dp, 48.dp), text, style = T.s16, pad = PaddingValues(horizontal = 4.dp), bg = if (on) C.Acc else C.Btn, fg = if (on) C.OnAcc else C.Fg)

/** Wybrany punkt albo podsumowanie calego okresu. */
private fun readout(ref: CounterRef, kind: Series, p: Range, d: ChartData, values: List<Double?>, now: LocalDateTime, chosen: Int?): String {
    val bars = kind == Series.USE
    fun at(i: Int) = slotText(d.edges[i], d.edges[i + 1], p, bars, now, ZoneId.systemDefault())
    fun text(x: Double) = chartValue(ref, kind, x)
    val given = d.lines[Series.GIVEN]
    if (given != null) {
        if (chosen != null && chosen in values.indices) return at(chosen) + ": " + if (values[chosen] == null && given[chosen] == null) "brak zapisu" else "pobrana ${text(values[chosen] ?: 0.0)}, oddana ${text(given[chosen] ?: 0.0)}"
        fun top(l: List<Double?>) = l.withIndex().filter { it.value != null }.maxByOrNull { it.value!! }?.let { "${text(it.value!!)}, ${at(it.index)}" } ?: "--"
        return "Razem pobrana: ${text(values.sumOf { it ?: 0.0 })}, najwięcej ${top(values)}\nRazem oddana: ${text(given.sumOf { it ?: 0.0 })}, najwięcej ${top(given)}"
    }
    if (chosen != null && chosen in values.indices) return at(chosen) + ": " + (values[chosen]?.let(::text) ?: "brak zapisu")
    val known = values.withIndex().filter { it.value != null }
    if (known.isEmpty()) return " "
    val max = known.maxBy { it.value!! }
    val min = known.minBy { it.value!! }
    val avg = known.sumOf { it.value!! } / known.size
    return if (bars) "Razem: ${text(known.sumOf { it.value!! })} · Średnio: ${text(avg)} · Najwięcej: ${text(max.value!!)}, ${at(max.index)}"
    else "Od ${text(min.value!!)}, ${at(min.index)}, do ${text(max.value!!)}, ${at(max.index)} · Średnio: ${text(avg)}"
}

@Composable
private fun Plot(ref: CounterRef, kind: Series, p: Range, d: ChartData, values: List<Double?>, given: List<Double?>?, now: LocalDateTime, chosen: Int?, choose: (Int?) -> Unit) {
    val bars = kind == Series.USE
    val color = when (kind) { Series.USE -> C.Green; Series.GIVEN -> C.Blue; Series.TEMP -> C.Heat; Series.HUM -> C.Blue; Series.VALUE -> C.Yellow }
    val known = values.filterNotNull()
    val ticks = remember(values, given) { chartTicks(given?.maxOf { it ?: 0.0 }?.let { -it } ?: known.min(), known.max(), bars) }
    val step = ticks[1] - ticks[0]
    val measurer = rememberTextMeasurer()
    val style = T.s16.copy(fontSize = 14.sp, lineHeight = 17.sp, color = C.Mut)
    val n = values.size
    val about = readout(ref, kind, p, d, values, now, null)
    val shape = RoundedCornerShape(12.dp)
    Canvas(
        Modifier.fillMaxSize().ring(shape).semantics { contentDescription = "wykres: $about" }
            .onKeyEvent { e ->
                val by = if (e.key == Key.DirectionLeft) -1 else if (e.key == Key.DirectionRight) 1 else 0
                val to = (chosen ?: if (by < 0) n else -1) + by
                if (by == 0 || to !in 0 until n) false else { if (e.type == KeyEventType.KeyDown) choose(to); true }
            }
            .focusable()
            .pointerInput(values) {
                val left = LEFT.dp.toPx()
                fun pick(x: Float) = choose(((x - left) / (size.width - left) * n).toInt().coerceIn(0, n - 1))
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pick(down.position.x)
                    down.consume()
                    while (true) {
                        val e = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!e.pressed) break
                        pick(e.position.x)
                        e.consume()
                    }
                }
            },
    ) {
        val left = LEFT.dp.toPx()
        val top = 10.dp.toPx()
        val bottom = size.height - 30.dp.toPx()
        val w = (size.width - left) / n
        fun y(v: Double) = bottom - ((v - ticks.first()) / (ticks.last() - ticks.first())).toFloat() * (bottom - top)
        fun x(i: Int) = left + (i + 0.5f) * w
        for (t in ticks) {
            drawLine(if (t == if (bars) 0.0 else ticks.first()) C.Btn else C.Line, Offset(left, y(t)), Offset(size.width, y(t)), 1.dp.toPx())
            val l = measurer.measure(tickText(if (bars) abs(t) else t, step), style, maxLines = 1)
            drawText(l, topLeft = Offset(left - 10.dp.toPx() - l.size.width, y(t) - l.size.height / 2))
        }
        // godziny co 3, dni i miesiace pod kazdym slupkiem, a gdy brakuje miejsca, co kilka
        var free = 0f
        for (i in 0 until n) {
            val t = Instant.ofEpochSecond(d.edges[i]).atZone(ZoneId.systemDefault()).toLocalDateTime()
            val text = when {
                p == Range.DAY -> if (t.minute == 0 && t.hour % 3 == 0) "${t.hour}:00" else null
                p == Range.YEAR -> if (bars || t.dayOfMonth == 1) monthShort(t) else null
                bars || t.hour < (d.edges[1] - d.edges[0]) / 3600 -> if (p == Range.WEEK) dayShort(t) else "${t.dayOfMonth}.${"%02d".format(t.monthValue)}"
                else -> null
            } ?: continue
            val l = measurer.measure(text, style, maxLines = 1)
            val mid = if (bars) x(i) else left + i * w
            val at = mid - l.size.width / 2
            if (at < free || at < left - 20.dp.toPx() || at + l.size.width > size.width + 2) continue
            if (!bars) drawLine(C.Line, Offset(mid, bottom), Offset(mid, bottom + 5.dp.toPx()), 1.dp.toPx())
            drawText(l, topLeft = Offset(at, bottom + 9.dp.toPx()))
            free = at + l.size.width + 22.dp.toPx()
        }
        if (bars) {
            val wide = minOf(w - 2.dp.toPx(), 56.dp.toPx())
            for ((i, v) in values.withIndex()) if (v != null && v > 0) {
                val up = minOf(y(v), y(0.0) - 1.dp.toPx())
                val r = CornerRadius(minOf(4.dp.toPx(), y(0.0) - up))
                val bar = Path().apply { addRoundRect(RoundRect(Rect(x(i) - wide / 2, up, x(i) + wide / 2, y(0.0)), topLeft = r, topRight = r)) }
                drawPath(bar, if (chosen == null || chosen == i) color else color.copy(alpha = 0.45f))
            }
            given?.forEachIndexed { i, v ->
                if (v == null || v <= 0) return@forEachIndexed
                val zero = y(0.0) + 2.dp.toPx()                  // odstep miedzy pobrana i oddana
                val down = maxOf(y(-v), zero + 1.dp.toPx())
                val r = CornerRadius(minOf(4.dp.toPx(), down - zero))
                val bar = Path().apply { addRoundRect(RoundRect(Rect(x(i) - wide / 2, zero, x(i) + wide / 2, down), bottomLeft = r, bottomRight = r)) }
                drawPath(bar, if (chosen == null || chosen == i) C.Blue else C.Blue.copy(alpha = 0.45f))
            }
        } else {
            val line = Path()
            for ((i, v) in values.withIndex()) if (v != null) {
                if (values.getOrNull(i - 1) == null) line.moveTo(x(i), y(v)) else line.lineTo(x(i), y(v))
                if (values.getOrNull(i - 1) == null && values.getOrNull(i + 1) == null) drawCircle(color, 2.dp.toPx(), Offset(x(i), y(v)))
            }
            drawPath(line, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        if (chosen != null && chosen in 0 until n && !bars) {
            drawLine(C.Mut, Offset(x(chosen), top), Offset(x(chosen), bottom), 1.dp.toPx())
            values[chosen]?.let {
                drawCircle(C.Card, 8.dp.toPx(), Offset(x(chosen), y(it)))
                drawCircle(color, 6.dp.toPx(), Offset(x(chosen), y(it)))
            }
        }
    }
}

private const val LEFT = 64
