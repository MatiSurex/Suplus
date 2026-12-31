package io.github.lector81.suplus

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import io.github.lector81.suplus.core.Glyph
import io.github.lector81.suplus.core.Waste
import org.json.JSONArray
import org.json.JSONObject
import java.io.Writer
import java.time.LocalDate

/** Harmonogram wywozu z pliku PDF, czytany na urzadzeniu. Plik nigdzie nie jest wysylany. */
object WasteFile {
    const val MAX_SIZE = 10_000_000
    private const val MAX_PAGES = 30

    /** Znaki kazdej strony z ich polozeniem. */
    fun glyphs(context: Context, pdf: ByteArray): List<List<Glyph>> {
        PDFBoxResourceLoader.init(context.applicationContext)
        return PDDocument.load(pdf).use { doc ->
            (1..minOf(doc.numberOfPages, MAX_PAGES)).map { n ->
                val out = ArrayList<Glyph>()
                val reader = object : PDFTextStripper() {
                    override fun processTextPosition(t: TextPosition) { t.unicode?.let { out += Glyph(it, t.xDirAdj, t.xDirAdj + t.widthDirAdj, t.yDirAdj) } }
                }
                reader.startPage = n
                reader.endPage = n
                reader.writeText(doc, object : Writer() {
                    override fun write(c: CharArray, from: Int, count: Int) = Unit
                    override fun flush() = Unit
                    override fun close() = Unit
                })
                out
            }
        }
    }

    fun write(l: List<Waste>): String = JSONArray().apply {
        for (w in l) put(JSONObject().put("n", w.name).put("o", w.note).put("on", w.on).put("d", w.dates.joinToString(",")))
    }.toString()

    fun read(s: String): List<Waste> = runCatching {
        val a = JSONArray(s)
        (0 until a.length()).map { a.getJSONObject(it) }.map { o -> Waste(o.getString("n"), o.getString("o"), o.getString("d").split(',').filter { it.isNotEmpty() }.map(LocalDate::parse), o.getBoolean("on")) }
    }.getOrDefault(emptyList())
}
