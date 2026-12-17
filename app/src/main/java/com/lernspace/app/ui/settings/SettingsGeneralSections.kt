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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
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
import com.lernspace.app.core.i18n.l10n
import com.lernspace.app.core.updater.AppReleaseInfo
import com.lernspace.app.core.updater.UpdateManager
import com.lernspace.app.data.local.AppLanguage
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.local.AppThemeMode
import com.lernspace.app.data.local.BackupPreviewInfo
import com.lernspace.app.data.local.BackupRestoreManager
import com.lernspace.app.data.local.CanvasGestureAction
import com.lernspace.app.data.local.Handedness
import com.lernspace.app.data.local.RestorePointInfo
import com.lernspace.app.data.local.RestorePointType
import com.lernspace.app.data.local.ShapeSnapSensitivity
import com.lernspace.app.data.local.TouchInputMode
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.model.PaperColor
import com.lernspace.app.ui.workspace.model.PaperStyle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


// ─────────────────────────────────────────────────────────────────────────────
// SECTION 1: STYLUS & ERGONOMI
// ─────────────────────────────────────────────────────────────────────────────
@Composable
internal fun StylusAndErgonomicsSection() {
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
                    com.lernspace.app.ui.components.LernspaceSwitch(
                        checked = currentScribbleEnabled,
                        onCheckedChange = { AppSettingsManager.updateScribbleToErase(it) }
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

        // 5. SETTING: AUTO-SOLVE MATEMATIKA (=)
        val currentAutoMathEnabled = AppSettingsManager.isAutoMathNotesEnabled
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
                                    imageVector = Icons.Filled.Functions,
                                    contentDescription = null,
                                    tint = LernspaceDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Auto-Solve Matematika (=)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark
                            )
                            Text(
                                text = if (currentAutoMathEnabled) "Aktif (Hitung otomatis saat menulis '=')" else "Nonaktif",
                                fontSize = 12.sp,
                                color = if (currentAutoMathEnabled) Color(0xFF16A34A) else LernspaceTextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    com.lernspace.app.ui.components.LernspaceSwitch(
                        checked = currentAutoMathEnabled,
                        onCheckedChange = { AppSettingsManager.updateAutoMathNotes(it) }
                    )
                }

                Text(
                    text = "Tulis ekspresi matematika (termasuk pecahan, pangkat, atau akar) di kanvas lalu akhiri dengan '=', hasilnya langsung digambar otomatis sebagai coretan vektor di sebelah kanan '=' secara offline.",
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
internal fun AppearanceSection() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val currentTheme = AppSettingsManager.themeMode
    val currentLanguage = AppSettingsManager.appLanguage

    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = l10n("Appearance & Language", "Tampilan & Bahasa Aplikasi"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark
            )
            Text(
                text = l10n(
                    "Choose the color theme and interface language for Learnspace.",
                    "Pilih tema warna dan bahasa antarmuka Learnspace sesuai preferensi Anda."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = LernspaceTextSecondary
            )
        }

        // Theme Mode Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = l10n("Main Theme Mode", "Mode Tema Utama"),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = LernspaceDark
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemeOptionCard(
                        title = l10n("Follow System", "Mengikuti Sistem"),
                        subtitle = l10n("Automatic", "Otomatis"),
                        icon = Icons.Filled.BrightnessAuto,
                        isSelected = currentTheme == AppThemeMode.SYSTEM,
                        onClick = {
                            AppSettingsManager.updateThemeMode(AppThemeMode.SYSTEM)
                            com.lernspace.app.widget.WidgetUpdateHelper.requestRefresh(context)
                        },
                        modifier = Modifier.weight(1f)
                    )

                    ThemeOptionCard(
                        title = l10n("Light Mode", "Mode Terang"),
                        subtitle = l10n("Crisp & Bright", "Cerah & Bersih"),
                        icon = Icons.Filled.LightMode,
                        isSelected = currentTheme == AppThemeMode.LIGHT,
                        onClick = {
                            AppSettingsManager.updateThemeMode(AppThemeMode.LIGHT)
                            com.lernspace.app.widget.WidgetUpdateHelper.requestRefresh(context)
                        },
                        modifier = Modifier.weight(1f)
                    )

                    ThemeOptionCard(
                        title = l10n("Dark Mode", "Mode Gelap"),
                        subtitle = l10n("Dim & Comfortable", "Redup & Nyaman"),
                        icon = Icons.Filled.DarkMode,
                        isSelected = currentTheme == AppThemeMode.DARK,
                        onClick = {
                            AppSettingsManager.updateThemeMode(AppThemeMode.DARK)
                            com.lernspace.app.widget.WidgetUpdateHelper.requestRefresh(context)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Language Card (English & Bahasa Indonesia)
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
                        Icon(Icons.Filled.Language, null, tint = AccentBlue, modifier = Modifier.size(20.dp))
                        Text(
                            text = l10n("App Language", "Bahasa Aplikasi"),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                    }
                    Surface(shape = RoundedCornerShape(6.dp), color = AccentBlueContainer) {
                        Text(
                            text = currentLanguage.nativeTitle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentBlue,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = l10n(
                        "Switch the interface language between English and Bahasa Indonesia instantly without restarting.",
                        "Ubah bahasa antarmuka antara Inggris dan Bahasa Indonesia secara instan tanpa perlu restart."
                    ),
                    fontSize = 12.sp,
                    color = LernspaceTextSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        ThemeOptionCard(
                            title = lang.nativeTitle,
                            subtitle = l10n(lang.subtitleEn, lang.subtitleId),
                            icon = Icons.Filled.Translate,
                            isSelected = currentLanguage == lang,
                            onClick = { AppSettingsManager.updateAppLanguage(lang) },
                            modifier = Modifier.weight(1f)
                        )
                    }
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
internal fun WorkspaceDefaultsSection() {
    val currentPaper = AppSettingsManager.defaultPaperStyle
    val currentPaperColor = AppSettingsManager.defaultPaperColor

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
internal fun AboutAndSystemSection() {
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
                            val isDark = LocalIsDarkTheme.current
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isDark) AccentBlue.copy(alpha = 0.18f) else Color(0xFFEFF6FF),
                                border = BorderStroke(1.dp, if (isDark) AccentBlue.copy(alpha = 0.45f) else Color(0xFFBFDBFE)),
                                modifier = Modifier.clickable { showUpdateDialog = true }
                            ) {
                                Text(
                                    text = "UPDATE: ${availableUpdate?.tagName}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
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
                color = LernspaceSurfaceCard,
                shadowElevation = 6.dp,
                modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth()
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

@Composable
internal fun AiProvidersSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val primary = com.lernspace.app.core.ai.GeminiApiClient.primaryProvider
    val autoFallback = com.lernspace.app.core.ai.GeminiApiClient.autoFallbackEnabled
    val lastProvider = com.lernspace.app.core.ai.GeminiApiClient.lastUsedProviderLabel
    var testingProvider by remember { mutableStateOf<com.lernspace.app.core.ai.AiProviderType?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "AI Providers & Auto-Fallback",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark
            )
            Text(
                text = "Atur provider utama dan cadangan (otomatis pindah jika kena rate limit / timeout)",
                fontSize = 12.sp,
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Auto-Fallback Antar Provider",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LernspaceDark
                        )
                        Text(
                            text = "Jika provider utama timeout / 429 / 502, otomatis lanjut ke provider cadangan yang aktif",
                            fontSize = 12.sp,
                            color = LernspaceTextSecondary
                        )
                    }
                    com.lernspace.app.ui.components.LernspaceSwitch(
                        checked = autoFallback,
                        onCheckedChange = { com.lernspace.app.core.ai.GeminiApiClient.setAutoFallback(context, it) }
                    )
                }

                if (lastProvider.isNotBlank()) {
                    Text(
                        text = "Provider terakhir berhasil: $lastProvider",
                        fontSize = 11.sp,
                        color = Color(0xFF15803D),
                        fontWeight = FontWeight.Medium
                    )
                }

                HorizontalDivider(color = LernspaceBorder)

                Text(
                    text = "Pilih Provider Utama",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LernspaceDark
                )

                com.lernspace.app.core.ai.AiProviderType.entries.forEach { provider ->
                    val isConfigured = com.lernspace.app.core.ai.GeminiApiClient.isProviderConfigured(provider)
                    val isPrimary = primary == provider
                    val isDark = LocalIsDarkTheme.current
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isPrimary) {
                            if (isDark) AccentBlue.copy(alpha = 0.16f) else Color(0xFFEFF6FF)
                        } else LernspaceSurfaceCard,
                        border = BorderStroke(1.dp, if (isPrimary) Color(0xFF2563EB) else LernspaceBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (isConfigured) {
                                    com.lernspace.app.core.ai.GeminiApiClient.updatePrimaryProvider(context, provider)
                                } else {
                                    android.widget.Toast.makeText(
                                        context,
                                        "Isi API key ${provider.displayName} dulu di bawah sebelum dijadikan utama",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = provider.displayName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceDark
                                )
                                Text(
                                    text = provider.subtitle,
                                    fontSize = 11.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isPrimary) "UTAMA" else if (isConfigured) "SIAP (CADANGAN)" else "BELUM DIISI",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isPrimary -> Color(0xFF1D4ED8)
                                        isConfigured -> Color(0xFF15803D)
                                        else -> LernspaceTextSecondary
                                    }
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (!isConfigured) {
                                            android.widget.Toast.makeText(context, "API key belum diisi", android.widget.Toast.LENGTH_SHORT).show()
                                            return@OutlinedButton
                                        }
                                        testingProvider = provider
                                        scope.launch {
                                            val res = com.lernspace.app.core.ai.GeminiApiClient.testProviderConnection(provider)
                                            testingProvider = null
                                            val msg = res.fold(
                                                onSuccess = { "${provider.displayName} OK: ${it.take(60)}" },
                                                onFailure = { "${provider.displayName} Gagal: ${it.message}" }
                                            )
                                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    enabled = testingProvider == null,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (testingProvider == provider) "..." else "Test",
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Direct API Key Cards (Gemini Direct, Groq Direct, OpenRouter)
        listOf(
            com.lernspace.app.core.ai.AiProviderType.GEMINI_DIRECT,
            com.lernspace.app.core.ai.AiProviderType.GROQ_DIRECT,
            com.lernspace.app.core.ai.AiProviderType.OPENROUTER
        ).forEach { provider ->
            var keyInput by remember(provider) {
                mutableStateOf(com.lernspace.app.core.ai.GeminiApiClient.providerApiKeys[provider].orEmpty())
            }
            var modelInput by remember(provider) {
                mutableStateOf(
                    com.lernspace.app.core.ai.GeminiApiClient.providerModels[provider]
                        ?.takeIf { it.isNotBlank() } ?: provider.defaultModel
                )
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = LernspaceSurfaceLow,
                border = BorderStroke(1.dp, LernspaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = provider.displayName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("API Key (${provider.displayName})", fontSize = 12.sp) },
                        placeholder = { Text("Tempel API key di sini...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        label = { Text("Model ID", fontSize = 12.sp) },
                        placeholder = { Text(provider.defaultModel, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = {
                                com.lernspace.app.core.ai.GeminiApiClient.updateProviderConfig(
                                    context = context,
                                    provider = provider,
                                    apiKey = keyInput,
                                    model = modelInput
                                )
                                android.widget.Toast.makeText(
                                    context,
                                    "Konfigurasi ${provider.displayName} disimpan",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("Simpan", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// SECTION: GESTUR KANVAS (Flat white list, clean dropdowns)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
internal fun CanvasGesturesSection() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = l10n("Canvas Gestures", "Gestur Kanvas"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark
            )
            TextButton(onClick = { AppSettingsManager.resetCanvasGestures() }) {
                Text(
                    text = "Reset",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AccentBlue
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            GesturePreferenceRow(
                label = l10n("2-Finger Tap", "Tap 2 Jari"),
                selectedAction = AppSettingsManager.twoFingerTapAction,
                onSelectAction = { AppSettingsManager.updateTwoFingerTapAction(it) }
            )
            HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.55f))
            GesturePreferenceRow(
                label = l10n("3-Finger Tap", "Tap 3 Jari"),
                selectedAction = AppSettingsManager.threeFingerTapAction,
                onSelectAction = { AppSettingsManager.updateThreeFingerTapAction(it) }
            )
            HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.55f))
            GesturePreferenceRow(
                label = l10n("Double Tap", "Double Tap"),
                selectedAction = AppSettingsManager.doubleTapAction,
                onSelectAction = { AppSettingsManager.updateDoubleTapAction(it) }
            )
        }
    }
}

@Composable
private fun GestureActionIcon(
    action: CanvasGestureAction,
    tint: Color,
    isCompact: Boolean = false
) {
    val vectorSize = if (isCompact) 16.dp else 18.dp
    val toolResSize = if (isCompact) 20.dp else 22.dp

    when (action) {
        CanvasGestureAction.SWITCH_PEN_ERASER -> Icon(
            painter = painterResource(R.drawable.ic_tool_eraser_outline),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(toolResSize)
        )
        CanvasGestureAction.TOGGLE_HIGHLIGHTER -> Icon(
            painter = painterResource(R.drawable.ic_tool_highlighter_outline),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(toolResSize)
        )
        CanvasGestureAction.SELECT_LASSO -> com.lernspace.app.ui.workspace.components.GoodnotesLassoIcon(
            tint = tint,
            modifier = Modifier.size(vectorSize)
        )
        CanvasGestureAction.TOGGLE_RULER -> Icon(
            painter = painterResource(R.drawable.ic_tool_ruler_outline),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(toolResSize)
        )
        CanvasGestureAction.NONE -> Icon(Icons.Filled.Block, null, tint = tint, modifier = Modifier.size(vectorSize))
        CanvasGestureAction.UNDO -> Icon(Icons.AutoMirrored.Filled.Undo, null, tint = tint, modifier = Modifier.size(vectorSize))
        CanvasGestureAction.REDO -> Icon(Icons.AutoMirrored.Filled.Redo, null, tint = tint, modifier = Modifier.size(vectorSize))
        CanvasGestureAction.RESET_ZOOM -> Icon(Icons.Filled.CenterFocusStrong, null, tint = tint, modifier = Modifier.size(vectorSize))
        CanvasGestureAction.TOGGLE_DARK_PAPER -> Icon(Icons.Filled.DarkMode, null, tint = tint, modifier = Modifier.size(vectorSize))
    }
}

@Composable
private fun GesturePreferenceRow(
    label: String,
    selectedAction: CanvasGestureAction,
    onSelectAction: (CanvasGestureAction) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = LernspaceDark
        )

        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GestureActionIcon(
                    action = selectedAction,
                    tint = AccentBlue,
                    isCompact = true
                )
                Text(
                    text = l10n(selectedAction.labelEn, selectedAction.labelId),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = LernspaceDark
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = LernspaceTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = LernspaceSurfaceCard
            ) {
                CanvasGestureAction.values().forEach { action ->
                    val isSelected = action == selectedAction
                    DropdownMenuItem(
                        leadingIcon = {
                            GestureActionIcon(
                                action = action,
                                tint = if (isSelected) AccentBlue else LernspaceDark,
                                isCompact = false
                            )
                        },
                        text = {
                            Text(
                                text = l10n(action.labelEn, action.labelId),
                                fontSize = 13.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) AccentBlue else LernspaceDark
                            )
                        },
                        trailingIcon = {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        onClick = {
                            onSelectAction(action)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

