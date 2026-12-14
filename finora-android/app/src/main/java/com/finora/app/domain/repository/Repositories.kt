package com.finora.app.domain.repository

import android.app.Activity
import com.finora.app.domain.model.ConnectionTestResult
import com.finora.app.domain.model.DashboardSummary
import com.finora.app.domain.model.DateFilter
import com.finora.app.domain.model.FinoraUser
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val currentUser: Flow<FinoraUser?>
    suspend fun signInWithGoogle(activity: Activity): Result<FinoraUser>
    suspend fun signOut()
    suspend fun getActiveIdToken(): String
    suspend fun handleTokenExpired()
}

interface DashboardRepository {
    suspend fun getDashboard(
        period: DateFilter,
        customStartDate: String? = null,
        customEndDate: String? = null
    ): Result<DashboardSummary>

    suspend fun testConnection(): ConnectionTestResult
    suspend fun initializeRemoteDatabase(): Result<String>
}
