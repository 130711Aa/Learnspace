package com.lernspace.app.ui.workspace.mathnotes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.ink.brush.Brush
import androidx.ink.brush.compose.createWithComposeColor
import androidx.ink.strokes.Stroke
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.workspace.shape.ShapeRecognizer

/**
 * Pure-JVM smooth single-stroke vector glyph templates (0..1 normalized space)
 * sampled with quadratic Bezier curves so rendered digits look like natural handwriting.
 */
object VectorMathGlyphPaths {

    private data class GlyphDef(
        val advance: Float,
        val strokes: List<List<Pair<Float, Float>>>
    )

    private fun line(x0: Float, y0: Float, x1: Float, y1: Float, steps: Int = 5): List<Pair<Float, Float>> {
        val pts = ArrayList<Pair<Float, Float>>(steps + 1)
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            pts.add((x0 + (x1 - x0) * t) to (y0 + (y1 - y0) * t))
        }
        return pts
    }

    private fun quad(
        x0: Float, y0: Float,
        cx: Float, cy: Float,
        x1: Float, y1: Float,
        steps: Int = 10
    ): List<Pair<Float, Float>> {
        val pts = ArrayList<Pair<Float, Float>>(steps + 1)
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val omt = 1f - t
            val x = omt * omt * x0 + 2f * omt * t * cx + t * t * x1
            val y = omt * omt * y0 + 2f * omt * t * cy + t * t * y1
            pts.add(x to y)
        }
        return pts
    }

    private fun join(vararg segments: List<Pair<Float, Float>>): List<Pair<Float, Float>> {
        val out = mutableListOf<Pair<Float, Float>>()
        for (seg in segments) {
            if (seg.isEmpty()) continue
            if (out.isEmpty()) {
                out.addAll(seg)
            } else {
                out.addAll(seg.drop(1))
            }
        }
        return out
    }

    private val glyphs: Map<Char, GlyphDef> = mapOf(
        '0' to GlyphDef(
            advance = 0.64f,
            strokes = listOf(
                join(
                    quad(0.32f, 0.04f, 0.02f, 0.08f, 0.05f, 0.50f, 10),
                    quad(0.05f, 0.50f, 0.08f, 0.94f, 0.32f, 0.96f, 10),
                    quad(0.32f, 0.96f, 0.58f, 0.94f, 0.56f, 0.50f, 10),
                    quad(0.56f, 0.50f, 0.54f, 0.08f, 0.30f, 0.04f, 10)
                )
            )
        ),
        '1' to GlyphDef(
            advance = 0.44f,
            strokes = listOf(
                join(
                    line(0.10f, 0.22f, 0.26f, 0.05f, 4),
                    line(0.26f, 0.05f, 0.24f, 0.95f, 8)
                )
            )
        ),
        '2' to GlyphDef(
            advance = 0.60f,
            strokes = listOf(
                join(
                    quad(0.08f, 0.22f, 0.18f, 0.02f, 0.38f, 0.05f, 8),
                    quad(0.38f, 0.05f, 0.56f, 0.10f, 0.46f, 0.36f, 8),
                    quad(0.46f, 0.36f, 0.30f, 0.64f, 0.06f, 0.94f, 10),
                    line(0.06f, 0.94f, 0.54f, 0.93f, 6)
                )
            )
        ),
        '3' to GlyphDef(
            advance = 0.60f,
            strokes = listOf(
                join(
                    quad(0.10f, 0.14f, 0.28f, 0.01f, 0.46f, 0.10f, 8),
                    quad(0.46f, 0.10f, 0.56f, 0.26f, 0.24f, 0.46f, 8),
                    quad(0.24f, 0.46f, 0.58f, 0.56f, 0.50f, 0.80f, 9),
                    quad(0.50f, 0.80f, 0.36f, 1.00f, 0.08f, 0.88f, 8)
                )
            )
        ),
        '4' to GlyphDef(
            advance = 0.62f,
            strokes = listOf(
                join(
                    line(0.38f, 0.06f, 0.06f, 0.64f, 7),
                    line(0.06f, 0.64f, 0.54f, 0.62f, 6)
                ),
                line(0.42f, 0.36f, 0.40f, 0.96f, 7)
            )
        ),
        '5' to GlyphDef(
            advance = 0.60f,
            strokes = listOf(
                join(
                    line(0.14f, 0.07f, 0.12f, 0.45f, 6),
                    quad(0.12f, 0.45f, 0.48f, 0.38f, 0.52f, 0.66f, 9),
                    quad(0.52f, 0.66f, 0.50f, 0.98f, 0.10f, 0.90f, 9)
                ),
                line(0.14f, 0.07f, 0.52f, 0.06f, 5)
            )
        ),
        '6' to GlyphDef(
            advance = 0.60f,
            strokes = listOf(
                join(
                    quad(0.44f, 0.06f, 0.14f, 0.16f, 0.08f, 0.62f, 10),
                    quad(0.08f, 0.62f, 0.08f, 0.96f, 0.32f, 0.95f, 8),
                    quad(0.32f, 0.95f, 0.54f, 0.92f, 0.50f, 0.64f, 8),
                    quad(0.50f, 0.64f, 0.42f, 0.44f, 0.12f, 0.58f, 8)
                )
            )
        ),
        '7' to GlyphDef(
            advance = 0.58f,
            strokes = listOf(
                join(
                    line(0.08f, 0.08f, 0.50f, 0.07f, 6),
                    quad(0.50f, 0.07f, 0.34f, 0.48f, 0.20f, 0.95f, 10)
                )
            )
        ),
        '8' to GlyphDef(
            advance = 0.60f,
            strokes = listOf(
                join(
                    quad(0.30f, 0.46f, 0.08f, 0.34f, 0.12f, 0.16f, 8),
                    quad(0.12f, 0.16f, 0.28f, 0.02f, 0.46f, 0.14f, 8),
                    quad(0.46f, 0.14f, 0.54f, 0.32f, 0.30f, 0.48f, 8),
                    quad(0.30f, 0.48f, 0.04f, 0.64f, 0.08f, 0.84f, 8),
                    quad(0.08f, 0.84f, 0.28f, 1.00f, 0.48f, 0.84f, 8),
                    quad(0.48f, 0.84f, 0.56f, 0.64f, 0.28f, 0.46f, 8)
                )
            )
        ),
        '9' to GlyphDef(
            advance = 0.60f,
            strokes = listOf(
                join(
                    quad(0.50f, 0.28f, 0.42f, 0.02f, 0.22f, 0.06f, 8),
                    quad(0.22f, 0.06f, 0.04f, 0.16f, 0.10f, 0.40f, 8),
                    quad(0.10f, 0.40f, 0.22f, 0.56f, 0.48f, 0.36f, 8),
                    quad(0.48f, 0.36f, 0.48f, 0.68f, 0.34f, 0.96f, 10)
                )
            )
        ),
        '-' to GlyphDef(
            advance = 0.46f,
            strokes = listOf(line(0.06f, 0.52f, 0.40f, 0.51f, 5))
        ),
        '+' to GlyphDef(
            advance = 0.54f,
            strokes = listOf(
                line(0.06f, 0.52f, 0.46f, 0.51f, 5),
                line(0.26f, 0.28f, 0.25f, 0.75f, 5)
            )
        ),
        '.' to GlyphDef(
            advance = 0.24f,
            strokes = listOf(
                quad(0.09f, 0.84f, 0.14f, 0.88f, 0.10f, 0.93f, 6)
            )
        ),
        '/' to GlyphDef(
            advance = 0.46f,
            strokes = listOf(line(0.38f, 0.08f, 0.08f, 0.94f, 8))
        ),
        '(' to GlyphDef(
            advance = 0.36f,
            strokes = listOf(
                quad(0.28f, 0.05f, 0.04f, 0.50f, 0.28f, 0.95f, 12)
            )
        ),
        ')' to GlyphDef(
            advance = 0.36f,
            strokes = listOf(
                quad(0.08f, 0.05f, 0.32f, 0.50f, 0.08f, 0.95f, 12)
            )
        ),
        'e' to GlyphDef(
            advance = 0.54f,
            strokes = listOf(
                join(
                    line(0.10f, 0.58f, 0.46f, 0.54f, 5),
                    quad(0.46f, 0.54f, 0.46f, 0.28f, 0.26f, 0.30f, 7),
                    quad(0.26f, 0.30f, 0.04f, 0.38f, 0.08f, 0.72f, 8),
                    quad(0.08f, 0.72f, 0.20f, 0.96f, 0.46f, 0.86f, 7)
                )
            )
        ),
        'E' to GlyphDef(
            advance = 0.56f,
            strokes = listOf(
                join(
                    line(0.46f, 0.08f, 0.10f, 0.10f, 5),
                    line(0.10f, 0.10f, 0.08f, 0.92f, 8),
                    line(0.08f, 0.92f, 0.48f, 0.90f, 5)
                ),
                line(0.09f, 0.50f, 0.40f, 0.49f, 5)
            )
        ),
        ' ' to GlyphDef(advance = 0.32f, strokes = emptyList())
    )

    fun buildWorldPolylines(
        text: String,
        startX: Float,
        centerY: Float,
        targetHeight: Float,
        slantShear: Float = -0.07f
    ): List<List<Pair<Float, Float>>> {
        if (text.isBlank()) return emptyList()
        val height = targetHeight.coerceIn(28f, 110f)
        val topY = centerY - height * 0.5f
        val charSpacing = height * 0.09f

        val result = mutableListOf<List<Pair<Float, Float>>>()
        var cursorX = startX

        for (ch in text) {
            val def = glyphs[ch] ?: continue
            for (normStroke in def.strokes) {
                if (normStroke.size < 2) continue
                val pts = normStroke.map { (nx, ny) ->
                    val slantedX = nx + (0.5f - ny) * slantShear
                    val wx = cursorX + slantedX * height
                    val wy = topY + ny * height
                    wx to wy
                }
                result.add(pts)
            }
            cursorX += def.advance * height + charSpacing
        }
        return result
    }
}

/**
 * Renders an auto-solved answer string into real [Stroke] objects so it blends naturally into the canvas.
 */
object VectorMathGlyphRenderer {

    fun renderAnswerStrokes(
        text: String,
        anchorX: Float,
        anchorCenterY: Float,
        targetHeight: Float,
        referenceBrush: Brush,
        isDarkPaper: Boolean
    ): List<Stroke> {
        val polylines = VectorMathGlyphPaths.buildWorldPolylines(
            text = text,
            startX = anchorX,
            centerY = anchorCenterY,
            targetHeight = targetHeight
        )
        if (polylines.isEmpty()) return emptyList()

        val answerColor = if (isDarkPaper) Color(0xFF60A5FA) else AccentBlue
        val answerBrush = Brush.createWithComposeColor(
            family = referenceBrush.family,
            color = answerColor,
            size = referenceBrush.size.coerceIn(3f, 9f),
            epsilon = referenceBrush.epsilon
        )

        return polylines.mapNotNull { pts ->
            if (pts.size < 2) return@mapNotNull null
            ShapeRecognizer.createStrokeFromPoints(
                points = pts.map { (x, y) -> Offset(x, y) },
                brush = answerBrush
            )
        }
    }
}
