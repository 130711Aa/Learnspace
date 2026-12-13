package com.lernspace.app.ui.workspace

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import com.lernspace.app.core.mimolab.MimoLabActiveSession
import com.lernspace.app.ui.mimolab.components.MimoFloatingSimWindow
import com.lernspace.app.ui.workspace.document.DocPageSetup
import com.lernspace.app.ui.workspace.document.DocxDocumentCodec
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.ink.brush.Brush
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.compose.createWithComposeColor
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.lernspace.app.R
import com.lernspace.app.core.ai.GeminiApiClient
import com.lernspace.app.core.ai.HandwrittenNoteRecognizer
import com.lernspace.app.core.ai.PageSearchIndex
import com.lernspace.app.core.ai.SearchableTextSegment
import com.lernspace.app.core.document.DocumentToPdfConverter
import com.lernspace.app.core.math.MathPlotHelper
import com.lernspace.app.core.audio.NoteAudioController
import com.lernspace.app.ui.workspace.components.AudioLectureBar
import com.lernspace.app.data.local.AcademicDatabaseManager
import com.lernspace.app.data.local.NoteStorageManager
import com.lernspace.app.data.local.NoteThumbnailCache
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.ui.components.DrawingSurface
import com.lernspace.app.ui.components.SharedStrokeBoundsCache
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.components.BringBackwardIcon
import com.lernspace.app.ui.workspace.components.BringForwardIcon
import com.lernspace.app.ui.workspace.components.DraggableImage
import com.lernspace.app.ui.workspace.components.computeSteppedZIndex
import com.lernspace.app.ui.workspace.components.FreehandImageCropDialog
import com.lernspace.app.ui.workspace.components.LockedImageBadge
import com.lernspace.app.ui.workspace.components.DraggableTextBox
import com.lernspace.app.ui.workspace.components.FloatingGraphWindow
import com.lernspace.app.ui.workspace.components.InteractiveGraphModule
import com.lernspace.app.ui.math3d.Math3DLabScreen
import com.lernspace.app.ui.workspace.components.MarkdownLatexContent
import com.lernspace.app.ui.workspace.components.GoodnotesDocumentTabsBar
import com.lernspace.app.ui.workspace.cover.CoverPalette
import com.lernspace.app.ui.workspace.cover.CoverStyle
import com.lernspace.app.ui.workspace.cover.NotebookCoverCanvas
import com.lernspace.app.ui.workspace.components.AddPagePosition
import com.lernspace.app.ui.workspace.components.GoodnotesNavigationBar
import com.lernspace.app.ui.workspace.components.GoodnotesFloatingToolOverlay
import com.lernspace.app.ui.workspace.components.PaperBackground
import com.lernspace.app.ui.workspace.document.DocumentEditorViewport
import com.lernspace.app.ui.workspace.ai.AiAssistantSidePanel
import com.lernspace.app.ui.workspace.ai.AiQuickAction
import com.lernspace.app.ui.workspace.ai.PageCaptureHelper
import com.lernspace.app.ui.workspace.ai.PendingMimoImagePrompt
import com.lernspace.app.ui.workspace.elements.ElementStampManager
import com.lernspace.app.ui.workspace.elements.ElementsLibraryDialog
import com.lernspace.app.ui.workspace.elements.SaveElementDialog
import com.lernspace.app.ui.workspace.ruler.InteractiveRulerOverlay
import com.lernspace.app.ui.workspace.ruler.RulerGeometry
import com.lernspace.app.ui.workspace.ruler.RulerState
import com.lernspace.app.data.repository.FlashcardDeckUi
import com.lernspace.app.data.repository.FlashcardUi
import com.lernspace.app.ui.workspace.lasso.LassoHelper
import com.lernspace.app.ui.workspace.lasso.LassoSelectionState
import com.lernspace.app.ui.workspace.model.*
import com.lernspace.app.ui.workspace.pdf.PdfNoteHelper
import com.lernspace.app.ui.workspace.shape.ShapeRecognizer
import com.lernspace.app.ui.workspace.gesture.ScribbleEraseRecognizer
import com.lernspace.app.ui.workspace.gesture.StrokeSmoother
import com.lernspace.app.ui.workspace.mathnotes.InstantMathNotesEngine
import com.lernspace.app.data.local.AppLanguage
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.core.i18n.l10n
import com.lernspace.app.ui.workspace.redpen.RedPenAiAnalyzer
import com.lernspace.app.ui.workspace.redpen.RedPenLineBadgesOverlay
import com.lernspace.app.ui.workspace.redpen.RedPenLineClusterer
import com.lernspace.app.ui.workspace.redpen.RedPenMarkupLayer
import com.lernspace.app.ui.workspace.redpen.RedPenSession
import com.lernspace.app.ui.workspace.redpen.RedPenSnapshotRenderer
import com.lernspace.app.ui.workspace.redpen.RedPenTutorCard
import com.lernspace.app.data.local.EraserMode
import com.lernspace.app.data.local.Handedness
import com.lernspace.app.data.local.TouchInputMode
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.StrokeInput
import java.util.WeakHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt


// ─────────────────────────────────────────────────────────────────────────────
// HELPER: Detect if stroke points were held stationary at the end (hold-to-refine)
// ─────────────────────────────────────────────────────────────────────────────
private fun isStrokeHoldAtEnd(
    stroke: Stroke,
    currentScale: Float,
    customThresholdMs: Long? = null
): Boolean {
    val threshold = customThresholdMs ?: AppSettingsManager.shapeSensitivity.thresholdMs
    if (threshold == Long.MAX_VALUE) return false

    val inputs = stroke.inputs
    val count = inputs.size
    if (count < 8) return false
    val temp = androidx.ink.strokes.StrokeInput()
    inputs.populate(count - 1, temp)
    val endX = temp.x
    val endY = temp.y
    val endT = temp.elapsedTimeMillis

    val maxJiggleDistance = maxOf(18f, 32f / currentScale)
    var stationaryStartTime = endT
    for (i in count - 2 downTo 0) {
        inputs.populate(i, temp)
        val d = kotlin.math.hypot(temp.x - endX, temp.y - endY)
        if (d > maxJiggleDistance) {
            stationaryStartTime = temp.elapsedTimeMillis
            break
        }
    }
    return (endT - stationaryStartTime) >= threshold
}


// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: NotePaneViewport (Clean Full-Height Canvas Viewport)
// ─────────────────────────────────────────────────────────────────────────────
private fun cleanLatexFormula(raw: String): String {
    var text = raw.trim()
    if (text.startsWith("```latex")) text = text.removePrefix("```latex").trim()
    else if (text.startsWith("```tex")) text = text.removePrefix("```tex").trim()
    else if (text.startsWith("```")) text = text.removePrefix("```").trim()
    if (text.endsWith("```")) text = text.removeSuffix("```").trim()

    if (text.startsWith("$$") && text.endsWith("$$") && text.length >= 4) {
        text = text.substring(2, text.length - 2).trim()
    } else if (text.startsWith("$") && text.endsWith("$") && text.length >= 2) {
        text = text.substring(1, text.length - 1).trim()
    }
    return text.trim()
}

private fun formatLatexForCanvas(raw: String): String {
    val clean = cleanLatexFormula(raw)
    val stripped = clean.removePrefix("$$").removeSuffix("$$").removePrefix("$").removeSuffix("$").trim()
    return "$$\n$stripped\n$$"
}

private fun isPlottable3DEquation(raw: String): Boolean {
    val cleaned = cleanLatexFormula(raw).trim()
    if (cleaned.isEmpty()) return false
    if (MathPlotHelper.isPlottableFunction(cleaned)) return true
    val lower = cleaned.lowercase()
    val hasVar = lower.contains("x") || lower.contains("y") || lower.contains("z")
    val hasOp = lower.contains("=") || lower.contains("^") || lower.contains("+") ||
        lower.contains("-") || lower.contains("*") || lower.contains("/") ||
        lower.contains("sin") || lower.contains("cos") || lower.contains("tan") ||
        lower.contains("sqrt") || lower.contains("\\frac")
    return hasVar && hasOp
}

private enum class LassoAiMode(val label: String) {
    AI_TUTOR("AI Tutor"),
    FORMULA("Ubah ke Rumus"),
    CHECK("Cek Jawaban"),
    PRACTICE("Soal Serupa")
}

@Composable
internal fun NotePaneViewport(
    state: NotePaneState,
    isActive: Boolean,
    activeTool: NoteTool,
    currentBrush: Brush,
    selectedColor: Color,
    selectedThickness: Float,
    selectedShapeType: GeometricShapeType,
    isPageSidebarOpen: Boolean = false,
    onTogglePageSidebar: () -> Unit = {},
    isRightToolBarOccupied: Boolean = false,
    zoomBoxToggleCount: Int = 0,
    isReadOnlyMode: Boolean = false,
    onActivate: () -> Unit,
    onOpenGraph: (String) -> Unit = {},
    onOpen3DLab: (String?) -> Unit = {},
    onOpenInBrowser: (String) -> Unit = {},
    rulerState: RulerState = RulerState(),
    onUpdateRulerState: (RulerState) -> Unit = {},
    onAutoSelectPen: () -> Unit = { AppSettingsManager.updateActiveTool(NoteTool.PEN) },
    audioRecordingElapsedMsProvider: () -> Long = { -1L },
    isAudioSyncTapMode: Boolean = false,
    isAudioPlaybackHighlightActive: Boolean = false,
    audioPlaybackPositionMsProvider: () -> Int = { 0 },
    onSeekAudioToTimestamp: (Long) -> Unit = {},
    onSendLassoToMimo: (PendingMimoImagePrompt) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboard = LocalClipboardManager.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    var showDeletePageDialog by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var isZoomLocked by remember(state.note.id) { mutableStateOf(false) }
    val latestIsZoomLocked by rememberUpdatedState(isZoomLocked)
    var showLassoAiDialog by remember { mutableStateOf(false) }
    var isAskingLassoAi by remember { mutableStateOf(false) }
    var lassoAiJob by remember { mutableStateOf<Job?>(null) }
    var lassoAiResponse by remember { mutableStateOf<String?>(null) }
    var lassoAiError by remember { mutableStateOf<String?>(null) }
    var lassoAiCustomPrompt by remember { mutableStateOf("") }
    var autoMathJob by remember { mutableStateOf<Job?>(null) }
    val claimedEqualsPairs = remember(state.note.id, state.currentPageIndex) {
        mutableListOf<Pair<Stroke, Stroke>>()
    }

    LaunchedEffect(Unit) {
        InstantMathNotesEngine.ensureModelReady()
    }

    val triggerAutoMathCheck: (List<Stroke>) -> Unit = { addedStrokes ->
        if (AppSettingsManager.isAutoMathNotesEnabled && activeTool == NoteTool.PEN && addedStrokes.isNotEmpty()) {
            autoMathJob?.cancel()
            autoMathJob = coroutineScope.launch {
                delay(320L)
                val pageAtStart = state.currentPageIndex
                val snapshotStrokes = state.strokes.toList()
                val generatedSet = state.autoMathGeneratedStrokes.keys.toSet()
                val eqPair = InstantMathNotesEngine.detectEqualsPair(
                    allStrokes = snapshotStrokes,
                    newlyAddedStrokes = addedStrokes,
                    generatedAnswerStrokes = generatedSet
                ) ?: return@launch

                if (claimedEqualsPairs.any { (a, b) ->
                        (a === eqPair.first && b === eqPair.second) || (a === eqPair.second && b === eqPair.first)
                    }
                ) {
                    return@launch
                }
                claimedEqualsPairs.add(eqPair)

                coroutineScope.launch {
                    var solved = false
                    try {
                        val res = InstantMathNotesEngine.trySolveAfterStroke(
                            allStrokes = snapshotStrokes,
                            newlyAddedStrokes = addedStrokes,
                            generatedAnswerStrokes = generatedSet,
                            isDarkPaper = state.isDarkPaper
                        ) ?: return@launch

                        if (state.currentPageIndex == pageAtStart &&
                            addedStrokes.all { s -> state.strokes.any { it === s } }
                        ) {
                            solved = true
                            state.pushUndoSnapshot()
                            for (ansStroke in res.answerStrokes) {
                                if (state.currentPageIndex != pageAtStart) break
                                state.autoMathGeneratedStrokes[ansStroke] = true
                                state.strokes.add(ansStroke)
                                delay(26L)
                            }
                            try {
                                view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                            } catch (_: Exception) {}
                            state.saveActivePageData()
                        }
                    } finally {
                        if (!solved) {
                            claimedEqualsPairs.removeAll { (a, b) ->
                                (a === eqPair.first && b === eqPair.second) || (a === eqPair.second && b === eqPair.first)
                            }
                        }
                    }
                }
            }
        }
    }
    var lassoAiMode by remember { mutableStateOf(LassoAiMode.AI_TUTOR) }
    var showSaveElementDialog by remember { mutableStateOf(false) }
    var redPenJob by remember(state.note.id) { mutableStateOf<Job?>(null) }
    var isRedPenMinimized by remember(state.note.id) { mutableStateOf(false) }
    var lastRedPenBounds by remember(state.note.id) { mutableStateOf<Rect?>(null) }

    DisposableEffect(state.note.id) {
        onDispose {
            redPenJob?.cancel()
        }
    }

    val triggerLassoAi: (LassoSelectionState, String, LassoAiMode) -> Unit = { sel, customQuestion, mode ->
        val routeToMimo = mode != LassoAiMode.FORMULA
        lassoAiMode = mode
        if (routeToMimo) {
            showLassoAiDialog = false
        } else {
            showLassoAiDialog = true
            lassoAiResponse = null
            lassoAiError = null
        }
        val darkPaperBg = if (state.isDarkPaper) android.graphics.Color.rgb(30, 30, 38) else android.graphics.Color.WHITE
        val rendererSnapshot = state.canvasStrokeRenderer

        val effectiveStrokes = if (sel.selectedStrokes.isNotEmpty()) {
            sel.selectedStrokes.toList()
        } else {
            state.strokes.filter { LassoHelper.isStrokeInBounds(it, sel.bounds) }
        }

        val effectiveImages = if (sel.selectedImages.isNotEmpty()) {
            sel.selectedImages.toList()
        } else {
            state.imageElements.filter { img ->
                val imgRect = Rect(img.x, img.y, img.x + img.width, img.y + img.height)
                imgRect.overlaps(sel.bounds) || (sel.lassoPolygon.isNotEmpty() && LassoHelper.isImageSelected(img, sel.lassoPolygon))
            }
        }

        if (!GeminiApiClient.isConfigured()) {
            isAskingLassoAi = false
            if (routeToMimo) {
                android.widget.Toast.makeText(context, "Layanan Learnspace Cloud AI sedang tidak tersedia. Periksa koneksi internet kamu.", android.widget.Toast.LENGTH_SHORT).show()
            } else {
                lassoAiError = "Layanan Learnspace Cloud AI sedang tidak tersedia. Periksa koneksi internet kamu lalu coba lagi."
            }
        } else {
            isAskingLassoAi = !routeToMimo
            val strokesSnapshot = effectiveStrokes
            val textSnippets = sel.selectedTextBoxes.mapNotNull { it.text.trim().takeIf { t -> t.isNotEmpty() } }
            val imageBitmapsSrc = effectiveImages.map { it.bitmap }

            lassoAiJob?.cancel()
            lassoAiJob = coroutineScope.launch {
                val sendBitmaps = mutableListOf<android.graphics.Bitmap>()
                val bitmapsToRecycle = mutableListOf<android.graphics.Bitmap>()
                var handedOffToMimo = false
                try {
                    withContext(Dispatchers.Default) {
                        // 1. Ekstraksi area PDF jika sedang di mode PDF atau isRegionCapture
                        if (state.canvasType == NoteCanvasType.PDF_DOCUMENT || sel.isRegionCapture) {
                            val pdfImageBitmap = state.pdfPageBitmap
                            if (pdfImageBitmap != null) {
                                runCatching {
                                    val pdfBmp = pdfImageBitmap.asAndroidBitmap()
                                    if (!pdfBmp.isRecycled) {
                                        val worldW = state.pdfPageWorldWidth.coerceAtLeast(1f)
                                        val worldH = state.pdfPageWorldHeight.coerceAtLeast(1f)
                                        val scaleX = pdfBmp.width.toFloat() / worldW
                                        val scaleY = pdfBmp.height.toFloat() / worldH

                                        val leftPx = (sel.bounds.left * scaleX).roundToInt().coerceIn(0, pdfBmp.width - 1)
                                        val topPx = (sel.bounds.top * scaleY).roundToInt().coerceIn(0, pdfBmp.height - 1)
                                        val rightPx = (sel.bounds.right * scaleX).roundToInt().coerceIn(leftPx + 1, pdfBmp.width)
                                        val bottomPx = (sel.bounds.bottom * scaleY).roundToInt().coerceIn(topPx + 1, pdfBmp.height)

                                        val cropW = rightPx - leftPx
                                        val cropH = bottomPx - topPx

                                        if (cropW > 4 && cropH > 4) {
                                            val croppedBmp = android.graphics.Bitmap.createBitmap(pdfBmp, leftPx, topPx, cropW, cropH)
                                            val strokesToDraw = if (strokesSnapshot.isNotEmpty()) strokesSnapshot else {
                                                state.strokes.filter { LassoHelper.isStrokeInBounds(it, sel.bounds) }
                                            }
                                            if (strokesToDraw.isNotEmpty() && rendererSnapshot != null) {
                                                val compositeBmp = croppedBmp.copy(android.graphics.Bitmap.Config.ARGB_8888, true)
                                                val cCanvas = android.graphics.Canvas(compositeBmp)
                                                val matrix = android.graphics.Matrix().apply {
                                                    postTranslate(-sel.bounds.left, -sel.bounds.top)
                                                    postScale(scaleX, scaleY)
                                                }
                                                for (st in strokesToDraw) {
                                                    rendererSnapshot.draw(cCanvas, st, matrix)
                                                }
                                                val maxSide = maxOf(compositeBmp.width, compositeBmp.height)
                                                if (maxSide > 1024) {
                                                    val downscale = 1024f / maxSide
                                                    val scaled = android.graphics.Bitmap.createScaledBitmap(
                                                        compositeBmp,
                                                        (compositeBmp.width * downscale).roundToInt().coerceAtLeast(1),
                                                        (compositeBmp.height * downscale).roundToInt().coerceAtLeast(1),
                                                        true
                                                    )
                                                    sendBitmaps.add(scaled)
                                                    bitmapsToRecycle.add(scaled)
                                                    compositeBmp.recycle()
                                                } else {
                                                    sendBitmaps.add(compositeBmp)
                                                    bitmapsToRecycle.add(compositeBmp)
                                                }
                                                if (croppedBmp !== compositeBmp) croppedBmp.recycle()
                                            } else {
                                                val maxSide = maxOf(croppedBmp.width, croppedBmp.height)
                                                if (maxSide > 1024) {
                                                    val downscale = 1024f / maxSide
                                                    val scaled = android.graphics.Bitmap.createScaledBitmap(
                                                        croppedBmp,
                                                        (croppedBmp.width * downscale).roundToInt().coerceAtLeast(1),
                                                        (croppedBmp.height * downscale).roundToInt().coerceAtLeast(1),
                                                        true
                                                    )
                                                    sendBitmaps.add(scaled)
                                                    bitmapsToRecycle.add(scaled)
                                                    croppedBmp.recycle()
                                                } else {
                                                    sendBitmaps.add(croppedBmp)
                                                    bitmapsToRecycle.add(croppedBmp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Ekstraksi gambar ImageElement yang terseleksi (termasuk grafik fungsi)
                        for (img in effectiveImages) {
                            try {
                                val rawBmp = img.bitmap.asAndroidBitmap()
                                if (!rawBmp.isRecycled) {
                                    // Software ARGB_8888 bitmap required for createBitmap and Canvas drawing
                                    val src = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && rawBmp.config == android.graphics.Bitmap.Config.HARDWARE) {
                                        rawBmp.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                                    } else {
                                        rawBmp
                                    } ?: rawBmp

                                    val intersectLeft = maxOf(sel.bounds.left, img.x)
                                    val intersectTop = maxOf(sel.bounds.top, img.y)
                                    val intersectRight = minOf(sel.bounds.right, img.x + img.width)
                                    val intersectBottom = minOf(sel.bounds.bottom, img.y + img.height)

                                    if (intersectRight > intersectLeft && intersectBottom > intersectTop) {
                                        val scaleX = src.width.toFloat() / img.width.coerceAtLeast(1f)
                                        val scaleY = src.height.toFloat() / img.height.coerceAtLeast(1f)
                                        val cropX = ((intersectLeft - img.x) * scaleX).roundToInt().coerceIn(0, maxOf(0, src.width - 1))
                                        val cropY = ((intersectTop - img.y) * scaleY).roundToInt().coerceIn(0, maxOf(0, src.height - 1))
                                        val cropW = ((intersectRight - intersectLeft) * scaleX).roundToInt().coerceIn(1, maxOf(1, src.width - cropX))
                                        val cropH = ((intersectBottom - intersectTop) * scaleY).roundToInt().coerceIn(1, maxOf(1, src.height - cropY))

                                        val croppedImg = android.graphics.Bitmap.createBitmap(src, cropX, cropY, cropW, cropH)
                                        val strokesToDraw = if (strokesSnapshot.isNotEmpty()) strokesSnapshot else {
                                            state.strokes.filter { LassoHelper.isStrokeInBounds(it, sel.bounds) }
                                        }

                                        // Composite any overlapping handwriting / ink directly on top of the image!
                                        if (strokesToDraw.isNotEmpty() && rendererSnapshot != null) {
                                            val compositeBmp = croppedImg.copy(android.graphics.Bitmap.Config.ARGB_8888, true)
                                            val cCanvas = android.graphics.Canvas(compositeBmp)
                                            val matrix = android.graphics.Matrix().apply {
                                                postTranslate(-intersectLeft, -intersectTop)
                                                postScale(scaleX, scaleY)
                                            }
                                            for (st in strokesToDraw) {
                                                rendererSnapshot.draw(cCanvas, st, matrix)
                                            }
                                            val maxSide = maxOf(compositeBmp.width, compositeBmp.height)
                                            if (maxSide > 1024) {
                                                val downscale = 1024f / maxSide
                                                val scaled = android.graphics.Bitmap.createScaledBitmap(
                                                    compositeBmp,
                                                    (compositeBmp.width * downscale).roundToInt().coerceAtLeast(1),
                                                    (compositeBmp.height * downscale).roundToInt().coerceAtLeast(1),
                                                    true
                                                )
                                                sendBitmaps.add(scaled)
                                                bitmapsToRecycle.add(scaled)
                                                compositeBmp.recycle()
                                            } else {
                                                sendBitmaps.add(compositeBmp)
                                                bitmapsToRecycle.add(compositeBmp)
                                            }
                                            if (croppedImg !== compositeBmp) croppedImg.recycle()
                                        } else {
                                            val maxSide = maxOf(croppedImg.width, croppedImg.height)
                                            if (maxSide > 1024) {
                                                val downscale = 1024f / maxSide
                                                val scaled = android.graphics.Bitmap.createScaledBitmap(
                                                    croppedImg,
                                                    (croppedImg.width * downscale).roundToInt().coerceAtLeast(1),
                                                    (croppedImg.height * downscale).roundToInt().coerceAtLeast(1),
                                                    true
                                                )
                                                sendBitmaps.add(scaled)
                                                bitmapsToRecycle.add(scaled)
                                                croppedImg.recycle()
                                            } else {
                                                sendBitmaps.add(croppedImg)
                                                bitmapsToRecycle.add(croppedImg)
                                            }
                                        }
                                    } else {
                                        // If bounds don't strictly intersect (e.g. slight floating point margin), send entire image
                                        val maxSide = maxOf(src.width, src.height)
                                        if (maxSide > 1024) {
                                            val downscale = 1024f / maxSide
                                            val scaled = android.graphics.Bitmap.createScaledBitmap(
                                                src,
                                                (src.width * downscale).roundToInt().coerceAtLeast(1),
                                                (src.height * downscale).roundToInt().coerceAtLeast(1),
                                                true
                                            )
                                            sendBitmaps.add(scaled)
                                            bitmapsToRecycle.add(scaled)
                                        } else {
                                            val copyBmp = src.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
                                            sendBitmaps.add(copyBmp)
                                            bitmapsToRecycle.add(copyBmp)
                                        }
                                    }
                                    if (src !== rawBmp) {
                                        bitmapsToRecycle.add(src)
                                    }
                                }
                            } catch (e: Exception) {
                                android.util.Log.e("LassoAI", "Error extracting image: ${e.message}", e)
                            }
                        }

                        // 3. Jika bukan dari PDF/Gambar atau belum ada bitmap, render strokes biasa jika ada
                        if (strokesSnapshot.isNotEmpty() && sendBitmaps.isEmpty()) {
                            HandwrittenNoteRecognizer.renderStrokesToBitmap(
                                strokes = strokesSnapshot,
                                renderer = rendererSnapshot,
                                maxDim = 720,
                                backgroundColor = darkPaperBg
                            )?.let {
                                sendBitmaps.add(it)
                                bitmapsToRecycle.add(it)
                            }
                        }
                    }

                    if (sendBitmaps.isEmpty() && textSnippets.isEmpty()) {
                        isAskingLassoAi = false
                        if (routeToMimo) {
                            android.widget.Toast.makeText(context, "Tidak ada konten yang terdeteksi di area lasso.", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            lassoAiError = "Tidak ada konten tulisan, gambar, atau halaman yang terdeteksi di dalam area lasso."
                        }
                        return@launch
                    }

                    if (routeToMimo) {
                        val displayLabel = buildString {
                            append(
                                when (mode) {
                                    LassoAiMode.AI_TUTOR -> "Bantu jelaskan & selesaikan coretan ini"
                                    LassoAiMode.CHECK -> "Periksa langkah & jawaban di coretan ini"
                                    LassoAiMode.PRACTICE -> "Buatkan 2 soal latihan serupa dari coretan ini"
                                    LassoAiMode.FORMULA -> ""
                                }
                            )
                            if (customQuestion.isNotBlank()) {
                                append(": ").append(customQuestion.trim())
                            }
                        }
                        val mimoPrompt = buildString {
                            if (customQuestion.isNotBlank()) {
                                append(customQuestion.trim()).append("\n\n")
                            } else {
                                when (mode) {
                                    LassoAiMode.AI_TUTOR -> append("Bantu jelaskan dan selesaikan materi/soal pada gambar coretan yang dilingkari ini secara bertahap layaknya AI Tutor, lengkap dengan rumus LaTeX dan **Hasil Akhir:** yang jelas.\n\n")
                                    LassoAiMode.CHECK -> append("Periksa soal, langkah pengerjaan, dan jawaban pada gambar coretan yang dilingkari ini. Nyatakan apakah Benar atau Perlu Diperbaiki, tunjukkan letak kesalahannya jika ada, lalu tulis perbaikannya.\n\n")
                                    LassoAiMode.PRACTICE -> append("Buatkan 2 soal latihan serupa berdasarkan materi/soal pada gambar coretan yang dilingkari ini, lengkap dengan **Kunci Jawaban:** ringkas di akhir.\n\n")
                                    LassoAiMode.FORMULA -> {}
                                }
                            }
                            if (textSnippets.isNotEmpty()) {
                                append("Teks kotak catatan yang ikut terseleksi:\n")
                                textSnippets.forEachIndexed { idx, txt ->
                                    append("${idx + 1}. ").append(txt).append('\n')
                                }
                            }
                        }
                        handedOffToMimo = true
                        state.lassoSelection = null
                        onSendLassoToMimo(
                            PendingMimoImagePrompt(
                                displayLabel = displayLabel,
                                prompt = mimoPrompt.trim(),
                                bitmaps = sendBitmaps.toList()
                            )
                        )
                        return@launch
                    }

                    val sysPrompt = when (mode) {
                        LassoAiMode.AI_TUTOR -> """
                            Kamu adalah AI Tutor akademik yang sabar, cerdas, dan interaktif dalam Bahasa Indonesia.
                            - Jelaskan dan selesaikan soal atau konsep yang dilingkari secara terstruktur dan mendalam layaknya seorang tutor profesional.
                            - Untuk soal hitungan/sains: berikan penjelasan intuitif di setiap langkah pengerjaan, jelaskan konsep dasarnya sebelum rumus perhitungan, lalu akhiri dengan **Hasil Akhir:** yang jelas.
                            - Untuk pertanyaan konsep/teori: jelaskan secara bertahap dengan analogi atau contoh nyata jika relevan.
                            - Gunakan format LaTeX standar (${'$'}...${'$'} untuk sebaris, ${'$'}${'$'}...${'$'}${'$'} untuk persamaan utama) dan Markdown bersih tanpa basa-basi berlebihan.
                        """.trimIndent()
                        LassoAiMode.FORMULA -> """
                            Kamu adalah mesin konversi tulisan tangan ke rumus matematika dan sains (Math & Formula OCR) tingkat tinggi.
                            - Konversikan seluruh tulisan tangan, persamaan, pecahan, integral, matriks, atau notasi matematika/sains yang dilingkari menjadi rumus LaTeX murni yang presisi dan rapi.
                            - HANYA keluarkan rumus dalam blok LaTeX (${'$'}${'$'}...${'$'}${'$'} atau ${'$'}...${'$'}) tanpa sapaan, tanpa kata pengantar/penutup, tanpa langkah penyelesaian, dan tanpa komentar apapun.
                            - Jika terdiri dari beberapa persamaan atau baris, susun menggunakan format align atau baris baru yang rapi.
                        """.trimIndent()
                        LassoAiMode.CHECK -> """
                            Kamu adalah pemeriksa jawaban yang teliti dalam Bahasa Indonesia. Jawab langsung tanpa sapaan atau basa-basi.
                            - Periksa soal dan langkah pengerjaan yang ditulis pengguna pada gambar/catatan.
                            - Nyatakan langsung apakah **Benar** atau **Perlu Diperbaiki**.
                            - Jika ada kesalahan, tunjukkan tepat di langkah mana kelirunya, jelaskan singkat alasannya, lalu tulis perbaikan langkah & **Hasil:** yang benar.
                            - Gunakan LaTeX standar (${'$'}...${'$'} dan ${'$'}${'$'}...${'$'}${'$'}) dan Markdown bersih.
                        """.trimIndent()
                        LassoAiMode.PRACTICE -> """
                            Buat 2 soal latihan serupa dalam Bahasa Indonesia berdasarkan materi/soal yang dilingkari, tanpa sapaan atau basa-basi.
                            - Pertahankan topik dan tingkat kesulitan yang setara dengan variasi angka/kasus baru.
                            - Cantumkan bagian **Kunci Jawaban:** ringkas di bagian paling bawah.
                            - Gunakan LaTeX standar (${'$'}...${'$'} dan ${'$'}${'$'}...${'$'}${'$'}) dan Markdown bersih.
                        """.trimIndent()
                    }

                    val userPrompt = buildString {
                        if (customQuestion.isNotBlank()) {
                            append("Permintaan tambahan: ").append(customQuestion.trim()).append("\n\n")
                        } else {
                            when (mode) {
                                LassoAiMode.AI_TUTOR -> append("Bantu jelaskan dan selesaikan materi/soal yang dilingkari ini sebagai AI Tutor:\n\n")
                                LassoAiMode.FORMULA -> append("Ubah tulisan tangan/notasi matematika yang dilingkari ini menjadi rumus LaTeX murni tanpa teks pengantar:\n\n")
                                LassoAiMode.CHECK -> append("Periksa langkah dan jawaban yang ditulis pada area yang dilingkari ini:\n\n")
                                LassoAiMode.PRACTICE -> append("Buatkan 2 soal latihan serupa beserta kunci jawaban ringkas dari konten yang dilingkari ini:\n\n")
                            }
                        }
                        if (textSnippets.isNotEmpty()) {
                            append("Teks kotak catatan yang ikut terseleksi:\n")
                            textSnippets.forEachIndexed { idx, txt ->
                                append("${idx + 1}. ").append(txt).append('\n')
                            }
                        }
                    }

                    val thinkingBudget = if (mode == LassoAiMode.FORMULA) 0 else 256
                    val result = GeminiApiClient.streamGenerateTextFromImages(
                        systemPrompt = sysPrompt,
                        userPrompt = userPrompt,
                        imageBitmaps = sendBitmaps,
                        thinkingBudget = thinkingBudget
                    ) { partial ->
                        lassoAiResponse = partial
                    }

                    result.fold(
                        onSuccess = { reply ->
                            lassoAiResponse = reply.trim()
                        },
                        onFailure = { err ->
                            lassoAiError = err.message ?: "Gagal menghubungi Learnspace Cloud AI."
                        }
                    )
                } finally {
                    if (handedOffToMimo) {
                        bitmapsToRecycle.filter { bmp -> sendBitmaps.none { it === bmp } }.forEach { if (!it.isRecycled) it.recycle() }
                    } else {
                        bitmapsToRecycle.forEach { if (!it.isRecycled) it.recycle() }
                    }
                    isAskingLassoAi = false
                }
            }
        }
    }

    val triggerRedPenCheck: (
        Rect,
        List<Stroke>?,
        List<TextBoxElement>?,
        List<ImageElement>?,
        LassoSelectionState?
    ) -> Unit = { bounds, explicitStrokes, explicitTextBoxes, explicitImages, fallbackSelection ->
        lastRedPenBounds = bounds
        val expandedBounds = bounds.inflate(40f)
        val effectiveStrokes = explicitStrokes
            ?: state.strokes.filter { LassoHelper.isStrokeInBounds(it, expandedBounds) }
        val effectiveTextBoxes = explicitTextBoxes
            ?: state.textBoxes.filter { tb ->
                tb.text.isNotBlank() &&
                    Rect(tb.x, tb.y, tb.x + tb.width, tb.y + tb.height).overlaps(expandedBounds)
            }
        val effectiveImages = explicitImages
            ?: state.imageElements.filter { img ->
                Rect(img.x, img.y, img.x + img.width, img.y + img.height).overlaps(expandedBounds)
            }

        val clusteredLines = RedPenLineClusterer.clusterSelection(
            strokes = effectiveStrokes,
            textBoxes = effectiveTextBoxes
        )

        if (clusteredLines.isEmpty()) {
            if (fallbackSelection != null) {
                triggerLassoAi(fallbackSelection, "", LassoAiMode.CHECK)
            } else {
                state.redPenError = if (AppSettingsManager.appLanguage == AppLanguage.INDONESIAN) {
                    "Tidak ada coretan atau teks yang terdeteksi di area yang diperiksa."
                } else {
                    "No handwriting or text detected in the checked region."
                }
            }
        } else {
            val prevSnap = state.redPenSession?.snapshotBitmapForMimo
            state.lassoSelection = null
            state.redPenError = null
            state.isCheckingRedPen = true
            isRedPenMinimized = false

            val targetPageIdx = state.currentPageIndex
            val initialSig = HandwrittenNoteRecognizer.computeInkSignature(state.strokes)
            val extraText = effectiveTextBoxes
                .mapNotNull { it.text.trim().takeIf { t -> t.isNotEmpty() } }
                .joinToString("\n")
            val subjectHint = state.subject
            val lang = AppSettingsManager.appLanguage

            redPenJob?.cancel()
            redPenJob = coroutineScope.launch {
                var snapshotBmp: Bitmap? = null
                try {
                    snapshotBmp = withContext(Dispatchers.Default) {
                        RedPenSnapshotRenderer.renderNumberedSnapshot(
                            state = state,
                            selectionBounds = bounds,
                            clusteredLines = clusteredLines,
                            strokes = effectiveStrokes,
                            textBoxes = effectiveTextBoxes,
                            images = effectiveImages
                        )
                    }
                    if (snapshotBmp == null) {
                        state.isCheckingRedPen = false
                        state.redPenError = if (lang == AppLanguage.INDONESIAN) {
                            "Gagal merender pratinjau langkah."
                        } else {
                            "Failed to render step snapshot."
                        }
                        return@launch
                    }

                    val apiResult = GeminiApiClient.analyzeStepsWithRedPen(
                        numberedSnapshot = snapshotBmp,
                        lineCount = clusteredLines.size,
                        subjectHint = subjectHint,
                        language = lang,
                        extraTextContext = extraText
                    )
                    apiResult.fold(
                        onSuccess = { rawJson ->
                            val parsed = RedPenAiAnalyzer.parseResponse(rawJson, clusteredLines, lang)
                            parsed.fold(
                                onSuccess = { res ->
                                    if (prevSnap != null && prevSnap !== snapshotBmp && !prevSnap.isRecycled) {
                                        prevSnap.recycle()
                                    }
                                    state.redPenSession = RedPenSession(
                                        pageIndex = targetPageIdx,
                                        selectionBounds = bounds,
                                        overallVerdict = res.overallVerdict,
                                        summary = res.summary,
                                        annotations = res.annotations,
                                        activeLineNumber = res.defaultActiveLineNumber,
                                        snapshotBitmapForMimo = snapshotBmp,
                                        isRevealingDeeperHint = false,
                                        hasUncheckedEdits = false,
                                        initialInkSignature = initialSig
                                    )
                                    snapshotBmp = null // Ownership transferred to session
                                },
                                onFailure = { err ->
                                    state.redPenError = err.message ?: "Gagal memproses hasil Red Pen."
                                }
                            )
                        },
                        onFailure = { err ->
                            state.redPenError = err.message ?: "Gagal menghubungi Learnspace Cloud AI."
                        }
                    )
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    state.redPenError = e.message ?: "Terjadi kesalahan saat memeriksa langkah."
                } finally {
                    if (snapshotBmp != null && !snapshotBmp!!.isRecycled) {
                        snapshotBmp!!.recycle()
                    }
                    state.isCheckingRedPen = false
                }
            }
        }
    }

    val relinkPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { pickedUri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    pickedUri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}

            coroutineScope.launch {
                val savedUri = withContext(Dispatchers.IO) {
                    val rawName = DocumentToPdfConverter.getFileName(context, pickedUri)
                    val mime = context.contentResolver.getType(pickedUri)
                    if (DocumentToPdfConverter.isPdf(rawName, mime)) {
                        NoteStorageManager.copyPdfToInternal(context, pickedUri, state.note.id) ?: pickedUri.toString()
                    } else {
                        val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
                        val pdfsDir = File(notesDir, "pdfs").apply { if (!exists()) mkdirs() }
                        val targetFile = File(pdfsDir, "${state.note.id}.pdf")
                        val conv = DocumentToPdfConverter.convertDocumentToPdf(context, pickedUri, targetFile)
                        if (conv.isSuccess) {
                            Uri.fromFile(targetFile).toString()
                        } else {
                            NoteStorageManager.copyPdfToInternal(context, pickedUri, state.note.id) ?: pickedUri.toString()
                        }
                    }
                }
                val pageCount = withContext(Dispatchers.IO) {
                    PdfNoteHelper.getPdfPageCount(context, Uri.parse(savedUri))
                }
                state.note.pdfUri = savedUri
                state.note.pdfTotalPages = maxOf(1, pageCount)
                state.totalPages = state.note.pdfTotalPages
                PdfNoteHelper.invalidatePdfCache(savedUri)
                AcademicDatabaseManager.persistNote(state.note, immediate = true)
                state.pdfLoadFailed = false
                state.loadPdfPage()
                withContext(Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Dokumen berhasil dipulihkan & tersimpan permanen!", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Dynamic Viewport Vector Tile Renderer: keeps PDF text & diagrams razor-sharp at every zoom level
    LaunchedEffect(
        state.note.id,
        state.canvasType,
        state.note.pdfUri,
        state.currentPageIndex,
        state.pdfPageBitmap,
        viewportSize
    ) {
        if (state.canvasType != NoteCanvasType.PDF_DOCUMENT) return@LaunchedEffect
        val pdfUriStr = state.note.pdfUri ?: return@LaunchedEffect
        if (state.pdfPageBitmap == null || viewportSize.width <= 0 || viewportSize.height <= 0) return@LaunchedEffect

        snapshotFlow { Triple(state.scale, state.panX, state.panY) }
            .collectLatest { (currentScale, currentPanX, currentPanY) ->
                delay(90)

                val pageIdx = state.currentPageIndex
                val vpW = viewportSize.width.toFloat()
                val vpH = viewportSize.height.toFloat()
                val worldW = state.pdfPageWorldWidth
                val worldH = state.pdfPageWorldHeight

                val visLeft = -currentPanX / currentScale
                val visTop = -currentPanY / currentScale
                val visRight = (vpW - currentPanX) / currentScale
                val visBottom = (vpH - currentPanY) / currentScale

                val marginW = (visRight - visLeft) * 0.15f
                val marginH = (visBottom - visTop) * 0.15f

                val tileLeft = (visLeft - marginW).coerceIn(0f, worldW)
                val tileTop = (visTop - marginH).coerceIn(0f, worldH)
                val tileRight = (visRight + marginW).coerceIn(0f, worldW)
                val tileBottom = (visBottom + marginH).coerceIn(0f, worldH)

                val tileWorldW = tileRight - tileLeft
                val tileWorldH = tileBottom - tileTop
                if (tileWorldW <= 1f || tileWorldH <= 1f) return@collectLatest

                var bmpW = (tileWorldW * currentScale).roundToInt().coerceAtLeast(1)
                var bmpH = (tileWorldH * currentScale).roundToInt().coerceAtLeast(1)
                val maxTileDim = 2400
                if (bmpW > maxTileDim || bmpH > maxTileDim) {
                    val down = minOf(maxTileDim.toFloat() / bmpW, maxTileDim.toFloat() / bmpH)
                    bmpW = (bmpW * down).roundToInt().coerceAtLeast(1)
                    bmpH = (bmpH * down).roundToInt().coerceAtLeast(1)
                }

                val rendered = withContext(Dispatchers.IO) {
                    PdfNoteHelper.renderPdfRegion(
                        context = context,
                        uri = Uri.parse(pdfUriStr),
                        pageIndex = pageIdx,
                        worldLeft = tileLeft,
                        worldTop = tileTop,
                        worldRight = tileRight,
                        worldBottom = tileBottom,
                        targetWidth = bmpW,
                        targetHeight = bmpH
                    )
                }
                if (rendered != null && state.currentPageIndex == pageIdx) {
                    state.pdfTile = PdfRenderedTile(
                        pageIndex = pageIdx,
                        bitmap = rendered.asImageBitmap(),
                        worldLeft = tileLeft,
                        worldTop = tileTop,
                        worldRight = tileRight,
                        worldBottom = tileBottom,
                        renderedScale = currentScale
                    )
                }
            }
    }

    var lastStylusActivityMs by remember(state.note.id) { mutableLongStateOf(0L) }
    val shouldRejectFloatingTouch = remember(state.note.id) {
        { System.currentTimeMillis() - lastStylusActivityMs < 850L }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            // Track stylus activity (touch + hover) across the entire pane for palm rejection on floating bars,
            // and auto-activate pane on press.
            .pointerInput(state.note.id) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        if (event.changes.any { it.type == PointerType.Stylus || it.type == PointerType.Eraser }) {
                            lastStylusActivityMs = System.currentTimeMillis()
                        }
                        if (event.type == PointerEventType.Press) {
                            onActivate()
                        }
                    }
                }
            }
    ) {
        val isFingerDrawing = AppSettingsManager.touchInputMode == TouchInputMode.FINGER_AND_STYLUS
        var transformGeneration by remember { mutableIntStateOf(0) }
        var lastTransformTime by remember { mutableLongStateOf(0L) }
        var selectedShapeStroke by remember(state.note.id, state.currentPageIndex) { mutableStateOf<Stroke?>(null) }
        var selectedConnectorBinding by remember(state.note.id, state.currentPageIndex) { mutableStateOf<ConnectorBinding?>(null) }

        val trySelectDiagramElement: (Offset) -> Boolean = { worldPt ->
            val connHit = ShapeRecognizer.findConnectorAt(
                worldPt = worldPt,
                bindings = state.connectorBindings,
                hitRadius = 28f / state.scale.coerceAtLeast(0.25f)
            )
            if (connHit != null) {
                state.deselectAll()
                selectedShapeStroke = null
                selectedConnectorBinding = connHit
                true
            } else {
                val shapeHit = ShapeRecognizer.findClosedShapeStrokeAt(
                    worldPt = worldPt,
                    strokes = state.strokes,
                    bindings = state.connectorBindings,
                    hitPad = 18f / state.scale.coerceAtLeast(0.25f)
                )
                if (shapeHit != null) {
                    state.deselectAll()
                    selectedConnectorBinding = null
                    selectedShapeStroke = shapeHit.first
                    true
                } else {
                    selectedShapeStroke = null
                    selectedConnectorBinding = null
                    false
                }
            }
        }

        // ── 1. Pan & Zoom Gesture Detector (Stylus-Only or Hand-Touch Mode) ──
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .onSizeChanged {
                    viewportSize = it
                    state.lastViewportSize = it
                }
                .pointerInput(state.note.id, isFingerDrawing, activeTool) {
                    awaitEachGesture {
                        val down = awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)

                        fun isPointInRotatedBox(
                            wx: Float,
                            wy: Float,
                            ex: Float,
                            ey: Float,
                            ew: Float,
                            eh: Float,
                            rotDeg: Float,
                            pad: Float,
                            rightPad: Float
                        ): Boolean {
                            val cx = ex + ew * 0.5f
                            val cy = ey + eh * 0.5f
                            val dx = wx - cx
                            val dy = wy - cy
                            val lx: Float
                            val ly: Float
                            if (rotDeg == 0f) {
                                lx = dx
                                ly = dy
                            } else {
                                val rad = Math.toRadians(-rotDeg.toDouble())
                                val c = kotlin.math.cos(rad).toFloat()
                                val s = kotlin.math.sin(rad).toFloat()
                                lx = dx * c - dy * s
                                ly = dx * s + dy * c
                            }
                            return lx in (-ew * 0.5f - pad)..(ew * 0.5f + rightPad) &&
                                ly in (-eh * 0.5f - pad)..(eh * 0.5f + pad)
                        }

                        fun isHittingPlacedElement(screenPos: Offset): Boolean {
                            val worldDownX = (screenPos.x - state.panX) / state.scale
                            val worldDownY = (screenPos.y - state.panY) / state.scale
                            return state.textBoxes.any { tb ->
                                val bodyPad = if (tb.isSelected) with(density) { 28.dp.toPx() } / state.scale else 8f / state.scale
                                val rightPad = if (tb.isSelected) with(density) { 64.dp.toPx() } / state.scale else 8f / state.scale
                                val hitBody = isPointInRotatedBox(
                                    worldDownX, worldDownY,
                                    tb.x, tb.y, tb.width, tb.height, tb.rotationDegrees,
                                    bodyPad, rightPad
                                )
                                val hitTopPill = if (tb.isSelected) {
                                    val rad = Math.toRadians(tb.rotationDegrees.toDouble())
                                    val extraTop = ((kotlin.math.abs(kotlin.math.sin(rad)) * tb.width +
                                        kotlin.math.abs(kotlin.math.cos(rad)) * tb.height - tb.height) / 2.0)
                                        .toFloat().coerceAtLeast(0f)
                                    val pillHeight = with(density) { 76.dp.toPx() } / state.scale + extraTop
                                    val pillHalfWidth = with(density) { (if (tb.stickyColorArgb != null) 245.dp else 185.dp).toPx() } / state.scale
                                    val centerX = tb.x + tb.width / 2f
                                    worldDownX in (centerX - pillHalfWidth)..(centerX + pillHalfWidth) &&
                                        worldDownY in (tb.y - pillHeight)..tb.y
                                } else false
                                hitBody || hitTopPill
                            } || state.imageElements.any { img ->
                                if (activeTool == NoteTool.IMAGE || img.isSelected || !img.isLocked) {
                                    val pad = if (img.isSelected) with(density) { 28.dp.toPx() } / state.scale else 16f / state.scale
                                    val rightPad = if (img.isSelected) with(density) { 64.dp.toPx() } / state.scale else 16f / state.scale
                                    val hitBody = isPointInRotatedBox(
                                        worldDownX, worldDownY,
                                        img.x, img.y, img.width, img.height, img.rotationDegrees,
                                        pad, rightPad
                                    )
                                    val hitTopPill = if (img.isSelected) {
                                        val rad = Math.toRadians(img.rotationDegrees.toDouble())
                                        val extraTop = ((kotlin.math.abs(kotlin.math.sin(rad)) * img.width +
                                            kotlin.math.abs(kotlin.math.cos(rad)) * img.height - img.height) / 2.0)
                                            .toFloat().coerceAtLeast(0f)
                                        val pillHeight = with(density) { 76.dp.toPx() } / state.scale + extraTop
                                        val pillHalfWidth = with(density) { 185.dp.toPx() } / state.scale
                                        val centerX = img.x + img.width / 2f
                                        worldDownX in (centerX - pillHalfWidth)..(centerX + pillHalfWidth) &&
                                            worldDownY in (img.y - pillHeight)..img.y
                                    } else false
                                    hitBody || hitTopPill
                                } else {
                                    // Locked image: check if tap hits the lock badge at top-right
                                    val pad = with(density) { 44.dp.toPx() } / state.scale
                                    val badgeX = img.x + img.width
                                    val badgeY = img.y
                                    worldDownX in (badgeX - pad)..(badgeX + pad) &&
                                        worldDownY in (badgeY - pad)..(badgeY + pad)
                                }
                            } || state.interactiveModules.any { mod ->
                                val pad = if (mod.isSelected) with(density) { 28.dp.toPx() } / state.scale else 16f / state.scale
                                val hitBody = worldDownX in (mod.x - pad)..(mod.x + mod.width + pad) &&
                                    worldDownY in (mod.y - pad)..(mod.y + mod.height + pad)
                                val hitTopPill = if (mod.isSelected) {
                                    val pillHeight = with(density) { 78.dp.toPx() } / state.scale
                                    val pillHalfWidth = with(density) { 230.dp.toPx() } / state.scale
                                    val centerX = mod.x + mod.width / 2f
                                    worldDownX in (centerX - pillHalfWidth)..(centerX + pillHalfWidth) &&
                                        worldDownY in (mod.y - pillHeight)..mod.y
                                } else false
                                hitBody || hitTopPill
                            } || run {
                                val selShape = selectedShapeStroke
                                val selConn = selectedConnectorBinding
                                val shapeHit = if (selShape != null) {
                                    val sb = ShapeRecognizer.getStrokeBounds(selShape)
                                    if (sb != null) {
                                        val pad = with(density) { 56.dp.toPx() } / state.scale
                                        val topPad = with(density) { 92.dp.toPx() } / state.scale
                                        worldDownX in (sb.left - pad)..(sb.right + pad) &&
                                            worldDownY in (sb.top - topPad)..(sb.bottom + pad)
                                    } else false
                                } else false
                                val connHit = if (selConn != null) {
                                    val cb = ShapeRecognizer.getStrokeBounds(selConn.connectorStroke)
                                    if (cb != null) {
                                        val pad = with(density) { 64.dp.toPx() } / state.scale
                                        val topPad = with(density) { 80.dp.toPx() } / state.scale
                                        worldDownX in (cb.left - pad)..(cb.right + pad) &&
                                            worldDownY in (cb.top - topPad)..(cb.bottom + pad)
                                    } else false
                                } else false
                                shapeHit || connHit
                            }
                        }

                        fun tryConvertExistingStrokeLoopToLasso(worldPt: Offset): Boolean {
                            val tmp = androidx.ink.strokes.StrokeInput()
                            val hitTol = maxOf(28f / state.scale.coerceAtLeast(0.2f), 20f)
                            for (i in state.strokes.indices.reversed()) {
                                val candidate = state.strokes[i]
                                val sb = LassoHelper.getStrokeBounds(candidate) ?: continue
                                if (sb.width < 32f || sb.height < 32f) continue
                                if (worldPt.x !in (sb.left - hitTol)..(sb.right + hitTol) ||
                                    worldPt.y !in (sb.top - hitTol)..(sb.bottom + hitTol)
                                ) continue

                                val inputs = candidate.inputs
                                val cnt = inputs.size
                                if (cnt < 10) continue

                                val rawPts = ArrayList<Offset>(cnt)
                                var nearPath = false
                                val hitTolSq = hitTol * hitTol
                                for (idx in 0 until cnt) {
                                    inputs.populate(idx, tmp)
                                    val px = tmp.x
                                    val py = tmp.y
                                    rawPts.add(Offset(px, py))
                                    val dx = px - worldPt.x
                                    val dy = py - worldPt.y
                                    if (!nearPath && (dx * dx + dy * dy) <= hitTolSq) {
                                        nearPath = true
                                    }
                                }
                                if (!nearPath) continue

                                val startPt = rawPts.first()
                                val endPt = rawPts.last()
                                val closeDist = kotlin.math.hypot((endPt.x - startPt.x).toDouble(), (endPt.y - startPt.y).toDouble()).toFloat()
                                val isClosedLoop = closeDist <= maxOf(56f / state.scale.coerceAtLeast(0.2f), minOf(sb.width, sb.height) * 0.55f)
                                if (!isClosedLoop) continue

                                val simplified = LassoHelper.simplifyPolygon(
                                    rawPts,
                                    minDistance = 10f / state.scale.coerceAtLeast(0.1f)
                                )
                                val polyBounds = LassoHelper.computePolygonBounds(simplified, padding = 8f) ?: continue

                                val matchedStrokes = state.strokes.filter {
                                    it !== candidate && LassoHelper.isStrokeSelected(it, simplified, polyBounds)
                                }.toMutableList()
                                val matchedBoxes = state.textBoxes.filter {
                                    LassoHelper.isTextBoxSelected(it, simplified)
                                }.toMutableList()
                                val wholeImages = state.imageElements.filter {
                                    LassoHelper.isWholeImageSelected(it, simplified)
                                }.toMutableList()
                                val overlappingImages = state.imageElements.filter { img ->
                                    if (img.isLocked) return@filter false
                                    val imgRect = Rect(img.x, img.y, img.x + img.width, img.y + img.height)
                                    imgRect.overlaps(polyBounds) || LassoHelper.isImageSelected(img, simplified)
                                }.toMutableList()
                                val effectiveImages = if (wholeImages.isNotEmpty()) wholeImages else overlappingImages

                                if (matchedStrokes.isNotEmpty() || matchedBoxes.isNotEmpty() || effectiveImages.isNotEmpty()) {
                                    val bounds = LassoHelper.computeCombinedBounds(matchedStrokes, matchedBoxes, wholeImages)
                                        ?: polyBounds
                                    state.pushUndoSnapshot()
                                    state.strokes.remove(candidate)
                                    state.strokeAudioTimestamps.remove(candidate)
                                    state.deselectAll()
                                    state.lassoSelection = LassoSelectionState(
                                        selectedStrokes = matchedStrokes,
                                        selectedTextBoxes = matchedBoxes,
                                        selectedImages = effectiveImages,
                                        bounds = bounds,
                                        isRegionCapture = wholeImages.isEmpty() && effectiveImages.isNotEmpty(),
                                        lassoPolygon = simplified
                                    )
                                    AppSettingsManager.updateActiveTool(NoteTool.LASSO)
                                    state.saveActivePageData()
                                    try {
                                        view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                                    } catch (_: Exception) {}
                                    return true
                                }
                            }
                            return false
                        }

                        val hitInteractiveModule = down.type == PointerType.Touch && state.interactiveModules.any { mod ->
                            val pad = if (mod.isSelected) with(density) { 28.dp.toPx() } / state.scale else 16f / state.scale
                            val worldDownX = (down.position.x - state.panX) / state.scale
                            val worldDownY = (down.position.y - state.panY) / state.scale
                            val hitBody = worldDownX in (mod.x - pad)..(mod.x + mod.width + pad) &&
                                worldDownY in (mod.y - pad)..(mod.y + mod.height + pad)
                            val hitTopPill = if (mod.isSelected) {
                                val pillHeight = with(density) { 78.dp.toPx() } / state.scale
                                val pillHalfWidth = with(density) { 230.dp.toPx() } / state.scale
                                val centerX = mod.x + mod.width / 2f
                                worldDownX in (centerX - pillHalfWidth)..(centerX + pillHalfWidth) &&
                                    worldDownY in (mod.y - pillHeight)..mod.y
                            } else false
                            hitBody || hitTopPill
                        }

                        val hitDiagramElement = down.type == PointerType.Touch &&
                            (selectedShapeStroke != null || selectedConnectorBinding != null) &&
                            isHittingPlacedElement(down.position)

                        if (!isFingerDrawing || activeTool == NoteTool.TEXT || activeTool == NoteTool.IMAGE || hitInteractiveModule || hitDiagramElement) {
                            // ── MODE HANYA STYLUS (Palm Rejection Maksimal) ──
                            // 1 Jari = Geser (Pan), 2 Jari = Zoom & Pan, Stylus = Tulis
                            // Pengecualian: sentuhan 1 jari di atas TextBox/Gambar tetap diteruskan agar bisa dipindah pakai tangan!
                            if (down.type == PointerType.Touch) {
                                val hitPlacedElement = isHittingPlacedElement(down.position)

                                if (hitPlacedElement) {
                                    // Allow finger tap/drag on TextBox or Image, unless user puts a 2nd finger down to pinch-zoom
                                    var moved = false
                                    var multiTouch = false
                                    val slop = viewConfiguration.touchSlop
                                    while (true) {
                                        val ev = awaitPointerEvent(pass = PointerEventPass.Initial)
                                        val pressedTouches = ev.changes.filter { it.type == PointerType.Touch && it.pressed }
                                        if (pressedTouches.isEmpty()) break
                                        if (pressedTouches.size >= 2) {
                                            multiTouch = true
                                            val zoom = if (latestIsZoomLocked) 1f else ev.calculateZoom()
                                            val pan = ev.calculatePan()
                                            val centroid = ev.calculateCentroid(useCurrent = false)
                                            ev.changes.forEach { it.consume() }
                                            if (centroid != Offset.Unspecified && !zoom.isNaN() && zoom > 0f) {
                                                val minScale = 0.25f
                                                val maxScale = 10.0f // 1000% Super-Sharp Vector Zoom
                                                val newScale = (state.scale * zoom).coerceIn(minScale, maxScale)
                                                val effectiveZoom = newScale / state.scale
                                                state.panX = centroid.x - (centroid.x - state.panX) * effectiveZoom + pan.x
                                                state.panY = centroid.y - (centroid.y - state.panY) * effectiveZoom + pan.y
                                                state.scale = newScale
                                            }
                                        } else {
                                            val ch = pressedTouches.firstOrNull { it.id == down.id }
                                            if (ch != null && (ch.position - down.position).getDistance() > slop) {
                                                moved = true
                                            }
                                        }
                                    }
                                    if (!moved && !multiTouch) {
                                        val worldDownX = (down.position.x - state.panX) / state.scale
                                        val worldDownY = (down.position.y - state.panY) / state.scale
                                        val pad = 8f / state.scale
                                        val hitTextIdx = if (activeTool != NoteTool.TEXT) {
                                            state.textBoxes.indexOfLast { tb ->
                                                !tb.isSelected && isPointInRotatedBox(
                                                    worldDownX, worldDownY,
                                                    tb.x, tb.y, tb.width, tb.height, tb.rotationDegrees,
                                                    pad, pad
                                                )
                                            }
                                        } else -1
                                        val imgPad = 16f / state.scale
                                        val hitImgIdx = if (activeTool != NoteTool.IMAGE) {
                                            state.imageElements.indexOfLast { img ->
                                                !img.isSelected && !img.isLocked && isPointInRotatedBox(
                                                    worldDownX, worldDownY,
                                                    img.x, img.y, img.width, img.height, img.rotationDegrees,
                                                    imgPad, imgPad
                                                )
                                            }
                                        } else -1

                                        val modPad = 16f / state.scale
                                        val hitModIdx = state.interactiveModules.indexOfLast { mod ->
                                            !mod.isSelected &&
                                                worldDownX in (mod.x - modPad)..(mod.x + mod.width + modPad) &&
                                                worldDownY in (mod.y - modPad)..(mod.y + mod.height + modPad)
                                        }

                                        val textZ = if (hitTextIdx != -1) state.textBoxes[hitTextIdx].zIndex else Float.NEGATIVE_INFINITY
                                        val imgZ = if (hitImgIdx != -1) state.imageElements[hitImgIdx].zIndex else Float.NEGATIVE_INFINITY

                                        if (hitModIdx != -1) {
                                            state.deselectAll()
                                            state.interactiveModules[hitModIdx] = state.interactiveModules[hitModIdx].copy(isSelected = true)
                                        } else if (hitImgIdx != -1 && imgZ >= textZ) {
                                            state.deselectAll()
                                            state.imageElements[hitImgIdx] = state.imageElements[hitImgIdx].copy(isSelected = true)
                                            AppSettingsManager.updateActiveTool(NoteTool.IMAGE)
                                        } else if (hitTextIdx != -1) {
                                            state.deselectAll()
                                            state.textBoxes[hitTextIdx] = state.textBoxes[hitTextIdx].copy(isSelected = true)
                                            AppSettingsManager.updateActiveTool(NoteTool.TEXT)
                                        } else {
                                            trySelectDiagramElement(Offset(worldDownX, worldDownY))
                                        }
                                    }
                                    return@awaitEachGesture
                                }

                                down.consume()

                                var isTransforming = false
                                var accumulatedPan = Offset.Zero
                                val touchSlop = viewConfiguration.touchSlop
                                var maxFingerCount = 1
                                var hasMultiFingerTransformed = false
                                var convertedLoopToLasso = false
                                val tapStartTime = System.currentTimeMillis()

                                while (true) {
                                    val remainingMs = (420L - (System.currentTimeMillis() - tapStartTime)).coerceAtLeast(1L)
                                    val event = if (!isTransforming && maxFingerCount == 1 && !convertedLoopToLasso) {
                                        withTimeoutOrNull(remainingMs) {
                                            awaitPointerEvent(pass = PointerEventPass.Initial)
                                        }
                                    } else {
                                        awaitPointerEvent(pass = PointerEventPass.Initial)
                                    }
                                    if (event == null) {
                                        val worldDown = Offset(
                                            (down.position.x - state.panX) / state.scale,
                                            (down.position.y - state.panY) / state.scale
                                        )
                                        if (tryConvertExistingStrokeLoopToLasso(worldDown)) {
                                            convertedLoopToLasso = true
                                        }
                                        continue
                                    }

                                    // Palm rejection: ignore finger if stylus is on-screen
                                    val hasStylus = event.changes.any {
                                        it.type == PointerType.Stylus || it.type == PointerType.Eraser
                                    }
                                    if (hasStylus) {
                                        event.changes.forEach { if (it.type == PointerType.Touch) it.consume() }
                                        continue
                                    }

                                    val pressedFingers = event.changes.filter {
                                        it.type == PointerType.Touch && it.pressed
                                    }
                                    if (pressedFingers.size > maxFingerCount) {
                                        maxFingerCount = pressedFingers.size
                                    }
                                    if (pressedFingers.isEmpty()) {
                                        val isQuickTap = (System.currentTimeMillis() - tapStartTime) < 350L
                                        if (maxFingerCount == 2 && !hasMultiFingerTransformed && isQuickTap) {
                                            if (state.undoStack.isNotEmpty()) {
                                                state.undo()
                                                try { view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) } catch (_: Exception) {}
                                            }
                                        } else if (maxFingerCount >= 3 && !hasMultiFingerTransformed && isQuickTap) {
                                            if (state.redoStack.isNotEmpty()) {
                                                state.redo()
                                                try { view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) } catch (_: Exception) {}
                                            }
                                        } else if (!isTransforming && accumulatedPan.getDistance() < touchSlop) {
                                            val worldTap = Offset(
                                                (down.position.x - state.panX) / state.scale,
                                                (down.position.y - state.panY) / state.scale
                                            )
                                            if (!trySelectDiagramElement(worldTap)) {
                                                state.deselectAll()
                                            }
                                        }
                                        if (isTransforming) {
                                            coroutineScope.launch {
                                                state.snapPageIfNeeded(viewportSize.height.toFloat(), viewportSize.width.toFloat())
                                            }
                                        }
                                        break
                                    }

                                    if (pressedFingers.size >= 2) {
                                        // 2-finger pinch-to-zoom & pan
                                        isTransforming = true
                                        val zoom = if (latestIsZoomLocked) 1f else event.calculateZoom()
                                        val pan = event.calculatePan()
                                        val centroid = event.calculateCentroid(useCurrent = false)
                                        event.changes.forEach { it.consume() }

                                        if (kotlin.math.abs(zoom - 1f) > 0.025f || pan.getDistance() > 8f) {
                                            hasMultiFingerTransformed = true
                                        }

                                        if (centroid != Offset.Unspecified && !zoom.isNaN() && zoom > 0f) {
                                            val minScale = 0.25f
                                            val maxScale = 10.0f // 1000% Super-Sharp Vector Zoom
                                            val newScale = (state.scale * zoom).coerceIn(minScale, maxScale)
                                            val effectiveZoom = newScale / state.scale
                                            state.panX = centroid.x - (centroid.x - state.panX) * effectiveZoom + pan.x
                                            state.panY = centroid.y - (centroid.y - state.panY) * effectiveZoom + pan.y
                                            state.scale = newScale
                                            state.checkSeamlessPageBoundary(viewportSize.height.toFloat())
                                        }
                                    } else if (pressedFingers.size == 1) {
                                        // 1-finger pan
                                        val change = pressedFingers[0]
                                        val panDelta = change.positionChange()
                                        change.consume()

                                        if (!isTransforming) {
                                            accumulatedPan += panDelta
                                            if (accumulatedPan.getDistance() > touchSlop) {
                                                isTransforming = true
                                                state.panX += accumulatedPan.x
                                                state.panY += accumulatedPan.y
                                                state.checkSeamlessPageBoundary(viewportSize.height.toFloat())
                                            }
                                        } else {
                                            state.panX += panDelta.x
                                            state.panY += panDelta.y
                                            state.checkSeamlessPageBoundary(viewportSize.height.toFloat())
                                        }
                                    }
                                }
                            } else if (down.type == PointerType.Stylus) {
                                val hasSelection = state.textBoxes.any { it.isSelected } || state.imageElements.any { it.isSelected }
                                if (hasSelection && !isHittingPlacedElement(down.position)) {
                                    state.deselectAll()
                                }
                            }
                        } else {
                            // ── MODE SENTUHAN TANGAN & STYLUS ──
                            // 1 Jari / Stylus = Coret-coret (Drawing/Eraser/Shape/Lasso)
                            // 2 Jari = Geser (Pan) & Zoom
                            val hasSelection = state.textBoxes.any { it.isSelected } || state.imageElements.any { it.isSelected }
                            if (hasSelection && !isHittingPlacedElement(down.position)) {
                                state.deselectAll()
                            }
                            var isTransforming = false
                            var maxFingerCount = 1
                            var hasMultiFingerTransformed = false
                            val tapStartTime = System.currentTimeMillis()

                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)

                                // Palm rejection: if stylus is active on screen, consume finger touches
                                val hasStylus = event.changes.any {
                                    it.type == PointerType.Stylus || it.type == PointerType.Eraser
                                }
                                if (hasStylus) {
                                    event.changes.forEach { if (it.type == PointerType.Touch) it.consume() }
                                    continue
                                }

                                val pressedFingers = event.changes.filter {
                                    it.type == PointerType.Touch && it.pressed
                                }
                                if (pressedFingers.size > maxFingerCount) {
                                    maxFingerCount = pressedFingers.size
                                }

                                if (pressedFingers.isEmpty()) {
                                    val isQuickTap = (System.currentTimeMillis() - tapStartTime) < 350L
                                    if (maxFingerCount == 2 && !hasMultiFingerTransformed && isQuickTap) {
                                        if (state.undoStack.isNotEmpty()) {
                                            state.undo()
                                            try { view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) } catch (_: Exception) {}
                                        }
                                    } else if (maxFingerCount >= 3 && !hasMultiFingerTransformed && isQuickTap) {
                                        if (state.redoStack.isNotEmpty()) {
                                            state.redo()
                                            try { view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK) } catch (_: Exception) {}
                                        }
                                    }
                                    if (isTransforming) {
                                        coroutineScope.launch {
                                            state.snapPageIfNeeded(viewportSize.height.toFloat(), viewportSize.width.toFloat())
                                        }
                                    }
                                    break
                                }

                                if (pressedFingers.size >= 2) {
                                    if (!isTransforming) {
                                        isTransforming = true
                                        transformGeneration++
                                    }
                                    lastTransformTime = System.currentTimeMillis()

                                    val zoom = if (latestIsZoomLocked) 1f else event.calculateZoom()
                                    val pan = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    event.changes.forEach { it.consume() }

                                    if (kotlin.math.abs(zoom - 1f) > 0.025f || pan.getDistance() > 8f) {
                                        hasMultiFingerTransformed = true
                                    }

                                    if (centroid != Offset.Unspecified && !zoom.isNaN() && zoom > 0f) {
                                        val minScale = 0.25f
                                        val maxScale = 10.0f // 1000% Super-Sharp Vector Zoom
                                        val newScale = (state.scale * zoom).coerceIn(minScale, maxScale)
                                        val effectiveZoom = newScale / state.scale
                                        state.panX = centroid.x - (centroid.x - state.panX) * effectiveZoom + pan.x
                                        state.panY = centroid.y - (centroid.y - state.panY) * effectiveZoom + pan.y
                                        state.scale = newScale
                                        state.checkSeamlessPageBoundary(viewportSize.height.toFloat())
                                    }
                                } else if (isTransforming) {
                                    // Keep consuming remainder of 2-finger gesture until all lifted
                                    event.changes.forEach { if (it.type == PointerType.Touch) it.consume() }
                                    lastTransformTime = System.currentTimeMillis()
                                }
                                // If 1 finger and !isTransforming:
                                // DO NOT CONSUME. Event passes down to DrawingSurface for 1-finger drawing!
                            }
                        }
                    }
                }
        ) {
            // Background Layer: Either PDF Document Page or Paper Style (Strictly clipped)
            if (state.canvasType == NoteCanvasType.PDF_DOCUMENT) {
                Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
                    clipRect(0f, 0f, size.width, size.height) {
                        drawRect(if (state.isDarkPaper) Color(0xFF091426) else Color(0xFFE2E8F0)) // desk canvas background
                        val dstW = state.pdfPageWorldWidth * state.scale
                        val dstH = state.pdfPageWorldHeight * state.scale
                        val strideScreen = (state.pdfPageWorldHeight + CanvasConstants.PAGE_GAP) * state.scale
                        val pdfUriObj = state.note.pdfUri?.let { Uri.parse(it) }

                        for (p in (state.currentPageIndex - 1)..(state.currentPageIndex + 1)) {
                            if (p !in 0 until state.totalPages) continue
                            val rel = p - state.currentPageIndex
                            val pTop = state.panY + rel * strideScreen
                            if (pTop + dstH < -8f || pTop > size.height + 8f) continue

                            drawRoundRect(
                                color = Color(0x1F0F172A),
                                topLeft = Offset(state.panX + 4f, pTop + 6f),
                                size = Size(dstW, dstH),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(state.panX, pTop),
                                size = Size(dstW, dstH),
                                cornerRadius = CornerRadius(4f, 4f)
                            )

                            val pageBmp: ImageBitmap? = if (p == state.currentPageIndex) {
                                state.pdfPageBitmap
                            } else if (pdfUriObj != null) {
                                PdfNoteHelper.getCachedPage(pdfUriObj, p, 1400)?.bitmap?.asImageBitmap()
                            } else {
                                null
                            }
                            if (pageBmp != null) {
                                drawImage(
                                    image = pageBmp,
                                    dstOffset = IntOffset(state.panX.roundToInt(), pTop.roundToInt()),
                                    dstSize = IntSize(dstW.roundToInt().coerceAtLeast(1), dstH.roundToInt().coerceAtLeast(1)),
                                    filterQuality = FilterQuality.Medium
                                )
                            }

                            if (p == state.currentPageIndex) {
                                val tile = state.pdfTile
                                if (tile != null && tile.pageIndex == state.currentPageIndex) {
                                    val tLeft = state.panX + tile.worldLeft * state.scale
                                    val tTop = pTop + tile.worldTop * state.scale
                                    val tRight = state.panX + tile.worldRight * state.scale
                                    val tBottom = pTop + tile.worldBottom * state.scale
                                    drawImage(
                                        image = tile.bitmap,
                                        dstOffset = IntOffset(tLeft.roundToInt(), tTop.roundToInt()),
                                        dstSize = IntSize(
                                            (tRight - tLeft).roundToInt().coerceAtLeast(1),
                                            (tBottom - tTop).roundToInt().coerceAtLeast(1)
                                        ),
                                        filterQuality = FilterQuality.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                PaperBackground(
                    style = state.paperStyle,
                    scaleProvider = { state.scale },
                    panXProvider = { state.panX },
                    panYProvider = { state.panY },
                    isPaged = state.canvasType == NoteCanvasType.PAGED_NOTE,
                    currentPageIndex = state.currentPageIndex,
                    totalPages = state.totalPages,
                    pageGap = CanvasConstants.PAGE_GAP,
                    isDarkPaper = state.isDarkPaper,
                    paperColor = state.paperColor,
                    lineSpacing = state.paperLineSpacing,
                    modifier = Modifier.fillMaxSize().clipToBounds()
                )

                // Interactive Page 0 Cover Overlay (for PAGED_NOTE with CoverStyle != NONE)
                val editorCoverStyle = remember(state.note.coverStyle) { CoverStyle.fromString(state.note.coverStyle) }
                if (state.canvasType == NoteCanvasType.PAGED_NOTE && editorCoverStyle != CoverStyle.NONE) {
                    val editorCoverColor = remember(state.note.coverColorArgb) {
                        CoverPalette.resolveColor(state.note.coverColorArgb, AccentBlue)
                    }
                    val editorCustomCoverBitmap by produceState<ImageBitmap?>(
                        initialValue = null,
                        state.note.id,
                        state.note.coverStyle
                    ) {
                        value = if (editorCoverStyle == CoverStyle.CUSTOM_IMAGE) {
                            withContext(Dispatchers.IO) {
                                val file = NoteStorageManager.getCoverFile(context, state.note.id)
                                if (file.exists()) {
                                    NoteThumbnailCache.getOrLoad(
                                        cacheKey = "editor_cover_${state.note.id}_${file.lastModified()}",
                                        file = file,
                                        maxDim = 1200
                                    )
                                } else {
                                    null
                                }
                            }
                        } else {
                            null
                        }
                    }

                    val strideWorld = CanvasConstants.PAGE_HEIGHT + CanvasConstants.PAGE_GAP
                    val page0TopPx = state.panY + (0 - state.currentPageIndex) * strideWorld * state.scale
                    val page0WidthPx = CanvasConstants.PAGE_WIDTH * state.scale
                    val page0HeightPx = CanvasConstants.PAGE_HEIGHT * state.scale
                    val page0BottomPx = page0TopPx + page0HeightPx

                    if (page0BottomPx > -100f && page0TopPx < 4000f) {
                        Box(
                            modifier = Modifier.fillMaxSize().clipToBounds(),
                            contentAlignment = Alignment.TopStart
                        ) {
                            NotebookCoverCanvas(
                                coverStyle = editorCoverStyle,
                                accentColor = editorCoverColor,
                                title = state.note.title,
                                subjectName = state.note.subject,
                                customImageBitmap = editorCustomCoverBitmap,
                                showCoverTypography = false,
                                isEditorCanvas = true,
                                modifier = Modifier
                                    .layout { measurable, _ ->
                                        val w = CanvasConstants.PAGE_WIDTH.toInt()
                                        val h = CanvasConstants.PAGE_HEIGHT.toInt()
                                        val placeable = measurable.measure(
                                            androidx.compose.ui.unit.Constraints.fixed(w, h)
                                        )
                                        layout(0, 0) {
                                            placeable.place(0, 0)
                                        }
                                    }
                                    .graphicsLayer {
                                        translationX = state.panX
                                        translationY = page0TopPx
                                        scaleX = state.scale
                                        scaleY = state.scale
                                        transformOrigin = TransformOrigin(0f, 0f)
                                    }
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }

            // Neighboring Pages Ink Preview Layer (renders prev/next pages' strokes seamlessly during vertical scroll)
            if (state.canvasType != NoteCanvasType.INFINITE_SCRATCHPAD && state.totalPages > 1) {
                val neighborMatrix = remember { android.graphics.Matrix() }
                Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
                    val pageH = if (state.canvasType == NoteCanvasType.PDF_DOCUMENT) state.pdfPageWorldHeight else CanvasConstants.PAGE_HEIGHT
                    val strideScreen = (pageH + CanvasConstants.PAGE_GAP) * state.scale
                    val sheetH = pageH * state.scale
                    val nc = drawContext.canvas.nativeCanvas
                    for (p in (state.currentPageIndex - 1)..(state.currentPageIndex + 1)) {
                        if (p == state.currentPageIndex || p !in 0 until state.note.pages.size) continue
                        val rel = p - state.currentPageIndex
                        val pTop = state.panY + rel * strideScreen
                        if (pTop + sheetH < 0f || pTop > size.height) continue
                        val pageStrokes = state.note.pages[p].strokes
                        if (pageStrokes.isEmpty()) continue

                        neighborMatrix.reset()
                        neighborMatrix.postScale(state.scale, state.scale)
                        neighborMatrix.postTranslate(state.panX, pTop)
                        nc.save()
                        nc.clipRect(0f, 0f, size.width, size.height)
                        nc.translate(state.panX, pTop)
                        nc.scale(state.scale, state.scale)
                        for (i in pageStrokes.indices) {
                            state.canvasStrokeRenderer.draw(
                                canvas = nc,
                                stroke = pageStrokes[i],
                                strokeToScreenTransform = neighborMatrix
                            )
                        }
                        nc.restore()
                    }
                }
            }

            // Viewport Spatial Culling for Placed Images & Text Boxes (Quantized derivedStateOf to prevent pan/zoom recomposition storms!)
            val cullingBounds by remember(state) {
                derivedStateOf {
                    val curScale = state.scale.coerceAtLeast(0.05f)
                    val qPanX = kotlin.math.floor(state.panX / 128f) * 128f
                    val qPanY = kotlin.math.floor(state.panY / 128f) * 128f
                    val qScale = (kotlin.math.floor(curScale / 0.25f) * 0.25f).coerceAtLeast(0.05f)
                    val vpW = if (viewportSize.width > 0) viewportSize.width.toFloat() else 2400f
                    val vpH = if (viewportSize.height > 0) viewportSize.height.toFloat() else 2400f
                    val cullingMargin = 550f / qScale
                    floatArrayOf(
                        -qPanX / qScale - cullingMargin,
                        -qPanY / qScale - cullingMargin,
                        (vpW - qPanX) / qScale + cullingMargin,
                        (vpH - qPanY) / qScale + cullingMargin
                    )
                }
            }

            var croppingImage by remember { mutableStateOf<ImageElement?>(null) }
            var lassoHiddenStrokes by remember { mutableStateOf<Set<Stroke>>(emptySet()) }
            var lassoMovingStrokes by remember { mutableStateOf<List<Stroke>>(emptyList()) }
            var lassoDragOffset by remember { mutableStateOf(Offset.Zero) }
            var lassoScaleFactor by remember { mutableFloatStateOf(1f) }
            var lassoScalePivot by remember { mutableStateOf(Offset.Zero) }
            var lassoRotationDeg by remember { mutableFloatStateOf(0f) }
            var lassoRotationPivot by remember { mutableStateOf(Offset.Zero) }
            var lassoRectStart by remember { mutableStateOf<Offset?>(null) }
            var lassoRectCurrent by remember { mutableStateOf<Offset?>(null) }

            val rebindAndRegenerateConnectors: (Map<Stroke, Stroke>, Float, Float) -> Unit = { strokeRemap, freeDx, freeDy ->
                if (state.connectorBindings.isNotEmpty()) {
                    val strokeIndexMap = java.util.IdentityHashMap<Stroke, Int>(state.strokes.size)
                    for (idx in state.strokes.indices) {
                        strokeIndexMap[state.strokes[idx]] = idx
                    }
                    state.connectorBindings.removeAll { !strokeIndexMap.containsKey(it.connectorStroke) }
                    for (bi in state.connectorBindings.indices) {
                        var b = state.connectorBindings[bi]
                        val remappedConn = strokeRemap[b.connectorStroke]
                        val newStartAnchor = b.startAnchor?.let { sa ->
                            val remappedTarget = sa.targetStroke?.let { strokeRemap[it] }
                            if (remappedTarget != null) sa.copy(targetStroke = remappedTarget) else sa
                        }
                        val newEndAnchor = b.endAnchor?.let { ea ->
                            val remappedTarget = ea.targetStroke?.let { strokeRemap[it] }
                            if (remappedTarget != null) ea.copy(targetStroke = remappedTarget) else ea
                        }
                        val newFreeStart = if (remappedConn != null) b.startFreePoint + Offset(freeDx, freeDy) else b.startFreePoint
                        val newFreeEnd = if (remappedConn != null) b.endFreePoint + Offset(freeDx, freeDy) else b.endFreePoint
                        b = b.copy(
                            connectorStroke = remappedConn ?: b.connectorStroke,
                            startAnchor = newStartAnchor,
                            endAnchor = newEndAnchor,
                            startFreePoint = newFreeStart,
                            endFreePoint = newFreeEnd
                        )

                        val idxInMain = strokeIndexMap[b.connectorStroke]
                        if (idxInMain != null && (b.startAnchor != null || b.endAnchor != null)) {
                            val resolvedStart = b.startAnchor?.let {
                                ShapeRecognizer.resolveAnchorPoint(it, state.textBoxes, state.imageElements)
                            }
                            val resolvedEnd = b.endAnchor?.let {
                                ShapeRecognizer.resolveAnchorPoint(it, state.textBoxes, state.imageElements)
                            }
                            val pStart = resolvedStart?.position ?: b.startFreePoint
                            val pEnd = resolvedEnd?.position ?: b.endFreePoint
                            val newConn = ShapeRecognizer.generateConnectorStroke(
                                start = pStart,
                                end = pEnd,
                                lineType = b.lineType,
                                startEndpoint = b.startEndpoint,
                                endEndpoint = b.endEndpoint,
                                startNormal = resolvedStart?.normal,
                                endNormal = resolvedEnd?.normal,
                                brush = b.connectorStroke.brush
                            )
                            val oldConn = b.connectorStroke
                            state.strokeLineStyles[oldConn]?.let { state.strokeLineStyles[newConn] = it }
                            state.strokeAudioTimestamps[oldConn]?.let { state.strokeAudioTimestamps[newConn] = it }
                            state.strokes[idxInMain] = newConn
                            b = b.copy(
                                connectorStroke = newConn,
                                startAnchor = resolvedStart ?: b.startAnchor,
                                endAnchor = resolvedEnd ?: b.endAnchor,
                                startFreePoint = pStart,
                                endFreePoint = pEnd
                            )
                        }
                        state.connectorBindings[bi] = b
                    }
                }
            }

            // Placed Images Layer (Rendered inside pane on top of paper surface, below inking layer)
            state.imageElements.forEachIndexed { index, img ->
                key(img.id) {
                    val rotPad = if (img.rotationDegrees != 0f) maxOf(img.width, img.height) * 0.25f else 0f
                    val isVisible = img.isSelected || (
                        img.x + img.width + rotPad >= cullingBounds[0] && img.x - rotPad <= cullingBounds[2] &&
                        img.y + img.height + rotPad >= cullingBounds[1] && img.y - rotPad <= cullingBounds[3]
                    )
                    if (isVisible) {
                        DraggableImage(
                            image = img,
                            isDarkTheme = state.isDarkPaper,
                            scaleProvider = { state.scale },
                            panXProvider = { state.panX },
                            panYProvider = { state.panY },
                            liveLassoTransformProvider = {
                                val sel = state.lassoSelection
                                if (sel != null && sel.selectedImages.any { it.id == img.id }) {
                                    com.lernspace.app.ui.workspace.components.LiveLassoTransform(
                                        lassoDragOffset,
                                        lassoScaleFactor,
                                        lassoRotationDeg,
                                        lassoScalePivot
                                    )
                                } else null
                            },
                            onCommitMove = { newWorldX, newWorldY ->
                                if (index < state.imageElements.size) {
                                    state.pushUndoSnapshot()
                                    state.imageElements[index] = state.imageElements[index].copy(x = newWorldX, y = newWorldY)
                                    state.saveActivePageData()
                                }
                            },
                            onCommitResize = { newWorldW, newWorldH ->
                                if (index < state.imageElements.size) {
                                    state.pushUndoSnapshot()
                                    state.imageElements[index] = state.imageElements[index].copy(width = newWorldW, height = newWorldH)
                                    state.saveActivePageData()
                                }
                            },
                            onCommitRotate = { newRotationDeg ->
                                if (index < state.imageElements.size) {
                                    state.pushUndoSnapshot()
                                    state.imageElements[index] = state.imageElements[index].copy(rotationDegrees = newRotationDeg)
                                    state.saveActivePageData()
                                }
                            },
                            onSelect = {
                                state.deselectAll()
                                if (index < state.imageElements.size) {
                                    state.imageElements[index] = state.imageElements[index].copy(isSelected = true)
                                }
                                AppSettingsManager.updateActiveTool(NoteTool.IMAGE)
                            },
                            onToggleLock = {
                                if (index < state.imageElements.size) {
                                    state.pushUndoSnapshot()
                                    val nowLocked = !state.imageElements[index].isLocked
                                    state.imageElements[index] = state.imageElements[index].copy(
                                        isLocked = nowLocked,
                                        isSelected = if (nowLocked) false else true
                                    )
                                    if (!nowLocked) {
                                        AppSettingsManager.updateActiveTool(NoteTool.IMAGE)
                                    }
                                    state.saveActivePageData()
                                    val msg = if (nowLocked) "Posisi gambar/grafik dikunci" else "Kunci posisi dibuka"
                                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            onCrop = {
                                croppingImage = img
                            },
                            onBringForward = {
                                if (index < state.imageElements.size) {
                                    val curZ = state.imageElements[index].zIndex
                                    val otherZs = state.imageElements.filterIndexed { j, _ -> j != index }.map { it.zIndex } +
                                        state.textBoxes.map { it.zIndex }
                                    val sameAfter = state.imageElements.drop(index + 1).any { kotlin.math.abs(it.zIndex - curZ) <= 0.001f } ||
                                        state.textBoxes.any { kotlin.math.abs(it.zIndex - curZ) <= 0.001f } ||
                                        kotlin.math.abs(1f - curZ) <= 0.001f
                                    val nextZ = computeSteppedZIndex(curZ, forward = true, otherZLevels = otherZs, hasSameZAfter = sameAfter, hasSameZBefore = false)
                                    if (nextZ != curZ) {
                                        state.pushUndoSnapshot()
                                        state.imageElements[index] = state.imageElements[index].copy(zIndex = nextZ)
                                        state.saveActivePageData()
                                    }
                                }
                            },
                            onBringBackward = {
                                if (index < state.imageElements.size) {
                                    val curZ = state.imageElements[index].zIndex
                                    val otherZs = state.imageElements.filterIndexed { j, _ -> j != index }.map { it.zIndex } +
                                        state.textBoxes.map { it.zIndex }
                                    val sameBefore = state.imageElements.take(index).any { kotlin.math.abs(it.zIndex - curZ) <= 0.001f }
                                    val prevZ = computeSteppedZIndex(curZ, forward = false, otherZLevels = otherZs, hasSameZAfter = false, hasSameZBefore = sameBefore)
                                    if (prevZ != curZ) {
                                        state.pushUndoSnapshot()
                                        state.imageElements[index] = state.imageElements[index].copy(zIndex = prevZ)
                                        state.saveActivePageData()
                                    }
                                }
                            },
                            onDelete = {
                                state.pushUndoSnapshot()
                                state.imageElements.remove(img)
                                state.saveActivePageData()
                            },
                            isSelectionEnabled = !img.isLocked || activeTool == NoteTool.IMAGE || activeTool == NoteTool.LASSO,
                            modifier = Modifier.zIndex(if (img.isLocked) 0f else img.zIndex)
                        )
                    }
                }
            }

            croppingImage?.let { targetImg ->
                FreehandImageCropDialog(
                    sourceBitmap = targetImg.bitmap,
                    onDismiss = { croppingImage = null },
                    onCropApplied = { cropResult ->
                        val idx = state.imageElements.indexOfFirst { it.id == targetImg.id }
                        if (idx != -1) {
                            state.pushUndoSnapshot()
                            val newX = targetImg.x + targetImg.width * cropResult.offsetXRatio
                            val newY = targetImg.y + targetImg.height * cropResult.offsetYRatio
                            val newW = (targetImg.width * cropResult.widthRatio).coerceAtLeast(48f)
                            val newH = (targetImg.height * cropResult.heightRatio).coerceAtLeast(48f)
                            state.imageElements[idx] = ImageElement(
                                id = UUID.randomUUID().toString(),
                                x = newX,
                                y = newY,
                                bitmap = cropResult.croppedBitmap,
                                width = newW,
                                height = newH,
                                isSelected = true,
                                isLocked = false,
                                rotationDegrees = targetImg.rotationDegrees,
                                zIndex = targetImg.zIndex
                            )
                            state.saveActivePageData(immediate = true)
                        }
                        croppingImage = null
                    }
                )
            }

            // Interactive Modules Layer (Live widgets such as Graph + Auto-Sliders)
            state.interactiveModules.forEachIndexed { index, mod ->
                key(mod.id) {
                    val isVisible = mod.isSelected || (
                        mod.x + mod.width >= cullingBounds[0] && mod.x <= cullingBounds[2] &&
                        mod.y + mod.height >= cullingBounds[1] && mod.y <= cullingBounds[3]
                    )
                    if (isVisible) {
                        when (mod.moduleType) {
                            InteractiveModuleType.EMBEDDED_LINK -> {
                                com.lernspace.app.ui.workspace.components.EmbeddedLinkModule(
                                    module = mod,
                                    isDarkTheme = state.isDarkPaper,
                                    scaleProvider = { state.scale },
                                    panXProvider = { state.panX },
                                    panYProvider = { state.panY },
                                    onCommitMove = { newWorldX, newWorldY ->
                                        val idx = state.interactiveModules.indexOfFirst { it.id == mod.id }
                                        if (idx != -1) {
                                            state.pushUndoSnapshot()
                                            state.interactiveModules[idx] = state.interactiveModules[idx].copy(
                                                x = newWorldX,
                                                y = newWorldY
                                            )
                                            state.saveActivePageData(immediate = true)
                                        }
                                    },
                                    onCommitResize = { newWorldW, newWorldH ->
                                        val idx = state.interactiveModules.indexOfFirst { it.id == mod.id }
                                        if (idx != -1) {
                                            state.pushUndoSnapshot()
                                            state.interactiveModules[idx] = state.interactiveModules[idx].copy(
                                                width = newWorldW,
                                                height = newWorldH
                                            )
                                            state.saveActivePageData(immediate = true)
                                        }
                                    },
                                    onSelect = {
                                        state.deselectAll()
                                        val idx = state.interactiveModules.indexOfFirst { it.id == mod.id }
                                        if (idx != -1) {
                                            state.interactiveModules[idx] = state.interactiveModules[idx].copy(isSelected = true)
                                        }
                                    },
                                    onToggleLock = {
                                        val idx = state.interactiveModules.indexOfFirst { it.id == mod.id }
                                        if (idx != -1) {
                                            state.pushUndoSnapshot()
                                            val nowLocked = !state.interactiveModules[idx].isLocked
                                            state.interactiveModules[idx] = state.interactiveModules[idx].copy(
                                                isLocked = nowLocked,
                                                isSelected = !nowLocked
                                            )
                                            state.saveActivePageData(immediate = true)
                                        }
                                    },
                                    onDelete = {
                                        state.pushUndoSnapshot()
                                        state.interactiveModules.remove(mod)
                                        state.saveActivePageData(immediate = true)
                                    },
                                    onOpenInBrowser = onOpenInBrowser,
                                    modifier = Modifier.zIndex(if (mod.isSelected) 16.5f else 16.2f)
                                )
                            }
                            InteractiveModuleType.GRAPH_SLIDER -> {
                                InteractiveGraphModule(
                            module = mod,
                            isDarkTheme = state.isDarkPaper,
                            scaleProvider = { state.scale },
                            panXProvider = { state.panX },
                            panYProvider = { state.panY },
                            onCommitMove = { newWorldX, newWorldY ->
                                if (index < state.interactiveModules.size) {
                                    state.pushUndoSnapshot()
                                    state.interactiveModules[index] = state.interactiveModules[index].copy(
                                        x = newWorldX,
                                        y = newWorldY
                                    )
                                    state.saveActivePageData(immediate = true)
                                }
                            },
                            onCommitResize = { newWorldW, newWorldH ->
                                if (index < state.interactiveModules.size) {
                                    state.pushUndoSnapshot()
                                    state.interactiveModules[index] = state.interactiveModules[index].copy(
                                        width = newWorldW,
                                        height = newWorldH
                                    )
                                    state.saveActivePageData(immediate = true)
                                }
                            },
                            onUpdateModuleState = { eq, params ->
                                if (index < state.interactiveModules.size) {
                                    state.interactiveModules[index] = state.interactiveModules[index].copy(
                                        equation = eq,
                                        parameters = params
                                    )
                                    state.saveActivePageData()
                                }
                            },
                            onSelect = {
                                state.deselectAll()
                                if (index < state.interactiveModules.size) {
                                    state.interactiveModules[index] = state.interactiveModules[index].copy(isSelected = true)
                                }
                            },
                            onToggleLock = {
                                if (index < state.interactiveModules.size) {
                                    state.pushUndoSnapshot()
                                    val nowLocked = !state.interactiveModules[index].isLocked
                                    state.interactiveModules[index] = state.interactiveModules[index].copy(
                                        isLocked = nowLocked,
                                        isSelected = !nowLocked
                                    )
                                    state.saveActivePageData(immediate = true)
                                }
                            },
                            onDelete = {
                                state.pushUndoSnapshot()
                                state.interactiveModules.remove(mod)
                                state.saveActivePageData(immediate = true)
                            },
                            modifier = Modifier.zIndex(if (mod.isSelected) 12f else 5f)
                        )
                            }
                        }
                    }
                }
            }

            // Inking Layer (AndroidX Ink Native Vector Tessellation - Strictly clipped)
            DrawingSurface(
                strokes = state.strokes,
                canvasStrokeRenderer = state.canvasStrokeRenderer,
                currentBrush = currentBrush,
                onGetNextBrush = { currentBrush },
                onStrokesFinished = { newStrokes ->
                    val isRecentTransform = System.currentTimeMillis() - lastTransformTime < 350L
                    if (!isRecentTransform) {
                        val strokesToAdd = mutableListOf<Stroke>()
                        for (stroke in newStrokes) {
                            // ── Interactive Ruler & Protractor Edge Snap ──
                            if (rulerState.isVisible && (activeTool == NoteTool.PEN || activeTool == NoteTool.HIGHLIGHTER)) {
                                val snappedToRuler = RulerGeometry.snapStrokeToRulerIfNear(
                                    stroke = stroke,
                                    ruler = rulerState,
                                    scale = state.scale,
                                    panX = state.panX,
                                    panY = state.panY,
                                    density = density.density
                                )
                                if (snappedToRuler != null) {
                                    try {
                                        view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                    } catch (_: Exception) {}
                                    strokesToAdd.add(snappedToRuler)
                                    continue
                                }
                            }

                            // ── Scribble to Erase: Scratch-out gesture over handwriting or text ──
                            if (AppSettingsManager.isScribbleToEraseEnabled && (activeTool == NoteTool.PEN || activeTool == NoteTool.HIGHLIGHTER)) {
                                if (ScribbleEraseRecognizer.isScribble(stroke)) {
                                    val erased = state.eraseWithScribble(stroke)
                                    if (erased) {
                                        try {
                                            view.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
                                        } catch (e: Exception) {}
                                        continue // Gesture consumed! Do not add scribble stroke to canvas.
                                    }
                                }
                            }

                            // ── Hold on an existing oval/closed-loop stroke (stylus or finger-draw) -> convert to Lasso ──
                            if ((activeTool == NoteTool.PEN || activeTool == NoteTool.HIGHLIGHTER) && stroke.inputs.size >= 2) {
                                val sInputs = stroke.inputs
                                val sCount = sInputs.size
                                val tmpIn = androidx.ink.strokes.StrokeInput()
                                sInputs.populate(0, tmpIn)
                                val firstX = tmpIn.x
                                val firstY = tmpIn.y
                                val firstT = tmpIn.elapsedTimeMillis
                                sInputs.populate(sCount - 1, tmpIn)
                                val lastX = tmpIn.x
                                val lastY = tmpIn.y
                                val lastT = tmpIn.elapsedTimeMillis
                                val holdDur = lastT - firstT
                                val sb = LassoHelper.getStrokeBounds(stroke)
                                val maxDim = if (sb != null) maxOf(sb.width, sb.height) else 0f
                                val tapTol = maxOf(24f / state.scale.coerceAtLeast(0.2f), 16f)
                                if (holdDur >= 380L && maxDim <= tapTol) {
                                    val centerPt = Offset((firstX + lastX) * 0.5f, (firstY + lastY) * 0.5f)
                                    val converted = run {
                                        val hitTol = maxOf(28f / state.scale.coerceAtLeast(0.2f), 20f)
                                        var didConvert = false
                                        for (si in state.strokes.indices.reversed()) {
                                            val cand = state.strokes[si]
                                            val csb = LassoHelper.getStrokeBounds(cand) ?: continue
                                            if (csb.width < 32f || csb.height < 32f) continue
                                            if (centerPt.x !in (csb.left - hitTol)..(csb.right + hitTol) ||
                                                centerPt.y !in (csb.top - hitTol)..(csb.bottom + hitTol)
                                            ) continue
                                            val cIn = cand.inputs
                                            val cCnt = cIn.size
                                            if (cCnt < 10) continue
                                            val rawPts = ArrayList<Offset>(cCnt)
                                            var nearPath = false
                                            val hitTolSq = hitTol * hitTol
                                            for (k in 0 until cCnt) {
                                                cIn.populate(k, tmpIn)
                                                rawPts.add(Offset(tmpIn.x, tmpIn.y))
                                                val dx = tmpIn.x - centerPt.x
                                                val dy = tmpIn.y - centerPt.y
                                                if (!nearPath && (dx * dx + dy * dy) <= hitTolSq) nearPath = true
                                            }
                                            if (!nearPath) continue
                                            val st = rawPts.first()
                                            val en = rawPts.last()
                                            val cd = kotlin.math.hypot((en.x - st.x).toDouble(), (en.y - st.y).toDouble()).toFloat()
                                            if (cd > maxOf(56f / state.scale.coerceAtLeast(0.2f), minOf(csb.width, csb.height) * 0.55f)) continue
                                            val simp = LassoHelper.simplifyPolygon(rawPts, minDistance = 10f / state.scale.coerceAtLeast(0.1f))
                                            val pBounds = LassoHelper.computePolygonBounds(simp, padding = 8f) ?: continue
                                            val mStrokes = state.strokes.filter { it !== cand && LassoHelper.isStrokeSelected(it, simp, pBounds) }.toMutableList()
                                            val mBoxes = state.textBoxes.filter { LassoHelper.isTextBoxSelected(it, simp) }.toMutableList()
                                            val wImgs = state.imageElements.filter { LassoHelper.isWholeImageSelected(it, simp) }.toMutableList()
                                            val oImgs = state.imageElements.filter { img ->
                                                !img.isLocked && (Rect(img.x, img.y, img.x + img.width, img.y + img.height).overlaps(pBounds) || LassoHelper.isImageSelected(img, simp))
                                            }.toMutableList()
                                            val effImgs = if (wImgs.isNotEmpty()) wImgs else oImgs
                                            if (mStrokes.isNotEmpty() || mBoxes.isNotEmpty() || effImgs.isNotEmpty()) {
                                                val b = LassoHelper.computeCombinedBounds(mStrokes, mBoxes, wImgs) ?: pBounds
                                                state.pushUndoSnapshot()
                                                state.strokes.remove(cand)
                                                state.strokeAudioTimestamps.remove(cand)
                                                state.deselectAll()
                                                state.lassoSelection = LassoSelectionState(
                                                    selectedStrokes = mStrokes,
                                                    selectedTextBoxes = mBoxes,
                                                    selectedImages = effImgs,
                                                    bounds = b,
                                                    isRegionCapture = wImgs.isEmpty() && effImgs.isNotEmpty(),
                                                    lassoPolygon = simp
                                                )
                                                AppSettingsManager.updateActiveTool(NoteTool.LASSO)
                                                state.saveActivePageData()
                                                try { view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) } catch (_: Exception) {}
                                                didConvert = true
                                                break
                                            }
                                        }
                                        didConvert
                                    }
                                    if (converted) continue
                                }
                            }

                            // ── GoodNotes Circle-to-Lasso: Circle objects with any pen & hold at end ──
                            if ((activeTool == NoteTool.PEN || activeTool == NoteTool.HIGHLIGHTER) &&
                                isStrokeHoldAtEnd(stroke, state.scale, customThresholdMs = 380L)
                            ) {
                                val inputs = stroke.inputs
                                val cnt = inputs.size
                                if (cnt >= 10) {
                                    val tmp = androidx.ink.strokes.StrokeInput()
                                    val rawPts = ArrayList<Offset>(cnt)
                                    for (idx in 0 until cnt) {
                                        inputs.populate(idx, tmp)
                                        rawPts.add(Offset(tmp.x, tmp.y))
                                    }
                                    val simplified = LassoHelper.simplifyPolygon(
                                        rawPts,
                                        minDistance = 10f / state.scale.coerceAtLeast(0.1f)
                                    )
                                    val polyBounds = LassoHelper.computePolygonBounds(simplified, padding = 8f)
                                    val startPt = rawPts.first()
                                    val endPt = rawPts.last()
                                    val closeDist = kotlin.math.hypot((endPt.x - startPt.x).toDouble(), (endPt.y - startPt.y).toDouble()).toFloat()
                                    val isClosedLoop = polyBounds != null &&
                                        polyBounds.width >= 32f &&
                                        polyBounds.height >= 32f &&
                                        closeDist <= maxOf(56f / state.scale.coerceAtLeast(0.2f), minOf(polyBounds.width, polyBounds.height) * 0.55f)

                                    if (isClosedLoop && polyBounds != null) {
                                        val matchedStrokes = state.strokes.filter {
                                            LassoHelper.isStrokeSelected(it, simplified, polyBounds)
                                        }.toMutableList()
                                        val matchedBoxes = state.textBoxes.filter {
                                            LassoHelper.isTextBoxSelected(it, simplified)
                                        }.toMutableList()
                                        val wholeImages = state.imageElements.filter {
                                            LassoHelper.isWholeImageSelected(it, simplified)
                                        }.toMutableList()
                                        val overlappingImages = state.imageElements.filter { img ->
                                            if (img.isLocked) return@filter false
                                            val imgRect = Rect(img.x, img.y, img.x + img.width, img.y + img.height)
                                            imgRect.overlaps(polyBounds) || LassoHelper.isImageSelected(img, simplified)
                                        }.toMutableList()
                                        val effectiveImages = if (wholeImages.isNotEmpty()) wholeImages else overlappingImages

                                        if (matchedStrokes.isNotEmpty() || matchedBoxes.isNotEmpty() || effectiveImages.isNotEmpty()) {
                                            val bounds = LassoHelper.computeCombinedBounds(matchedStrokes, matchedBoxes, wholeImages)
                                                ?: polyBounds
                                            state.deselectAll()
                                            state.lassoSelection = LassoSelectionState(
                                                selectedStrokes = matchedStrokes,
                                                selectedTextBoxes = matchedBoxes,
                                                selectedImages = effectiveImages,
                                                bounds = bounds,
                                                isRegionCapture = wholeImages.isEmpty() && effectiveImages.isNotEmpty(),
                                                lassoPolygon = simplified
                                            )
                                            AppSettingsManager.updateActiveTool(NoteTool.LASSO)
                                            try {
                                                view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                                            } catch (_: Exception) {}
                                            continue
                                        }
                                    }
                                }
                            }

                            if (activeTool == NoteTool.HIGHLIGHTER) {
                                val straightened = ShapeRecognizer.straightenHighlighterIfNearLine(stroke)
                                if (straightened !== stroke) {
                                    try {
                                        view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                    } catch (_: Exception) {}
                                }
                                strokesToAdd.add(straightened)
                            } else if (isStrokeHoldAtEnd(stroke, state.scale)) {
                                val refined = ShapeRecognizer.refineStroke(stroke)
                                if (refined != null) {
                                    try {
                                        view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                                    } catch (e: Exception) {}
                                    strokesToAdd.add(refined)
                                } else {
                                    strokesToAdd.add(StrokeSmoother.smoothStroke(stroke, state.scale))
                                }
                            } else {
                                strokesToAdd.add(StrokeSmoother.smoothStroke(stroke, state.scale))
                            }
                        }
                        if (strokesToAdd.isNotEmpty()) {
                            if (state.textBoxes.any { it.isSelected } || state.imageElements.any { it.isSelected }) {
                                state.deselectAll()
                            }
                            val recTs = audioRecordingElapsedMsProvider()
                            if (recTs >= 0L) {
                                strokesToAdd.forEach { s -> state.strokeAudioTimestamps[s] = recTs }
                            }
                            if (activeTool == NoteTool.PEN && AppSettingsManager.penStrokeStyle != PenStrokeStyle.SOLID) {
                                val style = AppSettingsManager.penStrokeStyle
                                strokesToAdd.forEach { s -> state.strokeLineStyles[s] = style }
                            }
                            state.pushUndoSnapshot()
                            state.strokes.addAll(strokesToAdd)
                            state.saveActivePageData()
                            triggerAutoMathCheck(strokesToAdd)
                        }
                    }
                },
                isEraserMode = activeTool == NoteTool.ERASER && isActive,
                isDarkPaper = state.isDarkPaper,
                isDrawingEnabled = !isReadOnlyMode && !isAudioSyncTapMode && state.lassoSelection == null && (activeTool == NoteTool.PEN || activeTool == NoteTool.HIGHLIGHTER || activeTool == NoteTool.ERASER),
                isFingerDrawingEnabled = isFingerDrawing,
                transformGeneration = transformGeneration,
                eraserRadiusPx = AppSettingsManager.eraserRadius,
                scaleProvider = { state.scale },
                panXProvider = { state.panX },
                panYProvider = { state.panY },
                onEraseStart = { state.beginUndoTransaction() },
                onErase = { worldX, worldY -> state.eraseNear(worldX, worldY, AppSettingsManager.eraserRadius, AppSettingsManager.eraserMode) },
                onEraseEnd = {
                    state.commitUndoTransactionIfChanged()
                    state.saveActivePageData()
                    if (AppSettingsManager.autoSelectPenAfterErase && activeTool == NoteTool.ERASER) {
                        onAutoSelectPen()
                    }
                },
                hiddenStrokes = lassoHiddenStrokes,
                movingStrokes = lassoMovingStrokes,
                movingOffsetProvider = { lassoDragOffset },
                movingScaleProvider = { lassoScaleFactor },
                movingPivotProvider = { lassoScalePivot },
                movingRotationDegProvider = { lassoRotationDeg },
                isAudioSyncActive = isAudioPlaybackHighlightActive,
                audioPlaybackPosMsProvider = { audioPlaybackPositionMsProvider().toLong() },
                strokeAudioTimestamps = state.strokeAudioTimestamps,
                strokeLineStyles = state.strokeLineStyles,
                modifier = Modifier.fillMaxSize().clipToBounds().zIndex(1f)
            )

            // Search Highlight Overlay (marks exact handwriting / text box locations)
            if (state.searchHighlightPageIndex == state.currentPageIndex && state.searchHighlightBoxes.isNotEmpty()) {
                androidx.compose.foundation.Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .zIndex(3f)
                ) {
                    state.searchHighlightBoxes.forEachIndexed { idx, seg ->
                        val left = state.panX + seg.minX * state.scale
                        val top = state.panY + seg.minY * state.scale
                        val width = ((seg.maxX - seg.minX) * state.scale).coerceAtLeast(24f)
                        val height = ((seg.maxY - seg.minY) * state.scale).coerceAtLeast(20f)
                        val isFocused = idx == state.searchHighlightActiveIndex
                        drawRoundRect(
                            color = if (isFocused) Color(0xFFFACC15).copy(alpha = 0.44f) else Color(0xFFFDE047).copy(alpha = 0.28f),
                            topLeft = Offset(left, top),
                            size = androidx.compose.ui.geometry.Size(width, height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                        drawRoundRect(
                            color = if (isFocused) Color(0xFFEA580C) else Color(0xFFEAB308),
                            topLeft = Offset(left, top),
                            size = androidx.compose.ui.geometry.Size(width, height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = if (isFocused) 2.5.dp.toPx() else 1.5.dp.toPx()
                            )
                        )
                    }
                }
            }

            // Socratic Red Pen Markup Overlay (non-blocking highlights & wavy red-pen underlines)
            val activeRedPenForPage = state.redPenSession?.takeIf { it.pageIndex == state.currentPageIndex }
            if (activeRedPenForPage != null) {
                RedPenMarkupLayer(
                    session = activeRedPenForPage,
                    scaleProvider = { state.scale },
                    panXProvider = { state.panX },
                    panYProvider = { state.panY },
                    modifier = Modifier.zIndex(3.5f)
                )
            }

            if (state.isLoadingFromDisk) {
                Box(
                    modifier = Modifier.fillMaxSize().zIndex(20f),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (state.isDarkPaper) Color(0xE61E293B) else Color(0xF2FFFFFF),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = AccentBlue
                            )
                            Text(
                                text = "Memuat catatan...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (state.isDarkPaper) Color.White else LernspaceDark
                            )
                        }
                    }
                }
            }

            // Locked Image Unlock Badges (Floating on top of Inking Layer so user can tap lock to unlock from ANY tool!)
            state.imageElements.forEachIndexed { index, img ->
                if (img.isLocked && !img.isSelected) {
                    key("locked-badge-${img.id}") {
                        LockedImageBadge(
                            image = img,
                            scaleProvider = { state.scale },
                            panXProvider = { state.panX },
                            panYProvider = { state.panY },
                            isDarkTheme = state.isDarkPaper,
                            onUnlock = {
                                state.pushUndoSnapshot()
                                state.deselectAll()
                                state.imageElements[index] = state.imageElements[index].copy(
                                    isLocked = false,
                                    isSelected = true
                                )
                                AppSettingsManager.updateActiveTool(NoteTool.IMAGE)
                                state.saveActivePageData()
                                android.widget.Toast.makeText(context, "Kunci posisi dibuka", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.zIndex(9.8f)
                        )
                    }
                }
            }

            // Shape Tool Drawing & Live Preview Layer (Strictly clipped)
            if (activeTool == NoteTool.SHAPE && isActive) {
                val isConnectorTool = selectedShapeType == GeometricShapeType.ARROW
                val canvasAnchors by remember(state, isConnectorTool) {
                    derivedStateOf {
                        if (isConnectorTool) {
                            ShapeRecognizer.extractCanvasAnchors(
                                strokes = state.strokes,
                                textBoxes = state.textBoxes,
                                imageElements = state.imageElements
                            )
                        } else emptyList()
                    }
                }
                var snappedStartAnchor by remember { mutableStateOf<ShapeAnchorPoint?>(null) }
                var snappedEndAnchor by remember { mutableStateOf<ShapeAnchorPoint?>(null) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .pointerInput(state.note.id, selectedShapeType, currentBrush, isFingerDrawing, canvasAnchors) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val isAllowed = down.type == PointerType.Stylus || down.type == PointerType.Eraser || (isFingerDrawing && down.type == PointerType.Touch)
                                if (!isAllowed) {
                                    return@awaitEachGesture
                                }

                                val snapRadius = 42f / state.scale.coerceAtLeast(0.25f)
                                val rawStart = Offset((down.position.x - state.panX) / state.scale, (down.position.y - state.panY) / state.scale)
                                val startHit = if (isConnectorTool) ShapeRecognizer.findNearestAnchor(rawStart, canvasAnchors, snapRadius) else null
                                snappedStartAnchor = startHit
                                snappedEndAnchor = null
                                val worldStart = startHit?.position ?: rawStart
                                state.shapeDrawStart = worldStart
                                state.shapeDrawCurrent = worldStart

                                drag(down.id) { change ->
                                    val isChangeAllowed = change.type == PointerType.Stylus || change.type == PointerType.Eraser || (isFingerDrawing && change.type == PointerType.Touch)
                                    if (isChangeAllowed) {
                                        change.consume()
                                        val rawCur = Offset((change.position.x - state.panX) / state.scale, (change.position.y - state.panY) / state.scale)
                                        val endHit = if (isConnectorTool) ShapeRecognizer.findNearestAnchor(rawCur, canvasAnchors, snapRadius) else null
                                        snappedEndAnchor = endHit
                                        state.shapeDrawCurrent = endHit?.position ?: rawCur
                                    }
                                }

                                val start = state.shapeDrawStart
                                val end = state.shapeDrawCurrent
                                if (start != null && end != null && (end - start).getDistance() > 15f) {
                                    val newStroke = if (isConnectorTool) {
                                        ShapeRecognizer.generateConnectorStroke(
                                            start = start,
                                            end = end,
                                            lineType = AppSettingsManager.connectorLineType,
                                            startEndpoint = AppSettingsManager.connectorStartEndpoint,
                                            endEndpoint = AppSettingsManager.connectorEndEndpoint,
                                            startNormal = snappedStartAnchor?.normal,
                                            endNormal = snappedEndAnchor?.normal,
                                            brush = currentBrush
                                        )
                                    } else {
                                        ShapeRecognizer.generateGeometricShape(
                                            type = selectedShapeType,
                                            start = start,
                                            end = end,
                                            brush = currentBrush
                                        )
                                    }
                                    val recTs = audioRecordingElapsedMsProvider()
                                    if (recTs >= 0L) {
                                        state.strokeAudioTimestamps[newStroke] = recTs
                                    }
                                    state.pushUndoSnapshot()
                                    if (AppSettingsManager.penStrokeStyle != PenStrokeStyle.SOLID) {
                                        state.strokeLineStyles[newStroke] = AppSettingsManager.penStrokeStyle
                                    }
                                    state.strokes.add(newStroke)
                                    if (isConnectorTool) {
                                        state.connectorBindings.add(
                                            ConnectorBinding(
                                                connectorStroke = newStroke,
                                                lineType = AppSettingsManager.connectorLineType,
                                                startEndpoint = AppSettingsManager.connectorStartEndpoint,
                                                endEndpoint = AppSettingsManager.connectorEndEndpoint,
                                                startAnchor = snappedStartAnchor,
                                                endAnchor = snappedEndAnchor,
                                                startFreePoint = start,
                                                endFreePoint = end
                                            )
                                        )
                                    }
                                    state.saveActivePageData()
                                }
                                state.shapeDrawStart = null
                                state.shapeDrawCurrent = null
                                snappedStartAnchor = null
                                snappedEndAnchor = null
                            }
                        }
                )

                // Live Preview Canvas (+ Box Anchor Points when Connector tool is active)
                Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
                    clipRect(0f, 0f, size.width, size.height) {
                        if (isConnectorTool && canvasAnchors.isNotEmpty()) {
                            val dotR = 4.5.dp.toPx()
                            val activeR = 7.5.dp.toPx()
                            for (a in canvasAnchors) {
                                val isMoving = a.targetStroke != null && lassoMovingStrokes.any { it === a.targetStroke }
                                val worldPos = if (isMoving) a.position + lassoDragOffset else a.position
                                val ax = worldPos.x * state.scale + state.panX
                                val ay = worldPos.y * state.scale + state.panY
                                if (ax < -24f || ax > size.width + 24f || ay < -24f || ay > size.height + 24f) continue
                                val isSnapped = a == snappedStartAnchor || a == snappedEndAnchor
                                if (isSnapped) {
                                    drawCircle(color = AccentBlue.copy(alpha = 0.28f), radius = activeR * 1.45f, center = Offset(ax, ay))
                                    drawCircle(color = AccentBlue, radius = activeR * 0.7f, center = Offset(ax, ay))
                                } else {
                                    drawCircle(color = Color.White, radius = dotR, center = Offset(ax, ay))
                                    drawCircle(color = AccentBlue.copy(alpha = 0.7f), radius = dotR, center = Offset(ax, ay), style = DrawStroke(width = 1.5.dp.toPx()))
                                }
                            }
                        }

                        val start = state.shapeDrawStart
                        val end = state.shapeDrawCurrent
                        if (start != null && end != null) {
                            val sX = start.x * state.scale + state.panX
                            val sY = start.y * state.scale + state.panY
                            val eX = end.x * state.scale + state.panX
                            val eY = end.y * state.scale + state.panY

                            val minX = minOf(sX, eX)
                            val maxX = maxOf(sX, eX)
                            val minY = minOf(sY, eY)
                            val maxY = maxOf(sY, eY)
                            val w = maxOf(10f, maxX - minX)
                            val h = maxOf(10f, maxY - minY)
                            val strokeW = selectedThickness * state.scale
                            val shapePreviewColor = if (state.isDarkPaper && (selectedColor == Color.Black || selectedColor == Color(0xFF0F172A) || selectedColor == Color(0xFF191C1E))) Color(0xFFF8FAFC) else selectedColor

                            when (selectedShapeType) {
                                GeometricShapeType.LINE -> {
                                    drawLine(color = shapePreviewColor, start = Offset(sX, sY), end = Offset(eX, eY), strokeWidth = strokeW)
                                }
                                GeometricShapeType.RECTANGLE -> {
                                    drawRect(color = shapePreviewColor, topLeft = Offset(minX, minY), size = Size(w, h), style = DrawStroke(width = strokeW))
                                }
                                GeometricShapeType.CIRCLE -> {
                                    drawOval(color = shapePreviewColor, topLeft = Offset(minX, minY), size = Size(w, h), style = DrawStroke(width = strokeW))
                                }
                                GeometricShapeType.TRIANGLE -> {
                                    val path = Path().apply {
                                        moveTo((minX + maxX) / 2f, minY)
                                        lineTo(maxX, maxY)
                                        lineTo(minX, maxY)
                                        close()
                                    }
                                    drawPath(path = path, color = shapePreviewColor, style = DrawStroke(width = strokeW))
                                }
                                GeometricShapeType.ARROW -> {
                                    val worldPts = ShapeRecognizer.buildConnectorPathPoints(
                                        start = start,
                                        end = end,
                                        lineType = AppSettingsManager.connectorLineType,
                                        startNormal = snappedStartAnchor?.normal,
                                        endNormal = snappedEndAnchor?.normal
                                    )
                                    if (worldPts.size >= 2) {
                                        val path = Path().apply {
                                            val first = worldPts.first()
                                            moveTo(first.x * state.scale + state.panX, first.y * state.scale + state.panY)
                                            for (i in 1 until worldPts.size) {
                                                val p = worldPts[i]
                                                lineTo(p.x * state.scale + state.panX, p.y * state.scale + state.panY)
                                            }
                                        }
                                        drawPath(path = path, color = shapePreviewColor, style = DrawStroke(width = strokeW))

                                        val screenDist = kotlin.math.hypot((eX - sX).toDouble(), (eY - sY).toDouble()).toFloat()
                                        val headLen = minOf(32f * state.scale, maxOf(14f * state.scale, screenDist * 0.25f))
                                        val headAngle = Math.toRadians(32.0).toFloat()

                                        fun drawPreviewEndpoint(tipWorld: Offset, prevWorld: Offset, ep: ConnectorEndpoint) {
                                            val tx = tipWorld.x * state.scale + state.panX
                                            val ty = tipWorld.y * state.scale + state.panY
                                            val px = prevWorld.x * state.scale + state.panX
                                            val py = prevWorld.y * state.scale + state.panY
                                            when (ep) {
                                                ConnectorEndpoint.NONE -> Unit
                                                ConnectorEndpoint.ARROW -> {
                                                    val angle = kotlin.math.atan2(ty - py, tx - px)
                                                    drawLine(
                                                        color = shapePreviewColor,
                                                        start = Offset(tx, ty),
                                                        end = Offset(tx - headLen * kotlin.math.cos(angle - headAngle), ty - headLen * kotlin.math.sin(angle - headAngle)),
                                                        strokeWidth = strokeW
                                                    )
                                                    drawLine(
                                                        color = shapePreviewColor,
                                                        start = Offset(tx, ty),
                                                        end = Offset(tx - headLen * kotlin.math.cos(angle + headAngle), ty - headLen * kotlin.math.sin(angle + headAngle)),
                                                        strokeWidth = strokeW
                                                    )
                                                }
                                                ConnectorEndpoint.DOT -> {
                                                    drawCircle(
                                                        color = shapePreviewColor,
                                                        radius = maxOf(5f * state.scale, strokeW * 1.2f),
                                                        center = Offset(tx, ty)
                                                    )
                                                }
                                            }
                                        }
                                        drawPreviewEndpoint(worldPts.first(), worldPts[1], AppSettingsManager.connectorStartEndpoint)
                                        drawPreviewEndpoint(worldPts.last(), worldPts[worldPts.size - 2], AppSettingsManager.connectorEndEndpoint)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Placed Draggable Text Boxes Layer (Rendered inside pane with viewport culling)
            state.textBoxes.forEachIndexed { index, boxElement ->
                key(boxElement.id) {
                    val rotPad = if (boxElement.rotationDegrees != 0f) maxOf(boxElement.width, boxElement.height) * 0.25f else 0f
                    val isVisible = boxElement.isSelected || (
                        boxElement.x + boxElement.width + rotPad >= cullingBounds[0] && boxElement.x - rotPad <= cullingBounds[2] &&
                        boxElement.y + boxElement.height + rotPad >= cullingBounds[1] && boxElement.y - rotPad <= cullingBounds[3]
                    )
                    if (isVisible) {
                        DraggableTextBox(
                            box = boxElement,
                            scaleProvider = { state.scale },
                            panXProvider = { state.panX },
                            panYProvider = { state.panY },
                            liveLassoTransformProvider = {
                                val sel = state.lassoSelection
                                if (sel != null && sel.selectedTextBoxes.any { it.id == boxElement.id }) {
                                    com.lernspace.app.ui.workspace.components.LiveLassoTransform(
                                        lassoDragOffset,
                                        lassoScaleFactor,
                                        lassoRotationDeg,
                                        lassoScalePivot
                                    )
                                } else null
                            },
                            isDarkPaper = state.isDarkPaper,
                            onCommitMove = { newWorldX, newWorldY ->
                                val idx = state.textBoxes.indexOfFirst { it.id == boxElement.id }
                                if (idx != -1) {
                                    state.pushUndoSnapshot()
                                    state.textBoxes[idx] = state.textBoxes[idx].copy(x = newWorldX, y = newWorldY)
                                    state.saveActivePageData()
                                }
                            },
                            onCommitResize = { newWorldW, newWorldH ->
                                val idx = state.textBoxes.indexOfFirst { it.id == boxElement.id }
                                if (idx != -1) {
                                    state.pushUndoSnapshot()
                                    state.textBoxes[idx] = state.textBoxes[idx].copy(width = newWorldW, height = newWorldH)
                                    state.saveActivePageData()
                                }
                            },
                            onCommitRotate = { newRotationDeg ->
                                val idx = state.textBoxes.indexOfFirst { it.id == boxElement.id }
                                if (idx != -1) {
                                    state.pushUndoSnapshot()
                                    state.textBoxes[idx] = state.textBoxes[idx].copy(rotationDegrees = newRotationDeg)
                                    state.saveActivePageData()
                                }
                            },
                            onTextChange = { newText ->
                                val idx = state.textBoxes.indexOfFirst { it.id == boxElement.id }
                                if (idx != -1) {
                                    state.textBoxes[idx] = state.textBoxes[idx].copy(text = newText)
                                }
                            },
                            onStickyColorChange = { newColorArgb ->
                                val idx = state.textBoxes.indexOfFirst { it.id == boxElement.id }
                                if (idx != -1) {
                                    state.pushUndoSnapshot()
                                    state.textBoxes[idx] = state.textBoxes[idx].copy(stickyColorArgb = newColorArgb)
                                    state.saveActivePageData()
                                }
                            },
                            onBringForward = {
                                val idx = state.textBoxes.indexOfFirst { it.id == boxElement.id }
                                if (idx != -1) {
                                    val curZ = state.textBoxes[idx].zIndex
                                    val otherZs = state.imageElements.map { it.zIndex } +
                                        state.textBoxes.filterIndexed { j, _ -> j != idx }.map { it.zIndex }
                                    val sameAfter = state.textBoxes.drop(idx + 1).any { kotlin.math.abs(it.zIndex - curZ) <= 0.001f }
                                    val nextZ = computeSteppedZIndex(curZ, forward = true, otherZLevels = otherZs, hasSameZAfter = sameAfter, hasSameZBefore = false)
                                    if (nextZ != curZ) {
                                        state.pushUndoSnapshot()
                                        state.textBoxes[idx] = state.textBoxes[idx].copy(zIndex = nextZ)
                                        state.saveActivePageData()
                                    }
                                }
                            },
                            onBringBackward = {
                                val idx = state.textBoxes.indexOfFirst { it.id == boxElement.id }
                                if (idx != -1) {
                                    val curZ = state.textBoxes[idx].zIndex
                                    val otherZs = state.imageElements.map { it.zIndex } +
                                        state.textBoxes.filterIndexed { j, _ -> j != idx }.map { it.zIndex }
                                    val sameBefore = state.textBoxes.take(idx).any { kotlin.math.abs(it.zIndex - curZ) <= 0.001f } ||
                                        state.imageElements.any { kotlin.math.abs(it.zIndex - curZ) <= 0.001f } ||
                                        kotlin.math.abs(1f - curZ) <= 0.001f
                                    val prevZ = computeSteppedZIndex(curZ, forward = false, otherZLevels = otherZs, hasSameZAfter = false, hasSameZBefore = sameBefore)
                                    if (prevZ != curZ) {
                                        state.pushUndoSnapshot()
                                        state.textBoxes[idx] = state.textBoxes[idx].copy(zIndex = prevZ)
                                        state.saveActivePageData()
                                    }
                                }
                            },
                            onSelect = {
                                state.deselectAll()
                                val idx = state.textBoxes.indexOfFirst { it.id == boxElement.id }
                                if (idx != -1) {
                                    state.textBoxes[idx] = state.textBoxes[idx].copy(isSelected = true)
                                }
                                AppSettingsManager.updateActiveTool(NoteTool.TEXT)
                            },
                            onDelete = {
                                state.pushUndoSnapshot()
                                state.textBoxes.removeAll { it.id == boxElement.id }
                                state.saveActivePageData()
                            },
                            modifier = Modifier.zIndex(boxElement.zIndex)
                        )
                    }
                }
            }

            // Lasso Tool Selection & Manipulation Layer (Strictly clipped - Top-most layer)
            if ((activeTool == NoteTool.LASSO || state.lassoSelection != null) && isActive) {
                var lassoCommitJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

                val beginLassoMove: (LassoSelectionState) -> Unit = { sel ->
                    if (lassoCommitJob?.isActive == true) {
                        // Lanjutkan drag dari posisi visual yang sedang di-render MovingStrokesCache
                        lassoCommitJob?.cancel()
                        lassoCommitJob = null
                    } else {
                        state.beginUndoTransaction()
                        val hidden = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Stroke, Boolean>())
                        val selStrokeSet = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Stroke, Boolean>())
                        sel.selectedStrokes.forEach { selStrokeSet.add(it) }
                        val selTbIds = sel.selectedTextBoxes.mapTo(HashSet()) { it.id }
                        val selImgIds = sel.selectedImages.mapTo(HashSet()) { it.id }

                        val stretchConnectors = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Stroke, Boolean>())
                        if (state.connectorBindings.isNotEmpty()) {
                            val activeStrokeSet = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Stroke, Boolean>())
                            state.strokes.forEach { activeStrokeSet.add(it) }
                            state.connectorBindings.removeAll { it.connectorStroke !in activeStrokeSet }
                            for (b in state.connectorBindings) {
                                val startAttached = b.startAnchor?.let { a ->
                                    (a.targetStroke != null && a.targetStroke in selStrokeSet) ||
                                        (a.targetTextBoxId != null && a.targetTextBoxId in selTbIds) ||
                                        (a.targetImageId != null && a.targetImageId in selImgIds)
                                } == true
                                val endAttached = b.endAnchor?.let { a ->
                                    (a.targetStroke != null && a.targetStroke in selStrokeSet) ||
                                        (a.targetTextBoxId != null && a.targetTextBoxId in selTbIds) ||
                                        (a.targetImageId != null && a.targetImageId in selImgIds)
                                } == true
                                // If only one end is attached to the moving selection, stretch it live instead of moving rigidly
                                if (startAttached xor endAttached) {
                                    stretchConnectors.add(b.connectorStroke)
                                    hidden.add(b.connectorStroke)
                                }
                            }
                        }
                        if (sel.selectedStrokes.isNotEmpty()) {
                            hidden.addAll(sel.selectedStrokes)
                            lassoMovingStrokes = sel.selectedStrokes.filter { it !in stretchConnectors }
                        }
                        lassoHiddenStrokes = hidden
                        lassoDragOffset = Offset.Zero
                    }
                }
                val applyLassoOffsetToItems: (LassoSelectionState, Float, Float) -> Unit = { sel, dx, dy ->
                    for (i in sel.selectedTextBoxes.indices) {
                        val b = sel.selectedTextBoxes[i]
                        val updated = b.copy(x = b.x + dx, y = b.y + dy)
                        sel.selectedTextBoxes[i] = updated
                        val idx = state.textBoxes.indexOfFirst { it.id == b.id }
                        if (idx != -1) state.textBoxes[idx] = updated
                    }
                    for (i in sel.selectedImages.indices) {
                        val im = sel.selectedImages[i]
                        val updated = im.copy(x = im.x + dx, y = im.y + dy)
                        sel.selectedImages[i] = updated
                        val idx = state.imageElements.indexOfFirst { it.id == im.id }
                        if (idx != -1) state.imageElements[idx] = updated
                    }
                }
                val commitLassoMove: (LassoSelectionState?) -> Unit = { sel ->
                    val totalDx = lassoDragOffset.x
                    val totalDy = lassoDragOffset.y
                    if (sel == null || (totalDx == 0f && totalDy == 0f)) {
                        lassoHiddenStrokes = emptySet()
                        lassoMovingStrokes = emptyList()
                        lassoDragOffset = Offset.Zero
                        state.commitUndoTransactionIfChanged()
                        state.saveActivePageData()
                    } else if (sel.selectedStrokes.isEmpty()) {
                        Snapshot.withMutableSnapshot {
                            applyLassoOffsetToItems(sel, totalDx, totalDy)
                            rebindAndRegenerateConnectors(emptyMap(), 0f, 0f)
                            val latestSel = state.lassoSelection ?: sel
                            state.lassoSelection = latestSel.copy(
                                bounds = latestSel.bounds.translate(Offset(totalDx, totalDy))
                            )
                            lassoHiddenStrokes = emptySet()
                            lassoMovingStrokes = emptyList()
                            lassoDragOffset = Offset.Zero
                        }
                        state.commitUndoTransactionIfChanged()
                        state.saveActivePageData()
                    } else {
                        // Pertahankan lassoMovingStrokes & lassoDragOffset di layar selama tessellation
                        // berjalan di background agar UI tidak freeze saat stylus diangkat.
                        val oldStrokes = sel.selectedStrokes.toList()
                        lassoCommitJob?.cancel()
                        lassoCommitJob = coroutineScope.launch {
                            val translatedStrokes = withContext(Dispatchers.Default) {
                                ArrayList<Stroke>(oldStrokes.size).apply {
                                    for (i in oldStrokes.indices) {
                                        add(ShapeRecognizer.translateStroke(oldStrokes[i], totalDx, totalDy))
                                    }
                                }
                            }
                            Snapshot.withMutableSnapshot {
                                val indexMap = java.util.IdentityHashMap<Stroke, Int>(state.strokes.size)
                                for (idx in state.strokes.indices) {
                                    indexMap[state.strokes[idx]] = idx
                                }
                                val strokeRemap = java.util.IdentityHashMap<Stroke, Stroke>(oldStrokes.size)
                                for (i in oldStrokes.indices) {
                                    val oldStroke = oldStrokes[i]
                                    val newStroke = translatedStrokes[i]
                                    strokeRemap[oldStroke] = newStroke
                                    state.strokeLineStyles[oldStroke]?.let { state.strokeLineStyles[newStroke] = it }
                                    state.strokeAudioTimestamps[oldStroke]?.let { state.strokeAudioTimestamps[newStroke] = it }
                                    val idxInMain = indexMap[oldStroke]
                                    if (idxInMain != null) {
                                        state.strokes[idxInMain] = newStroke
                                    }
                                    if (i < sel.selectedStrokes.size && sel.selectedStrokes[i] === oldStroke) {
                                        sel.selectedStrokes[i] = newStroke
                                    }
                                }
                                val latestSel = state.lassoSelection
                                applyLassoOffsetToItems(latestSel ?: sel, totalDx, totalDy)
                                rebindAndRegenerateConnectors(strokeRemap, totalDx, totalDy)
                                if (latestSel != null) {
                                    state.lassoSelection = latestSel.copy(
                                        bounds = latestSel.bounds.translate(Offset(totalDx, totalDy))
                                    )
                                }
                                lassoHiddenStrokes = emptySet()
                                lassoMovingStrokes = emptyList()
                                lassoDragOffset = Offset.Zero
                            }
                            lassoCommitJob = null
                            state.commitUndoTransactionIfChanged()
                            state.saveActivePageData()
                        }
                    }
                }

                LaunchedEffect(AppSettingsManager.lassoMode) {
                    lassoRectStart = null
                    lassoRectCurrent = null
                    state.currentLassoLoop.clear()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .zIndex(16f)
                        .pointerInput(state.note.id, activeTool, AppSettingsManager.lassoMode, state.lassoSelection == null, isFingerDrawing) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (down.isConsumed) {
                                    return@awaitEachGesture
                                }
                                val screenPoint = down.position
                                val worldPoint = Offset((screenPoint.x - state.panX) / state.scale, (screenPoint.y - state.panY) / state.scale)

                                val curSel = state.lassoSelection
                                if (curSel != null && !curSel.isEmpty) {
                                    val activeOff = lassoDragOffset
                                    val screenBounds = Rect(
                                        (curSel.bounds.left + activeOff.x) * state.scale + state.panX,
                                        (curSel.bounds.top + activeOff.y) * state.scale + state.panY,
                                        (curSel.bounds.right + activeOff.x) * state.scale + state.panX,
                                        (curSel.bounds.bottom + activeOff.y) * state.scale + state.panY
                                    )
                                    val handleHitRadius = 24f * density.density
                                    val corners = listOf(
                                        Offset(screenBounds.left, screenBounds.top),
                                        Offset(screenBounds.right, screenBounds.top),
                                        Offset(screenBounds.left, screenBounds.bottom),
                                        Offset(screenBounds.right, screenBounds.bottom),
                                        Offset(screenBounds.right + 30f * density.density, (screenBounds.top + screenBounds.bottom) * 0.5f)
                                    )
                                    val hitTransformHandle = corners.any { pt ->
                                        kotlin.math.hypot(
                                            (screenPoint.x - pt.x).toDouble(),
                                            (screenPoint.y - pt.y).toDouble()
                                        ).toFloat() <= handleHitRadius
                                    }
                                    if (hitTransformHandle) {
                                        return@awaitEachGesture
                                    }
                                    val hitBounds = screenBounds.inflate(24f)
                                    val isDragPointer = down.type == PointerType.Stylus || down.type == PointerType.Eraser || down.type == PointerType.Touch
                                    if (isDragPointer && hitBounds.contains(screenPoint)) {
                                        down.consume()
                                        beginLassoMove(curSel)

                                        try {
                                            drag(down.id) { change ->
                                                val delta = change.positionChange()
                                                change.consume()
                                                val dx = delta.x / state.scale
                                                val dy = delta.y / state.scale

                                                if (dx != 0f || dy != 0f) {
                                                    lassoDragOffset += Offset(dx, dy)
                                                }
                                            }
                                        } finally {
                                            commitLassoMove(state.lassoSelection ?: curSel)
                                        }
                                        return@awaitEachGesture
                                    }
                                }

                                val isAllowed = down.type == PointerType.Stylus || down.type == PointerType.Eraser || (isFingerDrawing && down.type == PointerType.Touch)
                                if (!isAllowed) {
                                    return@awaitEachGesture
                                }

                                if (curSel != null && !curSel.isEmpty) {
                                    state.lassoSelection = null
                                }

                                if (activeTool == NoteTool.LASSO) {
                                    val isRectMode = AppSettingsManager.lassoMode == LassoMode.RECTANGULAR
                                    var loopCopyForMatch: List<Offset>? = null
                                    var polyBoundsForMatch: Rect? = null

                                    if (isRectMode) {
                                        var rStart: Offset? = worldPoint
                                        var rEnd: Offset? = worldPoint
                                        lassoRectStart = worldPoint
                                        lassoRectCurrent = worldPoint

                                        try {
                                            drag(down.id) { change ->
                                                val isChangeAllowed = change.type == PointerType.Stylus || change.type == PointerType.Eraser || (isFingerDrawing && change.type == PointerType.Touch)
                                                if (isChangeAllowed) {
                                                    change.consume()
                                                    val curWorld = Offset((change.position.x - state.panX) / state.scale, (change.position.y - state.panY) / state.scale)
                                                    rEnd = curWorld
                                                    lassoRectCurrent = curWorld
                                                }
                                            }
                                        } finally {
                                            lassoRectStart = null
                                            lassoRectCurrent = null
                                        }

                                        val startPt = rStart
                                        val endPt = rEnd
                                        if (startPt != null && endPt != null) {
                                            val rLeft = minOf(startPt.x, endPt.x)
                                            val rTop = minOf(startPt.y, endPt.y)
                                            val rRight = maxOf(startPt.x, endPt.x)
                                            val rBottom = maxOf(startPt.y, endPt.y)
                                            val minWorldSide = 20f / state.scale.coerceAtLeast(0.2f)
                                            if (rRight - rLeft >= minWorldSide && rBottom - rTop >= minWorldSide) {
                                                val rect = Rect(rLeft, rTop, rRight, rBottom)
                                                polyBoundsForMatch = rect
                                                loopCopyForMatch = listOf(
                                                    Offset(rLeft, rTop),
                                                    Offset(rRight, rTop),
                                                    Offset(rRight, rBottom),
                                                    Offset(rLeft, rBottom)
                                                )
                                            }
                                        }
                                    } else {
                                        state.currentLassoLoop.clear()
                                        state.currentLassoLoop.add(worldPoint)

                                        try {
                                            drag(down.id) { change ->
                                                val isChangeAllowed = change.type == PointerType.Stylus || change.type == PointerType.Eraser || (isFingerDrawing && change.type == PointerType.Touch)
                                                if (isChangeAllowed) {
                                                    change.consume()
                                                    val curWorld = Offset((change.position.x - state.panX) / state.scale, (change.position.y - state.panY) / state.scale)
                                                    val lastPt = state.currentLassoLoop.lastOrNull()
                                                    val minStep = 5f / state.scale.coerceAtLeast(0.1f)
                                                    if (lastPt == null || (curWorld - lastPt).getDistanceSquared() >= minStep * minStep) {
                                                        state.currentLassoLoop.add(curWorld)
                                                    }
                                                }
                                            }
                                            if (state.currentLassoLoop.size >= 4) {
                                                val simplified = LassoHelper.simplifyPolygon(
                                                    state.currentLassoLoop,
                                                    minDistance = 10f / state.scale.coerceAtLeast(0.1f)
                                                )
                                                loopCopyForMatch = simplified
                                                polyBoundsForMatch = LassoHelper.computePolygonBounds(simplified, padding = 8f)
                                            }
                                        } finally {
                                            state.currentLassoLoop.clear()
                                        }
                                    }

                                    if (loopCopyForMatch != null) {
                                        val loopCopy = loopCopyForMatch
                                        val polyBounds = polyBoundsForMatch

                                        if (state.canvasType == NoteCanvasType.PDF_DOCUMENT && polyBounds != null && polyBounds.width >= 24f && polyBounds.height >= 24f) {
                                            // Di mode PDF: dukung deteksi konten teks/gambar/soal PDF secara langsung
                                            val matchedStrokes = state.strokes.filter {
                                                LassoHelper.isStrokeSelected(it, loopCopy, polyBounds) || LassoHelper.isStrokeInBounds(it, polyBounds)
                                            }.toMutableList()
                                            val matchedBoxes = state.textBoxes.filter { LassoHelper.isTextBoxSelected(it, loopCopy) }.toMutableList()
                                            val matchedImages = state.imageElements.filter { LassoHelper.isImageSelected(it, loopCopy) }.toMutableList()

                                            state.lassoSelection = LassoSelectionState(
                                                selectedStrokes = matchedStrokes,
                                                selectedTextBoxes = matchedBoxes,
                                                selectedImages = matchedImages,
                                                bounds = polyBounds,
                                                isRegionCapture = true,
                                                lassoPolygon = loopCopy
                                            )
                                        } else {
                                            val matchedStrokes = state.strokes.filter { LassoHelper.isStrokeSelected(it, loopCopy, polyBounds) }.toMutableList()
                                            val matchedBoxes = state.textBoxes.filter { LassoHelper.isTextBoxSelected(it, loopCopy) }.toMutableList()
                                            val wholeImages = state.imageElements.filter { LassoHelper.isWholeImageSelected(it, loopCopy) }.toMutableList()
                                            val overlappingImages = state.imageElements.filter { img ->
                                                if (img.isLocked) return@filter false
                                                val imgRect = Rect(img.x, img.y, img.x + img.width, img.y + img.height)
                                                (polyBounds != null && imgRect.overlaps(polyBounds)) || LassoHelper.isImageSelected(img, loopCopy)
                                            }.toMutableList()

                                            val effectiveImages = if (wholeImages.isNotEmpty()) wholeImages else overlappingImages

                                            if (wholeImages.isNotEmpty() || matchedBoxes.isNotEmpty() || matchedStrokes.isNotEmpty()) {
                                                val bounds = LassoHelper.computeCombinedBounds(matchedStrokes, matchedBoxes, wholeImages)
                                                val finalBounds = if (wholeImages.isEmpty() && polyBounds != null) polyBounds else bounds
                                                if (finalBounds != null) {
                                                    state.lassoSelection = LassoSelectionState(
                                                        selectedStrokes = matchedStrokes,
                                                        selectedTextBoxes = matchedBoxes,
                                                        selectedImages = effectiveImages,
                                                        bounds = finalBounds,
                                                        isRegionCapture = wholeImages.isEmpty() && effectiveImages.isNotEmpty(),
                                                        lassoPolygon = loopCopy
                                                    )
                                                }
                                            } else if (polyBounds != null && polyBounds.width >= 24f && polyBounds.height >= 24f) {
                                                val regionStrokes = state.strokes.filter {
                                                    LassoHelper.isStrokeInBounds(it, polyBounds) || LassoHelper.isStrokeSelected(it, loopCopy, polyBounds)
                                                }.toMutableList()
                                                val regionBoxes = state.textBoxes.filter {
                                                    LassoHelper.isTextBoxSelected(it, loopCopy)
                                                }.toMutableList()

                                                if (regionStrokes.isNotEmpty() || regionBoxes.isNotEmpty() || overlappingImages.isNotEmpty()) {
                                                    state.lassoSelection = LassoSelectionState(
                                                        selectedStrokes = regionStrokes,
                                                        selectedTextBoxes = regionBoxes,
                                                        selectedImages = overlappingImages,
                                                        bounds = polyBounds,
                                                        isRegionCapture = true,
                                                        lassoPolygon = loopCopy
                                                    )
                                                } else {
                                                    state.lassoSelection = null
                                                }
                                            } else {
                                                state.lassoSelection = null
                                                trySelectDiagramElement(worldPoint)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                )

                // Render in-progress Rectangular marquee and Freehand Lasso loop independently
                val rStart = lassoRectStart
                val rEnd = lassoRectCurrent
                if (rStart != null && rEnd != null &&
                    kotlin.math.abs(rEnd.x - rStart.x) * state.scale >= 6f &&
                    kotlin.math.abs(rEnd.y - rStart.y) * state.scale >= 6f
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
                        clipRect(0f, 0f, size.width, size.height) {
                            val sLeft = minOf(rStart.x, rEnd.x) * state.scale + state.panX
                            val sTop = minOf(rStart.y, rEnd.y) * state.scale + state.panY
                            val sRight = maxOf(rStart.x, rEnd.x) * state.scale + state.panX
                            val sBottom = maxOf(rStart.y, rEnd.y) * state.scale + state.panY
                            val rectSize = Size(sRight - sLeft, sBottom - sTop)
                            drawRect(color = AccentBlue.copy(alpha = 0.12f), topLeft = Offset(sLeft, sTop), size = rectSize, style = Fill)
                            drawRect(
                                color = AccentBlue,
                                topLeft = Offset(sLeft, sTop),
                                size = rectSize,
                                style = DrawStroke(
                                    width = 2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                                )
                            )
                        }
                    }
                }
                if (state.currentLassoLoop.size >= 2) {
                    Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
                        clipRect(0f, 0f, size.width, size.height) {
                            val path = Path().apply {
                                val p0 = state.currentLassoLoop[0]
                                moveTo(p0.x * state.scale + state.panX, p0.y * state.scale + state.panY)
                                for (i in 1 until state.currentLassoLoop.size) {
                                    val p = state.currentLassoLoop[i]
                                    lineTo(p.x * state.scale + state.panX, p.y * state.scale + state.panY)
                                }
                            }
                            drawPath(path = path, color = AccentBlue.copy(alpha = 0.12f), style = Fill)
                            drawPath(
                                path = path,
                                color = AccentBlue,
                                style = DrawStroke(
                                    width = 2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                                )
                            )
                        }
                    }
                }

                // Render Lasso Selection Marquee & Action Menu
                val curSel = state.lassoSelection
                if (curSel != null && !curSel.isEmpty) {
                    var isTransformingLasso by remember { mutableStateOf(false) }
                    Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
                        val sel = state.lassoSelection ?: return@Canvas
                        if (sel.isEmpty) return@Canvas
                        val dragOff = lassoDragOffset
                        val sc = lassoScaleFactor
                        val rotDeg = lassoRotationDeg
                        val piv = if (sc != 1f || rotDeg != 0f) lassoScalePivot else sel.bounds.center
                        val wLeft = if (sc != 1f) piv.x + (sel.bounds.left - piv.x) * sc else sel.bounds.left + dragOff.x
                        val wTop = if (sc != 1f) piv.y + (sel.bounds.top - piv.y) * sc else sel.bounds.top + dragOff.y
                        val wRight = if (sc != 1f) piv.x + (sel.bounds.right - piv.x) * sc else sel.bounds.right + dragOff.x
                        val wBottom = if (sc != 1f) piv.y + (sel.bounds.bottom - piv.y) * sc else sel.bounds.bottom + dragOff.y
                        val sLeft = wLeft * state.scale + state.panX
                        val sTop = wTop * state.scale + state.panY
                        val sRight = wRight * state.scale + state.panX
                        val sBottom = wBottom * state.scale + state.panY
                        val sWidth = maxOf(40f, sRight - sLeft)
                        val sHeight = maxOf(40f, sBottom - sTop)

                        clipRect(0f, 0f, size.width, size.height) {
                            if (dragOff != Offset.Zero && state.connectorBindings.isNotEmpty()) {
                                val activeStrokeSet = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Stroke, Boolean>())
                                state.strokes.forEach { activeStrokeSet.add(it) }
                                val selStrokeSet = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Stroke, Boolean>())
                                sel.selectedStrokes.forEach { selStrokeSet.add(it) }
                                val selTbIds = sel.selectedTextBoxes.mapTo(HashSet()) { it.id }
                                val selImgIds = sel.selectedImages.mapTo(HashSet()) { it.id }

                                fun isAnchorSelected(a: ShapeAnchorPoint?): Boolean {
                                    if (a == null) return false
                                    return (a.targetStroke != null && a.targetStroke in selStrokeSet) ||
                                        (a.targetTextBoxId != null && a.targetTextBoxId in selTbIds) ||
                                        (a.targetImageId != null && a.targetImageId in selImgIds)
                                }

                                for (b in state.connectorBindings) {
                                    if (b.connectorStroke !in activeStrokeSet) continue
                                    val startMoved = isAnchorSelected(b.startAnchor)
                                    val endMoved = isAnchorSelected(b.endAnchor)
                                    if (!(startMoved xor endMoved)) continue

                                    val baseStart = b.startAnchor?.position ?: b.startFreePoint
                                    val baseEnd = b.endAnchor?.position ?: b.endFreePoint
                                    val liveStart = if (startMoved) baseStart + dragOff else baseStart
                                    val liveEnd = if (endMoved) baseEnd + dragOff else baseEnd
                                    val worldPts = ShapeRecognizer.buildConnectorPathPoints(
                                        start = liveStart,
                                        end = liveEnd,
                                        lineType = b.lineType,
                                        startNormal = b.startAnchor?.normal,
                                        endNormal = b.endAnchor?.normal
                                    )
                                    if (worldPts.size >= 2) {
                                        val connColor = Color(b.connectorStroke.brush.colorIntArgb)
                                        val connW = b.connectorStroke.brush.size * state.scale
                                        val path = Path().apply {
                                            moveTo(worldPts.first().x * state.scale + state.panX, worldPts.first().y * state.scale + state.panY)
                                            for (pi in 1 until worldPts.size) {
                                                val p = worldPts[pi]
                                                lineTo(p.x * state.scale + state.panX, p.y * state.scale + state.panY)
                                            }
                                        }
                                        drawPath(path = path, color = connColor, style = DrawStroke(width = connW))

                                        val sX = liveStart.x * state.scale + state.panX
                                        val sY = liveStart.y * state.scale + state.panY
                                        val eX = liveEnd.x * state.scale + state.panX
                                        val eY = liveEnd.y * state.scale + state.panY
                                        val screenDist = kotlin.math.hypot((eX - sX).toDouble(), (eY - sY).toDouble()).toFloat()
                                        val headLen = minOf(32f * state.scale, maxOf(14f * state.scale, screenDist * 0.25f))
                                        val headAngle = Math.toRadians(32.0).toFloat()

                                        fun drawLiveEp(tipW: Offset, prevW: Offset, ep: ConnectorEndpoint) {
                                            val tx = tipW.x * state.scale + state.panX
                                            val ty = tipW.y * state.scale + state.panY
                                            val px = prevW.x * state.scale + state.panX
                                            val py = prevW.y * state.scale + state.panY
                                            when (ep) {
                                                ConnectorEndpoint.NONE -> Unit
                                                ConnectorEndpoint.ARROW -> {
                                                    val ang = kotlin.math.atan2(ty - py, tx - px)
                                                    drawLine(connColor, Offset(tx, ty), Offset(tx - headLen * kotlin.math.cos(ang - headAngle), ty - headLen * kotlin.math.sin(ang - headAngle)), connW)
                                                    drawLine(connColor, Offset(tx, ty), Offset(tx - headLen * kotlin.math.cos(ang + headAngle), ty - headLen * kotlin.math.sin(ang + headAngle)), connW)
                                                }
                                                ConnectorEndpoint.DOT -> {
                                                    drawCircle(connColor, radius = maxOf(5f * state.scale, connW * 1.2f), center = Offset(tx, ty))
                                                }
                                            }
                                        }
                                        drawLiveEp(worldPts.first(), worldPts[1], b.startEndpoint)
                                        drawLiveEp(worldPts.last(), worldPts[worldPts.size - 2], b.endEndpoint)
                                    }
                                }
                            }

                            val rotPivotScreen = Offset(
                                piv.x * state.scale + state.panX,
                                piv.y * state.scale + state.panY
                            )
                            val selectionBlue = Color(0xFF4F7DF3)
                            if (rotDeg != 0f) {
                                rotate(degrees = rotDeg, pivot = rotPivotScreen) {
                                    drawRect(
                                        color = selectionBlue,
                                        topLeft = Offset(sLeft, sTop),
                                        size = Size(sWidth, sHeight),
                                        style = DrawStroke(
                                            width = 1.5.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
                                        )
                                    )
                                }
                            } else {
                                drawRect(
                                    color = selectionBlue,
                                    topLeft = Offset(sLeft, sTop),
                                    size = Size(sWidth, sHeight),
                                    style = DrawStroke(
                                        width = 1.5.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
                                    )
                                )
                            }
                        }
                    }

                    // Goodnotes-style 4 Blue Corner Dots + Right-Side Rotation Lever for Lasso & Template Elements/Stamps
                    if (curSel.selectedStrokes.isNotEmpty() || curSel.selectedTextBoxes.isNotEmpty() || curSel.selectedImages.isNotEmpty()) {
                        var transformStartDistPx by remember { mutableFloatStateOf(1f) }
                        var transformStartAngleRad by remember { mutableFloatStateOf(0f) }

                        val commitLassoTransform: () -> Unit = {
                            isTransformingLasso = false
                            val sel = state.lassoSelection
                            val factor = lassoScaleFactor
                            val deg = lassoRotationDeg
                            val pivot = lassoScalePivot
                            val hasScale = kotlin.math.abs(factor - 1f) > 0.01f
                            val hasRotate = kotlin.math.abs(deg) > 0.5f

                            if (sel != null && (hasScale || hasRotate)) {
                                val rad = if (hasRotate) Math.toRadians(deg.toDouble()).toFloat() else 0f
                                for (i in sel.selectedTextBoxes.indices) {
                                    val box = sel.selectedTextBoxes[i]
                                    val c = Offset(box.x + box.width * 0.5f, box.y + box.height * 0.5f)
                                    val scaledC = Offset(
                                        pivot.x + (c.x - pivot.x) * factor,
                                        pivot.y + (c.y - pivot.y) * factor
                                    )
                                    val finalC = if (hasRotate) ShapeRecognizer.rotatePoint(scaledC, rad, pivot) else scaledC
                                    val newW = (box.width * factor).coerceAtLeast(60f)
                                    val newH = (box.height * factor).coerceAtLeast(40f)
                                    val updated = box.copy(
                                        x = finalC.x - newW * 0.5f,
                                        y = finalC.y - newH * 0.5f,
                                        width = newW,
                                        height = newH,
                                        rotationDegrees = if (hasRotate) box.rotationDegrees + deg else box.rotationDegrees
                                    )
                                    sel.selectedTextBoxes[i] = updated
                                    val idx = state.textBoxes.indexOfFirst { it.id == box.id }
                                    if (idx != -1) state.textBoxes[idx] = updated
                                }
                                for (i in sel.selectedImages.indices) {
                                    val img = sel.selectedImages[i]
                                    val c = Offset(img.x + img.width * 0.5f, img.y + img.height * 0.5f)
                                    val scaledC = Offset(
                                        pivot.x + (c.x - pivot.x) * factor,
                                        pivot.y + (c.y - pivot.y) * factor
                                    )
                                    val finalC = if (hasRotate) ShapeRecognizer.rotatePoint(scaledC, rad, pivot) else scaledC
                                    val newW = (img.width * factor).coerceAtLeast(40f)
                                    val newH = (img.height * factor).coerceAtLeast(40f)
                                    val updated = img.copy(
                                        x = finalC.x - newW * 0.5f,
                                        y = finalC.y - newH * 0.5f,
                                        width = newW,
                                        height = newH,
                                        rotationDegrees = if (hasRotate) img.rotationDegrees + deg else img.rotationDegrees
                                    )
                                    sel.selectedImages[i] = updated
                                    val idx = state.imageElements.indexOfFirst { it.id == img.id }
                                    if (idx != -1) state.imageElements[idx] = updated
                                }
                                if (sel.selectedStrokes.isNotEmpty()) {
                                    val oldStrokes = sel.selectedStrokes.toList()
                                    lassoCommitJob?.cancel()
                                    lassoCommitJob = coroutineScope.launch {
                                        val transformedStrokes = withContext(Dispatchers.Default) {
                                            ArrayList<Stroke>(oldStrokes.size).apply {
                                                for (i in oldStrokes.indices) {
                                                    var s = oldStrokes[i]
                                                    if (hasScale) {
                                                        s = ShapeRecognizer.scaleStroke(s, factor, pivot)
                                                    }
                                                    if (hasRotate) {
                                                        s = ShapeRecognizer.rotateStroke(s, rad, pivot)
                                                    }
                                                    add(s)
                                                }
                                            }
                                        }
                                        Snapshot.withMutableSnapshot {
                                            val indexMap = java.util.IdentityHashMap<Stroke, Int>(state.strokes.size)
                                            for (idx in state.strokes.indices) {
                                                indexMap[state.strokes[idx]] = idx
                                            }
                                            val strokeRemap = java.util.IdentityHashMap<Stroke, Stroke>(oldStrokes.size)
                                            for (i in oldStrokes.indices) {
                                                val oldStroke = oldStrokes[i]
                                                val newStroke = transformedStrokes[i]
                                                strokeRemap[oldStroke] = newStroke
                                                state.strokeLineStyles[oldStroke]?.let { state.strokeLineStyles[newStroke] = it }
                                                state.strokeAudioTimestamps[oldStroke]?.let { state.strokeAudioTimestamps[newStroke] = it }
                                                val idxInMain = indexMap[oldStroke]
                                                if (idxInMain != null) {
                                                    state.strokes[idxInMain] = newStroke
                                                }
                                                if (i < sel.selectedStrokes.size && sel.selectedStrokes[i] === oldStroke) {
                                                    sel.selectedStrokes[i] = newStroke
                                                }
                                            }
                                            rebindAndRegenerateConnectors(strokeRemap, 0f, 0f)
                                            val latestSel = state.lassoSelection
                                            if (latestSel != null) {
                                                val newBounds = LassoHelper.computeCombinedBounds(
                                                    latestSel.selectedStrokes,
                                                    latestSel.selectedTextBoxes,
                                                    latestSel.selectedImages
                                                ) ?: latestSel.bounds
                                                state.lassoSelection = latestSel.copy(bounds = newBounds)
                                            }
                                            lassoHiddenStrokes = emptySet()
                                            lassoMovingStrokes = emptyList()
                                            lassoDragOffset = Offset.Zero
                                            lassoScaleFactor = 1f
                                            lassoRotationDeg = 0f
                                        }
                                        lassoCommitJob = null
                                        state.commitUndoTransactionIfChanged()
                                        state.saveActivePageData()
                                    }
                                } else {
                                    val newBounds = LassoHelper.computeCombinedBounds(
                                        sel.selectedStrokes,
                                        sel.selectedTextBoxes,
                                        sel.selectedImages
                                    ) ?: sel.bounds
                                    state.lassoSelection = sel.copy(bounds = newBounds)
                                    lassoHiddenStrokes = emptySet()
                                    lassoMovingStrokes = emptyList()
                                    lassoDragOffset = Offset.Zero
                                    lassoScaleFactor = 1f
                                    lassoRotationDeg = 0f
                                    state.commitUndoTransactionIfChanged()
                                    state.saveActivePageData()
                                }
                            } else {
                                lassoHiddenStrokes = emptySet()
                                lassoMovingStrokes = emptyList()
                                lassoDragOffset = Offset.Zero
                                lassoScaleFactor = 1f
                                lassoRotationDeg = 0f
                            }
                        }

                        val cancelLassoTransform: () -> Unit = {
                            isTransformingLasso = false
                            lassoHiddenStrokes = emptySet()
                            lassoMovingStrokes = emptyList()
                            lassoDragOffset = Offset.Zero
                            lassoScaleFactor = 1f
                            lassoRotationDeg = 0f
                        }

                        // Helper to compute live rotated & scaled screen position for any point in sel.bounds
                        fun lassoWorldToScreen(wx: Float, wy: Float): Offset {
                            val sel = state.lassoSelection ?: return Offset(-1000f, -1000f)
                            val dragOff = lassoDragOffset
                            val sc = lassoScaleFactor
                            val rotDeg = lassoRotationDeg
                            val piv = if (sc != 1f || rotDeg != 0f) lassoScalePivot else sel.bounds.center
                            val sx = if (sc != 1f) piv.x + (wx - piv.x) * sc else wx + dragOff.x
                            val sy = if (sc != 1f) piv.y + (wy - piv.y) * sc else wy + dragOff.y
                            val pt = if (rotDeg != 0f) {
                                ShapeRecognizer.rotatePoint(
                                    Offset(sx, sy),
                                    Math.toRadians(rotDeg.toDouble()).toFloat(),
                                    piv
                                )
                            } else {
                                Offset(sx, sy)
                            }
                            return Offset(pt.x * state.scale + state.panX, pt.y * state.scale + state.panY)
                        }

                        // 4 Blue Circular Corner Resize Handles
                        val cornerSpecs = listOf(
                            0 to { s: Rect -> Offset(s.left, s.top) },
                            1 to { s: Rect -> Offset(s.right, s.top) },
                            2 to { s: Rect -> Offset(s.left, s.bottom) },
                            3 to { s: Rect -> Offset(s.right, s.bottom) }
                        )
                        cornerSpecs.forEach { (cornerId, cornerWorldFn) ->
                            Box(
                                modifier = Modifier
                                    .zIndex(18f)
                                    .offset {
                                        val sel = state.lassoSelection
                                        if (sel != null && !sel.isEmpty) {
                                            val wPt = cornerWorldFn(sel.bounds)
                                            val sPt = lassoWorldToScreen(wPt.x, wPt.y)
                                            IntOffset(
                                                x = (sPt.x - 18.dp.toPx()).roundToInt(),
                                                y = (sPt.y - 18.dp.toPx()).roundToInt()
                                            )
                                        } else {
                                            IntOffset(-1000, -1000)
                                        }
                                    }
                                    .size(36.dp)
                                    .pointerInput(state.note.id, cornerId) {
                                        var curScreenPos = Offset.Zero
                                        detectDragGestures(
                                            onDragStart = { startOffset ->
                                                val sel = state.lassoSelection ?: return@detectDragGestures
                                                beginLassoMove(sel)
                                                val pivot = sel.bounds.center
                                                lassoScalePivot = pivot
                                                lassoRotationPivot = pivot
                                                lassoScaleFactor = 1f
                                                lassoRotationDeg = 0f
                                                isTransformingLasso = true

                                                val wPt = cornerWorldFn(sel.bounds)
                                                val boxOriginX = wPt.x * state.scale + state.panX - 18.dp.toPx()
                                                val boxOriginY = wPt.y * state.scale + state.panY - 18.dp.toPx()
                                                curScreenPos = Offset(boxOriginX + startOffset.x, boxOriginY + startOffset.y)
                                                val screenPivotX = pivot.x * state.scale + state.panX
                                                val screenPivotY = pivot.y * state.scale + state.panY
                                                transformStartDistPx = kotlin.math.hypot(
                                                    (curScreenPos.x - screenPivotX).toDouble(),
                                                    (curScreenPos.y - screenPivotY).toDouble()
                                                ).toFloat().coerceAtLeast(24f)
                                            },
                                            onDragEnd = commitLassoTransform,
                                            onDragCancel = cancelLassoTransform,
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                curScreenPos += dragAmount
                                                val screenPivotX = lassoScalePivot.x * state.scale + state.panX
                                                val screenPivotY = lassoScalePivot.y * state.scale + state.panY
                                                val curDist = kotlin.math.hypot(
                                                    (curScreenPos.x - screenPivotX).toDouble(),
                                                    (curScreenPos.y - screenPivotY).toDouble()
                                                ).toFloat()
                                                lassoScaleFactor = (curDist / transformStartDistPx).coerceIn(0.35f, 3.5f)
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .shadow(1.5.dp, CircleShape)
                                        .clip(CircleShape)
                                        .background(Color(0xFF4F7DF3))
                                        .border(1.2.dp, Color.White, CircleShape)
                                )
                            }
                        }

                        // Right-Side Extending Blue Rotation Lever
                        Box(
                            modifier = Modifier
                                .zIndex(18f)
                                .offset {
                                    val sel = state.lassoSelection
                                    if (sel != null && !sel.isEmpty) {
                                        val sRightCenter = lassoWorldToScreen(
                                            sel.bounds.right,
                                            (sel.bounds.top + sel.bounds.bottom) * 0.5f
                                        )
                                        IntOffset(
                                            x = sRightCenter.x.roundToInt(),
                                            y = (sRightCenter.y - 22.dp.toPx()).roundToInt()
                                        )
                                    } else {
                                        IntOffset(-1000, -1000)
                                    }
                                }
                                .size(width = 52.dp, height = 44.dp)
                                .graphicsLayer {
                                    rotationZ = lassoRotationDeg
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .pointerInput(state.note.id, "lasso_rotate") {
                                    var curScreenPos = Offset.Zero
                                    detectDragGestures(
                                        onDragStart = { startOffset ->
                                            val sel = state.lassoSelection ?: return@detectDragGestures
                                            beginLassoMove(sel)
                                            val pivot = sel.bounds.center
                                            lassoScalePivot = pivot
                                            lassoRotationPivot = pivot
                                            lassoScaleFactor = 1f
                                            lassoRotationDeg = 0f
                                            isTransformingLasso = true

                                            val sRightCenter = lassoWorldToScreen(
                                                sel.bounds.right,
                                                (sel.bounds.top + sel.bounds.bottom) * 0.5f
                                            )
                                            curScreenPos = Offset(
                                                sRightCenter.x + startOffset.x,
                                                sRightCenter.y - 22.dp.toPx() + startOffset.y
                                            )
                                            val screenPivotX = pivot.x * state.scale + state.panX
                                            val screenPivotY = pivot.y * state.scale + state.panY
                                            transformStartAngleRad = kotlin.math.atan2(
                                                (curScreenPos.y - screenPivotY).toDouble(),
                                                (curScreenPos.x - screenPivotX).toDouble()
                                            ).toFloat()
                                        },
                                        onDragEnd = commitLassoTransform,
                                        onDragCancel = cancelLassoTransform,
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val rotRad = Math.toRadians(lassoRotationDeg.toDouble())
                                            val cosR = kotlin.math.cos(rotRad).toFloat()
                                            val sinR = kotlin.math.sin(rotRad).toFloat()
                                            val screenDeltaX = dragAmount.x * cosR - dragAmount.y * sinR
                                            val screenDeltaY = dragAmount.x * sinR + dragAmount.y * cosR
                                            curScreenPos += Offset(screenDeltaX, screenDeltaY)

                                            val screenPivotX = lassoScalePivot.x * state.scale + state.panX
                                            val screenPivotY = lassoScalePivot.y * state.scale + state.panY
                                            val curAngle = kotlin.math.atan2(
                                                (curScreenPos.y - screenPivotY).toDouble(),
                                                (curScreenPos.x - screenPivotX).toDouble()
                                            ).toFloat()
                                            var diffDeg = Math.toDegrees((curAngle - transformStartAngleRad).toDouble()).toFloat()
                                            while (diffDeg > 180f) diffDeg -= 360f
                                            while (diffDeg < -180f) diffDeg += 360f
                                            lassoRotationDeg = if (kotlin.math.abs(diffDeg) < 2.5f) 0f else diffDeg
                                        }
                                    )
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .width(26.dp)
                                    .height(1.8.dp)
                                    .background(Color(0xFF4F7DF3))
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .offset(x = 24.dp)
                                    .size(12.dp)
                                    .shadow(2.dp, CircleShape)
                                    .clip(CircleShape)
                                    .background(if (isTransformingLasso) Color(0xFF2563EB) else Color(0xFF4F7DF3))
                                    .border(1.5.dp, Color.White, CircleShape)
                            )
                            if (isTransformingLasso) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFF0F172A).copy(alpha = 0.88f),
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(y = (-12).dp)
                                        .wrapContentSize(unbounded = true)
                                ) {
                                    Text(
                                        text = "${lassoRotationDeg.roundToInt()}°",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        // Scale percentage badge when resizing from a corner
                        if (isTransformingLasso && kotlin.math.abs(lassoScaleFactor - 1f) > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .zIndex(19f)
                                    .offset {
                                        val sel = state.lassoSelection
                                        if (sel != null && !sel.isEmpty) {
                                            val sPt = lassoWorldToScreen(sel.bounds.right, sel.bounds.bottom)
                                            IntOffset((sPt.x + 12.dp.toPx()).roundToInt(), (sPt.y - 12.dp.toPx()).roundToInt())
                                        } else {
                                            IntOffset(-1000, -1000)
                                        }
                                    }
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFF4F7DF3),
                                    shadowElevation = 2.dp
                                ) {
                                    Text(
                                        text = "${(lassoScaleFactor * 100).roundToInt()}%",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Floating Action Menu (Follows selection bounds dynamically, hidden while rotating/resizing)
                    if (!isTransformingLasso) {
                    Box(
                        modifier = Modifier
                            .zIndex(18f)
                            .offset {
                                val sel = state.lassoSelection
                                if (sel != null && !sel.isEmpty) {
                                    val dragOff = lassoDragOffset
                                    val sLeft = (sel.bounds.left + dragOff.x) * state.scale + state.panX
                                    val sTop = (sel.bounds.top + dragOff.y) * state.scale + state.panY
                                    val sRight = (sel.bounds.right + dragOff.x) * state.scale + state.panX
                                    val sBottom = (sel.bounds.bottom + dragOff.y) * state.scale + state.panY
                                    val sWidth = maxOf(40f, sRight - sLeft)

                                    val topSafePx = 136.dp.toPx()
                                    val bottomSafePx = if (viewportSize.height > 0) {
                                        (viewportSize.height - 88.dp.toPx()).coerceAtLeast(topSafePx)
                                    } else {
                                        topSafePx
                                    }
                                    val aboveY = sTop - 56.dp.toPx()
                                    val belowY = sBottom + 14.dp.toPx()
                                    val resolvedY = when {
                                        aboveY >= topSafePx -> aboveY
                                        belowY <= bottomSafePx -> belowY
                                        else -> aboveY.coerceIn(topSafePx, bottomSafePx)
                                    }
                                    val minX = 16.dp.toPx()
                                    val maxX = if (viewportSize.width > 0) {
                                        (viewportSize.width - 360.dp.toPx()).coerceAtLeast(minX)
                                    } else {
                                        10_000f
                                    }
                                    IntOffset(
                                        x = (sLeft + sWidth / 2f - 190.dp.toPx()).coerceIn(minX, maxX).roundToInt(),
                                        y = resolvedY.roundToInt()
                                    )
                                } else {
                                    IntOffset.Zero
                                }
                            }
                    ) {
                        val hasAiContent = curSel.selectedStrokes.isNotEmpty() ||
                                curSel.selectedTextBoxes.isNotEmpty() ||
                                curSel.selectedImages.isNotEmpty() ||
                                curSel.isRegionCapture ||
                                state.canvasType == NoteCanvasType.PDF_DOCUMENT
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = LernspaceSurfaceCard,
                            shadowElevation = 8.dp,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.widthIn(max = 420.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Geser (pinned left, tidak ikut horizontalScroll agar drag mulus)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier
                                        .pointerInput(state.note.id, state.lassoSelection == null) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    state.lassoSelection?.let { beginLassoMove(it) }
                                                },
                                                onDragEnd = {
                                                    commitLassoMove(state.lassoSelection)
                                                },
                                                onDragCancel = {
                                                    commitLassoMove(state.lassoSelection)
                                                }
                                            ) { change, dragAmount ->
                                                change.consume()
                                                val sel = state.lassoSelection ?: return@detectDragGestures
                                                val dx = dragAmount.x / state.scale
                                                val dy = dragAmount.y / state.scale
                                                if (dx != 0f || dy != 0f) {
                                                    lassoDragOffset += Offset(dx, dy)
                                                    for (box in sel.selectedTextBoxes) {
                                                        box.x += dx
                                                        box.y += dy
                                                    }
                                                    for (img in sel.selectedImages) {
                                                        img.x += dx
                                                        img.y += dy
                                                    }
                                                }
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Filled.OpenWith, contentDescription = "Geser", tint = LernspaceTextPrimary, modifier = Modifier.size(15.dp))
                                    Text("Geser", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LernspaceTextPrimary)
                                }

                                VerticalDivider(modifier = Modifier.height(16.dp), color = LernspaceBorder)

                                // Bagian tengah scrollable 1 baris
                                Row(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .horizontalScroll(rememberScrollState()),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (hasAiContent) {
                                        // 📈 Tombol Langsung Buka Grafik jika Terdeteksi Fungsi / Lingkaran dari Kotak Teks
                                        val mathFormula = state.lassoSelection?.selectedTextBoxes?.firstOrNull()?.text?.trim() ?: ""
                                        val isGraphable2D = mathFormula.isNotBlank() && MathPlotHelper.isPlottableFunction(mathFormula)
                                        val isGraphable3D = mathFormula.isNotBlank() && isPlottable3DEquation(mathFormula)
                                        if (isGraphable2D) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = LernspaceDark,
                                                modifier = Modifier.clickable {
                                                    onOpenGraph(cleanLatexFormula(mathFormula))
                                                    state.lassoSelection = null
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(Icons.Filled.ShowChart, contentDescription = "Grafik 2D", tint = Color.White, modifier = Modifier.size(13.dp))
                                                    Text("Grafik 2D", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                }
                                            }
                                        }
                                        if (isGraphable3D) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = LernspaceSurfaceLow,
                                                border = BorderStroke(1.dp, LernspaceBorder),
                                                modifier = Modifier.clickable {
                                                    onOpen3DLab(cleanLatexFormula(mathFormula))
                                                    state.lassoSelection = null
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(Icons.Filled.ViewInAr, contentDescription = "GeoNix 3D", tint = LernspaceDark, modifier = Modifier.size(13.dp))
                                                    Text("GeoNix 3D", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                                                }
                                            }
                                        }

                                        // AI Tutor (Tombol Utama)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = LernspaceDark,
                                            modifier = Modifier.clickable {
                                                lassoAiCustomPrompt = ""
                                                triggerLassoAi(curSel, "", LassoAiMode.AI_TUTOR)
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Tutor", tint = LernspaceSurfaceCard, modifier = Modifier.size(13.dp))
                                                Text("AI Tutor", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LernspaceSurfaceCard)
                                            }
                                        }

                                        // Ubah ke Rumus, Cek Langkah (Socratic Red Pen), Soal Serupa
                                        LassoAiMode.entries.filter { it != LassoAiMode.AI_TUTOR }.forEach { mode ->
                                            val isCheckMode = mode == LassoAiMode.CHECK
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isCheckMode) Color(0xFFFEF2F2) else LernspaceSurfaceLow,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isCheckMode) Color(0xFFFCA5A5) else LernspaceBorder
                                                ),
                                                modifier = Modifier.clickable {
                                                    if (isCheckMode) {
                                                        triggerRedPenCheck(
                                                            curSel.bounds,
                                                            curSel.selectedStrokes.toList(),
                                                            curSel.selectedTextBoxes.toList(),
                                                            curSel.selectedImages.toList(),
                                                            curSel
                                                        )
                                                    } else {
                                                        lassoAiCustomPrompt = ""
                                                        triggerLassoAi(curSel, "", mode)
                                                    }
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    if (mode == LassoAiMode.FORMULA) {
                                                        Icon(Icons.Filled.Functions, contentDescription = null, tint = LernspaceDark, modifier = Modifier.size(12.dp))
                                                    } else if (isCheckMode) {
                                                        Icon(Icons.Filled.EditNote, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(13.dp))
                                                    }
                                                    Text(
                                                        text = if (isCheckMode) l10n("Check Steps", "Cek Langkah") else mode.label,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (isCheckMode) FontWeight.SemiBold else FontWeight.Medium,
                                                        color = if (isCheckMode) Color(0xFFB91C1C) else LernspaceTextPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (curSel.selectedStrokes.isNotEmpty()) {
                                        // Ganti Warna Stroke Lasso
                                        val lassoColors = listOf(
                                            Color(0xFF0F172A), // Dark Charcoal
                                            AccentBlue,        // Biru
                                            AccentRed,         // Merah
                                            Color(0xFF059669), // Hijau
                                            Color(0xFFD97706)  // Amber / Oranye
                                        )
                                        lassoColors.forEach { col ->
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(col)
                                                    .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                                                    .clickable {
                                                        state.pushUndoSnapshot()
                                                        for (i in curSel.selectedStrokes.indices) {
                                                            val oldStroke = curSel.selectedStrokes[i]
                                                            val recolored = ShapeRecognizer.recolorStroke(oldStroke, col)
                                                            state.strokeAudioTimestamps[oldStroke]?.let { state.strokeAudioTimestamps[recolored] = it }
                                                            val idxInMain = state.strokes.indexOf(oldStroke)
                                                            if (idxInMain != -1) {
                                                                state.strokes[idxInMain] = recolored
                                                            }
                                                            curSel.selectedStrokes[i] = recolored
                                                        }
                                                        state.saveActivePageData()
                                                    }
                                            )
                                        }

                                        VerticalDivider(modifier = Modifier.height(16.dp), color = LernspaceBorder)
                                    }

                                    // Simpan ke Elements Library
                                    if (curSel.selectedStrokes.isNotEmpty() || curSel.selectedTextBoxes.isNotEmpty() || curSel.selectedImages.isNotEmpty()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = LernspaceSurfaceLow,
                                            border = BorderStroke(1.dp, LernspaceBorder),
                                            modifier = Modifier.clickable { showSaveElementDialog = true }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(Icons.Filled.Layers, contentDescription = "Simpan Element", tint = LernspaceTextPrimary, modifier = Modifier.size(13.dp))
                                                Text("Simpan Element", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = LernspaceTextPrimary)
                                            }
                                        }
                                    }

                                    // Duplikat
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = LernspaceSurfaceLow,
                                        border = BorderStroke(1.dp, LernspaceBorder),
                                        modifier = Modifier.clickable {
                                            val sel = state.lassoSelection ?: return@clickable
                                            val offsetDelta = 35f
                                            state.pushUndoSnapshot()

                                            // 1. Duplikasi strokes jika ada
                                            if (sel.selectedStrokes.isNotEmpty()) {
                                                val newDuplicates = sel.selectedStrokes.map { ShapeRecognizer.translateStroke(it, offsetDelta, offsetDelta) }
                                                state.strokes.addAll(newDuplicates)
                                                sel.selectedStrokes.clear()
                                                sel.selectedStrokes.addAll(newDuplicates)
                                            }

                                            // 2. Duplikasi images utuh jika ada (hanya saat seleksi seluruh gambar, bukan region crop)
                                            if (sel.selectedImages.isNotEmpty() && !sel.isRegionCapture) {
                                                val newImgDups = sel.selectedImages.map { img ->
                                                    img.copy(
                                                        id = UUID.randomUUID().toString(),
                                                        x = img.x + offsetDelta,
                                                        y = img.y + offsetDelta,
                                                        isSelected = false
                                                    )
                                                }
                                                state.imageElements.addAll(newImgDups)
                                            }

                                            // 3. Jika region capture pada PDF atau Gambar (crop potongan ke catatan baru)
                                            if (sel.isRegionCapture) {
                                                if (state.canvasType == NoteCanvasType.PDF_DOCUMENT) {
                                                    state.pdfPageBitmap?.let { pdfImageBitmap ->
                                                        runCatching {
                                                            val pdfBmp = pdfImageBitmap.asAndroidBitmap()
                                                            if (!pdfBmp.isRecycled) {
                                                                val scaleX = pdfBmp.width.toFloat() / state.pdfPageWorldWidth.coerceAtLeast(1f)
                                                                val scaleY = pdfBmp.height.toFloat() / state.pdfPageWorldHeight.coerceAtLeast(1f)
                                                                val leftPx = (sel.bounds.left * scaleX).roundToInt().coerceIn(0, pdfBmp.width - 1)
                                                                val topPx = (sel.bounds.top * scaleY).roundToInt().coerceIn(0, pdfBmp.height - 1)
                                                                val rightPx = (sel.bounds.right * scaleX).roundToInt().coerceIn(leftPx + 1, pdfBmp.width)
                                                                val bottomPx = (sel.bounds.bottom * scaleY).roundToInt().coerceIn(topPx + 1, pdfBmp.height)
                                                                val cropW = rightPx - leftPx
                                                                val cropH = bottomPx - topPx
                                                                if (cropW > 4 && cropH > 4) {
                                                                    val cropped = android.graphics.Bitmap.createBitmap(pdfBmp, leftPx, topPx, cropW, cropH)
                                                                    val newElem = ImageElement(
                                                                        id = UUID.randomUUID().toString(),
                                                                        bitmap = cropped.asImageBitmap(),
                                                                        x = sel.bounds.left + offsetDelta,
                                                                        y = sel.bounds.top + offsetDelta,
                                                                        width = sel.bounds.width,
                                                                        height = sel.bounds.height
                                                                    )
                                                                    state.imageElements.add(newElem)
                                                                }
                                                            }
                                                        }
                                                    }
                                                } else if (sel.selectedImages.isNotEmpty()) {
                                                    val img = sel.selectedImages.firstOrNull()
                                                    if (img != null) {
                                                        runCatching {
                                                            val src = img.bitmap.asAndroidBitmap()
                                                            if (!src.isRecycled) {
                                                                val scaleX = src.width.toFloat() / img.width.coerceAtLeast(1f)
                                                                val scaleY = src.height.toFloat() / img.height.coerceAtLeast(1f)
                                                                val intersectLeft = maxOf(sel.bounds.left, img.x)
                                                                val intersectTop = maxOf(sel.bounds.top, img.y)
                                                                val cropX = ((intersectLeft - img.x) * scaleX).roundToInt().coerceIn(0, src.width - 1)
                                                                val cropY = ((intersectTop - img.y) * scaleY).roundToInt().coerceIn(0, src.height - 1)
                                                                val cropW = (sel.bounds.width * scaleX).roundToInt().coerceIn(1, src.width - cropX)
                                                                val cropH = (sel.bounds.height * scaleY).roundToInt().coerceIn(1, src.height - cropY)
                                                                if (cropW > 4 && cropH > 4) {
                                                                    val cropped = android.graphics.Bitmap.createBitmap(src, cropX, cropY, cropW, cropH)
                                                                    val newElem = ImageElement(
                                                                        id = UUID.randomUUID().toString(),
                                                                        bitmap = cropped.asImageBitmap(),
                                                                        x = sel.bounds.left + offsetDelta,
                                                                        y = sel.bounds.top + offsetDelta,
                                                                        width = sel.bounds.width,
                                                                        height = sel.bounds.height
                                                                    )
                                                                    state.imageElements.add(newElem)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            val newBounds = sel.bounds.translate(Offset(offsetDelta, offsetDelta))
                                            state.lassoSelection = sel.copy(bounds = newBounds)
                                            state.saveActivePageData()
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Duplikat", tint = LernspaceTextPrimary, modifier = Modifier.size(13.dp))
                                            Text("Duplikat", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = LernspaceTextPrimary)
                                        }
                                    }

                                    if (curSel.selectedImages.isNotEmpty() || curSel.selectedTextBoxes.isNotEmpty()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = LernspaceSurfaceLow,
                                            border = BorderStroke(1.dp, LernspaceBorder),
                                            modifier = Modifier.clickable {
                                                val selImgIds = curSel.selectedImages.mapTo(HashSet()) { it.id }
                                                val selTbIds = curSel.selectedTextBoxes.mapTo(HashSet()) { it.id }
                                                val unselectedZs = state.imageElements.filter { it.id !in selImgIds }.map { it.zIndex } +
                                                    state.textBoxes.filter { it.id !in selTbIds }.map { it.zIndex }
                                                val maxSelZ = (curSel.selectedImages.map { it.zIndex } + curSel.selectedTextBoxes.map { it.zIndex }).maxOrNull() ?: 2f
                                                val nextZ = computeSteppedZIndex(maxSelZ, forward = true, otherZLevels = unselectedZs, hasSameZAfter = unselectedZs.any { kotlin.math.abs(it - maxSelZ) <= 0.001f }, hasSameZBefore = false)
                                                if (nextZ != maxSelZ) {
                                                    state.pushUndoSnapshot()
                                                    curSel.selectedImages.forEach { selImg ->
                                                        val i = state.imageElements.indexOfFirst { it.id == selImg.id }
                                                        if (i != -1) {
                                                            state.imageElements[i] = state.imageElements[i].copy(zIndex = nextZ)
                                                            selImg.zIndex = nextZ
                                                        }
                                                    }
                                                    curSel.selectedTextBoxes.forEach { selTb ->
                                                        val i = state.textBoxes.indexOfFirst { it.id == selTb.id }
                                                        if (i != -1) {
                                                            state.textBoxes[i] = state.textBoxes[i].copy(zIndex = nextZ)
                                                            selTb.zIndex = nextZ
                                                        }
                                                    }
                                                    state.saveActivePageData()
                                                }
                                            }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(BringForwardIcon, contentDescription = "Bring Forward", tint = LernspaceTextPrimary, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = LernspaceSurfaceLow,
                                            border = BorderStroke(1.dp, LernspaceBorder),
                                            modifier = Modifier.clickable {
                                                val selImgIds = curSel.selectedImages.mapTo(HashSet()) { it.id }
                                                val selTbIds = curSel.selectedTextBoxes.mapTo(HashSet()) { it.id }
                                                val unselectedZs = state.imageElements.filter { it.id !in selImgIds }.map { it.zIndex } +
                                                    state.textBoxes.filter { it.id !in selTbIds }.map { it.zIndex }
                                                val minSelZ = (curSel.selectedImages.map { it.zIndex } + curSel.selectedTextBoxes.map { it.zIndex }).minOrNull() ?: 2f
                                                val prevZ = computeSteppedZIndex(minSelZ, forward = false, otherZLevels = unselectedZs, hasSameZAfter = false, hasSameZBefore = unselectedZs.any { kotlin.math.abs(it - minSelZ) <= 0.001f } || kotlin.math.abs(1f - minSelZ) <= 0.001f)
                                                if (prevZ != minSelZ) {
                                                    state.pushUndoSnapshot()
                                                    curSel.selectedImages.forEach { selImg ->
                                                        val i = state.imageElements.indexOfFirst { it.id == selImg.id }
                                                        if (i != -1) {
                                                            state.imageElements[i] = state.imageElements[i].copy(zIndex = prevZ)
                                                            selImg.zIndex = prevZ
                                                        }
                                                    }
                                                    curSel.selectedTextBoxes.forEach { selTb ->
                                                        val i = state.textBoxes.indexOfFirst { it.id == selTb.id }
                                                        if (i != -1) {
                                                            state.textBoxes[i] = state.textBoxes[i].copy(zIndex = prevZ)
                                                            selTb.zIndex = prevZ
                                                        }
                                                    }
                                                    state.saveActivePageData()
                                                }
                                            }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(BringBackwardIcon, contentDescription = "Bring Backward", tint = LernspaceTextPrimary, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }

                                    // Hapus
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = LernspaceSurfaceLow,
                                        border = BorderStroke(1.dp, LernspaceBorder),
                                        modifier = Modifier.clickable {
                                            state.pushUndoSnapshot()
                                            state.strokes.removeAll(curSel.selectedStrokes)
                                            state.textBoxes.removeAll(curSel.selectedTextBoxes)
                                            state.imageElements.removeAll(curSel.selectedImages)
                                            state.lassoSelection = null
                                            state.saveActivePageData()
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Hapus", tint = LernspaceTextPrimary, modifier = Modifier.size(13.dp))
                                            Text("Hapus", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = LernspaceTextPrimary)
                                        }
                                    }
                                }

                                // Selesai (pinned right)
                                Surface(
                                    shape = CircleShape,
                                    color = LernspaceSurfaceLow,
                                    border = BorderStroke(1.dp, LernspaceBorder),
                                    modifier = Modifier.size(26.dp).clickable { state.lassoSelection = null }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Close, contentDescription = "Selesai", tint = LernspaceTextSecondary, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }

            val activeSelShape = selectedShapeStroke?.takeIf { st -> state.strokes.any { it === st } }
            val activeSelShapeBounds = activeSelShape?.let { ShapeRecognizer.getStrokeBounds(it) }
            if (isActive && activeSelShape != null && activeSelShapeBounds != null) {
                val allAnchors by remember(state, activeSelShape) {
                    derivedStateOf {
                        ShapeRecognizer.extractCanvasAnchors(state.strokes, state.textBoxes, state.imageElements)
                    }
                }
                com.lernspace.app.ui.workspace.components.DiagramShapeSelectionOverlay(
                    shapeStroke = activeSelShape,
                    shapeBounds = activeSelShapeBounds,
                    scale = state.scale,
                    panX = state.panX,
                    panY = state.panY,
                    allCanvasAnchors = allAnchors,
                    connectorBindings = state.connectorBindings,
                    onMoveShapeLive = { dragOff ->
                        val hidden = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Stroke, Boolean>())
                        hidden.add(activeSelShape)
                        state.connectorBindings.forEach { b ->
                            if (b.startAnchor?.targetStroke === activeSelShape || b.endAnchor?.targetStroke === activeSelShape) {
                                hidden.add(b.connectorStroke)
                            }
                        }
                        lassoHiddenStrokes = hidden
                        lassoMovingStrokes = listOf(activeSelShape)
                        lassoDragOffset = dragOff
                    },
                    onCommitMoveShape = { finalOff ->
                        if (finalOff != Offset.Zero) {
                            state.pushUndoSnapshot()
                            val translated = ShapeRecognizer.translateStroke(activeSelShape, finalOff.x, finalOff.y)
                            val idx = state.strokes.indexOfFirst { it === activeSelShape }
                            if (idx != -1) {
                                state.strokeLineStyles[activeSelShape]?.let { state.strokeLineStyles[translated] = it }
                                state.strokeAudioTimestamps[activeSelShape]?.let { state.strokeAudioTimestamps[translated] = it }
                                state.strokes[idx] = translated
                                val remap = java.util.IdentityHashMap<Stroke, Stroke>().apply { put(activeSelShape, translated) }
                                rebindAndRegenerateConnectors(remap, 0f, 0f)
                                selectedShapeStroke = translated
                                state.saveActivePageData()
                            }
                        }
                        lassoHiddenStrokes = emptySet()
                        lassoMovingStrokes = emptyList()
                        lassoDragOffset = Offset.Zero
                    },
                    onCommitResizeShape = { factor, pivot ->
                        if (kotlin.math.abs(factor - 1f) > 0.01f) {
                            state.pushUndoSnapshot()
                            val scaled = ShapeRecognizer.scaleStroke(activeSelShape, factor, pivot, scaleBrushSize = false)
                            val idx = state.strokes.indexOfFirst { it === activeSelShape }
                            if (idx != -1) {
                                state.strokeLineStyles[activeSelShape]?.let { state.strokeLineStyles[scaled] = it }
                                state.strokeAudioTimestamps[activeSelShape]?.let { state.strokeAudioTimestamps[scaled] = it }
                                state.strokes[idx] = scaled
                                val remap = java.util.IdentityHashMap<Stroke, Stroke>().apply { put(activeSelShape, scaled) }
                                rebindAndRegenerateConnectors(remap, 0f, 0f)
                                selectedShapeStroke = scaled
                                state.saveActivePageData()
                            }
                        }
                    },
                    onStartConnectorDrag = {},
                    onCreateConnectorFromAnchor = { startAnchor, endPoint, endAnchor ->
                        val newConn = ShapeRecognizer.generateConnectorStroke(
                            start = startAnchor.position,
                            end = endPoint,
                            lineType = AppSettingsManager.connectorLineType,
                            startEndpoint = AppSettingsManager.connectorStartEndpoint,
                            endEndpoint = AppSettingsManager.connectorEndEndpoint,
                            startNormal = startAnchor.normal,
                            endNormal = endAnchor?.normal,
                            brush = activeSelShape.brush
                        )
                        state.pushUndoSnapshot()
                        if (AppSettingsManager.penStrokeStyle != PenStrokeStyle.SOLID) {
                            state.strokeLineStyles[newConn] = AppSettingsManager.penStrokeStyle
                        }
                        state.strokes.add(newConn)
                        state.connectorBindings.add(
                            ConnectorBinding(
                                connectorStroke = newConn,
                                lineType = AppSettingsManager.connectorLineType,
                                startEndpoint = AppSettingsManager.connectorStartEndpoint,
                                endEndpoint = AppSettingsManager.connectorEndEndpoint,
                                startAnchor = startAnchor,
                                endAnchor = endAnchor,
                                startFreePoint = startAnchor.position,
                                endFreePoint = endPoint
                            )
                        )
                        state.saveActivePageData()
                    },
                    onAddTextInsideShape = { bounds ->
                        state.pushUndoSnapshot()
                        state.deselectAll()
                        selectedShapeStroke = null
                        val tbW = (bounds.width * 0.85f).coerceAtLeast(160f)
                        val tbH = (bounds.height * 0.6f).coerceAtLeast(80f)
                        val newTb = TextBoxElement(
                            x = bounds.center.x - tbW * 0.5f,
                            y = bounds.center.y - tbH * 0.5f,
                            width = tbW,
                            height = tbH,
                            text = "",
                            isSelected = true
                        )
                        state.textBoxes.add(newTb)
                        AppSettingsManager.updateActiveTool(NoteTool.TEXT)
                        state.saveActivePageData()
                    },
                    onDuplicateShape = {
                        state.pushUndoSnapshot()
                        val dup = ShapeRecognizer.translateStroke(activeSelShape, 40f, 40f)
                        state.strokeLineStyles[activeSelShape]?.let { state.strokeLineStyles[dup] = it }
                        state.strokes.add(dup)
                        selectedShapeStroke = dup
                        state.saveActivePageData()
                    },
                    onChangeShapeThickness = { newThickness ->
                        val oldBrush = activeSelShape.brush
                        val newBrush = androidx.ink.brush.Brush.createWithColorIntArgb(
                            family = oldBrush.family,
                            colorIntArgb = oldBrush.colorIntArgb,
                            size = newThickness,
                            epsilon = oldBrush.epsilon
                        )
                        val pts = ShapeRecognizer.extractPoints(activeSelShape)
                        if (pts.isNotEmpty()) {
                            state.pushUndoSnapshot()
                            val updated = ShapeRecognizer.createStrokeFromPoints(pts, newBrush)
                            val idx = state.strokes.indexOfFirst { it === activeSelShape }
                            if (idx != -1) {
                                state.strokeLineStyles[activeSelShape]?.let { state.strokeLineStyles[updated] = it }
                                state.strokes[idx] = updated
                                val remap = java.util.IdentityHashMap<Stroke, Stroke>().apply { put(activeSelShape, updated) }
                                rebindAndRegenerateConnectors(remap, 0f, 0f)
                                selectedShapeStroke = updated
                                state.saveActivePageData()
                            }
                        }
                    },
                    onDeleteShape = {
                        state.pushUndoSnapshot()
                        state.strokes.removeAll { it === activeSelShape }
                        for (bi in state.connectorBindings.indices) {
                            val b = state.connectorBindings[bi]
                            val detachStart = b.startAnchor?.targetStroke === activeSelShape
                            val detachEnd = b.endAnchor?.targetStroke === activeSelShape
                            if (detachStart || detachEnd) {
                                state.connectorBindings[bi] = b.copy(
                                    startAnchor = if (detachStart) null else b.startAnchor,
                                    startFreePoint = if (detachStart) b.startAnchor!!.position else b.startFreePoint,
                                    endAnchor = if (detachEnd) null else b.endAnchor,
                                    endFreePoint = if (detachEnd) b.endAnchor!!.position else b.endFreePoint
                                )
                            }
                        }
                        selectedShapeStroke = null
                        state.saveActivePageData()
                    },
                    modifier = Modifier.zIndex(16.8f)
                )
            }

            val activeSelConn = selectedConnectorBinding?.takeIf { b -> state.strokes.any { it === b.connectorStroke } }
            if (isActive && activeSelConn != null) {
                val connAnchors by remember(state, activeSelConn) {
                    derivedStateOf {
                        ShapeRecognizer.extractCanvasAnchors(state.strokes, state.textBoxes, state.imageElements)
                    }
                }
                com.lernspace.app.ui.workspace.components.DiagramConnectorSelectionOverlay(
                    binding = activeSelConn,
                    scale = state.scale,
                    panX = state.panX,
                    panY = state.panY,
                    allCanvasAnchors = connAnchors,
                    onEndpointDragStateChanged = { isDragging ->
                        lassoHiddenStrokes = if (isDragging) {
                            java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Stroke, Boolean>()).apply {
                                add(activeSelConn.connectorStroke)
                            }
                        } else {
                            emptySet()
                        }
                    },
                    onCommitMoveEndpoint = { isStart, newFreePt, newAnchor ->
                        val newStartAnchor = if (isStart) newAnchor else activeSelConn.startAnchor
                        val newEndAnchor = if (!isStart) newAnchor else activeSelConn.endAnchor
                        val newStartFree = if (isStart) newFreePt else activeSelConn.startFreePoint
                        val newEndFree = if (!isStart) newFreePt else activeSelConn.endFreePoint
                        val pStart = newStartAnchor?.position ?: newStartFree
                        val pEnd = newEndAnchor?.position ?: newEndFree
                        val newConn = ShapeRecognizer.generateConnectorStroke(
                            start = pStart,
                            end = pEnd,
                            lineType = activeSelConn.lineType,
                            startEndpoint = activeSelConn.startEndpoint,
                            endEndpoint = activeSelConn.endEndpoint,
                            startNormal = newStartAnchor?.normal,
                            endNormal = newEndAnchor?.normal,
                            brush = activeSelConn.connectorStroke.brush
                        )
                        state.pushUndoSnapshot()
                        val idx = state.strokes.indexOfFirst { it === activeSelConn.connectorStroke }
                        if (idx != -1) {
                            state.strokeLineStyles[activeSelConn.connectorStroke]?.let { state.strokeLineStyles[newConn] = it }
                            state.strokeAudioTimestamps[activeSelConn.connectorStroke]?.let { state.strokeAudioTimestamps[newConn] = it }
                            state.strokes[idx] = newConn
                        }
                        val updatedBinding = activeSelConn.copy(
                            connectorStroke = newConn,
                            startAnchor = newStartAnchor,
                            endAnchor = newEndAnchor,
                            startFreePoint = pStart,
                            endFreePoint = pEnd
                        )
                        val bIdx = state.connectorBindings.indexOfFirst { it === activeSelConn }
                        if (bIdx != -1) {
                            state.connectorBindings[bIdx] = updatedBinding
                        }
                        selectedConnectorBinding = updatedBinding
                        state.saveActivePageData()
                    },
                    onUpdateConnector = { newLt, newStartEp, newEndEp, newThickness ->
                        val oldBrush = activeSelConn.connectorStroke.brush
                        val newBrush = androidx.ink.brush.Brush.createWithColorIntArgb(
                            family = oldBrush.family,
                            colorIntArgb = oldBrush.colorIntArgb,
                            size = newThickness,
                            epsilon = oldBrush.epsilon
                        )
                        val pStart = activeSelConn.startAnchor?.position ?: activeSelConn.startFreePoint
                        val pEnd = activeSelConn.endAnchor?.position ?: activeSelConn.endFreePoint
                        val newConn = ShapeRecognizer.generateConnectorStroke(
                            start = pStart,
                            end = pEnd,
                            lineType = newLt,
                            startEndpoint = newStartEp,
                            endEndpoint = newEndEp,
                            startNormal = activeSelConn.startAnchor?.normal,
                            endNormal = activeSelConn.endAnchor?.normal,
                            brush = newBrush
                        )
                        state.pushUndoSnapshot()
                        val idx = state.strokes.indexOfFirst { it === activeSelConn.connectorStroke }
                        if (idx != -1) {
                            state.strokeLineStyles[activeSelConn.connectorStroke]?.let { state.strokeLineStyles[newConn] = it }
                            state.strokes[idx] = newConn
                        }
                        val updatedBinding = activeSelConn.copy(
                            connectorStroke = newConn,
                            lineType = newLt,
                            startEndpoint = newStartEp,
                            endEndpoint = newEndEp
                        )
                        val bIdx = state.connectorBindings.indexOfFirst { it === activeSelConn }
                        if (bIdx != -1) {
                            state.connectorBindings[bIdx] = updatedBinding
                        }
                        selectedConnectorBinding = updatedBinding
                        state.saveActivePageData()
                    },
                    onDeleteConnector = {
                        state.pushUndoSnapshot()
                        state.strokes.removeAll { it === activeSelConn.connectorStroke }
                        state.connectorBindings.removeAll { it === activeSelConn }
                        selectedConnectorBinding = null
                        state.saveActivePageData()
                    },
                    modifier = Modifier.zIndex(16.8f)
                )
            }
        }

        // Selected TextBox Rich Formatting Floating Bar
        val selectedTbIndex = state.textBoxes.indexOfFirst { it.isSelected }
        if (isActive && selectedTbIndex in state.textBoxes.indices) {
            val activeTb = state.textBoxes[selectedTbIndex]
            val colorPresets: List<Pair<String, Int?>> = listOf(
                "Auto" to null,
                "Biru" to Color(0xFF2563EB).toArgb(),
                "Merah" to Color(0xFFDC2626).toArgb(),
                "Hijau" to Color(0xFF059669).toArgb(),
                "Ungu" to Color(0xFF7C3AED).toArgb(),
                "Oranye" to Color(0xFFD97706).toArgb()
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.97f),
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 82.dp)
                    .zIndex(14f)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Font size stepper: A- / size / A+
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.clickable {
                            state.pushUndoSnapshot()
                            val nextSize = (activeTb.fontSize - 4f).coerceIn(14f, 110f)
                            state.textBoxes[selectedTbIndex] = activeTb.copy(fontSize = nextSize)
                            state.saveActivePageData()
                        }
                    ) {
                        Text("A-", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LernspaceDark, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                    }
                    Text(
                        text = "${activeTb.fontSize.roundToInt()}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentBlue,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.clickable {
                            state.pushUndoSnapshot()
                            val nextSize = (activeTb.fontSize + 4f).coerceIn(14f, 110f)
                            state.textBoxes[selectedTbIndex] = activeTb.copy(fontSize = nextSize)
                            state.saveActivePageData()
                        }
                    ) {
                        Text("A+", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LernspaceDark, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                    }

                    VerticalDivider(modifier = Modifier.height(18.dp), color = Color(0xFFE2E8F0))

                    // Bold toggle
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (activeTb.isBold) Color(0xFFDBEAFE) else Color(0xFFF1F5F9),
                        modifier = Modifier.clickable {
                            state.pushUndoSnapshot()
                            state.textBoxes[selectedTbIndex] = activeTb.copy(isBold = !activeTb.isBold)
                            state.saveActivePageData()
                        }
                    ) {
                        Text(
                            "B",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (activeTb.isBold) AccentBlue else LernspaceDark,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }

                    // Italic toggle
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (activeTb.isItalic) Color(0xFFDBEAFE) else Color(0xFFF1F5F9),
                        modifier = Modifier.clickable {
                            state.pushUndoSnapshot()
                            state.textBoxes[selectedTbIndex] = activeTb.copy(isItalic = !activeTb.isItalic)
                            state.saveActivePageData()
                        }
                    ) {
                        Text(
                            "I",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            color = if (activeTb.isItalic) AccentBlue else LernspaceDark,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    // Alignment cycle button
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.clickable {
                            state.pushUndoSnapshot()
                            val nextAlign = when (activeTb.textAlign) {
                                TextBoxAlign.LEFT -> TextBoxAlign.CENTER
                                TextBoxAlign.CENTER -> TextBoxAlign.RIGHT
                                TextBoxAlign.RIGHT -> TextBoxAlign.LEFT
                            }
                            state.textBoxes[selectedTbIndex] = activeTb.copy(textAlign = nextAlign)
                            state.saveActivePageData()
                        }
                    ) {
                        val alignIcon = when (activeTb.textAlign) {
                            TextBoxAlign.LEFT -> Icons.AutoMirrored.Filled.FormatAlignLeft
                            TextBoxAlign.CENTER -> Icons.Filled.FormatAlignCenter
                            TextBoxAlign.RIGHT -> Icons.AutoMirrored.Filled.FormatAlignRight
                        }
                        Icon(
                            imageVector = alignIcon,
                            contentDescription = "Rata Teks",
                            tint = LernspaceDark,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp).size(15.dp)
                        )
                    }

                    // Card background toggle
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (activeTb.hasBackground) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                        modifier = Modifier.clickable {
                            state.pushUndoSnapshot()
                            state.textBoxes[selectedTbIndex] = activeTb.copy(hasBackground = !activeTb.hasBackground)
                            state.saveActivePageData()
                        }
                    ) {
                        Text(
                            "Kartu",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (activeTb.hasBackground) Color(0xFF15803D) else LernspaceDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }

                    VerticalDivider(modifier = Modifier.height(18.dp), color = Color(0xFFE2E8F0))

                    // Color Swatches
                    colorPresets.forEach { (_, argb) ->
                        val isPicked = activeTb.colorArgb == argb
                        val swatchColor = argb?.let { Color(it) } ?: if (state.isDarkPaper) Color(0xFFF8FAFC) else Color(0xFF0F172A)
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .then(
                                    if (isPicked) Modifier.padding(2.dp) else Modifier
                                )
                                .clickable {
                                    state.pushUndoSnapshot()
                                    state.textBoxes[selectedTbIndex] = activeTb.copy(colorArgb = argb)
                                    state.saveActivePageData()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isPicked) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (swatchColor == Color(0xFFF8FAFC)) LernspaceDark else Color.White)
                                )
                            }
                        }
                    }

                    VerticalDivider(modifier = Modifier.height(18.dp), color = Color(0xFFE2E8F0))

                    // Done button to preview Markdown + LaTeX immediately
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AccentBlue,
                        modifier = Modifier.clickable {
                            state.textBoxes[selectedTbIndex] = activeTb.copy(isSelected = false)
                            state.saveActivePageData()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selesai",
                            tint = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp).size(15.dp)
                        )
                    }
                }
            }
        }

        // Lasso Tanya AI (Gemini Vision) Result Dialog
        if (showLassoAiDialog) {
            AlertDialog(
                onDismissRequest = {
                    if (!isAskingLassoAi) showLassoAiDialog = false
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = LernspaceDark)
                        Text(lassoAiMode.label, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = LernspaceDark)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val curSel = state.lassoSelection
                        if (curSel != null && GeminiApiClient.isConfigured()) {
                            // Quick Action Chips inside dialog (monokrom sesuai tema)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LassoAiMode.entries.forEach { mode ->
                                    val isSelectedMode = mode == lassoAiMode
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isSelectedMode) LernspaceDark else LernspaceSurfaceLow,
                                        border = BorderStroke(1.dp, if (isSelectedMode) LernspaceDark else LernspaceBorder),
                                        modifier = Modifier.clickable(enabled = !isAskingLassoAi) {
                                            triggerLassoAi(curSel, lassoAiCustomPrompt, mode)
                                        }
                                    ) {
                                        Text(
                                            text = mode.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelectedMode) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSelectedMode) LernspaceSurfaceCard else LernspaceTextPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = lassoAiCustomPrompt,
                                    onValueChange = { lassoAiCustomPrompt = it },
                                    placeholder = { Text("Tanya spesifik (opsional)...", fontSize = 12.sp) },
                                    singleLine = true,
                                    textStyle = TextStyle(fontSize = 13.sp, color = LernspaceTextPrimary),
                                    modifier = Modifier.weight(1f)
                                )
                                FilledIconButton(
                                    onClick = {
                                        if (!isAskingLassoAi) {
                                            triggerLassoAi(curSel, lassoAiCustomPrompt, lassoAiMode)
                                        }
                                    },
                                    enabled = !isAskingLassoAi,
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = LernspaceDark)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Kirim", tint = LernspaceSurfaceCard, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        when {
                            isAskingLassoAi && lassoAiResponse.isNullOrBlank() -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = LernspaceDark)
                                    Text("Learnspace AI sedang membaca area yang dilingkari...", fontSize = 13.sp, color = LernspaceTextSecondary)
                                }
                            }
                            lassoAiError != null && lassoAiResponse.isNullOrBlank() -> {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = LernspaceSurfaceLow,
                                    border = BorderStroke(1.dp, LernspaceBorder)
                                ) {
                                    Text(
                                        text = lassoAiError ?: "",
                                        fontSize = 13.sp,
                                        color = LernspaceTextPrimary,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            !lassoAiResponse.isNullOrBlank() -> {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = LernspaceSurfaceLow,
                                    border = BorderStroke(1.dp, LernspaceBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 360.dp)
                                            .verticalScroll(rememberScrollState())
                                            .padding(12.dp)
                                    ) {
                                        val formulaContent = lassoAiResponse ?: ""
                                        val displayContent = remember(formulaContent, lassoAiMode) {
                                            if (lassoAiMode == LassoAiMode.FORMULA && formulaContent.isNotBlank()) {
                                                formatLatexForCanvas(formulaContent)
                                            } else {
                                                formulaContent
                                            }
                                        }
                                        MarkdownLatexContent(
                                            markdown = displayContent,
                                            baseFontSize = if (lassoAiMode == LassoAiMode.FORMULA) 18.sp else 13.5.sp,
                                            textColor = LernspaceTextPrimary,
                                            accentColor = LernspaceDark,
                                            isDarkSurface = LocalIsDarkTheme.current,
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        val currentFormulaReply = lassoAiResponse ?: ""
                                        val detectedCircle = remember(currentFormulaReply) { MathPlotHelper.parseCircle(currentFormulaReply) }
                                        if (lassoAiMode == LassoAiMode.FORMULA && isPlottable3DEquation(currentFormulaReply)) {
                                            Spacer(Modifier.height(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (LocalIsDarkTheme.current) Color(0xFF1F2937) else Color(0xFFF8FAFC),
                                                border = BorderStroke(1.dp, LernspaceBorder),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        if (detectedCircle != null) Icons.Filled.CenterFocusStrong else Icons.Filled.ShowChart,
                                                        contentDescription = null,
                                                        tint = LernspaceDark,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = if (detectedCircle != null) "Persamaan Lingkaran Terdeteksi" else "Persamaan Matematika Terdeteksi",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = LernspaceDark
                                                        )
                                                        Text(
                                                            text = if (detectedCircle != null) {
                                                                "Pusat P(${MathPlotHelper.formatNumber(detectedCircle.centerX)}, ${MathPlotHelper.formatNumber(detectedCircle.centerY)}), r = ${MathPlotHelper.formatNumber(detectedCircle.radius)}. Plot ke Grafik 2D, GeoNix 3D, atau selesaikan."
                                                            } else {
                                                                "Langsung plot ke Grafik 2D, GeoNix 3D, atau selesaikan langkah demi langkah."
                                                            },
                                                            fontSize = 11.5.sp,
                                                            color = LernspaceTextSecondary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    val reply = lassoAiResponse
                    val sel = state.lassoSelection
                    if (!reply.isNullOrBlank() && sel != null && !isAskingLassoAi) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (lassoAiMode == LassoAiMode.FORMULA) {
                                // 1. Salin LaTeX
                                OutlinedButton(
                                    onClick = {
                                        val clean = cleanLatexFormula(reply)
                                        clipboard.setText(AnnotatedString(clean))
                                        Toast.makeText(context, "Rumus LaTeX disalin", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, LernspaceBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceTextPrimary)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Salin LaTeX", fontSize = 12.sp, color = LernspaceTextPrimary)
                                }

                                // 1b. Selesaikan langkah demi langkah
                                OutlinedButton(
                                    onClick = {
                                        triggerLassoAi(
                                            sel,
                                            "Selesaikan persamaan atau soal ini langkah demi langkah secara jelas dan terstruktur.",
                                            LassoAiMode.AI_TUTOR
                                        )
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, LernspaceBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceTextPrimary)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Selesaikan", fontSize = 12.sp, color = LernspaceTextPrimary)
                                }

                                if (MathPlotHelper.isPlottableFunction(reply)) {
                                    OutlinedButton(
                                        onClick = {
                                            onOpenGraph(cleanLatexFormula(reply))
                                            showLassoAiDialog = false
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, LernspaceDark),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Filled.ShowChart, contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Grafik 2D", fontSize = 12.sp, color = LernspaceDark, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                if (isPlottable3DEquation(reply)) {
                                    OutlinedButton(
                                        onClick = {
                                            onOpen3DLab(cleanLatexFormula(reply))
                                            showLassoAiDialog = false
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, LernspaceDark),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Filled.ViewInAr, contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
                                        Spacer(Modifier.width(4.dp))
                                        Text("GeoNix 3D", fontSize = 12.sp, color = LernspaceDark, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                // 2. Gantikan Tulisan (In-Place Replace)
                                Button(
                                    onClick = {
                                        val formatted = formatLatexForCanvas(reply)
                                        state.deselectAll()
                                        state.pushUndoSnapshot()
                                        state.strokes.removeAll(sel.selectedStrokes)
                                        val boxW = maxOf(sel.bounds.width + 48f, 220f)
                                        val boxH = maxOf(sel.bounds.height + 28f, 80f)
                                        state.textBoxes.add(
                                            TextBoxElement(
                                                x = sel.bounds.left.coerceAtLeast(16f),
                                                y = sel.bounds.top.coerceAtLeast(16f),
                                                width = boxW,
                                                height = boxH,
                                                text = formatted,
                                                isSelected = true,
                                                fontSize = 32f,
                                                hasBackground = false
                                            )
                                        )
                                        AppSettingsManager.updateActiveTool(NoteTool.TEXT)
                                        state.saveActivePageData()
                                        showLassoAiDialog = false
                                        state.lassoSelection = null
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = LernspaceDark,
                                        contentColor = LernspaceSurfaceCard
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceSurfaceCard)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Gantikan Tulisan", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                // Salin Teks Penjelasan
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(reply))
                                        Toast.makeText(context, "Teks disalin", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, LernspaceBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceTextPrimary)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Salin", fontSize = 12.sp, color = LernspaceTextPrimary)
                                }

                                // Sisipkan ke Kanvas
                                Button(
                                    onClick = {
                                        val boxW = 760f
                                        val approxLines = reply.lines().sumOf { ((it.length / 44) + 1) }.coerceIn(4, 14)
                                        val boxH = (approxLines * 42f + 56f).coerceIn(220f, 480f)
                                        val insertX = sel.bounds.left.coerceAtLeast(32f)
                                        val insertY = (sel.bounds.bottom + 24f).coerceAtLeast(32f)
                                        state.deselectAll()
                                        state.pushUndoSnapshot()
                                        val textToInsert = if (lassoAiMode == LassoAiMode.FORMULA) {
                                            formatLatexForCanvas(reply)
                                        } else {
                                            reply
                                        }
                                        state.textBoxes.add(
                                            TextBoxElement(
                                                x = insertX,
                                                y = insertY,
                                                width = boxW,
                                                height = boxH,
                                                text = textToInsert,
                                                isSelected = true,
                                                fontSize = 30f,
                                                hasBackground = true
                                            )
                                        )
                                        AppSettingsManager.updateActiveTool(NoteTool.TEXT)
                                        state.saveActivePageData()
                                        showLassoAiDialog = false
                                        state.lassoSelection = null
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = LernspaceDark,
                                        contentColor = LernspaceSurfaceCard
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Sisipkan ke Kanvas", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                },
                dismissButton = {
                    if (isAskingLassoAi) {
                        TextButton(
                            onClick = {
                                lassoAiJob?.cancel()
                                lassoAiJob = null
                                isAskingLassoAi = false
                                lassoAiError = "Permintaan AI dibatalkan."
                            }
                        ) {
                            Text("Batal", color = AccentRed, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val reply = lassoAiResponse
                            val sel = state.lassoSelection
                            if (!reply.isNullOrBlank() && sel != null && lassoAiMode == LassoAiMode.FORMULA) {
                                if (MathPlotHelper.isPlottableFunction(reply)) {
                                    TextButton(
                                        onClick = {
                                            onOpenGraph(cleanLatexFormula(reply))
                                            showLassoAiDialog = false
                                        }
                                    ) {
                                        Text("📈 Grafik Floating", fontSize = 12.sp, color = if (state.isDarkPaper) Color(0xFF38BDF8) else Color(0xFF0284C7), fontWeight = FontWeight.Bold)
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        val formatted = formatLatexForCanvas(reply)
                                        val insertX = sel.bounds.left.coerceAtLeast(32f)
                                        val insertY = (sel.bounds.bottom + 20f).coerceAtLeast(32f)
                                        val boxW = maxOf(sel.bounds.width + 48f, 220f)
                                        val boxH = maxOf(sel.bounds.height + 28f, 80f)
                                        state.deselectAll()
                                        state.pushUndoSnapshot()
                                        state.textBoxes.add(
                                            TextBoxElement(
                                                x = insertX,
                                                y = insertY,
                                                width = boxW,
                                                height = boxH,
                                                text = formatted,
                                                isSelected = true,
                                                fontSize = 30f,
                                                hasBackground = true
                                            )
                                        )
                                        AppSettingsManager.updateActiveTool(NoteTool.TEXT)
                                        state.saveActivePageData()
                                        showLassoAiDialog = false
                                        state.lassoSelection = null
                                    }
                                ) {
                                    Text("Sisipkan di Bawah", fontSize = 12.sp, color = LernspaceTextSecondary)
                                }
                            }
                            TextButton(
                                onClick = { showLassoAiDialog = false }
                            ) {
                                Text("Tutup", color = LernspaceTextSecondary)
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = LernspaceSurfaceCard
            )
        }

        // Save Lasso Selection as Reusable Element Stamp Dialog
        if (showSaveElementDialog) {
            val curSel = state.lassoSelection
            if (curSel != null) {
                SaveElementDialog(
                    isDarkTheme = state.isDarkPaper,
                    onDismiss = { showSaveElementDialog = false },
                    onConfirm = { elemName, elemCategory ->
                        showSaveElementDialog = false
                        coroutineScope.launch(Dispatchers.IO) {
                            val saved = ElementStampManager.saveSelectionAsElement(
                                context = context,
                                name = elemName,
                                category = elemCategory,
                                selection = curSel,
                                renderer = state.canvasStrokeRenderer,
                                isDarkPaper = state.isDarkPaper
                            )
                            withContext(Dispatchers.Main) {
                                if (saved != null) {
                                    Toast.makeText(context, "Disimpan ke Elements: ${saved.name}", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Pilih coretan, teks, atau gambar terlebih dahulu", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                )
            } else {
                showSaveElementDialog = false
            }
        }

        // Interactive Ruler & Protractor Overlay (Active Pane Only)
        if (rulerState.isVisible && isActive) {
            InteractiveRulerOverlay(
                rulerState = rulerState,
                isDarkPaper = state.isDarkPaper,
                isDrawingToolActive = !isReadOnlyMode && (activeTool == NoteTool.PEN || activeTool == NoteTool.HIGHLIGHTER),
                currentBrush = currentBrush,
                strokeColor = selectedColor,
                scale = state.scale,
                panX = state.panX,
                panY = state.panY,
                onUpdateRuler = onUpdateRulerState,
                onCommitRulerStroke = { rulerStroke ->
                    val recTs = audioRecordingElapsedMsProvider()
                    if (recTs >= 0L) {
                        state.strokeAudioTimestamps[rulerStroke] = recTs
                    }
                    state.pushUndoSnapshot()
                    state.strokes.add(rulerStroke)
                    state.saveActivePageData()
                },
                onClose = { onUpdateRulerState(rulerState.copy(isVisible = false)) },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(8f)
            )
        }

        // Audio-Ink Sync Tap-to-Seek Overlay (tap any synced stroke to jump playback)
        var syncPopupTimestampMs by remember { mutableStateOf<Long?>(null) }
        var syncPopupNoMatch by remember { mutableStateOf(false) }
        var syncRippleScreenPos by remember { mutableStateOf<Offset?>(null) }
        var syncPopupTriggerId by remember { mutableIntStateOf(0) }

        LaunchedEffect(syncPopupTriggerId) {
            if (syncPopupTriggerId > 0) {
                kotlinx.coroutines.delay(1800L)
                syncPopupTimestampMs = null
                syncPopupNoMatch = false
                syncRippleScreenPos = null
            }
        }

        if (isAudioSyncTapMode && isActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(19f)
                    .pointerInput(state.note.id, state.currentPageIndex) {
                        detectTapGestures { screenPos ->
                            val worldX = (screenPos.x - state.panX) / state.scale
                            val worldY = (screenPos.y - state.panY) / state.scale
                            val hitRadius = maxOf(28f, 36f / state.scale.coerceAtLeast(0.1f))
                            val hitRadiusSq = hitRadius * hitRadius
                            val tempInput = StrokeInput()
                            var matchedTs: Long? = null
                            for (i in state.strokes.indices.reversed()) {
                                val stroke = state.strokes[i]
                                val ts = state.strokeAudioTimestamps[stroke] ?: continue
                                val sb = LassoHelper.getStrokeBounds(stroke) ?: continue
                                if (worldX < sb.left - hitRadius || worldX > sb.right + hitRadius ||
                                    worldY < sb.top - hitRadius || worldY > sb.bottom + hitRadius
                                ) continue
                                val inputs = stroke.inputs
                                for (k in 0 until inputs.size) {
                                    inputs.populate(k, tempInput)
                                    val dx = tempInput.x - worldX
                                    val dy = tempInput.y - worldY
                                    if (dx * dx + dy * dy <= hitRadiusSq) {
                                        matchedTs = ts
                                        break
                                    }
                                }
                                if (matchedTs != null) break
                            }
                            if (matchedTs != null) {
                                try {
                                    view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                } catch (_: Exception) {}
                                onSeekAudioToTimestamp(matchedTs)
                                syncPopupTimestampMs = matchedTs
                                syncPopupNoMatch = false
                                syncRippleScreenPos = screenPos
                                syncPopupTriggerId++
                            } else {
                                syncPopupTimestampMs = null
                                syncPopupNoMatch = true
                                syncRippleScreenPos = null
                                syncPopupTriggerId++
                            }
                        }
                    }
            ) {
                // Soft expanding tap ripple at stroke position
                val ripplePos = syncRippleScreenPos
                if (ripplePos != null) {
                    val rippleProgress = remember(syncPopupTriggerId) { Animatable(0f) }
                    LaunchedEffect(syncPopupTriggerId) {
                        rippleProgress.snapTo(0f)
                        rippleProgress.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
                    }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val p = rippleProgress.value
                        if (p < 1f) {
                            val r = (14.dp.toPx() + 34.dp.toPx() * p)
                            drawCircle(
                                color = AccentBlue.copy(alpha = 0.25f * (1f - p)),
                                radius = r,
                                center = ripplePos
                            )
                            drawCircle(
                                color = AccentBlue.copy(alpha = 0.75f * (1f - p)),
                                radius = r,
                                center = ripplePos,
                                style = DrawStroke(width = 2.dp.toPx())
                            )
                        }
                    }
                }

                // Sleek Animated Sync Jump Popup Card
                AnimatedVisibility(
                    visible = syncPopupTimestampMs != null || syncPopupNoMatch,
                    enter = fadeIn(tween(130)) + scaleIn(tween(160), initialScale = 0.92f),
                    exit = fadeOut(tween(140)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 122.dp)
                        .zIndex(22f)
                ) {
                    val isMatched = syncPopupTimestampMs != null
                    val tsVal = syncPopupTimestampMs ?: 0L
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LernspaceSurfaceCard,
                        border = BorderStroke(
                            1.dp,
                            if (isMatched) AccentBlue.copy(alpha = 0.4f) else LernspaceBorder
                        ),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isMatched) AccentBlue.copy(alpha = 0.14f) else LernspaceSurfaceLow
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isMatched) Icons.Filled.GraphicEq else Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = if (isMatched) AccentBlue else LernspaceTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (isMatched) {
                                        "Audio → ${NoteAudioController.formatDuration(tsVal)}"
                                    } else {
                                        "Belum ada audio tersinkron"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark
                                )
                                Text(
                                    text = if (isMatched) {
                                        "Memutar rekaman pada momen tulisan dibuat"
                                    } else {
                                        "Ketuk coretan biru yang dibuat saat merekam"
                                    },
                                    fontSize = 11.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = AccentBlue,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 84.dp)
                ) {
                    Text(
                        text = "Ink Sync Active — Tap any synced handwriting to jump audio",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        if (state.canvasType == NoteCanvasType.PDF_DOCUMENT && state.pdfLoadFailed) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureAsPdf,
                        contentDescription = null,
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "File PDF tidak dapat diakses",
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Izin akses file PDF lama sudah kedaluwarsa atau file dipindahkan. Pilih ulang file PDF agar tersimpan permanen.",
                        color = LernspaceTextSecondary,
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = {
                            relinkPdfLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    "application/msword",
                                    "application/vnd.ms-powerpoint",
                                    "text/plain",
                                    "text/markdown",
                                    "*/*"
                                )
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Text("Pilih Ulang Dokumen", color = Color.White)
                    }
                }
            }
        }

        // ── 2. Nebo-Style Collapsible Page Sidebar ──
        if (state.canvasType != NoteCanvasType.INFINITE_SCRATCHPAD) {
            // Nebo-Style Page Sidebar Drawer
            NeboPageSidebar(
                isOpen = isPageSidebarOpen,
                noteId = state.note.id,
                currentPageIndex = state.currentPageIndex,
                totalPages = state.totalPages,
                pages = state.note.pages,
                bookmarkVersion = state.bookmarkVersion,
                currentStrokes = state.strokes,
                canvasType = state.canvasType,
                paperStyle = state.paperStyle,
                isDarkPaper = state.isDarkPaper,
                pdfUri = state.note.pdfUri,
                noteTitle = state.note.title,
                noteSubject = state.note.subject,
                coverStyle = state.note.coverStyle,
                coverColorArgb = state.note.coverColorArgb,
                canAddPage = state.canvasType == NoteCanvasType.PAGED_NOTE,
                canDeletePage = state.canvasType == NoteCanvasType.PAGED_NOTE && state.totalPages > 1,
                onClose = { if (isPageSidebarOpen) onTogglePageSidebar() },
                onSelectPage = { targetIdx -> state.goToPage(targetIdx) },
                onToggleBookmark = { targetIdx -> state.togglePageBookmark(targetIdx) },
                onSetPageLabel = { targetIdx, newLabel -> state.setPageLabel(targetIdx, newLabel) },
                onAddPage = { state.addNewPage() },
                onDuplicatePage = { targetIdx -> state.duplicatePage(targetIdx) },
                onDeletePage = { targetIdx ->
                    state.goToPage(targetIdx)
                    showDeletePageDialog = true
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxHeight()
                    .padding(top = 154.dp, bottom = 84.dp, start = 12.dp)
                    .zIndex(20f)
                    .rejectPalmAfterStylus(shouldRejectFloatingTouch)
            )
        }

        // ── 3. Floating Page Navigator Bar (Right Edge, animates left when Active Tool Bar docks/previews on Right) ──
        if (state.canvasType != NoteCanvasType.INFINITE_SCRATCHPAD) {
            val navBarEndPadding by animateDpAsState(
                targetValue = if (isRightToolBarOccupied) 68.dp else 12.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "pageNavBarEndPadding"
            )
            PageNavigatorBar(
                currentPage = state.currentPageIndex + 1,
                totalPages = state.totalPages,
                hasCover = state.canvasType == NoteCanvasType.PAGED_NOTE && CoverStyle.fromString(state.note.coverStyle) != CoverStyle.NONE,
                pages = state.note.pages,
                bookmarkVersion = state.bookmarkVersion,
                isCurrentPageBookmarked = state.isPageBookmarked(state.currentPageIndex),
                onToggleBookmark = { state.togglePageBookmark() },
                canAddPage = state.canvasType == NoteCanvasType.PAGED_NOTE,
                canDeletePage = state.canvasType == NoteCanvasType.PAGED_NOTE && state.totalPages > 1,
                isSidebarOpen = isPageSidebarOpen,
                onToggleSidebar = onTogglePageSidebar,
                onPrevPage = { state.goToPage(state.currentPageIndex - 1) },
                onNextPage = { state.goToPage(state.currentPageIndex + 1) },
                onAddPage = { state.addNewPage() },
                onDeletePage = { showDeletePageDialog = true },
                onJumpToPage = { targetPage -> state.goToPage(targetPage - 1) },
                onDuplicatePage = { pageIdx -> state.duplicatePage(pageIdx) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .statusBarsPadding()
                    .padding(top = 86.dp, end = navBarEndPadding)
                    .zIndex(15f)
                    .rejectPalmAfterStylus(shouldRejectFloatingTouch)
            )
        }

        // ── 3b. Socratic Red Pen Line Badges & Floating Tutor Card ──
        val visibleRedPenSession = state.redPenSession?.takeIf { it.pageIndex == state.currentPageIndex }
        if (visibleRedPenSession != null) {
            RedPenLineBadgesOverlay(
                session = visibleRedPenSession,
                viewportSize = viewportSize,
                scaleProvider = { state.scale },
                panXProvider = { state.panX },
                panYProvider = { state.panY },
                onSelectLine = { lineNum ->
                    state.redPenSession = visibleRedPenSession.copy(
                        activeLineNumber = lineNum,
                        isRevealingDeeperHint = false
                    )
                    isRedPenMinimized = false
                },
                modifier = Modifier
                    .zIndex(13f)
                    .rejectPalmAfterStylus(shouldRejectFloatingTouch)
            )
        }

        if (visibleRedPenSession != null || state.isCheckingRedPen || state.redPenError != null) {
            RedPenTutorCard(
                session = visibleRedPenSession,
                isChecking = state.isCheckingRedPen,
                errorMessage = state.redPenError,
                isMinimized = isRedPenMinimized,
                viewportSize = viewportSize,
                anchorBounds = visibleRedPenSession?.selectionBounds ?: lastRedPenBounds,
                scaleProvider = { state.scale },
                panXProvider = { state.panX },
                panYProvider = { state.panY },
                onToggleMinimize = { isRedPenMinimized = !isRedPenMinimized },
                onSelectLine = { lineNum ->
                    visibleRedPenSession?.let { sess ->
                        state.redPenSession = sess.copy(
                            activeLineNumber = lineNum,
                            isRevealingDeeperHint = false
                        )
                    }
                },
                onToggleDeeperHint = {
                    visibleRedPenSession?.let { sess ->
                        state.redPenSession = sess.copy(
                            isRevealingDeeperHint = !sess.isRevealingDeeperHint
                        )
                    }
                },
                onRecheck = {
                    val targetBounds = visibleRedPenSession?.selectionBounds ?: lastRedPenBounds
                    if (targetBounds != null) {
                        triggerRedPenCheck(targetBounds, null, null, null, null)
                    }
                },
                onDiscussInMimo = {
                    val sess = visibleRedPenSession ?: return@RedPenTutorCard
                    val safeBitmaps = sess.snapshotBitmapForMimo
                        ?.takeIf { !it.isRecycled }
                        ?.let { bmp -> listOf(bmp.copy(Bitmap.Config.ARGB_8888, false)) }
                        ?: emptyList()
                    val findingsSummary = sess.annotations.joinToString("\n") { ann ->
                        "- L${ann.line.lineNumber} (${ann.feedback.severity}): ${ann.feedback.shortLabel}"
                    }
                    val prompt = buildString {
                        if (AppSettingsManager.appLanguage == AppLanguage.INDONESIAN) {
                            append("Bantu bahas langkah pengerjaan pada gambar berlabel L1..LN ini secara lengkap hingga hasil akhir yang benar.\n")
                            if (findingsSummary.isNotBlank()) {
                                append("\nRingkasan temuan Red Pen:\n").append(findingsSummary)
                            }
                        } else {
                            append("Help walk through the solution steps in this labeled L1..LN image step-by-step to the final answer.\n")
                            if (findingsSummary.isNotBlank()) {
                                append("\nRed Pen findings summary:\n").append(findingsSummary)
                            }
                        }
                    }
                    onSendLassoToMimo(
                        PendingMimoImagePrompt(
                            displayLabel = if (AppSettingsManager.appLanguage == AppLanguage.INDONESIAN) {
                                "Bahas hasil cek langkah bersama Mimo"
                            } else {
                                "Discuss checked steps with Mimo"
                            },
                            prompt = prompt,
                            bitmaps = safeBitmaps
                        )
                    )
                },
                onDismiss = {
                    redPenJob?.cancel()
                    state.clearRedPenSession()
                },
                onCancelCheck = {
                    redPenJob?.cancel()
                    state.isCheckingRedPen = false
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(17f)
                    .rejectPalmAfterStylus(shouldRejectFloatingTouch)
            )
        }

        // Bottom Search Navigator Pill placed OUTSIDE the pan/zoom Box so finger & stylus taps always work
        if (state.searchHighlightPageIndex == state.currentPageIndex && state.searchHighlightBoxes.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.94f),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp)
                    .zIndex(22f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = Color(0xFFFACC15),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "\"${state.searchHighlightQuery}\" • ${state.searchHighlightActiveIndex + 1}/${state.searchHighlightBoxes.size}",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.searchHighlightBoxes.size > 1) {
                        IconButton(
                            onClick = {
                                val total = state.searchHighlightBoxes.size
                                state.focusSearchHighlight((state.searchHighlightActiveIndex - 1 + total) % total)
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Sebelumnya", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = {
                                val total = state.searchHighlightBoxes.size
                                state.focusSearchHighlight((state.searchHighlightActiveIndex + 1) % total)
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Berikutnya", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(
                        onClick = { state.clearSearchHighlights() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Tutup sorotan", tint = Color(0xFFCBD5E1), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // ── 4. Zoom Box disabled (removed per user request) ──
        var isZoomBoxEnabled by remember(state.note.id) { mutableStateOf(false) }
        var zoomBoxWorldX by remember(state.note.id) { mutableFloatStateOf(90f) }
        var zoomBoxWorldY by remember(state.note.id) { mutableFloatStateOf(160f) }
        val zoomBoxWorldW = 420f
        val zoomBoxWorldH = 140f

        if (isActive && isZoomBoxEnabled) {
            // Target frame indicator on the main canvas (draggable)
            val targetScreenLeft = zoomBoxWorldX * state.scale + state.panX
            val targetScreenTop = zoomBoxWorldY * state.scale + state.panY
            val targetScreenW = (zoomBoxWorldW * state.scale).coerceAtLeast(36f)
            val targetScreenH = (zoomBoxWorldH * state.scale).coerceAtLeast(24f)

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(targetScreenLeft.roundToInt(), targetScreenTop.roundToInt())
                    }
                    .size(
                        width = with(density) { targetScreenW.toDp() },
                        height = with(density) { targetScreenH.toDp() }
                    )
                    .border(2.dp, AccentBlue, RoundedCornerShape(6.dp))
                    .background(AccentBlue.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                    .zIndex(14f)
                    .pointerInput(state.note.id, state.scale) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            zoomBoxWorldX = (zoomBoxWorldX + dragAmount.x / state.scale).coerceIn(0f, CanvasConstants.PAGE_WIDTH - 120f)
                            zoomBoxWorldY = (zoomBoxWorldY + dragAmount.y / state.scale).coerceIn(0f, CanvasConstants.PAGE_HEIGHT - 80f)
                        }
                    }
            )

            // Magnified Writing Window at bottom center
            var zoomWindowSize by remember { mutableStateOf(IntSize.Zero) }
            val zoomBoxScale = remember(zoomWindowSize) {
                if (zoomWindowSize.width > 0) zoomWindowSize.width.toFloat() / zoomBoxWorldW else 2.4f
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = LernspaceSurfaceCard,
                shadowElevation = 12.dp,
                border = BorderStroke(1.5.dp, AccentBlue.copy(alpha = 0.6f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 14.dp)
                    .fillMaxWidth(0.76f)
                    .height(220.dp)
                    .zIndex(22f)
                    .rejectPalmAfterStylus(shouldRejectFloatingTouch)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Zoom Box Header Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF8FAFC))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.ZoomIn, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Kotak Zoom Tulis (Geser kotak biru di kanvas untuk pindah posisi)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceDark
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    zoomBoxWorldX = (zoomBoxWorldX - zoomBoxWorldW * 0.7f).coerceAtLeast(40f)
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geser Kiri", modifier = Modifier.size(15.dp))
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    val nextX = zoomBoxWorldX + zoomBoxWorldW * 0.7f
                                    if (nextX + zoomBoxWorldW > CanvasConstants.PAGE_WIDTH - 40f) {
                                        zoomBoxWorldX = 90f
                                        zoomBoxWorldY = (zoomBoxWorldY + zoomBoxWorldH * 0.85f).coerceAtMost(CanvasConstants.PAGE_HEIGHT - zoomBoxWorldH)
                                    } else {
                                        zoomBoxWorldX = nextX
                                    }
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, "Geser Kanan", modifier = Modifier.size(15.dp))
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    zoomBoxWorldX = 90f
                                    zoomBoxWorldY = (zoomBoxWorldY + zoomBoxWorldH * 0.85f).coerceAtMost(CanvasConstants.PAGE_HEIGHT - zoomBoxWorldH)
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Filled.SubdirectoryArrowLeft, "Baris Baru", modifier = Modifier.size(15.dp))
                            }
                            IconButton(
                                onClick = { isZoomBoxEnabled = false },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Filled.Close, "Tutup Zoom Box", tint = Color(0xFF64748B), modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    HorizontalDivider(color = LernspaceBorder, thickness = 1.dp)

                    // Magnified Paper + DrawingSurface
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .onSizeChanged { zoomWindowSize = it }
                    ) {
                        PaperBackground(
                            style = state.paperStyle,
                            scaleProvider = { zoomBoxScale },
                            panXProvider = { -zoomBoxWorldX * zoomBoxScale },
                            panYProvider = { -zoomBoxWorldY * zoomBoxScale },
                            isPaged = state.canvasType == NoteCanvasType.PAGED_NOTE,
                            isDarkPaper = state.isDarkPaper,
                            paperColor = state.paperColor,
                            lineSpacing = state.paperLineSpacing,
                            modifier = Modifier.fillMaxSize()
                        )
                        DrawingSurface(
                            strokes = state.strokes,
                            canvasStrokeRenderer = state.canvasStrokeRenderer,
                            currentBrush = currentBrush,
                            onGetNextBrush = { currentBrush },
                            onStrokesFinished = { newStrokes ->
                                val processed = newStrokes.map { stroke ->
                                    if (activeTool == NoteTool.HIGHLIGHTER) {
                                        ShapeRecognizer.straightenHighlighterIfNearLine(stroke)
                                    } else {
                                        stroke
                                    }
                                }
                                if (processed.isNotEmpty()) {
                                    val recTs = audioRecordingElapsedMsProvider()
                                    if (recTs >= 0L) {
                                        processed.forEach { s -> state.strokeAudioTimestamps[s] = recTs }
                                    }
                                    state.pushUndoSnapshot()
                                    state.strokes.addAll(processed)
                                    state.saveActivePageData()
                                    triggerAutoMathCheck(processed)
                                }
                            },
                            isEraserMode = activeTool == NoteTool.ERASER && isActive,
                            isDarkPaper = state.isDarkPaper,
                            isDrawingEnabled = !isReadOnlyMode && !isAudioSyncTapMode && (activeTool == NoteTool.PEN || activeTool == NoteTool.HIGHLIGHTER || activeTool == NoteTool.ERASER),
                            isFingerDrawingEnabled = AppSettingsManager.touchInputMode == TouchInputMode.FINGER_AND_STYLUS,
                            eraserRadiusPx = AppSettingsManager.eraserRadius,
                            scaleProvider = { zoomBoxScale },
                            panXProvider = { -zoomBoxWorldX * zoomBoxScale },
                            panYProvider = { -zoomBoxWorldY * zoomBoxScale },
                            onEraseStart = { state.beginUndoTransaction() },
                            onErase = { wx, wy -> state.eraseNear(wx, wy, AppSettingsManager.eraserRadius, AppSettingsManager.eraserMode) },
                            onEraseEnd = {
                                state.commitUndoTransactionIfChanged()
                                state.saveActivePageData()
                                if (AppSettingsManager.autoSelectPenAfterErase && activeTool == NoteTool.ERASER) {
                                    onAutoSelectPen()
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Dialog: Confirm Delete Current Page
        if (showDeletePageDialog) {
            AlertDialog(
                onDismissRequest = { showDeletePageDialog = false },
                title = {
                    Text(
                        text = "Hapus Halaman ${state.currentPageIndex + 1}?",
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                },
                text = {
                    Text(
                        text = "Seluruh coretan dan konten pada halaman ${state.currentPageIndex + 1} akan dihapus secara permanen. Tindakan ini tidak dapat dibatalkan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF64748B)
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            state.deleteCurrentPage()
                            showDeletePageDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Hapus Halaman", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeletePageDialog = false }) {
                        Text("Batal")
                    }
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = Color.White
            )
        }

        // ── 3. Floating Zoom Percentage Indicator + Zoom Box Toggle (Side-by-Side, No Overlap) ──
        val isLeftHanded = AppSettingsManager.handedness == Handedness.LEFT_HANDED
        Row(
            modifier = Modifier
                .align(if (isLeftHanded) Alignment.BottomEnd else Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(
                    start = if (isLeftHanded) 0.dp else 14.dp,
                    end = if (isLeftHanded) 14.dp else 0.dp,
                    bottom = 14.dp
                )
                .zIndex(15f)
                .rejectPalmAfterStylus(shouldRejectFloatingTouch),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ZoomIndicator(
                scaleProvider = { state.scale },
                onReset = {
                    if (!isZoomLocked) {
                        state.scale = 1f
                        state.panX = 0f
                        state.panY = 0f
                    }
                }
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isZoomLocked) AccentBlue else LernspaceSurfaceCard.copy(alpha = 0.94f),
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, if (isZoomLocked) AccentBlue else LernspaceBorder),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { isZoomLocked = !isZoomLocked }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isZoomLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = if (isZoomLocked) "Buka Kunci Zoom" else "Kunci Zoom",
                        tint = if (isZoomLocked) Color.White else LernspaceDark,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isZoomLocked) "Zoom Terkunci" else "Kunci Zoom",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isZoomLocked) Color.White else LernspaceDark,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

private fun selBounds(sel: LassoSelectionState): Rect = sel.bounds


// ─────────────────────────────────────────────────────────────────────────────
/**
 * Blocks accidental finger/palm touches on floating canvas HUD bars while the stylus
 * is hovering, active, or within the post-lift palm-rejection cooldown window.
 * Explicit Stylus/Eraser taps are never blocked.
 */
private fun Modifier.rejectPalmAfterStylus(
    shouldRejectTouch: () -> Boolean
): Modifier = this.pointerInput(shouldRejectTouch) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
            val hasStylus = event.changes.any {
                it.type == PointerType.Stylus || it.type == PointerType.Eraser
            }
            if (hasStylus) continue

            val multiTouch = event.changes.count { it.type == PointerType.Touch && it.pressed } > 1
            if (shouldRejectTouch() || multiTouch) {
                var swallowed = false
                for (change in event.changes) {
                    if (change.type == PointerType.Touch) {
                        change.consume()
                        swallowed = true
                    }
                }
                if (swallowed && event.changes.any { it.type == PointerType.Touch && it.pressed }) {
                    while (true) {
                        val next = awaitPointerEvent(pass = PointerEventPass.Initial)
                        next.changes.forEach { if (it.type == PointerType.Touch) it.consume() }
                        if (next.changes.none { it.type == PointerType.Touch && it.pressed }) break
                    }
                }
            }
        }
    }
}

