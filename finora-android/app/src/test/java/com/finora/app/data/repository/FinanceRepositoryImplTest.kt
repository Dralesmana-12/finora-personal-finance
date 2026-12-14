package com.finora.app.data.repository

import com.finora.app.data.local.dao.AccountDao
import com.finora.app.data.local.dao.CategoryDao
import com.finora.app.data.local.dao.PendingOperationDao
import com.finora.app.data.local.dao.TransactionDao
import com.finora.app.data.local.entities.PendingOperationEntity
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.data.remote.api.FinoraApiService
import com.finora.app.data.remote.api.FinoraRemoteDataSource
import com.finora.app.domain.model.TransactionFilter
import com.finora.app.domain.model.TransactionType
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class FinanceRepositoryImplTest {

    private lateinit var server: MockWebServer
    private lateinit var accountDao: AccountDao
    private lateinit var categoryDao: CategoryDao
    private lateinit var transactionDao: TransactionDao
    private lateinit var pendingOperationDao: PendingOperationDao
    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var repository: FinanceRepositoryImpl

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()

        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true }
        val apiService = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient.Builder().followRedirects(true).build())
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(FinoraApiService::class.java)

        val preferences = mockk<UserPreferencesDataStore>(relaxed = true)
        val authRepository = mockk<AuthRepository>(relaxed = true)
        coEvery { preferences.getGasWebAppUrl() } returns server.url("/exec").toString()
        coEvery { authRepository.getActiveIdToken() } returns "mock_id_token"

        accountDao = mockk(relaxed = true)
        categoryDao = mockk(relaxed = true)
        transactionDao = mockk(relaxed = true)
        pendingOperationDao = mockk(relaxed = true)
        networkMonitor = mockk()
        every { networkMonitor.isCurrentlyOnline() } returns true

        val remote = FinoraRemoteDataSource(apiService, preferences, authRepository)
        repository = FinanceRepositoryImpl(
            remote = remote,
            accountDao = accountDao,
            categoryDao = categoryDao,
            transactionDao = transactionDao,
            pendingOperationDao = pendingOperationDao,
            networkMonitor = networkMonitor,
            json = json
        )
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun `getTransactionsFiltered sends filters and returns pagination metadata`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "success": true,
                      "message": "OK",
                      "data": {
                        "transactions": [
                          {
                            "transaction_id": "tx_1",
                            "transaction_date": "2026-12-15",
                            "transaction_type": "expense",
                            "category_id": "cat_food",
                            "account_id": "acc_bca",
                            "amount": 45000,
                            "description": "Makan siang",
                            "reference_id": "",
                            "status": "posted"
                          }
                        ],
                        "pagination": {
                          "page": 1,
                          "pageSize": 25,
                          "totalItems": 1,
                          "totalPages": 1
                        }
                      }
                    }
                    """.trimIndent()
                )
        )

        val res = repository.getTransactionsFiltered(
            page = 1,
            pageSize = 25,
            filter = TransactionFilter(query = "Makan", transactionType = "expense")
        )

        assertTrue(res.isSuccess)
        val page = res.getOrThrow()
        assertEquals(1, page.transactions.size)
        assertEquals(TransactionType.EXPENSE, page.transactions.first().type)
        assertEquals(45000L, page.transactions.first().amount)
        assertEquals(1, page.totalPages)

        val recordedBody = server.takeRequest().body.readUtf8()
        assertTrue(recordedBody.contains("\"query\":\"Makan\""))
        assertTrue(recordedBody.contains("\"transactionType\":\"expense\""))
    }

    @Test
    fun `createTransaction offline enqueues pending operation without network call`() = runTest {
        every { networkMonitor.isCurrentlyOnline() } returns false

        val res = repository.createTransaction(
            date = "2026-12-15",
            type = "expense",
            categoryId = "cat_food",
            accountId = "acc_cash",
            amount = 25000L,
            description = "Kopi",
            idempotencyKey = "idem_123"
        )

        assertTrue(res.isSuccess)
        val tx = res.getOrThrow()
        assertEquals("pending", tx.status)
        assertTrue(tx.id.startsWith("offline_"))
        coVerify(exactly = 1) { pendingOperationDao.enqueue(any()) }
        coVerify(exactly = 1) { transactionDao.upsertAll(any()) }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `syncPendingTransactions posts batch and clears synced pending operations`() = runTest {
        every { networkMonitor.isCurrentlyOnline() } returns true
        coEvery { pendingOperationDao.getPendingOperations() } returns listOf(
            PendingOperationEntity(
                operationId = "offline_1",
                idempotencyKey = "idem_1",
                actionType = "createTransaction",
                payloadJson = """{"transaction_date":"2026-12-15","transaction_type":"expense","category_id":"cat_food","account_id":"acc_cash","amount":25000,"description":"Kopi"}""",
                status = "pending",
                createdAtIso = "2026-12-15T01:00:00Z"
            )
        )

        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "success": true,
                      "message": "Synced",
                      "data": {
                        "results": [
                          {
                            "idempotencyKey": "idem_1",
                            "success": true,
                            "deduplicated": false,
                            "transaction": {
                              "transaction_id": "tx_server_1",
                              "transaction_date": "2026-12-15",
                              "transaction_type": "expense",
                              "category_id": "cat_food",
                              "account_id": "acc_cash",
                              "amount": 25000,
                              "description": "Kopi",
                              "reference_id": "",
                              "status": "posted"
                            }
                          }
                        ]
                      }
                    }
                    """.trimIndent()
                )
        )

        val res = repository.syncPendingTransactions()
        assertTrue(res.isSuccess)
        assertEquals(1, res.getOrThrow())
        coVerify(exactly = 1) { pendingOperationDao.deleteById("offline_1") }
        coVerify(exactly = 1) { transactionDao.deleteById("offline_1") }
        coVerify(exactly = 1) { transactionDao.upsertAll(any()) }
    }

    @Test
    fun `getFinancialReports parses income distribution and insights`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "success": true,
                      "message": "OK",
                      "data": {
                        "period": "THIS_MONTH",
                        "date_range": { "start": "2026-12-01", "end": "2026-12-31" },
                        "total_balance": 5000000,
                        "total_income": 8000000,
                        "total_expense": 3000000,
                        "cash_flow": 5000000,
                        "accounts": [],
                        "category_distribution": [
                          { "category_id": "cat_food", "category_name": "Makanan", "color": "#EA580C", "amount": 3000000, "percentage": 100.0 }
                        ],
                        "income_distribution": [
                          { "category_id": "cat_sal", "category_name": "Gaji", "color": "#16A34A", "amount": 8000000, "percentage": 100.0 }
                        ],
                        "budget_summary": [],
                        "insights": {
                          "largest_expense": {
                            "transaction_id": "tx_99",
                            "description": "Belanja Bulanan",
                            "category_name": "Makanan",
                            "amount": 1200000,
                            "date": "2026-12-05"
                          },
                          "average_daily_expense": 300000,
                          "savings_rate_percentage": 62.5,
                          "cash_flow_status": "POSITIVE"
                        }
                      }
                    }
                    """.trimIndent()
                )
        )

        val res = repository.getFinancialReports(com.finora.app.domain.model.DateFilter.THIS_MONTH)
        assertTrue(res.isSuccess)
        val report = res.getOrThrow()
        assertEquals(8_000_000L, report.totalIncome)
        assertEquals(1, report.incomeDistribution.size)
        assertEquals("Gaji", report.incomeDistribution.first().categoryName)
        assertEquals(62.5, report.insights.savingsRatePercentage, 0.01)
        assertEquals("tx_99", report.insights.largestExpense?.transactionId)
    }

    @Test
    fun `updateBudget sends budget_id and budget_amount`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "success": true,
                      "message": "Updated",
                      "data": {
                        "budget": {
                          "budget_id": "bdg_1",
                          "category_id": "cat_food",
                          "budget_amount": 1500000,
                          "period_month": 12,
                          "period_year": 2026
                        }
                      }
                    }
                    """.trimIndent()
                )
        )

        val res = repository.updateBudget("bdg_1", 1_500_000L)
        assertTrue(res.isSuccess)
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("\"action\":\"updateBudget\""))
        assertTrue(body.contains("\"budget_amount\":1500000"))
    }
}
