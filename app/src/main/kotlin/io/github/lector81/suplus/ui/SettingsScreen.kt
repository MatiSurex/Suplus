package io.github.lector81.suplus.ui

import androidx.compose.foundation.border
import io.github.lector81.suplus.core.canBeSensor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import io.github.lector81.suplus.core.matches
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.clickable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToInt
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.lector81.suplus.CitySearch
import io.github.lector81.suplus.SpeechStatus
import io.github.lector81.suplus.UpdateState
import io.github.lector81.suplus.core.BoxItem
import io.github.lector81.suplus.core.Ask
import io.github.lector81.suplus.core.Asks
import io.github.lector81.suplus.core.P
import io.github.lector81.suplus.core.ChannelView
import io.github.lector81.suplus.core.ItemKind
import io.github.lector81.suplus.core.sectionOf
import io.github.lector81.suplus.core.Kind
import io.github.lector81.suplus.core.Link
import io.github.lector81.suplus.core.Signals
import io.github.lector81.suplus.core.SuplaClient
import io.github.lector81.suplus.core.Limit
import io.github.lector81.suplus.core.NoticeType
import io.github.lector81.suplus.core.noticeType
import io.github.lector81.suplus.core.awayText
import io.github.lector81.suplus.core.canInvert
import io.github.lector81.suplus.core.canNotify
import io.github.lector81.suplus.core.hasLimit
import io.github.lector81.suplus.core.isMeasure
import io.github.lector81.suplus.core.canWake
import io.github.lector81.suplus.core.canWarn
import io.github.lector81.suplus.core.fmt
import io.github.lector81.suplus.core.funcName
import io.github.lector81.suplus.core.groupOf
import io.github.lector81.suplus.core.moved
import io.github.lector81.suplus.core.ordered
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

enum class Page(val title: String) {
    LAYOUT("Boksy i kafelki"), CHANNELS("Kanały"), WEATHER("Pogoda"), CONFIRM("Potwierdzenia"), VOICE("Głos"), NOTICES("Powiadomienia"), WARNING("Ostrzeżenia"),
    DISPLAY("Ekran"), SOUND("Dźwięk"), BATTERY("Bateria"), SYNC("Wspólne dane"), STATUS("Stan i aktualizacja"), ACCOUNT("Konto SUPLA"),
    CAMERAS("Kamery UniFi"), PUMP("Pompa NIBE"), WASTE("Wywóz śmieci"), BILLS("Opłaty"), CHECKS("Przeglądy")
}

/** Glowne dzialy ustawien; w kazdym kilka stron. */
enum class PageGroup(val title: String, val pages: List<Page>) {
    LOOK("Wygląd", listOf(Page.LAYOUT, Page.CHANNELS, Page.WEATHER)), CONTROL("Sterowanie", listOf(Page.CONFIRM, Page.VOICE)), ALARMS("Alarmy", listOf(Page.NOTICES, Page.WARNING)),
    DEVICE("Urządzenie", listOf(Page.DISPLAY, Page.SOUND, Page.BATTERY, Page.SYNC)), HOUSE("Integracje", listOf(Page.CAMERAS, Page.PUMP, Page.WASTE, Page.BILLS, Page.CHECKS)), SYSTEM("System", listOf(Page.STATUS, Page.ACCOUNT))
}

private val DIM = listOf(0, 15, 30, 60, 120, 180, 300, 600, 900, 1800, 3600)

fun dimText(sec: Int): String = if (sec == 0) "nigdy" else if (sec < 60) "$sec s" else if (sec % 60 == 0) "${sec / 60} min" else "${sec / 60} min ${sec % 60} s"

@Composable
fun SettingsScreen(ui: UiState, actions: Actions, start: Page, onPick: () -> Unit, onArrange: () -> Unit, onShare: (Boolean) -> Unit, onPage: (Page) -> Unit = {}, ask: (Question) -> Unit) {
    var page by rememberSaveable { mutableStateOf(start) }
    LaunchedEffect(page) { onPage(page) }
    Column(Modifier.fillMaxSize().imePadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val group = PageGroup.entries.first { page in it.pages }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val narrow = LocalNarrow.current
            for (row in PageGroup.entries.chunked(if (narrow) 3 else 6)) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (g in row) Btn(
                    { if (g != group) page = g.pages[0] }, Modifier.weight(1f).height(if (narrow) 46.dp else 52.dp), g.title, style = T.s20,
                    bg = if (g == group) C.Acc else C.Card, fg = if (g == group) C.OnAcc else C.Fg,
                )
            }
            Flow(10.dp) {
                for (p in group.pages) if (p != Page.BATTERY || ui.battery != null) Btn(
                    { page = p }, Modifier.height(42.dp).then(if (p == page) Modifier.border(2.dp, C.Acc, RoundedCornerShape(12.dp)) else Modifier), p.title, style = T.s16,
                    bg = if (p == page) C.Btn else C.Card, fg = if (p == page) C.Fg else C.Mut, pad = PaddingValues(horizontal = 16.dp),
                )
            }
        }
        if (page == Page.CHANNELS) ChannelsPage(ui, actions)
        else if (page == Page.NOTICES) NoticesPage(ui, actions, ask)
        else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (page) {
                Page.STATUS -> StatusPage(ui, actions)
                Page.LAYOUT -> LayoutPage(ui, actions, onArrange, onShare, ask)
                Page.WEATHER -> WeatherCard(ui, actions, onPick)
                Page.DISPLAY -> DisplayPage(ui, actions)
                Page.SOUND -> SoundPage(ui, actions)
                Page.BATTERY -> BatteryPage(ui, actions)
                Page.SYNC -> SyncPage(ui, actions, ask)
                Page.WARNING -> WarningPage(ui, actions)
                Page.VOICE -> VoicePage(ui, actions)
                Page.CONFIRM -> ConfirmPage(ui, actions, ask)
                Page.ACCOUNT -> AccountPage(ui, actions, ask)
                Page.CAMERAS -> CamerasSetup(ui, actions)
                Page.PUMP -> PumpSetup(ui, actions)
                Page.WASTE -> WasteSetup(ui, actions)
                Page.BILLS -> BillsSetup(ui, actions, ask)
                Page.CHECKS -> ChecksSetup(ui, actions, ask)
                Page.CHANNELS, Page.NOTICES -> Unit
            }
        }
    }
}

@Composable
internal fun Card(title: String, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().background(C.Card, RoundedCornerShape(20.dp)).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Txt(title, T.s16, C.Mut)
        content()
    }

@Composable
internal fun Line(title: String, hint: String = "", content: @Composable () -> Unit) =
    if (LocalNarrow.current) NarrowLine({
        Column {
            Txt(title, T.s20)
            if (hint.isNotEmpty()) Txt(hint, T.s16, C.Mut)
        }
    }, content)
    else Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            Txt(title, T.s20)
            if (hint.isNotEmpty()) Txt(hint, T.s16, C.Mut)
        }
        content()
    }

@Composable
internal fun Switch(title: String, on: Boolean, hint: String = "", change: (Boolean) -> Unit) = Line(title, hint) { Toggle(on, title, change) }

@Composable
private fun Choice(title: String, hint: String, first: String, second: String, isSecond: Boolean, change: (Boolean) -> Unit) = Line(title, hint) {
    for ((v, name) in listOf(false to first, true to second)) Btn(
        { change(v) }, Modifier.height(48.dp), name, style = T.s16,
        bg = if (v == isSecond) C.Acc else C.Btn, fg = if (v == isSecond) C.OnAcc else C.Fg, pad = PaddingValues(horizontal = 18.dp),
    )
}

@Composable
private fun Stepper(title: String, value: String, hint: String = "", less: () -> Unit, more: () -> Unit) = Line(title, hint) {
    Btn(less, Modifier.size(48.dp), "−", label = "$title: mniej", style = T.s24, pad = PaddingValues(0.dp))
    Txt(value, T.s20, modifier = Modifier.width(110.dp), lines = 1, align = TextAlign.Center)
    Btn(more, Modifier.size(48.dp), "+", label = "$title: więcej", style = T.s24, pad = PaddingValues(0.dp))
}

@Composable
private fun Percent(title: String, value: Int, min: Int = 0, hint: String = "", set: (Int) -> Unit) {
    var drag by remember { mutableStateOf<Int?>(null) }
    Line(title, hint) {
        Bar(value, Modifier.width(360.dp), title, onMove = { drag = it }) { set(it.coerceAtLeast(min)) }
        Txt("${(drag ?: value).coerceAtLeast(min)}%", T.s20, modifier = Modifier.width(80.dp), align = TextAlign.End)
    }
}

@Composable
private fun StatusPage(ui: UiState, actions: Actions) {
    Card("STAN PANELU") {
        val detail = if (ui.link.link == Link.OK) "połączono" else ui.link.detail
        Txt("SUPLA: $detail", T.s20)
        Txt("Serwer: ${ui.settings.server.ifEmpty { "nie ustawiono" }}", T.s20)
        Txt("Kanały: ${ui.channels.size}", T.s20)
        Txt("Wersja: ${ui.version}", T.s20)
        ui.battery?.let { Txt("Bateria tabletu: ${it.level}%" + (if (it.plugged) ", ładuje się" else "") + if (it.guard.isEmpty()) "" else ". ${it.guard}", T.s20) }
        if (ui.lastExit.isNotEmpty()) Txt("Ostatnie zamknięcie: ${ui.lastExit}", T.s20)
    }
    Card("AKTUALIZACJA") {
        val u = ui.update
        Txt(
            when (u) {
                UpdateState.Idle -> if (ui.settings.checkUpdates) "Panel sprawdza nowe wersje co 6 godzin." else "Automatyczne sprawdzanie wyłączone."
                UpdateState.Checking -> "Sprawdzam..."
                UpdateState.Current -> "Masz najnowszą wersję."
                is UpdateState.Available -> "Dostępna jest wersja ${u.version}."
                is UpdateState.Downloading -> "Pobieram wersję ${u.version}... ${u.percent}%"
                is UpdateState.Failed -> u.message
            },
            T.s20,
        )
        val busy = u is UpdateState.Checking || u is UpdateState.Downloading
        Btn(
            { if (u is UpdateState.Available) actions.installUpdate() else actions.checkUpdate() }, Modifier.size(260.dp, 60.dp),
            if (u is UpdateState.Available) "Aktualizuj" else "Sprawdź", style = T.s24, bg = C.Acc, fg = C.OnAcc, enabled = !busy,
        )
        Switch("Sprawdzaj nowe wersje samodzielnie", ui.settings.checkUpdates) { v -> actions.change { it.copy(checkUpdates = v) } }
    }
}

/** Uklad, kafelki i kopia wygladu. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LayoutPage(ui: UiState, actions: Actions, onArrange: () -> Unit, onShare: (Boolean) -> Unit, ask: (Question) -> Unit) {
    val s = ui.settings
    Card("UKŁAD BOKSÓW I PASKA") {
        Switch("Zablokuj układ", s.layoutLock, "Przytrzymanie ikon i boksów niczego nie zmieni, np. gdy panel wisi na ścianie.") { v -> actions.change { it.copy(layoutLock = v) } }
        Line("Boksy na ekranie głównym", if (s.boxes == null) "Układają się same z wybranych kanałów. Własny układ zaczniesz, przytrzymując tytuł boksu albo puste miejsce." else "Własny układ.") {
            if (s.boxes != null) Btn({ ask(Question("Przywrócić układ domyślny?", "Boksy na ekranie głównym ułożą się od nowa. Obecny układ przywrócisz przyciskiem „Cofnij”.", "Przywróć") { actions.keepLook(); actions.change { it.copy(boxes = null, fixedPages = it.fixedPages.filter { k -> k != HOME_PAGE.key }.toSet()) } }) }, Modifier.height(48.dp), "Przywróć domyślny", style = T.s16, label = "przywróć domyślne boksy")
            if (!s.layoutLock) Btn(onArrange, Modifier.height(48.dp), "Zmień układ", style = T.s16)
        }
        val mine = pagesOf(ui).filter { !it.main && s.layout(it) != null }
        Line("Boksy na kartach", if (s.pages.isEmpty()) "Karty układają się same. Własny układ zaczniesz, przytrzymując tytuł boksu na karcie." else "Własny układ: ${mine.joinToString { it.title }.ifEmpty { "karty z drugiego sposobu grupowania" }}.") {
            if (s.pages.isNotEmpty()) Btn({ ask(Question("Przywrócić karty?", "Boksy na wszystkich kartach oprócz ekranu głównego ułożą się od nowa. Obecny układ przywrócisz przyciskiem „Cofnij”.", "Przywróć") { actions.keepLook(); actions.change { it.copy(pages = emptyMap(), fixedPages = it.fixedPages.filter { k -> k == HOME_PAGE.key }.toSet()) } }) }, Modifier.height(48.dp), "Przywróć domyślne", style = T.s16, label = "przywróć domyślne karty")
        }
        Choice("Kanały do wyboru na kartach", if (s.pickAny) "Do boksu na karcie dodasz dowolny kanał, scenę i grupę." else "Do boksu na karcie dodasz tylko kanały tej karty. Na ekranie głównym zawsze dowolne.", "Z tej karty", "Dowolne", s.pickAny) { v -> actions.change { it.copy(pickAny = v) } }
        Line("Lewy pasek", if (s.sideOrder.isEmpty() && s.sideIcons.isEmpty()) "Ikonę i kolejność zmienisz, przytrzymując zakładkę." else "Własne ikony lub kolejność.") {
            if (s.sideOrder.isNotEmpty() || s.sideIcons.isNotEmpty()) Btn({ ask(Question("Przywrócić lewy pasek?", "Wrócą domyślne ikony i kolejność.", "Przywróć") { actions.change { it.copy(sideOrder = emptyList(), sideIcons = emptyMap()) } }) }, Modifier.height(48.dp), "Przywróć domyślny", style = T.s16, label = "przywróć domyślny pasek")
        }
    }
    Card("KANAŁY NA EKRANIE") {
        Choice(
            "Grupuj kanały", if (s.byLocation) "Zakładki to lokalizacje z SUPLA Cloud. Tam zmienisz ich nazwy i przypisanie kanałów." else "Zakładki to rodzaje urządzeń: Bramy, Rolety, Klimat, Światło...",
            "Według typu", "Według lokalizacji", s.byLocation,
        ) { v -> actions.change { it.copy(byLocation = v) } }
        Choice("Światła, włączniki i zawory", "Małe kafelki mieszczą więcej, duże łatwiej trafić palcem. Boks na ekranie głównym może mieć własny wybór: przytrzymaj jego tytuł.", "Małe", "Duże", s.bigTiles) { v -> actions.change { it.copy(bigTiles = v) } }
    }
    Card("ROLETY") {
        Txt("Wygląd sterowania", T.s20)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Option("Pasek", !s.shutterWindow) { actions.change { it.copy(shutterWindow = false) } }
            Option("Okno z roletą", s.shutterWindow && s.shutterHome) { actions.change { it.copy(shutterWindow = true, shutterHome = true) } }
            Option(if (s.byLocation) "Okno tylko w zakładkach" else "Okno tylko w zakładce Rolety", s.shutterWindow && !s.shutterHome) { actions.change { it.copy(shutterWindow = true, shutterHome = false) } }
        }
        Txt(
            if (!s.shutterWindow) "Przesuń palcem po pasku albo użyj przycisków."
            else "Złap dolną krawędź rolety i przesuń. Polecenie idzie po puszczeniu palca." + if (s.shutterHome) "" else " Na ekranie głównym zostaje pasek.",
            T.s16, C.Mut,
        )
        if (s.shutterWindow) Switch("Pogoda za oknem", s.windowWeather, if (s.city.isEmpty()) "Wybierz miasto w ustawieniach pogody, inaczej zawsze świeci słońce." else "Słońce, księżyc, chmury, deszcz i śnieg w: ${s.city}.") { v -> actions.change { it.copy(windowWeather = v) } }
    }
    Card("TERMOSTATY") {
        Choice("Przyciski − i +", "O ile zmieniają temperaturę. Głowica musi przyjmować ustawienia co 0,1°.", "co 0,5°", "co 0,1°", s.fineStep) { v -> actions.change { it.copy(fineStep = v) } }
    }
    CopyCard(ui, actions, onShare, ask)
    OfflineCard(ui, actions)
}

/** Kopia wygladu: plik albo drugie urzadzenie w tej samej sieci. */
@Composable
private fun CopyCard(ui: UiState, actions: Actions, onShare: (Boolean) -> Unit, ask: (Question) -> Unit) = Card("KOPIA WYGLĄDU") {
    Txt("Boksy, karty, kolejność, ikony i kafelki. Bez konta, haseł, dźwięków i alarmów. Pasuje do urządzeń na tym samym koncie SUPLA.", T.s16, C.Mut)
    Line("Plik", "Zapisz kopię na tym urządzeniu albo wczytaj wcześniejszą.") {
        Btn({ actions.saveLook {} }, Modifier.height(48.dp), "Zapisz", style = T.s16)
        Btn({ ask(Question("Wczytać wygląd z pliku?", "Obecny układ boksów i kart zostanie zastąpiony. Przywrócisz go przyciskiem „Cofnij”.", "Wybierz plik") { actions.loadLook() }) }, Modifier.height(48.dp), "Wczytaj", style = T.s16)
    }
    Line("Drugie urządzenie", "Oba muszą być w tej samej sieci Wi-Fi i mieć Suplusa 0.6.0 lub nowszego.") {
        fun before(send: Boolean, text: String) = ask(Question(if (send) "Wyślij wygląd" else "Odbierz wygląd", text, "", listOf(
            "Zapisz kopię i dalej" to { actions.saveLook { onShare(send) } }, "Dalej bez kopii" to { onShare(send) },
        ), first = true) {})
        Btn({ before(true, "Wygląd z tego urządzenia zastąpi układ na drugim. Dla bezpieczeństwa zapisz najpierw kopię na obu urządzeniach.") }, Modifier.height(48.dp), "Wyślij", style = T.s16)
        Btn({ before(false, "Układ na tym urządzeniu zostanie zastąpiony wyglądem z drugiego. Dla bezpieczeństwa zapisz najpierw kopię na obu urządzeniach.") }, Modifier.height(48.dp), "Odbierz", style = T.s16)
    }
    if (ui.canUndo) Line("Cofnij ostatnią zmianę", "Wraca wygląd sprzed wczytania, odebrania albo przywrócenia domyślnego.") {
        Btn(actions::undoLook, Modifier.height(48.dp), "Cofnij", style = T.s16, fg = C.Orange)
    }
}

/** Kiedy i jak swieci ekran. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DisplayPage(ui: UiState, actions: Actions) {
    val s = ui.settings
    if (ui.canTurn) Card("POŁOŻENIE EKRANU") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((i, n) in listOf("Obracaj z telefonem", "Zawsze pionowo", "Zawsze poziomo").withIndex()) Option(n, s.turn == i) { actions.change { it.copy(turn = i) } }
        }
        Txt(if (s.turn == 0) "Działa, gdy w Androidzie jest włączone automatyczne obracanie ekranu." else "Niezależnie od automatycznego obracania w Androidzie.", T.s16, C.Mut)
    }
    Card("PRZYGASZANIE") {
        val at = DIM.indexOfLast { it <= s.dimSec }.coerceAtLeast(0)
        Stepper(
            "Przygaś ekran po", dimText(s.dimSec), "Czas bez dotykania. Pierwszy dotyk tylko rozjaśnia ekran.",
            less = { actions.change { it.copy(dimSec = DIM[(at - 1).coerceAtLeast(0)]) } },
            more = { actions.change { it.copy(dimSec = DIM[(at + 1).coerceAtMost(DIM.size - 1)]) } },
        )
        if (s.dimSec > 0) Percent("Jasność po przygaszeniu", s.dimLevel, hint = "0% = czarny ekran") { v -> actions.change { it.copy(dimLevel = v) } }
        Txt("Wygaszacz", T.s20)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((i, n) in listOf("Wyłączony", "Zegar", "Zegar z pogodą", "Zegar z prognozą").withIndex()) Option(n, s.saver == i) { actions.change { it.copy(saver = i) } }
        }
        val need = when {
            s.saver == 0 -> null
            s.dimSec == 0 -> "Wygaszacz pojawia się razem z przygaszeniem. Ustaw wyżej, po jakim czasie."
            s.dimLevel == 0 -> "Przy jasności 0% ekran jest czarny. Podnieś ją, żeby widzieć zegar."
            s.saver >= 2 && s.city.isEmpty() -> "Wybierz miasto w Wygląd → Pogoda."
            else -> null
        }
        Txt(need ?: "Włącza się po czasie przygaszenia, z jasnością ustawioną wyżej.", T.s16, if (need != null) C.Orange else C.Mut)
        Switch("Nie wyłączaj ekranu", s.keepOn, "Po wyłączeniu tej opcji ekran gaśnie według ustawień tabletu.") { v -> actions.change { it.copy(keepOn = v) } }
    }
    if (s.dimSec > 0) WakeCard(ui, actions)
    Card("JASNOŚĆ") {
        Switch("Jasność jak w ustawieniach tabletu", s.systemBrightness) { v -> actions.change { it.copy(systemBrightness = v) } }
        if (!s.systemBrightness) Percent("Jasność", s.brightness, min = 5) { v -> actions.change { it.copy(brightness = v) } }
    }
    Card("PANEL ŚCIENNY") {
        Txt("Wracaj na ekran główny", T.s20)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((m, n) in listOf(1 to "po 1 min", 5 to "po 5 min", 15 to "po 15 min", 0 to "nigdy")) Option(n, s.homeAfter == m) { actions.change { it.copy(homeAfter = m) } }
        }
        Txt("Czas bez dotykania, z każdej zakładki oprócz Panel.", T.s16, C.Mut)
        Switch("Pełny ekran", s.fullscreen, "Ukrywa paski Androida. Wysuniesz je, przeciągając od krawędzi.") { v -> actions.change { it.copy(fullscreen = v) } }
        val ask = if (ui.canAutostart) "" else "Wymaga zgody Androida: Wyświetlanie nad innymi aplikacjami."
        Switch("Uruchamiaj po włączeniu tabletu", s.autostart && ui.canAutostart, ask) { v ->
            if (v) actions.withOverlay { it.copy(autostart = true, reopen = true) } else actions.change { it.copy(autostart = false) }
        }
        Switch("Wracaj na ekran po aktualizacji", s.reopen && ui.canAutostart, ask) { v ->
            if (v) actions.withOverlay { it.copy(reopen = true) } else actions.change { it.copy(reopen = false) }
        }
    }
}

@Composable
private fun SoundPage(ui: UiState, actions: Actions) {
    val s = ui.settings
    Card("DŹWIĘK") {
        Switch("Sygnały dźwiękowe", s.soundOn) { v -> actions.change { it.copy(soundOn = v) } }
        if (s.soundOn) Percent("Głośność", s.volume, hint = "Względem głośności alarmów w tablecie.") { v ->
            actions.change { it.copy(volume = v) }
            actions.testSound()
        }
    }
}

/** Tylko na urzadzeniach z bateria. */
@Composable
private fun BatteryPage(ui: UiState, actions: Actions) {
    val s = ui.settings
    if (ui.battery != null) {
        Card("BATERIA TABLETU") { Switch("Pokazuj baterię przy zegarze", s.showBattery) { v -> actions.change { it.copy(showBattery = v) } } }
        ChargeCard(ui, actions)
    }
}

/** Lista rozwijana: w spoczynku widac tylko wybrana pozycje. */
@Composable
private fun DropList(shown: String, items: List<Pair<Int, String>>, chosen: Int, pick: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    @Composable fun row(text: String, on: Boolean, label: String, icon: ImageVector?, click: () -> Unit) = Row(
        Modifier.fillMaxWidth().ring(shape).clip(shape).clickable(onClickLabel = label, onClick = click).height(52.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(text, T.s20, if (on) C.Green else C.Fg, Modifier.weight(1f), lines = 1)
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = C.Mut)
    }
    Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().background(C.Btn, shape)) {
        row(shown, false, if (open) "zwiń listę" else "rozwiń listę", if (open) Icons.Up else Icons.Down) { open = !open }
        if (open) Column(Modifier.fillMaxWidth().heightIn(max = 312.dp).verticalScroll(rememberScrollState())) {
            for ((id, text) in items) row(text, id == chosen, "wybierz", null) { open = false; pick(id) }
        }
    }
}

/** Biale kolko, takie jak na suwaku barwy swiatla. */
@Composable
private fun Knob() = Box(Modifier.size(26.dp).background(C.Fg, CircleShape))

/** Suwak z dwoma uchwytami, co 5%. Miedzy progami zostaje co najmniej 10%. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChargeRange(low: Int, high: Int, set: (Int, Int) -> Unit) {
    var drag by remember(low, high) { mutableStateOf(low.toFloat()..high.toFloat()) }
    fun five(v: Float) = (v / 5).roundToInt() * 5
    val from = five(drag.start)
    val to = five(drag.endInclusive)
    Column(Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Txt("Włącz przy $from%", T.s20, modifier = Modifier.weight(1f), lines = 1)
            Txt("Wyłącz przy $to%", T.s20, lines = 1)
        }
        RangeSlider(
            drag,
            onValueChange = { r ->
                // przy zderzeniu zostaje ten uchwyt, ktorego palec nie rusza
                drag = if (r.endInclusive - r.start >= 10) r
                else if (r.start != drag.start) (drag.endInclusive - 10)..drag.endInclusive
                else drag.start..(drag.start + 10)
            },
            modifier = Modifier.semantics { contentDescription = "progi ładowania" }, valueRange = 20f..95f, steps = 14, onValueChangeFinished = { set(five(drag.start), five(drag.endInclusive)) },
            startThumb = { Knob() }, endThumb = { Knob() },
            track = {
                SliderDefaults.Track(
                    rangeSliderState = it, modifier = Modifier.height(8.dp), colors = SliderDefaults.colors(activeTrackColor = C.Blue, inactiveTrackColor = C.Btn),
                    drawStopIndicator = null, drawTick = { _, _ -> }, thumbTrackGapSize = 0.dp, trackInsideCornerSize = 0.dp,
                )
            },
        )
    }
}

/** Tylko gniazdka, ktore umieja wylaczyc sie na czas: dzieki temu prad wroci nawet wtedy, gdy panel przestanie dzialac. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChargeCard(ui: UiState, actions: Actions) = Card("OCHRONA BATERII TABLETU · EKSPERYMENTALNA") {
    val s = ui.settings
    val sockets = ui.channels.filter { it.timer && (it.func == 130 || it.func == 140) }
    Txt("Gniazdko z ładowarką tabletu", T.s20)
    if (sockets.isEmpty() && s.chargeSocket == 0) Txt("Potrzebne jest gniazdko SUPLA, które umie wyłączyć się na czas. Na tym koncie takiego nie widać.", T.s16, C.Mut)
    else {
        val name = sockets.firstOrNull { it.id == s.chargeSocket }?.name
        DropList(
            if (s.chargeSocket == 0) "Wyłączona" else name ?: "Kanał ${s.chargeSocket} (niewidoczny)",
            listOf(0 to "Wyłączona") + sockets.map { it.id to it.name }, s.chargeSocket,
        ) { id -> actions.change { it.copy(chargeSocket = id) } }
        if (s.chargeSocket != 0) {
            ChargeRange(s.chargeLow, s.chargeHigh) { low, high -> actions.change { it.copy(chargeLow = low, chargeHigh = high) } }
            ui.battery?.let { Txt("Teraz: ${it.level}%. ${it.guard}", T.s16, C.Mut) }
            Txt("OneHome wyłącza gniazdko najwyżej na godzinę i odnawia to, gdy jest na ekranie. Bez niego gniazdko włączy się samo.", T.s16, C.Mut)
            Txt("Ustaw w gniazdku włączanie po zaniku prądu i nie podłączaj do niego niczego poza ładowarką.", T.s16, C.Orange)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WakeCard(ui: UiState, actions: Actions) = Card("ROZJAŚNIANIE BEZ DOTYKU") {
    val s = ui.settings
    val chosen = ui.channels.filter { it.id in s.wakeBy }
    Txt("Czujnik z SUPLA", T.s20)
    Txt(
        if (chosen.isEmpty()) "Przygaszony ekran może rozjaśnić czujnik ruchu albo otwarcia. Zaznacz przy nim „Rozjaśniaj ekran” w Wygląd → Kanały." else "Ekran rozjaśnia: ${chosen.joinToString { it.name }}. Zmienisz to w Wygląd → Kanały.",
        T.s16, C.Mut,
    )
    if (ui.hasCamera) {
        Switch("Kamera tabletu", s.camera, "Ruch przed tabletem rozjaśnia ekran i odkłada przygaszenie. Nie działa po ciemku i zużywa więcej prądu.") { v ->
            if (v) actions.enableCamera() else actions.change { it.copy(camera = false) }
        }
        if (s.camera) {
            Txt("Czułość kamery", T.s20)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((i, n) in listOf("Mała", "Średnia", "Duża").withIndex()) Option(n, s.cameraLevel == i) { actions.change { it.copy(cameraLevel = i) } }
            }
            Txt("Kamera działa tylko przy przygaszonym ekranie i 10 s przed przygaszeniem. Obraz nie jest zapisywany ani wysyłany.", T.s16, C.Mut)
            if (!s.keepOn) Txt("Włącz wyżej „Nie wyłączaj ekranu”. Gdy Android wyłączy ekran, kamera nie działa.", T.s16, C.Orange)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfflineCard(ui: UiState, actions: Actions) = Card("KANAŁY OFFLINE") {
    val s = ui.settings
    Txt("Ukrywaj kanały offline", T.s20)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((h, n) in listOf(-1 to "nigdy", 0 to "od razu", 24 to "po 1 dniu", 168 to "po 7 dniach", 720 to "po 30 dniach")) Option(n, s.hideOffline == h) { actions.change { it.copy(hideOffline = h) } }
    }
    Txt("SUPLA nie podaje, od kiedy urządzenie jest offline, więc panel liczy czas od chwili, gdy sam to zauważy. Po powrocie połączenia kanał sam wraca na ekran. Czujniki zalania, zawory i kanały z „Ostrzegaj” lub „Powiadamiaj” zawsze są widoczne.", T.s16, C.Mut)
    val off = ui.channels.filter { it.func != 0 && !it.child && !it.online && it.id !in s.hidden }
    val gone = ui.hiddenOffline
    val keep = s.watched(ui.channels)
    val rest = off.filter { it.id !in gone && it.id !in keep && it.id in ui.away }
    Line("Teraz offline: ${off.size}, w tym ukryte: ${off.count { it.id in gone }}") {
        if (off.any { it.id in gone && ui.away[it.id]?.put == true }) Btn({ actions.hideOffline(emptySet()) }, Modifier.height(48.dp), "Cofnij ukrycie", style = T.s16)
        if (rest.isNotEmpty()) Btn({ actions.hideOffline(rest.map { it.id }.toSet()) }, Modifier.height(48.dp), "Ukryj teraz wszystkie offline", style = T.s16)
    }
}

@Composable
private fun WeatherCard(ui: UiState, actions: Actions, onPick: () -> Unit) = Card("POGODA NA GÓRZE EKRANU") {
    val s = ui.settings
    var name by rememberSaveable { mutableStateOf("") }
    if (s.city.isNotEmpty()) Line(s.city, if (ui.weather != null) "Pogoda odświeża się co 15 minut. Dotknij jej na górze ekranu, żeby zobaczyć prognozę godzinową na 7 dni." else "Czekam na pogodę...") {
        Btn({ actions.change { it.copy(city = "") } }, Modifier.height(48.dp), "Usuń", style = T.s16, label = "usuń miasto")
    }
    Row(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f)) { Field(if (s.city.isEmpty()) "Miasto" else "Zmień miasto", name, KeyboardType.Text, { actions.findCity(name) }) { name = it } }
        Btn({ actions.findCity(name) }, Modifier.height(56.dp), "Szukaj", style = T.s20)
    }
    when (val f = ui.cities) {
        CitySearch.Idle -> Unit
        CitySearch.Searching -> Txt("Szukam...", T.s16, C.Mut)
        is CitySearch.Failed -> Txt(f.message, T.s16, C.Orange)
        is CitySearch.Found -> for (c in f.list) Btn({
            actions.change { it.copy(city = c.name, cityLat = c.lat.toFloat(), cityLon = c.lon.toFloat()) }
            actions.findCity("")
            name = ""
        }, Modifier.widthIn(max = 640.dp).fillMaxWidth().height(52.dp), if (c.region.isEmpty()) c.name else "${c.name} · ${c.region}", style = T.s16)
    }
    val own = ui.channels.filter { (it.func == 40 || it.func == 45) && (!it.child || it.id == s.outdoor) }
    if (own.isNotEmpty()) {
        val now = own.firstOrNull { it.id == s.outdoor }
        Line("Temperatura", if (now == null) "" else now.temp?.let { "Teraz ${fmt("%.1f°", it)}" } ?: "Czujnik nie podaje odczytu, na razie widać temperaturę z pogody.") {
            Btn(onPick, Modifier.height(48.dp).widthIn(max = 420.dp), now?.name ?: "Z pogody", style = T.s16, pad = PaddingValues(horizontal = 18.dp), label = "wybierz termometr")
            Btn(onPick, Modifier.size(48.dp), icon = Icons.Down, label = "lista termometrów")
        }
        Txt("Własny termometr z SUPLA zastępuje tylko temperaturę. Opis i ikona zostają z pogody.", T.s16, C.Mut)
    }
    Txt("Dane pogodowe: Open-Meteo.com, nazwy miast: GeoNames (CC BY 4.0). Serwis dostaje tylko nazwę i położenie miasta.", T.s16, C.Mut)
}

@Composable
private fun VoicePage(ui: UiState, actions: Actions) {
    val s = ui.settings
    Card("STEROWANIE GŁOSEM") {
        val mode = if (!s.voice) 0 else if (!s.wakeWord) 1 else 2
        Line("Uruchamianie") {
            for ((i, name) in listOf("Wyłączone", "Ikona mikrofonu", "Komenda „OK Supla”").withIndex()) Btn(
                {
                    if (i == 2) actions.enableWakeWord() else actions.change { it.copy(voice = i == 1, wakeWord = false) }
                },
                Modifier.height(48.dp), name, style = T.s16, bg = if (i == mode) C.Acc else C.Btn, fg = if (i == mode) C.OnAcc else C.Fg, pad = PaddingValues(horizontal = 18.dp),
            )
        }
        Txt(
            when (mode) {
                0 -> "Ikona mikrofonu jest ukryta i panel niczego nie słucha."
                1 -> "Panel słucha tylko po dotknięciu ikony mikrofonu. Mowę rozpoznaje usługa z tabletu, zwykle Google."
                else -> "Powiedz „OK Supla”, poczekaj na „Słucham” i wydaj polecenie. Ikona mikrofonu też działa. Komendę (funkcja eksperymentalna) rozpoznaje sam tablet, bez internetu. " +
                    "Dopiero to, co powiesz po niej, trafia do usługi rozpoznawania mowy, zwykle Google."
            },
            T.s16, C.Mut,
        )
        if (s.wakeNote.isNotEmpty() && !s.wakeWord) Txt(s.wakeNote, T.s16, C.Orange)
    }
    if (s.voice && s.wakeWord) MicCard(ui, actions)
    Card("ODPOWIEDZI") {
        Switch("Odpowiadaj głosem", s.voiceAnswer, "Panel mówi, co robi, np. „Włączam: lampa w salonie”. Gdy o coś pyta, możesz odpowiedzieć głosem: „tak”, „nie” albo nazwą. Bramy, drzwi i zawory potwierdzasz tylko na ekranie.") { v -> actions.change { it.copy(voiceAnswer = v) } }
        if (s.voiceAnswer) SpeechLine(ui, actions)
    }
    Card("CO MOŻNA POWIEDZIEĆ") {
        for (x in listOf(
            "Światła i gniazdka: „zapal światło w salonie”, „wyłącz ekspres”, „zgaś wszystkie światła”",
            "Rolety: „zamknij roletę w kuchni”, „ustaw rolety na 40 procent”, „stop roleta salon”",
            "Ogrzewanie: „ustaw 21 stopni w sypialni”, „cieplej w salonie”",
            "Bramy: „otwórz bramę wjazdową”, „zamknij garaż”, „zamknij grupę bramy”. O co panel pyta, ustawisz w Potwierdzeniach.",
            "Sceny i grupy: „uruchom scenę dobranoc”, „przerwij scenę dobranoc”, „włącz grupę ogród”",
            "Pytania: „co jest otwarte”, „jaka jest temperatura w salonie”, „czy brama jest zamknięta”",
        )) Txt(x, T.s20)
        Txt("Używaj nazw kanałów z SUPLA. Gdy panel nie jest pewien, pyta albo nic nie robi.", T.s16, C.Mut)
    }
}

/** O co panel pyta przed wykonaniem polecenia: rodzaje i wyjatki. */
@Composable
private fun ConfirmPage(ui: UiState, actions: Actions, ask: (Question) -> Unit) {
    val asks = ui.settings.asks
    fun set(f: (Asks) -> Asks) = actions.change { it.copy(asks = f(it.asks)) }
    Card("PYTAJ PRZED WYKONANIEM") {
        val w = Modifier.width(76.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Txt("Każdy kafelek możesz ustawić inaczej: przytrzymaj jego nazwę.", T.s16, C.Mut, Modifier.weight(1f))
            Txt("Dotyk", T.s16, C.Mut, w, lines = 1, align = TextAlign.Center)
            Txt("Głos", T.s16, C.Mut, w, lines = 1, align = TextAlign.Center)
        }
        for (t in Ask.entries) Line(t.title, t.hint) {
            Box(w, contentAlignment = Alignment.Center) { if (t.touch == null) Txt("–", T.s20, C.Mut) else Toggle(asks.touch(t), "${t.title}: dotyk") { on -> set { it.withTouch(t, on) } } }
            Box(w, contentAlignment = Alignment.Center) { Toggle(asks.voice(t), "${t.title}: głos") { on -> set { it.withVoice(t, on) } } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Option("Wyłącz wszystkie", false) {
                ask(Question("Wyłączyć wszystkie potwierdzenia?", "Przypadkowe dotknięcie od razu otworzy bramę albo drzwi. Głosem może to zrobić każdy, kogo tablet usłyszy, także telewizor albo ktoś za oknem.", "Wyłącz") { set { it.allOff() } })
            }
            Option("Przywróć domyślne", false) { set { it.copy(touchFlip = emptySet(), voiceFlip = emptySet()) } }
        }
    }
    Card("WYJĄTKI") {
        if (asks.own.isEmpty()) Txt("Nie ma wyjątków. Przytrzymaj nazwę kanału, grupy albo sceny i wybierz „Zawsze pytaj” lub „Nie pytaj”, np. dla gniazdka od pieca.", T.s16, C.Mut)
        for ((key, on) in asks.own) {
            val (subject, id) = key
            val name = when (subject) {
                P.SUBJECT_GROUP -> "Grupa: " + (ui.groups.firstOrNull { it.id == id }?.name ?: "$id")
                P.SUBJECT_SCENE -> "Scena: " + (ui.scenes.firstOrNull { it.id == id }?.name ?: "$id")
                else -> ui.channels.firstOrNull { it.id == id }?.name ?: "Kanał $id"
            }
            Line(name, if (on) "zawsze pyta" else "nie pyta") { Btn({ set { it.withOwn(subject, id, null) } }, Modifier.height(44.dp), "Usuń", label = "usuń wyjątek: $name", style = T.s16) }
        }
    }
    Card("TU PANEL PYTA ZAWSZE") {
        Txt("Zawór zamknięty po zalaniu, brama bez czujnika położenia sterowana głosem, polecenie głosowe, którego panel nie jest pewien, oraz usuwanie ustawień i historii.", T.s16, C.Mut)
    }
}

@Composable
private fun WarningPage(ui: UiState, actions: Actions) {
    val s = ui.settings
    Card("OSTRZEŻENIE O OTWARCIU") {
        Txt(
            if (s.warn.isEmpty()) "Wybierz pilnowane bramy, drzwi i okna w Wygląd → Kanały (przycisk „Ostrzegaj”)." else "Pilnowane kanały: ${s.warn.size}. Zmienisz je w Wygląd → Kanały.",
            T.s16, C.Mut,
        )
        Stepper(
            "Ostrzegaj po", "${s.warnMin} min",
            less = { actions.change { it.copy(warnMin = (it.warnMin - if (it.warnMin > 10) 5 else 1).coerceAtLeast(1)) } },
            more = { actions.change { it.copy(warnMin = (it.warnMin + if (it.warnMin >= 10) 5 else 1).coerceAtMost(120)) } },
        )
        Line("Sygnał") {
            for ((i, name) in Signals.NAMES.withIndex()) Btn(
                { actions.change { it.copy(warnSound = i) }; actions.testSound() }, Modifier.size(120.dp, 48.dp), name, style = T.s16,
                bg = if (i == s.warnSound) C.Acc else C.Btn, fg = if (i == s.warnSound) C.OnAcc else C.Fg,
            )
        }
        Switch("Cisza nocna", s.warnQuiet, "W tych godzinach ostrzeżenie jest tylko na ekranie.") { v -> actions.change { it.copy(warnQuiet = v) } }
        if (s.warnQuiet) {
            fun hour(m: Int) = "%02d:%02d".format(m / 60, m % 60)
            fun move(m: Int, d: Int) = (m + d + 1440) % 1440
            Stepper("Od", hour(s.warnFrom), less = { actions.change { it.copy(warnFrom = move(it.warnFrom, -30)) } }, more = { actions.change { it.copy(warnFrom = move(it.warnFrom, 30)) } })
            Stepper("Do", hour(s.warnTo), less = { actions.change { it.copy(warnTo = move(it.warnTo, -30)) } }, more = { actions.change { it.copy(warnTo = move(it.warnTo, 30)) } })
        }
    }
}

@Composable
private fun AccountPage(ui: UiState, actions: Actions, ask: (Question) -> Unit) {
    Card("KONTO SUPLA") { AccountForm(ui, actions) }
    Card("USTAWIENIA") {
        Line("Usuń wszystkie ustawienia", "Panel zapomni konto i kanały i zarejestruje się w SUPLA jako nowa aplikacja.") {
            Btn({
                ask(Question("Usunąć ustawienia?", "Tego nie można cofnąć. Trzeba będzie połączyć panel z kontem SUPLA od nowa.", "Usuń") { actions.erase() })
            }, Modifier.size(160.dp, 52.dp), "Usuń", fg = C.Red)
        }
    }
}

/** Formularz konta, wspolny dla pierwszego uruchomienia i strony Konto SUPLA. */
@Composable
fun AccountForm(ui: UiState, actions: Actions) {
    var email by rememberSaveable { mutableStateOf(ui.settings.email) }
    var server by rememberSaveable { mutableStateOf(ui.settings.server) }
    var password by remember { mutableStateOf("") }
    val go = { actions.connect(email, server, password) }
    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Field("E-mail konta SUPLA", email, KeyboardType.Email) { email = it }
        Field("Serwer (puste = znajdź automatycznie)", server, KeyboardType.Uri) { server = it }
        Field("Hasło konta (opcjonalne, nie jest zapisywane)", password, KeyboardType.Password, go) { password = it }
        val status = when {
            ui.setupError.isNotEmpty() -> ui.setupError to C.Red
            ui.connecting -> "Szukam serwera..." to C.Yellow
            !ui.settings.configured -> null
            ui.link.link == Link.ERROR -> "SUPLA: ${ui.link.detail}" to C.Orange
            else -> linkText(ui.link)
        }
        if (status != null) Txt(status.first, T.s20, status.second)
        if (ui.link.code == SuplaClient.CODE_CERTIFICATE) {
            Txt("Potwierdź tylko wtedy, gdy wiesz, że na serwerze wymieniono certyfikat. Inaczej ktoś może podszywać się pod serwer.", T.s16, C.Mut)
            Btn(actions::acceptCertificate, Modifier.fillMaxWidth().height(52.dp), "Zaufaj nowemu certyfikatowi", fg = C.Orange)
        }
        Btn(go, Modifier.fillMaxWidth().height(60.dp), "Połącz", style = T.s24, bg = C.Acc, fg = C.OnAcc, enabled = !ui.connecting)
    }
}

@Composable
internal fun fieldColors(back: Color = Color.Transparent) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = C.Fg, unfocusedTextColor = C.Fg, cursorColor = C.Acc, focusedBorderColor = C.Acc, unfocusedBorderColor = C.Btn,
    focusedContainerColor = back, unfocusedContainerColor = back,
)

@Composable
internal fun Field(label: String, value: String, type: KeyboardType, done: (() -> Unit)? = null, change: (String) -> Unit) = OutlinedTextField(
    value, change, Modifier.fillMaxWidth(), textStyle = T.s20, singleLine = true, label = { Txt(label, T.s16, C.Mut) },
    visualTransformation = if (type == KeyboardType.Password) PasswordVisualTransformation() else VisualTransformation.None,
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = type, imeAction = if (done != null) ImeAction.Go else ImeAction.Next),
    keyboardActions = KeyboardActions(onGo = { done?.invoke() }),
    colors = fieldColors(),
)

// ---------------- Powiadomienia ----------------
/** Ustawienia powiadomien i cala historia, podzielona na dni. */
/** Proba glosu albo podpowiedz, gdy tablet nie ma polskiego. */
@Composable
private fun SpeechLine(ui: UiState, actions: Actions) = if (ui.speech == SpeechStatus.MISSING) Line("Brak polskiego głosu", "Zainstaluj polski głos w ustawieniach Androida, np. w usłudze mowy Google, i wypróbuj jeszcze raz.") {
    Btn(actions::speechSettings, Modifier.height(48.dp), "Ustawienia mowy", style = T.s16)
    Btn(actions::testSpeech, Modifier.height(48.dp), "Wypróbuj głos", style = T.s16)
} else Line("Głos tabletu", "Głośność ustawisz w Urządzenie → Dźwięk. Gdy panel mówi, nie słucha „OK Supla”.") {
    Btn(actions::testSpeech, Modifier.height(48.dp), "Wypróbuj głos", style = T.s16)
}

/** Rodzaje kanalow, ktore powiadamiaja. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoticeTypes(ui: UiState, actions: Actions) {
    val s = ui.settings
    val types = remember(ui.channels) { ui.channels.filter { it.func != 0 && (!it.child || it.watchable || it.func == 1000) }.groupBy { noticeType(it.func) } }
    Txt("Powiadamiaj o zmianach", T.s20)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (t in NoticeType.entries) types[t]?.let { list ->
            val n = list.count { s.notifies(it.id, it.func) }
            Option(if (n == 0 || n == list.size) t.title else "${t.title} · $n z ${list.size}", n > 0) { actions.change { it.withType(t, n < list.size, ui.channels) } }
        }
    }
    Txt("Jedno dotknięcie włącza albo wyłącza cały rodzaj. Pojedyncze kanały zmienisz przyciskiem „Powiadamiaj” w Wygląd → Kanały, tam też ustawisz progi temperatury i mocy.", T.s16, C.Mut)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoticesPage(ui: UiState, actions: Actions, ask: (Question) -> Unit) {
    val s = ui.settings
    val days = remember(ui.notices) { byDay(ui.notices) }
    val seen = remember { s.noticesSeen }
    LaunchedEffect(ui.notices.size) { if (unread(ui) > 0) actions.readNotices() }
    var setup by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Option("Historia", !setup) { setup = false }
        Option("Ustawienia powiadomień", setup) { setup = true }
    }
    LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (setup) item {
            Card("USTAWIENIA") {
                NoticeTypes(ui, actions)
                Choice("Nowe powiadomienie", if (s.noticePopup) "Okienko na ekranie i czerwony dzwonek. Ekran się rozjaśnia." else "Tylko czerwony dzwonek, do ręcznego odczytania.", "Tylko dzwonek", "Okienko na ekranie", s.noticePopup) { v -> actions.change { it.copy(noticePopup = v) } }
                Txt("Dźwięk", T.s20)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((name, kind) in Signals.NOTICE) Option(name, s.noticeSound == kind) { actions.change { it.copy(noticeSound = kind) }; actions.testNotice(kind) }
                }
                Txt("Czytaj powiadomienia na głos", T.s20)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((i, name) in listOf("Nie czytaj", "Tylko alarmy", "Wszystkie").withIndex()) Option(name, s.noticeRead == i) { actions.change { it.copy(noticeRead = i) } }
                }
                if (s.noticeRead > 0) SpeechLine(ui, actions)
                if (!s.soundOn) Txt("Sygnały dźwiękowe są wyłączone w Urządzenie → Dźwięk.", T.s16, C.Orange)
                else if (s.warnQuiet) Txt("W ciszy nocnej (Ostrzeżenia) dźwięk i głos mają tylko zalanie i awarie zaworów.", T.s16, C.Mut)
                Switch("Słaba bateria", s.noticeBattery, "Dla wszystkich urządzeń, które podają jej poziom.") { v -> actions.change { it.copy(noticeBattery = v) } }
                Switch("Urządzenie offline", s.noticeOffline, "Po 10 minutach, dla kanałów z włączonym „Powiadamiaj”.") { v -> actions.change { it.copy(noticeOffline = v) } }
                Txt("Powiadomienia tworzy OneHome i tylko wtedy, gdy jest na ekranie. Nie są to powiadomienia ustawione w SUPLA Cloud.", T.s16, C.Mut)
            }
        }
        if (!setup) item {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(if (ui.notices.isEmpty()) "HISTORIA" else "HISTORIA · ${ui.notices.size}", T.s16, C.Mut, Modifier.weight(1f), lines = 1)
                if (ui.notices.isNotEmpty()) Btn({ ask(Question("Wyczyścić historię?", "Usunięte zostaną wszystkie powiadomienia z tego tabletu, także z listy pod dzwonkiem.", "Wyczyść") { actions.clearNotices() }) }, Modifier.height(44.dp), "Wyczyść historię", style = T.s16)
            }
        }
        if (!setup && days.isEmpty()) item { Txt("Nie ma jeszcze żadnych powiadomień.", T.s20, C.Mut, Modifier.padding(16.dp)) }
        if (!setup) for ((day, list) in days) {
            item { Txt(dayTitle(day, ui.now.toLocalDate()), T.s16, C.Mut, Modifier.padding(start = 16.dp, top = 8.dp), lines = 1) }
            items(list) { NoticeRow(it, ui.now, it.at > seen, days = false) }
        }
    }
    }
}

/** Prog powiadomienia: brak albo wartosc zmieniana przyciskami. */
@Composable
private fun LimitLine(title: String, value: Int?, unit: String, step: Int, start: Int, set: (Int?) -> Unit) = Line(title) {
    if (value != null) Btn({ set(null) }, Modifier.height(48.dp), "Wyłącz", style = T.s16, label = "$title: wyłącz")
    Btn({ set(if (value == null) start else value - step) }, Modifier.size(48.dp), "−", label = "$title: mniej", style = T.s24, pad = PaddingValues(0.dp))
    Txt(value?.let { "$it$unit" } ?: "brak", T.s20, modifier = Modifier.width(110.dp), lines = 1, align = TextAlign.Center)
    Btn({ set(if (value == null) start else value + step) }, Modifier.size(48.dp), "+", label = "$title: więcej", style = T.s24, pad = PaddingValues(0.dp))
}

// ---------------- Kanaly ----------------
@Composable
private fun ChannelsPage(ui: UiState, actions: Actions) {
    val s = ui.settings
    val byId = remember(ui.channels) { ui.channels.associateBy { it.id } }
    // te same grupy co na ekranie: rodzaj urzadzenia albo lokalizacja i rodzaj
    val groups = remember(ui.channels, s.order, s.byLocation) {
        val rooms = ui.channels.mapNotNull { it.room?.id }.distinct()
        ordered(ui.channels, s.order).filter { it.func != 0 && (!it.child || it.watchable) }.groupBy { groupOf(it, s.byLocation) }
            .toList().sortedWith(compareBy({ rooms.indexOf(it.first.first) }, { it.first.second }))
    }
    var query by rememberSaveable { mutableStateOf("") }
    val searching = query.isNotBlank()
    fun <K> only(l: List<K>, texts: (K) -> Array<String>) = if (searching) l.filter { matches(query, *texts(it)) } else l
    val scenes = only(ui.scenes) { arrayOf(it.name, "scena sceny") }
    val sets = only(ui.groups) { arrayOf(it.name, "grupa grupy") }
    val shown = groups.map { (g, l) -> g to only(l) { arrayOf(it.name, funcName(it.func), g.second.title, it.room?.name ?: "") } }.filter { it.second.isNotEmpty() }
    val total = ui.scenes.size + ui.groups.size + groups.sumOf { it.second.size }
    val hits = scenes.size + sets.size + shown.sumOf { it.second.size }
    val scroll = rememberLazyListState()
    LaunchedEffect(query) { scroll.scrollToItem(0) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    SearchField(query, if (searching) "$hits z $total" else "") { query = it }
    LazyColumn(Modifier.fillMaxWidth().weight(1f), scroll, contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (!searching) item {
            if (s.boxes != null) Card("EKRAN GŁÓWNY") {
                Txt("Masz własny układ boksów. Przycisk „Ekran główny” niżej dopisuje kanał do boksu z jego rodzajem albo go zabiera. Kolejność zmienisz w boksie: przytrzymaj jego tytuł.", T.s16, C.Mut)
            } else Card("EKRAN GŁÓWNY") {
                if (s.homeChannels == null) Txt("Panel sam wybiera kanały, są one niżej zaznaczone. Aby zmienić wybór, dotknij „Ekran główny” przy kanale.", T.s16, C.Mut)
                else if (s.favourites.isEmpty()) Txt("Na ekranie głównym nie ma żadnych kanałów. Dodasz je niżej przyciskiem „Ekran główny”.", T.s16, C.Mut)
                for ((i, id) in s.favourites.withIndex()) Line(byId[id]?.name ?: "Kanał $id (niewidoczny)") {
                    fun swap(d: Int) = actions.change { c ->
                        c.copy(favourites = c.favourites.toMutableList().apply { if (i + d in indices && i in indices) add(i + d, removeAt(i)) })
                    }
                    Btn({ swap(-1) }, Modifier.size(48.dp), icon = Icons.Up, label = "wyżej", enabled = i > 0)
                    Btn({ swap(1) }, Modifier.size(48.dp), icon = Icons.Down, label = "niżej", enabled = i < s.favourites.size - 1)
                    Btn({ actions.change { it.copy(favourites = it.favourites - id, homePicked = true) } }, Modifier.height(48.dp), "Usuń", style = T.s16)
                }
                if (s.homeChannels != null) Btn({ actions.change { it.copy(favourites = emptyList(), homePicked = false) } }, Modifier.height(48.dp), "Wybieraj automatycznie", style = T.s16)
            }
        }
        if (!searching && groups.isNotEmpty()) item {
            Card("KOLEJNOŚĆ W ZAKŁADKACH") {
                Txt("Strzałki przy kanałach niżej ustawiają ich kolejność w zakładkach. Na karcie z własnym układem kolejność zmienisz w boksie.", T.s16, C.Mut)
                if (s.order.isNotEmpty()) Btn({ actions.change { it.copy(order = emptyList()) } }, Modifier.height(48.dp), "Przywróć kolejność z SUPLA", style = T.s16)
            }
        }
        for ((title, list) in listOf("SCENY" to scenes.map { it.id to it.name.ifBlank { "Scena ${it.id}" } }, "GRUPY" to sets.map { it.id to it.name.ifBlank { "Grupa ${it.id}" } })) if (list.isNotEmpty()) {
            val scene = title == "SCENY"
            item(key = title) { Txt(title, T.s16, C.Mut, Modifier.padding(start = 16.dp, top = 8.dp), lines = 1) }
            items(list, key = { "$title${it.first}" }) { (id, name) ->
                val item = BoxItem(if (scene) ItemKind.SCENE else ItemKind.GROUP, id)
                Row(Modifier.fillMaxWidth().background(C.Card, RoundedCornerShape(16.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Txt(name, T.s20, modifier = Modifier.weight(1f), lines = 1)
                    Option("Ekran główny", s.onHome(item)) { actions.change { it.flipHome(item, title) } }
                }
            }
        }
        for ((group, list) in shown) {
            item(key = "$group") {
                val room = list[0].room?.name?.takeIf { s.byLocation }
                Txt(if (room != null) "${room.uppercase()} · ${group.second.title}" else group.second.title, T.s16, C.Mut, Modifier.padding(start = 16.dp, top = 8.dp), lines = 1)
            }
            itemsIndexed(list, key = { _, v -> v.id }) { i, v -> ChannelOptions(v, ui, actions, !searching && !v.child && i > 0, !searching && !v.child && i < list.size - 1) }
        }
        if (searching && hits == 0) item { Txt("Nic nie pasuje do „${query.trim()}”.", T.s20, C.Mut, Modifier.padding(20.dp)) }
        if (groups.isEmpty()) item { Txt("Kanały pojawią się po połączeniu z SUPLA.", T.s20, C.Mut, Modifier.padding(20.dp)) }
    }
    }
}

/** Lupka: lista zaweza sie w trakcie pisania. */
@Composable
internal fun SearchField(query: String, count: String, change: (String) -> Unit) = OutlinedTextField(
    query, change, Modifier.fillMaxWidth(), textStyle = T.s20, singleLine = true,
    placeholder = { Txt("Szukaj kanału, sceny lub grupy", T.s20, C.Mut, lines = 1) },
    leadingIcon = { Icon(Icons.Search, null, Modifier.size(22.dp), tint = if (query.isEmpty()) C.Mut else C.Fg) },
    trailingIcon = if (query.isEmpty()) null else ({
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(count, T.s16, C.Mut, lines = 1)
            Btn({ change("") }, Modifier.padding(horizontal = 6.dp).size(44.dp), icon = Icons.Close, label = "wyczyść", bg = C.Card)
        }
    }),
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
    shape = RoundedCornerShape(14.dp), colors = fieldColors(C.Card),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChannelOptions(v: ChannelView, ui: UiState, actions: Actions, up: Boolean, down: Boolean) {
    val s = ui.settings
    Column(Modifier.fillMaxWidth().background(C.Card, RoundedCornerShape(16.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(v.name, T.s20, modifier = Modifier.weight(1f), lines = 1)
            if (!v.online) OfflineMark()
            BatteryIcon(v.battery, percent = true)
            Txt(funcName(v.func) + (if (v.kind == Kind.READONLY && v.state.isNotEmpty()) " · ${v.state}" else ""), T.s16, C.Mut, lines = 1)
            if (up || down) {
                fun move(by: Int) = actions.change { it.copy(order = moved(ui.channels, it.order, v.id, by, it.byLocation)) }
                Btn({ move(-1) }, Modifier.size(48.dp), icon = Icons.Up, label = "wyżej w zakładce", enabled = up)
                Btn({ move(1) }, Modifier.size(48.dp), icon = Icons.Down, label = "niżej w zakładce", enabled = down)
            }
        }
        ChannelSwitches(v, ui, actions)
    }
}

/** Ustawienia jednego kanalu: te same na stronie Kanaly i w oknie po przytrzymaniu kafelka. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChannelSwitches(v: ChannelView, ui: UiState, actions: Actions) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val s = ui.settings
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        fun flip(set: Set<Int>) = if (v.id in set) set - v.id else set + v.id
        if (!v.child) Option("Ekran główny", channelOnHome(ui, v.id)) { actions.change { it.flipChannelHome(ui, v.id, sectionOf(v, true).title) } }
        if (!v.child) Option("Ukryj", v.id in s.hidden) { actions.change { it.copy(hidden = flip(it.hidden)) } }
        if (canWarn(v.func)) Option("Ostrzegaj", v.id in s.warn) { actions.change { it.copy(warn = flip(it.warn)) } }
        if (canNotify(v.func)) Option("Powiadamiaj", s.notifies(v.id, v.func)) { actions.change { it.copy(notifyFlip = flip(it.notifyFlip)) } }
        if (hasLimit(v.func)) Option("Powiadamiaj", v.id in s.limits) {
            actions.change { it.copy(limits = if (v.id in it.limits) it.limits - v.id else it.limits + (v.id to if (isMeasure(v.func)) Limit(high = 30) else Limit(high = 3000))) }
        }
        if (canWake(v.func)) Option("Rozjaśniaj ekran", v.id in s.wakeBy) { actions.change { it.copy(wakeBy = flip(it.wakeBy)) } }
        if (canBeSensor(v.func)) Option("Pokazuj jako czujnik", v.sensorOnly) { actions.change { it.copy(asSensor = flip(it.asSensor)) } }
        if (canInvert(v.func) || v.sensorOnly) Option("Odwróć czujnik", v.id in s.inverted) { actions.change { it.copy(inverted = flip(it.inverted)) } }
        if (v.func == 40 || v.func == 45) Option("Termometr zewnętrzny", v.id == s.outdoor) {
            actions.change { it.copy(outdoor = if (it.outdoor == v.id) 0 else v.id) }
        }
    }
    if (v.child && v.owner != null) Txt("Przypisany do: ${v.owner}. Widać go na tamtym kafelku.", T.s16, C.Mut)
    s.limits[v.id]?.let { l ->
        fun set(n: Limit) = actions.change { it.copy(limits = it.limits + (v.id to n)) }
        if (isMeasure(v.func)) {
            LimitLine("Temperatura powyżej", l.high, "°", 1, 30) { set(l.copy(high = it)) }
            LimitLine("Temperatura poniżej", l.low, "°", 1, 5) { set(l.copy(low = it)) }
        } else LimitLine("Moc powyżej", l.high, " W", 100, 3000) { set(l.copy(high = it?.coerceAtLeast(100))) }
    }
    ui.away[v.id]?.takeIf { !v.online }?.let { a ->
        val since = awayText(LocalDateTime.ofInstant(Instant.ofEpochMilli(a.since), ZoneId.systemDefault()), ui.now)
        Txt("Offline co najmniej od $since" + if (v.id in ui.hiddenOffline) ", dlatego ukryty" else "", T.s16, C.Mut)
    }
    if (canInvert(v.func) && v.id in s.inverted) Txt("Sprawdź, czy ten czujnik nie jest już odwrócony w SUPLA Cloud. Odwrócenie w obu miejscach się znosi.", T.s16, C.Orange)
    if (v.sensorOnly) Txt("Panel tylko pokazuje, czy jest załączony. Dotknięcie i głos go nie przełączą.", T.s16, C.Mut)
}

@Composable
internal fun Option(text: String, on: Boolean, onClick: () -> Unit) = Btn(
    onClick, Modifier.height(44.dp), text, style = T.s16, bg = if (on) C.Acc else C.Btn, fg = if (on) C.OnAcc else C.Fg, pad = PaddingValues(horizontal = 16.dp),
)
