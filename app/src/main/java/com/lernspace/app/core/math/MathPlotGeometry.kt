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


internal object MathPlotGeometry {

    // ─────────────────────────────────────────────────────────────────────────
    // CIRCLE EQUATION PARSER & GEOMETRY ANALYZER
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Parses standard or general circle equations into structured CircleData.
     * Supports both fixed numerical equations and dynamic parameter variables (e.g. 'r', 'h', 'k').
     * Supported formats:
     * - (x - h)^2 + (y - k)^2 = r^2   (e.g. (x-2)^2 + (y-3)^2 = 16 or (x-h)^2 + (y-k)^2 = r^2)
     * - (x + h)^2 + (y + k)^2 = r^2   (e.g. (x+1)^2 + (y-4)^2 = 25)
     * - x^2 + y^2 = r                 (e.g. x^2 + y^2 = r, where 'r' is direct radius parameter)
     * - x^2 + y^2 = r^2               (e.g. x^2 + y^2 = 25 or x^2 + y^2 = r^2)
     * - x^2 + (y - k)^2 = r^2         (e.g. x^2 + (y-2)^2 = 9)
     * - (x - h)^2 + y^2 = r^2         (e.g. (x-3)^2 + y^2 = 4)
     * - General form: x^2 + y^2 + Ax + By + C = 0
     * - General form with RHS: x^2 + y^2 + Ax + By = D
     */
    fun parseCircle(raw: String, params: Map<Char, Float> = emptyMap()): CircleData? {
        if (raw.isBlank()) return null

        // 1. Normalize LaTeX and syntax
        var s = MathPlotExpressionParser.cleanLatexForPlot(raw).lowercase().replace(" ", "")
        s = s.replace("\\left", "").replace("\\right", "")
        s = s.replace("^{2.0}", "^2").replace("^{2}", "^2")
        s = s.replace("^{3}", "^3") // will fail circle check if cubed
        s = s.replace("{", "(").replace("}", ")")
        s = s.replace("--", "+").replace("+-", "-").replace("-+", "-")
        s = s.trim('$', ' ')

        if (!s.contains('x') || !s.contains('y') || !s.contains('=')) return null
        if (s.contains("^3") || s.contains("^4") || s.contains("z")) return null

        // Determine effective parameter map (with intelligent defaults if not yet populated)
        val detected = MathPlotExpressionParser.extractParameters(s)
        val effParams = if (detected.isNotEmpty()) {
            val map = HashMap<Char, Float>()
            for (p in detected) {
                map[p] = params[p] ?: if (p in listOf('a', 'b', 'm')) 1f else if (p == 'r') 3f else 0f
            }
            map
        } else {
            params
        }

        // Check 1: Standard Form (x - h)^2 + (y - k)^2 = R (with parameter support)
        val stdCircle = parseStandardCircle(s, raw, effParams)
        if (stdCircle != null) return stdCircle

        // Check 2: General Form x^2 + y^2 + Ax + By + C = 0 (with parameter support)
        val substituted = if (effParams.isNotEmpty()) MathPlotExpressionParser.substituteParameters(s, effParams) else s
        val genCircle = parseGeneralCircle(substituted, raw)
        if (genCircle != null) return genCircle

        return null
    }

    private fun parseStandardCircle(s: String, rawOriginal: String, params: Map<Char, Float> = emptyMap()): CircleData? {
        val parts = s.split("=")
        if (parts.size != 2) return null

        val rawLhs = parts[0]
        val rawRhs = parts[1]

        // 1. Evaluate radius from RHS
        // Case A: RHS is explicitly a single radius parameter (e.g. "= r")
        val radius: Float = if (rawRhs == "r" || rawRhs == "(r)") {
            val rVal = params['r'] ?: 3f
            abs(rVal).coerceAtLeast(0.01f)
        } else {
            // Substitute params in RHS if any
            val subRhs = if (params.isNotEmpty()) MathPlotExpressionParser.substituteParameters(rawRhs, params) else rawRhs
            val rSquared = MathPlotExpressionParser.evaluateExpression(subRhs) ?: return null
            if (rSquared <= 1e-6) return null
            sqrt(rSquared).toFloat()
        }

        // 2. Normalize and substitute LHS
        val subLhs = if (params.isNotEmpty()) MathPlotExpressionParser.substituteParameters(rawLhs, params) else rawLhs

        // Normalize substituted parentheses:
        // Replace -(number) or +(number) e.g. -(2) -> -2, +(3) -> +3
        var lhsNorm = subLhs
        lhsNorm = Regex("""([+-])\(([+-]?\d+(?:\.\d+)?)\)""").replace(lhsNorm) { mr ->
            val sign = mr.groupValues[1]
            val inner = mr.groupValues[2]
            if (sign == "-") {
                if (inner.startsWith("-")) "+${inner.drop(1)}"
                else if (inner.startsWith("+")) "-${inner.drop(1)}"
                else "-$inner"
            } else {
                if (inner.startsWith("+")) "+${inner.drop(1)}"
                else if (inner.startsWith("-")) inner
                else "+$inner"
            }
        }
        // Normalize (x-(0))^2 or (x-0)^2 or (x+0)^2 or (x)^2 -> x^2
        lhsNorm = Regex("""\(([xy])[+-]0(?:\.0+)?\)\^2""").replace(lhsNorm) { mr ->
            "${mr.groupValues[1]}^2"
        }
        lhsNorm = Regex("""\(([xy])\)\^2""").replace(lhsNorm) { mr ->
            "${mr.groupValues[1]}^2"
        }

        // Match term X: (x - h)^2 or (x + h)^2 or x^2
        var h = 0f
        var k = 0f
        var foundX = false
        var foundY = false

        // Pattern for (x - a)^2 or (x + a)^2
        val xParenMatch = Regex("""\((?:x([+-][0-9.]+))\)\^2""").find(lhsNorm)
        if (xParenMatch != null) {
            val signVal = xParenMatch.groupValues[1].toDoubleOrNull() ?: return null
            h = -signVal.toFloat() // (x - 2)^2 -> h = 2
            foundX = true
        } else if (lhsNorm.contains("x^2") || lhsNorm.contains("(x)^2")) {
            h = 0f
            foundX = true
        }

        // Pattern for (y - b)^2 or (y + b)^2
        val yParenMatch = Regex("""\((?:y([+-][0-9.]+))\)\^2""").find(lhsNorm)
        if (yParenMatch != null) {
            val signVal = yParenMatch.groupValues[1].toDoubleOrNull() ?: return null
            k = -signVal.toFloat() // (y - 3)^2 -> k = 3
            foundY = true
        } else if (lhsNorm.contains("y^2") || lhsNorm.contains("(y)^2")) {
            k = 0f
            foundY = true
        }

        if (!foundX || !foundY) return null

        // Build clean standard & general strings
        val stdStr = formatStandardCircleString(h, k, radius)
        val genStr = formatGeneralCircleString(h, k, radius)

        return CircleData(
            centerX = h,
            centerY = k,
            radius = radius,
            rawEquation = rawOriginal,
            standardEquation = stdStr,
            generalEquation = genStr
        )
    }

    private fun parseGeneralCircle(s: String, rawOriginal: String): CircleData? {
        // Form: lhs = rhs -> lhs - (rhs) = 0
        val parts = s.split("=")
        if (parts.size != 2) return null

        val leftStr = parts[0]
        val rightStr = parts[1]

        // Parse polynomial terms of lhs and rhs
        val lhsTerms = extractPolynomialTerms(leftStr) ?: return null
        val rhsTerms = extractPolynomialTerms(rightStr) ?: return null

        // Combine into single equation: coeff_left - coeff_right
        val aX2 = lhsTerms.coeffX2 - rhsTerms.coeffX2
        val aY2 = lhsTerms.coeffY2 - rhsTerms.coeffY2
        val aXY = lhsTerms.coeffXY - rhsTerms.coeffXY
        val aX = lhsTerms.coeffX - rhsTerms.coeffX
        val aY = lhsTerms.coeffY - rhsTerms.coeffY
        val aConst = lhsTerms.coeffConst - rhsTerms.coeffConst

        // Conic check for circle:
        // 1. No xy term
        // 2. coeff(x^2) == coeff(y^2) > 0
        if (abs(aXY) > 1e-5) return null
        if (abs(aX2 - aY2) > 1e-4) return null
        if (aX2 <= 1e-6) return null

        // Normalize dividing by M = coeff(x^2)
        val m = aX2
        val capA = aX / m
        val capB = aY / m
        val capC = aConst / m

        // Center: h = -A/2, k = -B/2
        val h = (-capA / 2.0).toFloat()
        val k = (-capB / 2.0).toFloat()

        // r^2 = h^2 + k^2 - C
        val rSq = (h.toDouble() * h.toDouble() + k.toDouble() * k.toDouble() - capC)
        if (rSq <= 1e-5) return null

        val radius = sqrt(rSq).toFloat()
        val stdStr = formatStandardCircleString(h, k, radius)
        val genStr = formatGeneralCircleString(h, k, radius)

        return CircleData(
            centerX = h,
            centerY = k,
            radius = radius,
            rawEquation = rawOriginal,
            standardEquation = stdStr,
            generalEquation = genStr
        )
    }

    private data class PolyTerms(
        val coeffX2: Double = 0.0,
        val coeffY2: Double = 0.0,
        val coeffXY: Double = 0.0,
        val coeffX: Double = 0.0,
        val coeffY: Double = 0.0,
        val coeffConst: Double = 0.0
    )

    private fun extractPolynomialTerms(expr: String): PolyTerms? {
        if (expr.isEmpty()) return PolyTerms()
        var cur = expr.replace("-", "+-")
        if (cur.startsWith("+-")) cur = "-" + cur.substring(2)
        val tokens = cur.split("+").filter { it.isNotBlank() }

        var cx2 = 0.0
        var cy2 = 0.0
        var cxy = 0.0
        var cx = 0.0
        var cy = 0.0
        var cconst = 0.0

        for (tok in tokens) {
            val t = tok.trim()
            when {
                t.contains("xy") || t.contains("yx") -> {
                    val coeffStr = t.replace("xy", "").replace("yx", "").replace("*", "")
                    val coeff = parseCoeff(coeffStr) ?: return null
                    cxy += coeff
                }
                t.contains("x^2") || t.contains("x*x") -> {
                    val coeffStr = t.replace("x^2", "").replace("x*x", "").replace("*", "")
                    val coeff = parseCoeff(coeffStr) ?: return null
                    cx2 += coeff
                }
                t.contains("y^2") || t.contains("y*y") -> {
                    val coeffStr = t.replace("y^2", "").replace("y*y", "").replace("*", "")
                    val coeff = parseCoeff(coeffStr) ?: return null
                    cy2 += coeff
                }
                t.contains("x") -> {
                    val coeffStr = t.replace("x", "").replace("*", "")
                    val coeff = parseCoeff(coeffStr) ?: return null
                    cx += coeff
                }
                t.contains("y") -> {
                    val coeffStr = t.replace("y", "").replace("*", "")
                    val coeff = parseCoeff(coeffStr) ?: return null
                    cy += coeff
                }
                else -> {
                    val v = MathPlotExpressionParser.evaluateExpression(t) ?: return null
                    cconst += v
                }
            }
        }
        return PolyTerms(cx2, cy2, cxy, cx, cy, cconst)
    }

    private fun parseCoeff(s: String): Double? {
        if (s.isEmpty() || s == "+") return 1.0
        if (s == "-") return -1.0
        val cleaned = if (s.startsWith("/")) "1$s" else if (s.startsWith("-/")) "-1" + s.substring(1) else if (s.startsWith("+/")) "1" + s.substring(1) else s
        return MathPlotExpressionParser.evaluateExpression(cleaned)
    }

    private fun formatStandardCircleString(h: Float, k: Float, r: Float): String {
        val xPart = when {
            abs(h) < 0.001f -> "x^2"
            h > 0 -> "(x - ${MathPlotHelper.formatNumber(h)})^2"
            else -> "(x + ${MathPlotHelper.formatNumber(-h)})^2"
        }
        val yPart = when {
            abs(k) < 0.001f -> "y^2"
            k > 0 -> "(y - ${MathPlotHelper.formatNumber(k)})^2"
            else -> "(y + ${MathPlotHelper.formatNumber(-k)})^2"
        }
        val rSq = r * r
        return "$xPart + $yPart = ${MathPlotHelper.formatNumber(rSq)}"
    }

    private fun formatGeneralCircleString(h: Float, k: Float, r: Float): String {
        val a = -2f * h
        val b = -2f * k
        val c = h * h + k * k - r * r

        val sb = StringBuilder("x^2 + y^2")
        if (abs(a) > 0.001f) {
            sb.append(if (a > 0) " + ${MathPlotHelper.formatNumber(a)}x" else " - ${MathPlotHelper.formatNumber(-a)}x")
        }
        if (abs(b) > 0.001f) {
            sb.append(if (b > 0) " + ${MathPlotHelper.formatNumber(b)}y" else " - ${MathPlotHelper.formatNumber(-b)}y")
        }
        if (abs(c) > 0.001f) {
            sb.append(if (c > 0) " + ${MathPlotHelper.formatNumber(c)}" else " - ${MathPlotHelper.formatNumber(-c)}")
        }
        sb.append(" = 0")
        return sb.toString()
    }

    /**
     * Extracts mathematical key points for a circle (Center, Extrema, Intercepts).
     */
    fun getCircleKeyPoints(circle: CircleData): List<KeyPoint> {
        val res = mutableListOf<KeyPoint>()

        // 1. Center P(h, k)
        res.add(
            KeyPoint(
                x = circle.centerX,
                y = circle.centerY,
                type = KeyPointType.CIRCLE_CENTER,
                label = "Pusat Lingkaran",
                detail = "P(${MathPlotHelper.formatNumber(circle.centerX)}, ${MathPlotHelper.formatNumber(circle.centerY)})"
            )
        )

        // 2. Extrema points (Top, Bottom, Left, Right)
        val h = circle.centerX
        val k = circle.centerY
        val r = circle.radius

        res.add(KeyPoint(h, k + r, KeyPointType.CIRCLE_EXTREMA, "Puncak Atas", "(${MathPlotHelper.formatNumber(h)}, ${MathPlotHelper.formatNumber(k + r)})"))
        res.add(KeyPoint(h, k - r, KeyPointType.CIRCLE_EXTREMA, "Puncak Bawah", "(${MathPlotHelper.formatNumber(h)}, ${MathPlotHelper.formatNumber(k - r)})"))
        res.add(KeyPoint(h - r, k, KeyPointType.CIRCLE_EXTREMA, "Paling Kiri", "(${MathPlotHelper.formatNumber(h - r)}, ${MathPlotHelper.formatNumber(k)})"))
        res.add(KeyPoint(h + r, k, KeyPointType.CIRCLE_EXTREMA, "Paling Kanan", "(${MathPlotHelper.formatNumber(h + r)}, ${MathPlotHelper.formatNumber(k)})"))

        // 3. X-intercepts (y = 0): (x - h)^2 + k^2 = r^2 -> x = h +- sqrt(r^2 - k^2)
        if (abs(k) <= r) {
            val deltaX = sqrt((r * r - k * k).toDouble()).toFloat()
            val x1 = h - deltaX
            val x2 = h + deltaX
            res.add(KeyPoint(x1, 0f, KeyPointType.X_INTERCEPT, "Potong X", "(${MathPlotHelper.formatNumber(x1)}, 0)"))
            if (abs(x1 - x2) > 0.01f) {
                res.add(KeyPoint(x2, 0f, KeyPointType.X_INTERCEPT, "Potong X", "(${MathPlotHelper.formatNumber(x2)}, 0)"))
            }
        }

        // 4. Y-intercepts (x = 0): h^2 + (y - k)^2 = r^2 -> y = k +- sqrt(r^2 - h^2)
        if (abs(h) <= r) {
            val deltaY = sqrt((r * r - h * h).toDouble()).toFloat()
            val y1 = k - deltaY
            val y2 = k + deltaY
            res.add(KeyPoint(0f, y1, KeyPointType.Y_INTERCEPT, "Potong Y", "(0, ${MathPlotHelper.formatNumber(y1)})"))
            if (abs(y1 - y2) > 0.01f) {
                res.add(KeyPoint(0f, y2, KeyPointType.Y_INTERCEPT, "Potong Y", "(0, ${MathPlotHelper.formatNumber(y2)})"))
            }
        }

        return res
    }

    // ─────────────────────────────────────────────────────────────────────────
    // LINEAR & IMPLICIT EQUATION PARSER (2x + 3y = 6, x - y = 0, x = 3, 2x = 8)
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Parses implicit or explicit linear equations:
     * - Standard implicit form: 2x + 3y = 6, x - y = 0, 3x - 4y + 12 = 0
     * - Vertical lines: x = 3, 2x = 8, x = -2
     * - Horizontal lines: y = 4, 3y = 12
     */

    fun parseLinearEquation(raw: String): LinearEquationData? {
        val clean = MathPlotExpressionParser.cleanLatexForPlot(raw).replace(" ", "").lowercase()
            .replace("\\cdot", "*").replace("\\times", "*")

        // Exclude higher degrees and trigonometric/transcendental functions
        if (clean.contains("^") || clean.contains("sin") || clean.contains("cos") ||
            clean.contains("tan") || clean.contains("sqrt") || clean.contains("log") ||
            clean.contains("ln") || clean.contains("abs")
        ) {
            return null
        }

        if (!clean.contains("=")) return null
        val parts = clean.split("=")
        if (parts.size != 2) return null

        val lhsTerms = extractPolynomialTerms(parts[0]) ?: return null
        val rhsTerms = extractPolynomialTerms(parts[1]) ?: return null

        // Must not have quadratic or cross terms
        if (abs(lhsTerms.coeffX2) > 1e-5 || abs(rhsTerms.coeffX2) > 1e-5 ||
            abs(lhsTerms.coeffY2) > 1e-5 || abs(rhsTerms.coeffY2) > 1e-5 ||
            abs(lhsTerms.coeffXY) > 1e-5 || abs(rhsTerms.coeffXY) > 1e-5
        ) {
            return null
        }

        val a = (lhsTerms.coeffX - rhsTerms.coeffX).toFloat()
        val b = (lhsTerms.coeffY - rhsTerms.coeffY).toFloat()
        val c = (lhsTerms.coeffConst - rhsTerms.coeffConst).toFloat()

        // If no variables present (e.g. 5 = 5), not a line
        if (abs(a) < 1e-5f && abs(b) < 1e-5f) return null

        return if (abs(b) < 1e-5f) {
            // Vertical line: a * x + c = 0 -> x = -c / a
            val vx = -c / a
            LinearEquationData(
                a = a,
                b = 0f,
                c = c,
                isVertical = true,
                verticalX = vx,
                slope = Float.POSITIVE_INFINITY,
                yIntercept = Float.NaN,
                standardEquation = "x = ${MathPlotHelper.formatNumber(vx)}",
                functionExpr = ""
            )
        } else {
            // Slope-intercept form: y = (-a/b)x + (-c/b)
            val slope = -a / b
            val yInt = -c / b
            val functionExpr = "(-($a) * x - ($c)) / ($b)"

            val stdEq = when {
                abs(a) < 1e-4f -> "y = ${MathPlotHelper.formatNumber(yInt)}"
                abs(b - 1f) < 1e-4f && abs(slope - 1f) < 1e-4f && abs(yInt) < 1e-4f -> "y = x"
                else -> {
                    val aStr = if (abs(a - 1f) < 1e-4f) "x" else if (abs(a + 1f) < 1e-4f) "-x" else "${MathPlotHelper.formatNumber(a)}x"
                    val bStr = when {
                        abs(b - 1f) < 1e-4f -> " + y"
                        abs(b + 1f) < 1e-4f -> " - y"
                        b > 0 -> " + ${MathPlotHelper.formatNumber(b)}y"
                        else -> " - ${MathPlotHelper.formatNumber(-b)}y"
                    }
                    val rhsConst = -c
                    "$aStr$bStr = ${MathPlotHelper.formatNumber(rhsConst)}"
                }
            }

            LinearEquationData(
                a = a,
                b = b,
                c = c,
                isVertical = false,
                verticalX = 0f,
                slope = slope,
                yIntercept = yInt,
                standardEquation = stdEq,
                functionExpr = functionExpr
            )
        }
    }

    fun parseYRelation(raw: String): MathPlotHelper.YRelationData? {
        if (raw.isBlank()) return null
        var s = MathPlotExpressionParser.cleanLatexForPlot(raw).lowercase().replace(" ", "")
        s = s.replace("^{2.0}", "^2").replace("^{2}", "^2")
        if (!s.contains("=")) return null

        // 1. Direct form: x = f(y) (where RHS contains 'y' and not 'x')
        if (s.startsWith("x=") && s.contains("y") && !s.substring(2).contains("x")) {
            val rhs = s.substring(2).trim()
            val keyPts = mutableListOf<KeyPoint>()

            val comp = MathPlotExpressionParser.compile(rhs.replace("y", "x"))
            if (comp != null) {
                val x0 = comp.eval(0.0)
                if (!x0.isNaN() && !x0.isInfinite() && abs(x0) < 2000.0) {
                    val x0F = x0.toFloat()
                    keyPts.add(KeyPoint(x0F, 0f, KeyPointType.X_INTERCEPT, "Potong X", "(${MathPlotHelper.formatNumber(x0F)}, 0)"))
                }

                // Sample roots where x(y) = 0
                for (stepY in -20..20) {
                    val yA = stepY.toDouble()
                    val yB = (stepY + 1).toDouble()
                    val xA = comp.eval(yA)
                    val xB = comp.eval(yB)
                    if (!xA.isNaN() && !xB.isNaN() && (xA * xB <= 0.0)) {
                        var low = yA
                        var high = yB
                        for (iter in 0 until 18) {
                            val mid = (low + high) / 2.0
                            val xm = comp.eval(mid)
                            if (abs(xm) < 1e-7) { low = mid; break }
                            if (xA * xm <= 0.0) high = mid else low = mid
                        }
                        val yValF = low.toFloat()
                        keyPts.add(KeyPoint(0f, yValF, KeyPointType.Y_INTERCEPT, "Potong Y", "(0, ${MathPlotHelper.formatNumber(yValF)})"))
                    }
                }
            }

            return MathPlotHelper.YRelationData(
                standardEquation = "x = $rhs",
                isXFunctionOfY = true,
                xExprOfY = rhs,
                keyPoints = keyPts.distinctBy { Triple(it.type, (it.x * 100).roundToInt(), (it.y * 100).roundToInt()) }
            )
        }

        // 2. Form: y^2 = RHS or (y - k)^2 = RHS
        val parts = s.split("=")
        if (parts.size != 2) return null
        var lhs = parts[0].trim()
        var rhs = parts[1].trim()

        var k = 0f
        var isYPower = false

        if (lhs == "y^2") {
            isYPower = true
            k = 0f
        } else {
            val yMatch = Regex("""^\(?y([+-]\d*\.?\d+)\)?\^2$""").find(lhs)
            if (yMatch != null) {
                isYPower = true
                val shift = yMatch.groupValues[1].toFloatOrNull() ?: 0f
                k = -shift
            }
        }

        // Handle inverted: RHS is y^2 or (y - k)^2
        if (!isYPower && (rhs == "y^2" || Regex("""^\(?y([+-]\d*\.?\d+)\)?\^2$""").matches(rhs))) {
            val tmp = lhs
            lhs = rhs
            rhs = tmp
            if (lhs == "y^2") {
                isYPower = true
                k = 0f
            } else {
                val yMatch = Regex("""^\(?y([+-]\d*\.?\d+)\)?\^2$""").find(lhs)
                if (yMatch != null) {
                    isYPower = true
                    val shift = yMatch.groupValues[1].toFloatOrNull() ?: 0f
                    k = -shift
                }
            }
        }

        if (!isYPower) return null

        // Check if RHS is linear in x: ax + b (e.g. x + 1, x - 1, 4x, 2x - 4)
        var a = 1.0
        var b = 0.0
        var isLinearX = false

        val normRhs = rhs.replace("-", "+-").trim('+')
        val terms = normRhs.split("+").filter { it.isNotBlank() }

        var foundX = false
        var validLinear = true

        for (term in terms) {
            val t = term.trim()
            if (t.contains("x")) {
                if (t.contains("^") || foundX) {
                    validLinear = false
                    break
                }
                foundX = true
                val coeffStr = t.replace("x", "").replace("*", "").trim()
                a = when (coeffStr) {
                    "", "+" -> 1.0
                    "-" -> -1.0
                    else -> coeffStr.toDoubleOrNull() ?: 1.0
                }
            } else {
                val constVal = t.toDoubleOrNull()
                if (constVal != null) {
                    b += constVal
                } else {
                    validLinear = false
                    break
                }
            }
        }

        if (foundX && validLinear && abs(a) > 1e-6) {
            isLinearX = true
        }

        val keyPts = mutableListOf<KeyPoint>()

        if (isLinearX) {
            // (y - k)^2 = a*x + b => x = ((y - k)^2 - b) / a
            val kStr = if (k == 0f) "y^2" else if (k > 0) "(y - $k)^2" else "(y + ${-k})^2"
            val xExpr = if (a == 1.0) {
                if (b == 0.0) kStr else if (b > 0) "$kStr - $b" else "$kStr + ${-b}"
            } else if (a == -1.0) {
                if (b == 0.0) "-($kStr)" else if (b > 0) "-($kStr) + $b" else "-($kStr) - ${-b}"
            } else {
                if (b == 0.0) "($kStr) / $a" else if (b > 0) "($kStr - $b) / $a" else "($kStr + ${-b}) / $a"
            }

            // Vertex: y = k, x = -b / a
            val vx = (-b / a).toFloat()
            val vy = k
            keyPts.add(KeyPoint(vx, vy, KeyPointType.VERTEX_MIN, "Puncak Parabola", "(${MathPlotHelper.formatNumber(vx)}, ${MathPlotHelper.formatNumber(vy)})"))
            if (abs(vy) < 1e-4) {
                keyPts.add(KeyPoint(vx, 0f, KeyPointType.X_INTERCEPT, "Potong X", "(${MathPlotHelper.formatNumber(vx)}, 0)"))
            }

            // Y-intercepts: where x = 0 => (y - k)^2 = b
            if (b >= 0.0) {
                val sqrtB = sqrt(b)
                val y1 = (k + sqrtB).toFloat()
                val y2 = (k - sqrtB).toFloat()
                keyPts.add(KeyPoint(0f, y1, KeyPointType.Y_INTERCEPT, "Potong Y", "(0, ${MathPlotHelper.formatNumber(y1)})"))
                if (abs(y1 - y2) > 0.01f) {
                    keyPts.add(KeyPoint(0f, y2, KeyPointType.Y_INTERCEPT, "Potong Y", "(0, ${MathPlotHelper.formatNumber(y2)})"))
                }
            }

            return MathPlotHelper.YRelationData(
                standardEquation = raw,
                isXFunctionOfY = true,
                isDualBranch = false,
                xExprOfY = xExpr,
                fxExprOfX = rhs,
                yOffsetK = k,
                keyPoints = keyPts.distinctBy { Triple(it.type, (it.x * 100).roundToInt(), (it.y * 100).roundToInt()) }
            )
        } else {
            // Non-linear RHS: e.g. y^2 = x^3 - x -> dual branch y = k ± sqrt(rhs)
            return MathPlotHelper.YRelationData(
                standardEquation = raw,
                isXFunctionOfY = false,
                isDualBranch = true,
                xExprOfY = "",
                fxExprOfX = rhs,
                yOffsetK = k,
                keyPoints = emptyList()
            )
        }
    }

    /**
     * Samples curve points when x is a function of y: x = f(y) (e.g. parabolas like x = y^2 - 1).
     * Guarantees y = 0 is evaluated so the curve passes through the exact x-intercept.
     */
    fun sampleXAsFunctionOfY(
        xExprOfY: String,
        yMin: Float,
        yMax: Float,
        steps: Int = 300
    ): List<Offset> {
        val clean = MathPlotExpressionParser.cleanLatexForPlot(xExprOfY).replace("y", "x").replace("Y", "x")
        val compiled = MathPlotExpressionParser.compile(clean) ?: return emptyList()
        val stepSize = (yMax - yMin) / steps.toDouble()
        val points = ArrayList<Offset>(steps + 10)

        var zeroEvaluated = false

        for (i in 0..steps) {
            val y = yMin + i * stepSize
            if (!zeroEvaluated && y >= 0.0) {
                val x0 = compiled.eval(0.0)
                if (!x0.isNaN() && !x0.isInfinite() && abs(x0) < 2000.0) {
                    points.add(Offset(x0.toFloat(), 0f))
                }
                zeroEvaluated = true
            }
            val xVal = compiled.eval(y)
            if (!xVal.isNaN() && !xVal.isInfinite() && abs(xVal) < 2000.0) {
                points.add(Offset(xVal.toFloat(), y.toFloat()))
            }
        }
        return points
    }

    fun findKeyPoints(
        functionBody: String,
        searchXMin: Float = -20f,
        searchXMax: Float = 20f
    ): List<KeyPoint> {
        val circle = parseCircle(functionBody)
        if (circle != null) {
            return getCircleKeyPoints(circle)
        }

        val yRel = parseYRelation(functionBody)
        if (yRel != null && yRel.keyPoints.isNotEmpty()) {
            return yRel.keyPoints
        }

        val compiled = MathPlotExpressionParser.compile(functionBody) ?: return emptyList()
        val results = mutableListOf<KeyPoint>()

        // 1. Y-intercept: x = 0
        val y0 = compiled.eval(0.0)
        if (!y0.isNaN() && !y0.isInfinite() && abs(y0) < 500.0) {
            val yVal = y0.toFloat()
            results.add(
                KeyPoint(
                    x = 0f,
                    y = yVal,
                    type = KeyPointType.Y_INTERCEPT,
                    label = "Potong Y",
                    detail = "(0, ${MathPlotHelper.formatNumber(yVal)})"
                )
            )
        }

        // 2. Analytical Check for Quadratic f(x) = ax^2 + bx + c
        val c = y0
        val f1 = compiled.eval(1.0)
        val fMinus1 = compiled.eval(-1.0)
        val f2 = compiled.eval(2.0)

        if (!c.isNaN() && !f1.isNaN() && !fMinus1.isNaN() && !f2.isNaN()) {
            val a = (f1 + fMinus1 - 2.0 * c) / 2.0
            val b = (f1 - fMinus1) / 2.0
            val expectedF2 = 4.0 * a + 2.0 * b + c

            if (abs(a) > 1e-4 && abs(f2 - expectedF2) < 1e-3) {
                // Exact roots for quadratic
                val disc = b * b - 4.0 * a * c
                if (disc >= -1e-6) {
                    val sqrtD = if (disc > 0.0) sqrt(disc) else 0.0
                    val r1 = (-b - sqrtD) / (2.0 * a)
                    val r2 = (-b + sqrtD) / (2.0 * a)

                    val r1F = r1.toFloat()
                    results.add(
                        KeyPoint(
                            x = r1F,
                            y = 0f,
                            type = KeyPointType.X_INTERCEPT,
                            label = "Akar X",
                            detail = "(${MathPlotHelper.formatNumber(r1F)}, 0)"
                        )
                    )
                    if (abs(r1 - r2) > 0.01) {
                        val r2F = r2.toFloat()
                        results.add(
                            KeyPoint(
                                x = r2F,
                                y = 0f,
                                type = KeyPointType.X_INTERCEPT,
                                label = "Akar X",
                                detail = "(${MathPlotHelper.formatNumber(r2F)}, 0)"
                            )
                        )
                    }
                }

                // Exact Vertex for quadratic: x = -b / (2a)
                val vx = -b / (2.0 * a)
                val vy = compiled.eval(vx).let { if (it.isNaN()) c - (b * b) / (4.0 * a) else it }
                val vxF = vx.toFloat()
                val vyF = vy.toFloat()
                val isMin = a > 0.0
                results.add(
                    KeyPoint(
                        x = vxF,
                        y = vyF,
                        type = if (isMin) KeyPointType.VERTEX_MIN else KeyPointType.VERTEX_MAX,
                        label = if (isMin) "Puncak Min (Lembah)" else "Puncak Maks",
                        detail = "(${MathPlotHelper.formatNumber(vxF)}, ${MathPlotHelper.formatNumber(vyF)})"
                    )
                )

                return results.distinctBy { Triple(it.type, (it.x * 100).roundToInt(), (it.y * 100).roundToInt()) }
            }
        }

        // 3. General Numerical Root-Finding (Sign Change + Bisection)
        val scanSteps = 300
        val step = (searchXMax - searchXMin) / scanSteps.toDouble()
        var prevX = searchXMin.toDouble()
        var prevY = compiled.eval(prevX)

        val foundRoots = mutableListOf<Double>()

        for (i in 1..scanSteps) {
            val curX = searchXMin + i * step
            val curY = compiled.eval(curX)

            val prevValid = !prevY.isNaN() && !prevY.isInfinite()
            val curValid = !curY.isNaN() && !curY.isInfinite()

            if (!prevValid && curValid) {
                // Domain boundary start (e.g. sqrt(x - 1) at x = 1)
                var low = prevX
                var high = curX
                for (iter in 0 until 18) {
                    val mid = (low + high) / 2.0
                    val ym = compiled.eval(mid)
                    if (ym.isNaN() || ym.isInfinite()) low = mid else high = mid
                }
                val ym = compiled.eval(high)
                if (!ym.isNaN() && abs(ym) < 0.15) {
                    if (foundRoots.none { abs(it - high) < 0.05 }) {
                        foundRoots.add(high)
                    }
                }
            } else if (prevValid && !curValid) {
                // Domain boundary end (e.g. sqrt(1 - x) at x = 1)
                var low = prevX
                var high = curX
                for (iter in 0 until 18) {
                    val mid = (low + high) / 2.0
                    val ym = compiled.eval(mid)
                    if (!ym.isNaN() && !ym.isInfinite()) low = mid else high = mid
                }
                val ym = compiled.eval(low)
                if (!ym.isNaN() && abs(ym) < 0.15) {
                    if (foundRoots.none { abs(it - low) < 0.05 }) {
                        foundRoots.add(low)
                    }
                }
            } else if (curValid) {
                if (abs(curY) < 1e-5) {
                    if (foundRoots.none { abs(it - curX) < 0.05 }) {
                        foundRoots.add(curX)
                    }
                } else if (prevValid && (prevY * curY < 0.0)) {
                    var low = prevX
                    var high = curX
                    var rootX = (low + high) / 2.0
                    for (iter in 0 until 16) {
                        val mid = (low + high) / 2.0
                        val midY = compiled.eval(mid)
                        if (midY.isNaN()) break
                        if (abs(midY) < 1e-6) {
                            rootX = mid
                            break
                        }
                        if (midY * compiled.eval(low) < 0) {
                            high = mid
                        } else {
                            low = mid
                        }
                        rootX = mid
                    }
                    if (foundRoots.none { abs(it - rootX) < 0.05 }) {
                        foundRoots.add(rootX)
                    }
                }
            }
            prevX = curX
            prevY = curY
        }

        for (rx in foundRoots) {
            val rxFloat = rx.toFloat()
            results.add(
                KeyPoint(
                    x = rxFloat,
                    y = 0f,
                    type = KeyPointType.X_INTERCEPT,
                    label = "Akar X",
                    detail = "(${MathPlotHelper.formatNumber(rxFloat)}, 0)"
                )
            )
        }

        // 4. Local Extrema (Vertex / Min / Max) using numerical first derivative sign changes
        val h = 0.001
        fun deriv(x: Double): Double {
            val fPlus = compiled.eval(x + h)
            val fMinus = compiled.eval(x - h)
            if (fPlus.isNaN() || fMinus.isNaN()) return Double.NaN
            return (fPlus - fMinus) / (2.0 * h)
        }

        var prevD = deriv(searchXMin.toDouble())
        var prevDx = searchXMin.toDouble()
        val extremaX = mutableListOf<Pair<Double, Boolean>>()

        for (i in 1..scanSteps) {
            val curDx = searchXMin + i * step
            val curD = deriv(curDx)

            if (!curD.isNaN() && !prevD.isNaN()) {
                if (prevD * curD < 0.0 && abs(prevD - curD) < 100.0) {
                    var low = prevDx
                    var high = curDx
                    var critX = (low + high) / 2.0
                    for (iter in 0 until 14) {
                        val mid = (low + high) / 2.0
                        val dMid = deriv(mid)
                        if (dMid.isNaN()) break
                        if (abs(dMid) < 1e-5) {
                            critX = mid
                            break
                        }
                        if (dMid * deriv(low) < 0) {
                            high = mid
                        } else {
                            low = mid
                        }
                        critX = mid
                    }

                    val isMin = prevD < 0 && curD > 0
                    if (extremaX.none { abs(it.first - critX) < 0.08 }) {
                        extremaX.add(critX to isMin)
                    }
                }
            }
            prevDx = curDx
            prevD = curD
        }

        for ((ex, isMin) in extremaX) {
            val yVal = compiled.eval(ex)
            if (!yVal.isNaN() && !yVal.isInfinite() && abs(yVal) < 500.0) {
                val exFloat = ex.toFloat()
                val eyFloat = yVal.toFloat()
                results.add(
                    KeyPoint(
                        x = exFloat,
                        y = eyFloat,
                        type = if (isMin) KeyPointType.VERTEX_MIN else KeyPointType.VERTEX_MAX,
                        label = if (isMin) "Puncak Min" else "Puncak Maks",
                        detail = "(${MathPlotHelper.formatNumber(exFloat)}, ${MathPlotHelper.formatNumber(eyFloat)})"
                    )
                )
            }
        }

        return results
    }

    fun findIntersections(
        curves: List<CurvePlotDefinition>,
        xMin: Float,
        xMax: Float
    ): List<IntersectionPoint> {
        if (curves.size < 2) return emptyList()
        val results = mutableListOf<IntersectionPoint>()

        for (i in 0 until curves.size - 1) {
            for (j in i + 1 until curves.size) {
                val c1 = curves[i]
                val c2 = curves[j]
                findIntersectionsPair(c1, c2, xMin, xMax, results)
            }
        }

        // Deduplicate points within distance 0.08
        val unique = mutableListOf<IntersectionPoint>()
        for (pt in results) {
            if (unique.none { abs(it.x - pt.x) < 0.08f && abs(it.y - pt.y) < 0.08f }) {
                unique.add(pt)
            }
        }
        return unique.sortedWith(compareBy({ it.x }, { it.y }))
    }

    private fun findIntersectionsPair(
        c1: CurvePlotDefinition,
        c2: CurvePlotDefinition,
        xMin: Float,
        xMax: Float,
        results: MutableList<IntersectionPoint>
    ) {
        when {
            // Case 1: Both are vertical lines (parallel, no discrete intersection)
            c1.isVerticalLine && c2.isVerticalLine -> return

            // Case 2: One is a vertical line
            c1.isVerticalLine || c2.isVerticalLine -> {
                val vert = if (c1.isVerticalLine) c1 else c2
                val other = if (c1.isVerticalLine) c2 else c1
                val vx = vert.verticalLineX

                if (other.isCircle && other.circleData != null) {
                    val cd = other.circleData
                    val dx = abs(vx - cd.centerX)
                    if (dx <= cd.radius + 1e-4f) {
                        val dySq = max(0f, cd.radius * cd.radius - dx * dx)
                        val dy = sqrt(dySq)
                        val y1 = cd.centerY + dy
                        val y2 = cd.centerY - dy
                        results.add(IntersectionPoint(vx, y1, "(${MathPlotHelper.formatNumber(vx)}, ${MathPlotHelper.formatNumber(y1)})"))
                        if (dy > 0.005f) {
                            results.add(IntersectionPoint(vx, y2, "(${MathPlotHelper.formatNumber(vx)}, ${MathPlotHelper.formatNumber(y2)})"))
                        }
                    }
                } else {
                    val compiled = MathPlotExpressionParser.compile(other.cleanExpr)
                    if (compiled != null) {
                        val vy = compiled.eval(vx.toDouble())
                        if (!vy.isNaN() && !vy.isInfinite() && abs(vy) < 10000.0) {
                            results.add(IntersectionPoint(vx, vy.toFloat(), "(${MathPlotHelper.formatNumber(vx)}, ${MathPlotHelper.formatNumber(vy.toFloat())})"))
                        }
                    }
                }
            }

            // Case 3: Both are circles
            c1.isCircle && c2.isCircle -> {
                val cd1 = c1.circleData ?: return
                val cd2 = c2.circleData ?: return
                val dx = cd2.centerX - cd1.centerX
                val dy = cd2.centerY - cd1.centerY
                val d = sqrt(dx * dx + dy * dy)
                if (d > cd1.radius + cd2.radius + 1e-4f || d < abs(cd1.radius - cd2.radius) - 1e-4f || d < 1e-5f) {
                    return
                }
                val a = (cd1.radius * cd1.radius - cd2.radius * cd2.radius + d * d) / (2f * d)
                val hSq = max(0f, cd1.radius * cd1.radius - a * a)
                val h = sqrt(hSq)
                val x0 = cd1.centerX + a * dx / d
                val y0 = cd1.centerY + a * dy / d
                val rx = -dy * (h / d)
                val ry = dx * (h / d)
                val p1X = x0 + rx
                val p1Y = y0 + ry
                results.add(IntersectionPoint(p1X, p1Y, "(${MathPlotHelper.formatNumber(p1X)}, ${MathPlotHelper.formatNumber(p1Y)})"))
                if (h > 0.005f) {
                    val p2X = x0 - rx
                    val p2Y = y0 - ry
                    results.add(IntersectionPoint(p2X, p2Y, "(${MathPlotHelper.formatNumber(p2X)}, ${MathPlotHelper.formatNumber(p2Y)})"))
                }
            }

            // Case 4: One is a circle, one is a function
            c1.isCircle != c2.isCircle -> {
                val circleDef = if (c1.isCircle) c1 else c2
                val funcDef = if (c1.isCircle) c2 else c1
                val cd = circleDef.circleData ?: return
                val compiled = MathPlotExpressionParser.compile(funcDef.cleanExpr) ?: return
                val leftX = max(xMin, cd.centerX - cd.radius)
                val rightX = min(xMax, cd.centerX + cd.radius)
                if (leftX >= rightX) return

                val rSq = cd.radius.toDouble() * cd.radius.toDouble()
                val cxD = cd.centerX.toDouble()
                val cyD = cd.centerY.toDouble()

                fun topY(x: Double): Double {
                    val dx = x - cxD
                    val diff = rSq - dx * dx
                    return if (diff < 0.0) Double.NaN else cyD + sqrt(diff)
                }

                fun botY(x: Double): Double {
                    val dx = x - cxD
                    val diff = rSq - dx * dx
                    return if (diff < 0.0) Double.NaN else cyD - sqrt(diff)
                }

                findFunctionRootsInterval(
                    f = { x -> compiled.eval(x) - topY(x) },
                    evalY = { x -> compiled.eval(x) },
                    start = leftX.toDouble(),
                    end = rightX.toDouble(),
                    steps = 150,
                    results = results
                )
                findFunctionRootsInterval(
                    f = { x -> compiled.eval(x) - botY(x) },
                    evalY = { x -> compiled.eval(x) },
                    start = leftX.toDouble(),
                    end = rightX.toDouble(),
                    steps = 150,
                    results = results
                )
            }

            // Case 5: Both are functions
            else -> {
                val comp1 = MathPlotExpressionParser.compile(c1.cleanExpr) ?: return
                val comp2 = MathPlotExpressionParser.compile(c2.cleanExpr) ?: return
                findFunctionRootsInterval(
                    f = { x -> comp1.eval(x) - comp2.eval(x) },
                    evalY = { x -> comp1.eval(x) },
                    start = xMin.toDouble(),
                    end = xMax.toDouble(),
                    steps = 250,
                    results = results
                )
            }
        }
    }

    private fun findFunctionRootsInterval(
        f: (Double) -> Double,
        evalY: (Double) -> Double,
        start: Double,
        end: Double,
        steps: Int,
        results: MutableList<IntersectionPoint>
    ) {
        val step = (end - start) / steps.toDouble()
        var prevX = start
        var prevDiff = f(prevX)

        for (i in 1..steps) {
            val curX = start + i * step
            val curDiff = f(curX)

            if (!curDiff.isNaN() && !curDiff.isInfinite()) {
                if (abs(curDiff) < 1e-5) {
                    val y = evalY(curX)
                    if (!y.isNaN() && !y.isInfinite() && abs(y) < 10000.0) {
                        val rx = curX.toFloat()
                        val ry = y.toFloat()
                        results.add(IntersectionPoint(rx, ry, "(${MathPlotHelper.formatNumber(rx)}, ${MathPlotHelper.formatNumber(ry)})"))
                    }
                } else if (!prevDiff.isNaN() && !prevDiff.isInfinite() && (prevDiff * curDiff < 0.0)) {
                    var low = prevX
                    var high = curX
                    var rootX = (low + high) / 2.0
                    for (iter in 0 until 14) {
                        val mid = (low + high) / 2.0
                        val midDiff = f(mid)
                        if (midDiff.isNaN()) break
                        if (abs(midDiff) < 1e-6) {
                            rootX = mid
                            break
                        }
                        if (midDiff * f(low) < 0.0) {
                            high = mid
                        } else {
                            low = mid
                        }
                        rootX = mid
                    }
                    val y = evalY(rootX)
                    if (!y.isNaN() && !y.isInfinite() && abs(y) < 10000.0) {
                        val rx = rootX.toFloat()
                        val ry = y.toFloat()
                        results.add(IntersectionPoint(rx, ry, "(${MathPlotHelper.formatNumber(rx)}, ${MathPlotHelper.formatNumber(ry)})"))
                    }
                }
            }
            prevX = curX
            prevDiff = curDiff
        }
    }

}
