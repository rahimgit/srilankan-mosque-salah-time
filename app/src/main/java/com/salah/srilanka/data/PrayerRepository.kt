package com.salah.srilanka.data

import com.salah.srilanka.model.*
import com.salah.srilanka.settings.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Prayer times for Sri Lanka.
 *
 * PRIMARY SOURCE - ACJU TIMETABLE (built into the app, see AcjuTimes):
 * Sri Lankan mosques follow the ACJU (All Ceylon Jamiyyathul Ulama) zonal
 * timetable, not a generic astronomical calculation. ACJU does not publish a
 * developer API - it publishes monthly PDF timetables at acju.lk - so the
 * official timetable for the whole year is built into the app instead.
 * Times change day by day exactly as in the printed ACJU timetable, and the
 * board works fully offline. The Aladhan API is still called (best effort)
 * only to fetch the Hijri date for display, and as the time source for the
 * one city without a verified ACJU dataset (Puttalam).
 *
 * FALLBACK - Aladhan API:
 *   https://api.aladhan.com/v1/timings/{DD-MM-YYYY}?latitude=..&longitude=..&method=..&school=..
 * If that also fails, DayTimes.fallback() is used so the app never shows blank.
 */
object PrayerRepository {
    private val NAMES = listOf(
        "Fajr" to "الفجر", "Sunrise" to "الشروق", "Dhuhr" to "الظهر",
        "Asr" to "العصر", "Maghrib" to "المغرب", "Isha" to "العشاء"
    )

    suspend fun fetch(city: City, date: LocalDate = LocalDate.now(), settings: AppSettings = AppSettings()): DayTimes = withContext(Dispatchers.IO) {
        // ACJU timetable first - it is the timetable Sri Lankan mosques follow.
        acjuDay(city, date, settings)?.let { acju ->
            val hijri = try { fetchHijri(city, date, settings) } catch (e: Exception) { null }
            return@withContext if (hijri != null) acju.copy(hijri = hijri) else acju
        }
        try {
            val text = callApi(city, date, settings)
            parse(text, date, settings)
        } catch (e: Exception) {
            adjustedFallback(date, settings, city)
        }
    }

    /** Today's times straight from the built-in ACJU timetable, with the user's
     *  Iqamah offsets and Adhan corrections applied. Null if the city has no ACJU dataset. */
    fun acjuDay(city: City, date: LocalDate, settings: AppSettings): DayTimes? {
        val zone = city.acjuZone ?: return null
        val t = AcjuTimes.times(zone, date) ?: return null
        return DayTimes(
            date = date,
            hijri = "Hijri date available online",
            source = "ACJU timetable • Sri Lanka (official)",
            prayers = NAMES.mapIndexed { i, (name, ar) ->
                Prayer(name, ar,
                    t[i].plusMinutes(settings.adjustmentFor(name).toLong()),
                    settings.iqamahFor(name),
                    isPrayer = name != "Sunrise")
            }
        )
    }

    /** Instant offline times with the user's Iqamah / correction settings applied.
     *  Shown immediately on startup so the board never sits on a loading spinner.
     *  For ACJU cities this is the exact ACJU timetable; other cities get the
     *  approximate Colombo fallback until the API fetch returns. */
    fun adjustedFallback(date: LocalDate, settings: AppSettings, city: City? = null): DayTimes {
        if (city != null) acjuDay(city, date, settings)?.let { return it }
        val fb = DayTimes.fallback(date)
        return fb.copy(prayers = fb.prayers.map { pr ->
            pr.copy(time = pr.time.plusMinutes(settings.adjustmentFor(pr.name).toLong()),
                    iqamahOffsetMin = settings.iqamahFor(pr.name))
        })
    }

    private fun callApi(city: City, date: LocalDate, settings: AppSettings): String {
        val dateStr = date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
        val url = URL("https://api.aladhan.com/v1/timings/$dateStr?latitude=${city.lat}&longitude=${city.lng}&method=${settings.method}&school=${settings.asrSchool}")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000; readTimeout = 5000; requestMethod = "GET"
        }
        return conn.inputStream.bufferedReader().readText()
    }

    private fun fetchHijri(city: City, date: LocalDate, settings: AppSettings): String? {
        val root = JSONObject(callApi(city, date, settings)).getJSONObject("data")
        val hijriObj = root.getJSONObject("date").getJSONObject("hijri")
        return "${hijriObj.getString("day")} ${hijriObj.getJSONObject("month").getString("en")} ${hijriObj.getString("year")} AH"
    }

    private fun parse(json: String, date: LocalDate, settings: AppSettings): DayTimes {
        val root = JSONObject(json).getJSONObject("data")
        val timings = root.getJSONObject("timings")
        val hijriObj = root.getJSONObject("date").getJSONObject("hijri")
        val hijri = "${hijriObj.getString("day")} ${hijriObj.getJSONObject("month").getString("en")} ${hijriObj.getString("year")} AH"

        fun parseTime(key: String): LocalTime {
            // API returns "04:51 (IST)" or "04:51 (+0530)" - take first 5 chars
            val raw = timings.getString(key).trim().take(5)
            return LocalTime.parse(raw, DateTimeFormatter.ofPattern("HH:mm"))
        }
        return DayTimes(
            date = date, hijri = hijri, source = "Live • Aladhan • Muslim World League • Shafi Asr",
            prayers = NAMES.map { (name, ar) ->
                Prayer(name, ar,
                    parseTime(name).plusMinutes(settings.adjustmentFor(name).toLong()),
                    settings.iqamahFor(name),
                    isPrayer = name != "Sunrise")
            }
        )
    }
}
