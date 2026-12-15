package com.voltflow.batterymonitor.sensor

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.voltflow.batterymonitor.data.model.ChargingSpeedTier
import com.voltflow.batterymonitor.data.model.LiveBatteryState
import com.voltflow.batterymonitor.data.model.PowerSourceType
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

class BatteryHardwareReader(private val context: Context) {

    private val batteryManager =
        context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    private var sessionMinMa: Int = Int.MAX_VALUE
    private var sessionMaxMa: Int = Int.MIN_VALUE
    private var sessionPeakWatts: Float = 0f
    private var lastPluggedState: Boolean? = null

    fun resetSessionExtremes() {
        sessionMinMa = Int.MAX_VALUE
        sessionMaxMa = Int.MIN_VALUE
        sessionPeakWatts = 0f
    }

    fun readSnapshot(
        customDesignCapacityMah: Int = 0,
        invertSignOverride: Boolean = false,
        dualCellMode: Boolean = false
    ): LiveBatteryState {
        val intentFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val batteryStatus: Intent? = context.registerReceiver(null, intentFilter)

        val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percentage = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).roundToInt().coerceIn(0, 100)
        } else {
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        }

        val status = batteryStatus?.getIntExtra(
            BatteryManager.EXTRA_STATUS,
            BatteryManager.BATTERY_STATUS_UNKNOWN
        ) ?: BatteryManager.BATTERY_STATUS_UNKNOWN

        val plugged = batteryStatus?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || (plugged > 0 && !isFull)

        if (lastPluggedState != null && lastPluggedState != (plugged > 0)) {
            resetSessionExtremes()
        }
        lastPluggedState = plugged > 0

        val powerSource = when {
            plugged and BatteryManager.BATTERY_PLUGGED_AC != 0 -> PowerSourceType.AC
            plugged and BatteryManager.BATTERY_PLUGGED_USB != 0 -> PowerSourceType.USB
            plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS != 0 -> PowerSourceType.WIRELESS
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                (plugged and BatteryManager.BATTERY_PLUGGED_DOCK != 0) -> PowerSourceType.DOCK
            else -> PowerSourceType.BATTERY
        }

        // Voltage in mV
        val rawVoltage = batteryStatus?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4000) ?: 4000
        val cellVoltageMv = if (rawVoltage < 100) rawVoltage * 1000 else rawVoltage
        // Some dual-cell phones report the voltage of one cell only; double it on request
        val voltageMv = if (dualCellMode) cellVoltageMv * 2 else cellVoltageMv

        // Temperature in tenths of a degree Celsius
        val rawTemp = batteryStatus?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val tempCelsius = rawTemp / 10f

        val technology = batteryStatus?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
            ?.takeIf { it.isNotBlank() } ?: "Li-ion"

        val healthInt = batteryStatus?.getIntExtra(
            BatteryManager.EXTRA_HEALTH,
            BatteryManager.BATTERY_HEALTH_GOOD
        ) ?: BatteryManager.BATTERY_HEALTH_GOOD

        val systemHealthLabel = when (healthInt) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Good"
        }

        // Current normalization across OEMs (microamps vs milliamps & sign conventions)
        val rawCurrentNow = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val rawCurrentAvg = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)

        val normalizedNowMa = normalizeCurrentToMa(rawCurrentNow, isCharging, isFull, invertSignOverride)
        val normalizedAvgMa = if (rawCurrentAvg != Int.MIN_VALUE && rawCurrentAvg != 0) {
            normalizeCurrentToMa(rawCurrentAvg, isCharging, isFull, invertSignOverride)
        } else {
            normalizedNowMa
        }

        val watts = (abs(normalizedNowMa) / 1000f) * (voltageMv / 1000f)

        if (normalizedNowMa != 0) {
            sessionMinMa = minOf(sessionMinMa, normalizedNowMa)
            sessionMaxMa = maxOf(sessionMaxMa, normalizedNowMa)
        }
        if (isCharging && watts > sessionPeakWatts) {
            sessionPeakWatts = watts
        }

        val speedTier = classifyChargingTier(
            isCharging = isCharging,
            isFull = isFull,
            powerSource = powerSource,
            watts = watts,
            currentMa = normalizedNowMa
        )

        // Charge counter (remaining mAh)
        val rawChargeCounter = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        val chargeCounterMah = when {
            rawChargeCounter > 100_000 -> rawChargeCounter / 1000 // microAh -> mAh
            rawChargeCounter > 0 -> rawChargeCounter
            else -> 0
        }

        val designCapMah = if (customDesignCapacityMah > 500) {
            customDesignCapacityMah
        } else {
            readDesignCapacityMah()
        }

        val estimatedFullCapMah = estimateFullCapacityMah(
            chargeCounterMah = chargeCounterMah,
            percentage = percentage,
            designCapMah = designCapMah
        )

        val healthPercent = ((estimatedFullCapMah.toFloat() / designCapMah.toFloat()) * 100f)
            .roundToInt()
            .coerceIn(40, 100)

        val capacityLossMah = max(0, designCapMah - estimatedFullCapMah)
        val cycleCount = readCycleCount()

        val (eta80, eta100) = estimateChargeTimesMinutes(
            isCharging = isCharging,
            percentage = percentage,
            effectiveCurrentMa = max(normalizedNowMa, normalizedAvgMa),
            fullCapacityMah = estimatedFullCapMah
        )

        return LiveBatteryState(
            timestampMs = System.currentTimeMillis(),
            percentage = percentage,
            isCharging = isCharging,
            isFull = isFull,
            currentMa = normalizedNowMa,
            averageCurrentMa = normalizedAvgMa,
            voltageMv = voltageMv,
            powerWatts = watts,
            temperatureCelsius = tempCelsius,
            powerSource = powerSource,
            speedTier = speedTier,
            technology = technology,
            systemHealthLabel = systemHealthLabel,
            chargeCounterMah = chargeCounterMah,
            designCapacityMah = designCapMah,
            estimatedFullCapacityMah = estimatedFullCapMah,
            estimatedHealthPercent = healthPercent,
            capacityLossMah = capacityLossMah,
            cycleCount = cycleCount,
            etaTo80Minutes = eta80,
            etaTo100Minutes = eta100,
            minCurrentMa = if (sessionMinMa == Int.MAX_VALUE) normalizedNowMa else sessionMinMa,
            maxCurrentMa = if (sessionMaxMa == Int.MIN_VALUE) normalizedNowMa else sessionMaxMa,
            peakPowerWatts = sessionPeakWatts
        )
    }

    private fun normalizeCurrentToMa(
        raw: Int,
        isCharging: Boolean,
        isFull: Boolean,
        invertSignOverride: Boolean
    ): Int {
        if (raw == Int.MIN_VALUE || raw == 0) return 0
        // Most Android kernels expose microamperes (µA). Values > 25,000 are µA.
        val magnitudeMa = if (abs(raw) > 25_000) abs(raw) / 1000 else abs(raw)
        var signedMa = when {
            isCharging -> magnitudeMa
            isFull -> 0
            else -> -magnitudeMa
        }
        if (invertSignOverride) {
            signedMa = -signedMa
        }
        return signedMa
    }

    private fun classifyChargingTier(
        isCharging: Boolean,
        isFull: Boolean,
        powerSource: PowerSourceType,
        watts: Float,
        currentMa: Int
    ): ChargingSpeedTier {
        if (isFull) return ChargingSpeedTier.FULL
        if (!isCharging) return ChargingSpeedTier.DISCHARGING
        if (powerSource == PowerSourceType.WIRELESS) return ChargingSpeedTier.WIRELESS
        if (powerSource == PowerSourceType.USB && watts < 4.5f) return ChargingSpeedTier.TRICKLE

        return when {
            watts >= 22.0f || currentMa >= 3200 -> ChargingSpeedTier.SUPER_FAST
            watts >= 12.0f || currentMa >= 1800 -> ChargingSpeedTier.FAST
            watts >= 4.5f -> ChargingSpeedTier.NORMAL
            else -> ChargingSpeedTier.TRICKLE
        }
    }

    private fun readDesignCapacityMah(): Int {
        // 1. Try sysfs nodes first
        val sysfsPaths = listOf(
            "/sys/class/power_supply/battery/charge_full_design",
            "/sys/class/power_supply/bms/charge_full_design"
        )
        for (path in sysfsPaths) {
            try {
                val file = File(path)
                if (file.exists() && file.canRead()) {
                    val value = file.readText().trim().toLongOrNull() ?: continue
                    val mah = if (value > 100_000) (value / 1000).toInt() else value.toInt()
                    if (mah in 1000..15000) return mah
                }
            } catch (_: Exception) {
            }
        }

        // 2. Try hidden PowerProfile via reflection (standard AOSP mechanism)
        try {
            val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
            val constructor = powerProfileClass.getConstructor(Context::class.java)
            val powerProfile = constructor.newInstance(context)
            val method = powerProfileClass.getMethod("getBatteryCapacity")
            val capacity = (method.invoke(powerProfile) as? Double)?.roundToInt() ?: 0
            if (capacity in 1000..15000) return capacity
        } catch (_: Exception) {
        }

        return 5000 // Modern Android flagship default
    }

    private fun estimateFullCapacityMah(
        chargeCounterMah: Int,
        percentage: Int,
        designCapMah: Int
    ): Int {
        // Check sysfs charge_full if readable
        val sysfsFullPaths = listOf(
            "/sys/class/power_supply/battery/charge_full",
            "/sys/class/power_supply/bms/charge_full"
        )
        for (path in sysfsFullPaths) {
            try {
                val file = File(path)
                if (file.exists() && file.canRead()) {
                    val value = file.readText().trim().toLongOrNull() ?: continue
                    val mah = if (value > 100_000) (value / 1000).toInt() else value.toInt()
                    if (mah in 800..15000) return mah
                }
            } catch (_: Exception) {
            }
        }

        // Compute from Coulomb counter when percentage is reliable (>= 20%)
        if (chargeCounterMah > 200 && percentage >= 20) {
            val computed = ((chargeCounterMah.toFloat() / percentage.toFloat()) * 100f).roundToInt()
            if (computed in (designCapMah * 0.45).toInt()..(designCapMah * 1.05).toInt()) {
                return computed
            }
        }

        return (designCapMah * 0.96f).roundToInt()
    }

    private fun readCycleCount(): Int {
        val paths = listOf(
            "/sys/class/power_supply/battery/cycle_count",
            "/sys/class/power_supply/bms/cycle_count"
        )
        for (path in paths) {
            try {
                val file = File(path)
                if (file.exists() && file.canRead()) {
                    val count = file.readText().trim().toIntOrNull()
                    if (count != null && count >= 0) return count
                }
            } catch (_: Exception) {
            }
        }
        return 0
    }

    private fun estimateChargeTimesMinutes(
        isCharging: Boolean,
        percentage: Int,
        effectiveCurrentMa: Int,
        fullCapacityMah: Int
    ): Pair<Int?, Int?> {
        if (!isCharging || effectiveCurrentMa <= 150 || percentage >= 100) {
            return null to null
        }

        val currentMa = effectiveCurrentMa.toFloat()

        // Time to 80% (Constant Current phase, ~92% coulombic efficiency)
        val eta80: Int? = if (percentage < 80) {
            val mahNeeded80 = ((80 - percentage) / 100f) * fullCapacityMah
            val hours80 = (mahNeeded80 / currentMa) * 1.08f
            max(1, (hours80 * 60f).roundToInt())
        } else {
            null
        }

        // Time to 100% (includes CC phase up to 80% + CV taper slowdown from 80% to 100%)
        val eta100: Int = if (percentage < 80) {
            val mahCc = ((80 - percentage) / 100f) * fullCapacityMah
            val mahCv = 0.20f * fullCapacityMah
            val hoursCc = (mahCc / currentMa) * 1.08f
            // During CV phase (80-100%), average current tapers to ~45% of CC rate
            val hoursCv = (mahCv / (currentMa * 0.45f)) * 1.12f
            max(1, ((hoursCc + hoursCv) * 60f).roundToInt())
        } else {
            val mahRemaining = ((100 - percentage) / 100f) * fullCapacityMah
            val hoursCv = (mahRemaining / (currentMa * 0.55f)) * 1.15f
            max(1, (hoursCv * 60f).roundToInt())
        }

        return eta80 to eta100
    }
}
