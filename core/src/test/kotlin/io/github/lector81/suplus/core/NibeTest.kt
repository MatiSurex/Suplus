package io.github.lector81.suplus.core

import java.net.DatagramPacket
import java.net.DatagramSocket
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ramki nagrane z prawdziwych pomp. */
class NibeTest {
    private fun hex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
    private val broadcast = "5c00206850449c9600489c49014c9c21014d9cb4014e9c8d014f9c2401509c0d01619ce400fda700004ea80a0080a80000ada90000afa9000004bc000067be0000a3b7fd0063bef6006d9cec006e9c0101eeac4600fb"

    @Test
    fun zapytania() {
        assertEquals("c069023930a2", NibeProto.read(12345).hex())
        val w = NibeProto.write(47011, NibeReg.Size.S8, -3)
        assertEquals("c06b06a3b7fd000000", w.hex().dropLast(2))
        assertEquals(w.dropLast(1).fold(0) { a, b -> a xor (b.toInt() and 255) }, w.last().toInt() and 255)
        assertEquals("c06b0626b9d7000000", NibeProto.write(47398, NibeReg.Size.S16, 215).hex().dropLast(2))
    }

    @Test
    fun paczkaRejestrow() {
        val s = PumpState(PumpLink.OK).with(NibeProto.parse(hex(broadcast))!!)
        assertEquals(15.0, s[NibeReg.OUTDOOR])
        assertEquals(43.6, s[NibeReg.HOT_WATER_TOP])
        assertEquals(22.8, s[NibeReg.ROOM])
        assertEquals(-3.0, s[NibeReg.HEAT_OFFSET])
        assertEquals("Czeka", nibeWork(s.raw[NibeReg.PRIORITY]))
        assertNull(s[NibeReg.ROOM_TARGET])
    }

    @Test
    fun podwojnyBajtIUszkodzenia() {
        assertEquals(NibeFrame.Values(listOf(Triple(40015, 0x5C, 0))), NibeProto.parse(hex("5c00206a074f9c5c5c002c00b2")))
        assertNull(NibeProto.parse(hex("5c00206a060cb901000000f9")))
        assertNull(NibeProto.parse(hex("5c00206a060cb90100")))
        assertNull(NibeProto.parse(hex("5c41c9f7007f06")))
        assertNull(NibeProto.parse(ByteArray(0)))
        // suma kontrolna 0x5C nadana jako 0xC5
        assertTrue(NibeProto.parse(hex("5c00206850449c2d00489cf4014c9c56014d9cf8014e9cc4014f9c4b00509c2800619cef00fda700004ea80a0080a80000ada90000afa9000004bc000067be0000a3b7010063befd006d9cf8006e9cff00eeacc800c5")) is NibeFrame.Values)
        assertEquals(NibeFrame.Product("F1155-16"), NibeProto.parse(hex("5c00206d0b0124e346313135352d3136ec")))
        assertEquals(NibeFrame.Written(false), NibeProto.parse(hex("5c00206c01004d")))
    }

    @Test
    fun brakCzujnikaIBrakLacznosci() {
        assertNull(NibeReg.ROOM.decode(0, 0x80))
        assertEquals(-24, NibeReg.OUTDOOR.decode(0xE8, 0xFF))
        val s = PumpState(PumpLink.OK, raw = mapOf(NibeReg.OUTDOOR to -24, NibeReg.ALARM to 7))
        assertEquals(-2.4, s[NibeReg.OUTDOOR])
        assertEquals(7, s.alarm)
        assertNull(s.copy(link = PumpLink.SILENT)[NibeReg.OUTDOOR])
    }

    @Test
    fun planPomijaBrakujaceRejestry() {
        val p = NibePlan()
        repeat(3) { for (r in p.round()) p.result(r, r != NibeReg.COMPRESSOR) }
        assertTrue(NibeReg.COMPRESSOR !in p.round() && NibeReg.HEATER in p.round() && !p.lost)
        repeat(10) { for (r in p.round()) p.result(r, false) }
        assertTrue(p.lost)
        assertTrue(p.round().size > 10)                      // cisza calej bramki nie skresla rejestrow
    }

    /** Udawana bramka: odpowiada z portu odczytu, tak jak ESPHome, takze na zapis. */
    @Test
    fun rozmowaZBramka() {
        val read = DatagramSocket()
        val write = DatagramSocket()
        val got = ArrayList<String>()
        fun serve(s: DatagramSocket, answer: () -> List<String>) = thread(isDaemon = true) {
            runCatching {
                while (true) {
                    val p = DatagramPacket(ByteArray(64), 64)
                    s.receive(p)
                    synchronized(got) { got += p.data.copyOf(p.length).hex() }
                    for (a in answer()) hex(a).let { read.send(DatagramPacket(it, it.size, p.socketAddress)) }
                }
            }
        }
        serve(read) { listOf("00", broadcast) }
        serve(write) { listOf("5c00206c01014c") }
        var s = PumpState(PumpLink.OK)
        NibeLink("127.0.0.1", read.localPort, write.localPort, 500) { s = s.with(it) }.use { l ->
            assertTrue(l.read(NibeReg.OUTDOOR))
            assertEquals(15.0, s[NibeReg.OUTDOOR])
            assertEquals(false, l.read(NibeReg.ROOM_TARGET))
            assertEquals(true, l.write(NibeReg.HEAT_OFFSET, 2))
            assertFailsWith<IllegalArgumentException> { l.write(NibeReg.HEAT_OFFSET, 11) }
            assertFailsWith<IllegalArgumentException> { l.write(NibeReg.OUTDOOR, 1) }
        }
        assertEquals(3, synchronized(got) { got.size })
        read.close()
        write.close()
    }

    @Test
    fun adres() {
        assertEquals("192.168.1.50", hostOnly(" http://192.168.1.50:9999/ "))
        assertEquals("nibe.local", hostOnly("nibe.local"))
        assertEquals("", hostOnly("zla nazwa"))
    }
}
