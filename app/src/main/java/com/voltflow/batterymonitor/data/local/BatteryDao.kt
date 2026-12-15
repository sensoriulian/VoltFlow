package com.voltflow.batterymonitor.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BatteryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChargingSessionEntity): Long

    @Update
    suspend fun updateSession(session: ChargingSessionEntity)

    @Query("SELECT * FROM charging_sessions ORDER BY startTimeMs DESC LIMIT 300")
    fun observeRecentSessions(): Flow<List<ChargingSessionEntity>>

    @Query("SELECT * FROM charging_sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: Long): ChargingSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionPoint(point: SessionPointEntity)

    @Query("SELECT * FROM session_points WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    suspend fun getPointsForSession(sessionId: Long): List<SessionPointEntity>

    @Query(
        """
        SELECT batteryPercent, AVG(powerWatts) AS avgWatts, MAX(powerWatts) AS maxWatts,
               AVG(temperatureCelsius) AS avgTemp
        FROM session_points
        WHERE powerWatts > 0.5
        GROUP BY batteryPercent
        ORDER BY batteryPercent ASC
        """
    )
    fun observeLevelStats(): Flow<List<LevelStatTuple>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBenchmark(benchmark: ChargerBenchmarkEntity)

    @Query("SELECT * FROM charger_benchmarks ORDER BY peakWatts DESC")
    fun observeBenchmarks(): Flow<List<ChargerBenchmarkEntity>>

    @Query("DELETE FROM charger_benchmarks WHERE id = :id")
    suspend fun deleteBenchmark(id: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHealthRecord(record: HealthRecordEntity)

    @Query("SELECT * FROM health_records ORDER BY dateEpochDay ASC LIMIT 180")
    fun observeHealthHistory(): Flow<List<HealthRecordEntity>>

    @Query("SELECT COUNT(*) FROM health_records WHERE dateEpochDay = :epochDay")
    suspend fun countHealthRecordsForDay(epochDay: Long): Int

    @Query("DELETE FROM session_points")
    suspend fun clearSessionPoints()

    @Query("DELETE FROM charging_sessions")
    suspend fun clearSessions()
}

data class LevelStatTuple(
    val batteryPercent: Int,
    val avgWatts: Float,
    val maxWatts: Float,
    val avgTemp: Float
)
