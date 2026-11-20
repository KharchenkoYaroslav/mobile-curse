package ua.kpi.transformermonitoringsystem.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.kpi.transformermonitoringsystem.data.TransformerRepository
import ua.kpi.transformermonitoringsystem.data.model.CombinedTransformerTelemetry
import ua.kpi.transformermonitoringsystem.data.model.ForecastTelemetryReading
import ua.kpi.transformermonitoringsystem.data.model.ProcessedSensorData
import ua.kpi.transformermonitoringsystem.data.model.SensorTelemetryReading
import ua.kpi.transformermonitoringsystem.data.model.TelemetryRiskLevel
import ua.kpi.transformermonitoringsystem.data.model.TelemetryStreamStatus
import ua.kpi.transformermonitoringsystem.data.model.Transformer
import ua.kpi.transformermonitoringsystem.util.toDto
import java.io.IOException
import javax.inject.Inject
import kotlin.random.Random

private suspend fun TransformerRepository.getTransformers(): List<Transformer> {
    return getAllTransformers().getOrDefault(emptyList()).map { it.toDto() }
}

/**
 * ViewModel для ПЗ №13: інжектить існуючий TransformerRepository напряму
 * та будує над реальними вузлами реактивний конвеєр телеметрії
 * (SharedFlow через shareIn, filter, map, combine, retryWhen, catch, stateIn).
 */
@HiltViewModel
class LiveTelemetryViewModel @Inject constructor(
    private val repository: TransformerRepository
) : ViewModel() {

    // Список реальних трансформаторів, завантажений із репозиторію (Room / REST API)
    private val _availableTransformers = MutableStateFlow<List<Transformer>>(emptyList())
    val availableTransformers: StateFlow<List<Transformer>> = _availableTransformers.asStateFlow()

    // Ідентифікатор обраного трансформатора для потокового моніторингу
    private val _selectedNodeId = MutableStateFlow<Int?>(null)
    val selectedNodeId: StateFlow<Int?> = _selectedNodeId.asStateFlow()

    // Прапорець для перевірки автоматичного відновлення потоку при збої (retryWhen)
    private val _simulateSensorFault = MutableStateFlow(false)

    // Поточний статус потокового конвеєра
    private val _streamStatus = MutableStateFlow<TelemetryStreamStatus>(
        TelemetryStreamStatus.Initializing
    )
    val streamStatus: StateFlow<TelemetryStreamStatus> = _streamStatus.asStateFlow()

    init {
        refreshTransformers()
    }

    /**
     * Завантажує список трансформаторів напряму з існуючого TransformerRepository.
     */
    fun refreshTransformers() {
        viewModelScope.launch {
            runCatching {
                repository.getTransformers()
            }.onSuccess { list ->
                _availableTransformers.value = list
                val currentId = _selectedNodeId.value
                if (list.isNotEmpty() && (currentId == null || list.none { it.id == currentId })) {
                    _selectedNodeId.value = list.first().id
                }
            }.onFailure { error ->
                _streamStatus.value = TelemetryStreamStatus.Error(
                    error.message ?: "Не вдалося завантажити список трансформаторів"
                )
            }
        }
    }

    fun selectTransformer(transformerId: Int) {
        _selectedNodeId.value = transformerId
    }

    fun triggerSimulatedStreamError() {
        _simulateSensorFault.value = true
    }

    // Реактивно відстежує обраний трансформатор зі списку _availableTransformers
    private val activeNodeFlow: Flow<Transformer> =
        combine(_availableTransformers, _selectedNodeId) { list, targetId ->
            list.find { it.id == targetId } ?: list.firstOrNull()
        }.filterNotNull()

    /**
     * Джерело №1: «Гарячий» потік даних із датчиків обраного трансформатора (1.0 с).
     * 1. flatMapLatest — автоматично перезапускає генерацію при зміні обраного вузла.
     * 2. retryWhen — перехоплює тимчасові збої, оновлює статус UI та відновлює роботу через 1.5 с.
     * 3. shareIn(..., replay = 1) — перетворює холодний flow на гарячий SharedFlow із кешем останнього значення.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val hotSensorFlow: SharedFlow<SensorTelemetryReading> =
        activeNodeFlow
            .flatMapLatest { node ->
                flow {
                    while (true) {
                        delay(1000L)

                        // Імітація тимчасової втрати зв'язку з датчиком для демонстрації retryWhen
                        if (_simulateSensorFault.compareAndSet(expect = true, update = false)) {
                            throw IOException("Тимчасова втрата пакету телеметрії від вузла «${node.name}»")
                        }

                        val voltage = 220.0 + Random.nextDouble(-6.5, 6.5)
                        val temp = (node.temperature + Random.nextDouble(-2.5, 4.5))
                            .coerceIn(-20.0, 140.0)
                        val load = (node.currentLoad + Random.nextDouble(-5.0, 7.5))
                            .coerceAtLeast(0.0)

                        _streamStatus.value = TelemetryStreamStatus.Active

                        emit(
                            SensorTelemetryReading(
                                transformerId = node.id,
                                transformerName = node.name,
                                voltage = voltage,
                                temperature = temp,
                                load = load,
                                timestampMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
            .retryWhen { cause, attempt ->
                _streamStatus.value = TelemetryStreamStatus.Retrying(
                    attempt = attempt + 1,
                    reason = cause.message ?: "Помилка зчитування датчика"
                )
                delay(1500L)
                true
            }
            .catch { error ->
                _streamStatus.value = TelemetryStreamStatus.Error(
                    error.message ?: "Критичний збій потоку"
                )
            }
            .shareIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                replay = 1
            )

    /**
     * Джерело №2: «Гарячий» потік прогнозної моделі навантаження і температури (1.5 с).
     * Працює асинхронно з іншою частотою оновлення, ніж потік датчиків.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val hotForecastFlow: SharedFlow<ForecastTelemetryReading> =
        activeNodeFlow
            .flatMapLatest { node ->
                flow {
                    while (true) {
                        delay(1500L)
                        val predictedLoad = (node.currentLoad * Random.nextDouble(0.96, 1.11))
                            .coerceAtLeast(0.0)
                        val loadRatio = if (node.maxLoad > 0.0) predictedLoad / node.maxLoad else 0.0
                        val predictedTemp = (node.temperature + loadRatio * 4.0)
                            .coerceIn(-20.0, 145.0)

                        emit(
                            ForecastTelemetryReading(
                                transformerId = node.id,
                                predictedLoad = predictedLoad,
                                predictedTemperature = predictedTemp,
                                confidencePercent = Random.nextInt(87, 99),
                                timestampMs = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
            .shareIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                replay = 1
            )

    /**
     * Конвеєр трансформації сирих показників датчиків:
     * - filter: відсіює фізично некоректні викиди АЦП;
     * - map: обчислює відсоток використання паспортної потужності maxLoad.
     */
    private val processedSensorFlow: Flow<ProcessedSensorData> =
        combine(hotSensorFlow, activeNodeFlow) { reading, node -> reading to node }
            .filter { (reading, _) ->
                reading.voltage > 0.0 && reading.temperature in -50.0..150.0 && reading.load >= 0.0
            }
            .map { (reading, node) ->
                val utilization = if (node.maxLoad > 0.0) {
                    (reading.load / node.maxLoad) * 100.0
                } else {
                    0.0
                }
                ProcessedSensorData(
                    transformerId = reading.transformerId,
                    transformerName = reading.transformerName,
                    voltage = reading.voltage,
                    temperature = reading.temperature,
                    load = reading.load,
                    loadUtilizationPercent = utilization,
                    timestampMs = reading.timestampMs
                )
            }

    /**
     * Фінальний комбінований потік стану для UI (combine + stateIn).
     * На відміну від zip, оператор combine не блокує швидший потік (1.0 с),
     * а миттєво формує новий стан при оновленні будь-якого з джерел.
     */
    val combinedTelemetryState: StateFlow<CombinedTransformerTelemetry?> =
        combine(
            processedSensorFlow,
            hotForecastFlow,
            activeNodeFlow
        ) { sensor, forecast, node ->
            val deviation = sensor.load - forecast.predictedLoad
            val thermalMargin = 85.0 - maxOf(sensor.temperature, forecast.predictedTemperature)

            val risk = when {
                sensor.temperature > 85.0 || sensor.load > node.maxLoad * 0.9 ->
                    TelemetryRiskLevel.CRITICAL
                sensor.temperature > 70.0 || forecast.predictedLoad > node.maxLoad * 0.85 ->
                    TelemetryRiskLevel.WARNING
                else ->
                    TelemetryRiskLevel.NORMAL
            }

            CombinedTransformerTelemetry(
                transformerId = node.id,
                transformerName = node.name,
                location = node.location,
                maxLoad = node.maxLoad,
                sensor = sensor,
                forecast = forecast,
                loadDeviation = deviation,
                thermalMarginCelsius = thermalMargin,
                riskLevel = risk
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )
}
