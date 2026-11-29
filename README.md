# Salah Sri Lanka — Android App

Displays daily Salah times for Sri Lanka that **change automatically every day**, plus a live **Iqamah countdown**.

![For Colombo today - 28 Nov 2026, checked live]
Fajr 04:51 • Sunrise 06:05 • Dhuhr 11:58 • Asr 15:20 • Maghrib 17:51 • Isha 19:00-19:05
Times vary 1-4 mins by city and shift daily through the year.

## Features
- **Dynamic times** — fetches fresh times daily from Aladhan API for the selected date, auto-refreshes at midnight. No hardcoded monthly table.
- **Sri Lanka method** — Muslim World League (method=3, Aladhan default for Sri Lanka: Fajr 18°, Isha 17°), Shafi Asr (school=0, majority in Sri Lanka), timezone Asia/Colombo UTC+5:30.
  - Your mosque uses Karachi / Hanafi? Change 2 constants in `PrayerRepository.kt`: `METHOD = 1`, `SCHOOL = 1`
- **15 cities** — Colombo, Kandy, Galle, Jaffna, Negombo, Kalmunai, Trincomalee, Batticaloa, Anuradhapura, Kurunegala, Ratnapura, Badulla, Puttalam, Beruwala, Akkaraipattu
- **Iqamah countdown** — two-stage countdown:
  1. Before Adhan: counts down to next Adhan, shows its Iqamah time
  2. After Adhan: switches to big **IQAMAH IN 00:14:32** countdown with progress bar until Iqamah
  - Default offsets (common in SL mosques): Fajr +20m, Dhuhr +15m, Asr +15m, Maghrib +10m, Isha +15m
  - Change them on screen in **⚙ Settings** (saved on the device) — no code changes needed
- **Offline fallback** — if no internet, shows Colombo approx. times so screen is never blank
- Hijri date, next-prayer highlighting, live clock (updates every second)

## How to run
1. Unzip, open folder in **Android Studio** (Hedgehog or newer)
2. Let Gradle sync (internet needed first time)
3. Run ▶ on an emulator or Android phone (Android 7.0+, API 24+)
   - Or Build > Build APK(s) to get an installable APK

No API key needed — Aladhan API is free/public.

## Project structure
```
app/src/main/java/com/salah/srilanka/
  MainActivity.kt          - UI (Compose), live tick, countdown display, city picker
  data/PrayerRepository.kt - Aladhan API fetch + parsing, method/school config
  model/Models.kt          - City list, Prayer/DayTimes, Iqamah defaults, offline fallback
```

## Customising for your mosque
- **Settings screen (v1.1)** — tap **⚙ Settings** on the TV board or phone view:
  - *Timing:* city/location, calculation method, Asr (Shafi/Hanafi), Iqamah minutes per prayer, +/- minute Adhan correction per prayer, Jummah Iqamah time
  - *Look & feel:* theme (Light / Emerald / Classic Dark / Midnight / Royal Blue), text size (Small/Normal/Large), clock seconds on/off, mosque name & area, announcement text
  - Everything is stored in SharedPreferences (`settings/AppSettings.kt`) and applies live when you go back — no restart, no code edits.
- Friday Jumu'ah: many SL mosques fix Iqamah ~1:00 PM regardless of Dhuhr — constant `JUMUAH_FIXED` is included as a starting point.
- Notifications / Adhan sound: add WorkManager + a notification 10 mins before Iqamah — structure already separates repository from UI to make this easy.

## Notes on accuracy
Prayer times are astronomical — they depend on lat/lng, method, and Asr school. They will be within 1-2 mins of most mosque timetables using the same method. If your mosque publishes its own timetable, match its method/offsets above.

---
## v2 — MosqueHood TV style (reference video @ 0:41)
Reference: https://www.youtube.com/watch?v=ZsVu2y8icNk&t=41s — MosqueHood TV

The launcher is now `TvDisplayActivity` — a 3-column board matching the 0:43-1:01 frame:
- **Left:** Day/Date + live clock with seconds, "<NEXT> STARTS IN / IQAMAH IN" mint countdown card, Jama'at Time, Temperature (placeholder 29°C), Hijri Date, Date
- **Centre:** TODAY'S PRAYER TIMES with AZAN (brown/orange) and JAMA'AT (green) columns, next prayer highlighted pale-green with orange border, plus Jummah row
- **Right:** Quran 2:43 card, Sahr Ends (=Fajr) / Iftar (=Maghrib), Tomorrow, Mosque name card
- **Footer:** Green ANNOUNCEMENT pill — "Assalamu Alaikum! Please keep mobile phones silent."
- **Themes:** Light (default, as in video), Emerald, Classic Dark, Midnight, Royal Blue — switch via ⚙ Theme/City menu
- Differences from official MosqueHood: no 6-char mosque-code pairing / cloud admin dashboard (that's their paid service at mosquehood.com). This version uses local city + mosque name in code and free Aladhan data for Sri Lanka. The demo video's Sunrise/Sunset times were placeholders — this app uses real calculated times.
- Phone portrait view is still included as `MainActivity`.

---
## Build WITHOUT Android Studio
1. **GitHub Actions (easiest, free, nothing to install)** - Upload this folder to a GitHub repo (it already contains .github/workflows/build-apk.yml), go to Actions > Build Android APK > Run workflow, download the APK from Artifacts. Note: you also need the gradle wrapper files - generate once with `gradle wrapper` or let Android Studio create them on first open; alternatively use a cloud builder below.
2. **VS Code / IntelliJ IDEA** - Open the folder, install JDK 17 + Android SDK command-line tools, run `./gradlew assembleDebug` in terminal.
3. **Command line only** - JDK 17 + Android SDK, same gradlew command, APK appears in app/build/outputs/apk/debug/
4. **Cloud builders** - Codemagic, Bitrise, or Appcircle: connect the repo, they build the APK online.
All routes produce the same APK - Android Studio is just the most common, not required.
