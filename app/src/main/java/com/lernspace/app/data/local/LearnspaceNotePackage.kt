package com.lernspace.app.data.local

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.ui.workspace.model.NotePageData
import com.lernspace.app.ui.workspace.model.NoteUiModel
import com.lernspace.app.ui.workspace.model.PaperColor
import com.lernspace.app.ui.workspace.model.PaperStyle
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Exports and imports portable `.learnspace` note packages (ZIP archives containing
 * note metadata, vector canvas JSON, embedded images, PDF backing file, and custom cover).
 */
object LearnspaceNotePackage {

    const val MIME_LEARNSPACE = "application/x-learnspace"
    private const val FORMAT_VERSION = 1

    fun isLearnspacePackage(displayName: String?, mimeType: String?): Boolean {
        val name = displayName?.lowercase(Locale.ROOT).orEmpty()
        val mime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        return name.endsWith(".learnspace") ||
            mime == MIME_LEARNSPACE ||
            mime == "application/vnd.learnspace.note"
    }

    fun getDisplayName(context: Context, uri: Uri): String {
        if (uri.scheme == "content") {
            try {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = c.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
            } catch (_: Exception) {}
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "note.learnspace"
    }

    fun exportNoteToPackage(context: Context, note: NoteUiModel): File? {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
            val sanitizedTitle = note.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "Learnspace_Note" }
            val outputFile = File(exportDir, "$sanitizedTitle.learnspace")

            val notesDir = File(context.filesDir, "notes")
            val combinedCanvasJson = NoteStorageManager(context).exportCombinedNoteJson(note.id)
            val imagesDir = File(notesDir, "images")
            val pdfFile = File(notesDir, "pdfs/${note.id}.pdf")
            val coverFile = NoteStorageManager.getCoverFile(context, note.id)

            val metaJson = JSONObject().apply {
                put("formatVersion", FORMAT_VERSION)
                put("title", note.title)
                put("subject", note.subject)
                put("snippet", note.snippet)
                put("canvasType", note.canvasType.name)
                put("paperStyle", note.paperStyle.name)
                put("paperColor", note.paperColor.name)
                put("paperLineSpacing", note.paperLineSpacing.toDouble())
                put("coverStyle", note.coverStyle)
                put("coverColorArgb", note.coverColorArgb)
                put("isDarkPaper", note.isDarkPaper)
                put("documentContent", note.documentContent ?: "")
                put("hasPdf", pdfFile.exists())
                put("hasCover", coverFile.exists())
            }

            // Collect referenced image IDs from pages + combined canvas JSON
            val imageIds = LinkedHashSet<String>()
            note.pages.forEach { page ->
                page.imageElements.forEach { img -> imageIds.add(img.id) }
            }
            if (combinedCanvasJson != null) {
                runCatching {
                    val pagesArr = combinedCanvasJson.optJSONArray("pages")
                    if (pagesArr != null) {
                        for (i in 0 until pagesArr.length()) {
                            val imgs = pagesArr.optJSONObject(i)?.optJSONArray("images") ?: continue
                            for (j in 0 until imgs.length()) {
                                val id = imgs.optJSONObject(j)?.optString("id").orEmpty()
                                if (id.isNotBlank()) imageIds.add(id)
                            }
                        }
                    }
                }
            }

            ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
                // 1. Metadata
                zos.putNextEntry(ZipEntry("note.json"))
                zos.write(metaJson.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                // 2. Canvas JSON
                if (combinedCanvasJson != null) {
                    zos.putNextEntry(ZipEntry("canvas.json"))
                    zos.write(combinedCanvasJson.toString().toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }

                // 3. Embedded Images
                imageIds.forEach { imgId ->
                    val imgFile = File(imagesDir, "$imgId.png")
                    if (imgFile.exists()) {
                        zos.putNextEntry(ZipEntry("images/$imgId.png"))
                        imgFile.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }

                // 4. Backing PDF (if PDF note)
                if (pdfFile.exists()) {
                    zos.putNextEntry(ZipEntry("document.pdf"))
                    pdfFile.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }

                // 5. Custom Cover Image (if any)
                if (coverFile.exists()) {
                    zos.putNextEntry(ZipEntry("cover.jpg"))
                    coverFile.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            outputFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun importNoteFromPackage(context: Context, uri: Uri): Result<NoteUiModel> = runCatching {
        val newNoteId = UUID.randomUUID().toString()
        val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
        val imagesDir = File(notesDir, "images").apply { if (!exists()) mkdirs() }
        val pdfsDir = File(notesDir, "pdfs").apply { if (!exists()) mkdirs() }

        var metaJson: JSONObject? = null
        var canvasJsonText: String? = null
        var hasPdfFile = false
        val imageRemap = HashMap<String, String>()

        context.contentResolver.openInputStream(uri)?.use { rawIn ->
            ZipInputStream(rawIn).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (!entry.isDirectory && !name.contains("..")) {
                        when {
                            name == "note.json" -> {
                                val bytes = readAllBytes(zis)
                                metaJson = JSONObject(bytes.toString(Charsets.UTF_8))
                            }
                            name == "canvas.json" -> {
                                val bytes = readAllBytes(zis)
                                canvasJsonText = bytes.toString(Charsets.UTF_8)
                            }
                            name.startsWith("images/") && name.endsWith(".png") -> {
                                val oldId = name.removePrefix("images/").removeSuffix(".png")
                                if (oldId.isNotBlank() && !oldId.contains('/')) {
                                    val newImgId = "${newNoteId}_$oldId"
                                    imageRemap[oldId] = newImgId
                                    val outFile = File(imagesDir, "$newImgId.png")
                                    FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                }
                            }
                            name == "document.pdf" -> {
                                val pdfOut = File(pdfsDir, "$newNoteId.pdf")
                                FileOutputStream(pdfOut).use { fos -> zis.copyTo(fos) }
                                hasPdfFile = true
                            }
                            name == "cover.jpg" -> {
                                val coverOut = NoteStorageManager.getCoverFile(context, newNoteId)
                                FileOutputStream(coverOut).use { fos -> zis.copyTo(fos) }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } ?: error("Tidak dapat membaca file .learnspace")

        val meta = metaJson ?: error("File .learnspace tidak valid (note.json tidak ditemukan)")

        // Remap image IDs inside canvas.json so they point to the newly extracted image files
        if (canvasJsonText != null) {
            val finalCanvasText = if (imageRemap.isEmpty()) {
                canvasJsonText!!
            } else {
                val root = JSONObject(canvasJsonText!!)
                val pagesArr = root.optJSONArray("pages")
                if (pagesArr != null) {
                    for (i in 0 until pagesArr.length()) {
                        val imgs = pagesArr.optJSONObject(i)?.optJSONArray("images") ?: continue
                        for (j in 0 until imgs.length()) {
                            val imgObj = imgs.optJSONObject(j) ?: continue
                            val oldId = imgObj.optString("id")
                            val mapped = imageRemap[oldId]
                            if (mapped != null) imgObj.put("id", mapped)
                        }
                    }
                }
                root.toString()
            }
            File(notesDir, "$newNoteId.json").writeText(finalCanvasText, Charsets.UTF_8)
        }

        val storage = NoteStorageManager(context)
        val loaded = storage.loadNoteWithMeta(newNoteId)

        val canvasType = runCatching {
            NoteCanvasType.valueOf(meta.optString("canvasType", NoteCanvasType.PAGED_NOTE.name))
        }.getOrDefault(NoteCanvasType.PAGED_NOTE)

        val paperStyle = runCatching {
            PaperStyle.valueOf(meta.optString("paperStyle", PaperStyle.RULED.name))
        }.getOrDefault(PaperStyle.RULED)

        val paperColor = runCatching {
            PaperColor.valueOf(meta.optString("paperColor", PaperColor.SOFT_WHITE.name))
        }.getOrDefault(PaperColor.SOFT_WHITE)

        val pdfUriStr = if (hasPdfFile) Uri.fromFile(File(pdfsDir, "$newNoteId.pdf")).toString() else null
        val timeStr = "Today, " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())

        val pages = loaded?.pages?.toMutableList()?.takeIf { it.isNotEmpty() }
            ?: mutableListOf(NotePageData(pageIndex = 0))

        NoteUiModel(
            id = newNoteId,
            title = meta.optString("title", "Imported Note").ifBlank { "Imported Note" },
            subject = meta.optString("subject", "General").ifBlank { "General" },
            date = timeStr,
            snippet = meta.optString("snippet", "Imported .learnspace note"),
            canvasType = canvasType,
            paperStyle = paperStyle,
            paperColor = paperColor,
            paperLineSpacing = meta.optDouble("paperLineSpacing", 60.0).toFloat(),
            coverStyle = meta.optString("coverStyle", "NONE"),
            coverColorArgb = meta.optLong("coverColorArgb", 0xFF1E293B),
            isDarkPaper = meta.optBoolean("isDarkPaper", false),
            pdfUri = pdfUriStr,
            documentContent = meta.optString("documentContent", ""),
            pages = pages
        )
    }

    private fun readAllBytes(zis: ZipInputStream): ByteArray {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = zis.read(buf)
            if (n <= 0) break
            baos.write(buf, 0, n)
        }
        return baos.toByteArray()
    }

    fun shareFiles(context: Context, files: List<File>, mimeType: String, chooserTitle: String) {
        if (files.isEmpty()) return
        try {
            val uris = ArrayList<Uri>(files.size).apply {
                for (f in files) {
                    add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f))
                }
            }
            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = mimeType
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun saveFileToDownloads(context: Context, file: File, mimeType: String): Boolean {
        return try {
            val fileName = file.name
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
                resolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { input -> input.copyTo(out) }
                }
                true
            } else {
                @Suppress("DEPRECATION")
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                file.copyTo(File(downloadsDir, fileName), overwrite = true)
                true
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
