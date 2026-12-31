package io.github.lector81.suplus

import android.graphics.Bitmap
import android.os.Looper
import io.github.lector81.suplus.core.NibeReg
import io.github.lector81.suplus.core.PumpLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.ServerSocket
import java.security.KeyStore
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import kotlin.concurrent.thread

/** Prawdziwa rozmowa po sieci lokalnej z udawana bramka pompy i udawana konsola UniFi. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)                      // serwer Conscrypt nie dziala pod Java 21
@Config(sdk = [34], application = android.app.Application::class)
class SiecTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val store = SettingsStore(RuntimeEnvironment.getApplication())
    private val open = ArrayList<Closeable>()

    @After fun koniec() { scope.cancel(); open.forEach { it.close() } }

    private fun waitFor(what: String, ok: () -> Boolean) {
        val end = System.nanoTime() + 20_000_000_000L
        while (!ok()) {
            assertTrue("za dlugo: $what", System.nanoTime() < end)
            Thread.sleep(10)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))
        }
    }

    @Test
    fun pompa() {
        val home = InetAddress.getByName("127.0.0.1")
        val read = DatagramSocket(9999, home).also { open += it }
        val write = DatagramSocket(10000, home).also { open += it }
        val values = ConcurrentHashMap(mapOf(43086 to 30, 45001 to 0, 40004 to 0xFFE8, 47011 to 0))
        val writes = CopyOnWriteArrayList<String>()
        fun frame(cmd: Int, vararg d: Int): ByteArray {
            val body = listOf(0, 0x20, cmd, d.size) + d.toList()
            return (listOf(0x5C) + body + body.reduce { a, b -> a xor b }).map { it.toByte() }.toByteArray()
        }
        fun serve(s: DatagramSocket, answer: (IntArray) -> ByteArray?) = thread(isDaemon = true) {
            runCatching {
                while (true) {
                    val p = DatagramPacket(ByteArray(64), 64)
                    s.receive(p)
                    answer(IntArray(p.length) { p.data[it].toInt() and 255 })?.let { read.send(DatagramPacket(it, it.size, p.socketAddress)) }
                }
            }
        }
        // rejestry spoza listy pompa podaje jako „brak pomiaru”
        serve(read) { b -> val a = b[3] or (b[4] shl 8); val v = values[a] ?: 0x8000; frame(0x6A, b[3], b[4], v and 255, v shr 8, 0, 0) }
        serve(write) { b -> val a = b[3] or (b[4] shl 8); writes += "$a ${b[5]}"; values[a] = b[5]; frame(0x6C, 1) }

        val said = ArrayList<String>()
        val alarms = ArrayList<Int>()
        store.update { it.copy(pumpHost = "127.0.0.1") }
        val pump = PumpSource(store, scope, { said += it }, { alarms += it })
        pump.set(NibeReg.HEAT_OFFSET, 1)
        assertEquals("Pompa ciepła nie odpowiada, nic nie wysłano.", said.single())
        pump.run(true)
        waitFor("odczyt") { pump.flow.value.raw[NibeReg.HEAT_OFFSET] == 0 && pump.flow.value[NibeReg.OUTDOOR] == -2.4 }
        assertEquals(PumpLink.OK, pump.flow.value.link)
        pump.set(NibeReg.HEAT_OFFSET, -3)
        pump.set(NibeReg.LUX, 4)                                                  // poprzednia zmiana czeka na odpowiedz
        waitFor("zapis") { "Pompa przyjęła zmianę." in said }
        assertEquals(-3, pump.flow.value.raw[NibeReg.HEAT_OFFSET])
        assertEquals(listOf("47011 253"), writes.toList())
        values[45001] = 183
        waitFor("alarm") { alarms.isNotEmpty() }
        assertEquals(listOf(183), alarms)
        pump.run(false)
        assertEquals(PumpLink.OFF, pump.flow.value.link)
    }

    @Test
    fun kamery() {
        val png = ByteArrayOutputStream().also { Bitmap.createBitmap(32, 18, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val list = """[{"id":"aa","state":"CONNECTED","name":"Podjazd"},{"id":"bb","state":"DISCONNECTED","name":"Ogród"}]"""
        val asked = CopyOnWriteArrayList<String>()
        val ks = KeyStore.getInstance("PKCS12").apply { File("../core/src/test/resources/a.p12").inputStream().use { load(it, "tajne123".toCharArray()) } }
        val km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ks, "tajne123".toCharArray()) }
        val s: ServerSocket = SSLContext.getInstance("TLS").apply { init(km.keyManagers, null, null) }.serverSocketFactory.createServerSocket(0).also { open += it }
        thread(isDaemon = true) {
            while (true) {
                val c = try { s.accept() } catch (e: java.io.IOException) { break }
                runCatching {
                    val r = c.getInputStream().bufferedReader()
                    val head = generateSequence { r.readLine()?.takeIf { it.isNotEmpty() } }.toList()
                    val path = head[0].split(' ')[1]
                    val post = head[0].startsWith("POST")
                    if (post) CharArray(head.first { it.startsWith("Content-Length") }.substringAfter(": ").toInt()).also { r.read(it); asked += "POST " + String(it) } else asked += path
                    val (code, body) = if ("X-API-KEY: dobry" !in head) 401 to ByteArray(0) else 200 to when { path.endsWith("/cameras") -> list.toByteArray(); post -> (if ("medium" in asked.last()) """{"medium":"rtsps://10.9.9.9:7441/abc?enableSrtp"}""" else "{}").toByteArray(); path.endsWith("rtsps-stream") -> """{"low":null}""".toByteArray(); else -> png }
                    c.getOutputStream().apply { write("HTTP/1.1 $code X\r\nContent-Length: ${body.size}\r\n\r\n".toByteArray()); write(body); flush() }
                    c.close()
                }
            }
        }
        val cameras = CameraSource(store, scope)
        cameras.visible(true)
        store.update { it.copy(camHost = "localhost:${s.localPort}", camKey = "zly") }
        cameras.changed()
        assertEquals(0, asked.size)                                               // nikt nie patrzy, nic nie jest pobierane
        cameras.view("")
        waitFor("odmowa") { cameras.flow.value.error == "Konsola nie przyjęła klucza API." }
        store.update { it.copy(camKey = "dobry") }
        cameras.changed()
        waitFor("obraz") { "aa" in cameras.flow.value.shots }
        assertEquals("", cameras.flow.value.error)
        assertEquals(32, cameras.flow.value.shots.getValue("aa").image.width)
        assertEquals(false, asked.any { "/bb/" in it })                            // wylaczonej kamery nie pytamy
        assertEquals(mapOf("aa" to "rtsps://localhost:7441/abc"), cameras.flow.value.streams)
        assertEquals(listOf("low", "medium"), asked.filter { it.startsWith("POST") }.map { it.substringAfter(":[\"").substringBefore('"') })   // tej jakosci kamera nie ma, wiec nastepna
        cameras.playing("aa", true)                                               // film idzie: zdjecia nie sa potrzebne
        waitFor("cisza") { val n = asked.size; repeat(30) { Thread.sleep(20); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) }; n == asked.size }
        cameras.failed("aa", "przerwa")
        assertEquals("przerwa", cameras.flow.value.trouble["aa"])
        assertEquals(emptyMap<String, String>(), cameras.flow.value.streams)
        val before = asked.size
        waitFor("zdjecia po awarii filmu") { asked.drop(before).any { "snapshot" in it } }
        cameras.view("aa")
        waitFor("z bliska") { asked.any { it.endsWith("/cameras/aa/snapshot?highQuality=true") } }
        cameras.view(null)
        waitFor("ostatnie zapytanie") { val n = asked.size; Thread.sleep(700); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1)); n == asked.size }

        // inny certyfikat: panel przestaje pytac, dopoki uzytkownik go nie potwierdzi
        store.set("unifi:localhost", "inny")
        cameras.view("")
        waitFor("certyfikat") { cameras.flow.value.changed }
        val n = asked.size
        cameras.trust()
        waitFor("po potwierdzeniu") { cameras.flow.value.shots.isNotEmpty() && asked.size > n }
    }

    /** Ruch z konsoli: ta sama wiadomosc liczy sie raz, a po zerwaniu nasluch wraca. */
    @Test
    fun ruchZKonsoli() {
        val ks = KeyStore.getInstance("PKCS12").apply { File("../core/src/test/resources/a.p12").inputStream().use { load(it, "tajne123".toCharArray()) } }
        val km = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ks, "tajne123".toCharArray()) }
        val s = SSLContext.getInstance("TLS").apply { init(km.keyManagers, null, null) }.serverSocketFactory.createServerSocket(0).also { open += it }
        val calls = java.util.concurrent.atomic.AtomicInteger()
        fun event(id: String, type: String, camera: String, how: String = "add") = """{"type":"$how","item":{"id":"$id","modelKey":"event","type":"$type","start":1,"device":$camera,"smartDetectTypes":["person"]}}"""
        thread(isDaemon = true) {
            while (true) {
                val c = try { s.accept() } catch (_: java.io.IOException) { break }
                thread(isDaemon = true) { runCatching {
                    val lines = c.getInputStream().bufferedReader().let { r -> generateSequence { r.readLine()?.takeIf { it.isNotEmpty() } }.toList() }
                    val out = c.getOutputStream()
                    if ("subscribe/events" !in lines[0]) {
                        val body = """[{"id":"aa","name":"Brama","state":"CONNECTED"}]"""
                        out.write("HTTP/1.1 200 X\r\nContent-Length: ${body.length}\r\n\r\n$body".toByteArray()); out.flush(); c.close()
                    } else {
                        val n = calls.incrementAndGet()
                        val key = lines.first { it.startsWith("Sec-WebSocket-Key") }.substringAfter(": ")
                        out.write("HTTP/1.1 101 X\r\nSec-WebSocket-Accept: ${io.github.lector81.suplus.core.EventSocket.answer(key)}\r\n\r\n".toByteArray())
                        fun text(t: String) = t.toByteArray().let { b -> out.write(byteArrayOf(0x81.toByte(), 126, (b.size shr 8).toByte(), b.size.toByte()) + b) }
                        text(event("1$n", "motion", "\"aa\"")); text(event("1$n", "motion", "null", "update")); text(event("1$n", "motion", "\"aa\"", "update"))
                        text(event("2$n", "motion", "\"obca\"")); text(event("3$n", "ring", "\"aa\"")); text(event("4$n", "smartDetectZone", "\"aa\""))
                        out.flush()
                        if (n == 1) c.close() else Thread.sleep(60_000)
                    }
                } }
            }
        }
        val seen = ArrayList<String>()
        store.update { it.copy(camHost = "localhost:${s.localPort}", camKey = "dobry") }
        val cameras = CameraSource(store, scope) { c, x -> seen += c.name + " " + motionText(x.smart) }
        cameras.listen(true)
        waitFor("bez zapamietanego certyfikatu nasluch czeka") { cameras.motion.value.state == "Czeka na sieć domową." }
        assertEquals(0, calls.get())
        cameras.visible(true)
        cameras.view("")
        waitFor("lista") { cameras.flow.value.list.isNotEmpty() }
        cameras.retryNow()
        waitFor("ruch") { seen.size >= 4 }                                       // drugie polaczenie po zerwaniu pierwszego
        assertEquals(listOf("Brama Wykryto ruch.", "Brama Wykryto: osoba.", "Brama Wykryto ruch.", "Brama Wykryto: osoba."), seen)
        assertEquals(4, cameras.motion.value.seq)
        assertEquals(true, cameras.motion.value.ok)
        cameras.listen(false)
        assertEquals(false, cameras.motion.value.ok)
    }
}
