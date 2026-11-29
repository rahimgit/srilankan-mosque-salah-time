package com.salah.srilanka

import android.os.Bundle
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
import com.salah.srilanka.data.PrayerRepository
import com.salah.srilanka.settings.SettingsStore
import com.salah.srilanka.model.*
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
    var day by remember { mutableStateOf<DayTimes?>(null) }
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
            if (currentDay == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Green) }
            } else {
                val (nextPrayer, nextAdhanIn, iqamahPrayer, iqamahIn) = remember(now, currentDay) {
                    computeCountdowns(currentDay, now)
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
                            Text("${iqamahPrayer.name} Iqamah at ${iqamahPrayer.iqamahTime.format(fmt12)}  •  Adhan was ${iqamahPrayer.time.format(fmt12)}",
                                fontSize = 13.sp, color = Color.Gray)
                            LinearProgressIndicator(
                                progress = { 1f - (iqamahIn.seconds.toFloat() / (iqamahPrayer.iqamahOffsetMin * 60f)) },
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp), color = Gold
                            )
                        } else if (nextPrayer != null && nextAdhanIn != null) {
                            Text("NEXT PRAYER", color = Color.Gray, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(nextPrayer.name, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Text(formatDuration(nextAdhanIn), fontSize = (42 * settings.textScale).sp, fontWeight = FontWeight.Bold, color = Green)
                            Text("Adhan ${nextPrayer.time.format(fmt12)}  •  Iqamah ${nextPrayer.iqamahTime.format(fmt12)}", fontSize = 13.sp, color = Color.Gray)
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
                                    if (p.isPrayer) Text("Iqamah ${p.iqamahTime.format(fmt12)}  (+${p.iqamahOffsetMin} min)", fontSize = 12.sp, color = Color.Gray)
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
fun computeCountdowns(day: DayTimes, now: LocalDateTime): CountdownState {
    val today = now.toLocalDate()
    for (p in day.prayers.filter { it.isPrayer }) {
        val adhanDT = LocalDateTime.of(today, p.time)
        val iqamahDT = LocalDateTime.of(today, p.iqamahTime)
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

fun formatDuration(d: Duration): String {
    val s = d.seconds.coerceAtLeast(0)
    return String.format("%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
}
