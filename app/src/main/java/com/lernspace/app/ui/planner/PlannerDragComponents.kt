package com.lernspace.app.ui.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.lernspace.app.core.scheduling.ScheduleMathUtils
import com.lernspace.app.data.repository.PlannerItemUi
import com.lernspace.app.data.repository.ScheduleType
import com.lernspace.app.data.repository.WeeklyClassUi
import com.lernspace.app.ui.learning.SubjectUi
import com.lernspace.app.ui.theme.*
import kotlin.math.roundToInt

/**
 * Interactive 06:00 - 22:00 Day Agenda Timeline Grid supporting:
 * - Long-press & drag to reschedule PlannerItemUi blocks (15-min snap, CAL-08)
 * - Bottom edge drag handle to resize session duration (15-min snap)
 * - Live overlap/conflict highlighting against classes & other study blocks (CAL-10)
 */
@Composable
fun DayAgendaTimelineGrid(
    dayClasses: List<WeeklyClassUi>,
    dayPlannerItems: List<PlannerItemUi>,
    subjects: List<SubjectUi>,
    isToday: Boolean,
    onRescheduleItem: (item: PlannerItemUi, newStart: String, newEnd: String) -> Unit,
    onAcceptSuggestion: (String) -> Unit,
    onTogglePlannerComplete: (PlannerItemUi) -> Unit,
    onOpenNote: (PlannerItemUi) -> Unit,
    onDeleteItem: (PlannerItemUi) -> Unit,
    modifier: Modifier = Modifier
) {
    val startHour = 6
    val endHour = 22
    val totalHours = endHour - startHour
    val hourHeight = 60.dp // 1 minute = 1 dp
    val totalGridHeight = (totalHours * 60).dp
    val timeColWidth = 56.dp

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val verticalScrollState = rememberScrollState()

    val now = java.time.LocalTime.now()
    val currentMinsNow = now.hour * 60 + now.minute

    // Combine all intervals on this day for conflict calculation
    val allIntervals = remember(dayClasses, dayPlannerItems) {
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

    // Active drag/resize state
    var activeItem by remember { mutableStateOf<PlannerItemUi?>(null) }
    var isResizing by remember { mutableStateOf(false) }
    var previewStartMins by remember { mutableIntStateOf(0) }
    var previewEndMins by remember { mutableIntStateOf(0) }
    var previewConflictCount by remember { mutableIntStateOf(0) }

    val latestClasses by rememberUpdatedState(dayClasses)
    val latestPlannerItems by rememberUpdatedState(dayPlannerItems)

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Subtle hint / live drag status banner
            if (activeItem != null) {
                val item = activeItem!!
                val hasConflict = previewConflictCount > 0
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasConflict) Color(0xFFFEF2F2) else Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, if (hasConflict) Color(0xFFEF4444) else AccentBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (hasConflict) Icons.Filled.Warning else Icons.Filled.DragIndicator,
                                contentDescription = null,
                                tint = if (hasConflict) Color(0xFFDC2626) else AccentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${if (isResizing) "Durasi" else "Geser"} ${item.title} -> ${ScheduleMathUtils.formatTimeHHmm(previewStartMins)} - ${ScheduleMathUtils.formatTimeHHmm(previewEndMins)}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (hasConflict) Color(0xFFDC2626) else Color(0xFF059669)
                        ) {
                            Text(
                                text = if (hasConflict) "Bentrok ($previewConflictCount)" else "Bebas Bentrok",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tahan & seret blok sesi belajar untuk pindah jam (snap 15m), tarik garis bawah untuk ubah durasi",
                        fontSize = 10.5.sp,
                        color = LernspaceTextSecondary
                    )
                }
            }

            // Scrollable hourly grid
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = LernspaceSurfaceCard,
                border = BorderStroke(1.dp, LernspaceBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(verticalScrollState)
                ) {
                    // Time gutter
                    Column(
                        modifier = Modifier
                            .width(timeColWidth)
                            .height(totalGridHeight)
                            .background(LernspaceSurfaceLow)
                            .border(BorderStroke(0.5.dp, LernspaceBorder))
                    ) {
                        (startHour until endHour).forEach { hr ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(hourHeight)
                                    .border(BorderStroke(0.5.dp, LernspaceBorder.copy(alpha = 0.35f)))
                                    .padding(top = 4.dp, end = 6.dp),
                                contentAlignment = Alignment.TopEnd
                            ) {
                                Text(
                                    text = String.format(java.util.Locale.US, "%02d:00", hr),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceTextSecondary
                                )
                            }
                        }
                    }

                    // Main schedule track
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .height(totalGridHeight)
                    ) {
                        val trackWidth = maxWidth

                        // Hour horizontal rules
                        Column(modifier = Modifier.fillMaxSize()) {
                            (startHour until endHour).forEach { _ ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(hourHeight)
                                        .border(BorderStroke(0.5.dp, LernspaceBorder.copy(alpha = 0.25f)))
                                )
                            }
                        }

                        // Fixed Weekly Class Blocks (anchored)
                        dayClasses.forEach { wClass ->
                            val sMins = ScheduleMathUtils.parseTimeHHmm(wClass.startTime)
                            val eMins = ScheduleMathUtils.parseTimeHHmm(wClass.endTime)
                            val blockTop = (sMins - startHour * 60).coerceAtLeast(0).dp
                            val blockHeight = (eMins - sMins).coerceAtLeast(32).dp
                            val subColor = subjects.find { it.id == wClass.subjectId }?.color ?: AccentBlue
                            val conflicts = ScheduleMathUtils.findConflictingIds(
                                targetId = "class_${wClass.id}",
                                targetStart = sMins,
                                targetEnd = eMins,
                                others = allIntervals
                            )
                            val hasConflict = conflicts.isNotEmpty()

                            Surface(
                                modifier = Modifier
                                    .offset(x = 6.dp, y = blockTop)
                                    .width(trackWidth - 12.dp)
                                    .height(blockHeight)
                                    .padding(vertical = 1.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = subColor.copy(alpha = 0.10f),
                                border = BorderStroke(
                                    width = if (hasConflict) 1.5.dp else 1.dp,
                                    color = if (hasConflict) Color(0xFFDC2626) else subColor.copy(alpha = 0.45f)
                                )
                            ) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .fillMaxHeight()
                                            .background(if (hasConflict) Color(0xFFDC2626) else subColor)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(Icons.Filled.Lock, null, tint = subColor, modifier = Modifier.size(10.dp))
                                                Text(
                                                    text = "${wClass.subjectName} (${wClass.type})",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LernspaceDark,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "${wClass.startTime} - ${wClass.endTime}${wClass.room?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""}",
                                                fontSize = 9.5.sp,
                                                color = LernspaceTextSecondary,
                                                maxLines = 1
                                            )
                                        }
                                        if (hasConflict) {
                                            Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFDC2626)) {
                                                Text(
                                                    text = "BENTROK",
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Draggable & Resizable PlannerItemUi Blocks
                        dayPlannerItems.forEach { item ->
                            val latestItem by rememberUpdatedState(item)
                            val origStart = ScheduleMathUtils.parseTimeHHmm(item.startTime)
                            val origEnd = ScheduleMathUtils.parseTimeHHmm(item.endTime)
                            val isBeingDragged = activeItem?.id == item.id

                            val displayStart = if (isBeingDragged) previewStartMins else origStart
                            val displayEnd = if (isBeingDragged) previewEndMins else origEnd
                            val blockTop = (displayStart - startHour * 60).coerceAtLeast(0).dp
                            val blockHeight = (displayEnd - displayStart).coerceAtLeast(44).dp

                            val subColor = subjects.find { it.id == item.subjectId }?.color ?: AccentTeal
                            val isHybrid = item.type == ScheduleType.HYBRID_SUGGESTION
                            val conflicts = ScheduleMathUtils.findConflictingIds(
                                targetId = "planner_${item.id}",
                                targetStart = displayStart,
                                targetEnd = displayEnd,
                                others = allIntervals
                            )
                            val hasConflict = conflicts.isNotEmpty()

                            Surface(
                                modifier = Modifier
                                    .offset(x = 6.dp, y = blockTop)
                                    .width(trackWidth - 12.dp)
                                    .height(blockHeight)
                                    .zIndex(if (isBeingDragged) 20f else 5f)
                                    .padding(vertical = 1.dp)
                                    .pointerInput(item.id, item.startTime, item.endTime) {
                                        var dragAccumY = 0f
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                dragAccumY = 0f
                                                val current = latestItem
                                                val s = ScheduleMathUtils.parseTimeHHmm(current.startTime)
                                                val e = ScheduleMathUtils.parseTimeHHmm(current.endTime)
                                                activeItem = current
                                                isResizing = false
                                                previewStartMins = s
                                                previewEndMins = e
                                                val others = latestClasses.map {
                                                    ScheduleMathUtils.TimeBlockInterval(
                                                        "class_${it.id}",
                                                        ScheduleMathUtils.parseTimeHHmm(it.startTime),
                                                        ScheduleMathUtils.parseTimeHHmm(it.endTime)
                                                    )
                                                } + latestPlannerItems.map {
                                                    ScheduleMathUtils.TimeBlockInterval(
                                                        "planner_${it.id}",
                                                        ScheduleMathUtils.parseTimeHHmm(it.startTime),
                                                        ScheduleMathUtils.parseTimeHHmm(it.endTime)
                                                    )
                                                }
                                                previewConflictCount = ScheduleMathUtils.findConflictingIds(
                                                    "planner_${current.id}", s, e, others
                                                ).size
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragAccumY += dragAmount.y
                                                val current = latestItem
                                                val s = ScheduleMathUtils.parseTimeHHmm(current.startTime)
                                                val e = ScheduleMathUtils.parseTimeHHmm(current.endTime)
                                                val deltaMins = (dragAccumY / density.density).roundToInt()
                                                val (newS, newE) = ScheduleMathUtils.rescheduleTimeRange(
                                                    originalStartMins = s,
                                                    originalEndMins = e,
                                                    deltaMinutes = deltaMins,
                                                    stepMinutes = 15,
                                                    minStartMins = startHour * 60,
                                                    maxEndMins = endHour * 60
                                                )
                                                previewStartMins = newS
                                                previewEndMins = newE
                                                val others = latestClasses.map {
                                                    ScheduleMathUtils.TimeBlockInterval(
                                                        "class_${it.id}",
                                                        ScheduleMathUtils.parseTimeHHmm(it.startTime),
                                                        ScheduleMathUtils.parseTimeHHmm(it.endTime)
                                                    )
                                                } + latestPlannerItems.map {
                                                    ScheduleMathUtils.TimeBlockInterval(
                                                        "planner_${it.id}",
                                                        ScheduleMathUtils.parseTimeHHmm(it.startTime),
                                                        ScheduleMathUtils.parseTimeHHmm(it.endTime)
                                                    )
                                                }
                                                previewConflictCount = ScheduleMathUtils.findConflictingIds(
                                                    "planner_${current.id}", newS, newE, others
                                                ).size
                                            },
                                            onDragEnd = {
                                                val current = latestItem
                                                val s = ScheduleMathUtils.parseTimeHHmm(current.startTime)
                                                val e = ScheduleMathUtils.parseTimeHHmm(current.endTime)
                                                if (previewStartMins != s || previewEndMins != e) {
                                                    onRescheduleItem(
                                                        current,
                                                        ScheduleMathUtils.formatTimeHHmm(previewStartMins),
                                                        ScheduleMathUtils.formatTimeHHmm(previewEndMins)
                                                    )
                                                }
                                                activeItem = null
                                            },
                                            onDragCancel = {
                                                activeItem = null
                                            }
                                        )
                                    },
                                shape = RoundedCornerShape(8.dp),
                                color = when {
                                    isBeingDragged && hasConflict -> Color(0xFFFEE2E2)
                                    isBeingDragged -> Color(0xFFDBEAFE)
                                    item.isCompleted -> LernspaceSurfaceLow
                                    isHybrid -> Color(0xFFFEF3C7).copy(alpha = 0.7f)
                                    else -> LernspaceSurfaceCard
                                },
                                border = BorderStroke(
                                    width = if (isBeingDragged || hasConflict) 2.dp else 1.2.dp,
                                    color = when {
                                        hasConflict -> Color(0xFFDC2626)
                                        isBeingDragged -> AccentBlue
                                        isHybrid -> Color(0xFFD97706)
                                        else -> subColor
                                    }
                                ),
                                shadowElevation = if (isBeingDragged) 6.dp else 1.dp
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        Box(
                                            modifier = Modifier
                                                .width(5.dp)
                                                .fillMaxHeight()
                                                .background(if (hasConflict) Color(0xFFDC2626) else if (isHybrid) Color(0xFFD97706) else subColor)
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Filled.DragIndicator, null, tint = LernspaceTextSecondary, modifier = Modifier.size(12.dp))
                                                    Text(
                                                        text = item.title,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (item.isCompleted) LernspaceTextSecondary else LernspaceDark,
                                                        textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (hasConflict) {
                                                        Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFDC2626)) {
                                                            Text(
                                                                text = "BENTROK",
                                                                fontSize = 8.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White,
                                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                            )
                                                        }
                                                    }
                                                    if (isHybrid) {
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = LernspaceDark,
                                                            modifier = Modifier.clickable { onAcceptSuggestion(item.id) }
                                                        ) {
                                                            Text(
                                                                text = "Accept",
                                                                fontSize = 8.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    } else {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(28.dp)
                                                                .clip(CircleShape)
                                                                .clickable { onTogglePlannerComplete(item) },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = if (item.isCompleted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                                                contentDescription = "Complete",
                                                                tint = if (item.isCompleted) AccentTeal else LernspaceTextSecondary,
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                        }
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .size(26.dp)
                                                            .clip(CircleShape)
                                                            .clickable { onDeleteItem(item) },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Close,
                                                            contentDescription = "Delete",
                                                            tint = LernspaceTextSecondary,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "${ScheduleMathUtils.formatTimeHHmm(displayStart)} - ${ScheduleMathUtils.formatTimeHHmm(displayEnd)}${item.subjectName?.let { " • $it" } ?: ""}",
                                                fontSize = 9.5.sp,
                                                color = if (hasConflict) Color(0xFFDC2626) else LernspaceTextSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    // Bottom resize handle (15-min snap)
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .pointerInput("resize_${item.id}", item.startTime, item.endTime) {
                                                var resizeAccumY = 0f
                                                detectVerticalDragGestures(
                                                    onDragStart = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        resizeAccumY = 0f
                                                        val current = latestItem
                                                        val s = ScheduleMathUtils.parseTimeHHmm(current.startTime)
                                                        val e = ScheduleMathUtils.parseTimeHHmm(current.endTime)
                                                        activeItem = current
                                                        isResizing = true
                                                        previewStartMins = s
                                                        previewEndMins = e
                                                    },
                                                    onVerticalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        resizeAccumY += dragAmount
                                                        val current = latestItem
                                                        val s = ScheduleMathUtils.parseTimeHHmm(current.startTime)
                                                        val e = ScheduleMathUtils.parseTimeHHmm(current.endTime)
                                                        val deltaMins = (resizeAccumY / density.density).roundToInt()
                                                        val newEnd = ScheduleMathUtils.resizeEndTime(
                                                            startMins = s,
                                                            originalEndMins = e,
                                                            deltaMinutes = deltaMins,
                                                            stepMinutes = 15,
                                                            minDurationMins = 15,
                                                            maxEndMins = endHour * 60
                                                        )
                                                        previewStartMins = s
                                                        previewEndMins = newEnd
                                                        val others = latestClasses.map {
                                                            ScheduleMathUtils.TimeBlockInterval(
                                                                "class_${it.id}",
                                                                ScheduleMathUtils.parseTimeHHmm(it.startTime),
                                                                ScheduleMathUtils.parseTimeHHmm(it.endTime)
                                                            )
                                                        } + latestPlannerItems.map {
                                                            ScheduleMathUtils.TimeBlockInterval(
                                                                "planner_${it.id}",
                                                                ScheduleMathUtils.parseTimeHHmm(it.startTime),
                                                                ScheduleMathUtils.parseTimeHHmm(it.endTime)
                                                            )
                                                        }
                                                        previewConflictCount = ScheduleMathUtils.findConflictingIds(
                                                            "planner_${current.id}", s, newEnd, others
                                                        ).size
                                                    },
                                                    onDragEnd = {
                                                        val current = latestItem
                                                        val e = ScheduleMathUtils.parseTimeHHmm(current.endTime)
                                                        if (previewEndMins != e) {
                                                            onRescheduleItem(
                                                                current,
                                                                current.startTime,
                                                                ScheduleMathUtils.formatTimeHHmm(previewEndMins)
                                                            )
                                                        }
                                                        activeItem = null
                                                        isResizing = false
                                                    },
                                                    onDragCancel = {
                                                        activeItem = null
                                                        isResizing = false
                                                    }
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(28.dp)
                                                .height(2.5.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(LernspaceTextSecondary.copy(alpha = 0.45f))
                                        )
                                    }
                                }
                            }
                        }

                        // Current time indicator line
                        if (isToday && now.hour in startHour until endHour) {
                            val topMins = currentMinsNow - (startHour * 60)
                            if (topMins in 0..(totalHours * 60)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset(y = (topMins - 3).dp)
                                        .zIndex(30f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(AccentRed)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.dp)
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
