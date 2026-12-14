package com.finora.app.data.repository

import com.finora.app.data.remote.api.FinoraRemoteDataSource
import com.finora.app.domain.model.Account
import com.finora.app.domain.model.BudgetAlertStatus
import com.finora.app.domain.model.BudgetSummaryItem
import com.finora.app.domain.model.Category
import com.finora.app.domain.model.SavingsGoal
import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionType
import com.finora.app.domain.repository.FinanceRepository
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FinanceRepositoryImpl @Inject constructor(
    private val remote: FinoraRemoteDataSource
) : FinanceRepository {

    override suspend fun getAccounts(includeInactive: Boolean): Result<List<Account>> {
        val payload = buildJsonObject { put("includeInactive", JsonPrimitive(includeInactive)) }
        return remote.executeAuthenticated("getAccounts", payload) { url, req ->
            remote.apiService.getAccounts(url, req)
        }.map { data ->
            data.accounts.map {
                Account(it.accountId, it.accountName, it.accountType, it.initialBalance, it.currentBalance, it.isActive)
            }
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
            val a = it.account
            Account(a.accountId, a.accountName, a.accountType, a.initialBalance, a.currentBalance, a.isActive)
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
            val a = it.account
            Account(a.accountId, a.accountName, a.accountType, a.initialBalance, a.currentBalance, a.isActive)
        }
    }

    override suspend fun deleteAccount(accountId: String): Result<String> {
        val payload = buildJsonObject { put("account_id", JsonPrimitive(accountId)) }
        return remote.executeAuthenticated("deleteAccount", payload) { url, req ->
            remote.apiService.deleteAccount(url, req)
        }.map { it.deletedAccountId }
    }

    override suspend fun getCategories(type: String?): Result<List<Category>> {
        val payload = buildJsonObject {
            type?.let { put("category_type", JsonPrimitive(it)) }
        }
        return remote.executeAuthenticated("getCategories", payload) { url, req ->
            remote.apiService.getCategories(url, req)
        }.map { data ->
            data.categories.map {
                Category(it.categoryId, it.categoryName, it.categoryType, it.color, it.icon, it.isActive)
            }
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
            val c = it.category
            Category(c.categoryId, c.categoryName, c.categoryType, c.color, c.icon, c.isActive)
        }
    }

    override suspend fun deleteCategory(categoryId: String): Result<String> {
        val payload = buildJsonObject { put("category_id", JsonPrimitive(categoryId)) }
        return remote.executeAuthenticated("deleteCategory", payload) { url, req ->
            remote.apiService.deleteCategory(url, req)
        }.map { it.deletedCategoryId }
    }

    override suspend fun getTransactions(page: Int, pageSize: Int): Result<List<Transaction>> {
        val payload = buildJsonObject {
            put("page", JsonPrimitive(page))
            put("pageSize", JsonPrimitive(pageSize))
        }
        return remote.executeAuthenticated("getTransactions", payload) { url, req ->
            remote.apiService.getTransactions(url, req)
        }.map { data ->
            data.transactions.map {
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
        val payload = buildJsonObject {
            put("transaction_date", JsonPrimitive(date))
            put("transaction_type", JsonPrimitive(type))
            put("category_id", JsonPrimitive(categoryId))
            put("account_id", JsonPrimitive(accountId))
            put("amount", JsonPrimitive(amount))
            put("description", JsonPrimitive(description))
        }
        return remote.executeAuthenticated(
            action = "createTransaction",
            payload = payload,
            idempotencyKey = idempotencyKey ?: remote.newIdempotencyKey()
        ) { url, req ->
            remote.apiService.mutateTransaction(url, req)
        }.map {
            val t = requireNotNull(it.transaction) { "Transaksi tidak dikembalikan oleh server" }
            Transaction(t.transactionId, t.transactionDate, TransactionType.fromApi(t.transactionType), t.categoryId, t.accountId, t.amount, t.description, t.referenceId, t.status)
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
            Transaction(t.transactionId, t.transactionDate, TransactionType.fromApi(t.transactionType), t.categoryId, t.accountId, t.amount, t.description, t.referenceId, t.status)
        }
    }

    override suspend fun deleteTransaction(transactionId: String): Result<String> {
        val payload = buildJsonObject { put("transaction_id", JsonPrimitive(transactionId)) }
        return remote.executeAuthenticated("deleteTransaction", payload) { url, req ->
            remote.apiService.deleteTransaction(url, req)
        }.map { it.deletedTransactionId }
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
            requireNotNull(it.transfer).referenceId
        }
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
            data.savingsGoals.map {
                SavingsGoal(it.goalId, it.goalName, it.targetAmount, it.currentAmount, it.progressPercentage, it.targetDate, it.description, it.status)
            }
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
            SavingsGoal(g.goalId, g.goalName, g.targetAmount, g.currentAmount, g.progressPercentage, g.targetDate, g.description, g.status)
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
            SavingsGoal(g.goalId, g.goalName, g.targetAmount, g.currentAmount, g.progressPercentage, g.targetDate, g.description, g.status)
        }
    }
}
