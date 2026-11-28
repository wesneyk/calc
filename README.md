# Calculator

An Android calculator app styled after the **Windows 11 Calculator (Standard mode, light theme)**. Built with Kotlin, View-based XML layouts, `ViewModel` + `StateFlow`, and a pure-Kotlin `BigDecimal` calculation engine implemented from scratch without third-party math libraries.

---

## Screenshots

| Main Screen | History Panel |
| :---: | :---: |
| ![Main calculator screen](docs/screenshots/main.png) | ![Calculation history panel](docs/screenshots/history.png) |

---

## Features

- **Arithmetic & Scientific Operations (Standard Mode):**
  - Basic binary operations: addition (`+`), subtraction (`−`), multiplication (`×`), division (`÷`) with immediate-execution chaining
  - Unary operations: percentage (`%`), reciprocal (`1/x`), square (`x²`), square root (`²√x`)
- **Editing & Sign Control:**
  - Backspace (`⌫`) to delete the last entered digit
  - Clear Entry (`CE`) to reset the current input while preserving pending operations
  - Clear (`C`) to reset the entire calculation (memory is preserved)
  - Sign toggle (`+/−`)
- **Single-Value Memory:**
  - `MC` (Memory Clear), `MR` (Memory Recall), `M+` (Memory Add), `M−` (Memory Subtract), `MS` (Memory Store)
  - `MC` and `MR` are automatically disabled when memory is empty (`M▾` is displayed as a disabled layout placeholder)
- **Runtime Calculation History:**
  - In-memory history of completed calculations (newest first), toggled from the top-right clock icon
  - Tap any history entry to load its result back into the display, or clear all entries with the trash icon
- **Error Handling:**
  - Clear, localized error states: **Cannot divide by zero**, **Invalid input** (e.g., `²√x` of a negative number), and **Overflow** (exponent exceeding 9,999 digits)
  - Operator, function, and memory buttons are disabled during an error until cleared (`C`, `CE`, `⌫`, or entering a new digit)
- **Locale-Aware Number Formatting:**
  - Uses the device's `Locale` for decimal and grouping separators (up to 16 significant digits)
  - Automatically switches to scientific notation (e.g., `1.234567890123457e+20`) for numbers exceeding 16 digits or outside the standard display range

---

## How to Use

### Button Reference

| Button | Action |
| :--- | :--- |
| **`0`–`9`** | Enter digits (up to 16 significant digits). |
| **`.`** (or `,` by locale) | Insert the locale-appropriate decimal separator. |
| **`+` `−` `×` `÷`** | Apply addition, subtraction, multiplication, or division. Evaluates any pending operation immediately. |
| **`=`** | Evaluate the pending operation, or repeat the last operation when pressed again. |
| **`%`** | Windows-style percentage: with `+` or `−`, computes `left × x / 100`; with `×` or `÷`, computes `x / 100`. |
| **`1/x`** | Compute the reciprocal of the current value. |
| **`x²`** | Square the current value. |
| **`²√x`** | Compute the square root of the current value. |
| **`+/−`** | Negate (flip the sign of) the current value. |
| **`⌫`** | Remove the last entered digit (or clear an error state). |
| **`CE`** | Clear the current entry to `0` without discarding the pending expression. |
| **`C`** | Reset the current calculation, expression, and error state (preserves memory). |
| **`MC`** | Clear the stored memory value. |
| **`MR`** | Recall the stored memory value onto the display. |
| **`M+`** | Add the current display value to memory. |
| **`M−`** | Subtract the current display value from memory. |
| **`MS`** | Store the current display value into memory. |
| **`M▾`** | Memory list indicator (visible as a disabled button in single-value memory mode). |
| **History (clock icon)** | Open or close the runtime calculation history panel. |
| **Clear history (trash icon)** | Delete all entries from the runtime history. |

### Examples

- **Basic calculation (`12 + 8 =`):**
  Tap `1` `2` `+` `8` `=`. The expression line shows `12 + 8 =`, the main display shows `20`, and the calculation is added to history.
- **Percentage (`200 + 10 % =`):**
  Tap `2` `0` `0` `+` `1` `0` `%`. Because `+` is pending, `10%` evaluates to `20` (10% of 200), updating the expression line to `200 + 20`. Tap `=` to get `220`.
  *(With `×` or `÷`, `%` divides by 100 — e.g., `200 × 10 % =` computes `200 × 0.1 = 20`.)*
- **Chaining (immediate execution):**
  Calculations evaluate left-to-right as each operator is pressed (no operator precedence). For example, `2 + 3 × 4 =` evaluates `2 + 3` (`5`) when `×` is pressed, then `5 × 4 =` to display `20`.
- **Repeated `=`:**
  Pressing `=` repeatedly repeats the last operator and right operand. For example, `5 + 3 =` shows `8`, pressing `=` again computes `8 + 3 = 11`, and pressing `=` again computes `11 + 3 = 14`.

---

## Localization

All user-visible text—button labels, expression function templates (`sqr(%s)`, `√(%s)`, `1/(%s)`, `negate(%s)`), error messages, and accessibility content descriptions—is stored in `app/src/main/res/values/strings.xml`, with no hard-coded UI strings in Kotlin.

A **Lithuanian** translation is included in `app/src/main/res/values-lt/strings.xml` (including localized decimal separator `,`, function templates such as `kvd(%s)`, and translated error/history strings).

### Adding a New Language

1. Create a new resource directory under `app/src/main/res/` using the Android language qualifier (e.g., `values-de` for German or `values-fr` for French).
2. Copy `app/src/main/res/values/strings.xml` into the new directory.
3. Translate the string values while preserving format placeholders such as `%s` in `expr_sqr`, `expr_sqrt`, `expr_reciprocal`, and `expr_negate`.

---

## Technical Overview

- **Language & UI:** Kotlin with View-based XML layouts (`AppCompatActivity`, `ConstraintLayout`, `MaterialButton`, `RecyclerView`), portrait orientation, edge-to-edge system bars, and haptic feedback on key presses.
- **Architecture:** Unidirectional state flow using AndroidX `ViewModel` (`CalculatorViewModel`) and Kotlin `StateFlow<UiState>`, cleanly separating UI rendering (`MainActivity`) from calculation logic.
- **Calculation Engine:** `CalculatorEngine` is written from scratch in pure Kotlin with **no Android dependencies** and **no third-party math or expression-parsing libraries**. It uses `java.math.BigDecimal` with 32-digit precision (`MathContext(32, RoundingMode.HALF_UP)`).
- **Square Root Implementation:** Because `BigDecimal.sqrt()` requires API 33 and this app targets `minSdk = 24`, square roots are computed using **Newton's method** (Babylonian algorithm) in `babylonianSqrt()` with safe initial guesses for arbitrarily large numbers and relative-epsilon convergence.
- **Formatting:** `NumberFormatter` (pure Kotlin + `java.text.DecimalFormat`) converts raw engine values into locale-formatted display strings and scientific notation.

### Project Structure

```text
app/src/
├── main/
│   ├── java/com/najaf/calculator/
│   │   ├── engine/
│   │   │   ├── CalculatorEngine.kt    # Pure-Kotlin BigDecimal state machine & Newton sqrt
│   │   │   └── NumberFormatter.kt     # Locale-aware & scientific number formatting
│   │   └── ui/
│   │       ├── CalculatorViewModel.kt # ViewModel + StateFlow + runtime history
│   │       ├── HistoryEntry.kt        # History item model
│   │       ├── MainActivity.kt        # View binding, animations & localized expression rendering
│   │       └── UiState.kt             # Immutable UI state
│   └── res/
│       ├── layout/                    # activity_main.xml, item_history.xml
│       ├── values/                    # Default (English) strings, colors, styles, themes
│       └── values-lt/                 # Lithuanian localization (strings.xml)
└── test/java/com/najaf/calculator/engine/
    ├── CalculatorEngineTest.kt        # Engine unit tests (ops, %, memory, sqrt, errors)
    └── NumberFormatterTest.kt         # Formatter unit tests (locales, scientific notation)
docs/
├── screenshots/                       # App screenshots
└── sessions/                          # AI development session logs
```

---

## Requirements & Building

- **Android Studio** (supporting Android Gradle Plugin `9.4.1` and Java 11)
- **Minimum SDK:** API 24 (Android 7.0)
- **Compile / Target SDK:** API 37

### Build and Run

1. Open the project in Android Studio and let Gradle sync.
2. Select an Android device or emulator (API 24+) and click **Run**, or build from the command line:

```bash
# macOS / Linux
./gradlew assembleDebug

# Windows
gradlew.bat assembleDebug
```

### Running Unit Tests

Run the local JVM unit tests (`CalculatorEngineTest`, `NumberFormatterTest`) from Android Studio by right-clicking `app/src/test` → **Run Tests**, or via Gradle:

```bash
# macOS / Linux
./gradlew testDebugUnitTest

# Windows
gradlew.bat testDebugUnitTest
```

---

## Development Process

This project was built using **Google Antigravity**, with structured AI-assisted sessions:

- **Code Generation (`/grill-me`):** Interactive requirements and architecture alignment followed by full implementation (`docs/sessions/01-code-generation.md`).
- **Code Review:** Independent AI review of the codebase, prioritizing and fixing critical/high-severity engine and expression-token issues with regression tests (`docs/sessions/02-code-review.md`).
- **Documentation & GitHub:** Separate dedicated sessions for user documentation and repository publishing.

Full session logs are available in `docs/sessions/`.

---

## Author

**Najaf Aliyev**
