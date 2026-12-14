package com.finora.app.domain.usecase

import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test

class CalculateBalanceUseCaseTest {

    private val useCase = CalculateBalanceUseCase()

    @Test
    fun `calculateAccountBalance accurately computes income, expense, and transfers`() {
        val transactions = listOf(
            Transaction("tx1", "2026-12-01", TransactionType.INCOME, "cat_gaji", "acc_bca", 10_000_000L, "Gaji", "", "posted"),
            Transaction("tx2", "2026-12-02", TransactionType.EXPENSE, "cat_makan", "acc_bca", 250_000L, "Makan", "", "posted"),
            Transaction("tx3", "2026-12-03", TransactionType.TRANSFER_OUT, "", "acc_bca", 500_000L, "Transfer ke DANA", "trf_1", "posted"),
            Transaction("tx4", "2026-12-03", TransactionType.TRANSFER_IN, "", "acc_dana", 500_000L, "Transfer dari BCA", "trf_1", "posted"),
            Transaction("tx5", "2026-12-04", TransactionType.EXPENSE, "cat_makan", "acc_bca", 999_999L, "Dibatalkan", "", "void")
        )

        val bcaBalance = useCase.calculateAccountBalance(1_000_000L, "acc_bca", transactions)
        val danaBalance = useCase.calculateAccountBalance(0L, "acc_dana", transactions)

        assertEquals(10_250_000L, bcaBalance)
        assertEquals(500_000L, danaBalance)
    }

    @Test
    fun `transfers are excluded from total income and total expense`() {
        val transactions = listOf(
            Transaction("tx1", "2026-12-01", TransactionType.INCOME, "cat_gaji", "acc_bca", 5_000_000L, "Gaji", "", "posted"),
            Transaction("tx2", "2026-12-02", TransactionType.EXPENSE, "cat_makan", "acc_bca", 1_200_000L, "Belanja", "", "posted"),
            Transaction("tx3", "2026-12-03", TransactionType.TRANSFER_OUT, "", "acc_bca", 500_000L, "Transfer", "trf_1", "posted"),
            Transaction("tx4", "2026-12-03", TransactionType.TRANSFER_IN, "", "acc_dana", 500_000L, "Transfer", "trf_1", "posted")
        )

        assertEquals(5_000_000L, useCase.calculateTotalIncome(transactions))
        assertEquals(1_200_000L, useCase.calculateTotalExpense(transactions))
        assertEquals(3_800_000L, useCase.calculateCashFlow(transactions))
    }

    @Test
    fun `non-positive or pending transactions do not affect posted balances`() {
        val transactions = listOf(
            Transaction("tx1", "2026-12-01", TransactionType.INCOME, "cat_gaji", "acc_cash", 0L, "Nol", "", "posted"),
            Transaction("tx2", "2026-12-01", TransactionType.EXPENSE, "cat_makan", "acc_cash", -100L, "Negatif", "", "posted"),
            Transaction("tx3", "2026-12-01", TransactionType.EXPENSE, "cat_makan", "acc_cash", 50_000L, "Pending", "", "pending")
        )

        val cashBalance = useCase.calculateAccountBalance(200_000L, "acc_cash", transactions)
        assertEquals(200_000L, cashBalance)
    }
}
