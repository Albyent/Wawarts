package app.wawarts.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure, deterministic arithmetic expression evaluator for the built-in Quick-Add calculator keypad.
 * Supports +, -, *, / (and Unicode ×, ÷, −) with standard operator precedence and safe centavo rounding.
 */
object CalculatorEvaluator {

    private sealed interface Token {
        data class Num(val value: BigDecimal) : Token
        data class Op(val symbol: Char) : Token
    }

    fun hasOperator(expression: String): Boolean {
        val cleaned = normalize(expression)
        return cleaned.drop(1).any { it == '+' || it == '-' || it == '*' || it == '/' }
    }

    fun evaluateToMinor(expression: String): Long? {
        val value = evaluate(expression) ?: return null
        if (value.signum() < 0) return null
        return try {
            val minor = value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
            if (minor < 0L || minor > MoneyFormatter.MAX_MONEY_MINOR) null else minor
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun evaluateToDisplayString(expression: String): String? {
        val minor = evaluateToMinor(expression) ?: return null
        return MoneyFormatter.minorToInputString(minor)
    }

    fun evaluate(expression: String): BigDecimal? {
        val cleaned = normalize(expression)
        if (cleaned.isEmpty()) return null

        val tokens = tokenize(cleaned) ?: return null
        if (tokens.isEmpty()) return null

        // If the user hasn't typed the RHS after a trailing operator yet, evaluate the prefix safely
        val effectiveTokens = if (tokens.last() is Token.Op) tokens.dropLast(1) else tokens
        if (effectiveTokens.isEmpty()) return null

        // First pass: * and /
        val reduced = mutableListOf<Token>()
        var i = 0
        while (i < effectiveTokens.size) {
            val tok = effectiveTokens[i]
            if (tok is Token.Op && (tok.symbol == '*' || tok.symbol == '/')) {
                val left = (reduced.removeLastOrNull() as? Token.Num)?.value ?: return null
                val right = (effectiveTokens.getOrNull(i + 1) as? Token.Num)?.value ?: return null
                val res = when (tok.symbol) {
                    '*' -> left.multiply(right)
                    '/' -> {
                        if (right.compareTo(BigDecimal.ZERO) == 0) return null
                        left.divide(right, 6, RoundingMode.HALF_UP)
                    }
                    else -> return null
                }
                reduced.add(Token.Num(res))
                i += 2
            } else {
                reduced.add(tok)
                i += 1
            }
        }

        // Second pass: + and -
        var acc = (reduced.firstOrNull() as? Token.Num)?.value ?: return null
        var j = 1
        while (j < reduced.size) {
            val op = (reduced[j] as? Token.Op)?.symbol ?: return null
            val rhs = (reduced.getOrNull(j + 1) as? Token.Num)?.value ?: return null
            acc = when (op) {
                '+' -> acc.add(rhs)
                '-' -> acc.subtract(rhs)
                else -> return null
            }
            j += 2
        }
        return acc
    }

    private fun normalize(raw: String): String {
        return raw.trim()
            .replace(",", "")
            .replace(" ", "")
            .replace('×', '*')
            .replace('÷', '/')
            .replace('−', '-')
    }

    private fun tokenize(expr: String): List<Token>? {
        val out = mutableListOf<Token>()
        val numBuf = StringBuilder()
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            when {
                c.isDigit() || c == '.' -> {
                    if (c == '.' && numBuf.contains('.')) return null
                    numBuf.append(c)
                }
                c == '+' || c == '-' || c == '*' || c == '/' -> {
                    if (numBuf.isEmpty()) {
                        // Allow leading unary minus
                        if (c == '-' && out.isEmpty()) {
                            numBuf.append(c)
                        } else {
                            return null
                        }
                    } else {
                        val bd = numBuf.toString().toBigDecimalOrNull() ?: return null
                        out.add(Token.Num(bd))
                        numBuf.clear()
                        out.add(Token.Op(c))
                    }
                }
                else -> return null
            }
            i++
        }
        if (numBuf.isNotEmpty()) {
            val s = numBuf.toString()
            if (s == "-" || s == ".") return null
            val bd = s.toBigDecimalOrNull() ?: return null
            out.add(Token.Num(bd))
        }
        return out
    }
}
