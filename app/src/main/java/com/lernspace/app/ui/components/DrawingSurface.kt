package com.lernspace.app.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RenderNode
import android.os.Build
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
import androidx.core.graphics.withSave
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
import com.lernspace.app.ui.workspace.model.PenBrushType
import com.lernspace.app.ui.workspace.model.PenStrokeStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.util.WeakHashMap
import kotlin.math.ceil
import kotlin.math.floor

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
    tipFlatness: Float
): BrushFamily {
    val sharp = tipSharpness.coerceIn(0f, 1f)
    val press = pressureSensitivity.coerceIn(0f, 1f)
    val flat = tipFlatness.coerceIn(0f, 1f)

    return when (brushType) {
        PenBrushType.MARKER -> StockBrushes.marker()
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
                            responseTimeMillis = 15L,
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
                            responseTimeMillis = 20L,
                        )
                    )
                }
            }
            BrushFamily(
                tip = BrushTip(behaviors = behaviors),
                inputModel = BrushFamily.SlidingWindowModel(),
            )
        }
    }
}

private val styledPathTmpInput = StrokeInput()
private val styledPathReusable = android.graphics.Path()
private val styledPaintReusable = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
}

private fun drawStyledOrInkStroke(
    canvas: android.graphics.Canvas,
    stroke: Stroke,
    style: PenStrokeStyle?,
    renderer: CanvasStrokeRenderer,
    matrix: Matrix
) {
    if (style == null || style == PenStrokeStyle.SOLID || stroke.inputs.size < 2) {
        renderer.draw(canvas = canvas, stroke = stroke, strokeToScreenTransform = matrix)
        return
    }
    val inputs = stroke.inputs
    val count = inputs.size
    styledPathReusable.reset()
    inputs.populate(0, styledPathTmpInput)
    styledPathReusable.moveTo(styledPathTmpInput.x, styledPathTmpInput.y)
    for (i in 1 until count) {
        inputs.populate(i, styledPathTmpInput)
        styledPathReusable.lineTo(styledPathTmpInput.x, styledPathTmpInput.y)
    }
    val w = stroke.brush.size.coerceAtLeast(1f)
    styledPaintReusable.color = stroke.brush.colorIntArgb
    styledPaintReusable.strokeWidth = w
    styledPaintReusable.pathEffect = when (style) {
        PenStrokeStyle.DASHED -> android.graphics.DashPathEffect(floatArrayOf(w * 3.0f, w * 2.2f), 0f)
        PenStrokeStyle.DOTTED -> android.graphics.DashPathEffect(floatArrayOf(0.1f, w * 2.2f), 0f)
        PenStrokeStyle.SOLID -> null
    }
    canvas.drawPath(styledPathReusable, styledPaintReusable)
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
    localMatrix: Matrix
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
            if (!isHighlighterStroke(strokes[i])) {
                renderer.draw(
                    canvas = rc,
                    stroke = strokes[i],
                    strokeToScreenTransform = localMatrix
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
                    if (!isHighlighterStroke(strokes[j])) {
                        renderer.draw(
                            canvas = rc,
                            stroke = strokes[j],
                            strokeToScreenTransform = localMatrix
                        )
                    }
                }
                rc.restore()
            } else {
                for (j in batchStart until i) {
                    if (!isHighlighterStroke(strokes[j])) {
                        renderer.draw(
                            canvas = rc,
                            stroke = strokes[j],
                            strokeToScreenTransform = localMatrix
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

    fun isReady(isDarkPaper: Boolean, desiredLodScale: Float): Boolean {
        val baseW = if (maxX > minX) (maxX - minX) else 512f
        val baseH = if (maxY > minY) (maxY - minY) else 512f
        val maxDim = maxOf(baseW, baseH).coerceAtLeast(1f)
        val maxSafeScale = (2048f / maxDim).coerceAtLeast(1f)
        val targetScale = desiredLodScale.coerceAtMost(maxSafeScale)
        return recorded && recordedDarkPaper == isDarkPaper && recordedScale == targetScale && renderNode.hasDisplayList()
    }

    fun ensureRecorded(
        isDarkPaper: Boolean,
        darkStrokePaint: Paint,
        renderer: CanvasStrokeRenderer,
        desiredLodScale: Float
    ) {
        val baseW = if (maxX > minX) (maxX - minX) else 512f
        val baseH = if (maxY > minY) (maxY - minY) else 512f
        val maxDim = maxOf(baseW, baseH).coerceAtLeast(1f)
        val maxSafeScale = (2048f / maxDim).coerceAtLeast(1f)
        val targetScale = desiredLodScale.coerceAtMost(maxSafeScale)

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
                localMatrix = localMatrix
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
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private class GpuChunkCache(
    private val boundsIndex: StrokeBoundsIndex
) {
    val cachedStrokeRefs = ArrayList<Stroke>()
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
        cachedStrokeRefs.clear()
        lastHiddenStrokes = emptySet()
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
                addStrokeToChunk(s)
                cachedStrokeRefs.add(s)
            }
        } else {
            // Smart per-chunk diff: only chunks whose strokes changed (e.g. under eraser or lasso drag) re-record!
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

    LaunchedEffect(hasPendingChunks, chunkWarmupTick) {
        if (hasPendingChunks) {
            withFrameNanos { }
            chunkWarmupTick++
        }
    }

    Box(
        modifier = modifier.clipToBounds()
    ) {
        // ─── Layer 1: Pure Native Vector Rendering (Razor-Sharp at Any Zoom Level!) ───
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read warmup tick so deferred chunks progressively stream in across frames without freezing UI
            val warmupTick = chunkWarmupTick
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

                    // Pass A: Unreached timestamped strokes (rendered in muted gray)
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

                    // Pass B: Reached strokes (and untimestamped strokes) rendered in full original color
                    val reachedStrokes = ArrayList<Stroke>(strokes.size)
                    for (i in 0 until strokes.size) {
                        val stroke = strokes[i]
                        if (stroke in hiddenStrokes) continue
                        val ts = strokeAudioTimestamps[stroke]
                        if (ts == null || ts <= playPosMs) {
                            reachedStrokes.add(stroke)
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
                }
            } else if (!hasStyledStrokes && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && gpuChunkCache != null && nativeCanvas.isHardwareAccelerated && s <= 4f) {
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
                                desiredLodScale = desiredLodScale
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .then(
                Modifier.pointerInput(isFingerDrawingEnabled) {
                    awaitEachGesture {
                        val down = awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                        if (down.type == PointerType.Touch && !isFingerDrawingEnabled) {
                            down.consume()
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                event.changes.forEach { if (it.type == PointerType.Touch) it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                        } else if (down.type == PointerType.Stylus || down.type == PointerType.Eraser ||
                            (isFingerDrawingEnabled && down.type == PointerType.Touch)
                        ) {
                            // Immediately sync transform if user switches from pan to stroke within <120ms
                            val latest = computeInverseTransformMatrix(
                                currentScaleProvider(),
                                currentPanXProvider(),
                                currentPanYProvider()
                            )
                            if (latest != pointerEventToWorldMatrix) {
                                pointerEventToWorldMatrix = latest
                            }
                        }
                    }
                }
            )
    ) {
        key(effectiveCurrentBrush, transformGeneration) {
            InProgressStrokes(
                defaultBrush = effectiveCurrentBrush,
                nextBrush = effectiveGetNextBrush,
                pointerEventToWorldTransform = pointerEventToWorldMatrix,
                strokeToWorldTransform = identityComposeMatrix,
                onStrokesFinished = { finishedStrokes ->
                    val normalizedStrokes = if (isDarkPaper && isDarkInkColor(currentBrush.colorIntArgb)) {
                        finishedStrokes.map { stroke ->
                            // Store stroke with true logical brush (e.g. black)
                            // so that PDF export and light paper toggling remain perfectly preserved!
                            if (stroke.brush.colorIntArgb == 0xFFF8FAFC.toInt()) {
                                Stroke(currentBrush, stroke.inputs)
                            } else {
                                stroke
                            }
                        }
                    } else {
                        finishedStrokes
                    }
                    onStrokesFinished(normalizedStrokes)
                }
            )
        }
    }
}

private fun computeInverseTransformMatrix(
    scale: Float,
    panX: Float,
    panY: Float
): androidx.compose.ui.graphics.Matrix {
    val s = scale.coerceAtLeast(0.05f)
    val renderMatrix = Matrix().apply {
        postScale(s, s)
        postTranslate(panX, panY)
    }
    val inv = Matrix()
    renderMatrix.invert(inv)
    return androidx.compose.ui.graphics.Matrix().apply {
        setFrom(inv)
    }
}
