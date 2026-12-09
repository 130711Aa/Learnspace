package com.lernspace.app.ui.workspace.redpen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.core.i18n.l10n
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.components.MarkdownLatexContent
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private val RedPenCrimson = Color(0xFFDC2626)
private val RedPenCrimsonLight = Color(0xFFEF4444)
private val RedPenAmber = Color(0xFFD97706)
private val RedPenAmberLight = Color(0xFFF59E0B)
private val RedPenEmerald = Color(0xFF059669)
private val RedPenEmeraldLight = Color(0xFF10B981)

/**
 * Non-blocking canvas markup layer rendering soft line highlights and wavy red-pen underlines
 * directly over the user's handwritten or typed solution steps.
 */
@Composable
fun RedPenMarkupLayer(
    session: RedPenSession,
    scaleProvider: () -> Float,
    panXProvider: () -> Float,
    panYProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        val scale = scaleProvider()
        val panX = panXProvider()
        val panY = panYProvider()
        val padPx = 8.dp.toPx()
        val cornerPx = 8.dp.toPx()

        for (annotation in session.annotations) {
            val bounds = annotation.line.bounds
            val left = panX + bounds.left * scale - padPx
            val top = panY + bounds.top * scale - padPx * 0.6f
            val width = (bounds.width * scale + padPx * 2f).coerceAtLeast(32f)
            val height = (bounds.height * scale + padPx * 1.2f).coerceAtLeast(24f)

            if (left + width < -40f || left > size.width + 40f || top + height < -40f || top > size.height + 40f) {
                continue
            }

            val isFocused = session.activeLineNumber == annotation.line.lineNumber
            when (annotation.feedback.severity) {
                RedPenSeverity.ERROR -> {
                    val fillAlpha = if (isFocused) 0.20f else 0.10f
                    drawRoundRect(
                        color = RedPenCrimsonLight.copy(alpha = fillAlpha),
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                    )
                    drawRoundRect(
                        color = RedPenCrimson.copy(alpha = if (isFocused) 0.92f else 0.58f),
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = DrawStroke(width = if (isFocused) 2.2.dp.toPx() else 1.4.dp.toPx())
                    )

                    // Signature wavy red-pen underline along the bottom edge of the mistaken line
                    val waveY = top + height + 3.dp.toPx()
                    val waveAmp = 2.6.dp.toPx()
                    val waveHalfPeriod = 7.dp.toPx()
                    val wavePath = Path().apply {
                        moveTo(left + 2f, waveY)
                        var x = left + 2f
                        val endX = left + width - 2f
                        while (x < endX) {
                            val nextX = (x + waveHalfPeriod).coerceAtMost(endX)
                            val phase = ((x - left) / waveHalfPeriod) * PI.toFloat()
                            val yOff = sin(phase) * waveAmp
                            lineTo(nextX, waveY + yOff)
                            x += waveHalfPeriod * 0.5f
                        }
                    }
                    drawPath(
                        path = wavePath,
                        color = RedPenCrimson.copy(alpha = if (isFocused) 0.95f else 0.72f),
                        style = DrawStroke(
                            width = if (isFocused) 2.4.dp.toPx() else 1.8.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                RedPenSeverity.WARNING -> {
                    val fillAlpha = if (isFocused) 0.16f else 0.08f
                    drawRoundRect(
                        color = RedPenAmberLight.copy(alpha = fillAlpha),
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                    )
                    drawRoundRect(
                        color = RedPenAmber.copy(alpha = if (isFocused) 0.88f else 0.55f),
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = DrawStroke(
                            width = if (isFocused) 2.dp.toPx() else 1.3.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                    )
                }

                RedPenSeverity.CORRECT -> {
                    if (isFocused) {
                        drawRoundRect(
                            color = RedPenEmeraldLight.copy(alpha = 0.12f),
                            topLeft = Offset(left, top),
                            size = Size(width, height),
                            cornerRadius = CornerRadius(cornerPx, cornerPx)
                        )
                        drawRoundRect(
                            color = RedPenEmerald.copy(alpha = 0.72f),
                            topLeft = Offset(left, top),
                            size = Size(width, height),
                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                            style = DrawStroke(width = 1.6.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clickable margin badges (`L1 ✓`, `L2 !`, `L3 ~`) anchored beside each annotated line.
 * Placed outside the pan/zoom gesture detector so taps never conflict with drawing or panning.
 */
@Composable
fun RedPenLineBadgesOverlay(
    session: RedPenSession,
    viewportSize: IntSize,
    scaleProvider: () -> Float,
    panXProvider: () -> Float,
    panYProvider: () -> Float,
    onSelectLine: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (viewportSize.width <= 0 || viewportSize.height <= 0) return
    val density = LocalDensity.current
    val scale = scaleProvider()
    val panX = panXProvider()
    val panY = panYProvider()

    val badgeWidthPx = with(density) { 46.dp.toPx() }
    val badgeHeightPx = with(density) { 24.dp.toPx() }
    val padPx = with(density) { 8.dp.toPx() }

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        for (annotation in session.annotations) {
            val line = annotation.line
            val bounds = line.bounds
            val lineScreenLeft = panX + bounds.left * scale - padPx
            val lineScreenTop = panY + bounds.top * scale
            val lineScreenBottom = panY + bounds.bottom * scale

            if (lineScreenBottom < 40f || lineScreenTop > viewportSize.height - 20f) continue
            if (lineScreenLeft > viewportSize.width + 60f || (panX + bounds.right * scale) < -40f) continue

            val centerY = (lineScreenTop + lineScreenBottom) * 0.5f - badgeHeightPx * 0.5f
            val xPx = (lineScreenLeft - badgeWidthPx - 6f)
                .coerceIn(10f, (viewportSize.width - badgeWidthPx - 10f).coerceAtLeast(10f))
            val yPx = centerY.coerceIn(68f, (viewportSize.height - badgeHeightPx - 12f).coerceAtLeast(68f))

            val isFocused = session.activeLineNumber == line.lineNumber
            val severity = annotation.feedback.severity
            val badgeBg = when (severity) {
                RedPenSeverity.ERROR -> if (isFocused) RedPenCrimson else Color(0xFFFEF2F2)
                RedPenSeverity.WARNING -> if (isFocused) RedPenAmber else Color(0xFFFFFBEB)
                RedPenSeverity.CORRECT -> if (isFocused) RedPenEmerald else Color(0xFFECFDF5)
            }
            val badgeFg = when {
                isFocused -> Color.White
                severity == RedPenSeverity.ERROR -> RedPenCrimson
                severity == RedPenSeverity.WARNING -> RedPenAmber
                else -> RedPenEmerald
            }
            val badgeBorder = when (severity) {
                RedPenSeverity.ERROR -> RedPenCrimson.copy(alpha = 0.7f)
                RedPenSeverity.WARNING -> RedPenAmber.copy(alpha = 0.7f)
                RedPenSeverity.CORRECT -> RedPenEmerald.copy(alpha = 0.6f)
            }
            val marker = when (severity) {
                RedPenSeverity.ERROR -> "!"
                RedPenSeverity.WARNING -> "~"
                RedPenSeverity.CORRECT -> "✓"
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeBg,
                border = BorderStroke(if (isFocused) 1.5.dp else 1.dp, badgeBorder),
                shadowElevation = if (isFocused) 6.dp else 2.dp,
                modifier = Modifier
                    .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onSelectLine(line.lineNumber) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "L${line.lineNumber}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg
                    )
                    Text(
                        text = marker,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = badgeFg
                    )
                }
            }
        }
    }
}

/**
 * Computes a smart non-overlapping screen offset for [RedPenTutorCard] near [selectionScreenRect]:
 * tries Right -> Left -> Below -> Above before falling back to top-right inside safe margins.
 */
fun computeSmartRedPenCardOffset(
    selectionScreenRect: Rect?,
    cardWidthPx: Float,
    cardHeightPx: Float,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    safeTopPx: Float,
    safeSidePx: Float,
    safeBottomPx: Float,
    gapPx: Float
): Offset {
    val maxLeft = (viewportWidthPx - safeSidePx - cardWidthPx).coerceAtLeast(safeSidePx)
    val maxTop = (viewportHeightPx - safeBottomPx - cardHeightPx).coerceAtLeast(safeTopPx)

    if (selectionScreenRect == null || viewportWidthPx <= 0f || viewportHeightPx <= 0f) {
        return Offset(maxLeft, safeTopPx)
    }

    val sLeft = selectionScreenRect.left
    val sTop = selectionScreenRect.top
    val sRight = selectionScreenRect.right
    val sBottom = selectionScreenRect.bottom

    // 1. Right of handwriting
    if (sRight + gapPx + cardWidthPx <= viewportWidthPx - safeSidePx) {
        return Offset(
            x = (sRight + gapPx).coerceIn(safeSidePx, maxLeft),
            y = sTop.coerceIn(safeTopPx, maxTop)
        )
    }

    // 2. Left of handwriting
    if (sLeft - gapPx - cardWidthPx >= safeSidePx) {
        return Offset(
            x = (sLeft - gapPx - cardWidthPx).coerceIn(safeSidePx, maxLeft),
            y = sTop.coerceIn(safeTopPx, maxTop)
        )
    }

    // 3. Below handwriting
    if (sBottom + gapPx + cardHeightPx <= viewportHeightPx - safeBottomPx) {
        return Offset(
            x = sLeft.coerceIn(safeSidePx, maxLeft),
            y = (sBottom + gapPx).coerceIn(safeTopPx, maxTop)
        )
    }

    // 4. Above handwriting
    if (sTop - gapPx - cardHeightPx >= safeTopPx) {
        return Offset(
            x = sLeft.coerceIn(safeSidePx, maxLeft),
            y = (sTop - gapPx - cardHeightPx).coerceIn(safeTopPx, maxTop)
        )
    }

    // 5. Fallback: safe top-right
    return Offset(maxLeft, safeTopPx)
}

/**
 * Draggable, collapsible Socratic Red Pen tutor card anchored near the checked handwriting.
 */
@Composable
fun RedPenTutorCard(
    session: RedPenSession?,
    isChecking: Boolean,
    errorMessage: String?,
    isMinimized: Boolean,
    viewportSize: IntSize,
    anchorBounds: Rect? = null,
    scaleProvider: () -> Float = { 1f },
    panXProvider: () -> Float = { 0f },
    panYProvider: () -> Float = { 0f },
    onToggleMinimize: () -> Unit,
    onSelectLine: (Int) -> Unit,
    onToggleDeeperHint: () -> Unit,
    onRecheck: () -> Unit,
    onDiscussInMimo: () -> Unit,
    onDismiss: () -> Unit,
    onCancelCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    var dragOffsetX by remember(session?.id, isChecking, errorMessage) { mutableFloatStateOf(0f) }
    var dragOffsetY by remember(session?.id, isChecking, errorMessage) { mutableFloatStateOf(0f) }
    val isDark = LocalIsDarkTheme.current

    val safeTopPx = with(density) { 118.dp.toPx() }
    val safeSidePx = with(density) { 16.dp.toPx() }
    val safeBottomPx = with(density) { 28.dp.toPx() }
    val gapPx = with(density) { 20.dp.toPx() }

    val estimatedW = if (cardSize.width > 0) {
        cardSize.width.toFloat()
    } else {
        with(density) {
            when {
                isChecking -> 230.dp.toPx()
                isMinimized -> 195.dp.toPx()
                else -> 340.dp.toPx()
            }
        }
    }
    val estimatedH = if (cardSize.height > 0) {
        cardSize.height.toFloat()
    } else {
        with(density) {
            when {
                isChecking -> 44.dp.toPx()
                isMinimized -> 40.dp.toPx()
                else -> 280.dp.toPx()
            }
        }
    }

    val anchorScreenRect = remember(session?.id, anchorBounds, isChecking, errorMessage, viewportSize) {
        anchorBounds?.let { b ->
            val s = scaleProvider()
            val px = panXProvider()
            val py = panYProvider()
            Rect(
                left = px + b.left * s,
                top = py + b.top * s,
                right = px + b.right * s,
                bottom = py + b.bottom * s
            )
        }
    }

    val baseOffset = remember(
        session?.id,
        anchorScreenRect,
        estimatedW,
        estimatedH,
        viewportSize,
        isChecking,
        isMinimized,
        errorMessage
    ) {
        computeSmartRedPenCardOffset(
            selectionScreenRect = anchorScreenRect,
            cardWidthPx = estimatedW,
            cardHeightPx = estimatedH,
            viewportWidthPx = viewportSize.width.toFloat(),
            viewportHeightPx = viewportSize.height.toFloat(),
            safeTopPx = safeTopPx,
            safeSidePx = safeSidePx,
            safeBottomPx = safeBottomPx,
            gapPx = gapPx
        )
    }

    val maxLeft = (viewportSize.width.toFloat() - safeSidePx - estimatedW).coerceAtLeast(safeSidePx)
    val maxTop = (viewportSize.height.toFloat() - safeBottomPx - estimatedH).coerceAtLeast(safeTopPx)
    val clampedX = (baseOffset.x + dragOffsetX).coerceIn(safeSidePx, maxLeft)
    val clampedY = (baseOffset.y + dragOffsetY).coerceIn(safeTopPx, maxTop)

    Box(
        modifier = modifier
            .onSizeChanged { cardSize = it }
            .offset {
                IntOffset(clampedX.roundToInt(), clampedY.roundToInt())
            }
    ) {
        when {
            isChecking -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LernspaceSurfaceCard,
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.2.dp, RedPenCrimson.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.2.dp,
                            color = RedPenCrimson
                        )
                        Text(
                            text = l10n("Red Pen checking steps...", "Red Pen memeriksa langkah..."),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LernspaceTextPrimary
                        )
                        IconButton(
                            onClick = onCancelCheck,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = l10n("Cancel", "Batal"),
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            errorMessage != null -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LernspaceSurfaceCard,
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, RedPenCrimson.copy(alpha = 0.5f)),
                    modifier = Modifier.widthIn(min = 240.dp, max = 330.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.ErrorOutline, null, tint = RedPenCrimson, modifier = Modifier.size(18.dp))
                            Text(
                                text = l10n("Red Pen Unavailable", "Red Pen Gagal Memeriksa"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Filled.Close, null, tint = LernspaceTextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            text = errorMessage,
                            fontSize = 12.sp,
                            color = LernspaceTextSecondary,
                            lineHeight = 17.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(l10n("Close", "Tutup"), fontSize = 12.sp, color = LernspaceTextSecondary)
                            }
                            Button(
                                onClick = onRecheck,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RedPenCrimson),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(l10n("Retry", "Coba Lagi"), fontSize = 12.sp, color = Color.White)
                            }
                        }
                    }
                }
            }

            session != null -> {
                val errorCount = session.annotations.count { it.feedback.severity == RedPenSeverity.ERROR }
                val warningCount = session.annotations.count { it.feedback.severity == RedPenSeverity.WARNING }
                val verdictColor = when {
                    errorCount > 0 || session.overallVerdict == RedPenOverallVerdict.NEEDS_FIX -> RedPenCrimson
                    warningCount > 0 || session.overallVerdict == RedPenOverallVerdict.INCOMPLETE -> RedPenAmber
                    session.overallVerdict == RedPenOverallVerdict.ALL_CORRECT -> RedPenEmerald
                    else -> AccentBlue
                }

                if (isMinimized) {
                    val pillText = when {
                        errorCount > 0 -> l10n("Red Pen · $errorCount to check", "Red Pen · $errorCount Perlu Dicek")
                        warningCount > 0 -> l10n("Red Pen · $warningCount note", "Red Pen · $warningCount Catatan")
                        session.overallVerdict == RedPenOverallVerdict.ALL_CORRECT -> l10n("Red Pen · All Valid", "Red Pen · Semua Benar")
                        else -> l10n("Red Pen", "Red Pen")
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = LernspaceSurfaceCard,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.2.dp, verdictColor.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .pointerInput(session.id) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    dragOffsetX = (baseOffset.x + dragOffsetX + dragAmount.x).coerceIn(safeSidePx, maxLeft) - baseOffset.x
                                    dragOffsetY = (baseOffset.y + dragOffsetY + dragAmount.y).coerceIn(safeTopPx, maxTop) - baseOffset.y
                                }
                            }
                            .clickable { onToggleMinimize() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(verdictColor)
                            )
                            Text(
                                text = pillText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceTextPrimary
                            )
                            if (session.hasUncheckedEdits) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = RedPenCrimson.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = l10n("Edited", "Diubah"),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RedPenCrimson,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Filled.ExpandMore,
                                contentDescription = l10n("Expand", "Buka"),
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = LernspaceSurfaceCard,
                        shadowElevation = 12.dp,
                        border = BorderStroke(1.2.dp, verdictColor.copy(alpha = 0.45f)),
                        modifier = Modifier.width(340.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            // Draggable Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(session.id) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            dragOffsetX = (baseOffset.x + dragOffsetX + dragAmount.x).coerceIn(safeSidePx, maxLeft) - baseOffset.x
                                            dragOffsetY = (baseOffset.y + dragOffsetY + dragAmount.y).coerceIn(safeTopPx, maxTop) - baseOffset.y
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = verdictColor.copy(alpha = 0.14f),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = when {
                                                errorCount > 0 -> Icons.Filled.EditNote
                                                session.overallVerdict == RedPenOverallVerdict.ALL_CORRECT -> Icons.Filled.CheckCircle
                                                else -> Icons.Filled.RateReview
                                            },
                                            contentDescription = null,
                                            tint = verdictColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            errorCount > 0 -> l10n("Socratic Red Pen · $errorCount step to fix", "Socratic Red Pen · $errorCount perlu dicek")
                                            warningCount > 0 -> l10n("Socratic Red Pen · $warningCount note", "Socratic Red Pen · $warningCount catatan")
                                            session.overallVerdict == RedPenOverallVerdict.ALL_CORRECT -> l10n("Socratic Red Pen · All Valid!", "Socratic Red Pen · Semua Benar!")
                                            else -> l10n("Socratic Red Pen", "Socratic Red Pen")
                                        },
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LernspaceTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (session.summary.isNotBlank()) {
                                        Text(
                                            text = session.summary,
                                            fontSize = 11.sp,
                                            color = LernspaceTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            lineHeight = 14.sp
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onToggleMinimize,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowUp,
                                        contentDescription = l10n("Minimize", "Perkecil"),
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = l10n("Clear marks", "Hapus tanda"),
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            if (session.annotations.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))

                                val chipListState = rememberLazyListState()
                                LaunchedEffect(session.id, session.activeLineNumber) {
                                    val targetLine = session.activeLineNumber ?: return@LaunchedEffect
                                    val targetIdx = session.annotations.indexOfFirst { it.line.lineNumber == targetLine }
                                    if (targetIdx >= 0) {
                                        chipListState.animateScrollToItem(targetIdx)
                                    }
                                }

                                // Auto-scrolling line selector chip strip
                                LazyRow(
                                    state = chipListState,
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(
                                        items = session.annotations,
                                        key = { it.line.lineNumber }
                                    ) { ann ->
                                        val lineNum = ann.line.lineNumber
                                        val isSelected = session.activeLineNumber == lineNum
                                        val chipColor = when (ann.feedback.severity) {
                                            RedPenSeverity.ERROR -> RedPenCrimson
                                            RedPenSeverity.WARNING -> RedPenAmber
                                            RedPenSeverity.CORRECT -> RedPenEmerald
                                        }
                                        val symbol = when (ann.feedback.severity) {
                                            RedPenSeverity.ERROR -> "!"
                                            RedPenSeverity.WARNING -> "~"
                                            RedPenSeverity.CORRECT -> "✓"
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (isSelected) chipColor else chipColor.copy(alpha = 0.10f),
                                            border = BorderStroke(1.dp, chipColor.copy(alpha = if (isSelected) 1f else 0.45f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { onSelectLine(lineNum) }
                                        ) {
                                            Text(
                                                text = "L$lineNum $symbol",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) Color.White else chipColor,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            val activeAnn = session.activeLineNumber?.let { targetNum ->
                                session.annotations.firstOrNull { it.line.lineNumber == targetNum }
                            }
                            if (activeAnn == null && session.overallVerdict == RedPenOverallVerdict.ALL_CORRECT) {
                                Spacer(modifier = Modifier.height(10.dp))
                                // Clean celebration state when all steps are verified valid
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = RedPenEmerald.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, RedPenEmerald.copy(alpha = 0.32f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Verified,
                                            contentDescription = null,
                                            tint = RedPenEmerald,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = l10n(
                                                    "All steps are mathematically valid!",
                                                    "Semua langkah pengerjaan kamu valid!"
                                                ),
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = RedPenEmerald
                                            )
                                            if (session.annotations.isNotEmpty()) {
                                                Text(
                                                    text = l10n(
                                                        "Tap any L# chip above to inspect what Red Pen read on that line.",
                                                        "Ketuk chip L# di atas untuk melihat detail tiap baris."
                                                    ),
                                                    fontSize = 11.sp,
                                                    color = LernspaceTextSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (activeAnn != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                    val activeColor = when (activeAnn.feedback.severity) {
                                        RedPenSeverity.ERROR -> RedPenCrimson
                                        RedPenSeverity.WARNING -> RedPenAmber
                                        RedPenSeverity.CORRECT -> RedPenEmerald
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = LernspaceSurfaceLow,
                                        border = BorderStroke(1.dp, LernspaceBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .heightIn(max = 220.dp)
                                                .verticalScroll(rememberScrollState())
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "L${activeAnn.line.lineNumber} · ${activeAnn.feedback.shortLabel}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = activeColor,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (activeAnn.feedback.conceptTag.isNotBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = LernspaceSurfaceCard,
                                                        border = BorderStroke(1.dp, LernspaceBorder)
                                                    ) {
                                                        Text(
                                                            text = activeAnn.feedback.conceptTag,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            color = LernspaceTextSecondary,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            if (activeAnn.feedback.readText.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = LernspaceSurfaceCard,
                                                    border = BorderStroke(1.dp, LernspaceBorder),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = l10n("Read as:", "Terbaca:"),
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = LernspaceTextSecondary
                                                        )
                                                        MarkdownLatexContent(
                                                            markdown = activeAnn.feedback.readText,
                                                            baseFontSize = 11.sp,
                                                            textColor = LernspaceTextSecondary,
                                                            accentColor = activeColor,
                                                            isDarkSurface = isDark
                                                        )
                                                    }
                                                }
                                            }

                                            MarkdownLatexContent(
                                                markdown = activeAnn.feedback.socraticHint,
                                                baseFontSize = 12.5.sp,
                                                textColor = LernspaceTextPrimary,
                                                accentColor = activeColor,
                                                isDarkSurface = isDark
                                            )

                                            if (activeAnn.feedback.deeperHint.isNotBlank()) {
                                                AnimatedVisibility(
                                                    visible = session.isRevealingDeeperHint,
                                                    enter = fadeIn(),
                                                    exit = fadeOut()
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = activeColor.copy(alpha = 0.08f),
                                                        border = BorderStroke(1.dp, activeColor.copy(alpha = 0.25f)),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(modifier = Modifier.padding(8.dp)) {
                                                            Text(
                                                                text = l10n("Next clue", "Petunjuk Lanjutan"),
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = activeColor
                                                            )
                                                            Spacer(modifier = Modifier.height(2.dp))
                                                            MarkdownLatexContent(
                                                                markdown = activeAnn.feedback.deeperHint,
                                                                baseFontSize = 12.sp,
                                                                textColor = LernspaceTextPrimary,
                                                                accentColor = activeColor,
                                                                isDarkSurface = isDark
                                                            )
                                                        }
                                                    }
                                                }

                                                Text(
                                                    text = if (session.isRevealingDeeperHint) {
                                                        l10n("Hide extra clue", "Sembunyikan petunjuk")
                                                    } else {
                                                        l10n("Give me another clue", "Beri Petunjuk Lagi")
                                                    },
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = activeColor,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable { onToggleDeeperHint() }
                                                        .padding(vertical = 2.dp, horizontal = 2.dp)
                                                )
                                            }
                                        }
                                    }
                            }

                            if (session.hasUncheckedEdits) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = RedPenCrimson.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, RedPenCrimson.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoFixHigh,
                                            contentDescription = null,
                                            tint = RedPenCrimson,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = l10n("Ink edited · Tap Re-check to verify", "Coretan diperbarui · Cek Ulang"),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = RedPenCrimson
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Footer Actions: Cek Ulang, Bahas di Mimo, Hapus
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = onRecheck,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (session.hasUncheckedEdits) RedPenCrimson else LernspaceDark
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        tint = if (session.hasUncheckedEdits) Color.White else LernspaceSurfaceCard,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = l10n("Re-check", "Cek Ulang"),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (session.hasUncheckedEdits) Color.White else LernspaceSurfaceCard,
                                        maxLines = 1
                                    )
                                }

                                OutlinedButton(
                                    onClick = onDiscussInMimo,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, LernspaceBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = LernspaceTextPrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = l10n("Ask Mimo", "Bahas di Mimo"),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LernspaceTextPrimary,
                                        maxLines = 1
                                    )
                                }

                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = l10n("Clear marks", "Hapus tanda"),
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier.size(18.dp)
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
