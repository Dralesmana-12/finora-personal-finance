package com.finora.app.data.remote.api

import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.data.remote.dto.ApiRequest
import com.finora.app.data.remote.dto.ApiResponse
import com.finora.app.domain.repository.AuthRepository
import kotlinx.serialization.json.JsonObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FinoraRemoteDataSource @Inject constructor(
    val apiService: FinoraApiService,
    private val preferences: UserPreferencesDataStore,
    private val authRepository: AuthRepository
) {
    suspend fun <T> executeAuthenticated(
        action: String,
        payload: JsonObject = JsonObject(emptyMap()),
        idempotencyKey: String? = null,
        call: suspend (url: String, request: ApiRequest) -> ApiResponse<T>
    ): Result<T> {
        return runCatching {
            val url = preferences.getGasWebAppUrl()
            require(url.isNotBlank()) { "URL Web App Google Apps Script belum dikonfigurasi" }
            val idToken = authRepository.getActiveIdToken()
            require(idToken.isNotBlank()) { "Sesi Google belum aktif. Silakan masuk kembali." }

            val response = call(
                url,
                ApiRequest(
                    action = action,
                    idToken = idToken,
                    idempotencyKey = idempotencyKey,
                    payload = payload
                )
            )
            if (!response.success || response.data == null) {
                if (response.errorCode == "TOKEN_EXPIRED" || response.errorCode == "UNAUTHORIZED") {
                    authRepository.handleTokenExpired()
                }
                error(response.error ?: response.message.ifBlank { "Operasi $action gagal" })
            }
            response.data
        }
    }

    fun newIdempotencyKey(): String = UUID.randomUUID().toString()
}
