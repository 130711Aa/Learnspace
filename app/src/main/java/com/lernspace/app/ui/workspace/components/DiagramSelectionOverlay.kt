package com.lernspace.app.ui.workspace.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.ink.brush.Brush
import androidx.ink.strokes.Stroke
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.LernspaceBorder
import com.lernspace.app.ui.theme.LernspaceDark
import com.lernspace.app.ui.workspace.model.ConnectorBinding
import com.lernspace.app.ui.workspace.model.ConnectorEndpoint
import com.lernspace.app.ui.workspace.model.ConnectorLineType
import com.lernspace.app.ui.workspace.model.ShapeAnchorPoint
import com.lernspace.app.ui.workspace.shape.ShapeRecognizer
import kotlin.math.roundToInt

private val DiagramBlue = Color(0xFF2563EB)

@Composable
fun DiagramShapeSelectionOverlay(
    shapeStroke: Stroke,
    shapeBounds: Rect,
    scale: Float,
    panX: Float,
    panY: Float,
    allCanvasAnchors: List<ShapeAnchorPoint>,
    connectorBindings: List<ConnectorBinding>,
    onMoveShapeLive: (Offset) -> Unit,
    onCommitMoveShape: (Offset) -> Unit,
    onCommitResizeShape: (factor: Float, pivot: Offset) -> Unit,
    onStartConnectorDrag: () -> Unit,
    onCreateConnectorFromAnchor: (
        startAnchor: ShapeAnchorPoint,
        endPoint: Offset,
        endAnchor: ShapeAnchorPoint?
    ) -> Unit,
    onAddTextInsideShape: (Rect) -> Unit,
    onDuplicateShape: () -> Unit,
    onChangeShapeThickness: (Float) -> Unit,
    onDeleteShape: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var liveDragOffset by remember(shapeStroke) { mutableStateOf(Offset.Zero) }
    var liveScaleFactor by remember(shapeStroke) { mutableFloatStateOf(1f) }
    var liveScalePivot by remember(shapeStroke) { mutableStateOf(shapeBounds.center) }

    // Live connector drag from one of the 4 blue arrow buttons
    var activeStartAnchor by remember(shapeStroke) { mutableStateOf<ShapeAnchorPoint?>(null) }
    var activeEndPoint by remember(shapeStroke) { mutableStateOf<Offset?>(null) }
    var activeEndAnchor by remember(shapeStroke) { mutableStateOf<ShapeAnchorPoint?>(null) }

    val curScale by rememberUpdatedState(scale)
    val curPanX by rememberUpdatedState(panX)
    val curPanY by rememberUpdatedState(panY)
    val curAnchors by rememberUpdatedState(allCanvasAnchors)

    // Compute live world bounds
    val wLeft = liveScalePivot.x + (shapeBounds.left - liveScalePivot.x) * liveScaleFactor + liveDragOffset.x
    val wTop = liveScalePivot.y + (shapeBounds.top - liveScalePivot.y) * liveScaleFactor + liveDragOffset.y
    val wRight = liveScalePivot.x + (shapeBounds.right - liveScalePivot.x) * liveScaleFactor + liveDragOffset.x
    val wBottom = liveScalePivot.y + (shapeBounds.bottom - liveScalePivot.y) * liveScaleFactor + liveDragOffset.y

    val sLeft = wLeft * scale + panX
    val sTop = wTop * scale + panY
    val sRight = wRight * scale + panX
    val sBottom = wBottom * scale + panY
    val sWidth = maxOf(24f, sRight - sLeft)
    val sHeight = maxOf(24f, sBottom - sTop)

    val cardAnchors = remember(wLeft, wTop, wRight, wBottom, shapeStroke) {
        val cx = (wLeft + wRight) * 0.5f
        val cy = (wTop + wBottom) * 0.5f
        listOf(
            ShapeAnchorPoint(Offset(cx, wTop), Offset(0f, -1f), targetStroke = shapeStroke, anchorIndex = 0),
            ShapeAnchorPoint(Offset(wRight, cy), Offset(1f, 0f), targetStroke = shapeStroke, anchorIndex = 1),
            ShapeAnchorPoint(Offset(cx, wBottom), Offset(0f, 1f), targetStroke = shapeStroke, anchorIndex = 2),
            ShapeAnchorPoint(Offset(wLeft, cy), Offset(-1f, 0f), targetStroke = shapeStroke, anchorIndex = 3)
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Body drag area (inside shape bounds)
        Box(
            modifier = Modifier
                .offset { IntOffset(sLeft.roundToInt(), sTop.roundToInt()) }
                .size(
                    width = with(density) { sWidth.toDp() },
                    height = with(density) { sHeight.toDp() }
                )
                .pointerInput(shapeStroke) {
                    detectDragGestures(
                        onDragStart = { liveDragOffset = Offset.Zero },
                        onDragEnd = {
                            val finalOff = liveDragOffset
                            liveDragOffset = Offset.Zero
                            onCommitMoveShape(finalOff)
                        },
                        onDragCancel = {
                            liveDragOffset = Offset.Zero
                            onMoveShapeLive(Offset.Zero)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val deltaW = Offset(dragAmount.x / curScale, dragAmount.y / curScale)
                            liveDragOffset += deltaW
                            onMoveShapeLive(liveDragOffset)
                        }
                    )
                }
        )

        // 2. Selection border + 8 resize dots + live connector drag preview
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                color = DiagramBlue,
                topLeft = Offset(sLeft, sTop),
                size = Size(sWidth, sHeight),
                style = DrawStroke(width = 1.8.dp.toPx())
            )
            val dotR = 4.5.dp.toPx()
            val strokeW = 1.5.dp.toPx()
            val handlePoints = listOf(
                Offset(sLeft, sTop),
                Offset((sLeft + sRight) * 0.5f, sTop),
                Offset(sRight, sTop),
                Offset(sRight, (sTop + sBottom) * 0.5f),
                Offset(sRight, sBottom),
                Offset((sLeft + sRight) * 0.5f, sBottom),
                Offset(sLeft, sBottom),
                Offset(sLeft, (sTop + sBottom) * 0.5f)
            )
            for (pt in handlePoints) {
                drawCircle(color = Color.White, radius = dotR, center = pt)
                drawCircle(color = DiagramBlue, radius = dotR, center = pt, style = DrawStroke(width = strokeW))
            }

            // Live stretched connectors when dragging the selected shape
            if (liveDragOffset != Offset.Zero && connectorBindings.isNotEmpty()) {
                for (b in connectorBindings) {
                    val startAttached = b.startAnchor?.targetStroke === shapeStroke
                    val endAttached = b.endAnchor?.targetStroke === shapeStroke
                    if (!startAttached && !endAttached) continue
                    val baseStart = b.startAnchor?.position ?: b.startFreePoint
                    val baseEnd = b.endAnchor?.position ?: b.endFreePoint
                    val liveStart = if (startAttached) baseStart + liveDragOffset else baseStart
                    val liveEnd = if (endAttached) baseEnd + liveDragOffset else baseEnd
                    val worldPts = ShapeRecognizer.buildConnectorPathPoints(
                        start = liveStart,
                        end = liveEnd,
                        lineType = b.lineType,
                        startNormal = b.startAnchor?.normal,
                        endNormal = b.endAnchor?.normal
                    )
                    if (worldPts.size >= 2) {
                        val connColor = Color(b.connectorStroke.brush.colorIntArgb)
                        val connW = b.connectorStroke.brush.size * curScale
                        val path = Path().apply {
                            moveTo(worldPts.first().x * curScale + curPanX, worldPts.first().y * curScale + curPanY)
                            for (pi in 1 until worldPts.size) {
                                val p = worldPts[pi]
                                lineTo(p.x * curScale + curPanX, p.y * curScale + curPanY)
                            }
                        }
                        drawPath(path = path, color = connColor, style = DrawStroke(width = connW))

                        val sX = liveStart.x * curScale + curPanX
                        val sY = liveStart.y * curScale + curPanY
                        val eX = liveEnd.x * curScale + curPanX
                        val eY = liveEnd.y * curScale + curPanY
                        val screenDist = kotlin.math.hypot((eX - sX).toDouble(), (eY - sY).toDouble()).toFloat()
                        val headLen = minOf(32f * curScale, maxOf(14f * curScale, screenDist * 0.25f))
                        val headAngle = Math.toRadians(32.0).toFloat()

                        fun drawEp(tipW: Offset, prevW: Offset, ep: ConnectorEndpoint) {
                            val tx = tipW.x * curScale + curPanX
                            val ty = tipW.y * curScale + curPanY
                            val px = prevW.x * curScale + curPanX
                            val py = prevW.y * curScale + curPanY
                            when (ep) {
                                ConnectorEndpoint.NONE -> Unit
                                ConnectorEndpoint.ARROW -> {
                                    val ang = kotlin.math.atan2(ty - py, tx - px)
                                    drawLine(connColor, Offset(tx, ty), Offset(tx - headLen * kotlin.math.cos(ang - headAngle), ty - headLen * kotlin.math.sin(ang - headAngle)), connW)
                                    drawLine(connColor, Offset(tx, ty), Offset(tx - headLen * kotlin.math.cos(ang + headAngle), ty - headLen * kotlin.math.sin(ang + headAngle)), connW)
                                }
                                ConnectorEndpoint.DOT -> {
                                    drawCircle(connColor, radius = maxOf(5f * curScale, connW * 1.2f), center = Offset(tx, ty))
                                }
                            }
                        }
                        drawEp(worldPts.first(), worldPts[1], b.startEndpoint)
                        drawEp(worldPts.last(), worldPts[worldPts.size - 2], b.endEndpoint)
                    }
                }
            }

            // If dragging a connector from one of the 4 blue arrow buttons, show target anchors + live curve!
            val sa = activeStartAnchor
            val ep = activeEndPoint
            if (sa != null && ep != null) {
                val anchorDotR = 4.5.dp.toPx()
                val activeR = 7.5.dp.toPx()
                for (a in curAnchors) {
                    if (a.targetStroke === shapeStroke) continue
                    val ax = a.position.x * curScale + curPanX
                    val ay = a.position.y * curScale + curPanY
                    val isSnapped = a == activeEndAnchor
                    if (isSnapped) {
                        drawCircle(color = DiagramBlue.copy(alpha = 0.28f), radius = activeR * 1.45f, center = Offset(ax, ay))
                        drawCircle(color = DiagramBlue, radius = activeR * 0.7f, center = Offset(ax, ay))
                    } else {
                        drawCircle(color = Color.White, radius = anchorDotR, center = Offset(ax, ay))
                        drawCircle(color = DiagramBlue.copy(alpha = 0.75f), radius = anchorDotR, center = Offset(ax, ay), style = DrawStroke(width = 1.5.dp.toPx()))
                    }
                }

                val worldPts = ShapeRecognizer.buildConnectorPathPoints(
                    start = sa.position,
                    end = ep,
                    lineType = AppSettingsManager.connectorLineType,
                    startNormal = sa.normal,
                    endNormal = activeEndAnchor?.normal
                )
                if (worldPts.size >= 2) {
                    val cStrokeW = shapeStroke.brush.size * curScale
                    val path = Path().apply {
                        moveTo(worldPts.first().x * curScale + curPanX, worldPts.first().y * curScale + curPanY)
                        for (i in 1 until worldPts.size) {
                            val p = worldPts[i]
                            lineTo(p.x * curScale + curPanX, p.y * curScale + curPanY)
                        }
                    }
                    drawPath(path = path, color = DiagramBlue, style = DrawStroke(width = cStrokeW))
                }
            }
        }

        // 3. 4 Corner Resize Handles (invisible 28dp hit boxes over corners)
        val cornerSpecs = listOf(
            Triple(Offset(sLeft, sTop), Offset(shapeBounds.right, shapeBounds.bottom), Offset(-1f, -1f)),
            Triple(Offset(sRight, sTop), Offset(shapeBounds.left, shapeBounds.bottom), Offset(1f, -1f)),
            Triple(Offset(sLeft, sBottom), Offset(shapeBounds.right, shapeBounds.top), Offset(-1f, 1f)),
            Triple(Offset(sRight, sBottom), Offset(shapeBounds.left, shapeBounds.top), Offset(1f, 1f))
        )
        val hitPx = with(density) { 28.dp.toPx() }
        cornerSpecs.forEach { (screenCorner, oppPivot, signs) ->
            Box(
                modifier = Modifier
                    .offset { IntOffset((screenCorner.x - hitPx * 0.5f).roundToInt(), (screenCorner.y - hitPx * 0.5f).roundToInt()) }
                    .size(28.dp)
                    .pointerInput(shapeStroke, signs) {
                        detectDragGestures(
                            onDragStart = {
                                liveScalePivot = oppPivot
                                liveScaleFactor = 1f
                            },
                            onDragEnd = {
                                val f = liveScaleFactor
                                val p = liveScalePivot
                                liveScaleFactor = 1f
                                onCommitResizeShape(f, p)
                            },
                            onDragCancel = { liveScaleFactor = 1f },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val dx = (dragAmount.x / curScale) * signs.x
                                val dy = (dragAmount.y / curScale) * signs.y
                                val avgDelta = (dx + dy) * 0.5f
                                val baseDim = maxOf(60f, (shapeBounds.width + shapeBounds.height) * 0.5f)
                                liveScaleFactor = (liveScaleFactor + avgDelta / baseDim).coerceIn(0.35f, 3.5f)
                            }
                        )
                    }
            )
        }

        // 4. 4 Blue Circular Connector Arrow Buttons (Top, Right, Bottom, Left)
        val btnOffsetPx = with(density) { 26.dp.toPx() }
        val btnSizePx = with(density) { 28.dp.toPx() }
        val arrowButtons = listOf(
            Triple(cardAnchors[0], Offset((sLeft + sRight) * 0.5f, sTop - btnOffsetPx), Icons.Filled.ArrowUpward),
            Triple(cardAnchors[1], Offset(sRight + btnOffsetPx, (sTop + sBottom) * 0.5f), Icons.AutoMirrored.Filled.ArrowForward),
            Triple(cardAnchors[2], Offset((sLeft + sRight) * 0.5f, sBottom + btnOffsetPx), Icons.Filled.ArrowDownward),
            Triple(cardAnchors[3], Offset(sLeft - btnOffsetPx, (sTop + sBottom) * 0.5f), Icons.AutoMirrored.Filled.ArrowBack)
        )
        arrowButtons.forEach { (anchor, screenCenter, icon) ->
            Box(
                modifier = Modifier
                    .offset { IntOffset((screenCenter.x - btnSizePx * 0.5f).roundToInt(), (screenCenter.y - btnSizePx * 0.5f).roundToInt()) }
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(DiagramBlue)
                    .border(1.5.dp, Color.White, CircleShape)
                    .pointerInput(shapeStroke, anchor.anchorIndex) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            activeStartAnchor = anchor
                            activeEndPoint = anchor.position
                            activeEndAnchor = null
                            onStartConnectorDrag()
                            val snapRadius = 44f / curScale.coerceAtLeast(0.25f)
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    val finalEnd = activeEndPoint
                                    val finalAnchor = activeEndAnchor
                                    activeStartAnchor = null
                                    activeEndPoint = null
                                    activeEndAnchor = null
                                    if (finalEnd != null && (finalEnd - anchor.position).getDistance() > 20f) {
                                        onCreateConnectorFromAnchor(anchor, finalEnd, finalAnchor)
                                    }
                                    break
                                }
                                ch.consume()
                                val worldX = (screenCenter.x - btnSizePx * 0.5f + ch.position.x - curPanX) / curScale
                                val worldY = (screenCenter.y - btnSizePx * 0.5f + ch.position.y - curPanY) / curScale
                                val rawPt = Offset(worldX, worldY)
                                val candidates = curAnchors.filter { it.targetStroke !== shapeStroke }
                                val hit = ShapeRecognizer.findNearestAnchor(rawPt, candidates, snapRadius)
                                activeEndAnchor = hit
                                activeEndPoint = hit?.position ?: rawPt
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "Tarik Konektor",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // 5. Floating Pill Toolbar above the selected shape
        val pillY = (sTop - with(density) { 82.dp.toPx() }).coerceAtLeast(with(density) { 12.dp.toPx() })
        val pillCenterX = (sLeft + sRight) * 0.5f
        val pillWidthPx = with(density) { 194.dp.toPx() }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 6.dp,
            modifier = Modifier
                .offset { IntOffset((pillCenterX - pillWidthPx * 0.5f).coerceAtLeast(12f).roundToInt(), pillY.roundToInt()) }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 3 Thickness quick buttons
                listOf(2.5f to 1.5.dp, 5.5f to 2.5.dp, 10f to 4.dp).forEach { (sz, hDp) ->
                    val isNear = kotlin.math.abs(shapeStroke.brush.size - sz) < 1.6f
                    Box(
                        modifier = Modifier
                            .size(width = 30.dp, height = 30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isNear) Color(0xFFE2E8F0) else Color.Transparent)
                            .clickable { onChangeShapeThickness(sz) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(15.dp)
                                .height(hDp)
                                .clip(CircleShape)
                                .background(LernspaceDark)
                        )
                    }
                }

                Box(modifier = Modifier.width(1.dp).height(20.dp).background(LernspaceBorder))

                // Duplicate
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDuplicateShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.ContentCopy, "Duplikat", tint = LernspaceDark, modifier = Modifier.size(16.dp))
                }

                // Delete
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDeleteShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.DeleteOutline, "Hapus", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun DiagramConnectorSelectionOverlay(
    binding: ConnectorBinding,
    scale: Float,
    panX: Float,
    panY: Float,
    allCanvasAnchors: List<ShapeAnchorPoint>,
    onEndpointDragStateChanged: (isDragging: Boolean) -> Unit,
    onCommitMoveEndpoint: (isStart: Boolean, newFreePoint: Offset, newAnchor: ShapeAnchorPoint?) -> Unit,
    onUpdateConnector: (
        lineType: ConnectorLineType,
        startEndpoint: ConnectorEndpoint,
        endEndpoint: ConnectorEndpoint,
        thickness: Float
    ) -> Unit,
    onDeleteConnector: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    var draggingIsStart by remember(binding.connectorStroke) { mutableStateOf<Boolean?>(null) }
    var liveDragPoint by remember(binding.connectorStroke) { mutableStateOf<Offset?>(null) }
    var liveSnapAnchor by remember(binding.connectorStroke) { mutableStateOf<ShapeAnchorPoint?>(null) }

    val curBinding by rememberUpdatedState(binding)
    val curScale by rememberUpdatedState(scale)
    val curPanX by rememberUpdatedState(panX)
    val curPanY by rememberUpdatedState(panY)
    val curAnchors by rememberUpdatedState(allCanvasAnchors)

    val pStart = binding.startAnchor?.position ?: binding.startFreePoint
    val pEnd = binding.endAnchor?.position ?: binding.endFreePoint
    val dispStart = if (draggingIsStart == true && liveDragPoint != null) liveDragPoint!! else pStart
    val dispEnd = if (draggingIsStart == false && liveDragPoint != null) liveDragPoint!! else pEnd

    val sX = dispStart.x * scale + panX
    val sY = dispStart.y * scale + panY
    val eX = dispEnd.x * scale + panX
    val eY = dispEnd.y * scale + panY
    val midX = (sX + eX) * 0.5f
    val midY = minOf(sY, eY)

    fun nextEndpoint(cur: ConnectorEndpoint): ConnectorEndpoint = when (cur) {
        ConnectorEndpoint.NONE -> ConnectorEndpoint.ARROW
        ConnectorEndpoint.ARROW -> ConnectorEndpoint.DOT
        ConnectorEndpoint.DOT -> ConnectorEndpoint.NONE
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Endpoint highlight dots + live drag preview + snap target anchors
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (draggingIsStart != null && liveDragPoint != null) {
                val anchorDotR = 4.5.dp.toPx()
                val activeR = 7.5.dp.toPx()
                for (a in curAnchors) {
                    val ax = a.position.x * curScale + curPanX
                    val ay = a.position.y * curScale + curPanY
                    val isSnapped = a == liveSnapAnchor
                    if (isSnapped) {
                        drawCircle(color = DiagramBlue.copy(alpha = 0.28f), radius = activeR * 1.45f, center = Offset(ax, ay))
                        drawCircle(color = DiagramBlue, radius = activeR * 0.7f, center = Offset(ax, ay))
                    } else {
                        drawCircle(color = Color.White, radius = anchorDotR, center = Offset(ax, ay))
                        drawCircle(color = DiagramBlue.copy(alpha = 0.75f), radius = anchorDotR, center = Offset(ax, ay), style = DrawStroke(width = 1.5.dp.toPx()))
                    }
                }

                val startNorm = if (draggingIsStart == true) liveSnapAnchor?.normal else binding.startAnchor?.normal
                val endNorm = if (draggingIsStart == false) liveSnapAnchor?.normal else binding.endAnchor?.normal
                val worldPts = ShapeRecognizer.buildConnectorPathPoints(
                    start = dispStart,
                    end = dispEnd,
                    lineType = binding.lineType,
                    startNormal = startNorm,
                    endNormal = endNorm
                )
                if (worldPts.size >= 2) {
                    val connColor = Color(binding.connectorStroke.brush.colorIntArgb)
                    val connW = binding.connectorStroke.brush.size * curScale
                    val path = Path().apply {
                        moveTo(worldPts.first().x * curScale + curPanX, worldPts.first().y * curScale + curPanY)
                        for (pi in 1 until worldPts.size) {
                            val p = worldPts[pi]
                            lineTo(p.x * curScale + curPanX, p.y * curScale + curPanY)
                        }
                    }
                    drawPath(path = path, color = connColor, style = DrawStroke(width = connW))

                    val screenDist = kotlin.math.hypot((eX - sX).toDouble(), (eY - sY).toDouble()).toFloat()
                    val headLen = minOf(32f * curScale, maxOf(14f * curScale, screenDist * 0.25f))
                    val headAngle = Math.toRadians(32.0).toFloat()

                    fun drawEp(tipW: Offset, prevW: Offset, ep: ConnectorEndpoint) {
                        val tx = tipW.x * curScale + curPanX
                        val ty = tipW.y * curScale + curPanY
                        val px = prevW.x * curScale + curPanX
                        val py = prevW.y * curScale + curPanY
                        when (ep) {
                            ConnectorEndpoint.NONE -> Unit
                            ConnectorEndpoint.ARROW -> {
                                val ang = kotlin.math.atan2(ty - py, tx - px)
                                drawLine(connColor, Offset(tx, ty), Offset(tx - headLen * kotlin.math.cos(ang - headAngle), ty - headLen * kotlin.math.sin(ang - headAngle)), connW)
                                drawLine(connColor, Offset(tx, ty), Offset(tx - headLen * kotlin.math.cos(ang + headAngle), ty - headLen * kotlin.math.sin(ang + headAngle)), connW)
                            }
                            ConnectorEndpoint.DOT -> {
                                drawCircle(connColor, radius = maxOf(5f * curScale, connW * 1.2f), center = Offset(tx, ty))
                            }
                        }
                    }
                    drawEp(worldPts.first(), worldPts[1], binding.startEndpoint)
                    drawEp(worldPts.last(), worldPts[worldPts.size - 2], binding.endEndpoint)
                }
            }

            val r = 6.dp.toPx()
            drawCircle(color = Color.White, radius = r, center = Offset(sX, sY))
            drawCircle(color = DiagramBlue, radius = r, center = Offset(sX, sY), style = DrawStroke(width = 2.dp.toPx()))
            drawCircle(color = Color.White, radius = r, center = Offset(eX, eY))
            drawCircle(color = DiagramBlue, radius = r, center = Offset(eX, eY), style = DrawStroke(width = 2.dp.toPx()))
        }

        // Draggable touch targets for start and end endpoints
        val handleHitPx = with(density) { 32.dp.toPx() }
        listOf(
            true to Offset(sX, sY),
            false to Offset(eX, eY)
        ).forEach { (isStart, screenCenter) ->
            val boxLeft = screenCenter.x - handleHitPx * 0.5f
            val boxTop = screenCenter.y - handleHitPx * 0.5f
            Box(
                modifier = Modifier
                    .offset { IntOffset(boxLeft.roundToInt(), boxTop.roundToInt()) }
                    .size(32.dp)
                    .pointerInput(isStart) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val b = curBinding
                            val initPt = if (isStart) {
                                b.startAnchor?.position ?: b.startFreePoint
                            } else {
                                b.endAnchor?.position ?: b.endFreePoint
                            }
                            draggingIsStart = isStart
                            liveDragPoint = initPt
                            liveSnapAnchor = if (isStart) b.startAnchor else b.endAnchor
                            onEndpointDragStateChanged(true)
                            val snapRadius = 44f / curScale.coerceAtLeast(0.25f)
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    val finalPt = liveDragPoint
                                    val finalAnchor = liveSnapAnchor
                                    draggingIsStart = null
                                    liveDragPoint = null
                                    liveSnapAnchor = null
                                    onEndpointDragStateChanged(false)
                                    if (finalPt != null) {
                                        onCommitMoveEndpoint(isStart, finalPt, finalAnchor)
                                    }
                                    break
                                }
                                ch.consume()
                                val curScreenCenter = if (isStart) {
                                    val pt = liveDragPoint ?: initPt
                                    Offset(pt.x * curScale + curPanX, pt.y * curScale + curPanY)
                                } else {
                                    val pt = liveDragPoint ?: initPt
                                    Offset(pt.x * curScale + curPanX, pt.y * curScale + curPanY)
                                }
                                val worldX = (curScreenCenter.x - handleHitPx * 0.5f + ch.position.x - curPanX) / curScale
                                val worldY = (curScreenCenter.y - handleHitPx * 0.5f + ch.position.y - curPanY) / curScale
                                val rawPt = Offset(worldX, worldY)
                                val hit = ShapeRecognizer.findNearestAnchor(rawPt, curAnchors, snapRadius)
                                liveSnapAnchor = hit
                                liveDragPoint = hit?.position ?: rawPt
                            }
                        }
                    }
            )
        }

        // Floating Connector Edit Pill
        val pillY = (midY - with(density) { 64.dp.toPx() }).coerceAtLeast(with(density) { 12.dp.toPx() })
        val pillWidthPx = with(density) { 310.dp.toPx() }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 6.dp,
            modifier = Modifier
                .offset { IntOffset((midX - pillWidthPx * 0.5f).coerceAtLeast(12f).roundToInt(), pillY.roundToInt()) }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // 3 Line Types (Straight, Elbow, Curved)
                ConnectorLineType.entries.forEach { lt ->
                    val isSel = binding.lineType == lt
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSel) Color(0xFFEFF6FF) else Color.Transparent)
                            .clickable {
                                onUpdateConnector(lt, binding.startEndpoint, binding.endEndpoint, binding.connectorStroke.brush.size)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(16.dp)) {
                            val c = if (isSel) DiagramBlue else Color(0xFF475569)
                            val sw = 1.8.dp.toPx()
                            when (lt) {
                                ConnectorLineType.STRAIGHT -> drawLine(c, Offset(2f, size.height - 2f), Offset(size.width - 2f, 2f), sw, StrokeCap.Round)
                                ConnectorLineType.ELBOW -> {
                                    val p = Path().apply {
                                        moveTo(2f, size.height - 2f)
                                        lineTo(size.width * 0.5f, size.height - 2f)
                                        lineTo(size.width * 0.5f, 2f)
                                        lineTo(size.width - 2f, 2f)
                                    }
                                    drawPath(p, c, style = DrawStroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                }
                                ConnectorLineType.CURVED -> {
                                    val p = Path().apply {
                                        moveTo(2f, size.height - 2f)
                                        cubicTo(size.width * 0.45f, size.height - 2f, size.width * 0.55f, 2f, size.width - 2f, 2f)
                                    }
                                    drawPath(p, c, style = DrawStroke(width = sw, cap = StrokeCap.Round))
                                }
                            }
                        }
                    }
                }

                Box(modifier = Modifier.width(1.dp).height(20.dp).background(LernspaceBorder))

                // 3 Thickness Presets
                listOf(2.5f to 1.5.dp, 5.5f to 2.5.dp, 10f to 4.dp).forEach { (sz, hDp) ->
                    val isNear = kotlin.math.abs(binding.connectorStroke.brush.size - sz) < 1.6f
                    Box(
                        modifier = Modifier
                            .size(width = 26.dp, height = 30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isNear) Color(0xFFE2E8F0) else Color.Transparent)
                            .clickable {
                                onUpdateConnector(binding.lineType, binding.startEndpoint, binding.endEndpoint, sz)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.width(14.dp).height(hDp).clip(CircleShape).background(LernspaceDark))
                    }
                }

                Box(modifier = Modifier.width(1.dp).height(20.dp).background(LernspaceBorder))

                // Start / Swap / End endpoints
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFF8FAFC))
                        .clickable {
                            onUpdateConnector(binding.lineType, nextEndpoint(binding.startEndpoint), binding.endEndpoint, binding.connectorStroke.brush.size)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (binding.startEndpoint) {
                            ConnectorEndpoint.NONE -> "—"
                            ConnectorEndpoint.ARROW -> "←"
                            ConnectorEndpoint.DOT -> "•"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                }

                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable {
                            onUpdateConnector(binding.lineType, binding.endEndpoint, binding.startEndpoint, binding.connectorStroke.brush.size)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.SwapHoriz, "Tukar", tint = Color(0xFF475569), modifier = Modifier.size(15.dp))
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFF8FAFC))
                        .clickable {
                            onUpdateConnector(binding.lineType, binding.startEndpoint, nextEndpoint(binding.endEndpoint), binding.connectorStroke.brush.size)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (binding.endEndpoint) {
                            ConnectorEndpoint.NONE -> "—"
                            ConnectorEndpoint.ARROW -> "→"
                            ConnectorEndpoint.DOT -> "•"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                }

                Box(modifier = Modifier.width(1.dp).height(20.dp).background(LernspaceBorder))

                // Delete Connector
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDeleteConnector),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.DeleteOutline, "Hapus Panah", tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
