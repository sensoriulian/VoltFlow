package com.voltflow.batterymonitor.data.repository

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.voltflow.batterymonitor.data.local.BatteryDatabase
import com.voltflow.batterymonitor.data.local.ChargerBenchmarkEntity
import com.voltflow.batterymonitor.data.local.ChargingSessionEntity
import com.voltflow.batterymonitor.data.local.HealthRecordEntity
import com.voltflow.batterymonitor.data.local.SessionPointEntity
import com.voltflow.batterymonitor.data.model.ActivePeriod
import com.voltflow.batterymonitor.data.model.AppSettings
import com.voltflow.batterymonitor.data.model.LevelStat
import com.voltflow.batterymonitor.data.model.LiveBatteryState
import com.voltflow.batterymonitor.data.model.TelemetrySample
import com.voltflow.batterymonitor.sensor.BatteryHardwareReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    private val sessionMutex = Mutex()

    private val _liveState = MutableStateFlow(LiveBatteryState())
    val liveState: StateFlow<LiveBatteryState> = _liveState.asStateFlow()

    private val _liveRingBuffer = MutableStateFlow<List<TelemetrySample>>(emptyList())
    val liveRingBuffer: StateFlow<List<TelemetrySample>> = _liveRingBuffer.asStateFlow()

    private val _activePeriod = MutableStateFlow<ActivePeriod?>(null)
    val activePeriod: StateFlow<ActivePeriod?> = _activePeriod.asStateFlow()

    private var activeSession: ChargingSessionEntity? = null
    private var activeSessionMaSum: Long = 0L
    private var activeSessionSamples: Int = 0
    private var lastPointSavedMs: Long = 0L

    private object Keys {
        val CHARGE_ALERT = booleanPreferencesKey("charge_alert")
        val CHARGE_PCT = intPreferencesKey("charge_pct")
        val LOW_ALERT = booleanPreferencesKey("low_alert")
        val LOW_PCT = intPreferencesKey("low_pct")
        val TEMP_ALERT = booleanPreferencesKey("temp_alert")
        val TEMP_C = intPreferencesKey("temp_c")
        val ALARM_SOUND = booleanPreferencesKey("alarm_sound")
        val ALARM_TONE = intPreferencesKey("alarm_tone")
        val LOCK_NOTIF = booleanPreferencesKey("lock_notif")
        val MONITORING = booleanPreferencesKey("monitoring")
        val INVERT_SIGN = booleanPreferencesKey("invert_sign")
        val DUAL_CELL = booleanPreferencesKey("dual_cell")
        val CUSTOM_DESIGN_CAP = intPreferencesKey("custom_design_cap")
        val THEME = intPreferencesKey("theme")
        val LANGUAGE = stringPreferencesKey("language")
        val TEMP_F = booleanPreferencesKey("temp_f")
        val AOD_MODE = intPreferencesKey("aod_mode")
        val AOD_CLOCK = intPreferencesKey("aod_clock")
        val AOD_SPEEDO = intPreferencesKey("aod_speedo")
        val AOD_DETAILS = intPreferencesKey("aod_details")
        val AOD_COLOR = longPreferencesKey("aod_color")
        val AOD_BRIGHTNESS = intPreferencesKey("aod_brightness")
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            chargeLimitAlertEnabled = this[Keys.CHARGE_ALERT] ?: d.chargeLimitAlertEnabled,
            chargeLimitPercent = this[Keys.CHARGE_PCT] ?: d.chargeLimitPercent,
            lowBatteryAlertEnabled = this[Keys.LOW_ALERT] ?: d.lowBatteryAlertEnabled,
            lowBatteryPercent = this[Keys.LOW_PCT] ?: d.lowBatteryPercent,
            highTempAlertEnabled = this[Keys.TEMP_ALERT] ?: d.highTempAlertEnabled,
            highTempThresholdCelsius = this[Keys.TEMP_C] ?: d.highTempThresholdCelsius,
            alarmSound = this[Keys.ALARM_SOUND] ?: d.alarmSound,
            alarmToneIdx = this[Keys.ALARM_TONE] ?: d.alarmToneIdx,
            lockScreenNotification = this[Keys.LOCK_NOTIF] ?: d.lockScreenNotification,
            monitoringEnabled = this[Keys.MONITORING] ?: d.monitoringEnabled,
            invertCurrentSign = this[Keys.INVERT_SIGN] ?: d.invertCurrentSign,
            dualCellMode = this[Keys.DUAL_CELL] ?: d.dualCellMode,
            customDesignCapacityMah = this[Keys.CUSTOM_DESIGN_CAP] ?: d.customDesignCapacityMah,
            themeIdx = this[Keys.THEME] ?: d.themeIdx,
            language = this[Keys.LANGUAGE] ?: d.language,
            tempFahrenheit = this[Keys.TEMP_F] ?: d.tempFahrenheit,
            aodMode = this[Keys.AOD_MODE] ?: d.aodMode,
            aodClockStyle = this[Keys.AOD_CLOCK] ?: d.aodClockStyle,
            aodSpeedoStyle = this[Keys.AOD_SPEEDO] ?: d.aodSpeedoStyle,
            aodDetailsStyle = this[Keys.AOD_DETAILS] ?: d.aodDetailsStyle,
            aodColor = this[Keys.AOD_COLOR] ?: d.aodColor,
            aodBrightness = this[Keys.AOD_BRIGHTNESS] ?: d.aodBrightness
        )
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }
    val settings: StateFlow<AppSettings> =
        settingsFlow.stateIn(scope, SharingStarted.Eagerly, AppSettings())

    val recentSessions: Flow<List<ChargingSessionEntity>> = dao.observeRecentSessions()
    val chargerBenchmarks: Flow<List<ChargerBenchmarkEntity>> = dao.observeBenchmarks()
    val healthHistory: Flow<List<HealthRecordEntity>> = dao.observeHealthHistory()
    val levelStats: Flow<List<LevelStat>> = dao.observeLevelStats().map { list ->
        list.map { LevelStat(it.batteryPercent, it.avgWatts, it.maxWatts, it.avgTemp) }
    }

    init {
        startTelemetryLoop()
    }

    private fun startTelemetryLoop() {
        scope.launch {
            while (isActive) {
                try {
                    val prefs = settingsFlow.first()
                    val snapshot = hardwareReader.readSnapshot(
                        customDesignCapacityMah = prefs.customDesignCapacityMah,
                        invertSignOverride = prefs.invertCurrentSign,
                        dualCellMode = prefs.dualCellMode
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
                    _liveRingBuffer.value = (_liveRingBuffer.value + sample).takeLast(180)

                    updateActivePeriod(snapshot)
                    sessionMutex.withLock { handleSessionRecording(snapshot) }
                    recordDailyHealthIfNeeded(snapshot)
                } catch (_: Exception) {
                    // Keep the loop alive whatever a single read or DB write does
                }
                delay(1000L)
            }
        }
    }

    private fun updateActivePeriod(state: LiveBatteryState) {
        val current = _activePeriod.value
        _activePeriod.value = if (current == null || current.charging != state.isCharging) {
            ActivePeriod(
                charging = state.isCharging,
                startMs = state.timestampMs,
                startPercent = state.percentage,
                energySumWatts = state.powerWatts.toDouble(),
                samples = 1
            )
        } else {
            current.copy(
                energySumWatts = current.energySumWatts + state.powerWatts,
                samples = current.samples + 1
            )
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

    suspend fun getSessionReplayPoints(sessionId: Long): List<SessionPointEntity> =
        dao.getPointsForSession(sessionId)

    suspend fun clearChargeHistory() {
        sessionMutex.withLock {
            dao.clearSessionPoints()
            dao.clearSessions()
            activeSession = null
            activeSessionMaSum = 0L
            activeSessionSamples = 0
        }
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
                name = name.ifBlank { "Charger" },
                timestampMs = System.currentTimeMillis(),
                peakWatts = peakWatts,
                averageWatts = averageWatts,
                averageMa = averageMa,
                stabilityPercent = stabilityPercent,
                speedTier = speedTier
            )
        )
    }

    suspend fun deleteChargerBenchmark(id: Long) = dao.deleteBenchmark(id)

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val u = transform(prefs.toSettings())
            prefs[Keys.CHARGE_ALERT] = u.chargeLimitAlertEnabled
            prefs[Keys.CHARGE_PCT] = u.chargeLimitPercent
            prefs[Keys.LOW_ALERT] = u.lowBatteryAlertEnabled
            prefs[Keys.LOW_PCT] = u.lowBatteryPercent
            prefs[Keys.TEMP_ALERT] = u.highTempAlertEnabled
            prefs[Keys.TEMP_C] = u.highTempThresholdCelsius
            prefs[Keys.ALARM_SOUND] = u.alarmSound
            prefs[Keys.ALARM_TONE] = u.alarmToneIdx
            prefs[Keys.LOCK_NOTIF] = u.lockScreenNotification
            prefs[Keys.MONITORING] = u.monitoringEnabled
            prefs[Keys.INVERT_SIGN] = u.invertCurrentSign
            prefs[Keys.DUAL_CELL] = u.dualCellMode
            prefs[Keys.CUSTOM_DESIGN_CAP] = u.customDesignCapacityMah
            prefs[Keys.THEME] = u.themeIdx
            prefs[Keys.LANGUAGE] = u.language
            prefs[Keys.TEMP_F] = u.tempFahrenheit
            prefs[Keys.AOD_MODE] = u.aodMode
            prefs[Keys.AOD_CLOCK] = u.aodClockStyle
            prefs[Keys.AOD_SPEEDO] = u.aodSpeedoStyle
            prefs[Keys.AOD_DETAILS] = u.aodDetailsStyle
            prefs[Keys.AOD_COLOR] = u.aodColor
            prefs[Keys.AOD_BRIGHTNESS] = u.aodBrightness
        }
    }
}
