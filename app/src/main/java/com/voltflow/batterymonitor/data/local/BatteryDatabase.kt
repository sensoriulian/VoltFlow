package com.voltflow.batterymonitor.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChargingSessionEntity::class,
        SessionPointEntity::class,
        ChargerBenchmarkEntity::class,
        HealthRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BatteryDatabase : RoomDatabase() {
    abstract fun batteryDao(): BatteryDao

    companion object {
        @Volatile
        private var INSTANCE: BatteryDatabase? = null

        fun getInstance(context: Context): BatteryDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    BatteryDatabase::class.java,
                    "voltflow_battery.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
