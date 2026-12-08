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
// DIALOG: Jump To Page (Lompat ke Halaman Cepat)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
internal fun JumpToPageDialog(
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
internal fun ExportPdfSuccessDialog(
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
internal fun ZoomIndicator(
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
internal fun SplitNotePickerDialog(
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
internal fun FloatingNoteSearchBar(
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
