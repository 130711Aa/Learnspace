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
internal fun DayAgendaView(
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 560.dp

        val agendaPanel: @Composable (Modifier) -> Unit = { panelModifier ->
            Column(
                modifier = panelModifier.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Compact 7-Day Strip (Horizontally scrollable on Mobile so day labels never crush)
                Row(
                    modifier = if (isCompact) {
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    } else {
                        Modifier.fillMaxWidth()
                    },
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
                            1 -> if (isCompact) "Tmrw" else "Tomorrow"
                            else -> shortDay
                        }
                        val bottomLabel = if (offset <= 1) "$shortDay, ${targetDate.dayOfMonth}" else "${targetDate.dayOfMonth} $monthName"
                        val isSelected = selectedDayOffset == offset

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) LernspaceDark else LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                            modifier = (if (isCompact) Modifier.width(68.dp) else Modifier.weight(1f))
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
                                    color = if (isSelected) LernspaceSurfaceCard.copy(alpha = 0.8f) else LernspaceTextSecondary,
                                    maxLines = 1
                                )
                                Text(
                                    text = bottomLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) LernspaceSurfaceCard else LernspaceDark,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Category Filter Row + Timeline/List Mode Switch (Scrollable & non-overlapping on Mobile)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (viewMode == "LIST") {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("ALL", "All", allDayEntries.size),
                                Triple("CLASSES", "Classes", dayClasses.size),
                                Triple("STUDY", "Study", dayPlannerItems.size),
                                Triple("TASKS", "Tasks", dayTasks.size)
                            ).forEach { (key, label, count) ->
                                val isSelected = selectedFilter == key
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isSelected) LernspaceDark else Color.Transparent,
                                    border = if (isSelected) null else BorderStroke(1.dp, LernspaceBorder.copy(alpha = 0.6f)),
                                    modifier = Modifier.clickable { selectedFilter = key }
                                ) {
                                    Text(
                                        text = "$label ($count)",
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) LernspaceSurfaceCard else LernspaceTextSecondary,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${dayClasses.size} Classes · ${dayPlannerItems.size} Study · ${dayTasks.size} Tasks",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (conflictingEntryIds.isNotEmpty()) {
                                val isDark = LocalIsDarkTheme.current
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isDark) Color(0xFFEF4444).copy(alpha = 0.18f) else Color(0xFFFEE2E2),
                                    border = BorderStroke(1.dp, if (isDark) Color(0xFFEF4444).copy(alpha = 0.45f) else Color(0xFFFCA5A5))
                                ) {
                                    Text(
                                        text = "${conflictingEntryIds.size} Bentrok",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDC2626),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    // View Mode Switch (Timeline vs List)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder)
                    ) {
                        Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf("TIMELINE" to (if (isCompact) "Timeline" else "Timeline (Drag)"), "LIST" to "List").forEach { (mode, label) ->
                                val active = viewMode == mode
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (active) LernspaceSurfaceCard else Color.Transparent,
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
                        modifier = if (isCompact) {
                            Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        }
                    )
                } else if (filteredEntries.isEmpty()) {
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
                        modifier = if (isCompact) {
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        },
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

        val rightPanel: @Composable (Modifier) -> Unit = { panelModifier ->
            Column(
                modifier = panelModifier.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // Section 1: Daily Study Target
            Column(
                modifier = Modifier.fillMaxWidth(),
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

            HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

            // Section 2: Smart Auto-Schedule Recommendations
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
                            modifier = if (isCompact) {
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            },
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
                                    color = LernspaceSurfaceCard,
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

        if (isCompact) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                agendaPanel(Modifier.fillMaxWidth())
                HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)
                rightPanel(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                agendaPanel(Modifier.weight(8f).fillMaxHeight())
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = LernspaceBorder
                )
                rightPanel(Modifier.weight(4f).fillMaxHeight())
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

