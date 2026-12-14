package com.finora.app.domain.model

enum class DateFilter(val apiValue: String, val label: String) {
    TODAY("TODAY", "Hari Ini"),
    THIS_WEEK("THIS_WEEK", "Minggu Ini"),
    THIS_MONTH("THIS_MONTH", "Bulan Ini"),
    LAST_MONTH("LAST_MONTH", "Bulan Lalu"),
    THIS_YEAR("THIS_YEAR", "Tahun Ini"),
    CUSTOM("CUSTOM", "Kustom")
}

enum class TransactionType(val apiValue: String) {
    INCOME("income"),
    EXPENSE("expense"),
    TRANSFER_IN("transfer_in"),
    TRANSFER_OUT("transfer_out");

    companion object {
        fun fromApi(value: String): TransactionType =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: EXPENSE
    }
}

enum class BudgetAlertStatus {
    NORMAL, WARNING, EXCEEDED
}

data class FinoraUser(
    val email: String,
    val name: String,
    val pictureUrl: String = ""
)

data class Account(
    val id: String,
    val name: String,
    val type: String,
    val initialBalance: Long,
    val currentBalance: Long,
    val isActive: Boolean
)

data class Category(
    val id: String,
    val name: String,
    val type: String,
    val colorHex: String,
    val icon: String,
    val isActive: Boolean
)

data class Transaction(
    val id: String,
    val date: String,
    val type: TransactionType,
    val categoryId: String,
    val accountId: String,
    val amount: Long,
    val description: String,
    val referenceId: String,
    val status: String
)

data class CategoryDistributionItem(
    val categoryId: String,
    val categoryName: String,
    val colorHex: String,
    val amount: Long,
    val percentage: Double
)

data class BudgetSummaryItem(
    val budgetId: String,
    val categoryId: String,
    val categoryName: String,
    val categoryColorHex: String,
    val budgetAmount: Long,
    val spentAmount: Long,
    val remainingAmount: Long,
    val usagePercentage: Double,
    val alertStatus: BudgetAlertStatus
)

data class SavingsGoal(
    val id: String,
    val name: String,
    val targetAmount: Long,
    val currentAmount: Long,
    val progressPercentage: Double,
    val targetDate: String,
    val description: String,
    val status: String
)

data class DashboardSummary(
    val period: DateFilter,
    val startDate: String,
    val endDate: String,
    val totalBalance: Long,
    val totalIncome: Long,
    val totalExpense: Long,
    val cashFlow: Long,
    val accounts: List<Account>,
    val categoryDistribution: List<CategoryDistributionItem>,
    val budgetSummary: List<BudgetSummaryItem>,
    val recentTransactions: List<Transaction>,
    val savingsGoals: List<SavingsGoal>,
    val isFromCache: Boolean = false
)

data class ConnectionTestResult(
    val isReachable: Boolean,
    val isAuthenticated: Boolean,
    val spreadsheetConnected: Boolean,
    val apiVersion: String = "",
    val spreadsheetName: String = "",
    val sheetsCount: Int = 0,
    val message: String,
    val latencyMs: Long = 0L
)

data class TransactionsPage(
    val transactions: List<Transaction>,
    val page: Int,
    val pageSize: Int,
    val totalItems: Int,
    val totalPages: Int,
    val isFromCache: Boolean = false
)

data class TransactionFilter(
    val query: String = "",
    val transactionType: String? = null,
    val categoryId: String? = null,
    val accountId: String? = null,
    val startDate: String? = null,
    val endDate: String? = null
)

data class LargestExpense(
    val transactionId: String,
    val description: String,
    val categoryName: String,
    val amount: Long,
    val date: String
)

data class FinancialInsights(
    val largestExpense: LargestExpense?,
    val averageDailyExpense: Long,
    val savingsRatePercentage: Double,
    val cashFlowStatus: String
)

data class FinancialReport(
    val period: DateFilter,
    val startDate: String,
    val endDate: String,
    val totalBalance: Long,
    val totalIncome: Long,
    val totalExpense: Long,
    val cashFlow: Long,
    val accounts: List<Account>,
    val expenseDistribution: List<CategoryDistributionItem>,
    val incomeDistribution: List<CategoryDistributionItem>,
    val budgetSummary: List<BudgetSummaryItem>,
    val insights: FinancialInsights
)
