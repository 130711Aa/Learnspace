package com.lernspace.app.ui.workspace.ai

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.core.ai.GeminiApiClient
import com.lernspace.app.core.ai.GeneratedFlashcard
import com.lernspace.app.core.ai.GeneratedQuizQuestion
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.components.MarkdownLatexContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class NoteLearnScreenMode {
    LANDING,
    SUMMARY_FULL,
    STUDY
}

enum class NoteStudyMode(val label: String) {
    PRACTICE("Practice"),
    MEMORIZE("Memorize"),
    TEST("Test")
}

private enum class QuizFilter(val label: String) {
    ALL("All"),
    CORRECT("Correct"),
    INCORRECT("Incorrect"),
    SKIPPED("Skipped")
}

private enum class FlashcardFilter(val label: String) {
    ALL("All"),
    AGAIN("Again"),
    HARD("Hard"),
    GOOD("Good"),
    EASY("Easy")
}

private val LearnCorrectGreen = Color(0xFF10B981)
private val LearnWrongRed = Color(0xFFEF4444)
private val LearnReviewAmber = Color(0xFFF59E0B)

@Stable
class NoteAiPanelUiState(
    initialTab: Int = 0,
    initialScreenMode: NoteLearnScreenMode = NoteLearnScreenMode.LANDING,
    initialStudyMode: NoteStudyMode = NoteStudyMode.PRACTICE
) {
    var activePanelTab by mutableIntStateOf(initialTab) // 0 = Chat, 1 = Learn
    var screenMode by mutableStateOf(initialScreenMode)
    var studyMode by mutableStateOf(initialStudyMode)
    var currentQuizIndex by mutableIntStateOf(0)
    var currentCardIndex by mutableIntStateOf(0)
}

@Composable
fun NoteLearnPanelContent(
    noteId: String,
    noteTitle: String,
    subject: String,
    isExpanded: Boolean,
    onCapturePageSnapshot: suspend () -> Bitmap?,
    onExtractPageText: () -> String,
    onCaptureAllPageSnapshots: (suspend () -> List<Bitmap>)? = null,
    onExtractAllPagesText: (() -> String)? = null,
    onInsertToNote: (String) -> Unit,
    onSaveFlashcards: (List<GeneratedFlashcard>) -> Unit,
    onExplainQuestion: (question: String, options: List<String>, chosenIndex: Int, correctIndex: Int) -> Unit,
    panelUiState: NoteAiPanelUiState = remember(noteId) { NoteAiPanelUiState() },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var session by remember(noteId) { mutableStateOf(NoteLearnSessionStore.load(context, noteId)) }
    var screenMode by remember(panelUiState) {
        mutableStateOf(panelUiState.screenMode)
    }
    LaunchedEffect(panelUiState.screenMode) { screenMode = panelUiState.screenMode }
    fun setScreenMode(mode: NoteLearnScreenMode) {
        panelUiState.screenMode = mode
        screenMode = mode
    }

    var studyMode by remember(panelUiState) {
        mutableStateOf(panelUiState.studyMode)
    }
    LaunchedEffect(panelUiState.studyMode) { studyMode = panelUiState.studyMode }
    fun setStudyMode(mode: NoteStudyMode) {
        panelUiState.studyMode = mode
        studyMode = mode
    }

    var isGenerating by remember { mutableStateOf(false) }
    var generationError by remember { mutableStateOf<String?>(null) }

    var currentQuizIndex by remember(panelUiState) { mutableIntStateOf(panelUiState.currentQuizIndex) }
    fun setQuizIndex(idx: Int) {
        panelUiState.currentQuizIndex = idx
        currentQuizIndex = idx
    }

    var currentCardIndex by remember(panelUiState) { mutableIntStateOf(panelUiState.currentCardIndex) }
    fun setCardIndex(idx: Int) {
        panelUiState.currentCardIndex = idx
        currentCardIndex = idx
    }
    var quizFilter by remember { mutableStateOf(QuizFilter.ALL) }
    var cardFilter by remember { mutableStateOf(FlashcardFilter.ALL) }

    fun updateSession(transform: (NoteLearnSessionData) -> NoteLearnSessionData) {
        val updated = transform(session)
        session = updated
        NoteLearnSessionStore.save(context, updated)
    }

    fun generateStudySuite() {
        if (isGenerating) return
        isGenerating = true
        generationError = null
        scope.launch {
            try {
                val extractedText = (onExtractAllPagesText?.invoke() ?: onExtractPageText()).trim()
                val snapshots = (onCaptureAllPageSnapshots?.invoke() ?: listOfNotNull(onCapturePageSnapshot()))
                    .filter { !it.isRecycled }

                if (extractedText.length < 15 && snapshots.isEmpty()) {
                    generationError = "Catatan di halaman ini masih kosong untuk dibuatkan Summary & Practice."
                    isGenerating = false
                    return@launch
                }

                val topicName = noteTitle.ifBlank { subject.ifBlank { "Catatan Belajar" } }
                val res = GeminiApiClient.streamNoteLearnSuite(
                    topicTitle = topicName,
                    sourceText = extractedText,
                    imageBitmaps = snapshots,
                    maxQuestions = 8,
                    maxCards = 8
                ) { partialSuite ->
                    if (partialSuite.summaryBullets.isNotEmpty() ||
                        partialSuite.summaryFullMarkdown.isNotBlank() ||
                        partialSuite.questions.isNotEmpty() ||
                        partialSuite.cards.isNotEmpty()
                    ) {
                        session = NoteLearnSessionData(
                            noteId = noteId,
                            summaryTitle = partialSuite.summaryTitle,
                            summaryBullets = partialSuite.summaryBullets,
                            summaryFullMarkdown = partialSuite.summaryFullMarkdown,
                            quizQuestions = partialSuite.questions,
                            flashcards = partialSuite.cards
                        )
                    }
                }

                res.onSuccess { suite ->
                    if (suite.summaryBullets.isEmpty() && suite.summaryFullMarkdown.isBlank() && suite.questions.isEmpty() && suite.cards.isEmpty()) {
                        generationError = "AI gagal membuat materi belajar. Coba lagi ya."
                    } else {
                        updateSession {
                            NoteLearnSessionData(
                                noteId = noteId,
                                summaryTitle = suite.summaryTitle,
                                summaryBullets = suite.summaryBullets,
                                summaryFullMarkdown = suite.summaryFullMarkdown,
                                quizQuestions = suite.questions,
                                flashcards = suite.cards
                            )
                        }
                        setQuizIndex(0)
                        setCardIndex(0)
                    }
                }.onFailure { err ->
                    generationError = err.message ?: "Gagal menghubungi Learnspace AI."
                }
            } catch (e: Exception) {
                generationError = e.message ?: "Gagal menghubungi Learnspace AI."
            } finally {
                isGenerating = false
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LernspaceSurface)
    ) {
        AnimatedContent(
            targetState = screenMode,
            transitionSpec = {
                val isForward = targetState != NoteLearnScreenMode.LANDING
                if (isForward) {
                    (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 4 } +
                        fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 5 } +
                            fadeOut(tween(150)))
                } else {
                    (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 4 } +
                        fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 5 } +
                            fadeOut(tween(150)))
                }
            },
            label = "learnScreenTransition",
            modifier = Modifier.fillMaxSize()
        ) { targetScreen ->
            when (targetScreen) {
                NoteLearnScreenMode.LANDING -> {
                    LearnLandingView(
                        session = session,
                        isGenerating = isGenerating,
                        error = generationError,
                        onGenerate = { generateStudySuite() },
                        onOpenSummary = { setScreenMode(NoteLearnScreenMode.SUMMARY_FULL) },
                        onOpenStudy = { mode ->
                            setStudyMode(mode)
                            setScreenMode(NoteLearnScreenMode.STUDY)
                        },
                        onSelectPreviewAnswer = { qIdx, optIdx ->
                            updateSession {
                                it.copy(practiceAnswers = it.practiceAnswers + (qIdx to optIdx))
                            }
                        }
                    )
                }

                NoteLearnScreenMode.SUMMARY_FULL -> {
                    LearnFullSummaryView(
                        session = session,
                        onBack = { setScreenMode(NoteLearnScreenMode.LANDING) },
                        onInsertToNote = {
                            onInsertToNote(session.summaryFullMarkdown)
                        },
                        onRegenerate = {
                            setScreenMode(NoteLearnScreenMode.LANDING)
                            generateStudySuite()
                        }
                    )
                }

                NoteLearnScreenMode.STUDY -> {
                    LearnStudyView(
                        session = session,
                        studyMode = studyMode,
                        isExpanded = isExpanded,
                        currentQuizIndex = currentQuizIndex,
                        currentCardIndex = currentCardIndex,
                        quizFilter = quizFilter,
                        cardFilter = cardFilter,
                        onBack = { setScreenMode(NoteLearnScreenMode.LANDING) },
                        onChangeStudyMode = { setStudyMode(it) },
                        onSelectQuizIndex = { setQuizIndex(it) },
                        onSelectCardIndex = { setCardIndex(it) },
                        onChangeQuizFilter = { quizFilter = it },
                        onChangeCardFilter = { cardFilter = it },
                        onAnswerPractice = { qIdx, optIdx ->
                            updateSession {
                                if (it.practiceAnswers.containsKey(qIdx)) it
                                else it.copy(practiceAnswers = it.practiceAnswers + (qIdx to optIdx))
                            }
                        },
                        onAnswerTest = { qIdx, optIdx ->
                            updateSession {
                                if (it.testSubmitted) it
                                else it.copy(testAnswers = it.testAnswers + (qIdx to optIdx))
                            }
                        },
                        onSubmitTest = {
                            updateSession { it.copy(testSubmitted = true) }
                        },
                        onResetTest = {
                            updateSession { it.copy(testAnswers = emptyMap(), testSubmitted = false) }
                            setQuizIndex(0)
                        },
                        onRateFlashcard = { cardIdx, rating ->
                            updateSession {
                                it.copy(flashcardRatings = it.flashcardRatings + (cardIdx to rating))
                            }
                            if (cardIdx < session.flashcards.lastIndex) {
                                setCardIndex(cardIdx + 1)
                            } else {
                                Toast.makeText(context, "Semua flashcard selesai direview!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onExplainQuestion = onExplainQuestion
                    )
                }
            }
        }
    }
}

@Composable
private fun LearnLandingView(
    session: NoteLearnSessionData,
    isGenerating: Boolean,
    error: String?,
    onGenerate: () -> Unit,
    onOpenSummary: () -> Unit,
    onOpenStudy: (NoteStudyMode) -> Unit,
    onSelectPreviewAnswer: (Int, Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!session.hasContent) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LernspaceSurfaceCard,
                border = BorderStroke(1.dp, LernspaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEFF6FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = AccentBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = "Learn dari Catatan Ini",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceTextPrimary
                    )
                    Text(
                        text = "Buat ringkasan otomatis, latihan soal (Practice), Flashcards (Memorize), dan simulasi Test langsung dari halaman ini. Hasilnya tersimpan otomatis.",
                        fontSize = 12.5.sp,
                        color = LernspaceTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (error != null) {
                        Text(
                            text = error,
                            fontSize = 12.sp,
                            color = LearnWrongRed,
                            textAlign = TextAlign.Center
                        )
                    }
                    Button(
                        onClick = onGenerate,
                        enabled = !isGenerating,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Menyiapkan Summary & Practice...", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Generate Summary & Practice", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            return@Column
        }

        // ── 1. SUMMARY PREVIEW CARD ──
        if (isGenerating) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFEFF6FF),
                border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentBlue)
                    Text(
                        text = "Memperbarui Summary & Practice dari semua halaman...",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentBlue
                    )
                }
            }
        }
        if (error != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = LearnWrongRed.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, LearnWrongRed.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = error,
                    fontSize = 12.sp,
                    color = LearnWrongRed,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenSummary)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFEFF6FF))
                            .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "SUMMARY",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AccentBlue,
                            letterSpacing = 0.6.sp
                        )
                    }
                    if (isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AccentBlue)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Regenerate",
                            tint = LernspaceTextSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable(onClick = onGenerate)
                        )
                    }
                }

                Text(
                    text = session.summaryTitle.ifBlank { "Ringkasan Catatan" },
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = LernspaceTextPrimary
                )

                session.summaryBullets.take(4).forEach { bullet ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text("•", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
                        MarkdownLatexContent(
                            markdown = bullet,
                            baseFontSize = 13.sp,
                            textColor = LernspaceTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(
                    text = "See more",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentBlue,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }

        // ── 2. TEST / PRACTICE PREVIEW CARD ──
        if (session.quizQuestions.isNotEmpty()) {
            val previewQ = session.quizQuestions.first()
            val previewSelected = session.practiceAnswers[0]
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = LernspaceSurfaceCard,
                border = BorderStroke(1.dp, LernspaceBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenStudy(NoteStudyMode.PRACTICE) }
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFEFF6FF))
                                .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "TEST",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = AccentBlue,
                                letterSpacing = 0.6.sp
                            )
                        }
                        Text(
                            text = "${session.quizQuestions.size} soal • ${session.flashcards.size} kartu",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LernspaceTextSecondary
                        )
                    }

                    MarkdownLatexContent(
                        markdown = previewQ.question,
                        baseFontSize = 14.5.sp,
                        defaultBold = true,
                        textColor = LernspaceTextPrimary
                    )

                    previewQ.options.forEachIndexed { idx, opt ->
                        val isChosen = previewSelected == idx
                        val isRight = previewSelected != null && idx == previewQ.correctIndex
                        val bg = when {
                            isChosen && idx != previewQ.correctIndex -> LearnWrongRed.copy(alpha = 0.1f)
                            isRight -> LearnCorrectGreen.copy(alpha = 0.12f)
                            else -> LernspaceSurface
                        }
                        val borderCol = when {
                            isChosen && idx != previewQ.correctIndex -> LearnWrongRed
                            isRight -> LearnCorrectGreen
                            else -> LernspaceBorder
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = bg,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (previewSelected == null) {
                                        onSelectPreviewAnswer(0, idx)
                                    } else {
                                        onOpenStudy(NoteStudyMode.PRACTICE)
                                    }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                MarkdownLatexContent(
                                    markdown = opt,
                                    baseFontSize = 12.5.sp,
                                    textColor = LernspaceTextPrimary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Quick mode jump pills
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NoteStudyMode.entries.forEach { mode ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, LernspaceBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onOpenStudy(mode) }
                            ) {
                                Text(
                                    text = mode.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentBlue,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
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
private fun LearnFullSummaryView(
    session: NoteLearnSessionData,
    onBack: () -> Unit,
    onInsertToNote: () -> Unit,
    onRegenerate: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LernspaceSurfaceCard)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = LernspaceTextPrimary, modifier = Modifier.size(18.dp))
                }
                Text("Summary", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceTextPrimary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onRegenerate,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Regenerate", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onInsertToNote,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("Sisipkan", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        HorizontalDivider(color = LernspaceBorder)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = session.summaryTitle.ifBlank { "Ringkasan Catatan" },
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = LernspaceTextPrimary,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            MarkdownLatexContent(
                markdown = session.summaryFullMarkdown,
                textColor = LernspaceTextPrimary
            )
        }
    }
}

@Composable
private fun LearnStudyView(
    session: NoteLearnSessionData,
    studyMode: NoteStudyMode,
    isExpanded: Boolean,
    currentQuizIndex: Int,
    currentCardIndex: Int,
    quizFilter: QuizFilter,
    cardFilter: FlashcardFilter,
    onBack: () -> Unit,
    onChangeStudyMode: (NoteStudyMode) -> Unit,
    onSelectQuizIndex: (Int) -> Unit,
    onSelectCardIndex: (Int) -> Unit,
    onChangeQuizFilter: (QuizFilter) -> Unit,
    onChangeCardFilter: (FlashcardFilter) -> Unit,
    onAnswerPractice: (Int, Int) -> Unit,
    onAnswerTest: (Int, Int) -> Unit,
    onSubmitTest: () -> Unit,
    onResetTest: () -> Unit,
    onRateFlashcard: (Int, String) -> Unit,
    onExplainQuestion: (String, List<String>, Int, Int) -> Unit
) {
    var showModeDropdown by remember { mutableStateOf(false) }
    var showExpandedSidebar by remember { mutableStateOf(true) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sub-header: Back + (Fullscreen Sidebar Toggle) + Mode Dropdown (Practice / Memorize / Test)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LernspaceSurfaceCard)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = LernspaceTextPrimary, modifier = Modifier.size(18.dp))
                }
                if (isExpanded) {
                    IconButton(
                        onClick = { showExpandedSidebar = !showExpandedSidebar },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = "Toggle Daftar Soal",
                            tint = if (showExpandedSidebar) AccentBlue else LernspaceTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showModeDropdown = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = studyMode.label,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceTextPrimary
                        )
                        Icon(Icons.Filled.KeyboardArrowDown, null, tint = LernspaceTextSecondary, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(
                        expanded = showModeDropdown,
                        onDismissRequest = { showModeDropdown = false },
                        containerColor = Color.White
                    ) {
                        NoteStudyMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = mode.label,
                                        fontWeight = if (mode == studyMode) FontWeight.Bold else FontWeight.Medium,
                                        color = if (mode == studyMode) AccentBlue else LernspaceDark
                                    )
                                },
                                trailingIcon = {
                                    if (mode == studyMode) {
                                        Icon(Icons.Filled.Check, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                                    }
                                },
                                onClick = {
                                    showModeDropdown = false
                                    onChangeStudyMode(mode)
                                }
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = LernspaceBorder)

        Row(modifier = Modifier.fillMaxSize()) {
            // Left Sidebar in Expanded Fullscreen Mode (toggleable via ☰)
            AnimatedVisibility(
                visible = isExpanded && showExpandedSidebar,
                enter = slideInHorizontally(tween(200)) { -it } + fadeIn(tween(180)),
                exit = slideOutHorizontally(tween(180)) { -it } + fadeOut(tween(150))
            ) {
                Surface(
                    color = LernspaceSurfaceCard,
                    border = BorderStroke(1.dp, LernspaceBorder),
                    modifier = Modifier
                        .width(260.dp)
                        .fillMaxHeight()
                ) {
                    if (studyMode == NoteStudyMode.MEMORIZE) {
                        FlashcardSidebar(
                            cards = session.flashcards,
                            ratings = session.flashcardRatings,
                            currentIndex = currentCardIndex,
                            filter = cardFilter,
                            onChangeFilter = onChangeCardFilter,
                            onSelectCard = onSelectCardIndex
                        )
                    } else {
                        val answers = if (studyMode == NoteStudyMode.PRACTICE) session.practiceAnswers else session.testAnswers
                        QuizSidebar(
                            questions = session.quizQuestions,
                            answers = answers,
                            showCorrectness = studyMode == NoteStudyMode.PRACTICE || session.testSubmitted,
                            currentIndex = currentQuizIndex,
                            filter = quizFilter,
                            onChangeFilter = onChangeQuizFilter,
                            onSelectQuestion = onSelectQuizIndex
                        )
                    }
                }
            }

            // Main Study Pane
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(LernspaceSurfaceCard)
            ) {
                when (studyMode) {
                    NoteStudyMode.PRACTICE -> {
                        QuizStudyPane(
                            questions = session.quizQuestions,
                            answers = session.practiceAnswers,
                            currentIndex = currentQuizIndex,
                            isTestMode = false,
                            testSubmitted = false,
                            onSelectIndex = onSelectQuizIndex,
                            onSelectOption = onAnswerPractice,
                            onSubmitTest = {},
                            onResetTest = {},
                            onExplainQuestion = onExplainQuestion
                        )
                    }
                    NoteStudyMode.TEST -> {
                        QuizStudyPane(
                            questions = session.quizQuestions,
                            answers = session.testAnswers,
                            currentIndex = currentQuizIndex,
                            isTestMode = true,
                            testSubmitted = session.testSubmitted,
                            onSelectIndex = onSelectQuizIndex,
                            onSelectOption = onAnswerTest,
                            onSubmitTest = onSubmitTest,
                            onResetTest = onResetTest,
                            onReviewIncorrect = {
                                val firstWrong = session.quizQuestions.indices.firstOrNull { idx ->
                                    val ans = session.testAnswers[idx]
                                    ans != null && ans != session.quizQuestions[idx].correctIndex
                                }
                                if (firstWrong != null) {
                                    onChangeQuizFilter(QuizFilter.INCORRECT)
                                    onSelectQuizIndex(firstWrong)
                                }
                            },
                            onExplainQuestion = onExplainQuestion
                        )
                    }
                    NoteStudyMode.MEMORIZE -> {
                        FlashcardStudyPane(
                            cards = session.flashcards,
                            ratings = session.flashcardRatings,
                            currentIndex = currentCardIndex,
                            onSelectIndex = onSelectCardIndex,
                            onRate = onRateFlashcard
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizSidebar(
    questions: List<GeneratedQuizQuestion>,
    answers: Map<Int, Int>,
    showCorrectness: Boolean,
    currentIndex: Int,
    filter: QuizFilter,
    onChangeFilter: (QuizFilter) -> Unit,
    onSelectQuestion: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuizFilter.entries.forEach { f ->
                val isSelected = f == filter
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) Color(0xFFE2E8F0) else Color.Transparent,
                    modifier = Modifier.clickable { onChangeFilter(f) }
                ) {
                    Text(
                        text = if (f == QuizFilter.ALL) "All ${questions.size}" else f.label,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = LernspaceTextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(questions) { idx, q ->
                val chosen = answers[idx]
                val matches = when (filter) {
                    QuizFilter.ALL -> true
                    QuizFilter.CORRECT -> showCorrectness && chosen == q.correctIndex
                    QuizFilter.INCORRECT -> showCorrectness && chosen != null && chosen != q.correctIndex
                    QuizFilter.SKIPPED -> chosen == null
                }
                if (matches) {
                    val isActive = idx == currentIndex
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isActive) Color(0xFFF1F5F9) else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectQuestion(idx) }
                    ) {
                        Text(
                            text = "${idx + 1}. ${q.question}",
                            fontSize = 12.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color = LernspaceTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardSidebar(
    cards: List<GeneratedFlashcard>,
    ratings: Map<Int, String>,
    currentIndex: Int,
    filter: FlashcardFilter,
    onChangeFilter: (FlashcardFilter) -> Unit,
    onSelectCard: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FlashcardFilter.entries.forEach { f ->
                val isSelected = f == filter
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) Color(0xFFE2E8F0) else Color.Transparent,
                    modifier = Modifier.clickable { onChangeFilter(f) }
                ) {
                    Text(
                        text = if (f == FlashcardFilter.ALL) "All ${cards.size}" else f.label,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = LernspaceTextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(cards) { idx, c ->
                val rating = ratings[idx]
                val matches = when (filter) {
                    FlashcardFilter.ALL -> true
                    else -> rating == filter.name
                }
                if (matches) {
                    val isActive = idx == currentIndex
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isActive) Color(0xFFF1F5F9) else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectCard(idx) }
                    ) {
                        Text(
                            text = c.front,
                            fontSize = 12.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color = LernspaceTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizStudyPane(
    questions: List<GeneratedQuizQuestion>,
    answers: Map<Int, Int>,
    currentIndex: Int,
    isTestMode: Boolean,
    testSubmitted: Boolean,
    onSelectIndex: (Int) -> Unit,
    onSelectOption: (Int, Int) -> Unit,
    onSubmitTest: () -> Unit,
    onResetTest: () -> Unit,
    onReviewIncorrect: () -> Unit = {},
    onExplainQuestion: (String, List<String>, Int, Int) -> Unit
) {
    if (questions.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Belum ada soal latihan.", color = LernspaceTextSecondary, fontSize = 13.sp)
        }
        return
    }

    val safeIndex = currentIndex.coerceIn(0, questions.lastIndex)
    val q = questions[safeIndex]
    val selectedOption = answers[safeIndex]
    val showFeedback = if (isTestMode) testSubmitted else selectedOption != null

    // Staggered reveal state: wrong X pops first, then correct check pops ~260ms later
    var revealCorrectIcon by remember(safeIndex, selectedOption, showFeedback) {
        mutableStateOf(false)
    }
    LaunchedEffect(safeIndex, selectedOption, showFeedback) {
        if (!showFeedback) {
            revealCorrectIcon = false
        } else if (selectedOption == q.correctIndex) {
            revealCorrectIcon = true
        } else {
            revealCorrectIcon = false
            delay(260)
            revealCorrectIcon = true
        }
    }

    val correctCount = questions.indices.count { i -> answers[i] == questions[i].correctIndex }
    val wrongCount = questions.indices.count { i -> answers[i] != null && answers[i] != questions[i].correctIndex }
    val total = questions.size.coerceAtLeast(1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top counter + Segmented Dual-Color Progress Bar
            val statusText = if (!isTestMode || testSubmitted) {
                "${safeIndex + 1}/$total • $wrongCount to review"
            } else {
                "${safeIndex + 1}/$total • ${answers.size} dijawab"
            }
            Text(
                text = statusText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = LernspaceTextSecondary
            )

            // Segmented progress bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFFE2E8F0))
            ) {
                if (!isTestMode || testSubmitted) {
                    if (correctCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(correctCount.toFloat())
                                .fillMaxHeight()
                                .background(AccentBlue)
                        )
                    }
                    if (wrongCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(wrongCount.toFloat())
                                .fillMaxHeight()
                                .background(LearnReviewAmber)
                        )
                    }
                    val remaining = (total - correctCount - wrongCount).coerceAtLeast(0)
                    if (remaining > 0) {
                        Spacer(modifier = Modifier.weight(remaining.toFloat()))
                    }
                } else {
                    val answered = answers.size.coerceIn(0, total)
                    if (answered > 0) {
                        Box(
                            modifier = Modifier
                                .weight(answered.toFloat())
                                .fillMaxHeight()
                                .background(AccentBlue)
                        )
                    }
                    val rem = (total - answered).coerceAtLeast(0)
                    if (rem > 0) {
                        Spacer(modifier = Modifier.weight(rem.toFloat()))
                    }
                }
            }

            if (isTestMode && testSubmitted) {
                val skippedCount = (total - correctCount - wrongCount).coerceAtLeast(0)
                val pct = (correctCount * 100) / total
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Hasil Test: $pct%",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AccentBlue
                                )
                                Text(
                                    text = "$correctCount Benar • $wrongCount Salah • $skippedCount Dilewati",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceTextSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (wrongCount > 0) {
                                    OutlinedButton(
                                        onClick = onReviewIncorrect,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, LearnWrongRed.copy(alpha = 0.5f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("Review Salah", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = LearnWrongRed)
                                    }
                                }
                                Button(
                                    onClick = onResetTest,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Ulangi", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            MarkdownLatexContent(
                markdown = q.question,
                baseFontSize = 16.5.sp,
                defaultBold = true,
                textColor = LernspaceTextPrimary
            )

            q.options.forEachIndexed { idx, opt ->
                val isSelected = selectedOption == idx
                val isCorrectOption = idx == q.correctIndex
                val isWrongSelected = showFeedback && isSelected && !isCorrectOption
                val showAsCorrect = showFeedback && revealCorrectIcon && isCorrectOption

                val bg = when {
                    isWrongSelected -> LearnWrongRed.copy(alpha = 0.1f)
                    showAsCorrect -> LearnCorrectGreen.copy(alpha = 0.12f)
                    isSelected && isTestMode && !testSubmitted -> Color(0xFFEFF6FF)
                    else -> LernspaceSurfaceCard
                }
                val border = when {
                    isWrongSelected -> LearnWrongRed
                    showAsCorrect -> LearnCorrectGreen
                    isSelected && isTestMode && !testSubmitted -> AccentBlue
                    else -> LernspaceBorder
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bg,
                    border = BorderStroke(1.2.dp, border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectOption(safeIndex, idx) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 13.dp)
                    ) {
                        MarkdownLatexContent(
                            markdown = opt,
                            baseFontSize = 13.5.sp,
                            defaultBold = isSelected || showAsCorrect,
                            textColor = LernspaceTextPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 26.dp)
                        )

                        // Pop-in Wrong X or Staggered Correct Check
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isWrongSelected,
                            enter = scaleIn(spring(stiffness = Spring.StiffnessMedium)) + fadeIn(),
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(LearnWrongRed),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showAsCorrect,
                            enter = scaleIn(spring(stiffness = Spring.StiffnessMedium)) + fadeIn(),
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(LearnCorrectGreen),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }

        // Bottom Bar: Explain this / Submit Test + < > navigation
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isTestMode || testSubmitted) {
                OutlinedButton(
                    onClick = {
                        onExplainQuestion(
                            q.question,
                            q.options,
                            selectedOption ?: -1,
                            q.correctIndex
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, LernspaceBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Lightbulb, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Explain this", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
                }
            } else if (answers.isNotEmpty()) {
                Button(
                    onClick = onSubmitTest,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Selesai Test", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { if (safeIndex > 0) onSelectIndex(safeIndex - 1) },
                    enabled = safeIndex > 0
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null)
                }
                IconButton(
                    onClick = { if (safeIndex < questions.lastIndex) onSelectIndex(safeIndex + 1) },
                    enabled = safeIndex < questions.lastIndex
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }
        }
    }
}

@Composable
private fun FlashcardStudyPane(
    cards: List<GeneratedFlashcard>,
    ratings: Map<Int, String>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onRate: (Int, String) -> Unit
) {
    if (cards.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Belum ada flashcard.", color = LernspaceTextSecondary, fontSize = 13.sp)
        }
        return
    }

    val safeIndex = currentIndex.coerceIn(0, cards.lastIndex)
    val card = cards[safeIndex]
    var isFlipped by remember(safeIndex) { mutableStateOf(false) }

    val flipRotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "flashcardFlip"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "${safeIndex + 1}/${cards.size}",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = LernspaceTextSecondary
            )
            LinearProgressIndicator(
                progress = { (safeIndex + 1f) / cards.size.coerceAtLeast(1) },
                color = AccentBlue,
                trackColor = Color(0xFFE2E8F0),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        }

        // Flip Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = LernspaceSurfaceCard,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 18.dp)
                .graphicsLayer {
                    rotationY = flipRotation
                    cameraDistance = 12f * density
                }
                .clickable { isFlipped = !isFlipped }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .graphicsLayer {
                        if (flipRotation > 90f) rotationY = 180f
                    }
            ) {
                val showBack = flipRotation > 90f
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (showBack) "JAWABAN" else "PERTANYAAN",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AccentBlue,
                        letterSpacing = 0.8.sp
                    )
                    MarkdownLatexContent(
                        markdown = if (showBack) card.back else card.front,
                        baseFontSize = 17.sp,
                        defaultBold = true,
                        textColor = LernspaceTextPrimary,
                        textAlign = TextAlign.Center
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Sync,
                    contentDescription = "Balik Kartu",
                    tint = LernspaceTextSecondary,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .size(20.dp)
                )
            }
        }

        // 4 Spaced-Repetition Buttons (auto-next on tap!)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RatingButton("Again", Icons.Filled.Refresh, LernspaceTextPrimary, ratings[safeIndex] == "AGAIN", Modifier.weight(1f)) {
                    onRate(safeIndex, "AGAIN")
                }
                RatingButton("Hard", Icons.Filled.QuestionMark, Color(0xFFEC4899), ratings[safeIndex] == "HARD", Modifier.weight(1f)) {
                    onRate(safeIndex, "HARD")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RatingButton("Good", Icons.Filled.Check, LearnReviewAmber, ratings[safeIndex] == "GOOD", Modifier.weight(1f)) {
                    onRate(safeIndex, "GOOD")
                }
                RatingButton("Easy", Icons.Filled.DoneAll, LearnCorrectGreen, ratings[safeIndex] == "EASY", Modifier.weight(1f)) {
                    onRate(safeIndex, "EASY")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = { if (safeIndex > 0) onSelectIndex(safeIndex - 1) },
                    enabled = safeIndex > 0
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null)
                }
                IconButton(
                    onClick = { if (safeIndex < cards.lastIndex) onSelectIndex(safeIndex + 1) },
                    enabled = safeIndex < cards.lastIndex
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }
        }
    }
}

@Composable
private fun RatingButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) tint.copy(alpha = 0.1f) else LernspaceSurfaceCard,
        border = BorderStroke(1.dp, if (isSelected) tint else LernspaceBorder),
        modifier = modifier
            .height(42.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = LernspaceTextPrimary)
        }
    }
}
