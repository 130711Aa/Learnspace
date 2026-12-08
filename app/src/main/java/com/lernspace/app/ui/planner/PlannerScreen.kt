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

    var selectedTab by remember { mutableIntStateOf(AcademicWorkspaceState.selectedPlannerTab) }
    LaunchedEffect(AcademicWorkspaceState.selectedPlannerTab) {
        selectedTab = AcademicWorkspaceState.selectedPlannerTab
    }
    val tabs = listOf(
        Pair("Calendar & Deadlines", Icons.Filled.CalendarMonth),
        Pair("Task List", Icons.Filled.Checklist),
        Pair("Weekly Timetable", Icons.Filled.AccessTime),
        Pair("Day Agenda & Auto-Study", Icons.Filled.Today)
    )

    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showAddWeeklyClassDialog by remember { mutableStateOf(false) }
    var editingWeeklyClass by remember { mutableStateOf<WeeklyClassUi?>(null) }
    var showImportKrsDialog by remember { mutableStateOf(false) }
    var showHybridSuggestDialog by remember { mutableStateOf(false) }
    var showAddDayAgendaDialog by remember { mutableStateOf(false) }
    var selectedCalendarDate by remember { mutableStateOf(LocalDate.now()) }
    var displayedCalendarMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDayAgendaOffset by remember { mutableIntStateOf(0) }

    com.lernspace.app.ui.components.RegisterTopBarActions(com.lernspace.app.navigation.Screen.Planner.route, selectedTab) {
        if (selectedTab == 3) {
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
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Auto-Study", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        } else if (selectedTab == 2) {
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
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Class", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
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
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(imageVector = Icons.Filled.AddAlert, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Task", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ── Unified 4-View Navigation Bar ─────────────────────────────────────
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = LernspaceSurfaceLow,
            border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.wrapContentWidth()
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { index, (title, icon) ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selectedTab == index) Color.White else Color.Transparent,
                        shadowElevation = if (selectedTab == index) 1.dp else 0.dp,
                        modifier = Modifier.clickable {
                            selectedTab = index
                            AcademicWorkspaceState.selectedPlannerTab = index
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selectedTab == index) AccentBlue else LernspaceTextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = title,
                                fontSize = 12.sp,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedTab == index) LernspaceDark else LernspaceTextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // ── Main Viewport Switcher (Fills 100% of remaining vertical space!) ───
        var pendingTopicNote by remember { mutableStateOf<Triple<com.lernspace.app.ui.learning.SubjectUi, TopicUi, String>?>(null) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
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

// ─────────────────────────────────────────────────────────────────────────────
// VIEW 1: Kalender Penuh & Deadline Tugas Interaktif (Interactive Full Calendar)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun CalendarDeadlineFullView(
    selectedDate: LocalDate,
    displayedMonth: YearMonth,
    onSelectDate: (LocalDate) -> Unit,
    onChangeMonth: (YearMonth) -> Unit,
    tasks: List<TaskUiModel>,
    weeklyClasses: List<WeeklyClassUi>,
    subjects: List<com.lernspace.app.ui.learning.SubjectUi>,
    onToggleTask: (String) -> Unit,
    onRescheduleTaskDate: (taskId: String, newDate: LocalDate) -> Unit,
    onAddNewTaskForDay: () -> Unit,
    onViewSyllabus: (String?) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val todayDate = remember { LocalDate.now() }
    val nowTime = remember { LocalTime.now() }
    val weekStartsOnMonday = AppSettingsManager.weekStartsOnMonday

    val monthFullLabel = remember(displayedMonth) {
        "${displayedMonth.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${displayedMonth.year}"
    }
    val monthShortLabel = remember(displayedMonth) {
        displayedMonth.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
    }

    val safeSelectedDate = if (YearMonth.from(selectedDate) == displayedMonth) {
        selectedDate
    } else {
        displayedMonth.atDay(selectedDate.dayOfMonth.coerceAtMost(displayedMonth.lengthOfMonth()))
    }
    val dayOfWeek = safeSelectedDate.dayOfWeek.value // 1=Mon..7=Sun
    val classesOnDay = weeklyClasses.filter { it.dayOfWeek == dayOfWeek }.sortedBy { it.startTime }

    val taskDateMap = remember(tasks.toList(), todayDate) {
        tasks.associate { task ->
            task.id to PlannerDateUtils.parseDueLocalDate(task.dueDate, task.dueDayNumber, todayDate)
        }
    }

    val tasksOnDay = tasks.filter { taskDateMap[it.id] == safeSelectedDate }
    val upcomingDeadlines = remember(tasks.toList(), todayDate) {
        tasks.filter { task ->
            if (task.isCompleted || task.status.equals("COMPLETED", true) || task.status.equals("CANCELLED", true)) {
                return@filter false
            }
            val parsed = taskDateMap[task.id] ?: return@filter false
            val days = java.time.temporal.ChronoUnit.DAYS.between(todayDate, parsed)
            days <= 7L
        }.sortedWith(compareBy<TaskUiModel> {
            taskDateMap[it.id] ?: LocalDate.MAX
        }.thenBy { it.dueTime }).take(4)
    }

    // Drag-to-reschedule state in root coordinates
    val cellBoundsMap = remember { mutableStateMapOf<LocalDate, Rect>() }
    var rootOffsetInWindow by remember { mutableStateOf(Offset.Zero) }
    var draggingTask by remember { mutableStateOf<TaskUiModel?>(null) }
    var dragPointerRoot by remember { mutableStateOf(Offset.Zero) }
    var hoveredDropDate by remember { mutableStateOf<LocalDate?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootOffsetInWindow = coords.boundsInRoot().topLeft
            }
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── Left 7 Cols: Interactive Monthly Calendar ─────────────────────
            Surface(
                modifier = Modifier
                    .weight(7f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(12.dp),
                color = LernspaceSurfaceCard,
                border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                shadowElevation = 0.5.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = { onChangeMonth(displayedMonth.minusMonths(1)) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Month", tint = LernspaceDark)
                            }
                            Text(
                                text = monthFullLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark
                            )
                            IconButton(
                                onClick = { onChangeMonth(displayedMonth.plusMonths(1)) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Filled.ChevronRight, contentDescription = "Next Month", tint = LernspaceDark)
                            }
                            if (displayedMonth != YearMonth.from(todayDate)) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = AccentBlue.copy(alpha = 0.12f),
                                    modifier = Modifier.clickable { onSelectDate(todayDate) }
                                ) {
                                    Text(
                                        text = "Today",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AccentBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Tahan & seret tugas ke tanggal",
                                fontSize = 10.sp,
                                color = LernspaceTextSecondary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                                Text("Deadline", fontSize = 11.sp, color = LernspaceTextSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(AccentBlue))
                                Text("Classes", fontSize = 11.sp, color = LernspaceTextSecondary)
                            }
                        }
                    }

                    // Day-of-week header
                    val weekdayHeaders = if (weekStartsOnMonday) {
                        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                    } else {
                        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekdayHeaders.forEach { d ->
                            Text(
                                text = d,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceTextSecondary,
                                modifier = Modifier.weight(1f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                    HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.6f))

                    // Dynamic Monthly Grid
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val firstDayIso = displayedMonth.atDay(1).dayOfWeek.value // 1=Mon..7=Sun
                        val leadingEmpty = if (weekStartsOnMonday) firstDayIso - 1 else firstDayIso % 7
                        val gridSlots: List<Int?> = List(leadingEmpty) { null } + (1..displayedMonth.lengthOfMonth()).toList()
                        val weeks = gridSlots.chunked(7)
                        weeks.forEach { week ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                week.forEach { dayNum ->
                                    if (dayNum == null) {
                                        Box(modifier = Modifier.weight(1f).fillMaxHeight())
                                    } else {
                                        val cellDate = displayedMonth.atDay(dayNum)
                                        val isSelected = cellDate == safeSelectedDate
                                        val isToday = cellDate == todayDate
                                        val isDropHovered = hoveredDropDate == cellDate && draggingTask != null
                                        val dayTasks = tasks.filter { taskDateMap[it.id] == cellDate }
                                        val dayTasksCount = dayTasks.size
                                        val hasOverdueTask = dayTasks.any {
                                            PlannerDateUtils.isTaskOverdue(cellDate, it.dueTime, it.isCompleted, it.status, todayDate, nowTime)
                                        }
                                        val hasPendingTask = dayTasks.any {
                                            !it.isCompleted && !it.status.equals("COMPLETED", true) && !it.status.equals("CANCELLED", true)
                                        }

                                        val dOfWeek = cellDate.dayOfWeek.value
                                        val dayClasses = weeklyClasses.filter { it.dayOfWeek == dOfWeek }.sortedBy { it.startTime }

                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .onGloballyPositioned { coords ->
                                                    cellBoundsMap[cellDate] = coords.boundsInRoot()
                                                }
                                                .clickable { onSelectDate(cellDate) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = when {
                                                isDropHovered -> Color(0xFFDBEAFE)
                                                isSelected -> Color(0xFFEFF6FF)
                                                isToday -> Color(0xFFF0FDF4)
                                                else -> LernspaceSurfaceCard
                                            },
                                            border = androidx.compose.foundation.BorderStroke(
                                                width = if (isDropHovered || isSelected) 2.dp else if (isToday) 1.5.dp else 1.dp,
                                                color = when {
                                                    isDropHovered -> AccentBlue
                                                    isSelected -> AccentBlue
                                                    isToday -> Color(0xFF16A34A)
                                                    else -> LernspaceBorder.copy(alpha = 0.7f)
                                                }
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(5.dp),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "$dayNum",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.SemiBold,
                                                        color = if (isSelected) AccentBlue else if (isToday) Color(0xFF16A34A) else LernspaceDark
                                                    )
                                                    if (isToday) {
                                                        Surface(shape = RoundedCornerShape(3.dp), color = Color(0xFF16A34A)) {
                                                            Text("TODAY", fontSize = 7.5.sp, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp))
                                                        }
                                                    } else if (hasOverdueTask) {
                                                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFDC2626)))
                                                    }
                                                }

                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .weight(1f, fill = false)
                                                        .verticalScroll(rememberScrollState()),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    if (dayTasksCount > 0) {
                                                        val firstTask = dayTasks.first()
                                                        val latestFirstTask by rememberUpdatedState(firstTask)
                                                        var pillRootTopLeft by remember { mutableStateOf(Offset.Zero) }
                                                        Surface(
                                                            shape = RoundedCornerShape(3.dp),
                                                            color = when {
                                                                hasOverdueTask -> Color(0xFFFEE2E2)
                                                                hasPendingTask -> Color(0xFFFEF2F2)
                                                                else -> Color(0xFFD1FAE5)
                                                            },
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .onGloballyPositioned { pillRootTopLeft = it.boundsInRoot().topLeft }
                                                                .pointerInput(firstTask.id, firstTask.dueDate) {
                                                                    detectDragGesturesAfterLongPress(
                                                                        onDragStart = { startOffset ->
                                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                            draggingTask = latestFirstTask
                                                                            val rootPos = pillRootTopLeft + startOffset
                                                                            dragPointerRoot = rootPos
                                                                            hoveredDropDate = cellBoundsMap.entries.firstOrNull { it.value.contains(rootPos) }?.key
                                                                        },
                                                                        onDrag = { change, dragAmount ->
                                                                            change.consume()
                                                                            dragPointerRoot += dragAmount
                                                                            hoveredDropDate = cellBoundsMap.entries.firstOrNull { it.value.contains(dragPointerRoot) }?.key
                                                                        },
                                                                        onDragEnd = {
                                                                            val target = hoveredDropDate
                                                                            val dragged = draggingTask
                                                                            if (dragged != null && target != null && taskDateMap[dragged.id] != target) {
                                                                                onRescheduleTaskDate(dragged.id, target)
                                                                                val disp = PlannerDateUtils.formatDueDateDisplay(
                                                                                    PlannerDateUtils.toIsoDateString(target), target.dayOfMonth
                                                                                )
                                                                                Toast.makeText(context, "Deadline '${dragged.title}' dipindah ke $disp", Toast.LENGTH_SHORT).show()
                                                                            }
                                                                            draggingTask = null
                                                                            hoveredDropDate = null
                                                                        },
                                                                        onDragCancel = {
                                                                            draggingTask = null
                                                                            hoveredDropDate = null
                                                                        }
                                                                    )
                                                                }
                                                        ) {
                                                            Text(
                                                                text = if (dayTasksCount == 1) firstTask.title else "$dayTasksCount Deadline",
                                                                fontSize = 8.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (hasOverdueTask || hasPendingTask) Color(0xFFDC2626) else Color(0xFF047857),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                    dayClasses.forEach { dayClass ->
                                                        val classColor = subjects.find { it.id == dayClass.subjectId }?.color ?: AccentBlue
                                                        Surface(
                                                            shape = RoundedCornerShape(3.dp),
                                                            color = classColor.copy(alpha = 0.14f),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Text(
                                                                text = dayClass.subjectName,
                                                                fontSize = 8.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = classColor,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                for (i in week.size until 7) {
                                    Box(modifier = Modifier.weight(1f).fillMaxHeight())
                                }
                            }
                        }
                    }
                }
            }

            // ── Right 5 Cols: Selected Day Details + Upcoming Deadlines ───────
            Column(
                modifier = Modifier
                    .weight(5f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Card 1: Selected Day Details
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = LernspaceSurfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                    shadowElevation = 0.5.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${safeSelectedDate.dayOfMonth} $monthShortLabel ${displayedMonth.year}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark
                                )
                                Text(
                                    text = "${classesOnDay.size} Classes · ${tasksOnDay.size} Deadlines",
                                    fontSize = 11.sp,
                                    color = LernspaceTextSecondary
                                )
                            }

                            Button(
                                onClick = onAddNewTaskForDay,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.Filled.Add, null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Task", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.7f))

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                                    Text(
                                        text = "TASK DEADLINES (${safeSelectedDate.dayOfMonth} ${monthShortLabel.uppercase()})",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDC2626)
                                    )
                                }
                            }

                            if (tasksOnDay.isEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = LernspaceSurfaceLow,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "No task deadlines on this date.",
                                            fontSize = 11.sp,
                                            color = LernspaceTextSecondary,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            } else {
                                items(tasksOnDay, key = { it.id }) { task ->
                                    val latestTask by rememberUpdatedState(task)
                                    val subj = subjects.find { it.id == task.subjectId }
                                    val subColor = subj?.color ?: AccentBlue
                                    val isOverdue = PlannerDateUtils.isTaskOverdue(
                                        taskDateMap[task.id], task.dueTime, task.isCompleted, task.status, todayDate, nowTime
                                    )
                                    var cardRootTopLeft by remember { mutableStateOf(Offset.Zero) }

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = when {
                                            task.isCompleted -> LernspaceSurfaceLow
                                            isOverdue -> Color(0xFFFEE2E2).copy(alpha = 0.7f)
                                            else -> Color(0xFFFEF2F2).copy(alpha = 0.5f)
                                        },
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (task.isCompleted) LernspaceBorder else if (isOverdue) Color(0xFFDC2626) else Color(0xFFEF4444).copy(alpha = 0.3f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { cardRootTopLeft = it.boundsInRoot().topLeft }
                                            .pointerInput(task.id, task.dueDate) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = { startOffset ->
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        draggingTask = latestTask
                                                        val rootPos = cardRootTopLeft + startOffset
                                                        dragPointerRoot = rootPos
                                                        hoveredDropDate = cellBoundsMap.entries.firstOrNull { it.value.contains(rootPos) }?.key
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragPointerRoot += dragAmount
                                                        hoveredDropDate = cellBoundsMap.entries.firstOrNull { it.value.contains(dragPointerRoot) }?.key
                                                    },
                                                    onDragEnd = {
                                                        val target = hoveredDropDate
                                                        val dragged = draggingTask
                                                        if (dragged != null && target != null && taskDateMap[dragged.id] != target) {
                                                            onRescheduleTaskDate(dragged.id, target)
                                                            val disp = PlannerDateUtils.formatDueDateDisplay(
                                                                PlannerDateUtils.toIsoDateString(target), target.dayOfMonth
                                                            )
                                                            Toast.makeText(context, "Deadline '${dragged.title}' dipindah ke $disp", Toast.LENGTH_SHORT).show()
                                                        }
                                                        draggingTask = null
                                                        hoveredDropDate = null
                                                    },
                                                    onDragCancel = {
                                                        draggingTask = null
                                                        hoveredDropDate = null
                                                    }
                                                )
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Filled.DragIndicator, null, tint = LernspaceTextSecondary, modifier = Modifier.size(14.dp))
                                                IconButton(onClick = { onToggleTask(task.id) }, modifier = Modifier.size(22.dp)) {
                                                    Icon(
                                                        imageVector = if (task.isCompleted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                                        contentDescription = "Done",
                                                        tint = if (task.isCompleted) Color(0xFF059669) else LernspaceTextSecondary,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }
                                                Column {
                                                    Text(
                                                        text = task.title,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (task.isCompleted) LernspaceTextSecondary else LernspaceDark,
                                                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${task.subjectName ?: "Umum"} · Tenggat ${task.dueTime}${if (isOverdue) " · OVERDUE" else ""}",
                                                        fontSize = 10.5.sp,
                                                        color = if (isOverdue) Color(0xFFDC2626) else subColor
                                                    )
                                                }
                                            }
                                            if (!task.isCompleted) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Color.White,
                                                    border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                                                    modifier = Modifier.clickable {
                                                        AcademicWorkspaceState.startFocusSession(
                                                            subject = subj,
                                                            topic = null,
                                                            preset = FocusTimerPreset.POMODORO_25
                                                        )
                                                    }
                                                ) {
                                                    Text(
                                                        text = "Focus",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = AccentBlue,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(AccentBlue))
                                    Text(
                                        text = "ROUTINE CLASSES",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AccentBlue
                                    )
                                }
                            }

                            if (classesOnDay.isEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = LernspaceSurfaceLow,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "No scheduled classes today.",
                                            fontSize = 11.sp,
                                            color = LernspaceTextSecondary,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            } else {
                                items(classesOnDay, key = { it.id }) { c ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = LernspaceSurfaceLow,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = c.subjectName,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LernspaceDark,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (c.room != null) {
                                                    Text(
                                                        text = "${c.room}${if (!c.lecturer.isNullOrBlank()) " · ${c.lecturer}" else ""}",
                                                        fontSize = 10.5.sp,
                                                        color = LernspaceTextSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${c.startTime} - ${c.endTime}",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LernspaceTextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Card 2: Upcoming & Overdue Deadlines
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = LernspaceSurfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                    shadowElevation = 0.5.dp
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Upcoming & Overdue (7 Days)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark
                            )
                            Text(
                                text = "${upcomingDeadlines.size} Tasks",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceTextSecondary
                            )
                        }

                        if (upcomingDeadlines.isEmpty()) {
                            Text(
                                text = "All caught up for the next 7 days!",
                                fontSize = 11.sp,
                                color = LernspaceTextSecondary
                            )
                        } else {
                            upcomingDeadlines.forEach { task ->
                                val parsed = taskDateMap[task.id] ?: todayDate
                                val daysLeft = java.time.temporal.ChronoUnit.DAYS.between(todayDate, parsed)
                                val isOverdue = PlannerDateUtils.isTaskOverdue(
                                    parsed, task.dueTime, task.isCompleted, task.status, todayDate, nowTime
                                )
                                val badgeText = when {
                                    isOverdue -> "Overdue"
                                    daysLeft == 0L -> "Today"
                                    daysLeft == 1L -> "Tomorrow"
                                    else -> "${daysLeft}d"
                                }
                                val badgeColor = when {
                                    isOverdue -> Color(0xFFDC2626)
                                    daysLeft <= 1L -> Color(0xFFD97706)
                                    else -> AccentBlue
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isOverdue) Color(0xFFFEF2F2) else LernspaceSurfaceLow,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isOverdue) Color(0xFFFCA5A5) else LernspaceBorder.copy(alpha = 0.7f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectDate(parsed) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = task.title,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LernspaceDark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${task.subjectName ?: "Umum"} · ${PlannerDateUtils.formatDueDateDisplay(task.dueDate, task.dueDayNumber, todayDate)}, ${task.dueTime}",
                                                fontSize = 10.5.sp,
                                                color = LernspaceTextSecondary
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = badgeColor.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = badgeText,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = badgeColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Drag Ghost Pill
        val activeDragTask = draggingTask
        if (activeDragTask != null) {
            val localOffset = dragPointerRoot - rootOffsetInWindow
            val targetLabel = hoveredDropDate?.let {
                PlannerDateUtils.formatDueDateDisplay(PlannerDateUtils.toIsoDateString(it), it.dayOfMonth, todayDate)
            } ?: "Lepas di tanggal tujuan"

            Surface(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (localOffset.x - 90f).roundToInt(),
                            y = (localOffset.y - 60f).roundToInt()
                        )
                    }
                    .zIndex(50f),
                shape = RoundedCornerShape(10.dp),
                color = LernspaceDark,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.EventRepeat, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Column {
                        Text(
                            text = activeDragTask.title,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "-> $targetLabel",
                            fontSize = 10.sp,
                            color = Color(0xFF93C5FD),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// VIEW: Daftar Semua Tugas (Interactive Task & Assignment Manager)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun TaskListView(
    tasks: List<TaskUiModel>,
    subjects: List<com.lernspace.app.ui.learning.SubjectUi>,
    topics: List<com.lernspace.app.ui.learning.TopicUi>,
    notes: List<NoteUiModel>,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (TaskUiModel) -> Unit,
    onAddNewTask: () -> Unit,
    onOpenNoteForTopic: (topicId: String, topicTitle: String, subjectId: String?, subjectName: String?) -> Unit,
    onViewSyllabus: (String?) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf("ALL") } // "ALL", "PENDING", "OVERDUE", "COMPLETED"
    var selectedPriorityFilter by remember { mutableStateOf("ALL") } // "ALL", "HIGH", "MEDIUM", "LOW"
    var selectedSubjectId by remember { mutableStateOf("ALL") } // "ALL" or subject.id
    var sortBy by remember { mutableStateOf("DUE_DATE") } // "DUE_DATE", "PRIORITY", "TITLE"

    val todayDate = remember { LocalDate.now() }
    val nowTime = remember { LocalTime.now() }

    val totalCount = tasks.size
    val pendingCount = tasks.count { !it.isCompleted && !it.status.equals("COMPLETED", true) && !it.status.equals("CANCELLED", true) }
    val overdueCount = tasks.count { task ->
        val parsed = PlannerDateUtils.parseDueLocalDate(task.dueDate, task.dueDayNumber, todayDate)
        PlannerDateUtils.isTaskOverdue(parsed, task.dueTime, task.isCompleted, task.status, todayDate, nowTime)
    }
    val completedCount = tasks.count { it.isCompleted || it.status.equals("COMPLETED", true) }
    val highPriorityPending = tasks.count { it.priority.uppercase() == "HIGH" && !it.isCompleted && !it.status.equals("CANCELLED", true) }

    // Filtered and sorted tasks
    val filteredTasks = tasks.filter { task ->
        val matchQuery = searchQuery.isBlank() ||
                task.title.contains(searchQuery, ignoreCase = true) ||
                (task.subjectName?.contains(searchQuery, ignoreCase = true) == true) ||
                (task.topicName?.contains(searchQuery, ignoreCase = true) == true) ||
                task.notes.contains(searchQuery, ignoreCase = true)

        val parsed = PlannerDateUtils.parseDueLocalDate(task.dueDate, task.dueDayNumber, todayDate)
        val isOverdue = PlannerDateUtils.isTaskOverdue(parsed, task.dueTime, task.isCompleted, task.status, todayDate, nowTime)

        val matchStatus = when (selectedStatusFilter) {
            "PENDING" -> !task.isCompleted && !task.status.equals("COMPLETED", true) && !task.status.equals("CANCELLED", true)
            "OVERDUE" -> isOverdue
            "COMPLETED" -> task.isCompleted || task.status.equals("COMPLETED", true)
            else -> true
        }

        val matchPriority = when (selectedPriorityFilter) {
            "ALL" -> true
            else -> task.priority.equals(selectedPriorityFilter, ignoreCase = true)
        }

        val matchSubject = when (selectedSubjectId) {
            "ALL" -> true
            else -> task.subjectId == selectedSubjectId
        }

        matchQuery && matchStatus && matchPriority && matchSubject
    }.sortedWith { a, b ->
        val aDate = PlannerDateUtils.parseDueLocalDate(a.dueDate, a.dueDayNumber, todayDate) ?: LocalDate.MAX
        val bDate = PlannerDateUtils.parseDueLocalDate(b.dueDate, b.dueDayNumber, todayDate) ?: LocalDate.MAX
        when (sortBy) {
            "PRIORITY" -> {
                val pA = if (a.priority.uppercase() == "HIGH") 0 else if (a.priority.uppercase() == "MEDIUM") 1 else 2
                val pB = if (b.priority.uppercase() == "HIGH") 0 else if (b.priority.uppercase() == "MEDIUM") 1 else 2
                if (pA != pB) pA.compareTo(pB) else aDate.compareTo(bDate)
            }
            "TITLE" -> a.title.compareTo(b.title, ignoreCase = true)
            else -> {
                if (a.isCompleted != b.isCompleted) {
                    a.isCompleted.compareTo(b.isCompleted)
                } else {
                    val dateCmp = aDate.compareTo(bDate)
                    if (dateCmp != 0) dateCmp else a.dueTime.compareTo(b.dueTime)
                }
            }
        }
    }

    var quickTitle by remember { mutableStateOf("") }
    var quickSubject by remember(subjects.size) { mutableStateOf(subjects.firstOrNull()) }
    var quickDay by remember { mutableIntStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)) }
    val progressRatio = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ── Left 8 Cols: Consolidated Filters + Dense Task List ───────────────
        Surface(
            modifier = Modifier
                .weight(8f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(12.dp),
            color = LernspaceSurfaceCard,
            border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 0.5.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Single Consolidated Filter & Sort Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LernspaceSurfaceLow,
                        border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder)
                    ) {
                        Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(
                                Pair("ALL", "All ($totalCount)"),
                                Pair("PENDING", "Pending ($pendingCount)"),
                                Pair("OVERDUE", "Overdue ($overdueCount)"),
                                Pair("COMPLETED", "Completed ($completedCount)")
                            ).forEach { (key, label) ->
                                val selected = selectedStatusFilter == key
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (selected) Color.White else Color.Transparent,
                                    shadowElevation = if (selected) 1.dp else 0.dp,
                                    modifier = Modifier.clickable { selectedStatusFilter = key }
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            key == "OVERDUE" && overdueCount > 0 -> Color(0xFFDC2626)
                                            selected -> LernspaceDark
                                            else -> LernspaceTextSecondary
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            Pair("DUE_DATE", "Sort Deadline"),
                            Pair("PRIORITY", "Sort Priority")
                        ).forEach { (key, label) ->
                            val selected = sortBy == key
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) AccentBlue.copy(alpha = 0.12f) else Color.Transparent,
                                modifier = Modifier.clickable { sortBy = key }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) AccentBlue else LernspaceTextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Subject Filter Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        val selected = selectedSubjectId == "ALL"
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) LernspaceDark else LernspaceSurfaceLow,
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) LernspaceDark else LernspaceBorder),
                            modifier = Modifier.clickable { selectedSubjectId = "ALL" }
                        ) {
                            Text(
                                text = "All Subjects",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color.White else LernspaceTextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    items(subjects, key = { it.id }) { subject ->
                        val count = tasks.count { it.subjectId == subject.id }
                        val selected = selectedSubjectId == subject.id
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) subject.color else subject.color.copy(alpha = 0.12f),
                            modifier = Modifier.clickable { selectedSubjectId = subject.id }
                        ) {
                            Text(
                                text = "${subject.name.uppercase()} ($count)",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else subject.color,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.6f))

                // Dense Task Rows
                if (filteredTasks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Checklist, null, tint = LernspaceTextSecondary, modifier = Modifier.size(40.dp))
                            Text(
                                text = if (selectedStatusFilter == "COMPLETED") "No completed tasks yet"
                                else if (selectedStatusFilter == "PENDING") "All tasks completed!"
                                else "No tasks yet",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceDark
                            )
                            Button(
                                onClick = onAddNewTask,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White)
                            ) {
                                Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Task", fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredTasks, key = { it.id }) { task ->
                            val matchingSubject = subjects.find { it.id == task.subjectId }
                            val subjectColor = matchingSubject?.color ?: AccentBlue
                            val prioColor = when (task.priority.uppercase()) {
                                "HIGH" -> Color(0xFFDC2626)
                                "MEDIUM" -> Color(0xFFD97706)
                                else -> LernspaceTextSecondary
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (task.isCompleted) LernspaceSurfaceLow.copy(alpha = 0.6f) else Color.White,
                                border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        IconButton(
                                            onClick = { onToggleTask(task.id) },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (task.isCompleted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                                contentDescription = "Tandai Selesai",
                                                tint = if (task.isCompleted) Color(0xFF059669) else LernspaceTextSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = task.title,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (task.isCompleted) LernspaceTextSecondary else LernspaceDark,
                                                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (task.subjectName != null) {
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = subjectColor.copy(alpha = 0.14f)
                                                    ) {
                                                        Text(
                                                            text = task.subjectName.uppercase(),
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = subjectColor,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (!task.isCompleted) {
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = prioColor.copy(alpha = 0.12f)
                                                    ) {
                                                        Text(
                                                            text = task.priority,
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = prioColor,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = if (task.isCompleted) "Selesai · ${task.dueDate}" else "Deadline: ${task.dueDate}, ${task.dueTime} · Estimasi ${task.estimatedMinutes} mnt",
                                                fontSize = 11.sp,
                                                color = LernspaceTextSecondary
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (!task.isCompleted) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = AccentBlue.copy(alpha = 0.1f),
                                                modifier = Modifier.clickable {
                                                    AcademicWorkspaceState.startFocusSession(
                                                        subject = matchingSubject,
                                                        topic = null,
                                                        preset = FocusTimerPreset.POMODORO_25
                                                    )
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(Icons.Filled.PlayArrow, null, tint = AccentBlue, modifier = Modifier.size(14.dp))
                                                    Text("Focus", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = { onDeleteTask(task) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "Hapus Tugas",
                                                tint = LernspaceTextSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Right 4 Cols: Progress Summary + Inline Quick Add Form ────────────
        Column(
            modifier = Modifier
                .weight(4f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card 1: Progress Overview
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = LernspaceSurfaceCard,
                border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                shadowElevation = 0.5.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "This Week's Progress",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        Text(
                            text = "$completedCount / $totalCount",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentBlue
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progressRatio },
                        color = AccentBlue,
                        trackColor = LernspaceSurfaceLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("$totalCount", "Total", LernspaceDark),
                            Triple("$pendingCount", "Pending", Color(0xFFD97706)),
                            Triple("$completedCount", "Done", Color(0xFF059669))
                        ).forEach { (num, lbl, col) ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = LernspaceSurfaceLow,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(num, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = col)
                                    Text(lbl, fontSize = 10.5.sp, color = LernspaceTextSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // Card 2: Inline Quick Add Task
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = LernspaceSurfaceLow,
                border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                shadowElevation = 0.5.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Quick Add Task",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        Text(
                            text = "Add a new task directly without opening a dialog",
                            fontSize = 11.sp,
                            color = LernspaceTextSecondary
                        )
                    }

                    OutlinedTextField(
                        value = quickTitle,
                        onValueChange = { quickTitle = it },
                        placeholder = { Text("Task title or note...", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = AccentBlue,
                            unfocusedBorderColor = LernspaceBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (subjects.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(subjects, key = { it.id }) { s ->
                                val selected = quickSubject?.id == s.id
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) s.color else Color.White,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) s.color else LernspaceBorder),
                                    modifier = Modifier.clickable { quickSubject = s }
                                ) {
                                    Text(
                                        text = s.name,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) Color.White else LernspaceDark,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val currentMonthShort = remember {
                                    YearMonth.now().month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                                }
                                val maxDaysInMonth = remember { YearMonth.now().lengthOfMonth() }
                                Text("Tgl $quickDay $currentMonthShort", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(
                                        Icons.Filled.Remove,
                                        null,
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { if (quickDay > 1) quickDay-- }
                                    )
                                    Icon(
                                        Icons.Filled.Add,
                                        null,
                                        tint = AccentBlue,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable { if (quickDay < maxDaysInMonth) quickDay++ }
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val titleTrimmed = quickTitle.trim()
                            if (titleTrimmed.isNotEmpty()) {
                                val ym = YearMonth.now()
                                val targetDate = ym.atDay(quickDay.coerceIn(1, ym.lengthOfMonth()))
                                val newTask = TaskUiModel(
                                    id = UUID.randomUUID().toString(),
                                    title = titleTrimmed,
                                    subjectId = quickSubject?.id,
                                    subjectName = quickSubject?.name,
                                    topicId = null,
                                    topicName = null,
                                    dueDate = PlannerDateUtils.toIsoDateString(targetDate),
                                    dueDayNumber = targetDate.dayOfMonth,
                                    dueTime = "23:59",
                                    priority = "MEDIUM",
                                    estimatedMinutes = 45,
                                    isCompleted = false,
                                    notes = "",
                                    status = "TODO"
                                )
                                AcademicWorkspaceState.addTask(newTask)
                                quickTitle = ""
                            }
                        },
                        enabled = quickTitle.isNotBlank(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.AddAlert, null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Task", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Task List Item Card
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun TaskListItemCard(
    task: TaskUiModel,
    subjectColor: Color,
    onToggleComplete: () -> Unit,
    onDelete: () -> Unit,
    onOpenNote: () -> Unit,
    onViewSyllabus: () -> Unit
) {
    val isDone = task.isCompleted || task.status.equals("COMPLETED", true)
    val todayDate = remember { LocalDate.now() }
    val nowTime = remember { LocalTime.now() }
    val parsedDue = PlannerDateUtils.parseDueLocalDate(task.dueDate, task.dueDayNumber, todayDate)
    val isOverdue = PlannerDateUtils.isTaskOverdue(parsedDue, task.dueTime, task.isCompleted, task.status, todayDate, nowTime)
    val isNearDue = PlannerDateUtils.isNearDue(parsedDue, task.isCompleted, task.status, todayDate)
    val displayDue = PlannerDateUtils.formatDueDateDisplay(task.dueDate, task.dueDayNumber, todayDate)
    var showStatusMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            isDone -> Color(0xFFF8FAFC)
            isOverdue -> Color(0xFFFEF2F2).copy(alpha = 0.65f)
            else -> Color.White
        },
        border = androidx.compose.foundation.BorderStroke(
            width = if (isDone) 1.dp else 1.5.dp,
            color = when {
                isDone -> LernspaceBorder
                isOverdue -> Color(0xFFDC2626)
                else -> subjectColor.copy(alpha = 0.4f)
            }
        ),
        shadowElevation = if (isDone) 0.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Checkbox button
            IconButton(
                onClick = onToggleComplete,
                modifier = Modifier
                    .size(28.dp)
                    .padding(top = 2.dp)
            ) {
                Icon(
                    imageVector = if (isDone) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = if (isDone) "Selesai" else "Belum Selesai",
                    tint = if (isDone) Color(0xFF16A34A) else LernspaceTextSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Main Info Column
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Top line: Title & Urgency badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = task.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDone) LernspaceTextSecondary else LernspaceDark,
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    // Right Badges
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Priority Badge
                        val priorityBg = when (task.priority.uppercase()) {
                            "HIGH" -> Color(0xFFFEE2E2)
                            "MEDIUM" -> Color(0xFFF1F5F9)
                            else -> Color(0xFFDBEAFE)
                        }
                        val priorityFg = when (task.priority.uppercase()) {
                            "HIGH" -> Color(0xFFDC2626)
                            "MEDIUM" -> Color(0xFF475569)
                            else -> Color(0xFF2563EB)
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isDone) LernspaceSurfaceLow else priorityBg
                        ) {
                            Text(
                                text = "Prio: ${task.priority.uppercase()}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDone) LernspaceTextSecondary else priorityFg,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }

                        // Estimated Minutes Pill
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LernspaceSurfaceLow,
                            border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Filled.Schedule, null, tint = LernspaceTextSecondary, modifier = Modifier.size(11.dp))
                                Text(
                                    text = "${task.estimatedMinutes} Menit",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceTextSecondary
                                )
                            }
                        }

                        // Status Selector Chip (TODO / IN_PROGRESS / COMPLETED / CANCELLED)
                        Box {
                            val statusLabel = when (task.status.uppercase()) {
                                "IN_PROGRESS" -> "In Progress"
                                "COMPLETED" -> "Completed"
                                "CANCELLED" -> "Cancelled"
                                else -> "To Do"
                            }
                            val statusBg = when (task.status.uppercase()) {
                                "IN_PROGRESS" -> Color(0xFFDBEAFE)
                                "COMPLETED" -> Color(0xFFD1FAE5)
                                "CANCELLED" -> Color(0xFFF1F5F9)
                                else -> LernspaceSurfaceLow
                            }
                            val statusFg = when (task.status.uppercase()) {
                                "IN_PROGRESS" -> Color(0xFF1D4ED8)
                                "COMPLETED" -> Color(0xFF059669)
                                "CANCELLED" -> LernspaceTextSecondary
                                else -> LernspaceDark
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = statusBg,
                                border = BorderStroke(1.dp, LernspaceBorder),
                                modifier = Modifier.clickable { showStatusMenu = true }
                            ) {
                                Text(
                                    text = statusLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusFg,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showStatusMenu,
                                onDismissRequest = { showStatusMenu = false }
                            ) {
                                listOf(
                                    "TODO" to "To Do",
                                    "IN_PROGRESS" to "In Progress",
                                    "COMPLETED" to "Completed",
                                    "CANCELLED" to "Cancelled"
                                ).forEach { (code, label) ->
                                    DropdownMenuItem(
                                        text = { Text(label, fontSize = 12.sp) },
                                        onClick = {
                                            showStatusMenu = false
                                            AcademicWorkspaceState.updateTaskStatus(task.id, code)
                                        }
                                    )
                                }
                            }
                        }

                        // Due Date & Time Pill
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = when {
                                isDone -> LernspaceSurfaceLow
                                isOverdue -> Color(0xFFDC2626)
                                isNearDue -> Color(0xFFFEF2F2)
                                else -> Color(0xFFEFF6FF)
                            },
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                when {
                                    isDone -> LernspaceBorder
                                    isOverdue -> Color(0xFFDC2626)
                                    isNearDue -> Color(0xFFFCA5A5)
                                    else -> Color(0xFFBFDBFE)
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isOverdue || isNearDue) Icons.Filled.AddAlert else Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = when {
                                        isDone -> LernspaceTextSecondary
                                        isOverdue -> Color.White
                                        isNearDue -> Color(0xFFDC2626)
                                        else -> AccentBlue
                                    },
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "${if (isOverdue) "OVERDUE • " else ""}$displayDue • ${task.dueTime}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isDone -> LernspaceTextSecondary
                                        isOverdue -> Color.White
                                        isNearDue -> Color(0xFFDC2626)
                                        else -> AccentBlue
                                    }
                                )
                            }
                        }
                    }
                }

                // Middle line: Subject & Topic integration
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (task.subjectName != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = subjectColor.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(subjectColor))
                                Text(
                                    text = task.subjectName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = subjectColor
                                )
                            }
                        }
                    }

                    if (task.topicName != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LernspaceSurfaceLow,
                            border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.clickable { onViewSyllabus() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "📌 Sub-bab: ${task.topicName}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceDark
                                )
                                Text(
                                    text = "• Lihat Silabus",
                                    fontSize = 10.sp,
                                    color = AccentBlue,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // Action: Write/Open Note on Canvas for this Task
                    OutlinedButton(
                        onClick = onOpenNote,
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(28.dp)
                    ) {
                        Icon(Icons.Filled.Draw, null, modifier = Modifier.size(13.dp), tint = AccentBlue)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Catatan Canvas", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                    }

                    // Delete Task button
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Hapus Tugas",
                            tint = LernspaceTextSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                // Notes / Instruction snippet if present
                if (task.notes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = LernspaceSurfaceLow,
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, LernspaceBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Catatan:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LernspaceTextSecondary)
                            Text(
                                text = task.notes,
                                fontSize = 11.sp,
                                color = LernspaceDark
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// VIEW 2: Jadwal Mapel Mingguan Timetable Grid
// Lebar blok = kolom hari, Tinggi blok = durasi pelajaran (proporsional waktu)
// ─────────────────────────────────────────────────────────────────────────────

private fun parseTimeToMinutes(t: String): Int {
    val parts = t.split(":")
    val h = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 0
    val m = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
    return h * 60 + m
}

private fun formatMinutesToTime(mins: Int): String {
    val h = (mins / 60) % 24
    val m = mins % 60
    return String.format(Locale.US, "%02d:%02d", h, m)
}

@Composable
private fun WeeklyTimetableBuilderView(
    weeklyClasses: List<WeeklyClassUi>,
    subjects: List<com.lernspace.app.ui.learning.SubjectUi>,
    onAddClass: () -> Unit,
    onOpenImportKrs: () -> Unit = {},
    onFillFreeSlot: () -> Unit = {},
    onEditClass: (WeeklyClassUi) -> Unit = {},
    onDeleteClass: (WeeklyClassUi) -> Unit
) {
    val weekDays = listOf(
        Pair(1, "Senin"),
        Pair(2, "Selasa"),
        Pair(3, "Rabu"),
        Pair(4, "Kamis"),
        Pair(5, "Jumat"),
        Pair(6, "Sabtu"),
        Pair(7, "Minggu")
    )

    // Dynamic hour range: at least 07:00 to 20:00, or expands if classes fall outside
    val minClassHour = weeklyClasses.mapNotNull { it.startTime.split(":").firstOrNull()?.trim()?.toIntOrNull() }.minOrNull() ?: 7
    val maxClassHour = weeklyClasses.mapNotNull { it.endTime.split(":").firstOrNull()?.trim()?.toIntOrNull() }.maxOrNull() ?: 18
    val startHour = minOf(7, minClassHour)
    val endHour = maxOf(20, maxClassHour + 1)
    val totalHours = endHour - startHour
    val hourSlots = (startHour until endHour).toList()

    val hourHeight = 60.dp // 1 hour = 60dp => 1 minute = 1dp!
    val totalGridHeight = (totalHours * 60).dp

    val timeColWidth = 64.dp
    val dayColWidth = 148.dp

    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dayColWidthPx = with(density) { dayColWidth.toPx() }
    val latestWeeklyClasses by rememberUpdatedState(weeklyClasses)

    val todayDayOfWeek = remember { LocalDate.now().dayOfWeek.value } // 1=Mon .. 7=Sun
    val now = LocalTime.now()
    val currentMinsNow = now.hour * 60 + now.minute

    // Conflict detection across all weekly classes (CAL-10)
    val conflictingClassIds = remember(weeklyClasses.toList()) {
        val ids = mutableSetOf<String>()
        (1..7).forEach { day ->
            val dayList = weeklyClasses.filter { it.dayOfWeek == day }.map {
                ScheduleMathUtils.TimeBlockInterval(
                    id = it.id,
                    startMinutes = ScheduleMathUtils.parseTimeHHmm(it.startTime),
                    endMinutes = ScheduleMathUtils.parseTimeHHmm(it.endTime)
                )
            }
            dayList.forEach { block ->
                if (ScheduleMathUtils.findConflictingIds(block.id, block.startMinutes, block.endMinutes, dayList).isNotEmpty()) {
                    ids.add(block.id)
                }
            }
        }
        ids.toSet()
    }

    // Drag-to-reschedule state (CAL-08)
    var draggingClass by remember { mutableStateOf<WeeklyClassUi?>(null) }
    var dragTargetDay by remember { mutableIntStateOf(1) }
    var dragTargetStartMins by remember { mutableIntStateOf(0) }
    var dragTargetEndMins by remember { mutableIntStateOf(0) }
    var dragTargetConflicts by remember { mutableIntStateOf(0) }

    val todayClasses = weeklyClasses.filter { it.dayOfWeek == todayDayOfWeek }.sortedBy { parseTimeToMinutes(it.startTime) }
    val freeSlotsToday = remember(todayClasses) {
        val slots = mutableListOf<Pair<String, String>>()
        val busy = todayClasses.map { parseTimeToMinutes(it.startTime) to parseTimeToMinutes(it.endTime) }.sortedBy { it.first }
        var cursor = 8 * 60
        val dayEnd = 20 * 60
        for ((s, e) in busy) {
            if (s - cursor >= 45) {
                slots.add(formatMinutesToTime(cursor) to formatMinutesToTime(s))
            }
            if (e > cursor) cursor = e
        }
        if (dayEnd - cursor >= 45) {
            slots.add(formatMinutesToTime(cursor) to formatMinutesToTime(dayEnd))
        }
        slots.take(3)
    }
    val timeNowFormatted = String.format(java.util.Locale.getDefault(), "%02d:%02d", now.hour, now.minute)

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ── Left 9 Cols: Weekly Timetable Grid ────────────────────────────────
        Surface(
            modifier = Modifier
                .weight(9f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(12.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 0.5.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Weekly Class Timetable",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder)
                        ) {
                            Text(
                                text = "${weeklyClasses.size} Classes",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceTextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (conflictingClassIds.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFFFEE2E2),
                                border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.Warning, null, tint = Color(0xFFDC2626), modifier = Modifier.size(11.dp))
                                    Text(
                                        text = "${conflictingClassIds.size} Bentrok",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDC2626)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Tahan & seret blok kelas untuk pindah jam/hari (snap 15m)",
                        fontSize = 11.sp,
                        color = LernspaceTextSecondary
                    )
                }

                if (draggingClass != null) {
                    val active = draggingClass!!
                    val dayName = weekDays.find { it.first == dragTargetDay }?.second ?: "Hari $dragTargetDay"
                    val hasConflict = dragTargetConflicts > 0
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (hasConflict) Color(0xFFFEF2F2) else Color(0xFFEFF6FF),
                        border = BorderStroke(1.dp, if (hasConflict) Color(0xFFDC2626) else AccentBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Geser ${active.subjectName} -> $dayName ${ScheduleMathUtils.formatTimeHHmm(dragTargetStartMins)} - ${ScheduleMathUtils.formatTimeHHmm(dragTargetEndMins)}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (hasConflict) Color(0xFFDC2626) else Color(0xFF059669)
                            ) {
                                Text(
                                    text = if (hasConflict) "Bentrok ($dragTargetConflicts)" else "Bebas Bentrok",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

            // Continuous Schedule Grid Container
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = LernspaceSurfaceCard,
                border = BorderStroke(1.dp, LernspaceBorder)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // ── 1. Top Pinned Row: [ JAM ] + Day Headers (scrolls horizontally in sync) ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LernspaceSurfaceLow)
                            .border(BorderStroke(0.5.dp, LernspaceBorder))
                    ) {
                        // Top-left corner box (Pinned above Time Column)
                        Box(
                            modifier = Modifier
                                .width(timeColWidth)
                                .height(44.dp)
                                .background(LernspaceSurfaceLow)
                                .border(BorderStroke(0.5.dp, LernspaceBorder)),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.AccessTime, null, tint = LernspaceTextSecondary, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "JAM",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark
                                )
                            }
                        }

                        // Day Headers Row (horizontal scroll synchronized)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(horizontalScrollState)
                        ) {
                            weekDays.forEach { (dayIndex, dayName) ->
                                val dayClassesCount = weeklyClasses.count { it.dayOfWeek == dayIndex }
                                val isToday = dayIndex == todayDayOfWeek

                                Box(
                                    modifier = Modifier
                                        .width(dayColWidth)
                                        .height(44.dp)
                                        .background(if (isToday) LernspaceDark else LernspaceSurfaceLow)
                                        .border(BorderStroke(0.5.dp, LernspaceBorder)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = dayName.uppercase(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isToday) Color.White else LernspaceDark
                                        )
                                        if (isToday) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color.White.copy(alpha = 0.2f)
                                            ) {
                                                Text(
                                                    text = "HARI INI",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else if (dayClassesCount > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = LernspaceDark.copy(alpha = 0.08f)
                                            ) {
                                                Text(
                                                    text = "$dayClassesCount",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LernspaceDark,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ── 2. Grid Body: Time Column + Days Matrix (scrolls vertically in sync) ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(verticalScrollState)
                    ) {
                        // Leftmost Column: Hourly Time Labels (Pinned horizontally, scrolls vertically)
                        Box(
                            modifier = Modifier
                                .width(timeColWidth)
                                .height(totalGridHeight)
                                .background(LernspaceSurfaceLow)
                                .border(BorderStroke(0.5.dp, LernspaceBorder))
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                hourSlots.forEach { hour ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(hourHeight)
                                            .border(BorderStroke(0.5.dp, LernspaceBorder.copy(alpha = 0.35f)))
                                            .padding(top = 4.dp, end = 6.dp),
                                        contentAlignment = Alignment.TopEnd
                                    ) {
                                        Text(
                                            text = String.format(Locale.US, "%02d:00", hour),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LernspaceTextSecondary
                                        )
                                    }
                                }
                            }

                            // Current time badge floating on the Time Column ruler
                            if (now.hour in startHour until endHour) {
                                val currentTopMins = currentMinsNow - (startHour * 60)
                                if (currentTopMins in 0..(totalHours * 60)) {
                                    Surface(
                                        modifier = Modifier
                                            .offset(y = (currentTopMins - 10).dp, x = 6.dp)
                                            .zIndex(30f),
                                        shape = RoundedCornerShape(4.dp),
                                        color = AccentRed,
                                        shadowElevation = 2.dp
                                    ) {
                                        Text(
                                            text = String.format(Locale.US, "%02d:%02d", now.hour, now.minute),
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Days Columns Container (scrolls horizontally with horizontalScrollState)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(horizontalScrollState)
                        ) {
                            weekDays.forEach { (dayIndex, _) ->
                                val isToday = dayIndex == todayDayOfWeek
                                val classesThisDay = weeklyClasses.filter { it.dayOfWeek == dayIndex }.sortedBy { it.startTime }

                                Box(
                                    modifier = Modifier
                                        .width(dayColWidth)
                                        .height(totalGridHeight)
                                        .background(if (isToday) LernspaceSurfaceLow.copy(alpha = 0.3f) else Color.Transparent)
                                        .border(BorderStroke(0.5.dp, LernspaceBorder.copy(alpha = 0.35f)))
                                ) {
                                    // 1. Horizontal hour slot guidelines
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        hourSlots.forEach { _ ->
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(hourHeight)
                                                    .border(BorderStroke(0.5.dp, LernspaceBorder.copy(alpha = 0.25f)))
                                            )
                                        }
                                    }

                                    // 2. Class Duration Blocks
                                    classesThisDay.forEach { c ->
                                        val sMins = parseTimeToMinutes(c.startTime)
                                        val eMins = parseTimeToMinutes(c.endTime)
                                        val duration = (eMins - sMins).coerceAtLeast(30)
                                        val topMins = (sMins - (startHour * 60)).coerceAtLeast(0)

                                        val topOffsetDp = topMins.dp
                                        val blockHeightDp = duration.dp

                                        // Overlap detection for side-by-side positioning
                                        val overlaps = classesThisDay.filter { other ->
                                            val os = parseTimeToMinutes(other.startTime)
                                            val oe = parseTimeToMinutes(other.endTime)
                                            maxOf(sMins, os) < minOf(eMins, oe)
                                        }
                                        val colIndex = overlaps.indexOf(c).coerceAtLeast(0)
                                        val colCount = overlaps.size.coerceAtLeast(1)

                                        val subj = subjects.find { it.id == c.subjectId }
                                        val subColor = subj?.color ?: Color(0xFF2563EB)
                                        val isConflicting = conflictingClassIds.contains(c.id)
                                        val isBeingDragged = draggingClass?.id == c.id
                                        val latestClass by rememberUpdatedState(c)

                                        WeeklyClassDurationCard(
                                            wClass = c,
                                            subjectColor = subColor,
                                            topOffsetDp = topOffsetDp,
                                            blockHeightDp = blockHeightDp,
                                            colIndex = colIndex,
                                            colCount = colCount,
                                            dayWidth = dayColWidth,
                                            isConflicting = isConflicting,
                                            isBeingDragged = isBeingDragged,
                                            onDragModifier = Modifier.pointerInput(c.id, c.dayOfWeek, c.startTime, c.endTime) {
                                                var accumX = 0f
                                                var accumY = 0f
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        accumX = 0f
                                                        accumY = 0f
                                                        val cur = latestClass
                                                        val origS = ScheduleMathUtils.parseTimeHHmm(cur.startTime)
                                                        val origE = ScheduleMathUtils.parseTimeHHmm(cur.endTime)
                                                        draggingClass = cur
                                                        dragTargetDay = cur.dayOfWeek
                                                        dragTargetStartMins = origS
                                                        dragTargetEndMins = origE
                                                        val others = latestWeeklyClasses.filter { it.dayOfWeek == cur.dayOfWeek }.map {
                                                            ScheduleMathUtils.TimeBlockInterval(
                                                                it.id,
                                                                ScheduleMathUtils.parseTimeHHmm(it.startTime),
                                                                ScheduleMathUtils.parseTimeHHmm(it.endTime)
                                                            )
                                                        }
                                                        dragTargetConflicts = ScheduleMathUtils.findConflictingIds(cur.id, origS, origE, others).size
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        accumX += dragAmount.x
                                                        accumY += dragAmount.y
                                                        val cur = latestClass
                                                        val origS = ScheduleMathUtils.parseTimeHHmm(cur.startTime)
                                                        val origE = ScheduleMathUtils.parseTimeHHmm(cur.endTime)
                                                        val deltaDays = (accumX / dayColWidthPx).roundToInt()
                                                        val targetDay = (cur.dayOfWeek + deltaDays).coerceIn(1, 7)
                                                        val deltaMins = (accumY / density.density).roundToInt()
                                                        val (newS, newE) = ScheduleMathUtils.rescheduleTimeRange(
                                                            originalStartMins = origS,
                                                            originalEndMins = origE,
                                                            deltaMinutes = deltaMins,
                                                            stepMinutes = 15,
                                                            minStartMins = startHour * 60,
                                                            maxEndMins = endHour * 60
                                                        )
                                                        dragTargetDay = targetDay
                                                        dragTargetStartMins = newS
                                                        dragTargetEndMins = newE
                                                        val others = latestWeeklyClasses.filter { it.dayOfWeek == targetDay }.map {
                                                            ScheduleMathUtils.TimeBlockInterval(
                                                                it.id,
                                                                ScheduleMathUtils.parseTimeHHmm(it.startTime),
                                                                ScheduleMathUtils.parseTimeHHmm(it.endTime)
                                                            )
                                                        }
                                                        dragTargetConflicts = ScheduleMathUtils.findConflictingIds(cur.id, newS, newE, others).size
                                                    },
                                                    onDragEnd = {
                                                        val cur = latestClass
                                                        val newStartStr = ScheduleMathUtils.formatTimeHHmm(dragTargetStartMins)
                                                        val newEndStr = ScheduleMathUtils.formatTimeHHmm(dragTargetEndMins)
                                                        if (dragTargetDay != cur.dayOfWeek || newStartStr != cur.startTime || newEndStr != cur.endTime) {
                                                            AcademicWorkspaceState.rescheduleWeeklyClass(
                                                                classId = cur.id,
                                                                newDayOfWeek = dragTargetDay,
                                                                newStartTime = newStartStr,
                                                                newEndTime = newEndStr
                                                            )
                                                            val dayLabel = weekDays.find { it.first == dragTargetDay }?.second ?: ""
                                                            Toast.makeText(context, "${cur.subjectName} dipindah ke $dayLabel $newStartStr-$newEndStr", Toast.LENGTH_SHORT).show()
                                                        }
                                                        draggingClass = null
                                                    },
                                                    onDragCancel = {
                                                        draggingClass = null
                                                    }
                                                )
                                            },
                                            onClick = { onEditClass(c) },
                                            onDelete = { onDeleteClass(c) }
                                        )
                                    }

                                    // 2b. Live Drop Target Ghost during drag-to-reschedule
                                    val dragged = draggingClass
                                    if (dragged != null && dragTargetDay == dayIndex) {
                                        val ghostTop = (dragTargetStartMins - startHour * 60).coerceAtLeast(0).dp
                                        val ghostHeight = (dragTargetEndMins - dragTargetStartMins).coerceAtLeast(30).dp
                                        val hasConflict = dragTargetConflicts > 0
                                        Surface(
                                            modifier = Modifier
                                                .offset(x = 2.dp, y = ghostTop)
                                                .width(dayColWidth - 4.dp)
                                                .height(ghostHeight)
                                                .zIndex(25f),
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (hasConflict) Color(0xFFDC2626).copy(alpha = 0.18f) else AccentBlue.copy(alpha = 0.20f),
                                            border = BorderStroke(2.dp, if (hasConflict) Color(0xFFDC2626) else AccentBlue)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(6.dp),
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = dragged.subjectName,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LernspaceDark,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${ScheduleMathUtils.formatTimeHHmm(dragTargetStartMins)} - ${ScheduleMathUtils.formatTimeHHmm(dragTargetEndMins)}",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (hasConflict) Color(0xFFDC2626) else AccentBlue
                                                )
                                            }
                                        }
                                    }

                                    // 3. Current time red indicator line (Drawn ON TOP of all class blocks!)
                                            if (isToday && now.hour in startHour until endHour) {
                                                val currentTopMins = currentMinsNow - (startHour * 60)
                                                if (currentTopMins in 0..(totalHours * 60)) {
                                                    val currentLineTop = (currentTopMins - 1).dp
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .offset(y = currentLineTop)
                                                            .zIndex(30f),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(AccentRed)
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(2.5.dp)
                                                                .background(AccentRed)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

        // ── Right 3 Cols: Kelas Hari Ini + Slot Kosong Terdeteksi ─────────────
        Column(
            modifier = Modifier
                .weight(3f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card 1: Kelas Hari Ini
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = LernspaceSurfaceCard,
                border = BorderStroke(1.dp, LernspaceBorder),
                shadowElevation = 0.5.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today's Classes", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        Text(timeNowFormatted, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentRed)
                    }

                    if (todayClasses.isEmpty()) {
                        Text(
                            text = "No scheduled classes today.",
                            fontSize = 11.sp,
                            color = LernspaceTextSecondary
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(todayClasses, key = { it.id }) { c ->
                                val sMins = parseTimeToMinutes(c.startTime)
                                val eMins = parseTimeToMinutes(c.endTime)
                                val isDone = currentMinsNow >= eMins
                                val isOngoing = currentMinsNow in sMins until eMins
                                val subjColor = subjects.find { it.id == c.subjectId }?.color ?: AccentBlue
                                val statusLabel = when {
                                    isDone -> "SELESAI · ${c.startTime}"
                                    isOngoing -> "BERLANGSUNG · ${c.startTime}"
                                    else -> "BERIKUTNYA · ${c.startTime}"
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isDone) LernspaceSurfaceLow else subjColor.copy(alpha = 0.1f),
                                    border = BorderStroke(1.dp, if (isDone) LernspaceBorder else subjColor.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = statusLabel,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDone) LernspaceTextSecondary else subjColor
                                        )
                                        Text(
                                            text = c.subjectName,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LernspaceDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!c.room.isNullOrBlank()) {
                                            Text(
                                                text = "${c.room}${if (!c.lecturer.isNullOrBlank()) " · ${c.lecturer}" else ""}",
                                                fontSize = 10.5.sp,
                                                color = LernspaceTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Card 2: Slot Kosong Terdeteksi
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = LernspaceSurfaceLow,
                border = BorderStroke(1.dp, LernspaceBorder),
                shadowElevation = 0.5.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Free Slots Detected", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        Text("Great for self-study sessions", fontSize = 10.5.sp, color = LernspaceTextSecondary)
                    }

                    freeSlotsToday.forEach { (startStr, endStr) ->
                        val mins = (parseTimeToMinutes(endStr) - parseTimeToMinutes(startStr)).coerceAtLeast(0)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("$startStr – $endStr", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
                                    Text("$mins min available", fontSize = 10.sp, color = LernspaceTextSecondary)
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = AccentBlue,
                                    modifier = Modifier.clickable { onFillFreeSlot() }
                                ) {
                                    Text(
                                        text = "Fill",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Weekly Class Duration Block (Tinggi = Durasi, Lebar = Kolom Hari)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun WeeklyClassDurationCard(
    wClass: WeeklyClassUi,
    subjectColor: Color,
    topOffsetDp: androidx.compose.ui.unit.Dp,
    blockHeightDp: androidx.compose.ui.unit.Dp,
    colIndex: Int,
    colCount: Int,
    dayWidth: androidx.compose.ui.unit.Dp,
    isConflicting: Boolean = false,
    isBeingDragged: Boolean = false,
    onDragModifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onDelete: () -> Unit
) {
    val usableDayWidth = dayWidth - 4.dp
    val blockWidth = if (colCount > 1) usableDayWidth / colCount else usableDayWidth
    val xOffset = if (colCount > 1) (blockWidth * colIndex) + 2.dp else 2.dp

    Surface(
        modifier = Modifier
            .offset(x = xOffset, y = topOffsetDp)
            .width(blockWidth)
            .height(blockHeightDp)
            .padding(1.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(onDragModifier)
            .clickable(onClick = onClick)
            .border(
                width = if (isConflicting || isBeingDragged) 2.dp else 1.dp,
                color = when {
                    isBeingDragged -> AccentBlue
                    isConflicting -> Color(0xFFDC2626)
                    else -> subjectColor.copy(alpha = 0.5f)
                },
                shape = RoundedCornerShape(8.dp)
            ),
        color = if (isBeingDragged) Color(0xFFEFF6FF) else LernspaceSurfaceCard,
        shadowElevation = if (isBeingDragged) 4.dp else 0.5.dp
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Left color ribbon
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(if (isConflicting) Color(0xFFDC2626) else subjectColor)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isConflicting) Color(0xFFFEE2E2).copy(alpha = 0.4f) else subjectColor.copy(alpha = 0.08f))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top: Time Range & Delete Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (isConflicting) Color(0xFFDC2626) else subjectColor.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "${wClass.startTime} - ${wClass.endTime}",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isConflicting) Color.White else LernspaceDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                        if (isConflicting) {
                            Text(
                                text = "BENTROK",
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Hapus",
                            tint = LernspaceTextSecondary,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }

                // Middle: Subject Name & Code
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = wClass.subjectName,
                        fontSize = if (blockHeightDp >= 60.dp) 11.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark,
                        maxLines = if (blockHeightDp >= 80.dp) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 13.sp
                    )
                    Text(
                        text = wClass.subjectCode,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = subjectColor,
                        maxLines = 1
                    )
                }

                // Bottom: Room / Lecturer / Type (only if height allows >= 65dp)
                if (blockHeightDp >= 65.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!wClass.room.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Icon(Icons.Filled.LocationOn, null, tint = LernspaceTextSecondary, modifier = Modifier.size(9.dp))
                                Text(
                                    text = wClass.room,
                                    fontSize = 8.sp,
                                    color = LernspaceTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (blockHeightDp >= 90.dp && !wClass.type.isNullOrBlank()) {
                            Text(
                                text = wClass.type,
                                fontSize = 8.sp,
                                color = LernspaceTextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// VIEW 3: Day Agenda & Auto-Schedule (Timeline Harian & Mesin Jadwal Otomatis)
// ─────────────────────────────────────────────────────────────────────────────

private sealed class AgendaEntry {
    abstract val sortTime: String
    abstract val entryId: String

    data class ClassEntry(val wClass: WeeklyClassUi) : AgendaEntry() {
        override val sortTime: String get() = wClass.startTime
        override val entryId: String get() = "class_${wClass.id}"
    }

    data class PlannerEntry(val item: PlannerItemUi) : AgendaEntry() {
        override val sortTime: String get() = item.startTime
        override val entryId: String get() = "planner_${item.id}"
    }

    data class TaskEntry(val task: TaskUiModel) : AgendaEntry() {
        override val sortTime: String get() = task.dueTime.ifBlank { "23:59" }
        override val entryId: String get() = "task_${task.id}"
    }
}

private data class RecommendedSlot(
    val startTime: String,
    val endTime: String,
    val reason: String
)


private fun calculateRecommendedSlot(
    dayClasses: List<WeeklyClassUi>,
    dayPlannerItems: List<PlannerItemUi>,
    durationMinutes: Int
): RecommendedSlot {
    val studyWindowStart = 8 * 60
    val studyWindowEnd = 22 * 60
    val buffer = 15

    val occupied = mutableListOf<Pair<Int, Int>>()
    dayClasses.forEach { c ->
        val s = parseTimeToMinutes(c.startTime)
        val e = parseTimeToMinutes(c.endTime)
        if (e > s) occupied.add(Pair(s, e))
    }
    dayPlannerItems.forEach { p ->
        val s = parseTimeToMinutes(p.startTime)
        val e = parseTimeToMinutes(p.endTime)
        if (e > s) occupied.add(Pair(s, e))
    }
    occupied.sortBy { it.first }

    if (occupied.isEmpty()) {
        val startMins = 9 * 60
        val endMins = startMins + durationMinutes
        return RecommendedSlot(
            startTime = formatMinutesToTime(startMins),
            endTime = formatMinutesToTime(endMins),
            reason = "Hari bebas kelas kuliah. Slot fokus optimal di pagi hari dengan buffer istirahat teratur."
        )
    }

    // Try before first block
    val first = occupied.first()
    if (first.first - studyWindowStart >= durationMinutes + buffer) {
        val startMins = studyWindowStart
        val endMins = startMins + durationMinutes
        return RecommendedSlot(
            startTime = formatMinutesToTime(startMins),
            endTime = formatMinutesToTime(endMins),
            reason = "Slot fokus pagi sebelum jadwal kelas pertama dimulai (buffer ${first.first - endMins}m)."
        )
    }

    // Between blocks
    for (i in 0 until occupied.size - 1) {
        val currentEnd = occupied[i].second
        val nextStart = occupied[i + 1].first
        val gap = nextStart - currentEnd
        if (gap >= durationMinutes + (2 * buffer)) {
            val startMins = currentEnd + buffer
            val endMins = startMins + durationMinutes
            val prevClass = dayClasses.find { parseTimeToMinutes(it.endTime) == currentEnd }
            val classNote = if (prevClass != null) "setelah kelas ${prevClass.subjectName}" else "di antara jadwal kuliah"
            return RecommendedSlot(
                startTime = formatMinutesToTime(startMins),
                endTime = formatMinutesToTime(endMins),
                reason = "Terdeteksi jeda luang ${gap}m $classNote. Waktu bebas bentrok ideal untuk belajar mandiri."
            )
        }
    }

    // After last block
    val last = occupied.last()
    if (studyWindowEnd - last.second >= durationMinutes + buffer) {
        val startMins = last.second + buffer
        val endMins = startMins + durationMinutes
        val prevClass = dayClasses.find { parseTimeToMinutes(it.endTime) == last.second }
        val classNote = if (prevClass != null) "setelah kelas ${prevClass.subjectName} usai" else "setelah seluruh kegiatan hari ini"
        return RecommendedSlot(
            startTime = formatMinutesToTime(startMins),
            endTime = formatMinutesToTime(endMins),
            reason = "Slot review sore/malam $classNote. Cocok untuk penguatan materi yang baru dipelajari."
        )
    }

    // Fallback slot
    return RecommendedSlot(
        startTime = "19:30",
        endTime = formatMinutesToTime(19 * 60 + 30 + durationMinutes),
        reason = "Slot sesi malam bebas bentrok setelah seluruh jadwal perkuliahan hari ini."
    )
}

@Composable
private fun DayAgendaView(
    scheduleItems: List<PlannerItemUi>,
    weeklyClasses: List<WeeklyClassUi>,
    tasks: List<TaskUiModel>,
    subjects: List<com.lernspace.app.ui.learning.SubjectUi>,
    selectedDayOffset: Int,
    onSelectDayOffset: (Int) -> Unit,
    onAcceptSuggestion: (String) -> Unit,
    onTogglePlannerComplete: (PlannerItemUi) -> Unit,
    onToggleTaskComplete: (String) -> Unit,
    onOpenNoteForSubject: (subjectId: String?, subjectName: String?) -> Unit,
    onOpenNoteForTopic: (topicId: String, topicTitle: String, subjectId: String?, subjectName: String?) -> Unit,
    onViewInSyllabus: (String?) -> Unit,
    onAutoSchedule: () -> Unit,
    onAddManualAgenda: () -> Unit,
    onRescheduleItem: (PlannerItemUi, String, String) -> Unit,
    onDeleteItem: (PlannerItemUi) -> Unit
) {
    val today = remember { LocalDate.now() }
    val dayOffsets = remember { (0..6).toList() }

    val selectedDate = remember(selectedDayOffset) { today.plusDays(selectedDayOffset.toLong()) }
    val selectedDayOfWeek = selectedDate.dayOfWeek.value // 1 = Monday, 7 = Sunday

    // 1. Weekly classes for this weekday
    val dayClasses = weeklyClasses.filter { it.dayOfWeek == selectedDayOfWeek }.sortedBy { it.startTime }

    // 2. Specific planner items / auto-study sessions scheduled for this day
    val dayPlannerItems = scheduleItems.filter {
        it.dayOffset == selectedDayOffset || (it.dayOfWeek == selectedDayOfWeek && it.dayOffset == -1)
    }.sortedBy { it.startTime }

    // 3. Tasks due on this exact date
    val dayTasks = tasks.filter { task ->
        PlannerDateUtils.parseDueLocalDate(task.dueDate, task.dueDayNumber, today) == selectedDate
    }.sortedBy { it.dueTime }

    // Overlap / conflict detection across day classes + planner items (CAL-10)
    val dayIntervals = remember(dayClasses, dayPlannerItems) {
        dayClasses.map {
            ScheduleMathUtils.TimeBlockInterval(
                id = "class_${it.id}",
                startMinutes = ScheduleMathUtils.parseTimeHHmm(it.startTime),
                endMinutes = ScheduleMathUtils.parseTimeHHmm(it.endTime)
            )
        } + dayPlannerItems.map {
            ScheduleMathUtils.TimeBlockInterval(
                id = "planner_${it.id}",
                startMinutes = ScheduleMathUtils.parseTimeHHmm(it.startTime),
                endMinutes = ScheduleMathUtils.parseTimeHHmm(it.endTime)
            )
        }
    }
    val conflictingEntryIds = remember(dayIntervals) {
        dayIntervals.filter { block ->
            ScheduleMathUtils.findConflictingIds(block.id, block.startMinutes, block.endMinutes, dayIntervals).isNotEmpty()
        }.map { it.id }.toSet()
    }

    // Combined unified chronological timeline
    val allDayEntries = (dayClasses.map { AgendaEntry.ClassEntry(it) } +
        dayPlannerItems.map { AgendaEntry.PlannerEntry(it) } +
        dayTasks.map { AgendaEntry.TaskEntry(it) }).sortedBy { it.sortTime }

    var viewMode by remember { mutableStateOf("TIMELINE") } // "TIMELINE" (drag) vs "LIST"
    var selectedFilter by remember { mutableStateOf("ALL") } // "ALL", "CLASSES", "STUDY", "TASKS"

    val filteredEntries = when (selectedFilter) {
        "CLASSES" -> allDayEntries.filterIsInstance<AgendaEntry.ClassEntry>()
        "STUDY" -> allDayEntries.filterIsInstance<AgendaEntry.PlannerEntry>()
        "TASKS" -> allDayEntries.filterIsInstance<AgendaEntry.TaskEntry>()
        else -> allDayEntries
    }

    val studyMinutesPlanned = dayPlannerItems.sumOf {
        (parseTimeToMinutes(it.endTime) - parseTimeToMinutes(it.startTime)).coerceAtLeast(30)
    }
    val studyHoursPlanned = studyMinutesPlanned / 60f
    val targetStudyHours = 3.5f
    val smartRecommendations = remember(tasks.toList(), today) {
        tasks.filter { !it.isCompleted && !it.status.equals("CANCELLED", true) }
            .sortedBy { PlannerDateUtils.parseDueLocalDate(it.dueDate, it.dueDayNumber, today) ?: LocalDate.MAX }
            .take(3)
    }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ── Left 8 Cols: 7-Day Strip + Category Filters + Dense Timeline ──────
        Surface(
            modifier = Modifier
                .weight(8f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(12.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 0.5.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Compact 7-Day Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dayOffsets.forEach { offset ->
                        val targetDate = today.plusDays(offset.toLong())
                        val shortDay = when (targetDate.dayOfWeek) {
                            DayOfWeek.MONDAY -> "Mon"
                            DayOfWeek.TUESDAY -> "Tue"
                            DayOfWeek.WEDNESDAY -> "Wed"
                            DayOfWeek.THURSDAY -> "Thu"
                            DayOfWeek.FRIDAY -> "Fri"
                            DayOfWeek.SATURDAY -> "Sat"
                            DayOfWeek.SUNDAY -> "Sun"
                        }
                        val monthName = when (targetDate.monthValue) {
                            1 -> "Jan"; 2 -> "Feb"; 3 -> "Mar"; 4 -> "Apr"; 5 -> "May"; 6 -> "Jun"
                            7 -> "Jul"; 8 -> "Aug"; 9 -> "Sep"; 10 -> "Oct"; 11 -> "Nov"; 12 -> "Dec"
                            else -> ""
                        }
                        val topLabel = when (offset) {
                            0 -> "Today"
                            1 -> "Tomorrow"
                            else -> shortDay
                        }
                        val bottomLabel = if (offset <= 1) "$shortDay, ${targetDate.dayOfMonth}" else "${targetDate.dayOfMonth} $monthName"
                        val isSelected = selectedDayOffset == offset

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) LernspaceDark else LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectDayOffset(offset) }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = topLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isSelected) Color.White.copy(alpha = 0.8f) else LernspaceTextSecondary
                                )
                                Text(
                                    text = bottomLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else LernspaceDark
                                )
                            }
                        }
                    }
                }

                // Category Filter Row + Timeline/List Mode Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (viewMode == "LIST") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                Triple("ALL", "All", allDayEntries.size),
                                Triple("CLASSES", "Classes", dayClasses.size),
                                Triple("STUDY", "Auto-Study", dayPlannerItems.size),
                                Triple("TASKS", "Tasks", dayTasks.size)
                            ).forEach { (key, label, count) ->
                                val isSelected = selectedFilter == key
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isSelected) AccentBlue.copy(alpha = 0.12f) else Color.Transparent,
                                    modifier = Modifier.clickable { selectedFilter = key }
                                ) {
                                    Text(
                                        text = "$label ($count)",
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) AccentBlue else LernspaceTextSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${dayClasses.size} Classes · ${dayPlannerItems.size} Study · ${dayTasks.size} Tasks",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceTextSecondary
                            )
                            if (conflictingEntryIds.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFFEE2E2),
                                    border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                                ) {
                                    Text(
                                        text = "${conflictingEntryIds.size} Bentrok",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDC2626),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    // View Mode Switch (Timeline Drag vs List)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder)
                    ) {
                        Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf("TIMELINE" to "Timeline (Drag)", "LIST" to "List").forEach { (mode, label) ->
                                val active = viewMode == mode
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (active) Color.White else Color.Transparent,
                                    shadowElevation = if (active) 1.dp else 0.dp,
                                    modifier = Modifier.clickable { viewMode = mode }
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 10.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) LernspaceDark else LernspaceTextSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.6f))

                // Timeline (Drag-to-Reschedule) vs Dense List
                if (viewMode == "TIMELINE") {
                    DayAgendaTimelineGrid(
                        dayClasses = dayClasses,
                        dayPlannerItems = dayPlannerItems,
                        subjects = subjects,
                        isToday = selectedDayOffset == 0,
                        onRescheduleItem = onRescheduleItem,
                        onAcceptSuggestion = onAcceptSuggestion,
                        onTogglePlannerComplete = onTogglePlannerComplete,
                        onOpenNote = { item ->
                            if (item.topicId != null) {
                                onOpenNoteForTopic(item.topicId, item.topicName ?: item.title, item.subjectId, item.subjectName)
                            } else {
                                onOpenNoteForSubject(item.subjectId, item.subjectName)
                            }
                        },
                        onDeleteItem = onDeleteItem,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                } else if (filteredEntries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.CalendarToday, null, tint = LernspaceTextSecondary, modifier = Modifier.size(34.dp))
                            Text("No agenda for this day", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onAutoSchedule,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White)
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Auto-Study", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(onClick = onAddManualAgenda, shape = RoundedCornerShape(8.dp)) {
                                    Icon(Icons.Filled.Add, null, tint = LernspaceDark, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Add Agenda", fontSize = 12.sp, color = LernspaceDark)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredEntries, key = { it.entryId }) { entry ->
                            when (entry) {
                                is AgendaEntry.ClassEntry -> {
                                    val matchingSubject = subjects.find { it.id == entry.wClass.subjectId }
                                    val subColor = matchingSubject?.color ?: AccentBlue
                                    AgendaClassCard(
                                        wClass = entry.wClass,
                                        subjectColor = subColor,
                                        isConflicting = conflictingEntryIds.contains(entry.entryId),
                                        onOpenNote = { onOpenNoteForSubject(entry.wClass.subjectId, entry.wClass.subjectName) },
                                        onViewSyllabus = { onViewInSyllabus(entry.wClass.subjectId) }
                                    )
                                }
                                is AgendaEntry.PlannerEntry -> {
                                    val matchingSubject = subjects.find { it.id == entry.item.subjectId }
                                    val subColor = matchingSubject?.color ?: AccentBlue
                                    AgendaPlannerCard(
                                        item = entry.item,
                                        subjectColor = subColor,
                                        isConflicting = conflictingEntryIds.contains(entry.entryId),
                                        onShiftTime = { deltaMins ->
                                            val s = ScheduleMathUtils.parseTimeHHmm(entry.item.startTime)
                                            val e = ScheduleMathUtils.parseTimeHHmm(entry.item.endTime)
                                            val (newS, newE) = ScheduleMathUtils.rescheduleTimeRange(s, e, deltaMins, stepMinutes = 15)
                                            onRescheduleItem(
                                                entry.item,
                                                ScheduleMathUtils.formatTimeHHmm(newS),
                                                ScheduleMathUtils.formatTimeHHmm(newE)
                                            )
                                        },
                                        onAcceptSuggestion = { onAcceptSuggestion(entry.item.id) },
                                        onToggleComplete = { onTogglePlannerComplete(entry.item) },
                                        onOpenNote = {
                                            if (entry.item.topicId != null) {
                                                onOpenNoteForTopic(entry.item.topicId, entry.item.topicName ?: entry.item.title, entry.item.subjectId, entry.item.subjectName)
                                            } else {
                                                onOpenNoteForSubject(entry.item.subjectId, entry.item.subjectName)
                                            }
                                        },
                                        onViewSyllabus = { onViewInSyllabus(entry.item.subjectId) },
                                        onDelete = { onDeleteItem(entry.item) }
                                    )
                                }
                                is AgendaEntry.TaskEntry -> {
                                    val matchingSubject = subjects.find { it.id == entry.task.subjectId }
                                    val subColor = matchingSubject?.color ?: AccentBlue
                                    AgendaTaskCard(
                                        task = entry.task,
                                        subjectColor = subColor,
                                        onToggleComplete = { onToggleTaskComplete(entry.task.id) },
                                        onOpenNote = {
                                            if (entry.task.topicId != null) {
                                                onOpenNoteForTopic(entry.task.topicId, entry.task.topicName ?: entry.task.title, entry.task.subjectId, entry.task.subjectName)
                                            } else {
                                                onOpenNoteForSubject(entry.task.subjectId, entry.task.subjectName)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Right 4 Cols: Target Belajar Hari Ini + Saran Auto-Schedule ───────
        Column(
            modifier = Modifier
                .weight(4f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card 1: Daily Study Target
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = LernspaceSurfaceCard,
                border = BorderStroke(1.dp, LernspaceBorder),
                shadowElevation = 0.5.dp
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today's Study Target", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        Text(
                            text = "${String.format(java.util.Locale.US, "%.1f", studyHoursPlanned)} / $targetStudyHours hrs",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentBlue
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (studyHoursPlanned / targetStudyHours).coerceIn(0f, 1f) },
                        color = AccentBlue,
                        trackColor = LernspaceSurfaceLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                    Text(
                        text = "${dayPlannerItems.size} study sessions scheduled today.",
                        fontSize = 11.sp,
                        color = LernspaceTextSecondary
                    )
                }
            }

            // Card 2: Smart Auto-Schedule Recommendations
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = LernspaceSurfaceLow,
                border = BorderStroke(1.dp, LernspaceBorder),
                shadowElevation = 0.5.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Smart Auto-Schedule", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                            Text("Based on nearest deadlines", fontSize = 10.5.sp, color = LernspaceTextSecondary)
                        }
                        Icon(Icons.Filled.Bolt, null, tint = AccentBlue, modifier = Modifier.size(18.dp))
                    }

                    if (smartRecommendations.isEmpty()) {
                        Text(
                            text = "No pending tasks to schedule.",
                            fontSize = 11.sp,
                            color = LernspaceTextSecondary
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(smartRecommendations, key = { it.id }) { task ->
                                val slot = calculateRecommendedSlot(
                                    dayClasses = dayClasses,
                                    dayPlannerItems = dayPlannerItems,
                                    durationMinutes = task.estimatedMinutes.coerceIn(30, 90)
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, LernspaceBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = task.title,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LernspaceDark,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${slot.startTime} – ${slot.endTime} · ${task.estimatedMinutes} mnt",
                                                fontSize = 10.5.sp,
                                                color = LernspaceTextSecondary
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = AccentBlue,
                                            modifier = Modifier.clickable {
                                                val newItem = PlannerItemUi(
                                                    id = UUID.randomUUID().toString(),
                                                    title = "Belajar: ${task.title}",
                                                    type = ScheduleType.HYBRID_SUGGESTION,
                                                    subjectId = task.subjectId,
                                                    subjectName = task.subjectName,
                                                    topicId = task.topicId,
                                                    topicName = task.topicName,
                                                    startTime = slot.startTime,
                                                    endTime = slot.endTime,
                                                    dayOffset = selectedDayOffset,
                                                    dayOfWeek = selectedDayOfWeek,
                                                    isCompleted = false,
                                                    aiReason = slot.reason
                                                )
                                                AcademicWorkspaceState.scheduleItems.add(newItem)
                                                com.lernspace.app.data.local.AcademicDatabaseManager.persistPlannerItem(newItem)
                                            }
                                        ) {
                                            Text(
                                                text = "Apply",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Agenda Class Card (Jadwal Kuliah Hari Ini)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun AgendaClassCard(
    wClass: WeeklyClassUi,
    subjectColor: Color,
    isConflicting: Boolean = false,
    onOpenNote: () -> Unit,
    onViewSyllabus: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (isConflicting) 1.5.dp else 1.dp,
                color = if (isConflicting) Color(0xFFDC2626) else LernspaceBorder,
                shape = RoundedCornerShape(12.dp)
            ),
        color = LernspaceSurfaceCard,
        shadowElevation = 0.5.dp
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(if (isConflicting) Color(0xFFDC2626) else subjectColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(shape = RoundedCornerShape(6.dp), color = LernspaceDark) {
                            Text(
                                text = "${wClass.startTime} - ${wClass.endTime}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder)
                        ) {
                            Text(
                                text = wClass.type,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Text(
                            text = if (wClass.subjectCode.isNotBlank()) "•  ${wClass.subjectCode} - ${wClass.subjectName}" else "•  ${wClass.subjectName}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LernspaceDark
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(
                            onClick = onViewSyllabus,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.MenuBook, null, modifier = Modifier.size(13.dp), tint = LernspaceDark)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Silabus", fontSize = 11.sp, color = LernspaceDark)
                        }

                        Button(
                            onClick = onOpenNote,
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(painterResource(R.drawable.ic_fn_pencil), null, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Buka Catatan", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (!wClass.room.isNullOrBlank() || !wClass.lecturer.isNullOrBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!wClass.room.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.LocationOn, null, tint = LernspaceTextSecondary, modifier = Modifier.size(13.dp))
                                Text(wClass.room, fontSize = 11.sp, color = LernspaceTextSecondary)
                            }
                        }
                        if (!wClass.lecturer.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Person, null, tint = LernspaceTextSecondary, modifier = Modifier.size(13.dp))
                                Text(wClass.lecturer, fontSize = 11.sp, color = LernspaceTextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Agenda Planner Card (Auto-Study & Sesi Belajar Mandiri)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun AgendaPlannerCard(
    item: PlannerItemUi,
    subjectColor: Color,
    isConflicting: Boolean = false,
    onShiftTime: (Int) -> Unit = {},
    onAcceptSuggestion: () -> Unit,
    onToggleComplete: () -> Unit,
    onOpenNote: () -> Unit,
    onViewSyllabus: () -> Unit,
    onDelete: () -> Unit
) {
    val isHybrid = item.type == ScheduleType.HYBRID_SUGGESTION

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (isConflicting) 1.5.dp else 1.dp,
                color = when {
                    isConflicting -> Color(0xFFDC2626)
                    isHybrid -> LernspaceDark
                    else -> LernspaceBorder
                },
                shape = RoundedCornerShape(12.dp)
            ),
        color = if (item.isCompleted) LernspaceSurfaceLow else LernspaceSurfaceCard,
        shadowElevation = 0.5.dp
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(if (isConflicting) Color(0xFFDC2626) else if (isHybrid) LernspaceDark else subjectColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(shape = RoundedCornerShape(6.dp), color = LernspaceDark) {
                            Text(
                                text = "${item.startTime} - ${item.endTime}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isHybrid) {
                                    Icon(Icons.Filled.AutoAwesome, null, tint = LernspaceDark, modifier = Modifier.size(11.dp))
                                    Text("Auto-Study AI", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                                } else {
                                    Text(item.type.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                                }
                            }
                        }

                        if (!item.subjectName.isNullOrBlank()) {
                            Text(
                                text = "•  ${item.subjectName}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceDark
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isConflicting) {
                            Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFDC2626)) {
                                Text(
                                    text = "BENTROK",
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.clickable { onShiftTime(-30) }
                        ) {
                            Text("-30m", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = LernspaceDark, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                        }
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.clickable { onShiftTime(30) }
                        ) {
                            Text("+30m", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = LernspaceDark, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                        }
                        if (!isHybrid) {
                            IconButton(onClick = onToggleComplete, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    imageVector = if (item.isCompleted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                    contentDescription = "Complete",
                                    tint = if (item.isCompleted) AccentTeal else LernspaceTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, null, tint = LernspaceTextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (item.isCompleted) LernspaceTextSecondary else LernspaceDark,
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )

                // Minimalist AI Reason container
                if (isHybrid && !item.aiReason.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Lightbulb, null, tint = LernspaceDark, modifier = Modifier.size(15.dp))
                                Text(
                                    text = item.aiReason,
                                    fontSize = 11.sp,
                                    color = LernspaceDark,
                                    lineHeight = 15.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Button(
                                onClick = onAcceptSuggestion,
                                shape = RoundedCornerShape(6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Accept & Jadwalkan", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Actions row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!item.topicName.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(painterResource(R.drawable.ic_fn_bookmark), null, tint = LernspaceTextSecondary, modifier = Modifier.size(13.dp))
                            Text(text = "Topik: ${item.topicName}", fontSize = 11.sp, color = LernspaceTextSecondary)
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!item.subjectId.isNullOrBlank()) {
                            TextButton(
                                onClick = onViewSyllabus,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, null, modifier = Modifier.size(13.dp), tint = LernspaceDark)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Silabus", fontSize = 11.sp, color = LernspaceDark)
                            }
                        }

                        Button(
                            onClick = onOpenNote,
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(painterResource(R.drawable.ic_fn_pencil), null, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Buka Catatan", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Agenda Task Card (Tenggat Tugas Hari Ini)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun AgendaTaskCard(
    task: TaskUiModel,
    subjectColor: Color,
    onToggleComplete: () -> Unit,
    onOpenNote: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(width = 1.dp, color = LernspaceBorder, shape = RoundedCornerShape(12.dp)),
        color = if (task.isCompleted) LernspaceSurfaceLow else LernspaceSurfaceCard,
        shadowElevation = 0.5.dp
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(if (task.priority == "HIGH") AccentRed else subjectColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onToggleComplete, modifier = Modifier.size(24.dp)) {
                            Icon(
                                imageVector = if (task.isCompleted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = "Tandai Selesai",
                                tint = if (task.isCompleted) AccentTeal else LernspaceTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Surface(shape = RoundedCornerShape(6.dp), color = LernspaceDark) {
                            Text(
                                text = "Due ${task.dueTime}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder)
                        ) {
                            Text(
                                text = "Tenggat Tugas",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        if (!task.subjectName.isNullOrBlank()) {
                            Text(
                                text = "•  ${task.subjectName}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceDark
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder)
                    ) {
                        Text(
                            text = when (task.priority) {
                                "HIGH" -> "Prioritas Tinggi"
                                "LOW" -> "Prioritas Rendah"
                                else -> "Prioritas Sedang"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (task.priority == "HIGH") AccentRed else LernspaceTextSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (task.isCompleted) LernspaceTextSecondary else LernspaceDark,
                    textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )

                if (!task.notes.isNullOrBlank()) {
                    Text(
                        text = task.notes,
                        fontSize = 11.sp,
                        color = LernspaceTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onOpenNote,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_fn_pencil), null, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Catatan Tugas", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Input Tugas & Set Deadline
// ─────────────────────────────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InputTaskDialog(
    subjects: List<com.lernspace.app.ui.learning.SubjectUi>,
    topics: List<com.lernspace.app.ui.learning.TopicUi>,
    initialDayNumber: Int,
    initialDate: LocalDate = LocalDate.now(),
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        subject: com.lernspace.app.ui.learning.SubjectUi?,
        topic: com.lernspace.app.ui.learning.TopicUi?,
        dueDate: String,
        dueDayNumber: Int,
        dueTime: String,
        priority: String,
        estMinutes: Int,
        notes: String,
        reminderEnabled: Boolean,
        reminderLeadMinutes: Int?
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf(subjects.firstOrNull()) }
    val subjectTopics = remember(selectedSubject) {
        if (selectedSubject != null) topics.filter { it.subjectId == selectedSubject!!.id } else emptyList()
    }
    var selectedTopic by remember { mutableStateOf<com.lernspace.app.ui.learning.TopicUi?>(null) }

    val resolvedInitialDate = remember(initialDate, initialDayNumber) {
        val ym = YearMonth.from(initialDate)
        ym.atDay(initialDayNumber.coerceIn(1, ym.lengthOfMonth()))
    }
    var selectedDate by remember { mutableStateOf(resolvedInitialDate) }
    var showDatePickerDialog by remember { mutableStateOf(false) }

    var dueTime by remember { mutableStateOf("23:59") }
    var priority by remember { mutableStateOf("HIGH") } // HIGH, MEDIUM, LOW
    var estMinutes by remember { mutableIntStateOf(90) }
    var notesStr by remember { mutableStateOf("") }
    var reminderEnabled by remember { mutableStateOf(AppSettingsManager.remindersEnabled) }
    var reminderLeadMinutes by remember { mutableIntStateOf(AppSettingsManager.defaultReminderLeadMinutes) }

    val monthNamesId = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

    val dayOfWeekName = remember(selectedDate) {
        when (selectedDate.dayOfWeek) {
            DayOfWeek.SUNDAY -> "Minggu"
            DayOfWeek.MONDAY -> "Senin"
            DayOfWeek.TUESDAY -> "Selasa"
            DayOfWeek.WEDNESDAY -> "Rabu"
            DayOfWeek.THURSDAY -> "Kamis"
            DayOfWeek.FRIDAY -> "Jumat"
            DayOfWeek.SATURDAY -> "Sabtu"
        }
    }
    val currentMonthId = monthNamesId.getOrElse(selectedDate.monthValue - 1) { "Jan" }
    val displayDate = "$dayOfWeekName, ${selectedDate.dayOfMonth} $currentMonthId ${selectedDate.year}"
    val modelDueDate = PlannerDateUtils.toIsoDateString(selectedDate)

    // Material 3 Calendar Date Picker Dialog
    if (showDatePickerDialog) {
        key(selectedDate) {
            val initialUtcMillis = remember {
                selectedDate.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
            }
            val datePickerState = rememberDatePickerState(
                initialSelectedDateMillis = initialUtcMillis
            )

            DatePickerDialog(
                onDismissRequest = { showDatePickerDialog = false },
                confirmButton = {
                    Button(
                        onClick = {
                            datePickerState.selectedDateMillis?.let { utcMillis ->
                                selectedDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneId.of("UTC")).toLocalDate()
                            }
                            showDatePickerDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = Color.White)
                    ) {
                        Text("Pilih Tanggal", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePickerDialog = false }) {
                        Text("Batal")
                    }
                }
            ) {
                DatePicker(
                    state = datePickerState,
                    title = {
                        Text(
                            text = "Pilih Tanggal Deadline",
                            modifier = Modifier.padding(start = 24.dp, top = 16.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                    }
                )
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            shadowElevation = 6.dp,
            modifier = Modifier.width(500.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Input Tugas & Set Deadline", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Tugas (misal: Laporan Praktikum Enzim)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                // Select Subject
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Mata Kuliah / Pelajaran", style = MaterialTheme.typography.labelSmall, color = LernspaceTextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjects) { s ->
                            FilterChip(
                                selected = selectedSubject == s,
                                onClick = {
                                    selectedSubject = s
                                    selectedTopic = null
                                },
                                label = { Text(s.name, fontSize = 11.sp) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }

                // Select Topic
                if (subjectTopics.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Sub-bab / Topik Silabus (Opsional)", style = MaterialTheme.typography.labelSmall, color = LernspaceTextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(subjectTopics) { t ->
                                FilterChip(
                                    selected = selectedTopic == t,
                                    onClick = { selectedTopic = if (selectedTopic == t) null else t },
                                    label = { Text(t.title, fontSize = 11.sp) },
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }
                    }
                }

                // ── Deadline Section: Tanggalan & Jam ───────────────────────
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Batas Waktu (Deadline)", style = MaterialTheme.typography.labelSmall, color = LernspaceTextSecondary, fontWeight = FontWeight.SemiBold)

                    // Clickable Date Picker Card
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDatePickerDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        color = LernspaceSurfaceLow,
                        border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = AccentBlue.copy(alpha = 0.12f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.CalendarMonth,
                                            contentDescription = null,
                                            tint = AccentBlue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text("Tanggal Deadline (Klik untuk ganti)", fontSize = 11.sp, color = LernspaceTextSecondary)
                                    Text(
                                        text = displayDate,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LernspaceDark
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AccentBlue.copy(alpha = 0.08f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, AccentBlue.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Filled.EditCalendar, null, tint = AccentBlue, modifier = Modifier.size(13.dp))
                                    Text("Buka Kalender", fontSize = 11.sp, color = AccentBlue, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    // Quick Date Preset Chips
                    val todayPres = remember { LocalDate.now() }
                    val datePresets = remember(todayPres) {
                        listOf(
                            todayPres to "Hari Ini (${todayPres.dayOfMonth} ${monthNamesId[todayPres.monthValue - 1]})",
                            todayPres.plusDays(1) to "Besok (${todayPres.plusDays(1).dayOfMonth} ${monthNamesId[todayPres.plusDays(1).monthValue - 1]})",
                            todayPres.plusDays(2) to "Lusa (${todayPres.plusDays(2).dayOfMonth} ${monthNamesId[todayPres.plusDays(2).monthValue - 1]})",
                            todayPres.plusDays(7) to "+1 Minggu (${todayPres.plusDays(7).dayOfMonth} ${monthNamesId[todayPres.plusDays(7).monthValue - 1]})"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for ((presetDate, label) in datePresets) {
                            val isSelected = selectedDate == presetDate
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedDate = presetDate },
                                label = { Text(label, fontSize = 11.sp) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }

                    // Jam Deadline
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = dueTime,
                            onValueChange = { dueTime = it },
                            label = { Text("Jam Deadline (HH:mm)") },
                            leadingIcon = { Icon(Icons.Filled.AccessTime, null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )

                        // Quick Time Chips
                        Column(
                            modifier = Modifier.weight(1.3f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Preset Jam", fontSize = 10.sp, color = LernspaceTextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (tPreset in listOf("23:59", "17:00", "12:00", "08:00")) {
                                    FilterChip(
                                        selected = dueTime == tPreset,
                                        onClick = { dueTime = tPreset },
                                        label = { Text(tPreset, fontSize = 10.sp) },
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Priority chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Prioritas Tugas", style = MaterialTheme.typography.labelMedium, color = LernspaceDark)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for ((pKey, pLabel, pColor) in listOf(
                            Triple("HIGH", "Tinggi (Urgent)", Color(0xFFE11D48)),
                            Triple("MEDIUM", "Sedang", Color(0xFF475569)),
                            Triple("LOW", "Rendah", Color(0xFF64748B))
                        )) {
                            FilterChip(
                                selected = priority == pKey,
                                onClick = { priority = pKey },
                                label = { Text(pLabel, fontSize = 11.sp, color = if (priority == pKey) pColor else LernspaceDark) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }

                // Notes optional
                OutlinedTextField(
                    value = notesStr,
                    onValueChange = { notesStr = it },
                    label = { Text("Catatan Tambahan (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                // Reminder Toggle & Lead-Time Preset (REM-02, REM-03)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = LernspaceSurfaceLow,
                    border = BorderStroke(1.dp, LernspaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.NotificationsActive, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                                Text("Pengingat Deadline Otomatis", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                            }
                            Switch(
                                checked = reminderEnabled,
                                onCheckedChange = { reminderEnabled = it }
                            )
                        }
                        if (reminderEnabled) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(
                                    15 to "15m",
                                    60 to "1 jam",
                                    180 to "3 jam",
                                    1440 to "1 hari"
                                ).forEach { (mins, lbl) ->
                                    FilterChip(
                                        selected = reminderLeadMinutes == mins,
                                        onClick = { reminderLeadMinutes = mins },
                                        label = { Text(lbl, fontSize = 10.5.sp) },
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onConfirm(
                                    title.trim(),
                                    selectedSubject,
                                    selectedTopic,
                                    modelDueDate,
                                    selectedDate.dayOfMonth,
                                    dueTime.trim(),
                                    priority,
                                    estMinutes,
                                    notesStr.trim(),
                                    reminderEnabled,
                                    if (reminderEnabled) reminderLeadMinutes else null
                                )
                            }
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = Color.White)
                    ) {
                        Text("Simpan & Pasang di Kalender", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Set Jadwal Mapel Mingguan Baru
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun SetWeeklyClassDialog(
    subjects: List<com.lernspace.app.ui.learning.SubjectUi>,
    existingClasses: List<WeeklyClassUi> = emptyList(),
    editingClass: WeeklyClassUi? = null,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onConfirm: (
        subject: com.lernspace.app.ui.learning.SubjectUi,
        dayOfWeek: Int,
        startTime: String,
        endTime: String,
        room: String,
        lecturer: String,
        type: String
    ) -> Unit
) {
    var selectedSubject by remember(editingClass?.id) {
        mutableStateOf(
            if (editingClass != null) {
                subjects.find { it.id == editingClass.subjectId }
            } else {
                subjects.firstOrNull()
            }
        )
    }
    var subjectNameInput by remember(editingClass?.id) {
        mutableStateOf(editingClass?.subjectName ?: selectedSubject?.name ?: "")
    }
    var subjectCodeInput by remember(editingClass?.id) {
        mutableStateOf(editingClass?.subjectCode ?: selectedSubject?.code ?: "")
    }

    var dayOfWeek by remember(editingClass?.id) { mutableIntStateOf(editingClass?.dayOfWeek ?: 1) } // 1=Senin, 2=Selasa...
    var startTime by remember(editingClass?.id) { mutableStateOf(editingClass?.startTime ?: "08:00") }
    var endTime by remember(editingClass?.id) { mutableStateOf(editingClass?.endTime ?: "09:40") }
    var activeTimeTarget by remember { mutableStateOf("START") } // "START" or "END"
    var showManualTimeInput by remember { mutableStateOf(false) }
    var minuteIntervalStep by remember { mutableIntStateOf(5) } // 5 or 1
    var savedFeedback by remember { mutableStateOf<String?>(null) }

    var room by remember(editingClass?.id) { mutableStateOf(editingClass?.room ?: "") }
    var lecturer by remember(editingClass?.id) { mutableStateOf(editingClass?.lecturer ?: "") }
    var classType by remember(editingClass?.id) { mutableStateOf(editingClass?.type ?: "Reguler / Teori") }

    // Helper functions for time calculation
    fun parseH(t: String) = t.split(":").getOrNull(0)?.toIntOrNull() ?: 8
    fun parseM(t: String) = t.split(":").getOrNull(1)?.toIntOrNull() ?: 0
    fun fmtTime(h: Int, m: Int) = String.format(java.util.Locale.US, "%02d:%02d", h.coerceIn(0, 23), m.coerceIn(0, 59))

    fun addMinutes(base: String, mins: Int): String {
        val total = (parseH(base) * 60 + parseM(base) + mins).coerceIn(0, 23 * 60 + 59)
        return fmtTime(total / 60, total % 60)
    }

    val weekDays = listOf(
        Pair(1, "Senin"),
        Pair(2, "Selasa"),
        Pair(3, "Rabu"),
        Pair(4, "Kamis"),
        Pair(5, "Jumat"),
        Pair(6, "Sabtu"),
        Pair(7, "Minggu")
    )

    val commonClassSlots = listOf(
        Pair("08:00", "09:40") to "Pagi 2 SKS (08:00 - 09:40)",
        Pair("08:00", "10:30") to "Pagi 3 SKS (08:00 - 10:30)",
        Pair("10:00", "11:40") to "Siang 2 SKS (10:00 - 11:40)",
        Pair("10:15", "12:00") to "Siang (10:15 - 12:00)",
        Pair("13:00", "14:40") to "Siang 2 SKS (13:00 - 14:40)",
        Pair("13:30", "15:10") to "Siang (13:30 - 15:10)",
        Pair("15:30", "17:10") to "Sore (15:30 - 17:10)"
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier
                .width(550.dp)
                .fillMaxHeight(0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                // ── Fixed Top Header ──────────────────────────────────────────
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (editingClass != null) "Edit Jadwal Mapel / Kuliah" else "Set Jadwal Mapel / Kuliah",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                // Feedback Banner setelah "Simpan & Lanjut Tambah"
                if (savedFeedback != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFECFDF5),
                        border = BorderStroke(1.dp, Color(0xFF10B981)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF10B981), modifier = Modifier.size(16.dp))
                            Text(savedFeedback ?: "", fontSize = 12.sp, color = Color(0xFF065F46), fontWeight = FontWeight.Medium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // ── Scrollable Form Body ──────────────────────────────────────
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // ── 1. Input Nama & Kode Mata Pelajaran / Kuliah ─────────────────
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            "Mata Pelajaran / Kuliah *",
                            style = MaterialTheme.typography.labelSmall,
                            color = LernspaceTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )

                        // Quick select chips from existing subjects (clean, no parenthesis)
                        if (subjects.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(subjects) { s ->
                                    val isSelected = selectedSubject == s || subjectNameInput.equals(s.name, ignoreCase = true)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            selectedSubject = s
                                            subjectNameInput = s.name
                                            subjectCodeInput = s.code
                                        },
                                        label = { Text(s.name, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                }
                            }
                        }

                        // Explicit text input fields for Subject Name & Code
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = subjectNameInput,
                                onValueChange = {
                                    subjectNameInput = it
                                    val match = subjects.find { s -> s.name.equals(it.trim(), ignoreCase = true) }
                                    selectedSubject = match
                                    if (match != null && subjectCodeInput.isBlank()) {
                                        subjectCodeInput = match.code
                                    }
                                },
                                label = { Text("Nama Mapel / Pelajaran *") },
                                placeholder = { Text("misal: Matematika, Biologi, Kimia") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            OutlinedTextField(
                                value = subjectCodeInput,
                                onValueChange = { subjectCodeInput = it },
                                label = { Text("Kode (Opsional)") },
                                placeholder = { Text("misal: MTK") },
                                singleLine = true,
                                modifier = Modifier.weight(0.7f),
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }

                    // ── 2. Pilihan Hari ──────────────────────────────────────────────
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Pilihan Hari",
                            style = MaterialTheme.typography.labelSmall,
                            color = LernspaceTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(weekDays) { (dIdx, dName) ->
                            val isSelected = dayOfWeek == dIdx
                            FilterChip(
                                selected = isSelected,
                                onClick = { dayOfWeek = dIdx },
                                label = { Text(dName, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }

                // ── 3. Redesigned Universal Wheel Time Picker (Ultra Cepat & Tanpa Keyboard) ────
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Waktu Pelajaran / Kuliah",
                            style = MaterialTheme.typography.labelSmall,
                            color = LernspaceTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Step Interval Toggle (5 Menit vs 1 Menit)
                            FilterChip(
                                selected = minuteIntervalStep == 5,
                                onClick = { minuteIntervalStep = 5 },
                                label = { Text("5 Menit", fontSize = 10.sp, fontWeight = if (minuteIntervalStep == 5) FontWeight.Bold else FontWeight.Normal) },
                                shape = RoundedCornerShape(6.dp)
                            )
                            FilterChip(
                                selected = minuteIntervalStep == 1,
                                onClick = { minuteIntervalStep = 1 },
                                label = { Text("1 Menit", fontSize = 10.sp, fontWeight = if (minuteIntervalStep == 1) FontWeight.Bold else FontWeight.Normal) },
                                shape = RoundedCornerShape(6.dp)
                            )
                            TextButton(
                                onClick = { showManualTimeInput = !showManualTimeInput },
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (showManualTimeInput) "Scroll Wheel" else "Ketik",
                                    fontSize = 11.sp,
                                    color = AccentBlue
                                )
                            }
                        }
                    }

                    if (showManualTimeInput) {
                        // Mode Ketik Manual
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = startTime,
                                onValueChange = { startTime = it },
                                label = { Text("Jam Mulai (HH:mm)") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = endTime,
                                onValueChange = { endTime = it },
                                label = { Text("Jam Selesai (HH:mm)") },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true
                            )
                        }
                    } else {
                        // Dual Interactive Cards (Jam Mulai & Jam Selesai)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Card Jam Mulai
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { activeTimeTarget = "START" },
                                shape = RoundedCornerShape(10.dp),
                                color = if (activeTimeTarget == "START") Color(0xFFEFF6FF) else LernspaceSurfaceLow,
                                border = BorderStroke(
                                    width = if (activeTimeTarget == "START") 1.5.dp else 1.dp,
                                    color = if (activeTimeTarget == "START") AccentBlue else LernspaceBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Schedule,
                                        null,
                                        tint = if (activeTimeTarget == "START") AccentBlue else LernspaceTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text("Jam Mulai", fontSize = 10.sp, color = if (activeTimeTarget == "START") AccentBlue else LernspaceTextSecondary)
                                        Text(
                                            text = startTime,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (activeTimeTarget == "START") AccentBlue else LernspaceDark
                                        )
                                    }
                                }
                            }

                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = LernspaceTextSecondary, modifier = Modifier.size(16.dp))

                            // Card Jam Selesai
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { activeTimeTarget = "END" },
                                shape = RoundedCornerShape(10.dp),
                                color = if (activeTimeTarget == "END") Color(0xFFEFF6FF) else LernspaceSurfaceLow,
                                border = BorderStroke(
                                    width = if (activeTimeTarget == "END") 1.5.dp else 1.dp,
                                    color = if (activeTimeTarget == "END") AccentBlue else LernspaceBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Schedule,
                                        null,
                                        tint = if (activeTimeTarget == "END") AccentBlue else LernspaceTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text("Jam Selesai", fontSize = 10.sp, color = if (activeTimeTarget == "END") AccentBlue else LernspaceTextSecondary)
                                        Text(
                                            text = endTime,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (activeTimeTarget == "END") AccentBlue else LernspaceDark
                                        )
                                    }
                                }
                            }
                        }

                        // Duration Quick Helpers
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Durasi:", fontSize = 10.sp, color = LernspaceTextSecondary, fontWeight = FontWeight.Medium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                items(listOf(
                                    Pair(40, "+40m"),
                                    Pair(45, "+45m"),
                                    Pair(50, "+50m"),
                                    Pair(80, "+80m"),
                                    Pair(90, "+90m"),
                                    Pair(100, "+100m"),
                                    Pair(120, "+120m")
                                )) { (dur, label) ->
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = LernspaceSurfaceLow,
                                        border = BorderStroke(1.dp, LernspaceBorder),
                                        modifier = Modifier.clickable {
                                            endTime = addMinutes(startTime, dur)
                                        }
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LernspaceDark,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Wheel Time Picker Surface
                        val currentTargetTime = if (activeTimeTarget == "START") startTime else endTime
                        val currentH = parseH(currentTargetTime)
                        val currentM = parseM(currentTargetTime)

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Putar Roda: ${if (activeTimeTarget == "START") "Jam Mulai" else "Jam Selesai"}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LernspaceDark
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(-15, -5, 5, 15).forEach { delta ->
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color.White,
                                                border = BorderStroke(1.dp, LernspaceBorder),
                                                modifier = Modifier.clickable {
                                                    val adjusted = addMinutes(currentTargetTime, delta)
                                                    if (activeTimeTarget == "START") startTime = adjusted else endTime = adjusted
                                                }
                                            ) {
                                                Text(
                                                    text = if (delta > 0) "+${delta}m" else "${delta}m",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                    color = LernspaceDark
                                                )
                                            }
                                        }
                                    }
                                }

                                key(activeTimeTarget, minuteIntervalStep) {
                                    WheelTimePicker(
                                        initialHour = currentH,
                                        initialMinute = currentM,
                                        minuteInterval = minuteIntervalStep,
                                        onTimeChanged = { h, m ->
                                            val newT = fmtTime(h, m)
                                            if (activeTimeTarget == "START") {
                                                startTime = newT
                                            } else {
                                                endTime = newT
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                    // ── 4. Tipe Pertemuan ────────────────────────────────────────────
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Tipe Pertemuan", style = MaterialTheme.typography.labelSmall, color = LernspaceTextSecondary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Reguler / Teori", "Praktikum / Lab", "Tambahan / Les").forEach { t ->
                                val isSelected = classType == t
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { classType = t },
                                    label = { Text(t, fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }
                    }

                    // ── 5. Ruangan & Pengajar (Opsional) ─────────────────────────────
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = room,
                            onValueChange = { room = it },
                            label = { Text("Ruangan (Opsional)") },
                            placeholder = { Text("misal: Ruang 04, Lab 2") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        OutlinedTextField(
                            value = lecturer,
                            onValueChange = { lecturer = it },
                            label = { Text("Guru / Dosen (Opsional)") },
                            placeholder = { Text("misal: Bu Ismi, Dr. Budi") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                } // End of Scrollable Form Body

                // Helper to resolve or create subject
                fun resolveSubject(): com.lernspace.app.ui.learning.SubjectUi {
                    return selectedSubject ?: run {
                        val existing = subjects.find { it.name.equals(subjectNameInput.trim(), ignoreCase = true) }
                        if (existing != null) {
                            existing
                        } else {
                            val code = subjectCodeInput.trim()
                            val newSub = com.lernspace.app.ui.learning.SubjectUi(
                                id = java.util.UUID.randomUUID().toString(),
                                name = subjectNameInput.trim(),
                                code = code,
                                color = AccentBlue
                            )
                            AcademicWorkspaceState.subjects.add(newSub)
                            newSub
                        }
                    }
                }

                // ── Live Conflict Detection Banner ────────────────────────────
                val candidateStartMins = parseH(startTime) * 60 + parseM(startTime)
                val candidateEndMins = parseH(endTime) * 60 + parseM(endTime)
                val conflictingClasses = existingClasses.filter { other ->
                    other.id != editingClass?.id &&
                        other.dayOfWeek == dayOfWeek &&
                        candidateEndMins > candidateStartMins &&
                        maxOf(candidateStartMins, parseTimeToMinutes(other.startTime)) < minOf(candidateEndMins, parseTimeToMinutes(other.endTime))
                }
                if (conflictingClasses.isNotEmpty()) {
                    val dayLabel = weekDays.find { it.first == dayOfWeek }?.second ?: ""
                    val conflictSummary = conflictingClasses.joinToString(", ") { "${it.subjectName} (${it.startTime}-${it.endTime})" }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Warning, null, tint = Color(0xFFD97706), modifier = Modifier.size(16.dp))
                            Text(
                                text = "Bentrok di hari $dayLabel dengan: $conflictSummary. Cek lagi hari/jam sebelum menyimpan.",
                                fontSize = 11.sp,
                                color = Color(0xFF92400E),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // ── 6. Sticky Bottom Action Bar (Selalu Tampil) ──────────────────
                HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.5f), modifier = Modifier.padding(top = 8.dp, bottom = 10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onDismiss) { Text("Batal", color = LernspaceTextSecondary) }
                        if (editingClass != null && onDelete != null) {
                            TextButton(onClick = onDelete) {
                                Text("Hapus", color = Color(0xFFDC2626), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Quick Rapid Entry: "Simpan & Lanjut Tambah" (only when creating new)
                        if (editingClass == null) {
                            OutlinedButton(
                            onClick = {
                                if (subjectNameInput.isNotBlank()) {
                                    val finalSubject = resolveSubject()
                                    val currentStart = startTime.trim()
                                    val currentEnd = endTime.trim()
                                    val dur = (parseH(currentEnd) * 60 + parseM(currentEnd)) - (parseH(currentStart) * 60 + parseM(currentStart))
                                    val safeDur = if (dur > 0) dur else 45

                                    onConfirm(
                                        finalSubject,
                                        dayOfWeek,
                                        currentStart,
                                        currentEnd,
                                        room.trim(),
                                        lecturer.trim(),
                                        classType
                                    )

                                    // Auto chain: next class start time = current class end time!
                                    startTime = currentEnd
                                    endTime = addMinutes(currentEnd, safeDur)
                                    subjectNameInput = ""
                                    subjectCodeInput = ""
                                    selectedSubject = null
                                    savedFeedback = "'${finalSubject.name}' tersimpan! Jam mulai berikutnya diatur ke $currentEnd."
                                }
                            },
                            enabled = subjectNameInput.isNotBlank(),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Simpan & Lanjut Tambah", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                        }

                        // Normal Save: "Simpan & Tutup"
                        Button(
                            onClick = {
                                if (subjectNameInput.isNotBlank()) {
                                    val finalSubject = resolveSubject()
                                    onConfirm(
                                        finalSubject,
                                        dayOfWeek,
                                        startTime.trim(),
                                        endTime.trim(),
                                        room.trim(),
                                        lecturer.trim(),
                                        classType
                                    )
                                    onDismiss()
                                }
                            },
                            enabled = subjectNameInput.isNotBlank(),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = Color.White)
                        ) {
                            Text("Simpan & Tutup", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}


// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Hybrid Auto-Suggest Study Slot
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun HybridSuggestDialog(
    subjects: List<com.lernspace.app.ui.learning.SubjectUi>,
    topics: List<com.lernspace.app.ui.learning.TopicUi>,
    weeklyClasses: List<WeeklyClassUi>,
    tasks: List<TaskUiModel>,
    scheduleItems: List<PlannerItemUi>,
    initialDayOffset: Int,
    onDismiss: () -> Unit,
    onAccept: (
        subject: com.lernspace.app.ui.learning.SubjectUi?,
        customSubjectName: String,
        topic: com.lernspace.app.ui.learning.TopicUi?,
        customTopicName: String,
        durationMinutes: Int,
        dayOffset: Int,
        dayOfWeek: Int,
        startStr: String,
        endStr: String,
        reason: String
    ) -> Unit
) {
    val today = remember { LocalDate.now() }
    val zoneId = remember { ZoneId.systemDefault() }
    var selectedDayOffset by remember { mutableIntStateOf(initialDayOffset.coerceIn(0, 6)) }
    val selectedDate = remember(selectedDayOffset) { today.plusDays(selectedDayOffset.toLong()) }

    var selectedSubject by remember { mutableStateOf(subjects.firstOrNull()) }
    var customSubjectName by remember { mutableStateOf("") }

    val subjectTopics = remember(selectedSubject) {
        if (selectedSubject != null) topics.filter { it.subjectId == selectedSubject!!.id } else emptyList()
    }
    var selectedTopic by remember(selectedSubject) { mutableStateOf(subjectTopics.firstOrNull()) }
    var customTopicName by remember { mutableStateOf("") }

    var durationMinutes by remember { mutableIntStateOf(60) }
    var windowStartHour by remember { mutableIntStateOf(AppSettingsManager.availabilityStartHour) }
    var windowEndHour by remember { mutableIntStateOf(AppSettingsManager.availabilityEndHour) }
    var bufferMinutes by remember { mutableIntStateOf(AppSettingsManager.schedulerBufferMinutes) }
    var scanMultiDay by remember { mutableStateOf(false) }

    val candidateSuggestions = remember(
        selectedDayOffset,
        selectedSubject,
        selectedTopic,
        durationMinutes,
        windowStartHour,
        windowEndHour,
        bufferMinutes,
        scanMultiDay,
        weeklyClasses.toList(),
        scheduleItems.toList()
    ) {
        val scheduler = HybridStudyScheduler(zoneId)
        val endDate = if (scanMultiDay) today.plusDays(6) else selectedDate

        val existingEvents = mutableListOf<TimeInterval>()
        val existingSessions = mutableListOf<TimeInterval>()

        var d = selectedDate
        while (!d.isAfter(endDate)) {
            val dow = d.dayOfWeek.value
            val dayOffsetForD = java.time.temporal.ChronoUnit.DAYS.between(today, d).toInt()

            weeklyClasses.filter { it.dayOfWeek == dow }.forEach { cls ->
                val sMins = ScheduleMathUtils.parseTimeHHmm(cls.startTime)
                val eMins = ScheduleMathUtils.parseTimeHHmm(cls.endTime)
                if (eMins > sMins) {
                    val sMs = LocalDateTime.of(d, LocalTime.of(sMins / 60, sMins % 60)).atZone(zoneId).toInstant().toEpochMilli()
                    val eMs = LocalDateTime.of(d, LocalTime.of(eMins / 60, eMins % 60)).atZone(zoneId).toInstant().toEpochMilli()
                    existingEvents.add(TimeInterval(sMs, eMs))
                }
            }

            scheduleItems.filter {
                it.dayOffset == dayOffsetForD || (it.dayOfWeek == dow && it.dayOffset == -1)
            }.forEach { item ->
                val sMins = ScheduleMathUtils.parseTimeHHmm(item.startTime)
                val eMins = ScheduleMathUtils.parseTimeHHmm(item.endTime)
                if (eMins > sMins) {
                    val sMs = LocalDateTime.of(d, LocalTime.of(sMins / 60, sMins % 60)).atZone(zoneId).toInstant().toEpochMilli()
                    val eMs = LocalDateTime.of(d, LocalTime.of(eMins / 60, eMins % 60)).atZone(zoneId).toInstant().toEpochMilli()
                    existingSessions.add(TimeInterval(sMs, eMs))
                }
            }

            d = d.plusDays(1)
        }

        val allowedDays = if (scanMultiDay) AppSettingsManager.availabilityDays else setOf(selectedDate.dayOfWeek.value)
        val request = SchedulerRequest(
            subjectId = selectedSubject?.id,
            topicId = selectedTopic?.id,
            targetDurationMinutes = durationMinutes,
            preferredSessionLengthMinutes = durationMinutes,
            startDate = selectedDate,
            endDate = endDate,
            startHourOfDay = windowStartHour,
            endHourOfDay = windowEndHour,
            bufferMinutes = bufferMinutes,
            allowedDaysOfWeek = allowedDays,
            maxSuggestions = 5
        )
        scheduler.findAvailableSlots(request, existingEvents, existingSessions)
    }

    var selectedSlotIndex by remember(candidateSuggestions) { mutableIntStateOf(0) }
    val chosenSlot: StudySlotSuggestion? = candidateSuggestions.getOrNull(selectedSlotIndex)

    val dayOffsets = listOf(0, 1, 2, 3, 4, 5, 6)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 6.dp,
            modifier = Modifier.width(480.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = LernspaceDark, modifier = Modifier.size(20.dp))
                        Text(
                            text = "Auto-Schedule Jam Belajar",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null, tint = LernspaceTextSecondary)
                    }
                }

                Text(
                    text = "Mesin Hybrid menganalisis jadwal kuliah mingguan dan celah luang Anda untuk menjadwalkan sesi belajar fokus bebas bentrok.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LernspaceTextSecondary
                )

                // 1. Target Day Selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Pilih Hari Target", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(dayOffsets) { offset ->
                            val targetDate = today.plusDays(offset.toLong())
                            val dayLabel = when (offset) {
                                0 -> "Hari Ini"
                                1 -> "Besok"
                                else -> when (targetDate.dayOfWeek) {
                                    DayOfWeek.MONDAY -> "Senin"
                                    DayOfWeek.TUESDAY -> "Selasa"
                                    DayOfWeek.WEDNESDAY -> "Rabu"
                                    DayOfWeek.THURSDAY -> "Kamis"
                                    DayOfWeek.FRIDAY -> "Jumat"
                                    DayOfWeek.SATURDAY -> "Sabtu"
                                    DayOfWeek.SUNDAY -> "Minggu"
                                }
                            }
                            val isSelected = selectedDayOffset == offset
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) LernspaceDark else LernspaceSurfaceLow,
                                border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                                modifier = Modifier.clickable { selectedDayOffset = offset }
                            ) {
                                Text(
                                    text = "$dayLabel (${targetDate.dayOfMonth}/${targetDate.monthValue})",
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else LernspaceDark,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // 2. Select Subject
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Pilih Mata Kuliah / Bidang Belajar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    if (subjects.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(subjects) { s ->
                                val isSelected = selectedSubject?.id == s.id
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) LernspaceDark else LernspaceSurfaceLow,
                                    border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                                    modifier = Modifier.clickable {
                                        selectedSubject = s
                                        customSubjectName = s.name
                                        selectedTopic = topics.filter { it.subjectId == s.id }.firstOrNull()
                                    }
                                ) {
                                    Text(
                                        text = s.name,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) Color.White else LernspaceDark,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = customSubjectName,
                            onValueChange = { customSubjectName = it },
                            placeholder = { Text("Nama mata kuliah (misal: Matematika, Fisika, Belajar Mandiri)", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // 3. Select Topic / Focus Note
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Target Sub-bab / Fokus Belajar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    if (subjectTopics.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(subjectTopics) { t ->
                                val isSelected = selectedTopic?.id == t.id
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) LernspaceDark else LernspaceSurfaceLow,
                                    border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                                    modifier = Modifier.clickable {
                                        selectedTopic = t
                                        customTopicName = t.title
                                    }
                                ) {
                                    Text(
                                        text = t.title,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) Color.White else LernspaceDark,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = customTopicName,
                        onValueChange = { customTopicName = it },
                        placeholder = { Text(if (selectedTopic != null) "Keterangan tambahan atau nama topik khusus..." else "Ketik topik belajar (misal: Review Bab 1, Latihan Soal)", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 4. Target Duration
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Durasi Belajar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30, 45, 60, 90).forEach { mins ->
                            val isSelected = durationMinutes == mins
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) LernspaceDark else LernspaceSurfaceLow,
                                border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                                modifier = Modifier.clickable { durationMinutes = mins }
                            ) {
                                Text(
                                    text = "${mins}m",
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else LernspaceDark,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // 4b. Availability Window & Multi-Day Mode (SCHED-03, SCHED-04)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Jam Luang: ${String.format(Locale.US, "%02d:00", windowStartHour)} – ${String.format(Locale.US, "%02d:00", windowEndHour)} (${bufferMinutes}m jeda)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LernspaceTextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = scanMultiDay,
                            onClick = { scanMultiDay = !scanMultiDay },
                            label = { Text(if (scanMultiDay) "Scan 7 Hari" else "Hari Target", fontSize = 10.5.sp) },
                            shape = RoundedCornerShape(6.dp)
                        )
                    }
                }

                // 5. Candidate Slots from HybridStudyScheduler (PRD Section 9, SCHED-04..06)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = LernspaceSurfaceLow,
                    border = BorderStroke(1.dp, LernspaceBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (candidateSuggestions.isEmpty()) "Tidak Ada Slot Tersedia" else "Pilih Slot Bebas Bentrok (${candidateSuggestions.size} opsi)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )

                        if (candidateSuggestions.isEmpty()) {
                            Text(
                                text = "Semua jam luang pada rentang ${String.format(Locale.US, "%02d:00", windowStartHour)}–${String.format(Locale.US, "%02d:00", windowEndHour)} terisi jadwal/jeda atau sudah lewat. Aktifkan 'Scan 7 Hari', perkecil durasi, atau perluas jam luang di Pengaturan.",
                                fontSize = 11.sp,
                                color = Color(0xFFDC2626),
                                lineHeight = 15.sp
                            )
                        } else {
                            candidateSuggestions.forEachIndexed { idx, slot ->
                                val sDt = Instant.ofEpochMilli(slot.startEpochMillis).atZone(zoneId).toLocalDateTime()
                                val eDt = Instant.ofEpochMilli(slot.endEpochMillis).atZone(zoneId).toLocalDateTime()
                                val slotDate = sDt.toLocalDate()
                                val dateTag = when (slotDate) {
                                    today -> "Hari Ini"
                                    today.plusDays(1) -> "Besok"
                                    else -> "${slotDate.dayOfMonth}/${slotDate.monthValue}"
                                }
                                val startStr = ScheduleMathUtils.formatTimeHHmm(sDt.hour * 60 + sDt.minute)
                                val endStr = ScheduleMathUtils.formatTimeHHmm(eDt.hour * 60 + eDt.minute)
                                val isChosen = selectedSlotIndex == idx

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isChosen) Color(0xFFEFF6FF) else Color.White,
                                    border = BorderStroke(if (isChosen) 1.5.dp else 1.dp, if (isChosen) AccentBlue else LernspaceBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedSlotIndex = idx }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "$dateTag · $startStr - $endStr",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isChosen) AccentBlue else LernspaceDark
                                                )
                                                if (slot.isRecommended) {
                                                    Surface(shape = RoundedCornerShape(4.dp), color = AccentTeal.copy(alpha = 0.16f)) {
                                                        Text(
                                                            text = "Rekomendasi",
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = AccentTeal,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = slot.reason,
                                                fontSize = 10.sp,
                                                color = LernspaceTextSecondary
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isChosen) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (isChosen) AccentBlue else LernspaceTextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Batal", color = LernspaceTextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = chosenSlot != null,
                        onClick = {
                            val slot = chosenSlot ?: return@Button
                            val sDt = Instant.ofEpochMilli(slot.startEpochMillis).atZone(zoneId).toLocalDateTime()
                            val eDt = Instant.ofEpochMilli(slot.endEpochMillis).atZone(zoneId).toLocalDateTime()
                            val slotDate = sDt.toLocalDate()
                            val finalDayOffset = java.time.temporal.ChronoUnit.DAYS.between(today, slotDate).toInt().coerceAtLeast(0)
                            val finalDayOfWeek = slotDate.dayOfWeek.value
                            val finalStartStr = ScheduleMathUtils.formatTimeHHmm(sDt.hour * 60 + sDt.minute)
                            val finalEndStr = ScheduleMathUtils.formatTimeHHmm(eDt.hour * 60 + eDt.minute)

                            val finalSub = selectedSubject
                            val finalSubName = if (customSubjectName.isNotBlank()) customSubjectName else (selectedSubject?.name ?: "Belajar Mandiri")
                            val finalTop = selectedTopic
                            val finalTopTitle = if (customTopicName.isNotBlank()) customTopicName else (selectedTopic?.title ?: "Review Materi & Latihan")

                            onAccept(
                                finalSub,
                                finalSubName,
                                finalTop,
                                finalTopTitle,
                                durationMinutes,
                                finalDayOffset,
                                finalDayOfWeek,
                                finalStartStr,
                                finalEndStr,
                                slot.reason
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = Color.White)
                    ) {
                        Text("Konfirmasi & Jadwalkan", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Input Day Agenda Manual
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun InputDayAgendaDialog(
    subjects: List<com.lernspace.app.ui.learning.SubjectUi>,
    initialDayOffset: Int,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        type: ScheduleType,
        subject: com.lernspace.app.ui.learning.SubjectUi?,
        customSubjectName: String,
        startTime: String,
        endTime: String,
        dayOffset: Int,
        dayOfWeek: Int,
        room: String
    ) -> Unit
) {
    val today = remember { LocalDate.now() }
    var selectedDayOffset by remember { mutableIntStateOf(initialDayOffset.coerceIn(0, 6)) }
    val selectedDate = remember(selectedDayOffset) { today.plusDays(selectedDayOffset.toLong()) }
    val dayOfWeek = selectedDate.dayOfWeek.value

    var title by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(ScheduleType.STUDY_SESSION) }
    var selectedSubject by remember { mutableStateOf(subjects.firstOrNull()) }
    var customSubjectName by remember { mutableStateOf("") }

    var startTime by remember { mutableStateOf("10:00") }
    var endTime by remember { mutableStateOf("11:30") }
    var room by remember { mutableStateOf("") }

    val dayOffsets = listOf(0, 1, 2, 3, 4, 5, 6)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 6.dp,
            modifier = Modifier.width(460.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tambah Agenda Harian",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null, tint = LernspaceTextSecondary)
                    }
                }

                // 1. Title
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Judul Agenda / Sesi", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = { Text("misal: Belajar Mandiri Kalkulus, Diskusi Kelompok", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 2. Type Selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Kategori Agenda", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            Pair(ScheduleType.STUDY_SESSION, "Belajar"),
                            Pair(ScheduleType.LECTURE, "Kuliah"),
                            Pair(ScheduleType.LAB, "Praktikum"),
                            Pair(ScheduleType.EXAM, "Ujian / Kuis")
                        ).forEach { (type, label) ->
                            val isSelected = selectedType == type
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) LernspaceDark else LernspaceSurfaceLow,
                                border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                                modifier = Modifier.clickable { selectedType = type }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else LernspaceDark,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Target Day
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Pilih Hari", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(dayOffsets) { offset ->
                            val targetDate = today.plusDays(offset.toLong())
                            val dayLabel = when (offset) {
                                0 -> "Hari Ini"
                                1 -> "Besok"
                                else -> when (targetDate.dayOfWeek) {
                                    DayOfWeek.MONDAY -> "Sen"
                                    DayOfWeek.TUESDAY -> "Sel"
                                    DayOfWeek.WEDNESDAY -> "Rab"
                                    DayOfWeek.THURSDAY -> "Kam"
                                    DayOfWeek.FRIDAY -> "Jum"
                                    DayOfWeek.SATURDAY -> "Sab"
                                    DayOfWeek.SUNDAY -> "Min"
                                }
                            }
                            val isSelected = selectedDayOffset == offset
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) LernspaceDark else LernspaceSurfaceLow,
                                border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                                modifier = Modifier.clickable { selectedDayOffset = offset }
                            ) {
                                Text(
                                    text = "$dayLabel (${targetDate.dayOfMonth})",
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color.White else LernspaceDark,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // 4. Subject Selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Mata Kuliah Terkait (Opsional)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    if (subjects.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(subjects) { s ->
                                val isSelected = selectedSubject?.id == s.id
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) LernspaceDark else LernspaceSurfaceLow,
                                    border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                                    modifier = Modifier.clickable {
                                        selectedSubject = if (isSelected) null else s
                                    }
                                ) {
                                    Text(
                                        text = s.name,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) Color.White else LernspaceDark,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = customSubjectName,
                            onValueChange = { customSubjectName = it },
                            placeholder = { Text("Nama mata kuliah (opsional)", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // 5. Time range
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Jam Mulai", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        OutlinedTextField(
                            value = startTime,
                            onValueChange = { startTime = it },
                            placeholder = { Text("08:00") },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Jam Selesai", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        OutlinedTextField(
                            value = endTime,
                            onValueChange = { endTime = it },
                            placeholder = { Text("09:30") },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // 6. Room
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Ruangan / Lokasi (Opsional)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it },
                        placeholder = { Text("misal: Lab Komputer, Perpus Lt 2", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 7. Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Batal", color = LernspaceTextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val finalTitle = title.ifBlank { "Sesi Belajar" }
                            val finalSub = selectedSubject
                            val finalSubName = customSubjectName.ifBlank { selectedSubject?.name ?: "" }
                            onConfirm(
                                finalTitle,
                                selectedType,
                                finalSub,
                                finalSubName,
                                startTime,
                                endTime,
                                selectedDayOffset,
                                dayOfWeek,
                                room
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark, contentColor = Color.White)
                    ) {
                        Text("Simpan Agenda", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
