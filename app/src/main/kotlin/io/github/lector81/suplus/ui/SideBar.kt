package io.github.lector81.suplus.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import io.github.lector81.suplus.R
import io.github.lector81.suplus.core.Room
import io.github.lector81.suplus.core.Tab
import io.github.lector81.suplus.core.roomIcon
import io.github.lector81.suplus.core.sideOrdered
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

private val ICONS = mapOf(
    Tab.HOME to { Icons.Home }, Tab.GATES to { Icons.Garage }, Tab.SHUTTERS to { Icons.Blind }, Tab.CLIMATE to { Icons.Thermo },
    Tab.LIGHTS to { Icons.Bulb }, Tab.POWER to { Icons.Plug }, Tab.SENSORS to { Icons.Eye }, Tab.OTHER to { Icons.Sliders }, Tab.SCENES to { Icons.Play }, Tab.GROUPS to { Icons.Layers },
    Tab.CAMERAS to { ROOM_ICONS.getValue("camera").value }, Tab.PUMP to { Icons.Flame }, Tab.WASTE to { ROOM_ICONS.getValue("trash").value }, Tab.BILLS to { Icons.Bill }, Tab.CHECKS to { Icons.Todo },
)

/** Pozycja lewego paska: zakladka albo pomieszczenie. */
internal class SideItem(val tab: Tab, val room: Room? = null) {
    val key = if (room != null) "r${room.id}" else tab.name
    val name = room?.name ?: tab.title
    fun icon(own: Map<String, String>): ImageVector = ROOM_ICONS[own[key]]?.value ?: if (room != null) ROOM_ICONS.getValue(roomIcon(name)).value else ICONS.getValue(tab)()
}

internal fun sideItems(tabs: Set<Tab>, rooms: List<Room>, order: List<String>): List<SideItem> =
    sideOrdered(Tab.entries.filter { it != Tab.HOME && it != Tab.PANEL && it in tabs }.map { SideItem(it) } + rooms.map { SideItem(Tab.ROOM, it) }, order) { it.key }

/** Co jest teraz otwarte przy pasku. */
internal class SideEditor {
    var sorting by mutableStateOf(false)
    var menu by mutableStateOf<Pair<Offset?, String>?>(null)
    var icon by mutableStateOf<String?>(null)
    var root: LayoutCoordinates? = null
}

/** Lewy pasek: logo otwiera ustawienia, Dom jest przypiety, reszta sie przewija. */
@Composable
internal fun SideBar(ui: UiState, tab: Tab, room: Int, items: List<SideItem>, editor: SideEditor, actions: Actions, onTab: (Tab, Int) -> Unit) {
    val rooms = items.any { it.room != null }
    val high = if (rooms) 72 else if (items.size > 8) 64 else 72
    val gap = if (high < 72) 4 else 6
    Row(Modifier.width(96.dp).fillMaxHeight().background(C.Side)) {
        Column(Modifier.weight(1f).fillMaxHeight().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val shape = RoundedCornerShape(14.dp)
            Image(
                painterResource(R.drawable.logo), null,
                Modifier.size(52.dp).ring(shape).then(if (tab == Tab.PANEL) Modifier.border(3.dp, C.Green, shape) else Modifier).clip(shape)
                    .clickable(role = Role.Tab, onClickLabel = "ustawienia") { onTab(Tab.PANEL, 0) }.semantics { contentDescription = "Ustawienia" },
            )
            Spacer(Modifier.height(10.dp))
            SideTab(Icons.Home, Tab.HOME.title, tab == Tab.HOME, high, Modifier.ring(shape).clip(shape).clickable(role = Role.Tab) { onTab(Tab.HOME, 0) })
            Box(Modifier.padding(vertical = 5.dp).size(60.dp, 2.dp).background(C.Btn))
            SideList(ui, tab, room, items, high, gap, editor, actions, onTab, Modifier.weight(1f))
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(Color(0xFF222C33)))
    }
}

/** Wysokosc dolnego paska w pionie. */
internal const val BAR = 80

/** Dolny pasek na telefonie w pionie: logo i Dom stoja, reszta przewija sie na boki. Kolejnosc zmienia menu po przytrzymaniu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BottomBar(ui: UiState, tab: Tab, room: Int, items: List<SideItem>, editor: SideEditor, actions: Actions, modifier: Modifier, onTab: (Tab, Int) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val scroll = rememberScrollState()
    val cell = with(LocalDensity.current) { 88.dp.toPx() }
    // wybrana zakladka jest zawsze widoczna, takze gdy otworzyl ja kafelek
    LaunchedEffect(tab, room, items.size) {
        val i = items.indexOfFirst { it.tab == tab && (it.room == null || it.room.id == room) }
        if (i >= 0 && (i * cell < scroll.value || (i + 1) * cell > scroll.value + scroll.viewportSize)) scroll.animateScrollTo(((i + 0.5f) * cell - scroll.viewportSize / 2).toInt().coerceAtLeast(0))
    }
    Column(modifier.fillMaxWidth().height(BAR.dp).background(C.Side)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF222C33)))
        Row(Modifier.fillMaxWidth().weight(1f).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(
                painterResource(R.drawable.logo), null,
                Modifier.size(50.dp).ring(shape).then(if (tab == Tab.PANEL) Modifier.border(3.dp, C.Green, shape) else Modifier).clip(shape)
                    .clickable(role = Role.Tab, onClickLabel = "ustawienia") { onTab(Tab.PANEL, 0) }.semantics { contentDescription = "Ustawienia" },
            )
            Spacer(Modifier.width(8.dp))
            SideTab(Icons.Home, Tab.HOME.title, tab == Tab.HOME, 66, Modifier.ring(shape).clip(shape).clickable(role = Role.Tab) { onTab(Tab.HOME, 0) })
            Box(Modifier.padding(horizontal = 4.dp).size(2.dp, 44.dp).background(C.Btn))
            Row(Modifier.weight(1f).horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (x in items) key(x.key) {
                    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    SideTab(
                        x.icon(ui.settings.sideIcons), x.name, tab == x.tab && (x.room == null || x.room.id == room), 66,
                        Modifier.onGloballyPositioned { place = it }.ring(shape).clip(shape).combinedClickable(role = Role.Tab, onLongClickLabel = "zmień ikonę lub kolejność", onLongClick = {
                            if (ui.settings.layoutLock) actions.say("Układ jest zablokowany. Odblokujesz go w Panel → Wygląd.")
                            else editor.menu = place?.let { c -> editor.root?.localPositionOf(c, Offset.Zero) } to x.key
                        }) { onTab(x.tab, x.room?.id ?: 0) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SideList(ui: UiState, tab: Tab, room: Int, items: List<SideItem>, high: Int, gap: Int, editor: SideEditor, actions: Actions, onTab: (Tab, Int) -> Unit, modifier: Modifier) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val scroll = rememberScrollState()
    val pitch = with(LocalDensity.current) { (high + gap).dp.toPx() }
    val view = constraints.maxHeight
    val keys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    var held by remember { mutableStateOf<String?>(null) }           // przeciagana ikona
    var at by remember { mutableStateOf(0f) }                        // jej gorna krawedz na liscie
    val list by rememberUpdatedState(items)
    fun save(l: List<String>) = actions.change { it.copy(sideOrder = l) }
    fun settle() {
        val from = list.indexOfFirst { it.key == held }
        val to = (at / pitch).roundToInt().coerceIn(0, list.size - 1)
        if (from >= 0 && from != to) save(list.map { it.key }.toMutableList().apply { add(to, removeAt(from)) })
    }
    // przy krawedzi lista przewija sie razem z palcem
    LaunchedEffect(held) {
        while (held != null && isActive) {
            val top = at - scroll.value
            val by = if (top < 0) -8f else if (top + pitch > view) 8f else 0f
            if (by != 0f) { at += scroll.scrollBy(by); settle() }
            delay(16)
        }
    }
    Box(Modifier.fillMaxWidth().verticalScroll(scroll)) {
        Box(Modifier.fillMaxWidth().height((items.size * (high + gap) + 8).dp)) {
            for ((i, x) in items.withIndex()) key(x.key) {
                val lift = held == x.key
                val y by animateDpAsState((i * (high + gap)).dp, label = "miejsce")
                val shape = RoundedCornerShape(14.dp)
                var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
                val menu = { editor.menu = place?.let { c -> editor.root?.localPositionOf(c, Offset(c.size.width.toFloat(), 0f)) } to x.key }
                val press = if (editor.sorting && !keys) Modifier.pointerInput(x.key, pitch) {
                    detectDragGestures(
                        onDragStart = { held = x.key; at = list.indexOfFirst { it.key == x.key } * pitch },
                        onDragEnd = { held = null }, onDragCancel = { held = null },
                    ) { ch, by -> ch.consume(); at = (at + by.y).coerceIn(0f, (list.size - 1) * pitch); settle() }
                } else Modifier.combinedClickable(role = Role.Tab, onLongClickLabel = "zmień ikonę lub kolejność", onLongClick = {
                    if (ui.settings.layoutLock) actions.say("Układ jest zablokowany. Odblokujesz go w Panel → Wygląd.") else menu()
                }) { onTab(x.tab, x.room?.id ?: 0) }
                SideTab(
                    x.icon(ui.settings.sideIcons), x.name,
                    !editor.sorting && tab == x.tab && (x.room == null || x.room.id == room), high,
                    Modifier.align(Alignment.TopCenter).zIndex(if (lift) 1f else 0f).offset(y = if (lift) with(LocalDensity.current) { at.toDp() } else y).onGloballyPositioned { place = it }
                        .then(if (lift) Modifier.shadow(10.dp, shape) else Modifier).ring(shape).clip(shape)
                        .background(if (lift) C.Btn else if (editor.sorting) C.Card else C.Side)
                        .then(if (editor.sorting) Modifier.border(1.5.dp, if (lift) C.Green else C.Blue.copy(alpha = 0.4f), shape) else Modifier).then(press),
                    drag = editor.sorting,
                )
            }
        }
    }
}

/** Tylko ikona i nazwa: odczyty celowo nie pojawiaja sie na pasku. */
@Composable
private fun SideTab(icon: ImageVector, name: String, on: Boolean, high: Int, modifier: Modifier, drag: Boolean = false) {
    val c = if (on || drag) C.Fg else C.TabOff
    Column(
        modifier.size(84.dp, high.dp).then(if (on) Modifier.background(C.Tile) else Modifier).padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.height(24.dp).widthIn(max = 32.dp), tint = c)
        Txt(name, T.s16.copy(fontSize = 14.sp, lineHeight = 16.sp), c, lines = 2, align = TextAlign.Center)
    }
}

/** Okna paska: menu ikony, baza ikon, koniec zmiany kolejnosci i jednorazowa podpowiedz o logo. */
@Composable
internal fun SideDialogs(ui: UiState, items: List<SideItem>, tab: Tab, editor: SideEditor, actions: Actions) {
    val narrow = LocalNarrow.current
    val keys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    editor.menu?.let { (at, k) ->
        val i = items.indexOfFirst { it.key == k }
        fun move(by: Int) = actions.change { s -> s.copy(sideOrder = items.map { it.key }.toMutableList().apply { add(i + by, removeAt(i)) }) }
        if (i < 0) editor.menu = null
        else MenuBox(
            at,
            listOfNotNull(
                Entry(Icons.Pen, "Zmień ikonę") { editor.icon = k },
                Entry(Icons.UpDown, "Zmień kolejność") { editor.sorting = true }.takeIf { !keys && !narrow },
                Entry(if (narrow) Icons.Left else Icons.Up, if (narrow) "W lewo" else "Wyżej") { move(-1) }.takeIf { (keys || narrow) && i > 0 },
                Entry(if (narrow) Icons.Right else Icons.Down, if (narrow) "W prawo" else "Niżej") { move(1) }.takeIf { (keys || narrow) && i < items.size - 1 },
            ),
        ) { editor.menu = null }
    }
    if (narrow) editor.sorting = false
    BackHandler(editor.sorting) { editor.sorting = false }
    if (editor.sorting) Column(
        Modifier.padding(start = 108.dp, top = 148.dp).width(330.dp).background(Color(0xFF223039), RoundedCornerShape(18.dp)).border(1.dp, Color(0xFF3A4953), RoundedCornerShape(18.dp)).keepTaps().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Txt("Przeciągnij ikony w górę albo w dół. Dom zostaje na górze.", T.s16)
        Btn({ editor.sorting = false }, Modifier.fillMaxWidth().height(52.dp), "Gotowe", bg = C.Acc, fg = C.OnAcc)
    }
    editor.icon?.let { k ->
        val x = items.firstOrNull { it.key == k }
        if (x == null) editor.icon = null
        else Shade({ editor.icon = null }) {
            val now = ui.settings.sideIcons[k] ?: x.room?.let { roomIcon(it.name) }
            fun set(name: String?) { actions.change { s -> s.copy(sideIcons = if (name == null) s.sideIcons - k else s.sideIcons + (k to name)) }; editor.icon = null }
            IconBox("Ikona: ${x.name}", now, { editor.icon = null }, { set(null) }.takeIf { k in ui.settings.sideIcons }) { set(it) }
        }
    }
    if (!ui.settings.logoSeen && tab != Tab.PANEL) {
        val shape = RoundedCornerShape(16.dp)
        Box(Modifier.fillMaxSize(), contentAlignment = if (narrow) Alignment.BottomStart else Alignment.TopStart) { Row(
            (if (narrow) Modifier.padding(start = 12.dp, bottom = (BAR + 10).dp) else Modifier.padding(start = 92.dp, top = 16.dp)).shadow(12.dp, shape).background(C.Acc, shape).clip(shape).clickable { actions.change { it.copy(logoSeen = true) } }.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(if (narrow) Icons.Down else Icons.Left, null, Modifier.size(20.dp), tint = C.OnAcc)
            Txt("Ustawienia są pod logo", T.s20, C.OnAcc, lines = 1)
        } }
    }
}
