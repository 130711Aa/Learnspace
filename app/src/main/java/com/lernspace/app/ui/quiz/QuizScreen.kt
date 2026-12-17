package com.lernspace.app.ui.quiz

import android.net.Uri
import com.lernspace.app.data.local.AcademicDatabaseManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.core.ai.GeminiApiClient
import com.lernspace.app.core.ai.GeneratedQuizQuestion
import com.lernspace.app.core.ai.HandwrittenNoteRecognizer
import com.lernspace.app.core.document.DocumentTextExtractor
import com.lernspace.app.core.document.ExtractedDocumentResult
import com.lernspace.app.core.supabase.SupabaseBankSoalClient
import com.lernspace.app.data.local.NoteStorageManager
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.components.MarkdownLatexContent
import kotlinx.coroutines.launch

@Composable
fun QuizScreen() {
    val context = LocalContext.current
    val topics = AcademicWorkspaceState.topics
    val notes = AcademicWorkspaceState.notes
    val coroutineScope = rememberCoroutineScope()

    var sourceMode by remember { mutableIntStateOf(if (notes.isNotEmpty()) 0 else 2) } // 0=Note, 1=Topic, 2=Manual/Doc
    val selectedNoteIds = remember(notes) {
        mutableStateListOf<String>().apply {
            notes.firstOrNull()?.id?.let { add(it) }
        }
    }
    val pendingBridgeNoteIds = com.lernspace.app.core.ai.agent.MimoQuizLaunchBridge.pendingNoteIds
    LaunchedEffect(pendingBridgeNoteIds) {
        if (!pendingBridgeNoteIds.isNullOrEmpty()) {
            sourceMode = 0
            selectedNoteIds.clear()
            selectedNoteIds.addAll(pendingBridgeNoteIds)
            com.lernspace.app.core.ai.agent.MimoQuizLaunchBridge.pendingNoteIds = null
        }
    }
    val selectedNotes = notes.filter { it.id in selectedNoteIds }
    var selectedTopic by remember(topics) { mutableStateOf(topics.firstOrNull()) }
    var manualMaterialText by remember { mutableStateOf("") }
    var questionCount by remember { mutableIntStateOf(5) }

    var errorMsg by remember { mutableStateOf<String?>(null) }
    var attachedDocument by remember { mutableStateOf<ExtractedDocumentResult?>(null) }
    var isExtractingDoc by remember { mutableStateOf(false) }
    var docExtractionStatus by remember { mutableStateOf("") }
    var noteExtractedText by remember { mutableStateOf("") }
    var isExtractingNoteText by remember { mutableStateOf(false) }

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

    var isRecognizingInk by remember { mutableStateOf(false) }
    var recognizedHandwritingText by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var generationStatusText by remember { mutableStateOf("Membuat Kuis AI...") }

    // Active quiz session state
    var quizQuestions by remember { mutableStateOf<List<GeneratedQuizQuestion>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedOptionIdx by remember { mutableStateOf<Int?>(null) }
    var correctCount by remember { mutableIntStateOf(0) }
    var activeQuizTitle by remember { mutableStateOf("") }

    // Supabase Bank Soal Sync & AI Taxonomy State
    var autoUploadToBankSoal by remember { mutableStateOf(true) }
    var uploadStatusText by remember { mutableStateOf<String?>(null) }
    var uploadSuccess by remember { mutableStateOf<Boolean?>(null) }
    var isUploadingToBankSoal by remember { mutableStateOf(false) }
    var detectedCanonicalSubject by remember { mutableStateOf<String?>(null) }
    var detectedCanonicalTopic by remember { mutableStateOf<String?>(null) }
    var detectedCanonicalSubtopic by remember { mutableStateOf<String?>(null) }

    var noteReloadTick by remember { mutableIntStateOf(0) }

    val selectedNotesKey = selectedNoteIds.joinToString(",")
    LaunchedEffect(sourceMode, selectedNotesKey, selectedTopic?.id) {
        when (sourceMode) {
            0 -> {
                val unloaded = selectedNotes.filter { !it.isContentLoaded }
                if (unloaded.isNotEmpty()) {
                    unloaded.forEach { AcademicDatabaseManager.ensureNoteLoaded(it) }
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

    val activeSourcePages = remember(sourceMode, selectedNotesKey, selectedTopic, notes, noteReloadTick) {
        when (sourceMode) {
            0 -> selectedNotes.flatMap { it.pages }
            1 -> notes.filter { it.topicId == selectedTopic?.id }.flatMap { it.pages }
            else -> emptyList()
        }
    }
    val activeStrokeCount = remember(activeSourcePages) {
        HandwrittenNoteRecognizer.countHandwrittenStrokes(activeSourcePages)
    }

    // Auto-extract note text across ALL selected notes if not already cached in NoteStorageManager
    LaunchedEffect(selectedNotesKey, noteReloadTick) {
        if (selectedNotes.isEmpty()) {
            noteExtractedText = ""
            return@LaunchedEffect
        }
        val combinedParts = mutableListOf<String>()
        for (note in selectedNotes) {
            if (!note.isContentLoaded) {
                AcademicDatabaseManager.ensureNoteLoaded(note)
            }
            val tbText = note.pages
                .flatMap { it.textBoxes }
                .map { it.text.trim() }
                .filter { it.isNotBlank() }
                .joinToString("\n")
            if (tbText.isNotBlank()) {
                combinedParts.add("${note.title}\n$tbText")
                continue
            }

            val cached = NoteStorageManager.getExtractedText(context, note.id)
            if (!cached.isNullOrBlank()) {
                combinedParts.add("${note.title}\n$cached")
                continue
            }

            val pdfUriStr = note.pdfUri
            if (!pdfUriStr.isNullOrBlank()) {
                isExtractingNoteText = true
                docExtractionStatus = "Mengekstrak teks ${note.title}..."
                try {
                    val uri = Uri.parse(pdfUriStr)
                    val res = DocumentTextExtractor.extractTextFromUri(
                        context = context,
                        uri = uri,
                        onProgress = { cur, tot ->
                            docExtractionStatus = "Membaca ${note.title} (hal $cur/$tot)..."
                        }
                    )
                    res.onSuccess { doc ->
                        if (doc.text.isNotBlank()) {
                            NoteStorageManager.saveExtractedText(context, note.id, doc.text)
                            combinedParts.add("${note.title}\n${doc.text}")
                        }
                    }
                } catch (_: Exception) {} finally {
                    isExtractingNoteText = false
                }
            }
        }
        noteExtractedText = combinedParts.joinToString("\n\n")
    }

    // 0-Token Offline Preview: Hanya membaca offline lokal (ML Kit / Cache) untuk cek kesiapan bahan,
    // TIDAK memanggil Gemini Vision di latar belakang agar hemat token dan bebas rate limit.
    LaunchedEffect(sourceMode, selectedNotesKey, selectedTopic?.id) {
        recognizedHandwritingText = ""
        errorMsg = null
        if (sourceMode != 2 && activeStrokeCount > 0) {
            isRecognizingInk = true
            val cacheId = if (sourceMode == 0) {
                if (selectedNotes.isEmpty()) "note" else selectedNotes.joinToString("_") { it.id }
            } else {
                "topic_${selectedTopic?.id ?: ""}"
            }
            try {
                val offlineRes = HandwrittenNoteRecognizer.recognizePagesOffline(cacheId, activeSourcePages)
                recognizedHandwritingText = offlineRes.text
            } catch (_: Exception) {
                // Abaikan jika model lokal belum selesai diunduh
            } finally {
                isRecognizingInk = false
            }
        } else {
            isRecognizingInk = false
        }
    }

    val effectiveSourceText = when (sourceMode) {
        0 -> {
            val base = noteExtractedText.ifBlank {
                selectedNotes.mapNotNull { n ->
                    val txt = NoteStorageManager.getExtractedText(context, n.id).orEmpty()
                    if (txt.isNotBlank()) "${n.title}\n$txt" else null
                }.joinToString("\n\n")
            }
            listOf(base, recognizedHandwritingText).filter { it.isNotBlank() }.joinToString("\n\n")
        }
        1 -> {
            val topicNotes = notes.filter { it.topicId == selectedTopic?.id }
            val base = topicNotes.joinToString("\n\n") { n ->
                val tbText = n.pages.flatMap { it.textBoxes }.map { it.text.trim() }.filter { it.isNotBlank() }.joinToString("\n")
                val text = if (tbText.isNotBlank()) tbText else NoteStorageManager.getExtractedText(context, n.id).orEmpty()
                if (text.isNotBlank()) "${n.title}\n$text" else ""
            }.trim()
            listOf(base, recognizedHandwritingText).filter { it.isNotBlank() }.joinToString("\n\n")
        }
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
        0 -> when {
            selectedNotes.isEmpty() -> "Catatan"
            selectedNotes.size == 1 -> selectedNotes.first().title
            else -> "${selectedNotes.first().title} +${selectedNotes.size - 1} lainnya"
        }
        1 -> selectedTopic?.title ?: "Sub-bab"
        else -> attachedDocument?.fileName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() } ?: "Materi Kuis"
    }

    var showSourcePanel by remember { mutableStateOf(true) }
    LaunchedEffect(quizQuestions.isNotEmpty()) {
        if (quizQuestions.isNotEmpty()) {
            showSourcePanel = false
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(LernspaceSurface)
    ) {
        val isCompact = maxWidth < 700.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = if (isCompact) 4.dp else 12.dp, vertical = 8.dp)
    ) {
        // Responsive Layout: Full-width single column on Mobile (<700dp), 2-Column on Tablet
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 0.dp else 10.dp)
        ) {
            if (showSourcePanel) {
            // Left Column: Source & Generator Config (100% width on Mobile!)
            Column(
                modifier = Modifier
                    .weight(if (isCompact) 1f else 0.75f)
                    .fillMaxHeight()
                    .padding(horizontal = if (isCompact) 8.dp else 0.dp, vertical = 4.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sumber Materi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceDark
                        )
                        if (isCompact && quizQuestions.isNotEmpty()) {
                            TextButton(onClick = { showSourcePanel = false }) {
                                Text("Kembali ke Kuis", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Catatan", 1 to "Sub-bab", 2 to "Manual / Dokumen").forEach { (idx, label) ->
                            FilterChip(
                                selected = sourceMode == idx,
                                onClick = { sourceMode = idx },
                                label = { Text(label, fontSize = 12.sp) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }

                    when (sourceMode) {
                        0 -> {
                            var expanded by remember { mutableStateOf(false) }
                            val buttonLabel = when {
                                selectedNotes.isEmpty() -> "Pilih catatan (bisa lebih dari 1)..."
                                selectedNotes.size == 1 -> selectedNotes.first().title
                                else -> "${selectedNotes.size} catatan dipilih: ${selectedNotes.joinToString(", ") { it.title }}"
                            }
                            Box {
                                OutlinedButton(
                                    onClick = { expanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, LernspaceBorder)
                                ) {
                                    Text(
                                        text = buttonLabel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                        color = LernspaceTextPrimary
                                    )
                                    Icon(Icons.Filled.ArrowDropDown, null, tint = LernspaceTextSecondary)
                                }
                                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    notes.forEach { n ->
                                        val isChecked = n.id in selectedNoteIds
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Checkbox(
                                                    checked = isChecked,
                                                    onCheckedChange = null
                                                )
                                            },
                                            text = { Text("${n.title} (${n.subject})") },
                                            onClick = {
                                                if (isChecked) {
                                                    selectedNoteIds.remove(n.id)
                                                } else {
                                                    selectedNoteIds.add(n.id)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        1 -> {
                            var expanded by remember { mutableStateOf(false) }
                            Box {
                                OutlinedButton(
                                    onClick = { expanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, LernspaceBorder)
                                ) {
                                    Text(
                                        text = selectedTopic?.title ?: "Pilih sub-bab...",
                                        modifier = Modifier.weight(1f),
                                        color = LernspaceTextPrimary
                                    )
                                    Icon(Icons.Filled.ArrowDropDown, null, tint = LernspaceTextSecondary)
                                }
                                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    topics.forEach { t ->
                                        DropdownMenuItem(
                                            text = { Text(t.title) },
                                            onClick = { selectedTopic = t; expanded = false }
                                        )
                                    }
                                }
                            }
                        }
                        2 -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, LernspaceBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Filled.UploadFile, null, tint = LernspaceDark, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Pilih Dokumen (PDF, Word, PPTX, Teks, Gambar)",
                                            color = LernspaceDark,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = LernspaceSurfaceLow,
                                        border = BorderStroke(1.dp, LernspaceBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            val icon = when {
                                                attachedDocument!!.fileName.endsWith(".pdf", ignoreCase = true) -> Icons.Filled.PictureAsPdf
                                                attachedDocument!!.mimeType.startsWith("image/") -> Icons.Filled.Image
                                                else -> Icons.Filled.Description
                                            }
                                            Icon(icon, null, tint = LernspaceDark, modifier = Modifier.size(24.dp))
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = attachedDocument!!.fileName,
                                                    fontSize = 13.sp,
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
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Filled.Close, "Hapus dokumen", tint = LernspaceTextSecondary, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }

                                if (isExtractingDoc) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = LernspaceDark)
                                        Text(docExtractionStatus, fontSize = 12.sp, color = LernspaceTextSecondary)
                                    }
                                }

                                OutlinedTextField(
                                    value = manualMaterialText,
                                    onValueChange = { manualMaterialText = it },
                                    label = {
                                        Text(
                                            if (attachedDocument != null) "Teks Materi (dari dokumen, bisa diedit)"
                                            else "Teks Materi Kuis"
                                        )
                                    },
                                    placeholder = {
                                        Text(
                                            if (attachedDocument != null) "Teks dari dokumen berhasil dimuat. Bisa tambah atau edit di sini..."
                                            else "Tempel materi kuliah di sini atau pilih dokumen (PDF/Teks/Gambar) di atas..."
                                        )
                                    },
                                    minLines = if (attachedDocument != null) 4 else 5,
                                    maxLines = 8,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                    }

                    val isAnyExtracting = isExtractingDoc || isExtractingNoteText
                    val hasEnoughBaseContent = when (sourceMode) {
                        0, 1 -> activeStrokeCount > 0 || effectiveSourceText.trim().length >= 15
                        else -> !isAnyExtracting && effectiveSourceText.trim().length >= 15
                    }
                    val isReady = !isRecognizingInk && !isAnyExtracting && hasEnoughBaseContent
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LernspaceSurfaceLow,
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isRecognizingInk || isAnyExtracting) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = LernspaceDark)
                            } else {
                                Icon(
                                    imageVector = if (isReady) Icons.Filled.CheckCircle else Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = if (isReady) LernspaceDark else LernspaceTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = when {
                                    isRecognizingInk -> "Memeriksa coretan catatan (offline)..."
                                    isAnyExtracting -> docExtractionStatus
                                    sourceMode == 2 && attachedDocument != null -> "Dokumen \"${attachedDocument!!.fileName}\" siap dijadikan kuis"
                                    sourceMode == 2 && isReady -> "Teks materi siap dijadikan kuis"
                                    sourceMode == 2 -> "Ketik materi atau pilih dokumen untuk dijadikan kuis"
                                    activeStrokeCount > 0 && effectiveSourceText.trim().length >= 15 -> "Catatan teks & coretan siap dianalisis AI"
                                    activeStrokeCount > 0 -> "Coretan tulisan tangan siap dianalisis AI"
                                    isReady -> "Catatan teks siap dijadikan kuis"
                                    else -> "Catatan belum memiliki teks atau coretan"
                                },
                                fontSize = 12.sp,
                                fontWeight = if (isReady) FontWeight.Medium else FontWeight.Normal,
                                color = if (isReady) LernspaceTextPrimary else LernspaceTextSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Jumlah Soal", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(5, 8, 10).forEach { count ->
                                FilterChip(
                                    selected = questionCount == count,
                                    onClick = { questionCount = count },
                                    label = { Text("$count", fontSize = 12.sp) },
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.CloudUpload, null, modifier = Modifier.size(16.dp), tint = LernspaceDark)
                            Text("Simpan ke Bank Soal Cloud", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LernspaceDark)
                        }
                        com.lernspace.app.ui.components.LernspaceSwitch(
                            checked = autoUploadToBankSoal,
                            onCheckedChange = { autoUploadToBankSoal = it }
                        )
                    }

                    if (uploadStatusText != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (uploadSuccess == true) AccentGreen.copy(alpha = 0.08f) else LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, if (uploadSuccess == true) AccentGreen.copy(alpha = 0.3f) else LernspaceBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (uploadSuccess == true) Icons.Filled.CheckCircle else Icons.Filled.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = if (uploadSuccess == true) AccentGreen else LernspaceTextSecondary
                                )
                                Text(
                                    text = uploadStatusText!!,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (uploadSuccess == true) AccentGreen else LernspaceDark
                                )
                            }
                        }
                    }

                    if (errorMsg != null) {
                        Text(errorMsg!!, fontSize = 12.sp, color = AccentRed)
                    }

                    Spacer(modifier = Modifier.weight(1f, fill = false))

                    Button(
                        enabled = !isGenerating && !isRecognizingInk && !isExtractingDoc && hasEnoughBaseContent,
                        onClick = {
                            if (!GeminiApiClient.isConfigured()) {
                                errorMsg = "Layanan Learnspace Cloud AI sedang tidak tersedia. Periksa koneksi internet kamu."
                                return@Button
                            }
                            errorMsg = null
                            isGenerating = true
                            generationStatusText = "Mempersiapkan materi..."
                            coroutineScope.launch {
                                try {
                                    var finalText = effectiveSourceText.trim()

                                    // Jika catatan memiliki coretan tulisan tangan dan teks hasil pengenalan belum ada,
                                    // panggil Gemini Vision secara on-demand HANYA saat tombol ini diklik!
                                    if (sourceMode != 2 && activeStrokeCount > 0 && recognizedHandwritingText.isBlank()) {
                                        generationStatusText = "AI membaca coretan catatan..."
                                        val cacheId = if (sourceMode == 0) {
                                            if (selectedNotes.isEmpty()) "note" else selectedNotes.joinToString("_") { it.id }
                                        } else {
                                            "topic_${selectedTopic?.id ?: ""}"
                                        }
                                        val titleForVision = effectiveTopicTitle
                                        val visionRes = HandwrittenNoteRecognizer.recognizePagesWithGeminiVision(
                                            cacheKeyId = cacheId,
                                            pages = activeSourcePages,
                                            topicTitle = titleForVision
                                        )
                                        visionRes.onSuccess { vr ->
                                            recognizedHandwritingText = vr.text
                                            finalText = listOf(finalText, vr.text).filter { it.isNotBlank() }.joinToString("\n\n")
                                        }.onFailure {
                                            // Fallback ke offline text jika ada
                                            val off = HandwrittenNoteRecognizer.recognizePagesOffline(cacheId, activeSourcePages)
                                            if (off.text.isNotBlank()) {
                                                recognizedHandwritingText = off.text
                                                finalText = listOf(finalText, off.text).filter { it.isNotBlank() }.joinToString("\n\n")
                                            }
                                        }
                                    }

                                    if (finalText.length < 15) {
                                        errorMsg = "Materi tidak cukup untuk dijadikan kuis. Tambahkan teks atau coretan yang lebih jelas."
                                        isGenerating = false
                                        return@launch
                                    }

                                    generationStatusText = "Mengecek taksonomi database & merangkai kuis AI..."
                                    val existingTaxonomies = SupabaseBankSoalClient.fetchExistingTaxonomies()
                                    val res = GeminiApiClient.generateQuizQuestions(
                                        sourceText = finalText,
                                        topicTitle = effectiveTopicTitle,
                                        maxQuestions = questionCount,
                                        existingTaxonomy = existingTaxonomies
                                    )
                                    res.onSuccess { quizResult ->
                                        val (normSubj, normTopic, normSubtopic) = SupabaseBankSoalClient.normalizeTaxonomy(
                                            rawSubject = quizResult.canonicalSubject,
                                            rawTopic = quizResult.canonicalTopic,
                                            rawSubtopic = quizResult.canonicalSubtopic,
                                            taxonomyList = existingTaxonomies
                                        )

                                        quizQuestions = quizResult.questions
                                        detectedCanonicalSubject = normSubj
                                        detectedCanonicalTopic = normTopic
                                        detectedCanonicalSubtopic = normSubtopic
                                        activeQuizTitle = "$normSubj • $normTopic"
                                        currentIndex = 0
                                        selectedOptionIdx = null
                                        correctCount = 0

                                        if (autoUploadToBankSoal) {
                                            isUploadingToBankSoal = true
                                            uploadStatusText = "Menormalisasi & menyimpan ke Bank Soal..."
                                            coroutineScope.launch {
                                                val upRes = SupabaseBankSoalClient.uploadGeneratedQuestions(
                                                    questions = quizResult.questions,
                                                    subjectName = normSubj,
                                                    topicTitle = normTopic,
                                                    subtopicTitle = normSubtopic,
                                                    difficulty = quizResult.difficulty
                                                )
                                                upRes.onSuccess { count ->
                                                    isUploadingToBankSoal = false
                                                    uploadSuccess = true
                                                    uploadStatusText = "Tersimpan ke Bank Soal: $normSubj › $normTopic › $normSubtopic ($count soal)"
                                                }.onFailure { upErr ->
                                                    isUploadingToBankSoal = false
                                                    uploadSuccess = false
                                                    uploadStatusText = "Gagal simpan ke Bank Soal: ${upErr.message}"
                                                }
                                            }
                                        }
                                    }.onFailure { err ->
                                        errorMsg = err.message ?: "Gagal membuat kuis."
                                    }
                                } finally {
                                    isGenerating = false
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LernspaceDark,
                            contentColor = LernspaceSurfaceCard
                        ),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = LernspaceSurfaceCard)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = generationStatusText,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mulai Kuis AI", fontWeight = FontWeight.SemiBold)
                        }
                    }
            }

            if (!isCompact) {
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = LernspaceBorder
                )
            }
            }

            // Right Column: Interactive Quiz Viewport (Hidden on Mobile while editing Source Config so neither is squished!)
            if (!isCompact || !showSourcePanel) {
            Box(
                modifier = Modifier
                    .weight(if (isCompact) 1f else 1.25f)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Slim Top Action Strip inside Quiz Viewport
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isCompact) 10.dp else 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showSourcePanel = !showSourcePanel },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, LernspaceBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (showSourcePanel) Icons.Filled.ChevronLeft else Icons.Filled.Tune,
                                    contentDescription = null,
                                    tint = LernspaceDark,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (showSourcePanel) "Tutup Sumber" else "Sumber Materi",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LernspaceDark,
                                    maxLines = 1
                                )
                            }
                            if (!isCompact && quizQuestions.isNotEmpty() && activeQuizTitle.isNotBlank()) {
                                Text(
                                    text = activeQuizTitle,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (quizQuestions.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    quizQuestions = emptyList()
                                    currentIndex = 0
                                    selectedOptionIdx = null
                                    correctCount = 0
                                    detectedCanonicalSubject = null
                                    detectedCanonicalTopic = null
                                    detectedCanonicalSubtopic = null
                                    uploadStatusText = null
                                    showSourcePanel = true
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, LernspaceBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, null, tint = LernspaceDark, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kuis Baru", fontSize = 11.5.sp, color = LernspaceDark, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                    HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.6f))
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    quizQuestions.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Quiz, null, tint = LernspaceTextSecondary, modifier = Modifier.size(44.dp))
                                Text(
                                    text = "Belum Ada Kuis Aktif",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark
                                )
                                Text(
                                    text = "Pilih catatan atau sub-bab di panel kiri, lalu tekan \"Mulai Kuis AI\" untuk berlatih.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LernspaceTextSecondary
                                )
                            }
                        }
                    }
                    currentIndex < quizQuestions.size -> {
                        val q = quizQuestions[currentIndex]
                        val isAnswered = selectedOptionIdx != null
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(if (isCompact) 14.dp else 24.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = activeQuizTitle,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = LernspaceTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Soal ${currentIndex + 1} / ${quizQuestions.size}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark,
                                    maxLines = 1
                                )
                            }

                            LinearProgressIndicator(
                                progress = { (currentIndex + 1).toFloat() / quizQuestions.size.toFloat() },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = LernspaceDark,
                                trackColor = LernspaceSurfaceLow
                            )

                            if (!detectedCanonicalSubject.isNullOrBlank()) {
                                Surface(
                                    color = LernspaceSurfaceLow,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, LernspaceBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(13.dp), tint = LernspaceTextSecondary)
                                        Text(
                                            text = "Taksonomi: $detectedCanonicalSubject › $detectedCanonicalTopic › $detectedCanonicalSubtopic",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = LernspaceTextSecondary
                                        )
                                    }
                                }
                            }

                            MarkdownLatexContent(
                                markdown = q.question,
                                baseFontSize = 16.sp,
                                textColor = LernspaceTextPrimary,
                                accentColor = LernspaceDark,
                                isDarkSurface = LocalIsDarkTheme.current,
                                modifier = Modifier.fillMaxWidth()
                            )

                            val letters = listOf("A", "B", "C", "D")
                            q.options.forEachIndexed { idx, optText ->
                                val isChosen = selectedOptionIdx == idx
                                val isCorrectOpt = idx == q.correctIndex
                                val bgColor = when {
                                    !isAnswered -> LernspaceSurfaceLow
                                    isCorrectOpt -> LernspaceDark
                                    isChosen -> LernspaceSurfaceCard
                                    else -> LernspaceSurfaceLow
                                }
                                val fgColor = when {
                                    !isAnswered -> LernspaceTextPrimary
                                    isCorrectOpt -> LernspaceSurfaceCard
                                    else -> LernspaceTextSecondary
                                }
                                val borderCol = when {
                                    !isAnswered -> LernspaceBorder
                                    isCorrectOpt || isChosen -> LernspaceDark
                                    else -> LernspaceBorder
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = bgColor,
                                    border = BorderStroke(if (isChosen || (isAnswered && isCorrectOpt)) 1.5.dp else 1.dp, borderCol),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = !isAnswered) {
                                            selectedOptionIdx = idx
                                            if (idx == q.correctIndex) correctCount++
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "${letters.getOrElse(idx) { "${idx + 1}" }}.",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = fgColor
                                        )
                                        Box(modifier = Modifier.weight(1f)) {
                                            MarkdownLatexContent(
                                                markdown = optText,
                                                baseFontSize = 14.sp,
                                                textColor = fgColor,
                                                accentColor = fgColor,
                                                isDarkSurface = if (isAnswered && isCorrectOpt) !LocalIsDarkTheme.current else LocalIsDarkTheme.current,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        if (isAnswered && isCorrectOpt) {
                                            Icon(Icons.Filled.CheckCircle, null, tint = fgColor, modifier = Modifier.size(18.dp))
                                        } else if (isAnswered && isChosen) {
                                            Icon(Icons.Filled.Cancel, null, tint = LernspaceTextPrimary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }

                            if (isAnswered && q.explanation.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = LernspaceSurfaceLow,
                                    border = BorderStroke(1.dp, LernspaceBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = if (selectedOptionIdx == q.correctIndex) "Benar" else "Kurang Tepat",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LernspaceDark
                                        )
                                        MarkdownLatexContent(
                                            markdown = q.explanation,
                                            baseFontSize = 13.sp,
                                            textColor = LernspaceTextSecondary,
                                            accentColor = LernspaceDark,
                                            isDarkSurface = LocalIsDarkTheme.current,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            if (isAnswered) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    Button(
                                        onClick = {
                                            selectedOptionIdx = null
                                            currentIndex++
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = LernspaceDark,
                                            contentColor = LernspaceSurfaceCard
                                        )
                                    ) {
                                        Text(
                                            text = if (currentIndex == quizQuestions.lastIndex) "Lihat Skor" else "Soal Berikutnya",
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val pct = (correctCount * 100) / quizQuestions.size.coerceAtLeast(1)
                        Box(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, null, tint = LernspaceDark, modifier = Modifier.size(48.dp))
                                Text("Kuis Selesai", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                                Text(
                                    text = "$correctCount / ${quizQuestions.size} Benar ($pct%)",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = LernspaceDark
                                )
                                Text(
                                    text = "Topik: $activeQuizTitle",
                                    fontSize = 13.sp,
                                    color = LernspaceTextSecondary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = {
                                        currentIndex = 0
                                        selectedOptionIdx = null
                                        correctCount = 0
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, LernspaceBorder)
                                ) {
                                    Text("Ulangi Kuis", color = LernspaceDark, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                }
                }
            }
            }
        }
    }
    }
}
