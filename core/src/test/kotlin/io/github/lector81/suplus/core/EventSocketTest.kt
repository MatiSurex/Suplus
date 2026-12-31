package io.github.lector81.suplus.core

import java.io.IOException
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class EventSocketTest {
    private val pins = HashMap<String, String>()
    private val store = object : PinStore {
        override fun get(host: String) = pins[host]
        override fun set(host: String, pin: String) { pins[host] = pin }
    }

    private fun serve(talk: (List<String>, java.io.InputStream, java.io.OutputStream) -> Unit): Int {
        val ks = KeyStore.getInstance("PKCS12").apply { load(EventSocketTest::class.java.getResourceAsStream("/a.p12"), "tajne123".toCharArray()) }
        val km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ks, "tajne123".toCharArray()) }
        val s = SSLContext.getInstance("TLS").apply { init(km.keyManagers, null, null) }.serverSocketFactory.createServerSocket(0)
        thread(isDaemon = true) {
            runCatching {
                s.accept().use { c ->
                    val input = c.getInputStream()
                    val lines = generateSequence { buildString { while (true) { val b = input.read(); if (b < 0 || b == 10) break; if (b != 13) append(b.toChar()) } }.ifEmpty { null } }.toList()
                    talk(lines, input, c.getOutputStream())
                }
            }
        }
        return s.localPort
    }
    private fun open(port: Int, quiet: Int = 5000) = EventSocket.open(store, "localhost", port, "/x", mapOf("X-API-KEY" to "tajny"), quiet)
    private fun hello(lines: List<String>) = "HTTP/1.1 101 Switching Protocols\r\nSec-WebSocket-Accept: ${EventSocket.answer(lines.first { it.startsWith("Sec-WebSocket-Key: ") }.substringAfter(": "))}\r\n\r\n".toByteArray()
    private fun bytes(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }

    /** Przyklad z RFC 6455. */
    @Test
    fun podpis() = assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=", EventSocket.answer("dGhlIHNhbXBsZSBub25jZQ=="))

    @Test
    fun ramki() {
        val long = "x".repeat(70_000)
        val port = serve { lines, input, out ->
            check("X-API-KEY: tajny" in lines)
            // „Hello” w dwoch kawalkach z pingiem w srodku
            out.write(hello(lines) + bytes(0x01, 3) + "Hel".toByteArray() + bytes(0x89, 1, 7) + bytes(0x80, 2) + "lo".toByteArray())
            out.write(bytes(0x81, 127, 0, 0, 0, 0, 0, 1, 0x11, 0x70) + long.toByteArray())
            out.flush()
            val pong = ByteArray(7).also { java.io.DataInputStream(input).readFully(it) }
            val ok = pong[0] == 0x8a.toByte() && pong[1] == 0x81.toByte() && (pong[6].toInt() xor pong[2].toInt()) == 7
            out.write(bytes(0x81, 1, if (ok) 'T'.code else 'N'.code, 0x88, 0))
            out.flush()
        }
        open(port).use { assertEquals(listOf("Hello", long, "T", null), List(4) { _ -> it.next() }) }
    }

    @Test
    fun cisza() {
        val port = serve { lines, input, out ->
            out.write(hello(lines)); out.flush()
            java.io.DataInputStream(input).readFully(ByteArray(6))                // ping klienta
            out.write(bytes(0x8a, 0, 0x81, 2) + "ok".toByteArray()); out.flush()
            Thread.sleep(10_000)
        }
        open(port, 300).use { s ->
            assertEquals("ok", s.next())
            assertFailsWith<IOException> { s.next() }                             // na drugi ping nikt nie odpowiada
        }
    }

    @Test
    fun odmowa() {
        val port = serve { _, _, out -> out.write("HTTP/1.1 401 Unauthorized\r\n\r\n".toByteArray()); out.flush() }
        assertEquals(401, assertFailsWith<SocketRefused> { open(port) }.code)
    }
}
