package com.voltflow.batterymonitor.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.voltflow.batterymonitor.data.local.BatteryDatabase
import com.voltflow.batterymonitor.data.local.ChargerBenchmarkEntity
import com.voltflow.batterymonitor.data.local.ChargingSessionEntity
import com.voltflow.batterymonitor.data.local.HealthRecordEntity
import com.voltflow.batterymonitor.data.local.SessionPointEntity
import com.voltflow.batterymonitor.data.model.AlertPreferences
import com.voltflow.batterymonitor.data.model.LiveBatteryState
import com.voltflow.batterymonitor.data.model.PowerByLevelPoint
import com.voltflow.batterymonitor.data.model.TelemetrySample
import com.voltflow.batterymonitor.sensor.BatteryHardwareReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.max

private val Context.dataStore by preferencesDataStore(name = "voltflow_prefs")

class BatteryRepository(
    private val context: Context,
    private val database: BatteryDatabase,
    private val hardwareReader: BatteryHardwareReader
) {
    private val dao = database.batteryDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _liveState = MutableStateFlow(LiveBatteryState())
    val liveState: StateFlow<LiveBatteryState> = _liveState.asStateFlow()

    private val _liveRingBuffer = MutableStateFlow<List<TelemetrySample>>(emptyList())
    val liveRingBuffer: StateFlow<List<TelemetrySample>> = _liveRingBuffer.asStateFlow()

    private var activeSession: ChargingSessionEntity? = null
    private var activeSessionMaSum: Long = 0L
    private var activeSessionSamples: Int = 0
    private var lastPointSavedMs: Long = 0L

    private object Keys {
        val TARGET_ALERT_ENABLED = booleanPreferencesKey("target_alert_enabled")
        val TARGET_PERCENT = intPreferencesKey("target_percent")
        val HIGH_TEMP_ENABLED = booleanPreferencesKey("high_temp_enabled")
        val HIGH_TEMP_CELSIUS = floatPreferencesKey("high_temp_celsius")
        val AUTO_AOD = booleanPreferencesKey("auto_aod")
        val INVERT_SIGN = booleanPreferencesKey("invert_sign")
        val CUSTOM_DESIGN_CAP = intPreferencesKey("custom_design_cap")
    }

    val alertPreferences: Flow<AlertPreferences> = context.dataStore.data.map { prefs ->
        AlertPreferences(
            targetChargeAlertEnabled = prefs[Keys.TARGET_ALERT_ENABLED] ?: true,
            targetChargePercent = prefs[Keys.TARGET_PERCENT] ?: 80,
            highTempAlertEnabled = prefs[Keys.HIGH_TEMP_ENABLED] ?: true,
            highTempThresholdCelsius = prefs[Keys.HIGH_TEMP_CELSIUS] ?: 42.0f,
            autoLaunchAodOnCharge = prefs[Keys.AUTO_AOD] ?: true,
            invertCurrentSign = prefs[Keys.INVERT_SIGN] ?: false,
            customDesignCapacityMah = prefs[Keys.CUSTOM_DESIGN_CAP] ?: 0
        )
    }

    val recentSessions: Flow<List<ChargingSessionEntity>> = dao.observeRecentSessions()
    val chargerBenchmarks: Flow<List<ChargerBenchmarkEntity>> = dao.observeBenchmarks()
    val healthHistory: Flow<List<HealthRecordEntity>> = dao.observeHealthHistory()
    val powerByLevel: Flow<List<PowerByLevelPoint>> = dao.observePowerByBatteryLevel().map { list ->
        list.map { PowerByLevelPoint(it.batteryPercent, it.avgWatts, it.sampleCount) }
    }

    init {
        startTelemetryLoop()
    }

    private fun startTelemetryLoop() {
        scope.launch {
            while (isActive) {
                val prefs = alertPreferences.first()
                val snapshot = hardwareReader.readSnapshot(
                    customDesignCapacityMah = prefs.customDesignCapacityMah,
                    invertSignOverride = prefs.invertCurrentSign
                )
                _liveState.value = snapshot

                val sample = TelemetrySample(
                    timestampMs = snapshot.timestampMs,
                    percentage = snapshot.percentage,
                    currentMa = snapshot.currentMa,
                    powerWatts = snapshot.powerWatts,
                    voltageVolts = snapshot.voltageVolts,
                    temperatureCelsius = snapshot.temperatureCelsius
                )
                val updatedBuffer = (_liveRingBuffer.value + sample).takeLast(180) // last 3 mins at 1Hz
                _liveRingBuffer.value = updatedBuffer

                handleSessionRecording(snapshot)
                recordDailyHealthIfNeeded(snapshot)

                delay(1000L)
            }
        }
    }

    private suspend fun handleSessionRecording(state: LiveBatteryState) {
        if (state.isCharging) {
            val currentSession = activeSession
            if (currentSession == null) {
                val newSession = ChargingSessionEntity(
                    startTimeMs = state.timestampMs,
                    endTimeMs = state.timestampMs,
                    startPercent = state.percentage,
                    endPercent = state.percentage,
                    peakWatts = state.powerWatts,
                    avgCurrentMa = max(0, state.currentMa),
                    maxTempCelsius = state.temperatureCelsius,
                    powerSource = state.powerSource.label
                )
                val insertedId = dao.insertSession(newSession)
                activeSession = newSession.copy(id = insertedId)
                activeSessionMaSum = max(0, state.currentMa).toLong()
                activeSessionSamples = 1
                lastPointSavedMs = 0L
            } else {
                activeSessionMaSum += max(0, state.currentMa)
                activeSessionSamples += 1
                val updated = currentSession.copy(
                    endTimeMs = state.timestampMs,
                    endPercent = state.percentage,
                    peakWatts = max(currentSession.peakWatts, state.powerWatts),
                    avgCurrentMa = (activeSessionMaSum / activeSessionSamples).toInt(),
                    maxTempCelsius = max(currentSession.maxTempCelsius, state.temperatureCelsius)
                )
                activeSession = updated
                dao.updateSession(updated)
            }

            // Persist a chart point every 5 seconds
            val session = activeSession
            if (session != null && state.timestampMs - lastPointSavedMs >= 5000L) {
                lastPointSavedMs = state.timestampMs
                dao.insertSessionPoint(
                    SessionPointEntity(
                        sessionId = session.id,
                        timestampMs = state.timestampMs,
                        batteryPercent = state.percentage,
                        currentMa = state.currentMa,
                        powerWatts = state.powerWatts,
                        voltageVolts = state.voltageVolts,
                        temperatureCelsius = state.temperatureCelsius
                    )
                )
            }
        } else if (activeSession != null) {
            activeSession = null
            activeSessionMaSum = 0L
            activeSessionSamples = 0
        }
    }

    private suspend fun recordDailyHealthIfNeeded(state: LiveBatteryState) {
        val today = LocalDate.now().toEpochDay()
        if (dao.countHealthRecordsForDay(today) == 0 && state.estimatedFullCapacityMah > 500) {
            dao.insertHealthRecord(
                HealthRecordEntity(
                    dateEpochDay = today,
                    timestampMs = state.timestampMs,
                    healthPercent = state.estimatedHealthPercent,
                    estimatedCapacityMah = state.estimatedFullCapacityMah,
                    designCapacityMah = state.designCapacityMah
                )
            )
        }
    }

    suspend fun getSessionReplayPoints(sessionId: Long): List<SessionPointEntity> {
        return dao.getPointsForSession(sessionId)
    }

    suspend fun saveChargerBenchmark(
        name: String,
        peakWatts: Float,
        averageWatts: Float,
        averageMa: Int,
        stabilityPercent: Int,
        speedTier: String
    ) {
        dao.insertBenchmark(
            ChargerBenchmarkEntity(
                name = name.ifBlank { "Charger Test" },
                timestampMs = System.currentTimeMillis(),
                peakWatts = peakWatts,
                averageWatts = averageWatts,
                averageMa = averageMa,
                stabilityPercent = stabilityPercent,
                speedTier = speedTier
            )
        )
    }

    suspend fun deleteChargerBenchmark(id: Long) {
        dao.deleteBenchmark(id)
    }

    suspend fun updatePreferences(transform: (AlertPreferences) -> AlertPreferences) {
        val current = alertPreferences.first()
        val updated = transform(current)
        context.dataStore.edit { prefs ->
            prefs[Keys.TARGET_ALERT_ENABLED] = updated.targetChargeAlertEnabled
            prefs[Keys.TARGET_PERCENT] = updated.targetChargePercent
            prefs[Keys.HIGH_TEMP_ENABLED] = updated.highTempAlertEnabled
            prefs[Keys.HIGH_TEMP_CELSIUS] = updated.highTempThresholdCelsius
            prefs[Keys.AUTO_AOD] = updated.autoLaunchAodOnCharge
            prefs[Keys.INVERT_SIGN] = updated.invertCurrentSign
            prefs[Keys.CUSTOM_DESIGN_CAP] = updated.customDesignCapacityMah
        }
    }
}
