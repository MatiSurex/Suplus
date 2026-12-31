package io.github.lector81.suplus.ui

import io.github.lector81.suplus.core.doorSensors
import io.github.lector81.suplus.core.DoorSensors
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import io.github.lector81.suplus.core.Series
import io.github.lector81.suplus.core.seriesOf
import io.github.lector81.suplus.core.Measure
import io.github.lector81.suplus.core.measuresOf
import io.github.lector81.suplus.core.reorder
import kotlin.math.roundToInt
import io.github.lector81.suplus.core.ItemKind
import io.github.lector81.suplus.core.Boxes
import io.github.lector81.suplus.core.BoxItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import java.time.ZoneId
import java.time.LocalDateTime
import java.time.Instant
import io.github.lector81.suplus.core.funcName
import io.github.lector81.suplus.core.amountText
import io.github.lector81.suplus.core.awayText
import io.github.lector81.suplus.core.Period
import io.github.lector81.suplus.core.CounterRef
import io.github.lector81.suplus.Usage
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lector81.suplus.core.ChannelView
import io.github.lector81.suplus.core.Gate
import io.github.lector81.suplus.core.GateLook
import io.github.lector81.suplus.core.Kind
import io.github.lector81.suplus.core.Op
import io.github.lector81.suplus.core.P
import io.github.lector81.suplus.core.askOf
import io.github.lector81.suplus.core.Part
import io.github.lector81.suplus.core.PartRole
import io.github.lector81.suplus.core.fmt
import io.github.lector81.suplus.core.phaseText
import io.github.lector81.suplus.core.powerText

/** Szary = spokoj, kolor = pracuje, jest otwarte albo alarmuje. */
private fun partColor(p: Part): Color = when {
    !p.online -> C.Mut
    p.role == PartRole.MAIN || p.role == PartRole.AUX -> C.Blue
    !p.active -> C.Mut
    p.role == PartRole.PUMP -> C.Green
    p.role == PartRole.SOURCE -> C.Heat
    p.flood -> C.Red
    else -> C.Orange
}

/** Pomaranczowy wykrzyknik w rogu ikony: brak lacznosci. Obwodka w kolorze kafelka oddziela go od ikony. */
internal fun DrawScope.drawOffline() {
    val u = 1.dp.toPx()
    val x = size.width - 2 * u
    val h = size.height
    drawLine(C.Tile, Offset(x, h - 13 * u), Offset(x, h - u), 7 * u, StrokeCap.Round)
    drawLine(C.Orange, Offset(x, h - 13 * u), Offset(x, h - 6 * u), 3 * u, StrokeCap.Round)
    drawCircle(C.Orange, 1.8f * u, Offset(x, h - 1.5f * u))
}

/** Mala klodka w rogu ikony drzwi: zielona zamknieta albo pomaranczowa z odsunietym kablakiem. */
internal fun DrawScope.drawLock(locked: Boolean) {
    val u = 1.dp.toPx()
    val x = size.width - 14 * u
    val y = size.height - 14 * u
    val color = if (locked) C.Green else C.Orange
    drawRoundRect(C.Tile, Offset(x - 3 * u, y - 5 * u), Size(18 * u, 21 * u), CornerRadius(5 * u))
    drawRoundRect(color, Offset(x, y + 4 * u), Size(12 * u, 9 * u), CornerRadius(2 * u))
    val side = if (locked) 0f else 5 * u
    val bow = Path().apply {
        moveTo(x + 3 * u + side, y + 5 * u)
        lineTo(x + 3 * u + side, y + 1 * u)
        arcTo(Rect(x + 3 * u + side, y - 2 * u, x + 9 * u + side, y + 4 * u), 180f, 180f, false)
        if (locked) lineTo(x + 9 * u, y + 5 * u) else lineTo(x + 9 * u + side, y + 2 * u)
    }
    drawPath(bow, color, style = Stroke(2 * u, cap = StrokeCap.Round))
}

/** Ten sam wykrzyknik tam, gdzie kafelek nie ma ikony: przy nazwie bramy, rolety i termostatu. */
@Composable
internal fun OfflineMark() = Box(Modifier.size(width = 8.dp, height = 20.dp).semantics { contentDescription = "offline" }.drawWithContent { drawOffline() })

/** Ikona przypisanego kanalu. Zostaje takze w spoczynku, a bez lacznosci ma wykrzyknik. */
@Composable
internal fun PartIcon(p: Part, size: Int = 20) {
    val color = partColor(p)
    Box(
        Modifier.size((size + 2).dp).semantics { contentDescription = "${p.name}: ${p.state.lowercase()}" }.drawWithContent {
            drawContent()
            if (!p.online) drawOffline()
        },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.of(p.func), null, Modifier.height(size.dp).widthIn(max = (size + 2).dp), tint = color) }
}

/** Dotkniecie nazwy otwiera szczegoly, a przytrzymanie takze ustawienia kanalu, ktorym mozna sterowac. Pilot trafia w same ikony. */
internal fun Modifier.opens(v: ChannelView, open: (Int) -> Unit): Modifier {
    val parts = v.parts.isNotEmpty()
    return pointerInput(v.id, parts) { detectTapGestures(onLongPress = { open(v.id) }, onTap = { if (parts) open(v.id) }) }
}

/** Same ikony, np. przy rolecie albo zaworze. */
@Composable
internal fun PartIcons(v: ChannelView, open: (Int) -> Unit) {
    if (v.parts.isEmpty()) return
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.ring(shape).clip(shape).clickable(onClickLabel = "szczegóły: ${v.name}") { open(v.id) }.heightIn(min = 36.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { for (p in v.parts) PartIcon(p) }
}

/** Podpis ikony. less: 0 = pelny, 1 = tylko temperatura, 2 = sama ikona. */
private fun caption(p: Part, less: Int): String? {
    val temp = p.temp?.let { fmt("%.1f°", it) }
    return when {
        less == 2 -> null
        less == 1 -> temp
        p.role == PartRole.SOURCE -> null
        p.role == PartRole.AUX -> "${p.label} ${temp ?: "--"}"
        p.role == PartRole.SENSOR && p.online -> "${p.label} ${p.state.lowercase()}"
        else -> p.label
    }
}

/**
 * Dolna linia termostatu: pompa, zrodlo ciepla, dodatkowy termometr i czujnik. Termometr glowny jest juz na kafelku.
 * Gdy podpisy nie mieszcza sie w jednej linii, zostaja temperatury, a jesli i one sa za dlugie - same ikony.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PartLine(v: ChannelView, width: Int, open: (Int) -> Unit) {
    val parts = v.parts.filter { it.role != PartRole.MAIN }
    if (parts.isEmpty()) return
    val shape = RoundedCornerShape(8.dp)
    val style = T.s16.copy(fontSize = 14.sp)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val texts = remember(parts, width, density) {
        fun long(less: Int) = parts.sumOf { p -> 20.0 + (caption(p, less)?.let { 5 + with(density) { measurer.measure(it, style, maxLines = 1).size.width.toDp().value.toDouble() } } ?: 0.0) } + (parts.size - 1) * 16 + 6
        val less = (0..1).firstOrNull { long(it) <= width } ?: 2
        parts.map { caption(it, less) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
        FlowRow(
            Modifier.fillMaxWidth().ring(shape).clip(shape).clickable(onClickLabel = "szczegóły: ${v.name}") { open(v.id) }.padding(vertical = 6.dp, horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for ((p, text) in parts.zip(texts)) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PartIcon(p, 18)
                if (text != null) Txt(text, style, if (p.active) partColor(p) else if (p.role == PartRole.AUX && p.online) C.Fg else C.Mut, lines = 1)
            }
        }
    }
}

/** Okno po przytrzymaniu: stan i historia, wszystko, co jest przypisane do kanalu (pelne nazwy, stany i baterie), i jego ustawienia. */
@Composable
internal fun HoldBox(v: ChannelView, ui: UiState, page: BoxPage?, actions: Asking, close: () -> Unit) {
    var step by remember { mutableStateOf(HoldStep.CARD) }
    val back = { step = HoldStep.CARD }
    Shade({ if (step != HoldStep.CARD) back() else close() }, step = step) {
        val ref = v.chart
        when {
            step == HoldStep.CHART && ref != null -> ChartBox(v, ref, ui, actions, back)
            step == HoldStep.OPENING || step == HoldStep.LOCK -> SensorPick(v, step == HoldStep.LOCK, ui, actions, back)
            else -> HoldCard(v, ui, page, actions, close) { step = it }
        }
    }
}

private enum class HoldStep { CARD, CHART, OPENING, LOCK }

@Composable
private fun HoldCard(v: ChannelView, ui: UiState, page: BoxPage?, actions: Asking, close: () -> Unit, go: (HoldStep) -> Unit) {
    val s = ui.settings
    var moving by remember { mutableStateOf(false) }
    if (moving) {
        val own = ownPage(ui, v)
        return TargetBox(ui, pagesOf(ui).filter { s.pickAny || it.main || it == own }, v, page?.takeIf { p -> Boxes.has(boxesOf(ui, p), BoxItem(ItemKind.CHANNEL, v.id)) }, actions, close)
    }
    DisposableEffect(v.id) {
        if (v.meterRef != null) actions.history(v.id)
        onDispose { actions.history(null) }
    }
    Column(
        Modifier.padding(vertical = 20.dp).width(720.dp).background(C.Card, RoundedCornerShape(28.dp)).keepTaps().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Txt(v.name, T.s24, lines = 2)
            Txt(listOfNotNull(funcName(v.func), v.room?.name).joinToString(" · "), T.s16, C.Mut, lines = 1)
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (v.kind == Kind.GATE || v.kind == Kind.LOCK) Value("Stan", v.state.ifEmpty { "Bez czujnika położenia" })
            else if (v.kind == Kind.READONLY && v.meterRef == null) Value(if (v.online) "Stan" else "Offline", if (v.online) v.state.ifEmpty { "--" } else v.old?.let { "ostatnio ${it.state}" } ?: "--")
            val m = v.meter
            if (v.meterRef == null || v.kind == Kind.SWITCH && v.counter == null) Unit else Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                val tile = ui.forTile(v)
                val order = measuresOf(tile)
                if (order.size > 1) MeasureOrder(tile, order, actions) else m?.power?.let { Value("Moc", powerText(it)) }
                val one = m?.phases?.singleOrNull()
                if (one != null && order.size > 1) Unit else if (one != null) {
                    one.volts?.let { Value("Napięcie", fmt("%.0f V", it)) }
                    one.amps?.let { Value("Natężenie", fmt("%.2f A", it)) }
                } else for (p in m?.phases ?: emptyList()) Value("Faza L${p.number}", phaseText(p, true))
                m?.given?.takeIf { it > 0 }?.let { Value("Energia oddana", fmt("%.2f kWh", it)) }
                History(v, v.meterRef!!, ui.usage[v.meterRef!!.id], s.periods[v.id] ?: Period.TOTAL, ui.now, actions)
            }
            for (p in v.parts) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PartIcon(p, 24)
                Column(Modifier.weight(1f)) {
                    Txt(p.name, T.s20, lines = 2)
                    Txt(describe(p), T.s16, C.Mut, lines = 1)
                }
                BatteryIcon(p.battery, percent = true)
                Txt(p.state.ifEmpty { "--" }, T.s20, if (p.active) partColor(p) else if (p.online && p.temp != null) C.Fg else C.Mut, lines = 1)
            }
            if (v.chart != null) Btn({ go(HoldStep.CHART) }, Modifier.fillMaxWidth().height(52.dp), if (seriesOf(v.chart!!.func)[0] == Series.USE) "Wykres zużycia" else "Wykres")
            // gdy kafelek nie pyta, tylko tutaj jest impuls niezalezny od czujnika
            if (v.kind == Kind.GATE && v.online) Btn({ close(); actions.send(Op.HOLD, v.id) }, Modifier.fillMaxWidth().height(52.dp), "Wyślij impuls")
            if (v.kind != Kind.READONLY) askOf(v.func)?.let { AskChoice(s.asks, P.SUBJECT_CHANNEL, v.id, it, actions) }
            if (v.kind == Kind.GATE && v.id !in s.cloudIcons) LookChoice(v, s.gateLooks[v.id], actions)
            if (v.kind == Kind.LOCK) DoorChoice(v, ui, go)
            if (v.kind != Kind.SHUTTER && v.kind != Kind.HVAC) IconChoice(v, ui, actions)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Txt("Ustawienia kanału", T.s20)
                ChannelSwitches(v, ui, actions)
                // z karty przenosimy na jej boksy i na Dom; na pozostale karty dopiero po wlaczeniu „Dowolne”
                if (!v.child && page != null && !s.layoutLock) Btn({ moving = true }, Modifier.fillMaxWidth().height(52.dp), "Przenieś do boksu...")
            }
        }
        Btn(close, Modifier.fillMaxWidth().height(56.dp), "Gotowe", style = T.s24, bg = C.Acc, fg = C.OnAcc)
    }
}

/** Pomiary gniazdka z licznikiem: przeciaganie albo strzalki (pilot) zmieniaja kolejnosc na kafelku. */
@Composable
private fun MeasureOrder(v: ChannelView, list: List<Pair<Measure, String>>, actions: Actions) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    fun save(l: List<Measure>) = actions.change { s ->
        val all = reorder(v.measures, l)
        s.copy(measures = if (all == Measure.entries.toList()) s.measures - v.id else s.measures + (v.id to all))
    }
    val now by rememberUpdatedState(list.map { it.first })
    val store by rememberUpdatedState(::save)
    var held by remember { mutableStateOf<Measure?>(null) }
    var shift by remember { mutableStateOf(0f) }
    val pitch = with(LocalDensity.current) { 56.dp.toPx() }
    Txt("Na kafelku · przeciągnij za uchwyt, aby zmienić kolejność", T.s16, C.Mut)
    list.forEachIndexed { n, (m, value) ->
        key(m) {
            val lift = held == m
            val shape = RoundedCornerShape(12.dp)
            fun swap(d: Int) = save(list.map { it.first }.toMutableList().apply { add(n + d, removeAt(n)) })
            Row(
                Modifier.fillMaxWidth().zIndex(if (lift) 1f else 0f).graphicsLayer { translationY = if (lift) shift else 0f }.background(C.Btn, shape)
                    .then(if (lift) Modifier.border(2.dp, C.Green, shape) else Modifier).height(48.dp).padding(end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = "przeciągnij: ${m.title}" }.pointerInput(m) {
                        detectDragGestures(onDragStart = { held = m; shift = 0f }, onDragEnd = { held = null }, onDragCancel = { held = null }) { ch, by ->
                            ch.consume()
                            shift += by.y
                            val at = now.indexOf(m)
                            val to = (at + (shift / pitch).roundToInt()).coerceIn(0, now.size - 1)
                            if (at >= 0 && to != at) { shift -= (to - at) * pitch; store(now.toMutableList().apply { add(to, removeAt(at)) }) }
                        }
                    }.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.UpDown, null, Modifier.size(20.dp), tint = C.Mut)
                    Txt(m.title, T.s20, C.Mut, Modifier.weight(1f), lines = 1)
                    Txt(value, T.s20, lines = 1)
                }
                Spacer(Modifier.width(8.dp))
                Btn({ swap(-1) }, Modifier.size(44.dp), icon = Icons.Up, label = "wyżej: ${m.title}", enabled = n > 0, pad = PaddingValues(0.dp))
                Btn({ swap(1) }, Modifier.size(44.dp), icon = Icons.Down, label = "niżej: ${m.title}", enabled = n < list.size - 1, pad = PaddingValues(0.dp))
            }
        }
    }
    Txt("Gdy na kafelku brakuje miejsca, widać tylko pierwszą wartość.", T.s16, C.Mut)
}

/** Stan licznika i zuzycie z historii SUPLA Cloud. Wybrany wiersz widac na kafelku. */
@Composable
private fun History(v: ChannelView, ref: CounterRef, u: Usage?, chosen: Period, now: LocalDateTime, actions: Actions) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Txt("Zużycie · zaznaczone widać na kafelku", T.s16, C.Mut)
    val total = if (v.kind == Kind.SWITCH) v.counter else v.state.ifEmpty { null }
    for (p in Period.entries) {
        val span = u?.spans?.get(p)
        val on = p == chosen
        val shape = RoundedCornerShape(12.dp)
        Row(
            Modifier.fillMaxWidth().ring(shape).clip(shape).background(if (on) C.Acc else C.Btn)
                .clickable(role = Role.RadioButton) { actions.change { it.copy(periods = if (p == Period.TOTAL) it.periods - v.id else it.periods + (v.id to p)) } }.height(48.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val fg = if (on) C.OnAcc else C.Fg
            Txt(p.title, T.s20, fg, lines = 1)
            Txt(span?.since?.let { "od ${awayText(LocalDateTime.ofInstant(Instant.ofEpochSecond(it), ZoneId.systemDefault()), now)}" }.orEmpty(), T.s16, if (on) C.OnAcc else C.Mut, Modifier.weight(1f), lines = 1)
            Txt(if (p == Period.TOTAL) total ?: "--" else span?.value?.let { amountText(ref, it) } ?: if (u == null || u.loading && u.spans.isEmpty()) "..." else "--", T.s20, fg, lines = 1)
        }
    }
    Txt(u?.error?.ifEmpty { null } ?: "Historię zapisuje SUPLA Cloud co 10 minut.", T.s16, if (u?.error.isNullOrEmpty()) C.Mut else C.Orange)
}

/** Nasza ikona, jedna z pasujacych do rodzaju kanalu, albo wlasna, wgrana do SUPLA Cloud. Gotowych ikon SUPLA panel nie uzywa. */
@Composable
private fun IconChoice(v: ChannelView, ui: UiState, actions: Actions) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    val s = ui.settings
    val cloud = v.id in s.cloudIcons
    Txt("Ikona", T.s20)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((own, name) in listOf(false to "OneHome", true to "Własna z SUPLA Cloud")) Btn(
            { actions.change { it.copy(cloudIcons = if (own) it.cloudIcons + v.id else it.cloudIcons - v.id) } }, Modifier.weight(1f).height(52.dp), name, style = T.s16,
            bg = if (own == cloud) C.Acc else C.Btn, fg = if (own == cloud) C.OnAcc else C.Fg, enabled = !own || v.userIcon != 0 || cloud,
        )
    }
    val now = s.tileIcons[v.id]?.takeIf { it in ROOM_ICONS }
    val list = iconsFor(v.func)
    if (!cloud && list.isNotEmpty()) for (row in (listOf(null) + (list + listOfNotNull(now)).distinct()).chunked(9)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (n in row) Btn(
            { actions.change { it.copy(tileIcons = if (n == null) it.tileIcons - v.id else it.tileIcons + (v.id to n)) } }, Modifier.weight(1f).height(56.dp),
            icon = if (n == null) (if (v.look != null) GateIcons.of(v.look, Gate.CLOSED) else Icons.of(v.func)) else ROOM_ICONS.getValue(n).value, iconSize = 26,
            label = if (n == null) "ikona domyślna" else "ikona $n", bg = if (n == now) C.Acc else C.Btn, fg = if (n == now) C.OnAcc else C.Fg, pad = PaddingValues(0.dp),
        )
        repeat(9 - row.size) { Spacer(Modifier.weight(1f)) }
    }
    Txt(
        if (cloud && v.userIcon != 0 && ui.icons[v.userIcon] == null) "Pobieram ikonę z SUPLA Cloud. Do tego czasu widać ikonę OneHome."
        else if (!cloud && now != null && v.kind == Kind.LOCK) "Ta ikona pokazuje stan tylko kolorem. Domyślna, pierwsza na liście, także kształtem."
        else if (v.userIcon == 0) "Własną ikonę wgrasz w ustawieniach kanału w SUPLA Cloud. Gdy ją wgrasz, wybierzesz ją tutaj."
        else "Ikona zmienia tylko wygląd kafelka. Sterowanie zostaje bez zmian.",
        T.s16, C.Mut,
    )
}

/** Baza ikon lewego paska. */
@Composable
internal fun IconBox(title: String, now: String?, close: () -> Unit, reset: (() -> Unit)? = null, pick: (String) -> Unit) = Column(
    Modifier.padding(vertical = 16.dp).width(920.dp).background(C.Card, RoundedCornerShape(28.dp)).keepTaps().padding(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Txt(title, T.s24, modifier = Modifier.weight(1f), lines = 1)
        if (reset != null) Btn(reset, Modifier.height(48.dp), "Domyślna", style = T.s16, enabled = now != null)
    }
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in ROOM_ICONS.keys.chunked(10)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in row) Btn(
                { pick(n) }, Modifier.weight(1f).height(62.dp), icon = ROOM_ICONS.getValue(n).value, iconSize = 30, label = "ikona $n",
                bg = if (n == now) C.Acc else C.Btn, fg = if (n == now) C.OnAcc else C.Fg,
            )
        }
    }
    Btn(close, Modifier.fillMaxWidth().height(48.dp), "Anuluj", style = T.s16, bg = C.Card, fg = C.Mut)
}

/** Furtka i drzwi: ktory czujnik pilnuje otwarcia, a ktory zamka. */
@Composable
private fun DoorChoice(v: ChannelView, ui: UiState, go: (HoldStep) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    val d = ui.settings.doors[v.id] ?: DoorSensors()
    fun name(id: Int, none: String) = if (id == 0) none else ui.channels.firstOrNull { it.id == id }?.name ?: "Kanał $id (niedostępny)"
    Txt(if (v.func == 90) "Czujniki drzwi" else "Czujniki furtki", T.s20)
    for ((step, title, value) in listOf(
        Triple(HoldStep.OPENING, "Otwarcie", name(d.open, "Jak w SUPLA")), Triple(HoldStep.LOCK, "Zamek", name(d.lock, "Brak")),
    )) {
        val shape = RoundedCornerShape(12.dp)
        Row(
            Modifier.fillMaxWidth().ring(shape).clip(shape).background(C.Btn).clickable(role = Role.Button, onClickLabel = "wybierz czujnik: ${title.lowercase()}") { go(step) }.height(52.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Txt(title, T.s20, C.Mut, Modifier.weight(1f), lines = 1)
            Txt(value, T.s20, modifier = Modifier.weight(2f), lines = 1, align = TextAlign.End)
            Icon(Icons.Right, null, Modifier.size(16.dp), tint = C.Mut)
        }
    }
    Txt("Z dwoma czujnikami panel wie, czy ${if (v.func == 90) "drzwi są tylko zamknięte, czy zamknięte" else "furtka jest tylko zamknięta, czy zamknięta"} na klucz. Kłódka na ikonie: zielona to zamek zamknięty, pomarańczowa otwarty.", T.s16, C.Mut)
}

@Composable
private fun SensorPick(v: ChannelView, lock: Boolean, ui: UiState, actions: Actions, back: () -> Unit) {
    val d = ui.settings.doors[v.id] ?: DoorSensors()
    val now = if (lock) d.lock else d.open
    val mine = v.parts.map { it.id }.toSet() - setOf(d.open, d.lock)
    fun set(id: Int) {
        // jeden czujnik nie moze pilnowac obu rzeczy: wybrany gdzie indziej tam znika
        val n = if (lock) DoorSensors(if (d.open == id) 0 else d.open, id) else DoorSensors(id, if (id != 0 && d.lock == id) 0 else d.lock)
        actions.change { it.copy(doors = if (n == DoorSensors()) it.doors - v.id else it.doors + (v.id to n)) }
        back()
    }
    Column(Modifier.padding(vertical = 20.dp).width(720.dp).background(C.Card, RoundedCornerShape(28.dp)).keepTaps().padding(28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            Txt(if (lock) "Czujnik zamka" else "Czujnik otwarcia", T.s24, lines = 1)
            Txt(v.name, T.s16, C.Mut, lines = 1)
        }
        val list = doorSensors(v, ui.channels)
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((id, name, hint, state) in listOf(Four(0, if (lock) "Brak" else "Jak w SUPLA", if (lock) "" else "czujnik przypisany w SUPLA Cloud", "")) + list.map { c ->
                Four(c.id, c.name, listOfNotNull("przypisany w SUPLA".takeIf { c.child || c.id in mine }, c.room?.name).joinToString(" · "), if (c.online) c.state else "Offline")
            }) {
                val on = id == now
                val shape = RoundedCornerShape(12.dp)
                Row(
                    Modifier.fillMaxWidth().ring(shape).clip(shape).background(if (on) C.Acc else C.Btn).clickable(role = Role.RadioButton) { set(id) }.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Txt(name, T.s20, if (on) C.OnAcc else C.Fg, lines = 1)
                        if (hint.isNotEmpty()) Txt(hint, T.s16, if (on) C.OnAcc else C.Mut, lines = 1)
                    }
                    Txt(state, T.s16, if (on) C.OnAcc else C.Mut, lines = 1)
                }
            }
            if (list.isEmpty()) Txt("Na tym koncie nie ma wolnego czujnika otwarcia.", T.s16, C.Mut)
        }
        Txt("Sprawdź stan po prawej. Jeśli jest odwrotny, przytrzymaj kafelek czujnika i włącz „Odwróć czujnik”.", T.s16, C.Mut)
        Btn(back, Modifier.fillMaxWidth().height(52.dp), "Wróć", style = T.s20)
    }
}

private data class Four(val id: Int, val name: String, val hint: String, val state: String)

/** Rodzaj bramy na ikonie; sterowania nie zmienia. */
@Composable
private fun LookChoice(v: ChannelView, own: GateLook?, actions: Actions) = Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Txt("Rodzaj bramy", T.s20)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val shape = RoundedCornerShape(12.dp)
        for (x in listOf<GateLook?>(null) + (GateLook.entries - GateLook.WICKET)) {
            val fg = if (own == x) C.OnAcc else C.Fg
            Column(
                Modifier.weight(if (x == GateLook.WING) 1.35f else 1f).height(76.dp).ring(shape).clip(shape).background(if (own == x) C.Acc else C.Btn)
                    .clickable(role = Role.Button) { actions.change { it.copy(gateLooks = if (x == null) it.gateLooks - v.id else it.gateLooks + (v.id to x)) } }.padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(GateIcons.of(x ?: v.look, Gate.CLOSED), null, Modifier.size(45.dp, 28.dp), tint = fg)
                Txt(x?.title ?: "Jak w SUPLA", T.s16.copy(fontSize = 13.sp), fg, lines = 1)
            }
        }
    }
}

@Composable
private fun Value(name: String, value: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
    Txt(name, T.s20, C.Mut, Modifier.weight(1f), lines = 1)
    Txt(value, T.s20, lines = 1)
}

private fun describe(p: Part): String = when (p.role) {
    PartRole.MAIN -> "Termometr główny"
    PartRole.AUX -> "Termometr dodatkowy: ${p.label.lowercase()}"
    PartRole.PUMP -> "Pompa"
    PartRole.SOURCE -> "Źródło ciepła lub chłodu"
    PartRole.SENSOR -> if (p.label == "Zamek") "Czujnik zamka" else if (p.flood) "Czujnik zalania" else if (p.func == 990) "Czujnik poziomu" else if (p.label == "Czujnik") "Czujnik" else "Czujnik otwarcia"
}
