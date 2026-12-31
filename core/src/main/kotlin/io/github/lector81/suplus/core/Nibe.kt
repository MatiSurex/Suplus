package io.github.lector81.suplus.core

import java.io.Closeable
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

/**
 * Pompa ciepla NIBE (seria F, VVM i SMO) przez bramke NibeGW, np. ESPHome z https://github.com/elupus/esphome-nibe.
 * Bramka udaje modul MODBUS40: przyjmuje zapytania po UDP, a odpowiedzi pompy odsyla temu, kto pytal w ostatniej minucie.
 */

/** Rejestry uzywane przez panel. [min], [max] = dozwolone wartosci surowe przy zapisie; bez nich rejestr jest tylko do odczytu. */
enum class NibeReg(val address: Int, val size: Size, val factor: Int = 1, val min: Int = 0, val max: Int = -1) {
    PRIORITY(43086, Size.U8), ALARM(45001, Size.S16),
    OUTDOOR(40004, Size.S16, 10), ROOM(40033, Size.S16, 10),
    HOT_WATER_TOP(40013, Size.S16, 10), HOT_WATER_LOAD(40014, Size.S16, 10),
    SUPPLY(40008, Size.S16, 10), EXTERNAL_SUPPLY(40071, Size.S16, 10), RETURN(40012, Size.S16, 10), CALCULATED_SUPPLY(43009, Size.S16, 10),
    DEGREE_MINUTES(43005, Size.S16, 10), COMPRESSOR(43136, Size.U16, 10), HEATER(43084, Size.S16, 100),
    USE_ROOM_SENSOR(47394, Size.U8),
    HEAT_OFFSET(47011, Size.S8, 1, -10, 10), ROOM_TARGET(47398, Size.S16, 10, 50, 300),
    HOT_WATER_MODE(47041, Size.S8, 1, 0, 2), LUX(48132, Size.S8, 1, 0, 4);

    enum class Size { U8, S8, U16, S16 }

    val writable get() = max >= min

    /** Wartosc surowa z najmlodszych bajtow; null = pompa nie ma tego pomiaru. */
    fun decode(lo: Int, hi: Int): Int? = when (size) {
        Size.U8 -> lo.takeIf { it != 0xFF }
        Size.S8 -> lo.toByte().toInt().takeIf { it != -0x80 }
        Size.U16 -> (hi shl 8 or lo).takeIf { it != 0xFFFF }
        Size.S16 -> (hi shl 8 or lo).toShort().toInt().takeIf { it != -0x8000 }
    }

    companion object {
        private val byAddress = entries.associateBy { it.address }
        fun at(address: Int): NibeReg? = byAddress[address]
    }
}

/** Co pompa teraz robi (rejestr PRIORITY). */
fun nibeWork(raw: Int?): String = when (raw) {
    10 -> "Czeka"
    20 -> "Grzeje wodę"
    30 -> "Ogrzewa dom"
    40, 41 -> "Grzeje basen"
    50 -> "Przełącza"
    60 -> "Chłodzi"
    else -> "—"
}

sealed interface NibeFrame {
    /** Jeden albo wiele rejestrow: adres i dwa najmlodsze bajty wartosci. */
    data class Values(val list: List<Triple<Int, Int, Int>>) : NibeFrame
    data class Written(val ok: Boolean) : NibeFrame
    data class Product(val model: String) : NibeFrame
}

object NibeProto {
    private const val MASTER = 0x5C
    private const val SLAVE = 0xC0
    private const val MODBUS40 = 0x20

    fun read(address: Int): ByteArray = request(0x69, byteArrayOf(address.toByte(), (address shr 8).toByte()))

    fun write(address: Int, size: NibeReg.Size, raw: Int): ByteArray {
        val hi = if (size == NibeReg.Size.U8 || size == NibeReg.Size.S8) 0 else raw shr 8
        return request(0x6B, byteArrayOf(address.toByte(), (address shr 8).toByte(), raw.toByte(), hi.toByte(), 0, 0))
    }

    private fun request(command: Int, data: ByteArray): ByteArray {
        val b = byteArrayOf(SLAVE.toByte(), command.toByte(), data.size.toByte()) + data
        return b + checksum(b, 0, b.size).toByte()
    }

    /** Suma XOR; 0x5C jest zarezerwowane dla poczatku ramki, wiec pompa zamienia je na 0xC5. */
    private fun checksum(b: ByteArray, from: Int, to: Int): Int {
        var x = 0
        for (i in from until to) x = x xor (b[i].toInt() and 255)
        return if (x == MASTER) 0xC5 else x
    }

    /** null = uszkodzona ramka albo taka, ktora panelu nie dotyczy. */
    fun parse(b: ByteArray, length: Int = b.size): NibeFrame? {
        fun at(i: Int) = b[i].toInt() and 255
        if (length < 6 || at(0) != MASTER || at(1) != 0 || at(2) != MODBUS40) return null
        val n = at(4)
        if (length != n + 6 || checksum(b, 1, length - 1) != at(length - 1)) return null
        // bajt 0x5C w danych jest nadawany podwojnie
        val d = ArrayList<Int>(n)
        var i = 5
        while (i < 5 + n) {
            d += at(i)
            i += if (at(i) == MASTER && i + 1 < 5 + n && at(i + 1) == MASTER) 2 else 1
        }
        return when (at(3)) {
            0x68 -> NibeFrame.Values((0..d.size - 4 step 4).map { Triple(d[it] or (d[it + 1] shl 8), d[it + 2], d[it + 3]) }.filter { it.first != 0xFFFF })
            0x6A -> if (d.size < 4) null else NibeFrame.Values(listOf(Triple(d[0] or (d[1] shl 8), d[2], d[3])))
            0x6C -> if (d.isEmpty()) null else NibeFrame.Written(d[0] != 0)
            0x6D -> if (d.size < 4) null else NibeFrame.Product(d.drop(3).map { it.toChar() }.joinToString("").trim())
            else -> null
        }
    }
}

/** Rozmowa z bramka. Metody read i write czekaja na odpowiedz, wiec wolac je z jednego watku w tle; close mozna z kazdego. */
class NibeLink(host: String, private val readPort: Int = 9999, private val writePort: Int = 10000, private val timeout: Int = 5000, private val onFrame: (NibeFrame) -> Unit) : Closeable {
    private val gateway: InetAddress = InetAddress.getByName(host)
    private val socket = DatagramSocket()
    private val buffer = ByteArray(512)

    /** true = pompa odpowiedziala na to pytanie. Sama wartosc trafia do onFrame. */
    fun read(r: NibeReg): Boolean {
        send(NibeProto.read(r.address), readPort)
        return await { f -> (f is NibeFrame.Values && f.list.any { it.first == r.address }).takeIf { it } } ?: false
    }

    /** true = przyjete, false = pompa odmowila, null = brak odpowiedzi. */
    fun write(r: NibeReg, raw: Int): Boolean? {
        require(r.writable && raw in r.min..r.max) { "niedozwolony zapis ${r.name} = $raw" }
        send(NibeProto.write(r.address, r.size, raw), writePort)
        return await { (it as? NibeFrame.Written)?.ok }
    }

    private fun send(b: ByteArray, port: Int) = socket.send(DatagramPacket(b, b.size, gateway, port))

    private fun <R : Any> await(match: (NibeFrame) -> R?): R? {
        val end = System.nanoTime() + timeout * 1_000_000L
        while (true) {
            val left = ((end - System.nanoTime()) / 1_000_000).toInt()
            if (left <= 0) return null
            socket.soTimeout = left
            val p = DatagramPacket(buffer, buffer.size)
            try { socket.receive(p) } catch (e: SocketTimeoutException) { return null }
            if (p.address != gateway) continue
            val f = NibeProto.parse(buffer, p.length) ?: continue
            onFrame(f)
            match(f)?.let { return it }
        }
    }

    override fun close() = socket.close()
}

enum class PumpLink { OFF, CONNECTING, OK, SILENT }

/** Stan pompy dla ekranu. Wartosci sa surowe; [get] przelicza je na jednostki. */
data class PumpState(val link: PumpLink = PumpLink.OFF, val model: String = "", val raw: Map<NibeReg, Int> = emptyMap(), val busy: NibeReg? = null, val error: String = "") {
    operator fun get(r: NibeReg): Double? = if (link == PumpLink.OK) raw[r]?.let { it.toDouble() / r.factor } else null
    val alarm: Int get() = if (link == PumpLink.OK) raw[NibeReg.ALARM] ?: 0 else 0
    /** Temperature pokojowa mozna zadac tylko wtedy, gdy pompa korzysta z czujnika pokojowego. */
    val byRoom: Boolean get() = this[NibeReg.USE_ROOM_SENSOR] == 1.0 && raw[NibeReg.ROOM_TARGET] != null

    fun with(f: NibeFrame): PumpState = when (f) {
        is NibeFrame.Product -> copy(model = f.model)
        is NibeFrame.Written -> this
        is NibeFrame.Values -> {
            val next = raw.toMutableMap()
            for ((address, lo, hi) in f.list) NibeReg.at(address)?.let { r -> r.decode(lo, hi).let { if (it == null) next.remove(r) else next[r] = it } }
            copy(raw = next)
        }
    }
}

/** Kolejnosc odpytywania. Rejestr, ktorego ten model nie ma, jest po trzech probach pomijany, zeby nie opoznial pozostalych. */
class NibePlan {
    private val misses = HashMap<NibeReg, Int>()
    private var silent = 0
    /** Zadna z ostatnich prob sie nie udala: to nie brak rejestru, tylko brak lacznosci. */
    val lost get() = silent >= 3

    fun round(): List<NibeReg> = NibeReg.entries.filter { (misses[it] ?: 0) < 3 }

    fun result(r: NibeReg, ok: Boolean) {
        if (ok) { misses.remove(r); silent = 0; return }
        silent++
        if (silent == 1) misses[r] = (misses[r] ?: 0) + 1        // pojedyncza cisza dotyczy rejestru, a seria calej bramki
    }
}

/** "192.168.1.50" albo "bramka.local"; pusty tekst = nieprawidlowy adres. */
fun hostOnly(s: String): String = cleanHost(s).takeIf { h -> h.isNotEmpty() && h.all { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' } }.orEmpty()

/** Nie udalo sie polaczyc: powod do pokazania na ekranie. */
fun nibeError(e: IOException): String = if (e is java.net.UnknownHostException) "Nie znaleziono bramki o tym adresie." else "Brak połączenia z siecią domową."
