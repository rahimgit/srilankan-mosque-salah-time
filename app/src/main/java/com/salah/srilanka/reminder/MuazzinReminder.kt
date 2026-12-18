package com.salah.srilanka.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.salah.srilanka.MainActivity
import com.salah.srilanka.data.PrayerRepository
import com.salah.srilanka.settings.SettingsStore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Muazzin reminder — PHONE ONLY.
 *
 * When enabled in Settings (default OFF, so the mosque TV never rings),
 * the phone rings a few minutes before each Adhan so the muazzin can
 * come and recite it. Uses the built-in ACJU timetable, so it works
 * offline and the times change day by day automatically.
 *
 * Alarms are (re)scheduled on app open, on phone restart, after each
 * reminder fires, and whenever the setting changes.
 */
object MuazzinReminder {
    private val ZONE: ZoneId = ZoneId.of("Asia/Colombo")
    private val PRAYERS = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha")
    private const val REQUEST_BASE = 100

    fun reschedule(context: Context) {
        val settings = SettingsStore.load(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // Always clear first, so turning the setting off cancels everything.
        PRAYERS.indices.forEach { i ->
            am.cancel(pendingIntent(context, i, PRAYERS[i], ""))
        }
        if (!settings.muazzinReminder) return

        val now = LocalDateTime.now(ZONE)
        PRAYERS.forEachIndexed { i, name ->
            val next = nextAdhan(context, name, now) ?: return@forEachIndexed
            val ringAt = next.minusMinutes(settings.reminderMinutes.toLong())
            if (ringAt.isBefore(now)) return@forEachIndexed
            val triggerMs = ringAt.atZone(ZONE).toInstant().toEpochMilli()
            val adhanLabel = next.format(DateTimeFormatter.ofPattern("h:mm a"))
            val pi = pendingIntent(context, i, name, adhanLabel)
            try {
                if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
                }
            } catch (e: SecurityException) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }
        }
    }

    /** Next Adhan datetime for [name] whose reminder time is still in the future. */
    private fun nextAdhan(context: Context, name: String, now: LocalDateTime): LocalDateTime? {
        val settings = SettingsStore.load(context)
        val city = settings.city()
        for (offset in 0..1) {
            val date: LocalDate = now.toLocalDate().plusDays(offset.toLong())
            val day = PrayerRepository.adjustedFallback(date, settings, city)
            val prayer = day.prayers.firstOrNull { it.name == name } ?: continue
            val adhan = LocalDateTime.of(date, prayer.time)
            if (adhan.minusMinutes(settings.reminderMinutes.toLong()).isAfter(now)) return adhan
        }
        return null
    }

    private fun pendingIntent(context: Context, index: Int, prayer: String, adhanLabel: String): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("prayer", prayer)
            putExtra("adhan", adhanLabel)
        }
        return PendingIntent.getBroadcast(
            context, REQUEST_BASE + index, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/** Fires at reminder time: loud alarm-style notification, then reschedules. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayer = intent.getStringExtra("prayer") ?: "Prayer"
        val adhan = intent.getStringExtra("adhan") ?: ""
        val settings = SettingsStore.load(context)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                "adhan_reminder", "Adhan reminder", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Rings before Adhan time for the muazzin"
                setSound(
                    alarmSound,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
            }
            nm.createNotificationChannel(channel)
        }

        val openApp = PendingIntent.getActivity(
            context, 200, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, "adhan_reminder")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("$prayer Adhan in ${settings.reminderMinutes} minutes")
            .setContentText("Assalamu Alaikum — $prayer Adhan at $adhan, ${settings.mosqueName}")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setSound(alarmSound)
            .setVibrate(longArrayOf(0, 600, 300, 600, 300, 600))
            .setFullScreenIntent(openApp, true)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        nm.notify(300 + prayer.hashCode().mod(50), notification)

        // Schedule the next round (tomorrow's same prayer, etc.)
        MuazzinReminder.reschedule(context)
    }
}

/** Re-arm reminders after the phone restarts. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            MuazzinReminder.reschedule(context)
        }
    }
}
