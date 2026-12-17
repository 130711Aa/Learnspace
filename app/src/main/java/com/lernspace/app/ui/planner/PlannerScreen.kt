package com.lernspace.app.ui.planner

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.lernspace.app.R
import com.lernspace.app.core.scheduling.HybridStudyScheduler
import com.lernspace.app.core.scheduling.PlannerDateUtils
import com.lernspace.app.core.scheduling.ScheduleMathUtils
import com.lernspace.app.core.scheduling.SchedulerRequest
import com.lernspace.app.core.scheduling.StudySlotSuggestion
import com.lernspace.app.core.scheduling.TimeInterval
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.repository.*
import com.lernspace.app.ui.learning.TopicStatus
import com.lernspace.app.ui.learning.TopicUi
import com.lernspace.app.ui.components.WheelTimePicker
import com.lernspace.app.ui.planner.ocr.ImportKrsDialog
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.NoteEditorScreen
import com.lernspace.app.ui.workspace.model.NoteUiModel
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(
    onNavigateToSyllabus: ((subjectId: String?) -> Unit)? = null
) {
    val scheduleItems = AcademicWorkspaceState.scheduleItems
    val weeklyClasses = AcademicWorkspaceState.weeklyClasses
    val tasks = AcademicWorkspaceState.tasks
    val subjects = AcademicWorkspaceState.subjects
    val topics = AcademicWorkspaceState.topics
    val notes = AcademicWorkspaceState.notes

    val selectedTab = AcademicWorkspaceState.selectedPlannerTab

    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showAddWeeklyClassDialog by remember { mutableStateOf(false) }
    var editingWeeklyClass by remember { mutableStateOf<WeeklyClassUi?>(null) }
    var showImportKrsDialog by remember { mutableStateOf(false) }
    var showHybridSuggestDialog by remember { mutableStateOf(false) }
    var showAddDayAgendaDialog by remember { mutableStateOf(false) }
    var selectedCalendarDate by remember { mutableStateOf(LocalDate.now()) }
    var displayedCalendarMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDayAgendaOffset by remember { mutableIntStateOf(0) }

    val isCompactTopBar = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600
    com.lernspace.app.ui.components.RegisterTopBarActions(com.lernspace.app.navigation.Screen.Planner.route, selectedTab to isCompactTopBar) {
        if (selectedTab == 3) {
            if (isCompactTopBar) {
                OutlinedButton(
                    onClick = { showAddDayAgendaDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = "Add Agenda", modifier = Modifier.size(15.dp), tint = LernspaceDark)
                }
                Button(
                    onClick = { showHybridSuggestDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = LernspaceSurfaceCard),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Auto", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            } else {
                OutlinedButton(
                    onClick = { showAddDayAgendaDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Agenda", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                }
                Button(
                    onClick = { showHybridSuggestDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = LernspaceSurfaceCard),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Auto-Study", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else if (selectedTab == 2) {
            if (isCompactTopBar) {
                OutlinedButton(
                    onClick = { showImportKrsDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(imageVector = Icons.Filled.ContentPaste, contentDescription = "Paste Schedule", modifier = Modifier.size(14.dp), tint = LernspaceDark)
                }
                Button(
                    onClick = { showAddWeeklyClassDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = LernspaceSurfaceCard),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Class", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            } else {
                OutlinedButton(
                    onClick = { showImportKrsDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Paste Schedule", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                }
                Button(
                    onClick = { showAddWeeklyClassDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = LernspaceSurfaceCard),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Class", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            if (isCompactTopBar) {
                OutlinedButton(
                    onClick = { showAddWeeklyClassDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Event, contentDescription = "Add Class", modifier = Modifier.size(14.dp), tint = LernspaceDark)
                }
                Button(
                    onClick = { showAddTaskDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = LernspaceSurfaceCard),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Task", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            } else {
                OutlinedButton(
                    onClick = { showAddWeeklyClassDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Class", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                }
                Button(
                    onClick = { showAddTaskDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = LernspaceSurfaceCard),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Filled.AddAlert, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Task", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // ── Main Viewport Switcher (Fills 100% of vertical space below TopBar!) ───
        var pendingTopicNote by remember { mutableStateOf<Triple<com.lernspace.app.ui.learning.SubjectUi, TopicUi, String>?>(null) }

        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            when (selectedTab) {
                0 -> CalendarDeadlineFullView(
                    selectedDate = selectedCalendarDate,
                    displayedMonth = displayedCalendarMonth,
                    onSelectDate = { date ->
                        selectedCalendarDate = date
                        displayedCalendarMonth = YearMonth.from(date)
                    },
                    onChangeMonth = { month ->
                        displayedCalendarMonth = month
                        selectedCalendarDate = month.atDay(selectedCalendarDate.dayOfMonth.coerceAtMost(month.lengthOfMonth()))
                    },
                    tasks = tasks,
                    weeklyClasses = weeklyClasses,
                    scheduleItems = scheduleItems,
                    subjects = subjects,
                    onToggleTask = { taskId -> AcademicWorkspaceState.toggleTaskCompletion(taskId) },
                    onRescheduleTaskDate = { taskId, newDate ->
                        AcademicWorkspaceState.rescheduleTaskDate(taskId, newDate)
                        selectedCalendarDate = newDate
                        displayedCalendarMonth = YearMonth.from(newDate)
                    },
                    onAddNewTaskForDay = { showAddTaskDialog = true },
                    onViewSyllabus = { subjectId -> onNavigateToSyllabus?.invoke(subjectId) }
                )

                1 -> TaskListView(
                    tasks = tasks,
                    subjects = subjects,
                    topics = topics,
                    notes = notes,
                    onToggleTask = { taskId -> AcademicWorkspaceState.toggleTaskCompletion(taskId) },
                    onDeleteTask = { task -> AcademicWorkspaceState.deleteTask(task.id) },
                    onAddNewTask = { showAddTaskDialog = true },
                    onOpenNoteForTopic = { topicId, topicTitle, subjectId, subjectName ->
                        val existingNote = notes.find { it.topicId == topicId }
                        if (existingNote != null) {
                            AcademicWorkspaceState.openNoteEditor(existingNote)
                        } else {
                            val subj = subjects.find { it.id == subjectId }
                            val top = topics.find { it.id == topicId }
                            if (subj != null && top != null) {
                                pendingTopicNote = Triple(subj, top, top.title)
                            } else {
                                val newNote = AcademicWorkspaceState.createScratchpad(topicTitle)
                                AcademicWorkspaceState.openNoteEditor(newNote)
                            }
                        }
                    },
                    onViewSyllabus = { subjectId -> onNavigateToSyllabus?.invoke(subjectId) }
                )

                2 -> WeeklyTimetableBuilderView(
                    weeklyClasses = weeklyClasses,
                    subjects = subjects,
                    onAddClass = { showAddWeeklyClassDialog = true },
                    onOpenImportKrs = { showImportKrsDialog = true },
                    onFillFreeSlot = { showAddDayAgendaDialog = true },
                    onEditClass = { editingWeeklyClass = it },
                    onDeleteClass = {
                        weeklyClasses.remove(it)
                        com.lernspace.app.data.local.AcademicDatabaseManager.deleteCalendarEvent(it.id)
                    }
                )

                3 -> DayAgendaView(
                    scheduleItems = scheduleItems,
                    weeklyClasses = weeklyClasses,
                    tasks = tasks,
                    subjects = subjects,
                    selectedDayOffset = selectedDayAgendaOffset,
                    onSelectDayOffset = { selectedDayAgendaOffset = it },
                    onAcceptSuggestion = { id -> AcademicWorkspaceState.acceptHybridSuggestion(id) },
                    onTogglePlannerComplete = { item ->
                        val idx = scheduleItems.indexOfFirst { it.id == item.id }
                        if (idx != -1) {
                            val updated = item.copy(isCompleted = !item.isCompleted)
                            scheduleItems[idx] = updated
                            com.lernspace.app.data.local.AcademicDatabaseManager.persistPlannerItem(updated)
                        }
                    },
                    onToggleTaskComplete = { taskId ->
                        AcademicWorkspaceState.toggleTaskCompletion(taskId)
                    },
                    onOpenNoteForSubject = { subjectId, subjectName ->
                        val existingNote = notes.find { it.subjectId == subjectId }
                        if (existingNote != null) {
                            AcademicWorkspaceState.openNoteEditor(existingNote)
                        } else {
                            val subj = subjects.find { it.id == subjectId }
                            if (subj != null) {
                                val newNote = AcademicWorkspaceState.createNoteForTopic(
                                    subj,
                                    TopicUi(
                                        id = UUID.randomUUID().toString(),
                                        subjectId = subj.id,
                                        title = "Catatan ${subj.name}",
                                        description = "",
                                        status = TopicStatus.LEARNING
                                    )
                                )
                                AcademicWorkspaceState.openNoteEditor(newNote)
                            } else {
                                val newNote = AcademicWorkspaceState.createScratchpad(subjectName ?: "Catatan Kuliah")
                                AcademicWorkspaceState.openNoteEditor(newNote)
                            }
                        }
                    },
                    onOpenNoteForTopic = { topicId, topicTitle, subjectId, subjectName ->
                        val existingNote = notes.find { it.topicId == topicId }
                        if (existingNote != null) {
                            AcademicWorkspaceState.openNoteEditor(existingNote)
                        } else {
                            val subj = subjects.find { it.id == subjectId }
                            val top = topics.find { it.id == topicId }
                            if (subj != null && top != null) {
                                pendingTopicNote = Triple(subj, top, top.title)
                            } else {
                                val newNote = AcademicWorkspaceState.createScratchpad(topicTitle)
                                AcademicWorkspaceState.openNoteEditor(newNote)
                            }
                        }
                    },
                    onViewInSyllabus = { subjectId ->
                        if (subjectId != null) {
                            onNavigateToSyllabus?.invoke(subjectId)
                        }
                    },
                    onAutoSchedule = { showHybridSuggestDialog = true },
                    onAddManualAgenda = { showAddDayAgendaDialog = true },
                    onRescheduleItem = { item, newStart, newEnd ->
                        AcademicWorkspaceState.reschedulePlannerItem(item.id, newStart, newEnd)
                    },
                    onDeleteItem = {
                        scheduleItems.remove(it)
                        com.lernspace.app.data.local.AcademicDatabaseManager.deleteCalendarEvent(it.id)
                    }
                )
            }
        }

        pendingTopicNote?.let { (subj, top, defaultTitle) ->
            com.lernspace.app.ui.workspace.components.CreateTopicNoteDialog(
                subjectName = subj.name,
                topicTitle = defaultTitle,
                subjectColor = subj.color,
                onDismiss = { pendingTopicNote = null },
                onConfirm = { customTitle, paperStyle, canvasType, isDarkPaper ->
                    pendingTopicNote = null
                    val newNote = AcademicWorkspaceState.createNoteForTopic(
                        subject = subj,
                        topic = top,
                        paperStyle = paperStyle,
                        canvasType = canvasType,
                        isDarkPaper = isDarkPaper,
                        customTitle = customTitle
                    )
                    AcademicWorkspaceState.openNoteEditor(newNote)
                }
            )
        }
    }

    // ── Dialog: Input Tugas & Set Deadline ────────────────────────────────────
    if (showAddTaskDialog) {
        InputTaskDialog(
            subjects = subjects,
            topics = topics,
            initialDayNumber = selectedCalendarDate.dayOfMonth,
            initialDate = selectedCalendarDate,
            onDismiss = { showAddTaskDialog = false },
            onConfirm = { title, subject, topic, dueDate, dueDayNumber, dueTime, priority, estMins, notesStr, reminderEnabled, reminderLeadMins ->
                val newTask = TaskUiModel(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    subjectId = subject?.id,
                    subjectName = subject?.name,
                    topicId = topic?.id,
                    topicName = topic?.title,
                    dueDate = dueDate,
                    dueDayNumber = dueDayNumber,
                    dueTime = dueTime,
                    priority = priority,
                    estimatedMinutes = estMins,
                    isCompleted = false,
                    notes = notesStr,
                    status = "TODO",
                    reminderEnabled = reminderEnabled,
                    reminderLeadMinutes = reminderLeadMins
                )
                AcademicWorkspaceState.addTask(newTask)
                showAddTaskDialog = false
            }
        )
    }

    // ── Dialog: Set / Edit Jadwal Mapel Mingguan ─────────────────────────────
    if (showAddWeeklyClassDialog || editingWeeklyClass != null) {
        val targetEditing = editingWeeklyClass
        SetWeeklyClassDialog(
            subjects = subjects,
            existingClasses = weeklyClasses,
            editingClass = targetEditing,
            onDismiss = {
                showAddWeeklyClassDialog = false
                editingWeeklyClass = null
            },
            onDelete = targetEditing?.let { toDelete ->
                {
                    weeklyClasses.removeAll { it.id == toDelete.id }
                    com.lernspace.app.data.local.AcademicDatabaseManager.deleteCalendarEvent(toDelete.id)
                    editingWeeklyClass = null
                }
            },
            onConfirm = { subject, dayOfWeek, startTime, endTime, room, lecturer, type ->
                if (targetEditing != null) {
                    val updatedClass = targetEditing.copy(
                        subjectId = subject.id,
                        subjectName = subject.name,
                        subjectCode = subject.code,
                        dayOfWeek = dayOfWeek,
                        startTime = startTime,
                        endTime = endTime,
                        room = room.ifBlank { null },
                        lecturer = lecturer.ifBlank { null },
                        type = type
                    )
                    val idx = weeklyClasses.indexOfFirst { it.id == targetEditing.id }
                    if (idx >= 0) {
                        weeklyClasses[idx] = updatedClass
                    }
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistWeeklyClass(updatedClass, subject)
                    editingWeeklyClass = null
                } else {
                    val newClass = WeeklyClassUi(
                        id = UUID.randomUUID().toString(),
                        subjectId = subject.id,
                        subjectName = subject.name,
                        subjectCode = subject.code,
                        dayOfWeek = dayOfWeek,
                        startTime = startTime,
                        endTime = endTime,
                        room = room.ifBlank { null },
                        lecturer = lecturer.ifBlank { null },
                        type = type
                    )
                    weeklyClasses.add(newClass)
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistWeeklyClass(newClass, subject)
                }
            }
        )
    }

    // ── Dialog: Smart Import Jadwal KRS (ML Kit OCR & Fast Paste) ────────────
    if (showImportKrsDialog) {
        ImportKrsDialog(
            onDismiss = { showImportKrsDialog = false },
            onConfirmImport = { items ->
                val colorPalette = listOf(
                    AccentBlue,
                    AccentTeal,
                    Color(0xFF8B5CF6),
                    Color(0xFFF59E0B),
                    Color(0xFFEC4899),
                    Color(0xFF10B981),
                    Color(0xFF6366F1)
                )

                val newSubjectsList = mutableListOf<com.lernspace.app.ui.learning.SubjectUi>()
                val newClassesList = mutableListOf<WeeklyClassUi>()

                items.forEachIndexed { index, parsed ->
                    // 1. Find or create Subject
                    var subj = subjects.find { it.name.equals(parsed.subjectName, ignoreCase = true) }
                    if (subj == null) {
                        val color = colorPalette[(subjects.size + newSubjectsList.size) % colorPalette.size]
                        subj = com.lernspace.app.ui.learning.SubjectUi(
                            id = UUID.randomUUID().toString(),
                            name = parsed.subjectName,
                            code = parsed.subjectCode.trim(),
                            description = "Jadwal dari paste teks",
                            color = color
                        )
                        subjects.add(subj)
                        newSubjectsList.add(subj)
                    }

                    // 2. Create WeeklyClassUi
                    val newClass = WeeklyClassUi(
                        id = UUID.randomUUID().toString(),
                        subjectId = subj.id,
                        subjectName = subj.name,
                        subjectCode = subj.code,
                        dayOfWeek = parsed.dayOfWeek,
                        startTime = parsed.startTime,
                        endTime = parsed.endTime,
                        room = parsed.room.ifBlank { null },
                        lecturer = parsed.lecturer.ifBlank { null },
                        type = "Lecture"
                    )
                    weeklyClasses.add(newClass)
                    newClassesList.add(newClass)
                }

                // Batch persist safely to SQLite
                com.lernspace.app.data.local.AcademicDatabaseManager.importWeeklyClassesBatch(
                    newSubjects = newSubjectsList,
                    newClasses = newClassesList
                )
                showImportKrsDialog = false
            }
        )
    }

    // ── Dialog: Auto-Suggest Study Slot (Hybrid Engine) ───────────────────────
    if (showHybridSuggestDialog) {
        HybridSuggestDialog(
            subjects = subjects,
            topics = topics,
            weeklyClasses = weeklyClasses,
            tasks = tasks,
            scheduleItems = scheduleItems,
            initialDayOffset = selectedDayAgendaOffset,
            onDismiss = { showHybridSuggestDialog = false },
            onAccept = { subject, customSubjectName, topic, customTopicName, durationMinutes, dayOffset, dayOfWeek, startStr, endStr, reason ->
                val finalSubName = subject?.name ?: customSubjectName.ifBlank { "Belajar Mandiri" }
                val finalTopicTitle = topic?.title ?: customTopicName.ifBlank { "Sesi Fokus Mandiri" }
                val newItem = PlannerItemUi(
                    id = UUID.randomUUID().toString(),
                    title = "Hybrid Review: $finalTopicTitle",
                    type = ScheduleType.HYBRID_SUGGESTION,
                    startTime = startStr,
                    endTime = endStr,
                    dayOfWeek = dayOfWeek,
                    dayOffset = dayOffset,
                    subjectId = subject?.id,
                    subjectName = finalSubName,
                    topicId = topic?.id,
                    topicName = finalTopicTitle,
                    aiReason = reason
                )
                scheduleItems.add(newItem)
                com.lernspace.app.data.local.AcademicDatabaseManager.persistPlannerItem(newItem)
                showHybridSuggestDialog = false
            }
        )
    }

    // ── Dialog: Input Day Agenda Manual ──────────────────────────────────────
    if (showAddDayAgendaDialog) {
        InputDayAgendaDialog(
            subjects = subjects,
            initialDayOffset = selectedDayAgendaOffset,
            onDismiss = { showAddDayAgendaDialog = false },
            onConfirm = { title, type, subject, customSubjectName, startTime, endTime, dayOffset, dayOfWeek, room ->
                val finalSubName = subject?.name ?: customSubjectName.ifBlank { null }
                val newItem = PlannerItemUi(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    type = type,
                    startTime = startTime,
                    endTime = endTime,
                    dayOfWeek = dayOfWeek,
                    dayOffset = dayOffset,
                    subjectId = subject?.id,
                    subjectName = finalSubName,
                    locationOrRoom = room.ifBlank { null },
                    isCompleted = false
                )
                scheduleItems.add(newItem)
                com.lernspace.app.data.local.AcademicDatabaseManager.persistPlannerItem(newItem)
                showAddDayAgendaDialog = false
            }
        )
    }
}

