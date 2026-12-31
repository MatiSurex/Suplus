package io.github.lector81.suplus

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.lector81.suplus.core.CertificateChangedException
import io.github.lector81.suplus.core.LocalHttps
import io.github.lector81.suplus.core.PinStore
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
import java.io.IOException

data class Camera(val id: String, val name: String, val online: Boolean)

/** Ostatni obraz z kamery i chwila, w ktorej przyszedl. */
class Shot(val image: ImageBitmap, val at: Long)

/** [changed] = konsola ma inny certyfikat niz zapamietany i czeka na decyzje uzytkownika. */
data class CamerasState(val list: List<Camera> = emptyList(), val shots: Map<String, Shot> = emptyMap(), val error: String = "", val changed: Boolean = false)

fun parseCameras(json: String): List<Camera> {
    val a = JSONArray(json)
    return (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { o ->
        val id = o.getString("id")
        // numer trafia do adresu, wiec tylko litery i cyfry
        if (id.isEmpty() || !id.all { it.isLetterOrDigit() || it == '-' || it == '_' }) null
        else Camera(id, o.optString("name").takeIf { it.isNotBlank() && it != "null" } ?: "Kamera", o.optString("state") == "CONNECTED")
    }.sortedBy { it.name.lowercase() }
}

/** "192.168.1.1" albo "192.168.1.1:11443"; null = nieprawidlowy adres. */
fun consoleAddress(s: String): Pair<String, Int>? {
    val host = hostOnly(s).ifEmpty { return null }
    val rest = s.trim().substringAfter("://").substringBefore('/')
    val port = if (':' in rest) rest.substringAfter(':').toIntOrNull()?.takeIf { it in 1..65535 } ?: return null else 443
    return host to port
}

/**
 * Kamery z konsoli UniFi Protect: lista i pojedyncze klatki z lokalnego API, bez chmury. Pobiera tylko to, co jest na ekranie.
 * Obrazy zostaja w pamieci. Metody wolac na glownym watku.
 */
class CameraSource(private val store: SettingsStore, private val scope: CoroutineScope) {
    private val state = MutableStateFlow(CamerasState())
    val flow: StateFlow<CamerasState> get() = state
    private val pins = object : PinStore {
        override fun get(host: String) = store.get("unifi:$host")
        override fun set(host: String, pin: String) = store.set("unifi:$host", pin)
    }
    private var wanted: String? = null
    private var visible = false
    private var place = "" to ""
    private var job: Job? = null

    /** null = zadna kamera nie jest na ekranie, "" = wszystkie, inaczej jedna z bliska. */
    fun view(what: String?) {
        if (what == wanted) return
        wanted = what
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
    }

    fun trust() {
        val host = consoleAddress(store.value.camHost)?.first ?: return
        store.forgetCertificate("unifi:$host")
        restart()
    }

    private fun restart() {
        job?.cancel()
        job = null
        val what = wanted ?: return
        val s = store.value
        if (!visible || !s.hasCameras) return
        job = scope.launch { watch(what, s.camHost, s.camKey) }
    }

    private suspend fun watch(what: String, address: String, key: String) {
        val (host, port) = consoleAddress(address) ?: run { state.value = CamerasState(error = "Adres konsoli jest nieprawidłowy."); return }
        val web = LocalHttps(pins, port)
        suspend fun load(path: String): ByteArray = withContext(Dispatchers.IO) {
            val r = web.get(host, "$API$path", mapOf("X-API-KEY" to key, "Accept" to "*/*"))
            when (r.code) {
                200 -> r.body
                401, 403 -> throw IOException("Konsola nie przyjęła klucza API.")
                404 -> throw IOException("Ta konsola nie ma lokalnego API UniFi Protect. Zaktualizuj aplikację Protect.")
                429 -> throw IOException("Konsola prosi o rzadsze zapytania.")
                else -> throw IOException("Konsola odpowiedziała kodem ${r.code}.")
            }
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
    }
}
