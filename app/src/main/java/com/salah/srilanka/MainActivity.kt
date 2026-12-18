package com.salah.srilanka

import android.os.Bundle
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.salah.srilanka.data.PrayerRepository
import com.salah.srilanka.reminder.MuazzinReminder
import com.salah.srilanka.settings.SettingsStore
import com.salah.srilanka.model.*
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MuazzinReminder.reschedule(this) // phone only; no-op unless enabled in Settings
        setContent { SalahApp() }
    }
}

private val Green = Color(0xFF0B6B3A)
private val LightGreen = Color(0xFFE6F4EA)
private val Gold = Color(0xFFC9A227)
private val fmt12 = DateTimeFormatter.ofPattern("hh:mm a")

@Composable
fun SalahApp() {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(SettingsStore.load(context)) }
    val city = settings.city()
    var showWelcome by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(4000); showWelcome = false }
    var day by remember { mutableStateOf<DayTimes>(PrayerRepository.adjustedFallback(LocalDate.now(ZoneId.of("Asia/Colombo")), settings, settings.city())) }
    var now by remember { mutableStateOf(LocalDateTime.now(ZoneId.of("Asia/Colombo"))) }

    LaunchedEffect(settings) { day = PrayerRepository.fetch(city, LocalDate.now(ZoneId.of("Asia/Colombo")), settings) }
    LaunchedEffect(Unit) {
        var lastDate = LocalDate.now(ZoneId.of("Asia/Colombo"))
        while (true) {
            now = LocalDateTime.now(ZoneId.of("Asia/Colombo"))
            val fresh = SettingsStore.load(context)
            if (fresh != settings) settings = fresh
            val today = now.toLocalDate()
            if (today != lastDate) { lastDate = today; day = PrayerRepository.fetch(settings.city(), today, settings) }
            delay(1000)
        }
    }

    if (showWelcome) {
        WelcomeScreen(settings.mosqueName, settings.mosqueArea) { showWelcome = false }
        return
    }

    MaterialTheme {
        Column(Modifier.fillMaxSize().background(Color(0xFFF7F7F2))) {
            // Header
            Column(Modifier.fillMaxWidth().background(Green).padding(20.dp)) {
                Text("Salah Times — Sri Lanka", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(now.format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy • hh:mm:ss a")), color = Color.White.copy(.85f), fontSize = 13.sp)
                day?.let { Text(it.hijri, color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {}, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text("📍 ${city.name}") }
                    OutlinedButton(onClick = { context.startActivity(Intent(context, SettingsActivity::class.java)) }, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) { Text("⚙ Settings") }
                }
                Text(settings.mosqueName + " • " + settings.mosqueArea, color = Color.White.copy(.85f), fontSize = 12.sp)
            }

            val currentDay = day
            run {
                val (nextPrayer, nextAdhanIn, iqamahPrayer, iqamahIn) = remember(now, currentDay) {
                    computeCountdowns(currentDay, now, settings.jummahTime())
                }

                // Loud beep the moment the Iqamah countdown finishes
                var prevIqamahName by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(iqamahPrayer?.name) {
                    val cur = iqamahPrayer?.name
                    if (prevIqamahName != null && cur == null && settings.beepOnIqamah) IqamahBeep.play()
                    prevIqamahName = cur
                }

                // Full-screen Iqamah popup while the countdown runs, then the
                // dua screensaver while the prayer is in progress
                val saverPrayer = remember(now, currentDay, settings.saverMinutes) { screensaverPrayer(currentDay, now, settings.saverMinutes.toLong(), settings.jummahTime()) }
                val popupProps = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)
                if (iqamahPrayer != null && iqamahIn != null) {
                    Dialog(onDismissRequest = {}, properties = popupProps) {
                        IqamahFullScreen(iqamahPrayer!!, iqamahIn!!, settings.textScale, iqamahPrayer!!.effectiveIqamah(now.toLocalDate(), settings.jummahTime()))
                    }
                } else if (saverPrayer != null) {
                    Dialog(onDismissRequest = {}, properties = popupProps) {
                        DuaScreensaver(saverPrayer.name, now, settings.textScale)
                    }
                }

                // === IQAMAH / NEXT PRAYER COUNTDOWN CARD ===
                Card(
                    Modifier.fillMaxWidth().padding(16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(4.dp)
                ) {
                    Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (iqamahPrayer != null && iqamahIn != null) {
                            // Adhan has happened, we are waiting for Iqamah - THIS is the Iqamah countdown
                            Text("IQAMAH IN", color = Green, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(formatDuration(iqamahIn), fontSize = (42 * settings.textScale).sp, fontWeight = FontWeight.Bold, color = Green)
                            Text("${iqamahPrayer.name} Iqamah at ${iqamahPrayer.effectiveIqamah(now.toLocalDate(), settings.jummahTime()).format(fmt12)}  •  Adhan was ${iqamahPrayer.time.format(fmt12)}",
                                fontSize = 13.sp, color = Color.Gray)
                            LinearProgressIndicator(
                                progress = { val span = java.time.Duration.between(iqamahPrayer.time, iqamahPrayer.effectiveIqamah(now.toLocalDate(), settings.jummahTime())).seconds.coerceAtLeast(1); 1f - (iqamahIn.seconds.toFloat() / span) },
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp), color = Gold
                            )
                        } else if (nextPrayer != null && nextAdhanIn != null) {
                            Text("NEXT PRAYER", color = Color.Gray, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(nextPrayer.name, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Text(formatDuration(nextAdhanIn), fontSize = (42 * settings.textScale).sp, fontWeight = FontWeight.Bold, color = Green)
                            Text("Adhan ${nextPrayer.time.format(fmt12)}  •  Iqamah ${nextPrayer.effectiveIqamah(now.toLocalDate(), settings.jummahTime()).format(fmt12)}", fontSize = 13.sp, color = Color.Gray)
                        } else {
                            Text("All prayers completed for today", fontWeight = FontWeight.Bold)
                            Text("Fajr tomorrow will load at midnight", color = Color.Gray, fontSize = 13.sp)
                        }
                    }
                }

                // Prayer list
                LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(currentDay.prayers) { p ->
                        val isNext = p == nextPrayer
                        val isIqamahNow = p == iqamahPrayer
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = if (isNext || isIqamahNow) LightGreen else Color.White)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${p.name}  ${p.arabic}", fontWeight = if (isNext || isIqamahNow) FontWeight.Bold else FontWeight.Medium, fontSize = 16.sp)
                                    if (p.isPrayer) Text("Iqamah ${p.effectiveIqamah(now.toLocalDate(), settings.jummahTime()).format(fmt12)}", fontSize = 12.sp, color = Color.Gray)
                                    else Text("No Iqamah", fontSize = 12.sp, color = Color.Gray)
                                }
                                Text(p.time.format(fmt12), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (isNext) Green else Color.Black)
                                if (isIqamahNow) Text("  • IQAMAH SOON", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(8.dp))
                        Text("Source: ${currentDay.source}\nTimezone: Asia/Colombo (UTC+5:30) • Auto-updates daily at midnight\nTap ⚙ Settings to change Iqamah times, Adhan corrections, city, calculation method, theme and text size — no code changes needed.",
                            fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(bottom = 20.dp))
                    }
                }
            }
        }
    }
}

/** Returns: nextPrayer, timeUntilAdhan, iqamahPrayer (if we are between Adhan and Iqamah), timeUntilIqamah */
fun computeCountdowns(day: DayTimes, now: LocalDateTime, jummahIqamah: LocalTime = LocalTime.of(13, 0)): CountdownState {
    val today = now.toLocalDate()
    for (p in day.prayers.filter { it.isPrayer }) {
        val adhanDT = LocalDateTime.of(today, p.time)
        // Friday Dhuhr = Jummah: count from Adhan to the fixed Jummah Iqamah (1:00 PM)
        val iqamahDT = LocalDateTime.of(today, p.effectiveIqamah(today, jummahIqamah))
        if (now.isBefore(adhanDT)) {
            return CountdownState(p, Duration.between(now, adhanDT), null, null)
        }
        if (now.isBefore(iqamahDT)) {
            // Between Adhan and Iqamah -> Iqamah countdown is active
            return CountdownState(null, null, p, Duration.between(now, iqamahDT))
        }
    }
    return CountdownState(null, null, null, null)
}
data class CountdownState(val next: Prayer?, val nextIn: Duration?, val iqamah: Prayer?, val iqamahIn: Duration?)

/**
 * Loud beep played when the Iqamah countdown reaches zero - time to stand for prayer.
 * Uses the ALARM audio stream at maximum volume so it is heard over the TV speakers
 * even if the media volume is low. Three long beeps, about a second apart.
 * No audio file needed - the tone is generated by the device.
 */
object IqamahBeep {
    private var generator: ToneGenerator? = null

    fun play() {
        try {
            generator?.release()
            val gen = ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME)
            generator = gen
            val handler = Handler(Looper.getMainLooper())
            for (i in 0..2) {
                handler.postDelayed({
                    try { gen.startTone(ToneGenerator.TONE_PROP_BEEP2, 900) } catch (e: Exception) { }
                }, i * 1300L)
            }
            handler.postDelayed({
                try { gen.release() } catch (e: Exception) { }
                if (generator == gen) generator = null
            }, 3 * 1300L + 1000L)
        } catch (e: Exception) { }
    }
}

fun formatDuration(d: Duration): String {
    val s = d.seconds.coerceAtLeast(0)
    return String.format("%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
}
