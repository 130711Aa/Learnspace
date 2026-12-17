package com.lernspace.app.ui.learning

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.roundToInt
import com.lernspace.app.R
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.NoteEditorScreen
import com.lernspace.app.ui.workspace.model.NoteUiModel
import kotlinx.coroutines.launch
import java.util.UUID

// Data models for Learning Syllabus UI
data class LearningFolderUi(
    val id: String,
    val name: String,
    val parentFolderId: String? = null,
    val subjectId: String? = null,
    val color: Color = AccentBlue,
    val sortOrder: Int = 0
)

data class SubjectUi(
    val id: String,
    val name: String,
    val code: String,
    val description: String = "",
    val color: Color = AccentBlue,
    val folderId: String? = null,
    val sortOrder: Int = 0
)

enum class TopicStatus(
    val label: String,
    val chipBg: Color,
    val chipFg: Color,
    val icon: @Composable () -> Unit
) {
    NOT_STARTED(
        "Not Started",
        Color(0xFFF1F5F9),
        Color(0xFF64748B),
        { Icon(Icons.Filled.RadioButtonUnchecked, null, modifier = Modifier.size(13.dp)) }
    ),
    LEARNING(
        "Learning",
        Color(0xFFDBEAFE),
        Color(0xFF1D4ED8),
        { Icon(Icons.Filled.AutoStories, null, modifier = Modifier.size(13.dp)) }
    ),
    NEEDS_REVIEW(
        "Needs Review",
        Color(0xFFFEF3C7),
        Color(0xFFD97706),
        { Icon(Icons.Filled.PriorityHigh, null, modifier = Modifier.size(13.dp)) }
    ),
    COMFORTABLE(
        "Comfortable",
        Color(0xFFD1FAE5),
        Color(0xFF059669),
        { Icon(Icons.Filled.Check, null, modifier = Modifier.size(13.dp)) }
    ),
    MASTERED(
        "Mastered",
        Color(0xFFEDE9FE),
        Color(0xFF7C3AED),
        { Icon(Icons.Filled.Star, null, modifier = Modifier.size(13.dp)) }
    )
}

data class TopicUi(
    val id: String,
    val subjectId: String,
    val title: String,
    val description: String = "",
    val status: TopicStatus = TopicStatus.NOT_STARTED,
    val targetDate: String? = null,
    val sortOrder: Int = 0
)

private val SubjectColorPalette = listOf(
    // Blues & Cyans
    Color(0xFF2563EB), // Royal Blue
    Color(0xFF0284C7), // Sky Blue
    Color(0xFF0EA5E9), // Light Sky
    Color(0xFF06B6D4), // Cyan
    // Teals & Greens
    Color(0xFF0D9488), // Deep Teal
    Color(0xFF14B8A6), // Teal
    Color(0xFF059669), // Forest Green
    Color(0xFF10B981), // Emerald
    Color(0xFF84CC16), // Lime Green
    // Purples & Violets
    Color(0xFF6366F1), // Indigo
    Color(0xFF7C3AED), // Violet
    Color(0xFF8B5CF6), // Purple
    Color(0xFFA855F7), // Light Purple
    Color(0xFFD946EF), // Fuchsia
    // Pinks & Roses
    Color(0xFFEC4899), // Pink
    Color(0xFFF43F5E), // Rose
    Color(0xFFE11D48), // Crimson
    // Reds & Oranges
    Color(0xFFEF4444), // Coral Red
    Color(0xFFDC2626), // Dark Red
    Color(0xFFF97316), // Vivid Orange
    Color(0xFFFB923C), // Soft Orange
    Color(0xFFF59E0B), // Amber
    Color(0xFFEAB308), // Yellow Gold
    // Slate
    Color(0xFF475569)  // Slate
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearningScreen(
    onNavigateToWorkspace: ((subjectId: String?) -> Unit)? = null
) {
    val folders = AcademicWorkspaceState.learningFolders
    val subjects = AcademicWorkspaceState.subjects
    val topics = AcademicWorkspaceState.topics
    val notes = AcademicWorkspaceState.notes

    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var selectedTopicId by remember { mutableStateOf<String?>(null) }
    var selectedSubjectId by remember {
        mutableStateOf(
            AcademicWorkspaceState.selectedLearningSubjectId ?: subjects.firstOrNull()?.id ?: ""
        )
    }
    val collapsedFolderIds = remember { mutableStateMapOf<String, Boolean>() }
    val expandedSubjectIds = remember { mutableStateMapOf<String, Boolean>() }
    val expandedTopicIds = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(AcademicWorkspaceState.selectedLearningSubjectId) {
        AcademicWorkspaceState.selectedLearningSubjectId?.let { id ->
            selectedSubjectId = id
            selectedFolderId = null
            selectedTopicId = null
            expandedSubjectIds[id] = true
            var curFolderId = subjects.find { it.id == id }?.folderId
            val guard = HashSet<String>()
            while (curFolderId != null && guard.add(curFolderId)) {
                collapsedFolderIds[curFolderId] = false
                curFolderId = folders.find { it.id == curFolderId }?.parentFolderId
            }
        }
    }

    // Dialog & filter states
    var showAddSubjectDialog by remember { mutableStateOf(false) }
    var addSubjectDefaultFolderId by remember { mutableStateOf<String?>(null) }
    var showAddFolderDialog by remember { mutableStateOf(false) }
    var addFolderDefaultParentId by remember { mutableStateOf<String?>(null) }
    var addFolderDefaultSubjectId by remember { mutableStateOf<String?>(null) }
    var folderToEdit by remember { mutableStateOf<LearningFolderUi?>(null) }
    var subjectToMove by remember { mutableStateOf<SubjectUi?>(null) }
    var showAddTopicDialog by remember { mutableStateOf(false) }
    var topicToEdit by remember { mutableStateOf<TopicUi?>(null) }
    var subjectToChangeColor by remember { mutableStateOf<SubjectUi?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusFilter by remember { mutableStateOf<TopicStatus?>(null) }

    val activeFolder = selectedFolderId?.let { fId -> folders.find { it.id == fId } }
    val activeTopic = if (activeFolder != null) null else selectedTopicId?.let { tId -> topics.find { it.id == tId } }
    val activeSubject = if (activeFolder != null) {
        null
    } else if (activeTopic != null) {
        subjects.find { it.id == activeTopic.subjectId }
    } else {
        subjects.find { it.id == selectedSubjectId } ?: subjects.firstOrNull()
    }
    val effectiveSubjectId = activeSubject?.id ?: ""

    val treeRows = remember(
        folders.toList(),
        subjects.toList(),
        topics.toList(),
        notes.toList(),
        collapsedFolderIds.toMap(),
        expandedSubjectIds.toMap(),
        expandedTopicIds.toMap()
    ) {
        buildLearningTreeRows(folders, subjects, topics, notes, collapsedFolderIds, expandedSubjectIds, expandedTopicIds)
    }

    // Filtered topics for active subject (directly observed from SnapshotStateList)
    val filteredTopics = topics.filter { topic ->
        topic.subjectId == effectiveSubjectId &&
            (selectedStatusFilter == null || topic.status == selectedStatusFilter) &&
            (searchQuery.isBlank() ||
                topic.title.contains(searchQuery, ignoreCase = true) ||
                topic.description.contains(searchQuery, ignoreCase = true))
    }

    // Progress metrics
    val subjectAllTopics = topics.filter { it.subjectId == effectiveSubjectId }
    val totalCount = subjectAllTopics.size
    val comfortableCount = subjectAllTopics.count { it.status == TopicStatus.COMFORTABLE || it.status == TopicStatus.MASTERED }
    val needsReviewCount = subjectAllTopics.count { it.status == TopicStatus.NEEDS_REVIEW }
    val masteryPercent = if (totalCount > 0) (comfortableCount.toFloat() / totalCount * 100).toInt() else 0

    com.lernspace.app.ui.components.RegisterTopBarActions(
        com.lernspace.app.navigation.Screen.Learning.route,
        Triple(effectiveSubjectId, selectedFolderId, folders.size)
    ) {
        OutlinedButton(
            onClick = {
                addFolderDefaultSubjectId = activeFolder?.subjectId
                addFolderDefaultParentId = selectedFolderId ?: activeSubject?.folderId
                showAddFolderDialog = true
            },
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(imageVector = Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
            Spacer(modifier = Modifier.width(5.dp))
            Text("New Folder", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
        }

        Button(
            onClick = {
                addSubjectDefaultFolderId = selectedFolderId ?: activeSubject?.folderId
                showAddSubjectDialog = true
            },
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White),
            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text("New Subject", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
    }

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dragController = remember { LearningDragController() }
    SideEffect {
        dragController.folderGapPx = with(density) { 70.dp.toPx() }
        dragController.subjectGapPx = with(density) { 66.dp.toPx() }
        dragController.topicGapPx = with(density) { 48.dp.toPx() }
    }

    val isDifferentUnifiedSlot: (String, String?, Int) -> Boolean = { dragKey, parentFolderId, targetIndex ->
        val folderIdsSet = folders.mapTo(HashSet()) { it.id }
        val siblings = getUnifiedSiblings(parentFolderId, folderIdsSet, folders, subjects, notes)
        val oldIdx = siblings.indexOfFirst { it.key == dragKey }
        oldIdx == -1 || (targetIndex != oldIdx && targetIndex != oldIdx + 1)
    }

    val canDropPayload: (DragPayload?, DropTarget) -> Boolean = { payload, target ->
        when {
            payload == null -> false
            payload is DragPayload.Folder && target is DropTarget.Root ->
                payload.folder.subjectId == null && payload.folder.parentFolderId != null
            payload is DragPayload.Folder && target is DropTarget.Folder ->
                target.folder.id != payload.folder.id &&
                    payload.folder.subjectId == target.folder.subjectId &&
                    payload.folder.parentFolderId != target.folder.id &&
                    target.folder.id !in collectDescendantFolderIds(payload.folder.id, folders)
            payload is DragPayload.Folder && target is DropTarget.Subject ->
                payload.folder.subjectId == target.subject.id && payload.folder.parentFolderId != null
            payload is DragPayload.Folder && target is DropTarget.ReorderUnified ->
                payload.folder.subjectId == null &&
                    target.anchorKey != "f_${payload.folder.id}" &&
                    (target.parentFolderId == null || target.parentFolderId !in collectDescendantFolderIds(payload.folder.id, folders)) &&
                    isDifferentUnifiedSlot("f_${payload.folder.id}", target.parentFolderId, target.targetIndex)
            payload is DragPayload.Subject && target is DropTarget.Root ->
                payload.subject.folderId != null
            payload is DragPayload.Subject && target is DropTarget.Folder ->
                target.folder.subjectId == null && payload.subject.folderId != target.folder.id
            payload is DragPayload.Subject && target is DropTarget.ReorderUnified ->
                target.anchorKey != "s_${payload.subject.id}" &&
                    isDifferentUnifiedSlot("s_${payload.subject.id}", target.parentFolderId, target.targetIndex)
            payload is DragPayload.Topic && target is DropTarget.Subject ->
                payload.topic.subjectId != target.subject.id
            payload is DragPayload.Topic && target is DropTarget.ReorderTopic ->
                target.anchorKey != "t_${payload.topic.id}" && run {
                    val siblings = topics
                        .filter { it.subjectId == target.subjectId }
                        .sortedWith(compareBy<TopicUi> { it.sortOrder }.thenBy { it.title.lowercase() })
                    val oldIdx = siblings.indexOfFirst { it.id == payload.topic.id }
                    oldIdx == -1 || (target.targetIndex != oldIdx && target.targetIndex != oldIdx + 1)
                }
            payload is DragPayload.Note && target is DropTarget.Root ->
                payload.note.subjectId != null || payload.note.topicId != null || payload.note.folderId != null
            payload is DragPayload.Note && target is DropTarget.Folder ->
                payload.note.folderId != target.folder.id
            payload is DragPayload.Note && target is DropTarget.Subject ->
                payload.note.subjectId != target.subject.id || payload.note.topicId != null || payload.note.folderId != null
            payload is DragPayload.Note && target is DropTarget.Topic ->
                payload.note.topicId != target.topic.id
            payload is DragPayload.Note && target is DropTarget.ReorderUnified ->
                target.anchorKey != "n_${payload.note.id}" &&
                    isDifferentUnifiedSlot("n_${payload.note.id}", target.parentFolderId, target.targetIndex)
            else -> false
        }
    }

    val treeListState = rememberLazyListState()
    var scrollLockRequest by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }

    val executeDrop: (DragPayload, DropTarget) -> Unit = { payload, target ->
        val savedIndex = treeListState.firstVisibleItemIndex
        val savedOffset = treeListState.firstVisibleItemScrollOffset
        when {
            payload is DragPayload.Folder && target is DropTarget.Root -> {
                val maxOrder = maxUnifiedSortOrder(null, folders, subjects, notes) + 1
                val idx = folders.indexOfFirst { it.id == payload.folder.id }
                if (idx != -1) {
                    val updated = folders[idx].copy(parentFolderId = null, sortOrder = maxOrder)
                    folders[idx] = updated
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistLearningFolder(updated)
                }
            }
            payload is DragPayload.Folder && target is DropTarget.Folder -> {
                val maxOrder = maxUnifiedSortOrder(target.folder.id, folders, subjects, notes) + 1
                val idx = folders.indexOfFirst { it.id == payload.folder.id }
                if (idx != -1) {
                    val updated = folders[idx].copy(parentFolderId = target.folder.id, sortOrder = maxOrder)
                    folders[idx] = updated
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistLearningFolder(updated)
                    collapsedFolderIds[target.folder.id] = false
                }
            }
            payload is DragPayload.Folder && target is DropTarget.Subject -> {
                val maxOrder = (folders.filter { it.subjectId == target.subject.id && it.parentFolderId == null }.maxOfOrNull { it.sortOrder } ?: -1) + 1
                val idx = folders.indexOfFirst { it.id == payload.folder.id }
                if (idx != -1) {
                    val updated = folders[idx].copy(parentFolderId = null, sortOrder = maxOrder)
                    folders[idx] = updated
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistLearningFolder(updated)
                    expandedSubjectIds[target.subject.id] = true
                }
            }
            payload is DragPayload.Subject && target is DropTarget.Root -> {
                val maxOrder = maxUnifiedSortOrder(null, folders, subjects, notes) + 1
                val idx = subjects.indexOfFirst { it.id == payload.subject.id }
                if (idx != -1) {
                    val updated = subjects[idx].copy(folderId = null, sortOrder = maxOrder)
                    subjects[idx] = updated
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistSubject(updated)
                }
            }
            payload is DragPayload.Subject && target is DropTarget.Folder -> {
                val maxOrder = maxUnifiedSortOrder(target.folder.id, folders, subjects, notes) + 1
                val idx = subjects.indexOfFirst { it.id == payload.subject.id }
                if (idx != -1) {
                    val updated = subjects[idx].copy(folderId = target.folder.id, sortOrder = maxOrder)
                    subjects[idx] = updated
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistSubject(updated)
                    collapsedFolderIds[target.folder.id] = false
                }
            }
            (payload is DragPayload.Folder || payload is DragPayload.Subject || payload is DragPayload.Note) && target is DropTarget.ReorderUnified -> {
                val folderIdsSet = folders.mapTo(HashSet()) { it.id }
                val siblings = getUnifiedSiblings(target.parentFolderId, folderIdsSet, folders, subjects, notes).toMutableList()
                val draggedKey = when (payload) {
                    is DragPayload.Folder -> "f_${payload.folder.id}"
                    is DragPayload.Subject -> "s_${payload.subject.id}"
                    is DragPayload.Note -> "n_${payload.note.id}"
                    else -> ""
                }
                val oldIdx = siblings.indexOfFirst { it.key == draggedKey }
                if (oldIdx != -1) siblings.removeAt(oldIdx)
                val adjustedIdx = if (oldIdx != -1 && oldIdx < target.targetIndex) target.targetIndex - 1 else target.targetIndex
                val insertAt = adjustedIdx.coerceIn(0, siblings.size)
                val inserted: UnifiedTreeSibling? = when (payload) {
                    is DragPayload.Folder -> UnifiedTreeSibling.FolderItem(payload.folder.copy(parentFolderId = target.parentFolderId))
                    is DragPayload.Subject -> UnifiedTreeSibling.SubjectItem(payload.subject.copy(folderId = target.parentFolderId))
                    is DragPayload.Note -> {
                        val movedNote = AcademicWorkspaceState.updateNoteLinkAndTitle(
                            noteId = payload.note.id,
                            newTitle = payload.note.title,
                            subject = null,
                            topic = null,
                            folderId = target.parentFolderId
                        ) ?: payload.note.copy(subjectId = null, topicId = null, topicName = null, folderId = target.parentFolderId)
                        UnifiedTreeSibling.NoteItem(movedNote)
                    }
                    else -> null
                }
                if (inserted != null) {
                    siblings.add(insertAt, inserted)
                }

                val changedFolders = mutableListOf<LearningFolderUi>()
                val changedSubjects = mutableListOf<SubjectUi>()
                siblings.forEachIndexed { idx, sib ->
                    when (sib) {
                        is UnifiedTreeSibling.FolderItem -> {
                            val uf = sib.folder.copy(sortOrder = idx)
                            val gi = folders.indexOfFirst { it.id == uf.id }
                            if (gi != -1) folders[gi] = uf
                            changedFolders.add(uf)
                        }
                        is UnifiedTreeSibling.SubjectItem -> {
                            val us = sib.subject.copy(sortOrder = idx)
                            val gi = subjects.indexOfFirst { it.id == us.id }
                            if (gi != -1) subjects[gi] = us
                            changedSubjects.add(us)
                        }
                        is UnifiedTreeSibling.NoteItem -> {
                            val ni = notes.indexOfFirst { it.id == sib.note.id }
                            if (ni != -1 && notes[ni].sortOrder != idx) {
                                val un = notes[ni].copy(sortOrder = idx)
                                notes[ni] = un
                                com.lernspace.app.data.local.AcademicDatabaseManager.persistNote(un)
                            }
                        }
                    }
                }
                if (changedFolders.isNotEmpty()) {
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistLearningFoldersOrder(changedFolders)
                }
                if (changedSubjects.isNotEmpty()) {
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistSubjectsOrder(changedSubjects)
                }
                if (target.parentFolderId != null) collapsedFolderIds[target.parentFolderId] = false
            }
            payload is DragPayload.Topic && target is DropTarget.Subject -> {
                val maxOrder = (topics.filter { it.subjectId == target.subject.id }.maxOfOrNull { it.sortOrder } ?: -1) + 1
                val tIdx = topics.indexOfFirst { it.id == payload.topic.id }
                if (tIdx != -1) {
                    val updatedTopic = topics[tIdx].copy(subjectId = target.subject.id, sortOrder = maxOrder)
                    topics[tIdx] = updatedTopic
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistTopic(updatedTopic)
                    for (nIdx in notes.indices) {
                        val n = notes[nIdx]
                        if (n.topicId == payload.topic.id) {
                            AcademicWorkspaceState.updateNoteLinkAndTitle(
                                noteId = n.id,
                                newTitle = n.title,
                                subject = target.subject,
                                topic = updatedTopic
                            )
                        }
                    }
                    expandedSubjectIds[target.subject.id] = true
                    if (selectedTopicId == payload.topic.id) {
                        selectedSubjectId = target.subject.id
                    }
                }
            }
            payload is DragPayload.Topic && target is DropTarget.ReorderTopic -> {
                val siblings = topics
                    .filter { it.subjectId == target.subjectId }
                    .sortedWith(compareBy<TopicUi> { it.sortOrder }.thenBy { it.title.lowercase() })
                    .toMutableList()
                val oldIdx = siblings.indexOfFirst { it.id == payload.topic.id }
                if (oldIdx != -1) siblings.removeAt(oldIdx)
                val adjustedIdx = if (oldIdx != -1 && oldIdx < target.targetIndex) target.targetIndex - 1 else target.targetIndex
                val insertAt = adjustedIdx.coerceIn(0, siblings.size)
                val movedTopic = payload.topic.copy(subjectId = target.subjectId)
                siblings.add(insertAt, movedTopic)
                val updatedSiblings = siblings.mapIndexed { i, t -> t.copy(sortOrder = i) }
                for (ut in updatedSiblings) {
                    val gi = topics.indexOfFirst { it.id == ut.id }
                    if (gi != -1) topics[gi] = ut
                }
                com.lernspace.app.data.local.AcademicDatabaseManager.persistTopicsOrder(updatedSiblings)
                if (payload.topic.subjectId != target.subjectId) {
                    val targetSubj = subjects.find { it.id == target.subjectId }
                    for (nIdx in notes.indices) {
                        val n = notes[nIdx]
                        if (n.topicId == payload.topic.id) {
                            AcademicWorkspaceState.updateNoteLinkAndTitle(
                                noteId = n.id,
                                newTitle = n.title,
                                subject = targetSubj,
                                topic = movedTopic
                            )
                        }
                    }
                    if (selectedTopicId == payload.topic.id) {
                        selectedSubjectId = target.subjectId
                    }
                }
                expandedSubjectIds[target.subjectId] = true
            }
            payload is DragPayload.Note && target is DropTarget.Root -> {
                AcademicWorkspaceState.updateNoteLinkAndTitle(
                    noteId = payload.note.id,
                    newTitle = payload.note.title,
                    subject = null,
                    topic = null,
                    folderId = null
                )
            }
            payload is DragPayload.Note && target is DropTarget.Folder -> {
                val targetSubject = target.folder.subjectId?.let { sid -> subjects.find { it.id == sid } }
                AcademicWorkspaceState.updateNoteLinkAndTitle(
                    noteId = payload.note.id,
                    newTitle = payload.note.title,
                    subject = targetSubject,
                    topic = null,
                    folderId = target.folder.id
                )
                if (targetSubject != null) {
                    expandedSubjectIds[targetSubject.id] = true
                }
                collapsedFolderIds[target.folder.id] = false
            }
            payload is DragPayload.Note && target is DropTarget.Subject -> {
                AcademicWorkspaceState.updateNoteLinkAndTitle(
                    noteId = payload.note.id,
                    newTitle = payload.note.title,
                    subject = target.subject,
                    topic = null,
                    folderId = null
                )
                expandedSubjectIds[target.subject.id] = true
            }
            payload is DragPayload.Note && target is DropTarget.Topic -> {
                val targetSubject = subjects.find { it.id == target.topic.subjectId }
                AcademicWorkspaceState.updateNoteLinkAndTitle(
                    noteId = payload.note.id,
                    newTitle = payload.note.title,
                    subject = targetSubject,
                    topic = target.topic,
                    folderId = null
                )
                if (targetSubject != null) {
                    expandedSubjectIds[targetSubject.id] = true
                }
                expandedTopicIds[target.topic.id] = true
            }
        }
        scrollLockRequest = Triple(savedIndex, savedOffset, (scrollLockRequest?.third ?: 0) + 1)
    }

    LaunchedEffect(scrollLockRequest) {
        val req = scrollLockRequest ?: return@LaunchedEffect
        val maxIndex = (treeRows.size - 1).coerceAtLeast(0)
        treeListState.scrollToItem(req.first.coerceIn(0, maxIndex), req.second)
        scrollLockRequest = null
    }

    val hoveredTarget = dragController.hoveredTarget
    val latestCanDropForRoot by rememberUpdatedState(canDropPayload)
    val latestExecuteDropForRoot by rememberUpdatedState(executeDrop)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { dragController.rootCoords = it }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val drag = dragController.activeDrag ?: continue
                        val primary = event.changes.firstOrNull() ?: continue
                        if (primary.pressed) {
                            dragController.dragPositionInRoot = primary.position
                            dragController.refreshHoveredTarget(latestCanDropForRoot)
                            if (!dragController.isSourceItemAttached) {
                                primary.consume()
                            }
                        } else {
                            val shouldDrop = primary.changedToUpIgnoreConsumed()
                            val target = if (shouldDrop) dragController.findHoveredTarget(latestCanDropForRoot) else null
                            dragController.hoveredTarget = null
                            dragController.activeDrag = null
                            dragController.activeDragKey = null
                            dragController.isSourceItemAttached = false
                            if (target != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                latestExecuteDropForRoot(drag, target)
                            }
                        }
                    }
                }
            }
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 560.dp
        var showMobileDetail by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        val subjectsSidebarPanel: @Composable (Modifier) -> Unit = { panelModifier ->
            // ── Left Column: Nested Folders & Subjects Sidebar ────────────────
            Column(
                modifier = panelModifier.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val activeDrag = dragController.activeDrag
                val draggingRootEligible = (activeDrag is DragPayload.Folder && activeDrag.folder.subjectId == null) ||
                    activeDrag is DragPayload.Subject ||
                    activeDrag is DragPayload.Note
                val canDropToHeaderRoot = canDropPayload(activeDrag, DropTarget.Root)
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Subjects",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = LernspaceDark
                            )
                            Text(
                                text = if (folders.isNotEmpty()) "${folders.size} folders • ${subjects.size} courses" else "${subjects.size} courses",
                                style = MaterialTheme.typography.labelMedium,
                                color = LernspaceTextSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    addFolderDefaultSubjectId = activeFolder?.subjectId
                                    addFolderDefaultParentId = selectedFolderId ?: activeSubject?.folderId
                                    showAddFolderDialog = true
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CreateNewFolder,
                                    contentDescription = "New Folder",
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    addSubjectDefaultFolderId = selectedFolderId ?: activeSubject?.folderId
                                    showAddSubjectDialog = true
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "New Subject",
                                    tint = AccentBlue,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    if (canDropToHeaderRoot) {
                        val isRootHovered = hoveredTarget is DropTarget.Root
                        DisposableEffect("root_drop_zone") {
                            onDispose { dragController.dropTargets.remove("root_drop_zone") }
                        }
                        Row(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isRootHovered) AccentBlue.copy(alpha = 0.16f) else Color.White)
                                .border(
                                    width = if (isRootHovered) 1.5.dp else 1.dp,
                                    color = if (isRootHovered) AccentBlue else LernspaceBorder,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .onGloballyPositioned { coords ->
                                    val root = dragController.rootCoords
                                    if (root != null && root.isAttached && coords.isAttached) {
                                        val tl = root.localPositionOf(coords, Offset.Zero)
                                        dragController.dropTargets["root_drop_zone"] = DropTargetBounds(
                                            DropTarget.Root,
                                            Rect(tl, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
                                        )
                                    }
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Home, null, tint = if (isRootHovered) AccentBlue else LernspaceTextSecondary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Drop here to move to Root",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isRootHovered) AccentBlue else LernspaceTextSecondary
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

                if (subjects.isEmpty() && folders.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Belum ada mata kuliah.\nKetuk '+ New Subject' atau '+ New Folder' untuk memulai.",
                            color = LernspaceTextSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    LazyColumn(
                        state = treeListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                val root = dragController.rootCoords
                                if (root != null && root.isAttached && coords.isAttached) {
                                    val tl = root.localPositionOf(coords, Offset.Zero)
                                    dragController.listBoundsInRoot = Rect(
                                        tl,
                                        Size(coords.size.width.toFloat(), coords.size.height.toFloat())
                                    )
                                }
                            },
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(
                            items = treeRows,
                            key = { item ->
                                when (item) {
                                    is LearningTreeItem.FolderNode -> "f_${item.folder.id}"
                                    is LearningTreeItem.SubjectNode -> "s_${item.subject.id}"
                                    is LearningTreeItem.TopicNode -> "t_${item.topic.id}"
                                    is LearningTreeItem.NoteNode -> "n_${item.note.id}"
                                }
                            }
                        ) { item ->
                            val reorderGapHeight = when (dragController.activeDrag) {
                                is DragPayload.Folder -> 66.dp
                                is DragPayload.Subject -> 62.dp
                                is DragPayload.Note -> if ((dragController.activeDrag as DragPayload.Note).note.subjectId == null) 62.dp else 44.dp
                                else -> 44.dp
                            }
                            when (item) {
                                is LearningTreeItem.FolderNode -> {
                                    val folder = item.folder
                                    val isExpanded = collapsedFolderIds[folder.id] != true
                                    val keyStr = "f_${folder.id}"
                                    val isHovered = (hoveredTarget as? DropTarget.Folder)?.folder?.id == folder.id
                                    val reorderHit = hoveredTarget as? DropTarget.ReorderUnified
                                    val showTopGap = reorderHit?.anchorKey == keyStr && !reorderHit.isAfter
                                    val showBottomGap = reorderHit?.anchorKey == keyStr && reorderHit.isAfter
                                    val isBeingDragged = (dragController.activeDrag as? DragPayload.Folder)?.folder?.id == folder.id
                                    Column(
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = tween(140),
                                                placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                                fadeOutSpec = null
                                            )
                                            .then(
                                                rememberDropBoundsModifier(
                                                    key = keyStr,
                                                    controller = dragController,
                                                    dropTarget = DropTarget.Folder(folder, item.siblingIndex)
                                                )
                                            )
                                    ) {
                                        AnimatedReorderGap(visible = showTopGap, depth = item.depth, targetHeight = reorderGapHeight)
                                        FolderTreeRowItem(
                                            folder = folder,
                                            depth = item.depth,
                                            itemCount = item.itemCount,
                                            hasChildren = item.hasChildren,
                                            isExpanded = isExpanded,
                                            isSelected = selectedFolderId == folder.id,
                                            isDropHovered = isHovered,
                                            isDragging = isBeingDragged,
                                            dragModifier = rememberDragGestureModifier(
                                                key = keyStr,
                                                controller = dragController,
                                                payload = DragPayload.Folder(folder),
                                                haptic = haptic,
                                                canDrop = canDropPayload,
                                                onDrop = executeDrop
                                            ),
                                            onToggleExpand = {
                                                collapsedFolderIds[folder.id] = isExpanded
                                            },
                                            onClick = {
                                                selectedFolderId = folder.id
                                                selectedTopicId = null
                                                if (!isExpanded) collapsedFolderIds[folder.id] = false
                                                if (isCompact) showMobileDetail = true
                                            },
                                            onAddSubfolder = {
                                                collapsedFolderIds[folder.id] = false
                                                addFolderDefaultSubjectId = folder.subjectId
                                                addFolderDefaultParentId = folder.id
                                                showAddFolderDialog = true
                                            },
                                            onAddSubjectHere = {
                                                collapsedFolderIds[folder.id] = false
                                                addSubjectDefaultFolderId = folder.id
                                                showAddSubjectDialog = true
                                            },
                                            onEditFolder = { folderToEdit = folder },
                                            onDeleteFolder = {
                                                val reparentTo = folder.parentFolderId
                                                folders.removeAll { it.id == folder.id }
                                                for (i in folders.indices) {
                                                    if (folders[i].parentFolderId == folder.id) {
                                                        folders[i] = folders[i].copy(parentFolderId = reparentTo)
                                                    }
                                                }
                                                for (i in subjects.indices) {
                                                    if (subjects[i].folderId == folder.id) {
                                                        subjects[i] = subjects[i].copy(folderId = reparentTo)
                                                    }
                                                }
                                                com.lernspace.app.data.local.AcademicDatabaseManager.deleteLearningFolder(folder.id, reparentTo)
                                                if (selectedFolderId == folder.id) {
                                                    selectedFolderId = reparentTo
                                                }
                                            }
                                        )
                                        AnimatedReorderGap(visible = showBottomGap, depth = item.depth, targetHeight = reorderGapHeight)
                                    }
                                }

                                is LearningTreeItem.SubjectNode -> {
                                    val subject = item.subject
                                    val isSelected = activeFolder == null && activeTopic == null && subject.id == effectiveSubjectId
                                    val count = topics.count { it.subjectId == subject.id }
                                    val mastered = topics.count { it.subjectId == subject.id && (it.status == TopicStatus.COMFORTABLE || it.status == TopicStatus.MASTERED) }
                                    val pct = if (count > 0) (mastered.toFloat() / count * 100).toInt() else 0
                                    val isExpanded = expandedSubjectIds[subject.id] == true
                                    val keyStr = "s_${subject.id}"
                                    val isHovered = (hoveredTarget as? DropTarget.Subject)?.subject?.id == subject.id
                                    val reorderHit = hoveredTarget as? DropTarget.ReorderUnified
                                    val showTopGap = reorderHit?.anchorKey == keyStr && !reorderHit.isAfter
                                    val showBottomGap = reorderHit?.anchorKey == keyStr && reorderHit.isAfter
                                    val isBeingDragged = (dragController.activeDrag as? DragPayload.Subject)?.subject?.id == subject.id

                                    Column(
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = tween(140),
                                                placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                                fadeOutSpec = null
                                            )
                                            .then(
                                                rememberDropBoundsModifier(
                                                    key = keyStr,
                                                    controller = dragController,
                                                    dropTarget = DropTarget.Subject(subject, item.siblingIndex)
                                                )
                                            )
                                    ) {
                                        AnimatedReorderGap(visible = showTopGap, depth = item.depth, targetHeight = reorderGapHeight)
                                        SubjectCardItem(
                                            subject = subject,
                                            depth = item.depth,
                                            topicCount = count,
                                            masteryPercent = pct,
                                            hasChildren = item.hasChildren,
                                            isExpanded = isExpanded,
                                            isSelected = isSelected,
                                            isDropHovered = isHovered,
                                            isDragging = isBeingDragged,
                                            dragModifier = rememberDragGestureModifier(
                                                key = keyStr,
                                                controller = dragController,
                                                payload = DragPayload.Subject(subject),
                                                haptic = haptic,
                                                canDrop = canDropPayload,
                                                onDrop = executeDrop
                                            ),
                                            onToggleExpand = {
                                                expandedSubjectIds[subject.id] = !isExpanded
                                            },
                                            onClick = {
                                                selectedFolderId = null
                                                selectedTopicId = null
                                                selectedSubjectId = subject.id
                                                if (item.hasChildren) {
                                                    expandedSubjectIds[subject.id] = true
                                                }
                                                if (isCompact) showMobileDetail = true
                                            },
                                            onMoveToFolder = { subjectToMove = subject },
                                            onAddFolder = {
                                                expandedSubjectIds[subject.id] = true
                                                addFolderDefaultSubjectId = subject.id
                                                addFolderDefaultParentId = null
                                                showAddFolderDialog = true
                                            },
                                            onChangeColor = { subjectToChangeColor = subject },
                                            onDelete = {
                                                subjects.remove(subject)
                                                topics.removeAll { it.subjectId == subject.id }
                                                notes.removeAll { it.subjectId == subject.id }
                                                com.lernspace.app.data.local.AcademicDatabaseManager.deleteSubject(subject.id)
                                                if (selectedSubjectId == subject.id) {
                                                    selectedSubjectId = subjects.firstOrNull()?.id ?: ""
                                                    selectedTopicId = null
                                                }
                                            }
                                        )
                                        AnimatedReorderGap(visible = showBottomGap, depth = item.depth, targetHeight = reorderGapHeight)
                                    }
                                }

                                is LearningTreeItem.TopicNode -> {
                                    val keyStr = "t_${item.topic.id}"
                                    val isHovered = (hoveredTarget as? DropTarget.Topic)?.topic?.id == item.topic.id
                                    val reorderHit = hoveredTarget as? DropTarget.ReorderTopic
                                    val showTopGap = reorderHit?.anchorKey == keyStr && !reorderHit.isAfter
                                    val showBottomGap = reorderHit?.anchorKey == keyStr && reorderHit.isAfter
                                    val isBeingDragged = (dragController.activeDrag as? DragPayload.Topic)?.topic?.id == item.topic.id
                                    Column(
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = tween(140),
                                                placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                                fadeOutSpec = null
                                            )
                                            .then(
                                                rememberDropBoundsModifier(
                                                    key = keyStr,
                                                    controller = dragController,
                                                    dropTarget = DropTarget.Topic(item.topic, item.siblingIndex)
                                                )
                                            )
                                    ) {
                                        AnimatedReorderGap(visible = showTopGap, depth = item.depth, targetHeight = reorderGapHeight)
                                        TopicTreeRowItem(
                                            topic = item.topic,
                                            subjectColor = item.subjectColor,
                                            depth = item.depth,
                                            noteCount = item.noteCount,
                                            isExpanded = expandedTopicIds[item.topic.id] == true,
                                            isSelected = activeTopic?.id == item.topic.id,
                                            isDropHovered = isHovered,
                                            isDragging = isBeingDragged,
                                            dragModifier = rememberDragGestureModifier(
                                                key = keyStr,
                                                controller = dragController,
                                                payload = DragPayload.Topic(item.topic, item.subjectColor),
                                                haptic = haptic,
                                                canDrop = canDropPayload,
                                                onDrop = executeDrop
                                            ),
                                            onToggleExpand = {
                                                val cur = expandedTopicIds[item.topic.id] == true
                                                expandedTopicIds[item.topic.id] = !cur
                                            },
                                            onClick = {
                                                selectedFolderId = null
                                                selectedSubjectId = item.topic.subjectId
                                                selectedTopicId = item.topic.id
                                                if (item.noteCount > 0) {
                                                    expandedTopicIds[item.topic.id] = true
                                                }
                                                if (isCompact) showMobileDetail = true
                                            }
                                        )
                                        AnimatedReorderGap(visible = showBottomGap, depth = item.depth, targetHeight = reorderGapHeight)
                                    }
                                }

                                is LearningTreeItem.NoteNode -> {
                                    val keyStr = "n_${item.note.id}"
                                    val isRootLevelNote = item.note.subjectId == null && item.note.topicId == null
                                    val reorderHit = hoveredTarget as? DropTarget.ReorderUnified
                                    val showTopGap = isRootLevelNote && reorderHit?.anchorKey == keyStr && !reorderHit.isAfter
                                    val showBottomGap = isRootLevelNote && reorderHit?.anchorKey == keyStr && reorderHit.isAfter
                                    val isBeingDragged = (dragController.activeDrag as? DragPayload.Note)?.note?.id == item.note.id
                                    Column(
                                        modifier = Modifier
                                            .animateItem(
                                                fadeInSpec = tween(140),
                                                placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                                fadeOutSpec = null
                                            )
                                            .then(
                                                if (isRootLevelNote) {
                                                    rememberDropBoundsModifier(
                                                        key = keyStr,
                                                        controller = dragController,
                                                        dropTarget = DropTarget.Note(item.note, item.siblingIndex)
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    ) {
                                        if (isRootLevelNote) {
                                            AnimatedReorderGap(visible = showTopGap, depth = item.depth, targetHeight = reorderGapHeight)
                                        }
                                        NoteTreeRowItem(
                                            note = item.note,
                                            subjectColor = item.subjectColor,
                                            depth = item.depth,
                                            isDragging = isBeingDragged,
                                            dragModifier = rememberDragGestureModifier(
                                                key = keyStr,
                                                controller = dragController,
                                                payload = DragPayload.Note(item.note, item.subjectColor),
                                                haptic = haptic,
                                                canDrop = canDropPayload,
                                                onDrop = executeDrop
                                            ),
                                            onClick = { AcademicWorkspaceState.openNoteEditor(item.note) }
                                        )
                                        if (isRootLevelNote) {
                                            AnimatedReorderGap(visible = showBottomGap, depth = item.depth, targetHeight = reorderGapHeight)
                                        }
                                    }
                                }
                            }
                        }

                        val rootSiblingsCount = if (draggingRootEligible) {
                            val folderIdsSet = folders.mapTo(HashSet()) { it.id }
                            getUnifiedSiblings(null, folderIdsSet, folders, subjects, notes).size
                        } else 0
                        val bottomRootTarget = DropTarget.ReorderUnified(
                            parentFolderId = null,
                            targetIndex = rootSiblingsCount,
                            anchorKey = "bottom_root_slot",
                            isAfter = true
                        )
                        if (draggingRootEligible && canDropPayload(activeDrag, bottomRootTarget)) {
                            item(key = "bottom_root_drop_slot") {
                                val isBottomSlotHovered = (hoveredTarget as? DropTarget.ReorderUnified)?.anchorKey == "bottom_root_slot"
                                val isNestedItem = (activeDrag as? DragPayload.Folder)?.folder?.parentFolderId != null ||
                                    (activeDrag as? DragPayload.Subject)?.subject?.folderId != null
                                val reorderGapHeight = when (activeDrag) {
                                    is DragPayload.Folder -> 66.dp
                                    is DragPayload.Subject -> 62.dp
                                    else -> 44.dp
                                }
                                DisposableEffect("bottom_root_drop_zone") {
                                    onDispose { dragController.dropTargets.remove("bottom_root_drop_zone") }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onGloballyPositioned { coords ->
                                            val root = dragController.rootCoords
                                            if (root != null && root.isAttached && coords.isAttached) {
                                                val tl = root.localPositionOf(coords, Offset.Zero)
                                                dragController.dropTargets["bottom_root_drop_zone"] = DropTargetBounds(
                                                    bottomRootTarget,
                                                    Rect(tl, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
                                                )
                                            }
                                        }
                                ) {
                                    if (isBottomSlotHovered) {
                                        AnimatedReorderGap(
                                            visible = true,
                                            depth = 0,
                                            targetHeight = reorderGapHeight
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 6.dp)
                                                .height(52.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(LernspaceSurfaceLow)
                                                .border(
                                                    width = 1.dp,
                                                    color = LernspaceBorder,
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Filled.Home, null, tint = LernspaceTextSecondary, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (isNestedItem) "Drop here to move out to Root" else "Drop here to move to bottom",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LernspaceTextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val detailSyllabusPanel: @Composable (Modifier) -> Unit = { panelModifier ->
            // ── Right Column: Folder Overview OR Selected Subject Syllabus ────
            Box(
                modifier = panelModifier.padding(vertical = 4.dp)
            ) {
                if (activeFolder != null) {
                    FolderOverviewPane(
                        folder = activeFolder,
                        allFolders = folders,
                        allSubjects = subjects,
                        allTopics = topics,
                        allNotes = notes,
                        onNavigateToFolder = { fId ->
                            selectedFolderId = fId
                            selectedTopicId = null
                        },
                        onSelectSubject = { subjId ->
                            selectedFolderId = null
                            selectedTopicId = null
                            selectedSubjectId = subjId
                            expandedSubjectIds[subjId] = true
                        },
                        onOpenNote = { note -> AcademicWorkspaceState.openNoteEditor(note) },
                        onAddSubfolder = {
                            collapsedFolderIds[activeFolder.id] = false
                            addFolderDefaultSubjectId = activeFolder.subjectId
                            addFolderDefaultParentId = activeFolder.id
                            showAddFolderDialog = true
                        },
                        onAddSubject = {
                            collapsedFolderIds[activeFolder.id] = false
                            addSubjectDefaultFolderId = activeFolder.id
                            showAddSubjectDialog = true
                        },
                        onCreateNoteInFolder = {
                            val subj = subjects.find { it.id == activeFolder.subjectId }
                            if (subj != null) {
                                val newNote = AcademicWorkspaceState.createScratchpad("Untitled Note")
                                val updated = AcademicWorkspaceState.updateNoteLinkAndTitle(
                                    noteId = newNote.id,
                                    newTitle = "Untitled Note",
                                    subject = subj,
                                    topic = null,
                                    folderId = activeFolder.id
                                )
                                if (updated != null) {
                                    AcademicWorkspaceState.openNoteEditor(updated)
                                }
                            }
                        }
                    )
                } else if (activeTopic != null && activeSubject != null) {
                    TopicExplorerPane(
                        topic = activeTopic,
                        subject = activeSubject,
                        allFolders = folders,
                        topicNotes = AcademicWorkspaceState.getNotesForTopic(activeTopic.id),
                        allNotes = notes,
                        onNavigateToFolder = { fId ->
                            selectedFolderId = fId
                            selectedTopicId = null
                        },
                        onBackToSubject = {
                            selectedTopicId = null
                        },
                        onOpenNote = { note -> AcademicWorkspaceState.openNoteEditor(note) },
                        onStatusChange = { newStatus ->
                            AcademicWorkspaceState.updateTopicStatus(activeTopic.id, newStatus)
                        },
                        onEditTopic = { topicToEdit = activeTopic }
                    )
                } else if (activeSubject == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Select a folder or subject to view its syllabus topics", color = LernspaceTextSecondary)
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val subjectFolderPath = remember(activeSubject.folderId, folders.toList()) {
                            buildFolderBreadcrumbs(activeSubject.folderId, folders)
                        }
                        if (subjectFolderPath.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                subjectFolderPath.forEachIndexed { idx, f ->
                                    if (idx > 0) {
                                        Text("/", fontSize = 12.sp, color = LernspaceTextSecondary)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { selectedFolderId = f.id }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Filled.Folder, null, tint = f.color, modifier = Modifier.size(14.dp))
                                        Text(f.name, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LernspaceTextSecondary)
                                    }
                                }
                            }
                        }

                        // 1. Subject Header & Mastery Progress Card
                        SubjectSummaryBanner(
                            subject = activeSubject,
                            totalTopics = totalCount,
                            comfortableCount = comfortableCount,
                            needsReviewCount = needsReviewCount,
                            masteryPercent = masteryPercent,
                            onAddTopic = { showAddTopicDialog = true },
                            onAddFolder = {
                                expandedSubjectIds[activeSubject.id] = true
                                addFolderDefaultSubjectId = activeSubject.id
                                addFolderDefaultParentId = null
                                showAddFolderDialog = true
                            },
                            onOpenWorkspace = { onNavigateToWorkspace?.invoke(activeSubject.id) }
                        )

                        // 2. Search & Status Filter Row
                        val searchField: @Composable (Modifier) -> Unit = { fieldMod ->
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search topics in ${activeSubject.name}...", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                                modifier = fieldMod.height(46.dp)
                            )
                        }
                        val statusFilterRow: @Composable () -> Unit = {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    FilterChip(
                                        selected = selectedStatusFilter == null,
                                        onClick = { selectedStatusFilter = null },
                                        label = { Text("All ($totalCount)", fontSize = 12.sp) },
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                }
                                items(TopicStatus.values()) { status ->
                                    val count = subjectAllTopics.count { it.status == status }
                                    if (count > 0 || selectedStatusFilter == status) {
                                        FilterChip(
                                            selected = selectedStatusFilter == status,
                                            onClick = {
                                                selectedStatusFilter = if (selectedStatusFilter == status) null else status
                                            },
                                            label = { Text("${status.label} ($count)", fontSize = 12.sp) },
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (isCompact) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                searchField(Modifier.fillMaxWidth())
                                statusFilterRow()
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                searchField(Modifier.weight(1f))
                                statusFilterRow()
                            }
                        }

                        // 3. Folders, Topics & Notes List
                        val directSubjectNotes = notes.filter { it.subjectId == activeSubject.id && it.topicId == null && it.folderId == null }
                        val subjectRootFolders = folders
                            .filter { it.subjectId == activeSubject.id && it.parentFolderId == null }
                            .sortedWith(compareBy<LearningFolderUi> { it.sortOrder }.thenBy { it.name.lowercase() })

                        if (filteredTopics.isEmpty() && subjectRootFolders.isEmpty() && directSubjectNotes.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(LernspaceSurfaceLow),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = if (searchQuery.isNotEmpty() || selectedStatusFilter != null)
                                            "No topics match your current filter"
                                        else
                                            "No topics added yet for ${activeSubject.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LernspaceTextSecondary
                                    )
                                    Button(
                                        onClick = { showAddTopicDialog = true },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = activeSubject.color)
                                    ) {
                                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add First Topic")
                                    }
                                }
                            }
                        } else {
                            var topicForNewNote by remember { mutableStateOf<TopicUi?>(null) }
                            var topicForLinkNote by remember { mutableStateOf<TopicUi?>(null) }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (subjectRootFolders.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "Folders",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = LernspaceTextSecondary
                                        )
                                    }
                                    items(subjectRootFolders.chunked(if (isCompact) 1 else 2), key = { row -> "sf_" + row.joinToString("_") { it.id } }) { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            for (sf in pair) {
                                                val noteCountInSf = notes.count { it.folderId == sf.id }
                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(LernspaceSurfaceCard)
                                                        .border(1.dp, LernspaceBorder, RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            selectedFolderId = sf.id
                                                            selectedTopicId = null
                                                        }
                                                        .padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(sf.color.copy(alpha = 0.14f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Filled.Folder, null, tint = sf.color, modifier = Modifier.size(18.dp))
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = sf.name,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = LernspaceDark,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "$noteCountInSf notes",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = LernspaceTextSecondary
                                                        )
                                                    }
                                                    Icon(Icons.Filled.ChevronRight, null, tint = LernspaceTextSecondary, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                                items(filteredTopics, key = { it.id }) { topic ->
                                    val index = subjectAllTopics.indexOfFirst { it.id == topic.id } + 1
                                    val topicNotes = AcademicWorkspaceState.getNotesForTopic(topic.id)

                                    TopicCardInteractive(
                                        index = index,
                                        topic = topic,
                                        subjectColor = activeSubject.color,
                                        attachedNotes = topicNotes,
                                        onOpenNote = { note -> AcademicWorkspaceState.openNoteEditor(note) },
                                        onCreateNote = { topicForNewNote = topic },
                                        onLinkExistingNote = { topicForLinkNote = topic },
                                        onStatusChange = { newStatus ->
                                            AcademicWorkspaceState.updateTopicStatus(topic.id, newStatus)
                                        },
                                        onEdit = { topicToEdit = topic },
                                        onDelete = {
                                            topics.remove(topic)
                                            notes.removeAll { it.topicId == topic.id }
                                            com.lernspace.app.data.local.AcademicDatabaseManager.deleteTopic(topic.id)
                                        }
                                    )
                                }

                                if (directSubjectNotes.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "Notes in ${activeSubject.name}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = LernspaceTextSecondary,
                                            modifier = Modifier.padding(top = 6.dp)
                                        )
                                    }
                                    items(directSubjectNotes.chunked(2), key = { row -> row.joinToString("_") { it.id } }) { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            for (note in pair) {
                                                ExplorerNoteCard(
                                                    note = note,
                                                    accentColor = activeSubject.color,
                                                    onClick = { AcademicWorkspaceState.openNoteEditor(note) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .alpha(if ((dragController.activeDrag as? DragPayload.Note)?.note?.id == note.id) 0.45f else 1f)
                                                        .then(
                                                            rememberDragGestureModifier(
                                                                key = "rn_${note.id}",
                                                                controller = dragController,
                                                                payload = DragPayload.Note(note, activeSubject.color),
                                                                haptic = haptic,
                                                                canDrop = canDropPayload,
                                                                onDrop = executeDrop
                                                            )
                                                        )
                                                )
                                            }
                                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }

                            topicForNewNote?.let { targetTopic ->
                                val noteScope = rememberCoroutineScope()
                                val noteCtx = androidx.compose.ui.platform.LocalContext.current
                                com.lernspace.app.ui.workspace.CreateNoteDialog(
                                    initialCanvasType = com.lernspace.app.ui.workspace.model.NoteCanvasType.PAGED_NOTE,
                                    subjects = subjects,
                                    topics = topics,
                                    initialSubject = activeSubject,
                                    initialTopic = targetTopic,
                                    allowCanvasTypeSwitch = true,
                                    onDismiss = { topicForNewNote = null },
                                    onConfirm = { title, subjectSel, topicSel, canvasType, paperStyle, paperColor, paperSize, paperOrientation, paperLineSpacing, isDarkPaper, pdfUri, pdfPages, coverStyle, coverColorArgb, customCoverUri ->
                                        topicForNewNote = null
                                        noteScope.launch {
                                            com.lernspace.app.ui.workspace.createAndOpenConfiguredNote(
                                                context = noteCtx,
                                                title = title,
                                                subject = subjectSel ?: activeSubject,
                                                topic = topicSel ?: targetTopic,
                                                canvasType = canvasType,
                                                paperStyle = paperStyle,
                                                paperColor = paperColor,
                                                paperSize = paperSize,
                                                paperOrientation = paperOrientation,
                                                paperLineSpacing = paperLineSpacing,
                                                isDarkPaper = isDarkPaper,
                                                pdfUri = pdfUri,
                                                pdfPages = pdfPages,
                                                coverStyle = coverStyle,
                                                coverColorArgb = coverColorArgb,
                                                customCoverUri = customCoverUri
                                            )
                                        }
                                    }
                                )
                            }

                            topicForLinkNote?.let { targetTopic ->
                                com.lernspace.app.ui.workspace.components.LinkExistingNoteToTopicDialog(
                                    subject = activeSubject,
                                    topic = targetTopic,
                                    allNotes = notes,
                                    onDismiss = { topicForLinkNote = null },
                                    onSelectNote = { pickedNote ->
                                        topicForLinkNote = null
                                        AcademicWorkspaceState.updateNoteLinkAndTitle(
                                            noteId = pickedNote.id,
                                            newTitle = pickedNote.title,
                                            subject = activeSubject,
                                            topic = targetTopic
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isCompact) {
            if (!showMobileDetail) {
                subjectsSidebarPanel(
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
                            .clickable { showMobileDetail = false }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Subjects",
                            tint = LernspaceDark,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Subjects & Folders",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LernspaceDark
                        )
                    }

                    detailSyllabusPanel(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        } else {
            // ── Landscape 2-Column Editorial Viewport (No Bento Grid) ─────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                subjectsSidebarPanel(
                    Modifier
                        .weight(0.75f)
                        .fillMaxHeight()
                )

                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = LernspaceBorder
                )

                detailSyllabusPanel(
                    Modifier
                        .weight(1.25f)
                        .fillMaxHeight()
                )
            }
        }
    }

    dragController.activeDrag?.let { payload ->
        DragGhostOverlay(
            payload = payload,
            hoveredTarget = hoveredTarget,
            positionProvider = { dragController.dragPositionInRoot }
        )
    }
    }
    }

    // ── Dialog: Add New Subject ───────────────────────────────────────────────
    if (showAddSubjectDialog) {
        AddSubjectDialog(
            folders = folders,
            initialFolderId = addSubjectDefaultFolderId,
            onDismiss = { showAddSubjectDialog = false },
            onConfirm = { name, code, desc, color, folderId ->
                val newId = UUID.randomUUID().toString()
                val newSubject = SubjectUi(
                    id = newId,
                    name = name,
                    code = code,
                    description = desc,
                    color = color,
                    folderId = folderId
                )
                subjects.add(newSubject)
                com.lernspace.app.data.local.AcademicDatabaseManager.persistSubject(newSubject)
                if (folderId != null) {
                    collapsedFolderIds[folderId] = false
                }
                selectedFolderId = null
                selectedSubjectId = newId
                showAddSubjectDialog = false
            }
        )
    }

    // ── Dialog: Add Folder / Divider ──────────────────────────────────────────
    if (showAddFolderDialog) {
        CreateOrEditFolderDialog(
            initialFolder = null,
            initialParentId = addFolderDefaultParentId,
            subjectId = addFolderDefaultSubjectId,
            allFolders = folders,
            onDismiss = { showAddFolderDialog = false },
            onConfirm = { name, color, parentId ->
                val newId = UUID.randomUUID().toString()
                val newFolder = LearningFolderUi(
                    id = newId,
                    name = name,
                    parentFolderId = parentId,
                    subjectId = addFolderDefaultSubjectId,
                    color = color,
                    sortOrder = folders.size
                )
                folders.add(newFolder)
                com.lernspace.app.data.local.AcademicDatabaseManager.persistLearningFolder(newFolder)
                if (parentId != null) {
                    collapsedFolderIds[parentId] = false
                }
                if (addFolderDefaultSubjectId != null) {
                    expandedSubjectIds[addFolderDefaultSubjectId!!] = true
                }
                selectedFolderId = newId
                showAddFolderDialog = false
            }
        )
    }

    // ── Dialog: Edit Folder / Divider ─────────────────────────────────────────
    folderToEdit?.let { editing ->
        CreateOrEditFolderDialog(
            initialFolder = editing,
            initialParentId = editing.parentFolderId,
            subjectId = editing.subjectId,
            allFolders = folders,
            onDismiss = { folderToEdit = null },
            onConfirm = { name, color, parentId ->
                val idx = folders.indexOfFirst { it.id == editing.id }
                if (idx != -1) {
                    val updated = folders[idx].copy(
                        name = name,
                        color = color,
                        parentFolderId = parentId
                    )
                    folders[idx] = updated
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistLearningFolder(updated)
                }
                folderToEdit = null
            }
        )
    }

    // ── Dialog: Move Subject to Folder ────────────────────────────────────────
    subjectToMove?.let { subj ->
        MoveSubjectToFolderDialog(
            subject = subj,
            allFolders = folders,
            onDismiss = { subjectToMove = null },
            onConfirm = { targetFolderId ->
                val idx = subjects.indexOfFirst { it.id == subj.id }
                if (idx != -1) {
                    val updated = subjects[idx].copy(folderId = targetFolderId)
                    subjects[idx] = updated
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistSubject(updated)
                    if (targetFolderId != null) {
                        collapsedFolderIds[targetFolderId] = false
                    }
                }
                subjectToMove = null
            }
        )
    }

    // ── Dialog: Add New Topic ─────────────────────────────────────────────────
    if (showAddTopicDialog && activeSubject != null) {
        AddTopicDialog(
            subjectName = activeSubject.name,
            onDismiss = { showAddTopicDialog = false },
            onConfirm = { title, desc, status, targetDate ->
                val newTopic = TopicUi(
                    id = UUID.randomUUID().toString(),
                    subjectId = activeSubject.id,
                    title = title,
                    description = desc,
                    status = status,
                    targetDate = targetDate.ifBlank { null }
                )
                topics.add(newTopic)
                com.lernspace.app.data.local.AcademicDatabaseManager.persistTopic(newTopic)
                showAddTopicDialog = false
            }
        )
    }

    // ── Dialog: Edit Topic ────────────────────────────────────────────────────
    topicToEdit?.let { topic ->
        EditTopicDialog(
            topic = topic,
            onDismiss = { topicToEdit = null },
            onConfirm = { updatedTitle, updatedDesc, updatedStatus, updatedTargetDate ->
                val idx = topics.indexOfFirst { it.id == topic.id }
                if (idx != -1) {
                    val updated = topics[idx].copy(
                        title = updatedTitle,
                        description = updatedDesc,
                        status = updatedStatus,
                        targetDate = updatedTargetDate.ifBlank { null }
                    )
                    topics[idx] = updated
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistTopic(updated)
                }
                topicToEdit = null
            }
        )
    }

    // ── Dialog: Change Subject Color ──────────────────────────────────────────
    subjectToChangeColor?.let { subject ->
        ChangeSubjectColorDialog(
            subject = subject,
            onDismiss = { subjectToChangeColor = null },
            onConfirm = { newColor ->
                val idx = subjects.indexOfFirst { it.id == subject.id }
                if (idx != -1) {
                    val updated = subjects[idx].copy(color = newColor)
                    subjects[idx] = updated
                    com.lernspace.app.data.local.AcademicDatabaseManager.persistSubject(updated)
                }
                subjectToChangeColor = null
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DRAG-AND-DROP CONTROLLER & HELPERS (File Explorer Manage)
// ─────────────────────────────────────────────────────────────────────────────
private sealed class DragPayload {
    data class Folder(val folder: LearningFolderUi) : DragPayload()
    data class Subject(val subject: SubjectUi) : DragPayload()
    data class Topic(val topic: TopicUi, val color: Color) : DragPayload()
    data class Note(val note: NoteUiModel, val color: Color) : DragPayload()
}

private sealed class DropTarget {
    data object Root : DropTarget()
    data class Folder(val folder: LearningFolderUi, val siblingIndex: Int = 0) : DropTarget()
    data class Subject(val subject: SubjectUi, val siblingIndex: Int = 0) : DropTarget()
    data class Topic(val topic: TopicUi, val siblingIndex: Int = 0) : DropTarget()
    data class Note(val note: NoteUiModel, val siblingIndex: Int = 0) : DropTarget()
    data class ReorderUnified(val parentFolderId: String?, val targetIndex: Int, val anchorKey: String, val isAfter: Boolean) : DropTarget()
    data class ReorderTopic(val subjectId: String, val targetIndex: Int, val anchorKey: String, val isAfter: Boolean) : DropTarget()
}

private data class DropTargetBounds(
    val target: DropTarget,
    val boundsInRoot: Rect
)

private class LearningDragController {
    var rootCoords by mutableStateOf<LayoutCoordinates?>(null)
    var listBoundsInRoot by mutableStateOf<Rect?>(null)
    var folderGapPx by mutableStateOf(190f)
    var subjectGapPx by mutableStateOf(180f)
    var topicGapPx by mutableStateOf(130f)
    var activeDrag by mutableStateOf<DragPayload?>(null)
    var activeDragKey by mutableStateOf<String?>(null)
    var isSourceItemAttached by mutableStateOf(false)
    var dragStartPositionInRoot by mutableStateOf(Offset.Zero)
    var dragPositionInRoot by mutableStateOf(Offset.Zero)
    var hoveredTarget by mutableStateOf<DropTarget?>(null)
    var lastTargetSwitchMs by mutableStateOf(0L)
    var lastSwitchAnchorKey by mutableStateOf<String?>(null)
    var lastSwitchPosY by mutableStateOf(0f)
    val dropTargets = HashMap<String, DropTargetBounds>()

    private fun anchorKeyOf(target: DropTarget?): String? = when (target) {
        is DropTarget.Folder -> "f_${target.folder.id}"
        is DropTarget.Subject -> "s_${target.subject.id}"
        is DropTarget.Topic -> "t_${target.topic.id}"
        is DropTarget.Note -> "n_${target.note.id}"
        is DropTarget.ReorderUnified -> target.anchorKey
        is DropTarget.ReorderTopic -> target.anchorKey
        else -> null
    }

    fun findHoveredTarget(canDrop: (DragPayload?, DropTarget) -> Boolean): DropTarget? {
        val drag = activeDrag ?: return null
        val pos = dragPositionInRoot
        val dx = pos.x - dragStartPositionInRoot.x
        val dy = pos.y - dragStartPositionInRoot.y
        if ((dx * dx + dy * dy) < 28f * 28f) return null
        val currentHovered = hoveredTarget
        val approxGapPx = when (drag) {
            is DragPayload.Folder -> folderGapPx
            is DragPayload.Subject -> subjectGapPx
            is DragPayload.Note -> if (drag.note.subjectId == null) subjectGapPx else topicGapPx
            else -> topicGapPx
        }
        val nowMs = android.os.SystemClock.uptimeMillis()

        for ((_, entry) in dropTargets) {
            val rect = entry.boundsInRoot
            if (!rect.contains(pos)) continue
            val relY = ((pos.y - rect.top) / rect.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val resolved: DropTarget = when (val base = entry.target) {
                is DropTarget.Subject -> {
                    val keyStr = "s_${base.subject.id}"
                    val prevReorder = currentHovered as? DropTarget.ReorderUnified
                    val isSameReorder = prevReorder?.anchorKey == keyStr
                    val baseRowHeight = if (isSameReorder && rect.height > approxGapPx * 1.2f) {
                        (rect.height - approxGapPx).coerceAtLeast(approxGapPx * 0.6f)
                    } else {
                        rect.height
                    }
                    val activeGap = if (isSameReorder) (rect.height - baseRowHeight).coerceAtLeast(0f) else 0f
                    if (drag is DragPayload.Folder || drag is DragPayload.Subject) {
                        val isAfter = when {
                            isSameReorder && !prevReorder!!.isAfter && pos.y <= rect.top + activeGap + baseRowHeight * 0.55f -> false
                            isSameReorder && prevReorder!!.isAfter && pos.y >= rect.bottom - activeGap - baseRowHeight * 0.55f -> true
                            else -> relY >= 0.5f
                        }
                        DropTarget.ReorderUnified(
                            parentFolderId = base.subject.folderId,
                            targetIndex = if (!isAfter) base.siblingIndex else base.siblingIndex + 1,
                            anchorKey = keyStr,
                            isAfter = isAfter
                        )
                    } else if (drag is DragPayload.Note) {
                        when {
                            isSameReorder && !prevReorder!!.isAfter && pos.y <= rect.top + activeGap + baseRowHeight * 0.25f ->
                                DropTarget.ReorderUnified(base.subject.folderId, base.siblingIndex, keyStr, false)
                            isSameReorder && prevReorder!!.isAfter && pos.y >= rect.bottom - activeGap - baseRowHeight * 0.25f ->
                                DropTarget.ReorderUnified(base.subject.folderId, base.siblingIndex + 1, keyStr, true)
                            !isSameReorder && relY < 0.22f ->
                                DropTarget.ReorderUnified(base.subject.folderId, base.siblingIndex, keyStr, false)
                            !isSameReorder && relY > 0.78f ->
                                DropTarget.ReorderUnified(base.subject.folderId, base.siblingIndex + 1, keyStr, true)
                            else -> base
                        }
                    } else {
                        base
                    }
                }
                is DropTarget.Folder -> {
                    if (drag is DragPayload.Folder || drag is DragPayload.Subject || drag is DragPayload.Note) {
                        val keyStr = "f_${base.folder.id}"
                        val prevReorder = currentHovered as? DropTarget.ReorderUnified
                        val isSameReorder = prevReorder?.anchorKey == keyStr
                        val baseRowHeight = if (isSameReorder && rect.height > approxGapPx * 1.2f) {
                            (rect.height - approxGapPx).coerceAtLeast(approxGapPx * 0.6f)
                        } else {
                            rect.height
                        }
                        val activeGap = if (isSameReorder) (rect.height - baseRowHeight).coerceAtLeast(0f) else 0f
                        when {
                            isSameReorder && !prevReorder!!.isAfter && pos.y <= rect.top + activeGap + baseRowHeight * 0.25f ->
                                DropTarget.ReorderUnified(base.folder.parentFolderId, base.siblingIndex, keyStr, false)
                            isSameReorder && prevReorder!!.isAfter && pos.y >= rect.bottom - activeGap - baseRowHeight * 0.25f ->
                                DropTarget.ReorderUnified(base.folder.parentFolderId, base.siblingIndex + 1, keyStr, true)
                            !isSameReorder && relY < 0.22f ->
                                DropTarget.ReorderUnified(base.folder.parentFolderId, base.siblingIndex, keyStr, false)
                            !isSameReorder && relY > 0.78f ->
                                DropTarget.ReorderUnified(base.folder.parentFolderId, base.siblingIndex + 1, keyStr, true)
                            else -> base
                        }
                    } else {
                        base
                    }
                }
                is DropTarget.Note -> {
                    if (((drag is DragPayload.Folder && drag.folder.subjectId == null) ||
                            drag is DragPayload.Subject ||
                            drag is DragPayload.Note) &&
                        base.note.subjectId == null && base.note.topicId == null
                    ) {
                        val keyStr = "n_${base.note.id}"
                        val prevReorder = currentHovered as? DropTarget.ReorderUnified
                        val isSameReorder = prevReorder?.anchorKey == keyStr
                        val baseRowHeight = if (isSameReorder && rect.height > approxGapPx * 1.2f) {
                            (rect.height - approxGapPx).coerceAtLeast(approxGapPx * 0.6f)
                        } else {
                            rect.height
                        }
                        val activeGap = if (isSameReorder) (rect.height - baseRowHeight).coerceAtLeast(0f) else 0f
                        val isAfter = when {
                            isSameReorder && !prevReorder!!.isAfter && pos.y <= rect.top + activeGap + baseRowHeight * 0.55f -> false
                            isSameReorder && prevReorder!!.isAfter && pos.y >= rect.bottom - activeGap - baseRowHeight * 0.55f -> true
                            else -> relY >= 0.5f
                        }
                        DropTarget.ReorderUnified(
                            parentFolderId = base.note.folderId,
                            targetIndex = if (!isAfter) base.siblingIndex else base.siblingIndex + 1,
                            anchorKey = keyStr,
                            isAfter = isAfter
                        )
                    } else {
                        base
                    }
                }
                is DropTarget.Topic -> {
                    if (drag is DragPayload.Topic) {
                        val keyStr = "t_${base.topic.id}"
                        val prevReorder = currentHovered as? DropTarget.ReorderTopic
                        val isSameReorder = prevReorder?.anchorKey == keyStr
                        val baseRowHeight = if (isSameReorder && rect.height > approxGapPx * 1.2f) {
                            (rect.height - approxGapPx).coerceAtLeast(approxGapPx * 0.6f)
                        } else {
                            rect.height
                        }
                        val activeGap = if (isSameReorder) (rect.height - baseRowHeight).coerceAtLeast(0f) else 0f
                        val isAfter = when {
                            isSameReorder && !prevReorder!!.isAfter && pos.y <= rect.top + activeGap + baseRowHeight * 0.55f -> false
                            isSameReorder && prevReorder!!.isAfter && pos.y >= rect.bottom - activeGap - baseRowHeight * 0.55f -> true
                            else -> relY >= 0.5f
                        }
                        DropTarget.ReorderTopic(
                            subjectId = base.topic.subjectId,
                            targetIndex = if (!isAfter) base.siblingIndex else base.siblingIndex + 1,
                            anchorKey = keyStr,
                            isAfter = isAfter
                        )
                    } else {
                        base
                    }
                }
                else -> base
            }
            if (canDrop(drag, resolved)) {
                val resolvedAnchor = anchorKeyOf(resolved)
                val currentAnchor = anchorKeyOf(currentHovered)
                if (currentHovered != null &&
                    resolved != currentHovered &&
                    resolvedAnchor != null &&
                    resolvedAnchor == currentAnchor &&
                    lastSwitchAnchorKey == resolvedAnchor &&
                    (nowMs - lastTargetSwitchMs) < 220L &&
                    kotlin.math.abs(pos.y - lastSwitchPosY) < 28f &&
                    canDrop(drag, currentHovered)
                ) {
                    return currentHovered
                }
                if (resolved != currentHovered) {
                    lastTargetSwitchMs = nowMs
                    lastSwitchAnchorKey = resolvedAnchor
                    lastSwitchPosY = pos.y
                }
                return resolved
            }
        }
        val bottomEntry = dropTargets["bottom_root_drop_zone"]
        val listRect = listBoundsInRoot
        if (bottomEntry != null && listRect != null && listRect.contains(pos) && pos.y >= bottomEntry.boundsInRoot.top) {
            if (canDrop(drag, bottomEntry.target)) {
                return bottomEntry.target
            }
        }
        return null
    }

    fun refreshHoveredTarget(canDrop: (DragPayload?, DropTarget) -> Boolean) {
        val next = findHoveredTarget(canDrop)
        if (hoveredTarget != next) {
            hoveredTarget = next
        }
    }
}

@Composable
private fun AnimatedReorderGap(
    visible: Boolean,
    depth: Int,
    targetHeight: androidx.compose.ui.unit.Dp
) {
    if (!visible) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth * 14).dp, top = 2.dp, bottom = 2.dp)
            .height(targetHeight)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFF1F5F9)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Place here",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF64748B)
        )
    }
}

@Composable
private fun rememberDropBoundsModifier(
    key: String,
    controller: LearningDragController,
    dropTarget: DropTarget
): Modifier {
    DisposableEffect(key) {
        onDispose { controller.dropTargets.remove(key) }
    }
    val latestDropTarget by rememberUpdatedState(dropTarget)
    return Modifier.onGloballyPositioned { coords ->
        val root = controller.rootCoords
        if (root != null && root.isAttached && coords.isAttached) {
            val topLeft = root.localPositionOf(coords, Offset.Zero)
            val rect = Rect(topLeft, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
            controller.dropTargets[key] = DropTargetBounds(latestDropTarget, rect)
        }
    }
}

@Composable
private fun rememberDragGestureModifier(
    key: String,
    controller: LearningDragController,
    payload: DragPayload,
    haptic: HapticFeedback,
    canDrop: (DragPayload?, DropTarget) -> Boolean,
    onDrop: (DragPayload, DropTarget) -> Unit
): Modifier {
    var itemCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val latestPayload by rememberUpdatedState(payload)
    val latestCanDrop by rememberUpdatedState(canDrop)
    val latestOnDrop by rememberUpdatedState(onDrop)

    DisposableEffect(key) {
        onDispose {
            if (controller.activeDrag != null && controller.activeDragKey == key) {
                controller.isSourceItemAttached = false
            }
        }
    }

    return Modifier
        .onGloballyPositioned { itemCoords = it }
        .pointerInput(key) {
            detectDragGesturesAfterLongPress(
                onDragStart = { localOffset ->
                    val root = controller.rootCoords ?: return@detectDragGesturesAfterLongPress
                    val item = itemCoords ?: return@detectDragGesturesAfterLongPress
                    if (!root.isAttached || !item.isAttached) return@detectDragGesturesAfterLongPress
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val startPos = root.localPositionOf(item, localOffset)
                    controller.activeDrag = latestPayload
                    controller.activeDragKey = key
                    controller.isSourceItemAttached = true
                    controller.dragStartPositionInRoot = startPos
                    controller.dragPositionInRoot = startPos
                    controller.hoveredTarget = null
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    val root = controller.rootCoords
                    val item = itemCoords
                    if (root != null && root.isAttached && item != null && item.isAttached) {
                        controller.dragPositionInRoot = root.localPositionOf(item, change.position)
                    } else {
                        controller.dragPositionInRoot += dragAmount
                    }
                    controller.refreshHoveredTarget(latestCanDrop)
                },
                onDragEnd = {
                    val currentPayload = controller.activeDrag
                    val target = controller.findHoveredTarget(latestCanDrop)
                    controller.hoveredTarget = null
                    controller.activeDrag = null
                    controller.activeDragKey = null
                    controller.isSourceItemAttached = false
                    if (currentPayload != null && target != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestOnDrop(currentPayload, target)
                    }
                },
                onDragCancel = {
                    controller.isSourceItemAttached = false
                }
            )
        }
}

@Composable
private fun DragGhostOverlay(
    payload: DragPayload,
    hoveredTarget: DropTarget?,
    positionProvider: () -> Offset
) {
    val (title, tint) = when (payload) {
        is DragPayload.Folder -> payload.folder.name to payload.folder.color
        is DragPayload.Subject -> payload.subject.name to payload.subject.color
        is DragPayload.Topic -> payload.topic.title to payload.color
        is DragPayload.Note -> payload.note.title to payload.color
    }
    val targetHint = when (hoveredTarget) {
        is DropTarget.Root -> "Move to Root"
        is DropTarget.Folder -> "Move to ${hoveredTarget.folder.name}"
        is DropTarget.Subject -> "Move to ${hoveredTarget.subject.name}"
        is DropTarget.Topic -> "Move to ${hoveredTarget.topic.title}"
        is DropTarget.Note -> "Reorder here"
        is DropTarget.ReorderUnified -> if (hoveredTarget.parentFolderId == null) "Place at Root" else "Reorder here"
        is DropTarget.ReorderTopic -> "Reorder here"
        null -> null
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = LernspaceSurfaceCard,
        shadowElevation = 8.dp,
        border = androidx.compose.foundation.BorderStroke(
            1.5.dp,
            if (targetHint != null) AccentBlue else LernspaceBorder
        ),
        modifier = Modifier
            .offset {
                val pos = positionProvider()
                IntOffset(
                    x = (pos.x + 18f).roundToInt(),
                    y = (pos.y - 42f).roundToInt().coerceAtLeast(0)
                )
            }
            .widthIn(min = 160.dp, max = 280.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = LernspaceDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (targetHint != null) {
                    Text(
                        text = targetHint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// TREE MODEL & HELPERS (Notability-style nested folders + subjects)
// ─────────────────────────────────────────────────────────────────────────────
private sealed class LearningTreeItem {
    data class FolderNode(
        val folder: LearningFolderUi,
        val depth: Int,
        val itemCount: Int,
        val siblingIndex: Int,
        val hasChildren: Boolean = itemCount > 0
    ) : LearningTreeItem()

    data class SubjectNode(
        val subject: SubjectUi,
        val depth: Int,
        val hasChildren: Boolean,
        val siblingIndex: Int
    ) : LearningTreeItem()

    data class TopicNode(
        val topic: TopicUi,
        val subjectColor: Color,
        val depth: Int,
        val noteCount: Int,
        val siblingIndex: Int
    ) : LearningTreeItem()

    data class NoteNode(
        val note: NoteUiModel,
        val subjectColor: Color,
        val depth: Int,
        val siblingIndex: Int = 0
    ) : LearningTreeItem()
}

private fun countSubjectsInSubtree(
    folderId: String,
    folders: List<LearningFolderUi>,
    subjects: List<SubjectUi>,
    notes: List<NoteUiModel> = emptyList(),
    visited: MutableSet<String> = HashSet()
): Int {
    if (!visited.add(folderId)) return 0
    var total = subjects.count { it.folderId == folderId } +
        notes.count { it.subjectId == null && it.topicId == null && it.folderId == folderId }
    for (child in folders) {
        if (child.subjectId == null && child.parentFolderId == folderId) {
            total += countSubjectsInSubtree(child.id, folders, subjects, notes, visited)
        }
    }
    return total
}

private sealed class UnifiedTreeSibling(val sortOrder: Int, val name: String, val key: String) {
    class FolderItem(val folder: LearningFolderUi) : UnifiedTreeSibling(folder.sortOrder, folder.name, "f_${folder.id}")
    class SubjectItem(val subject: SubjectUi) : UnifiedTreeSibling(subject.sortOrder, subject.name, "s_${subject.id}")
    class NoteItem(val note: NoteUiModel) : UnifiedTreeSibling(note.sortOrder, note.title, "n_${note.id}")
}

private fun getUnifiedSiblings(
    parentId: String?,
    folderIds: Set<String>,
    folders: List<LearningFolderUi>,
    subjects: List<SubjectUi>,
    notes: List<NoteUiModel>
): List<UnifiedTreeSibling> {
    val childFolders = folders
        .filter { f ->
            f.subjectId == null && run {
                val effectiveParent = if (f.parentFolderId != null && f.parentFolderId in folderIds) f.parentFolderId else null
                effectiveParent == parentId
            }
        }
        .map { UnifiedTreeSibling.FolderItem(it) }
    val childSubjects = subjects
        .filter { s ->
            val effectiveFolder = if (s.folderId != null && s.folderId in folderIds) s.folderId else null
            effectiveFolder == parentId
        }
        .map { UnifiedTreeSibling.SubjectItem(it) }
    val childNotes = notes
        .filter { n ->
            val effectiveFolder = if (n.folderId != null && n.folderId in folderIds) n.folderId else null
            n.subjectId == null && n.topicId == null && effectiveFolder == parentId
        }
        .map { UnifiedTreeSibling.NoteItem(it) }
    return (childFolders + childSubjects + childNotes)
        .sortedWith(compareBy<UnifiedTreeSibling> { it.sortOrder }.thenBy { it.name.lowercase() })
}

private fun maxUnifiedSortOrder(
    parentId: String?,
    folders: List<LearningFolderUi>,
    subjects: List<SubjectUi>,
    notes: List<NoteUiModel>
): Int {
    val maxF = folders.filter { it.subjectId == null && it.parentFolderId == parentId }.maxOfOrNull { it.sortOrder } ?: -1
    val maxS = subjects.filter { it.folderId == parentId }.maxOfOrNull { it.sortOrder } ?: -1
    val maxN = notes.filter { it.subjectId == null && it.topicId == null && it.folderId == parentId }.maxOfOrNull { it.sortOrder } ?: -1
    return maxOf(maxF, maxS, maxN)
}

private fun buildLearningTreeRows(
    folders: List<LearningFolderUi>,
    subjects: List<SubjectUi>,
    topics: List<TopicUi>,
    notes: List<NoteUiModel>,
    collapsedFolderIds: Map<String, Boolean>,
    expandedSubjectIds: Map<String, Boolean>,
    expandedTopicIds: Map<String, Boolean>
): List<LearningTreeItem> {
    val result = mutableListOf<LearningTreeItem>()
    val outerFolderIds = folders.filter { it.subjectId == null }.mapTo(HashSet()) { it.id }
    val visited = HashSet<String>()

    fun countNotesInSubjectFolder(folderId: String, subjectId: String, guard: MutableSet<String> = HashSet()): Int {
        if (!guard.add(folderId)) return 0
        var total = notes.count { it.subjectId == subjectId && it.folderId == folderId }
        for (child in folders) {
            if (child.subjectId == subjectId && child.parentFolderId == folderId) {
                total += countNotesInSubjectFolder(child.id, subjectId, guard)
            }
        }
        return total
    }

    fun appendSubjectFolders(subject: SubjectUi, parentFolderId: String?, depth: Int, folderVisited: MutableSet<String>) {
        val childFolders = folders
            .filter { it.subjectId == subject.id && it.parentFolderId == parentFolderId }
            .sortedWith(compareBy<LearningFolderUi> { it.sortOrder }.thenBy { it.name.lowercase() })
        childFolders.forEachIndexed { idx, folder ->
            if (!folderVisited.add(folder.id)) return@forEachIndexed
            val noteCount = countNotesInSubjectFolder(folder.id, subject.id)
            val hasSubfolders = folders.any { it.subjectId == subject.id && it.parentFolderId == folder.id }
            result.add(LearningTreeItem.FolderNode(folder, depth, noteCount, idx, hasChildren = noteCount > 0 || hasSubfolders))
            if (collapsedFolderIds[folder.id] != true) {
                appendSubjectFolders(subject, folder.id, depth + 1, folderVisited)
                val folderNotes = notes.filter { it.subjectId == subject.id && it.folderId == folder.id && it.topicId == null }
                for (note in folderNotes) {
                    result.add(LearningTreeItem.NoteNode(note, subject.color, depth + 1))
                }
            }
        }
    }

    fun appendChildren(parentId: String?, depth: Int) {
        val unifiedSiblings = getUnifiedSiblings(parentId, outerFolderIds, folders, subjects, notes)
        unifiedSiblings.forEachIndexed { siblingIdx, sib ->
            when (sib) {
                is UnifiedTreeSibling.FolderItem -> {
                    val folder = sib.folder
                    if (!visited.add(folder.id)) return@forEachIndexed
                    val count = countSubjectsInSubtree(folder.id, folders, subjects, notes)
                    val hasSubfolders = folders.any { it.subjectId == null && it.parentFolderId == folder.id }
                    result.add(LearningTreeItem.FolderNode(folder, depth, count, siblingIdx, hasChildren = count > 0 || hasSubfolders))
                    if (collapsedFolderIds[folder.id] != true) {
                        appendChildren(folder.id, depth + 1)
                    }
                }
                is UnifiedTreeSibling.SubjectItem -> {
                    val subject = sib.subject
                    val subjectFolders = folders.filter { it.subjectId == subject.id }
                    val subjectTopics = topics
                        .filter { it.subjectId == subject.id }
                        .sortedWith(compareBy<TopicUi> { it.sortOrder }.thenBy { it.title.lowercase() })
                    val directNotes = notes.filter { it.subjectId == subject.id && it.topicId == null && it.folderId == null }
                    val hasChildren = subjectFolders.isNotEmpty() || subjectTopics.isNotEmpty() || directNotes.isNotEmpty()
                    result.add(LearningTreeItem.SubjectNode(subject, depth, hasChildren, siblingIdx))
                    if (hasChildren && expandedSubjectIds[subject.id] == true) {
                        appendSubjectFolders(subject, null, depth + 1, HashSet())
                        subjectTopics.forEachIndexed { tIdx, topic ->
                            val topicNotes = notes.filter { it.topicId == topic.id }
                            result.add(LearningTreeItem.TopicNode(topic, subject.color, depth + 1, topicNotes.size, tIdx))
                            if (topicNotes.isNotEmpty() && expandedTopicIds[topic.id] == true) {
                                for (note in topicNotes) {
                                    result.add(LearningTreeItem.NoteNode(note, subject.color, depth + 2))
                                }
                            }
                        }
                        for (note in directNotes) {
                            result.add(LearningTreeItem.NoteNode(note, subject.color, depth + 1))
                        }
                    }
                }
                is UnifiedTreeSibling.NoteItem -> {
                    result.add(LearningTreeItem.NoteNode(sib.note, Color(0xFF64748B), depth, siblingIdx))
                }
            }
        }
    }

    appendChildren(parentId = null, depth = 0)
    return result
}

private fun buildFolderBreadcrumbs(
    folderId: String?,
    folders: List<LearningFolderUi>
): List<LearningFolderUi> {
    val path = mutableListOf<LearningFolderUi>()
    val visited = HashSet<String>()
    var currentId = folderId
    while (currentId != null && visited.add(currentId)) {
        val f = folders.find { it.id == currentId } ?: break
        path.add(f)
        currentId = f.parentFolderId
    }
    return path.reversed()
}

private fun collectDescendantFolderIds(
    rootFolderId: String,
    folders: List<LearningFolderUi>,
    out: MutableSet<String> = HashSet()
): Set<String> {
    if (!out.add(rootFolderId)) return out
    for (f in folders) {
        if (f.parentFolderId == rootFolderId) {
            collectDescendantFolderIds(f.id, folders, out)
        }
    }
    return out
}

@Composable
private fun FolderTreeRowItem(
    folder: LearningFolderUi,
    depth: Int,
    itemCount: Int,
    hasChildren: Boolean = itemCount > 0,
    isExpanded: Boolean,
    isSelected: Boolean,
    isDropHovered: Boolean = false,
    isDragging: Boolean = false,
    dragModifier: Modifier = Modifier,
    onToggleExpand: () -> Unit,
    onClick: () -> Unit,
    onAddSubfolder: () -> Unit,
    onAddSubjectHere: () -> Unit,
    onEditFolder: () -> Unit,
    onDeleteFolder: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    val isTopLevel = depth == 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth * 14).dp, top = if (isTopLevel) 2.dp else 0.dp, bottom = if (isTopLevel) 2.dp else 0.dp)
            .alpha(if (isDragging) 0.45f else 1f)
            .clip(RoundedCornerShape(if (isTopLevel) 10.dp else 8.dp))
            .background(
                when {
                    isDropHovered -> AccentBlue.copy(alpha = 0.14f)
                    isSelected -> LernspaceSurfaceLow
                    isTopLevel -> LernspaceSurfaceCard
                    else -> Color.Transparent
                }
            )
            .then(
                when {
                    isDropHovered -> Modifier.border(1.5.dp, AccentBlue, RoundedCornerShape(if (isTopLevel) 10.dp else 8.dp))
                    isTopLevel -> Modifier.border(1.dp, LernspaceBorder, RoundedCornerShape(10.dp))
                    else -> Modifier
                }
            )
            .then(dragModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = if (isTopLevel) 8.dp else 6.dp, vertical = if (isTopLevel) 10.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isTopLevel) 8.dp else 6.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(if (isTopLevel) 42.dp else 30.dp)
                    .clip(RoundedCornerShape(if (isTopLevel) 9.dp else 6.dp))
                    .background(folder.color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.FolderOpen else Icons.Filled.Folder,
                    contentDescription = null,
                    tint = folder.color,
                    modifier = Modifier.size(if (isTopLevel) 22.dp else 16.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    fontSize = if (isTopLevel) 15.sp else 13.5.sp,
                    fontWeight = if (isTopLevel || isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = LernspaceDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isTopLevel) {
                    Text(
                        text = if (itemCount > 0) "$itemCount items inside" else "Empty folder",
                        style = MaterialTheme.typography.labelSmall,
                        color = LernspaceTextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (itemCount > 0) {
                Text(
                    text = itemCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = LernspaceTextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            if (hasChildren) {
                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fn_more),
                        contentDescription = "Folder Options",
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("New Subfolder") },
                        leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null, tint = AccentBlue, modifier = Modifier.size(16.dp)) },
                        onClick = { showMenu = false; onAddSubfolder() }
                    )
                    DropdownMenuItem(
                        text = { Text("New Subject Here") },
                        leadingIcon = { Icon(Icons.Filled.Add, null, tint = AccentBlue, modifier = Modifier.size(16.dp)) },
                        onClick = { showMenu = false; onAddSubjectHere() }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit Folder") },
                        leadingIcon = { Icon(Icons.Filled.Edit, null, tint = LernspaceDark, modifier = Modifier.size(16.dp)) },
                        onClick = { showMenu = false; onEditFolder() }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Delete Folder", color = Color(0xFFEF4444)) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp)) },
                        onClick = { showMenu = false; onDeleteFolder() }
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderOverviewPane(
    folder: LearningFolderUi,
    allFolders: List<LearningFolderUi>,
    allSubjects: List<SubjectUi>,
    allTopics: List<TopicUi>,
    allNotes: List<NoteUiModel>,
    onNavigateToFolder: (String) -> Unit,
    onSelectSubject: (String) -> Unit,
    onOpenNote: (NoteUiModel) -> Unit,
    onAddSubfolder: () -> Unit,
    onAddSubject: () -> Unit,
    onCreateNoteInFolder: () -> Unit
) {
    val breadcrumbs = remember(folder.id, allFolders.toList()) {
        buildFolderBreadcrumbs(folder.id, allFolders)
    }
    val childFolders = allFolders
        .filter { it.parentFolderId == folder.id }
        .sortedWith(compareBy<LearningFolderUi> { it.sortOrder }.thenBy { it.name.lowercase() })
    val isSubjectFolder = folder.subjectId != null
    val childSubjects = if (isSubjectFolder) emptyList() else allSubjects.filter { it.folderId == folder.id }
    val folderNotes = if (isSubjectFolder) {
        allNotes.filter { it.folderId == folder.id }
    } else {
        allNotes.filter { it.subjectId == null && it.topicId == null && it.folderId == folder.id }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (breadcrumbs.size > 1) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                breadcrumbs.forEachIndexed { idx, crumb ->
                    if (idx > 0) Text("/", fontSize = 12.sp, color = LernspaceTextSecondary)
                    Text(
                        text = crumb.name,
                        fontSize = 12.sp,
                        fontWeight = if (crumb.id == folder.id) FontWeight.Bold else FontWeight.Medium,
                        color = if (crumb.id == folder.id) LernspaceDark else LernspaceTextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = crumb.id != folder.id) { onNavigateToFolder(crumb.id) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Folder Header Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LernspaceSurfaceLow)
                .border(1.dp, LernspaceBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(folder.color.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.FolderOpen, null, tint = folder.color, modifier = Modifier.size(24.dp))
                }
                Column {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    Text(
                        text = if (isSubjectFolder) {
                            "${childFolders.size} subfolders • ${folderNotes.size} notes"
                        } else {
                            val notesPart = if (folderNotes.isNotEmpty()) " • ${folderNotes.size} notes" else ""
                            "${childFolders.size} subfolders • ${childSubjects.size} subjects$notesPart"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = LernspaceTextSecondary
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onAddSubfolder,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.CreateNewFolder, null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Subfolder", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LernspaceDark)
                }
                Button(
                    onClick = if (isSubjectFolder) onCreateNoteInFolder else onAddSubject,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isSubjectFolder) "Note" else "Subject", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (childFolders.isEmpty() && childSubjects.isEmpty() && folderNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Folder ini masih kosong.\nTambahkan subfolder atau mata kuliah di atas.",
                    color = LernspaceTextSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (childFolders.isNotEmpty()) {
                    item {
                        Text(
                            text = "Subfolders",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceTextSecondary
                        )
                    }
                    items(childFolders.chunked(2), key = { row -> row.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            for (sub in pair) {
                                val count = countSubjectsInSubtree(sub.id, allFolders, allSubjects, allNotes)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(LernspaceSurfaceCard)
                                        .border(1.dp, LernspaceBorder, RoundedCornerShape(10.dp))
                                        .clickable { onNavigateToFolder(sub.id) }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(sub.color.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Folder, null, tint = sub.color, modifier = Modifier.size(18.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = sub.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LernspaceDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isSubjectFolder) {
                                                "${allNotes.count { it.folderId == sub.id }} notes"
                                            } else {
                                                "$count subjects"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LernspaceTextSecondary
                                        )
                                    }
                                    Icon(Icons.Filled.ChevronRight, null, tint = LernspaceTextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                if (childSubjects.isNotEmpty()) {
                    item {
                        Text(
                            text = "Subjects",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceTextSecondary,
                            modifier = Modifier.padding(top = if (childFolders.isNotEmpty()) 6.dp else 0.dp)
                        )
                    }
                    items(childSubjects.chunked(2), key = { row -> row.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            for (subj in pair) {
                                val subjTopics = allTopics.filter { it.subjectId == subj.id }
                                val mastered = subjTopics.count { it.status == TopicStatus.COMFORTABLE || it.status == TopicStatus.MASTERED }
                                val pct = if (subjTopics.isNotEmpty()) (mastered * 100f / subjTopics.size).toInt() else 0
                                val noteCount = allNotes.count { it.subjectId == subj.id }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(LernspaceSurfaceCard)
                                        .border(1.dp, LernspaceBorder, RoundedCornerShape(10.dp))
                                        .clickable { onSelectSubject(subj.id) }
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(subj.color)
                                        )
                                        Text(
                                            text = subj.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = LernspaceDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Text(
                                        text = "${subj.code.ifBlank { "Course" }} • ${subjTopics.size} topics • $noteCount notes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LernspaceTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    LinearProgressIndicator(
                                        progress = { pct / 100f },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp)),
                                        color = subj.color,
                                        trackColor = Color(0xFFE2E8F0)
                                    )
                                }
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (folderNotes.isNotEmpty()) {
                    item {
                        Text(
                            text = "Notes",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceTextSecondary,
                            modifier = Modifier.padding(top = if (childFolders.isNotEmpty()) 6.dp else 0.dp)
                        )
                    }
                    items(folderNotes.chunked(2), key = { row -> "fn_" + row.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            for (note in pair) {
                                ExplorerNoteCard(
                                    note = note,
                                    accentColor = folder.color,
                                    onClick = { onOpenNote(note) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Topic & Note Tree Rows + Topic Explorer & Note Card
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun TopicTreeRowItem(
    topic: TopicUi,
    subjectColor: Color,
    depth: Int,
    noteCount: Int,
    isExpanded: Boolean = false,
    isSelected: Boolean,
    isDropHovered: Boolean = false,
    isDragging: Boolean = false,
    dragModifier: Modifier = Modifier,
    onToggleExpand: () -> Unit = {},
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth * 14).dp)
            .alpha(if (isDragging) 0.45f else 1f)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    isDropHovered -> AccentBlue.copy(alpha = 0.14f)
                    isSelected -> LernspaceSurfaceLow
                    else -> Color.Transparent
                }
            )
            .then(
                if (isDropHovered) Modifier.border(1.5.dp, AccentBlue, RoundedCornerShape(8.dp))
                else Modifier
            )
            .then(dragModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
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
                    .background(topic.status.chipFg.takeIf { topic.status != TopicStatus.NOT_STARTED } ?: subjectColor.copy(alpha = 0.5f))
            )
            Text(
                text = topic.title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = LernspaceDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        if (noteCount > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(start = 6.dp)
            ) {
                Text(
                    text = noteCount.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = LernspaceTextSecondary
                )
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onToggleExpand),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = if (isExpanded) "Collapse topic" else "Expand topic",
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteTreeRowItem(
    note: NoteUiModel,
    subjectColor: Color,
    depth: Int,
    isDragging: Boolean = false,
    dragModifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isTopLevel = depth == 0
    if (isTopLevel) {
        val typeLabel = when (note.canvasType) {
            com.lernspace.app.ui.workspace.model.NoteCanvasType.INFINITE_SCRATCHPAD -> "Scratchpad · ${note.paperStyle.displayName}"
            com.lernspace.app.ui.workspace.model.NoteCanvasType.DOC_DOCUMENT -> "Dokumen .doc"
            com.lernspace.app.ui.workspace.model.NoteCanvasType.PDF_DOCUMENT -> "Dokumen PDF"
            com.lernspace.app.ui.workspace.model.NoteCanvasType.PAGED_NOTE -> "Notebook · ${note.paperStyle.displayName}"
        }
        val rowIcon = when (note.canvasType) {
            com.lernspace.app.ui.workspace.model.NoteCanvasType.INFINITE_SCRATCHPAD -> Icons.Filled.Draw
            com.lernspace.app.ui.workspace.model.NoteCanvasType.DOC_DOCUMENT -> Icons.Filled.Article
            com.lernspace.app.ui.workspace.model.NoteCanvasType.PDF_DOCUMENT -> Icons.Filled.Description
            com.lernspace.app.ui.workspace.model.NoteCanvasType.PAGED_NOTE -> Icons.Filled.Book
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 2.dp)
                .alpha(if (isDragging) 0.45f else 1f)
                .clip(RoundedCornerShape(10.dp))
                .background(LernspaceSurfaceCard)
                .border(1.dp, LernspaceBorder, RoundedCornerShape(10.dp))
                .then(dragModifier)
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(subjectColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = rowIcon,
                    contentDescription = null,
                    tint = subjectColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LernspaceDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = typeLabel,
                    fontSize = 11.5.sp,
                    color = LernspaceTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = (depth * 14).dp)
                .alpha(if (isDragging) 0.45f else 1f)
                .clip(RoundedCornerShape(8.dp))
                .then(dragModifier)
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_fn_note),
                contentDescription = null,
                tint = subjectColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = note.title,
                style = MaterialTheme.typography.bodySmall,
                color = LernspaceTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ExplorerNoteCard(
    note: NoteUiModel,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(LernspaceSurfaceCard)
            .border(1.dp, LernspaceBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_fn_note),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = LernspaceDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = note.date,
                    style = MaterialTheme.typography.labelSmall,
                    color = LernspaceTextSecondary,
                    maxLines = 1
                )
            }
        }
        if (note.snippet.isNotBlank()) {
            Text(
                text = note.snippet,
                style = MaterialTheme.typography.bodySmall,
                color = LernspaceTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TopicExplorerPane(
    topic: TopicUi,
    subject: SubjectUi,
    allFolders: List<LearningFolderUi>,
    topicNotes: List<NoteUiModel>,
    allNotes: List<NoteUiModel>,
    onNavigateToFolder: (String) -> Unit,
    onBackToSubject: () -> Unit,
    onOpenNote: (NoteUiModel) -> Unit,
    onStatusChange: (TopicStatus) -> Unit,
    onEditTopic: () -> Unit
) {
    var showNewNoteDialog by remember { mutableStateOf(false) }
    var showLinkNoteDialog by remember { mutableStateOf(false) }
    val folderPath = remember(subject.folderId, allFolders.toList()) {
        buildFolderBreadcrumbs(subject.folderId, allFolders)
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Breadcrumbs: Folder / Subject / Topic
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            folderPath.forEach { f ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onNavigateToFolder(f.id) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Filled.Folder, null, tint = f.color, modifier = Modifier.size(14.dp))
                    Text(f.name, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LernspaceTextSecondary)
                }
                Text("/", fontSize = 12.sp, color = LernspaceTextSecondary)
            }
            Text(
                text = subject.name,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = LernspaceTextSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onBackToSubject)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text("/", fontSize = 12.sp, color = LernspaceTextSecondary)
            Text(
                text = topic.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Topic Header Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LernspaceSurfaceLow)
                .border(1.dp, LernspaceBorder, RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    if (topic.description.isNotBlank()) {
                        Text(
                            text = topic.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = LernspaceTextSecondary
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onEditTopic,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Edit, null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit", fontSize = 12.sp, color = LernspaceDark)
                    }
                    OutlinedButton(
                        onClick = { showLinkNoteDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Link, null, modifier = Modifier.size(14.dp), tint = LernspaceDark)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Link Note", fontSize = 12.sp, color = LernspaceDark)
                    }
                    Button(
                        onClick = { showNewNoteDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = subject.color, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Note", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TopicStatus.values()) { st ->
                    FilterChip(
                        selected = topic.status == st,
                        onClick = { onStatusChange(st) },
                        label = { Text(st.label, fontSize = 11.5.sp) },
                        leadingIcon = { st.icon() },
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }
        }

        // Notes inside this Topic
        if (topicNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LernspaceSurfaceCard)
                    .border(1.dp, LernspaceBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Belum ada catatan di topik ini",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LernspaceTextSecondary
                    )
                    Button(
                        onClick = { showNewNoteDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = subject.color)
                    ) {
                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buat Catatan Pertama")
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
                items(topicNotes.chunked(2), key = { row -> row.joinToString("_") { it.id } }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        for (note in pair) {
                            ExplorerNoteCard(
                                note = note,
                                accentColor = subject.color,
                                onClick = { onOpenNote(note) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (showNewNoteDialog) {
        val topicNoteScope = rememberCoroutineScope()
        val topicNoteCtx = androidx.compose.ui.platform.LocalContext.current
        com.lernspace.app.ui.workspace.CreateNoteDialog(
            initialCanvasType = com.lernspace.app.ui.workspace.model.NoteCanvasType.PAGED_NOTE,
            subjects = AcademicWorkspaceState.subjects,
            topics = AcademicWorkspaceState.topics,
            initialSubject = subject,
            initialTopic = topic,
            allowCanvasTypeSwitch = true,
            onDismiss = { showNewNoteDialog = false },
            onConfirm = { title, subjectSel, topicSel, canvasType, paperStyle, paperColor, paperSize, paperOrientation, paperLineSpacing, isDarkPaper, pdfUri, pdfPages, coverStyle, coverColorArgb, customCoverUri ->
                showNewNoteDialog = false
                topicNoteScope.launch {
                    com.lernspace.app.ui.workspace.createAndOpenConfiguredNote(
                        context = topicNoteCtx,
                        title = title,
                        subject = subjectSel ?: subject,
                        topic = topicSel ?: topic,
                        canvasType = canvasType,
                        paperStyle = paperStyle,
                        paperColor = paperColor,
                        paperSize = paperSize,
                        paperOrientation = paperOrientation,
                        paperLineSpacing = paperLineSpacing,
                        isDarkPaper = isDarkPaper,
                        pdfUri = pdfUri,
                        pdfPages = pdfPages,
                        coverStyle = coverStyle,
                        coverColorArgb = coverColorArgb,
                        customCoverUri = customCoverUri
                    )
                }
            }
        )
    }

    if (showLinkNoteDialog) {
        com.lernspace.app.ui.workspace.components.LinkExistingNoteToTopicDialog(
            subject = subject,
            topic = topic,
            allNotes = allNotes,
            onDismiss = { showLinkNoteDialog = false },
            onSelectNote = { pickedNote ->
                showLinkNoteDialog = false
                AcademicWorkspaceState.updateNoteLinkAndTitle(
                    noteId = pickedNote.id,
                    newTitle = pickedNote.title,
                    subject = subject,
                    topic = topic
                )
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Subject Card Item (Left Sidebar)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun SubjectCardItem(
    subject: SubjectUi,
    depth: Int = 0,
    topicCount: Int,
    masteryPercent: Int,
    hasChildren: Boolean = false,
    isExpanded: Boolean = false,
    isSelected: Boolean,
    isDropHovered: Boolean = false,
    isDragging: Boolean = false,
    dragModifier: Modifier = Modifier,
    onToggleExpand: () -> Unit = {},
    onClick: () -> Unit,
    onMoveToFolder: () -> Unit,
    onAddFolder: () -> Unit = {},
    onChangeColor: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth * 14).dp)
            .alpha(if (isDragging) 0.45f else 1f)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    isDropHovered -> AccentBlue.copy(alpha = 0.14f)
                    isSelected -> LernspaceSurfaceLow
                    else -> Color.Transparent
                }
            )
            .then(
                if (isDropHovered) Modifier.border(1.5.dp, AccentBlue, RoundedCornerShape(8.dp))
                else Modifier
            )
            .then(dragModifier)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(62.dp)
                .background(if (isSelected) subject.color else Color.Transparent)
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Colored Indicator Pill (click to change color)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(subject.color.copy(alpha = 0.15f))
                        .clickable(onClick = onChangeColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = "Ganti Warna",
                        tint = subject.color,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subject.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = LernspaceDark,
                        maxLines = 1
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = subject.code,
                            style = MaterialTheme.typography.labelSmall,
                            color = LernspaceTextSecondary
                        )
                        Text(text = "•", color = LernspaceTextSecondary, fontSize = 10.sp)
                        Text(
                            text = "$topicCount topics",
                            style = MaterialTheme.typography.labelSmall,
                            color = LernspaceTextSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    // Linear Mastery Bar
                    LinearProgressIndicator(
                        progress = { masteryPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = subject.color,
                        trackColor = Color(0xFFE2E8F0),
                    )
                }
            }

            // Right Expand/Collapse + Options
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (hasChildren) {
                    IconButton(
                        onClick = onToggleExpand,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = if (isExpanded) "Collapse Subject" else "Expand Subject",
                            tint = LernspaceTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fn_more),
                        contentDescription = "Options",
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("New Folder") },
                        leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null, tint = AccentBlue, modifier = Modifier.size(16.dp)) },
                        onClick = {
                            showMenu = false
                            onAddFolder()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Move to Folder") },
                        leadingIcon = { Icon(Icons.Filled.DriveFileMove, null, tint = AccentBlue, modifier = Modifier.size(16.dp)) },
                        onClick = {
                            showMenu = false
                            onMoveToFolder()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Ganti Warna") },
                        leadingIcon = { Icon(Icons.Filled.Palette, null, tint = LernspaceDark, modifier = Modifier.size(16.dp)) },
                        onClick = {
                            showMenu = false
                            onChangeColor()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Subject", color = Color(0xFFEF4444)) },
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
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Subject Summary & Mastery Progress Banner
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun SubjectSummaryBanner(
    subject: SubjectUi,
    totalTopics: Int,
    comfortableCount: Int,
    needsReviewCount: Int,
    masteryPercent: Int,
    onAddTopic: () -> Unit,
    onAddFolder: () -> Unit = {},
    onOpenWorkspace: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(end = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(subject.color)
                    )
                    Text(
                        text = subject.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subject.code.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = subject.color.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = subject.code,
                                style = MaterialTheme.typography.labelSmall,
                                color = subject.color,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenWorkspace,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_fn_note), null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Desk Notes", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = onAddFolder,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Filled.CreateNewFolder, null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Folder", fontSize = 12.sp)
                    }

                    Button(
                        onClick = onAddTopic,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = subject.color),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Topic", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (subject.description.isNotBlank()) {
                Text(
                    text = subject.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = LernspaceTextSecondary
                )
            }

            // Stats row & progress
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$totalTopics Total Topics",
                        style = MaterialTheme.typography.labelMedium,
                        color = LernspaceDark,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "$comfortableCount Mastered / Comfortable",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF059669),
                        fontWeight = FontWeight.SemiBold
                    )
                    if (needsReviewCount > 0) {
                        Text(
                            text = "$needsReviewCount Need Review",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFD97706),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Text(
                    text = "$masteryPercent% Mastery",
                    style = MaterialTheme.typography.titleSmall,
                    color = subject.color,
                    fontWeight = FontWeight.Bold
                )
            }

            LinearProgressIndicator(
                progress = { masteryPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = subject.color,
                trackColor = Color(0xFFCBD5E1)
            )
        }
        HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Interactive Topic Card with Attached Note & Status Switcher
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun TopicCardInteractive(
    index: Int,
    topic: TopicUi,
    subjectColor: Color,
    attachedNotes: List<NoteUiModel>,
    onOpenNote: (NoteUiModel) -> Unit,
    onCreateNote: () -> Unit,
    onLinkExistingNote: () -> Unit,
    onStatusChange: (TopicStatus) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var showStatusMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 4.dp, vertical = 12.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Title, Index, Status & Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Topic Index & Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Topic Number Badge
                    Surface(
                        shape = CircleShape,
                        color = subjectColor.copy(alpha = 0.12f),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$index",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = subjectColor
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = topic.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = LernspaceDark
                        )
                        if (topic.description.isNotBlank()) {
                            Text(
                                text = topic.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = LernspaceTextSecondary,
                                maxLines = 2
                            )
                        }
                        if (topic.targetDate != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.CalendarToday, null, tint = LernspaceTextSecondary, modifier = Modifier.size(11.dp))
                                Text(
                                    text = "Target: ${topic.targetDate}",
                                    fontSize = 11.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                        }
                    }
                }

                // Right: Interactive Status Pill & Actions
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Clickable Status Pill (Opens dropdown to update understanding)
                    Box {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = topic.status.chipBg,
                            border = androidx.compose.foundation.BorderStroke(1.dp, topic.status.chipFg.copy(alpha = 0.3f)),
                            modifier = Modifier.clickable { showStatusMenu = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                topic.status.icon()
                                Text(
                                    text = topic.status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = topic.status.chipFg
                                )
                                Icon(
                                    imageVector = Icons.Filled.ArrowDropDown,
                                    contentDescription = "Change Status",
                                    tint = topic.status.chipFg,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showStatusMenu,
                            onDismissRequest = { showStatusMenu = false }
                        ) {
                            TopicStatus.values().forEach { st ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            st.icon()
                                            Text(st.label, fontWeight = if (st == topic.status) FontWeight.Bold else FontWeight.Normal)
                                        }
                                    },
                                    onClick = {
                                        onStatusChange(st)
                                        showStatusMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Edit Topic Button
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fn_pencil),
                            contentDescription = "Edit Topic",
                            tint = LernspaceTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Delete Topic Button
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Delete Topic",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Row 2: Attached Lecture Note / PDF Integration Bar
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = LernspaceSurfaceLow,
                border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder.copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (attachedNotes.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        attachedNotes.forEach { attachedNote ->
                            val isPdf = attachedNote.canvasType == com.lernspace.app.ui.workspace.model.NoteCanvasType.PDF_DOCUMENT
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (isPdf) Icons.Filled.PictureAsPdf else Icons.Filled.Description,
                                        contentDescription = null,
                                        tint = if (isPdf) Color(0xFFDC2626) else subjectColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = attachedNote.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LernspaceDark,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = attachedNote.displaySnippet,
                                            fontSize = 11.sp,
                                            color = LernspaceTextSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Button(
                                    onClick = { onOpenNote(attachedNote) },
                                    shape = RoundedCornerShape(6.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = subjectColor),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(painterResource(R.drawable.ic_fn_pencil), null, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Open", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onLinkExistingNote,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Filled.Link, null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Tautkan Note/PDF", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            TextButton(
                                onClick = onCreateNote,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Filled.Add, null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Buat Catatan", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else {
                    // No note created yet for this topic
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NoteAdd,
                                contentDescription = null,
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Belum ada catatan/PDF tertaut",
                                fontSize = 12.sp,
                                color = LernspaceTextSecondary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = onLinkExistingNote,
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.Filled.Link, null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Tautkan", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = onCreateNote,
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.Filled.Add, null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Buat Note", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = LernspaceBorder)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENT: Subject Color Picker Section (24 Curated Presets + Hex & RGB Sliders)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun SubjectColorPickerSection(
    selectedColor: Color,
    onColorSelected: (Color) -> Unit
) {
    var pickerTab by remember { mutableIntStateOf(0) } // 0 = Preset, 1 = Kustom

    // Custom RGB & Hex state
    var redValue by remember(selectedColor) { mutableFloatStateOf(selectedColor.red * 255f) }
    var greenValue by remember(selectedColor) { mutableFloatStateOf(selectedColor.green * 255f) }
    var blueValue by remember(selectedColor) { mutableFloatStateOf(selectedColor.blue * 255f) }
    var hexInput by remember(selectedColor) {
        val r = (selectedColor.red * 255).toInt().coerceIn(0, 255)
        val g = (selectedColor.green * 255).toInt().coerceIn(0, 255)
        val b = (selectedColor.blue * 255).toInt().coerceIn(0, 255)
        mutableStateOf(String.format(java.util.Locale.US, "#%02X%02X%02X", r, g, b))
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pilihan Warna Mata Pelajaran",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = LernspaceDark
            )

            // Tab switch: Preset vs Kustom
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = LernspaceSurfaceLow,
                border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder)
            ) {
                Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (pickerTab == 0) Color.White else Color.Transparent,
                        shadowElevation = if (pickerTab == 0) 1.dp else 0.dp,
                        modifier = Modifier.clickable { pickerTab = 0 }
                    ) {
                        Text(
                            text = "Preset (${SubjectColorPalette.size})",
                            fontSize = 11.sp,
                            fontWeight = if (pickerTab == 0) FontWeight.Bold else FontWeight.Medium,
                            color = LernspaceDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (pickerTab == 1) Color.White else Color.Transparent,
                        shadowElevation = if (pickerTab == 1) 1.dp else 0.dp,
                        modifier = Modifier.clickable { pickerTab = 1 }
                    ) {
                        Text(
                            text = "Kustom (Hex/RGB)",
                            fontSize = 11.sp,
                            fontWeight = if (pickerTab == 1) FontWeight.Bold else FontWeight.Medium,
                            color = LernspaceDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (pickerTab == 0) {
            // Preset palette grid: 24 colors arranged in 3 rows of 8
            val chunked = SubjectColorPalette.chunked(8)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                chunked.forEach { rowColors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowColors.forEach { col ->
                            val isSelected = selectedColor == col
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .clickable {
                                        onColorSelected(col)
                                        redValue = col.red * 255f
                                        greenValue = col.green * 255f
                                        blueValue = col.blue * 255f
                                    }
                                    .then(
                                        if (isSelected)
                                            Modifier.border(2.5.dp, LernspaceDark, CircleShape)
                                        else
                                            Modifier.border(0.5.dp, Color.Black.copy(alpha = 0.15f), CircleShape)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Custom Color: Hex input and RGB sliders
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = LernspaceSurfaceLow,
                border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Preview & Hex Input Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Live Color Box
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(selectedColor)
                                .border(1.dp, LernspaceBorder, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Colorize, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                        }

                        // Hex text field
                        OutlinedTextField(
                            value = hexInput,
                            onValueChange = { input ->
                                hexInput = input
                                val clean = input.removePrefix("#").trim()
                                if (clean.length == 6) {
                                    try {
                                        val colorInt = android.graphics.Color.parseColor("#$clean")
                                        val parsedColor = Color(colorInt)
                                        onColorSelected(parsedColor)
                                        redValue = parsedColor.red * 255f
                                        greenValue = parsedColor.green * 255f
                                        blueValue = parsedColor.blue * 255f
                                    } catch (_: Exception) {}
                                }
                            },
                            label = { Text("Kode HEX (#RRGGBB)", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = LernspaceSurfaceCard,
                                unfocusedContainerColor = LernspaceSurfaceCard
                            )
                        )
                    }

                    // Sliders
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Red Slider
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("R: ${redValue.toInt()}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626), modifier = Modifier.width(42.dp))
                            Slider(
                                value = redValue,
                                onValueChange = {
                                    redValue = it
                                    val newCol = Color(redValue / 255f, greenValue / 255f, blueValue / 255f)
                                    onColorSelected(newCol)
                                    hexInput = String.format(java.util.Locale.US, "#%02X%02X%02X", redValue.toInt(), greenValue.toInt(), blueValue.toInt())
                                },
                                valueRange = 0f..255f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        // Green Slider
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("G: ${greenValue.toInt()}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16A34A), modifier = Modifier.width(42.dp))
                            Slider(
                                value = greenValue,
                                onValueChange = {
                                    greenValue = it
                                    val newCol = Color(redValue / 255f, greenValue / 255f, blueValue / 255f)
                                    onColorSelected(newCol)
                                    hexInput = String.format(java.util.Locale.US, "#%02X%02X%02X", redValue.toInt(), greenValue.toInt(), blueValue.toInt())
                                },
                                valueRange = 0f..255f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        // Blue Slider
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("B: ${blueValue.toInt()}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB), modifier = Modifier.width(42.dp))
                            Slider(
                                value = blueValue,
                                onValueChange = {
                                    blueValue = it
                                    val newCol = Color(redValue / 255f, greenValue / 255f, blueValue / 255f)
                                    onColorSelected(newCol)
                                    hexInput = String.format(java.util.Locale.US, "#%02X%02X%02X", redValue.toInt(), greenValue.toInt(), blueValue.toInt())
                                },
                                valueRange = 0f..255f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Add Subject Dialog
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun AddSubjectDialog(
    folders: List<LearningFolderUi>,
    initialFolderId: String?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, code: String, desc: String, color: Color, folderId: String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(SubjectColorPalette.first()) }
    var selectedFolderId by remember { mutableStateOf(initialFolderId) }
    var showFolderDropdown by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            shadowElevation = 6.dp,
            modifier = Modifier.width(460.dp)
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
                    Text("Add New Subject", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Subject Name (e.g. Molecular Genetics)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Course Code (e.g. BIOL-301)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description / Scope (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2,
                    shape = RoundedCornerShape(8.dp)
                )

                if (folders.isNotEmpty()) {
                    Box {
                        val folderName = folders.find { it.id == selectedFolderId }?.name ?: "Root (No Folder)"
                        OutlinedButton(
                            onClick = { showFolderDropdown = true },
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Folder, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Folder: $folderName", color = LernspaceDark, modifier = Modifier.weight(1f))
                            Icon(Icons.Filled.ArrowDropDown, null, tint = LernspaceTextSecondary)
                        }
                        DropdownMenu(
                            expanded = showFolderDropdown,
                            onDismissRequest = { showFolderDropdown = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Root (No Folder)") },
                                onClick = { selectedFolderId = null; showFolderDropdown = false }
                            )
                            folders.forEach { f ->
                                DropdownMenuItem(
                                    text = { Text(f.name) },
                                    leadingIcon = { Icon(Icons.Filled.Folder, null, tint = f.color, modifier = Modifier.size(16.dp)) },
                                    onClick = { selectedFolderId = f.id; showFolderDropdown = false }
                                )
                            }
                        }
                    }
                }

                // Color picker section
                SubjectColorPickerSection(
                    selectedColor = selectedColor,
                    onColorSelected = { selectedColor = it }
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onConfirm(name.trim(), code.trim(), desc.trim(), selectedColor, selectedFolderId)
                            }
                        },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                    ) {
                        Text("Create Subject")
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateOrEditFolderDialog(
    initialFolder: LearningFolderUi?,
    initialParentId: String?,
    subjectId: String? = null,
    allFolders: List<LearningFolderUi>,
    onDismiss: () -> Unit,
    onConfirm: (name: String, color: Color, parentId: String?) -> Unit
) {
    var name by remember { mutableStateOf(initialFolder?.name ?: "") }
    var selectedColor by remember { mutableStateOf(initialFolder?.color ?: SubjectColorPalette.first()) }
    var selectedParentId by remember { mutableStateOf(initialFolder?.parentFolderId ?: initialParentId) }
    var showParentDropdown by remember { mutableStateOf(false) }

    val disallowedIds = remember(initialFolder?.id, allFolders) {
        if (initialFolder == null) emptySet()
        else collectDescendantFolderIds(initialFolder.id, allFolders)
    }
    val candidateParents = allFolders.filter { it.subjectId == subjectId && it.id !in disallowedIds }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            shadowElevation = 6.dp,
            modifier = Modifier.width(440.dp)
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
                    Text(
                        text = if (initialFolder == null) "New Folder / Divider" else "Edit Folder",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder Name (e.g. Semester 4)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                if (candidateParents.isNotEmpty()) {
                    Box {
                        val parentName = candidateParents.find { it.id == selectedParentId }?.name ?: "Root (Top Level)"
                        OutlinedButton(
                            onClick = { showParentDropdown = true },
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, LernspaceBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Folder, null, tint = AccentBlue, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Parent: $parentName", color = LernspaceDark, modifier = Modifier.weight(1f))
                            Icon(Icons.Filled.ArrowDropDown, null, tint = LernspaceTextSecondary)
                        }
                        DropdownMenu(
                            expanded = showParentDropdown,
                            onDismissRequest = { showParentDropdown = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Root (Top Level)") },
                                onClick = { selectedParentId = null; showParentDropdown = false }
                            )
                            candidateParents.forEach { f ->
                                DropdownMenuItem(
                                    text = { Text(f.name) },
                                    leadingIcon = { Icon(Icons.Filled.Folder, null, tint = f.color, modifier = Modifier.size(16.dp)) },
                                    onClick = { selectedParentId = f.id; showParentDropdown = false }
                                )
                            }
                        }
                    }
                }

                SubjectColorPickerSection(
                    selectedColor = selectedColor,
                    onColorSelected = { selectedColor = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { if (name.isNotBlank()) onConfirm(name.trim(), selectedColor, selectedParentId) },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                    ) {
                        Text(if (initialFolder == null) "Create Folder" else "Save")
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveSubjectToFolderDialog(
    subject: SubjectUi,
    allFolders: List<LearningFolderUi>,
    onDismiss: () -> Unit,
    onConfirm: (folderId: String?) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            shadowElevation = 6.dp,
            modifier = Modifier.width(400.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Move \"${subject.name}\"",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LernspaceDark
                )
                HorizontalDivider(color = LernspaceBorder)
                LazyColumn(
                    modifier = Modifier.heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (subject.folderId == null) LernspaceSurfaceLow else Color.Transparent)
                                .clickable { onConfirm(null) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Home, null, tint = LernspaceTextSecondary, modifier = Modifier.size(18.dp))
                            Text("Root (No Folder)", color = LernspaceDark, fontWeight = FontWeight.Medium)
                        }
                    }
                    items(allFolders.filter { it.subjectId == null }, key = { it.id }) { folder ->
                        val breadcrumbs = buildFolderBreadcrumbs(folder.id, allFolders).joinToString(" / ") { it.name }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (subject.folderId == folder.id) LernspaceSurfaceLow else Color.Transparent)
                                .clickable { onConfirm(folder.id) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Folder, null, tint = folder.color, modifier = Modifier.size(18.dp))
                            Text(breadcrumbs, color = LernspaceDark, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Change Subject Color Dialog
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun ChangeSubjectColorDialog(
    subject: SubjectUi,
    onDismiss: () -> Unit,
    onConfirm: (Color) -> Unit
) {
    var selectedColor by remember { mutableStateOf(subject.color) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            shadowElevation = 6.dp,
            modifier = Modifier.width(460.dp)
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
                        Text("Ganti Warna Mata Pelajaran", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        Text(subject.name, fontSize = 12.sp, color = LernspaceTextSecondary)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                SubjectColorPickerSection(
                    selectedColor = selectedColor,
                    onColorSelected = { selectedColor = it }
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Batal") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(selectedColor) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                    ) {
                        Text("Simpan Warna")
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Add Topic Dialog
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun AddTopicDialog(
    subjectName: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String, desc: String, status: TopicStatus, targetDate: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(TopicStatus.NOT_STARTED) }
    var targetDate by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            shadowElevation = 6.dp,
            modifier = Modifier.width(440.dp)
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
                    Column {
                        Text("Add Topic", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = LernspaceDark)
                        Text("Under $subjectName", style = MaterialTheme.typography.labelSmall, color = LernspaceTextSecondary)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Topic / Chapter Title (e.g. Chapter 4: Photosynthesis)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Key Concepts / Sub-topics (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Target Study Date (e.g. Nov 28)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                // Initial status selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Initial Mastery Level", style = MaterialTheme.typography.labelMedium, color = LernspaceTextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TopicStatus.values()) { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label, fontSize = 12.sp) },
                                leadingIcon = if (status == st) { { st.icon() } } else null,
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onConfirm(title.trim(), desc.trim(), status, targetDate.trim())
                            }
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                    ) {
                        Text("Add Topic")
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// DIALOG: Edit Topic Dialog
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun EditTopicDialog(
    topic: TopicUi,
    onDismiss: () -> Unit,
    onConfirm: (title: String, desc: String, status: TopicStatus, targetDate: String) -> Unit
) {
    var title by remember { mutableStateOf(topic.title) }
    var desc by remember { mutableStateOf(topic.description) }
    var status by remember { mutableStateOf(topic.status) }
    var targetDate by remember { mutableStateOf(topic.targetDate ?: "") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = LernspaceSurfaceCard,
            shadowElevation = 6.dp,
            modifier = Modifier.width(440.dp)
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
                    Text("Edit Topic", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = LernspaceDark)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, null)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Topic Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Key Concepts / Description") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                    shape = RoundedCornerShape(8.dp)
                )

                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Target Study Date") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                // Status selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Mastery Level", style = MaterialTheme.typography.labelMedium, color = LernspaceTextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TopicStatus.values()) { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.label, fontSize = 12.sp) },
                                leadingIcon = if (status == st) { { st.icon() } } else null,
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onConfirm(title.trim(), desc.trim(), status, targetDate.trim())
                            }
                        },
                        enabled = title.isNotBlank(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LernspaceDark)
                    ) {
                        Text("Save Changes")
                    }
                }
            }
        }
    }
}
