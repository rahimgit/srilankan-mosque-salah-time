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
 * Dynamic prayer times for Sri Lanka.
 *
 * HOW DYNAMIC WORKS:
 * - Every time the app opens (and at midnight via refresh in ViewModel), it calls:
 *   https://api.aladhan.com/v1/timings/{DD-MM-YYYY}?latitude=..&longitude=..&method=3&school=0
 * - method=3  = Muslim World League - the default method for Sri Lanka on Aladhan/eSalah
 *              Fajr 18°, Isha 17°. Karachi (method=1) is also common in SL - change METHOD to 1 if your mosque uses it.
 * - school=0 = Shafi (standard) for Asr - majority in Sri Lanka. Set 1 for Hanafi Asr.
 * - timezone is Asia/Colombo (UTC+5:30) - API returns it based on lat/lng.
 * - Because it fetches by date, times automatically shift 1-2 mins/day through the year - no hardcoded table needed.
 * - If offline, falls back to DayTimes.fallback() so the app never shows blank.
 */
object PrayerRepository {
    suspend fun fetch(city: City, date: LocalDate = LocalDate.now(), settings: AppSettings = AppSettings()): DayTimes = withContext(Dispatchers.IO) {
        try {
            val dateStr = date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
            val url = URL("https://api.aladhan.com/v1/timings/$dateStr?latitude=${city.lat}&longitude=${city.lng}&method=${settings.method}&school=${settings.asrSchool}")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000; readTimeout = 5000; requestMethod = "GET"
            }
            val text = conn.inputStream.bufferedReader().readText()
            parse(text, date, settings)
        } catch (e: Exception) {
            adjustedFallback(date, settings)
        }
    }

    /** Instant offline times with the user's Iqamah / correction settings applied.
     *  Shown immediately on startup so the board never sits on a loading spinner,
     *  then replaced by live API times when the fetch returns. */
    fun adjustedFallback(date: LocalDate, settings: AppSettings): DayTimes {
        val fb = DayTimes.fallback(date)
        return fb.copy(prayers = fb.prayers.map { pr ->
            pr.copy(time = pr.time.plusMinutes(settings.adjustmentFor(pr.name).toLong()),
                    iqamahOffsetMin = settings.iqamahFor(pr.name))
        })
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
            prayers = listOf("Fajr" to "الفجر", "Sunrise" to "الشروق", "Dhuhr" to "الظهر", "Asr" to "العصر", "Maghrib" to "المغرب", "Isha" to "العشاء").map { (name, ar) ->
                Prayer(name, ar,
                    parseTime(name).plusMinutes(settings.adjustmentFor(name).toLong()),
                    settings.iqamahFor(name),
                    isPrayer = name != "Sunrise")
            }
        )
    }
}
