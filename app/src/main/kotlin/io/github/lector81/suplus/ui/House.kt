package io.github.lector81.suplus.ui

import io.github.lector81.suplus.core.sideOrdered
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.activity.compose.BackHandler
import io.github.lector81.suplus.core.Boxes
import io.github.lector81.suplus.core.HomeBox
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.lector81.suplus.Camera
import io.github.lector81.suplus.Shot
import io.github.lector81.suplus.consoleAddress
import io.github.lector81.suplus.core.NibeReg
import io.github.lector81.suplus.core.PumpLink
import io.github.lector81.suplus.core.PumpState
import io.github.lector81.suplus.core.fmt
import io.github.lector81.suplus.core.hostOnly
import io.github.lector81.suplus.core.nibeWork
import java.time.ZoneId

// ---------------- Kamery UniFi Protect ----------------

@Composable
internal fun CamerasPage(ui: UiState, actions: Actions, live: Boolean, open: (String) -> Unit) {
    val c = ui.cameras
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (c.error.isNotEmpty()) ConsoleError(ui, actions)
        if (c.list.isEmpty() && c.error.isEmpty()) Txt("Czekam na kamery z konsoli UniFi...", T.s24, C.Mut, Modifier.padding(20.dp))
        val columns = if (c.list.size == 1) 1 else if (c.list.size <= 4) 2 else 3
        for (row in camerasOf(ui).chunked(columns)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for (x in row) CameraTile(x, c.shots[x.id], ui, live, Modifier.weight(1f)) { open(x.id) }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Kamery w kolejnosci uzytkownika. */
internal fun camerasOf(ui: UiState): List<Camera> = sideOrdered(ui.cameras.list, ui.settings.camOrder) { it.id }
/** Te, ktore maja byc na ekranie Dom; ile z nich widac, zalezy jeszcze od wielkosci boksu. */
internal fun camerasForHome(ui: UiState): List<Camera> = if (ui.settings.showsCamerasHome) camerasOf(ui).filter { it.id !in ui.settings.camOff } else emptyList()

/** Ile kamer pokazuje boks: po jednej na kolumne, a w wyzszym w kilku rzedach. */
internal fun camerasIn(b: HomeBox) = b.w * maxOf(1, b.h / Boxes.CAMERA_H)

/** Kamery w boksie na ekranie Dom, w takim ukladzie, zeby obrazy byly jak najwieksze. */
@Composable
internal fun CamerasGrid(ui: UiState, max: Int, slot: CameraSlot) = BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
    val list = camerasForHome(ui).take(max)
    if (list.isEmpty()) return@BoxWithConstraints
    val gap = 12f
    fun wide(columns: Int): Float {
        val rows = (list.size + columns - 1) / columns
        return minOf((maxWidth.value - gap * (columns - 1)) / columns, (maxHeight.value - gap * (rows - 1)) / rows * 16 / 9)
    }
    val columns = (1..list.size).maxBy(::wide)
    Column(verticalArrangement = Arrangement.spacedBy(gap.dp)) {
        for (row in list.chunked(columns)) Row(horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
            for (x in row) CameraTile(x, ui.cameras.shots[x.id], ui, slot.live, Modifier.width(wide(columns).dp)) { slot.open(x.id) }
        }
    }
}

@Composable
private fun ConsoleError(ui: UiState, actions: Actions) = Column(
    Modifier.fillMaxWidth().background(C.Card, RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Txt(ui.cameras.error, T.s20, C.Orange)
    if (ui.cameras.changed) {
        Txt("Potwierdź tylko wtedy, gdy wiesz, dlaczego się zmienił, np. po wymianie albo resecie konsoli. Inaczej ktoś może podszywać się pod nią i przejąć klucz API.", T.s16, C.Mut)
        Btn(actions::trustConsole, Modifier.height(52.dp), "Zaufaj nowemu certyfikatowi", fg = C.Orange)
    }
}

private fun age(ui: UiState, s: Shot): Long = (ui.now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() - s.at) / 1000

@Composable
private fun CameraTile(c: Camera, shot: Shot?, ui: UiState, live: Boolean, modifier: Modifier, open: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier.aspectRatio(16f / 9f).ring(shape).clip(shape).background(C.Tile).clickable(role = Role.Button, onClickLabel = "powiększ") { open() }.semantics { contentDescription = "Kamera ${c.name}" },
        contentAlignment = Alignment.Center,
    ) { CameraImage(c, shot, ui, live, ContentScale.Crop) }
}

/** Obraz z podpisem. Klatka starsza niz 20 s ma podany wiek, zeby nikt nie wzial jej za obraz na zywo. */
@Composable
private fun CameraImage(c: Camera, shot: Shot?, ui: UiState, live: Boolean, scale: ContentScale) = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    var film by remember { mutableStateOf(false) }
    if (film) Unit
    else if (shot != null) Image(shot.image, null, Modifier.fillMaxSize(), contentScale = scale)
    else Icon(ROOM_ICONS.getValue("camera").value, null, Modifier.size(48.dp), tint = C.TabOff)
    val url = ui.cameras.streams[c.id]
    val source = ui.live
    if (live && !ui.camerasRest && c.online && url != null && source != null) LiveVideo(url, source.sockets, { film = it; source.playing(c.id, it) }) { source.failed(c.id, it) }
    Row(Modifier.align(Alignment.BottomStart).padding(14.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(horizontal = 14.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Txt(c.name, T.s16, modifier = Modifier.weight(1f, fill = false), lines = 1)
        val old = shot?.let { age(ui, it) } ?: 0
        if (!c.online) Txt("offline", T.s16, C.Orange, lines = 1)
        else if (film) Txt("na żywo", T.s16, C.Green, lines = 1)
        else if (old > 20) Txt(if (old < 120) "sprzed $old s" else "sprzed ${old / 60} min", T.s16, C.Orange, lines = 1)
        else if (c.id in ui.cameras.trouble) Txt("zdjęcia", T.s16, C.Orange, lines = 1)
    }
}

/** Jedna kamera na prawie calym ekranie. */
@Composable
internal fun CameraBox(id: String, ui: UiState, actions: Actions, close: () -> Unit) = Shade(close) {
    val c = ui.cameras.list.firstOrNull { it.id == id }
    Column(Modifier.width(1120.dp).keepTaps(), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f, fill = false).aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp)).background(C.Bg)) {
            if (c != null) CameraImage(c, ui.cameras.shots[id], ui, true, ContentScale.Fit)
        }
        if (ui.cameras.error.isNotEmpty()) ConsoleError(ui, actions)
        else ui.cameras.trouble[id]?.let { Txt("Film nie działa: $it", T.s16, C.Orange) }
        Btn(close, Modifier.width(320.dp).height(56.dp), "Zamknij")
    }
}

/** Kamera, ktora zobaczyla ruch, na calym ekranie. Dotkniecie zamyka. */
@Composable
internal fun MotionScreen(id: String, ui: UiState, close: () -> Unit) {
    BackHandler(onBack = close)
    val c = ui.cameras.list.firstOrNull { it.id == id }
    Box(Modifier.fillMaxSize().background(Color.Black).clickable(remember { MutableInteractionSource() }, null, onClickLabel = "zamknij", onClick = close).semantics { contentDescription = "Ruch: ${c?.name ?: "kamera"}" }) {
        if (c != null) CameraImage(c, ui.cameras.shots[id], ui, true, ContentScale.Fit)
        Txt("Wykryto ruch", T.s24, C.Orange, Modifier.align(Alignment.TopStart).padding(20.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(horizontal = 20.dp, vertical = 10.dp), lines = 1)
    }
}

@Composable
internal fun CamerasSetup(ui: UiState, actions: Actions) = Card("KAMERY UNIFI PROTECT") {
    val s = ui.settings
    var host by rememberSaveable { mutableStateOf(s.camHost) }
    var key by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf("") }
    val save = {
        wrong = when {
            consoleAddress(host) == null -> "Wpisz adres konsoli, np. 192.168.1.1."
            key.isBlank() && s.camKey.isEmpty() -> "Wklej klucz API."
            else -> ""
        }
        if (wrong.isEmpty()) {
            val next = key.trim().ifEmpty { s.camKey }
            actions.change { it.copy(camHost = host.trim(), camKey = next) }
            key = ""
            actions.say(if (s.camHome) "Zapisano. Kamery są na ekranie Dom i w zakładce Kamery." else "Zapisano. Kamery są w zakładce Kamery.")
        }
    }
    Txt("Panel łączy się z konsolą w sieci domowej (np. UDM, UNVR albo Cloud Key), bez chmury Ubiquiti. Klucz utworzysz w ustawieniach konsoli, w części Integrations.", T.s16, C.Mut)
    Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Field("Adres konsoli", host, KeyboardType.Uri) { host = it }
        Field(if (s.camKey.isEmpty()) "Klucz API" else "Klucz API (zapisany, wpisz tylko nowy)", key, KeyboardType.Password, save) { key = it }
        if (wrong.isNotEmpty()) Txt(wrong, T.s20, C.Red)
        else if (ui.cameras.error.isNotEmpty()) Txt(ui.cameras.error, T.s20, C.Orange)
        Buttons(s.camHost.isNotEmpty(), save) { host = ""; key = ""; actions.change { it.copy(camHost = "", camKey = "") } }
    }
    Switch("Kamery na ekranie Dom", s.camHome, "Boks z kamerami, gdy konsola jest połączona. Jego szerokość zależy od liczby kamer. Przesuniesz go i powiększysz jak inne boksy.") { v -> actions.change { it.copy(camHome = v) } }
    if (s.camHome && ui.cameras.list.isNotEmpty()) {
        Txt("Kolejność kamer i miejsce na ekranie Dom", T.s20)
        CameraRows(ui, actions)
    }
    Switch("Na żywo przy przyciemnionym ekranie", s.camDim, "Wyłącz na urządzeniu, które działa na baterii. Kamery stają wtedy na ostatnim zdjęciu i ruszają po dotknięciu ekranu.") { v -> actions.change { it.copy(camDim = v) } }
    Line("Powiadamiaj o ruchu", "Kamera z ekranu Dom powiększy się na 15 sekund, a z pozostałych przyjdzie samo powiadomienie. Najwyżej jedno na minutę z każdej kamery.") {
        for ((v, name) in listOf("Nie", "Każdy ruch", "Osoby i pojazdy").withIndex()) Btn({
            actions.change { it.copy(camMotion = v) }
            if (v > 0 && s.camAway) actions.allowReminders(false)
        }, Modifier.height(48.dp), name, style = T.s16, bg = if (v == s.camMotion) C.Acc else C.Btn, fg = if (v == s.camMotion) C.OnAcc else C.Fg, pad = PaddingValues(horizontal = 18.dp))
    }
    if (s.camMotion > 0) {
        if (s.hasCameras && ui.motion.state.isNotEmpty()) Txt(ui.motion.state, T.s16, if (ui.motion.ok) C.Green else C.Orange)
        Switch("Także przy zamkniętym panelu", s.camAway, "Działa w domowej sieci. Android pokazuje wtedy stałe powiadomienie „Kamery”, a telefon zużywa trochę więcej baterii.") { v ->
            actions.change { it.copy(camAway = v) }
            if (v) actions.allowReminders(false)
        }
        Allow(ui, s.camAway, actions, "Bez zgody Androida o ruchu dowiesz się tylko z otwartego panelu.")
    }
    Txt("Obraz jest na żywo, bez dźwięku. Panel włącza do tego w konsoli strumień RTSPS. Zanim film ruszy albo gdy się przerwie, widać zdjęcia. Klucz zostaje na tym tablecie i nie trafia do kopii wyglądu.", T.s16, C.Mut)
}

@Composable
private fun Buttons(used: Boolean, save: () -> Unit, remove: () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Btn(save, Modifier.width(220.dp).height(56.dp), "Zapisz", bg = C.Acc, fg = C.OnAcc)
    if (used) Btn(remove, Modifier.width(160.dp).height(56.dp), "Usuń", fg = C.Red)
}

// ---------------- Pompa ciepla NIBE ----------------

private fun degrees(v: Double?): String = if (v == null) "—" else fmt("%.1f", v) + "°"

@Composable
internal fun PumpPage(ui: UiState, actions: Actions) {
    val p = ui.pump
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth().background(C.Card, RoundedCornerShape(20.dp)).padding(24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Icon(Icons.Flame, null, Modifier.size(40.dp), tint = if (p.link != PumpLink.OK) C.TabOff else if (p.raw[NibeReg.PRIORITY] in setOf(20, 30)) C.Heat else C.Mut)
            Column(Modifier.weight(1f)) {
                Txt(when (p.link) { PumpLink.OK -> nibeWork(p.raw[NibeReg.PRIORITY]); PumpLink.SILENT -> "Brak odpowiedzi"; else -> "Łączenie z pompą..." }, T.s36, lines = 1)
                Txt(if (p.link == PumpLink.SILENT) "${p.error} Sprawdź adres i czy w ESPHome w „source” jest adres tego tabletu." else "NIBE ${p.model}".trim(), T.s16, C.Mut)
            }
            if (p.alarm != 0) Txt("Alarm ${p.alarm}", T.s24, C.Red, lines = 1)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Card("TEMPERATURY") {
                    Reading("Na zewnątrz", degrees(p[NibeReg.OUTDOOR]))
                    if (p.raw[NibeReg.ROOM] != null) Reading("W domu", degrees(p[NibeReg.ROOM]))
                    Reading("Ciepła woda, góra", degrees(p[NibeReg.HOT_WATER_TOP]))
                    Reading("Ciepła woda, ładowanie", degrees(p[NibeReg.HOT_WATER_LOAD]))
                    Reading("Zasilanie", degrees(p[NibeReg.SUPPLY] ?: p[NibeReg.EXTERNAL_SUPPLY]))
                    Reading("Zasilanie obliczone", degrees(p[NibeReg.CALCULATED_SUPPLY]))
                    Reading("Powrót", degrees(p[NibeReg.RETURN]))
                }
                Card("PRACA") {
                    p[NibeReg.COMPRESSOR]?.let { Reading("Sprężarka", if (it == 0.0) "stoi" else fmt("%.0f", it) + " Hz") }
                    Reading("Grzałka", p[NibeReg.HEATER]?.let { if (it == 0.0) "wyłączona" else fmt("%.2f", it) + " kW" } ?: "—")
                    Reading("Stopniominuty", p[NibeReg.DEGREE_MINUTES]?.let { fmt("%.0f", it) } ?: "—")
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Card("OGRZEWANIE") { if (p.byRoom) Target("Temperatura w domu", NibeReg.ROOM_TARGET, 5, p, actions) { degrees(it / 10.0) } else Target("Przesunięcie krzywej", NibeReg.HEAT_OFFSET, 1, p, actions) { if (it > 0) "+$it" else "$it" } }
                Card("CIEPŁA WODA") {
                    Txt("Tryb", T.s20)
                    Picks(NibeReg.HOT_WATER_MODE, listOf(0 to "Oszczędny", 1 to "Normalny", 2 to "Luksusowy"), p, actions)
                    if (p.raw[NibeReg.HOT_WATER_MODE] == 4 && p.link == PumpLink.OK) Txt("Teraz działa Smart Control.", T.s16, C.Mut)
                    Txt("Dogrzej na chwilę", T.s20)
                    Picks(NibeReg.LUX, listOf(0 to "Wyłącz", 1 to "3 h", 2 to "6 h", 3 to "12 h", 4 to "Jednorazowo"), p, actions)
                }
            }
        }
    }
}

@Composable
private fun Reading(name: String, value: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Txt(name, T.s20, C.Mut, Modifier.weight(1f), lines = 1)
    Txt(value, T.s20, lines = 1)
}

/** Wartosc idzie do pompy dopiero po „Ustaw”, bo kazdy zapis trwa kilka sekund. */
@Composable
private fun ColumnScope.Target(title: String, r: NibeReg, step: Int, p: PumpState, actions: Actions, text: (Int) -> String) {
    val now = if (p.link == PumpLink.OK) p.raw[r] else null
    var draft by remember(now) { mutableStateOf<Int?>(null) }
    val v = draft ?: now
    val free = now != null && p.busy == null
    Line(title) {
        Btn({ draft = (v!! - step).coerceAtLeast(r.min) }, Modifier.size(56.dp), "−", label = "$title: mniej", style = T.s24, enabled = free, pad = PaddingValues(0.dp))
        Txt(v?.let(text) ?: "—", T.s24, if (draft != null && draft != now) C.Yellow else C.Fg, Modifier.width(90.dp), lines = 1, align = TextAlign.Center)
        Btn({ draft = (v!! + step).coerceAtMost(r.max) }, Modifier.size(56.dp), "+", label = "$title: więcej", style = T.s24, enabled = free, pad = PaddingValues(0.dp))
    }
    val d = draft
    if (p.busy == r) Txt("Czekam na potwierdzenie z pompy...", T.s16, C.Yellow)
    else if (d != null && d != now) Btn({ actions.pump(r, d); draft = null }, Modifier.fillMaxWidth().height(52.dp), "Ustaw ${text(d)}", bg = C.Acc, fg = C.OnAcc)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Picks(r: NibeReg, list: List<Pair<Int, String>>, p: PumpState, actions: Actions) {
    val now = if (p.link == PumpLink.OK) p.raw[r] else null
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((v, name) in list) Btn(
            { if (v != now) actions.pump(r, v) }, Modifier.height(52.dp), name, style = T.s16, enabled = now != null && p.busy == null,
            bg = if (v == now) C.Acc else C.Btn, fg = if (v == now) C.OnAcc else C.Fg, pad = PaddingValues(horizontal = 18.dp),
        )
    }
    if (p.busy == r) Txt("Czekam na potwierdzenie z pompy...", T.s16, C.Yellow)
}

@Composable
internal fun PumpSetup(ui: UiState, actions: Actions) = Card("POMPA CIEPŁA NIBE") {
    val s = ui.settings
    var host by rememberSaveable { mutableStateOf(s.pumpHost) }
    var wrong by remember { mutableStateOf(false) }
    val save = {
        val h = hostOnly(host)
        wrong = h.isEmpty()
        if (!wrong) { host = h; actions.change { it.copy(pumpHost = h) } }
    }
    Txt("Pompa NIBE z włączonym modułem MODBUS40 i bramka ESP32 z ESPHome (elupus/esphome-nibe) w tej samej sieci. Home Assistant nie jest potrzebny.", T.s16, C.Mut)
    Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Field("Adres bramki, np. 192.168.1.50", host, KeyboardType.Uri, save) { host = it }
        val p = ui.pump
        if (wrong) Txt("Wpisz adres bramki, np. 192.168.1.50.", T.s20, C.Red)
        else if (s.pumpHost.isNotEmpty()) when (p.link) {
            PumpLink.OK -> Txt("Połączono ${p.model}".trim(), T.s20, C.Green)
            PumpLink.SILENT -> Txt(p.error, T.s20, C.Orange)
            else -> Txt("Łączenie z pompą...", T.s20, C.Yellow)
        }
        Buttons(s.pumpHost.isNotEmpty(), save) { host = ""; actions.change { it.copy(pumpHost = "") } }
    }
    Txt("W konfiguracji ESPHome dopisz adres tego tabletu do listy „source” i ustaw mu w routerze stały adres. Porty to 9999 i 10000. Alarm pompy pojawi się w powiadomieniach, gdy panel jest na ekranie.", T.s16, C.Mut)
}
