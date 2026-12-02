package ua.kpi.transformermonitoringsystem.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.transformermonitoringsystem.database.SensorSettingsDataStore
import ua.kpi.transformermonitoringsystem.sensor.HardwareSensorManager
import ua.kpi.transformermonitoringsystem.sensor.Vector3Reading
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * Типи апаратних сенсорів, доступних для аналітики.
 */
enum class AnalyticsSensorType(
    val title: String,
    val shortLabel: String,
    val unit: String
) {
    MAGNETIC_FIELD(
        title = "Магнітометр",
        shortLabel = "Магнітне поле",
        unit = "мкТл"
    ),
    ACCELEROMETER(
        title = "Акселерометр",
        shortLabel = "Вібрація корпусу",
        unit = "м/с²"
    )
}

/**
 * Режими побудови графіка.
 */
enum class ChartMode(val label: String) {
    COMBO("Комбінований"),
    LINE("Лінійний"),
    BAR("Стовпчиковий")
}

/**
 * Часові вікна відображення історії показників сенсора.
 */
enum class TelemetryInterval(val label: String, val durationMs: Long) {
    SEC_15("15 с", 15_000L),
    SEC_30("30 с", 30_000L),
    MIN_1("1 хв", 60_000L),
    MIN_5("5 хв", 300_000L)
}

/**
 * Точка часового ряду показників апаратного сенсора.
 */
data class SensorTelemetryPoint(
    val timestampMs: Long,
    val timeLabel: String,
    val value: Float,
    val x: Float,
    val y: Float,
    val z: Float,
    val threshold: Float,
    val isExceeded: Boolean
)

/**
 * Агрегований реактивний стан екрана аналітики сенсорів.
 */
data class SensorAnalyticsUiState(
    val selectedSensor: AnalyticsSensorType = AnalyticsSensorType.MAGNETIC_FIELD,
    val isSensorEnabled: Boolean = true,
    val isSensorHardwareAvailable: Boolean = true,
    val chartMode: ChartMode = ChartMode.COMBO,
    val selectedInterval: TelemetryInterval = TelemetryInterval.SEC_30,
    val isPaused: Boolean = false,
    val points: List<SensorTelemetryPoint> = emptyList(),
    val currentValue: Float = 0f,
    val averageValue: Float = 0f,
    val peakValue: Float = 0f,
    val minValue: Float = 0f,
    val thresholdValue: Float = 100f,
    val exceededCount: Int = 0,
    val unit: String = "мкТл"
)

/**
 * ViewModel просунутої аналітики апаратних сенсорів.
 * Підписується на потоки магнітометра й акселерометра через HardwareSensorManager,
 * виконує проріджування частоти опитування та формує агреговані метрики у StateFlow.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TelemetryAnalyticsViewModel @Inject constructor(
    private val sensorManager: HardwareSensorManager,
    private val settingsDataStore: SensorSettingsDataStore
) : ViewModel() {

    companion object {
        private const val SAMPLE_INTERVAL_MS = 500L
        private const val MAX_HISTORY_DURATION_MS = 300_000L
        private const val MAX_BUFFER_POINTS = 600
    }

    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val _selectedSensor = MutableStateFlow(AnalyticsSensorType.MAGNETIC_FIELD)
    private val _chartMode = MutableStateFlow(ChartMode.COMBO)
    private val _selectedInterval = MutableStateFlow(TelemetryInterval.SEC_30)
    private val _isPaused = MutableStateFlow(false)

    private val _magneticHistory = MutableStateFlow<List<SensorTelemetryPoint>>(emptyList())
    private val _accelerometerHistory = MutableStateFlow<List<SensorTelemetryPoint>>(emptyList())

    private val _isMagneticAvailable = MutableStateFlow(true)
    private val _isAccelerometerAvailable = MutableStateFlow(true)

    private val _latestMagneticThreshold = MutableStateFlow(100f)
    private val _latestVibrationThreshold = MutableStateFlow(2.5f)

    private var lastMagneticSampleMs = 0L
    private var lastAccelSampleMs = 0L

    private val isMagneticEnabledState: StateFlow<Boolean> = settingsDataStore.isMagneticEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), true)

    private val isAccelerometerEnabledState: StateFlow<Boolean> = settingsDataStore.isAccelerometerEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), true)

    init {
        observeThresholds()
        observeMagneticStream()
        observeAccelerometerStream()
    }

    private fun observeThresholds() {
        viewModelScope.launch {
            settingsDataStore.magneticThresholdFlow.collect { _latestMagneticThreshold.value = it }
        }
        viewModelScope.launch {
            settingsDataStore.vibrationThresholdFlow.collect { _latestVibrationThreshold.value = it }
        }
    }

    /**
     * Реактивне зчитування магнітометра з фільтрацією частоти запису у буфер історії.
     */
    private fun observeMagneticStream() {
        viewModelScope.launch {
            isMagneticEnabledState
                .flatMapLatest { enabled ->
                    if (!enabled) {
                        flowOf<Vector3Reading?>(null)
                    } else {
                        _isMagneticAvailable.value = true
                        sensorManager.observeMagneticField()
                            .onStart { _isMagneticAvailable.value = true }
                            .onCompletion { cause ->
                                // Якщо потік завершився без помилки одразу після старту — апаратний датчик відсутній
                                if (cause == null && _magneticHistory.value.isEmpty()) {
                                    _isMagneticAvailable.value = false
                                }
                            }
                    }
                }
                .collect { reading ->
                    if (reading == null || _isPaused.value) return@collect
                    _isMagneticAvailable.value = true

                    val now = reading.timestamp.takeIf { it > 0L } ?: System.currentTimeMillis()
                    if (now - lastMagneticSampleMs < SAMPLE_INTERVAL_MS) return@collect
                    lastMagneticSampleMs = now

                    val threshold = _latestMagneticThreshold.value
                    val point = SensorTelemetryPoint(
                        timestampMs = now,
                        timeLabel = timeFormatter.format(Date(now)),
                        value = reading.magnitude,
                        x = reading.x,
                        y = reading.y,
                        z = reading.z,
                        threshold = threshold,
                        isExceeded = reading.magnitude >= threshold
                    )
                    _magneticHistory.update { current ->
                        appendPointWithRetention(current, point, now)
                    }
                }
        }
    }

    /**
     * Реактивне зчитування акселерометра (з компенсацією гравітації) у буфер історії.
     */
    private fun observeAccelerometerStream() {
        viewModelScope.launch {
            isAccelerometerEnabledState
                .flatMapLatest { enabled ->
                    if (!enabled) {
                        flowOf<Vector3Reading?>(null)
                    } else {
                        _isAccelerometerAvailable.value = true
                        sensorManager.observeAccelerometer()
                            .onStart { _isAccelerometerAvailable.value = true }
                            .onCompletion { cause ->
                                if (cause == null && _accelerometerHistory.value.isEmpty()) {
                                    _isAccelerometerAvailable.value = false
                                }
                            }
                    }
                }
                .collect { reading ->
                    if (reading == null || _isPaused.value) return@collect
                    _isAccelerometerAvailable.value = true

                    val now = reading.timestamp.takeIf { it > 0L } ?: System.currentTimeMillis()
                    if (now - lastAccelSampleMs < SAMPLE_INTERVAL_MS) return@collect
                    lastAccelSampleMs = now

                    val threshold = _latestVibrationThreshold.value
                    val point = SensorTelemetryPoint(
                        timestampMs = now,
                        timeLabel = timeFormatter.format(Date(now)),
                        value = reading.magnitude,
                        x = reading.x,
                        y = reading.y,
                        z = reading.z,
                        threshold = threshold,
                        isExceeded = reading.magnitude >= threshold
                    )
                    _accelerometerHistory.update { current ->
                        appendPointWithRetention(current, point, now)
                    }
                }
        }
    }

    private fun appendPointWithRetention(
        history: List<SensorTelemetryPoint>,
        newPoint: SensorTelemetryPoint,
        nowMs: Long
    ): List<SensorTelemetryPoint> {
        val cutoff = nowMs - MAX_HISTORY_DURATION_MS
        val trimmed = if (history.size >= MAX_BUFFER_POINTS) {
            history.drop(history.size - MAX_BUFFER_POINTS + 1)
        } else {
            history
        }
        return (trimmed + newPoint).filter { it.timestampMs >= cutoff }
    }

    private data class ControlsSnapshot(
        val sensor: AnalyticsSensorType,
        val mode: ChartMode,
        val interval: TelemetryInterval,
        val paused: Boolean
    )

    private data class SensorConfigSnapshot(
        val magneticEnabled: Boolean,
        val accelEnabled: Boolean,
        val magneticThreshold: Float,
        val accelThreshold: Float,
        val magneticAvailable: Boolean,
        val accelAvailable: Boolean
    )

    private val controlsFlow = combine(
        _selectedSensor,
        _chartMode,
        _selectedInterval,
        _isPaused
    ) { sensor, mode, interval, paused ->
        ControlsSnapshot(sensor, mode, interval, paused)
    }

    private val configFlow = combine<Any, SensorConfigSnapshot>(
        isMagneticEnabledState,
        isAccelerometerEnabledState,
        _latestMagneticThreshold,
        _latestVibrationThreshold,
        _isMagneticAvailable,
        _isAccelerometerAvailable
    ) { values ->
        SensorConfigSnapshot(
            magneticEnabled = values[0] as Boolean,
            accelEnabled = values[1] as Boolean,
            magneticThreshold = values[2] as Float,
            accelThreshold = values[3] as Float,
            magneticAvailable = values[4] as Boolean,
            accelAvailable = values[5] as Boolean
        )
    }

    /**
     * Єдиний реактивний потік стану UI для екрана аналітики сенсорів.
     */
    val uiState: StateFlow<SensorAnalyticsUiState> = combine(
        controlsFlow,
        configFlow,
        _magneticHistory,
        _accelerometerHistory
    ) { controls, config, magHistory, accHistory ->
        val rawHistory = when (controls.sensor) {
            AnalyticsSensorType.MAGNETIC_FIELD -> magHistory
            AnalyticsSensorType.ACCELEROMETER -> accHistory
        }
        val activeThreshold = when (controls.sensor) {
            AnalyticsSensorType.MAGNETIC_FIELD -> config.magneticThreshold
            AnalyticsSensorType.ACCELEROMETER -> config.accelThreshold
        }
        val isSensorEnabled = when (controls.sensor) {
            AnalyticsSensorType.MAGNETIC_FIELD -> config.magneticEnabled
            AnalyticsSensorType.ACCELEROMETER -> config.accelEnabled
        }
        val isSensorAvailable = when (controls.sensor) {
            AnalyticsSensorType.MAGNETIC_FIELD -> config.magneticAvailable
            AnalyticsSensorType.ACCELEROMETER -> config.accelAvailable
        }

        // Фільтрація точок за обраним часовим вікном
        val referenceTimestamp = rawHistory.lastOrNull()?.timestampMs ?: System.currentTimeMillis()
        val windowStart = referenceTimestamp - controls.interval.durationMs
        val windowedPoints = rawHistory
            .filter { it.timestampMs >= windowStart }
            .map { point ->
                point.copy(
                    threshold = activeThreshold,
                    isExceeded = point.value >= activeThreshold
                )
            }

        val currentVal = windowedPoints.lastOrNull()?.value ?: 0f
        val avgVal = if (windowedPoints.isNotEmpty()) {
            windowedPoints.map { it.value }.average().toFloat()
        } else {
            0f
        }
        val peakVal = windowedPoints.maxOfOrNull { it.value } ?: 0f
        val minVal = windowedPoints.minOfOrNull { it.value } ?: 0f
        val exceededCount = windowedPoints.count { it.isExceeded }

        SensorAnalyticsUiState(
            selectedSensor = controls.sensor,
            isSensorEnabled = isSensorEnabled,
            isSensorHardwareAvailable = isSensorAvailable,
            chartMode = controls.mode,
            selectedInterval = controls.interval,
            isPaused = controls.paused,
            points = windowedPoints,
            currentValue = currentVal,
            averageValue = avgVal,
            peakValue = peakVal,
            minValue = minVal,
            thresholdValue = activeThreshold,
            exceededCount = exceededCount,
            unit = controls.sensor.unit
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SensorAnalyticsUiState()
    )

    fun selectSensor(sensor: AnalyticsSensorType) {
        _selectedSensor.value = sensor
    }

    fun setChartMode(mode: ChartMode) {
        _chartMode.value = mode
    }

    fun setInterval(interval: TelemetryInterval) {
        _selectedInterval.value = interval
    }

    fun togglePause() {
        _isPaused.update { !it }
    }

    fun clearHistory() {
        when (_selectedSensor.value) {
            AnalyticsSensorType.MAGNETIC_FIELD -> _magneticHistory.value = emptyList()
            AnalyticsSensorType.ACCELEROMETER -> _accelerometerHistory.value = emptyList()
        }
    }

    fun enableSelectedSensor() {
        viewModelScope.launch {
            when (_selectedSensor.value) {
                AnalyticsSensorType.MAGNETIC_FIELD -> settingsDataStore.setMagneticEnabled(true)
                AnalyticsSensorType.ACCELEROMETER -> settingsDataStore.setAccelerometerEnabled(true)
            }
        }
    }
}
