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
                            com.lernspace.app.ui.components.LernspaceSwitch(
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
internal fun SetWeeklyClassDialog(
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


