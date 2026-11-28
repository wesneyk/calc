package com.najaf.calculator.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.DecimalFormatSymbols
import java.util.Locale

class NumberFormatterTest {

    @Test
    fun groupingEnglish() {
        val formatter = NumberFormatter(Locale.US)
        assertEquals("1,234,567.89", formatter.format("1234567.89"))
    }

    @Test
    fun groupingLithuanian() {
        val ltLocale = Locale.forLanguageTag("lt")
        val symbols = DecimalFormatSymbols.getInstance(ltLocale)
        val group = symbols.groupingSeparator
        val dec = symbols.decimalSeparator
        val expected = "1${group}234${group}567${dec}89"

        val formatter = NumberFormatter(ltLocale)
        assertEquals(expected, formatter.format("1234567.89"))
    }

    @Test
    fun noTrailingZeros() {
        val formatter = NumberFormatter(Locale.US)
        assertEquals("5", formatter.format("5.00"))
    }

    @Test
    fun negativeNumber() {
        val formatter = NumberFormatter(Locale.US)
        assertEquals("-1,234.5", formatter.format("-1234.5"))
    }

    @Test
    fun decimalSeparatorQuery() {
        assertEquals(".", NumberFormatter(Locale.US).decimalSeparator())
        assertEquals(",", NumberFormatter(Locale.forLanguageTag("lt")).decimalSeparator())
    }

    @Test
    fun scientificNotationAndThreshold() {
        val formatter = NumberFormatter(Locale.US)
        val big = "123456789012345678901" // 21 digits -> 1.234567890123457e+20
        assertTrue(formatter.needsScientificNotation(big))
        assertFalse(formatter.needsScientificNotation("12345"))
        assertEquals("1.234567890123457e+20", formatter.scientificFormat(big))
        assertEquals("1.234567890123457e+20", formatter.format(big))
    }

    @Test
    fun zero() {
        val formatter = NumberFormatter(Locale.US)
        assertEquals("0", formatter.format("0"))
    }
}
