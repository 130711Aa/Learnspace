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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.lernspace.app.data.local.NoteThumbnailCache
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.cover.CoverPalette
import com.lernspace.app.ui.workspace.cover.CoverStyle
import com.lernspace.app.ui.workspace.cover.NotebookCoverCanvas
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
    var noteToEditCover by remember { mutableStateOf<NoteUiModel?>(null) }
    var coverRevision by remember { mutableIntStateOf(0) }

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

                    // ── Portable .learnspace note package -> Restore full editable note! ──
                    if (com.lernspace.app.data.local.LearnspaceNotePackage.isLearnspacePackage(rawName, mime)) {
                        val importedNote = withContext(Dispatchers.IO) {
                            com.lernspace.app.data.local.LearnspaceNotePackage.importNoteFromPackage(context, pickedUri)
                        }.getOrThrow()
                        notes.add(0, importedNote)
                        AcademicDatabaseManager.persistNote(importedNote)
                        AcademicWorkspaceState.openNoteEditor(importedNote)
                        android.widget.Toast.makeText(
                            context,
                            "Catatan '${importedNote.title}' berhasil diimpor",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                        return@launch
                    }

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
        sortOrder,
        coverRevision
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
                    focusedContainerColor = LernspaceSurfaceCard,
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

        HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

        // ── Main Content Area: Notes Shelf ────────────────────────────────────
        if (filteredNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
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
                columns = GridCells.Adaptive(minSize = 185.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(
                    items = filteredNotes,
                    key = { "${it.id}_${it.title}_${it.subjectId}_${it.topicId}_${it.coverStyle}_${it.coverColorArgb}" }
                ) { note ->
                    val matchingSubject = subjects.find { it.id == note.subjectId }
                    val subjectColor = matchingSubject?.color ?: if (note.isScratchpad) Color(0xFF64748B) else AccentBlue

                    WorkspaceNoteCard(
                        note = note,
                        subjectColor = subjectColor,
                        coverRevision = coverRevision,
                        isPinned = pinnedIds.contains(note.id),
                        onTogglePin = { AppSettingsManager.togglePinNote(note.id) },
                        onOpen = { AcademicWorkspaceState.openNoteEditor(note) },
                        onEditCover = { noteToEditCover = note },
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
            onConfirm = { title, subject, topic, canvasType, paperStyle, paperColor, pdfUri, pdfPages, coverStyle, coverColorArgb, customCoverUri ->
                showNewNoteDialog = false
                coroutineScope.launch {
                    val noteId = UUID.randomUUID().toString()
                    if (coverStyle == CoverStyle.CUSTOM_IMAGE && customCoverUri != null) {
                        withContext(Dispatchers.IO) {
                            NoteStorageManager.saveCoverImage(context, noteId, customCoverUri)
                        }
                    }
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
                        paperColor = paperColor,
                        coverStyle = coverStyle.name,
                        coverColorArgb = coverColorArgb,
                        pdfUri = finalPdfUri,
                        pdfTotalPages = pdfPages,
                        pages = if (canvasType == NoteCanvasType.PAGED_NOTE && coverStyle != CoverStyle.NONE) {
                            mutableListOf(NotePageData(pageIndex = 0, label = "Cover"), NotePageData(pageIndex = 1))
                        } else {
                            mutableListOf(NotePageData(pageIndex = 0))
                        },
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

    noteToEditCover?.let { targetNote ->
        EditCoverDialog(
            note = targetNote,
            onDismiss = { noteToEditCover = null },
            onConfirm = { newStyle, newColorArgb, customUri ->
                noteToEditCover = null
                coroutineScope.launch {
                    if (newStyle == CoverStyle.CUSTOM_IMAGE && customUri != null) {
                        withContext(Dispatchers.IO) {
                            NoteStorageManager.saveCoverImage(context, targetNote.id, customUri)
                        }
                    }
                    val idx = notes.indexOfFirst { it.id == targetNote.id }
                    if (idx >= 0) {
                        val current = notes[idx]
                        val wasNoCover = CoverStyle.fromString(current.coverStyle) == CoverStyle.NONE
                        val nowHasCover = newStyle != CoverStyle.NONE
                        if (wasNoCover && nowHasCover && current.canvasType == NoteCanvasType.PAGED_NOTE) {
                            AcademicDatabaseManager.ensureNoteLoaded(current)
                            current.pages.add(0, NotePageData(pageIndex = 0, label = "Cover"))
                            current.pages.forEachIndexed { pageIdx, page -> page.pageIndex = pageIdx }
                        }
                        val updated = current.copy(
                            coverStyle = newStyle.name,
                            coverColorArgb = newColorArgb
                        )
                        notes[idx] = updated
                        coverRevision++
                        AcademicDatabaseManager.persistNote(updated, immediate = true)
                    }
                }
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: GoodNotes-Style Portrait Bookshelf Card
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun WorkspaceNoteCard(
    note: NoteUiModel,
    subjectColor: Color,
    coverRevision: Int = 0,
    isPinned: Boolean = false,
    onTogglePin: () -> Unit = {},
    onOpen: () -> Unit,
    onEditCover: () -> Unit = {},
    onEditLink: () -> Unit,
    onViewInSyllabus: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val coverStyle = remember(note.coverStyle) { CoverStyle.fromString(note.coverStyle) }
    val resolvedCoverColor = remember(note.coverColorArgb, subjectColor) {
        CoverPalette.resolveColor(note.coverColorArgb, subjectColor)
    }

    val customCoverBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        note.id,
        note.coverStyle,
        note.date,
        coverRevision
    ) {
        value = if (coverStyle == CoverStyle.CUSTOM_IMAGE) {
            withContext(Dispatchers.IO) {
                val file = NoteStorageManager.getCoverFile(context, note.id)
                if (file.exists()) {
                    NoteThumbnailCache.getOrLoad(
                        cacheKey = "cover_${note.id}_${file.lastModified()}",
                        file = file,
                        maxDim = 1080
                    )
                } else {
                    null
                }
            }
        } else {
            null
        }
    }

    val pageThumbBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        note.id,
        note.coverStyle,
        note.date
    ) {
        value = if (coverStyle == CoverStyle.NONE) {
            withContext(Dispatchers.IO) {
                val file = NoteStorageManager.getThumbnailFile(context, note.id)
                if (file.exists()) {
                    NoteStorageManager(context).ensureHiResThumbnail(note.id)
                    NoteThumbnailCache.getOrLoad(
                        cacheKey = "thumb_${note.id}_${file.lastModified()}",
                        file = file,
                        maxDim = 1400
                    )
                } else {
                    null
                }
            }
        } else {
            null
        }
    }

    val coverStrokesBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        note.id,
        note.coverStyle,
        note.date,
        note.pages.firstOrNull()?.strokes?.size
    ) {
        value = if (coverStyle != CoverStyle.NONE) {
            withContext(Dispatchers.IO) {
                val file = NoteStorageManager.getCoverStrokesFile(context, note.id)
                if (file.exists()) {
                    NoteStorageManager(context).ensureHiResThumbnail(note.id)
                    NoteThumbnailCache.getOrLoad(
                        cacheKey = "strokes_${note.id}_${file.lastModified()}",
                        file = file,
                        maxDim = 1400
                    )
                } else {
                    null
                }
            }
        } else {
            null
        }
    }

    val noteBookmarkCount = note.pages.count { it.isBookmarked }
    val bookShape = RoundedCornerShape(
        topStart = 4.dp,
        bottomStart = 4.dp,
        topEnd = 12.dp,
        bottomEnd = 12.dp
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Portrait Book Cover (3:4 Aspect Ratio)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .clip(bookShape)
                .border(1.dp, LernspaceBorder, bookShape),
            shape = bookShape,
            color = LernspaceSurfaceCard,
            shadowElevation = 3.dp
        ) {
            val canUseCover = note.canvasType == NoteCanvasType.PAGED_NOTE
            Box(modifier = Modifier.fillMaxSize()) {
                if (!canUseCover || coverStyle == CoverStyle.NONE) {
                    if (canUseCover && pageThumbBitmap != null) {
                        Image(
                            bitmap = pageThumbBitmap!!,
                            contentDescription = note.title,
                            contentScale = ContentScale.Crop,
                            filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White)
                                .padding(14.dp),
                            contentAlignment = Alignment.TopStart
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .width(28.dp)
                                        .height(3.dp)
                                        .background(subjectColor, RoundedCornerShape(2.dp))
                                )
                                Text(
                                    text = note.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LernspaceDark,
                                    maxLines = 3,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Text(
                                    text = note.displaySnippet,
                                    fontSize = 10.sp,
                                    color = LernspaceTextSecondary,
                                    maxLines = 4,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    NotebookCoverCanvas(
                        coverStyle = coverStyle,
                        accentColor = resolvedCoverColor,
                        title = note.title,
                        subjectName = note.subject,
                        customImageBitmap = customCoverBitmap,
                        showCoverTypography = false,
                        isEditorCanvas = false,
                        modifier = Modifier.fillMaxSize()
                    )
                    coverStrokesBitmap?.let { strokesBmp ->
                        Image(
                            bitmap = strokesBmp,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Top-right action & pin badges
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPinned) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.90f),
                            shadowElevation = 1.dp
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned",
                                tint = AccentBlue,
                                modifier = Modifier
                                    .padding(5.dp)
                                    .size(12.dp)
                            )
                        }
                    }

                    if (noteBookmarkCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.90f),
                            shadowElevation = 1.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_fn_bookmark),
                                    contentDescription = "Bookmark",
                                    tint = AccentBlue,
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = "$noteBookmarkCount",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentBlue
                                )
                            }
                        }
                    }

                    Box {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.90f),
                            shadowElevation = 1.dp,
                            modifier = Modifier
                                .size(26.dp)
                                .clickable { showMenu = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painterResource(R.drawable.ic_fn_more),
                                    contentDescription = "Menu catatan",
                                    tint = Color(0xFF18181B),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            if (canUseCover) {
                                DropdownMenuItem(
                                    text = { Text("Ubah Cover") },
                                    leadingIcon = { Icon(Icons.Filled.Palette, null, tint = AccentBlue, modifier = Modifier.size(16.dp)) },
                                    onClick = {
                                        showMenu = false
                                        onEditCover()
                                    }
                                )
                            }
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

                // Bottom-right media / page badge
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = when (note.canvasType) {
                            NoteCanvasType.DOC_DOCUMENT -> "DOC"
                            NoteCanvasType.PDF_DOCUMENT -> "PDF · ${note.pdfTotalPages}p"
                            NoteCanvasType.INFINITE_SCRATCHPAD -> "SCRATCH"
                            else -> "${note.pages.size}p"
                        },
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Book Title & Metadata below cover (GoodNotes bookshelf style)
        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = note.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(note.subject)
                    if (!note.topicName.isNullOrBlank()) {
                        append(" · ")
                        append(note.topicName)
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = LernspaceTextSecondary,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(
                text = note.date,
                fontSize = 10.sp,
                color = LernspaceTextSecondary.copy(alpha = 0.8f),
                maxLines = 1
            )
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
        paperColor: PaperColor,
        pdfUri: String?,
        pdfPages: Int,
        coverStyle: CoverStyle,
        coverColorArgb: Long?,
        customCoverUri: Uri?
    ) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var selectedCanvasType by remember { mutableStateOf(NoteCanvasType.PAGED_NOTE) }
    var selectedPaperStyle by remember { mutableStateOf(AppSettingsManager.defaultPaperStyle) }
    var selectedPaperColor by remember { mutableStateOf(AppSettingsManager.defaultPaperColor) }
    var selectedCoverStyle by remember { mutableStateOf(CoverStyle.MINIMAL_SPINE) }
    var selectedCoverColorArgb by remember { mutableStateOf<Long?>(CoverPalette.swatches.first()) }
    var selectedCustomCoverUri by remember { mutableStateOf<Uri?>(null) }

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
            modifier = Modifier
                .width(560.dp)
                .heightIn(max = 700.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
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
                if (selectedCanvasType == NoteCanvasType.PAGED_NOTE || selectedCanvasType == NoteCanvasType.INFINITE_SCRATCHPAD) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) {
                                    "Jenis Kertas (Terkunci Permanen):"
                                } else {
                                    "Jenis Kertas Scratchpad (Bisa diubah nanti):"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceTextSecondary
                            )
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PaperStyle.values().forEach { style ->
                                    FilterChip(
                                        selected = selectedPaperStyle == style,
                                        onClick = { selectedPaperStyle = style },
                                        label = {
                                            Text(
                                                text = style.displayName,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Warna Kertas:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceTextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PaperColor.values().forEach { colorOption ->
                                    val isSelected = selectedPaperColor == colorOption
                                    val swatchColor = if (colorOption == PaperColor.WARM_CREAM) Color(0xFFFDF8EC) else Color(0xFFFCFCFD)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { selectedPaperColor = colorOption },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchColor)
                                                    .border(1.dp, Color(0xFFCBD5E1), CircleShape)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = colorOption.displayName,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        },
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                }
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
                            item {
                                FilterChip(
                                    selected = selectedSubject == null,
                                    onClick = {
                                        selectedSubject = null
                                        selectedTopic = null
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.LinkOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    label = { Text("Tanpa Subjek", fontSize = 11.sp) },
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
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

                // 6. DIGITAL COVER PICKER (Only for Paged Notes)
                if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) {
                    CoverPickerSection(
                        title = title.ifBlank { "Judul Buku" },
                        subjectName = selectedSubject?.name ?: "General Study",
                        selectedCoverStyle = selectedCoverStyle,
                        selectedColorArgb = selectedCoverColorArgb,
                        customCoverUri = selectedCustomCoverUri,
                        onSelectStyle = { selectedCoverStyle = it },
                        onSelectColor = { selectedCoverColorArgb = it },
                        onPickCustomUri = { uri ->
                            selectedCustomCoverUri = uri
                            selectedCoverStyle = CoverStyle.CUSTOM_IMAGE
                        }
                    )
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
                            val effectiveCoverStyle = if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) selectedCoverStyle else CoverStyle.NONE
                            val effectiveCoverColor = if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) selectedCoverColorArgb else null
                            val effectiveCustomUri = if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) selectedCustomCoverUri else null
                            onConfirm(
                                finalTitle.trim(),
                                selectedSubject,
                                selectedTopic,
                                selectedCanvasType,
                                selectedPaperStyle,
                                selectedPaperColor,
                                selectedPdfUri,
                                selectedPdfPages,
                                effectiveCoverStyle,
                                effectiveCoverColor,
                                effectiveCustomUri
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

@Composable
private fun CoverPickerSection(
    title: String,
    subjectName: String,
    selectedCoverStyle: CoverStyle,
    selectedColorArgb: Long?,
    customCoverUri: Uri?,
    onSelectStyle: (CoverStyle) -> Unit,
    onSelectColor: (Long) -> Unit,
    onPickCustomUri: (Uri) -> Unit
) {
    val context = LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { onPickCustomUri(it) }
    }

    val customPreviewBitmap by produceState<ImageBitmap?>(initialValue = null, customCoverUri) {
        value = if (customCoverUri != null) {
            withContext(Dispatchers.IO) {
                NoteThumbnailCache.decodeSampledUri(context, customCoverUri, maxDim = 600)
            }
        } else {
            null
        }
    }

    val accentColor = CoverPalette.resolveColor(selectedColorArgb, AccentBlue)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Sampul Buku Digital (Halaman 0):",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = LernspaceTextSecondary
            )
            OutlinedButton(
                onClick = { imagePicker.launch("image/*") },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Filled.Image, null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Upload Galeri", fontSize = 11.sp)
            }
        }

        // Preset Cover Thumbnails Row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(CoverStyle.selectablePresets) { style ->
                val isSelected = selectedCoverStyle == style
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.clickable { onSelectStyle(style) }
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) AccentBlue else LernspaceBorder
                        ),
                        modifier = Modifier.size(width = 66.dp, height = 88.dp)
                    ) {
                        if (style == CoverStyle.NONE) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFFFAFAFA)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Polos", fontSize = 10.sp, color = LernspaceTextSecondary)
                            }
                        } else {
                            NotebookCoverCanvas(
                                coverStyle = style,
                                accentColor = accentColor,
                                title = title,
                                subjectName = subjectName,
                                showCoverTypography = false,
                                isEditorCanvas = false
                            )
                        }
                    }
                    Text(
                        text = style.displayName,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) AccentBlue else LernspaceTextSecondary
                    )
                }
            }

            if (customPreviewBitmap != null || selectedCoverStyle == CoverStyle.CUSTOM_IMAGE) {
                item {
                    val isSelected = selectedCoverStyle == CoverStyle.CUSTOM_IMAGE
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable { onSelectStyle(CoverStyle.CUSTOM_IMAGE) }
                    ) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) AccentBlue else LernspaceBorder
                            ),
                            modifier = Modifier.size(width = 66.dp, height = 88.dp)
                        ) {
                            NotebookCoverCanvas(
                                coverStyle = CoverStyle.CUSTOM_IMAGE,
                                accentColor = accentColor,
                                title = title,
                                subjectName = subjectName,
                                customImageBitmap = customPreviewBitmap,
                                showCoverTypography = false,
                                isEditorCanvas = false
                            )
                        }
                        Text(
                            text = "Custom",
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) AccentBlue else LernspaceTextSecondary
                        )
                    }
                }
            }
        }

        // Accent Color Swatches
        if (selectedCoverStyle != CoverStyle.NONE && selectedCoverStyle != CoverStyle.CUSTOM_IMAGE) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CoverPalette.swatches) { swatch ->
                    val isSelected = selectedColorArgb == swatch
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(swatch.toInt()))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) Color.White else LernspaceBorder,
                                shape = CircleShape
                            )
                            .clickable { onSelectColor(swatch) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditCoverDialog(
    note: NoteUiModel,
    onDismiss: () -> Unit,
    onConfirm: (CoverStyle, Long?, Uri?) -> Unit
) {
    var selectedStyle by remember { mutableStateOf(CoverStyle.fromString(note.coverStyle)) }
    var selectedColorArgb by remember { mutableStateOf(note.coverColorArgb ?: CoverPalette.swatches.first()) }
    var customUri by remember { mutableStateOf<Uri?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            shadowElevation = 6.dp,
            modifier = Modifier.width(520.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ubah Cover · ${note.title}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                CoverPickerSection(
                    title = note.title,
                    subjectName = note.subject,
                    selectedCoverStyle = selectedStyle,
                    selectedColorArgb = selectedColorArgb,
                    customCoverUri = customUri,
                    onSelectStyle = { selectedStyle = it },
                    onSelectColor = { selectedColorArgb = it },
                    onPickCustomUri = {
                        customUri = it
                        selectedStyle = CoverStyle.CUSTOM_IMAGE
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(selectedStyle, selectedColorArgb, customUri) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                    ) {
                        Text("Simpan Cover")
                    }
                }
            }
        }
    }
}
