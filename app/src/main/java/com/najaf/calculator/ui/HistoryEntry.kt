package com.najaf.calculator.ui

/**
 * Represents a single completed calculation in the runtime history.
 *
 * @property expressionTokens the raw engine tokens (e.g. `["12", "+", "8", "="]`)
 * @property rawResult the unformatted engine result string (used when loading back into the engine)
 * @property formattedResult the locale-formatted result string for display
 */
data class HistoryEntry(
    val expressionTokens: List<String>,
    val rawResult: String,
    val formattedResult: String
)
