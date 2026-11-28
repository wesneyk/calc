package com.najaf.calculator.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Error states the calculator can enter.
 */
enum class CalcError {
    /** Division by zero was attempted. */
    DIVIDE_BY_ZERO,
    /** Invalid input, e.g. square root of a negative number. */
    INVALID_INPUT,
    /** Result exceeded representable range. */
    OVERFLOW
}

/**
 * Unary operations the calculator supports.
 */
enum class UnaryOp {
    /** x² */
    SQUARE,
    /** √x (Newton's method) */
    SQRT,
    /** 1/x */
    RECIPROCAL,
    /** Flip sign */
    NEGATE,
    /** Windows-style percent */
    PERCENT
}

/**
 * Binary operators the calculator supports.
 */
enum class BinaryOp {
    /** Addition */
    ADD,
    /** Subtraction */
    SUBTRACT,
    /** Multiplication */
    MULTIPLY,
    /** Division */
    DIVIDE
}

/**
 * A calculator state machine using [BigDecimal] with 32-digit precision.
 *
 * This class implements the core calculation logic for a Windows-style calculator.
 * It manages display state, pending operations, expression tokens, memory, and error handling.
 *
 * All numeric values are computed with [MathContext] precision of 32 digits and
 * [RoundingMode.HALF_UP]. The engine exposes raw (un-grouped) number strings via [displayValue];
 * locale-aware formatting is handled by [NumberFormatter].
 */
class CalculatorEngine {

    private companion object {
        val MC: MathContext = MathContext(32, RoundingMode.HALF_UP)
        const val MAX_DIGITS = 16
        val OVERFLOW_DIGIT_LIMIT = 9999
    }

    // ── State ────────────────────────────────────────────────────────────

    /**
     * The raw number string currently shown on the display.
     *
     * Uses `.` as the decimal separator, no grouping (e.g. `"123.45"`, `"-7"`, `"0"`).
     */
    var displayValue: String = "0"
        private set

    /**
     * The expression tokens built up so far.
     *
     * Tokens are ASCII strings such as `["12", "+", "sqr(", "5", ")", "="]`.
     * The UI layer is responsible for mapping these to localized/display strings.
     */
    var expressionTokens: List<String> = emptyList()
        private set

    /**
     * The current error state, or `null` if no error.
     */
    var error: CalcError? = null
        private set

    /**
     * Whether the memory slot contains a value.
     */
    val hasMemory: Boolean
        get() = memory != null

    // ── Internal state ───────────────────────────────────────────────────

    private var currentValue: BigDecimal = BigDecimal.ZERO
    private var leftOperand: BigDecimal? = null
    private var pendingOp: BinaryOp? = null
    private var lastOp: BinaryOp? = null
    private var lastOperand: BigDecimal? = null
    private var memory: BigDecimal? = null
    private var justPressedEquals: Boolean = false
    private var inputtingNumber: Boolean = true
    private var mutableTokens: MutableList<String> = mutableListOf()

    // ── Digit / decimal / backspace ──────────────────────────────────────

    /**
     * Append a digit character (`'0'`–`'9'`) to the current input.
     *
     * - Maximum 16 digits (excluding decimal point and leading sign).
     * - If the calculator is in an error state, the error is cleared and input resets.
     * - If equals was just pressed, starts a fresh number.
     *
     * @param d a character in `'0'..'9'`
     */
    fun appendDigit(d: Char) {
        require(d in '0'..'9') { "Digit must be 0-9" }

        if (error != null) {
            clearAll()
        }

        if (justPressedEquals) {
            clearAll()
        }

        if (!inputtingNumber) {
            displayValue = "0"
            inputtingNumber = true
        }

        val digitCount = displayValue.count { it in '0'..'9' && !(displayValue == "0" && it == '0') }
        // Count actual significant digits (excluding leading zero for "0" case)
        val significantDigits = if (displayValue == "0" || displayValue == "-0") {
            0
        } else {
            displayValue.count { it in '0'..'9' }
        }

        if (significantDigits >= MAX_DIGITS) return

        displayValue = when {
            displayValue == "0" -> d.toString()
            displayValue == "-0" -> "-$d"
            else -> displayValue + d
        }

        currentValue = BigDecimal(displayValue)
    }

    /**
     * Append a decimal point to the current input if not already present.
     *
     * No-op if the display already contains a decimal point or if in error state.
     */
    fun appendDecimalPoint() {
        if (error != null) return

        if (justPressedEquals) {
            clearAll()
        }

        if (!inputtingNumber) {
            displayValue = "0"
            inputtingNumber = true
        }

        if ('.' !in displayValue) {
            displayValue += "."
        }
    }

    /**
     * Remove the last character from the display (backspace).
     *
     * - If in error state, clears the error and resets to `"0"`.
     * - If only one digit remains (or one digit after a minus sign), resets to `"0"`.
     */
    fun backspace() {
        if (error != null) {
            error = null
            displayValue = "0"
            currentValue = BigDecimal.ZERO
            inputtingNumber = true
            return
        }

        if (!inputtingNumber) return

        if (justPressedEquals) {
            // After equals, backspace still works on display
            justPressedEquals = false
        }

        val stripped = displayValue.dropLast(1)
        displayValue = when {
            stripped.isEmpty() || stripped == "-" || stripped == "-0" -> "0"
            else -> stripped
        }
        currentValue = if (displayValue == "0" || displayValue.endsWith(".")) {
            BigDecimal(displayValue.trimEnd('.'))
        } else {
            BigDecimal(displayValue)
        }
    }

    // ── Clear ────────────────────────────────────────────────────────────

    /**
     * Clear the current entry, resetting the display to `"0"` and clearing any error.
     *
     * Pending operations and expression tokens are preserved.
     */
    fun clearEntry() {
        error = null
        displayValue = "0"
        currentValue = BigDecimal.ZERO
        inputtingNumber = true
        justPressedEquals = false
    }

    /**
     * Full reset: display `"0"`, no pending operation, empty expression, clear error.
     *
     * Memory is NOT cleared by this method.
     */
    fun clearAll() {
        error = null
        displayValue = "0"
        currentValue = BigDecimal.ZERO
        leftOperand = null
        pendingOp = null
        lastOp = null
        lastOperand = null
        justPressedEquals = false
        inputtingNumber = true
        mutableTokens = mutableListOf()
        expressionTokens = emptyList()
    }

    // ── Binary operators ─────────────────────────────────────────────────

    /**
     * Apply a binary operator.
     *
     * If there is already a pending operation, it is evaluated first (immediate execution / chaining).
     * The result becomes the new left operand and [op] becomes the pending operation.
     * Expression tokens are updated accordingly.
     *
     * @param op the binary operator to apply
     */
    fun applyBinaryOp(op: BinaryOp) {
        if (error != null) return

        if (justPressedEquals) {
            // After equals, use result as left operand for new chain
            justPressedEquals = false
            mutableTokens = mutableListOf()
        }

        if (pendingOp != null && inputtingNumber) {
            // Chain: evaluate pending operation first
            val result = evaluate(leftOperand!!, pendingOp!!, currentValue)
            if (result == null) return // error was set
            leftOperand = result
            currentValue = result
            updateDisplayFromBigDecimal(result)
        } else if (pendingOp != null && !inputtingNumber) {
            // Just changing operator
            mutableTokens.removeLastOrNull() // remove old operator token
        } else {
            leftOperand = currentValue
        }

        pendingOp = op
        inputtingNumber = false

        // Update tokens
        if (mutableTokens.isEmpty()) {
            mutableTokens.add(formatBigDecimal(leftOperand!!))
        }
        mutableTokens.add(opSymbol(op))
        expressionTokens = mutableTokens.toList()
    }

    // ── Unary operators ──────────────────────────────────────────────────

    /**
     * Apply a unary operator to the current display value immediately.
     *
     * - **SQUARE**: computes x².
     * - **SQRT**: computes √x using Newton's method; sets [CalcError.INVALID_INPUT] if x < 0.
     * - **RECIPROCAL**: computes 1/x; sets [CalcError.DIVIDE_BY_ZERO] if x = 0.
     * - **NEGATE**: flips the sign of x.
     * - **PERCENT**: Windows-style percent — behaviour depends on the pending binary operator.
     *
     * Expression tokens are updated with function notation (e.g. `"sqr("`, `"5"`, `")"`).
     *
     * @param op the unary operation to apply
     */
    fun applyUnaryOp(op: UnaryOp) {
        if (error != null) return

        val x = currentValue

        when (op) {
            UnaryOp.SQUARE -> {
                val result = x.multiply(x, MC)
                if (checkOverflow(result)) return
                val tokenValue = if (inputtingNumber || justPressedEquals) formatBigDecimal(x) else getLastValueToken()
                replaceCurrentValueTokens("sqr(", tokenValue, ")")
                currentValue = result
                updateDisplayFromBigDecimal(result)
                inputtingNumber = false
            }

            UnaryOp.SQRT -> {
                if (x.signum() < 0) {
                    error = CalcError.INVALID_INPUT
                    return
                }
                val result = babylonianSqrt(x)
                if (checkOverflow(result)) return
                val tokenValue = if (inputtingNumber || justPressedEquals) formatBigDecimal(x) else getLastValueToken()
                replaceCurrentValueTokens("√(", tokenValue, ")")
                currentValue = result
                updateDisplayFromBigDecimal(result)
                inputtingNumber = false
            }

            UnaryOp.RECIPROCAL -> {
                if (x.signum() == 0) {
                    error = CalcError.DIVIDE_BY_ZERO
                    return
                }
                val result = BigDecimal.ONE.divide(x, MC)
                if (checkOverflow(result)) return
                val tokenValue = if (inputtingNumber || justPressedEquals) formatBigDecimal(x) else getLastValueToken()
                replaceCurrentValueTokens("1/(", tokenValue, ")")
                currentValue = result
                updateDisplayFromBigDecimal(result)
                inputtingNumber = false
            }

            UnaryOp.NEGATE -> {
                val result = x.negate()
                currentValue = result
                if (inputtingNumber) {
                    // When inputting, toggle sign on the display string directly
                    displayValue = if (displayValue.startsWith("-")) {
                        displayValue.substring(1)
                    } else if (displayValue != "0") {
                        "-$displayValue"
                    } else {
                        displayValue
                    }
                } else {
                    updateDisplayFromBigDecimal(result)
                }
                val tokenValue = if (inputtingNumber || justPressedEquals) formatBigDecimal(x) else getLastValueToken()
                replaceCurrentValueTokens("negate(", tokenValue, ")")
                inputtingNumber = false
            }

            UnaryOp.PERCENT -> {
                val result: BigDecimal = if (pendingOp != null && leftOperand != null) {
                    when (pendingOp) {
                        BinaryOp.ADD, BinaryOp.SUBTRACT -> {
                            leftOperand!!.multiply(x, MC).divide(BigDecimal(100), MC)
                        }
                        BinaryOp.MULTIPLY, BinaryOp.DIVIDE -> {
                            x.divide(BigDecimal(100), MC)
                        }
                        else -> x.divide(BigDecimal(100), MC)
                    }
                } else {
                    BigDecimal.ZERO
                }
                if (checkOverflow(result)) return
                val tokenValue = formatBigDecimal(result)
                if (justPressedEquals) {
                    mutableTokens = mutableListOf(tokenValue)
                } else if (inputtingNumber || mutableTokens.isEmpty() || mutableTokens.last() in listOf("+", "−", "×", "÷")) {
                    mutableTokens.add(tokenValue)
                } else {
                    removeLastValueGroup()
                    mutableTokens.add(tokenValue)
                }
                expressionTokens = mutableTokens.toList()
                currentValue = result
                updateDisplayFromBigDecimal(result)
                inputtingNumber = false
            }
        }
        if (justPressedEquals) {
            justPressedEquals = false
        }
    }

    // ── Equals ───────────────────────────────────────────────────────────

    /**
     * Evaluate the pending binary operation (if any).
     *
     * - If a pending operation exists, computes `left op current` and displays the result.
     * - If no pending operation but a previous operation was recorded, repeats it
     *   (e.g. `5 + 3 = 8`, then `= 11`, then `= 14`).
     * - Each invocation appends tokens ending with `"="`.
     * - After equals, the next digit input starts a fresh number.
     */
    fun equals() {
        if (error != null) return

        if (pendingOp != null) {
            val right = currentValue
            lastOp = pendingOp
            lastOperand = right

            val result = evaluate(leftOperand!!, pendingOp!!, right)
            if (result == null) return // error was set

            // Build expression: leftTokens op right =
            if (inputtingNumber || mutableTokens.lastOrNull() in listOf("+", "−", "×", "÷")) {
                mutableTokens.add(formatBigDecimal(right))
            }
            mutableTokens.add("=")
            expressionTokens = mutableTokens.toList()

            currentValue = result
            updateDisplayFromBigDecimal(result)
            leftOperand = result
            pendingOp = null
            justPressedEquals = true
            inputtingNumber = false
            mutableTokens = mutableListOf()
        } else if (lastOp != null && lastOperand != null) {
            // Repeat last operation
            val result = evaluate(currentValue, lastOp!!, lastOperand!!)
            if (result == null) return // error was set

            mutableTokens = mutableListOf(
                formatBigDecimal(currentValue),
                opSymbol(lastOp!!),
                formatBigDecimal(lastOperand!!),
                "="
            )
            expressionTokens = mutableTokens.toList()

            currentValue = result
            updateDisplayFromBigDecimal(result)
            leftOperand = result
            justPressedEquals = true
            inputtingNumber = false
            mutableTokens = mutableListOf()
        }
    }

    // ── Memory ───────────────────────────────────────────────────────────

    /**
     * Store the current display value into the memory slot.
     */
    fun memoryStore() {
        if (error != null) return
        memory = currentValue
    }

    /**
     * Recall the memory value to the display.
     *
     * No-op if no value is stored in memory.
     */
    fun memoryRecall() {
        if (error != null) return
        val m = memory ?: return
        currentValue = m
        updateDisplayFromBigDecimal(m)
        inputtingNumber = false
        justPressedEquals = false
    }

    /**
     * Add the current display value to the memory slot.
     *
     * If no value is stored, the display value becomes the memory value.
     */
    fun memoryAdd() {
        if (error != null) return
        memory = (memory ?: BigDecimal.ZERO).add(currentValue, MC)
    }

    /**
     * Subtract the current display value from the memory slot.
     *
     * If no value is stored, the negated display value becomes the memory value.
     */
    fun memorySubtract() {
        if (error != null) return
        memory = (memory ?: BigDecimal.ZERO).subtract(currentValue, MC)
    }

    /**
     * Clear the memory slot. [hasMemory] will return `false` after this call.
     */
    fun memoryClear() {
        memory = null
    }

    /**
     * Load a raw numeric value (e.g. from history) into the display.
     *
     * Clears any error and resets input state so the loaded value can be used
     * as an operand for further calculations.
     */
    fun loadValue(rawValue: String) {
        val parsed = rawValue.toBigDecimalOrNull() ?: return
        error = null
        currentValue = parsed.stripTrailingZeros()
        updateDisplayFromBigDecimal(currentValue)
        inputtingNumber = false
        justPressedEquals = false
    }

    // ── Private helpers ──────────────────────────────────────────────────

    /**
     * Evaluate a binary operation: [left] [op] [right].
     *
     * @return the result, or `null` if an error occurred (error state is set).
     */
    private fun evaluate(left: BigDecimal, op: BinaryOp, right: BigDecimal): BigDecimal? {
        val result = when (op) {
            BinaryOp.ADD -> left.add(right, MC)
            BinaryOp.SUBTRACT -> left.subtract(right, MC)
            BinaryOp.MULTIPLY -> left.multiply(right, MC)
            BinaryOp.DIVIDE -> {
                if (right.signum() == 0) {
                    error = CalcError.DIVIDE_BY_ZERO
                    return null
                }
                left.divide(right, MC)
            }
        }
        if (checkOverflow(result)) return null
        return result
    }

    /**
     * Compute the square root of [x] using Newton's method (Babylonian algorithm).
     *
     * Iterates until the delta between successive approximations is less than 1e-32.
     * Handles zero (returns zero). Negative inputs should be caught by the caller.
     *
     * @param x a non-negative [BigDecimal]
     * @return the square root of [x]
     */
    private fun babylonianSqrt(x: BigDecimal): BigDecimal {
        if (x.signum() == 0) return BigDecimal.ZERO

        val two = BigDecimal(2)
        val relEpsilon = BigDecimal("1E-31")

        // Initial guess: use Double.sqrt when finite, otherwise scale 10^(exp/2)
        val doubleSqrt = Math.sqrt(x.toDouble())
        var guess = if (doubleSqrt.isFinite() && doubleSqrt > 0.0) {
            BigDecimal(doubleSqrt, MC)
        } else {
            val exp = x.precision() - x.scale() - 1
            BigDecimal.ONE.movePointRight(exp / 2)
        }

        repeat(200) {
            // next = (guess + x / guess) / 2
            val next = guess.add(x.divide(guess, MC), MC).divide(two, MC)
            if (next.compareTo(guess) == 0) {
                return next.stripTrailingZeros()
            }
            val relDelta = next.subtract(guess, MC).abs().divide(next, MC)
            if (relDelta < relEpsilon) {
                return next.stripTrailingZeros()
            }
            guess = next
        }
        return guess.stripTrailingZeros()
    }

    /**
     * Check if [value] exceeds representable limits.
     *
     * Sets [error] to [CalcError.OVERFLOW] if the unscaled value has more than 9999 digits
     * or the absolute scale exceeds 9999.
     *
     * @return `true` if overflow was detected
     */
    private fun checkOverflow(value: BigDecimal): Boolean {
        if (value.signum() == 0) return false
        val exponent = kotlin.math.abs(value.precision() - value.scale() - 1)
        if (exponent > OVERFLOW_DIGIT_LIMIT) {
            error = CalcError.OVERFLOW
            return true
        }
        return false
    }

    /**
     * Update [displayValue] from a [BigDecimal], stripping trailing zeros
     * and normalizing zero to `"0"`.
     */
    private fun updateDisplayFromBigDecimal(value: BigDecimal) {
        val stripped = value.stripTrailingZeros()
        displayValue = if (stripped.compareTo(BigDecimal.ZERO) == 0) {
            "0"
        } else {
            val plain = stripped.toPlainString()
            plain
        }
        currentValue = value.stripTrailingZeros()
    }

    /**
     * Format a [BigDecimal] as a plain string suitable for expression tokens.
     */
    private fun formatBigDecimal(value: BigDecimal): String {
        val stripped = value.stripTrailingZeros()
        return if (stripped.compareTo(BigDecimal.ZERO) == 0) {
            "0"
        } else {
            stripped.toPlainString()
        }
    }

    /**
     * Return the symbol string for a [BinaryOp].
     */
    private fun opSymbol(op: BinaryOp): String = when (op) {
        BinaryOp.ADD -> "+"
        BinaryOp.SUBTRACT -> "−"
        BinaryOp.MULTIPLY -> "×"
        BinaryOp.DIVIDE -> "÷"
    }

    /**
     * Get the last "value" portion from the token list (skipping the trailing operator if any).
     * This is used when wrapping the current value in a unary function notation.
     */
    private fun getLastValueToken(): String {
        // Find the value tokens at the end (could be a function like "sqr(", "5", ")")
        // For simplicity return the most recent non-operator token or group
        return formatBigDecimal(currentValue)
    }

    /**
     * Replace the current value's representation in the token list with
     * function notation, e.g. `"sqr("`, `"5"`, `")"`.
     *
     * If the user was inputting a number, that number hadn't been added to tokens yet.
     * If a unary was already applied (inputtingNumber=false), replace the last value group.
     */
    private fun replaceCurrentValueTokens(funcOpen: String, valueRepr: String, funcClose: String) {
        if (justPressedEquals) {
            // After equals, start fresh expression with unary on the result
            mutableTokens = mutableListOf(funcOpen, valueRepr, funcClose)
        } else if (inputtingNumber || mutableTokens.isEmpty() || mutableTokens.last() in listOf("+", "−", "×", "÷")) {
            // Number not yet in tokens; just add the function wrapper
            mutableTokens.add(funcOpen)
            mutableTokens.add(valueRepr)
            mutableTokens.add(funcClose)
        } else {
            // Replace the last value group (could itself be a function)
            // Find the last value section and wrap it
            val lastGroup = removeLastValueGroup()
            mutableTokens.add(funcOpen)
            mutableTokens.addAll(lastGroup)
            mutableTokens.add(funcClose)
        }
        expressionTokens = mutableTokens.toList()
    }

    /**
     * Remove and return the last "value group" from [mutableTokens].
     *
     * A value group is either:
     * - A single number token (e.g. `"5"`)
     * - A function group ending with `")"` including everything back to its matching open paren
     */
    private fun removeLastValueGroup(): List<String> {
        if (mutableTokens.isEmpty()) return listOf(formatBigDecimal(currentValue))

        val last = mutableTokens.last()
        if (last == ")") {
            // Find matching open paren by counting depth
            var depth = 0
            var startIdx = mutableTokens.size - 1
            for (i in mutableTokens.indices.reversed()) {
                val tok = mutableTokens[i]
                if (tok == ")") depth++
                if (tok.endsWith("(")) depth--
                if (depth == 0) {
                    startIdx = i
                    break
                }
            }
            val group = mutableTokens.subList(startIdx, mutableTokens.size).toList()
            repeat(mutableTokens.size - startIdx) { mutableTokens.removeLastOrNull() }
            return group
        } else {
            // Single value token
            mutableTokens.removeLastOrNull()
            return listOf(last)
        }
    }
}
