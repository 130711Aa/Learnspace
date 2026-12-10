package com.lernspace.app.ui.workspace.mathnotes

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.Log
import androidx.ink.brush.StockBrushes
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.digitalink.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.Ink
import com.google.mlkit.vision.digitalink.RecognitionContext
import com.google.mlkit.vision.digitalink.WritingArea
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class AutoMathSolveResult(
    val expression: String,
    val formattedAnswer: String,
    val answerStrokes: List<Stroke>,
    val equalsTrigger: EqualsTrigger
)

/**
 * Offline, low-latency Math Notes HMER coordinator.
 * Detects `=` purely from geometry, collects 2D fraction/exponent/radical strokes,
 * decomposes into a recursive spatial tree, recognizes flat leaves via hybrid
 * ML Kit Digital Ink (with `WritingArea` context + self-healing repair) and bundled offline
 * ML Kit Latin OCR fallback, evaluates locally, and renders the answer as native vector strokes.
 */
object InstantMathNotesEngine {

    private const val TAG = "InstantMathNotes"
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isDownloadingModel = AtomicBoolean(false)
    private val hasAttemptedRepair = AtomicBoolean(false)

    @Volatile
    private var cachedDigitalInkRecognizer: DigitalInkRecognizer? = null

    @Volatile
    private var cachedOcrRecognizer: TextRecognizer? = null

    suspend fun ensureModelReady() {
        withContext(Dispatchers.IO) {
            if (cachedDigitalInkRecognizer != null) return@withContext
            try {
                val modelId = DigitalInkRecognitionModelIdentifier.fromLanguageTag("en-US")
                    ?: return@withContext
                val model = DigitalInkRecognitionModel.builder(modelId).build()
                val remoteManager = RemoteModelManager.getInstance()
                val downloaded = Tasks.await(remoteManager.isModelDownloaded(model))
                if (downloaded) {
                    if (cachedDigitalInkRecognizer == null) {
                        cachedDigitalInkRecognizer = DigitalInkRecognition.getClient(
                            DigitalInkRecognizerOptions.builder(model).build()
                        )
                    }
                    Log.d(TAG, "DigitalInk en-US model ready (downloaded)")
                } else if (isDownloadingModel.compareAndSet(false, true)) {
                    Log.d(TAG, "Scheduling non-blocking DigitalInk en-US download")
                    engineScope.launch {
                        try {
                            Tasks.await(remoteManager.download(model, DownloadConditions.Builder().build()))
                            cachedDigitalInkRecognizer = DigitalInkRecognition.getClient(
                                DigitalInkRecognizerOptions.builder(model).build()
                            )
                            Log.d(TAG, "DigitalInk en-US model downloaded & ready")
                        } catch (e: Exception) {
                            Log.w(TAG, "DigitalInk en-US background download failed: ${e.message}")
                        } finally {
                            isDownloadingModel.set(false)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Offline Digital Ink availability check failed: ${e.message}")
            }
        }
    }

    private fun scheduleModelRepair() {
        if (!hasAttemptedRepair.compareAndSet(false, true)) return
        engineScope.launch {
            try {
                isDownloadingModel.set(true)
                val old = cachedDigitalInkRecognizer
                cachedDigitalInkRecognizer = null
                try {
                    old?.close()
                } catch (_: Exception) {}

                val modelId = DigitalInkRecognitionModelIdentifier.fromLanguageTag("en-US")
                    ?: return@launch
                val model = DigitalInkRecognitionModel.builder(modelId).build()
                val remoteManager = RemoteModelManager.getInstance()
                Log.w(TAG, "Repairing corrupted DigitalInk en-US model: deleting & re-downloading")
                Tasks.await(remoteManager.deleteDownloadedModel(model))
                Tasks.await(remoteManager.download(model, DownloadConditions.Builder().build()))
                cachedDigitalInkRecognizer = DigitalInkRecognition.getClient(
                    DigitalInkRecognizerOptions.builder(model).build()
                )
                Log.d(TAG, "DigitalInk en-US model repaired successfully")
            } catch (e: Exception) {
                Log.w(TAG, "DigitalInk en-US model repair failed: ${e.message}")
            } finally {
                isDownloadingModel.set(false)
            }
        }
    }

    private fun getOrInitOcrRecognizer(): TextRecognizer? {
        cachedOcrRecognizer?.let { return it }
        return synchronized(this) {
            cachedOcrRecognizer ?: try {
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).also {
                    cachedOcrRecognizer = it
                }
            } catch (e: Exception) {
                Log.w(TAG, "Bundled OCR init failed: ${e.message}", e)
                null
            }
        }
    }

    fun extractFeatures(strokes: List<Stroke>): List<MathStrokeFeature> {
        val result = ArrayList<MathStrokeFeature>(strokes.size)
        val temp = StrokeInput()
        strokes.forEachIndexed { idx, stroke ->
            if (stroke.brush.family == StockBrushes.highlighter()) return@forEachIndexed
            val inputs = stroke.inputs
            val count = inputs.size
            if (count <= 0) return@forEachIndexed

            var minX = Float.POSITIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var startX = 0f
            var startY = 0f
            var endX = 0f
            var endY = 0f
            var prevX = 0f
            var prevY = 0f
            var pathLen = 0f
            val pts = ArrayList<Pair<Float, Float>>(min(count, 40))
            val sampleStride = max(1, count / 36)

            for (i in 0 until count) {
                inputs.populate(i, temp)
                val x = temp.x
                val y = temp.y
                if (i == 0) {
                    startX = x
                    startY = y
                } else {
                    pathLen += hypot(x - prevX, y - prevY)
                }
                if (i == count - 1) {
                    endX = x
                    endY = y
                }
                if (i == 0 || i == count - 1 || i % sampleStride == 0) {
                    pts.add(x to y)
                }
                if (x < minX) minX = x
                if (y < minY) minY = y
                if (x > maxX) maxX = x
                if (y > maxY) maxY = y
                prevX = x
                prevY = y
            }

            result.add(
                MathStrokeFeature(
                    index = idx,
                    minX = minX,
                    minY = minY,
                    maxX = maxX,
                    maxY = maxY,
                    startX = startX,
                    startY = startY,
                    endX = endX,
                    endY = endY,
                    pathLength = pathLen,
                    points = pts
                )
            )
        }
        return result
    }

    fun detectEqualsPair(
        allStrokes: List<Stroke>,
        newlyAddedStrokes: List<Stroke>,
        generatedAnswerStrokes: Set<Stroke>
    ): Pair<Stroke, Stroke>? {
        if (allStrokes.size < 3 || newlyAddedStrokes.isEmpty()) return null
        val features = extractFeatures(allStrokes)
        if (features.size < 3) return null

        val newIdentity = IdentityHashMap<Stroke, Boolean>(newlyAddedStrokes.size).apply {
            newlyAddedStrokes.forEach { put(it, true) }
        }
        val genIdentity = IdentityHashMap<Stroke, Boolean>(generatedAnswerStrokes.size).apply {
            generatedAnswerStrokes.forEach { put(it, true) }
        }

        val recentIndices = ArrayList<Int>(newlyAddedStrokes.size)
        val ignoredIndices = HashSet<Int>(generatedAnswerStrokes.size)
        allStrokes.forEachIndexed { idx, s ->
            if (newIdentity.containsKey(s)) recentIndices.add(idx)
            if (genIdentity.containsKey(s)) ignoredIndices.add(idx)
        }
        if (recentIndices.isEmpty()) return null

        val eq = MathEqualsAndCollector.detectRecentEqualsSign(
            allStrokes = features,
            recentStrokeIndices = recentIndices,
            ignoredIndices = ignoredIndices
        ) ?: return null

        val top = allStrokes.getOrNull(eq.topStrokeIndex) ?: return null
        val bot = allStrokes.getOrNull(eq.bottomStrokeIndex) ?: return null
        return top to bot
    }

    suspend fun trySolveAfterStroke(
        allStrokes: List<Stroke>,
        newlyAddedStrokes: List<Stroke>,
        generatedAnswerStrokes: Set<Stroke>,
        isDarkPaper: Boolean
    ): AutoMathSolveResult? {
        if (allStrokes.size < 3 || newlyAddedStrokes.isEmpty()) return null

        val features = extractFeatures(allStrokes)
        if (features.size < 3) return null

        val newIdentity = IdentityHashMap<Stroke, Boolean>(newlyAddedStrokes.size).apply {
            newlyAddedStrokes.forEach { put(it, true) }
        }
        val genIdentity = IdentityHashMap<Stroke, Boolean>(generatedAnswerStrokes.size).apply {
            generatedAnswerStrokes.forEach { put(it, true) }
        }

        val recentIndices = ArrayList<Int>(newlyAddedStrokes.size)
        val ignoredIndices = HashSet<Int>(generatedAnswerStrokes.size)
        allStrokes.forEachIndexed { idx, s ->
            if (newIdentity.containsKey(s)) recentIndices.add(idx)
            if (genIdentity.containsKey(s)) ignoredIndices.add(idx)
        }
        if (recentIndices.isEmpty()) return null

        val eq = MathEqualsAndCollector.detectRecentEqualsSign(
            allStrokes = features,
            recentStrokeIndices = recentIndices,
            ignoredIndices = ignoredIndices
        ) ?: return null

        Log.d(TAG, "Detected '=' trigger: top=${eq.topStrokeIndex}, bot=${eq.bottomStrokeIndex}, box=[${eq.minX},${eq.minY}..${eq.maxX},${eq.maxY}]")

        val exprFeatures = MathEqualsAndCollector.collectExpressionStrokes(
            allStrokes = features,
            eq = eq,
            excludedIndices = ignoredIndices
        )
        if (exprFeatures.isEmpty()) {
            Log.d(TAG, "No expression strokes collected to the left of '='")
            return null
        }

        val unitH = MathEqualsAndCollector.estimateUnitHeight(features, eq, ignoredIndices)
        Log.d(TAG, "Collected ${exprFeatures.size} expr strokes, unitH=$unitH")

        val tree = MathSpatialTreeParser.buildTree(exprFeatures, unitH)
        val leafRecognizer = LeafInkRecognizer { leafFeatures ->
            recognizeLeafHybrid(allStrokes, leafFeatures)
        }

        val expr = MathSpatialTreeParser.recognizeToExpression(tree, leafRecognizer, unitH)
        if (expr == null) {
            Log.d(TAG, "Spatial tree recognition returned null for tree=$tree")
            return null
        }

        val eval = LocalMathSolver.evaluate(expr)
        if (eval == null) {
            Log.d(TAG, "LocalMathSolver could not evaluate expr='$expr'")
            return null
        }
        Log.d(TAG, "Solved expr='$expr' -> '${eval.formatted}'")

        val targetHeight = (unitH * 1.05f).coerceIn(14f, 110f)
        val anchorX = eq.maxX + targetHeight * 0.35f
        val referenceBrush = allStrokes.getOrNull(eq.bottomStrokeIndex)?.brush
            ?: allStrokes.getOrNull(eq.topStrokeIndex)?.brush
            ?: newlyAddedStrokes.last().brush

        val answerStrokes = VectorMathGlyphRenderer.renderAnswerStrokes(
            text = eval.formatted,
            anchorX = anchorX,
            anchorCenterY = eq.cy,
            targetHeight = targetHeight,
            referenceBrush = referenceBrush,
            isDarkPaper = isDarkPaper
        )
        if (answerStrokes.isEmpty()) {
            Log.d(TAG, "Vector renderer produced 0 strokes for '${eval.formatted}'")
            return null
        }

        return AutoMathSolveResult(
            expression = expr,
            formattedAnswer = eval.formatted,
            answerStrokes = answerStrokes,
            equalsTrigger = eq
        )
    }

    private suspend fun recognizeLeafHybrid(
        allStrokes: List<Stroke>,
        leafFeatures: List<MathStrokeFeature>
    ): List<String> = withContext(Dispatchers.IO) {
        if (leafFeatures.isEmpty()) return@withContext emptyList()

        // Ensure Digital Ink recognizer is warmed up if already downloaded on disk (never blocks on download)
        if (cachedDigitalInkRecognizer == null && !isDownloadingModel.get()) {
            ensureModelReady()
        }

        val inkCandidates = if (cachedDigitalInkRecognizer != null) {
            recognizeLeafWithDigitalInk(allStrokes, leafFeatures)
        } else {
            emptyList()
        }

        val inkBest = if (inkCandidates.isNotEmpty()) {
            MathCandidateRanker.pickBestLeafText(inkCandidates, leafFeatures)
        } else {
            null
        }

        val isPureOperatorLeaf = leafFeatures.size <= 2 && inkBest in setOf("+", "-", "*")
        val needsOcrFallback = inkCandidates.isEmpty() ||
            inkBest == null ||
            !inkBest.any { it in '0'..'9' } ||
            (!isPureOperatorLeaf && LocalMathSolver.evaluate(inkBest) == null)

        if (!needsOcrFallback) {
            Log.d(TAG, "Leaf DigitalInk candidates=$inkCandidates -> best='$inkBest'")
            return@withContext inkCandidates
        }

        val ocrCandidates = recognizeLeafWithBundledOcr(allStrokes, leafFeatures)
        val merged = (inkCandidates + ocrCandidates).distinct()
        Log.d(TAG, "Leaf hybrid ink=$inkCandidates ocr=$ocrCandidates -> merged=$merged")
        merged
    }

    private fun recognizeLeafWithDigitalInk(
        allStrokes: List<Stroke>,
        leafFeatures: List<MathStrokeFeature>
    ): List<String> {
        val recognizer = cachedDigitalInkRecognizer ?: return emptyList()
        return try {
            // Preserve chronological drawing order for accurate stroke dynamics
            val ordered = leafFeatures.sortedBy { it.index }
            val minX = ordered.minOf { it.minX }
            val minY = ordered.minOf { it.minY }
            val maxX = ordered.maxOf { it.maxX }
            val maxY = ordered.maxOf { it.maxY }
            val width = (maxX - minX).coerceAtLeast(8f)
            val height = (maxY - minY).coerceAtLeast(8f)
            val inkScale = (100f / height).coerceIn(1.0f, 6.0f)

            val inkBuilder = Ink.builder()
            val temp = StrokeInput()
            var syntheticTime = 0L

            for (feat in ordered) {
                val stroke = allStrokes.getOrNull(feat.index) ?: continue
                val inputs = stroke.inputs
                if (inputs.size <= 0) continue

                val strokeBuilder = Ink.Stroke.builder()
                for (i in 0 until inputs.size) {
                    inputs.populate(i, temp)
                    syntheticTime += 10L
                    strokeBuilder.addPoint(
                        Ink.Point.create(
                            (temp.x - minX) * inkScale + 12f,
                            (temp.y - minY) * inkScale + 12f,
                            syntheticTime
                        )
                    )
                }
                syntheticTime += 50L
                inkBuilder.addStroke(strokeBuilder.build())
            }

            val context = RecognitionContext.builder()
                .setWritingArea(WritingArea(width * inkScale + 24f, height * inkScale + 24f))
                .setPreContext("")
                .build()

            val result = Tasks.await(recognizer.recognize(inkBuilder.build(), context))
            result.candidates.take(8).map { it.text }
        } catch (e: Exception) {
            Log.w(TAG, "DigitalInk leaf recognition failed (will fallback to bundled OCR): ${e.message}", e)
            scheduleModelRepair()
            emptyList()
        }
    }

    private fun recognizeLeafWithBundledOcr(
        allStrokes: List<Stroke>,
        leafFeatures: List<MathStrokeFeature>
    ): List<String> {
        val ocrClient = getOrInitOcrRecognizer() ?: return emptyList()
        val ordered = leafFeatures.sortedBy { it.index }
        val minX = ordered.minOf { it.minX }
        val minY = ordered.minOf { it.minY }
        val maxX = ordered.maxOf { it.maxX }
        val maxY = ordered.maxOf { it.maxY }
        val worldW = (maxX - minX).coerceAtLeast(8f)
        val worldH = (maxY - minY).coerceAtLeast(8f)

        var scale = (140f / worldH).coerceIn(1.0f, 8.0f)
        if (worldW * scale > 840f) {
            scale = min(scale, 840f / worldW)
        }
        if (worldH * scale > 300f) {
            scale = min(scale, 300f / worldH)
        }
        val scaledW = worldW * scale
        val scaledH = worldH * scale
        val pad = max(36f, scaledH * 0.45f)
        val bmpW = (scaledW + pad * 2f).roundToInt().coerceIn(64, 960)
        val bmpH = (scaledH + pad * 2f).roundToInt().coerceIn(64, 400)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)

            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                style = Paint.Style.STROKE
                strokeWidth = max(5f, scaledH * 0.085f)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                style = Paint.Style.FILL
            }

            val temp = StrokeInput()
            val path = Path()
            for (feat in ordered) {
                val stroke = allStrokes.getOrNull(feat.index) ?: continue
                val inputs = stroke.inputs
                val count = inputs.size
                if (count <= 0) continue

                if (count == 1) {
                    inputs.populate(0, temp)
                    val cx = (temp.x - minX) * scale + pad
                    val cy = (temp.y - minY) * scale + pad
                    canvas.drawCircle(cx, cy, strokePaint.strokeWidth * 0.6f, dotPaint)
                    continue
                }

                path.reset()
                for (i in 0 until count) {
                    inputs.populate(i, temp)
                    val px = (temp.x - minX) * scale + pad
                    val py = (temp.y - minY) * scale + pad
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                canvas.drawPath(path, strokePaint)
            }

            val visionText = Tasks.await(ocrClient.process(InputImage.fromBitmap(bitmap, 0)))
            val candidates = LinkedHashSet<String>()
            val joined = visionText.text.replace('\n', ' ').trim()
            if (joined.isNotBlank()) candidates.add(joined)
            for (block in visionText.textBlocks) {
                val bt = block.text.replace('\n', ' ').trim()
                if (bt.isNotBlank()) candidates.add(bt)
                for (line in block.lines) {
                    val lt = line.text.trim()
                    if (lt.isNotBlank()) candidates.add(lt)
                }
            }
            candidates.toList()
        } catch (e: Exception) {
            Log.w(TAG, "Bundled OCR leaf recognition failed: ${e.message}", e)
            emptyList()
        } finally {
            bitmap.recycle()
        }
    }
}
