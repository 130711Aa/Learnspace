package com.lernspace.app.ui.workspace.mathnotes

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

fun interface LeafInkRecognizer {
    suspend fun recognizeLeaf(strokes: List<MathStrokeFeature>): List<String>
}

sealed class MathNode {
    data class Fraction(val numerator: MathNode, val denominator: MathNode) : MathNode()
    data class Sqrt(val radicand: MathNode) : MathNode()
    data class Power(val base: MathNode, val exponent: MathNode) : MathNode()
    data class Operator(val symbol: String) : MathNode()
    data class Sequence(val parts: List<MathNode>) : MathNode()
    data class Leaf(val strokes: List<MathStrokeFeature>) : MathNode()
}

/**
 * Recursive 2D spatial-tree HMER parser that decomposes fractions, nested fractions,
 * radicals, and superscripts so the underlying recognizer only evaluates flat 1D leaves.
 */
object MathSpatialTreeParser {

    fun buildTree(
        strokes: List<MathStrokeFeature>,
        unitH: Float,
        depth: Int = 0
    ): MathNode {
        if (strokes.isEmpty()) return MathNode.Sequence(emptyList())
        if (depth >= 6 || strokes.size == 1) {
            return if (strokes.size == 1 && strokes[0].isHorizontalBar) {
                MathNode.Operator("-")
            } else {
                MathNode.Leaf(strokes.sortedBy { it.minX })
            }
        }

        val pad = max(3f, unitH * 0.28f)

        // 1. Top-level Fraction Detection
        val rawFractionBars = strokes.filter { bar ->
            if (!bar.isHorizontalBar || bar.width < max(6f, unitH * 0.35f)) return@filter false
            val spanMin = bar.minX - pad
            val spanMax = bar.maxX + pad
            val maxVertDist = max(bar.width * 1.6f, unitH * 2.2f)
            val hasAbove = strokes.any { s ->
                s.index != bar.index &&
                    s.cy < bar.minY &&
                    (bar.minY - s.maxY) <= maxVertDist &&
                    s.cx in spanMin..spanMax
            }
            val hasBelow = strokes.any { s ->
                s.index != bar.index &&
                    s.cy > bar.maxY &&
                    (s.minY - bar.maxY) <= maxVertDist &&
                    s.cx in spanMin..spanMax
            }
            hasAbove && hasBelow
        }

        if (rawFractionBars.isNotEmpty()) {
            // Keep only outermost bars (nested inner bars are handled when recursing into numerator/denominator)
            val topLevelBars = rawFractionBars.filter { candidate ->
                rawFractionBars.none { outer ->
                    outer.index != candidate.index &&
                        outer.width > candidate.width * 1.15f &&
                        candidate.cx in (outer.minX - pad)..(outer.maxX + pad) &&
                        candidate.minX >= outer.minX - pad &&
                        candidate.maxX <= outer.maxX + pad
                }
            }.sortedBy { it.minX }

            if (topLevelBars.isNotEmpty()) {
                return splitByTopLevelBars(strokes, topLevelBars, unitH, depth, pad)
            }
        }

        // 2. Radical ('√') Detection
        val radicalStrokes = strokes.filter { rad ->
            if (!rad.isRadicalCandidate) return@filter false
            strokes.any { s ->
                s.index != rad.index &&
                    s.cx in (rad.minX + rad.width * 0.10f)..(rad.maxX + pad) &&
                    s.cy in rad.minY..(rad.maxY + pad)
            }
        }.sortedBy { it.minX }

        if (radicalStrokes.isNotEmpty()) {
            val rad = radicalStrokes.first()
            val insideStrokes = strokes.filter { s ->
                s.index != rad.index &&
                    s.cx in (rad.minX + rad.width * 0.10f)..(rad.maxX + pad) &&
                    s.cy in (rad.minY - pad * 0.4f)..(rad.maxY + pad)
            }
            if (insideStrokes.isNotEmpty()) {
                val insideIds = insideStrokes.mapTo(HashSet()) { it.index }
                val leftStrokes = strokes.filter {
                    it.index != rad.index && it.index !in insideIds && it.cx < rad.minX + rad.width * 0.15f
                }
                val rightStrokes = strokes.filter {
                    it.index != rad.index && it.index !in insideIds && it.cx > rad.maxX + pad * 0.5f
                }
                val parts = mutableListOf<MathNode>()
                if (leftStrokes.isNotEmpty()) parts.add(buildTree(leftStrokes, unitH, depth + 1))
                parts.add(MathNode.Sqrt(buildTree(insideStrokes, unitH, depth + 1)))
                if (rightStrokes.isNotEmpty()) parts.add(buildTree(rightStrokes, unitH, depth + 1))
                return if (parts.size == 1) parts[0] else MathNode.Sequence(parts)
            }
        }

        // 3. Standalone '+', '-', or '×' Operator Check
        if (strokes.size == 2 && isPlusOperator(strokes[0], strokes[1])) {
            return MathNode.Operator("+")
        }
        if (strokes.size == 2 && isMultiplyOperator(strokes[0], strokes[1])) {
            return MathNode.Operator("*")
        }

        // 4. Superscript (Exponent) Detection & Standalone '+' Splitting via X-Clusters
        val clusters = groupIntoXClusters(strokes, unitH)
        if (clusters.size >= 2) {
            for (i in 0 until clusters.size - 1) {
                val baseCluster = clusters[i]
                val nextCluster = clusters[i + 1]
                val baseIsPureBar = baseCluster.strokes.size == 1 && baseCluster.strokes[0].isHorizontalBar
                val nextIsTinyDot = nextCluster.width < max(3f, unitH * 0.16f) && nextCluster.height < max(3f, unitH * 0.16f)
                if (baseIsPureBar || nextIsTinyDot) continue

                val isExponentHeight = nextCluster.height <= max(baseCluster.height * 0.80f, unitH * 0.78f)
                val isUpperRight = nextCluster.maxY <= baseCluster.minY + baseCluster.height * 0.62f &&
                    nextCluster.cy < baseCluster.minY + baseCluster.height * 0.28f &&
                    (nextCluster.minX - baseCluster.maxX) <= unitH * 0.85f

                if (isExponentHeight && isUpperRight) {
                    // Absorb consecutive elevated clusters as multi-character exponent (e.g. x^{12})
                    var expEndIdx = i + 1
                    while (expEndIdx + 1 < clusters.size) {
                        val cand = clusters[expEndIdx + 1]
                        val gap = cand.minX - clusters[expEndIdx].maxX
                        if (gap <= unitH * 0.85f &&
                            cand.maxY <= baseCluster.minY + baseCluster.height * 0.65f &&
                            cand.cy < baseCluster.minY + baseCluster.height * 0.35f
                        ) {
                            expEndIdx++
                        } else {
                            break
                        }
                    }

                    val leftStrokes = clusters.subList(0, i).flatMap { it.strokes }
                    val baseStrokes = baseCluster.strokes
                    val expStrokes = clusters.subList(i + 1, expEndIdx + 1).flatMap { it.strokes }
                    val rightStrokes = if (expEndIdx + 1 < clusters.size) {
                        clusters.subList(expEndIdx + 1, clusters.size).flatMap { it.strokes }
                    } else {
                        emptyList()
                    }

                    val parts = mutableListOf<MathNode>()
                    if (leftStrokes.isNotEmpty()) parts.add(buildTree(leftStrokes, unitH, depth + 1))
                    parts.add(
                        MathNode.Power(
                            base = MathNode.Leaf(baseStrokes.sortedBy { it.minX }),
                            exponent = buildTree(expStrokes, unitH, depth + 1)
                        )
                    )
                    if (rightStrokes.isNotEmpty()) parts.add(buildTree(rightStrokes, unitH, depth + 1))
                    return if (parts.size == 1) parts[0] else MathNode.Sequence(parts)
                }
            }

            // Split eagerly on standalone '+' or '×' only at edges (e.g. "+ 1" or "× 5" trailing a fraction bar);
            // keep interior '+'/'×' inside flat 1D rows so recognizers get full left-to-right context.
            for (i in clusters.indices) {
                if (i != 0 && i != clusters.lastIndex) continue
                val c = clusters[i]
                val edgeOp = when {
                    c.strokes.size == 2 && isPlusOperator(c.strokes[0], c.strokes[1]) -> "+"
                    c.strokes.size == 2 && isMultiplyOperator(c.strokes[0], c.strokes[1]) -> "*"
                    else -> null
                } ?: continue
                val leftStrokes = clusters.subList(0, i).flatMap { it.strokes }
                val rightStrokes = if (i + 1 < clusters.size) clusters.subList(i + 1, clusters.size).flatMap { it.strokes } else emptyList()
                val parts = mutableListOf<MathNode>()
                if (leftStrokes.isNotEmpty()) parts.add(buildTree(leftStrokes, unitH, depth + 1))
                parts.add(MathNode.Operator(edgeOp))
                if (rightStrokes.isNotEmpty()) parts.add(buildTree(rightStrokes, unitH, depth + 1))
                return if (parts.size == 1) parts[0] else MathNode.Sequence(parts)
            }
        }

        return MathNode.Leaf(strokes.sortedBy { it.minX })
    }

    private fun splitByTopLevelBars(
        strokes: List<MathStrokeFeature>,
        bars: List<MathStrokeFeature>,
        unitH: Float,
        depth: Int,
        pad: Float
    ): MathNode {
        val barIds = bars.mapTo(HashSet()) { it.index }
        val numBuckets = Array(bars.size) { mutableListOf<MathStrokeFeature>() }
        val denBuckets = Array(bars.size) { mutableListOf<MathStrokeFeature>() }
        val unassigned = mutableListOf<MathStrokeFeature>()

        // Initial assignment of strokes strictly inside each bar's span
        for (s in strokes) {
            if (s.index in barIds) continue
            var matchedBarIdx = -1
            var bestSpanDist = Float.POSITIVE_INFINITY
            for (bi in bars.indices) {
                val bar = bars[bi]
                val inSpan = s.cx in (bar.minX - pad)..(bar.maxX + pad)
                if (inSpan && (s.cy < bar.minY || s.cy > bar.maxY)) {
                    val dist = abs(s.cx - bar.cx)
                    if (dist < bestSpanDist) {
                        bestSpanDist = dist
                        matchedBarIdx = bi
                    }
                }
            }
            if (matchedBarIdx >= 0) {
                val bar = bars[matchedBarIdx]
                if (s.cy < bar.cy) numBuckets[matchedBarIdx].add(s) else denBuckets[matchedBarIdx].add(s)
            } else {
                unassigned.add(s)
            }
        }

        // Expand numerator/denominator buckets horizontally for slight overhang beyond short hand-drawn bars
        val stillUnassigned = mutableListOf<MathStrokeFeature>()
        for (s in unassigned) {
            var pulledIntoBar = -1
            for (bi in bars.indices) {
                val bar = bars[bi]
                val prevBarMaxX = if (bi > 0) bars[bi - 1].maxX else Float.NEGATIVE_INFINITY
                val nextBarMinX = if (bi + 1 < bars.size) bars[bi + 1].minX else Float.POSITIVE_INFINITY
                if (s.cx <= prevBarMaxX || s.cx >= nextBarMinX) continue

                val nearBarRow = abs(s.cy - bar.cy) <= unitH * 0.45f &&
                    (s.maxX < bar.minX - pad * 0.4f || s.minX > bar.maxX + pad * 0.4f)
                if (nearBarRow) continue // Likely an inline operator like '+' or '-' next to the fraction

                val aboveMatch = s.cy < bar.minY && numBuckets[bi].any { n ->
                    horizontalGap(s, n) <= unitH * 0.9f && abs(s.cy - n.cy) <= unitH * 0.85f
                }
                val belowMatch = s.cy > bar.maxY && denBuckets[bi].any { d ->
                    horizontalGap(s, d) <= unitH * 0.9f && abs(s.cy - d.cy) <= unitH * 0.85f
                }
                if (aboveMatch || belowMatch) {
                    pulledIntoBar = bi
                    break
                }
            }
            if (pulledIntoBar >= 0) {
                if (s.cy < bars[pulledIntoBar].cy) numBuckets[pulledIntoBar].add(s)
                else denBuckets[pulledIntoBar].add(s)
            } else {
                stillUnassigned.add(s)
            }
        }

        // Order siblings left, between, and right of each top-level fraction bar
        val parts = mutableListOf<MathNode>()
        var cursorX = Float.NEGATIVE_INFINITY
        for (bi in bars.indices) {
            val bar = bars[bi]
            val between = stillUnassigned.filter { s ->
                s.cx > cursorX && s.cx <= bar.minX + pad
            }
            if (between.isNotEmpty()) {
                parts.add(buildTree(between, unitH, depth + 1))
            }
            parts.add(
                MathNode.Fraction(
                    numerator = buildTree(numBuckets[bi], unitH, depth + 1),
                    denominator = buildTree(denBuckets[bi], unitH, depth + 1)
                )
            )
            cursorX = max(cursorX, bar.maxX - pad)
        }
        val trailing = stillUnassigned.filter { s -> s.cx > cursorX }
        if (trailing.isNotEmpty()) {
            parts.add(buildTree(trailing, unitH, depth + 1))
        }

        return if (parts.size == 1) parts[0] else MathNode.Sequence(parts)
    }

    suspend fun recognizeToExpression(
        node: MathNode,
        leafRecognizer: LeafInkRecognizer,
        unitH: Float = 48f
    ): String? {
        return when (node) {
            is MathNode.Fraction -> {
                val num = recognizeToExpression(node.numerator, leafRecognizer, unitH)?.trim() ?: return null
                val den = recognizeToExpression(node.denominator, leafRecognizer, unitH)?.trim() ?: return null
                if (num.isEmpty() || den.isEmpty()) return null
                "(($num)/($den))"
            }
            is MathNode.Sqrt -> {
                val rad = recognizeToExpression(node.radicand, leafRecognizer, unitH)?.trim() ?: return null
                if (rad.isEmpty()) return null
                "sqrt($rad)"
            }
            is MathNode.Power -> {
                val base = recognizeToExpression(node.base, leafRecognizer, unitH)?.trim() ?: return null
                val exp = recognizeToExpression(node.exponent, leafRecognizer, unitH)?.trim() ?: return null
                if (base.isEmpty() || exp.isEmpty()) return null
                "(($base)^($exp))"
            }
            is MathNode.Operator -> " ${node.symbol} "
            is MathNode.Sequence -> {
                if (node.parts.isEmpty()) return null
                val sb = StringBuilder()
                for (part in node.parts) {
                    val piece = recognizeToExpression(part, leafRecognizer, unitH) ?: return null
                    sb.append(piece)
                }
                sb.toString()
            }
            is MathNode.Leaf -> {
                if (node.strokes.isEmpty()) return null
                val rawCandidates = leafRecognizer.recognizeLeaf(node.strokes)
                val direct = MathCandidateRanker.pickBestLeafText(rawCandidates, node.strokes)
                if (direct != null && LocalMathSolver.evaluate(direct) != null) {
                    return direct
                }

                // Fallback: if full-line leaf failed (or did not evaluate cleanly), split on interior operators by precedence (+ / - first, then ×)
                val clusters = groupIntoXClusters(node.strokes, unitH)
                if (clusters.size >= 3) {
                    val additiveSplitIdx = (1 until clusters.lastIndex).firstOrNull { idx ->
                        val c = clusters[idx]
                        (c.strokes.size == 2 && isPlusOperator(c.strokes[0], c.strokes[1])) ||
                            (c.strokes.size == 1 && c.strokes[0].isHorizontalBar)
                    }
                    val opIdx = additiveSplitIdx ?: (1 until clusters.lastIndex).firstOrNull { idx ->
                        val c = clusters[idx]
                        c.strokes.size == 2 && isMultiplyOperator(c.strokes[0], c.strokes[1])
                    }
                    if (opIdx != null) {
                        val c = clusters[opIdx]
                        val opSymbol = when {
                            c.strokes.size == 2 && isPlusOperator(c.strokes[0], c.strokes[1]) -> "+"
                            c.strokes.size == 1 && c.strokes[0].isHorizontalBar -> "-"
                            else -> "*"
                        }
                        val leftStrokes = clusters.subList(0, opIdx).flatMap { it.strokes }
                        val rightStrokes = clusters.subList(opIdx + 1, clusters.size).flatMap { it.strokes }
                        val leftExpr = recognizeToExpression(buildTree(leftStrokes, unitH), leafRecognizer, unitH)?.trim()
                        val rightExpr = recognizeToExpression(buildTree(rightStrokes, unitH), leafRecognizer, unitH)?.trim()
                        if (!leftExpr.isNullOrEmpty() && !rightExpr.isNullOrEmpty()) {
                            return "$leftExpr $opSymbol $rightExpr"
                        }
                    }
                }
                direct
            }
        }
    }

    private data class StrokeCluster(
        val strokes: MutableList<MathStrokeFeature>,
        var minX: Float,
        var minY: Float,
        var maxX: Float,
        var maxY: Float
    ) {
        val width: Float get() = (maxX - minX).coerceAtLeast(1f)
        val height: Float get() = (maxY - minY).coerceAtLeast(1f)
        val cy: Float get() = (minY + maxY) * 0.5f
    }

    private fun groupIntoXClusters(
        strokes: List<MathStrokeFeature>,
        unitH: Float
    ): List<StrokeCluster> {
        val sorted = strokes.sortedBy { it.minX }
        val clusters = mutableListOf<StrokeCluster>()
        val mergeGap = (unitH * 0.14f).coerceIn(1.5f, 12f)

        for (s in sorted) {
            val prev = clusters.lastOrNull()
            val looksLikeSuperscriptOfPrev = prev != null &&
                s.height <= max(prev.height * 0.82f, unitH * 0.80f) &&
                s.cy < prev.minY + prev.height * 0.30f &&
                s.maxY <= prev.minY + prev.height * 0.65f &&
                s.minX >= prev.minX + prev.width * 0.35f

            if (prev != null && !looksLikeSuperscriptOfPrev && s.minX <= prev.maxX + mergeGap) {
                prev.strokes.add(s)
                prev.minX = min(prev.minX, s.minX)
                prev.minY = min(prev.minY, s.minY)
                prev.maxX = max(prev.maxX, s.maxX)
                prev.maxY = max(prev.maxY, s.maxY)
            } else {
                clusters.add(
                    StrokeCluster(
                        strokes = mutableListOf(s),
                        minX = s.minX,
                        minY = s.minY,
                        maxX = s.maxX,
                        maxY = s.maxY
                    )
                )
            }
        }
        return clusters
    }

    internal fun isPlusOperator(a: MathStrokeFeature, b: MathStrokeFeature): Boolean {
        val horiz = if (a.isHorizontalBar && b.isVerticalBar) a
        else if (b.isHorizontalBar && a.isVerticalBar) b
        else return false
        val vert = if (horiz === a) b else a

        val horizRatio = (vert.cx - horiz.minX) / horiz.width
        val vertRatio = (horiz.cy - vert.minY) / vert.height
        val sizeRatio = min(horiz.width, vert.height) / max(horiz.width, vert.height)
        return horizRatio in 0.22f..0.78f && vertRatio in 0.22f..0.78f && sizeRatio >= 0.45f
    }

    internal fun isMultiplyOperator(a: MathStrokeFeature, b: MathStrokeFeature): Boolean {
        if ((a.pathLength / a.straightDist) > 1.32f || (b.pathLength / b.straightDist) > 1.32f) return false

        val adx = a.endX - a.startX
        val ady = a.endY - a.startY
        val bdx = b.endX - b.startX
        val bdy = b.endY - b.startY
        if (abs(adx) < 3.5f || abs(ady) < 3.5f || abs(bdx) < 3.5f || abs(bdy) < 3.5f) return false

        val slopeA = abs(ady / adx)
        val slopeB = abs(bdy / bdx)
        if (slopeA !in 0.38f..2.65f || slopeB !in 0.38f..2.65f) return false

        // Must have opposite diagonal slopes (one '\' and one '/')
        if ((adx * ady > 0f) == (bdx * bdy > 0f)) return false

        val lenRatio = min(a.straightDist, b.straightDist) / max(a.straightDist, b.straightDist)
        if (lenRatio < 0.45f) return false

        if (abs(a.cx - b.cx) > max(a.width, b.width) * 0.45f) return false
        if (abs(a.cy - b.cy) > max(a.height, b.height) * 0.45f) return false

        val denom = adx * bdy - ady * bdx
        if (abs(denom) <= 1e-3f) return false

        val rx = b.startX - a.startX
        val ry = b.startY - a.startY
        val t = (rx * bdy - ry * bdx) / denom
        val u = (rx * ady - ry * adx) / denom
        return t in 0.15f..0.85f && u in 0.15f..0.85f
    }

    private fun horizontalGap(a: MathStrokeFeature, b: MathStrokeFeature): Float {
        return max(0f, max(a.minX, b.minX) - min(a.maxX, b.maxX))
    }
}

/**
 * Normalizes and ranks ML Kit / recognizer text candidates specifically for mathematical expressions.
 */
object MathCandidateRanker {

    private val protectedFunctions = listOf(
        "sqrt", "cbrt", "asin", "acos", "atan", "sin", "cos", "tan", "log", "ln", "abs", "pi"
    )

    private val allowedMathChars = setOf(
        '+', '-', '*', '/', '^', '(', ')', '.', '%', '!', ' '
    )

    fun normalizeMathText(raw: String): String {
        var s = raw.trim()
            .replace("×", "*")
            .replace("·", "*")
            .replace("•", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("–", "-")
            .replace("—", "-")
            .replace("²", "^2")
            .replace("³", "^3")
            .replace("[", "(")
            .replace("{", "(")
            .replace("]", ")")
            .replace("}", ")")
            .replace("π", "pi")

        // Decimal comma or ratio colon between digits -> decimal dot / division
        s = s.replace(Regex("(?<=\\d),(?=\\d)"), ".")
        s = s.replace(Regex("(?<=\\d)\\s*:\\s*(?=\\d)"), "/")

        // Protect known math functions before correcting numeric look-alike letters
        val placeholders = mutableListOf<Pair<String, String>>()
        protectedFunctions.forEachIndexed { idx, fn ->
            val token = "##FN$idx##"
            val regex = Regex("\\b$fn\\b", RegexOption.IGNORE_CASE)
            if (regex.containsMatchIn(s)) {
                s = s.replace(regex, token)
                placeholders.add(token to fn)
            }
        }

        // When digits are present, replace 'x'/'X' flanked by digits, parentheses, or numeric look-alikes before token normalization
        if (s.any { it in '0'..'9' }) {
            s = s.replace(Regex("(?<=[0-9)OolI|SsBZzgqbG])\\s*[xX]\\s*(?=[0-9(OolI|SsBZzgqbG])"), "*")
        }

        // Token-level pass: convert tokens composed strictly of digits & numeric look-alikes (e.g. "lO" -> "10", "ll" -> "11")
        val lookAlikeMap = mapOf(
            'O' to '0', 'o' to '0',
            'l' to '1', 'I' to '1', '|' to '1',
            'S' to '5', 's' to '5',
            'B' to '8',
            'Z' to '2', 'z' to '2',
            'g' to '9', 'q' to '9',
            'b' to '6', 'G' to '6'
        )
        s = Regex("\\b[0-9OolI|SsBZzgqbG]+\\b").replace(s) { match ->
            val word = match.value
            val hasDigit = word.any { it in '0'..'9' }
            val hasAllLookAlikes = word.all { it in '0'..'9' || it in lookAlikeMap }
            if (hasAllLookAlikes && (hasDigit || word.length >= 2 || word in listOf("O", "o", "l", "I", "|", "S", "s", "B", "Z", "z", "g", "q", "b", "G"))) {
                buildString(word.length) {
                    word.forEach { append(lookAlikeMap[it] ?: it) }
                }
            } else {
                word
            }
        }

        // Correct remaining single-character letter/digit confusions in numeric context
        val chars = s.toCharArray()
        for (i in chars.indices) {
            val c = chars[i]
            val prev = chars.getOrNull(i - 1)
            val next = chars.getOrNull(i + 1)
            val hasDigitOrOpNeighbor = isDigitOrMathOp(prev) || isDigitOrMathOp(next)
            val isIsolatedSingleLetter = (prev == null || prev.isWhitespace() || isMathOp(prev)) &&
                (next == null || next.isWhitespace() || isMathOp(next))

            chars[i] = when (c) {
                'O', 'o' -> if (hasDigitOrOpNeighbor || isIsolatedSingleLetter) '0' else c
                'l', 'I', '|' -> if (hasDigitOrOpNeighbor || isIsolatedSingleLetter) '1' else c
                'S', 's' -> if (hasDigitOrOpNeighbor || isIsolatedSingleLetter) '5' else c
                'B' -> if (hasDigitOrOpNeighbor || isIsolatedSingleLetter) '8' else c
                'Z', 'z' -> if (hasDigitOrOpNeighbor || isIsolatedSingleLetter) '2' else c
                'g', 'q' -> if (hasDigitOrOpNeighbor || isIsolatedSingleLetter) '9' else c
                'b', 'G' -> if (hasDigitOrOpNeighbor || isIsolatedSingleLetter) '6' else c
                else -> c
            }
        }
        s = String(chars)

        // Final pass to convert 'x'/'X' and 't' adjacent to newly-normalized digits
        s = s.replace(Regex("(?<=[0-9)])\\s*[xX]\\s*(?=[0-9(])"), "*")
        s = s.replace(Regex("(?<=[0-9)])\\s+t\\s+(?=[0-9(])"), "+")

        for ((token, fn) in placeholders) {
            s = s.replace(token, fn)
        }
        return s.replace(Regex("\\s+"), " ").trim()
    }

    fun pickBestLeafText(
        candidates: List<String>,
        strokes: List<MathStrokeFeature>
    ): String? {
        // Pure geometric fallback for unambiguous 1- or 2-stroke operators
        if (strokes.size == 1 && strokes[0].isHorizontalBar) {
            return "-"
        }
        if (strokes.size == 2 && MathSpatialTreeParser.isPlusOperator(strokes[0], strokes[1])) {
            return "+"
        }
        if (strokes.size == 2 && MathSpatialTreeParser.isMultiplyOperator(strokes[0], strokes[1])) {
            return "*"
        }

        var bestText: String? = null
        var bestScore = Int.MIN_VALUE

        candidates.forEachIndexed { rankIdx, raw ->
            val norm = normalizeMathText(raw)
            if (norm.isBlank()) return@forEachIndexed
            if (!isValidMathString(norm)) return@forEachIndexed

            // Prefer higher-ranked candidates from ML Kit that evaluate cleanly or contain digits
            val hasDigit = norm.any { it in '0'..'9' }
            val hasOnlyMathChars = norm.all { it in '0'..'9' || it in allowedMathChars }
            val isWholeEvaluatable = LocalMathSolver.evaluate(norm) != null
            val trimmedEdgeCore = norm.trim().let { trimmed ->
                when {
                    trimmed.length > 1 && trimmed.first() in charArrayOf('+', '-', '*', '/') ->
                        trimmed.substring(1).trim()
                    trimmed.length > 1 && trimmed.last() in charArrayOf('+', '-', '*', '/') ->
                        trimmed.dropLast(1).trim()
                    else -> null
                }
            }
            val isEdgeOperatorValid = trimmedEdgeCore != null && LocalMathSolver.evaluate(trimmedEdgeCore) != null

            var score = 100 - rankIdx * 12
            if (hasDigit) score += 30
            if (hasOnlyMathChars) score += 20
            if (isWholeEvaluatable) score += 25 else if (isEdgeOperatorValid) score += 22

            if (score > bestScore) {
                bestScore = score
                bestText = norm
            }
        }

        return bestText
    }

    private fun isValidMathString(text: String): Boolean {
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c in '0'..'9' || c in allowedMathChars) {
                i++
                continue
            }
            val matchedFn = protectedFunctions.firstOrNull { fn ->
                text.regionMatches(i, fn, 0, fn.length, ignoreCase = true)
            }
            if (matchedFn != null) {
                i += matchedFn.length
                continue
            }
            if (c == 'e' || c == 'E') {
                i++
                continue
            }
            return false
        }
        return true
    }

    private fun isDigitOrMathOp(c: Char?): Boolean {
        if (c == null) return false
        return c in '0'..'9' || isMathOp(c)
    }

    private fun isMathOp(c: Char): Boolean {
        return c == '+' || c == '-' || c == '*' || c == '/' || c == '^' || c == '(' || c == ')' || c == '.'
    }
}
