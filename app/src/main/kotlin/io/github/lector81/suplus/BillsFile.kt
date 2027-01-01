package io.github.lector81.suplus

import io.github.lector81.suplus.core.Bill
import io.github.lector81.suplus.core.Entry
import io.github.lector81.suplus.core.Paid
import io.github.lector81.suplus.core.SyncLog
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

/** Wspolne dane jako osobne wpisy: kazda oplata i przeglad oddzielnie, harmonogram smieci w calosci. */
object SyncFile {
    private const val WASTE = "s"

    fun entries(s: Settings): Map<String, String> = LinkedHashMap<String, String>().apply {
        for (b in s.bills) put("o${b.id}", BillsFile.write(listOf(b)))
        for (b in s.checks) put("p${b.id}", BillsFile.write(listOf(b)))
        if (s.waste.isNotEmpty()) put(WASTE, JSONObject().put("l", JSONArray(WasteFile.write(s.waste))).put("n", s.wasteNote).toString())
    }

    /** Ustawienia z tym, co jest w dzienniku. Kolejnosc zostaje, nowe wpisy dochodza na koncu. */
    fun apply(s: Settings, log: SyncLog): Settings {
        fun list(kind: Char, old: List<Bill>): List<Bill> {
            val live = log.all.filterKeys { it[0] == kind }.mapNotNull { (_, e) -> e.value?.let(::bill) }.associateBy { it.id }
            val kept = old.mapNotNull { live[it.id] }
            val ids = kept.map { it.id }.toSet()
            return kept + live.values.filter { it.id !in ids }.sortedBy { it.id }
        }
        val w = log.all[WASTE]?.value?.let(::waste)
        return s.copy(bills = list('o', s.bills), checks = list('p', s.checks), waste = w?.first ?: emptyList(), wasteNote = w?.second ?: "")
    }

    /**
     * Pierwsze polaczenie: niczego nie usuwa. Ten sam rachunek wpisany recznie na obu urzadzeniach zostaje raz, z dluzsza
     * historia zaplat, a z dwoch harmonogramow ten, ktory siega dalej.
     */
    fun join(mine: SyncLog, theirs: SyncLog): SyncLog {
        val out = LinkedHashMap(mine.withoutGone().all)
        for ((k, e) in out.toList()) {
            val other = theirs.all[k]
            if (k == WASTE) {
                val (a, b) = last(e) to other?.let(::last)
                if (b != null && a <= b) out.remove(k) else if (other != null) out[k] = e.copy(stamp = maxOf(e.stamp, other.stamp + 1))
            } else if (other != null) {
                if (other.value == null) out[k] = e.copy(stamp = maxOf(e.stamp, other.stamp + 1))
            } else {
                val b = bill(e.value!!) ?: continue
                val twin = theirs.all.entries.firstOrNull { (t, x) -> t[0] == k[0] && t !in mine.all && x.value?.let(::bill)?.let { same(it, b) } == true } ?: continue
                val t = bill(twin.value.value!!)!!
                out.remove(k)
                if (b.paid.size > t.paid.size) out[twin.key] = Entry(twin.value.stamp + 1, BillsFile.write(listOf(b.copy(id = t.id))))
            }
        }
        return SyncLog(out)
    }

    private fun same(a: Bill, b: Bill) = a.name.trim().equals(b.name.trim(), ignoreCase = true) && a.every == b.every && a.due == b.due
    private fun last(e: Entry) = e.value?.let(::waste)?.first?.flatMap { it.dates }?.maxOrNull() ?: LocalDate.MIN
    private fun bill(v: String) = BillsFile.read(v).singleOrNull()
    private fun waste(v: String) = runCatching { JSONObject(v).let { WasteFile.read(it.getJSONArray("l").toString()) to it.getString("n") } }.getOrNull()?.takeIf { it.first.isNotEmpty() }

    fun write(log: SyncLog): JSONObject = JSONObject().apply { for ((k, e) in log.all) put(k, JSONArray().put(e.stamp).put(e.value ?: JSONObject.NULL)) }

    /** Wpisy, ktorych ta wersja nie rozumie, sa pomijane: nie moga ani zastapic, ani usunac dobrych. */
    fun read(o: JSONObject): SyncLog = SyncLog(o.keys().asSequence().toList().mapNotNull { k ->
        runCatching {
            val a = o.getJSONArray(k)
            val stamp = a.getLong(0).also { require(it in 1..Long.MAX_VALUE / 4) }
            val v = if (a.isNull(1)) null else a.getString(1)
            require(k == WASTE || k[0] in "op" && k.drop(1).toLong() >= 0)
            k to Entry(stamp, v?.let { if (k == WASTE) { waste(it)!!; it } else { require(bill(it)!!.id == k.drop(1).toLong()); it } })
        }.getOrNull()
    }.toMap())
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
