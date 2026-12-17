package com.lernspace.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.lernspace.app.core.notifications.ReminderScheduler
import com.lernspace.app.core.sync.GoogleDriveSyncManager
import com.lernspace.app.data.local.AcademicDatabaseManager
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.local.AppThemeMode
import com.lernspace.app.data.local.BackupRestoreManager
import com.lernspace.app.data.local.NoteStorageManager
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.navigation.LernspaceTabHost
import com.lernspace.app.navigation.Screen
import com.lernspace.app.ui.components.LocalIsInMultiWindowMode
import com.lernspace.app.ui.components.TabletAppShell
import com.lernspace.app.ui.focus.FocusCompletionDialog
import com.lernspace.app.ui.focus.FocusFloatingPill
import com.lernspace.app.ui.focus.FocusFullscreenImmersion
import com.lernspace.app.ui.focus.FocusSetupDialog
import com.lernspace.app.ui.home.HomeViewModel
import com.lernspace.app.ui.theme.LernspaceDark
import com.lernspace.app.ui.theme.LernspaceTheme
import com.lernspace.app.ui.workspace.NoteEditorScreen
import com.lernspace.app.ui.math3d.Math3DLabScreen
import com.lernspace.app.ui.workspace.document.DocxDocumentCodec
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.ui.workspace.model.NotePageData
import com.lernspace.app.ui.workspace.model.NoteUiModel
import com.lernspace.app.ui.workspace.model.PaperStyle
import com.lernspace.app.widget.LearnspaceStudyWidgetProvider
import com.lernspace.app.widget.WidgetUpdateHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {

    private val homeViewModel: HomeViewModel by viewModels {
        val app = application as LernspaceApplication
        HomeViewModel.provideFactory(app.taskRepository, app.subjectRepository)
    }

    private val pendingWidgetIntent = mutableStateOf<Intent?>(null)
    private var isInMultiWindowModeState by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isInMultiWindowModeState = isInMultiWindowMode
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        handleIncomingDocumentIntent(intent)
        captureWidgetIntent(intent)
        setContent {
            val isDarkTheme = when (AppSettingsManager.themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            CompositionLocalProvider(LocalIsInMultiWindowMode provides isInMultiWindowModeState) {
                LernspaceTheme(darkTheme = isDarkTheme) {
                // Instant keep-alive route state
                var currentRoute by remember { mutableStateOf(Screen.Home.route) }
                val visitedTabs = remember { mutableStateListOf(Screen.Home.route) }
                val backStack = remember { mutableStateListOf(Screen.Home.route) }

                fun navigateTo(route: String) {
                    if (route == currentRoute) return
                    if (!visitedTabs.contains(route)) {
                        visitedTabs.add(route)
                    }
                    if (route == Screen.Home.route) {
                        backStack.clear()
                        backStack.add(Screen.Home.route)
                    } else {
                        backStack.removeAll { it == route }
                        backStack.add(route)
                    }
                    currentRoute = route
                }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { _ ->
                    AppSettingsManager.markNotificationPermissionAsked()
                }
                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !AppSettingsManager.hasAskedNotificationPermission &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        AppSettingsManager.markNotificationPermissionAsked()
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    GoogleDriveSyncManager.init(applicationContext)
                    kotlinx.coroutines.delay(2_500L)
                    GoogleDriveSyncManager.tryAutoSyncSilently(applicationContext, minCooldownMs = 10_000L)
                }

                // Auto-sync silently on foreground resume (pull remote changes) and background pause (push edits)
                val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
                    val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                        when (event) {
                            androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                                GoogleDriveSyncManager.scheduleBackgroundSync(delayMs = 1_200L, minCooldownMs = 15_000L)
                            }
                            androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                                GoogleDriveSyncManager.scheduleBackgroundSync(delayMs = 300L, minCooldownMs = 8_000L)
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                val widgetIntent = pendingWidgetIntent.value
                LaunchedEffect(widgetIntent) {
                    val incoming = widgetIntent ?: return@LaunchedEffect
                    pendingWidgetIntent.value = null
                    when (incoming.action) {
                        ReminderScheduler.ACTION_OPEN_REMINDER -> {
                            val targetType = incoming.getStringExtra(ReminderScheduler.EXTRA_TARGET_TYPE)
                            AcademicWorkspaceState.closeNoteEditor()
                            AcademicWorkspaceState.selectedPlannerTab = if (targetType == "TASK") 1 else 3
                            navigateTo(Screen.Planner.route)
                        }
                        LearnspaceStudyWidgetProvider.ACTION_WIDGET_OPEN_ROUTE -> {
                            val targetRoute = incoming.getStringExtra(LearnspaceStudyWidgetProvider.EXTRA_WIDGET_ROUTE)
                            if (!targetRoute.isNullOrBlank()) {
                                AcademicWorkspaceState.closeNoteEditor()
                                navigateTo(targetRoute)
                            }
                        }
                        LearnspaceStudyWidgetProvider.ACTION_WIDGET_START_FOCUS -> {
                            AcademicWorkspaceState.closeNoteEditor()
                            navigateTo(Screen.Home.route)
                            AcademicWorkspaceState.showFocusSetupDialog = true
                        }
                        LearnspaceStudyWidgetProvider.ACTION_WIDGET_NEW_NOTE -> {
                            navigateTo(Screen.Workspace.route)
                            val timeStr = "Today, " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                            val newNote = NoteUiModel(
                                id = UUID.randomUUID().toString(),
                                title = "Quick Note",
                                subject = "General",
                                date = timeStr,
                                snippet = "Handwritten note...",
                                canvasType = NoteCanvasType.PAGED_NOTE,
                                paperStyle = PaperStyle.RULED,
                                pages = mutableListOf(NotePageData(pageIndex = 0))
                            )
                            AcademicWorkspaceState.notes.add(0, newNote)
                            AcademicDatabaseManager.persistNote(newNote)
                            AcademicWorkspaceState.openNoteEditor(newNote)
                        }
                        com.lernspace.app.widget.ACTION_WIDGET_OPEN_NOTE -> {
                            val noteId = incoming.getStringExtra(com.lernspace.app.widget.EXTRA_WIDGET_NOTE_ID)
                            navigateTo(Screen.Workspace.route)
                            val targetNote = if (!noteId.isNullOrBlank()) {
                                AcademicWorkspaceState.notes.firstOrNull { it.id == noteId }
                            } else {
                                AcademicWorkspaceState.notes.firstOrNull()
                            }
                            if (targetNote != null) {
                                AcademicWorkspaceState.openNoteEditor(targetNote)
                            }
                        }
                    }
                }

                // ── 1-Second Focus Session Timer Engine ─────────────────────
                LaunchedEffect(AcademicWorkspaceState.isFocusSessionActive, AcademicWorkspaceState.isFocusTimerRunning) {
                    while (AcademicWorkspaceState.isFocusSessionActive && AcademicWorkspaceState.isFocusTimerRunning) {
                        kotlinx.coroutines.delay(1000L)
                        AcademicWorkspaceState.tickFocusSecond()
                    }
                }

                val activeEditingNote = AcademicWorkspaceState.activeEditingNote
                val isMath3DLab = currentRoute == Screen.Math3DLab.route

                // ── IMMERSIVE FULL-SCREEN NOTE CANVAS & MATH 3D (Zero Rail, 100% Display, No accidental gestures) ──
                val isImmersive = activeEditingNote != null || isMath3DLab
                DisposableEffect(isImmersive, isDarkTheme) {
                    setImmersiveFullscreen(
                        enable = isImmersive,
                        lightStatusBars = if (isImmersive) false else !isDarkTheme
                    )
                    onDispose {
                        setImmersiveFullscreen(
                            enable = false,
                            lightStatusBars = !isDarkTheme
                        )
                    }
                }

                if (activeEditingNote != null) {
                    BackHandler {
                        AcademicWorkspaceState.closeNoteEditor()
                    }
                    key(activeEditingNote.id) {
                        NoteEditorScreen(
                            note = activeEditingNote,
                            onBack = { AcademicWorkspaceState.closeNoteEditor() }
                        )
                    }
                } else if (isMath3DLab) {
                    BackHandler {
                        if (backStack.size > 1) {
                            backStack.removeLast()
                            currentRoute = backStack.last()
                        } else {
                            navigateTo(Screen.Home.route)
                        }
                    }
                    Math3DLabScreen(
                        onNavigateBack = {
                            if (backStack.size > 1) {
                                backStack.removeLast()
                                currentRoute = backStack.last()
                            } else {
                                navigateTo(Screen.Home.route)
                            }
                        }
                    )
                } else {
                    // ── TABLET APP SHELL WITH NAVIGATION RAIL ────────────────────
                    BackHandler(enabled = backStack.size > 1) {
                        backStack.removeLast()
                        currentRoute = backStack.last()
                    }

                    var showQuickAddDialog by remember { mutableStateOf(false) }

                    TabletAppShell(
                        currentRoute = currentRoute,
                        onNavigate = { route -> navigateTo(route) },
                        onQuickAdd = { showQuickAddDialog = true },
                        onStartFocusSession = { AcademicWorkspaceState.showFocusSetupDialog = true }
                    ) {
                        LernspaceTabHost(
                            currentRoute = currentRoute,
                            visitedTabs = visitedTabs,
                            onNavigate = { route -> navigateTo(route) },
                            homeViewModel = homeViewModel,
                            onQuickAdd = { showQuickAddDialog = true }
                        )
                    }

                    if (showQuickAddDialog) {
                        QuickAddTaskDialog(
                            onDismiss = { showQuickAddDialog = false },
                            onConfirm = { taskTitle ->
                                homeViewModel.quickAddTask(taskTitle)
                                showQuickAddDialog = false
                            }
                        )
                    }
                }

                // ── GLOBAL OVERLAYS: Focus Session (Zen Fullscreen vs Floating Pill) ──
                if (AcademicWorkspaceState.isFocusSessionActive) {
                    if (!AcademicWorkspaceState.isFocusSessionMinimized) {
                        // Fullscreen Zen Immersion Overlay
                        BackHandler {
                            AcademicWorkspaceState.isFocusSessionMinimized = true
                        }
                        FocusFullscreenImmersion(
                            onMinimize = { AcademicWorkspaceState.isFocusSessionMinimized = true },
                            onFinishEarly = { AcademicWorkspaceState.finishFocusSessionEarly() }
                        )
                    } else {
                        // Companion Floating Capsule Pill (draggable, visible everywhere)
                        FocusFloatingPill(
                            onMaximize = { AcademicWorkspaceState.isFocusSessionMinimized = false }
                        )
                    }
                }

                // Focus Setup Modal Dialog
                if (AcademicWorkspaceState.showFocusSetupDialog) {
                    FocusSetupDialog(
                        onDismiss = { AcademicWorkspaceState.showFocusSetupDialog = false },
                        onStart = { subj, top, preset ->
                            AcademicWorkspaceState.startFocusSession(subj, top, preset)
                        }
                    )
                }

                // Focus Completion & Mastery Upgrade Dialog
                if (AcademicWorkspaceState.showFocusCompletionDialog) {
                    FocusCompletionDialog(
                        onDismiss = { AcademicWorkspaceState.dismissFocusSession() }
                    )
                }

                // Global Partial Screenshot (Snip) Overlay — captures anything visible on screen
                com.lernspace.app.ui.components.PartialScreenshotOverlayHost()
            }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingDocumentIntent(intent)
        captureWidgetIntent(intent)
    }

    private fun captureWidgetIntent(incomingIntent: Intent?) {
        when (incomingIntent?.action) {
            ReminderScheduler.ACTION_OPEN_REMINDER,
            LearnspaceStudyWidgetProvider.ACTION_WIDGET_OPEN_ROUTE,
            LearnspaceStudyWidgetProvider.ACTION_WIDGET_NEW_NOTE,
            LearnspaceStudyWidgetProvider.ACTION_WIDGET_START_FOCUS,
            com.lernspace.app.widget.ACTION_WIDGET_OPEN_NOTE -> {
                pendingWidgetIntent.value = Intent(incomingIntent)
            }
        }
    }

    private fun handleIncomingDocumentIntent(incomingIntent: Intent?) {
        if (incomingIntent?.action != Intent.ACTION_VIEW) return
        val uri = incomingIntent.data ?: return
        val mime = incomingIntent.type ?: contentResolver.getType(uri)
        val learnspaceName = com.lernspace.app.data.local.LearnspaceNotePackage.getDisplayName(this, uri)
        if (com.lernspace.app.data.local.LearnspaceNotePackage.isLearnspacePackage(learnspaceName, mime)) {
            lifecycleScope.launch {
                val res = withContext(Dispatchers.IO) {
                    com.lernspace.app.data.local.LearnspaceNotePackage.importNoteFromPackage(this@MainActivity, uri)
                }
                res.onSuccess { importedNote ->
                    AcademicWorkspaceState.notes.add(0, importedNote)
                    AcademicDatabaseManager.persistNote(importedNote)
                    AcademicWorkspaceState.openNoteEditor(importedNote)
                    Toast.makeText(this@MainActivity, "Catatan '${importedNote.title}' diimpor!", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(this@MainActivity, "Gagal membuka .learnspace: ${err.message}", Toast.LENGTH_LONG).show()
                }
            }
            return
        }

        val displayName = DocxDocumentCodec.getDisplayName(this, uri)
        if (!DocxDocumentCodec.isEditableDocument(displayName, mime)) return

        lifecycleScope.launch {
            val importedRes = withContext(Dispatchers.IO) {
                DocxDocumentCodec.importFromUri(this@MainActivity, uri)
            }
            importedRes.onSuccess { imported ->
                val noteId = UUID.randomUUID().toString()
                withContext(Dispatchers.IO) {
                    if (imported.plainText.isNotBlank()) {
                        NoteStorageManager.saveExtractedText(this@MainActivity, noteId, imported.plainText)
                    }
                }
                val timeStr = "Today, " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                val snippetText = imported.plainText.replace("\n", " ").take(90)
                    .ifBlank { "${imported.formatLabel}..." }
                val newNote = NoteUiModel(
                    id = noteId,
                    title = imported.title,
                    subject = imported.formatLabel,
                    date = timeStr,
                    snippet = snippetText,
                    canvasType = NoteCanvasType.DOC_DOCUMENT,
                    paperStyle = PaperStyle.BLANK,
                    documentContent = imported.html,
                    pages = mutableListOf(NotePageData(pageIndex = 0))
                )
                AcademicWorkspaceState.notes.add(0, newNote)
                AcademicDatabaseManager.persistNote(newNote)
                AcademicWorkspaceState.openNoteEditor(newNote)
                Toast.makeText(this@MainActivity, "Membuka ${imported.title}", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(this@MainActivity, "Gagal membuka dokumen: ${err.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private var isImmersiveFullscreenActive = false
    private var lightStatusBarOnFocus = true

    private fun setImmersiveFullscreen(
        enable: Boolean,
        lightStatusBars: Boolean = true
    ) {
        isImmersiveFullscreenActive = enable
        lightStatusBarOnFocus = lightStatusBars
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.isAppearanceLightStatusBars = lightStatusBars
        if (enable) {
            if (!isInMultiWindowMode) {
                windowInsetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        isInMultiWindowModeState = isInMultiWindowMode
        if (!isInMultiWindowMode && (AcademicWorkspaceState.activeEditingNote != null || isImmersiveFullscreenActive)) {
            setImmersiveFullscreen(
                enable = true,
                lightStatusBars = lightStatusBarOnFocus
            )
        }
    }

    override fun onStop() {
        super.onStop()
        AcademicDatabaseManager.flushAllPendingSavesBlocking(timeoutMs = 2_000L)
        val appCtx = applicationContext
        WidgetUpdateHelper.requestRefresh(appCtx)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            BackupRestoreManager.maybeCreateAutoRestorePoint(appCtx)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !isInMultiWindowMode && (AcademicWorkspaceState.activeEditingNote != null || isImmersiveFullscreenActive)) {
            setImmersiveFullscreen(
                enable = true,
                lightStatusBars = false
            )
        }
    }
}

@Composable
fun QuickAddTaskDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Add Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title (e.g. Read Chapter 4)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onConfirm(title) },
                colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

