package ua.kpi.transformermonitoringsystem.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.kpi.transformermonitoringsystem.data.model.Transformer
import ua.kpi.transformermonitoringsystem.data.model.TransformerStats
import ua.kpi.transformermonitoringsystem.data.model.TransformerStatus
import ua.kpi.transformermonitoringsystem.database.TransformerDao
import ua.kpi.transformermonitoringsystem.network.ErrorHandler.retryRequest
import ua.kpi.transformermonitoringsystem.ui.transformers.TransformerOperationalStatus
import ua.kpi.transformermonitoringsystem.ui.transformers.operationalStatus
import ua.kpi.transformermonitoringsystem.util.toDto
import ua.kpi.transformermonitoringsystem.util.toEntity

interface TransformerRepository {
    suspend fun getAllTransformers(
        forceRefresh: Boolean = false,
        localOnly: Boolean = false
    ): Result<List<Transformer>>

    suspend fun getTransformerById(
        id: Int,
        localOnly: Boolean = false
    ): Result<Transformer>

    suspend fun addTransformer(transformer: Transformer): Result<Transformer>

    suspend fun insertTransformerWithData(
        transformer: Transformer,
        statuses: List<TransformerStatus> = emptyList()
    ): Result<Transformer>

    suspend fun updateTransformer(transformer: Transformer): Result<Transformer>
    suspend fun deleteTransformer(transformer: Transformer): Result<Unit>
    suspend fun deleteTransformerById(id: Int): Result<Unit>

    suspend fun getStats(
        transformers: List<Transformer>,
        localOnly: Boolean = false
    ): Result<TransformerStats>

    fun calculateStatsLocally(transformers: List<Transformer>): TransformerStats

    suspend fun getStatuses(
        transformerId: Int,
        localOnly: Boolean = false
    ): Result<List<TransformerStatus>>

    suspend fun addStatus(status: TransformerStatus): Result<TransformerStatus>
    suspend fun deleteStatus(status: TransformerStatus): Result<Unit>
    suspend fun getAverageTemperature(transformerId: Int): Result<Double>
    suspend fun getAverageLoad(transformerId: Int): Result<Double>
}

class TransformerRepositoryImpl(
    private val transformerApi: TransformerApiService,
    private val dao: TransformerDao
) : TransformerRepository {

    private suspend inline fun <T> safeCall(
        crossinline block: suspend () -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getAllTransformers(
        forceRefresh: Boolean,
        localOnly: Boolean
    ): Result<List<Transformer>> = withContext(Dispatchers.IO) {
        if (localOnly) {
            val localData = dao.getAllTransformers().map { it.toDto() }
            return@withContext if (localData.isNotEmpty()) {
                Result.success(localData)
            } else {
                Result.failure(NoSuchElementException("Локальний кеш трансформаторів порожній"))
            }
        }

        try {
            val remoteDtos = retryRequest(times = 3) { transformerApi.getTransformers() }
            val remoteEntities = remoteDtos.map { it.toEntity() }

            val localMap = dao.getAllTransformers().associateBy { it.id }
            val remoteIds = remoteEntities.map { it.id }.toSet()

            localMap.values
                .filter { it.id !in remoteIds }
                .forEach { dao.deleteTransformer(it) }

            remoteEntities.forEach { remote ->
                if (localMap.containsKey(remote.id)) {
                    dao.updateTransformer(remote)
                } else {
                    dao.insertTransformer(remote)
                }
            }

            Result.success(remoteDtos)
        } catch (e: Exception) {
            if (!forceRefresh) {
                val localData = dao.getAllTransformers().map { it.toDto() }
                if (localData.isNotEmpty()) {
                    return@withContext Result.success(localData)
                }
            }
            Result.failure(e)
        }
    }

    override suspend fun getTransformerById(
        id: Int,
        localOnly: Boolean
    ): Result<Transformer> = withContext(Dispatchers.IO) {
        if (localOnly) {
            val local = dao.getAllTransformers().find { it.id == id }?.toDto()
            return@withContext if (local != null) {
                Result.success(local)
            } else {
                Result.failure(NoSuchElementException("Трансформатор з ID $id відсутній у кеші"))
            }
        }

        try {
            val remoteDto = retryRequest(times = 2) { transformerApi.getTransformerById(id) }
            dao.updateTransformer(remoteDto.toEntity())
            Result.success(remoteDto)
        } catch (e: Exception) {
            val local = dao.getAllTransformers().find { it.id == id }?.toDto()
            if (local != null) Result.success(local) else Result.failure(e)
        }
    }

    override suspend fun addTransformer(transformer: Transformer): Result<Transformer> =
        insertTransformerWithData(transformer, emptyList())

    override suspend fun insertTransformerWithData(
        transformer: Transformer,
        statuses: List<TransformerStatus>
    ): Result<Transformer> = withContext(Dispatchers.IO) {
        try {
            val createdDto = retryRequest(times = 2) {
                transformerApi.addTransformer(transformer)
            }
            dao.insertTransformer(createdDto.toEntity())

            statuses.forEach { status ->
                val createdStatusDto = retryRequest(times = 2) {
                    transformerApi.addStatus(
                        createdDto.id,
                        status.copy(transformerId = createdDto.id)
                    )
                }
                dao.insertStatus(createdStatusDto.toEntity())
            }
            Result.success(createdDto)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateTransformer(transformer: Transformer): Result<Transformer> =
        withContext(Dispatchers.IO) {
            try {
                val updatedDto = retryRequest(times = 2) {
                    transformerApi.updateTransformer(transformer.id, transformer)
                }
                dao.updateTransformer(updatedDto.toEntity())
                Result.success(updatedDto)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun deleteTransformer(transformer: Transformer): Result<Unit> =
        deleteTransformerById(transformer.id)

    override suspend fun deleteTransformerById(id: Int): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                retryRequest(times = 2) { transformerApi.deleteTransformer(id) }
                dao.getAllTransformers().find { it.id == id }?.let { dao.deleteTransformer(it) }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun getStats(
        transformers: List<Transformer>,
        localOnly: Boolean
    ): Result<TransformerStats> = withContext(Dispatchers.IO) {
        if (localOnly) {
            return@withContext if (transformers.isNotEmpty()) {
                Result.success(calculateStatsLocally(transformers))
            } else {
                Result.failure(NoSuchElementException("Локальні дані для розрахунку статистики відсутні"))
            }
        }

        try {
            val stats = retryRequest(times = 2) { transformerApi.getStats() }
            Result.success(stats)
        } catch (e: Exception) {
            if (transformers.isNotEmpty()) {
                Result.success(calculateStatsLocally(transformers))
            } else {
                Result.failure(e)
            }
        }
    }


    override fun calculateStatsLocally(transformers: List<Transformer>): TransformerStats {
        if (transformers.isEmpty()) return TransformerStats()
        return TransformerStats(
            totalPower = transformers.sumOf { it.currentLoad },
            criticalIssues = transformers.count {
                it.operationalStatus == TransformerOperationalStatus.CRITICAL
            },
            averageLoad = transformers.map { it.currentLoad }.average(),
            averageTemperature = transformers.map { it.temperature }.average(),
            totalCount = transformers.size
        )
    }

    override suspend fun getStatuses(
        transformerId: Int,
        localOnly: Boolean
    ): Result<List<TransformerStatus>> = withContext(Dispatchers.IO) {
        if (localOnly) {
            val local = dao.getStatusesForTransformer(transformerId).map { it.toDto() }
            return@withContext if (local.isNotEmpty()) {
                Result.success(local)
            } else {
                Result.failure(NoSuchElementException("Історія показників у кеші порожня"))
            }
        }

        try {
            val remoteDtos = retryRequest(times = 2) { transformerApi.getStatuses(transformerId) }
            dao.replaceStatusesForTransformer(transformerId, remoteDtos.map { it.toEntity() })
            Result.success(remoteDtos)
        } catch (e: Exception) {
            val local = dao.getStatusesForTransformer(transformerId).map { it.toDto() }
            if (local.isNotEmpty()) Result.success(local) else Result.failure(e)
        }
    }

    override suspend fun addStatus(status: TransformerStatus): Result<TransformerStatus> =
        withContext(Dispatchers.IO) {
            try {
                val createdDto = retryRequest(times = 2) {
                    transformerApi.addStatus(status.transformerId, status)
                }
                dao.insertStatus(createdDto.toEntity())
                Result.success(createdDto)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun deleteStatus(status: TransformerStatus): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                retryRequest(times = 2) { transformerApi.deleteStatus(status.id) }
                dao.deleteStatus(status.toEntity())
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun getAverageTemperature(transformerId: Int): Result<Double> = safeCall {
        dao.getAverageTemperature(transformerId) ?: 0.0
    }

    override suspend fun getAverageLoad(transformerId: Int): Result<Double> = safeCall {
        dao.getAverageLoad(transformerId) ?: 0.0
    }
}
