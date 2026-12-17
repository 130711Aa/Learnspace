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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.text.style.TextAlign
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


private enum class SettingsCategory(
    val titleEn: String,
    val titleId: String,
    val subtitleEn: String,
    val subtitleId: String,
    val icon: ImageVector
) {
    STYLUS_ERGONOMICS(
        "Stylus & Ergonomics",
        "Stylus & Ergonomi",
        "Handedness, shape snap, scribble erase",
        "Mode tangan, snap bentuk, scribble erase",
        Icons.Filled.Draw
    ),
    GESTURES(
        "Gestures",
        "Gestur",
        "2-finger, 3-finger, double tap",
        "2 jari, 3 jari, double tap",
        Icons.Filled.TouchApp
    ),
    PLANNER_REMINDERS(
        "Planner & Reminders",
        "Planner & Pengingat",
        "Notifications, free hours, week start",
        "Notifikasi, jam luang, awal minggu",
        Icons.Filled.NotificationsActive
    ),
    APPEARANCE(
        "Appearance & Language",
        "Tampilan & Bahasa",
        "Theme mode & English / Indonesian",
        "Mode tema & Bahasa Inggris / Indonesia",
        Icons.Filled.Palette
    ),
    WORKSPACE_DEFAULTS(
        "Note Defaults",
        "Format Catatan",
        "Default paper template",
        "Template kertas bawaan",
        Icons.AutoMirrored.Filled.MenuBook
    ),
    AI_PROVIDERS(
        "AI Providers",
        "Provider AI & Fallback",
        "Primary provider, API keys & auto-failover",
        "Provider utama, API key & fallback otomatis",
        Icons.Filled.AutoAwesome
    ),
    BACKUP_RESTORE(
        "Backup & Restore",
        "Cadangan & Pemulihan",
        ".lernspace ZIP backup & restore",
        "Backup .lernspace ZIP & Restore",
        Icons.Filled.Backup
    ),
    ABOUT(
        "About & System",
        "Tentang & Sistem",
        "App version and storage status",
        "Info versi dan status memori",
        Icons.Filled.Info
    )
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
            Text(
                text = l10n("Settings & Preferences", "Pengaturan & Preferensi"),
                style = MaterialTheme.typography.headlineMedium,
                color = LernspaceDark,
                fontWeight = FontWeight.Bold
            )
        }

        HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

        // ── Responsive Editorial Body (2-Col on Tablet, Master-Detail on Phone) ─
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isCompact = maxWidth < 640.dp
            var showMobileDetail by remember { mutableStateOf(false) }

            val detailList: @Composable (Modifier) -> Unit = { listMod ->
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    modifier = listMod,
                    label = "settingsCategoryDetail"
                ) { activeCategory ->
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        when (activeCategory) {
                            SettingsCategory.STYLUS_ERGONOMICS -> {
                                item { StylusAndErgonomicsSection() }
                            }
                            SettingsCategory.GESTURES -> {
                                item { CanvasGesturesSection() }
                            }
                            SettingsCategory.PLANNER_REMINDERS -> {
                                item { PlannerAndRemindersSection() }
                            }
                            SettingsCategory.APPEARANCE -> {
                                item { AppearanceSection() }
                            }
                            SettingsCategory.WORKSPACE_DEFAULTS -> {
                                item { WorkspaceDefaultsSection() }
                            }
                            SettingsCategory.AI_PROVIDERS -> {
                                item { AiProvidersSection() }
                            }
                            SettingsCategory.BACKUP_RESTORE -> {
                                item { BackupRestoreSection() }
                            }
                            SettingsCategory.ABOUT -> {
                                item { AboutAndSystemSection() }
                            }
                        }
                    }
                }
            }

            if (isCompact) {
                AnimatedContent(
                    targetState = showMobileDetail,
                    transitionSpec = {
                        if (targetState) {
                            (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(200)))
                                .togetherWith(slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(150)))
                        } else {
                            (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 3 } + fadeIn(tween(200)))
                                .togetherWith(slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(150)))
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "settingsMobileNav"
                ) { isDetail ->
                    if (!isDetail) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                items(SettingsCategory.entries.size) { idx ->
                                    val cat = SettingsCategory.entries[idx]
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                selectedCategory = cat
                                                showMobileDetail = true
                                            }
                                            .padding(horizontal = 8.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = l10n(cat.titleEn, cat.titleId),
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LernspaceDark
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "Version ${com.lernspace.app.BuildConfig.VERSION_NAME} | Build ${com.lernspace.app.BuildConfig.VERSION_CODE}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = LernspaceTextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                IconButton(
                                    onClick = { showMobileDetail = false },
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = LernspaceDark,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = l10n(selectedCategory.titleEn, selectedCategory.titleId),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 42.dp)
                                )
                            }
                            detailList(Modifier.fillMaxWidth().weight(1f))
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // ── Left Column: Category Navigator (~300dp) ──────────────────────
                    LazyColumn(
                        modifier = Modifier
                            .width(300.dp)
                            .fillMaxHeight()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                            text = l10n(cat.titleEn, cat.titleId),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) activeFg else LernspaceDark
                                        )
                                        Text(
                                            text = l10n(cat.subtitleEn, cat.subtitleId),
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

                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 1.dp,
                        color = LernspaceBorder
                    )

                    // ── Right Column: Detail Content (~Expanded) ──────────────────────
                    detailList(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}
