package com.finora.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyFormatterTest {

    @Test
    fun `sanitizeDigits removes non-numeric characters`() {
        assertEquals("150000", CurrencyFormatter.sanitizeDigits("Rp 150.000,-"))
        assertEquals("", CurrencyFormatter.sanitizeDigits("abc"))
    }

    @Test
    fun `parseRupiahDigits parses valid integer Rupiah and rejects blank`() {
        assertEquals(250000L, CurrencyFormatter.parseRupiahDigits("250.000"))
        assertEquals(0L, CurrencyFormatter.parseRupiahDigits("0"))
        assertNull(CurrencyFormatter.parseRupiahDigits(""))
    }

    @Test
    fun `formatThousandGrouping formats Indonesia locale grouping`() {
        assertEquals("1.250.000", CurrencyFormatter.formatThousandGrouping("1250000"))
        assertEquals("", CurrencyFormatter.formatThousandGrouping(""))
    }

    @Test
    fun `isValidYmd validates strict ISO date format`() {
        assertTrue(CurrencyFormatter.isValidYmd("2026-12-15"))
        assertFalse(CurrencyFormatter.isValidYmd("15-12-2026"))
        assertFalse(CurrencyFormatter.isValidYmd("2026-02-30"))
    }
}
