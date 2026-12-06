package com.lernspace.app.ui.workspace

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lernspace.app.R
import com.lernspace.app.core.document.DocumentToPdfConverter
import com.lernspace.app.data.local.AcademicDatabaseManager
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.local.NoteStorageManager
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.model.*
import com.lernspace.app.ui.workspace.pdf.PdfNoteHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceScreen(
    onNavigateToSyllabus: ((subjectId: String?) -> Unit)? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val notes = AcademicWorkspaceState.notes
    val subjects = AcademicWorkspaceState.subjects
    val topics = AcademicWorkspaceState.topics

    var selectedFilterKey by remember { mutableStateOf("ALL") } // "ALL", "SCRATCHPAD", or subjectId
    var searchQuery by remember { mutableStateOf("") }
    var showNewNoteDialog by remember { mutableStateOf(false) }
    var noteToEditLink by remember { mutableStateOf<NoteUiModel?>(null) }

    // Direct Document (PDF, Word, PPTX, Text) Import Launcher
    val importDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { pickedUri ->
            try {
                context.contentResolver.takePersistableUriPermission(
                    pickedUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}

            coroutineScope.launch {
                val noteId = UUID.randomUUID().toString()
                try {
                    val rawName = withContext(Dispatchers.IO) {
                        DocumentToPdfConverter.getFileName(context, pickedUri)
                    }
                    val mime = context.contentResolver.getType(pickedUri)
                    val timeStr = "Today, " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())

                    // ── Editable Docs (.docx, .doc, .html, .md, .txt, .rtf) -> Open directly in WYSIWYG Document Editor! ──
                    if (!DocumentToPdfConverter.isPdf(rawName, mime) &&
                        !DocumentToPdfConverter.isPptx(rawName, mime) &&
                        com.lernspace.app.ui.workspace.document.DocxDocumentCodec.isEditableDocument(rawName, mime)
                    ) {
                        val importedRes = withContext(Dispatchers.IO) {
                            com.lernspace.app.ui.workspace.document.DocxDocumentCodec.importFromUri(context, pickedUri)
                        }
                        val imported = importedRes.getOrThrow()
                        withContext(Dispatchers.IO) {
                            if (imported.plainText.isNotBlank()) {
                                NoteStorageManager.saveExtractedText(context, noteId, imported.plainText)
                            }
                        }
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
                        notes.add(0, newNote)
                        AcademicDatabaseManager.persistNote(newNote)
                        AcademicWorkspaceState.openNoteEditor(newNote)
                        return@launch
                    }

                    val (titleName, pageCount, savedPdfUri, docSubject) = withContext(Dispatchers.IO) {
                        if (DocumentToPdfConverter.isPdf(rawName, mime)) {
                            val name = rawName.removeSuffix(".pdf")
                            val copiedUri = NoteStorageManager.copyPdfToInternal(context, pickedUri, noteId)
                            val effectiveUriStr = copiedUri ?: pickedUri.toString()
                            val count = PdfNoteHelper.getPdfPageCount(context, Uri.parse(effectiveUriStr))
                            // Extract text asynchronously in background so note editor opens instantaneously
                            coroutineScope.launch(Dispatchers.IO) {
                                try {
                                    val extractRes = com.lernspace.app.core.document.DocumentTextExtractor.extractTextFromUri(context, Uri.parse(effectiveUriStr))
                                    val text = extractRes.getOrNull()?.text.orEmpty()
                                    if (text.isNotBlank()) {
                                        NoteStorageManager.saveExtractedText(context, noteId, text)
                                    }
                                } catch (_: Exception) {}
                            }
                            listOf(name, count.toString(), effectiveUriStr, "Dokumen PDF")
                        } else {
                            val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
                            val pdfsDir = File(notesDir, "pdfs").apply { if (!exists()) mkdirs() }
                            val targetFile = File(pdfsDir, "$noteId.pdf")
                            val conv = DocumentToPdfConverter.convertDocumentToPdf(context, pickedUri, targetFile)
                            if (conv.isSuccess) {
                                val res = conv.getOrThrow()
                                NoteStorageManager.saveExtractedText(context, noteId, res.extractedText)
                                val subjectLabel = when {
                                    DocumentToPdfConverter.isDocx(rawName, mime) -> "Dokumen Word"
                                    DocumentToPdfConverter.isPptx(rawName, mime) -> "Slide PPTX"
                                    else -> "Dokumen Teks"
                                }
                                listOf(res.title, res.pageCount.toString(), Uri.fromFile(targetFile).toString(), subjectLabel)
                            } else {
                                val copiedUri = NoteStorageManager.copyPdfToInternal(context, pickedUri, noteId)
                                val effectiveUriStr = copiedUri ?: pickedUri.toString()
                                val count = PdfNoteHelper.getPdfPageCount(context, Uri.parse(effectiveUriStr))
                                coroutineScope.launch(Dispatchers.IO) {
                                    try {
                                        val extractRes = com.lernspace.app.core.document.DocumentTextExtractor.extractTextFromUri(context, pickedUri)
                                        val text = extractRes.getOrNull()?.text.orEmpty()
                                        if (text.isNotBlank()) {
                                            NoteStorageManager.saveExtractedText(context, noteId, text)
                                        }
                                    } catch (_: Exception) {}
                                }
                                listOf(rawName.substringBeforeLast('.'), count.toString(), effectiveUriStr, "Dokumen")
                            }
                        }
                    }

                    val pageCountInt = pageCount.toIntOrNull() ?: 1
                    val newNote = NoteUiModel(
                        id = noteId,
                        title = titleName,
                        subject = docSubject,
                        date = timeStr,
                        snippet = "Anotasi $docSubject ($pageCountInt Halaman)...",
                        canvasType = NoteCanvasType.PDF_DOCUMENT,
                        paperStyle = PaperStyle.BLANK,
                        pdfUri = savedPdfUri,
                        pdfTotalPages = pageCountInt,
                        pages = mutableListOf(NotePageData(pageIndex = 0))
                    )
                    notes.add(0, newNote)
                    AcademicDatabaseManager.persistNote(newNote)
                    AcademicWorkspaceState.openNoteEditor(newNote)
                } catch (e: Exception) {
                    android.widget.Toast.makeText(context, "Gagal mengimpor dokumen: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val pinnedIds = AppSettingsManager.pinnedNoteIds
    val sortOrder = AppSettingsManager.workspaceSortOrder

    // Filtered & sorted notes (pinned first, then selected sort order)
    val filteredNotes = remember(
        notes.size,
        selectedFilterKey,
        searchQuery,
        pinnedIds,
        sortOrder
    ) {
        val base = notes.filter { note ->
            val matchesFilter = when (selectedFilterKey) {
                "ALL" -> true
                "SCRATCHPAD" -> note.isScratchpad
                "BOOKMARKED" -> note.pages.any { it.isBookmarked }
                else -> note.subjectId == selectedFilterKey
            }
            val currentTopicName = note.topicName
            val matchesSearch = searchQuery.isBlank() ||
                    note.title.contains(searchQuery, ignoreCase = true) ||
                    note.snippet.contains(searchQuery, ignoreCase = true) ||
                    note.subject.contains(searchQuery, ignoreCase = true) ||
                    (currentTopicName != null && currentTopicName.contains(searchQuery, ignoreCase = true))

            matchesFilter && matchesSearch
        }
        val ordered = when (sortOrder) {
            com.lernspace.app.data.local.WorkspaceSortOrder.RECENT -> base
            com.lernspace.app.data.local.WorkspaceSortOrder.TITLE_ASC -> base.sortedBy { it.title.lowercase() }
        }
        ordered.sortedByDescending { pinnedIds.contains(it.id) }
    }

    val scratchpadCount = notes.count { it.isScratchpad }
    val bookmarkedNotesCount = notes.count { n -> n.pages.any { it.isBookmarked } }

    com.lernspace.app.ui.components.RegisterTopBarActions(com.lernspace.app.navigation.Screen.Workspace.route, Unit) {
        OutlinedButton(
            onClick = {
                importDocumentLauncher.launch(
                    arrayOf(
                        "application/pdf",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                        "application/msword",
                        "application/vnd.ms-powerpoint",
                        "text/plain",
                        "text/markdown",
                        "*/*"
                    )
                )
            },
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(painterResource(R.drawable.ic_fn_export), contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
            Spacer(modifier = Modifier.width(5.dp))
            Text("Import File", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
        }

        OutlinedButton(
            onClick = {
                val newScratchpad = AcademicWorkspaceState.createScratchpad()
                AcademicWorkspaceState.openNoteEditor(newScratchpad)
            },
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(painterResource(R.drawable.ic_fn_pencil), contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
            Spacer(modifier = Modifier.width(5.dp))
            Text("Scratchpad", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
        }

        Button(
            onClick = { showNewNoteDialog = true },
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White),
            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
        ) {
            Icon(painterResource(R.drawable.ic_fn_note), contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text("New Note", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        // ── Search & Filter Tabs Row ──────────────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search all notes, topics, or subjects...", fontSize = 13.sp) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_fn_search), null, tint = LernspaceTextSecondary, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(24.dp)) {
                            Icon(painterResource(R.drawable.ic_fn_eraser), "Hapus pencarian", modifier = Modifier.size(14.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LernspaceDark,
                    unfocusedBorderColor = LernspaceBorder,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = LernspaceSurfaceLow
                ),
                modifier = Modifier
                    .width(320.dp)
                    .height(46.dp)
            )

            // Horizontal Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Sort toggle chip
                item {
                    AssistChip(
                        onClick = {
                            val next = if (sortOrder == com.lernspace.app.data.local.WorkspaceSortOrder.RECENT) {
                                com.lernspace.app.data.local.WorkspaceSortOrder.TITLE_ASC
                            } else {
                                com.lernspace.app.data.local.WorkspaceSortOrder.RECENT
                            }
                            AppSettingsManager.updateWorkspaceSortOrder(next)
                        },
                        leadingIcon = { Icon(Icons.Filled.SwapVert, null, modifier = Modifier.size(14.dp)) },
                        label = { Text(sortOrder.label, fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                // "All Notes"
                item {
                    FilterChip(
                        selected = selectedFilterKey == "ALL",
                        onClick = { selectedFilterKey = "ALL" },
                        label = { Text("All Notes (${notes.size})", fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                // "Quick Scratchpads"
                item {
                    FilterChip(
                        selected = selectedFilterKey == "SCRATCHPAD",
                        onClick = { selectedFilterKey = "SCRATCHPAD" },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_fn_pencil), null, modifier = Modifier.size(13.dp)) },
                        label = { Text("Scratchpads ($scratchpadCount)", fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                // "Bookmarked Notes"
                item {
                    FilterChip(
                        selected = selectedFilterKey == "BOOKMARKED",
                        onClick = { selectedFilterKey = "BOOKMARKED" },
                        leadingIcon = {
                            Icon(
                                painterResource(R.drawable.ic_fn_bookmark),
                                null,
                                tint = if (selectedFilterKey == "BOOKMARKED") AccentBlue else LernspaceTextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                        },
                        label = { Text("Bookmarked ($bookmarkedNotesCount)", fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                // Each Enrolled Subject
                items(subjects, key = { it.id }) { subject ->
                    val count = notes.count { it.subjectId == subject.id }
                    FilterChip(
                        selected = selectedFilterKey == subject.id,
                        onClick = { selectedFilterKey = subject.id },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(subject.color)
                            )
                        },
                        label = { Text("${subject.name} ($count)", fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }
        }

        // ── Main Content Area: Notes Grid ─────────────────────────────────────
        if (filteredNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(LernspaceSurfaceCard)
                    .border(1.dp, LernspaceBorder, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = if (searchQuery.isNotEmpty())
                            "No notes match your search '$searchQuery'"
                        else
                            "No notes found in this folder",
                        style = MaterialTheme.typography.titleMedium,
                        color = LernspaceDark,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Create a note for a syllabus chapter or start a freeform scratchpad",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LernspaceTextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { showNewNoteDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                    ) {
                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create First Note")
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(
                    items = filteredNotes,
                    key = { "${it.id}_${it.title}_${it.subjectId}_${it.topicId}" }
                ) { note ->
                    val matchingSubject = subjects.find { it.id == note.subjectId }
                    val subjectColor = matchingSubject?.color ?: if (note.isScratchpad) Color(0xFF64748B) else AccentBlue

                    WorkspaceNoteCard(
                        note = note,
                        subjectColor = subjectColor,
                        isPinned = pinnedIds.contains(note.id),
                        onTogglePin = { AppSettingsManager.togglePinNote(note.id) },
                        onOpen = { AcademicWorkspaceState.openNoteEditor(note) },
                        onEditLink = { noteToEditLink = note },
                        onViewInSyllabus = {
                            if (note.subjectId != null) {
                                onNavigateToSyllabus?.invoke(note.subjectId)
                            }
                        },
                        onDelete = {
                            AcademicWorkspaceState.deleteNote(note.id)
                        }
                    )
                }
            }
        }
    }

    // ── Dialog: Create New Note (linked or unlinked) ──────────────────────────
    if (showNewNoteDialog) {
        CreateNoteDialog(
            subjects = subjects,
            topics = topics,
            onDismiss = { showNewNoteDialog = false },
            onConfirm = { title, subject, topic, canvasType, paperStyle, pdfUri, pdfPages ->
                showNewNoteDialog = false
                coroutineScope.launch {
                    val noteId = UUID.randomUUID().toString()
                    val finalPdfUri = if (canvasType == NoteCanvasType.PDF_DOCUMENT && !pdfUri.isNullOrBlank()) {
                        withContext(Dispatchers.IO) {
                            val parsedUri = Uri.parse(pdfUri)
                            val rawName = DocumentToPdfConverter.getFileName(context, parsedUri)
                            val mime = context.contentResolver.getType(parsedUri)
                            if (DocumentToPdfConverter.isPdf(rawName, mime)) {
                                val savedUri = NoteStorageManager.copyPdfToInternal(context, parsedUri, noteId) ?: pdfUri
                                coroutineScope.launch(Dispatchers.IO) {
                                    try {
                                        val extractRes = com.lernspace.app.core.document.DocumentTextExtractor.extractTextFromUri(context, Uri.parse(savedUri))
                                        val text = extractRes.getOrNull()?.text.orEmpty()
                                        if (text.isNotBlank()) {
                                            NoteStorageManager.saveExtractedText(context, noteId, text)
                                        }
                                    } catch (_: Exception) {}
                                }
                                savedUri
                            } else {
                                val notesDir = File(context.filesDir, "notes").apply { if (!exists()) mkdirs() }
                                val pdfsDir = File(notesDir, "pdfs").apply { if (!exists()) mkdirs() }
                                val targetFile = File(pdfsDir, "$noteId.pdf")
                                val conv = DocumentToPdfConverter.convertDocumentToPdf(context, parsedUri, targetFile)
                                if (conv.isSuccess) {
                                    val res = conv.getOrThrow()
                                    NoteStorageManager.saveExtractedText(context, noteId, res.extractedText)
                                    Uri.fromFile(targetFile).toString()
                                } else {
                                    val fallbackUri = NoteStorageManager.copyPdfToInternal(context, parsedUri, noteId) ?: pdfUri
                                    coroutineScope.launch(Dispatchers.IO) {
                                        try {
                                            val extractRes = com.lernspace.app.core.document.DocumentTextExtractor.extractTextFromUri(context, parsedUri)
                                            val text = extractRes.getOrNull()?.text.orEmpty()
                                            if (text.isNotBlank()) {
                                                NoteStorageManager.saveExtractedText(context, noteId, text)
                                            }
                                        } catch (_: Exception) {}
                                    }
                                    fallbackUri
                                }
                            }
                        }
                    } else {
                        pdfUri
                    }
                    val timeStr = "Today, " + SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                    val newNote = NoteUiModel(
                        id = noteId,
                        title = title,
                        subject = if (canvasType == NoteCanvasType.INFINITE_SCRATCHPAD) "Quick Scratchpad" else (subject?.name ?: "General Study"),
                        date = timeStr,
                        snippet = when (canvasType) {
                            NoteCanvasType.DOC_DOCUMENT -> "Dokumen Teks (.doc)..."
                            NoteCanvasType.PDF_DOCUMENT -> "Dokumen ($pdfPages Halaman)..."
                            NoteCanvasType.INFINITE_SCRATCHPAD -> "Scratchpad Bebas..."
                            else -> "Catatan ${paperStyle.displayName}..."
                        },
                        subjectId = if (canvasType == NoteCanvasType.INFINITE_SCRATCHPAD) null else subject?.id,
                        topicId = if (canvasType == NoteCanvasType.INFINITE_SCRATCHPAD) null else topic?.id,
                        topicName = if (canvasType == NoteCanvasType.INFINITE_SCRATCHPAD) null else topic?.title,
                        canvasType = canvasType,
                        paperStyle = paperStyle,
                        pdfUri = finalPdfUri,
                        pdfTotalPages = pdfPages,
                        pages = mutableListOf(NotePageData(pageIndex = 0)),
                        isScratchpad = (canvasType == NoteCanvasType.INFINITE_SCRATCHPAD),
                        documentContent = if (canvasType == NoteCanvasType.DOC_DOCUMENT) "# $title\n\n" else ""
                    )
                    notes.add(0, newNote)
                    AcademicDatabaseManager.persistNote(newNote)
                    AcademicWorkspaceState.openNoteEditor(newNote)
                }
            }
        )
    }

    noteToEditLink?.let { targetNote ->
        com.lernspace.app.ui.workspace.components.EditNoteLinkDialog(
            note = targetNote,
            subjects = subjects,
            topics = topics,
            onDismiss = { noteToEditLink = null },
            onConfirm = { newTitle, selectedSubject, selectedTopic ->
                noteToEditLink = null
                AcademicWorkspaceState.updateNoteLinkAndTitle(
                    noteId = targetNote.id,
                    newTitle = newTitle,
                    subject = selectedSubject,
                    topic = selectedTopic
                )
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Workspace Note Card with Syllabus Sub-bab link
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun WorkspaceNoteCard(
    note: NoteUiModel,
    subjectColor: Color,
    isPinned: Boolean = false,
    onTogglePin: () -> Unit = {},
    onOpen: () -> Unit,
    onEditLink: () -> Unit,
    onViewInSyllabus: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    val thumbnailBitmap by produceState<ImageBitmap?>(initialValue = null, note.id, note.date) {
        value = withContext(Dispatchers.IO) {
            val file = NoteStorageManager.getThumbnailFile(context, note.id)
            if (file.exists()) {
                android.graphics.BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
            } else {
                null
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, LernspaceBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen),
        color = LernspaceSurfaceCard,
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top Accent Bar (Colored by Subject)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(subjectColor)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header: Subject Tag + Date + Options
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Subject Tag
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = subjectColor.copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (note.isScratchpad) {
                                    Icon(painterResource(R.drawable.ic_fn_pencil), null, tint = subjectColor, modifier = Modifier.size(11.dp))
                                } else {
                                    Icon(Icons.Filled.Folder, null, tint = subjectColor, modifier = Modifier.size(11.dp))
                                }
                                Text(
                                    text = note.subject,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subjectColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Date, Pin badge & Dropdown Menu
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isPinned) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = "Pinned",
                                    tint = AccentBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = note.date,
                                style = MaterialTheme.typography.labelSmall,
                                color = LernspaceTextSecondary
                            )

                            Box {
                                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(32.dp)) {
                                    Icon(painterResource(R.drawable.ic_fn_more), "Menu catatan", tint = LernspaceTextSecondary, modifier = Modifier.size(18.dp))
                                }

                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (isPinned) "Lepas Pin" else "Sematkan (Pin)") },
                                        leadingIcon = { Icon(Icons.Filled.PushPin, null, tint = AccentBlue, modifier = Modifier.size(16.dp)) },
                                        onClick = {
                                            showMenu = false
                                            onTogglePin()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Edit & Tautkan Silabus") },
                                        leadingIcon = { Icon(painterResource(R.drawable.ic_fn_pencil), null, tint = AccentBlue, modifier = Modifier.size(16.dp)) },
                                        onClick = {
                                            showMenu = false
                                            onEditLink()
                                        }
                                    )
                                    if (note.topicId != null) {
                                        DropdownMenuItem(
                                            text = { Text("View in Syllabus") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.MenuBook, null, modifier = Modifier.size(16.dp)) },
                                            onClick = {
                                                showMenu = false
                                                onViewInSyllabus()
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Delete Note", color = Color(0xFFEF4444)) },
                                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp)) },
                                        onClick = {
                                            showMenu = false
                                            onDelete()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Linked Sub-bab / Topic Badge (if linked to syllabus!)
                    if (note.topicName != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LernspaceSurfaceLow,
                            border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder.copy(alpha = 0.8f)),
                            modifier = Modifier.clickable { onViewInSyllabus() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(painterResource(R.drawable.ic_fn_bookmark), null, tint = subjectColor, modifier = Modifier.size(12.dp))
                                Text(
                                    text = "Sub-bab: ${note.topicName}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = LernspaceDark,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Note Title & Snippet + Optional Page-1 Thumbnail
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = note.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark,
                                maxLines = 2
                            )
                            Text(
                                text = note.displaySnippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = LernspaceTextSecondary,
                                maxLines = 2
                            )
                        }
                        thumbnailBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = "Preview Halaman 1",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 52.dp, height = 68.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, LernspaceBorder, RoundedCornerShape(8.dp))
                            )
                        }
                    }
                }

                // Bottom Action: Open Canvas Pill
                val noteBookmarkCount = note.pages.count { it.isBookmarked }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = when (note.canvasType) {
                                NoteCanvasType.DOC_DOCUMENT -> "Typed Document (.doc)"
                                NoteCanvasType.PDF_DOCUMENT -> "PDF Document (${note.pdfTotalPages} Pages)"
                                NoteCanvasType.INFINITE_SCRATCHPAD -> "Free Scratchpad"
                                else -> "Notebook (${note.pages.size} Pages)"
                            },
                            fontSize = 11.sp,
                            color = LernspaceTextSecondary
                        )
                        if (noteBookmarkCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = AccentBlue.copy(alpha = 0.1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_fn_bookmark),
                                        contentDescription = "Bookmark",
                                        tint = AccentBlue,
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Text(
                                        text = "$noteBookmarkCount",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AccentBlue
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (note.canvasType == NoteCanvasType.DOC_DOCUMENT) "Open Document" else "Open Canvas",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = subjectColor
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = subjectColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Create New Note (Linked to Subject/Topic or Freeform Scratchpad)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun CreateNoteDialog(
    subjects: List<com.lernspace.app.ui.learning.SubjectUi>,
    topics: List<com.lernspace.app.ui.learning.TopicUi>,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        subject: com.lernspace.app.ui.learning.SubjectUi?,
        topic: com.lernspace.app.ui.learning.TopicUi?,
        canvasType: NoteCanvasType,
        paperStyle: PaperStyle,
        pdfUri: String?,
        pdfPages: Int
    ) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var selectedCanvasType by remember { mutableStateOf(NoteCanvasType.PAGED_NOTE) }
    var selectedPaperStyle by remember { mutableStateOf(AppSettingsManager.defaultPaperStyle) }

    var selectedPdfUri by remember { mutableStateOf<String?>(null) }
    var selectedPdfName by remember { mutableStateOf<String?>(null) }
    var selectedPdfPages by remember { mutableIntStateOf(1) }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            try {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            val rawName = DocumentToPdfConverter.getFileName(context, it)
            val mime = context.contentResolver.getType(it)
            val baseName = rawName.substringBeforeLast('.')

            if (DocumentToPdfConverter.isPdf(rawName, mime)) {
                val pages = PdfNoteHelper.getPdfPageCount(context, it)
                selectedPdfUri = it.toString()
                selectedPdfName = baseName
                selectedPdfPages = pages
            } else {
                selectedPdfUri = it.toString()
                selectedPdfName = baseName
                selectedPdfPages = 1
            }
            if (title.isBlank()) {
                title = baseName
            }
        }
    }

    var selectedSubject by remember { mutableStateOf(subjects.firstOrNull()) }
    var selectedTopic by remember { mutableStateOf<com.lernspace.app.ui.learning.TopicUi?>(null) }

    val subjectTopics = remember(selectedSubject) {
        if (selectedSubject != null) {
            topics.filter { it.subjectId == selectedSubject!!.id }
        } else {
            emptyList()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            shadowElevation = 6.dp,
            modifier = Modifier.width(520.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Create New Note / Document", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        Text("Pilih format media di awal (terkunci permanen untuk konsistensi)", style = MaterialTheme.typography.labelSmall, color = LernspaceTextSecondary)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                // 1. FORMAT MEDIA SELECTOR (3 OPTIONS)
                Text("1. Pilih Format Media Kanvas:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = LernspaceDark)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Option A: Paged Note
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) Color(0xFFEFF6FF) else LernspaceSurfaceLow,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) AccentBlue else Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedCanvasType = NoteCanvasType.PAGED_NOTE }
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.AutoStories, null, tint = if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) AccentBlue else LernspaceDark, modifier = Modifier.size(20.dp))
                            Text("Buku Berhalaman", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                            Text("Page 1 of N", fontSize = 9.sp, color = LernspaceTextSecondary)
                        }
                    }

                    // Option B: Document Annotation (PDF, Word, PPTX, Text)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedCanvasType == NoteCanvasType.PDF_DOCUMENT) Color(0xFFEFF6FF) else LernspaceSurfaceLow,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (selectedCanvasType == NoteCanvasType.PDF_DOCUMENT) AccentBlue else Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedCanvasType = NoteCanvasType.PDF_DOCUMENT
                                if (selectedPdfUri == null) {
                                    pdfPickerLauncher.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                            "application/msword",
                                            "application/vnd.ms-powerpoint",
                                            "text/plain",
                                            "text/markdown",
                                            "*/*"
                                        )
                                    )
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Description, null, tint = if (selectedCanvasType == NoteCanvasType.PDF_DOCUMENT) AccentBlue else LernspaceDark, modifier = Modifier.size(20.dp))
                            Text("Anotasi Dokumen", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                            Text("PDF, Word, PPT", fontSize = 9.sp, color = LernspaceTextSecondary)
                        }
                    }

                    // Option C: Infinite Scratchpad
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedCanvasType == NoteCanvasType.INFINITE_SCRATCHPAD) Color(0xFFFEF3C7) else LernspaceSurfaceLow,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (selectedCanvasType == NoteCanvasType.INFINITE_SCRATCHPAD) AccentAmber else Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedCanvasType = NoteCanvasType.INFINITE_SCRATCHPAD }
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Draw, null, tint = if (selectedCanvasType == NoteCanvasType.INFINITE_SCRATCHPAD) AccentAmber else LernspaceDark, modifier = Modifier.size(20.dp))
                            Text("Scratchpad", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                            Text("Kanvas Bebas", fontSize = 9.sp, color = LernspaceTextSecondary)
                        }
                    }

                    // Option D: Native Document (.doc / GDocs style)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedCanvasType == NoteCanvasType.DOC_DOCUMENT) Color(0xFFEFF6FF) else LernspaceSurfaceLow,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (selectedCanvasType == NoteCanvasType.DOC_DOCUMENT) AccentBlue else Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedCanvasType = NoteCanvasType.DOC_DOCUMENT }
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Article, null, tint = if (selectedCanvasType == NoteCanvasType.DOC_DOCUMENT) AccentBlue else LernspaceDark, modifier = Modifier.size(20.dp))
                            Text("Dokumen .doc", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                            Text("Ketik ala GDocs", fontSize = 9.sp, color = LernspaceTextSecondary)
                        }
                    }
                }

                // 2. SUB-SELECTOR BASED ON TYPE
                if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Template Kertas (Terkunci Permanen):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceTextSecondary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PaperStyle.values().forEach { style ->
                                FilterChip(
                                    selected = selectedPaperStyle == style,
                                    onClick = { selectedPaperStyle = style },
                                    label = { Text(style.displayName, fontSize = 11.sp) },
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }
                    }
                } else if (selectedCanvasType == NoteCanvasType.PDF_DOCUMENT) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LernspaceSurfaceLow,
                        border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedPdfName ?: "Belum ada dokumen yang dipilih",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (selectedPdfUri != null) "$selectedPdfPages Halaman / Dokumen siap" else "Pilih file PDF, Word (.docx), PPT (.pptx), atau teks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LernspaceTextSecondary
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    pdfPickerLauncher.launch(
                                        arrayOf(
                                            "application/pdf",
                                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                            "application/msword",
                                            "application/vnd.ms-powerpoint",
                                            "text/plain",
                                            "text/markdown",
                                            "*/*"
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(if (selectedPdfUri != null) "Ganti Dokumen" else "Pilih Dokumen", fontSize = 11.sp)
                            }
                        }
                    }
                }

                // 3. TITLE INPUT
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Catatan") },
                    placeholder = { Text("e.g. Action Potential & Ion Flux") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                // 4. SUBJECT SELECTOR
                if (selectedCanvasType != NoteCanvasType.INFINITE_SCRATCHPAD) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Hubungkan ke Mata Kuliah:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceTextSecondary)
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

                    // 5. TOPIC SELECTOR
                    if (subjectTopics.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Hubungkan ke Sub-bab / Topik (Opsional):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LernspaceTextSecondary)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(subjectTopics) { top ->
                                    FilterChip(
                                        selected = selectedTopic == top,
                                        onClick = {
                                            selectedTopic = if (selectedTopic == top) null else top
                                            if (title.isBlank() && selectedTopic != null) {
                                                title = top.title
                                            }
                                        },
                                        label = { Text(top.title, fontSize = 10.sp) },
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = !(selectedCanvasType == NoteCanvasType.PDF_DOCUMENT && selectedPdfUri == null),
                        onClick = {
                            val finalTitle = title.ifBlank {
                                when (selectedCanvasType) {
                                    NoteCanvasType.DOC_DOCUMENT -> if (selectedTopic != null) "Dokumen · ${selectedTopic?.title}" else "Dokumen Teks Baru"
                                    NoteCanvasType.PDF_DOCUMENT -> selectedPdfName ?: "Dokumen PDF"
                                    NoteCanvasType.INFINITE_SCRATCHPAD -> "Untitled Scratchpad"
                                    NoteCanvasType.PAGED_NOTE -> selectedTopic?.title ?: "Buku Catatan"
                                }
                            }
                            onConfirm(
                                finalTitle.trim(),
                                selectedSubject,
                                selectedTopic,
                                selectedCanvasType,
                                selectedPaperStyle,
                                selectedPdfUri,
                                selectedPdfPages
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                    ) {
                        Text(if (selectedCanvasType == NoteCanvasType.DOC_DOCUMENT) "Buka Dokumen" else "Buka Kanvas")
                    }
                }
            }
        }
    }
}
