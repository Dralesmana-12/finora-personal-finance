package com.finora.app.data.repository

import com.finora.app.data.local.dao.AccountDao
import com.finora.app.data.local.dao.CategoryDao
import com.finora.app.data.local.dao.PendingOperationDao
import com.finora.app.data.local.dao.TransactionDao
import com.finora.app.data.local.entities.AccountEntity
import com.finora.app.data.local.entities.CategoryEntity
import com.finora.app.data.local.entities.PendingOperationEntity
import com.finora.app.data.local.entities.TransactionEntity
import com.finora.app.data.remote.api.FinoraRemoteDataSource
import com.finora.app.data.remote.dto.AccountDto
import com.finora.app.data.remote.dto.CategoryDto
import com.finora.app.data.remote.dto.SavingsGoalDto
import com.finora.app.data.remote.dto.TransactionDto
import com.finora.app.domain.model.Account
import com.finora.app.domain.model.BudgetAlertStatus
import com.finora.app.domain.model.BudgetSummaryItem
import com.finora.app.domain.model.Category
import com.finora.app.domain.model.CategoryDistributionItem
import com.finora.app.domain.model.DateFilter
import com.finora.app.domain.model.FinancialInsights
import com.finora.app.domain.model.FinancialReport
import com.finora.app.domain.model.LargestExpense
import com.finora.app.domain.model.SavingsGoal
import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionFilter
import com.finora.app.domain.model.TransactionType
import com.finora.app.domain.model.TransactionsPage
import com.finora.app.domain.repository.FinanceRepository
import com.finora.app.utils.NetworkMonitor
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FinanceRepositoryImpl @Inject constructor(
    private val remote: FinoraRemoteDataSource,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao,
    private val pendingOperationDao: PendingOperationDao,
    private val networkMonitor: NetworkMonitor,
    private val json: Json
) : FinanceRepository {

    override suspend fun getAccounts(includeInactive: Boolean): Result<List<Account>> {
        if (!networkMonitor.isCurrentlyOnline()) {
            return loadCachedAccounts(includeInactive)
        }
        val payload = buildJsonObject { put("includeInactive", JsonPrimitive(includeInactive)) }
        return remote.executeAuthenticated("getAccounts", payload) { url, req ->
            remote.apiService.getAccounts(url, req)
        }.map { data ->
            val accounts = data.accounts.map { it.toDomain() }
            if (!includeInactive) {
                accountDao.clearAll()
                accountDao.upsertAll(accounts.map { it.toEntity() })
            } else {
                accountDao.upsertAll(accounts.map { it.toEntity() })
            }
            accounts
        }.recoverCatching { err ->
            val cached = loadCachedAccounts(includeInactive).getOrNull()
            if (!cached.isNullOrEmpty()) cached else throw err
        }
    }

    override suspend fun createAccount(name: String, type: String, initialBalance: Long): Result<Account> {
        val payload = buildJsonObject {
            put("account_name", JsonPrimitive(name))
            put("account_type", JsonPrimitive(type))
            put("initial_balance", JsonPrimitive(initialBalance))
        }
        return remote.executeAuthenticated("createAccount", payload) { url, req ->
            remote.apiService.mutateAccount(url, req)
        }.map {
            val acc = it.account.toDomain()
            accountDao.upsertAll(listOf(acc.toEntity()))
            acc
        }
    }

    override suspend fun updateAccount(
        accountId: String,
        name: String?,
        type: String?,
        isActive: Boolean?
    ): Result<Account> {
        val payload = buildJsonObject {
            put("account_id", JsonPrimitive(accountId))
            name?.let { put("account_name", JsonPrimitive(it)) }
            type?.let { put("account_type", JsonPrimitive(it)) }
            isActive?.let { put("is_active", JsonPrimitive(it)) }
        }
        return remote.executeAuthenticated("updateAccount", payload) { url, req ->
            remote.apiService.mutateAccount(url, req)
        }.map {
            val acc = it.account.toDomain()
            accountDao.upsertAll(listOf(acc.toEntity()))
            acc
        }
    }

    override suspend fun deleteAccount(accountId: String): Result<String> {
        val payload = buildJsonObject { put("account_id", JsonPrimitive(accountId)) }
        return remote.executeAuthenticated("deleteAccount", payload) { url, req ->
            remote.apiService.deleteAccount(url, req)
        }.map { it.deletedAccountId }
    }

    override suspend fun getCategories(type: String?, includeInactive: Boolean): Result<List<Category>> {
        if (!networkMonitor.isCurrentlyOnline()) {
            return loadCachedCategories(type)
        }
        val payload = buildJsonObject {
            type?.let { put("category_type", JsonPrimitive(it)) }
            put("includeInactive", JsonPrimitive(includeInactive))
        }
        return remote.executeAuthenticated("getCategories", payload) { url, req ->
            remote.apiService.getCategories(url, req)
        }.map { data ->
            val categories = data.categories.map { it.toDomain() }
            if (type == null && !includeInactive) {
                categoryDao.clearAll()
                categoryDao.upsertAll(categories.map { it.toEntity() })
            } else {
                categoryDao.upsertAll(categories.map { it.toEntity() })
            }
            categories
        }.recoverCatching { err ->
            val cached = loadCachedCategories(type).getOrNull()
            if (!cached.isNullOrEmpty()) cached else throw err
        }
    }

    override suspend fun createCategory(name: String, type: String, colorHex: String, icon: String): Result<Category> {
        val payload = buildJsonObject {
            put("category_name", JsonPrimitive(name))
            put("category_type", JsonPrimitive(type))
            put("color", JsonPrimitive(colorHex))
            put("icon", JsonPrimitive(icon))
        }
        return remote.executeAuthenticated("createCategory", payload) { url, req ->
            remote.apiService.mutateCategory(url, req)
        }.map {
            val cat = it.category.toDomain()
            categoryDao.upsertAll(listOf(cat.toEntity()))
            cat
        }
    }

    override suspend fun updateCategory(
        categoryId: String,
        name: String?,
        colorHex: String?,
        icon: String?,
        isActive: Boolean?
    ): Result<Category> {
        val payload = buildJsonObject {
            put("category_id", JsonPrimitive(categoryId))
            name?.let { put("category_name", JsonPrimitive(it)) }
            colorHex?.let { put("color", JsonPrimitive(it)) }
            icon?.let { put("icon", JsonPrimitive(it)) }
            isActive?.let { put("is_active", JsonPrimitive(it)) }
        }
        return remote.executeAuthenticated("updateCategory", payload) { url, req ->
            remote.apiService.mutateCategory(url, req)
        }.map {
            val cat = it.category.toDomain()
            categoryDao.upsertAll(listOf(cat.toEntity()))
            cat
        }
    }

    override suspend fun deleteCategory(categoryId: String): Result<String> {
        val payload = buildJsonObject { put("category_id", JsonPrimitive(categoryId)) }
        return remote.executeAuthenticated("deleteCategory", payload) { url, req ->
            remote.apiService.deleteCategory(url, req)
        }.map { it.deletedCategoryId }
    }

    override suspend fun getTransactions(page: Int, pageSize: Int): Result<List<Transaction>> {
        return getTransactionsFiltered(page = page, pageSize = pageSize).map { it.transactions }
    }

    override suspend fun getTransactionsFiltered(
        page: Int,
        pageSize: Int,
        filter: TransactionFilter
    ): Result<TransactionsPage> {
        if (!networkMonitor.isCurrentlyOnline()) {
            return loadCachedTransactions(filter, page, pageSize)
        }
        val payload = buildJsonObject {
            put("page", JsonPrimitive(page))
            put("pageSize", JsonPrimitive(pageSize))
            filter.startDate?.takeIf { it.isNotBlank() }?.let { put("startDate", JsonPrimitive(it)) }
            filter.endDate?.takeIf { it.isNotBlank() }?.let { put("endDate", JsonPrimitive(it)) }
            filter.categoryId?.takeIf { it.isNotBlank() }?.let { put("categoryId", JsonPrimitive(it)) }
            filter.accountId?.takeIf { it.isNotBlank() }?.let { put("accountId", JsonPrimitive(it)) }
            filter.transactionType?.takeIf { it.isNotBlank() }?.let { put("transactionType", JsonPrimitive(it)) }
            if (filter.query.isNotBlank()) put("query", JsonPrimitive(filter.query.trim()))
        }
        return remote.executeAuthenticated("getTransactions", payload) { url, req ->
            remote.apiService.getTransactions(url, req)
        }.map { data ->
            val txs = data.transactions.map { it.toDomain() }
            if (txs.isNotEmpty()) {
                transactionDao.upsertAll(txs.map { it.toEntity() })
            }
            TransactionsPage(
                transactions = txs,
                page = data.pagination.page,
                pageSize = data.pagination.pageSize,
                totalItems = data.pagination.totalItems,
                totalPages = data.pagination.totalPages,
                isFromCache = false
            )
        }.recoverCatching { err ->
            val cached = loadCachedTransactions(filter, page, pageSize).getOrNull()
            if (cached != null && cached.transactions.isNotEmpty()) cached else throw err
        }
    }

    override suspend fun getTransactionDetail(transactionId: String): Result<Transaction> {
        if (!networkMonitor.isCurrentlyOnline()) {
            val cached = transactionDao.getById(transactionId)?.toDomain()
            return if (cached != null) {
                Result.success(cached)
            } else {
                Result.failure(IllegalStateException("Detail transaksi belum tersedia saat offline"))
            }
        }
        val payload = buildJsonObject {
            put("transaction_id", JsonPrimitive(transactionId))
        }
        return remote.executeAuthenticated("getTransactionDetail", payload) { url, req ->
            remote.apiService.mutateTransaction(url, req)
        }.map {
            val t = requireNotNull(it.transaction) { "Detail transaksi tidak ditemukan" }
            val domain = t.toDomain()
            transactionDao.upsertAll(listOf(domain.toEntity()))
            domain
        }.recoverCatching { err ->
            transactionDao.getById(transactionId)?.toDomain() ?: throw err
        }
    }

    override suspend fun createTransaction(
        date: String,
        type: String,
        categoryId: String,
        accountId: String,
        amount: Long,
        description: String,
        idempotencyKey: String?
    ): Result<Transaction> {
        val opKey = idempotencyKey ?: remote.newIdempotencyKey()
        val payload = buildJsonObject {
            put("transaction_date", JsonPrimitive(date))
            put("transaction_type", JsonPrimitive(type))
            put("category_id", JsonPrimitive(categoryId))
            put("account_id", JsonPrimitive(accountId))
            put("amount", JsonPrimitive(amount))
            put("description", JsonPrimitive(description))
        }

        if (!networkMonitor.isCurrentlyOnline()) {
            val localId = "offline_${UUID.randomUUID()}"
            val pendingEntity = PendingOperationEntity(
                operationId = localId,
                idempotencyKey = opKey,
                actionType = "createTransaction",
                payloadJson = payload.toString(),
                status = "pending",
                createdAtIso = Instant.now().toString()
            )
            val tx = Transaction(
                id = localId,
                date = date,
                type = TransactionType.fromApi(type),
                categoryId = categoryId,
                accountId = accountId,
                amount = amount,
                description = description,
                referenceId = "",
                status = "pending"
            )
            pendingOperationDao.enqueue(pendingEntity)
            transactionDao.upsertAll(listOf(tx.toEntity()))
            return Result.success(tx)
        }

        return remote.executeAuthenticated(
            action = "createTransaction",
            payload = payload,
            idempotencyKey = opKey
        ) { url, req ->
            remote.apiService.mutateTransaction(url, req)
        }.map {
            val t = requireNotNull(it.transaction) { "Transaksi tidak dikembalikan oleh server" }
            val domain = t.toDomain()
            transactionDao.upsertAll(listOf(domain.toEntity()))
            domain
        }
    }

    override suspend fun updateTransaction(
        transactionId: String,
        date: String,
        type: String,
        categoryId: String,
        accountId: String,
        amount: Long,
        description: String
    ): Result<Transaction> {
        val payload = buildJsonObject {
            put("transaction_id", JsonPrimitive(transactionId))
            put("transaction_date", JsonPrimitive(date))
            put("transaction_type", JsonPrimitive(type))
            put("category_id", JsonPrimitive(categoryId))
            put("account_id", JsonPrimitive(accountId))
            put("amount", JsonPrimitive(amount))
            put("description", JsonPrimitive(description))
        }
        return remote.executeAuthenticated("updateTransaction", payload) { url, req ->
            remote.apiService.mutateTransaction(url, req)
        }.map {
            val t = requireNotNull(it.transaction) { "Transaksi tidak dikembalikan oleh server" }
            val domain = t.toDomain()
            transactionDao.upsertAll(listOf(domain.toEntity()))
            domain
        }
    }

    override suspend fun deleteTransaction(transactionId: String): Result<String> {
        if (transactionId.startsWith("offline_")) {
            pendingOperationDao.deleteById(transactionId)
            transactionDao.deleteById(transactionId)
            return Result.success(transactionId)
        }
        val payload = buildJsonObject { put("transaction_id", JsonPrimitive(transactionId)) }
        return remote.executeAuthenticated("deleteTransaction", payload) { url, req ->
            remote.apiService.deleteTransaction(url, req)
        }.map {
            transactionDao.deleteById(transactionId)
            it.deletedTransactionId
        }
    }

    override suspend fun syncPendingTransactions(): Result<Int> {
        if (!networkMonitor.isCurrentlyOnline()) {
            return Result.success(0)
        }
        val pending = pendingOperationDao.getPendingOperations()
        if (pending.isEmpty()) {
            return Result.success(0)
        }

        val operationsArray: JsonArray = buildJsonArray {
            pending.forEach { op ->
                val opPayload = runCatching {
                    json.decodeFromString(JsonObject.serializer(), op.payloadJson)
                }.getOrElse { JsonObject(emptyMap()) }
                add(
                    buildJsonObject {
                        put("idempotencyKey", JsonPrimitive(op.idempotencyKey))
                        put("payload", opPayload)
                    }
                )
            }
        }
        val payload = buildJsonObject {
            put("operations", operationsArray)
        }

        return remote.executeAuthenticated("syncOfflineTransactions", payload) { url, req ->
            remote.apiService.syncOfflineTransactions(url, req)
        }.map { data ->
            var syncedCount = 0
            data.results.forEach { res ->
                val matching = pending.firstOrNull { it.idempotencyKey == res.idempotencyKey }
                if (matching != null) {
                    if (res.success) {
                        pendingOperationDao.deleteById(matching.operationId)
                        transactionDao.deleteById(matching.operationId)
                        res.transaction?.toDomain()?.let { syncedTx ->
                            transactionDao.upsertAll(listOf(syncedTx.toEntity()))
                        }
                        syncedCount++
                    } else {
                        pendingOperationDao.updateFailure(
                            matching.operationId,
                            res.error ?: "Sinkronisasi gagal"
                        )
                    }
                }
            }
            syncedCount
        }
    }

    override suspend fun transferFunds(
        fromAccountId: String,
        toAccountId: String,
        amount: Long,
        date: String,
        description: String,
        idempotencyKey: String?
    ): Result<String> {
        val payload = buildJsonObject {
            put("from_account_id", JsonPrimitive(fromAccountId))
            put("to_account_id", JsonPrimitive(toAccountId))
            put("amount", JsonPrimitive(amount))
            put("transaction_date", JsonPrimitive(date))
            put("description", JsonPrimitive(description))
        }
        return remote.executeAuthenticated(
            action = "transferFunds",
            payload = payload,
            idempotencyKey = idempotencyKey ?: remote.newIdempotencyKey()
        ) { url, req ->
            remote.apiService.transferFunds(url, req)
        }.map {
            val transfer = requireNotNull(it.transfer)
            transactionDao.upsertAll(
                listOf(
                    transfer.outTransaction.toDomain().toEntity(),
                    transfer.inTransaction.toDomain().toEntity()
                )
            )
            transfer.referenceId
        }
    }

    override suspend fun reconcilePendingTransfers(): Result<Int> {
        return remote.executeAuthenticated("reconcilePendingTransfers") { url, req ->
            remote.apiService.reconcilePendingTransfers(url, req)
        }.map { it.reconciledEntries }
    }

    override suspend fun getBudgets(month: Int, year: Int): Result<List<BudgetSummaryItem>> {
        val payload = buildJsonObject {
            put("month", JsonPrimitive(month))
            put("year", JsonPrimitive(year))
        }
        return remote.executeAuthenticated("getBudgets", payload) { url, req ->
            remote.apiService.getBudgets(url, req)
        }.map { data ->
            data.budgets.map {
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
            }
        }
    }

    override suspend fun createBudget(categoryId: String, amount: Long, month: Int, year: Int): Result<Unit> {
        val payload = buildJsonObject {
            put("category_id", JsonPrimitive(categoryId))
            put("budget_amount", JsonPrimitive(amount))
            put("period_month", JsonPrimitive(month))
            put("period_year", JsonPrimitive(year))
        }
        return remote.executeAuthenticated("createBudget", payload) { url, req ->
            remote.apiService.mutateBudget(url, req)
        }.map { }
    }

    override suspend fun updateBudget(budgetId: String, amount: Long): Result<Unit> {
        val payload = buildJsonObject {
            put("budget_id", JsonPrimitive(budgetId))
            put("budget_amount", JsonPrimitive(amount))
        }
        return remote.executeAuthenticated("updateBudget", payload) { url, req ->
            remote.apiService.mutateBudget(url, req)
        }.map { }
    }

    override suspend fun deleteBudget(budgetId: String): Result<String> {
        val payload = buildJsonObject { put("budget_id", JsonPrimitive(budgetId)) }
        return remote.executeAuthenticated("deleteBudget", payload) { url, req ->
            remote.apiService.deleteBudget(url, req)
        }.map { it.deletedBudgetId }
    }

    override suspend fun getSavingsGoals(): Result<List<SavingsGoal>> {
        return remote.executeAuthenticated("getSavingsGoals") { url, req ->
            remote.apiService.getSavingsGoals(url, req)
        }.map { data ->
            data.savingsGoals.map { it.toDomain() }
        }
    }

    override suspend fun createSavingsGoal(
        name: String,
        targetAmount: Long,
        initialAmount: Long,
        targetDate: String,
        description: String
    ): Result<SavingsGoal> {
        val payload = buildJsonObject {
            put("goal_name", JsonPrimitive(name))
            put("target_amount", JsonPrimitive(targetAmount))
            put("current_amount", JsonPrimitive(initialAmount))
            put("target_date", JsonPrimitive(targetDate))
            put("description", JsonPrimitive(description))
        }
        return remote.executeAuthenticated("createSavingsGoal", payload) { url, req ->
            remote.apiService.mutateSavingsGoal(url, req)
        }.map {
            val g = requireNotNull(it.savingsGoal) { "Target tabungan tidak dikembalikan oleh server" }
            g.toDomain()
        }
    }

    override suspend fun updateSavingsGoal(
        goalId: String,
        name: String?,
        targetAmount: Long?,
        targetDate: String?,
        description: String?,
        status: String?
    ): Result<SavingsGoal> {
        val payload = buildJsonObject {
            put("goal_id", JsonPrimitive(goalId))
            name?.let { put("goal_name", JsonPrimitive(it)) }
            targetAmount?.let { put("target_amount", JsonPrimitive(it)) }
            targetDate?.let { put("target_date", JsonPrimitive(it)) }
            description?.let { put("description", JsonPrimitive(it)) }
            status?.let { put("status", JsonPrimitive(it)) }
        }
        return remote.executeAuthenticated("updateSavingsGoal", payload) { url, req ->
            remote.apiService.mutateSavingsGoal(url, req)
        }.map {
            val g = requireNotNull(it.savingsGoal) { "Target tabungan tidak dikembalikan oleh server" }
            g.toDomain()
        }
    }

    override suspend fun contributeSavingsGoal(
        goalId: String,
        operation: String,
        amount: Long,
        description: String
    ): Result<SavingsGoal> {
        val payload = buildJsonObject {
            put("goal_id", JsonPrimitive(goalId))
            put("operation", JsonPrimitive(operation))
            put("amount", JsonPrimitive(amount))
            put("description", JsonPrimitive(description))
        }
        return remote.executeAuthenticated(
            action = "contributeSavingsGoal",
            payload = payload,
            idempotencyKey = remote.newIdempotencyKey()
        ) { url, req ->
            remote.apiService.mutateSavingsGoal(url, req)
        }.map {
            val g = requireNotNull(it.savingsGoal) { "Target tabungan tidak dikembalikan oleh server" }
            g.toDomain()
        }
    }

    override suspend fun deleteSavingsGoal(goalId: String): Result<String> {
        val payload = buildJsonObject { put("goal_id", JsonPrimitive(goalId)) }
        return remote.executeAuthenticated("deleteSavingsGoal", payload) { url, req ->
            remote.apiService.deleteSavingsGoal(url, req)
        }.map { it.deletedGoalId }
    }

    override suspend fun getFinancialReports(
        period: DateFilter,
        customStartDate: String?,
        customEndDate: String?
    ): Result<FinancialReport> {
        val payload = buildJsonObject {
            put("period", JsonPrimitive(period.apiValue))
            if (!customStartDate.isNullOrBlank()) put("startDate", JsonPrimitive(customStartDate))
            if (!customEndDate.isNullOrBlank()) put("endDate", JsonPrimitive(customEndDate))
        }
        return remote.executeAuthenticated("getFinancialReports", payload) { url, req ->
            remote.apiService.getFinancialReports(url, req)
        }.map { dto ->
            FinancialReport(
                period = period,
                startDate = dto.dateRange.start,
                endDate = dto.dateRange.end,
                totalBalance = dto.totalBalance,
                totalIncome = dto.totalIncome,
                totalExpense = dto.totalExpense,
                cashFlow = dto.cashFlow,
                accounts = dto.accounts.map { it.toDomain() },
                expenseDistribution = dto.categoryDistribution.map {
                    CategoryDistributionItem(it.categoryId, it.categoryName, it.color, it.amount, it.percentage)
                },
                incomeDistribution = dto.incomeDistribution.map {
                    CategoryDistributionItem(it.categoryId, it.categoryName, it.color, it.amount, it.percentage)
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
                insights = FinancialInsights(
                    largestExpense = dto.insights.largestExpense?.let {
                        LargestExpense(it.transactionId, it.description, it.categoryName, it.amount, it.date)
                    },
                    averageDailyExpense = dto.insights.averageDailyExpense,
                    savingsRatePercentage = dto.insights.savingsRatePercentage,
                    cashFlowStatus = dto.insights.cashFlowStatus
                )
            )
        }
    }

    override suspend fun clearLocalCache() {
        accountDao.clearAll()
        categoryDao.clearAll()
        transactionDao.clearAll()
    }

    private suspend fun loadCachedAccounts(includeInactive: Boolean): Result<List<Account>> {
        val cached = accountDao.getActiveAccounts().map { it.toDomain() }
        return Result.success(if (includeInactive) cached else cached.filter { it.isActive })
    }

    private suspend fun loadCachedCategories(type: String?): Result<List<Category>> {
        val cached = categoryDao.getActiveCategories().map { it.toDomain() }
        val filtered = if (type.isNullOrBlank()) cached else cached.filter { it.type == type }
        return Result.success(filtered)
    }

    private suspend fun loadCachedTransactions(
        filter: TransactionFilter,
        page: Int,
        pageSize: Int
    ): Result<TransactionsPage> {
        val all = transactionDao.getAllTransactions()
            .map { it.toDomain() }
            .filter { tx ->
                if (tx.status.equals("void", ignoreCase = true)) return@filter false
                if (!filter.startDate.isNullOrBlank() && tx.date < filter.startDate) return@filter false
                if (!filter.endDate.isNullOrBlank() && tx.date > filter.endDate) return@filter false
                if (!filter.categoryId.isNullOrBlank() && tx.categoryId != filter.categoryId) return@filter false
                if (!filter.accountId.isNullOrBlank() && tx.accountId != filter.accountId) return@filter false
                if (!filter.transactionType.isNullOrBlank() && tx.type.apiValue != filter.transactionType) return@filter false
                if (filter.query.isNotBlank() && !tx.description.contains(filter.query, ignoreCase = true)) return@filter false
                true
            }
        val offset = ((page - 1).coerceAtLeast(0)) * pageSize
        val slice = if (offset >= all.size) emptyList() else all.subList(offset, minOf(offset + pageSize, all.size))
        val totalPages = if (all.isEmpty()) 0 else ((all.size + pageSize - 1) / pageSize)
        return Result.success(
            TransactionsPage(
                transactions = slice,
                page = page,
                pageSize = pageSize,
                totalItems = all.size,
                totalPages = totalPages,
                isFromCache = true
            )
        )
    }

    private fun AccountDto.toDomain() = Account(
        id = accountId,
        name = accountName,
        type = accountType,
        initialBalance = initialBalance,
        currentBalance = currentBalance,
        isActive = isActive
    )

    private fun Account.toEntity() = AccountEntity(
        accountId = id,
        accountName = name,
        accountType = type,
        initialBalance = initialBalance,
        currentBalance = currentBalance,
        isActive = isActive
    )

    private fun AccountEntity.toDomain() = Account(
        id = accountId,
        name = accountName,
        type = accountType,
        initialBalance = initialBalance,
        currentBalance = currentBalance,
        isActive = isActive
    )

    private fun CategoryDto.toDomain() = Category(
        id = categoryId,
        name = categoryName,
        type = categoryType,
        colorHex = color,
        icon = icon,
        isActive = isActive
    )

    private fun Category.toEntity() = CategoryEntity(
        categoryId = id,
        categoryName = name,
        categoryType = type,
        colorHex = colorHex,
        icon = icon,
        isActive = isActive
    )

    private fun CategoryEntity.toDomain() = Category(
        id = categoryId,
        name = categoryName,
        type = categoryType,
        colorHex = colorHex,
        icon = icon,
        isActive = isActive
    )

    private fun TransactionDto.toDomain() = Transaction(
        id = transactionId,
        date = transactionDate,
        type = TransactionType.fromApi(transactionType),
        categoryId = categoryId,
        accountId = accountId,
        amount = amount,
        description = description,
        referenceId = referenceId,
        status = status
    )

    private fun Transaction.toEntity() = TransactionEntity(
        transactionId = id,
        transactionDate = date,
        transactionType = type.apiValue,
        categoryId = categoryId,
        accountId = accountId,
        amount = amount,
        description = description,
        referenceId = referenceId,
        status = status
    )

    private fun TransactionEntity.toDomain() = Transaction(
        id = transactionId,
        date = transactionDate,
        type = TransactionType.fromApi(transactionType),
        categoryId = categoryId,
        accountId = accountId,
        amount = amount,
        description = description,
        referenceId = referenceId,
        status = status
    )

    private fun SavingsGoalDto.toDomain(): SavingsGoal {
        val pct = if (progressPercentage > 0.0 || currentAmount == 0L || targetAmount <= 0L) {
            progressPercentage
        } else {
            minOf(100.0, kotlin.math.round((currentAmount.toDouble() / targetAmount.toDouble()) * 10000.0) / 100.0)
        }
        return SavingsGoal(
            id = goalId,
            name = goalName,
            targetAmount = targetAmount,
            currentAmount = currentAmount,
            progressPercentage = pct,
            targetDate = targetDate,
            description = description,
            status = status
        )
    }
}
