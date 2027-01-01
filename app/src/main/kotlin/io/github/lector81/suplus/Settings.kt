package io.github.lector81.suplus

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import io.github.lector81.suplus.core.Bill
import io.github.lector81.suplus.core.Waste
import io.github.lector81.suplus.core.DoorSensors
import io.github.lector81.suplus.core.Measure
import io.github.lector81.suplus.core.readMeasures
import io.github.lector81.suplus.core.BoxItem
import io.github.lector81.suplus.core.Boxes
import io.github.lector81.suplus.core.Ask
import io.github.lector81.suplus.core.Asks
import io.github.lector81.suplus.core.ChannelView
import io.github.lector81.suplus.core.HomeBox
import io.github.lector81.suplus.core.ItemKind
import io.github.lector81.suplus.core.GateLook
import io.github.lector81.suplus.core.DEFAULT_NOTICES
import io.github.lector81.suplus.core.Limit
import io.github.lector81.suplus.core.NoticeType
import io.github.lector81.suplus.core.Period
import io.github.lector81.suplus.core.PinStore
import io.github.lector81.suplus.core.SyncLog
import io.github.lector81.suplus.core.canNotify
import io.github.lector81.suplus.core.noticeType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.security.SecureRandom

/** Wszystkie ustawienia panelu. Domyslne wartosci sa takie jak w SupLans. */
data class Settings(
    // konto SUPLA
    val server: String = "",
    val email: String = "",
    val setupDone: Boolean = false,                          // aplikacja polaczyla sie juz kiedys z SUPLA

    // urzadzenia spoza SUPLA, w sieci domowej
    val camHost: String = "",                                // konsola UniFi Protect, takze z portem
    val camKey: String = "",                                 // klucz jej lokalnego API
    val camHome: Boolean = true,                             // kamery takze na gorze ekranu glownego
    val camOrder: List<String> = emptyList(),                // kolejnosc kamer; nowe dochodza na koncu
    val camOff: Set<String> = emptySet(),                    // kamery, ktorych nie ma na ekranie Dom
    val camDim: Boolean = true,                              // na zywo takze przy przygaszonym ekranie
    val camMotion: Int = 1,                                  // ruch przed kamerami: 0 = nie, 1 = kazdy, 2 = tylko osoby, pojazdy itp.
    val camAway: Boolean = true,                             // takze przy zamknietym panelu
    val pumpHost: String = "",                               // bramka NibeGW pompy ciepla
    val waste: List<Waste> = emptyList(),                    // harmonogram wywozu smieci
    val wasteHome: Boolean = true,                           // najblizszy wywoz na ekranie glownym
    val wasteNote: String = "",                              // czego nie udalo sie odczytac z ostatniego pliku
    val bills: List<Bill> = emptyList(),                     // rachunki
    val billsTab: Boolean = true,
    val billsHome: Boolean = true,                           // najblizsza oplata na ekranie glownym
    val billsRemind: Boolean = true,
    val billsBefore: Int = 7,                                // ile dni przed terminem przypomniec
    val checks: List<Bill> = emptyList(),                    // przeglady i ubezpieczenia
    val checksTab: Boolean = true,
    val checksHome: Boolean = true,                          // kafelek, gdy termin jest blisko
    val checksRemind: Boolean = true,
    val checksBefore: Int = 21,

    // kanaly
    val favourites: List<Int> = emptyList(),                 // ekran glowny w kolejnosci
    val homePicked: Boolean = false,                         // uzytkownik wybral kanaly sam, wiec pusta lista tez jest wyborem
    val homeScenes: List<Int> = emptyList(),                 // sceny i grupy na ekranie glownym
    val homeGroups: List<Int> = emptyList(),
    val boxes: List<HomeBox>? = null,                        // wlasny uklad ekranu glownego; null = boksy ukladaja sie same
    val pages: Map<String, List<HomeBox>> = emptyMap(),      // wlasne uklady pozostalych kart; bez wpisu karta uklada sie sama
    val pickAny: Boolean = false,                            // do boksow na kartach mozna dodac takze kanaly z innych kart
    val fixedPages: Set<String> = emptySet(),                // karty, na ktorych uzytkownik sam ustawil wysokosc boksow
    val sideOrder: List<String> = emptyList(),               // kolejnosc lewego paska (bez Domu)
    val sideIcons: Map<String, String> = emptyMap(),         // wlasne ikony lewego paska
    val layoutLock: Boolean = false,                         // przytrzymanie niczego nie zmienia
    val logoSeen: Boolean = false,                           // uzytkownik wie, ze ustawienia sa pod logo
    val order: List<Int> = emptyList(),                      // kolejnosc w zakladkach; pusta lista = z serwera
    val hidden: Set<Int> = emptySet(),
    val wakeBy: Set<Int> = emptySet(),                       // czujniki, ktore rozjasniaja przygaszony ekran
    val camera: Boolean = false,                             // przygaszony ekran rozjasnia ruch przed przednia kamera
    val cameraLevel: Int = 1,                                // czulosc: 0 = mala, 1 = srednia, 2 = duza
    val hideOffline: Int = -1,                               // ukrywaj kanaly offline od tylu godzin; 0 = od razu, -1 = nigdy
    val inverted: Set<Int> = emptySet(),
    val outdoor: Int = 0,                                    // wlasny termometr zamiast temperatury z pogody
    val city: String = "",                                   // pogoda na gorze ekranu; puste = nic nie pobieraj
    val cityLat: Float = 0f,
    val cityLon: Float = 0f,
    val gateLooks: Map<Int, GateLook> = emptyMap(),          // rodzaj bramy zmieniony na panelu
    val periods: Map<Int, Period> = emptyMap(),              // licznik na kafelku pokazuje zuzycie z tego okresu zamiast stanu
    val measures: Map<Int, List<Measure>> = emptyMap(),      // zmieniona kolejnosc pomiarow na kafelku gniazdka z licznikiem
    val cloudIcons: Set<Int> = emptySet(),                   // kanaly z wlasna ikona z SUPLA Cloud
    val tileIcons: Map<Int, String> = emptyMap(),            // kanaly z ikona z bazy Suplus
    val doors: Map<Int, DoorSensors> = emptyMap(),           // furtki i drzwi: czujniki otwarcia i zamka wybrane w panelu
    val asSensor: Set<Int> = emptySet(),                     // wlaczniki, ktore tylko pokazuja stan
    val asks: Asks = Asks(),                                 // o co pytac przed wykonaniem

    // ostrzezenie o otwarciu
    val warn: Set<Int> = emptySet(),
    val warnMin: Int = 10,
    val warnSound: Int = 1,
    val warnQuiet: Boolean = false,
    val warnFrom: Int = 22 * 60,
    val warnTo: Int = 6 * 60,
    // powiadomienia
    val notifyTypes: Set<NoticeType> = DEFAULT_NOTICES,      // rodzaje kanalow, ktore powiadamiaja
    val notifyFlip: Set<Int> = emptySet(),                   // kanaly z odwrotnym ustawieniem niz ich rodzaj
    val noticeRead: Int = 0,                                 // czytanie na glos: 0 = nie, 1 = tylko alarmy, 2 = wszystkie
    val voiceAnswer: Boolean = false,                        // odpowiedz glosem po poleceniu
    val limits: Map<Int, Limit> = emptyMap(),
    val noticePopup: Boolean = true,
    val noticeSound: Int = 3,                                // numer z Signals.NOTICE, -1 = bez dzwieku
    val noticeBattery: Boolean = true,
    val noticeOffline: Boolean = false,
    val noticesSeen: Long = 0,                               // powiadomienia do tej chwili sa przeczytane
    val noticesCleared: Long = 0,                            // lista pod dzwonkiem pokazuje tylko pozniejsze; historia zostaje
    val soundOn: Boolean = true,
    val volume: Int = 70,

    // ekran
    val systemBrightness: Boolean = true,
    val brightness: Int = 100,
    val dimSec: Int = 120,                                   // po tylu sekundach bez dotyku ekran przygasa, 0 = nigdy
    val dimLevel: Int = 10,                                  // 0 = czarny ekran
    val saver: Int = 0,                                      // wygaszacz: 0 = brak, 1 = zegar, 2 = z pogoda, 3 = z prognoza
    val homeAfter: Int = 1,                                  // po tylu minutach bez dotyku wracaj na ekran glowny, 0 = nigdy
    val keepOn: Boolean = true,
    val showBattery: Boolean = true,                         // bateria tabletu przy zegarze
    val chargeSocket: Int = 0,                               // ochrona baterii: gniazdko z ladowarka, 0 = wylaczona
    val chargeLow: Int = 40,
    val chargeHigh: Int = 80,
    val fineStep: Boolean = false,                           // termostat: przyciski zmieniaja o 0,1 zamiast 0,5 stopnia
    val fullscreen: Boolean = true,
    val turn: Int = 0,                                       // telefon: 0 = obraca sie, 1 = pionowo, 2 = poziomo
    val autostart: Boolean = false,
    val reopen: Boolean = true,                              // otworz panel po aktualizacji

    val bigTiles: Boolean = false,                           // swiatla, wlaczniki i zawory: duze kafelki
    val byLocation: Boolean = false,                         // zakladki wedlug lokalizacji z SUPLA zamiast rodzaju
    val shutterHome: Boolean = true,                         // okno takze na ekranie glownym; false = tam zostaje pasek
    val windowWeather: Boolean = true,                       // za oknem z roleta widac pogode i pore dnia
    val shutterWindow: Boolean = false,                      // rolety: false = pasek, true = okno z roleta

    val voice: Boolean = true,                               // ikona mikrofonu
    val wakeWord: Boolean = false,                           // nasluch hasla "OK Supla"
    val wakeApart: Boolean = false,                          // nasluch w osobnym procesie, bo raz zamknal aplikacje
    val wakeGain: Int = 0,                                   // wzmocnienie mikrofonu dla "OK Supla": 0 = brak, 1 = x2, 2 = x4
    val wakeNote: String = "",                               // dlaczego nasluch sie wylaczyl
    val voiceInfo: Boolean = false,                          // pokazano juz informacje o rozpoznawaniu mowy
    val checkUpdates: Boolean = true,
) {
    /** Kanaly, ktorych nie wolno ukryc, gdy sa offline: z ostrzezeniem albo powiadomieniem, w tym zalanie i zawory. */
    fun watched(channels: List<ChannelView>): Set<Int> = warn + limits.keys + channels.filter { canNotify(it.func) && notifies(it.id, it.func) }.map { it.id }
    fun notifies(id: Int, func: Int): Boolean = (noticeType(func) in notifyTypes) != (id in notifyFlip)

    /** Wlacza albo wylacza caly rodzaj; wyjatki ustawione dla pojedynczych kanalow tego rodzaju znikaja. */
    fun withType(t: NoticeType, on: Boolean, channels: List<ChannelView>): Settings = copy(
        notifyTypes = if (on) notifyTypes + t else notifyTypes - t,
        notifyFlip = notifyFlip - channels.filter { noticeType(it.func) == t }.map { it.id }.toSet(),
    )

    /** Kanaly wybrane na ekran glowny; null = wybiera je panel. */
    val homeChannels: List<Int>? get() = favourites.takeIf { homePicked || it.isNotEmpty() }

    /** Czy pozycja jest wybrana na ekran glowny. */
    fun onHome(i: BoxItem): Boolean = if (boxes != null) Boxes.has(boxes, i) else i.id in when (i.kind) {
        ItemKind.CHANNEL -> favourites
        ItemKind.SCENE -> homeScenes
        ItemKind.GROUP -> homeGroups
        ItemKind.CAMERAS -> emptyList()
    }

    /** Dodaje do ekranu glownego albo zabiera; [title] = nazwa boksu, do ktorego trafi we wlasnym ukladzie. */
    fun flipHome(i: BoxItem, title: String): Settings {
        if (boxes != null) return copy(boxes = if (onHome(i)) Boxes.take(boxes, i) else Boxes.give(boxes, i, title))
        fun flip(l: List<Int>) = if (i.id in l) l - i.id else l + i.id
        return when (i.kind) {
            ItemKind.CHANNEL -> copy(favourites = flip(favourites), homePicked = true)
            ItemKind.SCENE -> copy(homeScenes = flip(homeScenes))
            ItemKind.GROUP -> copy(homeGroups = flip(homeGroups))
            ItemKind.CAMERAS -> this
        }
    }

    val showsCamerasHome get() = hasCameras && camHome
    val hasCameras get() = camHost.isNotEmpty() && camKey.isNotEmpty()
    val hasPump get() = pumpHost.isNotEmpty()
    val configured get() = server.isNotEmpty() && email.isNotEmpty()
}

class SettingsStore(context: Context, file: String = "suplus") : PinStore {
    private val prefs = context.getSharedPreferences(file, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(load())
    /** Kiedy zmienily sie oplaty, przeglady i harmonogram smieci; takze bez polaczonych urzadzen. */
    @Volatile var log: SyncLog = loadLog()
        private set
    val flow: StateFlow<Settings> get() = state
    val value: Settings get() = state.value

    /** Tozsamosc aplikacji w SUPLA: losowana raz. Po jej utracie trzeba aplikacje zarejestrowac od nowa. */
    val guid: ByteArray get() = key("guid")
    val authKey: ByteArray get() = key("auth")

    /** Haslo konta jest potrzebne tylko do pierwszej rejestracji; zostaje w pamieci programu, nie jest zapisywane. */
    @Volatile var password: String = ""

    @Synchronized
    fun update(change: (Settings) -> Settings) {
        val s = change(state.value)
        val old = state.value
        if (s == old) return
        write(s, if (s.bills == old.bills && s.checks == old.checks && s.waste == old.waste && s.wasteNote == old.wasteNote) log else log.note(SyncFile.entries(s), System.currentTimeMillis()))
    }

    /** Dolacza zmiany z innego urzadzenia. true = cos sie tu zmienilo. */
    @Synchronized
    fun merge(other: SyncLog, join: Boolean = false): Boolean {
        val next = (if (join) SyncFile.join(log, other) else log).merge(other)
        if (next == log) return false
        val s = SyncFile.apply(state.value, next)
        return (s != state.value).also { write(s, next) }
    }

    /** Nowa grupa urzadzen zaczyna bez dawnych usuniec, zeby laczenie niczego nie skasowalo. */
    @Synchronized
    fun forgetGone() = write(state.value, log.withoutGone())

    private fun loadLog(): SyncLog {
        val now = SyncFile.entries(state.value)
        val text = prefs.getString("dziennik", null) ?: return SyncLog().note(now, 1)
        val old = runCatching { SyncFile.read(JSONObject(text)) }.getOrDefault(SyncLog())
        // wpis, ktorego nie udalo sie odczytac z ustawien, nie jest usunieciem: wroci z drugiego urzadzenia
        return SyncLog(old.all.filter { (k, e) -> e.value == null || k in now }).note(now, 1)
    }

    private fun write(s: Settings, next: SyncLog) {
        prefs.edit {
            if (next != log || !prefs.contains("dziennik")) putString("dziennik", SyncFile.write(next).toString())
            putString("server", s.server)
            putString("email", s.email)
            putString("camh", s.camHost)
            putString("camk", s.camKey)
            putBoolean("camd", s.camHome)
            putString("camo", s.camOrder.joinToString(","))
            putString("camx", s.camOff.joinToString(","))
            putBoolean("camp", s.camDim)
            putInt("camm", s.camMotion)
            putBoolean("cama", s.camAway)
            putString("pumph", s.pumpHost)
            putString("waste", WasteFile.write(s.waste))
            putBoolean("wasted", s.wasteHome)
            putString("wasten", s.wasteNote)
            putString("bills", BillsFile.write(s.bills))
            putBoolean("billst", s.billsTab)
            putBoolean("billsd", s.billsHome)
            putBoolean("billsr", s.billsRemind)
            putInt("billsdni", s.billsBefore)
            putString("checks", BillsFile.write(s.checks))
            putBoolean("checkst", s.checksTab)
            putBoolean("checksd", s.checksHome)
            putBoolean("checksr", s.checksRemind)
            putInt("checksdni", s.checksBefore)
            putBoolean("setup", s.setupDone)
            putString("fav", s.favourites.joinToString(","))
            putBoolean("favown", s.homePicked)
            putString("fsc", s.homeScenes.joinToString(","))
            putString("fgr", s.homeGroups.joinToString(","))
            putInt("back", s.homeAfter)
            if (s.boxes == null) remove("boxes") else putString("boxes", Boxes.write(s.boxes))
            putString("pages", Boxes.writeAll(s.pages))
            putBoolean("pany", s.pickAny)
            putString("stale", s.fixedPages.joinToString(","))
            putString("sord", s.sideOrder.joinToString(","))
            putString("sico", s.sideIcons.entries.joinToString(",") { (k, v) -> "$k=$v" })
            putBoolean("lock", s.layoutLock)
            putBoolean("logo", s.logoSeen)
            putString("order", s.order.joinToString(","))
            putString("hid", s.hidden.joinToString(","))
            putString("wakeby", s.wakeBy.joinToString(","))
            putBoolean("cam", s.camera)
            putInt("camlev", s.cameraLevel)
            putInt("hoff", s.hideOffline)
            putString("inv", s.inverted.joinToString(","))
            putInt("outd", s.outdoor)
            putString("city", s.city)
            putFloat("clat", s.cityLat)
            putFloat("clon", s.cityLon)
            putString("asks", s.asks.save())
            putString("glook", s.gateLooks.entries.joinToString(",") { "${it.key}:${it.value.name}" })
            putString("per", s.periods.entries.joinToString(",") { "${it.key}:${it.value.name}" })
            putString("pom", s.measures.entries.joinToString(",") { (k, v) -> "$k:${v.joinToString(".") { it.name }}" })
            putString("cico", s.cloudIcons.joinToString(","))
            putString("tico", s.tileIcons.entries.joinToString(",") { "${it.key}:${it.value}" })
            putString("doors", s.doors.entries.joinToString(",") { (id, d) -> "$id:${d.open}:${d.lock}" })
            putInt("wgain", s.wakeGain)
            putString("asens", s.asSensor.joinToString(","))
            putString("warn", s.warn.joinToString(","))
            putInt("wmin", s.warnMin)
            putInt("wsnd", s.warnSound)
            putBoolean("wq", s.warnQuiet)
            putInt("wqf", s.warnFrom)
            putInt("wqt", s.warnTo)
            putString("ntyp", s.notifyTypes.joinToString(",") { it.name })
            putInt("nread", s.noticeRead)
            putBoolean("vans", s.voiceAnswer)
            putString("nflip", s.notifyFlip.joinToString(","))
            putString("nlim", s.limits.entries.joinToString(";") { (id, l) -> "$id:${l.low ?: ""}:${l.high ?: ""}" })
            putBoolean("npop", s.noticePopup)
            putInt("nsnd", s.noticeSound)
            putBoolean("nbat", s.noticeBattery)
            putBoolean("noff", s.noticeOffline)
            putLong("nseen", s.noticesSeen)
            putLong("nclr", s.noticesCleared)
            putBoolean("snd", s.soundOn)
            putInt("vol", s.volume)
            putBoolean("brsys", s.systemBrightness)
            putInt("bright", s.brightness)
            putInt("dims", s.dimSec)
            putInt("diml", s.dimLevel)
            putInt("saver", s.saver)
            putBoolean("keep", s.keepOn)
            putBoolean("battery", s.showBattery)
            putInt("chid", s.chargeSocket)
            putInt("chlo", s.chargeLow)
            putInt("chhi", s.chargeHigh)
            putBoolean("fine", s.fineStep)
            putBoolean("full", s.fullscreen)
            putInt("obrot", s.turn)
            putBoolean("auto", s.autostart)
            putBoolean("openupd", s.reopen)
            putBoolean("swin", s.shutterWindow)
            putBoolean("swhome", s.shutterHome)
            putBoolean("swsky", s.windowWeather)
            putBoolean("big", s.bigTiles)
            putBoolean("byloc", s.byLocation)
            putBoolean("voice", s.voice)
            putBoolean("wake", s.wakeWord)
            putBoolean("wapart", s.wakeApart)
            putString("wnote", s.wakeNote)
            putBoolean("vinfo", s.voiceInfo)
            putBoolean("upd", s.checkUpdates)
        }
        log = next
        state.value = s
    }

    /** Usuwa wszystko lacznie z tozsamoscia w SUPLA. */
    @Synchronized
    fun erase() {
        password = ""
        prefs.edit { clear() }
        log = SyncLog()
        state.value = Settings()
    }

    /** Wspolny klucz polaczonych urzadzen; null = nie ma zadnego. */
    var syncKey: ByteArray?
        get() = prefs.getString("wklucz", null)?.let { Base64.decode(it, Base64.NO_WRAP) }
        set(v) = prefs.edit { if (v == null) remove("wklucz") else putString("wklucz", Base64.encodeToString(v, Base64.NO_WRAP)) }

    /** Polaczono, ale jeszcze nie pobrano wspolnych danych. */
    var joining: Boolean
        get() = prefs.getBoolean("wnowe", false)
        set(v) = prefs.edit { putBoolean("wnowe", v) }

    var syncPeers: String
        get() = prefs.getString("wlista", "") ?: ""
        set(v) = prefs.edit { putString("wlista", v) }

    /** Numer tego urzadzenia dla pozostalych. */
    val syncId: String get() = key("wid").joinToString("") { "%02x".format(it) }

    /** Ostatnie odczyty czujnikow (Readings.save). */
    var readings: String
        get() = prefs.getString("odczyty", "") ?: ""
        set(v) = prefs.edit { putString("odczyty", v) }

    /** Ostatnio znane stany kanalow dla powiadomien (Notices.save). */
    var noticeMemory: String
        get() = prefs.getString("nmem", "") ?: ""
        set(v) = prefs.edit { putString("nmem", v) }

    /** Alarm pompy ciepla, o ktorym panel juz powiedzial; 0 = brak. */
    var pumpAlarm: Int
        get() = prefs.getInt("palarm", 0)
        set(v) = prefs.edit { putInt("palarm", v) }

    /** Dzien, do ktorego przypomniano o oplatach (LocalDate). */
    var billsTold: String
        get() = prefs.getString("billstold", "") ?: ""
        set(v) = prefs.edit { putString("billstold", v) }

    /** Panel pytal juz o zgode na powiadomienia. */
    var askedNotify: Boolean
        get() = prefs.getBoolean("notifyq", false)
        set(v) = prefs.edit { putBoolean("notifyq", v) }

    /** Od kiedy kanaly sa offline (Offline.save). */
    var offline: String
        get() = prefs.getString("offline", "") ?: ""
        set(v) = prefs.edit { putString("offline", v) }

    /** Wyglad sprzed ostatniego wczytania (Appearance.write); pusty = nie ma do czego wrocic. */
    var previousLook: String
        get() = prefs.getString("undo", "") ?: ""
        set(v) = prefs.edit { putString("undo", v) }

    override fun get(host: String): String? = prefs.getString("pin:$host", null)
    override fun set(host: String, pin: String) = prefs.edit { putString("pin:$host", pin) }
    /** Panel ma sie otworzyc po podmianie na nowa wersje (jednorazowo). */
    fun markReopen(on: Boolean) = prefs.edit(commit = true) { putBoolean("reopen", on) }
    fun takeReopen(): Boolean = prefs.getBoolean("reopen", false).also { if (it) markReopen(false) }

    fun forgetCertificate(host: String) = prefs.edit { remove("pin:$host") }

    @Synchronized
    private fun key(name: String): ByteArray {
        prefs.getString(name, null)?.let { return Base64.decode(it, Base64.NO_WRAP) }
        val b = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit(commit = true) { putString(name, Base64.encodeToString(b, Base64.NO_WRAP)) }
        return b
    }

    private fun ids(name: String) = (prefs.getString(name, "") ?: "").split(',').mapNotNull { it.toIntOrNull() }

    private fun load(): Settings {
        val d = Settings()
        return Settings(
            server = prefs.getString("server", "") ?: "",
            email = prefs.getString("email", "") ?: "",
            camHost = prefs.getString("camh", "") ?: "",
            camKey = prefs.getString("camk", "") ?: "",
            camHome = prefs.getBoolean("camd", d.camHome),
            camOrder = (prefs.getString("camo", "") ?: "").split(',').filter { it.isNotEmpty() },
            camOff = (prefs.getString("camx", "") ?: "").split(',').filter { it.isNotEmpty() }.toSet(),
            camDim = prefs.getBoolean("camp", d.camDim),
            camMotion = prefs.getInt("camm", d.camMotion),
            camAway = prefs.getBoolean("cama", d.camAway),
            pumpHost = prefs.getString("pumph", "") ?: "",
            waste = WasteFile.read(prefs.getString("waste", "") ?: ""),
            wasteHome = prefs.getBoolean("wasted", true),
            wasteNote = prefs.getString("wasten", "") ?: "",
            bills = BillsFile.read(prefs.getString("bills", "") ?: ""),
            billsTab = prefs.getBoolean("billst", true),
            billsHome = prefs.getBoolean("billsd", true),
            billsRemind = prefs.getBoolean("billsr", true),
            billsBefore = prefs.getInt("billsdni", 7),
            checks = BillsFile.read(prefs.getString("checks", "") ?: ""),
            checksTab = prefs.getBoolean("checkst", true),
            checksHome = prefs.getBoolean("checksd", true),
            checksRemind = prefs.getBoolean("checksr", true),
            checksBefore = prefs.getInt("checksdni", 21),
            setupDone = prefs.getBoolean("setup", false),
            favourites = ids("fav"),
            homePicked = prefs.getBoolean("favown", false),
            homeScenes = ids("fsc"),
            homeGroups = ids("fgr"),
            homeAfter = prefs.getInt("back", d.homeAfter).coerceIn(0, 60),
            boxes = prefs.getString("boxes", null)?.let { Boxes.read(it) },
            pages = Boxes.readAll(prefs.getString("pages", "").orEmpty()),
            pickAny = prefs.getBoolean("pany", d.pickAny),
            fixedPages = (prefs.getString("stale", "") ?: "").split(',').filter { it.isNotEmpty() }.toSet(),
            sideOrder = (prefs.getString("sord", "") ?: "").split(',').filter { it.isNotEmpty() },
            sideIcons = (prefs.getString("sico", "") ?: "").split(',').mapNotNull { r -> r.split('=').takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap(),
            layoutLock = prefs.getBoolean("lock", false),
            logoSeen = prefs.getBoolean("logo", false),
            order = ids("order"),
            hidden = ids("hid").toSet(),
            wakeBy = ids("wakeby").toSet(),
            camera = prefs.getBoolean("cam", d.camera),
            cameraLevel = prefs.getInt("camlev", d.cameraLevel).coerceIn(0, 2),
            hideOffline = prefs.getInt("hoff", d.hideOffline).coerceIn(-1, 8760),
            inverted = ids("inv").toSet(),
            outdoor = prefs.getInt("outd", 0),
            city = prefs.getString("city", "") ?: "",
            cityLat = prefs.getFloat("clat", 0f),
            cityLon = prefs.getFloat("clon", 0f),
            gateLooks = prefs.getString("glook", "").orEmpty().split(',').mapNotNull { row ->
                val id = row.substringBefore(':').toIntOrNull() ?: return@mapNotNull null
                GateLook.entries.firstOrNull { it.name == row.substringAfter(':') }?.let { id to it }
            }.toMap(),
            asks = prefs.getString("asks", null)?.let(Asks::load)
                // do 0.5.10 byly tylko dwa przelaczniki
                ?: Asks(if (prefs.getBoolean("gconf", true)) emptySet() else setOf(Ask.GATE, Ask.LOCK), if (prefs.getBoolean("scask", true)) emptySet() else setOf(Ask.SCENE)),
            periods = prefs.getString("per", "").orEmpty().split(',').mapNotNull { row ->
                val id = row.substringBefore(':').toIntOrNull() ?: return@mapNotNull null
                Period.entries.firstOrNull { it.name == row.substringAfter(':') }?.let { id to it }
            }.toMap(),
            measures = prefs.getString("pom", "").orEmpty().split(',').mapNotNull { row ->
                val id = row.substringBefore(':').toIntOrNull() ?: return@mapNotNull null
                readMeasures(row.substringAfter(':'))?.let { id to it }
            }.toMap(),
            cloudIcons = ids("cico").toSet(),
            tileIcons = prefs.getString("tico", "").orEmpty().split(',').mapNotNull { row -> row.substringBefore(':').toIntOrNull()?.let { it to row.substringAfter(':') } }.toMap(),
            doors = prefs.getString("doors", "").orEmpty().split(',').mapNotNull { row ->
                val n = row.split(':').mapNotNull { it.toIntOrNull() }
                if (n.size != 3) null else n[0] to DoorSensors(n[1], n[2])
            }.toMap(),
            wakeGain = prefs.getInt("wgain", 0).coerceIn(0, 2),
            asSensor = ids("asens").toSet(),
            warn = ids("warn").toSet(),
            warnMin = prefs.getInt("wmin", d.warnMin).coerceIn(1, 120),
            warnSound = prefs.getInt("wsnd", d.warnSound).coerceIn(0, 2),
            warnQuiet = prefs.getBoolean("wq", d.warnQuiet),
            warnFrom = prefs.getInt("wqf", d.warnFrom),
            warnTo = prefs.getInt("wqt", d.warnTo),
            notifyTypes = prefs.getString("ntyp", null)?.split(',')?.mapNotNull { n -> NoticeType.entries.firstOrNull { it.name == n } }?.toSet() ?: d.notifyTypes,
            noticeRead = prefs.getInt("nread", d.noticeRead).coerceIn(0, 2),
            voiceAnswer = prefs.getBoolean("vans", d.voiceAnswer),
            notifyFlip = ids("nflip").toSet(),
            limits = (prefs.getString("nlim", "") ?: "").split(';').mapNotNull { row ->
                val p = row.split(':')
                val id = p[0].toIntOrNull()
                if (p.size != 3 || id == null) null else id to Limit(p[1].toIntOrNull(), p[2].toIntOrNull())
            }.toMap(),
            noticePopup = prefs.getBoolean("npop", d.noticePopup),
            noticeSound = prefs.getInt("nsnd", d.noticeSound).coerceIn(-1, 4),
            noticeBattery = prefs.getBoolean("nbat", d.noticeBattery),
            noticeOffline = prefs.getBoolean("noff", d.noticeOffline),
            noticesSeen = prefs.getLong("nseen", 0),
            noticesCleared = prefs.getLong("nclr", 0),
            soundOn = prefs.getBoolean("snd", d.soundOn),
            volume = prefs.getInt("vol", d.volume).coerceIn(0, 100),
            systemBrightness = prefs.getBoolean("brsys", d.systemBrightness),
            brightness = prefs.getInt("bright", d.brightness).coerceIn(5, 100),
            dimSec = prefs.getInt("dims", d.dimSec).coerceAtLeast(0),
            dimLevel = prefs.getInt("diml", d.dimLevel).coerceIn(0, 100),
            saver = prefs.getInt("saver", d.saver).coerceIn(0, 3),
            keepOn = prefs.getBoolean("keep", d.keepOn),
            showBattery = prefs.getBoolean("battery", true),
            chargeSocket = prefs.getInt("chid", 0),
            chargeLow = prefs.getInt("chlo", d.chargeLow).coerceIn(20, 85),
            chargeHigh = prefs.getInt("chhi", d.chargeHigh).coerceIn(30, 95),
            fineStep = prefs.getBoolean("fine", d.fineStep),
            fullscreen = prefs.getBoolean("full", d.fullscreen),
            turn = prefs.getInt("obrot", d.turn),
            autostart = prefs.getBoolean("auto", d.autostart),
            reopen = prefs.getBoolean("openupd", d.reopen),
            windowWeather = prefs.getBoolean("swsky", d.windowWeather),
            shutterHome = prefs.getBoolean("swhome", d.shutterHome),
            shutterWindow = prefs.getBoolean("swin", d.shutterWindow),
            bigTiles = prefs.getBoolean("big", d.bigTiles),
            byLocation = prefs.getBoolean("byloc", d.byLocation),
            voice = prefs.getBoolean("voice", d.voice),
            wakeWord = prefs.getBoolean("wake", d.wakeWord),
            wakeApart = prefs.getBoolean("wapart", d.wakeApart),
            wakeNote = prefs.getString("wnote", "").orEmpty(),
            voiceInfo = prefs.getBoolean("vinfo", d.voiceInfo),
            checkUpdates = prefs.getBoolean("upd", d.checkUpdates),
        )
    }
}
