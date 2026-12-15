package com.voltflow.batterymonitor.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voltflow.batterymonitor.data.local.ChargerBenchmarkEntity
import com.voltflow.batterymonitor.data.local.ChargingSessionEntity
import com.voltflow.batterymonitor.data.local.HealthRecordEntity
import com.voltflow.batterymonitor.data.local.SessionPointEntity
import com.voltflow.batterymonitor.data.model.ActivePeriod
import com.voltflow.batterymonitor.data.model.AppSettings
import com.voltflow.batterymonitor.data.model.LevelStat
import com.voltflow.batterymonitor.data.model.LiveBatteryState
import com.voltflow.batterymonitor.data.model.SpeedTestState
import com.voltflow.batterymonitor.data.model.TelemetrySample
import com.voltflow.batterymonitor.data.repository.BatteryRepository
import com.voltflow.batterymonitor.usage.UsageStatsReader
import com.voltflow.batterymonitor.usage.UsageSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class BatteryViewModel(
    private val repository: BatteryRepository,
    private val usageReader: UsageStatsReader
) : ViewModel() {

    val liveState: StateFlow<LiveBatteryState> = repository.liveState
    val liveRingBuffer: StateFlow<List<TelemetrySample>> = repository.liveRingBuffer
    val activePeriod: StateFlow<ActivePeriod?> = repository.activePeriod
    val settings: StateFlow<AppSettings> = repository.settings

    val recentSessions: StateFlow<List<ChargingSessionEntity>> = repository.recentSessions.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val chargerBenchmarks: StateFlow<List<ChargerBenchmarkEntity>> = repository.chargerBenchmarks.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val healthHistory: StateFlow<List<HealthRecordEntity>> = repository.healthHistory.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val levelStats: StateFlow<List<LevelStat>> = repository.levelStats.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    private val _usage = MutableStateFlow<UsageSummary?>(null)
    val usage: StateFlow<UsageSummary?> = _usage.asStateFlow()

    private val _usagePermission = MutableStateFlow(false)
    val usagePermission: StateFlow<Boolean> = _usagePermission.asStateFlow()

    private val _usageLoading = MutableStateFlow(false)
    val usageLoading: StateFlow<Boolean> = _usageLoading.asStateFlow()

    private val _speedTestState = MutableStateFlow(SpeedTestState(targetSeconds = 20))
    val speedTestState: StateFlow<SpeedTestState> = _speedTestState.asStateFlow()

    private val _replaySession = MutableStateFlow<Pair<ChargingSessionEntity, List<SessionPointEntity>>?>(null)
    val replaySession: StateFlow<Pair<ChargingSessionEntity, List<SessionPointEntity>>?> = _replaySession.asStateFlow()

    private var speedTestJob: Job? = null

    fun refreshUsage() {
        viewModelScope.launch {
            val granted = usageReader.hasPermission()
            _usagePermission.value = granted
            if (!granted) return@launch
            _usageLoading.value = true
            try {
                _usage.value = withContext(Dispatchers.IO) { usageReader.readSummary() }
            } catch (_: Exception) {
            } finally {
                _usageLoading.value = false
            }
        }
    }

    fun startChargerSpeedTest(durationSeconds: Int = 20) {
        speedTestJob?.cancel()
        speedTestJob = viewModelScope.launch {
            val wattSamples = mutableListOf<Float>()
            val maSamples = mutableListOf<Int>()
            val startVoltage = liveState.value.voltageMv
            var minVoltage = startVoltage
            _speedTestState.value = SpeedTestState(isRunning = true, targetSeconds = durationSeconds)

            for (sec in 1..durationSeconds) {
                delay(1000L)
                val snap = liveState.value
                wattSamples.add(snap.powerWatts)
                maSamples.add(abs(snap.currentMa))
                minVoltage = min(minVoltage, snap.voltageMv)

                val avgW = wattSamples.average().toFloat()
                val peakW = wattSamples.maxOrNull() ?: 0f
                val avgMa = maSamples.average().roundToInt()
                val spread = if (peakW > 0.1f) ((peakW - (wattSamples.minOrNull() ?: 0f)) / peakW) else 0f
                val stability = (100f - (spread * 50f)).roundToInt().coerceIn(40, 100)

                _speedTestState.value = SpeedTestState(
                    isRunning = sec < durationSeconds,
                    elapsedSeconds = sec,
                    targetSeconds = durationSeconds,
                    samplesCount = wattSamples.size,
                    peakWatts = peakW,
                    averageWatts = avgW,
                    averageMa = avgMa,
                    voltageDropMv = max(0, startVoltage - minVoltage),
                    stabilityPercent = stability,
                    detectedTier = snap.speedTier.label
                )
            }
        }
    }

    fun saveSpeedTestResult(chargerName: String) {
        val result = _speedTestState.value
        if (result.samplesCount == 0) return
        viewModelScope.launch {
            repository.saveChargerBenchmark(
                name = chargerName,
                peakWatts = result.peakWatts,
                averageWatts = result.averageWatts,
                averageMa = result.averageMa,
                stabilityPercent = result.stabilityPercent,
                speedTier = result.detectedTier
            )
            _speedTestState.value = SpeedTestState(targetSeconds = 20)
        }
    }

    fun resetSpeedTest() {
        speedTestJob?.cancel()
        _speedTestState.value = SpeedTestState(targetSeconds = 20)
    }

    fun deleteBenchmark(id: Long) {
        viewModelScope.launch { repository.deleteChargerBenchmark(id) }
    }

    fun openSessionReplay(session: ChargingSessionEntity) {
        viewModelScope.launch {
            val points = repository.getSessionReplayPoints(session.id)
            _replaySession.value = session to points
        }
    }

    fun closeSessionReplay() {
        _replaySession.value = null
    }

    fun clearChargeHistory() {
        viewModelScope.launch { repository.clearChargeHistory() }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repository.updateSettings(transform) }
    }
}

class BatteryViewModelFactory(
    private val repository: BatteryRepository,
    private val usageReader: UsageStatsReader
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BatteryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BatteryViewModel(repository, usageReader) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
