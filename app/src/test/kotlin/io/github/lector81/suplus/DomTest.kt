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

    @Test
    fun adresStrumienia() {
        val json = """{"high":"rtsps://192.168.1.1:7441/5nPr7RCmueGTKMP7?enableSrtp","low":null}"""
        assertEquals("rtsps://10.0.0.5:7441/5nPr7RCmueGTKMP7", streamUrl(json, "high", "10.0.0.5"))
        assertNull(streamUrl(json, "low", "10.0.0.5"))
        assertNull(streamUrl(json, "medium", "10.0.0.5"))
        assertNull(streamUrl("""{"low":"http://zly/abc"}""", "low", "10.0.0.5"))
    }

    @Test
    fun powodBezAdresu() {
        val e = androidx.media3.common.PlaybackException("x", java.io.IOException("SETUP 461 rtsps://10.0.0.5:7441/tajne"), androidx.media3.common.PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
        assertEquals("IO_UNSPECIFIED: IOException SETUP 461 [adres]", io.github.lector81.suplus.ui.why(e))
    }

    @Test
    fun kamerySaZapamietane() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        SettingsStore(app).update { it.copy(camOrder = listOf("b", "a"), camOff = setOf("a"), camDim = false, camMotion = 2, camAway = false) }
        assertEquals(listOf(listOf("b", "a"), setOf("a"), false, 2, false), SettingsStore(app).value.let { listOf(it.camOrder, it.camOff, it.camDim, it.camMotion, it.camAway) })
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
