package com.finora.app.utils

import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object CurrencyFormatter {
    private val indonesiaLocale = Locale("id", "ID")
    private val ymdFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun formatRupiah(amount: Long, hideAmount: Boolean = false): String {
        if (hideAmount) return "Rp •••••••"
        val formatter = NumberFormat.getNumberInstance(indonesiaLocale)
        val absFormatted = formatter.format(kotlin.math.abs(amount))
        return if (amount < 0) "-Rp $absFormatted" else "Rp $absFormatted"
    }

    fun formatCompactRupiah(amount: Long, hideAmount: Boolean = false): String {
        if (hideAmount) return "Rp ••••"
        val abs = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            abs >= 1_000_000_000L -> "${sign}Rp ${"%.1f".format(indonesiaLocale, abs / 1_000_000_000.0)} M"
            abs >= 1_000_000L -> "${sign}Rp ${"%.1f".format(indonesiaLocale, abs / 1_000_000.0)} Jt"
            abs >= 1_000L -> "${sign}Rp ${abs / 1_000L} Rb"
            else -> formatRupiah(amount, false)
        }
    }

    fun sanitizeDigits(raw: String): String = raw.filter { it.isDigit() }.take(14)

    fun parseRupiahDigits(raw: String): Long? {
        val digits = sanitizeDigits(raw)
        if (digits.isEmpty()) return null
        return digits.toLongOrNull()
    }

    fun formatThousandGrouping(digits: String): String {
        val value = parseRupiahDigits(digits) ?: return ""
        return NumberFormat.getNumberInstance(indonesiaLocale).format(value)
    }

    fun todayYmd(): String = LocalDate.now().format(ymdFormatter)

    fun isValidYmd(date: String): Boolean = runCatching {
        LocalDate.parse(date.trim(), ymdFormatter)
    }.isSuccess
}
