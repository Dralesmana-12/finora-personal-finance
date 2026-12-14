package com.finora.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class ApiRequest(
    val action: String,
    val idToken: String = "",
    val idempotencyKey: String? = null,
    val payload: JsonObject = JsonObject(emptyMap())
)

@Serializable
data class ApiResponse<T>(
    val success: Boolean,
    val message: String = "",
    val data: T? = null,
    val error: String? = null,
    val errorCode: String? = null
)

@Serializable
data class HealthDataDto(
    val app: String = "",
    val apiVersion: String = "",
    val timestamp: String = ""
)

@Serializable
data class AuthVerifyDataDto(
    val authenticated: Boolean = false,
    val apiVersion: String = "",
    val serverTime: String = "",
    val user: AuthUserDto? = null,
    val spreadsheet: SpreadsheetInfoDto? = null
)

@Serializable
data class AuthUserDto(
    val email: String = "",
    val name: String = "",
    val picture: String = "",
    val expiresAtEpochSec: Long = 0L
)

@Serializable
data class SpreadsheetInfoDto(
    val id: String = "",
    val name: String = "",
    val sheetsCount: Int = 0
)

@Serializable
data class AccountDto(
    @SerialName("account_id") val accountId: String,
    @SerialName("account_name") val accountName: String,
    @SerialName("account_type") val accountType: String,
    @SerialName("initial_balance") val initialBalance: Long = 0L,
    @SerialName("current_balance") val currentBalance: Long = 0L,
    @SerialName("is_active") val isActive: Boolean = true
)

@Serializable
data class TransactionDto(
    @SerialName("transaction_id") val transactionId: String,
    @SerialName("transaction_date") val transactionDate: String,
    @SerialName("transaction_type") val transactionType: String,
    @SerialName("category_id") val categoryId: String = "",
    @SerialName("account_id") val accountId: String,
    val amount: Long = 0L,
    val description: String = "",
    @SerialName("reference_id") val referenceId: String = "",
    val status: String = "posted"
)

@Serializable
data class CategoryDistributionDto(
    @SerialName("category_id") val categoryId: String,
    @SerialName("category_name") val categoryName: String,
    val color: String = "#2563EB",
    val amount: Long = 0L,
    val percentage: Double = 0.0
)

@Serializable
data class BudgetSummaryDto(
    @SerialName("budget_id") val budgetId: String,
    @SerialName("category_id") val categoryId: String,
    @SerialName("category_name") val categoryName: String,
    @SerialName("category_color") val categoryColor: String = "#2563EB",
    @SerialName("budget_amount") val budgetAmount: Long = 0L,
    @SerialName("spent_amount") val spentAmount: Long = 0L,
    @SerialName("remaining_amount") val remainingAmount: Long = 0L,
    @SerialName("usage_percentage") val usagePercentage: Double = 0.0,
    @SerialName("alert_status") val alertStatus: String = "NORMAL"
)

@Serializable
data class SavingsGoalDto(
    @SerialName("goal_id") val goalId: String,
    @SerialName("goal_name") val goalName: String,
    @SerialName("target_amount") val targetAmount: Long = 0L,
    @SerialName("current_amount") val currentAmount: Long = 0L,
    @SerialName("progress_percentage") val progressPercentage: Double = 0.0,
    @SerialName("target_date") val targetDate: String = "",
    val description: String = "",
    val status: String = "active"
)

@Serializable
data class DateRangeDto(
    val start: String = "",
    val end: String = ""
)

@Serializable
data class DashboardDataDto(
    val period: String = "THIS_MONTH",
    @SerialName("date_range") val dateRange: DateRangeDto = DateRangeDto(),
    @SerialName("total_balance") val totalBalance: Long = 0L,
    @SerialName("total_income") val totalIncome: Long = 0L,
    @SerialName("total_expense") val totalExpense: Long = 0L,
    @SerialName("cash_flow") val cashFlow: Long = 0L,
    val accounts: List<AccountDto> = emptyList(),
    @SerialName("category_distribution") val categoryDistribution: List<CategoryDistributionDto> = emptyList(),
    @SerialName("budget_summary") val budgetSummary: List<BudgetSummaryDto> = emptyList(),
    @SerialName("recent_transactions") val recentTransactions: List<TransactionDto> = emptyList(),
    @SerialName("savings_goals") val savingsGoals: List<SavingsGoalDto> = emptyList()
)

@Serializable
data class CategoryDto(
    @SerialName("category_id") val categoryId: String,
    @SerialName("category_name") val categoryName: String,
    @SerialName("category_type") val categoryType: String,
    val color: String = "#2563EB",
    val icon: String = "category",
    @SerialName("is_active") val isActive: Boolean = true
)

@Serializable
data class AccountsListDataDto(
    val accounts: List<AccountDto> = emptyList()
)

@Serializable
data class AccountItemDataDto(
    val account: AccountDto
)

@Serializable
data class DeleteAccountDataDto(
    val deletedAccountId: String
)

@Serializable
data class CategoriesListDataDto(
    val categories: List<CategoryDto> = emptyList()
)

@Serializable
data class CategoryItemDataDto(
    val category: CategoryDto
)

@Serializable
data class DeleteCategoryDataDto(
    val deletedCategoryId: String
)

@Serializable
data class PaginationDto(
    val page: Int = 1,
    val pageSize: Int = 25,
    val totalItems: Int = 0,
    val totalPages: Int = 0
)

@Serializable
data class TransactionsListDataDto(
    val transactions: List<TransactionDto> = emptyList(),
    val pagination: PaginationDto = PaginationDto()
)

@Serializable
data class TransactionItemDataDto(
    val transaction: TransactionDto? = null,
    val deduplicated: Boolean = false
)

@Serializable
data class DeleteTransactionDataDto(
    val deletedTransactionId: String
)

@Serializable
data class TransferDetailDto(
    @SerialName("reference_id") val referenceId: String,
    @SerialName("out_transaction") val outTransaction: TransactionDto,
    @SerialName("in_transaction") val inTransaction: TransactionDto
)

@Serializable
data class TransferDataDto(
    val transfer: TransferDetailDto? = null,
    val deduplicated: Boolean = false
)

@Serializable
data class BudgetsListDataDto(
    val budgets: List<BudgetSummaryDto> = emptyList()
)

@Serializable
data class BudgetDto(
    @SerialName("budget_id") val budgetId: String,
    @SerialName("category_id") val categoryId: String,
    @SerialName("budget_amount") val budgetAmount: Long,
    @SerialName("period_month") val periodMonth: Int,
    @SerialName("period_year") val periodYear: Int
)

@Serializable
data class BudgetItemDataDto(
    val budget: BudgetDto
)

@Serializable
data class DeleteBudgetDataDto(
    val deletedBudgetId: String
)

@Serializable
data class SavingsGoalsListDataDto(
    val savingsGoals: List<SavingsGoalDto> = emptyList()
)

@Serializable
data class SavingsGoalItemDataDto(
    val savingsGoal: SavingsGoalDto? = null,
    val deduplicated: Boolean = false
)

@Serializable
data class DeleteSavingsGoalDataDto(
    val deletedGoalId: String
)

@Serializable
data class LargestExpenseDto(
    @SerialName("transaction_id") val transactionId: String,
    val description: String = "",
    @SerialName("category_name") val categoryName: String = "",
    val amount: Long = 0L,
    val date: String = ""
)

@Serializable
data class InsightsDto(
    @SerialName("largest_expense") val largestExpense: LargestExpenseDto? = null,
    @SerialName("average_daily_expense") val averageDailyExpense: Long = 0L,
    @SerialName("savings_rate_percentage") val savingsRatePercentage: Double = 0.0,
    @SerialName("cash_flow_status") val cashFlowStatus: String = "POSITIVE"
)

@Serializable
data class FinancialReportDataDto(
    val period: String = "THIS_MONTH",
    @SerialName("date_range") val dateRange: DateRangeDto = DateRangeDto(),
    @SerialName("total_balance") val totalBalance: Long = 0L,
    @SerialName("total_income") val totalIncome: Long = 0L,
    @SerialName("total_expense") val totalExpense: Long = 0L,
    @SerialName("cash_flow") val cashFlow: Long = 0L,
    val accounts: List<AccountDto> = emptyList(),
    @SerialName("category_distribution") val categoryDistribution: List<CategoryDistributionDto> = emptyList(),
    @SerialName("income_distribution") val incomeDistribution: List<CategoryDistributionDto> = emptyList(),
    @SerialName("budget_summary") val budgetSummary: List<BudgetSummaryDto> = emptyList(),
    val insights: InsightsDto = InsightsDto()
)

@Serializable
data class SyncOfflineItemResultDto(
    val idempotencyKey: String = "",
    val success: Boolean = false,
    val deduplicated: Boolean = false,
    val transaction: TransactionDto? = null,
    val error: String? = null
)

@Serializable
data class SyncOfflineResultDataDto(
    val results: List<SyncOfflineItemResultDto> = emptyList()
)

@Serializable
data class ReconcileTransfersDataDto(
    val reconciledEntries: Int = 0
)
