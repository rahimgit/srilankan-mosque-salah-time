package com.salah.srilanka

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.AlarmManager
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.salah.srilanka.model.City
import com.salah.srilanka.reminder.MuazzinReminder
import com.salah.srilanka.settings.AppSettings
import com.salah.srilanka.settings.SettingsStore
import java.time.format.DateTimeFormatter

/**
 * Settings screen - opened with the ⚙ Settings button on the TV board / phone view.
 * Works with a TV remote (D-pad focus) and with touch.
 *
 * TIMING: city, calculation method, Asr school, Iqamah minutes per prayer,
 *         +/- minute correction per Adhan, Jummah Iqamah time.
 * LOOK & FEEL: theme, text size, clock seconds, mosque name / area, announcement.
 * Changes are saved on the device and used immediately when you go back.
 */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SettingsScreen(onDone = { finish() }) }
    }
}

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp)
        OutlinedButton(onClick = onMinus) { Text("−", fontSize = 18.sp) }
        Text(value, Modifier.width(86.dp), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        OutlinedButton(onClick = onPlus) { Text("+", fontSize = 18.sp) }
    }
}

@Composable
private fun <T> Picker(label: String, current: String, options: List<Pair<T, String>>, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp)
        Box {
            OutlinedButton(onClick = { open = true }) { Text("$current  ▾") }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (v, text) ->
                    DropdownMenuItem(text = { Text(text) }, onClick = { onPick(v); open = false })
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var s by remember { mutableStateOf(SettingsStore.load(context)) }
    fun update(next: AppSettings) { s = next; SettingsStore.save(context, next) } // save as you change
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun enableReminder(on: Boolean) {
        update(s.copy(muazzinReminder = on))
        if (on) {
            if (Build.VERSION.SDK_INT >= 33) {
                notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            if (Build.VERSION.SDK_INT >= 31) {
                val am = context.getSystemService(android.content.Context.ALARM_SERVICE) as AlarmManager
                if (!am.canScheduleExactAlarms()) {
                    try {
                        context.startActivity(Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                    } catch (e: Exception) { /* some TVs have no such screen */ }
                }
            }
        }
        MuazzinReminder.reschedule(context)
    }

    MaterialTheme {
        Column(Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState())) {
            Text("⚙ Settings", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Changes save automatically and apply when you go back.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Spacer(Modifier.height(18.dp))
            Text("TIMING", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

            Picker("City / Location", s.cityName, City.SRI_LANKA.map { it.name to it.name }) { update(s.copy(cityName = it)) }
            Picker("Calculation method", s.methodLabel, AppSettings.METHODS.map { it.first to it.second }) { m ->
                update(s.copy(method = m, methodLabel = AppSettings.METHODS.first { it.first == m }.second))
            }
            Picker("Asr calculation", if (s.asrSchool == 1) "Hanafi" else "Shafi", listOf(0 to "Shafi", 1 to "Hanafi")) { update(s.copy(asrSchool = it)) }

            Spacer(Modifier.height(10.dp))
            Text("Iqamah — minutes after Adhan", fontWeight = FontWeight.SemiBold)
            Stepper("Fajr Iqamah", "+${s.iqamahFajr} min", { update(s.copy(iqamahFajr = (s.iqamahFajr - 1).coerceAtLeast(0))) }, { update(s.copy(iqamahFajr = (s.iqamahFajr + 1).coerceAtMost(60))) })
            Stepper("Dhuhr Iqamah", "+${s.iqamahDhuhr} min", { update(s.copy(iqamahDhuhr = (s.iqamahDhuhr - 1).coerceAtLeast(0))) }, { update(s.copy(iqamahDhuhr = (s.iqamahDhuhr + 1).coerceAtMost(60))) })
            Stepper("Asr Iqamah", "+${s.iqamahAsr} min", { update(s.copy(iqamahAsr = (s.iqamahAsr - 1).coerceAtLeast(0))) }, { update(s.copy(iqamahAsr = (s.iqamahAsr + 1).coerceAtMost(60))) })
            Stepper("Maghrib Iqamah", "+${s.iqamahMaghrib} min", { update(s.copy(iqamahMaghrib = (s.iqamahMaghrib - 1).coerceAtLeast(0))) }, { update(s.copy(iqamahMaghrib = (s.iqamahMaghrib + 1).coerceAtMost(60))) })
            Stepper("Isha Iqamah", "+${s.iqamahIsha} min", { update(s.copy(iqamahIsha = (s.iqamahIsha - 1).coerceAtLeast(0))) }, { update(s.copy(iqamahIsha = (s.iqamahIsha + 1).coerceAtMost(60))) })

            val fmt = DateTimeFormatter.ofPattern("hh:mm a")
            Stepper("Jummah Iqamah (Fri)", s.jummahTime().format(fmt),
                { update(s.copy(jummahIqamah = s.jummahTime().minusMinutes(5).format(DateTimeFormatter.ofPattern("HH:mm")))) },
                { update(s.copy(jummahIqamah = s.jummahTime().plusMinutes(5).format(DateTimeFormatter.ofPattern("HH:mm")))) })

            Spacer(Modifier.height(10.dp))
            Text("Adhan correction — add / remove minutes", fontWeight = FontWeight.SemiBold)
            Text("Use this if your mosque's Adhan is a few minutes before/after the calculated time.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Stepper("Fajr correction", "${s.adjFajr} min", { update(s.copy(adjFajr = (s.adjFajr - 1).coerceAtLeast(-30))) }, { update(s.copy(adjFajr = (s.adjFajr + 1).coerceAtMost(30))) })
            Stepper("Sunrise correction", "${s.adjSunrise} min", { update(s.copy(adjSunrise = (s.adjSunrise - 1).coerceAtLeast(-30))) }, { update(s.copy(adjSunrise = (s.adjSunrise + 1).coerceAtMost(30))) })
            Stepper("Dhuhr correction", "${s.adjDhuhr} min", { update(s.copy(adjDhuhr = (s.adjDhuhr - 1).coerceAtLeast(-30))) }, { update(s.copy(adjDhuhr = (s.adjDhuhr + 1).coerceAtMost(30))) })
            Stepper("Asr correction", "${s.adjAsr} min", { update(s.copy(adjAsr = (s.adjAsr - 1).coerceAtLeast(-30))) }, { update(s.copy(adjAsr = (s.adjAsr + 1).coerceAtMost(30))) })
            Stepper("Maghrib correction", "${s.adjMaghrib} min", { update(s.copy(adjMaghrib = (s.adjMaghrib - 1).coerceAtLeast(-30))) }, { update(s.copy(adjMaghrib = (s.adjMaghrib + 1).coerceAtMost(30))) })
            Stepper("Isha correction", "${s.adjIsha} min", { update(s.copy(adjIsha = (s.adjIsha - 1).coerceAtLeast(-30))) }, { update(s.copy(adjIsha = (s.adjIsha + 1).coerceAtMost(30))) })

            Spacer(Modifier.height(18.dp))
            Text("LOOK & FEEL", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

            Picker("Theme", s.themeName.replace("_", " "), AppSettings.THEMES.map { it to it.replace("_", " ") }) { update(s.copy(themeName = it)) }
            Picker("Text size", when (s.textScale) { 0.85f -> "Small"; 1.15f -> "Large"; else -> "Normal" },
                listOf(0.85f to "Small", 1.0f to "Normal", 1.15f to "Large")) { update(s.copy(textScale = it)) }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Show seconds on clock", Modifier.weight(1f), fontSize = 16.sp)
                Switch(checked = s.showSeconds, onCheckedChange = { update(s.copy(showSeconds = it)) })
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Beep when Iqamah time is reached", Modifier.weight(1f), fontSize = 16.sp)
                Switch(checked = s.beepOnIqamah, onCheckedChange = { update(s.copy(beepOnIqamah = it)) })
            }
            Stepper("Dua screensaver duration", "${s.saverMinutes} min", { update(s.copy(saverMinutes = (s.saverMinutes - 1).coerceAtLeast(1))) }, { update(s.copy(saverMinutes = (s.saverMinutes + 1).coerceAtMost(30))) })

            Spacer(Modifier.height(18.dp))
            Text("MUAZZIN REMINDER — PHONE ONLY", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Turn ON only on the muazzin's phone. It rings before each Adhan so he can come and recite it. The mosque TV never rings. Works offline.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Ring before Adhan (muazzin phone)", Modifier.weight(1f), fontSize = 16.sp)
                Switch(checked = s.muazzinReminder, onCheckedChange = { enableReminder(it) })
            }
            Stepper("Minutes before Adhan", "${s.reminderMinutes} min",
                { update(s.copy(reminderMinutes = (s.reminderMinutes - 1).coerceAtLeast(1))); MuazzinReminder.reschedule(context) },
                { update(s.copy(reminderMinutes = (s.reminderMinutes + 1).coerceAtMost(15))); MuazzinReminder.reschedule(context) })

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(s.mosqueName, { update(s.copy(mosqueName = it)) }, label = { Text("Mosque name") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(s.mosqueArea, { update(s.copy(mosqueArea = it)) }, label = { Text("Mosque area / city line") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(s.announcement, { update(s.copy(announcement = it)) }, label = { Text("Announcement (footer)") }, modifier = Modifier.fillMaxWidth())

            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onDone) { Text("✓ Done — back to board") }
                OutlinedButton(onClick = { SettingsStore.reset(context); s = SettingsStore.load(context) }) { Text("Reset to defaults") }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}
