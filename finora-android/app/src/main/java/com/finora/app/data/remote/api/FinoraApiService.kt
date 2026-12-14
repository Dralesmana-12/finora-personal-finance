package com.finora.app.data.remote.api

import com.finora.app.data.remote.dto.AccountItemDataDto
import com.finora.app.data.remote.dto.AccountsListDataDto
import com.finora.app.data.remote.dto.ApiRequest
import com.finora.app.data.remote.dto.ApiResponse
import com.finora.app.data.remote.dto.AuthVerifyDataDto
import com.finora.app.data.remote.dto.BudgetItemDataDto
import com.finora.app.data.remote.dto.BudgetsListDataDto
import com.finora.app.data.remote.dto.CategoriesListDataDto
import com.finora.app.data.remote.dto.CategoryItemDataDto
import com.finora.app.data.remote.dto.DashboardDataDto
import com.finora.app.data.remote.dto.DeleteAccountDataDto
import com.finora.app.data.remote.dto.DeleteBudgetDataDto
import com.finora.app.data.remote.dto.DeleteCategoryDataDto
import com.finora.app.data.remote.dto.DeleteSavingsGoalDataDto
import com.finora.app.data.remote.dto.DeleteTransactionDataDto
import com.finora.app.data.remote.dto.FinancialReportDataDto
import com.finora.app.data.remote.dto.HealthDataDto
import com.finora.app.data.remote.dto.ReconcileTransfersDataDto
import com.finora.app.data.remote.dto.SavingsGoalItemDataDto
import com.finora.app.data.remote.dto.SavingsGoalsListDataDto
import com.finora.app.data.remote.dto.SyncOfflineResultDataDto
import com.finora.app.data.remote.dto.TransactionItemDataDto
import com.finora.app.data.remote.dto.TransactionsListDataDto
import com.finora.app.data.remote.dto.TransferDataDto
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url

interface FinoraApiService {

    @GET
    suspend fun checkHealth(
        @Url fullUrl: String,
        @Query("action") action: String = "health"
    ): ApiResponse<HealthDataDto>

    @POST
    suspend fun verifyAuth(
        @Url fullUrl: String,
        @Body request: ApiRequest
    ): ApiResponse<AuthVerifyDataDto>

    @POST
    suspend fun initDatabase(
        @Url fullUrl: String,
        @Body request: ApiRequest
    ): ApiResponse<JsonObject>

    @POST
    suspend fun getDashboard(
        @Url fullUrl: String,
        @Body request: ApiRequest
    ): ApiResponse<DashboardDataDto>

    @POST
    suspend fun getFinancialReports(
        @Url fullUrl: String,
        @Body request: ApiRequest
    ): ApiResponse<FinancialReportDataDto>

    // Accounts
    @POST
    suspend fun getAccounts(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<AccountsListDataDto>

    @POST
    suspend fun mutateAccount(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<AccountItemDataDto>

    @POST
    suspend fun deleteAccount(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<DeleteAccountDataDto>

    // Categories
    @POST
    suspend fun getCategories(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<CategoriesListDataDto>

    @POST
    suspend fun mutateCategory(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<CategoryItemDataDto>

    @POST
    suspend fun deleteCategory(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<DeleteCategoryDataDto>

    // Transactions
    @POST
    suspend fun getTransactions(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<TransactionsListDataDto>

    @POST
    suspend fun mutateTransaction(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<TransactionItemDataDto>

    @POST
    suspend fun deleteTransaction(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<DeleteTransactionDataDto>

    @POST
    suspend fun syncOfflineTransactions(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<SyncOfflineResultDataDto>

    // Transfers
    @POST
    suspend fun transferFunds(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<TransferDataDto>

    @POST
    suspend fun reconcilePendingTransfers(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<ReconcileTransfersDataDto>

    // Budgets
    @POST
    suspend fun getBudgets(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<BudgetsListDataDto>

    @POST
    suspend fun mutateBudget(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<BudgetItemDataDto>

    @POST
    suspend fun deleteBudget(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<DeleteBudgetDataDto>

    // Savings Goals
    @POST
    suspend fun getSavingsGoals(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<SavingsGoalsListDataDto>

    @POST
    suspend fun mutateSavingsGoal(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<SavingsGoalItemDataDto>

    @POST
    suspend fun deleteSavingsGoal(@Url fullUrl: String, @Body request: ApiRequest): ApiResponse<DeleteSavingsGoalDataDto>
}
