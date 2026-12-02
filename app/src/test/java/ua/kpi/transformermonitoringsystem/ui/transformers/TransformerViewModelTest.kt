package ua.kpi.transformermonitoringsystem.ui.transformers

import android.content.Context
import android.content.ContextWrapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import ua.kpi.transformermonitoringsystem.data.TransformerRepository
import ua.kpi.transformermonitoringsystem.data.model.Transformer
import ua.kpi.transformermonitoringsystem.data.model.TransformerStats
import ua.kpi.transformermonitoringsystem.data.model.TransformerStatus

// Тест моделі відтворення трансформаторів

@OptIn(ExperimentalCoroutinesApi::class)
class TransformerViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var fakeRepository: FakeTransformerRepository
    private lateinit var viewModel: TransformerViewModel

    @Before
    fun setUp() {
        fakeRepository = FakeTransformerRepository().apply {
            storedTransformers = listOf(
                Transformer(id = 1, name = "ТП-Альфа", location = "Північна", currentLoad = 40.0, temperature = 50.0, maxLoad = 100.0),
                Transformer(id = 2, name = "ТП-Бета", location = "Центральна", currentLoad = 80.0, temperature = 75.0, maxLoad = 100.0),
                Transformer(id = 3, name = "ТП-Гамма", location = "Південна", currentLoad = 95.0, temperature = 92.0, maxLoad = 100.0)
            )
        }
        viewModel = TransformerViewModel(
            repository = fakeRepository,
            context = StubOfflineContext()
        )
    }

    @Test
    fun `uiState loads transformers from repository and computes operational status counts`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        val state = viewModel.uiState.value
        assertEquals(3, state.transformers.size)
        assertEquals(1, state.statusCounts[TransformerOperationalStatus.NORMAL])
        assertEquals(1, state.statusCounts[TransformerOperationalStatus.WARNING])
        assertEquals(1, state.statusCounts[TransformerOperationalStatus.CRITICAL])
    }

    @Test
    fun `uiState filters by search query, operational status and load threshold`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onSearchQueryChange("Гамма")
        assertEquals(listOf("ТП-Гамма"), viewModel.uiState.value.transformers.map { it.name })
        assertTrue(viewModel.uiState.value.hasActiveFilters)

        viewModel.onResetAllFilters()
        assertFalse(viewModel.uiState.value.hasActiveFilters)
        assertEquals(3, viewModel.uiState.value.transformers.size)

        viewModel.onStatusFilterSelect(TransformerOperationalStatus.WARNING)
        viewModel.onLoadThresholdSelect(LoadThresholdFilter.ABOVE_75)
        assertEquals(listOf("ТП-Бета"), viewModel.uiState.value.transformers.map { it.name })
    }

    @Test
    fun `uiState sorts transformers by temperature descending`() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.onSortFieldSelect(TransformerSortField.TEMPERATURE)
        viewModel.onToggleSortDirection()

        val sortedNames = viewModel.uiState.value.transformers.map { it.name }
        assertEquals(listOf("ТП-Гамма", "ТП-Бета", "ТП-Альфа"), sortedNames)
    }

    @Test
    fun `addTransformer sets errorMessage when input validation fails`() = runTest {
        viewModel.addTransformer(
            name = "ТП", // менше 3 символів
            location = "Київ",
            voltageStr = "220",
            tempStr = "60",
            loadStr = "50",
            maxLoadStr = "100"
        )

        assertNotNull(viewModel.errorMessage.value)
        assertFalse(viewModel.isSubmitted.value)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val testDispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

private class StubOfflineContext : ContextWrapper(null) {
    override fun getApplicationContext(): Context = this
    override fun getSystemService(name: String): Any? = null
}

private class FakeTransformerRepository : TransformerRepository {
    var storedTransformers: List<Transformer> = emptyList()

    override suspend fun getAllTransformers(forceRefresh: Boolean, localOnly: Boolean): Result<List<Transformer>> =
        Result.success(storedTransformers)

    override suspend fun getTransformerById(id: Int, localOnly: Boolean): Result<Transformer> =
        storedTransformers.find { it.id == id }?.let { Result.success(it) }
            ?: Result.failure(NoSuchElementException())

    override suspend fun addTransformer(transformer: Transformer): Result<Transformer> =
        Result.success(transformer)

    override suspend fun insertTransformerWithData(
        transformer: Transformer,
        statuses: List<TransformerStatus>
    ): Result<Transformer> = Result.success(transformer)

    override suspend fun updateTransformer(transformer: Transformer): Result<Transformer> =
        Result.success(transformer)

    override suspend fun deleteTransformer(transformer: Transformer): Result<Unit> = Result.success(Unit)
    override suspend fun deleteTransformerById(id: Int): Result<Unit> = Result.success(Unit)

    override suspend fun getStats(transformers: List<Transformer>, localOnly: Boolean): Result<TransformerStats> =
        Result.success(calculateStatsLocally(transformers))

    override fun calculateStatsLocally(transformers: List<Transformer>): TransformerStats =
        TransformerStats(
            totalPower = transformers.sumOf { it.currentLoad },
            criticalIssues = transformers.count { it.operationalStatus == TransformerOperationalStatus.CRITICAL },
            averageLoad = if (transformers.isEmpty()) 0.0 else transformers.map { it.currentLoad }.average(),
            averageTemperature = if (transformers.isEmpty()) 0.0 else transformers.map { it.temperature }.average(),
            totalCount = transformers.size
        )

    override suspend fun getStatuses(transformerId: Int, localOnly: Boolean): Result<List<TransformerStatus>> =
        Result.success(emptyList())

    override suspend fun addStatus(status: TransformerStatus): Result<TransformerStatus> = Result.success(status)
    override suspend fun deleteStatus(status: TransformerStatus): Result<Unit> = Result.success(Unit)
    override suspend fun getAverageTemperature(transformerId: Int): Result<Double> = Result.success(0.0)
    override suspend fun getAverageLoad(transformerId: Int): Result<Double> = Result.success(0.0)
}
