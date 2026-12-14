package com.finora.app.utils

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.finora.app.domain.model.FinancialReport
import com.finora.app.domain.model.Transaction
import java.io.File
import java.io.FileOutputStream

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    CSV("csv", "text/csv", "CSV"),
    EXCEL("xls", "application/vnd.ms-excel", "Excel (.xls)"),
    PDF("pdf", "application/pdf", "PDF")
}

object ReportExporter {

    fun escapeCsv(value: String): String {
        val needsQuote = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuote) "\"$escaped\"" else escaped
    }

    fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    fun buildCsvContent(report: FinancialReport, transactions: List<Transaction>): String {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for Excel compatibility
        sb.appendLine("FINORA - LAPORAN KEUANGAN")
        sb.appendLine("Periode,${escapeCsv("${report.startDate} s/d ${report.endDate}")}")
        sb.appendLine()
        sb.appendLine("RINGKASAN")
        sb.appendLine("Total Saldo,${report.totalBalance}")
        sb.appendLine("Total Pemasukan,${report.totalIncome}")
        sb.appendLine("Total Pengeluaran,${report.totalExpense}")
        sb.appendLine("Arus Kas,${report.cashFlow}")
        sb.appendLine("Rata-rata Pengeluaran Harian,${report.insights.averageDailyExpense}")
        sb.appendLine("Tingkat Tabungan (%),${report.insights.savingsRatePercentage}")
        sb.appendLine()
        sb.appendLine("DAFTAR AKUN")
        sb.appendLine("Nama Akun,Tipe,Saldo Awal,Saldo Saat Ini,Aktif")
        report.accounts.forEach { acc ->
            sb.appendLine("${escapeCsv(acc.name)},${escapeCsv(acc.type)},${acc.initialBalance},${acc.currentBalance},${acc.isActive}")
        }
        sb.appendLine()
        sb.appendLine("DISTRIBUSI PENGELUARAN")
        sb.appendLine("Kategori,Nominal,Persentase (%)")
        report.expenseDistribution.forEach { item ->
            sb.appendLine("${escapeCsv(item.categoryName)},${item.amount},${item.percentage}")
        }
        sb.appendLine()
        sb.appendLine("TRANSAKSI (${transactions.size})")
        sb.appendLine("Tanggal,Tipe,Nominal,Deskripsi,Status,Reference ID")
        transactions.forEach { tx ->
            sb.appendLine(
                "${escapeCsv(tx.date)},${escapeCsv(tx.type.apiValue)},${tx.amount},${escapeCsv(tx.description)},${escapeCsv(tx.status)},${escapeCsv(tx.referenceId)}"
            )
        }
        return sb.toString()
    }

    fun buildExcelXmlContent(report: FinancialReport, transactions: List<Transaction>): String {
        fun row(vararg cells: Any): String {
            val cellXml = cells.joinToString("") { value ->
                when (value) {
                    is Number -> """<Cell><Data ss:Type="Number">$value</Data></Cell>"""
                    else -> """<Cell><Data ss:Type="String">${escapeXml(value.toString())}</Data></Cell>"""
                }
            }
            return "<Row>$cellXml</Row>"
        }

        val summaryRows = buildString {
            append(row("FINORA - LAPORAN KEUANGAN", "${report.startDate} s/d ${report.endDate}"))
            append(row("Total Saldo", report.totalBalance))
            append(row("Total Pemasukan", report.totalIncome))
            append(row("Total Pengeluaran", report.totalExpense))
            append(row("Arus Kas", report.cashFlow))
            append(row("Rata-rata Pengeluaran Harian", report.insights.averageDailyExpense))
            append(row("Tingkat Tabungan (%)", report.insights.savingsRatePercentage))
        }

        val accountRows = buildString {
            append(row("Nama Akun", "Tipe", "Saldo Awal", "Saldo Saat Ini", "Status"))
            report.accounts.forEach { acc ->
                append(row(acc.name, acc.type, acc.initialBalance, acc.currentBalance, if (acc.isActive) "Aktif" else "Nonaktif"))
            }
        }

        val txRows = buildString {
            append(row("Tanggal", "Tipe", "Nominal", "Deskripsi", "Status", "Reference ID"))
            transactions.forEach { tx ->
                append(row(tx.date, tx.type.apiValue, tx.amount, tx.description, tx.status, tx.referenceId))
            }
        }

        return """<?xml version="1.0" encoding="UTF-8"?>
<?mso-application progid="Excel.Sheet"?>
<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet"
 xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">
 <Worksheet ss:Name="Ringkasan">
  <Table>$summaryRows</Table>
 </Worksheet>
 <Worksheet ss:Name="Akun">
  <Table>$accountRows</Table>
 </Worksheet>
 <Worksheet ss:Name="Transaksi">
  <Table>$txRows</Table>
 </Worksheet>
</Workbook>"""
    }

    fun exportAndShare(
        context: Context,
        format: ExportFormat,
        report: FinancialReport,
        transactions: List<Transaction>
    ): Result<File> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "FINORA_Laporan_${report.startDate}_${report.endDate}.${format.extension}"
        val outFile = File(exportDir, fileName)

        when (format) {
            ExportFormat.CSV -> {
                outFile.writeText(buildCsvContent(report, transactions), Charsets.UTF_8)
            }
            ExportFormat.EXCEL -> {
                outFile.writeText(buildExcelXmlContent(report, transactions), Charsets.UTF_8)
            }
            ExportFormat.PDF -> {
                writePdfReport(outFile, report, transactions)
            }
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Laporan Keuangan FINORA (${report.startDate} - ${report.endDate})")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Bagikan Laporan ${format.label}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        outFile
    }

    private fun writePdfReport(
        outFile: File,
        report: FinancialReport,
        transactions: List<Transaction>
    ) {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f

        val titlePaint = Paint().apply {
            color = Color.parseColor("#172554")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#334155")
            textSize = 10f
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = 48f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
        }

        canvas.drawText("FINORA - Laporan Keuangan", margin, y, titlePaint)
        y += 20f
        canvas.drawText("Periode: ${report.startDate} s/d ${report.endDate}", margin, y, mutedPaint)
        y += 24f

        canvas.drawText("Ringkasan Keuangan", margin, y, headingPaint)
        y += 16f
        canvas.drawText("Total Saldo: ${CurrencyFormatter.formatRupiah(report.totalBalance)}", margin, y, bodyPaint); y += 15f
        canvas.drawText("Pemasukan: ${CurrencyFormatter.formatRupiah(report.totalIncome)}", margin, y, bodyPaint); y += 15f
        canvas.drawText("Pengeluaran: ${CurrencyFormatter.formatRupiah(report.totalExpense)}", margin, y, bodyPaint); y += 15f
        canvas.drawText("Arus Kas: ${CurrencyFormatter.formatRupiah(report.cashFlow)}", margin, y, bodyPaint); y += 15f
        canvas.drawText("Tingkat Tabungan: ${report.insights.savingsRatePercentage}%", margin, y, bodyPaint); y += 22f

        if (report.accounts.isNotEmpty()) {
            ensureSpace(40f)
            canvas.drawText("Saldo Akun", margin, y, headingPaint)
            y += 16f
            report.accounts.forEach { acc ->
                ensureSpace(16f)
                canvas.drawText("${acc.name} (${acc.type}): ${CurrencyFormatter.formatRupiah(acc.currentBalance)}", margin, y, bodyPaint)
                y += 14f
            }
            y += 10f
        }

        if (report.expenseDistribution.isNotEmpty()) {
            ensureSpace(40f)
            canvas.drawText("Distribusi Pengeluaran", margin, y, headingPaint)
            y += 16f
            report.expenseDistribution.forEach { item ->
                ensureSpace(16f)
                canvas.drawText("${item.categoryName}: ${CurrencyFormatter.formatRupiah(item.amount)} (${item.percentage}%)", margin, y, bodyPaint)
                y += 14f
            }
            y += 10f
        }

        if (transactions.isNotEmpty()) {
            ensureSpace(40f)
            canvas.drawText("Daftar Transaksi (${transactions.size})", margin, y, headingPaint)
            y += 16f
            transactions.forEach { tx ->
                ensureSpace(16f)
                val line = "${tx.date} | ${tx.type.apiValue} | ${CurrencyFormatter.formatRupiah(tx.amount)} | ${tx.description.take(40)}"
                canvas.drawText(line, margin, y, bodyPaint)
                y += 14f
            }
        }

        doc.finishPage(page)
        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()
    }
}
