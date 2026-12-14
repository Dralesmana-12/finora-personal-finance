package com.finora.app.domain.usecase

import android.app.Activity
import com.finora.app.domain.model.ConnectionTestResult
import com.finora.app.domain.model.DashboardSummary
import com.finora.app.domain.model.DateFilter
import com.finora.app.domain.model.FinoraUser
import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionType
import com.finora.app.domain.repository.AuthRepository
import com.finora.app.domain.repository.DashboardRepository
import javax.inject.Inject

/**
 * UseCase deterministik untuk seluruh aturan perhitungan keuangan FINORA (integer Rupiah).
 * - Saldo akhir = Saldo awal + Pemasukan + Transfer masuk - Pengeluaran - Transfer keluar
 * - Transfer tidak masuk ke total income dan expense
 * - Hanya transaksi berstatus "posted" dengan nominal > 0 yang dihitung
 */
class CalculateBalanceUseCase @Inject constructor() {

    fun calculateAccountBalance(
        initialBalance: Long,
        accountId: String,
        transactions: List<Transaction>
    ): Long {
        var balance = initialBalance
        for (tx in transactions) {
            if (tx.accountId != accountId) continue
            if (!tx.status.equals("posted", ignoreCase = true)) continue
            if (tx.amount <= 0L) continue

            when (tx.type) {
                TransactionType.INCOME, TransactionType.TRANSFER_IN -> balance += tx.amount
                TransactionType.EXPENSE, TransactionType.TRANSFER_OUT -> balance -= tx.amount
            }
        }
        return balance
    }

    fun calculateTotalIncome(transactions: List<Transaction>): Long {
        return transactions
            .filter { it.status.equals("posted", ignoreCase = true) && it.type == TransactionType.INCOME && it.amount > 0L }
            .sumOf { it.amount }
    }

    fun calculateTotalExpense(transactions: List<Transaction>): Long {
        return transactions
            .filter { it.status.equals("posted", ignoreCase = true) && it.type == TransactionType.EXPENSE && it.amount > 0L }
            .sumOf { it.amount }
    }

    fun calculateCashFlow(transactions: List<Transaction>): Long {
        return calculateTotalIncome(transactions) - calculateTotalExpense(transactions)
    }
}

class GetDashboardUseCase @Inject constructor(
    private val repository: DashboardRepository
) {
    suspend operator fun invoke(
        period: DateFilter,
        customStartDate: String? = null,
        customEndDate: String? = null
    ): Result<DashboardSummary> = repository.getDashboard(period, customStartDate, customEndDate)
}

class TestBackendConnectionUseCase @Inject constructor(
    private val repository: DashboardRepository
) {
    suspend operator fun invoke(): ConnectionTestResult = repository.testConnection()
}

class SignInWithGoogleUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(activity: Activity): Result<FinoraUser> =
        authRepository.signInWithGoogle(activity)
}
