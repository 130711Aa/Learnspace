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


/**
 * High-performance 2D Function Graph Plotter & Mathematical Analyzer for Learnspace.
 *
 * Capabilities:
 * - Detects functions like "y = x^2 - 4", "f(x) = -2x^2 + 4x + 6", "sin(x)", "x^3 - 3x"
 * - Accurately parses and visualizes Circle Equations:
 *   * Standard form: (x - h)^2 + (y - k)^2 = r^2
 *   * General form: x^2 + y^2 + Ax + By + C = 0
 * - High-speed Compiled AST evaluator: 100% lag-free pan & zoom navigation
 * - Computes critical key points (Roots, Intercepts, Vertex, Circle Center, Radius)
 * - Renders ultra-high-resolution, crystal-crisp Cartesian coordinate graph Bitmaps for note canvas
 */
object MathPlotHelper {

    /**
     * Checks if a math/LaTeX string represents a plottable equation (circle, linear equation, 2D function of 'x', or definite integral).
     */
    fun isPlottableFunction(raw: String): Boolean {
        if (parseDefiniteIntegral(raw) != null) return true
        if (parseCircle(raw) != null) return true
        if (parseLinearEquation(raw) != null) return true
        if (parseYRelation(raw) != null) return true

        val clean = cleanLatexForPlot(raw).lowercase().replace(" ", "")
        val hasVar = clean.contains('x') || clean.contains('y')
        val isEquation = clean.startsWith("y=") || clean.startsWith("f(x)=") ||
                clean.startsWith("g(x)=") || clean.startsWith("x=") ||
                clean.contains("y^2") || clean.contains("y^{2}") ||
                (hasVar && !clean.contains("=") && !clean.contains("\\"))
        return isEquation
    }

    /**
     * Parses definite integral syntax from LaTeX (\int_{a}^{b} f(x) dx) or standard notations (∫[a, b] f(x) dx, int(f(x), a, b)).
     */
    fun parseDefiniteIntegral(raw: String): ParsedDefiniteIntegral? {
        val trimmed = raw.trim()
        if (!trimmed.contains("int", ignoreCase = true) && !trimmed.contains("∫")) {
            return null
        }

        // 1. LaTeX format: \int_{a}^{b} f(x) dx or \int_a^b f(x) dx
        val latexRegex = Regex("""\\int(?:_\{?([+-]?\d*\.?\d+)\}?)?(?:\^\{?([+-]?\d*\.?\d+)\}?)?\s*(.*?)(?:d\s*x|$)""", RegexOption.IGNORE_CASE)
        val matchLatex = latexRegex.find(trimmed)
        if (matchLatex != null) {
            val aStr = matchLatex.groupValues[1]
            val bStr = matchLatex.groupValues[2]
            var body = matchLatex.groupValues[3].trim()
            if (body.endsWith("dx", ignoreCase = true)) {
                body = body.dropLast(2).trim()
            }
            if (body.isNotBlank()) {
                val aVal = aStr.toFloatOrNull() ?: 0f
                val bVal = bStr.toFloatOrNull() ?: 2f
                return ParsedDefiniteIntegral(
                    functionExpr = extractFunctionBody(body),
                    lowerBound = aVal,
                    upperBound = bVal
                )
            }
        }

        // 2. Unicode integral: ∫[a, b] f(x) or ∫ a..b f(x) or ∫ f(x) dx
        val unicodeRegex = Regex("""∫\s*(?:\[\s*([+-]?\d*\.?\d+)\s*,\s*([+-]?\d*\.?\d+)\s*\]|([+-]?\d*\.?\d+)\s*\.\.\s*([+-]?\d*\.?\d+))?\s*(.*?)(?:d\s*x|$)""", RegexOption.IGNORE_CASE)
        val matchUni = unicodeRegex.find(trimmed)
        if (matchUni != null) {
            val aStr = matchUni.groupValues[1].ifEmpty { matchUni.groupValues[3] }
            val bStr = matchUni.groupValues[2].ifEmpty { matchUni.groupValues[4] }
            var body = matchUni.groupValues[5].trim()
            if (body.endsWith("dx", ignoreCase = true)) {
                body = body.dropLast(2).trim()
            }
            if (body.isNotBlank()) {
                val aVal = aStr.toFloatOrNull() ?: 0f
                val bVal = bStr.toFloatOrNull() ?: 2f
                return ParsedDefiniteIntegral(
                    functionExpr = extractFunctionBody(body),
                    lowerBound = aVal,
                    upperBound = bVal
                )
            }
        }

        // 3. Functional syntax: int(f(x), a, b) or integral(f(x), a, b)
        val funcRegex = Regex("""(?:int|integral)\s*\(\s*(.*?)\s*,\s*([+-]?\d*\.?\d+)\s*,\s*([+-]?\d*\.?\d+)\s*\)""", RegexOption.IGNORE_CASE)
        val matchFunc = funcRegex.find(trimmed)
        if (matchFunc != null) {
            val body = matchFunc.groupValues[1].trim()
            val aVal = matchFunc.groupValues[2].toFloatOrNull() ?: 0f
            val bVal = matchFunc.groupValues[3].toFloatOrNull() ?: 2f
            if (body.isNotBlank()) {
                return ParsedDefiniteIntegral(
                    functionExpr = extractFunctionBody(body),
                    lowerBound = aVal,
                    upperBound = bVal
                )
            }
        }

        return null
    }

    /**
     * Extracts the core function expression body (e.g. "x^2 - 4" from "y = x^2 - 4").
     */
    fun extractFunctionBody(raw: String): String {
        val parsedInt = parseDefiniteIntegral(raw)
        if (parsedInt != null) {
            return parsedInt.functionExpr
        }

        // If it's a circle, return the standard equation representation
        val circle = parseCircle(raw)
        if (circle != null) {
            return circle.standardEquation
        }

        // If it's a linear equation (e.g. 2x + 3y = 6 or x = 3)
        val linear = parseLinearEquation(raw)
        if (linear != null) {
            return if (linear.isVertical) linear.standardEquation else linear.functionExpr
        }

        // If it's a y-relation / parabola (e.g. y^2 = x + 1 or x = y^2 - 1)
        val yRel = parseYRelation(raw)
        if (yRel != null) {
            return if (yRel.isXFunctionOfY) yRel.xExprOfY else yRel.fxExprOfX
        }

        var clean = cleanLatexForPlot(raw)
        if (clean.contains("=")) {
            val parts = clean.split("=")
            clean = if (parts[0].trim().lowercase() in listOf("y", "f(x)", "g(x)")) {
                parts[1].trim()
            } else {
                parts[0].trim()
            }
        }
        return normalizeMathExpression(clean.trim())
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Y-RELATION & PARABOLA PARSER (y^2 = f(x) or x = f(y))
    // ─────────────────────────────────────────────────────────────────────────

    data class YRelationData(
        val standardEquation: String,
        val isXFunctionOfY: Boolean = false,
        val isDualBranch: Boolean = false,
        val xExprOfY: String = "",   // e.g. "y^2 - 1"
        val fxExprOfX: String = "",  // e.g. "x + 1"
        val yOffsetK: Float = 0f,
        val keyPoints: List<KeyPoint> = emptyList()
    )

    fun formatNumber(value: Float): String {
        return if (abs(value - value.roundToInt()) < 0.001f) {
            value.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PI-BASED GRID & TRIGONOMETRIC FORMATTING
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Checks if a formula expression contains trigonometric functions or pi.
     */
    fun isTrigonometric(expr: String): Boolean {
        val lower = expr.lowercase()
        return lower.contains("sin") || lower.contains("cos") || lower.contains("tan") ||
                lower.contains("sec") || lower.contains("csc") || lower.contains("cot") ||
                lower.contains("pi") || lower.contains("π")
    }

    /**
     * Calculates an aesthetically spaced step size in terms of pi fractions for the X-axis grid.
     */
    fun calculateNicePiStep(worldSpanX: Float): Float {
        val piVal = Math.PI.toFloat()
        return when {
            worldSpanX >= 16f * piVal -> 4f * piVal
            worldSpanX >= 8f * piVal -> 2f * piVal
            worldSpanX >= 4f * piVal -> piVal
            worldSpanX >= 2f * piVal -> piVal / 2f
            worldSpanX >= 1f * piVal -> piVal / 4f
            worldSpanX >= 0.5f * piVal -> piVal / 6f
            else -> piVal / 12f
        }
    }

    private fun gcd(a: Int, b: Int): Int {
        var x = abs(a)
        var y = abs(b)
        while (y != 0) {
            val t = y
            y = x % y
            x = t
        }
        return if (x == 0) 1 else x
    }

    /**
     * Formats numerical coordinate values as exact textbook pi fractions (e.g. "π/2", "π", "3π/2", "2π").
     */
    fun formatPiFraction(value: Float): String {
        if (abs(value) < 0.005f) return "0"
        val piVal = Math.PI.toFloat()
        val q = value / piVal

        val denominators = intArrayOf(1, 2, 3, 4, 6, 12)
        for (d in denominators) {
            val n = (q * d).roundToInt()
            if (abs(q - n.toFloat() / d) < 0.02f) {
                val g = gcd(n, d)
                val redN = n / g
                val redD = d / g

                return when {
                    redD == 1 -> {
                        when (redN) {
                            1 -> "π"
                            -1 -> "-π"
                            else -> "${redN}π"
                        }
                    }
                    redN == 1 -> "π/$redD"
                    redN == -1 -> "-π/$redD"
                    else -> "${redN}π/$redD"
                }
            }
        }
        return formatNumber(value)
    }

    /**
     * Dynamically samples the function curve across the visible [xMin, xMax] domain.
     */
    fun sampleFunction(
        functionBody: String,
        xMin: Float = -10f,
        xMax: Float = 10f,
        steps: Int = 300
    ): MathPlotData? {
        val circle = parseCircle(functionBody)
        if (circle != null) {
            val span = max(12f, circle.radius * 2.8f)
            return MathPlotData(
                functionExpression = circle.standardEquation,
                variable = 'x',
                xMin = circle.centerX - span / 2f,
                xMax = circle.centerX + span / 2f,
                yMin = circle.centerY - span / 2f,
                yMax = circle.centerY + span / 2f,
                points = emptyList(),
                keyPoints = getCircleKeyPoints(circle),
                circleData = circle
            )
        }

        val yRel = parseYRelation(functionBody)
        if (yRel != null) {
            val yMinInit = -10f
            val yMaxInit = 10f
            val pts = if (yRel.isXFunctionOfY) {
                sampleXAsFunctionOfY(yRel.xExprOfY, yMinInit, yMaxInit, steps)
            } else {
                val topBody = if (yRel.yOffsetK == 0f) "sqrt(${yRel.fxExprOfX})" else "(${yRel.yOffsetK}) + sqrt(${yRel.fxExprOfX})"
                val botBody = if (yRel.yOffsetK == 0f) "-sqrt(${yRel.fxExprOfX})" else "(${yRel.yOffsetK}) - sqrt(${yRel.fxExprOfX})"
                sampleFunctionDynamic(topBody, xMin, xMax, steps, yRel.keyPoints) +
                        sampleFunctionDynamic(botBody, xMin, xMax, steps, yRel.keyPoints)
            }
            var computedXMin = xMin
            var computedXMax = xMax
            if (pts.isNotEmpty()) {
                computedXMin = pts.minOf { it.x }.coerceAtLeast(-50f)
                computedXMax = pts.maxOf { it.x }.coerceAtMost(50f)
            }
            return MathPlotData(
                functionExpression = yRel.standardEquation,
                variable = 'x',
                xMin = min(computedXMin - 2f, -10f),
                xMax = max(computedXMax + 2f, 10f),
                yMin = yMinInit,
                yMax = yMaxInit,
                points = pts,
                keyPoints = yRel.keyPoints
            )
        }

        val points = sampleFunctionDynamic(functionBody, xMin, xMax, steps)
        if (points.size < 4) return null

        var computedYMin = Float.POSITIVE_INFINITY
        var computedYMax = Float.NEGATIVE_INFINITY
        for (pt in points) {
            computedYMin = min(computedYMin, pt.y)
            computedYMax = max(computedYMax, pt.y)
        }

        val yMargin = max((computedYMax - computedYMin) * 0.15f, 2f)
        val finalYMin = (computedYMin - yMargin).coerceIn(-100f, 100f)
        val finalYMax = (computedYMax + yMargin).coerceIn(-100f, 100f)

        val keys = findKeyPoints(functionBody, xMin, xMax)

        return MathPlotData(
            functionExpression = functionBody,
            variable = 'x',
            xMin = xMin,
            xMax = xMax,
            yMin = finalYMin,
            yMax = finalYMax,
            points = points,
            keyPoints = keys
        )
    }

    /**
     * Ultra-fast compiled sampling of curve points across any dynamic viewport [xMin, xMax].
     * Uses bisection at domain boundaries (e.g. square roots) and zero-crossings, ensuring
     * curves touch the X-axis at exact mathematical roots (e.g. x = 1) without floating.
     */
    fun sampleFunctionDynamic(
        functionBody: String,
        xMin: Float,
        xMax: Float,
        steps: Int = 300,
        keyPoints: List<KeyPoint> = emptyList()
    ): List<Offset> {
        val compiled = compile(functionBody) ?: return emptyList()
        val stepSize = (xMax - xMin) / steps.toDouble()
        val points = ArrayList<Offset>(steps + 20)

        var prevX = xMin.toDouble()
        var prevY = compiled.eval(prevX)
        if (!prevY.isNaN() && !prevY.isInfinite() && abs(prevY) < 2000.0) {
            points.add(Offset(xMin, prevY.toFloat()))
        }

        for (i in 1..steps) {
            val x = xMin + i * stepSize
            val yVal = compiled.eval(x)

            val prevValid = !prevY.isNaN() && !prevY.isInfinite() && abs(prevY) < 2000.0
            val curValid = !yVal.isNaN() && !yVal.isInfinite() && abs(yVal) < 2000.0

            if (!prevValid && curValid) {
                // Transition into domain: bisection to find exact boundary (e.g. sqrt(x - 1) at x = 1)
                var low = prevX
                var high = x
                for (iter in 0 until 18) {
                    val mid = (low + high) / 2.0
                    val ym = compiled.eval(mid)
                    if (ym.isNaN() || ym.isInfinite() || abs(ym) >= 2000.0) low = mid else high = mid
                }
                val boundaryY = compiled.eval(high)
                if (!boundaryY.isNaN() && !boundaryY.isInfinite() && abs(boundaryY) < 2000.0) {
                    val finalY = if (abs(boundaryY) < 0.05) 0f else boundaryY.toFloat()
                    points.add(Offset(high.toFloat(), finalY))
                }
            } else if (prevValid && !curValid) {
                // Transition out of domain: bisection to find exact boundary
                var low = prevX
                var high = x
                for (iter in 0 until 18) {
                    val mid = (low + high) / 2.0
                    val ym = compiled.eval(mid)
                    if (!ym.isNaN() && !ym.isInfinite() && abs(ym) < 2000.0) low = mid else high = mid
                }
                val boundaryY = compiled.eval(low)
                if (!boundaryY.isNaN() && !boundaryY.isInfinite() && abs(boundaryY) < 2000.0) {
                    val finalY = if (abs(boundaryY) < 0.05) 0f else boundaryY.toFloat()
                    points.add(Offset(low.toFloat(), finalY))
                }
            } else if (prevValid && curValid && (prevY * yVal < 0.0) && abs(prevY - yVal) < 50.0) {
                // Crossing X-axis: bisection to find exact root so it connects to y = 0 with zero gap
                var rLow = prevX
                var rHigh = x
                var rLowY = prevY
                for (iter in 0 until 16) {
                    val rMid = (rLow + rHigh) / 2.0
                    val rMidY = compiled.eval(rMid)
                    if (rMidY.isNaN() || rMidY.isInfinite()) break
                    if (abs(rMidY) < 1e-7) { rLow = rMid; break }
                    if ((rLowY > 0 && rMidY < 0) || (rLowY < 0 && rMidY > 0)) {
                        rHigh = rMid
                    } else {
                        rLow = rMid
                        rLowY = rMidY
                    }
                }
                points.add(Offset(rLow.toFloat(), 0f))
            }

            if (curValid) {
                points.add(Offset(x.toFloat(), yVal.toFloat()))
            }

            prevX = x
            prevY = yVal
        }

        // Merge keypoints (roots/intercepts/extrema) within [xMin, xMax]
        if (keyPoints.isNotEmpty()) {
            for (kp in keyPoints) {
                if (kp.x in xMin..xMax && abs(kp.y) < 2000f) {
                    if (points.none { abs(it.x - kp.x) < 0.005f }) {
                        points.add(Offset(kp.x, kp.y))
                    }
                }
            }
            points.sortBy { it.x }
        }

        return points
    }

    /**
     * Calculates definite integral \int_{a}^{b} f(x) dx using high-precision Simpson's 1/3 numerical quadrature.
     * Also computes geometric total area |f(x)|.
     */
    fun calculateDefiniteIntegral(
        exprStr: String,
        a: Float,
        b: Float,
        steps: Int = 1000
    ): DefiniteIntegralResult {
        val clean = extractFunctionBody(exprStr)
        val compiled = compile(clean) ?: return DefiniteIntegralResult(0.0, 0.0, false)
        val start = minOf(a, b).toDouble()
        val end = maxOf(a, b).toDouble()
        val sign = if (a <= b) 1.0 else -1.0
        val dist = end - start
        if (dist <= 1e-7) {
            return DefiniteIntegralResult(0.0, 0.0, true)
        }

        val n = if (steps % 2 != 0) steps + 1 else steps
        val h = dist / n

        var netSum = 0.0
        var areaSum = 0.0

        val y0 = compiled.eval(start).takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0
        val yn = compiled.eval(end).takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0
        netSum += y0 + yn
        areaSum += abs(y0) + abs(yn)

        for (i in 1 until n) {
            val x = start + i * h
            val y = compiled.eval(x).takeIf { !it.isNaN() && !it.isInfinite() } ?: 0.0
            val w = if (i % 2 == 1) 4.0 else 2.0
            netSum += w * y
            areaSum += w * abs(y)
        }

        val netIntegral = (h / 3.0) * netSum * sign
        val totalArea = (h / 3.0) * areaSum

        return DefiniteIntegralResult(
            netIntegral = if (abs(netIntegral) < 1e-10) 0.0 else netIntegral,
            totalArea = if (abs(totalArea) < 1e-10) 0.0 else totalArea,
            isSuccess = true
        )
    }

    /**
     * Formats a clean, publication-ready LaTeX equation string representing the definite integral
     * along with its evaluated numerical quadrature result (and geometric area if signed difference exists).
     */
    fun formatDefiniteIntegralLatex(data: DefiniteIntegralData): String {
        val aStr = formatNumber(data.lowerBoundA)
        val bStr = formatNumber(data.upperBoundB)
        val valStr = formatNumber(data.integralValue.toFloat())
        val areaStr = formatNumber(data.totalArea.toFloat())
        val body = extractFunctionBody(data.functionExpr)
        val baseLatex = "\\int_{$aStr}^{$bStr} $body \\, dx = $valStr"
        return if (abs(data.integralValue - data.totalArea) > 0.01) {
            "$baseLatex \\quad (\\text{Luas} = $areaStr)"
        } else {
            baseLatex
        }
    }

    data class OptimalBounds(
        val xMin: Float,
        val xMax: Float,
        val yMin: Float,
        val yMax: Float
    )

    // ── FORWARDED EXPRESSION PARSING & EVALUATION ─────────────────────────────

    fun compile(exprStr: String): CompiledExpr? =
        MathPlotExpressionParser.compile(exprStr)

    fun evaluateAt(expr: String, xVal: Double): Double? =
        MathPlotExpressionParser.evaluateAt(expr, xVal)

    fun normalizeMathExpression(expr: String): String =
        MathPlotExpressionParser.normalizeMathExpression(expr)

    fun denormalizeImplicitMultiplication(expr: String): String =
        MathPlotExpressionParser.denormalizeImplicitMultiplication(expr)

    fun extractParameters(expr: String): List<Char> =
        MathPlotExpressionParser.extractParameters(expr)

    fun substituteParameters(expr: String, params: Map<Char, Float>): String =
        MathPlotExpressionParser.substituteParameters(expr, params)

    fun formatFormulaForDisplay(formula: String): String =
        MathPlotExpressionParser.formatFormulaForDisplay(formula)

    fun cleanLatexForPlot(raw: String): String =
        MathPlotExpressionParser.cleanLatexForPlot(raw)

    fun evaluateExpression(str: String): Double? =
        MathPlotExpressionParser.evaluateExpression(str)

    // ── FORWARDED GEOMETRY & ANALYSIS ─────────────────────────────────────────

    fun parseCircle(raw: String, params: Map<Char, Float> = emptyMap()): CircleData? =
        MathPlotGeometry.parseCircle(raw, params)

    fun getCircleKeyPoints(circle: CircleData): List<KeyPoint> =
        MathPlotGeometry.getCircleKeyPoints(circle)

    fun parseLinearEquation(raw: String): LinearEquationData? =
        MathPlotGeometry.parseLinearEquation(raw)

    fun parseYRelation(raw: String): YRelationData? =
        MathPlotGeometry.parseYRelation(raw)

    fun sampleXAsFunctionOfY(
        xExprOfY: String,
        yMin: Float,
        yMax: Float,
        steps: Int = 300
    ): List<Offset> =
        MathPlotGeometry.sampleXAsFunctionOfY(xExprOfY, yMin, yMax, steps)

    fun findKeyPoints(
        expr: String,
        xMin: Float = -10f,
        xMax: Float = 10f
    ): List<KeyPoint> =
        MathPlotGeometry.findKeyPoints(expr, xMin, xMax)

    fun findIntersections(
        curves: List<CurvePlotDefinition>,
        xMin: Float,
        xMax: Float
    ): List<IntersectionPoint> =
        MathPlotGeometry.findIntersections(curves, xMin, xMax)

    // ── FORWARDED BITMAP RENDERING ────────────────────────────────────────────

    fun calculateOptimalSnapshotBounds(
        curves: List<MultiPlotCurve>,
        circleData: CircleData? = null,
        definiteIntegral: DefiniteIntegralData? = null,
        definiteIntegrals: List<DefiniteIntegralData> = emptyList(),
        targetAspect: Float = 1600f / 1200f
    ): OptimalBounds =
        MathPlotRenderer.calculateOptimalSnapshotBounds(
            curves = curves,
            circleData = circleData,
            definiteIntegral = definiteIntegral,
            definiteIntegrals = definiteIntegrals,
            targetAspect = targetAspect
        )

    fun renderGraphBitmap(
        plotData: MathPlotData,
        width: Int = 1600,
        height: Int = 1200,
        isDarkTheme: Boolean = false
    ): Bitmap =
        MathPlotRenderer.renderGraphBitmap(
            plotData = plotData,
            width = width,
            height = height,
            isDarkTheme = isDarkTheme
        )

}
