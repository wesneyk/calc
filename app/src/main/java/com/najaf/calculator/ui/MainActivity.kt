package com.najaf.calculator.ui

import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.najaf.calculator.R
import com.najaf.calculator.engine.BinaryOp
import com.najaf.calculator.engine.CalcError
import com.najaf.calculator.engine.NumberFormatter
import com.najaf.calculator.engine.UnaryOp
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val viewModel: CalculatorViewModel by viewModels()

    private lateinit var tvExpression: TextView
    private lateinit var tvResult: TextView
    private lateinit var btnMC: MaterialButton
    private lateinit var btnMR: MaterialButton
    private lateinit var btnMPlus: MaterialButton
    private lateinit var btnMMinus: MaterialButton
    private lateinit var btnMS: MaterialButton
    private lateinit var btnDecimal: MaterialButton
    private lateinit var operatorAndFunctionButtons: List<MaterialButton>

    private lateinit var scrimView: View
    private lateinit var historyPanel: LinearLayout
    private lateinit var rvHistory: RecyclerView
    private lateinit var tvHistoryEmpty: TextView
    private lateinit var historyAdapter: HistoryAdapter

    private var wasHistoryOpen = false

    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            viewModel.closeHistory()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        val root = findViewById<View>(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        WindowCompat.getInsetsController(window, root).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        onBackPressedDispatcher.addCallback(this, backCallback)

        bindViews()
        setupListeners()
        observeState()
    }

    private fun bindViews() {
        tvExpression = findViewById(R.id.tvExpression)
        tvResult = findViewById(R.id.tvResult)

        btnMC = findViewById(R.id.btnMC)
        btnMR = findViewById(R.id.btnMR)
        btnMPlus = findViewById(R.id.btnMPlus)
        btnMMinus = findViewById(R.id.btnMMinus)
        btnMS = findViewById(R.id.btnMS)
        btnDecimal = findViewById(R.id.btnDecimal)

        operatorAndFunctionButtons = listOf(
            findViewById(R.id.btnPercent),
            findViewById(R.id.btnReciprocal),
            findViewById(R.id.btnSquare),
            findViewById(R.id.btnSqrt),
            findViewById(R.id.btnDivide),
            findViewById(R.id.btnMultiply),
            findViewById(R.id.btnSubtract),
            findViewById(R.id.btnAdd),
            findViewById(R.id.btnNegate),
            btnDecimal,
            findViewById(R.id.btnEquals),
            btnMPlus,
            btnMMinus,
            btnMS
        )

        scrimView = findViewById(R.id.scrimView)
        historyPanel = findViewById(R.id.historyPanel)
        rvHistory = findViewById(R.id.rvHistory)
        tvHistoryEmpty = findViewById(R.id.tvHistoryEmpty)

        historyAdapter = HistoryAdapter(
            formatTokens = ::formatExpressionTokens,
            onItemClick = { entry -> viewModel.onHistoryEntryClicked(entry) }
        )
        rvHistory.layoutManager = LinearLayoutManager(this)
        rvHistory.adapter = historyAdapter
    }

    private fun setupListeners() {
        val digitIds = mapOf(
            R.id.btn0 to '0',
            R.id.btn1 to '1',
            R.id.btn2 to '2',
            R.id.btn3 to '3',
            R.id.btn4 to '4',
            R.id.btn5 to '5',
            R.id.btn6 to '6',
            R.id.btn7 to '7',
            R.id.btn8 to '8',
            R.id.btn9 to '9'
        )
        for ((id, digit) in digitIds) {
            findViewById<MaterialButton>(id).setOnClickListener { view ->
                haptic(view)
                viewModel.onDigit(digit)
            }
        }

        btnDecimal.setOnClickListener { haptic(it); viewModel.onDecimalPoint() }
        findViewById<MaterialButton>(R.id.btnBackspace).setOnClickListener { haptic(it); viewModel.onBackspace() }
        findViewById<MaterialButton>(R.id.btnCE).setOnClickListener { haptic(it); viewModel.onClearEntry() }
        findViewById<MaterialButton>(R.id.btnC).setOnClickListener { haptic(it); viewModel.onClearAll() }

        findViewById<MaterialButton>(R.id.btnAdd).setOnClickListener { haptic(it); viewModel.onBinaryOp(BinaryOp.ADD) }
        findViewById<MaterialButton>(R.id.btnSubtract).setOnClickListener { haptic(it); viewModel.onBinaryOp(BinaryOp.SUBTRACT) }
        findViewById<MaterialButton>(R.id.btnMultiply).setOnClickListener { haptic(it); viewModel.onBinaryOp(BinaryOp.MULTIPLY) }
        findViewById<MaterialButton>(R.id.btnDivide).setOnClickListener { haptic(it); viewModel.onBinaryOp(BinaryOp.DIVIDE) }

        findViewById<MaterialButton>(R.id.btnSquare).setOnClickListener { haptic(it); viewModel.onUnaryOp(UnaryOp.SQUARE) }
        findViewById<MaterialButton>(R.id.btnSqrt).setOnClickListener { haptic(it); viewModel.onUnaryOp(UnaryOp.SQRT) }
        findViewById<MaterialButton>(R.id.btnReciprocal).setOnClickListener { haptic(it); viewModel.onUnaryOp(UnaryOp.RECIPROCAL) }
        findViewById<MaterialButton>(R.id.btnNegate).setOnClickListener { haptic(it); viewModel.onUnaryOp(UnaryOp.NEGATE) }
        findViewById<MaterialButton>(R.id.btnPercent).setOnClickListener { haptic(it); viewModel.onUnaryOp(UnaryOp.PERCENT) }

        findViewById<MaterialButton>(R.id.btnEquals).setOnClickListener { haptic(it); viewModel.onEquals() }

        btnMC.setOnClickListener { haptic(it); viewModel.onMemoryClear() }
        btnMR.setOnClickListener { haptic(it); viewModel.onMemoryRecall() }
        btnMPlus.setOnClickListener { haptic(it); viewModel.onMemoryAdd() }
        btnMMinus.setOnClickListener { haptic(it); viewModel.onMemorySubtract() }
        btnMS.setOnClickListener { haptic(it); viewModel.onMemoryStore() }

        findViewById<ImageButton>(R.id.btnHistory).setOnClickListener { viewModel.toggleHistory() }
        scrimView.setOnClickListener { viewModel.closeHistory() }
        findViewById<ImageButton>(R.id.btnClearHistory).setOnClickListener { viewModel.clearHistory() }
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    renderState(state)
                }
            }
        }
    }

    private fun renderState(state: UiState) {
        btnDecimal.text = state.decimalSeparator
        tvExpression.text = formatExpressionTokens(state.expressionTokens)

        val hasError = state.error != null
        tvResult.text = when (state.error) {
            CalcError.DIVIDE_BY_ZERO -> getString(R.string.error_divide_by_zero)
            CalcError.INVALID_INPUT -> getString(R.string.error_invalid_input)
            CalcError.OVERFLOW -> getString(R.string.error_overflow)
            null -> state.displayText
        }

        for (btn in operatorAndFunctionButtons) {
            btn.isEnabled = !hasError
            btn.alpha = if (hasError) 0.4f else 1f
        }

        val memoryActive = state.hasMemory && !hasError
        val disabledColor = ContextCompat.getColor(this, R.color.memory_disabled)
        val activeColor = ContextCompat.getColor(this, R.color.memory_text)
        btnMC.isEnabled = memoryActive
        btnMR.isEnabled = memoryActive
        btnMC.setTextColor(if (memoryActive) activeColor else disabledColor)
        btnMR.setTextColor(if (memoryActive) activeColor else disabledColor)

        historyAdapter.submitList(state.history)
        val isEmpty = state.history.isEmpty()
        rvHistory.visibility = if (isEmpty) View.GONE else View.VISIBLE
        tvHistoryEmpty.visibility = if (isEmpty) View.VISIBLE else View.GONE

        backCallback.isEnabled = state.isHistoryOpen
        if (state.isHistoryOpen != wasHistoryOpen) {
            wasHistoryOpen = state.isHistoryOpen
            animateHistoryPanel(state.isHistoryOpen)
        }
    }

    private fun animateHistoryPanel(open: Boolean) {
        scrimView.animate().cancel()
        historyPanel.animate().cancel()

        if (open) {
            scrimView.alpha = 0f
            scrimView.visibility = View.VISIBLE
            scrimView.animate().alpha(1f).setDuration(200).start()

            historyPanel.isClickable = true
            historyPanel.isFocusable = true
            historyPanel.translationY = historyPanel.height.toFloat()
            historyPanel.visibility = View.VISIBLE
            historyPanel.animate()
                .translationY(0f)
                .setDuration(220)
                .start()
        } else {
            scrimView.animate()
                .alpha(0f)
                .setDuration(180)
                .withEndAction { scrimView.visibility = View.GONE }
                .start()

            historyPanel.isClickable = false
            historyPanel.isFocusable = false
            historyPanel.animate()
                .translationY(historyPanel.height.toFloat())
                .setDuration(200)
                .withEndAction {
                    historyPanel.visibility = View.INVISIBLE
                    historyPanel.translationY = 0f
                }
                .start()
        }
    }

    private fun formatExpressionTokens(tokens: List<String>): String {
        if (tokens.isEmpty()) return ""
        val formatter = NumberFormatter(Locale.getDefault())
        val (formatted, _) = parseTokenGroup(tokens, 0, formatter)
        return formatted
    }

    /**
     * Recursively converts engine expression tokens (including nested unary function groups
     * like `["sqr(", "5", ")"]`) into a localized display string.
     */
    private fun parseTokenGroup(
        tokens: List<String>,
        startIndex: Int,
        formatter: NumberFormatter
    ): Pair<String, Int> {
        val parts = mutableListOf<String>()
        var i = startIndex
        while (i < tokens.size) {
            val tok = tokens[i]
            when {
                tok == ")" -> return parts.joinToString(" ") to (i + 1)
                tok.endsWith("(") -> {
                    val (inner, nextIdx) = parseTokenGroup(tokens, i + 1, formatter)
                    val localized = when (tok) {
                        "sqr(" -> getString(R.string.expr_sqr, inner)
                        "√(" -> getString(R.string.expr_sqrt, inner)
                        "1/(" -> getString(R.string.expr_reciprocal, inner)
                        "negate(" -> getString(R.string.expr_negate, inner)
                        else -> "$tok$inner)"
                    }
                    parts.add(localized)
                    i = nextIdx
                }
                tok in setOf("+", "−", "×", "÷", "=") -> {
                    parts.add(tok)
                    i++
                }
                else -> {
                    parts.add(formatter.format(tok))
                    i++
                }
            }
        }
        return parts.joinToString(" ") to i
    }

    private fun haptic(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    private class HistoryAdapter(
        private val formatTokens: (List<String>) -> String,
        private val onItemClick: (HistoryEntry) -> Unit
    ) : RecyclerView.Adapter<HistoryAdapter.ViewHolder>() {

        private var items: List<HistoryEntry> = emptyList()

        fun submitList(newItems: List<HistoryEntry>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_history, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val entry = items[position]
            holder.tvExpression.text = formatTokens(entry.expressionTokens)
            holder.tvResult.text = entry.formattedResult
            holder.itemView.setOnClickListener { onItemClick(entry) }
        }

        override fun getItemCount(): Int = items.size

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val tvExpression: TextView = view.findViewById(R.id.tvHistoryExpression)
            val tvResult: TextView = view.findViewById(R.id.tvHistoryResult)
        }
    }
}
