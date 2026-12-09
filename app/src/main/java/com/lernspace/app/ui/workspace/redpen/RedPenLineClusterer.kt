package com.lernspace.app.ui.workspace.redpen

import androidx.ink.brush.StockBrushes
import androidx.ink.strokes.Stroke
import com.lernspace.app.ui.workspace.lasso.LassoHelper
import com.lernspace.app.ui.workspace.model.TextBoxElement
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-JVM bounding box input for line clustering (testable without Android/Ink dependencies).
 */
data class LineBoxInput(
    val id: Int,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float
)

/**
 * Output of [RedPenLineClusterer.clusterBoxesIntoLines]: 1-based visual line with union world bounds.
 */
data class ClusteredBoxGroup(
    val lineNumber: Int,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
    val itemIds: List<Int>
)

/**
 * Clusters handwritten ink strokes and text boxes inside a selection into ordered visual lines (L1..LN)
 * for Socratic Red Pen Line-Numbered Snapshot analysis.
 */
object RedPenLineClusterer {

    private data class MutableLineBand(
        val items: MutableList<LineBoxInput> = mutableListOf(),
        var minX: Float = Float.POSITIVE_INFINITY,
        var minY: Float = Float.POSITIVE_INFINITY,
        var maxX: Float = Float.NEGATIVE_INFINITY,
        var maxY: Float = Float.NEGATIVE_INFINITY,
        var normalCenterYSum: Float = 0f,
        var normalCount: Int = 0
    ) {
        fun add(item: LineBoxInput, medianHeight: Float) {
            items.add(item)
            if (item.minX < minX) minX = item.minX
            if (item.minY < minY) minY = item.minY
            if (item.maxX > maxX) maxX = item.maxX
            if (item.maxY > maxY) maxY = item.maxY
            val h = (item.maxY - item.minY).coerceAtLeast(4f)
            if (h <= medianHeight * 1.9f || normalCount == 0) {
                normalCenterYSum += (item.minY + item.maxY) * 0.5f
                normalCount++
            }
        }

        fun mergeWith(other: MutableLineBand) {
            items.addAll(other.items)
            if (other.minX < minX) minX = other.minX
            if (other.minY < minY) minY = other.minY
            if (other.maxX > maxX) maxX = other.maxX
            if (other.maxY > maxY) maxY = other.maxY
            normalCenterYSum += other.normalCenterYSum
            normalCount += other.normalCount
        }

        val centerY: Float
            get() = if (normalCount > 0) normalCenterYSum / normalCount else (minY + maxY) * 0.5f
    }

    fun clusterSelection(
        strokes: List<Stroke>,
        textBoxes: List<TextBoxElement>,
        maxLines: Int = 24
    ): List<RedPenClusteredLine> {
        val inkStrokes = strokes.filter {
            it.brush.family != StockBrushes.highlighter() && it.inputs.size > 0
        }
        val nonBlankTextBoxes = textBoxes.filter { it.text.isNotBlank() }
        if (inkStrokes.isEmpty() && nonBlankTextBoxes.isEmpty()) return emptyList()

        val boxInputs = ArrayList<LineBoxInput>(inkStrokes.size + nonBlankTextBoxes.size)
        val strokeById = HashMap<Int, Stroke>(inkStrokes.size)
        val textBoxById = HashMap<Int, TextBoxElement>(nonBlankTextBoxes.size)

        var nextId = 0
        for (st in inkStrokes) {
            val sb = LassoHelper.getStrokeBounds(st) ?: continue
            val id = nextId++
            strokeById[id] = st
            boxInputs.add(LineBoxInput(id, sb.left, sb.top, sb.right, sb.bottom))
        }
        for (tb in nonBlankTextBoxes) {
            val id = nextId++
            textBoxById[id] = tb
            boxInputs.add(
                LineBoxInput(
                    id = id,
                    minX = tb.x,
                    minY = tb.y,
                    maxX = tb.x + tb.width.coerceAtLeast(16f),
                    maxY = tb.y + tb.height.coerceAtLeast(16f)
                )
            )
        }

        val groups = clusterBoxesIntoLines(boxInputs, maxLines = maxLines)
        return groups.map { group ->
            val groupStrokes = ArrayList<Stroke>(group.itemIds.size)
            val groupTexts = ArrayList<TextBoxElement>()
            for (itemId in group.itemIds) {
                strokeById[itemId]?.let { groupStrokes.add(it) }
                textBoxById[itemId]?.let { groupTexts.add(it) }
            }
            RedPenClusteredLine(
                lineNumber = group.lineNumber,
                minX = group.minX,
                minY = group.minY,
                maxX = group.maxX,
                maxY = group.maxY,
                strokes = groupStrokes,
                textBoxes = groupTexts
            )
        }
    }

    fun clusterBoxesIntoLines(
        boxes: List<LineBoxInput>,
        maxLines: Int = 24
    ): List<ClusteredBoxGroup> {
        if (boxes.isEmpty()) return emptyList()

        val medianHeight = computeMedianHeight(boxes)
        val totalMinX = boxes.minOf { it.minX }
        val totalMaxX = boxes.maxOf { it.maxX }
        val totalSelectionWidth = (totalMaxX - totalMinX).coerceAtLeast(1f)

        val flatBars = mutableListOf<LineBoxInput>()
        val tinyDots = mutableListOf<LineBoxInput>()
        val coreBoxes = mutableListOf<LineBoxInput>()

        for (box in boxes) {
            val h = box.maxY - box.minY
            val w = box.maxX - box.minX
            val isHorizontalBar = w >= medianHeight * 0.50f &&
                h < medianHeight * 0.70f &&
                w > h.coerceAtLeast(1f) * 2.4f
            when {
                isHorizontalBar -> flatBars.add(box)
                h < medianHeight * 0.62f && w < medianHeight * 0.65f -> tinyDots.add(box)
                else -> coreBoxes.add(box)
            }
        }

        val bandCandidates = if (coreBoxes.isNotEmpty()) coreBoxes else boxes
        val sortedByY = bandCandidates.sortedBy { (it.minY + it.maxY) * 0.5f }

        val rawBands = mutableListOf<MutableLineBand>()
        for (box in sortedByY) {
            val sbCenterY = (box.minY + box.maxY) * 0.5f
            val sbH = (box.maxY - box.minY).coerceAtLeast(4f)

            val belongsToBand = if (rawBands.isEmpty()) {
                false
            } else {
                val band = rawBands.last()
                val bandCY = band.centerY
                val bandTop = bandCY - medianHeight * 0.55f
                val bandBottom = bandCY + medianHeight * 0.55f
                val overlap = (min(box.maxY, bandBottom) - max(box.minY, bandTop)).coerceAtLeast(0f)
                val overlapThreshold = 0.35f * min(sbH, medianHeight)
                abs(sbCenterY - bandCY) <= medianHeight * 0.52f || overlap >= overlapThreshold
            }

            if (!belongsToBand) {
                rawBands.add(MutableLineBand().apply { add(box, medianHeight) })
            } else {
                rawBands.last().add(box, medianHeight)
            }
        }

        // Bimodal Y-gap split for tall merged bands
        val bands = mutableListOf<MutableLineBand>()
        for (band in rawBands) {
            if (band.items.size >= 4 && (band.maxY - band.minY) > medianHeight * 2.1f) {
                val byCenter = band.items.sortedBy { (it.minY + it.maxY) * 0.5f }
                var bestIdx = -1
                var bestGap = 0f
                for (i in 0 until byCenter.lastIndex) {
                    val c1 = (byCenter[i].minY + byCenter[i].maxY) * 0.5f
                    val c2 = (byCenter[i + 1].minY + byCenter[i + 1].maxY) * 0.5f
                    val gap = c2 - c1
                    if (gap > bestGap) {
                        bestGap = gap
                        bestIdx = i
                    }
                }
                if (bestIdx >= 1 && bestIdx < byCenter.lastIndex - 1 && bestGap >= medianHeight * 0.65f) {
                    val topBand = MutableLineBand().apply {
                        for (i in 0..bestIdx) add(byCenter[i], medianHeight)
                    }
                    val bottomBand = MutableLineBand().apply {
                        for (i in (bestIdx + 1)..byCenter.lastIndex) add(byCenter[i], medianHeight)
                    }
                    bands.add(topBand)
                    bands.add(bottomBand)
                    continue
                }
            }
            bands.add(band)
        }

        // Track wide horizontal elimination/divider bars (drawn in snapshot, not numbered as L#)
        val operatorBars = mutableListOf<LineBoxInput>()

        // Attach flat bars & handle local fraction bars (merging numerator + bar + denominator)
        if (coreBoxes.isNotEmpty() && flatBars.isNotEmpty()) {
            // Sort widest bars first so wide elimination bars are registered in operatorBars before side operators
            val sortedBars = flatBars.sortedByDescending { it.maxX - it.minX }
            for (bar in sortedBars) {
                val barWidth = bar.maxX - bar.minX

                var bestAbove: MutableLineBand? = null
                var bestAboveDy = Float.POSITIVE_INFINITY
                var bestBelow: MutableLineBand? = null
                var bestBelowDy = Float.POSITIVE_INFINITY

                for (band in bands) {
                    var overlapAboveMaxY = Float.NEGATIVE_INFINITY
                    var overlapBelowMinY = Float.POSITIVE_INFINITY
                    var hasOverlap = false
                    for (item in band.items) {
                        val xOverlap = min(bar.maxX, item.maxX) - max(bar.minX, item.minX)
                        if (xOverlap > 0f) {
                            hasOverlap = true
                            val itemCY = (item.minY + item.maxY) * 0.5f
                            if (itemCY <= bar.minY && item.maxY > overlapAboveMaxY) {
                                overlapAboveMaxY = item.maxY
                            }
                            if (itemCY >= bar.maxY && item.minY < overlapBelowMinY) {
                                overlapBelowMinY = item.minY
                            }
                        }
                    }
                    if (!hasOverlap) continue

                    if (overlapAboveMaxY.isFinite()) {
                        val dyAbove = bar.minY - overlapAboveMaxY
                        if (dyAbove in (-medianHeight * 0.25f)..(medianHeight * 0.85f) && dyAbove < bestAboveDy) {
                            bestAboveDy = dyAbove
                            bestAbove = band
                        }
                    }

                    if (overlapBelowMinY.isFinite()) {
                        val dyBelow = overlapBelowMinY - bar.maxY
                        if (dyBelow in (-medianHeight * 0.25f)..(medianHeight * 0.85f) && dyBelow < bestBelowDy) {
                            bestBelowDy = dyBelow
                            bestBelow = band
                        }
                    }
                }

                if (bestAbove != null && bestBelow != null && bestAbove !== bestBelow) {
                    val barCY = (bar.minY + bar.maxY) * 0.5f
                    val aboveWidth = (bestAbove.maxX - bestAbove.minX).coerceAtLeast(1f)
                    val belowOverlapping = bestBelow.items.filter { item ->
                        min(bar.maxX, item.maxX) - max(bar.minX, item.minX) > 0f
                    }
                    val belowOverlapWidth = if (belowOverlapping.isNotEmpty()) {
                        (belowOverlapping.maxOf { it.maxX } - belowOverlapping.minOf { it.minX }).coerceAtLeast(1f)
                    } else {
                        (bestBelow.maxX - bestBelow.minX).coerceAtLeast(1f)
                    }
                    val hasSideOperator = tinyDots.any { dot ->
                        val dotCY = (dot.minY + dot.maxY) * 0.5f
                        abs(dotCY - barCY) <= medianHeight * 0.75f &&
                            ((dot.minX >= bar.maxX - medianHeight * 0.2f && dot.maxX <= bar.maxX + medianHeight * 2.4f) ||
                                (dot.maxX <= bar.minX + medianHeight * 0.2f && dot.minX >= bar.minX - medianHeight * 2.4f))
                    } || flatBars.any { otherBar ->
                        otherBar !== bar && run {
                            val obW = otherBar.maxX - otherBar.minX
                            val obCY = (otherBar.minY + otherBar.maxY) * 0.5f
                            obW <= medianHeight * 1.8f &&
                                abs(obCY - barCY) <= medianHeight * 0.75f &&
                                ((otherBar.minX >= bar.maxX - medianHeight * 0.2f && otherBar.maxX <= bar.maxX + medianHeight * 2.4f) ||
                                    (otherBar.maxX <= bar.minX + medianHeight * 0.2f && otherBar.minX >= bar.minX - medianHeight * 2.4f))
                        }
                    }

                    val isWideEliminationCandidate =
                        barWidth >= totalSelectionWidth * 0.60f && aboveWidth <= barWidth * 1.25f
                    val isFractionBar = !(isWideEliminationCandidate && hasSideOperator) && (
                        barWidth < totalSelectionWidth * 0.65f ||
                            aboveWidth > barWidth * 1.25f ||
                            (barWidth < totalSelectionWidth * 0.90f && belowOverlapWidth < barWidth * 0.65f)
                        )

                    if (isFractionBar) {
                        bestAbove.add(bar, medianHeight)
                        bestAbove.mergeWith(bestBelow)
                        bands.remove(bestBelow)
                        continue
                    }
                }

                // Wide horizontal divider / vertical elimination bar sitting in a gap between lines:
                // keep it visual in the snapshot, never number it as a line.
                val barCY = (bar.minY + bar.maxY) * 0.5f
                val overlapsBandVertically = bands.any { band ->
                    val xOverlap = min(bar.maxX, band.maxX) - max(bar.minX, band.minX)
                    xOverlap > 0f && barCY in band.minY..band.maxY
                }
                val isWideRuleBar = barWidth >= totalSelectionWidth * 0.45f || barWidth >= medianHeight * 3.0f
                if (isWideRuleBar && !overlapsBandVertically) {
                    operatorBars.add(bar)
                    continue
                }

                // Short '-' or '+' sitting beside a wide elimination bar in a vertical gap: drop from numbering
                val besideOperatorBar = !overlapsBandVertically && operatorBars.any { opBar ->
                    val opCY = (opBar.minY + opBar.maxY) * 0.5f
                    abs(barCY - opCY) <= medianHeight * 0.75f &&
                        bar.maxX >= opBar.minX - medianHeight * 2.4f &&
                        bar.minX <= opBar.maxX + medianHeight * 2.4f
                }
                if (besideOperatorBar) {
                    continue
                }

                // Otherwise attach as underline/overline/minus bar to nearest overlapping band
                var nearest: MutableLineBand? = null
                var nearestDist = Float.POSITIVE_INFINITY
                for (band in bands) {
                    val xOverlap = min(bar.maxX + medianHeight * 1.2f, band.maxX) -
                        max(bar.minX - medianHeight * 1.2f, band.minX)
                    if (xOverlap <= 0f) continue
                    val dist = when {
                        barCY < band.minY -> band.minY - barCY
                        barCY > band.maxY -> barCY - band.maxY
                        else -> 0f
                    }
                    if (dist <= medianHeight * 0.55f && dist < nearestDist) {
                        nearestDist = dist
                        nearest = band
                    }
                }
                if (nearest != null) {
                    nearest.add(bar, medianHeight)
                } else {
                    operatorBars.add(bar)
                }
            }
        }

        // Attach tiny dots / small marks (i/j dots, decimals, primes ', '', small exponents) to closest band
        if (coreBoxes.isNotEmpty() && tinyDots.isNotEmpty()) {
            for (dot in tinyDots) {
                val dotCY = (dot.minY + dot.maxY) * 0.5f
                val besideOperatorBar = operatorBars.any { bar ->
                    val barCY = (bar.minY + bar.maxY) * 0.5f
                    abs(dotCY - barCY) <= medianHeight * 0.75f &&
                        dot.maxX >= bar.minX - medianHeight * 2.4f &&
                        dot.minX <= bar.maxX + medianHeight * 2.4f
                }
                if (besideOperatorBar) continue

                var bestBand: MutableLineBand? = null
                var bestDist = Float.POSITIVE_INFINITY
                for (band in bands) {
                    val edgeDist = when {
                        dot.maxY < band.minY -> band.minY - dot.maxY
                        dot.minY > band.maxY -> dot.minY - band.maxY
                        else -> 0f
                    }
                    val centerDist = abs(dotCY - band.centerY)
                    if ((edgeDist <= medianHeight * 0.75f || centerDist <= medianHeight * 0.95f) && centerDist < bestDist) {
                        val xMargin = medianHeight * 1.2f
                        val nearX = dot.maxX >= band.minX - xMargin && dot.minX <= band.maxX + xMargin
                        if (nearX) {
                            bestDist = centerDist
                            bestBand = band
                        }
                    }
                }
                bestBand?.add(dot, medianHeight)
            }
        }

        // Post-pass: drop tiny standalone operator bands (+ / -) sitting right beside a wide elimination bar
        if (coreBoxes.isNotEmpty() && operatorBars.isNotEmpty()) {
            bands.removeAll { band ->
                val bw = band.maxX - band.minX
                val bh = band.maxY - band.minY
                val isTinyOperator = band.items.size <= 2 &&
                    bw <= medianHeight * 1.3f &&
                    bh <= medianHeight * 1.3f
                isTinyOperator && operatorBars.any { bar ->
                    val barCY = (bar.minY + bar.maxY) * 0.5f
                    abs(band.centerY - barCY) <= medianHeight * 0.8f &&
                        band.maxX >= bar.minX - medianHeight * 2.5f &&
                        band.minX <= bar.maxX + medianHeight * 2.5f
                }
            }
        }

        // Post-pass: merge tiny superscript/subscript/limit bands (e.g. prime ', exponent ^2, x->0 under lim, integral limits) into adjacent main line
        if (bands.size >= 2) {
            var mergedAny = true
            while (mergedAny) {
                mergedAny = false
                for (i in bands.indices) {
                    val small = bands[i]
                    val bw = small.maxX - small.minX
                    val bh = small.maxY - small.minY
                    if (small.items.size <= 6 && bw <= medianHeight * 3.2f && bh <= medianHeight * 0.92f) {
                        val smallCX = (small.minX + small.maxX) * 0.5f
                        var targetBand: MutableLineBand? = null
                        var bestGap = Float.POSITIVE_INFINITY
                        for (j in bands.indices) {
                            if (i == j) continue
                            val other = bands[j]
                            val otherW = other.maxX - other.minX
                            if (otherW < bw * 1.75f) continue
                            if (smallCX !in (other.minX - medianHeight * 0.5f)..(other.maxX + medianHeight * 0.5f)) continue
                            val vGap = when {
                                small.maxY <= other.minY -> other.minY - small.maxY
                                small.minY >= other.maxY -> small.minY - other.maxY
                                else -> 0f
                            }
                            if (vGap <= medianHeight * 0.45f && vGap < bestGap) {
                                bestGap = vGap
                                targetBand = other
                            }
                        }
                        if (targetBand != null) {
                            targetBand.mergeWith(small)
                            bands.removeAt(i)
                            mergedAny = true
                            break
                        }
                    }
                }
            }
        }

        // Post-pass: merge any bands that still overlap vertically by >= 50% of the smaller band's height
        if (bands.size >= 2) {
            bands.sortWith(compareBy<MutableLineBand> { it.minY }.thenBy { it.minX })
            var i = 0
            while (i < bands.lastIndex) {
                val cur = bands[i]
                var merged = false
                for (j in (i + 1) until bands.size) {
                    val other = bands[j]
                    val overlapY = (min(cur.maxY, other.maxY) - max(cur.minY, other.minY)).coerceAtLeast(0f)
                    val minH = min((cur.maxY - cur.minY).coerceAtLeast(1f), (other.maxY - other.minY).coerceAtLeast(1f))
                    if (overlapY >= 0.50f * minH) {
                        cur.mergeWith(other)
                        bands.removeAt(j)
                        merged = true
                        break
                    }
                }
                if (!merged) i++
            }
        }

        // Sort top-to-bottom (tie-break left-to-right)
        bands.sortWith(compareBy<MutableLineBand> { it.minY }.thenBy { it.minX })

        // Cap total line count by merging closest vertical neighbors if needed
        while (bands.size > maxLines && bands.size >= 2) {
            var mergeIdx = 0
            var smallestGap = Float.POSITIVE_INFINITY
            for (i in 0 until bands.lastIndex) {
                val gap = bands[i + 1].minY - bands[i].maxY
                if (gap < smallestGap) {
                    smallestGap = gap
                    mergeIdx = i
                }
            }
            bands[mergeIdx].mergeWith(bands[mergeIdx + 1])
            bands.removeAt(mergeIdx + 1)
        }

        return bands.mapIndexed { idx, band ->
            ClusteredBoxGroup(
                lineNumber = idx + 1,
                minX = band.minX,
                minY = band.minY,
                maxX = band.maxX,
                maxY = band.maxY,
                itemIds = band.items.map { it.id }
            )
        }
    }

    private fun computeMedianHeight(boxes: List<LineBoxInput>): Float {
        val coreChars = boxes
            .filter { box ->
                val h = box.maxY - box.minY
                val w = box.maxX - box.minX
                h >= 14f && w <= h * 3.0f
            }
            .map { it.maxY - it.minY }
            .sorted()
        val significant = if (coreChars.isNotEmpty()) {
            coreChars
        } else {
            boxes.map { it.maxY - it.minY }.filter { it >= 8f }.sorted()
        }
        val heights = if (significant.isNotEmpty()) {
            significant
        } else {
            boxes.map { (it.maxY - it.minY).coerceAtLeast(4f) }.sorted()
        }
        if (heights.isEmpty()) return 48f
        val p65Idx = (heights.size * 65 / 100).coerceIn(0, heights.lastIndex)
        return heights[p65Idx].coerceIn(28f, 85f)
    }
}
