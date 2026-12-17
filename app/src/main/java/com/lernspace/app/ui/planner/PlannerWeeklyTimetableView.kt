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
// VIEW 2: Jadwal Mapel Mingguan Timetable Grid
// Lebar blok = kolom hari, Tinggi blok = durasi pelajaran (proporsional waktu)
// ─────────────────────────────────────────────────────────────────────────────

internal fun parseTimeToMinutes(t: String): Int {
    val parts = t.split(":")
    val h = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 0
    val m = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
    return h * 60 + m
}

internal fun formatMinutesToTime(mins: Int): String {
    val h = (mins / 60) % 24
    val m = mins % 60
    return String.format(Locale.US, "%02d:%02d", h, m)
}

@Composable
internal fun WeeklyTimetableBuilderView(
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 560.dp

        val timetablePanel: @Composable (Modifier) -> Unit = { panelModifier ->
            Column(
                modifier = panelModifier.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text(
                            text = if (isCompact) "Timetable" else "Weekly Class Timetable",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                                maxLines = 1,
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
                                        color = Color(0xFFDC2626),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (!isCompact) {
                        Text(
                            text = "Tahan & seret blok kelas untuk pindah jam/hari (snap 15m)",
                            fontSize = 11.sp,
                            color = LernspaceTextSecondary
                        )
                    }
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .border(BorderStroke(1.dp, LernspaceBorder), RoundedCornerShape(8.dp))
                    .clip(RoundedCornerShape(8.dp))
                    .background(LernspaceSurfaceCard)
            ) {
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

        val rightPanel: @Composable (Modifier) -> Unit = { panelModifier ->
            Column(
                modifier = panelModifier.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section 1: Kelas Hari Ini
                Column(
                    modifier = if (isCompact) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().weight(1f),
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
                            modifier = if (isCompact) {
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            },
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

            HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

            // Section 2: Slot Kosong Terdeteksi
            Column(
                modifier = Modifier.fillMaxWidth(),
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

        if (isCompact) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                timetablePanel(Modifier.fillMaxWidth().height(420.dp))
                HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)
                rightPanel(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                timetablePanel(Modifier.weight(9f).fillMaxHeight())
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = LernspaceBorder
                )
                rightPanel(Modifier.weight(3f).fillMaxHeight())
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

