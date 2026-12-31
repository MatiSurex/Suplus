package io.github.lector81.suplus

import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import io.github.lector81.suplus.core.Bill
import io.github.lector81.suplus.core.Paid
import io.github.lector81.suplus.core.Waste
import io.github.lector81.suplus.core.readWaste
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate

/** Od prawdziwego pliku PDF do terminow i z powrotem z ustawien. Harmonogram jest zmyslony. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class WasteFileTest {
    @Test
    fun plikPdf() {
        val app = RuntimeEnvironment.getApplication()
        PDFBoxResourceLoader.init(app)
        val out = ByteArrayOutputStream()
        PDDocument().use { doc ->
            val font = PDType0Font.load(doc, File("src/main/res/font/montserrat_medium.ttf"))
            val page = PDPage(PDRectangle(842f, 595f)).also(doc::addPage)
            PDPageContentStream(doc, page).use { c ->
                fun put(center: Float, y: Float, s: String) { c.beginText(); c.setFont(font, 8f); c.newLineAtOffset(center - font.getStringWidth(s) / 1000 * 8 / 2, y); c.showText(s); c.endText() }
                val x = listOf(140f, 220f, 500f, 640f)
                listOf(listOf("Frakcja", "Częstotliwość", "gru 2026", "sty 2027"), listOf("szkło", "co miesiąc", "18", "15, 29"), listOf("biodegrad.", "co tydzień", "04, 31(za 25 gru)", "08"))
                    .forEachIndexed { r, row -> row.forEachIndexed { i, s -> put(x[i], 500f - 14 * r, s) } }
            }
            doc.save(out)
        }
        val p = readWaste(WasteFile.glyphs(app, out.toByteArray()))!!
        val want = listOf(
            "szkło" to listOf("2026-12-18", "2027-01-15", "2027-01-29"), "biodegrad." to listOf("2026-12-04", "2026-12-31", "2027-01-08"),
        )
        assertEquals(want, p.list.map { w -> w.name to w.dates.map { "$it" } })
        assertEquals(emptyList<String>(), p.skipped)
        assertEquals(p.list, WasteFile.read(WasteFile.write(p.list)))
    }

    @Test
    fun zlyZapis() {
        assertEquals(emptyList<Waste>(), WasteFile.read(""))
        val l = listOf(Waste("a", "", listOf(LocalDate.of(2027, 1, 1)), on = false))
        SettingsStore(RuntimeEnvironment.getApplication()).update { it.copy(waste = l) }
        assertEquals(l, SettingsStore(RuntimeEnvironment.getApplication()).value.waste)
    }

    @Test
    fun rachunki() {
        val app = RuntimeEnvironment.getApplication()
        val d = LocalDate.of(2027, 1, 31)
        val l = listOf(Bill(1, "Prąd, \"dom\"", 12990, d, 2, paid = listOf(Paid(d.minusMonths(2), d, 100), Paid(d.minusMonths(1), d, null))), Bill(2, "Woda", null, d.withDayOfMonth(28), 1, day = 31))
        SettingsStore(app).update { it.copy(bills = l, billsBefore = 7, checks = l.take(1), checksBefore = 60) }
        assertEquals(l, SettingsStore(app).value.bills)
        assertEquals(7, SettingsStore(app).value.billsBefore)
        assertEquals(l.take(1) to 60, SettingsStore(app).value.let { it.checks to it.checksBefore })
        assertEquals(emptyList<Bill>(), BillsFile.read("zepsute"))
        assertEquals(l.drop(1), BillsFile.read(BillsFile.write(l).replace("2027-01-31\",\"e\":2", "x\",\"e\":2")))
    }
}
