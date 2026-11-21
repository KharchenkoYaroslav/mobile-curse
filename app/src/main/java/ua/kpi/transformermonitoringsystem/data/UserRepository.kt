package ua.kpi.transformermonitoringsystem.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import ua.kpi.transformermonitoringsystem.data.model.UpdateUser
import ua.kpi.transformermonitoringsystem.data.model.UserProfile
import ua.kpi.transformermonitoringsystem.database.AuthDataStore
import ua.kpi.transformermonitoringsystem.network.ErrorHandler.retryRequest

interface UserRepository {
    suspend fun getCurrentUserProfile(): Result<UserProfile>
    suspend fun updateProfile(dto: UpdateUser): Result<UserProfile>
    suspend fun deleteProfile(): Result<UserProfile>
}

class UserRepositoryImpl(
    private val userApi: UserApiService,
    private val authDataStore: AuthDataStore
) : UserRepository {

    private suspend fun isAuthenticated(): Boolean =
        !authDataStore.accessTokenFlow.firstOrNull().isNullOrBlank()

    override suspend fun getCurrentUserProfile(): Result<UserProfile> = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) {
            return@withContext Result.failure(IllegalStateException("Користувач не авторизований"))
        }
        try {
            val profile = retryRequest(times = 2) { userApi.getCurrentUserProfile() }
            authDataStore.updateRole(profile.role.name)
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateProfile(dto: UpdateUser): Result<UserProfile> = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) {
            return@withContext Result.failure(IllegalStateException("Користувач не авторизований"))
        }
        try {
            val updated = retryRequest(times = 2) { userApi.updateProfile(dto) }
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteProfile(): Result<UserProfile> = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) {
            return@withContext Result.failure(IllegalStateException("Користувач не авторизований"))
        }
        try {
            val deleted = userApi.deleteProfile()
            authDataStore.clearAuthData()
            Result.success(deleted)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
