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

data class AlertPreferences(
    val targetChargeAlertEnabled: Boolean = true,
    val targetChargePercent: Int = 80,
    val highTempAlertEnabled: Boolean = true,
    val highTempThresholdCelsius: Float = 42.0f,
    val autoLaunchAodOnCharge: Boolean = true,
    val invertCurrentSign: Boolean = false,
    val customDesignCapacityMah: Int = 0 // 0 = auto-detect from system
)
