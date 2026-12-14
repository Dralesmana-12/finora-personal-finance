package com.finora.app.data.repository

import com.finora.app.data.local.dao.AccountDao
import com.finora.app.data.local.dao.TransactionDao
import com.finora.app.data.local.entities.AccountEntity
import com.finora.app.data.local.entities.TransactionEntity
import com.finora.app.data.local.preferences.UserPreferencesDataStore
import com.finora.app.data.remote.api.FinoraApiService
import com.finora.app.data.remote.dto.ApiRequest
import com.finora.app.domain.model.Account
import com.finora.app.domain.model.BudgetAlertStatus
import com.finora.app.domain.model.BudgetSummaryItem
import com.finora.app.domain.model.CategoryDistributionItem
import com.finora.app.domain.model.ConnectionTestResult
import com.finora.app.domain.model.DashboardSummary
import com.finora.app.domain.model.DateFilter
import com.finora.app.domain.model.SavingsGoal
import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionType
import com.finora.app.domain.repository.AuthRepository
import com.finora.app.domain.repository.DashboardRepository
import com.finora.app.utils.NetworkMonitor
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DashboardRepositoryImpl @Inject constructor(
    private val apiService: FinoraApiService,
    private val preferences: UserPreferencesDataStore,
    private val accountDao: AccountDao,
    private val transactionDao: TransactionDao,
    private val authRepository: AuthRepository,
    private val networkMonitor: NetworkMonitor
) : DashboardRepository {

    override suspend fun getDashboard(
        period: DateFilter,
        customStartDate: String?,
        customEndDate: String?
    ): Result<DashboardSummary> {
        val gasUrl = preferences.getGasWebAppUrl()
        val idToken = authRepository.getActiveIdToken()

        if (!networkMonitor.isCurrentlyOnline() || gasUrl.isBlank() || idToken.isBlank()) {
            return loadFromCache(period)
        }

        return runCatching {
            val payload = buildJsonObject {
                put("period", JsonPrimitive(period.apiValue))
                if (!customStartDate.isNullOrBlank()) put("startDate", JsonPrimitive(customStartDate))
                if (!customEndDate.isNullOrBlank()) put("endDate", JsonPrimitive(customEndDate))
            }

            val response = apiService.getDashboard(
                fullUrl = gasUrl,
                request = ApiRequest(
                    action = "getDashboard",
                    idToken = idToken,
                    payload = payload
                )
            )

            if (!response.success || response.data == null) {
                if (response.errorCode == "TOKEN_EXPIRED" || response.errorCode == "UNAUTHORIZED") {
                    authRepository.handleTokenExpired()
                }
                error(response.error ?: response.message.ifBlank { "Gagal memuat dashboard" })
            }

            val dto = response.data
            val accounts = dto.accounts.map {
                Account(
                    id = it.accountId,
                    name = it.accountName,
                    type = it.accountType,
                    initialBalance = it.initialBalance,
                    currentBalance = it.currentBalance,
                    isActive = it.isActive
                )
            }
            val recentTxs = dto.recentTransactions.map {
                Transaction(
                    id = it.transactionId,
                    date = it.transactionDate,
                    type = TransactionType.fromApi(it.transactionType),
                    categoryId = it.categoryId,
                    accountId = it.accountId,
                    amount = it.amount,
                    description = it.description,
                    referenceId = it.referenceId,
                    status = it.status
                )
            }

            // Simpan cache lokal (Room bukan sumber kebenaran, hanya cache offline)
            accountDao.clearAll()
            accountDao.upsertAll(
                accounts.map {
                    AccountEntity(
                        accountId = it.id,
                        accountName = it.name,
                        accountType = it.type,
                        initialBalance = it.initialBalance,
                        currentBalance = it.currentBalance,
                        isActive = it.isActive
                    )
                }
            )
            transactionDao.upsertAll(
                recentTxs.map {
                    TransactionEntity(
                        transactionId = it.id,
                        transactionDate = it.date,
                        transactionType = it.type.apiValue,
                        categoryId = it.categoryId,
                        accountId = it.accountId,
                        amount = it.amount,
                        description = it.description,
                        referenceId = it.referenceId,
                        status = it.status
                    )
                }
            )
            preferences.updateLastSync(System.currentTimeMillis())

            DashboardSummary(
                period = period,
                startDate = dto.dateRange.start,
                endDate = dto.dateRange.end,
                totalBalance = dto.totalBalance,
                totalIncome = dto.totalIncome,
                totalExpense = dto.totalExpense,
                cashFlow = dto.cashFlow,
                accounts = accounts,
                categoryDistribution = dto.categoryDistribution.map {
                    CategoryDistributionItem(
                        categoryId = it.categoryId,
                        categoryName = it.categoryName,
                        colorHex = it.color,
                        amount = it.amount,
                        percentage = it.percentage
                    )
                },
                budgetSummary = dto.budgetSummary.map {
                    BudgetSummaryItem(
                        budgetId = it.budgetId,
                        categoryId = it.categoryId,
                        categoryName = it.categoryName,
                        categoryColorHex = it.categoryColor,
                        budgetAmount = it.budgetAmount,
                        spentAmount = it.spentAmount,
                        remainingAmount = it.remainingAmount,
                        usagePercentage = it.usagePercentage,
                        alertStatus = when (it.alertStatus) {
                            "EXCEEDED" -> BudgetAlertStatus.EXCEEDED
                            "WARNING" -> BudgetAlertStatus.WARNING
                            else -> BudgetAlertStatus.NORMAL
                        }
                    )
                },
                recentTransactions = recentTxs,
                savingsGoals = dto.savingsGoals.map {
                    SavingsGoal(
                        id = it.goalId,
                        name = it.goalName,
                        targetAmount = it.targetAmount,
                        currentAmount = it.currentAmount,
                        progressPercentage = it.progressPercentage,
                        targetDate = it.targetDate,
                        description = it.description,
                        status = it.status
                    )
                },
                isFromCache = false
            )
        }.recoverCatching { remoteErr ->
            loadFromCache(period).getOrElse { throw remoteErr }
        }
    }

    private suspend fun loadFromCache(period: DateFilter): Result<DashboardSummary> {
        val cachedAccounts = accountDao.getActiveAccounts().map {
            Account(
                id = it.accountId,
                name = it.accountName,
                type = it.accountType,
                initialBalance = it.initialBalance,
                currentBalance = it.currentBalance,
                isActive = it.isActive
            )
        }
        val cachedTransactions = transactionDao.getRecentTransactions(10).map {
            Transaction(
                id = it.transactionId,
                date = it.transactionDate,
                type = TransactionType.fromApi(it.transactionType),
                categoryId = it.categoryId,
                accountId = it.accountId,
                amount = it.amount,
                description = it.description,
                referenceId = it.referenceId,
                status = it.status
            )
        }

        return Result.success(
            DashboardSummary(
                period = period,
                startDate = "",
                endDate = "",
                totalBalance = cachedAccounts.sumOf { it.currentBalance },
                totalIncome = cachedTransactions
                    .filter { it.type == TransactionType.INCOME && it.status == "posted" }
                    .sumOf { it.amount },
                totalExpense = cachedTransactions
                    .filter { it.type == TransactionType.EXPENSE && it.status == "posted" }
                    .sumOf { it.amount },
                cashFlow = 0L,
                accounts = cachedAccounts,
                categoryDistribution = emptyList(),
                budgetSummary = emptyList(),
                recentTransactions = cachedTransactions,
                savingsGoals = emptyList(),
                isFromCache = true
            )
        )
    }

    override suspend fun testConnection(): ConnectionTestResult {
        val gasUrl = preferences.getGasWebAppUrl()
        if (gasUrl.isBlank()) {
            return ConnectionTestResult(
                isReachable = false,
                isAuthenticated = false,
                spreadsheetConnected = false,
                message = "URL Web App Google Apps Script belum diisi"
            )
        }
        if (!networkMonitor.isCurrentlyOnline()) {
            return ConnectionTestResult(
                isReachable = false,
                isAuthenticated = false,
                spreadsheetConnected = false,
                message = "Perangkat sedang offline"
            )
        }

        val startMs = System.currentTimeMillis()
        return try {
            val healthResp = apiService.checkHealth(fullUrl = gasUrl)
            if (!healthResp.success) {
                return ConnectionTestResult(
                    isReachable = false,
                    isAuthenticated = false,
                    spreadsheetConnected = false,
                    message = healthResp.error ?: healthResp.message,
                    latencyMs = System.currentTimeMillis() - startMs
                )
            }

            val idToken = authRepository.getActiveIdToken()
            if (idToken.isBlank()) {
                return ConnectionTestResult(
                    isReachable = true,
                    isAuthenticated = false,
                    spreadsheetConnected = false,
                    apiVersion = healthResp.data?.apiVersion.orEmpty(),
                    message = "Backend terhubung, silakan Sign-In Google untuk menguji autentikasi & Spreadsheet",
                    latencyMs = System.currentTimeMillis() - startMs
                )
            }

            val authResp = apiService.verifyAuth(
                fullUrl = gasUrl,
                request = ApiRequest(action = "verifyAuth", idToken = idToken)
            )
            if (!authResp.success || authResp.data == null) {
                if (authResp.errorCode == "TOKEN_EXPIRED" || authResp.errorCode == "UNAUTHORIZED") {
                    authRepository.handleTokenExpired()
                }
                return ConnectionTestResult(
                    isReachable = true,
                    isAuthenticated = false,
                    spreadsheetConnected = false,
                    apiVersion = healthResp.data?.apiVersion.orEmpty(),
                    message = authResp.error ?: authResp.message,
                    latencyMs = System.currentTimeMillis() - startMs
                )
            }

            // Uji baca sheet Accounts setelah autentikasi berhasil
            val accountsResp = apiService.getAccounts(
                fullUrl = gasUrl,
                request = ApiRequest(action = "getAccounts", idToken = idToken)
            )
            val latency = System.currentTimeMillis() - startMs
            val sheetsOk = authResp.data.spreadsheet != null && accountsResp.success
            ConnectionTestResult(
                isReachable = true,
                isAuthenticated = authResp.data.authenticated,
                spreadsheetConnected = sheetsOk,
                apiVersion = authResp.data.apiVersion,
                spreadsheetName = authResp.data.spreadsheet?.name.orEmpty(),
                sheetsCount = authResp.data.spreadsheet?.sheetsCount ?: 0,
                message = if (sheetsOk) {
                    "Koneksi Android <-> Apps Script <-> Google Sheets berhasil (${accountsResp.data?.accounts?.size ?: 0} akun)"
                } else {
                    accountsResp.error ?: "Autentikasi berhasil, tetapi sheet belum diinisialisasi"
                },
                latencyMs = latency
            )
        } catch (e: Exception) {
            val friendlyMsg = when {
                e.message?.contains("Expected start of the object", ignoreCase = true) == true ||
                    e.message?.contains("Unexpected JSON", ignoreCase = true) == true ->
                    "Respons server bukan JSON. Pastikan URL Web App berakhiran '/exec' dan deployment diatur 'Who has access: Anyone'."
                else -> e.localizedMessage ?: "Gagal menghubungi Google Apps Script"
            }
            ConnectionTestResult(
                isReachable = false,
                isAuthenticated = false,
                spreadsheetConnected = false,
                message = friendlyMsg,
                latencyMs = System.currentTimeMillis() - startMs
            )
        }
    }

    override suspend fun initializeRemoteDatabase(): Result<String> {
        val gasUrl = preferences.getGasWebAppUrl()
        val idToken = authRepository.getActiveIdToken()
        return runCatching {
            require(gasUrl.isNotBlank()) { "URL Web App Apps Script belum diisi" }
            require(idToken.isNotBlank()) { "Silakan masuk dengan akun Google terlebih dahulu" }
            val resp = apiService.initDatabase(
                fullUrl = gasUrl,
                request = ApiRequest(action = "initDatabase", idToken = idToken)
            )
            if (!resp.success) {
                if (resp.errorCode == "TOKEN_EXPIRED" || resp.errorCode == "UNAUTHORIZED") {
                    authRepository.handleTokenExpired()
                }
                error(resp.error ?: resp.message)
            }
            resp.message
        }.recoverCatching { err ->
            val msg = err.message.orEmpty()
            if (msg.contains("Expected start of the object", ignoreCase = true)) {
                throw IllegalStateException(
                    "Respons server bukan JSON. Pastikan URL Web App berakhiran '/exec' dan deployment diatur 'Anyone'."
                )
            }
            throw err
        }
    }
}
