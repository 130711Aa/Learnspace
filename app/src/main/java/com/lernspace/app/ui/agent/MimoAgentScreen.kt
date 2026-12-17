package com.lernspace.app.ui.agent

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.painterResource
import com.lernspace.app.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.core.ai.agent.AgentActionStatus
import com.lernspace.app.core.ai.agent.MimoAgentMessage
import com.lernspace.app.core.ai.agent.MimoAgentOrchestrator
import com.lernspace.app.core.ai.agent.MimoAgentSession
import com.lernspace.app.core.ai.agent.MimoAgentSessionStore
import com.lernspace.app.core.ai.agent.MimoAgentTools
import com.lernspace.app.core.ai.agent.MimoAutonomyMode
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.LernspaceBorder
import com.lernspace.app.ui.theme.LernspaceSurface
import com.lernspace.app.ui.theme.LernspaceSurfaceCard
import com.lernspace.app.ui.theme.LernspaceSurfaceLow
import com.lernspace.app.ui.theme.LernspaceTextPrimary
import com.lernspace.app.ui.theme.LernspaceTextSecondary
import com.lernspace.app.ui.theme.LocalIsDarkTheme
import com.lernspace.app.ui.workspace.components.MarkdownLatexContent
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Date
import java.util.Locale

@Composable
fun MimoAgentScreen(
    onNavigate: (String) -> Unit,
    isFloatingPanel: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        MimoAgentController.ensureLoaded(context)
    }

    val sessions = MimoAgentController.sessions
    val activeSession = MimoAgentController.activeSession
    val inputText = MimoAgentController.inputText
    val isRunning = MimoAgentController.isRunning
    val statusText = MimoAgentController.statusText
    val applyingActionId = MimoAgentController.applyingActionId
    val attachedContexts = MimoAgentController.attachedContexts

    var showSidebar by remember { mutableStateOf(!isFloatingPanel) }
    var renameTarget by remember { mutableStateOf<MimoAgentSession?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<MimoAgentSession?>(null) }

    val messages = activeSession?.messages.orEmpty()
    val hasConversation = messages.any { it.role == "user" }

    var lastScrolledSessionId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(activeSession?.id, messages.size, isRunning) {
        if (messages.isEmpty()) return@LaunchedEffect
        val totalItems = 1 + messages.size + (if (isRunning) 1 else 0) + 1
        val lastIdx = (totalItems - 1).coerceAtLeast(0)
        if (activeSession?.id != lastScrolledSessionId) {
            lastScrolledSessionId = activeSession?.id
            listState.scrollToItem(lastIdx)
        } else {
            listState.animateScrollToItem(lastIdx)
        }
    }

    fun updateSessionById(sessionId: String, transform: (MimoAgentSession) -> MimoAgentSession) {
        MimoAgentController.updateSessionById(context, sessionId, transform)
    }

    fun updateActiveSession(transform: (MimoAgentSession) -> MimoAgentSession) {
        MimoAgentController.updateActiveSession(context, transform)
    }

    fun createAndSelectNewChat() {
        MimoAgentController.createAndSelectNewChat(context)
    }

    fun sendPrompt(rawPrompt: String) {
        MimoAgentController.sendPrompt(context, rawPrompt, onNavigate)
    }

    val isDark = LocalIsDarkTheme.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (isFloatingPanel) Color.Transparent else LernspaceSurfaceCard)
    ) {
        val isCompact = isFloatingPanel || maxWidth < 560.dp
        LaunchedEffect(isCompact, isFloatingPanel) {
            showSidebar = !isCompact && !isFloatingPanel
        }

        val sidebarContent: @Composable () -> Unit = {
            Surface(
                color = LernspaceSurface,
                shadowElevation = if (isCompact) 24.dp else 0.dp,
                modifier = Modifier
                    .width(if (isCompact) 256.dp else 244.dp)
                    .fillMaxHeight()
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        // Top icons row: sidebar toggle + new chat
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { showSidebar = false },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_fn_sidebar),
                                    contentDescription = "Tutup Sidebar",
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        createAndSelectNewChat()
                                        if (isCompact) showSidebar = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_fn_note),
                                        contentDescription = "Chat Baru",
                                        tint = LernspaceTextPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "New chat",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LernspaceTextPrimary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Section header: Chats
                        Text(
                            text = "Chats",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LernspaceTextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        // Clean flat list of chats
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(sessions, key = { it.id }) { session ->
                                val isSelected = session.id == activeSession?.id
                                var menuExpanded by remember(session.id) { mutableStateOf(false) }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isSelected) {
                                                if (isDark) AccentBlue.copy(alpha = 0.18f) else Color(0xFFEFF3F9)
                                            } else Color.Transparent
                                        )
                                        .clickable {
                                            MimoAgentController.activeSessionId = session.id
                                            if (isCompact) showSidebar = false
                                        }
                                        .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = if (isSelected) LernspaceTextPrimary else LernspaceTextSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = session.title,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = LernspaceTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    Box {
                                        IconButton(
                                            onClick = { menuExpanded = true },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_fn_more),
                                                contentDescription = "Opsi",
                                                tint = LernspaceTextSecondary.copy(alpha = 0.75f),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menuExpanded,
                                            onDismissRequest = { menuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Ganti Nama") },
                                                leadingIcon = { Icon(Icons.Filled.Edit, null, modifier = Modifier.size(16.dp)) },
                                                onClick = {
                                                    menuExpanded = false
                                                    renameInput = session.title
                                                    renameTarget = session
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Hapus", color = Color(0xFFDC2626)) },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled.DeleteOutline,
                                                        null,
                                                        tint = Color(0xFFDC2626),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    deleteTarget = session
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Hairline right divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(LernspaceBorder)
                    )
                }
            }
        }

    Row(modifier = Modifier.fillMaxSize()) {
        // ── LEFT CHAT HISTORY SIDEBAR (Tablet inline mode) ──
        if (!isCompact && !isFloatingPanel) {
            AnimatedVisibility(visible = showSidebar) {
                sidebarContent()
            }
        }

        // ── MAIN RIGHT CANVAS ──
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(if (isFloatingPanel) Color.Transparent else LernspaceSurfaceCard)
                .then(if (isFloatingPanel) Modifier else Modifier.imePadding())
        ) {
            if (!hasConversation) {
                // ── STATE 1: CLEAN HERO EMPTY STATE (matching Notion AI Screenshot 1) ──
                if (!showSidebar && !isFloatingPanel) {
                    IconButton(
                        onClick = { showSidebar = true },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                            .size(34.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_sidebar),
                            contentDescription = "Buka Sidebar",
                            tint = LernspaceTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = if (isFloatingPanel) 14.dp else if (isCompact) 14.dp else 28.dp,
                            vertical = if (isFloatingPanel) 16.dp else 20.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 680.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                    // Cute Mimo Avatar
                    Surface(
                        shape = CircleShape,
                        color = if (isFloatingPanel) {
                            if (isDark) Color(0x661E293B) else Color(0xB8FFFFFF)
                        } else LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier.size(if (isFloatingPanel) 44.dp else 54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Mimo",
                                tint = AccentBlue,
                                modifier = Modifier.size(if (isFloatingPanel) 22.dp else 26.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isFloatingPanel) 12.dp else 16.dp))

                    Text(
                        text = "How can I help you today?",
                        fontSize = if (isFloatingPanel) 17.sp else if (isCompact) 20.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceTextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(if (isFloatingPanel) 16.dp else 22.dp))

                    // Signature Notion-style Composer Box
                    MimoComposerBox(
                        inputText = inputText,
                        onInputChange = { MimoAgentController.inputText = it },
                        autonomyMode = activeSession?.autonomyMode ?: MimoAutonomyMode.REVIEW_FOR_ME,
                        onSelectAutonomyMode = { mode ->
                            updateActiveSession { it.copy(autonomyMode = mode) }
                        },
                        isRunning = isRunning,
                        onSend = { sendPrompt(inputText) },
                        attachedContexts = attachedContexts,
                        onAttachContext = { MimoAgentController.attachContext(it) },
                        onRemoveContext = { MimoAgentController.removeContext(it) },
                        isFloatingPanel = isFloatingPanel
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Minimal borderless action items below composer
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MinimalStarterChip(
                            iconRes = R.drawable.ic_fn_planner,
                            label = "Schedule",
                            onClick = { sendPrompt("Susunkan jadwal belajar 3 hari ke depan yang tidak bentrok kelasku") }
                        )
                        MinimalStarterChip(
                            icon = Icons.Filled.Style,
                            label = "Flashcards",
                            onClick = { sendPrompt("Buatkan 8 flashcard dari catatan terakhirku") }
                        )
                        MinimalStarterChip(
                            iconRes = R.drawable.ic_fn_search,
                            label = "Find notes",
                            onClick = { sendPrompt("Cari ringkasan materi dan rumus penting di semua catatanku") }
                        )
                        MinimalStarterChip(
                            iconRes = R.drawable.ic_fn_document,
                            label = "Summarize",
                            onClick = { sendPrompt("Cek jadwal & tugas minggu ini lalu rapikan prioritasnya") }
                        )
                        MinimalStarterChip(
                            icon = Icons.Filled.Timer,
                            label = "Focus",
                            onClick = { sendPrompt("Mulai Focus Session 25 menit sekarang") }
                        )
                    }
                    }
                }
            } else {
                // ── STATE 2: ACTIVE CONVERSATION (matching Notion AI Screenshot 2) ──
                Column(modifier = Modifier.fillMaxSize()) {
                    // Ultra-minimal top breadcrumb bar (hidden in floating glassmorphism panel)
                    if (!isFloatingPanel) {
                    var titleMenuExpanded by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!showSidebar) {
                            IconButton(
                                onClick = { showSidebar = true },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_fn_sidebar),
                                    contentDescription = "Buka Sidebar",
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }

                        Text(
                            text = "Mimo Agent",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = LernspaceTextSecondary
                        )
                        Text(
                            text = "/",
                            fontSize = 13.sp,
                            color = LernspaceTextSecondary.copy(alpha = 0.5f)
                        )

                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { titleMenuExpanded = true }
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = activeSession?.title ?: "Chat",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 260.dp)
                                )
                                Icon(
                                    imageVector = Icons.Filled.ExpandMore,
                                    contentDescription = null,
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = titleMenuExpanded,
                                onDismissRequest = { titleMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Ganti Nama Chat") },
                                    leadingIcon = { Icon(Icons.Filled.Edit, null, modifier = Modifier.size(16.dp)) },
                                    onClick = {
                                        titleMenuExpanded = false
                                        activeSession?.let {
                                            renameInput = it.title
                                            renameTarget = it
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Hapus Chat", color = Color(0xFFDC2626)) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.DeleteOutline, null, tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                                    },
                                    onClick = {
                                        titleMenuExpanded = false
                                        deleteTarget = activeSession
                                    }
                                )
                            }
                        }
                    }
                    }

                    // Centered Chat Messages Stream
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxSize()
                                .padding(horizontal = if (isFloatingPanel) 14.dp else 24.dp),
                            contentPadding = PaddingValues(
                                top = if (isFloatingPanel) 14.dp else 8.dp,
                                bottom = if (isFloatingPanel) 12.dp else 20.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(if (isFloatingPanel) 14.dp else 18.dp)
                        ) {
                            item {
                                val firstTime = remember(activeSession?.id) {
                                    val ts = messages.firstOrNull()?.timestampMs ?: System.currentTimeMillis()
                                    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ts))
                                }
                                Text(
                                    text = "Mimo Agent · $firstTime",
                                    fontSize = 11.sp,
                                    color = LernspaceTextSecondary.copy(alpha = 0.7f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                )
                            }

                            items(messages, key = { it.id }) { msg ->
                                val isUser = msg.role == "user"
                                if (isUser) {
                                    // Right-aligned soft pill (just like Notion Screenshot 2)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = LernspaceSurfaceLow,
                                            border = BorderStroke(1.dp, LernspaceBorder.copy(alpha = 0.65f)),
                                            modifier = Modifier.widthIn(max = 520.dp)
                                        ) {
                                            Text(
                                                text = msg.content,
                                                fontSize = 14.sp,
                                                lineHeight = 20.sp,
                                                color = LernspaceTextPrimary,
                                                modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp)
                                            )
                                        }
                                    }
                                } else {
                                    // Borderless editorial AI response on canvas (just like Notion Screenshot 2)
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (msg.usedTools.isNotEmpty()) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                msg.usedTools.forEach { tool ->
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = LernspaceSurfaceLow
                                                    ) {
                                                        Text(
                                                            text = tool,
                                                            fontSize = 10.sp,
                                                            color = LernspaceTextSecondary,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        androidx.compose.foundation.text.selection.SelectionContainer {
                                            MarkdownLatexContent(
                                                markdown = msg.content,
                                                baseFontSize = 14.sp,
                                                textColor = LernspaceTextPrimary
                                            )
                                        }

                                        // Inline Action Preview Cards
                                        msg.actions.forEach { action ->
                                            AgentActionPreviewCard(
                                                action = action,
                                                isApplying = applyingActionId == action.id,
                                                onApprove = {
                                                    val targetSessionId = activeSession?.id.orEmpty()
                                                    MimoAgentController.applyAction(
                                                        context = context,
                                                        sessionId = targetSessionId,
                                                        messageId = msg.id,
                                                        action = action,
                                                        onNavigate = onNavigate
                                                    )
                                                },
                                                onCancel = {
                                                    val targetSessionId = activeSession?.id.orEmpty()
                                                    MimoAgentController.cancelAction(
                                                        context = context,
                                                        sessionId = targetSessionId,
                                                        messageId = msg.id,
                                                        actionId = action.id
                                                    )
                                                }
                                            )
                                        }

                                        // Minimal action icons below AI reply (Copy + Save Note)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = "Salin",
                                                tint = LernspaceTextSecondary.copy(alpha = 0.7f),
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable {
                                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        cb.setPrimaryClip(ClipData.newPlainText("Mimo", msg.content))
                                                        Toast.makeText(context, "Disalin", Toast.LENGTH_SHORT).show()
                                                    }
                                            )
                                        }
                                    }
                                }
                            }

                            if (isRunning) {
                                item {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = AccentBlue
                                        )
                                        Text(
                                            text = statusText.ifBlank { "Mimo Agent sedang berpikir..." },
                                            fontSize = 12.5.sp,
                                            color = LernspaceTextSecondary
                                        )
                                    }
                                }
                            }

                            item(key = "bottom_anchor") {
                                Spacer(modifier = Modifier.height(1.dp))
                            }
                        }
                    }

                    // Bottom Centered Composer Box (matching Notion AI Screenshot 2)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (isFloatingPanel) 12.dp else 24.dp,
                                end = if (isFloatingPanel) 12.dp else 24.dp,
                                bottom = if (isFloatingPanel) 12.dp else 18.dp,
                                top = 6.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.widthIn(max = 720.dp)) {
                            MimoComposerBox(
                                inputText = inputText,
                                onInputChange = { MimoAgentController.inputText = it },
                                autonomyMode = activeSession?.autonomyMode ?: MimoAutonomyMode.REVIEW_FOR_ME,
                                onSelectAutonomyMode = { mode ->
                                    updateActiveSession { it.copy(autonomyMode = mode) }
                                },
                                isRunning = isRunning,
                                onSend = { sendPrompt(inputText) },
                                attachedContexts = attachedContexts,
                                onAttachContext = { MimoAgentController.attachContext(it) },
                                onRemoveContext = { MimoAgentController.removeContext(it) },
                                isFloatingPanel = isFloatingPanel,
                                onNewChat = if (isFloatingPanel) ({ createAndSelectNewChat() }) else null
                            )
                        }
                    }
                }
            }
        }
    }

        // ── COMPACT PHONE OVERLAY SIDEBAR DRAWER ──
        if (isCompact && !isFloatingPanel) {
            if (showSidebar) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(30f)
                        .clickable { showSidebar = false }
                )
            }

            AnimatedVisibility(
                visible = showSidebar,
                enter = slideInHorizontally(
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ) { -it } + fadeIn(tween(180)),
                exit = slideOutHorizontally(
                    animationSpec = tween(180, easing = FastOutSlowInEasing)
                ) { -it } + fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .zIndex(31f)
            ) {
                Row(modifier = Modifier.fillMaxHeight()) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clickable(enabled = false) {}
                    ) {
                        sidebarContent()
                    }
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.22f),
                                        Color.Black.copy(alpha = 0.08f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
            }
        }
    }

    // Rename Session Dialog
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Ganti Nama Chat", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text("Judul Percakapan") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        MimoAgentController.renameSession(context, target.id, renameInput)
                        renameTarget = null
                    }
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Batal") }
            }
        )
    }

    // Delete Session Confirmation Dialog
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus Chat?", fontWeight = FontWeight.Bold) },
            text = { Text("Riwayat \"${target.title}\" akan dihapus permanen.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    onClick = {
                        MimoAgentController.deleteSession(context, target.id)
                        deleteTarget = null
                    }
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Batal") }
            }
        )
    }
}

/**
 * Signature Notion-style composer box:
 * Clean white rounded container with input at top, `+` & `Review for me ▾` at bottom-left, and circular `↑` send button at bottom-right.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MimoComposerBox(
    inputText: String,
    onInputChange: (String) -> Unit,
    autonomyMode: MimoAutonomyMode,
    onSelectAutonomyMode: (MimoAutonomyMode) -> Unit,
    isRunning: Boolean,
    onSend: () -> Unit,
    attachedContexts: List<MimoAttachedContext>,
    onAttachContext: (MimoAttachedContext) -> Unit,
    onRemoveContext: (String) -> Unit,
    isFloatingPanel: Boolean = false,
    onNewChat: (() -> Unit)? = null,
    onStop: (() -> Unit)? = null,
    placeholderText: String = "Ask Mimo · ketik @ untuk catatan / tanggal"
) {
    val isDark = LocalIsDarkTheme.current
    var showModeMenu by remember { mutableStateOf(false) }
    var showPlusMenu by remember { mutableStateOf(false) }

    // Detect active @mention token at end of input (e.g. "@", "@dates", "@kalkulus", "@besok")
    val mentionRegex = remember { Regex("(?:^|\\s)@([^\\s]*)$") }
    val mentionMatch = remember(inputText) { mentionRegex.find(inputText) }
    val mentionQuery = mentionMatch?.groupValues?.getOrNull(1)
    val isMentionOpen = mentionQuery != null

    val dateOptions = remember {
        val today = LocalDate.now()
        val idLocale = Locale("id", "ID")
        val shortFmt = DateTimeFormatter.ofPattern("d MMM", idLocale)
        (0..6).map { offset ->
            val d = today.plusDays(offset.toLong())
            val dayName = d.dayOfWeek.getDisplayName(JavaTextStyle.FULL, idLocale)
            val label = when (offset) {
                0 -> "Hari Ini (${d.format(shortFmt)})"
                1 -> "Besok (${d.format(shortFmt)})"
                2 -> "Lusa (${d.format(shortFmt)})"
                else -> "$dayName, ${d.format(shortFmt)}"
            }
            MimoAttachedContext.DateRef(
                isoDate = d.toString(),
                label = label,
                dayOffset = offset
            )
        }
    }

    val workspaceNotes = AcademicWorkspaceState.notes

    fun selectMention(item: MimoAttachedContext) {
        val stripped = if (mentionMatch != null) {
            val idx = inputText.lastIndexOf('@')
            if (idx >= 0) inputText.substring(0, idx) else inputText
        } else {
            inputText
        }
        onInputChange(stripped)
        onAttachContext(item)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // ── LIVE @ MENTION POPUP (Workspace Notes / .doc & @dates) ──
        if (isMentionOpen) {
            val q = mentionQuery.orEmpty().trim().lowercase()
            val showDatesOnly = q == "date" || q == "dates" || q == "tanggal" || q == "tgl"
            val filteredDates = remember(q, dateOptions) {
                if (q.isEmpty() || showDatesOnly) {
                    dateOptions.take(5)
                } else {
                    dateOptions.filter {
                        it.label.lowercase().contains(q) || it.isoDate.contains(q)
                    }.take(5)
                }
            }
            val filteredNotes = remember(q, workspaceNotes.size, showDatesOnly) {
                if (showDatesOnly) {
                    emptyList()
                } else {
                    workspaceNotes.filter { note ->
                        q.isEmpty() ||
                            q == "doc" ||
                            q == "note" ||
                            q == "notes" ||
                            note.title.lowercase().contains(q) ||
                            note.subject.lowercase().contains(q)
                    }.filter { note ->
                        if (q == "doc") note.canvasType == NoteCanvasType.DOC_DOCUMENT else true
                    }.take(6)
                }
            }

            if (filteredDates.isNotEmpty() || filteredNotes.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) Color(0xF01E293B) else Color(0xF5FFFFFF),
                    border = BorderStroke(
                        1.dp,
                        if (isDark) Color.White.copy(alpha = 0.16f) else LernspaceBorder
                    ),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 6.dp)
                    ) {
                        if (filteredNotes.isNotEmpty()) {
                            Text(
                                text = "CATATAN & .DOC",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = LernspaceTextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                            filteredNotes.forEach { note ->
                                val isDoc = note.canvasType == NoteCanvasType.DOC_DOCUMENT
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectMention(
                                                MimoAttachedContext.NoteRef(
                                                    noteId = note.id,
                                                    title = note.title.ifBlank { "Untitled" },
                                                    isDoc = isDoc
                                                )
                                            )
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isDoc) Icons.Filled.Description else Icons.Filled.EditNote,
                                        contentDescription = null,
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = note.title.ifBlank { "Untitled" },
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LernspaceTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = LernspaceSurfaceLow
                                    ) {
                                        Text(
                                            text = if (isDoc) ".doc" else note.subject.ifBlank { "Note" },
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = LernspaceTextSecondary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredDates.isNotEmpty()) {
                            if (filteredNotes.isNotEmpty()) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    thickness = 0.5.dp,
                                    color = LernspaceBorder
                                )
                            }
                            Text(
                                text = "TANGGAL (@DATES)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = LernspaceTextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                            filteredDates.forEach { dRef ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectMention(dRef) }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = null,
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = dRef.label,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LernspaceTextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = dRef.isoDate,
                                        fontSize = 10.5.sp,
                                        color = LernspaceTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (isFloatingPanel) {
                if (isDark) Color(0x991E293B) else Color(0xCCFFFFFF)
            } else LernspaceSurfaceLow,
            border = BorderStroke(
                1.dp,
                if (isFloatingPanel) {
                    if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.85f)
                } else LernspaceBorder
            ),
            shadowElevation = if (isFloatingPanel) 0.dp else 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = if (isFloatingPanel) 14.dp else 16.dp,
                    vertical = if (isFloatingPanel) 10.dp else 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(if (isFloatingPanel) 8.dp else 10.dp)
            ) {
                // Attached @mentions & active +skills chips
                if (attachedContexts.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        attachedContexts.forEach { ctx ->
                            val chipIcon = when (ctx) {
                                is MimoAttachedContext.NoteRef -> if (ctx.isDoc) Icons.Filled.Description else Icons.Filled.EditNote
                                is MimoAttachedContext.DateRef -> Icons.Filled.CalendarMonth
                                is MimoAttachedContext.SkillRef -> Icons.Filled.Language
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
                                border = BorderStroke(0.8.dp, LernspaceBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 7.dp, end = 5.dp, top = 3.dp, bottom = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = chipIcon,
                                        contentDescription = null,
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = ctx.chipLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LernspaceTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 150.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Hapus",
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier
                                            .size(13.dp)
                                            .clip(CircleShape)
                                            .clickable { onRemoveContext(ctx.chipKey) }
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 26.dp, max = 110.dp)
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = placeholderText,
                            fontSize = 13.5.sp,
                            color = LernspaceTextSecondary.copy(alpha = 0.72f)
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        maxLines = 5,
                        textStyle = TextStyle(
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = LernspaceTextPrimary
                        ),
                        cursorBrush = SolidColor(AccentBlue),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // "+" Skills & Context menu (Web Search, Flashcards, Schedule, Focus, @Files, @Dates, New Chat)
                        Box {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Skills & Lampiran",
                                tint = LernspaceTextSecondary,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .clickable { showPlusMenu = true }
                            )
                            DropdownMenu(
                                expanded = showPlusMenu,
                                onDismissRequest = { showPlusMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Web Search", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = LernspaceTextPrimary) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Language, null, tint = LernspaceTextSecondary, modifier = Modifier.size(16.dp))
                                    },
                                    onClick = {
                                        showPlusMenu = false
                                        onAttachContext(
                                            MimoAttachedContext.SkillRef(
                                                id = "web_search",
                                                label = "Web Search",
                                                instruction = "WAJIB panggil tool search_web untuk mencari referensi/informasi nyata dari internet sebelum menjawab, dan sertakan link validnya."
                                            )
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Lampirkan Catatan / .doc", fontSize = 13.sp, color = LernspaceTextPrimary) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Description, null, tint = LernspaceTextSecondary, modifier = Modifier.size(16.dp))
                                    },
                                    onClick = {
                                        showPlusMenu = false
                                        val suffix = if (inputText.isEmpty() || inputText.endsWith(" ")) "@" else " @"
                                        onInputChange(inputText + suffix)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Cek / Atur Tanggal (@dates)", fontSize = 13.sp, color = LernspaceTextPrimary) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.CalendarMonth, null, tint = LernspaceTextSecondary, modifier = Modifier.size(16.dp))
                                    },
                                    onClick = {
                                        showPlusMenu = false
                                        val suffix = if (inputText.isEmpty() || inputText.endsWith(" ")) "@dates" else " @dates"
                                        onInputChange(inputText + suffix)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Buat Flashcards", fontSize = 13.sp, color = LernspaceTextPrimary) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Style, null, tint = LernspaceTextSecondary, modifier = Modifier.size(16.dp))
                                    },
                                    onClick = {
                                        showPlusMenu = false
                                        onAttachContext(
                                            MimoAttachedContext.SkillRef(
                                                id = "flashcards",
                                                label = "Flashcards",
                                                instruction = "Buatkan deck flashcard berkualitas (minimal 6-8 kartu) menggunakan tool save_flashcards."
                                            )
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Mulai Focus Timer", fontSize = 13.sp, color = LernspaceTextPrimary) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Timer, null, tint = LernspaceTextSecondary, modifier = Modifier.size(16.dp))
                                    },
                                    onClick = {
                                        showPlusMenu = false
                                        onAttachContext(
                                            MimoAttachedContext.SkillRef(
                                                id = "focus",
                                                label = "Focus Timer",
                                                instruction = "Mulai sesi fokus belajar menggunakan tool start_focus_session."
                                            )
                                        )
                                    }
                                )
                                if (onNewChat != null) {
                                    HorizontalDivider(thickness = 0.5.dp, color = LernspaceBorder)
                                    DropdownMenuItem(
                                        text = { Text("Chat Baru", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = LernspaceTextPrimary) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Add, null, tint = LernspaceTextSecondary, modifier = Modifier.size(16.dp))
                                        },
                                        onClick = {
                                            showPlusMenu = false
                                            onNewChat()
                                        }
                                    )
                                }
                            }
                        }

                        // Quick "@" mention trigger button
                        Icon(
                            imageVector = Icons.Filled.AlternateEmail,
                            contentDescription = "Mention Catatan atau Tanggal",
                            tint = if (isMentionOpen) AccentBlue else LernspaceTextSecondary,
                            modifier = Modifier
                                .size(19.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (!isMentionOpen) {
                                        val suffix = if (inputText.isEmpty() || inputText.endsWith(" ")) "@" else " @"
                                        onInputChange(inputText + suffix)
                                    }
                                }
                        )

                        // Autonomy Level selector ("Always Ask" / "Review for me" / "Skip All Approvals")
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showModeMenu = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = autonomyMode.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = LernspaceTextSecondary
                                )
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Pilih Level Kebebasan",
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showModeMenu,
                                onDismissRequest = { showModeMenu = false }
                            ) {
                                MimoAutonomyMode.entries.forEach { mode ->
                                    val isSel = mode == autonomyMode
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = mode.label,
                                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                                color = LernspaceTextPrimary,
                                                fontSize = 13.sp
                                            )
                                        },
                                        trailingIcon = if (isSel) {
                                            { Icon(Icons.Filled.Check, null, tint = LernspaceTextPrimary, modifier = Modifier.size(15.dp)) }
                                        } else null,
                                        onClick = {
                                            showModeMenu = false
                                            onSelectAutonomyMode(mode)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Circular Send / Stop button
                    if (isRunning && onStop != null) {
                        Surface(
                            shape = CircleShape,
                            color = if (isDark) Color.White else Color.Black,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onStop)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "Hentikan",
                                    tint = if (isDark) Color.Black else Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    } else {
                        val canSend = (inputText.isNotBlank() || attachedContexts.isNotEmpty()) && !isRunning
                        Surface(
                            shape = CircleShape,
                            color = if (canSend) (if (isDark) Color.White else Color.Black) else LernspaceBorder,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable(enabled = canSend, onClick = onSend)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowUpward,
                                    contentDescription = "Kirim",
                                    tint = if (canSend) (if (isDark) Color.Black else Color.White) else Color.White,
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

@Composable
private fun MinimalStarterChip(
    label: String,
    icon: ImageVector? = null,
    @androidx.annotation.DrawableRes iconRes: Int? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = LernspaceTextSecondary,
                modifier = Modifier.size(15.dp)
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LernspaceTextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = LernspaceTextSecondary
        )
    }
}
