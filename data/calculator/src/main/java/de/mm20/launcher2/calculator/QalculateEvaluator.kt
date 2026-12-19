package de.mm20.launcher2.calculator

import com.jherkenhoff.libqalculate.ApproximationMode
import com.jherkenhoff.libqalculate.EvaluationOptions
import com.jherkenhoff.libqalculate.MathStructure
import com.jherkenhoff.libqalculate.StructureType
import de.mm20.launcher2.search.data.Calculator
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.jherkenhoff.libqalculate.Calculator as NativeCalculator

internal object QalculateEvaluator {
    private const val TIMEOUT_MS = 200
    private val conversion = Regex("""\s+to\s+|->|→""")
    private val numericConstants = Regex(
        """(?:pi|π|e|phi|euler|catalan|true|false)""",
        RegexOption.IGNORE_CASE,
    )
    private val mathOperator = Regex("""[+*/^−()-]""")
    private val trailingOperator = Regex("""[+\-−*/×÷^=<>.,;&|]\s*$""")
    private val mutex = Mutex()

    private val calculator by lazy {
        System.loadLibrary("qalculate_swig")
        NativeCalculator().apply {
            loadGlobalDefinitions()
            // Live search evaluates user input without changing definitions or accessing files.
            listOf(f_save, f_load, f_export, f_plot).forEach { it.setActive(false) }
            units.filter { it.isCurrency }.forEach { it.setActive(false) }
        }
    }

    private val options by lazy {
        EvaluationOptions().apply {
            approximation = ApproximationMode.APPROXIMATION_APPROXIMATE
            parse_options.apply {
                unknowns_enabled = false
                comma_as_separator = false
            }
        }
    }

    suspend fun evaluate(query: String): Calculator? {
        val expression = query.trim()
        if ((!expression.any(Char::isDigit) &&
                !mathOperator.containsMatchIn(expression) &&
                !numericConstants.matches(expression)) ||
            trailingOperator.containsMatchIn(expression) ||
            !hasBalancedParentheses(expression)
        ) return null

        val convertUnits = conversion.containsMatchIn(expression)
        return mutex.withLock {
            calculator.useDecimalPoint()
            options.parse_options.units_enabled = convertUnits
            evaluate(query, expression, convertUnits) ?: if (',' in expression) {
                calculator.useDecimalComma()
                evaluate(query, expression, convertUnits)
            } else {
                null
            }
        }
    }

    private fun evaluate(query: String, expression: String, convertUnits: Boolean): Calculator? {
        val result = MathStructure()
        try {
            calculator.clearMessages()
            val input = calculator.unlocalizeExpression(expression, options.parse_options)
            if (!calculator.calculate(result, input, TIMEOUT_MS, options) ||
                calculator.message() != null || result.isAborted || result.isUndefined
            ) return null

            if (result.isNumber) {
                val number = result.number()
                if (number.isReal) return Calculator(term = query, solution = number.floatValue())
            }

            if (convertUnits && result.containsType(StructureType.STRUCT_UNIT) != 0 &&
                !result.containsUnknowns() && result.containsType(StructureType.STRUCT_FUNCTION) == 0
            ) {
                val text = calculator.print(result, TIMEOUT_MS)
                if (text.isNotBlank() && text != calculator.printingAbortedMessage()) {
                    return Calculator(term = query, solution = null, resultText = text)
                }
            }

            return null
        } finally {
            result.delete()
        }
    }

    private fun hasBalancedParentheses(expression: String): Boolean {
        var depth = 0
        for (character in expression) {
            when (character) {
                '(' -> depth++
                ')' -> if (--depth < 0) return false
            }
        }
        return depth == 0
    }
}
