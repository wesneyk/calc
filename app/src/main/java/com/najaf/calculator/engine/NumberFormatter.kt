package com.najaf.calculator.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Locale-aware number formatter for the calculator display.
 *
 * Pure Kotlin + `java.text` with no Android dependencies.
 * Internally, [CalculatorEngine] uses plain strings with `.` and no grouping;
 * this class formats them for display using [locale]-specific grouping and decimal separators.
 */
class NumberFormatter(private val locale: Locale) {

    private companion object {
        const val MAX_SIGNIFICANT_DIGITS = 16
        val SCIENTIFIC_MC = MathContext(MAX_SIGNIFICANT_DIGITS, RoundingMode.HALF_UP)
    }

    private val symbols: DecimalFormatSymbols
        get() = DecimalFormatSymbols.getInstance(locale)

    /**
     * Format a raw numeric string (using `.` decimal, no grouping) for display.
     *
     * - Applies locale-specific grouping separators and decimal separator.
     * - Strips trailing zeros after the decimal point (e.g. `"5.00"` → `"5"`),
     *   while preserving a trailing decimal point during active input (e.g. `"5."` → `"5."` or `"5,"`).
     * - Switches to scientific notation if [needsScientificNotation] returns `true`.
     */
    fun format(rawValue: String): String {
        if (rawValue.isEmpty()) return "0"

        val hasTrailingDot = rawValue.endsWith(".")
        val clean = if (hasTrailingDot) rawValue.dropLast(1) else rawValue
        if (clean.isEmpty() || clean == "-") return if (hasTrailingDot) "${clean}0${decimalSeparator()}" else "0"

        val bd = clean.toBigDecimalOrNull() ?: return rawValue
        if (bd.compareTo(BigDecimal.ZERO) == 0) {
            return if (hasTrailingDot) "0${decimalSeparator()}" else "0"
        }

        if (!hasTrailingDot && needsScientificNotation(clean)) {
            return scientificFormat(clean)
        }

        val stripped = bd.stripTrailingZeros()
        val plain = stripped.toPlainString()
        val isNegative = plain.startsWith("-")
        val unsigned = if (isNegative) plain.substring(1) else plain

        val dotIndex = unsigned.indexOf('.')
        val intPart = if (dotIndex >= 0) unsigned.substring(0, dotIndex) else unsigned
        val fracPart = if (dotIndex >= 0) unsigned.substring(dotIndex + 1) else ""

        val intFormatter = DecimalFormat("#,##0", symbols).apply {
            isGroupingUsed = true
        }
        val formattedInt = intFormatter.format(intPart.toBigInteger())

        val prefix = if (isNegative) "-" else ""
        return when {
            hasTrailingDot -> "$prefix$formattedInt${decimalSeparator()}"
            fracPart.isNotEmpty() -> "$prefix$formattedInt${decimalSeparator()}$fracPart"
            else -> "$prefix$formattedInt"
        }
    }

    /**
     * Format a raw numeric string in scientific notation (e.g. `"1.234567890123457e+20"`).
     *
     * Uses lowercase `'e'`, explicit sign on the exponent, locale decimal separator,
     * and no grouping separators on the mantissa.
     */
    fun scientificFormat(rawValue: String): String {
        val bd = rawValue.toBigDecimalOrNull() ?: return rawValue
        if (bd.compareTo(BigDecimal.ZERO) == 0) return "0"

        val rounded = bd.round(SCIENTIFIC_MC).stripTrailingZeros()
        val isNegative = rounded.signum() < 0
        val absVal = rounded.abs()

        val exponent = absVal.precision() - absVal.scale() - 1
        val mantissa = absVal.movePointLeft(exponent).stripTrailingZeros().toPlainString()
        val localizedMantissa = mantissa.replace(".", decimalSeparator())
        val expSign = if (exponent >= 0) "+" else "-"
        val absExp = kotlin.math.abs(exponent)
        val prefix = if (isNegative) "-" else ""

        return "${prefix}${localizedMantissa}e${expSign}${absExp}"
    }

    /**
     * Return `true` if [rawValue] has more than 16 significant digits or an exponent
     * outside the standard 16-digit display range.
     */
    fun needsScientificNotation(rawValue: String): Boolean {
        val bd = rawValue.toBigDecimalOrNull() ?: return false
        if (bd.compareTo(BigDecimal.ZERO) == 0) return false
        val stripped = bd.stripTrailingZeros()
        val exponent = stripped.precision() - stripped.scale() - 1
        return stripped.precision() > MAX_SIGNIFICANT_DIGITS ||
            exponent >= MAX_SIGNIFICANT_DIGITS ||
            exponent <= -MAX_SIGNIFICANT_DIGITS
    }

    /**
     * Return the locale's decimal separator character as a [String] (e.g. `"."` or `","`).
     */
    fun decimalSeparator(): String = symbols.decimalSeparator.toString()
}
