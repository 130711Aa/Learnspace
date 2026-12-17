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


// ─────────────────────────────────────────────────────────────────────────────
// VIEW: Daftar Semua Tugas (Interactive Task & Assignment Manager)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
internal fun TaskListView(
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 560.dp

        val listPanel: @Composable (Modifier) -> Unit = { panelModifier ->
            Column(
                modifier = panelModifier.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Consolidated Filter & Sort Bar (2 scrollable rows on Mobile, 1 row on Tablet)
                val statusFilterBar: @Composable () -> Unit = {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LernspaceSurfaceLow,
                        border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            listOf(
                                Pair("ALL", "All ($totalCount)"),
                                Pair("PENDING", "Pending ($pendingCount)"),
                                Pair("OVERDUE", "Overdue ($overdueCount)"),
                                Pair("COMPLETED", "Done ($completedCount)")
                            ).forEach { (key, label) ->
                                val selected = selectedStatusFilter == key
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (selected) LernspaceSurfaceCard else Color.Transparent,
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
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                val sortControlsRow: @Composable () -> Unit = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            Pair("DUE_DATE", "Sort Deadline"),
                            Pair("PRIORITY", "Sort Priority")
                        ).forEach { (key, label) ->
                            val selected = sortBy == key
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) LernspaceDark else Color.Transparent,
                                border = if (selected) null else BorderStroke(1.dp, LernspaceBorder.copy(alpha = 0.6f)),
                                modifier = Modifier.clickable { sortBy = key }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) LernspaceSurfaceCard else LernspaceTextSecondary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                if (isCompact) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        statusFilterBar()
                        sortControlsRow()
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        statusFilterBar()
                        sortControlsRow()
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
                        modifier = if (isCompact) {
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        },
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
                        modifier = if (isCompact) {
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        },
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

        val sidebarPanel: @Composable (Modifier) -> Unit = { panelModifier ->
            Column(
                modifier = panelModifier.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // Section 1: Progress Overview
            Column(
                modifier = Modifier.fillMaxWidth(),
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LernspaceSurfaceLow, RoundedCornerShape(8.dp))
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        Triple("$totalCount", "Total", LernspaceDark),
                        Triple("$pendingCount", "Pending", Color(0xFFD97706)),
                        Triple("$completedCount", "Done", Color(0xFF059669))
                    ).forEachIndexed { idx, (num, lbl, col) ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(num, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = col)
                            Text(lbl, fontSize = 10.5.sp, color = LernspaceTextSecondary)
                        }
                        if (idx < 2) {
                            VerticalDivider(
                                modifier = Modifier.height(26.dp),
                                thickness = 1.dp,
                                color = LernspaceBorder
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

            // Section 2: Inline Quick Add Task
            Column(
                modifier = Modifier.fillMaxWidth(),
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
                            focusedContainerColor = LernspaceSurfaceCard,
                            unfocusedContainerColor = LernspaceSurfaceCard,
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
                                    color = if (selected) s.color else LernspaceSurfaceCard,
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
                            color = LernspaceSurfaceCard,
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

        if (isCompact) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                listPanel(Modifier.fillMaxWidth())
                HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)
                sidebarPanel(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                listPanel(Modifier.weight(8f).fillMaxHeight())
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = LernspaceBorder
                )
                sidebarPanel(Modifier.weight(4f).fillMaxHeight())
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

    val isDark = LocalIsDarkTheme.current

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            isDone -> LernspaceSurfaceLow
            isOverdue -> if (isDark) Color(0xFFEF4444).copy(alpha = 0.16f) else Color(0xFFFEF2F2).copy(alpha = 0.65f)
            else -> LernspaceSurfaceCard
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
                            "HIGH" -> if (isDark) Color(0xFFEF4444).copy(alpha = 0.20f) else Color(0xFFFEE2E2)
                            "MEDIUM" -> LernspaceSurfaceLow
                            else -> if (isDark) AccentBlue.copy(alpha = 0.20f) else Color(0xFFDBEAFE)
                        }
                        val priorityFg = when (task.priority.uppercase()) {
                            "HIGH" -> if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                            "MEDIUM" -> LernspaceTextSecondary
                            else -> if (isDark) Color(0xFF93C5FD) else Color(0xFF2563EB)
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
                                "IN_PROGRESS" -> if (isDark) AccentBlue.copy(alpha = 0.20f) else Color(0xFFDBEAFE)
                                "COMPLETED" -> if (isDark) Color(0xFF10B981).copy(alpha = 0.20f) else Color(0xFFD1FAE5)
                                "CANCELLED" -> LernspaceSurfaceLow
                                else -> LernspaceSurfaceLow
                            }
                            val statusFg = when (task.status.uppercase()) {
                                "IN_PROGRESS" -> if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
                                "COMPLETED" -> if (isDark) Color(0xFF6EE7B7) else Color(0xFF059669)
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
                                isNearDue -> if (isDark) Color(0xFFEF4444).copy(alpha = 0.16f) else Color(0xFFFEF2F2)
                                else -> if (isDark) AccentBlue.copy(alpha = 0.16f) else Color(0xFFEFF6FF)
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

