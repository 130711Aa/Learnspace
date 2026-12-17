package com.lernspace.app.ui.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import com.lernspace.app.core.notifications.ReminderManager
import com.lernspace.app.core.notifications.ReminderScheduler
import com.lernspace.app.data.local.LernspaceDatabase
import kotlinx.coroutines.Dispatchers
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.lernspace.app.core.sync.GoogleDriveSyncManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lernspace.app.BuildConfig
import com.lernspace.app.R
import com.lernspace.app.core.updater.AppReleaseInfo
import com.lernspace.app.core.updater.UpdateManager
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.local.AppThemeMode
import com.lernspace.app.data.local.BackupPreviewInfo
import com.lernspace.app.data.local.BackupRestoreManager
import com.lernspace.app.data.local.Handedness
import com.lernspace.app.data.local.RestorePointInfo
import com.lernspace.app.data.local.RestorePointType
import com.lernspace.app.data.local.ShapeSnapSensitivity
import com.lernspace.app.data.local.TouchInputMode
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.model.PaperStyle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


// ─────────────────────────────────────────────────────────────────────────────
// SECTION: CADANGAN & PEMULIHAN (.lernspace ZIP)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
internal fun BackupRestoreSection() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isProcessing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }
    var showRestoreSuccessDialog by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestorePreview by remember { mutableStateOf<BackupPreviewInfo?>(null) }
    var restorePoints by remember { mutableStateOf<List<RestorePointInfo>>(emptyList()) }

    val dateTimeFormatter = remember {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    }

    LaunchedEffect(Unit) {
        restorePoints = BackupRestoreManager.listRestorePoints(context)
    }

    // Backup Launcher (Save to file)
    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        uri?.let { targetUri ->
            isProcessing = true
            statusMessage = "Membuat arsip cadangan .lernspace..."
            isError = false
            coroutineScope.launch {
                val res = BackupRestoreManager.createBackup(context, targetUri)
                isProcessing = false
                isError = !res.success
                statusMessage = res.message
            }
        }
    }

    // Restore Launcher (Pick file)
    val openRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { pickedUri ->
            pendingRestoreUri = pickedUri
            pendingRestorePreview = null
            showRestoreConfirmDialog = true
            coroutineScope.launch {
                pendingRestorePreview = BackupRestoreManager.inspectBackup(context, pickedUri)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Cadangan & Pemulihan Data",
                style = MaterialTheme.typography.titleLarge,
                color = LernspaceDark,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Sinkronkan catatan secara incremental ke Google Drive pribadi atau simpan cadangan lokal .lernspace (ZIP).",
                style = MaterialTheme.typography.bodyMedium,
                color = LernspaceTextSecondary
            )
        }

        // Google Drive Incremental Cloud Sync Card
        GoogleDriveIncrementalSyncCard(dateTimeFormatter = dateTimeFormatter)

        // Status Card
        if (statusMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isError) AccentRed.copy(alpha = 0.1f) else AccentTeal.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, if (isError) AccentRed else AccentTeal),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = if (isError) AccentRed else AccentTeal,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = statusMessage!!,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isError) AccentRed else AccentTeal
                    )
                }
            }
        }

        // Card 1: Ekspor Cadangan
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AccentBlue.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.CloudUpload, null, tint = AccentBlue, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text("Buat Cadangan Lengkap (.lernspace)", fontWeight = FontWeight.Bold, color = LernspaceDark, fontSize = 15.sp)
                        Text("Mengompres database SQLite, semua stroke tulisan tangan, gambar, dan lampiran PDF.", fontSize = 12.sp, color = LernspaceTextSecondary)
                    }
                }

                Button(
                    enabled = !isProcessing,
                    onClick = {
                        createBackupLauncher.launch(BackupRestoreManager.generateDefaultBackupFileName())
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LernspaceDark,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    if (isProcessing && statusMessage?.contains("Membuat") == true) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(painterResource(R.drawable.ic_fn_export), null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Pilih Lokasi & Simpan Cadangan", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        // Card 2: Pulihkan Cadangan
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AccentTeal.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.SettingsBackupRestore, null, tint = AccentTeal, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text("Pulihkan dari File Cadangan", fontWeight = FontWeight.Bold, color = LernspaceDark, fontSize = 15.sp)
                        Text("Pilih file arsip .lernspace atau .zip untuk memulihkan seluruh data belajar.", fontSize = 12.sp, color = LernspaceTextSecondary)
                    }
                }

                OutlinedButton(
                    enabled = !isProcessing,
                    onClick = {
                        openRestoreLauncher.launch(arrayOf("*/*", "application/zip", "application/octet-stream"))
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, LernspaceDark),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    if (isProcessing && statusMessage?.contains("Memulihkan") == true) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = LernspaceDark)
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Filled.FileUpload, null, tint = LernspaceDark, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Pilih File Cadangan untuk Dipulihkan", fontWeight = FontWeight.SemiBold, color = LernspaceDark, fontSize = 13.sp)
                }
            }
        }

        // Card 3: Restore Point Otomatis & Snapshot Keamanan
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(AccentAmber.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.History, null, tint = AccentAmber, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Text("Restore Point Otomatis", fontWeight = FontWeight.Bold, color = LernspaceDark, fontSize = 15.sp)
                            Text(
                                "Snapshot otomatis dibuat berkala dan tepat sebelum setiap proses pemulihan.",
                                fontSize = 12.sp,
                                color = LernspaceTextSecondary
                            )
                        }
                    }

                    OutlinedButton(
                        enabled = !isProcessing,
                        onClick = {
                            isProcessing = true
                            statusMessage = "Membuat snapshot restore point..."
                            isError = false
                            coroutineScope.launch {
                                val created = BackupRestoreManager.createInternalRestorePoint(context, RestorePointType.AUTO)
                                restorePoints = BackupRestoreManager.listRestorePoints(context)
                                isProcessing = false
                                isError = created == null
                                statusMessage = if (created != null) {
                                    "Restore point tersimpan (${created.noteCount} catatan)."
                                } else {
                                    "Gagal membuat restore point."
                                }
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Buat Snapshot", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (restorePoints.isEmpty()) {
                    Text(
                        text = "Belum ada restore point tersimpan. Snapshot akan otomatis dibuat saat aplikasi dijeda atau sebelum restore.",
                        fontSize = 12.sp,
                        color = LernspaceTextSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        restorePoints.forEach { rp ->
                            val isPreRestore = rp.type == RestorePointType.PRE_RESTORE
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = LernspaceSurfaceCard,
                                border = BorderStroke(1.dp, LernspaceBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (isPreRestore) AccentAmber.copy(alpha = 0.16f) else AccentBlue.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = if (isPreRestore) "Sebelum Restore" else "Otomatis",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isPreRestore) AccentAmber else AccentBlue,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = dateTimeFormatter.format(Date(rp.createdAt)),
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LernspaceDark
                                            )
                                        }
                                        Text(
                                            text = "${rp.noteCount} catatan • ${(rp.sizeBytes / 1024).coerceAtLeast(1)} KB",
                                            fontSize = 11.5.sp,
                                            color = LernspaceTextSecondary
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TextButton(
                                            enabled = !isProcessing,
                                            onClick = {
                                                val rpUri = Uri.fromFile(rp.file)
                                                pendingRestoreUri = rpUri
                                                pendingRestorePreview = null
                                                showRestoreConfirmDialog = true
                                                coroutineScope.launch {
                                                    pendingRestorePreview = BackupRestoreManager.inspectBackup(context, rpUri)
                                                }
                                            }
                                        ) {
                                            Text("Pulihkan", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AccentBlue)
                                        }
                                        IconButton(
                                            enabled = !isProcessing,
                                            onClick = {
                                                coroutineScope.launch {
                                                    BackupRestoreManager.deleteRestorePoint(rp.file)
                                                    restorePoints = BackupRestoreManager.listRestorePoints(context)
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "Hapus Restore Point",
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
    }

    // Confirmation Dialog before restore (with metadata comparison & safety snapshot info)
    if (showRestoreConfirmDialog && pendingRestoreUri != null) {
        val preview = pendingRestorePreview
        val isBackupOlder = preview != null &&
            preview.valid &&
            preview.createdAt > 0L &&
            preview.currentLatestNoteModified > preview.createdAt

        AlertDialog(
            onDismissRequest = {
                showRestoreConfirmDialog = false
                pendingRestoreUri = null
                pendingRestorePreview = null
            },
            title = {
                Text("Konfirmasi Pemulihan Data", fontWeight = FontWeight.Bold, color = LernspaceDark)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Memulihkan cadangan akan mengganti data dan catatan saat ini dengan isi file cadangan tersebut.",
                        fontSize = 13.sp,
                        color = LernspaceTextPrimary
                    )

                    if (preview != null && preview.valid) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "File Backup: ${preview.noteCount} catatan (${if (preview.createdAt > 0L) dateTimeFormatter.format(Date(preview.createdAt)) else "-"})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceDark
                                )
                                Text(
                                    text = "Data Saat Ini: ${preview.currentNoteCount} catatan (${if (preview.currentLatestNoteModified > 0L) "diubah ${dateTimeFormatter.format(Date(preview.currentLatestNoteModified))}" else "belum ada catatan"})",
                                    fontSize = 12.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                        }
                    }

                    if (isBackupOlder) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AccentRed.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Warning, null, tint = AccentRed, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Perhatian: file backup ini lebih lama daripada perubahan terakhirmu!",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AccentRed
                                )
                            }
                        }
                    }

                    Text(
                        text = "Snapshot keamanan kondisi saat ini akan dibuat otomatis sebelum memulihkan.",
                        fontSize = 11.5.sp,
                        color = AccentTeal,
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uriToRestore = pendingRestoreUri
                        showRestoreConfirmDialog = false
                        pendingRestoreUri = null
                        pendingRestorePreview = null
                        if (uriToRestore != null) {
                            isProcessing = true
                            statusMessage = "Membuat snapshot keamanan & memulihkan data..."
                            isError = false
                            coroutineScope.launch {
                                val res = BackupRestoreManager.restoreBackup(context, uriToRestore)
                                restorePoints = BackupRestoreManager.listRestorePoints(context)
                                isProcessing = false
                                isError = !res.success
                                statusMessage = res.message
                                if (res.success) {
                                    showRestoreSuccessDialog = true
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentRed)
                ) {
                    Text("Ya, Pulihkan Data", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestoreConfirmDialog = false
                    pendingRestoreUri = null
                    pendingRestorePreview = null
                }) {
                    Text("Batal", color = LernspaceDark)
                }
            }
        )
    }

    // Success Dialog after restoring data
    if (showRestoreSuccessDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreSuccessDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.CheckCircle, null, tint = AccentTeal, modifier = Modifier.size(22.dp))
                    Text("Data Berhasil Dipulihkan", fontWeight = FontWeight.Bold, color = LernspaceDark)
                }
            },
            text = {
                Text(
                    text = "${statusMessage ?: "Seluruh data catatan dan pengaturan telah selesai dipulihkan."}\n\nTekan 'Muat Ulang Tampilan' untuk menyegarkan tampilan sekarang.",
                    fontSize = 13.sp,
                    color = LernspaceTextPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreSuccessDialog = false
                        findActivity(context)?.recreate()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                ) {
                    Text("Muat Ulang Tampilan", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreSuccessDialog = false }) {
                    Text("Tutup", color = LernspaceTextSecondary)
                }
            }
        )
    }
}

private fun findActivity(context: Context): Activity? {
    var ctx = context
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
internal fun PlannerAndRemindersSection() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scheduler = remember { ReminderScheduler(context) }
    val hasNotifPerm = scheduler.hasNotificationPermission()
    val canExactAlarm = scheduler.canScheduleExactAlarms()

    val remindersEnabled = AppSettingsManager.remindersEnabled
    val leadMins = AppSettingsManager.defaultReminderLeadMinutes
    val quietEnabled = AppSettingsManager.quietHoursEnabled
    val quietStart = AppSettingsManager.quietHoursStartHour
    val quietEnd = AppSettingsManager.quietHoursEndHour
    val availStart = AppSettingsManager.availabilityStartHour
    val availEnd = AppSettingsManager.availabilityEndHour
    val availDays = AppSettingsManager.availabilityDays
    val bufferMins = AppSettingsManager.schedulerBufferMinutes
    val weekStartsOnMonday = AppSettingsManager.weekStartsOnMonday

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            text = "Planner, Pengingat & Penjadwalan",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = LernspaceDark
        )

        // 1. System Permissions Status (Notifications & Exact Alarms)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Status Izin Sistem Pengingat",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = LernspaceDark
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Izin Notifikasi Android", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                        Text(
                            text = if (hasNotifPerm) "Diizinkan — notifikasi pengingat dapat tampil" else "Ditolak — aktifkan agar alarm deadline bisa tampil",
                            fontSize = 11.5.sp,
                            color = if (hasNotifPerm) Color(0xFF059669) else Color(0xFFDC2626)
                        )
                    }
                    if (!hasNotifPerm) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Buka Izin", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ketepatan Waktu Alarm (Exact Alarm)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                        Text(
                            text = if (canExactAlarm) {
                                "Aktif — pengingat dikirim tepat waktu"
                            } else {
                                "Terbatas — sistem menggunakan jadwal fleksibel (fallback hemat daya Android) saat izin alarm presisi belum diberikan"
                            },
                            fontSize = 11.5.sp,
                            color = if (canExactAlarm) Color(0xFF059669) else Color(0xFFD97706)
                        )
                    }
                    if (!canExactAlarm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Izinkan", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. Automatic Reminders & Lead Time
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pengingat Deadline, Kelas & Sesi Belajar", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        Text(
                            text = "Otomatis pasang notifikasi untuk tugas, jadwal kelas mingguan, & sesi belajar",
                            fontSize = 12.sp,
                            color = LernspaceTextSecondary
                        )
                    }
                    com.lernspace.app.ui.components.LernspaceSwitch(
                        checked = remindersEnabled,
                        onCheckedChange = { enabled ->
                            AppSettingsManager.updateRemindersEnabled(enabled)
                            coroutineScope.launch(Dispatchers.IO) {
                                val db = LernspaceDatabase.getInstance(context)
                                ReminderManager.reconcileAllActiveReminders(context, db)
                                ReminderManager.syncAllWeeklyClasses(
                                    context,
                                    db,
                                    com.lernspace.app.data.repository.AcademicWorkspaceState.weeklyClasses.toList()
                                )
                            }
                        }
                    )
                }

                Text("Waktu Pengingat Default Sebelum Tenggat / Kelas", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        15 to "15 Menit",
                        30 to "30 Menit",
                        60 to "1 Jam",
                        180 to "3 Jam",
                        1440 to "1 Hari"
                    ).forEach { (mins, label) ->
                        FilterChip(
                            selected = leadMins == mins,
                            onClick = {
                                AppSettingsManager.updateDefaultReminderLeadMinutes(mins)
                                coroutineScope.launch(Dispatchers.IO) {
                                    ReminderManager.syncAllWeeklyClasses(
                                        context,
                                        LernspaceDatabase.getInstance(context),
                                        com.lernspace.app.data.repository.AcademicWorkspaceState.weeklyClasses.toList()
                                    )
                                }
                            },
                            label = { Text(label, fontSize = 11.5.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        val triggerAt = System.currentTimeMillis() + 5_000L
                        val isExact = scheduler.scheduleExact(
                            reminderId = "test_notif_${triggerAt}",
                            triggerAtMillis = triggerAt,
                            title = "Test Notifikasi Learnspace berhasil muncul!"
                        )
                        val modeLabel = if (isExact) "Exact Alarm" else "Inexact Fallback"
                        android.widget.Toast.makeText(
                            context,
                            "Test notifikasi dijadwalkan dalam 5 detik ($modeLabel)",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, LernspaceBorder)
                ) {
                    Icon(Icons.Filled.NotificationsActive, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Kirim Test Notifikasi (5 detik)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
                }

                HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Jam Tenang (Quiet Hours)", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        Text(
                            text = "Tunda notifikasi yang masuk di jam istirahat hingga jam selesai",
                            fontSize = 11.5.sp,
                            color = LernspaceTextSecondary
                        )
                    }
                    com.lernspace.app.ui.components.LernspaceSwitch(
                        checked = quietEnabled,
                        onCheckedChange = { AppSettingsManager.updateQuietHours(it, quietStart, quietEnd) }
                    )
                }

                if (quietEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Mulai:", fontSize = 12.sp, color = LernspaceTextSecondary)
                            OutlinedButton(
                                onClick = { AppSettingsManager.updateQuietHours(true, (quietStart + 1) % 24, quietEnd) },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(String.format(Locale.US, "%02d:00", quietStart), fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Selesai:", fontSize = 12.sp, color = LernspaceTextSecondary)
                            OutlinedButton(
                                onClick = { AppSettingsManager.updateQuietHours(true, quietStart, (quietEnd + 1) % 24) },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(String.format(Locale.US, "%02d:00", quietEnd), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 3. Availability Window for Hybrid Study Scheduler (SCHED-03)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Jam Luang Auto-Study (Hybrid Scheduler)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                Text(
                    text = "Batasi jam dan hari di mana penjadwal belajar otomatis boleh menyarankan slot kosong.",
                    fontSize = 12.sp,
                    color = LernspaceTextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Jam Mulai:", fontSize = 12.sp, color = LernspaceTextSecondary)
                        OutlinedButton(
                            onClick = {
                                val next = if (availStart >= availEnd - 1) 6 else availStart + 1
                                AppSettingsManager.updateAvailabilityWindow(next, availEnd, availDays)
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(String.format(Locale.US, "%02d:00", availStart), fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Jam Selesai:", fontSize = 12.sp, color = LernspaceTextSecondary)
                        OutlinedButton(
                            onClick = {
                                val next = if (availEnd >= 23) (availStart + 2).coerceAtMost(23) else availEnd + 1
                                AppSettingsManager.updateAvailabilityWindow(availStart, next, availDays)
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(String.format(Locale.US, "%02d:00", availEnd), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Text("Hari Tersedia", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        1 to "Sen",
                        2 to "Sel",
                        3 to "Rab",
                        4 to "Kam",
                        5 to "Jum",
                        6 to "Sab",
                        7 to "Min"
                    ).forEach { (dow, lbl) ->
                        val active = availDays.contains(dow)
                        FilterChip(
                            selected = active,
                            onClick = {
                                val nextDays = if (active && availDays.size > 1) availDays - dow else availDays + dow
                                AppSettingsManager.updateAvailabilityWindow(availStart, availEnd, nextDays)
                            },
                            label = { Text(lbl, fontSize = 11.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }

                Text("Jeda (Buffer) Antar Sesi", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 10, 15, 30).forEach { mins ->
                        FilterChip(
                            selected = bufferMins == mins,
                            onClick = { AppSettingsManager.updateSchedulerBufferMinutes(mins) },
                            label = { Text("${mins}m", fontSize = 11.5.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }
            }
        }

        // 4. Calendar Start of Week
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Kalender Dimulai Hari Senin", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    Text(
                        text = if (weekStartsOnMonday) "Kolom kalender bulanan dimulai Senin – Minggu" else "Kolom kalender bulanan dimulai Minggu – Sabtu",
                        fontSize = 12.sp,
                        color = LernspaceTextSecondary
                    )
                }
                com.lernspace.app.ui.components.LernspaceSwitch(
                    checked = weekStartsOnMonday,
                    onCheckedChange = {
                        AppSettingsManager.updateWeekStartsOnMonday(it)
                        com.lernspace.app.widget.WidgetUpdateHelper.requestRefresh(context)
                    }
                )
            }
        }
    }
}

@Composable
private fun GoogleDriveIncrementalSyncCard(
    dateTimeFormatter: SimpleDateFormat
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        GoogleDriveSyncManager.init(context)
    }

    val isConnected = GoogleDriveSyncManager.isConnected
    val connectedEmail = GoogleDriveSyncManager.connectedEmail
    val isSyncing = GoogleDriveSyncManager.isSyncing
    val progressText = GoogleDriveSyncManager.syncProgressText
    val lastSyncAtMs = GoogleDriveSyncManager.lastSyncAtMs
    val lastSyncSummary = GoogleDriveSyncManager.lastSyncSummary
    val lastSyncError = GoogleDriveSyncManager.lastSyncError
    val syncedNoteCount = GoogleDriveSyncManager.syncedNoteCount
    val autoSyncEnabled = GoogleDriveSyncManager.autoSyncEnabled
    val includePdfInSync = GoogleDriveSyncManager.includePdfInSync

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            coroutineScope.launch {
                val parsed = GoogleDriveSyncManager.parseAuthorizationResultFromIntent(context, activityResult.data)
                parsed.onSuccess { authRes ->
                    val token = authRes.accessToken
                    if (!token.isNullOrBlank()) {
                        GoogleDriveSyncManager.syncNow(context, token)
                    } else {
                        Toast.makeText(context, "Token Google Drive tidak ditemukan.", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure { err ->
                    Toast.makeText(context, "Otorisasi dibatalkan: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun startAuthorizeAndSync() {
        coroutineScope.launch {
            val authReq = GoogleDriveSyncManager.requestAuthorization(context)
            authReq.onSuccess { authRes ->
                if (authRes.hasResolution() && authRes.pendingIntent != null) {
                    val intentSenderReq = IntentSenderRequest.Builder(authRes.pendingIntent!!.intentSender).build()
                    driveAuthLauncher.launch(intentSenderReq)
                } else {
                    val token = authRes.accessToken
                    if (!token.isNullOrBlank()) {
                        GoogleDriveSyncManager.syncNow(context, token)
                    } else {
                        Toast.makeText(context, "Gagal mendapatkan token Google Drive.", Toast.LENGTH_SHORT).show()
                    }
                }
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    "Gagal hubungkan Google Drive: ${err.localizedMessage ?: err.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = LernspaceSurfaceCard,
        border = BorderStroke(1.dp, LernspaceBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.CloudSync,
                                contentDescription = null,
                                tint = LernspaceDark,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Google Drive Sync (Incremental)",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        Text(
                            text = if (isConnected && !connectedEmail.isNullOrBlank()) {
                                connectedEmail
                            } else if (isConnected) {
                                "Terhubung ke Google Drive pribadi"
                            } else {
                                "Hanya unggah catatan yang berubah ke Drive pribadimu"
                            },
                            fontSize = 12.sp,
                            color = LernspaceTextSecondary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isConnected) LernspaceDark else LernspaceSurfaceLow,
                    border = if (isConnected) null else BorderStroke(1.dp, LernspaceBorder)
                ) {
                    Text(
                        text = if (isConnected) "Terhubung" else "Offline",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isConnected) LernspaceSurfaceCard else LernspaceTextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Live Progress Bar
            if (isSyncing) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = LernspaceDark,
                        trackColor = LernspaceBorder
                    )
                    if (!progressText.isNullOrBlank()) {
                        Text(
                            text = progressText,
                            fontSize = 12.sp,
                            color = LernspaceTextSecondary
                        )
                    }
                }
            }

            // Last Sync Summary or Error
            if (!lastSyncError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AccentRed.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, AccentRed.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = lastSyncError,
                        fontSize = 12.sp,
                        color = AccentRed,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            } else if (lastSyncAtMs > 0L) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LernspaceSurfaceLow,
                    border = BorderStroke(1.dp, LernspaceBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Terakhir sinkron: ${dateTimeFormatter.format(Date(lastSyncAtMs))} • $syncedNoteCount catatan di Drive",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LernspaceDark
                        )
                        if (!lastSyncSummary.isNullOrBlank()) {
                            Text(
                                text = lastSyncSummary,
                                fontSize = 11.5.sp,
                                color = LernspaceTextSecondary
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { startAuthorizeAndSync() },
                    enabled = !isSyncing,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LernspaceDark,
                        contentColor = LernspaceSurfaceCard
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isConnected) Icons.Filled.Sync else Icons.Filled.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSyncing) "Menyinkronkan..." else if (isConnected) "Sync Sekarang" else "Hubungkan Google Drive",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (isConnected) {
                    OutlinedButton(
                        onClick = { GoogleDriveSyncManager.disconnect(context) },
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, LernspaceBorder)
                    ) {
                        Text(
                            text = "Putuskan",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LernspaceTextSecondary
                        )
                    }
                }
            }

            HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.7f))

            // Toggles: Auto-Sync & Include PDF
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Sync Otomatis", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                    Text(
                        text = "Sinkronkan catatan yang berubah otomatis di latar belakang",
                        fontSize = 11.5.sp,
                        color = LernspaceTextSecondary
                    )
                }
                com.lernspace.app.ui.components.LernspaceSwitch(
                    checked = autoSyncEnabled,
                    onCheckedChange = { GoogleDriveSyncManager.setAutoSync(context, it) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sertakan File PDF", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                    Text(
                        text = "Matikan agar hemat kuota; coretan & teks tetap tersinkron",
                        fontSize = 11.5.sp,
                        color = LernspaceTextSecondary
                    )
                }
                com.lernspace.app.ui.components.LernspaceSwitch(
                    checked = includePdfInSync,
                    onCheckedChange = { GoogleDriveSyncManager.setIncludePdf(context, it) }
                )
            }
        }
    }
}



