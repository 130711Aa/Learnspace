package com.lernspace.app.ui.workspace.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.ui.theme.LernspaceDark
import com.lernspace.app.ui.workspace.model.TextBoxAlign
import com.lernspace.app.ui.workspace.model.TextBoxElement
import kotlin.math.roundToInt

data class LiveLassoTransform(
    val dragOffset: Offset = Offset.Zero,
    val scaleFactor: Float = 1f,
    val rotationDeg: Float = 0f,
    val pivot: Offset = Offset.Zero
)

internal fun computeLassoVisualPlacement(
    worldX: Float,
    worldY: Float,
    worldWidth: Float,
    worldHeight: Float,
    lt: LiveLassoTransform?
): Pair<Offset, Float> {
    if (lt == null) return Offset(worldX, worldY) to 1f
    val sc = lt.scaleFactor
    val deg = lt.rotationDeg
    val dragOff = lt.dragOffset
    if (sc == 1f && deg == 0f) {
        return Offset(worldX + dragOff.x, worldY + dragOff.y) to 1f
    }
    val piv = lt.pivot
    val cx = worldX + worldWidth * 0.5f
    val cy = worldY + worldHeight * 0.5f
    val sx = piv.x + (cx - piv.x) * sc
    val sy = piv.y + (cy - piv.y) * sc
    val finalCx: Float
    val finalCy: Float
    if (deg != 0f) {
        val rad = Math.toRadians(deg.toDouble())
        val c = kotlin.math.cos(rad).toFloat()
        val s = kotlin.math.sin(rad).toFloat()
        val dx = sx - piv.x
        val dy = sy - piv.y
        finalCx = piv.x + dx * c - dy * s
        finalCy = piv.y + dx * s + dy * c
    } else {
        finalCx = sx
        finalCy = sy
    }
    val topLeftX = finalCx - (worldWidth * sc) * 0.5f + dragOff.x
    val topLeftY = finalCy - (worldHeight * sc) * 0.5f + dragOff.y
    return Offset(topLeftX, topLeftY) to sc
}

@Stable
class TextBoxPillLiveState {
    var boxId by mutableStateOf<String?>(null)
    var worldX by mutableFloatStateOf(0f)
    var worldY by mutableFloatStateOf(0f)
    var worldWidth by mutableFloatStateOf(0f)
    var worldHeight by mutableFloatStateOf(0f)
    var worldRotation by mutableFloatStateOf(0f)
    var isRotating by mutableStateOf(false)
    var isEditingText by mutableStateOf(false)
    var showRawMarkdown by mutableStateOf(false)
    var onToggleEdit: (() -> Unit)? = null
    var onToggleRawMarkdown: (() -> Unit)? = null
    var onPillDragStart: (() -> Unit)? = null
    var onPillDragDelta: ((Float, Float) -> Unit)? = null
    var onPillDragEnd: (() -> Unit)? = null
}

@Composable
fun DraggableTextBox(
    box: TextBoxElement,
    scaleProvider: () -> Float = { 1f },
    panXProvider: () -> Float = { 0f },
    panYProvider: () -> Float = { 0f },
    liveLassoTransformProvider: () -> LiveLassoTransform? = { null },
    isDarkPaper: Boolean = false,
    onCommitMove: (Float, Float) -> Unit,
    onSnapMove: ((candidateX: Float, candidateY: Float, width: Float, height: Float) -> Offset)? = null,
    onMoveEnd: (() -> Unit)? = null,
    onCommitResize: (Float, Float) -> Unit,
    onCommitRotate: (Float) -> Unit = {},
    onTextChange: (String) -> Unit,
    onStickyColorChange: (Int) -> Unit = {},
    onBringForward: () -> Unit = {},
    onBringBackward: () -> Unit = {},
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    showInlinePill: Boolean = true,
    livePillState: TextBoxPillLiveState? = null,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    // World coordinates (stored in TextBoxElement)
    var worldX by remember(box.id) { mutableFloatStateOf(box.x) }
    var worldY by remember(box.id) { mutableFloatStateOf(box.y) }
    var worldWidth by remember(box.id) { mutableFloatStateOf(box.width) }
    var worldHeight by remember(box.id) { mutableFloatStateOf(box.height) }
    var worldRotation by remember(box.id) { mutableFloatStateOf(box.rotationDegrees) }
    var isRotating by remember(box.id) { mutableStateOf(false) }
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var textContent by remember(box.id) { mutableStateOf(box.text) }
    var isEditingText by remember(box.id) { mutableStateOf(box.isSelected && box.text.isEmpty()) }
    var showRawMarkdown by remember(box.id) { mutableStateOf(false) }
    var lastTapTimeMs by remember(box.id) { mutableLongStateOf(0L) }
    var isDraggingBody by remember(box.id) { mutableStateOf(false) }

    val currentIsSelected by rememberUpdatedState(box.isSelected)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnCommitMove by rememberUpdatedState(onCommitMove)
    val currentOnSnapMove by rememberUpdatedState(onSnapMove)
    val currentOnMoveEnd by rememberUpdatedState(onMoveEnd)
    val currentOnCommitResize by rememberUpdatedState(onCommitResize)
    val currentOnCommitRotate by rememberUpdatedState(onCommitRotate)
    val currentOnBringForward by rememberUpdatedState(onBringForward)
    val currentOnBringBackward by rememberUpdatedState(onBringBackward)
    val currentOnDelete by rememberUpdatedState(onDelete)

    LaunchedEffect(box.x, box.y) {
        if (!isDraggingBody) {
            worldX = box.x
            worldY = box.y
        }
    }
    LaunchedEffect(box.width, box.height) {
        worldWidth = box.width
        worldHeight = box.height
    }
    LaunchedEffect(box.rotationDegrees) {
        worldRotation = box.rotationDegrees
    }

    LaunchedEffect(livePillState, box.id, box.isSelected) {
        val pillState = livePillState ?: return@LaunchedEffect
        if (!box.isSelected) {
            if (pillState.boxId == box.id) {
                pillState.boxId = null
            }
            return@LaunchedEffect
        }
        pillState.onToggleEdit = {
            if (isEditingText) {
                isEditingText = false
                showRawMarkdown = false
            } else {
                isEditingText = true
            }
        }
        pillState.onToggleRawMarkdown = {
            showRawMarkdown = !showRawMarkdown
        }
        pillState.onPillDragStart = {
            isDraggingBody = true
        }
        pillState.onPillDragDelta = { dx, dy ->
            worldX += dx
            worldY += dy
        }
        pillState.onPillDragEnd = {
            isDraggingBody = false
            currentOnCommitMove(worldX, worldY)
        }
        snapshotFlow {
            listOf(
                worldX,
                worldY,
                worldWidth,
                worldHeight,
                worldRotation,
                isRotating,
                isEditingText,
                showRawMarkdown
            )
        }.collect {
            pillState.boxId = box.id
            pillState.worldX = worldX
            pillState.worldY = worldY
            pillState.worldWidth = worldWidth
            pillState.worldHeight = worldHeight
            pillState.worldRotation = worldRotation
            pillState.isRotating = isRotating
            pillState.isEditingText = isEditingText
            pillState.showRawMarkdown = showRawMarkdown
        }
    }

    DisposableEffect(livePillState, box.id) {
        onDispose {
            if (livePillState?.boxId == box.id) {
                livePillState.boxId = null
                livePillState.onToggleEdit = null
                livePillState.onToggleRawMarkdown = null
                livePillState.onPillDragStart = null
                livePillState.onPillDragDelta = null
                livePillState.onPillDragEnd = null
            }
        }
    }
    LaunchedEffect(box.text) {
        if (textContent != box.text) {
            textContent = box.text
        }
    }

    LaunchedEffect(box.isSelected) {
        if (!box.isSelected) {
            if (isEditingText) {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
            }
            isEditingText = false
            showRawMarkdown = false
        } else if (textContent.isEmpty() && !isDraggingBody) {
            isEditingText = true
        }
    }

    LaunchedEffect(box.isSelected, isEditingText) {
        if (box.isSelected && isEditingText) {
            try {
                focusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {}
        } else if (box.isSelected && !isEditingText) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    val selectionColor = Color(0xFF2563EB) // MS Word Selection Blue
    val worldWidthDp = with(density) { worldWidth.toDp() }
    val worldHeightDp = with(density) { worldHeight.toDp() }
    val worldFontSize = box.fontSize.coerceIn(12f, 120f)
    // Keep text layout in unscaled world units and let GPU graphicsLayer scale/translate it.
    // This prevents per-frame text re-measurement, line-wrap shifts, and subpixel jitter during zoom/pan.
    val baseFontSize = with(density) { (worldFontSize / density.fontScale.coerceAtLeast(0.5f)).toSp() }
    val baseLineHeight = with(density) { ((worldFontSize * 1.44f) / density.fontScale.coerceAtLeast(0.5f)).toSp() }
    val baseTextPad = with(density) { 8f.toDp() }
    val textScrollState = rememberScrollState()
    val isScrollable = textScrollState.maxValue > 0
    val isStickyNote = box.stickyColorArgb != null
    val stickyBgColor = box.stickyColorArgb?.let { Color(it) }
    val effectiveDarkSurface = if (isStickyNote) false else isDarkPaper
    val resolvedTextColor = box.colorArgb?.let { Color(it) } ?: if (effectiveDarkSurface) Color(0xFFF8FAFC) else LernspaceDark
    val resolvedAccentColor = if (effectiveDarkSurface) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val resolvedWeight = if (box.isBold) FontWeight.Bold else FontWeight.Normal
    val resolvedStyle = if (box.isItalic) FontStyle.Italic else FontStyle.Normal
    val resolvedAlign = when (box.textAlign) {
        TextBoxAlign.LEFT -> TextAlign.Start
        TextBoxAlign.CENTER -> TextAlign.Center
        TextBoxAlign.RIGHT -> TextAlign.End
    }
    val markdownVisualTransformation = remember(baseFontSize, resolvedTextColor, resolvedAccentColor, effectiveDarkSurface) {
        MarkdownLatexVisualTransformation(
            baseFontSize = baseFontSize,
            textColor = resolvedTextColor,
            accentColor = resolvedAccentColor,
            isDarkSurface = effectiveDarkSurface
        )
    }

    val currentScaleProvider by rememberUpdatedState(scaleProvider)
    val currentLassoTransformProvider by rememberUpdatedState(liveLassoTransformProvider)

    val invScale = 1f / currentScaleProvider().coerceIn(0.15f, 6f)

    Box(
        modifier = modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .graphicsLayer {
                val s = currentScaleProvider()
                val lt = currentLassoTransformProvider()
                val (topLeft, sc) = computeLassoVisualPlacement(worldX, worldY, worldWidth, worldHeight, lt)
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = s * sc
                scaleY = s * sc
                translationX = topLeft.x * s + panXProvider()
                translationY = topLeft.y * s + panYProvider()
            }
            .requiredSize(width = worldWidthDp, height = worldHeightDp)
            .onGloballyPositioned { containerCoords = it }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val lt = currentLassoTransformProvider()
                    rotationZ = worldRotation + (lt?.rotationDeg ?: 0f)
                    transformOrigin = TransformOrigin.Center
                }
        ) {
            val boxBgColor = when {
                stickyBgColor != null -> stickyBgColor
                box.isSelected -> if (isDarkPaper) Color(0xFF1E293B).copy(alpha = 0.95f) else Color.White.copy(alpha = 0.95f)
                box.hasBackground -> if (isDarkPaper) Color(0xFF1E293B).copy(alpha = 0.88f) else Color(0xFFF8FAFC).copy(alpha = 0.94f)
                else -> Color.Transparent
            }
            val boxBorderModifier = when {
                box.isSelected -> Modifier
                stickyBgColor != null -> Modifier
                    .border(1.dp, lerp(stickyBgColor, Color.Black, 0.14f), RoundedCornerShape(0.dp))
                box.hasBackground -> Modifier
                    .border(1.dp, if (isDarkPaper) Color(0xFF334155) else Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
                textContent.isEmpty() -> Modifier
                    .border(1.dp, if (isDarkPaper) Color(0xFF334155) else Color(0xFFCBD5E1), RoundedCornerShape(6.dp))
                else -> Modifier
            }

            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .then(boxBorderModifier)
                    .pointerInput(box.id) {
                        awaitEachGesture {
                            val down = awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                            val downTime = down.uptimeMillis
                            val slop = viewConfiguration.touchSlop
                            var dragStarted = false
                            var accumDist = 0f
                            var upTime = downTime
                            var rawX = worldX
                            var rawY = worldY
                            try {
                                while (true) {
                                    val ev = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                    upTime = ch.uptimeMillis
                                    if (!ch.pressed) {
                                        if (dragStarted) ch.consume()
                                        break
                                    }
                                    val delta = ch.positionChange()
                                    if (!dragStarted) {
                                        accumDist += delta.getDistance()
                                        if (accumDist > slop) {
                                            dragStarted = true
                                            isDraggingBody = true
                                            rawX = worldX
                                            rawY = worldY
                                            if (!currentIsSelected) {
                                                currentOnSelect()
                                            }
                                            if (isEditingText) {
                                                focusManager.clearFocus(force = true)
                                                keyboardController?.hide()
                                                isEditingText = false
                                            }
                                        }
                                    }
                                    if (dragStarted) {
                                        ch.consume()
                                        val worldDelta = rotateVector(delta.x, delta.y, worldRotation)
                                        rawX += worldDelta.x
                                        rawY += worldDelta.y
                                        val snapped = currentOnSnapMove?.invoke(rawX, rawY, worldWidth, worldHeight)
                                            ?: Offset(rawX, rawY)
                                        worldX = snapped.x
                                        worldY = snapped.y
                                    }
                                }
                            } finally {
                                if (dragStarted) {
                                    isDraggingBody = false
                                    currentOnMoveEnd?.invoke()
                                    currentOnCommitMove(worldX, worldY)
                                }
                            }
                            if (!dragStarted && (upTime - downTime) < 450L && !isEditingText) {
                                if (!currentIsSelected) {
                                    currentOnSelect()
                                    lastTapTimeMs = upTime
                                } else {
                                    isEditingText = true
                                }
                            }
                        }
                    },
                color = boxBgColor,
                shadowElevation = 0.dp,
                shape = if (isStickyNote) RoundedCornerShape(0.dp) else RoundedCornerShape(if (box.hasBackground && !box.isSelected) 8.dp else 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .padding(baseTextPad)
                ) {
                    if (box.isSelected && isEditingText) {
                        if (textContent.isEmpty()) {
                            Text(
                                text = if (isStickyNote) "Ketik sticky note..." else "Ketik catatan...",
                                color = if (isStickyNote) Color(0xFF78716C) else Color(0xFF94A3B8),
                                fontSize = baseFontSize,
                                lineHeight = baseLineHeight,
                                textAlign = resolvedAlign,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        BasicTextField(
                            value = textContent,
                            onValueChange = { newText ->
                                textContent = newText
                                onTextChange(newText)
                            },
                            textStyle = TextStyle(
                                color = resolvedTextColor,
                                fontSize = baseFontSize,
                                lineHeight = baseLineHeight,
                                fontWeight = resolvedWeight,
                                fontStyle = resolvedStyle,
                                textAlign = resolvedAlign
                            ),
                            visualTransformation = if (showRawMarkdown) VisualTransformation.None else markdownVisualTransformation,
                            cursorBrush = SolidColor(selectionColor),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(textScrollState)
                                .focusRequester(focusRequester)
                        )
                    } else {
                        if (textContent.isNotEmpty()) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(textScrollState)
                                ) {
                                    MarkdownLatexContent(
                                        markdown = textContent,
                                        baseFontSize = baseFontSize,
                                        lineHeight = baseLineHeight,
                                        textColor = resolvedTextColor,
                                        accentColor = resolvedAccentColor,
                                        isDarkSurface = effectiveDarkSurface,
                                        defaultBold = box.isBold,
                                        defaultItalic = box.isItalic,
                                        textAlign = resolvedAlign,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (isScrollable) {
                                    val thumbAlpha = if (textScrollState.value < textScrollState.maxValue) 0.45f else 0.18f
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .width(3.dp)
                                            .fillMaxHeight(0.35f)
                                            .background(resolvedTextColor.copy(alpha = thumbAlpha), RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = if (isStickyNote) "Catatan tempel..." else "Teks kosong",
                                color = if (isStickyNote) Color(0xFF78716C) else Color(0xFF94A3B8),
                                fontSize = baseFontSize,
                                lineHeight = baseLineHeight
                            )
                        }
                    }
                }
            }

            if (box.isSelected) {
                DashedSelectionBorder(
                    color = GoodnotesSelectionBlue,
                    strokeWidth = 1.5.dp,
                    invScale = invScale
                )

                // Left Border Drag Zone (drag along the left border edge to move)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .width(14.dp)
                        .fillMaxHeight()
                        .pointerInput(box.id) {
                            var rawX = worldX
                            var rawY = worldY
                            detectDragGestures(
                                onDragStart = {
                                    rawX = worldX
                                    rawY = worldY
                                },
                                onDragEnd = {
                                    currentOnMoveEnd?.invoke()
                                    currentOnCommitMove(worldX, worldY)
                                },
                                onDragCancel = {
                                    currentOnMoveEnd?.invoke()
                                    currentOnCommitMove(worldX, worldY)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val worldDelta = rotateVector(dragAmount.x, dragAmount.y, worldRotation)
                                    rawX += worldDelta.x
                                    rawY += worldDelta.y
                                    val snapped = currentOnSnapMove?.invoke(rawX, rawY, worldWidth, worldHeight)
                                        ?: Offset(rawX, rawY)
                                    worldX = snapped.x
                                    worldY = snapped.y
                                }
                            )
                        }
                )

                // 4 Goodnotes-style blue circular corner handles
                CornerDotHandle(
                    modifier = Modifier.align(Alignment.TopStart),
                    signX = -1f,
                    signY = -1f,
                    invScale = invScale,
                    color = GoodnotesSelectionBlue,
                    gestureKey = box.id,
                    onDrag = { dragAmount ->
                        val newW = maxOf(120f, worldWidth - dragAmount.x)
                        val newH = maxOf(64f, worldHeight - dragAmount.y)
                        resizeKeepingOppositeAnchor(
                            oldX = worldX, oldY = worldY, oldW = worldWidth, oldH = worldHeight,
                            newW = newW, newH = newH,
                            anchorShiftSignX = -1f, anchorShiftSignY = -1f,
                            rotationDegrees = worldRotation
                        ) { nx, ny, nw, nh ->
                            worldX = nx; worldY = ny; worldWidth = nw; worldHeight = nh
                        }
                    },
                    onDragEnd = {
                        currentOnCommitMove(worldX, worldY)
                        currentOnCommitResize(worldWidth, worldHeight)
                    }
                )

                CornerDotHandle(
                    modifier = Modifier.align(Alignment.TopEnd),
                    signX = 1f,
                    signY = -1f,
                    invScale = invScale,
                    color = GoodnotesSelectionBlue,
                    gestureKey = box.id,
                    onDrag = { dragAmount ->
                        val newW = maxOf(120f, worldWidth + dragAmount.x)
                        val newH = maxOf(64f, worldHeight - dragAmount.y)
                        resizeKeepingOppositeAnchor(
                            oldX = worldX, oldY = worldY, oldW = worldWidth, oldH = worldHeight,
                            newW = newW, newH = newH,
                            anchorShiftSignX = 1f, anchorShiftSignY = -1f,
                            rotationDegrees = worldRotation
                        ) { nx, ny, nw, nh ->
                            worldX = nx; worldY = ny; worldWidth = nw; worldHeight = nh
                        }
                    },
                    onDragEnd = {
                        currentOnCommitMove(worldX, worldY)
                        currentOnCommitResize(worldWidth, worldHeight)
                    }
                )

                CornerDotHandle(
                    modifier = Modifier.align(Alignment.BottomStart),
                    signX = -1f,
                    signY = 1f,
                    invScale = invScale,
                    color = GoodnotesSelectionBlue,
                    gestureKey = box.id,
                    onDrag = { dragAmount ->
                        val newW = maxOf(120f, worldWidth - dragAmount.x)
                        val newH = maxOf(64f, worldHeight + dragAmount.y)
                        resizeKeepingOppositeAnchor(
                            oldX = worldX, oldY = worldY, oldW = worldWidth, oldH = worldHeight,
                            newW = newW, newH = newH,
                            anchorShiftSignX = -1f, anchorShiftSignY = 1f,
                            rotationDegrees = worldRotation
                        ) { nx, ny, nw, nh ->
                            worldX = nx; worldY = ny; worldWidth = nw; worldHeight = nh
                        }
                    },
                    onDragEnd = {
                        currentOnCommitMove(worldX, worldY)
                        currentOnCommitResize(worldWidth, worldHeight)
                    }
                )

                CornerDotHandle(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    signX = 1f,
                    signY = 1f,
                    invScale = invScale,
                    color = GoodnotesSelectionBlue,
                    gestureKey = box.id,
                    onDrag = { dragAmount ->
                        val newW = maxOf(120f, worldWidth + dragAmount.x)
                        val newH = maxOf(64f, worldHeight + dragAmount.y)
                        resizeKeepingOppositeAnchor(
                            oldX = worldX, oldY = worldY, oldW = worldWidth, oldH = worldHeight,
                            newW = newW, newH = newH,
                            anchorShiftSignX = 1f, anchorShiftSignY = 1f,
                            rotationDegrees = worldRotation
                        ) { nx, ny, nw, nh ->
                            worldX = nx; worldY = ny; worldWidth = nw; worldHeight = nh
                        }
                    },
                    onDragEnd = {
                        currentOnCommitMove(worldX, worldY)
                        currentOnCommitResize(worldWidth, worldHeight)
                    }
                )

                // Right-side extending rotation lever
                RightRotationLever(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    gestureKey = box.id,
                    invScale = invScale,
                    containerCoordsProvider = { containerCoords },
                    currentDegreesProvider = { worldRotation },
                    onRotatingChange = { isRotating = it },
                    onRotationChange = { newDeg -> worldRotation = newDeg },
                    onRotationCommit = { currentOnCommitRotate(worldRotation) }
                )
            }
        }

            // Floating Action Pill kept upright above the TextBox (hidden while actively rotating)
            if (showInlinePill && box.isSelected && !isRotating) {
                // Universal Object Menu Pill centered above the TextBox
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDarkPaper) Color(0xFF18181B).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.98f),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, if (isDarkPaper) Color(0xFF27272A) else Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .wrapContentSize(unbounded = true)
                        .graphicsLayer {
                            val inv = 1f / currentScaleProvider().coerceIn(0.15f, 6f)
                            val rad = Math.toRadians(worldRotation.toDouble())
                            val extraTop = ((kotlin.math.abs(kotlin.math.sin(rad)) * worldWidth +
                                kotlin.math.abs(kotlin.math.cos(rad)) * worldHeight - worldHeight) / 2.0)
                                .toFloat().coerceAtLeast(0f)
                            scaleX = inv
                            scaleY = inv
                            transformOrigin = TransformOrigin(0.5f, 0f)
                            translationY = -(extraTop + 62.dp.toPx() * inv)
                        }
                ) {
                    TextBoxActionPillContent(
                        dragGestureKey = box.id,
                        stickyColorArgb = box.stickyColorArgb,
                        isDarkPaper = isDarkPaper,
                        isEditingText = isEditingText,
                        showRawMarkdown = showRawMarkdown,
                        scaleProvider = currentScaleProvider,
                        onDragStart = { isDraggingBody = true },
                        onDragDelta = { dx, dy ->
                            worldX += dx
                            worldY += dy
                        },
                        onDragEnd = {
                            isDraggingBody = false
                            currentOnCommitMove(worldX, worldY)
                        },
                        onToggleEdit = {
                            if (isEditingText) {
                                isEditingText = false
                                showRawMarkdown = false
                            } else {
                                isEditingText = true
                            }
                        },
                        onToggleRawMarkdown = { showRawMarkdown = !showRawMarkdown },
                        onStickyColorChange = onStickyColorChange,
                        onBringForward = currentOnBringForward,
                        onBringBackward = currentOnBringBackward,
                        onDelete = currentOnDelete
                    )
                }
            }
        }
}

@Composable
fun SelectedTextBoxActionPillOverlay(
    box: TextBoxElement,
    livePillState: TextBoxPillLiveState?,
    isDarkPaper: Boolean,
    scaleProvider: () -> Float,
    panXProvider: () -> Float,
    panYProvider: () -> Float,
    onStickyColorChange: (Int) -> Unit,
    onBringForward: () -> Unit,
    onBringBackward: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActiveLive = livePillState?.boxId == box.id
    if (isActiveLive && livePillState?.isRotating == true) return

    val currentScaleProvider by rememberUpdatedState(scaleProvider)
    val currentPanXProvider by rememberUpdatedState(panXProvider)
    val currentPanYProvider by rememberUpdatedState(panYProvider)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isDarkPaper) Color(0xFF18181B).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.98f),
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, if (isDarkPaper) Color(0xFF27272A) else Color(0xFFE2E8F0)),
        modifier = modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .graphicsLayer {
                val useLive = livePillState != null && livePillState.boxId == box.id
                val wx = if (useLive) livePillState!!.worldX else box.x
                val wy = if (useLive) livePillState!!.worldY else box.y
                val ww = if (useLive) livePillState!!.worldWidth else box.width
                val wh = if (useLive) livePillState!!.worldHeight else box.height
                val wrot = if (useLive) livePillState!!.worldRotation else box.rotationDegrees

                val s = currentScaleProvider().coerceAtLeast(0.05f)
                val px = currentPanXProvider()
                val py = currentPanYProvider()
                val rad = Math.toRadians(wrot.toDouble())
                val extraTopWorld = ((kotlin.math.abs(kotlin.math.sin(rad)) * ww +
                    kotlin.math.abs(kotlin.math.cos(rad)) * wh - wh) / 2.0)
                    .toFloat().coerceAtLeast(0f)

                translationX = (wx + ww * 0.5f) * s + px - size.width * 0.5f
                translationY = (wy - extraTopWorld) * s + py - 62.dp.toPx()
            }
    ) {
        TextBoxActionPillContent(
            dragGestureKey = box.id,
            stickyColorArgb = box.stickyColorArgb,
            isDarkPaper = isDarkPaper,
            isEditingText = if (isActiveLive) livePillState!!.isEditingText else false,
            showRawMarkdown = if (isActiveLive) livePillState!!.showRawMarkdown else false,
            scaleProvider = currentScaleProvider,
            onDragStart = { livePillState?.onPillDragStart?.invoke() },
            onDragDelta = { dx, dy -> livePillState?.onPillDragDelta?.invoke(dx, dy) },
            onDragEnd = { livePillState?.onPillDragEnd?.invoke() },
            onToggleEdit = { livePillState?.onToggleEdit?.invoke() },
            onToggleRawMarkdown = { livePillState?.onToggleRawMarkdown?.invoke() },
            onStickyColorChange = onStickyColorChange,
            onBringForward = onBringForward,
            onBringBackward = onBringBackward,
            onDelete = onDelete
        )
    }
}

@Composable
private fun TextBoxActionPillContent(
    dragGestureKey: String,
    stickyColorArgb: Int?,
    isDarkPaper: Boolean,
    isEditingText: Boolean,
    showRawMarkdown: Boolean,
    scaleProvider: () -> Float,
    onDragStart: () -> Unit,
    onDragDelta: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggleEdit: () -> Unit,
    onToggleRawMarkdown: () -> Unit,
    onStickyColorChange: (Int) -> Unit,
    onBringForward: () -> Unit,
    onBringBackward: () -> Unit,
    onDelete: () -> Unit
) {
    val selectionColor = Color(0xFF2563EB)
    val isStickyNote = stickyColorArgb != null
    val currentScaleProvider by rememberUpdatedState(scaleProvider)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Drag Handle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .pointerInput(dragGestureKey) {
                    detectDragGestures(
                        onDragStart = { currentOnDragStart() },
                        onDragEnd = { currentOnDragEnd() },
                        onDragCancel = { currentOnDragEnd() },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val inv = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
                            currentOnDragDelta(dragAmount.x * inv, dragAmount.y * inv)
                        }
                    )
                }
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.OpenWith,
                contentDescription = "Geser TextBox",
                tint = if (isDarkPaper) Color(0xFFF4F4F5) else Color(0xFF0F172A),
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Geser",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                color = if (isDarkPaper) Color(0xFFF4F4F5) else Color(0xFF0F172A)
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(15.dp)
                .background(if (isDarkPaper) Color(0xFF3F3F46) else Color(0xFFE2E8F0))
        )

        // Edit / Selesai Mode Toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onToggleEdit() }
                .padding(horizontal = 5.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = if (isEditingText) Icons.Filled.Check else Icons.Filled.Edit,
                contentDescription = if (isEditingText) "Selesai Edit" else "Edit Teks",
                tint = if (isEditingText) Color(0xFF10B981) else selectionColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (isEditingText) "Selesai" else "Edit",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                color = if (isEditingText) Color(0xFF10B981) else selectionColor
            )
        }

        if (isEditingText) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(15.dp)
                    .background(if (isDarkPaper) Color(0xFF3F3F46) else Color(0xFFE2E8F0))
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (showRawMarkdown) selectionColor.copy(alpha = 0.14f)
                        else Color.Transparent
                    )
                    .clickable { onToggleRawMarkdown() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (showRawMarkdown) "Visual" else "MD",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    color = if (showRawMarkdown) selectionColor
                    else if (isDarkPaper) Color(0xFFA1A1AA) else Color(0xFF64748B)
                )
            }
        }

        if (isStickyNote) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(15.dp)
                    .background(if (isDarkPaper) Color(0xFF3F3F46) else Color(0xFFE2E8F0))
            )
            val stickySwatches = listOf(
                0xFFFEF08A.toInt(),
                0xFFFBCFE8.toInt(),
                0xFFBAE6FD.toInt(),
                0xFFBBF7D0.toInt(),
                0xFFE9D5FF.toInt()
            )
            stickySwatches.forEach { argb ->
                val isSwatchActive = stickyColorArgb == argb
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (isSwatchActive) 2.dp else 1.dp,
                            color = if (isSwatchActive) selectionColor else Color(0xFF94A3B8),
                            shape = CircleShape
                        )
                        .clickable { onStickyColorChange(argb) }
                )
            }
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(15.dp)
                .background(if (isDarkPaper) Color(0xFF3F3F46) else Color(0xFFE2E8F0))
        )

        // Bring Forward / Bring Backward (icon only)
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onBringForward() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = BringForwardIcon,
                contentDescription = "Bring Forward",
                tint = if (isDarkPaper) Color(0xFFF4F4F5) else Color(0xFF0F172A),
                modifier = Modifier.size(17.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onBringBackward() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = BringBackwardIcon,
                contentDescription = "Bring Backward",
                tint = if (isDarkPaper) Color(0xFFF4F4F5) else Color(0xFF0F172A),
                modifier = Modifier.size(17.dp)
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(16.dp)
                .background(if (isDarkPaper) Color(0xFF3F3F46) else Color(0xFFE2E8F0))
        )

        // Red Trash Delete Button (larger 36dp hit target)
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (isDarkPaper) Color(0xFF450A0A) else Color(0xFFFEF2F2))
                .clickable { onDelete() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Hapus TextBox",
                tint = Color(0xFFEF4444),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
