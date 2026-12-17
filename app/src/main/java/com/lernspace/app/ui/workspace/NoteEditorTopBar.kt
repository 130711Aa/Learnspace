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


// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Draggable Middle Divider (Double-Tap to Swap Notes!)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
internal fun SplitScreenDivider(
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
internal fun UnifiedNoteTopBar(
    isSplitMode: Boolean,
    activeNoteId: String,
    leftNoteId: String,
    leftTitle: String,
    onLeftTitleChange: (String) -> Unit,
    leftSubject: String,
    leftCanvasType: NoteCanvasType,
    leftPaperStyle: PaperStyle,
    leftPaperColor: com.lernspace.app.ui.workspace.model.PaperColor = com.lernspace.app.ui.workspace.model.PaperColor.SOFT_WHITE,
    leftPaperLineSpacing: Float = 60f,
    leftCurrentPage: Int,
    leftTotalPages: Int,
    onLeftChangePaperStyle: (PaperStyle) -> Unit = {},
    onLeftChangePaperColor: (com.lernspace.app.ui.workspace.model.PaperColor) -> Unit = {},
    onLeftChangePaperLineSpacing: (Float) -> Unit = {},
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
    onAddStickyNote: () -> Unit = {},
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
    isGraphOpen: Boolean = false,
    onOpenGraph: () -> Unit = {},
    isElementsOpen: Boolean = false,
    onOpenElementsLibrary: () -> Unit = {},
    isRulerVisible: Boolean = false,
    onToggleRuler: () -> Unit = {},
    isAiAssistantOpen: Boolean = false,
    onToggleAiAssistant: () -> Unit = {},
    isSecondBrainOpen: Boolean = false,
    onOpenSecondBrain: () -> Unit = {},
    onPartialScreenshot: () -> Unit = {},
    isBrowserOpen: Boolean = false,
    onToggleBrowser: () -> Unit = {},
    isHandbookOpen: Boolean = false,
    onToggleHandbook: () -> Unit = {},
    onTriggerCheatSheet: () -> Unit = {},
    isDocMode: Boolean = false,
    isAudioRecording: Boolean = false,
    audioRecordingElapsedMs: Long = 0L,
    hasAudioRecording: Boolean = false,
    isAudioBarOpen: Boolean = false,
    onToggleAudioBar: () -> Unit = {},
    inlineAudioPlayerContent: (@Composable () -> Unit)? = null,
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
    openTabs: List<NoteUiModel> = emptyList(),
    activeTabNoteId: String = "",
    tabSplitTitles: Map<String, String> = emptyMap(),
    isSaving: Boolean = false,
    onSelectTab: (NoteUiModel) -> Unit = {},
    onCloseTab: (NoteUiModel) -> Unit = {},
    onAddTab: () -> Unit = {},
    onBack: () -> Unit,
    onTabDragStart: (NoteUiModel, Offset) -> Unit = { _, _ -> },
    onTabDrag: (Offset) -> Unit = {},
    onTabDragEnd: () -> Unit = {},
    onTabDragCancel: () -> Unit = {},
    docToolbarContent: (@Composable () -> Unit)? = null,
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
            onBack = onBack,
            onTabDragStart = onTabDragStart,
            onTabDrag = onTabDrag,
            onTabDragEnd = onTabDragEnd,
            onTabDragCancel = onTabDragCancel
        )

        // ── LAYER 2: Goodnotes Navigation Bar (#3463A3) ──
        GoodnotesNavigationBar(
            isDocMode = isDocMode,
            isPageSidebarOpen = isPageSidebarOpen,
            onTogglePageSidebar = onTogglePageSidebar,
            isAiAssistantOpen = isAiAssistantOpen,
            onToggleAiAssistant = onToggleAiAssistant,
            isSecondBrainOpen = isSecondBrainOpen,
            onOpenSecondBrain = onOpenSecondBrain,
            onPartialScreenshot = onPartialScreenshot,
            isBrowserOpen = isBrowserOpen,
            onToggleBrowser = onToggleBrowser,
            isHandbookOpen = isHandbookOpen,
            onToggleHandbook = onToggleHandbook,
            isReadOnlyMode = isReadOnlyMode,
            onToggleReadOnlyMode = onToggleReadOnlyMode,
            activeTool = activeTool,
            onSelectTool = onSelectTool,
            onAddStickyNote = onAddStickyNote,
            penColor = penColor,
            highlighterColor = highlighterColor,
            onPickImage = onPickImage,
            isGraphOpen = isGraphOpen,
            onOpenGraph = onOpenGraph,
            isElementsOpen = isElementsOpen,
            onOpenElementsLibrary = onOpenElementsLibrary,
            isRulerVisible = isRulerVisible,
            onToggleRuler = onToggleRuler,
            onTriggerCheatSheet = onTriggerCheatSheet,
            isAudioRecording = isAudioRecording,
            audioRecordingElapsedMs = audioRecordingElapsedMs,
            hasAudioRecording = hasAudioRecording,
            isAudioBarOpen = isAudioBarOpen,
            onToggleAudioBar = onToggleAudioBar,
            inlineAudioPlayerContent = inlineAudioPlayerContent,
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
            leftPaperColor = leftPaperColor,
            leftPaperLineSpacing = leftPaperLineSpacing,
            onLeftChangePaperStyle = onLeftChangePaperStyle,
            onLeftChangePaperColor = onLeftChangePaperColor,
            onLeftChangePaperLineSpacing = onLeftChangePaperLineSpacing,
            onEditNoteInfo = onLeftEditLink,
            onClearAll = onClearAll,
            currentPage = currentPage,
            totalPages = totalPages,
            isCurrentPageBookmarked = isCurrentPageBookmarked,
            onToggleBookmark = onToggleBookmark,
            onDuplicatePage = onDuplicatePage,
            canDeletePage = canDeletePage,
            onDeletePage = onDeletePage,
            docToolbarContent = docToolbarContent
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
    isSecondBrainOpen: Boolean = false,
    onOpenSecondBrain: () -> Unit = {},
    onPartialScreenshot: () -> Unit = {},
    isBrowserOpen: Boolean = false,
    onToggleBrowser: () -> Unit = {},
    isHandbookOpen: Boolean = false,
    onToggleHandbook: () -> Unit = {},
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

