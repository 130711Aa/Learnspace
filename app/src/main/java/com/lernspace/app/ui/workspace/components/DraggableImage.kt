package com.lernspace.app.ui.workspace.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.ui.workspace.model.ImageElement

@Stable
class ImagePillLiveState {
    var imageId by mutableStateOf<String?>(null)
    var worldX by mutableFloatStateOf(0f)
    var worldY by mutableFloatStateOf(0f)
    var worldWidth by mutableFloatStateOf(0f)
    var worldHeight by mutableFloatStateOf(0f)
    var worldRotation by mutableFloatStateOf(0f)
    var isRotating by mutableStateOf(false)
}

@Composable
fun DraggableImage(
    image: ImageElement,
    isDarkTheme: Boolean = false,
    scaleProvider: () -> Float = { 1f },
    panXProvider: () -> Float = { 0f },
    panYProvider: () -> Float = { 0f },
    liveLassoTransformProvider: () -> LiveLassoTransform? = { null },
    onCommitMove: (Float, Float) -> Unit,
    onSnapMove: ((candidateX: Float, candidateY: Float, width: Float, height: Float) -> Offset)? = null,
    onMoveEnd: (() -> Unit)? = null,
    onCommitResize: (Float, Float) -> Unit,
    onCommitRotate: (Float) -> Unit = {},
    onSelect: () -> Unit,
    onToggleLock: () -> Unit = {},
    onCrop: () -> Unit = {},
    onBringForward: () -> Unit = {},
    onBringBackward: () -> Unit = {},
    onDelete: () -> Unit,
    isSelectionEnabled: Boolean = true,
    showInlinePill: Boolean = true,
    livePillState: ImagePillLiveState? = null,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var worldX by remember(image.id) { mutableFloatStateOf(image.x) }
    var worldY by remember(image.id) { mutableFloatStateOf(image.y) }
    var worldWidth by remember(image.id) { mutableFloatStateOf(image.width) }
    var worldHeight by remember(image.id) { mutableFloatStateOf(image.height) }
    var worldRotation by remember(image.id) { mutableFloatStateOf(image.rotationDegrees) }
    var isRotating by remember(image.id) { mutableStateOf(false) }
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    LaunchedEffect(image.x, image.y) {
        worldX = image.x
        worldY = image.y
    }
    LaunchedEffect(image.width, image.height) {
        worldWidth = image.width
        worldHeight = image.height
    }
    LaunchedEffect(image.rotationDegrees) {
        worldRotation = image.rotationDegrees
    }

    LaunchedEffect(livePillState, image.id, image.isSelected) {
        val pillState = livePillState ?: return@LaunchedEffect
        if (!image.isSelected) {
            if (pillState.imageId == image.id) {
                pillState.imageId = null
            }
            return@LaunchedEffect
        }
        snapshotFlow {
            listOf(worldX, worldY, worldWidth, worldHeight, worldRotation, isRotating)
        }.collect {
            pillState.imageId = image.id
            pillState.worldX = worldX
            pillState.worldY = worldY
            pillState.worldWidth = worldWidth
            pillState.worldHeight = worldHeight
            pillState.worldRotation = worldRotation
            pillState.isRotating = isRotating
        }
    }

    DisposableEffect(livePillState, image.id) {
        onDispose {
            if (livePillState?.imageId == image.id) {
                livePillState.imageId = null
            }
        }
    }

    val currentScaleProvider by rememberUpdatedState(scaleProvider)
    val currentLassoTransformProvider by rememberUpdatedState(liveLassoTransformProvider)
    val currentOnCommitMove by rememberUpdatedState(onCommitMove)
    val currentOnSnapMove by rememberUpdatedState(onSnapMove)
    val currentOnMoveEnd by rememberUpdatedState(onMoveEnd)
    val currentOnCommitResize by rememberUpdatedState(onCommitResize)
    val currentOnCommitRotate by rememberUpdatedState(onCommitRotate)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnToggleLock by rememberUpdatedState(onToggleLock)
    val currentOnCrop by rememberUpdatedState(onCrop)
    val currentOnBringForward by rememberUpdatedState(onBringForward)
    val currentOnBringBackward by rememberUpdatedState(onBringBackward)
    val currentOnDelete by rememberUpdatedState(onDelete)

    val selectionColor = Color(0xFF2563EB)
    val aspectRatio = remember(image.bitmap) {
        (image.bitmap.width.toFloat() / image.bitmap.height.toFloat()).coerceIn(0.2f, 5f)
    }

    // Fixed unscaled world dimensions in Dp.
    // The GPU graphicsLayer scales & translates this Box atomically on the RenderNode thread,
    // exactly matching DrawingSurface and PaperBackground without any CPU layout drift or subpixel jitter!
    val worldWidthDp = with(density) { worldWidth.toDp() }
    val worldHeightDp = with(density) { worldHeight.toDp() }

    val invScale = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
    val borderColor = if (image.isLocked) Color(0xFF64748B) else GoodnotesSelectionBlue

    Box(
        modifier = modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .graphicsLayer {
                val s = currentScaleProvider()
                val lt = currentLassoTransformProvider()
                val (topLeft, sc) = computeLassoVisualPlacement(worldX, worldY, worldWidth, worldHeight, lt)
                scaleX = s * sc
                scaleY = s * sc
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = topLeft.x * s + panXProvider()
                translationY = topLeft.y * s + panYProvider()
            }
            .requiredSize(width = worldWidthDp, height = worldHeightDp)
            .onGloballyPositioned { containerCoords = it }
    ) {
        // Rotatable content + dashed selection container + corner dots + right rotation lever
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val lt = currentLassoTransformProvider()
                    rotationZ = worldRotation + (lt?.rotationDeg ?: 0f)
                    transformOrigin = TransformOrigin.Center
                }
        ) {
            // Image Body (Flat, no drop shadow so transparent crops & stickers blend cleanly)
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(if (image.isSelected) 0.dp else 8.dp),
                color = Color.Transparent,
                shadowElevation = 0.dp
            ) {
                Image(
                    bitmap = image.bitmap,
                    contentDescription = "Imported Note Image",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(if (image.isSelected) 0.dp else 8.dp)),
                    contentScale = ContentScale.FillBounds
                )
            }

            if (image.isSelected) {
                DashedSelectionBorder(
                    color = borderColor,
                    strokeWidth = 1.5.dp,
                    invScale = invScale
                )
            }

            // Tap to Select (when unselected and selection is allowed, even if locked)
            if (!image.isSelected && isSelectionEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { currentOnSelect() }
                )
            }

            // Move Drag Handler (Active ONLY when intentionally selected and NOT locked)
            if (image.isSelected && !image.isLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(image.id) {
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
                                    worldX = image.x
                                    worldY = image.y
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
            }

            if (image.isSelected && !image.isLocked) {
                // 4 Goodnotes-style blue circular corner handles (Proportional Scaling)
                CornerDotHandle(
                    modifier = Modifier.align(Alignment.TopStart),
                    signX = -1f,
                    signY = -1f,
                    invScale = invScale,
                    color = GoodnotesSelectionBlue,
                    gestureKey = image.id,
                    onDrag = { dragAmount ->
                        val delta = -(dragAmount.x + dragAmount.y * aspectRatio) / 2f
                        val newWidth = (worldWidth + delta).coerceIn(100f, 2500f)
                        val newHeight = newWidth / aspectRatio
                        resizeKeepingOppositeAnchor(
                            oldX = worldX, oldY = worldY, oldW = worldWidth, oldH = worldHeight,
                            newW = newWidth, newH = newHeight,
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
                    gestureKey = image.id,
                    onDrag = { dragAmount ->
                        val delta = (dragAmount.x - dragAmount.y * aspectRatio) / 2f
                        val newWidth = (worldWidth + delta).coerceIn(100f, 2500f)
                        val newHeight = newWidth / aspectRatio
                        resizeKeepingOppositeAnchor(
                            oldX = worldX, oldY = worldY, oldW = worldWidth, oldH = worldHeight,
                            newW = newWidth, newH = newHeight,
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
                    gestureKey = image.id,
                    onDrag = { dragAmount ->
                        val delta = (-dragAmount.x + dragAmount.y * aspectRatio) / 2f
                        val newWidth = (worldWidth + delta).coerceIn(100f, 2500f)
                        val newHeight = newWidth / aspectRatio
                        resizeKeepingOppositeAnchor(
                            oldX = worldX, oldY = worldY, oldW = worldWidth, oldH = worldHeight,
                            newW = newWidth, newH = newHeight,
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
                    gestureKey = image.id,
                    onDrag = { dragAmount ->
                        val delta = (dragAmount.x + dragAmount.y * aspectRatio) / 2f
                        val newWidth = (worldWidth + delta).coerceIn(100f, 2500f)
                        val newHeight = newWidth / aspectRatio
                        resizeKeepingOppositeAnchor(
                            oldX = worldX, oldY = worldY, oldW = worldWidth, oldH = worldHeight,
                            newW = newWidth, newH = newHeight,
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
                    gestureKey = image.id,
                    invScale = invScale,
                    containerCoordsProvider = { containerCoords },
                    currentDegreesProvider = { worldRotation },
                    onRotatingChange = { isRotating = it },
                    onRotationChange = { newDeg -> worldRotation = newDeg },
                    onRotationCommit = { currentOnCommitRotate(worldRotation) }
                )
            }
        }

        // Floating Action Pill kept upright above the element (hidden while actively rotating)
        if (showInlinePill && image.isSelected && !isRotating) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isDarkTheme) Color(0xFF18181B).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.98f),
                border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE2E8F0)),
                shadowElevation = 6.dp,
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
                        translationY = -(extraTop + 48.dp.toPx() * inv)
                    }
            ) {
                ImageActionPillContent(
                    isLocked = image.isLocked,
                    isDarkTheme = isDarkTheme,
                    onToggleLock = currentOnToggleLock,
                    onCrop = currentOnCrop,
                    onBringForward = currentOnBringForward,
                    onBringBackward = currentOnBringBackward,
                    onDelete = currentOnDelete
                )
            }
        }
    }
}

@Composable
fun SelectedImageActionPillOverlay(
    image: ImageElement,
    livePillState: ImagePillLiveState?,
    isDarkTheme: Boolean,
    scaleProvider: () -> Float,
    panXProvider: () -> Float,
    panYProvider: () -> Float,
    onToggleLock: () -> Unit,
    onCrop: () -> Unit,
    onBringForward: () -> Unit,
    onBringBackward: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isActiveLive = livePillState?.imageId == image.id
    if (isActiveLive && livePillState?.isRotating == true) return

    val currentScaleProvider by rememberUpdatedState(scaleProvider)
    val currentPanXProvider by rememberUpdatedState(panXProvider)
    val currentPanYProvider by rememberUpdatedState(panYProvider)

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isDarkTheme) Color(0xFF18181B).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.98f),
        border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE2E8F0)),
        shadowElevation = 6.dp,
        modifier = modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .graphicsLayer {
                val useLive = livePillState != null && livePillState.imageId == image.id
                val wx = if (useLive) livePillState!!.worldX else image.x
                val wy = if (useLive) livePillState!!.worldY else image.y
                val ww = if (useLive) livePillState!!.worldWidth else image.width
                val wh = if (useLive) livePillState!!.worldHeight else image.height
                val wrot = if (useLive) livePillState!!.worldRotation else image.rotationDegrees

                val s = currentScaleProvider().coerceAtLeast(0.05f)
                val px = currentPanXProvider()
                val py = currentPanYProvider()
                val rad = Math.toRadians(wrot.toDouble())
                val extraTopWorld = ((kotlin.math.abs(kotlin.math.sin(rad)) * ww +
                    kotlin.math.abs(kotlin.math.cos(rad)) * wh - wh) / 2.0)
                    .toFloat().coerceAtLeast(0f)

                translationX = (wx + ww * 0.5f) * s + px - size.width * 0.5f
                translationY = (wy - extraTopWorld) * s + py - 48.dp.toPx()
            }
    ) {
        ImageActionPillContent(
            isLocked = image.isLocked,
            isDarkTheme = isDarkTheme,
            onToggleLock = onToggleLock,
            onCrop = onCrop,
            onBringForward = onBringForward,
            onBringBackward = onBringBackward,
            onDelete = onDelete
        )
    }
}

@Composable
private fun ImageActionPillContent(
    isLocked: Boolean,
    isDarkTheme: Boolean,
    onToggleLock: () -> Unit,
    onCrop: () -> Unit,
    onBringForward: () -> Unit,
    onBringBackward: () -> Unit,
    onDelete: () -> Unit
) {
    val pillText = if (isDarkTheme) Color(0xFFF4F4F5) else Color(0xFF0F172A)
    val pillDivider = if (isDarkTheme) Color(0xFF3F3F46) else Color(0xFFE2E8F0)
    val lockActionColor = if (isLocked) {
        Color(0xFF2563EB)
    } else {
        if (isDarkTheme) Color(0xFFA1A1AA) else Color(0xFF475569)
    }

    Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!isLocked) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.OpenWith,
                    contentDescription = "Geser",
                    tint = pillText,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Geser",
                    fontSize = 11.5.sp,
                    color = pillText,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(pillDivider)
            )
        }

        // Lock / Unlock
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onToggleLock() }
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                contentDescription = if (isLocked) "Buka Kunci" else "Kunci Posisi",
                tint = lockActionColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = if (isLocked) "Buka" else "Kunci",
                fontSize = 11.5.sp,
                color = lockActionColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }

        Box(
            modifier = Modifier
                .width(1.dp)
                .height(16.dp)
                .background(pillDivider)
        )

        // Crop (Freehand / Rectangle) when unlocked
        if (!isLocked) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onCrop() }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Crop,
                    contentDescription = "Crop Gambar",
                    tint = pillText,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Crop",
                    fontSize = 11.5.sp,
                    color = pillText,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(pillDivider)
            )
        }

        // Bring Forward / Bring Backward (icon only) when unlocked
        if (!isLocked) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable { onBringForward() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = BringForwardIcon,
                    contentDescription = "Bring Forward",
                    tint = pillText,
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable { onBringBackward() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = BringBackwardIcon,
                    contentDescription = "Bring Backward",
                    tint = pillText,
                    modifier = Modifier.size(16.dp)
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(pillDivider)
            )
        }

        // Red Trash Delete Icon (Goodnotes style)
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .clickable { onDelete() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Hapus Gambar",
                tint = Color(0xFFEF4444),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * High-priority floating badge for locked images.
 * Rendered above the Inking / DrawingSurface layer so users can tap to unlock at ANY time,
 * even when the Pen or Eraser tool is active, with zero z-index obstruction.
 * Compact circular badge that stays a crisp fixed size without covering the image graphic.
 */
@Composable
fun LockedImageBadge(
    image: ImageElement,
    scaleProvider: () -> Float,
    panXProvider: () -> Float,
    panYProvider: () -> Float,
    isDarkTheme: Boolean = false,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentScaleProvider by rememberUpdatedState(scaleProvider)
    val currentOnUnlock by rememberUpdatedState(onUnlock)

    val badgeBg = if (isDarkTheme) Color(0xFF18181B).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.92f)
    val badgeBorder = if (isDarkTheme) Color(0xFF3F3F46) else Color(0xFFE4E4E7)
    val badgeTint = if (isDarkTheme) Color(0xFFE4E4E7) else Color(0xFF52525B)

    Box(
        modifier = modifier
            .graphicsLayer {
                val s = currentScaleProvider()
                val boxSizePx = 32.dp.toPx()
                val insetPx = 4.dp.toPx()
                val worldBadgeX = (image.x + image.width - boxSizePx - insetPx).coerceAtLeast(image.x)
                val worldBadgeY = image.y + insetPx
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = worldBadgeX * s + panXProvider()
                translationY = worldBadgeY * s + panYProvider()
            }
            .size(32.dp)
            .clickable { currentOnUnlock() },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(badgeBg)
                .border(BorderStroke(1.dp, badgeBorder), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Buka Kunci Gambar",
                tint = badgeTint,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}
