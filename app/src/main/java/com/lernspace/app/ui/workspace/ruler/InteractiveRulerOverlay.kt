package com.lernspace.app.ui.workspace.ruler

import android.graphics.Paint
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.ink.brush.Brush
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import com.lernspace.app.ui.workspace.shape.ShapeRecognizer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class RulerState(
    val isVisible: Boolean = false,
    val centerScreenX: Float = 560f,
    val centerScreenY: Float = 420f,
    val angleDegrees: Float = 0f,
    val thicknessDp: Float = 84f
)

object RulerGeometry {

    private val MAGNETIC_ANGLES = listOf(-135f, -90f, -45f, 0f, 45f, 90f, 135f, 180f)

    fun normalizeDisplayDegrees(deg: Float): Int {
        var d = (deg % 180f + 180f) % 180f
        if (d > 90f) d = 180f - d
        return d.roundToInt()
    }

    fun applyMagneticAngleSnap(rawDeg: Float, thresholdDeg: Float = 1.4f): Pair<Float, Boolean> {
        // Normalize rawDeg into [-180, 180)
        val norm = ((rawDeg + 180f) % 360f + 360f) % 360f - 180f
        for (target in MAGNETIC_ANGLES) {
            if (abs(norm - target) <= thresholdDeg) {
                return target to true
            }
            if (abs(norm - (target - 180f)) <= thresholdDeg) {
                return (target - 180f) to true
            }
        }
        return rawDeg to false
    }

    fun isPointInsideRuler(pt: Offset, ruler: RulerState, density: Float, paddingDp: Float = 12f): Boolean {
        val dx = pt.x - ruler.centerScreenX
        val dy = pt.y - ruler.centerScreenY
        val rad = Math.toRadians(-ruler.angleDegrees.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val localY = dx * sinA + dy * cosA
        val halfThickPx = (ruler.thicknessDp * density) / 2f
        return abs(localY) <= halfThickPx + paddingDp * density
    }

    /**
     * Checks if a newly drawn pen/highlighter [stroke] closely follows either the top or bottom
     * edge of the active [ruler] in world coordinates. If so, returns a crisp straight [Stroke]
     * snapped flush along that edge.
     */
    fun snapStrokeToRulerIfNear(
        stroke: Stroke,
        ruler: RulerState,
        scale: Float,
        panX: Float,
        panY: Float,
        density: Float = 2f,
        snapThresholdDp: Float = 32f
    ): Stroke? {
        if (!ruler.isVisible) return null
        val inputs = stroke.inputs
        val count = inputs.size
        if (count < 3) return null

        val safeScale = scale.coerceAtLeast(0.05f)
        val worldCenter = Offset(
            (ruler.centerScreenX - panX) / safeScale,
            (ruler.centerScreenY - panY) / safeScale
        )
        val rad = Math.toRadians(ruler.angleDegrees.toDouble())
        val dir = Offset(cos(rad).toFloat(), sin(rad).toFloat())
        val normal = Offset(-dir.y, dir.x)

        val halfThickW = ((ruler.thicknessDp * density) / 2f) / safeScale
        val threshW = (snapThresholdDp * density) / safeScale

        val sampleIndices = listOf(0, count / 4, count / 2, (count * 3) / 4, count - 1).distinct()
        val temp = StrokeInput()

        val alongs = mutableListOf<Float>()
        val perps = mutableListOf<Float>()
        for (idx in sampleIndices) {
            inputs.populate(idx, temp)
            val vx = temp.x - worldCenter.x
            val vy = temp.y - worldCenter.y
            alongs.add(vx * dir.x + vy * dir.y)
            perps.add(vx * normal.x + vy * normal.y)
        }

        if (abs(alongs.last() - alongs.first()) < 16f / safeScale) return null

        // Check distance to top edge (-halfThickW) and bottom edge (+halfThickW)
        val topDists = perps.map { abs(it - (-halfThickW)) }
        val botDists = perps.map { abs(it - halfThickW) }
        val topAvg = topDists.average().toFloat()
        val botAvg = botDists.average().toFloat()
        val topMax = topDists.maxOrNull() ?: Float.MAX_VALUE
        val botMax = botDists.maxOrNull() ?: Float.MAX_VALUE

        val targetEdgePerp = when {
            topAvg <= botAvg && topAvg <= threshW && topMax <= threshW * 1.5f -> {
                -halfThickW - stroke.brush.size * 0.45f
            }
            botAvg < topAvg && botAvg <= threshW && botMax <= threshW * 1.5f -> {
                halfThickW + stroke.brush.size * 0.45f
            }
            else -> return null
        }

        val startAlong = alongs.first()
        val endAlong = alongs.last()
        if (abs(endAlong - startAlong) < 12f / safeScale) return null

        val pStart = Offset(
            worldCenter.x + dir.x * startAlong + normal.x * targetEdgePerp,
            worldCenter.y + dir.y * startAlong + normal.y * targetEdgePerp
        )
        val pEnd = Offset(
            worldCenter.x + dir.x * endAlong + normal.x * targetEdgePerp,
            worldCenter.y + dir.y * endAlong + normal.y * targetEdgePerp
        )

        val steps = 24
        val points = (0..steps).map { i ->
            val t = i.toFloat() / steps
            Offset(
                pStart.x + (pEnd.x - pStart.x) * t,
                pStart.y + (pEnd.y - pStart.y) * t
            )
        }
        return ShapeRecognizer.createStrokeFromPoints(points, stroke.brush)
    }
}

@Composable
fun InteractiveRulerOverlay(
    rulerState: RulerState,
    isDarkPaper: Boolean,
    isDrawingToolActive: Boolean,
    currentBrush: Brush,
    strokeColor: Color,
    scale: Float,
    panX: Float,
    panY: Float,
    onUpdateRuler: (RulerState) -> Unit,
    onCommitRulerStroke: (Stroke) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!rulerState.isVisible) return

    val view = LocalView.current
    val density = LocalDensity.current.density
    val latestRuler by rememberUpdatedState(rulerState)
    val latestOnUpdate by rememberUpdatedState(onUpdateRuler)
    val latestIsDrawingToolActive by rememberUpdatedState(isDrawingToolActive)
    val latestBrush by rememberUpdatedState(currentBrush)
    val latestScale by rememberUpdatedState(scale)
    val latestPanX by rememberUpdatedState(panX)
    val latestPanY by rememberUpdatedState(panY)
    val latestOnCommit by rememberUpdatedState(onCommitRulerStroke)
    var wasSnapped by remember { mutableStateOf(false) }

    // Live edge-glued ruler drawing preview state (in ruler-local screen coordinates)
    var isDrawingLiveLine by remember { mutableStateOf(false) }
    var liveStartAlong by remember { mutableFloatStateOf(0f) }
    var liveEndAlong by remember { mutableFloatStateOf(0f) }
    var liveEdgePerp by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(200f)
        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(200f)
        val grabW = maxW
        val grabH = ((rulerState.thicknessDp + 56f) * density).coerceAtMost(maxH)
        var grabCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

        // 1. Visual-only non-interactive Canvas (never intercepts stylus or touch!)
        Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
            val cx = rulerState.centerScreenX
            val cy = rulerState.centerScreenY
            val canvasDiag = hypot(size.width, size.height)
            val fullSpanLen = canvasDiag * 2.4f
            val h = rulerState.thicknessDp * density

            val rulerBg = if (isDarkPaper) Color(0x6627272A) else Color(0x5CE5E7EB)
            val rulerBorder = if (isDarkPaper) Color(0x88F4F4F5) else Color(0x66111827)
            val tickColor = if (isDarkPaper) Color(0xCCF4F4F5) else Color(0xBB111827)
            val subTickColor = if (isDarkPaper) Color(0x77A1A1AA) else Color(0x774B5563)
            val dialBg = if (isDarkPaper) Color(0xCC18181B) else Color(0xCCFFFFFF)

            rotate(degrees = rulerState.angleDegrees, pivot = Offset(cx, cy)) {
                val left = cx - fullSpanLen / 2f
                val top = cy - h / 2f

                // Translucent Edge-to-Edge Ruler Body
                drawRect(
                    color = rulerBg,
                    topLeft = Offset(left, top),
                    size = Size(fullSpanLen, h)
                )

                // Density-scaled metric ticks at 0.5 cm precision (24dp per cm)
                val pxPerHalfCm = 12f * density
                val halfDrawSteps = (canvasDiag * 1.15f / pxPerHalfCm).toInt()
                val dialRadius = 20f * density

                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkPaper) android.graphics.Color.argb(215, 244, 244, 245) else android.graphics.Color.argb(200, 17, 24, 39)
                    textSize = 10.5f * density
                    textAlign = Paint.Align.CENTER
                    isFakeBoldText = true
                }

                for (step in -halfDrawSteps..halfDrawSteps) {
                    val x = cx + step * pxPerHalfCm
                    val isCm = step % 2 == 0
                    val tickLen = if (isCm) 14f * density else 8f * density
                    val col = if (isCm) tickColor else subTickColor
                    val sw = (if (isCm) 1.5f else 1.0f) * density

                    // Top edge tick
                    drawLine(col, Offset(x, top), Offset(x, top + tickLen), strokeWidth = sw)
                    // Bottom edge tick
                    drawLine(col, Offset(x, top + h), Offset(x, top + h - tickLen), strokeWidth = sw)

                    if (isCm && abs(x - cx) > dialRadius + 10f * density) {
                        val cmNum = abs(step / 2).toString()
                        drawContext.canvas.nativeCanvas.drawText(
                            cmNum,
                            x,
                            top + tickLen + 10.5f * density,
                            labelPaint
                        )
                    }
                }

                // Subtle Center Angle Badge
                drawCircle(
                    color = dialBg,
                    radius = dialRadius,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = rulerBorder,
                    radius = dialRadius,
                    center = Offset(cx, cy),
                    style = ComposeStroke(width = 1.2f * density)
                )

                // Angle text inside badge
                val displayDeg = RulerGeometry.normalizeDisplayDegrees(rulerState.angleDegrees)
                val anglePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkPaper) android.graphics.Color.WHITE else android.graphics.Color.rgb(17, 24, 39)
                    textSize = 11.5f * density
                    textAlign = Paint.Align.CENTER
                    isFakeBoldText = true
                }
                drawContext.canvas.nativeCanvas.drawText(
                    "${displayDeg}°",
                    cx,
                    cy + 4.2f * density,
                    anglePaint
                )

                // Live straight-line preview glued to the active ruler edge
                if (isDrawingLiveLine) {
                    val previewColor = if (isDarkPaper && strokeColor == Color.Black) Color.White else strokeColor
                    drawLine(
                        color = previewColor,
                        start = Offset(cx + liveStartAlong, cy + liveEdgePerp),
                        end = Offset(cx + liveEndAlong, cy + liveEdgePerp),
                        strokeWidth = (currentBrush.size * scale).coerceIn(2f, 48f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 2. Rotated Ruler Grab & Edge-Draw Strip (matches parent constraints so .offset never overflows!)
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (rulerState.centerScreenX - grabW / 2f).roundToInt(),
                        y = (rulerState.centerScreenY - grabH / 2f).roundToInt()
                    )
                }
                .size(
                    width = (grabW / density).dp,
                    height = (grabH / density).dp
                )
                .graphicsLayer {
                    rotationZ = rulerState.angleDegrees
                    transformOrigin = TransformOrigin.Center
                }
                .onGloballyPositioned { grabCoords = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)

                        // Stylus near/on ruler edge -> live straight-line drawing glued to the ruler edge!
                        if (down.type == PointerType.Stylus) {
                            if (!latestIsDrawingToolActive) {
                                return@awaitEachGesture
                            }
                            down.consume()
                            val cur = latestRuler
                            val curBrush = latestBrush
                            val curScale = latestScale.coerceAtLeast(0.05f)
                            val curPanX = latestPanX
                            val curPanY = latestPanY

                            val localY = down.position.y - grabH / 2f
                            val halfThickPx = (cur.thicknessDp * density) / 2f
                            val edgeOffsetPx = curBrush.size * curScale * 0.4f
                            val edgePerpPx = if (localY <= 0f) -(halfThickPx + edgeOffsetPx) else (halfThickPx + edgeOffsetPx)

                            liveStartAlong = down.position.x - grabW / 2f
                            liveEndAlong = liveStartAlong
                            liveEdgePerp = edgePerpPx
                            isDrawingLiveLine = true

                            try {
                                drag(down.id) { change ->
                                    change.consume()
                                    liveEndAlong = change.position.x - grabW / 2f
                                }
                            } finally {
                                val startA = liveStartAlong
                                val endA = liveEndAlong
                                isDrawingLiveLine = false

                                if (abs(endA - startA) >= 6f * density) {
                                    val rad = Math.toRadians(cur.angleDegrees.toDouble())
                                    val cosA = cos(rad).toFloat()
                                    val sinA = sin(rad).toFloat()

                                    val sx1 = cur.centerScreenX + startA * cosA - edgePerpPx * sinA
                                    val sy1 = cur.centerScreenY + startA * sinA + edgePerpPx * cosA
                                    val sx2 = cur.centerScreenX + endA * cosA - edgePerpPx * sinA
                                    val sy2 = cur.centerScreenY + endA * sinA + edgePerpPx * cosA

                                    val wx1 = (sx1 - curPanX) / curScale
                                    val wy1 = (sy1 - curPanY) / curScale
                                    val wx2 = (sx2 - curPanX) / curScale
                                    val wy2 = (sy2 - curPanY) / curScale

                                    val steps = 24
                                    val pts = (0..steps).map { i ->
                                        val t = i.toFloat() / steps
                                        Offset(wx1 + (wx2 - wx1) * t, wy1 + (wy2 - wy1) * t)
                                    }
                                    val committed = ShapeRecognizer.createStrokeFromPoints(pts, curBrush)
                                    try {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    } catch (_: Exception) {}
                                    latestOnCommit(committed)
                                }
                            }
                            return@awaitEachGesture
                        }

                        // Finger Touch on Ruler -> 1-finger drag / 2-finger rotate + drag
                        fun toWin(pt: Offset): Offset =
                            grabCoords?.let { if (it.isAttached) it.localToWindow(pt) else pt } ?: pt

                        down.consume()
                        var prevWinPositions = mapOf(down.id to toWin(down.position))
                        var rawGestureAngle = latestRuler.angleDegrees
                        var prevTouchCount = 1

                        while (true) {
                            val event = awaitPointerEvent()
                            val activeTouch = event.changes.filter { it.pressed && it.type != PointerType.Stylus }
                            if (activeTouch.isEmpty()) break

                            activeTouch.forEach { if (it.positionChanged()) it.consume() }

                            val cur = latestRuler
                            if (activeTouch.size == 1) {
                                prevTouchCount = 1
                                val change = activeTouch[0]
                                val curWin = toWin(change.position)
                                val prevWin = prevWinPositions[change.id] ?: curWin
                                val delta = curWin - prevWin
                                latestOnUpdate(
                                    cur.copy(
                                        centerScreenX = (cur.centerScreenX + delta.x).coerceIn(60f, maxW - 60f),
                                        centerScreenY = (cur.centerScreenY + delta.y).coerceIn(60f, maxH - 60f)
                                    )
                                )
                            } else {
                                if (prevTouchCount < 2) {
                                    rawGestureAngle = cur.angleDegrees
                                }
                                prevTouchCount = activeTouch.size

                                val p1 = activeTouch[0]
                                val p2 = activeTouch[1]
                                val cur1 = toWin(p1.position)
                                val cur2 = toWin(p2.position)
                                val old1 = prevWinPositions[p1.id] ?: cur1
                                val old2 = prevWinPositions[p2.id] ?: cur2

                                val oldCentroid = Offset((old1.x + old2.x) / 2f, (old1.y + old2.y) / 2f)
                                val newCentroid = Offset((cur1.x + cur2.x) / 2f, (cur1.y + cur2.y) / 2f)
                                val centroidDelta = newCentroid - oldCentroid

                                val oldAngle = atan2(old2.y - old1.y, old2.x - old1.x) * (180f / PI.toFloat())
                                val newAngle = atan2(cur2.y - cur1.y, cur2.x - cur1.x) * (180f / PI.toFloat())
                                var angleDelta = newAngle - oldAngle
                                if (angleDelta > 180f) angleDelta -= 360f
                                if (angleDelta < -180f) angleDelta += 360f

                                rawGestureAngle += angleDelta
                                val (snappedAngle, didSnap) = RulerGeometry.applyMagneticAngleSnap(rawGestureAngle)
                                if (didSnap && !wasSnapped) {
                                    try {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    } catch (_: Exception) {}
                                }
                                wasSnapped = didSnap

                                latestOnUpdate(
                                    cur.copy(
                                        centerScreenX = (cur.centerScreenX + centroidDelta.x).coerceIn(60f, maxW - 60f),
                                        centerScreenY = (cur.centerScreenY + centroidDelta.y).coerceIn(60f, maxH - 60f),
                                        angleDegrees = snappedAngle
                                    )
                                )
                            }

                            prevWinPositions = activeTouch.associate { it.id to toWin(it.position) }
                        }
                    }
                }
        )

        // Quick-Angle & Close Floating Monochrome Pill (Bottom-Center)
        val pillBg = if (isDarkPaper) Color(0xF018181B) else Color(0xF0FFFFFF)
        val pillBorder = if (isDarkPaper) Color(0xFF3F3F46) else Color(0xFFE5E7EB)
        val pillText = if (isDarkPaper) Color(0xFFFAFAFA) else Color(0xFF111827)
        val pillMuted = if (isDarkPaper) Color(0xFFA1A1AA) else Color(0xFF6B7280)
        val displayDeg = RulerGeometry.normalizeDisplayDegrees(rulerState.angleDegrees)

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = pillBg,
            border = BorderStroke(1.dp, pillBorder),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${displayDeg}°",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = pillText,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                listOf(0f, 30f, 45f, 90f).forEach { preset ->
                    val isCurrent = abs(rulerState.angleDegrees - preset) < 0.5f
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) pillText else Color.Transparent,
                        border = BorderStroke(0.8.dp, if (isCurrent) pillText else pillBorder),
                        modifier = Modifier.clickable {
                            onUpdateRuler(rulerState.copy(angleDegrees = preset))
                        }
                    ) {
                        Text(
                            text = "${preset.toInt()}°",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCurrent) pillBg else pillMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(26.dp)
                        .clickable(onClick = onClose)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Tutup Penggaris",
                            tint = pillMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}
