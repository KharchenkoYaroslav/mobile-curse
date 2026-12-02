package ua.kpi.transformermonitoringsystem.ui.sensors

import android.hardware.Sensor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ua.kpi.transformermonitoringsystem.database.SensorSettingsDataStore
import ua.kpi.transformermonitoringsystem.notifications.AlertStateRepository
import ua.kpi.transformermonitoringsystem.notifications.TransformerNotificationHelper
import ua.kpi.transformermonitoringsystem.sensor.HardwareSensorManager
import ua.kpi.transformermonitoringsystem.sensor.Vector3Reading
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class SensorLogEntry(
    val id: Long,
    val timestampMs: Long,
    val formattedTime: String,
    val sensorType: Int,
    val sensorLabel: String,
    val value: Float,
    val threshold: Float,
    val unit: String,
    val isExceeded: Boolean
)

enum class SensorLogFilter(val title: String) {
    ALL("Усі"),
    MAGNETIC("Магнітометр"),
    ACCELEROMETER("Акселерометр"),
    EXCEEDED_ONLY("Перевищення")
}

enum class SensorLogSort(val title: String) {
    TIME_DESC("За часом"),
    VALUE_DESC("За значенням ↓")
}

// Модель представлення сенсорів

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HardwareSensorsViewModel @Inject constructor(
    private val sensorManager: HardwareSensorManager,
    private val settingsDataStore: SensorSettingsDataStore,
    private val notificationHelper: TransformerNotificationHelper,
    alertStateRepository: AlertStateRepository
) : ViewModel() {

    companion object {
        private const val MAX_NORMAL_LOG_ENTRIES = 20
        private const val MAX_EXCEEDED_LOG_ENTRIES = 20
        private const val LOG_RECORD_INTERVAL_MS = 600L
        private const val ALERT_COOLDOWN_MS = 15_000L
    }

    // Реактивний статус дій зі сповіщень із єдиного Singleton-репозиторію
    val alertActionStatus: StateFlow<String> = alertStateRepository.lastActionStatus

    val isMagneticEnabled: StateFlow<Boolean> = settingsDataStore.isMagneticEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val isAccelerometerEnabled: StateFlow<Boolean> = settingsDataStore.isAccelerometerEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val magneticData: StateFlow<Vector3Reading?> = isMagneticEnabled
        .flatMapLatest { enabled ->
            if (enabled) sensorManager.observeMagneticField() else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val accelerometerData: StateFlow<Vector3Reading?> = isAccelerometerEnabled
        .flatMapLatest { enabled ->
            if (enabled) sensorManager.observeAccelerometer() else flowOf(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _magneticMagnitude = MutableStateFlow(0f)
    val magneticMagnitude: StateFlow<Float> = _magneticMagnitude.asStateFlow()

    private val _vibrationMagnitude = MutableStateFlow(0f)
    val vibrationMagnitude: StateFlow<Float> = _vibrationMagnitude.asStateFlow()

    private val _accelVector = MutableStateFlow(Pair(0f, 0f))

    private val _magneticThreshold = MutableStateFlow(80f)
    val magneticThreshold: StateFlow<Float> = _magneticThreshold.asStateFlow()

    private val _vibrationThreshold = MutableStateFlow(4.5f)
    val vibrationThreshold: StateFlow<Float> = _vibrationThreshold.asStateFlow()

    // Окремі буфери журналів для звичайних вимірювань та вимірювань із перевищенням порогу
    private val _normalLogEntries = MutableStateFlow<List<SensorLogEntry>>(emptyList())
    private val _exceededLogEntries = MutableStateFlow<List<SensorLogEntry>>(emptyList())

    private val _selectedFilter = MutableStateFlow(SensorLogFilter.ALL)
    val selectedFilter: StateFlow<SensorLogFilter> = _selectedFilter.asStateFlow()

    private val _selectedSort = MutableStateFlow(SensorLogSort.TIME_DESC)
    val selectedSort: StateFlow<SensorLogSort> = _selectedSort.asStateFlow()

    /**
     * Відфільтрований та відсортований потік записів сенсорів для табличного відображення в UI.
     * Звичайні вимірювання зберігаються в окремому буфері та ніколи не витісняють зафіксовані перевищення.
     */
    val filteredLogEntries: StateFlow<List<SensorLogEntry>> = combine(
        _normalLogEntries,
        _exceededLogEntries,
        _selectedFilter,
        _selectedSort
    ) { normal, exceeded, filter, sort ->
        val entries = normal + exceeded
        val filtered = when (filter) {
            SensorLogFilter.ALL -> entries
            SensorLogFilter.MAGNETIC -> entries.filter { it.sensorType == Sensor.TYPE_MAGNETIC_FIELD }
            SensorLogFilter.ACCELEROMETER -> entries.filter { it.sensorType == Sensor.TYPE_ACCELEROMETER }
            SensorLogFilter.EXCEEDED_ONLY -> exceeded
        }
        when (sort) {
            SensorLogSort.TIME_DESC -> filtered.sortedByDescending { it.timestampMs }
            SensorLogSort.VALUE_DESC -> filtered.sortedByDescending { it.value }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var lastMagneticLogTime = 0L
    private var lastAccelLogTime = 0L
    private var lastMagneticAlertTime = 0L
    private var lastAccelAlertTime = 0L
    private var logSequenceId = 0L

    init {
        observeThresholds()
        observeHardwareSensors()
    }

    private fun observeThresholds() {
        viewModelScope.launch {
            settingsDataStore.magneticThresholdFlow.collect { _magneticThreshold.value = it }
        }
        viewModelScope.launch {
            settingsDataStore.vibrationThresholdFlow.collect { _vibrationThreshold.value = it }
        }
    }

    private fun observeHardwareSensors() {
        // Потік даних магнітометра
        viewModelScope.launch {
            magneticData.collect { reading ->
                if (reading != null) {
                    _magneticMagnitude.value = reading.magnitude
                    val threshold = _magneticThreshold.value
                    val isExceeded = reading.magnitude > threshold
                    val now = System.currentTimeMillis()

                    if (now - lastMagneticLogTime >= LOG_RECORD_INTERVAL_MS) {
                        lastMagneticLogTime = now
                        appendLogEntry(
                            sensorType = Sensor.TYPE_MAGNETIC_FIELD,
                            sensorLabel = "Магнітне поле",
                            value = reading.magnitude,
                            threshold = threshold,
                            unit = "мкТл",
                            isExceeded = isExceeded
                        )
                    }

                    if (isExceeded && now - lastMagneticAlertTime >= ALERT_COOLDOWN_MS) {
                        lastMagneticAlertTime = now
                        notificationHelper.showInteractiveCriticalAlert(
                            title = "Аномалія магнітного поля",
                            message = "Зафіксовано ${"%.1f".format(reading.magnitude)} мкТл (поріг ${"%.1f".format(threshold)} мкТл)"
                        )
                    }
                } else {
                    _magneticMagnitude.value = 0f
                }
            }
        }

        // Потік даних акселерометра з компенсацією гравітації
        viewModelScope.launch {
            accelerometerData.collect { reading ->
                if (reading != null) {
                    _vibrationMagnitude.value = reading.magnitude
                    _accelVector.value = Pair(reading.x, reading.y)
                    val threshold = _vibrationThreshold.value
                    val isExceeded = reading.magnitude > threshold
                    val now = System.currentTimeMillis()

                    if (now - lastAccelLogTime >= LOG_RECORD_INTERVAL_MS) {
                        lastAccelLogTime = now
                        appendLogEntry(
                            sensorType = Sensor.TYPE_ACCELEROMETER,
                            sensorLabel = "Вібрація корпусу",
                            value = reading.magnitude,
                            threshold = threshold,
                            unit = "м/с²",
                            isExceeded = isExceeded
                        )
                    }

                    if (isExceeded && now - lastAccelAlertTime >= ALERT_COOLDOWN_MS) {
                        lastAccelAlertTime = now
                        notificationHelper.showInteractiveCriticalAlert(
                            title = "Критична вібрація трансформатора",
                            message = "Прискорення ${"%.2f".format(reading.magnitude)} м/с² (поріг ${"%.2f".format(threshold)} м/с²)"
                        )
                    }
                } else {
                    _vibrationMagnitude.value = 0f
                    _accelVector.value = Pair(0f, 0f)
                }
            }
        }
    }

    fun setMagneticSensorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setMagneticEnabled(enabled)
        }
    }

    fun setAccelerometerSensorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsDataStore.setAccelerometerEnabled(enabled)
        }
    }

    private fun appendLogEntry(
        sensorType: Int,
        sensorLabel: String,
        value: Float,
        threshold: Float,
        unit: String,
        isExceeded: Boolean
    ) {
        val now = System.currentTimeMillis()
        val timeString = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(now))
        val entry = SensorLogEntry(
            id = ++logSequenceId,
            timestampMs = now,
            formattedTime = timeString,
            sensorType = sensorType,
            sensorLabel = sensorLabel,
            value = value,
            threshold = threshold,
            unit = unit,
            isExceeded = isExceeded
        )
        if (isExceeded) {
            _exceededLogEntries.update { current ->
                (listOf(entry) + current).take(MAX_EXCEEDED_LOG_ENTRIES)
            }
        } else {
            _normalLogEntries.update { current ->
                (listOf(entry) + current).take(MAX_NORMAL_LOG_ENTRIES)
            }
        }
    }

    fun updateFilter(filter: SensorLogFilter) {
        _selectedFilter.value = filter
    }

    fun updateSort(sort: SensorLogSort) {
        _selectedSort.value = sort
    }

    fun clearLogs() {
        _normalLogEntries.value = emptyList()
        _exceededLogEntries.value = emptyList()
    }

    fun updateMagneticThreshold(value: Float) {
        _magneticThreshold.value = value
        viewModelScope.launch { settingsDataStore.saveMagneticThreshold(value) }
    }

    fun updateVibrationThreshold(value: Float) {
        _vibrationThreshold.value = value
        viewModelScope.launch { settingsDataStore.saveVibrationThreshold(value) }
    }

    /**
     * Генерує тестову критичну тривогу з унікальним ID для перевірки декількох сповіщень одночасно.
     */
    fun triggerTestCriticalAlert() {
        notificationHelper.showInteractiveCriticalAlert(
            title = "Тестова тривога ТП-22",
            message = "Перевірка інтерактивного сповіщення та синхронізації зі шторкою"
        )
    }
}
