package com.lernspace.app.ui.workspace

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.core.content.ContextCompat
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
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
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
import com.lernspace.app.ui.workspace.components.InlineAudioPlayerStrip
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
import com.lernspace.app.ui.handbook.FloatingHandbookWindow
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
// Dynamic Floating Window Z-Index Ordering (Last touched = Topmost)
// ─────────────────────────────────────────────────────────────────────────────
private enum class NoteFloatingWindowId {
    AUDIO_BAR,
    GRAPH,
    HANDBOOK,
    AI_PANEL,
    MIMO_SIM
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
    val density = LocalDensity.current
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
    var showSecondBrainPanel by remember { mutableStateOf(false) }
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
        mutableStateOf(false)
    }
    val currentAudioController by rememberUpdatedState(audioController)

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val ctrl = currentAudioController
            val started = if (ctrl.hasExistingRecording) {
                ctrl.startNewRecording()
            } else {
                ctrl.startRecording()
            }
            if (!started) {
                Toast.makeText(context, "Gagal memulai perekaman audio", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Izin mikrofon diperlukan untuk merekam suara", Toast.LENGTH_SHORT).show()
        }
    }

    fun stopActiveAudioSession() {
        if (audioController.recordingState.isRecording) {
            audioController.stopRecording()
        }
        audioController.stopPlayback()
    }

    fun startAudioRecordingWithPermission() {
        val hasMicPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMicPermission) {
            val started = if (audioController.hasExistingRecording) {
                audioController.startNewRecording()
            } else {
                audioController.startRecording()
            }
            if (!started) {
                Toast.makeText(context, "Gagal memulai perekaman audio", Toast.LENGTH_SHORT).show()
            }
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun handleMicToggle() {
        when {
            audioController.recordingState.isRecording -> {
                audioController.stopRecording()
                showAudioBar = true
            }
            audioController.hasExistingRecording -> {
                showAudioBar = !showAudioBar
            }
            else -> {
                startAudioRecordingWithPermission()
            }
        }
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

    val penTipSharpness = AppSettingsManager.penTipSharpness
    val penPressureSensitivity = AppSettingsManager.penPressureSensitivity
    val penTipFlatness = AppSettingsManager.penTipFlatness
    val penStabilization = AppSettingsManager.penStabilization

    // Brush calculation reacting immediately to independent tool presets
    val currentBrush = remember(
        activeTool,
        penColor,
        penThickness,
        penBrushType,
        penTipSharpness,
        penPressureSensitivity,
        penTipFlatness,
        penStabilization,
        highlighterColor,
        highlighterThickness,
        adaptiveBrushEpsilon
    ) {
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
                val family = com.lernspace.app.ui.components.createDynamicPenBrushFamily(
                    brushType = penBrushType,
                    tipSharpness = penTipSharpness,
                    pressureSensitivity = penPressureSensitivity,
                    tipFlatness = penTipFlatness,
                    stabilization = penStabilization
                )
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
        stopActiveAudioSession()
        primaryState.saveActivePageData(immediate = true)
        secondaryState?.saveActivePageData(immediate = true)
        AppSettingsManager.ensureSafeActiveTool()
        onBack()
    }

    fun handleCloseSplit() {
        stopActiveAudioSession()
        secondaryState?.saveActivePageData(immediate = false, skipThumbnail = true)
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
    var showBrowserPanel by remember { mutableStateOf(false) }
    var hasOpenedBrowser by remember { mutableStateOf(false) }
    var pendingBrowserPrompt by remember { mutableStateOf<String?>(null) }
    var aiSplitRatio by remember { mutableFloatStateOf(0.40f) }
    var isDraggingAiSplit by remember { mutableStateOf(false) }
    var isAiPanelExpanded by remember { mutableStateOf(false) }
    var isAiPanelOnLeft by remember { mutableStateOf(false) }
    var showHandbookWindow by remember { mutableStateOf(false) }
    var pendingAiAction by remember { mutableStateOf<AiQuickAction?>(null) }
    var pendingMimoImagePrompt by remember { mutableStateOf<PendingMimoImagePrompt?>(null) }
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    var isPageSidebarOpen by remember { mutableStateOf(false) }
    var pageSidebarWidthDp by remember { mutableStateOf(168.dp) }
    var isDraggingPageSidebar by remember { mutableStateOf(false) }
    var isActiveToolBarOnRight by remember { mutableStateOf(false) }
    var isActiveToolBarOnBottom by remember { mutableStateOf(false) }
    var activeToolDockPosition by remember {
        mutableStateOf(com.lernspace.app.ui.workspace.components.ActiveToolDockPosition.TOP)
    }
    var editorRootWindowPos by remember { mutableStateOf(Offset.Zero) }
    var editorRootSize by remember { mutableStateOf(IntSize.Zero) }
    var draggedTabNote by remember { mutableStateOf<NoteUiModel?>(null) }
    var draggedTabWindowPos by remember { mutableStateOf(Offset.Zero) }
    var pendingSplitDropOnLeft by remember { mutableStateOf(false) }
    val tabDropSide: String? = remember(draggedTabNote, draggedTabWindowPos, editorRootWindowPos, editorRootSize, topBarHeightPx) {
        val dragged = draggedTabNote ?: return@remember null
        if (editorRootSize.width <= 0) return@remember null
        val relY = draggedTabWindowPos.y - editorRootWindowPos.y
        val thresholdY = if (topBarHeightPx > 0) topBarHeightPx * 0.75f else 64f
        if (relY <= thresholdY) return@remember null
        val relX = draggedTabWindowPos.x - editorRootWindowPos.x
        if (relX < editorRootSize.width * 0.5f) "LEFT" else "RIGHT"
    }
    var isReadOnlyMode by remember { mutableStateOf(false) }
    var zoomBoxToggleCount by remember { mutableIntStateOf(0) }
    var activeDocToolbar by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }

    // Dynamic Z-Index Stack for Floating Windows (last touched or opened = highest zIndex)
    var floatingZCounter by remember { mutableFloatStateOf(25f) }
    val floatingWindowZ = remember {
        mutableStateMapOf(
            NoteFloatingWindowId.AUDIO_BAR to 15f,
            NoteFloatingWindowId.GRAPH to 20f,
            NoteFloatingWindowId.HANDBOOK to 21f,
            NoteFloatingWindowId.AI_PANEL to 23f,
            NoteFloatingWindowId.MIMO_SIM to 24f
        )
    }
    fun bringFloatingWindowToFront(id: NoteFloatingWindowId) {
        val current = floatingWindowZ[id] ?: 0f
        if (current < floatingZCounter) {
            floatingZCounter += 1f
            floatingWindowZ[id] = floatingZCounter
        }
    }

    LaunchedEffect(showInteractiveGraphDialog) { if (showInteractiveGraphDialog) bringFloatingWindowToFront(NoteFloatingWindowId.GRAPH) }
    LaunchedEffect(showHandbookWindow) { if (showHandbookWindow) bringFloatingWindowToFront(NoteFloatingWindowId.HANDBOOK) }
    LaunchedEffect(showAiAssistantPanel, showBrowserPanel, showSecondBrainPanel) {
        if (showAiAssistantPanel || showBrowserPanel || showSecondBrainPanel) bringFloatingWindowToFront(NoteFloatingWindowId.AI_PANEL)
    }
    LaunchedEffect(MimoLabActiveSession.activeFloatingSimulation) {
        if (MimoLabActiveSession.activeFloatingSimulation != null) {
            bringFloatingWindowToFront(NoteFloatingWindowId.MIMO_SIM)
        }
    }

    BackHandler {
        if (showAiAssistantPanel) {
            showAiAssistantPanel = false
        } else if (showSecondBrainPanel) {
            showSecondBrainPanel = false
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
        activeState.saveActivePageData()
        showExportScopeDialog = true
    }

    fun executeShareOrSave(
        format: ShareNoteFormat,
        scope: SharePageScope,
        saveToDownloadsOnly: Boolean
    ) {
        if (format == ShareNoteFormat.PDF && activeState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
            showExportScopeDialog = false
            val docPdfHandler = activeState.onExportDocumentPdf
            if (docPdfHandler != null) {
                docPdfHandler()
            } else {
                android.widget.Toast.makeText(
                    context,
                    "Gunakan menu Alat (⋮) > Cetak / Simpan PDF di toolbar dokumen",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
            return
        }

        val bookmarkedIndices = (0 until activeState.totalPages).filter { activeState.isPageBookmarked(it) }
        val pageIndices: List<Int>? = when (scope) {
            SharePageScope.ALL -> null
            SharePageScope.CURRENT -> listOf(activeState.currentPageIndex)
            SharePageScope.BOOKMARKED -> bookmarkedIndices.ifEmpty { null }
        }

        activeState.saveActivePageData()
        isExporting = true
        coroutineScope.launch(Dispatchers.IO) {
            val (files, mimeType, chooserTitle) = when (format) {
                ShareNoteFormat.PDF -> {
                    val f = PdfNoteHelper.exportNoteToPdf(
                        context = context,
                        note = activeState.note,
                        strokeRenderer = activeState.canvasStrokeRenderer,
                        pageIndices = pageIndices
                    )
                    Triple(listOfNotNull(f), "application/pdf", "Share PDF Note")
                }
                ShareNoteFormat.LEARNSPACE -> {
                    val f = com.lernspace.app.data.local.LearnspaceNotePackage.exportNoteToPackage(
                        context = context,
                        note = activeState.note
                    )
                    Triple(
                        listOfNotNull(f),
                        com.lernspace.app.data.local.LearnspaceNotePackage.MIME_LEARNSPACE,
                        "Share Catatan .learnspace"
                    )
                }
                ShareNoteFormat.JPG -> {
                    val list = PdfNoteHelper.exportNoteToImages(
                        context = context,
                        note = activeState.note,
                        strokeRenderer = activeState.canvasStrokeRenderer,
                        pageIndices = pageIndices,
                        format = android.graphics.Bitmap.CompressFormat.JPEG
                    )
                    Triple(list, "image/jpeg", "Share Gambar JPG")
                }
                ShareNoteFormat.PNG -> {
                    val list = PdfNoteHelper.exportNoteToImages(
                        context = context,
                        note = activeState.note,
                        strokeRenderer = activeState.canvasStrokeRenderer,
                        pageIndices = pageIndices,
                        format = android.graphics.Bitmap.CompressFormat.PNG
                    )
                    Triple(list, "image/png", "Share Gambar PNG")
                }
            }

            if (saveToDownloadsOnly && files.isNotEmpty()) {
                val allSaved = files.all {
                    com.lernspace.app.data.local.LearnspaceNotePackage.saveFileToDownloads(context, it, mimeType)
                }
                withContext(Dispatchers.Main) {
                    isExporting = false
                    showExportScopeDialog = false
                    val msg = if (allSaved) {
                        "Disimpan ke folder Downloads: ${files.first().name}" +
                            if (files.size > 1) " (+${files.size - 1} file)" else ""
                    } else {
                        "Gagal menyimpan ke folder Downloads"
                    }
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                }
            } else {
                withContext(Dispatchers.Main) {
                    isExporting = false
                    if (files.isNotEmpty()) {
                        showExportScopeDialog = false
                        com.lernspace.app.data.local.LearnspaceNotePackage.shareFiles(
                            context = context,
                            files = files,
                            mimeType = mimeType,
                            chooserTitle = chooserTitle
                        )
                    } else {
                        android.widget.Toast.makeText(
                            context,
                            "Gagal mengekspor ${format.label}",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    if (showExportScopeDialog) {
        val bookmarkedCount = (0 until activeState.totalPages).count { activeState.isPageBookmarked(it) }
        ShareNoteDialog(
            noteTitle = activeState.note.title,
            totalPages = activeState.totalPages,
            currentPageNumber = activeState.currentPageIndex + 1,
            bookmarkedCount = bookmarkedCount,
            isDocMode = activeState.canvasType == NoteCanvasType.DOC_DOCUMENT,
            isExporting = isExporting,
            onDismiss = { showExportScopeDialog = false },
            onShare = { format, scope ->
                executeShareOrSave(format, scope, saveToDownloadsOnly = false)
            },
            onSaveToDownloads = { format, scope ->
                executeShareOrSave(format, scope, saveToDownloadsOnly = true)
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onGloballyPositioned { coords ->
                editorRootWindowPos = coords.positionInWindow()
                editorRootSize = coords.size
            }
    ) {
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
        val effectiveToolBarOnBottom = showFloatingToolOverlay && isActiveToolBarOnBottom
        val topBarBottomDp = if (topBarHeightPx > 0) with(density) { topBarHeightPx.toDp() } else 92.dp
        val aiPanelUiState = remember(activeState.note.id) { com.lernspace.app.ui.workspace.ai.NoteAiPanelUiState() }
        val isRightPaneOpen = showAiAssistantPanel || showBrowserPanel || showSecondBrainPanel
        val isAiDockedSplit = isRightPaneOpen && !isAiPanelExpanded && (secondaryNote == null || rightState == null)
        val animatedAiSplitRatio by animateFloatAsState(
            targetValue = if (isAiDockedSplit) aiSplitRatio.coerceIn(0.26f, 0.68f) else 0f,
            animationSpec = if (isDraggingAiSplit) androidx.compose.animation.core.snap() else tween(durationMillis = 260, easing = FastOutSlowInEasing),
            label = "aiSplitTransition"
        )
        val showAnimatedDockedSplit = isAiDockedSplit || (animatedAiSplitRatio > 0.005f && !isAiPanelExpanded && (secondaryNote == null || rightState == null))

        val insertContentToActiveNote: (String) -> Unit = { content ->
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
                android.widget.Toast.makeText(context, "Konten berhasil dimuat ke Dokumen", android.widget.Toast.LENGTH_SHORT).show()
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
                android.widget.Toast.makeText(context, "Konten berhasil ditempel ke catatan", android.widget.Toast.LENGTH_SHORT).show()
            }
        }

        val embedLinkToActiveNote: (url: String, title: String, snippet: String) -> Unit = { url, title, snippet ->
            if (activeState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
                val safeTitle = title.ifBlank { url }
                val md = buildString {
                    append("\n\n🌐 [$safeTitle]($url)\n")
                    if (snippet.isNotBlank()) append("> $snippet\n")
                }
                insertContentToActiveNote(md)
            } else {
                val screenCenterX = (-activeState.panX + 180f) / activeState.scale
                val screenCenterY = (-activeState.panY + 180f) / activeState.scale
                val isYt = com.lernspace.app.ui.workspace.components.extractYouTubeVideoId(url) != null
                activeState.deselectAll()
                activeState.pushUndoSnapshot()
                activeState.interactiveModules.add(
                    InteractiveModuleElement(
                        x = maxOf(40f, screenCenterX),
                        y = maxOf(80f, screenCenterY),
                        width = if (isYt) 800f else 660f,
                        height = if (isYt) 450f else 420f,
                        moduleType = InteractiveModuleType.EMBEDDED_LINK,
                        equation = url,
                        title = title,
                        subtitle = snippet,
                        isSelected = true
                    )
                )
                activeState.saveActivePageData(immediate = true)
                android.widget.Toast.makeText(
                    context,
                    if (isYt) "Video YouTube disematkan ke catatan" else "Link referensi disematkan ke catatan",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }

        val openUrlInStudyBrowser: (String) -> Unit = { url ->
            com.lernspace.app.ui.workspace.browser.StudyBrowserState.openUrl(url, openInNewTab = true)
            showAiAssistantPanel = false
            showSecondBrainPanel = false
            showBrowserPanel = true
            hasOpenedBrowser = true
        }

        val renderAiPanel: @Composable (Modifier) -> Unit = { panelModifier ->
            Box(modifier = panelModifier) {
                if (hasOpenedBrowser || showBrowserPanel) {
                    com.lernspace.app.ui.workspace.browser.StudyBrowserPanel(
                        isVisible = showBrowserPanel,
                        isExpanded = isAiPanelExpanded,
                        onToggleExpand = { isAiPanelExpanded = !isAiPanelExpanded },
                        isDockedLeft = isAiPanelOnLeft,
                        onToggleDockSide = { isAiPanelOnLeft = !isAiPanelOnLeft },
                        onClose = {
                            isAiPanelExpanded = false
                            showBrowserPanel = false
                        },
                        onSwitchToMimo = {
                            showBrowserPanel = false
                            showAiAssistantPanel = true
                        },
                        onAskMimoAboutPage = { title, url, pageText ->
                            showBrowserPanel = false
                            showAiAssistantPanel = true
                            pendingBrowserPrompt = buildString {
                                append("Bahas/rangkum halaman web yang sedang kubuka di Study Browser:\n")
                                append("Judul: $title\nURL: $url\n")
                                if (pageText.isNotBlank()) {
                                    append("\nCuplikan isi halaman:\n${pageText.take(3000)}")
                                }
                            }
                        },
                        onClipToNote = { title, url, snippet ->
                            embedLinkToActiveNote(url, title, snippet)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (showSecondBrainPanel) {
                    com.lernspace.app.ui.workspace.components.SecondBrainSidePanel(
                        currentNote = activeState.note,
                        isExpanded = isAiPanelExpanded,
                        onToggleExpand = { isAiPanelExpanded = !isAiPanelExpanded },
                        onClose = {
                            isAiPanelExpanded = false
                            showSecondBrainPanel = false
                        },
                        onOpenNote = { targetNote ->
                            primaryState.saveActivePageData(immediate = false)
                            secondaryState?.saveActivePageData(immediate = false)
                            if (openTabs.none { it.id == targetNote.id }) {
                                openTabs.add(targetNote)
                            }
                            activeTabNoteId = targetNote.id
                            activeNoteId = targetNote.id
                        },
                        onOpenNoteInSplit = { targetNote ->
                            isAiPanelExpanded = false
                            showSecondBrainPanel = false
                            primaryState.saveActivePageData(immediate = false)
                            tabSecondaryNotes[currentTabNote.id] = targetNote
                            tabSwapped[currentTabNote.id] = false
                            activeNoteId = targetNote.id
                        },
                        onSynthesizeClusterWithAi = {
                            if (secondaryNote != null) handleCloseSplit()
                            showBrowserPanel = false
                            showSecondBrainPanel = false
                            showAiAssistantPanel = true
                            pendingAiAction = AiQuickAction.SYNTHESIZE_CLUSTER
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (showAiAssistantPanel) {
                    val activeHasCoverPage = activeState.canvasType == NoteCanvasType.PAGED_NOTE &&
                        CoverStyle.fromString(activeState.note.coverStyle) != CoverStyle.NONE
                    AiAssistantSidePanel(
                        messages = activeState.aiChatMessages,
                        noteId = activeState.note.id,
                        noteTitle = activeState.noteTitle,
                        subject = activeState.subject,
                        currentPage = activeState.currentPageIndex + 1,
                        totalPages = activeState.totalPages,
                        hasCoverPage = activeHasCoverPage,
                        canvasTypeTitle = activeState.canvasType.title,
                        isExpanded = isAiPanelExpanded,
                        onToggleExpand = { isAiPanelExpanded = !isAiPanelExpanded },
                        isDockedLeft = isAiPanelOnLeft,
                        onToggleDockSide = { isAiPanelOnLeft = !isAiPanelOnLeft },
                        onClose = {
                            isAiPanelExpanded = false
                            showAiAssistantPanel = false
                        },
                        audioController = audioController,
                        onOpenAudioRecorder = {
                            if (audioController.hasExistingRecording) {
                                showAudioBar = true
                            } else {
                                startAudioRecordingWithPermission()
                            }
                        },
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
                        onCaptureAllPageSnapshots = {
                            withContext(Dispatchers.Default) {
                                PageCaptureHelper.captureAllPagesBitmaps(context, activeState, targetWidth = 560, maxPages = 6)
                            }
                        },
                        onExtractAllPagesText = {
                            if (activeState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
                                DocxDocumentCodec.exportToPlainText(activeState.documentContent).ifBlank { "Dokumen masih kosong." }
                            } else {
                                PageCaptureHelper.extractAllPagesText(activeState)
                            }
                        },
                        onInsertToNote = insertContentToActiveNote,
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
                onQuickActionHandled = { pendingAiAction = null },
                pendingImagePrompt = pendingMimoImagePrompt,
                onImagePromptHandled = { pendingMimoImagePrompt = null },
                pendingBrowserPrompt = pendingBrowserPrompt,
                onBrowserPromptHandled = { pendingBrowserPrompt = null },
                onOpenBrowser = { _ ->
                    showAiAssistantPanel = false
                    showBrowserPanel = true
                    hasOpenedBrowser = true
                },
                onSwitchToBrowser = {
                    showAiAssistantPanel = false
                    showBrowserPanel = true
                    hasOpenedBrowser = true
                },
                onEmbedLinkInNote = embedLinkToActiveNote,
                externalScope = coroutineScope,
                panelUiState = aiPanelUiState,
                modifier = Modifier.fillMaxSize()
            )
                }
            }
        }

        val renderEditorChrome: @Composable BoxScope.() -> Unit = {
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
                leftPaperColor = leftState.paperColor,
                leftPaperLineSpacing = leftState.paperLineSpacing,
                leftCurrentPage = leftState.currentPageIndex + 1,
                leftTotalPages = leftState.totalPages,
                onLeftChangePaperStyle = { leftState.updatePaperStyle(it) },
                onLeftChangePaperColor = { leftState.updatePaperColor(it) },
                onLeftChangePaperLineSpacing = { leftState.updatePaperLineSpacing(it) },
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
                    if (tool != NoteTool.TEXT && tool != NoteTool.STICKY_NOTE) {
                        activeState.deselectAll()
                    }
                },
                onAddStickyNote = {
                    AppSettingsManager.updateActiveTool(NoteTool.STICKY_NOTE)
                    activeState.deselectAll()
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
                canUndo = activeState.canUndo,
                onUndo = { activeState.undo() },
                canRedo = activeState.canRedo,
                onRedo = { activeState.redo() },
                onClearAll = { showClearCanvasDialog = true },
                onExportPdf = { handleExportPdf() },
                isExporting = isExporting,
                isDarkPaper = activeState.isDarkPaper,
                onToggleDarkPaper = { activeState.toggleDarkPaper() },
                isGraphOpen = showInteractiveGraphDialog,
                onOpenGraph = {
                    showInteractiveGraphDialog = true
                    interactiveGraphFunction = ""
                },
                isElementsOpen = showElementsLibrary,
                onOpenElementsLibrary = {
                    showElementsLibrary = true
                },
                isRulerVisible = rulerState.isVisible,
                onToggleRuler = {
                    rulerState = rulerState.copy(isVisible = !rulerState.isVisible)
                },
                isAiAssistantOpen = showAiAssistantPanel,
                isSecondBrainOpen = showSecondBrainPanel,
                onPartialScreenshot = {
                    com.lernspace.app.ui.components.PartialScreenshotState.startCapture(
                        context = context,
                        onDirectPaste = { croppedBmp ->
                            coroutineScope.launch(Dispatchers.IO) {
                                try {
                                    val imageId = UUID.randomUUID().toString()
                                    val baos = ByteArrayOutputStream()
                                    croppedBmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
                                    val persisted = NoteStorageManager.saveImageBytesToInternal(
                                        context,
                                        baos.toByteArray(),
                                        imageId
                                    ) ?: croppedBmp
                                    withContext(Dispatchers.Main) {
                                        activeState.deselectAll()
                                        activeState.pushUndoSnapshot()
                                        val aspect = persisted.height.toFloat() / persisted.width.coerceAtLeast(1).toFloat()
                                        val baseWidth = persisted.width.toFloat().coerceIn(220f, 560f)
                                        val baseHeight = (baseWidth * aspect).coerceIn(100f, 760f)
                                        val spawnX = ((-activeState.panX + 260f) / activeState.scale).coerceAtLeast(40f)
                                        val spawnY = ((-activeState.panY + 200f) / activeState.scale).coerceAtLeast(60f)
                                        activeState.imageElements.add(
                                            ImageElement(
                                                id = imageId,
                                                x = spawnX,
                                                y = spawnY,
                                                width = baseWidth,
                                                height = baseHeight,
                                                bitmap = persisted.asImageBitmap(),
                                                isSelected = true
                                            )
                                        )
                                        AppSettingsManager.updateActiveTool(NoteTool.IMAGE)
                                        activeState.saveActivePageData(immediate = true)
                                    }
                                } catch (_: Exception) {}
                            }
                        }
                    )
                },
                onOpenSecondBrain = {
                    if (showSecondBrainPanel) {
                        isAiPanelExpanded = false
                        showSecondBrainPanel = false
                    } else {
                        showAiAssistantPanel = false
                        showBrowserPanel = false
                        showSecondBrainPanel = true
                    }
                },
                onToggleAiAssistant = {
                    if (showAiAssistantPanel) {
                        showAiAssistantPanel = false
                    } else {
                        showBrowserPanel = false
                        showSecondBrainPanel = false
                        showAiAssistantPanel = true
                    }
                },
                isBrowserOpen = showBrowserPanel,
                onToggleBrowser = {
                    if (showBrowserPanel) {
                        showBrowserPanel = false
                    } else {
                        showAiAssistantPanel = false
                        showSecondBrainPanel = false
                        showBrowserPanel = true
                        hasOpenedBrowser = true
                    }
                },
                isHandbookOpen = showHandbookWindow,
                onToggleHandbook = {
                    showHandbookWindow = !showHandbookWindow
                },
                onTriggerCheatSheet = {
                    showAiAssistantPanel = true
                    pendingAiAction = AiQuickAction.CHEAT_SHEET
                },
                isDocMode = activeState.canvasType == NoteCanvasType.DOC_DOCUMENT,
                isAudioRecording = audioController.recordingState.isRecording,
                audioRecordingElapsedMs = audioController.recordingState.elapsedMs,
                hasAudioRecording = audioController.hasExistingRecording,
                isAudioBarOpen = showAudioBar,
                onToggleAudioBar = { handleMicToggle() },
                inlineAudioPlayerContent = {
                    key(activeState.note.id) {
                        InlineAudioPlayerStrip(
                            audioController = audioController,
                            onStartNewRecording = { startAudioRecordingWithPermission() },
                            onClose = {
                                audioController.pausePlayback()
                                showAudioBar = false
                            }
                        )
                    }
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
                openTabs = openTabs,
                activeTabNoteId = activeTabNoteId,
                tabSplitTitles = tabSecondaryNotes.mapValues { it.value.title },
                isSaving = isSavingCurrentTab,
                onSelectTab = { tabNote ->
                    stopActiveAudioSession()
                    primaryState.saveActivePageData(immediate = false)
                    secondaryState?.saveActivePageData(immediate = false)
                    activeTabNoteId = tabNote.id
                    activeNoteId = tabNote.id
                },
                onCloseTab = { tabNote ->
                    stopActiveAudioSession()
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
                onTabDragStart = { tabNote, windowPos ->
                    draggedTabNote = tabNote
                    draggedTabWindowPos = windowPos
                },
                onTabDrag = { delta ->
                    draggedTabWindowPos += delta
                },
                onTabDragEnd = {
                    val dragged = draggedTabNote
                    val dropSide = tabDropSide
                    if (dragged != null && dropSide != null) {
                        val dropLeft = dropSide == "LEFT"
                        stopActiveAudioSession()
                        primaryState.saveActivePageData(immediate = false)
                        secondaryState?.saveActivePageData(immediate = false)
                        if (dragged.id != currentTabNote.id) {
                            tabSecondaryNotes[currentTabNote.id] = dragged
                            tabSwapped[currentTabNote.id] = dropLeft
                            openTabs.removeAll { it.id == dragged.id }
                            activeNoteId = dragged.id
                        } else if (secondaryNote != null) {
                            tabSwapped[currentTabNote.id] = !dropLeft
                        } else if (openTabs.size >= 2) {
                            val other = openTabs.first { it.id != dragged.id }
                            tabSecondaryNotes[currentTabNote.id] = other
                            tabSwapped[currentTabNote.id] = !dropLeft
                            openTabs.removeAll { it.id == other.id }
                            activeNoteId = dragged.id
                        } else {
                            pendingSplitDropOnLeft = dropLeft
                            showSplitNoteDialog = true
                        }
                    }
                    draggedTabNote = null
                },
                onTabDragCancel = {
                    draggedTabNote = null
                },
                docToolbarContent = activeDocToolbar,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { topBarHeightPx = it.height }
                    .zIndex(10f)
            )

            // ── 2b. GOODNOTES FLOATING UNDO/REDO + DRAGGABLE ACTIVE TOOL MENU ──
            if (showFloatingToolOverlay) {
                GoodnotesFloatingToolOverlay(
                    activeTool = activeTool,
                    onSelectTool = { tool ->
                        AppSettingsManager.updateActiveTool(tool)
                        if (tool != NoteTool.TEXT && tool != NoteTool.STICKY_NOTE) {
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
                    autoSelectPenAfterErase = AppSettingsManager.autoSelectPenAfterErase,
                    onToggleAutoSelectPenAfterErase = { AppSettingsManager.updateAutoSelectPenAfterErase(it) },
                    lassoMode = AppSettingsManager.lassoMode,
                    onSelectLassoMode = { AppSettingsManager.updateLassoMode(it) },
                    canUndo = activeState.canUndo,
                    onUndo = { activeState.undo() },
                    canRedo = activeState.canRedo,
                    onRedo = { activeState.redo() },
                    isPageSidebarOpen = isPageSidebarOpen,
                    pageSidebarWidthDp = pageSidebarWidthDp,
                    onRightDockOccupiedChange = { isActiveToolBarOnRight = it },
                    onBottomDockOccupiedChange = { isActiveToolBarOnBottom = it },
                    onDockPositionChange = { activeToolDockPosition = it },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topBarBottomDp)
                        .zIndex(9f)
                )
            }
        }

        // ── 1. CANVASES: Unified Tree for Full Screen, AI Split Screen, and Dual-Note Split View ──
        val isDualSplit = secondaryNote != null && rightState != null
        val isAiDocked = !isDualSplit && showAnimatedDockedSplit

        val renderNotePane: @Composable (NotePaneState, Boolean, Dp) -> Unit = { paneState, isRightmostPane, extraPageNavEndDp ->
            key(paneState.note.id) {
                val isPaneActive = !isDualSplit || activeNoteId == paneState.note.id
                if (paneState.canvasType == NoteCanvasType.DOC_DOCUMENT) {
                    DocumentEditorViewport(
                        title = paneState.noteTitle,
                        onTitleChange = { newTitle ->
                            paneState.noteTitle = newTitle
                            paneState.note.title = newTitle
                            AcademicDatabaseManager.persistNote(paneState.note)
                        },
                        subject = paneState.subject,
                        content = paneState.documentContent,
                        onContentChange = { newContent ->
                            paneState.updateDocumentContent(newContent)
                        },
                        isDarkTheme = paneState.isDarkPaper,
                        isReadOnlyMode = isReadOnlyMode,
                        isActive = isPaneActive,
                        onRegisterToolbar = { activeDocToolbar = it },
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
                            activeNoteId = paneState.note.id
                            showInteractiveGraphDialog = true
                            interactiveGraphFunction = ""
                        },
                        onRegisterInsertImage = { handler ->
                            paneState.onInsertImageToDocument = handler
                        },
                        onRegisterExportPdf = { handler ->
                            paneState.onExportDocumentPdf = handler
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = topBarBottomDp)
                    )
                } else {
                    NotePaneViewport(
                        state = paneState,
                        isActive = isPaneActive,
                        activeTool = activeTool,
                        currentBrush = currentBrush,
                        selectedColor = activeColor,
                        selectedThickness = activeThickness,
                        selectedShapeType = selectedShapeType,
                        isPageSidebarOpen = isPageSidebarOpen,
                        onTogglePageSidebar = { isPageSidebarOpen = !isPageSidebarOpen },
                        pageSidebarWidthDp = pageSidebarWidthDp,
                        onPageSidebarWidthChange = { pageSidebarWidthDp = it },
                        onPageSidebarDraggingChange = { isDraggingPageSidebar = it },
                        isRightToolBarOccupied = if (isRightmostPane) effectiveToolBarOnRight else false,
                        extraPageNavEndPadding = if (isRightmostPane) extraPageNavEndDp else 0.dp,
                        zoomBoxToggleCount = zoomBoxToggleCount,
                        isReadOnlyMode = isReadOnlyMode,
                        onActivate = { activeNoteId = paneState.note.id },
                        onOpenGraph = { eq ->
                            interactiveGraphFunction = eq
                            showInteractiveGraphDialog = true
                        },
                        onOpen3DLab = { eq ->
                            math3DInitialEquation = eq
                            showMath3DDialog = true
                        },
                        onOpenInBrowser = openUrlInStudyBrowser,
                        rulerState = rulerState,
                        onUpdateRulerState = { rulerState = it },
                        onToggleRuler = { rulerState = rulerState.copy(isVisible = !rulerState.isVisible) },
                        audioRecordingElapsedMsProvider = {
                            if (isPaneActive) audioController.currentRecordingElapsedMs else -1L
                        },
                        isAudioSyncTapMode = isPaneActive && showAudioBar && audioController.hasExistingRecording && !audioController.recordingState.isRecording,
                        isAudioPlaybackHighlightActive = isPaneActive && showAudioBar && audioController.hasExistingRecording && !audioController.recordingState.isRecording && (audioController.playbackState.isPlaying || audioController.playbackState.currentPositionMs > 0),
                        audioPlaybackPositionMsProvider = { audioController.livePlaybackPosMs.toInt() },
                        onSeekAudioToTimestamp = { tsMs ->
                            audioController.seekAndPlay(tsMs.toInt())
                        },
                        onSendLassoToMimo = { req ->
                            activeNoteId = paneState.note.id
                            pendingMimoImagePrompt = req
                            showAiAssistantPanel = true
                            bringFloatingWindowToFront(NoteFloatingWindowId.AI_PANEL)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                    )
                }
            }
        }

        var containerWidthPx by remember { mutableFloatStateOf(1f) }
        val currentContainerWidthPx by rememberUpdatedState(containerWidthPx)
        val safeAiWeight = animatedAiSplitRatio.coerceIn(0.001f, 0.68f)
        val leftWeight = when {
            isDualSplit -> splitRatio
            isAiDocked -> (1f - safeAiWeight).coerceIn(0.32f, 0.999f)
            else -> 1f
        }

        if (isDualSplit && rightState != null) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onSizeChanged { containerWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            ) {
                Box(
                    modifier = Modifier
                        .weight(splitRatio)
                        .fillMaxHeight()
                        .clipToBounds()
                ) {
                    renderNotePane(leftState, false, 0.dp)
                }

                // MIDDLE DRAGGABLE DIVIDER (Double-tap to Swap notes!)
                SplitScreenDivider(
                    onDrag = { dragDeltaPx ->
                        val ratioDelta = dragDeltaPx / currentContainerWidthPx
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

                Box(
                    modifier = Modifier
                        .weight(1f - splitRatio)
                        .fillMaxHeight()
                        .clipToBounds()
                ) {
                    renderNotePane(rightState, true, 0.dp)
                }
            }
        } else {
            // Floating Liquid Glass Overlay layout:
            // Canvas stays 100% full-width underneath; GPU GraphicsLayer records it so the floating sheet
            // renders a true real-time Gaussian backdrop blur (Apple Liquid Glass).
            // Right-docked panel sits on the far right (12dp) and PageNavigatorBar shifts smoothly to its left!
            val noteBackdropLayer = rememberGraphicsLayer()
            var containerRootPos by remember { mutableStateOf(Offset.Zero) }
            var panelRootPos by remember { mutableStateOf(Offset.Zero) }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .onGloballyPositioned { coords ->
                        containerRootPos = coords.positionInRoot()
                    }
                    .onSizeChanged { containerWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            ) {
                val panelShape = RoundedCornerShape(24.dp)
                val isLeftHanded = com.lernspace.app.data.local.AppSettingsManager.handedness ==
                    com.lernspace.app.data.local.Handedness.LEFT_HANDED
                val topClearanceDp = when {
                    showFloatingToolOverlay &&
                        activeToolDockPosition == com.lernspace.app.ui.workspace.components.ActiveToolDockPosition.TOP -> 66.dp
                    showFloatingToolOverlay && isAiPanelOnLeft -> 62.dp // Clear top-left floating Undo/Redo bar
                    else -> 10.dp
                }
                val bottomClearanceDp = when {
                    showFloatingToolOverlay &&
                        activeToolDockPosition == com.lernspace.app.ui.workspace.components.ActiveToolDockPosition.BOTTOM -> 72.dp
                    (isAiPanelOnLeft && !isLeftHanded) || (!isAiPanelOnLeft && isLeftHanded) -> 62.dp // Clear floating Zoom + Kunci Zoom bar
                    else -> 12.dp
                }
                val pageSidebarClearanceDp = if (isPageSidebarOpen) pageSidebarWidthDp + 22.dp else 12.dp
                val leftSafeMarginDp = if (showFloatingToolOverlay &&
                    activeToolDockPosition == com.lernspace.app.ui.workspace.components.ActiveToolDockPosition.LEFT
                ) pageSidebarClearanceDp + 64.dp else pageSidebarClearanceDp
                val rightSafeMarginDp = if (showFloatingToolOverlay &&
                    activeToolDockPosition == com.lernspace.app.ui.workspace.components.ActiveToolDockPosition.RIGHT
                ) 78.dp else 12.dp

                val panelTopPadding = topBarBottomDp + topClearanceDp
                val maxAvailableWidthDp = (maxWidth - leftSafeMarginDp - rightSafeMarginDp - 56.dp).coerceAtLeast(240.dp)
                val targetPanelWidthDp = (maxWidth * aiSplitRatio.coerceIn(0.28f, 0.58f))
                    .coerceIn(260.dp.coerceAtMost(maxAvailableWidthDp), maxAvailableWidthDp)
                val animatedPanelWidthDp by animateDpAsState(
                    targetValue = targetPanelWidthDp,
                    animationSpec = if (isDraggingAiSplit) {
                        snap()
                    } else {
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    },
                    label = "floatingPanelWidth"
                )
                // Always synchronous (0-frame lag) during manual drag so the docked outer edge stays welded!
                val effectivePanelWidthDp = if (isDraggingAiSplit) targetPanelWidthDp else animatedPanelWidthDp

                // Shift PageNavigatorBar synchronously on the exact same frame as the right-docked AI panel (0ms lag!)
                val desiredPageNavShift = if (isAiDocked && !isAiPanelOnLeft) {
                    effectivePanelWidthDp + 10.dp
                } else {
                    0.dp
                }

                // Slot 1: Full-width Note Pane recorded into GPU GraphicsLayer for real backdrop blur
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .drawWithContent {
                            if (isAiDocked && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                noteBackdropLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(noteBackdropLayer)
                            } else {
                                drawContent()
                            }
                        }
                ) {
                    renderNotePane(leftState, true, desiredPageNavShift)
                }

                // Slot 2: Single Unified Editor Top Bar & Floating Tools (full width)
                if (isAiDocked) {
                    renderEditorChrome()
                }

                // Slot 3: Floating Liquid Glass AI / Browser Sheet
                // Positioned with animated X/top/bottom so switching Left<->Right or sidebar clearance glides smoothly,
                // while manual edge resize stays 1:1 instant (snap()).
                if (isAiDocked) {
                    val panelProgress = (animatedAiSplitRatio / aiSplitRatio.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                    val isDarkUi = LocalIsDarkTheme.current
                    val blurOffsetX = panelRootPos.x - containerRootPos.x
                    val blurOffsetY = panelRootPos.y - containerRootPos.y
                    var resizeHandleCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }

                    val dockProgress by animateFloatAsState(
                        targetValue = if (isAiPanelOnLeft) 0f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "floatingPanelDockProgress"
                    )
                    val animatedLeftSafeMarginDp by animateDpAsState(
                        targetValue = leftSafeMarginDp,
                        animationSpec = if (isDraggingPageSidebar) {
                            snap()
                        } else {
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        },
                        label = "floatingPanelLeftSafe"
                    )
                    val animatedRightSafeMarginDp by animateDpAsState(
                        targetValue = rightSafeMarginDp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "floatingPanelRightSafe"
                    )
                    val effectiveLeftSafeMarginDp = if (isDraggingPageSidebar) leftSafeMarginDp else animatedLeftSafeMarginDp
                    val leftDockX = effectiveLeftSafeMarginDp
                    val rightDockX = (maxWidth - animatedRightSafeMarginDp - effectivePanelWidthDp)
                        .coerceAtLeast(effectiveLeftSafeMarginDp)
                    // Computed synchronously from effectivePanelWidthDp so right edge NEVER drifts during resize!
                    val panelX = androidx.compose.ui.unit.lerp(leftDockX, rightDockX, dockProgress)

                    val animatedPanelTop by animateDpAsState(
                        targetValue = panelTopPadding,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "floatingPanelTop"
                    )
                    val animatedPanelBottom by animateDpAsState(
                        targetValue = bottomClearanceDp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "floatingPanelBottom"
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = panelX)
                            .padding(
                                top = animatedPanelTop,
                                bottom = animatedPanelBottom
                            )
                            .navigationBarsPadding()
                            .imePadding()
                            .width(effectivePanelWidthDp)
                            .fillMaxHeight()
                            .zIndex(20f)
                            .onGloballyPositioned { coords ->
                                panelRootPos = coords.positionInRoot()
                            }
                            .graphicsLayer {
                                alpha = panelProgress
                            }
                            .shadow(
                                elevation = 22.dp,
                                shape = panelShape,
                                ambientColor = if (isDarkUi) Color.Black.copy(alpha = 0.6f) else Color(0xFF0F172A).copy(alpha = 0.16f),
                                spotColor = if (isDarkUi) Color.Black.copy(alpha = 0.7f) else Color(0xFF0F172A).copy(alpha = 0.22f)
                            )
                            .clip(panelShape)
                    ) {
                        // Real-time GPU Gaussian Backdrop Blur (API 31+ / Android 12+)
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        renderEffect = BlurEffect(
                                            radiusX = 28.dp.toPx(),
                                            radiusY = 28.dp.toPx(),
                                            edgeTreatment = TileMode.Clamp
                                        )
                                    }
                                    .drawBehind {
                                        translate(left = -blurOffsetX, top = -blurOffsetY) {
                                            drawLayer(noteBackdropLayer)
                                        }
                                    }
                            )
                        }

                        renderAiPanel(Modifier.fillMaxSize())

                        // Inner-edge resize handle using window-space X coordinates so dragging is 1:1 rock-solid!
                        Box(
                            modifier = Modifier
                                .align(if (isAiPanelOnLeft) Alignment.CenterEnd else Alignment.CenterStart)
                                .width(18.dp)
                                .fillMaxHeight()
                                .onGloballyPositioned { coords ->
                                    resizeHandleCoords = coords
                                }
                                .pointerInput(isAiPanelOnLeft) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val startCoords = resizeHandleCoords ?: return@awaitEachGesture
                                        val startWindowX = startCoords.localToWindow(down.position).x
                                        val startRatio = aiSplitRatio
                                        isDraggingAiSplit = true
                                        try {
                                            drag(down.id) { change ->
                                                change.consume()
                                                val curCoords = resizeHandleCoords ?: return@drag
                                                val curWindowX = curCoords.localToWindow(change.position).x
                                                val dxWindow = curWindowX - startWindowX
                                                val deltaRatio = if (isAiPanelOnLeft) {
                                                    dxWindow / currentContainerWidthPx
                                                } else {
                                                    -dxWindow / currentContainerWidthPx
                                                }
                                                aiSplitRatio = (startRatio + deltaRatio).coerceIn(0.28f, 0.58f)
                                            }
                                        } finally {
                                            isDraggingAiSplit = false
                                        }
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectTapGestures(onDoubleTap = { aiSplitRatio = 0.40f })
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.5.dp)
                                    .height(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isDraggingAiSplit) {
                                            if (isDarkUi) Color.White else Color.Black
                                        } else {
                                            if (isDarkUi) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.16f)
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }

        // ── 2. SINGLE UNIFIED TOP APP BAR + FLOATING TOOLS (when not docked-split) ──
        if (!isAiDocked) {
            renderEditorChrome()
        }

        // High-Performance Floating GeoGebra-style 2D Function & Circle Graph Window
        if (showInteractiveGraphDialog) {
            FloatingGraphWindow(
                equationRaw = interactiveGraphFunction ?: "",
                isDarkTheme = activeState.isDarkPaper,
                onFocus = { bringFloatingWindowToFront(NoteFloatingWindowId.GRAPH) },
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
                modifier = Modifier.zIndex(floatingWindowZ[NoteFloatingWindowId.GRAPH] ?: 20f)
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
                onFocus = { bringFloatingWindowToFront(NoteFloatingWindowId.MIMO_SIM) },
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
                modifier = Modifier.zIndex(floatingWindowZ[NoteFloatingWindowId.MIMO_SIM] ?: 24f)
            )
        }

        // Floating Academic Handbook Window (PiP)
        if (showHandbookWindow) {
            FloatingHandbookWindow(
                isDarkTheme = activeState.isDarkPaper,
                onFocus = { bringFloatingWindowToFront(NoteFloatingWindowId.HANDBOOK) },
                onClose = { showHandbookWindow = false },
                modifier = Modifier.zIndex(floatingWindowZ[NoteFloatingWindowId.HANDBOOK] ?: 21f)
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
                        val tabIdx = openTabs.indexOfFirst { it.id == updated.id }
                        if (tabIdx != -1) {
                            openTabs[tabIdx] = updated
                        }
                    }
                }
            )
        }

        // ── 3b. MODAL DIALOG: Open Existing or Create New Note Tab ──
        if (showNewTabDialog) {
            SplitNotePickerDialog(
                currentNoteId = currentTabNote.id,
                availableNotes = AcademicWorkspaceState.notes,
                dialogTitle = "Tambah Tab",
                onSelectNote = { selectedNote ->
                    stopActiveAudioSession()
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
                    stopActiveAudioSession()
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
                dialogTitle = "Split Screen",
                onSelectNote = { selectedNote ->
                    showSplitNoteDialog = false
                    primaryState.saveActivePageData(immediate = false)
                    tabSecondaryNotes[currentTabNote.id] = selectedNote
                    tabSwapped[currentTabNote.id] = pendingSplitDropOnLeft
                    pendingSplitDropOnLeft = false
                    activeNoteId = selectedNote.id
                },
                onCreateScratchpad = {
                    primaryState.saveActivePageData()
                    val newScratch = AcademicWorkspaceState.createScratchpad("Scratchpad Pembanding")
                    tabSecondaryNotes[currentTabNote.id] = newScratch
                    tabSwapped[currentTabNote.id] = pendingSplitDropOnLeft
                    pendingSplitDropOnLeft = false
                    activeNoteId = newScratch.id
                    showSplitNoteDialog = false
                },
                onDismiss = {
                    pendingSplitDropOnLeft = false
                    showSplitNoteDialog = false
                }
            )
        }

        // ── Tab Drag-to-Split Drop-Zone Overlay + Floating Ghost Tab ──
        val draggingTab = draggedTabNote
        if (draggingTab != null) {
            if (tabDropSide != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topBarBottomDp)
                        .zIndex(29f)
                ) {
                    val isLeftDrop = tabDropSide == "LEFT"
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(0.5f)
                            .align(if (isLeftDrop) Alignment.CenterStart else Alignment.CenterEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(AccentBlue.copy(alpha = 0.14f))
                            .border(2.dp, AccentBlue.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = AccentBlue,
                            shadowElevation = 6.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerticalSplit,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isLeftDrop) "Split Kiri" else "Split Kanan",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            val relOffset = draggedTabWindowPos - editorRootWindowPos
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White,
                shadowElevation = 10.dp,
                border = BorderStroke(1.5.dp, AccentBlue),
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (relOffset.x - 80f).roundToInt(),
                            y = (relOffset.y - 18f).roundToInt()
                        )
                    }
                    .zIndex(30f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerticalSplit,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = draggingTab.title.ifBlank { "My Document" },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LernspaceDark,
                        maxLines = 1
                    )
                }
            }
        }

        // ── Split-Screen Loading Animation Overlay ──
        AnimatedVisibility(
            visible = isLoadingSplitNote,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1000f)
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

        // ── Expanded Fullscreen / Dual-Note Fallback AI & Learn Panel ──
        AnimatedVisibility(
            visible = isRightPaneOpen && !isAiDockedSplit,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(
                    if (isAiPanelExpanded) {
                        Modifier
                            .fillMaxSize()
                            .background(LernspaceSurfaceCard)
                            .statusBarsPadding()
                    } else {
                        Modifier
                            .width(380.dp)
                            .fillMaxHeight()
                            .padding(top = topBarBottomDp)
                    }
                )
                .navigationBarsPadding()
                .imePadding()
                .zIndex(floatingWindowZ[NoteFloatingWindowId.AI_PANEL] ?: 23f)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        bringFloatingWindowToFront(NoteFloatingWindowId.AI_PANEL)
                    }
                }
        ) {
            renderAiPanel(Modifier.fillMaxSize())
        }
    }
}

