package com.lernspace.app.ui.workspace.components

import androidx.compose.ui.geometry.Rect
import kotlin.math.abs

data class AlignmentGuideLine(
    val isVertical: Boolean,
    val worldPos: Float,
    val startWorld: Float,
    val endWorld: Float
)

data class AlignmentSnapResult(
    val snappedX: Float,
    val snappedY: Float,
    val guides: List<AlignmentGuideLine>
)

private data class AxisTarget(
    val pos: Float,
    val spanStart: Float,
    val spanEnd: Float
)

/**
 * Computes magnetic alignment snapping and visual guideline segments
 * against sibling canvas elements and optional page centers.
 */
object AlignmentGuideHelper {

    fun computeSnap(
        movingRect: Rect,
        otherRects: List<Rect>,
        pageWidth: Float? = null,
        pageHeight: Float? = null,
        scale: Float = 1f
    ): AlignmentSnapResult {
        if (otherRects.isEmpty() && pageWidth == null && pageHeight == null) {
            return AlignmentSnapResult(movingRect.left, movingRect.top, emptyList())
        }

        val threshold = (9f / scale.coerceAtLeast(0.25f)).coerceIn(4f, 20f)
        val xTargets = ArrayList<AxisTarget>(otherRects.size * 3 + 1)
        val yTargets = ArrayList<AxisTarget>(otherRects.size * 3 + 1)

        for (r in otherRects) {
            xTargets.add(AxisTarget(r.left, r.top, r.bottom))
            xTargets.add(AxisTarget(r.center.x, r.top, r.bottom))
            xTargets.add(AxisTarget(r.right, r.top, r.bottom))

            yTargets.add(AxisTarget(r.top, r.left, r.right))
            yTargets.add(AxisTarget(r.center.y, r.left, r.right))
            yTargets.add(AxisTarget(r.bottom, r.left, r.right))
        }

        if (pageWidth != null && pageWidth > 0f) {
            val hSpan = pageHeight ?: (movingRect.bottom + 200f)
            xTargets.add(AxisTarget(pageWidth * 0.5f, 0f, hSpan))
        }
        if (pageHeight != null && pageHeight > 0f) {
            val wSpan = pageWidth ?: (movingRect.right + 200f)
            yTargets.add(AxisTarget(pageHeight * 0.5f, 0f, wSpan))
        }

        val movingXAnchors = floatArrayOf(movingRect.left, movingRect.center.x, movingRect.right)
        var bestDx = 0f
        var bestXDist = threshold + 0.001f
        for (target in xTargets) {
            for (anchor in movingXAnchors) {
                val dist = abs(target.pos - anchor)
                if (dist < bestXDist) {
                    bestXDist = dist
                    bestDx = target.pos - anchor
                }
            }
        }

        val movingYAnchors = floatArrayOf(movingRect.top, movingRect.center.y, movingRect.bottom)
        var bestDy = 0f
        var bestYDist = threshold + 0.001f
        for (target in yTargets) {
            for (anchor in movingYAnchors) {
                val dist = abs(target.pos - anchor)
                if (dist < bestYDist) {
                    bestYDist = dist
                    bestDy = target.pos - anchor
                }
            }
        }

        val snappedRect = movingRect.translate(bestDx, bestDy)
        val snappedXAnchors = floatArrayOf(snappedRect.left, snappedRect.center.x, snappedRect.right)
        val snappedYAnchors = floatArrayOf(snappedRect.top, snappedRect.center.y, snappedRect.bottom)

        val guides = ArrayList<AlignmentGuideLine>(4)
        val guidePad = 28f

        var verticalCount = 0
        for (target in xTargets) {
            val matched = snappedXAnchors.any { abs(it - target.pos) <= 0.5f }
            if (matched) {
                val minY = minOf(snappedRect.top, target.spanStart) - guidePad
                val maxY = maxOf(snappedRect.bottom, target.spanEnd) + guidePad
                val existingIdx = guides.indexOfFirst { it.isVertical && abs(it.worldPos - target.pos) <= 0.5f }
                if (existingIdx >= 0) {
                    val prev = guides[existingIdx]
                    guides[existingIdx] = prev.copy(
                        startWorld = minOf(prev.startWorld, minY),
                        endWorld = maxOf(prev.endWorld, maxY)
                    )
                } else if (verticalCount < 2) {
                    guides.add(
                        AlignmentGuideLine(
                            isVertical = true,
                            worldPos = target.pos,
                            startWorld = minY,
                            endWorld = maxY
                        )
                    )
                    verticalCount++
                }
            }
        }

        var horizontalCount = 0
        for (target in yTargets) {
            val matched = snappedYAnchors.any { abs(it - target.pos) <= 0.5f }
            if (matched) {
                val minX = minOf(snappedRect.left, target.spanStart) - guidePad
                val maxX = maxOf(snappedRect.right, target.spanEnd) + guidePad
                val existingIdx = guides.indexOfFirst { !it.isVertical && abs(it.worldPos - target.pos) <= 0.5f }
                if (existingIdx >= 0) {
                    val prev = guides[existingIdx]
                    guides[existingIdx] = prev.copy(
                        startWorld = minOf(prev.startWorld, minX),
                        endWorld = maxOf(prev.endWorld, maxX)
                    )
                } else if (horizontalCount < 2) {
                    guides.add(
                        AlignmentGuideLine(
                            isVertical = false,
                            worldPos = target.pos,
                            startWorld = minX,
                            endWorld = maxX
                        )
                    )
                    horizontalCount++
                }
            }
        }

        return AlignmentSnapResult(
            snappedX = snappedRect.left,
            snappedY = snappedRect.top,
            guides = guides
        )
    }
}
