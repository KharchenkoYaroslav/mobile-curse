package ua.kpi.transformermonitoringsystem.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ua.kpi.transformermonitoringsystem.data.model.Transformer
import ua.kpi.transformermonitoringsystem.data.model.TransformerStats
import ua.kpi.transformermonitoringsystem.data.model.TransformerStatus
import ua.kpi.transformermonitoringsystem.database.TransformerDao
import ua.kpi.transformermonitoringsystem.database.entity.Transformer as TransformerEntity
import ua.kpi.transformermonitoringsystem.database.entity.TransformerStatus as TransformerStatusEntity
import java.io.IOException

// Тести репозиторію трансформаторів

class TransformerRepositoryImplTest {

    private lateinit var fakeApi: FakeTransformerApiService
    private lateinit var fakeDao: FakeTransformerDao
    private lateinit var repository: TransformerRepositoryImpl

    @Before
    fun setUp() {
        fakeApi = FakeTransformerApiService()
        fakeDao = FakeTransformerDao()
        repository = TransformerRepositoryImpl(fakeApi, fakeDao)
    }

    @Test
    fun `calculateStatsLocally calculates power, averages and critical issues correctly`() {
        val transformers = listOf(
            // Нормальний режим: 40/100 кВт (40%), 55 C
            Transformer(id = 1, name = "ТП-101", location = "Корпус 1", currentLoad = 40.0, temperature = 55.0, maxLoad = 100.0),
            // Підвищене навантаження: 80/100 кВт (80%), 72 C (не критичний)
            Transformer(id = 2, name = "ТП-102", location = "Корпус 2", currentLoad = 80.0, temperature = 72.0, maxLoad = 100.0),
            // Критичний за температурою (> 85 C)
            Transformer(id = 3, name = "ТП-103", location = "Корпус 3", currentLoad = 60.0, temperature = 90.0, maxLoad = 100.0),
            // Критичний за завантаженням (> 90%)
            Transformer(id = 4, name = "ТП-104", location = "Корпус 4", currentLoad = 95.0, temperature = 65.0, maxLoad = 100.0)
        )

        val stats = repository.calculateStatsLocally(transformers)

        assertEquals(275.0, stats.totalPower, 0.01)
        assertEquals(2, stats.criticalIssues)
        assertEquals(68.75, stats.averageLoad, 0.01)
        assertEquals(70.5, stats.averageTemperature, 0.01)
        assertEquals(4, stats.totalCount)
    }

    @Test
    fun `getAllTransformers fetches from API and synchronizes local Room cache`() = runTest {
        fakeApi.remoteTransformers = listOf(
            Transformer(id = 1, name = "ТП-Київ-1", location = "50.4501, 30.5234", currentLoad = 50.0, temperature = 60.0, maxLoad = 100.0),
            Transformer(id = 2, name = "ТП-Київ-2", location = "50.4547, 30.5238", currentLoad = 70.0, temperature = 68.0, maxLoad = 100.0)
        )

        val result = repository.getAllTransformers(forceRefresh = true)

        assertTrue(result.isSuccess)
        assertEquals(2, result.getOrNull()?.size)
        assertEquals(2, fakeDao.getAllTransformers().size)
        assertEquals("ТП-Київ-1", fakeDao.getAllTransformers().first().name)
    }

    @Test
    fun `getAllTransformers falls back to Room cache when network fails and forceRefresh is false`() = runTest {
        fakeDao.insertTransformer(
            TransformerEntity(id = 10, name = "Кешований ТП", location = "вул. Політехнічна, 14", currentLoad = 45.0, temperature = 52.0, maxLoad = 100.0)
        )
        fakeApi.shouldThrowNetworkError = true

        val result = repository.getAllTransformers(forceRefresh = false)

        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull()?.size)
        assertEquals("Кешований ТП", result.getOrNull()?.first()?.name)
    }

    @Test
    fun `getAllTransformers with localOnly returns failure when cache is empty`() = runTest {
        val result = repository.getAllTransformers(localOnly = true)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is NoSuchElementException)
    }

    @Test
    fun `getAverageTemperature and getAverageLoad compute averages from statuses`() = runTest {
        fakeDao.insertStatus(TransformerStatusEntity(id = 1, transformerId = 5, voltage = 220.0, temperature = 60.0, load = 40.0))
        fakeDao.insertStatus(TransformerStatusEntity(id = 2, transformerId = 5, voltage = 221.0, temperature = 70.0, load = 60.0))

        val avgTemp = repository.getAverageTemperature(5)
        val avgLoad = repository.getAverageLoad(5)

        assertEquals(65.0, avgTemp.getOrThrow(), 0.01)
        assertEquals(50.0, avgLoad.getOrThrow(), 0.01)
    }
}

private class FakeTransformerApiService : TransformerApiService {
    var remoteTransformers: List<Transformer> = emptyList()
    var remoteStatuses: MutableList<TransformerStatus> = mutableListOf()
    var shouldThrowNetworkError: Boolean = false

    private fun checkNetwork() {
        if (shouldThrowNetworkError) throw IOException("Simulated network failure")
    }

    override suspend fun getTransformers(): List<Transformer> {
        checkNetwork()
        return remoteTransformers
    }

    override suspend fun getTransformerById(id: Int): Transformer {
        checkNetwork()
        return remoteTransformers.first { it.id == id }
    }

    override suspend fun addTransformer(transformer: Transformer): Transformer {
        checkNetwork()
        val created = transformer.copy(id = (remoteTransformers.maxOfOrNull { it.id } ?: 0) + 1)
        remoteTransformers = remoteTransformers + created
        return created
    }

    override suspend fun updateTransformer(id: Int, transformer: Transformer): Transformer {
        checkNetwork()
        return transformer
    }

    override suspend fun deleteTransformer(id: Int) {
        checkNetwork()
        remoteTransformers = remoteTransformers.filterNot { it.id == id }
    }

    override suspend fun getStats(): TransformerStats {
        checkNetwork()
        return TransformerStats(totalCount = remoteTransformers.size)
    }

    override suspend fun getStatuses(id: Int): List<TransformerStatus> {
        checkNetwork()
        return remoteStatuses.filter { it.transformerId == id }
    }

    override suspend fun addStatus(id: Int, status: TransformerStatus): TransformerStatus {
        checkNetwork()
        val created = status.copy(id = (remoteStatuses.maxOfOrNull { it.id } ?: 0) + 1, transformerId = id)
        remoteStatuses.add(created)
        return created
    }

    override suspend fun deleteStatus(statusId: Int) {
        checkNetwork()
        remoteStatuses.removeAll { it.id == statusId }
    }
}

private class FakeTransformerDao : TransformerDao {
    private val transformers = mutableListOf<TransformerEntity>()
    private val statuses = mutableListOf<TransformerStatusEntity>()

    override suspend fun insertTransformer(transformer: TransformerEntity): Long {
        transformers.removeAll { it.id == transformer.id }
        transformers.add(transformer)
        return transformer.id.toLong()
    }

    override suspend fun getAllTransformers(): List<TransformerEntity> =
        transformers.sortedBy { it.name }

    override suspend fun updateTransformer(transformer: TransformerEntity) {
        val index = transformers.indexOfFirst { it.id == transformer.id }
        if (index >= 0) transformers[index] = transformer
    }

    override suspend fun deleteTransformer(transformer: TransformerEntity) {
        transformers.removeAll { it.id == transformer.id }
    }

    override suspend fun insertStatus(status: TransformerStatusEntity) {
        statuses.removeAll { it.id == status.id }
        statuses.add(status)
    }

    override suspend fun deleteStatus(status: TransformerStatusEntity) {
        statuses.removeAll { it.id == status.id }
    }

    override suspend fun getStatusesForTransformer(transformerId: Int): List<TransformerStatusEntity> =
        statuses.filter { it.transformerId == transformerId }.sortedByDescending { it.id }

    override suspend fun deleteStatusesForTransformer(transformerId: Int) {
        statuses.removeAll { it.transformerId == transformerId }
    }

    override suspend fun replaceStatusesForTransformer(
        transformerId: Int,
        statuses: List<TransformerStatusEntity>
    ) {
        deleteStatusesForTransformer(transformerId)
        statuses.forEach { insertStatus(it) }
    }

    override suspend fun getAverageTemperature(transformerId: Int): Double? {
        val list = statuses.filter { it.transformerId == transformerId }
        return if (list.isEmpty()) null else list.map { it.temperature }.average()
    }

    override suspend fun getAverageLoad(transformerId: Int): Double? {
        val list = statuses.filter { it.transformerId == transformerId }
        return if (list.isEmpty()) null else list.map { it.load }.average()
    }
}
