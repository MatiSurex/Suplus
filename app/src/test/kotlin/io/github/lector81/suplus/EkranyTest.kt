package io.github.lector81.suplus

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.assertIsNotEnabled
import io.github.lector81.suplus.core.Paid
import io.github.lector81.suplus.core.Bill
import io.github.lector81.suplus.core.Waste
import io.github.lector81.suplus.core.Series
import io.github.lector81.suplus.core.chartEdges
import io.github.lector81.suplus.core.Measure
import io.github.lector81.suplus.core.VoiceReply
import io.github.lector81.suplus.core.Span
import io.github.lector81.suplus.core.Period
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onAllNodesWithContentDescription
import io.github.lector81.suplus.ui.ChartBox
import io.github.lector81.suplus.ui.Shade
import io.github.lector81.suplus.ui.WeatherIcon
import io.github.lector81.suplus.ui.cityLines
import io.github.lector81.suplus.ui.C
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsNotDisplayed
import io.github.lector81.suplus.core.Scene
import io.github.lector81.suplus.core.Group
import java.time.LocalDate
import java.time.ZonedDateTime
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import io.github.lector81.suplus.core.Notice
import io.github.lector81.suplus.core.Limit
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performTextReplacement
import io.github.lector81.suplus.core.Boxes
import io.github.lector81.suplus.core.BoxItem
import io.github.lector81.suplus.core.HomeBox
import io.github.lector81.suplus.core.ItemKind
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.lector81.suplus.core.Away
import io.github.lector81.suplus.core.ChartKey
import io.github.lector81.suplus.core.Range
import io.github.lector81.suplus.core.Assigned
import io.github.lector81.suplus.core.Battery
import io.github.lector81.suplus.core.GateLook
import io.github.lector81.suplus.core.DoorSensors
import io.github.lector81.suplus.core.Hearing
import io.github.lector81.suplus.core.Mic
import io.github.lector81.suplus.core.withDoors
import io.github.lector81.suplus.core.Link
import io.github.lector81.suplus.core.LinkStatus
import io.github.lector81.suplus.core.Meter
import io.github.lector81.suplus.core.Phase
import io.github.lector81.suplus.core.Reading
import io.github.lector81.suplus.core.colorParam
import io.github.lector81.suplus.core.Units
import io.github.lector81.suplus.core.Op
import io.github.lector81.suplus.core.SuplaChannel
import io.github.lector81.suplus.core.Tab
import io.github.lector81.suplus.core.Ask
import io.github.lector81.suplus.core.Asks
import io.github.lector81.suplus.core.P
import io.github.lector81.suplus.core.VoiceCommand
import io.github.lector81.suplus.core.VoiceParser
import io.github.lector81.suplus.core.viewsOf
import io.github.lector81.suplus.ui.Actions
import io.github.lector81.suplus.ui.Page
import io.github.lector81.suplus.ui.PanelScreen
import io.github.lector81.suplus.ui.pagesOf
import io.github.lector81.suplus.ui.boxesOf
import io.github.lector81.suplus.ui.flipChannelHome
import io.github.lector81.suplus.ui.channelOnHome
import io.github.lector81.suplus.ui.UiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import androidx.compose.ui.graphics.asImageBitmap
import io.github.lector81.suplus.core.NibeReg
import io.github.lector81.suplus.core.PumpLink
import io.github.lector81.suplus.core.PumpState
import java.time.ZoneId

/** Rysuje ekrany z przykladowymi kanalami (te same co w SupLans) do docs/ i sprawdza, co wysylaja przyciski. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-mdpi", application = android.app.Application::class)
class EkranyTest {
    @get:Rule val rule = createComposeRule()

    private fun hvac(set: Int, flags: Int) = (2L shl 8) or (set.toLong() shl 16) or (flags.toLong() shl 48)
    private fun humTemp(t: Int, h: Int) = (t.toLong() and 0xFFFFFFFFL) or (h.toLong() shl 32)

    private val raw = listOf(
        SuplaChannel(1, 20, true, true, sub0 = 1, caption = "Brama wjazdowa"),
        SuplaChannel(2, 10, true, true, sub1 = 1, caption = "Furtka", battery = Battery(55, false)),
        SuplaChannel(3, 420, true, value = hvac(2200, 5), caption = "Salon", thermoId = 30),
        SuplaChannel(4, 420, true, value = hvac(1950, 17), caption = "Sypialnia", thermoId = 31),
        SuplaChannel(5, 110, true, value = 100, caption = "Salon"),
        SuplaChannel(6, 110, true, value = 60, caption = "Kuchnia"),
        SuplaChannel(7, 110, true, value = 0, caption = "Sypialnia"),
        SuplaChannel(8, 110, true, value = 30, caption = "Gabinet"),
        SuplaChannel(9, 230, true, value = 0, caption = "Okno – kuchnia", battery = Battery(85, false)),
        SuplaChannel(10, 1000, true, value = 0, caption = "Zalanie – łazienka"),
        SuplaChannel(11, 1010, true, value = 0, caption = "Ruch – garaż"),
        SuplaChannel(12, 42, true, value = humTemp(0, 47000), caption = "Wilgotność – salon", battery = Battery(12, false)),
        SuplaChannel(13, 100, true, value = 1, caption = "Drzwi wejściowe"),
        SuplaChannel(14, 140, true, value = 1, caption = "Salon"),
        SuplaChannel(15, 140, true, value = 0, caption = "Ogród"),
        SuplaChannel(16, 180, true, value = 0, caption = "Podjazd"),
        SuplaChannel(17, 45, true, value = humTemp(-2400, 86000), caption = "Taras"),
        SuplaChannel(18, 500, true, value = 1, caption = "Zawór wody"),
        SuplaChannel(19, 130, true, value = 1, caption = "Gniazdko biurko", timer = true),
        SuplaChannel(20, 130, true, value = 0, caption = "Gniazdko TV"),
        SuplaChannel(21, 960, true, value = 0, caption = "Pompa obiegowa"),
        SuplaChannel(22, 40, false, caption = "Piwnica", battery = Battery(8, false)),
        SuplaChannel(23, 520, true, value = 12.638.toRawBits(), caption = "Bateria skrzynki", units = Units("", " V", 2)),
        SuplaChannel(24, 330, true, value = 123_456, caption = "Woda"),
        SuplaChannel(39, 320, true, value = 2_418_310, caption = "Gaz"), SuplaChannel(40, 340, true, value = 14_820, caption = "Ciepło"),
        SuplaChannel(25, 420, true, value = hvac(2400, 9), caption = "Klimatyzacja"),
        SuplaChannel(26, 420, true, value = 1L shl 8, caption = "Łazienka"),
        SuplaChannel(27, 420, false, caption = "Garaż"),
        SuplaChannel(28, 230, false, caption = "Okno – strych", battery = Battery(null, true)),
        SuplaChannel(32, 205, true, value = 60L or (80L shl 8) or (0xFFL shl 16) or (0x40L shl 24) or (0x00L shl 32) or (30L shl 56), caption = "Taśma LED"),
        SuplaChannel(33, 180, true, value = 45, caption = "Stół"),
        SuplaChannel(34, 500, true, value = 1L or (1L shl 8), caption = "Zawór ogrodu"),
        SuplaChannel(35, 500, true, value = 0, caption = "Zawór gazu"),
        SuplaChannel(36, 310, true, value = 12_345L shl 8, caption = "Gniazdko pralki", meter = Meter(37.1, listOf(Phase(1, 243.1, 0.29, 37.1)))),
        SuplaChannel(37, 310, true, value = 987_654L shl 8, caption = "Licznik główny", meter = Meter(1922.0, listOf(Phase(1, 231.0, 2.1, 480.0), Phase(2, 229.5, 6.2, 1420.0), Phase(3, 233.2, 0.11, 22.0)), 9876.54, 1234.561)),
        SuplaChannel(38, 310, true, value = 4_200L shl 8, caption = "Stary licznik"),
        SuplaChannel(30, 40, true, value = 21.4.toRawBits(), parentId = 3),
        SuplaChannel(31, 40, true, value = 19.6.toRawBits(), parentId = 4, battery = Battery(64, false)),
    ).map { c ->
        val place = listOf("Salon" to listOf(3, 5, 12, 14, 19, 20, 30, 32, 33, 25), "Kuchnia" to listOf(6, 9, 36), "Sypialnia" to listOf(4, 7, 31), "Łazienka" to listOf(10, 26), "Pokój dzieci" to listOf(8, 28), "Wejście i ogród" to listOf(1, 2, 13, 15, 16, 17, 34)).withIndex()
            .firstOrNull { c.id in it.value.second }
        if (place == null) c.copy(locationId = 99, location = "Garaż") else c.copy(locationId = place.index + 1, location = place.value.first)
    }
    private val at = LocalDateTime.of(2026, 12, 21, 14, 32).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val views = viewsOf(raw, emptySet(), mapOf(22 to Reading(8.5.toRawBits(), at)))
    private val sent = ArrayList<String>()
    private var changed: Settings? = null
    private var filmed: String? = null
    private val actions = object : Actions {
        override fun send(op: Op, id: Int, param: Int) { sent += "$op $id $param" }
        override fun change(f: (Settings) -> Settings) { changed = f(Settings(chargeSocket = 19)) }
        override fun connect(email: String, server: String, password: String) = Unit
        override fun acceptCertificate() = Unit
        override fun erase() = Unit
        override fun say(text: String) = Unit
        override fun muteWarning() { sent += "mute" }
        override fun testSound() = Unit
        override fun checkUpdate() = Unit
        override fun installUpdate() = Unit
        override fun group(op: Op, id: Int, param: Int) { sent += "grupa $op $id $param" }
        override fun scene(id: Int, run: Boolean) { sent += "scena $id $run" }
        override fun history(id: Int?) = Unit
        override fun cameras(what: String?) { filmed = what }
        override fun allowReminders(again: Boolean) { if (again) sent += "zgoda" }
        override fun saveDates() { sent += "kopia" }
        override fun loadDates() { sent += "wczytaj" }
        override fun pickWaste() { sent += "harmonogram" }
        override fun trustConsole() { sent += "konsola" }
        override fun pump(r: io.github.lector81.suplus.core.NibeReg, raw: Int) { sent += "pompa $r $raw" }
        override fun chart(what: Pair<io.github.lector81.suplus.core.CounterRef, ChartKey>?) { viewed = what?.second }
        override fun keepLook() { sent += "zapamietaj" }
        override fun undoLook() { sent += "cofnij" }
        override fun saveLook(then: () -> Unit) { sent += "zapisz"; then() }
        override fun loadLook() { sent += "wczytaj" }
        override fun shareLook(send: Boolean) { sent += "przekaz $send" }
        override fun shareCode(code: String) { sent += "kod $code" }
        override fun closeShare() { sent += "koniec" }
        override fun linkDevice(send: Boolean) { sent += "polacz $send" }
        override fun syncNow() { sent += "uzgodnij" }
        override fun unlink() { sent += "rozlacz" }
        override fun watchMic(on: Boolean) = Unit
        override fun readNotices() { sent += "przeczytane" }
        override fun clearNotices() { sent += "wyczysc" }
        override fun testNotice(kind: Int) { sent += "dzwiek $kind" }
        override fun hideOffline(ids: Set<Int>) { sent += "offline ${ids.sorted()}" }
        override fun testSpeech() { sent += "mow" }
        override fun speechSettings() { sent += "ustawienia mowy" }
        override fun findCity(name: String) { sent += "miasto $name" }
        override fun withOverlay(f: (Settings) -> Settings) { sent += "zgoda"; change(f) }
        override fun listen() { sent += "listen" }
        override fun enableWakeWord() { sent += "wake" }
        override fun enableCamera() { sent += "kamera" }
        override fun closeVoice() { sent += "close" }
        override fun pickVoice(r: VoiceReply) { if (r is VoiceReply.Run) runVoice(r.commands) else sent += "wybor $r" }
        override fun runVoice(commands: List<VoiceCommand>) { commands.forEach { sent += "${it.op} ${it.id} ${it.param}" } }
    }
    private val state = UiState(
        settings = Settings(
            server = "svr5.supla.org", email = "jan@example.com", setupDone = true, logoSeen = true, outdoor = 17, city = "Poznań", warn = setOf(1, 9),
            favourites = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16),
        ),
        link = LinkStatus(Link.OK), channels = views, now = LocalDateTime.of(2026, 12, 21, 18, 42), version = "0.1.0", weather = Weather(-1.2, 3, true),
    )

    private fun show(ui: UiState = state, tab: Tab = Tab.HOME, page: Page = Page.STATUS) = rule.setContent { PanelScreen(ui, actions, tab, page) }
    private fun shot(name: String) = rule.onRoot().captureRoboImage("../docs/$name.png")

    @Test fun glowny() { show(); shot("ekran-glowny") }
    // ---- 0.3.0 ----
    private fun set(f: Settings.() -> Settings) = state.copy(settings = state.settings.f())
    private val big = set { copy(bigTiles = true) }
    private val rooms = set { copy(byLocation = true) }

    @Test fun duzeKafelki() { show(big, Tab.LIGHTS); shot("ekran-duze-kafelki") }
    @Test fun glownyDuzeKafelki() { show(big); shot("ekran-glowny-duze") }
    @Test fun swiatla() { show(tab = Tab.LIGHTS); shot("ekran-swiatla") }

    /** Zibi_007: wiele swiatel na jednym ekranie. */
    @Test fun wieleSwiatel() {
        val many = (1..36).map { SuplaChannel(500 + it, 140, true, value = (if (it % 4 == 0) 1 else 0).toLong(), caption = "Światło $it") }
        show(state.copy(channels = viewsOf(many, emptySet())), Tab.LIGHTS)
        shot("ekran-36-swiatel")
        rule.onNodeWithText("Światło 30").assertIsDisplayed()
    }

    @Test
    fun lokalizacje() {
        show(rooms)
        rule.onNodeWithText("Rolety").assertDoesNotExist()
        rule.onNodeWithText("Pokój dzieci").assertIsDisplayed()
        shot("ekran-glowny-lokalizacje")
        rule.onNodeWithText("Garaż").performClick()
        rule.onNodeWithText("Pompa obiegowa").assertExists()
        rule.onNodeWithText("Ogród").assertDoesNotExist()
    }

    @Test fun lokalizacjaSalon() { rule.setContent { PanelScreen(rooms, actions, Tab.ROOM, startRoom = 1) }; shot("ekran-lokalizacja") }

    @Test
    fun zawory() {
        show(tab = Tab.OTHER)
        shot("ekran-zawory")
        rule.onNodeWithText("Zalanie").assertIsDisplayed()
        rule.onNodeWithText("Otwarty").assertIsDisplayed()
        rule.onNodeWithText("Zawór gazu").performClick()
        assertEquals(emptyList<String>(), sent)
        rule.onNodeWithText("Zamknij").performClick()
        assertEquals(listOf("B 35 0"), sent)
        rule.onNodeWithText("Zawór ogrodu").performClick()                        // po zalaniu: ostrzezenie i pytanie
        shot("okno-zaworu")
        assertEquals(1, sent.size)
        rule.onNodeWithText("Anuluj").performClick()
        assertEquals(1, sent.size)
        rule.onNodeWithText("Zawór ogrodu").performClick()
        rule.onNodeWithText("Otwórz").performClick()
        assertEquals("A 34 1", sent.last())
    }

    @Test
    fun kolorSwiatla() {
        show(tab = Tab.LIGHTS)
        rule.onNodeWithContentDescription("ustaw światło: Taśma LED").performClick()
        shot("okno-koloru")
        rule.onNodeWithContentDescription("kolor czerwony").performClick()
        val field = rule.onNodeWithContentDescription("pole wyboru koloru")
        field.performTouchInput { down(Offset(width * 0.1f, 0f)); moveTo(Offset(width / 3f, 1f)) }
        assertEquals(1, sent.size)                                               // kolor z pola dopiero po puszczeniu
        field.performTouchInput { up() }
        rule.onNodeWithContentDescription("Barwa bieli, 30%").performTouchInput { click(Offset(width * 0.905f, centerY)) }
        assertEquals("COLOR 32 ${colorParam(0xFF0000, 80)}", sent[0])
        val rgb = sent[1].substringAfterLast(' ').toInt()
        assertEquals(80, rgb ushr 24)
        assertEquals(true, (rgb shr 8 and 255) > 240 && (rgb and 255) < 20 && (rgb shr 16 and 255) < 20)
        assertEquals(listOf("WHITE 32 90"), sent.drop(2))
        rule.onNodeWithText("Gotowe").performClick()
        rule.onNodeWithText("Gotowe").assertDoesNotExist()
        rule.onNodeWithText("Ogród").performClick()
        assertEquals("HOLD 15 0", sent.last())
    }

    @Test fun sciemniacz() { show(tab = Tab.LIGHTS); rule.onNodeWithContentDescription("ustaw światło: Stół").performClick(); rule.onNodeWithContentDescription("pole wyboru koloru").assertDoesNotExist(); shot("okno-sciemniacza") }

    @Test
    fun liczniki() {
        show(tab = Tab.SENSORS)
        for (t in listOf("37 W", "1922 W", "243 V · 0,29 A", "230 V · 6,20 A · 1420 W", "42,00 kWh")) rule.onNodeWithText(t).assertExists()
    }

    // ---- przypisane kanaly ----
    private val linked = raw.map { c ->
        when (c.id) {
            3 -> c.copy(links = listOf(Assigned(30, 4), Assigned(21, 22), Assigned(50, 21), Assigned(51, 5), Assigned(9, 0)))
            21 -> c.copy(value = 1, parentId = 3)
            4 -> c.copy(masterId = 3, links = listOf(Assigned(31, 4), Assigned(52, 22), Assigned(28, 0)))
            6 -> c.copy(links = listOf(Assigned(9, 1)))
            34 -> c.copy(links = listOf(Assigned(10, 0)))
            10 -> c.copy(value = 1, parentId = 34)
            else -> c
        }
    } + listOf(
        SuplaChannel(50, 970, true, value = 0, caption = "Piec gazowy", parentId = 3),
        SuplaChannel(51, 40, true, value = 27.5.toRawBits(), caption = "Podłoga – salon", parentId = 3),
        SuplaChannel(52, 960, false, caption = "Pompa górna", parentId = 4),
        SuplaChannel(53, 980, true, value = 13, caption = "Zbiornik deszczówki", links = listOf(Assigned(54, 0))),
        SuplaChannel(54, 990, true, value = 1, caption = "Niski poziom", parentId = 53),
    )
    private val linkedUi = state.copy(channels = viewsOf(linked, emptySet()))

    @Test
    fun przypisaneTermostat() {
        show(linkedUi, Tab.CLIMATE)
        rule.onNodeWithText("podrzędny: Salon").assertIsDisplayed()
        // cztery podpisy to juz dwie linie: zostaja ikony i temperatura; dwa krotkie sie mieszcza
        rule.onNodeWithText("Okno otwarte").assertDoesNotExist()
        rule.onNodeWithContentDescription("Okno – kuchnia: otwarte").assertExists()
        rule.onNodeWithText("27,5°").assertIsDisplayed()
        rule.onNodeWithText("Okno").assertIsDisplayed()
        rule.onNodeWithContentDescription("Piec gazowy: nie pracuje").assertExists()
        rule.onNodeWithContentDescription("Pompa górna: offline").assertExists()
        shot("ekran-przypisane-klimat")
        rule.onNodeWithText("27,5°").performClick()
        rule.onNodeWithText("Termometr główny").assertIsDisplayed()
        shot("okno-przypisane")
        rule.onNodeWithText("Gotowe").performClick()
        rule.onNodeWithText("Termometr główny").assertDoesNotExist()
        assertEquals(emptyList<String>(), sent)
    }

    @Test fun przypisaneGlowny() { show(linkedUi); shot("ekran-przypisane-glowny") }
    @Test fun przypisaneRolety() { show(linkedUi, Tab.SHUTTERS); rule.onNodeWithContentDescription("Okno – kuchnia: otwarte").performClick(); rule.onNodeWithText("Czujnik otwarcia").assertIsDisplayed(); assertEquals(emptyList<String>(), sent) }
    @Test fun przypisaneZawor() { show(linkedUi, Tab.OTHER); rule.onNodeWithText("Zalanie – łazienka").assertIsDisplayed(); shot("ekran-przypisane-zawor") }
    @Test fun przypisaneZbiornik() { show(linkedUi, Tab.SENSORS); rule.onNodeWithText("Zbiornik deszczówki").assertExists(); shot("ekran-przypisane-zbiornik") }

    @Test
    fun mocGniazdka() {
        val list = raw.map { if (it.id == 19) it.copy(meterId = 36) else if (it.id == 20) it.copy(meterId = 37) else it }
        show(state.copy(channels = viewsOf(list, emptySet())), Tab.POWER)
        rule.onNodeWithText("123,45 kWh").assertIsDisplayed()
        rule.onNodeWithText(" · 37 W").assertIsDisplayed()
        shot("ekran-moc-gniazdka")
        rule.onNodeWithText("Gniazdko biurko").performTouchInput { longClick() }
        rule.onNodeWithText("Napięcie").assertIsDisplayed()
        assertEquals(emptyList<String>(), sent)
        shot("okno-licznika")
    }

    /** Pomysl LukiSpajdera: na malym kafelku ma byc widac waty, a nie kWh. */
    @Test
    fun kolejnoscPomiarow() {
        val ui = live(state.copy(channels = viewsOf(raw.map { if (it.id == 19) it.copy(meterId = 36) else it }, emptySet())), Tab.POWER)
        rule.onNodeWithText("Gniazdko biurko").performTouchInput { longClick() }
        shot("okno-kolejnosc-1")
        rule.onNodeWithContentDescription("przeciągnij: Moc").performTouchInput { down(center); repeat(6) { moveBy(Offset(0f, -12f)) } }
        shot("okno-kolejnosc-2")
        rule.onNodeWithContentDescription("przeciągnij: Moc").performTouchInput { up() }
        assertEquals(Measure.POWER, ui().settings.measures[19]?.first())
        rule.onNodeWithContentDescription("niżej: Licznik").performClick()                                        // pilot: strzalki
        assertEquals(listOf(Measure.POWER, Measure.VOLTS, Measure.COUNTER, Measure.AMPS), ui().settings.measures[19])
        rule.onNodeWithContentDescription("wyżej: Licznik").performClick()
        shot("okno-kolejnosc-3")
        rule.onNodeWithText("Gotowe").performClick()
        rule.onNodeWithText("37 W").assertIsDisplayed()
        shot("ekran-kolejnosc")
        rule.onNodeWithText("Gniazdko biurko").performTouchInput { longClick() }
        rule.onNodeWithContentDescription("wyżej: Licznik").performClick()
        assertEquals(emptyMap<Int, List<Measure>>(), ui().settings.measures)                                      // kolejnosc domyslna nie zajmuje miejsca
        assertEquals(emptyList<String>(), sent)
    }

    // ---- 0.6.0: historia, ikony z Cloud, czujnik ----
    private val counted = raw.map { if (it.id == 19) it.copy(meterId = 36) else it }
    private fun spans(day: Double, week: Double, month: Double, since: Long? = null) = Usage(mapOf(Period.DAY to Span(day), Period.WEEK to Span(week), Period.MONTH to Span(month, since)), 1)
    private val used = mapOf(36 to spans(0.84, 6.31, 24.7), 38 to Usage(error = "Nie udało się pobrać historii z SUPLA Cloud."), 39 to spans(3.412, 21.05, 40.118, 1_797_000_000))

    @Test
    fun historiaLicznika() {
        val ui = live(state.copy(channels = viewsOf(counted, emptySet()), usage = used), Tab.POWER)
        rule.onNodeWithText("Gniazdko biurko").performTouchInput { longClick() }
        rule.onNodeWithText("6,31 kWh").assertIsDisplayed()
        shot("okno-historia")
        rule.onNodeWithText("Ostatnie 24 h").performClick()
        assertEquals(mapOf(19 to Period.DAY), ui().settings.periods)
        rule.onNodeWithText("123,45 kWh").assertIsDisplayed()                                                     // stan calkowity zostaje w oknie
        rule.onNodeWithText("Gotowe").performClick()
        rule.onNodeWithText("0,84 kWh / 24 h").assertIsDisplayed()
        assertEquals(emptyList<String>(), sent)
    }

    private var viewed: ChartKey? = null

    @Test
    fun wykresy() {
        val zone = java.time.ZoneId.systemDefault()
        val at = state.now.atZone(zone).toEpochSecond()
        fun data(p: Range, bars: Boolean, vararg k: Pair<Series, (Int) -> Double?>) = chartEdges(p, bars, at, zone).let { e -> ChartData(e, k.associate { (s, f) -> s to (0 until e.size - 1).map(f) }, at = 1) }
        val use = { i: Int -> listOf(0.12, 0.1, 0.09, 0.31, 0.74, 0.42, 0.2, 0.18, 0.55, 1.24, 1.02, 0.4)[i % 12] }
        val charts = mapOf(
            (ChartKey(36, Range.DAY)) to data(Range.DAY, true, Series.USE to use), (ChartKey(36, Range.WEEK)) to data(Range.WEEK, true, Series.USE to { i -> 6.0 + use(i) * 4 }),
            (ChartKey(36, Range.MONTH)) to data(Range.MONTH, true, Series.USE to { i -> if (i < 4) null else 5.0 + use(i) * 5 }),
        )
        val ui = live(state.copy(channels = viewsOf(counted, emptySet()), usage = used, charts = charts), Tab.POWER)
        rule.onNodeWithText("Gniazdko biurko").performTouchInput { longClick() }
        rule.onNodeWithText("Wykres zużycia").performScrollTo()
        shot("okno-wykres")
        rule.onNodeWithText("Wykres zużycia").performClick()
        rule.onNodeWithText("Wróć").assertIsDisplayed()
        assertEquals(ChartKey(36, Range.DAY), viewed)
        shot("wykres-doba")
        rule.onNodeWithText("7 dni").performClick()
        rule.waitForIdle()
        assertEquals(ChartKey(36, Range.WEEK), viewed)
        shot("wykres-tydzien")
        rule.onNodeWithText("30 dni").performClick()
        rule.onNodeWithContentDescription("wykres:", substring = true).performTouchInput { down(Offset(width * 0.7f, height / 2f)); up() }
        shot("wykres-miesiac")
        rule.onNodeWithText("Wróć").performClick()
        rule.waitForIdle()
        assertEquals(null, viewed)
        rule.onNodeWithText("Gotowe").assertIsDisplayed()
        rule.onNodeWithText("Gotowe").performClick()
        assertEquals(ui().settings.periods, emptyMap<Int, Period>())
    }

    /** Licznik z fotowoltaika (MEW-01): pobrana w gore, oddana w dol. */
    @Test
    fun wykresOddanej() {
        val o = org.json.JSONObject("""{"date_timestamp":1000,"phase1_fae":200000,"phase2_fae":100000,"phase3_fae":null,"phase1_rae":50000,"phase2_rae":null}""")
        assertEquals(io.github.lector81.suplus.core.Sample(1000, 3.0, given = 0.5, phases = listOf(2.0 to 0.5, 1.0 to null, null to null)), parseSample(310, o))
        val e = chartEdges(Range.DAY, true, state.now.atZone(java.time.ZoneId.systemDefault()).toEpochSecond(), java.time.ZoneId.systemDefault())
        val sun = (0 until 24).map { i -> val h = (i + 19) % 24; if (h in 8..15) 2.6 * kotlin.math.sin((h - 7) * Math.PI / 9) else 0.0 }
        val use = (0 until 24).map { i -> val h = (i + 19) % 24; if (h in 8..15) 0.08 else listOf(0.9, 1.4, 1.1, 0.6, 0.3, 0.3)[i % 6] }
        val v = viewsOf(listOf(SuplaChannel(36, 310, true, caption = "Licznik główny")), emptySet())[0]
        rule.setContent { Shade({}) { ChartBox(v, v.chart!!, state.copy(charts = mapOf((ChartKey(36, Range.DAY)) to ChartData(e, mapOf(Series.USE to use, Series.GIVEN to sun), (1..3).associateWith { n -> mapOf(Series.USE to use.map { it * n / 6 }) + if (n == 3) mapOf(Series.GIVEN to sun) else emptyMap() }, 1))), actions) {} } }
        rule.onNodeWithText("Oddana").assertIsDisplayed()
        shot("wykres-oddana")
        rule.onNodeWithContentDescription("wykres:", substring = true).performTouchInput { down(Offset(width * 0.72f, height / 2f)); up() }
        rule.onNodeWithText("oddana", substring = true).assertIsDisplayed()
        shot("wykres-oddana-punkt")
        rule.onNodeWithText("L2").performClick()
        rule.onNodeWithText("Oddana").assertDoesNotExist()
        shot("wykres-faza")
    }

    @Test
    fun wykresTemperatury() {
        val zone = java.time.ZoneId.systemDefault()
        val at = state.now.atZone(zone).toEpochSecond()
        val ref = views.first { it.func == 45 }.chart!!
        fun data(p: Range, t: (Int) -> Double?, h: (Int) -> Double?) = chartEdges(p, false, at, zone).let { e -> ChartData(e, mapOf(Series.TEMP to (0 until e.size - 1).map(t), Series.HUM to (0 until e.size - 1).map(h)), at = 1) }
        val warm = { i: Int -> if (i in 60..66) null else 20.6 + 1.4 * kotlin.math.sin(i / 23.0) + 0.15 * kotlin.math.sin(i / 2.0) }
        val v = views.first { it.func == 45 }
        val charts = mapOf(
            (ChartKey(ref.id, Range.DAY)) to data(Range.DAY, warm) { i -> 48 + 6 * kotlin.math.cos(i / 30.0) },
            (ChartKey(ref.id, Range.WEEK)) to data(Range.WEEK, { i -> 20 + 2 * kotlin.math.sin(i / 3.8) }, { null }),
            (ChartKey(ref.id, Range.MONTH)) to ChartData(error = "Nie udało się pobrać historii z SUPLA Cloud."),
        )
        rule.setContent { Shade({}) { ChartBox(v, ref, state.copy(charts = charts), actions) {} } }
        shot("wykres-temperatura")
        rule.onNodeWithContentDescription("wykres:", substring = true).performTouchInput { down(Offset(width * 0.3f, height / 2f)); up() }
        shot("wykres-temperatura-punkt")
        rule.onNodeWithText("Wilgotność").performClick()
        shot("wykres-wilgotnosc")
        rule.onNodeWithText("7 dni").performClick()
        rule.onNodeWithText("Brak zapisów z tego okresu w SUPLA Cloud.").assertIsDisplayed()
        rule.onNodeWithText("Temperatura").performClick()
        shot("wykres-temperatura-tydzien")
        rule.onNodeWithText("30 dni").performClick()
        rule.onNodeWithText("Nie udało się pobrać historii z SUPLA Cloud.").assertIsDisplayed()
    }

    @Test
    fun licznikiZOkresem() {
        live(state.copy(settings = state.settings.copy(periods = mapOf(39 to Period.MONTH, 36 to Period.DAY)), usage = used), Tab.SENSORS)
        rule.onNodeWithText("40,118 m³").assertExists()
        rule.onNodeWithText("ostatnie 30 dni").assertExists()
        rule.onNodeWithText("Gaz").performScrollTo()
        shot("liczniki-okres")
        rule.onNodeWithText("Gaz").performClick()
        shot("okno-gazu")
    }

    @Test
    fun ikonyZCloud() {
        fun picture(color: Long) = androidx.compose.ui.graphics.ImageBitmap(48, 48).also { b -> androidx.compose.ui.graphics.Canvas(b).apply {
            val p = androidx.compose.ui.graphics.Paint().apply { this.color = androidx.compose.ui.graphics.Color(color) }
            for (i in 0 until 5) drawCircle(Offset(6f + i * 9, 24f + if (i % 2 == 0) -8 else 8), 5f, p)
        } }
        val own = raw.map { if (it.id in setOf(1, 2, 19, 20)) it.copy(userIcon = 7) else it }
        val ui = live(state.copy(channels = viewsOf(own, emptySet()), icons = mapOf(7 to listOf(picture(0xFF8899AA), picture(0xFFFF66CC))), settings = state.settings.copy(cloudIcons = setOf(2, 20))), Tab.GATES)
        shot("ikona-z-cloud")
        rule.onNodeWithText("Brama wjazdowa").performTouchInput { longClick() }
        rule.onNodeWithText("Własna z SUPLA Cloud").performScrollTo().performClick()
        assertEquals(setOf(1, 2, 20), ui().settings.cloudIcons)
        shot("okno-ikona")
    }

    // ---- 0.6.4 ----
    @Test
    fun ikonyPasujace() {
        for (f in 0..1100) for (n in io.github.lector81.suplus.ui.iconsFor(f)) assertEquals("$f $n", true, n in io.github.lector81.suplus.ui.ROOM_ICONS)
        val mail = SuplaChannel(70, 240, true, value = 1, caption = "Skrzynka na listy")
        val ui = live(state.copy(channels = views + viewsOf(listOf(mail), emptySet())), Tab.POWER)
        rule.onNodeWithText("Gniazdko biurko").performTouchInput { longClick() }
        rule.onNodeWithContentDescription("ikona washer").performScrollTo()
        shot("okno-ikona-suplus")
        rule.onNodeWithContentDescription("ikona washer").performClick()
        assertEquals(mapOf(19 to "washer"), ui().settings.tileIcons)
        rule.onNodeWithText("Gotowe").performClick()
        shot("ikona-suplus")
        rule.onNodeWithText("Gniazdko biurko").performTouchInput { longClick() }
        rule.onNodeWithContentDescription("ikona domyślna").performScrollTo().performClick()
        assertEquals(emptyMap<Int, String>(), ui().settings.tileIcons)
    }

    @Test
    fun furtkaZDwomaCzujnikami() {
        // furtka 2 ma w SUPLA czujnik 50, a rygiel 51 i drzwi 13 sa osobnymi kanalami
        val list = raw.map { if (it.id == 2) it.copy(sub1 = 0, sub0 = 1, links = listOf(Assigned(50, 0))) else it } + listOf(
            SuplaChannel(50, 50, true, value = 1, parentId = 2, caption = "Furtka otwarcie"), SuplaChannel(51, 100, true, value = 1, caption = "Furtka rygiel"),
            SuplaChannel(52, 90, true, caption = "Drzwi ogrodowe"), SuplaChannel(53, 100, true, value = 1, caption = "Drzwi ogrodowe otwarcie"), SuplaChannel(54, 100, true, value = 0, caption = "Drzwi ogrodowe zamek"),
        )
        fun ui(doors: Map<Int, DoorSensors>) = state.copy(channels = viewsOf(withDoors(list, doors, emptySet()), emptySet()), settings = state.settings.copy(doors = doors))
        val live = live(ui(mapOf(2 to DoorSensors(50, 51), 52 to DoorSensors(53, 54))), Tab.GATES)
        shot("furtka-dwa-czujniki")
        rule.onNodeWithText("Drzwi ogrodowe").performTouchInput { longClick() }
        rule.onNodeWithText("Zamknięte, zamek otwarty").assertIsDisplayed()
        rule.onNodeWithText("Czujniki drzwi").performScrollTo()
        shot("okno-czujniki-drzwi")
        rule.onNodeWithText("Zamek").performScrollTo().performClick()
        shot("okno-wybor-czujnika")
        rule.onNodeWithText("Furtka rygiel").performScrollTo().performClick()
        assertEquals(DoorSensors(53, 51), live().settings.doors[52])
    }

    @Test
    fun podgladMikrofonu() {
        val mic = kotlinx.coroutines.flow.MutableStateFlow(Mic(-31.0, Hearing.GOOD, heard = 2, heardAt = at))
        val ui = live(state.copy(settings = state.settings.copy(wakeWord = true), mic = mic), Tab.PANEL, Page.VOICE)
        rule.onNodeWithText("Słyszy głos").assertIsDisplayed()
        shot("podglad-mikrofonu")
        mic.value = Mic(hearing = Hearing.DEAD)
        rule.waitForIdle()
        rule.onNodeWithText("Nie daje dźwięku").assertIsDisplayed()
        shot("podglad-mikrofonu-brak")
        rule.onNodeWithText("4×").performScrollTo().performClick()
        assertEquals(2, ui().settings.wakeGain)
    }

    /** Bateria tabletu przy zegarze; dotkniecie prowadzi do jej ustawien, takze z innej strony panelu. */
    @Test
    fun bateriaPrzyZegarze() {
        rule.mainClock.autoAdvance = true
        val ui = androidx.compose.runtime.mutableStateOf(state.copy(battery = TabletBattery(76, false)))
        rule.setContent { PanelScreen(ui.value, actions) }
        rule.onNodeWithText("76%").assertDoesNotExist()                               // opis ma cala ikona
        rule.onNodeWithContentDescription("Bateria tabletu 76%").assertIsDisplayed()
        shot("bateria-zwykla")
        ui.value = ui.value.copy(battery = TabletBattery(54, true))
        rule.waitForIdle()
        shot("bateria-ladowanie")
        ui.value = ui.value.copy(battery = TabletBattery(14, false))
        rule.waitForIdle()
        shot("bateria-slaba")
        rule.onNodeWithContentDescription("Bateria tabletu 14%, słaba").performClick()
        rule.onNodeWithText("Pokazuj baterię przy zegarze").assertIsDisplayed()
        shot("bateria-ustawienia")
        rule.onNodeWithText("System").performClick()
        rule.onNodeWithText("Pokazuj baterię przy zegarze").assertDoesNotExist()
        rule.onNodeWithContentDescription("Bateria tabletu 14%, słaba").performClick()
        rule.onNodeWithText("Pokazuj baterię przy zegarze").assertIsDisplayed()
        ui.value = ui.value.copy(settings = ui.value.settings.copy(showBattery = false))
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Bateria tabletu 14%, słaba").assertDoesNotExist()
    }

    /** Dluzsze zakresy, poprzednie okresy i niski ekran, na ktorym przyciski byly uciete. */
    @Test
    fun wykresRoku() {
        val zone = java.time.ZoneId.systemDefault()
        val at = state.now.atZone(zone).toEpochSecond()
        fun data(p: Range, back: Int, f: (Int) -> Double?) = ChartKey(36, p, back) to chartEdges(p, true, at, zone, back).let { e -> ChartData(e, mapOf(Series.USE to (0 until e.size - 1).map(f)), at = 1) }
        val v = viewsOf(listOf(SuplaChannel(36, 310, true, caption = "Licznik główny")), emptySet())[0]
        val charts = mapOf(
            data(Range.YEAR, 0) { 310.0 + 120 * kotlin.math.cos(it * Math.PI / 6) }, data(Range.QUARTER, 0) { 8.0 + 3 * kotlin.math.sin(it / 5.0) + it % 7 * 0.4 },
            data(Range.MONTH, 1) { 9.0 + it % 7 * 0.6 }, data(Range.MONTH, 2) { 7.0 + it % 5 * 0.6 },
        )
        rule.setContent { Shade({}) { ChartBox(v, v.chart!!, state.copy(charts = charts), actions) {} } }
        rule.onNodeWithText("Rok").performClick()
        shot("wykres-rok")
        rule.onNodeWithText("90 dni").performClick()
        shot("wykres-90-dni")
        rule.onNodeWithText("30 dni").performClick()
        rule.onNodeWithContentDescription("wcześniejszy okres").performClick()
        rule.onNodeWithText("listopad 2026").assertIsDisplayed()
        shot("wykres-listopad")
        rule.onNodeWithContentDescription("wcześniejszy okres").performClick()
        rule.waitForIdle()
        assertEquals(ChartKey(36, Range.MONTH, 2), viewed)
        rule.onNodeWithText("7 dni").performClick()
        rule.onNodeWithText("ostatnie 7 dni").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1280dp-h577dp-land-mdpi")
    fun wykresNiski() {
        val zone = java.time.ZoneId.systemDefault()
        val e = chartEdges(Range.DAY, true, state.now.atZone(zone).toEpochSecond(), zone)
        val v = viewsOf(listOf(SuplaChannel(36, 310, true, caption = "Licznik główny")), emptySet())[0]
        rule.setContent { Shade({}) { ChartBox(v, v.chart!!, state.copy(charts = mapOf(ChartKey(36, Range.DAY) to ChartData(e, mapOf(Series.USE to (0 until 24).map { 0.1 + it % 5 * 0.3 }), at = 1))), actions) {} } }
        rule.onNodeWithText("Wróć").assertIsDisplayed()
        shot("wykres-niski")
    }

    @Test
    fun przekaznikJakoCzujnik() {
        val ui = live(state, Tab.POWER)
        rule.onNodeWithText("Gniazdko biurko").performTouchInput { longClick() }
        rule.onNodeWithText("Pokazuj jako czujnik").performScrollTo()
        shot("okno-ustawienia-kanalu")
        rule.onNodeWithText("Pokazuj jako czujnik").performClick()
        assertEquals(setOf(19), ui().settings.asSensor)
    }

    @Test
    fun zapisHistorii() {
        fun log(func: Int, json: String) = parseLog(func, org.json.JSONObject(json))
        assertEquals(io.github.lector81.suplus.core.Log(100, 1.5), log(310, """{"date_timestamp":"100","phase1_fae":100000,"phase2_fae":50000,"phase3_fae":null}"""))
        assertEquals(io.github.lector81.suplus.core.Log(100, 2.25), log(330, """{"date_timestamp":100,"counter":2250,"calculated_value":2.25}"""))
        assertEquals(null, log(310, """{"date_timestamp":100,"phase1_fae":null}"""))
    }

    @Test fun mocGniazdkaDuze() { show(big.copy(channels = viewsOf(raw.map { if (it.id == 19) it.copy(meterId = 36) else it }, emptySet())), Tab.POWER); rule.onNodeWithText("123,45 kWh").assertIsDisplayed(); shot("ekran-moc-gniazdka-duze") }

    /** Zadzialal czujnik zalania i ruchu, okno jest otwarte. */
    private val alarms = viewsOf(raw.map { if (it.id == 10 || it.id == 11) it.copy(value = 1) else it }, emptySet(), mapOf(22 to Reading(8.5.toRawBits(), at)))
    @Test fun czujnikiKafelki() { show(state.copy(channels = alarms), Tab.SENSORS); shot("ekran-czujniki-kafelki") }
    @Test fun licznikImpulsowy() { show(state.copy(channels = views + viewsOf(listOf(SuplaChannel(70, 315, true, value = 3_881_441, caption = "Sublicznik energii elektrycznej")), emptySet())), Tab.SENSORS); rule.onNodeWithText("3881,441 kWh").performScrollTo(); shot("ekran-licznik-impulsowy") }
    @Test fun wszystkoOffline() { show(state.copy(channels = viewsOf(raw.map { it.copy(online = false) }, emptySet()))); shot("ekran-wszystko-offline") }
    @Test fun czujnikiGlowny() { show(state.copy(channels = alarms)); shot("ekran-czujniki-glowny") }

    @Test
    fun ochronaBaterii() {
        val ui = set { copy(chargeSocket = 19) }.copy(battery = TabletBattery(63, true, "Ładowanie do 80%."))
        show(ui, Tab.PANEL, Page.BATTERY)
        rule.onNodeWithText("Gniazdko z ładowarką tabletu").performScrollTo()
        rule.onNodeWithText("Włącz przy 40%").assertIsDisplayed()
        rule.onNodeWithText("Wyłącz przy 80%").assertIsDisplayed()
        shot("panel-ochrona-baterii")
        rule.onNodeWithText("Gniazdko biurko").performClick()
        rule.onNodeWithText("Wyłączona").assertIsDisplayed()
        rule.onNodeWithText("Gniazdko TV").assertDoesNotExist()                     // nie umie wylaczyc sie na czas
        shot("panel-ochrona-lista")
        rule.onNodeWithText("Wyłączona").performClick()
        assertEquals(0, changed?.chargeSocket)
        rule.onNodeWithText("Wyłączona").assertDoesNotExist()
    }

    @Test
    fun suwakLadowania() {
        show(set { copy(chargeSocket = 19) }.copy(battery = TabletBattery(63, true)), Tab.PANEL, Page.BATTERY)
        // lewy uchwyt pchany za prawy zatrzymuje sie 10% przed nim
        rule.onNodeWithContentDescription("progi ładowania").performTouchInput { swipe(Offset(width * 20f / 75, centerY), Offset(width * 0.98f, centerY), 400) }
        rule.waitForIdle()
        assertEquals(70 to 80, changed?.let { it.chargeLow to it.chargeHigh })
    }
    @Test fun bezBaterii() { show(tab = Tab.PANEL, page = Page.SOUND); rule.onNodeWithText("Dźwięk").assertIsDisplayed(); rule.onNodeWithText("Bateria").assertDoesNotExist() }

    @Test
    fun termostatDokladniej() {
        val head = raw.map { if (it.id == 3) it.copy(value = it.value and 0xFFL.inv() or 17L) else it }
        show(set { copy(fineStep = true) }.copy(channels = viewsOf(head, emptySet())), Tab.CLIMATE)
        rule.onNodeWithText("Grzeje 15%").assertIsDisplayed()
        rule.onAllNodesWithText("+")[0].performClick()
        rule.onNodeWithText("22,1°").assertIsDisplayed()
        shot("ekran-termostat-procent")
    }

    @Test
    fun przypisanyCzujnikWKanalach() {
        show(linkedUi.copy(channels = viewsOf(linked.map { if (it.id == 9) it.copy(parentId = 3) else it }, emptySet())), Tab.PANEL, Page.CHANNELS)
        rule.onNodeWithText("Szukaj kanału, sceny lub grupy").performTextInput("okno kuchnia")
        rule.onNodeWithText("Przypisany do: Salon. Widać go na tamtym kafelku.").assertIsDisplayed()
        rule.onNodeWithText("Ostrzegaj").assertIsDisplayed()
        rule.onNodeWithText("Ukryj").assertDoesNotExist()
    }

    @Test fun ostatnieZamkniecie() { show(state.copy(lastExit = "za mało pamięci, 27.12 21:40"), Tab.PANEL); rule.onNodeWithText("Ostatnie zamknięcie: za mało pamięci, 27.12 21:40").assertExists() }

    @Test fun podpowiedzOdwroconego() { show(set { copy(inverted = setOf(1), favourites = emptyList()) }, Tab.PANEL, Page.CHANNELS); rule.onNodeWithText("Sprawdź, czy ten czujnik", substring = true).assertExists() }

    // ---- kanaly offline ----
    private val away = mapOf(22 to Away(at - 8 * 86_400_000L), 27 to Away(at), 28 to Away(at - 8 * 86_400_000L))

    @Test
    fun offlineUkryte() {
        show(set { copy(hideOffline = 168) }.copy(away = away), Tab.CLIMATE)
        rule.onNodeWithText("Piwnica").assertDoesNotExist()                      // 8 dni
        rule.onNodeWithText("Garaż").assertExists()                              // kilka godzin
    }

    @Test
    fun offlinePilnowane() {
        show(set { copy(hideOffline = 0, warn = setOf(28)) }.copy(away = away), Tab.SENSORS)
        rule.onNodeWithText("Okno – strych").assertExists()
    }

    @Test
    fun offlineZalanieIPowiadomienia() {
        val gone = viewsOf(raw.map { if (it.id in setOf(9, 10, 18, 24)) it.copy(online = false) else it }, emptySet())
        val ui = set { copy(hideOffline = 0, notifyFlip = setOf(9)) }.copy(channels = gone, away = listOf(9, 10, 18, 24).associateWith { Away(at) })
        assertEquals(setOf(24), ui.hiddenOffline)                                // zostaja: okno z "Powiadamiaj", zalanie i zawor
        show(ui, Tab.SENSORS)
        rule.onNodeWithText("Zalanie – łazienka").assertExists()
        rule.onNodeWithText("Woda").assertDoesNotExist()
    }

    @Test
    fun offlineUstawienia() {
        show(set { copy(hideOffline = 168) }.copy(away = away), Tab.PANEL, Page.LAYOUT)
        rule.onNodeWithText("Teraz offline: 3, w tym ukryte: 2").performScrollTo()
        shot("panel-offline")
        rule.onNodeWithText("Cofnij ukrycie").assertDoesNotExist()
        rule.onNodeWithText("Ukryj teraz wszystkie offline").performClick()
        assertEquals(listOf("offline [27]"), sent)
    }

    @Test
    fun offlineCofnij() {
        show(state.copy(away = away + (27 to Away(at, put = true))), Tab.PANEL, Page.LAYOUT)
        rule.onNodeWithText("Cofnij ukrycie").performScrollTo().performClick()
        assertEquals(listOf("offline []"), sent)
    }

    @Test
    fun offlineNaLiscie() {
        show(set { copy(hideOffline = 168) }.copy(away = away), Tab.PANEL, Page.CHANNELS)
        rule.onNode(hasSetTextAction()).performTextInput("piwnica")
        rule.onNodeWithText("Offline co najmniej od 13.12, dlatego ukryty").assertExists()
    }

    @Test
    fun rozjasnianieCzujnikiem() {
        var changed = state.settings
        val own = object : Actions by actions { override fun change(f: (Settings) -> Settings) { changed = f(changed) } }
        rule.setContent { PanelScreen(state, own, Tab.PANEL, Page.CHANNELS) }
        rule.onNode(hasSetTextAction()).performTextInput("ruch")
        rule.onNodeWithText("Rozjaśniaj ekran").performClick()
        assertEquals(setOf(11), changed.wakeBy)
    }

    @Test
    fun rozjasnianieKamera() {
        var ui by mutableStateOf(state.copy(hasCamera = true))
        rule.setContent { PanelScreen(ui, actions, Tab.PANEL, Page.DISPLAY) }
        rule.onNodeWithText("Duża").assertDoesNotExist()
        rule.onNodeWithContentDescription("Kamera tabletu").performScrollTo().performClick()
        assertEquals(listOf("kamera"), sent)                                     // najpierw zgoda Androida
        ui = set { copy(camera = true, wakeBy = setOf(11)) }.copy(hasCamera = true)
        rule.onNodeWithText("Duża").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Ekran rozjaśnia: Ruch – garaż.", substring = true).assertExists()
        shot("panel-rozjasnianie")
        ui = state
        rule.onNodeWithText("Kamera tabletu").assertDoesNotExist()
    }

    // ---- pilot ----
    private object Keys : InputModeManager {
        override val inputMode = InputMode.Keyboard
        override fun requestInputMode(inputMode: InputMode) = true
    }
    private fun remote(ui: UiState = state, tab: Tab = Tab.HOME) = rule.setContent { CompositionLocalProvider(LocalInputModeManager provides Keys) { PanelScreen(ui, actions, tab) } }

    @OptIn(ExperimentalTestApi::class)
    private fun press(keys: List<Key>) { for (k in keys) rule.onAllNodes(isFocused()).onLast().performKeyInput { pressKey(k) }; rule.waitForIdle() }

    @Test
    fun pilotSwiatla() {
        remote(tab = Tab.LIGHTS)
        rule.onNodeWithText("Ogród").requestFocus()
        shot("pilot-swiatla")
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("HOLD 15 0"), sent)
        press(listOf(Key.DirectionLeft))
        rule.onNodeWithText("Salon").assertIsFocused()
    }

    @Test
    fun pilotRoleta() {
        remote(set { copy(shutterWindow = true) }, Tab.SHUTTERS)
        val salon = rule.onNodeWithContentDescription("Kuchnia, zamknięte w 60%")
        salon.requestFocus()
        press(listOf(Key.DirectionCenter, Key.DirectionUp, Key.DirectionUp, Key.DirectionUp))
        assertEquals(emptyList<String>(), sent)
        rule.onNodeWithText("45%").assertIsDisplayed()
        shot("pilot-roleta")
        press(listOf(Key.DirectionCenter))
        assertEquals(listOf("SET 6 45"), sent)
    }

    @Test
    fun pilotPotwierdzaPolecenieGlosowe() {
        val text = "otwórz bramę wjazdową"
        var ui by mutableStateOf(state.copy(voice = VoiceState.Listening()))
        rule.setContent { CompositionLocalProvider(LocalInputModeManager provides Keys) { PanelScreen(ui, actions) } }
        rule.onNodeWithText("Anuluj").assertIsFocused()
        ui = ui.copy(voice = VoiceState.Reply(text, VoiceParser(views).parse(text)))
        rule.waitForIdle()
        rule.onNodeWithText("Anuluj").assertIsFocused()
        press(listOf(Key.DirectionRight, Key.DirectionCenter))
        assertEquals(listOf("A 1 0"), sent)
    }

    @Test
    fun pilotNieWychodziZPytania() {
        remote()
        rule.onNodeWithText("Brama wjazdowa").performClick()
        rule.onNodeWithText("Anuluj").assertIsFocused()
        press(listOf(Key.DirectionDown, Key.DirectionLeft, Key.DirectionUp))
        rule.onNodeWithText("Anuluj").assertIsFocused()
        shot("pilot-pytanie")
        press(listOf(Key.DirectionRight, Key.DirectionCenter))
        assertEquals(listOf("A 1 0"), sent)
    }

    @Test fun rolety() { show(tab = Tab.SHUTTERS); shot("ekran-rolety") }
    @Test fun klimat() {
        show(tab = Tab.CLIMATE)
        shot("ekran-klimat")
        for (t in listOf("Grzeje", "Czeka", "Chłodzi", "Wyłączony", "8,5 °C", "odczyt o 14:32")) rule.onNodeWithText(t).assertExists()
    }

    @Test fun czujniki() {
        show(tab = Tab.SENSORS)
        shot("ekran-czujniki")
        rule.onNodeWithText("12,64 V").assertIsDisplayed()
        rule.onNodeWithText("123,456 m³").assertIsDisplayed()
        rule.onNodeWithContentDescription("bateria 85%").assertIsDisplayed()
        rule.onNodeWithContentDescription("słaba bateria").assertIsDisplayed()
    }

    private val blinds = listOf(110 to 40, 900 to 65, 910 to 50, 920 to 70, 930 to 55, 940 to 80, 950 to 30, 115 to 0, 110 to 255).mapIndexed { i, (func, level) ->
        SuplaChannel(200 + i, func, true, value = level.toLong(), caption = listOf("Salon", "Żaluzja", "Markiza", "Ekran", "Zasłona", "Pionowa", "Garaż", "Dachowe", "Nieznana")[i])
    } + SuplaChannel(220, 110, false, value = 50, caption = "Strych")
    private val window = state.copy(settings = state.settings.copy(shutterWindow = true, favourites = emptyList()))

    @Test fun oknaZRoleta() { show(window.copy(channels = viewsOf(blinds, emptySet())), Tab.SHUTTERS); shot("ekran-rolety-okna") }
    @Test
    fun pogodaZaOknem() {
        val v = viewsOf(listOf(SuplaChannel(1, 110, true, value = 12)), emptySet()).single()
        val kinds = listOf("Słońce" to Weather(20.0, 0, true), "Chmury" to Weather(15.0, 2, true), "Pochmurno" to Weather(9.0, 3, true), "Deszcz" to Weather(8.0, 63, true), "Śnieg" to Weather(-2.0, 73, true), "Burza" to Weather(19.0, 95, true),
            "Mgła" to Weather(3.0, 45, true), "Noc" to Weather(-4.0, 0, false), "Chmury w nocy" to Weather(2.0, 2, false), "Deszcz w nocy" to Weather(2.0, 61, false), "Śnieg w nocy" to Weather(-5.0, 73, false), "Bez miasta" to null)
        rule.setContent {
            Column(Modifier.background(C.Bg).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (row in kinds.chunked(4)) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for ((name, w) in row) androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { io.github.lector81.suplus.ui.ShutterTile(v.copy(name = name), actions, w) }
                }
            }
        }
        shot("pogoda-za-oknem")
    }
    @Test fun wylaczonaPogodaZaOknem() {
        show(window.copy(settings = window.settings.copy(windowWeather = false), channels = viewsOf(blinds, emptySet()), weather = Weather(-4.0, 73, false)), Tab.SHUTTERS)
        shot("ekran-rolety-okna-bez-pogody")
    }
    @Test fun oknaZRoletaNoca() { show(window.copy(channels = viewsOf(blinds, emptySet()), weather = Weather(-4.0, 0, false)), Tab.SHUTTERS); shot("ekran-rolety-okna-noc") }
    @Test fun glownyZOknami() { show(state.copy(settings = state.settings.copy(shutterWindow = true))); shot("ekran-glowny-okna") }

    @Test
    fun roletaIdzieZaPalcem() {
        show(window.copy(channels = viewsOf(blinds, emptySet())), Tab.SHUTTERS)
        val salon = rule.onNodeWithContentDescription("Salon, zamknięte w 40%")
        salon.performTouchInput {
            down(Offset(centerX, height * 0.4f))
            moveTo(Offset(centerX, height * 0.55f))
            moveTo(Offset(centerX, height * 0.75f))
        }
        assertEquals(emptyList<String>(), sent)                                  // polecenie dopiero po puszczeniu
        rule.onNodeWithText("75%").assertIsDisplayed()
        rule.onNodeWithContentDescription("Salon, zamknięte w 75%").performTouchInput { up() }
        assertEquals(listOf("SET 200 75"), sent)
        // dotkniecie z dala od krawedzi (przewijanie strony) nie rusza rolety
        rule.onNodeWithContentDescription("Garaż, zamknięte w 30%").performTouchInput { swipe(Offset(centerX, height * 0.95f), Offset(centerX, height * 0.6f)) }
        // zaslona: krawedz przesuwa sie w bok
        rule.onNodeWithContentDescription("Zasłona, zamknięte w 55%").performTouchInput { swipe(Offset(width * 0.275f, centerY), Offset(width * 0.4f, centerY)) }
        // offline
        rule.onNodeWithContentDescription("Strych, położenie nieznane").performTouchInput { swipe(Offset(centerX, 0f), Offset(centerX, height * 0.9f)) }
        assertEquals(listOf("SET 200 75", "SET 204 80"), sent)
    }
    @Test fun wlaczniki() {
        show(tab = Tab.POWER)
        shot("ekran-wlaczniki")
        rule.onNodeWithText("Gniazdko TV").performClick()
        rule.onNodeWithText("Ogród").assertDoesNotExist()
        assertEquals(listOf("HOLD 20 0"), sent)
    }
    @Test fun glownyZWszystkim() { show(state.copy(settings = state.settings.copy(favourites = emptyList()))); shot("ekran-glowny-wszystko") }
    @Test fun inne() { show(tab = Tab.OTHER); rule.onNodeWithText("Zamknięty").assertIsDisplayed() }
    @Test fun ostrzezenie() {
        show(state.copy(warnings = listOf(Warning("Furtka", "od 14 min"), Warning("Okno – kuchnia", "od 1 h 05 min"))))
        shot("ekran-ostrzezenie")
        rule.onNodeWithText("Dotknij ekranu, aby wyciszyć.").performClick()
        assertEquals(listOf("mute"), sent)
    }
    @Test fun panel() { show(tab = Tab.PANEL); shot("panel-stan") }
    @Test fun panelRolety() { show(tab = Tab.PANEL, page = Page.LAYOUT); rule.onNodeWithText("Okno z roletą").performScrollTo().assertIsDisplayed(); shot("panel-rolety") }
    @Test fun panelEkran() { show(tab = Tab.PANEL, page = Page.DISPLAY); shot("panel-ekran") }

    /** Bez zgody Androida oba przelaczniki sa wylaczone, a dotkniecie o nia prosi. */
    @Test
    fun otwieranieZaZgoda() {
        var ui by mutableStateOf(set { copy(autostart = true, reopen = false) })
        rule.setContent { PanelScreen(ui, actions, Tab.PANEL, Page.DISPLAY) }
        val start = rule.onNodeWithContentDescription("Uruchamiaj po włączeniu tabletu")
        val back = rule.onNodeWithContentDescription("Wracaj na ekran po aktualizacji")
        rule.onNodeWithText("Wracaj na ekran po aktualizacji").performScrollTo()
        shot("panel-powrot")
        start.assertIsOff()
        back.assertIsOff().performClick()
        assertEquals(listOf("zgoda"), sent)
        assertEquals(false to true, changed?.run { autostart to reopen })
        start.performClick()
        assertEquals(true to true, changed?.run { autostart to reopen })         // start po wlaczeniu to takze powrot
        ui = ui.copy(canAutostart = true)
        start.assertIsOn()
        back.assertIsOff()
        ui = ui.copy(settings = ui.settings.copy(reopen = true))
        back.assertIsOn().performClick()
        assertEquals(listOf("zgoda", "zgoda"), sent)
        assertEquals(false, changed?.reopen)
    }

    @Test fun panelKanaly() { show(tab = Tab.PANEL, page = Page.CHANNELS); shot("panel-kanaly") }
    @Test fun panelOstrzezenia() { show(state.copy(settings = state.settings.copy(warnQuiet = true)), Tab.PANEL, Page.WARNING); shot("panel-ostrzezenia") }
    @Test fun start() { show(state.copy(settings = Settings(), link = LinkStatus(Link.NO_CONFIG), channels = emptyList())); shot("pierwsze-uruchomienie") }
    @Test @Config(qualifiers = "w960dp-h600dp-land-mdpi") fun malyTablet() { show(); shot("ekran-8-cali") }
    @Test @Config(qualifiers = "w800dp-h1280dp-port-mdpi") fun pionowo() { show(); shot("ekran-pionowo") }

    @Test
    fun bramaPytaPrzedOtwarciem() {
        show()
        rule.onNodeWithText("Brama wjazdowa").performClick()
        shot("okno-bramy")
        assertEquals(emptyList<String>(), sent)
        rule.onNodeWithText("Anuluj").performClick()
        assertEquals(emptyList<String>(), sent)
        rule.onNodeWithText("Brama wjazdowa").performClick()
        rule.onNodeWithText("Wyślij impuls").performClick()
        rule.onNodeWithText("Brama wjazdowa").performClick()
        rule.onNodeWithText("Otwórz").performClick()
        assertEquals(listOf("HOLD 1 0", "A 1 0"), sent)
    }

    @Test fun glosSlucha() { show(state.copy(voice = VoiceState.Listening())); shot("glos-slucha") }

    @Test
    fun glosPotwierdzenieBramy() {
        val text = "otwórz bramę wjazdową"
        show(state.copy(voice = VoiceState.Reply(text, VoiceParser(views).parse(text))))
        shot("glos-brama")
        assertEquals(emptyList<String>(), sent)
        rule.onNodeWithText("Anuluj").assertIsDisplayed()
        rule.onNodeWithText("Tak").performClick()
        assertEquals(listOf("A 1 0"), sent)
    }

    @Test
    fun glosScena() {
        val text = "uruchom scenę dobranoc"
        show(state.copy(voice = VoiceState.Reply(text, VoiceParser(views, scenes = listOf(Scene(1, "Dobranoc"))).parse(text))))
        shot("glos-scena")
        assertEquals(emptyList<String>(), sent)
        rule.onNodeWithText("Tak").performClick()
        assertEquals(listOf("A 1 0"), sent)
    }

    @Test fun glosOffline() { val t = "zapal światło na podjeździe"; show(state.copy(voice = VoiceState.Reply(t, VoiceParser(viewsOf(raw.map { it.copy(online = false) }, emptySet())).parse(t)))); shot("glos-offline") }

    @Test
    fun glosWybor() {
        val text = "podnieś roletę"
        show(state.copy(voice = VoiceState.Reply(text, VoiceParser(views).parse(text))))
        shot("glos-wybor")
        rule.onAllNodesWithText("Kuchnia").onLast().performClick()
        assertEquals(listOf("A 6 0"), sent)
    }

    @Test
    fun wyborHasla() {
        show(state.copy(settings = state.settings.copy(wakeWord = true)), Tab.PANEL, Page.VOICE)
        shot("panel-glos")
        rule.onNodeWithText("Komenda „OK Supla”").performClick()
        assertEquals(listOf("wake"), sent)
    }

    @Test
    fun mikrofonNajpierwInformuje() {
        show()
        rule.onNodeWithContentDescription("Mikrofon").performClick()
        assertEquals(emptyList<String>(), sent)
        rule.onNodeWithText("Dalej").performClick()
        assertEquals(listOf("listen"), sent)
    }

    @Test
    fun roletyISwiatla() {
        show()
        rule.onNodeWithContentDescription("podnieś: Kuchnia").performClick()
        rule.onNodeWithContentDescription("stop: Kuchnia").performClick()
        rule.onNodeWithText("Ogród").performClick()
        assertEquals(listOf("A 6 0", "STOP 6 0", "HOLD 15 0"), sent)
    }

    // ---- 0.4.0: pogoda ----
    @Test
    fun pogodaWlasnyTermometr() {
        var ui by mutableStateOf(state)
        rule.setContent { PanelScreen(ui, actions) }
        rule.onNodeWithText("Pochmurno").assertIsDisplayed()
        rule.onNodeWithText("-2,4°").assertIsDisplayed()                          // termometr Taras zamiast -1,2 z pogody
        ui = state.copy(settings = state.settings.copy(outdoor = 0))
        rule.waitForIdle()
        rule.onNodeWithText("-1,2°").assertIsDisplayed()
        ui = state.copy(settings = state.settings.copy(outdoor = 22))             // wlasny termometr milczy: temperatura z pogody
        rule.waitForIdle()
        rule.onNodeWithText("-1,2°").assertIsDisplayed()
        ui = ui.copy(weather = null)                                              // brak internetu: ostatni odczyt z godzina
        rule.waitForIdle()
        rule.onNodeWithText("Pochmurno").assertDoesNotExist()
        rule.onNodeWithText("8,5°").assertIsDisplayed()
        ui = state.copy(settings = state.settings.copy(outdoor = 0, city = ""), weather = null)
        rule.waitForIdle()
        rule.onNodeWithText("Poznań").assertDoesNotExist()
        rule.onNodeWithText("-2,4°").assertDoesNotExist()
    }

    @Test fun pogodaDwaWyrazy() { show(set { copy(city = "Nowy Tomyśl", outdoor = 0) }.copy(weather = Weather(17.6, 2, true))); shot("pogoda-dwa-wyrazy") }

    @Test
    fun pogodaDluga() {
        show(set { copy(city = "Grodzisk Wielkopolski") }.copy(weather = Weather(-12.4, 56, true), update = UpdateState.Available("9.9.9")))
        rule.onNodeWithText("Marznąca mżawka", useUnmergedTree = true).assertIsNotDisplayed()             // nie miesci sie obok aktualizacji
        rule.onNodeWithText("Grodzisk\nWielkopolski").assertIsDisplayed()
        shot("pogoda-ciasno")
    }

    @Test
    fun pogodaIkony() {
        rule.setContent {
            Column(Modifier.background(C.Bg).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                for (day in listOf(true, false)) Row(horizontalArrangement = Arrangement.spacedBy(40.dp)) { for (s in Sky.entries) WeatherIcon(s, day, Modifier.size(128.dp, 96.dp)) }
            }
        }
        shot("pogoda-ikony")
    }

    @Test
    fun pogodaUstawienia() {
        var ui by mutableStateOf(state.copy(settings = state.settings.copy(city = ""), cities = CitySearch.Found(listOf(City("Poznań", "Województwo wielkopolskie, Polska", 52.40692, 16.92993), City("Poznań", "Województwo lubelskie, Polska", 51.1, 22.3)))))
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live, Tab.PANEL, Page.WEATHER) }
        rule.onNodeWithText("Taras").performScrollTo()
        shot("panel-pogoda")
        rule.onNodeWithText("Poznań · Województwo wielkopolskie, Polska").performClick()
        assertEquals("Poznań", ui.settings.city)
        assertEquals(52.41f, ui.settings.cityLat, 0.01f)
        rule.onNodeWithText("Taras").performScrollTo().performClick()
        rule.onNodeWithText("Piwnica · offline").assertIsDisplayed()
        shot("okno-termometru")
        rule.onNodeWithText("Z pogody · -1,2°").performClick()
        assertEquals(0, ui.settings.outdoor)
        rule.onNodeWithText("Z pogody").assertExists()
    }

    // ---- 0.5.0: sceny, grupy, wygaszacz ----
    private val more get() = state.copy(
        scenes = listOf(Scene(1, "Dobranoc"), Scene(2, "Wyjście z domu", ZonedDateTime.of(state.now, ZoneId.systemDefault()).toInstant().toEpochMilli() + 12_000), Scene(3, "Kino domowe"), Scene(4, "Poranek")),
        groups = listOf(Group(1, 140, "Światła na parterze", setOf(14, 15)), Group(2, 110, "Rolety", setOf(5, 6, 7, 8)), Group(3, 420, "Ogrzewanie", setOf(3, 4)), Group(4, 20, "Bramy", setOf(1)), Group(5, 500, "Zawory", setOf(18, 34, 35)), Group(6, 130, "Gniazdka", setOf(19, 20))),
    )

    @Test
    fun sceny() {
        show(more, Tab.SCENES)
        shot("ekran-sceny")
        rule.onNodeWithText("Trwa, jeszcze 12 s").assertIsDisplayed()
        rule.onAllNodesWithText("Uruchom").onFirst().performClick()
        rule.onNodeWithText("Przerwij").performClick()
        assertEquals(listOf("scena 1 true", "scena 2 false"), sent)
    }

    @Test
    fun grupy() {
        show(more, Tab.GROUPS)
        rule.onNodeWithText("Grupy").assertIsDisplayed()                         // komplet zakladek bez przewijania
        shot("ekran-grupy")
        rule.onAllNodesWithText("Włącz").onFirst().performClick()
        assertEquals(listOf("grupa A 1 0"), sent)
        rule.onAllNodesWithText("Bramy").onLast().performClick()
        assertEquals(1, sent.size)
        rule.onNodeWithText("Impuls do wszystkich").performClick()
        assertEquals("grupa HOLD 4 0", sent.last())
        rule.onNodeWithText("Otwórz").performClick()                              // zawor po zalaniu: ostrzezenie
        rule.onNodeWithText("zalania", substring = true).assertIsDisplayed()
        rule.onAllNodesWithText("Otwórz").onLast().performClick()
        assertEquals("grupa A 5 1", sent.last())
    }

    // ---- 0.5.11: potwierdzenia ----
    /** Aktywny panel: zmiany ustawien naprawde dzialaja. */
    private fun live(start: UiState, tab: Tab = Tab.HOME, page: Page = Page.STATUS): () -> UiState {
        var ui by mutableStateOf(start)
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live, tab, page) }
        return { ui }
    }

    private val gates = more.copy(
        channels = views + viewsOf(listOf(SuplaChannel(60, 30, true, true, sub0 = 0, caption = "Garaż"), SuplaChannel(61, 20, true, caption = "Brama od pola")), emptySet()),
        groups = listOf(Group(4, 20, "Bramy", setOf(1, 60, 61)), Group(7, 10, "Furtki", setOf(2))),
    )

    @Test
    fun grupaBram() {
        show(gates, Tab.GROUPS)
        rule.onAllNodesWithText("Bramy").onLast().performClick()
        shot("okno-grupy-bram")
        rule.onNodeWithText("Zamknij otwarte (1)").performClick()
        assertEquals(listOf("B 60 0"), sent)
        rule.onAllNodesWithText("Bramy").onLast().performClick()
        rule.onNodeWithText("Otwórz zamknięte (1)").performClick()
        assertEquals("A 1 0", sent.last())
        rule.onNodeWithText("Furtki").performClick()
        assertEquals(2, sent.size)
        rule.onNodeWithText("Otwórz").performClick()
        assertEquals("grupa A 7 0", sent.last())
    }

    private val bramy = viewsOf(listOf(
        SuplaChannel(1, 20, true, true, sub0 = 1, caption = "Brama wjazdowa", links = listOf(Assigned(60, 1), Assigned(61, 2))),
        SuplaChannel(60, 60, true, value = 1, parentId = 1, caption = "Czujnik bramy zamkniętej"), SuplaChannel(61, 60, true, value = 0, parentId = 1, caption = "Czujnik bramy uchylonej"),
        SuplaChannel(2, 20, true, true, sub1 = 1, caption = "Brama od pola", icon = 1), SuplaChannel(3, 30, true, true, caption = "Garaż"),
        SuplaChannel(4, 20, true, caption = "Szlaban", icon = 2), SuplaChannel(5, 30, false, caption = "Garaż dziadka"), SuplaChannel(6, 20, true, true, sub0 = 1, caption = "Brama tylna", icon = 1),
        SuplaChannel(7, 30, true, true, sub1 = 1, caption = "Garaż duży"), SuplaChannel(8, 20, true, true, sub1 = 1, caption = "Brama boczna"), SuplaChannel(9, 20, true, true, caption = "Wjazd od lasu"),
        SuplaChannel(10, 20, true, true, caption = "Szlaban parking", icon = 2), SuplaChannel(11, 20, true, true, sub1 = 1, caption = "Szlaban osiedle", icon = 2), SuplaChannel(12, 20, true, true, caption = "Brama do sadu", icon = 1),
        SuplaChannel(13, 10, true, true, sub0 = 1, caption = "Furtka"), SuplaChannel(14, 90, true, true, caption = "Drzwi wejściowe"), SuplaChannel(15, 10, true, caption = "Furtka od pola"),
        SuplaChannel(16, 60, true, value = 0, caption = "Czujnik wjazdu"), SuplaChannel(17, 70, true, value = 1, caption = "Czujnik garażu"), SuplaChannel(18, 10, true, true, caption = "Furtka boczna"), SuplaChannel(19, 10, true, true, sub1 = 1, caption = "Furtka tylna"),
        SuplaChannel(20, 50, true, value = 0, caption = "Czujnik furtki"), SuplaChannel(21, 100, true, value = 1, caption = "Czujnik drzwi"),
    ), emptySet())

    @Test fun zakladkaBram() { show(state.copy(channels = bramy), Tab.GATES); rule.onNodeWithContentDescription("Garaż: otwarta").assertIsDisplayed(); rule.onNodeWithText("zamknięta").assertDoesNotExist(); shot("ekran-bramy") }
    @Test fun czujnikiBram() { show(state.copy(channels = bramy), Tab.SENSORS); shot("ekran-czujniki-bram") }

    @Test
    fun rodzajBramy() {
        val ui = live(state.copy(channels = bramy), Tab.GATES)
        rule.onNodeWithText("Brama wjazdowa").performTouchInput { longClick() }
        rule.onNodeWithText("Dwuskrzydłowa").performScrollTo()
        shot("okno-rodzaj-bramy")
        rule.onNodeWithText("Dwuskrzydłowa").performClick()
        assertEquals(mapOf(1 to GateLook.WING), ui().settings.gateLooks)
        rule.onNodeWithText("Jak w SUPLA").performClick()
        assertEquals(emptyMap<Int, GateLook>(), ui().settings.gateLooks)
        rule.onNodeWithText("Gotowe").performClick()
        assertEquals(emptyList<String>(), sent)
    }


    @Test
    fun potwierdzeniePieca() {
        val ui = live(state, Tab.POWER)
        rule.onNodeWithText("Gniazdko biurko").performClick()
        assertEquals(listOf("HOLD 19 0"), sent)
        rule.onNodeWithText("Gniazdko biurko").performTouchInput { longClick() }
        rule.onNodeWithText("Zawsze pytaj").performScrollTo().performClick()
        shot("okno-potwierdzenie")
        rule.onNodeWithText("Gotowe").performClick()
        assertEquals(mapOf((P.SUBJECT_CHANNEL to 19) to true), ui().settings.asks.own)
        rule.onNodeWithText("Gniazdko biurko").performClick()
        assertEquals(1, sent.size)
        shot("okno-pieca")
        rule.onNodeWithText("Wyłącz").performClick()
        assertEquals("B 19 0", sent.last())
        rule.onNodeWithText("Gniazdko TV").performClick()
        assertEquals("HOLD 20 0", sent.last())
    }

    @Test
    fun bezPytania() {
        live(state.copy(settings = state.settings.copy(asks = Asks().allOff())))
        rule.onNodeWithText("Brama wjazdowa").performClick()
        rule.onNodeWithText("Furtka").performClick()
        assertEquals(listOf("A 1 0", "A 2 0"), sent)
        rule.onNodeWithText("Brama wjazdowa").performTouchInput { longClick() }
        rule.onNodeWithText("Wyślij impuls").performClick()
        assertEquals("HOLD 1 0", sent.last())
    }

    @Test
    fun scenaPytaDotykiem() {
        live(more, Tab.SCENES)
        rule.onNodeWithText("Dobranoc").performTouchInput { longClick() }
        rule.onNodeWithText("Zawsze pytaj").performClick()
        rule.onNodeWithText("Gotowe").performClick()
        rule.onAllNodesWithText("Uruchom").onFirst().performClick()
        assertEquals(emptyList<String>(), sent)
        rule.onNodeWithText("Uruchomić scenę?").assertIsDisplayed()
        rule.onAllNodesWithText("Uruchom").onLast().performClick()
        assertEquals(listOf("scena 1 true"), sent)
    }

    @Test
    fun roletaPytaPoPrzytrzymaniu() {
        live(state, Tab.SHUTTERS)
        rule.onNodeWithText("Kuchnia").performTouchInput { longClick() }
        rule.onNodeWithText("Zawsze pytaj").performScrollTo().performClick()
        rule.onNodeWithText("Gotowe").performClick()
        rule.onNodeWithContentDescription("stop: Kuchnia").performClick()                 // zatrzymanie nigdy nie pyta
        rule.onNodeWithContentDescription("opuść: Kuchnia").performClick()
        assertEquals(listOf("STOP 6 0"), sent)
        rule.onNodeWithText("Zamknij").performClick()
        assertEquals("B 6 0", sent.last())
    }

    @Test
    fun panelPotwierdzenia() {
        val ui = live(more.copy(settings = state.settings.copy(asks = Asks().withOwn(P.SUBJECT_CHANNEL, 19, true).withOwn(P.SUBJECT_SCENE, 1, false))), Tab.PANEL, Page.CONFIRM)
        rule.onNodeWithText("Sterowanie").assertIsDisplayed()
        shot("panel-potwierdzenia")
        rule.onNodeWithText("Wyłącz wszystkie").performScrollTo().performClick()
        rule.onNodeWithText("Wyłącz").performClick()
        assertEquals(false, ui().settings.asks.touch(Ask.GATE))
        rule.onNodeWithText("Przywróć domyślne").performScrollTo().performClick()
        assertEquals(true, ui().settings.asks.touch(Ask.GATE))
        rule.onNodeWithText("Scena: Dobranoc").performScrollTo()
        shot("panel-potwierdzenia-wyjatki")
        rule.onAllNodesWithText("Usuń").onFirst().performClick()
        assertEquals(1, ui().settings.asks.own.size)
    }

    // ---- 0.5.1 ----
    @Test
    fun scenyIGrupyNaEkranieGlownym() {
        show(more.copy(settings = state.settings.copy(homeScenes = listOf(3, 2, 99), homeGroups = listOf(2))))
        shot("ekran-glowny-sceny")
        rule.onNodeWithText("Dobranoc").assertDoesNotExist()
        rule.onNodeWithContentDescription("uruchom: Kino domowe").performClick()
        rule.onNodeWithContentDescription("przerwij: Wyjście z domu").performClick()
        rule.onNodeWithContentDescription("zamknij: Rolety").performClick()
        assertEquals(listOf("scena 3 true", "scena 2 false", "grupa B 2 0"), sent)
    }

    @Test
    fun lupka() {
        var ui by mutableStateOf(more)
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live, Tab.PANEL, Page.CHANNELS) }
        shot("panel-kanaly-lupka")
        rule.onNode(hasSetTextAction()).performTextInput("swiatla par")
        rule.onNodeWithText("Światła na parterze").assertIsDisplayed()
        rule.onNodeWithText("EKRAN GŁÓWNY").assertDoesNotExist()
        rule.onNodeWithText("Ekran główny").performClick()
        assertEquals(listOf(1), ui.settings.homeGroups)
        rule.onNodeWithContentDescription("wyczyść").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("syp")
        rule.onAllNodesWithText("Sypialnia").onFirst().assertIsDisplayed()
        rule.onNodeWithText("Furtka").assertDoesNotExist()
        shot("panel-szukanie")
        rule.onNode(hasSetTextAction()).performTextInput("qq")
        rule.onNodeWithText("Nic nie pasuje", substring = true).assertIsDisplayed()
    }

    @Test
    fun powrotNaEkranGlowny() {
        var ui by mutableStateOf(state)
        rule.mainClock.autoAdvance = false
        rule.setContent { PanelScreen(ui, actions, Tab.LIGHTS) }
        rule.mainClock.advanceTimeBy(50_000)
        rule.onNodeWithText("BRAMY").assertDoesNotExist()
        rule.mainClock.advanceTimeBy(20_000)
        rule.onNodeWithText("BRAMY").assertExists()                               // domyslnie po minucie
        ui = state.copy(settings = state.settings.copy(homeAfter = 0))
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithText("Światło").performClick()
        rule.mainClock.advanceTimeBy(30 * 60_000L)
        rule.onNodeWithText("BRAMY").assertDoesNotExist()                         // nigdy
    }

    // ---- 0.5.2: powiadomienia ----
    private fun ago(min: Long) = state.now.minusMinutes(min).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val told get() = listOf(
        Notice(ago(1), 10, 1000, "Zalanie – łazienka", "Wykryto zalanie.", true), Notice(ago(92), 37, 310, "Licznik główny", "3520 W, powyżej ustawionego progu 3000 W."),
        Notice(ago(190), 11, 1010, "Ruch – garaż", "Wykryto ruch."), Notice(ago(1300), 1, 20, "Brama wjazdowa", "Otwarte dłużej niż 10 min."), Notice(ago(1500), 28, 230, "Okno – strych", "Słaba bateria."), Notice(ago(4400), 9, 230, "Okno – kuchnia", "Otwarte."),
    )
    private fun bell(seen: Long) = state.copy(settings = state.settings.copy(noticesSeen = seen), notices = told)

    @Test
    fun dzwonek() {
        var ui by mutableStateOf(bell(ago(100)))
        val live = object : Actions by actions { override fun readNotices() { ui = ui.copy(settings = ui.settings.copy(noticesSeen = ago(0))) } }
        rule.setContent { PanelScreen(ui, live) }
        shot("dzwonek-nowe")
        rule.onNodeWithContentDescription("Powiadomienia, nowe: 2").performClick()
        rule.onNodeWithText("Wykryto zalanie.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Powiadomienia").assertExists()
        rule.onNodeWithText("Cała historia i ustawienia").performClick()
        rule.onNodeWithText("DZISIAJ").assertIsDisplayed()
        rule.onNodeWithText("Ustawienia powiadomień").performClick()
        rule.onNodeWithText("Tylko dzwonek").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun czyszczeniePodDzwonkiemZostawiaHistorie() {
        var ui by mutableStateOf(bell(ago(0)))
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live) }
        rule.onNodeWithContentDescription("Powiadomienia").performClick()
        rule.onNodeWithText("Wykryto zalanie.").assertIsDisplayed()
        shot("okno-powiadomien")
        rule.onNodeWithText("Wyczyść listę").performClick()
        rule.onNodeWithText("Wykryto zalanie.").assertDoesNotExist()
        rule.onNodeWithText("Lista jest pusta", substring = true).assertIsDisplayed()
        assertEquals(false, "wyczysc" in sent)
        ui = ui.copy(notices = listOf(Notice(ago(0), 9, 230, "Okno – kuchnia", "Nowe otwarcie.")) + ui.notices)      // nowe znow widac
        rule.onNodeWithText("Nowe otwarcie.").assertIsDisplayed()
        rule.onNodeWithText("Cała historia i ustawienia").performClick()
        rule.onNodeWithText("HISTORIA · 7").assertExists()
    }

    // ---- 0.5.4 ----
    @Test
    fun licznikiWZakladceCzujniki() {
        show(state.copy(channels = viewsOf(raw.map { if (it.id == 40) it.copy(online = false, value = 0) else it }, emptySet(), mapOf(40 to Reading(14_820, at)))), Tab.SENSORS)
        rule.onNodeWithText("14,820").assertIsDisplayed()                         // licznik milczy: ostatni odczyt
        rule.onNodeWithText("WODA, GAZ I CIEPŁO").assertIsDisplayed()
        rule.onNodeWithText("123,456 m³").assertIsDisplayed()
        rule.onNodeWithText("Pobrana 9876,54 kWh").assertExists()
        rule.onNodeWithText("Oddana 1234,56 kWh").assertExists()
        rule.onAllNodesWithText("Oddana", substring = true).assertCountEquals(1)
    }

    @Test
    fun oknoTylkoWZakladce() {
        val ui = set { copy(shutterWindow = true, shutterHome = false) }
        show(ui)
        rule.onAllNodesWithText("100%").onFirst().assertIsDisplayed()
        shot("ekran-glowny-pasek")
    }

    @Test
    fun wyborRolet() {
        var ui by mutableStateOf(state)
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live, Tab.PANEL, Page.LAYOUT) }
        rule.onNodeWithText("Okno tylko w zakładce Rolety").performScrollTo().performClick()
        assertEquals(true to false, ui.settings.shutterWindow to ui.settings.shutterHome)
        rule.onNodeWithText("Okno z roletą").performClick()
        assertEquals(true to true, ui.settings.shutterWindow to ui.settings.shutterHome)
        rule.onNodeWithText("Pasek").performClick()
        assertEquals(false, ui.settings.shutterWindow)
    }

    // ---- 0.5.5 ----
    @Test
    fun rodzajePowiadomien() {
        var ui by mutableStateOf(state)
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live, Tab.PANEL, Page.NOTICES) }
        assertEquals(true, ui.settings.notifies(10, 1000) && ui.settings.notifies(18, 500) && !ui.settings.notifies(14, 140))
        rule.onNodeWithText("Ustawienia powiadomień").performClick()
        rule.onNodeWithText("Światła").performClick()
        assertEquals(true, ui.settings.notifies(14, 140) && ui.settings.notifies(15, 140) && !ui.settings.notifies(19, 130))
        ui = ui.copy(settings = ui.settings.copy(notifyFlip = setOf(14)))         // jedna lampa wylaczona osobno
        rule.onNodeWithText("Światła · ", substring = true).performClick()        // znow caly rodzaj
        assertEquals(emptySet<Int>(), ui.settings.notifyFlip)
        rule.onNodeWithText("Bramy i drzwi").performClick()
        rule.onNodeWithText("Wszystkie").performScrollTo().performClick()
        assertEquals(2, ui.settings.noticeRead)
        shot("panel-powiadomienia-rodzaje")
        rule.onNodeWithText("Wypróbuj głos").performScrollTo().performClick()
        assertEquals("mow", sent.last())
        rule.onNodeWithText("Światła").performScrollTo().performClick()
        assertEquals(false, ui.settings.notifies(14, 140))
    }

    @Test
    fun odpowiedziGlosem() {
        show(set { copy(voiceAnswer = true) }.copy(speech = SpeechStatus.READY), Tab.PANEL, Page.VOICE)
        rule.onNodeWithText("Wypróbuj głos").assertIsDisplayed()
        shot("panel-glos-odpowiedzi")
    }

    @Test
    fun brakPolskiegoGlosu() {
        show(set { copy(voiceAnswer = true) }.copy(speech = SpeechStatus.MISSING), Tab.PANEL, Page.VOICE)
        rule.onNodeWithText("Brak polskiego głosu").assertIsDisplayed()
        rule.onNodeWithText("Ustawienia mowy").performClick()
        assertEquals("ustawienia mowy", sent.last())
    }

    @Test
    fun okienkoPowiadomienia() {
        var ui by mutableStateOf(bell(ago(100)))
        rule.setContent { PanelScreen(ui, actions) }
        ui = ui.copy(popup = 1 to told[0])
        rule.waitForIdle()
        rule.onNodeWithText("Wykryto zalanie.").assertIsDisplayed()
        shot("okienko-powiadomienia")
        rule.onNodeWithContentDescription("zamknij powiadomienie").performClick()
        rule.onNodeWithText("Wykryto zalanie.").assertDoesNotExist()
    }

    @Test
    fun historiaPowiadomien() {
        show(bell(ago(100)), Tab.PANEL, Page.NOTICES)
        shot("panel-historia")
        rule.onNodeWithText("WCZORAJ").assertExists()
        rule.onNodeWithText("Ustawienia powiadomień").performClick()
        shot("panel-powiadomienia")
        rule.onNodeWithText("Kropla").performScrollTo().performClick()
        assertEquals("dzwiek 4", sent.last())
        rule.onNodeWithText("Historia").performClick()
        rule.onNodeWithText("Wyczyść historię").performClick()
        assertEquals("dzwiek 4", sent.last { it != "przeczytane" })
        rule.onNodeWithText("Wyczyść").performClick()
        assertEquals("wyczysc", sent.last())
    }

    @Test
    fun wyborPowiadomien() {
        var ui by mutableStateOf(state)
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live, Tab.PANEL, Page.CHANNELS) }
        rule.onNode(hasSetTextAction()).performTextInput("taras")
        rule.onNodeWithText("Powiadamiaj").performClick()
        assertEquals(Limit(high = 30), ui.settings.limits[17])
        rule.onNodeWithText("Temperatura powyżej").assertIsDisplayed()
        shot("panel-progi")
        rule.onNodeWithContentDescription("wyczyść").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("ruch")
        rule.onNodeWithText("Powiadamiaj").performClick()
        assertEquals(true, ui.settings.notifies(11, 1010) && ui.settings.notifies(10, 1000) && !ui.settings.notifies(9, 230))
    }

    @Test
    fun bezScenIGrupNieMaZakladek() {
        show()
        rule.onNodeWithText("Sceny").assertDoesNotExist()
        rule.onNodeWithText("Grupy").assertDoesNotExist()
    }

    private val forecast = Weather(7.3, 3, true, listOf(Day(LocalDate.of(2026, 12, 20), 3, 9.0, 5.0), Day(LocalDate.of(2026, 12, 21), 3, 8.2, 3.6), Day(LocalDate.of(2026, 12, 22), 61, 6.0, 3.0), Day(LocalDate.of(2026, 12, 23), 2, 5.0, -0.2), Day(LocalDate.of(2026, 12, 24), 73, 1.0, -3.0), Day(LocalDate.of(2026, 12, 25), 0, -1.0, -6.0)))
    private fun saver(n: Int) = set { copy(saver = n, outdoor = 0) }.copy(asleep = true, weather = forecast)
    @Test fun wygaszaczZegar() { show(saver(1)); shot("wygaszacz-zegar") }
    @Test fun wygaszaczPogoda() { show(saver(2)); shot("wygaszacz-pogoda") }
    @Test fun wygaszaczPrognoza() { show(saver(3)); rule.onNodeWithText("Dzisiaj").assertIsDisplayed(); shot("wygaszacz-prognoza") }
    @Test fun wygaszaczBezInternetu() { show(saver(3).copy(weather = null)); rule.onNodeWithText("Dzisiaj").assertDoesNotExist() }
    @Test fun wygaszaczOstrzezenie() { show(saver(1).copy(warnings = listOf(Warning("Brama wjazdowa", "od 12 min")))); rule.onNodeWithText("Dom").assertExists() }
    @Test @Config(qualifiers = "w960dp-h540dp-land-mdpi") fun wygaszaczNiski() { show(saver(3)); shot("wygaszacz-niski") }

    @Test
    fun wygaszaczWybor() {
        var ui by mutableStateOf(state)
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live, Tab.PANEL, Page.DISPLAY) }
        rule.onNodeWithText("Zegar z prognozą").performScrollTo().performClick()
        assertEquals(3, ui.settings.saver)
        shot("panel-wygaszacz")
        ui = ui.copy(settings = ui.settings.copy(dimLevel = 0))
        rule.onNodeWithText("Przy jasności 0%", substring = true).assertExists()
    }

    @Test
    fun prognoza() {
        val w = parseWeather("""{"current":{"temperature_2m":7.3,"weather_code":3,"is_day":1},"daily":{"time":["2026-12-27","2026-12-28"],"weather_code":[3,61],"temperature_2m_max":[8.1,6.0],"temperature_2m_min":[4.0,null]}}""")
        assertEquals(listOf(Day(LocalDate.of(2026, 12, 27), 3, 8.1, 4.0)), w.days)
    }

    @Test
    fun pogodaOdpowiedzi() {
        assertEquals(Weather(4.2, 3, false), parseWeather("""{"latitude":52.4,"current":{"time":"2026-01-15T12:00","interval":900,"temperature_2m":4.2,"weather_code":3,"is_day":0}}"""))
        assertEquals(listOf(City("Poznań", "Polska", 52.4, 16.9)), parseCities("""{"results":[{"id":1,"name":"Poznań","latitude":52.4,"longitude":16.9,"country":"Polska"}]}"""))
        assertEquals(emptyList<City>(), parseCities("""{"generationtime_ms":0.5}"""))
        for (c in listOf(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 97, 99)) assertEquals(true, Weather(0.0, c, true).text.isNotEmpty())
        assertEquals(listOf("Poznań", "Nowy\nTomyśl", "Nowy Dwór\nMazowiecki", ""), listOf("Poznań", "Nowy Tomyśl", "Nowy Dwór Mazowiecki", "").map { cityLines(it) })
    }

    /** Yepestis: kolejnosc kanalow w zakladkach. */
    @Test
    fun kolejnoscKanalow() {
        var ui by mutableStateOf(set { copy(favourites = emptyList()) })
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live, Tab.PANEL, Page.CHANNELS) }
        rule.onNodeWithText("Przywróć kolejność z SUPLA").assertDoesNotExist()
        rule.onAllNodesWithContentDescription("niżej w zakładce").onFirst().performClick()   // Brama wjazdowa pod Furtke
        rule.onNodeWithText("Przywróć kolejność z SUPLA").assertIsDisplayed()
        shot("panel-kolejnosc")
        rule.onAllNodesWithText("Bramy").onLast().performClick()
        val gate = rule.onNodeWithText("Brama wjazdowa").fetchSemanticsNode().positionInRoot
        val door = rule.onNodeWithText("Furtka").fetchSemanticsNode().positionInRoot
        assertEquals(true, door.y < gate.y || door.x < gate.x)
        ui = ui.copy(settings = ui.settings.copy(order = emptyList()))
        rule.waitForIdle()
        assertEquals(true, rule.onNodeWithText("Brama wjazdowa").fetchSemanticsNode().positionInRoot.x < rule.onNodeWithText("Furtka").fetchSemanticsNode().positionInRoot.x)
    }

    @Test
    fun trybTermostatu() {
        show(tab = Tab.CLIMATE)
        rule.onNodeWithText("Program").performClick()
        shot("okno-trybu")
        rule.onNodeWithText("Program tygodniowy").performClick()                 // obecny tryb: nic nie wysyla
        assertEquals(emptyList<String>(), sent)
        rule.onAllNodesWithText("Ręcznie").onFirst().performClick()
        rule.onNodeWithText("Program tygodniowy").performClick()
        rule.onNodeWithText("Program tygodniowy").assertDoesNotExist()
        rule.onAllNodesWithText("Włącz").onFirst().performClick()
        rule.onNodeWithText("Program tygodniowy").performClick()
        assertEquals(2, sent.size)
        assertEquals(true, sent.all { it.startsWith("PROGRAM ") })
        rule.onNodeWithText("Program").performClick()
        rule.onAllNodesWithText("Wyłączony").onLast().performClick()
        assertEquals(true, sent.last().startsWith("B "))
    }

    @Test
    fun termostatWysylaRaz() {
        show()
        rule.onAllNodesWithText("+").onFirst().performClick()
        rule.onNodeWithText("22,5°").assertIsDisplayed()
        rule.onAllNodesWithText("+").onFirst().performClick()
        rule.onNodeWithText("23,0°").assertIsDisplayed()
        assertEquals(emptyList<String>(), sent)
        rule.mainClock.advanceTimeBy(1000)
        assertEquals(listOf("TEMP 3 230"), sent)
    }

    // ---- 0.6.0: boksy i lewy pasek ----
    private fun List<HomeBox>.named(t: String) = first { it.title == t }
    private fun place(b: HomeBox) = listOf(b.x, b.y, b.w, b.h)
    private var ui by mutableStateOf(state)
    private val saved get() = ui.settings.boxes!!
    private val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
    private fun open(from: UiState, tab: Tab = Tab.HOME, page: Page = Page.STATUS) { ui = from; rule.setContent { PanelScreen(ui, live, tab, page) } }
    private fun hold(x: Float, y: Float) = rule.onRoot().performTouchInput { longClick(Offset(x, y)) }

    @Test
    fun odpowiedzGlosem() {
        val run = VoiceReply.Run(listOf(VoiceCommand(Op.A, 6)))
        open(state.copy(voice = VoiceState.Reply("otwórz roletę salon", VoiceReply.Choose(listOf("Roleta salon" to run, "Roleta salon taras" to run, "Roleta salon duża" to run)), listening = true)))
        rule.onNodeWithText("Powiedz nazwę", substring = true).assertIsDisplayed()
        shot("glos-odpowiedz")
        rule.onNodeWithText("Roleta salon taras").performClick()
        assertEquals("A 6 0", sent.last())
        ui = ui.copy(voice = VoiceState.Reply("dobranoc", VoiceReply.Confirm("Uruchomić scenę: Dobranoc?", run.commands), listening = true))
        rule.waitForIdle()
        shot("glos-tak-nie")
        rule.onNodeWithText("Powiedz „tak” albo „nie”.").assertIsDisplayed()
    }

    @Test
    fun odpowiedzJuzOtwarta() {
        open(state.copy(voice = VoiceState.Reply("otwórz bramę garażową", VoiceReply.Answer("Brama garażowa: już otwarta."))))
        rule.onNodeWithText("Brama garażowa: już otwarta.").assertIsDisplayed()
        shot("glos-juz-otwarta")
        ui = ui.copy(voice = VoiceState.Reply("otwórz bramę garażową", VoiceReply.Confirm("Brama garażowa\nCzęściowo otwarta. Brama może jeszcze jechać, a impuls ją wtedy zatrzyma. Gdy stoi, impuls ją otworzy albo zamknie.", listOf(VoiceCommand(Op.HOLD, 1)))))
        rule.waitForIdle()
        rule.onNodeWithText("Wyślij impuls").assertIsDisplayed()
        shot("glos-czesciowo")
    }

    /** Uchylona brama moze jeszcze jechac: okno po dotknieciu ostrzega, ze impuls ja zatrzyma. */
    @Test
    fun bramaWPolowie() {
        open(state.copy(channels = viewsOf(listOf(SuplaChannel(1, 20, true, true, sub1 = 1, caption = "Brama wjazdowa")), emptySet())), Tab.GATES)
        rule.onNodeWithText("Brama wjazdowa").performClick()
        rule.onNodeWithText("Brama może jeszcze jechać, a impuls ją wtedy zatrzyma.", substring = true).assertIsDisplayed()
        assertEquals(emptyList<String>(), sent)
        shot("brama-w-polowie")
    }

    // ---- kopia wygladu ----
    @Test
    fun kopiaWygladu() {
        open(state.copy(canUndo = true), Tab.PANEL, Page.LAYOUT)
        rule.onNodeWithText("Cofnij").performScrollTo()
        shot("panel-kopia")
        rule.onNodeWithText("Wyślij").performClick()
        shot("kopia-pytanie")
        rule.onNodeWithText("Zapisz kopię i dalej").performClick()
        assertEquals(listOf("zapisz", "przekaz true"), sent)
        rule.onNodeWithText("Odbierz").performClick()
        rule.onNodeWithText("Dalej bez kopii").performClick()
        assertEquals("przekaz false", sent.last())
        ui = ui.copy(share = ShareState.Sending("003330042"))
        rule.waitForIdle()
        shot("kopia-kod")
        ui = ui.copy(share = ShareState.Entering())
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextInput("003 330 042")
        shot("kopia-wpisz")
        ui = ui.copy(share = ShareState.Entering(error = "Kod się nie zgadza. Sprawdź go na drugim urządzeniu."))
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).performTextReplacement("003 330 042")
        shot("kopia-odbierz")
        rule.onAllNodesWithText("Odbierz").onLast().performClick()
        assertEquals("kod 003330042", sent.last())
    }

    @Test
    fun plikWygladu() {
        val s = Settings(
            server = "svr5.supla.org", email = "jan@example.com", city = "Poznań", hidden = setOf(4), order = listOf(3, 2), favourites = listOf(1), homeScenes = listOf(5), sideOrder = listOf("GATES", "r12"),
            sideIcons = mapOf("r12" to "bed"), gateLooks = mapOf(1 to GateLook.WING), periods = mapOf(39 to Period.WEEK), measures = mapOf(19 to listOf(Measure.POWER, Measure.COUNTER, Measure.VOLTS, Measure.AMPS)), cloudIcons = setOf(2), tileIcons = mapOf(19 to "washer"), doors = mapOf(2 to DoorSensors(13, 9)), asSensor = setOf(19), bigTiles = true, byLocation = true, shutterWindow = true,
            boxes = listOf(HomeBox(1, "Żółty | boks", 0, 0, 2, 3, listOf(BoxItem(ItemKind.CHANNEL, 7)))), pages = mapOf("GATES" to listOf(HomeBox(2, "B", 1, 0, 2, 4, listOf(BoxItem(ItemKind.CHANNEL, 8))))), saver = 2,
        ).let { it.copy(boxes = Boxes.read(Boxes.write(it.boxes!!.map { b -> b.copy(title = Boxes.clip(b.title)) }))) }
        val text = Appearance.write(s, "0.6.0")
        for (secret in listOf("svr5", "example", "Poznań")) assertEquals(false, secret in text)
        val other = Settings(server = "inny", email = "ola@example.com", city = "Gniezno", volume = 30)
        assertEquals(s.copy(server = "inny", email = "ola@example.com", city = "Gniezno", volume = 30), Appearance.read(text, other))
        assertEquals(setOf(1, 2, 3, 4, 7, 8), Appearance.channels(s))
        for (bad in listOf("", "{}", "[1]", "tekst")) assertEquals(true, runCatching { Appearance.read(bad, other) }.exceptionOrNull() is org.json.JSONException)
    }

    @Test
    fun dzialyUstawien() {
        open(state, Tab.PANEL, Page.STATUS)
        shot("panel-stan")
        for ((group, page) in listOf("Alarmy" to "Ostrzeżenia", "Urządzenie" to "Dźwięk", "Sterowanie" to "Głos", "Wygląd" to "Pogoda")) {
            rule.onNodeWithText(group).performClick()
            rule.onAllNodesWithText(page).onFirst().performClick()
        }
        rule.onNodeWithText("POGODA NA GÓRZE EKRANU").assertIsDisplayed()
    }

    // ---- boksy na pozostalych kartach ----
    private val sensors get() = ui.settings.pages["SENSORS"]!!

    @Test
    fun boksyNaKarcie() {
        open(state, Tab.SENSORS)
        rule.onNodeWithText("WODA, GAZ I CIEPŁO").performTouchInput { longClick() }
        shot("karta-menu")
        rule.onNodeWithText("Zmień wielkość i miejsce").performClick()
        rule.onNodeWithText("Układ: Czujniki").assertIsDisplayed()
        shot("karta-uklad")
        assertEquals(emptyMap<String, List<HomeBox>>(), ui.settings.pages)                          // samo otwarcie niczego nie zapisuje
        rule.onNodeWithContentDescription("węższy").performClick()
        rule.onNodeWithContentDescription("węższy").performClick()
        assertEquals(2, sensors.named("WODA, GAZ I CIEPŁO").w)
        assertEquals(null, ui.settings.boxes)                                                       // Dom zostaje bez zmian
        rule.onNodeWithText("Gotowe").performClick()
        shot("karta-boksy")
        rule.onNodeWithText("Bramy").performClick()
        rule.onNodeWithText("BRAMY").assertIsDisplayed()
    }

    @Test
    fun pasekPozaBoksami() {
        open(state, Tab.SENSORS)
        rule.onNodeWithText("Poza boksami", substring = true).assertDoesNotExist()
        rule.onNodeWithText("WODA, GAZ I CIEPŁO").performTouchInput { longClick() }
        rule.onNodeWithText("Usuń boks").performClick()
        rule.onNodeWithText("Usuń").performClick()
        shot("karta-pasek")
        rule.onNodeWithText("Poza boksami: ", substring = true).performClick()
        shot("karta-poza-boksami")
        rule.onNodeWithContentDescription("ukryj: Gaz").performClick()
        assertEquals(true, 39 in ui.settings.hidden)
        rule.onNodeWithContentDescription("do boksu: Ciepło").performClick()
        rule.onNodeWithContentDescription("Czujniki: LICZNIKI ENERGII").performClick()
        assertEquals(true, BoxItem(ItemKind.CHANNEL, 40) in sensors.named("LICZNIKI ENERGII").items)
        assertEquals(emptyList<String>(), sent)
    }

    @Test
    fun przenoszenie() {
        open(state, Tab.SENSORS)
        rule.onNodeWithText("Gaz").performScrollTo().performClick()
        rule.onNodeWithText("Przenieś do boksu...").performScrollTo().performClick()
        shot("przenies")
        rule.onNodeWithContentDescription("Dom: nowy boks").performScrollTo().performClick()
        val item = BoxItem(ItemKind.CHANNEL, 39)
        assertEquals(true, ui.settings.boxes!!.last().items == listOf(item))
        assertEquals(false, Boxes.has(sensors, item))
        rule.onNodeWithText("Poza boksami", substring = true).assertDoesNotExist()                 // widac go na Domu
    }

    @Test
    fun wyborKanalow() {
        open(more.copy(settings = more.settings.copy(pickAny = true)), Tab.SHUTTERS)
        rule.onNodeWithText("ROLETY").performTouchInput { longClick() }
        rule.onNodeWithText("Rolety jako okno").performClick()
        assertEquals(true, ui.settings.pages["SHUTTERS"]!!.single().window)
        shot("karta-rolety-okna")
        rule.onNodeWithText("ROLETY").performTouchInput { longClick() }
        rule.onNodeWithText("Kanały i kolejność").performClick()
        shot("wybor-kanalow")
        val before = ui.settings.pages["SHUTTERS"]!!.single().items
        rule.onNodeWithContentDescription("przeciągnij: Salon").performTouchInput { down(center); moveBy(Offset(0f, 30f)); moveBy(Offset(0f, 60f)); up() }
        assertEquals(listOf(before[1], before[0]) + before.drop(2), ui.settings.pages["SHUTTERS"]!!.single().items)
        rule.onAllNodesWithText("Sceny").onLast().performClick()
        rule.onNodeWithContentDescription("dodaj: Dobranoc").performClick()
        assertEquals(BoxItem(ItemKind.SCENE, 1), ui.settings.pages["SHUTTERS"]!!.single().items.last())
    }

    @Test
    fun ukladyOsobneDlaLokalizacji() {
        val custom = mapOf("GATES" to listOf(HomeBox(1, "MOJE", 0, 0, 2, 3, listOf(BoxItem(ItemKind.CHANNEL, 1)))))
        open(rooms.copy(settings = rooms.settings.copy(pages = custom)))
        rule.onNodeWithText("Wejście i ogród").performClick()
        rule.onNodeWithText("MOJE").assertDoesNotExist()
        ui = ui.copy(settings = ui.settings.copy(byLocation = false))
        rule.waitForIdle()
        rule.onAllNodesWithText("Bramy").onFirst().performClick()
        rule.onNodeWithText("MOJE").assertIsDisplayed()
    }

    @Test
    fun zapisUkladow() {
        val b = listOf(HomeBox(1, "A", 0, 0, 2, 3, listOf(BoxItem(ItemKind.CHANNEL, 7)), big = true, window = false))
        val pages = mapOf("GATES" to b, "r12" to emptyList(), "SHUTTERS" to b.map { it.copy(big = null, window = true) })
        assertEquals(pages, Boxes.readAll(Boxes.writeAll(pages)))
        assertEquals(emptyMap<String, List<HomeBox>>(), Boxes.readAll(""))
        assertEquals(b.map { it.copy(window = null) }, Boxes.read("1|0|0|2|3|A|c7|d"))               // zapis z bety
    }

    /** Kazdy krok jest klatka animacji pokazujacej uklad. */
    @Test
    fun boksOdPoczatkuDoKonca() {
        open(more)
        shot("boksy-01")
        rule.onNodeWithText("CZUJNIKI").performTouchInput { longClick() }
        rule.onNodeWithText("Zmień nazwę").assertIsDisplayed()
        shot("boksy-02")
        rule.onNodeWithText("Usuń boks").performClick()
        rule.onNodeWithText("Usuń").performClick()
        assertEquals(listOf("BRAMY", "TERMOSTATY", "ROLETY", "ŚWIATŁO"), saved.map { it.title })
        rule.onNodeWithText("CZUJNIKI").assertDoesNotExist()
        hold(820f, 500f)                                                         // wolne miejsce po usunietym boksie
        shot("boksy-03")
        rule.onNodeWithText("Dodaj boks").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("WIECZÓR")
        shot("boksy-04")
        rule.onNodeWithText("Zapisz").performClick()
        assertEquals(listOf(2, 3, 1, 3), place(saved.named("WIECZÓR")))
        shot("boksy-05")
        rule.onNodeWithText("Dodaj kanały").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("sto")
        rule.onNodeWithContentDescription("dodaj: Stół").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("kino")
        rule.onNodeWithContentDescription("dodaj: Kino domowe").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("gabinet")
        rule.onNodeWithContentDescription("dodaj: Gabinet").performClick()
        rule.onNodeWithContentDescription("wyczyść").performClick()
        rule.onNodeWithText("W BOKSIE · 3", substring = true).assertIsDisplayed()
        shot("boksy-06")
        rule.onNodeWithContentDescription("wyżej: Kino domowe").performClick()
        assertEquals(listOf("s3", "c33", "c8"), saved.named("WIECZÓR").items.map { it.toString() })
        rule.onAllNodesWithText("Gotowe").onLast().performClick()
        shot("boksy-07")
        // dolny bok o dwa wiersze nizej
        rule.onNodeWithContentDescription("dolny bok: WIECZÓR").performTouchInput { down(center); repeat(8) { moveBy(Offset(0f, 21f)) } }
        shot("boksy-08")
        rule.onRoot().performTouchInput { up() }
        assertEquals(listOf(2, 3, 1, 6), place(saved.named("WIECZÓR")))          // trzy kanaly potrzebuja czterech wierszy
        assertEquals(setOf("dom"), ui.settings.fixedPages)                       // od teraz wysokosci ustawia uzytkownik
        // przeciagniecie na sasiada zamienia boksy miejscami
        rule.onNodeWithContentDescription("przesuń boks: WIECZÓR").performTouchInput { down(center); repeat(10) { moveBy(Offset(30f, 0f)) } }
        shot("boksy-09")
        assertEquals(2, saved.named("WIECZÓR").x)                                // zapis dopiero po puszczeniu
        rule.onRoot().performTouchInput { up() }
        assertEquals(3, saved.named("WIECZÓR").x)
        assertEquals(2, saved.named("ŚWIATŁO").x)
        assertEquals(emptyList<String>(), sent)                                  // ukladanie niczego nie wlacza
        rule.onNodeWithText("Gotowe").performClick()
        shot("boksy-10")
        rule.onNodeWithText("Stół").performClick()
        rule.onNodeWithContentDescription("uruchom: Kino domowe").performClick()
        assertEquals(listOf("HOLD 33 0", "scena 3 true"), sent)
        assertEquals(saved, Boxes.read(Boxes.write(saved)))
    }

    @Test
    fun boksPrzyciskamiIPowrotDoDomyslnego() {
        open(state, Tab.PANEL, Page.LAYOUT)
        shot("panel-uklad")
        rule.onNodeWithText("Przywróć domyślny").assertDoesNotExist()
        rule.onNodeWithText("Zmień układ").performClick()
        rule.onNodeWithContentDescription("przesuń boks: BRAMY").performClick()
        rule.onNodeWithContentDescription("szerszy").performClick()
        assertEquals(listOf(0, 0, 3, 3), place(saved.named("BRAMY")))
        rule.onNodeWithContentDescription("w prawo").performClick()
        assertEquals(1, saved.named("BRAMY").x)
        rule.onNodeWithContentDescription("w dół").performClick()
        rule.onNodeWithText("Gotowe").performClick()
        rule.onNodeWithContentDescription("Ustawienia").performClick()
        rule.onNodeWithText("Wygląd").performClick()
        rule.onNodeWithText("Przywróć domyślny").performClick()
        rule.onNodeWithText("Przywróć").performClick()
        assertEquals(null, ui.settings.boxes)
    }

    @Test
    fun boksPilotem() {
        ui = state
        rule.setContent { CompositionLocalProvider(LocalInputModeManager provides Keys) { PanelScreen(ui, live) } }
        rule.onNodeWithText("BRAMY").requestFocus()
        press(listOf(Key.DirectionCenter))
        rule.onNodeWithText("Zmień nazwę").assertIsDisplayed()
        press(listOf(Key.DirectionDown, Key.DirectionCenter))
        rule.onNodeWithContentDescription("szerszy").requestFocus()
        press(listOf(Key.DirectionCenter))
        assertEquals(3, saved.named("BRAMY").w)
        shot("pilot-boks")
    }

    @Test
    fun malyBoksPokazujeReszte() {
        val c = { ids: IntRange -> ids.map { BoxItem(ItemKind.CHANNEL, it) } }
        open(state.copy(settings = state.settings.copy(fixedPages = setOf("dom"), boxes = listOf(
            HomeBox(1, "RÓŻNE", 0, 0, 1, 4, c(3..9)), HomeBox(2, "SALON", 1, 0, 2, 4, c(14..19)), HomeBox(3, "PUSTY", 3, 0, 1, 2), HomeBox(4, "WSZYSTKO", 0, 4, 4, 4, c(1..20)),
        ))))
        shot("ekran-boksy-mieszane")
        rule.onAllNodesWithText("jeszcze", substring = true).onFirst().performClick()
        shot("okno-calego-boksu")
        rule.onNodeWithText("Zamknij").performClick()
        rule.onNodeWithText("Dodaj kanały").assertIsDisplayed()
    }

    /** Kafelek oplaty: dopiero 7 dni przed terminem. */
    @Test
    fun kafelekOplatyTydzienWczesniej() {
        val day = state.now.toLocalDate()
        fun bills(d: Long) = state.settings.copy(bills = listOf(io.github.lector81.suplus.core.Bill(1, "Woda", 100, day.plusDays(d), 1)))
        open(state.copy(settings = bills(8)))
        rule.onNodeWithText("OPŁATA", substring = true).assertDoesNotExist()
        ui = ui.copy(settings = bills(7))
        rule.waitForIdle()
        rule.onNodeWithText("OPŁATA", substring = true).assertIsDisplayed()
    }

    /** Boks ma wysokosc swojej tresci, takze we wlasnym ukladzie, i oddaje miejsce nastepnemu; reczna wysokosc mozna cofnac. */
    @Test
    fun boksyWedlugTresci() {
        val c = { ids: IntRange -> ids.map { BoxItem(ItemKind.CHANNEL, it) } }
        val all = listOf(HomeBox(1, "DUZY", 0, 0, 2, 9, c(3..4)), HomeBox(2, "OBOK", 2, 0, 2, 2, c(5..12)), HomeBox(3, "NIZEJ", 0, 9, 2, 3, c(14..15)))
        fun top() = rule.onNodeWithText("NIZEJ").getUnclippedBoundsInRoot().top.value
        open(state.copy(settings = state.settings.copy(boxes = all, fixedPages = setOf("dom"))))
        val before = top()
        rule.onNodeWithText("DUZY").performTouchInput { longClick() }
        rule.onNodeWithText("Dopasuj wysokość do treści").performClick()
        rule.waitForIdle()
        assertEquals(emptySet<String>(), ui.settings.fixedPages)
        assertTrue("$before -> ${top()}", top() < before - 300)
        rule.onNodeWithText("jeszcze", substring = true).assertDoesNotExist()
        shot("boksy-dopasowane")
    }

    /** Lector: wielkosc kafelkow osobno dla kazdego boksu. */
    @Test
    fun duzeKafelkiWJednymBoksie() {
        open(state.copy(settings = state.settings.copy(favourites = listOf(1, 2, 3, 4, 5, 6, 7, 8, 14, 15, 16, 19, 20, 21))))
        rule.onNodeWithText("ROLETY").performTouchInput { longClick() }
        rule.onNodeWithText("Duże kafelki").assertDoesNotExist()                 // nie ma tu swiatel ani wlacznikow
        rule.onNodeWithText("Zmień nazwę").performClick()
        rule.onNodeWithText("Anuluj").performClick()
        rule.onNodeWithText("ŚWIATŁO").performTouchInput { longClick() }
        shot("menu-duze-kafelki")
        rule.onNodeWithText("Duże kafelki").performClick()
        shot("boks-duze-kafelki")
        assertEquals(true, saved.named("ŚWIATŁO").big)
        assertEquals(null, saved.named("WŁĄCZNIKI").big)
        assertEquals(false, ui.settings.bigTiles)
        rule.onAllNodesWithText("jeszcze", substring = true).assertCountEquals(0)
        rule.onNodeWithText("Ogród").performClick()
        assertEquals(listOf("HOLD 15 0"), sent)
        rule.onNodeWithText("ŚWIATŁO").performTouchInput { longClick() }
        rule.onNodeWithText("Małe kafelki").performClick()
        assertEquals(false, saved.named("ŚWIATŁO").big)
    }

    @Test
    fun blokadaUkladu() {
        open(state.copy(settings = state.settings.copy(layoutLock = true)))
        rule.onNodeWithText("BRAMY").performTouchInput { longClick() }
        rule.onNodeWithText("Zmień nazwę").assertDoesNotExist()
        rule.onNodeWithText("Klimat").performTouchInput { longClick() }
        rule.onNodeWithText("Zmień ikonę").assertDoesNotExist()
    }

    /** Przyciski pokazuja to, co naprawde widac, a odznaczenie zabiera tylko ten jeden kanal. */
    @Test
    fun odznaczanieZEkranuGlownego() {
        var ui by mutableStateOf(set { copy(favourites = emptyList()) })
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live, Tab.PANEL, Page.CHANNELS) }
        fun visible() = ui.channels.map { it.id }.filter { channelOnHome(ui, it) }
        val auto = visible()
        assertEquals(true, 1 in auto && auto.size > 3)
        rule.onNode(hasSetTextAction()).performTextInput("Brama wjazdowa")
        rule.onNodeWithText("Ekran główny").performClick()
        assertEquals(auto - 1, visible())
        for (id in visible()) ui = ui.copy(settings = ui.settings.flipChannelHome(ui, id, ""))
        assertEquals(emptyList<Int>(), visible())                                 // odznaczenie ostatniego nie przywraca wszystkich
        assertEquals(emptyList<Int>(), boxesOf(ui, pagesOf(ui).first { it.main }).flatMap { it.items }.filter { it.kind == ItemKind.CHANNEL }.map { it.id })
        rule.onNodeWithContentDescription("wyczyść").performClick()
        rule.onNodeWithText("Wybieraj automatycznie").performClick()
        assertEquals(auto, visible())
    }

    @Test
    fun ekranGlownyZUstawienKanalow() {
        val own = Settings(boxes = listOf(HomeBox(1, "BRAMY", 0, 0, 2, 3)))
        val item = BoxItem(ItemKind.CHANNEL, 2)
        val on = own.flipHome(item, "BRAMY")
        assertEquals(listOf(item), on.boxes!!.single().items)
        assertEquals(own, on.flipHome(item, "BRAMY"))
        assertEquals(listOf(2), Settings().flipHome(item, "BRAMY").favourites)
    }

    @Test
    fun lewyPasek() {
        open(more.copy(settings = state.settings.copy(byLocation = true, logoSeen = false)))
        shot("pasek-1")
        rule.onAllNodesWithText("19,6°").assertCountEquals(1)                    // tylko termostat: na pasku nie ma odczytow
        rule.onNodeWithText("Ustawienia są pod logo").performClick()
        rule.onNodeWithText("Ustawienia są pod logo").assertDoesNotExist()
        val side = { n: String -> rule.onAllNodesWithText(n).onFirst() }
        side("Kuchnia").performTouchInput { longClick() }
        shot("pasek-2")
        rule.onNodeWithText("Zmień ikonę").performClick()
        shot("pasek-3")
        rule.onNodeWithContentDescription("ikona mug").performClick()
        assertEquals(mapOf("r2" to "mug"), ui.settings.sideIcons)
        side("Kuchnia").performTouchInput { longClick() }
        rule.onNodeWithText("Zmień kolejność").performClick()
        side("Kuchnia").performTouchInput { down(center); repeat(11) { moveBy(Offset(0f, -17f)) } }
        shot("pasek-4")
        rule.onRoot().performTouchInput { up() }
        assertEquals(true, ui.settings.sideOrder.indexOf("r2") < ui.settings.sideOrder.indexOf("r1"))
        rule.onNodeWithText("Gotowe").performClick()
        shot("pasek-5")
        rule.onNodeWithText("Dom").performClick()                                // przypiety
        rule.onNodeWithContentDescription("Ustawienia").performClick()
        rule.onNodeWithText("STAN PANELU").assertIsDisplayed()
        shot("pasek-6")
    }

    // ---- kamery i pompa ciepla ----
    private fun picture(top: Int, bottom: Int) = android.graphics.Bitmap.createBitmap(320, 180, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
        val p = android.graphics.Paint()
        android.graphics.Canvas(b).apply { drawColor(top); p.color = bottom; drawRect(0f, 100f, 320f, 180f, p) }
    }.asImageBitmap()

    private val withCameras = state.copy(
        settings = state.settings.copy(camHost = "192.168.1.1", camKey = "klucz", pumpHost = "192.168.1.50"),
        cameras = state.now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli().let { t ->
            CamerasState(
                listOf(Camera("a", "Podjazd", true), Camera("b", "Ogród", true), Camera("c", "Wejście", false)),
                mapOf("a" to Shot(picture(0xFF6E8CA0.toInt(), 0xFF55606A.toInt()), t), "b" to Shot(picture(0xFF8FB3C9.toInt(), 0xFF4E6B45.toInt()), t - 95_000)),
            )
        },
        pump = PumpState(
            PumpLink.OK, "F1155-16",
            mapOf(
                NibeReg.PRIORITY to 30, NibeReg.ALARM to 0, NibeReg.OUTDOOR to -24, NibeReg.ROOM to 214, NibeReg.HOT_WATER_TOP to 502, NibeReg.HOT_WATER_LOAD to 467, NibeReg.SUPPLY to 342,
                NibeReg.CALCULATED_SUPPLY to 350, NibeReg.RETURN to 291, NibeReg.DEGREE_MINUTES to -1840, NibeReg.COMPRESSOR to 480, NibeReg.HEATER to 0, NibeReg.HEAT_OFFSET to 0, NibeReg.HOT_WATER_MODE to 1, NibeReg.LUX to 0,
            ),
        ),
    )

    @Test
    fun kamery() {
        show(withCameras, Tab.CAMERAS)
        rule.waitForIdle()
        assertEquals("", filmed)
        rule.onNodeWithText("sprzed 95 s").assertIsDisplayed()
        rule.onNodeWithText("offline").assertIsDisplayed()
        shot("ekran-kamery")
        rule.onNodeWithContentDescription("Kamera Podjazd").performClick()
        rule.waitForIdle()
        assertEquals("a", filmed)
        rule.onNodeWithText("Zamknij").assertIsDisplayed()
        shot("okno-kamery")
        rule.onNodeWithText("Zamknij").performClick()
        rule.waitForIdle()
        assertEquals("", filmed)
    }

    @Test
    fun kameryNaEkranieDom() {
        val four = withCameras.cameras.let { it.copy(list = it.list + Camera("d", "Garaż od strony ogrodu", true) + Camera("e", "Taras", true)) }
        show(withCameras.copy(cameras = four))
        rule.waitForIdle()
        assertEquals("", filmed)
        rule.onNodeWithText("KAMERY").assertIsDisplayed()
        rule.onNodeWithContentDescription("Kamera Podjazd").assertIsDisplayed()
        rule.onNodeWithContentDescription("Kamera Taras").assertDoesNotExist()     // piata jest juz tylko w zakladce
        shot("panel-dom-kamery")
        rule.onNodeWithContentDescription("Kamera Podjazd").performClick()
        rule.waitForIdle()
        assertEquals("a", filmed)
        rule.onNodeWithText("Zamknij").performClick()
        rule.onNodeWithText("Wszystkie (5)").performClick()
        rule.onNodeWithContentDescription("Kamera Taras").assertExists()
    }

    /** Bez wykrytej kamery nie ma ani karty, ani bledu, ale panel dalej jej szuka. */
    @Test
    fun kameryNaEkranieDomBezPolaczenia() {
        show(withCameras.copy(cameras = CamerasState(error = "nie można połączyć z 192.168.1.10")))
        rule.waitForIdle()
        assertEquals("", filmed)
        rule.onNodeWithText("KAMERY").assertDoesNotExist()
        rule.onNodeWithText("nie można połączyć z 192.168.1.10").assertDoesNotExist()
        rule.onNodeWithContentDescription("Kamera Podjazd").assertDoesNotExist()
    }

    @Test
    fun kameryNaEkranieDomWylaczone() {
        show(withCameras.copy(settings = withCameras.settings.copy(camHome = false)))
        rule.waitForIdle()
        assertEquals(null, filmed)
        rule.onNodeWithText("KAMERY").assertDoesNotExist()
    }

    private val withWaste = LocalDate.of(2026, 12, 21).let { d ->
        fun w(name: String, note: String, vararg days: Long) = Waste(name, note, days.map(d::plusDays))
        state.copy(settings = state.settings.copy(waste = listOf(
            w("zmieszane", "1x w tyg.", 3, 10, 17, 24), w("biodegrad.", "1x w tyg.", 3, 10, 17), w("szkło", "1 raz w m-cu", 9), w("metale i tworzywa. szt", "co drugi tydz.", 3, 17),
            w("zbiórki", "wielkogabaryty", 20), w("papier", "zabudowa wielorodzinna", 1).copy(on = false), w("papier", "zabudowa jednorodzinna", 11),
        )))
    }

    @Test
    fun wywozSmieci() {
        show(withWaste)
        rule.onNodeWithText("NAJBLIŻSZY WYWÓZ").assertIsDisplayed()
        rule.onNodeWithText("za 3 dni").assertIsDisplayed()
        rule.onNodeWithText("Metale i tworzywa").assertIsDisplayed()
        shot("panel-dom-smieci")
        rule.onNodeWithText("NAJBLIŻSZY WYWÓZ").performClick()
        rule.onNodeWithText("NASTĘPNE").assertIsDisplayed()
        shot("ekran-smieci")
    }

    @Test
    fun wywozSmieciUstawienia() {
        var ui by mutableStateOf(withWaste)
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live, Tab.PANEL, Page.WASTE) }
        shot("panel-smieci")
        rule.onNodeWithText("Wczytaj nowy harmonogram PDF").performClick()
        assertEquals(listOf("harmonogram"), sent)
        rule.onNodeWithContentDescription("Szkło").performScrollTo().performClick()
        assertEquals(false, ui.settings.waste[2].on)
        rule.onNodeWithText("Usuń harmonogram").performScrollTo().performClick()
        assertEquals(emptyList<Waste>(), ui.settings.waste)
        rule.onNodeWithText("Śmieci").assertDoesNotExist()
    }

    @Test
    fun harmonogramSieSkonczyl() {
        show(withWaste.copy(now = withWaste.now.plusDays(60)))
        rule.onNodeWithText("Harmonogram się skończył", substring = true).assertIsDisplayed()
    }

    private val withBills = LocalDate.of(2026, 12, 21).let { d ->
        withWaste.copy(settings = withWaste.settings.copy(bills = listOf(
            Bill(1, "Prąd", 24360, d.plusDays(2), 2), Bill(2, "Internet", 7900, d.plusDays(9), 1, paid = listOf(Paid(d.minusDays(21), d.minusDays(22), 7900))),
            Bill(3, "Woda", null, d.minusDays(3), 3), Bill(4, "Ubezpieczenie domu", 123450, d.plusDays(40), 12),
        )))
    }

    @Test
    fun oplaty() {
        var ui by mutableStateOf(withBills)
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live) }
        shot("panel-dom-oplaty")
        rule.onNodeWithText("3 dni po terminie").assertIsDisplayed()
        rule.onNodeWithText("Woda").performClick()
        rule.onNodeWithText("DO ZAPŁATY").assertIsDisplayed()
        shot("ekran-oplaty")
        rule.onNodeWithText("Bez wpisanej kwoty: 1").assertExists()
        rule.onAllNodesWithText("Zapłacone")[0].performClick()
        assertEquals(LocalDate.of(2027, 3, 18), ui.settings.bills[2].due)
        rule.onAllNodesWithText("Cofnij")[0].performScrollTo().performClick()
        assertEquals(LocalDate.of(2026, 12, 18), ui.settings.bills[2].due)
        rule.onNodeWithContentDescription("23 grudnia").performScrollTo().performClick()
        rule.onNodeWithText("środa, 23 grudnia").assertExists()
        // zmiana i usuniecie
        rule.onAllNodesWithText("Internet")[0].performScrollTo().performClick()
        shot("panel-oplaty-rachunek")
        rule.onNodeWithText("79,00").performTextReplacement("abc")
        rule.onNodeWithText("Zapisz").performScrollTo().performClick()
        rule.onNodeWithText("Wpisz kwotę", substring = true).assertExists()
        rule.onNodeWithText("abc").performTextReplacement("89,5")
        rule.onNodeWithText("Zapisz").performScrollTo().performClick()
        assertEquals(8950L, ui.settings.bills[1].cents)
        rule.onAllNodesWithText("Internet")[0].performScrollTo().performClick()
        rule.onNodeWithText("Usuń").performScrollTo().performClick()
        rule.onAllNodesWithText("Usuń").onLast().performClick()
        assertEquals(listOf(1L, 3L, 4L), ui.settings.bills.map { it.id })
    }

    @Test
    fun oplatyDodawanie() {
        var ui by mutableStateOf(state)
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live) }
        rule.onNodeWithText("OPŁATA ·", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Opłaty").performClick()
        rule.onNodeWithText("Dodaj rachunek").performClick()
        rule.onNodeWithText("Zapisz").performScrollTo().performClick()
        rule.onNodeWithText("Wpisz nazwę.").assertExists()
        rule.onNodeWithText("Nazwa, np. Prąd").performTextInput("Gaz")
        rule.onNodeWithText("co kwartał").performClick()
        rule.onNodeWithContentDescription("Następny miesiąc").performClick()
        rule.onNodeWithContentDescription("15 stycznia").performScrollTo().performClick()
        rule.onNodeWithText("Zapisz").performScrollTo().performClick()
        val b = ui.settings.bills.single()
        assertEquals(listOf("Gaz", null, LocalDate.of(2027, 1, 15), 3, 15), listOf(b.name, b.cents, b.due, b.every, b.day))
    }

    @Test
    @Config(qualifiers = "w914dp-h411dp-land-420dpi")
    fun oplatyTelefon() { show(withBills); rule.onNodeWithText("Opłaty").performScrollTo().performClick(); rule.onNodeWithText("DO ZAPŁATY").assertIsDisplayed() }

    @Test
    fun przeglady() {
        val d = LocalDate.of(2026, 12, 21)
        var ui by mutableStateOf(withBills.copy(settings = withBills.settings.copy(checks = listOf(
            Bill(1, "Przegląd auta", 14900, d.plusDays(12), 12), Bill(2, "Ubezpieczenie auta", 98000, d.plusDays(25), 12), Bill(3, "Przegląd pompy ciepła", null, d.plusDays(140), 12),
            Bill(4, "Kominiarz", null, d.plusDays(250), 12, paid = listOf(Paid(d.minusDays(115), d.minusDays(116), 20000))),
        ))))
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live) }
        shot("panel-dom-przeglady")
        rule.onNodeWithText("za 12 dni").performClick()
        shot("ekran-przeglady")
        // przeglad zrobiony wczesniej: rok liczy sie od dzis albo od starego terminu
        rule.onAllNodesWithText("Zrobione")[0].performClick()
        shot("panel-przeglady-termin")
        rule.onNodeWithText("Od poprzedniego terminu: 2 stycznia 2028").assertIsDisplayed()
        rule.onNodeWithText("Od dziś: 21 grudnia 2027").performClick()
        assertEquals(d.plusYears(1), ui.settings.checks[0].due)
        rule.onNodeWithText("Od dziś", substring = true).assertDoesNotExist()
        rule.onAllNodesWithText("Cofnij")[0].performScrollTo().performClick()
        assertEquals(d.plusDays(12), ui.settings.checks[0].due)
        // gotowe nazwy
        rule.onNodeWithText("Dodaj termin").performScrollTo().performClick()
        shot("panel-przeglady-nowy")
        rule.onNodeWithText("Kominiarz").performClick()
        rule.onNodeWithText("Zapisz").performScrollTo().performClick()
        assertEquals("Kominiarz" to 12, ui.settings.checks.last().let { it.name to it.every })
        assertEquals(4, ui.settings.bills.size)
    }

    @Test
    fun przegladyUstawienia() {
        show(withBills.copy(canNotify = false), Tab.PANEL, Page.CHECKS)
        shot("panel-przeglady-ustawienia")
        rule.onNodeWithText("Włącz").performScrollTo().performClick()
        rule.onNodeWithText("Zapisz").performScrollTo().performClick()
        rule.onNodeWithText("Wczytaj").performScrollTo().performClick()
        assertEquals(listOf("zgoda", "kopia"), sent)                              // najpierw pytanie
        rule.onAllNodesWithText("Wczytaj").onLast().performClick()
        assertEquals("wczytaj", sent.last())
    }

    /** Ruch: kamera z ekranu Dom na caly ekran na 15 s, kamera tylko z zakladki bez powiekszenia. */
    @Test
    fun ruchPrzedKamera() {
        val many = withCameras.cameras.let { it.copy(list = it.list + Camera("d", "Garaż", true) + Camera("e", "Taras", true)) }
        var ui by mutableStateOf(withCameras.copy(cameras = many))
        rule.setContent { PanelScreen(ui, actions) }
        fun move(id: String) {
            ui = ui.copy(motion = MotionState(ui.motion.seq + 1, id, System.currentTimeMillis()))
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()   // od razu, a nie w nastepnej klatce
            rule.mainClock.advanceTimeBy(200)
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        move("e")                                                                 // piata kamera: nie ma jej na ekranie Dom
        rule.onNodeWithText("Wykryto ruch").assertDoesNotExist()
        move("a")
        rule.onNodeWithContentDescription("Ruch: Podjazd").assertIsDisplayed()
        assertEquals("a", filmed)
        shot("panel-ruch")
        rule.mainClock.advanceTimeBy(10_000)
        move("a")                                                                 // nowy ruch liczy 15 s od poczatku
        rule.mainClock.advanceTimeBy(10_000)
        rule.onNodeWithText("Wykryto ruch").assertExists()
        rule.mainClock.advanceTimeBy(6_000)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(200)
        rule.onNodeWithText("Wykryto ruch").assertDoesNotExist()
        assertEquals("", filmed)
        move("b")
        rule.onNodeWithContentDescription("Ruch: Ogród").performClick()            // recznie zamknieta nie wraca od razu
        rule.mainClock.advanceTimeBy(200)
        move("b")
        rule.onNodeWithText("Wykryto ruch").assertDoesNotExist()
        move("a")
        rule.onNodeWithText("Wykryto ruch").assertExists()
    }

    @Test
    fun ruchNiePrzeszkadza() {
        var ui by mutableStateOf(withCameras.copy(motion = MotionState(3, "a", System.currentTimeMillis() - 60_000)))
        rule.setContent { PanelScreen(ui, actions, Tab.PANEL, Page.CAMERAS) }
        rule.onNodeWithText("Wykryto ruch").assertDoesNotExist()                 // dawny ruch
        ui = ui.copy(motion = MotionState(4, "a", System.currentTimeMillis(), "Nasłuch ruchu działa.", true))
        rule.waitForIdle()
        rule.onNodeWithText("Wykryto ruch").assertDoesNotExist()                 // otwarte ustawienia
        rule.onNodeWithText("Nasłuch ruchu działa.").performScrollTo().assertIsDisplayed()
        shot("panel-kamery-ruch")
    }

    /** Dwie kamery: pol szerokosci, a obok staje boks, ktory sie tam miesci. */
    @Test
    fun kamerySzerokosc() {
        val two = withWaste.copy(cameras = withCameras.cameras.let { it.copy(list = it.list.take(2)) }, settings = withWaste.settings.copy(camHost = "192.168.1.1", camKey = "klucz"))
        var ui by mutableStateOf(two)
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live) }
        shot("panel-dom-kamery-dwie")
        val at = { text: String -> rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot }
        assertEquals(at("KAMERY").top, at("TERMOSTATY").top, 2f)
        assertTrue(at("BRAMY").top > at("KAMERY").top + 100)
        // zamiana miejsc i kamera zabrana z ekranu Dom: boks wezszy o jej miejsce
        val left = { name: String -> rule.onNodeWithContentDescription("Kamera $name").fetchSemanticsNode().boundsInRoot.left }
        assertTrue(left("Podjazd") < left("Ogród"))
        rule.onNodeWithText("KAMERY").performTouchInput { longClick() }
        rule.onNodeWithText("Wybór i kolejność kamer").performClick()
        shot("panel-kamery-kolejnosc")
        rule.onNodeWithContentDescription("dalej: Podjazd").performClick()
        assertEquals(listOf("b", "a"), ui.settings.camOrder)
        assertTrue(left("Ogród") < left("Podjazd"))
        rule.onNodeWithContentDescription("zabierz z Dom: Podjazd").performClick()
        rule.onNodeWithText("tylko w zakładce Kamery").assertIsDisplayed()
        rule.onNodeWithContentDescription("zabierz z Dom: Ogród").assertIsNotEnabled()
        rule.onNodeWithText("Gotowe").performClick()
        rule.onNodeWithContentDescription("Kamera Podjazd").assertDoesNotExist()
        assertEquals(listOf("b"), io.github.lector81.suplus.ui.homeCameras(ui).map { it.id })   // tylko ta powiekszy sie przy ruchu
        rule.onNodeWithText("Wszystkie (2)").assertIsDisplayed()
        // usuniecie boksu wylacza kamery na ekranie Dom i nie rusza ukladu
        rule.onNodeWithText("KAMERY").performTouchInput { longClick() }
        rule.onNodeWithText("Kanały i kolejność").assertDoesNotExist()
        rule.onNodeWithText("Usuń boks").performClick()
        rule.onNodeWithText("Usuń").performClick()
        assertEquals(false to null, ui.settings.camHome to ui.settings.boxes)
        rule.onNodeWithText("KAMERY").assertDoesNotExist()
        assertEquals(at("BRAMY").top, at("TERMOSTATY").top, 2f)
    }

    @Test
    fun terminyNadKamerami() {
        show(withCameras.copy(settings = withCameras.settings.copy(waste = withWaste.settings.waste)))
        val top = { text: String -> rule.onNodeWithText(text).fetchSemanticsNode().boundsInRoot.top }
        assertTrue(top("NAJBLIŻSZY WYWÓZ") < top("KAMERY"))
    }

    /** Odlegly przeglad nie zajmuje miejsca na ekranie Dom. */
    @Test
    fun przegladyDaleko() {
        show(state.copy(settings = state.settings.copy(checks = listOf(Bill(1, "Kominiarz", null, LocalDate.of(2027, 3, 1), 12)))))
        rule.onNodeWithText("Kominiarz").assertDoesNotExist()
    }

    @Test
    fun oplatyUstawienia() {
        var ui by mutableStateOf(withBills)
        val live = object : Actions by actions { override fun change(f: (Settings) -> Settings) { ui = ui.copy(settings = f(ui.settings)) } }
        rule.setContent { PanelScreen(ui, live, Tab.PANEL, Page.BILLS) }
        shot("panel-oplaty-ustawienia")
        rule.onNodeWithText("7").performClick()
        assertEquals(7, ui.settings.billsBefore)
        rule.onNodeWithContentDescription("Zakładka Opłaty").performClick()
        rule.onNodeWithText("Kafelek na ekranie Dom").assertDoesNotExist()
        assertEquals(4, ui.settings.bills.size)
    }

    @Test
    fun kameryPrzygaszone() {
        var ui by mutableStateOf(withCameras.copy(asleep = true))
        rule.setContent { PanelScreen(ui, actions, Tab.CAMERAS) }
        rule.waitForIdle()
        assertEquals("", filmed)                                                  // domyslnie takze przygaszony ekran jest na zywo
        ui = ui.copy(settings = ui.settings.copy(camDim = false))
        rule.waitForIdle()
        assertEquals(null, filmed)
    }

    @Test
    fun obcyCertyfikatKonsoli() {
        show(withCameras.copy(cameras = CamerasState(error = "Certyfikat konsoli zmienił się.", changed = true)), Tab.CAMERAS)
        rule.onNodeWithText("Zaufaj nowemu certyfikatowi").performClick()
        assertEquals(listOf("konsola"), sent)
    }

    @Test
    fun pompaCiepla() {
        show(withCameras, Tab.PUMP)
        rule.onNodeWithText("Ogrzewa dom").assertIsDisplayed()
        rule.onNodeWithText("34,2°").assertIsDisplayed()
        shot("ekran-pompa")
        rule.onNodeWithText("+").performClick()
        rule.onNodeWithText("+").performClick()
        assertEquals(emptyList<String>(), sent)                                 // samo klikanie niczego nie wysyla
        rule.onNodeWithText("Ustaw +2").performClick()
        rule.onNodeWithText("Jednorazowo").performScrollTo().performClick()
        rule.onNodeWithText("Normalny").performClick()                           // juz ustawiony
        assertEquals(listOf("pompa HEAT_OFFSET 2", "pompa LUX 4"), sent)
    }

    @Test
    fun pompaMilczy() {
        show(withCameras.copy(pump = withCameras.pump.copy(link = PumpLink.SILENT, error = "Bramka albo pompa nie odpowiada.")), Tab.PUMP)
        rule.onNodeWithText("Brak odpowiedzi").assertIsDisplayed()
        rule.onNodeWithText("34,2°").assertDoesNotExist()                        // starych temperatur nie pokazujemy jako obecnych
        rule.onNodeWithText("Jednorazowo").performScrollTo().performClick()
        assertEquals(emptyList<String>(), sent)
    }

    @Test
    fun bezIntegracji() {
        show()
        rule.onNodeWithText("Kamery").assertDoesNotExist()
        rule.onNodeWithText("Pompa ciepła").assertDoesNotExist()
    }

    @Test
    fun ustawieniaIntegracji() {
        val ui = live(state, Tab.PANEL, Page.CAMERAS)
        shot("panel-kamery")
        rule.onNodeWithText("Zapisz").performClick()
        rule.onNodeWithText("Wpisz adres konsoli, np. 192.168.1.1.").assertIsDisplayed()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("192.168.1.1")
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("klucz")
        rule.onNodeWithText("Zapisz").performClick()
        assertEquals("192.168.1.1" to "klucz", ui().settings.let { it.camHost to it.camKey })
        rule.onNodeWithText("Pompa NIBE").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("192.168.1.50")
        rule.onNodeWithText("Zapisz").performClick()
        assertEquals("192.168.1.50", ui().settings.pumpHost)
        shot("panel-pompa")
    }

    // ---- telefon w pionie ----
    private val onPhone get() = withBills.copy(
        settings = withBills.settings.copy(camHost = "192.168.1.1", camKey = "klucz", logoSeen = true, fixedPages = setOf("dom")), cameras = withCameras.cameras.let { it.copy(list = it.list.take(2)) },
    )

    @Test
    @Config(qualifiers = "w411dp-h914dp-port-hdpi")
    fun telefonPionowo() {
        val said = ArrayList<String>()
        val told = object : Actions by live { override fun say(text: String) { said += text } }
        ui = onPhone
        rule.setContent { PanelScreen(ui, told) }
        shot("telefon-dom")
        // boksy jeden pod drugim, kazdy na ekranie w calosci
        val wide = rule.onRoot().fetchSemanticsNode().size.width
        for (x in listOf("BRAMY", "TERMOSTATY", "ROLETY")) rule.onNodeWithText(x).fetchSemanticsNode().let { assertTrue("$x ${it.positionInRoot} ${it.size}", it.positionInRoot.x < wide / 8 && it.positionInRoot.x + it.size.width <= wide) }
        rule.onNodeWithText("BRAMY").performScrollTo().performTouchInput { longClick() }
        rule.onNodeWithText("Zmień wielkość i miejsce").performClick()
        assertEquals(listOf("Żeby zmienić układ boksów, obróć telefon poziomo."), said)
        rule.onNodeWithText("Bramy").assertIsDisplayed()                         // nadal zwykly ekran z paskiem
        rule.onNodeWithText("Opłaty").performScrollTo().performClick()
        rule.onNodeWithText("DO ZAPŁATY").assertIsDisplayed()
        rule.onNodeWithText("Opłaty").assertIsDisplayed()
        shot("telefon-oplaty")
        rule.onNodeWithContentDescription("Ustawienia").performClick()
        rule.onNodeWithText("Integracje").performClick()
        shot("telefon-ustawienia")
    }

    /** Obrot telefonu nie zamyka otwartego formularza. */
    @Test
    fun obrotZostawiaFormularz() {
        var tall by mutableStateOf(false)
        ui = onPhone
        rule.setContent { androidx.compose.foundation.layout.Box(if (tall) androidx.compose.ui.Modifier.requiredSize(400.dp, 780.dp) else androidx.compose.ui.Modifier.requiredSize(900.dp, 400.dp)) { PanelScreen(ui, live, Tab.BILLS) } }
        rule.onNodeWithText("Prąd").performClick()
        rule.onNodeWithText("RACHUNEK").assertExists()
        tall = true
        rule.waitForIdle()
        rule.onNodeWithText("RACHUNEK").assertExists()
        rule.onNodeWithText("Przeglądy").assertExists()
    }

    // ---- wspolne dane ----
    @Test
    fun wspolneDane() {
        ui = state
        rule.setContent { PanelScreen(ui, actions, Tab.PANEL, Page.SYNC) }
        rule.onNodeWithText("Pokaż kod").performClick()
        rule.onNodeWithText("Wpisz kod").performClick()
        assertEquals(listOf("polacz true", "polacz false"), sent)
        shot("wspolne-start")
        ui = ui.copy(share = ShareState.Sending("003330042", pair = true))
        rule.onNodeWithText("Połącz urządzenia").assertExists()
        shot("wspolne-kod")
        ui = ui.copy(share = ShareState.Entering(pair = true))
        rule.onNodeWithText("Połącz").assertExists()
        val at = ui.now.minusMinutes(1).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        ui = ui.copy(share = ShareState.Off, sync = SyncState(on = true, peers = listOf(Peer("a", "Tablet w salonie", "192.168.1.20", at), Peer("b", "Telefon", "192.168.1.21", at - 86_400_000))))
        rule.onNodeWithText("Ostatnio uzgodniono dziś o 18:41").assertExists()
        rule.onNodeWithText("Ostatnio uzgodniono 20 grudnia o 18:41").assertExists()
        shot("wspolne-lista")
        sent.clear()
        rule.onNodeWithText("Uzgodnij").performClick()
        rule.onNodeWithText("Rozłącz").performScrollTo().performClick()
        assertEquals(listOf("uzgodnij"), sent)                                   // rozlaczenie pyta
        rule.onAllNodesWithText("Rozłącz")[1].performClick()
        assertEquals(listOf("uzgodnij", "rozlacz"), sent)
    }

    @Test
    @Config(qualifiers = "w411dp-h914dp-port-hdpi")
    fun wspolneDanePionowo() {
        ui = onPhone.copy(sync = SyncState(on = true, peers = listOf(Peer("a", "Tablet w salonie", "192.168.1.20", 0))))
        rule.setContent { PanelScreen(ui, actions, Tab.PANEL, Page.SYNC) }
        rule.onNodeWithText("Jeszcze nie uzgodniono").assertExists()
        shot("wspolne-telefon")
    }

    @Test
    @Config(qualifiers = "w411dp-h914dp-port-hdpi")
    fun polozenieEkranu() {
        ui = onPhone.copy(canTurn = true)
        rule.setContent { PanelScreen(ui, live, Tab.PANEL, Page.DISPLAY) }
        shot("telefon-polozenie")
        rule.onNodeWithText("Zawsze pionowo").performClick()
        assertEquals(1, ui.settings.turn)
        ui = ui.copy(canTurn = false)
        rule.onNodeWithText("Zawsze pionowo").assertDoesNotExist()                // tablet zostaje poziomo
        // manifest nie moze narzucac polozenia: przez to uklad pionowy nie pokazywal sie na telefonie
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val info = app.packageManager.getActivityInfo(android.content.ComponentName(app, MainActivity::class.java), 0)
        assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, info.screenOrientation)
        assertEquals(listOf(1, 1, 6, 6, null, null, null), listOf(5, 350, 90, 270, 45, 180, -1).map(::tilt))
        assertEquals(listOf(10, 12, 6, 6), listOf(orientation(true, 0), orientation(true, 1), orientation(true, 2), orientation(false, 1)))
        SettingsStore(app, "obrot").update { it.copy(turn = 1) }
        assertEquals(1, SettingsStore(app, "obrot").value.turn)
    }

    // ---- prognoza godzinowa ----
    private val hourly = LocalDate.of(2026, 12, 21).let { d0 ->
        val codes = listOf(3, 61, 2, 73, 0, 45, 80)
        forecast.copy(
            days = codes.mapIndexed { i, c -> Day(d0.plusDays(i.toLong()), c, 6.0 - i, 1.0 - i, java.time.LocalTime.of(7, 58 + i % 2), java.time.LocalTime.of(15, 41 + i)) },
            hours = (0 until 7 * 24).map { n ->
                val at = d0.atStartOfDay().plusHours(n.toLong())
                Hour(at, if (n % 5 == 0) 3 else codes[n / 24], 3.5 - n / 24 + kotlin.math.sin((at.hour - 8) / 3.8) * 3, at.hour in 8..15, (n * 7) % 100, if (n / 24 == 1) 0.2 else 0.0, 8.0 + n % 13)
            },
        )
    }

    @Test
    fun prognozaGodzinowa() {
        ui = set { copy(outdoor = 0) }.copy(weather = hourly)
        rule.setContent { PanelScreen(ui, live) }
        rule.onNodeWithText("15:41", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Pochmurno", useUnmergedTree = true).assertIsDisplayed()
        shot("slonce")
        rule.onNodeWithText("Poznań").performClick()
        rule.onNodeWithText("Teraz").assertIsDisplayed()                         // 18:42, wiec pierwsza jest 18
        rule.onNodeWithText("17:00").assertDoesNotExist()
        rule.onNodeWithText("23:00").assertIsDisplayed()
        rule.onNodeWithText("wtorek").performClick()
        rule.onNodeWithText("wtorek, 22 grudnia · opady 4,8 mm").assertIsDisplayed()
        for (h in 0..23) rule.onNodeWithText("$h:00").assertIsDisplayed()
        rule.onNodeWithText("dzień 7 h 43 min").assertIsDisplayed()
        rule.onNodeWithText("15:42").assertIsDisplayed()
        shot("prognoza-godzinowa")
        ui = ui.copy(weather = null)
        rule.onNodeWithText("Prognoza jeszcze się nie pobrała", substring = true).assertIsDisplayed()
        rule.onNodeWithContentDescription("Zamknij").performClick()
        rule.onNodeWithText("Prognoza jeszcze się nie pobrała", substring = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w914dp-h411dp-land-hdpi")
    fun prognozaNaTelefoniePoziomo() {
        ui = set { copy(outdoor = 0) }.copy(weather = hourly)
        rule.setContent { PanelScreen(ui, live) }
        rule.onNodeWithText("Poznań").performClick()
        rule.onNodeWithText("wtorek").performClick()
        shot("prognoza-telefon-poziomo")
        for (h in listOf(0, 11, 12, 23)) rule.onNodeWithText("$h:00").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h914dp-port-hdpi")
    fun prognozaNaTelefonie() {
        ui = onPhone.copy(weather = hourly)
        rule.setContent { PanelScreen(ui, live) }
        rule.onNodeWithText("15:41", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Pochmurno", useUnmergedTree = true).assertIsNotDisplayed()
        shot("slonce-telefon")
        rule.onNodeWithText("Poznań").performClick()
        rule.onNodeWithText("wt").performClick()
        for (h in 0..23) rule.onNodeWithText("$h:00").assertIsDisplayed()
        shot("prognoza-telefon")
    }

    @Test
    fun godzinyZSerwisu() {
        val w = parseWeather("""{"current":{"temperature_2m":7.3,"weather_code":3,"is_day":1},"hourly":{"time":["2026-12-27T00:00","2026-12-27T01:00","2026-12-27T02:00"],"temperature_2m":[1.5,null,2],"weather_code":[61,3,0],"is_day":[0,0,1],"precipitation_probability":[80,1,null],"precipitation":[0.4,0,0],"wind_speed_10m":[12.3,1,5]}}""")
        assertEquals(listOf(Hour(LocalDateTime.of(2026, 12, 27, 0, 0), 61, 1.5, false, 80, 0.4, 12.3), Hour(LocalDateTime.of(2026, 12, 27, 2, 0), 0, 2.0, true, null, 0.0, 5.0)), w.hours)
    }

    @Test
    fun slonceGdyCiasno() {
        show(set { copy(city = "Grodzisk Wielkopolski") }.copy(weather = hourly, update = UpdateState.Available("9.9.9")))
        rule.onNodeWithText("Pochmurno", useUnmergedTree = true).assertIsNotDisplayed()
        rule.onNodeWithText("Grodzisk\nWielkopolski").assertIsDisplayed()
        shot("slonce-ciasno")
    }

    @Test
    fun slonceZSerwisu() {
        val w = parseWeather("""{"current":{"temperature_2m":7.3,"weather_code":3},"daily":{"time":["2026-12-27","2026-12-28"],"weather_code":[3,61],"temperature_2m_max":[8,6],"temperature_2m_min":[4,1],"sunrise":["2026-12-27T08:00",null],"sunset":["2026-12-27T15:45",null]}}""")
        assertEquals(listOf(java.time.LocalTime.of(8, 0) to java.time.LocalTime.of(15, 45), null to null), w.days.map { it.rise to it.set })
    }
}
