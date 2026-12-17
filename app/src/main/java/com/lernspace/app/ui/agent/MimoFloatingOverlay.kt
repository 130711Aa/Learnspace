package com.lernspace.app.ui.agent

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.lernspace.app.ui.theme.LernspaceTextPrimary
import com.lernspace.app.ui.theme.LocalIsDarkTheme
import kotlin.math.roundToInt

object MimoOverlayState {
    var isOpen by mutableStateOf(false)
    // Normalized position within safe bounds (0f = start/top, 1f = end/bottom). Defaults to bottom-right.
    var fabFractionX by mutableFloatStateOf(1f)
    var fabFractionY by mutableFloatStateOf(1f)
}

@Composable
fun MimoFloatingOverlay(
    onNavigate: (String) -> Unit,
    backdropLayer: GraphicsLayer? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val isOpen = MimoOverlayState.isOpen
    val isBackgroundRunning = MimoAgentController.isRunning
    val hasUnreadReply = MimoAgentController.hasUnreadReply
    var overlayRootPos by remember { mutableStateOf(Offset.Zero) }
    var panelRootPos by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(isOpen) {
        if (isOpen) {
            MimoAgentController.hasUnreadReply = false
        }
    }

    BackHandler(enabled = isOpen) {
        MimoOverlayState.isOpen = false
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .zIndex(70f)
            .onGloballyPositioned { coords ->
                overlayRootPos = coords.positionInRoot()
            }
    ) {
        val isCompact = maxWidth < 600.dp
        val density = LocalDensity.current
        val haptic = LocalHapticFeedback.current
        val panelShape = RoundedCornerShape(24.dp)

        val fabSize = 54.dp
        val horizontalMargin = if (isCompact) 14.dp else 20.dp
        val topMargin = 64.dp
        val bottomMargin = 20.dp

        // Safe-area box so both the draggable FAB and its anchored popup panel
        // respect status/navigation bars & IME cleanly
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            val safeWidthPx = with(density) { maxWidth.toPx() }
            val safeHeightPx = with(density) { maxHeight.toPx() }
            val fabSizePx = with(density) { fabSize.toPx() }
            val minXPx = with(density) { horizontalMargin.toPx() }
            val maxXPx = (safeWidthPx - fabSizePx - minXPx).coerceAtLeast(minXPx)
            val minYPx = with(density) { topMargin.toPx() }
            val maxYPx = (safeHeightPx - fabSizePx - with(density) { bottomMargin.toPx() }).coerceAtLeast(minYPx)

            val spanX = (maxXPx - minXPx).coerceAtLeast(1f)
            val spanY = (maxYPx - minYPx).coerceAtLeast(1f)

            val currentXPx = minXPx + spanX * MimoOverlayState.fabFractionX.coerceIn(0f, 1f)
            val currentYPx = minYPx + spanY * MimoOverlayState.fabFractionY.coerceIn(0f, 1f)

            val panelHorizontalMarginPx = with(density) { (if (isCompact) 12.dp else 20.dp).toPx() }
            val panelGapPx = with(density) { 10.dp.toPx() }
            val panelWidthDp = if (isCompact) {
                (maxWidth - 24.dp).coerceAtLeast(240.dp)
            } else {
                400.dp.coerceAtMost(maxWidth - 40.dp)
            }
            val panelWidthPx = with(density) { panelWidthDp.toPx() }

            val fabCenterY = currentYPx + fabSizePx / 2f
            val openAbove = fabCenterY > safeHeightPx * 0.5f

            val maxAvailableVerticalPx = if (openAbove) {
                (currentYPx - panelGapPx - with(density) { 12.dp.toPx() }).coerceAtLeast(with(density) { 260.dp.toPx() })
            } else {
                (safeHeightPx - (currentYPx + fabSizePx + panelGapPx) - with(density) { 12.dp.toPx() }).coerceAtLeast(with(density) { 260.dp.toPx() })
            }
            val desiredPanelHeightPx = with(density) { (maxHeight * 0.68f).coerceIn(320.dp, 540.dp).toPx() }
            val panelHeightPx = desiredPanelHeightPx.coerceAtMost(maxAvailableVerticalPx)
            val panelHeightDp = with(density) { panelHeightPx.toDp() }

            val minPanelXPx = panelHorizontalMarginPx
            val maxPanelXPx = (safeWidthPx - panelWidthPx - panelHorizontalMarginPx).coerceAtLeast(minPanelXPx)
            val rawPanelXPx = currentXPx + (fabSizePx - panelWidthPx) * MimoOverlayState.fabFractionX.coerceIn(0f, 1f)
            val panelXPx = rawPanelXPx.coerceIn(minPanelXPx, maxPanelXPx)

            val minPanelYPx = with(density) { 12.dp.toPx() }
            val maxPanelYPx = (safeHeightPx - panelHeightPx - with(density) { 12.dp.toPx() }).coerceAtLeast(minPanelYPx)
            val rawPanelYPx = if (openAbove) {
                currentYPx - panelGapPx - panelHeightPx
            } else {
                currentYPx + fabSizePx + panelGapPx
            }
            val panelYPx = rawPanelYPx.coerceIn(minPanelYPx, maxPanelYPx)

            val originX = (((currentXPx + fabSizePx / 2f) - panelXPx) / panelWidthPx.coerceAtLeast(1f)).coerceIn(0.08f, 0.92f)
            val originY = if (openAbove) 1f else 0f

            // Non-modal Glassmorphism Pop-up Panel (dynamically anchored above/below & aligned to the circular button;
            // user can freely switch pages & interact with the rest of the app while open!)
            AnimatedVisibility(
                visible = isOpen,
                enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                    slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetY = { if (openAbove) it / 6 else -it / 6 }
                    ) +
                    scaleIn(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialScale = 0.92f,
                        transformOrigin = TransformOrigin(originX, originY)
                    ),
                exit = fadeOut(tween(130)) +
                    slideOutVertically(
                        animationSpec = tween(150, easing = FastOutSlowInEasing),
                        targetOffsetY = { if (openAbove) it / 8 else -it / 8 }
                    ) +
                    scaleOut(
                        animationSpec = tween(140),
                        targetScale = 0.94f,
                        transformOrigin = TransformOrigin(originX, originY)
                    ),
                modifier = Modifier
                    .offset { IntOffset(panelXPx.roundToInt(), panelYPx.roundToInt()) }
            ) {
                val glassFillBrush = if (isDark) {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xA60F172A),
                            Color(0x941E293B),
                            Color(0xA30F172A)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xA3FFFFFF),
                            Color(0x8CF1F5F9),
                            Color(0x9EFFFFFF)
                        )
                    )
                }

                val glassBorderBrush = if (isDark) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.08f)
                        )
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.96f),
                            Color.White.copy(alpha = 0.50f),
                            Color.Black.copy(alpha = 0.08f)
                        )
                    )
                }

                val panelOffsetX = panelRootPos.x - overlayRootPos.x
                val panelOffsetY = panelRootPos.y - overlayRootPos.y

                Box(
                    modifier = Modifier
                        .width(panelWidthDp)
                        .height(panelHeightDp)
                        .onGloballyPositioned { coords ->
                            panelRootPos = coords.positionInRoot()
                        }
                        .shadow(
                            elevation = 22.dp,
                            shape = panelShape,
                            ambientColor = if (isDark) Color.Black.copy(alpha = 0.55f) else Color(0xFF0F172A).copy(alpha = 0.16f),
                            spotColor = if (isDark) Color.Black.copy(alpha = 0.65f) else Color(0xFF0F172A).copy(alpha = 0.22f)
                        )
                        .clip(panelShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                ) {
                    // Real-time GPU Gaussian Backdrop Blur (API 31+ / Android 12+, matches Note Editor Liquid Glass)
                    if (backdropLayer != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    renderEffect = BlurEffect(
                                        radiusX = 28.dp.toPx(),
                                        radiusY = 28.dp.toPx(),
                                        edgeTreatment = TileMode.Clamp
                                    )
                                }
                                .drawBehind {
                                    translate(left = -panelOffsetX, top = -panelOffsetY) {
                                        drawLayer(backdropLayer)
                                    }
                                }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(glassFillBrush)
                            .border(1.2.dp, glassBorderBrush, panelShape)
                    ) {
                        MimoAgentScreen(
                            onNavigate = onNavigate,
                            isFloatingPanel = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Draggable Circular Floating Trigger Button (tap to toggle, hold ~220ms & drag to reposition anywhere)
            var isPressed by remember { mutableStateOf(false) }
            var isDragging by remember { mutableStateOf(false) }
            val buttonScale by animateFloatAsState(
                targetValue = when {
                    isDragging -> 1.12f
                    isPressed -> 0.92f
                    else -> 1f
                },
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "mimoFabScale"
            )

            val fabBgBrush = if (isDark) {
                Brush.linearGradient(listOf(Color(0xEB1E293B), Color(0xE00F172A)))
            } else {
                Brush.linearGradient(listOf(Color(0xF5FFFFFF), Color(0xEBF1F5F9)))
            }

            val fabBorderBrush = Brush.linearGradient(
                colors = if (isDragging) {
                    if (isDark) {
                        listOf(Color.White.copy(alpha = 0.72f), Color.White.copy(alpha = 0.32f))
                    } else {
                        listOf(Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.18f))
                    }
                } else if (isDark) {
                    listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.10f))
                } else {
                    listOf(Color.White.copy(alpha = 0.96f), Color.Black.copy(alpha = 0.12f))
                }
            )

            var fabCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

            Box(
                modifier = Modifier
                    .offset { IntOffset(currentXPx.roundToInt(), currentYPx.roundToInt()) }
                    .onGloballyPositioned { fabCoords = it }
                    .size(fabSize)
                    .graphicsLayer {
                        scaleX = buttonScale
                        scaleY = buttonScale
                    }
                    .pointerInput(spanX, spanY) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            isPressed = true
                            val touchSlop = viewConfiguration.touchSlop
                            var totalSlop = Offset.Zero
                            var liftedBeforeHold = false

                            // Short hold (~220ms) activates drag mode; releasing earlier triggers normal tap
                            val held = withTimeoutOrNull(220L) {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed) {
                                        liftedBeforeHold = true
                                        break
                                    }
                                    totalSlop += change.positionChange()
                                    if (totalSlop.getDistance() > touchSlop * 2f) {
                                        // User swiped quickly without holding -> cancel tap
                                        liftedBeforeHold = false
                                        break
                                    }
                                }
                            }

                            if (liftedBeforeHold) {
                                isPressed = false
                                MimoOverlayState.isOpen = !MimoOverlayState.isOpen
                                return@awaitEachGesture
                            }

                            if (held == null) {
                                // Timeout elapsed while still holding -> enter drag mode!
                                isDragging = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                var lastRootPos = fabCoords?.localToRoot(down.position)
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) break
                                        val coords = fabCoords
                                        val curRootPos = coords?.localToRoot(change.position)
                                        val delta = if (curRootPos != null && lastRootPos != null) {
                                            curRootPos - lastRootPos
                                        } else {
                                            change.positionChange()
                                        }
                                        lastRootPos = curRootPos
                                        if (delta != Offset.Zero) {
                                            val nextX = (minXPx + spanX * MimoOverlayState.fabFractionX + delta.x).coerceIn(minXPx, maxXPx)
                                            val nextY = (minYPx + spanY * MimoOverlayState.fabFractionY + delta.y).coerceIn(minYPx, maxYPx)
                                            MimoOverlayState.fabFractionX = ((nextX - minXPx) / spanX).coerceIn(0f, 1f)
                                            MimoOverlayState.fabFractionY = ((nextY - minYPx) / spanY).coerceIn(0f, 1f)
                                            change.consume()
                                        }
                                    }
                                } finally {
                                    isDragging = false
                                    isPressed = false
                                }
                            } else {
                                // Swiped out without holding
                                isPressed = false
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .shadow(
                            elevation = if (isDragging) 20.dp else 14.dp,
                            shape = CircleShape,
                            ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.16f),
                            spotColor = Color.Black.copy(alpha = if (isDark) 0.65f else 0.22f)
                        )
                        .clip(CircleShape)
                        .background(fabBgBrush)
                        .border(if (isDragging) 1.6.dp else 1.2.dp, fabBorderBrush, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBackgroundRunning && !isOpen) {
                        CircularProgressIndicator(
                            color = LernspaceTextPrimary,
                            trackColor = LernspaceTextPrimary.copy(alpha = 0.14f),
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.fillMaxSize().padding(2.dp)
                        )
                    }

                    AnimatedContent(
                        targetState = isOpen,
                        transitionSpec = {
                            fadeIn(tween(150)) + scaleIn(initialScale = 0.75f) togetherWith
                                fadeOut(tween(110)) + scaleOut(targetScale = 0.75f)
                        },
                        label = "mimoFabIcon"
                    ) { open ->
                        Icon(
                            imageVector = if (open) Icons.Filled.KeyboardArrowDown else Icons.Filled.AutoAwesome,
                            contentDescription = if (open) "Tutup Mimo" else "Buka Mimo AI",
                            tint = LernspaceTextPrimary,
                            modifier = Modifier.size(if (open) 24.dp else 22.dp)
                        )
                    }
                }

                // Unread completion badge when Mimo finished in the background while panel was closed
                if (hasUnreadReply && !isOpen && !isBackgroundRunning) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 2.dp, end = 2.dp)
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color.White else Color.Black)
                            .border(2.dp, if (isDark) Color(0xFF0F172A) else Color.White, CircleShape)
                    )
                }
            }
        }
    }
}
