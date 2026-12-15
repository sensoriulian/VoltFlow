package com.voltflow.batterymonitor.data.model

enum class ChargingSpeedTier(val label: String, val isFast: Boolean) {
    DISCHARGING("DISCHARGING", false),
    TRICKLE("TRICKLE / USB", false),
    NORMAL("NORMAL CHARGING", false),
    FAST("FAST CHARGING", true),
    SUPER_FAST("SUPER FAST / PD", true),
    WIRELESS("WIRELESS CHARGING", false),
    FULL("FULLY CHARGED", false)
}

enum class PowerSourceType(val label: String) {
    BATTERY("Battery"),
    AC("AC Wall Charger"),
    USB("USB Port"),
    WIRELESS("Wireless Qi"),
    DOCK("Dock")
}

data class LiveBatteryState(
    val timestampMs: Long = System.currentTimeMillis(),
    val percentage: Int = 50,
    val isCharging: Boolean = false,
    val isFull: Boolean = false,
    val currentMa: Int = 0,              // Positive when charging, negative when discharging
    val averageCurrentMa: Int = 0,
    val voltageMv: Int = 4000,
    val powerWatts: Float = 0f,
    val temperatureCelsius: Float = 30.0f,
    val powerSource: PowerSourceType = PowerSourceType.BATTERY,
    val speedTier: ChargingSpeedTier = ChargingSpeedTier.DISCHARGING,
    val technology: String = "Li-ion",
    val systemHealthLabel: String = "Good",
    val chargeCounterMah: Int = 0,
    val designCapacityMah: Int = 5000,
    val estimatedFullCapacityMah: Int = 4800,
    val estimatedHealthPercent: Int = 96,
    val capacityLossMah: Int = 200,
    val cycleCount: Int = 0,
    val etaTo80Minutes: Int? = null,
    val etaTo100Minutes: Int? = null,
    val minCurrentMa: Int = 0,
    val maxCurrentMa: Int = 0,
    val peakPowerWatts: Float = 0f
) {
    val voltageVolts: Float get() = voltageMv / 1000f
}

data class TelemetrySample(
    val timestampMs: Long,
    val percentage: Int,
    val currentMa: Int,
    val powerWatts: Float,
    val voltageVolts: Float,
    val temperatureCelsius: Float
)

data class PowerByLevelPoint(
    val batteryPercent: Int,
    val avgWatts: Float,
    val sampleCount: Int
)

data class SpeedTestState(
    val isRunning: Boolean = false,
    val elapsedSeconds: Int = 0,
    val targetSeconds: Int = 30,
    val samplesCount: Int = 0,
    val peakWatts: Float = 0f,
    val averageWatts: Float = 0f,
    val averageMa: Int = 0,
    val voltageDropMv: Int = 0,
    val stabilityPercent: Int = 100,
    val detectedTier: String = "Ready"
)

data class AppSettings(
    // Alerts
    val chargeLimitAlertEnabled: Boolean = false,
    val chargeLimitPercent: Int = 80,
    val lowBatteryAlertEnabled: Boolean = false,
    val lowBatteryPercent: Int = 20,
    val highTempAlertEnabled: Boolean = false,
    val highTempThresholdCelsius: Int = 42,
    val alarmSound: Boolean = false,
    val alarmToneIdx: Int = 0,          // 0 = notificare, 1 = alarmă, 2 = sonerie
    val lockScreenNotification: Boolean = true,
    val monitoringEnabled: Boolean = true,
    // Measurement
    val invertCurrentSign: Boolean = false,
    val dualCellMode: Boolean = false,
    val customDesignCapacityMah: Int = 0, // 0 = auto-detect from system
    // Appearance
    val themeIdx: Int = 0,              // 0 = Dark Olive, 1 = AMOLED Black
    val language: String = "",          // "" = auto, "ro", "en"
    val tempFahrenheit: Boolean = false,
    // Always-On Display
    val aodMode: Int = 0,               // 0 = locked & charging, 1 = whenever charging starts, 2 = disabled
    val aodClockStyle: Int = 1,         // 0 off, 1 sans, 2 bold, 3 outline, 4 serif, 5 mono
    val aodSpeedoStyle: Int = 0,        // 0 arc, 1 thick, 2 thin, 3 dotted, 4 dashed, 5 numeric
    val aodDetailsStyle: Int = 0,       // 0 outlined, 1 flat, 2 brackets, 3 circles
    val aodColor: Long = 0xFF95D59B,
    val aodBrightness: Int = 100
) {
    val isRomanian: Boolean
        get() = when (language) {
            "ro" -> true
            "en" -> false
            else -> java.util.Locale.getDefault().language == "ro"
        }
}

/** Charging statistic per battery level (1% resolution). */
data class LevelStat(
    val batteryPercent: Int,
    val avgWatts: Float,
    val maxWatts: Float,
    val avgTempCelsius: Float
)

/** The current charging or discharging period, measured since the app/state changed. */
data class ActivePeriod(
    val charging: Boolean = false,
    val startMs: Long = System.currentTimeMillis(),
    val startPercent: Int = 0,
    val energySumWatts: Double = 0.0,
    val samples: Int = 0
) {
    val avgWatts: Float get() = if (samples > 0) (energySumWatts / samples).toFloat() else 0f
}
