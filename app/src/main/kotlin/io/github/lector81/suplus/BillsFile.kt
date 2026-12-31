package io.github.lector81.suplus

import io.github.lector81.suplus.core.Bill
import io.github.lector81.suplus.core.Paid
import io.github.lector81.suplus.core.Waste
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Zapis rachunkow w ustawieniach tabletu. Nie ma ich w kopii wygladu. */
object BillsFile {
    fun write(l: List<Bill>): String = JSONArray().apply {
        for (b in l) put(JSONObject().put("i", b.id).put("n", b.name).put("c", b.cents ?: -1L).put("d", "${b.due}").put("e", b.every).put("m", b.day)
            .put("p", b.paid.joinToString(",") { "${it.due}/${it.on}/${it.cents ?: -1L}" }))
    }.toString()

    fun read(s: String): List<Bill> {
        val a = runCatching { JSONArray(s) }.getOrNull() ?: return emptyList()
        return (0 until a.length()).mapNotNull { n ->                    // jeden zly wpis nie kasuje reszty
            runCatching {
                val o = a.getJSONObject(n)
                Bill(o.getLong("i"), o.getString("n"), cents(o.getLong("c")), LocalDate.parse(o.getString("d")), o.getInt("e"), o.getInt("m"),
                    o.getString("p").split(',').filter { it.isNotEmpty() }.map { p -> p.split('/').let { Paid(LocalDate.parse(it[0]), LocalDate.parse(it[1]), cents(it[2].toLong())) } })
            }.getOrNull()
        }
    }

    private fun cents(v: Long) = v.takeIf { it >= 0 }
}

/** Plik z kopia terminow: na nowe urzadzenie albo na wypadek odinstalowania. */
object DatesCopy {
    class Content(val bills: List<Bill>, val checks: List<Bill>, val waste: List<Waste>)

    fun write(s: Settings): String = JSONObject().put("suplus", "terminy").put("oplaty", JSONArray(BillsFile.write(s.bills))).put("przeglady", JSONArray(BillsFile.write(s.checks))).put("smieci", JSONArray(WasteFile.write(s.waste))).toString()

    /** null = inny albo uszkodzony plik; polowicznie odczytana kopia nie zastepuje danych. */
    fun read(text: String): Content? = runCatching {
        val o = JSONObject(text)
        require(o.getString("suplus") == "terminy")
        fun <X> all(key: String, read: (String) -> List<X>) = o.getJSONArray(key).let { a -> read(a.toString()).also { require(it.size == a.length()) } }
        Content(all("oplaty", BillsFile::read), all("przeglady", BillsFile::read), all("smieci", WasteFile::read))
    }.getOrNull()
}
