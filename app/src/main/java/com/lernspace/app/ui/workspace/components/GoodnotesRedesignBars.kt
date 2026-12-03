package com.lernspace.app.ui.workspace.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.R
import com.lernspace.app.data.local.EraserMode
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.LernspaceDark
import com.lernspace.app.ui.workspace.model.GeometricShapeType
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.ui.workspace.model.NoteTool
import com.lernspace.app.ui.workspace.model.NoteUiModel
import com.lernspace.app.ui.workspace.model.PaperStyle
import com.lernspace.app.ui.workspace.model.PenBrushType
import kotlin.math.roundToInt

val GoodnotesTabBarBlue = Color(0xFF274D7D)
val GoodnotesNavBarBlue = Color(0xFF3463A3)

enum class ActiveToolDockPosition {
    TOP,
    BOTTOM,
    LEFT,
    RIGHT
}

/**
 * Top Document Tabs Bar (#274D7D) inspired by the Goodnotes Document View Redesign.
 * Active tab uses #3463A3 so it merges seamlessly into the Navigation Bar below.
 */
@Composable
fun GoodnotesDocumentTabsBar(
    openTabs: List<NoteUiModel>,
    activeTabNoteId: String,
    isSplitMode: Boolean,
    splitRightNoteId: String?,
    splitRightTitle: String?,
    onSelectTab: (NoteUiModel) -> Unit,
    onCloseTab: (NoteUiModel) -> Unit,
    onOpenNoteInfo: () -> Unit,
    onAddTab: () -> Unit,
    onCloseSplit: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = GoodnotesTabBarBlue,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(38.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Home / Library button
            Box(
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_fn_home),
                    contentDescription = "Kembali ke Library",
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(18.dp)
                )
            }

            // Browser-style Document Tabs
            openTabs.forEach { tabNote ->
                val isTabActive = tabNote.id == activeTabNoteId
                DocumentTabItem(
                    title = tabNote.title.ifBlank { "My Document" },
                    isActive = isTabActive,
                    showDropdown = isTabActive,
                    onClick = {
                        if (isTabActive) {
                            onOpenNoteInfo()
                        } else {
                            onSelectTab(tabNote)
                        }
                    },
                    onClose = { onCloseTab(tabNote) },
                    modifier = Modifier.width(176.dp)
                )
            }

            // Optional Split-Screen Secondary Tab indicator
            if (isSplitMode && splitRightNoteId != null && openTabs.none { it.id == splitRightNoteId }) {
                DocumentTabItem(
                    title = splitRightTitle?.ifBlank { "Split View" } ?: "Split View",
                    isActive = false,
                    showDropdown = false,
                    onClick = {},
                    onClose = onCloseSplit,
                    modifier = Modifier.width(176.dp)
                )
            }

            // Add Tab (+) button — opens Note Switcher / New Document dialog
            Box(
                modifier = Modifier
                    .padding(bottom = 5.dp, start = 2.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onAddTab),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Buka / Buat Tab Catatan Baru",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun DocumentTabItem(
    title: String,
    isActive: Boolean,
    showDropdown: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isActive) GoodnotesNavBarBlue else Color.Transparent,
        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
        shadowElevation = 0.dp,
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                color = if (isActive) Color.White else Color.White.copy(alpha = 0.72f),
                fontSize = 12.5.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (showDropdown) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Info Dokumen",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Tutup Tab",
                    tint = Color.White.copy(alpha = if (isActive) 0.78f else 0.55f),
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

/**
 * Navigation Bar (#3463A3) with Left (Sidebar, Search, AI, ViewMode),
 * Middle (Lasso, Pen, Text, Image, Shapes, Overflow, Accessories),
 * and Right (Add Page, Share, More) sections.
 */
@Composable
fun GoodnotesNavigationBar(
    isDocMode: Boolean,
    isPageSidebarOpen: Boolean,
    onTogglePageSidebar: () -> Unit,
    onOpenSearch: () -> Unit,
    isAiAssistantOpen: Boolean,
    onToggleAiAssistant: () -> Unit,
    isReadOnlyMode: Boolean,
    onToggleReadOnlyMode: () -> Unit,
    activeTool: NoteTool,
    onSelectTool: (NoteTool) -> Unit,
    penColor: Color,
    highlighterColor: Color,
    onPickImage: () -> Unit,
    onOpenGraph: () -> Unit,
    onTriggerCheatSheet: () -> Unit,
    isAudioBarOpen: Boolean,
    onToggleAudioBar: () -> Unit,
    onToggleZoomBox: () -> Unit,
    isDarkPaper: Boolean,
    onToggleDarkPaper: () -> Unit,
    isSplitMode: Boolean,
    onToggleSplitMode: () -> Unit,
    onCloseSplit: () -> Unit,
    canAddPage: Boolean,
    onAddPage: () -> Unit,
    isExporting: Boolean,
    onExportPdf: () -> Unit,
    leftCanvasType: NoteCanvasType,
    leftPaperStyle: PaperStyle,
    onLeftChangePaperStyle: (PaperStyle) -> Unit,
    onEditNoteInfo: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showOverflowTools by remember { mutableStateOf(false) }
    var showAccessoriesMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    Surface(
        color = GoodnotesNavBarBlue,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 10.dp)
        ) {
            // ── LEFT SECTION: Sidebar, Search ──
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                NavBarIconButton(
                    painter = painterResource(R.drawable.ic_fn_sidebar),
                    contentDescription = "Sidebar Halaman",
                    isActive = isPageSidebarOpen,
                    onClick = onTogglePageSidebar
                )
                NavBarIconButton(
                    painter = painterResource(R.drawable.ic_fn_search),
                    contentDescription = "Cari / Lompat Halaman",
                    isActive = false,
                    onClick = onOpenSearch
                )
            }

            // ── MIDDLE SECTION: The New Toolbar ──
            if (!isDocMode && !isReadOnlyMode) {
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // 1. Lasso Selection
                    NavBarToolButton(
                        isSelected = activeTool == NoteTool.LASSO,
                        onClick = { onSelectTool(NoteTool.LASSO) }
                    ) { tint ->
                        GoodnotesLassoIcon(tint = tint, modifier = Modifier.size(20.dp))
                    }

                    // Subtle vertical divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(22.dp)
                            .background(Color.White.copy(alpha = 0.22f))
                    )

                    // 2. Pen Tool
                    NavBarToolButton(
                        isSelected = activeTool == NoteTool.PEN,
                        onClick = { onSelectTool(NoteTool.PEN) }
                    ) { tint ->
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_pencil),
                            contentDescription = "Pen",
                            tint = if (activeTool == NoteTool.PEN) penColor else tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // 3. Highlighter Tool
                    NavBarToolButton(
                        isSelected = activeTool == NoteTool.HIGHLIGHTER,
                        onClick = { onSelectTool(NoteTool.HIGHLIGHTER) }
                    ) { tint ->
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_highlighter),
                            contentDescription = "Highlighter",
                            tint = if (activeTool == NoteTool.HIGHLIGHTER) Color(0xFFD97706) else tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // 4. Eraser Tool
                    NavBarToolButton(
                        isSelected = activeTool == NoteTool.ERASER,
                        onClick = { onSelectTool(NoteTool.ERASER) }
                    ) { tint ->
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_eraser),
                            contentDescription = "Eraser",
                            tint = if (activeTool == NoteTool.ERASER) Color(0xFFBE185D) else tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // 5. Text Box [T]
                    NavBarToolButton(
                        isSelected = activeTool == NoteTool.TEXT,
                        onClick = { onSelectTool(NoteTool.TEXT) }
                    ) { tint ->
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_text_box),
                            contentDescription = "Text Box",
                            tint = tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // 6. Image
                    NavBarToolButton(
                        isSelected = activeTool == NoteTool.IMAGE,
                        onClick = {
                            onSelectTool(NoteTool.IMAGE)
                            onPickImage()
                        }
                    ) { tint ->
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_image),
                            contentDescription = "Add Image",
                            tint = tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // 7. Shapes
                    NavBarToolButton(
                        isSelected = activeTool == NoteTool.SHAPE,
                        onClick = { onSelectTool(NoteTool.SHAPE) }
                    ) { tint ->
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_shapes),
                            contentDescription = "Shapes",
                            tint = tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // 8. Interactive Graph
                    NavBarToolButton(
                        isSelected = false,
                        onClick = onOpenGraph
                    ) { tint ->
                        Icon(
                            imageVector = Icons.Filled.AutoGraph,
                            contentDescription = "Grafik Fungsi Interaktif",
                            tint = tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Subtle vertical divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(22.dp)
                            .background(Color.White.copy(alpha = 0.22f))
                    )

                    // 9. Audio Lecture Toggle
                    NavBarToolButton(
                        isSelected = isAudioBarOpen,
                        onClick = onToggleAudioBar
                    ) { tint ->
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = "Audio Lecture",
                            tint = tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // 10. Zoom Window Toggle
                    NavBarToolButton(
                        isSelected = false,
                        onClick = onToggleZoomBox
                    ) { tint ->
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_zoom_in),
                            contentDescription = "Zoom Window",
                            tint = tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // 11. Dark / Light Paper Toggle
                    NavBarToolButton(
                        isSelected = isDarkPaper,
                        onClick = onToggleDarkPaper
                    ) { tint ->
                        Icon(
                            imageVector = if (isDarkPaper) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = if (isDarkPaper) "Kertas Terang" else "Kertas Gelap",
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // 12. AI Cheat Sheet
                    NavBarToolButton(
                        isSelected = false,
                        onClick = onTriggerCheatSheet
                    ) { tint ->
                        Icon(
                            imageVector = Icons.Filled.AutoFixHigh,
                            contentDescription = "AI Cheat Sheet",
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // ── RIGHT SECTION: Mimo AI, Share & Export, More (...) ──
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Mimo AI
                NavBarIconButton(
                    icon = Icons.Filled.AutoAwesome,
                    contentDescription = "Mimo AI Assistant",
                    isActive = isAiAssistantOpen,
                    onClick = onToggleAiAssistant
                )

                // Share / Export PDF
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !isExporting, onClick = onExportPdf),
                    contentAlignment = Alignment.Center
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_export),
                            contentDescription = "Share & Export PDF",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // More Menu (...)
                Box {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (showMoreMenu) Color.White.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable { showMoreMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_more),
                            contentDescription = "Menu Lainnya",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                        containerColor = Color.White
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (isSplitMode) "Tutup Split Screen" else "Split Screen (2 Dokumen)",
                                    fontSize = 13.sp,
                                    color = LernspaceDark
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (isSplitMode) Icons.Filled.Close else Icons.Filled.VerticalSplit,
                                    null,
                                    tint = if (isSplitMode) Color(0xFFDC2626) else AccentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                if (isSplitMode) onCloseSplit() else onToggleSplitMode()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Info & Tautan Mata Kuliah", fontSize = 13.sp, color = LernspaceDark) },
                            leadingIcon = {
                                Icon(Icons.Filled.Info, null, tint = AccentBlue, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                showMoreMenu = false
                                onEditNoteInfo()
                            }
                        )
                        if (leftCanvasType != NoteCanvasType.PDF_DOCUMENT && leftCanvasType != NoteCanvasType.DOC_DOCUMENT) {
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                            Text(
                                text = "Template Kertas",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF64748B),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                            PaperStyle.values().forEach { style ->
                                DropdownMenuItem(
                                    text = { Text(style.displayName, fontSize = 13.sp, color = LernspaceDark) },
                                    trailingIcon = {
                                        if (leftPaperStyle == style) {
                                            Icon(Icons.Filled.Check, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                                        }
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        onLeftChangePaperStyle(style)
                                    }
                                )
                            }
                        }
                        if (!isDocMode) {
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                            DropdownMenuItem(
                                text = { Text("Bersihkan Kanvas", fontSize = 13.sp, color = Color(0xFFDC2626)) },
                                leadingIcon = {
                                    Icon(Icons.Filled.DeleteSweep, null, tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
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
}

@Composable
private fun NavBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (isActive) Color.White else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isActive) GoodnotesNavBarBlue else Color.White,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun NavBarIconButton(
    painter: Painter,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (isActive) Color.White else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = if (isActive) GoodnotesNavBarBlue else Color.White,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun NavBarToolButton(
    isSelected: Boolean,
    onClick: () -> Unit,
    content: @Composable (tint: Color) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isSelected) Color.White else Color.Transparent,
        shadowElevation = if (isSelected) 1.dp else 0.dp,
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content(if (isSelected) GoodnotesNavBarBlue else Color.White)
        }
    }
}

/**
 * Floating Undo/Redo Pill + Draggable & Edge-Snapping Active Tool Menu.
 * Supports dragging to TOP (horizontal), BOTTOM (horizontal), LEFT (vertical), or RIGHT (vertical)
 * just like Goodnotes' dockable Active Tool Menu.
 */
@Composable
fun GoodnotesFloatingToolOverlay(
    activeTool: NoteTool,
    onSelectTool: (NoteTool) -> Unit,
    selectedShapeType: GeometricShapeType,
    onSelectShapeType: (GeometricShapeType) -> Unit,
    penColor: Color,
    onSelectPenColor: (Color) -> Unit,
    penThickness: Float,
    onSelectPenThickness: (Float) -> Unit,
    penBrushType: PenBrushType,
    onSelectPenBrushType: (PenBrushType) -> Unit,
    highlighterColor: Color,
    onSelectHighlighterColor: (Color) -> Unit,
    highlighterThickness: Float,
    onSelectHighlighterThickness: (Float) -> Unit,
    eraserRadius: Float,
    onSelectEraserRadius: (Float) -> Unit,
    eraserMode: EraserMode,
    onSelectEraserMode: (EraserMode) -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    canRedo: Boolean,
    onRedo: () -> Unit,
    isPageSidebarOpen: Boolean = false,
    onRightDockOccupiedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var dockPosition by remember { mutableStateOf(ActiveToolDockPosition.TOP) }
    var isDragging by remember { mutableStateOf(false) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var pillSize by remember { mutableStateOf(IntSize.Zero) }
    var showDetailConfig by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }

    val density = LocalDensity.current

    val penColorPresets = remember {
        mutableStateListOf(
            Color(0xFFDC2626), // Red
            Color(0xFF2563EB), // Blue
            Color(0xFF7E22CE), // Purple
            Color(0xFF0F172A)  // Ink Black
        )
    }
    val extendedPalette = remember {
        listOf(
            Color(0xFF0F172A), Color(0xFF334155), Color(0xFF64748B), Color(0xFF94A3B8), Color(0xFFFFFFFF),
            Color(0xFFDC2626), Color(0xFFEA580C), Color(0xFFD97706), Color(0xFFEAB308), Color(0xFF16A34A),
            Color(0xFF0D9488), Color(0xFF0284C7), Color(0xFF2563EB), Color(0xFF4F46E5), Color(0xFF7E22CE),
            Color(0xFFDB2777), Color(0xFFE11D48), Color(0xFF92400E), Color(0xFF065F46), Color(0xFF1E3A8A)
        )
    }
    val highlighterColorPresets = remember {
        listOf(
            Color(0xFFFDE047), // Yellow
            Color(0xFF86EFAC), // Green
            Color(0xFF7DD3FC), // Blue
            Color(0xFFF472B6), // Pink
            Color(0xFFFDBA74)  // Orange
        )
    }

    // Compute docked resting offset inside the overlay container (which starts right below the header)
    val marginPx = with(density) { 12.dp.toPx() }
    val leftSidebarClearancePx = with(density) { if (isPageSidebarOpen) 136.dp.toPx() else 12.dp.toPx() }
    val dockedOffset = remember(containerSize, pillSize, dockPosition, marginPx, leftSidebarClearancePx) {
        if (containerSize.width == 0 || containerSize.height == 0) {
            Offset(0f, marginPx)
        } else {
            when (dockPosition) {
                ActiveToolDockPosition.TOP -> Offset(
                    x = ((containerSize.width - pillSize.width) / 2f).coerceAtLeast(marginPx),
                    y = marginPx
                )
                ActiveToolDockPosition.BOTTOM -> Offset(
                    x = ((containerSize.width - pillSize.width) / 2f).coerceAtLeast(marginPx),
                    y = (containerSize.height - pillSize.height - marginPx).coerceAtLeast(marginPx)
                )
                ActiveToolDockPosition.LEFT -> Offset(
                    x = leftSidebarClearancePx,
                    y = ((containerSize.height - pillSize.height) / 2f).coerceAtLeast(marginPx)
                )
                ActiveToolDockPosition.RIGHT -> Offset(
                    x = (containerSize.width - pillSize.width - marginPx).coerceAtLeast(marginPx),
                    y = ((containerSize.height - pillSize.height) / 2f).coerceAtLeast(marginPx)
                )
            }
        }
    }

    // Track finger-centered position during drag so live orientation flips pivot around the finger
    var dragCenter by remember { mutableStateOf(Offset.Zero) }

    // Nearest edge preview while dragging (uses dragCenter so pillSize changes never cause feedback loops)
    val previewDock = remember(isDragging, dragCenter, containerSize, dockPosition) {
        if (!isDragging || containerSize.width == 0) dockPosition
        else {
            val cx = dragCenter.x
            val cy = dragCenter.y
            val distTop = cy
            val distBottom = containerSize.height - cy
            val distLeft = cx
            val distRight = containerSize.width - cx
            val minDist = minOf(distTop, distBottom, distLeft, distRight)
            when (minDist) {
                distLeft -> ActiveToolDockPosition.LEFT
                distRight -> ActiveToolDockPosition.RIGHT
                distBottom -> ActiveToolDockPosition.BOTTOM
                else -> ActiveToolDockPosition.TOP
            }
        }
    }

    val effectiveDock = if (isDragging) previewDock else dockPosition
    val isRightDockOccupied = effectiveDock == ActiveToolDockPosition.RIGHT
    LaunchedEffect(isRightDockOccupied) {
        onRightDockOccupiedChange(isRightDockOccupied)
    }
    val isVertical = effectiveDock == ActiveToolDockPosition.LEFT || effectiveDock == ActiveToolDockPosition.RIGHT

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
    ) {
        // ── 1. Floating Undo / Redo Bar (Top-Left below header) ──
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.White.copy(alpha = 0.96f),
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 14.dp, top = 12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canUndo, onClick = onUndo),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = "Undo",
                        tint = if (canUndo) Color(0xFF1E293B) else Color(0xFFCBD5E1),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canRedo, onClick = onRedo),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        tint = if (canRedo) Color(0xFF1E293B) else Color(0xFFCBD5E1),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // ── 2. Snap-Zone Preview Indicator while dragging ──
        AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val previewModifier = when (previewDock) {
                    ActiveToolDockPosition.TOP -> Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .size(width = 240.dp, height = 42.dp)
                    ActiveToolDockPosition.BOTTOM -> Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                        .size(width = 240.dp, height = 42.dp)
                    ActiveToolDockPosition.LEFT -> Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = if (isPageSidebarOpen) 136.dp else 12.dp)
                        .size(width = 42.dp, height = 240.dp)
                    ActiveToolDockPosition.RIGHT -> Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp)
                        .size(width = 42.dp, height = 240.dp)
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AccentBlue.copy(alpha = 0.16f),
                    border = BorderStroke(1.5.dp, AccentBlue.copy(alpha = 0.55f)),
                    modifier = previewModifier
                ) {}
            }
        }

        // ── 3. Draggable & Dockable Active Tool Menu ──
        val latestPreviewDock by rememberUpdatedState(previewDock)

        val targetDockedIntOffset = IntOffset(
            x = dockedOffset.x.coerceIn(4f, (containerSize.width - pillSize.width - 4f).coerceAtLeast(4f)).roundToInt(),
            y = dockedOffset.y.coerceIn(4f, (containerSize.height - pillSize.height - 4f).coerceAtLeast(4f)).roundToInt()
        )
        val placedOffsetHolder = remember { object { var value = IntOffset.Zero } }
        val lastDragOffsetHolder = remember { object { var value = IntOffset.Zero } }
        var hasBeenDraggedOnce by remember { mutableStateOf(false) }
        var prevIsDragging by remember { mutableStateOf(false) }
        var snapEpoch by remember { mutableIntStateOf(0) }
        if (prevIsDragging && !isDragging) {
            snapEpoch++
        }
        prevIsDragging = isDragging
        val animOffset = remember(snapEpoch) {
            Animatable(lastDragOffsetHolder.value, IntOffset.VectorConverter)
        }
        LaunchedEffect(snapEpoch, hasBeenDraggedOnce, isDragging, targetDockedIntOffset, containerSize, pillSize) {
            if (!hasBeenDraggedOnce || containerSize.width == 0 || pillSize.width == 0) return@LaunchedEffect
            if (!isDragging) {
                animOffset.animateTo(
                    targetValue = targetDockedIntOffset,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            }
        }

        // Smooth rotation animation when flipping between Horizontal and Vertical (zero 1-frame flash)
        var prevVertical by remember { mutableStateOf(isVertical) }
        var flipEpoch by remember { mutableIntStateOf(0) }
        var startAngleForEpoch by remember { mutableFloatStateOf(0f) }
        if (prevVertical != isVertical) {
            prevVertical = isVertical
            flipEpoch++
            startAngleForEpoch = if (isVertical) -90f else 90f
        }
        val spinAnim = remember(flipEpoch) { Animatable(startAngleForEpoch) }
        LaunchedEffect(flipEpoch) {
            if (flipEpoch > 0) {
                spinAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = 0.88f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }

        Box(
            modifier = Modifier
                .alpha(if (containerSize.width > 0 && pillSize.width > 0) 1f else 0f)
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val currentSize = IntSize(placeable.width, placeable.height)
                    if (pillSize != currentSize) {
                        pillSize = currentSize
                    }
                    val pos = when {
                        !hasBeenDraggedOnce -> targetDockedIntOffset
                        isDragging -> IntOffset(
                            x = (dragCenter.x - placeable.width / 2f)
                                .coerceIn(4f, (containerSize.width - placeable.width - 4f).coerceAtLeast(4f)).roundToInt(),
                            y = (dragCenter.y - placeable.height / 2f)
                                .coerceIn(4f, (containerSize.height - placeable.height - 4f).coerceAtLeast(4f)).roundToInt()
                        )
                        else -> animOffset.value
                    }
                    if (isDragging) {
                        lastDragOffsetHolder.value = pos
                    }
                    placedOffsetHolder.value = pos
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(pos)
                    }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val touchSlop = viewConfiguration.touchSlop
                        val startFingerInContainer = Offset(
                            x = placedOffsetHolder.value.x + down.position.x,
                            y = placedOffsetHolder.value.y + down.position.y
                        )
                        var draggingThisGesture = false

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                if (draggingThisGesture) {
                                    change?.consume()
                                    dockPosition = latestPreviewDock
                                    isDragging = false
                                    dragDelta = Offset.Zero
                                }
                                break
                            }
                            val currentFingerInContainer = Offset(
                                x = placedOffsetHolder.value.x + change.position.x,
                                y = placedOffsetHolder.value.y + change.position.y
                            )
                            if (!draggingThisGesture) {
                                if ((currentFingerInContainer - startFingerInContainer).getDistance() > touchSlop) {
                                    draggingThisGesture = true
                                    hasBeenDraggedOnce = true
                                    dragCenter = currentFingerInContainer
                                    isDragging = true
                                    showDetailConfig = false
                                    showColorPicker = false
                                    change.consume()
                                }
                            } else {
                                change.consume()
                                dragCenter = currentFingerInContainer
                            }
                        }
                    }
                }
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.97f),
                shadowElevation = if (isDragging) 12.dp else 5.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isDragging) AccentBlue.copy(alpha = 0.6f) else Color(0xFFD8E4F8)
                ),
                modifier = Modifier.graphicsLayer {
                    rotationZ = spinAnim.value
                }
            ) {
                val pillPadding = if (isVertical) {
                    Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                } else {
                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                }

                OrientableToolContainer(
                    isVertical = isVertical,
                    spacing = 6.dp,
                    itemCounterRotation = -spinAnim.value,
                    modifier = pillPadding
                ) {
                    ActiveToolMenuContent(
                        isVertical = isVertical,
                        activeTool = activeTool,
                        onSelectTool = onSelectTool,
                        selectedShapeType = selectedShapeType,
                        onSelectShapeType = onSelectShapeType,
                        penColor = penColor,
                        onSelectPenColor = onSelectPenColor,
                        penThickness = penThickness,
                        onSelectPenThickness = onSelectPenThickness,
                        penBrushType = penBrushType,
                        onSelectPenBrushType = onSelectPenBrushType,
                        penColorPresets = penColorPresets,
                        highlighterColor = highlighterColor,
                        onSelectHighlighterColor = onSelectHighlighterColor,
                        highlighterThickness = highlighterThickness,
                        onSelectHighlighterThickness = onSelectHighlighterThickness,
                        highlighterColorPresets = highlighterColorPresets,
                        eraserRadius = eraserRadius,
                        onSelectEraserRadius = onSelectEraserRadius,
                        eraserMode = eraserMode,
                        onSelectEraserMode = onSelectEraserMode,
                        showDetailConfig = showDetailConfig,
                        onToggleDetailConfig = {
                            showColorPicker = false
                            showDetailConfig = !showDetailConfig
                        },
                        onToggleColorPicker = {
                            showDetailConfig = false
                            showColorPicker = !showColorPicker
                        }
                    )
                }
            }

            val verticalBottomAnchorDp = with(density) { (pillSize.height.toDp() - 120.dp).coerceAtLeast(0.dp) }
            val popoverOffset = when (dockPosition) {
                ActiveToolDockPosition.LEFT -> DpOffset(52.dp, verticalBottomAnchorDp)
                ActiveToolDockPosition.RIGHT -> DpOffset((-244).dp, verticalBottomAnchorDp)
                ActiveToolDockPosition.BOTTOM -> DpOffset(0.dp, (-10).dp)
                ActiveToolDockPosition.TOP -> DpOffset(0.dp, 10.dp)
            }

            // Color Picker Popover (triggered by dashed + button)
            DropdownMenu(
                expanded = showColorPicker,
                onDismissRequest = { showColorPicker = false },
                offset = popoverOffset,
                shape = RoundedCornerShape(12.dp),
                containerColor = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .width(210.dp)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Pilih / Tambah Warna",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    extendedPalette.chunked(5).forEach { rowColors ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rowColors.forEach { color ->
                                val isSelected = if (activeTool == NoteTool.HIGHLIGHTER) highlighterColor == color else penColor == color
                                ColorDot(
                                    color = color,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (activeTool == NoteTool.HIGHLIGHTER) {
                                            onSelectHighlighterColor(color)
                                        } else {
                                            onSelectPenColor(color)
                                            if (!penColorPresets.contains(color)) {
                                                if (penColorPresets.size >= 4) {
                                                    penColorPresets[penColorPresets.lastIndex] = color
                                                } else {
                                                    penColorPresets.add(color)
                                                }
                                            }
                                        }
                                        showColorPicker = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Detail Config Popover (Sliders / Tune button)
            DropdownMenu(
                expanded = showDetailConfig,
                onDismissRequest = { showDetailConfig = false },
                offset = popoverOffset,
                shape = RoundedCornerShape(12.dp),
                containerColor = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .width(230.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = when (activeTool) {
                            NoteTool.HIGHLIGHTER -> "Pengaturan Highlighter"
                            NoteTool.ERASER -> "Pengaturan Penghapus"
                            else -> "Pengaturan Pena"
                        },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    HorizontalDivider(
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    when (activeTool) {
                        NoteTool.ERASER -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Ukuran", fontSize = 11.5.sp, color = Color(0xFF64748B))
                                Text("${eraserRadius.roundToInt()} px", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                            }
                            Slider(
                                value = eraserRadius,
                                onValueChange = onSelectEraserRadius,
                                valueRange = 12f..80f
                            )
                        }
                        NoteTool.HIGHLIGHTER -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Ketebalan", fontSize = 11.5.sp, color = Color(0xFF64748B))
                                Text("${highlighterThickness.roundToInt()} px", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                            }
                            Slider(
                                value = highlighterThickness,
                                onValueChange = onSelectHighlighterThickness,
                                valueRange = 10f..60f
                            )
                            Row(
                                modifier = Modifier.padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                highlighterColorPresets.forEach { color ->
                                    ColorDot(
                                        color = color,
                                        isSelected = highlighterColor == color,
                                        onClick = { onSelectHighlighterColor(color) }
                                    )
                                }
                            }
                        }
                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Ketebalan", fontSize = 11.5.sp, color = Color(0xFF64748B))
                                Text("${penThickness.roundToInt()} px", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                            }
                            Slider(
                                value = penThickness,
                                onValueChange = onSelectPenThickness,
                                valueRange = 1.5f..18f
                            )
                            Row(
                                modifier = Modifier.padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                penColorPresets.forEach { color ->
                                    ColorDot(
                                        color = color,
                                        isSelected = penColor == color,
                                        onClick = { onSelectPenColor(color) }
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

/**
 * Single Layout container that switches between vertical and horizontal arrangement
 * without disposing or recreating child composables during orientation flips.
 */
@Composable
private fun OrientableToolContainer(
    isVertical: Boolean,
    spacing: Dp,
    itemCounterRotation: Float = 0f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val spacingPx = spacing.roundToPx()
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(looseConstraints) }
        val totalSpacing = if (placeables.size > 1) spacingPx * (placeables.size - 1) else 0

        if (isVertical) {
            val width = placeables.maxOfOrNull { it.width } ?: 0
            val height = placeables.sumOf { it.height } + totalSpacing
            layout(width, height) {
                var y = 0
                placeables.forEach { placeable ->
                    val x = (width - placeable.width) / 2
                    val isDivider = placeable.height <= 4 && placeable.width > placeable.height
                    if (isDivider || itemCounterRotation == 0f) {
                        placeable.placeRelative(x, y)
                    } else {
                        placeable.placeRelativeWithLayer(x, y) {
                            rotationZ = itemCounterRotation
                        }
                    }
                    y += placeable.height + spacingPx
                }
            }
        } else {
            val width = placeables.sumOf { it.width } + totalSpacing
            val height = placeables.maxOfOrNull { it.height } ?: 0
            layout(width, height) {
                var x = 0
                placeables.forEach { placeable ->
                    val y = (height - placeable.height) / 2
                    val isDivider = placeable.width <= 4 && placeable.height > placeable.width
                    if (isDivider || itemCounterRotation == 0f) {
                        placeable.placeRelative(x, y)
                    } else {
                        placeable.placeRelativeWithLayer(x, y) {
                            rotationZ = itemCounterRotation
                        }
                    }
                    x += placeable.width + spacingPx
                }
            }
        }
    }
}

@Composable
private fun ActiveToolMenuContent(
    isVertical: Boolean,
    activeTool: NoteTool,
    onSelectTool: (NoteTool) -> Unit,
    selectedShapeType: GeometricShapeType,
    onSelectShapeType: (GeometricShapeType) -> Unit,
    penColor: Color,
    onSelectPenColor: (Color) -> Unit,
    penThickness: Float,
    onSelectPenThickness: (Float) -> Unit,
    penBrushType: PenBrushType,
    onSelectPenBrushType: (PenBrushType) -> Unit,
    penColorPresets: List<Color>,
    highlighterColor: Color,
    onSelectHighlighterColor: (Color) -> Unit,
    highlighterThickness: Float,
    onSelectHighlighterThickness: (Float) -> Unit,
    highlighterColorPresets: List<Color>,
    eraserRadius: Float,
    onSelectEraserRadius: (Float) -> Unit,
    eraserMode: EraserMode,
    onSelectEraserMode: (EraserMode) -> Unit,
    showDetailConfig: Boolean,
    onToggleDetailConfig: () -> Unit,
    onToggleColorPicker: () -> Unit
) {
    // Tactile Drag Handle Grip
    Icon(
        imageVector = Icons.Filled.DragIndicator,
        contentDescription = "Geser Active Tool Menu",
        tint = Color(0xFF94A3B8),
        modifier = Modifier.size(16.dp)
    )

    // 1. Writing / Quick Tool Switchers (Fountain Pen, Eraser, Ballpoint, Highlighter)
    val isFountainActive = activeTool == NoteTool.PEN && penBrushType == PenBrushType.PRESSURE_PEN
    val isMarkerActive = activeTool == NoteTool.PEN && penBrushType == PenBrushType.MARKER
    val isEraserActive = activeTool == NoteTool.ERASER
    val isHighlighterActive = activeTool == NoteTool.HIGHLIGHTER

    QuickToolPillButton(
        isSelected = isFountainActive,
        highlightColor = Color(0xFFCFFAFE),
        onClick = {
            onSelectTool(NoteTool.PEN)
            onSelectPenBrushType(PenBrushType.PRESSURE_PEN)
        }
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_fn_pencil),
            contentDescription = "Fountain Pen",
            tint = if (isFountainActive) Color(0xFF0F172A) else Color(0xFF475569),
            modifier = Modifier.size(17.dp)
        )
    }

    QuickToolPillButton(
        isSelected = isEraserActive,
        highlightColor = Color(0xFFFCE7F3),
        onClick = { onSelectTool(NoteTool.ERASER) }
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_fn_eraser),
            contentDescription = "Eraser",
            tint = if (isEraserActive) Color(0xFFBE185D) else Color(0xFF475569),
            modifier = Modifier.size(17.dp)
        )
    }

    QuickToolPillButton(
        isSelected = isMarkerActive,
        highlightColor = Color(0xFFDCEBFF),
        onClick = {
            onSelectTool(NoteTool.PEN)
            onSelectPenBrushType(PenBrushType.MARKER)
        }
    ) {
        Icon(
            imageVector = Icons.Filled.Create,
            contentDescription = "Ballpoint / Marker",
            tint = if (isMarkerActive) Color(0xFF1D4ED8) else Color(0xFF475569),
            modifier = Modifier.size(18.dp)
        )
    }

    QuickToolPillButton(
        isSelected = isHighlighterActive,
        highlightColor = Color(0xFFFEF3C7),
        onClick = { onSelectTool(NoteTool.HIGHLIGHTER) }
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_fn_highlighter),
            contentDescription = "Highlighter",
            tint = if (isHighlighterActive) Color(0xFFB45309) else Color(0xFF475569),
            modifier = Modifier.size(17.dp)
        )
    }

    MenuDivider(isVertical = isVertical)

    // 2. Contextual Tool Settings
    when (activeTool) {
        NoteTool.ERASER -> {
            // Mode toggle (Pixel vs Stroke)
            listOf(
                EraserMode.PIXEL to Icons.Filled.AutoFixNormal,
                EraserMode.STROKE to Icons.Filled.LayersClear
            ).forEach { (mode, icon) ->
                val selected = eraserMode == mode
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (selected) LernspaceDark else Color(0xFFF1F5F9))
                        .clickable { onSelectEraserMode(mode) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = mode.name,
                        tint = if (selected) Color.White else Color(0xFF475569),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            MenuDivider(isVertical = isVertical)
            listOf(18f to 6.dp, 32f to 10.dp, 54f to 14.dp).forEach { (size, dotSize) ->
                val isNear = kotlin.math.abs(eraserRadius - size) < 8f
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (isNear) Color(0xFFE2E8F0) else Color.Transparent)
                        .clickable { onSelectEraserRadius(size) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .clip(CircleShape)
                            .background(if (isNear) LernspaceDark else Color(0xFF64748B))
                    )
                }
            }
        }

        NoteTool.HIGHLIGHTER -> {
            listOf(16f to 2.5.dp, 28f to 4.5.dp, 44f to 6.5.dp).forEach { (size, strokeDp) ->
                val isNear = kotlin.math.abs(highlighterThickness - size) < 6f
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isNear) Color(0xFFE2E8F0) else Color.Transparent)
                        .clickable { onSelectHighlighterThickness(size) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(15.dp)
                            .height(strokeDp)
                            .clip(CircleShape)
                            .background(highlighterColor.copy(alpha = 0.85f))
                    )
                }
            }
            MenuDivider(isVertical = isVertical)
            highlighterColorPresets.take(4).forEach { color ->
                ColorDot(
                    color = color,
                    isSelected = highlighterColor == color,
                    onClick = { onSelectHighlighterColor(color) }
                )
            }
        }

        NoteTool.SHAPE -> {
            listOf(
                GeometricShapeType.LINE to Icons.Filled.HorizontalRule,
                GeometricShapeType.RECTANGLE to Icons.Filled.CropSquare,
                GeometricShapeType.CIRCLE to Icons.Filled.RadioButtonUnchecked,
                GeometricShapeType.TRIANGLE to Icons.Filled.ChangeHistory,
                GeometricShapeType.ARROW to Icons.AutoMirrored.Filled.TrendingFlat
            ).forEach { (shape, icon) ->
                val selected = selectedShapeType == shape
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) LernspaceDark else Color.Transparent)
                        .clickable { onSelectShapeType(shape) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = shape.label,
                        tint = if (selected) Color.White else Color(0xFF475569),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            MenuDivider(isVertical = isVertical)
            penColorPresets.take(3).forEach { color ->
                ColorDot(
                    color = color,
                    isSelected = penColor == color,
                    onClick = { onSelectPenColor(color) }
                )
            }
        }

        else -> {
            // Pen thickness presets (3 line weights)
            listOf(2.5f to 1.5.dp, 5.5f to 2.5.dp, 10f to 4.5.dp).forEach { (size, strokeDp) ->
                val isNear = kotlin.math.abs(penThickness - size) < 1.6f
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isNear) Color(0xFFE2E8F0) else Color.Transparent)
                        .clickable { onSelectPenThickness(size) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(15.dp)
                            .height(strokeDp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E293B))
                    )
                }
            }

            MenuDivider(isVertical = isVertical)

            // Quick color swatches
            penColorPresets.take(4).forEach { color ->
                ColorDot(
                    color = color,
                    isSelected = penColor == color,
                    onClick = { onSelectPenColor(color) }
                )
            }

            // Dashed (+) Add / Custom Color button
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleColorPicker),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color(0xFF94A3B8),
                        style = Stroke(
                            width = 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                        )
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Warna Kustom",
                    tint = Color(0xFF334155),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }

    MenuDivider(isVertical = isVertical)

    // 3. Sliders / Settings button
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (showDetailConfig) AccentBlue.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onToggleDetailConfig),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Tune,
            contentDescription = "Pengaturan Detail",
            tint = if (showDetailConfig) AccentBlue else Color(0xFF475569),
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun QuickToolPillButton(
    isSelected: Boolean,
    highlightColor: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) highlightColor else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun MenuDivider(isVertical: Boolean) {
    if (isVertical) {
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(1.dp)
                .background(Color(0xFFE2E8F0))
        )
    } else {
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(18.dp)
                .background(Color(0xFFE2E8F0))
        )
    }
}

@Composable
private fun ColorDot(
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (isSelected) color.copy(alpha = 0.22f) else Color.Transparent)
            .padding(2.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) Color(0xFF0F172A) else Color(0x22000000),
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
private fun GoodnotesLassoIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val loopPath = Path().apply {
            moveTo(w * 0.18f, h * 0.45f)
            cubicTo(w * 0.15f, h * 0.14f, w * 0.78f, h * 0.12f, w * 0.82f, h * 0.42f)
            cubicTo(w * 0.86f, h * 0.68f, w * 0.24f, h * 0.78f, w * 0.18f, h * 0.45f)
        }
        drawPath(
            path = loopPath,
            color = tint,
            style = Stroke(
                width = 1.8.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
            )
        )
        // Pointer arrow bottom-right
        val arrow = Path().apply {
            moveTo(w * 0.60f, h * 0.56f)
            lineTo(w * 0.90f, h * 0.72f)
            lineTo(w * 0.74f, h * 0.78f)
            lineTo(w * 0.68f, h * 0.92f)
            close()
        }
        drawPath(path = arrow, color = tint)
    }
}

@Composable
private fun GoodnotesPenCircleIcon(
    outlineTint: Color,
    accentTint: Color,
    isEraser: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (isEraser) {
            drawRoundRect(
                color = accentTint.copy(alpha = 0.25f),
                topLeft = Offset(w * 0.2f, h * 0.22f),
                size = androidx.compose.ui.geometry.Size(w * 0.6f, h * 0.56f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
            )
            drawRoundRect(
                color = outlineTint,
                topLeft = Offset(w * 0.2f, h * 0.22f),
                size = androidx.compose.ui.geometry.Size(w * 0.6f, h * 0.56f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
                style = Stroke(width = 1.7.dp.toPx())
            )
        } else {
            val body = Path().apply {
                moveTo(w * 0.68f, h * 0.14f)
                lineTo(w * 0.86f, h * 0.32f)
                lineTo(w * 0.38f, h * 0.80f)
                lineTo(w * 0.16f, h * 0.84f)
                lineTo(w * 0.20f, h * 0.62f)
                close()
            }
            drawPath(path = body, color = accentTint.copy(alpha = 0.28f))
            drawPath(
                path = body,
                color = outlineTint,
                style = Stroke(width = 1.7.dp.toPx(), join = StrokeJoin.Round)
            )
            // Squiggle under pen tip
            val squiggle = Path().apply {
                moveTo(w * 0.42f, h * 0.86f)
                cubicTo(w * 0.54f, h * 0.78f, w * 0.62f, h * 0.94f, w * 0.78f, h * 0.84f)
            }
            drawPath(
                path = squiggle,
                color = outlineTint,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}
