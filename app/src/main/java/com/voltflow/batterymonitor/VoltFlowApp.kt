package com.voltflow.batterymonitor

import android.app.Application
import com.voltflow.batterymonitor.data.local.BatteryDatabase
import com.voltflow.batterymonitor.data.repository.BatteryRepository
import com.voltflow.batterymonitor.sensor.BatteryHardwareReader
import com.voltflow.batterymonitor.usage.UsageStatsReader

class VoltFlowApp : Application() {
    val database: BatteryDatabase by lazy { BatteryDatabase.getInstance(this) }
    val hardwareReader: BatteryHardwareReader by lazy { BatteryHardwareReader(this) }
    val usageReader: UsageStatsReader by lazy { UsageStatsReader(this) }
    val repository: BatteryRepository by lazy {
        BatteryRepository(
            context = this,
            database = database,
            hardwareReader = hardwareReader
        )
    }
}
