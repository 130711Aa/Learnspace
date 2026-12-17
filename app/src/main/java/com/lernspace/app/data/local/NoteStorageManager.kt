package com.lernspace.app.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.ink.brush.Brush
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.compose.createWithComposeColor
import androidx.ink.storage.StrokeInputBatchSerialization
import androidx.ink.strokes.Stroke
import com.lernspace.app.ui.workspace.model.ImageElement
import com.lernspace.app.ui.workspace.model.InteractiveModuleElement
import com.lernspace.app.ui.workspace.model.InteractiveModuleType
import com.lernspace.app.ui.workspace.model.NotePageData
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
import java.util.concurrent.ConcurrentHashMap

data class LoadedNoteContent(
    val pages: List<NotePageData>,
    val isDarkPaper: Boolean,
    val lastOpenedPageIndex: Int = 0,
    val canvasType: String? = null,
    val documentContent: String? = null,
    val paperLineSpacing: Float = 60f,
    val paperColor: String? = null,
    val paperSize: String? = null,
    val paperOrientation: String? = null,
    val sortOrder: Int = 0
)

/**
 * High-performance local storage manager for note canvas contents
 * (AndroidX Ink Strokes, TextBoxes, and Images).
 */
class NoteStorageManager(private val context: Context) {

    private val noteLocks = ConcurrentHashMap<String, Any>()
    private val lastThumbnailSavedAt = ConcurrentHashMap<String, Long>()
    private val lastThumbnailSignature = ConcurrentHashMap<String, Int>()
    private fun lockFor(noteId: String): Any = noteLocks.getOrPut(noteId) { Any() }

    private val notesDir: File
        get() = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }

    private val pagedDir: File
        get() = File(notesDir, "paged").apply { if (!exists()) mkdirs() }

    private fun pagedNoteDir(noteId: String): File = File(pagedDir, noteId)

    private fun safePageFileName(pageId: String): String =
        "page_${pageId.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.json"

    private fun writeAtomicText(target: File, content: String) {
        target.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tempFile = File(target.parentFile, "${target.name}.tmp")
        FileOutputStream(tempFile).use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
            runCatching { out.fd.sync() }
        }
        try {
            Files.move(
                tempFile.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (_: Exception) {
            if (target.exists()) target.delete()
            if (!tempFile.renameTo(target)) {
                tempFile.copyTo(target, overwrite = true)
                tempFile.delete()
            }
        }
    }

    private val imagesDir: File
        get() = File(notesDir, "images").apply { if (!exists()) mkdirs() }

    private val pdfsDir: File
        get() = File(notesDir, "pdfs").apply { if (!exists()) mkdirs() }

    companion object {
        private const val THUMB_WIDTH = 900
        private const val THUMB_HEIGHT = 1273 // Exact A4 ratio matching 1800 x 2545

        fun getThumbnailFile(context: Context, noteId: String): File {
            val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
            val thumbsDir = File(notesDir, "thumbs").apply { if (!exists()) mkdirs() }
            return File(thumbsDir, "$noteId.png")
        }

        fun getCoverStrokesFile(context: Context, noteId: String): File {
            val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
            val thumbsDir = File(notesDir, "thumbs").apply { if (!exists()) mkdirs() }
            return File(thumbsDir, "${noteId}_strokes.png")
        }

        fun getCoverFile(context: Context, noteId: String): File {
            val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
            val coversDir = File(notesDir, "covers").apply { if (!exists()) mkdirs() }
            return File(coversDir, "$noteId.jpg")
        }

        fun saveCoverImage(context: Context, noteId: String, uri: Uri): Boolean {
            return try {
                val targetFile = getCoverFile(context, noteId)
                val maxDim = 1200
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                val boundsStream = context.contentResolver.openInputStream(uri) ?: return false
                boundsStream.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val rawW = bounds.outWidth
                val rawH = bounds.outHeight
                if (rawW <= 0 || rawH <= 0) return false

                var sampleSize = 1
                val largest = maxOf(rawW, rawH)
                while (largest / sampleSize > maxDim * 2) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return false

                val scale = minOf(1f, maxDim.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1))
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * scale).toInt().coerceAtLeast(1),
                        (bitmap.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    bitmap
                }
                FileOutputStream(targetFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                if (scaled !== bitmap) scaled.recycle()
                bitmap.recycle()
                NoteThumbnailCache.invalidateNote(noteId)
                true
            } catch (e: Exception) {
                android.util.Log.e("NoteStorageManager", "Failed to save cover image: ${e.message}", e)
                false
            }
        }

        /**
         * Safely copies an external PDF Uri into the app's internal private storage directory
         * (files/notes/pdfs/<noteId>.pdf) so it stays permanently readable across app restarts.
         */
        fun copyPdfToInternal(context: Context, uri: Uri, noteId: String): String? {
            return try {
                val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
                val pdfsDir = File(notesDir, "pdfs").apply { if (!exists()) mkdirs() }
                val targetFile = File(pdfsDir, "$noteId.pdf")

                if (uri.scheme == "file" && uri.path != null) {
                    val srcFile = File(uri.path!!)
                    if (srcFile.exists() && srcFile.length() > 0L) {
                        try {
                            if (srcFile.canonicalPath == targetFile.canonicalPath) {
                                return Uri.fromFile(targetFile).toString()
                            }
                        } catch (_: Exception) {}
                    }
                }

                val tempFile = File(pdfsDir, "$noteId.tmp")
                tempFile.delete()

                val inputStream = if (uri.scheme == "file" && uri.path != null) {
                    val srcFile = File(uri.path!!)
                    if (srcFile.exists()) srcFile.inputStream() else null
                } else {
                    try {
                        context.contentResolver.openInputStream(uri)
                    } catch (_: Exception) {
                        null
                    }
                }

                if (inputStream != null) {
                    inputStream.use { input ->
                        FileOutputStream(tempFile).use { output ->
                            input.copyTo(output)
                            output.flush()
                        }
                    }
                    if (tempFile.exists() && tempFile.length() > 0L) {
                        targetFile.delete()
                        tempFile.renameTo(targetFile)
                        return Uri.fromFile(targetFile).toString()
                    } else {
                        tempFile.delete()
                    }
                }

                // Fallback: Try disk recovery if input stream was null (e.g. revoked SAF permission)
                if (recoverPdfFromDisk(context, uri.toString(), targetFile)) {
                    return Uri.fromFile(targetFile).toString()
                }

                null
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }

        private fun recoverPdfFromDisk(context: Context, uriString: String, targetFile: File): Boolean {
            return try {
                val uri = Uri.parse(uriString)
                val uriStr = uri.toString()
                val candidates = mutableListOf<File>()

                val decoded = Uri.decode(uriStr)
                if (decoded.contains("/storage/")) {
                    val path = "/storage/" + decoded.substringAfter("/storage/")
                    candidates.add(File(path))
                }
                if (decoded.contains("primary:")) {
                    val rel = decoded.substringAfter("primary:").substringBefore(":")
                    candidates.add(File("/storage/emulated/0", rel))
                    candidates.add(File(android.os.Environment.getExternalStorageDirectory(), rel))
                }
                if (decoded.contains("raw:")) {
                    val rawPath = decoded.substringAfter("raw:")
                    candidates.add(File(rawPath))
                }

                val publicDirs = listOf(
                    android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
                    android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS),
                    File("/storage/emulated/0/Download"),
                    File("/storage/emulated/0/Documents")
                )

                val fileNameCandidate = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
                if (!fileNameCandidate.isNullOrBlank() && fileNameCandidate.endsWith(".pdf", ignoreCase = true)) {
                    publicDirs.forEach { dir ->
                        if (dir.exists()) {
                            candidates.add(File(dir, fileNameCandidate))
                        }
                    }
                }

                for (candidate in candidates) {
                    if (candidate.exists() && candidate.isFile && candidate.length() > 0L) {
                        candidate.inputStream().use { input ->
                            val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
                            FileOutputStream(tempFile).use { output ->
                                input.copyTo(output)
                                output.flush()
                            }
                            if (tempFile.exists() && tempFile.length() > 0L) {
                                targetFile.delete()
                                tempFile.renameTo(targetFile)
                                return true
                            }
                        }
                    }
                }
                false
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Saves full extracted plain text of an imported document (Word/PPTX/Text) into internal storage
         * (files/notes/texts/<noteId>.txt) so AI Flashcards, Quizzes, and Chat can instantly read it.
         */
        fun saveExtractedText(context: Context, noteId: String, text: String) {
            try {
                if (text.isBlank()) return
                val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
                val textsDir = File(notesDir, "texts").apply { if (!exists()) mkdirs() }
                File(textsDir, "$noteId.txt").writeText(text.trim(), Charsets.UTF_8)
            } catch (_: Exception) {}
        }

        /**
         * Retrieves the stored extracted plain text of an imported document note.
         */
        fun getExtractedText(context: Context, noteId: String): String? {
            return try {
                val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
                val textsDir = File(notesDir, "texts").apply { if (!exists()) mkdirs() }
                val file = File(textsDir, "$noteId.txt")
                if (file.exists() && file.length() > 0L) file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() } else null
            } catch (_: Exception) {
                null
            }
        }

        /**
         * Ensures a note's PDF resides in internal storage, migrating legacy content:// URIs if readable.
         */
        fun ensurePdfInternal(context: Context, noteId: String, currentUriString: String): String? {
            val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
            val pdfsDir = File(notesDir, "pdfs").apply { if (!exists()) mkdirs() }
            val targetFile = File(pdfsDir, "$noteId.pdf")
            if (targetFile.exists() && targetFile.length() > 0L) {
                return Uri.fromFile(targetFile).toString()
            }
            return copyPdfToInternal(context, Uri.parse(currentUriString), noteId)
        }

        /**
         * Safely copies an external image Uri into the app's internal private storage directory
         * (files/notes/images/<imageId>.png) with automatic memory-safe downsampling for huge photos.
         */
        private fun computeSampleSize(rawW: Int, rawH: Int): Int {
            var sampleSize = 1
            val maxDim = maxOf(rawW, rawH)
            while (maxDim / sampleSize > 2048) {
                sampleSize *= 2
            }
            return sampleSize
        }

        private fun persistDecodedImageBitmap(context: Context, bitmap: Bitmap, imageId: String): Bitmap {
            val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
            val imagesDir = File(notesDir, "images").apply { if (!exists()) mkdirs() }
            val targetFile = File(imagesDir, "$imageId.png")

            FileOutputStream(targetFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
            return bitmap
        }

        fun copyImageToInternal(context: Context, uri: Uri, imageId: String): Bitmap? {
            return try {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                }
                val rawW = options.outWidth
                val rawH = options.outHeight
                if (rawW <= 0 || rawH <= 0) return null

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = computeSampleSize(rawW, rawH)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }

                val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: return null

                persistDecodedImageBitmap(context, bitmap, imageId)
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }

        fun saveImageBytesToInternal(context: Context, bytes: ByteArray, imageId: String): Bitmap? {
            return try {
                if (bytes.isEmpty()) return null
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                val rawW = options.outWidth
                val rawH = options.outHeight
                if (rawW <= 0 || rawH <= 0) return null

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = computeSampleSize(rawW, rawH)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }

                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
                    ?: return null

                persistDecodedImageBitmap(context, bitmap, imageId)
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }

        /**
         * Returns (uniqueNoteCount, latestModifiedTimestampMs) across both legacy single-file notes
         * and v2 per-page note directories.
         */
        fun listStoredNoteStats(notesDir: File): Pair<Int, Long> {
            if (!notesDir.exists()) return 0 to 0L
            val noteIds = HashSet<String>()
            var latestModified = 0L

            notesDir.listFiles { f -> f.isFile && f.extension == "json" }?.forEach { file ->
                noteIds.add(file.nameWithoutExtension)
                if (file.lastModified() > latestModified) {
                    latestModified = file.lastModified()
                }
            }

            val pagedRoot = File(notesDir, "paged")
            if (pagedRoot.exists() && pagedRoot.isDirectory) {
                pagedRoot.listFiles { f -> f.isDirectory }?.forEach { noteDir ->
                    val metaFile = File(noteDir, "meta.json")
                    if (metaFile.exists()) {
                        noteIds.add(noteDir.name)
                        noteDir.listFiles { f -> f.isFile && f.extension == "json" }?.forEach { f ->
                            if (f.lastModified() > latestModified) {
                                latestModified = f.lastModified()
                            }
                        }
                    }
                }
            }

            return noteIds.size to latestModified
        }
    }

    private fun serializePageToJson(page: NotePageData): JSONObject {
        val pageObj = JSONObject()
        pageObj.put("id", page.id)
        pageObj.put("pageIndex", page.pageIndex)
        pageObj.put("isBookmarked", page.isBookmarked)
        if (page.label.isNotBlank()) pageObj.put("label", page.label)

        // 1. Text Boxes
        val textBoxesArray = JSONArray()
        page.textBoxes.forEach { tb ->
            val tbObj = JSONObject().apply {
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
                if (tb.stickyColorArgb != null) put("stickyColorArgb", tb.stickyColorArgb)
                if (tb.rotationDegrees != 0f) put("rotationDegrees", tb.rotationDegrees.toDouble())
                if (tb.zIndex != 3f) put("zIndex", tb.zIndex.toDouble())
            }
            textBoxesArray.put(tbObj)
        }
        pageObj.put("textBoxes", textBoxesArray)

        // 2. Images
        val imagesArray = JSONArray()
        page.imageElements.forEach { img ->
            val imageFile = File(imagesDir, "${img.id}.png")
            if (!imageFile.exists()) {
                try {
                    FileOutputStream(imageFile).use { out ->
                        img.bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 90, out)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            val imgObj = JSONObject().apply {
                put("id", img.id)
                put("x", img.x.toDouble())
                put("y", img.y.toDouble())
                put("width", img.width.toDouble())
                put("height", img.height.toDouble())
                put("fileName", imageFile.name)
                put("isLocked", img.isLocked)
                if (img.rotationDegrees != 0f) put("rotationDegrees", img.rotationDegrees.toDouble())
                if (img.zIndex != 2f) put("zIndex", img.zIndex.toDouble())
            }
            imagesArray.put(imgObj)
        }
        pageObj.put("images", imagesArray)

        // 2b. Interactive Modules
        val modulesArray = JSONArray()
        page.interactiveModules.forEach { mod ->
            val paramsObj = JSONObject()
            mod.parameters.forEach { (k, v) -> paramsObj.put(k, v.toDouble()) }
            val modObj = JSONObject().apply {
                put("id", mod.id)
                put("x", mod.x.toDouble())
                put("y", mod.y.toDouble())
                put("width", mod.width.toDouble())
                put("height", mod.height.toDouble())
                put("moduleType", mod.moduleType.name)
                put("equation", mod.equation)
                if (mod.title.isNotBlank()) put("title", mod.title)
                if (mod.subtitle.isNotBlank()) put("subtitle", mod.subtitle)
                put("parameters", paramsObj)
                put("isLocked", mod.isLocked)
            }
            modulesArray.put(modObj)
        }
        pageObj.put("interactiveModules", modulesArray)

        // 3. AndroidX Ink Strokes (Compressed binary protobuf via androidx.ink:ink-storage)
        val strokesArray = JSONArray()
        val baos = ByteArrayOutputStream(512)
        page.strokes.forEachIndexed { idx, stroke ->
            if (stroke.inputs.size > 0) {
                val strokeObj = JSONObject()
                strokeObj.put("size", stroke.brush.size.toDouble())
                strokeObj.put("color", stroke.brush.colorIntArgb)
                strokeObj.put(
                    "brushFamily",
                    resolveBrushFamilyName(stroke.brush.family)
                )
                page.strokeAudioTimestamps[idx]?.let { ts ->
                    strokeObj.put("audioTimestampMs", ts)
                }
                baos.reset()
                StrokeInputBatchSerialization.encode(stroke.inputs, baos)
                strokeObj.put(
                    "batchB64",
                    Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                )
                strokesArray.put(strokeObj)
            }
        }
        pageObj.put("strokes", strokesArray)

        // 3b. Connector Bindings (referenced by stroke index)
        if (page.connectorBindings.isNotEmpty()) {
            val strokeIndexMap = java.util.IdentityHashMap<Stroke, Int>(page.strokes.size)
            page.strokes.forEachIndexed { sIdx, st -> strokeIndexMap[st] = sIdx }
            val bindingsArray = JSONArray()

            fun encodeAnchor(a: com.lernspace.app.ui.workspace.model.ShapeAnchorPoint?): JSONObject? {
                if (a == null) return null
                val targetStrokeIdx = a.targetStroke?.let { strokeIndexMap[it] } ?: -1
                if (targetStrokeIdx < 0 && a.targetTextBoxId == null && a.targetImageId == null) return null
                return JSONObject().apply {
                    put("targetStrokeIndex", targetStrokeIdx)
                    if (a.targetTextBoxId != null) put("targetTextBoxId", a.targetTextBoxId)
                    if (a.targetImageId != null) put("targetImageId", a.targetImageId)
                    put("anchorIndex", a.anchorIndex)
                    put("posX", a.position.x.toDouble())
                    put("posY", a.position.y.toDouble())
                    put("normX", a.normal.x.toDouble())
                    put("normY", a.normal.y.toDouble())
                }
            }

            page.connectorBindings.forEach { b ->
                val connIdx = strokeIndexMap[b.connectorStroke] ?: return@forEach
                val bObj = JSONObject().apply {
                    put("connectorStrokeIndex", connIdx)
                    put("lineType", b.lineType.name)
                    put("startEndpoint", b.startEndpoint.name)
                    put("endEndpoint", b.endEndpoint.name)
                    put("startFreeX", b.startFreePoint.x.toDouble())
                    put("startFreeY", b.startFreePoint.y.toDouble())
                    put("endFreeX", b.endFreePoint.x.toDouble())
                    put("endFreeY", b.endFreePoint.y.toDouble())
                    encodeAnchor(b.startAnchor)?.let { put("startAnchor", it) }
                    encodeAnchor(b.endAnchor)?.let { put("endAnchor", it) }
                }
                bindingsArray.put(bObj)
            }
            if (bindingsArray.length() > 0) {
                pageObj.put("connectorBindings", bindingsArray)
            }
        }

        return pageObj
    }

    /**
     * Saves pages of a note into v2 per-page atomic JSON files under notes/paged/<noteId>/,
     * writing only dirty pages when dirtyPageIndices is supplied.
     */
    fun saveNotePages(
        noteId: String,
        pages: List<NotePageData>,
        isDarkPaper: Boolean = false,
        lastOpenedPageIndex: Int = 0,
        canvasType: String? = null,
        documentContent: String? = null,
        paperLineSpacing: Float = 60f,
        paperColor: String? = null,
        sortOrder: Int = 0,
        dirtyPageIndices: Set<Int>? = null,
        generateThumbnail: Boolean = true,
        paperSize: String? = null,
        paperOrientation: String? = null
    ) {
        synchronized(lockFor(noteId)) {
            try {
                val noteDir = pagedNoteDir(noteId).apply { if (!exists()) mkdirs() }
                val metaFile = File(noteDir, "meta.json")
                val writeAll = dirtyPageIndices == null || !metaFile.exists()

                val validPageFiles = HashSet<String>(pages.size)
                val pageOrderArray = JSONArray()

                pages.forEachIndexed { idx, page ->
                    pageOrderArray.put(page.id)
                    val fileName = safePageFileName(page.id)
                    validPageFiles.add(fileName)
                    val pageFile = File(noteDir, fileName)
                    if (writeAll || idx in dirtyPageIndices!! || !pageFile.exists()) {
                        writeAtomicText(pageFile, serializePageToJson(page).toString())
                    }
                }

                val metaObj = JSONObject().apply {
                    put("formatVersion", 2)
                    put("noteId", noteId)
                    put("updatedAt", System.currentTimeMillis())
                    put("isDarkPaper", isDarkPaper)
                    put("lastOpenedPageIndex", lastOpenedPageIndex)
                    put("paperLineSpacing", paperLineSpacing.toDouble())
                    put("sortOrder", sortOrder)
                    if (paperColor != null) put("paperColor", paperColor)
                    if (paperSize != null) put("paperSize", paperSize)
                    if (paperOrientation != null) put("paperOrientation", paperOrientation)
                    if (canvasType != null) put("canvasType", canvasType)
                    if (documentContent != null) put("documentContent", documentContent)
                    put("pageOrder", pageOrderArray)
                }
                writeAtomicText(metaFile, metaObj.toString())

                noteDir.listFiles()?.forEach { file ->
                    val name = file.name
                    if ((name.startsWith("page_") && name.endsWith(".json") && name !in validPageFiles) ||
                        name.endsWith(".tmp")
                    ) {
                        file.delete()
                    }
                }

                // Safe migration cleanup: remove legacy single-file JSON only after v2 writes succeed
                val legacyFile = File(notesDir, "$noteId.json")
                if (legacyFile.exists()) {
                    legacyFile.delete()
                }

                // Generate lightweight Page-1 / Cover thumbnail only when requested and content changed or files are missing
                if (generateThumbnail) {
                    pages.firstOrNull()?.let { firstPage ->
                        val thumbFile = getThumbnailFile(context, noteId)
                        val strokesFile = getCoverStrokesFile(context, noteId)
                        val now = System.currentTimeMillis()
                        val lastSaved = lastThumbnailSavedAt[noteId] ?: 0L
                        val sig = computeThumbnailSignature(firstPage, isDarkPaper)
                        val prevSig = lastThumbnailSignature[noteId]
                        val missingFiles = !thumbFile.exists() || (!strokesFile.exists() && (firstPage.strokes.isNotEmpty() || firstPage.textBoxes.isNotEmpty()))
                        if (missingFiles || (sig != prevSig && now - lastSaved >= 3_000L)) {
                            savePageThumbnail(noteId, firstPage, isDarkPaper)
                            lastThumbnailSavedAt[noteId] = now
                            lastThumbnailSignature[noteId] = sig
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Loads both pages and metadata (e.g. isDarkPaper) in a single pass.
     * Prefers v2 per-page storage and seamlessly falls back to legacy single-file JSON.
     */
    fun loadNoteWithMeta(noteId: String): LoadedNoteContent? {
        synchronized(lockFor(noteId)) {
            val noteDir = pagedNoteDir(noteId)
            val metaFile = File(noteDir, "meta.json")
            if (metaFile.exists()) {
                return try {
                    val metaObj = JSONObject(metaFile.readText())
                    val isDark = metaObj.optBoolean("isDarkPaper", false)
                    val lastOpened = metaObj.optInt("lastOpenedPageIndex", 0)
                    val canvasType = if (metaObj.has("canvasType")) metaObj.optString("canvasType") else null
                    val docContent = if (metaObj.has("documentContent")) metaObj.optString("documentContent") else null
                    val lineSpacing = metaObj.optDouble("paperLineSpacing", 60.0).toFloat().coerceIn(32f, 120f)
                    val paperColor = if (metaObj.has("paperColor")) metaObj.optString("paperColor") else null
                    val paperSize = if (metaObj.has("paperSize")) metaObj.optString("paperSize") else null
                    val paperOrientation = if (metaObj.has("paperOrientation")) metaObj.optString("paperOrientation") else null
                    val sortOrder = metaObj.optInt("sortOrder", 0)

                    val pageOrderArray = metaObj.optJSONArray("pageOrder")
                    val loadedPages = mutableListOf<NotePageData>()
                    if (pageOrderArray != null) {
                        for (i in 0 until pageOrderArray.length()) {
                            val pageId = pageOrderArray.optString(i).ifBlank { java.util.UUID.randomUUID().toString() }
                            val pageFile = File(noteDir, safePageFileName(pageId))
                            if (pageFile.exists()) {
                                val parsed = runCatching {
                                    parseSinglePage(JSONObject(pageFile.readText()), i)
                                }.getOrNull()
                                if (parsed != null) {
                                    parsed.pageIndex = i
                                    loadedPages.add(parsed)
                                } else {
                                    loadedPages.add(NotePageData(id = pageId, pageIndex = i))
                                }
                            } else {
                                loadedPages.add(NotePageData(id = pageId, pageIndex = i))
                            }
                        }
                    }
                    val finalPages = if (loadedPages.isEmpty()) listOf(NotePageData(pageIndex = 0)) else loadedPages
                    LoadedNoteContent(
                        pages = finalPages,
                        isDarkPaper = isDark,
                        lastOpenedPageIndex = lastOpened,
                        canvasType = canvasType,
                        documentContent = docContent,
                        paperLineSpacing = lineSpacing,
                        paperColor = paperColor,
                        paperSize = paperSize,
                        paperOrientation = paperOrientation,
                        sortOrder = sortOrder
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                    null
                }
            }

            val noteFile = File(notesDir, "$noteId.json")
            if (!noteFile.exists()) return null
            return try {
                val jsonText = noteFile.readText()
                val rootObj = JSONObject(jsonText)
                val isDark = rootObj.optBoolean("isDarkPaper", false)
                val lastOpened = rootObj.optInt("lastOpenedPageIndex", 0)
                val canvasType = if (rootObj.has("canvasType")) rootObj.optString("canvasType") else null
                val docContent = if (rootObj.has("documentContent")) rootObj.optString("documentContent") else null
                val lineSpacing = rootObj.optDouble("paperLineSpacing", 60.0).toFloat().coerceIn(32f, 120f)
                val paperColor = if (rootObj.has("paperColor")) rootObj.optString("paperColor") else null
                val paperSize = if (rootObj.has("paperSize")) rootObj.optString("paperSize") else null
                val paperOrientation = if (rootObj.has("paperOrientation")) rootObj.optString("paperOrientation") else null
                val sortOrder = rootObj.optInt("sortOrder", 0)
                val pages = parsePagesFromRoot(rootObj) ?: listOf(NotePageData(pageIndex = 0))
                LoadedNoteContent(
                    pages = pages,
                    isDarkPaper = isDark,
                    lastOpenedPageIndex = lastOpened,
                    canvasType = canvasType,
                    documentContent = docContent,
                    paperLineSpacing = lineSpacing,
                    paperColor = paperColor,
                    paperSize = paperSize,
                    paperOrientation = paperOrientation,
                    sortOrder = sortOrder
                )
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    /**
     * Combines v2 per-page storage (or reads legacy JSON) into a single combined JSONObject
     * for single-note `.learnspace` package export.
     */
    @OptIn(androidx.ink.brush.ExperimentalInkCustomBrushApi::class)
    private fun resolveBrushFamilyName(family: androidx.ink.brush.BrushFamily): String {
        return when {
            family == StockBrushes.highlighter() ||
                family.coats == StockBrushes.highlighter().coats -> "highlighter"
            family == StockBrushes.marker() ||
                family.coats == StockBrushes.marker().coats -> "marker"
            else -> "pen"
        }
    }

    fun exportCombinedNoteJson(noteId: String): JSONObject? {
        synchronized(lockFor(noteId)) {
            val noteDir = pagedNoteDir(noteId)
            val metaFile = File(noteDir, "meta.json")
            if (metaFile.exists()) {
                return try {
                    val metaObj = JSONObject(metaFile.readText())
                    val pageOrderArray = metaObj.optJSONArray("pageOrder")
                    val pagesArray = JSONArray()
                    if (pageOrderArray != null) {
                        for (i in 0 until pageOrderArray.length()) {
                            val pageId = pageOrderArray.optString(i)
                            if (pageId.isBlank()) continue
                            val pageFile = File(noteDir, safePageFileName(pageId))
                            if (pageFile.exists()) {
                                runCatching {
                                    pagesArray.put(JSONObject(pageFile.readText()))
                                }
                            }
                        }
                    }
                    metaObj.remove("pageOrder")
                    metaObj.put("pages", pagesArray)
                    metaObj
                } catch (e: Exception) {
                    e.printStackTrace()
                    null
                }
            }
            val legacyFile = File(notesDir, "$noteId.json")
            if (!legacyFile.exists()) return null
            return runCatching { JSONObject(legacyFile.readText()) }.getOrNull()
        }
    }

    /**
     * Loads and reconstructs all pages, strokes, text boxes, and images from disk.
     */
    fun loadNotePages(noteId: String): List<NotePageData>? {
        return loadNoteWithMeta(noteId)?.pages
    }

    private fun parsePagesFromRoot(rootObj: JSONObject): List<NotePageData>? {
        return try {
            val pagesArray = rootObj.optJSONArray("pages") ?: return null
            val resultPages = mutableListOf<NotePageData>()
            for (i in 0 until pagesArray.length()) {
                resultPages.add(parseSinglePage(pagesArray.getJSONObject(i), i))
            }
            if (resultPages.isEmpty()) listOf(NotePageData(pageIndex = 0)) else resultPages
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseSinglePage(pageObj: JSONObject, fallbackIndex: Int): NotePageData {
        val pageId = pageObj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() }
        val pageIndex = pageObj.optInt("pageIndex", fallbackIndex)
        val isBookmarked = pageObj.optBoolean("isBookmarked", false)
        val label = pageObj.optString("label", "")
        val pageData = NotePageData(id = pageId, pageIndex = pageIndex, isBookmarked = isBookmarked, label = label)

                // 1. Text Boxes
                val textBoxesArray = pageObj.optJSONArray("textBoxes")
                if (textBoxesArray != null) {
                    for (j in 0 until textBoxesArray.length()) {
                        val tbObj = textBoxesArray.getJSONObject(j)
                        pageData.textBoxes.add(
                            TextBoxElement(
                                id = tbObj.optString("id"),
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
                                stickyColorArgb = if (tbObj.has("stickyColorArgb")) tbObj.optInt("stickyColorArgb") else null,
                                rotationDegrees = tbObj.optDouble("rotationDegrees", 0.0).toFloat(),
                                zIndex = tbObj.optDouble("zIndex", 3.0).toFloat()
                            )
                        )
                    }
                }

                // 2. Images
                val imagesArray = pageObj.optJSONArray("images")
                if (imagesArray != null) {
                    for (j in 0 until imagesArray.length()) {
                        val imgObj = imagesArray.getJSONObject(j)
                        val fileName = imgObj.optString("fileName")
                        val imageFile = File(imagesDir, fileName)
                        if (imageFile.exists()) {
                            val bitmap = BitmapFactory.decodeFile(imageFile.absolutePath)
                            if (bitmap != null) {
                                pageData.imageElements.add(
                                    ImageElement(
                                        id = imgObj.optString("id"),
                                        x = imgObj.optDouble("x").toFloat(),
                                        y = imgObj.optDouble("y").toFloat(),
                                        bitmap = bitmap.asImageBitmap(),
                                        width = imgObj.optDouble("width", 500.0).toFloat(),
                                        height = imgObj.optDouble("height", 350.0).toFloat(),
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

                // 2b. Interactive Modules
                val modulesArray = pageObj.optJSONArray("interactiveModules")
                if (modulesArray != null) {
                    for (j in 0 until modulesArray.length()) {
                        val modObj = modulesArray.getJSONObject(j)
                        val paramsMap = mutableMapOf<String, Float>()
                        val paramsObj = modObj.optJSONObject("parameters")
                        if (paramsObj != null) {
                            val keys = paramsObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                paramsMap[k] = paramsObj.optDouble(k, 0.0).toFloat()
                            }
                        }
                        pageData.interactiveModules.add(
                            InteractiveModuleElement(
                                id = modObj.optString("id"),
                                x = modObj.optDouble("x").toFloat(),
                                y = modObj.optDouble("y").toFloat(),
                                width = modObj.optDouble("width", 640.0).toFloat(),
                                height = modObj.optDouble("height", 560.0).toFloat(),
                                moduleType = runCatching {
                                    InteractiveModuleType.valueOf(modObj.optString("moduleType", "GRAPH_SLIDER"))
                                }.getOrDefault(InteractiveModuleType.GRAPH_SLIDER),
                                equation = modObj.optString("equation", "y = mx + c"),
                                title = modObj.optString("title", ""),
                                subtitle = modObj.optString("subtitle", ""),
                                parameters = paramsMap,
                                isSelected = false,
                                isLocked = modObj.optBoolean("isLocked", false)
                            )
                        )
                    }
                }

                // 3. AndroidX Ink Strokes (Binary ink-storage with seamless legacy JSON fallback)
                val strokesArray = pageObj.optJSONArray("strokes")
                if (strokesArray != null) {
                    for (j in 0 until strokesArray.length()) {
                        val strokeObj = strokesArray.getJSONObject(j)
                        val size = strokeObj.optDouble("size", 4.0).toFloat()
                        val colorInt = strokeObj.optInt("color", 0xFF191C1E.toInt())
                        val finalColor = if (colorInt != 0) colorInt else 0xFF191C1E.toInt()
                        val familyName = strokeObj.optString("brushFamily", "pen")
                        val family = when (familyName) {
                            "highlighter" -> StockBrushes.highlighter()
                            "marker" -> StockBrushes.marker()
                            else -> com.lernspace.app.ui.components.FountainPenBrushFamily
                        }
                        val brush = Brush.createWithColorIntArgb(
                            family = family,
                            colorIntArgb = finalColor,
                            size = size,
                            epsilon = 0.1f
                        )

                        val audioTimestampMs = if (strokeObj.has("audioTimestampMs")) strokeObj.optLong("audioTimestampMs", -1L) else -1L
                        val batchB64 = strokeObj.optString("batchB64", "")
                        if (batchB64.isNotEmpty()) {
                            try {
                                val bytes = Base64.decode(batchB64, Base64.NO_WRAP)
                                val batch = StrokeInputBatchSerialization.decode(ByteArrayInputStream(bytes))
                                if (batch.size > 0) {
                                    pageData.strokes.add(Stroke(brush, batch))
                                    if (audioTimestampMs >= 0L) {
                                        pageData.strokeAudioTimestamps[pageData.strokes.lastIndex] = audioTimestampMs
                                    }
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        } else {
                            val pointsArray = strokeObj.optJSONArray("points")
                            if (pointsArray != null && pointsArray.length() >= 2) {
                                val points = mutableListOf<Offset>()
                                for (k in 0 until pointsArray.length()) {
                                    val ptObj = pointsArray.getJSONObject(k)
                                    points.add(
                                        Offset(
                                            ptObj.optDouble("x").toFloat(),
                                            ptObj.optDouble("y").toFloat()
                                        )
                                    )
                                }
                                try {
                                    val stroke = ShapeRecognizer.createStrokeFromPoints(points, brush)
                                    pageData.strokes.add(stroke)
                                    if (audioTimestampMs >= 0L) {
                                        pageData.strokeAudioTimestamps[pageData.strokes.lastIndex] = audioTimestampMs
                                    }
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                        }
                    }
                }

                // 3b. Connector Bindings
                val bindingsArray = pageObj.optJSONArray("connectorBindings")
                if (bindingsArray != null) {
                    fun decodeAnchor(obj: JSONObject?): com.lernspace.app.ui.workspace.model.ShapeAnchorPoint? {
                        if (obj == null) return null
                        val sIdx = obj.optInt("targetStrokeIndex", -1)
                        val targetStroke = if (sIdx in pageData.strokes.indices) pageData.strokes[sIdx] else null
                        val tbId = obj.optString("targetTextBoxId", "").takeIf { it.isNotBlank() }
                        val imgId = obj.optString("targetImageId", "").takeIf { it.isNotBlank() }
                        if (targetStroke == null && tbId == null && imgId == null) return null
                        return com.lernspace.app.ui.workspace.model.ShapeAnchorPoint(
                            position = Offset(obj.optDouble("posX", 0.0).toFloat(), obj.optDouble("posY", 0.0).toFloat()),
                            normal = Offset(obj.optDouble("normX", 0.0).toFloat(), obj.optDouble("normY", 0.0).toFloat()),
                            targetStroke = targetStroke,
                            targetTextBoxId = tbId,
                            targetImageId = imgId,
                            anchorIndex = obj.optInt("anchorIndex", 0)
                        )
                    }
                    for (j in 0 until bindingsArray.length()) {
                        val bObj = bindingsArray.optJSONObject(j) ?: continue
                        val connIdx = bObj.optInt("connectorStrokeIndex", -1)
                        val connStroke = if (connIdx in pageData.strokes.indices) pageData.strokes[connIdx] else null
                        if (connStroke == null) continue
                        val lineType = runCatching {
                            com.lernspace.app.ui.workspace.model.ConnectorLineType.valueOf(bObj.optString("lineType", "CURVED"))
                        }.getOrDefault(com.lernspace.app.ui.workspace.model.ConnectorLineType.CURVED)
                        val startEp = runCatching {
                            com.lernspace.app.ui.workspace.model.ConnectorEndpoint.valueOf(bObj.optString("startEndpoint", "NONE"))
                        }.getOrDefault(com.lernspace.app.ui.workspace.model.ConnectorEndpoint.NONE)
                        val endEp = runCatching {
                            com.lernspace.app.ui.workspace.model.ConnectorEndpoint.valueOf(bObj.optString("endEndpoint", "ARROW"))
                        }.getOrDefault(com.lernspace.app.ui.workspace.model.ConnectorEndpoint.ARROW)
                        pageData.connectorBindings.add(
                            com.lernspace.app.ui.workspace.model.ConnectorBinding(
                                connectorStroke = connStroke,
                                lineType = lineType,
                                startEndpoint = startEp,
                                endEndpoint = endEp,
                                startAnchor = decodeAnchor(bObj.optJSONObject("startAnchor")),
                                endAnchor = decodeAnchor(bObj.optJSONObject("endAnchor")),
                                startFreePoint = Offset(bObj.optDouble("startFreeX", 0.0).toFloat(), bObj.optDouble("startFreeY", 0.0).toFloat()),
                                endFreePoint = Offset(bObj.optDouble("endFreeX", 0.0).toFloat(), bObj.optDouble("endFreeY", 0.0).toFloat())
                            )
                        )
                    }
                }

                return pageData
    }

    /**
     * Reads whether a note uses dark paper.
     */
    fun isDarkPaper(noteId: String): Boolean {
        val metaFile = File(pagedNoteDir(noteId), "meta.json")
        if (metaFile.exists()) {
            return runCatching {
                JSONObject(metaFile.readText()).optBoolean("isDarkPaper", false)
            }.getOrDefault(false)
        }
        val noteFile = File(notesDir, "$noteId.json")
        if (!noteFile.exists()) return false
        return try {
            val jsonText = noteFile.readText()
            val rootObj = JSONObject(jsonText)
            rootObj.optBoolean("isDarkPaper", false)
        } catch (e: Exception) {
            false
        }
    }

    private fun computeThumbnailSignature(pageData: NotePageData, isDarkPaper: Boolean): Int {
        var hash = if (isDarkPaper) 1 else 0
        hash = 31 * hash + pageData.strokes.size
        hash = 31 * hash + pageData.textBoxes.size
        val firstStroke = pageData.strokes.firstOrNull()
        val lastStroke = pageData.strokes.lastOrNull()
        if (firstStroke != null) {
            hash = 31 * hash + firstStroke.inputs.size
            hash = 31 * hash + firstStroke.brush.colorIntArgb
        }
        if (lastStroke != null) {
            hash = 31 * hash + lastStroke.inputs.size
            hash = 31 * hash + lastStroke.brush.colorIntArgb
        }
        return hash
    }

    private fun deletePageReferencedImages(pageObj: JSONObject?) {
        val imagesArray = pageObj?.optJSONArray("images") ?: return
        for (j in 0 until imagesArray.length()) {
            val fileName = imagesArray.optJSONObject(j)?.optString("fileName").orEmpty()
            if (fileName.isNotBlank()) {
                File(imagesDir, fileName).takeIf { it.exists() }?.delete()
            }
        }
    }

    /**
     * Deletes note storage file, internal PDF copy, extracted text, thumbnails, and referenced images.
     */
    fun deleteNoteStorage(noteId: String) {
        synchronized(lockFor(noteId)) {
            val noteDir = pagedNoteDir(noteId)
            if (noteDir.exists()) {
                noteDir.listFiles { f -> f.isFile && f.name.startsWith("page_") && f.name.endsWith(".json") }
                    ?.forEach { pageFile ->
                        runCatching { deletePageReferencedImages(JSONObject(pageFile.readText())) }
                    }
                noteDir.deleteRecursively()
            }
            val noteFile = File(notesDir, "$noteId.json")
            if (noteFile.exists()) {
                runCatching {
                    val rootObj = JSONObject(noteFile.readText())
                    val pagesArray = rootObj.optJSONArray("pages")
                    if (pagesArray != null) {
                        for (i in 0 until pagesArray.length()) {
                            deletePageReferencedImages(pagesArray.optJSONObject(i))
                        }
                    }
                }
                noteFile.delete()
            }
            val textFile = File(File(notesDir, "texts"), "$noteId.txt")
            if (textFile.exists()) {
                textFile.delete()
            }
            val pdfFile = File(pdfsDir, "$noteId.pdf")
            if (pdfFile.exists()) {
                pdfFile.delete()
            }
            val thumbFile = getThumbnailFile(context, noteId)
            if (thumbFile.exists()) {
                thumbFile.delete()
            }
            val strokesFile = getCoverStrokesFile(context, noteId)
            if (strokesFile.exists()) {
                strokesFile.delete()
            }
            val coverFile = getCoverFile(context, noteId)
            if (coverFile.exists()) {
                coverFile.delete()
            }
            lastThumbnailSavedAt.remove(noteId)
            lastThumbnailSignature.remove(noteId)
            NoteThumbnailCache.invalidateNote(noteId)
        }
    }

    fun ensureHiResThumbnail(noteId: String): Boolean {
        val strokesFile = getCoverStrokesFile(context, noteId)
        val thumbFile = getThumbnailFile(context, noteId)
        val targetFile = when {
            strokesFile.exists() -> strokesFile
            thumbFile.exists() -> thumbFile
            else -> return false
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(targetFile.absolutePath, bounds)
        if (bounds.outWidth >= THUMB_WIDTH) return false

        val loaded = loadNoteWithMeta(noteId) ?: return false
        val firstPage = loaded.pages.firstOrNull() ?: return false
        if (firstPage.strokes.isEmpty() && firstPage.textBoxes.isEmpty()) return false
        savePageThumbnail(noteId, firstPage, loaded.isDarkPaper)
        return true
    }

    private fun savePageThumbnail(noteId: String, pageData: NotePageData, isDarkPaper: Boolean) {
        val strokesFile = getCoverStrokesFile(context, noteId)
        if (pageData.strokes.isEmpty() && pageData.textBoxes.isEmpty()) {
            if (strokesFile.exists()) strokesFile.delete()
            return
        }
        try {
            val w = THUMB_WIDTH
            val h = THUMB_HEIGHT
            val strokesBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val strokesCanvas = android.graphics.Canvas(strokesBmp)

            val scale = w.toFloat() / com.lernspace.app.ui.workspace.model.CanvasConstants.PAGE_WIDTH
            val strokePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeJoin = android.graphics.Paint.Join.ROUND
            }
            val dotPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG).apply {
                style = android.graphics.Paint.Style.FILL
            }
            val reusableInput = androidx.ink.strokes.StrokeInput()
            val path = android.graphics.Path()
            for (stroke in pageData.strokes) {
                val count = stroke.inputs.size
                if (count <= 0) continue
                val isHigh = stroke.brush.family == StockBrushes.highlighter()
                val baseColor = stroke.brush.colorIntArgb
                val resolvedColor = if (isDarkPaper && !isHigh && (baseColor == 0xFF000000.toInt() || baseColor == 0xFF0F172A.toInt() || baseColor == 0xFF191C1E.toInt())) {
                    0xFFF8FAFC.toInt()
                } else {
                    baseColor
                }
                val alpha = if (isHigh) 95 else 255
                val strokeW = (stroke.brush.size * scale).coerceIn(2.2f, if (isHigh) 40f else 18f)

                if (count == 1) {
                    stroke.inputs.populate(0, reusableInput)
                    dotPaint.color = resolvedColor
                    dotPaint.alpha = alpha
                    strokesCanvas.drawCircle(reusableInput.x * scale, reusableInput.y * scale, strokeW * 0.5f, dotPaint)
                    continue
                }

                strokePaint.color = resolvedColor
                strokePaint.alpha = alpha
                strokePaint.strokeWidth = strokeW
                path.reset()
                stroke.inputs.populate(0, reusableInput)
                var prevX = reusableInput.x * scale
                var prevY = reusableInput.y * scale
                path.moveTo(prevX, prevY)
                var idx = 1
                while (idx < count) {
                    stroke.inputs.populate(idx, reusableInput)
                    val curX = reusableInput.x * scale
                    val curY = reusableInput.y * scale
                    val midX = (prevX + curX) * 0.5f
                    val midY = (prevY + curY) * 0.5f
                    path.quadTo(prevX, prevY, midX, midY)
                    prevX = curX
                    prevY = curY
                    idx++
                }
                path.lineTo(prevX, prevY)
                strokesCanvas.drawPath(path, strokePaint)
            }

            // 1. Save transparent strokes overlay (for Cover Page 0 thumbnail)
            FileOutputStream(strokesFile).use { out ->
                strokesBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            // 2. Save opaque page thumbnail (for non-cover notes)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bmp)
            canvas.drawColor(if (isDarkPaper) 0xFF131822.toInt() else 0xFFFCFCFD.toInt())
            canvas.drawBitmap(strokesBmp, 0f, 0f, null)
            strokesBmp.recycle()

            val thumbFile = getThumbnailFile(context, noteId)
            FileOutputStream(thumbFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bmp.recycle()
            NoteThumbnailCache.invalidateNote(noteId)
        } catch (_: Exception) {}
    }

    /**
     * Wipes all note JSON and asset files on disk.
     */
    fun clearAllFiles() {
        try {
            notesDir.listFiles()?.forEach { it.delete() }
            File(notesDir, "paged").deleteRecursively()
            imagesDir.listFiles()?.forEach { it.delete() }
            pdfsDir.listFiles()?.forEach { it.delete() }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

