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
    targetWidth: Int = 360,
    targetHeight: Int = 508,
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
        val isWarm = false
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
            shape = RoundedCornerShape(10.dp),
            color = if (isDarkPaper) Color(0xFF0F172A) else Color.White,
            border = BorderStroke(
                width = if (isCurrent) 2.2.dp else 1.dp,
                color = if (isCurrent) AccentBlue else Color(0xFFE2E8F0)
            ),
            shadowElevation = if (isCurrent) 4.dp else 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.71f)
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
                        shape = RoundedCornerShape(bottomStart = 8.dp),
                        color = AccentBlue,
                        shadowElevation = 2.dp,
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_bookmark),
                            contentDescription = "Bookmarked",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .size(14.dp)
                        )
                    }
                }
            }
        }

        // Bottom Page Indicator, Direct Bookmark Toggle & Action Menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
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
                fontSize = 12.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isCurrent) AccentBlue else LernspaceDark
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (onToggleBookmark != null) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_bookmark),
                            contentDescription = if (isBookmarked) "Hapus Bookmark" else "Bookmark",
                            tint = if (isBookmarked) AccentBlue else LernspaceTextSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (onToggleBookmark != null || onEditLabel != null || onDuplicate != null || onDelete != null) {
                    Box {
                        IconButton(
                            onClick = { showOptionsMenu = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Opsi Halaman",
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(16.dp)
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
        }
        if (pageLabel.isNotBlank()) {
            Text(
                text = pageLabel,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (isCurrent) AccentBlue else LernspaceTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
            )
        }
    }
}

@Composable
internal fun NeboPageSidebar(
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
    sidebarWidthDp: androidx.compose.ui.unit.Dp = 168.dp,
    onSidebarWidthChange: ((androidx.compose.ui.unit.Dp) -> Unit)? = null,
    onSidebarDraggingChange: ((Boolean) -> Unit)? = null,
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
    var localSidebarWidthDp by remember { mutableStateOf(sidebarWidthDp) }
    val effectiveSidebarWidthDp = if (onSidebarWidthChange != null) sidebarWidthDp else localSidebarWidthDp
    val latestSidebarWidthDp by rememberUpdatedState(effectiveSidebarWidthDp)
    val latestOnSidebarWidthChange by rememberUpdatedState(onSidebarWidthChange)
    val latestOnSidebarDraggingChange by rememberUpdatedState(onSidebarDraggingChange)
    val updateSidebarWidth: (androidx.compose.ui.unit.Dp) -> Unit = { next ->
        val clamped = next.coerceIn(138.dp, 340.dp)
        val cb = latestOnSidebarWidthChange
        if (cb != null) {
            cb(clamped)
        } else {
            localSidebarWidthDp = clamped
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val isTwoColumn = effectiveSidebarWidthDp >= 245.dp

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
                .width(effectiveSidebarWidthDp)
                .fillMaxHeight()
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header (Tutup, Jumlah Halaman, & Tambah)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup Sidebar",
                            tint = LernspaceDark,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Text(
                        text = "$totalPages Hal",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceTextPrimary
                    )

                    Spacer(modifier = Modifier.size(34.dp))
                }

                HorizontalDivider(
                    color = LernspaceBorder.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )

                // Segmented Filter: Semua | Bookmark | Outline
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LernspaceSurfaceLow)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (activeSidebarTab == 0) Color.White else Color.Transparent,
                        shadowElevation = if (activeSidebarTab == 0) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                            .clickable { activeSidebarTab = 0 }
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "All",
                                fontSize = 11.sp,
                                fontWeight = if (activeSidebarTab == 0) FontWeight.Bold else FontWeight.Medium,
                                color = if (activeSidebarTab == 0) LernspaceDark else LernspaceTextSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (activeSidebarTab == 1) Color.White else Color.Transparent,
                        shadowElevation = if (activeSidebarTab == 1) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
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
                                    modifier = Modifier.size(14.dp)
                                )
                                if (bookmarkedCount > 0) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "$bookmarkedCount",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (activeSidebarTab == 1) AccentBlue else LernspaceTextSecondary
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (activeSidebarTab == 2) Color.White else Color.Transparent,
                        shadowElevation = if (activeSidebarTab == 2) 1.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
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
                                    modifier = Modifier.size(15.dp)
                                )
                                if (labeledPageIndices.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(3.dp))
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
                    val rows = remember(visiblePageIndices, isTwoColumn) {
                        if (isTwoColumn) visiblePageIndices.chunked(2) else visiblePageIndices.map { listOf(it) }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(rows, key = { it.joinToString("-") }) { rowIndices ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowIndices.forEach { idx ->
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
                                        } else null,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (isTwoColumn && rowIndices.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
            // Right-edge Drag Handle for Resizing (1 col <-> 2 col)
            Box(
                modifier = Modifier
                    .width(10.dp)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { latestOnSidebarDraggingChange?.invoke(true) },
                            onDragEnd = { latestOnSidebarDraggingChange?.invoke(false) },
                            onDragCancel = { latestOnSidebarDraggingChange?.invoke(false) }
                        ) { change, dragAmount ->
                            change.consume()
                            val deltaDp = with(density) { dragAmount.x.toDp() }
                            updateSidebarWidth(latestSidebarWidthDp + deltaDp)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            updateSidebarWidth(if (latestSidebarWidthDp >= 245.dp) 168.dp else 280.dp)
                        })
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFFCBD5E1))
                )
            }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Modern Vertical Page Navigator Capsule (Right Side of Screen)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
internal fun PageNavigatorBar(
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

