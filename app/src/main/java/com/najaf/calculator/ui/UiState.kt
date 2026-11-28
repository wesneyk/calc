package com.najaf.calculator.ui

import com.najaf.calculator.engine.CalcError

/**
 * Immutable UI state exposed by [CalculatorViewModel] to [MainActivity].
 */
data class UiState(
    val displayText: String = "0",
    val expressionTokens: List<String> = emptyList(),
    val error: CalcError? = null,
    val hasMemory: Boolean = false,
    val decimalSeparator: String = ".",
    val history: List<HistoryEntry> = emptyList(),
    val isHistoryOpen: Boolean = false
)
