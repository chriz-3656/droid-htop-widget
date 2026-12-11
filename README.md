# Droid htop

Lightweight `htop`-style Android system health, Digital Wellbeing, and home screen widget app built with pure Android framework APIs (zero third-party runtime dependencies, zero background services).

## Features
- **Home Screen Widget (`4x3`, resizable):**
  - `MEM`: Physical RAM & ZRAM swap usage bar
  - `CPU`: Live core frequency / load & core count
  - `DSK`: Internal storage & removable SD card usage
  - `BAT`: Charge %, charging state, temperature, voltage, health
  - `TOP APPS TODAY`: Total screen time & top used apps via `UsageStatsManager`
  - `RECENT TASKS`: Recently active apps with relative age
  - Manual `↻` refresh button on widget header (0 background polling drain)
- **Foreground Dashboard (`MainActivity`):**
  - Auto-refreshes every 3 seconds only while visible
  - `+ WIDGET` one-tap pin button
  - Tap any app row to open Android App Info (for quick Force Stop / Battery control)

## Cloud Build (GitHub Actions)
Builds, unit-tests, lints, and packages `app-debug.apk` on GitHub Actions (`ubuntu-latest`) via `.github/workflows/build.yml`.
