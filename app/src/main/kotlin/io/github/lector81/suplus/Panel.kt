package io.github.lector81.suplus

import android.net.NetworkCapabilities
import io.github.lector81.suplus.core.readWaste
import io.github.lector81.suplus.core.mergeWaste
import io.github.lector81.suplus.core.withDoors
import io.github.lector81.suplus.core.Mic
import io.github.lector81.suplus.core.Hearing
import io.github.lector81.suplus.core.fetchShared
import io.github.lector81.suplus.core.ShareCode
import io.github.lector81.suplus.core.ShareServer
import java.io.IOException
import org.json.JSONException
import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import io.github.lector81.suplus.core.Away
import io.github.lector81.suplus.core.ChannelView
import io.github.lector81.suplus.core.Event
import io.github.lector81.suplus.core.Identity
import io.github.lector81.suplus.core.Link
import io.github.lector81.suplus.core.LinkStatus
import io.github.lector81.suplus.core.Group
import io.github.lector81.suplus.core.Notice
import io.github.lector81.suplus.core.NoticeRules
import io.github.lector81.suplus.core.Notices
import io.github.lector81.suplus.core.Op
import io.github.lector81.suplus.core.Signals
import io.github.lector81.suplus.core.alreadyText
import io.github.lector81.suplus.core.answerTo
import io.github.lector81.suplus.core.readAloud
import io.github.lector81.suplus.core.spoken
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.concurrent.Executors
import io.github.lector81.suplus.core.Scene
import io.github.lector81.suplus.core.Offline
import io.github.lector81.suplus.core.OpenWarn
import io.github.lector81.suplus.core.SuplaChannel
import io.github.lector81.suplus.core.Readings
import io.github.lector81.suplus.core.SuplaClient
import io.github.lector81.suplus.core.TlsConnector
import io.github.lector81.suplus.core.GroupView
import io.github.lector81.suplus.core.P
import io.github.lector81.suplus.core.VoiceCommand
import io.github.lector81.suplus.core.groupView
import io.github.lector81.suplus.core.offlineList
import io.github.lector81.suplus.core.offlineText
import io.github.lector81.suplus.core.VoiceParser
import io.github.lector81.suplus.core.VoiceReply
import io.github.lector81.suplus.core.WakeUp
import io.github.lector81.suplus.core.Charger
import io.github.lector81.suplus.core.CloudToken
import io.github.lector81.suplus.core.PairKeys
import io.github.lector81.suplus.core.Seal
import io.github.lector81.suplus.core.canWarn
import io.github.lector81.suplus.core.cleanHost
import io.github.lector81.suplus.core.hiddenAway
import io.github.lector81.suplus.core.inQuiet
import io.github.lector81.suplus.core.sinceText
import io.github.lector81.suplus.core.viewsOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalTime

class SuplusApp : Application() {
    lateinit var panel: Panel
        private set

    override fun onCreate() {
        super.onCreate()
        if (!isMainProcess(this)) return
        panel = Panel(this)
        Reminders.schedule(this)
    }
}

private const val MOTION_EVERY = 60_000L
private const val MOTION_KEEP = 100
private const val MOTION_FUNC = -10                         // nie ma takiej funkcji w SUPLA; ikona: oko

/** Kanal z ostrzezeniem: nazwa i "od 12 min". */
data class Warning(val name: String, val since: String)

/** Stan aplikacji poza ekranem: ustawienia, polaczenie z SUPLA, ostrzezenia, aktualizacje. Metody wolac na glownym watku. */
class Panel(private val app: Application) : SuplaClient.Listener {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val store = SettingsStore(app)
    val settings get() = store.flow
    val updater = Updater(app, store, scope)
    val weather = WeatherSource(store, scope)
    private val sound = Sound()
    val cameras = CameraSource(store, scope, ::atHome, ::moved)
    val sync = Sync(store, scope, { deviceName(app) }, { if (atHome()) localAddress(app) else null })
    private var shown = false                                // ekran panelu jest widoczny
    private var guarding = false                             // dziala usluga czuwajaca nad kamerami
    private val movedAt = HashMap<String, Long>()

    private fun listenCameras() = cameras.listen(settings.value.camMotion > 0 && (shown || guarding))

    /** Usluga ruszyla albo sie skonczyla. false = panel jest na ekranie i nie jest potrzebna. */
    fun guard(on: Boolean): Boolean {
        guarding = on && !shown
        listenCameras()
        return !shown
    }

    /** Konsola jest w sieci domowej, wiec przez sama siec komorkowa nie ma czego szukac. */
    private fun atHome(): Boolean = app.getSystemService(ConnectivityManager::class.java).let { m -> m?.getNetworkCapabilities(m.activeNetwork) }?.let { n ->
        n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || n.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) || n.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    } ?: false

    /** Ruch przed kamera: powiadomienie najwyzej raz na minute z kazdej, zeby drzewo na wietrze nie dzwonilo bez przerwy. */
    internal fun moved(c: Camera, seen: Seen) {
        val now = SystemClock.elapsedRealtime()
        if (movedAt[c.id]?.let { now - it < MOTION_EVERY } == true) return
        movedAt[c.id] = now
        val text = motionText(seen.smart)
        if (shown) announce(listOf(Notice(System.currentTimeMillis(), 0, MOTION_FUNC, c.name, text)))
        else if (Reminders.allowed(app)) MotionService.show(app, c.id, c.name, text)
    }
    val pump = PumpSource(store, scope, ::say) { announce(listOf(Notice(System.currentTimeMillis(), 0, 970, "Pompa ciepła", "Pompa zgłasza alarm nr $it.", alarm = true))) }

    private val linkState = MutableStateFlow(LinkStatus(Link.CONNECTING))
    val link: StateFlow<LinkStatus> get() = linkState
    private val raw = MutableStateFlow<List<SuplaChannel>>(emptyList())
    private val readings = Readings(Readings.load(store.readings))
    private val known = MutableStateFlow(readings.all)       // ostatnie odczyty dla czujnikow, ktore teraz milcza
    val channels: StateFlow<List<ChannelView>> = combine(raw, settings.map { Triple(it.inverted, it.asSensor, it.doors) }.distinctUntilChanged(), known) { list, (inv, sensors, doors), old ->
        viewsOf(withDoors(list, doors, inv), inv, old, sensors)
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val wakeUp = WakeUp()
    private val offline = Offline(Offline.load(store.offline))
    private val awayState = MutableStateFlow(offline.all)
    val away: StateFlow<Map<Int, Away>> get() = awayState

    /** Komunikat na dole ekranu; numer odroznia dwa takie same komunikaty. */
    private val messageState = MutableStateFlow(0 to "")
    private val sceneState = MutableStateFlow<List<Scene>>(emptyList())
    val scenes: StateFlow<List<Scene>> get() = sceneState
    private val groupState = MutableStateFlow<List<Group>>(emptyList())
    val groups: StateFlow<List<Group>> get() = groupState
    // ---- powiadomienia ----
    private val historyFile = File(app.filesDir, "powiadomienia.txt")
    private val notices = Notices(store.noticeMemory)
    private val noticeState = MutableStateFlow(runCatching { Notices.read(historyFile.readText()) }.getOrDefault(emptyList()))
    /** Historia, najnowsze pierwsze. */
    val history: StateFlow<List<Notice>> get() = noticeState
    private val popupState = MutableStateFlow<Pair<Int, Notice?>>(0 to null)
    val popup: StateFlow<Pair<Int, Notice?>> get() = popupState
    private val writer = Executors.newSingleThreadExecutor()
    private var longOpen = emptySet<Int>()

    private fun rules() = settings.value.let { s -> NoticeRules({ c -> s.notifies(c.id, c.func) }, s.noticeBattery, s.noticeOffline, s.limits) }

    private fun keep(list: List<Notice>) {
        noticeState.value = list
        writer.execute { runCatching { historyFile.writeText(Notices.write(list)) } }
    }

    /** quiet = tylko dzwonek, bo o tym zdarzeniu panel mowi juz w inny sposob. */
    private fun announce(new: List<Notice>, quiet: Boolean = false) {
        if (new.isEmpty()) return
        var motions = 0                                      // ruch nie wypycha z historii innych powiadomien
        keep((new.reversed() + noticeState.value).filter { it.func != MOTION_FUNC || ++motions <= MOTION_KEEP }.take(Notices.KEEP))
        store.noticeMemory = notices.save()
        val s = settings.value
        val t = LocalTime.now()
        val night = s.warnQuiet && inQuiet(t.hour * 60 + t.minute, s.warnFrom, s.warnTo)
        if (quiet) return readOut(new, night, if (night) 0 else Signals.millis(s.warnSound) + 200)
        val top = new.lastOrNull { it.alarm } ?: new.last()
        if (s.noticePopup) {
            popupState.value = popupState.value.first + 1 to top
            wake.value++
        }
        val loud = s.soundOn && s.noticeSound >= 0 && (!night || top.alarm)
        if (loud) sound.play(s.noticeSound, s.volume)
        readOut(new, night, if (loud) Signals.millis(s.noticeSound) + 200 else 0)
    }

    fun readNotices() = store.update { it.copy(noticesSeen = System.currentTimeMillis()) }
    fun clearNotices() = keep(emptyList())
    fun testNotice(kind: Int) { if (kind >= 0) sound.play(kind, settings.value.volume) else sound.stop() }

    val message: StateFlow<Pair<Int, String>> get() = messageState
    private val warningState = MutableStateFlow<List<Warning>>(emptyList())
    val warnings: StateFlow<List<Warning>> get() = warningState
    val connecting = MutableStateFlow(false)                 // trwa szukanie serwera
    val setupError = MutableStateFlow("")

    /** Rosnie, gdy ekran ma sie rozjasnic bez dotyku (ostrzezenie). */
    val wake = MutableStateFlow(0)

    // ---- sterowanie glosem ----
    private val voiceStateFlow = MutableStateFlow<VoiceState>(VoiceState.Off)
    val voiceState: StateFlow<VoiceState> get() = voiceStateFlow
    private val guard = Guard(app)
    private var asked: VoiceReply? = null                    // pytanie, na ktore panel teraz slucha odpowiedzi
    private val voice = Voice(
        app, guard,
        onPartial = { if (asked == null) voiceStateFlow.value = VoiceState.Listening(it); wake.value++ },
        onText = { if (asked == null) heard(it) else answered(it) },
        onError = { if (asked != null) notAnswered() else voiceStateFlow.value = VoiceState.Reply("", VoiceReply.Unknown(it)); wake.value++ },
    )

    /** Aplikacja padla zaraz po wlaczeniu nasluchu: bez tego zamykalaby sie przy kazdym otwarciu. */
    private val crashed = guard.failed() && settings.value.wakeWord
    init { if (crashed) store.update { it.copy(wakeApart = true) } }
    // na telewizorach i po awarii nasluch dziala w osobnym procesie, zeby nie zamknal panelu
    private val wakeWord: Wake = if (settings.value.wakeApart || isTelevision(app)) RemoteWake(
        app, onHeard = { called() }, onLevel = ::level,
        onError = { store.update { s -> s.copy(wakeWord = false, wakeNote = it) }; say(it) },
        onLost = { step -> store.update { s -> s.copy(wakeWord = false, wakeNote = "„OK Supla” przestało działać na tym urządzeniu" + (if (step.isEmpty()) "" else " (etap: $step)") + ", więc jest wyłączone. Ikona mikrofonu działa dalej.") }; say("„OK Supla” przestało działać. Szczegóły są w Panel → Sterowanie → Głos.") },
    ) else WakeWord(
        app.assets, guard,
        onHeard = { called() }, onLevel = ::level,
        onError = { store.update { s -> s.copy(wakeWord = false, wakeNote = it) }; say(it) },
    )
    // ---- podglad mikrofonu ----
    private val micState = MutableStateFlow(Mic())
    val mic: StateFlow<Mic> get() = micState

    /** Strona z podgladem jest otwarta. Poza nia sila dzwieku nie jest liczona. */
    fun watchMic(on: Boolean) {
        micState.value = Mic()
        wakeWord.meter = on
    }

    private fun level(db: Double) { if (wakeWord.meter && wakeWord.running) micState.value = micState.value.next(db) }

    private fun called() {
        wake.value++
        if (wakeWord.meter) micState.value = micState.value.let { it.copy(heard = it.heard + 1, heardAt = System.currentTimeMillis()) }
        listen()
    }

    /** Glos panelu. Gdy mowi, nie slucha hasla, zeby sam siebie nie wywolal. */
    val speech = Speech(app, scope) { updateWakeWord() }
    private var front = false
    val open get() = ticker?.isActive == true && stopping == null   // panel jest na ekranie; po zejsciu z niego ticker dziala jeszcze minute
    /** Ostatnie zamkniecie aplikacji, do pokazania w Stanie. */
    val lastExit: String = guard.report()
    val listeningForWakeWord get() = wakeWord.running

    /** Panel jest na wierzchu albo zaslonilo go cos innego, np. rozmowa z domofonu: wtedy od razu oddaje mikrofon. */
    fun front(on: Boolean) {
        front = on
        if (!on && voiceStateFlow.value.let { it is VoiceState.Listening || it is VoiceState.Reply && it.listening }) closeVoice()
        updateWakeWord()
        updateEye()
    }

    private val eye = Eye(app) { scope.launch { if (watching) wake.value++ } }
    private var watching = false

    /** Czujnik ruchu nadal cos widzi, wiec nie pora przygaszac. */
    val moving get() = link.value.link == Link.OK && wakeUp.moving

    /** Ekran jest przygaszony albo zaraz przygasnie: pora wypatrywac ruchu. */
    fun watch(on: Boolean) {
        watching = on
        updateEye()
    }

    fun dimmed() = eye.settle()

    /** Kamera dziala tylko wtedy, gdy jest potrzebna, a panel jest na wierzchu. */
    private fun updateEye() {
        val s = settings.value
        val allowed = app.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (front && watching && s.camera && allowed) eye.start(s.cameraLevel) else eye.stop()
    }

    /** Wlacza nasluch hasla, gdy panel jest na ekranie i mikrofon jest wolny, a w innych chwilach go wylacza. */
    private fun updateWakeWord() {
        val s = settings.value
        val allowed = app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (front && s.voice && s.wakeWord && allowed && voiceStateFlow.value == VoiceState.Off && !speech.speaking) {
            wakeWord.gain = s.wakeGain
            wakeWord.start()
        } else {
            wakeWord.stop()
            if (micState.value.hearing != Hearing.OFF) micState.value = micState.value.copy(db = -100.0, zeros = 0, hearing = Hearing.OFF)
        }
    }

    fun listen() {
        speech.stop()
        asked = null
        asking?.cancel()
        val wait = wakeWord.running && wakeWord.slow
        wakeWord.stop()
        voiceStateFlow.value = VoiceState.Listening()
        if (!wait) return voice.start()
        asking = scope.launch {
            delay(300)                                       // osobny proces musi oddac mikrofon
            if (voiceStateFlow.value is VoiceState.Listening) voice.start()
        }
    }

    // ---- odpowiedz glosem na pytanie panelu ----
    private var asking: Job? = null
    private var again = false

    /** Pokazuje pytanie, a gdy panel mowi, zadaje je tez glosem i slucha odpowiedzi. */
    private fun show(text: String, reply: VoiceReply) {
        asked = null
        asking?.cancel()
        voice.stop()
        voiceStateFlow.value = VoiceState.Reply(text, reply)
        val hear = settings.value.voiceAnswer && speech.status.value == SpeechStatus.READY && VoiceParser.byVoice(reply, channels.value, groupViews())
        answer(spoken(when (reply) {
            is VoiceReply.Confirm -> reply.question.replace("\n", ". ")
            is VoiceReply.Choose -> if (hear) "Które: " + reply.options.joinToString(", ") { it.first } + "?" else "Co masz na myśli?"
            is VoiceReply.Answer -> reply.text
            is VoiceReply.Unknown -> reply.text
            is VoiceReply.Run -> ""
        }))
        if (!hear) return
        again = false
        hearAnswer(text, reply)
    }

    private fun hearAnswer(text: String, reply: VoiceReply) {
        asking?.cancel()
        asking = scope.launch {
            while (speech.speaking) delay(100)
            delay(250)                                       // zeby panel nie uslyszal konca wlasnego pytania
            if ((voiceStateFlow.value as? VoiceState.Reply)?.reply != reply || !front) return@launch
            asked = reply
            voiceStateFlow.value = VoiceState.Reply(text, reply, listening = true)
            voice.start()
        }
    }

    private fun answered(texts: List<String>) {
        val q = asked ?: return
        val heard = (voiceStateFlow.value as? VoiceState.Reply)?.heard.orEmpty()
        wake.value++
        when (val r = VoiceParser.follow(q, texts)) {
            is VoiceReply.Run -> runVoice(r.commands, r.note)
            is VoiceReply.Answer -> if (r.text.isEmpty()) closeVoice() else show(heard, r)
            is VoiceReply.Unknown -> notAnswered()
            else -> show(heard, r)
        }
    }

    /** Jedna powtorka, potem okno czeka juz tylko na dotkniecie. */
    private fun notAnswered() {
        val q = asked ?: return
        val s = voiceStateFlow.value as? VoiceState.Reply ?: return
        asked = null
        voiceStateFlow.value = s.copy(listening = false)
        if (again) return
        again = true
        answer(if (q is VoiceReply.Confirm) "Nie rozumiem. Tak czy nie?" else "Nie rozumiem. Które?")
        hearAnswer(s.heard, q)
    }

    /** Wybor z listy dotknieciem. */
    fun pickVoice(r: VoiceReply) {
        if (r is VoiceReply.Run) runVoice(r.commands, r.note) else show((voiceStateFlow.value as? VoiceState.Reply)?.heard.orEmpty(), r)
    }

    fun closeVoice() {
        if (voiceStateFlow.value != VoiceState.Off) speech.stop()
        asked = null
        asking?.cancel()
        voice.stop()
        voiceStateFlow.value = VoiceState.Off
    }

    fun runVoice(commands: List<VoiceCommand>, note: String = "") {
        closeVoice()
        said = commands.map { it.subject to it.id }.toSet()
        saidAt = SystemClock.elapsedRealtime()
        // stan sprzed polecenia: po wyslaniu kanal moze go od razu zmienic
        val spokenText = answerTo(commands, channels.value, scenes.value, groupViews()) + " " + note
        val shown = "${alreadyText(commands, channels.value)} $note".trim()
        for (c in commands) when (c.subject) {
            P.SUBJECT_SCENE -> scene(c.id, c.op == Op.A)
            P.SUBJECT_GROUP -> group(c.op, c.id, c.param)
            else -> send(c.op, c.id, c.param)
        }
        if (link.value.link == Link.OK) answer(spoken(spokenText))
        if (shown.isNotEmpty()) say(shown)
    }

    private fun groupViews(): List<GroupView> = channels.value.associateBy { it.id }.let { by -> groups.value.map { groupView(it, by) } }

    /** Ostatnie polecenie glosowe: jego odrzucenie tez trzeba powiedziec glosem. */
    private var said = emptySet<Pair<Int, Int>>()
    private var saidAt = 0L
    private val lost = ArrayList<String>()
    private var telling: Job? = null

    override fun onRefused(subject: Int, id: Int, name: String, offline: Boolean, text: String) {
        scope.launch {
            say(text)
            if (subject to id !in said || SystemClock.elapsedRealtime() - saidAt > 15_000) return@launch
            // kilka kanalow naraz: jedna wypowiedz zamiast wielu
            lost += if (offline && subject == P.SUBJECT_CHANNEL) name else return@launch answer(spoken(text), now = false)
            telling?.cancel()
            telling = scope.launch {
                delay(1200)
                answer(spoken(if (lost.size == 1) offlineText(lost[0]) else offlineList(lost.toList())), now = false)
                lost.clear()
            }
        }
    }

    private fun answer(text: String, now: Boolean = true) {
        if (settings.value.voiceAnswer) speak(text, now)
    }

    private fun speak(text: String, now: Boolean) {
        if (text.isBlank()) return
        wakeWord.stop()
        speech.say(text, settings.value.volume, now)
        updateWakeWord()
    }

    /** Czyta nowe powiadomienia po ich dzwieku, ale nie wtedy, gdy panel wlasnie slucha polecenia. */
    private fun readOut(new: List<Notice>, night: Boolean, afterMs: Long) {
        val s = settings.value
        if (s.noticeRead == 0 || !s.soundOn) return
        val text = readAloud(new, alarmsOnly = night || s.noticeRead == 1)
        val alarm = new.any { it.alarm }
        if (text.isEmpty() || !alarm && speech.queued >= 3) return          // seria zdarzen: reszta zostaje w historii
        scope.launch {
            delay(afterMs)
            voiceState.first { it !is VoiceState.Listening }
            speak(text, now = alarm)
        }
    }

    fun testSpeech() = speak("Tak będę czytać powiadomienia i odpowiadać na polecenia.", now = true)

    /** Pierwszy zrozumialy wariant. Z dalszych wariantow, mniej pewnych, nic nie wykonuje sie bez potwierdzenia. */
    private fun heard(texts: List<String>) {
        wake.value++
        val s = settings.value
        val parser = VoiceParser(channels.value, s.hidden + hiddenAway(away.value, s.hideOffline, s.watched(channels.value), System.currentTimeMillis()), scenes.value, groupViews(), s.asks)
        val replies = texts.map { it to parser.parse(it) }
        val best = replies.indexOfFirst { it.second !is VoiceReply.Unknown }.coerceAtLeast(0)
        val (text, reply) = replies[best]
        if (reply is VoiceReply.Run && best == 0) return runVoice(reply.commands, reply.note)
        val shown = if (reply is VoiceReply.Run) VoiceReply.Confirm("Wykonać: „$text”?", reply.commands) else reply
        show(text, shown)
    }

    private val client = SuplaClient(
        connector = TlsConnector(store),
        identity = {
            val s = store.value
            if (!s.configured) null
            else Identity(s.server, s.email, store.password, store.guid, store.authKey, "Suplus " + Build.MODEL, "Suplus " + BuildConfig.VERSION_NAME)
        },
        inverted = { it in store.value.inverted },
        listener = this,
    )

    // ---- ochrona baterii tabletu ----
    private val batteryState = MutableStateFlow(readBattery(app))
    val battery: StateFlow<TabletBattery?> get() = batteryState
    /** Historia licznikow i wlasne ikony. */
    val cloud = Cloud(File(app.filesDir, "ikony"), scope) { client.askToken() }
    override fun onToken(token: CloudToken?) = cloud.onToken(token)

    private var charger = Charger()
    private var chargeId = 0

    private fun chargeTick() {
        val s = settings.value
        if (chargeId != s.chargeSocket) {
            releaseSocket()
            chargeId = s.chargeSocket
        }
        val b = readBattery(app)
        if (b == null || chargeId == 0) {
            batteryState.value = b
            return
        }
        val c = raw.value.firstOrNull { it.id == chargeId }?.takeIf { link.value.link == Link.OK && it.online && it.timer }
        when (val step = charger.tick(b.level, b.plugged, c?.let { it.value and 255 != 0L }, s.chargeLow, s.chargeHigh, SystemClock.elapsedRealtime())) {
            Charger.Step.NONE -> Unit
            else -> client.socket(chargeId, step.ms)
        }
        batteryState.value = b.copy(guard = charger.text)
        charger.takeAlert()?.let { announce(listOf(Notice(System.currentTimeMillis(), chargeId, 130, "Bateria tabletu", it, alarm = true))) }
    }

    /** Ochrona konczy prace: prad wraca od razu, a nie dopiero po czasie ustawionym w gniazdku. */
    private fun releaseSocket(): Boolean {
        val off = chargeId != 0 && charger.resting
        if (off) client.socket(chargeId, 0)
        charger = Charger()
        return off
    }

    private var ticker: Job? = null
    private var stopping: Job? = null
    private val openWarn = OpenWarn()
    private var warned = 0
    private var soundAt = 0L

    init {
        if (crashed) say("Panel OneHome zamknął się podczas nasłuchu „OK Supla”. Od teraz nasłuch działa osobno i nie zamknie panelu.")
        app.getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { client.retryNow(); cameras.retryNow(); sync.now(false) }
        })
        scope.launch { settings.map { it.voiceAnswer || it.noticeRead > 0 }.distinctUntilChanged().collect { if (it) speech.prepare() } }
        scope.launch { settings.map { Triple(it.camHost, it.camKey, it.pumpHost) }.distinctUntilChanged().collect { cameras.changed(); pump.changed() } }
        scope.launch { settings.map { it.camMotion }.distinctUntilChanged().collect { listenCameras() } }
        scope.launch { settings.map { it.wakeGain }.distinctUntilChanged().collect { wakeWord.gain = it } }
        scope.launch { combine(settings.map { it.voice && it.wakeWord }.distinctUntilChanged(), voiceState.map { it == VoiceState.Off }.distinctUntilChanged()) { _, _ -> }.collect { updateWakeWord() } }
    }

    // ---- ekran widoczny / niewidoczny ----
    fun show() {
        if (settings.value.voiceAnswer || settings.value.noticeRead > 0) speech.prepare()
        stopping?.cancel()
        stopping = null
        client.start()
        cameras.visible(true)
        shown = true
        guarding = false
        listenCameras()
        MotionService.stop()
        pump.run(true)
        sync.run(true)
        if (ticker == null) ticker = scope.launch {
            var checked = 0L
            var saved = SystemClock.elapsedRealtime()
            var second = 0
            while (true) {
                warnTick()
                billTick()
                if (second++ % 5 == 0) chargeTick()
                weather.tick()
                if (link.value.link == Link.OK) settings.value.let { s ->
                    cloud.tick(channels.value, s.periods, channels.value.filter { it.id in s.cloudIcons && it.userIcon != 0 }.map { it.userIcon }.toSet())
                }
                val now = SystemClock.elapsedRealtime()
                if (settings.value.checkUpdates && settings.value.setupDone && (checked == 0L || now - checked > 6 * 3600_000L)) {
                    checked = now
                    if (updater.flow.value !is UpdateState.Available) updater.check(quiet = true)
                }
                if (now - saved > 60_000L) {             // na wypadek naglego braku pradu
                    saved = now
                    keepReadings()
                    announce(notices.tick(rules(), System.currentTimeMillis()))
                    store.noticeMemory = notices.save()
                }
                delay(1000)
            }
        }
    }

    /** Po minucie w tle aplikacja rozlacza sie, zeby nie zuzywac baterii. */
    fun hide() {
        closeVoice()
        closeShare()
        cameras.visible(false)
        shown = false
        if (MotionService.wanted(app, settings.value)) MotionService.start(app)   // nasluch rusza znowu z usluga
        listenCameras()
        keepReadings()
        store.noticeMemory = notices.save()
        stopping?.cancel()
        stopping = scope.launch {
            delay(60_000)
            ticker?.cancel()
            ticker = null
            pump.run(false)
            sync.run(false)
            sound.stop()
            speech.shutdown()
            if (releaseSocket()) delay(1500)                 // polecenie musi zdazyc wyjsc
            client.stop()
        }
    }

    // ---- kopia wygladu ----
    private val shareState = MutableStateFlow<ShareState>(ShareState.Off)
    val share: StateFlow<ShareState> get() = shareState
    private val undoState = MutableStateFlow(store.previousLook.isNotEmpty())
    val canUndo: StateFlow<Boolean> get() = undoState
    private var server: ShareServer? = null

    fun lookText() = Appearance.write(settings.value, BuildConfig.VERSION_NAME)

    fun keepLook() {
        store.previousLook = lookText()
        undoState.value = true
    }

    /** Drugie cofniecie przywraca to, co bylo przed pierwszym. */
    fun undoLook() {
        val old = store.previousLook
        if (old.isEmpty()) return
        useLook(old)
        say("Przywrócono poprzedni wygląd.")
    }

    /** Pusty tekst = udalo sie, inaczej uwaga albo powod do pokazania. */
    private fun useLook(text: String): String? {
        val next = try { Appearance.read(text, settings.value) } catch (e: JSONException) { return null }
        keepLook()
        store.update { next }
        val ids = Appearance.channels(next)
        val here = raw.value.map { it.id }.toSet()
        val gone = ids.count { it !in here }
        return if (here.isNotEmpty() && gone * 2 > ids.size && gone > 0) "Na tym koncie nie ma $gone z ${ids.size} kanałów z tej kopii. To pewnie wygląd z innego konta SUPLA. „Cofnij” przywróci poprzedni." else ""
    }

    fun loadLook(text: String) = say(when (val note = useLook(text)) { null -> "To nie jest kopia wyglądu Suplusa."; "" -> "Wczytano wygląd. Poprzedni przywróci „Cofnij”."; else -> note })

    fun shareLook(send: Boolean) {
        closeShare()
        if (!send) { shareState.value = ShareState.Entering(); return }
        val s = try {
            ShareServer(lookText()) { ok -> scope.launch { shareState.value = if (ok) ShareState.Done("Drugie urządzenie odebrało wygląd.") else ShareState.Failed("Zbyt wiele błędnych prób. Zacznij od nowa, dostaniesz inny kod.") } }
        } catch (e: IOException) { null }
        val code = s?.let { localAddress(app)?.let { a -> ShareCode.make(a, it.secret) } }
        if (code == null) s?.close() else server = s
        shareState.value = if (code != null) ShareState.Sending(code) else ShareState.Failed("To urządzenie nie jest w sieci domowej. Połącz je z Wi-Fi albo kablem.")
    }

    /** Laczenie urzadzen: jedno pokazuje kod, drugie go wpisuje. Potem oplaty, przeglady i smieci sa wspolne. */
    fun linkDevice(send: Boolean) {
        closeShare()
        if (!send) { shareState.value = ShareState.Entering(pair = true); return }
        val mine = localAddress(app).takeIf { atHome() }
        val s = try {
            val key = sync.keyToGive(Seal.key())
            ShareServer(verb = PairKeys.VERB, text = { PairKeys().give(it, key) }) { ok -> scope.launch {
                if (ok) sync.opened(key)
                shareState.value = if (ok) ShareState.Done("Urządzenia są połączone. Opłaty, przeglądy i wywóz śmieci są teraz wspólne.") else ShareState.Failed("Zbyt wiele błędnych prób. Zacznij od nowa, dostaniesz inny kod.")
            } }
        } catch (e: IOException) { null }
        val code = s?.let { mine?.let { a -> ShareCode.make(a, it.secret) } }
        if (code == null) s?.close() else server = s
        shareState.value = if (code != null) ShareState.Sending(code, pair = true) else ShareState.Failed("To urządzenie nie jest w sieci domowej. Połącz je z Wi-Fi albo kablem.")
    }

    private fun linkCode(host: String, secret: Int) {
        shareState.value = ShareState.Entering(busy = true, pair = true)
        scope.launch {
            val next = try {
                val mine = PairKeys()
                val key = withContext(Dispatchers.IO) { mine.take(fetchShared(host, secret, verb = PairKeys.VERB, more = mine.open)) }
                if (key == null) ShareState.Failed("Drugie urządzenie przysłało coś, czego OneHome nie rozumie. Zaktualizuj OneHome na obu.")
                else if (sync.joined(key, host)) settings.value.let { ShareState.Done("Urządzenia są połączone. Wspólne: opłaty ${it.bills.size}, przeglądy ${it.checks.size}, wywóz śmieci: ${if (it.waste.isEmpty()) "brak" else "tak"}.") }
                else ShareState.Done("Urządzenia są połączone, ale dane jeszcze nie przyszły. Zostaw OneHome otwarte na obu.")
            } catch (e: IOException) {
                ShareState.Entering(error = e.message ?: "Nie udało się połączyć.", pair = true)
            }
            if (shareState.value is ShareState.Entering) shareState.value = next
        }
    }

    fun shareCode(code: String) {
        val pair = (shareState.value as? ShareState.Entering)?.pair == true
        val to = localAddress(app)?.let { ShareCode.read(code, it) }
        if (to == null) { shareState.value = ShareState.Entering(error = "Ten kod jest nieprawidłowy albo to urządzenie nie jest w sieci domowej.", pair = pair); return }
        if (pair) return linkCode(to.first, to.second)
        shareState.value = ShareState.Entering(busy = true)
        scope.launch {
            val next = try {
                val text = withContext(Dispatchers.IO) { fetchShared(to.first, to.second) }
                when (val note = useLook(text)) { null -> ShareState.Failed("Drugie urządzenie przysłało coś, czego OneHome nie rozumie."); "" -> ShareState.Done("Wygląd jest już na tym urządzeniu. Poprzedni przywróci „Cofnij”."); else -> ShareState.Done(note) }
            } catch (e: IOException) {
                ShareState.Entering(error = e.message ?: "Nie udało się połączyć.")
            }
            if (shareState.value is ShareState.Entering) shareState.value = next
        }
    }

    fun closeShare() {
        server?.close()
        server = null
        shareState.value = ShareState.Off
    }

    // ---- polecenia ----
    fun send(op: Op, id: Int, param: Int = 0) {
        if (id in settings.value.asSensor) return say("Ten kanał jest pokazywany jako czujnik, nic nie wysłano.")
        client.send(op, id, param)
    }
    fun group(op: Op, id: Int, param: Int = 0) = client.sendGroup(op, id, param)
    fun scene(id: Int, run: Boolean) = client.sendScene(id, run)
    /** Kopia oplat, przegladow i harmonogramu smieci. */
    fun datesText(): String = settings.value.let { DatesCopy.write(it) }
    fun loadDates(text: String) {
        val c = DatesCopy.read(text) ?: return say("To nie jest kopia terminów Suplusa. Nic nie zmieniono.")
        store.update { it.copy(bills = c.bills, checks = c.checks, waste = c.waste) }
        say("Wczytano: opłaty ${c.bills.size}, przeglądy ${c.checks.size}.")
    }

    /** Harmonogram z pliku PDF. Gdy nie da sie go odczytac, dotychczasowy zostaje. */
    fun loadWaste(pdf: ByteArray) {
        scope.launch {
            val plan = withContext(Dispatchers.Default) {
                try { readWaste(WasteFile.glyphs(app, pdf)) } catch (e: Exception) { Log.w("Suplus", "harmonogram", e); null } catch (e: LinkageError) { null }   // plik na haslo
            }
            if (plan == null) return@launch say("Nie znam układu tego pliku. Harmonogram bez zmian.")
            val note = if (plan.skipped.isEmpty()) "" else "Nie udało się odczytać: ${plan.skipped.joinToString("; ")}. Sprawdź te terminy w pliku."
            store.update { it.copy(waste = mergeWaste(it.waste, plan), wasteNote = note) }
            say("Wczytano harmonogram od ${plan.from.format(WASTE_DAY)} do ${plan.to.format(WASTE_DAY)}.")
        }
    }

    fun say(text: String) { messageState.value = messageState.value.first + 1 to text }

    /** Ukrywa kanaly offline do powrotu polaczenia; pusty zbior = pokaz je z powrotem. */
    fun hideOffline(ids: Set<Int>) = synchronized(offline) {
        if (ids.isEmpty()) offline.back() else offline.put(ids)
        awayState.value = offline.all
        store.offline = offline.save()
    }

    fun testSound() = sound.play(settings.value.warnSound, settings.value.volume)

    fun connect(email: String, server: String, password: String) {
        if (connecting.value) return
        val mail = email.trim()
        setupError.value = ""
        if (!mail.contains('@')) {
            setupError.value = "Wpisz e-mail konta SUPLA."
            return
        }
        connecting.value = true
        scope.launch {
            try {
                val host = cleanHost(server).ifEmpty { withContext(Dispatchers.IO) { findServer(mail) } }
                if (host.isEmpty()) {
                    setupError.value = "Nie znaleziono serwera dla tego e-maila. Wpisz adres serwera, np. svr5.supla.org."
                    return@launch
                }
                if (mail != store.value.email || host != store.value.server) forgetChannels()
                store.password = password
                store.update { it.copy(email = mail, server = host) }
                client.reconnect()
            } finally {
                connecting.value = false
            }
        }
    }

    /** Ten sam sposob co w oficjalnej aplikacji: SUPLA podaje serwer dla konta. */
    private fun findServer(email: String): String = try {
        val c = URL("https://autodiscover.supla.org/users/" + Uri.encode(email)).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        try {
            cleanHost(JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optString("server"))
        } finally {
            c.disconnect()
        }
    } catch (e: Exception) {
        Log.w("Suplus", "autodiscover", e)
        ""
    }

    fun acceptCertificate() {
        store.forgetCertificate(store.value.server)
        client.reconnect()
    }

    fun erase() {
        sync.leave()
        store.erase()
        forgetChannels()
        client.reconnect()
    }

    // ---- ostrzezenie o otwarciu: sygnal co minute, az do zamkniecia albo dotkniecia ekranu ----
    fun mute() {
        openWarn.mute(SystemClock.elapsedRealtime() / 1000, settings.value.warnMin)
        sound.stop()
        warnTick()
    }

    /** Raz dziennie, od 8:00: oplaty i przeglady z bliskim terminem. */
    private fun billTick() {
        val now = java.time.LocalDateTime.now()
        if (!open || now.hour < Reminders.HOUR || billsDay == now.toLocalDate()) return
        if (sync.flow.value.on && !sync.ready) return            // moze rachunek zaplacono juz na drugim urzadzeniu
        billsDay = now.toLocalDate()
        val due = Reminders.take(store, now)
        val at = System.currentTimeMillis()
        // okienko miesci jeden wpis, wiec kilka terminow idzie razem
        announce(if (due.size < 2) due.map { (b, t) -> Notice(at, 0, 0, b.name, t) } else listOf(Notice(at, 0, 0, "Zbliżają się terminy", due.joinToString(" ") { (b, t) -> "${b.name}: ${t.substringAfter(": ")}" })))
    }
    private var billsDay: java.time.LocalDate? = null

    private fun warnTick() {
        val s = settings.value
        val now = SystemClock.elapsedRealtime() / 1000
        val byId = channels.value.associateBy { it.id }
        openWarn.feed(s.warn.associateWith { id ->
            val v = byId[id]
            if (link.value.link == Link.OK && v != null && canWarn(v.func)) v.event else Event.NONE
        }, now)
        val active = openWarn.active(now, s.warnMin)
        warningState.value = active.mapNotNull { (id, min) -> byId[id]?.let { Warning(it.name, sinceText(min)) } }
        val open = active.map { it.first }.toSet()
        announce((open - longOpen).mapNotNull { byId[it] }.map { Notice(System.currentTimeMillis(), it.id, it.func, it.name, "Otwarte dłużej niż ${s.warnMin} min.") }, quiet = true)
        longOpen = open
        val more = active.size > warned                      // doszedl kolejny kanal: nie czekaj do nastepnej minuty
        if (active.isEmpty() && warned > 0) sound.stop()
        warned = active.size
        if (active.isEmpty()) return
        if (more) wake.value++
        val t = LocalTime.now()
        if (s.warnQuiet && inQuiet(t.hour * 60 + t.minute, s.warnFrom, s.warnTo)) return
        if (!more && now - soundAt < 60) return
        soundAt = now
        wake.value++
        if (s.soundOn) sound.play(s.warnSound, s.volume)
    }

    // ---- zdarzenia klienta SUPLA (z jego watku) ----
    override fun onStatus(status: LinkStatus) {
        if (status.link != Link.OK) synchronized(readings) { readings.lost(System.currentTimeMillis()) }
        linkState.value = status
    }

    override fun onChannels(channels: List<SuplaChannel>) {
        synchronized(readings) {
            readings.feed(channels, System.currentTimeMillis())
            known.value = readings.all
        }
        synchronized(offline) {
            offline.feed(channels, System.currentTimeMillis())
            awayState.value = offline.all
        }
        raw.value = channels
        scope.launch {
            if (wakeUp.feed(channels, settings.value.inverted, settings.value.wakeBy)) wake.value++
            announce(notices.feed(withDoors(channels, settings.value.doors, settings.value.inverted), settings.value.inverted, rules(), System.currentTimeMillis()))
        }
    }

    private fun keepReadings() {
        synchronized(readings) {
            readings.mark(System.currentTimeMillis())
            store.readings = readings.save()
        }
        synchronized(offline) { store.offline = offline.save() }
    }

    private fun forgetChannels() {
        cloud.forget()
        raw.value = emptyList()
        sceneState.value = emptyList()
        notices.clear()
        store.noticeMemory = ""
        keep(emptyList())
        groupState.value = emptyList()
        synchronized(readings) {
            readings.clear()
            known.value = emptyMap()
            store.readings = ""
        }
        synchronized(offline) {
            offline.clear()
            awayState.value = emptyMap()
            store.offline = ""
        }
    }

    override fun onLists(scenes: List<Scene>, groups: List<Group>) {
        sceneState.value = scenes
        groupState.value = groups
    }

    override fun onMessage(text: String) { scope.launch { say(text) } }
    override fun onRegistered() {
        store.password = ""
        store.update { it.copy(setupDone = true) }
    }
}

private val WASTE_DAY = java.time.format.DateTimeFormatter.ofPattern("d.MM.yyyy")
