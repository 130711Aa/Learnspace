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
import com.lernspace.app.ui.workspace.redpen.RedPenSession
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
    initialNote: NoteUiModel,
    private val context: android.content.Context,
    private val coroutineScope: CoroutineScope
) {
    var note by mutableStateOf(initialNote)
    var noteTitle by mutableStateOf(initialNote.title)
    var paperStyle by mutableStateOf(initialNote.paperStyle)
    var paperColor by mutableStateOf(initialNote.paperColor)
    var paperLineSpacing by mutableFloatStateOf(initialNote.paperLineSpacing)
    var isDarkPaper by mutableStateOf(initialNote.isDarkPaper)
    var subject by mutableStateOf(initialNote.subject)
    var documentContent by mutableStateOf(initialNote.documentContent)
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
        paperStyle = updated.paperStyle
        paperColor = updated.paperColor
        paperLineSpacing = updated.paperLineSpacing
        isDarkPaper = updated.isDarkPaper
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

    fun updatePaperColor(newColor: PaperColor) {
        paperColor = newColor
        note.paperColor = newColor
        AcademicDatabaseManager.persistNote(note)
    }

    fun updatePaperLineSpacing(newSpacing: Float) {
        val clamped = newSpacing.coerceIn(32f, 120f)
        paperLineSpacing = clamped
        note.paperLineSpacing = clamped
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
        dirtyPageIndices.add(pageIndex)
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
        dirtyPageIndices.add(pageIndex)
        saveActivePageData(immediate = false)
    }

    val strokes = mutableStateListOf<Stroke>()
    val strokeAudioTimestamps = java.util.IdentityHashMap<Stroke, Long>()
    val strokeLineStyles = java.util.IdentityHashMap<Stroke, com.lernspace.app.ui.workspace.model.PenStrokeStyle>()
    val connectorBindings = mutableStateListOf<com.lernspace.app.ui.workspace.model.ConnectorBinding>()
    val autoMathGeneratedStrokes = java.util.IdentityHashMap<Stroke, Boolean>()
    val canvasStrokeRenderer = CanvasStrokeRenderer.create(true)

    val textBoxes = mutableStateListOf<TextBoxElement>()
    val imageElements = mutableStateListOf<ImageElement>()
    val interactiveModules = mutableStateListOf<InteractiveModuleElement>()
    val aiChatMessages = mutableStateListOf<com.lernspace.app.ui.workspace.ai.AiChatMessage>()

    data class CanvasHistorySnapshot(
        val strokes: List<Stroke>,
        val textBoxes: List<TextBoxElement>,
        val imageElements: List<ImageElement>,
        val interactiveModules: List<InteractiveModuleElement> = emptyList(),
        val connectorBindings: List<com.lernspace.app.ui.workspace.model.ConnectorBinding> = emptyList()
    )

    val undoStack = mutableStateListOf<CanvasHistorySnapshot>()
    val redoStack = mutableStateListOf<CanvasHistorySnapshot>()
    val canUndo by derivedStateOf { undoStack.isNotEmpty() }
    val canRedo by derivedStateOf { redoStack.isNotEmpty() }
    private var pendingTransactionSnapshot: CanvasHistorySnapshot? = null

    fun captureSnapshot(): CanvasHistorySnapshot = CanvasHistorySnapshot(
        strokes = strokes.toList(),
        textBoxes = textBoxes.map { it.copy(isSelected = false) },
        imageElements = imageElements.map { it.copy(isSelected = false) },
        interactiveModules = interactiveModules.map { it.copy(isSelected = false) },
        connectorBindings = connectorBindings.toList()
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
            before.interactiveModules != now.interactiveModules ||
            before.connectorBindings != now.connectorBindings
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
        connectorBindings.clear()
        connectorBindings.addAll(snapshot.connectorBindings)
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
            pageToLoad.strokeAudioTimestamps.forEach { (idx, ts) ->
                if (idx in strokes.indices) {
                    strokeAudioTimestamps[strokes[idx]] = ts
                }
            }
            textBoxes.addAll(pageToLoad.textBoxes)
            imageElements.addAll(pageToLoad.imageElements)
            interactiveModules.addAll(pageToLoad.interactiveModules)
            connectorBindings.addAll(pageToLoad.connectorBindings)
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

    // Socratic Red Pen ("Cek Langkah") State
    var redPenSession by mutableStateOf<RedPenSession?>(null)
    var isCheckingRedPen by mutableStateOf(false)
    var redPenError by mutableStateOf<String?>(null)

    fun clearRedPenSession() {
        val oldSnap = redPenSession?.snapshotBitmapForMimo
        redPenSession = null
        isCheckingRedPen = false
        redPenError = null
        if (oldSnap != null && !oldSnap.isRecycled) {
            oldSnap.recycle()
        }
    }

    // Lasso Selection State
    var lassoSelection by mutableStateOf<LassoSelectionState?>(null)
    val currentLassoLoop = mutableStateListOf<Offset>()

    // Shape Tool live preview
    var shapeDrawStart by mutableStateOf<Offset?>(null)
    var shapeDrawCurrent by mutableStateOf<Offset?>(null)

    companion object {
        private const val AUTO_SAVE_IDLE_DELAY_MS = 1_500L
        private const val AUTO_SAVE_MAX_WAIT_MS = 12_000L
    }

    private var hasPendingEdits = false
    private val dirtyPageIndices = mutableSetOf<Int>()
    private var forceSaveAllPages = false
    private var idleSaveJob: Job? = null
    private var firstDirtyAtMs: Long = 0L

    fun saveActivePageData(
        immediate: Boolean = false,
        skipThumbnail: Boolean = false,
        allPagesDirty: Boolean = false
    ) {
        if (isLoadingFromDisk) return
        dirtyPageIndices.add(currentPageIndex)
        if (allPagesDirty) {
            forceSaveAllPages = true
        }
        if (immediate) {
            idleSaveJob?.cancel()
            idleSaveJob = null
            hasPendingEdits = false
            firstDirtyAtMs = 0L
            commitActivePageDataNow(immediatePersist = true, skipThumbnail = skipThumbnail)
            return
        }

        hasPendingEdits = true
        val now = System.currentTimeMillis()
        if (firstDirtyAtMs == 0L) {
            firstDirtyAtMs = now
        }
        if (now - firstDirtyAtMs >= AUTO_SAVE_MAX_WAIT_MS) {
            idleSaveJob?.cancel()
            idleSaveJob = null
            hasPendingEdits = false
            firstDirtyAtMs = 0L
            commitActivePageDataNow(immediatePersist = true, skipThumbnail = false)
        } else {
            idleSaveJob?.cancel()
            idleSaveJob = coroutineScope.launch {
                delay(AUTO_SAVE_IDLE_DELAY_MS)
                if (hasPendingEdits) {
                    hasPendingEdits = false
                    firstDirtyAtMs = 0L
                    commitActivePageDataNow(immediatePersist = true, skipThumbnail = false)
                }
            }
        }
    }

    fun flushPendingEdits(skipThumbnail: Boolean = false) {
        if (isLoadingFromDisk) return
        if (!hasPendingEdits && dirtyPageIndices.isEmpty() && !forceSaveAllPages) return
        saveActivePageData(immediate = true, skipThumbnail = skipThumbnail)
    }

    private fun commitActivePageDataNow(
        immediatePersist: Boolean,
        skipThumbnail: Boolean = false
    ) {
        if (isLoadingFromDisk) return
        if (searchHighlightPageIndex == currentPageIndex && searchHighlightBoxes.isNotEmpty()) {
            val currentSig = HandwrittenNoteRecognizer.computeInkSignature(strokes)
            if (currentSig != searchHighlightStrokeSig) {
                clearSearchHighlights()
            }
        }
        val activeRedPen = redPenSession
        if (activeRedPen != null && activeRedPen.pageIndex == currentPageIndex && !activeRedPen.hasUncheckedEdits) {
            val currentSig = HandwrittenNoteRecognizer.computeInkSignature(strokes)
            if (currentSig != activeRedPen.initialInkSignature) {
                redPenSession = activeRedPen.copy(hasUncheckedEdits = true)
            }
        }
        while (note.pages.size <= currentPageIndex) {
            note.pages.add(NotePageData(pageIndex = note.pages.size))
        }
        val target = note.pages[currentPageIndex]
        target.strokes.clear()
        target.strokes.addAll(strokes)
        target.strokeAudioTimestamps.clear()
        strokes.forEachIndexed { idx, stroke ->
            strokeAudioTimestamps[stroke]?.let { target.strokeAudioTimestamps[idx] = it }
        }
        target.textBoxes.clear()
        target.textBoxes.addAll(textBoxes)
        target.imageElements.clear()
        target.imageElements.addAll(imageElements)
        target.interactiveModules.clear()
        target.interactiveModules.addAll(interactiveModules)
        target.connectorBindings.clear()
        target.connectorBindings.addAll(connectorBindings)
        note.isDarkPaper = isDarkPaper
        note.paperStyle = paperStyle
        note.lastOpenedPageIndex = currentPageIndex
        val dirtyToPersist: Set<Int>? = if (forceSaveAllPages) {
            null
        } else {
            dirtyPageIndices.toSet().ifEmpty { setOf(currentPageIndex) }
        }
        dirtyPageIndices.clear()
        forceSaveAllPages = false
        AcademicDatabaseManager.persistNote(
            note = note,
            immediate = immediatePersist,
            dirtyPageIndices = dirtyToPersist,
            generateThumbnail = !skipThumbnail
        )
    }

    fun loadActivePageData(index: Int) {
        strokes.clear()
        strokeAudioTimestamps.clear()
        undoStack.clear()
        redoStack.clear()
        pendingTransactionSnapshot = null
        textBoxes.clear()
        imageElements.clear()
        interactiveModules.clear()
        connectorBindings.clear()
        lassoSelection = null
        currentLassoLoop.clear()
        shapeDrawStart = null
        shapeDrawCurrent = null
        redPenError = null

        while (note.pages.size <= index) {
            note.pages.add(NotePageData(pageIndex = note.pages.size))
        }
        val source = note.pages[index]
        strokes.addAll(source.strokes)
        source.strokeAudioTimestamps.forEach { (idx, ts) ->
            if (idx in strokes.indices) {
                strokeAudioTimestamps[strokes[idx]] = ts
            }
        }
        textBoxes.addAll(source.textBoxes)
        imageElements.addAll(source.imageElements)
        interactiveModules.addAll(source.interactiveModules)
        connectorBindings.addAll(source.connectorBindings)
    }

    suspend fun loadFromDiskAsync() {
        if (aiChatMessages.isEmpty()) {
            val savedChat = com.lernspace.app.ui.workspace.ai.MimoChatStorage.load(context, note.id)
            if (savedChat.isNotEmpty() && aiChatMessages.isEmpty()) {
                aiChatMessages.addAll(savedChat)
            }
        }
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
                note.paperLineSpacing = diskContent.paperLineSpacing
                paperLineSpacing = diskContent.paperLineSpacing
                diskContent.paperColor?.let { raw ->
                    runCatching { PaperColor.valueOf(raw) }.getOrNull()?.let {
                        note.paperColor = it
                        paperColor = it
                    }
                }
                diskContent.paperSize?.let {
                    note.paperSize = com.lernspace.app.ui.workspace.model.PaperSize.fromString(it)
                }
                diskContent.paperOrientation?.let {
                    note.paperOrientation = com.lernspace.app.ui.workspace.model.PaperOrientation.fromString(it)
                }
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
        return if (canvasType == NoteCanvasType.PDF_DOCUMENT) pdfPageWorldHeight else note.resolvedPageHeight
    }

    private fun activePageWidth(): Float {
        return if (canvasType == NoteCanvasType.PDF_DOCUMENT) pdfPageWorldWidth else note.resolvedPageWidth
    }

    fun switchPageSeamless(targetIndex: Int) {
        if (targetIndex == currentPageIndex || targetIndex !in 0 until totalPages) return
        val stride = (activePageHeight() + CanvasConstants.PAGE_GAP) * scale
        val delta = targetIndex - currentPageIndex
        saveActivePageData(immediate = true)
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

        // Generous GoodNotes-style margins so users can freely pan top/bottom/edges out from under toolbars
        val topMargin = (viewportHeight * 0.42f).coerceAtLeast(260f)
        val bottomMargin = (viewportHeight * 0.35f).coerceAtLeast(220f)
        val minPanY = viewportHeight - bottomMargin - sheetH
        val targetPanY = if (minPanY <= topMargin) {
            panY.coerceIn(minPanY, topMargin)
        } else {
            (viewportHeight - sheetH) * 0.5f
        }

        val minVisibleX = minOf(sheetW * 0.45f, 180f)
        val minPanX = minVisibleX - sheetW
        val maxPanX = viewportWidth - minVisibleX
        val targetPanX = if (minPanX <= maxPanX) {
            panX.coerceIn(minPanX, maxPanX)
        } else {
            (viewportWidth - sheetW) * 0.5f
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
        saveActivePageData(immediate = true, allPagesDirty = true)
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
            saveActivePageData(immediate = true, allPagesDirty = true)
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
            saveActivePageData(immediate = true, allPagesDirty = true)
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
        strokeAudioTimestamps.clear()
        textBoxes.clear()
        imageElements.clear()
        interactiveModules.clear()
        connectorBindings.clear()
        lassoSelection = null
        clearRedPenSession()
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

                val originalTs = strokeAudioTimestamps[stroke]
                when (splitParts.size) {
                    0 -> strokes.removeAt(idx)
                    1 -> {
                        if (originalTs != null) strokeAudioTimestamps[splitParts[0]] = originalTs
                        strokes[idx] = splitParts[0]
                    }
                    else -> {
                        if (originalTs != null) {
                            splitParts.forEach { strokeAudioTimestamps[it] = originalTs }
                        }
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
        val safeScale = scale.coerceAtLeast(0.1f)
        val pad = maxOf(10f, 16f / safeScale)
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
            val removeStrokeSet = java.util.Collections.newSetFromMap(
                java.util.IdentityHashMap<Stroke, Boolean>(strokesToRemove.size)
            ).apply { addAll(strokesToRemove) }
            val remainingStrokes = strokes.filter { it !in removeStrokeSet }
            strokes.clear()
            strokes.addAll(remainingStrokes)
            for (s in strokesToRemove) {
                strokeAudioTimestamps.remove(s)
                strokeLineStyles.remove(s)
            }
            connectorBindings.removeAll { it.connectorStroke in removeStrokeSet }
            lassoSelection?.let { sel ->
                if (sel.selectedStrokes.any { it in removeStrokeSet }) {
                    val keptStrokes = sel.selectedStrokes.filterTo(mutableListOf()) { it !in removeStrokeSet }
                    lassoSelection = if (keptStrokes.isEmpty() && sel.selectedTextBoxes.isEmpty() && sel.selectedImages.isEmpty()) {
                        null
                    } else {
                        sel.copy(selectedStrokes = keptStrokes)
                    }
                }
            }
        }
        if (textBoxesToRemove.isNotEmpty()) {
            val removeBoxIds = textBoxesToRemove.mapTo(HashSet(textBoxesToRemove.size)) { it.id }
            val remainingBoxes = textBoxes.filter { it.id !in removeBoxIds }
            textBoxes.clear()
            textBoxes.addAll(remainingBoxes)
            connectorBindings.removeAll {
                it.startAnchor?.targetTextBoxId in removeBoxIds || it.endAnchor?.targetTextBoxId in removeBoxIds
            }
            lassoSelection?.let { sel ->
                if (sel.selectedTextBoxes.any { it.id in removeBoxIds }) {
                    val keptBoxes = sel.selectedTextBoxes.filterTo(mutableListOf()) { it.id !in removeBoxIds }
                    lassoSelection = if (sel.selectedStrokes.isEmpty() && keptBoxes.isEmpty() && sel.selectedImages.isEmpty()) {
                        null
                    } else {
                        sel.copy(selectedTextBoxes = keptBoxes)
                    }
                }
            }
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
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, state) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE ||
                event == androidx.lifecycle.Lifecycle.Event.ON_STOP
            ) {
                state.flushPendingEdits(skipThumbnail = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    DisposableEffect(note.id) {
        onDispose {
            state.flushPendingEdits(skipThumbnail = false)
            val snapshot = state.aiChatMessages.toList()
            if (snapshot.isNotEmpty()) {
                CoroutineScope(Dispatchers.IO).launch {
                    com.lernspace.app.ui.workspace.ai.MimoChatStorage.save(context, note.id, snapshot)
                }
            }
        }
    }
    return state
}

