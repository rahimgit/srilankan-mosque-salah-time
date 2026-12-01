package com.salah.srilanka

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import com.salah.srilanka.settings.SettingsStore
import com.salah.srilanka.model.*
import kotlinx.coroutines.delay
import java.time.*
import java.time.format.DateTimeFormatter

/**
 * MosqueHood TV-style board - matched to the video at 0:43-1:01
 * (verified frame-by-frame):
 *
 * 3-COLUMN LIGHT DASHBOARD (default theme = Light, as in the video)
 *  Left:  Day/Date + live clock (hh:mm:ss a) | "<NEXT> STARTS IN 00:00:00" mint card
 *         | JAMA'AT TIME | TEMPERATURE | TODAY IS <Hijri month> | HIJRI DATE | DATE
 *  Centre: TODAY'S PRAYER TIMES - AZAN (brown/orange) | JAMA'AT (green) columns
 *          Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha, Jummah
 *          Next prayer row = pale green fill + brown/orange border
 *  Right: Quran 2:43 card (Arabic + "AND ESTABLISH PRAYER") | SAHR ENDS / IFTAR IN
 *         | TOMORROW | Mosque card (name + city + settings)
 *  Footer: green ANNOUNCEMENT pill + "Assalamu Alaikum! Please keep mobile phones silent."
 *
 * Themes from 0:26-0:41: Classic Dark, Midnight, Light (default), Emerald, Royal Blue
 * Sri Lanka data: dynamic Aladhan fetch (MWL, Shafi) - NOT the demo's frozen/wrong times.
 * The video demo had Sunrise 12:37 AM etc. - those were placeholder errors, we use real times.
 */

enum class DisplayTheme(val bg: Color, val panel: Color, val text: Color, val accent: Color, val azan: Color, val muted: Color) {
    LIGHT(Color(0xFFF2F2ED), Color.White, Color(0xFF111111), Color(0xFF0B6B3A), Color(0xFFB25F1E), Color(0xFF666666)),
    EMERALD(Color(0xFF06281A), Color(0xFF0B3D27), Color.White, Color(0xFF2ECC71), Color(0xFFFFB26B), Color(0xFFB7D8C2)),
    CLASSIC_DARK(Color(0xFF101010), Color(0xFF1C1C1C), Color.White, Color(0xFF9B7EDE), Color(0xFFFFB26B), Color(0xFFCCCCCC)),
    MIDNIGHT(Color(0xFF000000), Color(0xFF141414), Color.White, Color(0xFF5B8DEF), Color(0xFFFFB26B), Color(0xFFAAAAAA)),
    ROYAL_BLUE(Color(0xFF0A1A3F), Color(0xFF12265C), Color.White, Color(0xFF4FC3F7), Color(0xFFFFB26B), Color(0xFFB8C4E8))
}

class TvDisplayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { TvBoard() }
    }
}

@Composable
private fun InfoCard(theme: DisplayTheme, label: String, value: String, valueColor: Color = Color.Unspecified, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = theme.panel)) {
        Column(Modifier.padding(10.dp)) {
            Text(label, color = theme.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(value, color = if (valueColor == Color.Unspecified) theme.text else valueColor, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
fun TvBoard() {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(SettingsStore.load(context)) }
    val city = settings.city()
    val theme = try { DisplayTheme.valueOf(settings.themeName) } catch (e: Exception) { DisplayTheme.LIGHT }
    val mosqueName = settings.mosqueName
    val mosqueArea = settings.mosqueArea
    val scale = settings.textScale
    var day by remember { mutableStateOf<DayTimes>(PrayerRepository.adjustedFallback(LocalDate.now(ZoneId.of("Asia/Colombo")), settings, settings.city())) }
    var now by remember { mutableStateOf(LocalDateTime.now(ZoneId.of("Asia/Colombo"))) }

    LaunchedEffect(settings) { day = PrayerRepository.fetch(city, LocalDate.now(ZoneId.of("Asia/Colombo")), settings) }
    LaunchedEffect(Unit) {
        var last = LocalDate.now(ZoneId.of("Asia/Colombo"))
        while (true) {
            now = LocalDateTime.now(ZoneId.of("Asia/Colombo"))
            // Pick up Settings changes (saved in SettingsActivity) within a second, no restart needed
            val fresh = SettingsStore.load(context)
            if (fresh != settings) settings = fresh
            if (now.toLocalDate() != last) { last = now.toLocalDate(); day = PrayerRepository.fetch(settings.city(), last, settings) }
            delay(1000)
        }
    }

    val t = theme
    Box(Modifier.fillMaxSize().background(t.bg).padding(18.dp)) {
        val d = day
        val state = remember(now, d) { computeCountdowns(d, now) }

        // Loud beep the moment the Iqamah countdown finishes
        var prevIqamahName by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(state.iqamah?.name) {
            val cur = state.iqamah?.name
            if (prevIqamahName != null && cur == null && settings.beepOnIqamah) IqamahBeep.play()
            prevIqamahName = cur
        }

        // Full-screen Iqamah popup while the countdown runs, then the dua
        // screensaver while the congregation prayer is in progress
        val saverPrayer = remember(now, d, settings.saverMinutes) { screensaverPrayer(d, now, settings.saverMinutes.toLong()) }
        val popupProps = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)
        if (state.iqamah != null && state.iqamahIn != null) {
            Dialog(onDismissRequest = {}, properties = popupProps) {
                IqamahFullScreen(state.iqamah!!, state.iqamahIn!!, scale)
            }
        } else if (saverPrayer != null) {
            Dialog(onDismissRequest = {}, properties = popupProps) {
                DuaScreensaver(saverPrayer.name, now, scale)
            }
        }
        val active = state.iqamah ?: state.next
        val countdown = state.iqamahIn ?: state.nextIn
        val isIqamah = state.iqamah != null
        val fmt = DateTimeFormatter.ofPattern("hh:mm a")
        // Hijri month name extracted from "25 Safar 1448 AH" style string if available
        val tomorrow = now.toLocalDate().plusDays(1).format(DateTimeFormatter.ofPattern("d MMM yyyy"))

        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {

                // ===== LEFT COLUMN =====
                Column(Modifier.weight(0.95f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = t.panel)) {
                        Column(Modifier.padding(10.dp)) {
                            Text(now.format(DateTimeFormatter.ofPattern("EEEE")).uppercase(), color = t.azan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(now.format(DateTimeFormatter.ofPattern("d MMM yyyy")).uppercase(), color = t.text, fontSize = 13.sp)
                            Text(now.format(DateTimeFormatter.ofPattern(if (settings.showSeconds) "hh:mm:ss a" else "hh:mm a")), color = t.text, fontSize = (30 * scale).sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    // Countdown - mint/green card in video. Switches to IQAMAH IN after Azan.
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = if (t == DisplayTheme.LIGHT) Color(0xFFDFF3E4) else t.panel)) {
                        Column(Modifier.padding(10.dp)) {
                            Text(
                                if (active == null) "ALL PRAYERS DONE" else if (isIqamah) "${active.name.uppercase()} IQAMAH IN" else "${active.name.uppercase()} STARTS IN",
                                color = t.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(if (countdown != null) formatDuration(countdown) else "—", color = t.accent, fontSize = (30 * scale).sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (active != null) InfoCard(t, "JAMA'AT TIME", active.iqamahTime.format(fmt), t.accent)
                    InfoCard(t, "TEMPERATURE", "29°C", modifier = Modifier) // placeholder - wire a weather API for live temp
                    InfoCard(t, "HIJRI DATE", d.hijri, t.accent)
                    InfoCard(t, "DATE", now.format(DateTimeFormatter.ofPattern("d MMMM yyyy")))
                }

                // ===== CENTRE COLUMN - TODAY'S PRAYER TIMES =====
                Card(Modifier.weight(1.55f).fillMaxHeight(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = t.panel)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("TODAY'S PRAYER TIMES", color = t.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth()) {
                            Spacer(Modifier.weight(1.2f))
                            Text("AZAN", Modifier.weight(0.75f), color = t.azan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("JAMA'AT", Modifier.weight(0.75f), color = t.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        HorizontalDivider(color = t.muted.copy(alpha = .25f), modifier = Modifier.padding(vertical = 6.dp))
                        d.prayers.forEach { p ->
                            val hl = p == active
                            Card(
                                Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = if (hl && t == DisplayTheme.LIGHT) Color(0xFFDFF3E4) else if (hl) t.accent.copy(alpha = .15f) else t.panel),
                                border = if (hl) BorderStroke(1.5.dp, t.azan) else null
                            ) {
                                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp, horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${p.name.uppercase()} ${p.arabic}", Modifier.weight(1.2f), color = t.text, fontSize = (18 * scale).sp, fontWeight = if (hl) FontWeight.Bold else FontWeight.Medium)
                                    Text(p.time.format(fmt), Modifier.weight(0.75f), color = t.azan, fontSize = (18 * scale).sp, fontWeight = FontWeight.SemiBold)
                                    Text(if (p.isPrayer) p.iqamahTime.format(fmt) else "—", Modifier.weight(0.75f), color = t.accent, fontSize = (18 * scale).sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        // Jummah row - as in video (Fri Dhuhr Azan, Iqamah ~1:20 in demo; SL default 1:00, editable)
                        val dhuhr = d.prayers.find { it.name == "Dhuhr" }
                        Row(Modifier.fillMaxWidth().padding(vertical = 7.dp, horizontal = 8.dp)) {
                            Text("JUMMAH جمعة", Modifier.weight(1.2f), color = t.text, fontSize = (18 * scale).sp, fontWeight = FontWeight.Medium)
                            Text(dhuhr?.time?.format(fmt) ?: "—", Modifier.weight(0.75f), color = t.azan, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Text(settings.jummahTime().format(fmt), Modifier.weight(0.75f), color = t.accent, fontSize = (18 * scale).sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // ===== RIGHT COLUMN =====
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = t.panel)) {
                        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("QURAN 2:43", color = t.azan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("وَأَقِيمُوا الصَّلَاةَ", color = t.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Text("AND ESTABLISH PRAYER", color = t.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Sahr ends = Fajr, Iftar = Maghrib - real SL values from today's fetch
                        val fajr = d.prayers.find { it.name == "Fajr" }; val magh = d.prayers.find { it.name == "Maghrib" }
                        Card(Modifier.weight(1f), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = t.panel)) {
                            Column(Modifier.padding(10.dp)) { Text("SAHR ENDS", color = t.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(fajr?.time?.format(fmt) ?: "—", color = t.azan, fontWeight = FontWeight.Bold) }
                        }
                        Card(Modifier.weight(1f), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = t.panel)) {
                            Column(Modifier.padding(10.dp)) { Text("IFTAR", color = t.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold); Text(magh?.time?.format(fmt) ?: "—", color = t.accent, fontWeight = FontWeight.Bold) }
                        }
                    }
                    InfoCard(t, "TOMORROW", tomorrow)
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = t.panel)) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("🕌", fontSize = 24.sp, modifier = Modifier.padding(end = 10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(mosqueName, color = t.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(if (city.name == "Veyangoda") mosqueArea else "${city.name}, Sri Lanka", color = t.muted, fontSize = 12.sp)
                            }
                            Text("⚙", color = t.muted)
                        }
                    }
                    InfoCard(t, "SOURCE", "Live • MWL • Asia/Colombo", t.muted)
                    Button(
                        onClick = { context.startActivity(Intent(context, SettingsActivity::class.java)) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = t.accent)
                    ) { Text("⚙ Settings", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                }
            }

            // ===== FOOTER ANNOUNCEMENT =====
            Spacer(Modifier.height(12.dp))
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = t.panel)) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = t.accent)) {
                        Text("ANNOUNCEMENT", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                    Text("  " + settings.announcement, color = t.text, fontSize = (14 * scale).sp, modifier = Modifier.weight(1f), maxLines = 1)
                }
            }
        }
    }
}
