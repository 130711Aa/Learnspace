package com.lernspace.app.ui.agent

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lernspace.app.core.ai.agent.AgentActionStatus
import com.lernspace.app.core.ai.agent.MimoAgentMessage
import com.lernspace.app.core.ai.agent.MimoAgentOrchestrator
import com.lernspace.app.core.ai.agent.MimoAgentSession
import com.lernspace.app.core.ai.agent.MimoAgentSessionStore
import com.lernspace.app.core.ai.agent.MimoAgentTools
import com.lernspace.app.core.ai.agent.MimoAutonomyMode
import com.lernspace.app.core.ai.agent.PendingAgentAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

sealed class MimoAttachedContext(val chipKey: String, val chipLabel: String) {
    data class NoteRef(
        val noteId: String,
        val title: String,
        val isDoc: Boolean
    ) : MimoAttachedContext(
        chipKey = "note:$noteId",
        chipLabel = if (isDoc) "@$title (.doc)" else "@$title"
    )

    data class DateRef(
        val isoDate: String,
        val label: String,
        val dayOffset: Int
    ) : MimoAttachedContext(
        chipKey = "date:$isoDate",
        chipLabel = "@$label"
    )

    data class SkillRef(
        val id: String,
        val label: String,
        val instruction: String
    ) : MimoAttachedContext(
        chipKey = "skill:$id",
        chipLabel = label
    )
}

/**
 * Application-lifetime controller for Mimo Agent.
 * Keeps agentic turns running in the background even when the floating panel is closed or user switches pages.
 */
object MimoAgentController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loaded = false

    var sessions by mutableStateOf<List<MimoAgentSession>>(emptyList())
        private set
    var activeSessionId by mutableStateOf("")
    var inputText by mutableStateOf("")
    var isRunning by mutableStateOf(false)
        private set
    var statusText by mutableStateOf("")
        private set
    var applyingActionId by mutableStateOf<String?>(null)
        private set
    var hasUnreadReply by mutableStateOf(false)

    val attachedContexts = mutableStateListOf<MimoAttachedContext>()

    val activeSession: MimoAgentSession?
        get() = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.firstOrNull()

    fun ensureLoaded(context: Context) {
        if (loaded && sessions.isNotEmpty()) return
        val appCtx = context.applicationContext
        val all = MimoAgentSessionStore.loadAll(appCtx).ifEmpty {
            val initial = MimoAgentSessionStore.createNewSession()
            MimoAgentSessionStore.upsertSession(appCtx, initial)
        }
        sessions = all
        if (activeSessionId.isBlank() || all.none { it.id == activeSessionId }) {
            activeSessionId = all.firstOrNull()?.id.orEmpty()
        }
        loaded = true
    }

    fun attachContext(item: MimoAttachedContext) {
        if (attachedContexts.none { it.chipKey == item.chipKey }) {
            attachedContexts.add(item)
        }
    }

    fun removeContext(chipKey: String) {
        attachedContexts.removeAll { it.chipKey == chipKey }
    }

    fun updateSessionById(
        context: Context,
        sessionId: String,
        transform: (MimoAgentSession) -> MimoAgentSession
    ) {
        val appCtx = context.applicationContext
        sessions = MimoAgentSessionStore.updateSessionById(appCtx, sessionId, transform)
        if (activeSessionId.isBlank()) {
            activeSessionId = sessionId
        }
    }

    fun updateActiveSession(
        context: Context,
        transform: (MimoAgentSession) -> MimoAgentSession
    ) {
        val id = activeSession?.id ?: return
        updateSessionById(context, id, transform)
    }

    fun createAndSelectNewChat(context: Context) {
        val appCtx = context.applicationContext
        val existingEmpty = sessions.firstOrNull { s -> s.messages.none { it.role == "user" } }
        if (existingEmpty != null) {
            activeSessionId = existingEmpty.id
            return
        }
        val created = MimoAgentSessionStore.createNewSession(
            autonomyMode = activeSession?.autonomyMode ?: MimoAutonomyMode.REVIEW_FOR_ME
        )
        sessions = MimoAgentSessionStore.upsertSession(appCtx, created)
        activeSessionId = created.id
    }

    fun renameSession(context: Context, sessionId: String, newTitle: String) {
        sessions = MimoAgentSessionStore.renameSession(context.applicationContext, sessionId, newTitle)
    }

    fun deleteSession(context: Context, sessionId: String) {
        val appCtx = context.applicationContext
        val remaining = MimoAgentSessionStore.deleteSession(appCtx, sessionId)
        if (remaining.isEmpty()) {
            val fresh = MimoAgentSessionStore.createNewSession(
                autonomyMode = activeSession?.autonomyMode ?: MimoAutonomyMode.REVIEW_FOR_ME
            )
            sessions = MimoAgentSessionStore.upsertSession(appCtx, fresh)
            activeSessionId = fresh.id
        } else {
            sessions = remaining
            if (activeSessionId == sessionId) {
                activeSessionId = remaining.first().id
            }
        }
    }

    fun sendPrompt(
        context: Context,
        rawPrompt: String,
        onNavigate: (String) -> Unit
    ) {
        ensureLoaded(context)
        val clean = rawPrompt.trim()
        val cur = activeSession ?: return
        val contextsSnapshot = attachedContexts.toList()
        if ((clean.isEmpty() && contextsSnapshot.isEmpty()) || isRunning) return

        val appCtx = context.applicationContext
        inputText = ""
        attachedContexts.clear()

        val displayPrompt = buildString {
            if (contextsSnapshot.isNotEmpty()) {
                append(contextsSnapshot.joinToString(" ") { it.chipLabel })
                if (clean.isNotEmpty()) append("\n")
            }
            append(clean)
        }.trim()

        val orchestratorPrompt = buildString {
            if (contextsSnapshot.isNotEmpty()) {
                append("[KONTEKS & SKILL AKTIF DARI USER]\n")
                contextsSnapshot.forEach { ctx ->
                    when (ctx) {
                        is MimoAttachedContext.NoteRef -> {
                            append("- Mention Catatan: judul=\"${ctx.title}\", noteId=\"${ctx.noteId}\", tipe=${if (ctx.isDoc) "Dokumen (.doc)" else "Catatan"}. Gunakan read_note_pages(noteId=\"${ctx.noteId}\") untuk membaca isinya atau update_doc_note jika user meminta mengedit.\n")
                        }
                        is MimoAttachedContext.DateRef -> {
                            append("- Mention Tanggal: ${ctx.label} (isoDate=${ctx.isoDate}, dayOffset=${ctx.dayOffset}). Panggil get_schedule_and_tasks untuk mengecek jadwal/tugas di tanggal tersebut atau menambahkan jadwal/tugas pada dayOffset=${ctx.dayOffset} / dueDateIso=${ctx.isoDate}.\n")
                        }
                        is MimoAttachedContext.SkillRef -> {
                            append("- Skill Aktif [${ctx.label}]: ${ctx.instruction}\n")
                        }
                    }
                }
                append("\n")
            }
            append(clean.ifEmpty { "Bantu aku sesuai konteks yang dilampirkan di atas." })
        }

        val autoTitle = if (cur.title == "Chat Baru" && cur.messages.none { it.role == "user" }) {
            val baseTitle = clean.ifEmpty { contextsSnapshot.firstOrNull()?.chipLabel ?: "Chat Baru" }
            baseTitle.take(30) + if (baseTitle.length > 30) "..." else ""
        } else {
            cur.title
        }

        val targetSessionId = cur.id
        val userMsg = MimoAgentMessage(role = "user", content = displayPrompt)
        val historyBefore = cur.messages
        updateSessionById(appCtx, targetSessionId) { s ->
            s.copy(title = autoTitle, messages = s.messages + userMsg)
        }

        isRunning = true
        statusText = "Mimo sedang menganalisis..."

        scope.launch {
            val res = MimoAgentOrchestrator.runTurn(
                context = appCtx,
                userPrompt = orchestratorPrompt,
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
            updateSessionById(appCtx, targetSessionId) { s ->
                s.copy(messages = s.messages + modelMsg)
            }
            if (!MimoOverlayState.isOpen) {
                hasUnreadReply = true
            }
        }
    }

    fun applyAction(
        context: Context,
        sessionId: String,
        messageId: String,
        action: PendingAgentAction,
        onNavigate: (String) -> Unit
    ) {
        if (applyingActionId != null) return
        val appCtx = context.applicationContext
        applyingActionId = action.id
        scope.launch {
            val res = MimoAgentTools.executePendingAction(
                context = appCtx,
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
            updateSessionById(appCtx, sessionId) { s ->
                s.copy(
                    messages = s.messages.map { m ->
                        if (m.id == messageId) {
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
    }

    fun cancelAction(
        context: Context,
        sessionId: String,
        messageId: String,
        actionId: String
    ) {
        updateSessionById(context.applicationContext, sessionId) { s ->
            s.copy(
                messages = s.messages.map { m ->
                    if (m.id == messageId) {
                        m.copy(
                            actions = m.actions.map { a ->
                                if (a.id == actionId) a.copy(status = AgentActionStatus.CANCELLED) else a
                            }
                        )
                    } else m
                }
            )
        }
    }
}
