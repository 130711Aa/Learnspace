package com.lernspace.app.ui.components

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RenderNode
import android.os.Build
import android.view.MotionEvent
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.setFrom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.withSave
import androidx.ink.authoring.InProgressStrokeId
import androidx.ink.authoring.InProgressStrokesFinishedListener
import androidx.ink.authoring.InProgressStrokesView
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushBehavior
import androidx.ink.brush.BrushBehavior.OutOfRange
import androidx.ink.brush.BrushBehavior.Source
import androidx.ink.brush.BrushBehavior.Target
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.BrushTip
import androidx.ink.brush.ExperimentalInkCustomBrushApi
import androidx.ink.brush.InputToolType
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.compose.createWithComposeColor
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import androidx.input.motionprediction.MotionEventPredictor
import com.lernspace.app.ui.workspace.model.PenBrushType
import com.lernspace.app.ui.workspace.model.PenStrokeStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.util.IdentityHashMap
import java.util.WeakHashMap
import java.util.concurrent.Executors
import kotlin.math.ceil
import kotlin.math.floor

val LocalIsInMultiWindowMode = staticCompositionLocalOf { false }

@OptIn(ExperimentalInkCustomBrushApi::class)
val FountainPenBrushFamily: BrushFamily by lazy {
    BrushFamily(
        tip = BrushTip(
            behaviors = listOf(
                // Subtle taper at stroke end
                BrushBehavior(
                    Source.DISTANCE_REMAINING_IN_MULTIPLES_OF_BRUSH_SIZE,
                    Target.SIZE_MULTIPLIER,
                    sourceValueRangeStart = 2.5f,
                    sourceValueRangeEnd = 0f,
                    targetModifierRangeStart = 1f,
                    targetModifierRangeEnd = 0.65f,
                    OutOfRange.CLAMP,
                ),
                // Responsive real-time pressure sensitivity (0.10..0.75 -> 0.45x..2.20x)
                BrushBehavior(
                    Source.NORMALIZED_PRESSURE,
                    Target.SIZE_MULTIPLIER,
                    sourceValueRangeStart = 0.10f,
                    sourceValueRangeEnd = 0.75f,
                    targetModifierRangeStart = 0.45f,
                    targetModifierRangeEnd = 2.20f,
                    OutOfRange.CLAMP,
                    responseTimeMillis = 15L,
                    enabledToolTypes = setOf(InputToolType.STYLUS),
                ),
                // Subtle calligraphy direction variation
                BrushBehavior(
                    Source.NORMALIZED_DIRECTION_Y,
                    Target.SIZE_MULTIPLIER,
                    sourceValueRangeStart = 0.35f,
                    sourceValueRangeEnd = 0.75f,
                    targetModifierRangeStart = 1.0f,
                    targetModifierRangeEnd = 1.22f,
                    OutOfRange.CLAMP,
                    responseTimeMillis = 20L,
                ),
            )
        ),
        inputModel = BrushFamily.SlidingWindowModel(),
    )
}

@OptIn(ExperimentalInkCustomBrushApi::class)
fun createDynamicPenBrushFamily(
    brushType: PenBrushType,
    tipSharpness: Float,
    pressureSensitivity: Float,
    tipFlatness: Float,
    stabilization: Float = 0.15f
): BrushFamily {
    val sharp = tipSharpness.coerceIn(0f, 1f)
    val press = pressureSensitivity.coerceIn(0f, 1f)
    val flat = tipFlatness.coerceIn(0f, 1f)
    val stab = stabilization.coerceIn(0f, 1f)
    val windowMs = (1L + (49f * stab).toLong()).coerceIn(1L, 50L)
    val behaviorRespMs = (5L + (20f * stab).toLong()).coerceIn(5L, 25L)
    val inputModel = BrushFamily.SlidingWindowModel(
        windowDurationMillis = windowMs,
        upsamplingFrequencyHz = 180
    )

    return when (brushType) {
        PenBrushType.MARKER -> try {
            StockBrushes.marker().copy(inputModel = inputModel)
        } catch (_: Throwable) {
            StockBrushes.marker()
        }
        PenBrushType.PRESSURE_PEN -> {
            val behaviors = buildList {
                if (sharp > 0.02f) {
                    add(
                        BrushBehavior(
                            Source.DISTANCE_REMAINING_IN_MULTIPLES_OF_BRUSH_SIZE,
                            Target.SIZE_MULTIPLIER,
                            sourceValueRangeStart = 2.5f,
                            sourceValueRangeEnd = 0f,
                            targetModifierRangeStart = 1f,
                            targetModifierRangeEnd = (1f - 0.70f * sharp).coerceIn(0.25f, 0.98f),
                            OutOfRange.CLAMP,
                        )
                    )
                }
                if (press > 0.02f) {
                    add(
                        BrushBehavior(
                            Source.NORMALIZED_PRESSURE,
                            Target.SIZE_MULTIPLIER,
                            sourceValueRangeStart = 0.10f,
                            sourceValueRangeEnd = 0.75f,
                            targetModifierRangeStart = (1f - 0.55f * press).coerceIn(0.30f, 0.98f),
                            targetModifierRangeEnd = (1f + 1.40f * press).coerceAtLeast(1.02f),
                            OutOfRange.CLAMP,
                            responseTimeMillis = behaviorRespMs,
                            enabledToolTypes = setOf(InputToolType.STYLUS),
                        )
                    )
                }
                if (flat > 0.02f) {
                    add(
                        BrushBehavior(
                            Source.NORMALIZED_DIRECTION_Y,
                            Target.SIZE_MULTIPLIER,
                            sourceValueRangeStart = 0.35f,
                            sourceValueRangeEnd = 0.75f,
                            targetModifierRangeStart = 1.0f,
                            targetModifierRangeEnd = (1.0f + 0.65f * flat).coerceAtLeast(1.02f),
                            OutOfRange.CLAMP,
                            responseTimeMillis = behaviorRespMs,
                        )
                    )
                }
            }
            BrushFamily(
                tip = BrushTip(behaviors = behaviors),
                inputModel = inputModel,
            )
        }
    }
}

private class StyledStrokeScratch {
    val tmpInput = StrokeInput()
    val path = android.graphics.Path()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
}

private val mainStyledScratch = StyledStrokeScratch()

private fun drawStyledOrInkStroke(
    canvas: android.graphics.Canvas,
    stroke: Stroke,
    style: PenStrokeStyle?,
    renderer: CanvasStrokeRenderer,
    matrix: Matrix,
    scratch: StyledStrokeScratch = mainStyledScratch
) {
    if (style == null || style == PenStrokeStyle.SOLID || stroke.inputs.size < 2) {
        renderer.draw(canvas = canvas, stroke = stroke, strokeToScreenTransform = matrix)
        return
    }
    val inputs = stroke.inputs
    val count = inputs.size
    scratch.path.reset()
    inputs.populate(0, scratch.tmpInput)
    scratch.path.moveTo(scratch.tmpInput.x, scratch.tmpInput.y)
    for (i in 1 until count) {
        inputs.populate(i, scratch.tmpInput)
        scratch.path.lineTo(scratch.tmpInput.x, scratch.tmpInput.y)
    }
    val w = stroke.brush.size.coerceAtLeast(1f)
    scratch.paint.color = stroke.brush.colorIntArgb
    scratch.paint.strokeWidth = w
    scratch.paint.pathEffect = when (style) {
        PenStrokeStyle.DASHED -> android.graphics.DashPathEffect(floatArrayOf(w * 3.0f, w * 2.2f), 0f)
        PenStrokeStyle.DOTTED -> android.graphics.DashPathEffect(floatArrayOf(0.1f, w * 2.2f), 0f)
        PenStrokeStyle.SOLID -> null
    }
    canvas.drawPath(scratch.path, scratch.paint)
}

private val audioFlowTmpInput = StrokeInput()
private val audioFlowTmpInput2 = StrokeInput()
private val audioFlowTipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
}

private fun strokeVisualDurationMs(stroke: Stroke, scratchInput: StrokeInput): Long {
    val count = stroke.inputs.size
    if (count < 2) return 220L
    stroke.inputs.populate(0, scratchInput)
    val t0 = scratchInput.elapsedTimeMillis
    stroke.inputs.populate(count - 1, scratchInput)
    val tEnd = scratchInput.elapsedTimeMillis
    return (tEnd - t0).coerceIn(180L, 1800L)
}

private fun drawFlowingStrokePrefix(
    canvas: android.graphics.Canvas,
    stroke: Stroke,
    progress: Float,
    isDarkPaper: Boolean,
    style: PenStrokeStyle?,
    scratch: StyledStrokeScratch,
    tipPaint: Paint
) {
    val inputs = stroke.inputs
    val count = inputs.size
    if (count == 0 || progress <= 0f) return

    val w = stroke.brush.size.coerceAtLeast(1f)
    val rawColor = stroke.brush.colorIntArgb
    val resolvedColor = if (!isHighlighterStroke(stroke) && isDarkPaper && isDarkInkColor(rawColor)) {
        0xFFF8FAFC.toInt()
    } else {
        rawColor
    }

    if (count == 1) {
        inputs.populate(0, scratch.tmpInput)
        tipPaint.color = resolvedColor
        canvas.drawCircle(scratch.tmpInput.x, scratch.tmpInput.y, w * 0.5f, tipPaint)
        return
    }

    inputs.populate(0, scratch.tmpInput)
    val t0 = scratch.tmpInput.elapsedTimeMillis
    inputs.populate(count - 1, audioFlowTmpInput2)
    val tEnd = audioFlowTmpInput2.elapsedTimeMillis
    val rawDur = tEnd - t0

    scratch.path.reset()
    var prevX = scratch.tmpInput.x
    var prevY = scratch.tmpInput.y
    var prevT = t0
    var tipX = prevX
    var tipY = prevY
    scratch.path.moveTo(prevX, prevY)

    if (rawDur > 20L) {
        val targetElapsed = t0 + (rawDur * progress).toLong()
        for (i in 1 until count) {
            inputs.populate(i, scratch.tmpInput)
            val x = scratch.tmpInput.x
            val y = scratch.tmpInput.y
            val t = scratch.tmpInput.elapsedTimeMillis
            if (t <= targetElapsed) {
                scratch.path.quadTo(prevX, prevY, (prevX + x) * 0.5f, (prevY + y) * 0.5f)
                prevX = x
                prevY = y
                prevT = t
                tipX = x
                tipY = y
            } else {
                val frac = if (t > prevT) ((targetElapsed - prevT).toFloat() / (t - prevT).toFloat()).coerceIn(0f, 1f) else 1f
                tipX = prevX + (x - prevX) * frac
                tipY = prevY + (y - prevY) * frac
                scratch.path.lineTo(tipX, tipY)
                break
            }
        }
    } else {
        var totalLen = 0f
        var lx = prevX
        var ly = prevY
        for (i in 1 until count) {
            inputs.populate(i, scratch.tmpInput)
            totalLen += kotlin.math.hypot(scratch.tmpInput.x - lx, scratch.tmpInput.y - ly)
            lx = scratch.tmpInput.x
            ly = scratch.tmpInput.y
        }
        val targetLen = totalLen * progress
        var accumLen = 0f
        for (i in 1 until count) {
            inputs.populate(i, scratch.tmpInput)
            val x = scratch.tmpInput.x
            val y = scratch.tmpInput.y
            val segLen = kotlin.math.hypot(x - prevX, y - prevY)
            if (accumLen + segLen <= targetLen) {
                scratch.path.quadTo(prevX, prevY, (prevX + x) * 0.5f, (prevY + y) * 0.5f)
                accumLen += segLen
                prevX = x
                prevY = y
                tipX = x
                tipY = y
            } else {
                val frac = if (segLen > 1e-4f) ((targetLen - accumLen) / segLen).coerceIn(0f, 1f) else 1f
                tipX = prevX + (x - prevX) * frac
                tipY = prevY + (y - prevY) * frac
                scratch.path.lineTo(tipX, tipY)
                break
            }
        }
    }

    scratch.paint.color = resolvedColor
    scratch.paint.strokeWidth = w
    scratch.paint.pathEffect = when (style) {
        PenStrokeStyle.DASHED -> android.graphics.DashPathEffect(floatArrayOf(w * 3.0f, w * 2.2f), 0f)
        PenStrokeStyle.DOTTED -> android.graphics.DashPathEffect(floatArrayOf(0.1f, w * 2.2f), 0f)
        PenStrokeStyle.SOLID, null -> null
    }
    canvas.drawPath(scratch.path, scratch.paint)
}

fun createDefaultPenBrush(): Brush {
    return Brush.createWithComposeColor(
        family = FountainPenBrushFamily,
        color = Color.Black,
        size = 5f,
        epsilon = 0.1f,
    )
}

/**
 * Checks if a 32-bit ARGB color has low luminance (black, dark slate, charcoal ink).
 */
private fun isDarkInkColor(colorInt: Int): Boolean {
    val r = (colorInt shr 16) and 0xFF
    val g = (colorInt shr 8) and 0xFF
    val b = colorInt and 0xFF
    val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
    return lum < 0.22f
}

/**
 * Checks if a stroke belongs to the highlighter brush family.
 * Highlighters are rendered underneath regular pen ink so written text stays 100% crisp and readable.
 */
private fun isHighlighterStroke(stroke: Stroke): Boolean {
    return stroke.brush.family == StockBrushes.highlighter()
}

private const val CHUNK_WORLD_SIZE = 512f
private const val MAX_LIVE_TAIL_STROKES = 48
private const val LIVE_TAIL_BAKE_BATCH = 32

object SharedStrokeBoundsCache {
    private val lock = Any()
    private val boundsCache = WeakHashMap<Stroke, FloatArray>()

    fun getOrCompute(stroke: Stroke, scratchInput: StrokeInput = StrokeInput()): FloatArray? {
        synchronized(lock) {
            boundsCache[stroke]?.let { return it }
        }
        val inputs = stroke.inputs
        val count = inputs.size
        if (count == 0) return null
        inputs.populate(0, scratchInput)
        var minX = scratchInput.x
        var maxX = scratchInput.x
        var minY = scratchInput.y
        var maxY = scratchInput.y
        for (i in 1 until count) {
            inputs.populate(i, scratchInput)
            val x = scratchInput.x
            val y = scratchInput.y
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
        val pad = stroke.brush.size * 0.75f + 6f
        val computed = floatArrayOf(minX - pad, minY - pad, maxX + pad, maxY + pad)
        synchronized(lock) {
            boundsCache[stroke] = computed
        }
        return computed
    }

    fun precomputeBounds(strokes: List<Stroke>) {
        if (strokes.isEmpty()) return
        val scratch = StrokeInput()
        for (i in 0 until strokes.size) {
            getOrCompute(strokes[i], scratch)
        }
    }
}

private class StrokeBoundsIndex {
    val reusableInput = StrokeInput()

    fun getStrokeBounds(stroke: Stroke): FloatArray? {
        return SharedStrokeBoundsCache.getOrCompute(stroke, reusableInput)
    }

    fun intersects(bounds: FloatArray, left: Float, top: Float, right: Float, bottom: Float): Boolean {
        return bounds[2] >= left && bounds[0] <= right && bounds[3] >= top && bounds[1] <= bottom
    }
}

private fun recordStrokesToCanvas(
    rc: android.graphics.Canvas,
    strokes: List<Stroke>,
    isDarkPaper: Boolean,
    darkStrokePaint: Paint,
    renderer: CanvasStrokeRenderer,
    localMatrix: Matrix,
    strokeLineStyles: Map<Stroke, PenStrokeStyle> = emptyMap(),
    scratch: StyledStrokeScratch = mainStyledScratch
) {
    if (!isDarkPaper) {
        // Pass 1: Under-ink highlighter rendering (luminous color washes behind text)
        for (i in 0 until strokes.size) {
            if (isHighlighterStroke(strokes[i])) {
                renderer.draw(
                    canvas = rc,
                    stroke = strokes[i],
                    strokeToScreenTransform = localMatrix
                )
            }
        }
        // Pass 2: Regular pen and shape strokes rendered crisp on top
        for (i in 0 until strokes.size) {
            val s = strokes[i]
            if (!isHighlighterStroke(s)) {
                drawStyledOrInkStroke(
                    canvas = rc,
                    stroke = s,
                    style = strokeLineStyles[s],
                    renderer = renderer,
                    matrix = localMatrix,
                    scratch = scratch
                )
            }
        }
    } else {
        // Pass 1: Highlighters under ink on dark paper
        for (i in 0 until strokes.size) {
            if (isHighlighterStroke(strokes[i])) {
                renderer.draw(
                    canvas = rc,
                    stroke = strokes[i],
                    strokeToScreenTransform = localMatrix
                )
            }
        }
        // Pass 2: Pen strokes on dark paper with smart inversion for dark ink
        var i = 0
        val count = strokes.size
        while (i < count) {
            if (isHighlighterStroke(strokes[i])) {
                i++
                continue
            }
            val isDark = isDarkInkColor(strokes[i].brush.colorIntArgb)
            val batchStart = i
            while (i < count && !isHighlighterStroke(strokes[i]) && isDarkInkColor(strokes[i].brush.colorIntArgb) == isDark) {
                i++
            }
            if (isDark) {
                rc.saveLayer(null, darkStrokePaint)
                for (j in batchStart until i) {
                    val s = strokes[j]
                    if (!isHighlighterStroke(s)) {
                        drawStyledOrInkStroke(
                            canvas = rc,
                            stroke = s,
                            style = strokeLineStyles[s],
                            renderer = renderer,
                            matrix = localMatrix,
                            scratch = scratch
                        )
                    }
                }
                rc.restore()
            } else {
                for (j in batchStart until i) {
                    val s = strokes[j]
                    if (!isHighlighterStroke(s)) {
                        drawStyledOrInkStroke(
                            canvas = rc,
                            stroke = s,
                            style = strokeLineStyles[s],
                            renderer = renderer,
                            matrix = localMatrix,
                            scratch = scratch
                        )
                    }
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private class WorldStrokeChunk(
    val key: Long
) {
    val strokes = ArrayList<Stroke>()
    var minX: Float = Float.POSITIVE_INFINITY
    var minY: Float = Float.POSITIVE_INFINITY
    var maxX: Float = Float.NEGATIVE_INFINITY
    var maxY: Float = Float.NEGATIVE_INFINITY
    val renderNode = RenderNode("StrokeChunk").apply {
        setClipToBounds(false)
    }
    var recorded: Boolean = false
    var recordedDarkPaper: Boolean = false
    var recordedScale: Float = 1f
    private val localMatrix = Matrix()

    fun addStroke(stroke: Stroke, bounds: FloatArray?) {
        strokes.add(stroke)
        if (bounds != null) {
            if (bounds[0] < minX) minX = bounds[0]
            if (bounds[1] < minY) minY = bounds[1]
            if (bounds[2] > maxX) maxX = bounds[2]
            if (bounds[3] > maxY) maxY = bounds[3]
        }
        recorded = false
    }

    fun replaceIfChanged(nextList: List<Stroke>, boundsIndex: StrokeBoundsIndex): Boolean {
        if (strokes.size == nextList.size) {
            var allSame = true
            for (i in 0 until strokes.size) {
                if (strokes[i] !== nextList[i]) {
                    allSame = false
                    break
                }
            }
            if (allSame) return false
        }
        strokes.clear()
        strokes.ensureCapacity(nextList.size)
        minX = Float.POSITIVE_INFINITY
        minY = Float.POSITIVE_INFINITY
        maxX = Float.NEGATIVE_INFINITY
        maxY = Float.NEGATIVE_INFINITY
        for (i in 0 until nextList.size) {
            val s = nextList[i]
            strokes.add(s)
            val b = boundsIndex.getStrokeBounds(s)
            if (b != null) {
                if (b[0] < minX) minX = b[0]
                if (b[1] < minY) minY = b[1]
                if (b[2] > maxX) maxX = b[2]
                if (b[3] > maxY) maxY = b[3]
            }
        }
        recorded = false
        return true
    }

    fun intersects(left: Float, top: Float, right: Float, bottom: Float): Boolean {
        if (strokes.isEmpty() || minX == Float.POSITIVE_INFINITY) return true
        return maxX >= left && minX <= right && maxY >= top && minY <= bottom
    }

    private fun computeTargetScale(desiredLodScale: Float): Float {
        val baseW = if (maxX > minX) (maxX - minX) else 512f
        val baseH = if (maxY > minY) (maxY - minY) else 512f
        val maxDim = maxOf(baseW, baseH).coerceAtLeast(1f)
        val maxSafeScale = (2048f / maxDim).coerceAtLeast(1f)
        return desiredLodScale.coerceAtMost(maxSafeScale)
    }

    fun isReady(isDarkPaper: Boolean, desiredLodScale: Float): Boolean {
        val targetScale = computeTargetScale(desiredLodScale)
        return recorded && recordedDarkPaper == isDarkPaper && recordedScale == targetScale && renderNode.hasDisplayList()
    }

    fun ensureRecorded(
        isDarkPaper: Boolean,
        darkStrokePaint: Paint,
        renderer: CanvasStrokeRenderer,
        desiredLodScale: Float,
        strokeLineStyles: Map<Stroke, PenStrokeStyle> = emptyMap()
    ) {
        val baseW = if (maxX > minX) (maxX - minX) else 512f
        val baseH = if (maxY > minY) (maxY - minY) else 512f
        val targetScale = computeTargetScale(desiredLodScale)

        if (recorded && recordedDarkPaper == isDarkPaper && recordedScale == targetScale && renderNode.hasDisplayList()) {
            return
        }
        val w = ceil(baseW * targetScale).toInt().coerceAtLeast(1)
        val h = ceil(baseH * targetScale).toInt().coerceAtLeast(1)
        val ox = if (minX.isFinite()) minX else 0f
        val oy = if (minY.isFinite()) minY else 0f

        renderNode.setPosition(0, 0, w, h)
        localMatrix.reset()
        localMatrix.postTranslate(-ox, -oy)
        localMatrix.postScale(targetScale, targetScale)

        val rc = renderNode.beginRecording(w, h)
        try {
            rc.scale(targetScale, targetScale)
            rc.translate(-ox, -oy)
            recordStrokesToCanvas(
                rc = rc,
                strokes = strokes,
                isDarkPaper = isDarkPaper,
                darkStrokePaint = darkStrokePaint,
                renderer = renderer,
                localMatrix = localMatrix,
                strokeLineStyles = strokeLineStyles
            )
        } finally {
            renderNode.endRecording()
        }
        recorded = true
        recordedDarkPaper = isDarkPaper
        recordedScale = targetScale
    }

    fun discard() {
        renderNode.discardDisplayList()
        strokes.clear()
        recorded = false
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private class GpuChunkCache(
    private val boundsIndex: StrokeBoundsIndex
) {
    val cachedStrokeRefs = ArrayList<Stroke>()
    val liveTailStrokes = ArrayList<Stroke>()
    val chunksMap = HashMap<Long, WorldStrokeChunk>()
    val chunksList = ArrayList<WorldStrokeChunk>()
    private val tempBuckets = HashMap<Long, ArrayList<Stroke>>()
    var lastDarkPaper: Boolean = false
    var lastHiddenStrokes: Set<Stroke> = emptySet()

    fun release() {
        for (i in 0 until chunksList.size) {
            chunksList[i].discard()
        }
        chunksList.clear()
        chunksMap.clear()
        liveTailStrokes.clear()
        cachedStrokeRefs.clear()
        lastHiddenStrokes = emptySet()
    }

    fun flushLiveTail() {
        if (liveTailStrokes.isEmpty()) return
        for (i in 0 until liveTailStrokes.size) {
            addStrokeToChunk(liveTailStrokes[i])
        }
        liveTailStrokes.clear()
    }

    private fun chunkKeyForStroke(stroke: Stroke): Long {
        val bounds = boundsIndex.getStrokeBounds(stroke) ?: return 0L
        val cx = (bounds[0] + bounds[2]) * 0.5f
        val cy = (bounds[1] + bounds[3]) * 0.5f
        val gx = floor(cx / CHUNK_WORLD_SIZE).toInt()
        val gy = floor(cy / CHUNK_WORLD_SIZE).toInt()
        return (gx.toLong() shl 32) or (gy.toLong() and 0xFFFFFFFFL)
    }

    fun syncStrokes(strokes: List<Stroke>, hiddenStrokes: Set<Stroke>, isDarkPaper: Boolean) {
        val count = strokes.size
        if (count == 0) {
            if (cachedStrokeRefs.isNotEmpty()) release()
            lastDarkPaper = isDarkPaper
            lastHiddenStrokes = hiddenStrokes
            return
        }

        val hiddenChanged = lastHiddenStrokes !== hiddenStrokes &&
            !(lastHiddenStrokes.isEmpty() && hiddenStrokes.isEmpty())

        var prefixMatch = !hiddenChanged && count >= cachedStrokeRefs.size
        if (prefixMatch) {
            val prevCount = cachedStrokeRefs.size
            for (i in 0 until prevCount) {
                if (strokes[i] !== cachedStrokeRefs[i]) {
                    prefixMatch = false
                    break
                }
            }
        }

        if (prefixMatch && count == cachedStrokeRefs.size && lastDarkPaper == isDarkPaper) {
            return
        }

        if (prefixMatch && hiddenStrokes.isEmpty()) {
            for (i in cachedStrokeRefs.size until count) {
                val s = strokes[i]
                liveTailStrokes.add(s)
                cachedStrokeRefs.add(s)
            }
            // Cap the uncached tail so direct-drawn strokes never accumulate unboundedly during rapid writing
            if (liveTailStrokes.size > MAX_LIVE_TAIL_STROKES) {
                val bakeCount = (liveTailStrokes.size - (MAX_LIVE_TAIL_STROKES - LIVE_TAIL_BAKE_BATCH))
                    .coerceAtMost(liveTailStrokes.size)
                for (i in 0 until bakeCount) {
                    addStrokeToChunk(liveTailStrokes[i])
                }
                liveTailStrokes.subList(0, bakeCount).clear()
            }
        } else {
            // Smart per-chunk diff: only chunks whose strokes changed (e.g. under eraser or lasso drag) re-record!
            liveTailStrokes.clear()
            tempBuckets.values.forEach { it.clear() }
            for (i in 0 until count) {
                val s = strokes[i]
                if (hiddenStrokes.isNotEmpty() && hiddenStrokes.contains(s)) continue
                val key = chunkKeyForStroke(s)
                var list = tempBuckets[key]
                if (list == null) {
                    list = ArrayList()
                    tempBuckets[key] = list
                }
                list.add(s)
            }

            // Discard chunks that are now empty
            for (idx in chunksList.indices.reversed()) {
                val ch = chunksList[idx]
                val bucket = tempBuckets[ch.key]
                if (bucket == null || bucket.isEmpty()) {
                    ch.discard()
                    chunksMap.remove(ch.key)
                    chunksList.removeAt(idx)
                }
            }

            // Diff existing chunks and add new ones
            for ((key, bucket) in tempBuckets) {
                if (bucket.isEmpty()) continue
                val existing = chunksMap[key]
                if (existing != null) {
                    existing.replaceIfChanged(bucket, boundsIndex)
                } else {
                    val newChunk = WorldStrokeChunk(key)
                    newChunk.replaceIfChanged(bucket, boundsIndex)
                    chunksMap[key] = newChunk
                    chunksList.add(newChunk)
                }
            }

            cachedStrokeRefs.clear()
            cachedStrokeRefs.ensureCapacity(count)
            cachedStrokeRefs.addAll(strokes)
        }
        lastDarkPaper = isDarkPaper
        lastHiddenStrokes = hiddenStrokes
    }

    private fun addStrokeToChunk(stroke: Stroke) {
        val key = chunkKeyForStroke(stroke)
        val chunk = chunksMap.getOrPut(key) {
            WorldStrokeChunk(key).also { chunksList.add(it) }
        }
        chunk.addStroke(stroke, boundsIndex.getStrokeBounds(stroke))
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private class MovingStrokesCache(
    private val boundsIndex: StrokeBoundsIndex
) {
    val renderNode = RenderNode("MovingStrokes").apply {
        setClipToBounds(false)
    }
    var lastStrokesRef: List<Stroke>? = null
    var lastDarkPaper: Boolean = false
    var recordedScale: Float = 1f
    var minX: Float = 0f
    var minY: Float = 0f
    var maxX: Float = 512f
    var maxY: Float = 512f
    private val localMatrix = Matrix()

    fun release() {
        renderNode.discardDisplayList()
        lastStrokesRef = null
    }

    fun ensureRecorded(
        strokes: List<Stroke>,
        isDarkPaper: Boolean,
        darkStrokePaint: Paint,
        renderer: CanvasStrokeRenderer,
        desiredLodScale: Float
    ) {
        if (strokes.isEmpty()) {
            if (lastStrokesRef != null) release()
            return
        }
        val listChanged = lastStrokesRef !== strokes
        if (listChanged) {
            var bMinX = Float.POSITIVE_INFINITY
            var bMinY = Float.POSITIVE_INFINITY
            var bMaxX = Float.NEGATIVE_INFINITY
            var bMaxY = Float.NEGATIVE_INFINITY
            for (i in 0 until strokes.size) {
                val b = boundsIndex.getStrokeBounds(strokes[i]) ?: continue
                if (b[0] < bMinX) bMinX = b[0]
                if (b[1] < bMinY) bMinY = b[1]
                if (b[2] > bMaxX) bMaxX = b[2]
                if (b[3] > bMaxY) bMaxY = b[3]
            }
            minX = if (bMinX.isFinite()) bMinX else 0f
            minY = if (bMinY.isFinite()) bMinY else 0f
            maxX = if (bMaxX.isFinite()) bMaxX else 512f
            maxY = if (bMaxY.isFinite()) bMaxY else 512f
        }

        val baseW = (maxX - minX).coerceAtLeast(1f)
        val baseH = (maxY - minY).coerceAtLeast(1f)
        val maxDim = maxOf(baseW, baseH).coerceAtLeast(1f)
        val maxSafeScale = (2048f / maxDim).coerceAtLeast(1f)
        val targetScale = desiredLodScale.coerceAtMost(maxSafeScale)

        if (!listChanged && lastDarkPaper == isDarkPaper && recordedScale == targetScale && renderNode.hasDisplayList()) {
            return
        }

        val w = ceil(baseW * targetScale).toInt().coerceAtLeast(1)
        val h = ceil(baseH * targetScale).toInt().coerceAtLeast(1)

        renderNode.setPosition(0, 0, w, h)
        localMatrix.reset()
        localMatrix.postTranslate(-minX, -minY)
        localMatrix.postScale(targetScale, targetScale)

        val rc = renderNode.beginRecording(w, h)
        try {
            rc.scale(targetScale, targetScale)
            rc.translate(-minX, -minY)
            recordStrokesToCanvas(
                rc = rc,
                strokes = strokes,
                isDarkPaper = isDarkPaper,
                darkStrokePaint = darkStrokePaint,
                renderer = renderer,
                localMatrix = localMatrix
            )
        } finally {
            renderNode.endRecording()
        }
        lastStrokesRef = strokes
        lastDarkPaper = isDarkPaper
        recordedScale = targetScale
    }
}

private fun drawCulledStrokesDirect(
    canvas: android.graphics.Canvas,
    strokes: List<Stroke>,
    isDarkPaper: Boolean,
    darkStrokePaint: Paint,
    renderer: CanvasStrokeRenderer,
    matrix: Matrix,
    boundsIndex: StrokeBoundsIndex,
    visLeft: Float,
    visTop: Float,
    visRight: Float,
    visBottom: Float,
    strokeLineStyles: Map<Stroke, PenStrokeStyle> = emptyMap()
) {
    val count = strokes.size

    // Pass 1: Highlighters rendered first (under ink)
    for (i in 0 until count) {
        val stroke = strokes[i]
        if (!isHighlighterStroke(stroke)) continue
        val bounds = boundsIndex.getStrokeBounds(stroke)
        if (bounds != null && !boundsIndex.intersects(bounds, visLeft, visTop, visRight, visBottom)) {
            continue
        }
        renderer.draw(
            canvas = canvas,
            stroke = stroke,
            strokeToScreenTransform = matrix
        )
    }

    // Pass 2: Pen strokes rendered on top
    if (!isDarkPaper) {
        for (i in 0 until count) {
            val stroke = strokes[i]
            if (isHighlighterStroke(stroke)) continue
            val bounds = boundsIndex.getStrokeBounds(stroke)
            if (bounds != null && !boundsIndex.intersects(bounds, visLeft, visTop, visRight, visBottom)) {
                continue
            }
            drawStyledOrInkStroke(
                canvas = canvas,
                stroke = stroke,
                style = strokeLineStyles[stroke],
                renderer = renderer,
                matrix = matrix
            )
        }
    } else {
        var i = 0
        while (i < count) {
            if (isHighlighterStroke(strokes[i])) {
                i++
                continue
            }
            val isDark = isDarkInkColor(strokes[i].brush.colorIntArgb)
            val batchStart = i
            while (i < count && !isHighlighterStroke(strokes[i]) && isDarkInkColor(strokes[i].brush.colorIntArgb) == isDark) {
                i++
            }
            if (isDark) {
                var anyVisible = false
                for (j in batchStart until i) {
                    if (isHighlighterStroke(strokes[j])) continue
                    val b = boundsIndex.getStrokeBounds(strokes[j])
                    if (b == null || boundsIndex.intersects(b, visLeft, visTop, visRight, visBottom)) {
                        anyVisible = true
                        break
                    }
                }
                if (!anyVisible) continue
                canvas.saveLayer(null, darkStrokePaint)
                for (j in batchStart until i) {
                    val stroke = strokes[j]
                    if (isHighlighterStroke(stroke)) continue
                    val bounds = boundsIndex.getStrokeBounds(stroke)
                    if (bounds != null && !boundsIndex.intersects(bounds, visLeft, visTop, visRight, visBottom)) {
                        continue
                    }
                    drawStyledOrInkStroke(
                        canvas = canvas,
                        stroke = stroke,
                        style = strokeLineStyles[stroke],
                        renderer = renderer,
                        matrix = matrix
                    )
                }
                canvas.restore()
            } else {
                for (j in batchStart until i) {
                    val stroke = strokes[j]
                    if (isHighlighterStroke(stroke)) continue
                    val bounds = boundsIndex.getStrokeBounds(stroke)
                    if (bounds != null && !boundsIndex.intersects(bounds, visLeft, visTop, visRight, visBottom)) {
                        continue
                    }
                    drawStyledOrInkStroke(
                        canvas = canvas,
                        stroke = stroke,
                        style = strokeLineStyles[stroke],
                        renderer = renderer,
                        matrix = matrix
                    )
                }
            }
        }
    }
}

@Composable
fun DrawingSurface(
    strokes: List<Stroke>,
    canvasStrokeRenderer: CanvasStrokeRenderer,
    currentBrush: Brush,
    onGetNextBrush: () -> Brush,
    onStrokesFinished: (List<Stroke>) -> Unit,
    isEraserMode: Boolean,
    isDarkPaper: Boolean = false,
    scaleProvider: () -> Float = { 1f },
    panXProvider: () -> Float = { 0f },
    panYProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
    isDrawingEnabled: Boolean = true,
    isFingerDrawingEnabled: Boolean = false,
    transformGeneration: Int = 0,
    eraserRadiusPx: Float = 30f,
    onErase: (Float, Float) -> Unit = { _, _ -> },
    onEraseStart: () -> Unit = {},
    onEraseEnd: () -> Unit = {},
    hiddenStrokes: Set<Stroke> = emptySet(),
    movingStrokes: List<Stroke> = emptyList(),
    movingOffsetProvider: () -> Offset = { Offset.Zero },
    movingScaleProvider: () -> Float = { 1f },
    movingPivotProvider: () -> Offset = { Offset.Zero },
    movingRotationDegProvider: () -> Float = { 0f },
    isAudioSyncActive: Boolean = false,
    audioPlaybackPosMsProvider: () -> Long = { 0L },
    strokeAudioTimestamps: Map<Stroke, Long> = emptyMap(),
    strokeLineStyles: Map<Stroke, PenStrokeStyle> = emptyMap()
) {
    val currentOnErase by rememberUpdatedState(onErase)
    val currentOnEraseStart by rememberUpdatedState(onEraseStart)
    val currentOnEraseEnd by rememberUpdatedState(onEraseEnd)
    val currentScaleProvider by rememberUpdatedState(scaleProvider)
    val currentPanXProvider by rememberUpdatedState(panXProvider)
    val currentPanYProvider by rememberUpdatedState(panYProvider)
    val currentMovingOffsetProvider by rememberUpdatedState(movingOffsetProvider)
    val currentMovingScaleProvider by rememberUpdatedState(movingScaleProvider)
    val currentMovingPivotProvider by rememberUpdatedState(movingPivotProvider)
    val currentMovingRotationDegProvider by rememberUpdatedState(movingRotationDegProvider)
    val currentAudioPlaybackPosMsProvider by rememberUpdatedState(audioPlaybackPosMsProvider)

    val boundsIndex = remember { StrokeBoundsIndex() }
    val directMatrix = remember { Matrix() }
    val gpuChunkCache = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) GpuChunkCache(boundsIndex) else null
    }
    val movingStrokesCache = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MovingStrokesCache(boundsIndex) else null
    }
    DisposableEffect(Unit) {
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                gpuChunkCache?.release()
                movingStrokesCache?.release()
            }
        }
    }

    // Smart Stroke Inversion Filter for Dark Paper:
    // Dark/black strokes (lum < 0.22f) are rendered into a hardware-accelerated layer that
    // maps color directly to crisp off-white (#F8FAFC) while preserving exact antialiasing/alpha.
    val darkStrokePaint = remember {
        val cm = ColorMatrix(floatArrayOf(
            0f, 0f, 0f, 0f, 248f,
            0f, 0f, 0f, 0f, 250f,
            0f, 0f, 0f, 0f, 252f,
            0f, 0f, 0f, 1f, 0f
        ))
        Paint().apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
    }

    // Muted gray filter for strokes not yet reached during audio playback
    val unreachedGrayPaint = remember {
        val cm = ColorMatrix().apply { setSaturation(0f) }
        Paint().apply {
            alpha = 68 // ~27% opacity muted gray
            colorFilter = ColorMatrixColorFilter(cm)
        }
    }

    var chunkWarmupTick by remember { mutableIntStateOf(0) }
    var hasPendingChunks by remember { mutableStateOf(false) }
    var tailFlushTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(hasPendingChunks, chunkWarmupTick) {
        if (hasPendingChunks) {
            withFrameNanos { }
            chunkWarmupTick++
        }
    }

    LaunchedEffect(gpuChunkCache) {
        snapshotFlow { strokes.size }.collectLatest { count ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && gpuChunkCache != null && count > 0) {
                delay(650L)
                if (gpuChunkCache.liveTailStrokes.isNotEmpty()) {
                    gpuChunkCache.flushLiveTail()
                    tailFlushTick++
                }
            }
        }
    }

    Box(
        modifier = modifier.clipToBounds()
    ) {
        // ─── Layer 1: Pure Native Vector Rendering (Razor-Sharp at Any Zoom Level!) ───
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read warmup/flush ticks so deferred chunks stream in across frames and idle tail strokes bake
            val warmupTick = chunkWarmupTick
            val flushTick = tailFlushTick
            if (strokes.isEmpty()) return@Canvas

            val s = currentScaleProvider().coerceAtLeast(0.05f)
            val px = currentPanXProvider()
            val py = currentPanYProvider()
            val visLeft = -px / s
            val visTop = -py / s
            val visRight = (size.width - px) / s
            val visBottom = (size.height - py) / s
            val nativeCanvas = drawContext.canvas.nativeCanvas

            // At extreme zoom (> 4x), bypass RenderNode chunk cap (2048px) and render pure culled vectors directly.
            // During active audio playback sync, also bypass chunk cache so strokes progressively transition gray -> ink.
            val useAudioSyncDirect = isAudioSyncActive && strokeAudioTimestamps.isNotEmpty()
            val hasStyledStrokes = strokeLineStyles.isNotEmpty()
            if (useAudioSyncDirect) {
                val playPosMs = currentAudioPlaybackPosMsProvider()
                directMatrix.reset()
                directMatrix.postScale(s, s)
                directMatrix.postTranslate(px, py)

                nativeCanvas.withSave {
                    nativeCanvas.clipRect(0f, 0f, size.width, size.height)
                    nativeCanvas.translate(px, py)
                    nativeCanvas.scale(s, s)

                    // Pass A: Unreached & actively-flowing strokes' unrevealed tails (muted gray guide)
                    var hasUnreached = false
                    for (i in 0 until strokes.size) {
                        val st = strokes[i]
                        val ts = strokeAudioTimestamps[st]
                        if (ts != null && ts > playPosMs) {
                            hasUnreached = true
                            break
                        }
                    }
                    if (hasUnreached) {
                        nativeCanvas.saveLayer(null, unreachedGrayPaint)
                        for (i in 0 until strokes.size) {
                            val stroke = strokes[i]
                            if (stroke in hiddenStrokes) continue
                            val ts = strokeAudioTimestamps[stroke] ?: continue
                            if (ts <= playPosMs) continue
                            val bounds = boundsIndex.getStrokeBounds(stroke)
                            if (bounds != null && !boundsIndex.intersects(bounds, visLeft, visTop, visRight, visBottom)) {
                                continue
                            }
                            canvasStrokeRenderer.draw(
                                canvas = nativeCanvas,
                                stroke = stroke,
                                strokeToScreenTransform = directMatrix
                            )
                        }
                        nativeCanvas.restore()
                    }

                    // Pass B: Fully reached strokes (and untimestamped strokes) rendered in crisp full color
                    val reachedStrokes = ArrayList<Stroke>(strokes.size)
                    val flowingStrokes = ArrayList<Pair<Stroke, Float>>()
                    for (i in 0 until strokes.size) {
                        val stroke = strokes[i]
                        if (stroke in hiddenStrokes) continue
                        val ts = strokeAudioTimestamps[stroke]
                        if (ts == null || playPosMs >= ts) {
                            reachedStrokes.add(stroke)
                        } else {
                            val durMs = strokeVisualDurationMs(stroke, audioFlowTmpInput)
                            val startMs = (ts - durMs).coerceAtLeast(0L)
                            if (playPosMs > startMs) {
                                val progress = ((playPosMs - startMs).toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
                                if (progress > 0.01f) {
                                    flowingStrokes.add(stroke to progress)
                                }
                            }
                        }
                    }
                    if (reachedStrokes.isNotEmpty()) {
                        drawCulledStrokesDirect(
                            canvas = nativeCanvas,
                            strokes = reachedStrokes,
                            isDarkPaper = isDarkPaper,
                            darkStrokePaint = darkStrokePaint,
                            renderer = canvasStrokeRenderer,
                            matrix = directMatrix,
                            boundsIndex = boundsIndex,
                            visLeft = visLeft,
                            visTop = visTop,
                            visRight = visRight,
                            visBottom = visBottom,
                            strokeLineStyles = strokeLineStyles
                        )
                    }

                    // Pass C: Actively flowing strokes drawn along their real stroke direction
                    if (flowingStrokes.isNotEmpty()) {
                        for (i in 0 until flowingStrokes.size) {
                            val (stroke, progress) = flowingStrokes[i]
                            if (!isHighlighterStroke(stroke)) continue
                            val bounds = boundsIndex.getStrokeBounds(stroke)
                            if (bounds != null && !boundsIndex.intersects(bounds, visLeft, visTop, visRight, visBottom)) {
                                continue
                            }
                            drawFlowingStrokePrefix(
                                canvas = nativeCanvas,
                                stroke = stroke,
                                progress = progress,
                                isDarkPaper = isDarkPaper,
                                style = strokeLineStyles[stroke],
                                scratch = mainStyledScratch,
                                tipPaint = audioFlowTipPaint
                            )
                        }
                        for (i in 0 until flowingStrokes.size) {
                            val (stroke, progress) = flowingStrokes[i]
                            if (isHighlighterStroke(stroke)) continue
                            val bounds = boundsIndex.getStrokeBounds(stroke)
                            if (bounds != null && !boundsIndex.intersects(bounds, visLeft, visTop, visRight, visBottom)) {
                                continue
                            }
                            drawFlowingStrokePrefix(
                                canvas = nativeCanvas,
                                stroke = stroke,
                                progress = progress,
                                isDarkPaper = isDarkPaper,
                                style = strokeLineStyles[stroke],
                                scratch = mainStyledScratch,
                                tipPaint = audioFlowTipPaint
                            )
                        }
                    }
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && gpuChunkCache != null && nativeCanvas.isHardwareAccelerated && s <= 4f) {
                gpuChunkCache.syncStrokes(strokes, hiddenStrokes, isDarkPaper)
                val desiredLodScale = when {
                    s <= 1.25f -> 1f
                    s <= 2.5f -> 2f
                    s <= 5.0f -> 4f
                    else -> 8f
                }
                val frameStartNs = System.nanoTime()
                var newlyRecordedInFrame = 0
                var pendingMore = false

                nativeCanvas.withSave {
                    nativeCanvas.clipRect(0f, 0f, size.width, size.height)
                    nativeCanvas.translate(px, py)
                    nativeCanvas.scale(s, s)
                    val chunks = gpuChunkCache.chunksList
                    for (i in 0 until chunks.size) {
                        val chunk = chunks[i]
                        if (!chunk.intersects(visLeft, visTop, visRight, visBottom)) continue
                        if (!chunk.isReady(isDarkPaper, desiredLodScale)) {
                            if (newlyRecordedInFrame >= 1 && (System.nanoTime() - frameStartNs) > 4_000_000L) {
                                pendingMore = true
                                continue
                            }
                            chunk.ensureRecorded(
                                isDarkPaper = isDarkPaper,
                                darkStrokePaint = darkStrokePaint,
                                renderer = canvasStrokeRenderer,
                                desiredLodScale = desiredLodScale,
                                strokeLineStyles = strokeLineStyles
                            )
                            newlyRecordedInFrame++
                        }
                        val ox = if (chunk.minX.isFinite()) chunk.minX else 0f
                        val oy = if (chunk.minY.isFinite()) chunk.minY else 0f
                        val invScale = 1f / chunk.recordedScale
                        nativeCanvas.withSave {
                            nativeCanvas.translate(ox, oy)
                            nativeCanvas.scale(invScale, invScale)
                            nativeCanvas.drawRenderNode(chunk.renderNode)
                        }
                    }
                    if (hasPendingChunks != pendingMore) {
                        hasPendingChunks = pendingMore
                    }

                    if (gpuChunkCache.liveTailStrokes.isNotEmpty()) {
                        directMatrix.reset()
                        directMatrix.postScale(s, s)
                        directMatrix.postTranslate(px, py)
                        drawCulledStrokesDirect(
                            canvas = nativeCanvas,
                            strokes = gpuChunkCache.liveTailStrokes,
                            isDarkPaper = isDarkPaper,
                            darkStrokePaint = darkStrokePaint,
                            renderer = canvasStrokeRenderer,
                            matrix = directMatrix,
                            boundsIndex = boundsIndex,
                            visLeft = visLeft,
                            visTop = visTop,
                            visRight = visRight,
                            visBottom = visBottom,
                            strokeLineStyles = strokeLineStyles
                        )
                    }

                    if (movingStrokes.isNotEmpty() && movingStrokesCache != null) {
                        movingStrokesCache.ensureRecorded(
                            strokes = movingStrokes,
                            isDarkPaper = isDarkPaper,
                            darkStrokePaint = darkStrokePaint,
                            renderer = canvasStrokeRenderer,
                            desiredLodScale = desiredLodScale
                        )
                        val mOff = currentMovingOffsetProvider()
                        val mScale = currentMovingScaleProvider()
                        val mPivot = currentMovingPivotProvider()
                        val mRotDeg = currentMovingRotationDegProvider()
                        val invScale = 1f / movingStrokesCache.recordedScale
                        nativeCanvas.withSave {
                            if (mRotDeg != 0f) {
                                nativeCanvas.rotate(mRotDeg, mPivot.x, mPivot.y)
                            }
                            if (mScale != 1f) {
                                nativeCanvas.scale(mScale, mScale, mPivot.x, mPivot.y)
                            }
                            nativeCanvas.translate(
                                movingStrokesCache.minX + mOff.x,
                                movingStrokesCache.minY + mOff.y
                            )
                            nativeCanvas.scale(invScale, invScale)
                            nativeCanvas.drawRenderNode(movingStrokesCache.renderNode)
                        }
                    }
                }
            } else {
                directMatrix.reset()
                directMatrix.postScale(s, s)
                directMatrix.postTranslate(px, py)

                nativeCanvas.withSave {
                    nativeCanvas.clipRect(0f, 0f, size.width, size.height)
                    nativeCanvas.translate(px, py)
                    nativeCanvas.scale(s, s)
                    drawCulledStrokesDirect(
                        canvas = nativeCanvas,
                        strokes = strokes,
                        isDarkPaper = isDarkPaper,
                        darkStrokePaint = darkStrokePaint,
                        renderer = canvasStrokeRenderer,
                        matrix = directMatrix,
                        boundsIndex = boundsIndex,
                        visLeft = visLeft,
                        visTop = visTop,
                        visRight = visRight,
                        visBottom = visBottom,
                        strokeLineStyles = strokeLineStyles
                    )
                }
            }
        }

        // ─── Layer 2: Active inking / eraser (Stylus or Hand Touch depending on setting) ───
        var eraserPointerPos by remember { mutableStateOf<Offset?>(null) }

        if (isDrawingEnabled) {
            if (isEraserMode) {
                // Eraser: convert pointer screen position to world space, then erase
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .pointerInput(isFingerDrawingEnabled) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val isAllowed = down.type == PointerType.Stylus ||
                                    down.type == PointerType.Eraser ||
                                    (isFingerDrawingEnabled && down.type == PointerType.Touch)
                                if (isAllowed) {
                                    eraserPointerPos = down.position
                                    currentOnEraseStart()
                                    val s0 = currentScaleProvider().coerceAtLeast(0.05f)
                                    val worldX = (down.position.x - currentPanXProvider()) / s0
                                    val worldY = (down.position.y - currentPanYProvider()) / s0
                                    currentOnErase(worldX, worldY)
                                    drag(down.id) { change ->
                                        val isChangeAllowed = change.type == PointerType.Stylus ||
                                            change.type == PointerType.Eraser ||
                                            (isFingerDrawingEnabled && change.type == PointerType.Touch)
                                        if (isChangeAllowed) {
                                            change.consume()
                                            eraserPointerPos = change.position
                                            val curS = currentScaleProvider().coerceAtLeast(0.05f)
                                            val curWorldX = (change.position.x - currentPanXProvider()) / curS
                                            val curWorldY = (change.position.y - currentPanYProvider()) / curS
                                            currentOnErase(curWorldX, curWorldY)
                                        }
                                    }
                                    eraserPointerPos = null
                                    currentOnEraseEnd()
                                }
                            }
                        }
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val firstEvent = awaitPointerEvent(pass = PointerEventPass.Initial)
                                val down = firstEvent.changes.firstOrNull { it.changedToDownIgnoreConsumed() }
                                    ?: return@awaitEachGesture
                                val isQuickErase = down.type == PointerType.Eraser ||
                                    (down.type == PointerType.Stylus && firstEvent.buttons.isSecondaryPressed)
                                if (!isQuickErase) return@awaitEachGesture

                                down.consume()
                                eraserPointerPos = down.position
                                currentOnEraseStart()
                                val s0 = currentScaleProvider().coerceAtLeast(0.05f)
                                currentOnErase(
                                    (down.position.x - currentPanXProvider()) / s0,
                                    (down.position.y - currentPanYProvider()) / s0
                                )

                                while (true) {
                                    val ev = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!ch.pressed) {
                                        ch.consume()
                                        break
                                    }
                                    ch.consume()
                                    eraserPointerPos = ch.position
                                    val curS = currentScaleProvider().coerceAtLeast(0.05f)
                                    currentOnErase(
                                        (ch.position.x - currentPanXProvider()) / curS,
                                        (ch.position.y - currentPanYProvider()) / curS
                                    )
                                }
                                eraserPointerPos = null
                                currentOnEraseEnd()
                            }
                        }
                ) {
                    ActiveInkingOverlay(
                        currentBrush = currentBrush,
                        onGetNextBrush = onGetNextBrush,
                        onStrokesFinished = onStrokesFinished,
                        isDarkPaper = isDarkPaper,
                        isFingerDrawingEnabled = isFingerDrawingEnabled,
                        transformGeneration = transformGeneration,
                        scaleProvider = scaleProvider,
                        panXProvider = panXProvider,
                        panYProvider = panYProvider
                    )
                }
            }
        }

        // ─── Layer 3: Eraser Area Indicator (Lingkaran Radius Penghapus) ───
        // State read happens inside Canvas draw scope so dragging the eraser never recomposes DrawingSurface
        if (isEraserMode || eraserPointerPos != null) {
            Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
                val pos = eraserPointerPos ?: return@Canvas
                val r = eraserRadiusPx

                // Soft translucent red/pink fill
                drawCircle(
                    color = Color(0x28EF4444),
                    radius = r,
                    center = pos
                )

                // High contrast boundary ring
                drawCircle(
                    color = if (isDarkPaper) Color(0xE6FFFFFF) else Color(0xD9000000),
                    radius = r,
                    center = pos,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f * density)
                )

                // Center reticle dot
                drawCircle(
                    color = if (isDarkPaper) Color.White else Color.Black,
                    radius = 2f * density,
                    center = pos
                )
            }
        }
    }
}

@Composable
private fun ActiveInkingOverlay(
    currentBrush: Brush,
    onGetNextBrush: () -> Brush,
    onStrokesFinished: (List<Stroke>) -> Unit,
    isDarkPaper: Boolean,
    isFingerDrawingEnabled: Boolean,
    transformGeneration: Int,
    scaleProvider: () -> Float,
    panXProvider: () -> Float,
    panYProvider: () -> Float
) {
    val currentScaleProvider by rememberUpdatedState(scaleProvider)
    val currentPanXProvider by rememberUpdatedState(panXProvider)
    val currentPanYProvider by rememberUpdatedState(panYProvider)

    val identityComposeMatrix = remember { androidx.compose.ui.graphics.Matrix() }
    var pointerEventToWorldMatrix by remember {
        mutableStateOf(
            computeInverseTransformMatrix(currentScaleProvider(), currentPanXProvider(), currentPanYProvider())
        )
    }

    // Debounce 120ms so InProgressStrokes NEVER updates/recomposes mid-pan on 60Hz or 90Hz displays!
    LaunchedEffect(Unit) {
        var first = true
        snapshotFlow {
            Triple(currentScaleProvider(), currentPanXProvider(), currentPanYProvider())
        }.collectLatest { (s, px, py) ->
            if (!first) delay(120L)
            first = false
            pointerEventToWorldMatrix = computeInverseTransformMatrix(s, px, py)
        }
    }

    val effectiveCurrentBrush = remember(currentBrush, isDarkPaper) {
        if (isDarkPaper && isDarkInkColor(currentBrush.colorIntArgb)) {
            Brush.createWithColorIntArgb(
                family = currentBrush.family,
                colorIntArgb = 0xFFF8FAFC.toInt(),
                size = currentBrush.size,
                epsilon = currentBrush.epsilon
            )
        } else {
            currentBrush
        }
    }
    val effectiveGetNextBrush = remember(onGetNextBrush, isDarkPaper) {
        {
            val b = onGetNextBrush()
            if (isDarkPaper && isDarkInkColor(b.colorIntArgb)) {
                Brush.createWithColorIntArgb(
                    family = b.family,
                    colorIntArgb = 0xFFF8FAFC.toInt(),
                    size = b.size,
                    epsilon = b.epsilon
                )
            } else {
                b
            }
        }
    }

    val isInMultiWindowMode = LocalIsInMultiWindowMode.current
    val currentOriginalBrush by rememberUpdatedState(currentBrush)
    val currentIsDarkPaper by rememberUpdatedState(isDarkPaper)
    val currentOnStrokesFinished by rememberUpdatedState(onStrokesFinished)

    val normalizeAndDispatchFinishedStrokes = remember {
        { finishedStrokes: List<Stroke> ->
            val origBrush = currentOriginalBrush
            val normalizedStrokes = if (currentIsDarkPaper && isDarkInkColor(origBrush.colorIntArgb)) {
                finishedStrokes.map { stroke ->
                    // Store stroke with true logical brush (e.g. black)
                    // so that PDF export and light paper toggling remain perfectly preserved!
                    if (stroke.brush.colorIntArgb == 0xFFF8FAFC.toInt()) {
                        Stroke(origBrush, stroke.inputs)
                    } else {
                        stroke
                    }
                }
            } else {
                finishedStrokes
            }
            currentOnStrokesFinished(normalizedStrokes)
        }
    }

    key(isInMultiWindowMode) {
        DirectInProgressStrokesView(
            useHighLatency = isInMultiWindowMode,
            onGetNextBrush = effectiveGetNextBrush,
            isFingerDrawingEnabled = isFingerDrawingEnabled,
            transformGeneration = transformGeneration,
            scaleProvider = scaleProvider,
            panXProvider = panXProvider,
            panYProvider = panYProvider,
            onStrokesFinished = normalizeAndDispatchFinishedStrokes
        )
    }
}

/**
 * Direct `InProgressStrokesView` wrapper used for both fullscreen (front-buffered low-latency)
 * and OS split-screen (`useHighLatencyRenderHelper = true`).
 *
 * Bypassing Compose `InProgressStrokes` avoids `obtainLocalMotionEvent` discarding
 * `MotionEvent` historical stylus samples whenever a frame takes >11ms, keeping rapid
 * tight loops (like fast 'a's) 100% intact.
 */
@Composable
private fun DirectInProgressStrokesView(
    useHighLatency: Boolean,
    onGetNextBrush: () -> Brush,
    isFingerDrawingEnabled: Boolean,
    transformGeneration: Int,
    scaleProvider: () -> Float,
    panXProvider: () -> Float,
    panYProvider: () -> Float,
    onStrokesFinished: (List<Stroke>) -> Unit
) {
    val currentGetNextBrush by rememberUpdatedState(onGetNextBrush)
    val currentIsFingerDrawing by rememberUpdatedState(isFingerDrawingEnabled)
    val currentScaleProvider by rememberUpdatedState(scaleProvider)
    val currentPanXProvider by rememberUpdatedState(panXProvider)
    val currentPanYProvider by rememberUpdatedState(panYProvider)
    val currentOnStrokesFinished by rememberUpdatedState(onStrokesFinished)

    var viewRef by remember { mutableStateOf<InProgressStrokesView?>(null) }

    LaunchedEffect(transformGeneration) {
        viewRef?.cancelUnfinishedStrokes()
    }

    AndroidView(
        modifier = Modifier.fillMaxSize().clipToBounds(),
        factory = { context ->
            val view = InProgressStrokesView(context).apply {
                @Suppress("DEPRECATION", "RestrictedApi")
                useHighLatencyRenderHelper = useHighLatency
                if (Build.VERSION.SDK_INT >= 35) {
                    requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
                }
                eagerInit()
            }
            val predictor = MotionEventPredictor.newInstance(view)
            val activeStrokes = mutableMapOf<Int, InProgressStrokeId>()
            val identityMatrix = Matrix()

            val finishedListener = object : InProgressStrokesFinishedListener {
                override fun onStrokesFinished(strokes: Map<InProgressStrokeId, Stroke>) {
                    if (strokes.isNotEmpty()) {
                        currentOnStrokesFinished(strokes.values.toList())
                        view.removeFinishedStrokes(strokes.keys)
                    }
                }
            }
            view.addFinishedStrokesListener(finishedListener)

            fun isAllowedTool(toolType: Int, buttonState: Int): Boolean {
                if (toolType == MotionEvent.TOOL_TYPE_ERASER) return false
                if (toolType == MotionEvent.TOOL_TYPE_STYLUS) {
                    val secondaryMask = MotionEvent.BUTTON_SECONDARY or MotionEvent.BUTTON_STYLUS_PRIMARY
                    return (buttonState and secondaryMask) == 0
                }
                return currentIsFingerDrawing && toolType == MotionEvent.TOOL_TYPE_FINGER
            }

            view.setOnTouchListener { v, event ->
                val actionMasked = event.actionMasked
                val actionIndex = event.actionIndex

                when (actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                        val toolType = event.getToolType(actionIndex)
                        if (!isAllowedTool(toolType, event.buttonState)) {
                            return@setOnTouchListener false
                        }
                        if (!useHighLatency && actionMasked == MotionEvent.ACTION_DOWN) {
                            v.requestUnbufferedDispatch(event)
                        }
                        predictor.record(event)
                        val pointerId = event.getPointerId(actionIndex)
                        val worldMatrix = computeInverseAndroidMatrix(
                            currentScaleProvider(),
                            currentPanXProvider(),
                            currentPanYProvider()
                        )
                        val strokeId = view.startStroke(
                            event = event,
                            pointerId = pointerId,
                            brush = currentGetNextBrush(),
                            motionEventToWorldTransform = worldMatrix,
                            strokeToWorldTransform = identityMatrix
                        )
                        activeStrokes[pointerId] = strokeId
                        true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        if (activeStrokes.isEmpty()) return@setOnTouchListener false
                        predictor.record(event)
                        val predicted = predictor.predict()
                        try {
                            for (i in 0 until event.pointerCount) {
                                val pointerId = event.getPointerId(i)
                                val strokeId = activeStrokes[pointerId] ?: continue
                                view.addToStroke(event, pointerId, strokeId, predicted)
                            }
                        } finally {
                            predicted?.recycle()
                        }
                        true
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                        val pointerId = event.getPointerId(actionIndex)
                        val strokeId = activeStrokes.remove(pointerId) ?: return@setOnTouchListener false
                        predictor.record(event)
                        view.finishStroke(event, pointerId, strokeId)
                        true
                    }

                    MotionEvent.ACTION_CANCEL -> {
                        if (activeStrokes.isNotEmpty()) {
                            activeStrokes.clear()
                            view.cancelUnfinishedStrokes()
                            true
                        } else {
                            false
                        }
                    }

                    else -> false
                }
            }

            viewRef = view
            view
        },
        onRelease = { view ->
            view.cancelUnfinishedStrokes()
            view.clearFinishedStrokesListeners()
            if (viewRef === view) {
                viewRef = null
            }
        }
    )
}

private fun computeInverseAndroidMatrix(
    scale: Float,
    panX: Float,
    panY: Float
): Matrix {
    val s = scale.coerceAtLeast(0.05f)
    val renderMatrix = Matrix().apply {
        postScale(s, s)
        postTranslate(panX, panY)
    }
    return Matrix().also { inv ->
        renderMatrix.invert(inv)
    }
}

private fun computeInverseTransformMatrix(
    scale: Float,
    panX: Float,
    panY: Float
): androidx.compose.ui.graphics.Matrix {
    val inv = computeInverseAndroidMatrix(scale, panX, panY)
    return androidx.compose.ui.graphics.Matrix().apply {
        setFrom(inv)
    }
}
