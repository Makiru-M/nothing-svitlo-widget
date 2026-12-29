# Nothing OS Svitlo Widget (Ukraine)

A native 4×2 Android home screen widget in the **Nothing OS** style for tracking planned hourly power outages (GPV) across **21 Ukrainian regions**, with live countdown and local notifications.

## Data Sources
- **12 regions** via `yaroslav2901/OE_OUTAGE_DATA`: Chernihiv, Cherkasy, Ivano-Frankivsk, Kharkiv, Khmelnytskyi, Lviv, Poltava, Rivne, Ternopil, Zakarpattia, Zaporizhzhia, Zhytomyr.
- **9 regions** via `Baskerville42/outage-data-ua`: Kyiv, Kyiv Region, Dnipro, Odesa, Chernivtsi, Kirovohrad, Mykolaiv, Sumy, Volyn.
- Dynamic queue parsing (including 12, 18, or 60 subqueues depending on region) into 48 half-hour slots per day in `Europe/Kyiv`.

## Features
- **4×2 Nothing OS widget:** supports the **Nothing OS 5.0 frosted glass ("Lucent") style** (enabled by default) with adaptive light/dark translucency, subtle specular border, and legible text shadows — plus a **Glass / Classic** toggle inside the app. Uses Nothing Red (`#D71921`) for confirmed outages, amber accent for possible outages (`mfirst`/`msecond`), and monochrome for power on.
- **24-hour timeline:** 48-segment bar rendered on `Canvas` with a current-time marker and `00 / 06 / 12 / 18 / 24` labels.
- **Interactive controls directly on the widget:**
  - Tap the queue badge (`Q 1.1`) to cycle through `1.1 → 1.2 → ... → 6.2 → 1.1`.
  - Tap `TODAY` / `TMRW` to switch between today's and tomorrow's schedule.
  - Tap `UPD HH:MM` (or `RETRY` on error) to force an immediate refresh.
- **Local notifications:** alerts 15 minutes before outages, possible outages (`Possible outage in 15 min`), and power restoration, plus alerts when today's or tomorrow's schedule changes.
- **Background sync:** updates automatically every 30 minutes via `WorkManager`. If fetching fails, the widget displays a clean error state with a `RETRY` button.

## Get the APK
No local Android Studio installation is required:
1. Open the **Releases** page and download the latest `nothing-svitlo-widget-v*.apk`.
2. Alternatively, open the **Actions** tab → **Build Android APK**, select the latest run on `main`, and download the **`nothing-svitlo-widget-debug-apk`** artifact (`app-debug.apk`).
3. Install the APK on your Nothing Phone and add **Svitlo Widget (4×2)** to your home screen.

## Run Core Tests Locally
Requires JDK 17 (Android SDK is not needed for `:core`):
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
.\gradlew.bat :core:test --rerun-tasks
```

## Notification Channels & Nothing Glyph
The app registers two separate Android notification channels:
- **Outage Alerts** (`IMPORTANCE_HIGH`) — 15-minute warnings before outages, possible outages, and power restoration.
- **Schedule Updates** (`IMPORTANCE_DEFAULT`) — notified when today's or tomorrow's schedule changes.

Configure sound, Do Not Disturb (DND), and **Nothing Glyph** patterns independently for each channel in Android notification settings.
