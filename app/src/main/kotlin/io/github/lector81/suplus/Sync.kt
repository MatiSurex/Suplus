package io.github.lector81.suplus

import android.util.Log
import io.github.lector81.suplus.core.SYNC_PORT
import io.github.lector81.suplus.core.SyncServer
import io.github.lector81.suplus.core.neighbours
import io.github.lector81.suplus.core.syncAsk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** Polaczone urzadzenie. [at] = kiedy ostatnio oba mialy to samo, 0 = jeszcze nigdy. */
data class Peer(val id: String, val name: String, val host: String, val at: Long)
data class SyncState(val on: Boolean = false, val busy: Boolean = false, val joining: Boolean = false, val peers: List<Peer> = emptyList())

/**
 * Wspolne oplaty, przeglady i smieci na kilku urzadzeniach w sieci domowej, bez serwera posredniego. Kazde urzadzenie z otwartym
 * panelem odpowiada innym i samo je pyta: po otwarciu, po zmianie i co minute.
 */
class Sync(
    private val store: SettingsStore, private val scope: CoroutineScope, private val name: () -> String,
    private val own: () -> String?,                          // adres w sieci domowej, null = poza nia
    private val listen: Int = SYNC_PORT, private val dial: Int = SYNC_PORT, private val every: Long = 60_000,
) {
    private val state = MutableStateFlow(SyncState(store.syncKey != null, joining = store.joining, peers = load()))
    val flow: StateFlow<SyncState> get() = state
    private val kick = Channel<Unit>(Channel.CONFLATED)
    private val turn = Mutex()
    private var job: Job? = null
    private var server: SyncServer? = null
    @Volatile private var search = true                      // wolno przeszukac siec, gdy znany adres nie odpowiada
    @Volatile private var anywhere = false                   // takze inna niz ta, w ktorej urzadzenia sie ostatnio widzialy
    /** Po otwarciu panelu byla juz proba polaczenia, wiec dane sa tak swieze, jak moga byc. */
    @Volatile var ready = false
        private set
    val port get() = server?.port ?: 0

    init { scope.launch { store.flow.map { listOf(it.bills, it.checks, it.waste) }.distinctUntilChanged().drop(1).collect { kick.trySend(Unit) } } }

    fun run(on: Boolean) {
        if (on == (job != null)) return
        if (!on) { job?.cancel(); job = null; serve(false); return }
        search = true
        ready = false
        job = scope.launch {
            while (true) {
                serve(store.syncKey != null && own() != null)
                if (own() != null) round()
                ready = true
                withTimeoutOrNull(every) { kick.receive() }
                delay(400)                                   // kilka zmian naraz idzie razem
            }
        }
    }

    private fun serve(on: Boolean) {
        if (on && server?.open == true) return
        server?.close()
        server = null
        val key = store.syncKey ?: return
        if (on) server = try { SyncServer(key, listen, ::answer) } catch (e: IOException) { Log.w("Suplus", "wspolne dane", e); null }
    }

    /** Zaraz, takze z szukaniem urzadzen pod nowymi adresami. Obcej sieci panel sam nie przeszukuje, tylko na zyczenie. */
    fun now(asked: Boolean) { search = true; if (asked) anywhere = true; kick.trySend(Unit) }

    /** Jedno polaczenie przed przypomnieniem, gdy panel jest zamkniety. */
    suspend fun once(limit: Long) {
        if (store.syncKey == null || own() == null) return
        search = false
        withTimeoutOrNull(limit) { scope.launch { round() }.join() }
    }

    private suspend fun round() = turn.withLock {
        val key = store.syncKey ?: return@withLock
        val peers = state.value.peers
        if (peers.isEmpty()) return@withLock
        state.update { it.copy(busy = true) }
        try {
            withContext(Dispatchers.IO) {
                var lost = false
                for (p in peers) if (!talk(p.host, key)) lost = true
                val me = own()
                if (lost && search && me != null && (anywhere || peers.any { it.host.substringBeforeLast('.') == me.substringBeforeLast('.') })) {
                    search = false
                    anywhere = false
                    for (h in neighbours(me, dial)) if (state.value.peers.none { it.host == h && System.currentTimeMillis() - it.at < 10_000 }) talk(h, key)
                }
            }
        } finally { state.update { it.copy(busy = false) } }
    }

    private fun talk(host: String, key: ByteArray): Boolean = try {
        if (store.joining) take(syncAsk(host, key, text(false), dial), host, true)
        take(syncAsk(host, key, text(true), dial), host, false)
        true
    } catch (e: IOException) { false } catch (e: JSONException) { false }

    private fun text(data: Boolean) = JSONObject().put("v", 1).put("id", store.syncId).put("n", name()).put("d", if (data) SyncFile.write(store.log) else JSONObject()).toString()

    private fun take(text: String, host: String, join: Boolean) {
        val o = JSONObject(text)
        val id = o.getString("id")
        if (id == store.syncId || store.syncKey == null) throw IOException("To ja.")
        store.merge(SyncFile.read(o.getJSONObject("d")), join)
        if (join) { store.joining = false; state.update { it.copy(joining = false) } }
        met(Peer(id, o.getString("n").take(40), host, System.currentTimeMillis()))
    }

    private fun answer(host: String, text: String): String? = try {
        if (store.joining) null else { take(text, host, false); text(true) }
    } catch (e: IOException) { null } catch (e: JSONException) { null }

    /** Adres z parowania nie ma jeszcze numeru urzadzenia, wiec prawdziwy wpis go zastepuje. */
    private fun met(p: Peer) = synchronized(this) {
        if (store.syncKey == null) return@synchronized
        state.update { s -> s.copy(peers = (s.peers.filter { it.id != p.id && it.id.isNotEmpty() } + p).sortedBy { it.name + it.id }) }
        save()
    }

    /** Klucz dla nowego urzadzenia: istniejacej grupy albo nowy. */
    fun keyToGive(fresh: ByteArray): ByteArray = store.syncKey ?: fresh

    /** Drugie urzadzenie odebralo klucz. */
    fun opened(key: ByteArray) {
        if (store.syncKey == null) { store.forgetGone(); store.syncKey = key }
        state.update { it.copy(on = true) }
        kick.trySend(Unit)
    }

    /** Klucz z urzadzenia [host]. true = wspolne dane sa juz tutaj. */
    suspend fun joined(key: ByteArray, host: String): Boolean {
        turn.withLock {
            serve(false)
            store.joining = true
            store.syncKey = key
            state.value = SyncState(on = true, joining = true, peers = listOf(Peer("", "Drugie urządzenie", host, 0)))
            save()
        }
        for (wait in listOf(300L, 1_000L, 2_000L, 3_000L)) {     // tamto urzadzenie dopiero zaczyna odpowiadac
            delay(wait)
            round()
            if (!store.joining) break
        }
        kick.trySend(Unit)
        return !store.joining
    }

    /** Dane zostaja na obu urzadzeniach, tylko przestaja sie uzgadniac. */
    fun leave() = synchronized(this) {
        store.syncKey = null
        store.joining = false
        serve(false)
        state.value = SyncState()
        save()
    }

    private fun save() { store.syncPeers = JSONArray().apply { for (p in state.value.peers) put(JSONObject().put("i", p.id).put("n", p.name).put("h", p.host).put("t", p.at)) }.toString() }
    private fun load(): List<Peer> = runCatching { JSONArray(store.syncPeers).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.map { Peer(it.getString("i"), it.getString("n"), it.getString("h"), it.getLong("t")) } }.getOrDefault(emptyList())
}
