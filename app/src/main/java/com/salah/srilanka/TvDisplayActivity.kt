package com.salah.srilanka

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

/** Quran verses for the right-column card — rotates every hour, works offline. */
private data class QuranVerse(val ref: String, val arabic: String, val meaning: String)

private val QURAN_VERSES = listOf(
    QuranVerse("QURAN 2:43", "وَأَقِيمُوا الصَّلَاةَ", "AND ESTABLISH PRAYER"),
    QuranVerse("QURAN 2:45", "وَاسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ", "SEEK HELP THROUGH PATIENCE AND PRAYER"),
    QuranVerse("QURAN 2:152", "فَاذْكُرُونِي أَذْكُرْكُمْ", "SO REMEMBER ME; I WILL REMEMBER YOU"),
    QuranVerse("QURAN 2:186", "فَإِنِّي قَرِيبٌ", "INDEED, I AM NEAR"),
    QuranVerse("QURAN 2:201", "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً", "OUR LORD, GIVE US GOOD IN THIS WORLD"),
    QuranVerse("QURAN 2:216", "وَعَسَىٰ أَن تَكْرَهُوا شَيْئًا وَهُوَ خَيْرٌ لَّكُمْ", "PERHAPS YOU DISLIKE A THING AND IT IS GOOD FOR YOU"),
    QuranVerse("QURAN 2:286", "لَا يُكَلِّفُ اللَّهُ نَفْسًا إِلَّا وُسْعَهَا", "ALLAH DOES NOT BURDEN A SOUL BEYOND ITS CAPACITY"),
    QuranVerse("QURAN 3:8", "رَبَّنَا لَا تُزِغْ قُلُوبَنَا", "OUR LORD, DO NOT LET OUR HEARTS DEVIATE"),
    QuranVerse("QURAN 3:139", "وَلَا تَهِنُوا وَلَا تَحْزَنُوا", "DO NOT WEAKEN AND DO NOT GRIEVE"),
    QuranVerse("QURAN 3:160", "إِن يَنصُرْكُمُ اللَّهُ فَلَا غَالِبَ لَكُمْ", "IF ALLAH HELPS YOU, NONE CAN OVERCOME YOU"),
    QuranVerse("QURAN 8:46", "إِنَّ اللَّهَ مَعَ الصَّابِرِينَ", "INDEED, ALLAH IS WITH THE PATIENT"),
    QuranVerse("QURAN 13:28", "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ", "VERILY, IN THE REMEMBRANCE OF ALLAH DO HEARTS FIND REST"),
    QuranVerse("QURAN 14:7", "لَئِن شَكَرْتُمْ لَأَزِيدَنَّكُمْ", "IF YOU ARE GRATEFUL, I WILL SURELY INCREASE YOU"),
    QuranVerse("QURAN 20:114", "وَقُل رَّبِّ زِدْنِي عِلْمًا", "SAY: MY LORD, INCREASE ME IN KNOWLEDGE"),
    QuranVerse("QURAN 21:87", "لَّا إِلَٰهَ إِلَّا أَنتَ سُبْحَانَكَ", "THERE IS NO DEITY EXCEPT YOU; EXALTED ARE YOU"),
    QuranVerse("QURAN 39:53", "لَا تَقْنَطُوا مِن رَّحْمَةِ اللَّهِ", "DO NOT DESPAIR OF THE MERCY OF ALLAH"),
    QuranVerse("QURAN 40:60", "ادْعُونِي أَسْتَجِبْ لَكُمْ", "CALL UPON ME; I WILL RESPOND TO YOU"),
    QuranVerse("QURAN 50:16", "وَنَحْنُ أَقْرَبُ إِلَيْهِ مِنْ حَبْلِ الْوَرِيدِ", "WE ARE CLOSER TO HIM THAN HIS JUGULAR VEIN"),
    QuranVerse("QURAN 55:13", "فَبِأَيِّ آلَاءِ رَبِّكُمَا تُكَذِّبَانِ", "SO WHICH OF THE FAVORS OF YOUR LORD WOULD YOU DENY?"),
    QuranVerse("QURAN 57:4", "وَهُوَ مَعَكُمْ أَيْنَ مَا كُنتُمْ", "HE IS WITH YOU WHEREVER YOU ARE"),
    QuranVerse("QURAN 65:3", "وَمَن يَتَوَكَّلْ عَلَى اللَّهِ فَهُوَ حَسْبُهُ", "WHOEVER RELIES UPON ALLAH — HE IS SUFFICIENT FOR HIM"),
    QuranVerse("QURAN 93:3", "مَا وَدَّعَكَ رَبُّكَ وَمَا قَلَىٰ", "YOUR LORD HAS NOT FORSAKEN YOU, NOR HAS HE DETESTED YOU"),
    QuranVerse("QURAN 94:6", "إِنَّ مَعَ الْعُسْرِ يُسْرًا", "INDEED, WITH HARDSHIP COMES EASE"),
    QuranVerse("QURAN 112:1", "قُلْ هُوَ اللَّهُ أَحَدٌ", "SAY: HE IS ALLAH, THE ONE")
)

/** One verse per hour; the day offset stops the same verse landing on the same hour daily. */
private fun verseForHour(now: LocalDateTime): QuranVerse {
    val slot = now.toLocalDate().toEpochDay() * 24 + now.hour
    return QURAN_VERSES[Math.floorMod(slot, QURAN_VERSES.size.toLong()).toInt()]
}

/** Welcome screen shown for a few seconds when the app opens. Tap to skip. */
@Composable
fun WelcomeScreen(mosqueName: String, mosqueArea: String, onDone: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xFF06281A)).clickable { onDone() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Text("🕌", fontSize = 72.sp)
            Spacer(Modifier.height(16.dp))
            Text("السَّلَامُ عَلَيْكُمْ", color = Color(0xFFC9A227), fontSize = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text("Assalamu Alaikum", color = Color(0xFFB7D8C2), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(28.dp))
            Text("نُورُ الصَّلَاة", color = Color.White, fontSize = 76.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text("N O O R   S A L A H", color = Color(0xFFC9A227), fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.width(220.dp).height(3.dp).background(Color(0xFFC9A227), RoundedCornerShape(2.dp)))
            Spacer(Modifier.height(18.dp))
            Text(mosqueName, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(mosqueArea, color = Color(0xFFB7D8C2), fontSize = 18.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            Text("Sri Lanka • ACJU Prayer Times", color = Color(0xFF8FB8A2), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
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
    var showWelcome by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(4000); showWelcome = false }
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

    if (showWelcome) {
        WelcomeScreen(mosqueName, mosqueArea) { showWelcome = false }
        return
    }

    val t = theme
    Box(Modifier.fillMaxSize().background(t.bg).padding(18.dp)) {
        val d = day
        val state = remember(now, d) { computeCountdowns(d, now, settings.jummahTime()) }

        // Loud beep the moment the Iqamah countdown finishes
        var prevIqamahName by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(state.iqamah?.name) {
            val cur = state.iqamah?.name
            if (prevIqamahName != null && cur == null && settings.beepOnIqamah) IqamahBeep.play()
            prevIqamahName = cur
        }

        // Full-screen Iqamah popup while the countdown runs, then the dua
        // screensaver while the congregation prayer is in progress
        val saverPrayer = remember(now, d, settings.saverMinutes) { screensaverPrayer(d, now, settings.saverMinutes.toLong(), settings.jummahTime()) }
        val popupProps = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)
        if (state.iqamah != null && state.iqamahIn != null) {
            Dialog(onDismissRequest = {}, properties = popupProps) {
                IqamahFullScreen(state.iqamah!!, state.iqamahIn!!, scale, state.iqamah!!.effectiveIqamah(now.toLocalDate(), settings.jummahTime()))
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
                    if (active != null) InfoCard(t, "JAMA'AT TIME", active.effectiveIqamah(now.toLocalDate(), settings.jummahTime()).format(fmt), t.accent)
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
                                    Text(if (p.isPrayer) p.effectiveIqamah(now.toLocalDate(), settings.jummahTime()).format(fmt) else "—", Modifier.weight(0.75f), color = t.accent, fontSize = (18 * scale).sp, fontWeight = FontWeight.SemiBold)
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
                    // Quran verse card — changes every hour (board recomposes each second)
                    val verse = verseForHour(now)
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = t.panel)) {
                        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(verse.ref, color = t.azan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(
                                verse.arabic, color = t.text, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2,
                                fontSize = when {
                                    verse.arabic.length <= 25 -> 26.sp
                                    verse.arabic.length <= 40 -> 22.sp
                                    else -> 19.sp
                                }
                            )
                            Text(verse.meaning, color = t.muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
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
