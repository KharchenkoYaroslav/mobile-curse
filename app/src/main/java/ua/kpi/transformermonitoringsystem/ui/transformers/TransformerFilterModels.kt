package ua.kpi.transformermonitoringsystem.ui.transformers

import ua.kpi.transformermonitoringsystem.data.model.Transformer
import ua.kpi.transformermonitoringsystem.data.model.TransformerStats
import ua.kpi.transformermonitoringsystem.shared.core.ITransformer
import java.util.Locale

/**
 * Рівні експлуатаційного стану трансформатора згідно з порогами телеметрії:
 * - КРИТИЧНИЙ: температура > 85 °C або завантаження > 90% від номінальної потужності;
 * - ПІДВИЩЕНИЙ: температура > 70 °C або завантаження > 75% від номінальної потужності;
 * - НОРМА: усі показники в межах штатного режиму.
 */
enum class TransformerOperationalStatus(val label: String) {
    ALL("Усі"),
    NORMAL("Норма"),
    WARNING("Підвищене"),
    CRITICAL("Критичний")
}

/**
 * Рівень 3 фільтрації: поріг завантаження потужності трансформатора (%).
 */
enum class LoadThresholdFilter(
    val label: String,
    val minPercent: Float
) {
    ANY("Будь-яке", 0f),
    ABOVE_50("> 50%", 50f),
    ABOVE_75("> 75%", 75f),
    ABOVE_90("> 90%", 90f)
}

/**
 * Доступні поля для багатокритеріального сортування списку трансформаторів.
 */
enum class TransformerSortField(val label: String) {
    NAME("Назва"),
    LOAD("Навантаження (кВт)"),
    UTILIZATION("Завантаження (%)"),
    TEMPERATURE("Температура (°C)"),
    ID("ID вузла")
}

/**
 * Напрямок сортування списку.
 */
enum class SortDirection(
    val label: String
) {
    ASCENDING("За зростанням"),
    DESCENDING("За спаданням")
}

/**
 * Коефіцієнт використання встановленої потужності трансформатора у відсотках (0..100+ %).
 */
val ITransformer.loadPercentage: Float
    get() = if (maxLoad > 0.0) {
        ((currentLoad / maxLoad) * 100.0).toFloat()
    } else {
        0f
    }

/**
 * Тепловий запас до аварійного порогу (85.0 °C).
 * Від'ємне значення означає перевищення гранично допустимої температури.
 */
val ITransformer.thermalMarginCelsius: Double
    get() = 85.0 - temperature

/**
 * Визначення поточного експлуатаційного статусу вузла за температурою та навантаженням.
 */
val ITransformer.operationalStatus: TransformerOperationalStatus
    get() = when {
        temperature > 85.0 || loadPercentage > 90f -> TransformerOperationalStatus.CRITICAL
        temperature > 70.0 || loadPercentage > 75f -> TransformerOperationalStatus.WARNING
        else -> TransformerOperationalStatus.NORMAL
    }

/**
 * Допоміжне форматування чисел з фіксованою точністю.
 */
fun Double.formatOneDecimal(): String = String.format(Locale.US, "%.1f", this)
fun Float.formatOneDecimal(): String = String.format(Locale.US, "%.1f", this)

/**
 * Єдиний реактивний стан екрана «Заміри» (ПЗ №15).
 */
data class TransformerListUiState(
    val transformers: List<Transformer> = emptyList(),
    val stats: TransformerStats? = null,
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val selectedStatus: TransformerOperationalStatus = TransformerOperationalStatus.ALL,
    val selectedLoadThreshold: LoadThresholdFilter = LoadThresholdFilter.ANY,
    val sortField: TransformerSortField = TransformerSortField.NAME,
    val sortDirection: SortDirection = SortDirection.ASCENDING,
    val selectedTransformerId: Int? = null,
    val statusCounts: Map<TransformerOperationalStatus, Int> = emptyMap(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
) {
    /**
     * Ознака наявності хоча б одного активного фільтра або пошукового запиту.
     */
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            selectedStatus != TransformerOperationalStatus.ALL ||
            selectedLoadThreshold != LoadThresholdFilter.ANY
}
