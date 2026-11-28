package com.najaf.calculator.ui

import androidx.lifecycle.ViewModel
import com.najaf.calculator.engine.BinaryOp
import com.najaf.calculator.engine.CalculatorEngine
import com.najaf.calculator.engine.NumberFormatter
import com.najaf.calculator.engine.UnaryOp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

/**
 * ViewModel bridging [CalculatorEngine] and [NumberFormatter] to [MainActivity].
 *
 * Holds the runtime calculation history in memory and exposes an immutable [UiState]
 * via [StateFlow].
 */
class CalculatorViewModel : ViewModel() {

    private val engine = CalculatorEngine()
    private val formatter: NumberFormatter
        get() = NumberFormatter(Locale.getDefault())

    private val _uiState = MutableStateFlow(
        UiState(
            displayText = formatter.format(engine.displayValue),
            decimalSeparator = formatter.decimalSeparator()
        )
    )
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun onDigit(digit: Char) {
        engine.appendDigit(digit)
        syncState()
    }

    fun onDecimalPoint() {
        engine.appendDecimalPoint()
        syncState()
    }

    fun onBackspace() {
        engine.backspace()
        syncState()
    }

    fun onClearEntry() {
        engine.clearEntry()
        syncState()
    }

    fun onClearAll() {
        engine.clearAll()
        syncState()
    }

    fun onBinaryOp(op: BinaryOp) {
        engine.applyBinaryOp(op)
        syncState()
    }

    fun onUnaryOp(op: UnaryOp) {
        engine.applyUnaryOp(op)
        syncState()
    }

    fun onEquals() {
        engine.equals()
        val shouldRecord = engine.error == null && engine.expressionTokens.lastOrNull() == "="
        if (shouldRecord) {
            val entry = HistoryEntry(
                expressionTokens = engine.expressionTokens,
                rawResult = engine.displayValue,
                formattedResult = formatter.format(engine.displayValue)
            )
            _uiState.update { current ->
                current.copy(history = listOf(entry) + current.history)
            }
        }
        syncState()
    }

    fun onMemoryStore() {
        engine.memoryStore()
        syncState()
    }

    fun onMemoryRecall() {
        engine.memoryRecall()
        syncState()
    }

    fun onMemoryAdd() {
        engine.memoryAdd()
        syncState()
    }

    fun onMemorySubtract() {
        engine.memorySubtract()
        syncState()
    }

    fun onMemoryClear() {
        engine.memoryClear()
        syncState()
    }

    fun toggleHistory() {
        _uiState.update { it.copy(isHistoryOpen = !it.isHistoryOpen) }
    }

    fun closeHistory() {
        _uiState.update { it.copy(isHistoryOpen = false) }
    }

    fun clearHistory() {
        _uiState.update { it.copy(history = emptyList()) }
    }

    fun onHistoryEntryClicked(entry: HistoryEntry) {
        engine.loadValue(entry.rawResult)
        _uiState.update { it.copy(isHistoryOpen = false) }
        syncState()
    }

    private fun syncState() {
        val fmt = formatter
        _uiState.update { current ->
            current.copy(
                displayText = fmt.format(engine.displayValue),
                expressionTokens = engine.expressionTokens,
                error = engine.error,
                hasMemory = engine.hasMemory,
                decimalSeparator = fmt.decimalSeparator()
            )
        }
    }
}
