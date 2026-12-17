package com.lernspace.app.data.repository

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.ui.learning.LearningFolderUi
import com.lernspace.app.ui.learning.SubjectUi
import com.lernspace.app.ui.learning.TopicStatus
import com.lernspace.app.ui.learning.TopicUi
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.AccentTeal
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.ui.workspace.model.NoteUiModel
import com.lernspace.app.ui.workspace.model.PaperColor
import com.lernspace.app.ui.workspace.model.PaperStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Shared in-memory single source of truth for Academic Syllabus and Workspace Notes.
 * Connects Subjects, Syllabus Topics, and Interactive Note Canvas seamlessly.
 */
object AcademicWorkspaceState {

    /** Global active note being edited fullscreen across the entire tablet display */
    var activeEditingNote by mutableStateOf<NoteUiModel?>(null)

    /** Global search overlay state */
    var isGlobalSearchOpen by mutableStateOf(false)

    /** Cross-module navigation targets */
    var selectedLearningSubjectId by mutableStateOf<String?>(null)
    var selectedPlannerTab by mutableIntStateOf(0)

    fun openNoteEditor(note: NoteUiModel) {
        activeEditingNote = note
    }

    fun closeNoteEditor() {
        val closingNote = activeEditingNote
        activeEditingNote = null
        closingNote?.let {
            com.lernspace.app.data.local.AcademicDatabaseManager.persistNote(it, immediate = true)
            com.lernspace.app.data.local.AcademicDatabaseManager.evictExcessLoadedNotes()
            com.lernspace.app.core.sync.GoogleDriveSyncManager.scheduleBackgroundSync(
                delayMs = 800L,
                bypassCooldown = true
            )
        }
    }

    val learningFolders = mutableStateListOf<LearningFolderUi>()

    val subjects = mutableStateListOf<SubjectUi>()

    val topics = mutableStateListOf<TopicUi>()

    val notes = mutableStateListOf<NoteUiModel>()

    val noteLinks = mutableStateListOf<com.lernspace.app.data.local.entity.NoteLinkEntity>()

    // Helper queries
    fun getNotesForTopic(topicId: String): List<NoteUiModel> {
        return notes.filter { it.topicId == topicId }
    }

    fun getNotesForSubject(subjectId: String): List<NoteUiModel> {
        return notes.filter { it.subjectId == subjectId }
    }

    fun getScratchpads(): List<NoteUiModel> {
        return notes.filter { it.isScratchpad }
    }

    fun createNoteForTopic(
        subject: SubjectUi,
        topic: TopicUi,
        paperStyle: PaperStyle = AppSettingsManager.defaultPaperStyle,
        paperColor: PaperColor = AppSettingsManager.defaultPaperColor,
        canvasType: NoteCanvasType = NoteCanvasType.PAGED_NOTE,
        isDarkPaper: Boolean = false,
        customTitle: String? = null
    ): NoteUiModel {
        val finalTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() } ?: topic.title
        val newNote = NoteUiModel(
            id = UUID.randomUUID().toString(),
            title = finalTitle,
            subject = subject.name,
            date = "Today, " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date()),
            snippet = "Catatan ${paperStyle.displayName} untuk ${topic.title}...",
            subjectId = subject.id,
            topicId = topic.id,
            topicName = topic.title,
            canvasType = canvasType,
            paperStyle = paperStyle,
            paperColor = paperColor,
            isDarkPaper = isDarkPaper,
            isScratchpad = (canvasType == NoteCanvasType.INFINITE_SCRATCHPAD)
        )
        notes.add(0, newNote)
        com.lernspace.app.data.local.AcademicDatabaseManager.persistNote(newNote)
        return newNote
    }

    fun updateNoteLinkAndTitle(
        noteId: String,
        newTitle: String,
        subject: SubjectUi?,
        topic: TopicUi?,
        folderId: String? = null
    ): NoteUiModel? {
        val idx = notes.indexOfFirst { it.id == noteId }
        if (idx == -1) return null
        val old = notes[idx]
        val isScratch = old.canvasType == NoteCanvasType.INFINITE_SCRATCHPAD
        val updated = old.copy(
            title = newTitle.trim().ifBlank { old.title },
            subject = subject?.name ?: if (isScratch) "Quick Scratchpad" else "General Study",
            subjectId = subject?.id,
            topicId = if (subject != null) topic?.id else null,
            topicName = if (subject != null) topic?.title else null,
            folderId = if (topic == null) folderId else null,
            isScratchpad = isScratch
        )
        notes[idx] = updated
        if (activeEditingNote?.id == noteId) {
            activeEditingNote = updated
        }
        com.lernspace.app.data.local.AcademicDatabaseManager.persistNote(updated, immediate = true)
        return updated
    }

    fun createScratchpad(
        title: String = "Untitled Scratchpad",
        paperStyle: PaperStyle = AppSettingsManager.defaultPaperStyle,
        paperColor: PaperColor = AppSettingsManager.defaultPaperColor
    ): NoteUiModel {
        val newNote = NoteUiModel(
            id = UUID.randomUUID().toString(),
            title = title,
            subject = "Quick Scratchpad",
            date = "Just now",
            snippet = "Freeform scratchpad for quick formulas, thoughts, or whiteboard sketch...",
            paperStyle = paperStyle,
            paperColor = paperColor,
            isScratchpad = true
        )
        notes.add(0, newNote)
        com.lernspace.app.data.local.AcademicDatabaseManager.persistNote(newNote)
        return newNote
    }

    fun updateTopicStatus(topicId: String, newStatus: TopicStatus) {
        val idx = topics.indexOfFirst { it.id == topicId }
        if (idx != -1) {
            val updated = topics[idx].copy(status = newStatus)
            topics[idx] = updated
            com.lernspace.app.data.local.AcademicDatabaseManager.persistTopic(updated)
        }
    }

    // ── Focus Session & Pomodoro State ────────────────────────────────────────
    var isFocusSessionActive by mutableStateOf(false)
    var isFocusSessionMinimized by mutableStateOf(false)
    var showFocusSetupDialog by mutableStateOf(false)
    var showFocusCompletionDialog by mutableStateOf(false)

    var focusSelectedSubject by mutableStateOf<SubjectUi?>(null)
    var focusSelectedTopic by mutableStateOf<TopicUi?>(null)
    var focusPreset by mutableStateOf(FocusTimerPreset.POMODORO_25)
    var focusPhase by mutableStateOf(FocusSessionPhase.FOCUS)
    var focusTimeRemainingSeconds by mutableIntStateOf(25 * 60)
    var focusTimeElapsedSeconds by mutableIntStateOf(0)
    var isFocusTimerRunning by mutableStateOf(false)
    var focusPillOffsetX by mutableStateOf(-1f)
    var focusPillOffsetY by mutableStateOf(-1f)
    val focusSessionHistory = mutableStateListOf<FocusSessionRecord>()
    var totalFocusStudyMinutes by mutableIntStateOf(0)

    fun startFocusSession(
        subject: SubjectUi?,
        topic: TopicUi?,
        preset: FocusTimerPreset
    ) {
        focusSelectedSubject = subject
        focusSelectedTopic = topic
        focusPreset = preset
        focusPhase = FocusSessionPhase.FOCUS
        focusTimeElapsedSeconds = 0
        focusTimeRemainingSeconds = if (preset == FocusTimerPreset.STOPWATCH) 0 else preset.focusMinutes * 60
        isFocusSessionActive = true
        isFocusSessionMinimized = false
        isFocusTimerRunning = true
        showFocusSetupDialog = false
    }

    fun pauseFocusTimer() {
        isFocusTimerRunning = false
    }

    fun resumeFocusTimer() {
        isFocusTimerRunning = true
    }

    fun tickFocusSecond() {
        if (!isFocusTimerRunning || !isFocusSessionActive) return

        if (focusPhase == FocusSessionPhase.FOCUS) {
            if (focusPreset == FocusTimerPreset.STOPWATCH) {
                focusTimeElapsedSeconds++
            } else {
                if (focusTimeRemainingSeconds > 0) {
                    focusTimeRemainingSeconds--
                    focusTimeElapsedSeconds++
                } else {
                    // Focus phase reached 0: transition to BREAK
                    val completedMins = focusPreset.focusMinutes
                    totalFocusStudyMinutes += completedMins
                    val record = FocusSessionRecord(
                        subjectId = focusSelectedSubject?.id,
                        subjectName = focusSelectedSubject?.name,
                        topicId = focusSelectedTopic?.id,
                        topicName = focusSelectedTopic?.title,
                        durationMinutes = completedMins,
                        completedAt = "Just now"
                    )
                    focusSessionHistory.add(0, record)
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistFocusSession(record)
                    focusPhase = FocusSessionPhase.BREAK
                    focusTimeRemainingSeconds = focusPreset.breakMinutes * 60
                }
            }
        } else if (focusPhase == FocusSessionPhase.BREAK) {
            if (focusTimeRemainingSeconds > 0) {
                focusTimeRemainingSeconds--
            } else {
                focusPhase = FocusSessionPhase.COMPLETED
                isFocusTimerRunning = false
                showFocusCompletionDialog = true
            }
        }
    }

    fun finishFocusSessionEarly() {
        val completedMinutes = (focusTimeElapsedSeconds / 60).coerceAtLeast(1)
        totalFocusStudyMinutes += completedMinutes
        val record = FocusSessionRecord(
            subjectId = focusSelectedSubject?.id,
            subjectName = focusSelectedSubject?.name,
            topicId = focusSelectedTopic?.id,
            topicName = focusSelectedTopic?.title,
            durationMinutes = completedMinutes,
            completedAt = "Just now"
        )
        focusSessionHistory.add(0, record)
        com.lernspace.app.data.local.AcademicDatabaseManager.persistFocusSession(record)
        isFocusTimerRunning = false
        showFocusCompletionDialog = true
    }

    fun dismissFocusSession() {
        isFocusSessionActive = false
        isFocusSessionMinimized = false
        isFocusTimerRunning = false
        showFocusCompletionDialog = false
        focusPillOffsetX = -1f
        focusPillOffsetY = -1f
    }

    // ── Planner & Calendar Schedule State ─────────────────────────────────────
    val scheduleItems = mutableStateListOf<PlannerItemUi>()

    fun getItemsForDay(dayOffset: Int): List<PlannerItemUi> {
        return scheduleItems.filter { it.dayOffset == dayOffset }.sortedBy { it.startTime }
    }

    fun getItemsForWeekday(dayOfWeek: Int): List<PlannerItemUi> {
        return scheduleItems.filter { it.dayOfWeek == dayOfWeek }.sortedBy { it.startTime }
    }

    // ── Fixed Weekly Class Timetable (Jadwal Mapel Mingguan) ─────────────────
    val weeklyClasses = mutableStateListOf<WeeklyClassUi>()

    // ── Student Tasks & Deadlines (Tugas Kuliah & Deadline) ───────────────────
    val tasks = mutableStateListOf<TaskUiModel>()

    fun getTasksForDayNumber(dayNumber: Int): List<TaskUiModel> {
        return tasks.filter { it.dueDayNumber == dayNumber }
    }

    fun getClassesForWeekday(dayOfWeek: Int): List<WeeklyClassUi> {
        return weeklyClasses.filter { it.dayOfWeek == dayOfWeek }.sortedBy { it.startTime }
    }

    fun toggleTaskCompletion(taskId: String) {
        val idx = tasks.indexOfFirst { it.id == taskId }
        if (idx != -1) {
            val nextCompleted = !tasks[idx].isCompleted
            val nextStatus = if (nextCompleted) "COMPLETED" else "TODO"
            val updated = tasks[idx].copy(isCompleted = nextCompleted, status = nextStatus)
            tasks[idx] = updated
            com.lernspace.app.data.local.AcademicDatabaseManager.updateTaskStatus(taskId, nextStatus)
        }
    }

    fun updateTaskStatus(taskId: String, newStatus: String) {
        val idx = tasks.indexOfFirst { it.id == taskId }
        if (idx != -1) {
            val normalized = newStatus.uppercase()
            val updated = tasks[idx].copy(
                status = normalized,
                isCompleted = normalized == "COMPLETED"
            )
            tasks[idx] = updated
            com.lernspace.app.data.local.AcademicDatabaseManager.updateTaskStatus(taskId, normalized)
        }
    }

    fun updateTask(updated: TaskUiModel) {
        val idx = tasks.indexOfFirst { it.id == updated.id }
        if (idx != -1) {
            tasks[idx] = updated
            com.lernspace.app.data.local.AcademicDatabaseManager.persistTask(updated)
        }
    }

    fun rescheduleTaskDate(taskId: String, newDate: java.time.LocalDate) {
        val idx = tasks.indexOfFirst { it.id == taskId }
        if (idx != -1) {
            val current = tasks[idx]
            val updated = current.copy(
                dueDate = com.lernspace.app.core.scheduling.PlannerDateUtils.toIsoDateString(newDate),
                dueDayNumber = newDate.dayOfMonth
            )
            tasks[idx] = updated
            com.lernspace.app.data.local.AcademicDatabaseManager.persistTask(updated)
        }
    }

    fun reschedulePlannerItem(
        itemId: String,
        newStartTime: String,
        newEndTime: String,
        newDayOffset: Int? = null,
        newDayOfWeek: Int? = null
    ) {
        val idx = scheduleItems.indexOfFirst { it.id == itemId }
        if (idx != -1) {
            val current = scheduleItems[idx]
            val updated = current.copy(
                startTime = newStartTime,
                endTime = newEndTime,
                dayOffset = newDayOffset ?: current.dayOffset,
                dayOfWeek = newDayOfWeek ?: current.dayOfWeek
            )
            scheduleItems[idx] = updated
            com.lernspace.app.data.local.AcademicDatabaseManager.persistPlannerItem(updated)
        }
    }

    fun rescheduleWeeklyClass(
        classId: String,
        newDayOfWeek: Int,
        newStartTime: String,
        newEndTime: String
    ) {
        val idx = weeklyClasses.indexOfFirst { it.id == classId }
        if (idx != -1) {
            val current = weeklyClasses[idx]
            val updated = current.copy(
                dayOfWeek = newDayOfWeek.coerceIn(1, 7),
                startTime = newStartTime,
                endTime = newEndTime
            )
            weeklyClasses[idx] = updated
            val subj = subjects.find { it.id == updated.subjectId }
            com.lernspace.app.data.local.AcademicDatabaseManager.persistWeeklyClass(updated, subj)
        }
    }

    fun addTask(task: TaskUiModel) {
        tasks.add(0, task)
        com.lernspace.app.data.local.AcademicDatabaseManager.persistTask(task)
    }

    fun deleteTask(taskId: String) {
        tasks.removeAll { it.id == taskId }
        com.lernspace.app.data.local.AcademicDatabaseManager.deleteTask(taskId)
        com.lernspace.app.core.sync.GoogleDriveSyncManager.scheduleBackgroundSync(
            delayMs = 1_500L,
            bypassCooldown = true
        )
    }

    fun deleteNote(noteId: String, recordSyncTombstone: Boolean = true) {
        notes.removeAll { it.id == noteId }
        com.lernspace.app.data.local.AcademicDatabaseManager.deleteNote(noteId)
        if (recordSyncTombstone) {
            com.lernspace.app.core.sync.GoogleDriveSyncManager.recordLocalNoteDeleted(noteId)
            com.lernspace.app.core.sync.GoogleDriveSyncManager.scheduleBackgroundSync(
                delayMs = 800L,
                bypassCooldown = true
            )
        }
    }

    fun acceptHybridSuggestion(suggestionId: String) {
        val idx = scheduleItems.indexOfFirst { it.id == suggestionId }
        if (idx != -1) {
            val item = scheduleItems[idx]
            val updated = item.copy(
                type = ScheduleType.STUDY_SESSION,
                title = item.title.replace("Hybrid Review:", "Study Session:")
            )
            scheduleItems[idx] = updated
            com.lernspace.app.data.local.AcademicDatabaseManager.persistPlannerItem(updated)
        }
    }

    // ── Flashcards & Spaced Repetition State ──────────────────────────────────
    val flashcardDecks = mutableStateListOf<FlashcardDeckUi>()
    val flashcards = mutableStateListOf<FlashcardUi>()

    fun getCardsForDeck(deckId: String): List<FlashcardUi> {
        return flashcards.filter { it.deckId == deckId }
    }

    fun getDueCardsForDeck(deckId: String, nowMs: Long = System.currentTimeMillis()): List<FlashcardUi> {
        return flashcards.filter { it.deckId == deckId && it.nextReviewAt <= nowMs }
    }

    fun addFlashcardDeck(deck: FlashcardDeckUi) {
        flashcardDecks.add(0, deck)
        com.lernspace.app.data.local.AcademicDatabaseManager.persistFlashcardDeck(deck)
    }

    fun deleteFlashcardDeck(deckId: String) {
        flashcardDecks.removeAll { it.id == deckId }
        flashcards.removeAll { it.deckId == deckId }
        com.lernspace.app.data.local.AcademicDatabaseManager.deleteFlashcardDeck(deckId)
    }

    fun addFlashcard(card: FlashcardUi) {
        flashcards.add(card)
        com.lernspace.app.data.local.AcademicDatabaseManager.persistFlashcard(card)
    }

    fun updateFlashcard(updated: FlashcardUi) {
        val idx = flashcards.indexOfFirst { it.id == updated.id }
        if (idx != -1) {
            flashcards[idx] = updated
            com.lernspace.app.data.local.AcademicDatabaseManager.persistFlashcard(updated)
        }
    }

    fun deleteFlashcard(cardId: String) {
        flashcards.removeAll { it.id == cardId }
        com.lernspace.app.data.local.AcademicDatabaseManager.deleteFlashcard(cardId)
    }

    fun reviewFlashcard(cardId: String, rating: FlashcardRating) {
        val idx = flashcards.indexOfFirst { it.id == cardId }
        if (idx == -1) return
        val card = flashcards[idx]
        val updated = computeSm2Review(card, rating)
        flashcards[idx] = updated
        com.lernspace.app.data.local.AcademicDatabaseManager.persistFlashcard(updated)
    }
}

enum class FlashcardRating(val label: String) {
    AGAIN("Lupa"),
    HARD("Sulit"),
    GOOD("Bagus"),
    EASY("Mudah")
}

fun previewIntervalLabel(card: FlashcardUi, rating: FlashcardRating): String {
    if (rating == FlashcardRating.AGAIN) return "10 mnt"
    val next = computeSm2Review(card, rating)
    val days = next.intervalDays
    return when {
        days <= 1 -> "1 hari"
        days < 30 -> "$days hari"
        else -> "${days / 30} bln"
    }
}

fun computeSm2Review(
    card: FlashcardUi,
    rating: FlashcardRating,
    nowMs: Long = System.currentTimeMillis()
): FlashcardUi {
    // FSRS-inspired Memory Stability & Spaced Interval Engine
    // Menghasilkan jeda review yang lebih cerdas dan alami tanpa kerumitan kalkulasi berat
    val quality = when (rating) {
        FlashcardRating.AGAIN -> 1
        FlashcardRating.HARD -> 2
        FlashcardRating.GOOD -> 3
        FlashcardRating.EASY -> 4
    }

    var reps = card.repetitions
    var interval = card.intervalDays
    var ef = card.easeFactor // Used as Memory Stability Factor (1.3f to 3.0f)

    if (quality <= 1) {
        // Lupa: reset repetisi, ulangi dalam 10 menit
        reps = 0
        interval = 0
        ef = (ef - 0.2f).coerceAtLeast(1.3f)
    } else {
        // Ingat / Sukses
        interval = when (reps) {
            0 -> when (rating) {
                FlashcardRating.EASY -> 3
                FlashcardRating.GOOD -> 1
                else -> 1 // HARD
            }
            1 -> when (rating) {
                FlashcardRating.EASY -> 7
                FlashcardRating.GOOD -> 3
                else -> 2 // HARD
            }
            else -> {
                val multiplier = when (rating) {
                    FlashcardRating.HARD -> 1.25f
                    FlashcardRating.GOOD -> ef
                    FlashcardRating.EASY -> ef * 1.35f
                    FlashcardRating.AGAIN -> 0f
                }
                kotlin.math.max(interval + 1, (interval * multiplier).toInt())
            }
        }
        reps += 1

        // Dynamic Stability Adjustment
        val delta = when (rating) {
            FlashcardRating.EASY -> 0.15f
            FlashcardRating.GOOD -> 0.02f
            FlashcardRating.HARD -> -0.15f
            FlashcardRating.AGAIN -> -0.2f
        }
        ef = (ef + delta).coerceIn(1.3f, 3.2f)
    }

    val nextReviewMs = if (interval == 0) {
        nowMs + 10 * 60 * 1000L // 10 menit
    } else {
        nowMs + interval * 24L * 60L * 60L * 1000L
    }

    return card.copy(
        repetitions = reps,
        intervalDays = interval,
        easeFactor = ef,
        nextReviewAt = nextReviewMs,
        lastReviewedAt = nowMs
    )
}

data class FlashcardDeckUi(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val subjectId: String? = null,
    val subjectName: String = "General Study",
    val topicId: String? = null,
    val topicName: String? = null,
    val sourceNoteId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class FlashcardUi(
    val id: String = UUID.randomUUID().toString(),
    val deckId: String,
    val front: String,
    val back: String,
    val hint: String = "",
    val repetitions: Int = 0,
    val intervalDays: Int = 0,
    val easeFactor: Float = 2.5f,
    val nextReviewAt: Long = System.currentTimeMillis(),
    val lastReviewedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

enum class ScheduleType(val label: String, val chipBg: Color, val chipFg: Color) {
    LECTURE("Lecture", Color(0xFFDBEAFE), Color(0xFF1D4ED8)),
    LAB("Lab Session", Color(0xFFEDE9FE), Color(0xFF7C3AED)),
    STUDY_SESSION("Self Study", Color(0xFFD1FAE5), Color(0xFF059669)),
    HYBRID_SUGGESTION("Hybrid Suggestion", Color(0xFFFEF3C7), Color(0xFFD97706)),
    EXAM("Exam / Quiz", Color(0xFFFFE4E6), Color(0xFFE11D48)),
    ASSIGNMENT_DEADLINE("Deadline", Color(0xFFF1F5F9), Color(0xFF475569))
}

data class PlannerItemUi(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val type: ScheduleType,
    val startTime: String, // e.g. "08:30"
    val endTime: String,   // e.g. "10:00"
    val dayOfWeek: Int = 1, // 1 = Mon ... 7 = Sun
    val dayOffset: Int = 0, // 0 = Today, 1 = Tomorrow, etc.
    val subjectId: String? = null,
    val subjectName: String? = null,
    val topicId: String? = null,
    val topicName: String? = null,
    val locationOrRoom: String? = null,
    val isCompleted: Boolean = false,
    val aiReason: String? = null
)

data class WeeklyClassUi(
    val id: String = UUID.randomUUID().toString(),
    val subjectId: String,
    val subjectName: String,
    val subjectCode: String,
    val dayOfWeek: Int, // 1 = Mon ... 7 = Sun
    val startTime: String, // "08:30"
    val endTime: String,   // "10:00"
    val room: String? = null,
    val lecturer: String? = null,
    val type: String = "Lecture" // Lecture, Lab, Practicum, Discussion
)

data class TaskUiModel(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val subjectId: String? = null,
    val subjectName: String? = null,
    val topicId: String? = null,
    val topicName: String? = null,
    val dueDate: String, // ISO "YYYY-MM-DD" (legacy "Nov 12, 2026" also parsed)
    val dueDayNumber: Int, // 12
    val dueTime: String = "23:59",
    val priority: String = "HIGH", // HIGH, MEDIUM, LOW
    val estimatedMinutes: Int = 90,
    val isCompleted: Boolean = false,
    val notes: String = "",
    val status: String = if (isCompleted) "COMPLETED" else "TODO", // TODO, IN_PROGRESS, COMPLETED, CANCELLED
    val reminderEnabled: Boolean = true,
    val reminderLeadMinutes: Int? = null
)

enum class FocusTimerPreset(val title: String, val subtitle: String, val focusMinutes: Int, val breakMinutes: Int) {
    POMODORO_25("Pomodoro 25/5", "25m Fokus • 5m Istirahat", 25, 5),
    DEEP_50("Deep Study 50/10", "50m Fokus Intensif • 10m Istirahat", 50, 10),
    QUICK_15("Sprint 15/3", "15m Review Kilat • 3m Istirahat", 15, 3),
    STOPWATCH("Stopwatch Bebas", "Hitung maju tanpa batas waktu", 0, 0)
}

enum class FocusSessionPhase {
    FOCUS,
    BREAK,
    COMPLETED
}

data class FocusSessionRecord(
    val id: String = UUID.randomUUID().toString(),
    val subjectId: String?,
    val subjectName: String?,
    val topicId: String?,
    val topicName: String?,
    val durationMinutes: Int,
    val completedAt: String
)

