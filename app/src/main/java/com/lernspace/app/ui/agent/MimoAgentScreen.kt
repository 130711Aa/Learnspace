package com.lernspace.app.ui.agent

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.LernspaceBorder
import com.lernspace.app.ui.theme.LernspaceSurface
import com.lernspace.app.ui.theme.LernspaceSurfaceCard
import com.lernspace.app.ui.theme.LernspaceSurfaceLow
import com.lernspace.app.ui.theme.LernspaceTextPrimary
import com.lernspace.app.ui.theme.LernspaceTextSecondary
import com.lernspace.app.ui.workspace.components.MarkdownLatexContent
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MimoAgentScreen(
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var sessions by remember {
        mutableStateOf(
            MimoAgentSessionStore.loadAll(context).ifEmpty {
                val initial = MimoAgentSessionStore.createNewSession()
                MimoAgentSessionStore.upsertSession(context, initial)
            }
        )
    }
    var activeSessionId by remember { mutableStateOf(sessions.firstOrNull()?.id.orEmpty()) }
    val activeSession = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.firstOrNull()

    var showSidebar by remember { mutableStateOf(true) }
    var inputText by remember { mutableStateOf("") }
    var isRunning by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("") }
    var applyingActionId by remember { mutableStateOf<String?>(null) }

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
        sessions = MimoAgentSessionStore.updateSessionById(context, sessionId, transform)
        activeSessionId = sessionId
    }

    fun updateActiveSession(transform: (MimoAgentSession) -> MimoAgentSession) {
        val id = activeSession?.id ?: return
        updateSessionById(id, transform)
    }

    fun createAndSelectNewChat() {
        val existingEmpty = sessions.firstOrNull { s -> s.messages.none { it.role == "user" } }
        if (existingEmpty != null) {
            activeSessionId = existingEmpty.id
            return
        }
        val created = MimoAgentSessionStore.createNewSession(
            autonomyMode = activeSession?.autonomyMode ?: MimoAutonomyMode.REVIEW_FOR_ME
        )
        sessions = MimoAgentSessionStore.upsertSession(context, created)
        activeSessionId = created.id
    }

    fun sendPrompt(rawPrompt: String) {
        val clean = rawPrompt.trim()
        val cur = activeSession ?: return
        if (clean.isEmpty() || isRunning) return
        inputText = ""

        val autoTitle = if (cur.title == "Chat Baru" && cur.messages.none { it.role == "user" }) {
            clean.take(30) + if (clean.length > 30) "..." else ""
        } else {
            cur.title
        }
        val targetSessionId = cur.id
        val userMsg = MimoAgentMessage(role = "user", content = clean)
        val historyBefore = cur.messages
        updateSessionById(targetSessionId) { s ->
            s.copy(title = autoTitle, messages = s.messages + userMsg)
        }

        isRunning = true
        statusText = "Mimo sedang menganalisis..."
        scope.launch {
            val res = MimoAgentOrchestrator.runTurn(
                context = context,
                userPrompt = clean,
                history = historyBefore,
                autonomyMode = cur.autonomyMode,
                onProgress = { step -> statusText = step },
                onNavigate = onNavigate
            )
            isRunning = false
            statusText = ""

            val modelMsg = res.fold(
                onSuccess = { out ->
                    MimoAgentMessage(
                        role = "model",
                        content = out.reply,
                        usedTools = out.usedTools,
                        actions = out.actions
                    )
                },
                onFailure = { err ->
                    MimoAgentMessage(
                        role = "model",
                        content = "Maaf, terjadi kendala saat memproses permintaan: ${err.message ?: "Error tidak diketahui"}"
                    )
                }
            )
            updateSessionById(targetSessionId) { s ->
                s.copy(messages = s.messages + modelMsg)
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        // ── LEFT CHAT HISTORY SIDEBAR (Notion AI minimal style) ──
        AnimatedVisibility(visible = showSidebar) {
            Surface(
                color = LernspaceSurface,
                modifier = Modifier
                    .width(244.dp)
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
                                    .clickable { createAndSelectNewChat() }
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
                                        .background(if (isSelected) Color(0xFFEFF3F9) else Color.Transparent)
                                        .clickable { activeSessionId = session.id }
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

        // ── MAIN RIGHT CANVAS ──
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color.White)
                .imePadding()
        ) {
            if (!hasConversation) {
                // ── STATE 1: CLEAN HERO EMPTY STATE (matching Notion AI Screenshot 1) ──
                if (!showSidebar) {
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
                        .padding(horizontal = 28.dp, vertical = 20.dp),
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
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Mimo",
                                tint = AccentBlue,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "How can I help you today?",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceTextPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    // Signature Notion-style Composer Box
                    MimoComposerBox(
                        inputText = inputText,
                        onInputChange = { inputText = it },
                        autonomyMode = activeSession?.autonomyMode ?: MimoAutonomyMode.REVIEW_FOR_ME,
                        onSelectAutonomyMode = { mode ->
                            updateActiveSession { it.copy(autonomyMode = mode) }
                        },
                        isRunning = isRunning,
                        onSend = { sendPrompt(inputText) },
                        onQuickInsertPrompt = { snippet ->
                            inputText = if (inputText.isBlank()) snippet else "$inputText $snippet"
                        }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Minimal borderless action items below composer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MinimalStarterChip(
                            iconRes = R.drawable.ic_fn_planner,
                            label = "Schedule",
                            onClick = { sendPrompt("Susunkan jadwal belajar 3 hari ke depan yang tidak bentrok kelasku") }
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        MinimalStarterChip(
                            icon = Icons.Filled.Style,
                            label = "Flashcards",
                            onClick = { sendPrompt("Buatkan 8 flashcard dari catatan terakhirku") }
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        MinimalStarterChip(
                            iconRes = R.drawable.ic_fn_search,
                            label = "Find notes",
                            onClick = { sendPrompt("Cari ringkasan materi dan rumus penting di semua catatanku") }
                        )
                        Spacer(modifier = Modifier.width(18.dp))
                        MinimalStarterChip(
                            iconRes = R.drawable.ic_fn_document,
                            label = "Summarize",
                            onClick = { sendPrompt("Cek jadwal & tugas minggu ini lalu rapikan prioritasnya") }
                        )
                        Spacer(modifier = Modifier.width(18.dp))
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
                    // Ultra-minimal top breadcrumb bar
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
                                .padding(horizontal = 24.dp),
                            contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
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
                                                    applyingActionId = action.id
                                                    scope.launch {
                                                        val res = MimoAgentTools.executePendingAction(
                                                            context = context,
                                                            action = action,
                                                            onNavigate = onNavigate
                                                        )
                                                        applyingActionId = null
                                                        val updatedAction = res.fold(
                                                            onSuccess = { m ->
                                                                action.copy(status = AgentActionStatus.APPLIED, resultMessage = m)
                                                            },
                                                            onFailure = { e ->
                                                                action.copy(
                                                                    status = AgentActionStatus.FAILED,
                                                                    resultMessage = e.message ?: "Gagal"
                                                                )
                                                            }
                                                        )
                                                        updateSessionById(targetSessionId) { s ->
                                                            s.copy(
                                                                messages = s.messages.map { m ->
                                                                    if (m.id == msg.id) {
                                                                        m.copy(
                                                                            actions = m.actions.map { a ->
                                                                                if (a.id == action.id) updatedAction else a
                                                                            }
                                                                        )
                                                                    } else m
                                                                }
                                                            )
                                                        }
                                                    }
                                                },
                                                onCancel = {
                                                    val targetSessionId = activeSession?.id.orEmpty()
                                                    updateSessionById(targetSessionId) { s ->
                                                        s.copy(
                                                            messages = s.messages.map { m ->
                                                                if (m.id == msg.id) {
                                                                    m.copy(
                                                                        actions = m.actions.map { a ->
                                                                            if (a.id == action.id) a.copy(status = AgentActionStatus.CANCELLED) else a
                                                                        }
                                                                    )
                                                                } else m
                                                            }
                                                        )
                                                    }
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
                            .padding(start = 24.dp, end = 24.dp, bottom = 18.dp, top = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(modifier = Modifier.widthIn(max = 720.dp)) {
                            MimoComposerBox(
                                inputText = inputText,
                                onInputChange = { inputText = it },
                                autonomyMode = activeSession?.autonomyMode ?: MimoAutonomyMode.REVIEW_FOR_ME,
                                onSelectAutonomyMode = { mode ->
                                    updateActiveSession { it.copy(autonomyMode = mode) }
                                },
                                isRunning = isRunning,
                                onSend = { sendPrompt(inputText) },
                                onQuickInsertPrompt = { snippet ->
                                    inputText = if (inputText.isBlank()) snippet else "$inputText $snippet"
                                }
                            )
                        }
                    }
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
                        sessions = MimoAgentSessionStore.renameSession(context, target.id, renameInput)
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
                        val remaining = MimoAgentSessionStore.deleteSession(context, target.id)
                        if (remaining.isEmpty()) {
                            val fresh = MimoAgentSessionStore.createNewSession(
                                autonomyMode = activeSession?.autonomyMode ?: MimoAutonomyMode.REVIEW_FOR_ME
                            )
                            sessions = MimoAgentSessionStore.upsertSession(context, fresh)
                            activeSessionId = fresh.id
                        } else {
                            sessions = remaining
                            if (activeSessionId == target.id) {
                                activeSessionId = remaining.first().id
                            }
                        }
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
@Composable
private fun MimoComposerBox(
    inputText: String,
    onInputChange: (String) -> Unit,
    autonomyMode: MimoAutonomyMode,
    onSelectAutonomyMode: (MimoAutonomyMode) -> Unit,
    isRunning: Boolean,
    onSend: () -> Unit,
    onQuickInsertPrompt: (String) -> Unit
) {
    var showModeMenu by remember { mutableStateOf(false) }
    var showPlusMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = LernspaceSurfaceLow,
        border = BorderStroke(1.dp, LernspaceBorder),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 26.dp, max = 110.dp)
            ) {
                if (inputText.isEmpty()) {
                    Text(
                        text = "Ask Mimo AI",
                        fontSize = 14.sp,
                        color = LernspaceTextSecondary.copy(alpha = 0.75f)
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // "+" quick prompt templates menu
                    Box {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Template Cepat",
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
                            listOf(
                                "Susunkan jadwal belajar hari " to "Susun Jadwal Belajar",
                                "Tambahkan tugas " to "Tambah Tugas & Deadline",
                                "Buatkan 8 flashcard dari catatan " to "Buat Deck Flashcard",
                                "Cari di semua catatan tentang " to "Cari Lintas Catatan",
                                "Mulai Focus Session 25 menit untuk " to "Mulai Focus Session"
                            ).forEach { (prefix, label) ->
                                DropdownMenuItem(
                                    text = { Text(label, fontSize = 13.sp) },
                                    onClick = {
                                        showPlusMenu = false
                                        onQuickInsertPrompt(prefix)
                                    }
                                )
                            }
                        }
                    }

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
                                fontSize = 12.5.sp,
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
                                        Column {
                                            Text(
                                                text = mode.label,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSel) AccentBlue else LernspaceTextPrimary,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                text = mode.description,
                                                fontSize = 11.sp,
                                                color = LernspaceTextSecondary
                                            )
                                        }
                                    },
                                    trailingIcon = if (isSel) {
                                        { Icon(Icons.Filled.Check, null, tint = AccentBlue, modifier = Modifier.size(16.dp)) }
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

                // Circular up-arrow Send button
                val canSend = inputText.isNotBlank() && !isRunning
                Surface(
                    shape = CircleShape,
                    color = if (canSend) AccentBlue else LernspaceBorder,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canSend, onClick = onSend)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.ArrowUpward,
                            contentDescription = "Kirim",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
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
