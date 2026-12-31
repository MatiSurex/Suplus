package io.github.lector81.suplus

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.CoroutineStart
import io.github.lector81.suplus.core.SocketRefused
import io.github.lector81.suplus.core.EventSocket
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.lector81.suplus.core.CertificateChangedException
import io.github.lector81.suplus.core.LocalHttps
import io.github.lector81.suplus.core.PinStore
import io.github.lector81.suplus.core.TlsConnector
import io.github.lector81.suplus.core.hostOnly
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import javax.net.SocketFactory

data class Camera(val id: String, val name: String, val online: Boolean)

/** Ostatni obraz z kamery i chwila, w ktorej przyszedl. */
class Shot(val image: ImageBitmap, val at: Long)

/** Strumienie na zywo: gniazda ze sprawdzanym certyfikatem i wiesci od odtwarzacza. */
interface LiveSource {
    val sockets: SocketFactory
    fun playing(id: String, on: Boolean)
    fun failed(id: String, why: String)
}

/** [streams] = adresy filmow na zywo dla kamer z ekranu, [trouble] = dlaczego film ostatnio nie ruszyl. [changed] = konsola ma inny certyfikat niz zapamietany i czeka na decyzje uzytkownika. */
data class CamerasState(val list: List<Camera> = emptyList(), val shots: Map<String, Shot> = emptyMap(), val streams: Map<String, String> = emptyMap(), val trouble: Map<String, String> = emptyMap(), val error: String = "", val changed: Boolean = false)

fun parseCameras(json: String): List<Camera> {
    val a = JSONArray(json)
    return (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { o ->
        val id = o.getString("id")
        // numer trafia do adresu, wiec tylko litery i cyfry
        if (id.isEmpty() || !id.all { it.isLetterOrDigit() || it == '-' || it == '_' }) null
        else Camera(id, o.optString("name").takeIf { it.isNotBlank() && it != "null" } ?: "Kamera", o.optString("state") == "CONNECTED")
    }.sortedBy { it.name.lowercase() }
}

/**
 * Adres strumienia podany przez konsole, np. rtsps://192.168.1.1:7441/abc?enableSrtp. Bez „enableSrtp” obraz jest szyfrowany tylko przez TLS,
 * co wystarcza i co rozumie odtwarzacz. Laczymy sie z adresem wpisanym przez uzytkownika. null = konsola nie dala strumienia.
 */
fun streamUrl(json: String, quality: String, host: String): String? {
    val u = JSONObject(json).optString(quality)
    val m = Regex("""rtsps://[^/:?]+(?::(\d{1,5}))?/([A-Za-z0-9_./-]+)(\?.*)?""").matchEntire(u) ?: return null
    return "rtsps://$host:${m.groupValues[1].ifEmpty { "322" }}/${m.groupValues[2]}"
}

/** "192.168.1.1" albo "192.168.1.1:11443"; null = nieprawidlowy adres. */
fun consoleAddress(s: String): Pair<String, Int>? {
    val host = hostOnly(s).ifEmpty { return null }
    val rest = s.trim().substringAfter("://").substringBefore('/')
    val port = if (':' in rest) rest.substringAfter(':').toIntOrNull()?.takeIf { it in 1..65535 } ?: return null else 443
    return host to port
}

/**
 * Kamery z konsoli UniFi Protect: lista, adresy strumieni i zdjecia z lokalnego API, bez chmury. Zdjecia sa tylko tam, gdzie film nie idzie. Pobiera tylko to, co jest na ekranie.
 * Obrazy zostaja w pamieci. Metody wolac na glownym watku.
 */
class CameraSource(
    private val store: SettingsStore, private val scope: CoroutineScope,
    private val local: () -> Boolean = { true },             // czy jest siec, w ktorej moze byc konsola
    private val onMotion: (Camera, Seen) -> Unit = { _, _ -> },
) : LiveSource {
    private val state = MutableStateFlow(CamerasState())
    val flow: StateFlow<CamerasState> get() = state
    private val pins = object : PinStore {
        override fun get(host: String) = store.get("unifi:$host")
        override fun set(host: String, pin: String) = store.set("unifi:$host", pin)
    }
    private val videoPins = object : PinStore {              // strumienie moga miec inny certyfikat niz strona konsoli
        override fun get(host: String) = store.get("unifi-film:$host")
        override fun set(host: String, pin: String) = store.set("unifi-film:$host", pin)
    }
    private val live = HashSet<String>()                     // te kamery pokazuja film
    private val rest = HashMap<String, Long>()               // po bledzie: kiedy sprobowac filmu znowu

    override val sockets: SocketFactory = object : SocketFactory() {
        override fun createSocket(host: String, port: Int): Socket = try {
            TlsConnector(videoPins, port).socket(host)
        } catch (e: CertificateChangedException) {
            scope.launch(Dispatchers.Main) { refused() }
            throw e
        }
        override fun createSocket(host: String, port: Int, from: InetAddress?, fromPort: Int): Socket = createSocket(host, port)
        override fun createSocket(host: InetAddress, port: Int): Socket = createSocket(host.hostAddress!!, port)
        override fun createSocket(host: InetAddress, port: Int, from: InetAddress?, fromPort: Int): Socket = createSocket(host, port)
    }

    override fun playing(id: String, on: Boolean) {
        if (on) { live += id; state.value = state.value.let { it.copy(trouble = it.trouble - id) } } else live -= id
    }

    override fun failed(id: String, why: String) {
        live -= id
        rest[id] = System.nanoTime() + LIVE_AGAIN
        state.value = state.value.let { it.copy(streams = it.streams - id, trouble = it.trouble + (id to why)) }
    }

    private fun refused() {
        job?.cancel()
        job = null
        state.value = CamerasState(error = "Certyfikat konsoli zmienił się.", changed = true)
    }

    private var wanted: String? = null
    private var visible = false
    private var place = "" to ""
    private var job: Job? = null

    /** null = zadna kamera nie jest na ekranie, "" = wszystkie, inaczej jedna z bliska. */
    fun view(what: String?) {
        if (what == wanted) return
        wanted = what
        rest.clear()
        restart()
    }

    fun visible(on: Boolean) {
        if (on == visible) return
        visible = on
        restart()
    }

    /** Zmienil sie adres albo klucz. */
    fun changed() {
        val s = store.value
        if (place == s.camHost to s.camKey) return
        place = s.camHost to s.camKey
        state.value = CamerasState()
        restart()
        relisten()
    }

    fun trust() {
        val host = consoleAddress(store.value.camHost)?.first ?: return
        store.forgetCertificate("unifi:$host")
        store.forgetCertificate("unifi-film:$host")
        restart()
        relisten()
    }

    // ---- ruch ----
    private val motionState = MutableStateFlow(MotionState())
    val motion: StateFlow<MotionState> get() = motionState
    private var listening = false
    private var ear: Job? = null
    private val kick = Channel<Unit>(Channel.CONFLATED)

    fun listen(on: Boolean) {
        if (on == listening) return
        listening = on
        relisten()
    }

    /** Wrocila siec: nie czeka do konca przerwy. */
    fun retryNow() { kick.trySend(Unit) }

    private fun relisten() {
        ear?.cancel()
        ear = null
        motionState.value = motionState.value.copy(state = "", ok = false)
        val s = store.value
        if (listening && s.hasCameras) ear = scope.launch { hear(s.camHost, s.camKey) }
    }

    private suspend fun hear(address: String, key: String) {
        val (host, port) = consoleAddress(address) ?: return
        val head = mapOf("X-API-KEY" to key)
        val known = LinkedHashSet<String>()
        var pause = 0L
        fun tell(text: String, ok: Boolean = false) { motionState.value = motionState.value.copy(state = text, ok = ok) }
        while (true) {
            if (pause > 0) withTimeoutOrNull(pause) { kick.receive() }
            pause = (pause * 2).coerceIn(5_000L, 60_000L)
            // pierwsze polaczenie, ktore zapamietuje certyfikat, nalezy do ekranu, a nie do nasluchu w obcej sieci
            if (!local() || pins.get(host) == null) { tell("Czeka na sieć domową."); continue }
            var refused = ""
            try {
                val cameras = withContext(Dispatchers.IO) { LocalHttps(pins, port).get(host, "$API/cameras", head) }.let { r -> if (r.code !in 200..299) throw SocketRefused(r.code) else parseCameras(String(r.body)) }.associateBy { it.id }
                coroutineScope {
                    val socket = withContext(Dispatchers.IO) { EventSocket.open(pins, host, port, "$API/subscribe/events", head) }
                    // czekanie na dane przerywa tylko zamkniecie gniazda
                    val closer = launch(Dispatchers.IO, CoroutineStart.UNDISPATCHED) { try { awaitCancellation() } finally { runCatching { socket.close() } } }
                    tell("Nasłuch ruchu działa.", ok = true)
                    pause = 5_000L
                    try {
                        while (true) {
                            val x = parseMotion(withContext(Dispatchers.IO) { socket.next() } ?: break) ?: continue
                            val camera = cameras[x.camera] ?: continue
                            if (!known.add("${x.event} ${x.smart.isNotEmpty()}")) continue
                            if (known.size > 200) known.remove(known.first())
                            val mode = store.value.camMotion
                            if (mode == 0 || mode == 2 && x.smart.isEmpty()) continue
                            motionState.value = motionState.value.let { it.copy(seq = it.seq + 1, camera = camera.id, at = System.currentTimeMillis()) }
                            onMotion(camera, x)
                        }
                    } finally { closer.cancel() }
                }
            } catch (e: SocketRefused) {
                refused = when (e.code) {
                    401, 403 -> "Konsola nie przyjęła klucza API."
                    404 -> "Ta wersja UniFi Protect nie podaje zdarzeń. Zaktualizuj aplikację Protect."
                    else -> "Konsola odpowiedziała kodem ${e.code}."
                }
            } catch (_: IOException) {                       // takze obcy certyfikat; pyta o niego ekran kamer
            } catch (_: JSONException) {
            } catch (_: IllegalArgumentException) { return }
            tell(refused.ifEmpty { "Brak połączenia z konsolą, panel spróbuje ponownie." })
            if (refused.isNotEmpty()) pause = 60_000L
        }
    }

    private fun restart() {
        job?.cancel()
        job = null
        live.clear()
        state.value = state.value.copy(streams = emptyMap())   // inna jakosc albo nikt nie patrzy
        val what = wanted ?: return
        val s = store.value
        if (!visible || !s.hasCameras) return
        job = scope.launch { watch(what, s.camHost, s.camKey) }
    }

    private suspend fun watch(what: String, address: String, key: String) {
        val (host, port) = consoleAddress(address) ?: run { state.value = CamerasState(error = "Adres konsoli jest nieprawidłowy."); return }
        val web = LocalHttps(pins, port)
        suspend fun load(path: String, json: String? = null): ByteArray = withContext(Dispatchers.IO) {
            val head = mapOf("X-API-KEY" to key, "Accept" to "*/*")
            val r = if (json == null) web.get(host, "$API$path", head) else web.post(host, "$API$path", head, json)
            when (r.code) {
                in 200..299 -> r.body
                401, 403 -> throw IOException("Konsola nie przyjęła klucza API.")
                404 -> throw IOException("Ta konsola nie ma lokalnego API UniFi Protect. Zaktualizuj aplikację Protect.")
                429 -> throw IOException("Konsola prosi o rzadsze zapytania.")
                else -> throw IOException("Konsola odpowiedziała kodem ${r.code}.")
            }
        }
        val qualities = listOf("low", "medium", "high").let { if (what.isEmpty()) it else it.reversed() }
        /** Strumien w najlepiej pasujacej jakosci: istniejacy, a gdy go nie ma, prosba o wlaczenie. Nie kazda kamera ma wszystkie jakosci. */
        suspend fun stream(id: String): String {
            val path = "/cameras/$id/rtsps-stream"
            var why = IOException("Konsola nie podała adresu strumienia.")
            val old = try { String(load(path)) } catch (e: CertificateChangedException) { throw e } catch (e: IOException) { why = e; "{}" }
            for (q in qualities) try {
                (streamUrl(old, q, host) ?: streamUrl(String(load(path, """{"qualities":["$q"]}""")), q, host))?.let { return it }
            } catch (e: CertificateChangedException) { throw e } catch (e: IOException) { why = e }
            throw why
        }
        var listed = 0L
        while (true) {
            var pause = if (what.isEmpty()) 2000L else 500L
            try {
                if (listed == 0L || System.nanoTime() - listed > LIST_EVERY) {
                    val list = parseCameras(String(load("/cameras")))
                    listed = System.nanoTime()
                    state.value = state.value.let { old -> old.copy(list = list, shots = old.shots.filterKeys { id -> list.any { it.id == id } }, error = "", changed = false) }
                }
                for (c in state.value.list) if (c.online && (what.isEmpty() || c.id == what)) {
                    if (c.id in live) continue
                    val s = state.value.streams
                    if (c.id !in s && s.size < MAX_LIVE && (rest[c.id]?.let { System.nanoTime() - it >= 0 } ?: true)) {
                        try {
                            val url = stream(c.id)
                            state.value = state.value.let { it.copy(streams = it.streams + (c.id to url)) }
                        } catch (e: CertificateChangedException) { throw e
                        } catch (e: IOException) { failed(c.id, e.message ?: "Konsola nie podała adresu strumienia.")
                        } catch (e: JSONException) { failed(c.id, "Niezrozumiała odpowiedź konsoli o strumieniu.") }
                    }
                    try {
                        val bytes = load("/cameras/${c.id}/snapshot?highQuality=${what.isNotEmpty()}")
                        val image = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() } ?: continue
                        state.value = state.value.let { it.copy(shots = it.shots + (c.id to Shot(image, System.currentTimeMillis()))) }
                    } catch (e: CertificateChangedException) {
                        throw e
                    } catch (e: IOException) {
                        pause = RETRY / 2                    // jedna kamera milczy: zostaje jej poprzedni obraz, a pozostale dzialaja dalej
                    }
                }
            } catch (e: CertificateChangedException) {
                state.value = CamerasState(error = "Certyfikat konsoli zmienił się.", changed = true)
                return
            } catch (e: IOException) {
                state.value = state.value.copy(error = e.message ?: "Brak połączenia z konsolą.")
                pause = RETRY
            } catch (e: JSONException) {
                state.value = state.value.copy(error = "To urządzenie nie odpowiada jak konsola UniFi Protect.")
                pause = RETRY
            } catch (e: IllegalArgumentException) {
                state.value = CamerasState(error = "Klucz API zawiera niedozwolone znaki.")
                return
            }
            delay(pause)
        }
    }

    private companion object {
        const val API = "/proxy/protect/integration/v1"
        const val LIST_EVERY = 60_000_000_000L
        const val RETRY = 10_000L
        const val LIVE_AGAIN = 15_000_000_000L
        const val MAX_LIVE = 6                               // tablet ma ograniczona liczbe dekoderow; dalsze kamery pokazuja zdjecia
    }
}
