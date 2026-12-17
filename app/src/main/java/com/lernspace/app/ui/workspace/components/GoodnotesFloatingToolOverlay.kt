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
import com.lernspace.app.ui.workspace.model.ConnectorEndpoint
import com.lernspace.app.ui.workspace.model.ConnectorLineType
import com.lernspace.app.ui.workspace.model.GeometricShapeType
import com.lernspace.app.ui.workspace.model.LassoMode
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.ui.workspace.model.NoteTool
import com.lernspace.app.ui.workspace.model.NoteUiModel
import com.lernspace.app.ui.workspace.model.PaperStyle
import com.lernspace.app.ui.workspace.model.PenBrushType
import com.lernspace.app.ui.workspace.model.PenStrokeStyle
import kotlin.math.roundToInt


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
    autoSelectPenAfterErase: Boolean = false,
    onToggleAutoSelectPenAfterErase: (Boolean) -> Unit = {},
    lassoMode: LassoMode = LassoMode.FREEHAND,
    onSelectLassoMode: (LassoMode) -> Unit = {},
    canUndo: Boolean,
    onUndo: () -> Unit,
    canRedo: Boolean,
    onRedo: () -> Unit,
    isPageSidebarOpen: Boolean = false,
    pageSidebarWidthDp: androidx.compose.ui.unit.Dp = 168.dp,
    onRightDockOccupiedChange: (Boolean) -> Unit = {},
    onBottomDockOccupiedChange: (Boolean) -> Unit = {},
    onDockPositionChange: (ActiveToolDockPosition) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var dockPosition by remember { mutableStateOf(ActiveToolDockPosition.TOP) }
    LaunchedEffect(dockPosition) {
        onDockPositionChange(dockPosition)
    }
    var isDragging by remember { mutableStateOf(false) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var pillSize by remember { mutableStateOf(IntSize.Zero) }
    var showDetailConfig by remember { mutableStateOf(false) }
    var showStrokeSettingsPopover by remember { mutableStateOf(false) }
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
    val leftSidebarClearancePx = with(density) {
        if (isPageSidebarOpen) (pageSidebarWidthDp + 22.dp).toPx() else 12.dp.toPx()
    }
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
        activeTool == NoteTool.SHAPE ||
        activeTool == NoteTool.LASSO
    val isRightDockOccupied = showToolPill && effectiveDock == ActiveToolDockPosition.RIGHT
    val isBottomDockOccupied = showToolPill && effectiveDock == ActiveToolDockPosition.BOTTOM
    LaunchedEffect(isRightDockOccupied) {
        onRightDockOccupiedChange(isRightDockOccupied)
    }
    LaunchedEffect(isBottomDockOccupied) {
        onBottomDockOccupiedChange(isBottomDockOccupied)
    }
    LaunchedEffect(activeTool) {
        showDetailConfig = false
        showStrokeSettingsPopover = false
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
                        .padding(start = if (isPageSidebarOpen) (pageSidebarWidthDp + 22.dp) else 12.dp)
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
                        lassoMode = lassoMode,
                        onSelectLassoMode = onSelectLassoMode,
                        showDetailConfig = showDetailConfig,
                        onToggleDetailConfig = {
                            showColorPicker = false
                            showStrokeSettingsPopover = false
                            showDetailConfig = !showDetailConfig
                        },
                        onToggleStrokeSettings = {
                            showColorPicker = false
                            showDetailConfig = false
                            showStrokeSettingsPopover = !showStrokeSettingsPopover
                        },
                        onToggleColorPicker = {
                            showDetailConfig = false
                            showStrokeSettingsPopover = false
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
                            else -> penBrushType.displayName
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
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
                                            AnimatedToolIcon(
                                                active = selected,
                                                activeRes = R.drawable.ic_tool_eraser_color,
                                                inactiveRes = R.drawable.ic_tool_eraser_outline,
                                                contentDescription = label,
                                                inactiveTint = Color(0xFF475569),
                                                size = 28.dp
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
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleAutoSelectPenAfterErase(!autoSelectPenAfterErase) }
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "Auto-Select Pen",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = LernspaceDark
                                    )
                                    Text(
                                        text = "Kembali ke pena setelah menghapus",
                                        fontSize = 10.5.sp,
                                        color = Color(0xFF64748B),
                                        lineHeight = 13.sp
                                    )
                                }
                                com.lernspace.app.ui.components.LernspaceSwitch(
                                    checked = autoSelectPenAfterErase,
                                    onCheckedChange = onToggleAutoSelectPenAfterErase
                                )
                            }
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
                                com.lernspace.app.ui.components.LernspaceSwitch(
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
                            val currentStrokeStyle = AppSettingsManager.penStrokeStyle
                            val tipSharpness = AppSettingsManager.penTipSharpness
                            val pressureSens = AppSettingsManager.penPressureSensitivity
                            val tipFlatness = AppSettingsManager.penTipFlatness

                            // Live Pen Stroke Curve Preview (reflects thickness, sharpness, style)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF8FAFC)),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .padding(horizontal = 22.dp)
                                ) {
                                    val path = Path().apply {
                                        moveTo(0f, size.height * 0.55f)
                                        cubicTo(
                                            size.width * 0.30f, 0f,
                                            size.width * 0.65f, size.height,
                                            size.width, size.height * 0.45f
                                        )
                                    }
                                    val strokeW = (penThickness * 1.15f).coerceIn(2f, 16f)
                                    val dashEffect = when (currentStrokeStyle) {
                                        PenStrokeStyle.SOLID -> null
                                        PenStrokeStyle.DASHED -> androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(strokeW * 2.8f, strokeW * 2.0f), 0f)
                                        PenStrokeStyle.DOTTED -> androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(1f, strokeW * 2.0f), 0f)
                                    }
                                    drawPath(
                                        path = path,
                                        color = penColor,
                                        style = Stroke(
                                            width = strokeW,
                                            cap = StrokeCap.Round,
                                            join = StrokeJoin.Round,
                                            pathEffect = dashEffect
                                        )
                                    )
                                }
                            }

                            // Tip Sharpness, Pressure Sensitivity, Tip Flatness (Fountain Pen only)
                            if (penBrushType == PenBrushType.PRESSURE_PEN) {
                                PenTipSliderRow(
                                    label = "TIP SHARPNESS",
                                    value = tipSharpness,
                                    onValueChange = { AppSettingsManager.updatePenTipSharpness(it) }
                                )
                                PenTipSliderRow(
                                    label = "PRESSURE SENSITIVITY",
                                    value = pressureSens,
                                    onValueChange = { AppSettingsManager.updatePenPressureSensitivity(it) }
                                )
                                PenTipSliderRow(
                                    label = "TIP FLATNESS",
                                    value = tipFlatness,
                                    onValueChange = { AppSettingsManager.updatePenTipFlatness(it) }
                                )
                            }

                            PenTipSliderRow(
                                label = "STABILIZATION",
                                value = AppSettingsManager.penStabilization,
                                onValueChange = { AppSettingsManager.updatePenStabilization(it) }
                            )

                            HorizontalDivider(color = Color(0xFFE2E8F0))

                            // Quick link to Stroke Settings + Writing Aids
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        showDetailConfig = false
                                        showStrokeSettingsPopover = true
                                    }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.Tune, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(15.dp))
                                    Text("Stroke Settings", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                                }
                                Text(
                                    text = "${currentStrokeStyle.label} • ${String.format(java.util.Locale.US, "%.1f", penThickness * 0.25f)} mm",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }

                            val drawHoldEnabled = AppSettingsManager.shapeSensitivity != ShapeSnapSensitivity.OFF
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Draw and Hold", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LernspaceDark)
                                com.lernspace.app.ui.components.LernspaceSwitch(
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

            // Stroke Settings Popover (Solid / Dashed / Dotted + PEN THICKNESS in mm)
            DropdownMenu(
                expanded = showStrokeSettingsPopover,
                onDismissRequest = { showStrokeSettingsPopover = false },
                offset = detailPopoverOffset,
                shape = RoundedCornerShape(14.dp),
                containerColor = Color.White
            ) {
                val activeStrokeStyle = AppSettingsManager.penStrokeStyle
                Column(
                    modifier = Modifier
                        .width(268.dp)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = AccentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Stroke Settings",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                    }

                    // 3 Line Style Cards: Solid, Dashed, Dotted
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PenStrokeStyle.entries.forEach { style ->
                            val selected = activeStrokeStyle == style
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) Color(0xFFF1F5F9) else Color.Transparent,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) AccentBlue else Color(0xFFE2E8F0)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { AppSettingsManager.updatePenStrokeStyle(style) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Canvas(
                                        modifier = Modifier
                                            .width(26.dp)
                                            .height(6.dp)
                                    ) {
                                        val lineColor = if (selected) AccentBlue else Color(0xFF475569)
                                        val pe = when (style) {
                                            PenStrokeStyle.SOLID -> null
                                            PenStrokeStyle.DASHED -> androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                            PenStrokeStyle.DOTTED -> androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(1f, 6f), 0f)
                                        }
                                        drawLine(
                                            color = lineColor,
                                            start = Offset(0f, size.height / 2f),
                                            end = Offset(size.width, size.height / 2f),
                                            strokeWidth = 2.2.dp.toPx(),
                                            cap = StrokeCap.Round,
                                            pathEffect = pe
                                        )
                                    }
                                    Text(
                                        text = style.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) LernspaceDark else Color(0xFF64748B)
                                    )
                                }
                            }
                        }
                    }

                    // PEN THICKNESS (Learnspace clean pill badge + quick dot presets + rounded slider)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PEN THICKNESS",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF94A3B8),
                                letterSpacing = 0.5.sp
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFEFF6FF))
                                    .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "${String.format(java.util.Locale.US, "%.1f", penThickness * 0.25f)} mm",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentBlue
                                )
                            }
                        }

                        // Quick thickness dot presets (Learnspace style)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(2.4f, 4.4f, 7.2f, 12.0f).forEach { preset ->
                                val isPresetActive = kotlin.math.abs(penThickness - preset) < 0.9f
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isPresetActive) Color(0xFFEFF6FF) else Color(0xFFF8FAFC))
                                        .border(
                                            width = 1.dp,
                                            color = if (isPresetActive) Color(0xFFBFDBFE) else Color(0xFFE2E8F0),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { onSelectPenThickness(preset) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size((preset * 1.1f).coerceIn(4f, 14f).dp)
                                            .clip(CircleShape)
                                            .background(if (isPresetActive) AccentBlue else Color(0xFF334155))
                                    )
                                }
                            }
                        }

                        Slider(
                            value = penThickness,
                            onValueChange = onSelectPenThickness,
                            valueRange = 1.5f..18f,
                            colors = SliderDefaults.colors(
                                thumbColor = AccentBlue,
                                activeTrackColor = AccentBlue,
                                inactiveTrackColor = Color(0xFFE2E8F0)
                            )
                        )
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
    lassoMode: LassoMode,
    onSelectLassoMode: (LassoMode) -> Unit,
    showDetailConfig: Boolean,
    onToggleDetailConfig: () -> Unit,
    onToggleStrokeSettings: () -> Unit = {},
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
                            painter = painterResource(R.drawable.ic_tool_eraser_color),
                            contentDescription = "Tipe Penghapus",
                            tint = Color.Unspecified,
                            modifier = Modifier.size(26.dp)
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
                            painter = painterResource(R.drawable.ic_tool_eraser_color),
                            contentDescription = "Tipe Penghapus",
                            tint = Color.Unspecified,
                            modifier = Modifier.size(26.dp)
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

        NoteTool.LASSO -> {
            listOf(
                Triple(LassoMode.FREEHAND, Icons.Filled.Gesture, "Freehand"),
                Triple(LassoMode.RECTANGULAR, Icons.Filled.CropFree, "Rectangular")
            ).forEach { (mode, icon, label) ->
                val selected = lassoMode == mode
                if (isVertical) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) AccentBlue.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { onSelectLassoMode(mode) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) AccentBlue else Color(0xFF475569),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) AccentBlue.copy(alpha = 0.16f) else Color.Transparent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectLassoMode(mode) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (selected) AccentBlue else Color(0xFF475569),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) AccentBlue else Color(0xFF334155)
                            )
                        }
                    }
                }
            }
        }

        NoteTool.SHAPE -> {
            var showConnectorMenu by remember { mutableStateOf(false) }

            // Connector / Arrow Button (with Type & Endpoints Popover)
            Box {
                val isArrowSelected = selectedShapeType == GeometricShapeType.ARROW
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isArrowSelected) LernspaceDark else Color.Transparent)
                        .clickable {
                            if (isArrowSelected) {
                                showConnectorMenu = !showConnectorMenu
                            } else {
                                onSelectShapeType(GeometricShapeType.ARROW)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingFlat,
                        contentDescription = GeometricShapeType.ARROW.label,
                        tint = if (isArrowSelected) Color.White else Color(0xFF475569),
                        modifier = Modifier.size(16.dp)
                    )
                    // Small corner indicator showing popover is available
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp)
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (isArrowSelected) Color(0xFF60A5FA) else Color(0xFF94A3B8))
                    )
                }

                DropdownMenu(
                    expanded = showConnectorMenu,
                    onDismissRequest = { showConnectorMenu = false },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = Color.White
                ) {
                    Column(
                        modifier = Modifier
                            .width(248.dp)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "TIPE KONEKTOR",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF94A3B8),
                            letterSpacing = 0.5.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                ConnectorLineType.STRAIGHT to "Lurus",
                                ConnectorLineType.ELBOW to "Siku",
                                ConnectorLineType.CURVED to "Lengkung"
                            ).forEach { (lineType, label) ->
                                val isSel = AppSettingsManager.connectorLineType == lineType
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSel) Color(0xFFF1F5F9) else Color.Transparent,
                                    border = BorderStroke(
                                        width = if (isSel) 1.5.dp else 1.dp,
                                        color = if (isSel) AccentBlue else Color(0xFFE2E8F0)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { AppSettingsManager.updateConnectorLineType(lineType) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Canvas(
                                            modifier = Modifier
                                                .width(24.dp)
                                                .height(16.dp)
                                        ) {
                                            val iconColor = if (isSel) AccentBlue else Color(0xFF475569)
                                            val sw = 2.dp.toPx()
                                            when (lineType) {
                                                ConnectorLineType.STRAIGHT -> {
                                                    drawLine(
                                                        color = iconColor,
                                                        start = Offset(2f, size.height - 2f),
                                                        end = Offset(size.width - 2f, 2f),
                                                        strokeWidth = sw,
                                                        cap = StrokeCap.Round
                                                    )
                                                }
                                                ConnectorLineType.ELBOW -> {
                                                    val p = Path().apply {
                                                        moveTo(2f, size.height - 2f)
                                                        lineTo(size.width * 0.5f, size.height - 2f)
                                                        lineTo(size.width * 0.5f, 2f)
                                                        lineTo(size.width - 2f, 2f)
                                                    }
                                                    drawPath(
                                                        path = p,
                                                        color = iconColor,
                                                        style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                                    )
                                                }
                                                ConnectorLineType.CURVED -> {
                                                    val p = Path().apply {
                                                        moveTo(2f, size.height - 2f)
                                                        cubicTo(
                                                            size.width * 0.45f, size.height - 2f,
                                                            size.width * 0.55f, 2f,
                                                            size.width - 2f, 2f
                                                        )
                                                    }
                                                    drawPath(
                                                        path = p,
                                                        color = iconColor,
                                                        style = Stroke(width = sw, cap = StrokeCap.Round)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isSel) LernspaceDark else Color(0xFF64748B)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = Color(0xFFE2E8F0))

                        Text(
                            text = "UJUNG GARIS",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF94A3B8),
                            letterSpacing = 0.5.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            fun nextEndpoint(cur: ConnectorEndpoint): ConnectorEndpoint = when (cur) {
                                ConnectorEndpoint.NONE -> ConnectorEndpoint.ARROW
                                ConnectorEndpoint.ARROW -> ConnectorEndpoint.DOT
                                ConnectorEndpoint.DOT -> ConnectorEndpoint.NONE
                            }

                            @Composable
                            fun EndpointCard(
                                title: String,
                                endpoint: ConnectorEndpoint,
                                isStart: Boolean,
                                onClick: () -> Unit,
                                modifier: Modifier = Modifier
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onClick)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = title,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF64748B)
                                        )
                                        Canvas(
                                            modifier = Modifier
                                                .width(24.dp)
                                                .height(12.dp)
                                        ) {
                                            val c = Color(0xFF0F172A)
                                            val sw = 2.dp.toPx()
                                            val cy = size.height * 0.5f
                                            drawLine(
                                                color = c,
                                                start = Offset(2f, cy),
                                                end = Offset(size.width - 2f, cy),
                                                strokeWidth = sw,
                                                cap = StrokeCap.Round
                                            )
                                            when (endpoint) {
                                                ConnectorEndpoint.NONE -> Unit
                                                ConnectorEndpoint.DOT -> {
                                                    val cx = if (isStart) 4f else size.width - 4f
                                                    drawCircle(color = c, radius = 3.2.dp.toPx(), center = Offset(cx, cy))
                                                }
                                                ConnectorEndpoint.ARROW -> {
                                                    val tipX = if (isStart) 2f else size.width - 2f
                                                    val dir = if (isStart) 1f else -1f
                                                    val ah = 4.dp.toPx()
                                                    drawLine(c, Offset(tipX, cy), Offset(tipX + dir * ah, cy - ah), sw, StrokeCap.Round)
                                                    drawLine(c, Offset(tipX, cy), Offset(tipX + dir * ah, cy + ah), sw, StrokeCap.Round)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            EndpointCard(
                                title = "Awal",
                                endpoint = AppSettingsManager.connectorStartEndpoint,
                                isStart = true,
                                onClick = {
                                    AppSettingsManager.updateConnectorStartEndpoint(
                                        nextEndpoint(AppSettingsManager.connectorStartEndpoint)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )

                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable { AppSettingsManager.swapConnectorEndpoints() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.SwapHoriz,
                                        contentDescription = "Tukar Ujung",
                                        tint = Color(0xFF334155),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            EndpointCard(
                                title = "Akhir",
                                endpoint = AppSettingsManager.connectorEndEndpoint,
                                isStart = false,
                                onClick = {
                                    AppSettingsManager.updateConnectorEndEndpoint(
                                        nextEndpoint(AppSettingsManager.connectorEndEndpoint)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Remaining 4 Shape Type Buttons
            listOf(
                GeometricShapeType.LINE to Icons.Filled.HorizontalRule,
                GeometricShapeType.RECTANGLE to Icons.Filled.CropSquare,
                GeometricShapeType.CIRCLE to Icons.Filled.RadioButtonUnchecked,
                GeometricShapeType.TRIANGLE to Icons.Filled.ChangeHistory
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

            // 3 Thickness Presets (tap active again to open Stroke Settings with line style + slider, just like Pen)
            listOf(2.5f to 1.5.dp, 5.5f to 2.5.dp, 10f to 4.5.dp).forEach { (size, strokeDp) ->
                val isNear = kotlin.math.abs(penThickness - size) < 1.6f
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isNear) Color(0xFFE2E8F0) else Color.Transparent)
                        .clickable {
                            if (isNear) onToggleStrokeSettings() else onSelectPenThickness(size)
                        },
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
                AnimatedToolIcon(
                    active = isFountainActive,
                    activeRes = R.drawable.ic_tool_fountain_pen_color,
                    inactiveRes = R.drawable.ic_tool_fountain_pen_outline,
                    contentDescription = "Fountain Pen",
                    inactiveTint = Color(0xFF475569),
                    size = 26.dp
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
                AnimatedToolIcon(
                    active = isMarkerActive,
                    activeRes = R.drawable.ic_tool_pen_color,
                    inactiveRes = R.drawable.ic_tool_pen_outline,
                    contentDescription = "Ball Pen",
                    inactiveTint = Color(0xFF475569),
                    size = 26.dp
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
                AnimatedToolIcon(
                    active = isHighlighterActive,
                    activeRes = R.drawable.ic_tool_highlighter_color,
                    inactiveRes = R.drawable.ic_tool_highlighter_outline,
                    contentDescription = "Highlighter",
                    inactiveTint = Color(0xFF475569),
                    size = 26.dp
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
                            .clickable {
                                if (isNear) onToggleStrokeSettings() else onSelectPenThickness(size)
                            },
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
            .background(Color.Transparent)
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
internal fun GoodnotesLassoIcon(tint: Color, modifier: Modifier = Modifier) {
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

@Composable
private fun PenTipSliderRow(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF64748B),
                letterSpacing = 0.4.sp
            )
            Text(
                text = "${(value * 100f).roundToInt()}%",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF64748B)
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..1f,
            steps = 0,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = AccentBlue,
                inactiveTrackColor = Color(0xFFE2E8F0)
            ),
            modifier = Modifier.height(26.dp)
        )
    }
}
