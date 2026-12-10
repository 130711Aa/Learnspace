package com.lernspace.app.ui.workspace.elements

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.ink.brush.Brush
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.compose.createWithComposeColor
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.storage.StrokeInputBatchSerialization
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import com.lernspace.app.ui.components.FountainPenBrushFamily
import com.lernspace.app.ui.workspace.lasso.LassoHelper
import com.lernspace.app.ui.workspace.lasso.LassoSelectionState
import com.lernspace.app.ui.workspace.model.ImageElement
import com.lernspace.app.ui.workspace.model.TextBoxAlign
import com.lernspace.app.ui.workspace.model.TextBoxElement
import com.lernspace.app.ui.workspace.shape.ShapeRecognizer
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Local storage & instantiation engine for reusable Canvas Elements / Stamps.
 * Persists custom stamps under files/elements/<id>.json + thumbs/ + images/.
 */
object ElementStampManager {

    private fun elementsDir(context: Context): File =
        File(context.filesDir, "elements").apply { if (!exists()) mkdirs() }

    private fun thumbsDir(context: Context): File =
        File(elementsDir(context), "thumbs").apply { if (!exists()) mkdirs() }

    private fun imagesDir(context: Context): File =
        File(elementsDir(context), "images").apply { if (!exists()) mkdirs() }

    fun saveSelectionAsElement(
        context: Context,
        name: String,
        category: String,
        selection: LassoSelectionState,
        renderer: CanvasStrokeRenderer?,
        isDarkPaper: Boolean = false
    ): SavedElementStamp? {
        val strokes = selection.selectedStrokes.toList()
        val textBoxes = selection.selectedTextBoxes.toList()
        val images = selection.selectedImages.toList()
        if (strokes.isEmpty() && textBoxes.isEmpty() && images.isEmpty()) return null

        val bounds: Rect = LassoHelper.computeCombinedBounds(
            strokes = strokes,
            textBoxes = textBoxes,
            images = images,
            padding = 4f
        ) ?: selection.bounds

        val originX = bounds.left
        val originY = bounds.top
        val normW = bounds.width.coerceAtLeast(32f)
        val normH = bounds.height.coerceAtLeast(32f)

        val elementId = UUID.randomUUID().toString()
        val normalizedStrokes = strokes.map { ShapeRecognizer.translateStroke(it, -originX, -originY) }
        val normalizedTextBoxes = textBoxes.map {
            it.copy(
                id = UUID.randomUUID().toString(),
                x = it.x - originX,
                y = it.y - originY,
                isSelected = false
            )
        }
        val normalizedImages = images.map {
            it.copy(
                id = UUID.randomUUID().toString(),
                x = it.x - originX,
                y = it.y - originY,
                isSelected = false
            )
        }

        val elemDir = elementsDir(context)
        val thumbFile = File(thumbsDir(context), "$elementId.png")
        val imgDir = imagesDir(context)

        // Render preview thumbnail
        renderThumbnail(
            targetFile = thumbFile,
            width = normW,
            height = normH,
            strokes = normalizedStrokes,
            textBoxes = normalizedTextBoxes,
            images = normalizedImages,
            renderer = renderer,
            isDarkPaper = isDarkPaper
        )

        // Serialize JSON
        val root = JSONObject().apply {
            put("id", elementId)
            put("name", name.trim().ifBlank { "Element" })
            put("category", category)
            put("createdAt", System.currentTimeMillis())
            put("width", normW.toDouble())
            put("height", normH.toDouble())
        }

        val tbArr = JSONArray()
        normalizedTextBoxes.forEach { tb ->
            tbArr.put(JSONObject().apply {
                put("id", tb.id)
                put("x", tb.x.toDouble())
                put("y", tb.y.toDouble())
                put("width", tb.width.toDouble())
                put("height", tb.height.toDouble())
                put("text", tb.text)
                put("fontSize", tb.fontSize.toDouble())
                if (tb.colorArgb != null) put("colorArgb", tb.colorArgb)
                put("isBold", tb.isBold)
                put("isItalic", tb.isItalic)
                put("textAlign", tb.textAlign.name)
                put("hasBackground", tb.hasBackground)
            })
        }
        root.put("textBoxes", tbArr)

        val imgArr = JSONArray()
        normalizedImages.forEachIndexed { idx, img ->
            val fileName = "${elementId}_$idx.png"
            val imgFile = File(imgDir, fileName)
            try {
                val rawBmp = img.bitmap.asAndroidBitmap()
                val safeBmp = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
                    rawBmp.config == Bitmap.Config.HARDWARE
                ) {
                    rawBmp.copy(Bitmap.Config.ARGB_8888, false)
                } else {
                    rawBmp
                }
                FileOutputStream(imgFile).use { out ->
                    safeBmp.compress(Bitmap.CompressFormat.PNG, 90, out)
                }
                if (safeBmp !== rawBmp) safeBmp.recycle()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            imgArr.put(JSONObject().apply {
                put("id", img.id)
                put("x", img.x.toDouble())
                put("y", img.y.toDouble())
                put("width", img.width.toDouble())
                put("height", img.height.toDouble())
                put("fileName", fileName)
                put("isLocked", img.isLocked)
            })
        }
        root.put("images", imgArr)

        val strokesArr = JSONArray()
        val baos = ByteArrayOutputStream(512)
        normalizedStrokes.forEach { stroke ->
            if (stroke.inputs.size > 0) {
                val strokeObj = JSONObject()
                strokeObj.put("size", stroke.brush.size.toDouble())
                strokeObj.put("color", stroke.brush.colorIntArgb)
                strokeObj.put(
                    "brushFamily",
                    when (stroke.brush.family) {
                        StockBrushes.highlighter() -> "highlighter"
                        StockBrushes.marker() -> "marker"
                        else -> "pen"
                    }
                )
                baos.reset()
                StrokeInputBatchSerialization.encode(stroke.inputs, baos)
                strokeObj.put("batchB64", Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP))
                strokesArr.put(strokeObj)
            }
        }
        root.put("strokes", strokesArr)

        val jsonFile = File(elemDir, "$elementId.json")
        val tmpFile = File(elemDir, "$elementId.json.tmp")
        tmpFile.writeText(root.toString())
        try {
            Files.move(tmpFile.toPath(), jsonFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) {
            if (jsonFile.exists()) jsonFile.delete()
            if (!tmpFile.renameTo(jsonFile)) {
                tmpFile.copyTo(jsonFile, overwrite = true)
                tmpFile.delete()
            }
        }

        return SavedElementStamp(
            id = elementId,
            name = root.getString("name"),
            category = category,
            createdAt = root.getLong("createdAt"),
            width = normW,
            height = normH,
            strokes = normalizedStrokes,
            textBoxes = normalizedTextBoxes,
            images = normalizedImages,
            thumbnailPath = thumbFile.takeIf { it.exists() }?.absolutePath,
            isBuiltIn = false
        )
    }

    fun loadAllElements(context: Context): List<SavedElementStamp> {
        val customList = mutableListOf<SavedElementStamp>()
        val elemDir = elementsDir(context)
        val imgDir = imagesDir(context)
        val tDir = thumbsDir(context)

        val jsonFiles = elemDir.listFiles { f -> f.isFile && f.name.endsWith(".json") } ?: emptyArray()
        for (file in jsonFiles) {
            try {
                val root = JSONObject(file.readText())
                val id = root.optString("id", file.nameWithoutExtension)
                val name = root.optString("name", "Element")
                val category = root.optString("category", ElementCategory.CUSTOM.name)
                val createdAt = root.optLong("createdAt", file.lastModified())
                val width = root.optDouble("width", 200.0).toFloat().coerceAtLeast(32f)
                val height = root.optDouble("height", 200.0).toFloat().coerceAtLeast(32f)

                val textBoxes = mutableListOf<TextBoxElement>()
                val tbArr = root.optJSONArray("textBoxes")
                if (tbArr != null) {
                    for (i in 0 until tbArr.length()) {
                        val tbObj = tbArr.getJSONObject(i)
                        textBoxes.add(
                            TextBoxElement(
                                id = tbObj.optString("id", UUID.randomUUID().toString()),
                                x = tbObj.optDouble("x").toFloat(),
                                y = tbObj.optDouble("y").toFloat(),
                                width = tbObj.optDouble("width", 260.0).toFloat(),
                                height = tbObj.optDouble("height", 110.0).toFloat(),
                                text = tbObj.optString("text", ""),
                                isSelected = false,
                                fontSize = tbObj.optDouble("fontSize", 28.0).toFloat().coerceIn(12f, 96f),
                                colorArgb = if (tbObj.has("colorArgb")) tbObj.optInt("colorArgb") else null,
                                isBold = tbObj.optBoolean("isBold", false),
                                isItalic = tbObj.optBoolean("isItalic", false),
                                textAlign = runCatching {
                                    TextBoxAlign.valueOf(tbObj.optString("textAlign", "LEFT"))
                                }.getOrDefault(TextBoxAlign.LEFT),
                                hasBackground = tbObj.optBoolean("hasBackground", false),
                                rotationDegrees = tbObj.optDouble("rotationDegrees", 0.0).toFloat(),
                                zIndex = tbObj.optDouble("zIndex", 3.0).toFloat()
                            )
                        )
                    }
                }

                val images = mutableListOf<ImageElement>()
                val imgArr = root.optJSONArray("images")
                if (imgArr != null) {
                    for (i in 0 until imgArr.length()) {
                        val imgObj = imgArr.getJSONObject(i)
                        val fileName = imgObj.optString("fileName")
                        val imgFile = File(imgDir, fileName)
                        if (imgFile.exists()) {
                            val bmp = BitmapFactory.decodeFile(imgFile.absolutePath)
                            if (bmp != null) {
                                images.add(
                                    ImageElement(
                                        id = imgObj.optString("id", UUID.randomUUID().toString()),
                                        x = imgObj.optDouble("x").toFloat(),
                                        y = imgObj.optDouble("y").toFloat(),
                                        bitmap = bmp.asImageBitmap(),
                                        width = imgObj.optDouble("width", 260.0).toFloat(),
                                        height = imgObj.optDouble("height", 200.0).toFloat(),
                                        isSelected = false,
                                        isLocked = imgObj.optBoolean("isLocked", false),
                                        rotationDegrees = imgObj.optDouble("rotationDegrees", 0.0).toFloat(),
                                        zIndex = imgObj.optDouble("zIndex", 2.0).toFloat()
                                    )
                                )
                            }
                        }
                    }
                }

                val strokes = mutableListOf<Stroke>()
                val strokesArr = root.optJSONArray("strokes")
                if (strokesArr != null) {
                    for (i in 0 until strokesArr.length()) {
                        val sObj = strokesArr.getJSONObject(i)
                        val size = sObj.optDouble("size", 4.0).toFloat()
                        val colorInt = sObj.optInt("color", 0xFF191C1E.toInt())
                        val finalColor = if (colorInt != 0) colorInt else 0xFF191C1E.toInt()
                        val family = when (sObj.optString("brushFamily", "pen")) {
                            "highlighter" -> StockBrushes.highlighter()
                            "marker" -> StockBrushes.marker()
                            else -> FountainPenBrushFamily
                        }
                        val brush = Brush.createWithColorIntArgb(
                            family = family,
                            colorIntArgb = finalColor,
                            size = size,
                            epsilon = 0.1f
                        )
                        val batchB64 = sObj.optString("batchB64", "")
                        if (batchB64.isNotEmpty()) {
                            try {
                                val bytes = Base64.decode(batchB64, Base64.NO_WRAP)
                                val batch = StrokeInputBatchSerialization.decode(ByteArrayInputStream(bytes))
                                if (batch.size > 0) {
                                    strokes.add(Stroke(brush, batch))
                                }
                            } catch (_: Exception) {}
                        }
                    }
                }

                val thumbFile = File(tDir, "$id.png")
                customList.add(
                    SavedElementStamp(
                        id = id,
                        name = name,
                        category = category,
                        createdAt = createdAt,
                        width = width,
                        height = height,
                        strokes = strokes,
                        textBoxes = textBoxes,
                        images = images,
                        thumbnailPath = thumbFile.takeIf { it.exists() }?.absolutePath,
                        isBuiltIn = false
                    )
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        customList.sortByDescending { it.createdAt }
        return customList + buildBuiltInStamps()
    }

    fun deleteElement(context: Context, id: String): Boolean {
        val elemFile = File(elementsDir(context), "$id.json")
        val thumbFile = File(thumbsDir(context), "$id.png")
        val imgDir = imagesDir(context)
        imgDir.listFiles { f -> f.name.startsWith("${id}_") }?.forEach { it.delete() }
        thumbFile.delete()
        return if (elemFile.exists()) elemFile.delete() else false
    }

    fun instantiateOnCanvas(
        stamp: SavedElementStamp,
        centerWorldX: Float,
        centerWorldY: Float
    ): Triple<List<Stroke>, List<TextBoxElement>, List<ImageElement>> {
        val offsetX = (centerWorldX - stamp.width / 2f).coerceAtLeast(24f)
        val offsetY = (centerWorldY - stamp.height / 2f).coerceAtLeast(24f)

        val newStrokes = stamp.strokes.map { ShapeRecognizer.translateStroke(it, offsetX, offsetY) }
        val newTextBoxes = stamp.textBoxes.map {
            it.copy(
                id = UUID.randomUUID().toString(),
                x = it.x + offsetX,
                y = it.y + offsetY,
                isSelected = false
            )
        }
        val newImages = stamp.images.map {
            it.copy(
                id = UUID.randomUUID().toString(),
                x = it.x + offsetX,
                y = it.y + offsetY,
                isSelected = false
            )
        }
        return Triple(newStrokes, newTextBoxes, newImages)
    }

    private fun renderThumbnail(
        targetFile: File,
        width: Float,
        height: Float,
        strokes: List<Stroke>,
        textBoxes: List<TextBoxElement>,
        images: List<ImageElement>,
        renderer: CanvasStrokeRenderer?,
        isDarkPaper: Boolean
    ) {
        try {
            val outW = 320
            val outH = 240
            val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(if (isDarkPaper) android.graphics.Color.rgb(24, 24, 27) else android.graphics.Color.WHITE)

            val pad = 16f
            val availW = outW - pad * 2f
            val availH = outH - pad * 2f
            val scale = minOf(availW / width.coerceAtLeast(1f), availH / height.coerceAtLeast(1f))
            val drawW = width * scale
            val drawH = height * scale
            val dx = (outW - drawW) / 2f
            val dy = (outH - drawH) / 2f

            val matrix = Matrix().apply {
                postScale(scale, scale)
                postTranslate(dx, dy)
            }

            // Images
            for (img in images) {
                try {
                    val raw = img.bitmap.asAndroidBitmap()
                    val safeImg = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
                        raw.config == Bitmap.Config.HARDWARE
                    ) {
                        raw.copy(Bitmap.Config.ARGB_8888, false)
                    } else {
                        raw
                    }
                    val dst = RectF(
                        dx + img.x * scale,
                        dy + img.y * scale,
                        dx + (img.x + img.width) * scale,
                        dy + (img.y + img.height) * scale
                    )
                    canvas.drawBitmap(safeImg, null, dst, null)
                    if (safeImg !== raw) safeImg.recycle()
                } catch (_: Exception) {}
            }

            // Strokes
            if (renderer != null) {
                for (st in strokes) {
                    if (st.brush.family == StockBrushes.highlighter()) {
                        renderer.draw(canvas, st, matrix)
                    }
                }
                for (st in strokes) {
                    if (st.brush.family != StockBrushes.highlighter()) {
                        renderer.draw(canvas, st, matrix)
                    }
                }
            } else {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val temp = StrokeInput()
                for (st in strokes) {
                    val count = st.inputs.size
                    if (count < 2) continue
                    paint.color = st.brush.colorIntArgb
                    paint.strokeWidth = (st.brush.size * scale).coerceIn(1.5f, 12f)
                    val path = android.graphics.Path()
                    st.inputs.populate(0, temp)
                    path.moveTo(dx + temp.x * scale, dy + temp.y * scale)
                    for (i in 1 until count) {
                        st.inputs.populate(i, temp)
                        path.lineTo(dx + temp.x * scale, dy + temp.y * scale)
                    }
                    canvas.drawPath(path, paint)
                }
            }

            // TextBoxes
            for (tb in textBoxes) {
                if (tb.text.isBlank()) continue
                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = tb.colorArgb ?: if (isDarkPaper) android.graphics.Color.WHITE else android.graphics.Color.rgb(15, 23, 42)
                    textSize = (tb.fontSize * scale).coerceIn(8f, 36f)
                }
                val boxW = (tb.width * scale).roundToInt().coerceAtLeast(16)
                val layout = StaticLayout.Builder.obtain(tb.text, 0, tb.text.length, tp, boxW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .build()
                canvas.save()
                canvas.translate(dx + tb.x * scale, dy + tb.y * scale)
                layout.draw(canvas)
                canvas.restore()
            }

            FileOutputStream(targetFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
            bmp.recycle()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun buildBuiltInStamps(): List<SavedElementStamp> {
        val inkBrush = Brush.createWithComposeColor(
            family = FountainPenBrushFamily,
            color = Color(0xFF111827),
            size = 4.2f,
            epsilon = 0.1f
        )
        val thinBrush = Brush.createWithComposeColor(
            family = FountainPenBrushFamily,
            color = Color(0xFF4B5563),
            size = 3.0f,
            epsilon = 0.1f
        )

        // 1. Sumbu Kartesius 2D (360 x 360)
        val cartesianStrokes = mutableListOf<Stroke>().apply {
            // Horizontal X-axis
            add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(20f, 180f), Offset(340f, 180f)), inkBrush))
            // Arrowheads X
            add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(326f, 170f), Offset(340f, 180f), Offset(326f, 190f)), inkBrush))
            add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(34f, 170f), Offset(20f, 180f), Offset(34f, 190f)), inkBrush))
            // Vertical Y-axis
            add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(180f, 340f), Offset(180f, 20f)), inkBrush))
            // Arrowheads Y
            add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(170f, 34f), Offset(180f, 20f), Offset(190f, 34f)), inkBrush))
            add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(170f, 326f), Offset(180f, 340f), Offset(190f, 326f)), inkBrush))
            // Ticks
            for (step in listOf(60f, 120f, 240f, 300f)) {
                add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(step, 173f), Offset(step, 187f)), thinBrush))
                add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(173f, step), Offset(187f, step)), thinBrush))
            }
        }

        // 2. Grafik Kuadran I (320 x 280)
        val quad1Strokes = mutableListOf<Stroke>().apply {
            add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(40f, 240f), Offset(40f, 24f)), inkBrush))
            add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(30f, 38f), Offset(40f, 24f), Offset(50f, 38f)), inkBrush))
            add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(40f, 240f), Offset(300f, 240f)), inkBrush))
            add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(286f, 230f), Offset(300f, 240f), Offset(286f, 250f)), inkBrush))
            for (x in listOf(100f, 160f, 220f, 260f)) {
                add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(x, 233f), Offset(x, 247f)), thinBrush))
            }
            for (y in listOf(70f, 125f, 180f)) {
                add(ShapeRecognizer.createStrokeFromPoints(listOf(Offset(33f, y), Offset(47f, y)), thinBrush))
            }
        }

        // 3. Diagram Venn (360 x 220)
        fun circlePoints(cx: Float, cy: Float, r: Float, segments: Int = 44): List<Offset> =
            (0..segments).map { i ->
                val a = (i.toFloat() / segments) * (2f * PI.toFloat())
                Offset(cx + r * cos(a), cy + r * sin(a))
            }
        val vennStrokes = listOf(
            ShapeRecognizer.createStrokeFromPoints(circlePoints(130f, 110f, 86f), inkBrush),
            ShapeRecognizer.createStrokeFromPoints(circlePoints(230f, 110f, 86f), inkBrush)
        )

        // 4. Kotak Rumus (360 x 160)
        val formulaBoxStrokes = listOf(
            ShapeRecognizer.createStrokeFromPoints(
                listOf(
                    Offset(16f, 16f),
                    Offset(344f, 16f),
                    Offset(344f, 144f),
                    Offset(16f, 144f),
                    Offset(16f, 16f)
                ),
                inkBrush
            ),
            ShapeRecognizer.createStrokeFromPoints(
                listOf(Offset(28f, 48f), Offset(332f, 48f)),
                thinBrush
            )
        )

        return listOf(
            SavedElementStamp(
                id = "builtin_cartesian_2d",
                name = "Sumbu Kartesius",
                category = ElementCategory.MATH.name,
                createdAt = 0L,
                width = 360f,
                height = 360f,
                strokes = cartesianStrokes,
                textBoxes = emptyList(),
                images = emptyList(),
                isBuiltIn = true
            ),
            SavedElementStamp(
                id = "builtin_quadrant_1",
                name = "Grafik Kuadran I",
                category = ElementCategory.MATH.name,
                createdAt = 0L,
                width = 320f,
                height = 280f,
                strokes = quad1Strokes,
                textBoxes = emptyList(),
                images = emptyList(),
                isBuiltIn = true
            ),
            SavedElementStamp(
                id = "builtin_venn",
                name = "Diagram Venn",
                category = ElementCategory.DIAGRAM.name,
                createdAt = 0L,
                width = 360f,
                height = 220f,
                strokes = vennStrokes,
                textBoxes = emptyList(),
                images = emptyList(),
                isBuiltIn = true
            ),
            SavedElementStamp(
                id = "builtin_formula_box",
                name = "Kotak Rumus",
                category = ElementCategory.DIAGRAM.name,
                createdAt = 0L,
                width = 360f,
                height = 160f,
                strokes = formulaBoxStrokes,
                textBoxes = emptyList(),
                images = emptyList(),
                isBuiltIn = true
            )
        )
    }
}
