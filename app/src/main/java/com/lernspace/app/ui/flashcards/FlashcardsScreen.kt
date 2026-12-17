package com.lernspace.app.ui.flashcards

import android.net.Uri
import com.lernspace.app.data.local.AcademicDatabaseManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lernspace.app.R
import com.lernspace.app.core.ai.GeminiApiClient
import com.lernspace.app.core.ai.GeneratedFlashcard
import com.lernspace.app.core.ai.HandwrittenNoteRecognizer
import com.lernspace.app.core.ai.HybridStudyAiRouter
import com.lernspace.app.core.document.DocumentTextExtractor
import com.lernspace.app.core.document.ExtractedDocumentResult
import com.lernspace.app.data.local.NoteStorageManager
import com.lernspace.app.ui.workspace.model.NoteCanvasType
import com.lernspace.app.data.repository.*
import com.lernspace.app.ui.learning.SubjectUi
import com.lernspace.app.ui.learning.TopicUi
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.components.MarkdownLatexContent
import com.lernspace.app.ui.workspace.model.NoteUiModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.UUID


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashcardsScreen() {
    val decks = AcademicWorkspaceState.flashcardDecks
    val allCards = AcademicWorkspaceState.flashcards
    val subjects = AcademicWorkspaceState.subjects
    val topics = AcademicWorkspaceState.topics
    val notes = AcademicWorkspaceState.notes

    var selectedFilter by remember { mutableStateOf("ALL") } // "ALL", "DUE", or subjectId
    var searchQuery by remember { mutableStateOf("") }
    var selectedDeckId by remember { mutableStateOf<String?>(null) }

    var showCreateDeckDialog by remember { mutableStateOf(false) }
    var showAddCardDialog by remember { mutableStateOf(false) }
    var cardToEdit by remember { mutableStateOf<FlashcardUi?>(null) }
    var showAiGenerateDialog by remember { mutableStateOf(false) }

    // Active study session state
    var studyDeck by remember { mutableStateOf<FlashcardDeckUi?>(null) }
    var studyCards by remember { mutableStateOf<List<FlashcardUi>>(emptyList()) }

    val pendingDeckId = com.lernspace.app.core.ai.agent.MimoFlashcardLaunchBridge.pendingDeckId
    LaunchedEffect(pendingDeckId, decks.size, allCards.size) {
        if (!pendingDeckId.isNullOrBlank()) {
            val targetDeck = decks.firstOrNull { it.id == pendingDeckId }
            if (targetDeck != null) {
                selectedDeckId = targetDeck.id
                val deckCards = allCards.filter { it.deckId == targetDeck.id }
                val dueOnly = com.lernspace.app.core.ai.agent.MimoFlashcardLaunchBridge.pendingDueOnly
                val dueCards = deckCards.filter { it.nextReviewAt <= System.currentTimeMillis() }
                val cardsToStudy = if (dueOnly && dueCards.isNotEmpty()) dueCards else deckCards
                if (cardsToStudy.isNotEmpty()) {
                    studyDeck = targetDeck
                    studyCards = cardsToStudy
                }
            }
            com.lernspace.app.core.ai.agent.MimoFlashcardLaunchBridge.pendingDeckId = null
        }
    }

    val nowMs = System.currentTimeMillis()
    val totalDueCount = allCards.count { it.nextReviewAt <= nowMs }

    val filteredDecks = decks.filter { deck ->
        val deckCards = allCards.filter { it.deckId == deck.id }
        val dueInDeck = deckCards.count { it.nextReviewAt <= nowMs }

        val matchesFilter = when (selectedFilter) {
            "ALL" -> true
            "DUE" -> dueInDeck > 0
            else -> deck.subjectId == selectedFilter
        }
        val matchesSearch = searchQuery.isBlank() ||
                deck.title.contains(searchQuery, ignoreCase = true) ||
                deck.subjectName.contains(searchQuery, ignoreCase = true) ||
                (deck.topicName?.contains(searchQuery, ignoreCase = true) == true) ||
                deckCards.any {
                    it.front.contains(searchQuery, ignoreCase = true) ||
                            it.back.contains(searchQuery, ignoreCase = true)
                }

        matchesFilter && matchesSearch
    }

    // Keep selectedDeckId valid
    LaunchedEffect(filteredDecks.size, decks.size) {
        if (selectedDeckId == null || decks.none { it.id == selectedDeckId }) {
            selectedDeckId = filteredDecks.firstOrNull()?.id ?: decks.firstOrNull()?.id
        }
    }

    val activeDeck = decks.find { it.id == selectedDeckId } ?: filteredDecks.firstOrNull()
    val activeDeckCards = if (activeDeck != null) {
        allCards.filter { it.deckId == activeDeck.id }
    } else emptyList()

    var isDeckSidebarCollapsed by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 600.dp
        var showMobileDeckDetail by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val searchBox: @Composable (Modifier) -> Unit = { boxMod ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = LernspaceSurfaceLow,
                border = BorderStroke(1.dp, LernspaceBorder),
                modifier = boxMod.height(38.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.ic_fn_search),
                        contentDescription = null,
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Cari deck atau kartu...",
                                fontSize = 12.5.sp,
                                color = LernspaceTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        androidx.compose.foundation.text.BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontSize = 12.5.sp,
                                color = LernspaceDark
                            ),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(LernspaceDark),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_fn_eraser),
                                contentDescription = "Hapus pencarian",
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }

        val filterRow: @Composable (Modifier) -> Unit = { rowMod ->
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = rowMod
            ) {
                item {
                    FilterChip(
                        selected = selectedFilter == "ALL",
                        onClick = { selectedFilter = "ALL" },
                        label = { Text("Semua (${decks.size})", fontSize = 11.5.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == "DUE",
                        onClick = { selectedFilter = "DUE" },
                        leadingIcon = {
                            Icon(Icons.Filled.Schedule, null, modifier = Modifier.size(13.dp))
                        },
                        label = { Text("Review ($totalDueCount)", fontSize = 11.5.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
                items(subjects, key = { it.id }) { subject ->
                    val count = decks.count { it.subjectId == subject.id }
                    FilterChip(
                        selected = selectedFilter == subject.id,
                        onClick = { selectedFilter = subject.id },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(subject.color)
                            )
                        },
                        label = { Text("${subject.name} ($count)", fontSize = 11.5.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }
        }

        if (isCompact) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    searchBox(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = { showAiGenerateDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, LernspaceBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = LernspaceDark
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("AI", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark, maxLines = 1)
                    }
                    Button(
                        onClick = { showCreateDeckDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Deck", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                filterRow(Modifier.fillMaxWidth())
            }
        } else {
            // Compact Single-Row Toolbar: Sidebar Toggle + Search + Filters + Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { isDeckSidebarCollapsed = !isDeckSidebarCollapsed },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LernspaceSurfaceCard)
                        .border(1.dp, LernspaceBorder, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = if (isDeckSidebarCollapsed) Icons.Filled.MenuOpen else Icons.Filled.ViewSidebar,
                        contentDescription = if (isDeckSidebarCollapsed) "Tampilkan Daftar Deck" else "Sembunyikan Daftar Deck",
                        tint = LernspaceDark,
                        modifier = Modifier.size(18.dp)
                    )
                }

                searchBox(Modifier.width(230.dp))
                filterRow(Modifier.weight(1f))

                OutlinedButton(
                    onClick = { showAiGenerateDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, LernspaceBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = LernspaceDark
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("AI Generate", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                }

                Button(
                    onClick = { showCreateDeckDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Deck", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        val deckListPanel: @Composable (Modifier) -> Unit = { listMod ->
            Column(
                modifier = listMod.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Decks",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        Text(
                            text = "${filteredDecks.size} decks",
                            style = MaterialTheme.typography.labelMedium,
                            color = LernspaceTextSecondary
                        )
                    }

                    if (filteredDecks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Style,
                                    contentDescription = null,
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = if (decks.isEmpty()) "Belum ada deck flashcard" else "Tidak ada deck yang cocok",
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceDark,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Buat deck baru untuk mata kuliah atau sub-bab, lalu tambahkan kartu belajar.",
                                    color = LernspaceTextSecondary,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredDecks, key = { it.id }) { deck ->
                                val deckCards = allCards.filter { it.deckId == deck.id }
                                val dueCount = deckCards.count { it.nextReviewAt <= nowMs }
                                val masteredCount = deckCards.count { it.repetitions >= 2 }
                                val subjectColor = subjects.find { it.id == deck.subjectId }?.color ?: AccentBlue

                                DeckListItem(
                                    deck = deck,
                                    subjectColor = subjectColor,
                                    totalCards = deckCards.size,
                                    dueCards = dueCount,
                                    masteredCards = masteredCount,
                                    isSelected = activeDeck?.id == deck.id,
                                    onClick = {
                                        selectedDeckId = deck.id
                                        if (isCompact) showMobileDeckDetail = true
                                    },
                                    onDelete = {
                                        AcademicWorkspaceState.deleteFlashcardDeck(deck.id)
                                        if (selectedDeckId == deck.id) {
                                            selectedDeckId = null
                                        }
                                    }
                                )
                            }
                        }
                    }
            }
        }

        val deckDetailPanel: @Composable (Modifier) -> Unit = { detailMod ->
            Box(
                modifier = detailMod.padding(vertical = 4.dp)
            ) {
                if (activeDeck == null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Style,
                                contentDescription = null,
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "Pilih atau Buat Deck Flashcard",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark
                            )
                            Text(
                                text = "Gunakan Spaced Repetition (SM-2) untuk mengingat materi catatan & sub-bab lebih lama.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LernspaceTextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { showCreateDeckDialog = true },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                            ) {
                                Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buat Deck Pertama")
                            }
                        }
                    }
                } else {
                    val subjectColor = subjects.find { it.id == activeDeck.subjectId }?.color ?: AccentBlue
                    val dueCards = activeDeckCards.filter { it.nextReviewAt <= nowMs }
                    val masteredCards = activeDeckCards.count { it.repetitions >= 2 }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (isCompact) 12.dp else 20.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 14.dp)
                    ) {
                        val headerInfo: @Composable (Modifier) -> Unit = { infoMod ->
                            Column(
                                modifier = infoMod,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = subjectColor.copy(alpha = 0.12f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(subjectColor)
                                            )
                                            Text(
                                                text = activeDeck.subjectName,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = subjectColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (!activeDeck.topicName.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = LernspaceSurfaceLow
                                        ) {
                                            Text(
                                                text = activeDeck.topicName,
                                                fontSize = 11.sp,
                                                color = LernspaceTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = activeDeck.title,
                                    style = if (isCompact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark
                                )
                                if (activeDeck.description.isNotBlank()) {
                                    Text(
                                        text = activeDeck.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LernspaceTextSecondary
                                    )
                                }
                            }
                        }

                        // Deck Header (Stacked on Mobile so buttons never crush the title)
                        if (isCompact) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                headerInfo(Modifier.fillMaxWidth())
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showAddCardDialog = true },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Tambah Kartu", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    }

                                    Button(
                                        enabled = activeDeckCards.isNotEmpty(),
                                        onClick = {
                                            studyDeck = activeDeck
                                            studyCards = if (dueCards.isNotEmpty()) dueCards else activeDeckCards
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = LernspaceDark,
                                            contentColor = LernspaceSurfaceCard
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (dueCards.isNotEmpty()) "Review (${dueCards.size})" else "Latihan Semua",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                headerInfo(Modifier.weight(1f))

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { showAddCardDialog = true },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Tambah Kartu", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }

                                    Button(
                                        enabled = activeDeckCards.isNotEmpty(),
                                        onClick = {
                                            studyDeck = activeDeck
                                            studyCards = if (dueCards.isNotEmpty()) dueCards else activeDeckCards
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = LernspaceDark,
                                            contentColor = LernspaceSurfaceCard
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (dueCards.isNotEmpty()) "Review (${dueCards.size})" else "Latihan Semua",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        // Deck Summary Metrics Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            DeckMetricChip(
                                label = "Total Kartu",
                                value = "${activeDeckCards.size}",
                                accent = LernspaceDark,
                                modifier = Modifier.weight(1f)
                            )
                            DeckMetricChip(
                                label = "Perlu Review",
                                value = "${dueCards.size}",
                                accent = if (dueCards.isNotEmpty()) LernspaceDark else LernspaceTextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            DeckMetricChip(
                                label = "Dikuasai",
                                value = "$masteredCards",
                                accent = LernspaceDark,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        HorizontalDivider(color = LernspaceBorder)

                        // Cards List
                        if (activeDeckCards.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Quiz,
                                        contentDescription = null,
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Text(
                                        text = "Deck ini masih kosong",
                                        fontWeight = FontWeight.SemiBold,
                                        color = LernspaceDark
                                    )
                                    Text(
                                        text = "Tambahkan kartu secara manual atau siapkan ekstraksi dari catatan.",
                                        fontSize = 12.sp,
                                        color = LernspaceTextSecondary
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { showAddCardDialog = true },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                                        ) {
                                            Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Tambah Kartu")
                                        }
                                        OutlinedButton(
                                            onClick = { showAiGenerateDialog = true },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(16.dp), tint = LernspaceDark)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Dari Catatan")
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(activeDeckCards, key = { it.id }) { card ->
                                    FlashcardRowItem(
                                        card = card,
                                        isDue = card.nextReviewAt <= nowMs,
                                        isCompact = isCompact,
                                        onEdit = { cardToEdit = card },
                                        onDelete = { AcademicWorkspaceState.deleteFlashcard(card.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isCompact) {
            if (!showMobileDeckDetail) {
                deckListPanel(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(LernspaceSurfaceLow)
                            .clickable { showMobileDeckDetail = false }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Decks",
                            tint = LernspaceDark,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Decks (${filteredDecks.size})",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LernspaceDark
                        )
                    }
                    deckDetailPanel(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        } else {
            // Main 2-Column Tablet Viewport (Maximized for Active Deck & Cards)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isDeckSidebarCollapsed) {
                    deckListPanel(
                        Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    )
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 1.dp,
                        color = LernspaceBorder
                    )
                }
                deckDetailPanel(
                    Modifier
                        .weight(1.42f)
                        .fillMaxHeight()
                )
            }
        }
    }
    }

    // â”€â”€ Fullscreen Flip-Card Review Session â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    if (studyDeck != null && studyCards.isNotEmpty()) {
        FlashcardStudyDialog(
            deck = studyDeck!!,
            initialCards = studyCards,
            onReviewCard = { cardId, rating ->
                AcademicWorkspaceState.reviewFlashcard(cardId, rating)
            },
            onDismiss = {
                studyDeck = null
                studyCards = emptyList()
            }
        )
    }

    // â”€â”€ Create Deck Dialog â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    if (showCreateDeckDialog) {
        CreateFlashcardDeckDialog(
            subjects = subjects,
            topics = topics,
            notes = notes,
            onDismiss = { showCreateDeckDialog = false },
            onConfirm = { title, desc, subject, topic, note ->
                val newDeck = FlashcardDeckUi(
                    title = title,
                    description = desc,
                    subjectId = subject?.id,
                    subjectName = subject?.name ?: "General Study",
                    topicId = topic?.id,
                    topicName = topic?.title,
                    sourceNoteId = note?.id
                )
                AcademicWorkspaceState.addFlashcardDeck(newDeck)
                selectedDeckId = newDeck.id
                showCreateDeckDialog = false
            }
        )
    }

    // â”€â”€ Add / Edit Card Dialog â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    if (showAddCardDialog && activeDeck != null) {
        AddEditFlashcardDialog(
            existingCard = null,
            onDismiss = { showAddCardDialog = false },
            onConfirm = { front, back, hint ->
                AcademicWorkspaceState.addFlashcard(
                    FlashcardUi(
                        deckId = activeDeck.id,
                        front = front,
                        back = back,
                        hint = hint
                    )
                )
                showAddCardDialog = false
            }
        )
    }

    if (cardToEdit != null) {
        AddEditFlashcardDialog(
            existingCard = cardToEdit,
            onDismiss = { cardToEdit = null },
            onConfirm = { front, back, hint ->
                AcademicWorkspaceState.updateFlashcard(
                    cardToEdit!!.copy(front = front, back = back, hint = hint)
                )
                cardToEdit = null
            }
        )
    }

    // â”€â”€ SLM Generate From Notes / Topic / Text Dialog â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    if (showAiGenerateDialog) {
        GenerateFlashcardsFromNoteDialog(
            subjects = subjects,
            topics = topics,
            notes = notes,
            targetDeck = activeDeck,
            onDismiss = { showAiGenerateDialog = false },
            onImportGenerated = { deckTitle, subject, topic, note, cards ->
                val target = activeDeck ?: FlashcardDeckUi(
                    title = deckTitle,
                    description = "Dibuat otomatis dari ${note?.title ?: topic?.title ?: "Materi Belajar"}",
                    subjectId = subject?.id,
                    subjectName = subject?.name ?: "General Study",
                    topicId = topic?.id,
                    topicName = topic?.title,
                    sourceNoteId = note?.id
                ).also {
                    AcademicWorkspaceState.addFlashcardDeck(it)
                    selectedDeckId = it.id
                }

                cards.forEach { card ->
                    AcademicWorkspaceState.addFlashcard(
                        FlashcardUi(
                            deckId = target.id,
                            front = card.front,
                            back = card.back,
                            hint = card.hint
                        )
                    )
                }
                showAiGenerateDialog = false
            }
        )
    }
}

@Composable
private fun DeckListItem(
    deck: FlashcardDeckUi,
    subjectColor: Color,
    totalCards: Int,
    dueCards: Int,
    masteredCards: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val masteryFraction = if (totalCards > 0) masteredCards.toFloat() / totalCards else 0f

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) LernspaceSurfaceLow else LernspaceSurfaceCard,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) LernspaceDark else LernspaceBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(subjectColor)
                    )
                    Text(
                        text = deck.subjectName,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = subjectColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (dueCards > 0) {
                        val isDark = LocalIsDarkTheme.current
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isDark) Color(0xFFF59E0B).copy(alpha = 0.18f) else Color(0xFFFEF3C7)
                        ) {
                            Text(
                                text = "$dueCards due",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(22.dp)) {
                            Icon(painterResource(R.drawable.ic_fn_more), "Menu deck", tint = LernspaceTextSecondary, modifier = Modifier.size(15.dp))
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Hapus Deck", color = AccentRed) },
                                leadingIcon = { Icon(Icons.Filled.Delete, null, tint = AccentRed) },
                                onClick = {
                                    showMenu = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }

            Text(
                text = deck.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$totalCards kartu • $masteredCards dikuasai",
                    fontSize = 11.sp,
                    color = LernspaceTextSecondary
                )
                Text(
                    text = "${(masteryFraction * 100).toInt()}%",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LernspaceDark
                )
            }

            LinearProgressIndicator(
                progress = { masteryFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = subjectColor,
                trackColor = LernspaceBorder
            )
        }
    }
}

@Composable
private fun DeckMetricChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LernspaceSurfaceLow,
        border = BorderStroke(1.dp, LernspaceBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = label, fontSize = 11.sp, color = LernspaceTextSecondary)
            Text(text = value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = accent)
        }
    }
}

@Composable
private fun FlashcardRowItem(
    card: FlashcardUi,
    isDue: Boolean,
    isCompact: Boolean = false,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val statusLabel = when {
        card.repetitions >= 2 -> "Dikuasai"
        card.repetitions == 1 -> "Belajar"
        else -> "Baru"
    }
    val isDark = LocalIsDarkTheme.current
    val statusBg = when {
        card.repetitions >= 2 -> LernspaceDark
        card.repetitions == 1 -> LernspaceSurfaceCard
        else -> LernspaceSurfaceLow
    }
    val statusFg = when {
        card.repetitions >= 2 -> LernspaceSurfaceCard
        card.repetitions == 1 -> LernspaceDark
        else -> LernspaceTextSecondary
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = LernspaceSurfaceLow,
        border = BorderStroke(1.dp, LernspaceBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isCompact) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PERTANYAAN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = LernspaceTextSecondary)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isDue) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = LernspaceSurfaceCard,
                                border = BorderStroke(1.dp, LernspaceBorder)
                            ) {
                                Text(
                                    text = "Due",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                            Text(
                                text = statusLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.size(26.dp)) {
                            Icon(painterResource(R.drawable.ic_fn_pencil), "Edit kartu", tint = LernspaceTextSecondary, modifier = Modifier.size(14.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Filled.Delete, null, tint = AccentRed, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                MarkdownLatexContent(
                    markdown = card.front,
                    baseFontSize = 13.5.sp,
                    textColor = LernspaceDark,
                    modifier = Modifier.fillMaxWidth()
                )
                if (card.hint.isNotBlank()) {
                    Text(
                        text = "Hint: ${card.hint}",
                        fontSize = 11.sp,
                        color = LernspaceTextSecondary
                    )
                }

                HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.7f))

                Text("JAWABAN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = LernspaceTextSecondary)
                MarkdownLatexContent(
                    markdown = card.back,
                    baseFontSize = 13.sp,
                    textColor = LernspaceTextPrimary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Front
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("PERTANYAAN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = LernspaceTextSecondary)
                    MarkdownLatexContent(
                        markdown = card.front,
                        baseFontSize = 13.sp,
                        textColor = LernspaceDark,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (card.hint.isNotBlank()) {
                        Text(
                            text = "Hint: ${card.hint}",
                            fontSize = 11.sp,
                            color = LernspaceTextSecondary
                        )
                    }
                }

                VerticalDivider(modifier = Modifier.height(48.dp), color = LernspaceBorder)

                // Back
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("JAWABAN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = LernspaceTextSecondary)
                    MarkdownLatexContent(
                        markdown = card.back,
                        baseFontSize = 13.sp,
                        textColor = LernspaceTextPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Status & Actions
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (isDue) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = LernspaceSurfaceCard,
                                border = BorderStroke(1.dp, LernspaceBorder)
                            ) {
                                Text(
                                    text = "Due",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                            Text(
                                text = statusLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusFg,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row {
                        IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                            Icon(painterResource(R.drawable.ic_fn_pencil), "Edit kartu", tint = LernspaceTextSecondary, modifier = Modifier.size(15.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Delete, null, tint = AccentRed, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}
