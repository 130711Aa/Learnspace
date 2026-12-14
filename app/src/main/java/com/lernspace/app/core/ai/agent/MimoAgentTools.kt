package com.lernspace.app.core.ai.agent

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lernspace.app.core.ai.GeminiApiClient
import com.lernspace.app.core.ai.HandwrittenNoteRecognizer
import com.lernspace.app.core.audio.NoteAudioController
import com.lernspace.app.core.notifications.ReminderManager
import com.lernspace.app.core.scheduling.PlannerDateUtils
import com.lernspace.app.core.scheduling.ScheduleMathUtils
import com.lernspace.app.data.local.AcademicDatabaseManager
import com.lernspace.app.data.local.LernspaceDatabase
import com.lernspace.app.data.local.NoteStorageManager
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.data.repository.FlashcardDeckUi
import com.lernspace.app.data.repository.FlashcardUi
import com.lernspace.app.data.repository.FocusTimerPreset
import com.lernspace.app.data.repository.PlannerItemUi
import com.lernspace.app.data.repository.ScheduleType
import com.lernspace.app.data.repository.TaskUiModel
import com.lernspace.app.navigation.Screen
import com.lernspace.app.ui.practice.PracticeHubState
import com.lernspace.app.ui.practice.PracticeTab
import com.lernspace.app.ui.learning.TopicStatus
import com.lernspace.app.ui.workspace.ai.NoteLearnSessionStore
import com.lernspace.app.ui.workspace.ai.PageCaptureHelper
import com.lernspace.app.ui.workspace.document.DocPageSetup
import com.lernspace.app.ui.workspace.document.DocxDocumentCodec
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.ui.workspace.model.NotePageData
import com.lernspace.app.ui.workspace.model.NoteUiModel
import com.lernspace.app.ui.workspace.model.PaperStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Tool definitions, zero-token Read execution, and Action Preview / Write execution for Mimo Study Agent.
 */
object MimoAgentTools {

    val READ_TOOL_NAMES = setOf(
        "search_workspace",
        "read_note_pages",
        "scan_note_pages",
        "search_transcripts",
        "get_schedule_and_tasks",
        "list_subjects_and_decks",
        "get_study_insights",
        "read_flashcard_deck",
        "read_browser_page",
        "search_web"
    )

    val NAV_TOOL_NAMES = setOf(
        "launch_quiz",
        "launch_flashcard_review",
        "start_focus_session",
        "open_note",
        "open_in_browser"
    )

    val TOOL_CATALOG_PROMPT = """
KATALOG TOOL YANG TERSEDIA:

[READ TOOLS — panggil lewat "tool_calls" jika butuh data sebelum menjawab]
1. search_workspace(query: string) -> Cari catatan lewat judul, mapel, TextBox, Summary, Transkrip, dan Local OCR Cache.
2. read_note_pages(noteId?: string, titleQuery?: string) -> Baca isi catatan dari cache lokal / dokumen / transkrip (0 token Vision).
3. scan_note_pages(noteId?: string, titleQuery?: string, startPage?: number, maxPages?: number) -> Gunakan HANYA jika read_note_pages belum memiliki detail isi (misalnya tulisan tangan atau PDF gambar yang belum ter-index). Tool ini memindai halaman (default 2 halaman) lalu menyimpan hasilnya permanen ke NotePageOcrCache.
4. search_transcripts(query: string) -> Cari materi di semua transkrip rekaman audio kelas.
5. get_schedule_and_tasks(daysAhead?: number) -> Baca jadwal kelas mingguan (WeeklyClass), jadwal Planner (PlannerItem), dan daftar Tugas/PR.
6. list_subjects_and_decks() -> Daftar mata pelajaran (Subject), topik silabus (Topic), dan deck Flashcard.
7. get_study_insights() -> Baca ringkasan fokus belajar per mapel, progres penguasaan topik silabus, flashcard jatuh tempo/tersulit, dan tugas mendesak untuk evaluasi belajar.
8. read_flashcard_deck(deckId?, deckTitleQuery?, dueOnly?: boolean) -> Baca isi kartu (front, back, hint, interval) dari suatu deck flashcard.
9. read_browser_page() -> Baca URL, judul, dan isi teks halaman web yang sedang terbuka di Study Browser dalam aplikasi.
10. search_web(query: string, type?: "web" | "youtube" | "wikipedia", lang?: "id" | "en") -> Mencari referensi belajar nyata di internet (artikel Indonesia/Inggris, video YouTube, Wikipedia) dan mengembalikan daftar judul, URL valid, dan cuplikan isi. WAJIB panggil tool ini dulu sebelum memanggil `open_in_browser` jika user meminta dicarikan referensi/video/artikel!

[ACTION / WRITE TOOLS — kembalikan di array "actions" pada jawaban akhir]
1. create_task(title, subjectName?, dueDateIso?, dueTime?, priority?, estimatedMinutes?)
   - priority: "HIGH" | "MEDIUM" | "LOW". dueDateIso: "YYYY-MM-DD".
2. update_task(taskId?, titleQuery?, newTitle?, subjectName?, dueDateIso?, dueTime?, priority?, estimatedMinutes?)
   - Mengubah detail tugas yang sudah ada (deadline, jam, prioritas, mapel, atau judul).
3. complete_task(taskId?, titleQuery?)
4. delete_task(taskId?, titleQuery?)
   - Menghapus tugas dari Planner.
5. schedule_study_session(title, subjectName?, dayOffset, startTime, durationMinutes, reason?)
   - dayOffset: 0=hari ini, 1=besok, dst. startTime: "HH:mm" (24 jam).
6. compose_study_plan(avoidConflicts?: boolean, items: [{title, subjectName?, dayOffset, startTime, durationMinutes, reason?}])
   - Gunakan ini saat user meminta menyusun rangkaian/rencana jadwal belajar beberapa sesi atau beberapa hari! Selalu panggil get_schedule_and_tasks terlebih dahulu agar tahu kelas/jadwal yang sudah ada.
7. reschedule_study_session(itemId?, titleQuery?, newStartTime?, newDurationMinutes?, newDayOffset?)
   - Menggeser jam atau hari jadwal belajar yang sudah ada di Planner.
8. delete_schedule_items(itemIds?: [string], titleQuery?: string, dayOffset?: number, deleteAllOnDay?: boolean)
   - Menghapus jadwal/sesi di Planner (bisa per id, berdasarkan judul, atau hapus semua sesi pada hari `dayOffset` tertentu dengan `deleteAllOnDay: true`). Selalu panggil get_schedule_and_tasks dulu agar tepat sasaran!
9. save_flashcards(deckTitle, subjectName?, sourceNoteId?, cards: [{front, back, hint?}])
   - Menyimpan kartu baru ke deck baru atau menambahkan ke deck berjudul sama.
10. create_doc_note(title, subjectName?, markdownContent)
    - Membuat catatan tipe Dokumen terstruktur baru (rangkuman / cheat-sheet / catatan rapi).
11. update_doc_note(noteId?, titleQuery?, mode?: "append" | "replace", markdownContent, newTitle?)
    - Menambah bagian baru ("append", default) atau mengganti isi ("replace") catatan tipe Dokumen (.doc) yang sudah ada di Workspace.
12. organize_note(noteId?, titleQuery?, newTitle?, subjectName?, topicTitle?)
    - Mengganti judul catatan dan/atau memindahkannya ke mata pelajaran (Subject) dan topik silabus (Topic) tertentu.
13. update_topic_status(topicId?, topicTitleQuery?, subjectName?, status)
    - Mengubah status penguasaan topik silabus: "NOT_STARTED" | "LEARNING" | "NEEDS_REVIEW" | "COMFORTABLE" | "MASTERED".
14. launch_quiz(noteIds?: [string], noteTitles?: [string])
    - Membuka halaman Quiz dengan catatan terpilih.
15. launch_flashcard_review(deckId?, deckTitleQuery?, dueOnly?: boolean)
    - Membuka halaman Flashcards dan langsung memulai sesi latihan review kartu untuk deck terpilih.
16. start_focus_session(subjectName?, durationMinutes?: number)
    - Memulai Focus Session fullscreen (durationMinutes: 15, 25, 50, atau 0 untuk stopwatch).
17. open_note(noteId?, titleQuery?)
    - Membuka catatan tertentu di Editor.
18. insert_to_active_note(markdownContent)
    - Khusus jika sedang di dalam editor catatan: menyisipkan teks/rumus ke catatan yang sedang dibuka.
19. open_in_browser(url?, searchQuery?, source?: "google" | "youtube" | "wikipedia" | "khan" | "scholar")
    - Membuka referensi belajar di Study Browser dalam aplikasi (otomatis di tab baru).
    - ATURAN WAJIB: JANGAN PERNAH mengarang `url` dari ingatan atau memakai URL contoh seperti `watch?v=example`! Panggil `search_web` dulu di putaran `tool_calls` untuk mendapatkan `url` asli yang valid, lalu buka maksimal 1–3 URL terbaik dari hasil `search_web` tersebut.
20. embed_link_in_note(url, title?, snippet?)
    - Khusus jika sedang di dalam editor catatan: menempelkan kartu Embedded Link / Video YouTube interaktif langsung ke kanvas catatan aktif! Gunakan jika user meminta menempelkan/embed video atau link referensi ke catatannya.
""".trimIndent()

    suspend fun executeReadTool(context: Context, name: String, args: JSONObject): String =
        withContext(Dispatchers.IO) {
            when (name) {
                "search_workspace" -> {
                    val query = args.optString("query").trim()
                    val matches = NotePageOcrCache.searchWorkspaceLocal(context, query, limit = 8)
                    if (matches.isEmpty()) {
                        "Tidak ditemukan catatan yang cocok dengan '$query'. Total catatan aktif: ${AcademicWorkspaceState.notes.size}."
                    } else {
                        JSONArray().apply {
                            matches.forEach { m ->
                                put(
                                    JSONObject().apply {
                                        put("noteId", m.noteId)
                                        put("title", m.title)
                                        put("subject", m.subject)
                                        put("sources", JSONArray(m.sources))
                                        put("excerpt", m.matchedExcerpt)
                                    }
                                )
                            }
                        }.toString()
                    }
                }

                "read_note_pages" -> {
                    val noteId = args.optString("noteId").trim()
                    val titleQuery = args.optString("titleQuery").trim()
                    val note = AcademicWorkspaceState.notes.firstOrNull { it.id == noteId }
                        ?: AcademicWorkspaceState.notes.firstOrNull {
                            titleQuery.isNotBlank() && it.title.contains(titleQuery, ignoreCase = true)
                        }
                    if (note == null) {
                        "Catatan tidak ditemukan (noteId='$noteId')."
                    } else {
                        val (digest, sources) = NotePageOcrCache.buildLocalNoteTextDigest(context, note, maxChars = 6000)
                        JSONObject().apply {
                            put("noteId", note.id)
                            put("title", note.title)
                            put("subject", note.subject)
                            put("sources", JSONArray(sources))
                            put("content", digest)
                        }.toString()
                    }
                }

                "scan_note_pages" -> {
                    val noteId = args.optString("noteId").trim()
                    val titleQuery = args.optString("titleQuery").trim()
                    val note = AcademicWorkspaceState.notes.firstOrNull { it.id == noteId }
                        ?: AcademicWorkspaceState.notes.firstOrNull {
                            titleQuery.isNotBlank() && it.title.contains(titleQuery, ignoreCase = true)
                        }
                    if (note == null) {
                        "Catatan tidak ditemukan (noteId='$noteId')."
                    } else {
                        val storage = NoteStorageManager(context)
                        val loadedPages = storage.loadNotePages(note.id) ?: note.pages
                        val totalPages = loadedPages.size.coerceAtLeast(1)
                        val startIdx = (args.optInt("startPage", 1) - 1).coerceIn(0, totalPages - 1)
                        val maxPages = args.optInt("maxPages", 2).coerceIn(1, 3)

                        val renderer = withContext(Dispatchers.Main) {
                            androidx.ink.rendering.android.canvas.CanvasStrokeRenderer.create()
                        }
                        val pageResults = JSONArray()
                        var scannedCount = 0
                        for (idx in startIdx until totalPages) {
                            if (scannedCount >= maxPages) break
                            val page = loadedPages.getOrNull(idx) ?: NotePageData(pageIndex = idx)
                            val isPdf = note.canvasType == NoteCanvasType.PDF_DOCUMENT && !note.pdfUri.isNullOrBlank()
                            if (!isPdf && page.strokes.isEmpty() && page.imageElements.isEmpty() && page.textBoxes.isEmpty()) {
                                continue
                            }

                            val inkSig = HandwrittenNoteRecognizer.computeInkSignature(page.strokes)
                            val cached = NotePageOcrCache.getCachedPageOcr(context, note.id, page.id, inkSig)
                            if (!cached.isNullOrBlank()) {
                                pageResults.put(JSONObject().apply {
                                    put("page", idx + 1)
                                    put("fromCache", true)
                                    put("text", cached)
                                })
                                scannedCount++
                                continue
                            }

                            val bmp = PageCaptureHelper.captureStoredPageBitmap(
                                context = context,
                                note = note,
                                pageIdx = idx,
                                page = page,
                                strokeRenderer = renderer,
                                targetWidth = 850
                            ) ?: continue

                            var usedOfflineFallback = false
                            var errorMsg: String? = null
                            val textOut = try {
                                val scanRes = GeminiApiClient.generateTextFromImages(
                                    systemPrompt = "Ekstrak dan transkripsikan seluruh isi halaman catatan belajar ini secara akurat (tulisan tangan, soal, pilihan ganda, rumus Matematika/Kimia/Fisika, dan keterangan diagram) ke teks Markdown/LaTeX yang rapi dalam Bahasa Indonesia.",
                                    userPrompt = "Catat isi halaman ${idx + 1} dari \"${note.title}\" (${note.subject}) secara lengkap.",
                                    imageBitmaps = listOf(bmp),
                                    jpegQuality = 74,
                                    readTimeoutMs = 35_000,
                                    retryOnRateLimit = false
                                )
                                val cloudText = scanRes.getOrNull()?.trim().orEmpty()
                                if (cloudText.isNotBlank() && !NotePageOcrCache.isInvalidOcrText(cloudText)) {
                                    cloudText
                                } else {
                                    errorMsg = scanRes.exceptionOrNull()?.message
                                    val offlineText = HandwrittenNoteRecognizer.recognizeSinglePageOnDevice(page, bmp)
                                    if (offlineText.isNotBlank()) {
                                        usedOfflineFallback = true
                                        offlineText
                                    } else {
                                        ""
                                    }
                                }
                            } finally {
                                if (!bmp.isRecycled) bmp.recycle()
                            }
                            val isValid = textOut.isNotBlank() && !NotePageOcrCache.isInvalidOcrText(textOut)
                            if (isValid) {
                                NotePageOcrCache.savePageOcr(context, note.id, page.id, inkSig, textOut)
                            }
                            pageResults.put(JSONObject().apply {
                                put("page", idx + 1)
                                put("fromCache", false)
                                put("offlineFallback", usedOfflineFallback)
                                put("indexed", isValid)
                                put("text", if (isValid) textOut else (errorMsg ?: "(Gagal memindai halaman)"))
                            })
                            scannedCount++
                        }
                        JSONObject().apply {
                            put("noteId", note.id)
                            put("title", note.title)
                            put("subject", note.subject)
                            put("totalPages", totalPages)
                            put("scannedPages", pageResults)
                        }.toString()
                    }
                }

                "search_transcripts" -> {
                    val query = args.optString("query").trim()
                    val hits = JSONArray()
                    for (note in AcademicWorkspaceState.notes.toList()) {
                        val data = NoteLearnSessionStore.load(context, note.id)
                        val recTexts = mutableListOf<Pair<String, String>>()
                        data.transcriptsByRecording.forEach { (recId, recData) ->
                            val matchingSegs = if (query.isBlank()) {
                                recData.segments.take(8)
                            } else {
                                recData.segments.filter { it.text.contains(query, ignoreCase = true) }.take(8)
                            }
                            if (matchingSegs.isNotEmpty()) {
                                val snippet = matchingSegs.joinToString("\n") {
                                    "[${NoteAudioController.formatDuration(it.startMs)}] ${it.text}"
                                }
                                recTexts.add(recId to snippet)
                            }
                        }
                        if (recTexts.isEmpty() && data.transcriptText.isNotBlank()) {
                            if (query.isBlank() || data.transcriptText.contains(query, ignoreCase = true)) {
                                recTexts.add("default" to data.transcriptText.take(1500))
                            }
                        }
                        if (recTexts.isNotEmpty()) {
                            hits.put(
                                JSONObject().apply {
                                    put("noteId", note.id)
                                    put("noteTitle", note.title)
                                    put("subject", note.subject)
                                    put("matches", recTexts.joinToString("\n---\n") { it.second })
                                }
                            )
                        }
                    }
                    if (hits.length() == 0) "Tidak ditemukan transkrip audio yang cocok dengan '$query'."
                    else hits.toString()
                }

                "get_schedule_and_tasks" -> {
                    val daysAhead = args.optInt("daysAhead", 7).coerceIn(1, 30)
                    val today = LocalDate.now()
                    val locale = Locale("id", "ID")
                    val obj = JSONObject().apply {
                        put("todayDate", PlannerDateUtils.toIsoDateString(today))
                        put("todayDayOfWeek", today.dayOfWeek.value) // 1=Mon..7=Sun
                        put("todayName", today.dayOfWeek.getDisplayName(TextStyle.FULL, locale))

                        val daysRef = JSONArray()
                        for (offset in 0..daysAhead) {
                            val d = today.plusDays(offset.toLong())
                            daysRef.put(
                                JSONObject().apply {
                                    put("dayOffset", offset)
                                    put("dateIso", PlannerDateUtils.toIsoDateString(d))
                                    put("dayOfWeek", d.dayOfWeek.value)
                                    put("dayName", d.dayOfWeek.getDisplayName(TextStyle.FULL, locale))
                                }
                            )
                        }
                        put("calendarReference", daysRef)

                        val wArr = JSONArray()
                        AcademicWorkspaceState.weeklyClasses.forEach { wc ->
                            wArr.put(
                                JSONObject().apply {
                                    put("subject", wc.subjectName)
                                    put("dayOfWeek", wc.dayOfWeek)
                                    put("dayName", DayOfWeek.of(wc.dayOfWeek.coerceIn(1, 7)).getDisplayName(TextStyle.FULL, locale))
                                    put("startTime", wc.startTime)
                                    put("endTime", wc.endTime)
                                    put("type", wc.type)
                                }
                            )
                        }
                        put("weeklyClasses", wArr)

                        val pArr = JSONArray()
                        AcademicWorkspaceState.scheduleItems
                            .filter { it.dayOffset in 0..daysAhead }
                            .forEach { item ->
                                pArr.put(
                                    JSONObject().apply {
                                        put("id", item.id)
                                        put("title", item.title)
                                        put("subject", item.subjectName ?: "")
                                        put("dayOffset", item.dayOffset)
                                        put("startTime", item.startTime)
                                        put("endTime", item.endTime)
                                        put("type", item.type.name)
                                        put("completed", item.isCompleted)
                                    }
                                )
                            }
                        put("plannerEvents", pArr)

                        val tArr = JSONArray()
                        AcademicWorkspaceState.tasks.forEach { t ->
                            tArr.put(
                                JSONObject().apply {
                                    put("id", t.id)
                                    put("title", t.title)
                                    put("subject", t.subjectName ?: "")
                                    put("dueDate", t.dueDate)
                                    put("dueTime", t.dueTime)
                                    put("priority", t.priority)
                                    put("estimatedMinutes", t.estimatedMinutes)
                                    put("isCompleted", t.isCompleted)
                                }
                            )
                        }
                        put("tasks", tArr)
                    }
                    obj.toString()
                }

                "list_subjects_and_decks" -> {
                    val nowMs = System.currentTimeMillis()
                    val obj = JSONObject().apply {
                        put("subjects", JSONArray().apply {
                            AcademicWorkspaceState.subjects.forEach { s ->
                                val subTopics = AcademicWorkspaceState.topics.filter { it.subjectId == s.id }
                                put(JSONObject().apply {
                                    put("id", s.id)
                                    put("name", s.name)
                                    put("code", s.code)
                                    put("topics", JSONArray().apply {
                                        subTopics.forEach { t ->
                                            put(JSONObject().apply {
                                                put("id", t.id)
                                                put("title", t.title)
                                                put("status", t.status.name)
                                            })
                                        }
                                    })
                                })
                            }
                        })
                        put("flashcardDecks", JSONArray().apply {
                            AcademicWorkspaceState.flashcardDecks.forEach { d ->
                                val cards = AcademicWorkspaceState.getCardsForDeck(d.id)
                                val dueCount = cards.count { it.nextReviewAt <= nowMs }
                                put(JSONObject().apply {
                                    put("id", d.id)
                                    put("title", d.title)
                                    put("subject", d.subjectName)
                                    put("cardCount", cards.size)
                                    put("dueCount", dueCount)
                                })
                            }
                        })
                    }
                    obj.toString()
                }

                "get_study_insights" -> {
                    val nowMs = System.currentTimeMillis()
                    val todayIso = PlannerDateUtils.toIsoDateString(LocalDate.now())
                    val focusBySubject = mutableMapOf<String, Pair<Int, Int>>() // subject -> (mins, count)
                    AcademicWorkspaceState.focusSessionHistory.forEach { rec ->
                        val sName = rec.subjectName?.takeIf { it.isNotBlank() } ?: "General Study"
                        val prev = focusBySubject[sName] ?: (0 to 0)
                        focusBySubject[sName] = (prev.first + rec.durationMinutes) to (prev.second + 1)
                    }

                    val obj = JSONObject().apply {
                        put("totalFocusMinutes", AcademicWorkspaceState.totalFocusStudyMinutes)
                        put("focusSessionCount", AcademicWorkspaceState.focusSessionHistory.size)
                        put("focusBySubject", JSONArray().apply {
                            focusBySubject.entries.sortedByDescending { it.value.first }.forEach { (subj, stats) ->
                                put(JSONObject().apply {
                                    put("subject", subj)
                                    put("totalMinutes", stats.first)
                                    put("sessions", stats.second)
                                })
                            }
                        })
                        put("recentFocusSessions", JSONArray().apply {
                            AcademicWorkspaceState.focusSessionHistory.take(10).forEach { rec ->
                                put(JSONObject().apply {
                                    put("subject", rec.subjectName ?: "General Study")
                                    put("topic", rec.topicName ?: "")
                                    put("durationMinutes", rec.durationMinutes)
                                    put("completedAt", rec.completedAt)
                                })
                            }
                        })
                        put("syllabusProgressBySubject", JSONArray().apply {
                            AcademicWorkspaceState.subjects.forEach { subj ->
                                val subTopics = AcademicWorkspaceState.topics.filter { it.subjectId == subj.id }
                                val needsReview = subTopics.filter { it.status == TopicStatus.NEEDS_REVIEW }.map { it.title }
                                val mastered = subTopics.count { it.status == TopicStatus.MASTERED || it.status == TopicStatus.COMFORTABLE }
                                put(JSONObject().apply {
                                    put("subject", subj.name)
                                    put("totalTopics", subTopics.size)
                                    put("masteredOrComfortable", mastered)
                                    put("notStarted", subTopics.count { it.status == TopicStatus.NOT_STARTED })
                                    put("learning", subTopics.count { it.status == TopicStatus.LEARNING })
                                    put("needsReviewCount", needsReview.size)
                                    put("needsReviewTopics", JSONArray(needsReview))
                                })
                            }
                        })
                        put("flashcardAttention", JSONObject().apply {
                            val totalCards = AcademicWorkspaceState.flashcards.size
                            val dueCards = AcademicWorkspaceState.flashcards.count { it.nextReviewAt <= nowMs }
                            put("totalCards", totalCards)
                            put("dueNowCount", dueCards)
                            put("decks", JSONArray().apply {
                                AcademicWorkspaceState.flashcardDecks.forEach { d ->
                                    val dc = AcademicWorkspaceState.getCardsForDeck(d.id)
                                    val due = dc.count { it.nextReviewAt <= nowMs }
                                    val avgEase = if (dc.isNotEmpty()) dc.map { it.easeFactor }.average() else 2.5
                                    put(JSONObject().apply {
                                        put("deckId", d.id)
                                        put("title", d.title)
                                        put("subject", d.subjectName)
                                        put("totalCards", dc.size)
                                        put("dueCards", due)
                                        put("avgEaseFactor", String.format(Locale.US, "%.2f", avgEase))
                                    })
                                }
                            })
                        })
                        put("pendingTasks", JSONArray().apply {
                            AcademicWorkspaceState.tasks.filter { !it.isCompleted }.take(15).forEach { t ->
                                put(JSONObject().apply {
                                    put("title", t.title)
                                    put("subject", t.subjectName ?: "")
                                    put("dueDate", t.dueDate)
                                    put("dueTime", t.dueTime)
                                    put("priority", t.priority)
                                    put("isOverdueOrToday", t.dueDate <= todayIso)
                                })
                            }
                        })
                        put("totalNotesCount", AcademicWorkspaceState.notes.size)
                    }
                    obj.toString()
                }

                "read_flashcard_deck" -> {
                    val deckId = args.optString("deckId").trim()
                    val titleQ = args.optString("deckTitleQuery").trim()
                    val dueOnly = args.optBoolean("dueOnly", false)
                    val deck = AcademicWorkspaceState.flashcardDecks.firstOrNull { it.id == deckId }
                        ?: AcademicWorkspaceState.flashcardDecks.firstOrNull {
                            titleQ.isNotBlank() && it.title.contains(titleQ, ignoreCase = true)
                        }
                    if (deck == null) {
                        "Deck flashcard tidak ditemukan (deckTitleQuery='$titleQ')."
                    } else {
                        val nowMs = System.currentTimeMillis()
                        val cards = AcademicWorkspaceState.getCardsForDeck(deck.id)
                            .let { list -> if (dueOnly) list.filter { it.nextReviewAt <= nowMs } else list }
                        JSONObject().apply {
                            put("deckId", deck.id)
                            put("title", deck.title)
                            put("subject", deck.subjectName)
                            put("totalReturned", cards.size)
                            put("cards", JSONArray().apply {
                                cards.take(40).forEach { c ->
                                    put(JSONObject().apply {
                                        put("id", c.id)
                                        put("front", c.front)
                                        put("back", c.back)
                                        if (c.hint.isNotBlank()) put("hint", c.hint)
                                        put("intervalDays", c.intervalDays)
                                        put("easeFactor", String.format(Locale.US, "%.2f", c.easeFactor))
                                        put("isDue", c.nextReviewAt <= nowMs)
                                    })
                                }
                            })
                        }.toString()
                    }
                }

                "read_browser_page" -> {
                    val liveText = com.lernspace.app.ui.workspace.browser.StudyBrowserState.extractCurrentPageText()
                    JSONObject().apply {
                        put("url", com.lernspace.app.ui.workspace.browser.StudyBrowserState.currentUrl)
                        put("title", com.lernspace.app.ui.workspace.browser.StudyBrowserState.pageTitle)
                        put(
                            "content",
                            if (liveText.isNotBlank()) liveText.take(6000)
                            else "(Halaman belum dimuat atau tidak ada teks yang terbaca)"
                        )
                    }.toString()
                }

                "search_web" -> {
                    val query = args.optString("query").trim()
                    val type = args.optString("type", "web").trim().lowercase()
                    val lang = args.optString("lang", "id").trim().lowercase()
                    if (query.isBlank()) {
                        "Query pencarian kosong."
                    } else {
                        executeSearchWeb(query, type, lang)
                    }
                }

                else -> "Tool tidak dikenal: $name"
            }
        }

    fun buildPendingAction(name: String, rawArgs: JSONObject): PendingAgentAction {
        val isNav = name in NAV_TOOL_NAMES
        return when (name) {
            "create_task" -> {
                val title = rawArgs.optString("title", "Tugas Baru").trim()
                val subject = rawArgs.optString("subjectName", "").trim()
                val dueIso = rawArgs.optString("dueDateIso", PlannerDateUtils.toIsoDateString(LocalDate.now().plusDays(1)))
                val dueTime = rawArgs.optString("dueTime", "23:59")
                val priority = rawArgs.optString("priority", "MEDIUM").uppercase()
                val subjLine = if (subject.isNotBlank()) " · $subject" else ""
                PendingAgentAction(
                    toolName = name,
                    title = "Tambah Tugas: $title",
                    summary = "Deadline $dueIso $dueTime · Prioritas $priority$subjLine",
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "update_task" -> {
                val query = rawArgs.optString("newTitle").ifBlank {
                    rawArgs.optString("titleQuery", rawArgs.optString("taskId", "Tugas"))
                }
                val parts = mutableListOf<String>()
                rawArgs.optString("dueDateIso").takeIf { it.isNotBlank() }?.let { parts.add("Deadline $it") }
                rawArgs.optString("dueTime").takeIf { it.isNotBlank() }?.let { parts.add(it) }
                rawArgs.optString("priority").takeIf { it.isNotBlank() }?.let { parts.add("Prioritas ${it.uppercase()}") }
                rawArgs.optString("subjectName").takeIf { it.isNotBlank() }?.let { parts.add(it) }
                PendingAgentAction(
                    toolName = name,
                    title = "Perbarui Tugas: $query",
                    summary = parts.joinToString(" · ").ifBlank { "Perbarui detail tugas" },
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "complete_task" -> {
                val query = rawArgs.optString("titleQuery", rawArgs.optString("taskId", ""))
                PendingAgentAction(
                    toolName = name,
                    title = "Tandai Tugas Selesai",
                    summary = "Tandai selesai: $query",
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "delete_task" -> {
                val query = rawArgs.optString("titleQuery", rawArgs.optString("taskId", ""))
                PendingAgentAction(
                    toolName = name,
                    title = "Hapus Tugas",
                    summary = "Hapus tugas: $query",
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "reschedule_study_session" -> {
                val query = rawArgs.optString("titleQuery", rawArgs.optString("itemId", "Jadwal"))
                val newStart = rawArgs.optString("newStartTime", "").ifBlank { "tetap" }
                val dayPart = if (rawArgs.has("newDayOffset")) formatDayOffsetLabel(rawArgs.optInt("newDayOffset", 0)) else "hari tetap"
                PendingAgentAction(
                    toolName = name,
                    title = "Ubah Jadwal: $query",
                    summary = "Pindah ke $dayPart ($newStart)",
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "delete_schedule_items" -> {
                val titleQ = rawArgs.optString("titleQuery").trim()
                val deleteAll = rawArgs.optBoolean("deleteAllOnDay", false)
                val dayLabel = if (rawArgs.has("dayOffset")) formatDayOffsetLabel(rawArgs.optInt("dayOffset", 0)) else ""
                val countIds = rawArgs.optJSONArray("itemIds")?.length() ?: 0
                val summary = when {
                    deleteAll && dayLabel.isNotBlank() -> "Hapus semua sesi belajar di $dayLabel"
                    titleQ.isNotBlank() && dayLabel.isNotBlank() -> "Hapus \"$titleQ\" di $dayLabel"
                    titleQ.isNotBlank() -> "Hapus jadwal yang cocok dengan \"$titleQ\""
                    countIds > 0 -> "Hapus $countIds jadwal terpilih dari Planner"
                    else -> "Hapus jadwal dari Planner"
                }
                PendingAgentAction(
                    toolName = name,
                    title = "Hapus Jadwal Planner",
                    summary = summary,
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "schedule_study_session" -> {
                val title = rawArgs.optString("title", "Sesi Belajar").trim()
                val dayOffset = rawArgs.optInt("dayOffset", 0).coerceIn(0, 30)
                val startTime = normalizeTimeHHmm(rawArgs.optString("startTime", "19:00"))
                val durMin = rawArgs.optInt("durationMinutes", 45).coerceIn(10, 240)
                val endTime = ScheduleMathUtils.formatTimeHHmm(ScheduleMathUtils.parseTimeHHmm(startTime) + durMin)
                val dateLabel = formatDayOffsetLabel(dayOffset)
                PendingAgentAction(
                    toolName = name,
                    title = "Jadwalkan Sesi Belajar",
                    summary = "$dateLabel · $startTime–$endTime · $title ($durMin menit + Reminder)",
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "compose_study_plan" -> {
                val resolved = resolveStudyPlanConflicts(rawArgs)
                val lines = mutableListOf<String>()
                for (i in 0 until resolved.length()) {
                    val it = resolved.optJSONObject(i) ?: continue
                    val dLabel = formatDayOffsetLabel(it.optInt("dayOffset", 0))
                    val st = it.optString("startTime")
                    val en = it.optString("endTime")
                    val t = it.optString("title")
                    val shifted = it.optBoolean("shiftedDueToConflict", false)
                    val tag = if (shifted) " (digeser agar tidak bentrok)" else ""
                    lines.add("• $dLabel $st–$en: $t$tag")
                }
                val finalArgs = JSONObject(rawArgs.toString()).apply {
                    put("items", resolved)
                }
                PendingAgentAction(
                    toolName = name,
                    title = "Susun ${resolved.length()} Jadwal Belajar di Planner",
                    summary = lines.joinToString("\n").ifBlank { "Rangkaian jadwal belajar baru + Reminder otomatis" },
                    argsJson = finalArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "save_flashcards" -> {
                val deckTitle = rawArgs.optString("deckTitle", "Deck Mimo").trim()
                val count = rawArgs.optJSONArray("cards")?.length() ?: 0
                PendingAgentAction(
                    toolName = name,
                    title = "Simpan $count Flashcards",
                    summary = "Ke deck \"$deckTitle\"",
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "create_doc_note" -> {
                val title = rawArgs.optString("title", "Ringkasan Belajar").trim()
                val subject = rawArgs.optString("subjectName", "General Study").trim()
                PendingAgentAction(
                    toolName = name,
                    title = "Buat Dokumen Baru: $title",
                    summary = "Dokumen terstruktur ($subject)",
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "update_doc_note" -> {
                val title = rawArgs.optString("newTitle").ifBlank {
                    rawArgs.optString("titleQuery", rawArgs.optString("noteId", "Dokumen"))
                }
                val mode = rawArgs.optString("mode", "append").lowercase()
                val modeLabel = if (mode == "replace") "Ganti isi dokumen" else "Tambahkan bagian ke dokumen"
                PendingAgentAction(
                    toolName = name,
                    title = "Edit Dokumen: $title",
                    summary = modeLabel,
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "organize_note" -> {
                val targetTitle = rawArgs.optString("titleQuery", rawArgs.optString("noteId", "Catatan"))
                val newTitle = rawArgs.optString("newTitle").trim()
                val subj = rawArgs.optString("subjectName").trim()
                val topic = rawArgs.optString("topicTitle").trim()
                val details = listOfNotNull(
                    newTitle.takeIf { it.isNotBlank() }?.let { "Judul: \"$it\"" },
                    subj.takeIf { it.isNotBlank() }?.let { "Mapel: $it" },
                    topic.takeIf { it.isNotBlank() }?.let { "Topik: $it" }
                ).joinToString(" · ")
                PendingAgentAction(
                    toolName = name,
                    title = "Rapikan Catatan: $targetTitle",
                    summary = details.ifBlank { "Perbarui metadata catatan" },
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "update_topic_status" -> {
                val topicQ = rawArgs.optString("topicTitleQuery", rawArgs.optString("topicId", "Topik"))
                val status = rawArgs.optString("status", "LEARNING").uppercase()
                PendingAgentAction(
                    toolName = name,
                    title = "Update Status Topik: $topicQ",
                    summary = "Status baru: $status",
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "launch_flashcard_review" -> {
                val deckTitle = rawArgs.optString("deckTitleQuery", "Flashcards")
                val dueOnly = rawArgs.optBoolean("dueOnly", true)
                PendingAgentAction(
                    toolName = name,
                    title = "Mulai Latihan Flashcards",
                    summary = "$deckTitle (${if (dueOnly) "kartu jatuh tempo" else "semua kartu"})",
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = isNav
                )
            }

            "insert_to_active_note" -> {
                val preview = rawArgs.optString("markdownContent", "").take(90).replace("\n", " ")
                PendingAgentAction(
                    toolName = name,
                    title = "Sisipkan ke Catatan Aktif",
                    summary = preview,
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "open_in_browser" -> {
                val url = rawArgs.optString("url", "").trim()
                val q = rawArgs.optString("searchQuery", "").trim()
                val src = rawArgs.optString("source", "google").trim()
                val label = if (url.isNotBlank()) url else "${src.uppercase()}: $q"
                PendingAgentAction(
                    toolName = name,
                    title = "Buka di Study Browser",
                    summary = label.take(90),
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = isNav
                )
            }

            "embed_link_in_note" -> {
                val url = rawArgs.optString("url", "").trim()
                val title = rawArgs.optString("title", "").trim().ifBlank { url }
                PendingAgentAction(
                    toolName = name,
                    title = "Embed Link ke Catatan",
                    summary = title.take(90),
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = false
                )
            }

            "launch_quiz" -> {
                val titles = rawArgs.optJSONArray("noteTitles")?.let { arr ->
                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                }.orEmpty()
                PendingAgentAction(
                    toolName = name,
                    title = "Buka Mode Quiz",
                    summary = if (titles.isNotEmpty()) "Materi: ${titles.joinToString(", ")}" else "Buka halaman kuis interaktif",
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = isNav
                )
            }

            "start_focus_session" -> {
                val subj = rawArgs.optString("subjectName", "Fokus Belajar").ifBlank { "Fokus Belajar" }
                val dur = rawArgs.optInt("durationMinutes", 25)
                PendingAgentAction(
                    toolName = name,
                    title = "Mulai Focus Session",
                    summary = "$subj · ${if (dur <= 0) "Stopwatch" else "$dur menit"}",
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = isNav
                )
            }

            "open_note" -> {
                val title = rawArgs.optString("titleQuery", "Catatan")
                PendingAgentAction(
                    toolName = name,
                    title = "Buka Catatan",
                    summary = title,
                    argsJson = rawArgs.toString(),
                    isNavigationOnly = isNav
                )
            }

            else -> PendingAgentAction(
                toolName = name,
                title = name,
                summary = rawArgs.toString().take(120),
                argsJson = rawArgs.toString(),
                isNavigationOnly = isNav
            )
        }
    }

    suspend fun executePendingAction(
        context: Context,
        action: PendingAgentAction,
        onNavigate: ((String) -> Unit)? = null,
        onInsertToActiveNote: ((String) -> Unit)? = null,
        onOpenBrowser: ((String) -> Unit)? = null,
        onEmbedLinkInNote: ((url: String, title: String, snippet: String) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.Main) {
        try {
            val args = JSONObject(action.argsJson.ifBlank { "{}" })
            val db = LernspaceDatabase.getInstance(context)
            when (action.toolName) {
                "create_task" -> {
                    val title = args.optString("title", "Tugas Baru").trim().ifBlank { "Tugas Baru" }
                    val subjectName = args.optString("subjectName").trim()
                    val matchedSubject = findSubject(subjectName)
                    val dueDateLocal = PlannerDateUtils.parseDueLocalDate(args.optString("dueDateIso"), 0)
                        ?: LocalDate.now().plusDays(1)
                    val dueIso = PlannerDateUtils.toIsoDateString(dueDateLocal)
                    val dueTime = normalizeTimeHHmm(args.optString("dueTime", "23:59"))
                    val priority = args.optString("priority", "MEDIUM").uppercase()
                        .takeIf { it in setOf("HIGH", "MEDIUM", "LOW") } ?: "MEDIUM"
                    val estMin = args.optInt("estimatedMinutes", 45).coerceIn(10, 480)

                    val task = TaskUiModel(
                        title = title,
                        subjectId = matchedSubject?.id,
                        subjectName = matchedSubject?.name ?: subjectName.ifBlank { null },
                        dueDate = dueIso,
                        dueDayNumber = dueDateLocal.dayOfMonth,
                        dueTime = dueTime,
                        priority = priority,
                        estimatedMinutes = estMin
                    )
                    AcademicWorkspaceState.addTask(task)
                    withContext(Dispatchers.IO) {
                        ReminderManager.syncTaskReminder(context, db, task)
                    }
                    Result.success("Tugas \"$title\" ditambahkan ($dueIso $dueTime).")
                }

                "update_task" -> {
                    val id = args.optString("taskId").trim()
                    val titleQ = args.optString("titleQuery").trim()
                    val target = AcademicWorkspaceState.tasks.firstOrNull { it.id == id }
                        ?: AcademicWorkspaceState.tasks.firstOrNull { !it.isCompleted && titleQ.isNotBlank() && it.title.contains(titleQ, ignoreCase = true) }
                        ?: AcademicWorkspaceState.tasks.firstOrNull { titleQ.isNotBlank() && it.title.contains(titleQ, ignoreCase = true) }
                    if (target == null) {
                        Result.failure(IllegalStateException("Tugas tidak ditemukan."))
                    } else {
                        val newTitle = args.optString("newTitle").trim().ifBlank { target.title }
                        val subjRaw = args.optString("subjectName").trim()
                        val matchedSubj = if (subjRaw.isNotBlank()) findSubject(subjRaw) else null
                        val dueRaw = args.optString("dueDateIso").trim()
                        val dueDateLocal = if (dueRaw.isNotBlank()) {
                            PlannerDateUtils.parseDueLocalDate(dueRaw, 0)
                        } else null
                        val newDueIso = if (dueDateLocal != null) PlannerDateUtils.toIsoDateString(dueDateLocal) else target.dueDate
                        val newDueDay = dueDateLocal?.dayOfMonth ?: target.dueDayNumber
                        val newDueTime = args.optString("dueTime").takeIf { it.isNotBlank() }?.let { normalizeTimeHHmm(it) } ?: target.dueTime
                        val newPriority = args.optString("priority").trim().uppercase()
                            .takeIf { it in setOf("HIGH", "MEDIUM", "LOW") } ?: target.priority
                        val newEst = if (args.has("estimatedMinutes")) args.optInt("estimatedMinutes", target.estimatedMinutes).coerceIn(10, 480) else target.estimatedMinutes

                        val updated = target.copy(
                            title = newTitle,
                            subjectId = if (subjRaw.isNotBlank()) matchedSubj?.id else target.subjectId,
                            subjectName = if (subjRaw.isNotBlank()) (matchedSubj?.name ?: subjRaw) else target.subjectName,
                            dueDate = newDueIso,
                            dueDayNumber = newDueDay,
                            dueTime = newDueTime,
                            priority = newPriority,
                            estimatedMinutes = newEst
                        )
                        AcademicWorkspaceState.updateTask(updated)
                        withContext(Dispatchers.IO) {
                            ReminderManager.syncTaskReminder(context, db, updated)
                        }
                        Result.success("Tugas \"${updated.title}\" diperbarui ($newDueIso $newDueTime · $newPriority).")
                    }
                }

                "complete_task" -> {
                    val id = args.optString("taskId").trim()
                    val titleQ = args.optString("titleQuery").trim()
                    val target = AcademicWorkspaceState.tasks.firstOrNull { !it.isCompleted && it.id == id }
                        ?: AcademicWorkspaceState.tasks.firstOrNull {
                            !it.isCompleted && titleQ.isNotBlank() && it.title.contains(titleQ, ignoreCase = true)
                        }
                    if (target == null) {
                        Result.failure(IllegalStateException("Tugas tidak ditemukan."))
                    } else {
                        AcademicWorkspaceState.updateTask(target.copy(isCompleted = true))
                        Result.success("Tugas \"${target.title}\" ditandai selesai.")
                    }
                }

                "delete_task" -> {
                    val id = args.optString("taskId").trim()
                    val titleQ = args.optString("titleQuery").trim()
                    val target = AcademicWorkspaceState.tasks.firstOrNull { it.id == id }
                        ?: AcademicWorkspaceState.tasks.firstOrNull {
                            titleQ.isNotBlank() && it.title.contains(titleQ, ignoreCase = true)
                        }
                    if (target == null) {
                        Result.failure(IllegalStateException("Tugas tidak ditemukan."))
                    } else {
                        AcademicWorkspaceState.deleteTask(target.id)
                        Result.success("Tugas \"${target.title}\" berhasil dihapus.")
                    }
                }

                "reschedule_study_session" -> {
                    val id = args.optString("itemId").trim()
                    val titleQ = args.optString("titleQuery").trim()
                    val target = AcademicWorkspaceState.scheduleItems.firstOrNull { it.id == id }
                        ?: AcademicWorkspaceState.scheduleItems.firstOrNull {
                            titleQ.isNotBlank() && it.title.contains(titleQ, ignoreCase = true)
                        }
                    if (target == null) {
                        Result.failure(IllegalStateException("Jadwal tidak ditemukan di Planner."))
                    } else {
                        val newOffset = if (args.has("newDayOffset")) args.optInt("newDayOffset", target.dayOffset).coerceIn(0, 30) else target.dayOffset
                        val newDow = LocalDate.now().plusDays(newOffset.toLong()).dayOfWeek.value
                        val newStart = args.optString("newStartTime").takeIf { it.isNotBlank() }?.let { normalizeTimeHHmm(it) } ?: target.startTime
                        val oldDur = (ScheduleMathUtils.parseTimeHHmm(target.endTime) - ScheduleMathUtils.parseTimeHHmm(target.startTime)).coerceAtLeast(15)
                        val durMin = args.optInt("newDurationMinutes", oldDur).coerceIn(15, 240)
                        val newEnd = ScheduleMathUtils.formatTimeHHmm(
                            (ScheduleMathUtils.parseTimeHHmm(newStart) + durMin).coerceAtMost(23 * 60 + 55)
                        )
                        AcademicWorkspaceState.reschedulePlannerItem(
                            itemId = target.id,
                            newStartTime = newStart,
                            newEndTime = newEnd,
                            newDayOffset = newOffset,
                            newDayOfWeek = newDow
                        )
                        val updatedItem = AcademicWorkspaceState.scheduleItems.firstOrNull { it.id == target.id }
                        if (updatedItem != null) {
                            withContext(Dispatchers.IO) {
                                ReminderManager.syncPlannerItemReminder(context, db, updatedItem)
                            }
                        }
                        Result.success("Jadwal \"${target.title}\" dipindahkan ke ${formatDayOffsetLabel(newOffset)} $newStart–$newEnd.")
                    }
                }

                "delete_schedule_items" -> {
                    val idsSet = args.optJSONArray("itemIds")?.let { arr ->
                        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
                    } ?: emptySet()
                    val titleQ = args.optString("titleQuery").trim()
                    val hasDayFilter = args.has("dayOffset")
                    val dayFilter = args.optInt("dayOffset", 0)
                    val deleteAllOnDay = args.optBoolean("deleteAllOnDay", false)

                    val targets = AcademicWorkspaceState.scheduleItems.filter { item ->
                        when {
                            idsSet.isNotEmpty() -> item.id in idsSet
                            deleteAllOnDay && hasDayFilter -> item.dayOffset == dayFilter
                            titleQ.isNotBlank() && hasDayFilter ->
                                item.dayOffset == dayFilter && (
                                    item.title.contains(titleQ, ignoreCase = true) ||
                                        (item.subjectName?.contains(titleQ, ignoreCase = true) == true)
                                    )
                            titleQ.isNotBlank() ->
                                item.title.contains(titleQ, ignoreCase = true) ||
                                    (item.subjectName?.contains(titleQ, ignoreCase = true) == true)
                            else -> false
                        }
                    }

                    if (targets.isEmpty()) {
                        Result.failure(IllegalStateException("Tidak ada jadwal Planner yang cocok untuk dihapus."))
                    } else {
                        targets.forEach { item ->
                            AcademicWorkspaceState.scheduleItems.removeAll { it.id == item.id }
                            AcademicDatabaseManager.deleteCalendarEvent(item.id)
                        }
                        Result.success("${targets.size} jadwal dihapus dari Planner beserta pengingatnya.")
                    }
                }

                "schedule_study_session" -> {
                    val title = args.optString("title", "Sesi Belajar").trim().ifBlank { "Sesi Belajar" }
                    val subjectName = args.optString("subjectName").trim()
                    val matchedSubject = findSubject(subjectName)
                    val dayOffset = args.optInt("dayOffset", 0).coerceIn(0, 30)
                    val targetDate = LocalDate.now().plusDays(dayOffset.toLong())
                    val startTime = normalizeTimeHHmm(args.optString("startTime", "19:00"))
                    val durMin = args.optInt("durationMinutes", 45).coerceIn(10, 240)
                    val endTime = ScheduleMathUtils.formatTimeHHmm(
                        (ScheduleMathUtils.parseTimeHHmm(startTime) + durMin).coerceAtMost(23 * 60 + 55)
                    )
                    val reason = args.optString("reason", "Disusun oleh Mimo Agent")

                    val item = PlannerItemUi(
                        title = title,
                        type = ScheduleType.STUDY_SESSION,
                        startTime = startTime,
                        endTime = endTime,
                        dayOfWeek = targetDate.dayOfWeek.value,
                        dayOffset = dayOffset,
                        subjectId = matchedSubject?.id,
                        subjectName = matchedSubject?.name ?: subjectName.ifBlank { null },
                        aiReason = reason
                    )
                    AcademicWorkspaceState.scheduleItems.add(item)
                    AcademicDatabaseManager.persistPlannerItem(item)
                    withContext(Dispatchers.IO) {
                        ReminderManager.syncPlannerItemReminder(context, db, item)
                    }
                    Result.success("Jadwal \"$title\" ($startTime–$endTime) masuk ke Planner + Reminder.")
                }

                "compose_study_plan" -> {
                    val itemsArr = args.optJSONArray("items") ?: JSONArray()
                    var addedCount = 0
                    val today = LocalDate.now()
                    val addedItems = mutableListOf<PlannerItemUi>()
                    for (i in 0 until itemsArr.length()) {
                        val obj = itemsArr.optJSONObject(i) ?: continue
                        val title = obj.optString("title", "Sesi Belajar ${i + 1}").trim()
                        val subjectName = obj.optString("subjectName").trim()
                        val matchedSubject = findSubject(subjectName)
                        val dayOffset = obj.optInt("dayOffset", 0).coerceIn(0, 30)
                        val targetDate = today.plusDays(dayOffset.toLong())
                        val startTime = normalizeTimeHHmm(obj.optString("startTime", "19:00"))
                        val durMin = obj.optInt("durationMinutes", 45).coerceIn(15, 240)
                        val endTime = obj.optString("endTime").takeIf { it.isNotBlank() }
                            ?: ScheduleMathUtils.formatTimeHHmm(
                                (ScheduleMathUtils.parseTimeHHmm(startTime) + durMin).coerceAtMost(23 * 60 + 55)
                            )
                        val reason = obj.optString("reason", "Rencana belajar oleh Mimo Agent")

                        val item = PlannerItemUi(
                            title = title,
                            type = ScheduleType.STUDY_SESSION,
                            startTime = startTime,
                            endTime = endTime,
                            dayOfWeek = targetDate.dayOfWeek.value,
                            dayOffset = dayOffset,
                            subjectId = matchedSubject?.id,
                            subjectName = matchedSubject?.name ?: subjectName.ifBlank { null },
                            aiReason = reason
                        )
                        AcademicWorkspaceState.scheduleItems.add(item)
                        AcademicDatabaseManager.persistPlannerItem(item)
                        addedItems.add(item)
                        addedCount++
                    }
                    withContext(Dispatchers.IO) {
                        addedItems.forEach { ReminderManager.syncPlannerItemReminder(context, db, it) }
                    }
                    Result.success("$addedCount sesi belajar berhasil dimasukkan ke Planner + Reminder.")
                }

                "save_flashcards" -> {
                    val deckTitle = args.optString("deckTitle", "Deck Mimo").trim().ifBlank { "Deck Mimo" }
                    val subjectName = args.optString("subjectName", "General Study").trim().ifBlank { "General Study" }
                    val matchedSubject = findSubject(subjectName)
                    val sourceNoteId = args.optString("sourceNoteId").takeIf { it.isNotBlank() }
                    val cardsArr = args.optJSONArray("cards") ?: JSONArray()
                    if (cardsArr.length() == 0) {
                        return@withContext Result.failure(IllegalStateException("Daftar flashcard kosong."))
                    }

                    val existingDeck = AcademicWorkspaceState.flashcardDecks.firstOrNull {
                        it.title.equals(deckTitle, ignoreCase = true)
                    }
                    val deck = existingDeck ?: FlashcardDeckUi(
                        title = deckTitle,
                        description = "Dibuat otomatis oleh Mimo Agent",
                        subjectId = matchedSubject?.id,
                        subjectName = matchedSubject?.name ?: subjectName,
                        sourceNoteId = sourceNoteId
                    ).also { AcademicWorkspaceState.addFlashcardDeck(it) }

                    var saved = 0
                    for (i in 0 until cardsArr.length()) {
                        val c = cardsArr.optJSONObject(i) ?: continue
                        val front = c.optString("front").trim()
                        val back = c.optString("back").trim()
                        val hint = c.optString("hint").trim()
                        if (front.isNotBlank() && back.isNotBlank()) {
                            AcademicWorkspaceState.addFlashcard(
                                FlashcardUi(
                                    deckId = deck.id,
                                    front = front,
                                    back = back,
                                    hint = hint
                                )
                            )
                            saved++
                        }
                    }
                    Result.success("$saved flashcard disimpan ke deck \"${deck.title}\".")
                }

                "create_doc_note" -> {
                    val title = args.optString("title", "Dokumen Mimo").trim().ifBlank { "Dokumen Mimo" }
                    val subjectName = args.optString("subjectName", "General Study").trim().ifBlank { "General Study" }
                    val matchedSubject = findSubject(subjectName)
                    val md = args.optString("markdownContent", "").trim()
                    val html = DocxDocumentCodec.markdownToHtml(md)
                    val timeStr = "Today, " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                    val snippet = md.replace("#", "").replace("*", "").replace("\n", " ").trim().take(90)

                    val note = NoteUiModel(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        subject = matchedSubject?.name ?: subjectName,
                        subjectId = matchedSubject?.id,
                        date = timeStr,
                        snippet = snippet.ifBlank { "Dokumen terstruktur oleh Mimo Agent" },
                        canvasType = NoteCanvasType.DOC_DOCUMENT,
                        paperStyle = PaperStyle.BLANK,
                        documentContent = html,
                        pages = mutableListOf(NotePageData(pageIndex = 0))
                    )
                    AcademicWorkspaceState.notes.add(0, note)
                    AcademicDatabaseManager.persistNote(note, immediate = true)
                    Result.success("Dokumen \"$title\" dibuat dan siap dibuka di Workspace.")
                }

                "update_doc_note" -> {
                    val noteId = args.optString("noteId").trim()
                    val titleQuery = args.optString("titleQuery").trim()
                    val idx = AcademicWorkspaceState.notes.indexOfFirst { it.id == noteId }
                        .takeIf { it >= 0 }
                        ?: AcademicWorkspaceState.notes.indexOfFirst {
                            titleQuery.isNotBlank() && it.title.contains(titleQuery, ignoreCase = true)
                        }
                    if (idx < 0) {
                        Result.failure(IllegalStateException("Catatan dokumen tidak ditemukan."))
                    } else {
                        val old = AcademicWorkspaceState.notes[idx]
                        if (old.canvasType != NoteCanvasType.DOC_DOCUMENT) {
                            Result.failure(IllegalStateException("Catatan \"${old.title}\" bukan tipe Dokumen (.doc). Gunakan create_doc_note untuk membuat dokumen terstruktur baru."))
                        } else {
                            val mode = args.optString("mode", "append").trim().lowercase()
                            val md = args.optString("markdownContent", "").trim()
                            if (md.isBlank()) {
                                Result.failure(IllegalStateException("Konten markdown kosong."))
                            } else {
                                AcademicDatabaseManager.ensureNoteLoaded(old)
                                val (existingSetup, existingBody) = DocPageSetup.extractFromContent(old.documentContent)
                                val additionHtml = DocxDocumentCodec.markdownToHtml(md)
                                val newBody = if (mode == "replace") {
                                    additionHtml
                                } else {
                                    val cleanExisting = if (existingBody.isBlank()) "" else {
                                        if (existingBody.contains("<")) existingBody else DocxDocumentCodec.markdownToHtml(existingBody)
                                    }
                                    if (cleanExisting.isBlank()) additionHtml else "$cleanExisting<hr>$additionHtml"
                                }
                                val packed = DocPageSetup.packWithContent(existingSetup, newBody)
                                val newTitle = args.optString("newTitle").trim().ifBlank { old.title }
                                val snippet = md.replace("#", "").replace("*", "").replace("\n", " ").trim().take(90)
                                val updated = old.copy(
                                    title = newTitle,
                                    documentContent = packed,
                                    snippet = snippet.ifBlank { old.snippet },
                                    isContentLoaded = true
                                )
                                AcademicWorkspaceState.notes[idx] = updated
                                if (AcademicWorkspaceState.activeEditingNote?.id == old.id) {
                                    AcademicWorkspaceState.activeEditingNote = updated
                                }
                                AcademicDatabaseManager.persistNote(updated, immediate = true)
                                val actionWord = if (mode == "replace") "diperbarui" else "ditambahkan konten baru"
                                Result.success("Dokumen \"${updated.title}\" berhasil $actionWord.")
                            }
                        }
                    }
                }

                "organize_note" -> {
                    val noteId = args.optString("noteId").trim()
                    val titleQuery = args.optString("titleQuery").trim()
                    val target = AcademicWorkspaceState.notes.firstOrNull { it.id == noteId }
                        ?: AcademicWorkspaceState.notes.firstOrNull {
                            titleQuery.isNotBlank() && it.title.contains(titleQuery, ignoreCase = true)
                        }
                    if (target == null) {
                        Result.failure(IllegalStateException("Catatan tidak ditemukan."))
                    } else {
                        val newTitle = args.optString("newTitle").trim().ifBlank { target.title }
                        val subjName = args.optString("subjectName").trim()
                        val matchedSubj = if (subjName.isNotBlank()) findSubject(subjName)
                        else AcademicWorkspaceState.subjects.firstOrNull { it.id == target.subjectId }
                        val topicQ = args.optString("topicTitle").trim()
                        val matchedTopic = if (topicQ.isNotBlank()) {
                            AcademicWorkspaceState.topics.firstOrNull { t ->
                                (matchedSubj == null || t.subjectId == matchedSubj.id) &&
                                    t.title.contains(topicQ, ignoreCase = true)
                            }
                        } else {
                            AcademicWorkspaceState.topics.firstOrNull { it.id == target.topicId }
                        }
                        val updated = AcademicWorkspaceState.updateNoteLinkAndTitle(
                            noteId = target.id,
                            newTitle = newTitle,
                            subject = matchedSubj,
                            topic = matchedTopic,
                            folderId = target.folderId
                        )
                        if (updated == null) {
                            Result.failure(IllegalStateException("Gagal memperbarui catatan."))
                        } else {
                            val loc = listOfNotNull(updated.subject, updated.topicName).joinToString(" · ")
                            Result.success("Catatan \"${updated.title}\" dirapikan ($loc).")
                        }
                    }
                }

                "update_topic_status" -> {
                    val topicId = args.optString("topicId").trim()
                    val topicQ = args.optString("topicTitleQuery").trim()
                    val subjName = args.optString("subjectName").trim()
                    val matchedSubj = if (subjName.isNotBlank()) findSubject(subjName) else null
                    val target = AcademicWorkspaceState.topics.firstOrNull { it.id == topicId }
                        ?: AcademicWorkspaceState.topics.firstOrNull { t ->
                            topicQ.isNotBlank() &&
                                (matchedSubj == null || t.subjectId == matchedSubj.id) &&
                                t.title.contains(topicQ, ignoreCase = true)
                        }
                    val statusStr = args.optString("status", "LEARNING").trim().uppercase()
                    val newStatus = TopicStatus.entries.firstOrNull { it.name == statusStr }
                    when {
                        target == null -> Result.failure(IllegalStateException("Topik silabus tidak ditemukan."))
                        newStatus == null -> Result.failure(IllegalStateException("Status topik '$statusStr' tidak valid."))
                        else -> {
                            AcademicWorkspaceState.updateTopicStatus(target.id, newStatus)
                            Result.success("Status topik \"${target.title}\" diubah menjadi ${newStatus.label}.")
                        }
                    }
                }

                "launch_flashcard_review" -> {
                    val deckId = args.optString("deckId").trim()
                    val titleQ = args.optString("deckTitleQuery").trim()
                    val dueOnly = args.optBoolean("dueOnly", true)
                    val deck = AcademicWorkspaceState.flashcardDecks.firstOrNull { it.id == deckId }
                        ?: AcademicWorkspaceState.flashcardDecks.firstOrNull {
                            titleQ.isNotBlank() && it.title.contains(titleQ, ignoreCase = true)
                        }
                    if (deck != null) {
                        MimoFlashcardLaunchBridge.pendingDueOnly = dueOnly
                        MimoFlashcardLaunchBridge.pendingDeckId = deck.id
                    }
                    PracticeHubState.selectedTab = PracticeTab.FLASHCARDS
                    onNavigate?.invoke(Screen.Practice.route)
                    Result.success(
                        if (deck != null) "Membuka latihan Flashcards untuk \"${deck.title}\"."
                        else "Membuka halaman Flashcards."
                    )
                }

                "insert_to_active_note" -> {
                    val md = args.optString("markdownContent", "").trim()
                    if (md.isBlank()) {
                        Result.failure(IllegalStateException("Konten sisipan kosong."))
                    } else if (onInsertToActiveNote == null) {
                        Result.failure(IllegalStateException("Buka catatan dulu untuk menyisipkan ke halaman aktif."))
                    } else {
                        onInsertToActiveNote(md)
                        Result.success("Konten berhasil disisipkan ke catatan aktif.")
                    }
                }

                "open_in_browser" -> {
                    val rawUrl = args.optString("url", "").trim().ifBlank { null }
                    val isPlaceholder = rawUrl != null && (
                        rawUrl.contains("watch?v=example", ignoreCase = true) ||
                            rawUrl.contains("example.com", ignoreCase = true) ||
                            rawUrl.contains("placeholder", ignoreCase = true)
                        )
                    val url = if (isPlaceholder) null else rawUrl
                    val query = args.optString("searchQuery", "").trim().ifBlank { null }
                    val source = args.optString("source", "").trim().ifBlank { null }
                    if (url == null && query == null) {
                        Result.failure(IllegalStateException("URL referensi tidak valid."))
                    } else {
                        val targetUrl = com.lernspace.app.ui.workspace.browser.StudyBrowserState.buildStudyUrl(
                            url = url,
                            searchQuery = query,
                            source = source
                        )
                        com.lernspace.app.ui.workspace.browser.StudyBrowserState.openUrl(
                            targetUrl,
                            openInNewTab = true
                        )
                        onOpenBrowser?.invoke(targetUrl)
                        Result.success("Membuka di Study Browser: $targetUrl")
                    }
                }

                "embed_link_in_note" -> {
                    val url = args.optString("url", "").trim()
                    val title = args.optString("title", "").trim()
                    val snippet = args.optString("snippet", "").trim()
                    if (url.isBlank() || !url.startsWith("http")) {
                        Result.failure(IllegalStateException("URL embed tidak valid."))
                    } else if (onEmbedLinkInNote == null) {
                        Result.failure(IllegalStateException("Buka catatan dulu untuk menempelkan embed link."))
                    } else {
                        onEmbedLinkInNote(url, title, snippet)
                        Result.success("Embedded Link berhasil ditempel ke catatan.")
                    }
                }

                "launch_quiz" -> {
                    val noteIds = args.optJSONArray("noteIds")?.let { arr ->
                        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                    }.orEmpty()
                    val noteTitles = args.optJSONArray("noteTitles")?.let { arr ->
                        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
                    }.orEmpty()

                    val resolvedIds = (noteIds + noteTitles.mapNotNull { t ->
                        AcademicWorkspaceState.notes.firstOrNull { it.title.contains(t, ignoreCase = true) }?.id
                    }).distinct()

                    if (resolvedIds.isNotEmpty()) {
                        MimoQuizLaunchBridge.pendingNoteIds = resolvedIds
                    }
                    PracticeHubState.selectedTab = PracticeTab.QUIZ
                    onNavigate?.invoke(Screen.Practice.route)
                    Result.success("Membuka halaman Quiz.")
                }

                "start_focus_session" -> {
                    val subjectName = args.optString("subjectName").trim()
                    val matchedSubject = findSubject(subjectName) ?: AcademicWorkspaceState.subjects.firstOrNull()
                    val dur = args.optInt("durationMinutes", 25)
                    val preset = when {
                        dur <= 0 -> FocusTimerPreset.STOPWATCH
                        dur <= 18 -> FocusTimerPreset.QUICK_15
                        dur <= 35 -> FocusTimerPreset.POMODORO_25
                        else -> FocusTimerPreset.DEEP_50
                    }
                    AcademicWorkspaceState.startFocusSession(matchedSubject, null, preset)
                    Result.success("Focus Session dimulai (${preset.title}).")
                }

                "open_note" -> {
                    val noteId = args.optString("noteId").trim()
                    val titleQuery = args.optString("titleQuery").trim()
                    val target = AcademicWorkspaceState.notes.firstOrNull { it.id == noteId }
                        ?: AcademicWorkspaceState.notes.firstOrNull {
                            titleQuery.isNotBlank() && it.title.contains(titleQuery, ignoreCase = true)
                        }
                    if (target == null) {
                        Result.failure(IllegalStateException("Catatan tidak ditemukan."))
                    } else {
                        AcademicWorkspaceState.openNoteEditor(target)
                        Result.success("Membuka catatan \"${target.title}\".")
                    }
                }

                else -> Result.failure(IllegalStateException("Aksi '${action.toolName}' tidak didukung."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveStudyPlanConflicts(rawArgs: JSONObject): JSONArray {
        val avoidConflicts = rawArgs.optBoolean("avoidConflicts", true)
        val inputItems = rawArgs.optJSONArray("items") ?: JSONArray()
        val out = JSONArray()
        val today = LocalDate.now()

        // Track newly placed intervals per dayOffset to avoid self-overlap too
        val newlyPlacedByOffset = mutableMapOf<Int, MutableList<Pair<Int, Int>>>()

        for (i in 0 until inputItems.length()) {
            val item = inputItems.optJSONObject(i) ?: continue
            val dayOffset = item.optInt("dayOffset", 0).coerceIn(0, 30)
            val targetDate = today.plusDays(dayOffset.toLong())
            val targetDow = targetDate.dayOfWeek.value
            val durMin = item.optInt("durationMinutes", 45).coerceIn(15, 240)
            var startMin = ScheduleMathUtils.parseTimeHHmm(normalizeTimeHHmm(item.optString("startTime", "19:00")))
            var shifted = false

            val busyIntervals = mutableListOf<Pair<Int, Int>>()
            AcademicWorkspaceState.weeklyClasses
                .filter { it.dayOfWeek == targetDow }
                .forEach {
                    busyIntervals.add(
                        ScheduleMathUtils.parseTimeHHmm(it.startTime) to ScheduleMathUtils.parseTimeHHmm(it.endTime)
                    )
                }
            AcademicWorkspaceState.scheduleItems
                .filter { it.dayOffset == dayOffset }
                .forEach {
                    busyIntervals.add(
                        ScheduleMathUtils.parseTimeHHmm(it.startTime) to ScheduleMathUtils.parseTimeHHmm(it.endTime)
                    )
                }
            newlyPlacedByOffset[dayOffset]?.let { busyIntervals.addAll(it) }

            if (avoidConflicts) {
                var candidate = startMin
                val maxStart = (22 * 60 + 30) - durMin
                while (candidate <= maxStart && busyIntervals.any { (bs, be) -> ScheduleMathUtils.hasOverlap(candidate, candidate + durMin, bs, be) }) {
                    candidate += 15
                    shifted = true
                }
                if (candidate <= maxStart) {
                    startMin = candidate
                }
            }

            val endMin = (startMin + durMin).coerceAtMost(23 * 60 + 55)
            newlyPlacedByOffset.getOrPut(dayOffset) { mutableListOf() }.add(startMin to endMin)

            out.put(
                JSONObject(item.toString()).apply {
                    put("dayOffset", dayOffset)
                    put("startTime", ScheduleMathUtils.formatTimeHHmm(startMin))
                    put("endTime", ScheduleMathUtils.formatTimeHHmm(endMin))
                    put("durationMinutes", durMin)
                    put("shiftedDueToConflict", shifted)
                }
            )
        }
        return out
    }

    private fun findSubject(name: String): com.lernspace.app.ui.learning.SubjectUi? {
        if (name.isBlank()) return null
        return AcademicWorkspaceState.subjects.firstOrNull {
            it.name.equals(name, ignoreCase = true) ||
                it.name.contains(name, ignoreCase = true) ||
                name.contains(it.name, ignoreCase = true)
        }
    }

    private fun normalizeTimeHHmm(raw: String): String {
        val m = Regex("(\\d{1,2})[:.](\\d{2})").find(raw)
        if (m != null) {
            val h = m.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: 19
            val min = m.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
            return String.format(Locale.US, "%02d:%02d", h, min)
        }
        return "19:00"
    }

    private fun formatDayOffsetLabel(dayOffset: Int): String {
        val d = LocalDate.now().plusDays(dayOffset.toLong())
        val locale = Locale("id", "ID")
        val dayName = d.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
        val monthName = d.month.getDisplayName(TextStyle.SHORT, locale)
        return when (dayOffset) {
            0 -> "Hari ini ($dayName, ${d.dayOfMonth} $monthName)"
            1 -> "Besok ($dayName, ${d.dayOfMonth} $monthName)"
            else -> "$dayName, ${d.dayOfMonth} $monthName"
        }
    }

    private fun executeSearchWeb(query: String, type: String, lang: String): String {
        return try {
            when (type) {
                "youtube", "yt" -> searchYouTube(query)
                "wikipedia", "wiki" -> searchWikipedia(query, lang)
                else -> {
                    val webOut = searchDuckDuckGoHtml(query, lang)
                    if (webOut != null) webOut else searchWikipedia(query, lang)
                }
            }
        } catch (e: Exception) {
            "Gagal mencari '$query': ${e.message}"
        }
    }

    private fun httpGetText(urlStr: String, userAgent: String): String {
        val conn = (java.net.URL(urlStr).openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 4000
            readTimeout = 5000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
        }
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            conn.disconnect()
        }
    }

    private fun searchWikipedia(query: String, lang: String): String {
        val host = if (lang == "en") "en.wikipedia.org" else "id.wikipedia.org"
        val encoded = android.net.Uri.encode(query)
        val raw = httpGetText(
            "https://$host/w/api.php?action=query&list=search&srsearch=$encoded&format=json&utf8=1&srlimit=5",
            "LearnspaceApp/1.0"
        )
        val searchArr = JSONObject(raw).optJSONObject("query")?.optJSONArray("search")
        val results = JSONArray()
        if (searchArr != null) {
            for (i in 0 until searchArr.length()) {
                val item = searchArr.optJSONObject(i) ?: continue
                val pageId = item.optLong("pageid", 0L)
                val title = item.optString("title", "")
                val snippet = item.optString("snippet", "").replace(Regex("<[^>]+>"), "").trim()
                if (pageId > 0L && title.isNotBlank()) {
                    results.put(JSONObject().apply {
                        put("title", title)
                        put("url", "https://$host/?curid=$pageId")
                        put("snippet", snippet)
                        put("source", "Wikipedia ($lang)")
                    })
                }
            }
        }
        return if (results.length() == 0) "Tidak ada hasil Wikipedia untuk '$query'." else results.toString()
    }

    private fun searchYouTube(query: String): String {
        val encoded = android.net.Uri.encode(query)
        val html = httpGetText(
            "https://www.youtube.com/results?search_query=$encoded",
            com.lernspace.app.ui.workspace.browser.StudyBrowserState.DESKTOP_USER_AGENT
        )
        val results = JSONArray()
        val seenIds = HashSet<String>()
        val pattern = Regex(""""videoRenderer":\{"videoId":"([a-zA-Z0-9_-]{11})".*?"title":\{"runs":\[\{"text":"([^"\\]*(?:\\.[^"\\]*)*)"""")
        for (match in pattern.findAll(html)) {
            val vid = match.groupValues[1]
            if (!seenIds.add(vid)) continue
            val rawTitle = match.groupValues[2]
                .replace("\\u0026", "&")
                .replace("\\\"", "\"")
                .trim()
            results.put(JSONObject().apply {
                put("title", rawTitle)
                put("url", "https://www.youtube.com/watch?v=$vid")
                put("source", "YouTube")
            })
            if (results.length() >= 6) break
        }
        return if (results.length() == 0) {
            "Tidak menemukan video langsung, gunakan open_in_browser(searchQuery=\"$query\", source=\"youtube\")."
        } else {
            results.toString()
        }
    }

    private fun searchDuckDuckGoHtml(query: String, lang: String): String? {
        val encoded = android.net.Uri.encode(query)
        val kl = if (lang == "en") "us-en" else "id-id"
        val html = httpGetText(
            "https://html.duckduckgo.com/html/?q=$encoded&kl=$kl",
            com.lernspace.app.ui.workspace.browser.StudyBrowserState.DESKTOP_USER_AGENT
        )
        if (html.isBlank()) return null

        val linkRegex = Regex("""<a[^>]*class="result__a"[^>]*href="([^"]+)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        val snipRegex = Regex("""<a[^>]*class="result__snippet"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        val links = linkRegex.findAll(html).toList()
        val snips = snipRegex.findAll(html).toList()

        val results = JSONArray()
        for (i in links.indices) {
            var href = links[i].groupValues[1].replace("&amp;", "&")
            if (href.contains("uddg=")) {
                val extracted = android.net.Uri.parse(
                    if (href.startsWith("//")) "https:$href" else href
                ).getQueryParameter("uddg")
                if (!extracted.isNullOrBlank()) href = extracted
            }
            if (href.startsWith("//")) href = "https:$href"
            if (!href.startsWith("http")) continue
            val title = links[i].groupValues[2].replace(Regex("<[^>]+>"), "").trim()
            val snippet = snips.getOrNull(i)?.groupValues?.get(1)?.replace(Regex("<[^>]+>"), "")?.trim().orEmpty()
            if (title.isNotBlank()) {
                results.put(JSONObject().apply {
                    put("title", title)
                    put("url", href)
                    put("snippet", snippet)
                    put("source", "Web")
                })
            }
            if (results.length() >= 6) break
        }
        return if (results.length() > 0) results.toString() else null
    }
}

object MimoQuizLaunchBridge {
    var pendingNoteIds by mutableStateOf<List<String>?>(null)
}

object MimoFlashcardLaunchBridge {
    var pendingDeckId by mutableStateOf<String?>(null)
    var pendingDueOnly by mutableStateOf(true)
}
