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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.luminance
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
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.local.EraserMode
import com.lernspace.app.data.local.ShapeSnapSensitivity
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
    tabSplitTitles: Map<String, String> = emptyMap(),
    isSaving: Boolean = false,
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

            // Browser-style Document Tabs (scrollable so Save Indicator on the right is always visible)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                openTabs.forEach { tabNote ->
                    val isTabActive = tabNote.id == activeTabNoteId
                    val splitPartnerTitle = tabSplitTitles[tabNote.id]
                    val isSplitTab = splitPartnerTitle != null
                    val tabTitle = if (isSplitTab) {
                        "${tabNote.title.ifBlank { "My Document" }} | ${splitPartnerTitle!!.ifBlank { "Split" }}"
                    } else {
                        tabNote.title.ifBlank { "My Document" }
                    }
                    DocumentTabItem(
                        title = tabTitle,
                        isActive = isTabActive,
                        isSplitTab = isSplitTab,
                        showDropdown = isTabActive,
                        onClick = {
                            if (isTabActive) {
                                onOpenNoteInfo()
                            } else {
                                onSelectTab(tabNote)
                            }
                        },
                        onClose = { onCloseTab(tabNote) },
                        modifier = Modifier.width(if (isSplitTab) 220.dp else 176.dp)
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
            }

            // Compact Save Status Indicator (Menyimpan... / Tersimpan)
            Row(
                modifier = Modifier
                    .padding(bottom = 7.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = Color.White.copy(alpha = 0.85f),
                        strokeWidth = 1.5.dp,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "Menyimpan...",
                        color = Color.White.copy(alpha = 0.82f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = "Tersimpan",
                        tint = Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Tersimpan",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentTabItem(
    title: String,
    isActive: Boolean,
    isSplitTab: Boolean = false,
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
            if (isSplitTab) {
                Icon(
                    imageVector = Icons.Filled.VerticalSplit,
                    contentDescription = "Split Screen Tab",
                    tint = Color.White.copy(alpha = if (isActive) 0.9f else 0.65f),
                    modifier = Modifier.size(13.dp)
                )
            }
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

enum class AddPagePosition {
    BEFORE,
    AFTER,
    END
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
    isAiAssistantOpen: Boolean,
    onToggleAiAssistant: () -> Unit,
    isHandbookOpen: Boolean = false,
    onToggleHandbook: () -> Unit = {},
    isReadOnlyMode: Boolean,
    onToggleReadOnlyMode: () -> Unit,
    activeTool: NoteTool,
    onSelectTool: (NoteTool) -> Unit,
    onAddStickyNote: () -> Unit = {},
    penColor: Color,
    highlighterColor: Color,
    onPickImage: () -> Unit,
    onOpenGraph: () -> Unit,
    onOpenElementsLibrary: () -> Unit = {},
    isRulerVisible: Boolean = false,
    onToggleRuler: () -> Unit = {},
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
    onAddPageAt: (AddPagePosition) -> Unit = { onAddPage() },
    isExporting: Boolean,
    onExportPdf: () -> Unit,
    leftCanvasType: NoteCanvasType,
    leftPaperStyle: PaperStyle,
    onLeftChangePaperStyle: (PaperStyle) -> Unit,
    onEditNoteInfo: () -> Unit,
    onClearAll: () -> Unit,
    currentPage: Int = 1,
    totalPages: Int = 1,
    isCurrentPageBookmarked: Boolean = false,
    onToggleBookmark: () -> Unit = {},
    onDuplicatePage: () -> Unit = {},
    canDeletePage: Boolean = false,
    onDeletePage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showOverflowTools by remember { mutableStateOf(false) }
    var showAccessoriesMenu by remember { mutableStateOf(false) }
    var showAddPageMenu by remember { mutableStateOf(false) }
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

                    // 2. General Writing Tool (Fountain Pen, Ballpoint, Highlighter details in Active Tool Bar)
                    val isWritingToolActive = activeTool == NoteTool.PEN || activeTool == NoteTool.HIGHLIGHTER
                    NavBarToolButton(
                        isSelected = isWritingToolActive,
                        onClick = {
                            if (!isWritingToolActive) {
                                onSelectTool(NoteTool.PEN)
                            }
                        }
                    ) { tint ->
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_pencil_ruler),
                            contentDescription = "Alat Tulis",
                            tint = if (isWritingToolActive) Color(0xFF0F172A) else tint,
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

                    // 5b. Sticky Note
                    NavBarToolButton(
                        isSelected = false,
                        onClick = onAddStickyNote
                    ) { tint ->
                        Icon(
                            imageVector = Icons.Filled.StickyNote2,
                            contentDescription = "Sticky Note",
                            tint = tint,
                            modifier = Modifier.size(18.dp)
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

                    // 8b. Elements & Stamps Library
                    NavBarToolButton(
                        isSelected = false,
                        onClick = onOpenElementsLibrary
                    ) { tint ->
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = "Elements & Stamps",
                            tint = tint,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // 8c. Interactive Ruler & Protractor
                    NavBarToolButton(
                        isSelected = isRulerVisible,
                        onClick = onToggleRuler
                    ) { tint ->
                        Icon(
                            imageVector = Icons.Filled.Straighten,
                            contentDescription = "Penggaris & Busur",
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
                // Add Page (with Before / After / End dropdown)
                if (canAddPage) {
                    Box {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (showAddPageMenu) Color.White.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable { showAddPageMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_fn_add_document),
                                contentDescription = "Tambah Halaman",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showAddPageMenu,
                            onDismissRequest = { showAddPageMenu = false },
                            containerColor = Color.White
                        ) {
                            Text(
                                text = "Tambah Halaman",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF64748B),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                            DropdownMenuItem(
                                text = { Text("Sebelum halaman ini", fontSize = 13.sp, color = LernspaceDark) },
                                leadingIcon = {
                                    Icon(Icons.Filled.ArrowUpward, null, tint = AccentBlue, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showAddPageMenu = false
                                    onAddPageAt(AddPagePosition.BEFORE)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Sesudah halaman ini", fontSize = 13.sp, color = LernspaceDark) },
                                leadingIcon = {
                                    Icon(Icons.Filled.ArrowDownward, null, tint = AccentBlue, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showAddPageMenu = false
                                    onAddPageAt(AddPagePosition.AFTER)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Di halaman paling akhir", fontSize = 13.sp, color = LernspaceDark) },
                                leadingIcon = {
                                    Icon(Icons.Filled.VerticalAlignBottom, null, tint = AccentBlue, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showAddPageMenu = false
                                    onAddPageAt(AddPagePosition.END)
                                }
                            )
                        }
                    }
                }

                // Handbook (Periodic Table & Formulas)
                NavBarIconButton(
                    icon = Icons.Filled.AutoStories,
                    contentDescription = "Handbook",
                    isActive = isHandbookOpen,
                    onClick = onToggleHandbook
                )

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
                        if (!isDocMode) {
                            Text(
                                text = "Page $currentPage",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF64748B),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isCurrentPageBookmarked) "Bookmarked" else "Bookmark Page",
                                        fontSize = 13.sp,
                                        fontWeight = if (isCurrentPageBookmarked) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isCurrentPageBookmarked) AccentBlue else LernspaceDark
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_fn_bookmark),
                                        contentDescription = "Bookmark Page",
                                        tint = if (isCurrentPageBookmarked) AccentBlue else LernspaceDark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (isCurrentPageBookmarked) {
                                        Icon(Icons.Filled.Check, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                                    }
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onToggleBookmark()
                                }
                            )
                            if (canAddPage) {
                                DropdownMenuItem(
                                    text = { Text("Duplicate Page", fontSize = 13.sp, color = LernspaceDark) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.ContentCopy, null, tint = LernspaceDark, modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        onDuplicatePage()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Handbook & Periodic Table", fontSize = 13.sp, color = LernspaceDark) },
                                leadingIcon = {
                                    Icon(Icons.Filled.AutoStories, null, tint = AccentBlue, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    if (isHandbookOpen) {
                                        Icon(Icons.Filled.Check, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                                    }
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onToggleHandbook()
                                }
                            )

                            HorizontalDivider(color = Color(0xFFE2E8F0), modifier = Modifier.padding(vertical = 2.dp))
                            Text(
                                text = "Clear or Trash Page",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF64748B),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                            DropdownMenuItem(
                                text = { Text("Clear Page", fontSize = 13.sp, color = Color(0xFFDC2626)) },
                                leadingIcon = {
                                    Icon(Icons.Filled.DeleteSweep, null, tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onClearAll()
                                }
                            )
                            if (canDeletePage) {
                                DropdownMenuItem(
                                    text = { Text("Move to Trash", fontSize = 13.sp, color = Color(0xFFDC2626)) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.DeleteOutline, null, tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        onDeletePage()
                                    }
                                )
                            }
                            HorizontalDivider(color = Color(0xFFE2E8F0), modifier = Modifier.padding(vertical = 2.dp))
                        }

                        Text(
                            text = "Settings",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF64748B),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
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
                        DropdownMenuItem(
                            text = { Text("Read-Only Mode", fontSize = 13.sp, color = LernspaceDark) },
                            leadingIcon = {
                                Icon(Icons.Filled.Lock, null, tint = LernspaceDark, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                Switch(
                                    checked = isReadOnlyMode,
                                    onCheckedChange = {
                                        onToggleReadOnlyMode()
                                    }
                                )
                            },
                            onClick = {
                                onToggleReadOnlyMode()
                            }
                        )
                        if (!isDocMode) {
                            DropdownMenuItem(
                                text = { Text("Auto-Solve Matematika (=)", fontSize = 13.sp, color = LernspaceDark) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Calculate, null, tint = AccentBlue, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    Switch(
                                        checked = AppSettingsManager.isAutoMathNotesEnabled,
                                        onCheckedChange = { enabled ->
                                            AppSettingsManager.updateAutoMathNotes(enabled)
                                        }
                                    )
                                },
                                onClick = {
                                    AppSettingsManager.updateAutoMathNotes(!AppSettingsManager.isAutoMathNotesEnabled)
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
