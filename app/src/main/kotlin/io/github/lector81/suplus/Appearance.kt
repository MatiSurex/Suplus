package io.github.lector81.suplus

import android.content.Context
import android.net.ConnectivityManager
import io.github.lector81.suplus.core.readMeasures
import io.github.lector81.suplus.core.Boxes
import io.github.lector81.suplus.core.DoorSensors
import io.github.lector81.suplus.core.GateLook
import io.github.lector81.suplus.core.HomeBox
import io.github.lector81.suplus.core.ItemKind
import io.github.lector81.suplus.core.Period
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.Inet4Address

/**
 * Wyglad panelu do zapisania w pliku albo przekazania na drugie urzadzenie: boksy, karty, kolejnosc, ikony i kafelki.
 * Celowo bez konta, serwera, miasta, dzwiekow, alarmow i potwierdzen. Kanaly sa zapisane numerami, wiec wyglad pasuje do tego samego konta SUPLA.
 */
object Appearance {
    private const val KIND = "suplus-wyglad"

    fun write(s: Settings, version: String): String = JSONObject().apply {
        put("rodzaj", KIND)
        put("wersja", version)
        s.boxes?.let { put("dom", Boxes.write(it)) }
        put("karty", JSONObject().also { o -> s.pages.forEach { (k, v) -> o.put(k, Boxes.write(v)) } })
        put("dowolne", s.pickAny)
        put("ulubione", JSONArray(s.favourites))
        put("wlasnyWybor", s.homePicked)
        put("sceny", JSONArray(s.homeScenes))
        put("grupy", JSONArray(s.homeGroups))
        put("kolejnosc", JSONArray(s.order))
        put("ukryte", JSONArray(s.hidden.toList()))
        put("staleWysokosci", JSONArray(s.fixedPages.toList()))
        put("pasek", JSONArray(s.sideOrder))
        put("ikonyPaska", JSONObject(s.sideIcons))
        put("bramy", JSONObject().also { o -> s.gateLooks.forEach { (k, v) -> o.put("$k", v.name) } })
        put("okresy", JSONObject().also { o -> s.periods.forEach { (k, v) -> o.put("$k", v.name) } })
        put("pomiary", JSONObject().also { o -> s.measures.forEach { (k, v) -> o.put("$k", v.joinToString(".") { it.name }) } })
        put("ikonyCloud", JSONArray(s.cloudIcons.toList()))
        put("ikonyKafelkow", JSONObject().also { o -> s.tileIcons.forEach { (k, v) -> o.put("$k", v) } })
        put("drzwi", JSONObject().also { o -> s.doors.forEach { (k, v) -> o.put("$k", "${v.open}:${v.lock}") } })
        put("czujniki", JSONArray(s.asSensor.toList()))
        put("duze", s.bigTiles)
        put("lokalizacje", s.byLocation)
        put("okna", s.shutterWindow)
        put("oknaDom", s.shutterHome)
        put("pogodaOkna", s.windowWeather)
        put("wygaszacz", s.saver)
    }.toString(1)

    /** Naklada wyglad na obecne ustawienia; reszta zostaje. Wyjatek, gdy to nie jest plik Suplusa. */
    fun read(text: String, now: Settings): Settings {
        val o = JSONObject(text)
        if (o.optString("rodzaj") != KIND) throw JSONException("inny plik")
        fun ints(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { i -> a.optInt(i, 0).takeIf { it > 0 } } }.orEmpty()
        fun texts(k: String) = o.optJSONObject(k)?.let { m -> m.keys().asSequence().associateWith { m.optString(it) } }.orEmpty()
        fun plain(t: String) = t.isNotEmpty() && t.none { it == ',' || it == '=' || it < ' ' }
        return now.copy(
            boxes = if (o.has("dom")) Boxes.read(o.getString("dom")) else null,
            pages = texts("karty").filterKeys(::plain).mapValues { Boxes.read(it.value) },
            pickAny = o.optBoolean("dowolne"),
            favourites = ints("ulubione"), homePicked = o.optBoolean("wlasnyWybor"), homeScenes = ints("sceny"), homeGroups = ints("grupy"), order = ints("kolejnosc"), hidden = ints("ukryte").toSet(),
            fixedPages = o.optJSONArray("staleWysokosci")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter(::plain) }.orEmpty().toSet(),
            sideOrder = o.optJSONArray("pasek")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter(::plain) }.orEmpty(),
            sideIcons = texts("ikonyPaska").filter { plain(it.key) && plain(it.value) },
            gateLooks = texts("bramy").mapNotNull { (k, v) -> k.toIntOrNull()?.let { id -> GateLook.entries.firstOrNull { it.name == v }?.let { id to it } } }.toMap(),
            periods = texts("okresy").mapNotNull { (k, v) -> k.toIntOrNull()?.let { id -> Period.entries.firstOrNull { it.name == v }?.let { id to it } } }.toMap(),
            measures = texts("pomiary").mapNotNull { (k, v) -> k.toIntOrNull()?.let { id -> readMeasures(v)?.let { id to it } } }.toMap(),
            tileIcons = texts("ikonyKafelkow").mapNotNull { (k, v) -> k.toIntOrNull()?.takeIf { plain(v) }?.let { it to v } }.toMap(),
            doors = texts("drzwi").mapNotNull { (k, v) -> k.toIntOrNull()?.let { id -> v.split(':').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 }?.let { id to DoorSensors(it[0], it[1]) } } }.toMap(),
            cloudIcons = ints("ikonyCloud").toSet(), asSensor = ints("czujniki").toSet(),
            bigTiles = o.optBoolean("duze"), byLocation = o.optBoolean("lokalizacje"),
            shutterWindow = o.optBoolean("okna"), shutterHome = o.optBoolean("oknaDom", true), windowWeather = o.optBoolean("pogodaOkna", true),
            saver = o.optInt("wygaszacz").coerceIn(0, 3),
        )
    }

    /** Kanaly, o ktorych mowi wyglad: gdy wiekszosci nie ma na tym koncie, plik jest z innego. */
    fun channels(s: Settings): Set<Int> {
        fun of(l: List<HomeBox>) = l.flatMap { it.items }.filter { it.kind == ItemKind.CHANNEL }.map { it.id }
        return (of(s.boxes.orEmpty()) + s.pages.values.flatMap(::of) + s.favourites + s.hidden + s.order).toSet()
    }
}

/** Przekazywanie wygladu: co pokazac w oknie. */
sealed interface ShareState {
    data object Off : ShareState
    /** Kod do przepisania na drugim urzadzeniu. */
    data class Sending(val code: String, val pair: Boolean = false) : ShareState
    data class Entering(val busy: Boolean = false, val error: String = "", val pair: Boolean = false) : ShareState
    data class Done(val text: String) : ShareState
    data class Failed(val text: String) : ShareState
}

/** Adres tego urzadzenia w sieci domowej. */
fun localAddress(context: Context): String? {
    val m = context.getSystemService(ConnectivityManager::class.java) ?: return null
    val all = listOfNotNull(m.activeNetwork).plus(@Suppress("DEPRECATION") m.allNetworks).mapNotNull { m.getLinkProperties(it) }.flatMap { it.linkAddresses }.map { it.address }
    return all.firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
}

/** Nazwa, ktora uzytkownik nadal urzadzeniu, albo model. */
fun deviceName(context: Context): String = runCatching { android.provider.Settings.Global.getString(context.contentResolver, "device_name") }.getOrNull()?.takeIf { it.isNotBlank() } ?: android.os.Build.MODEL ?: "Android"
