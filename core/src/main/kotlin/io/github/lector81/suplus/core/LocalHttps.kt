package io.github.lector81.suplus.core

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream

/** Odpowiedz serwera w sieci domowej. */
class LocalReply(val code: Int, val body: ByteArray)

/**
 * Zapytanie do urzadzenia w sieci domowej, ktore ma wlasny certyfikat, np. konsoli UniFi. Klucz certyfikatu jest zapamietywany
 * i sprawdzany przez [TlsConnector] przed wyslaniem naglowkow, wiec klucz API nie trafi do podstawionego urzadzenia.
 */
class LocalHttps(pins: PinStore, port: Int = 443) {
    private val tls = TlsConnector(pins, port, READ_TIMEOUT)

    fun get(host: String, path: String, headers: Map<String, String>): LocalReply = ask("GET", host, path, headers, null)
    fun post(host: String, path: String, headers: Map<String, String>, json: String): LocalReply = ask("POST", host, path, headers, json.toByteArray())

    private fun ask(method: String, host: String, path: String, headers: Map<String, String>, body: ByteArray?): LocalReply = tls.open(host).use { c ->
        require((headers.values + path + host).all { v -> v.all { it in ' '..'~' } }) { "niedozwolony znak" }
        val head = StringBuilder("$method $path HTTP/1.1\r\nHost: $host\r\nConnection: close\r\n")
        for ((k, v) in headers) head.append("$k: $v\r\n")
        if (body != null) head.append("Content-Type: application/json\r\nContent-Length: ${body.size}\r\n")
        c.output.write(head.append("\r\n").toString().toByteArray(Charsets.ISO_8859_1))
        if (body != null) c.output.write(body)
        c.output.flush()
        read(c.input.buffered())
    }

    companion object {
        private const val READ_TIMEOUT = 10_000
        private const val MAX = 12_000_000

        fun read(s: InputStream): LocalReply {
            val code = line(s).split(' ').getOrNull(1)?.toIntOrNull() ?: throw IOException("niezrozumiała odpowiedź")
            var length = -1
            var chunked = false
            while (true) {
                val l = line(s)
                if (l.isEmpty()) break
                val value = l.substringAfter(':', "").trim()
                when (l.substringBefore(':').lowercase()) {
                    "content-length" -> length = value.toIntOrNull() ?: throw IOException("niezrozumiała odpowiedź")
                    "transfer-encoding" -> chunked = value.lowercase().endsWith("chunked")
                }
            }
            val out = ByteArrayOutputStream()
            if (chunked) while (true) {
                val n = line(s).substringBefore(';').trim().toIntOrNull(16) ?: throw IOException("niezrozumiała odpowiedź")
                if (n == 0) break
                copy(s, out, n)
                line(s)
            } else if (length >= 0) copy(s, out, length)
            else {
                val buf = ByteArray(8192)
                while (true) { val n = s.read(buf); if (n < 0) break; out.write(buf, 0, n); check(out.size()) }
            }
            return LocalReply(code, out.toByteArray())
        }

        private fun check(size: Int) { if (size !in 0..MAX) throw IOException("za duża odpowiedź") }

        private fun copy(s: InputStream, out: ByteArrayOutputStream, count: Int) {
            if (count < 0 || count > MAX - out.size()) throw IOException("za duża odpowiedź")
            val buf = ByteArray(8192)
            var left = count
            while (left > 0) {
                val n = s.read(buf, 0, minOf(left, buf.size))
                if (n < 0) throw EOFException("przerwana odpowiedź")
                out.write(buf, 0, n)
                left -= n
            }
        }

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
