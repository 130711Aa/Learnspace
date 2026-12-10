package com.lernspace.app.ui.workspace.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Computes the next bounded zIndex by jumping directly across the distinct z-layers
 * actually present on the page (including the ink layer at 1f), so every tap produces
 * an immediate visible layer change and stops once already at the very top or bottom.
 */
internal fun computeSteppedZIndex(
    currentZ: Float,
    forward: Boolean,
    otherZLevels: List<Float>,
    hasSameZAfter: Boolean,
    hasSameZBefore: Boolean
): Float {
    val levels = (otherZLevels + 1f).distinct().sorted()
    return if (forward) {
        val nextZ = levels.firstOrNull { it > currentZ + 0.001f }
        if (nextZ != null) {
            val afterNextZ = levels.firstOrNull { it > nextZ + 0.001f }
            if (afterNextZ != null) (nextZ + afterNextZ) * 0.5f
            else (nextZ + 0.5f).coerceAtMost(9.5f)
        } else if (hasSameZAfter) {
            (currentZ + 0.5f).coerceAtMost(9.5f)
        } else {
            currentZ
        }
    } else {
        val prevZ = levels.lastOrNull { it < currentZ - 0.001f }
        if (prevZ != null) {
            val beforePrevZ = levels.lastOrNull { it < prevZ - 0.001f }
            if (beforePrevZ != null) (beforePrevZ + prevZ) * 0.5f
            else (prevZ - 0.5f).coerceAtLeast(0.1f)
        } else if (hasSameZBefore) {
            (currentZ - 0.5f).coerceAtLeast(0.1f)
        } else {
            currentZ
        }
    }
}

internal val GoodnotesSelectionBlue = Color(0xFF4F7DF3)
internal val GoodnotesRotationKnobColor = GoodnotesSelectionBlue

internal val BringForwardIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "BringForward",
        defaultWidth = 20.dp,
        defaultHeight = 20.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M4.5 2h7A2.5 2.5 0 0 1 14 4.5v7a2.5 2.5 0 0 1-2.5 2.5h-7A2.5 2.5 0 0 1 2 11.5v-7A2.5 2.5 0 0 1 4.5 2Z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
        addPath(
            pathData = PathParser().parsePathString(
                "M15.5 10h4A2.5 2.5 0 0 1 22 12.5v7a2.5 2.5 0 0 1-2.5 2.5h-7a2.5 2.5 0 0 1-2.5-2.5v-4h1.5v4a1 1 0 0 0 1 1h7a1 1 0 0 0 1-1v-7a1 1 0 0 0-1-1h-4V10Z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

internal val BringBackwardIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "BringBackward",
        defaultWidth = 20.dp,
        defaultHeight = 20.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M4.5 2h7A2.5 2.5 0 0 1 14 4.5v7a2.5 2.5 0 0 1-2.5 2.5h-7A2.5 2.5 0 0 1 2 11.5v-7A2.5 2.5 0 0 1 4.5 2Zm0 1.5a1 1 0 0 0-1 1v7a1 1 0 0 0 1 1h7a1 1 0 0 0 1-1v-7a1 1 0 0 0-1-1h-7Z"
            ).toNodes(),
            pathFillType = PathFillType.EvenOdd,
            fill = SolidColor(Color.Black)
        )
        addPath(
            pathData = PathParser().parsePathString(
                "M15.5 10h4A2.5 2.5 0 0 1 22 12.5v7a2.5 2.5 0 0 1-2.5 2.5h-7a2.5 2.5 0 0 1-2.5-2.5v-4h1.5a4 4 0 0 0 4-4V10Z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

/**
 * Rotates a 2D vector (dx, dy) by [degrees] clockwise in screen/world coordinates.
 */
internal fun rotateVector(dx: Float, dy: Float, degrees: Float): Offset {
    if (degrees == 0f) return Offset(dx, dy)
    val rad = Math.toRadians(degrees.toDouble())
    val c = cos(rad).toFloat()
    val s = sin(rad).toFloat()
    return Offset(dx * c - dy * s, dx * s + dy * c)
}

/**
 * Gently snaps rotation angles near cardinal orientations (0, ±90, ±180) so users can
 * straighten elements effortlessly.
 */
internal fun snapRotationDegrees(degrees: Float, threshold: Float = 2.5f): Float {
    val cardinals = floatArrayOf(-180f, -90f, 0f, 90f, 180f)
    for (target in cardinals) {
        if (abs(degrees - target) <= threshold) {
            return if (target == -180f || target == 180f) 180f else target
        }
    }
    return degrees
}

/**
 * Updates (x, y, width, height) while keeping the opposite corner/edge anchored in world space,
 * accounting for the element's current [rotationDegrees] around its center.
 */
internal inline fun resizeKeepingOppositeAnchor(
    oldX: Float,
    oldY: Float,
    oldW: Float,
    oldH: Float,
    newW: Float,
    newH: Float,
    anchorShiftSignX: Float, // +1f when right edge moves, -1f when left edge moves, 0f if unchanged
    anchorShiftSignY: Float, // +1f when bottom edge moves, -1f when top edge moves, 0f if unchanged
    rotationDegrees: Float,
    onResult: (newX: Float, newY: Float, newW: Float, newH: Float) -> Unit
) {
    val oldCenterX = oldX + oldW / 2f
    val oldCenterY = oldY + oldH / 2f
    val localShiftX = ((newW - oldW) / 2f) * anchorShiftSignX
    val localShiftY = ((newH - oldH) / 2f) * anchorShiftSignY
    val worldShift = rotateVector(localShiftX, localShiftY, rotationDegrees)
    val newCenterX = oldCenterX + worldShift.x
    val newCenterY = oldCenterY + worldShift.y
    onResult(newCenterX - newW / 2f, newCenterY - newH / 2f, newW, newH)
}

@Composable
internal fun DashedSelectionBorder(
    color: Color = GoodnotesSelectionBlue,
    strokeWidth: Dp = 1.5.dp,
    invScale: Float = 1f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val strokePx = strokeWidth.toPx() * invScale
        val dashPx = 6.dp.toPx() * invScale
        val gapPx = 4.dp.toPx() * invScale
        drawRect(
            color = color,
            style = Stroke(
                width = strokePx,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashPx, gapPx), 0f)
            )
        )
    }
}

@Composable
internal fun CornerDotHandle(
    signX: Float, // -1f for Left, +1f for Right
    signY: Float, // -1f for Top, +1f for Bottom
    invScale: Float,
    color: Color = GoodnotesSelectionBlue,
    gestureKey: Any,
    onDragStart: () -> Unit = {},
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val touchDp = (44f * invScale).dp
    val halfTouchDp = (22f * invScale * signX).dp
    val halfTouchDpY = (22f * invScale * signY).dp

    Box(
        modifier = modifier
            .offset(x = halfTouchDp, y = halfTouchDpY)
            .size(touchDp)
            .pointerInput(gestureKey) {
                detectDragGestures(
                    onDragStart = { latestOnDragStart() },
                    onDragEnd = { latestOnDragEnd() },
                    onDragCancel = { latestOnDragEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        latestOnDrag(dragAmount)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = invScale
                    scaleY = invScale
                }
                .size(10.dp)
                .shadow(1.5.dp, CircleShape)
                .clip(CircleShape)
                .background(color)
                .border(1.2.dp, Color.White, CircleShape)
        )
    }
}

@Composable
internal fun RightRotationLever(
    gestureKey: Any,
    invScale: Float,
    containerCoordsProvider: () -> LayoutCoordinates?,
    currentDegreesProvider: () -> Float,
    onRotatingChange: (Boolean) -> Unit = {},
    onRotationChange: (Float) -> Unit,
    onRotationCommit: () -> Unit,
    modifier: Modifier = Modifier
) {
    var knobCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var isRotating by remember { mutableStateOf(false) }

    val latestContainerCoordsProvider by rememberUpdatedState(containerCoordsProvider)
    val latestOnRotatingChange by rememberUpdatedState(onRotatingChange)
    val latestOnRotationChange by rememberUpdatedState(onRotationChange)
    val latestOnRotationCommit by rememberUpdatedState(onRotationCommit)

    val leverWidthDp = (52f * invScale).dp
    val leverHeightDp = (44f * invScale).dp

    Box(
        modifier = modifier
            .offset(x = leverWidthDp)
            .size(width = leverWidthDp, height = leverHeightDp)
            .onGloballyPositioned { knobCoords = it }
            .pointerInput(gestureKey) {
                detectDragGestures(
                    onDragStart = {
                        isRotating = true
                        latestOnRotatingChange(true)
                    },
                    onDragEnd = {
                        isRotating = false
                        latestOnRotatingChange(false)
                        latestOnRotationCommit()
                    },
                    onDragCancel = {
                        isRotating = false
                        latestOnRotatingChange(false)
                        latestOnRotationCommit()
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val container = latestContainerCoordsProvider()
                        val knob = knobCoords
                        if (container != null && container.isAttached && knob != null && knob.isAttached) {
                            val posInContainer = container.localPositionOf(knob, change.position)
                            val cx = container.size.width / 2f
                            val cy = container.size.height / 2f
                            val angleRad = atan2(posInContainer.y - cy, posInContainer.x - cx)
                            val deg = Math.toDegrees(angleRad.toDouble()).toFloat()
                            latestOnRotationChange(snapRotationDegrees(deg))
                        }
                    }
                )
            }
    ) {
        // Horizontal stem starting directly at the right dashed border (x = 0)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width((26f * invScale).dp)
                .height((1.8f * invScale).dp)
                .background(GoodnotesRotationKnobColor)
        )

        // Circular rotation knob at the end of the stem
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (24f * invScale).dp)
                .graphicsLayer {
                    scaleX = invScale
                    scaleY = invScale
                }
                .size(12.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(if (isRotating) Color(0xFF2563EB) else GoodnotesRotationKnobColor)
                .border(1.5.dp, Color.White, CircleShape)
        )

        if (isRotating) {
            val displayDeg = currentDegreesProvider().roundToInt()
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-12f * invScale).dp)
                    .wrapContentSize(unbounded = true)
                    .graphicsLayer {
                        scaleX = invScale
                        scaleY = invScale
                    }
            ) {
                Text(
                    text = "$displayDeg°",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
