package com.lernspace.app.ui.handbook

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.core.i18n.l10n
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.LocalIsDarkTheme
import com.lernspace.app.ui.theme.LernspaceBorder
import com.lernspace.app.ui.theme.LernspaceSurface
import com.lernspace.app.ui.theme.LernspaceSurfaceCard
import com.lernspace.app.ui.theme.LernspaceSurfaceLow
import com.lernspace.app.ui.theme.LernspaceTextPrimary
import com.lernspace.app.ui.theme.LernspaceTextSecondary
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Movable, resizable Picture-in-Picture floating Handbook window inside NoteEditorScreen.
 * Modeled after MimoFloatingSimWindow so users can peek at formulas or the Periodic Table
 * without interrupting handwritten notes.
 */
@Composable
fun FloatingHandbookWindow(
    isDarkTheme: Boolean = LocalIsDarkTheme.current,
    onFocus: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onClose()
    }

    val density = LocalDensity.current.density
    val config = LocalConfiguration.current
    val screenWidthPx = config.screenWidthDp * density
    val screenHeightPx = config.screenHeightDp * density

    var isFullscreen by remember { mutableStateOf(false) }
    var windowWidthDp by remember { mutableFloatStateOf(560f) }
    var windowHeightDp by remember { mutableFloatStateOf(480f) }

    var windowOffsetX by remember { mutableFloatStateOf(48f * density) }
    var windowOffsetY by remember { mutableFloatStateOf(96f * density) }

    CompositionLocalProvider(LocalIsDarkTheme provides isDarkTheme) {
        Box(modifier = modifier.fillMaxSize()) {
            if (isFullscreen) {
                Surface(
                    color = LernspaceSurface,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                onFocus()
                            }
                        }
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        HandbookWindowHeader(
                            isFullscreen = true,
                            onToggleFullscreen = { isFullscreen = false },
                            onClose = onClose
                        )
                        HorizontalDivider(color = LernspaceBorder, thickness = 1.dp)
                        HandbookBrowserContent(
                            isCompact = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                val winW = windowWidthDp.coerceIn(360f, config.screenWidthDp.toFloat() - 20f)
                val winH = windowHeightDp.coerceIn(320f, config.screenHeightDp.toFloat() - 40f)

                Surface(
                    modifier = Modifier
                        .offset { IntOffset(windowOffsetX.roundToInt(), windowOffsetY.roundToInt()) }
                        .width(winW.dp)
                        .height(winH.dp)
                        .shadow(18.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.2.dp, LernspaceBorder, RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                onFocus()
                            }
                        },
                    color = LernspaceSurface
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            HandbookWindowHeader(
                                isFullscreen = false,
                                onToggleFullscreen = { isFullscreen = true },
                                onClose = onClose,
                                headerModifier = Modifier.pointerInput(winW, winH, screenWidthPx, screenHeightPx) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val winPxW = winW * density
                                        val winPxH = winH * density
                                        windowOffsetX = (windowOffsetX + dragAmount.x)
                                            .coerceIn(8f, max(8f, screenWidthPx - winPxW))
                                        windowOffsetY = (windowOffsetY + dragAmount.y)
                                            .coerceIn(8f, max(8f, screenHeightPx - winPxH))
                                    }
                                }
                            )
                            HorizontalDivider(color = LernspaceBorder, thickness = 1.dp)
                            HandbookBrowserContent(
                                isCompact = winW < 620f,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Freeform Continuous Corner Drag-Resize Handle (Bottom-Right, matches FloatingGraphWindow)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val deltaDpX = dragAmount.x / density
                                        val deltaDpY = dragAmount.y / density
                                        windowWidthDp = (windowWidthDp + deltaDpX)
                                            .coerceIn(360f, config.screenWidthDp.toFloat() - 20f)
                                        windowHeightDp = (windowHeightDp + deltaDpY)
                                            .coerceIn(320f, config.screenHeightDp.toFloat() - 40f)
                                    }
                                },
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .size(16.dp)
                                    .padding(end = 4.dp, bottom = 4.dp)
                            ) {
                                val w = size.width
                                val h = size.height
                                val gripColor = if (isDarkTheme) Color(0xFF6B7280) else Color(0xFF94A3B8)
                                drawLine(gripColor, Offset(w * 0.75f, h), Offset(w, h * 0.75f), strokeWidth = 2.2f, cap = StrokeCap.Round)
                                drawLine(gripColor, Offset(w * 0.45f, h), Offset(w, h * 0.45f), strokeWidth = 2.2f, cap = StrokeCap.Round)
                                drawLine(gripColor, Offset(w * 0.15f, h), Offset(w, h * 0.15f), strokeWidth = 2.2f, cap = StrokeCap.Round)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HandbookWindowHeader(
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onClose: () -> Unit,
    headerModifier: Modifier = Modifier
) {
    Row(
        modifier = headerModifier
            .fillMaxWidth()
            .height(44.dp)
            .background(LernspaceSurfaceCard)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!isFullscreen) {
            Icon(
                imageVector = Icons.Filled.DragIndicator,
                contentDescription = "Drag Handbook",
                tint = LernspaceTextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
        Surface(
            shape = RoundedCornerShape(7.dp),
            color = AccentBlue.copy(alpha = 0.14f),
            modifier = Modifier.size(26.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.AutoStories,
                    contentDescription = null,
                    tint = AccentBlue,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Text(
            text = l10n("Handbook", "Buku Saku"),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = LernspaceTextPrimary
        )
        Text(
            text = l10n("Reference & Periodic Table", "Referensi & Tabel Periodik"),
            fontSize = 11.5.sp,
            color = LernspaceTextSecondary,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Surface(
            shape = CircleShape,
            color = LernspaceSurfaceLow,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleFullscreen)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                    contentDescription = if (isFullscreen) "Exit Fullscreen" else "Fullscreen",
                    tint = LernspaceTextPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Surface(
            shape = CircleShape,
            color = LernspaceSurfaceLow,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onClose)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close Handbook",
                    tint = LernspaceTextPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
