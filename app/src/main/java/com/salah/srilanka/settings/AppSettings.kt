package com.salah.srilanka.settings

import android.content.Context
import com.salah.srilanka.model.City
import com.salah.srilanka.model.IqamahDefaults
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * All user-configurable settings, saved on the device (SharedPreferences).
 * Edited in SettingsActivity, read by both the TV board and the phone view.
 * Nothing here needs code changes anymore - mosque staff can adjust it on screen.
 */
data class AppSettings(
    // ---- Timing ----
    val cityName: String = "Veyangoda",
    val method: Int = 3,                 // Aladhan calculation method
    val methodLabel: String = "Muslim World League",
    val asrSchool: Int = 0,              // 0 = Shafi, 1 = Hanafi
    val iqamahFajr: Int = IqamahDefaults.FAJR,
    val iqamahDhuhr: Int = IqamahDefaults.DHUHR,
    val iqamahAsr: Int = IqamahDefaults.ASR,
    val iqamahMaghrib: Int = IqamahDefaults.MAGHRIB,
    val iqamahIsha: Int = IqamahDefaults.ISHA,
    val jummahIqamah: String = IqamahDefaults.JUMUAH_FIXED, // "HH:mm", Friday only
    // Manual correction of the calculated Adhan time, in minutes (-30..+30)
    val adjFajr: Int = 0,
    val adjSunrise: Int = 0,
    val adjDhuhr: Int = 0,
    val adjAsr: Int = 0,
    val adjMaghrib: Int = 0,
    val adjIsha: Int = 0,

    // ---- Look & feel ----
    val themeName: String = "LIGHT",     // LIGHT, EMERALD, CLASSIC_DARK, MIDNIGHT, ROYAL_BLUE
    val textScale: Float = 1.0f,         // 0.85 small, 1.0 normal, 1.15 large
    val showSeconds: Boolean = true,
    val beepOnIqamah: Boolean = true,    // loud beep when the Iqamah countdown reaches zero
    val saverMinutes: Int = 3,           // how long the dua screensaver shows after Iqamah (minutes)
    // Muazzin reminder: phone-only alarm a few minutes before each Adhan.
    // Default OFF so the mosque TV never rings; turn ON only on the muazzin's phone.
    val muazzinReminder: Boolean = false,
    val reminderMinutes: Int = 3,        // minutes before Adhan to ring
    val mosqueName: String = "MASJIDUL HARAM",
    val mosqueArea: String = "Veyangoda, Sri Lanka",
    val announcement: String = "Assalamu Alaikum! Please keep mobile phones silent."
) {
    fun city(): City = City.SRI_LANKA.firstOrNull { it.name == cityName } ?: City.SRI_LANKA.first()

    fun iqamahFor(prayer: String): Int = when (prayer) {
        "Fajr" -> iqamahFajr
        "Dhuhr" -> iqamahDhuhr
        "Asr" -> iqamahAsr
        "Maghrib" -> iqamahMaghrib
        "Isha" -> iqamahIsha
        else -> 0
    }

    fun adjustmentFor(prayer: String): Int = when (prayer) {
        "Fajr" -> adjFajr
        "Sunrise" -> adjSunrise
        "Dhuhr" -> adjDhuhr
        "Asr" -> adjAsr
        "Maghrib" -> adjMaghrib
        "Isha" -> adjIsha
        else -> 0
    }

    fun jummahTime(): LocalTime = try {
        LocalTime.parse(jummahIqamah, DateTimeFormatter.ofPattern("HH:mm"))
    } catch (e: Exception) { LocalTime.of(13, 0) }

    companion object {
        val METHODS = listOf(
            3 to "Muslim World League",
            1 to "Karachi (Univ. of Islamic Sciences)",
            4 to "Umm Al-Qura, Makkah",
            5 to "ISNA (North America)",
            11 to "Singapore",
            17 to "JAKIM (Malaysia)"
        )
        val THEMES = listOf("LIGHT", "EMERALD", "CLASSIC_DARK", "MIDNIGHT", "ROYAL_BLUE")
    }
}

object SettingsStore {
    private const val PREFS = "salah_settings"

    fun load(context: Context): AppSettings {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val d = AppSettings()
        return AppSettings(
            cityName = p.getString("cityName", d.cityName) ?: d.cityName,
            method = p.getInt("method", d.method),
            methodLabel = p.getString("methodLabel", d.methodLabel) ?: d.methodLabel,
            asrSchool = p.getInt("asrSchool", d.asrSchool),
            iqamahFajr = p.getInt("iqamahFajr", d.iqamahFajr),
            iqamahDhuhr = p.getInt("iqamahDhuhr", d.iqamahDhuhr),
            iqamahAsr = p.getInt("iqamahAsr", d.iqamahAsr),
            iqamahMaghrib = p.getInt("iqamahMaghrib", d.iqamahMaghrib),
            iqamahIsha = p.getInt("iqamahIsha", d.iqamahIsha),
            jummahIqamah = p.getString("jummahIqamah", d.jummahIqamah) ?: d.jummahIqamah,
            adjFajr = p.getInt("adjFajr", 0),
            adjSunrise = p.getInt("adjSunrise", 0),
            adjDhuhr = p.getInt("adjDhuhr", 0),
            adjAsr = p.getInt("adjAsr", 0),
            adjMaghrib = p.getInt("adjMaghrib", 0),
            adjIsha = p.getInt("adjIsha", 0),
            themeName = p.getString("themeName", d.themeName) ?: d.themeName,
            textScale = p.getFloat("textScale", d.textScale),
            showSeconds = p.getBoolean("showSeconds", d.showSeconds),
            beepOnIqamah = p.getBoolean("beepOnIqamah", d.beepOnIqamah),
            saverMinutes = p.getInt("saverMinutes", d.saverMinutes),
            muazzinReminder = p.getBoolean("muazzinReminder", d.muazzinReminder),
            reminderMinutes = p.getInt("reminderMinutes", d.reminderMinutes),
            mosqueName = p.getString("mosqueName", d.mosqueName) ?: d.mosqueName,
            mosqueArea = p.getString("mosqueArea", d.mosqueArea) ?: d.mosqueArea,
            announcement = p.getString("announcement", d.announcement) ?: d.announcement
        )
    }

    fun save(context: Context, s: AppSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("cityName", s.cityName)
            .putInt("method", s.method).putString("methodLabel", s.methodLabel)
            .putInt("asrSchool", s.asrSchool)
            .putInt("iqamahFajr", s.iqamahFajr).putInt("iqamahDhuhr", s.iqamahDhuhr)
            .putInt("iqamahAsr", s.iqamahAsr).putInt("iqamahMaghrib", s.iqamahMaghrib)
            .putInt("iqamahIsha", s.iqamahIsha)
            .putString("jummahIqamah", s.jummahIqamah)
            .putInt("adjFajr", s.adjFajr).putInt("adjSunrise", s.adjSunrise)
            .putInt("adjDhuhr", s.adjDhuhr).putInt("adjAsr", s.adjAsr)
            .putInt("adjMaghrib", s.adjMaghrib).putInt("adjIsha", s.adjIsha)
            .putString("themeName", s.themeName)
            .putFloat("textScale", s.textScale)
            .putBoolean("showSeconds", s.showSeconds)
            .putBoolean("beepOnIqamah", s.beepOnIqamah)
            .putInt("saverMinutes", s.saverMinutes)
            .putBoolean("muazzinReminder", s.muazzinReminder)
            .putInt("reminderMinutes", s.reminderMinutes)
            .putString("mosqueName", s.mosqueName).putString("mosqueArea", s.mosqueArea)
            .putString("announcement", s.announcement)
            .apply()
    }

    fun reset(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
