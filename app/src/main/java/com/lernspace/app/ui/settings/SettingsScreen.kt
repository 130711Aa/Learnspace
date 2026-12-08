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
import androidx.activity.result.contract.ActivityResultContracts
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

private enum class SettingsCategory(val title: String, val subtitle: String, val icon: ImageVector) {
    STYLUS_ERGONOMICS("Stylus & Ergonomi", "Mode tangan, snap bentuk, scribble erase", Icons.Filled.Draw),
    PLANNER_REMINDERS("Planner & Pengingat", "Notifikasi, jam luang, awal minggu", Icons.Filled.NotificationsActive),
    APPEARANCE("Tampilan & Tema", "Mode gelap, terang, sistem", Icons.Filled.Palette),
    WORKSPACE_DEFAULTS("Format Catatan", "Template kertas bawaan", Icons.AutoMirrored.Filled.MenuBook),
    BACKUP_RESTORE("Cadangan & Pemulihan", "Backup .lernspace ZIP & Restore", Icons.Filled.Backup),
    ABOUT("Tentang & Sistem", "Info versi dan status memori", Icons.Filled.Info)
}

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(SettingsCategory.STYLUS_ERGONOMICS) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── Top Header ────────────────────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pengaturan & Preferensi",
                        style = MaterialTheme.typography.headlineLarge,
                        color = LernspaceDark,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder)
                    ) {
                        Text(
                            text = "Tablet Workspace",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = "Kustomisasi ergonomi menulis, responsivitas stylus, dan preferensi tampilan",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LernspaceTextSecondary
                )
            }
        }

        // ── Landscape 2-Column Responsive Body ────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── Left Column: Category Navigator (~320dp) ──────────────────────
            Surface(
                modifier = Modifier
                    .width(320.dp)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(16.dp),
                color = LernspaceSurfaceCard,
                border = BorderStroke(1.dp, LernspaceBorder),
                shadowElevation = 1.dp
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(SettingsCategory.entries.size) { idx ->
                        val cat = SettingsCategory.entries[idx]
                        val isSelected = cat == selectedCategory
                        val isDark = LocalIsDarkTheme.current
                        val activeBg = if (isDark) Color.White else Color.Black
                        val activeFg = if (isDark) Color.Black else Color.White

                        Surface(
                            onClick = { selectedCategory = cat },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) activeBg else Color.Transparent,
                            border = if (isSelected) null else BorderStroke(1.dp, Color.Transparent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) activeFg.copy(alpha = 0.15f) else LernspaceSurfaceLow),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = cat.icon,
                                        contentDescription = null,
                                        tint = if (isSelected) activeFg else LernspaceDark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cat.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) activeFg else LernspaceDark
                                    )
                                    Text(
                                        text = cat.subtitle,
                                        fontSize = 11.sp,
                                        color = if (isSelected) activeFg.copy(alpha = 0.75f) else LernspaceTextSecondary,
                                        maxLines = 1
                                    )
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.ChevronRight,
                                        contentDescription = null,
                                        tint = activeFg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── Right Column: Detail Content (~Expanded) ──────────────────────
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(16.dp),
                color = LernspaceSurfaceCard,
                border = BorderStroke(1.dp, LernspaceBorder),
                shadowElevation = 1.dp
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    when (selectedCategory) {
                        SettingsCategory.STYLUS_ERGONOMICS -> {
                            item {
                                StylusAndErgonomicsSection()
                            }
                        }
                        SettingsCategory.PLANNER_REMINDERS -> {
                            item {
                                PlannerAndRemindersSection()
                            }
                        }
                        SettingsCategory.APPEARANCE -> {
                            item {
                                AppearanceSection()
                            }
                        }
                        SettingsCategory.WORKSPACE_DEFAULTS -> {
                            item {
                                WorkspaceDefaultsSection()
                            }
                        }
                        SettingsCategory.BACKUP_RESTORE -> {
                            item {
                                BackupRestoreSection()
                            }
                        }
                        SettingsCategory.ABOUT -> {
                            item {
                                AboutAndSystemSection()
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// SECTION 1: STYLUS & ERGONOMI
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun StylusAndErgonomicsSection() {
    val currentHandedness = AppSettingsManager.handedness
    val currentSensitivity = AppSettingsManager.shapeSensitivity
    val currentTouchInput = AppSettingsManager.touchInputMode

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        // Section Header
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Stylus & Ergonomi Menulis",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark
            )
            Text(
                text = "Sesuaikan tata letak antarmuka dan respon sentuhan kanvas agar pergelangan tangan nyaman saat menulis.",
                style = MaterialTheme.typography.bodyMedium,
                color = LernspaceTextSecondary
            )
        }

        // 1. SETTING: MODE TANGAN (HANDEDNESS)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.PanTool, null, tint = AccentBlue, modifier = Modifier.size(20.dp))
                        Text("Orientasi Tangan (Handedness)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    }
                    Surface(shape = RoundedCornerShape(6.dp), color = AccentBlueContainer) {
                        Text(
                            text = if (currentHandedness == Handedness.RIGHT_HANDED) "Kanan" else "Kidal",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = "Mengatur posisi bilah navigasi utama tablet. Mode kidal memindahkan bilah ke sisi kanan agar telapak tangan kiri Anda bebas bersandar di kanvas.",
                    fontSize = 12.sp,
                    color = LernspaceTextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HandednessCard(
                        title = "Tangan Kanan",
                        description = "Navigasi rail di kiri. Ideal untuk pengguna bertangan kanan.",
                        isSelected = currentHandedness == Handedness.RIGHT_HANDED,
                        railOnRight = false,
                        onClick = { AppSettingsManager.updateHandedness(Handedness.RIGHT_HANDED) },
                        modifier = Modifier.weight(1f)
                    )

                    HandednessCard(
                        title = "Kidal (Tangan Kiri)",
                        description = "Navigasi rail di kanan. Bebas bentrok pergelangan tangan kiri.",
                        isSelected = currentHandedness == Handedness.LEFT_HANDED,
                        railOnRight = true,
                        onClick = { AppSettingsManager.updateHandedness(Handedness.LEFT_HANDED) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. SETTING: SENSITIVITAS HOLD-TO-SNAP SHAPE
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoFixHigh, null, tint = AccentTeal, modifier = Modifier.size(20.dp))
                        Text("Sensitivitas Hold-to-Snap Bentuk", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    }
                    Surface(shape = RoundedCornerShape(6.dp), color = AccentTealContainer) {
                        Text(
                            text = currentSensitivity.title,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentTeal,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = "Saat Anda menggambar lingkaran, garis lurus, atau persegi lalu menahan ujung stylus tanpa diangkat, sistem akan merapikan goresan secara otomatis.",
                    fontSize = 12.sp,
                    color = LernspaceTextSecondary
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShapeSnapSensitivity.entries.forEach { option ->
                        val isSelected = option == currentSensitivity
                        Surface(
                            onClick = { AppSettingsManager.updateShapeSensitivity(option) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) LernspaceSurfaceCard else Color.Transparent,
                            border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { AppSettingsManager.updateShapeSensitivity(option) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = LernspaceDark,
                                        unselectedColor = LernspaceTextSecondary
                                    )
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) LernspaceDark else LernspaceDark.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = option.description,
                                        fontSize = 11.sp,
                                        color = LernspaceTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. SETTING: MODE INPUT SENTUHAN KANVAS (STYLUS VS SENTUHAN TANGAN)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.TouchApp, null, tint = LernspaceDark, modifier = Modifier.size(20.dp))
                        Text("Respon Sentuhan Kanvas", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    }
                    Surface(shape = RoundedCornerShape(6.dp), color = LernspaceSurfaceCard, border = BorderStroke(1.dp, LernspaceBorder)) {
                        Text(
                            text = if (currentTouchInput == TouchInputMode.STYLUS_ONLY) "Stylus Only" else "Sentuhan Tangan Aktif",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = "Pilih apakah jari tangan dapat digunakan untuk mencoret catatan atau hanya difungsikan khusus navigasi.",
                    fontSize = 12.sp,
                    color = LernspaceTextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TouchInputCard(
                        title = "Hanya Stylus (Rekomendasi)",
                        subtitle = "Goresan hanya direspon pena stylus. 1 & 2 jari untuk menggeser & zoom (Palm Rejection aktif 100%).",
                        icon = Icons.Filled.Edit,
                        isSelected = currentTouchInput == TouchInputMode.STYLUS_ONLY,
                        onClick = { AppSettingsManager.updateTouchInputMode(TouchInputMode.STYLUS_ONLY) },
                        modifier = Modifier.weight(1f)
                    )

                    TouchInputCard(
                        title = "Sentuhan Tangan & Stylus",
                        subtitle = "1 sentuhan jari atau stylus untuk coret-coret catatan. 2 jari untuk menggeser (pan) dan zoom.",
                        icon = Icons.Filled.TouchApp,
                        isSelected = currentTouchInput == TouchInputMode.FINGER_AND_STYLUS,
                        onClick = { AppSettingsManager.updateTouchInputMode(TouchInputMode.FINGER_AND_STYLUS) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. SETTING: SCRIBBLE TO ERASE (CORET UNTUK MENGHAPUS)
        val currentScribbleEnabled = AppSettingsManager.isScribbleToEraseEnabled
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = LernspaceSurfaceCard,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.AutoFixHigh,
                                    contentDescription = null,
                                    tint = LernspaceDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Coret untuk Menghapus (Scribble to Erase)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark
                            )
                            Text(
                                text = if (currentScribbleEnabled) "Aktif (Otomatis deteksi coretan)" else "Nonaktif",
                                fontSize = 12.sp,
                                color = if (currentScribbleEnabled) Color(0xFF16A34A) else LernspaceTextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Switch(
                        checked = currentScribbleEnabled,
                        onCheckedChange = { AppSettingsManager.updateScribbleToErase(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = LernspaceDark,
                            uncheckedThumbColor = Color.LightGray,
                            uncheckedTrackColor = LernspaceSurfaceCard
                        )
                    )
                }

                Text(
                    text = "Hapus tulisan tangan atau teks secara instan cukup dengan mencoret-coretnya bolak-balik (zigzag / scratch-out) menggunakan pena stylus, tanpa perlu berganti ke tool penghapus.",
                    fontSize = 12.sp,
                    color = LernspaceTextSecondary,
                    lineHeight = 18.sp
                )
            }
        }

    }
}

@Composable
private fun TouchInputCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) LernspaceSurfaceCard else LernspaceSurfaceLow,
        border = BorderStroke(1.5.dp, if (isSelected) LernspaceDark else LernspaceBorder),
        shadowElevation = if (isSelected) 2.dp else 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) LernspaceDark else LernspaceBorder),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) {
                            if (isDark) Color.Black else Color.White
                        } else LernspaceTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) LernspaceDark else LernspaceDark.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = LernspaceTextSecondary,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun HandednessCard(
    title: String,
    description: String,
    isSelected: Boolean,
    railOnRight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) LernspaceSurfaceCard else LernspaceSurfaceLow,
        border = BorderStroke(1.5.dp, if (isSelected) LernspaceDark else LernspaceBorder),
        shadowElevation = if (isSelected) 2.dp else 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Visual Diagram of Tablet
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(LernspaceBorder)
                    .padding(3.dp)
            ) {
                // Tablet Screen Box
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isDark) Color(0xFF0F172A) else Color.White)
                ) {
                    // Navigation Rail Preview
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .fillMaxHeight()
                            .align(if (railOnRight) Alignment.CenterEnd else Alignment.CenterStart)
                            .background(if (isSelected) LernspaceDark else Color(0xFF64748B))
                    )
                    // Canvas writing area indicator
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .align(if (railOnRight) Alignment.CenterStart else Alignment.CenterEnd)
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (isSelected) LernspaceDark else LernspaceDark.copy(alpha = 0.7f))
            Text(text = description, fontSize = 11.sp, color = LernspaceTextSecondary)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// SECTION 2: TAMPILAN & TEMA APLIKASI
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun AppearanceSection() {
    val currentTheme = AppSettingsManager.themeMode

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Tampilan & Tema Aplikasi",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark
            )
            Text(
                text = "Pilih tema warna antarmuka Learnspace sesuai preferensi kenyamanan mata Anda.",
                style = MaterialTheme.typography.bodyMedium,
                color = LernspaceTextSecondary
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Mode Tema Utama", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemeOptionCard(
                        title = "Mengikuti Sistem",
                        subtitle = "Otomatis",
                        icon = Icons.Filled.BrightnessAuto,
                        isSelected = currentTheme == AppThemeMode.SYSTEM,
                        onClick = { AppSettingsManager.updateThemeMode(AppThemeMode.SYSTEM) },
                        modifier = Modifier.weight(1f)
                    )

                    ThemeOptionCard(
                        title = "Mode Terang",
                        subtitle = "Cerah & Bersih",
                        icon = Icons.Filled.LightMode,
                        isSelected = currentTheme == AppThemeMode.LIGHT,
                        onClick = { AppSettingsManager.updateThemeMode(AppThemeMode.LIGHT) },
                        modifier = Modifier.weight(1f)
                    )

                    ThemeOptionCard(
                        title = "Mode Gelap",
                        subtitle = "Redup & Nyaman",
                        icon = Icons.Filled.DarkMode,
                        isSelected = currentTheme == AppThemeMode.DARK,
                        onClick = { AppSettingsManager.updateThemeMode(AppThemeMode.DARK) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) LernspaceSurfaceCard else LernspaceSurfaceLow,
        border = BorderStroke(1.5.dp, if (isSelected) LernspaceDark else LernspaceBorder),
        shadowElevation = if (isSelected) 2.dp else 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) LernspaceDark else LernspaceBorder),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isSelected) {
                        if (isDark) Color.Black else Color.White
                    } else LernspaceTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (isSelected) LernspaceDark else LernspaceDark.copy(alpha = 0.7f))
            Text(text = subtitle, fontSize = 11.sp, color = LernspaceTextSecondary)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// SECTION 3: FORMAT CATATAN BAWAAN
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun WorkspaceDefaultsSection() {
    val currentPaper = AppSettingsManager.defaultPaperStyle

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Format Catatan Bawaan",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark
            )
            Text(
                text = "Pilih gaya pola kertas yang otomatis digunakan saat Anda membuat catatan baru dari Catatan Cepat atau Silabus.",
                style = MaterialTheme.typography.bodyMedium,
                color = LernspaceTextSecondary
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Template Kertas Standar", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)

                PaperStyle.entries.forEach { style ->
                    val isSelected = style == currentPaper
                    Surface(
                        onClick = { AppSettingsManager.updateDefaultPaperStyle(style) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) LernspaceSurfaceCard else Color.Transparent,
                        border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = style.displayName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) LernspaceDark else LernspaceDark.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = when (style) {
                                        PaperStyle.RULED -> "Kertas bergaris horizontal standar untuk menulis teks panjang"
                                        PaperStyle.GRID -> "Kertas kotak-kotak matematika untuk rumus, tabel, dan diagram"
                                        PaperStyle.BLANK -> "Kertas putih polos bebas coret untuk sketsa dan gambar konsep"
                                        PaperStyle.DOTTED -> "Pola titik-titik rapi fleksibel untuk bullet journaling"
                                        PaperStyle.CORNELL -> "Layout Cornell (kolom kata kunci, catatan utama, dan ringkasan)"
                                        PaperStyle.WARM_CREAM -> "Kertas krem hangat bergaris yang nyaman di mata untuk baca lama"
                                    },
                                    fontSize = 11.sp,
                                    color = LernspaceTextSecondary
                                )
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = LernspaceDark,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// SECTION 4: TENTANG & SISTEM (Version Info & GitHub Auto-Updater)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun AboutAndSystemSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateCheckStatus by remember { mutableStateOf<String?>(null) }
    var availableUpdate by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Tentang & Sistem",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark
            )
            Text(
                text = "Informasi build aplikasi, status penyimpanan lokal, dan pemeriksaan pembaruan rilis",
                style = MaterialTheme.typography.bodyMedium,
                color = LernspaceTextSecondary
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Header Row with App Title & Check for Update Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Learnspace Tablet OS", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        Text("Versi ${BuildConfig.VERSION_NAME} (Production Release)", fontSize = 12.sp, color = LernspaceTextSecondary)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (availableUpdate?.hasUpdate == true) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFEFF6FF),
                                border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                modifier = Modifier.clickable { showUpdateDialog = true }
                            ) {
                                Text(
                                    text = "UPDATE: ${availableUpdate?.tagName}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1D4ED8),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = LernspaceSurfaceCard,
                                border = BorderStroke(1.dp, LernspaceBorder)
                            ) {
                                Text(
                                    text = updateCheckStatus ?: "UP TO DATE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (!isCheckingUpdate) {
                                    isCheckingUpdate = true
                                    scope.launch {
                                        val result = UpdateManager.checkForUpdates(BuildConfig.VERSION_NAME)
                                        isCheckingUpdate = false
                                        result.onSuccess { info ->
                                            if (info.hasUpdate) {
                                                availableUpdate = info
                                                showUpdateDialog = true
                                            } else {
                                                updateCheckStatus = "UP TO DATE"
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "Learnspace Anda sudah versi terbaru (${info.tagName})",
                                                    android.widget.Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }.onFailure { err ->
                                            android.widget.Toast.makeText(
                                                context,
                                                "Gagal memeriksa update: ${err.message}",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            },
                            enabled = !isCheckingUpdate,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(modifier = Modifier.size(13.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Memeriksa...", fontSize = 11.sp)
                            } else {
                                Icon(Icons.Filled.Sync, null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cek Pembaruan", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                HorizontalDivider(color = LernspaceBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Saluran Distribusi", fontSize = 12.sp, color = LernspaceTextSecondary)
                    Text("GitHub Releases (Direct APK)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Penyimpanan Database", fontSize = 12.sp, color = LernspaceTextSecondary)
                    Text("SQLite Room (Offline-First)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Mesin Goresan Stylus", fontSize = 12.sp, color = LernspaceTextSecondary)
                    Text("AndroidX Ink Native Hardware Accelerated", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Arsitektur UI", fontSize = 12.sp, color = LernspaceTextSecondary)
                    Text("100% Native Jetpack Compose", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                }
            }
        }
    }

    // ── Dialog: Pembaruan Tersedia ────────────────────────────────────────────
    if (showUpdateDialog && availableUpdate != null) {
        val info = availableUpdate!!
        Dialog(onDismissRequest = { showUpdateDialog = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                shadowElevation = 6.dp,
                modifier = Modifier.width(440.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.AutoStories, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text("Pembaruan Tersedia!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = LernspaceDark)
                                Text("Versi ${info.tagName}", fontSize = 12.sp, color = Color(0xFF2563EB), fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(onClick = { showUpdateDialog = false }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Filled.Close, null)
                        }
                    }

                    Text(
                        text = info.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LernspaceDark
                    )

                    // Changelog scroll box
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Catatan Perubahan:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                            Text(
                                text = info.changelog.ifBlank { "Peningkatan performa dan kestabilan sistem." },
                                fontSize = 11.sp,
                                color = LernspaceTextSecondary,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { UpdateManager.openInBrowser(context, info.releasePageUrl) }) {
                            Text("Buka di GitHub", fontSize = 12.sp, color = LernspaceDark)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                showUpdateDialog = false
                                UpdateManager.startApkDownload(context, info.apkDownloadUrl, info.versionName)
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Filled.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Unduh & Pasang", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// SECTION: CADANGAN & PEMULIHAN (.lernspace ZIP)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun BackupRestoreSection() {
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
                text = "Simpan seluruh catatan tulisan tangan, jadwal, dokumen, dan pengaturan ke file arsip .lernspace (ZIP) agar data aman saat ganti perangkat.",
                style = MaterialTheme.typography.bodyMedium,
                color = LernspaceTextSecondary
            )
        }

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
private fun PlannerAndRemindersSection() {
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
                        Text("Pengingat Deadline & Sesi Belajar", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        Text(
                            text = "Otomatis pasang notifikasi saat membuat atau mengubah tugas & jadwal belajar",
                            fontSize = 12.sp,
                            color = LernspaceTextSecondary
                        )
                    }
                    Switch(
                        checked = remindersEnabled,
                        onCheckedChange = { enabled ->
                            AppSettingsManager.updateRemindersEnabled(enabled)
                            coroutineScope.launch(Dispatchers.IO) {
                                ReminderManager.reconcileAllActiveReminders(context, LernspaceDatabase.getInstance(context))
                            }
                        }
                    )
                }

                Text("Waktu Pengingat Default Sebelum Tenggat", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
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
                            onClick = { AppSettingsManager.updateDefaultReminderLeadMinutes(mins) },
                            label = { Text(label, fontSize = 11.5.sp) },
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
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
                    Switch(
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
                Switch(
                    checked = weekStartsOnMonday,
                    onCheckedChange = { AppSettingsManager.updateWeekStartsOnMonday(it) }
                )
            }
        }
    }
}


