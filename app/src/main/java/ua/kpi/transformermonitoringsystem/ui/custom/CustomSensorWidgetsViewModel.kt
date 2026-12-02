package ua.kpi.transformermonitoringsystem.ui.custom

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.kpi.transformermonitoringsystem.database.SensorSettingsDataStore
import ua.kpi.transformermonitoringsystem.sensor.HardwareSensorManager
import javax.inject.Inject

// Модель відображення віджетів
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CustomSensorWidgetsViewModel @Inject constructor(
    private val sensorManager: HardwareSensorManager,
    private val settingsDataStore: SensorSettingsDataStore
) : ViewModel() {

    val isMagneticEnabled: StateFlow<Boolean> = settingsDataStore.isMagneticEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val isAccelerometerEnabled: StateFlow<Boolean> = settingsDataStore.isAccelerometerEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val magneticField: StateFlow<Float> = isMagneticEnabled
        .flatMapLatest { enabled ->
            if (enabled) {
                sensorManager.observeMagneticField().map { it.magnitude }
            } else {
                flowOf(0f)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0f)

    val accelerationVector: StateFlow<Pair<Float, Float>> = isAccelerometerEnabled
        .flatMapLatest { enabled ->
            if (enabled) {
                sensorManager.observeAccelerometer().map { it.x to it.y }
            } else {
                flowOf(0f to 0f)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0f to 0f)

    fun enableMagneticSensor() {
        viewModelScope.launch { settingsDataStore.setMagneticEnabled(true) }
    }

    fun enableAccelerometerSensor() {
        viewModelScope.launch { settingsDataStore.setAccelerometerEnabled(true) }
    }
}
