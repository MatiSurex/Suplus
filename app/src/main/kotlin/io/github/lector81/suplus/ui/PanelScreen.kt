package io.github.lector81.suplus.ui

import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import io.github.lector81.suplus.core.Bill
import io.github.lector81.suplus.MotionState
import io.github.lector81.suplus.ChartData
import io.github.lector81.suplus.ShareState
import io.github.lector81.suplus.SyncState
import androidx.compose.ui.geometry.Offset
import io.github.lector81.suplus.core.unpaid
import io.github.lector81.suplus.core.CounterRef
import io.github.lector81.suplus.core.withPeriod
import io.github.lector81.suplus.core.Period
import io.github.lector81.suplus.Usage
import androidx.compose.ui.graphics.ImageBitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lector81.suplus.CamerasState
import io.github.lector81.suplus.LiveSource
import io.github.lector81.suplus.R
import io.github.lector81.suplus.core.NibeReg
import io.github.lector81.suplus.core.PumpState
import io.github.lector81.suplus.Settings
import io.github.lector81.suplus.CitySearch
import io.github.lector81.suplus.Weather
import io.github.lector81.suplus.SpeechStatus
import io.github.lector81.suplus.TabletBattery
import io.github.lector81.suplus.UpdateState
import io.github.lector81.suplus.VoiceState
import io.github.lector81.suplus.Warning
import io.github.lector81.suplus.core.Away
import io.github.lector81.suplus.core.ChannelView
import io.github.lector81.suplus.core.Ask
import io.github.lector81.suplus.core.Kind
import io.github.lector81.suplus.core.P
import io.github.lector81.suplus.core.askOfGroup
import io.github.lector81.suplus.core.Link
import io.github.lector81.suplus.core.LinkStatus
import io.github.lector81.suplus.core.Op
import io.github.lector81.suplus.core.HvacMode
import io.github.lector81.suplus.core.ChartKey
import io.github.lector81.suplus.core.Group
import io.github.lector81.suplus.core.Mic
import io.github.lector81.suplus.core.Notice
import io.github.lector81.suplus.core.Room
import io.github.lector81.suplus.core.Scene
import io.github.lector81.suplus.core.Tab
import io.github.lector81.suplus.core.VoiceCommand
import io.github.lector81.suplus.core.VoiceReply
import io.github.lector81.suplus.core.channelsFor
import io.github.lector81.suplus.core.channelsIn
import io.github.lector81.suplus.core.fmt
import io.github.lector81.suplus.core.hiddenAway
import io.github.lector81.suplus.core.ordered
import io.github.lector81.suplus.core.roomsOf
import io.github.lector81.suplus.core.visibleTabs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDateTime
import java.time.ZoneId

data class UiState(
    val settings: Settings,
    val link: LinkStatus,
    val channels: List<ChannelView>,
    val warnings: List<Warning> = emptyList(),
    val message: Pair<Int, String> = 0 to "",
    val update: UpdateState = UpdateState.Idle,
    val connecting: Boolean = false,
    val setupError: String = "",
    val now: LocalDateTime,
    val lastTouch: Long = 0,
    val blackout: Boolean = false,
    val version: String = "",
    val voice: VoiceState = VoiceState.Off,
    val canNotify: Boolean = true,                           // zgoda na powiadomienia Androida
    val canAutostart: Boolean = false,
    val lastExit: String = "",                               // dlaczego aplikacja zamknela sie ostatnim razem
    val battery: TabletBattery? = null,                      // null = urzadzenie bez baterii
    val hasCamera: Boolean = false,                          // przednia kamera
    val weather: Weather? = null,
    val cities: CitySearch = CitySearch.Idle,
    val scenes: List<Scene> = emptyList(),
    val groups: List<Group> = emptyList(),
    val notices: List<Notice> = emptyList(),                 // historia, najnowsze pierwsze
    val popup: Pair<Int, Notice?> = 0 to null,               // nowe powiadomienie do pokazania na ekranie
    val speech: SpeechStatus = SpeechStatus.NONE,
    val asleep: Boolean = false,                             // ekran przygaszony: pora na wygaszacz
    val away: Map<Int, Away> = emptyMap(),                   // od kiedy kanaly sa offline
    val usage: Map<Int, Usage> = emptyMap(),                 // zuzycie z historii SUPLA Cloud, wedlug licznika
    val charts: Map<ChartKey, ChartData> = emptyMap(),   // wykresy z historii, wedlug kanalu i okresu
    val share: ShareState = ShareState.Off,
    val sync: SyncState = SyncState(),
    val canTurn: Boolean = false,                            // telefon: uklad pionowy i poziomy
    val canUndo: Boolean = false,                            // jest wyglad, do ktorego mozna wrocic
    val mic: StateFlow<Mic> = MutableStateFlow(Mic()),       // podglad mikrofonu; osobno, bo zmienia sie 10 razy na sekunde
    val icons: Map<Int, List<ImageBitmap>> = emptyMap(),     // wlasne ikony z SUPLA Cloud
    val cameras: CamerasState = CamerasState(),
    val live: LiveSource? = null,                            // null = same zdjecia
    val motion: MotionState = MotionState(),                 // ruch przed kamerami
    val pump: PumpState = PumpState(),
) {
    /** Przygaszony ekran zatrzymuje obraz z kamer, gdy uzytkownik tak wybral. */
    val camerasRest: Boolean get() = asleep && !settings.camDim
    /** Liczniki z wybranym okresem pokazuja zuzycie zamiast stanu, a pomiary sa w kolejnosci uzytkownika. */
    fun forTiles(): UiState = if (settings.periods.isEmpty() && settings.measures.isEmpty()) this else copy(channels = channels.map(::forTile))
    fun forTile(v: ChannelView): ChannelView {
        val p = settings.periods[v.id] ?: Period.TOTAL
        val order = settings.measures[v.id]
        return withPeriod(if (order == null) v else v.copy(measures = order), p, usage[v.meterRef?.id]?.spans?.get(p))
    }
    /** Ukryte recznie i te, ktore sa za dlugo offline. */
    val hidden: Set<Int> get() = settings.hidden + hiddenOffline
    val hiddenOffline: Set<Int> get() = hiddenAway(away, settings.hideOffline, settings.watched(channels), now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
}

interface Actions {
    fun send(op: Op, id: Int, param: Int = 0)
    fun change(f: (Settings) -> Settings)
    fun connect(email: String, server: String, password: String)
    fun acceptCertificate()
    fun erase()
    fun say(text: String)
    fun muteWarning()
    fun testSound()
    fun listen()
    fun closeVoice()
    fun enableWakeWord()
    fun enableCamera()
    fun runVoice(commands: List<VoiceCommand>)
    fun pickVoice(r: VoiceReply)                             // pozycja wybrana z listy
    fun checkUpdate()
    fun installUpdate()
    fun withOverlay(f: (Settings) -> Settings)             // zmiana dopiero po zgodzie na wyswietlanie nad innymi aplikacjami
    fun findCity(name: String)
    fun testSpeech()
    fun speechSettings()
    fun readNotices()
    fun clearNotices()
    fun testNotice(kind: Int)
    fun hideOffline(ids: Set<Int>)
    fun group(op: Op, id: Int, param: Int = 0)
    fun scene(id: Int, run: Boolean)
    fun keepLook()                                           // zapamietaj wyglad, zeby dalo sie cofnac nastepna zmiane
    fun undoLook()
    fun saveLook(then: () -> Unit)                           // then = po udanym zapisie
    fun loadLook()
    fun shareLook(send: Boolean)
    fun shareCode(code: String)
    fun closeShare()
    /** Polaczenie z drugim urzadzeniem: true = pokaz kod, false = wpisz kod. */
    fun linkDevice(send: Boolean)
    fun syncNow()
    fun unlink()
    fun chart(what: Pair<CounterRef, ChartKey>?)              // wykres, ktory jest teraz na ekranie
    fun watchMic(on: Boolean)                                // podglad mikrofonu jest na ekranie
    /** Rozjasnia przygaszony ekran jak dotkniecie. */
    fun wakeScreen() {}
    fun cameras(what: String?)                               // co jest na ekranie: null = nic, "" = wszystkie kamery, inaczej jedna
    fun trustConsole()
    fun allowReminders(again: Boolean)                       // zgoda na powiadomienia; again = z przycisku w ustawieniach
    fun saveDates()
    fun loadDates()
    fun pickWaste()                                          // plik z harmonogramem wywozu
    fun pump(r: NibeReg, raw: Int)
    fun history(id: Int?)                                    // licznik, ktorego historia jest teraz ogladana
}

/** Pytanie na srodku ekranu. */
class Question(
    val title: String, val text: String, val yes: String = "Tak",           // puste yes = wybor tylko z [extra]
    val extra: List<Pair<String, () -> Unit>> = emptyList(), val rows: List<Pair<String, String>> = emptyList(), val first: Boolean = false /* pierwszy wybor zielony */, val action: () -> Unit,
)

internal val DAYS = listOf("poniedziałek", "wtorek", "środa", "czwartek", "piątek", "sobota", "niedziela")
internal val MONTHS = listOf("stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia", "września", "października", "listopada", "grudnia")

@Composable
fun PanelScreen(full: UiState, actions: Actions, startTab: Tab = Tab.HOME, startPage: Page = Page.STATUS, startRoom: Int = 0) {
    val ui = remember(full) { full.forTiles() }
    var tab by rememberSaveable { mutableStateOf(startTab) }
    var room by rememberSaveable { mutableStateOf(startRoom) }
    var lamp by remember { mutableStateOf<Int?>(null) }     // otwarte okno swiatla: ID kanalu
    var thermostat by remember { mutableStateOf<Int?>(null) }   // wybor trybu: ID termostatu
    var details by remember { mutableStateOf<Pair<Int, Int>?>(null) }   // okno po przytrzymaniu: P.SUBJECT_* i ID
    var page by rememberSaveable { mutableStateOf(startPage) }   // strona, na ktorej otworzy sie Panel
    var visit by rememberSaveable { mutableStateOf(0) }       // bateria otwiera swoja strone takze wtedy, gdy ustawienia sa juz na ekranie
    var bell by remember { mutableStateOf<Long?>(null) }      // otwarta lista powiadomien: do kiedy byly przeczytane
    val openBell = { bell = ui.settings.noticesSeen; actions.readNotices() }
    var setup by remember { mutableStateOf(startPage) }       // strona ustawien, ktora jest teraz otwarta
    var camera by remember { mutableStateOf<String?>(null) }  // kamera otwarta z bliska
    var sky by remember { mutableStateOf(false) }              // okno z prognoza godzinowa
    var zoom by remember { mutableStateOf<Pair<Int, String>?>(null) }   // kamera z ruchem na calym ekranie; numer liczy czas od nowa
    var closed by remember { mutableStateOf("" to 0L) }       // recznie zamknieta: przez minute nie wyskakuje znowu
    var picking by remember { mutableStateOf(false) }         // wybor termometru do gornego paska
    var question by remember { mutableStateOf<Question?>(null) }
    val home = remember { HomeEditor() }
    val side = remember { SideEditor() }
    val asking = remember(actions, ui.channels, ui.groups, ui.scenes, ui.settings) { Asking(actions, ui) { question = it } }
    val hold = { subject: Int, id: Int -> details = subject to id }

    // Uklad jest zaprojektowany na 1280 jednostek szerokosci (jak ekran SupLans) i skaluje sie do kazdego tabletu
    BoxWithConstraints(Modifier.fillMaxSize().background(C.Bg)) {
        val d = LocalDensity.current
        val narrow = isNarrow(maxWidth, maxHeight)
        val k = (maxWidth.value / if (narrow) NARROW else WIDE).coerceIn(0.6f, 1.6f)
        home.narrow = narrow
        home.refuse = { actions.say("Żeby zmienić układ boksów, obróć telefon poziomo.") }
        LaunchedEffect(narrow) { if (narrow) home.stop() }
        CompositionLocalProvider(LocalDensity provides Density(d.density * k, d.fontScale.coerceIn(1f, 1.15f)), LocalOwnIcons provides ownIcons(ui), LocalTileIcons provides ui.settings.tileIcons, LocalNarrow provides narrow) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().onGloballyPositioned { home.root = it; side.root = it }) {
                val hidden = ui.hidden
                val byRoom = ui.settings.byLocation
                val scenes = ui.scenes.isNotEmpty()
                val groups = ui.groups.isNotEmpty()
                val cameras = ui.settings.hasCameras
                val pump = ui.settings.hasPump
                val waste = ui.settings.waste.isNotEmpty()
                val bills = ui.settings.billsTab
                val checks = ui.settings.checksTab
                val tabs = remember(ui.channels, hidden, byRoom, scenes, groups, cameras, pump, waste, bills, checks) {
                    (if (byRoom) setOf(Tab.HOME, Tab.PANEL) else visibleTabs(ui.channels, hidden)) + listOfNotNull(Tab.SCENES.takeIf { scenes }, Tab.GROUPS.takeIf { groups }, Tab.CAMERAS.takeIf { cameras }, Tab.PUMP.takeIf { pump }, Tab.WASTE.takeIf { waste }, Tab.BILLS.takeIf { bills }, Tab.CHECKS.takeIf { checks })
                }
                val rooms = remember(ui.channels, hidden, byRoom) { if (byRoom) roomsOf(ui.channels, hidden) else emptyList() }
                if (tab !in tabs && (tab != Tab.ROOM || rooms.none { it.id == room })) tab = Tab.HOME
                val items = sideItems(tabs, rooms, ui.settings.sideOrder)
                val env = TileEnv(ui.settings, ui.now, asking, { question = it }, { lamp = it }, { thermostat = it }, tab == Tab.HOME, ui.weather.takeIf { ui.settings.windowWeather }, hold, if (ui.settings.layoutLock) null else ({ at, id -> home.menu = at?.let { c -> home.root?.localPositionOf(c, Offset(0f, c.size.height.toFloat())) } to id })) { hold(P.SUBJECT_CHANNEL, it) }
                val here = remember(ui.channels, ui.settings, tab, room) { pageOf(ui, tab, room) }
                val filmed = if (ui.camerasRest) null else zoom?.second ?: camera ?: "".takeIf { tab == Tab.CAMERAS || tab == Tab.HOME && ui.settings.showsCamerasHome && !home.editing || tab == Tab.PANEL && setup == Page.CAMERAS }
                LaunchedEffect(filmed) { actions.cameras(filmed) }
                LaunchedEffect(ui.motion.seq) {
                    val (seq, id, at) = ui.motion
                    val now = System.currentTimeMillis()
                    // nie przeszkadza w ustawieniach, ukladaniu ekranu, rozmowie z panelem ani gdy kamera jest juz otwarta z bliska
                    val busy = tab == Tab.PANEL || home.editing || camera != null || question != null || ui.voice != VoiceState.Off || !ui.settings.setupDone
                    if (seq == 0 || now - at !in 0..5000 || busy || closed.first == id && now - closed.second < 60_000 || homeCameras(ui).none { it.id == id }) return@LaunchedEffect
                    zoom = seq to id
                    actions.wakeScreen()
                }
                // o zgode na powiadomienia Android pyta raz, gdy wiadomo juz, ze sa kamery
                val guards = ui.cameras.list.isNotEmpty() && ui.settings.camMotion > 0 && ui.settings.camAway
                LaunchedEffect(guards) { if (guards) actions.allowReminders(false) }
                LaunchedEffect(zoom) { if (zoom != null) { delay(MOTION_SHOWN); zoom = null } }
                LaunchedEffect(here?.key) { home.leave() }
                LaunchedEffect(ui.settings.layoutLock) { if (ui.settings.layoutLock) home.stop() }
                BackHandler(tab != Tab.HOME) { tab = Tab.HOME }
                // po ustawionym czasie bez dotyku wracamy na ekran glowny
                LaunchedEffect(ui.lastTouch, tab, room, ui.settings.homeAfter, home.editing, tab == Tab.CAMERAS && ui.asleep) {
                    if (tab == Tab.CAMERAS && !ui.asleep) return@LaunchedEffect     // ktos patrzy na obraz; do domu wracamy dopiero po przygaszeniu
                    if (!home.editing && tab != Tab.HOME && tab != Tab.PANEL && ui.settings.homeAfter > 0) {
                        delay(ui.settings.homeAfter * 60_000L)
                        tab = Tab.HOME
                    }
                }
                if (!ui.settings.setupDone && ui.link.link != Link.OK) SetupScreen(ui, actions)
                else Box(Modifier.fillMaxSize()) {
                    val go = { t: Tab, r: Int ->
                        side.sorting = false
                        if (t == Tab.PANEL && !ui.settings.logoSeen) actions.change { it.copy(logoSeen = true) }
                        tab = t; room = r; page = Page.STATUS
                    }
                    // klawiatura zabiera pol ekranu, wiec pasek na dole znika na czas pisania
                    val ime = WindowInsets.ime
                    val typing by remember(ime, d) { derivedStateOf { ime.getBottom(d) > 0 } }
                    val bar = narrow && !typing
                    if (bar) BottomBar(ui, tab, room, items, side, actions, Modifier.align(Alignment.BottomCenter), go)
                    else if (!narrow) SideBar(ui, tab, room, items, side, actions, go)
                    // jedno miejsce dla obu ulozen, zeby obrot nie zamykal otwartej strony ani formularza
                    Column(Modifier.fillMaxSize().padding(if (narrow) PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = if (bar) BAR.dp else 0.dp) else PaddingValues(start = 120.dp, end = 24.dp, top = 24.dp))) {
                        if (home.editing && here != null) EditBar(ui, here, actions, home)
                        else Header(ui, { page = Page.BATTERY; visit++; tab = Tab.PANEL }, { tab = Tab.PANEL }, openBell, { sky = true }) {
                            if (ui.settings.voiceInfo) actions.listen()
                            else question = Question(
                                "Sterowanie głosem",
                                "Polecenie nagrywa się dopiero, gdy widać „Słucham”. Mowę zamienia na tekst usługa rozpoznawania z tabletu, zwykle Google, która może wysłać nagranie na swoje serwery.",
                                "Dalej",
                            ) {
                                actions.change { it.copy(voiceInfo = true) }
                                actions.listen()
                            }
                        }
                        val boxed = here != null && (here.main || home.editing || ui.settings.layout(here) != null)
                        Spacer(Modifier.height((if (boxed) 18 - TOP else 18).dp))
                        key(tab, room, page) {
                            if (tab == Tab.PANEL) key(visit) { SettingsScreen(ui, actions, page, { picking = true }, { tab = Tab.HOME; home.later = true }, actions::shareLook, { setup = it }) { question = it } }
                            else if (tab == Tab.SCENES) ScenesPage(ui, asking, hold)
                            else if (tab == Tab.GROUPS) GroupsPage(ui, asking, hold)
                            else if (tab == Tab.CAMERAS) CamerasPage(ui, actions, camera == null && zoom == null) { camera = it }
                            else if (tab == Tab.PUMP) PumpPage(ui, actions)
                            else if (tab == Tab.WASTE) WastePage(ui)
                            else if (tab == Tab.BILLS) BillsPage(ui, BILLS, actions) { question = it }
                            else if (tab == Tab.CHECKS) BillsPage(ui, CHECKS, actions) { question = it }
                            else if (boxed) {
                                val bins = waste && ui.settings.wasteHome
                                val near = { l: List<Bill>, days: Int -> unpaid(l).any { it.due <= ui.now.toLocalDate().plusDays(days.toLong()) } }
                                val pay = bills && ui.settings.billsHome && near(ui.settings.bills, ui.settings.billsBefore)
                                val check = checks && ui.settings.checksHome && near(ui.settings.checks, ui.settings.checksBefore)
                                BoxesPage(ui, here!!, env, home, CameraSlot(camera == null && zoom == null && !home.editing, { tab = Tab.CAMERAS }) { camera = it }, if (tab == Tab.HOME && (bins || pay || check) && !home.editing) ({
                                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                        // trzy obok siebie, gdy mieszcza sie nazwy odpadow; inaczej po dwa w wierszu
                                        val tiles = listOfNotNull(Tab.WASTE.takeIf { bins }, Tab.BILLS.takeIf { pay }, Tab.CHECKS.takeIf { check })
                                        for (two in tiles.chunked(if (narrow) 1 else if (wasteFits(ui)) 3 else 2)) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                            for (t in two) if (t == Tab.WASTE) WasteTile(ui, if (narrow) 2 else two.size, Modifier.weight(1f)) { tab = t } else BillTile(ui, if (t == Tab.BILLS) BILLS else CHECKS, two.size > 2, Modifier.weight(1f)) { tab = t }
                                        }
                                    }
                                }) else null)
                            }
                            else BoxWithConstraints(Modifier.fillMaxSize()) {
                                val width = maxWidth.value.toInt()
                                val list = remember(ui.channels, ui.settings.homeChannels, hidden, ui.settings.order) {
                                    val all = ordered(ui.channels, ui.settings.order)
                                    if (tab == Tab.ROOM) channelsIn(room, all, hidden) else channelsFor(tab, all, ui.settings.homeChannels, hidden)
                                }
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                                    if (list.isEmpty()) Txt(
                                        if (ui.link.link == Link.OK) "Brak kanałów w tej zakładce." else "Czekam na połączenie z SUPLA...",
                                        T.s24, C.Mut, Modifier.padding(20.dp),
                                    )
                                    else Sections(list, tab == Tab.ROOM, width, env)
                                }
                            }
                        }
                    }
                }
                SideDialogs(ui, items, tab, side, actions)
                if (here != null) HomeDialogs(ui, here, env, home)
                if (here != null && home.strip) StripBox(ui, here, actions, home)
                NoticePopup(ui, openBell)
                Toast(ui.message)
                bell?.let { seen -> NoticeBox(ui, seen, actions, { bell = null; page = Page.NOTICES; tab = Tab.PANEL }) { bell = null; actions.readNotices() } }
                if (ui.voice != VoiceState.Off) VoiceBox(ui.voice, actions)
                camera?.let { CameraBox(it, ui, actions) { camera = null } }
                if (picking) TempBox(ui, actions) { picking = false }
                thermostat?.let { id ->
                    val v = ui.channels.firstOrNull { it.id == id }
                    if (v != null && v.online) ModeBox(v, asking) { thermostat = null } else thermostat = null
                }
                details?.let { (subject, id) ->
                    val close = { details = null }
                    val asks = ui.settings.asks
                    val v = if (subject == P.SUBJECT_CHANNEL) ui.channels.firstOrNull { it.id == id } else null
                    val g = if (subject == P.SUBJECT_GROUP) ui.groups.firstOrNull { it.id == id } else null
                    val s = if (subject == P.SUBJECT_SCENE) ui.scenes.firstOrNull { it.id == id } else null
                    val group = g?.let { askOfGroup(it.func) }
                    if (v != null) HoldBox(full.channels.first { it.id == id }, ui, here, asking, close)
                    else if (g != null && group != null) AskBox(g.name.ifBlank { "Grupa $id" }, asks, subject, id, group, actions, close)
                    else if (s != null) AskBox(s.name.ifBlank { "Scena $id" }, asks, subject, id, Ask.SCENE, actions, close)
                    else close()
                }
                lamp?.let { id ->
                    val v = ui.channels.firstOrNull { it.id == id }
                    if (v?.light != null) LampBox(v, asking, { lamp = null; hold(P.SUBJECT_CHANNEL, id) }) { lamp = null } else lamp = null
                }
                if (sky && ui.settings.city.isNotEmpty()) ForecastBox(ui) { sky = false }
                if (ui.share != ShareState.Off) ShareBox(ui.share, actions)
                question?.let { q -> QuestionBox(q) { question = null } }
                if (ui.warnings.isNotEmpty()) WarningBox(ui.warnings, actions::muteWarning)
            }
            zoom?.let { (_, id) -> if (ui.warnings.isEmpty()) MotionScreen(id, ui) { closed = id to System.currentTimeMillis(); zoom = null } }
            if (ui.asleep && ui.settings.saver > 0 && ui.warnings.isEmpty()) Saver(ui)
            if (ui.blackout) Box(Modifier.fillMaxSize().background(Color.Black))
        }
    }
}

private const val MOTION_SHOWN = 15_000L

@Composable
private fun Header(ui: UiState, onBattery: () -> Unit, onUpdate: () -> Unit, onBell: () -> Unit, onSky: () -> Unit, onMic: () -> Unit) {
    val update = ui.update is UpdateState.Available || ui.update is UpdateState.Downloading
    val mic = Modifier.size(68.dp).border(4.dp, C.Acc.copy(alpha = 0.3f), CircleShape).padding(4.dp)
    if (LocalNarrow.current) return Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ClockBox(ui, onBattery)
            LinkState(ui, Modifier.weight(1f), Arrangement.End)
            Bell(ui, onBell)
            if (ui.settings.voice) Btn(onMic, mic, icon = Icons.Mic, iconSize = 26, label = "Mikrofon", bg = C.Acc, fg = C.OnAcc, shape = CircleShape)
        }
        if (ui.settings.city.isNotEmpty() || outside(ui).temp != null) WeatherBar(ui, Modifier.fillMaxWidth(), onSky)
        if (update) Btn(onUpdate, Modifier.fillMaxWidth().height(48.dp), "Dostępna aktualizacja", style = T.s16, bg = C.Card, fg = C.Orange)
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 80.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        ClockBox(ui, onBattery)
        WeatherBar(ui, Modifier.weight(1f), onSky)
        if (update)
            Btn(onUpdate, Modifier.size(230.dp, 48.dp), "Dostępna aktualizacja", style = T.s16, bg = C.Card, fg = C.Orange)
        LinkState(ui)
        Bell(ui, onBell)
        if (ui.settings.voice) Btn(onMic, mic, icon = Icons.Mic, iconSize = 26, label = "Mikrofon", bg = C.Acc, fg = C.OnAcc, shape = CircleShape)
    }
}

@Composable
private fun LinkState(ui: UiState, modifier: Modifier = Modifier, side: Arrangement.Horizontal = Arrangement.Start) = Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = side) {
    val (text, color) = linkText(ui.link)
    Box(Modifier.size(10.dp).background(color, CircleShape))
    Txt(text.replace(" z SUPLA", "\nz SUPLA").replace("Brak konf", "Brak\nkonf"), T.s16, C.Mut, Modifier.padding(start = 16.dp), lines = 2)
}

fun linkText(s: LinkStatus): Pair<String, Color> = when (s.link) {
    Link.NO_CONFIG -> "Brak konfiguracji" to C.Orange
    Link.CONNECTING -> "Łączenie z SUPLA..." to C.Yellow
    Link.OK -> "Połączono z SUPLA" to Color(0xFF2ECC71)
    Link.ERROR -> "Brak połączenia z SUPLA" to C.Red
}

@Composable
private fun Toast(message: Pair<Int, String>) {
    var shown by remember { mutableStateOf("") }
    LaunchedEffect(message.first) {
        if (message.first == 0) return@LaunchedEffect
        shown = message.second
        delay(3500)
        shown = ""
    }
    if (shown.isNotEmpty()) Box(Modifier.fillMaxSize().padding(if (LocalNarrow.current) PaddingValues(start = 16.dp, end = 16.dp, bottom = (BAR + 16).dp) else PaddingValues(start = 96.dp, bottom = 28.dp)), contentAlignment = Alignment.BottomCenter) {
        Txt(shown, T.s20, modifier = Modifier.widthIn(max = 900.dp).background(Color(0xFF2B3640), RoundedCornerShape(16.dp)).padding(horizontal = 24.dp, vertical = 14.dp))
    }
}

/** Przyciemnione tlo pod oknem. Pilot nie wychodzi poza okno, a Wstecz je zamyka. [step] = zmienila sie tresc okna, wiec pilot zaczyna w nim od nowa. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun Shade(onClick: () -> Unit, light: Boolean = false, step: Any = Unit, content: @Composable () -> Unit) {
    val inside = remember { FocusRequester() }
    val click by rememberUpdatedState(onClick)
    val keys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    BackHandler(onBack = onClick)
    LaunchedEffect(keys, step) { if (keys) runCatching { inside.requestFocus() } }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (light) 0.35f else 0.8f)).pointerInput(Unit) { detectTapGestures { click() } }.then(if (light) Modifier else Modifier.imePadding()),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.padding(horizontal = if (LocalNarrow.current && !light) 10.dp else 0.dp).focusRequester(inside).focusProperties { exit = { FocusRequester.Cancel } }.focusGroup()) { content() } }
}

/** Dotkniecia wewnatrz okna nie zamykaja go. */
@Composable
internal fun Modifier.keepTaps() = pointerInput(Unit) { detectTapGestures { } }

/** Tryb termostatu: program tygodniowy, reczny albo wylaczony. Obecny jest zielony. */
@Composable
private fun ModeBox(v: ChannelView, actions: Actions, close: () -> Unit) = Shade(close) {
    Column(
        Modifier.width(560.dp).background(C.Card, RoundedCornerShape(28.dp)).keepTaps().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Txt(v.name, T.s24, lines = 1)
        for ((mode, op, name) in listOf(
            Triple(HvacMode.PROGRAM, Op.PROGRAM, "Program tygodniowy"), Triple(HvacMode.MANUAL, Op.MANUAL, "Ręcznie"), Triple(HvacMode.OFF, Op.B, "Wyłączony"),
        )) {
            val now = mode == v.mode
            Btn(
                { close(); if (!now) actions.send(op, v.id) }, Modifier.fillMaxWidth().height(60.dp), name, style = T.s20,
                bg = if (now) C.Acc else C.Btn, fg = if (now) C.OnAcc else C.Fg,
            )
        }
        Btn(close, Modifier.fillMaxWidth().height(48.dp), "Anuluj", style = T.s16, bg = C.Card, fg = C.Mut)
    }
}

@Composable
private fun QuestionBox(q: Question, close: () -> Unit) = Shade(close) {
    Column(
        Modifier.width(560.dp).background(C.Card, RoundedCornerShape(28.dp)).keepTaps().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Txt(q.title, T.s24)
        for ((name, state) in q.rows.take(6)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Txt(name, T.s20, modifier = Modifier.weight(1f), lines = 1)
            Txt(state, T.s20, if (state == "otwarta" || state == "uchylona") C.Orange else C.Mut, lines = 1)
        }
        if (q.text.isNotEmpty()) Txt(q.text, T.s20, C.Mut)
        if (q.yes.isEmpty()) for ((i, x) in q.extra.withIndex()) Btn({ close(); x.second() }, Modifier.fillMaxWidth().height(56.dp), x.first, bg = if (i == 0 && q.first) C.Acc else C.Btn, fg = if (i == 0 && q.first) C.OnAcc else C.Fg)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Btn(close, Modifier.weight(1f).height(64.dp), "Anuluj", style = T.s24)
            if (q.yes.isNotEmpty()) Btn({ close(); q.action() }, Modifier.weight(1f).height(64.dp), q.yes, style = T.s24, bg = C.Acc, fg = C.OnAcc)
        }
        if (q.yes.isNotEmpty()) for ((name, run) in q.extra) Btn({ close(); run() }, Modifier.fillMaxWidth().height(48.dp), name, style = T.s16, bg = C.Card, fg = C.Mut)
    }
}

@Composable
private fun WarningBox(list: List<Warning>, mute: () -> Unit) = Shade(mute) {
    Column(
        Modifier.width(760.dp).background(C.Card, RoundedCornerShape(28.dp)).border(3.dp, C.Orange, RoundedCornerShape(28.dp))
            .clickable(remember { MutableInteractionSource() }, null, onClick = mute).padding(36.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Warning, null, Modifier.size(42.dp), tint = C.Orange)
        Txt(if (list.size == 1) "Za długo otwarte" else "Za długo otwarte kanały", T.s36)
        for (w in list.take(3)) Row(
            Modifier.fillMaxWidth().height(64.dp).background(C.Tile, RoundedCornerShape(16.dp)).padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Txt(w.name, T.s24, modifier = Modifier.weight(1f), lines = 1)
            Txt(w.since, T.s24, C.Orange, lines = 1)
        }
        if (list.size > 3) Txt("i jeszcze ${list.size - 3}", T.s20, C.Mut)
        Txt("Dotknij ekranu, aby wyciszyć.", T.s20, C.Mut)
    }
}

/** Pierwsze uruchomienie: konto SUPLA. */
@Composable
private fun SetupScreen(ui: UiState, actions: Actions) {
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(horizontal = if (LocalNarrow.current) 20.dp else 0.dp).width(640.dp).verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(110.dp).clip(RoundedCornerShape(28.dp)))
            Txt("OneHome", T.s36)
            Txt("Zaloguj panel do konta SUPLA. Przed połączeniem włącz w SUPLA Cloud rejestrację aplikacji, a potem przypisz tam panelowi identyfikator dostępu.", T.s20, C.Mut, align = TextAlign.Center)
            AccountForm(ui, actions)
            Txt("wersja ${ui.version}", T.s16, C.Mut)
        }
    }
}
