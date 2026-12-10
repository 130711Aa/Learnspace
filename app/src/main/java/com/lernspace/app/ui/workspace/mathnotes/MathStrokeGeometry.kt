package com.lernspace.app.ui.workspace.mathnotes

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-JVM geometric summary of a single ink stroke, testable without Android/Ink dependencies.
 */
data class MathStrokeFeature(
    val index: Int,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val pathLength: Float,
    val points: List<Pair<Float, Float>> = emptyList()
) {
    val width: Float get() = (maxX - minX).coerceAtLeast(1f)
    val height: Float get() = (maxY - minY).coerceAtLeast(1f)
    val cx: Float get() = (minX + maxX) * 0.5f
    val cy: Float get() = (minY + maxY) * 0.5f
    val straightDist: Float get() = hypot(endX - startX, endY - startY).coerceAtLeast(1f)

    val isHorizontalBar: Boolean
        get() = width >= 5f &&
            (height / width) <= 0.45f &&
            (abs(endX - startX) / width) >= 0.68f &&
            (pathLength / straightDist) <= 1.32f

    val isVerticalBar: Boolean
        get() = height >= 5f &&
            (width / height) <= 0.45f &&
            (abs(endY - startY) / height) >= 0.68f &&
            (pathLength / straightDist) <= 1.32f

    val isRadicalCandidate: Boolean
        get() {
            if (width < 12f || height < 10f || points.size < 4) return false
            // A radical '√' starts on the mid-left, dips down, and ends at the top-right roof tip
            // (unlike '7' or '5', which end near the bottom).
            if (startX > minX + width * 0.35f || startY < minY + height * 0.25f) return false
            if (endX < maxX - width * 0.18f || endY > minY + height * 0.35f) return false

            val topCutoff = minY + height * 0.32f
            val bottomCutoff = minY + height * 0.65f
            val leftCutoff = minX + width * 0.48f

            var minTopX = Float.POSITIVE_INFINITY
            var maxTopX = Float.NEGATIVE_INFINITY
            var hasLeftDip = false

            for ((px, py) in points) {
                if (py <= topCutoff) {
                    if (px < minTopX) minTopX = px
                    if (px > maxTopX) maxTopX = px
                }
                if (py >= bottomCutoff && px <= leftCutoff) {
                    hasLeftDip = true
                }
            }
            val topSpan = if (maxTopX > minTopX) maxTopX - minTopX else 0f
            return hasLeftDip && topSpan >= width * 0.42f
        }
}

/**
 * Detected two-bar equals sign (`=`) with its union world bounds.
 */
data class EqualsTrigger(
    val topStrokeIndex: Int,
    val bottomStrokeIndex: Int,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float
) {
    val cx: Float get() = (minX + maxX) * 0.5f
    val cy: Float get() = (minY + maxY) * 0.5f
    val width: Float get() = (maxX - minX).coerceAtLeast(1f)
    val height: Float get() = (maxY - minY).coerceAtLeast(1f)
}

/**
 * Pure-JVM equals-sign detector and 2-phase fraction-aware spatial expression collector.
 */
object MathEqualsAndCollector {

    fun findAllEqualsSigns(
        strokes: List<MathStrokeFeature>,
        ignoredIndices: Set<Int> = emptySet()
    ): List<EqualsTrigger> {
        val candidates = strokes.filter { it.index !in ignoredIndices && it.isHorizontalBar }
        if (candidates.size < 2) return emptyList()

        val found = mutableListOf<EqualsTrigger>()
        val used = HashSet<Int>()

        // Prefer recent pairs first so newer '=' claims its two bars cleanly
        for (i in candidates.indices.reversed()) {
            val a = candidates[i]
            if (a.index in used) continue

            var bestMatch: MathStrokeFeature? = null
            var bestScore = Float.POSITIVE_INFINITY

            for (j in candidates.indices.reversed()) {
                if (i == j) continue
                val b = candidates[j]
                if (b.index in used) continue
                if (!isValidEqualsPair(a, b, strokes, ignoredIndices)) continue

                val score = abs(a.cx - b.cx) + abs(a.width - b.width) + abs(a.index - b.index) * 2f
                if (score < bestScore) {
                    bestScore = score
                    bestMatch = b
                }
            }

            if (bestMatch != null) {
                val top = if (a.cy <= bestMatch.cy) a else bestMatch
                val bot = if (a.cy <= bestMatch.cy) bestMatch else a
                used.add(top.index)
                used.add(bot.index)
                found.add(
                    EqualsTrigger(
                        topStrokeIndex = top.index,
                        bottomStrokeIndex = bot.index,
                        minX = min(top.minX, bot.minX),
                        minY = min(top.minY, bot.minY),
                        maxX = max(top.maxX, bot.maxX),
                        maxY = max(top.maxY, bot.maxY)
                    )
                )
            }
        }

        return found
    }

    fun detectRecentEqualsSign(
        allStrokes: List<MathStrokeFeature>,
        recentStrokeIndices: List<Int>,
        ignoredIndices: Set<Int> = emptySet()
    ): EqualsTrigger? {
        if (recentStrokeIndices.isEmpty() || allStrokes.size < 2) return null
        val byIndex = allStrokes.associateBy { it.index }
        val recentSet = recentStrokeIndices.toSet()

        val recentBars = recentStrokeIndices
            .mapNotNull { byIndex[it] }
            .filter { it.index !in ignoredIndices && it.isHorizontalBar }
        if (recentBars.isEmpty()) return null

        // Only look at the tail window (last 8 non-ignored strokes) or nearby spatial bars
        val nonIgnored = allStrokes.filter { it.index !in ignoredIndices }
        val tailCutoffOrder = (nonIgnored.size - 8).coerceAtLeast(0)
        val tailIndices = nonIgnored.drop(tailCutoffOrder).map { it.index }.toSet()

        var bestTrigger: EqualsTrigger? = null
        var bestScore = Float.POSITIVE_INFINITY

        for (bar in recentBars) {
            for (other in nonIgnored) {
                if (other.index == bar.index || !other.isHorizontalBar) continue
                val inTail = other.index in tailIndices || other.index in recentSet
                val nearInSpace = abs(other.cx - bar.cx) <= max(bar.width, other.width) * 0.8f &&
                    abs(other.cy - bar.cy) <= max(60f, max(bar.width, other.width) * 1.45f)
                if (!inTail && !nearInSpace) continue
                if (!isValidEqualsPair(bar, other, allStrokes, ignoredIndices)) continue

                val top = if (bar.cy <= other.cy) bar else other
                val bot = if (bar.cy <= other.cy) other else bar
                val eqMinX = min(top.minX, bot.minX)
                val eqMaxX = max(top.maxX, bot.maxX)
                val eqMinY = min(top.minY, bot.minY)
                val eqMaxY = max(top.maxY, bot.maxY)
                val eqCy = (eqMinY + eqMaxY) * 0.5f
                val eqW = (eqMaxX - eqMinX).coerceAtLeast(1f)
                val eqH = (eqMaxY - eqMinY).coerceAtLeast(1f)

                // Must have at least 1 stroke strictly to the left of '='
                val hasLeftExpression = nonIgnored.any { s ->
                    s.index != top.index && s.index != bot.index && s.cx < eqMinX
                }
                if (!hasLeftExpression) continue

                // Do not auto-solve if the user already wrote something immediately to the right of '='
                val rightBound = eqMaxX + max(eqW * 1.5f, 18f)
                val verticalBand = max(eqH * 1.4f, 14f)
                val hasExistingRightContent = nonIgnored.any { s ->
                    s.index != top.index && s.index != bot.index &&
                        s.minX >= eqMaxX && s.minX <= rightBound &&
                        abs(s.cy - eqCy) <= verticalBand
                }
                if (hasExistingRightContent) continue

                val score = abs(bar.cx - other.cx) + abs(bar.width - other.width)
                if (score < bestScore) {
                    bestScore = score
                    bestTrigger = EqualsTrigger(
                        topStrokeIndex = top.index,
                        bottomStrokeIndex = bot.index,
                        minX = eqMinX,
                        minY = eqMinY,
                        maxX = eqMaxX,
                        maxY = eqMaxY
                    )
                }
            }
        }

        return bestTrigger
    }

    private fun isValidEqualsPair(
        a: MathStrokeFeature,
        b: MathStrokeFeature,
        allStrokes: List<MathStrokeFeature>,
        ignoredIndices: Set<Int>
    ): Boolean {
        val overlapX = min(a.maxX, b.maxX) - max(a.minX, b.minX)
        val minW = min(a.width, b.width)
        val maxW = max(a.width, b.width)
        if (overlapX < 0.42f * minW) return false
        if (minW / maxW < 0.42f) return false

        val dy = abs(a.cy - b.cy)
        val minDy = max(2.5f, 0.10f * maxW)
        val maxDy = max(60f, 1.45f * maxW)
        if (dy !in minDy..maxDy) return false

        if (abs(a.cx - b.cx) > 0.48f * maxW) return false

        val top = if (a.cy <= b.cy) a else b
        val bot = if (a.cy <= b.cy) b else a
        val eqMinX = min(top.minX, bot.minX)
        val eqMaxX = max(top.maxX, bot.maxX)

        // Reject if any non-ignored stroke sits strictly between top & bottom inside [eqMinX, eqMaxX]
        val hasTrappedStroke = allStrokes.any { s ->
            s.index !in ignoredIndices &&
                s.index != top.index && s.index != bot.index &&
                s.cx in eqMinX..eqMaxX &&
                s.cy > top.maxY && s.cy < bot.minY
        }
        return !hasTrappedStroke
    }

    fun estimateUnitHeight(
        allStrokes: List<MathStrokeFeature>,
        eq: EqualsTrigger,
        excludedIndices: Set<Int> = emptySet()
    ): Float {
        val maxLookback = max(eq.width * 12f, 220f)
        val maxVertDist = max(eq.height * 6f, 80f)
        val nearbySizes = allStrokes
            .filter { s ->
                s.index !in excludedIndices &&
                    s.index != eq.topStrokeIndex &&
                    s.index != eq.bottomStrokeIndex &&
                    s.maxX <= eq.minX + 12f &&
                    (eq.minX - s.maxX) <= maxLookback &&
                    abs(s.cy - eq.cy) <= maxVertDist &&
                    max(s.width, s.height) >= 3f
            }
            .map { max(it.width, it.height) }
            .sorted()

        if (nearbySizes.isEmpty()) {
            return max(eq.height * 2.2f, eq.width * 1.1f).coerceIn(10f, 140f)
        }
        val median = nearbySizes[nearbySizes.size / 2]
        return median.coerceIn(10f, 140f)
    }

    fun collectExpressionStrokes(
        allStrokes: List<MathStrokeFeature>,
        eq: EqualsTrigger,
        excludedIndices: Set<Int> = emptySet()
    ): List<MathStrokeFeature> {
        val excluded = HashSet(excludedIndices).apply {
            add(eq.topStrokeIndex)
            add(eq.bottomStrokeIndex)
        }
        val unitH = estimateUnitHeight(allStrokes, eq, excluded)

        // Other equals signs on the page act as barriers so we do not steal an earlier equation
        val otherEquals = findAllEqualsSigns(allStrokes, excludedIndices)
            .filter {
                !(it.topStrokeIndex == eq.topStrokeIndex && it.bottomStrokeIndex == eq.bottomStrokeIndex)
            }
        otherEquals.forEach { oe ->
            excluded.add(oe.topStrokeIndex)
            excluded.add(oe.bottomStrokeIndex)
        }

        val candidates = allStrokes.filter { s ->
            s.index !in excluded && s.maxX <= eq.minX + 8f
        }
        if (candidates.isEmpty()) return emptyList()

        // Left horizontal barrier from another '=' on the same row
        val leftSameRowEqMaxX = otherEquals
            .filter { oe ->
                oe.maxX < eq.minX && abs(oe.cy - eq.cy) <= unitH * 1.35f
            }
            .maxOfOrNull { it.maxX } ?: Float.NEGATIVE_INFINITY

        // Other '=' vertical anchors to prevent stealing an upper/lower equation's row during expansion
        fun belongsCloserToOtherEq(s: MathStrokeFeature): Boolean {
            if (s.maxX <= leftSameRowEqMaxX + 4f) return true
            val distToCur = abs(s.cy - eq.cy)
            for (oe in otherEquals) {
                if (s.maxX <= oe.minX + 12f && abs(oe.cx - eq.cx) <= 500f) {
                    val distToOther = abs(s.cy - oe.cy)
                    if (distToOther < distToCur * 0.65f && distToCur > unitH * 1.9f) {
                        return true
                    }
                }
            }
            return false
        }

        // Phase 1: Seed row directly to the left of '='
        val seedTop = eq.cy - unitH * 1.15f
        val seedBottom = eq.cy + unitH * 1.15f
        val rowCandidates = candidates
            .filter { s ->
                s.maxX > leftSameRowEqMaxX + 4f &&
                    s.maxY >= seedTop && s.minY <= seedBottom
            }
            .sortedByDescending { it.maxX }

        val selected = LinkedHashMap<Int, MathStrokeFeature>()
        var frontierMinX = eq.minX
        val maxRowGap = unitH * 3.2f

        for (s in rowCandidates) {
            val gap = frontierMinX - s.maxX
            if (selected.isNotEmpty() && gap > maxRowGap) {
                break
            }
            selected[s.index] = s
            frontierMinX = min(frontierMinX, s.minX)
        }

        // Fallback: if nothing hit the narrow seed band, grab the closest cluster just left of '='
        if (selected.isEmpty()) {
            val nearest = candidates
                .filter { it.maxX > leftSameRowEqMaxX + 4f && abs(it.cy - eq.cy) <= unitH * 2.5f }
                .maxByOrNull { it.maxX }
            if (nearest != null) {
                selected[nearest.index] = nearest
            }
        }
        if (selected.isEmpty()) return emptyList()

        // Phase 2: Iterative 2D structural expansion for fractions, radicals, superscripts & tall brackets
        val remaining = candidates.filter { it.index !in selected && !belongsCloserToOtherEq(it) }.toMutableList()
        var pass = 0
        var changed = true

        while (changed && pass < 10) {
            changed = false
            pass++
            val currentSelected = selected.values.toList()
            val selMinX = currentSelected.minOf { it.minX }
            val fractionBars = currentSelected.filter {
                it.isHorizontalBar && it.width >= max(6f, unitH * 0.35f)
            }
            val radicals = currentSelected.filter { it.isRadicalCandidate }

            val iter = remaining.iterator()
            while (iter.hasNext()) {
                val c = iter.next()
                // Guard against large whitespace gaps to an unrelated left column
                if (selMinX - c.maxX > maxRowGap) continue

                var absorb = false

                // Rule A: Fraction bar expansion (numerator above, denominator below)
                for (bar in fractionBars) {
                    val padX = unitH * 0.35f
                    val inBarSpan = (c.cx in (bar.minX - padX)..(bar.maxX + padX)) ||
                        (horizontalOverlap(c, bar) >= min(c.width, bar.width) * 0.30f)
                    if (!inBarSpan) continue

                    val totalDistFromBar = verticalGap(c, bar)
                    val maxTotalDist = max(bar.width * 1.1f, unitH * 3.2f)
                    if (totalDistFromBar > maxTotalDist) continue

                    val sameSideSelected = currentSelected.filter { s ->
                        s.index != bar.index &&
                            ((c.cy < bar.cy && s.cy < bar.cy) || (c.cy > bar.cy && s.cy > bar.cy)) &&
                            (horizontalOverlap(s, bar) > 0f || s.cx in (bar.minX - padX)..(bar.maxX + padX))
                    }
                    val nearestGap = min(
                        totalDistFromBar,
                        sameSideSelected.minOfOrNull { verticalGap(c, it) } ?: Float.POSITIVE_INFINITY
                    )
                    if (nearestGap <= max(bar.width * 0.65f, unitH * 1.75f)) {
                        absorb = true
                        break
                    }
                }

                // Rule B: Radical roof expansion
                if (!absorb) {
                    for (rad in radicals) {
                        if (c.cx in rad.minX..(rad.maxX + unitH * 0.25f) &&
                            c.cy in (rad.minY - unitH * 0.20f)..(rad.maxY + unitH * 0.30f)
                        ) {
                            absorb = true
                            break
                        }
                    }
                }

                // Rule C: Multi-stroke characters, horizontal sub-rows, superscripts & tall brackets
                if (!absorb) {
                    for (s in currentSelected) {
                        val hGap = horizontalGap(c, s)
                        val vGap = verticalGap(c, s)

                        // Multi-stroke merge (e.g. '+', '4', '5', '7', 'x', 'i')
                        if (hGap <= unitH * 0.25f && vGap <= unitH * 0.25f) {
                            absorb = true
                            break
                        }

                        // Horizontal sub-row continuation (completes multi-term numerators/denominators like 12 + 8)
                        val vOverlap = min(c.maxY, s.maxY) - max(c.minY, s.minY)
                        if (hGap <= unitH * 1.15f && vOverlap >= -unitH * 0.15f && abs(c.cy - s.cy) <= unitH * 0.85f) {
                            absorb = true
                            break
                        }

                        // Superscript / exponent to upper-right of base
                        val rightOffset = c.minX - s.maxX
                        val isSmaller = c.height <= s.height * 0.85f || c.height <= unitH * 0.90f
                        if (isSmaller &&
                            rightOffset in (-unitH * 0.10f)..(unitH * 0.95f) &&
                            c.cy < s.cy &&
                            c.maxY <= s.minY + s.height * 0.70f &&
                            (s.minY - c.maxY) <= unitH * 0.85f
                        ) {
                            absorb = true
                            break
                        }

                        // Tall parentheses / brackets grouping a fraction
                        val isTallBracket = c.height >= unitH * 1.35f && (c.width / c.height) <= 0.70f
                        if (isTallBracket && hGap <= unitH * 1.10f && vOverlap > 0f) {
                            absorb = true
                            break
                        }
                    }
                }

                if (absorb) {
                    selected[c.index] = c
                    iter.remove()
                    changed = true
                }
            }
        }

        return selected.values.sortedBy { it.minX }
    }

    private fun horizontalOverlap(a: MathStrokeFeature, b: MathStrokeFeature): Float {
        return min(a.maxX, b.maxX) - max(a.minX, b.minX)
    }

    private fun horizontalGap(a: MathStrokeFeature, b: MathStrokeFeature): Float {
        return max(0f, max(a.minX, b.minX) - min(a.maxX, b.maxX))
    }

    private fun verticalGap(a: MathStrokeFeature, b: MathStrokeFeature): Float {
        return max(0f, max(a.minY, b.minY) - min(a.maxY, b.maxY))
    }
}
