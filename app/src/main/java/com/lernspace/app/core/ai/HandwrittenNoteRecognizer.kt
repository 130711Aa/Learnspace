package com.lernspace.app.core.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.util.Log
import android.util.LruCache
import androidx.ink.brush.StockBrushes
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.Ink
import com.lernspace.app.ui.workspace.model.NotePageData
import com.lernspace.app.ui.workspace.model.NoteUiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class HandwritingRecognitionResult(
    val text: String,
    val sourceLabel: String,
    val modelDownloading: Boolean = false
)

data class WordBox(
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
    val inkWeight: Float = 1f
)

data class SearchableTextSegment(
    val text: String,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
    val wordBoxes: List<WordBox> = emptyList()
)

data class PageSearchIndex(
    val fullText: String,
    val segments: List<SearchableTextSegment>
)

private data class BitmapWithWorldBounds(
    val bitmap: Bitmap,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float
)

/**
 * Pure AI-Powered Handwriting Recognizer for Learnspace.
 * Uses Gemini Multimodal Vision AI to accurately transcribe handwritten notes, formulas, and diagrams.
 */
object HandwrittenNoteRecognizer {

    private val visionTextCache = LruCache<String, String>(24)
    private val pageSearchIndexCache = LruCache<String, PageSearchIndex>(128)

    /**
     * Computes a content-sensitive signature for ink strokes (counts + quantized endpoints)
     * so moved or edited strokes with identical point counts invalidate cached OCR.
     */
    fun computeInkSignature(strokes: List<Stroke>): String {
        var sig = strokes.size * 31L
        val temp = StrokeInput()
        for (s in strokes) {
            val n = s.inputs.size
            sig = sig * 31L + n
            if (n > 0) {
                s.inputs.populate(0, temp)
                sig = sig * 31L + (temp.x * 2f).roundToInt()
                sig = sig * 31L + (temp.y * 2f).roundToInt()
                if (n > 1) {
                    s.inputs.populate(n - 1, temp)
                    sig = sig * 31L + (temp.x * 2f).roundToInt()
                    sig = sig * 31L + (temp.y * 2f).roundToInt()
                }
            }
        }
        return "${strokes.size}_${sig.toULong().toString(16)}"
    }

    /**
     * Computes a signature across all pages (using [activeStrokes] for [activePageIndex])
     * to trigger re-indexing when any stroke is added, removed, or transformed.
     */
    fun computePagesSignature(
        pages: List<NotePageData>,
        activePageIndex: Int,
        activeStrokes: List<Stroke>
    ): String {
        return pages.mapIndexed { idx, page ->
            val src = if (idx == activePageIndex) activeStrokes else page.strokes
            val ink = src.filter { it.brush.family != StockBrushes.highlighter() && it.inputs.size > 0 }
            "${page.id}:${computeInkSignature(ink)}"
        }.joinToString("|")
    }

    private fun serializePageSearchIndex(index: PageSearchIndex): String {
        val arr = JSONArray()
        for (seg in index.segments) {
            arr.put(
                JSONObject().apply {
                    put("t", seg.text)
                    put("x1", seg.minX.toDouble())
                    put("y1", seg.minY.toDouble())
                    put("x2", seg.maxX.toDouble())
                    put("y2", seg.maxY.toDouble())
                    if (seg.wordBoxes.isNotEmpty()) {
                        val wbArr = JSONArray()
                        for (wb in seg.wordBoxes) {
                            wbArr.put(
                                JSONArray().apply {
                                    put(wb.minX.toDouble())
                                    put(wb.minY.toDouble())
                                    put(wb.maxX.toDouble())
                                    put(wb.maxY.toDouble())
                                    put(wb.inkWeight.toDouble())
                                }
                            )
                        }
                        put("wb", wbArr)
                    }
                }
            )
        }
        return JSONObject().apply {
            put("full", index.fullText)
            put("segs", arr)
        }.toString()
    }

    private fun deserializePageSearchIndex(raw: String): PageSearchIndex? {
        return try {
            val obj = JSONObject(raw)
            val full = obj.optString("full", "")
            val arr = obj.optJSONArray("segs") ?: JSONArray()
            val segs = ArrayList<SearchableTextSegment>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val text = item.optString("t", "")
                if (text.isNotBlank()) {
                    val wbJson = item.optJSONArray("wb")
                    val wordBoxes = if (wbJson != null && wbJson.length() > 0) {
                        ArrayList<WordBox>(wbJson.length()).apply {
                            for (j in 0 until wbJson.length()) {
                                val entry = wbJson.optJSONArray(j) ?: continue
                                if (entry.length() >= 4) {
                                    add(
                                        WordBox(
                                            minX = entry.optDouble(0, 0.0).toFloat(),
                                            minY = entry.optDouble(1, 0.0).toFloat(),
                                            maxX = entry.optDouble(2, 0.0).toFloat(),
                                            maxY = entry.optDouble(3, 0.0).toFloat(),
                                            inkWeight = entry.optDouble(4, 1.0).toFloat().coerceAtLeast(1f)
                                        )
                                    )
                                }
                            }
                        }
                    } else emptyList()
                    segs.add(
                        SearchableTextSegment(
                            text = text,
                            minX = item.optDouble("x1", 0.0).toFloat(),
                            minY = item.optDouble("y1", 0.0).toFloat(),
                            maxX = item.optDouble("x2", 0.0).toFloat(),
                            maxY = item.optDouble("y2", 0.0).toFloat(),
                            wordBoxes = wordBoxes
                        )
                    )
                }
            }
            PageSearchIndex(full, segs)
        } catch (_: Exception) {
            null
        }
    }

    private fun cacheFileFor(context: Context, cacheKey: String): File {
        val dir = File(context.cacheDir, "handwriting_search_cache")
        if (!dir.exists()) dir.mkdirs()
        val safeName = cacheKey.hashCode().toUInt().toString(16) + "_" + cacheKey.length
        return File(dir, "$safeName.json")
    }

    private fun loadDiskCache(context: Context?, cacheKey: String): PageSearchIndex? {
        if (context == null) return null
        return try {
            val f = cacheFileFor(context, cacheKey)
            if (f.exists()) deserializePageSearchIndex(f.readText()) else null
        } catch (_: Exception) {
            null
        }
    }

    private fun saveDiskCache(context: Context?, cacheKey: String, index: PageSearchIndex) {
        if (context == null) return
        try {
            cacheFileFor(context, cacheKey).writeText(serializePageSearchIndex(index))
            val parts = cacheKey.split("#")
            if (parts.size >= 4 && index.fullText.isNotBlank()) {
                com.lernspace.app.core.ai.agent.NotePageOcrCache.savePageOcr(
                    context = context,
                    noteId = parts[0],
                    pageId = parts[1],
                    inkSignature = parts[3],
                    text = index.fullText
                )
            }
        } catch (_: Exception) {}
    }

    private data class TextToken(val start: Int, val end: Int)

    private fun tokenizeWithOffsets(text: String): List<TextToken> {
        val tokens = mutableListOf<TextToken>()
        var i = 0
        while (i < text.length) {
            while (i < text.length && text[i].isWhitespace()) i++
            if (i >= text.length) break
            val start = i
            while (i < text.length && !text[i].isWhitespace()) i++
            tokens.add(TextToken(start, i))
        }
        return tokens
    }

    /**
     * Finds world-space bounding boxes for all occurrences of [query] in a page's [PageSearchIndex].
     * Maps matched query spans to exact sub-word [WordBox]es when token counts align, falling back
     * to an ink-weighted span across [WordBox]es (or segment bounds if unavailable).
     */
    fun findMatchingWorldBoxes(index: PageSearchIndex, query: String): List<SearchableTextSegment> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        val matches = mutableListOf<SearchableTextSegment>()
        val padX = 8f
        val padY = 6f

        for (seg in index.segments) {
            val text = seg.text
            if (text.isBlank()) continue
            val wordBoxes = seg.wordBoxes
            val tokens = if (wordBoxes.isNotEmpty()) tokenizeWithOffsets(text) else emptyList()

            var charCum: FloatArray? = null
            var totalBoxWidth = 1f
            if (wordBoxes.isNotEmpty() && wordBoxes.size != tokens.size) {
                charCum = FloatArray(text.length + 1).also { arr ->
                    for (i in text.indices) {
                        val ch = text[i]
                        val w = when {
                            ch.isWhitespace() -> 0.2f
                            ch in ".,:;!'|\"`()" -> 0.45f
                            else -> 1.0f
                        }
                        arr[i + 1] = arr[i] + w
                    }
                }
                totalBoxWidth = wordBoxes.sumOf { (it.maxX - it.minX).coerceAtLeast(4f).toDouble() }
                    .toFloat()
                    .coerceAtLeast(1f)
            }

            var startSearch = 0
            while (startSearch < text.length) {
                val found = text.indexOf(q, startIndex = startSearch, ignoreCase = true)
                if (found < 0) break
                val matchEnd = (found + q.length).coerceAtMost(text.length)

                var matchMinX = seg.minX
                var matchMinY = seg.minY
                var matchMaxX = seg.maxX
                var matchMaxY = seg.maxY

                if (wordBoxes.isNotEmpty() && wordBoxes.size == tokens.size) {
                    var firstTokIdx = -1
                    var lastTokIdx = -1
                    for (tIdx in tokens.indices) {
                        val tok = tokens[tIdx]
                        if (tok.end > found && tok.start < matchEnd) {
                            if (firstTokIdx < 0) firstTokIdx = tIdx
                            lastTokIdx = tIdx
                        }
                    }
                    if (firstTokIdx >= 0 && lastTokIdx >= firstTokIdx) {
                        val firstTok = tokens[firstTokIdx]
                        val lastTok = tokens[lastTokIdx]
                        val startWb = wordBoxes[firstTokIdx]
                        val endWb = wordBoxes[lastTokIdx]

                        val firstTokLen = (firstTok.end - firstTok.start).coerceAtLeast(1)
                        val startSub = (found - firstTok.start).coerceIn(0, firstTokLen)
                        val startRatio = startSub.toFloat() / firstTokLen
                        matchMinX = startWb.minX + (startWb.maxX - startWb.minX).coerceAtLeast(1f) * startRatio

                        val lastTokLen = (lastTok.end - lastTok.start).coerceAtLeast(1)
                        val endSub = (matchEnd - lastTok.start).coerceIn(0, lastTokLen)
                        val endRatio = endSub.toFloat() / lastTokLen
                        matchMaxX = endWb.minX + (endWb.maxX - endWb.minX).coerceAtLeast(1f) * endRatio

                        var yMin = Float.POSITIVE_INFINITY
                        var yMax = Float.NEGATIVE_INFINITY
                        for (tIdx in firstTokIdx..lastTokIdx) {
                            val wb = wordBoxes[tIdx]
                            if (wb.minY < yMin) yMin = wb.minY
                            if (wb.maxY > yMax) yMax = wb.maxY
                        }
                        if (yMin.isFinite() && yMax.isFinite()) {
                            matchMinY = yMin
                            matchMaxY = yMax
                        }
                    }
                } else if (wordBoxes.isNotEmpty() && charCum != null) {
                    val totalTextW = charCum[text.length].coerceAtLeast(1f)
                    val startFrac = (charCum[found] / totalTextW).coerceIn(0f, 1f)
                    val endFrac = (charCum[matchEnd] / totalTextW).coerceIn(startFrac, 1f)

                    var cumW = 0f
                    var foundStart = false
                    var foundEnd = false
                    matchMinX = wordBoxes.first().minX
                    matchMaxX = wordBoxes.last().maxX

                    for (wb in wordBoxes) {
                        val wbWidth = (wb.maxX - wb.minX).coerceAtLeast(4f)
                        val wbStartFrac = cumW / totalBoxWidth
                        val wbEndFrac = (cumW + wbWidth) / totalBoxWidth
                        val wbSpanFrac = (wbEndFrac - wbStartFrac).coerceAtLeast(1e-5f)

                        if (!foundStart && startFrac <= wbEndFrac + 1e-5f) {
                            val local = ((startFrac - wbStartFrac) / wbSpanFrac).coerceIn(0f, 1f)
                            matchMinX = wb.minX + wbWidth * local
                            foundStart = true
                        }
                        if (!foundEnd && endFrac <= wbEndFrac + 1e-5f) {
                            val local = ((endFrac - wbStartFrac) / wbSpanFrac).coerceIn(0f, 1f)
                            matchMaxX = wb.minX + wbWidth * local
                            foundEnd = true
                        }
                        cumW += wbWidth
                    }
                    if (matchMaxX < matchMinX + 4f) {
                        matchMaxX = matchMinX + 4f
                    }

                    var yMin = Float.POSITIVE_INFINITY
                    var yMax = Float.NEGATIVE_INFINITY
                    for (wb in wordBoxes) {
                        if (wb.maxX >= matchMinX && wb.minX <= matchMaxX) {
                            if (wb.minY < yMin) yMin = wb.minY
                            if (wb.maxY > yMax) yMax = wb.maxY
                        }
                    }
                    if (yMin.isFinite() && yMax.isFinite()) {
                        matchMinY = yMin
                        matchMaxY = yMax
                    }
                } else {
                    val len = text.length.coerceAtLeast(1)
                    val startRatio = (found.toFloat() / len).coerceIn(0f, 1f)
                    val endRatio = (matchEnd.toFloat() / len).coerceIn(startRatio, 1f)
                    val segW = (seg.maxX - seg.minX).coerceAtLeast(1f)
                    matchMinX = seg.minX + segW * startRatio
                    matchMaxX = seg.minX + segW * endRatio
                }

                if (matchMaxX < matchMinX + 4f) {
                    matchMaxX = matchMinX + 4f
                }

                matches.add(
                    SearchableTextSegment(
                        text = text.substring(found, matchEnd),
                        minX = matchMinX - padX,
                        minY = matchMinY - padY,
                        maxX = matchMaxX + padX,
                        maxY = matchMaxY + padY
                    )
                )
                startSearch = found + q.length.coerceAtLeast(1)
            }
        }
        return matches
    }

    /**
     * Recognizes handwritten strokes per page in parallel with persistent disk caching
     * and world-space bounding boxes for highlighting matches directly on the canvas.
     */
    suspend fun recognizePagesForSearch(
        noteId: String,
        pages: List<NotePageData>,
        context: Context? = null,
        priorityPageIndex: Int = 0,
        onPageReady: ((pageId: String, index: PageSearchIndex, done: Int, total: Int) -> Unit)? = null
    ): Map<String, PageSearchIndex> = withContext(Dispatchers.IO) {
        val pagesWithStrokes = pages.mapIndexedNotNull { idx, page ->
            val inkStrokes = page.strokes.filter {
                it.brush.family != StockBrushes.highlighter() && it.inputs.size > 0
            }
            if (inkStrokes.isEmpty()) null else Triple(idx, page.id, inkStrokes)
        }
        if (pagesWithStrokes.isEmpty()) return@withContext emptyMap()

        // Order so priorityPageIndex is processed first
        val orderedPages = pagesWithStrokes.sortedBy { (idx, _, _) ->
            if (idx == priorityPageIndex) -1 else idx
        }

        val useGemini = GeminiApiClient.isConfigured()
        val modeTag = if (useGemini) "gemini_fullbox_v5#${GeminiApiClient.selectedModelId}" else "digitalink_box_v3"

        val results = LinkedHashMap<String, PageSearchIndex>(orderedPages.size)
        val uncached = mutableListOf<Triple<Int, String, List<Stroke>>>()

        for ((idx, pageId, inkStrokes) in orderedPages) {
            val cacheKey = "$noteId#$pageId#$modeTag#${computeInkSignature(inkStrokes)}"
            val memCached = pageSearchIndexCache.get(cacheKey)
            if (memCached != null) {
                results[pageId] = memCached
            } else {
                val diskCached = loadDiskCache(context, cacheKey)
                if (diskCached != null) {
                    pageSearchIndexCache.put(cacheKey, diskCached)
                    results[pageId] = diskCached
                } else {
                    uncached.add(Triple(idx, pageId, inkStrokes))
                }
            }
        }

        val totalCount = orderedPages.size
        var doneCount = totalCount - uncached.size
        for ((pageId, idxData) in results) {
            onPageReady?.invoke(pageId, idxData, doneCount, totalCount)
        }

        if (uncached.isEmpty()) {
            return@withContext results
        }

        val semaphore = Semaphore(2)
        val stateMutex = Mutex()
        val digitalInkMutex = Mutex()
        var digitalInkRecognizer: DigitalInkRecognizer? = null

        try {
            coroutineScope {
                uncached.map { (_, pageId, inkStrokes) ->
                    async {
                        semaphore.withPermit {
                            val cacheKey = "$noteId#$pageId#$modeTag#${computeInkSignature(inkStrokes)}"
                            var pageIndex: PageSearchIndex? = null

                            if (useGemini) {
                                val rendered = renderStrokesToBitmapWithBounds(
                                    strokes = inkStrokes,
                                    renderer = null,
                                    maxDim = 1440,
                                    targetWidth = 1280f,
                                    targetHeight = 1280f
                                )
                                if (rendered != null) {
                                    try {
                                        val jsonRes = GeminiApiClient.transcribeHandwritingWithBoxes(rendered.bitmap)
                                        val rawJson = jsonRes.getOrNull()
                                        if (!rawJson.isNullOrBlank()) {
                                            val clusters = clusterStrokesIntoLinesAndColumns(inkStrokes)
                                            pageIndex = parseGeminiBoxesAndSnapToStrokes(rawJson, rendered, clusters)
                                        } else {
                                            Log.w("HandwrittenNoteRec", "Gemini Vision returned blank/error for page $pageId: ${jsonRes.exceptionOrNull()?.message}")
                                        }
                                    } catch (e: Exception) {
                                        Log.w("HandwrittenNoteRec", "Gemini Vision box OCR failed for page $pageId", e)
                                    } finally {
                                        if (!rendered.bitmap.isRecycled) rendered.bitmap.recycle()
                                    }
                                }
                            }

                            if (pageIndex == null || pageIndex.fullText.isBlank()) {
                                try {
                                    pageIndex = digitalInkMutex.withLock {
                                        if (digitalInkRecognizer == null) {
                                            digitalInkRecognizer = initDigitalInkRecognizer()
                                        }
                                        val rec = digitalInkRecognizer
                                        if (rec != null) {
                                            recognizeStrokesWithDigitalInk(rec, inkStrokes)
                                        } else {
                                            PageSearchIndex("", emptyList())
                                        }
                                    }
                                } catch (e: Exception) {
                                    Log.w("HandwrittenNoteRec", "Digital Ink OCR failed for page $pageId", e)
                                    pageIndex = PageSearchIndex("", emptyList())
                                }
                            }

                            val finalIndex = pageIndex ?: PageSearchIndex("", emptyList())
                            if (finalIndex.fullText.isNotBlank()) {
                                pageSearchIndexCache.put(cacheKey, finalIndex)
                                saveDiskCache(context, cacheKey, finalIndex)
                            }
                            stateMutex.withLock {
                                results[pageId] = finalIndex
                                doneCount++
                                onPageReady?.invoke(pageId, finalIndex, doneCount, totalCount)
                            }
                        }
                    }
                }.awaitAll()
            }
        } finally {
            try {
                digitalInkRecognizer?.close()
            } catch (_: Exception) {}
        }

        results
    }

    private data class StrokeBox(
        val index: Int,
        val stroke: Stroke,
        val minX: Float,
        val minY: Float,
        val maxX: Float,
        val maxY: Float,
        val inkWeight: Float
    )

    private data class StrokeCluster(
        val id: Int,
        val minX: Float,
        val minY: Float,
        val maxX: Float,
        val maxY: Float,
        val strokes: List<Stroke>,
        val wordBoxes: List<WordBox>
    )

    private fun extractStrokeBoxes(strokes: List<Stroke>): List<StrokeBox> {
        val temp = StrokeInput()
        return strokes.mapIndexedNotNull { idx, stroke ->
            val inputs = stroke.inputs
            if (inputs.size == 0) return@mapIndexedNotNull null
            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var polyLen = 0f
            var prevX = 0f
            var prevY = 0f
            for (i in 0 until inputs.size) {
                inputs.populate(i, temp)
                if (temp.x < minX) minX = temp.x
                if (temp.y < minY) minY = temp.y
                if (temp.x > maxX) maxX = temp.x
                if (temp.y > maxY) maxY = temp.y
                if (i > 0) {
                    polyLen += hypot(temp.x - prevX, temp.y - prevY)
                }
                prevX = temp.x
                prevY = temp.y
            }
            if (!minX.isFinite()) {
                null
            } else {
                val inkWeight = polyLen.coerceAtLeast((maxX - minX) + (maxY - minY)).coerceAtLeast(4f)
                StrokeBox(idx, stroke, minX, minY, maxX, maxY, inkWeight)
            }
        }
    }

    private fun buildWordBoxesFromStrokes(
        sortedByX: List<StrokeBox>,
        wordGap: Float
    ): List<WordBox> {
        if (sortedByX.isEmpty()) return emptyList()
        val result = mutableListOf<WordBox>()
        var wMinX = sortedByX[0].minX
        var wMinY = sortedByX[0].minY
        var wMaxX = sortedByX[0].maxX
        var wMaxY = sortedByX[0].maxY
        var wInk = sortedByX[0].inkWeight
        for (i in 1 until sortedByX.size) {
            val sb = sortedByX[i]
            if (sb.minX > wMaxX + wordGap) {
                result.add(WordBox(wMinX, wMinY, wMaxX, wMaxY, wInk))
                wMinX = sb.minX
                wMinY = sb.minY
                wMaxX = sb.maxX
                wMaxY = sb.maxY
                wInk = sb.inkWeight
            } else {
                if (sb.minX < wMinX) wMinX = sb.minX
                if (sb.minY < wMinY) wMinY = sb.minY
                if (sb.maxX > wMaxX) wMaxX = sb.maxX
                if (sb.maxY > wMaxY) wMaxY = sb.maxY
                wInk += sb.inkWeight
            }
        }
        result.add(WordBox(wMinX, wMinY, wMaxX, wMaxY, wInk))
        return result
    }

    private fun computeMedianTextHeight(bounded: List<StrokeBox>): Float {
        val significant = bounded.map { it.maxY - it.minY }.filter { it >= 8f }.sorted()
        val heights = if (significant.isNotEmpty()) {
            significant
        } else {
            bounded.map { (it.maxY - it.minY).coerceAtLeast(4f) }.sorted()
        }
        return heights[heights.size / 2].coerceIn(18f, 80f)
    }

    private fun clusterStrokesIntoLinesAndColumns(strokes: List<Stroke>): List<StrokeCluster> {
        if (strokes.isEmpty()) return emptyList()
        val bounded = extractStrokeBoxes(strokes)
        if (bounded.isEmpty()) return emptyList()

        val medianHeight = computeMedianTextHeight(bounded)
        val colGap = (medianHeight * 3.5f).coerceIn(120f, 280f)
        val wordGap = (medianHeight * 0.45f).coerceIn(12f, 36f)

        // 1. Separate flat underline/divider strokes and tiny diacritic dots so they never bridge Y-bands
        val underlines = mutableListOf<StrokeBox>()
        val tinyDots = mutableListOf<StrokeBox>()
        val coreStrokes = mutableListOf<StrokeBox>()
        for (sb in bounded) {
            val h = sb.maxY - sb.minY
            val w = sb.maxX - sb.minX
            when {
                h < medianHeight * 0.35f && w > medianHeight * 1.4f -> underlines.add(sb)
                h < medianHeight * 0.30f && w < medianHeight * 0.60f -> tinyDots.add(sb)
                else -> coreStrokes.add(sb)
            }
        }
        val lineCandidates = if (coreStrokes.isNotEmpty()) coreStrokes else bounded

        // 2. Group core text strokes into tight Y-bands (center distance + core vertical overlap, no chaining)
        val sortedByY = lineCandidates.sortedBy { (it.minY + it.maxY) * 0.5f }
        val rawBands = mutableListOf<MutableList<StrokeBox>>()
        var bandCenterYSum = 0f
        var bandCount = 0

        for (sb in sortedByY) {
            val sbCenterY = (sb.minY + sb.maxY) * 0.5f
            val sbH = (sb.maxY - sb.minY).coerceAtLeast(4f)
            val isNormalHeight = sbH <= medianHeight * 1.8f

            val belongsToBand = if (rawBands.isEmpty()) {
                false
            } else {
                val bandCenterY = bandCenterYSum / bandCount
                val bandTop = bandCenterY - medianHeight * 0.55f
                val bandBottom = bandCenterY + medianHeight * 0.55f
                val overlap = (min(sb.maxY, bandBottom) - max(sb.minY, bandTop)).coerceAtLeast(0f)
                val overlapThreshold = 0.35f * min(sbH, medianHeight)
                kotlin.math.abs(sbCenterY - bandCenterY) <= medianHeight * 0.52f || overlap >= overlapThreshold
            }

            if (!belongsToBand) {
                rawBands.add(mutableListOf(sb))
                bandCenterYSum = sbCenterY
                bandCount = 1
            } else {
                rawBands.last().add(sb)
                if (isNormalHeight) {
                    bandCenterYSum += sbCenterY
                    bandCount++
                }
            }
        }

        // 2b. Bimodal Y-gap split if any band still spans > 2.0 * medianHeight
        val yBands = mutableListOf<MutableList<StrokeBox>>()
        for (band in rawBands) {
            val bMinY = band.minOf { it.minY }
            val bMaxY = band.maxOf { it.maxY }
            if (band.size >= 4 && (bMaxY - bMinY) > medianHeight * 2.0f) {
                val byCenter = band.sortedBy { (it.minY + it.maxY) * 0.5f }
                var bestIdx = -1
                var bestGap = 0f
                for (i in 0 until byCenter.lastIndex) {
                    val c1 = (byCenter[i].minY + byCenter[i].maxY) * 0.5f
                    val c2 = (byCenter[i + 1].minY + byCenter[i + 1].maxY) * 0.5f
                    val gap = c2 - c1
                    if (gap > bestGap) {
                        bestGap = gap
                        bestIdx = i
                    }
                }
                if (bestIdx >= 1 && bestIdx < byCenter.lastIndex - 1 && bestGap >= medianHeight * 0.65f) {
                    yBands.add(byCenter.subList(0, bestIdx + 1).toMutableList())
                    yBands.add(byCenter.subList(bestIdx + 1, byCenter.size).toMutableList())
                    continue
                }
            }
            yBands.add(band)
        }

        // Attach tiny dots (i/j dots, punctuation) to the closest vertical band within range before X-splitting
        if (coreStrokes.isNotEmpty() && tinyDots.isNotEmpty()) {
            val bandCenters = yBands.mapTo(mutableListOf()) { band ->
                band.map { (it.minY + it.maxY) * 0.5f }.average().toFloat()
            }
            for (dot in tinyDots) {
                val dotCY = (dot.minY + dot.maxY) * 0.5f
                var bestBandIdx = -1
                var bestDist = Float.POSITIVE_INFINITY
                for (bIdx in bandCenters.indices) {
                    val dist = kotlin.math.abs(dotCY - bandCenters[bIdx])
                    if (dist <= medianHeight * 0.95f && dist < bestDist) {
                        val hasXNear = yBands[bIdx].any { sb ->
                            dot.maxX >= sb.minX - wordGap && dot.minX <= sb.maxX + wordGap
                        }
                        if (hasXNear) {
                            bestDist = dist
                            bestBandIdx = bIdx
                        }
                    }
                }
                if (bestBandIdx >= 0) {
                    yBands[bestBandIdx].add(dot)
                } else {
                    yBands.add(mutableListOf(dot))
                    bandCenters.add(dotCY)
                }
            }
        }

        // 3. Split each Y-band by true horizontal column gaps and collect sub-word boxes
        data class MutableCluster(
            val id: Int,
            val minX: Float,
            val minY: Float,
            val maxX: Float,
            val maxY: Float,
            val strokes: MutableList<Stroke>,
            val wordBoxes: List<WordBox>
        )

        val tempClusters = mutableListOf<MutableCluster>()
        for (band in yBands) {
            val sortedX = band.sortedBy { it.minX }
            val currentGroup = mutableListOf(sortedX[0])
            var cMinX = sortedX[0].minX
            var cMinY = sortedX[0].minY
            var cMaxX = sortedX[0].maxX
            var cMaxY = sortedX[0].maxY

            fun flushGroup() {
                val wordBoxes = buildWordBoxesFromStrokes(currentGroup, wordGap)
                tempClusters.add(
                    MutableCluster(
                        id = tempClusters.size,
                        minX = cMinX,
                        minY = cMinY,
                        maxX = cMaxX,
                        maxY = cMaxY,
                        strokes = currentGroup.map { it.stroke }.toMutableList(),
                        wordBoxes = wordBoxes
                    )
                )
            }

            for (i in 1 until sortedX.size) {
                val sb = sortedX[i]
                if (sb.minX > cMaxX + colGap) {
                    flushGroup()
                    currentGroup.clear()
                    currentGroup.add(sb)
                    cMinX = sb.minX
                    cMinY = sb.minY
                    cMaxX = sb.maxX
                    cMaxY = sb.maxY
                } else {
                    currentGroup.add(sb)
                    if (sb.minX < cMinX) cMinX = sb.minX
                    if (sb.minY < cMinY) cMinY = sb.minY
                    if (sb.maxX > cMaxX) cMaxX = sb.maxX
                    if (sb.maxY > cMaxY) cMaxY = sb.maxY
                }
            }
            flushGroup()
        }

        // Attach underlines back only to the nearest cluster above them for visual context (never expanding wordBoxes/bounds)
        if (coreStrokes.isNotEmpty() && underlines.isNotEmpty()) {
            for (ul in underlines) {
                var bestCluster: MutableCluster? = null
                var bestDy = Float.POSITIVE_INFINITY
                for (c in tempClusters) {
                    val xOverlap = min(ul.maxX, c.maxX) - max(ul.minX, c.minX)
                    if (xOverlap <= 0f) continue
                    val dy = ul.minY - c.maxY
                    if (dy >= -medianHeight * 0.25f && dy <= medianHeight * 0.7f && dy < bestDy) {
                        bestDy = dy
                        bestCluster = c
                    }
                }
                bestCluster?.strokes?.add(ul.stroke)
            }
        }

        return tempClusters.map {
            StrokeCluster(
                id = it.id,
                minX = it.minX,
                minY = it.minY,
                maxX = it.maxX,
                maxY = it.maxY,
                strokes = it.strokes,
                wordBoxes = it.wordBoxes
            )
        }
    }

    /**
     * Parses clean full-page Gemini Vision `lines` JSON (`text` + normalized 0..1000 `box_2d`)
     * and snaps each line to the closest client-side vector [StrokeCluster]'s [WordBox]es.
     */
    private fun parseGeminiBoxesAndSnapToStrokes(
        rawJson: String,
        rendered: BitmapWithWorldBounds,
        clusters: List<StrokeCluster>
    ): PageSearchIndex {
        return try {
            val cleaned = rawJson.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val obj = JSONObject(cleaned)
            val linesArr = obj.optJSONArray("lines") ?: return PageSearchIndex("", emptyList())
            val worldW = (rendered.maxX - rendered.minX).coerceAtLeast(1f)
            val worldH = (rendered.maxY - rendered.minY).coerceAtLeast(1f)
            val segments = ArrayList<SearchableTextSegment>(linesArr.length())
            val fullSb = StringBuilder()

            for (i in 0 until linesArr.length()) {
                val item = linesArr.optJSONObject(i) ?: continue
                val text = item.optString("text", "").trim()
                if (text.isBlank()) continue
                val box = item.optJSONArray("box_2d")
                val ymin = (box?.optDouble(0, 0.0) ?: 0.0).toFloat().coerceIn(0f, 1000f)
                val xmin = (box?.optDouble(1, 0.0) ?: 0.0).toFloat().coerceIn(0f, 1000f)
                val ymax = (box?.optDouble(2, 1000.0) ?: 1000.0).toFloat().coerceIn(ymin, 1000f)
                val xmax = (box?.optDouble(3, 1000.0) ?: 1000.0).toFloat().coerceIn(xmin, 1000f)

                val gMinX = rendered.minX + (xmin / 1000f) * worldW
                val gMinY = rendered.minY + (ymin / 1000f) * worldH
                val gMaxX = rendered.minX + (xmax / 1000f) * worldW
                val gMaxY = rendered.minY + (ymax / 1000f) * worldH
                val gCenterY = (gMinY + gMaxY) * 0.5f
                val gH = (gMaxY - gMinY).coerceAtLeast(16f)

                // Find the vector StrokeCluster that best overlaps this Gemini line box
                var bestCluster: StrokeCluster? = null
                var bestScore = Float.NEGATIVE_INFINITY
                for (c in clusters) {
                    val xOverlap = (min(gMaxX, c.maxX) - max(gMinX, c.minX)).coerceAtLeast(0f)
                    if (xOverlap <= 0f) continue
                    val yOverlap = (min(gMaxY, c.maxY) - max(gMinY, c.minY)).coerceAtLeast(0f)
                    val cCenterY = (c.minY + c.maxY) * 0.5f
                    val yDist = kotlin.math.abs(gCenterY - cCenterY)
                    if (yOverlap <= 0f && yDist > max(gH * 0.65f, 32f)) continue

                    val cW = (c.maxX - c.minX).coerceAtLeast(1f)
                    val gW = (gMaxX - gMinX).coerceAtLeast(1f)
                    val xIoU = xOverlap / (gW + cW - xOverlap).coerceAtLeast(1f)
                    val score = yOverlap * 2f + xIoU * 100f - yDist
                    if (score > bestScore) {
                        bestScore = score
                        bestCluster = c
                    }
                }

                val snappedWordBoxes = if (bestCluster != null) {
                    val marginX = 24f
                    val inRange = bestCluster.wordBoxes.filter { wb ->
                        wb.maxX >= gMinX - marginX && wb.minX <= gMaxX + marginX
                    }
                    if (inRange.isNotEmpty()) inRange else bestCluster.wordBoxes
                } else {
                    emptyList()
                }

                val segMinX = if (snappedWordBoxes.isNotEmpty()) snappedWordBoxes.minOf { it.minX } else gMinX
                val segMinY = if (snappedWordBoxes.isNotEmpty()) snappedWordBoxes.minOf { it.minY } else gMinY
                val segMaxX = if (snappedWordBoxes.isNotEmpty()) snappedWordBoxes.maxOf { it.maxX } else gMaxX
                val segMaxY = if (snappedWordBoxes.isNotEmpty()) snappedWordBoxes.maxOf { it.maxY } else gMaxY

                segments.add(
                    SearchableTextSegment(
                        text = text,
                        minX = segMinX,
                        minY = segMinY,
                        maxX = segMaxX,
                        maxY = segMaxY,
                        wordBoxes = snappedWordBoxes
                    )
                )
                if (fullSb.isNotEmpty()) fullSb.append('\n')
                fullSb.append(text)
            }
            PageSearchIndex(fullSb.toString(), segments)
        } catch (_: Exception) {
            PageSearchIndex("", emptyList())
        }
    }

    private fun initDigitalInkRecognizer(): DigitalInkRecognizer? {
        val modelId = DigitalInkRecognitionModelIdentifier.fromLanguageTag("id")
            ?: DigitalInkRecognitionModelIdentifier.fromLanguageTag("en-US")
            ?: return null
        val model = DigitalInkRecognitionModel.builder(modelId).build()
        val remoteModelManager = RemoteModelManager.getInstance()
        val isDownloaded = Tasks.await(remoteModelManager.isModelDownloaded(model))
        if (!isDownloaded) {
            Tasks.await(remoteModelManager.download(model, DownloadConditions.Builder().build()))
        }
        return DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build())
    }

    private fun recognizeStrokesWithDigitalInk(
        recognizer: DigitalInkRecognizer,
        strokes: List<Stroke>
    ): PageSearchIndex {
        if (strokes.isEmpty()) return PageSearchIndex("", emptyList())
        val bounded = extractStrokeBoxes(strokes)
        if (bounded.isEmpty()) return PageSearchIndex("", emptyList())

        val medianHeight = computeMedianTextHeight(bounded)
        val lineGap = (medianHeight * 0.42f).coerceIn(8f, 26f)
        val wordGap = (medianHeight * 0.45f).coerceIn(12f, 36f)

        // Group strokes into horizontal lines sorted top-to-bottom
        val sortedByY = bounded.sortedBy { (it.minY + it.maxY) * 0.5f }
        val lines = mutableListOf<MutableList<StrokeBox>>()
        var currentLineMaxY = Float.NEGATIVE_INFINITY

        for (sb in sortedByY) {
            if (lines.isEmpty() || sb.minY > currentLineMaxY + lineGap) {
                lines.add(mutableListOf(sb))
                currentLineMaxY = sb.maxY
            } else {
                lines.last().add(sb)
                if (sb.maxY > currentLineMaxY) currentLineMaxY = sb.maxY
            }
        }

        val temp = StrokeInput()
        val segments = mutableListOf<SearchableTextSegment>()
        val fullSb = StringBuilder()
        for (line in lines) {
            val ordered = line.sortedBy { it.index }
            val inkBuilder = Ink.builder()
            var syntheticTime = 0L
            var lineMinX = Float.POSITIVE_INFINITY
            var lineMinY = Float.POSITIVE_INFINITY
            var lineMaxX = Float.NEGATIVE_INFINITY
            var lineMaxY = Float.NEGATIVE_INFINITY
            for (sb in ordered) {
                if (sb.minX < lineMinX) lineMinX = sb.minX
                if (sb.minY < lineMinY) lineMinY = sb.minY
                if (sb.maxX > lineMaxX) lineMaxX = sb.maxX
                if (sb.maxY > lineMaxY) lineMaxY = sb.maxY

                val strokeBuilder = Ink.Stroke.builder()
                val inputs = sb.stroke.inputs
                for (i in 0 until inputs.size) {
                    inputs.populate(i, temp)
                    val ptTime = temp.elapsedTimeMillis
                    syntheticTime = if (ptTime > syntheticTime) ptTime else syntheticTime + 8L
                    strokeBuilder.addPoint(Ink.Point.create(temp.x, temp.y, syntheticTime))
                }
                syntheticTime += 40L
                inkBuilder.addStroke(strokeBuilder.build())
            }
            val result = Tasks.await(recognizer.recognize(inkBuilder.build()))
            val topText = result.candidates.firstOrNull()?.text?.trim().orEmpty()
            if (topText.isNotBlank()) {
                val wordBoxes = buildWordBoxesFromStrokes(line.sortedBy { it.minX }, wordGap)
                segments.add(
                    SearchableTextSegment(
                        text = topText,
                        minX = lineMinX,
                        minY = lineMinY,
                        maxX = lineMaxX,
                        maxY = lineMaxY,
                        wordBoxes = wordBoxes
                    )
                )
                if (fullSb.isNotEmpty()) fullSb.append('\n')
                fullSb.append(topText)
            }
        }

        return PageSearchIndex(fullSb.toString(), segments)
    }

    fun countHandwrittenStrokes(pages: List<NotePageData>): Int {
        var total = 0
        for (page in pages) {
            for (s in page.strokes) {
                if (s.brush.family != StockBrushes.highlighter() && s.inputs.size > 0) {
                    total++
                }
            }
        }
        return total
    }

    suspend fun recognizeNoteOffline(note: NoteUiModel): HandwritingRecognitionResult =
        recognizePagesOffline(cacheKeyId = note.id, pages = note.pages)

    private val onDeviceInkMutex = Mutex()

    /**
     * Pure on-device fallback OCR for a single page (0 network tokens, immune to cloud rate-limits):
     * combines TextBoxes, ML Kit Digital Ink (for handwriting strokes), and ML Kit TextRecognition (for bitmap/PDF/images).
     */
    suspend fun recognizeSinglePageOnDevice(
        page: NotePageData,
        bitmap: Bitmap?
    ): String = withContext(Dispatchers.IO) {
        val parts = mutableListOf<String>()

        val boxText = page.textBoxes
            .mapNotNull { it.text.trim().takeIf { t -> t.isNotEmpty() } }
            .joinToString("\n")
        if (boxText.isNotBlank()) parts.add(boxText)

        if (page.strokes.isNotEmpty()) {
            val inkText = try {
                onDeviceInkMutex.withLock {
                    val rec = initDigitalInkRecognizer()
                    try {
                        if (rec != null) recognizeStrokesWithDigitalInk(rec, page.strokes).fullText.trim() else ""
                    } finally {
                        try { rec?.close() } catch (_: Exception) {}
                    }
                }
            } catch (e: Exception) {
                Log.w("HandwrittenNoteRec", "On-device DigitalInk fallback failed", e)
                ""
            }
            if (inkText.isNotBlank()) parts.add(inkText)
        }

        if (bitmap != null && !bitmap.isRecycled) {
            val mlKitText = try {
                val client = com.google.mlkit.vision.text.TextRecognition.getClient(
                    com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS
                )
                try {
                    val input = com.google.mlkit.vision.common.InputImage.fromBitmap(bitmap, 0)
                    com.google.android.gms.tasks.Tasks.await(client.process(input)).text.trim()
                } finally {
                    client.close()
                }
            } catch (e: Exception) {
                Log.w("HandwrittenNoteRec", "On-device ML Kit TextRecognition fallback failed", e)
                ""
            }
            if (mlKitText.isNotBlank() && parts.none { it.contains(mlKitText, ignoreCase = true) }) {
                parts.add(mlKitText)
            }
        }

        parts.joinToString("\n\n").trim()
    }

    suspend fun recognizePagesOffline(
        cacheKeyId: String,
        pages: List<NotePageData>
    ): HandwritingRecognitionResult = withContext(Dispatchers.IO) {
        val strokeCount = countHandwrittenStrokes(pages)
        if (strokeCount == 0) {
            return@withContext HandwritingRecognitionResult("", "Tidak ada coretan tulisan tangan")
        }

        if (!GeminiApiClient.isConfigured()) {
            return@withContext HandwritingRecognitionResult(
                text = "",
                sourceLabel = "Layanan Learnspace Vision AI sedang tidak tersedia untuk membaca tulisan tangan."
            )
        }

        val visionRes = recognizePagesWithGeminiVision(cacheKeyId, pages, "Catatan")
        visionRes.getOrElse {
            HandwritingRecognitionResult(
                text = "",
                sourceLabel = it.message ?: "Gagal membaca tulisan tangan via AI."
            )
        }
    }

    /**
     * Renders handwritten pages to clean bitmaps and uses Gemini Vision
     * to transcribe handwriting, Indonesian notes, formulas, and diagrams accurately.
     */
    suspend fun recognizePagesWithGeminiVision(
        cacheKeyId: String,
        pages: List<NotePageData>,
        topicTitle: String
    ): Result<HandwritingRecognitionResult> = withContext(Dispatchers.IO) {
        if (!GeminiApiClient.isConfigured()) {
            return@withContext Result.failure(IllegalStateException("Layanan Learnspace Vision AI sedang tidak tersedia."))
        }
        val strokeCount = countHandwrittenStrokes(pages)
        if (strokeCount == 0) {
            return@withContext Result.success(
                HandwritingRecognitionResult("", "Tidak ada coretan tulisan tangan")
            )
        }

        val cacheKey = "$cacheKeyId#$strokeCount#${GeminiApiClient.selectedModelId}"
        visionTextCache.get(cacheKey)?.let { cached ->
            return@withContext Result.success(
                HandwritingRecognitionResult(cached, "Tulisan tangan (Learnspace Vision AI)")
            )
        }

        val bitmaps = mutableListOf<Bitmap>()
        try {
            val renderer = CanvasStrokeRenderer.create(true)
            val nonEmptyPages = pages.filter { p ->
                p.strokes.any { it.brush.family != StockBrushes.highlighter() && it.inputs.size > 0 }
            }.take(4) // Keep payload fast & token-efficient

            for (page in nonEmptyPages) {
                val bmp = renderStrokesToBitmap(page.strokes, renderer, maxDim = 1280)
                if (bmp != null) bitmaps.add(bmp)
            }
            if (bitmaps.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Gagal merender coretan halaman."))
            }

            val res = GeminiApiClient.generateTextFromImages(
                systemPrompt = """
                    Kamu adalah asisten transkripsi catatan kuliah.
                    Baca gambar tulisan tangan siswa/mahasiswa ini dengan teliti lalu ubah menjadi teks materi belajar yang rapi dalam Bahasa Indonesia.
                    Pertahankan istilah penting, definisi, poin-poin, hubungan sebab-akibat, serta rumus matematika/kimia jika ada.
                    Jangan mengarang hal yang tidak tertulis di gambar. Balas HANYA teks hasil transkripsinya.
                """.trimIndent(),
                userPrompt = "Topik catatan: $topicTitle\nTolong transkripsikan seluruh isi tulisan tangan pada ${bitmaps.size} halaman gambar berikut menjadi teks terstruktur.",
                imageBitmaps = bitmaps
            )

            res.map { transcribed ->
                val cleaned = transcribed.trim()
                if (cleaned.isNotBlank()) {
                    visionTextCache.put(cacheKey, cleaned)
                }
                HandwritingRecognitionResult(
                    text = cleaned,
                    sourceLabel = "Tulisan tangan dibaca via Learnspace Vision AI"
                )
            }
        } finally {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    /**
     * Renders vector strokes into a high-contrast bitmap for AI OCR.
     */
    /**
     * Renders vector ink strokes to a high-contrast bitmap suitable for OCR and Gemini Multimodal Vision AI.
     * Uses both CanvasStrokeRenderer and a deterministic StrokeInput Path fallback to guarantee strokes are never lost
     * on software canvases.
     */
    fun renderStrokesToBitmap(
        strokes: List<Stroke>,
        renderer: CanvasStrokeRenderer? = null,
        maxDim: Int = 1280,
        backgroundColor: Int? = null,
        targetWidth: Float = 800f,
        targetHeight: Float = 320f
    ): Bitmap? = renderStrokesToBitmapWithBounds(
        strokes = strokes,
        renderer = renderer,
        maxDim = maxDim,
        backgroundColor = backgroundColor,
        targetWidth = targetWidth,
        targetHeight = targetHeight
    )?.bitmap

    private fun renderStrokesToBitmapWithBounds(
        strokes: List<Stroke>,
        renderer: CanvasStrokeRenderer? = null,
        maxDim: Int = 1280,
        backgroundColor: Int? = null,
        targetWidth: Float = 800f,
        targetHeight: Float = 320f
    ): BitmapWithWorldBounds? {
        if (strokes.isEmpty()) return null
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        val temp = StrokeInput()
        for (stroke in strokes) {
            val inputs = stroke.inputs
            for (i in 0 until inputs.size) {
                inputs.populate(i, temp)
                if (temp.x < minX) minX = temp.x
                if (temp.y < minY) minY = temp.y
                if (temp.x > maxX) maxX = temp.x
                if (temp.y > maxY) maxY = temp.y
            }
        }
        if (!minX.isFinite() || (maxX <= minX && maxY <= minY)) return null

        val pad = 28f
        minX -= pad
        minY -= pad
        maxX += pad
        maxY += pad

        val worldW = (maxX - minX).coerceAtLeast(60f)
        val worldH = (maxY - minY).coerceAtLeast(60f)

        // Never exceed maxAllowedScale so large pages are never clipped or shifted in Y!
        val optimalScale = min(targetWidth / worldW, targetHeight / worldH)
        val maxAllowedScale = min(maxDim.toFloat() / worldW, maxDim.toFloat() / worldH)
        val scale = min(optimalScale.coerceIn(0.25f, 4.0f), maxAllowedScale).coerceAtLeast(0.1f)

        val bmpW = (worldW * scale).roundToInt().coerceIn(64, maxDim)
        val bmpH = (worldH * scale).roundToInt().coerceIn(64, maxDim)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(backgroundColor ?: Color.WHITE)

        val matrix = Matrix().apply {
            postTranslate(-minX, -minY)
            postScale(scale, scale)
        }

        // 1. Attempt hardware/software CanvasStrokeRenderer
        if (renderer != null) {
            for (stroke in strokes) {
                try {
                    renderer.draw(canvas, stroke, matrix)
                } catch (_: Exception) {}
            }
        }

        // 2. Deterministic high-contrast Path rendering from StrokeInput
        drawStrokesOnCanvas(
            canvas = canvas,
            strokes = strokes,
            minX = minX,
            minY = minY,
            scale = scale,
            offsetX = 0f,
            offsetY = 0f
        )

        return BitmapWithWorldBounds(
            bitmap = bitmap,
            minX = minX,
            minY = minY,
            maxX = minX + bmpW / scale,
            maxY = minY + bmpH / scale
        )
    }

    internal fun drawStrokesOnCanvas(
        canvas: Canvas,
        strokes: List<Stroke>,
        minX: Float,
        minY: Float,
        scale: Float,
        offsetX: Float = 0f,
        offsetY: Float = 0f
    ) {
        val temp = StrokeInput()
        val strokePaint = Paint().apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
        }
        val dotPaint = Paint().apply {
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val path = Path()

        for (stroke in strokes) {
            val isHighlighter = stroke.brush.family == StockBrushes.highlighter()
            val baseColor = stroke.brush.colorIntArgb
            val r = Color.red(baseColor)
            val g = Color.green(baseColor)
            val b = Color.blue(baseColor)
            val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f

            val drawColor = if (isHighlighter) {
                Color.argb(100, r, g, b)
            } else if (lum > 0.65f) {
                Color.rgb(15, 23, 42)
            } else {
                baseColor
            }

            val strokeWidth = if (isHighlighter) {
                (stroke.brush.size * scale * 1.5f).coerceIn(12f, 48f)
            } else {
                (stroke.brush.size * scale).coerceIn(3.5f, 22f)
            }

            strokePaint.color = drawColor
            strokePaint.strokeWidth = strokeWidth
            dotPaint.color = drawColor

            val inputs = stroke.inputs
            val n = inputs.size
            if (n == 1) {
                inputs.populate(0, temp)
                val px = offsetX + (temp.x - minX) * scale
                val py = offsetY + (temp.y - minY) * scale
                canvas.drawCircle(px, py, strokeWidth * 0.5f, dotPaint)
            } else if (n > 1) {
                path.reset()
                for (i in 0 until n) {
                    inputs.populate(i, temp)
                    val px = offsetX + (temp.x - minX) * scale
                    val py = offsetY + (temp.y - minY) * scale
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                canvas.drawPath(path, strokePaint)
            }
        }
    }
}
