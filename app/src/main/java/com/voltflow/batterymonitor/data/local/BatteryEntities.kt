package com.voltflow.batterymonitor.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "charging_sessions")
data class ChargingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val startPercent: Int,
    val endPercent: Int,
    val peakWatts: Float,
    val avgCurrentMa: Int,
    val maxTempCelsius: Float,
    val powerSource: String,
    val chargerLabel: String = "Default Charger"
)

@Entity(
    tableName = "session_points",
    foreignKeys = [
        ForeignKey(
            entity = ChargingSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class SessionPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val timestampMs: Long,
    val batteryPercent: Int,
    val currentMa: Int,
    val powerWatts: Float,
    val voltageVolts: Float,
    val temperatureCelsius: Float
)

@Entity(tableName = "charger_benchmarks")
data class ChargerBenchmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val timestampMs: Long,
    val peakWatts: Float,
    val averageWatts: Float,
    val averageMa: Int,
    val stabilityPercent: Int,
    val speedTier: String
)

@Entity(tableName = "health_records")
data class HealthRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val timestampMs: Long,
    val healthPercent: Int,
    val estimatedCapacityMah: Int,
    val designCapacityMah: Int
)
