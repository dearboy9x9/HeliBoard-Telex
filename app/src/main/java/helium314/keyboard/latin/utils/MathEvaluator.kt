// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import net.objecthunter.exp4j.ExpressionBuilder
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/**
 * Safely evaluates math expressions typed immediately before '=' (iOS Math Notes style).
 * All operations are wrapped in try-catch so keyboard input can never crash.
 */
object MathEvaluator {
    private const val MAX_LOOKBACK_CHARS = 50
    private const val MAX_MAGNITUDE = 1e15

    // Atom: optional unary +/-, optional '(', number (supporting VN '.' thousands & ',' decimal) with optional k/tr/%, optional ')'
    private const val ATOM_PATTERN =
        """(?:[+\-]\s*)?(?:\(\s*)*(?:[+\-]\s*)?\d+(?:[.,]\d+)*(?:(?:[tT][rR]|[kK])|%)?(?:\s*\))*"""

    // Binary operator: +, -, *, /, ×, ÷, x, X, or ':' (excluding prose colon like "1: 5+5" where ':' has no space before it and space after it)
    private const val BINARY_OP_PATTERN =
        """(?:\s*[+\-*/×÷xX]\s*|\s+:\s*|:(?!\s))"""

    // Matches a valid math expression anchored at the end of the text before '='.
    // Lookbehind prevents matching inside words/identifiers (e.g. "a1+2", "a1,5+2", or "test50k").
    private val TRAILING_EXPRESSION_REGEX = Regex(
        """(?<![\p{L}\d_.])(?<!\d,)($ATOM_PATTERN(?:$BINARY_OP_PATTERN$ATOM_PATTERN)*)$"""
    )

    // Detects at least one infix operator, '%', or Vietnamese unit suffix ('k' / 'tr')
    // so plain numbers like "123=" or "-5=" or words like "a=" are never evaluated.
    private val HAS_TRIGGER_REGEX = Regex(
        """(?:[tT][rR]|[kK]|%|[\d\)kKrR%]\s*[+\-*/×÷:xX])"""
    )

    // Step A: Vietnamese thousand separator dots (starts with 1-9, followed by one or more .ddd groups).
    // Preserves decimals < 1 (e.g. 0.125) and non-3-digit decimals (e.g. 2.5, 3.14).
    private val VN_THOUSAND_DOT_REGEX = Regex("""(?<![\d.,])[1-9]\d{0,2}(?:\.\d{3})+(?![\d.])""")
    // Step B: Vietnamese decimal comma between digits -> dot for exp4j (e.g. 3461,99 -> 3461.99).
    private val VN_DECIMAL_COMMA_REGEX = Regex("""(\d),(\d)""")
    private val TR_SUFFIX_REGEX = Regex("""(\d+(?:\.\d+)?)[tT][rR]""")
    private val K_SUFFIX_REGEX = Regex("""(\d+(?:\.\d+)?)[kK]""")
    private val ADD_SUB_PERCENT_REGEX = Regex("""([+-])(\d+(?:\.\d+)?)%""")
    private val STANDALONE_PERCENT_REGEX = Regex("""(\d+(?:\.\d+)?)%""")
    private val WHITESPACE_REGEX = Regex("""\s+""")

    /**
     * Extracts and evaluates a math expression immediately preceding '=' from [textBeforeCursor].
     * Returns the formatted result string (e.g. "600.000", "3,33"), or null if no valid
     * expression was found or evaluation failed.
     */
    @JvmStatic
    fun evaluateFromTextBeforeEquals(textBeforeCursor: CharSequence?): String? {
        return try {
            if (textBeforeCursor.isNullOrBlank()) return null
            val snippet = textBeforeCursor.toString()
                .let { if (it.length > MAX_LOOKBACK_CHARS) it.substring(it.length - MAX_LOOKBACK_CHARS) else it }
                .substringAfterLast('\n')
                .substringAfterLast('\r')
                .substringAfterLast('=')
                .trimEnd()
            if (snippet.isEmpty()) return null

            val match = TRAILING_EXPRESSION_REGEX.find(snippet) ?: return null
            val rawExpr = match.groupValues[1].trim()
            if (rawExpr.isEmpty()) return null

            evaluateExpression(rawExpr)
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Evaluates a standalone math expression string and returns the formatted Vietnamese result,
     * or null if invalid or not a calculation.
     */
    @JvmStatic
    fun evaluateExpression(rawExpression: String): String? {
        return try {
            val trimmed = rawExpression.trim()
            if (trimmed.isEmpty()) return null
            if (!HAS_TRIGGER_REGEX.containsMatchIn(trimmed)) return null

            val normalized = normalizeExpression(trimmed) ?: return null
            val value = ExpressionBuilder(normalized).build().evaluate()
            if (value.isNaN() || value.isInfinite() || abs(value) >= MAX_MAGNITUDE) {
                return null
            }
            formatResult(value)
        } catch (_: Throwable) {
            null
        }
    }

    private fun normalizeExpression(raw: String): String? {
        // 1. Remove spaces
        var expr = WHITESPACE_REGEX.replace(raw, "")
        if (expr.isEmpty()) return null

        // 2. Step A: Strip Vietnamese thousand separator dots (e.g. 5.992 -> 5992, 1.250.000 -> 1250000, 3.461,99 -> 3461,99)
        // Does NOT touch decimals < 1 (0.125) or non-3-digit decimals (2.5, 3.14).
        expr = VN_THOUSAND_DOT_REGEX.replace(expr) { it.value.replace(".", "") }

        // 3. Step B: Convert Vietnamese decimal comma between digits to dot for exp4j (e.g. 3461,99 -> 3461.99, 1,5tr -> 1.5tr)
        expr = VN_DECIMAL_COMMA_REGEX.replace(expr, "$1.$2")

        // 4. Step C: Replace Vietnamese-friendly operators: x/× -> *, :/÷ -> /
        expr = expr
            .replace('×', '*')
            .replace('x', '*')
            .replace('X', '*')
            .replace('÷', '/')
            .replace(':', '/')

        // 5. Expand Vietnamese currency suffixes (tr -> *1000000, k -> *1000)
        // Parentheses preserve precedence (e.g. 10000/2k -> 10000/(2*1000) = 5).
        expr = TR_SUFFIX_REGEX.replace(expr, "($1*1000000)")
        expr = K_SUFFIX_REGEX.replace(expr, "($1*1000)")

        // 6. Expand percentage shortcuts: A-B% -> (A)*(1-(B/100.0)), A+B% -> (A)*(1+(B/100.0))
        expr = expandPercentages(expr)

        return expr.takeIf { it.isNotEmpty() }
    }

    private fun expandPercentages(input: String): String {
        var current = input
        // Iteratively expand binary A+B% and A-B% from left to right.
        while (true) {
            val match = ADD_SUB_PERCENT_REGEX.findAll(current).firstOrNull { m ->
                val opIndex = m.range.first
                opIndex > 0 && current[opIndex - 1] !in "(+-*/"
            } ?: break

            val opIndex = match.range.first
            val op = match.groupValues[1]
            val percentValue = match.groupValues[2]

            // Find start of base expression A (stopping at unmatched '(' or start of string)
            var baseStart = opIndex - 1
            var depth = 0
            while (baseStart >= 0) {
                val ch = current[baseStart]
                if (ch == ')') {
                    depth++
                } else if (ch == '(') {
                    if (depth == 0) {
                        baseStart++
                        break
                    }
                    depth--
                }
                baseStart--
            }
            if (baseStart < 0) baseStart = 0

            val baseExpr = current.substring(baseStart, opIndex)
            if (baseExpr.isEmpty()) break

            val replacement = "($baseExpr)*(1$op($percentValue/100.0))"
            current = current.substring(0, baseStart) + replacement + current.substring(match.range.last + 1)
        }

        // Convert any remaining standalone or multiplicative percentages (e.g. 200*10% or 50%)
        return STANDALONE_PERCENT_REGEX.replace(current, "($1/100.0)")
    }

    private fun formatResult(value: Double): String {
        val rounded = BigDecimal.valueOf(value)
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        val cleanValue = if (rounded.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else rounded

        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val formatter = DecimalFormat("#,##0.##", symbols).apply {
            isGroupingUsed = true
        }
        return formatter.format(cleanValue)
    }
}
