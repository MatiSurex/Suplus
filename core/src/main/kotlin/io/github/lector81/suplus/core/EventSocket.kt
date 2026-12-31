package io.github.lector81.suplus.core

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Konsola odmowila nasluchu: zly klucz albo brak takiej uslugi. */
class SocketRefused(val code: Int) : IOException("kod $code")

/**
 * WebSocket do urzadzenia w sieci domowej: tylko odbiera teksty. Certyfikat sprawdza [TlsConnector] przed wyslaniem klucza API.
 * Gdy przez [quietMs] nic nie przychodzi, pyta „ping”; druga cisza z rzedu oznacza zerwane polaczenie.
 */
class EventSocket private constructor(private val c: Connection) : AutoCloseable {
    private val input = c.input.buffered()
    private val random = SecureRandom()

    /** Czeka na nastepny tekst; null = druga strona zakonczyla rozmowe. */
    fun next(): String? {
        val text = ByteArrayOutputStream()
        var waiting = false
        while (true) {
            // przerwa w ciszy moze wypasc tylko przed ramka; w srodku ramki cisza jest bledem
            val first = try { input.read() } catch (e: SocketTimeoutException) {
                if (waiting) throw IOException("cisza na łączu", e)
                waiting = true
                send(9, ByteArray(0))
                -2
            }
            if (first == -2) continue
            waiting = false
            if (first < 0) return null
            val size = byte()
            if (size and 0x80 != 0) throw IOException("niezrozumiała ramka")
            val length = when (val n = size and 0x7f) { 126 -> number(2); 127 -> number(8); else -> n.toLong() }
            if (length < 0 || length + text.size() > MAX) throw IOException("za duża wiadomość")
            val body = ByteArray(length.toInt())
            var at = 0
            while (at < body.size) { val n = input.read(body, at, body.size - at); if (n < 0) throw EOFException("przerwana wiadomość"); at += n }
            when (first and 0x0f) {
                0, 1, 2 -> { text.write(body); if (first and 0x80 != 0) return String(text.toByteArray()) }
                8 -> return null
                9 -> send(10, body)
            }
        }
    }

    private fun byte(): Int = input.read().also { if (it < 0) throw EOFException("przerwana wiadomość") }
    private fun number(bytes: Int): Long { var v = 0L; repeat(bytes) { v = v shl 8 or byte().toLong() }; return v }

    /** Krotka ramka sterujaca; od klienta zawsze zamaskowana. */
    private fun send(kind: Int, body: ByteArray) {
        val data = body.take(125)
        val mask = ByteArray(4).also(random::nextBytes)
        c.output.write(byteArrayOf((0x80 or kind).toByte(), (0x80 or data.size).toByte()) + mask + ByteArray(data.size) { (data[it].toInt() xor mask[it % 4].toInt()).toByte() })
        c.output.flush()
    }

    override fun close() = c.close()

    companion object {
        private const val MAX = 1_000_000

        fun open(pins: PinStore, host: String, port: Int, path: String, headers: Map<String, String>, quietMs: Int = 90_000): EventSocket {
            require((headers.values + path + host).all { v -> v.all { it in ' '..'~' } }) { "niedozwolony znak" }
            val c = TlsConnector(pins, port, quietMs).open(host)
            try {
                val key = Base64.getEncoder().encodeToString(ByteArray(16).also { SecureRandom().nextBytes(it) })
                val head = StringBuilder("GET $path HTTP/1.1\r\nHost: $host\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: $key\r\n")
                for ((k, v) in headers) head.append("$k: $v\r\n")
                c.output.write(head.append("\r\n").toString().toByteArray(Charsets.ISO_8859_1))
                c.output.flush()
                val out = EventSocket(c)
                val lines = generateSequence { line(out.input).ifEmpty { null } }.toList()
                val code = lines.firstOrNull()?.split(' ')?.getOrNull(1)?.toIntOrNull() ?: throw IOException("niezrozumiała odpowiedź")
                if (code != 101) throw SocketRefused(code)
                val accept = lines.firstOrNull { it.startsWith("sec-websocket-accept:", ignoreCase = true) }?.substringAfter(':')?.trim()
                if (accept != answer(key)) throw IOException("niezrozumiała odpowiedź")
                return out
            } catch (e: Exception) {
                runCatching { c.close() }
                throw e
            }
        }

        fun answer(key: String): String = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()))

        private fun line(s: InputStream): String {
            val b = StringBuilder()
            while (true) {
                val c = s.read()
                if (c < 0) throw EOFException("przerwana odpowiedź")
                if (c == '\n'.code) return b.toString().trimEnd('\r')
                if (b.length > 8000) throw IOException("niezrozumiała odpowiedź")
                b.append(c.toChar())
            }
        }
    }
}
