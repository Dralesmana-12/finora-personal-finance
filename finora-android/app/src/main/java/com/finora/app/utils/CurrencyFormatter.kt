package com.finora.app.utils

import java.text.NumberFormat
import java.util.Locale

object CurrencyFormatter {
    private val indonesiaLocale = Locale("id", "ID")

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
}
