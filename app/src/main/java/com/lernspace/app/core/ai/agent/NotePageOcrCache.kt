package com.lernspace.app.core.ai.agent

import android.content.Context
import com.lernspace.app.core.ai.HandwrittenNoteRecognizer
import com.lernspace.app.data.local.NoteStorageManager
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.ui.workspace.model.NoteUiModel
import com.lernspace.app.ui.workspace.ai.NoteLearnSessionStore
import com.lernspace.app.ui.workspace.document.DocxDocumentCodec
import org.json.JSONObject
import java.io.File

data class CachedPageOcrEntry(
    val pageId: String,
    val inkSignature: String,
    val text: String,
    val updatedAt: Long
)

data class NoteSearchMatch(
    val noteId: String,
    val title: String,
    val subject: String,
    val matchedExcerpt: String,
    val sources: List<String>,
    val score: Int
)

/**
 * Persistent per-page OCR & local text index cache stored at files/notes/ocr_cache/<noteId>.json.
 * Unchanged pages (matching inkSignature) never consume cloud Vision tokens again.
 */
object NotePageOcrCache {

    private fun cacheDir(context: Context): File =
        File(context.filesDir, "notes/ocr_cache").apply { if (!exists()) mkdirs() }

    private fun cacheFile(context: Context, noteId: String): File =
        File(cacheDir(context), "${noteId.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.json")

    fun loadNoteCache(context: Context, noteId: String): Map<String, CachedPageOcrEntry> {
        if (noteId.isBlank()) return emptyMap()
        val file = cacheFile(context, noteId)
        if (!file.exists() || file.length() <= 0L) return emptyMap()
        return try {
            val root = JSONObject(file.readText())
            val out = LinkedHashMap<String, CachedPageOcrEntry>()
            root.keys().forEach { pageId ->
                val obj = root.optJSONObject(pageId) ?: return@forEach
                val text = obj.optString("text").trim()
                if (text.isNotEmpty() && !isInvalidOcrText(text)) {
                    out[pageId] = CachedPageOcrEntry(
                        pageId = pageId,
                        inkSignature = obj.optString("inkSignature"),
                        text = text,
                        updatedAt = obj.optLong("updatedAt", 0L)
                    )
                }
            }
            out
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun isInvalidOcrText(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("tidak ada gambar atau teks") ||
            lower.contains("unggah gambar") ||
            lower.contains("gambar kosong atau tidak terbaca")
    }

    fun savePageOcr(
        context: Context,
        noteId: String,
        pageId: String,
        inkSignature: String,
        text: String
    ) {
        if (noteId.isBlank() || pageId.isBlank() || text.isBlank() || isInvalidOcrText(text)) return
        try {
            val current = loadNoteCache(context, noteId).toMutableMap()
            current[pageId] = CachedPageOcrEntry(
                pageId = pageId,
                inkSignature = inkSignature,
                text = text.trim(),
                updatedAt = System.currentTimeMillis()
            )
            val root = JSONObject()
            current.forEach { (id, entry) ->
                root.put(
                    id,
                    JSONObject().apply {
                        put("inkSignature", entry.inkSignature)
                        put("text", entry.text)
                        put("updatedAt", entry.updatedAt)
                    }
                )
            }
            cacheFile(context, noteId).writeText(root.toString())
        } catch (_: Exception) {}
    }

    fun getCachedPageOcr(
        context: Context,
        noteId: String,
        pageId: String,
        currentInkSignature: String
    ): String? {
        val entry = loadNoteCache(context, noteId)[pageId] ?: return null
        return if (entry.inkSignature == currentInkSignature && entry.text.isNotBlank()) entry.text else null
    }

    /**
     * Collects all locally available text for a note (0 cloud tokens):
     * - Note metadata (title, subject)
     * - Extracted PDF/DOCX text
     * - TextBoxes & Doc content
     * - Saved Learn Summary & Audio Transcripts
     * - Persistent per-page OCR cache
     */
    fun buildLocalNoteTextDigest(context: Context, note: NoteUiModel, maxChars: Int = 5500): Pair<String, List<String>> {
        val sources = mutableListOf<String>()
        val sb = StringBuilder()
        sb.append("Judul: ").append(note.title)
        if (note.subject.isNotBlank()) sb.append(" | Mapel: ").append(note.subject)
        sb.append("\n")

        if (note.canvasType == NoteCanvasType.DOC_DOCUMENT && note.documentContent.isNotBlank()) {
            val docTxt = DocxDocumentCodec.exportToPlainText(note.documentContent).trim()
            if (docTxt.isNotBlank()) {
                sources.add("Dokumen")
                sb.append("[Isi Dokumen]:\n").append(docTxt.take(2500)).append("\n")
            }
        }

        val extracted = NoteStorageManager.getExtractedText(context, note.id)?.trim().orEmpty()
        if (extracted.isNotBlank()) {
            sources.add("Teks PDF/Ekstrak")
            sb.append("[Teks PDF/Ekstrak]:\n").append(extracted.take(2000)).append("\n")
        }

        val learnData = NoteLearnSessionStore.load(context, note.id)
        if (learnData.summaryFullMarkdown.isNotBlank() || learnData.summaryBullets.isNotEmpty()) {
            sources.add("Ringkasan Learn")
            val sumTxt = learnData.summaryFullMarkdown.ifBlank { learnData.summaryBullets.joinToString("\n• ", "• ") }
            sb.append("[Ringkasan Tersimpan]:\n").append(sumTxt.take(1500)).append("\n")
        }

        val allTranscripts = buildList {
            learnData.transcriptsByRecording.values.forEach { if (it.text.isNotBlank()) add(it.text) }
            if (isEmpty() && learnData.transcriptText.isNotBlank()) add(learnData.transcriptText)
        }
        if (allTranscripts.isNotEmpty()) {
            sources.add("Transkrip Audio")
            sb.append("[Transkrip Rekaman]:\n").append(allTranscripts.joinToString("\n").take(1500)).append("\n")
        }

        val ocrCache = loadNoteCache(context, note.id)
        val storage = NoteStorageManager(context)
        val pages = storage.loadNotePages(note.id) ?: note.pages
        val pageTexts = mutableListOf<String>()
        pages.forEachIndexed { idx, page ->
            val boxTexts = page.textBoxes.mapNotNull { it.text.trim().takeIf { t -> t.isNotEmpty() } }
            val inkSig = HandwrittenNoteRecognizer.computeInkSignature(page.strokes)
            val cachedOcr = ocrCache[page.id]?.takeIf { it.inkSignature == inkSig }?.text
                ?: ocrCache[page.id]?.text
            if (boxTexts.isNotEmpty() || !cachedOcr.isNullOrBlank()) {
                val part = buildString {
                    append("Hal ${idx + 1}: ")
                    if (boxTexts.isNotEmpty()) append(boxTexts.joinToString(" | "))
                    if (!cachedOcr.isNullOrBlank()) {
                        if (boxTexts.isNotEmpty()) append(" | ")
                        append(cachedOcr)
                    }
                }
                pageTexts.add(part)
            }
        }
        if (pageTexts.isNotEmpty()) {
            sources.add("OCR/TextBox (${pageTexts.size} hal)")
            sb.append("[Isi Halaman]:\n").append(pageTexts.joinToString("\n").take(2000)).append("\n")
        }

        if (sources.isEmpty() && note.snippet.isNotBlank()) {
            sources.add("Cuplikan")
            sb.append("[Cuplikan]: ").append(note.snippet).append("\n")
        }

        return sb.toString().trim().take(maxChars) to sources
    }

    /**
     * Zero-token local search across all active notes (metadata, TextBoxes, Transcripts, Summaries, OCR cache).
     */
    fun searchWorkspaceLocal(context: Context, query: String, limit: Int = 8): List<NoteSearchMatch> {
        val notes = AcademicWorkspaceState.notes.toList()
        val terms = query.lowercase()
            .split(Regex("[\\s,.;:!?]+"))
            .map { it.trim() }
            .filter { it.length >= 2 }

        val matches = mutableListOf<NoteSearchMatch>()
        for (note in notes) {
            val (digest, sources) = buildLocalNoteTextDigest(context, note, maxChars = 4500)
            val lowerTitle = note.title.lowercase()
            val lowerSubject = note.subject.lowercase()
            val lowerDigest = digest.lowercase()

            var score = 0
            if (terms.isEmpty()) {
                score = 1
            } else {
                for (term in terms) {
                    if (lowerTitle.contains(term)) score += 10
                    if (lowerSubject.contains(term)) score += 6
                    if (lowerDigest.contains(term)) score += 4
                }
            }
            if (score > 0) {
                val excerpt = extractBestExcerpt(digest, terms)
                matches.add(
                    NoteSearchMatch(
                        noteId = note.id,
                        title = note.title,
                        subject = note.subject,
                        matchedExcerpt = excerpt,
                        sources = sources,
                        score = score
                    )
                )
            }
        }

        return matches
            .sortedByDescending { it.score }
            .take(limit)
    }

    private fun extractBestExcerpt(digest: String, terms: List<String>): String {
        if (terms.isEmpty()) return digest.take(260)
        val lines = digest.lines().filter { it.isNotBlank() }
        val hit = lines.firstOrNull { line ->
            val l = line.lowercase()
            terms.any { l.contains(it) }
        }
        return (hit ?: digest).take(280)
    }
}
