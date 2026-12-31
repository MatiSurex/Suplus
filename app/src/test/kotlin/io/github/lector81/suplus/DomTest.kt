package io.github.lector81.suplus

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DomTest {
    @Test
    fun listaKamer() {
        val list = parseCameras("""[{"id":"66d025b301ebc903e80003ea","modelKey":"camera","state":"CONNECTED","name":"Podjazd"},{"id":"b","state":"DISCONNECTED","name":null},{"id":"../x","state":"CONNECTED","name":"Zla"}]""")
        assertEquals(listOf(Camera("b", "Kamera", false), Camera("66d025b301ebc903e80003ea", "Podjazd", true)), list)
        assertThrows(JSONException::class.java) { parseCameras("<html>") }
    }

    @Test
    fun adresKonsoli() {
        assertEquals("192.168.1.1" to 443, consoleAddress("https://192.168.1.1/protect"))
        assertEquals("192.168.1.1" to 11443, consoleAddress(" 192.168.1.1:11443 "))
        assertNull(consoleAddress(""))
        assertNull(consoleAddress("192.168.1.1:abc"))
    }

    /** Klucz konsoli i adresy nie trafiaja do kopii wygladu. */
    @Test
    fun kopiaBezKluczy() {
        val s = Settings(camHost = "192.168.1.1", camKey = "tajny", pumpHost = "192.168.1.50")
        val text = Appearance.write(s, "1")
        assertEquals(false, "tajny" in text || "192.168" in text)
        assertEquals(s, Appearance.read(text, s).copy(boxes = s.boxes))
    }
}
