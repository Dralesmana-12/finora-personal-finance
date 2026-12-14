package com.finora.app.di

import android.content.Context
import androidx.room.Room
import com.finora.app.BuildConfig
import com.finora.app.data.local.dao.AccountDao
import com.finora.app.data.local.dao.CategoryDao
import com.finora.app.data.local.dao.PendingOperationDao
import com.finora.app.data.local.dao.TransactionDao
import com.finora.app.data.local.database.FinoraDatabase
import com.finora.app.data.remote.api.FinoraApiService
import com.finora.app.data.repository.AuthRepositoryImpl
import com.finora.app.data.repository.DashboardRepositoryImpl
import com.finora.app.data.repository.FinanceRepositoryImpl
import com.finora.app.domain.repository.AuthRepository
import com.finora.app.domain.repository.DashboardRepository
import com.finora.app.domain.repository.FinanceRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideFinoraDatabase(@ApplicationContext context: Context): FinoraDatabase {
        return Room.databaseBuilder(
            context,
            FinoraDatabase::class.java,
            "finora_cache.db"
        ).fallbackToDestructiveMigration().build()
    }

    @Provides
    fun provideAccountDao(db: FinoraDatabase): AccountDao = db.accountDao()

    @Provides
    fun provideCategoryDao(db: FinoraDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideTransactionDao(db: FinoraDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun providePendingOperationDao(db: FinoraDatabase): PendingOperationDao = db.pendingOperationDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)

        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logging)
        }
        return builder.build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://script.google.com/")
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Provides
    @Singleton
    fun provideFinoraApiService(retrofit: Retrofit): FinoraApiService =
        retrofit.create(FinoraApiService::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindDashboardRepository(impl: DashboardRepositoryImpl): DashboardRepository

    @Binds
    @Singleton
    abstract fun bindFinanceRepository(impl: FinanceRepositoryImpl): FinanceRepository
}
