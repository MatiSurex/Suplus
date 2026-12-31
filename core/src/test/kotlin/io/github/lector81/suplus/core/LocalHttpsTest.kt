package io.github.lector81.suplus.core

import java.io.IOException
import java.net.ServerSocket
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LocalHttpsTest {
    private val pins = HashMap<String, String>()
    private val store = object : PinStore {
        override fun get(host: String) = pins[host]
        override fun set(host: String, pin: String) { pins[host] = pin }
    }
    private val asked = ArrayList<String>()

    private fun server(cert: String, answer: String): ServerSocket {
        val ks = KeyStore.getInstance("PKCS12").apply { load(LocalHttpsTest::class.java.getResourceAsStream("/$cert.p12"), "tajne123".toCharArray()) }
        val km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ks, "tajne123".toCharArray()) }
        val s = SSLContext.getInstance("TLS").apply { init(km.keyManagers, null, null) }.serverSocketFactory.createServerSocket(0)
        thread(isDaemon = true) {
            while (true) {
                val c = try { s.accept() } catch (_: IOException) { break }
                runCatching {
                    val r = c.getInputStream().bufferedReader()
                    val lines = generateSequence { r.readLine()?.takeIf { it.isNotEmpty() } }.toList()
                    if (lines.isNotEmpty()) synchronized(asked) { asked += lines.joinToString("|") }
                    c.getOutputStream().write(answer.toByteArray())
                    c.close()
                }
            }
        }
        return s
    }

    @Test
    fun kluczApiTylkoDoZnanejKonsoli() {
        val a = server("a", "HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\n[]")
        val r = LocalHttps(store, a.localPort).get("localhost", "/x", mapOf("X-API-KEY" to "tajny"))
        assertEquals(200 to "[]", r.code to String(r.body))
        assertEquals("GET /x HTTP/1.1|Host: localhost|Connection: close|X-API-KEY: tajny", synchronized(asked) { asked.single() })
        assertFailsWith<CertificateChangedException> { LocalHttps(store, server("b", "").localPort).get("localhost", "/x", mapOf("X-API-KEY" to "tajny")) }
        assertEquals(1, synchronized(asked) { asked.size })  // do obcego certyfikatu nic nie wyslano
    }

    @Test
    fun rodzajeOdpowiedzi() {
        fun read(s: String) = LocalHttps.read(s.byteInputStream()).let { it.code to String(it.body) }
        assertEquals(200 to "abcde", read("HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n3\r\nabc\r\n2;x=1\r\nde\r\n0\r\n\r\n"))
        assertEquals(401 to "nie", read("HTTP/1.1 401 Unauthorized\r\n\r\nnie"))
        assertFailsWith<IOException> { read("HTTP/1.1 200 OK\r\nContent-Length: 9\r\n\r\nabc") }
        assertFailsWith<IOException> { read("HTTP/1.1 200 OK\r\nContent-Length: 999999999\r\n\r\n") }
        assertFailsWith<IOException> { read("cos innego\r\n\r\n") }
    }

    @Test
    fun bezWstrzykiwaniaNaglowkow() {
        val a = server("a", "HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n")
        assertFailsWith<IllegalArgumentException> { LocalHttps(store, a.localPort).get("localhost", "/", mapOf("X-API-KEY" to "a\r\nX: b")) }
    }
}
