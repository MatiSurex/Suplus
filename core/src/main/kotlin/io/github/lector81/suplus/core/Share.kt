package io.github.lector81.suplus.core

import java.io.Closeable
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import kotlin.concurrent.thread

/**
 * Przekazanie wygladu miedzy dwoma urzadzeniami w tej samej sieci, bez serwera posredniego. Kod to koncowka adresu nadawcy
 * i czterocyfrowy sekret, wiec odbiorca nie musi niczego szukac.
 */
object ShareCode {
    const val PORT = 47620

    fun make(address: String, secret: Int): String? {
        val p = octets(address) ?: return null
        return ((p[2] * 256L + p[3]) * 10_000 + secret).toString().padStart(9, '0')
    }

    /** Adres nadawcy i sekret. Poczatek adresu jest taki jak na tym urzadzeniu, bo oba sa w jednej sieci. */
    fun read(code: String, own: String): Pair<String, Int>? {
        val mine = octets(own) ?: return null
        val n = code.filter { it.isDigit() }.takeIf { it.length == 9 }?.toLong() ?: return null
        val tail = (n / 10_000).toInt()
        return if (tail > 65_535) null else "${mine[0]}.${mine[1]}.${tail / 256}.${tail % 256}" to (n % 10_000).toInt()
    }

    fun pretty(code: String) = code.chunked(3).joinToString(" ")

    private fun octets(a: String): List<Int>? = a.split('.').mapNotNull { it.toIntOrNull()?.takeIf { n -> n in 0..255 } }.takeIf { it.size == 4 }
}

/** Czeka na jedno urzadzenie z poprawnym sekretem i oddaje mu tekst. Po kilku blednych probach konczy prace. */
class ShareServer(
    port: Int = ShareCode.PORT, val secret: Int = SecureRandom().nextInt(10_000), private val verb: String = LOOK,
    private val text: (String) -> String, private val onEnd: (Boolean) -> Unit,
) : Closeable {
    constructor(text: String, port: Int = ShareCode.PORT, secret: Int = SecureRandom().nextInt(10_000), onEnd: (Boolean) -> Unit) : this(port, secret, LOOK, { text }, onEnd)

    private val server = ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(port)) }
    val port: Int get() = server.localPort
    @Volatile private var closed = false

    init {
        thread(name = "wyslij", isDaemon = true) {
            var wrong = 0
            var done = false
            while (!closed && !done && wrong < 5) {
                val c = try { server.accept() } catch (e: IOException) { break }
                try {
                    c.use {
                        it.soTimeout = 5_000
                        val asked = readLine(it, 300)
                        val want = "$verb %04d".format(secret)
                        if (asked == want || asked.startsWith("$want ")) {
                            val text = text(asked.drop(want.length).trim())
                            it.getOutputStream().run { write("OK\n".toByteArray()); write(text.toByteArray()); flush() }
                            it.shutdownOutput()
                            done = true
                        } else {
                            wrong++
                            it.getOutputStream().write("NIE\n".toByteArray())
                        }
                    }
                } catch (e: Exception) {
                    wrong++                                  // zerwane polaczenie tez liczy sie jako proba
                }
            }
            runCatching { server.close() }
            if (!closed) onEnd(done)
        }
    }

    override fun close() {
        closed = true
        runCatching { server.close() }
    }
}

private const val LOOK = "SUPLUS1"

private fun readLine(s: Socket, max: Int): String {
    val b = StringBuilder()
    while (b.length < max) {
        val c = s.getInputStream().read()
        if (c < 0 || c == '\n'.code) break
        b.append(c.toChar())
    }
    return b.toString()
}

/** Pobiera tekst od nadawcy. Wyjatek ma komunikat do pokazania na ekranie. */
fun fetchShared(host: String, secret: Int, port: Int = ShareCode.PORT, limit: Int = 1_000_000, verb: String = LOOK, more: String = ""): String {
    val s = Socket()
    try {
        s.connect(InetSocketAddress(host, port), 5_000)
    } catch (e: IOException) {
        runCatching { s.close() }
        throw IOException("Nie ma tu drugiego urządzenia. Sprawdź kod i czy oba są w tej samej sieci.", e)
    }
    try {
        s.use {
            it.soTimeout = 10_000
            it.getOutputStream().run { write(("$verb %04d".format(secret) + (if (more.isEmpty()) "" else " $more") + "\n").toByteArray()); flush() }
            if (readLine(it, 10) != "OK") throw IOException("Kod się nie zgadza. Sprawdź go na drugim urządzeniu.")
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val n = it.getInputStream().read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > limit) throw IOException("Dane są za duże.")
            }
            return out.toString("UTF-8")
        }
    } catch (e: java.net.SocketException) {
        throw IOException("Połączenie z drugim urządzeniem się zerwało.", e)
    } catch (e: java.net.SocketTimeoutException) {
        throw IOException("Drugie urządzenie nie odpowiada.", e)
    }
}
