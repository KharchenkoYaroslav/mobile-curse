package ua.kpi.transformermonitoringsystem.data.model

/**
 * Сирі дані з «гарячого» потоку датчиків трансформатора (Джерело №1, інтервал 1.0 с).
 */
data class SensorTelemetryReading(
    val transformerId: Int,
    val transformerName: String,
    val voltage: Double,
    val temperature: Double,
    val load: Double,
    val timestampMs: Long
)

/**
 * Дані датчика після проходження операторів filter (відсіювання некоректних значень)
 * та map (розрахунок коефіцієнта завантаження відносно паспортного maxLoad).
 */
data class ProcessedSensorData(
    val transformerId: Int,
    val transformerName: String,
    val voltage: Double,
    val temperature: Double,
    val load: Double,
    val loadUtilizationPercent: Double,
    val timestampMs: Long
)

/**
 * Дані з «гарячого» потоку прогнозної моделі навантаження та нагріву (Джерело №2, інтервал 1.5 с).
 */
data class ForecastTelemetryReading(
    val transformerId: Int,
    val predictedLoad: Double,
    val predictedTemperature: Double,
    val confidencePercent: Int,
    val timestampMs: Long
)

/**
 * Результат об'єднання потоку датчиків і потоку прогнозної моделі через оператор combine.
 */
data class CombinedTransformerTelemetry(
    val transformerId: Int,
    val transformerName: String,
    val location: String,
    val maxLoad: Double,
    val sensor: ProcessedSensorData,
    val forecast: ForecastTelemetryReading,
    val loadDeviation: Double,
    val thermalMarginCelsius: Double,
    val riskLevel: TelemetryRiskLevel
)

enum class TelemetryRiskLevel(val label: String) {
    NORMAL("НОРМА"),
    WARNING("ПІДВИЩЕНЕ НАВАНТАЖЕННЯ"),
    CRITICAL("КРИТИЧНИЙ РЕЖИМ")
}

/**
 * Стан життєвого циклу потокового конвеєра для відображення роботи retryWhen та catch у UI.
 */
sealed interface TelemetryStreamStatus {
    data object Initializing : TelemetryStreamStatus
    data object Active : TelemetryStreamStatus
    data class Retrying(val attempt: Long, val reason: String) : TelemetryStreamStatus
    data class Error(val message: String) : TelemetryStreamStatus
}
