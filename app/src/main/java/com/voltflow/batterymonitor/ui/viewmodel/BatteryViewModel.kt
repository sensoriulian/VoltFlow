package com.voltflow.batterymonitor.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.voltflow.batterymonitor.data.local.ChargerBenchmarkEntity
import com.voltflow.batterymonitor.data.local.ChargingSessionEntity
import com.voltflow.batterymonitor.data.local.HealthRecordEntity
import com.voltflow.batterymonitor.data.local.SessionPointEntity
import com.voltflow.batterymonitor.data.model.AlertPreferences
import com.voltflow.batterymonitor.data.model.LiveBatteryState
import com.voltflow.batterymonitor.data.model.PowerByLevelPoint
import com.voltflow.batterymonitor.data.model.SpeedTestState
import com.voltflow.batterymonitor.data.model.TelemetrySample
import com.voltflow.batterymonitor.data.repository.BatteryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class BatteryViewModel(private val repository: BatteryRepository) : ViewModel() {

    val liveState: StateFlow<LiveBatteryState> = repository.liveState
    val liveRingBuffer: StateFlow<List<TelemetrySample>> = repository.liveRingBuffer

    val alertPreferences: StateFlow<AlertPreferences> = repository.alertPreferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AlertPreferences()
    )

    val recentSessions: StateFlow<List<ChargingSessionEntity>> = repository.recentSessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val chargerBenchmarks: StateFlow<List<ChargerBenchmarkEntity>> = repository.chargerBenchmarks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val healthHistory: StateFlow<List<HealthRecordEntity>> = repository.healthHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val powerByLevel: StateFlow<List<PowerByLevelPoint>> = repository.powerByLevel.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _speedTestState = MutableStateFlow(SpeedTestState())
    val speedTestState: StateFlow<SpeedTestState> = _speedTestState.asStateFlow()

    private val _replaySession = MutableStateFlow<Pair<ChargingSessionEntity, List<SessionPointEntity>>?>(null)
    val replaySession: StateFlow<Pair<ChargingSessionEntity, List<SessionPointEntity>>?> = _replaySession.asStateFlow()

    private var speedTestJob: Job? = null

    fun startChargerSpeedTest(durationSeconds: Int = 20) {
        speedTestJob?.cancel()
        speedTestJob = viewModelScope.launch {
            val wattSamples = mutableListOf<Float>()
            val maSamples = mutableListOf<Int>()
            val startVoltage = liveState.value.voltageMv
            var minVoltage = startVoltage

            for (sec in 1..durationSeconds) {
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
                delay(1000L)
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
            _speedTestState.value = SpeedTestState()
        }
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

    fun updatePreferences(transform: (AlertPreferences) -> AlertPreferences) {
        viewModelScope.launch { repository.updatePreferences(transform) }
    }
}

class BatteryViewModelFactory(
    private val repository: BatteryRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BatteryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BatteryViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
