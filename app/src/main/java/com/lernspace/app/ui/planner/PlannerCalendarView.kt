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
// VIEW 1: Kalender Penuh & Deadline Tugas Interaktif (Interactive Full Calendar)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
internal fun CalendarDeadlineFullView(
    selectedDate: LocalDate,
    displayedMonth: YearMonth,
    onSelectDate: (LocalDate) -> Unit,
    onChangeMonth: (YearMonth) -> Unit,
    tasks: List<TaskUiModel>,
    weeklyClasses: List<WeeklyClassUi>,
    scheduleItems: List<PlannerItemUi> = emptyList(),
    subjects: List<com.lernspace.app.ui.learning.SubjectUi>,
    onToggleTask: (String) -> Unit,
    onRescheduleTaskDate: (taskId: String, newDate: LocalDate) -> Unit,
    onAddNewTaskForDay: () -> Unit,
    onViewSyllabus: (String?) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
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
    val scheduleDateMap = remember(scheduleItems.toList(), todayDate) {
        scheduleItems.groupBy { todayDate.plusDays(it.dayOffset.toLong()) }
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootOffsetInWindow = coords.boundsInRoot().topLeft
            }
    ) {
        val isCompact = maxWidth < 560.dp

        val calendarPanel: @Composable (Modifier) -> Unit = { panelModifier ->
            Column(
                modifier = panelModifier.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { onChangeMonth(displayedMonth.minusMonths(1)) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Month", tint = LernspaceDark)
                            }
                            Text(
                                text = monthFullLabel,
                                style = if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                                    color = LernspaceSurfaceLow,
                                    border = BorderStroke(1.dp, LernspaceBorder),
                                    modifier = Modifier.clickable { onSelectDate(todayDate) }
                                ) {
                                    Text(
                                        text = "Today",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LernspaceDark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (!isCompact) {
                                Text(
                                    text = "Tahan & seret tugas ke tanggal",
                                    fontSize = 10.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                                Text("Deadline", fontSize = if (isCompact) 10.sp else 11.sp, color = LernspaceTextSecondary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(LernspaceDark))
                                Text("Classes", fontSize = if (isCompact) 10.sp else 11.sp, color = LernspaceTextSecondary)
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

                                        val daySessions = scheduleDateMap[cellDate].orEmpty().sortedBy { it.startTime }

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
                                                isDropHovered -> if (isDark) AccentBlue.copy(alpha = 0.25f) else Color(0xFFDBEAFE)
                                                isSelected -> if (isDark) AccentBlue.copy(alpha = 0.16f) else Color(0xFFEFF6FF)
                                                isToday -> if (isDark) Color(0xFF16A34A).copy(alpha = 0.16f) else Color(0xFFF0FDF4)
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
                                                        if (isCompact) {
                                                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF16A34A)))
                                                        } else {
                                                            Surface(shape = RoundedCornerShape(3.dp), color = Color(0xFF16A34A)) {
                                                                Text("TODAY", fontSize = 7.5.sp, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp))
                                                            }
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
                                                    if (daySessions.isNotEmpty()) {
                                                        val firstSession = daySessions.first()
                                                        val sessionColor = subjects.find { it.id == firstSession.subjectId }?.color ?: AccentTeal
                                                        Surface(
                                                            shape = RoundedCornerShape(3.dp),
                                                            color = sessionColor.copy(alpha = 0.14f),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Text(
                                                                text = if (daySessions.size == 1) firstSession.title else "${daySessions.size} Sesi Belajar",
                                                                fontSize = 8.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = sessionColor,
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

        val detailsPanel: @Composable (Modifier) -> Unit = { panelModifier ->
            Column(
                modifier = panelModifier.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Section 1: Selected Day Details
                Column(
                    modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().weight(1f),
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
                            modifier = if (isCompact) {
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 320.dp)
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            },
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
                                    Text(
                                        text = "No task deadlines on this date.",
                                        fontSize = 11.sp,
                                        color = LernspaceTextSecondary,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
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
                                            isOverdue -> if (isDark) Color(0xFFEF4444).copy(alpha = 0.18f) else Color(0xFFFEE2E2).copy(alpha = 0.7f)
                                            else -> if (isDark) Color(0xFFEF4444).copy(alpha = 0.10f) else Color(0xFFFEF2F2).copy(alpha = 0.5f)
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
                                                    color = LernspaceSurfaceCard,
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

                HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

                // Section 2: Upcoming & Overdue Deadlines
                Column(
                    modifier = Modifier.fillMaxWidth(),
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
                                    color = if (isOverdue) {
                                        if (isDark) Color(0xFFEF4444).copy(alpha = 0.16f) else Color(0xFFFEF2F2)
                                    } else LernspaceSurfaceLow,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isOverdue) {
                                            if (isDark) Color(0xFFEF4444).copy(alpha = 0.45f) else Color(0xFFFCA5A5)
                                        } else LernspaceBorder.copy(alpha = 0.7f)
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

        if (isCompact) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                calendarPanel(Modifier.fillMaxWidth().height(380.dp))
                HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)
                detailsPanel(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                calendarPanel(Modifier.weight(7f).fillMaxHeight())
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = LernspaceBorder
                )
                detailsPanel(Modifier.weight(5f).fillMaxHeight())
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

