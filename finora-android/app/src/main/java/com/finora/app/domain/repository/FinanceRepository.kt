package com.finora.app.domain.repository

import com.finora.app.domain.model.Account
import com.finora.app.domain.model.BudgetSummaryItem
import com.finora.app.domain.model.Category
import com.finora.app.domain.model.SavingsGoal
import com.finora.app.domain.model.Transaction

interface FinanceRepository {
    suspend fun getAccounts(includeInactive: Boolean = false): Result<List<Account>>
    suspend fun createAccount(name: String, type: String, initialBalance: Long): Result<Account>
    suspend fun updateAccount(accountId: String, name: String?, type: String?, isActive: Boolean?): Result<Account>
    suspend fun deleteAccount(accountId: String): Result<String>

    suspend fun getCategories(type: String? = null): Result<List<Category>>
    suspend fun createCategory(name: String, type: String, colorHex: String, icon: String): Result<Category>
    suspend fun deleteCategory(categoryId: String): Result<String>

    suspend fun getTransactions(page: Int = 1, pageSize: Int = 25): Result<List<Transaction>>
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

    suspend fun transferFunds(
        fromAccountId: String,
        toAccountId: String,
        amount: Long,
        date: String,
        description: String,
        idempotencyKey: String? = null
    ): Result<String>

    suspend fun getBudgets(month: Int, year: Int): Result<List<BudgetSummaryItem>>
    suspend fun createBudget(categoryId: String, amount: Long, month: Int, year: Int): Result<Unit>
    suspend fun deleteBudget(budgetId: String): Result<String>

    suspend fun getSavingsGoals(): Result<List<SavingsGoal>>
    suspend fun createSavingsGoal(name: String, targetAmount: Long, initialAmount: Long, targetDate: String, description: String): Result<SavingsGoal>
    suspend fun contributeSavingsGoal(goalId: String, operation: String, amount: Long, description: String): Result<SavingsGoal>
}
