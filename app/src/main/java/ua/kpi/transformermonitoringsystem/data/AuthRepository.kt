package ua.kpi.transformermonitoringsystem.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ua.kpi.transformermonitoringsystem.data.model.AuthCredentials
import ua.kpi.transformermonitoringsystem.data.model.AuthResponse
import ua.kpi.transformermonitoringsystem.data.model.ChangeRoleToAdminRequest
import ua.kpi.transformermonitoringsystem.data.model.LogoutRequest
import ua.kpi.transformermonitoringsystem.database.AuthDataStore

interface AuthRepository {
    val accessTokenFlow: Flow<String?>
    val refreshTokenFlow: Flow<String?>
    val roleFlow: Flow<String>
    val loginFlow: Flow<String?>

    suspend fun register(credentials: AuthCredentials): Result<AuthResponse>
    suspend fun login(credentials: AuthCredentials): Result<AuthResponse>
    suspend fun logout(): Result<Unit>
    suspend fun changeRoleToAdmin(secretKey: String): Result<Unit>
    suspend fun changeRoleToUser(): Result<Unit>
}

class AuthRepositoryImpl(
    private val authApi: AuthApiService,
    private val authDataStore: AuthDataStore
) : AuthRepository {

    override val accessTokenFlow: Flow<String?> = authDataStore.accessTokenFlow
    override val refreshTokenFlow: Flow<String?> = authDataStore.refreshTokenFlow
    override val roleFlow: Flow<String> = authDataStore.roleFlow
    override val loginFlow: Flow<String?> = authDataStore.loginFlow

    private suspend fun isAuthenticated(): Boolean =
        !authDataStore.accessTokenFlow.firstOrNull().isNullOrBlank()

    private fun extractRoleFromJwt(token: String): String {
        return try {
            val parts = token.split(".")
            if (parts.size < 2) return "USER"
            val payloadBytes = Base64.decode(
                parts[1],
                Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
            )
            val json = JSONObject(String(payloadBytes, Charsets.UTF_8))
            val rawRole = json.optString("role", "").uppercase().removePrefix("ROLE_")
            if (rawRole == "ADMIN" || rawRole == "USER") rawRole else "USER"
        } catch (_: Exception) {
            "USER"
        }
    }

    private suspend inline fun <T> safeCall(
        crossinline block: suspend () -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun register(credentials: AuthCredentials): Result<AuthResponse> = safeCall {
        val response = authApi.register(credentials)
        authDataStore.saveAuthData(
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
            role = extractRoleFromJwt(response.accessToken),
            login = credentials.login
        )
        response
    }

    override suspend fun login(credentials: AuthCredentials): Result<AuthResponse> = safeCall {
        val response = authApi.login(credentials)
        authDataStore.saveAuthData(
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
            role = extractRoleFromJwt(response.accessToken),
            login = credentials.login
        )
        response
    }

    override suspend fun logout(): Result<Unit> = safeCall {
        try {
            val refreshToken = authDataStore.refreshTokenFlow.firstOrNull()
            if (!refreshToken.isNullOrBlank()) {
                authApi.logout(LogoutRequest(refreshToken))
            }
        } finally {
            authDataStore.clearAuthData()
        }
    }

    override suspend fun changeRoleToAdmin(secretKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) {
            return@withContext Result.failure(IllegalStateException("Користувач не авторизований"))
        }
        try {
            authApi.changeRoleToAdmin(ChangeRoleToAdminRequest(secretKey))
            authDataStore.updateRole("ADMIN")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun changeRoleToUser(): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isAuthenticated()) {
            return@withContext Result.failure(IllegalStateException("Користувач не авторизований"))
        }
        try {
            authApi.changeRoleToUser()
            authDataStore.updateRole("USER")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
