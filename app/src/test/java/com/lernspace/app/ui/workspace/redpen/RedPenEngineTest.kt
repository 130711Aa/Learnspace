package com.lernspace.app.ui.workspace.redpen

import androidx.compose.ui.geometry.Rect
import com.lernspace.app.data.local.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RedPenEngineTest {

    @Test
    fun clusterBoxesIntoLinesSeparatesRuledEquationLinesTopToBottom() {
        val boxes = listOf(
            // Line 3 (out of order intentionally)
            LineBoxInput(id = 30, minX = 120f, minY = 280f, maxX = 170f, maxY = 322f),
            LineBoxInput(id = 31, minX = 190f, minY = 282f, maxX = 260f, maxY = 320f),
            // Line 1
            LineBoxInput(id = 10, minX = 120f, minY = 160f, maxX = 165f, maxY = 200f),
            LineBoxInput(id = 11, minX = 180f, minY = 162f, maxX = 240f, maxY = 198f),
            // Line 2
            LineBoxInput(id = 20, minX = 120f, minY = 220f, maxX = 170f, maxY = 260f),
            LineBoxInput(id = 21, minX = 185f, minY = 222f, maxX = 250f, maxY = 258f),
            // Line 4
            LineBoxInput(id = 40, minX = 120f, minY = 340f, maxX = 210f, maxY = 380f)
        )

        val groups = RedPenLineClusterer.clusterBoxesIntoLines(boxes)
        assertEquals(4, groups.size)
        assertEquals(listOf(10, 11), groups[0].itemIds.sorted())
        assertEquals(listOf(20, 21), groups[1].itemIds.sorted())
        assertEquals(listOf(30, 31), groups[2].itemIds.sorted())
        assertEquals(listOf(40), groups[3].itemIds.sorted())
        assertEquals(listOf(1, 2, 3, 4), groups.map { it.lineNumber })
    }

    @Test
    fun clusterBoxesAttachesTinyDotsToNearestLine() {
        val boxes = listOf(
            // Line 1: "x = 1.5" with decimal point tiny dot
            LineBoxInput(id = 1, minX = 100f, minY = 160f, maxX = 140f, maxY = 202f),
            LineBoxInput(id = 2, minX = 150f, minY = 162f, maxX = 220f, maxY = 200f),
            LineBoxInput(id = 3, minX = 185f, minY = 193f, maxX = 192f, maxY = 200f), // tiny dot
            // Line 2
            LineBoxInput(id = 4, minX = 100f, minY = 240f, maxX = 200f, maxY = 280f)
        )

        val groups = RedPenLineClusterer.clusterBoxesIntoLines(boxes)
        assertEquals(2, groups.size)
        assertTrue(groups[0].itemIds.contains(3))
    }

    @Test
    fun clusterBoxesMergesLocalFractionBarWithoutMergingWideDivider() {
        val boxes = listOf(
            // Wide header line across full width
            LineBoxInput(id = 1, minX = 100f, minY = 100f, maxX = 620f, maxY = 140f),
            // Wide page divider bar spanning full width (must NOT merge line 1 and line 2)
            LineBoxInput(id = 2, minX = 100f, minY = 150f, maxX = 620f, maxY = 156f),
            // Line 2: has a local fraction numerator + bar + denominator on left, plus "= 5"
            LineBoxInput(id = 3, minX = 120f, minY = 180f, maxX = 180f, maxY = 216f), // numerator
            LineBoxInput(id = 4, minX = 115f, minY = 222f, maxX = 190f, maxY = 226f), // local fraction bar
            LineBoxInput(id = 5, minX = 135f, minY = 232f, maxX = 175f, maxY = 268f), // denominator
            LineBoxInput(id = 6, minX = 210f, minY = 205f, maxX = 290f, maxY = 245f)  // "= 5"
        )

        val groups = RedPenLineClusterer.clusterBoxesIntoLines(boxes)
        assertEquals(2, groups.size)
        assertTrue(groups[0].itemIds.contains(1))
        assertTrue(groups[1].itemIds.containsAll(listOf(3, 4, 5, 6)))
    }

    @Test
    fun clusterBoxesReturnsEmptyForEmptyInput() {
        assertTrue(RedPenLineClusterer.clusterBoxesIntoLines(emptyList()).isEmpty())
    }

    @Test
    fun clusterBoxesIgnoresEliminationBarAndSideOperator() {
        // Mirrors a 9-line elimination + substitution layout with a long horizontal bar and '-' operator on its right
        val boxes = listOf(
            LineBoxInput(id = 1, minX = 100f, minY = 100f, maxX = 420f, maxY = 142f), // L1: 3x + 2y = 10
            LineBoxInput(id = 2, minX = 105f, minY = 160f, maxX = 415f, maxY = 202f), // L2: x + y = 4
            LineBoxInput(id = 3, minX = 100f, minY = 260f, maxX = 420f, maxY = 302f), // L3: 3x + 2y = 10
            LineBoxInput(id = 4, minX = 100f, minY = 320f, maxX = 420f, maxY = 362f), // L4: 2x + 2y = 8
            LineBoxInput(id = 99, minX = 85f, minY = 376f, maxX = 445f, maxY = 382f), // Horizontal elimination bar
            LineBoxInput(id = 100, minX = 455f, minY = 374f, maxX = 485f, maxY = 382f), // '-' sign right of bar
            LineBoxInput(id = 5, minX = 110f, minY = 402f, maxX = 410f, maxY = 444f), // L5: x = 2
            LineBoxInput(id = 6, minX = 105f, minY = 510f, maxX = 360f, maxY = 552f), // L6: x + y = 4
            LineBoxInput(id = 7, minX = 105f, minY = 570f, maxX = 365f, maxY = 612f), // L7: 2 + y = 4
            LineBoxInput(id = 8, minX = 105f, minY = 630f, maxX = 410f, maxY = 672f), // L8: 2 + y - 2 = 4 - 2
            LineBoxInput(id = 9, minX = 160f, minY = 690f, maxX = 330f, maxY = 732f)  // L9: y = 2
        )

        val groups = RedPenLineClusterer.clusterBoxesIntoLines(boxes)
        assertEquals(9, groups.size)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8, 9), groups.flatMap { it.itemIds }.sorted())
    }

    @Test
    fun clusterBoxesKeepsPrimesAndExponentsWithParentDerivativeLines() {
        val boxes = listOf(
            // Line 1: f(x) = x^2 + 6x - 8 (with raised exponent '2')
            LineBoxInput(id = 1, minX = 100f, minY = 120f, maxX = 190f, maxY = 165f),
            LineBoxInput(id = 2, minX = 210f, minY = 122f, maxX = 240f, maxY = 162f),
            LineBoxInput(id = 3, minX = 242f, minY = 110f, maxX = 258f, maxY = 130f), // exponent ^2
            LineBoxInput(id = 4, minX = 265f, minY = 122f, maxX = 360f, maxY = 162f),
            // Line 2: f'(x) = 2x + 6 (with prime apostrophe ')
            LineBoxInput(id = 5, minX = 100f, minY = 200f, maxX = 120f, maxY = 245f),
            LineBoxInput(id = 6, minX = 122f, minY = 190f, maxX = 132f, maxY = 212f), // prime '
            LineBoxInput(id = 7, minX = 136f, minY = 200f, maxX = 320f, maxY = 245f),
            // Line 3: f''(x) = 2 (with double prime '')
            LineBoxInput(id = 8, minX = 100f, minY = 280f, maxX = 120f, maxY = 325f),
            LineBoxInput(id = 9, minX = 122f, minY = 270f, maxX = 130f, maxY = 292f), // prime 1
            LineBoxInput(id = 10, minX = 133f, minY = 270f, maxX = 141f, maxY = 292f), // prime 2
            LineBoxInput(id = 11, minX = 145f, minY = 280f, maxX = 290f, maxY = 325f)
        )

        val groups = RedPenLineClusterer.clusterBoxesIntoLines(boxes)
        assertEquals(3, groups.size)
        assertTrue(groups[0].itemIds.containsAll(listOf(1, 2, 3, 4)))
        assertTrue(groups[1].itemIds.containsAll(listOf(5, 6, 7)))
        assertTrue(groups[2].itemIds.containsAll(listOf(8, 9, 10, 11)))
    }

    @Test
    fun clusterBoxesKeepsDoubleDerivativeTogetherDespiteManyFlatEqualsAndMinusStrokes() {
        // Simulates many flat '=' / '-' / crossbar strokes that previously dragged medianHeight down
        val boxes = listOf(
            // Line 1: f(x) = x^2 + 6x - 8
            LineBoxInput(id = 1, minX = 100f, minY = 100f, maxX = 112f, maxY = 148f), // f
            LineBoxInput(id = 2, minX = 96f, minY = 122f, maxX = 116f, maxY = 126f),  // f crossbar
            LineBoxInput(id = 3, minX = 120f, minY = 105f, maxX = 160f, maxY = 145f), // (x)
            LineBoxInput(id = 4, minX = 175f, minY = 118f, maxX = 198f, maxY = 123f), // = top
            LineBoxInput(id = 5, minX = 175f, minY = 129f, maxX = 198f, maxY = 134f), // = bottom
            LineBoxInput(id = 6, minX = 210f, minY = 104f, maxX = 330f, maxY = 146f), // x^2 + 6x
            LineBoxInput(id = 7, minX = 340f, minY = 122f, maxX = 365f, maxY = 127f), // -
            LineBoxInput(id = 8, minX = 372f, minY = 106f, maxX = 395f, maxY = 146f), // 8
            // Line 2: f'(x) = 2x + 6
            LineBoxInput(id = 9, minX = 100f, minY = 190f, maxX = 112f, maxY = 238f), // f
            LineBoxInput(id = 10, minX = 96f, minY = 212f, maxX = 116f, maxY = 216f), // f crossbar
            LineBoxInput(id = 11, minX = 118f, minY = 185f, maxX = 126f, maxY = 204f), // '
            LineBoxInput(id = 12, minX = 130f, minY = 195f, maxX = 168f, maxY = 235f), // (x)
            LineBoxInput(id = 13, minX = 180f, minY = 208f, maxX = 202f, maxY = 213f), // = top
            LineBoxInput(id = 14, minX = 180f, minY = 219f, maxX = 202f, maxY = 224f), // = bottom
            LineBoxInput(id = 15, minX = 214f, minY = 196f, maxX = 310f, maxY = 236f), // 2x + 6
            // Line 3: f''(x) = 2
            LineBoxInput(id = 16, minX = 100f, minY = 280f, maxX = 112f, maxY = 328f), // f
            LineBoxInput(id = 17, minX = 96f, minY = 302f, maxX = 116f, maxY = 306f), // f crossbar
            LineBoxInput(id = 18, minX = 118f, minY = 275f, maxX = 125f, maxY = 294f), // '
            LineBoxInput(id = 19, minX = 128f, minY = 275f, maxX = 135f, maxY = 294f), // ''
            LineBoxInput(id = 20, minX = 140f, minY = 285f, maxX = 176f, maxY = 325f), // (x)
            LineBoxInput(id = 21, minX = 188f, minY = 298f, maxX = 210f, maxY = 303f), // = top
            LineBoxInput(id = 22, minX = 188f, minY = 309f, maxX = 210f, maxY = 314f), // = bottom
            LineBoxInput(id = 23, minX = 224f, minY = 286f, maxX = 248f, maxY = 324f)  // 2
        )

        val groups = RedPenLineClusterer.clusterBoxesIntoLines(boxes)
        assertEquals(3, groups.size)
        assertEquals(listOf(1, 2, 3), groups.map { it.lineNumber })
    }

    @Test
    fun clusterBoxesKeepsTrigLimitWithWideFractionsAndSubscriptsOnThreeLines() {
        // Mirrors: lim_{x->0} (1 - cos 2x)/x^2 = (1 - (1 - 2sin^2 x))/x^2 = (2sin^2 x)/x^2
        //          = lim_{x->0} (2sin^2 x)/x^2
        //          2
        val boxes = listOf(
            // Line 1 main row (y ~ 100..150)
            LineBoxInput(id = 1, minX = 80f, minY = 100f, maxX = 160f, maxY = 152f),   // lim
            LineBoxInput(id = 2, minX = 185f, minY = 100f, maxX = 365f, maxY = 148f),  // 1 - cos 2x
            LineBoxInput(id = 3, minX = 180f, minY = 156f, maxX = 370f, maxY = 162f),  // wide fraction bar 1 (>3.5*medianH)
            LineBoxInput(id = 4, minX = 380f, minY = 148f, maxX = 406f, maxY = 153f),  // = top stroke beside bar 1
            LineBoxInput(id = 21, minX = 380f, minY = 160f, maxX = 406f, maxY = 165f), // = bottom stroke beside bar 1
            LineBoxInput(id = 5, minX = 430f, minY = 100f, maxX = 720f, maxY = 148f),  // 1 - (1 - 2sin^2 x)
            LineBoxInput(id = 6, minX = 425f, minY = 156f, maxX = 725f, maxY = 162f),  // wide fraction bar 2
            LineBoxInput(id = 7, minX = 735f, minY = 148f, maxX = 761f, maxY = 153f),  // = top stroke beside bar 2
            LineBoxInput(id = 22, minX = 735f, minY = 160f, maxX = 761f, maxY = 165f), // = bottom stroke beside bar 2
            LineBoxInput(id = 8, minX = 785f, minY = 100f, maxX = 965f, maxY = 148f),  // 2 sin^2 x
            LineBoxInput(id = 9, minX = 780f, minY = 156f, maxX = 970f, maxY = 162f),  // wide fraction bar 3
            // Line 1 subscripts & denominators (y ~ 170..215)
            LineBoxInput(id = 10, minX = 78f, minY = 168f, maxX = 172f, maxY = 212f),  // x -> 0
            LineBoxInput(id = 11, minX = 250f, minY = 170f, maxX = 305f, maxY = 214f), // x^2
            LineBoxInput(id = 12, minX = 550f, minY = 170f, maxX = 605f, maxY = 214f), // x^2
            LineBoxInput(id = 13, minX = 850f, minY = 170f, maxX = 905f, maxY = 214f), // x^2
            // Line 2: = lim_{x->0} (2sin^2 x)/x^2
            LineBoxInput(id = 14, minX = 50f, minY = 285f, maxX = 72f, maxY = 300f),   // =
            LineBoxInput(id = 15, minX = 82f, minY = 265f, maxX = 160f, maxY = 315f),  // lim
            LineBoxInput(id = 16, minX = 185f, minY = 265f, maxX = 375f, maxY = 312f), // 2 sin^2 x
            LineBoxInput(id = 17, minX = 180f, minY = 320f, maxX = 380f, maxY = 326f), // wide fraction bar 4
            LineBoxInput(id = 18, minX = 80f, minY = 334f, maxX = 175f, maxY = 376f),  // x -> 0
            LineBoxInput(id = 19, minX = 250f, minY = 336f, maxX = 310f, maxY = 378f), // x^2
            // Line 3: 2
            LineBoxInput(id = 20, minX = 85f, minY = 440f, maxX = 118f, maxY = 485f)   // 2
        )

        val groups = RedPenLineClusterer.clusterBoxesIntoLines(boxes)
        assertEquals(3, groups.size)
        assertTrue(groups[0].itemIds.containsAll((1..13).toList() + listOf(21, 22)))
        assertTrue(groups[1].itemIds.containsAll((14..19).toList()))
        assertEquals(listOf(20), groups[2].itemIds)
    }

    @Test
    fun clusterBoxesKeepsLimitSubscriptWithoutFractionOnSingleLine() {
        val boxes = listOf(
            // Line 1: lim_{x->0} (x^2 + 3) = 3 (with multi-stroke x -> 0 tucked directly under lim)
            LineBoxInput(id = 1, minX = 80f, minY = 100f, maxX = 160f, maxY = 148f),  // lim
            LineBoxInput(id = 2, minX = 180f, minY = 100f, maxX = 430f, maxY = 148f), // (x^2 + 3) = 3
            LineBoxInput(id = 3, minX = 80f, minY = 156f, maxX = 102f, maxY = 186f),  // x
            LineBoxInput(id = 4, minX = 108f, minY = 165f, maxX = 138f, maxY = 178f), // ->
            LineBoxInput(id = 5, minX = 142f, minY = 156f, maxX = 166f, maxY = 186f), // 0
            // Line 2: = 3 (normal line gap below)
            LineBoxInput(id = 6, minX = 120f, minY = 235f, maxX = 210f, maxY = 282f)
        )

        val groups = RedPenLineClusterer.clusterBoxesIntoLines(boxes)
        assertEquals(2, groups.size)
        assertTrue(groups[0].itemIds.containsAll(listOf(1, 2, 3, 4, 5)))
        assertEquals(listOf(6), groups[1].itemIds)
    }

    @Test
    fun clusterBoxesKeepsSimpleFractionAdditionOnTwoLines() {
        // Mirrors: 1/2 + 3/4 (short fraction bars ~0.7*medianH)
        //          (2 + 3)/4 = 5/4
        val boxes = listOf(
            // Line 1: 1/2 + 3/4
            LineBoxInput(id = 1, minX = 100f, minY = 100f, maxX = 114f, maxY = 142f), // 1
            LineBoxInput(id = 2, minX = 94f, minY = 152f, maxX = 128f, maxY = 158f),  // short fraction bar (34px < 1.1*medianH)
            LineBoxInput(id = 3, minX = 98f, minY = 166f, maxX = 124f, maxY = 208f), // 2
            LineBoxInput(id = 4, minX = 158f, minY = 138f, maxX = 164f, maxY = 172f), // + vertical
            LineBoxInput(id = 5, minX = 146f, minY = 152f, maxX = 178f, maxY = 158f), // + horizontal
            LineBoxInput(id = 6, minX = 204f, minY = 100f, maxX = 226f, maxY = 142f), // 3
            LineBoxInput(id = 7, minX = 196f, minY = 152f, maxX = 234f, maxY = 158f), // short fraction bar (38px < 1.1*medianH)
            LineBoxInput(id = 8, minX = 202f, minY = 166f, maxX = 228f, maxY = 208f), // 4
            // Line 2: (2 + 3)/4 = 5/4
            LineBoxInput(id = 9, minX = 115f, minY = 270f, maxX = 215f, maxY = 312f),  // 2 + 3
            LineBoxInput(id = 10, minX = 100f, minY = 322f, maxX = 230f, maxY = 328f), // fraction bar
            LineBoxInput(id = 11, minX = 150f, minY = 338f, maxX = 178f, maxY = 380f), // 4
            LineBoxInput(id = 12, minX = 262f, minY = 314f, maxX = 286f, maxY = 320f), // = top
            LineBoxInput(id = 13, minX = 262f, minY = 326f, maxX = 286f, maxY = 332f), // = bottom
            LineBoxInput(id = 14, minX = 320f, minY = 270f, maxX = 344f, maxY = 312f), // 5
            LineBoxInput(id = 15, minX = 312f, minY = 322f, maxX = 350f, maxY = 328f), // short fraction bar
            LineBoxInput(id = 16, minX = 318f, minY = 338f, maxX = 346f, maxY = 380f)  // 4
        )

        val groups = RedPenLineClusterer.clusterBoxesIntoLines(boxes)
        assertEquals(2, groups.size)
        assertTrue(groups[0].itemIds.containsAll((1..8).toList()))
        assertTrue(groups[1].itemIds.containsAll((9..16).toList()))
    }

    @Test
    fun clusterBoxesHandlesSlightlyTiltedWideFractionBars() {
        // Wide fraction bars drawn with ~4-5 degree hand tilt (height ~22px instead of 6px)
        val boxes = listOf(
            LineBoxInput(id = 1, minX = 80f, minY = 100f, maxX = 160f, maxY = 152f),   // lim
            LineBoxInput(id = 2, minX = 185f, minY = 100f, maxX = 365f, maxY = 148f),  // 1 - cos 2x
            LineBoxInput(id = 3, minX = 180f, minY = 152f, maxX = 370f, maxY = 172f),  // tilted bar 1 (h=20)
            LineBoxInput(id = 4, minX = 380f, minY = 148f, maxX = 406f, maxY = 153f),  // = top
            LineBoxInput(id = 5, minX = 380f, minY = 160f, maxX = 406f, maxY = 165f),  // = bottom
            LineBoxInput(id = 6, minX = 430f, minY = 100f, maxX = 720f, maxY = 148f),  // 1 - (1 - 2sin^2 x)
            LineBoxInput(id = 7, minX = 425f, minY = 150f, maxX = 725f, maxY = 172f),  // tilted bar 2 (h=22)
            LineBoxInput(id = 8, minX = 78f, minY = 176f, maxX = 172f, maxY = 220f),   // x -> 0
            LineBoxInput(id = 9, minX = 250f, minY = 178f, maxX = 305f, maxY = 222f),  // x^2
            LineBoxInput(id = 10, minX = 550f, minY = 178f, maxX = 605f, maxY = 222f), // x^2
            // Line 2
            LineBoxInput(id = 11, minX = 82f, minY = 280f, maxX = 160f, maxY = 330f),  // lim
            LineBoxInput(id = 12, minX = 185f, minY = 280f, maxX = 375f, maxY = 327f), // 2 sin^2 x
            LineBoxInput(id = 13, minX = 180f, minY = 332f, maxX = 380f, maxY = 352f), // tilted bar 3 (h=20)
            LineBoxInput(id = 14, minX = 80f, minY = 356f, maxX = 175f, maxY = 398f),  // x -> 0
            LineBoxInput(id = 15, minX = 250f, minY = 358f, maxX = 310f, maxY = 400f), // x^2
            // Line 3
            LineBoxInput(id = 16, minX = 85f, minY = 460f, maxX = 118f, maxY = 505f)   // 2
        )

        val groups = RedPenLineClusterer.clusterBoxesIntoLines(boxes)
        assertEquals(3, groups.size)
        assertTrue(groups[0].itemIds.containsAll((1..10).toList()))
        assertTrue(groups[1].itemIds.containsAll((11..15).toList()))
        assertEquals(listOf(16), groups[2].itemIds)
    }

    @Test
    fun parseResponseMapsErrorsWarningsAndDefaultActiveLine() {
        val lines = listOf(
            RedPenClusteredLine(1, 100f, 100f, 300f, 140f, emptyList()),
            RedPenClusteredLine(2, 100f, 160f, 300f, 200f, emptyList()),
            RedPenClusteredLine(3, 100f, 220f, 300f, 260f, emptyList())
        )
        val json = """
            {
              "overallVerdict": "NEEDS_FIX",
              "summary": "Ada kekeliruan tanda di baris 2.",
              "lines": [
                {
                  "lineNumber": 1,
                  "severity": "CORRECT",
                  "shortLabel": "Langkah awal benar",
                  "socraticHint": "Persamaan awal sudah tepat."
                },
                {
                  "lineNumber": 2,
                  "severity": "ERROR",
                  "shortLabel": "Salah tanda pindah ruas",
                  "socraticHint": "Jika $-2x$ dipindah ke kanan, tandanya berubah jadi apa?",
                  "deeperHint": "Tambahkan $+2x$ di kedua ruas persamaan.",
                  "conceptTag": "Aljabar Linear"
                },
                {
                  "lineNumber": 3,
                  "severity": "WARNING",
                  "shortLabel": "Terimbas dari L2",
                  "socraticHint": "Perhitungan di baris ini mengikuti hasil L2 yang belum tepat."
                }
              ]
            }
        """.trimIndent()

        val result = RedPenAiAnalyzer.parseResponse(json, lines).getOrThrow()
        assertEquals(RedPenOverallVerdict.NEEDS_FIX, result.overallVerdict)
        assertEquals(3, result.annotations.size)
        assertEquals(2, result.defaultActiveLineNumber)
        assertEquals(RedPenSeverity.ERROR, result.annotations[1].feedback.severity)
        assertEquals(RedPenSeverity.WARNING, result.annotations[2].feedback.severity)
        assertEquals("Aljabar Linear", result.annotations[1].feedback.conceptTag)
    }

    @Test
    fun parseResponseHandlesMarkdownFenceStringLineNumbersAndOutOfRange() {
        val lines = listOf(
            RedPenClusteredLine(1, 100f, 100f, 300f, 140f, emptyList()),
            RedPenClusteredLine(2, 100f, 160f, 300f, 200f, emptyList())
        )
        val raw = """
            ```json
            {
              "overallVerdict": "NEEDS_FIX",
              "summary": "Semua langkah valid.",
              "lines": [
                {"lineNumber": "L1", "readText": "3x + 2y = 10", "severity": "GIVEN", "shortLabel": "Diketahui", "socraticHint": "Persamaan awal."},
                {"lineNumber": "2", "readText": "x = 2", "severity": "INFO", "shortLabel": "Valid", "socraticHint": "Hasil tepat."},
                {"lineNumber": 99, "severity": "ERROR", "shortLabel": "Ghost", "socraticHint": "Out of bounds"},
                {"lineNumber": 0, "severity": "ERROR", "shortLabel": "Zero", "socraticHint": "Out of bounds"}
              ]
            }
            ```
        """.trimIndent()

        val result = RedPenAiAnalyzer.parseResponse(raw, lines).getOrThrow()
        assertEquals(RedPenOverallVerdict.ALL_CORRECT, result.overallVerdict)
        assertEquals(2, result.annotations.size)
        assertEquals("3x + 2y = 10", result.annotations[0].feedback.readText)
        assertEquals(RedPenSeverity.CORRECT, result.annotations[0].feedback.severity)
        assertEquals(RedPenSeverity.CORRECT, result.annotations[1].feedback.severity)
        assertNull(result.defaultActiveLineNumber)
    }

    @Test
    fun parseResponseLocalizesBlankAndFallbackLabelsToEnglish() {
        val lines = listOf(
            RedPenClusteredLine(1, 100f, 100f, 300f, 140f, emptyList()),
            RedPenClusteredLine(2, 100f, 160f, 300f, 200f, emptyList())
        )
        val raw = """
            {
              "overallVerdict": "NEEDS_FIX",
              "summary": "Check line 2.",
              "lines": [
                {"lineNumber": 1, "readText": "f(x) = x^2", "severity": "CORRECT", "shortLabel": "Langkah benar", "socraticHint": "Looks good."},
                {"lineNumber": 2, "readText": "f'(x) = x", "severity": "ERROR", "shortLabel": "", "socraticHint": "Check the power rule."}
              ]
            }
        """.trimIndent()

        val result = RedPenAiAnalyzer.parseResponse(raw, lines, AppLanguage.ENGLISH).getOrThrow()
        assertEquals("Valid step", result.annotations[0].feedback.shortLabel)
        assertEquals("Needs check", result.annotations[1].feedback.shortLabel)
    }

    @Test
    fun parseResponseSupportsAliasKeysAndSynthesizesCorrectLinesOnAllCorrect() {
        val lines = listOf(
            RedPenClusteredLine(1, 100f, 100f, 300f, 140f, emptyList()),
            RedPenClusteredLine(2, 100f, 160f, 300f, 200f, emptyList()),
            RedPenClusteredLine(3, 100f, 220f, 300f, 260f, emptyList())
        )
        val rawAlias = """
            {
              "verdict": "ALL_CORRECT",
              "summary": "All valid.",
              "steps": [
                {"line": "L1", "expression": "f(x) = x^2", "status": "CORRECT", "label": "Valid step", "hint": "Given."},
                {"line": 2, "expression": "f'(x) = 2x", "status": "CORRECT", "label": "Valid step", "hint": "Power rule applied."}
              ]
            }
        """.trimIndent()

        val result = RedPenAiAnalyzer.parseResponse(rawAlias, lines, AppLanguage.ENGLISH).getOrThrow()
        assertEquals(RedPenOverallVerdict.ALL_CORRECT, result.overallVerdict)
        // Line 3 missing from AI array is synthesized as CORRECT so all 3 lines show L# ✓ badges
        assertEquals(3, result.annotations.size)
        assertEquals("Valid step", result.annotations[2].feedback.shortLabel)
        assertEquals(RedPenSeverity.CORRECT, result.annotations[2].feedback.severity)
        assertNull(result.defaultActiveLineNumber)
    }

    @Test
    fun parseResponseResolvesMissingConstantCWarningToIncompleteAndFocusesWarningLine() {
        val lines = listOf(
            RedPenClusteredLine(1, 100f, 100f, 360f, 145f, emptyList()),
            RedPenClusteredLine(2, 100f, 170f, 360f, 215f, emptyList())
        )
        val raw = """
            {
              "overallVerdict": "ALL_CORRECT",
              "summary": "Integral computation is correct, but check completeness.",
              "lines": [
                {"lineNumber": 1, "readText": "${'$'}\\int 2x\\,dx${'$'}", "severity": "CORRECT", "shortLabel": "Valid step", "socraticHint": "Problem setup is clear."},
                {"lineNumber": 2, "readText": "${'$'}x^2${'$'}", "severity": "WARNING", "shortLabel": "Missing + C", "socraticHint": "Wait—when taking an indefinite integral, what could have been a constant before differentiating?"}
              ]
            }
        """.trimIndent()

        val result = RedPenAiAnalyzer.parseResponse(raw, lines, AppLanguage.ENGLISH).getOrThrow()
        assertEquals(RedPenOverallVerdict.INCOMPLETE, result.overallVerdict)
        assertEquals(2, result.defaultActiveLineNumber)
        assertEquals(RedPenSeverity.WARNING, result.annotations[1].feedback.severity)
    }

    @Test
    fun computeSmartRedPenCardOffsetPlacesCardNearHandwritingWithoutOverlap() {
        val vw = 1280f
        val vh = 800f
        val cardW = 340f
        val cardH = 260f
        val safeTop = 118f
        val safeSide = 16f
        val safeBottom = 28f
        val gap = 20f

        // 1. Left-side handwriting -> card placed to the RIGHT
        val leftSel = Rect(80f, 180f, 450f, 420f)
        val rightPlacement = computeSmartRedPenCardOffset(leftSel, cardW, cardH, vw, vh, safeTop, safeSide, safeBottom, gap)
        assertEquals(470f, rightPlacement.x, 0.5f)
        assertEquals(180f, rightPlacement.y, 0.5f)

        // 2. Right-side handwriting -> card placed to the LEFT
        val rightSel = Rect(800f, 200f, 1220f, 460f)
        val leftPlacement = computeSmartRedPenCardOffset(rightSel, cardW, cardH, vw, vh, safeTop, safeSide, safeBottom, gap)
        assertEquals(440f, leftPlacement.x, 0.5f)
        assertEquals(200f, leftPlacement.y, 0.5f)

        // 3. Wide handwriting across top -> card placed BELOW
        val wideTopSel = Rect(120f, 120f, 1180f, 300f)
        val belowPlacement = computeSmartRedPenCardOffset(wideTopSel, cardW, cardH, vw, vh, safeTop, safeSide, safeBottom, gap)
        assertEquals(120f, belowPlacement.x, 0.5f)
        assertEquals(320f, belowPlacement.y, 0.5f)

        // 4. Handwriting near very top edge -> clamped safely below top toolbar
        val nearTopEdgeSel = Rect(80f, 30f, 400f, 250f)
        val clampedPlacement = computeSmartRedPenCardOffset(nearTopEdgeSel, cardW, cardH, vw, vh, safeTop, safeSide, safeBottom, gap)
        assertEquals(safeTop, clampedPlacement.y, 0.5f)
    }
}
