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
 * Categorization of critical mathematical key points on a 2D function or circle graph.
 */
enum class KeyPointType(val displayName: String, val badgeColorArgb: Int) {
    X_INTERCEPT("Titik Potong X (Akar)", 0xFF2563EB.toInt()),    // Blue
    Y_INTERCEPT("Titik Potong Y", 0xFF059669.toInt()),            // Emerald Green
    VERTEX_MIN("Titik Puncak Min", 0xFF7C3AED.toInt()),          // Violet
    VERTEX_MAX("Titik Puncak Maks", 0xFFDC2626.toInt()),         // Red
    INFLECTION("Titik Belok", 0xFF0891B2.toInt()),                // Cyan
    CIRCLE_CENTER("Pusat Lingkaran P(h, k)", 0xFF2563EB.toInt()),// Blue
    CIRCLE_EXTREMA("Titik Ekstrem Lingkaran", 0xFFD97706.toInt()) // Amber
}

/**
 * Represents a key mathematical coordinate on the graph.
 */
data class KeyPoint(
    val x: Float,
    val y: Float,
    val type: KeyPointType,
    val label: String,
    val detail: String
)

/**
 * Geometric parameters of a parsed 2D circle equation.
 */
data class CircleData(
    val centerX: Float,
    val centerY: Float,
    val radius: Float,
    val rawEquation: String,
    val standardEquation: String,
    val generalEquation: String,
    val diameter: Float = radius * 2f,
    val circumference: Float = (2 * Math.PI * radius).toFloat(),
    val area: Float = (Math.PI * radius * radius).toFloat()
)

/**
 * Linear equation parameters (ax + by + c = 0, y = mx + k, or vertical line x = k).
 */
data class LinearEquationData(
    val a: Float,
    val b: Float,
    val c: Float,
    val isVertical: Boolean,
    val verticalX: Float = 0f,
    val slope: Float = 0f,
    val yIntercept: Float = 0f,
    val standardEquation: String,
    val functionExpr: String
)

/**
 * Coordinate of an intersection point between two curves.
 */
data class IntersectionPoint(
    val x: Float,
    val y: Float,
    val label: String = ""
)

/**
 * Generic curve specification used for intersection detection and multi-plotting.
 */
data class CurvePlotDefinition(
    val id: String = "",
    val cleanExpr: String = "",
    val isCircle: Boolean = false,
    val circleData: CircleData? = null,
    val isVerticalLine: Boolean = false,
    val verticalLineX: Float = 0f
)

/**
 * Individual curve plot item for multi-graph plotting on the same plane.
 */
data class MultiPlotCurve(
    val label: String,
    val colorArgb: Int,
    val points: List<Offset> = emptyList(),
    val circleData: CircleData? = null,
    val keyPoints: List<KeyPoint> = emptyList(),
    val isVerticalLine: Boolean = false,
    val verticalLineX: Float = 0f
)

/**
 * Data bundle representing a sampled mathematical function plot or circle plot.
 */
data class MathPlotData(
    val functionExpression: String = "",
    val variable: Char = 'x',
    val xMin: Float = -10f,
    val xMax: Float = 10f,
    val yMin: Float = -10f,
    val yMax: Float = 10f,
    val points: List<Offset> = emptyList(),
    val keyPoints: List<KeyPoint> = emptyList(),
    val circleData: CircleData? = null,
    val multiCurves: List<MultiPlotCurve> = emptyList(),
    val intersections: List<IntersectionPoint> = emptyList(),
    val isVerticalLine: Boolean = false,
    val verticalLineX: Float = 0f,
    val isPiGridMode: Boolean = false,
    val definiteIntegral: DefiniteIntegralData? = null,
    val definiteIntegrals: List<DefiniteIntegralData> = emptyList()
) {
    val allDefiniteIntegrals: List<DefiniteIntegralData>
        get() = if (definiteIntegrals.isNotEmpty()) definiteIntegrals
                else definiteIntegral?.let { listOf(it) } ?: emptyList()
}

enum class RiemannType(val label: String) {
    SMOOTH("Arsiran Kontinu"),
    MIDPOINT("Riemann Tengah"),
    TRAPEZOIDAL("Trapesium"),
    LEFT("Riemann Kiri"),
    RIGHT("Riemann Kanan")
}

data class DefiniteIntegralData(
    val functionExpr: String,
    val displayLabel: String = "",
    val lowerBoundA: Float = 0f,
    val upperBoundB: Float = 2f,
    val integralValue: Double = 0.0,
    val totalArea: Double = 0.0,
    val colorArgb: Int = 0xFF2563EB.toInt(),
    val riemannType: RiemannType = RiemannType.SMOOTH,
    val partitionCount: Int = 12
)

data class DefiniteIntegralResult(
    val netIntegral: Double,
    val totalArea: Double,
    val isSuccess: Boolean = true
)

data class ParsedDefiniteIntegral(
    val functionExpr: String,
    val lowerBound: Float = 0f,
    val upperBound: Float = 2f
)

/**
 * High-performance, zero-allocation compiled mathematical expression tree.
 * Allows evaluating f(x) hundreds of thousands of times per second with zero garbage collection overhead.
 */
fun interface CompiledExpr {
    fun eval(x: Double): Double
}

