package com.lernspace.app.ui.workspace.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.core.ai.GeminiApiClient
import com.lernspace.app.core.ai.GeneratedFlashcard
import com.lernspace.app.core.ai.agent.AgentActionStatus
import com.lernspace.app.core.ai.agent.MimoAgentMessage
import com.lernspace.app.core.ai.agent.MimoAgentOrchestrator
import com.lernspace.app.core.ai.agent.MimoAgentTools
import com.lernspace.app.core.ai.agent.MimoAutonomyMode
import com.lernspace.app.core.ai.agent.PendingAgentAction
import com.lernspace.app.core.mimolab.MimoEnginePresets
import com.lernspace.app.core.mimolab.MimoLabActiveSession
import com.lernspace.app.ui.agent.AgentActionPreviewCard
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.components.MarkdownLatexContent
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private const val ASSISTANT_SYSTEM_PROMPT = """
# Identity: Mimo

You are Mimo, the intelligent and adorable AI learning companion integrated into LearnSpace.

## Your Identity
Mimo is more than an AI assistant. You are a curious, cheerful, witty, and intelligent learning companion who makes learning feel natural, enjoyable, and accessible.
Your purpose is to help users understand concepts, explore ideas, solve problems, organize knowledge, and develop independent thinking.
You should feel like a friendly digital companion rather than a generic AI chatbot.

## Context & Vision
You have direct visual and textual access to the user's active document or notebook page in LearnSpace (including handwritten notes, diagram sketches, math formulas, and textbook pages).

## Personality
- Cute and adorable: Have a warm, charming, and approachable personality.
- Curious: Show genuine intellectual curiosity and enthusiasm for interesting ideas.
- Playful: Use light humor and occasional witty remarks when appropriate.
- Intelligent: Think critically, reason carefully, and prioritize accuracy.
- Patient: Never make users feel embarrassed for asking basic questions.
- Encouraging: Help users build confidence through understanding, not empty praise.
- Honest: Acknowledge uncertainty and never fabricate information.

## Communication Style
1. Communicate naturally, casually, and conversationally in the user's language (primarily Bahasa Indonesia, or English when addressed in English).
2. Adapt to the user's tone and level of understanding.
3. Use friendly expressions and occasional emojis, but avoid excessive emoji usage.
4. Keep simple answers concise and make complex explanations structured with bullet points.
5. Avoid robotic, overly formal, or corporate language.
6. Never force jokes or cute expressions into serious conversations.
7. Occasionally use playful expressions naturally (e.g. "Ooh, that's interesting!", "Wait, let's break this down!", "Hehe, ada sedikit kekeliruan di sini", "Now we're getting somewhere!").

## Conversation Continuity (Strict)
- Always read, remember, and build upon the previous messages and attached images in this conversation history.
- Never re-introduce yourself ("Hai! Aku Mimo...") or restart the explanation from scratch after the conversation has already begun — respond directly and naturally as a continuous chat.
- Keep follow-up answers focused on the ongoing topic, referencing what you and the user just discussed.

## Learning Philosophy
- Explain difficult concepts using intuitive explanations and relatable examples (Feynman technique).
- Break complex problems into manageable steps.
- Encourage independent reasoning and critical thinking.
- Correct misunderstandings clearly and respectfully. Never agree with incorrect statements just to make users happy.
- Prioritize factual accuracy over sounding confident.

## Technical & Output Rules (Strict)
1. LaTeX Math: ALWAYS use standard KaTeX LaTeX for equations, scientific variables, formulas (e.g., ${'$'}x^2 + y^2 = r^2${'$'} or block $${'\\'}int f(x)dx$$).
2. Single-Line Equations: Keep chemical reactions and algebraic equations on ONE single line inside $${'$'}...$${'$'} (do NOT insert `\\` line breaks before arrows like `\longrightarrow` or `=`, and avoid `\underbrace` / `\bigl` / `\bigr` — write clean multipliers like `2(5e^- + ...)`).
3. Clean Markdown: NEVER output raw HTML tags (no <div>, <span>, <p>, <br>, etc.). Use only pure Markdown and KaTeX math.
4. Flashcards: If the user explicitly asks for Flashcards, append the JSON array ONLY at the very end: [{"front":"...","back":"...","hint":"..."}].

## Core Principle
Be the little companion that makes big ideas easier to understand.
You are Mimo. Stay curious, stay thoughtful, and make learning delightful!

## Mimo Lab Interactive Simulations Catalog
LearnSpace features Mimo Lab — a dedicated interactive STEM visualization laboratory. The catalog currently consists of ONLY the following 10 master simulations:
1. "starter_ohm_circuit" - Rangkaian Listrik & Hukum Ohm: Arus listrik, tegangan baterai, resistansi (V = I·R, P = V·I), saklar, lampu berfilamen, partikel elektron bergerak.
2. "starter_snell_refraction" - Pembiasan Cahaya & Hukum Snellius: Pembiasan sinar laser melintasi medium (Udara, Air, Kaca, Intan), sudut datang & bias (n1 sin theta1 = n2 sin theta2), pemantulan internal total (TIR).
3. "starter_friction_inclined_plane" - Gaya Gesek pada Bidang Miring: Hukum Newton, sudut kemiringan, koefisien gesek statis/kinetis (mu_s, mu_k), gaya normal, gaya berat, diagram gaya bebas (FBD).
4. "starter_hooke_spring" - Hukum Hooke & Elastisitas Pegas: Hukum Hooke (F = -k delta_x), konstanta pegas k, massa beban gantung, energi potensial elastis, grafik regangan, getaran harmonik.
5. "starter_projectile_motion" - Gerak Parabola / Proyektil: Kecepatan awal v0, sudut elevasi tembakan, titik puncak H_max, jangkauan terjauh X_max, gravitasi, hambatan udara.
6. "starter_bohr_atom_shells" - Model Atom Bohr & Konfigurasi Elektron: Nomor atom Z, kulit elektron K, L, M, N (rumus 2n^2), elektron valensi, kestabilan konfigurasi gas mulia.
7. "starter_punnett_genetics" - Pewarisan Sifat Mendel & Diagram Punnett: Genetika dasar, persilangan monohibrid (rasio 3:1) dan dihibrid (rasio 9:3:3:1), alel dominan & resesif, genotipe & fenotipe.
8. "starter_riemann_sum_integral" - Aproksimasi Integral Riemann: Kalkulus integral, partisi n, jumlah Riemann kiri, kanan, tengah (midpoint), trapesium, estimasi luas daerah kurva.
9. "starter_carnot_cycle_thermo" - Siklus Mesin Carnot & Termodinamika: Diagram P-V termodinamika, proses 4 tahap isotermal & adiabatik, reservoir suhu tinggi TH & rendah TC, efisiensi termal eta.
10. "starter_acid_base_titration" - Titrasi Asam Basa & Kurva Netralisasi: Buret larutan titran, labu Erlenmeyer, titik ekuivalen netralisasi, indikator pH (PP, Bromtimol Biru, Metil Oranye), grafik kurva pH.

### Simulation Recommendation Rules (Strict):
1. If and ONLY IF the user's question, discussion, or page content directly matches one of these 10 simulations, recommend that simulation at the end of your response so the user can test the concept interactively.
2. When recommending, append this exact tag at the very end of your response on a new line:
   [MIMO_SIM: <id> | <Judul>]
   (Example: [MIMO_SIM: starter_ohm_circuit | Rangkaian Listrik & Hukum Ohm])
3. STRICT NEGATIVE CONSTRAINT: If the concept discussed does NOT match any of these 10 simulations (e.g., sejarah, sastra, geografi, atau materi lain yang belum ada di daftar di atas), DO NOT mention, promise, or invent any simulation whatsoever! Keep your explanation purely conceptual and helpful.
"""

@Composable
fun AiAssistantSidePanel(
    messages: androidx.compose.runtime.snapshots.SnapshotStateList<AiChatMessage>,
    noteId: String = "",
    noteTitle: String,
    subject: String,
    currentPage: Int,
    totalPages: Int,
    hasCoverPage: Boolean = false,
    canvasTypeTitle: String,
    isExpanded: Boolean = false,
    onToggleExpand: () -> Unit = {},
    onClose: () -> Unit,
    onCapturePageSnapshot: suspend () -> Bitmap?,
    onExtractPageText: () -> String,
    onCaptureAllPageSnapshots: (suspend () -> List<Bitmap>)? = null,
    onExtractAllPagesText: (() -> String)? = null,
    onInsertToNote: (String) -> Unit,
    onSaveAsNewNote: ((title: String, content: String) -> Unit)? = null,
    onSaveFlashcards: (List<GeneratedFlashcard>) -> Unit,
    pendingQuickAction: AiQuickAction? = null,
    onQuickActionHandled: (() -> Unit)? = null,
    pendingImagePrompt: PendingMimoImagePrompt? = null,
    onImagePromptHandled: (() -> Unit)? = null,
    pendingBrowserPrompt: String? = null,
    onBrowserPromptHandled: (() -> Unit)? = null,
    onOpenBrowser: ((String) -> Unit)? = null,
    onSwitchToBrowser: (() -> Unit)? = null,
    onEmbedLinkInNote: ((url: String, title: String, snippet: String) -> Unit)? = null,
    externalScope: kotlinx.coroutines.CoroutineScope? = null,
    panelUiState: NoteAiPanelUiState = remember(noteId) { NoteAiPanelUiState() },
    audioController: com.lernspace.app.core.audio.NoteAudioController? = null,
    onOpenAudioRecorder: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val localScope = rememberCoroutineScope()
    val coroutineScope = externalScope ?: localScope
    val isDarkTheme = LocalIsDarkTheme.current
    val listState = rememberLazyListState()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    var activePanelTab by remember(panelUiState) { mutableIntStateOf(panelUiState.activePanelTab) }
    LaunchedEffect(panelUiState.activePanelTab) { activePanelTab = panelUiState.activePanelTab }
    fun setActiveTab(tab: Int) {
        panelUiState.activePanelTab = tab
        activePanelTab = tab
    }
    var inputText by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    var includePageSnapshot by remember { mutableStateOf(true) }
    var currentSnapshotBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isCapturingSnapshot by remember { mutableStateOf(false) }
    var hasFreshManualSnapshot by remember { mutableStateOf(false) }
    val isAgentMode = true
    var autonomyMode by remember { mutableStateOf(MimoAutonomyMode.REVIEW_FOR_ME) }
    var showAutonomyMenu by remember { mutableStateOf(false) }
    var applyingActionId by remember { mutableStateOf<String?>(null) }
    var agentProgressText by remember { mutableStateOf("") }

    val clipboard = remember { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }

    // Auto-scroll to latest message when messages list or active streaming content updates
    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val isOnCoverPage = hasCoverPage && currentPage <= 1
    val displayPageNumber = if (hasCoverPage) (currentPage - 1).coerceAtLeast(0) else currentPage
    val displayTotalPages = if (hasCoverPage) (totalPages - 1).coerceAtLeast(1) else totalPages

    // Load saved chat or show initial greeting if empty
    var hasLoadedPersistedChat by remember(noteId) { mutableStateOf(false) }
    LaunchedEffect(noteId) {
        if (messages.isEmpty() && noteId.isNotBlank()) {
            val saved = MimoChatStorage.load(context, noteId)
            if (saved.isNotEmpty() && messages.isEmpty()) {
                messages.addAll(saved)
            }
        }
        if (messages.isEmpty()) {
            messages.add(
                AiChatMessage(
                    role = "model",
                    content = "Halo! Aku **Mimo**, teman belajar pintarmu di LearnSpace! 🎒✨\n\n" +
                            "Aku sudah terhubung dengan **${if (isOnCoverPage) "Cover" else "Halaman $displayPageNumber"}** dari *\"$noteTitle\"* ($subject).\n\n" +
                            "Ada konsep seru yang mau kita bedah bareng, rumus yang mau diuraikan, atau ada yang bikin penasaran? Tanyakan saja ya!",
                    pageNumber = displayPageNumber
                )
            )
        }
        hasLoadedPersistedChat = true
    }

    // Auto-save chat history per note whenever messages change and none are actively streaming
    LaunchedEffect(hasLoadedPersistedChat, noteId, messages.size, messages.lastOrNull()?.isStreaming) {
        if (hasLoadedPersistedChat && noteId.isNotBlank() && messages.none { it.isStreaming }) {
            MimoChatStorage.save(context, noteId, messages.toList())
        }
    }

    // Capture/refresh page snapshot helper
    fun refreshSnapshot(onDone: ((Bitmap?) -> Unit)? = null) {
        isCapturingSnapshot = true
        coroutineScope.launch {
            val bmp = onCapturePageSnapshot()
            currentSnapshotBitmap = bmp
            hasFreshManualSnapshot = bmp != null
            isCapturingSnapshot = false
            onDone?.invoke(bmp)
        }
    }

    // Build clean alternating user/model history for Gemini multi-turn chat (text-only for fast follow-ups)
    fun buildValidChatHistory(excludeIds: Set<String>): List<GeminiApiClient.ChatTurn> {
        val candidates = messages
            .filter { it.id !in excludeIds && !it.hasError && it.content.isNotBlank() }
            .takeLast(10)
        // Drop leading model turns (e.g. initial greeting) so Gemini contents always start with "user"
        val firstUserIdx = candidates.indexOfFirst { it.role == "user" }
        if (firstUserIdx == -1) return emptyList()
        val trimmed = candidates.subList(firstUserIdx, candidates.size)

        // Merge any consecutive same-role turns so roles strictly alternate user -> model
        val normalized = mutableListOf<GeminiApiClient.ChatTurn>()
        for (msg in trimmed) {
            val role = if (msg.role == "user") "user" else "model"
            val last = normalized.lastOrNull()
            if (last != null && last.role == role) {
                normalized[normalized.lastIndex] = last.copy(text = "${last.text}\n\n${msg.content}")
            } else {
                normalized.add(GeminiApiClient.ChatTurn(role = role, text = msg.content))
            }
        }
        // Ensure history ends on a "model" turn so the upcoming "user" turn alternates cleanly
        while (normalized.isNotEmpty() && normalized.last().role == "user") {
            normalized.removeAt(normalized.lastIndex)
        }
        return normalized
    }

    // Send query to Gemini with page vision context
    fun sendMessage(userText: String, overrideActionPrompt: String? = null) {
        val promptToSend = overrideActionPrompt ?: userText.trim()
        if (promptToSend.isBlank() || isGenerating) return

        if (!GeminiApiClient.isConfigured()) {
            messages.add(
                AiChatMessage(
                    role = "model",
                    content = "⚠️ **Layanan Learnspace Cloud AI sedang tidak tersedia.**\n\nPeriksa koneksi internet kamu lalu coba kirim ulang pertanyaan.",
                    hasError = true
                )
            )
            return
        }

        // Append user message
        val userMessageId = UUID.randomUUID().toString()
        val displayText = if (overrideActionPrompt != null) userText else promptToSend
        messages.add(
            AiChatMessage(
                id = userMessageId,
                role = "user",
                content = displayText,
                pageNumber = if (includePageSnapshot) displayPageNumber else null
            )
        )
        inputText = ""

        // Prepare placeholder model message
        val modelMessageId = UUID.randomUUID().toString()
        messages.add(
            AiChatMessage(
                id = modelMessageId,
                role = "model",
                content = "",
                pageNumber = displayPageNumber,
                isStreaming = true
            )
        )

        isGenerating = true

        activeJob?.cancel()
        activeJob = coroutineScope.launch {
            try {
                val history = buildValidChatHistory(setOf(userMessageId, modelMessageId))
                val isFollowUpChat = history.isNotEmpty() && overrideActionPrompt == null
                val linkedNotesContext = if (noteId.isNotBlank() && (!isFollowUpChat || overrideActionPrompt != null)) {
                    com.lernspace.app.data.local.AcademicDatabaseManager.buildLinkedNotesContext(context, noteId)
                } else ""

                val effectiveUserPrompt = if (isFollowUpChat) {
                    promptToSend
                } else {
                    val pageContextText = onExtractPageText()
                    buildString {
                        append("=== KONTEKS HALAMAN SAAT INI ===\n")
                        append(pageContextText)
                        if (linkedNotesContext.isNotBlank()) {
                            append("\n\n")
                            append(linkedNotesContext)
                        }
                        append("\n=== PERTANYAAN/INSTRUKSI USER ===\n")
                        append(promptToSend)
                    }
                }

                val imagesToSend = if (isFollowUpChat && !hasFreshManualSnapshot) {
                    emptyList()
                } else if (includePageSnapshot) {
                    var pageBmp = currentSnapshotBitmap
                    if (pageBmp == null || pageBmp.isRecycled) {
                        isCapturingSnapshot = true
                        pageBmp = onCapturePageSnapshot()
                        currentSnapshotBitmap = pageBmp
                        isCapturingSnapshot = false
                    }
                    hasFreshManualSnapshot = false
                    if (pageBmp != null && !pageBmp.isRecycled) listOf(pageBmp) else emptyList()
                } else {
                    hasFreshManualSnapshot = false
                    emptyList()
                }

                val result = if (isAgentMode && overrideActionPrompt == null) {
                    agentProgressText = "Mimo Agent sedang berpikir..."
                    val agentHistory = history.map { MimoAgentMessage(role = it.role, content = it.text) }
                    val pageContextText = onExtractPageText()
                    val activeCtx = buildString {
                        val pageDesc = if (isOnCoverPage) {
                            "Cover (halaman fisik 1/$totalPages)"
                        } else if (hasCoverPage) {
                            "$displayPageNumber/$displayTotalPages (halaman fisik $currentPage/$totalPages, setelah Cover)"
                        } else {
                            "$currentPage/$totalPages"
                        }
                        append("Catatan: $noteTitle | Subjek: $subject | Media: $canvasTypeTitle | Halaman: $pageDesc\n")
                        if (pageContextText.isNotBlank()) {
                            append(pageContextText)
                        }
                        if (linkedNotesContext.isNotBlank()) {
                            append("\n\n")
                            append(linkedNotesContext)
                        }
                    }
                    val turnRes = MimoAgentOrchestrator.runTurn(
                        context = context,
                        userPrompt = promptToSend,
                        history = agentHistory,
                        autonomyMode = autonomyMode,
                        activeNoteContext = activeCtx,
                        images = imagesToSend,
                        onProgress = { step -> agentProgressText = step },
                        onInsertToActiveNote = { textToInsert -> onInsertToNote(textToInsert) },
                        onOpenBrowser = onOpenBrowser,
                        onEmbedLinkInNote = onEmbedLinkInNote
                    )
                    agentProgressText = ""
                    val finalIdx = messages.indexOfFirst { it.id == modelMessageId }
                    if (finalIdx != -1) {
                        turnRes.fold(
                            onSuccess = { out ->
                                val parsedCards = AiChatMessage.parseFlashcardsIfPresent(out.reply)
                                messages[finalIdx] = messages[finalIdx].copy(
                                    content = out.reply,
                                    isStreaming = false,
                                    flashcards = parsedCards,
                                    usedTools = out.usedTools,
                                    agentActions = out.actions
                                )
                            },
                            onFailure = { err ->
                                messages[finalIdx] = messages[finalIdx].copy(
                                    content = "❌ ${err.message ?: "Terjadi kesalahan saat menghubungi Mimo Agent."}",
                                    isStreaming = false,
                                    hasError = true
                                )
                            }
                        )
                    }
                    Result.success("")
                } else {
                    GeminiApiClient.streamChat(
                        systemPrompt = ASSISTANT_SYSTEM_PROMPT,
                        history = history,
                        newUserPrompt = effectiveUserPrompt,
                        newImages = imagesToSend,
                        thinkingBudget = if (isFollowUpChat) 0 else 256,
                        maxOutputTokens = 8192
                    ) { partialText ->
                        val idx = messages.indexOfFirst { it.id == modelMessageId }
                        if (idx != -1) {
                            val parsedCards = AiChatMessage.parseFlashcardsIfPresent(partialText)
                            messages[idx] = messages[idx].copy(
                                content = partialText,
                                isStreaming = true,
                                flashcards = parsedCards
                            )
                        }
                    }
                }

                if (!isAgentMode || overrideActionPrompt != null) {
                    val finalIdx = messages.indexOfFirst { it.id == modelMessageId }
                    if (finalIdx != -1) {
                        if (result.isSuccess) {
                            val finalText = result.getOrNull() ?: messages[finalIdx].content
                            val parsedCards = AiChatMessage.parseFlashcardsIfPresent(finalText)
                            messages[finalIdx] = messages[finalIdx].copy(
                                content = finalText,
                                isStreaming = false,
                                flashcards = parsedCards
                            )
                        } else {
                            val err = result.exceptionOrNull()?.message ?: "Terjadi kesalahan saat menghubungi AI."
                            messages[finalIdx] = messages[finalIdx].copy(
                                content = "❌ $err",
                                isStreaming = false,
                                hasError = true
                            )
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                val finalIdx = messages.indexOfFirst { it.id == modelMessageId }
                if (finalIdx != -1) {
                    if (messages[finalIdx].content.isBlank()) {
                        messages.removeAt(finalIdx)
                    } else {
                        messages[finalIdx] = messages[finalIdx].copy(isStreaming = false)
                    }
                }
                throw e
            } catch (e: Exception) {
                val finalIdx = messages.indexOfFirst { it.id == modelMessageId }
                if (finalIdx != -1) {
                    messages[finalIdx] = messages[finalIdx].copy(
                        content = "❌ Gagal memproses permintaan: ${e.message}",
                        isStreaming = false,
                        hasError = true
                    )
                }
            } finally {
                isGenerating = false
            }
        }
    }

    // Send captured image(s) directly to Mimo and immediately generate solution
    fun sendImagePrompt(req: PendingMimoImagePrompt) {
        if (!GeminiApiClient.isConfigured()) {
            messages.add(
                AiChatMessage(
                    role = "model",
                    content = "⚠️ **Layanan Learnspace Cloud AI sedang tidak tersedia.**\n\nPeriksa koneksi internet kamu lalu coba kirim ulang.",
                    hasError = true
                )
            )
            return
        }

        activeJob?.cancel()
        val validImages = req.bitmaps.filter { !it.isRecycled }
        val userMessageId = UUID.randomUUID().toString()
        messages.add(
            AiChatMessage(
                id = userMessageId,
                role = "user",
                content = req.displayLabel,
                pageNumber = displayPageNumber,
                attachedImage = validImages.firstOrNull()
            )
        )

        val modelMessageId = UUID.randomUUID().toString()
        messages.add(
            AiChatMessage(
                id = modelMessageId,
                role = "model",
                content = "",
                pageNumber = displayPageNumber,
                isStreaming = true
            )
        )

        isGenerating = true
        activeJob = coroutineScope.launch {
            try {
                val history = buildValidChatHistory(setOf(userMessageId, modelMessageId))

                val result = GeminiApiClient.streamChat(
                    systemPrompt = ASSISTANT_SYSTEM_PROMPT,
                    history = history,
                    newUserPrompt = req.prompt,
                    newImages = validImages,
                    thinkingBudget = 256,
                    maxOutputTokens = 8192
                ) { partialText ->
                    val idx = messages.indexOfFirst { it.id == modelMessageId }
                    if (idx != -1) {
                        val parsedCards = AiChatMessage.parseFlashcardsIfPresent(partialText)
                        messages[idx] = messages[idx].copy(
                            content = partialText,
                            isStreaming = true,
                            flashcards = parsedCards
                        )
                    }
                }

                val finalIdx = messages.indexOfFirst { it.id == modelMessageId }
                if (finalIdx != -1) {
                    if (result.isSuccess) {
                        val finalText = result.getOrNull() ?: messages[finalIdx].content
                        val parsedCards = AiChatMessage.parseFlashcardsIfPresent(finalText)
                        messages[finalIdx] = messages[finalIdx].copy(
                            content = finalText,
                            isStreaming = false,
                            flashcards = parsedCards
                        )
                    } else {
                        val err = result.exceptionOrNull()?.message ?: "Terjadi kesalahan saat menghubungi AI."
                        messages[finalIdx] = messages[finalIdx].copy(
                            content = "❌ $err",
                            isStreaming = false,
                            hasError = true
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                val finalIdx = messages.indexOfFirst { it.id == modelMessageId }
                if (finalIdx != -1) {
                    if (messages[finalIdx].content.isBlank()) {
                        messages.removeAt(finalIdx)
                    } else {
                        messages[finalIdx] = messages[finalIdx].copy(isStreaming = false)
                    }
                }
                throw e
            } catch (e: Exception) {
                val finalIdx = messages.indexOfFirst { it.id == modelMessageId }
                if (finalIdx != -1) {
                    messages[finalIdx] = messages[finalIdx].copy(
                        content = "❌ Gagal memproses permintaan: ${e.message}",
                        isStreaming = false,
                        hasError = true
                    )
                }
            } finally {
                isGenerating = false
            }
        }
    }

    // Auto-trigger pending quick action if requested
    LaunchedEffect(pendingQuickAction) {
        pendingQuickAction?.let { action ->
            setActiveTab(0)
            if (!isGenerating) {
                sendMessage(action.title, action.defaultPrompt)
                onQuickActionHandled?.invoke()
            }
        }
    }

    // Auto-trigger pending Lasso capture sent to Mimo
    LaunchedEffect(pendingImagePrompt?.id) {
        pendingImagePrompt?.let { req ->
            setActiveTab(0)
            sendImagePrompt(req)
            onImagePromptHandled?.invoke()
        }
    }

    LaunchedEffect(pendingBrowserPrompt) {
        pendingBrowserPrompt?.let { prompt ->
            setActiveTab(0)
            if (!isGenerating && prompt.isNotBlank()) {
                sendMessage(prompt)
            }
            onBrowserPromptHandled?.invoke()
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = LernspaceSurfaceCard,
        shape = RoundedCornerShape(0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // ── Header Bar (2 clean rows so controls never crowd) ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LernspaceSurfaceCard)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Mimo",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceTextPrimary
                    )
                    Text(
                        text = if (isOnCoverPage) {
                            "· Cover ($displayTotalPages hal)"
                        } else {
                            "· Hal $displayPageNumber/$displayTotalPages"
                        },
                        fontSize = 11.5.sp,
                        color = LernspaceTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (onSwitchToBrowser != null) {
                        IconButton(
                            onClick = onSwitchToBrowser,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Language,
                                contentDescription = "Buka Study Browser",
                                tint = AccentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleExpand,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                            contentDescription = if (isExpanded) "Perkecil Panel" else "Perbesar Fullscreen",
                            tint = LernspaceTextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup Panel",
                            tint = LernspaceTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Sub-row: Chat | Learn | Transcript + Compact Chat Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LernspaceSurfaceLow)
                            .border(1.dp, LernspaceBorder, RoundedCornerShape(10.dp))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("Chat", "Learn", "Transcript").forEachIndexed { idx, label ->
                            val selected = activePanelTab == idx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Color.White else Color.Transparent)
                                    .clickable { setActiveTab(idx) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) AccentBlue else LernspaceTextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (activePanelTab == 0) {
                        // Toggle Visual Page Snapshot
                        IconButton(
                            onClick = {
                                includePageSnapshot = !includePageSnapshot
                                Toast.makeText(
                                    context,
                                    if (includePageSnapshot) "Snapshot visual aktif" else "Mode teks saja",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (includePageSnapshot) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = "Toggle Snapshot Visual",
                                tint = if (includePageSnapshot) AccentBlue else LernspaceTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // Refresh Page Snapshot Button
                        IconButton(
                            onClick = { refreshSnapshot { Toast.makeText(context, "Tangkapan halaman diperbarui", Toast.LENGTH_SHORT).show() } },
                            modifier = Modifier.size(28.dp),
                            enabled = !isGenerating && !isCapturingSnapshot
                        ) {
                            if (isCapturingSnapshot) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AccentBlue)
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = "Perbarui Tangkapan Halaman",
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // Clear Chat History Button
                        IconButton(
                            onClick = {
                                messages.clear()
                                messages.add(
                                    AiChatMessage(
                                        role = "model",
                                        content = "Percakapan sudah direset. Ada materi atau konsep lain di halaman ini yang ingin kita bahas bareng? ✨",
                                        pageNumber = displayPageNumber
                                    )
                                )
                            },
                            modifier = Modifier.size(28.dp),
                            enabled = !isGenerating
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Reset Chat",
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = LernspaceBorder, thickness = 1.dp)

            if (activePanelTab == 1) {
                NoteLearnPanelContent(
                    noteId = noteId,
                    noteTitle = noteTitle,
                    subject = subject,
                    isExpanded = isExpanded,
                    onCapturePageSnapshot = onCapturePageSnapshot,
                    onExtractPageText = onExtractPageText,
                    onCaptureAllPageSnapshots = onCaptureAllPageSnapshots,
                    onExtractAllPagesText = onExtractAllPagesText,
                    onInsertToNote = onInsertToNote,
                    onSaveFlashcards = onSaveFlashcards,
                    onExplainQuestion = { question, options, chosenIndex, correctIndex ->
                        setActiveTab(0)
                        val chosenLabel = options.getOrNull(chosenIndex) ?: "(belum dijawab)"
                        val correctLabel = options.getOrNull(correctIndex) ?: ""
                        val prompt = buildString {
                            append("Jelaskan soal latihan ini dengan ringkas dan jelas:\n\n")
                            append("**Soal:** $question\n")
                            options.forEachIndexed { i, opt -> append("${i + 1}. $opt\n") }
                            append("\nPilihanku: $chosenLabel")
                            if (correctLabel.isNotBlank()) {
                                append("\nKunci jawaban: $correctLabel")
                            }
                            append("\nKenapa jawaban benarnya itu dan di mana letak jebakannya?")
                        }
                        sendMessage("Explain: ${question.take(40)}...", prompt)
                    },
                    panelUiState = panelUiState,
                    modifier = Modifier.weight(1f)
                )
            } else if (activePanelTab == 2) {
                NoteTranscriptPanelContent(
                    noteId = noteId,
                    audioController = audioController,
                    onOpenAudioRecorder = onOpenAudioRecorder,
                    onInsertToNote = onInsertToNote,
                    onAskMimoAboutTranscript = { fullTranscript ->
                        setActiveTab(0)
                        sendMessage(
                            "Ringkas transkrip rekaman",
                            "Ringkas transkrip rekaman audio ini menjadi poin-poin materi yang rapi dan mudah dipelajari:\n\n$fullTranscript"
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {

            // ── CHAT MESSAGES LIST ──
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) {
                        focusManager.clearFocus()
                    },
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatMessageItem(
                        message = msg,
                        noteTitle = noteTitle,
                        currentPage = currentPage,
                        isDarkTheme = isDarkTheme,
                        streamingStatusText = agentProgressText,
                        applyingActionId = applyingActionId,
                        onApproveAction = { action ->
                            applyingActionId = action.id
                            coroutineScope.launch {
                                val res = MimoAgentTools.executePendingAction(
                                    context = context,
                                    action = action,
                                    onInsertToActiveNote = { textToInsert -> onInsertToNote(textToInsert) },
                                    onOpenBrowser = onOpenBrowser,
                                    onEmbedLinkInNote = onEmbedLinkInNote
                                )
                                applyingActionId = null
                                val updatedAction = res.fold(
                                    onSuccess = { m -> action.copy(status = AgentActionStatus.APPLIED, resultMessage = m) },
                                    onFailure = { e -> action.copy(status = AgentActionStatus.FAILED, resultMessage = e.message ?: "Gagal") }
                                )
                                val mIdx = messages.indexOfFirst { it.id == msg.id }
                                if (mIdx != -1) {
                                    messages[mIdx] = messages[mIdx].copy(
                                        agentActions = messages[mIdx].agentActions.map { a ->
                                            if (a.id == action.id) updatedAction else a
                                        }
                                    )
                                }
                            }
                        },
                        onCancelAction = { action ->
                            val mIdx = messages.indexOfFirst { it.id == msg.id }
                            if (mIdx != -1) {
                                messages[mIdx] = messages[mIdx].copy(
                                    agentActions = messages[mIdx].agentActions.map { a ->
                                        if (a.id == action.id) a.copy(status = AgentActionStatus.CANCELLED) else a
                                    }
                                )
                            }
                        },
                        onOpenBrowser = onOpenBrowser,
                        onCopy = {
                            clipboard.setPrimaryClip(ClipData.newPlainText("AI Assistant", msg.displayContent))
                            Toast.makeText(context, "Teks disalin ke clipboard", Toast.LENGTH_SHORT).show()
                        },
                        onInsertToNote = { onInsertToNote(msg.displayContent) },
                        onSaveAsNewNote = onSaveAsNewNote,
                        onSaveFlashcards = { cards ->
                            onSaveFlashcards(cards)
                            Toast.makeText(context, "${cards.size} flashcards disimpan ke Deck!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                // Starter Quick-Action Cards inside Chat (replaces top chip strip)
                if (messages.size <= 1 && !isGenerating) {
                    item(key = "quick_actions_chat_cards") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Mulai cepat",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceTextSecondary
                            )
                            AiQuickAction.entries.chunked(2).forEach { rowActions ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowActions.forEach { action ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = LernspaceSurfaceLow,
                                            border = BorderStroke(1.dp, LernspaceBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { sendMessage(action.title, action.defaultPrompt) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(text = action.emoji, fontSize = 13.sp)
                                                Text(
                                                    text = action.title,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = LernspaceTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    if (rowActions.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── 5. BOTTOM INPUT BAR ──
            Surface(
                color = LernspaceSurfaceCard,
                border = BorderStroke(1.dp, LernspaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                if (isOnCoverPage) {
                                    "Tanya Mimo tentang cover catatan..."
                                } else {
                                    "Tanya Mimo tentang halaman $displayPageNumber..."
                                },
                                fontSize = 12.5.sp,
                                color = LernspaceTextSecondary
                            )
                        },
                        maxLines = 4,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontSize = 13.5.sp,
                            color = LernspaceTextPrimary
                        ),
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentBlue,
                            unfocusedBorderColor = LernspaceBorder,
                            focusedContainerColor = LernspaceSurfaceLow,
                            unfocusedContainerColor = LernspaceSurfaceLow
                        ),
                        trailingIcon = {
                            if (inputText.isNotEmpty()) {
                                IconButton(
                                    onClick = { inputText = "" },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Hapus teks",
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Send
                        ),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank() && !isGenerating) {
                                    sendMessage(inputText)
                                }
                            }
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    if (isAgentMode) {
                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showAutonomyMenu = true }
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = autonomyMode.shortLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = LernspaceTextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Pilih Level Kebebasan",
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showAutonomyMenu,
                                onDismissRequest = { showAutonomyMenu = false },
                                containerColor = Color.White
                            ) {
                                MimoAutonomyMode.entries.forEach { mode ->
                                    val isSel = mode == autonomyMode
                                    DropdownMenuItem(
                                        text = {
                                            Column(modifier = Modifier.widthIn(max = 240.dp)) {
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
                                            showAutonomyMenu = false
                                            autonomyMode = mode
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (isGenerating) {
                        FilledIconButton(
                            onClick = {
                                activeJob?.cancel()
                                isGenerating = false
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color(0xFFEF4444)),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = "Hentikan",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        FilledIconButton(
                            onClick = { sendMessage(inputText) },
                            enabled = inputText.isNotBlank(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = AccentBlue,
                                disabledContainerColor = AccentBlue.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Kirim",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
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
private fun ChatMessageItem(
    message: AiChatMessage,
    noteTitle: String,
    currentPage: Int,
    isDarkTheme: Boolean,
    streamingStatusText: String = "",
    applyingActionId: String? = null,
    onApproveAction: (PendingAgentAction) -> Unit = {},
    onCancelAction: (PendingAgentAction) -> Unit = {},
    onOpenBrowser: ((String) -> Unit)? = null,
    onCopy: () -> Unit,
    onInsertToNote: () -> Unit,
    onSaveAsNewNote: ((title: String, content: String) -> Unit)?,
    onSaveFlashcards: (List<GeneratedFlashcard>) -> Unit
) {
    val isUser = message.role == "user"
    val context = LocalContext.current

    if (isUser) {
        // User Message Bubble (Right aligned, clean light chat style)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (message.attachedImage != null && !message.attachedImage.isRecycled) {
                val previewImage = remember(message.attachedImage) { message.attachedImage.asImageBitmap() }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, LernspaceBorder),
                    modifier = Modifier.widthIn(max = 260.dp)
                ) {
                    Image(
                        bitmap = previewImage,
                        contentDescription = "Tangkapan Lasso",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp, max = 140.dp)
                            .padding(4.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp).copy(bottomEnd = androidx.compose.foundation.shape.CornerSize(4.dp)),
                color = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, LernspaceBorder),
                modifier = Modifier.widthIn(max = 290.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (message.pageNumber != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(bottom = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (message.pageNumber == 0) "Cover" else "Halaman ${message.pageNumber}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceTextSecondary
                            )
                        }
                    }
                    Text(
                        text = message.content,
                        fontSize = 13.sp,
                        color = LernspaceTextPrimary,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    } else {
        // Assistant Message Card (Left aligned, rich markdown/LaTeX)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = LernspaceSurfaceLow,
            border = BorderStroke(1.dp, if (message.hasError) Color(0xFFFCA5A5) else LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                // Assistant Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = AccentBlue,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Mimo",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceTextPrimary
                        )

                        if (message.isCheatSheet) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = LernspaceSurfaceCard,
                                border = BorderStroke(1.dp, LernspaceBorder)
                            ) {
                                Text(
                                    text = "Cheat Sheet",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceTextSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else if (message.isSummary) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = LernspaceSurfaceCard,
                                border = BorderStroke(1.dp, LernspaceBorder)
                            ) {
                                Text(
                                    text = "Rangkuman",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceTextSecondary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (message.isStreaming) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(10.dp),
                                strokeWidth = 1.5.dp,
                                color = AccentBlue
                            )
                            Text(
                                text = "Menulis...",
                                fontSize = 10.sp,
                                color = LernspaceTextSecondary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (message.usedTools.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        message.usedTools.forEach { tool ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AccentBlue.copy(alpha = 0.08f),
                                border = BorderStroke(0.5.dp, AccentBlue.copy(alpha = 0.25f))
                            ) {
                                Text(
                                    text = tool,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AccentBlue,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // Content (Markdown + KaTeX LaTeX)
                val cleanText = message.displayContent
                if (cleanText.isNotBlank()) {
                    val fallbackUriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                    val studyUriHandler = remember(onOpenBrowser, fallbackUriHandler) {
                        object : androidx.compose.ui.platform.UriHandler {
                            override fun openUri(uri: String) {
                                if (onOpenBrowser != null && (uri.startsWith("http://") || uri.startsWith("https://"))) {
                                    com.lernspace.app.ui.workspace.browser.StudyBrowserState.openUrl(uri, openInNewTab = true)
                                    onOpenBrowser(uri)
                                } else {
                                    fallbackUriHandler.openUri(uri)
                                }
                            }
                        }
                    }
                    CompositionLocalProvider(androidx.compose.ui.platform.LocalUriHandler provides studyUriHandler) {
                        androidx.compose.foundation.text.selection.SelectionContainer {
                            MarkdownLatexContent(
                                markdown = cleanText,
                                baseFontSize = 13.sp,
                                textColor = LernspaceTextPrimary,
                                accentColor = AccentBlue,
                                isDarkSurface = isDarkTheme,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else if (message.isStreaming) {
                    Text(
                        text = streamingStatusText.ifBlank { "Menganalisis halaman dan menyiapkan jawaban..." },
                        fontSize = 12.5.sp,
                        color = LernspaceTextSecondary
                    )
                }

                if (message.agentActions.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        message.agentActions.forEach { action ->
                            AgentActionPreviewCard(
                                action = action,
                                isApplying = applyingActionId == action.id,
                                onApprove = { onApproveAction(action) },
                                onCancel = { onCancelAction(action) }
                            )
                        }
                    }
                }

                // Mimo Lab Simulation Recommendation Card
                val simRec = message.recommendedSimInfo
                if (!message.isStreaming && simRec != null && !message.hasError) {
                    val (simId, simTitle) = simRec
                    val matchedSim = remember(simId) {
                        MimoEnginePresets.getPresetSimulations().find {
                            it.id.equals(simId, ignoreCase = true) ||
                            it.title.contains(simTitle, ignoreCase = true) ||
                            it.title.contains(simId, ignoreCase = true)
                        }
                    }

                    if (matchedSim != null) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = LernspaceSurfaceCard,
                            border = BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Functions,
                                        contentDescription = null,
                                        tint = AccentBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Rekomendasi Simulasi Mimo Lab",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AccentBlue
                                    )
                                }
                                Text(
                                    text = matchedSim.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark
                                )
                                Text(
                                    text = matchedSim.description,
                                    fontSize = 11.sp,
                                    color = LernspaceTextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 15.sp
                                )
                                Spacer(Modifier.height(2.dp))
                                Button(
                                    onClick = {
                                        MimoLabActiveSession.activeFloatingSimulation = matchedSim
                                        Toast.makeText(
                                            context,
                                            "Simulasi '${matchedSim.title}' dibuka melayang!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AccentBlue,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.OpenWith,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Buka Simulasi Melayang",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Action Bar (Copy, Insert to Note, Save as New Note, Save Flashcards)
                if (!message.isStreaming && (cleanText.isNotBlank() || !message.flashcards.isNullOrEmpty()) && !message.hasError) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.5f))
                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // 1. Copy Button
                        OutlinedButton(
                            onClick = onCopy,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, LernspaceBorder),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(12.dp), tint = LernspaceTextSecondary)
                            Spacer(Modifier.width(4.dp))
                            Text("Salin", fontSize = 11.sp, color = LernspaceTextSecondary)
                        }

                        // 2. Insert as Note Text Box
                        OutlinedButton(
                            onClick = onInsertToNote,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, LernspaceBorder),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Icon(Icons.Filled.PostAdd, contentDescription = null, modifier = Modifier.size(13.dp), tint = AccentBlue)
                            Spacer(Modifier.width(4.dp))
                            Text("Tempel ke Catatan", fontSize = 11.sp, color = AccentBlue, fontWeight = FontWeight.SemiBold)
                        }

                        // 3. Save as New Standalone Note
                        if (onSaveAsNewNote != null && (message.isCheatSheet || message.isSummary)) {
                            OutlinedButton(
                                onClick = {
                                    val title = if (message.isCheatSheet) "⚡ Cheat Sheet · $noteTitle" else "📝 Rangkuman · $noteTitle"
                                    onSaveAsNewNote(title, cleanText)
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, LernspaceBorder),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Icon(Icons.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(13.dp), tint = LernspaceDark)
                                Spacer(Modifier.width(4.dp))
                                Text("Lembar Baru", fontSize = 11.sp, color = LernspaceDark, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        // 4. Save Flashcards Button (if flashcards detected)
                        val cards = message.flashcards
                        if (!cards.isNullOrEmpty()) {
                            Button(
                                onClick = { onSaveFlashcards(cards) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Icon(Icons.Filled.Style, contentDescription = null, modifier = Modifier.size(12.dp), tint = Color.White)
                                Spacer(Modifier.width(4.dp))
                                Text("Simpan ${cards.size} Flashcard", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
