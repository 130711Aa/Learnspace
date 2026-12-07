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
                                text = { Text("Go to Page", fontSize = 13.sp, color = LernspaceDark) },
                                leadingIcon = {
                                    Icon(Icons.Filled.ArrowForward, null, tint = LernspaceDark, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    Text(
                                        text = "$currentPage of $totalPages",
                                        fontSize = 11.5.sp,
                                        color = Color(0xFF64748B)
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenSearch()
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
    val showToolPill = activeTool == NoteTool.PEN ||
        activeTool == NoteTool.HIGHLIGHTER ||
        activeTool == NoteTool.ERASER ||
        activeTool == NoteTool.SHAPE
    val isRightDockOccupied = showToolPill && effectiveDock == ActiveToolDockPosition.RIGHT
    LaunchedEffect(isRightDockOccupied) {
        onRightDockOccupiedChange(isRightDockOccupied)
    }
    LaunchedEffect(activeTool) {
        showDetailConfig = false
        showColorPicker = false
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

        if (showToolPill) Box(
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

            val verticalTopAnchorDp = with(density) { -(pillSize.height.toDp() - 24.dp).coerceAtLeast(0.dp) }
            val colorPopoverOffset = when (dockPosition) {
                ActiveToolDockPosition.LEFT -> DpOffset(52.dp, verticalTopAnchorDp)
                ActiveToolDockPosition.RIGHT -> DpOffset((-278).dp, verticalTopAnchorDp)
                ActiveToolDockPosition.BOTTOM -> DpOffset(0.dp, (-10).dp)
                ActiveToolDockPosition.TOP -> DpOffset(0.dp, 10.dp)
            }
            val detailPopoverOffset = when (dockPosition) {
                ActiveToolDockPosition.LEFT -> DpOffset(52.dp, verticalTopAnchorDp)
                ActiveToolDockPosition.RIGHT -> DpOffset((-324).dp, verticalTopAnchorDp)
                ActiveToolDockPosition.BOTTOM -> DpOffset(0.dp, (-10).dp)
                ActiveToolDockPosition.TOP -> DpOffset(0.dp, 10.dp)
            }

            // Color Picker Popover (triggered by dashed + button)
            DropdownMenu(
                expanded = showColorPicker,
                onDismissRequest = { showColorPicker = false },
                offset = colorPopoverOffset,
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

            // Detail Config Popover (triggered by tapping active sub-tool or Eraser mode pill)
            DropdownMenu(
                expanded = showDetailConfig,
                onDismissRequest = { showDetailConfig = false },
                offset = detailPopoverOffset,
                shape = RoundedCornerShape(14.dp),
                containerColor = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .width(256.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when (activeTool) {
                            NoteTool.ERASER -> "Stroke Type"
                            NoteTool.HIGHLIGHTER -> "Highlighter"
                            NoteTool.SHAPE -> "Shapes & Stroke"
                            else -> if (penBrushType == PenBrushType.PRESSURE_PEN) "Fountain Pen" else "Ballpoint / Marker"
                        },
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )

                    when (activeTool) {
                        NoteTool.ERASER -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    EraserMode.PIXEL to "Standard\nEraser",
                                    EraserMode.STROKE to "Stroke\nEraser"
                                ).forEach { (mode, label) ->
                                    val selected = eraserMode == mode
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) AccentBlue.copy(alpha = 0.12f) else Color(0xFFF8FAFC),
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) AccentBlue else Color(0xFFE2E8F0)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { onSelectEraserMode(mode) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_fn_eraser),
                                                contentDescription = label,
                                                tint = if (selected) AccentBlue else Color(0xFF475569),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (selected) AccentBlue else LernspaceDark,
                                                lineHeight = 14.sp
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = eraserMode.description,
                                fontSize = 11.sp,
                                color = Color(0xFF64748B),
                                lineHeight = 14.sp
                            )
                            HorizontalDivider(color = Color(0xFFE2E8F0))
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
                            // Live Highlighter Stroke Curve Preview
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF8FAFC)),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .padding(horizontal = 18.dp)
                                ) {
                                    val path = Path().apply {
                                        moveTo(0f, size.height * 0.55f)
                                        cubicTo(
                                            size.width * 0.30f, 0f,
                                            size.width * 0.65f, size.height,
                                            size.width, size.height * 0.45f
                                        )
                                    }
                                    drawPath(
                                        path = path,
                                        color = highlighterColor.copy(alpha = 0.6f),
                                        style = Stroke(
                                            width = (highlighterThickness * 0.45f).coerceIn(5f, 22f),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                            }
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
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                            val drawHoldEnabled = AppSettingsManager.shapeSensitivity != ShapeSnapSensitivity.OFF
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Draw in a Straight Line", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LernspaceDark)
                                Switch(
                                    checked = drawHoldEnabled,
                                    onCheckedChange = { enabled ->
                                        AppSettingsManager.updateShapeSensitivity(
                                            if (enabled) ShapeSnapSensitivity.NORMAL else ShapeSnapSensitivity.OFF
                                        )
                                    }
                                )
                            }
                        }

                        else -> {
                            // Live Pen Stroke Curve Preview
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF8FAFC)),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .padding(horizontal = 18.dp)
                                ) {
                                    val path = Path().apply {
                                        moveTo(0f, size.height * 0.55f)
                                        cubicTo(
                                            size.width * 0.30f, 0f,
                                            size.width * 0.65f, size.height,
                                            size.width, size.height * 0.45f
                                        )
                                    }
                                    drawPath(
                                        path = path,
                                        color = penColor,
                                        style = Stroke(
                                            width = (penThickness * 1.1f).coerceIn(2f, 16f),
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round
                                        )
                                    )
                                }
                            }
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
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                            val drawHoldEnabled = AppSettingsManager.shapeSensitivity != ShapeSnapSensitivity.OFF
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Draw and Hold", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LernspaceDark)
                                Switch(
                                    checked = drawHoldEnabled,
                                    onCheckedChange = { enabled ->
                                        AppSettingsManager.updateShapeSensitivity(
                                            if (enabled) ShapeSnapSensitivity.NORMAL else ShapeSnapSensitivity.OFF
                                        )
                                    }
                                )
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

    when (activeTool) {
        NoteTool.ERASER -> {
            // Mode Pill (tap to open Eraser Type Popover: Standard vs Stroke)
            if (isVertical) {
                Box(
                    modifier = Modifier
                        .width(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (showDetailConfig) AccentBlue.copy(alpha = 0.14f) else Color(0xFFF1F5F9))
                        .clickable(onClick = onToggleDetailConfig)
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_eraser),
                            contentDescription = "Tipe Penghapus",
                            tint = if (showDetailConfig) AccentBlue else Color(0xFF1E293B),
                            modifier = Modifier.size(16.dp)
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Pengaturan Penghapus",
                            tint = if (showDetailConfig) AccentBlue else Color(0xFF64748B),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (showDetailConfig) AccentBlue.copy(alpha = 0.14f) else Color(0xFFF1F5F9),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleDetailConfig)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_eraser),
                            contentDescription = "Tipe Penghapus",
                            tint = if (showDetailConfig) AccentBlue else Color(0xFF1E293B),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (eraserMode == EraserMode.STROKE) "Stroke" else "Standard",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (showDetailConfig) AccentBlue else Color(0xFF1E293B)
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = if (showDetailConfig) AccentBlue else Color(0xFF64748B),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            MenuDivider(isVertical = isVertical)

            // 3 Eraser Size Circles
            listOf(18f to 14.dp, 32f to 20.dp, 54f to 26.dp).forEach { (size, circleDp) ->
                val isNear = kotlin.math.abs(eraserRadius - size) < 8f
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable { onSelectEraserRadius(size) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(circleDp)
                            .clip(CircleShape)
                            .background(Color(0xFFE2E8F0).copy(alpha = 0.7f))
                            .border(
                                width = if (isNear) 2.dp else 1.dp,
                                color = if (isNear) AccentBlue else Color(0xFF94A3B8),
                                shape = CircleShape
                            )
                    )
                }
            }
        }

        NoteTool.SHAPE -> {
            // 5 Shape Type Buttons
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

            // 3 Thickness Presets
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

            penColorPresets.take(3).forEach { color ->
                val selected = penColor == color
                ColorDot(
                    color = color,
                    isSelected = selected,
                    onClick = {
                        if (selected) onToggleColorPicker() else onSelectPenColor(color)
                    }
                )
            }

            CustomColorPlusButton(onClick = onToggleColorPicker)

            MenuDivider(isVertical = isVertical)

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
                    contentDescription = "Pengaturan Shapes",
                    tint = if (showDetailConfig) AccentBlue else Color(0xFF475569),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        else -> {
            // Pen / Highlighter Sub-Tools (tap inactive to switch, tap active again to open Settings Popover)
            val isFountainActive = activeTool == NoteTool.PEN && penBrushType == PenBrushType.PRESSURE_PEN
            val isMarkerActive = activeTool == NoteTool.PEN && penBrushType == PenBrushType.MARKER
            val isHighlighterActive = activeTool == NoteTool.HIGHLIGHTER
            val effectivePenIconTint = if (penColor.luminance() > 0.85f) Color(0xFF0F172A) else penColor
            val effectivePenHighlight = if (penColor.luminance() > 0.85f) Color(0xFFE2E8F0) else penColor.copy(alpha = 0.14f)

            QuickToolPillButton(
                isSelected = isFountainActive,
                highlightColor = effectivePenHighlight,
                showChevron = isFountainActive,
                onClick = {
                    if (isFountainActive) {
                        onToggleDetailConfig()
                    } else {
                        onSelectTool(NoteTool.PEN)
                        onSelectPenBrushType(PenBrushType.PRESSURE_PEN)
                    }
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_fn_pen_nib),
                    contentDescription = "Fountain Pen",
                    tint = if (isFountainActive) effectivePenIconTint else Color(0xFF475569),
                    modifier = Modifier.size(16.dp)
                )
            }

            QuickToolPillButton(
                isSelected = isMarkerActive,
                highlightColor = effectivePenHighlight,
                showChevron = isMarkerActive,
                onClick = {
                    if (isMarkerActive) {
                        onToggleDetailConfig()
                    } else {
                        onSelectTool(NoteTool.PEN)
                        onSelectPenBrushType(PenBrushType.MARKER)
                    }
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_fn_pencil),
                    contentDescription = "Ballpoint / Marker",
                    tint = if (isMarkerActive) effectivePenIconTint else Color(0xFF475569),
                    modifier = Modifier.size(16.dp)
                )
            }

            QuickToolPillButton(
                isSelected = isHighlighterActive,
                highlightColor = Color(0xFFFEF3C7),
                showChevron = isHighlighterActive,
                onClick = {
                    if (isHighlighterActive) {
                        onToggleDetailConfig()
                    } else {
                        onSelectTool(NoteTool.HIGHLIGHTER)
                    }
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_fn_highlighter),
                    contentDescription = "Highlighter",
                    tint = if (isHighlighterActive) Color(0xFFB45309) else Color(0xFF475569),
                    modifier = Modifier.size(16.dp)
                )
            }

            MenuDivider(isVertical = isVertical)

            if (isHighlighterActive) {
                // 3 Highlighter Circle Thickness Presets
                listOf(16f to 8.dp, 28f to 13.dp, 44f to 18.dp).forEach { (size, dotDp) ->
                    val isNear = kotlin.math.abs(highlighterThickness - size) < 6f
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isNear) Color(0xFFE2E8F0) else Color.Transparent)
                            .clickable { onSelectHighlighterThickness(size) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(dotDp)
                                .clip(CircleShape)
                                .background(highlighterColor.copy(alpha = 0.85f))
                        )
                    }
                }

                MenuDivider(isVertical = isVertical)

                highlighterColorPresets.take(4).forEach { color ->
                    val selected = highlighterColor == color
                    ColorDot(
                        color = color,
                        isSelected = selected,
                        onClick = {
                            if (selected) onToggleColorPicker() else onSelectHighlighterColor(color)
                        }
                    )
                }
            } else {
                // 3 Pen Line Thickness Presets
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

                penColorPresets.take(4).forEach { color ->
                    val selected = penColor == color
                    ColorDot(
                        color = color,
                        isSelected = selected,
                        onClick = {
                            if (selected) onToggleColorPicker() else onSelectPenColor(color)
                        }
                    )
                }
            }

            CustomColorPlusButton(onClick = onToggleColorPicker)
        }
    }
}

@Composable
private fun CustomColorPlusButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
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

@Composable
private fun QuickToolPillButton(
    isSelected: Boolean,
    highlightColor: Color,
    showChevron: Boolean = false,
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
        if (showChevron) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Pengaturan",
                tint = Color(0xFF334155),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-1).dp)
                    .size(10.dp)
            )
        }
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
