package com.lernspace.app.ui.workspace.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.lernspace.app.core.audio.NoteAudioController
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.local.EraserMode
import com.lernspace.app.data.local.ShapeSnapSensitivity
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.LernspaceDark
import com.lernspace.app.ui.workspace.model.GeometricShapeType
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.ui.workspace.model.NoteTool
import com.lernspace.app.ui.workspace.model.NoteUiModel
import com.lernspace.app.ui.workspace.model.PaperColor
import com.lernspace.app.ui.workspace.model.PaperStyle
import com.lernspace.app.ui.workspace.model.PenBrushType
import kotlin.math.roundToInt


val GoodnotesTabBarBlue = Color(0xFFF3F4F6)
val GoodnotesNavBarBlue = Color(0xFFFFFFFF)
private val NotabilityBarOutline = Color(0xFFE2E8F0)
private val NotabilityBarIcon = Color(0xFF334155)
private val NotabilityBarText = Color(0xFF0F172A)
private val NotabilityBarMuted = Color(0xFF64748B)
private val NotabilityActivePillBg = Color(0xFFEFF6FF)
private val NotabilityActivePillBorder = Color(0xFFBFDBFE)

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
    onTabDragStart: (NoteUiModel, Offset) -> Unit = { _, _ -> },
    onTabDrag: (Offset) -> Unit = {},
    onTabDragEnd: () -> Unit = {},
    onTabDragCancel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        color = GoodnotesTabBarBlue,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.statusBars
                        .union(WindowInsets.captionBar)
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top)
                )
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
                    tint = NotabilityBarIcon,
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
                        tabKey = tabNote.id,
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
                        onDragStart = { windowPos -> onTabDragStart(tabNote, windowPos) },
                        onDrag = onTabDrag,
                        onDragEnd = onTabDragEnd,
                        onDragCancel = onTabDragCancel,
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
                        tint = NotabilityBarIcon,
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
                        color = AccentBlue,
                        strokeWidth = 1.5.dp,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "Menyimpan...",
                        color = NotabilityBarIcon,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = "Tersimpan",
                        tint = NotabilityBarMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Tersimpan",
                        color = NotabilityBarMuted,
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
    tabKey: String,
    title: String,
    isActive: Boolean,
    isSplitTab: Boolean = false,
    showDropdown: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
    onDragStart: (Offset) -> Unit = {},
    onDrag: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var tabWindowPos by remember { mutableStateOf(Offset.Zero) }
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    val tabShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
    Surface(
        color = if (isActive) GoodnotesNavBarBlue else Color.Transparent,
        shape = tabShape,
        shadowElevation = 0.dp,
        modifier = modifier
            .height(34.dp)
            .onGloballyPositioned { coords ->
                tabWindowPos = coords.positionInWindow()
            }
            .clip(tabShape)
            .pointerInput(tabKey) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestOnDragStart(tabWindowPos + localOffset)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        latestOnDrag(dragAmount)
                    },
                    onDragEnd = { latestOnDragEnd() },
                    onDragCancel = { latestOnDragCancel() }
                )
            }
            .then(
                if (isActive) {
                    Modifier.drawBehind {
                        val strokePx = 1.dp.toPx()
                        val half = strokePx / 2f
                        val r = 8.dp.toPx()
                        val borderPath = Path().apply {
                            moveTo(half, size.height)
                            lineTo(half, r)
                            arcTo(
                                rect = Rect(half, half, r * 2f - half, r * 2f - half),
                                startAngleDegrees = 180f,
                                sweepAngleDegrees = 90f,
                                forceMoveTo = false
                            )
                            lineTo(size.width - r, half)
                            arcTo(
                                rect = Rect(size.width - r * 2f + half, half, size.width - half, r * 2f - half),
                                startAngleDegrees = 270f,
                                sweepAngleDegrees = 90f,
                                forceMoveTo = false
                            )
                            lineTo(size.width - half, size.height)
                        }
                        drawPath(
                            path = borderPath,
                            color = NotabilityBarOutline,
                            style = Stroke(width = strokePx)
                        )
                    }
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isSplitTab) {
                    Icon(
                        imageVector = Icons.Filled.VerticalSplit,
                        contentDescription = "Split Screen Tab",
                        tint = if (isActive) NotabilityBarIcon else NotabilityBarMuted,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = title,
                    color = if (isActive) NotabilityBarText else NotabilityBarMuted,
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
                        tint = NotabilityBarIcon,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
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
                    tint = if (isActive) NotabilityBarIcon else NotabilityBarMuted,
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
    isSecondBrainOpen: Boolean = false,
    onOpenSecondBrain: () -> Unit = {},
    onPartialScreenshot: () -> Unit = {},
    isBrowserOpen: Boolean = false,
    onToggleBrowser: () -> Unit = {},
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
    isGraphOpen: Boolean = false,
    onOpenGraph: () -> Unit,
    isElementsOpen: Boolean = false,
    onOpenElementsLibrary: () -> Unit = {},
    isRulerVisible: Boolean = false,
    onToggleRuler: () -> Unit = {},
    onTriggerCheatSheet: () -> Unit,
    isAudioRecording: Boolean = false,
    audioRecordingElapsedMs: Long = 0L,
    hasAudioRecording: Boolean = false,
    isAudioBarOpen: Boolean,
    onToggleAudioBar: () -> Unit,
    inlineAudioPlayerContent: (@Composable () -> Unit)? = null,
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
    leftPaperColor: PaperColor = PaperColor.SOFT_WHITE,
    leftPaperLineSpacing: Float = 60f,
    onLeftChangePaperStyle: (PaperStyle) -> Unit,
    onLeftChangePaperColor: (PaperColor) -> Unit = {},
    onLeftChangePaperLineSpacing: (Float) -> Unit = {},
    onEditNoteInfo: () -> Unit,
    onClearAll: () -> Unit,
    currentPage: Int = 1,
    totalPages: Int = 1,
    isCurrentPageBookmarked: Boolean = false,
    onToggleBookmark: () -> Unit = {},
    onDuplicatePage: () -> Unit = {},
    canDeletePage: Boolean = false,
    onDeletePage: () -> Unit = {},
    docToolbarContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showOverflowTools by remember { mutableStateOf(false) }
    var showAccessoriesMenu by remember { mutableStateOf(false) }
    var showAddPageMenu by remember { mutableStateOf(false) }
    var showPaperStyleMenu by remember { mutableStateOf(false) }
    var showLineSpacingMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    Surface(
        color = GoodnotesNavBarBlue,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // ── LEFT SECTION: Page/Canvas & Reference Panels (Sidebar, Add Page / Paper Style, Handbook, Browser) ──
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isDocMode && leftCanvasType != NoteCanvasType.INFINITE_SCRATCHPAD) {
                    NavBarIconButton(
                        painter = painterResource(R.drawable.ic_fn_sidebar),
                        contentDescription = "Sidebar Halaman",
                        isActive = isPageSidebarOpen,
                        onClick = onTogglePageSidebar
                    )
                }

                // Add Page (with Before / After / End dropdown)
                if (canAddPage) {
                    Box {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (showAddPageMenu) NotabilityActivePillBg else Color.Transparent)
                                .then(
                                    if (showAddPageMenu) Modifier.border(1.dp, NotabilityActivePillBorder, CircleShape)
                                    else Modifier
                                )
                                .clickable { showAddPageMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_fn_add_document),
                                contentDescription = "Tambah Halaman",
                                tint = if (showAddPageMenu) AccentBlue else NotabilityBarIcon,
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

                // Paper Style Picker (Scratchpad mode)
                if (leftCanvasType == NoteCanvasType.INFINITE_SCRATCHPAD) {
                    Box {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (showPaperStyleMenu) NotabilityActivePillBg else Color.Transparent)
                                .then(
                                    if (showPaperStyleMenu) Modifier.border(1.dp, NotabilityActivePillBorder, CircleShape)
                                    else Modifier
                                )
                                .clickable { showPaperStyleMenu = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GridOn,
                                contentDescription = "Tipe Kertas Scratchpad",
                                tint = if (showPaperStyleMenu) AccentBlue else NotabilityBarIcon,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showPaperStyleMenu,
                            onDismissRequest = { showPaperStyleMenu = false },
                            containerColor = Color.White
                        ) {
                            Text(
                                text = "Jenis Kertas Scratchpad",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF64748B),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                            PaperStyle.values().forEach { style ->
                                val isSelected = style == leftPaperStyle
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = style.displayName,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSelected) AccentBlue else LernspaceDark
                                        )
                                    },
                                    trailingIcon = {
                                        if (isSelected) {
                                            Icon(Icons.Filled.Check, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                                        }
                                    },
                                    onClick = {
                                        onLeftChangePaperStyle(style)
                                    }
                                )
                            }
                            HorizontalDivider(color = Color(0xFFE2E8F0), modifier = Modifier.padding(vertical = 4.dp))
                            PaperColorControlSection(
                                paperColor = leftPaperColor,
                                onPaperColorChange = onLeftChangePaperColor
                            )
                            if (leftPaperStyle != PaperStyle.BLANK) {
                                HorizontalDivider(color = Color(0xFFE2E8F0), modifier = Modifier.padding(vertical = 4.dp))
                                LineSpacingControlSection(
                                    spacing = leftPaperLineSpacing,
                                    onSpacingChange = onLeftChangePaperLineSpacing
                                )
                            }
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

                // Study Browser
                NavBarIconButton(
                    icon = Icons.Filled.Language,
                    contentDescription = "Study Browser",
                    isActive = isBrowserOpen,
                    onClick = onToggleBrowser
                )
            }

            // ── MIDDLE SECTION: Scrollable Tool Strip (never overlaps when split-screened) ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                if (isDocMode) {
                    AnimatedContent(
                        targetState = isReadOnlyMode,
                        transitionSpec = {
                            (slideInVertically(tween(200)) { -it / 2 } + fadeIn(tween(180)))
                                .togetherWith(slideOutVertically(tween(160)) { -it / 2 } + fadeOut(tween(140)))
                        },
                        label = "doc_nav_toolbar"
                    ) { readOnly ->
                        if (readOnly) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = onToggleReadOnlyMode)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = Color(0xFF475569),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Mode Baca · Ketuk untuk Edit",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF334155)
                                    )
                                }
                            }
                        } else {
                            docToolbarContent?.invoke()
                        }
                    }
                } else if (!isReadOnlyMode) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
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
                            .background(NotabilityBarOutline)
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
                        val writingActiveRes = if (activeTool == NoteTool.HIGHLIGHTER) {
                            R.drawable.ic_tool_highlighter_color
                        } else {
                            R.drawable.ic_tool_pen_color
                        }
                        AnimatedToolIcon(
                            active = isWritingToolActive,
                            activeRes = writingActiveRes,
                            inactiveRes = R.drawable.ic_tool_pen_outline,
                            contentDescription = "Alat Tulis",
                            inactiveTint = tint,
                            size = 31.dp
                        )
                    }

                    // 4. Eraser Tool
                    NavBarToolButton(
                        isSelected = activeTool == NoteTool.ERASER,
                        onClick = { onSelectTool(NoteTool.ERASER) }
                    ) { tint ->
                        AnimatedToolIcon(
                            active = activeTool == NoteTool.ERASER,
                            activeRes = R.drawable.ic_tool_eraser_color,
                            inactiveRes = R.drawable.ic_tool_eraser_outline,
                            contentDescription = "Eraser",
                            inactiveTint = tint,
                            size = 31.dp
                        )
                    }

                    // 5. Text Box [T]
                    NavBarToolButton(
                        isSelected = activeTool == NoteTool.TEXT,
                        onClick = { onSelectTool(NoteTool.TEXT) }
                    ) { tint ->
                        AnimatedToolIcon(
                            active = activeTool == NoteTool.TEXT,
                            activeRes = R.drawable.ic_tool_textbox_color,
                            inactiveRes = R.drawable.ic_tool_textbox_outline,
                            contentDescription = "Text Box",
                            inactiveTint = tint,
                            size = 31.dp
                        )
                    }

                    // 5b. Sticky Note
                    NavBarToolButton(
                        isSelected = activeTool == NoteTool.STICKY_NOTE,
                        onClick = onAddStickyNote
                    ) { tint ->
                        AnimatedToolIcon(
                            active = activeTool == NoteTool.STICKY_NOTE,
                            activeRes = R.drawable.ic_tool_sticky_note_color,
                            inactiveRes = R.drawable.ic_tool_sticky_note_outline,
                            contentDescription = "Sticky Note",
                            inactiveTint = tint,
                            size = 30.dp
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
                        AnimatedToolIcon(
                            active = activeTool == NoteTool.IMAGE,
                            activeRes = R.drawable.ic_tool_image_color,
                            inactiveRes = R.drawable.ic_tool_image_outline,
                            contentDescription = "Add Image",
                            inactiveTint = tint,
                            size = 31.dp
                        )
                    }

                    // 7. Shapes
                    NavBarToolButton(
                        isSelected = activeTool == NoteTool.SHAPE,
                        onClick = { onSelectTool(NoteTool.SHAPE) }
                    ) { tint ->
                        AnimatedToolIcon(
                            active = activeTool == NoteTool.SHAPE,
                            activeRes = R.drawable.ic_tool_shapes_color,
                            inactiveRes = R.drawable.ic_tool_shapes_outline,
                            contentDescription = "Shapes",
                            inactiveTint = tint,
                            size = 31.dp
                        )
                    }

                    // 8. Interactive Graph
                    NavBarToolButton(
                        isSelected = isGraphOpen,
                        onClick = onOpenGraph
                    ) { tint ->
                        AnimatedToolIcon(
                            active = isGraphOpen,
                            activeRes = R.drawable.ic_tool_graph_color,
                            inactiveRes = R.drawable.ic_tool_graph_outline,
                            contentDescription = "Grafik Fungsi Interaktif",
                            inactiveTint = tint,
                            size = 31.dp
                        )
                    }

                    // 8b. Elements & Stamps Library
                    NavBarToolButton(
                        isSelected = isElementsOpen,
                        onClick = onOpenElementsLibrary
                    ) { tint ->
                        AnimatedToolIcon(
                            active = isElementsOpen,
                            activeRes = R.drawable.ic_tool_elements_color,
                            inactiveRes = R.drawable.ic_tool_elements_outline,
                            contentDescription = "Elements & Stamps",
                            inactiveTint = tint,
                            size = 31.dp
                        )
                    }

                    // 8c. Interactive Ruler & Protractor
                    NavBarToolButton(
                        isSelected = isRulerVisible,
                        onClick = onToggleRuler
                    ) { tint ->
                        AnimatedToolIcon(
                            active = isRulerVisible,
                            activeRes = R.drawable.ic_tool_ruler_color,
                            inactiveRes = R.drawable.ic_tool_ruler_outline,
                            contentDescription = "Penggaris & Busur",
                            inactiveTint = tint,
                            size = 31.dp
                        )
                    }

                    // Subtle vertical divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(22.dp)
                            .background(NotabilityBarOutline)
                    )

                    // 9. Audio Lecture Toggle / Inline Recording Indicator
                    AnimatedContent(
                        targetState = isAudioRecording,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.9f, animationSpec = tween(180)))
                                .togetherWith(fadeOut(tween(130)))
                        },
                        label = "MicRecordingMorph"
                    ) { recording ->
                        if (recording) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFFEC4899).copy(alpha = 0.08f))
                                    .clickable(onClick = onToggleAudioBar)
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .border(1.5.dp, Color(0xFFEC4899), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(Color(0xFFEC4899))
                                    )
                                }
                                Text(
                                    text = NoteAudioController.formatDuration(audioRecordingElapsedMs),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFEC4899)
                                )
                            }
                        } else {
                            NavBarToolButton(
                                isSelected = isAudioBarOpen && hasAudioRecording,
                                onClick = onToggleAudioBar
                            ) { tint ->
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = "Audio Lecture",
                                    tint = tint,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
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
                    }
                }
            }

            // ── RIGHT SECTION: Mimo AI, Share & Export, More (...) ──
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Partial Screenshot (Snip anything visible)
                NavBarIconButton(
                    icon = Icons.Filled.Crop,
                    contentDescription = "Partial Screenshot",
                    isActive = false,
                    onClick = onPartialScreenshot
                )

                // Second Brain (Note Network & Backlinks)
                NavBarIconButton(
                    icon = Icons.Filled.Hub,
                    contentDescription = "Second Brain & Network",
                    isActive = isSecondBrainOpen,
                    onClick = onOpenSecondBrain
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
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentBlue)
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_export),
                            contentDescription = "Share & Export PDF",
                            tint = NotabilityBarIcon,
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
                            .background(if (showMoreMenu) NotabilityActivePillBg else Color.Transparent)
                            .then(
                                if (showMoreMenu) Modifier.border(1.dp, NotabilityActivePillBorder, CircleShape)
                                else Modifier
                            )
                            .clickable { showMoreMenu = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_more),
                            contentDescription = "Menu Lainnya",
                            tint = if (showMoreMenu) AccentBlue else NotabilityBarIcon,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                        containerColor = Color.White
                    ) {
                        if (!isDocMode) {
                            if (leftCanvasType != NoteCanvasType.INFINITE_SCRATCHPAD) {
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
                            } else {
                                Text(
                                    text = "Scratchpad",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF64748B),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "Tipe Kertas: ${leftPaperStyle.displayName}",
                                            fontSize = 13.sp,
                                            color = LernspaceDark
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.GridOn,
                                            contentDescription = "Tipe Kertas",
                                            tint = AccentBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        showPaperStyleMenu = true
                                    }
                                )
                            }
                            if (leftCanvasType != NoteCanvasType.INFINITE_SCRATCHPAD &&
                                leftCanvasType != NoteCanvasType.PDF_DOCUMENT
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        val desc = if (leftPaperStyle != PaperStyle.BLANK) {
                                            "${leftPaperColor.displayName} · ${leftPaperLineSpacing.toInt()}dp"
                                        } else {
                                            leftPaperColor.displayName
                                        }
                                        Text(
                                            "Warna & Spasi Kertas ($desc)",
                                            fontSize = 13.sp,
                                            color = LernspaceDark
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.FormatLineSpacing,
                                            contentDescription = "Warna & Spasi Kertas",
                                            tint = AccentBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        showLineSpacingMenu = true
                                    }
                                )
                            }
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
                                com.lernspace.app.ui.components.LernspaceSwitch(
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
                                    com.lernspace.app.ui.components.LernspaceSwitch(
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

                    DropdownMenu(
                        expanded = showLineSpacingMenu,
                        onDismissRequest = { showLineSpacingMenu = false },
                        containerColor = Color.White
                    ) {
                        PaperColorControlSection(
                            paperColor = leftPaperColor,
                            onPaperColorChange = onLeftChangePaperColor
                        )
                        if (leftPaperStyle != PaperStyle.BLANK) {
                            HorizontalDivider(color = Color(0xFFE2E8F0), modifier = Modifier.padding(vertical = 4.dp))
                            LineSpacingControlSection(
                                spacing = leftPaperLineSpacing,
                                onSpacingChange = onLeftChangePaperLineSpacing
                            )
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = isAudioBarOpen && !isAudioRecording && hasAudioRecording && inlineAudioPlayerContent != null,
            enter = expandVertically(animationSpec = tween(200)) + fadeIn(tween(180)),
            exit = shrinkVertically(animationSpec = tween(170)) + fadeOut(tween(140))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                inlineAudioPlayerContent?.invoke()
            }
        }
        HorizontalDivider(thickness = 1.dp, color = NotabilityBarOutline)
        }
    }
}

@Composable
private fun PaperColorControlSection(
    paperColor: PaperColor,
    onPaperColorChange: (PaperColor) -> Unit
) {
    Column(
        modifier = Modifier
            .width(236.dp)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Warna Kertas",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF64748B)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PaperColor.values().forEach { option ->
                val isSelected = option == paperColor
                val swatchColor = if (option == PaperColor.WARM_CREAM) Color(0xFFFDF8EC) else Color(0xFFFCFCFD)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) AccentBlue.copy(alpha = 0.12f) else Color(0xFFF1F5F9),
                    border = BorderStroke(1.dp, if (isSelected) AccentBlue else Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onPaperColorChange(option) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(1.dp, Color(0xFFCBD5E1), CircleShape)
                        )
                        Text(
                            text = option.displayName,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) AccentBlue else LernspaceDark,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LineSpacingControlSection(
    spacing: Float,
    onSpacingChange: (Float) -> Unit
) {
    val presets = listOf(
        "Rapat" to 44f,
        "Normal" to 60f,
        "Lebar" to 80f
    )
    Column(
        modifier = Modifier
            .width(236.dp)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Spasi Garis / Grid",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF64748B)
            )
            Text(
                text = "${spacing.toInt()}dp",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = AccentBlue
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { (label, presetValue) ->
                val isSelected = kotlin.math.abs(spacing - presetValue) < 3f
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) AccentBlue.copy(alpha = 0.12f) else Color(0xFFF1F5F9),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) AccentBlue else Color(0xFFE2E8F0)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSpacingChange(presetValue) }
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) AccentBlue else LernspaceDark
                        )
                    }
                }
            }
        }

        Slider(
            value = spacing.coerceIn(36f, 96f),
            onValueChange = onSpacingChange,
            valueRange = 36f..96f,
            colors = SliderDefaults.colors(
                thumbColor = AccentBlue,
                activeTrackColor = AccentBlue,
                inactiveTrackColor = Color(0xFFE2E8F0)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        )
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
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) NotabilityActivePillBg else Color.Transparent)
            .then(
                if (isActive) Modifier.border(1.dp, NotabilityActivePillBorder, RoundedCornerShape(8.dp))
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isActive) AccentBlue else NotabilityBarIcon,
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
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) NotabilityActivePillBg else Color.Transparent)
            .then(
                if (isActive) Modifier.border(1.dp, NotabilityActivePillBorder, RoundedCornerShape(8.dp))
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = if (isActive) AccentBlue else NotabilityBarIcon,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
internal fun AnimatedToolIcon(
    active: Boolean,
    activeRes: Int,
    inactiveRes: Int,
    contentDescription: String,
    inactiveTint: Color,
    size: Dp,
    activeTint: Color = Color.Unspecified
) {
    AnimatedContent(
        targetState = Pair(active, if (active) activeRes else inactiveRes),
        transitionSpec = {
            (fadeIn(tween(300)) + scaleIn(initialScale = 0.82f, animationSpec = tween(300)))
                .togetherWith(
                    fadeOut(tween(240)) + scaleOut(targetScale = 0.82f, animationSpec = tween(240))
                )
        },
        label = "ToolIconTransition"
    ) { (isActive, resId) ->
        Icon(
            painter = painterResource(resId),
            contentDescription = contentDescription,
            tint = if (isActive) activeTint else inactiveTint,
            modifier = Modifier.size(size)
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
        color = Color.Transparent,
        border = null,
        shadowElevation = 0.dp,
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content(if (isSelected) AccentBlue else NotabilityBarIcon)
        }
    }
}
