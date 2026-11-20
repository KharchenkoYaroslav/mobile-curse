package ua.kpi.transformermonitoringsystem.ui.transformers

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.transformermonitoringsystem.data.NetworkStats
import ua.kpi.transformermonitoringsystem.data.TransformerRepository
import ua.kpi.transformermonitoringsystem.database.entity.Transformer
import ua.kpi.transformermonitoringsystem.database.entity.TransformerStatus
import ua.kpi.transformermonitoringsystem.network.ErrorHandler
import java.net.UnknownHostException
import javax.inject.Inject

/**
 * ViewModel екрана списку трансформаторів («Заміри»).
 *
 * Реалізує реактивний конвеєр обробки даних (ПЗ №15):
 * 1. Отримує вхідний потік трансформаторів із репозиторію.
 * 2. Об'єднує (combine) джерело даних зі станами пошуку, багаторівневої фільтрації,
 *    багатокритеріального сортування та виділення активної картки.
 * 3. Публікує єдиний [uiState] через [StateFlow] для декларативного оновлення UI.
 */
@HiltViewModel
class TransformerViewModel @Inject constructor(
    private val repository: TransformerRepository,
    @ApplicationContext context: Context,
) : ViewModel() {

    private val appContext = context.applicationContext

    private val _allTransformers = MutableStateFlow<List<Transformer>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    private val _selectedStatus = MutableStateFlow(TransformerOperationalStatus.ALL)
    private val _selectedLoadThreshold = MutableStateFlow(LoadThresholdFilter.ANY)
    private val _sortField = MutableStateFlow(TransformerSortField.NAME)
    private val _sortDirection = MutableStateFlow(SortDirection.ASCENDING)
    private val _selectedTransformerId = MutableStateFlow<Int?>(null)

    // Backward compatibility / details states
    private val _selectedTransformer = MutableStateFlow<Transformer?>(null)
    val selectedTransformer: StateFlow<Transformer?> = _selectedTransformer.asStateFlow()

    private val _stats = MutableStateFlow<NetworkStats?>(null)
    val stats: StateFlow<NetworkStats?> = _stats.asStateFlow()

    private val _statuses = MutableStateFlow<List<TransformerStatus>>(emptyList())
    val statuses: StateFlow<List<TransformerStatus>> = _statuses.asStateFlow()

    private val _avgTemperature = MutableStateFlow(0.0)
    val avgTemperature: StateFlow<Double> = _avgTemperature.asStateFlow()

    private val _avgLoad = MutableStateFlow(0.0)
    val avgLoad: StateFlow<Double> = _avgLoad.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSubmitted = MutableStateFlow(false)
    val isSubmitted: StateFlow<Boolean> = _isSubmitted.asStateFlow()

    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    val isAscending: StateFlow<Boolean> = combine(_sortDirection) { dir ->
        dir[0] == SortDirection.ASCENDING
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val transformers: StateFlow<List<Transformer>> get() = MutableStateFlow(uiState.value.transformers).asStateFlow()

    private val filterCriteriaFlow = combine(
        _searchQuery,
        _selectedStatus,
        _selectedLoadThreshold,
        _sortField,
        _sortDirection
    ) { query, status, threshold, field, direction ->
        FilterCriteria(
            searchQuery = query,
            selectedStatus = status,
            selectedLoadThreshold = threshold,
            sortField = field,
            sortDirection = direction
        )
    }

    val uiState: StateFlow<TransformerListUiState> = combine(
        _allTransformers,
        filterCriteriaFlow,
        _selectedTransformerId,
        _isLoading,
        _errorMessage
    ) { transformers, criteria, selectedId, loading, error ->
        val normalizedQuery = criteria.searchQuery.trim().lowercase()

        val counts = mapOf(
            TransformerOperationalStatus.ALL to transformers.size,
            TransformerOperationalStatus.NORMAL to transformers.count {
                it.operationalStatus == TransformerOperationalStatus.NORMAL
            },
            TransformerOperationalStatus.WARNING to transformers.count {
                it.operationalStatus == TransformerOperationalStatus.WARNING
            },
            TransformerOperationalStatus.CRITICAL to transformers.count {
                it.operationalStatus == TransformerOperationalStatus.CRITICAL
            }
        )

        val filteredList = transformers.filter { transformer ->
            val matchesQuery = normalizedQuery.isEmpty() ||
                transformer.name.lowercase().contains(normalizedQuery) ||
                transformer.location.lowercase().contains(normalizedQuery) ||
                "#${transformer.id}".contains(normalizedQuery)

            val matchesStatus = criteria.selectedStatus == TransformerOperationalStatus.ALL ||
                transformer.operationalStatus == criteria.selectedStatus

            val matchesLoadThreshold = transformer.loadPercentage >= criteria.selectedLoadThreshold.minPercent

            matchesQuery && matchesStatus && matchesLoadThreshold
        }

        val comparator = buildComparator(criteria.sortField, criteria.sortDirection)
        val sortedList = filteredList.sortedWith(comparator)

        val validSelectedId = selectedId?.takeIf { id -> sortedList.any { it.id == id } }

        TransformerListUiState(
            transformers = sortedList,
            totalCount = transformers.size,
            searchQuery = criteria.searchQuery,
            selectedStatus = criteria.selectedStatus,
            selectedLoadThreshold = criteria.selectedLoadThreshold,
            sortField = criteria.sortField,
            sortDirection = criteria.sortDirection,
            selectedTransformerId = validSelectedId,
            statusCounts = counts,
            isLoading = loading,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TransformerListUiState(isLoading = true)
    )

    init {
        observeTransformers()
    }

    private fun observeTransformers() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null

            val localResult = repository.getAllTransformers(localOnly = true)
            localResult.onSuccess { list ->
                if (list.isNotEmpty()) {
                    _allTransformers.value = list
                    _stats.value = repository.getNetworkStats(list, localOnly = true).getOrNull()
                    _isLoading.value = false
                }
            }

            if (!ErrorHandler.isInternetAvailable(appContext)) {
                if (_allTransformers.value.isEmpty()) {
                    _errorMessage.value = ErrorHandler.handleException(appContext, UnknownHostException())
                }
                _isLoading.value = false
                return@launch
            }

            val remoteResult = repository.getAllTransformers(forceRefresh = true)
            remoteResult.onSuccess { list ->
                _allTransformers.value = list
                _stats.value = repository.getNetworkStats(list).getOrNull()
                _isLoading.value = false
                _errorMessage.value = null
            }.onFailure { throwable ->
                if (_allTransformers.value.isEmpty()) {
                    _errorMessage.value = ErrorHandler.handleException(appContext, throwable)
                }
                _isLoading.value = false
            }
        }
    }

    fun loadData(forceRefresh: Boolean = false) {
        if (forceRefresh) {
            refreshTransformers()
        } else {
            observeTransformers()
        }
    }

    fun refreshTransformers() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            runCatching {
                val result = repository.getAllTransformers(forceRefresh = true)
                result.onSuccess { list ->
                    _allTransformers.value = list
                    _stats.value = repository.getNetworkStats(list).getOrNull()
                }.onFailure { throwable ->
                    _errorMessage.value = throwable.localizedMessage ?: "Помилка оновлення телеметрії"
                }
            }.onFailure { throwable ->
                _errorMessage.value = throwable.localizedMessage ?: "Помилка оновлення телеметрії"
            }
            _isLoading.value = false
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun onClearSearch() {
        _searchQuery.value = ""
    }

    fun onStatusFilterSelect(status: TransformerOperationalStatus) {
        _selectedStatus.value = status
    }

    fun onLoadThresholdSelect(threshold: LoadThresholdFilter) {
        _selectedLoadThreshold.value = threshold
    }

    fun onSortFieldSelect(field: TransformerSortField) {
        if (_sortField.value == field) {
            onToggleSortDirection()
        } else {
            _sortField.value = field
        }
    }

    fun onToggleSortDirection() {
        _sortDirection.update { current ->
            if (current == SortDirection.ASCENDING) {
                SortDirection.DESCENDING
            } else {
                SortDirection.ASCENDING
            }
        }
    }

    fun toggleSortOrder() {
        onToggleSortDirection()
    }

    fun onTransformerCardSelect(transformerId: Int) {
        _selectedTransformerId.update { currentId ->
            if (currentId == transformerId) null else transformerId
        }
    }

    fun onResetAllFilters() {
        _searchQuery.value = ""
        _selectedStatus.value = TransformerOperationalStatus.ALL
        _selectedLoadThreshold.value = LoadThresholdFilter.ANY
    }

    fun selectTransformer(id: Int) {
        _errorMessage.value = null
        _selectedTransformerId.value = id
        _selectedTransformer.value = _allTransformers.value.find { it.id == id }

        viewModelScope.launch {
            if (_selectedTransformer.value == null) {
                repository.getTransformerById(id, localOnly = true).onSuccess { cached ->
                    _selectedTransformer.value = cached
                }
            }

            if (ErrorHandler.isInternetAvailable(appContext)) {
                repository.getTransformerById(id).onSuccess { fresh ->
                    _selectedTransformer.value = fresh
                }
            }
        }
        loadStatuses(id)
    }

    fun loadStatuses(transformerId: Int) {
        viewModelScope.launch {
            val cachedStatuses = repository.getStatuses(transformerId, localOnly = true).getOrDefault(emptyList())
            if (cachedStatuses.isNotEmpty()) {
                _statuses.value = cachedStatuses
                _avgTemperature.value = repository.getAverageTemperature(transformerId).getOrDefault(0.0)
                _avgLoad.value = repository.getAverageLoad(transformerId).getOrDefault(0.0)
            } else {
                _statuses.value = emptyList()
                val currentNode = _selectedTransformer.value
                    ?: repository.getTransformerById(transformerId, localOnly = true).getOrNull()
                _avgTemperature.value = currentNode?.temperature ?: 0.0
                _avgLoad.value = currentNode?.currentLoad ?: 0.0
            }

            if (ErrorHandler.isInternetAvailable(appContext)) {
                repository.getStatuses(transformerId).onSuccess { freshStatuses ->
                    _statuses.value = freshStatuses
                    if (freshStatuses.isNotEmpty()) {
                        _avgTemperature.value = repository.getAverageTemperature(transformerId).getOrDefault(0.0)
                        _avgLoad.value = repository.getAverageLoad(transformerId).getOrDefault(0.0)
                    }
                }
            }
        }
    }

    fun addTransformer(
        name: String,
        location: String,
        voltageStr: String,
        tempStr: String,
        loadStr: String,
        maxLoadStr: String = "100.0"
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _isSubmitted.value = false

            try {
                if (name.trim().length < 3) throw Exception("Назва має містити мінімум 3 символи")
                if (location.isBlank()) throw Exception("Локація не може бути порожньою")

                val v = voltageStr.toDoubleOrNull() ?: throw Exception("Введіть коректну напругу (число)")
                val t = tempStr.toDoubleOrNull() ?: throw Exception("Введіть коректну температуру (число)")
                val l = loadStr.toDoubleOrNull() ?: throw Exception("Введіть коректне навантаження (число)")
                val maxL = maxLoadStr.toDoubleOrNull() ?: throw Exception("Введіть коректне макс. навантаження (число)")

                if (v <= 0) throw Exception("Напруга має бути більшою за 0 В")
                if (t !in -50.0..150.0) throw Exception("Температура має бути в межах від -50 до 150 °C")
                if (l < 0.0) throw Exception("Поточне навантаження не може бути від'ємним")
                if (maxL <= 0.0) throw Exception("Максимальне навантаження має бути більшим за 0")
                if (!ErrorHandler.isInternetAvailable(appContext)) throw UnknownHostException()

                val transformer = Transformer(
                    name = name.trim(),
                    location = location.trim(),
                    currentLoad = l,
                    temperature = t,
                    maxLoad = maxL
                )
                val status = TransformerStatus(voltage = v, temperature = t, load = l, transformerId = 0)

                repository.insertTransformerWithData(transformer, listOf(status))
                    .onSuccess {
                        _isSubmitted.value = true
                        loadData(forceRefresh = true)
                    }
                    .onFailure { throw it }
            } catch (e: Exception) {
                _errorMessage.value = ErrorHandler.handleException(appContext, e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun addStatusForSelectedTransformer(voltageStr: String, tempStr: String, loadStr: String) {
        val transformerId = _selectedTransformerId.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val v = voltageStr.toDoubleOrNull() ?: throw Exception("Введіть коректну напругу (число)")
                val t = tempStr.toDoubleOrNull() ?: throw Exception("Введіть коректну температуру (число)")
                val l = loadStr.toDoubleOrNull() ?: throw Exception("Введіть коректне навантаження (число)")

                if (v <= 0) throw Exception("Напруга має бути більшою за 0 В")
                if (t !in -50.0..150.0) throw Exception("Температура має бути в межах від -50 до 150 °C")
                if (l < 0.0) throw Exception("Навантаження не може бути від'ємним")
                if (!ErrorHandler.isInternetAvailable(appContext)) throw UnknownHostException()

                val status = TransformerStatus(voltage = v, temperature = t, load = l, transformerId = transformerId)
                repository.addStatus(status)
                    .onSuccess {
                        repository.getTransformerById(transformerId).onSuccess { updated ->
                            _selectedTransformer.value = updated
                        }
                        loadStatuses(transformerId)
                        loadData(forceRefresh = true)
                        _isSubmitted.value = true
                    }
                    .onFailure { throw it }
            } catch (e: Exception) {
                _errorMessage.value = ErrorHandler.handleException(appContext, e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun deleteStatus(status: TransformerStatus) {
        viewModelScope.launch {
            if (!ErrorHandler.isInternetAvailable(appContext)) {
                _errorMessage.value = ErrorHandler.handleException(appContext, UnknownHostException())
                return@launch
            }
            repository.deleteStatus(status)
                .onSuccess {
                    val id = _selectedTransformerId.value ?: return@onSuccess
                    loadStatuses(id)
                }
                .onFailure { e ->
                    _errorMessage.value = ErrorHandler.handleException(appContext, e)
                }
        }
    }

    fun updateSelectedTransformer(name: String, location: String, maxLoadStr: String) {
        val transformer = _selectedTransformer.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _isSubmitted.value = false
            try {
                if (name.trim().length < 3) throw Exception("Назва має містити мінімум 3 символи")
                if (location.isBlank()) throw Exception("Локація не може бути порожньою")
                val maxL = maxLoadStr.toDoubleOrNull() ?: throw Exception("Введіть коректне макс. навантаження")
                if (maxL <= 0.0) throw Exception("Максимальне навантаження має бути більшим за 0")
                if (!ErrorHandler.isInternetAvailable(appContext)) throw UnknownHostException()

                val updatedTransformer = transformer.copy(
                    name = name.trim(),
                    location = location.trim(),
                    maxLoad = maxL
                )
                repository.updateTransformer(updatedTransformer)
                    .onSuccess { saved ->
                        _selectedTransformer.value = saved
                        _isSubmitted.value = true
                        loadData(forceRefresh = true)
                    }
                    .onFailure { throw it }
            } catch (e: Exception) {
                _errorMessage.value = ErrorHandler.handleException(appContext, e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun deleteSelectedTransformer() {
        val transformer = _selectedTransformer.value ?: return
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                if (!ErrorHandler.isInternetAvailable(appContext)) throw UnknownHostException()
                repository.deleteTransformer(transformer)
                    .onSuccess {
                        loadData(forceRefresh = true)
                        _isSubmitted.value = true
                    }
                    .onFailure { throw it }
            } catch (e: Exception) {
                _errorMessage.value = ErrorHandler.handleException(appContext, e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun resetSubmitState() { _isSubmitted.value = false }
    fun clearError() { _errorMessage.value = null }

    private fun buildComparator(
        field: TransformerSortField,
        direction: SortDirection
    ): Comparator<Transformer> {
        val baseComparator: Comparator<Transformer> = when (field) {
            TransformerSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            TransformerSortField.LOAD -> compareBy { it.currentLoad }
            TransformerSortField.UTILIZATION -> compareBy { it.loadPercentage }
            TransformerSortField.TEMPERATURE -> compareBy { it.temperature }
            TransformerSortField.ID -> compareBy { it.id }
        }

        val directedComparator = if (direction == SortDirection.ASCENDING) {
            baseComparator
        } else {
            baseComparator.reversed()
        }

        return directedComparator.thenBy { it.id }
    }

    private data class FilterCriteria(
        val searchQuery: String,
        val selectedStatus: TransformerOperationalStatus,
        val selectedLoadThreshold: LoadThresholdFilter,
        val sortField: TransformerSortField,
        val sortDirection: SortDirection
    )

    companion object {
        fun provideFactory(repository: TransformerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(TransformerViewModel::class.java)) {
                        return TransformerViewModel(repository, Application()) as T // fallback if needed
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
