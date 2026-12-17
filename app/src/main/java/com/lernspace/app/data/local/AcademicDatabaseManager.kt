package com.lernspace.app.data.local

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.lernspace.app.core.notifications.ReminderManager
import com.lernspace.app.core.scheduling.PlannerDateUtils
import com.lernspace.app.data.local.entity.*
import com.lernspace.app.data.repository.*
import com.lernspace.app.ui.learning.LearningFolderUi
import com.lernspace.app.ui.learning.SubjectUi
import com.lernspace.app.ui.learning.TopicStatus
import com.lernspace.app.ui.learning.TopicUi
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.AccentTeal
import com.lernspace.app.ui.workspace.document.DocxDocumentCodec
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.ui.workspace.model.NotePageData
import com.lernspace.app.ui.workspace.model.NoteUiModel
import com.lernspace.app.ui.workspace.model.PaperColor
import com.lernspace.app.ui.workspace.model.PaperStyle
import com.lernspace.app.widget.WidgetUpdateHelper
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Central Offline-First Synchronization Engine.
 * Seamlessly bridges the Room Database (SQLite) and local disk storage
 * with the reactive Compose state (AcademicWorkspaceState).
 */
object AcademicDatabaseManager {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var appContext: Context? = null
    private var db: LernspaceDatabase? = null
    private var storageManager: NoteStorageManager? = null
    private val pendingNoteSaves = ConcurrentHashMap<String, Job>()
    private val pendingDirtyPages = ConcurrentHashMap<String, MutableSet<Int>>()
    private val pendingFullSaveNotes = ConcurrentHashMap<String, Boolean>()
    private val _savingNoteIds = MutableStateFlow<Set<String>>(emptySet())
    val savingNoteIds: StateFlow<Set<String>> = _savingNoteIds.asStateFlow()
    private val noteWriteMutexes = ConcurrentHashMap<String, Mutex>()
    private val inFlightNoteLoads = ConcurrentHashMap<String, Deferred<LoadedNoteContent?>>()
    private val loadedNoteLruOrder = LinkedHashSet<String>()
    private const val MAX_LOADED_NOTES_IN_RAM = 4
    private var preloadJob: Job? = null

    fun init(database: LernspaceDatabase, context: Context) {
        appContext = context.applicationContext
        db = database
        storageManager = NoteStorageManager(context)

        scope.launch {
            loadAllFromDatabase()
            appContext?.let { ctx ->
                ReminderManager.reconcileAllActiveReminders(ctx, database)
                ReminderManager.syncAllWeeklyClasses(ctx, database, AcademicWorkspaceState.weeklyClasses.toList())
            }
            notifyWidgetRefresh()
        }
    }

    private fun notifyWidgetRefresh() {
        appContext?.let { WidgetUpdateHelper.requestRefresh(it) }
    }

    /**
     * Fully suspends and reloads all domains into AcademicWorkspaceState.
     * Essential after restoring a backup so the in-memory state is refreshed immediately.
     */
    suspend fun reloadAllFromDatabase() {
        loadAllFromDatabase()
    }

    private suspend fun loadAllFromDatabase() {
        val database = db ?: return

        try {
            val dateFormat = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())

            val snapshot = coroutineScope {
                val foldersDeferred = async {
                    (database.learningFolderDao().getAllFolders().firstOrNull() ?: emptyList()).map { entity ->
                        LearningFolderUi(
                            id = entity.id,
                            name = entity.name,
                            parentFolderId = entity.parentFolderId,
                            subjectId = entity.subjectId,
                            color = if (entity.colorArgb != null) Color(entity.colorArgb.toULong()) else AccentBlue,
                            sortOrder = entity.sortOrder
                        )
                    }
                }

                val subjectsDeferred = async {
                    (database.subjectDao().getAllActiveSubjects().firstOrNull() ?: emptyList()).map { entity ->
                        SubjectUi(
                            id = entity.id,
                            name = entity.name,
                            code = entity.code,
                            description = entity.description ?: "",
                            color = if (entity.colorArgb != null) Color(entity.colorArgb.toULong()) else AccentBlue,
                            folderId = entity.folderId,
                            sortOrder = entity.sortOrder
                        )
                    }
                }

                val topicsDeferred = async {
                    (database.topicDao().getAllActiveTopics().firstOrNull() ?: emptyList()).map { entity ->
                        val status = try {
                            TopicStatus.valueOf(entity.status)
                        } catch (_: Exception) {
                            TopicStatus.NOT_STARTED
                        }
                        TopicUi(
                            id = entity.id,
                            subjectId = entity.subjectId,
                            title = entity.name,
                            description = entity.description ?: "",
                            status = status,
                            targetDate = entity.targetDate,
                            sortOrder = entity.sortOrder
                        )
                    }
                }

                val tasksDeferred = async {
                    (database.taskDao().getAllActiveTasks().firstOrNull() ?: emptyList()).map { entity ->
                        val parsedDate = PlannerDateUtils.parseDueLocalDate(entity.dueDate, entity.dueDayNumber)
                        val normalizedDueDate = parsedDate?.let { PlannerDateUtils.toIsoDateString(it) } ?: (entity.dueDate ?: "")
                        TaskUiModel(
                            id = entity.id,
                            title = entity.title,
                            subjectId = entity.subjectId,
                            subjectName = entity.subjectName,
                            topicId = entity.topicId,
                            topicName = entity.topicName,
                            dueDate = normalizedDueDate,
                            dueDayNumber = parsedDate?.dayOfMonth ?: entity.dueDayNumber,
                            dueTime = entity.dueTime,
                            priority = entity.priority,
                            estimatedMinutes = entity.estimatedMinutes ?: 60,
                            isCompleted = entity.status == "COMPLETED",
                            notes = entity.notes,
                            status = entity.status
                        )
                    }
                }

                val notesDeferred = async {
                    (database.noteDao().getAllActiveNotes().firstOrNull() ?: emptyList()).map { entity ->
                        val wasLegacyWarmCream = entity.paperStyle == "WARM_CREAM"
                        val paperStyle = if (wasLegacyWarmCream) {
                            PaperStyle.RULED
                        } else {
                            try {
                                PaperStyle.valueOf(entity.paperStyle)
                            } catch (_: Exception) {
                                PaperStyle.RULED
                            }
                        }
                        val initialPaperColor = if (wasLegacyWarmCream) PaperColor.WARM_CREAM else PaperColor.SOFT_WHITE
                        val dateFormatted = dateFormat.format(Date(entity.updatedAt))
                        val isDoc = entity.paperStyle == "DOC_DOCUMENT"
                        val cleanSnippet = if (entity.snippet.contains('<') || entity.snippet.contains("<!--LSPAGE")) {
                            val text = DocxDocumentCodec.exportToPlainText(entity.snippet).replace("\n", " ").trim()
                            if (text.isNotBlank()) text.take(120) + (if (text.length > 120) "..." else "") else if (isDoc) "Dokumen Teks Kosong..." else "Catatan kosong..."
                        } else {
                            entity.snippet
                        }

                        NoteUiModel(
                            id = entity.id,
                            title = entity.title,
                            subject = entity.subject,
                            date = dateFormatted,
                            snippet = cleanSnippet,
                            subjectId = entity.subjectId,
                            topicId = entity.topicId,
                            topicName = entity.topicName,
                            folderId = entity.folderId,
                            isScratchpad = entity.isScratchpad,
                            canvasType = when {
                                isDoc -> NoteCanvasType.DOC_DOCUMENT
                                !entity.pdfUri.isNullOrBlank() -> NoteCanvasType.PDF_DOCUMENT
                                entity.isScratchpad -> NoteCanvasType.INFINITE_SCRATCHPAD
                                else -> NoteCanvasType.PAGED_NOTE
                            },
                            paperStyle = paperStyle,
                            paperColor = initialPaperColor,
                            isDarkPaper = false,
                            coverStyle = entity.coverStyle,
                            coverColorArgb = entity.coverColorArgb,
                            pdfUri = entity.pdfUri,
                            pdfTotalPages = entity.pdfTotalPages,
                            pages = mutableListOf(NotePageData(pageIndex = 0)),
                            documentContent = "",
                            isContentLoaded = false
                        )
                    }
                }

                val plannerDeferred = async {
                    (database.calendarEventDao().getPlannerItems().firstOrNull() ?: emptyList()).map { entity ->
                        val schedType = try {
                            ScheduleType.valueOf(entity.eventType)
                        } catch (_: Exception) {
                            ScheduleType.LECTURE
                        }
                        PlannerItemUi(
                            id = entity.id,
                            title = entity.title,
                            type = schedType,
                            startTime = entity.startTime,
                            endTime = entity.endTime,
                            dayOfWeek = entity.dayOfWeek,
                            dayOffset = entity.dayOffset,
                            subjectId = entity.subjectId,
                            subjectName = entity.subjectName,
                            topicId = entity.topicId,
                            topicName = entity.topicName,
                            locationOrRoom = entity.locationOrRoom,
                            isCompleted = entity.isCompleted,
                            aiReason = entity.aiReason
                        )
                    }
                }

                val weeklyDeferred = async {
                    (database.calendarEventDao().getWeeklyClasses().firstOrNull() ?: emptyList()).map { entity ->
                        WeeklyClassUi(
                            id = entity.id,
                            subjectId = entity.subjectId ?: "",
                            subjectName = entity.subjectName ?: "",
                            subjectCode = entity.subjectCode ?: "",
                            dayOfWeek = entity.dayOfWeek,
                            startTime = entity.startTime,
                            endTime = entity.endTime,
                            room = entity.locationOrRoom ?: "",
                            lecturer = entity.lecturer ?: "",
                            type = entity.eventType
                        )
                    }
                }

                val sessionsDeferred = async {
                    val existingSessions = database.studySessionDao().getAllSessions().firstOrNull() ?: emptyList()
                    var totalMins = 0
                    val records = existingSessions.map { entity ->
                        totalMins += entity.durationMinutes
                        FocusSessionRecord(
                            id = entity.id,
                            subjectId = entity.subjectId,
                            subjectName = entity.subjectName,
                            topicId = entity.topicId,
                            topicName = entity.topicName,
                            durationMinutes = entity.durationMinutes,
                            completedAt = entity.completedAt
                        )
                    }
                    records to totalMins
                }

                val decksDeferred = async {
                    database.flashcardDao().getAllDecks().map { entity ->
                        FlashcardDeckUi(
                            id = entity.id,
                            title = entity.title,
                            description = entity.description,
                            subjectId = entity.subjectId,
                            subjectName = entity.subjectName,
                            topicId = entity.topicId,
                            topicName = entity.topicName,
                            sourceNoteId = entity.sourceNoteId,
                            createdAt = entity.createdAt,
                            updatedAt = entity.updatedAt
                        )
                    }
                }

                val cardsDeferred = async {
                    database.flashcardDao().getAllCards().map { entity ->
                        FlashcardUi(
                            id = entity.id,
                            deckId = entity.deckId,
                            front = entity.front,
                            back = entity.back,
                            hint = entity.hint,
                            repetitions = entity.repetitions,
                            intervalDays = entity.intervalDays,
                            easeFactor = entity.easeFactor,
                            nextReviewAt = entity.nextReviewAt,
                            lastReviewedAt = entity.lastReviewedAt,
                            createdAt = entity.createdAt
                        )
                    }
                }

                val noteLinksDeferred = async {
                    database.noteLinkDao().getAllLinksOnce()
                }

                val (sessions, focusMins) = sessionsDeferred.await()
                LoadedSnapshot(
                    learningFolders = foldersDeferred.await(),
                    subjects = subjectsDeferred.await(),
                    topics = topicsDeferred.await(),
                    tasks = tasksDeferred.await(),
                    notes = notesDeferred.await(),
                    noteLinks = noteLinksDeferred.await(),
                    planner = plannerDeferred.await(),
                    weekly = weeklyDeferred.await(),
                    sessions = sessions,
                    totalFocusMins = focusMins,
                    decks = decksDeferred.await(),
                    cards = cardsDeferred.await()
                )
            }

            synchronized(loadedNoteLruOrder) {
                loadedNoteLruOrder.clear()
            }

            withContext(Dispatchers.Main) {
                AcademicWorkspaceState.learningFolders.clear()
                AcademicWorkspaceState.learningFolders.addAll(snapshot.learningFolders)

                AcademicWorkspaceState.subjects.clear()
                AcademicWorkspaceState.subjects.addAll(snapshot.subjects)

                AcademicWorkspaceState.topics.clear()
                AcademicWorkspaceState.topics.addAll(snapshot.topics)

                AcademicWorkspaceState.tasks.clear()
                AcademicWorkspaceState.tasks.addAll(snapshot.tasks)

                AcademicWorkspaceState.notes.clear()
                AcademicWorkspaceState.notes.addAll(snapshot.notes)

                AcademicWorkspaceState.noteLinks.clear()
                AcademicWorkspaceState.noteLinks.addAll(snapshot.noteLinks)

                AcademicWorkspaceState.scheduleItems.clear()
                AcademicWorkspaceState.scheduleItems.addAll(snapshot.planner)

                AcademicWorkspaceState.weeklyClasses.clear()
                AcademicWorkspaceState.weeklyClasses.addAll(snapshot.weekly)

                if (snapshot.sessions.isNotEmpty()) {
                    AcademicWorkspaceState.focusSessionHistory.clear()
                    AcademicWorkspaceState.focusSessionHistory.addAll(snapshot.sessions)
                    AcademicWorkspaceState.totalFocusStudyMinutes = snapshot.totalFocusMins
                }

                AcademicWorkspaceState.flashcardDecks.clear()
                AcademicWorkspaceState.flashcardDecks.addAll(snapshot.decks)

                AcademicWorkspaceState.flashcards.clear()
                AcademicWorkspaceState.flashcards.addAll(snapshot.cards)
            }

            // Background Preload: muat 2 catatan terbaru agar buka catatan terasa instan tanpa boros RAM
            preloadJob?.cancel()
            preloadJob = scope.launch(Dispatchers.IO) {
                for (noteModel in snapshot.notes.take(2)) {
                    if (!isActive) break
                    if (!noteModel.isContentLoaded) {
                        try {
                            ensureNoteLoaded(noteModel)
                        } catch (_: Exception) {}
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("AcademicDatabaseManager", "Error loading data from database", e)
        }
    }

    private data class LoadedSnapshot(
        val learningFolders: List<LearningFolderUi>,
        val subjects: List<SubjectUi>,
        val topics: List<TopicUi>,
        val tasks: List<TaskUiModel>,
        val notes: List<NoteUiModel>,
        val noteLinks: List<NoteLinkEntity> = emptyList(),
        val planner: List<PlannerItemUi>,
        val weekly: List<WeeklyClassUi>,
        val sessions: List<FocusSessionRecord>,
        val totalFocusMins: Int,
        val decks: List<FlashcardDeckUi>,
        val cards: List<FlashcardUi>
    )

    // ── Persistent Operations (Async background writes) ───────────────────────

    fun persistNote(
        note: NoteUiModel,
        immediate: Boolean = false,
        dirtyPageIndices: Set<Int>? = null,
        generateThumbnail: Boolean = true,
        fromCloudSync: Boolean = false
    ) {
        if (!fromCloudSync) {
            com.lernspace.app.core.sync.GoogleDriveSyncManager.markNoteLocallyModified(note.id)
        }
        val database = db ?: return
        val storage = storageManager ?: return

        // Take a thread-safe snapshot of mutable page lists on the calling thread before hopping to IO
        val pagesSnapshot = note.pages.map { page ->
            NotePageData(
                id = page.id,
                pageIndex = page.pageIndex,
                strokes = page.strokes.toMutableList(),
                textBoxes = page.textBoxes.toMutableList(),
                imageElements = page.imageElements.toMutableList(),
                interactiveModules = page.interactiveModules.toMutableList(),
                connectorBindings = page.connectorBindings.toMutableList(),
                strokeAudioTimestamps = page.strokeAudioTimestamps.toMutableMap(),
                isBookmarked = page.isBookmarked,
                label = page.label
            )
        }
        val isDark = note.isDarkPaper
        val isDoc = note.canvasType == NoteCanvasType.DOC_DOCUMENT
        val cleanSnippet = if (isDoc) {
            val text = DocxDocumentCodec.exportToPlainText(note.documentContent).replace("\n", " ").trim()
            if (text.isNotBlank()) text.take(120) + (if (text.length > 120) "..." else "") else "Dokumen Teks Kosong..."
        } else {
            val s = note.snippet
            if (s.contains('<') || s.contains("<!--LSPAGE")) {
                val text = DocxDocumentCodec.exportToPlainText(s).replace("\n", " ").trim()
                if (text.isNotBlank()) text.take(120) + (if (text.length > 120) "..." else "") else "Catatan kosong..."
            } else {
                s
            }
        }
        note.snippet = cleanSnippet

        val entity = NoteEntity(
            id = note.id,
            title = note.title,
            snippet = cleanSnippet,
            subject = note.subject,
            subjectId = note.subjectId,
            topicId = note.topicId,
            topicName = note.topicName,
            folderId = note.folderId,
            isScratchpad = note.isScratchpad,
            paperStyle = if (note.canvasType == NoteCanvasType.DOC_DOCUMENT) "DOC_DOCUMENT" else note.paperStyle.name,
            coverStyle = note.coverStyle,
            coverColorArgb = note.coverColorArgb,
            pdfUri = note.pdfUri,
            pdfTotalPages = note.pdfTotalPages,
            updatedAt = System.currentTimeMillis()
        )

        val shouldSaveContent = note.isContentLoaded
        if (shouldSaveContent) {
            touchLoadedNote(note.id)
        }
        if (dirtyPageIndices == null) {
            pendingFullSaveNotes[note.id] = true
            pendingDirtyPages.remove(note.id)
        } else if (pendingFullSaveNotes[note.id] != true) {
            pendingDirtyPages.computeIfAbsent(note.id) { ConcurrentHashMap.newKeySet() }
                .addAll(dirtyPageIndices)
        }
        pendingNoteSaves.remove(note.id)?.cancel()
        _savingNoteIds.update { it + note.id }
        val mutex = noteWriteMutexes.getOrPut(note.id) { Mutex() }
        val launchedJob = scope.launch(start = CoroutineStart.LAZY) {
            val selfJob = coroutineContext[Job]
            try {
                if (!immediate) {
                    delay(600L)
                }
                mutex.withLock {
                    withContext(NonCancellable) {
                        val isFullSave = pendingFullSaveNotes.remove(note.id) == true
                        val dirtyToWrite = if (isFullSave) {
                            null
                        } else {
                            pendingDirtyPages.remove(note.id)?.toSet()
                        }
                        database.noteDao().insertNote(entity)
                        if (shouldSaveContent) {
                            storage.saveNotePages(
                                note.id,
                                pagesSnapshot,
                                isDark,
                                note.lastOpenedPageIndex,
                                canvasType = note.canvasType.name,
                                documentContent = note.documentContent,
                                paperLineSpacing = note.paperLineSpacing,
                                paperColor = note.paperColor.name,
                                sortOrder = note.sortOrder,
                                dirtyPageIndices = dirtyToWrite,
                                generateThumbnail = generateThumbnail,
                                paperSize = note.paperSize.name,
                                paperOrientation = note.paperOrientation.name
                            )
                        }
                    }
                }
            } finally {
                if (selfJob != null && pendingNoteSaves.remove(note.id, selfJob)) {
                    _savingNoteIds.update { it - note.id }
                }
            }
        }
        pendingNoteSaves[note.id] = launchedJob
        launchedJob.start()
    }

    fun hasPendingSave(noteId: String): Boolean {
        return pendingNoteSaves[noteId]?.isActive == true
    }

    suspend fun awaitPendingSave(noteId: String) {
        pendingNoteSaves[noteId]?.join()
    }

    suspend fun awaitAllPendingSaves() {
        val jobs = pendingNoteSaves.values.toList()
        for (job in jobs) {
            try {
                job.join()
            } catch (_: Exception) {}
        }
    }

    fun flushAllPendingSavesBlocking(timeoutMs: Long = 2_000L) {
        val jobs = pendingNoteSaves.values.filter { it.isActive }
        if (jobs.isEmpty()) return
        runCatching {
            runBlocking {
                withTimeoutOrNull(timeoutMs) {
                    jobs.forEach { job ->
                        runCatching { job.join() }
                    }
                }
            }
        }
    }

    fun loadPagesForNote(noteId: String): List<NotePageData>? {
        return storageManager?.loadNotePages(noteId)
    }

    fun loadNoteContent(noteId: String): com.lernspace.app.data.local.LoadedNoteContent? {
        return storageManager?.loadNoteWithMeta(noteId)
    }

    suspend fun loadNoteContentAsync(noteId: String): LoadedNoteContent? {
        val storage = storageManager ?: return null
        val existing = inFlightNoteLoads[noteId]
        if (existing != null && existing.isActive) {
            return existing.await()
        }
        val deferred = scope.async(Dispatchers.IO) {
            try {
                storage.loadNoteWithMeta(noteId)
            } finally {
                inFlightNoteLoads.remove(noteId)
            }
        }
        val prev = inFlightNoteLoads.putIfAbsent(noteId, deferred)
        return if (prev != null && prev.isActive) {
            deferred.cancel()
            prev.await()
        } else {
            deferred.await()
        }
    }

    private fun touchLoadedNote(noteId: String) {
        synchronized(loadedNoteLruOrder) {
            loadedNoteLruOrder.remove(noteId)
            loadedNoteLruOrder.add(noteId)
        }
    }

    fun evictExcessLoadedNotes(protectedIds: Set<String> = emptySet()) {
        val toEvict = synchronized(loadedNoteLruOrder) {
            if (loadedNoteLruOrder.size <= MAX_LOADED_NOTES_IN_RAM) {
                emptyList()
            } else {
                val activeId = AcademicWorkspaceState.activeEditingNote?.id
                val candidates = mutableListOf<String>()
                val iterator = loadedNoteLruOrder.iterator()
                while (iterator.hasNext() && loadedNoteLruOrder.size - candidates.size > MAX_LOADED_NOTES_IN_RAM) {
                    val id = iterator.next()
                    if (id != activeId && id !in protectedIds && !hasPendingSave(id)) {
                        candidates.add(id)
                    }
                }
                candidates.forEach { loadedNoteLruOrder.remove(it) }
                candidates
            }
        }
        if (toEvict.isEmpty()) return
        scope.launch(Dispatchers.Main) {
            val activeId = AcademicWorkspaceState.activeEditingNote?.id
            for (evictId in toEvict) {
                if (evictId == activeId || hasPendingSave(evictId)) continue
                val note = AcademicWorkspaceState.notes.firstOrNull { it.id == evictId } ?: continue
                if (note.isContentLoaded) {
                    note.pages.clear()
                    note.pages.add(NotePageData(pageIndex = 0))
                    note.documentContent = ""
                    note.isContentLoaded = false
                }
            }
        }
    }

    suspend fun ensureNoteLoaded(note: NoteUiModel) {
        if (note.isContentLoaded || hasPendingSave(note.id)) {
            note.isContentLoaded = true
            touchLoadedNote(note.id)
            return
        }
        awaitPendingSave(note.id)
        val diskContent = loadNoteContentAsync(note.id)
        withContext(Dispatchers.Main) {
            if (!note.isContentLoaded && diskContent != null) {
                note.isDarkPaper = diskContent.isDarkPaper
                note.paperLineSpacing = diskContent.paperLineSpacing
                note.sortOrder = diskContent.sortOrder
                diskContent.paperColor?.let { rawColor ->
                    try {
                        note.paperColor = PaperColor.valueOf(rawColor)
                    } catch (_: Exception) {}
                }
                if (diskContent.documentContent != null) {
                    note.documentContent = diskContent.documentContent
                }
                if (diskContent.pages.isNotEmpty()) {
                    note.pages.clear()
                    note.pages.addAll(diskContent.pages)
                    if (diskContent.lastOpenedPageIndex in 0 until note.pages.size) {
                        note.lastOpenedPageIndex = diskContent.lastOpenedPageIndex
                    }
                }
            }
            note.isContentLoaded = true
        }
        touchLoadedNote(note.id)
        evictExcessLoadedNotes(protectedIds = setOf(note.id))
    }

    fun deleteNote(noteId: String) {
        pendingNoteSaves.remove(noteId)?.cancel()
        synchronized(loadedNoteLruOrder) {
            loadedNoteLruOrder.remove(noteId)
        }
        val database = db ?: return
        val storage = storageManager ?: return

        scope.launch {
            database.noteDao().deleteNoteById(noteId)
            storage.deleteNoteStorage(noteId)
            notifyWidgetRefresh()
        }
    }

    fun persistTask(task: TaskUiModel) {
        val database = db ?: return
        scope.launch {
            val parsedDate = PlannerDateUtils.parseDueLocalDate(task.dueDate, task.dueDayNumber)
            val normalizedIsoDate = parsedDate?.let { PlannerDateUtils.toIsoDateString(it) } ?: task.dueDate
            val dueAtMillis = parsedDate?.let { PlannerDateUtils.computeDueAtEpochMillis(it, task.dueTime) }
            val resolvedStatus = if (task.isCompleted) "COMPLETED" else task.status.ifBlank { "TODO" }
            val entity = TaskEntity(
                id = task.id,
                title = task.title,
                subjectId = task.subjectId,
                topicId = task.topicId,
                subjectName = task.subjectName,
                topicName = task.topicName,
                status = resolvedStatus,
                priority = task.priority,
                dueDate = normalizedIsoDate,
                dueTime = task.dueTime,
                dueDayNumber = parsedDate?.dayOfMonth ?: task.dueDayNumber,
                dueAt = dueAtMillis,
                estimatedMinutes = task.estimatedMinutes,
                notes = task.notes,
                completedAt = if (resolvedStatus == "COMPLETED") System.currentTimeMillis() else null,
                updatedAt = System.currentTimeMillis()
            )
            database.taskDao().insertTask(entity)
            appContext?.let { ReminderManager.syncTaskReminder(it, database, task.copy(dueDate = normalizedIsoDate, status = resolvedStatus)) }
            notifyWidgetRefresh()
        }
    }

    fun updateTaskStatus(taskId: String, status: String) {
        val database = db ?: return
        scope.launch {
            val normalized = status.uppercase()
            val isCompleted = normalized == "COMPLETED"
            database.taskDao().updateStatus(
                id = taskId,
                status = normalized,
                completedAt = if (isCompleted) System.currentTimeMillis() else null,
                updatedAt = System.currentTimeMillis()
            )
            appContext?.let { ctx ->
                if (normalized == "COMPLETED" || normalized == "CANCELLED") {
                    ReminderManager.cancelRemindersForTarget(ctx, database, taskId)
                } else {
                    database.taskDao().getTaskById(taskId)?.let { entity ->
                        val uiModel = TaskUiModel(
                            id = entity.id,
                            title = entity.title,
                            subjectId = entity.subjectId,
                            subjectName = entity.subjectName,
                            topicId = entity.topicId,
                            topicName = entity.topicName,
                            dueDate = entity.dueDate ?: "",
                            dueDayNumber = entity.dueDayNumber,
                            dueTime = entity.dueTime,
                            priority = entity.priority,
                            estimatedMinutes = entity.estimatedMinutes ?: 60,
                            isCompleted = false,
                            notes = entity.notes,
                            status = normalized
                        )
                        ReminderManager.syncTaskReminder(ctx, database, uiModel)
                    }
                }
            }
            notifyWidgetRefresh()
        }
    }

    fun updateTaskCompletion(taskId: String, isCompleted: Boolean) {
        updateTaskStatus(taskId, if (isCompleted) "COMPLETED" else "TODO")
    }

    fun deleteTask(taskId: String) {
        val database = db ?: return
        scope.launch {
            appContext?.let { ReminderManager.cancelRemindersForTarget(it, database, taskId) }
            database.taskDao().deleteTaskById(taskId)
            notifyWidgetRefresh()
        }
    }

    fun deleteSubject(subjectId: String) {
        val database = db ?: return
        scope.launch {
            database.subjectDao().deleteSubjectById(subjectId)
            database.topicDao().deleteTopicsForSubject(subjectId)
        }
    }

    fun deleteTopic(topicId: String) {
        val database = db ?: return
        scope.launch {
            database.topicDao().deleteTopicById(topicId)
        }
    }

    fun persistTopic(topic: TopicUi) {
        val database = db ?: return
        scope.launch {
            val entity = TopicEntity(
                id = topic.id,
                subjectId = topic.subjectId,
                name = topic.title,
                description = topic.description,
                status = topic.status.name,
                targetDate = topic.targetDate,
                sortOrder = topic.sortOrder,
                updatedAt = System.currentTimeMillis()
            )
            database.topicDao().insertTopic(entity)
        }
    }

    fun persistTopicsOrder(topicsList: List<TopicUi>) {
        val database = db ?: return
        val snapshot = topicsList.toList()
        scope.launch {
            val now = System.currentTimeMillis()
            val entities = snapshot.map { topic ->
                TopicEntity(
                    id = topic.id,
                    subjectId = topic.subjectId,
                    name = topic.title,
                    description = topic.description,
                    status = topic.status.name,
                    targetDate = topic.targetDate,
                    sortOrder = topic.sortOrder,
                    updatedAt = now
                )
            }
            database.topicDao().insertTopics(entities)
        }
    }

    fun persistSubject(subject: SubjectUi) {
        val database = db ?: return
        scope.launch {
            val entity = SubjectEntity(
                id = subject.id,
                name = subject.name,
                code = subject.code,
                description = subject.description,
                colorArgb = subject.color.value.toLong(),
                folderId = subject.folderId,
                sortOrder = subject.sortOrder,
                updatedAt = System.currentTimeMillis()
            )
            database.subjectDao().insertSubject(entity)
        }
    }

    fun persistSubjectsOrder(subjectsList: List<SubjectUi>) {
        val database = db ?: return
        val snapshot = subjectsList.toList()
        scope.launch {
            val now = System.currentTimeMillis()
            val entities = snapshot.map { subject ->
                SubjectEntity(
                    id = subject.id,
                    name = subject.name,
                    code = subject.code,
                    description = subject.description,
                    colorArgb = subject.color.value.toLong(),
                    folderId = subject.folderId,
                    sortOrder = subject.sortOrder,
                    updatedAt = now
                )
            }
            database.subjectDao().insertSubjects(entities)
        }
    }

    fun persistLearningFolder(folder: LearningFolderUi) {
        val database = db ?: return
        scope.launch {
            val entity = LearningFolderEntity(
                id = folder.id,
                name = folder.name,
                parentFolderId = folder.parentFolderId,
                subjectId = folder.subjectId,
                colorArgb = folder.color.value.toLong(),
                sortOrder = folder.sortOrder,
                updatedAt = System.currentTimeMillis()
            )
            database.learningFolderDao().insertFolder(entity)
        }
    }

    fun persistLearningFoldersOrder(foldersList: List<LearningFolderUi>) {
        val database = db ?: return
        val snapshot = foldersList.toList()
        scope.launch {
            val now = System.currentTimeMillis()
            val entities = snapshot.map { folder ->
                LearningFolderEntity(
                    id = folder.id,
                    name = folder.name,
                    parentFolderId = folder.parentFolderId,
                    subjectId = folder.subjectId,
                    colorArgb = folder.color.value.toLong(),
                    sortOrder = folder.sortOrder,
                    updatedAt = now
                )
            }
            database.learningFolderDao().insertFolders(entities)
        }
    }

    fun deleteLearningFolder(folderId: String, reparentToParentId: String?) {
        val database = db ?: return
        scope.launch {
            database.learningFolderDao().reparentChildFolders(folderId, reparentToParentId)
            database.learningFolderDao().reparentSubjectsInFolder(folderId, reparentToParentId)
            database.learningFolderDao().reparentNotesInFolder(folderId, reparentToParentId)
            database.learningFolderDao().deleteFolderById(folderId)
        }
    }

    fun persistPlannerItem(item: PlannerItemUi) {
        val database = db ?: return
        scope.launch {
            val entity = CalendarEventEntity(
                id = item.id,
                title = item.title,
                eventType = item.type.name,
                startTime = item.startTime,
                endTime = item.endTime,
                dayOfWeek = item.dayOfWeek,
                dayOffset = item.dayOffset,
                subjectId = item.subjectId,
                subjectName = item.subjectName,
                topicId = item.topicId,
                topicName = item.topicName,
                locationOrRoom = item.locationOrRoom,
                isWeeklyClass = false,
                isCompleted = item.isCompleted,
                aiReason = item.aiReason
            )
            database.calendarEventDao().insertEvent(entity)
            appContext?.let { ReminderManager.syncPlannerItemReminder(it, database, item) }
            notifyWidgetRefresh()
        }
    }

    fun persistWeeklyClass(wClass: WeeklyClassUi, subject: SubjectUi? = null) {
        val database = db ?: return
        scope.launch {
            try {
                if (subject != null) {
                    val existing = database.subjectDao().getSubjectById(subject.id)
                    if (existing == null) {
                        val subEntity = SubjectEntity(
                            id = subject.id,
                            name = subject.name,
                            code = subject.code,
                            description = subject.description,
                            colorArgb = subject.color.value.toLong(),
                            updatedAt = System.currentTimeMillis()
                        )
                        database.subjectDao().insertSubject(subEntity)
                    }
                }
                val entity = CalendarEventEntity(
                    id = wClass.id,
                    title = "${wClass.subjectName}: ${wClass.type}",
                    eventType = wClass.type,
                    startTime = wClass.startTime,
                    endTime = wClass.endTime,
                    dayOfWeek = wClass.dayOfWeek,
                    subjectId = wClass.subjectId,
                    subjectName = wClass.subjectName,
                    subjectCode = wClass.subjectCode,
                    locationOrRoom = wClass.room,
                    lecturer = wClass.lecturer,
                    isWeeklyClass = true
                )
                database.calendarEventDao().insertEvent(entity)
                appContext?.let { ReminderManager.syncWeeklyClassReminder(it, database, wClass) }
            } catch (e: Exception) {
                android.util.Log.e("AcademicDbManager", "Error persisting weekly class: ${e.message}", e)
            }
        }
    }

    fun importWeeklyClassesBatch(
        newSubjects: List<SubjectUi>,
        newClasses: List<WeeklyClassUi>
    ) {
        val database = db ?: return
        scope.launch {
            try {
                // 1. Insert all new subjects FIRST in database
                if (newSubjects.isNotEmpty()) {
                    val subjectEntities = newSubjects.map { subject ->
                        SubjectEntity(
                            id = subject.id,
                            name = subject.name,
                            code = subject.code,
                            description = subject.description,
                            colorArgb = subject.color.value.toLong(),
                            updatedAt = System.currentTimeMillis()
                        )
                    }
                    database.subjectDao().insertSubjects(subjectEntities)
                }

                // 2. Insert all weekly classes SECOND
                if (newClasses.isNotEmpty()) {
                    val classEntities = newClasses.map { wClass ->
                        CalendarEventEntity(
                            id = wClass.id,
                            title = "${wClass.subjectName}: ${wClass.type}",
                            eventType = wClass.type,
                            startTime = wClass.startTime,
                            endTime = wClass.endTime,
                            dayOfWeek = wClass.dayOfWeek,
                            dayOffset = -1,
                            subjectId = wClass.subjectId,
                            subjectName = wClass.subjectName,
                            subjectCode = wClass.subjectCode,
                            locationOrRoom = wClass.room,
                            lecturer = wClass.lecturer,
                            isWeeklyClass = true,
                            isCompleted = false
                        )
                    }
                    database.calendarEventDao().insertEvents(classEntities)
                    appContext?.let { ReminderManager.syncAllWeeklyClasses(it, database, newClasses) }
                }
            } catch (e: Exception) {
                android.util.Log.e("AcademicDbManager", "Failed to import weekly classes batch: ${e.message}", e)
            }
        }
    }

    fun deleteCalendarEvent(id: String) {
        val database = db ?: return
        scope.launch {
            appContext?.let { ReminderManager.cancelRemindersForTarget(it, database, id) }
            database.calendarEventDao().deleteEventById(id)
            notifyWidgetRefresh()
        }
    }

    fun persistFocusSession(record: FocusSessionRecord) {
        val database = db ?: return
        scope.launch {
            val entity = StudySessionEntity(
                id = record.id,
                title = record.topicName ?: "Focus Session",
                subjectId = record.subjectId,
                subjectName = record.subjectName,
                topicId = record.topicId,
                topicName = record.topicName,
                durationMinutes = record.durationMinutes,
                completedAt = record.completedAt,
                timestamp = System.currentTimeMillis()
            )
            database.studySessionDao().insertSession(entity)
        }
    }

    fun persistFlashcardDeck(deck: FlashcardDeckUi) {
        val database = db ?: return
        scope.launch {
            database.flashcardDao().insertDeck(
                FlashcardDeckEntity(
                    id = deck.id,
                    title = deck.title,
                    description = deck.description,
                    subjectId = deck.subjectId,
                    subjectName = deck.subjectName,
                    topicId = deck.topicId,
                    topicName = deck.topicName,
                    sourceNoteId = deck.sourceNoteId,
                    createdAt = deck.createdAt,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteFlashcardDeck(deckId: String) {
        val database = db ?: return
        scope.launch {
            database.flashcardDao().deleteDeckById(deckId)
        }
    }

    fun persistFlashcard(card: FlashcardUi) {
        val database = db ?: return
        scope.launch {
            database.flashcardDao().insertCard(
                FlashcardEntity(
                    id = card.id,
                    deckId = card.deckId,
                    front = card.front,
                    back = card.back,
                    hint = card.hint,
                    repetitions = card.repetitions,
                    intervalDays = card.intervalDays,
                    easeFactor = card.easeFactor,
                    nextReviewAt = card.nextReviewAt,
                    lastReviewedAt = card.lastReviewedAt,
                    createdAt = card.createdAt
                )
            )
            notifyWidgetRefresh()
        }
    }

    fun deleteFlashcard(cardId: String) {
        val database = db ?: return
        scope.launch {
            database.flashcardDao().deleteCardById(cardId)
            notifyWidgetRefresh()
        }
    }

    // ── Second Brain: Note-to-Note Links & Graph-RAG Context ─────────────────

    fun addNoteLink(
        sourceNoteId: String,
        targetNoteId: String,
        relationType: NoteLinkRelationType = NoteLinkRelationType.RELATED
    ) {
        if (sourceNoteId == targetNoteId) return
        val existingIdx = AcademicWorkspaceState.noteLinks.indexOfFirst {
            it.sourceNoteId == sourceNoteId && it.targetNoteId == targetNoteId
        }
        val link = if (existingIdx != -1) {
            AcademicWorkspaceState.noteLinks[existingIdx].copy(relationType = relationType.name)
        } else {
            NoteLinkEntity(
                sourceNoteId = sourceNoteId,
                targetNoteId = targetNoteId,
                relationType = relationType.name
            )
        }
        if (existingIdx != -1) {
            AcademicWorkspaceState.noteLinks[existingIdx] = link
        } else {
            AcademicWorkspaceState.noteLinks.add(0, link)
        }
        val database = db ?: return
        scope.launch {
            database.noteLinkDao().insertLink(link)
        }
    }

    fun removeNoteLink(linkId: String) {
        AcademicWorkspaceState.noteLinks.removeAll { it.id == linkId }
        val database = db ?: return
        scope.launch {
            database.noteLinkDao().deleteLinkById(linkId)
        }
    }

    /**
     * Builds a concise Graph-RAG context string from 1-hop connected notes (both outgoing and backlinks).
     * Reads local text/documents/transcripts/OCR cache first, and automatically scans up to 2 uncached
     * canvas/handwritten/PDF pages on demand (persisting to NotePageOcrCache for 0-token reuse).
     */
    suspend fun buildLinkedNotesContext(
        context: Context,
        noteId: String,
        maxNeighbors: Int = 5
    ): String {
        val links = AcademicWorkspaceState.noteLinks.filter {
            it.sourceNoteId == noteId || it.targetNoteId == noteId
        }
        if (links.isEmpty()) return ""

        val notesById = AcademicWorkspaceState.notes.associateBy { it.id }
        var autoScannedCount = 0
        val maxAutoScans = 1
        var strokeRenderer: androidx.ink.rendering.android.canvas.CanvasStrokeRenderer? = null

        val entries = links.take(maxNeighbors).mapNotNull { link ->
            val isOutgoing = link.sourceNoteId == noteId
            val neighborId = if (isOutgoing) link.targetNoteId else link.sourceNoteId
            val neighbor = notesById[neighborId] ?: return@mapNotNull null
            val rel = NoteLinkRelationType.fromString(link.relationType)
            val directionLabel = if (isOutgoing) {
                "Terhubung ke (${rel.label})"
            } else {
                "Direferensikan oleh (${rel.label})"
            }

            val (excerpt, totalPages) = withContext(Dispatchers.IO) {
                val (localDigest, sources) = com.lernspace.app.core.ai.agent.NotePageOcrCache
                    .buildLocalNoteTextDigest(context, neighbor, maxChars = 900)
                val pages = if (neighbor.isContentLoaded && neighbor.pages.isNotEmpty()) {
                    neighbor.pages
                } else {
                    storageManager?.loadNotePages(neighbor.id)
                        ?: NoteStorageManager(context).loadNotePages(neighbor.id)
                        ?: neighbor.pages
                }
                val pageCount = pages.size.coerceAtLeast(1)

                val hasRichContent = sources.any { it != "Cuplikan" }
                if (hasRichContent) {
                    return@withContext localDigest.take(900) to pageCount
                }

                // No cached text/OCR yet — if this is a canvas/handwritten/PDF note, scan 1st non-empty page on demand
                val isPdf = neighbor.canvasType == NoteCanvasType.PDF_DOCUMENT && !neighbor.pdfUri.isNullOrBlank()
                val firstContentIdx = pages.indexOfFirst { page ->
                    isPdf || page.strokes.isNotEmpty() || page.imageElements.isNotEmpty() || page.textBoxes.isNotEmpty()
                }

                if (firstContentIdx != -1 && autoScannedCount < maxAutoScans) {
                    val targetPage = pages[firstContentIdx]
                    val inkSig = com.lernspace.app.core.ai.HandwrittenNoteRecognizer.computeInkSignature(targetPage.strokes)
                    val cached = com.lernspace.app.core.ai.agent.NotePageOcrCache
                        .getCachedPageOcr(context, neighbor.id, targetPage.id, inkSig)
                    if (!cached.isNullOrBlank()) {
                        return@withContext "[Hal ${firstContentIdx + 1}]: ${cached.take(850)}" to pageCount
                    }

                    if (strokeRenderer == null) {
                        strokeRenderer = withContext(Dispatchers.Main) {
                            androidx.ink.rendering.android.canvas.CanvasStrokeRenderer.create()
                        }
                    }
                    val bmp = com.lernspace.app.ui.workspace.ai.PageCaptureHelper.captureStoredPageBitmap(
                        context = context,
                        note = neighbor,
                        pageIdx = firstContentIdx,
                        page = targetPage,
                        strokeRenderer = strokeRenderer,
                        targetWidth = 768
                    )
                    if (bmp != null) {
                        autoScannedCount++
                        val textOut = try {
                            val cloudRes = com.lernspace.app.core.ai.GeminiApiClient.generateTextFromImages(
                                systemPrompt = "Ekstrak dan transkripsikan seluruh isi halaman catatan belajar ini secara akurat (tulisan tangan, rumus Matematika/Kimia/Fisika, dan keterangan diagram) ke teks ringkas dalam Bahasa Indonesia.",
                                userPrompt = "Catat isi halaman ${firstContentIdx + 1} dari \"${neighbor.title}\" (${neighbor.subject}).",
                                imageBitmaps = listOf(bmp),
                                jpegQuality = 72,
                                readTimeoutMs = 20_000,
                                retryOnRateLimit = false
                            )
                            val cloudText = cloudRes.getOrNull()?.trim().orEmpty()
                            if (cloudText.isNotBlank() && !com.lernspace.app.core.ai.agent.NotePageOcrCache.isInvalidOcrText(cloudText)) {
                                cloudText
                            } else {
                                com.lernspace.app.core.ai.HandwrittenNoteRecognizer.recognizeSinglePageOnDevice(targetPage, bmp)
                            }
                        } finally {
                            if (!bmp.isRecycled) bmp.recycle()
                        }
                        if (textOut.isNotBlank() && !com.lernspace.app.core.ai.agent.NotePageOcrCache.isInvalidOcrText(textOut)) {
                            com.lernspace.app.core.ai.agent.NotePageOcrCache.savePageOcr(
                                context, neighbor.id, targetPage.id, inkSig, textOut
                            )
                            return@withContext "[Hal ${firstContentIdx + 1} (Hasil Scan Kanvas)]: ${textOut.take(850)}" to pageCount
                        }
                    }
                }

                val fallback = when {
                    neighbor.snippet.isNotBlank() -> neighbor.snippet.take(300)
                    else -> "(Catatan kanvas / tulisan tangan — belum di-scan, gunakan tool scan_note_pages jika perlu membaca detailnya)"
                }
                fallback to pageCount
            }

            buildString {
                append("• [").append(directionLabel).append("] ")
                append(neighbor.title)
                if (neighbor.subject.isNotBlank()) append(" (${neighbor.subject})")
                append(" [noteId: ").append(neighbor.id).append(", totalHal: ").append(totalPages).append("]")
                append("\n  Ringkasan/Isi:\n  ").append(excerpt.replace("\n", "\n  "))
            }
        }

        if (entries.isEmpty()) return ""
        return buildString {
            append("[SECOND BRAIN - CATATAN TERHUBUNG (1-HOP)]\n")
            entries.forEach { append(it).append("\n") }
        }.trim()
    }

    /**
     * Wipes all data from Room tables and local disk files, resetting state to clean empty.
     */
    fun clearAllData(context: Context) {
        val database = db ?: return
        scope.launch {
            database.clearAllTables()
            storageManager?.clearAllFiles()
            withContext(Dispatchers.Main) {
                AcademicWorkspaceState.subjects.clear()
                AcademicWorkspaceState.topics.clear()
                AcademicWorkspaceState.tasks.clear()
                AcademicWorkspaceState.notes.clear()
                AcademicWorkspaceState.noteLinks.clear()
                AcademicWorkspaceState.scheduleItems.clear()
                AcademicWorkspaceState.weeklyClasses.clear()
                AcademicWorkspaceState.focusSessionHistory.clear()
                AcademicWorkspaceState.totalFocusStudyMinutes = 0
                AcademicWorkspaceState.flashcardDecks.clear()
                AcademicWorkspaceState.flashcards.clear()
            }
        }
    }
}
