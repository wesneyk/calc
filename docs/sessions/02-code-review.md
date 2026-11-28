# Session 02: Code Review

- **Session Name:** 02-code-review
- **Date:** 2026-11-28
- **Model Used:** Gemini 4 Hydrogen (Medium)

---

## User Messages (Verbatim, in Order)

### Message 1
> You are a senior Android code reviewer. Perform a code review of this Android calculator project (Kotlin, View-based XML, ViewModel + StateFlow). Do NOT change any code yet.
>
> Review the whole app/src (main and test): correctness of the calculation engine and edge cases, architecture and separation of concerns, state handling in the ViewModel/Activity, lifecycle issues, localization compliance (no hard-coded user-visible text), resource/XML quality, performance, readability, and unit test coverage.
>
> Output a prioritized list of findings (Critical / High / Medium / Low). For each: file, line(s), the problem, why it matters, and the suggested fix. At the end, name the TWO highest-priority findings you recommend implementing and wait for my confirmation before changing anything.

### Message 2
> Confirmed: implement exactly findings #1 and #2, nothing else.
>
> For each fix:
> 1. First add unit tests that reproduce the bug (e.g. √2 terminates with the correct value, √ of a number > 1e308 does not crash; "200 + 10 % =" produces the expression "200 + 20 =" and result 220 in history; "5 + MR =" includes the recalled value in the expression).
> 2. Then implement the fix in CalculatorEngine.kt.
> 3. Keep the changes minimal and do not touch other files except the test files.
>
> When done, list the changed lines and the new tests. Don't run Gradle — I will run the tests in Android Studio.

### Message 3
> This session is finished. Save a log of this whole session to docs/sessions/02-code-review.md with:
> 1. Session name, date and model used.
> 2. EVERY message I sent, quoted verbatim and in order.
> 3. The full prioritized list of review findings (Critical/High/Medium/Low) in short form.
> 4. The two findings that were implemented, why they were chosen, the changed lines, and the new unit tests.
> Do not change any other files.

---

## Prioritized Review Findings (Short Form)

### Critical
1. **`babylonianSqrt` crash & infinite loop** (`CalculatorEngine.kt:552-573`): `BigDecimal(Math.sqrt(x.toDouble()), MC)` throws `NumberFormatException` for `x > Double.MAX_VALUE` (~1.8e308), and the fixed `1E-32` delta in `while (true)` can oscillate infinitely at 32-digit precision (e.g., `√2`, large numbers).

### High
2. **Missing expression tokens for `PERCENT`, `memoryRecall()`, and `loadValue()`** (`CalculatorEngine.kt:370-392, 418-420, 468-475, 510-517`): `PERCENT` did not update `mutableTokens`, and `equals()` only appended the right operand when `inputtingNumber` was `true`, dropping operands after `%`, `MR`, or history load.
3. **`NEGATE` ends input prematurely & dead `backspace()` branch** (`CalculatorEngine.kt:193-198, 350-368`): `NEGATE` set `inputtingNumber = false`, preventing further digit entry or backspace after toggling sign; `backspace()` had an unreachable `justPressedEquals` branch.
4. **Double `_uiState` update in `onEquals()`** (`CalculatorViewModel.kt:69-83`): Updates `_uiState` once for history and again in `syncState()`, causing redundant UI renders.
5. **Stale locale formatting in `UiState` & split formatting responsibility** (`CalculatorViewModel.kt:23-31`, `MainActivity.kt:254-259`): ViewModel caches `Locale.getDefault()` formatting in `UiState` while `MainActivity` separately instantiates `NumberFormatter` for expression tokens.
6. **Incomplete unit test coverage** (`CalculatorEngineTest.kt`, `NumberFormatterTest.kt`): `CalculatorViewModel` has 0 tests; `CalculatorEngineTest` and `NumberFormatterTest` lacked edge-case tests for `√2`, `√(>1e308)`, `PERCENT` expressions, `MR`/`loadValue` expressions, trailing decimal points, and negative-exponent scientific notation.

### Medium
7. **`HistoryAdapter` calls `notifyDataSetChanged()` on every state update** (`MainActivity.kt:210, 305-315`): Rebinds all visible items on every button press; should use `ListAdapter` with `DiffUtil`.
8. **History panel animation race condition** (`MainActivity.kt:222-252`): Rapid toggling does not cancel in-flight `ViewPropertyAnimator`s or `post` callbacks, allowing a closing `withEndAction` to hide a newly opened panel.
9. **Per-call `DecimalFormat` / `DecimalFormatSymbols` allocation** (`NumberFormatter.kt:24-25, 60-63`): Re-instantiates formatter and symbols on every `format()` call.
10. **`NumberFormatter.format("-0.")` drops the minus sign** (`NumberFormatter.kt:40-45`): Returns `"0."` instead of `"-0."` when `bd` compares equal to zero.
11. **Non-functional placeholder buttons** (`activity_main.xml:19-46, 156-163`): `btnMenu` and `btnKeepOnTop` are enabled with no click listeners; `btnMDropdown` is permanently disabled.
12. **Redundant attributes & mixed line endings in `activity_main.xml`** (`activity_main.xml:194-565`): All 24 keypad buttons duplicate `textSize`, `strokeColor`, and `strokeWidth` already defined in `styles.xml`, with mixed CRLF/LF line endings.

### Low
13. **Unused variable `digitCount`** (`CalculatorEngine.kt:137`): Computed in `appendDigit` and never read.
14. **Missing TalkBack `contentDescription` on symbolic/memory buttons** (`activity_main.xml:116-164, 259-303`): Symbolic math and memory buttons lack descriptive accessibility labels.
15. **Portrait-only lock** (`AndroidManifest.xml:17`): `android:screenOrientation="portrait"` prevents landscape and large-screen adaptation.

---

## Implemented Findings

### Selected Findings & Rationale
1. **Finding #1 (`babylonianSqrt` crash & infinite loop):** Highest severity — prevents app freezes/ANRs on `√2` and crashes on numbers exceeding `Double.MAX_VALUE`.
2. **Finding #2 (Missing expression tokens for `PERCENT`, `memoryRecall()`, and `loadValue()`):** Fixes broken expression strings and history entries in core calculator flows (`200 + 10 % =`, `5 + MR =`, and history recall).

### Changed Lines (`CalculatorEngine.kt`)
- `app/src/main/java/com/najaf/calculator/engine/CalculatorEngine.kt`:
  - **Lines 385–394:** Updated `UnaryOp.PERCENT` to record the computed percentage token in `mutableTokens` and `expressionTokens` (handling `justPressedEquals`, pending operator, and repeated `%`).
  - **Lines 400–402:** Cleared `justPressedEquals` for all unary operations including `PERCENT`.
  - **Lines 428–430:** Updated `equals()` to append `formatBigDecimal(right)` when `inputtingNumber` is `true` or `mutableTokens.lastOrNull()` is a binary operator (`+`, `−`, `×`, `÷`).
  - **Lines 562–590:** Updated `babylonianSqrt` to guard `Math.sqrt(x.toDouble())` with `isFinite() && > 0.0` (falling back to `10^(exp/2)`), check `next.compareTo(guess) == 0` and relative delta `< 1E-31`, and cap iterations with `repeat(200)`.

### New Unit Tests (`CalculatorEngineTest.kt`)
- `app/src/test/java/com/najaf/calculator/engine/CalculatorEngineTest.kt`:
  - **Lines 115–126:** `percentageInAdditionIncludesComputedValueInExpressionTokens`
  - **Lines 146–152:** `sqrtOfTwoTerminatesWithCorrectValue`
  - **Lines 154–164:** `sqrtOfLargeNumberAboveDoubleMaxDoesNotCrash`
  - **Lines 391–403:** `memoryRecallInBinaryOpIncludesRecalledValueInExpressionTokens`
  - **Lines 405–413:** `loadValueInBinaryOpIncludesLoadedValueInExpressionTokens`
