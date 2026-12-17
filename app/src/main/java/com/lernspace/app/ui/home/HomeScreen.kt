package com.lernspace.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.R
import com.lernspace.app.core.scheduling.PlannerDateUtils
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.data.repository.TaskUiModel
import com.lernspace.app.data.repository.WeeklyClassUi
import com.lernspace.app.navigation.Screen
import com.lernspace.app.ui.learning.TopicStatus
import com.lernspace.app.ui.planner.InputTaskDialog
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.NoteEditorScreen
import com.lernspace.app.ui.workspace.model.NoteUiModel
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.util.Calendar
import java.util.Locale
import java.util.UUID

private fun parseTimeToMinutes(timeStr: String): Int {
    val parts = timeStr.trim().split(":")
    if (parts.size >= 2) {
        val h = parts[0].toIntOrNull() ?: 0
        val m = parts[1].toIntOrNull() ?: 0
        return h * 60 + m
    }
    return 0
}

enum class ClassTimingStatus {
    ONGOING,
    UPCOMING_TODAY,
    UPCOMING_NEXT_DAY,
    NONE
}

data class NextUpScheduleInfo(
    val weeklyClass: WeeklyClassUi?,
    val status: ClassTimingStatus,
    val badgeLabel: String,
    val badgeColor: Color,
    val dayLabel: String
)

@Composable
fun HomeScreen(
    onNavigateToScreen: (String) -> Unit = {},
    onQuickAddTask: () -> Unit = {}
) {
    val subjects = AcademicWorkspaceState.subjects
    val topics = AcademicWorkspaceState.topics
    val notes = AcademicWorkspaceState.notes
    val tasks = AcademicWorkspaceState.tasks
    val weeklyClasses = AcademicWorkspaceState.weeklyClasses

    val isDark = LocalIsDarkTheme.current
    var showAddTaskDialog by remember { mutableStateOf(false) }

    // Dynamic Live Date & Time Engine
    val now = remember { Calendar.getInstance() }
    val formattedCurrentDate = remember {
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("EEEE, d MMM yyyy", Locale("id", "ID"))
        val res = sdf.format(cal.time)
        res.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("id", "ID")) else it.toString() }
    }

    val javaDow = now.get(Calendar.DAY_OF_WEEK)
    val currentDayOfWeek = if (javaDow == Calendar.SUNDAY) 7 else javaDow - 1 // 1=Mon ... 7=Sun
    val currentDayName = when (currentDayOfWeek) {
        1 -> "Senin"
        2 -> "Selasa"
        3 -> "Rabu"
        4 -> "Kamis"
        5 -> "Jumat"
        6 -> "Sabtu"
        else -> "Minggu"
    }

    val currentMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)

    // Today's classes sorted by start time
    val todayClasses = remember(weeklyClasses.toList(), currentDayOfWeek) {
        weeklyClasses.filter { it.dayOfWeek == currentDayOfWeek }.sortedBy { parseTimeToMinutes(it.startTime) }
    }

    // Smart Upcoming Schedule Item (ala live timetable)
    val monochromeAccent = LernspaceDark
    val nextUpSchedule = remember(weeklyClasses.toList(), todayClasses, currentDayOfWeek, currentMinutes, monochromeAccent) {
        // 1. Ongoing class right now
        val ongoingToday = todayClasses.firstOrNull { c ->
            val startM = parseTimeToMinutes(c.startTime)
            val endM = parseTimeToMinutes(c.endTime)
            currentMinutes in startM..endM
        }
        if (ongoingToday != null) {
            return@remember NextUpScheduleInfo(
                weeklyClass = ongoingToday,
                status = ClassTimingStatus.ONGOING,
                badgeLabel = "SEDANG BERLANGSUNG · HINGGA ${ongoingToday.endTime}",
                badgeColor = Color(0xFF10B981),
                dayLabel = "Hari Ini ($currentDayName)"
            )
        }

        // 2. Upcoming class today later
        val upcomingToday = todayClasses.firstOrNull { c ->
            parseTimeToMinutes(c.startTime) > currentMinutes
        }
        if (upcomingToday != null) {
            return@remember NextUpScheduleInfo(
                weeklyClass = upcomingToday,
                status = ClassTimingStatus.UPCOMING_TODAY,
                badgeLabel = "${upcomingToday.startTime} · UPCOMING CLASS HARI INI",
                badgeColor = monochromeAccent,
                dayLabel = "Hari Ini ($currentDayName)"
            )
        }

        // 3. Next closest class in the upcoming days (tomorrow through next week)
        for (offset in 1..7) {
            val targetDay = ((currentDayOfWeek - 1 + offset) % 7) + 1
            val classesOnTargetDay = weeklyClasses
                .filter { it.dayOfWeek == targetDay }
                .sortedBy { parseTimeToMinutes(it.startTime) }

            if (classesOnTargetDay.isNotEmpty()) {
                val nextClass = classesOnTargetDay.first()
                val targetDayName = when (targetDay) {
                    1 -> "Senin"
                    2 -> "Selasa"
                    3 -> "Rabu"
                    4 -> "Kamis"
                    5 -> "Jumat"
                    6 -> "Sabtu"
                    else -> "Minggu"
                }
                val relativeLabel = if (offset == 1) "Besok ($targetDayName)" else targetDayName
                return@remember NextUpScheduleInfo(
                    weeklyClass = nextClass,
                    status = ClassTimingStatus.UPCOMING_NEXT_DAY,
                    badgeLabel = "$targetDayName, ${nextClass.startTime} · JADWAL TERDEKAT",
                    badgeColor = monochromeAccent,
                    dayLabel = relativeLabel
                )
            }
        }

        NextUpScheduleInfo(
            weeklyClass = null,
            status = ClassTimingStatus.NONE,
            badgeLabel = "TIDAK ADA JADWAL KELAS",
            badgeColor = Color(0xFF64748B),
            dayLabel = ""
        )
    }

    val nextUpClass = nextUpSchedule.weeklyClass
    val nextUpTopic = remember(nextUpClass, topics.size) {
        topics.find { it.subjectId == nextUpClass?.subjectId } ?: topics.firstOrNull()
    }

    val todayLocalDate = remember { LocalDate.now() }
    val currentLocalTime = remember { LocalTime.now() }
    val pendingTasks = remember(tasks.toList(), todayLocalDate) {
        tasks.filter { !it.isCompleted && !it.status.equals("COMPLETED", true) && !it.status.equals("CANCELLED", true) }
            .sortedWith(compareBy<TaskUiModel> {
                val parsed = PlannerDateUtils.parseDueLocalDate(it.dueDate, it.dueDayNumber, todayLocalDate)
                !PlannerDateUtils.isTaskOverdue(parsed, it.dueTime, it.isCompleted, it.status, todayLocalDate, currentLocalTime)
            }.thenBy {
                PlannerDateUtils.parseDueLocalDate(it.dueDate, it.dueDayNumber, todayLocalDate) ?: LocalDate.MAX
            }.thenBy { it.dueTime })
    }
    val overdueTasksCount = remember(pendingTasks, todayLocalDate) {
        pendingTasks.count { task ->
            val parsed = PlannerDateUtils.parseDueLocalDate(task.dueDate, task.dueDayNumber, todayLocalDate)
            PlannerDateUtils.isTaskOverdue(parsed, task.dueTime, task.isCompleted, task.status, todayLocalDate, currentLocalTime)
        }
    }
    val masteredTopicsCount = remember(topics.size, topics.map { it.status }) {
        topics.count { it.status == TopicStatus.COMFORTABLE || it.status == TopicStatus.MASTERED }
    }
    val recentNotes = remember(notes.size) {
        notes.take(4)
    }

    com.lernspace.app.ui.components.RegisterTopBarActions(
        com.lernspace.app.navigation.Screen.Home.route,
        Pair(isDark, HomeHubState.selectedTab)
    ) {
        if (HomeHubState.selectedTab == HomeHubTab.TODAY) {
            OutlinedButton(
                onClick = {
                    val newScratchpad = AcademicWorkspaceState.createScratchpad()
                    AcademicWorkspaceState.openNoteEditor(newScratchpad)
                },
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(painterResource(R.drawable.ic_fn_pencil), null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
                Spacer(modifier = Modifier.width(5.dp))
                Text("Quick Note", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
            }

            Button(
                onClick = { showAddTaskDialog = true },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LernspaceDark,
                    contentColor = LernspaceSurfaceCard
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(painterResource(R.drawable.ic_fn_pencil_ruler), null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Add Task", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // ── Responsive Editorial & Agenda Layout (2-Col on Tablet, 1-Col on Phone) ─
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 560.dp

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 16.dp)
    ) {
        // Top Bar: Date & Inline Study Summary Strip
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = formattedCurrentDate.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = LernspaceTextSecondary
            )

            if (isCompact) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LernspaceSurfaceLow, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomeMetricItem(
                            label = "Mata Kuliah",
                            value = "${subjects.size} Mapel",
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(
                            modifier = Modifier.height(26.dp),
                            thickness = 1.dp,
                            color = LernspaceBorder
                        )
                        HomeMetricItem(
                            label = "Silabus Dikuasai",
                            value = "$masteredTopicsCount/${topics.size}",
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HomeMetricItem(
                            label = "Tugas Pending",
                            value = "${pendingTasks.size} Tugas",
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(
                            modifier = Modifier.height(26.dp),
                            thickness = 1.dp,
                            color = LernspaceBorder
                        )
                        HomeMetricItem(
                            label = "Total Catatan",
                            value = "${notes.size} Notes",
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(LernspaceSurfaceLow, RoundedCornerShape(8.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeMetricItem(
                        label = "Mata Kuliah",
                        value = "${subjects.size} Mapel",
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.height(26.dp),
                        thickness = 1.dp,
                        color = LernspaceBorder
                    )
                    HomeMetricItem(
                        label = "Silabus Dikuasai",
                        value = "$masteredTopicsCount/${topics.size}",
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp)
                    )
                    VerticalDivider(
                        modifier = Modifier.height(26.dp),
                        thickness = 1.dp,
                        color = LernspaceBorder
                    )
                    HomeMetricItem(
                        label = "Tugas Pending",
                        value = "${pendingTasks.size} Tugas",
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp)
                    )
                    VerticalDivider(
                        modifier = Modifier.height(26.dp),
                        thickness = 1.dp,
                        color = LernspaceBorder
                    )
                    HomeMetricItem(
                        label = "Total Catatan",
                        value = "${notes.size} Notes",
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 16.dp)
                    )
                }
            }
        }

        val addLeftColumnItems: LazyListScope.() -> Unit = {

        // 2. Next Up Spotlight (Clean Left-Accent Editorial Callout)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .background(LernspaceSurfaceCard, RoundedCornerShape(8.dp))
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(
                            nextUpSchedule.badgeColor,
                            RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp)
                        )
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = nextUpSchedule.badgeColor
                            )
                            Text(
                                text = nextUpSchedule.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = (nextUpClass?.subjectName ?: "LERNSPACE").uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column {
                        val heroTitle = nextUpTopic?.title ?: if (nextUpClass != null) {
                            if (nextUpClass.subjectCode.isNotBlank()) "${nextUpClass.subjectName} (${nextUpClass.subjectCode})" else nextUpClass.subjectName
                        } else "Mulai Sesi Belajar Anda"

                        val heroSubtitle = nextUpTopic?.description ?: if (nextUpClass != null) {
                            buildString {
                                append("${nextUpSchedule.dayLabel} • ${nextUpClass.startTime} - ${nextUpClass.endTime}")
                                if (!nextUpClass.room.isNullOrBlank()) append(" • Ruang: ${nextUpClass.room}")
                                if (!nextUpClass.lecturer.isNullOrBlank()) append(" • Dosen: ${nextUpClass.lecturer}")
                            }
                        } else "Pilih materi di silabus atau buat catatan baru di Canvas Workspace."

                        Text(
                            text = heroTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = heroSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LernspaceTextSecondary
                        )
                    }

                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (nextUpTopic != null) {
                                    val existing = notes.find { it.topicId == nextUpTopic.id }
                                    if (existing != null) {
                                        AcademicWorkspaceState.openNoteEditor(existing)
                                    } else {
                                        val subj = subjects.find { it.id == nextUpTopic.subjectId } ?: subjects.firstOrNull()
                                        if (subj != null) {
                                            val newNote = AcademicWorkspaceState.createNoteForTopic(subj, nextUpTopic)
                                            AcademicWorkspaceState.openNoteEditor(newNote)
                                        } else {
                                            val newScratchpad = AcademicWorkspaceState.createScratchpad(title = nextUpTopic.title)
                                            AcademicWorkspaceState.openNoteEditor(newScratchpad)
                                        }
                                    }
                                } else if (nextUpClass != null) {
                                    val targetClass = nextUpClass
                                    val subj = subjects.find { it.id == targetClass.subjectId } ?: subjects.firstOrNull()
                                    if (subj != null) {
                                        val existing = notes.find { it.subjectId == subj.id }
                                        if (existing != null) {
                                            AcademicWorkspaceState.openNoteEditor(existing)
                                        } else {
                                            val newScratchpad = AcademicWorkspaceState.createScratchpad(title = "Catatan ${subj.name}")
                                            AcademicWorkspaceState.openNoteEditor(newScratchpad)
                                        }
                                    } else {
                                        val newScratchpad = AcademicWorkspaceState.createScratchpad(title = targetClass.subjectName)
                                        AcademicWorkspaceState.openNoteEditor(newScratchpad)
                                    }
                                } else {
                                    val newScratchpad = AcademicWorkspaceState.createScratchpad()
                                    AcademicWorkspaceState.openNoteEditor(newScratchpad)
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDark) Color.White else Color.Black,
                                contentColor = if (isDark) Color.Black else Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(painterResource(R.drawable.ic_fn_note), null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buka Catatan Canvas", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = {
                                if (nextUpTopic != null) {
                                    onNavigateToScreen(Screen.Learning.route)
                                } else {
                                    onNavigateToScreen(Screen.Planner.route)
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, LernspaceBorder),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (nextUpTopic != null) Icons.Filled.AutoStories else Icons.Filled.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = LernspaceDark
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (nextUpTopic != null) "Lihat di Silabus" else "Lihat di Jadwal Kuliah",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceDark,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 3. Section: Jadwal Kuliah Hari Ini (Timeline List)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeSectionHeader(
                    title = "Jadwal Kuliah Hari Ini ($currentDayName)",
                    badgeText = "${todayClasses.size} Kelas",
                    actionLabel = "Buka Jadwal Penuh",
                    onActionClick = { onNavigateToScreen(Screen.Planner.route) }
                )
                HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

                if (todayClasses.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Filled.EventAvailable,
                            contentDescription = null,
                            tint = AccentTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Tidak ada jadwal kuliah hari ini ($currentDayName)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceDark
                            )
                            if (nextUpClass != null) {
                                Text(
                                    text = "Jadwal terdekat: ${nextUpClass.subjectName} (${nextUpSchedule.dayLabel}, ${nextUpClass.startTime})",
                                    fontSize = 11.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                        }
                    }
                } else {
                    Column {
                        todayClasses.forEachIndexed { index, c ->
                            val subj = subjects.find { it.id == c.subjectId }
                            val subColor = subj?.color ?: AccentBlue
                            val startM = parseTimeToMinutes(c.startTime)
                            val endM = parseTimeToMinutes(c.endTime)
                            val isOngoing = currentMinutes in startM..endM
                            val isFinished = currentMinutes > endM

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isOngoing) Modifier.background(subColor.copy(alpha = 0.08f), RoundedCornerShape(6.dp))
                                        else Modifier
                                    )
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.width(104.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (isFinished) LernspaceTextSecondary else subColor)
                                        )
                                        Text(
                                            text = "${c.startTime} - ${c.endTime}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = LernspaceTextSecondary
                                        )
                                    }

                                    Column {
                                        Text(
                                            text = if (c.subjectCode.isNotBlank()) "${c.subjectName} (${c.subjectCode})" else c.subjectName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isFinished) LernspaceTextSecondary else LernspaceDark,
                                            textDecoration = if (isFinished) TextDecoration.LineThrough else null
                                        )
                                        Text(
                                            text = "Ruang: ${c.room ?: "TBA"}",
                                            fontSize = 11.sp,
                                            color = LernspaceTextSecondary
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = when {
                                        isOngoing -> Color(0xFF10B981).copy(alpha = 0.15f)
                                        isFinished -> LernspaceBorder.copy(alpha = 0.5f)
                                        else -> subColor.copy(alpha = 0.12f)
                                    }
                                ) {
                                    Text(
                                        text = when {
                                            isOngoing -> "SEDANG BERLANGSUNG"
                                            isFinished -> "SELESAI ✓"
                                            else -> c.type
                                        },
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isOngoing -> Color(0xFF047857)
                                            isFinished -> LernspaceTextSecondary
                                            else -> subColor
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (index < todayClasses.lastIndex) {
                                HorizontalDivider(thickness = 0.5.dp, color = LernspaceBorder)
                            }
                        }
                    }
                }
            }
        }

        // 4. Section: Deadline Tugas Mendesak (Clean Task Checklist)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Deadline Tugas Mendesak",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder)
                        ) {
                            Text(
                                text = "${pendingTasks.size} Pending",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (overdueTasksCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isDark) Color(0xFFEF4444).copy(alpha = 0.18f) else Color(0xFFFEE2E2),
                                border = BorderStroke(1.dp, if (isDark) Color(0xFFEF4444).copy(alpha = 0.45f) else Color(0xFFFCA5A5))
                            ) {
                                Text(
                                    text = "$overdueTasksCount Overdue",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable { onNavigateToScreen(Screen.Planner.route) }
                    ) {
                        Text(
                            text = "Buka Daftar Tugas",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = LernspaceDark,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

                if (pendingTasks.isEmpty()) {
                    Text(
                        text = "Semua tugas beres! Tidak ada deadline mendesak.",
                        fontSize = 12.sp,
                        color = LernspaceTextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column {
                        val visibleTasks = pendingTasks.take(4)
                        visibleTasks.forEachIndexed { index, task ->
                            val parsedDue = PlannerDateUtils.parseDueLocalDate(task.dueDate, task.dueDayNumber, todayLocalDate)
                            val isOverdue = PlannerDateUtils.isTaskOverdue(
                                parsedDue, task.dueTime, task.isCompleted, task.status, todayLocalDate, currentLocalTime
                            )
                            val isDueToday = !isOverdue && parsedDue == todayLocalDate
                            val displayDue = PlannerDateUtils.formatDueDateDisplay(task.dueDate, task.dueDayNumber, todayLocalDate)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        when {
                                            task.isCompleted -> Modifier.background(LernspaceSurfaceLow, RoundedCornerShape(6.dp))
                                            isOverdue -> Modifier.background(if (isDark) Color(0xFFEF4444).copy(alpha = 0.16f) else Color(0xFFFEF2F2), RoundedCornerShape(6.dp))
                                            else -> Modifier
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IconButton(
                                        onClick = { AcademicWorkspaceState.toggleTaskCompletion(task.id) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (task.isCompleted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                            contentDescription = "Done",
                                            tint = if (task.isCompleted) Color(0xFF16A34A) else if (isOverdue) Color(0xFFDC2626) else LernspaceTextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = task.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (task.isCompleted) LernspaceTextSecondary else LernspaceDark,
                                            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${task.subjectName ?: "Umum"} • Due $displayDue (${task.dueTime})",
                                            fontSize = 10.sp,
                                            color = if (isOverdue) Color(0xFFDC2626) else LernspaceTextSecondary
                                        )
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isOverdue) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = Color(0xFFDC2626)
                                        ) {
                                            Text(
                                                text = "OVERDUE",
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (isDueToday) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = LernspaceDark
                                        ) {
                                            Text(
                                                text = "TODAY",
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = LernspaceSurfaceCard,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (task.priority.uppercase() == "HIGH") {
                                            if (isDark) Color(0xFFEF4444).copy(alpha = 0.20f) else Color(0xFFFEE2E2)
                                        } else {
                                            if (isDark) Color(0xFFF59E0B).copy(alpha = 0.20f) else Color(0xFFFEF3C7)
                                        }
                                    ) {
                                        Text(
                                            text = task.priority.uppercase(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (task.priority.uppercase() == "HIGH") {
                                                if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                                            } else {
                                                if (isDark) Color(0xFFFCD34D) else Color(0xFFD97706)
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (index < visibleTasks.lastIndex) {
                                HorizontalDivider(thickness = 0.5.dp, color = LernspaceBorder)
                            }
                        }
                    }
                }
            }
        }
        }

        val addRightColumnItems: LazyListScope.() -> Unit = {
        // 5. Mimo Lab (Interactive STEM Strip)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(LernspaceSurfaceLow)
                    .clickable { onNavigateToScreen(Screen.MimoLab.route) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0284C7).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Functions,
                            contentDescription = null,
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Mimo Lab (Simulasi STEM)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        Text(
                            text = "Simulasi Bidang Miring, Riemann, & Siklus Carnot — uji parameter fisika secara real-time.",
                            fontSize = 11.sp,
                            color = LernspaceTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Buka Lab",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0284C7)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        // 6. Section: Catatan Terbaru (Desk)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeSectionHeader(
                    title = "Catatan Terbaru (Desk)",
                    actionLabel = "Ke Workspace",
                    onActionClick = { onNavigateToScreen(Screen.Workspace.route) }
                )
                HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

                if (recentNotes.isEmpty()) {
                    Text(
                        text = "Belum ada catatan dibuat. Ketuk 'Quick Note' untuk mulai mencoret di kanvas.",
                        fontSize = 12.sp,
                        color = LernspaceTextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column {
                        recentNotes.forEachIndexed { index, note ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { AcademicWorkspaceState.openNoteEditor(note) }
                                    .padding(horizontal = 4.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(LernspaceDark)
                                        )
                                        Text(
                                            text = note.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LernspaceDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "• ${note.subject}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = LernspaceTextSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = note.displaySnippet,
                                        fontSize = 11.sp,
                                        color = LernspaceTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 14.dp)
                                    )
                                }

                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Buka",
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            if (index < recentNotes.lastIndex) {
                                HorizontalDivider(thickness = 0.5.dp, color = LernspaceBorder)
                            }
                        }
                    }
                }
            }
        }

        // 7. Section: Mata Kuliah Terdaftar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeSectionHeader(
                    title = "Mata Kuliah Terdaftar",
                    actionLabel = "Ke Silabus",
                    onActionClick = { onNavigateToScreen(Screen.Learning.route) }
                )
                HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

                if (subjects.isEmpty()) {
                    Text(
                        text = "Belum ada mata kuliah terdaftar. Buka Silabus untuk menambahkan.",
                        fontSize = 12.sp,
                        color = LernspaceTextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    Column {
                        subjects.forEachIndexed { index, subject ->
                            val count = topics.count { it.subjectId == subject.id }
                            val mastered = topics.count { it.subjectId == subject.id && (it.status == TopicStatus.COMFORTABLE || it.status == TopicStatus.MASTERED) }
                            val pct = if (count > 0) (mastered.toFloat() / count * 100).toInt() else 0

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateToScreen(Screen.Learning.route) }
                                    .padding(horizontal = 4.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(subject.color)
                                    )
                                    Text(
                                        text = subject.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = LernspaceDark
                                    )
                                }

                                Text(
                                    text = "$pct% ($mastered/$count bab)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (pct >= 50) Color(0xFF16A34A) else LernspaceTextSecondary
                                )
                            }
                            if (index < subjects.lastIndex) {
                                HorizontalDivider(thickness = 0.5.dp, color = LernspaceBorder)
                            }
                        }
                    }
                }
            }
        }
        }

        if (isCompact) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                addLeftColumnItems()
                addRightColumnItems()
            }
        } else {
            // Main 2-Column Editorial Spread (60% Primary Agenda / 40% Workspace & Reference)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // ── Left Column (~60%): Next Up + Today's Schedule + Urgent Tasks ──
                LazyColumn(
                    modifier = Modifier
                        .weight(1.35f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    addLeftColumnItems()
                }

                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = LernspaceBorder
                )

                // ── Right Column (~40%): Mimo Lab + Recent Notes + Subjects ───────
                LazyColumn(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    addRightColumnItems()
                }
            }
        }
    }
    }

    // ── Dialog: Input Tugas & Set Deadline ────────────────────────────────────
    if (showAddTaskDialog) {
        InputTaskDialog(
            subjects = subjects,
            topics = topics,
            initialDayNumber = todayLocalDate.dayOfMonth,
            initialDate = todayLocalDate,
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
}

@Composable
private fun HomeMetricItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = LernspaceTextSecondary
        )
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = LernspaceDark
        )
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    badgeText: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LernspaceSurfaceLow,
                    border = BorderStroke(1.dp, LernspaceBorder)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (actionLabel != null && onActionClick != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.clickable(onClick = onActionClick)
            ) {
                Text(
                    text = actionLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = LernspaceDark
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = LernspaceDark,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}
