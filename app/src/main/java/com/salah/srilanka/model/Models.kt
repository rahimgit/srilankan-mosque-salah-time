package com.salah.srilanka.model

import java.time.LocalDate
import java.time.LocalTime

data class City(val name: String, val lat: Double, val lng: Double) {
    companion object {
        // Major Sri Lanka cities - times shift 1-4 mins across the island
        val SRI_LANKA = listOf(
            City("Veyangoda", 7.1535, 80.0597), // Default - Masjidul Haram, Veyangoda (Gampaha District)
            City("Colombo", 6.9271, 79.8612),
            City("Kandy", 7.2906, 80.6337),
            City("Galle", 6.0535, 80.2210),
            City("Jaffna", 9.6615, 80.0255),
            City("Negombo", 7.2008, 79.8737),
            City("Kalmunai", 7.4090, 81.8275),
            City("Trincomalee", 8.5874, 81.2152),
            City("Batticaloa", 7.7170, 81.7000),
            City("Anuradhapura", 8.3114, 80.4037),
            City("Kurunegala", 7.4863, 80.3623),
            City("Ratnapura", 6.7056, 80.3847),
            City("Badulla", 6.9934, 81.0550),
            City("Puttalam", 8.0362, 79.8283),
            City("Beruwala", 6.4788, 79.9823),
            City("Akkaraipattu", 7.2172, 81.8524),
        )
    }
}

data class Prayer(
    val name: String,
    val arabic: String,
    val time: LocalTime,
    val iqamahOffsetMin: Int, // minutes after Adhan
    val isPrayer: Boolean = true // false for Sunrise
) {
    val iqamahTime: LocalTime get() = time.plusMinutes(iqamahOffsetMin.toLong())
}

data class DayTimes(
    val date: LocalDate,
    val hijri: String = "",
    val prayers: List<Prayer>,
    val source: String = "Aladhan API"
) {
    companion object {
        /**
         * Offline fallback for Colombo - 28 Nov 2026 (checked live).
         * Used only when there is no internet. Real app fetches fresh data daily,
         * so times change automatically every day as the sun position changes.
         * Source: Muslim World League (default for Sri Lanka), Shafi Asr.
         * Fajr 04:51, Sunrise 06:05, Dhuhr 11:58, Asr 15:20, Maghrib 17:51, Isha 19:00
         */
        fun fallback(date: LocalDate = LocalDate.now()): DayTimes {
            // Slight seasonal drift approximation so offline mode still changes day-to-day
            // Real dynamic change comes from the API fetch in PrayerRepository.
            val day = date.dayOfYear
            val drift = ((day - 332) / 10) // ~0 in late Nov, moves slowly
            fun t(h: Int, m: Int) = LocalTime.of(h, m).plusMinutes(drift.toLong())
            return DayTimes(
                date = date,
                hijri = "Hijri date available online",
                source = "Offline fallback (Colombo approx.) - connect to internet for exact time",
                prayers = listOf(
                    Prayer("Fajr", "الفجر", t(4, 51), 20),
                    Prayer("Sunrise", "الشروق", t(6, 5), 0, isPrayer = false),
                    Prayer("Dhuhr", "الظهر", t(11, 58), 15),
                    Prayer("Asr", "العصر", t(15, 20), 15),
                    Prayer("Maghrib", "المغرب", t(17, 51), 10),
                    Prayer("Isha", "العشاء", t(19, 0), 15),
                )
            )
        }
    }
}

/**
 * Iqamah offsets commonly used in Sri Lanka mosques.
 * Users can edit these in Settings in the UI (stored in SharedPreferences in full version).
 * Fajr 20m, Dhuhr 15m (Jumu'ah Fri ~12:30-13:00 fixed in many mosques), Asr 15m, Maghrib 10m, Isha 15m
 */
object IqamahDefaults {
    const val FAJR = 20
    const val DHUHR = 15
    const val ASR = 15
    const val MAGHRIB = 10
    const val ISHA = 15
    const val JUMUAH_FIXED = "13:00" // Friday - many SL mosques fix Jumu'ah Iqamah, make configurable
}
