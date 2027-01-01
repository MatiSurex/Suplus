package io.github.lector81.suplus

import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import android.view.OrientationEventListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import java.io.File
import android.content.pm.ActivityInfo
import android.content.ActivityNotFoundException
import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings as SystemSettings
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.lector81.suplus.core.VoiceCommand
import io.github.lector81.suplus.ui.Actions
import io.github.lector81.suplus.ui.PanelScreen
import io.github.lector81.suplus.ui.UiState
import kotlinx.coroutines.delay
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {
    private val panel get() = (application as SuplusApp).panel
    private var lastTouch by mutableStateOf(SystemClock.elapsedRealtime())
    private var dimmed by mutableStateOf(false)
    private var lastEvent = SystemClock.elapsedRealtime()     // jak lastTouch, ale bez podtrzymania przez trwajacy ruch
    private var swallow = false
    private var swallowKey = false
    private var afterConsent: ((Settings) -> Settings)? = null  // czeka na powrot z ustawien Androida

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            val settings by panel.settings.collectAsState()
            val link by panel.link.collectAsState()
            val channels by panel.channels.collectAsState()
            val warnings by panel.warnings.collectAsState()
            val message by panel.message.collectAsState()
            val update by panel.updater.flow.collectAsState()
            val connecting by panel.connecting.collectAsState()
            val setupError by panel.setupError.collectAsState()
            val scenes by panel.scenes.collectAsState()
            val groups by panel.groups.collectAsState()
            val notices by panel.history.collectAsState()
            val popup by panel.popup.collectAsState()
            val away by panel.away.collectAsState()
            val speech by panel.speech.status.collectAsState()
            val weather by panel.weather.flow.collectAsState()
            val battery by panel.battery.collectAsState()
            val cities by panel.weather.cities.collectAsState()
            val share by panel.share.collectAsState()
            val sync by panel.sync.flow.collectAsState()
            val canUndo by panel.canUndo.collectAsState()
            val usage by panel.cloud.usage.collectAsState()
            val charts by panel.cloud.charts.collectAsState()
            val icons by panel.cloud.icons.collectAsState()
            val cameras by panel.cameras.flow.collectAsState()
            val pump by panel.pump.flow.collectAsState()
            val motion by panel.cameras.motion.collectAsState()
            val wake by panel.wake.collectAsState()
            val voice by panel.voiceState.collectAsState()
            var now by androidx.compose.runtime.remember { mutableStateOf(LocalDateTime.now()) }

            LaunchedEffect(Unit) {
                while (true) {
                    now = LocalDateTime.now()
                    delay(1000L - now.nano / 1_000_000)
                }
            }
            LaunchedEffect(wake) { if (wake > 0) touched() }
            // przygaszanie: po ustawionym czasie bez dotyku
            LaunchedEffect(lastTouch, settings.dimSec, settings.setupDone) {
                dimmed = false
                panel.watch(false)
                if (settings.dimSec > 0 && settings.setupDone) {
                    val left = maxOf(0, settings.dimSec * 1000L - (SystemClock.elapsedRealtime() - lastTouch))
                    val quiet = maxOf(0, left - WATCH_BEFORE)
                    delay(quiet)
                    panel.watch(true)                        // ruch przed kamera odlozy przygaszenie
                    delay(left - quiet)
                    val now = SystemClock.elapsedRealtime()
                    if (panel.moving && now - lastEvent < HOLD_MAX) lastTouch = now
                    else {
                        dimmed = true
                        panel.dimmed()
                    }
                }
            }
            LaunchedEffect(settings.systemBrightness, settings.brightness, settings.dimLevel, settings.keepOn, dimmed) {
                applyScreen(settings, dimmed)
            }
            // tablety i telewizory sa zawsze poziomo; skladany telefon po rozlozeniu jest tabletem
            val phone = LocalConfiguration.current.smallestScreenWidthDp < 600 && !isTelevision(this)
            LaunchedEffect(settings.turn, phone) {
                requestedOrientation = orientation(phone, settings.turn)
                if (phone && settings.turn == 0) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { followTilt() }
            }
            LaunchedEffect(settings.fullscreen) { applyBars(settings.fullscreen) }

            PanelScreen(
                UiState(
                    mic = panel.mic, cameras = cameras, live = panel.cameras, motion = motion, pump = pump, settings = settings, link = link, channels = channels, warnings = warnings, message = message, update = update,
                    connecting = connecting, setupError = setupError, now = now, lastTouch = lastTouch,
                    blackout = dimmed && settings.dimLevel == 0, version = BuildConfig.VERSION_NAME, lastExit = panel.lastExit, battery = battery,
                    voice = voice, weather = weather, cities = cities, scenes = scenes, groups = groups, away = away, charts = charts, asleep = dimmed, speech = speech, notices = notices, popup = popup, usage = usage, icons = icons, share = share, sync = sync, canUndo = canUndo,
                    canTurn = phone, canNotify = Reminders.allowed(this), canAutostart = canOpen(), hasCamera = packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT),
                ),
                actions,
            )
        }
    }

    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) panel.listen() else panel.say("Bez zgody na mikrofon sterowanie głosem nie działa. Zgodę włączysz w ustawieniach Androida.")
    }

    private val askWake = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) panel.store.update { it.copy(voice = true, wakeWord = true, wakeNote = "") } else panel.say("Bez zgody na mikrofon panel nie usłyszy hasła.")
    }

    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) panel.store.update { it.copy(camera = true) } else panel.say("Bez zgody na kamerę panel nie zobaczy ruchu. Zgodę włączysz w ustawieniach Androida.")
    }

    // telewizory czesto nie maja okna wyboru plikow: kopia zostaje wtedy w pamieci aplikacji
    private val innerCopy get() = File(filesDir, "wyglad.json")
    private var afterSave: (() -> Unit)? = null
    private val pickNew = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val then = afterSave
        afterSave = null
        if (uri == null) return@registerForActivityResult
        val ok = runCatching { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(panel.lookText().toByteArray()) } }.isSuccess
        panel.say(if (ok) "Zapisano kopię wyglądu." else "Nie udało się zapisać pliku.")
        if (ok) then?.invoke()
    }
    private val pickOld = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        val text = runCatching { contentResolver.openInputStream(uri)!!.use { s -> s.readNBytesSafe(1_000_000) } }.getOrNull()
        if (text == null) panel.say("Nie udało się odczytać pliku.") else panel.loadLook(text)
    }

    private val pickPdf = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val pdf = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openInputStream(uri)!!.use { s ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(65536)
                        while (true) { val n = s.read(buf); if (n < 0) break; out.write(buf, 0, n); check(out.size() <= WasteFile.MAX_SIZE) }
                        out.toByteArray()
                    }
                }.getOrNull()
            }
            if (pdf == null) panel.say("Nie udało się odczytać pliku.") else panel.loadWaste(pdf)
        }
    }

    private val askNotify = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) panel.say("Bez zgody na powiadomienia przypomnienia zobaczysz tylko w otwartym panelu.")
    }
    private val pickDatesNew = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@registerForActivityResult
        val ok = runCatching { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(panel.datesText().toByteArray()) } }.isSuccess
        panel.say(if (ok) "Zapisano kopię terminów." else "Nie udało się zapisać pliku.")
    }
    private val pickDatesOld = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        val text = runCatching { contentResolver.openInputStream(uri)!!.use { s -> s.readNBytesSafe(2_000_000) } }.getOrNull()
        if (text == null) panel.say("Nie udało się odczytać pliku.") else panel.loadDates(text)
    }

    internal val actions = object : Actions {
        private fun files(open: () -> Unit) { runCatching(open).onFailure { panel.say("To urządzenie nie ma okna wyboru plików.") } }
        override fun saveDates() = files { pickDatesNew.launch("OneHome terminy ${java.time.LocalDate.now()}.json") }
        override fun loadDates() = files { pickDatesOld.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
        override fun allowReminders(again: Boolean) {
            if (Reminders.allowed(this@MainActivity) || panel.store.askedNotify && !again) return
            if (android.os.Build.VERSION.SDK_INT >= 33 && !panel.store.askedNotify) {
                panel.store.askedNotify = true
                askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (again) runCatching { startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)) }
                .onFailure { panel.say("Powiadomienia włączysz w ustawieniach Androida.") }
        }
        override fun pickWaste() { runCatching { pickPdf.launch(arrayOf("application/pdf")) }.onFailure { panel.say("To urządzenie nie ma okna wyboru plików.") } }
        override fun keepLook() = panel.keepLook()
        override fun undoLook() = panel.undoLook()
        override fun saveLook(then: () -> Unit) {
            afterSave = then
            try {
                pickNew.launch("OneHome wygląd ${java.time.LocalDate.now()}.json")
            } catch (e: ActivityNotFoundException) {
                afterSave = null
                val ok = runCatching { innerCopy.writeText(panel.lookText()) }.isSuccess
                panel.say(if (ok) "To urządzenie nie ma wyboru plików. Kopia jest w pamięci Suplusa i zniknie po jego odinstalowaniu." else "Nie udało się zapisać kopii.")
                if (ok) then()
            }
        }
        override fun loadLook() {
            try {
                pickOld.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
            } catch (e: ActivityNotFoundException) {
                if (innerCopy.exists()) panel.loadLook(innerCopy.readText()) else panel.say("To urządzenie nie ma wyboru plików ani kopii w pamięci Suplusa.")
            }
        }
        override fun shareLook(send: Boolean) = panel.shareLook(send)
        override fun shareCode(code: String) = panel.shareCode(code)
        override fun closeShare() = panel.closeShare()
        override fun linkDevice(send: Boolean) = panel.linkDevice(send)
        override fun syncNow() = panel.sync.now(true)
        override fun unlink() = panel.sync.leave()
        override fun enableCamera() = askCamera.launch(Manifest.permission.CAMERA)
        override fun enableWakeWord() {
            if (hasMicrophone(this@MainActivity)) askWake.launch(Manifest.permission.RECORD_AUDIO)
            else panel.say("To urządzenie nie zgłasza mikrofonu, więc „OK Supla” tu nie zadziała.")
        }
        override fun listen() {
            if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) panel.listen()
            else askMic.launch(Manifest.permission.RECORD_AUDIO)
        }
        override fun closeVoice() = panel.closeVoice()
        override fun pickVoice(r: io.github.lector81.suplus.core.VoiceReply) = panel.pickVoice(r)
        override fun runVoice(commands: List<VoiceCommand>) = panel.runVoice(commands)
        override fun send(op: io.github.lector81.suplus.core.Op, id: Int, param: Int) = panel.send(op, id, param)
        override fun change(f: (Settings) -> Settings) = panel.store.update(f)
        override fun connect(email: String, server: String, password: String) = panel.connect(email, server, password)
        override fun acceptCertificate() = panel.acceptCertificate()
        override fun erase() = panel.erase()
        override fun say(text: String) = panel.say(text)
        override fun muteWarning() = panel.mute()
        override fun testSound() = panel.testSound()
        override fun checkUpdate() = panel.updater.check()
        override fun group(op: io.github.lector81.suplus.core.Op, id: Int, param: Int) = panel.group(op, id, param)
        override fun scene(id: Int, run: Boolean) = panel.scene(id, run)
        override fun history(id: Int?) { panel.cloud.watched = id }
        override fun chart(what: Pair<io.github.lector81.suplus.core.CounterRef, io.github.lector81.suplus.core.ChartKey>?) { panel.cloud.viewed = what }
        override fun watchMic(on: Boolean) = panel.watchMic(on)
        override fun cameras(what: String?) = panel.cameras.view(what)
        override fun wakeScreen() = touched()
        override fun trustConsole() = panel.cameras.trust()
        override fun pump(r: io.github.lector81.suplus.core.NibeReg, raw: Int) = panel.pump.set(r, raw)
        override fun readNotices() = panel.readNotices()
        override fun clearNotices() = panel.clearNotices()
        override fun testNotice(kind: Int) = panel.testNotice(kind)
        override fun hideOffline(ids: Set<Int>) = panel.hideOffline(ids)
        override fun testSpeech() = panel.testSpeech()
        override fun speechSettings() {
            runCatching { startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                .onFailure { panel.say("Otwórz w ustawieniach Androida: Zamiana tekstu na mowę.") }
        }
        override fun findCity(name: String) = panel.weather.find(name)
        override fun installUpdate() = panel.updater.install()
        override fun withOverlay(f: (Settings) -> Settings) {
            if (canOpen()) return panel.store.update(f)
            afterConsent = f
            if (!openConsent()) {
                afterConsent = null
                panel.say("Włącz w ustawieniach Androida: wyświetlanie nad innymi aplikacjami.")
            }
        }
    }

    /** Od Androida 10 aplikacja moze sama wyjsc na ekran tylko z ta zgoda. */
    private fun canOpen() = Build.VERSION.SDK_INT < 29 || SystemSettings.canDrawOverlays(this)

    /** Android 11+ zamiast zgody dla tej aplikacji pokazuje liste wszystkich, dlatego tam otwiera sie strona Suplusa. */
    private fun openConsent(): Boolean {
        val uri = Uri.parse("package:$packageName")
        val key = ":settings:fragment_args_key"               // Ustawienia przewijaja do tej pozycji, a gdy tego nie znaja, pomijaja
        val page = Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)
            .putExtra(key, "system_alert_window").putExtra(":settings:show_fragment_args", bundleOf(key to "system_alert_window"))
        val list = Intent(SystemSettings.ACTION_MANAGE_OVERLAY_PERMISSION, uri)
        return (if (Build.VERSION.SDK_INT >= 30) listOf(page, list) else listOf(list)).any { runCatching { startActivity(it) }.isSuccess }
    }

    override fun onStart() {
        super.onStart()
        touched()
        panel.show()
    }

    override fun onResume() {
        super.onResume()
        panel.front(true)
        // autostart zapisany wczesniej bez zgody nie wlacza sie przy okazji
        afterConsent?.let { if (canOpen()) panel.store.update { s -> it(s.copy(autostart = false)) } else panel.say("Bez tej zgody OneHome nie otworzy się sam.") }
        afterConsent = null
    }

    override fun onPause() {
        super.onPause()
        panel.front(false)
    }

    override fun onStop() {
        super.onStop()
        panel.hide()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyBars(panel.settings.value.fullscreen)
    }

    private fun touched() {
        lastTouch = SystemClock.elapsedRealtime()
        lastEvent = lastTouch
    }

    /** Pierwszy dotyk przygaszonego ekranu tylko go rozjasnia - niczego nie naciska. */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                swallow = dimmed
                touched()
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touched()
                if (swallow) {
                    swallow = false
                    return true
                }
            }
        }
        return if (swallow) true else super.dispatchTouchEvent(ev)
    }

    /** Pilot i klawiatura: pierwszy klawisz przygaszonego ekranu tylko go rozjasnia. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val volume = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || event.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        if (volume) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) swallowKey = dimmed
        touched()
        if (!swallowKey) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_UP) swallowKey = false
        return true
    }

    private fun applyScreen(s: Settings, dim: Boolean) {
        val normal = if (s.systemBrightness) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else s.brightness / 100f
        window.attributes = window.attributes.apply {
            screenBrightness = if (!dim) normal else {
                val now = if (s.systemBrightness) systemBrightness() else normal
                minOf(s.dimLevel / 100f, now)                 // przygaszenie nigdy nie rozjasnia
            }
        }
        if (s.keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun systemBrightness(): Float =
        runCatching { SystemSettings.System.getInt(contentResolver, SystemSettings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(1f).coerceIn(0f, 1f)

    /** Obraca ekran wedlug czujnika. Automat Androida nie na kazdym telefonie dziala, a stale polozenia tak. */
    private suspend fun followTilt() {
        val angles = MutableStateFlow(OrientationEventListener.ORIENTATION_UNKNOWN)
        val sensor = object : OrientationEventListener(this) { override fun onOrientationChanged(angle: Int) { angles.value = angle } }
        if (!sensor.canDetectOrientation()) return
        sensor.enable()
        try {
            angles.map(::tilt).distinctUntilChanged().collectLatest { t ->
                if (t == null) return@collectLatest
                delay(350)                                   // chwilowe przechylenie nie obraca
                requestedOrientation = t
            }
        } finally { sensor.disable() }
    }

    private fun applyBars(fullscreen: Boolean) {
        val c = WindowCompat.getInsetsController(window, window.decorView)
        c.isAppearanceLightStatusBars = false
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (fullscreen) c.hide(WindowInsetsCompat.Type.systemBars()) else c.show(WindowInsetsCompat.Type.systemBars())
    }
}

internal fun orientation(phone: Boolean, turn: Int): Int = when {
    !phone || turn == 2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    turn == 1 -> ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT
    else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR      // do pierwszego odczytu czujnika
}

/** Polozenie z kata w stopniach; null = telefon lezy, jest przechylony na ukos albo do gory nogami: zostaje, jak bylo. */
internal fun tilt(angle: Int): Int? = when (angle) {
    in 0..30, in 330..359 -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    in 60..120, in 240..300 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    else -> null
}

/** Tekst z pliku, ale nie wiecej niz [max] bajtow. */
private fun java.io.InputStream.readNBytesSafe(max: Int): String {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (out.size() < max) { val n = read(buf); if (n < 0) break; out.write(buf, 0, n) }
    return out.toString("UTF-8")
}

private const val WATCH_BEFORE = 10_000L
private const val HOLD_MAX = 30 * 60_000L                   // zaciety czujnik nie zostawi ekranu wlaczonego na cala noc

/** Otwiera panel po wlaczeniu tabletu i po aktualizacji (gdy wlaczono to w ustawieniach). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val store = SettingsStore(context)
        val s = store.value
        val open = if (intent.action == Intent.ACTION_BOOT_COMPLETED) s.autostart else (store.takeReopen() || s.autostart) && s.reopen
        // po wlaczeniu telefonu kamery sa pilnowane bez otwierania panelu
        if (!open && MotionService.wanted(context, s)) MotionService.start(context)
        if (!open) return
        runCatching { context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Log.w("Suplus", "autostart", it) }
    }
}
