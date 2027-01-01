package io.github.lector81.suplus

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, RAIN, SNOW, STORM }

/** Pogoda w tej chwili. code = kod pogody WMO. */
data class Weather(val temp: Double, val code: Int, val day: Boolean, val days: List<Day> = emptyList(), val hours: List<Hour> = emptyList()) {
    val sky: Sky get() = when (code) {
        0, 1 -> Sky.CLEAR
        2 -> Sky.PARTLY
        45, 48 -> Sky.FOG
        in 51..67, in 80..82 -> Sky.RAIN
        in 71..77, 85, 86 -> Sky.SNOW
        in 95..99 -> Sky.STORM
        else -> Sky.CLOUDY
    }
    val text: String get() = when (code) {
        0 -> "Bezchmurnie"
        1 -> "Pogodnie"
        2 -> "Częściowe chmury"
        3 -> "Pochmurno"
        45, 48 -> "Mgła"
        51, 53, 55 -> "Mżawka"
        56, 57 -> "Marznąca mżawka"
        61 -> "Lekki deszcz"
        63 -> "Deszcz"
        65 -> "Silny deszcz"
        66, 67 -> "Marznący deszcz"
        71 -> "Lekki śnieg"
        73, 77 -> "Śnieg"
        75 -> "Obfity śnieg"
        80, 81 -> "Przelotny deszcz"
        82 -> "Ulewa"
        85, 86 -> "Przelotny śnieg"
        95, 97 -> "Burza"
        96, 99 -> "Burza z gradem"
        else -> ""
    }
}

/** Prognoza na jeden dzien. */
data class Day(val date: LocalDate, val code: Int, val high: Double, val low: Double, val rise: LocalTime? = null, val set: LocalTime? = null) {
    val sky: Sky get() = Weather(0.0, code, true).sky
}

/** Prognoza na godzine. [chance] = szansa opadow w %, [rain] = mm, [wind] = km/h; null = serwis nie podal. */
data class Hour(val at: LocalDateTime, val code: Int, val temp: Double, val day: Boolean = true, val chance: Int? = null, val rain: Double? = null, val wind: Double? = null) {
    val sky: Sky get() = Weather(0.0, code, true).sky
}

data class City(val name: String, val region: String, val lat: Double, val lon: Double)

sealed interface CitySearch {
    data object Idle : CitySearch
    data object Searching : CitySearch
    data class Found(val list: List<City>) : CitySearch
    data class Failed(val message: String) : CitySearch
}

fun parseWeather(json: String): Weather {
    val o = JSONObject(json)
    val now = o.getJSONObject("current")
    val daily = o.optJSONObject("daily")
    val days = if (daily == null) emptyList() else {
        val time = daily.getJSONArray("time")
        val code = daily.getJSONArray("weather_code")
        val high = daily.getJSONArray("temperature_2m_max")
        val low = daily.getJSONArray("temperature_2m_min")
        // za kolem podbiegunowym slonce moze nie wzejsc: wtedy nie ma godziny
        fun hour(key: String, i: Int) = daily.optJSONArray(key)?.takeIf { i < it.length() && !it.isNull(i) }?.getString(i)?.let { runCatching { LocalDateTime.parse(it).toLocalTime() }.getOrNull() }
        (0 until time.length()).filter { !code.isNull(it) && !high.isNull(it) && !low.isNull(it) }
            .map { Day(LocalDate.parse(time.getString(it)), code.getInt(it), high.getDouble(it), low.getDouble(it), hour("sunrise", it), hour("sunset", it)) }
    }
    val hours = o.optJSONObject("hourly")?.let { h ->
        val time = h.getJSONArray("time")
        fun num(key: String, i: Int): Double? = h.optJSONArray(key)?.takeIf { i < it.length() && !it.isNull(i) }?.getDouble(i)
        (0 until time.length()).mapNotNull { i ->
            val code = num("weather_code", i) ?: return@mapNotNull null
            val temp = num("temperature_2m", i) ?: return@mapNotNull null
            Hour(LocalDateTime.parse(time.getString(i)), code.toInt(), temp, num("is_day", i) != 0.0, num("precipitation_probability", i)?.toInt(), num("precipitation", i), num("wind_speed_10m", i))
        }
    } ?: emptyList()
    return Weather(now.getDouble("temperature_2m"), now.getInt("weather_code"), now.optInt("is_day", 1) != 0, days, hours)
}

fun parseCities(json: String): List<City> {
    val a = JSONObject(json).optJSONArray("results") ?: return emptyList()
    return (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
        City(o.getString("name"), listOf(o.optString("admin1"), o.optString("country")).filter { it.isNotEmpty() }.joinToString(", "), o.getDouble("latitude"), o.getDouble("longitude"))
    }
}

/**
 * Pogoda z Open-Meteo dla wybranego miasta. Serwis dostaje tylko wspolrzedne zaokraglone do 0,01 stopnia (albo nazwe przy szukaniu),
 * nic z konta SUPLA. Bez wybranego miasta nic nie jest pobierane. Metody wolac na glownym watku.
 */
class WeatherSource(private val store: SettingsStore, private val scope: CoroutineScope) {
    private val state = MutableStateFlow<Weather?>(null)
    val flow: StateFlow<Weather?> get() = state
    private val found = MutableStateFlow<CitySearch>(CitySearch.Idle)
    val cities: StateFlow<CitySearch> get() = found

    private var place = ""
    private var next = 0L
    private var got = 0L
    private var job: Job? = null
    private var search: Job? = null

    /** Wolane co sekunde, gdy panel dziala: nowa pogoda co 15 minut, po bledzie proba co 2 minuty. */
    fun tick() {
        val s = store.value
        val now = SystemClock.elapsedRealtime()
        val at = if (s.city.isEmpty()) "" else String.format(Locale.ROOT, "latitude=%.2f&longitude=%.2f", s.cityLat, s.cityLon)
        if (at != place) {
            place = at
            job?.cancel()
            state.value = null
            next = 0
        }
        if (state.value != null && now - got > KEEP) state.value = null      // lepiej nic niz stara pogoda
        if (at.isEmpty() || now < next || job?.isActive == true) return
        next = now + RETRY
        job = scope.launch {
            try {
                val w = withContext(Dispatchers.IO) { parseWeather(load("https://api.open-meteo.com/v1/forecast?$at&current=temperature_2m,weather_code,is_day&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset&hourly=temperature_2m,weather_code,is_day,precipitation_probability,precipitation,wind_speed_10m&forecast_days=7&timezone=auto")) }
                got = SystemClock.elapsedRealtime()
                next = got + REFRESH
                state.value = w
            } catch (e: IOException) {
                // brak internetu: kolejna proba za 2 minuty
            } catch (e: java.time.DateTimeException) {
                // jak nizej
            } catch (e: org.json.JSONException) {
                // niezrozumiala odpowiedz: jak wyzej
            }
        }
    }

    /** Szuka miasta po nazwie; pusta nazwa czysci wyniki. */
    fun find(name: String) {
        search?.cancel()
        val q = name.trim()
        if (q.length < 2) {
            found.value = if (q.isEmpty()) CitySearch.Idle else CitySearch.Failed("Wpisz co najmniej 2 litery.")
            return
        }
        found.value = CitySearch.Searching
        search = scope.launch {
            found.value = try {
                val url = "https://geocoding-api.open-meteo.com/v1/search?count=6&language=pl&name=" + URLEncoder.encode(q, "UTF-8")
                var list = try { withContext(Dispatchers.IO) { parseCities(load(url)) } } catch (e: IOException) { emptyList() }
                if (list.isEmpty()) {                        // serwis czasem nie odpowiada za pierwszym razem
                    delay(800)
                    list = withContext(Dispatchers.IO) { parseCities(load(url)) }
                }
                if (list.isEmpty()) CitySearch.Failed("Nie znaleziono miasta „$q”.") else CitySearch.Found(list)
            } catch (e: IOException) {
                CitySearch.Failed("Nie udało się połączyć z serwisem pogodowym.")
            } catch (e: org.json.JSONException) {
                CitySearch.Failed("Serwis pogodowy odpowiedział nieprawidłowo.")
            }
        }
    }

    private fun load(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 10_000
            c.setRequestProperty("User-Agent", "Suplus/" + BuildConfig.VERSION_NAME)
            if (c.responseCode != 200) throw IOException("kod ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private companion object {
        const val REFRESH = 15 * 60_000L
        const val RETRY = 2 * 60_000L
        const val KEEP = 60 * 60_000L
    }
}
