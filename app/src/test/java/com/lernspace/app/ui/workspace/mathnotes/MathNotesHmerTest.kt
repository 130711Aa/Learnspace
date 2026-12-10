package com.lernspace.app.ui.workspace.mathnotes

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MathNotesHmerTest {

    private fun hBar(index: Int, minX: Float, maxX: Float, y: Float): MathStrokeFeature {
        val halfThick = minOf(2f, (maxX - minX) * 0.10f)
        return MathStrokeFeature(
            index = index,
            minX = minX,
            minY = y - halfThick,
            maxX = maxX,
            maxY = y + halfThick,
            startX = minX,
            startY = y,
            endX = maxX,
            endY = y,
            pathLength = maxX - minX,
            points = listOf(minX to y, (minX + maxX) * 0.5f to y, maxX to y)
        )
    }

    private fun vBar(index: Int, x: Float, minY: Float, maxY: Float): MathStrokeFeature {
        val halfThick = minOf(2f, (maxY - minY) * 0.10f)
        return MathStrokeFeature(
            index = index,
            minX = x - halfThick,
            minY = minY,
            maxX = x + halfThick,
            maxY = maxY,
            startX = x,
            startY = minY,
            endX = x,
            endY = maxY,
            pathLength = maxY - minY,
            points = listOf(x to minY, x to (minY + maxY) * 0.5f, x to maxY)
        )
    }

    private fun boxStroke(index: Int, minX: Float, minY: Float, maxX: Float, maxY: Float): MathStrokeFeature {
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        return MathStrokeFeature(
            index = index,
            minX = minX,
            minY = minY,
            maxX = maxX,
            maxY = maxY,
            startX = minX,
            startY = minY,
            endX = maxX,
            endY = maxY,
            pathLength = (maxX - minX) + (maxY - minY) * 2f,
            points = listOf(minX to minY, maxX to minY, maxX to maxY, cx to cy, minX to maxY)
        )
    }

    private fun radicalStroke(index: Int, minX: Float, minY: Float, maxX: Float, maxY: Float): MathStrokeFeature {
        val w = maxX - minX
        val h = maxY - minY
        val pts = listOf(
            minX to (minY + h * 0.55f),
            (minX + w * 0.14f) to maxY,
            (minX + w * 0.28f) to minY,
            (minX + w * 0.65f) to minY,
            maxX to (minY + h * 0.03f)
        )
        return MathStrokeFeature(
            index = index,
            minX = minX,
            minY = minY,
            maxX = maxX,
            maxY = maxY,
            startX = pts.first().first,
            startY = pts.first().second,
            endX = pts.last().first,
            endY = pts.last().second,
            pathLength = w + h * 1.4f,
            points = pts
        )
    }

    @Test
    fun testDetectEqualsSignAndRejectInvalidPairs() {
        // Valid: 2 + 3 =
        val two = boxStroke(0, 50f, 180f, 80f, 225f)
        val plusH = hBar(1, 95f, 125f, 202f)
        val plusV = vBar(2, 110f, 187f, 217f)
        val three = boxStroke(3, 140f, 180f, 170f, 225f)
        val eqTop = hBar(4, 190f, 230f, 194f)
        val eqBot = hBar(5, 190f, 230f, 212f)

        val eq = MathEqualsAndCollector.detectRecentEqualsSign(
            allStrokes = listOf(two, plusH, plusV, three, eqTop, eqBot),
            recentStrokeIndices = listOf(5)
        )
        assertNotNull("Should detect '=' from recent bottom bar", eq)
        assertEquals(4, eq!!.topStrokeIndex)
        assertEquals(5, eq.bottomStrokeIndex)

        // Reject single '-' bar
        val onlyMinus = MathEqualsAndCollector.detectRecentEqualsSign(
            allStrokes = listOf(two, eqTop),
            recentStrokeIndices = listOf(1)
        )
        assertNull("Single minus bar must not trigger '='", onlyMinus)

        // Reject two vertical bars ('||')
        val v1 = vBar(10, 190f, 180f, 220f)
        val v2 = vBar(11, 206f, 180f, 220f)
        assertNull(
            "Parallel vertical bars must not trigger '='",
            MathEqualsAndCollector.detectRecentEqualsSign(listOf(two, v1, v2), listOf(11))
        )

        // Reject when answer strokes already exist on the right of '='
        val rightAns = boxStroke(6, 250f, 180f, 280f, 225f)
        assertNull(
            "Should not re-trigger '=' when user already wrote answer on the right",
            MathEqualsAndCollector.detectRecentEqualsSign(
                allStrokes = listOf(two, plusH, plusV, three, eqTop, eqBot, rightAns),
                recentStrokeIndices = listOf(5)
            )
        )
    }

    @Test
    fun testCollectExpressionStrokesFractionAndNestedFraction() {
        // Fraction: (12 + 8) / 4 =
        val num1 = boxStroke(0, 100f, 110f, 125f, 155f)
        val num2 = boxStroke(1, 132f, 110f, 158f, 155f)
        val numPlusH = hBar(2, 170f, 198f, 133f)
        val numPlusV = vBar(3, 184f, 118f, 148f)
        val num8 = boxStroke(4, 210f, 110f, 238f, 155f)
        val fracBar = hBar(5, 92f, 248f, 175f)
        val den4a = boxStroke(6, 155f, 192f, 185f, 236f)
        val eqTop = hBar(7, 270f, 308f, 166f)
        val eqBot = hBar(8, 270f, 308f, 184f)

        val all = listOf(num1, num2, numPlusH, numPlusV, num8, fracBar, den4a, eqTop, eqBot)
        val eq = MathEqualsAndCollector.detectRecentEqualsSign(all, listOf(8))!!
        val collected = MathEqualsAndCollector.collectExpressionStrokes(all, eq)

        assertEquals(
            "All 7 expression strokes (numerator, fraction bar, denominator) must be collected",
            setOf(0, 1, 2, 3, 4, 5, 6),
            collected.map { it.index }.toSet()
        )
    }

    @Test
    fun testCollectExpressionStrokesSumOfTwoFractionsAndMultiRowIsolation() {
        // Unrelated equation row far above: 9 + 1 = 10 (y ~ 40)
        val upper9 = boxStroke(0, 100f, 20f, 125f, 60f)
        val upperEq1 = hBar(1, 200f, 235f, 32f)
        val upperEq2 = hBar(2, 200f, 235f, 48f)

        // Target row at y ~ 240: 1/2 + 1/3 =
        val n1 = boxStroke(10, 110f, 180f, 130f, 220f)
        val bar1 = hBar(11, 95f, 150f, 240f)
        val d1 = boxStroke(12, 110f, 258f, 135f, 298f)
        val plusH = hBar(13, 165f, 195f, 240f)
        val plusV = vBar(14, 180f, 225f, 255f)
        val n2 = boxStroke(15, 225f, 180f, 245f, 220f)
        val bar2 = hBar(16, 210f, 265f, 240f)
        val d2 = boxStroke(17, 225f, 258f, 250f, 298f)
        val eq1 = hBar(18, 285f, 325f, 232f)
        val eq2 = hBar(19, 285f, 325f, 248f)

        val all = listOf(upper9, upperEq1, upperEq2, n1, bar1, d1, plusH, plusV, n2, bar2, d2, eq1, eq2)
        val eq = MathEqualsAndCollector.detectRecentEqualsSign(all, listOf(19))!!
        val collected = MathEqualsAndCollector.collectExpressionStrokes(all, eq)
        val ids = collected.map { it.index }.toSet()

        assertEquals(setOf(10, 11, 12, 13, 14, 15, 16, 17), ids)
        assertFalse("Must not steal strokes from unrelated upper equation row", 0 in ids)
    }

    @Test
    fun testCollectNestedFractionRadicalAndExponent() {
        // Nested fraction ((1/2) + 1) / 3 =
        val topN = boxStroke(0, 135f, 70f, 150f, 100f)
        val innerBar = hBar(1, 120f, 165f, 112f)
        val topD = boxStroke(2, 132f, 122f, 155f, 152f)
        val innerPlusH = hBar(3, 175f, 200f, 112f)
        val innerPlusV = vBar(4, 187f, 100f, 124f)
        val innerOne = boxStroke(5, 210f, 92f, 225f, 130f)
        val outerBar = hBar(6, 110f, 240f, 170f)
        val outerD = boxStroke(7, 165f, 190f, 190f, 230f)
        val eq1 = hBar(8, 260f, 298f, 162f)
        val eq2 = hBar(9, 260f, 298f, 178f)

        val nestedAll = listOf(topN, innerBar, topD, innerPlusH, innerPlusV, innerOne, outerBar, outerD, eq1, eq2)
        val nestedEq = MathEqualsAndCollector.detectRecentEqualsSign(nestedAll, listOf(9))!!
        val nestedCollected = MathEqualsAndCollector.collectExpressionStrokes(nestedAll, nestedEq)
        assertEquals((0..7).toSet(), nestedCollected.map { it.index }.toSet())

        // Radical + Exponent: sqrt(16) + 3^2 =
        val rad = radicalStroke(20, 80f, 160f, 180f, 225f)
        val r1 = boxStroke(21, 118f, 178f, 134f, 218f)
        val r6 = boxStroke(22, 144f, 178f, 168f, 218f)
        val pH = hBar(23, 195f, 225f, 195f)
        val pV = vBar(24, 210f, 180f, 210f)
        val base3 = boxStroke(25, 240f, 175f, 270f, 222f)
        val exp2 = boxStroke(26, 276f, 152f, 296f, 182f)
        val re1 = hBar(27, 315f, 355f, 188f)
        val re2 = hBar(28, 315f, 355f, 204f)

        val radAll = listOf(rad, r1, r6, pH, pV, base3, exp2, re1, re2)
        val radEq = MathEqualsAndCollector.detectRecentEqualsSign(radAll, listOf(28))!!
        val radCollected = MathEqualsAndCollector.collectExpressionStrokes(radAll, radEq)
        assertEquals((20..26).toSet(), radCollected.map { it.index }.toSet())
    }

    @Test
    fun testSpatialTreeParserRecursiveFractionAndEvaluation() = runBlocking {
        // Build nested fraction ((12 + 8) / 4) + 3^2 = -> 5 + 9 = 14
        val s12 = boxStroke(0, 100f, 105f, 145f, 145f)
        val sPlusN_H = hBar(1, 155f, 180f, 125f)
        val sPlusN_V = vBar(2, 167f, 112f, 138f)
        val s8 = boxStroke(3, 190f, 105f, 215f, 145f)
        val bar = hBar(4, 92f, 225f, 165f)
        val s4 = boxStroke(5, 148f, 182f, 174f, 222f)
        val mainPlusH = hBar(6, 242f, 270f, 165f)
        val mainPlusV = vBar(7, 256f, 150f, 180f)
        val base3 = boxStroke(8, 286f, 142f, 316f, 188f)
        val exp2 = boxStroke(9, 322f, 120f, 342f, 150f)

        val exprStrokes = listOf(s12, sPlusN_H, sPlusN_V, s8, bar, s4, mainPlusH, mainPlusV, base3, exp2)
        val tree = MathSpatialTreeParser.buildTree(exprStrokes, unitH = 45f)

        val mockRecognizer = LeafInkRecognizer { leaf ->
            when (leaf.map { it.index }.toSet()) {
                setOf(0) -> listOf("12")
                setOf(3) -> listOf("8")
                setOf(0, 1, 2, 3) -> listOf("12 + 8")
                setOf(5) -> listOf("4")
                setOf(8) -> listOf("3")
                setOf(9) -> listOf("2")
                else -> emptyList()
            }
        }

        val expr = MathSpatialTreeParser.recognizeToExpression(tree, mockRecognizer)
        assertNotNull("Expected non-null expr for tree=$tree", expr)
        val result = LocalMathSolver.evaluate(expr!!)
        assertNotNull("Evaluated result must not be null for $expr", result)
        assertEquals("14", result!!.formatted)
    }

    @Test
    fun testSpatialTreeParserNestedFractionAndRadical() = runBlocking {
        // ((1/2) + 1) / 3 = -> 1.5 / 3 = 0.5
        val n1 = boxStroke(0, 135f, 65f, 150f, 95f)
        val innerBar = hBar(1, 120f, 165f, 108f)
        val d2 = boxStroke(2, 132f, 120f, 155f, 150f)
        val pH = hBar(3, 175f, 200f, 108f)
        val pV = vBar(4, 187f, 96f, 120f)
        val one = boxStroke(5, 210f, 90f, 225f, 126f)
        val outerBar = hBar(6, 110f, 240f, 168f)
        val outerD = boxStroke(7, 165f, 188f, 190f, 228f)

        val tree = MathSpatialTreeParser.buildTree(
            listOf(n1, innerBar, d2, pH, pV, one, outerBar, outerD),
            unitH = 42f
        )
        val mockRecognizer = LeafInkRecognizer { leaf ->
            when (leaf.map { it.index }.toSet()) {
                setOf(0) -> listOf("1")
                setOf(2) -> listOf("2")
                setOf(5) -> listOf("1")
                setOf(7) -> listOf("3")
                else -> emptyList()
            }
        }

        val expr = MathSpatialTreeParser.recognizeToExpression(tree, mockRecognizer)!!
        val res = LocalMathSolver.evaluate(expr)!!
        assertEquals("0.5", res.formatted)

        // Radical: sqrt(16) -> 4
        val rad = radicalStroke(10, 80f, 160f, 180f, 225f)
        val r16 = boxStroke(11, 120f, 178f, 168f, 218f)
        val radTree = MathSpatialTreeParser.buildTree(listOf(rad, r16), unitH = 45f)
        val radExpr = MathSpatialTreeParser.recognizeToExpression(radTree, LeafInkRecognizer { listOf("16") })!!
        assertEquals("4", LocalMathSolver.evaluate(radExpr)!!.formatted)
    }

    @Test
    fun testCandidateRankerAndLocalSolver() {
        assertEquals("2*3 + 5", MathCandidateRanker.normalizeMathText("2 x 3 + S"))
        assertEquals("10 + 8", MathCandidateRanker.normalizeMathText("lO + B"))
        assertEquals("sqrt(16) + 2^2", MathCandidateRanker.normalizeMathText("sqrt(16) + 2²"))

        assertEquals("7", LocalMathSolver.evaluate("1 + 2 * 3")!!.formatted)
        assertEquals("512", LocalMathSolver.evaluate("2^3^2")!!.formatted)
        assertEquals("120", LocalMathSolver.evaluate("5!")!!.formatted)
        assertEquals("0.5", LocalMathSolver.evaluate("50%")!!.formatted)
        assertEquals("12", LocalMathSolver.evaluate("2(3 + 3)")!!.formatted)
        assertEquals("6", LocalMathSolver.evaluate("2sqrt(9)")!!.formatted)
        assertNull(LocalMathSolver.evaluate("10 / 0"))
        assertNull(LocalMathSolver.evaluate("hello world"))
    }

    @Test
    fun testVectorMathGlyphPaths() {
        val polylines = VectorMathGlyphPaths.buildWorldPolylines(
            text = "-12.50",
            startX = 300f,
            centerY = 200f,
            targetHeight = 52f
        )
        assertTrue("All characters in -12.50 should emit vector polylines", polylines.size >= 6)
        assertTrue("Every polyline must have at least 2 points", polylines.all { it.size >= 2 })
        val minX = polylines.flatten().minOf { it.first }
        assertTrue("Rendered answer must start near startX", minX >= 290f)
    }

    @Test
    fun testSlantedEqualsSignDetected() {
        // ~18 degree upward/downward slanted '=' bars (dy/dx ~ 0.325)
        fun slantedBar(index: Int, minX: Float, maxX: Float, startY: Float, endY: Float): MathStrokeFeature {
            val minY = minOf(startY, endY)
            val maxY = maxOf(startY, endY)
            val len = kotlin.math.hypot(maxX - minX, endY - startY)
            return MathStrokeFeature(
                index = index,
                minX = minX,
                minY = minY,
                maxX = maxX,
                maxY = maxY,
                startX = minX,
                startY = startY,
                endX = maxX,
                endY = endY,
                pathLength = len * 1.04f,
                points = listOf(minX to startY, ((minX + maxX) * 0.5f) to ((startY + endY) * 0.5f), maxX to endY)
            )
        }

        val left2 = boxStroke(0, 100f, 175f, 128f, 220f)
        val eqTop = slantedBar(1, 150f, 195f, 194f, 180f) // rise = 14 on run = 45 (~17.3 deg)
        val eqBot = slantedBar(2, 152f, 197f, 212f, 198f)
        assertTrue(eqTop.isHorizontalBar)
        assertTrue(eqBot.isHorizontalBar)

        val eq = MathEqualsAndCollector.detectRecentEqualsSign(listOf(left2, eqTop, eqBot), listOf(2))
        assertNotNull("Slanted ~18 deg '=' bars should trigger equals detection", eq)
    }

    @Test
    fun testFlatRowInteriorPlusContextAndFallback() = runBlocking {
        // 4 + 4 strokes (2 strokes for left '4', '+' horizontal/vertical, 2 strokes for right '4')
        val l4a = vBar(0, 100f, 170f, 200f)
        val l4b = vBar(1, 120f, 170f, 220f)
        val pH = hBar(2, 145f, 175f, 195f)
        val pV = vBar(3, 160f, 180f, 210f)
        val r4a = vBar(4, 200f, 170f, 200f)
        val r4b = vBar(5, 220f, 170f, 220f)

        val all = listOf(l4a, l4b, pH, pV, r4a, r4b)
        val tree = MathSpatialTreeParser.buildTree(all, unitH = 50f)
        assertTrue("Flat 1D '4 + 4' row should remain a single Leaf for full context", tree is MathNode.Leaf)

        // Full-context recognition succeeds directly
        val fullExpr = MathSpatialTreeParser.recognizeToExpression(tree, LeafInkRecognizer { leaf ->
            if (leaf.size == 6) listOf("4 + 4") else emptyList()
        }, unitH = 50f)
        assertEquals("8", LocalMathSolver.evaluate(fullExpr!!)!!.formatted)

        // Fallback: if full-leaf recognition returns empty, interior '+' fallback splits to left + right
        val fallbackExpr = MathSpatialTreeParser.recognizeToExpression(tree, LeafInkRecognizer { leaf ->
            when (leaf.map { it.index }.toSet()) {
                setOf(0, 1) -> listOf("4")
                setOf(4, 5) -> listOf("4")
                else -> emptyList()
            }
        }, unitH = 50f)
        assertNotNull("Interior '+' fallback should recover expression", fallbackExpr)
        assertEquals("8", LocalMathSolver.evaluate(fallbackExpr!!)!!.formatted)
    }

    @Test
    fun testChainedMultiplicationNormalizationAndGeometricFallback() = runBlocking {
        // Normalization of 'g'/'ll' misreads & no-space chained multiplication without breaking 'log'
        val normG = MathCandidateRanker.normalizeMathText("10 x g x 8")
        assertEquals("10*9*8", normG)
        assertEquals("720", LocalMathSolver.evaluate(normG)!!.formatted)

        val normLL = MathCandidateRanker.normalizeMathText("10 x 9 x 8 x ll")
        assertEquals("10*9*8*11", normLL)
        assertEquals("7920", LocalMathSolver.evaluate(normLL)!!.formatted)

        val normCompact = MathCandidateRanker.normalizeMathText("10xgx8")
        assertEquals("10*9*8", normCompact)
        assertEquals("720", LocalMathSolver.evaluate(normCompact)!!.formatted)

        assertEquals("log(100)", MathCandidateRanker.normalizeMathText("log(100)"))

        // Geometric '×' detector: crossed diagonals pass, 'V', '+', '7' fail
        fun diagStroke(index: Int, x1: Float, y1: Float, x2: Float, y2: Float): MathStrokeFeature {
            val len = kotlin.math.hypot(x2 - x1, y2 - y1)
            return MathStrokeFeature(
                index = index,
                minX = minOf(x1, x2),
                minY = minOf(y1, y2),
                maxX = maxOf(x1, x2),
                maxY = maxOf(y1, y2),
                startX = x1,
                startY = y1,
                endX = x2,
                endY = y2,
                pathLength = len,
                points = listOf(x1 to y1, ((x1 + x2) * 0.5f) to ((y1 + y2) * 0.5f), x2 to y2)
            )
        }

        val mulA = diagStroke(100, 10f, 10f, 36f, 36f)
        val mulB = diagStroke(101, 10f, 36f, 36f, 10f)
        assertTrue("Crossed diagonals must match isMultiplyOperator", MathSpatialTreeParser.isMultiplyOperator(mulA, mulB))

        // 'V' meets at bottom tip (t ~ 1.0)
        val vLeft = diagStroke(102, 10f, 10f, 23f, 36f)
        val vRight = diagStroke(103, 23f, 36f, 36f, 10f)
        assertFalse("'V' vertex must not match isMultiplyOperator", MathSpatialTreeParser.isMultiplyOperator(vLeft, vRight))

        // '+' has horizontal/vertical bars
        assertFalse("'+' must not match isMultiplyOperator", MathSpatialTreeParser.isMultiplyOperator(hBar(104, 10f, 36f, 23f), vBar(105, 23f, 10f, 36f)))

        // Chained 10 × 9 × 8 × 11 fallback when full-line recognizer returns empty
        val n10 = boxStroke(0, 50f, 170f, 82f, 215f)
        val x1a = diagStroke(1, 100f, 180f, 124f, 206f)
        val x1b = diagStroke(2, 100f, 206f, 124f, 180f)
        val n9 = boxStroke(3, 145f, 170f, 170f, 215f)
        val x2a = diagStroke(4, 190f, 180f, 214f, 206f)
        val x2b = diagStroke(5, 190f, 206f, 214f, 180f)
        val n8 = boxStroke(6, 235f, 170f, 260f, 215f)
        val x3a = diagStroke(7, 280f, 180f, 304f, 206f)
        val x3b = diagStroke(8, 280f, 206f, 304f, 180f)
        val n11 = boxStroke(9, 325f, 170f, 355f, 215f)

        val chain = listOf(n10, x1a, x1b, n9, x2a, x2b, n8, x3a, x3b, n11)
        val chainTree = MathSpatialTreeParser.buildTree(chain, unitH = 45f)
        val fallbackExpr = MathSpatialTreeParser.recognizeToExpression(chainTree, LeafInkRecognizer { leaf ->
            when (leaf.map { it.index }.toSet()) {
                setOf(0) -> listOf("10")
                setOf(3) -> listOf("9")
                setOf(6) -> listOf("8")
                setOf(9) -> listOf("11")
                else -> emptyList()
            }
        }, unitH = 45f)

        assertNotNull("Chained '10 × 9 × 8 × 11' fallback should recover expression", fallbackExpr)
        assertEquals("7920", LocalMathSolver.evaluate(fallbackExpr!!)!!.formatted)
    }

    @Test
    fun testCompactScaleFractionsAndChainedFractionMultiply() = runBlocking {
        fun diagStroke(index: Int, x1: Float, y1: Float, x2: Float, y2: Float): MathStrokeFeature {
            val len = kotlin.math.hypot(x2 - x1, y2 - y1)
            return MathStrokeFeature(
                index = index,
                minX = minOf(x1, x2),
                minY = minOf(y1, y2),
                maxX = maxOf(x1, x2),
                maxY = maxOf(y1, y2),
                startX = x1,
                startY = y1,
                endX = x2,
                endY = y2,
                pathLength = len,
                points = listOf(x1 to y1, ((x1 + x2) * 0.5f) to ((y1 + y2) * 0.5f), x2 to y2)
            )
        }

        // Exact compact scale observed in tablet logcat:
        // '=' width ~ 13.5f, height ~ 8.5f; fraction bar width ~ 15f; digits ~ 12-14f tall; '+' / '×' ~ 8f

        // 1) Compact 3/4 + 2/3 = -> 1.4167
        val c3 = boxStroke(0, 380f, 374f, 389f, 387f)
        val bar1 = hBar(1, 376f, 391f, 392f)
        val c4 = boxStroke(2, 380f, 396f, 389f, 409f)
        val pH = hBar(3, 398f, 406f, 392f)
        val pV = vBar(4, 402f, 388f, 396f)
        val c2 = boxStroke(5, 416f, 374f, 425f, 387f)
        val bar2 = hBar(6, 412f, 427f, 392f)
        val c3b = boxStroke(7, 416f, 396f, 425f, 409f)
        val eq1 = hBar(8, 451f, 464.5f, 391f)
        val eq2 = hBar(9, 451f, 464.5f, 399.5f)

        val compactSumAll = listOf(c3, bar1, c4, pH, pV, c2, bar2, c3b, eq1, eq2)
        val eqSum = MathEqualsAndCollector.detectRecentEqualsSign(compactSumAll, listOf(9))
        assertNotNull("Compact '=' must trigger", eqSum)
        val collectedSum = MathEqualsAndCollector.collectExpressionStrokes(compactSumAll, eqSum!!)
        assertEquals((0..7).toSet(), collectedSum.map { it.index }.toSet())

        val unitHSum = MathEqualsAndCollector.estimateUnitHeight(compactSumAll, eqSum)
        assertTrue("Compact unitH ($unitHSum) should stay compact (< 20f)", unitHSum < 20f)
        val sumTree = MathSpatialTreeParser.buildTree(collectedSum, unitHSum)
        assertTrue("Top-level 3/4 + 2/3 must build a Sequence", sumTree is MathNode.Sequence)
        val sumExpr = MathSpatialTreeParser.recognizeToExpression(sumTree, LeafInkRecognizer { leaf ->
            when (leaf.map { it.index }.toSet()) {
                setOf(0) -> listOf("3")
                setOf(2) -> listOf("4")
                setOf(5) -> listOf("2")
                setOf(7) -> listOf("3")
                else -> emptyList()
            }
        }, unitHSum)!!
        assertEquals("1.4167", LocalMathSolver.evaluate(sumExpr)!!.formatted)

        // 2) Compact 10 × 1/2 = -> 5
        val c10 = boxStroke(10, 355f, 320f, 370f, 333f)
        val mx1a = diagStroke(11, 376f, 322f, 384f, 330f)
        val mx1b = diagStroke(12, 376f, 330f, 384f, 322f)
        val f1n = boxStroke(13, 395f, 308f, 403f, 321f)
        val f1bar = hBar(14, 391f, 406f, 326f)
        val f1d = boxStroke(15, 395f, 331f, 404f, 344f)
        val eq10a = hBar(16, 420f, 433.5f, 322f)
        val eq10b = hBar(17, 420f, 433.5f, 330.5f)
        val tenHalfAll = listOf(c10, mx1a, mx1b, f1n, f1bar, f1d, eq10a, eq10b)
        val eqTen = MathEqualsAndCollector.detectRecentEqualsSign(tenHalfAll, listOf(17))!!
        val unitHTen = MathEqualsAndCollector.estimateUnitHeight(tenHalfAll, eqTen)
        val colTen = MathEqualsAndCollector.collectExpressionStrokes(tenHalfAll, eqTen)
        assertEquals((10..15).toSet(), colTen.map { it.index }.toSet())
        val tenTree = MathSpatialTreeParser.buildTree(colTen, unitHTen)
        val tenExpr = MathSpatialTreeParser.recognizeToExpression(tenTree, LeafInkRecognizer { leaf ->
            when (leaf.map { it.index }.toSet()) {
                setOf(10) -> listOf("10")
                setOf(13) -> listOf("1")
                setOf(15) -> listOf("2")
                else -> emptyList()
            }
        }, unitHTen)!!
        assertEquals("5", LocalMathSolver.evaluate(tenExpr)!!.formatted)

        // 3) Compact chained fraction multiply: 2/5 × 4 × 3/4 × 5 = -> 6
        val m2 = boxStroke(20, 305f, 200f, 314f, 213f)
        val mbar1 = hBar(21, 301f, 316f, 218f)
        val m5 = boxStroke(22, 305f, 223f, 314f, 236f)
        val ma1 = diagStroke(23, 322f, 214f, 330f, 222f)
        val ma2 = diagStroke(24, 322f, 222f, 330f, 214f)
        val m4 = boxStroke(25, 336f, 211f, 346f, 225f)
        val mb1 = diagStroke(26, 352f, 214f, 360f, 222f)
        val mb2 = diagStroke(27, 352f, 222f, 360f, 214f)
        val m3 = boxStroke(28, 370f, 200f, 379f, 213f)
        val mbar2 = hBar(29, 366f, 381f, 218f)
        val m4b = boxStroke(30, 370f, 223f, 379f, 236f)
        val mc1 = diagStroke(31, 387f, 214f, 395f, 222f)
        val mc2 = diagStroke(32, 387f, 222f, 395f, 214f)
        val m5b = boxStroke(33, 401f, 211f, 411f, 225f)
        val meq1 = hBar(34, 424f, 437.5f, 214f)
        val meq2 = hBar(35, 424f, 437.5f, 222.5f)

        val chainAll = listOf(m2, mbar1, m5, ma1, ma2, m4, mb1, mb2, m3, mbar2, m4b, mc1, mc2, m5b, meq1, meq2)
        val eqChain = MathEqualsAndCollector.detectRecentEqualsSign(chainAll, listOf(35))!!
        val unitHChain = MathEqualsAndCollector.estimateUnitHeight(chainAll, eqChain)
        val colChain = MathEqualsAndCollector.collectExpressionStrokes(chainAll, eqChain)
        assertEquals((20..33).toSet(), colChain.map { it.index }.toSet())
        val chainTree = MathSpatialTreeParser.buildTree(colChain, unitHChain)
        val chainExpr = MathSpatialTreeParser.recognizeToExpression(chainTree, LeafInkRecognizer { leaf ->
            when (leaf.map { it.index }.toSet()) {
                setOf(20) -> listOf("2")
                setOf(22) -> listOf("5")
                setOf(25) -> listOf("4")
                setOf(28) -> listOf("3")
                setOf(30) -> listOf("4")
                setOf(33) -> listOf("5")
                else -> emptyList()
            }
        }, unitHChain)!!
        assertEquals("6", LocalMathSolver.evaluate(chainExpr)!!.formatted)

        // 4) pickBestLeafText preserves trailing/leading operator candidate over dropped-operator lower candidate
        val picked = MathCandidateRanker.pickBestLeafText(
            candidates = listOf("34t", "34+", "34"),
            strokes = listOf(c3, c4)
        )
        assertEquals("34+", picked)
    }
}
