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


internal object MathPlotRenderer {

    /**
     * Computes optimal bounding box for snapshot export so that critical features:
     * - Quadratic & polynomial vertices / extrema (peaks & valleys, min & max)
     * - Roots (X-intercepts) & Y-intercept
     * - Definite integral interval [a, b] and shaded area
     * - Circles & lines
     * are guaranteed to be fully visible and framed with comfortable padding (never cut off).
     */
    fun calculateOptimalSnapshotBounds(
        curves: List<MultiPlotCurve>,
        circleData: CircleData? = null,
        definiteIntegral: DefiniteIntegralData? = null,
        definiteIntegrals: List<DefiniteIntegralData> = emptyList(),
        targetAspect: Float = 1600f / 1200f
    ): MathPlotHelper.OptimalBounds {
        val pointsToInclude = mutableListOf<Offset>()

        val allIntegrals = if (definiteIntegrals.isNotEmpty()) definiteIntegrals
            else definiteIntegral?.let { listOf(it) } ?: emptyList()

        if (circleData != null) {
            val r = circleData.radius
            pointsToInclude.add(Offset(circleData.centerX - r, circleData.centerY - r))
            pointsToInclude.add(Offset(circleData.centerX + r, circleData.centerY + r))
        }

        for (curve in curves) {
            if (curve.circleData != null) {
                val c = curve.circleData
                val r = c.radius
                pointsToInclude.add(Offset(c.centerX - r, c.centerY - r))
                pointsToInclude.add(Offset(c.centerX + r, c.centerY + r))
                continue
            }
            if (curve.isVerticalLine) {
                pointsToInclude.add(Offset(curve.verticalLineX, -6f))
                pointsToInclude.add(Offset(curve.verticalLineX, 6f))
                continue
            }

            // Key points (Vertex Min/Max, Intercepts, etc.)
            for (kp in curve.keyPoints) {
                pointsToInclude.add(Offset(kp.x, kp.y))
            }

            // Sample around vertex or curve center to capture the curve curvature
            val vertex = curve.keyPoints.firstOrNull {
                it.type == KeyPointType.VERTEX_MIN || it.type == KeyPointType.VERTEX_MAX
            }
            val cleanFunc = MathPlotHelper.extractFunctionBody(curve.label)
            val compiled = MathPlotExpressionParser.compile(cleanFunc)
            if (compiled != null) {
                if (vertex != null) {
                    val spread = 4.0f
                    for (offset in listOf(-spread, -spread / 2f, spread / 2f, spread)) {
                        val sampleX = vertex.x + offset
                        val y = compiled.eval(sampleX.toDouble()).toFloat()
                        if (!y.isNaN() && !y.isInfinite() && abs(y) < 500f) {
                            pointsToInclude.add(Offset(sampleX, y))
                        }
                    }
                } else if (curve.keyPoints.isEmpty()) {
                    for (sampleX in listOf(-6f, -3f, 0f, 3f, 6f)) {
                        val y = compiled.eval(sampleX.toDouble()).toFloat()
                        if (!y.isNaN() && !y.isInfinite() && abs(y) < 500f) {
                            pointsToInclude.add(Offset(sampleX, y))
                        }
                    }
                }
            }
        }

        // Include Definite Integrals bounds & curve
        for (defInt in allIntegrals) {
            val a = defInt.lowerBoundA
            val b = defInt.upperBoundB
            val xStart = min(a, b)
            val xEnd = max(a, b)
            pointsToInclude.add(Offset(xStart, 0f))
            pointsToInclude.add(Offset(xEnd, 0f))

            val compiled = MathPlotExpressionParser.compile(defInt.functionExpr)
            if (compiled != null) {
                val ya = compiled.eval(a.toDouble()).toFloat()
                val yb = compiled.eval(b.toDouble()).toFloat()
                if (!ya.isNaN() && !ya.isInfinite() && abs(ya) < 500f) pointsToInclude.add(Offset(a, ya))
                if (!yb.isNaN() && !yb.isInfinite() && abs(yb) < 500f) pointsToInclude.add(Offset(b, yb))

                val steps = 10
                val dx = (xEnd - xStart) / steps
                for (i in 0..steps) {
                    val sx = xStart + i * dx
                    val sy = compiled.eval(sx.toDouble()).toFloat()
                    if (!sy.isNaN() && !sy.isInfinite() && abs(sy) < 500f) {
                        pointsToInclude.add(Offset(sx, sy))
                    }
                }
            }
        }

        // Always encourage showing origin (0, 0) if reasonable
        if (pointsToInclude.isEmpty() || pointsToInclude.all { abs(it.x) < 25f && abs(it.y) < 25f }) {
            pointsToInclude.add(Offset(0f, 0f))
        }

        var minX = pointsToInclude.minOfOrNull { it.x } ?: -8f
        var maxX = pointsToInclude.maxOfOrNull { it.x } ?: 8f
        var minY = pointsToInclude.minOfOrNull { it.y } ?: -6f
        var maxY = pointsToInclude.maxOfOrNull { it.y } ?: 6f

        // Ensure minimum span
        if (maxX - minX < 4f) {
            val cx = (minX + maxX) / 2f
            minX = cx - 3f
            maxX = cx + 3f
        }
        if (maxY - minY < 4f) {
            val cy = (minY + maxY) / 2f
            minY = cy - 2.5f
            maxY = cy + 2.5f
        }

        // Add comfortable padding margin (22%)
        val padX = max((maxX - minX) * 0.22f, 1.2f)
        val padY = max((maxY - minY) * 0.22f, 1.2f)
        minX -= padX
        maxX += padX
        minY -= padY
        maxY += padY

        // Adjust to target aspect ratio (targetAspect = width / height)
        val spanX = maxX - minX
        val spanY = maxY - minY
        val currentAspect = spanX / spanY

        if (currentAspect < targetAspect) {
            val neededSpanX = spanY * targetAspect
            val diffX = (neededSpanX - spanX) / 2f
            minX -= diffX
            maxX += diffX
        } else {
            val neededSpanY = spanX / targetAspect
            val diffY = (neededSpanY - spanY) / 2f
            minY -= diffY
            maxY += diffY
        }

        return MathPlotHelper.OptimalBounds(minX, maxX, minY, maxY)
    }

    /**
     * Renders a publication-quality, razor-sharp High-Resolution Bitmap (1600x1200)
     * complete with grid lines, numerical axis ticks, smooth function/circle curve, and critical key points.
     */
    fun renderGraphBitmap(
        plotData: MathPlotData,
        width: Int = 1600,
        height: Int = 1200,
        isDarkTheme: Boolean = false
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Palette
        val bgColor = if (isDarkTheme) Color.rgb(20, 24, 33) else Color.rgb(255, 255, 255)
        val cardBgColor = if (isDarkTheme) Color.rgb(28, 33, 44) else Color.rgb(248, 250, 252)
        val gridColor = if (isDarkTheme) Color.argb(45, 255, 255, 255) else Color.argb(40, 15, 23, 42)
        val axisColor = if (isDarkTheme) Color.rgb(148, 163, 184) else Color.rgb(71, 85, 105)
        val curveColor = if (isDarkTheme) Color.rgb(56, 189, 248) else Color.rgb(2, 132, 199)
        val textColor = if (isDarkTheme) Color.rgb(226, 232, 240) else Color.rgb(30, 41, 59)
        val secondaryTextColor = if (isDarkTheme) Color.rgb(148, 163, 184) else Color.rgb(100, 116, 139)

        canvas.drawColor(bgColor)

        val padding = 76f
        val plotW = width - padding * 2f
        val plotH = height - padding * 2f

        val xRange = (plotData.xMax - plotData.xMin).coerceAtLeast(1f)
        val yRange = (plotData.yMax - plotData.yMin).coerceAtLeast(1f)

        fun toScreenX(worldX: Float): Float = padding + ((worldX - plotData.xMin) / xRange) * plotW
        fun toScreenY(worldY: Float): Float = height - padding - ((worldY - plotData.yMin) / yRange) * plotH

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gridColor
            strokeWidth = 2f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(8f, 8f), 0f)
        }

        val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = axisColor
            strokeWidth = 4.5f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryTextColor
            textSize = 28f
            textAlign = Paint.Align.CENTER
        }

        val curvePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = curveColor
            strokeWidth = 8f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // 1. Draw Grid Lines and Numerical Labels
        if (plotData.isPiGridMode) {
            val piStep = MathPlotHelper.calculateNicePiStep(xRange)
            val firstGx = (floor(plotData.xMin / piStep) * piStep).toFloat()
            var gx = firstGx
            while (gx <= plotData.xMax + piStep) {
                val sx = toScreenX(gx)
                if (sx in padding..(width - padding)) {
                    canvas.drawLine(sx, padding, sx, height - padding, gridPaint)
                    if (abs(gx) > 1e-4f) {
                        val piLabel = MathPlotHelper.formatPiFraction(gx)
                        canvas.drawText(piLabel, sx, toScreenY(0f).coerceIn(padding + 40f, height - padding - 20f) + 36f, textPaint)
                    }
                }
                gx += piStep
            }
        } else {
            val xStep = max(1, (xRange / 10).roundToInt())
            var gx = (plotData.xMin / xStep).toInt() * xStep
            while (gx <= plotData.xMax) {
                val sx = toScreenX(gx.toFloat())
                if (sx in padding..(width - padding)) {
                    canvas.drawLine(sx, padding, sx, height - padding, gridPaint)
                    if (gx != 0) {
                        canvas.drawText("$gx", sx, toScreenY(0f).coerceIn(padding + 40f, height - padding - 20f) + 36f, textPaint)
                    }
                }
                gx += xStep
            }
        }

        val yStep = max(1, (yRange / 8).roundToInt())
        var gy = ((plotData.yMin / yStep).toInt()) * yStep
        while (gy <= plotData.yMax) {
            val sy = toScreenY(gy.toFloat())
            if (sy in padding..(height - padding)) {
                canvas.drawLine(padding, sy, width - padding, sy, gridPaint)
                if (gy != 0) {
                    val labelX = toScreenX(0f).coerceIn(padding + 20f, width - padding - 50f)
                    val alignBackup = textPaint.textAlign
                    textPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText("$gy", labelX - 12f, sy + 10f, textPaint)
                    textPaint.textAlign = alignBackup
                }
            }
            gy += yStep
        }

        // 2. Draw Axes X and Y
        val originX = toScreenX(0f).coerceIn(padding, width - padding)
        val originY = toScreenY(0f).coerceIn(padding, height - padding)

        // X-axis (horizontal)
        canvas.drawLine(padding, originY, width - padding, originY, axisPaint)
        // Y-axis (vertical)
        canvas.drawLine(originX, padding, originX, height - padding, axisPaint)

        // Axis name tags
        val axisTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 34f
            isFakeBoldText = true
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText("x", width - padding + 20f, originY + 12f, axisTagPaint)
        canvas.drawText("y", originX - 12f, padding - 24f, axisTagPaint)

        // 2.5 Draw Definite Integral Shaded Area & Riemann Partitions (if present)
        plotData.allDefiniteIntegrals.forEachIndexed { intIdx, defInt ->
            val a = defInt.lowerBoundA
            val b = defInt.upperBoundB
            val xStart = minOf(a, b)
            val xEnd = maxOf(a, b)
            val compiled = MathPlotExpressionParser.compile(defInt.functionExpr)

            if (compiled != null && xEnd - xStart > 1e-4f) {
                val baseColor = defInt.colorArgb
                val r = Color.red(baseColor)
                val g = Color.green(baseColor)
                val blueC = Color.blue(baseColor)

                val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(64, r, g, blueC)
                    style = Paint.Style.FILL
                }
                val boundLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = baseColor
                    strokeWidth = 3f
                    style = Paint.Style.STROKE
                    pathEffect = DashPathEffect(floatArrayOf(8f, 8f), 0f)
                }
                val boundDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = baseColor
                    style = Paint.Style.FILL
                }
                val boundRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                }
                val boundTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = 24f
                    isFakeBoldText = true
                    textAlign = Paint.Align.CENTER
                }

                if (defInt.riemannType == RiemannType.SMOOTH) {
                    val shadePath = Path()
                    val syZero = toScreenY(0f)
                    shadePath.moveTo(toScreenX(xStart), syZero)

                    val steps = 200
                    val dx = (xEnd - xStart) / steps
                    for (i in 0..steps) {
                        val curX = xStart + i * dx
                        val curY = compiled.eval(curX.toDouble()).takeIf { !it.isNaN() && !it.isInfinite() }?.toFloat() ?: 0f
                        shadePath.lineTo(toScreenX(curX), toScreenY(curY))
                    }
                    shadePath.lineTo(toScreenX(xEnd), syZero)
                    shadePath.close()
                    canvas.drawPath(shadePath, shadePaint)
                } else {
                    val n = defInt.partitionCount.coerceIn(2, 60)
                    val dx = (xEnd - xStart) / n
                    val barBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(160, r, g, blueC)
                        strokeWidth = 2f
                        style = Paint.Style.STROKE
                    }

                    for (i in 0 until n) {
                        val x0 = xStart + i * dx
                        val x1 = x0 + dx
                        val syZero = toScreenY(0f)

                        when (defInt.riemannType) {
                            RiemannType.TRAPEZOIDAL -> {
                                val y0 = compiled.eval(x0.toDouble()).takeIf { !it.isNaN() && !it.isInfinite() }?.toFloat() ?: 0f
                                val y1 = compiled.eval(x1.toDouble()).takeIf { !it.isNaN() && !it.isInfinite() }?.toFloat() ?: 0f
                                val trapPath = Path().apply {
                                    moveTo(toScreenX(x0), syZero)
                                    lineTo(toScreenX(x0), toScreenY(y0))
                                    lineTo(toScreenX(x1), toScreenY(y1))
                                    lineTo(toScreenX(x1), syZero)
                                    close()
                                }
                                canvas.drawPath(trapPath, shadePaint)
                                canvas.drawPath(trapPath, barBorderPaint)
                            }
                            else -> {
                                val evalX = when (defInt.riemannType) {
                                    RiemannType.LEFT -> x0
                                    RiemannType.RIGHT -> x1
                                    else -> (x0 + x1) / 2f
                                }
                                val yH = compiled.eval(evalX.toDouble()).takeIf { !it.isNaN() && !it.isInfinite() }?.toFloat() ?: 0f
                                val left = toScreenX(x0)
                                val right = toScreenX(x1)
                                val top = minOf(syZero, toScreenY(yH))
                                val bottom = maxOf(syZero, toScreenY(yH))
                                canvas.drawRect(left, top, right, bottom, shadePaint)
                                canvas.drawRect(left, top, right, bottom, barBorderPaint)
                            }
                        }
                    }
                }

                // Vertical boundary lines at a and b
                val ya = compiled.eval(a.toDouble()).takeIf { !it.isNaN() && !it.isInfinite() }?.toFloat() ?: 0f
                val yb = compiled.eval(b.toDouble()).takeIf { !it.isNaN() && !it.isInfinite() }?.toFloat() ?: 0f
                val sxa = toScreenX(a)
                val sxb = toScreenX(b)
                val syZero = toScreenY(0f)

                canvas.drawLine(sxa, syZero, sxa, toScreenY(ya), boundLinePaint)
                canvas.drawLine(sxb, syZero, sxb, toScreenY(yb), boundLinePaint)

                canvas.drawCircle(sxa, toScreenY(ya), 8f, boundDotPaint)
                canvas.drawCircle(sxa, toScreenY(ya), 8f, boundRingPaint)
                canvas.drawCircle(sxb, toScreenY(yb), 8f, boundDotPaint)
                canvas.drawCircle(sxb, toScreenY(yb), 8f, boundRingPaint)

                // Subscripts a and b on X-axis
                canvas.drawText("a = ${MathPlotHelper.formatNumber(a)}", sxa, syZero.coerceIn(padding + 30f, height - padding - 15f) + 32f, boundTextPaint)
                canvas.drawText("b = ${MathPlotHelper.formatNumber(b)}", sxb, syZero.coerceIn(padding + 30f, height - padding - 15f) + 32f, boundTextPaint)

                // Informational Badge for Definite Integral
                val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = 28f
                    isFakeBoldText = true
                    textAlign = Paint.Align.LEFT
                }
                val badgeSubTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = secondaryTextColor
                    textSize = 22f
                    textAlign = Paint.Align.LEFT
                }
                val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cardBgColor
                    style = Paint.Style.FILL
                    setShadowLayer(8f, 0f, 4f, Color.argb(45, 0, 0, 0))
                }
                val badgeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(160, r, g, blueC)
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                }

                val titleLine = "∫[${MathPlotHelper.formatNumber(a)}, ${MathPlotHelper.formatNumber(b)}] ${defInt.displayLabel.ifBlank { "f(x)" }} dx = ${MathPlotHelper.formatNumber(defInt.integralValue.toFloat())}"
                val subLine = "Luas Daerah = ${MathPlotHelper.formatNumber(defInt.totalArea.toFloat())}" +
                        if (defInt.riemannType != RiemannType.SMOOTH) " (${defInt.riemannType.label}, n=${defInt.partitionCount})" else ""

                val tW1 = badgeTextPaint.measureText(titleLine)
                val tW2 = badgeSubTextPaint.measureText(subLine)
                val badgeW = maxOf(tW1, tW2) + 40f
                val badgeH = 80f
                val badgeL = width - padding - badgeW - 10f
                val badgeT = height - padding - (badgeH + 12f) * (intIdx + 1)

                canvas.drawRoundRect(badgeL, badgeT, badgeL + badgeW, badgeT + badgeH, 12f, 12f, badgeBgPaint)
                canvas.drawRoundRect(badgeL, badgeT, badgeL + badgeW, badgeT + badgeH, 12f, 12f, badgeBorderPaint)
                canvas.drawText(titleLine, badgeL + 20f, badgeT + 34f, badgeTextPaint)
                canvas.drawText(subLine, badgeL + 20f, badgeT + 66f, badgeSubTextPaint)
            }
        }

        // 3. Draw Curves (Single or Multiple)
        if (plotData.multiCurves.isNotEmpty()) {
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = Color.WHITE
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

            for (mc in plotData.multiCurves) {
                val mcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = mc.colorArgb
                    strokeWidth = 6.5f
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                if (mc.isVerticalLine) {
                    val sx = toScreenX(mc.verticalLineX)
                    if (sx in (padding - 20f)..(width - padding + 20f)) {
                        canvas.drawLine(sx, padding, sx, height - padding, mcPaint)
                    }
                } else {
                    val mcCircle = mc.circleData
                    if (mcCircle != null) {
                        val cxScreen = toScreenX(mcCircle.centerX)
                        val cyScreen = toScreenY(mcCircle.centerY)
                        val radiusPx = (mcCircle.radius / xRange) * plotW

                        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb(25, Color.red(mc.colorArgb), Color.green(mc.colorArgb), Color.blue(mc.colorArgb))
                            style = Paint.Style.FILL
                        }
                        canvas.drawCircle(cxScreen, cyScreen, radiusPx, fillPaint)
                        canvas.drawCircle(cxScreen, cyScreen, radiusPx, mcPaint)

                        val rPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = mc.colorArgb
                            strokeWidth = 2.5f
                            style = Paint.Style.STROKE
                            pathEffect = DashPathEffect(floatArrayOf(8f, 8f), 0f)
                        }
                        canvas.drawLine(cxScreen, cyScreen, cxScreen + radiusPx, cyScreen, rPaint)
                    } else if (mc.points.isNotEmpty()) {
                        val curvePath = Path()
                        var isFirst = true
                        for (pt in mc.points) {
                            val sx = toScreenX(pt.x)
                            val sy = toScreenY(pt.y)
                            if (sx in (padding - 20f)..(width - padding + 20f) && sy in (padding - 20f)..(height - padding + 20f)) {
                                if (isFirst) {
                                    curvePath.moveTo(sx, sy)
                                    isFirst = false
                                } else {
                                    curvePath.lineTo(sx, sy)
                                }
                            } else {
                                isFirst = true
                            }
                        }
                        canvas.drawPath(curvePath, mcPaint)
                    }
                }
            }

            // Draw Intersections on high-res bitmap if present
            if (plotData.intersections.isNotEmpty()) {
                val interHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(60, 217, 119, 6)
                    style = Paint.Style.FILL
                }
                val interRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.STROKE
                    strokeWidth = 3.5f
                }
                val interDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(217, 119, 6)
                    style = Paint.Style.FILL
                }
                val interTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = 24f
                    isFakeBoldText = true
                    textAlign = Paint.Align.CENTER
                }
                val interBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cardBgColor
                    style = Paint.Style.FILL
                }
                val interBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(160, 217, 119, 6)
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }

                for (pt in plotData.intersections) {
                    val sx = toScreenX(pt.x)
                    val sy = toScreenY(pt.y)
                    if (sx in padding..(width - padding) && sy in padding..(height - padding)) {
                        canvas.drawCircle(sx, sy, 18f, interHaloPaint)
                        canvas.drawCircle(sx, sy, 10f, interDotPaint)
                        canvas.drawCircle(sx, sy, 10f, interRingPaint)

                        val labelStr = "(${MathPlotHelper.formatNumber(pt.x)}, ${MathPlotHelper.formatNumber(pt.y)})"
                        val textW = interTextPaint.measureText(labelStr)
                        val bW = textW + 24f
                        val bH = 36f
                        val bL = sx - bW / 2f
                        val bT = sy - 44f
                        canvas.drawRoundRect(bL, bT, bL + bW, bT + bH, 8f, 8f, interBadgePaint)
                        canvas.drawRoundRect(bL, bT, bL + bW, bT + bH, 8f, 8f, interBorderPaint)
                        canvas.drawText(labelStr, sx, bT + 26f, interTextPaint)
                    }
                }
            }

            // Legend Header Pills for multiple curves
            var legendLeft = padding
            val legendTop = padding - 58f
            val legendTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 28f
                isFakeBoldText = true
            }
            val legendBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = cardBgColor
                style = Paint.Style.FILL
                setShadowLayer(6f, 0f, 3f, Color.argb(40, 0, 0, 0))
            }
            val legendBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            val legendLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 4.5f
                strokeCap = Paint.Cap.ROUND
            }

            for (mc in plotData.multiCurves) {
                val label = MathPlotExpressionParser.formatFormulaForDisplay(mc.label)
                val textW = legendTextPaint.measureText(label)
                val badgeW = textW + 54f
                val badgeH = 44f

                legendBorderPaint.color = mc.colorArgb
                legendLinePaint.color = mc.colorArgb
                canvas.drawRoundRect(legendLeft, legendTop, legendLeft + badgeW, legendTop + badgeH, 12f, 12f, legendBgPaint)
                canvas.drawRoundRect(legendLeft, legendTop, legendLeft + badgeW, legendTop + badgeH, 12f, 12f, legendBorderPaint)

                // Sleek curve color indicator line instead of circle dot
                canvas.drawLine(legendLeft + 18f, legendTop + 22f, legendLeft + 34f, legendTop + 22f, legendLinePaint)
                canvas.drawText(label, legendLeft + 42f, legendTop + 31f, legendTextPaint)

                legendLeft += badgeW + 14f
                if (legendLeft > width - padding - 100f) break
            }
        } else {
            // Single Curve Fallback
            val circle = plotData.circleData
            if (plotData.isVerticalLine) {
                val sx = toScreenX(plotData.verticalLineX)
                if (sx in (padding - 20f)..(width - padding + 20f)) {
                    canvas.drawLine(sx, padding, sx, height - padding, curvePaint)
                }
            } else if (circle != null) {
                val cxScreen = toScreenX(circle.centerX)
                val cyScreen = toScreenY(circle.centerY)
                val radiusPx = (circle.radius / xRange) * plotW

                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkTheme) Color.argb(35, 37, 99, 235) else Color.argb(25, 37, 99, 235)
                    style = Paint.Style.FILL
                }
                canvas.drawCircle(cxScreen, cyScreen, radiusPx, fillPaint)
                canvas.drawCircle(cxScreen, cyScreen, radiusPx, curvePaint)

                val radiusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = curveColor
                    strokeWidth = 3.5f
                    style = Paint.Style.STROKE
                    pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
                }
                canvas.drawLine(cxScreen, cyScreen, cxScreen + radiusPx, cyScreen, radiusPaint)

                val rTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = curveColor
                    textSize = 28f
                    isFakeBoldText = true
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("r = ${MathPlotHelper.formatNumber(circle.radius)}", cxScreen + radiusPx / 2f, cyScreen - 12f, rTextPaint)
            } else {
                val curvePath = Path()
                var isFirst = true

                for (pt in plotData.points) {
                    val sx = toScreenX(pt.x)
                    val sy = toScreenY(pt.y)
                    if (sx in (padding - 20f)..(width - padding + 20f) && sy in (padding - 20f)..(height - padding + 20f)) {
                        if (isFirst) {
                            curvePath.moveTo(sx, sy)
                            isFirst = false
                        } else {
                            curvePath.lineTo(sx, sy)
                        }
                    } else {
                        isFirst = true
                    }
                }
                canvas.drawPath(curvePath, curvePaint)
            }

            // Header Title Card
            val rawTitle = if (circle != null) "Lingkaran: ${circle.standardEquation}" else if (plotData.functionExpression.isNotBlank()) "f(x) = ${plotData.functionExpression}" else ""
            if (rawTitle.isNotBlank()) {
                val headerTitle = MathPlotExpressionParser.formatFormulaForDisplay(rawTitle)
                val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textColor
                    textSize = 38f
                    isFakeBoldText = true
                    textAlign = Paint.Align.LEFT
                }
                val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = cardBgColor
                    style = Paint.Style.FILL
                    setShadowLayer(8f, 0f, 4f, Color.argb(60, 0, 0, 0))
                }

                val headerW = headerPaint.measureText(headerTitle) + 40f
                canvas.drawRoundRect(padding, padding - 60f, padding + headerW, padding + 18f, 14f, 14f, headerBgPaint)
                canvas.drawText(headerTitle, padding + 20f, padding - 14f, headerPaint)
            }
        }

        return bmp
    }
}
