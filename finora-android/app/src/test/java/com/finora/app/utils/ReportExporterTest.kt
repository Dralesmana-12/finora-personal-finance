package com.finora.app.utils

import com.finora.app.domain.model.Account
import com.finora.app.domain.model.CategoryDistributionItem
import com.finora.app.domain.model.DateFilter
import com.finora.app.domain.model.FinancialInsights
import com.finora.app.domain.model.FinancialReport
import com.finora.app.domain.model.LargestExpense
import com.finora.app.domain.model.Transaction
import com.finora.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportExporterTest {

    private val sampleReport = FinancialReport(
        period = DateFilter.THIS_MONTH,
        startDate = "2026-12-01",
        endDate = "2026-12-31",
        totalBalance = 5_000_000L,
        totalIncome = 7_500_000L,
        totalExpense = 2_500_000L,
        cashFlow = 5_000_000L,
        accounts = listOf(Account("acc_1", "BCA", "Bank", 1_000_000L, 5_000_000L, true)),
        expenseDistribution = listOf(CategoryDistributionItem("cat_food", "Makanan", "#EA580C", 2_500_000L, 100.0)),
        incomeDistribution = listOf(CategoryDistributionItem("cat_sal", "Gaji", "#16A34A", 7_500_000L, 100.0)),
        budgetSummary = emptyList(),
        insights = FinancialInsights(
            largestExpense = LargestExpense("tx_1", "Makan \"Enak\", Jakarta", "Makanan", 500_000L, "2026-12-10"),
            averageDailyExpense = 250_000L,
            savingsRatePercentage = 66.67,
            cashFlowStatus = "POSITIVE"
        )
    )

    private val sampleTransactions = listOf(
        Transaction(
            id = "tx_1",
            date = "2026-12-10",
            type = TransactionType.EXPENSE,
            categoryId = "cat_food",
            accountId = "acc_1",
            amount = 500_000L,
            description = "Makan \"Enak\", Jakarta",
            referenceId = "",
            status = "posted"
        )
    )

    @Test
    fun `escapeCsv quotes commas and doubles internal quotes`() {
        assertEquals("\"Makan \"\"Enak\"\", Jakarta\"", ReportExporter.escapeCsv("Makan \"Enak\", Jakarta"))
        assertEquals("Normal", ReportExporter.escapeCsv("Normal"))
    }

    @Test
    fun `buildCsvContent includes UTF8 BOM summary and escaped transaction row`() {
        val csv = ReportExporter.buildCsvContent(sampleReport, sampleTransactions)
        assertTrue(csv.startsWith("\uFEFFFINORA - LAPORAN KEUANGAN"))
        assertTrue(csv.contains("Total Saldo,5000000"))
        assertTrue(csv.contains("BCA,Bank,1000000,5000000,true"))
        assertTrue(csv.contains("\"Makan \"\"Enak\"\", Jakarta\""))
    }

    @Test
    fun `buildExcelXmlContent generates valid SpreadsheetML worksheets with escaped XML`() {
        val xml = ReportExporter.buildExcelXmlContent(sampleReport, sampleTransactions)
        assertTrue(xml.contains("<Worksheet ss:Name=\"Ringkasan\">"))
        assertTrue(xml.contains("<Worksheet ss:Name=\"Akun\">"))
        assertTrue(xml.contains("<Worksheet ss:Name=\"Transaksi\">"))
        assertTrue(xml.contains("Makan &quot;Enak&quot;, Jakarta"))
    }
}
