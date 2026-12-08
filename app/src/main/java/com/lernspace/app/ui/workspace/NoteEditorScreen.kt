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
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import com.lernspace.app.ui.workspace.components.DraggableImage
import com.lernspace.app.ui.workspace.components.LockedImageBadge
import com.lernspace.app.ui.workspace.components.DraggableTextBox
import com.lernspace.app.ui.workspace.components.FloatingGraphWindow
import com.lernspace.app.ui.workspace.components.InteractiveGraphDialog
import com.lernspace.app.ui.workspace.components.InteractiveGraphModule
import com.lernspace.app.ui.math3d.Math3DLabScreen
import com.lernspace.app.ui.workspace.components.MarkdownLatexContent
import com.lernspace.app.ui.workspace.components.NoteContextualSubToolbar
import com.lernspace.app.ui.workspace.components.NoteFloatingToolbar
import com.lernspace.app.ui.workspace.components.NotePrimaryToolsRow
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
import com.lernspace.app.data.local.AppSettingsManager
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
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────────────────────
// HELPER: Detect if stroke points were held stationary at the end (hold-to-refine)
// ─────────────────────────────────────────────────────────────────────────────
private fun isStrokeHoldAtEnd(stroke: Stroke, currentScale: Float): Boolean {
    val threshold = AppSettingsManager.shapeSensitivity.thresholdMs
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

data class PdfRenderedTile(
    val pageIndex: Int,
    val bitmap: ImageBitmap,
    val worldLeft: Float,
    val worldTop: Float,
    val worldRight: Float,
    val worldBottom: Float,
    val renderedScale: Float
)

// ─────────────────────────────────────────────────────────────────────────────
// STATE HOLDER: Encapsulates all data and canvas state for one note pane
// ─────────────────────────────────────────────────────────────────────────────
class NotePaneState(
    var note: NoteUiModel,
    private val context: android.content.Context,
    private val coroutineScope: CoroutineScope
) {
    var noteTitle by mutableStateOf(note.title)
    var paperStyle by mutableStateOf(note.paperStyle)
    var isDarkPaper by mutableStateOf(note.isDarkPaper)
    var subject by mutableStateOf(note.subject)
    var documentContent by mutableStateOf(note.documentContent)
    var onInsertImageToDocument: ((Bitmap) -> Unit)? = null
    var onExportDocumentPdf: (() -> Unit)? = null

    fun updateDocumentContent(newContent: String) {
        documentContent = newContent
        note.documentContent = newContent
        val clean = DocxDocumentCodec.exportToPlainText(newContent).replace("\n", " ").trim()
        note.snippet = if (clean.isNotBlank()) clean.take(120) + (if (clean.length > 120) "..." else "") else "Dokumen Teks Kosong..."
        saveActivePageData()
    }

    fun applyUpdatedMeta(updated: NoteUiModel) {
        note = updated
        noteTitle = updated.title
        subject = updated.subject
        documentContent = updated.documentContent
    }

    fun toggleDarkPaper() {
        isDarkPaper = !isDarkPaper
        note.isDarkPaper = isDarkPaper
        AcademicDatabaseManager.persistNote(note)
    }

    fun updatePaperStyle(newStyle: PaperStyle) {
        paperStyle = newStyle
        note.paperStyle = newStyle
        AcademicDatabaseManager.persistNote(note)
    }
    val canvasType: NoteCanvasType get() = note.canvasType

    var currentPageIndex by mutableIntStateOf(note.lastOpenedPageIndex.coerceIn(0, maxOf(0, note.pages.size - 1)))
    var totalPages by mutableIntStateOf(
        if (note.canvasType == NoteCanvasType.PDF_DOCUMENT) maxOf(1, note.pdfTotalPages)
        else maxOf(1, note.pages.size)
    )
    var bookmarkVersion by mutableIntStateOf(0)

    fun isPageBookmarked(pageIndex: Int): Boolean {
        @Suppress("UNUSED_VARIABLE")
        val version = bookmarkVersion
        return pageIndex in note.pages.indices && note.pages[pageIndex].isBookmarked
    }

    fun togglePageBookmark(pageIndex: Int = currentPageIndex) {
        if (pageIndex !in 0 until totalPages) return
        while (note.pages.size <= pageIndex) {
            note.pages.add(NotePageData(pageIndex = note.pages.size))
        }
        val page = note.pages[pageIndex]
        page.isBookmarked = !page.isBookmarked
        bookmarkVersion++
        saveActivePageData(immediate = false)
    }

    fun getPageLabel(pageIndex: Int): String {
        @Suppress("UNUSED_VARIABLE")
        val version = bookmarkVersion
        return note.pages.getOrNull(pageIndex)?.label.orEmpty()
    }

    fun setPageLabel(pageIndex: Int, newLabel: String) {
        if (pageIndex !in 0 until totalPages) return
        while (note.pages.size <= pageIndex) {
            note.pages.add(NotePageData(pageIndex = note.pages.size))
        }
        note.pages[pageIndex].label = newLabel.trim()
        bookmarkVersion++
        saveActivePageData(immediate = false)
    }

    val strokes = mutableStateListOf<Stroke>()
    val canvasStrokeRenderer = CanvasStrokeRenderer.create(true)

    val textBoxes = mutableStateListOf<TextBoxElement>()
    val imageElements = mutableStateListOf<ImageElement>()
    val interactiveModules = mutableStateListOf<InteractiveModuleElement>()
    val aiChatMessages = mutableStateListOf<com.lernspace.app.ui.workspace.ai.AiChatMessage>()

    data class CanvasHistorySnapshot(
        val strokes: List<Stroke>,
        val textBoxes: List<TextBoxElement>,
        val imageElements: List<ImageElement>,
        val interactiveModules: List<InteractiveModuleElement> = emptyList()
    )

    val undoStack = mutableStateListOf<CanvasHistorySnapshot>()
    val redoStack = mutableStateListOf<CanvasHistorySnapshot>()
    private var pendingTransactionSnapshot: CanvasHistorySnapshot? = null

    fun captureSnapshot(): CanvasHistorySnapshot = CanvasHistorySnapshot(
        strokes = strokes.toList(),
        textBoxes = textBoxes.map { it.copy(isSelected = false) },
        imageElements = imageElements.map { it.copy(isSelected = false) },
        interactiveModules = interactiveModules.map { it.copy(isSelected = false) }
    )

    fun pushUndoSnapshot(before: CanvasHistorySnapshot = captureSnapshot()) {
        if (undoStack.size >= 60) {
            undoStack.removeAt(0)
        }
        undoStack.add(before)
        redoStack.clear()
    }

    fun beginUndoTransaction() {
        if (pendingTransactionSnapshot == null) {
            pendingTransactionSnapshot = captureSnapshot()
        }
    }

    fun commitUndoTransactionIfChanged() {
        val before = pendingTransactionSnapshot ?: return
        pendingTransactionSnapshot = null
        val now = captureSnapshot()
        if (before.strokes != now.strokes ||
            before.textBoxes != now.textBoxes ||
            before.imageElements != now.imageElements ||
            before.interactiveModules != now.interactiveModules
        ) {
            pushUndoSnapshot(before)
        }
    }

    private fun applySnapshot(snapshot: CanvasHistorySnapshot) {
        strokes.clear()
        strokes.addAll(snapshot.strokes)
        textBoxes.clear()
        textBoxes.addAll(snapshot.textBoxes.map { it.copy(isSelected = false) })
        imageElements.clear()
        imageElements.addAll(snapshot.imageElements.map { it.copy(isSelected = false) })
        interactiveModules.clear()
        interactiveModules.addAll(snapshot.interactiveModules.map { it.copy(isSelected = false) })
        lassoSelection = null
        if (searchHighlightPageIndex == currentPageIndex && searchHighlightBoxes.isNotEmpty()) {
            val currentSig = HandwrittenNoteRecognizer.computeInkSignature(strokes)
            if (currentSig != searchHighlightStrokeSig) {
                clearSearchHighlights()
            }
        }
    }

    var pdfPageBitmap by mutableStateOf<ImageBitmap?>(null)
    var pdfPageWorldWidth by mutableFloatStateOf(CanvasConstants.PAGE_WIDTH)
    var pdfPageWorldHeight by mutableFloatStateOf(CanvasConstants.PAGE_HEIGHT)
    var pdfTile by mutableStateOf<PdfRenderedTile?>(null)
    var pdfLoadFailed by mutableStateOf(false)

    var isLoadingFromDisk by mutableStateOf(false)

    init {
        val initialIdx = note.lastOpenedPageIndex.coerceIn(0, maxOf(0, note.pages.size - 1))
        currentPageIndex = initialIdx
        if (note.pages.isNotEmpty() && initialIdx in 0 until note.pages.size) {
            val pageToLoad = note.pages[initialIdx]
            strokes.addAll(pageToLoad.strokes)
            textBoxes.addAll(pageToLoad.textBoxes)
            imageElements.addAll(pageToLoad.imageElements)
            interactiveModules.addAll(pageToLoad.interactiveModules)
        }
    }

    // Canvas Viewport Pan & Zoom State
    var scale by mutableFloatStateOf(1f)
    var panX by mutableFloatStateOf(0f)
    var panY by mutableFloatStateOf(0f)
    var lastViewportSize by mutableStateOf(IntSize.Zero)

    // In-Note Search Highlight State
    var searchHighlightQuery by mutableStateOf("")
    var searchHighlightPageIndex by mutableIntStateOf(-1)
    var searchHighlightBoxes by mutableStateOf<List<SearchableTextSegment>>(emptyList())
    var searchHighlightActiveIndex by mutableIntStateOf(0)
    var searchHighlightStrokeSig by mutableStateOf("")

    fun focusSearchHighlight(index: Int) {
        if (searchHighlightBoxes.isEmpty()) return
        val clamped = index.coerceIn(0, searchHighlightBoxes.lastIndex)
        searchHighlightActiveIndex = clamped
        val box = searchHighlightBoxes[clamped]
        val centerX = (box.minX + box.maxX) * 0.5f
        val centerY = (box.minY + box.maxY) * 0.5f
        val vw = lastViewportSize.width.toFloat()
        val vh = lastViewportSize.height.toFloat()
        if (vw > 0f && vh > 0f) {
            val topClearance = (vh * 0.14f).coerceAtLeast(110f)
            val bottomClearance = (vh * 0.14f).coerceAtLeast(110f)
            val safeCenterY = topClearance + ((vh - topClearance - bottomClearance).coerceAtLeast(40f)) * 0.5f
            var targetPanX = vw * 0.5f - centerX * scale
            var targetPanY = safeCenterY - centerY * scale

            if (canvasType != NoteCanvasType.INFINITE_SCRATCHPAD && canvasType != NoteCanvasType.DOC_DOCUMENT) {
                val sheetW = activePageWidth() * scale
                val sheetH = activePageHeight() * scale
                targetPanX = if (sheetW <= vw - 24f) {
                    (vw - sheetW) * 0.5f
                } else {
                    val minX = vw - sheetW - 36f
                    val maxX = 36f
                    if (minX <= maxX) targetPanX.coerceIn(minX, maxX) else (vw - sheetW) * 0.5f
                }
                targetPanY = if (sheetH <= vh - 120f) {
                    (vh - sheetH) * 0.5f
                } else {
                    val minY = vh - sheetH - bottomClearance
                    val maxY = 105f
                    if (minY <= maxY) targetPanY.coerceIn(minY, maxY) else (vh - sheetH) * 0.5f
                }
            }
            panX = targetPanX
            panY = targetPanY
        }
    }

    fun clearSearchHighlights() {
        searchHighlightQuery = ""
        searchHighlightPageIndex = -1
        searchHighlightBoxes = emptyList()
        searchHighlightActiveIndex = 0
        searchHighlightStrokeSig = ""
    }

    // Lasso Selection State
    var lassoSelection by mutableStateOf<LassoSelectionState?>(null)
    val currentLassoLoop = mutableStateListOf<Offset>()

    // Shape Tool live preview
    var shapeDrawStart by mutableStateOf<Offset?>(null)
    var shapeDrawCurrent by mutableStateOf<Offset?>(null)

    fun saveActivePageData(immediate: Boolean = false) {
        if (isLoadingFromDisk) return
        if (searchHighlightPageIndex == currentPageIndex && searchHighlightBoxes.isNotEmpty()) {
            val currentSig = HandwrittenNoteRecognizer.computeInkSignature(strokes)
            if (currentSig != searchHighlightStrokeSig) {
                clearSearchHighlights()
            }
        }
        while (note.pages.size <= currentPageIndex) {
            note.pages.add(NotePageData(pageIndex = note.pages.size))
        }
        val target = note.pages[currentPageIndex]
        target.strokes.clear()
        target.strokes.addAll(strokes)
        target.textBoxes.clear()
        target.textBoxes.addAll(textBoxes)
        target.imageElements.clear()
        target.imageElements.addAll(imageElements)
        target.interactiveModules.clear()
        target.interactiveModules.addAll(interactiveModules)
        note.isDarkPaper = isDarkPaper
        note.paperStyle = paperStyle
        note.lastOpenedPageIndex = currentPageIndex
        AcademicDatabaseManager.persistNote(note, immediate = immediate)
    }

    fun loadActivePageData(index: Int) {
        strokes.clear()
        undoStack.clear()
        redoStack.clear()
        pendingTransactionSnapshot = null
        textBoxes.clear()
        imageElements.clear()
        interactiveModules.clear()
        lassoSelection = null
        currentLassoLoop.clear()
        shapeDrawStart = null
        shapeDrawCurrent = null

        while (note.pages.size <= index) {
            note.pages.add(NotePageData(pageIndex = note.pages.size))
        }
        val source = note.pages[index]
        strokes.addAll(source.strokes)
        textBoxes.addAll(source.textBoxes)
        imageElements.addAll(source.imageElements)
        interactiveModules.addAll(source.interactiveModules)
    }

    suspend fun loadFromDiskAsync() {
        val alreadyInRam = note.isContentLoaded || note.pages.any {
            it.strokes.isNotEmpty() || it.textBoxes.isNotEmpty() || it.imageElements.isNotEmpty() || it.interactiveModules.isNotEmpty()
        }
        if (alreadyInRam || AcademicDatabaseManager.hasPendingSave(note.id)) {
            note.isContentLoaded = true
            val targetIdx = currentPageIndex.coerceIn(0, (note.pages.size - 1).coerceAtLeast(0))
            val targetStrokes = note.pages.getOrNull(targetIdx)?.strokes?.toList().orEmpty()
            if (targetStrokes.isNotEmpty()) {
                withContext(Dispatchers.Default) {
                    SharedStrokeBoundsCache.precomputeBounds(targetStrokes)
                }
            }
            return
        }

        isLoadingFromDisk = true
        try {
            AcademicDatabaseManager.awaitPendingSave(note.id)
            val diskContent = AcademicDatabaseManager.loadNoteContentAsync(note.id)
            if (diskContent != null) {
                note.isDarkPaper = diskContent.isDarkPaper
                isDarkPaper = diskContent.isDarkPaper
                if (diskContent.documentContent != null) {
                    note.documentContent = diskContent.documentContent
                    documentContent = diskContent.documentContent
                }
                if (diskContent.pages.isNotEmpty()) {
                    note.pages.clear()
                    note.pages.addAll(diskContent.pages)
                    bookmarkVersion++
                    totalPages = if (note.canvasType == NoteCanvasType.PDF_DOCUMENT) maxOf(1, note.pdfTotalPages) else maxOf(1, note.pages.size)
                    if (diskContent.lastOpenedPageIndex in 0 until note.pages.size) {
                        note.lastOpenedPageIndex = diskContent.lastOpenedPageIndex
                        currentPageIndex = diskContent.lastOpenedPageIndex
                    }
                }
            }
            note.isContentLoaded = true
            val targetIdx = currentPageIndex.coerceIn(0, (note.pages.size - 1).coerceAtLeast(0))
            val targetStrokes = note.pages.getOrNull(targetIdx)?.strokes?.toList().orEmpty()
            if (targetStrokes.isNotEmpty()) {
                withContext(Dispatchers.Default) {
                    SharedStrokeBoundsCache.precomputeBounds(targetStrokes)
                }
            }
            loadActivePageData(targetIdx)
        } finally {
            isLoadingFromDisk = false
        }
    }

    fun loadPdfPage() {
        if (note.canvasType == NoteCanvasType.PDF_DOCUMENT && !note.pdfUri.isNullOrBlank()) {
            val pageToLoad = currentPageIndex
            pdfTile = null
            pdfLoadFailed = false

            // Fast synchronous cache hit (instant page flip!)
            val currentUri = Uri.parse(note.pdfUri)
            val cached = PdfNoteHelper.getCachedPage(currentUri, pageToLoad, 1400)
            if (cached != null) {
                pdfPageWorldWidth = cached.worldWidth
                pdfPageWorldHeight = cached.worldHeight
                pdfPageBitmap = cached.bitmap.asImageBitmap()
            }

            coroutineScope.launch(Dispatchers.IO) {
                val resolvedUriString = NoteStorageManager.ensurePdfInternal(context, note.id, note.pdfUri!!)
                if (resolvedUriString != null && resolvedUriString != note.pdfUri) {
                    note.pdfUri = resolvedUriString
                    AcademicDatabaseManager.persistNote(note, immediate = true)
                }
                val effectiveUri = Uri.parse(resolvedUriString ?: note.pdfUri)
                val result = PdfNoteHelper.renderPdfPageWithBounds(
                    context = context,
                    uri = effectiveUri,
                    pageIndex = pageToLoad,
                    targetWidth = 1400
                )
                withContext(Dispatchers.Main) {
                    if (currentPageIndex == pageToLoad) {
                        if (result != null) {
                            pdfPageWorldWidth = result.worldWidth
                            pdfPageWorldHeight = result.worldHeight
                            pdfPageBitmap = result.bitmap.asImageBitmap()
                            pdfLoadFailed = false
                        } else {
                            // Retry once with clean renderer cache in case of transient file descriptor contention
                            coroutineScope.launch(Dispatchers.IO) {
                                PdfNoteHelper.invalidatePdfCache(effectiveUri.toString())
                                val retryResult = PdfNoteHelper.renderPdfPageWithBounds(
                                    context = context,
                                    uri = effectiveUri,
                                    pageIndex = pageToLoad,
                                    targetWidth = 1400
                                )
                                withContext(Dispatchers.Main) {
                                    if (currentPageIndex == pageToLoad) {
                                        if (retryResult != null) {
                                            pdfPageWorldWidth = retryResult.worldWidth
                                            pdfPageWorldHeight = retryResult.worldHeight
                                            pdfPageBitmap = retryResult.bitmap.asImageBitmap()
                                            pdfLoadFailed = false
                                        } else {
                                            pdfPageBitmap = null
                                            pdfLoadFailed = true
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // Warm next page cleanly in background for instant Next flip
                if (result != null && pageToLoad + 1 < totalPages) {
                    PdfNoteHelper.preloadPage(context, effectiveUri, pageToLoad + 1, 1400)
                }
            }
        }
    }

    fun goToPage(targetIndex: Int) {
        if (targetIndex != currentPageIndex && targetIndex in 0 until totalPages) {
            saveActivePageData(immediate = true)
            currentPageIndex = targetIndex
            note.lastOpenedPageIndex = targetIndex
            loadActivePageData(targetIndex)
            loadPdfPage()
        }
    }

    private fun activePageHeight(): Float {
        return if (canvasType == NoteCanvasType.PDF_DOCUMENT) pdfPageWorldHeight else CanvasConstants.PAGE_HEIGHT
    }

    private fun activePageWidth(): Float {
        return if (canvasType == NoteCanvasType.PDF_DOCUMENT) pdfPageWorldWidth else CanvasConstants.PAGE_WIDTH
    }

    fun switchPageSeamless(targetIndex: Int) {
        if (targetIndex == currentPageIndex || targetIndex !in 0 until totalPages) return
        val stride = (activePageHeight() + CanvasConstants.PAGE_GAP) * scale
        val delta = targetIndex - currentPageIndex
        saveActivePageData()
        currentPageIndex = targetIndex
        note.lastOpenedPageIndex = targetIndex
        loadActivePageData(targetIndex)
        panY += delta * stride
        if (canvasType == NoteCanvasType.PDF_DOCUMENT) {
            loadPdfPage()
        }
    }

    fun checkSeamlessPageBoundary(viewportHeight: Float) {
        if (canvasType == NoteCanvasType.INFINITE_SCRATCHPAD || canvasType == NoteCanvasType.DOC_DOCUMENT) return
        if (viewportHeight <= 0f) return
        val pageH = activePageHeight()
        val halfGap = CanvasConstants.PAGE_GAP * 0.5f * scale
        val centerScreenY = viewportHeight * 0.5f
        val pageScreenTop = panY
        val pageScreenBottom = panY + pageH * scale
        if (centerScreenY > pageScreenBottom + halfGap && currentPageIndex + 1 < totalPages) {
            switchPageSeamless(currentPageIndex + 1)
        } else if (centerScreenY < pageScreenTop - halfGap && currentPageIndex - 1 >= 0) {
            switchPageSeamless(currentPageIndex - 1)
        }
    }

    suspend fun snapPageIfNeeded(viewportHeight: Float, viewportWidth: Float) {
        if (canvasType == NoteCanvasType.INFINITE_SCRATCHPAD || canvasType == NoteCanvasType.DOC_DOCUMENT) return
        if (viewportHeight <= 0f || viewportWidth <= 0f) return
        checkSeamlessPageBoundary(viewportHeight)

        val sheetH = activePageHeight() * scale
        val sheetW = activePageWidth() * scale

        val targetPanY = when {
            sheetH <= viewportHeight - 120f -> (viewportHeight - sheetH) * 0.5f
            panY > 105f -> 105f
            panY + sheetH < viewportHeight - 36f -> viewportHeight - 36f - sheetH
            else -> panY
        }
        val targetPanX = if (sheetW <= viewportWidth - 24f) {
            (viewportWidth - sheetW) * 0.5f
        } else {
            panX
        }

        if (kotlin.math.abs(targetPanY - panY) > 1.5f || kotlin.math.abs(targetPanX - panX) > 1.5f) {
            val startX = panX
            val startY = panY
            val anim = androidx.compose.animation.core.Animatable(0f)
            anim.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 200,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                )
            ) {
                panX = startX + (targetPanX - startX) * value
                panY = startY + (targetPanY - startY) * value
            }
        }
    }

    fun addNewPage(position: AddPagePosition = AddPagePosition.END) {
        saveActivePageData(immediate = true)
        val insertIndex = when (position) {
            AddPagePosition.BEFORE -> currentPageIndex.coerceIn(0, note.pages.size)
            AddPagePosition.AFTER -> (currentPageIndex + 1).coerceIn(0, note.pages.size)
            AddPagePosition.END -> note.pages.size
        }
        val newPage = NotePageData(pageIndex = insertIndex)
        note.pages.add(insertIndex, newPage)
        note.pages.forEachIndexed { idx, page -> page.pageIndex = idx }
        totalPages = note.pages.size
        currentPageIndex = insertIndex
        note.lastOpenedPageIndex = currentPageIndex
        bookmarkVersion++
        loadActivePageData(currentPageIndex)
        saveActivePageData(immediate = true)
    }

    fun deleteCurrentPage() {
        if (note.pages.size > 1) {
            note.pages.removeAt(currentPageIndex)
            note.pages.forEachIndexed { idx, page -> page.pageIndex = idx }
            val newIdx = if (currentPageIndex >= note.pages.size) note.pages.size - 1 else currentPageIndex
            currentPageIndex = newIdx
            note.lastOpenedPageIndex = newIdx
            totalPages = note.pages.size
            bookmarkVersion++
            loadActivePageData(newIdx)
            loadPdfPage()
            saveActivePageData(immediate = true)
        }
    }

    fun duplicatePage(pageIndex: Int) {
        if (pageIndex in 0 until note.pages.size) {
            saveActivePageData(immediate = true)
            val src = note.pages[pageIndex]
            val newPage = NotePageData(
                pageIndex = note.pages.size,
                strokes = ArrayList(src.strokes),
                textBoxes = ArrayList(src.textBoxes.map { it.copy(id = UUID.randomUUID().toString(), isSelected = false) }),
                imageElements = ArrayList(src.imageElements.map { it.copy(id = UUID.randomUUID().toString(), isSelected = false) })
            )
            note.pages.add(newPage)
            totalPages = note.pages.size
            currentPageIndex = note.pages.size - 1
            note.lastOpenedPageIndex = currentPageIndex
            bookmarkVersion++
            loadActivePageData(currentPageIndex)
            saveActivePageData(immediate = true)
        }
    }

    fun deselectAll() {
        lassoSelection = null
        for (i in textBoxes.indices) {
            textBoxes[i] = textBoxes[i].copy(isSelected = false)
        }
        for (i in imageElements.indices) {
            imageElements[i] = imageElements[i].copy(isSelected = false)
        }
        for (i in interactiveModules.indices) {
            interactiveModules[i] = interactiveModules[i].copy(isSelected = false)
        }
    }

    fun undo() {
        pendingTransactionSnapshot = null
        if (undoStack.isNotEmpty()) {
            val previous = undoStack.removeLast()
            redoStack.add(captureSnapshot())
            applySnapshot(previous)
            saveActivePageData()
        }
    }

    fun redo() {
        pendingTransactionSnapshot = null
        if (redoStack.isNotEmpty()) {
            val next = redoStack.removeLast()
            if (undoStack.size >= 60) {
                undoStack.removeAt(0)
            }
            undoStack.add(captureSnapshot())
            applySnapshot(next)
            saveActivePageData()
        }
    }

    fun clearAll() {
        if (strokes.isEmpty() && textBoxes.isEmpty() && imageElements.isEmpty() && interactiveModules.isEmpty()) return
        pushUndoSnapshot()
        strokes.clear()
        textBoxes.clear()
        imageElements.clear()
        interactiveModules.clear()
        lassoSelection = null
        saveActivePageData(immediate = true)
    }

    private fun distToSegmentSquared(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val l2 = dx * dx + dy * dy
        if (l2 == 0f) {
            val ex = px - x1
            val ey = py - y1
            return ex * ex + ey * ey
        }
        val t = (((px - x1) * dx + (py - y1) * dy) / l2).coerceIn(0f, 1f)
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        val ex = px - projX
        val ey = py - projY
        return ex * ex + ey * ey
    }

    // Cached per-stroke AABB [minX, minY, maxX, maxY] to make eraser hit-testing O(1) per non-intersecting stroke
    private val strokeBoundsCache = WeakHashMap<Stroke, FloatArray>()
    private val reusableInputA = StrokeInput()
    private val reusableInputB = StrokeInput()

    private fun getStrokeBounds(stroke: Stroke): FloatArray? {
        strokeBoundsCache[stroke]?.let { return it }
        val inputs = stroke.inputs
        val count = inputs.size
        if (count == 0) return null
        inputs.populate(0, reusableInputA)
        var minX = reusableInputA.x
        var maxX = reusableInputA.x
        var minY = reusableInputA.y
        var maxY = reusableInputA.y
        for (i in 1 until count) {
            inputs.populate(i, reusableInputA)
            val x = reusableInputA.x
            val y = reusableInputA.y
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
        return floatArrayOf(minX, minY, maxX, maxY).also { strokeBoundsCache[stroke] = it }
    }

    private fun isPointOutsideBounds(x: Float, y: Float, radius: Float, bounds: FloatArray): Boolean {
        return x + radius < bounds[0] ||
            x - radius > bounds[2] ||
            y + radius < bounds[1] ||
            y - radius > bounds[3]
    }

    fun eraseNear(
        touchX: Float,
        touchY: Float,
        radiusPx: Float = AppSettingsManager.eraserRadius,
        mode: EraserMode = AppSettingsManager.eraserMode
    ) {
        val effectiveRadius = radiusPx / scale
        val radiusSquared = effectiveRadius * effectiveRadius

        if (mode == EraserMode.STROKE) {
            for (idx in strokes.indices.reversed()) {
                val stroke = strokes[idx]
                val bounds = getStrokeBounds(stroke) ?: continue
                if (isPointOutsideBounds(touchX, touchY, effectiveRadius, bounds)) continue

                val inputs = stroke.inputs
                val count = inputs.size
                var hit = false
                if (count == 1) {
                    inputs.populate(0, reusableInputA)
                    val dx = reusableInputA.x - touchX
                    val dy = reusableInputA.y - touchY
                    hit = (dx * dx + dy * dy) <= radiusSquared
                } else {
                    inputs.populate(0, reusableInputA)
                    var prevX = reusableInputA.x
                    var prevY = reusableInputA.y
                    for (i in 1 until count) {
                        inputs.populate(i, reusableInputB)
                        val curX = reusableInputB.x
                        val curY = reusableInputB.y
                        if (distToSegmentSquared(touchX, touchY, prevX, prevY, curX, curY) <= radiusSquared) {
                            hit = true
                            break
                        }
                        prevX = curX
                        prevY = curY
                    }
                }
                if (hit) {
                    strokes.removeAt(idx)
                }
            }
        } else {
            // ── Pixel / Segment Erase: cut out points inside radius in-place (zero whole-list clear!) ──
            for (idx in strokes.indices.reversed()) {
                val stroke = strokes[idx]
                val bounds = getStrokeBounds(stroke) ?: continue
                if (isPointOutsideBounds(touchX, touchY, effectiveRadius, bounds)) continue

                val inputs = stroke.inputs
                val count = inputs.size
                if (count == 1) {
                    inputs.populate(0, reusableInputA)
                    val dx = reusableInputA.x - touchX
                    val dy = reusableInputA.y - touchY
                    if ((dx * dx + dy * dy) <= radiusSquared) {
                        strokes.removeAt(idx)
                    }
                    continue
                }

                var hit = false
                inputs.populate(0, reusableInputA)
                var prevX = reusableInputA.x
                var prevY = reusableInputA.y
                if ((prevX - touchX) * (prevX - touchX) + (prevY - touchY) * (prevY - touchY) <= radiusSquared) {
                    hit = true
                } else {
                    for (i in 1 until count) {
                        inputs.populate(i, reusableInputB)
                        val curX = reusableInputB.x
                        val curY = reusableInputB.y
                        if (distToSegmentSquared(touchX, touchY, prevX, prevY, curX, curY) <= radiusSquared) {
                            hit = true
                            break
                        }
                        prevX = curX
                        prevY = curY
                    }
                }

                if (!hit) continue

                val splitParts = ArrayList<Stroke>(2)
                var currentBatch = MutableStrokeInputBatch()

                for (i in 0 until count) {
                    inputs.populate(i, reusableInputA)
                    val dx = reusableInputA.x - touchX
                    val dy = reusableInputA.y - touchY
                    val inside = (dx * dx + dy * dy) <= radiusSquared

                    if (!inside) {
                        currentBatch.add(reusableInputA)
                    } else {
                        if (currentBatch.size >= 2) {
                            splitParts.add(Stroke(stroke.brush, currentBatch))
                            currentBatch = MutableStrokeInputBatch()
                        } else {
                            currentBatch.clear()
                        }
                    }
                }
                if (currentBatch.size >= 2) {
                    splitParts.add(Stroke(stroke.brush, currentBatch))
                }

                when (splitParts.size) {
                    0 -> strokes.removeAt(idx)
                    1 -> strokes[idx] = splitParts[0]
                    else -> {
                        strokes.removeAt(idx)
                        strokes.addAll(idx, splitParts)
                    }
                }
            }
        }
    }

    /**
     * Erases strokes and text boxes that are scratched out by a scribble gesture.
     * Returns true if any content was erased and the gesture should consume the scribble stroke.
     */
    fun eraseWithScribble(scribbleStroke: Stroke): Boolean {
        val sBounds = getStrokeBounds(scribbleStroke) ?: return false
        val pad = maxOf(10f, 16f / scale)
        val sLeft = sBounds[0] - pad
        val sTop = sBounds[1] - pad
        val sRight = sBounds[2] + pad
        val sBottom = sBounds[3] + pad
        val scribbleW = sRight - sLeft
        val scribbleH = sBottom - sTop

        val strokesToRemove = mutableListOf<Stroke>()
        for (i in strokes.indices.reversed()) {
            val stroke = strokes[i]
            if (stroke === scribbleStroke) continue
            val b = getStrokeBounds(stroke) ?: continue

            // AABB fast reject
            if (b[2] < sLeft || b[0] > sRight || b[3] < sTop || b[1] > sBottom) {
                continue
            }

            val strokeW = b[2] - b[0]
            val strokeH = b[3] - b[1]
            val centerX = (b[0] + b[2]) / 2f
            val centerY = (b[1] + b[3]) / 2f

            val isContained = b[0] >= sLeft && b[2] <= sRight && b[1] >= sTop && b[3] <= sBottom
            val isCenterInside = centerX in sLeft..sRight && centerY in sTop..sBottom

            val inputs = stroke.inputs
            val count = inputs.size
            var insideCount = 0
            val step = maxOf(1, count / 16)
            var sampled = 0

            for (k in 0 until count step step) {
                inputs.populate(k, reusableInputA)
                sampled++
                if (reusableInputA.x in sLeft..sRight && reusableInputA.y in sTop..sBottom) {
                    insideCount++
                }
            }

            val insideRatio = if (sampled > 0) insideCount.toFloat() / sampled else 0f

            if (isContained || insideRatio >= 0.30f || (isCenterInside && strokeW <= scribbleW * 1.6f && strokeH <= scribbleH * 1.6f)) {
                strokesToRemove.add(stroke)
            }
        }

        val textBoxesToRemove = mutableListOf<TextBoxElement>()
        for (tb in textBoxes) {
            val tbLeft = tb.x
            val tbTop = tb.y
            val tbRight = tb.x + tb.width
            val tbBottom = tb.y + tb.height

            if (tbRight < sLeft || tbLeft > sRight || tbBottom < sTop || tbTop > sBottom) {
                continue
            }

            val tbCenterX = (tbLeft + tbRight) / 2f
            val tbCenterY = (tbTop + tbBottom) / 2f

            val interLeft = maxOf(sLeft, tbLeft)
            val interTop = maxOf(sTop, tbTop)
            val interRight = minOf(sRight, tbRight)
            val interBottom = minOf(sBottom, tbBottom)
            val interArea = maxOf(0f, interRight - interLeft) * maxOf(0f, interBottom - interTop)
            val tbArea = maxOf(1f, tb.width * tb.height)
            val scribbleArea = maxOf(1f, scribbleW * scribbleH)

            val overlapRatioTb = interArea / tbArea
            val overlapRatioScribble = interArea / scribbleArea
            val isScribbleInsideTb = sLeft >= tbLeft - 20f && sRight <= tbRight + 20f && sTop >= tbTop - 20f && sBottom <= tbBottom + 20f

            if (overlapRatioTb >= 0.25f || overlapRatioScribble >= 0.35f || isScribbleInsideTb || (tbCenterX in sLeft..sRight && tbCenterY in sTop..sBottom)) {
                textBoxesToRemove.add(tb)
            }
        }

        if (strokesToRemove.isEmpty() && textBoxesToRemove.isEmpty()) {
            return false
        }

        pushUndoSnapshot()
        if (strokesToRemove.isNotEmpty()) {
            strokes.removeAll(strokesToRemove)
        }
        if (textBoxesToRemove.isNotEmpty()) {
            textBoxes.removeAll(textBoxesToRemove)
        }
        saveActivePageData()
        return true
    }
}

@Composable
fun rememberNotePaneState(
    note: NoteUiModel,
    context: android.content.Context = LocalContext.current,
    coroutineScope: CoroutineScope = rememberCoroutineScope()
): NotePaneState {
    val state = remember(note.id) {
        NotePaneState(note, context, coroutineScope)
    }
    LaunchedEffect(note.id) {
        state.loadFromDiskAsync()
        state.loadPdfPage()
    }
    DisposableEffect(note.id) {
        onDispose {
            state.saveActivePageData(immediate = true)
        }
    }
    return state
}

// ─────────────────────────────────────────────────────────────────────────────
// MAIN SCREEN: NoteEditorScreen with Unified Toolbar & Optional Split-Screen
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun NoteEditorScreen(
    note: NoteUiModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Browser-style Open Document Tabs for fast note switching
    val openTabs = remember(note.id) { mutableStateListOf(note) }
    var activeTabNoteId by remember(note.id) { mutableStateOf(note.id) }
    val currentTabNote = openTabs.firstOrNull { it.id == activeTabNoteId } ?: note

    // Primary state (never reallocated, survives split and swap!)
    val primaryState = rememberNotePaneState(currentTabNote)

    // Per-tab split-screen pairs so each split-screen lives as 1 unified tab
    val tabSecondaryNotes = remember(note.id) { mutableStateMapOf<String, NoteUiModel>() }
    val tabSwapped = remember(note.id) { mutableStateMapOf<String, Boolean>() }
    val secondaryNote = tabSecondaryNotes[currentTabNote.id]
    val secondaryState = secondaryNote?.let {
        key(it.id) { rememberNotePaneState(it) }
    }
    val isSwapped = tabSwapped[currentTabNote.id] == true

    // Active Note Tracking by Note ID
    var activeNoteId by remember(currentTabNote.id) { mutableStateOf(currentTabNote.id) }

    // Current active state connected to the top toolbar
    val activeState = if (secondaryState != null && activeNoteId == secondaryState.note.id) secondaryState else primaryState
    val savingNoteIds by AcademicDatabaseManager.savingNoteIds.collectAsState()
    val isSavingCurrentTab = primaryState.note.id in savingNoteIds || (secondaryState?.note?.id in savingNoteIds)

    // Split ratio: 0.20f to 0.80f (Default 50:50)
    var splitRatio by remember { mutableFloatStateOf(0.5f) }
    var showSplitNoteDialog by remember { mutableStateOf(false) }
    var isLoadingSplitNote by remember { mutableStateOf(false) }
    var showNewTabDialog by remember { mutableStateOf(false) }

    // Resolved Left and Right Pane States
    val leftState = if (isSwapped && secondaryState != null) secondaryState else primaryState
    val rightState = if (isSwapped) primaryState else secondaryState

    // Tool State: Independent presets for Pen and Highlighter backed by AppSettingsManager
    DisposableEffect(Unit) {
        onDispose {
            AppSettingsManager.ensureSafeActiveTool()
        }
    }
    val activeTool = AppSettingsManager.activeTool
    val penColor = AppSettingsManager.penColor
    val penThickness = AppSettingsManager.penThickness
    val penBrushType = AppSettingsManager.penBrushType
    val highlighterColor = AppSettingsManager.highlighterColor
    val highlighterThickness = AppSettingsManager.highlighterThickness
    val selectedShapeType = AppSettingsManager.selectedShapeType
    var isExporting by remember { mutableStateOf(false) }
    var exportedPdfFile by remember { mutableStateOf<File?>(null) }

    // Audio Lecture Controller
    val audioController = remember(activeState.note.id) {
        NoteAudioController(context, activeState.note.id)
    }
    DisposableEffect(audioController) {
        onDispose {
            audioController.release()
        }
    }
    var showAudioBar by remember(activeState.note.id) {
        mutableStateOf(audioController.hasExistingRecording)
    }

    val activeColor = when (activeTool) {
        NoteTool.HIGHLIGHTER -> highlighterColor
        else -> penColor
    }
    val activeThickness = when (activeTool) {
        NoteTool.HIGHLIGHTER -> highlighterThickness
        else -> penThickness
    }

    // Quantized adaptive epsilon so high-zoom strokes tessellate smoothly without recreating InProgressStrokes mid-pinch
    val adaptiveBrushEpsilon = when {
        activeState.scale > 4f -> 0.02f
        activeState.scale > 2f -> 0.035f
        else -> 0.05f
    }

    // Brush calculation reacting immediately to independent tool presets
    val currentBrush = remember(activeTool, penColor, penThickness, penBrushType, highlighterColor, highlighterThickness, adaptiveBrushEpsilon) {
        when (activeTool) {
            NoteTool.HIGHLIGHTER -> {
                Brush.createWithComposeColor(
                    family = StockBrushes.highlighter(),
                    color = highlighterColor.copy(alpha = 0.40f),
                    size = highlighterThickness,
                    epsilon = adaptiveBrushEpsilon
                )
            }
            else -> {
                val family = when (penBrushType) {
                    PenBrushType.PRESSURE_PEN -> com.lernspace.app.ui.components.FountainPenBrushFamily
                    PenBrushType.MARKER -> StockBrushes.marker()
                }
                Brush.createWithComposeColor(
                    family = family,
                    color = penColor,
                    size = penThickness,
                    epsilon = adaptiveBrushEpsilon
                )
            }
        }
    }

    // Auto-save on exit or disposal
    fun handleBack() {
        primaryState.saveActivePageData(immediate = true)
        secondaryState?.saveActivePageData(immediate = true)
        AppSettingsManager.ensureSafeActiveTool()
        onBack()
    }

    fun handleCloseSplit() {
        secondaryState?.saveActivePageData(immediate = true)
        secondaryNote?.let { AcademicDatabaseManager.persistNote(it, immediate = true) }
        tabSecondaryNotes.remove(currentTabNote.id)
        tabSwapped.remove(currentTabNote.id)
        activeNoteId = primaryState.note.id
    }

    // Hardware / gesture back button handling
    var showEditNoteLinkDialog by remember { mutableStateOf(false) }
    var interactiveGraphFunction by remember { mutableStateOf<String?>(null) }
    var showInteractiveGraphDialog by remember { mutableStateOf(false) }
    var showMath3DDialog by remember { mutableStateOf(false) }
    var math3DInitialEquation by remember { mutableStateOf<String?>(null) }
    var showElementsLibrary by remember { mutableStateOf(false) }
    var rulerState by remember { mutableStateOf(RulerState()) }
    var showClearCanvasDialog by remember { mutableStateOf(false) }
    var showAiAssistantPanel by remember { mutableStateOf(false) }
    var pendingAiAction by remember { mutableStateOf<AiQuickAction?>(null) }
    var isPageSidebarOpen by remember { mutableStateOf(false) }
    var isActiveToolBarOnRight by remember { mutableStateOf(false) }
    var isReadOnlyMode by remember { mutableStateOf(false) }
    var zoomBoxToggleCount by remember { mutableIntStateOf(0) }
    var showSearchNoteDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (showSearchNoteDialog) {
            showSearchNoteDialog = false
            activeState.clearSearchHighlights()
        } else if (showAiAssistantPanel) {
            showAiAssistantPanel = false
        } else if (secondaryNote != null) {
            handleCloseSplit()
        } else {
            handleBack()
        }
    }

    // Image Picker Launcher with safe internal copy & auto-persistence
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { pickedUri ->
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val imageId = UUID.randomUUID().toString()
                    val bitmap = NoteStorageManager.copyImageToInternal(context, pickedUri, imageId)
                    if (bitmap != null) {
                        withContext(Dispatchers.Main) {
                            activeState.deselectAll()
                            // Center spawn point in the user's visible viewport
                            val spawnX = (-activeState.panX + 160f) / activeState.scale
                            val spawnY = (-activeState.panY + 140f) / activeState.scale
                            val aspect = (bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.2f, 5f)
                            // Clean natural initial size in world canvas pixels (450px wide)
                            val baseWidth = 450f
                            val baseHeight = baseWidth / aspect
                            activeState.pushUndoSnapshot()
                            activeState.imageElements.add(
                                ImageElement(
                                    id = imageId,
                                    x = maxOf(40f, spawnX),
                                    y = maxOf(60f, spawnY),
                                    width = baseWidth,
                                    height = baseHeight,
                                    bitmap = bitmap.asImageBitmap(),
                                    isSelected = true
                                )
                            )
                            activeState.saveActivePageData(immediate = true)
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    var showExportScopeDialog by remember { mutableStateOf(false) }
    var lastExportedPageCount by remember { mutableIntStateOf(1) }

    fun runExportPdf(pageIndices: List<Int>? = null) {
        activeState.saveActivePageData()
        lastExportedPageCount = pageIndices?.size ?: activeState.totalPages
        isExporting = true
        coroutineScope.launch(Dispatchers.IO) {
            val file = PdfNoteHelper.exportNoteToPdf(
                context = context,
                note = activeState.note,
                strokeRenderer = activeState.canvasStrokeRenderer,
                pageIndices = pageIndices
            )
            withContext(Dispatchers.Main) {
                isExporting = false
                if (file != null) {
                    exportedPdfFile = file
                } else {
                    android.widget.Toast.makeText(context, "Gagal membuat dokumen PDF", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun handleExportPdf() {
        if (activeState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
            val docPdfHandler = activeState.onExportDocumentPdf
            if (docPdfHandler != null) {
                docPdfHandler()
            } else {
                android.widget.Toast.makeText(context, "Gunakan menu Alat (⋮) > Cetak / Simpan PDF di toolbar dokumen", android.widget.Toast.LENGTH_SHORT).show()
            }
            return
        }
        activeState.saveActivePageData()
        showExportScopeDialog = true
    }

    if (showExportScopeDialog) {
        val bookmarkedIndices = (0 until activeState.totalPages).filter { activeState.isPageBookmarked(it) }
        AlertDialog(
            onDismissRequest = { showExportScopeDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Export PDF",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = LernspaceDark
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pilih halaman yang ingin di-export ke PDF:",
                        fontSize = 13.sp,
                        color = LernspaceTextSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showExportScopeDialog = false
                                runExportPdf(null)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Semua Halaman",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceDark
                                )
                                Text(
                                    text = "${activeState.totalPages} halaman",
                                    fontSize = 11.5.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = LernspaceTextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showExportScopeDialog = false
                                runExportPdf(listOf(activeState.currentPageIndex))
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Hanya Halaman Ini",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceDark
                                )
                                Text(
                                    text = "Halaman ${activeState.currentPageIndex + 1} dari ${activeState.totalPages}",
                                    fontSize = 11.5.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = LernspaceTextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    val hasBookmarked = bookmarkedIndices.isNotEmpty()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasBookmarked) AccentBlue.copy(alpha = 0.08f) else Color(0xFFF8FAFC),
                        border = BorderStroke(
                            1.dp,
                            if (hasBookmarked) AccentBlue.copy(alpha = 0.35f) else LernspaceBorder.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = hasBookmarked) {
                                showExportScopeDialog = false
                                runExportPdf(bookmarkedIndices)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_fn_bookmark),
                                    contentDescription = null,
                                    tint = if (hasBookmarked) AccentBlue else LernspaceTextSecondary.copy(alpha = 0.45f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Hanya Halaman di-Bookmark",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (hasBookmarked) AccentBlue else LernspaceTextSecondary.copy(alpha = 0.6f)
                                    )
                                    Text(
                                        text = if (hasBookmarked) "${bookmarkedIndices.size} halaman dipilih" else "Belum ada halaman di-bookmark",
                                        fontSize = 11.5.sp,
                                        color = if (hasBookmarked) AccentBlue.copy(alpha = 0.8f) else LernspaceTextSecondary.copy(alpha = 0.5f)
                                    )
                                }
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                null,
                                tint = if (hasBookmarked) AccentBlue else LernspaceTextSecondary.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportScopeDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        val currentExportedFile = exportedPdfFile
        if (currentExportedFile != null) {
            ExportPdfSuccessDialog(
                file = currentExportedFile,
                totalPages = lastExportedPageCount,
                onDismiss = { exportedPdfFile = null },
                onShare = {
                    PdfNoteHelper.sharePdf(context, currentExportedFile)
                },
                onSaveToDownloads = {
                    val success = PdfNoteHelper.savePdfToDownloads(context, currentExportedFile)
                    android.widget.Toast.makeText(
                        context,
                        if (success) "Disimpan ke folder Downloads: ${currentExportedFile.name}" else "Gagal menyimpan ke folder Downloads",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
        val showFloatingToolOverlay = activeState.canvasType != NoteCanvasType.DOC_DOCUMENT && !isReadOnlyMode
        val effectiveToolBarOnRight = showFloatingToolOverlay && isActiveToolBarOnRight

        // ── 1. CANVASES: Full Screen or Dual Split View ──
        if (secondaryNote == null || rightState == null) {
            // SINGLE NOTE MODE (Full Width)
            key(primaryState.note.id) {
                if (primaryState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
                    DocumentEditorViewport(
                        title = primaryState.noteTitle,
                        onTitleChange = { newTitle ->
                            primaryState.noteTitle = newTitle
                            primaryState.note.title = newTitle
                            AcademicDatabaseManager.persistNote(primaryState.note)
                        },
                        subject = primaryState.subject,
                        content = primaryState.documentContent,
                        onContentChange = { newContent ->
                            primaryState.updateDocumentContent(newContent)
                        },
                        isDarkTheme = primaryState.isDarkPaper,
                        onTriggerCheatSheet = {
                            showAiAssistantPanel = true
                            pendingAiAction = AiQuickAction.CHEAT_SHEET
                        },
                        onTriggerSummary = {
                            showAiAssistantPanel = true
                            pendingAiAction = AiQuickAction.SUMMARIZE
                        },
                        onExportPdf = { handleExportPdf() },
                        onOpenGraph = {
                            activeNoteId = primaryState.note.id
                            showInteractiveGraphDialog = true
                            interactiveGraphFunction = ""
                        },
                        onRegisterInsertImage = { handler ->
                            primaryState.onInsertImageToDocument = handler
                        },
                        onRegisterExportPdf = { handler ->
                            primaryState.onExportDocumentPdf = handler
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(top = 64.dp)
                    )
                } else {
                    NotePaneViewport(
                        state = primaryState,
                        isActive = true,
                        activeTool = activeTool,
                        currentBrush = currentBrush,
                        selectedColor = activeColor,
                        selectedThickness = activeThickness,
                        selectedShapeType = selectedShapeType,
                        isPageSidebarOpen = isPageSidebarOpen,
                        onTogglePageSidebar = { isPageSidebarOpen = !isPageSidebarOpen },
                        isRightToolBarOccupied = effectiveToolBarOnRight,
                        zoomBoxToggleCount = zoomBoxToggleCount,
                        isReadOnlyMode = isReadOnlyMode,
                        onActivate = { activeNoteId = primaryState.note.id },
                        onOpenGraph = { eq ->
                            interactiveGraphFunction = eq
                            showInteractiveGraphDialog = true
                        },
                        onOpen3DLab = { eq ->
                            math3DInitialEquation = eq
                            showMath3DDialog = true
                        },
                        rulerState = rulerState,
                        onUpdateRulerState = { rulerState = it },
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                    )
                }
            }
        } else {
            // DUAL-NOTE SPLIT SCREEN MODE (Clean canvas, double-tap divider to swap!)
            BoxWithConstraints(modifier = Modifier.fillMaxSize().clipToBounds()) {
                val totalWidthPx = constraints.maxWidth.toFloat()

                Row(modifier = Modifier.fillMaxSize().clipToBounds()) {
                    // LEFT PANE (Strictly clipped & keyed by note ID)
                    Box(
                        modifier = Modifier
                            .weight(splitRatio)
                            .fillMaxHeight()
                            .clipToBounds()
                    ) {
                        key(leftState.note.id) {
                            if (leftState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
                                DocumentEditorViewport(
                                    title = leftState.noteTitle,
                                    onTitleChange = { newTitle ->
                                        leftState.noteTitle = newTitle
                                        leftState.note.title = newTitle
                                        AcademicDatabaseManager.persistNote(leftState.note)
                                    },
                                    subject = leftState.subject,
                                    content = leftState.documentContent,
                                    onContentChange = { newContent ->
                                        leftState.updateDocumentContent(newContent)
                                    },
                                    isDarkTheme = leftState.isDarkPaper,
                                    onTriggerCheatSheet = {
                                        showAiAssistantPanel = true
                                        pendingAiAction = AiQuickAction.CHEAT_SHEET
                                    },
                                    onTriggerSummary = {
                                        showAiAssistantPanel = true
                                        pendingAiAction = AiQuickAction.SUMMARIZE
                                    },
                                    onExportPdf = { handleExportPdf() },
                                    onOpenGraph = {
                                        activeNoteId = leftState.note.id
                                        showInteractiveGraphDialog = true
                                        interactiveGraphFunction = ""
                                    },
                                    onRegisterInsertImage = { handler ->
                                        leftState.onInsertImageToDocument = handler
                                    },
                                    onRegisterExportPdf = { handler ->
                                        leftState.onExportDocumentPdf = handler
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding()
                                        .padding(top = 64.dp)
                                )
                            } else {
                                NotePaneViewport(
                                    state = leftState,
                                    isActive = activeNoteId == leftState.note.id,
                                    activeTool = activeTool,
                                    currentBrush = currentBrush,
                                    selectedColor = activeColor,
                                    selectedThickness = activeThickness,
                                    selectedShapeType = selectedShapeType,
                                    isPageSidebarOpen = isPageSidebarOpen,
                                    onTogglePageSidebar = { isPageSidebarOpen = !isPageSidebarOpen },
                                    zoomBoxToggleCount = zoomBoxToggleCount,
                                    isReadOnlyMode = isReadOnlyMode,
                                    onActivate = { activeNoteId = leftState.note.id },
                                    onOpenGraph = { eq ->
                                        interactiveGraphFunction = eq
                                        showInteractiveGraphDialog = true
                                    },
                                    onOpen3DLab = { eq ->
                                        math3DInitialEquation = eq
                                        showMath3DDialog = true
                                    },
                                    rulerState = rulerState,
                                    onUpdateRulerState = { rulerState = it },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clipToBounds()
                                )
                            }
                        }
                    }

                    // MIDDLE DRAGGABLE DIVIDER (Double-tap to Swap notes!)
                    SplitScreenDivider(
                        onDrag = { dragDeltaPx ->
                            val ratioDelta = dragDeltaPx / totalWidthPx
                            splitRatio = (splitRatio + ratioDelta).coerceIn(0.20f, 0.80f)
                        },
                        onDoubleTap = {
                            tabSwapped[currentTabNote.id] = !isSwapped
                        },
                        onSwap = {
                            tabSwapped[currentTabNote.id] = !isSwapped
                        },
                        onSwitchSecondaryNote = {
                            showSplitNoteDialog = true
                        },
                        modifier = Modifier.zIndex(2f)
                    )

                    // RIGHT PANE (Strictly clipped & keyed by note ID)
                    Box(
                        modifier = Modifier
                            .weight(1f - splitRatio)
                            .fillMaxHeight()
                            .clipToBounds()
                    ) {
                        key(rightState.note.id) {
                            if (rightState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
                                DocumentEditorViewport(
                                    title = rightState.noteTitle,
                                    onTitleChange = { newTitle ->
                                        rightState.noteTitle = newTitle
                                        rightState.note.title = newTitle
                                        AcademicDatabaseManager.persistNote(rightState.note)
                                    },
                                    subject = rightState.subject,
                                    content = rightState.documentContent,
                                    onContentChange = { newContent ->
                                        rightState.updateDocumentContent(newContent)
                                    },
                                    isDarkTheme = rightState.isDarkPaper,
                                    onTriggerCheatSheet = {
                                        showAiAssistantPanel = true
                                        pendingAiAction = AiQuickAction.CHEAT_SHEET
                                    },
                                    onTriggerSummary = {
                                        showAiAssistantPanel = true
                                        pendingAiAction = AiQuickAction.SUMMARIZE
                                    },
                                    onExportPdf = { handleExportPdf() },
                                    onOpenGraph = {
                                        activeNoteId = rightState.note.id
                                        showInteractiveGraphDialog = true
                                        interactiveGraphFunction = ""
                                    },
                                    onRegisterInsertImage = { handler ->
                                        rightState.onInsertImageToDocument = handler
                                    },
                                    onRegisterExportPdf = { handler ->
                                        rightState.onExportDocumentPdf = handler
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding()
                                        .padding(top = 64.dp)
                                )
                            } else {
                                NotePaneViewport(
                                    state = rightState,
                                    isActive = activeNoteId == rightState.note.id,
                                    activeTool = activeTool,
                                    currentBrush = currentBrush,
                                    selectedColor = activeColor,
                                    selectedThickness = activeThickness,
                                    selectedShapeType = selectedShapeType,
                                    isPageSidebarOpen = isPageSidebarOpen,
                                    onTogglePageSidebar = { isPageSidebarOpen = !isPageSidebarOpen },
                                    isRightToolBarOccupied = effectiveToolBarOnRight,
                                    zoomBoxToggleCount = zoomBoxToggleCount,
                                    isReadOnlyMode = isReadOnlyMode,
                                    onActivate = { activeNoteId = rightState.note.id },
                                    onOpenGraph = { eq ->
                                        interactiveGraphFunction = eq
                                        showInteractiveGraphDialog = true
                                    },
                                    onOpen3DLab = { eq ->
                                        math3DInitialEquation = eq
                                        showMath3DDialog = true
                                    },
                                    rulerState = rulerState,
                                    onUpdateRulerState = { rulerState = it },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clipToBounds()
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── 2. SINGLE UNIFIED TOP APP BAR (Serves both notes seamlessly) ──
        UnifiedNoteTopBar(
            isSplitMode = secondaryNote != null && rightState != null,
            activeNoteId = activeNoteId,
            leftNoteId = leftState.note.id,
            leftTitle = leftState.noteTitle,
            onLeftTitleChange = {
                leftState.noteTitle = it
                leftState.note.title = it
            },
            leftSubject = leftState.subject,
            leftCanvasType = leftState.canvasType,
            leftPaperStyle = leftState.paperStyle,
            leftCurrentPage = leftState.currentPageIndex + 1,
            leftTotalPages = leftState.totalPages,
            onLeftChangePaperStyle = { leftState.updatePaperStyle(it) },
            onLeftEditLink = { showEditNoteLinkDialog = true },
            rightNoteId = rightState?.note?.id,
            rightTitle = rightState?.noteTitle,
            rightSubject = rightState?.subject,
            rightCurrentPage = (rightState?.currentPageIndex ?: 0) + 1,
            rightTotalPages = rightState?.totalPages ?: 1,
            onSelectActiveNote = { activeNoteId = it },
            onToggleSplitMode = { showSplitNoteDialog = true },
            onCloseSplit = { handleCloseSplit() },
            activeTool = activeTool,
            onSelectTool = { tool ->
                AppSettingsManager.updateActiveTool(tool)
                if (tool != NoteTool.TEXT) {
                    activeState.deselectAll()
                } else {
                    activeState.deselectAll()
                    activeState.pushUndoSnapshot()
                    val screenCenterX = (-activeState.panX + 260f) / activeState.scale
                    val screenCenterY = (-activeState.panY + 220f) / activeState.scale
                    activeState.textBoxes.add(
                        TextBoxElement(
                            x = maxOf(40f, screenCenterX),
                            y = maxOf(80f, screenCenterY),
                            width = 420f,
                            height = 140f,
                            text = "",
                            isSelected = true
                        )
                    )
                }
            },
            selectedShapeType = selectedShapeType,
            onSelectShapeType = { AppSettingsManager.updateSelectedShapeType(it) },
            penColor = penColor,
            onSelectPenColor = { AppSettingsManager.updatePenColor(it) },
            penThickness = penThickness,
            onSelectPenThickness = { AppSettingsManager.updatePenThickness(it) },
            highlighterColor = highlighterColor,
            onSelectHighlighterColor = { AppSettingsManager.updateHighlighterColor(it) },
            highlighterThickness = highlighterThickness,
            onSelectHighlighterThickness = { AppSettingsManager.updateHighlighterThickness(it) },
            onPickImage = {
                imagePickerLauncher.launch("image/*")
            },
            canUndo = activeState.undoStack.isNotEmpty(),
            onUndo = { activeState.undo() },
            canRedo = activeState.redoStack.isNotEmpty(),
            onRedo = { activeState.redo() },
            onClearAll = { showClearCanvasDialog = true },
            onExportPdf = { handleExportPdf() },
            isExporting = isExporting,
            isDarkPaper = activeState.isDarkPaper,
            onToggleDarkPaper = { activeState.toggleDarkPaper() },
            onOpenGraph = {
                showInteractiveGraphDialog = true
                interactiveGraphFunction = ""
            },
            onOpenElementsLibrary = {
                showElementsLibrary = true
            },
            isRulerVisible = rulerState.isVisible,
            onToggleRuler = {
                rulerState = rulerState.copy(isVisible = !rulerState.isVisible)
            },
            isAiAssistantOpen = showAiAssistantPanel,
            onToggleAiAssistant = {
                showAiAssistantPanel = !showAiAssistantPanel
            },
            onTriggerCheatSheet = {
                showAiAssistantPanel = true
                pendingAiAction = AiQuickAction.CHEAT_SHEET
            },
            isDocMode = activeState.canvasType == NoteCanvasType.DOC_DOCUMENT,
            hasAudioRecording = audioController.hasExistingRecording,
            isAudioBarOpen = showAudioBar,
            onToggleAudioBar = {
                showAudioBar = !showAudioBar
            },
            isPageSidebarOpen = isPageSidebarOpen,
            onTogglePageSidebar = { isPageSidebarOpen = !isPageSidebarOpen },
            isReadOnlyMode = isReadOnlyMode,
            onToggleReadOnlyMode = { isReadOnlyMode = !isReadOnlyMode },
            canAddPage = activeState.canvasType == NoteCanvasType.PAGED_NOTE,
            onAddPage = { activeState.addNewPage() },
            onAddPageAt = { pos -> activeState.addNewPage(pos) },
            currentPage = activeState.currentPageIndex + 1,
            totalPages = activeState.totalPages,
            isCurrentPageBookmarked = activeState.isPageBookmarked(activeState.currentPageIndex),
            onToggleBookmark = { activeState.togglePageBookmark() },
            onDuplicatePage = { activeState.duplicatePage(activeState.currentPageIndex) },
            canDeletePage = activeState.canvasType == NoteCanvasType.PAGED_NOTE && activeState.totalPages > 1,
            onDeletePage = { activeState.deleteCurrentPage() },
            onToggleZoomBox = { zoomBoxToggleCount++ },
            onOpenSearch = {
                if (showSearchNoteDialog) {
                    showSearchNoteDialog = false
                    activeState.clearSearchHighlights()
                } else {
                    showSearchNoteDialog = true
                }
            },
            openTabs = openTabs,
            activeTabNoteId = activeTabNoteId,
            tabSplitTitles = tabSecondaryNotes.mapValues { it.value.title },
            isSaving = isSavingCurrentTab,
            onSelectTab = { tabNote ->
                primaryState.saveActivePageData(immediate = false)
                secondaryState?.saveActivePageData(immediate = false)
                activeTabNoteId = tabNote.id
                activeNoteId = tabNote.id
            },
            onCloseTab = { tabNote ->
                if (openTabs.size <= 1) {
                    handleBack()
                } else {
                    if (tabNote.id == currentTabNote.id) {
                        primaryState.saveActivePageData(immediate = true)
                        secondaryState?.saveActivePageData(immediate = true)
                    }
                    tabSecondaryNotes.remove(tabNote.id)?.let { sec ->
                        AcademicDatabaseManager.persistNote(sec, immediate = true)
                    }
                    tabSwapped.remove(tabNote.id)
                    val idx = openTabs.indexOfFirst { it.id == tabNote.id }
                    openTabs.removeAll { it.id == tabNote.id }
                    if (activeTabNoteId == tabNote.id) {
                        val nextTab = openTabs.getOrElse((idx - 1).coerceAtLeast(0)) { openTabs.first() }
                        activeTabNoteId = nextTab.id
                        activeNoteId = nextTab.id
                    }
                }
            },
            onAddTab = { showNewTabDialog = true },
            onBack = { handleBack() },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(10f)
        )

        // ── 2b. GOODNOTES FLOATING UNDO/REDO + DRAGGABLE ACTIVE TOOL MENU ──
        if (showFloatingToolOverlay) {
            GoodnotesFloatingToolOverlay(
                activeTool = activeTool,
                onSelectTool = { tool ->
                    AppSettingsManager.updateActiveTool(tool)
                    if (tool != NoteTool.TEXT) {
                        activeState.deselectAll()
                    }
                },
                selectedShapeType = selectedShapeType,
                onSelectShapeType = { AppSettingsManager.updateSelectedShapeType(it) },
                penColor = penColor,
                onSelectPenColor = { AppSettingsManager.updatePenColor(it) },
                penThickness = penThickness,
                onSelectPenThickness = { AppSettingsManager.updatePenThickness(it) },
                penBrushType = AppSettingsManager.penBrushType,
                onSelectPenBrushType = { AppSettingsManager.updatePenBrushType(it) },
                highlighterColor = highlighterColor,
                onSelectHighlighterColor = { AppSettingsManager.updateHighlighterColor(it) },
                highlighterThickness = highlighterThickness,
                onSelectHighlighterThickness = { AppSettingsManager.updateHighlighterThickness(it) },
                eraserRadius = AppSettingsManager.eraserRadius,
                onSelectEraserRadius = { AppSettingsManager.updateEraserRadius(it) },
                eraserMode = AppSettingsManager.eraserMode,
                onSelectEraserMode = { AppSettingsManager.updateEraserMode(it) },
                canUndo = activeState.undoStack.isNotEmpty(),
                onUndo = { activeState.undo() },
                canRedo = activeState.redoStack.isNotEmpty(),
                onRedo = { activeState.redo() },
                isPageSidebarOpen = isPageSidebarOpen,
                onRightDockOccupiedChange = { isActiveToolBarOnRight = it },
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(top = 86.dp)
                    .zIndex(9f)
            )
        }

        // Floating Audio Lecture Bar (Positioned gracefully below topbar)
        AnimatedVisibility(
            visible = showAudioBar,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 74.dp)
                .zIndex(12f)
        ) {
            AudioLectureBar(
                audioController = audioController,
                onClose = { showAudioBar = false }
            )
        }

        // High-Performance Floating GeoGebra-style 2D Function & Circle Graph Window
        if (showInteractiveGraphDialog) {
            FloatingGraphWindow(
                equationRaw = interactiveGraphFunction ?: "",
                isDarkTheme = activeState.isDarkPaper,
                onClose = {
                    showInteractiveGraphDialog = false
                    interactiveGraphFunction = null
                },
                onInsertGraphToNote = { bitmap, equations ->
                    if (activeState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
                        val handler = activeState.onInsertImageToDocument
                        if (handler != null) {
                            handler(bitmap)
                        } else {
                            coroutineScope.launch(Dispatchers.IO) {
                                val stream = ByteArrayOutputStream()
                                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                                val base64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                                val dataUri = "data:image/png;base64,$base64"
                                withContext(Dispatchers.Main) {
                                    val (setup, cleanBody) = DocPageSetup.extractFromContent(activeState.documentContent)
                                    val imgTag = "<p><img data-wrap=\"break\" src=\"$dataUri\" style=\"width: 360px; max-width: 100%;\"></p>"
                                    activeState.updateDocumentContent(DocPageSetup.packWithContent(setup, cleanBody + imgTag))
                                    Toast.makeText(context, "Grafik kartesius disisipkan ke dokumen", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    } else {
                        val sel = activeState.lassoSelection
                        val curScale = activeState.scale.coerceAtLeast(0.05f)
                        val spawnX = (-activeState.panX + 160f) / curScale
                        val spawnY = (-activeState.panY + 140f) / curScale
                        val insertX = sel?.bounds?.left?.coerceAtLeast(32f) ?: spawnX.coerceAtLeast(32f)
                        val insertY = (sel?.bounds?.bottom?.plus(20f))?.coerceAtLeast(32f) ?: spawnY.coerceAtLeast(32f)
                        activeState.pushUndoSnapshot()
                        activeState.deselectAll()

                        // Insert only the graph image directly without LaTeX formula text box
                        activeState.imageElements.add(
                            ImageElement(
                                x = insertX,
                                y = insertY,
                                bitmap = bitmap.asImageBitmap(),
                                width = 560f,
                                height = 420f,
                                isSelected = true
                            )
                        )
                        activeState.saveActivePageData(immediate = true)
                        activeState.lassoSelection = null
                        Toast.makeText(context, "Grafik kartesius disisipkan ke catatan", Toast.LENGTH_SHORT).show()
                    }
                },
                onInsertInteractiveModule = if (activeState.canvasType != NoteCanvasType.DOC_DOCUMENT) {
                    { eq, params ->
                        val sel = activeState.lassoSelection
                        val curScale = activeState.scale.coerceAtLeast(0.05f)
                        val spawnX = (-activeState.panX + 140f) / curScale
                        val spawnY = (-activeState.panY + 120f) / curScale
                        val insertX = sel?.bounds?.left?.coerceAtLeast(32f) ?: spawnX.coerceAtLeast(32f)
                        val insertY = (sel?.bounds?.bottom?.plus(20f))?.coerceAtLeast(32f) ?: spawnY.coerceAtLeast(32f)
                        activeState.pushUndoSnapshot()
                        activeState.deselectAll()
                        activeState.interactiveModules.add(
                            InteractiveModuleElement(
                                x = insertX,
                                y = insertY,
                                width = 640f,
                                height = 560f,
                                moduleType = InteractiveModuleType.GRAPH_SLIDER,
                                equation = eq,
                                parameters = params,
                                isSelected = true
                            )
                        )
                        activeState.saveActivePageData(immediate = true)
                        activeState.lassoSelection = null
                        showInteractiveGraphDialog = false
                        interactiveGraphFunction = null
                        Toast.makeText(context, "Modul grafik interaktif disisipkan", Toast.LENGTH_SHORT).show()
                    }
                } else null,
                onOpen3DLab = {
                    math3DInitialEquation = null
                    showMath3DDialog = true
                },
                modifier = Modifier.zIndex(20f)
            )
        }

        // Dedicated Math 3D Lab Fullscreen Dialog
        if (showMath3DDialog) {
            Dialog(
                onDismissRequest = {
                    showMath3DDialog = false
                    math3DInitialEquation = null
                },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Math3DLabScreen(
                        initialEquation = math3DInitialEquation,
                        onNavigateBack = {
                            showMath3DDialog = false
                            math3DInitialEquation = null
                        },
                        onInsertSnapshotToNote = { bitmap ->
                            if (activeState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
                                val handler = activeState.onInsertImageToDocument
                                if (handler != null) {
                                    handler(bitmap)
                                } else {
                                    coroutineScope.launch(Dispatchers.IO) {
                                        val stream = ByteArrayOutputStream()
                                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                                        val base64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                                        val dataUri = "data:image/png;base64,$base64"
                                        withContext(Dispatchers.Main) {
                                            val (setup, cleanBody) = DocPageSetup.extractFromContent(activeState.documentContent)
                                            val imgTag = "<p><img data-wrap=\"break\" src=\"$dataUri\" style=\"width: 360px; max-width: 100%;\"></p>"
                                            activeState.updateDocumentContent(DocPageSetup.packWithContent(setup, cleanBody + imgTag))
                                            Toast.makeText(context, "Snapshot 3D disisipkan ke dokumen", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            } else {
                                val curScale = activeState.scale.coerceAtLeast(0.05f)
                                val spawnX = (-activeState.panX + 160f) / curScale
                                val spawnY = (-activeState.panY + 140f) / curScale
                                activeState.pushUndoSnapshot()
                                activeState.deselectAll()
                                activeState.imageElements.add(
                                    ImageElement(
                                        x = spawnX,
                                        y = spawnY,
                                        bitmap = bitmap.asImageBitmap(),
                                        width = 560f,
                                        height = 420f,
                                        isSelected = true
                                    )
                                )
                                activeState.saveActivePageData(immediate = true)
                                Toast.makeText(context, "Snapshot 3D disisipkan ke catatan", Toast.LENGTH_SHORT).show()
                            }
                            showMath3DDialog = false
                            math3DInitialEquation = null
                        }
                    )
                }
            }
        }

        // Elements & Stamps Reusable Library Dialog
        if (showElementsLibrary && activeState.canvasType != NoteCanvasType.DOC_DOCUMENT) {
            val screenConfig = androidx.compose.ui.platform.LocalConfiguration.current
            val screenDensity = androidx.compose.ui.platform.LocalDensity.current.density
            ElementsLibraryDialog(
                isDarkTheme = activeState.isDarkPaper,
                onDismiss = { showElementsLibrary = false },
                onInsertElement = { stamp ->
                    val curScale = activeState.scale.coerceAtLeast(0.05f)
                    val viewCenterPxX = screenConfig.screenWidthDp * screenDensity * 0.5f
                    val viewCenterPxY = screenConfig.screenHeightDp * screenDensity * 0.5f
                    val centerWorldX = (-activeState.panX + viewCenterPxX) / curScale
                    val centerWorldY = (-activeState.panY + viewCenterPxY) / curScale
                    val (newStrokes, newTextBoxes, newImages) = ElementStampManager.instantiateOnCanvas(
                        stamp = stamp,
                        centerWorldX = centerWorldX,
                        centerWorldY = centerWorldY
                    )
                    activeState.pushUndoSnapshot()
                    activeState.deselectAll()
                    activeState.strokes.addAll(newStrokes)
                    activeState.textBoxes.addAll(newTextBoxes)
                    activeState.imageElements.addAll(newImages)
                    val combinedBounds = LassoHelper.computeCombinedBounds(newStrokes, newTextBoxes, newImages)
                        ?: Rect(
                            centerWorldX - stamp.width / 2f,
                            centerWorldY - stamp.height / 2f,
                            centerWorldX + stamp.width / 2f,
                            centerWorldY + stamp.height / 2f
                        )
                    activeState.lassoSelection = LassoSelectionState(
                        selectedStrokes = newStrokes.toMutableList(),
                        selectedTextBoxes = newTextBoxes.toMutableList(),
                        selectedImages = newImages.toMutableList(),
                        bounds = combinedBounds
                    )
                    AppSettingsManager.updateActiveTool(NoteTool.LASSO)
                    activeState.saveActivePageData(immediate = true)
                    showElementsLibrary = false
                    Toast.makeText(context, "Element \"${stamp.name}\" ditempelkan", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // Floating Mimo Lab Simulation Window (PiP)
        MimoLabActiveSession.activeFloatingSimulation?.let { activeSim ->
            MimoFloatingSimWindow(
                simulation = activeSim,
                isDarkTheme = false,
                onInsertSnapshotToNote = { bitmap ->
                    if (activeState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
                        val handler = activeState.onInsertImageToDocument
                        if (handler != null) {
                            handler(bitmap)
                        } else {
                            coroutineScope.launch(Dispatchers.IO) {
                                val stream = ByteArrayOutputStream()
                                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                                val base64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
                                val dataUri = "data:image/png;base64,$base64"
                                withContext(Dispatchers.Main) {
                                    val (setup, cleanBody) = DocPageSetup.extractFromContent(activeState.documentContent)
                                    val imgTag = "<p><img data-wrap=\"break\" src=\"$dataUri\" style=\"width: 480px; max-width: 100%;\"></p>"
                                    activeState.updateDocumentContent(DocPageSetup.packWithContent(setup, cleanBody + imgTag))
                                    Toast.makeText(context, "Snapshot simulasi disisipkan ke dokumen", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    } else {
                        val curScale = activeState.scale.coerceAtLeast(0.05f)
                        val spawnX = (-activeState.panX + 160f) / curScale
                        val spawnY = (-activeState.panY + 140f) / curScale
                        activeState.pushUndoSnapshot()
                        activeState.deselectAll()
                        activeState.imageElements.add(
                            ImageElement(
                                x = spawnX.coerceAtLeast(32f),
                                y = spawnY.coerceAtLeast(32f),
                                bitmap = bitmap.asImageBitmap(),
                                width = 560f,
                                height = 380f,
                                isSelected = true
                            )
                        )
                        activeState.saveActivePageData(immediate = true)
                        Toast.makeText(context, "Snapshot simulasi disisipkan ke catatan", Toast.LENGTH_SHORT).show()
                    }
                },
                onClose = {
                    MimoLabActiveSession.clearFloatingSimulation()
                },
                modifier = Modifier.zIndex(50f)
            )
        }

        // Consume any pending snapshot passed from Mimo Lab
        LaunchedEffect(MimoLabActiveSession.pendingSnapshotBitmap) {
            val bitmap = MimoLabActiveSession.consumePendingSnapshot() ?: return@LaunchedEffect
            val curScale = activeState.scale.coerceAtLeast(0.05f)
            val spawnX = (-activeState.panX + 160f) / curScale
            val spawnY = (-activeState.panY + 140f) / curScale
            activeState.pushUndoSnapshot()
            activeState.deselectAll()
            activeState.imageElements.add(
                ImageElement(
                    x = spawnX.coerceAtLeast(32f),
                    y = spawnY.coerceAtLeast(32f),
                    bitmap = bitmap.asImageBitmap(),
                    width = 560f,
                    height = 380f,
                    isSelected = true
                )
            )
            activeState.saveActivePageData()
            Toast.makeText(context, "Snapshot simulasi disisipkan ke catatan", Toast.LENGTH_SHORT).show()
        }

        // Dialog: Confirm Clear Canvas (Zero accidental clears!)
        if (showClearCanvasDialog) {
            AlertDialog(
                onDismissRequest = { showClearCanvasDialog = false },
                shape = RoundedCornerShape(18.dp),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Filled.DeleteSweep,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Hapus Semua Coretan?",
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                    }
                },
                text = {
                    Text(
                        text = "Seluruh coretan, rumus matematika, dan gambar pada Halaman ${activeState.currentPageIndex + 1} akan dihapus bersih.\n\nTindakan ini masih dapat dibatalkan dengan tombol Undo jika kamu belum berpindah halaman.",
                        color = LernspaceTextSecondary,
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            activeState.clearAll()
                            showClearCanvasDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Hapus Bersih", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = { showClearCanvasDialog = false },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Batal", color = LernspaceDark)
                    }
                }
            )
        }

        if (showEditNoteLinkDialog) {
            com.lernspace.app.ui.workspace.components.EditNoteLinkDialog(
                note = leftState.note,
                subjects = AcademicWorkspaceState.subjects,
                topics = AcademicWorkspaceState.topics,
                onDismiss = { showEditNoteLinkDialog = false },
                onConfirm = { newTitle, selectedSubject, selectedTopic ->
                    showEditNoteLinkDialog = false
                    leftState.saveActivePageData(immediate = true)
                    val updated = AcademicWorkspaceState.updateNoteLinkAndTitle(
                        noteId = leftState.note.id,
                        newTitle = newTitle,
                        subject = selectedSubject,
                        topic = selectedTopic
                    )
                    if (updated != null) {
                        leftState.applyUpdatedMeta(updated)
                    }
                }
            )
        }

        // ── 3c. FLOATING SEARCH BAR: Non-blocking, draggable, live handwriting & text search ──
        AnimatedVisibility(
            visible = showSearchNoteDialog,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 92.dp, end = 16.dp)
                .zIndex(25f)
        ) {
            FloatingNoteSearchBar(
                activeState = activeState,
                onClose = {
                    showSearchNoteDialog = false
                    activeState.clearSearchHighlights()
                }
            )
        }

        // ── 3b. MODAL DIALOG: Open Existing or Create New Note Tab ──
        if (showNewTabDialog) {
            SplitNotePickerDialog(
                currentNoteId = currentTabNote.id,
                availableNotes = AcademicWorkspaceState.notes,
                onSelectNote = { selectedNote ->
                    primaryState.saveActivePageData(immediate = false)
                    secondaryState?.saveActivePageData(immediate = false)
                    if (openTabs.none { it.id == selectedNote.id }) {
                        openTabs.add(selectedNote)
                    }
                    activeTabNoteId = selectedNote.id
                    activeNoteId = selectedNote.id
                    showNewTabDialog = false
                },
                onCreateScratchpad = {
                    primaryState.saveActivePageData()
                    secondaryState?.saveActivePageData()
                    val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
                    val newDoc = NoteUiModel(
                        title = "Catatan Baru ${openTabs.size + 1}",
                        subject = currentTabNote.subject.ifBlank { "Umum" },
                        date = dateStr,
                        snippet = "",
                        subjectId = currentTabNote.subjectId,
                        paperStyle = currentTabNote.paperStyle,
                        canvasType = NoteCanvasType.PAGED_NOTE
                    )
                    AcademicWorkspaceState.notes.add(0, newDoc)
                    AcademicDatabaseManager.persistNote(newDoc, immediate = true)
                    openTabs.add(newDoc)
                    activeTabNoteId = newDoc.id
                    activeNoteId = newDoc.id
                    showNewTabDialog = false
                },
                onDismiss = { showNewTabDialog = false }
            )
        }

        // ── 3. MODAL DIALOG: Choose or Create Secondary Note for Split Screen ──
        if (showSplitNoteDialog) {
            SplitNotePickerDialog(
                currentNoteId = primaryState.note.id,
                availableNotes = AcademicWorkspaceState.notes,
                onSelectNote = { selectedNote ->
                    showSplitNoteDialog = false
                    isLoadingSplitNote = true
                    coroutineScope.launch {
                        try {
                            primaryState.saveActivePageData()
                            val pages = withContext(Dispatchers.IO) {
                                AcademicDatabaseManager.loadPagesForNote(selectedNote.id)
                            }
                            if (pages != null && pages.isNotEmpty()) {
                                selectedNote.pages.clear()
                                selectedNote.pages.addAll(pages)
                            }
                            tabSecondaryNotes[currentTabNote.id] = selectedNote
                            tabSwapped[currentTabNote.id] = false
                            activeNoteId = selectedNote.id
                        } finally {
                            isLoadingSplitNote = false
                        }
                    }
                },
                onCreateScratchpad = {
                    primaryState.saveActivePageData()
                    val newScratch = AcademicWorkspaceState.createScratchpad("Scratchpad Pembanding")
                    tabSecondaryNotes[currentTabNote.id] = newScratch
                    tabSwapped[currentTabNote.id] = false
                    activeNoteId = newScratch.id
                    showSplitNoteDialog = false
                },
                onDismiss = { showSplitNoteDialog = false }
            )
        }

        // ── Split-Screen Loading Animation Overlay ──
        AnimatedVisibility(
            visible = isLoadingSplitNote,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(50f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.25f))
                    .clickable(enabled = false, onClick = {}),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, LernspaceBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = AccentBlue,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "Membuka split screen...",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LernspaceDark
                        )
                    }
                }
            }
        }

        // ── Tablet-First AI Study Assistant Side Panel (Full Height, Slides from Right) ──
        AnimatedVisibility(
            visible = showAiAssistantPanel,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .zIndex(30f)
        ) {
            AiAssistantSidePanel(
                messages = activeState.aiChatMessages,
                noteTitle = activeState.noteTitle,
                subject = activeState.subject,
                currentPage = activeState.currentPageIndex + 1,
                totalPages = activeState.totalPages,
                canvasTypeTitle = activeState.canvasType.title,
                onClose = { showAiAssistantPanel = false },
                onCapturePageSnapshot = {
                    withContext(Dispatchers.Default) {
                        PageCaptureHelper.capturePageBitmap(context, activeState, targetWidth = 1200)
                    }
                },
                onExtractPageText = {
                    if (activeState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
                        DocxDocumentCodec.exportToPlainText(activeState.documentContent).ifBlank { "Dokumen masih kosong." }
                    } else {
                        PageCaptureHelper.extractPageText(activeState)
                    }
                },
                onInsertToNote = { content ->
                    if (activeState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
                        val current = activeState.documentContent
                        val (setup, cleanBody) = DocPageSetup.extractFromContent(current)
                        val contentHtml = DocxDocumentCodec.markdownToHtml(content)
                        val updatedBody = if (cleanBody.isBlank() || cleanBody == "<p><br></p>") {
                            contentHtml
                        } else {
                            "$cleanBody$contentHtml"
                        }
                        val packed = DocPageSetup.packWithContent(setup, updatedBody)
                        activeState.updateDocumentContent(packed)
                        android.widget.Toast.makeText(context, "Materi AI berhasil dimuat ke Dokumen", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        val screenCenterX = (-activeState.panX + 260f) / activeState.scale
                        val screenCenterY = (-activeState.panY + 220f) / activeState.scale
                        activeState.deselectAll()
                        activeState.pushUndoSnapshot()
                        val lineCount = content.lines().size.coerceAtLeast(content.length / 38)
                        val calculatedHeight = (lineCount * 36f + 70f).coerceIn(240f, 650f)
                        activeState.textBoxes.add(
                            TextBoxElement(
                                x = maxOf(40f, screenCenterX),
                                y = maxOf(80f, screenCenterY),
                                width = 560f,
                                height = calculatedHeight,
                                text = content,
                                fontSize = 24f,
                                hasBackground = true,
                                isSelected = true
                            )
                        )
                        AppSettingsManager.updateActiveTool(NoteTool.TEXT)
                        activeState.saveActivePageData(immediate = true)
                        android.widget.Toast.makeText(context, "Materi AI berhasil ditempel ke catatan", android.widget.Toast.LENGTH_SHORT).show()
                    }
                },
                onSaveFlashcards = { cards ->
                    val deck = FlashcardDeckUi(
                        title = "${activeState.noteTitle} · Flashcards",
                        description = "Dihasilkan otomatis oleh Mimo dari Halaman ${activeState.currentPageIndex + 1}",
                        subjectId = activeState.note.subjectId,
                        subjectName = activeState.subject,
                        sourceNoteId = activeState.note.id
                    )
                    AcademicWorkspaceState.addFlashcardDeck(deck)
                    for (card in cards) {
                        AcademicWorkspaceState.addFlashcard(
                            FlashcardUi(
                                deckId = deck.id,
                                front = card.front,
                                back = card.back,
                                hint = card.hint
                            )
                        )
                    }
                },
                onSaveAsNewNote = { title, content ->
                    val lineCount = content.lines().size.coerceAtLeast(content.length / 38)
                    val calculatedHeight = (lineCount * 36f + 80f).coerceIn(320f, 960f)
                    val newNote = NoteUiModel(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        subject = activeState.subject,
                        date = "Today, " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()),
                        snippet = content.take(120).replace("\n", " ") + "...",
                        subjectId = activeState.note.subjectId,
                        topicId = activeState.note.topicId,
                        topicName = activeState.note.topicName,
                        canvasType = NoteCanvasType.PAGED_NOTE,
                        paperStyle = PaperStyle.BLANK,
                        isDarkPaper = activeState.isDarkPaper,
                        isScratchpad = false
                    )
                    val firstPage = NotePageData(
                        pageIndex = 0,
                        textBoxes = mutableListOf(
                            TextBoxElement(
                                x = 60f,
                                y = 80f,
                                width = 680f,
                                height = calculatedHeight,
                                text = content,
                                fontSize = 24f,
                                hasBackground = true,
                                isSelected = false
                            )
                        )
                    )
                    newNote.pages.clear()
                    newNote.pages.add(firstPage)
                    AcademicWorkspaceState.notes.add(0, newNote)
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistNote(newNote)
                    android.widget.Toast.makeText(context, "Dokumen \"$title\" tersimpan di Study Desk", android.widget.Toast.LENGTH_LONG).show()
                },
                pendingQuickAction = pendingAiAction,
                onQuickActionHandled = { pendingAiAction = null }
            )
        }
    }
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
private fun NotePaneViewport(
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
    rulerState: RulerState = RulerState(),
    onUpdateRulerState: (RulerState) -> Unit = {},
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
    var lassoAiMode by remember { mutableStateOf(LassoAiMode.AI_TUTOR) }
    var showSaveElementDialog by remember { mutableStateOf(false) }

    val triggerLassoAi: (LassoSelectionState, String, LassoAiMode) -> Unit = { sel, customQuestion, mode ->
        lassoAiMode = mode
        showLassoAiDialog = true
        lassoAiResponse = null
        lassoAiError = null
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
            lassoAiError = "Layanan Learnspace Cloud AI sedang tidak tersedia. Periksa koneksi internet kamu lalu coba lagi."
        } else {
            isAskingLassoAi = true
            val strokesSnapshot = effectiveStrokes
            val textSnippets = sel.selectedTextBoxes.mapNotNull { it.text.trim().takeIf { t -> t.isNotEmpty() } }
            val imageBitmapsSrc = effectiveImages.map { it.bitmap }

            lassoAiJob?.cancel()
            lassoAiJob = coroutineScope.launch {
                val sendBitmaps = mutableListOf<android.graphics.Bitmap>()
                val bitmapsToRecycle = mutableListOf<android.graphics.Bitmap>()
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
                        lassoAiError = "Tidak ada konten tulisan, gambar, atau halaman yang terdeteksi di dalam area lasso."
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
                    bitmapsToRecycle.forEach { if (!it.isRecycled) it.recycle() }
                    isAskingLassoAi = false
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

                        if (!isFingerDrawing || activeTool == NoteTool.TEXT || activeTool == NoteTool.IMAGE) {
                            // ── MODE HANYA STYLUS (Palm Rejection Maksimal) ──
                            // 1 Jari = Geser (Pan), 2 Jari = Zoom & Pan, Stylus = Tulis
                            // Pengecualian: sentuhan 1 jari di atas TextBox/Gambar tetap diteruskan agar bisa dipindah pakai tangan!
                            if (down.type == PointerType.Touch) {
                                val worldDownX = (down.position.x - state.panX) / state.scale
                                val worldDownY = (down.position.y - state.panY) / state.scale
                                val hitPlacedElement = state.textBoxes.any { tb ->
                                    val topPad = if (tb.isSelected) maxOf(with(density) { 72.dp.toPx() }, with(density) { 72.dp.toPx() } / state.scale) else 16f / state.scale
                                    val sidePad = if (tb.isSelected) maxOf(with(density) { 48.dp.toPx() }, with(density) { 48.dp.toPx() } / state.scale) else 16f / state.scale
                                    worldDownX in (tb.x - sidePad)..(tb.x + tb.width + sidePad) &&
                                        worldDownY in (tb.y - topPad)..(tb.y + tb.height + sidePad)
                                } || state.imageElements.any { img ->
                                    if (activeTool == NoteTool.IMAGE || img.isSelected || !img.isLocked) {
                                        val topPad = if (img.isSelected) with(density) { 72.dp.toPx() } / state.scale else 16f / state.scale
                                        val sidePad = if (img.isSelected) with(density) { 64.dp.toPx() } / state.scale else 16f / state.scale
                                        worldDownX in (img.x - sidePad)..(img.x + img.width + sidePad) &&
                                            worldDownY in (img.y - topPad)..(img.y + img.height + sidePad)
                                    } else {
                                        // Locked image: check if tap hits the lock badge at top-right
                                        val pad = with(density) { 44.dp.toPx() } / state.scale
                                        val badgeX = img.x + img.width
                                        val badgeY = img.y
                                        worldDownX in (badgeX - pad)..(badgeX + pad) &&
                                            worldDownY in (badgeY - pad)..(badgeY + pad)
                                    }
                                } || state.interactiveModules.any { mod ->
                                    val pad = 16f / state.scale
                                    worldDownX in (mod.x - pad)..(mod.x + mod.width + pad) &&
                                        worldDownY in (mod.y - pad)..(mod.y + mod.height + pad)
                                }

                                if (hitPlacedElement) {
                                    // Allow finger tap/drag on TextBox or Image, unless user puts a 2nd finger down to pinch-zoom
                                    while (true) {
                                        val ev = awaitPointerEvent(pass = PointerEventPass.Initial)
                                        val pressedTouches = ev.changes.filter { it.type == PointerType.Touch && it.pressed }
                                        if (pressedTouches.isEmpty()) break
                                        if (pressedTouches.size >= 2) {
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
                                val tapStartTime = System.currentTimeMillis()

                                while (true) {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)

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
                                            state.deselectAll()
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
                            }
                        } else {
                            // ── MODE SENTUHAN TANGAN & STYLUS ──
                            // 1 Jari / Stylus = Coret-coret (Drawing/Eraser/Shape/Lasso)
                            // 2 Jari = Geser (Pan) & Zoom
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

            // Placed Images Layer (Rendered inside pane on top of paper surface, below inking layer)
            state.imageElements.forEachIndexed { index, img ->
                key(img.id) {
                    val isVisible = img.isSelected || (
                        img.x + img.width >= cullingBounds[0] && img.x <= cullingBounds[2] &&
                        img.y + img.height >= cullingBounds[1] && img.y <= cullingBounds[3]
                    )
                    if (isVisible) {
                        DraggableImage(
                            image = img,
                            isDarkTheme = state.isDarkPaper,
                            scaleProvider = { state.scale },
                            panXProvider = { state.panX },
                            panYProvider = { state.panY },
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
                            onDelete = {
                                state.pushUndoSnapshot()
                                state.imageElements.remove(img)
                                state.saveActivePageData()
                            },
                            isSelectionEnabled = !img.isLocked || activeTool == NoteTool.IMAGE || activeTool == NoteTool.LASSO,
                            modifier = Modifier.zIndex(if (img.isSelected) 10f else if (!img.isLocked) 2f else 0f)
                        )
                    }
                }
            }

            // Interactive Modules Layer (Live widgets such as Graph + Auto-Sliders)
            state.interactiveModules.forEachIndexed { index, mod ->
                key(mod.id) {
                    val isVisible = mod.isSelected || (
                        mod.x + mod.width >= cullingBounds[0] && mod.x <= cullingBounds[2] &&
                        mod.y + mod.height >= cullingBounds[1] && mod.y <= cullingBounds[3]
                    )
                    if (isVisible) {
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

            var lassoHiddenStrokes by remember { mutableStateOf<Set<Stroke>>(emptySet()) }
            var lassoMovingStrokes by remember { mutableStateOf<List<Stroke>>(emptyList()) }
            var lassoDragOffset by remember { mutableStateOf(Offset.Zero) }
            var lassoScaleFactor by remember { mutableFloatStateOf(1f) }
            var lassoScalePivot by remember { mutableStateOf(Offset.Zero) }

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
                            state.pushUndoSnapshot()
                            state.strokes.addAll(strokesToAdd)
                            state.saveActivePageData()
                        }
                    }
                },
                isEraserMode = activeTool == NoteTool.ERASER && isActive,
                isDarkPaper = state.isDarkPaper,
                isDrawingEnabled = !isReadOnlyMode && state.lassoSelection == null && (activeTool == NoteTool.PEN || activeTool == NoteTool.HIGHLIGHTER || activeTool == NoteTool.ERASER),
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
                },
                hiddenStrokes = lassoHiddenStrokes,
                movingStrokes = lassoMovingStrokes,
                movingOffsetProvider = { lassoDragOffset },
                movingScaleProvider = { lassoScaleFactor },
                movingPivotProvider = { lassoScalePivot },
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
                            modifier = Modifier.zIndex(4f)
                        )
                    }
                }
            }

            // Shape Tool Drawing & Live Preview Layer (Strictly clipped)
            if (activeTool == NoteTool.SHAPE && isActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .pointerInput(state.note.id, selectedShapeType, currentBrush, isFingerDrawing) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val isAllowed = down.type == PointerType.Stylus || down.type == PointerType.Eraser || (isFingerDrawing && down.type == PointerType.Touch)
                                if (!isAllowed) {
                                    return@awaitEachGesture
                                }

                                val worldStart = Offset((down.position.x - state.panX) / state.scale, (down.position.y - state.panY) / state.scale)
                                state.shapeDrawStart = worldStart
                                state.shapeDrawCurrent = worldStart

                                drag(down.id) { change ->
                                    val isChangeAllowed = change.type == PointerType.Stylus || change.type == PointerType.Eraser || (isFingerDrawing && change.type == PointerType.Touch)
                                    if (isChangeAllowed) {
                                        change.consume()
                                        state.shapeDrawCurrent = Offset((change.position.x - state.panX) / state.scale, (change.position.y - state.panY) / state.scale)
                                    }
                                }

                                val start = state.shapeDrawStart
                                val end = state.shapeDrawCurrent
                                if (start != null && end != null && (end - start).getDistance() > 15f) {
                                    val newStroke = ShapeRecognizer.generateGeometricShape(
                                        type = selectedShapeType,
                                        start = start,
                                        end = end,
                                        brush = currentBrush
                                    )
                                    state.pushUndoSnapshot()
                                    state.strokes.add(newStroke)
                                    state.saveActivePageData()
                                }
                                state.shapeDrawStart = null
                                state.shapeDrawCurrent = null
                            }
                        }
                )

                // Live Preview Canvas
                Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
                    clipRect(0f, 0f, size.width, size.height) {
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
                                    drawLine(color = shapePreviewColor, start = Offset(sX, sY), end = Offset(eX, eY), strokeWidth = strokeW)
                                    val dx = eX - sX
                                    val dy = eY - sY
                                    val angle = kotlin.math.atan2(dy, dx)
                                    val headLen = minOf(36f * state.scale, kotlin.math.hypot(dx, dy) * 0.35f)
                                    val headAngle = Math.toRadians(30.0).toFloat()
                                    drawLine(
                                        color = shapePreviewColor,
                                        start = Offset(eX, eY),
                                        end = Offset(eX - headLen * kotlin.math.cos(angle - headAngle), eY - headLen * kotlin.math.sin(angle - headAngle)),
                                        strokeWidth = strokeW
                                    )
                                    drawLine(
                                        color = shapePreviewColor,
                                        start = Offset(eX, eY),
                                        end = Offset(eX - headLen * kotlin.math.cos(angle + headAngle), eY - headLen * kotlin.math.sin(angle + headAngle)),
                                        strokeWidth = strokeW
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Placed Draggable Text Boxes Layer (Rendered inside pane with viewport culling)
            state.textBoxes.forEachIndexed { index, boxElement ->
                key(boxElement.id) {
                    val isVisible = boxElement.isSelected || (
                        boxElement.x + boxElement.width >= cullingBounds[0] && boxElement.x <= cullingBounds[2] &&
                        boxElement.y + boxElement.height >= cullingBounds[1] && boxElement.y <= cullingBounds[3]
                    )
                    if (isVisible) {
                        DraggableTextBox(
                            box = boxElement,
                            scaleProvider = { state.scale },
                            panXProvider = { state.panX },
                            panYProvider = { state.panY },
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
                            onTextChange = { newText ->
                                val idx = state.textBoxes.indexOfFirst { it.id == boxElement.id }
                                if (idx != -1) {
                                    state.textBoxes[idx] = state.textBoxes[idx].copy(text = newText)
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
                            modifier = Modifier.zIndex(if (boxElement.isSelected) 10f else 3f)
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
                        if (sel.selectedStrokes.isNotEmpty()) {
                            val hidden = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Stroke, Boolean>())
                            hidden.addAll(sel.selectedStrokes)
                            lassoHiddenStrokes = hidden
                            lassoMovingStrokes = sel.selectedStrokes.toList()
                        }
                        lassoDragOffset = Offset.Zero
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
                        val latestSel = state.lassoSelection ?: sel
                        state.lassoSelection = latestSel.copy(
                            bounds = latestSel.bounds.translate(Offset(totalDx, totalDy))
                        )
                        lassoHiddenStrokes = emptySet()
                        lassoMovingStrokes = emptyList()
                        lassoDragOffset = Offset.Zero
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
                                for (i in oldStrokes.indices) {
                                    val oldStroke = oldStrokes[i]
                                    val newStroke = translatedStrokes[i]
                                    val idxInMain = indexMap[oldStroke]
                                    if (idxInMain != null) {
                                        state.strokes[idxInMain] = newStroke
                                    }
                                    if (i < sel.selectedStrokes.size && sel.selectedStrokes[i] === oldStroke) {
                                        sel.selectedStrokes[i] = newStroke
                                    }
                                }
                                val latestSel = state.lassoSelection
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

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .zIndex(16f)
                        .pointerInput(state.note.id, activeTool, state.lassoSelection == null, isFingerDrawing) {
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
                                    val resizeCornerRadius = 28f * density.density
                                    val distToResizeCorner = kotlin.math.hypot(
                                        (screenPoint.x - screenBounds.right).toDouble(),
                                        (screenPoint.y - screenBounds.bottom).toDouble()
                                    ).toFloat()
                                    if (distToResizeCorner <= resizeCornerRadius) {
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
                                                    for (box in curSel.selectedTextBoxes) {
                                                        box.x += dx
                                                        box.y += dy
                                                    }
                                                    for (img in curSel.selectedImages) {
                                                        img.x += dx
                                                        img.y += dy
                                                    }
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
                                    state.currentLassoLoop.clear()
                                    state.currentLassoLoop.add(worldPoint)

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
                                        val loopCopy = LassoHelper.simplifyPolygon(
                                            state.currentLassoLoop,
                                            minDistance = 10f / state.scale.coerceAtLeast(0.1f)
                                        )
                                        val polyBounds = LassoHelper.computePolygonBounds(loopCopy, padding = 8f)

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
                                            } else if (polyBounds != null && (polyBounds.width >= 12f || polyBounds.height >= 12f)) {
                                                val regionStrokes = state.strokes.filter {
                                                    LassoHelper.isStrokeInBounds(it, polyBounds) || LassoHelper.isStrokeSelected(it, loopCopy, polyBounds)
                                                }.toMutableList()
                                                val regionBoxes = state.textBoxes.filter {
                                                    LassoHelper.isTextBoxSelected(it, loopCopy)
                                                }.toMutableList()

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
                                        }
                                    }
                                    state.currentLassoLoop.clear()
                                }
                            }
                        }
                )

                // Render in-progress Lasso loop (Strictly clipped)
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
                    Canvas(modifier = Modifier.fillMaxSize().clipToBounds()) {
                        val sel = state.lassoSelection ?: return@Canvas
                        if (sel.isEmpty) return@Canvas
                        val dragOff = lassoDragOffset
                        val sc = lassoScaleFactor
                        val piv = lassoScalePivot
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
                            drawRoundRect(
                                color = AccentBlue,
                                topLeft = Offset(sLeft, sTop),
                                size = Size(sWidth, sHeight),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                                style = DrawStroke(
                                    width = 2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                                )
                            )
                        }
                    }

                    // Bottom-Right Corner Resize Handle for Lasso Selection
                    if (curSel.selectedStrokes.isNotEmpty() || curSel.selectedTextBoxes.isNotEmpty() || curSel.selectedImages.isNotEmpty()) {
                        var resizeBaseDiag by remember { mutableFloatStateOf(1f) }
                        var resizeAccumDelta by remember { mutableStateOf(Offset.Zero) }
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 4.dp,
                            border = BorderStroke(2.dp, AccentBlue),
                            modifier = Modifier
                                .zIndex(18f)
                                .offset {
                                    val sel = state.lassoSelection
                                    if (sel != null && !sel.isEmpty) {
                                        val dragOff = lassoDragOffset
                                        val sc = lassoScaleFactor
                                        val piv = lassoScalePivot
                                        val wRight = if (sc != 1f) piv.x + (sel.bounds.right - piv.x) * sc else sel.bounds.right + dragOff.x
                                        val wBottom = if (sc != 1f) piv.y + (sel.bounds.bottom - piv.y) * sc else sel.bounds.bottom + dragOff.y
                                        val sRight = wRight * state.scale + state.panX
                                        val sBottom = wBottom * state.scale + state.panY
                                        IntOffset(
                                            x = (sRight - 17.dp.toPx()).roundToInt(),
                                            y = (sBottom - 17.dp.toPx()).roundToInt()
                                        )
                                    } else {
                                        IntOffset(-1000, -1000)
                                    }
                                }
                                .size(34.dp)
                                .pointerInput(state.note.id) {
                                    detectDragGestures(
                                        onDragStart = {
                                            val sel = state.lassoSelection ?: return@detectDragGestures
                                            beginLassoMove(sel)
                                            val piv = Offset(sel.bounds.left, sel.bounds.top)
                                            lassoScalePivot = piv
                                            lassoScaleFactor = 1f
                                            resizeAccumDelta = Offset.Zero
                                            val bw = (sel.bounds.width * state.scale).coerceAtLeast(24f)
                                            val bh = (sel.bounds.height * state.scale).coerceAtLeast(24f)
                                            resizeBaseDiag = kotlin.math.hypot(bw.toDouble(), bh.toDouble()).toFloat().coerceAtLeast(24f)
                                        },
                                        onDragEnd = {
                                            val sel = state.lassoSelection
                                            val factor = lassoScaleFactor
                                            val pivot = lassoScalePivot
                                            if (sel != null && kotlin.math.abs(factor - 1f) > 0.01f) {
                                                for (box in sel.selectedTextBoxes) {
                                                    box.x = pivot.x + (box.x - pivot.x) * factor
                                                    box.y = pivot.y + (box.y - pivot.y) * factor
                                                    box.width = (box.width * factor).coerceAtLeast(60f)
                                                    box.height = (box.height * factor).coerceAtLeast(40f)
                                                }
                                                for (img in sel.selectedImages) {
                                                    img.x = pivot.x + (img.x - pivot.x) * factor
                                                    img.y = pivot.y + (img.y - pivot.y) * factor
                                                    img.width = (img.width * factor).coerceAtLeast(40f)
                                                    img.height = (img.height * factor).coerceAtLeast(40f)
                                                }
                                                if (sel.selectedStrokes.isNotEmpty()) {
                                                    val oldStrokes = sel.selectedStrokes.toList()
                                                    lassoCommitJob?.cancel()
                                                    lassoCommitJob = coroutineScope.launch {
                                                        val scaledStrokes = withContext(Dispatchers.Default) {
                                                            ArrayList<Stroke>(oldStrokes.size).apply {
                                                                for (i in oldStrokes.indices) {
                                                                    add(ShapeRecognizer.scaleStroke(oldStrokes[i], factor, pivot))
                                                                }
                                                            }
                                                        }
                                                        Snapshot.withMutableSnapshot {
                                                            val indexMap = java.util.IdentityHashMap<Stroke, Int>(state.strokes.size)
                                                            for (idx in state.strokes.indices) {
                                                                indexMap[state.strokes[idx]] = idx
                                                            }
                                                            for (i in oldStrokes.indices) {
                                                                val oldStroke = oldStrokes[i]
                                                                val newStroke = scaledStrokes[i]
                                                                val idxInMain = indexMap[oldStroke]
                                                                if (idxInMain != null) {
                                                                    state.strokes[idxInMain] = newStroke
                                                                }
                                                                if (i < sel.selectedStrokes.size && sel.selectedStrokes[i] === oldStroke) {
                                                                    sel.selectedStrokes[i] = newStroke
                                                                }
                                                            }
                                                            val latestSel = state.lassoSelection
                                                            if (latestSel != null) {
                                                                val b = latestSel.bounds
                                                                latestSel.copy(
                                                                    bounds = Rect(
                                                                        left = pivot.x + (b.left - pivot.x) * factor,
                                                                        top = pivot.y + (b.top - pivot.y) * factor,
                                                                        right = pivot.x + (b.right - pivot.x) * factor,
                                                                        bottom = pivot.y + (b.bottom - pivot.y) * factor
                                                                    )
                                                                ).also { state.lassoSelection = it }
                                                            }
                                                            lassoHiddenStrokes = emptySet()
                                                            lassoMovingStrokes = emptyList()
                                                            lassoDragOffset = Offset.Zero
                                                            lassoScaleFactor = 1f
                                                        }
                                                        lassoCommitJob = null
                                                        state.commitUndoTransactionIfChanged()
                                                        state.saveActivePageData()
                                                    }
                                                } else {
                                                    val b = sel.bounds
                                                    state.lassoSelection = sel.copy(
                                                        bounds = Rect(
                                                            left = pivot.x + (b.left - pivot.x) * factor,
                                                            top = pivot.y + (b.top - pivot.y) * factor,
                                                            right = pivot.x + (b.right - pivot.x) * factor,
                                                            bottom = pivot.y + (b.bottom - pivot.y) * factor
                                                        )
                                                    )
                                                    lassoHiddenStrokes = emptySet()
                                                    lassoMovingStrokes = emptyList()
                                                    lassoDragOffset = Offset.Zero
                                                    lassoScaleFactor = 1f
                                                    state.commitUndoTransactionIfChanged()
                                                    state.saveActivePageData()
                                                }
                                            } else {
                                                lassoHiddenStrokes = emptySet()
                                                lassoMovingStrokes = emptyList()
                                                lassoDragOffset = Offset.Zero
                                                lassoScaleFactor = 1f
                                            }
                                        },
                                        onDragCancel = {
                                            lassoHiddenStrokes = emptySet()
                                            lassoMovingStrokes = emptyList()
                                            lassoDragOffset = Offset.Zero
                                            lassoScaleFactor = 1f
                                        }
                                    ) { change, dragAmount ->
                                        change.consume()
                                        resizeAccumDelta += dragAmount
                                        val proj = (resizeAccumDelta.x + resizeAccumDelta.y) * 0.707f
                                        lassoScaleFactor = ((resizeBaseDiag + proj) / resizeBaseDiag).coerceIn(0.35f, 3.5f)
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInFull,
                                    contentDescription = "Ubah Ukuran",
                                    tint = AccentBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    // Floating Action Menu (Follows selection bounds dynamically)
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
                                    val sWidth = maxOf(40f, sRight - sLeft)
                                    IntOffset(
                                        x = (sLeft + sWidth / 2f - 190.dp.toPx()).roundToInt().coerceAtLeast(16),
                                        y = (sTop - 52.dp.toPx()).roundToInt().coerceAtLeast(70)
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

                                        // Ubah ke Rumus, Cek Jawaban, Soal Serupa
                                        LassoAiMode.entries.filter { it != LassoAiMode.AI_TUTOR }.forEach { mode ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = LernspaceSurfaceLow,
                                                border = BorderStroke(1.dp, LernspaceBorder),
                                                modifier = Modifier.clickable {
                                                    lassoAiCustomPrompt = ""
                                                    triggerLassoAi(curSel, "", mode)
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    if (mode == LassoAiMode.FORMULA) {
                                                        Icon(Icons.Filled.Functions, contentDescription = null, tint = LernspaceDark, modifier = Modifier.size(12.dp))
                                                    }
                                                    Text(
                                                        text = mode.label,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = LernspaceTextPrimary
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

        // ── 4. Zoom Box (Kotak Zoom Tulis ala GoodNotes) ──
        var isZoomBoxEnabled by remember(state.note.id) { mutableStateOf(false) }
        LaunchedEffect(zoomBoxToggleCount) {
            if (zoomBoxToggleCount > 0 && isActive) {
                isZoomBoxEnabled = !isZoomBoxEnabled
            }
        }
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
                                    state.pushUndoSnapshot()
                                    state.strokes.addAll(processed)
                                    state.saveActivePageData()
                                }
                            },
                            isEraserMode = activeTool == NoteTool.ERASER && isActive,
                            isDarkPaper = state.isDarkPaper,
                            isDrawingEnabled = !isReadOnlyMode && (activeTool == NoteTool.PEN || activeTool == NoteTool.HIGHLIGHTER || activeTool == NoteTool.ERASER),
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
// COMPONENT: Draggable Middle Divider (Double-Tap to Swap Notes!)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun SplitScreenDivider(
    onDrag: (Float) -> Unit,
    onDoubleTap: () -> Unit,
    onSwap: () -> Unit = onDoubleTap,
    onSwitchSecondaryNote: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var isDragging by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(28.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        try {
                            view.performHapticFeedback(android.view.HapticFeedbackConstants.CONTEXT_CLICK)
                        } catch (e: Exception) {}
                        onDoubleTap()
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount.x)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Vertical Divider Line
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(if (isDragging) 3.dp else 2.dp)
                .background(if (isDragging) AccentBlue else Color(0xFFCBD5E1))
        )

        // Center Tactile Handle + Quick Split Controls (Swap & Switch Note)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 3.dp,
                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                modifier = Modifier
                    .size(24.dp)
                    .clickable(onClick = onSwap)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.SwapHoriz,
                        contentDescription = "Tukar Posisi Split",
                        tint = AccentBlue,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isDragging) AccentBlue else Color.White,
                shadowElevation = if (isDragging) 6.dp else 3.dp,
                border = BorderStroke(1.dp, if (isDragging) AccentBlue else Color(0xFFCBD5E1)),
                modifier = Modifier.size(width = 16.dp, height = 54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.DragIndicator,
                        contentDescription = "Geser Pembagi (Ketuk 2x untuk Menukar Posisi Catatan)",
                        tint = if (isDragging) Color.White else Color(0xFF64748B),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 3.dp,
                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                modifier = Modifier
                    .size(24.dp)
                    .clickable(onClick = onSwitchSecondaryNote)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.LibraryBooks,
                        contentDescription = "Ganti Catatan Split",
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Single Unified Floating Top Bar
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun UnifiedNoteTopBar(
    isSplitMode: Boolean,
    activeNoteId: String,
    leftNoteId: String,
    leftTitle: String,
    onLeftTitleChange: (String) -> Unit,
    leftSubject: String,
    leftCanvasType: NoteCanvasType,
    leftPaperStyle: PaperStyle,
    leftCurrentPage: Int,
    leftTotalPages: Int,
    onLeftChangePaperStyle: (PaperStyle) -> Unit = {},
    onLeftEditLink: () -> Unit = {},
    rightNoteId: String?,
    rightTitle: String?,
    rightSubject: String?,
    rightCurrentPage: Int,
    rightTotalPages: Int,
    onSelectActiveNote: (String) -> Unit,
    onToggleSplitMode: () -> Unit,
    onCloseSplit: () -> Unit,
    activeTool: NoteTool,
    onSelectTool: (NoteTool) -> Unit,
    selectedShapeType: GeometricShapeType = GeometricShapeType.RECTANGLE,
    onSelectShapeType: (GeometricShapeType) -> Unit = {},
    penColor: Color,
    onSelectPenColor: (Color) -> Unit,
    penThickness: Float,
    onSelectPenThickness: (Float) -> Unit,
    highlighterColor: Color,
    onSelectHighlighterColor: (Color) -> Unit,
    highlighterThickness: Float,
    onSelectHighlighterThickness: (Float) -> Unit,
    onPickImage: () -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    canRedo: Boolean,
    onRedo: () -> Unit,
    onClearAll: () -> Unit,
    onExportPdf: () -> Unit,
    isExporting: Boolean,
    isDarkPaper: Boolean = false,
    onToggleDarkPaper: () -> Unit = {},
    onOpenGraph: () -> Unit = {},
    onOpenElementsLibrary: () -> Unit = {},
    isRulerVisible: Boolean = false,
    onToggleRuler: () -> Unit = {},
    isAiAssistantOpen: Boolean = false,
    onToggleAiAssistant: () -> Unit = {},
    onTriggerCheatSheet: () -> Unit = {},
    isDocMode: Boolean = false,
    hasAudioRecording: Boolean = false,
    isAudioBarOpen: Boolean = false,
    onToggleAudioBar: () -> Unit = {},
    isPageSidebarOpen: Boolean = false,
    onTogglePageSidebar: () -> Unit = {},
    isReadOnlyMode: Boolean = false,
    onToggleReadOnlyMode: () -> Unit = {},
    canAddPage: Boolean = false,
    onAddPage: () -> Unit = {},
    onAddPageAt: (AddPagePosition) -> Unit = { onAddPage() },
    currentPage: Int = 1,
    totalPages: Int = 1,
    isCurrentPageBookmarked: Boolean = false,
    onToggleBookmark: () -> Unit = {},
    onDuplicatePage: () -> Unit = {},
    canDeletePage: Boolean = false,
    onDeletePage: () -> Unit = {},
    onToggleZoomBox: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    openTabs: List<NoteUiModel> = emptyList(),
    activeTabNoteId: String = "",
    tabSplitTitles: Map<String, String> = emptyMap(),
    isSaving: Boolean = false,
    onSelectTab: (NoteUiModel) -> Unit = {},
    onCloseTab: (NoteUiModel) -> Unit = {},
    onAddTab: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // ── LAYER 1: Goodnotes Document Tabs Bar (#274D7D, active tab #3463A3) ──
        GoodnotesDocumentTabsBar(
            openTabs = openTabs,
            activeTabNoteId = activeTabNoteId,
            isSplitMode = isSplitMode,
            splitRightNoteId = rightNoteId,
            splitRightTitle = rightTitle,
            tabSplitTitles = tabSplitTitles,
            isSaving = isSaving,
            onSelectTab = onSelectTab,
            onCloseTab = onCloseTab,
            onOpenNoteInfo = onLeftEditLink,
            onAddTab = onAddTab,
            onCloseSplit = onCloseSplit,
            onBack = onBack
        )

        // ── LAYER 2: Goodnotes Navigation Bar (#3463A3) ──
        GoodnotesNavigationBar(
            isDocMode = isDocMode,
            isPageSidebarOpen = isPageSidebarOpen,
            onTogglePageSidebar = onTogglePageSidebar,
            onOpenSearch = onOpenSearch,
            isAiAssistantOpen = isAiAssistantOpen,
            onToggleAiAssistant = onToggleAiAssistant,
            isReadOnlyMode = isReadOnlyMode,
            onToggleReadOnlyMode = onToggleReadOnlyMode,
            activeTool = activeTool,
            onSelectTool = onSelectTool,
            penColor = penColor,
            highlighterColor = highlighterColor,
            onPickImage = onPickImage,
            onOpenGraph = onOpenGraph,
            onOpenElementsLibrary = onOpenElementsLibrary,
            isRulerVisible = isRulerVisible,
            onToggleRuler = onToggleRuler,
            onTriggerCheatSheet = onTriggerCheatSheet,
            isAudioBarOpen = isAudioBarOpen,
            onToggleAudioBar = onToggleAudioBar,
            onToggleZoomBox = onToggleZoomBox,
            isDarkPaper = isDarkPaper,
            onToggleDarkPaper = onToggleDarkPaper,
            isSplitMode = isSplitMode,
            onToggleSplitMode = onToggleSplitMode,
            onCloseSplit = onCloseSplit,
            canAddPage = canAddPage,
            onAddPage = onAddPage,
            onAddPageAt = onAddPageAt,
            isExporting = isExporting,
            onExportPdf = onExportPdf,
            leftCanvasType = leftCanvasType,
            leftPaperStyle = leftPaperStyle,
            onLeftChangePaperStyle = onLeftChangePaperStyle,
            onEditNoteInfo = onLeftEditLink,
            onClearAll = onClearAll,
            currentPage = currentPage,
            totalPages = totalPages,
            isCurrentPageBookmarked = isCurrentPageBookmarked,
            onToggleBookmark = onToggleBookmark,
            onDuplicatePage = onDuplicatePage,
            canDeletePage = canDeletePage,
            onDeletePage = onDeletePage
        )
    }
}

@Composable
private fun NoteTitleCapsule(
    isSplitMode: Boolean,
    activeNoteId: String,
    leftNoteId: String,
    leftTitle: String,
    onLeftTitleChange: (String) -> Unit,
    leftSubject: String,
    leftCanvasType: NoteCanvasType,
    leftPaperStyle: PaperStyle,
    leftCurrentPage: Int,
    leftTotalPages: Int,
    onLeftChangePaperStyle: (PaperStyle) -> Unit,
    onLeftEditLink: () -> Unit,
    rightNoteId: String?,
    rightTitle: String?,
    onSelectActiveNote: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = modifier.widthIn(min = 140.dp, max = 290.dp)
    ) {
        if (!isSplitMode) {
            Row(
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = leftTitle,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (leftSubject.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier
                            .widthIn(max = 96.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onLeftEditLink)
                    ) {
                        Text(
                            text = leftSubject,
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        } else {
            // SPLIT SCREEN DUAL TABS
            Row(
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Tab Left Note
                val isLeftActive = activeNoteId == leftNoteId
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isLeftActive) Color.White else Color.White.copy(alpha = 0.16f),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectActiveNote(leftNoteId) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = leftTitle,
                            fontSize = 11.sp,
                            fontWeight = if (isLeftActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (isLeftActive) Color(0xFF1E293B) else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Tab Right Note
                if (rightNoteId != null) {
                    val isRightActive = activeNoteId == rightNoteId
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isRightActive) Color.White else Color.White.copy(alpha = 0.16f),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectActiveNote(rightNoteId) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rightTitle ?: "Catatan 2",
                                fontSize = 11.sp,
                                fontWeight = if (isRightActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (isRightActive) Color(0xFF1E293B) else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteActionsCapsule(
    isDocMode: Boolean = false,
    isSplitMode: Boolean,
    onToggleSplitMode: () -> Unit,
    onCloseSplit: () -> Unit,
    onEditNoteInfo: () -> Unit = {},
    leftCanvasType: NoteCanvasType = NoteCanvasType.PAGED_NOTE,
    leftPaperStyle: PaperStyle = PaperStyle.RULED,
    onLeftChangePaperStyle: (PaperStyle) -> Unit = {},
    isExporting: Boolean,
    onExportPdf: () -> Unit,
    isDarkPaper: Boolean,
    onToggleDarkPaper: () -> Unit,
    onOpenGraph: () -> Unit = {},
    onOpenElementsLibrary: () -> Unit = {},
    isRulerVisible: Boolean = false,
    onToggleRuler: () -> Unit = {},
    isAiAssistantOpen: Boolean = false,
    onToggleAiAssistant: () -> Unit = {},
    onTriggerCheatSheet: () -> Unit = {},
    canUndo: Boolean,
    onUndo: () -> Unit,
    canRedo: Boolean,
    onRedo: () -> Unit,
    onClearAll: () -> Unit,
    hasAudioRecording: Boolean = false,
    isAudioBarOpen: Boolean = false,
    onToggleAudioBar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showMoreMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (!isDocMode) {
                // Undo
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canUndo, onClick = onUndo)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (canUndo) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Redo
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canRedo, onClick = onRedo)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = if (canRedo) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Split Screen Toggle / Close (moved to right side as requested)
            Surface(
                shape = CircleShape,
                color = if (isSplitMode) Color(0xFFFEE2E2) else Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = if (isSplitMode) onCloseSplit else onToggleSplitMode)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isSplitMode) Icons.Filled.Close else Icons.Filled.VerticalSplit,
                        contentDescription = if (isSplitMode) "Tutup Split Screen" else "Split Screen",
                        tint = if (isSplitMode) Color(0xFFDC2626) else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Mimo AI
            Surface(
                shape = CircleShape,
                color = if (isAiAssistantOpen) Color.White else Color(0xFFDDD6FE).copy(alpha = 0.92f),
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleAiAssistant)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Mimo - AI Learning Companion",
                        tint = Color(0xFF7C3AED),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Share / Export PDF
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isExporting, onClick = onExportPdf)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Bagikan / Export PDF",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // More Menu (...)
            Box {
                Surface(
                    shape = CircleShape,
                    color = if (showMoreMenu) Color.White.copy(alpha = 0.22f) else Color.Transparent,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable { showMoreMenu = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Menu Lainnya",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Info & Tautkan Silabus") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                tint = AccentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMoreMenu = false
                            onEditNoteInfo()
                        }
                    )
                    if (leftCanvasType == NoteCanvasType.INFINITE_SCRATCHPAD) {
                        DropdownMenuItem(
                            text = { Text("Kertas: ${leftPaperStyle.displayName}") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.GridOn,
                                    contentDescription = null,
                                    tint = LernspaceDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                val allStyles = PaperStyle.values()
                                val next = allStyles[(allStyles.indexOf(leftPaperStyle) + 1) % allStyles.size]
                                onLeftChangePaperStyle(next)
                                showMoreMenu = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(if (isAudioBarOpen) "Tutup Audio Kuliah" else "Audio Kuliah / Rekam Suara") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (hasAudioRecording) Icons.Filled.Headphones else Icons.Filled.Mic,
                                contentDescription = null,
                                tint = if (isAudioBarOpen) AccentRed else AccentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMoreMenu = false
                            onToggleAudioBar()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("⚡ Buat Cheat Sheet AI") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFF8B5CF6),
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMoreMenu = false
                            onTriggerCheatSheet()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Grafik Matematika (GeoNix)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.ShowChart,
                                contentDescription = null,
                                tint = LernspaceDark,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMoreMenu = false
                            onOpenGraph()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isDarkPaper) "Mode Kertas Terang" else "Mode Kertas Gelap") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isDarkPaper) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = null,
                                tint = if (isDarkPaper) Color(0xFFF59E0B) else LernspaceDark,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            showMoreMenu = false
                            onToggleDarkPaper()
                        }
                    )
                    if (!isDocMode) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Hapus Semua Coretan", color = Color(0xFFDC2626), fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = null,
                                    tint = Color(0xFFDC2626),
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                onClearAll()
                            }
                        )
                    }
                }
            }
        }
    }
}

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

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Nebo-Style Collapsible Page Sidebar & Live Thumbnails (Pure 2D Hairline Engine)
// ─────────────────────────────────────────────────────────────────────────────

/**
 * High-performance in-memory cache for page thumbnail bitmaps.
 * Keeps rendered miniature pages in memory so drawers scroll at full 60/120 FPS.
 */
private object NeboThumbnailCache {
    private val cache = android.util.LruCache<String, ImageBitmap>(32)

    private fun buildKey(
        noteId: String,
        pageIndex: Int,
        strokeCount: Int,
        isDarkPaper: Boolean,
        paperStyle: PaperStyle,
        canvasType: NoteCanvasType,
        pdfUri: String?
    ): String = "$noteId#$pageIndex#$strokeCount#$isDarkPaper#${paperStyle.name}#${canvasType.name}#$pdfUri"

    fun get(
        noteId: String,
        pageIndex: Int,
        strokeCount: Int,
        isDarkPaper: Boolean,
        paperStyle: PaperStyle,
        canvasType: NoteCanvasType,
        pdfUri: String?
    ): ImageBitmap? = cache.get(buildKey(noteId, pageIndex, strokeCount, isDarkPaper, paperStyle, canvasType, pdfUri))

    fun put(
        noteId: String,
        pageIndex: Int,
        strokeCount: Int,
        isDarkPaper: Boolean,
        paperStyle: PaperStyle,
        canvasType: NoteCanvasType,
        pdfUri: String?,
        bitmap: ImageBitmap
    ) {
        cache.put(buildKey(noteId, pageIndex, strokeCount, isDarkPaper, paperStyle, canvasType, pdfUri), bitmap)
    }

    fun clear() {
        cache.evictAll()
    }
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
 * Renders a crisp, proportional miniature bitmap of a note page in 2-3ms.
 * Uses pure Android 2D Canvas + Path (zero C++ JNI overhead, thread-safe, no crash).
 */
private fun renderPageThumbnailBitmap(
    context: android.content.Context,
    noteId: String,
    pageIndex: Int,
    pageData: NotePageData?,
    canvasType: NoteCanvasType,
    paperStyle: PaperStyle,
    isDarkPaper: Boolean,
    pdfUri: String?,
    targetWidth: Int = 164,
    targetHeight: Int = 232,
    transparentBackground: Boolean = false
): ImageBitmap {
    val strokeCount = pageData?.strokes?.size ?: 0
    val cacheKeyExtra = if (transparentBackground) "__COVER_TRANSPARENT__" else pdfUri
    val cached = NeboThumbnailCache.get(
        noteId, pageIndex, strokeCount, isDarkPaper, paperStyle, canvasType, cacheKeyExtra
    )
    if (cached != null) return cached

    val bitmap = android.graphics.Bitmap.createBitmap(targetWidth, targetHeight, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)

    val scale = targetWidth.toFloat() / CanvasConstants.PAGE_WIDTH
    if (!transparentBackground) {
        val isWarm = paperStyle == PaperStyle.WARM_CREAM
        val bgColor = when {
            isDarkPaper && isWarm -> android.graphics.Color.rgb(28, 25, 20)
            isDarkPaper -> android.graphics.Color.rgb(15, 23, 42)
            isWarm -> android.graphics.Color.rgb(253, 248, 236)
            else -> android.graphics.Color.WHITE
        }
        canvas.drawColor(bgColor)
    }

    // 1. PDF Page Background
    if (transparentBackground) {
        // Leave background transparent so NotebookCoverCanvas renders underneath
    } else if (canvasType == NoteCanvasType.PDF_DOCUMENT && !pdfUri.isNullOrBlank()) {
        try {
            val pdfBmp = PdfNoteHelper.renderPdfPage(context, Uri.parse(pdfUri), pageIndex, targetWidth = targetWidth)
            if (pdfBmp != null) {
                val destRect = android.graphics.Rect(0, 0, targetWidth, targetHeight)
                canvas.drawBitmap(pdfBmp, null, destRect, null)
            }
        } catch (_: Exception) {}
    } else {
        // 2. Paper Template Guidelines
        val linePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDarkPaper) android.graphics.Color.argb(0x33, 0x47, 0x55, 0x69) else android.graphics.Color.argb(0xFF, 0xE2, 0xE8, 0xF0)
            strokeWidth = 0.8f
        }
        val marginPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDarkPaper) android.graphics.Color.argb(0x66, 0xF8, 0x71, 0x71) else android.graphics.Color.argb(0x80, 0xFC, 0xA5, 0xA5)
            strokeWidth = 1f
        }

        when (paperStyle) {
            PaperStyle.RULED -> {
                val marginX = CanvasConstants.RULED_MARGIN_X * scale
                canvas.drawLine(marginX, 0f, marginX, targetHeight.toFloat(), marginPaint)
                val spacing = CanvasConstants.RULED_LINE_SPACING * scale
                var y = CanvasConstants.RULED_FIRST_LINE_Y * scale
                while (y < targetHeight - 2f) {
                    canvas.drawLine(0f, y, targetWidth.toFloat(), y, linePaint)
                    y += spacing
                }
            }
            PaperStyle.GRID -> {
                val gridSpacing = CanvasConstants.GRID_SPACING * scale
                var x = 0f
                while (x < targetWidth) {
                    canvas.drawLine(x, 0f, x, targetHeight.toFloat(), linePaint)
                    x += gridSpacing
                }
                var y = 0f
                while (y < targetHeight) {
                    canvas.drawLine(0f, y, targetWidth.toFloat(), y, linePaint)
                    y += gridSpacing
                }
            }
            PaperStyle.DOTTED -> {
                val dotPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = linePaint.color
                    style = android.graphics.Paint.Style.FILL
                }
                val dotSpacing = CanvasConstants.DOT_SPACING * scale
                var x = dotSpacing
                while (x < targetWidth) {
                    var y = dotSpacing
                    while (y < targetHeight) {
                        canvas.drawCircle(x, y, 0.6f, dotPaint)
                        y += dotSpacing
                    }
                    x += dotSpacing
                }
            }
            PaperStyle.CORNELL -> {
                val headerY = 140f * scale
                val summaryY = (CanvasConstants.PAGE_HEIGHT - 240f) * scale
                val cueX = targetWidth * 0.28f
                canvas.drawLine(0f, headerY, targetWidth.toFloat(), headerY, marginPaint)
                canvas.drawLine(0f, summaryY, targetWidth.toFloat(), summaryY, marginPaint)
                canvas.drawLine(cueX, headerY, cueX, summaryY, marginPaint)
                val spacing = CanvasConstants.RULED_LINE_SPACING * scale
                var y = headerY + spacing
                while (y < summaryY - 2f) {
                    canvas.drawLine(cueX, y, targetWidth.toFloat(), y, linePaint)
                    y += spacing
                }
            }
            PaperStyle.WARM_CREAM -> {
                val spacing = CanvasConstants.RULED_LINE_SPACING * scale
                var y = CanvasConstants.RULED_FIRST_LINE_Y * scale
                while (y < targetHeight - 2f) {
                    canvas.drawLine(0f, y, targetWidth.toFloat(), y, linePaint)
                    y += spacing
                }
            }
            PaperStyle.BLANK -> {}
        }
    }

    // 3. Hairline Vector Strokes: Perfectly scaled, crystal clear, non-bloated
    val strokes = pageData?.strokes
    if (!strokes.isNullOrEmpty()) {
        val reusableInput = StrokeInput()
        val path = android.graphics.Path()

        val penPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
            strokeWidth = 0.9f // Sharp, clean hairline
        }

        val highPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE
            strokeCap = android.graphics.Paint.Cap.ROUND
            strokeJoin = android.graphics.Paint.Join.ROUND
            strokeWidth = 2.2f // Subtle highlighter stroke
        }

        // Pass 1: Highlighters under ink
        for (stroke in strokes) {
            if (stroke.brush.family == StockBrushes.highlighter()) {
                val count = stroke.inputs.size
                if (count > 0) {
                    path.reset()
                    stroke.inputs.populate(0, reusableInput)
                    path.moveTo(reusableInput.x * scale, reusableInput.y * scale)
                    for (i in 1 until count) {
                        stroke.inputs.populate(i, reusableInput)
                        path.lineTo(reusableInput.x * scale, reusableInput.y * scale)
                    }
                    val originalColor = stroke.brush.colorIntArgb
                    val alpha = (android.graphics.Color.alpha(originalColor) * 0.40f).toInt().coerceIn(30, 140)
                    highPaint.color = originalColor
                    highPaint.alpha = alpha
                    canvas.drawPath(path, highPaint)
                }
            }
        }

        // Pass 2: Regular ink pens on top
        for (stroke in strokes) {
            if (stroke.brush.family != StockBrushes.highlighter()) {
                val count = stroke.inputs.size
                if (count > 0) {
                    path.reset()
                    stroke.inputs.populate(0, reusableInput)
                    path.moveTo(reusableInput.x * scale, reusableInput.y * scale)
                    for (i in 1 until count) {
                        stroke.inputs.populate(i, reusableInput)
                        path.lineTo(reusableInput.x * scale, reusableInput.y * scale)
                    }
                    val color = stroke.brush.colorIntArgb
                    val finalColor = if (isDarkPaper && isDarkInkColor(color)) {
                        android.graphics.Color.rgb(248, 250, 252) // off-white
                    } else {
                        color
                    }
                    penPaint.color = finalColor
                    canvas.drawPath(path, penPaint)
                }
            }
        }
    }

    val imageBitmap = bitmap.asImageBitmap()
    NeboThumbnailCache.put(
        noteId, pageIndex, strokeCount, isDarkPaper, paperStyle, canvasType, pdfUri, imageBitmap
    )
    return imageBitmap
}

@Composable
private fun NeboPageThumbnailCard(
    noteId: String,
    pageIndex: Int,
    pageData: NotePageData?,
    isCurrent: Boolean,
    canvasType: NoteCanvasType,
    paperStyle: PaperStyle,
    isDarkPaper: Boolean,
    pdfUri: String?,
    noteTitle: String = "",
    noteSubject: String = "",
    coverStyle: String = "NONE",
    coverColorArgb: Long? = null,
    onSelect: () -> Unit,
    onToggleBookmark: (() -> Unit)? = null,
    onEditLabel: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showOptionsMenu by remember { mutableStateOf(false) }
    val isBookmarked = pageData?.isBookmarked == true
    val pageLabel = pageData?.label.orEmpty()

    val resolvedCoverStyle = remember(coverStyle) { CoverStyle.fromString(coverStyle) }
    val isCoverPage = pageIndex == 0 && canvasType == NoteCanvasType.PAGED_NOTE && resolvedCoverStyle != CoverStyle.NONE
    val strokeCount = pageData?.strokes?.size ?: 0
    val thumbnailBitmap = remember(
        noteId, pageIndex, strokeCount, isDarkPaper, paperStyle, canvasType, pdfUri, isCoverPage
    ) {
        renderPageThumbnailBitmap(
            context = context,
            noteId = noteId,
            pageIndex = pageIndex,
            pageData = pageData,
            canvasType = canvasType,
            paperStyle = paperStyle,
            isDarkPaper = isDarkPaper,
            pdfUri = pdfUri,
            transparentBackground = isCoverPage
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // Thumbnail Sheet Container (Proportional Mini A4 Paper)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isDarkPaper) Color(0xFF0F172A) else Color.White,
            border = BorderStroke(
                width = if (isCurrent) 2.dp else 1.dp,
                color = if (isCurrent) AccentBlue else Color(0xFFE2E8F0)
            ),
            shadowElevation = if (isCurrent) 4.dp else 1.dp,
            modifier = Modifier
                .width(82.dp)
                .height(116.dp)
                .clickable(onClick = onSelect)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (isCoverPage) {
                    val coverAccent = remember(coverColorArgb) {
                        CoverPalette.resolveColor(coverColorArgb, AccentBlue)
                    }
                    val customCoverBmp by produceState<ImageBitmap?>(initialValue = null, noteId, coverStyle) {
                        value = if (resolvedCoverStyle == CoverStyle.CUSTOM_IMAGE) {
                            withContext(Dispatchers.IO) {
                                val f = NoteStorageManager.getCoverFile(context, noteId)
                                if (f.exists()) {
                                    NoteThumbnailCache.getOrLoad(
                                        cacheKey = "sidebar_cover_${noteId}_${f.lastModified()}",
                                        file = f,
                                        maxDim = 360
                                    )
                                } else null
                            }
                        } else null
                    }
                    NotebookCoverCanvas(
                        coverStyle = resolvedCoverStyle,
                        accentColor = coverAccent,
                        title = noteTitle,
                        subjectName = noteSubject,
                        customImageBitmap = customCoverBmp,
                        showCoverTypography = false,
                        isEditorCanvas = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Image(
                    bitmap = thumbnailBitmap,
                    contentDescription = if (isCoverPage) "Cover" else "Halaman ${pageIndex + 1}",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
                if (isBookmarked) {
                    Surface(
                        shape = RoundedCornerShape(bottomStart = 6.dp),
                        color = AccentBlue,
                        shadowElevation = 2.dp,
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_bookmark),
                            contentDescription = "Bookmarked",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(horizontal = 4.dp, vertical = 3.dp)
                                .size(11.dp)
                        )
                    }
                }
            }
        }

        // Bottom Page Indicator & Action Menu
        Row(
            modifier = Modifier
                .width(82.dp)
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val hasCoverNote = canvasType == NoteCanvasType.PAGED_NOTE && resolvedCoverStyle != CoverStyle.NONE
            Text(
                text = when {
                    isCoverPage -> "Cover"
                    hasCoverNote -> "$pageIndex"
                    else -> "${pageIndex + 1}"
                },
                fontSize = 11.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                color = if (isCurrent) AccentBlue else LernspaceDark
            )

            if (onToggleBookmark != null || onEditLabel != null || onDuplicate != null || onDelete != null) {
                Box {
                    IconButton(
                        onClick = { showOptionsMenu = true },
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Opsi Halaman",
                            tint = LernspaceTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showOptionsMenu,
                        onDismissRequest = { showOptionsMenu = false }
                    ) {
                        if (onToggleBookmark != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isBookmarked) "Hapus Bookmark" else "Bookmark",
                                        fontSize = 12.sp,
                                        color = if (isBookmarked) AccentBlue else LernspaceDark
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_fn_bookmark),
                                        contentDescription = null,
                                        tint = if (isBookmarked) AccentBlue else LernspaceDark,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                onClick = {
                                    showOptionsMenu = false
                                    onToggleBookmark()
                                }
                            )
                        }
                        if (onEditLabel != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (pageLabel.isNotBlank()) "Edit Label" else "Beri Label",
                                        fontSize = 12.sp
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Label,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                onClick = {
                                    showOptionsMenu = false
                                    onEditLabel()
                                }
                            )
                        }
                        if (onDuplicate != null) {
                            DropdownMenuItem(
                                text = { Text("Duplikasi", fontSize = 12.sp) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                onClick = {
                                    showOptionsMenu = false
                                    onDuplicate()
                                }
                            )
                        }
                        if (onDelete != null) {
                            DropdownMenuItem(
                                text = { Text("Hapus Halaman", fontSize = 12.sp, color = Color(0xFFEF4444)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = null,
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                onClick = {
                                    showOptionsMenu = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }
        }
        if (pageLabel.isNotBlank()) {
            Text(
                text = pageLabel,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (isCurrent) AccentBlue else LernspaceTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .width(82.dp)
                    .padding(top = 1.dp)
            )
        }
    }
}

@Composable
private fun NeboPageSidebar(
    isOpen: Boolean,
    noteId: String,
    currentPageIndex: Int,
    totalPages: Int,
    pages: List<NotePageData>,
    bookmarkVersion: Int = 0,
    currentStrokes: List<Stroke>,
    canvasType: NoteCanvasType,
    paperStyle: PaperStyle,
    isDarkPaper: Boolean,
    pdfUri: String?,
    noteTitle: String = "",
    noteSubject: String = "",
    coverStyle: String = "NONE",
    coverColorArgb: Long? = null,
    canAddPage: Boolean,
    canDeletePage: Boolean,
    onClose: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onToggleBookmark: ((Int) -> Unit)? = null,
    onSetPageLabel: ((Int, String) -> Unit)? = null,
    onAddPage: () -> Unit,
    onDuplicatePage: ((Int) -> Unit)?,
    onDeletePage: ((Int) -> Unit)?,
    modifier: Modifier = Modifier
) {
    // 0 = Semua, 1 = Bookmark, 2 = Outline
    var activeSidebarTab by remember(noteId) { mutableIntStateOf(0) }
    var editingLabelPageIndex by remember { mutableStateOf<Int?>(null) }
    var labelDraft by remember { mutableStateOf("") }

    val bookmarkedCount = remember(bookmarkVersion, pages.size, totalPages) {
        (0 until totalPages).count { pages.getOrNull(it)?.isBookmarked == true }
    }
    val labeledPageIndices = remember(bookmarkVersion, pages.size, totalPages) {
        (0 until totalPages).filter { pages.getOrNull(it)?.label?.isNotBlank() == true }
    }
    val visiblePageIndices = remember(bookmarkVersion, pages.size, totalPages, activeSidebarTab) {
        when (activeSidebarTab) {
            1 -> (0 until totalPages).filter { pages.getOrNull(it)?.isBookmarked == true }
            else -> (0 until totalPages).toList()
        }
    }

    val targetLabelIdx = editingLabelPageIndex
    if (targetLabelIdx != null && onSetPageLabel != null) {
        AlertDialog(
            onDismissRequest = { editingLabelPageIndex = null },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Label Halaman ${targetLabelIdx + 1}",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = LernspaceDark
                )
            },
            text = {
                OutlinedTextField(
                    value = labelDraft,
                    onValueChange = { labelDraft = it },
                    placeholder = { Text("Mis. Bab 1, Rumus Penting...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetPageLabel(targetLabelIdx, labelDraft)
                        editingLabelPageIndex = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                ) {
                    Text("Simpan", color = Color.White)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (labelDraft.isNotBlank()) {
                        TextButton(onClick = {
                            onSetPageLabel(targetLabelIdx, "")
                            editingLabelPageIndex = null
                        }) {
                            Text("Hapus", color = Color(0xFFEF4444))
                        }
                    }
                    TextButton(onClick = { editingLabelPageIndex = null }) {
                        Text("Batal")
                    }
                }
            }
        )
    }
    AnimatedVisibility(
        visible = isOpen,
        enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
        exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.98f),
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier
                .width(114.dp)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header (Tutup & Tambah)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup Sidebar",
                            tint = LernspaceDark,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Text(
                        text = "$totalPages Hal",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceTextSecondary
                    )

                    if (canAddPage) {
                        IconButton(
                            onClick = onAddPage,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Tambah Halaman",
                                tint = AccentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(28.dp))
                    }
                }

                HorizontalDivider(
                    color = LernspaceBorder.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )

                // Segmented Filter: Semua | Bookmark | Outline
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(LernspaceSurfaceLow)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (activeSidebarTab == 0) Color.White else Color.Transparent,
                        shadowElevation = if (activeSidebarTab == 0) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clickable { activeSidebarTab = 0 }
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Semua",
                                fontSize = 9.5.sp,
                                fontWeight = if (activeSidebarTab == 0) FontWeight.Bold else FontWeight.Medium,
                                color = if (activeSidebarTab == 0) LernspaceDark else LernspaceTextSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (activeSidebarTab == 1) Color.White else Color.Transparent,
                        shadowElevation = if (activeSidebarTab == 1) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clickable { activeSidebarTab = 1 }
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_fn_bookmark),
                                    contentDescription = "Filter Bookmark",
                                    tint = if (activeSidebarTab == 1 || bookmarkedCount > 0) AccentBlue else LernspaceTextSecondary,
                                    modifier = Modifier.size(11.dp)
                                )
                                if (bookmarkedCount > 0) {
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "$bookmarkedCount",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (activeSidebarTab == 1) AccentBlue else LernspaceTextSecondary
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (activeSidebarTab == 2) Color.White else Color.Transparent,
                        shadowElevation = if (activeSidebarTab == 2) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clickable { activeSidebarTab = 2 }
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                                    contentDescription = "Outline Halaman",
                                    tint = if (activeSidebarTab == 2 || labeledPageIndices.isNotEmpty()) AccentBlue else LernspaceTextSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                if (labeledPageIndices.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "${labeledPageIndices.size}",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (activeSidebarTab == 2) AccentBlue else LernspaceTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Scrollable Content: Outline List, Empty State, or Mini A4 Thumbnails
                if (activeSidebarTab == 2) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (onSetPageLabel != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AccentBlue.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        labelDraft = pages.getOrNull(currentPageIndex)?.label.orEmpty()
                                        editingLabelPageIndex = currentPageIndex
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Filled.Label, null, tint = AccentBlue, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Label Hal ${currentPageIndex + 1}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AccentBlue,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        if (labeledPageIndices.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Belum ada outline.\nKetuk tombol di atas atau ⋮ pada halaman untuk memberi label.",
                                    fontSize = 10.sp,
                                    color = LernspaceTextSecondary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    lineHeight = 14.sp
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                items(labeledPageIndices, key = { it }) { idx ->
                                    val isCurrent = idx == currentPageIndex
                                    val label = pages.getOrNull(idx)?.label.orEmpty()
                                    val isBm = pages.getOrNull(idx)?.isBookmarked == true
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isCurrent) AccentBlue.copy(alpha = 0.12f) else LernspaceSurfaceLow,
                                        border = BorderStroke(1.dp, if (isCurrent) AccentBlue else LernspaceBorder.copy(alpha = 0.7f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectPage(idx) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (canvasType == NoteCanvasType.PAGED_NOTE && CoverStyle.fromString(coverStyle) != CoverStyle.NONE) {
                                                        if (idx == 0) "Cover" else "Hal $idx"
                                                    } else {
                                                        "Hal ${idx + 1}"
                                                    },
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isCurrent) AccentBlue else LernspaceTextSecondary
                                                )
                                                if (isBm) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.ic_fn_bookmark),
                                                        contentDescription = null,
                                                        tint = AccentBlue,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = label,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LernspaceDark,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (activeSidebarTab == 1 && visiblePageIndices.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_fn_bookmark),
                                contentDescription = null,
                                tint = LernspaceTextSecondary.copy(alpha = 0.5f),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Belum ada bookmark",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceTextSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(visiblePageIndices, key = { it }) { idx ->
                            val isBookmarked = remember(bookmarkVersion, pages.size, idx) {
                                pages.getOrNull(idx)?.isBookmarked == true
                            }
                            val existingLabel = remember(bookmarkVersion, pages.size, idx) {
                                pages.getOrNull(idx)?.label.orEmpty()
                            }
                            val pageData = if (idx == currentPageIndex) {
                                NotePageData(
                                    pageIndex = idx,
                                    strokes = ArrayList(currentStrokes),
                                    isBookmarked = isBookmarked,
                                    label = existingLabel
                                )
                            } else if (idx < pages.size) {
                                pages[idx]
                            } else null

                            NeboPageThumbnailCard(
                                noteId = noteId,
                                pageIndex = idx,
                                pageData = pageData,
                                isCurrent = idx == currentPageIndex,
                                canvasType = canvasType,
                                paperStyle = paperStyle,
                                isDarkPaper = isDarkPaper,
                                pdfUri = pdfUri,
                                noteTitle = noteTitle,
                                noteSubject = noteSubject,
                                coverStyle = coverStyle,
                                coverColorArgb = coverColorArgb,
                                onSelect = { onSelectPage(idx) },
                                onToggleBookmark = if (onToggleBookmark != null) {
                                    { onToggleBookmark(idx) }
                                } else null,
                                onEditLabel = if (onSetPageLabel != null) {
                                    {
                                        labelDraft = existingLabel
                                        editingLabelPageIndex = idx
                                    }
                                } else null,
                                onDuplicate = if (canAddPage && onDuplicatePage != null) {
                                    { onDuplicatePage(idx) }
                                } else null,
                                onDelete = if (canDeletePage && onDeletePage != null) {
                                    { onDeletePage(idx) }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Modern Vertical Page Navigator Capsule (Right Side of Screen)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun PageNavigatorBar(
    currentPage: Int,
    totalPages: Int,
    hasCover: Boolean = false,
    pages: List<NotePageData> = emptyList(),
    bookmarkVersion: Int = 0,
    isCurrentPageBookmarked: Boolean = false,
    onToggleBookmark: () -> Unit = {},
    canAddPage: Boolean,
    canDeletePage: Boolean,
    isSidebarOpen: Boolean = false,
    onToggleSidebar: () -> Unit = {},
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onDeletePage: () -> Unit,
    onJumpToPage: (pageIndex: Int) -> Unit = {},
    onDuplicatePage: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showJumpDialog by remember { mutableStateOf(false) }

    if (showJumpDialog) {
        JumpToPageDialog(
            currentPage = currentPage,
            totalPages = totalPages,
            pages = pages,
            bookmarkVersion = bookmarkVersion,
            canDeletePage = canDeletePage,
            onDeletePage = onDeletePage,
            onDismiss = { showJumpDialog = false },
            onJump = { targetPage ->
                onJumpToPage(targetPage)
                showJumpDialog = false
            }
        )
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.95f),
        shadowElevation = 8.dp,
        border = BorderStroke(1.2.dp, LernspaceBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Previous Page Button (Arrow Up)
            Surface(
                shape = CircleShape,
                color = if (currentPage > 1) LernspaceSurfaceLow else Color.Transparent,
                modifier = Modifier
                    .size(34.dp)
                    .clickable(enabled = currentPage > 1, onClick = onPrevPage)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowUp,
                        contentDescription = "Halaman Sebelumnya",
                        tint = if (currentPage > 1) LernspaceDark else Color(0xFFCBD5E1),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Clickable Vertical Page Indicator Badge
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = LernspaceSurfaceLow,
                border = BorderStroke(1.dp, LernspaceBorder.copy(alpha = 0.6f)),
                modifier = Modifier
                    .padding(vertical = 2.dp)
                    .clickable { showJumpDialog = true }
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val displayCurrent = when {
                        hasCover && currentPage == 1 -> "Cover"
                        hasCover -> "${currentPage - 1}"
                        else -> "$currentPage"
                    }
                    val displayTotal = if (hasCover) "${(totalPages - 1).coerceAtLeast(1)}" else "$totalPages"
                    Text(
                        text = displayCurrent,
                        fontSize = if (hasCover && currentPage == 1) 9.5.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (hasCover && currentPage == 1) AccentBlue else LernspaceDark
                    )
                    HorizontalDivider(
                        modifier = Modifier.width(16.dp).padding(vertical = 2.dp),
                        color = LernspaceBorder.copy(alpha = 0.8f)
                    )
                    Text(
                        text = displayTotal,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = LernspaceTextSecondary
                    )
                }
            }

            // Next Page Button (Arrow Down)
            Surface(
                shape = CircleShape,
                color = if (currentPage < totalPages) LernspaceSurfaceLow else Color.Transparent,
                modifier = Modifier
                    .size(34.dp)
                    .clickable(enabled = currentPage < totalPages, onClick = onNextPage)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Halaman Berikutnya",
                        tint = if (currentPage < totalPages) LernspaceDark else Color(0xFFCBD5E1),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier
                    .width(20.dp)
                    .padding(vertical = 2.dp),
                color = LernspaceBorder.copy(alpha = 0.7f)
            )

            // 1-Tap Bookmark Toggle Button
            Surface(
                shape = CircleShape,
                color = if (isCurrentPageBookmarked) AccentBlue.copy(alpha = 0.14f) else LernspaceSurfaceLow,
                modifier = Modifier
                    .size(34.dp)
                    .clickable(onClick = onToggleBookmark)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fn_bookmark),
                        contentDescription = if (isCurrentPageBookmarked) "Hapus Bookmark" else "Bookmark Halaman",
                        tint = if (isCurrentPageBookmarked) AccentBlue else LernspaceTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Jump To Page (Lompat ke Halaman Cepat)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun JumpToPageDialog(
    currentPage: Int,
    totalPages: Int,
    pages: List<NotePageData> = emptyList(),
    bookmarkVersion: Int = 0,
    canDeletePage: Boolean = false,
    onDeletePage: () -> Unit = {},
    onDismiss: () -> Unit,
    onJump: (targetPage: Int) -> Unit
) {
    var pageInput by remember { mutableStateOf(currentPage.toString()) }
    var sliderValue by remember { mutableFloatStateOf(currentPage.toFloat()) }
    val bookmarkedPages = remember(bookmarkVersion, pages.size, totalPages) {
        (0 until totalPages).filter { pages.getOrNull(it)?.isBookmarked == true }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier
                .width(380.dp)
                .wrapContentHeight()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AccentBlue.copy(alpha = 0.12f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.ImportContacts,
                                    contentDescription = null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Lompat ke Halaman",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark
                            )
                            Text(
                                text = "Halaman saat ini: $currentPage dari $totalPages",
                                fontSize = 11.sp,
                                color = LernspaceTextSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Close, null, modifier = Modifier.size(18.dp), tint = LernspaceTextSecondary)
                    }
                }

                // Number Input and Slider Jump
                    OutlinedTextField(
                        value = pageInput,
                        onValueChange = { input ->
                            val filtered = input.filter { it.isDigit() }
                            pageInput = filtered
                            val parsed = filtered.toIntOrNull()
                            if (parsed != null && parsed in 1..totalPages) {
                                sliderValue = parsed.toFloat()
                            }
                        },
                        label = { Text("Nomor Halaman") },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            color = LernspaceDark
                        ),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                            imeAction = androidx.compose.ui.text.input.ImeAction.Done
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onDone = {
                                val p = pageInput.toIntOrNull()
                                if (p != null && p in 1..totalPages) {
                                    onJump(p)
                                }
                            }
                        ),
                        modifier = Modifier.width(160.dp),
                        shape = RoundedCornerShape(10.dp)
                    )

                    // Slider if totalPages > 3
                    if (totalPages > 3) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Slider(
                                value = sliderValue,
                                onValueChange = {
                                    sliderValue = it
                                    pageInput = kotlin.math.round(it).toInt().toString()
                                },
                                valueRange = 1f..totalPages.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = AccentBlue,
                                    activeTrackColor = AccentBlue,
                                    inactiveTrackColor = LernspaceBorder
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Hal 1", fontSize = 10.sp, color = LernspaceTextSecondary)
                                Text("Hal $totalPages", fontSize = 10.sp, color = LernspaceTextSecondary)
                            }
                        }
                    }

                    // Bookmarked Pages Quick Jump
                    if (bookmarkedPages.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Halaman di-Bookmark (${bookmarkedPages.size})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AccentBlue
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                bookmarkedPages.forEach { idx ->
                                    val pageNum = idx + 1
                                    val isCurrent = pageNum == currentPage
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isCurrent) AccentBlue else AccentBlue.copy(alpha = 0.1f),
                                        border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.35f)),
                                        modifier = Modifier.clickable { onJump(pageNum) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_fn_bookmark),
                                                contentDescription = null,
                                                tint = if (isCurrent) Color.White else AccentBlue,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Hal $pageNum",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isCurrent) Color.White else AccentBlue
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Quick Target Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    pageInput = "1"
                                    sliderValue = 1f
                                }
                        ) {
                            Text(
                                text = "Awal (1)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceDark,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }

                        if (totalPages > 4) {
                            val mid = totalPages / 2
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = LernspaceSurfaceLow,
                                border = BorderStroke(1.dp, LernspaceBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        pageInput = mid.toString()
                                        sliderValue = mid.toFloat()
                                    }
                            ) {
                                Text(
                                    text = "Tengah ($mid)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceDark,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    pageInput = totalPages.toString()
                                    sliderValue = totalPages.toFloat()
                                }
                        ) {
                            Text(
                                text = "Akhir ($totalPages)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceDark,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    }

                    // Delete Page Action (safely tucked inside dialog)
                    if (canDeletePage) {
                        HorizontalDivider(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            color = LernspaceBorder.copy(alpha = 0.6f)
                        )
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onDeletePage()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                            border = BorderStroke(1.dp, Color(0xFFFECACA)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFFDC2626))
                            Spacer(Modifier.width(6.dp))
                            Text("Hapus Halaman Ini", color = Color(0xFFDC2626), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) { Text("Batal") }
                        Spacer(modifier = Modifier.width(8.dp))
                        val targetP = pageInput.toIntOrNull()
                        val isValid = targetP != null && targetP in 1..totalPages
                        Button(
                            onClick = {
                                if (isValid) {
                                    onJump(targetP!!)
                                }
                            },
                            enabled = isValid,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = Color.White)
                        ) {
                            Text("Lompat", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Export PDF Success (Share & Save to Downloads)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun ExportPdfSuccessDialog(
    file: File,
    totalPages: Int,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onSaveToDownloads: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.width(420.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Icon Badge
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFDCFCE7),
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF16A34A),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Dokumen PDF Berhasil Dibuat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        text = "${file.name} • $totalPages Halaman",
                        style = MaterialTheme.typography.bodySmall,
                        color = LernspaceTextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    val fileSizeKb = file.length() / 1024f
                    val sizeFormatted = if (fileSizeKb >= 1024f) {
                        String.format(java.util.Locale.getDefault(), "%.2f MB", fileSizeKb / 1024f)
                    } else {
                        String.format(java.util.Locale.getDefault(), "%.0f KB", fileSizeKb)
                    }
                    Text(
                        text = "Ukuran File: $sizeFormatted (Vektor & Gambar HD)",
                        fontSize = 11.sp,
                        color = Color(0xFF0284C7),
                        fontWeight = FontWeight.Medium
                    )
                }

                HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.6f))

                // Action Buttons
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Share button
                    Button(
                        onClick = onShare,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LernspaceDark,
                            contentColor = Color.White
                        )
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Bagikan Dokumen (Share)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    // 2. Save to Downloads button
                    OutlinedButton(
                        onClick = onSaveToDownloads,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, AccentBlue),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = AccentBlue
                        )
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Simpan ke Folder Downloads", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    // 3. Close button
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Tutup", color = LernspaceTextSecondary, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}


// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Zoom Percentage Indicator (Bottom-Start)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun ZoomIndicator(
    scaleProvider: () -> Float,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val percent by remember(scaleProvider) {
        derivedStateOf { (scaleProvider() * 100).roundToInt() }
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.92f),
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, LernspaceBorder),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onReset)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ZoomIn,
                contentDescription = "Zoom",
                tint = LernspaceDark,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "$percent%",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Pick an existing note or create scratchpad for Split Screen
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun SplitNotePickerDialog(
    currentNoteId: String,
    availableNotes: List<NoteUiModel>,
    onSelectNote: (NoteUiModel) -> Unit,
    onCreateScratchpad: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredNotes = remember(searchQuery, availableNotes, currentNoteId) {
        availableNotes.filter { note ->
            note.id != currentNoteId && (
                searchQuery.isEmpty() ||
                note.title.contains(searchQuery, ignoreCase = true) ||
                note.subject.contains(searchQuery, ignoreCase = true)
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerticalSplit,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Buka Catatan Samping",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = LernspaceDark
                    )
                }
                Text(
                    text = "Pilih catatan lain untuk dipelajari berdampingan (Split Screen)",
                    fontSize = 12.sp,
                    color = Color(0xFF64748B)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Search field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari catatan atau mata kuliah...", fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentBlue,
                        unfocusedBorderColor = Color(0xFFE2E8F0)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick action: New Scratchpad
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onCreateScratchpad)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = AccentBlue,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Buka Scratchpad Kosong Baru",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = AccentBlue
                            )
                            Text(
                                text = "Coret-coret rumus bebas atau konsep cepat",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFFE2E8F0))

                // Notes list
                if (filteredNotes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (searchQuery.isNotEmpty()) "Tidak ada catatan yang cocok dengan \"$searchQuery\""
                            else "Belum ada catatan lain. Buat scratchpad baru di atas!",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredNotes, key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectNote(item) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFE2E8F0),
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = when (item.canvasType) {
                                                    NoteCanvasType.DOC_DOCUMENT -> Icons.Filled.Article
                                                    NoteCanvasType.PDF_DOCUMENT -> Icons.Filled.PictureAsPdf
                                                    NoteCanvasType.INFINITE_SCRATCHPAD -> Icons.Filled.Draw
                                                    NoteCanvasType.PAGED_NOTE -> Icons.Filled.Description
                                                },
                                                contentDescription = null,
                                                tint = LernspaceDark,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LernspaceDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.subject} · ${when (item.canvasType) {
                                                NoteCanvasType.DOC_DOCUMENT -> "Dokumen .doc"
                                                NoteCanvasType.PDF_DOCUMENT -> "PDF"
                                                NoteCanvasType.INFINITE_SCRATCHPAD -> "Scratchpad"
                                                NoteCanvasType.PAGED_NOTE -> item.paperStyle.displayName
                                            }}",
                                            fontSize = 11.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = Color(0xFF64748B), fontWeight = FontWeight.SemiBold)
            }
        },
        shape = RoundedCornerShape(20.dp),
        containerColor = Color.White
    )
}

private data class FloatingSearchMatchItem(
    val pageIndex: Int,
    val segment: SearchableTextSegment,
    val snippet: String,
    val sourceLabel: String
)

@Composable
private fun FloatingNoteSearchBar(
    activeState: NotePaneState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var searchText by remember(activeState.note.id) { mutableStateOf("") }
    var handwritingByPageId by remember(activeState.note.id) {
        mutableStateOf<Map<String, PageSearchIndex>>(emptyMap())
    }
    var ocrProgress by remember(activeState.note.id) { mutableStateOf<Pair<Int, Int>?>(null) }
    var isResultsExpanded by remember { mutableStateOf(true) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var activeGlobalMatchIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        delay(80)
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    val pagesSearchSignature = HandwrittenNoteRecognizer.computePagesSignature(
        pages = activeState.note.pages,
        activePageIndex = activeState.currentPageIndex,
        activeStrokes = activeState.strokes
    )

    LaunchedEffect(activeState.note.id, pagesSearchSignature) {
        activeState.saveActivePageData(immediate = true)
        val pagesSnapshot = activeState.note.pages.toList()
        val recognizedMap = HandwrittenNoteRecognizer.recognizePagesForSearch(
            noteId = activeState.note.id,
            pages = pagesSnapshot,
            context = context,
            priorityPageIndex = activeState.currentPageIndex,
            onPageReady = { pageId, pageIndexData, done, total ->
                handwritingByPageId = handwritingByPageId + (pageId to pageIndexData)
                ocrProgress = if (total > 0 && done < total) done to total else null
            }
        )
        handwritingByPageId = recognizedMap
        ocrProgress = null
    }

    val queryTrimmed = searchText.trim()

    // Flat list of every individual match across all pages (used for ▲ / ▼ stepping & canvas boxes)
    val allMatches = remember(
        queryTrimmed,
        activeState.note.pages.size,
        activeState.textBoxes.size,
        handwritingByPageId
    ) {
        if (queryTrimmed.isBlank()) {
            emptyList()
        } else {
            buildList {
                activeState.note.pages.forEachIndexed { idx, page ->
                    val hwIdx = handwritingByPageId[page.id]
                    if (hwIdx != null) {
                        val boxes = HandwrittenNoteRecognizer.findMatchingWorldBoxes(hwIdx, queryTrimmed)
                        val hwFull = hwIdx.fullText
                        boxes.forEach { box ->
                            val hitPos = hwFull.indexOf(queryTrimmed, ignoreCase = true)
                            val excerpt = if (hitPos >= 0) {
                                val start = (hitPos - 18).coerceAtLeast(0)
                                val end = (hitPos + queryTrimmed.length + 36).coerceAtMost(hwFull.length)
                                val prefix = if (start > 0) "…" else ""
                                val suffix = if (end < hwFull.length) "…" else ""
                                (prefix + hwFull.substring(start, end) + suffix).replace('\n', ' ')
                            } else {
                                box.text
                            }
                            add(
                                FloatingSearchMatchItem(
                                    pageIndex = idx,
                                    segment = box,
                                    snippet = excerpt,
                                    sourceLabel = "Tulisan Tangan"
                                )
                            )
                        }
                    }
                    page.textBoxes.forEach { tb ->
                        if (tb.text.contains(queryTrimmed, ignoreCase = true)) {
                            add(
                                FloatingSearchMatchItem(
                                    pageIndex = idx,
                                    segment = SearchableTextSegment(
                                        text = tb.text,
                                        minX = tb.x,
                                        minY = tb.y,
                                        maxX = tb.x + tb.width,
                                        maxY = tb.y + 48f
                                    ),
                                    snippet = tb.text.take(70).replace('\n', ' '),
                                    sourceLabel = "Kotak Teks"
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // Page-level rows for the compact dropdown list
    val pageRows = remember(
        queryTrimmed,
        activeState.note.pages.size,
        activeState.textBoxes.size,
        handwritingByPageId,
        allMatches
    ) {
        if (queryTrimmed.isBlank()) {
            activeState.note.pages.mapIndexed { idx, page ->
                val hwPreview = handwritingByPageId[page.id]?.fullText?.replace('\n', ' ')?.trim().orEmpty()
                val summary = if (hwPreview.isNotBlank()) {
                    hwPreview.take(64)
                } else {
                    "${page.textBoxes.size} teks • ${page.strokes.size} coretan"
                }
                Triple(idx, "Halaman ${idx + 1}", summary to null as String?)
            }
        } else {
            val grouped = allMatches.groupBy { it.pageIndex }
            buildList {
                activeState.note.pages.forEachIndexed { idx, page ->
                    val pageHits = grouped[idx].orEmpty()
                    val pageNumMatch = "halaman ${idx + 1}".contains(queryTrimmed, ignoreCase = true) ||
                        (idx + 1).toString() == queryTrimmed
                    if (pageHits.isNotEmpty()) {
                        val firstHit = pageHits.first()
                        val badge = if (pageHits.size > 1) {
                            "${pageHits.size}x • ${firstHit.sourceLabel}"
                        } else {
                            firstHit.sourceLabel
                        }
                        add(Triple(idx, "Halaman ${idx + 1}", firstHit.snippet to badge))
                    } else if (pageNumMatch) {
                        add(
                            Triple(
                                idx,
                                "Halaman ${idx + 1}",
                                "${page.textBoxes.size} teks • ${page.strokes.size} coretan" to null
                            )
                        )
                    }
                }
            }
        }
    }

    fun jumpToGlobalMatch(targetIdx: Int) {
        if (allMatches.isEmpty()) return
        val wrapped = ((targetIdx % allMatches.size) + allMatches.size) % allMatches.size
        activeGlobalMatchIndex = wrapped
        val match = allMatches[wrapped]
        if (activeState.currentPageIndex != match.pageIndex) {
            activeState.goToPage(match.pageIndex)
        }
        val pageMatches = allMatches.filter { it.pageIndex == match.pageIndex }
        val localIdx = pageMatches.indexOf(match).coerceAtLeast(0)
        activeState.searchHighlightQuery = queryTrimmed
        activeState.searchHighlightPageIndex = match.pageIndex
        activeState.searchHighlightBoxes = pageMatches.map { it.segment }
        activeState.searchHighlightStrokeSig = HandwrittenNoteRecognizer.computeInkSignature(activeState.strokes)
        activeState.focusSearchHighlight(localIdx)
    }

    // Live auto-highlight & auto-focus as user types or OCR results stream in
    LaunchedEffect(queryTrimmed, allMatches) {
        if (queryTrimmed.isBlank()) {
            activeState.clearSearchHighlights()
            activeGlobalMatchIndex = 0
            return@LaunchedEffect
        }
        delay(120)
        if (allMatches.isNotEmpty()) {
            val preferredIdx = allMatches.indexOfFirst { it.pageIndex == activeState.currentPageIndex }
                .takeIf { it >= 0 } ?: 0
            jumpToGlobalMatch(preferredIdx)
        } else {
            activeState.clearSearchHighlights()
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.97f),
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, Color(0xFFD8E4F8)),
        modifier = modifier
            .offset { IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt()) }
            .widthIn(min = 310.dp, max = 380.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            // ── Top Compact Search Row (always visible, draggable) ──
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                dragOffset += dragAmount
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.DragIndicator,
                        contentDescription = "Geser kotak cari",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }

                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = AccentBlue,
                    modifier = Modifier.size(17.dp)
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchText.isEmpty()) {
                        Text(
                            text = "Cari tulisan tangan / hal...",
                            fontSize = 13.sp,
                            color = Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchText,
                        onValueChange = {
                            searchText = it
                            isResultsExpanded = true
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF0F172A)
                        ),
                        cursorBrush = SolidColor(AccentBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }

                if (searchText.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            searchText = ""
                            activeState.clearSearchHighlights()
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Backspace,
                            contentDescription = "Hapus teks",
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                if (queryTrimmed.isNotBlank()) {
                    Text(
                        text = if (allMatches.isNotEmpty()) "${activeGlobalMatchIndex + 1}/${allMatches.size}" else "0",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (allMatches.isNotEmpty()) AccentBlue else Color(0xFFEF4444),
                        modifier = Modifier.padding(horizontal = 3.dp)
                    )
                    IconButton(
                        onClick = { jumpToGlobalMatch(activeGlobalMatchIndex - 1) },
                        enabled = allMatches.isNotEmpty(),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowUp,
                            contentDescription = "Hasil sebelumnya",
                            tint = if (allMatches.isNotEmpty()) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { jumpToGlobalMatch(activeGlobalMatchIndex + 1) },
                        enabled = allMatches.isNotEmpty(),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Hasil berikutnya",
                            tint = if (allMatches.isNotEmpty()) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { isResultsExpanded = !isResultsExpanded },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = if (isResultsExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (isResultsExpanded) "Lipat daftar" else "Buka daftar",
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Tutup pencarian",
                        tint = Color(0xFF475569),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            // ── Compact Progress Line (only when uncached pages are scanning) ──
            ocrProgress?.let { (done, total) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 2.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.8.dp,
                        color = AccentBlue
                    )
                    Text(
                        text = "Memindai tulisan tangan ($done/$total halaman)...",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }

            // ── Compact Expandable Results List ──
            AnimatedVisibility(visible = isResultsExpanded) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    HorizontalDivider(color = Color(0xFFE2E8F0))
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 190.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(pageRows) { (pageIdx, title, subtitleAndBadge) ->
                            val (subtitle, sourceBadge) = subtitleAndBadge
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (pageIdx == activeState.currentPageIndex) AccentBlue.copy(alpha = 0.09f) else Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (queryTrimmed.isNotBlank()) {
                                            val firstMatchOnPage = allMatches.indexOfFirst { it.pageIndex == pageIdx }
                                            if (firstMatchOnPage >= 0) {
                                                jumpToGlobalMatch(firstMatchOnPage)
                                            } else {
                                                activeState.goToPage(pageIdx)
                                            }
                                        } else {
                                            activeState.clearSearchHighlights()
                                            activeState.goToPage(pageIdx)
                                        }
                                        isResultsExpanded = false
                                    }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = title,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF0F172A)
                                        )
                                        if (sourceBadge != null) {
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = AccentBlue.copy(alpha = 0.12f)
                                            ) {
                                                Text(
                                                    text = sourceBadge,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = AccentBlue,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = subtitle,
                                        fontSize = 11.sp,
                                        color = Color(0xFF64748B),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (pageRows.isEmpty()) {
                            item {
                                Text(
                                    text = if (ocrProgress != null) "Sedang mencari \"$queryTrimmed\"..." else "Tidak ada hasil untuk \"$queryTrimmed\"",
                                    fontSize = 12.sp,
                                    color = Color(0xFF94A3B8),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
