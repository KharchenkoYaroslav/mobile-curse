@file:Suppress("unused")

package ua.kpi.transformermonitoringsystem.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ua.kpi.transformermonitoringsystem.data.AuthApiService
import ua.kpi.transformermonitoringsystem.data.UserApiService
import ua.kpi.transformermonitoringsystem.data.TransformerApiService
import ua.kpi.transformermonitoringsystem.database.TransformerDao
import ua.kpi.transformermonitoringsystem.database.AuthDataStore
import ua.kpi.transformermonitoringsystem.data.AuthRepository
import ua.kpi.transformermonitoringsystem.data.AuthRepositoryImpl
import ua.kpi.transformermonitoringsystem.data.UserRepository
import ua.kpi.transformermonitoringsystem.data.UserRepositoryImpl
import ua.kpi.transformermonitoringsystem.data.TransformerRepository
import ua.kpi.transformermonitoringsystem.data.TransformerRepositoryImpl
import javax.inject.Singleton

// Провайдер репозиторіїв
@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {

    @Provides
    @Singleton
    fun provideAuthRepository(
        authApi: AuthApiService,
        authDataStore: AuthDataStore
    ): AuthRepository {
        return AuthRepositoryImpl(authApi, authDataStore)
    }

    @Provides
    @Singleton
    fun provideUserRepository(
        userApi: UserApiService,
        authDataStore: AuthDataStore
    ): UserRepository {
        return UserRepositoryImpl(userApi, authDataStore)
    }

    @Provides
    @Singleton
    fun provideTransformerRepository(
        transformerApi: TransformerApiService,
        dao: TransformerDao
    ): TransformerRepository {
        return TransformerRepositoryImpl(transformerApi, dao)
    }
}
