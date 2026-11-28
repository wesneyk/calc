# MADT Lab #4 — Calculator App: AI Sessions Summary

- **Author:** Najaf Aliyev
- **Date:** 2026-11-28
- **GitHub Repository:** [https://github.com/wesneyk/calc](https://github.com/wesneyk/calc)

---

## Sessions Overview

| # | Session Name | Purpose | Model(s) Used |
|---|---|---|---|
| 1 | `01-code-generation` | Requirements interview (`/grill-me`), implementation planning, full app & unit test generation, and post-testing UI/layout bug fixes | Claude Opus 4.6 (Thinking) → Claude Sonnet 4.6 (Thinking) → Gemini 4 Hydrogen (Medium) |
| 2 | `02-code-review` | Senior Android code review of `app/src` (main + test) and implementation of the top 2 highest-priority fixes with reproducing tests | Gemini 4 Hydrogen (Medium) |
| 3 | `03-documentation` | Creation of user- and reviewer-facing `README.md` grounded in the actual source code | Gemini 4 Hydrogen (Medium) |
| 4 | `04-github` | Git initialization, `.gitignore` verification, initial commit, and publishing to GitHub (`wesneyk/calc`) | Gemini 4 Hydrogen (Medium) |

---

## Session Details

### Session 01 — `01-code-generation`

- **Goal:** Build a Windows 11 Standard-mode Android calculator app (light theme) from scratch with a pure Kotlin calculation engine, ViewModel + StateFlow, localized UI (`en` and `lt`), runtime history overlay, and unit tests.

- **My Input (Key Prompts & Decisions):**
  - **Initial request (`/grill-me`)** defining the UI, operations, history, and technical constraints:
    > /grill-me 
    > I want to build an Android calculator app in THIS project (Kotlin + Jetpack Compose, created from the Android Studio "Empty Activity" template). Do not write any code until the grilling is finished and I approve the implementation plan. Attached are two design images that the app must match.
    > ...
    > **The calculation logic must be implemented from scratch in its own Kotlin class with no Android dependencies. NO third-party math or expression-parsing libraries.**
    > **All text on buttons and in the UI must be localizable: nothing hard-coded in Kotlin, everything in res/values/strings.xml. Add one extra translation (values-lt) to prove it.**
    > ...
    > **Add unit tests for the calculator engine.**
    > **Portrait orientation only. Keep the existing Gradle setup unless a change is really needed.**

  - **Key `/grill-me` decisions:**
    - **UI framework (Q1):**
      > **Keep the View-based setup and build the UI with XML instead of Compose**
    - **Architecture & State (Q2–Q3):**
      > **(Recommended) ViewModel from AndroidX (already close to available via activity-ktx) — clean lifecycle-aware separation**
      > **(Recommended) StateFlow — modern, Kotlin-idiomatic, works well with lifecycleScope**
    - **Arithmetic & Square Root (Q4):**
      > **BigDecimal (java.math is the standard library, not a third-party library). Two requirements: 1) Do NOT use BigDecimal.sqrt() — it requires API 33 and our minSdk is 24. Implement square root yourself (Newton's method) inside the engine. 2) Always divide with a MathContext (e.g. 32 digits, HALF_UP) so 1 ÷ 3 doesn't throw ArithmeticException; strip trailing zeros when displaying.**
    - **Evaluation model & Memory (Q5–Q6):**
      > **(Recommended) Immediate execution (like Windows Calculator) — evaluate as soon as an operator is pressed, chain results**
      > **Simple single-value memory: MS stores the current value, MR recalls it, M+ / M− add/subtract the current value to/from memory, MC clears it. MC and MR are greyed out (disabled) when memory is empty, exactly like in the design. M▾ (memory list) is visible but disabled — no dropdown needed.**
    - **History overlay (Q7):**
      > **Match design image 2: the history panel is an overlay that covers the keypad area (everything below the display/memory row), sliding up from the bottom. The display above stays visible but dimmed with a grey scrim. Entries are right-aligned: expression in small grey text (e.g. "12 + 8 =") with the result in large bold text below, newest first. Trash icon in the bottom-right corner clears the history. Show "There's no history yet" when empty. Tapping the clock icon again, the scrim, or the system Back button closes the panel. Tapping an entry loads its result into the display. Implement it as a simple FrameLayout overlay, no extra dependencies.**
    - **Error handling & Localization boundary (Q8, Q22):**
      > **Like Windows Calculator: show a specific message in the result display — "Cannot divide by zero", "Invalid input" (sqrt of negative, 1/0), "Overflow". While in error state, operator/function buttons are disabled; C, CE, backspace or typing a digit resets the calculator. All error messages must come from strings.xml (localizable), not hard-coded.**
      > **Option 1, with one rule: the engine is pure Kotlin and must NOT contain any user-visible text. It returns error codes (enum: DIVIDE_BY_ZERO, INVALID_INPUT, OVERFLOW) and expression tokens (e.g. Unary(SQRT, "9")); the Activity maps them to strings.xml.**
    - **Formatting, Theme & Layout (Q12, Q14, Q17–Q18, Q23, Q25):**
      > **Use device-locale grouping and decimal separator, but ONLY for display formatting: internally the engine always stores numbers as plain strings with "." and no grouping. The decimal-point button label must show the locale's decimal separator (e.g. "," in Lithuanian). Add unit tests for formatting in en and lt locales.**
      > **Light theme only. Use a Light (not DayNight) MaterialComponents NoActionBar theme and remove or override values-night/themes.xml, so the app stays light even when the device/emulator is in dark mode. All colors in colors.xml.**
      > **Use the framework android.widget.GridLayout (built into Android, no new dependency): 6 rows x 4 columns, every button with layout_width/height = 0dp and layout_columnWeight = layout_rowWeight = 1, small 2dp margins so buttons look like separate rounded tiles like in the design.**
      > **Use MaterialButton from Material Components — built-in rounded corners and ripple, style via theme attributes**
      > **Yes, light bars with dark icons. Keep edge-to-edge ... apply system bar insets as padding on the root view so nothing is hidden under the bars, and set dark icons via WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars/NavigationBars = true.**
      > **Check the AGP version in gradle/libs.versions.toml first. AGP 9.x has built-in Kotlin support, and applying org.jetbrains.kotlin.android on AGP 9 causes a build error — so if AGP is 9.x, do NOT add the plugin.**

  - **Plan feedback & follow-up requests:**
    > Plan looks good. Please apply these changes before implementing:
    > 1. **Button styling conflict: MaterialButton ignores android:background, so do NOT create bg_button_digit/function/equals.xml shape drawables. Instead use three MaterialButton styles in themes/styles.xml with app:backgroundTint pointing to color state lists in res/color/ (normal + pressed), app:cornerRadius="4dp", insetTop/insetBottom = 0dp, no elevation.**
    > 2. **Colors to match Windows 11 more closely: equals button #005FB8 (not #0078D4), function buttons #F9F9F9, digit buttons #FFFFFF, keep background #F3F3F3.**
    > 3. **Long results: results with more than 16 significant digits are shown in scientific notation (e.g. 1.234567890123457e+20); OVERFLOW only when the exponent exceeds 9999. Add tests for this.**
    > 4. **NumberFormatter test for Lithuanian: the grouping separator in lt is a non-breaking space, not a regular space. Build expected values from DecimalFormatSymbols.getInstance(locale) instead of hard-coding "1 234 567,89". Use Locale.forLanguageTag("lt") instead of the deprecated Locale("lt") constructor.**
    > 5. **RecyclerView: declare androidx.recyclerview explicitly in the version catalog instead of relying on the transitive dependency from Material.**
    > 6. **Add the small decorative "keep on top" icon (ic_keep_on_top.xml) right after the "Standard" title, as in the design.**

    > The previous run failed because of an AI credits error. Continue implementing the approved Implementation Plan (the latest version with all 6 changes). First check which files, if any, were already created or modified and continue from there. **Work sequentially, step by step in the plan's implementation order — do NOT use parallel swarm workers.**

    > The Gradle test task hung for 14 minutes with an empty log, so I stopped it. **Don't run Gradle from the terminal anymore — I will build and run tests in Android Studio myself and send you the errors.** Now just verify by reading the files that everything from the plan's "Files Created / Modified" list exists...

    > The app builds and runs. Fix these issues:
    > 1. **MaterialButton makes all labels uppercase ("1/X", "X²", "√X") — set textAllCaps=false in all button styles so labels show exactly as in the design: "1/x", "x²", "²√x".**
    > 2. **Button text is too small: digits ~20sp, operators/functions ~16sp, memory row ~12sp.**
    > 3. **Hard-coded text in activity_main.xml ... Move EVERY android:text and contentDescription in all layouts to strings.xml (and values-lt/strings.xml).**
    > 4. **Digit buttons and function buttons look almost the same — make the difference visible like in the design (digits #FFFFFF, functions #F9F9F9 on background #F3F3F3, add a subtle 1dp #E5E5E5 stroke to all buttons).**
    > 5. **Then fix all remaining Android Lint errors and warnings in the layouts and resources (missing translations, accessibility, etc.).**

    > Not fixed yet — I rebuilt and checked:
    > 1. activity_main.xml STILL has hard-coded text: line 138 android:text="M+", line 146 android:text="M-" ...
    > 2. Button text size did not change on the device — digits still look ~12sp. ...
    > 3. The 1dp #E5E5E5 stroke is not visible on the buttons. Make sure strokeColor/strokeWidth are actually applied (MaterialButton needs app:strokeColor and app:strokeWidth).

    > Bug found after testing: **when I tap the history (clock) icon, the history panel does NOT appear. Instead the keypad breaks: the first row (%, CE, C, ⌫) stretches to fill the whole keypad area and the other 5 rows disappear.** ...

    > **Your fix made it worse: now the keypad is completely gone. Right after launch, the whole area below the memory row is empty — no buttons at all (before I even tap the history icon). Also Android Studio lint warnings jumped from 25 to 62 in activity_main.xml.** ...

- **What the AI Did:**
  - Inspected the project template (discovered it was View-based XML with AGP 9.x, not Compose) and conducted a 26-question `/grill-me` interview, producing `implementation-plan.md`.
  - After hitting `RESOURCE_EXHAUSTED` (429) on parallel swarm workers, continued sequentially on Gemini 4 Hydrogen: updated `gradle/libs.versions.toml`, `app/build.gradle.kts`, `AndroidManifest.xml`, and `themes.xml`.
  - Implemented `CalculatorEngine.kt`, `NumberFormatter.kt`, `CalculatorViewModel.kt`, `UiState.kt`, `HistoryEntry.kt`, `ui/MainActivity.kt`, `activity_main.xml`, `item_history.xml`, custom vector drawables, color state lists, `styles.xml`, `colors.xml`, `strings.xml`, `values-lt/strings.xml`, `CalculatorEngineTest.kt`, and `NumberFormatterTest.kt` (removing `values-night/` and old `MainActivity.kt`).
  - Fixed `MaterialButton` uppercase (`textAllCaps="false"`), explicit button `textSize` (`20sp`/`16sp`), `1dp` `#E5E5E5` stroke (`app:strokeColor`/`app:strokeWidth`), and Android Lint warnings.
  - Diagnosed and fixed the history panel & keypad layout collapse in `activity_main.xml` and `MainActivity.kt`.

- **Result:** A complete, localized, light-themed Android calculator app matching the Windows 11 Standard Calculator design with working arithmetic, memory, sliding history overlay, and JUnit 4 tests.

---

### Session 02 — `02-code-review`

- **Goal:** Perform a thorough senior-level Android code review of `app/src` (main and test) without changing code first, then implement only the two highest-priority fixes with reproducing unit tests.

- **My Input:**
  > You are a senior Android code reviewer. Perform a code review of this Android calculator project (Kotlin, View-based XML, ViewModel + StateFlow). **Do NOT change any code yet.**
  > Review the whole app/src (main and test): correctness of the calculation engine and edge cases, architecture and separation of concerns, state handling in the ViewModel/Activity, lifecycle issues, localization compliance (no hard-coded user-visible text), resource/XML quality, performance, readability, and unit test coverage.
  > **Output a prioritized list of findings (Critical / High / Medium / Low). For each: file, line(s), the problem, why it matters, and the suggested fix. At the end, name the TWO highest-priority findings you recommend implementing and wait for my confirmation before changing anything.**

  > **Confirmed: implement exactly findings #1 and #2, nothing else.**
  > For each fix:
  > 1. **First add unit tests that reproduce the bug** (e.g. √2 terminates with the correct value, √ of a number > 1e308 does not crash; "200 + 10 % =" produces the expression "200 + 20 =" and result 220 in history; "5 + MR =" includes the recalled value in the expression).
  > 2. **Then implement the fix in CalculatorEngine.kt.**
  > 3. **Keep the changes minimal and do not touch other files except the test files.**
  > When done, list the changed lines and the new tests. Don't run Gradle — I will run the tests in Android Studio.

- **What the AI Did:**
  - Reviewed all main and test source files and produced a prioritized list of 15 findings across Critical, High, Medium, and Low severities.
  - Added 5 reproducing unit tests in `CalculatorEngineTest.kt` (`percentageInAdditionIncludesComputedValueInExpressionTokens`, `sqrtOfTwoTerminatesWithCorrectValue`, `sqrtOfLargeNumberAboveDoubleMaxDoesNotCrash`, `memoryRecallInBinaryOpIncludesRecalledValueInExpressionTokens`, `loadValueInBinaryOpIncludesLoadedValueInExpressionTokens`).
  - Implemented minimal fixes for Findings #1 and #2 in `CalculatorEngine.kt`.

- **Result:** Critical `babylonianSqrt` crash/infinite-loop bug and High missing expression tokens bug (`PERCENT`, `memoryRecall()`, `loadValue()`) were fixed and covered by unit tests without touching unrelated files.

---

### Session 03 — `03-documentation`

- **Goal:** Create `README.md` in the repository root for end users and reviewers, accurately reflecting the real implementation.

- **My Input:**
  > Create user documentation for this project: a README.md in the repository root. It will be shown as the GitHub repository description, so write it for end users and reviewers. **Do NOT change any other files.**
  > Include:
  > 1. Title "Calculator" and a one-paragraph description (Android calculator styled after the Windows 11 Calculator, Standard mode).
  > 2. Screenshots section referencing docs/screenshots/main.png and docs/screenshots/history.png.
  > 3. Features: all operations (+, −, ×, ÷, %, 1/x, x², ²√x), editing (⌫, CE, C, +/−), single-value memory (MC, MR, M+, M−, MS), runtime calculation history, error messages, locale-aware number formatting.
  > 4. "How to use" — a table explaining every button, plus examples: "12 + 8 =", "200 + 10 % =", chaining and repeated "=".
  > 5. Localization: all UI text in res/values/strings.xml, Lithuanian translation in values-lt, and how to add a new language.
  > 6. Technical overview: Kotlin, View-based XML, ViewModel + StateFlow, calculation engine written from scratch with BigDecimal (no third-party math libraries), Newton's method square root; short project structure tree.
  > 7. Requirements and how to build/run (Android Studio, minSdk 24) and how to run unit tests.
  > 8. Development process: built with Google Antigravity (code generation via /grill-me, separate AI sessions for code review, documentation and GitHub), session logs in docs/sessions/.
  > 9. Author: Najaf Aliyev.
  > **Read the actual source code so everything in the README matches the real implementation.**

- **What the AI Did:**
  - Read `CalculatorEngine.kt`, `NumberFormatter.kt`, `CalculatorViewModel.kt`, `MainActivity.kt`, `UiState.kt`, `HistoryEntry.kt`, `AndroidManifest.xml`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `strings.xml`, `values-lt/strings.xml`, and `docs/sessions/`.
  - Wrote `README.md` covering all 9 requested sections accurately, without modifying any other files.

- **Result:** Complete `README.md` ready to serve as the GitHub repository front page.

---

### Session 04 — `04-github`

- **Goal:** Initialize Git, commit the project, and publish it to the GitHub repository `wesneyk/calc`.

- **My Input:**
  > Publish this project to my GitHub repository
  *(Interactive selection: `Push to existing empty repository wesneyk/calc (Recommended)`)*
  > https://github.com/wesneyk/calc

- **What the AI Did:**
  - Checked `git` and `gh` CLI status (`gh auth status` authenticated as `wesneyk`), verified `wesneyk/calc` was an empty public repository, and checked Git author config.
  - Initialized the repo with `git init -b main`, verified `.gitignore` via `git status -u`, committed all 60 project files (`f7f96d7` — `Initial commit: Android Calculator app`), added `origin`, and pushed to `main`.
  - Later committed `docs/sessions/04-github.md` (`Add GitHub session log`) and pushed to `main`.

- **Result:** Project published to [https://github.com/wesneyk/calc](https://github.com/wesneyk/calc) on branch `main`, tracking `origin/main`.

---

## Code Review: Findings & Implemented Fixes

### Full List of Findings (15 Total)

- **Critical**
  1. **`babylonianSqrt` crash & infinite loop** (`CalculatorEngine.kt:552-573`): `BigDecimal(Math.sqrt(x.toDouble()), MC)` throws `NumberFormatException` for `x > Double.MAX_VALUE` (~1.8e308), and the fixed `1E-32` delta in `while (true)` can oscillate infinitely at 32-digit precision (e.g., `√2`, large numbers).
- **High**
  2. **Missing expression tokens for `PERCENT`, `memoryRecall()`, and `loadValue()`** (`CalculatorEngine.kt:370-392, 418-420, 468-475, 510-517`): `PERCENT` did not update `mutableTokens`, and `equals()` only appended the right operand when `inputtingNumber` was `true`, dropping operands after `%`, `MR`, or history load.
  3. **`NEGATE` ends input prematurely & dead `backspace()` branch** (`CalculatorEngine.kt:193-198, 350-368`): `NEGATE` set `inputtingNumber = false`, preventing further digit entry or backspace; `backspace()` had an unreachable `justPressedEquals` branch.
  4. **Double `_uiState` update in `onEquals()`** (`CalculatorViewModel.kt:69-83`): Updates `_uiState` once for history and again in `syncState()`, causing redundant UI renders.
  5. **Stale locale formatting in `UiState` & split formatting responsibility** (`CalculatorViewModel.kt:23-31`, `MainActivity.kt:254-259`): ViewModel caches `Locale.getDefault()` formatting while `MainActivity` separately instantiates `NumberFormatter` for expression tokens.
  6. **Incomplete unit test coverage** (`CalculatorEngineTest.kt`, `NumberFormatterTest.kt`): `CalculatorViewModel` has 0 tests; engine/formatter tests lacked edge cases for `√2`, `√(>1e308)`, `PERCENT` expressions, `MR`/`loadValue` expressions, trailing decimal points, and negative-exponent scientific notation.
- **Medium**
  7. **`HistoryAdapter` calls `notifyDataSetChanged()` on every state update** (`MainActivity.kt:210, 305-315`): Rebinds all visible items on every button press instead of using `ListAdapter` + `DiffUtil`.
  8. **History panel animation race condition** (`MainActivity.kt:222-252`): Rapid toggling does not cancel in-flight `ViewPropertyAnimator`s or `post` callbacks.
  9. **Per-call `DecimalFormat` / `DecimalFormatSymbols` allocation** (`NumberFormatter.kt:24-25, 60-63`): Re-instantiates formatter and symbols on every `format()` call.
  10. **`NumberFormatter.format("-0.")` drops the minus sign** (`NumberFormatter.kt:40-45`): Returns `"0."` instead of `"-0."` when `bd` compares equal to zero.
  11. **Non-functional placeholder buttons** (`activity_main.xml:19-46, 156-163`): `btnMenu` and `btnKeepOnTop` are enabled with no click listeners; `btnMDropdown` is permanently disabled.
  12. **Redundant attributes & mixed line endings in `activity_main.xml`** (`activity_main.xml:194-565`): All 24 keypad buttons duplicate `textSize`, `strokeColor`, and `strokeWidth` already in `styles.xml`, with mixed CRLF/LF line endings.
- **Low**
  13. **Unused variable `digitCount`** (`CalculatorEngine.kt:137`): Computed in `appendDigit` and never read.
  14. **Missing TalkBack `contentDescription` on symbolic/memory buttons** (`activity_main.xml:116-164, 259-303`): Symbolic math and memory buttons lack descriptive accessibility labels.
  15. **Portrait-only lock** (`AndroidManifest.xml:17`): `android:screenOrientation="portrait"` prevents landscape and large-screen adaptation.

### The Two Implemented Fixes

1. **Fix #1 — `babylonianSqrt` crash & infinite loop (`CalculatorEngine.kt:562-590`):**
   - Guarded `Math.sqrt(x.toDouble())` with `isFinite() && > 0.0`, falling back to `10^(exp/2)` for numbers exceeding `Double.MAX_VALUE`.
   - Added exact convergence check (`next.compareTo(guess) == 0`), relative delta tolerance (`< 1E-31`), and a `repeat(200)` iteration cap to prevent infinite oscillation.
   - Reproducing tests added: `sqrtOfTwoTerminatesWithCorrectValue`, `sqrtOfLargeNumberAboveDoubleMaxDoesNotCrash`.
2. **Fix #2 — Missing expression tokens for `PERCENT`, `memoryRecall()`, and `loadValue()` (`CalculatorEngine.kt:385-394, 400-402, 428-430`):**
   - Updated `UnaryOp.PERCENT` to record the computed percentage token in `mutableTokens` and `expressionTokens` (handling `justPressedEquals`, pending operator, and repeated `%`), and cleared `justPressedEquals` for all unary operations.
   - Updated `equals()` to append `formatBigDecimal(right)` when `inputtingNumber` is `true` or `mutableTokens.lastOrNull()` is a binary operator (`+`, `−`, `×`, `÷`).
   - Reproducing tests added: `percentageInAdditionIncludesComputedValueInExpressionTokens`, `memoryRecallInBinaryOpIncludesRecalledValueInExpressionTokens`, `loadValueInBinaryOpIncludesLoadedValueInExpressionTokens`.

---

## Problems Met & How They Were Solved

1. **AI Credits Limit & Model Switch (Session 01):**
   - **Problem:** Started on Claude Opus 4.6 (Thinking), briefly switched to Claude Sonnet 4.6 (Thinking), and hit `RESOURCE_EXHAUSTED` (429) when spawning parallel swarm workers (`engine`, `resources`, `tests`) during code generation.
   - **Solution:** Switched to **Gemini 4 Hydrogen (Medium)**, audited which files the failed workers had already written, and completed the remaining implementation sequentially in a single agent without parallel swarm workers.

2. **History Panel Bug (Session 01 Post-Session Fix):**
   - **Problem:** Tapping the history (clock) icon caused the history panel not to appear; instead, row 0 (`%`, `CE`, `C`, `⌫`) stretched to fill the entire keypad area and rows 1–5 disappeared.
   - **Root Cause & Solution:** `scrimView` (`layout_height="match_parent"`) was inside a `FrameLayout` with `layout_height="wrap_content"`. When `scrimView` became `VISIBLE`, `FrameLayout.onMeasure()` measured it to the full screen height, expanding the Display+Memory container and crushing the Keypad+History `FrameLayout` below it to `0px`. Replaced the Display+Memory `FrameLayout` with `ConstraintLayout` (`layout_height="wrap_content"`), constraining `scrimView` (`0dp` × `0dp`, `visibility="gone"`) to `@id/displayMemoryContent` so it never expands the container, while keeping `historyPanel` (`visibility="invisible"`, `elevation="8dp"`) as a sibling overlay above `keypadGrid`.

3. **Keypad Layout Bug (Session 01 Follow-up Fix):**
   - **Problem:** An initial attempt to fix the history panel replaced `GridLayout` with 6 nested horizontal `LinearLayout`s and changed `scrimView` to `View.INVISIBLE`. This caused the entire keypad to disappear immediately at launch and jumped `activity_main.xml` lint warnings from 25 to 62 (`NestedWeights`, `DisableBaselineAlignment`, `ButtonStyle`).
   - **Root Cause & Solution:** Setting `scrimView` to `INVISIBLE` inside the `wrap_content` `FrameLayout` made `FrameLayout` measure `scrimView` at launch, pushing the keypad off-screen immediately. Moving `scrimView` into `ConstraintLayout` (`VISIBLE`/`GONE`) and restoring `android.widget.GridLayout` (`match_parent` × `match_parent` inside the `0dp` + `layout_weight="1"` `FrameLayout`) fixed the keypad height chain and eliminated all 37 new lint warnings.

---

## Conclusion

Across four focused AI sessions, the Calculator app progressed from an interactive `/grill-me` specification to a complete, localized View-based Android application with a pure Kotlin `BigDecimal` engine, unit tests, targeted bug fixes from a structured code review, user-ready documentation (`README.md`), and a clean Git history published to [https://github.com/wesneyk/calc](https://github.com/wesneyk/calc).
