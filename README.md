# VoltFlow: Battery Charging & Health Monitor (100% Unlocked)

A modern, AMOLED-dark Android battery diagnostic and charging speed app built with **Kotlin**, **Jetpack Compose**, **Room**, and **Coroutines/Flow**.

## Features (v2 — Dark Olive redesign, RO/EN)
- **Details:** 270° battery gauge, live mW, 2×4 telemetry grid with sparklines (V, mA, W, °C, health, plugged, capacity, status), estimated battery life, battery health (estimated vs design + calibration + history), charging speed + 20 s charger/cable test, charging power by level (avg/peak), charging profile (speed + temperature), battery care guide, device profile
- **Design:** live AMOLED Always-On Display preview, clock styles, speedometer styles, battery details styles, colors, brightness, home screen widget
- **History:** weekly sessions, daily charging chart (7D/1M), current charging/discharging period, session list with full replay
- **Usage:** real screen time today/yesterday/average, 7-day chart, per-app breakdown (needs Usage access)
- **Settings:** theme (Dark Olive / AMOLED), language (RO/EN), °C/°F, dual-cell mode, current sign inversion, charge-limit / low-battery / temperature alerts, alarm sound & tone, lock screen notification, battery optimization, clear history

## Descărcare APK
APK-ul se construiește automat pe GitHub Actions la fiecare push pe `main` și apare în secțiunea **Releases** (`VoltFlow-vX.Y.Z.apk`).

Build local: `./gradlew assembleDebug` (JDK 17, Android SDK 35).
