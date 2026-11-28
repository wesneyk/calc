package com.najaf.calculator.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CalculatorEngineTest {

    private lateinit var engine: CalculatorEngine

    @Before
    fun setUp() {
        engine = CalculatorEngine()
    }

    private fun enterNumber(num: String) {
        for (ch in num) {
            when (ch) {
                '.' -> engine.appendDecimalPoint()
                '-' -> engine.applyUnaryOp(UnaryOp.NEGATE)
                else -> engine.appendDigit(ch)
            }
        }
    }

    // ── Basic arithmetic ─────────────────────────────────────────────────

    @Test
    fun addition() {
        enterNumber("2")
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("3")
        engine.equals()
        assertEquals("5", engine.displayValue)
        assertNull(engine.error)
    }

    @Test
    fun subtraction() {
        enterNumber("10")
        engine.applyBinaryOp(BinaryOp.SUBTRACT)
        enterNumber("4")
        engine.equals()
        assertEquals("6", engine.displayValue)
    }

    @Test
    fun multiplication() {
        enterNumber("3")
        engine.applyBinaryOp(BinaryOp.MULTIPLY)
        enterNumber("7")
        engine.equals()
        assertEquals("21", engine.displayValue)
    }

    @Test
    fun division() {
        enterNumber("15")
        engine.applyBinaryOp(BinaryOp.DIVIDE)
        enterNumber("3")
        engine.equals()
        assertEquals("5", engine.displayValue)
    }

    // ── Decimal exactness & division precision ───────────────────────────

    @Test
    fun decimalExactness() {
        enterNumber("0.1")
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("0.2")
        engine.equals()
        assertEquals("0.3", engine.displayValue)
    }

    @Test
    fun divisionPrecisionNonTerminating() {
        enterNumber("1")
        engine.applyBinaryOp(BinaryOp.DIVIDE)
        enterNumber("3")
        engine.equals()
        assertNull(engine.error)
        assertTrue(engine.displayValue.startsWith("0.333333"))
    }

    // ── Percentage (Windows-style) ───────────────────────────────────────

    @Test
    fun percentageInAdditionContext() {
        // 200 + 10% -> 10% means 20, 200 + 20 = 220
        enterNumber("200")
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("10")
        engine.applyUnaryOp(UnaryOp.PERCENT)
        assertEquals("20", engine.displayValue)
        engine.equals()
        assertEquals("220", engine.displayValue)
    }

    @Test
    fun percentageInMultiplicationContext() {
        // 50 × 20% -> 20% means 0.2, 50 × 0.2 = 10
        enterNumber("50")
        engine.applyBinaryOp(BinaryOp.MULTIPLY)
        enterNumber("20")
        engine.applyUnaryOp(UnaryOp.PERCENT)
        assertEquals("0.2", engine.displayValue)
        engine.equals()
        assertEquals("10", engine.displayValue)
    }

    @Test
    fun percentageInAdditionIncludesComputedValueInExpressionTokens() {
        enterNumber("200")
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("10")
        engine.applyUnaryOp(UnaryOp.PERCENT)
        assertEquals("20", engine.displayValue)
        assertEquals(listOf("200", "+", "20"), engine.expressionTokens)
        engine.equals()
        assertEquals("220", engine.displayValue)
        assertEquals(listOf("200", "+", "20", "="), engine.expressionTokens)
    }

    // ── Unary operations ─────────────────────────────────────────────────

    @Test
    fun square() {
        enterNumber("5")
        engine.applyUnaryOp(UnaryOp.SQUARE)
        assertEquals("25", engine.displayValue)
        assertEquals(listOf("sqr(", "5", ")"), engine.expressionTokens)
    }

    @Test
    fun squareRoot() {
        enterNumber("9")
        engine.applyUnaryOp(UnaryOp.SQRT)
        assertEquals("3", engine.displayValue)
        assertEquals(listOf("√(", "9", ")"), engine.expressionTokens)
    }

    @Test
    fun sqrtOfTwoTerminatesWithCorrectValue() {
        enterNumber("2")
        engine.applyUnaryOp(UnaryOp.SQRT)
        assertNull(engine.error)
        assertTrue(engine.displayValue.startsWith("1.414213562373095"))
    }

    @Test
    fun sqrtOfLargeNumberAboveDoubleMaxDoesNotCrash() {
        // 1e15 -> squared 5 times = 1e480 (> Double.MAX_VALUE ~1.8e308)
        enterNumber("1000000000000000")
        repeat(5) { engine.applyUnaryOp(UnaryOp.SQUARE) }
        assertNull(engine.error)

        engine.applyUnaryOp(UnaryOp.SQRT)
        assertNull(engine.error)
        assertEquals("1" + "0".repeat(240), engine.displayValue)
    }

    @Test
    fun reciprocal() {
        enterNumber("4")
        engine.applyUnaryOp(UnaryOp.RECIPROCAL)
        assertEquals("0.25", engine.displayValue)
        assertEquals(listOf("1/(", "4", ")"), engine.expressionTokens)
    }

    @Test
    fun negate() {
        enterNumber("5")
        engine.applyUnaryOp(UnaryOp.NEGATE)
        assertEquals("-5", engine.displayValue)
        engine.applyUnaryOp(UnaryOp.NEGATE)
        assertEquals("5", engine.displayValue)
    }

    // ── Chaining & repeat equals ─────────────────────────────────────────

    @Test
    fun chainingImmediateExecution() {
        // 2 + 3 × -> displays 5, then 4 = -> displays 20
        enterNumber("2")
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("3")
        engine.applyBinaryOp(BinaryOp.MULTIPLY)
        assertEquals("5", engine.displayValue)
        enterNumber("4")
        engine.equals()
        assertEquals("20", engine.displayValue)
    }

    @Test
    fun repeatEquals() {
        enterNumber("5")
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("3")
        engine.equals()
        assertEquals("8", engine.displayValue)
        engine.equals()
        assertEquals("11", engine.displayValue)
        engine.equals()
        assertEquals("14", engine.displayValue)
    }

    @Test
    fun afterEqualsDigitStartsFresh() {
        enterNumber("5")
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("3")
        engine.equals()
        assertEquals("8", engine.displayValue)
        engine.appendDigit('2')
        assertEquals("2", engine.displayValue)
    }

    @Test
    fun afterEqualsOperatorChains() {
        enterNumber("5")
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("3")
        engine.equals()
        assertEquals("8", engine.displayValue)
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("2")
        engine.equals()
        assertEquals("10", engine.displayValue)
    }

    @Test
    fun percentageInAdditionIncludesComputedValueInExpressionTokens() {
        enterNumber("200")
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("10")
        engine.applyUnaryOp(UnaryOp.PERCENT)
        assertEquals("20", engine.displayValue)
        assertEquals(listOf("200", "+", "20"), engine.expressionTokens)
        engine.equals()
        assertEquals("220", engine.displayValue)
        assertEquals(listOf("200", "+", "20", "="), engine.expressionTokens)
    }

    // ── Backspace, CE, C ─────────────────────────────────────────────────

    @Test
    fun backspace() {
        enterNumber("123")
        engine.backspace()
        assertEquals("12", engine.displayValue)
        engine.backspace()
        engine.backspace()
        assertEquals("0", engine.displayValue)
    }

    @Test
    fun clearEntryPreservesPendingOp() {
        enterNumber("5")
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("3")
        engine.clearEntry()
        assertEquals("0", engine.displayValue)
        engine.equals()
        assertEquals("5", engine.displayValue)
    }

    @Test
    fun clearAllResetsEverything() {
        enterNumber("5")
        engine.applyBinaryOp(BinaryOp.ADD)
        enterNumber("3")
        engine.clearAll()
        assertEquals("0", engine.displayValue)
        assertTrue(engine.expressionTokens.isEmpty())
        engine.equals()
        assertEquals("0", engine.displayValue)
    }

    // ── Errors ───────────────────────────────────────────────────────────

    @Test
    fun divideByZeroSetsError() {
        enterNumber("1")
        engine.applyBinaryOp(BinaryOp.DIVIDE)
        enterNumber("0")
        engine.equals()
        assertEquals(CalcError.DIVIDE_BY_ZERO, engine.error)
    }

    @Test
    fun reciprocalOfZeroSetsDivideByZero() {
        engine.applyUnaryOp(UnaryOp.RECIPROCAL)
        assertEquals(CalcError.DIVIDE_BY_ZERO, engine.error)
    }

    @Test
    fun sqrtOfNegativeSetsInvalidInput() {
        enterNumber("1")
        engine.applyUnaryOp(UnaryOp.NEGATE)
        engine.applyUnaryOp(UnaryOp.SQRT)
        assertEquals(CalcError.INVALID_INPUT, engine.error)
    }

    @Test
    fun errorClearedByClearAllAndDigit() {
        engine.applyUnaryOp(UnaryOp.RECIPROCAL)
        assertEquals(CalcError.DIVIDE_BY_ZERO, engine.error)
        engine.clearAll()
        assertNull(engine.error)
        assertEquals("0", engine.displayValue)

        engine.applyUnaryOp(UnaryOp.RECIPROCAL)
        assertEquals(CalcError.DIVIDE_BY_ZERO, engine.error)
        engine.appendDigit('5')
        assertNull(engine.error)
        assertEquals("5", engine.displayValue)
    }

    // ── 16-digit input limit ─────────────────────────────────────────────

    @Test
    fun inputCappedAt16Digits() {
        repeat(16) { engine.appendDigit('1') }
        assertEquals("1111111111111111", engine.displayValue)
        engine.appendDigit('9')
        assertEquals("1111111111111111", engine.displayValue)
    }

    // ── Long results & overflow ──────────────────────────────────────────

    @Test
    fun largeResultBelowOverflowLimitDoesNotOverflow() {
        // 10^10 * 10^10 = 10^20 (21 digits, well within exponent 9999)
        enterNumber("10000000000")
        engine.applyBinaryOp(BinaryOp.MULTIPLY)
        enterNumber("10000000000")
        engine.equals()
        assertNull(engine.error)
        assertEquals("100000000000000000000", engine.displayValue)
    }

    @Test
    fun exponentExceeding9999TriggersOverflow() {
        // Repeatedly squaring 1e10: 1e10 -> 1e20 -> 1e40 -> ... -> > 1e9999
        enterNumber("10000000000")
        var overflowed = false
        for (i in 1..15) {
            engine.applyUnaryOp(UnaryOp.SQUARE)
            if (engine.error == CalcError.OVERFLOW) {
                overflowed = true
                break
            }
        }
        assertTrue(overflowed)
        assertEquals(CalcError.OVERFLOW, engine.error)
    }

    // ── Memory ───────────────────────────────────────────────────────────

    @Test
    fun memoryOperations() {
        assertFalse(engine.hasMemory)
        enterNumber("10")
        engine.memoryStore()
        assertTrue(engine.hasMemory)

        engine.clearAll()
        assertEquals("0", engine.displayValue)
        engine.memoryRecall()
        assertEquals("10", engine.displayValue)

        enterNumber("5")
        engine.memoryAdd()
        engine.memoryRecall()
        assertEquals("15", engine.displayValue)

        engine.clearEntry()
        enterNumber("3")
        engine.memorySubtract()
        engine.memoryRecall()
        assertEquals("12", engine.displayValue)

        engine.memoryClear()
        assertFalse(engine.hasMemory)
    }

    @Test
    fun memoryRecallInBinaryOpIncludesRecalledValueInExpressionTokens() {
        enterNumber("3")
        engine.memoryStore()
        engine.clearAll()

        enterNumber("5")
        engine.applyBinaryOp(BinaryOp.ADD)
        engine.memoryRecall()
        engine.equals()
        assertEquals("8", engine.displayValue)
        assertEquals(listOf("5", "+", "3", "="), engine.expressionTokens)
    }

    @Test
    fun loadValueInBinaryOpIncludesLoadedValueInExpressionTokens() {
        enterNumber("5")
        engine.applyBinaryOp(BinaryOp.ADD)
        engine.loadValue("10")
        engine.equals()
        assertEquals("15", engine.displayValue)
        assertEquals(listOf("5", "+", "10", "="), engine.expressionTokens)
    }
}
