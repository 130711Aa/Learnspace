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
// DIALOG: Hybrid Auto-Suggest Study Slot
// ─────────────────────────────────────────────────────────────────────────────
@Composable
internal fun HybridSuggestDialog(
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
internal fun InputDayAgendaDialog(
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
