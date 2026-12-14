# VoltFlow — Open-Source Android Battery & Charging Monitor (Full Feature Parity with AmpereFlow)

## Project Overview
**VoltFlow** is a complete, 100% unlocked, ad-free, open-source Android application written in **Kotlin** and **Jetpack Compose** that replicates and expands upon every single feature of *AmpereFlow: Battery Charging*:
1. **Live Charging Speed Meter:** Real-time battery current (`mA`), estimated power (`W`), voltage (`V`), temperature (`°C`), and charging protocol/tier detection (Slow, Normal, Fast Charging, Super Fast / USB-PD, Wireless).
2. **Charger & Cable Speed Test (Benchmark Mode):** Runs a timed/stabilized power benchmark on any charger + cable + power bank combination, computes peak Watts, average mA, stability score, and saves profiles to Room DB for side-by-side comparison.
3. **Smart Time to 80% & 100% Estimator:** Calculates live ETA to 80% (battery longevity target) and 100%, accounting for CC-CV (Constant Current / Constant Voltage) charging curve tapering above 80%.
4. **Battery Health & Capacity Analyzer:** Calculates estimated battery health %, measured capacity (`mAh`), design capacity (`mAh`), capacity loss, estimated cycle count, and tracks **Battery Health Over Time** on a scrollable historical chart. Includes manual Design Capacity calibration in case an OEM kernel masks `charge_full_design`.
5. **Detailed Live & Historical Graphs + Power by Battery Level:** Custom Compose Canvas charts with touch scrubbing for Current (`mA`), Power (`W`), Voltage (`V`), Temperature (`°C`), and a **Charging Power vs. Battery %** curve.
6. **Charge History & Session Replay:** Automatically records every charging session and telemetry points in SQLite via **Room**, allowing full **Session Replay** of past charging curves.
7. **AMOLED Always-On Display (AOD) & Smart Alerts:** Pure `#000000` black screen with periodic anti-burn-in pixel shifting that launches automatically on charger connection, plus configurable Target Charge Alarms (e.g., 80% / 100%) and Over-Temperature warnings.
8. **Home Screen Widget:** `AppWidgetProvider` displaying live %, W/mA, and temperature.

---

## Build & Setup Instructions for Claude
When preparing this project for compilation in Android Studio or CLI:
1. **Gradle Wrapper:** Generate or verify Gradle wrapper (`gradle wrapper --gradle-version 8.9`) if `gradlew` binary jar is not yet hydrated.
2. **SDK & Toolchain:**
   - `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`
   - Kotlin `2.0.21` with Compose Compiler plugin
   - KSP `2.0.21-1.0.27` for Room database code generation
3. **Compile Command:**
   ```bash
   ./gradlew assembleDebug
   ```
4. **Hardware Normalization Note:**
   - Android OEMs differ in `BatteryManager.BATTERY_PROPERTY_CURRENT_NOW` units and signs (some return microamps `µA` like `3200000`, others milliamps `mA` like `3200`; some invert signs during charging).
   - `BatteryHardwareReader.kt` includes automatic unit detection (`abs(raw) > 50_000 -> raw / 1000`) and sign alignment using `BatteryManager.BATTERY_STATUS_CHARGING`, plus a user-toggleable sign inversion option in Settings.
