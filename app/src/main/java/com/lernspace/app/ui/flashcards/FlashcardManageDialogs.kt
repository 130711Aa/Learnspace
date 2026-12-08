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


@Composable
internal fun CreateFlashcardDeckDialog(
    subjects: List<SubjectUi>,
    topics: List<TopicUi>,
    notes: List<NoteUiModel>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, SubjectUi?, TopicUi?, NoteUiModel?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf(subjects.firstOrNull()) }
    var selectedTopic by remember { mutableStateOf<TopicUi?>(null) }
    var selectedNote by remember { mutableStateOf<NoteUiModel?>(null) }

    val subjectTopics = remember(selectedSubject) {
        if (selectedSubject != null) topics.filter { it.subjectId == selectedSubject!!.id } else emptyList()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 6.dp,
            modifier = Modifier.width(500.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Buat Deck Flashcard",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Deck") },
                    placeholder = { Text("e.g. Anatomi Sistem Saraf") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi (Opsional)") },
                    placeholder = { Text("Ringkasan materi atau fokus ujian") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                if (subjects.isNotEmpty()) {
                    Text("Mata Kuliah:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceTextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjects) { subj ->
                            FilterChip(
                                selected = selectedSubject == subj,
                                onClick = {
                                    selectedSubject = subj
                                    selectedTopic = null
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(subj.color)
                                    )
                                },
                                label = { Text(subj.name, fontSize = 11.sp) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }

                if (subjectTopics.isNotEmpty()) {
                    Text("Sub-bab / Topik (Opsional):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceTextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjectTopics) { top ->
                            FilterChip(
                                selected = selectedTopic == top,
                                onClick = {
                                    selectedTopic = if (selectedTopic == top) null else top
                                    if (title.isBlank() && selectedTopic != null) title = top.title
                                },
                                label = { Text(top.title, fontSize = 11.sp) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }

                if (notes.isNotEmpty()) {
                    Text("Tautkan ke Catatan (Opsional):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceTextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(notes.take(10)) { note ->
                            FilterChip(
                                selected = selectedNote == note,
                                onClick = {
                                    selectedNote = if (selectedNote == note) null else note
                                    if (title.isBlank() && selectedNote != null) title = note.title
                                },
                                label = { Text(note.title, fontSize = 11.sp, maxLines = 1) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = title.isNotBlank(),
                        onClick = {
                            onConfirm(title.trim(), description.trim(), selectedSubject, selectedTopic, selectedNote)
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                    ) {
                        Text("Simpan Deck")
                    }
                }
            }
        }
    }
}

@Composable
internal fun AddEditFlashcardDialog(
    existingCard: FlashcardUi?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var front by remember { mutableStateOf(existingCard?.front ?: "") }
    var back by remember { mutableStateOf(existingCard?.back ?: "") }
    var hint by remember { mutableStateOf(existingCard?.hint ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 6.dp,
            modifier = Modifier.width(480.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (existingCard == null) "Tambah Kartu Baru" else "Edit Kartu",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                OutlinedTextField(
                    value = front,
                    onValueChange = { front = it },
                    label = { Text("Depan (Pertanyaan / Istilah)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = back,
                    onValueChange = { back = it },
                    label = { Text("Belakang (Jawaban / Penjelasan)") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = hint,
                    onValueChange = { hint = it },
                    label = { Text("Hint / Petunjuk (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = front.isNotBlank() && back.isNotBlank(),
                        onClick = { onConfirm(front.trim(), back.trim(), hint.trim()) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                    ) {
                        Text(if (existingCard == null) "Tambah Kartu" else "Simpan")
                    }
                }
            }
        }
    }
}

@Composable
internal fun GenerateFlashcardsFromNoteDialog(
    subjects: List<SubjectUi>,
    topics: List<TopicUi>,
    notes: List<NoteUiModel>,
    targetDeck: FlashcardDeckUi?,
    onDismiss: () -> Unit,
    onImportGenerated: (String, SubjectUi?, TopicUi?, NoteUiModel?, List<GeneratedFlashcard>) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var sourceMode by remember { mutableIntStateOf(if (notes.isNotEmpty()) 0 else 2) } // 0 = Catatan, 1 = Sub-bab, 2 = Teks Manual
    var selectedNote by remember { mutableStateOf(notes.firstOrNull()) }
    var selectedTopic by remember { mutableStateOf(topics.firstOrNull()) }
    var manualMaterialText by remember { mutableStateOf("") }
    var cardCount by remember { mutableIntStateOf(6) }

    var errorMsg by remember { mutableStateOf<String?>(null) }
    var attachedDocument by remember { mutableStateOf<ExtractedDocumentResult?>(null) }
    var isExtractingDoc by remember { mutableStateOf(false) }
    var docExtractionStatus by remember { mutableStateOf("") }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: android.net.Uri? ->
        uri?.let { pickedUri ->
            isExtractingDoc = true
            docExtractionStatus = "Membuka dokumen..."
            errorMsg = null
            coroutineScope.launch {
                val res = DocumentTextExtractor.extractTextFromUri(
                    context = context,
                    uri = pickedUri,
                    onProgress = { cur, tot ->
                        docExtractionStatus = "Membaca halaman $cur dari $tot..."
                    }
                )
                res.onSuccess { doc ->
                    attachedDocument = doc
                    manualMaterialText = doc.text
                    isExtractingDoc = false
                }.onFailure { err ->
                    isExtractingDoc = false
                    errorMsg = "Gagal membaca dokumen: ${err.message}"
                }
            }
        }
    }

    var isGenerating by remember { mutableStateOf(false) }
    val generatedCards = remember { mutableStateListOf<GeneratedFlashcard>() }
    val selectedFlags = remember { mutableStateListOf<Boolean>() }

    val hasGeminiReady = GeminiApiClient.isConfigured()
    val hasAnyAi = hasGeminiReady
    var activeProviderResult by remember { mutableStateOf<String?>(null) }
    var activeGenJob by remember { mutableStateOf<Job?>(null) }

    var recognizedHandwritingText by remember { mutableStateOf("") }
    var handwritingStatus by remember { mutableStateOf<String?>(null) }
    var isRecognizingInk by remember { mutableStateOf(false) }
    var noteReloadTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(sourceMode, selectedNote?.id, selectedTopic?.id) {
        when (sourceMode) {
            0 -> selectedNote?.let { n ->
                if (!n.isContentLoaded) {
                    AcademicDatabaseManager.ensureNoteLoaded(n)
                    noteReloadTick++
                }
            }
            1 -> selectedTopic?.let { t ->
                val topicNotes = notes.filter { it.topicId == t.id && !it.isContentLoaded }
                if (topicNotes.isNotEmpty()) {
                    topicNotes.forEach { AcademicDatabaseManager.ensureNoteLoaded(it) }
                    noteReloadTick++
                }
            }
        }
    }

    val activeSourcePages = remember(sourceMode, selectedNote, selectedTopic, notes, noteReloadTick) {
        when (sourceMode) {
            0 -> selectedNote?.pages ?: emptyList()
            1 -> selectedTopic?.let { t ->
                notes.filter { it.topicId == t.id }.flatMap { it.pages }
            } ?: emptyList()
            else -> emptyList()
        }
    }
    val activeStrokeCount = remember(activeSourcePages) {
        HandwrittenNoteRecognizer.countHandwrittenStrokes(activeSourcePages)
    }

    // 0-Token Offline Preview: Hanya membaca offline lokal (ML Kit / Cache) untuk cek kesiapan bahan,
    // TIDAK memanggil Gemini Vision di latar belakang agar hemat token dan bebas rate limit.
    LaunchedEffect(sourceMode, selectedNote?.id, selectedTopic?.id, activeStrokeCount) {
        recognizedHandwritingText = ""
        handwritingStatus = null
        if (sourceMode == 2 || activeStrokeCount <= 0) {
            isRecognizingInk = false
            return@LaunchedEffect
        }
        val cacheId = if (sourceMode == 0) selectedNote?.id ?: "note" else "topic_${selectedTopic?.id ?: ""}"
        isRecognizingInk = true
        try {
            val offlineRes = HandwrittenNoteRecognizer.recognizePagesOffline(
                cacheKeyId = cacheId,
                pages = activeSourcePages
            )
            if (offlineRes.text.isNotBlank()) {
                recognizedHandwritingText = offlineRes.text
                handwritingStatus = offlineRes.sourceLabel
            } else {
                handwritingStatus = offlineRes.sourceLabel
            }
        } catch (_: Exception) {
            // Ignore
        } finally {
            isRecognizingInk = false
        }
    }

    var noteExtractedText by remember { mutableStateOf("") }
    var isExtractingNoteText by remember { mutableStateOf(false) }

    // Auto-extract note document text if not already cached
    LaunchedEffect(selectedNote?.id, selectedNote?.pdfUri) {
        val note = selectedNote ?: run {
            noteExtractedText = ""
            return@LaunchedEffect
        }
        val tbText = note.pages
            .flatMap { it.textBoxes }
            .map { it.text.trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")
        if (tbText.isNotBlank()) {
            noteExtractedText = tbText
            return@LaunchedEffect
        }

        val cached = NoteStorageManager.getExtractedText(context, note.id)
        if (!cached.isNullOrBlank()) {
            noteExtractedText = cached
            return@LaunchedEffect
        }

        val pdfUriStr = note.pdfUri
        if (!pdfUriStr.isNullOrBlank()) {
            isExtractingNoteText = true
            try {
                val uri = Uri.parse(pdfUriStr)
                val res = com.lernspace.app.core.document.DocumentTextExtractor.extractTextFromUri(context, uri)
                res.onSuccess { doc ->
                    if (doc.text.isNotBlank()) {
                        noteExtractedText = doc.text
                        NoteStorageManager.saveExtractedText(context, note.id, doc.text)
                    }
                }
            } catch (_: Exception) {} finally {
                isExtractingNoteText = false
            }
        } else {
            noteExtractedText = ""
        }
    }

    val notePlainText = remember(selectedNote, noteExtractedText) {
        if (noteExtractedText.isNotBlank()) {
            noteExtractedText
        } else if (selectedNote != null) {
            NoteStorageManager.getExtractedText(context, selectedNote!!.id) ?: ""
        } else {
            ""
        }
    }

    val combinedNoteText = remember(notePlainText, recognizedHandwritingText) {
        listOf(notePlainText.trim(), recognizedHandwritingText.trim())
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
    }

    val topicMaterialText = remember(selectedTopic, notes, recognizedHandwritingText) {
        val t = selectedTopic ?: return@remember ""
        val linkedNotesText = notes.filter { it.topicId == t.id }
            .map { n ->
                val tb = n.pages.flatMap { it.textBoxes }.map { it.text.trim() }.filter { it.isNotBlank() }.joinToString("\n")
                if (tb.isNotBlank()) tb else NoteStorageManager.getExtractedText(context, n.id) ?: ""
            }
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
        buildString {
            appendLine("Sub-bab: ${t.title}")
            if (t.description.isNotBlank()) appendLine("Deskripsi: ${t.description}")
            if (linkedNotesText.isNotBlank()) {
                appendLine("Teks catatan terkait:")
                appendLine(linkedNotesText)
            }
            if (recognizedHandwritingText.isNotBlank()) {
                appendLine("Tulisan tangan di catatan terkait:")
                appendLine(recognizedHandwritingText.trim())
            }
        }.trim()
    }

    val effectiveSourceText = when (sourceMode) {
        0 -> if (manualMaterialText.isNotBlank()) manualMaterialText else combinedNoteText
        1 -> if (manualMaterialText.isNotBlank()) manualMaterialText else topicMaterialText
        else -> {
            val docText = attachedDocument?.text.orEmpty()
            val manual = manualMaterialText.trim()
            when {
                docText.isNotBlank() && manual.isNotBlank() && docText != manual ->
                    "$docText\n\nCatatan Tambahan:\n$manual"
                manual.isNotBlank() -> manual
                else -> docText
            }
        }
    }

    val effectiveTopicTitle = when (sourceMode) {
        0 -> selectedNote?.title ?: "Catatan Belajar"
        1 -> selectedTopic?.title ?: "Topik Belajar"
        else -> attachedDocument?.fileName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: (targetDeck?.title ?: "Materi Belajar")
    }

    // Rule-based fallback extractor (`Istilah : Penjelasan`) when SLM isn't downloaded
    val ruleBasedPairs = remember(effectiveSourceText) {
        effectiveSourceText.lines()
            .mapNotNull { line ->
                val sep = when {
                    line.contains(":") -> ":"
                    line.contains("->") -> "->"
                    line.contains(" = ") -> " = "
                    else -> null
                }
                if (sep != null) {
                    val parts = line.split(sep, limit = 2)
                    val q = parts[0].trim().removePrefix("-").removePrefix("â€¢").trim()
                    val a = parts.getOrNull(1)?.trim() ?: ""
                    if (q.length >= 2 && a.length >= 2) GeneratedFlashcard(q, a) else null
                } else null
            }
    }

    Dialog(onDismissRequest = { if (!isGenerating) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 8.dp,
            modifier = Modifier
                .width(600.dp)
                .heightIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = AccentBlue)
                        Column {
                            Text(
                                text = "Generate Flashcard (AI)",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark
                            )
                            Text(
                                text = when {
                                    activeProviderResult != null -> "Hasil terakhir: $activeProviderResult"
                                    hasGeminiReady -> "Engine aktif: Learnspace Cloud AI"
                                    else -> "Learnspace Cloud AI sedang tidak tersedia"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasAnyAi) AccentTeal else LernspaceTextSecondary
                            )
                        }
                    }
                    IconButton(
                        enabled = !isGenerating,
                        onClick = onDismiss,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                if (!hasAnyAi) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AccentBlue.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, AccentBlue.copy(alpha = 0.25f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Learnspace Cloud AI sedang tidak tersedia untuk membuat flashcard otomatis, atau gunakan pola \"Istilah : Penjelasan\" secara manual.",
                                fontSize = 12.sp,
                                color = LernspaceDark
                            )
                        }
                    }
                }

                // Source Tabs
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = sourceMode == 0,
                        onClick = { sourceMode = 0; manualMaterialText = "" },
                        label = { Text("Dari Catatan", fontSize = 11.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                    FilterChip(
                        selected = sourceMode == 1,
                        onClick = { sourceMode = 1; manualMaterialText = "" },
                        label = { Text("Dari Sub-bab", fontSize = 11.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                    FilterChip(
                        selected = sourceMode == 2,
                        onClick = { sourceMode = 2 },
                        label = { Text("Dokumen / Teks", fontSize = 11.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                when (sourceMode) {
                    0 -> {
                        if (notes.isEmpty()) {
                            Text("Belum ada catatan di Workspace.", fontSize = 12.sp, color = LernspaceTextSecondary)
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(notes) { note ->
                                    FilterChip(
                                        selected = selectedNote == note,
                                        onClick = { selectedNote = note; manualMaterialText = "" },
                                        label = { Text(note.title, fontSize = 11.sp, maxLines = 1) },
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                }
                            }
                            if (combinedNoteText.isBlank() && !isRecognizingInk) {
                                Text(
                                    text = if (isExtractingNoteText)
                                        "Mengekstrak teks materi dokumen..."
                                    else if (activeStrokeCount > 0)
                                        "Catatan punya $activeStrokeCount coretan tulisan tangan. Ketuk 'Scan Tulisan' di bawah atau tempel materi:"
                                    else
                                        "Catatan ini belum memiliki teks maupun tulisan tangan. Tempel ringkasan materinya di bawah:",
                                    fontSize = 11.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                        }
                    }
                    1 -> {
                        if (topics.isEmpty()) {
                            Text("Belum ada sub-bab di Syllabus.", fontSize = 12.sp, color = LernspaceTextSecondary)
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(topics) { top ->
                                    FilterChip(
                                        selected = selectedTopic == top,
                                        onClick = { selectedTopic = top; manualMaterialText = "" },
                                        label = { Text(top.title, fontSize = 11.sp, maxLines = 1) },
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Handwriting-to-Text Controls when source note(s) contain stylus handwriting
                if (sourceMode != 2 && activeStrokeCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isRecognizingInk) {
                                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = "Mengonversi tulisan tangan ($activeStrokeCount coretan)...",
                                        fontSize = 11.sp,
                                        color = AccentBlue
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_fn_pen_nib),
                                        contentDescription = null,
                                        tint = if (recognizedHandwritingText.isNotBlank()) AccentTeal else LernspaceTextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = handwritingStatus
                                            ?: "Terdeteksi $activeStrokeCount coretan tulisan tangan",
                                        fontSize = 11.sp,
                                        color = if (recognizedHandwritingText.isNotBlank()) AccentTeal else LernspaceTextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    enabled = !isRecognizingInk && !isGenerating,
                                    onClick = {
                                        val cacheId = if (sourceMode == 0) selectedNote?.id ?: "note" else "topic_${selectedTopic?.id ?: ""}"
                                        isRecognizingInk = true
                                        coroutineScope.launch {
                                            try {
                                                val res = HandwrittenNoteRecognizer.recognizePagesOffline(cacheId, activeSourcePages)
                                                if (res.text.isNotBlank()) {
                                                    manualMaterialText = ""
                                                    recognizedHandwritingText = res.text
                                                }
                                                handwritingStatus = res.sourceLabel
                                            } finally {
                                                isRecognizingInk = false
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text("Scan Offline", fontSize = 11.sp)
                                }

                                if (GeminiApiClient.isConfigured()) {
                                    OutlinedButton(
                                        enabled = !isRecognizingInk && !isGenerating,
                                        onClick = {
                                            val cacheId = if (sourceMode == 0) selectedNote?.id ?: "note" else "topic_${selectedTopic?.id ?: ""}"
                                            val titleForVision = if (sourceMode == 0) selectedNote?.title ?: "Catatan" else selectedTopic?.title ?: "Sub-bab"
                                            isRecognizingInk = true
                                            handwritingStatus = "Membaca tulisan tangan via Learnspace Vision AI..."
                                            coroutineScope.launch {
                                                try {
                                                    val res = HandwrittenNoteRecognizer.recognizePagesWithGeminiVision(
                                                        cacheKeyId = cacheId,
                                                        pages = activeSourcePages,
                                                        topicTitle = titleForVision
                                                    )
                                                    res.onSuccess { vr ->
                                                        if (vr.text.isNotBlank()) {
                                                            manualMaterialText = ""
                                                            recognizedHandwritingText = vr.text
                                                        }
                                                        handwritingStatus = vr.sourceLabel
                                                    }.onFailure { err ->
                                                        handwritingStatus = "Vision gagal: ${err.message}"
                                                    }
                                                } finally {
                                                    isRecognizingInk = false
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(13.dp), tint = AccentBlue)
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Baca via AI Vision", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                if (sourceMode == 2) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (attachedDocument == null) {
                            OutlinedButton(
                                onClick = {
                                    documentPickerLauncher.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                            "application/msword",
                                            "application/vnd.ms-powerpoint",
                                            "text/plain",
                                            "text/markdown",
                                            "image/*",
                                            "*/*"
                                        )
                                    )
                                },
                                enabled = !isExtractingDoc,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, LernspaceBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.UploadFile, null, tint = LernspaceDark, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pilih Dokumen (PDF, Word, PPTX, Teks, Gambar)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceDark
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = LernspaceSurfaceLow,
                                border = BorderStroke(1.dp, LernspaceBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val icon = when {
                                        attachedDocument!!.fileName.endsWith(".pdf", ignoreCase = true) -> Icons.Filled.PictureAsPdf
                                        attachedDocument!!.mimeType.startsWith("image/") -> Icons.Filled.Image
                                        else -> Icons.Filled.Description
                                    }
                                    Icon(icon, null, tint = LernspaceDark, modifier = Modifier.size(20.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = attachedDocument!!.fileName,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LernspaceDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (attachedDocument!!.fileName.endsWith(".pdf", ignoreCase = true)) {
                                                "${attachedDocument!!.pageCount} halaman • ${attachedDocument!!.wordCount} kata dimuat"
                                            } else {
                                                "${attachedDocument!!.wordCount} kata dimuat"
                                            },
                                            fontSize = 11.sp,
                                            color = LernspaceTextSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            attachedDocument = null
                                            manualMaterialText = ""
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, "Hapus dokumen", tint = LernspaceTextSecondary, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }

                        if (isExtractingDoc) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = LernspaceDark)
                                Text(docExtractionStatus, fontSize = 11.sp, color = LernspaceTextSecondary)
                            }
                        }

                        OutlinedTextField(
                            value = manualMaterialText,
                            onValueChange = { manualMaterialText = it },
                            label = { Text(if (attachedDocument != null) "Teks Materi (dari dokumen)" else "Teks Materi Sumber") },
                            placeholder = { Text(if (attachedDocument != null) "Bisa tambah atau edit materi di sini..." else "Tempel ringkasan materi atau pilih dokumen di atas...") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                } else {
                    val isReady = !isRecognizingInk && effectiveSourceText.trim().length >= 15
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isReady) Icons.Filled.CheckCircle else Icons.Filled.Info,
                                contentDescription = null,
                                tint = if (isReady) LernspaceDark else LernspaceTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    isRecognizingInk -> "AI sedang membaca catatan..."
                                    recognizedHandwritingText.isNotBlank() -> "AI sudah selesai membaca catatan"
                                    isReady -> "Catatan teks siap digunakan AI"
                                    else -> "Catatan belum memiliki cukup teks atau belum dibaca AI"
                                },
                                fontSize = 12.sp,
                                fontWeight = if (isReady) FontWeight.Medium else FontWeight.Normal,
                                color = if (isReady) LernspaceTextPrimary else LernspaceTextSecondary
                            )
                        }
                    }
                }

                // Card count selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Jumlah Kartu:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(4, 6, 8, 10).forEach { count ->
                            FilterChip(
                                selected = cardCount == count,
                                onClick = { cardCount = count },
                                label = { Text("$count", fontSize = 11.sp) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, fontSize = 12.sp, color = AccentRed)
                }

                // Generated Preview List
                if (generatedCards.isNotEmpty()) {
                    Text(
                        text = "Hasil Kartu (${selectedFlags.count { it }} dipilih):",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(generatedCards.size) { idx ->
                            val card = generatedCards[idx]
                            val checked = selectedFlags.getOrElse(idx) { true }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = LernspaceSurfaceLow,
                                border = BorderStroke(1.dp, LernspaceBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (idx < selectedFlags.size) selectedFlags[idx] = !checked
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { if (idx < selectedFlags.size) selectedFlags[idx] = it },
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(card.front, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                                        Text(card.back, fontSize = 11.sp, color = LernspaceTextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
                } // end scrollable middle body

                // Bottom Actions
                val liveStatus = when {
                    !isGenerating -> ""
                    else -> HybridStudyAiRouter.statusMessage.ifBlank { "Menghubungi Learnspace Cloud AI..." }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = liveStatus,
                        fontSize = 11.sp,
                        color = AccentBlue,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isGenerating) {
                            TextButton(onClick = {
                                activeGenJob?.cancel()
                                isGenerating = false
                            }) {
                                Text("Hentikan", color = AccentRed)
                            }
                        } else {
                            TextButton(onClick = onDismiss) {
                                Text("Tutup")
                            }
                        }

                        if (ruleBasedPairs.isNotEmpty() && generatedCards.isEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    generatedCards.clear()
                                    selectedFlags.clear()
                                    generatedCards.addAll(ruleBasedPairs)
                                    repeat(ruleBasedPairs.size) { selectedFlags.add(true) }
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Ekstrak Pola (${ruleBasedPairs.size})", fontSize = 12.sp)
                            }
                        }

                        if (hasAnyAi) {
                            OutlinedButton(
                                enabled = !isGenerating && effectiveSourceText.trim().length >= 15,
                                onClick = {
                                    isGenerating = true
                                    errorMsg = null
                                    activeGenJob = coroutineScope.launch {
                                        try {
                                            val res = HybridStudyAiRouter.generateFlashcards(
                                                context = context,
                                                sourceText = effectiveSourceText,
                                                topicTitle = effectiveTopicTitle,
                                                maxCards = cardCount
                                            )
                                            res.onSuccess { result ->
                                                activeProviderResult = result.providerLabel
                                                generatedCards.clear()
                                                selectedFlags.clear()
                                                generatedCards.addAll(result.cards)
                                                repeat(result.cards.size) { selectedFlags.add(true) }
                                            }.onFailure { err ->
                                                errorMsg = err.message ?: "Gagal membuat flashcard."
                                            }
                                        } catch (_: CancellationException) {
                                            errorMsg = "Pembuatan kartu dihentikan."
                                        } finally {
                                            isGenerating = false
                                            activeGenJob = null
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                if (isGenerating) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                } else {
                                    Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(15.dp), tint = AccentBlue)
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = when {
                                        generatedCards.isNotEmpty() -> "Ulangi"
                                        else -> "Generate AI"
                                    },
                                    fontSize = 12.sp
                                )
                            }
                        }

                        val chosenCards = generatedCards.filterIndexed { i, _ -> selectedFlags.getOrElse(i) { false } }
                        if (chosenCards.isNotEmpty()) {
                            Button(
                                enabled = !isGenerating,
                                onClick = {
                                    val note = if (sourceMode == 0) selectedNote else null
                                    val top = when (sourceMode) {
                                        1 -> selectedTopic
                                        0 -> topics.find { it.id == note?.topicId }
                                        else -> null
                                    }
                                    val subj = subjects.find { it.id == (note?.subjectId ?: top?.subjectId) }
                                    val title = targetDeck?.title ?: "$effectiveTopicTitle â€” Flashcards"
                                    onImportGenerated(title, subj, top, note, chosenCards)
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                            ) {
                                Text("Simpan ${chosenCards.size} Kartu", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

