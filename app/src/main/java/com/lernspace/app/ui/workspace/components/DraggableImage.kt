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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.ui.workspace.model.ImageElement

@Composable
fun DraggableImage(
    image: ImageElement,
    isDarkTheme: Boolean = false,
    scaleProvider: () -> Float = { 1f },
    panXProvider: () -> Float = { 0f },
    panYProvider: () -> Float = { 0f },
    onCommitMove: (Float, Float) -> Unit,
    onCommitResize: (Float, Float) -> Unit,
    onSelect: () -> Unit,
    onToggleLock: () -> Unit = {},
    onCrop: () -> Unit = {},
    onDelete: () -> Unit,
    isSelectionEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var worldX by remember(image.id) { mutableFloatStateOf(image.x) }
    var worldY by remember(image.id) { mutableFloatStateOf(image.y) }
    var worldWidth by remember(image.id) { mutableFloatStateOf(image.width) }
    var worldHeight by remember(image.id) { mutableFloatStateOf(image.height) }

    LaunchedEffect(image.x, image.y) {
        worldX = image.x
        worldY = image.y
    }
    LaunchedEffect(image.width, image.height) {
        worldWidth = image.width
        worldHeight = image.height
    }

    val currentScaleProvider by rememberUpdatedState(scaleProvider)
    val currentOnCommitMove by rememberUpdatedState(onCommitMove)
    val currentOnCommitResize by rememberUpdatedState(onCommitResize)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentOnToggleLock by rememberUpdatedState(onToggleLock)
    val currentOnCrop by rememberUpdatedState(onCrop)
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

    Box(
        modifier = modifier
            .wrapContentSize(Alignment.TopStart, unbounded = true)
            .graphicsLayer {
                val s = currentScaleProvider()
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = worldX * s + panXProvider()
                translationY = worldY * s + panYProvider()
            }
            .requiredSize(width = worldWidthDp, height = worldHeightDp)
    ) {
        // Image Body with crisp Goodnotes-style rectangular selection frame when selected
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (image.isSelected) {
                        val borderColor = if (image.isLocked) Color(0xFF64748B) else selectionColor
                        Modifier
                            .shadow(6.dp, RoundedCornerShape(0.dp))
                            .border(2.dp, borderColor, RoundedCornerShape(0.dp))
                    } else {
                        Modifier.shadow(2.dp, RoundedCornerShape(8.dp))
                    }
                ),
            shape = RoundedCornerShape(if (image.isSelected) 0.dp else 8.dp),
            color = Color.White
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

        // Tap to Select (when unselected and selection is allowed, even if locked)
        // Multi-touch gestures (zoom/pan) pass cleanly to the canvas with zero accidental movement!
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
                        detectDragGestures(
                            onDragEnd = { currentOnCommitMove(worldX, worldY) },
                            onDragCancel = {
                                worldX = image.x
                                worldY = image.y
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                // Inside graphicsLayer(scaleX = scale, scaleY = scale), dragAmount is already in world units.
                                worldX += dragAmount.x
                                worldY += dragAmount.y
                            }
                        )
                    }
            )
        }



        // Overlay Controls when Image is Selected (Goodnotes Universal Object Menu + Corner/Edge Handles)
        if (image.isSelected) {
            val pillBg = if (isDarkTheme) Color(0xFF18181B).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.98f)
            val pillBorder = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE2E8F0)
            val pillText = if (isDarkTheme) Color(0xFFF4F4F5) else Color(0xFF0F172A)
            val pillDivider = if (isDarkTheme) Color(0xFF3F3F46) else Color(0xFFE2E8F0)
            val lockActionColor = if (image.isLocked) {
                Color(0xFF2563EB)
            } else {
                if (isDarkTheme) Color(0xFFA1A1AA) else Color(0xFF475569)
            }

            // Universal Object Menu Pill centered above the selected image (counter-scaled so it stays crisp & tappable)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = pillBg,
                border = BorderStroke(1.dp, pillBorder),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        val inv = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
                        scaleX = inv
                        scaleY = inv
                        translationY = -44.dp.toPx() * inv
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!image.isLocked) {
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
                                fontWeight = FontWeight.Medium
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
                            .clickable { currentOnToggleLock() }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (image.isLocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                            contentDescription = if (image.isLocked) "Buka Kunci" else "Kunci Posisi",
                            tint = lockActionColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (image.isLocked) "Buka" else "Kunci",
                            fontSize = 11.5.sp,
                            color = lockActionColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(16.dp)
                            .background(pillDivider)
                    )

                    // Crop (Freehand / Rectangle) when unlocked
                    if (!image.isLocked) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { currentOnCrop() }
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
                                fontWeight = FontWeight.SemiBold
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
                            .clickable { currentOnDelete() },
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

            if (!image.isLocked) {
                // 4 Edge Circle Handles (Top, Bottom, Left, Right) for width/height adjustment
                // Left Edge
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = (-16).dp)
                        .size(32.dp)
                        .pointerInput(image.id) {
                            detectDragGestures(
                                onDragEnd = {
                                    currentOnCommitMove(worldX, worldY)
                                    currentOnCommitResize(worldWidth, worldHeight)
                                },
                                onDragCancel = {
                                    currentOnCommitMove(worldX, worldY)
                                    currentOnCommitResize(worldWidth, worldHeight)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val newW = (worldWidth - dragAmount.x).coerceIn(80f, 2500f)
                                    val actualDelta = worldWidth - newW
                                    worldX += actualDelta
                                    worldWidth = newW
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                val inv = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
                                scaleX = inv; scaleY = inv
                            }
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(selectionColor)
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                }

                // Right Edge
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .offset(x = 16.dp)
                        .size(32.dp)
                        .pointerInput(image.id) {
                            detectDragGestures(
                                onDragEnd = { currentOnCommitResize(worldWidth, worldHeight) },
                                onDragCancel = { currentOnCommitResize(worldWidth, worldHeight) },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    worldWidth = (worldWidth + dragAmount.x).coerceIn(80f, 2500f)
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                val inv = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
                                scaleX = inv; scaleY = inv
                            }
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(selectionColor)
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                }

                // Top Edge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-16).dp)
                        .size(32.dp)
                        .pointerInput(image.id) {
                            detectDragGestures(
                                onDragEnd = {
                                    currentOnCommitMove(worldX, worldY)
                                    currentOnCommitResize(worldWidth, worldHeight)
                                },
                                onDragCancel = {
                                    currentOnCommitMove(worldX, worldY)
                                    currentOnCommitResize(worldWidth, worldHeight)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val newH = (worldHeight - dragAmount.y).coerceIn(80f, 2500f)
                                    val actualDelta = worldHeight - newH
                                    worldY += actualDelta
                                    worldHeight = newH
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                val inv = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
                                scaleX = inv; scaleY = inv
                            }
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(selectionColor)
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                }

                // Bottom Edge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 16.dp)
                        .size(32.dp)
                        .pointerInput(image.id) {
                            detectDragGestures(
                                onDragEnd = { currentOnCommitResize(worldWidth, worldHeight) },
                                onDragCancel = { currentOnCommitResize(worldWidth, worldHeight) },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    worldHeight = (worldHeight + dragAmount.y).coerceIn(80f, 2500f)
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                val inv = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
                                scaleX = inv; scaleY = inv
                            }
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(selectionColor)
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                }

                // 4 Corner White Square Handles (Proportional Scaling)
                // Top-Left Corner
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-18).dp, y = (-18).dp)
                        .size(36.dp)
                        .pointerInput(image.id) {
                            detectDragGestures(
                                onDragEnd = {
                                    currentOnCommitMove(worldX, worldY)
                                    currentOnCommitResize(worldWidth, worldHeight)
                                },
                                onDragCancel = {
                                    currentOnCommitMove(worldX, worldY)
                                    currentOnCommitResize(worldWidth, worldHeight)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val delta = -(dragAmount.x + dragAmount.y * aspectRatio) / 2f
                                    val newWidth = (worldWidth + delta).coerceIn(100f, 2500f)
                                    val newHeight = newWidth / aspectRatio
                                    worldX += (worldWidth - newWidth)
                                    worldY += (worldHeight - newHeight)
                                    worldWidth = newWidth
                                    worldHeight = newHeight
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                val inv = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
                                scaleX = inv; scaleY = inv
                            }
                            .size(12.dp)
                            .shadow(2.dp)
                            .background(Color.White)
                            .border(1.8.dp, selectionColor)
                    )
                }

                // Top-Right Corner
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 18.dp, y = (-18).dp)
                        .size(36.dp)
                        .pointerInput(image.id) {
                            detectDragGestures(
                                onDragEnd = {
                                    currentOnCommitMove(worldX, worldY)
                                    currentOnCommitResize(worldWidth, worldHeight)
                                },
                                onDragCancel = {
                                    currentOnCommitMove(worldX, worldY)
                                    currentOnCommitResize(worldWidth, worldHeight)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val delta = (dragAmount.x - dragAmount.y * aspectRatio) / 2f
                                    val newWidth = (worldWidth + delta).coerceIn(100f, 2500f)
                                    val newHeight = newWidth / aspectRatio
                                    worldY += (worldHeight - newHeight)
                                    worldWidth = newWidth
                                    worldHeight = newHeight
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                val inv = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
                                scaleX = inv; scaleY = inv
                            }
                            .size(12.dp)
                            .shadow(2.dp)
                            .background(Color.White)
                            .border(1.8.dp, selectionColor)
                    )
                }

                // Bottom-Left Corner
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (-18).dp, y = 18.dp)
                        .size(36.dp)
                        .pointerInput(image.id) {
                            detectDragGestures(
                                onDragEnd = {
                                    currentOnCommitMove(worldX, worldY)
                                    currentOnCommitResize(worldWidth, worldHeight)
                                },
                                onDragCancel = {
                                    currentOnCommitMove(worldX, worldY)
                                    currentOnCommitResize(worldWidth, worldHeight)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val delta = (-dragAmount.x + dragAmount.y * aspectRatio) / 2f
                                    val newWidth = (worldWidth + delta).coerceIn(100f, 2500f)
                                    val newHeight = newWidth / aspectRatio
                                    worldX += (worldWidth - newWidth)
                                    worldWidth = newWidth
                                    worldHeight = newHeight
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                val inv = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
                                scaleX = inv; scaleY = inv
                            }
                            .size(12.dp)
                            .shadow(2.dp)
                            .background(Color.White)
                            .border(1.8.dp, selectionColor)
                    )
                }

                // Bottom-Right Corner
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 18.dp, y = 18.dp)
                        .size(36.dp)
                        .pointerInput(image.id) {
                            detectDragGestures(
                                onDragEnd = { currentOnCommitResize(worldWidth, worldHeight) },
                                onDragCancel = { currentOnCommitResize(worldWidth, worldHeight) },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val delta = (dragAmount.x + dragAmount.y * aspectRatio) / 2f
                                    val newWidth = (worldWidth + delta).coerceIn(100f, 2500f)
                                    worldWidth = newWidth
                                    worldHeight = newWidth / aspectRatio
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                val inv = 1f / currentScaleProvider().coerceIn(0.4f, 3.5f)
                                scaleX = inv; scaleY = inv
                            }
                            .size(12.dp)
                            .shadow(2.dp)
                            .background(Color.White)
                            .border(1.8.dp, selectionColor)
                    )
                }
            }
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
