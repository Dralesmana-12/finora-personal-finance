package com.finora.app.domain.repository

import com.finora.app.domain.model.Account
import com.finora.app.domain.model.BudgetSummaryItem
import com.finora.app.domain.model.Category
import com.finora.app.domain.model.DateFilter
import com.finora.app.domain.model.FinancialReport
import com.finora.app.domain.model.SavingsGoal
import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionFilter
import com.finora.app.domain.model.TransactionsPage

interface FinanceRepository {
    suspend fun getAccounts(includeInactive: Boolean = false): Result<List<Account>>
    suspend fun createAccount(name: String, type: String, initialBalance: Long): Result<Account>
    suspend fun updateAccount(accountId: String, name: String?, type: String?, isActive: Boolean?): Result<Account>
    suspend fun deleteAccount(accountId: String): Result<String>

    suspend fun getCategories(type: String? = null, includeInactive: Boolean = false): Result<List<Category>>
    suspend fun createCategory(name: String, type: String, colorHex: String, icon: String): Result<Category>
    suspend fun updateCategory(
        categoryId: String,
        name: String?,
        colorHex: String?,
        icon: String?,
        isActive: Boolean? = null
    ): Result<Category>
    suspend fun deleteCategory(categoryId: String): Result<String>

    suspend fun getTransactions(page: Int = 1, pageSize: Int = 25): Result<List<Transaction>>
    suspend fun getTransactionsFiltered(
        page: Int = 1,
        pageSize: Int = 25,
        filter: TransactionFilter = TransactionFilter()
    ): Result<TransactionsPage>
    suspend fun getTransactionDetail(transactionId: String): Result<Transaction>
    suspend fun createTransaction(
        date: String,
        type: String,
        categoryId: String,
        accountId: String,
        amount: Long,
        description: String,
        idempotencyKey: String? = null
    ): Result<Transaction>
    suspend fun updateTransaction(
        transactionId: String,
        date: String,
        type: String,
        categoryId: String,
        accountId: String,
        amount: Long,
        description: String
    ): Result<Transaction>
    suspend fun deleteTransaction(transactionId: String): Result<String>
    suspend fun syncPendingTransactions(): Result<Int>

    suspend fun transferFunds(
        fromAccountId: String,
        toAccountId: String,
        amount: Long,
        date: String,
        description: String,
        idempotencyKey: String? = null
    ): Result<String>
    suspend fun reconcilePendingTransfers(): Result<Int>

    suspend fun getBudgets(month: Int, year: Int): Result<List<BudgetSummaryItem>>
    suspend fun createBudget(categoryId: String, amount: Long, month: Int, year: Int): Result<Unit>
    suspend fun updateBudget(budgetId: String, amount: Long): Result<Unit>
    suspend fun deleteBudget(budgetId: String): Result<String>

    suspend fun getSavingsGoals(): Result<List<SavingsGoal>>
    suspend fun createSavingsGoal(name: String, targetAmount: Long, initialAmount: Long, targetDate: String, description: String): Result<SavingsGoal>
    suspend fun updateSavingsGoal(
        goalId: String,
        name: String?,
        targetAmount: Long?,
        targetDate: String?,
        description: String?,
        status: String? = null
    ): Result<SavingsGoal>
    suspend fun contributeSavingsGoal(goalId: String, operation: String, amount: Long, description: String): Result<SavingsGoal>
    suspend fun deleteSavingsGoal(goalId: String): Result<String>

    suspend fun getFinancialReports(
        period: DateFilter,
        customStartDate: String? = null,
        customEndDate: String? = null
    ): Result<FinancialReport>

    suspend fun clearLocalCache()
}
