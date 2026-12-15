package com.lernspace.app.ui.workspace

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    var showNewNoteTypeMenu by remember { mutableStateOf(false) }
    var pendingNewNoteType by remember { mutableStateOf<NoteCanvasType?>(null) }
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

        Box {
            Button(
                onClick = { showNewNoteTypeMenu = true },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
            ) {
                Icon(painterResource(R.drawable.ic_fn_note), contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("New Note", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(3.dp))
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(15.dp))
            }

            NewNoteTypeDropdownMenu(
                expanded = showNewNoteTypeMenu,
                onDismissRequest = { showNewNoteTypeMenu = false },
                onSelectType = { type ->
                    showNewNoteTypeMenu = false
                    pendingNewNoteType = type
                }
            )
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
                    var showEmptyNewNoteMenu by remember { mutableStateOf(false) }
                    Box {
                        Button(
                            onClick = { showEmptyNewNoteMenu = true },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                        ) {
                            Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create First Note")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Filled.KeyboardArrowDown, null, modifier = Modifier.size(16.dp))
                        }
                        NewNoteTypeDropdownMenu(
                            expanded = showEmptyNewNoteMenu,
                            onDismissRequest = { showEmptyNewNoteMenu = false },
                            onSelectType = { type ->
                                showEmptyNewNoteMenu = false
                                pendingNewNoteType = type
                            }
                        )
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

    // ── Dialog: Create New Note (step 2 preferences after selecting type) ──
    pendingNewNoteType?.let { chosenCanvasType ->
        CreateNoteDialog(
            initialCanvasType = chosenCanvasType,
            subjects = subjects,
            topics = topics,
            onDismiss = { pendingNewNoteType = null },
            onConfirm = { title, subject, topic, canvasType, paperStyle, paperColor, paperSize, paperOrientation, paperLineSpacing, isDarkPaper, pdfUri, pdfPages, coverStyle, coverColorArgb, customCoverUri ->
                pendingNewNoteType = null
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
                        paperSize = paperSize,
                        paperOrientation = paperOrientation,
                        paperLineSpacing = paperLineSpacing,
                        isDarkPaper = isDarkPaper,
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
private fun NewNoteTypeDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onSelectType: (NoteCanvasType) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        containerColor = Color.White,
        shape = RoundedCornerShape(12.dp)
    ) {
        val noteTypeItems = listOf(
            Triple(NoteCanvasType.PAGED_NOTE, Icons.Filled.AutoStories, "Buku Berhalaman"),
            Triple(NoteCanvasType.INFINITE_SCRATCHPAD, Icons.Filled.Draw, "Scratchpad"),
            Triple(NoteCanvasType.DOC_DOCUMENT, Icons.AutoMirrored.Filled.Article, "Dokumen (.doc)"),
            Triple(NoteCanvasType.PDF_DOCUMENT, Icons.Filled.Description, "Anotasi PDF")
        )
        noteTypeItems.forEach { (type, icon, label) ->
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = LernspaceDark,
                        modifier = Modifier.size(18.dp)
                    )
                },
                text = {
                    Text(
                        text = label,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = LernspaceDark
                    )
                },
                onClick = { onSelectType(type) }
            )
        }
    }
}

@Composable
private fun CreateNoteDialog(
    initialCanvasType: NoteCanvasType,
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
        paperSize: PaperSize,
        paperOrientation: PaperOrientation,
        paperLineSpacing: Float,
        isDarkPaper: Boolean,
        pdfUri: String?,
        pdfPages: Int,
        coverStyle: CoverStyle,
        coverColorArgb: Long?,
        customCoverUri: Uri?
    ) -> Unit
) {
    val context = LocalContext.current
    val selectedCanvasType = initialCanvasType
    var title by remember { mutableStateOf("") }
    var selectedPaperStyle by remember { mutableStateOf(AppSettingsManager.defaultPaperStyle) }
    var selectedPaperColor by remember { mutableStateOf(AppSettingsManager.defaultPaperColor) }
    var selectedPaperSize by remember { mutableStateOf(PaperSize.A4) }
    var selectedOrientation by remember { mutableStateOf(PaperOrientation.PORTRAIT) }
    var selectedLineSpacing by remember { mutableFloatStateOf(CanvasConstants.RULED_LINE_SPACING) }
    var selectedIsDarkPaper by remember { mutableStateOf(false) }

    var selectedCoverStyle by remember { mutableStateOf(CoverStyle.MINIMAL_SPINE) }
    var selectedCoverColorArgb by remember { mutableStateOf<Long?>(CoverPalette.swatches.first()) }
    var selectedCustomCoverUri by remember { mutableStateOf<Uri?>(null) }
    var showPaperSizeMenu by remember { mutableStateOf(false) }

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

    val customPreviewBitmap by produceState<ImageBitmap?>(initialValue = null, selectedCustomCoverUri) {
        value = if (selectedCustomCoverUri != null) {
            withContext(Dispatchers.IO) {
                NoteThumbnailCache.decodeSampledUri(context, selectedCustomCoverUri!!, maxDim = 600)
            }
        } else {
            null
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

    val supportsPaperTemplate = selectedCanvasType == NoteCanvasType.PAGED_NOTE ||
        selectedCanvasType == NoteCanvasType.INFINITE_SCRATCHPAD
    val canConfirm = !(selectedCanvasType == NoteCanvasType.PDF_DOCUMENT && selectedPdfUri == null)

    val dialogTitle = when (selectedCanvasType) {
        NoteCanvasType.PAGED_NOTE -> "Template Catatan"
        NoteCanvasType.INFINITE_SCRATCHPAD -> "Scratchpad Baru"
        NoteCanvasType.DOC_DOCUMENT -> "Dokumen Teks"
        NoteCanvasType.PDF_DOCUMENT -> "Anotasi Dokumen"
    }

    fun submitNote() {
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
            selectedPaperSize,
            selectedOrientation,
            selectedLineSpacing,
            selectedIsDarkPaper,
            selectedPdfUri,
            selectedPdfPages,
            effectiveCoverStyle,
            effectiveCoverColor,
            effectiveCustomUri
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 12.dp,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = 720.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // ── Top Bar: Batal | Title | Buat ─────────────────────────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Batal", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = AccentBlue)
                    }
                    Text(
                        text = dialogTitle,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LernspaceDark
                    )
                    TextButton(
                        enabled = canConfirm,
                        onClick = { submitNote() }
                    ) {
                        Text(
                            text = if (selectedCanvasType == NoteCanvasType.DOC_DOCUMENT) "Buka" else "Buat",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (canConfirm) AccentBlue else LernspaceTextSecondary.copy(alpha = 0.45f)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // ── 1. LIVE PREVIEW HEADER (Cover & Paper) ────────────────
                    if (supportsPaperTemplate) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Cover",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LernspaceTextSecondary
                                    )
                                    val coverAccent = CoverPalette.resolveColor(selectedCoverColorArgb, AccentBlue)
                                    Surface(
                                        shape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                                        shadowElevation = 4.dp,
                                        border = BorderStroke(0.8.dp, Color(0xFFE2E8F0)),
                                        modifier = Modifier.size(width = 74.dp, height = 100.dp)
                                    ) {
                                        if (selectedCoverStyle == CoverStyle.NONE) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color(0xFFF8FAFC)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    "Polos",
                                                    fontSize = 10.sp,
                                                    color = LernspaceTextSecondary
                                                )
                                            }
                                        } else {
                                            NotebookCoverCanvas(
                                                coverStyle = selectedCoverStyle,
                                                accentColor = coverAccent,
                                                title = title.ifBlank { "Catatan" },
                                                subjectName = selectedSubject?.name ?: "Study",
                                                customImageBitmap = customPreviewBitmap,
                                                showCoverTypography = false,
                                                isEditorCanvas = false
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(38.dp))
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Paper",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AccentBlue
                                )
                                val aspectRatio = if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) {
                                    val w = if (selectedOrientation == PaperOrientation.LANDSCAPE) selectedPaperSize.portraitHeight else selectedPaperSize.portraitWidth
                                    val h = if (selectedOrientation == PaperOrientation.LANDSCAPE) selectedPaperSize.portraitWidth else selectedPaperSize.portraitHeight
                                    (w / h).coerceIn(0.6f, 1.55f)
                                } else {
                                    0.74f
                                }
                                val previewHeight = if (aspectRatio > 1f) 76.dp else 100.dp
                                val previewWidth = previewHeight * aspectRatio
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    shadowElevation = 4.dp,
                                    border = BorderStroke(0.8.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.size(width = previewWidth, height = previewHeight)
                                ) {
                                    PaperTemplateMiniPreview(
                                        paperStyle = selectedPaperStyle,
                                        paperColor = selectedPaperColor,
                                        isDarkPaper = selectedIsDarkPaper,
                                        lineSpacing = selectedLineSpacing
                                    )
                                }
                            }
                        }
                    }

                    // ── 2. PDF / DOCUMENT PICKER (for PDF_DOCUMENT) ───────────
                    if (selectedCanvasType == NoteCanvasType.PDF_DOCUMENT) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = selectedPdfName ?: "Belum ada file dipilih",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = LernspaceDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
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
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(if (selectedPdfUri != null) "Ganti File" else "Pilih File", fontSize = 12.sp)
                            }
                        }
                    }

                    // ── 3. PREFERENCES ROWS (directly on white surface) ───────
                    if (supportsPaperTemplate) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Size & Orientation Row (Paged Notes)
                            if (selectedCanvasType == NoteCanvasType.PAGED_NOTE) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Size",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LernspaceTextSecondary,
                                        modifier = Modifier.width(116.dp)
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFFF8FAFC),
                                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { showPaperSizeMenu = true }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = selectedPaperSize.displayName,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = LernspaceDark
                                                )
                                                Icon(
                                                    Icons.Filled.KeyboardArrowDown,
                                                    contentDescription = null,
                                                    tint = LernspaceTextSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = showPaperSizeMenu,
                                            onDismissRequest = { showPaperSizeMenu = false },
                                            containerColor = Color.White
                                        ) {
                                            PaperSize.values().forEach { sz ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            sz.displayName,
                                                            fontSize = 13.sp,
                                                            fontWeight = if (sz == selectedPaperSize) FontWeight.SemiBold else FontWeight.Normal,
                                                            color = if (sz == selectedPaperSize) AccentBlue else LernspaceDark
                                                        )
                                                    },
                                                    trailingIcon = {
                                                        if (sz == selectedPaperSize) {
                                                            Icon(Icons.Filled.Check, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                                                        }
                                                    },
                                                    onClick = {
                                                        selectedPaperSize = sz
                                                        showPaperSizeMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // Portrait / Landscape segmented toggle
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFF1F5F9),
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            listOf(
                                                PaperOrientation.PORTRAIT to Pair(11.dp, 15.dp),
                                                PaperOrientation.LANDSCAPE to Pair(15.dp, 11.dp)
                                            ).forEach { (orient, dims) ->
                                                val active = selectedOrientation == orient
                                                Box(
                                                    modifier = Modifier
                                                        .size(width = 32.dp, height = 28.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(if (active) Color.White else Color.Transparent)
                                                        .clickable { selectedOrientation = orient },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(width = dims.first, height = dims.second)
                                                            .border(
                                                                width = 1.5.dp,
                                                                color = if (active) AccentBlue else LernspaceTextSecondary,
                                                                shape = RoundedCornerShape(2.dp)
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Background Color Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Background Color",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = LernspaceTextSecondary,
                                    modifier = Modifier.width(116.dp)
                                )
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val colorChoices = listOf(
                                        Triple(PaperColor.SOFT_WHITE, false, Color(0xFFFCFCFD)),
                                        Triple(PaperColor.WARM_CREAM, false, Color(0xFFFDF8EC)),
                                        Triple(PaperColor.SOFT_WHITE, true, Color(0xFF131822))
                                    )
                                    colorChoices.forEach { (pColor, darkFlag, swatchBg) ->
                                        val isSelected = selectedIsDarkPaper == darkFlag &&
                                            (darkFlag || selectedPaperColor == pColor)
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(swatchBg)
                                                .border(
                                                    width = if (isSelected) 2.dp else 1.dp,
                                                    color = if (isSelected) AccentBlue else Color(0xFFCBD5E1),
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    selectedIsDarkPaper = darkFlag
                                                    selectedPaperColor = pColor
                                                }
                                        )
                                    }
                                }
                                val activeHex = when {
                                    selectedIsDarkPaper -> "#131822"
                                    selectedPaperColor == PaperColor.WARM_CREAM -> "#FDF8EC"
                                    else -> "#FCFCFD"
                                }
                                val activeSwatch = when {
                                    selectedIsDarkPaper -> Color(0xFF131822)
                                    selectedPaperColor == PaperColor.WARM_CREAM -> Color(0xFFFDF8EC)
                                    else -> Color(0xFFFCFCFD)
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(activeSwatch)
                                                .border(0.8.dp, Color(0xFFCBD5E1), RoundedCornerShape(3.dp))
                                        )
                                        Text(activeHex, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = LernspaceDark)
                                    }
                                }
                            }

                            // Spacing Slider Row
                            if (selectedPaperStyle != PaperStyle.BLANK) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Spacing",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LernspaceTextSecondary,
                                        modifier = Modifier.width(116.dp)
                                    )
                                    Slider(
                                        value = selectedLineSpacing,
                                        onValueChange = { selectedLineSpacing = it },
                                        valueRange = 36f..96f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = AccentBlue,
                                            activeTrackColor = AccentBlue,
                                            inactiveTrackColor = Color(0xFFE2E8F0)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(28.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFF8FAFC),
                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                                    ) {
                                        Text(
                                            text = "${selectedLineSpacing.toInt()} dp",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = LernspaceDark,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // ── 4. TEMPLATE GALLERY (Flat on surface, no box/tag) ──
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Template",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceDark
                            )

                            val templateOrder = listOf(
                                PaperStyle.BLANK to "Blank",
                                PaperStyle.DOTTED to "Dot Grid",
                                PaperStyle.RULED to "Ruled",
                                PaperStyle.GRID to "Math Grid",
                                PaperStyle.CORNELL to "Cornell"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                templateOrder.forEach { (style, shortLabel) ->
                                    val isSelected = selectedPaperStyle == style
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .width(84.dp)
                                            .clickable { selectedPaperStyle = style }
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            shadowElevation = if (isSelected) 3.dp else 1.dp,
                                            border = BorderStroke(
                                                width = if (isSelected) 2.dp else 1.dp,
                                                color = if (isSelected) AccentBlue else Color(0xFFE2E8F0)
                                            ),
                                            modifier = Modifier.size(width = 84.dp, height = 108.dp)
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize()) {
                                                PaperTemplateMiniPreview(
                                                    paperStyle = style,
                                                    paperColor = selectedPaperColor,
                                                    isDarkPaper = selectedIsDarkPaper,
                                                    lineSpacing = selectedLineSpacing
                                                )
                                                if (isSelected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomCenter)
                                                            .padding(bottom = 6.dp)
                                                            .size(16.dp)
                                                            .clip(CircleShape)
                                                            .background(AccentBlue),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.Check,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = shortLabel,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSelected) AccentBlue else LernspaceTextSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ── 5. TITLE & SUBJECT/TOPIC (Flat on white surface) ──────
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Judul") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )

                        if (selectedCanvasType != NoteCanvasType.INFINITE_SCRATCHPAD && subjects.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = selectedSubject == null,
                                        onClick = {
                                            selectedSubject = null
                                            selectedTopic = null
                                        },
                                        label = { Text("Umum", fontSize = 11.sp) },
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
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(subj.color)
                                            )
                                        },
                                        label = { Text(subj.name, fontSize = 11.sp) },
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                }
                            }

                            if (subjectTopics.isNotEmpty()) {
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
                                            label = { Text(top.title, fontSize = 10.5.sp) },
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ── 6. COVER AT THE VERY BOTTOM (Flat on white surface) ───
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
                }
            }
        }
    }
}

@Composable
private fun PaperTemplateMiniPreview(
    paperStyle: PaperStyle,
    paperColor: PaperColor,
    isDarkPaper: Boolean,
    lineSpacing: Float,
    modifier: Modifier = Modifier
) {
    val isWarm = paperColor == PaperColor.WARM_CREAM
    val bg = when {
        isDarkPaper -> Color(0xFF131822)
        isWarm -> Color(0xFFFDF8EC)
        else -> Color(0xFFFCFCFD)
    }
    val ruleColor = when {
        isDarkPaper -> Color(0xFF2B3950)
        isWarm -> Color(0xFFE6DBC4)
        else -> Color(0xFFE2E8F0)
    }
    val gridColor = when {
        isDarkPaper -> Color(0xFF334155)
        isWarm -> Color(0xFFDCD0B8)
        else -> Color(0xFFCBD5E1)
    }
    val dotColor = when {
        isDarkPaper -> Color(0xFF64748B)
        isWarm -> Color(0xFFB5A992)
        else -> Color(0xFF94A3B8)
    }
    val marginColor = if (isDarkPaper) Color(0xFFEF4444).copy(alpha = 0.65f) else Color(0xFFFCA5A5)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(bg)
        val densityFactor = (lineSpacing.coerceIn(36f, 96f) / 60f)
        val step = (size.height * 0.085f * densityFactor).coerceIn(size.height * 0.045f, size.height * 0.22f)
        val lineStroke = 0.75.dp.toPx()
        val marginStroke = 1.dp.toPx()
        val dotRadius = 0.75.dp.toPx()

        when (paperStyle) {
            PaperStyle.BLANK -> Unit
            PaperStyle.RULED -> {
                var y = step * 1.4f
                while (y < size.height - 4f) {
                    drawLine(
                        color = ruleColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = lineStroke
                    )
                    y += step
                }
            }
            PaperStyle.CORNELL -> {
                val marginX = size.width * 0.24f
                val summaryY = size.height * 0.80f
                var y = step * 1.3f
                while (y < summaryY - 2f) {
                    drawLine(
                        color = ruleColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = lineStroke
                    )
                    y += step
                }
                drawLine(
                    color = marginColor,
                    start = Offset(marginX, 0f),
                    end = Offset(marginX, summaryY),
                    strokeWidth = marginStroke
                )
                drawLine(
                    color = marginColor,
                    start = Offset(0f, summaryY),
                    end = Offset(size.width, summaryY),
                    strokeWidth = marginStroke
                )
            }
            PaperStyle.GRID -> {
                var x = step
                while (x < size.width) {
                    drawLine(
                        color = gridColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = lineStroke
                    )
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = lineStroke
                    )
                    y += step
                }
            }
            PaperStyle.DOTTED -> {
                var x = step
                while (x < size.width - 2f) {
                    var y = step
                    while (y < size.height - 2f) {
                        drawCircle(
                            color = dotColor,
                            radius = dotRadius,
                            center = Offset(x, y)
                        )
                        y += step
                    }
                    x += step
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
                text = "Cover",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = LernspaceDark
            )
            TextButton(
                onClick = { imagePicker.launch("image/*") },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Icon(Icons.Filled.Image, null, modifier = Modifier.size(14.dp), tint = AccentBlue)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Upload", fontSize = 12.sp, color = AccentBlue)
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
