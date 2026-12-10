package com.lernspace.app.ui.workspace.mathnotes

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class MathEvalResult(
    val value: Double,
    val formatted: String
)

/**
 * Pure-JVM fast arithmetic and scientific math expression evaluator for instant Math Notes.
 */
object LocalMathSolver {

    private enum class TokType {
        NUMBER, IDENT, PLUS, MINUS, MUL, DIV, POW, MOD, BANG, LPAREN, RPAREN
    }

    private data class Tok(val type: TokType, val text: String = "", val numVal: Double = 0.0)

    fun evaluate(
        expression: String,
        variables: Map<String, Double> = emptyMap()
    ): MathEvalResult? {
        val normalized = expression.trim()
        if (normalized.isEmpty()) return null

        val tokens = tokenize(normalized) ?: return null
        if (tokens.isEmpty()) return null

        return try {
            val parser = Parser(tokens, variables)
            val value = parser.parseExpression()
            if (!parser.isAtEnd()) return null
            val formatted = formatNumber(value) ?: return null
            MathEvalResult(value = value, formatted = formatted)
        } catch (_: Exception) {
            null
        }
    }

    fun formatNumber(value: Double): String? {
        if (value.isNaN() || value.isInfinite() || abs(value) > 1e12) return null

        val roundedLong = value.roundToLong()
        if (abs(value - roundedLong.toDouble()) < 1e-8) {
            return if (roundedLong == 0L) "0" else roundedLong.toString()
        }

        val cleanedZero = if (abs(value) < 1e-9) 0.0 else value
        val raw = String.format(Locale.US, "%.4f", cleanedZero)
            .trimEnd('0')
            .trimEnd('.')
        return if (raw == "-0" || raw.isEmpty()) "0" else raw
    }

    private fun tokenize(input: String): List<Tok>? {
        val raw = input
            .replace("×", "*")
            .replace("·", "*")
            .replace("•", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("–", "-")
            .replace("—", "-")
            .replace("π", "pi")
            .replace("²", "^2")
            .replace("³", "^3")

        val tokens = mutableListOf<Tok>()
        var i = 0

        val functionNames = setOf(
            "sqrt", "cbrt", "abs", "sin", "cos", "tan", "asin", "acos", "atan", "ln", "log"
        )

        fun prevCanImplicitMultiply(beforeLParen: Boolean = false): Boolean {
            val last = tokens.lastOrNull() ?: return false
            return when (last.type) {
                TokType.NUMBER, TokType.RPAREN, TokType.BANG -> true
                TokType.IDENT -> !(beforeLParen && last.text in functionNames)
                else -> false
            }
        }

        while (i < raw.length) {
            val ch = raw[i]
            when {
                ch.isWhitespace() -> i++
                ch in '0'..'9' || ch == '.' -> {
                    if (prevCanImplicitMultiply()) tokens.add(Tok(TokType.MUL))
                    val start = i
                    var dotCount = 0
                    while (i < raw.length && (raw[i] in '0'..'9' || raw[i] == '.')) {
                        if (raw[i] == '.') {
                            dotCount++
                            if (dotCount > 1) return null
                        }
                        i++
                    }
                    val numStr = raw.substring(start, i)
                    if (numStr == ".") return null
                    val num = numStr.toDoubleOrNull() ?: return null
                    tokens.add(Tok(TokType.NUMBER, text = numStr, numVal = num))
                }
                ch.isLetter() -> {
                    if (prevCanImplicitMultiply()) tokens.add(Tok(TokType.MUL))
                    val start = i
                    while (i < raw.length && raw[i].isLetter()) i++
                    val ident = raw.substring(start, i).lowercase(Locale.US)
                    tokens.add(Tok(TokType.IDENT, text = ident))
                }
                ch == '+' -> { tokens.add(Tok(TokType.PLUS)); i++ }
                ch == '-' -> { tokens.add(Tok(TokType.MINUS)); i++ }
                ch == '*' -> { tokens.add(Tok(TokType.MUL)); i++ }
                ch == '/' -> { tokens.add(Tok(TokType.DIV)); i++ }
                ch == '^' -> { tokens.add(Tok(TokType.POW)); i++ }
                ch == '%' -> { tokens.add(Tok(TokType.MOD)); i++ }
                ch == '!' -> { tokens.add(Tok(TokType.BANG)); i++ }
                ch == '(' || ch == '[' || ch == '{' -> {
                    if (prevCanImplicitMultiply(beforeLParen = true)) tokens.add(Tok(TokType.MUL))
                    tokens.add(Tok(TokType.LPAREN))
                    i++
                }
                ch == ')' || ch == ']' || ch == '}' -> {
                    tokens.add(Tok(TokType.RPAREN))
                    i++
                }
                else -> return null
            }
        }
        return tokens
    }

    private class Parser(
        private val tokens: List<Tok>,
        private val variables: Map<String, Double>
    ) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= tokens.size

        private fun peek(): Tok? = tokens.getOrNull(pos)

        private fun consume(): Tok = tokens[pos++]

        fun parseExpression(): Double = parseAdditive()

        private fun parseAdditive(): Double {
            var left = parseMultiplicative()
            while (true) {
                when (peek()?.type) {
                    TokType.PLUS -> {
                        consume()
                        left += parseMultiplicative()
                    }
                    TokType.MINUS -> {
                        consume()
                        left -= parseMultiplicative()
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseMultiplicative(): Double {
            var left = parseUnary()
            while (true) {
                when (peek()?.type) {
                    TokType.MUL -> {
                        consume()
                        left *= parseUnary()
                    }
                    TokType.DIV -> {
                        consume()
                        val right = parseUnary()
                        if (abs(right) < 1e-15) throw ArithmeticException("Division by zero")
                        left /= right
                    }
                    TokType.MOD -> {
                        consume()
                        val next = peek()?.type
                        // Percentage suffix (e.g. "50%") vs modulo ("10 % 3")
                        if (next == null || next == TokType.RPAREN || next == TokType.PLUS ||
                            next == TokType.MINUS || next == TokType.MUL || next == TokType.DIV
                        ) {
                            left /= 100.0
                        } else {
                            val right = parseUnary()
                            if (abs(right) < 1e-15) throw ArithmeticException("Modulo by zero")
                            left %= right
                        }
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseUnary(): Double {
            return when (peek()?.type) {
                TokType.PLUS -> {
                    consume()
                    parseUnary()
                }
                TokType.MINUS -> {
                    consume()
                    -parseUnary()
                }
                else -> parsePower()
            }
        }

        private fun parsePower(): Double {
            val base = parsePostfix()
            if (peek()?.type == TokType.POW) {
                consume()
                // Right-associative exponentiation, allowing unary signs in exponent (e.g., 2^-3)
                val exp = parseUnary()
                return base.pow(exp)
            }
            return base
        }

        private fun parsePostfix(): Double {
            var value = parsePrimary()
            while (peek()?.type == TokType.BANG) {
                consume()
                val n = value.roundToLong()
                if (abs(value - n.toDouble()) > 1e-8 || n < 0 || n > 20) {
                    throw IllegalArgumentException("Invalid factorial operand")
                }
                var fact = 1L
                for (k in 2L..n) fact *= k
                value = fact.toDouble()
            }
            return value
        }

        private fun parsePrimary(): Double {
            val tok = peek() ?: throw IllegalArgumentException("Unexpected end of expression")
            return when (tok.type) {
                TokType.NUMBER -> {
                    consume()
                    tok.numVal
                }
                TokType.LPAREN -> {
                    consume()
                    val inner = parseExpression()
                    if (peek()?.type != TokType.RPAREN) {
                        throw IllegalArgumentException("Missing closing parenthesis")
                    }
                    consume()
                    inner
                }
                TokType.IDENT -> {
                    consume()
                    when (tok.text) {
                        "pi" -> PI
                        "e" -> kotlin.math.E
                        "sqrt", "cbrt", "abs", "sin", "cos", "tan", "asin", "acos", "atan", "ln", "log" -> {
                            val arg = if (peek()?.type == TokType.LPAREN) {
                                consume()
                                val inner = parseExpression()
                                if (peek()?.type != TokType.RPAREN) {
                                    throw IllegalArgumentException("Missing closing parenthesis in ${tok.text}")
                                }
                                consume()
                                inner
                            } else {
                                parseUnary()
                            }
                            applyFunction(tok.text, arg)
                        }
                        else -> {
                            variables[tok.text]
                                ?: throw IllegalArgumentException("Unknown identifier: ${tok.text}")
                        }
                    }
                }
                else -> throw IllegalArgumentException("Unexpected token: $tok")
            }
        }

        private fun applyFunction(name: String, arg: Double): Double = when (name) {
            "sqrt" -> if (arg < 0.0) throw ArithmeticException("Negative sqrt") else sqrt(arg)
            "cbrt" -> cbrt(arg)
            "abs" -> abs(arg)
            "sin" -> sin(arg)
            "cos" -> cos(arg)
            "tan" -> tan(arg)
            "asin" -> asin(arg)
            "acos" -> acos(arg)
            "atan" -> atan(arg)
            "ln" -> if (arg <= 0.0) throw ArithmeticException("Non-positive ln") else ln(arg)
            "log" -> if (arg <= 0.0) throw ArithmeticException("Non-positive log") else log10(arg)
            else -> throw IllegalArgumentException("Unsupported function: $name")
        }
    }
}
