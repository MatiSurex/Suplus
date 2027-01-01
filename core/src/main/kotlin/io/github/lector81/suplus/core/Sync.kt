package io.github.lector81.suplus.core

import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.concurrent.thread

/** Ostatnia zmiana wpisu: kiedy i na co. null = usuniety. */
data class Entry(val stamp: Long, val value: String?)

/**
 * Wspolne wpisy kilku urzadzen. Kazdy wpis ma czas ostatniej zmiany i przy laczeniu wygrywa pozniejsza, wiec kolejnosc
 * i liczba polaczen nie maja znaczenia, a zmiany roznych wpisow nigdy sie nie kasuja.
 */
data class SyncLog(val all: Map<String, Entry> = emptyMap()) {
    /** Zapisuje, co uzytkownik zmienil. Zmiana jest zawsze pozniejsza od tej, ktora zastepuje, takze przy zle ustawionym zegarze. */
    fun note(now: Map<String, String>, at: Long): SyncLog {
        val out = LinkedHashMap(all)
        for ((k, v) in now) all[k].let { if (it?.value != v) out[k] = Entry(maxOf(at, (it?.stamp ?: 0) + 1), v) }
        for ((k, e) in all) if (e.value != null && k !in now) out[k] = Entry(maxOf(at, e.stamp + 1), null)
        return SyncLog(out)
    }

    fun merge(other: SyncLog): SyncLog {
        val out = LinkedHashMap(all)
        for ((k, e) in other.all) { val mine = out[k]; if (mine == null || LATER.compare(e, mine) > 0) out[k] = e }
        return SyncLog(out)
    }

    fun withoutGone() = SyncLog(all.filterValues { it.value != null })

    private companion object {
        // przy tym samym czasie oba urzadzenia musza wybrac to samo; dluzszy wpis ma wiecej zaplaconych rat
        val LATER: Comparator<Entry> = compareBy<Entry> { it.stamp }.thenBy { it.value?.length ?: -1 }.thenBy { it.value ?: "" }
    }
}

/** Szyfrowanie wiadomosci wspolnym kluczem; cudza albo zmieniona wiadomosc nie daje sie otworzyc. */
object Seal {
    fun key(): ByteArray = ByteArray(32).also { SecureRandom().nextBytes(it) }

    fun close(key: ByteArray, plain: ByteArray, label: String): ByteArray {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        return iv + cipher(Cipher.ENCRYPT_MODE, key, iv, label).doFinal(plain)
    }

    fun open(key: ByteArray, sealed: ByteArray, label: String): ByteArray? = try {
        if (sealed.size < 28) null else cipher(Cipher.DECRYPT_MODE, key, sealed.copyOf(12), label).doFinal(sealed, 12, sealed.size - 12)
    } catch (e: GeneralSecurityException) { null }

    private fun cipher(mode: Int, key: ByteArray, iv: ByteArray, label: String) =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv)); updateAAD(label.toByteArray()) }
}

/** Przekazanie wspolnego klucza przy laczeniu urzadzen. Kto tylko podsluchuje siec, klucza nie pozna. */
class PairKeys {
    private val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
    val open: String = Base64.getEncoder().encodeToString(pair.public.encoded)

    fun give(other: String, key: ByteArray): String = open + " " + Base64.getEncoder().encodeToString(Seal.close(shared(other), key, LABEL))

    /** null = odpowiedz nie jest z parowania. */
    fun take(answer: String): ByteArray? = try {
        val (other, sealed) = answer.trim().split(' ')
        Seal.open(shared(other), Base64.getDecoder().decode(sealed), LABEL)?.takeIf { it.size == 32 }
    } catch (e: GeneralSecurityException) { null } catch (e: IllegalArgumentException) { null } catch (e: IndexOutOfBoundsException) { null }

    private fun shared(other: String): ByteArray {
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(other)))
        val s = KeyAgreement.getInstance("ECDH").apply { init(pair.private); doPhase(key, true) }.generateSecret()
        return MessageDigest.getInstance("SHA-256").run { update(LABEL.toByteArray()); update(s); digest() }
    }

    companion object {
        const val VERB = "SUPLUS-PARA1"
        private const val LABEL = "suplus para"
    }
}

const val SYNC_PORT = 47621
private const val ASK = "suplus pytanie"
private const val REPLY = "suplus odpowiedz"
private const val LIMIT = 2_000_000

/** Odpowiada urzadzeniom, ktore znaja klucz. [answer] dostaje adres i tekst; null = bez odpowiedzi. */
class SyncServer(private val key: ByteArray, port: Int = SYNC_PORT, private val answer: (String, String) -> String?) : Closeable {
    private val server = ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(port)) }
    val port: Int get() = server.localPort
    val open: Boolean get() = !server.isClosed

    init {
        thread(name = "wspolne", isDaemon = true) {
            while (open) {
                val c = try { server.accept() } catch (e: IOException) { break }
                try {
                    c.use {
                        it.soTimeout = 5_000
                        val text = Seal.open(key, receive(it), ASK) ?: return@use
                        answer(it.inetAddress.hostAddress ?: "", String(text))?.let { a -> send(it, Seal.close(key, a.toByteArray(), REPLY)) }
                    }
                } catch (e: IOException) { /* zerwane polaczenie: tamto urzadzenie sprobuje znowu */ } catch (e: RuntimeException) { /* zla wiadomosc nie zatrzymuje serwera */ }
            }
            close()
        }
    }

    override fun close() { runCatching { server.close() } }
}

fun syncAsk(host: String, key: ByteArray, text: String, port: Int = SYNC_PORT): String = Socket().use {
    it.connect(InetSocketAddress(host, port), 2_500)
    it.soTimeout = 8_000
    send(it, Seal.close(key, text.toByteArray(), ASK))
    String(Seal.open(key, receive(it), REPLY) ?: throw IOException("Inny klucz."))
}

private fun send(s: Socket, b: ByteArray) = DataOutputStream(s.getOutputStream().buffered()).run { writeInt(b.size); write(b); flush() }
private fun receive(s: Socket): ByteArray = DataInputStream(s.getInputStream()).run {
    val n = readInt()
    if (n !in 1..LIMIT) throw IOException("Zła długość: $n")
    ByteArray(n).also { readFully(it) }
}

/** Urzadzenia z otwartym portem w tej samej sieci domowej (ostatnia liczba adresu), gdy router zmienil adres. */
fun neighbours(own: String, port: Int = SYNC_PORT): List<String> {
    val net = own.substringBeforeLast('.')
    val pool = Executors.newFixedThreadPool(32)
    try {
        return pool.invokeAll((1..254).map { "$net.$it" }.filter { it != own }.map { a ->
            Callable { runCatching { Socket().use { it.connect(InetSocketAddress(a, port), 400) }; a }.getOrNull() }
        }).mapNotNull { it.get() }
    } finally { pool.shutdownNow() }
}
