package com.lernspace.app.core.math

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.geometry.Offset
import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan


internal object MathPlotExpressionParser {

    // ─────────────────────────────────────────────────────────────────────────
    // HIGH-SPEED COMPILED AST EXPRESSION EVALUATOR
    // ─────────────────────────────────────────────────────────────────────────

    private val compiledCache = java.util.concurrent.ConcurrentHashMap<String, CompiledExpr>()

    /**
     * Compiles a mathematical expression of 'x' into an optimized AST.
     * Evaluates in nanoseconds with zero object allocations and zero regex per step.
     */
    fun compile(exprStr: String): CompiledExpr? {
        val clean = cleanLatexForPlot(exprStr)
            .replace(" ", "")
            .replace("\\cdot", "*")
            .replace("\\times", "*")
        return compiledCache.getOrPut(clean) {
            try {
                val tokens = tokenize(clean)
                val parser = ExprAstParser(tokens)
                parser.parse()
            } catch (_: Exception) {
                // Fallback to safe string evaluation if syntax is complex
                val fallback = { x: Double -> evaluateAt(exprStr, x) ?: Double.NaN }
                CompiledExpr(fallback)
            }
        }
    }

    private enum class TokenType {
        NUMBER, VAR_X, PLUS, MINUS, STAR, SLASH, CARET, PERCENT, LPAREN, RPAREN, FUNC, CONST_PI, CONST_E
    }

    private data class Token(val type: TokenType, val numVal: Double = 0.0, val strVal: String = "")

    private fun tokenize(text: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0

        fun canInsertImplicitMul(): Boolean {
            if (tokens.isEmpty()) return false
            val prev = tokens.last().type
            return prev == TokenType.NUMBER || prev == TokenType.VAR_X ||
                    prev == TokenType.RPAREN || prev == TokenType.CONST_PI || prev == TokenType.CONST_E
        }

        while (i < text.length) {
            val c = text[i]
            when {
                c.isWhitespace() -> i++
                c in '0'..'9' || c == '.' -> {
                    if (canInsertImplicitMul()) tokens.add(Token(TokenType.STAR))
                    val start = i
                    while (i < text.length && (text[i] in '0'..'9' || text[i] == '.' ||
                                ((text[i] == 'e' || text[i] == 'E') && i + 1 < text.length &&
                                        (text[i + 1] in '0'..'9' || text[i + 1] == '+' || text[i + 1] == '-')))) {
                        i++
                    }
                    val num = text.substring(start, i).toDouble()
                    tokens.add(Token(TokenType.NUMBER, numVal = num))
                }
                c == 'x' || c == 'X' -> {
                    if (canInsertImplicitMul()) tokens.add(Token(TokenType.STAR))
                    tokens.add(Token(TokenType.VAR_X))
                    i++
                }
                c == '+' -> { tokens.add(Token(TokenType.PLUS)); i++ }
                c == '-' -> { tokens.add(Token(TokenType.MINUS)); i++ }
                c == '*' -> { tokens.add(Token(TokenType.STAR)); i++ }
                c == '/' -> { tokens.add(Token(TokenType.SLASH)); i++ }
                c == '^' -> { tokens.add(Token(TokenType.CARET)); i++ }
                c == '%' -> { tokens.add(Token(TokenType.PERCENT)); i++ }
                c == '(' -> {
                    if (canInsertImplicitMul()) tokens.add(Token(TokenType.STAR))
                    tokens.add(Token(TokenType.LPAREN))
                    i++
                }
                c == ')' -> { tokens.add(Token(TokenType.RPAREN)); i++ }
                c.isLetter() -> {
                    val start = i
                    while (i < text.length && text[i].isLetter()) i++
                    val word = text.substring(start, i).lowercase(Locale.ROOT)
                    when (word) {
                        "pi" -> {
                            if (canInsertImplicitMul()) tokens.add(Token(TokenType.STAR))
                            tokens.add(Token(TokenType.CONST_PI))
                        }
                        "e" -> {
                            if (canInsertImplicitMul()) tokens.add(Token(TokenType.STAR))
                            tokens.add(Token(TokenType.CONST_E))
                        }
                        else -> {
                            if (canInsertImplicitMul()) tokens.add(Token(TokenType.STAR))
                            tokens.add(Token(TokenType.FUNC, strVal = word))
                        }
                    }
                }
                else -> i++
            }
        }
        return tokens
    }

    private class ExprAstParser(private val tokens: List<Token>) {
        private var idx = 0

        private fun peek(): Token? = if (idx < tokens.size) tokens[idx] else null
        private fun next(): Token = tokens[idx++]

        fun parse(): CompiledExpr {
            val expr = parseExpression()
            return expr
        }

        private fun parseExpression(): CompiledExpr {
            var left = parseTerm()
            while (peek()?.type == TokenType.PLUS || peek()?.type == TokenType.MINUS) {
                val op = next().type
                val right = parseTerm()
                val prevLeft = left
                left = if (op == TokenType.PLUS) {
                    CompiledExpr { x -> prevLeft.eval(x) + right.eval(x) }
                } else {
                    CompiledExpr { x -> prevLeft.eval(x) - right.eval(x) }
                }
            }
            return left
        }

        private fun parseTerm(): CompiledExpr {
            var left = parseUnary()
            while (peek()?.type == TokenType.STAR || peek()?.type == TokenType.SLASH || peek()?.type == TokenType.PERCENT) {
                val op = next().type
                val right = parseUnary()
                val prevLeft = left
                left = when (op) {
                    TokenType.STAR -> CompiledExpr { x -> prevLeft.eval(x) * right.eval(x) }
                    TokenType.SLASH -> CompiledExpr { x ->
                        val d = right.eval(x)
                        if (abs(d) < 1e-13) Double.NaN else prevLeft.eval(x) / d
                    }
                    else -> CompiledExpr { x -> prevLeft.eval(x) % right.eval(x) }
                }
            }
            return left
        }

        private fun parseUnary(): CompiledExpr {
            if (peek()?.type == TokenType.PLUS) {
                next()
                return parseUnary()
            }
            if (peek()?.type == TokenType.MINUS) {
                next()
                val inner = parsePower() // Unary minus binds looser than exponentiation (-x^2 = -(x^2))
                return CompiledExpr { x -> -inner.eval(x) }
            }
            return parsePower()
        }

        private fun parsePower(): CompiledExpr {
            val base = parsePrimary()
            if (peek()?.type == TokenType.CARET) {
                next()
                val exp = parseUnary() // Right-associative with unary
                return CompiledExpr { x -> base.eval(x).pow(exp.eval(x)) }
            }
            return base
        }

        private fun parsePrimary(): CompiledExpr {
            val t = peek() ?: return CompiledExpr { Double.NaN }
            return when (t.type) {
                TokenType.NUMBER -> {
                    next()
                    val c = t.numVal
                    CompiledExpr { c }
                }
                TokenType.VAR_X -> {
                    next()
                    CompiledExpr { x -> x }
                }
                TokenType.CONST_PI -> {
                    next()
                    CompiledExpr { Math.PI }
                }
                TokenType.CONST_E -> {
                    next()
                    CompiledExpr { Math.E }
                }
                TokenType.LPAREN -> {
                    next()
                    val expr = parseExpression()
                    if (peek()?.type == TokenType.RPAREN) next()
                    expr
                }
                TokenType.FUNC -> {
                    val fnToken = next()
                    val funcName = fnToken.strVal
                    val arg = if (peek()?.type == TokenType.LPAREN) {
                        next()
                        val e = parseExpression()
                        if (peek()?.type == TokenType.RPAREN) next()
                        e
                    } else {
                        parseUnary()
                    }
                    CompiledExpr { x ->
                        val a = arg.eval(x)
                        when (funcName) {
                            "sin" -> sin(a)
                            "cos" -> cos(a)
                            "tan" -> tan(a)
                            "asin" -> asin(a)
                            "acos" -> acos(a)
                            "atan" -> atan(a)
                            "sqrt" -> if (a < 0.0) Double.NaN else sqrt(a)
                            "cbrt" -> cbrt(a)
                            "abs" -> abs(a)
                            "ln" -> if (a <= 0.0) Double.NaN else ln(a)
                            "log" -> if (a <= 0.0) Double.NaN else log10(a)
                            "exp" -> exp(a)
                            else -> a
                        }
                    }
                }
                else -> {
                    next()
                    CompiledExpr { Double.NaN }
                }
            }
        }
    }

    /**
     * Evaluates f(x) safely at a specific numerical value of x using compiled AST or fallback.
     */
    fun evaluateAt(expr: String, xVal: Double): Double? {
        val clean = MathPlotHelper.extractFunctionBody(expr)
        val xFormatted = String.format(Locale.US, "%.8f", xVal).trimEnd('0').let { if (it.endsWith('.')) "${it}0" else it }
        val substituted = clean
            .replace(Regex("(\\d)(x)", RegexOption.IGNORE_CASE), "$1*($xFormatted)")
            .replace(Regex("(\\))(\\()"), "$1*$2")
            .replace(Regex("(\\))(x)", RegexOption.IGNORE_CASE), "$1*($xFormatted)")
            .replace(Regex("(x)(\\()", RegexOption.IGNORE_CASE), "($xFormatted)*$2")
            .replace(Regex("(x)(\\d)", RegexOption.IGNORE_CASE), "($xFormatted)*$2")
            .replace("x", "($xFormatted)", ignoreCase = true)
        return evaluateExpression(substituted)
    }

    // PARAMETER EXTRACTION & DYNAMIC SLIDER SUBSTITUTION (ALA DESMOS)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Normalizes implicit algebraic multiplication (e.g. "ax + 5" -> "a*x + 5", "2x" -> "2*x", "a(x)" -> "a*(x)").
     * Preserves mathematical function names (sin, cos, tan, sqrt, log, etc.) and constants (pi, e).
     */
    fun normalizeMathExpression(expr: String): String {
        if (expr.isBlank()) return expr
        val s = expr.trim()

        val reservedWords = listOf(
            "sqrt", "cbrt", "asin", "acos", "atan", "sinh", "cosh", "tanh",
            "sin", "cos", "tan", "sec", "csc", "cot", "log", "ln", "abs",
            "exp", "max", "min", "pi"
        )

        val sb = StringBuilder()
        var i = 0
        var prevCanMul = false

        fun appendMulIfNeeded() {
            if (prevCanMul) {
                while (sb.isNotEmpty() && sb.last().isWhitespace()) {
                    sb.deleteCharAt(sb.length - 1)
                }
                sb.append('*')
            }
        }

        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> {
                    sb.append(c)
                    i++
                }
                c in '0'..'9' || c == '.' -> {
                    appendMulIfNeeded()
                    while (i < s.length && (s[i] in '0'..'9' || s[i] == '.')) {
                        sb.append(s[i])
                        i++
                    }
                    prevCanMul = true
                }
                c == '(' -> {
                    appendMulIfNeeded()
                    sb.append('(')
                    prevCanMul = false
                    i++
                }
                c == ')' -> {
                    sb.append(')')
                    prevCanMul = true
                    i++
                }
                c == '+' || c == '-' || c == '*' || c == '/' || c == '^' || c == '=' || c == ',' -> {
                    sb.append(c)
                    prevCanMul = false
                    i++
                }
                c.isLetter() -> {
                    val remaining = s.substring(i).lowercase(Locale.ROOT)
                    val matchedFunc = reservedWords.firstOrNull {
                        remaining.startsWith(it) && (remaining.length == it.length || !remaining[it.length].isLetter())
                    }

                    if (matchedFunc != null) {
                        appendMulIfNeeded()
                        sb.append(s.substring(i, i + matchedFunc.length))
                        i += matchedFunc.length
                        prevCanMul = (matchedFunc == "pi" || matchedFunc == "e")
                    } else {
                        // Single-letter variable or parameter (e.g. 'a', 'x', 'm', 'y')
                        appendMulIfNeeded()
                        sb.append(c)
                        prevCanMul = true
                        i++
                    }
                }
                else -> {
                    sb.append(c)
                    prevCanMul = false
                    i++
                }
            }
        }
        return sb.toString()
    }

    /**
     * Converts machine/evaluator explicit multiplication syntax (e.g. "2*x", "a*x", "2*(x+1)")
     * back into natural algebraic implicit notation (e.g. "2x", "ax", "2(x+1)") for display and editing.
     */
    fun denormalizeImplicitMultiplication(expr: String): String {
        if (expr.isBlank()) return expr
        var res = expr
        // 1. Angka diikuti * diikuti huruf: 2*x -> 2x, 4*x^2 -> 4x^2
        res = res.replace(Regex("""(\d+)\s*[\*·]\s*([a-zA-Z])"""), "$1$2")
        // 2. Huruf diikuti * diikuti huruf: a*x -> ax, m*x -> mx
        res = res.replace(Regex("""([a-zA-Z])\s*[\*·]\s*([a-zA-Z])"""), "$1$2")
        // 3. Angka / huruf diikuti * diikuti kurung buka: 2*(x+1) -> 2(x+1)
        res = res.replace(Regex("""(\d+|[a-zA-Z])\s*[\*·]\s*\("""), "$1(")
        // 4. Kurung tutup diikuti * diikuti kurung buka / huruf: (x+1)*(x-1) -> (x+1)(x-1)
        res = res.replace(Regex("""\)\s*[\*·]\s*(\(|[a-zA-Z])"""), ")$1")
        return res
    }

    /**
     * Extracts all single-letter parameter symbols (e.g. 'a', 'b', 'c', 'k', 'm', 'r') from an equation.
     * Excludes independent variable 'x', dependent 'y', base 'e', and calculus keywords / differentials (int, dx, etc.).
     */
    fun extractParameters(expr: String): List<Char> {
        if (expr.isBlank()) return emptyList()

        // 1. Jika merupakan integral, ambil fungsi integrannya saja (jangan sertakan notasi \int atau dx)
        val parsedInt = MathPlotHelper.parseDefiniteIntegral(expr)
        val source = if (parsedInt != null) parsedInt.functionExpr else expr

        // 2. Bersihkan sintaks LaTeX dan normalisasi ekspresi matematika
        val cleanLatex = cleanLatexForPlot(source)
        val normalized = normalizeMathExpression(cleanLatex)
        var clean = normalized.trim()
        if (clean.contains("=")) {
            val parts = clean.split("=")
            clean = if (parts[0].trim().lowercase() in listOf("y", "f(x)", "g(x)")) {
                parts[1].trim()
            } else {
                clean
            }
        }
        var stripped = clean.lowercase()
            .replace("sqrt", " ")
            .replace("cbrt", " ")
            .replace("asin", " ")
            .replace("acos", " ")
            .replace("atan", " ")
            .replace("sinh", " ")
            .replace("cosh", " ")
            .replace("tanh", " ")
            .replace("sin", " ")
            .replace("cos", " ")
            .replace("tan", " ")
            .replace("sec", " ")
            .replace("csc", " ")
            .replace("cot", " ")
            .replace("log", " ")
            .replace("ln", " ")
            .replace("abs", " ")
            .replace("exp", " ")
            .replace("max", " ")
            .replace("min", " ")
            .replace("pi", " ")
            .replace("integral", " ")
            .replace("iiint", " ")
            .replace("iint", " ")
            .replace("oint", " ")
            .replace("int", " ")
            .replace("sum", " ")
            .replace("prod", " ")
            .replace("lim", " ")
            .replace("frac", " ")
            .replace("left", " ")
            .replace("right", " ")

        // Hapus diferensial seperti dx, dy, dt, du, dv, dz, dr
        stripped = stripped.replace(Regex("""\bd[xyzuvtr]\b"""), " ")
            .replace(Regex("""(?<=[^a-zA-Z]|^)d[xyzuvtr](?=[^a-zA-Z]|$)"""), " ")

        val allowedParams = ('a'..'z').toSet() - setOf('x', 'y', 'e')
        val found = mutableListOf<Char>()
        for (i in stripped.indices) {
            val ch = stripped[i]
            if (ch in allowedParams && ch !in found) {
                found.add(ch)
            }
        }
        return found.sorted()
    }

    /**
     * Dynamically substitutes slider parameter values into a mathematical formula expression.
     */
    fun substituteParameters(expr: String, params: Map<Char, Float>): String {
        if (params.isEmpty()) return expr
        val normalized = normalizeMathExpression(expr)
        var res = normalized
        for ((param, value) in params) {
            val pattern = Regex("""(?<![a-zA-Z])$param(?![a-zA-Z])""")
            val valStr = if (abs(value - value.roundToInt()) < 0.001f) {
                value.roundToInt().toString()
            } else {
                String.format(Locale.US, "%.3f", value).trimEnd('0').trimEnd('.')
            }
            res = pattern.replace(res, "($valStr)")
        }
        return res
    }

    /**
     * Converts raw formula strings, carets (^2, ^3, etc.), and LaTeX syntax (\times, \cdot, etc.)
     * into clean, readable textbook mathematical format for graph titles, legends, and UI badges.
     */
    fun formatFormulaForDisplay(formula: String): String {
        var res = formula
            .replace("\\cdot", "·")
            .replace("\\times", "×")
            .replace("\\pm", "±")
            .replace("\\pi", "π")
            .replace("\\,", " ")
            .replace("\\quad", " ")
            .replace("\\qquad", " ")
            .replace("\\sin", "sin")
            .replace("\\cos", "cos")
            .replace("\\tan", "tan")
            .replace("\\ln", "ln")
            .replace("\\log", "log")
            .replace("\\sum", "∑")
            .replace("\\prod", "∏")
            .replace("\\lim", "lim")

        // Konversi \frac{a}{b} -> (a)/(b)
        val fracRegex = Regex("""\\(?:d|t)?frac\s*\{([^{}]+)\}\s*\{([^{}]+)\}""")
        res = fracRegex.replace(res) { "(${it.groupValues[1]})/(${it.groupValues[2]})" }

        // Konversi \sqrt{a} -> √(a)
        val sqrtRegex = Regex("""\\sqrt\s*\{([^{}]+)\}""")
        res = sqrtRegex.replace(res) { "√(${it.groupValues[1]})" }

        // Konversi \int_{a}^{b} -> ∫_{a}^{b} atau \int -> ∫
        res = res.replace("\\int", "∫")

        // Superscript exponents
        res = res
            .replace("^{2}", "²")
            .replace("^{3}", "³")
            .replace("^{4}", "⁴")
            .replace("^{5}", "⁵")
            .replace("^{6}", "⁶")
            .replace("^{7}", "⁷")
            .replace("^{8}", "⁸")
            .replace("^{9}", "⁹")
            .replace("^{0}", "⁰")
            .replace("^{1}", "¹")
            .replace("^2", "²")
            .replace("^3", "³")
            .replace("^4", "⁴")
            .replace("^5", "⁵")
            .replace("^6", "⁶")
            .replace("^7", "⁷")
            .replace("^8", "⁸")
            .replace("^9", "⁹")
            .replace("^0", "⁰")
            .replace("^1", "¹")
            .replace("^{*}", "*")
            .replace("*", "·")

        return res.trim()
    }

    // ─────────────────────────────────────────────────────────────────────────
    // GRAPH EXPRESSION EVALUATOR & LATEX NORMALIZER
    // ─────────────────────────────────────────────────────────────────────────

    fun cleanLatexForPlot(raw: String): String {
        var text = raw.trim()

        if (text.startsWith("```latex")) text = text.removePrefix("```latex").trim()
        else if (text.startsWith("```tex")) text = text.removePrefix("```tex").trim()
        else if (text.startsWith("```")) text = text.removePrefix("```").trim()
        if (text.endsWith("```")) text = text.removeSuffix("```").trim()

        if (text.startsWith("$$") && text.endsWith("$$") && text.length >= 4) {
            text = text.substring(2, text.length - 2).trim()
        } else if (text.startsWith("$") && text.endsWith("$") && text.length >= 2) {
            text = text.substring(1, text.length - 1).trim()
        } else if (text.startsWith("\\[") && text.endsWith("\\]")) {
            text = text.substring(2, text.length - 2).trim()
        } else if (text.startsWith("\\(") && text.endsWith("\\)")) {
            text = text.substring(2, text.length - 2).trim()
        }

        text = text.replace("\\times", "*")
            .replace("\\cdot", "*")
            .replace("\\div", "/")
            .replace("×", "*")
            .replace("÷", "/")
            .replace("\\pm", "+-")
            .replace("\\pi", "pi")
            .replace("\\left(", "(")
            .replace("\\right)", ")")
            .replace("\\left[", "(")
            .replace("\\right]", ")")
            .replace("\\{", "(")
            .replace("\\}", ")")
            .replace("\\,", " ")
            .replace("\\;", " ")
            .replace("\\quad", " ")
            .replace("\\qquad", " ")

        text = text.replace(Regex("(\\d+)\\s*[xX]\\s*(\\d+)"), "$1 * $2")
        text = text.replace(Regex("(\\d+)\\s*:\\s*(\\d+)"), "$1 / $2")

        if (!text.contains("\\lim")) {
            text = text.replace(Regex("""\s*(?:\\rightarrow|\\to|\\Rightarrow|\\implies|-->|->|==>|=>|→|⇒)\s*"""), " = ")
        }
        text = text.replace(Regex("""\s*>\s*$"""), " =")
        text = text.replace(Regex("""\s*(?:--|__|―|—)\s*$"""), " =")
        text = text.replace(Regex("""={2,}"""), "=")
        text = text.replace(Regex("""\s*=\s*"""), " = ")
        if (text.endsWith(" = ")) {
            text = text.trimEnd()
        }

        text = convertFractions(text)
        text = convertSquareRoots(text)

        text = text.replace("\\sin", "sin")
            .replace("\\cos", "cos")
            .replace("\\tan", "tan")
            .replace("\\ln", "ln")
            .replace("\\log", "log")
            .replace("\\sqrt", "sqrt")
            .replace("\\abs", "abs")

        return text.trim()
    }

    private fun convertFractions(input: String): String {
        var str = input
        val fracKeyword = "\\frac"
        while (str.contains(fracKeyword)) {
            val idx = str.indexOf(fracKeyword)
            var cursor = idx + fracKeyword.length
            while (cursor < str.length && str[cursor].isWhitespace()) cursor++

            if (cursor >= str.length || str[cursor] != '{') break
            val numClose = findClosingBrace(str, cursor)
            if (numClose == -1) break
            val num = str.substring(cursor + 1, numClose)

            cursor = numClose + 1
            while (cursor < str.length && str[cursor].isWhitespace()) cursor++
            if (cursor >= str.length || str[cursor] != '{') break
            val denClose = findClosingBrace(str, cursor)
            if (denClose == -1) break
            val den = str.substring(cursor + 1, denClose)

            val replacement = "(($num)/($den))"
            str = str.substring(0, idx) + replacement + str.substring(denClose + 1)
        }
        return str
    }

    private fun convertSquareRoots(input: String): String {
        var str = input
        val sqrtKeyword = "\\sqrt"
        while (str.contains(sqrtKeyword)) {
            val idx = str.indexOf(sqrtKeyword)
            var cursor = idx + sqrtKeyword.length
            while (cursor < str.length && str[cursor].isWhitespace()) cursor++

            var rootIndex: String? = null
            if (cursor < str.length && str[cursor] == '[') {
                val closeBracket = str.indexOf(']', cursor)
                if (closeBracket != -1) {
                    rootIndex = str.substring(cursor + 1, closeBracket)
                    cursor = closeBracket + 1
                }
            }

            while (cursor < str.length && str[cursor].isWhitespace()) cursor++
            if (cursor >= str.length || str[cursor] != '{') break
            val closeBrace = findClosingBrace(str, cursor)
            if (closeBrace == -1) break
            val content = str.substring(cursor + 1, closeBrace)

            val replacement = if (rootIndex != null) {
                "(($content)^(1/($rootIndex)))"
            } else {
                "sqrt($content)"
            }
            str = str.substring(0, idx) + replacement + str.substring(closeBrace + 1)
        }
        return str
    }

    private fun findClosingBrace(str: String, openIdx: Int): Int {
        var depth = 0
        for (i in openIdx until str.length) {
            if (str[i] == '{') depth++
            else if (str[i] == '}') {
                depth--
                if (depth == 0) return i
            }
        }
        return -1
    }

    fun evaluateExpression(str: String): Double? {
        val cleaned = str.replace(" ", "")
            .replace("pi", Math.PI.toString())
            .replace("e", Math.E.toString())

        return try {
            val parser = NumericExpressionParser(cleaned)
            val result = parser.parse()
            if (result.isNaN() || result.isInfinite()) null else result
        } catch (_: Exception) {
            null
        }
    }

    private class NumericExpressionParser(private val text: String) {
        private var pos = -1
        private var ch = ' '

        private fun nextChar() {
            pos++
            ch = if (pos < text.length) text[pos] else '\u0000'
        }

        private fun eat(charToEat: Char): Boolean {
            while (ch == ' ') nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < text.length) throw RuntimeException("Unexpected: '$ch'")
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                when {
                    eat('+') -> x += parseTerm()
                    eat('-') -> x -= parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                when {
                    eat('*') -> x *= parseFactor()
                    eat('/') -> {
                        val divisor = parseFactor()
                        if (abs(divisor) < 1e-12) throw ArithmeticException("Division by zero")
                        x /= divisor
                    }
                    eat('%') -> x %= parseFactor()
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+')) return +parseFactor()
            if (eat('-')) return -parseFactor()

            var x: Double
            val startPos = pos

            if (eat('(')) {
                x = parseExpression()
                eat(')')
            } else if (ch in '0'..'9' || ch == '.') {
                while (ch in '0'..'9' || ch == '.' || ch == 'e' || ch == 'E' || ((ch == '+' || ch == '-') && pos > startPos && (text[pos - 1] == 'e' || text[pos - 1] == 'E'))) nextChar()
                x = text.substring(startPos, pos).toDouble()
            } else if (ch in 'a'..'z' || ch in 'A'..'Z') {
                while (ch in 'a'..'z' || ch in 'A'..'Z') nextChar()
                val func = text.substring(startPos, pos).lowercase(Locale.ROOT)
                val arg = if (eat('(')) {
                    val a = parseExpression()
                    eat(')')
                    a
                } else {
                    parseFactor()
                }

                x = when (func) {
                    "sqrt" -> sqrt(arg)
                    "cbrt" -> cbrt(arg)
                    "sin" -> sin(arg)
                    "cos" -> cos(arg)
                    "tan" -> tan(arg)
                    "asin" -> asin(arg)
                    "acos" -> acos(arg)
                    "atan" -> atan(arg)
                    "ln" -> ln(arg)
                    "log" -> log10(arg)
                    "abs" -> abs(arg)
                    "floor" -> floor(arg)
                    "ceil" -> ceil(arg)
                    "round" -> kotlin.math.round(arg)
                    else -> throw RuntimeException("Unknown function: $func")
                }
            } else {
                throw RuntimeException("Unexpected: '$ch'")
            }

            if (eat('^')) x = x.pow(parseFactor())
            return x
        }
    }
}
