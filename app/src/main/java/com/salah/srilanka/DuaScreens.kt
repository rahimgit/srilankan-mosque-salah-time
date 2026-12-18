package com.salah.srilanka

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salah.srilanka.model.DayTimes
import com.salah.srilanka.model.Prayer
import com.salah.srilanka.model.effectiveIqamah
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** A dua shown on the screensaver, with its Arabic text and English meaning. */
data class Dua(val arabic: String, val english: String, val source: String)

val DUAS = listOf(
    Dua(
        "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ",
        "Our Lord, give us good in this world and good in the Hereafter, and shield us from the punishment of the Fire.",
        "Qur'an 2:201"
    ),
    Dua(
        "اللَّهُمَّ إِنِّي أَسْأَلُكَ الْعَفْوَ وَالْعَافِيَةَ فِي الدُّنْيَا وَالْآخِرَةِ",
        "O Allah, I ask You for pardon and well-being in this life and in the Hereafter.",
        "Hadith - Ibn Majah"
    ),
    Dua(
        "رَبِّ اشْرَحْ لِي صَدْرِي وَيَسِّرْ لِي أَمْرِي",
        "My Lord, expand for me my chest, and ease for me my task.",
        "Qur'an 20:25-26"
    ),
    Dua(
        "اللَّهُمَّ أَعِنِّي عَلَى ذِكْرِكَ وَشُكْرِكَ وَحُسْنِ عِبَادَتِكَ",
        "O Allah, help me to remember You, to thank You, and to worship You in the best manner.",
        "Hadith - Abu Dawud"
    ),
    Dua(
        "رَبَّنَا اغْفِرْ لَنَا وَلِإِخْوَانِنَا الَّذِينَ سَبَقُونَا بِالْإِيمَانِ",
        "Our Lord, forgive us and our brothers who preceded us in faith.",
        "Qur'an 59:10"
    )
)

private val SaverBg = Color(0xFF07231A)
private val SaverGold = Color(0xFFC9A227)
private val SaverOrange = Color(0xFFFF8C1A)

/**
 * Full-screen popup shown while the Iqamah countdown is running
 * (between Adhan and Iqamah). Below the countdown, in orange:
 * this is the best time to make dua.
 */
@Composable
fun IqamahFullScreen(prayer: Prayer, remaining: Duration, scale: Float, iqamahAt: LocalTime = prayer.iqamahTime) {
    val fmt = DateTimeFormatter.ofPattern("hh:mm a")
    Box(
        Modifier.fillMaxSize().background(SaverBg).padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                prayer.name.uppercase(),
                color = SaverGold, fontWeight = FontWeight.Bold,
                fontSize = (34 * scale).sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "IQAMAH IN",
                color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold,
                fontSize = (22 * scale).sp, textAlign = TextAlign.Center
            )
            Text(
                formatDuration(remaining),
                color = Color.White, fontWeight = FontWeight.Bold,
                fontSize = (110 * scale).sp, textAlign = TextAlign.Center
            )
            Text(
                "Iqamah at ${iqamahAt.format(fmt)}",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = (20 * scale).sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(36.dp))
            Text(
                "The Best Time to Make Dua",
                color = SaverOrange, fontWeight = FontWeight.Bold,
                fontSize = (30 * scale).sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Dua made between the Adhan and the Iqamah is not rejected.",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = (18 * scale).sp, textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Screensaver shown after the Iqamah countdown ends, while the prayer is
 * being performed: a dua in Arabic with its English meaning.
 * The dua changes every 45 seconds.
 */
@Composable
fun DuaScreensaver(prayerName: String, now: LocalDateTime, scale: Float) {
    val dua = DUAS[((now.toEpochSecond(ZoneOffset.UTC) / 45) % DUAS.size).toInt()]
    Box(
        Modifier.fillMaxSize().background(SaverBg).padding(36.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "$prayerName prayer is in progress",
                color = Color.White.copy(alpha = 0.75f), fontWeight = FontWeight.SemiBold,
                fontSize = (20 * scale).sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            Text(
                "DUA",
                color = SaverGold, fontWeight = FontWeight.Bold,
                fontSize = (22 * scale).sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Text(
                dua.arabic,
                color = Color.White, fontWeight = FontWeight.Bold,
                fontSize = (36 * scale).sp, lineHeight = (54 * scale).sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Text(
                dua.english,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = (21 * scale).sp, lineHeight = (30 * scale).sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Text(
                dua.source,
                color = SaverOrange, fontWeight = FontWeight.SemiBold,
                fontSize = (16 * scale).sp, textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * The prayer whose Iqamah has just passed and whose congregation prayer is
 * still going on (within [minutes] of the Iqamah time), or null.
 * Used to decide when to show the dua screensaver.
 */
fun screensaverPrayer(day: DayTimes, now: LocalDateTime, minutes: Long = 3, jummahIqamah: LocalTime = LocalTime.of(13, 0)): Prayer? {
    val today = now.toLocalDate()
    return day.prayers.filter { it.isPrayer }.lastOrNull { p ->
        val iq = LocalDateTime.of(today, p.effectiveIqamah(today, jummahIqamah))
        !now.isBefore(iq) && now.isBefore(iq.plusMinutes(minutes))
    }
}
