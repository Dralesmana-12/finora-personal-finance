package com.finora.app.data.repository

import com.finora.app.data.local.dao.AccountDao
import com.finora.app.data.local.dao.TransactionDao
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.data.remote.api.FinoraApiService
import com.finora.app.domain.repository.AuthRepository
import com.finora.app.utils.NetworkMonitor
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class DashboardConnectionTest {

    private lateinit var server: MockWebServer
    private lateinit var apiService: FinoraApiService
    private lateinit var preferences: UserPreferencesDataStore
    private lateinit var authRepository: AuthRepository
    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var repository: DashboardRepositoryImpl

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()

        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true }
        val okHttp = OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        apiService = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(okHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(FinoraApiService::class.java)

        preferences = mockk(relaxed = true)
        authRepository = mockk(relaxed = true)
        networkMonitor = mockk()
        val accountDao = mockk<AccountDao>(relaxed = true)
        val transactionDao = mockk<TransactionDao>(relaxed = true)

        coEvery { preferences.getGasWebAppUrl() } returns server.url("/exec").toString()
        coEvery { authRepository.getActiveIdToken() } returns "mock_google_id_token"
        every { networkMonitor.isCurrentlyOnline() } returns true

        repository = DashboardRepositoryImpl(
            apiService = apiService,
            preferences = preferences,
            accountDao = accountDao,
            transactionDao = transactionDao,
            authRepository = authRepository,
            networkMonitor = networkMonitor
        )
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun `testConnection succeeds across GAS 302 redirect and validates auth plus spreadsheet`() = runTest {
        // 1. GET ?action=health
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"success":true,"message":"FINORA Apps Script Backend Online","data":{"app":"FINORA","apiVersion":"1.0.0","timestamp":"2026-12-14T10:00:00Z"}}""")
        )
        // 2. POST verifyAuth -> 302 redirect (simulating Google Apps Script Web App behavior)
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", server.url("/googleusercontent-output-1").toString())
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"success":true,"message":"Autentikasi berhasil","data":{"authenticated":true,"apiVersion":"1.0.0","serverTime":"2026-12-14T10:00:01Z","user":{"email":"dralesmana788@gmail.com","name":"Owner","picture":"","expiresAtEpochSec":9999999999},"spreadsheet":{"id":"sheet_1","name":"FINORA DB","sheetsCount":8}}}""")
        )
        // 3. POST getAccounts
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"success":true,"message":"OK","data":{"accounts":[]}}""")
        )

        val result = repository.testConnection()

        assertTrue(result.isReachable)
        assertTrue(result.isAuthenticated)
        assertTrue(result.spreadsheetConnected)
        assertEquals(8, result.sheetsCount)
        assertEquals("FINORA DB", result.spreadsheetName)
    }

    @Test
    fun `testConnection clears session when backend returns TOKEN_EXPIRED`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"success":true,"message":"OK","data":{"app":"FINORA","apiVersion":"1.0.0","timestamp":"2026-12-14T10:00:00Z"}}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"success":false,"message":"Sesi berakhir","error":"Token kedaluwarsa","errorCode":"TOKEN_EXPIRED"}""")
        )

        val result = repository.testConnection()

        assertTrue(result.isReachable)
        assertFalse(result.isAuthenticated)
        assertFalse(result.spreadsheetConnected)
        coVerify(exactly = 1) { authRepository.handleTokenExpired() }
    }
}
