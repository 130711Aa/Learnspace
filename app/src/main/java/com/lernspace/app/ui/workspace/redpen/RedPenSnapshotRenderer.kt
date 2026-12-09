package com.lernspace.app.ui.workspace.redpen

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.ink.brush.StockBrushes
import androidx.ink.strokes.Stroke
import com.lernspace.app.ui.workspace.NotePaneState
import com.lernspace.app.ui.workspace.components.LatexMathFormatter
import com.lernspace.app.ui.workspace.model.ImageElement
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.ui.workspace.model.TextBoxAlign
import com.lernspace.app.ui.workspace.model.TextBoxElement
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders a crisp Line-Numbered Snapshot (`L1:`, `L2:`, ...) in a left gutter alongside
 * the selected handwriting, text boxes, images, and PDF background so Vision AI can locate
 * exact error lines without guessing pixel coordinates.
 */
object RedPenSnapshotRenderer {

    private const val GUTTER_PX = 108
    private const val MAX_OUTPUT_SIDE = 1280
    private const val WORLD_PADDING = 36f

    fun renderNumberedSnapshot(
        state: NotePaneState,
        selectionBounds: Rect,
        clusteredLines: List<RedPenClusteredLine>,
        strokes: List<Stroke>,
        textBoxes: List<TextBoxElement>,
        images: List<ImageElement>
    ): Bitmap? {
        if (clusteredLines.isEmpty()) return null

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        for (line in clusteredLines) {
            minX = min(minX, line.minX)
            minY = min(minY, line.minY)
            maxX = max(maxX, line.maxX)
            maxY = max(maxY, line.maxY)
        }
        if (state.canvasType == NoteCanvasType.PDF_DOCUMENT || images.isNotEmpty()) {
            minX = min(minX, selectionBounds.left)
            minY = min(minY, selectionBounds.top)
            maxX = max(maxX, selectionBounds.right)
            maxY = max(maxY, selectionBounds.bottom)
        }
        if (!minX.isFinite() || !minY.isFinite()) {
            minX = selectionBounds.left
            minY = selectionBounds.top
            maxX = selectionBounds.right
            maxY = selectionBounds.bottom
        }

        minX -= WORLD_PADDING
        minY -= WORLD_PADDING
        maxX += WORLD_PADDING
        maxY += WORLD_PADDING

        val worldW = (maxX - minX).coerceAtLeast(80f)
        val worldH = (maxY - minY).coerceAtLeast(80f)

        val maxContentW = (MAX_OUTPUT_SIDE - GUTTER_PX).coerceAtLeast(480)
        val maxContentH = MAX_OUTPUT_SIDE
        val scale = min(maxContentW / worldW, maxContentH / worldH).coerceIn(0.25f, 2.5f)

        val contentW = (worldW * scale).roundToInt().coerceIn(200, maxContentW)
        val contentH = (worldH * scale).roundToInt().coerceIn(160, maxContentH)
        val totalW = GUTTER_PX + contentW
        val totalH = contentH

        val bmp = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val isDark = state.isDarkPaper
        val contentBgColor = if (isDark) Color.rgb(24, 24, 32) else Color.WHITE
        val labelTextColor = if (isDark) Color.rgb(226, 232, 240) else Color.rgb(30, 41, 59)
        val rowBandColor = if (isDark) Color.argb(28, 148, 163, 184) else Color.argb(14, 37, 99, 235)
        val altRowBandColor = if (isDark) Color.argb(14, 148, 163, 184) else Color.argb(6, 15, 23, 42)

        // 1. Unified background + subtle full-width row bands binding [L#] labels to exact equations
        canvas.drawColor(contentBgColor)
        val rowBandPaint = Paint()
        for ((idx, line) in clusteredLines.withIndex()) {
            val topPx = (((line.minY - minY) * scale) - 6f).coerceIn(4f, totalH - 8f)
            val botPx = (((line.maxY - minY) * scale) + 6f).coerceIn(topPx + 8f, totalH - 4f)
            rowBandPaint.color = if (idx % 2 == 0) rowBandColor else altRowBandColor
            canvas.drawRoundRect(
                RectF(6f, topPx, totalW - 6f, botPx),
                10f,
                10f,
                rowBandPaint
            )
        }

        // 2. Content area clipped cleanly to [GUTTER_PX..totalW]
        canvas.save()
        canvas.clipRect(GUTTER_PX.toFloat(), 0f, totalW.toFloat(), totalH.toFloat())
        canvas.translate(GUTTER_PX.toFloat(), 0f)

        // 2a. Optional PDF background crop if PDF page is loaded
        if (state.canvasType == NoteCanvasType.PDF_DOCUMENT || images.isEmpty()) {
            drawPdfCropIfAvailable(canvas, state, minX, minY, maxX, maxY, scale)
        }

        // 2b. Overlapping images
        drawImages(canvas, images, minX, minY, scale)

        // 2c. Ink strokes (highlighters below pen ink; includes unnumbered elimination bars)
        // AndroidX Ink CanvasStrokeRenderer draws in Canvas's active coordinate system;
        // strokeToScreenTransform is used for tessellation/LOD tolerance.
        val strokeRenderer = state.canvasStrokeRenderer
        if (strokes.isNotEmpty()) {
            val strokeToScreen = Matrix().apply {
                postTranslate(-minX, -minY)
                postScale(scale, scale)
                postTranslate(GUTTER_PX.toFloat(), 0f)
            }
            canvas.save()
            canvas.scale(scale, scale)
            canvas.translate(-minX, -minY)
            for (st in strokes) {
                if (st.brush.family == StockBrushes.highlighter()) {
                    strokeRenderer.draw(canvas, st, strokeToScreen)
                }
            }
            for (st in strokes) {
                if (st.brush.family != StockBrushes.highlighter()) {
                    strokeRenderer.draw(canvas, st, strokeToScreen)
                }
            }
            canvas.restore()
        }

        // 2d. Non-blank text boxes
        drawTextBoxes(canvas, textBoxes, minX, minY, scale, isDark)
        canvas.restore()

        // 3. Crisp [L1], [L2], ... tags aligned to each row without a vertical wall blocking OCR
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelTextColor
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fontMetrics = labelPaint.fontMetrics
        val baselineOffset = -(fontMetrics.ascent + fontMetrics.descent) * 0.5f

        var prevLabelCenterY = -100f
        for (line in clusteredLines) {
            val lineCenterWorldY = (line.minY + line.maxY) * 0.5f
            var centerY = ((lineCenterWorldY - minY) * scale).coerceIn(20f, totalH - 20f)
            if (centerY - prevLabelCenterY < 28f) {
                centerY = (prevLabelCenterY + 28f).coerceAtMost(totalH - 16f)
            }
            prevLabelCenterY = centerY
            canvas.drawText(
                "[L${line.lineNumber}]",
                GUTTER_PX * 0.5f,
                centerY + baselineOffset,
                labelPaint
            )
        }

        return bmp
    }

    private fun drawPdfCropIfAvailable(
        canvas: Canvas,
        state: NotePaneState,
        minX: Float,
        minY: Float,
        maxX: Float,
        maxY: Float,
        scale: Float
    ) {
        val pdfImageBitmap = state.pdfPageBitmap ?: return
        var tempCopy: Bitmap? = null
        try {
            val rawBmp = pdfImageBitmap.asAndroidBitmap()
            if (rawBmp.isRecycled) return
            val safeBmp = toSoftwareBitmapIfHardware(rawBmp)?.also { tempCopy = it } ?: rawBmp
            val worldW = state.pdfPageWorldWidth.coerceAtLeast(1f)
            val worldH = state.pdfPageWorldHeight.coerceAtLeast(1f)
            val pdfScaleX = safeBmp.width.toFloat() / worldW
            val pdfScaleY = safeBmp.height.toFloat() / worldH

            val interLeft = max(0f, minX)
            val interTop = max(0f, minY)
            val interRight = min(worldW, maxX)
            val interBottom = min(worldH, maxY)
            if (interRight <= interLeft || interBottom <= interTop) return

            val srcLeft = (interLeft * pdfScaleX).roundToInt().coerceIn(0, safeBmp.width - 1)
            val srcTop = (interTop * pdfScaleY).roundToInt().coerceIn(0, safeBmp.height - 1)
            val srcRight = (interRight * pdfScaleX).roundToInt().coerceIn(srcLeft + 1, safeBmp.width)
            val srcBottom = (interBottom * pdfScaleY).roundToInt().coerceIn(srcTop + 1, safeBmp.height)

            val srcRect = android.graphics.Rect(srcLeft, srcTop, srcRight, srcBottom)
            val dstRect = RectF(
                (interLeft - minX) * scale,
                (interTop - minY) * scale,
                (interRight - minX) * scale,
                (interBottom - minY) * scale
            )
            canvas.drawBitmap(safeBmp, srcRect, dstRect, null)
        } catch (_: Exception) {
        } finally {
            tempCopy?.recycle()
        }
    }

    private fun drawImages(
        canvas: Canvas,
        images: List<ImageElement>,
        minX: Float,
        minY: Float,
        scale: Float
    ) {
        for (img in images) {
            var tempCopy: Bitmap? = null
            try {
                val raw = img.bitmap.asAndroidBitmap()
                if (raw.isRecycled) continue
                val safeImg = toSoftwareBitmapIfHardware(raw)?.also { tempCopy = it } ?: raw
                val dstRect = RectF(
                    (img.x - minX) * scale,
                    (img.y - minY) * scale,
                    (img.x + img.width - minX) * scale,
                    (img.y + img.height - minY) * scale
                )
                canvas.drawBitmap(safeImg, null, dstRect, null)
            } catch (_: Exception) {
            } finally {
                tempCopy?.recycle()
            }
        }
    }

    private fun drawTextBoxes(
        canvas: Canvas,
        textBoxes: List<TextBoxElement>,
        minX: Float,
        minY: Float,
        scale: Float,
        isDarkPaper: Boolean
    ) {
        for (box in textBoxes) {
            if (box.text.isBlank()) continue
            val renderedText = LatexMathFormatter.toPlainReadableText(box.text)
            val styleFlag = when {
                box.isBold && box.isItalic -> Typeface.BOLD_ITALIC
                box.isBold -> Typeface.BOLD
                box.isItalic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            val textPaint = TextPaint().apply {
                color = box.colorArgb ?: if (isDarkPaper) Color.rgb(248, 250, 252) else Color.rgb(15, 23, 42)
                textSize = (box.fontSize * scale).coerceIn(12f, 64f)
                typeface = Typeface.create(Typeface.DEFAULT, styleFlag)
                isAntiAlias = true
            }
            val align = when (box.textAlign) {
                TextBoxAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                TextBoxAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                TextBoxAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
            }
            canvas.save()
            canvas.translate((box.x - minX) * scale, (box.y - minY) * scale)
            val layoutWidth = (box.width * scale).toInt().coerceAtLeast(60)
            try {
                val staticLayout = StaticLayout.Builder.obtain(
                    renderedText, 0, renderedText.length, textPaint, layoutWidth
                ).setAlignment(align).build()
                staticLayout.draw(canvas)
            } catch (_: Exception) {
            }
            canvas.restore()
        }
    }

    private fun toSoftwareBitmapIfHardware(bmp: Bitmap): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bmp.config == Bitmap.Config.HARDWARE) {
            bmp.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            null
        }
    }
}
