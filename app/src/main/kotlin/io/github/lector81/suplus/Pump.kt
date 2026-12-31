package io.github.lector81.suplus

import io.github.lector81.suplus.core.NibeLink
import io.github.lector81.suplus.core.NibePlan
import io.github.lector81.suplus.core.NibeReg
import io.github.lector81.suplus.core.PumpLink
import io.github.lector81.suplus.core.PumpState
import io.github.lector81.suplus.core.nibeError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.coroutineContext

/** Pompa ciepla NIBE: odpytuje bramke, gdy panel jest na ekranie, i po kolei wysyla zmiany. Metody wolac na glownym watku. */
class PumpSource(private val store: SettingsStore, private val scope: CoroutineScope, private val say: (String) -> Unit, private val onAlarm: (Int) -> Unit) {
    private class Order(val reg: NibeReg, val raw: Int)

    private val state = MutableStateFlow(PumpState())
    val flow: StateFlow<PumpState> get() = state
    private var orders = Channel<Order>(4)
    private var job: Job? = null
    private var on = false
    private var place = ""

    fun run(start: Boolean) {
        if (on == start) return
        on = start
        restart()
    }

    fun changed() { if (place != store.value.pumpHost) restart() }

    private fun restart() {
        job?.cancel()
        orders = Channel(4)                                  // polecenia sprzed przerwy nie moga wykonac sie pozniej
        place = store.value.pumpHost
        val host = place
        state.value = PumpState(if (on && host.isNotEmpty()) PumpLink.CONNECTING else PumpLink.OFF)
        if (!on || host.isEmpty()) return
        val queue = orders
        job = scope.launch { withContext(Dispatchers.IO) { talk(host, queue) } }
    }

    fun set(reg: NibeReg, raw: Int) {
        if (!reg.writable || raw !in reg.min..reg.max) return
        if (state.value.link != PumpLink.OK) return say("Pompa ciepła nie odpowiada, nic nie wysłano.")
        if (state.value.busy != null) return say("Poczekaj, aż pompa potwierdzi poprzednią zmianę.")
        if (orders.trySend(Order(reg, raw)).isSuccess) state.update { it.copy(busy = reg) }
    }

    private suspend fun talk(host: String, queue: Channel<Order>) {
        val here = coroutineContext
        while (true) {
            try {
                var heard = 0L
                NibeLink(host) { f ->
                    heard = System.nanoTime()
                    if (here.isActive) state.update { it.with(f).copy(link = PumpLink.OK, error = "") }
                }.use { link ->
                    val plan = NibePlan()
                    while (true) {
                        for (r in plan.round()) {
                            queue.tryReceive().getOrNull()?.let { send(link, it) }
                            here.ensureActive()
                            val ok = link.read(r)
                            here.ensureActive()
                            plan.result(r, ok)
                            if (ok && r == NibeReg.ALARM) alarm(state.value.raw[r] ?: 0)
                            if (plan.lost && System.nanoTime() - heard > SILENCE) state.update { it.copy(link = PumpLink.SILENT, error = "Bramka albo pompa nie odpowiada.") }
                            delay(GAP)
                        }
                        for (i in 0 until ROUND) {
                            queue.tryReceive().getOrNull()?.let { send(link, it) }
                            delay(200)
                        }
                    }
                }
            } catch (e: IOException) {
                here.ensureActive()
                while (queue.tryReceive().isSuccess) Unit         // niewyslane polecenie przepada, zamiast wykonac sie po powrocie sieci
                state.update { it.copy(link = PumpLink.SILENT, error = nibeError(e), busy = null) }
                delay(RETRY)
            }
        }
    }

    private suspend fun send(link: NibeLink, o: Order) {
        val done = try { link.write(o.reg, o.raw).also { if (it == true) link.read(o.reg) } } finally { state.update { it.copy(busy = null) } }
        withContext(Dispatchers.Main) {
            when (done) {
                true -> say("Pompa przyjęła zmianę.")
                false -> say("Pompa odrzuciła zmianę.")
                null -> say("Brak potwierdzenia z pompy. Sprawdź, czy zmiana weszła.")
            }
        }
    }

    /** O kazdym alarmie panel mowi raz, takze po ponownym uruchomieniu. */
    private suspend fun alarm(now: Int) {
        if (now == store.pumpAlarm) return
        store.pumpAlarm = now
        if (now != 0) withContext(Dispatchers.Main) { onAlarm(now) }
    }

    private companion object {
        const val GAP = 100L
        const val ROUND = 50                                 // po 200 ms; bramka zapomina o panelu po minucie ciszy
        const val RETRY = 10_000L
        const val SILENCE = 30_000_000_000L
    }
}
