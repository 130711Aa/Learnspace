package com.lernspace.app.ui.workspace.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.data.local.AcademicDatabaseManager
import com.lernspace.app.data.local.entity.NoteLinkEntity
import com.lernspace.app.data.local.entity.NoteLinkRelationType
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.ui.theme.*
import com.lernspace.app.ui.workspace.model.NoteUiModel
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class GraphNodeLayout(
    val note: NoteUiModel,
    val pos: Offset,
    val degree: Int,
    val hop: Int // 0 = active, 1 = direct neighbor, 2 = other
)

private data class SuggestedLinkCandidate(
    val note: NoteUiModel,
    val reason: String,
    val suggestedRelation: NoteLinkRelationType,
    val score: Int
)

private val EXAMPLE_RELATION_KEYWORDS = setOf(
    "contoh", "latihan", "soal", "ulhar", "uts", "uas", "kuis", "quiz",
    "praktik", "studi kasus", "kasus", "example", "exercise", "pembahasan", "drilling", "tugas"
)

private val PREREQ_RELATION_KEYWORDS = setOf(
    "dasar", "pengantar", "intro", "konsep", "definisi", "teori",
    "materi", "rangkuman", "ringkasan", "fundamental", "basic", "pendahuluan"
)

private val ADVANCED_RELATION_KEYWORDS = setOf(
    "lanjutan", "lanjut", "advanced", "aplikasi", "penerapan",
    "pendalaman", "eksplorasi", "kompleks"
)

private val CHAPTER_ORDER_REGEX = Regex(
    """\b(?:bab|bagian|part|pertemuan|modul|chapter|sesi|minggu|week|unit|materi)\s*(\d+)\b"""
)

private fun containsAnyKeyword(text: String, keywords: Set<String>): Boolean =
    keywords.any { kw -> text.contains(kw) }

private fun extractOrderNumber(text: String): Int? =
    CHAPTER_ORDER_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()

private fun inferSuggestedRelation(
    currentNote: NoteUiModel,
    candidate: NoteUiModel
): NoteLinkRelationType {
    val curTitle = currentNote.title.lowercase()
    val candTitle = candidate.title.lowercase()
    val candText = "$candTitle ${candidate.snippet.lowercase()}"

    val candTitleIsExample = containsAnyKeyword(candTitle, EXAMPLE_RELATION_KEYWORDS)
    val curTitleIsExample = containsAnyKeyword(curTitle, EXAMPLE_RELATION_KEYWORDS)

    if (candTitleIsExample && !curTitleIsExample) {
        return NoteLinkRelationType.EXAMPLE_OF
    }
    if (curTitleIsExample && !candTitleIsExample) {
        return NoteLinkRelationType.PREREQUISITE
    }

    val curNum = extractOrderNumber(curTitle)
    val candNum = extractOrderNumber(candTitle)
    if (curNum != null && candNum != null && curNum != candNum) {
        return if (candNum < curNum) NoteLinkRelationType.PREREQUISITE else NoteLinkRelationType.BUILDS_ON
    }

    if (containsAnyKeyword(candText, PREREQ_RELATION_KEYWORDS) && !curTitleIsExample) {
        return NoteLinkRelationType.PREREQUISITE
    }
    if (containsAnyKeyword(candText, ADVANCED_RELATION_KEYWORDS)) {
        return NoteLinkRelationType.BUILDS_ON
    }
    if (containsAnyKeyword(candText, EXAMPLE_RELATION_KEYWORDS)) {
        return NoteLinkRelationType.EXAMPLE_OF
    }
    return NoteLinkRelationType.RELATED
}

@Composable
private fun relationTintColor(relation: NoteLinkRelationType): Color {
    val isDark = LocalIsDarkTheme.current
    return when (relation) {
        NoteLinkRelationType.RELATED -> if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
        NoteLinkRelationType.PREREQUISITE -> if (isDark) Color(0xFFCBB08C) else Color(0xFF7C5D3B)
        NoteLinkRelationType.BUILDS_ON -> if (isDark) Color(0xFF8AB5AC) else Color(0xFF2F5E55)
        NoteLinkRelationType.EXAMPLE_OF -> if (isDark) Color(0xFF93AFC9) else Color(0xFF3E566E)
    }
}

private val STOP_WORDS = setOf(
    "dan", "yang", "untuk", "dari", "pada", "dengan", "atau", "ini", "itu", "ada",
    "the", "and", "for", "with", "from", "into", "note", "notes", "catatan", "bab"
)

private fun extractKeywords(text: String): Set<String> =
    text.lowercase()
        .split(Regex("[^a-z0-9]+"))
        .filter { it.length >= 3 && it !in STOP_WORDS }
        .toSet()

@Composable
fun SecondBrainSidePanel(
    currentNote: NoteUiModel,
    isExpanded: Boolean = false,
    onToggleExpand: () -> Unit = {},
    onClose: () -> Unit,
    onOpenNote: (NoteUiModel) -> Unit,
    onOpenNoteInSplit: (NoteUiModel) -> Unit,
    onSynthesizeClusterWithAi: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Links & Backlinks, 1 = Network Graph
    var selectedRelation by remember { mutableStateOf(NoteLinkRelationType.RELATED) }
    var searchQuery by remember { mutableStateOf("") }

    val allNotes = AcademicWorkspaceState.notes
    val allLinks = AcademicWorkspaceState.noteLinks
    val notesById = remember(allNotes.size, allNotes.toList()) { allNotes.associateBy { it.id } }

    val outgoingLinks = remember(allLinks.size, allLinks.toList(), currentNote.id) {
        allLinks.filter { it.sourceNoteId == currentNote.id }
    }
    val incomingLinks = remember(allLinks.size, allLinks.toList(), currentNote.id) {
        allLinks.filter { it.targetNoteId == currentNote.id }
    }
    val linkedNoteIds = remember(outgoingLinks, incomingLinks, currentNote.id) {
        buildSet {
            add(currentNote.id)
            outgoingLinks.forEach { add(it.targetNoteId) }
            incomingLinks.forEach { add(it.sourceNoteId) }
        }
    }

    val suggestedLinks = remember(allNotes.size, allNotes.toList(), allLinks.size, allLinks.toList(), linkedNoteIds, currentNote.id) {
        val currentKeywords = extractKeywords("${currentNote.title} ${currentNote.snippet}")
        val directNeighborSet = linkedNoteIds - currentNote.id

        // Map each candidate to shared 2-hop neighbors
        val sharedNeighborsByNote = HashMap<String, MutableList<String>>()
        if (directNeighborSet.isNotEmpty()) {
            allLinks.forEach { l ->
                if (l.sourceNoteId in directNeighborSet && l.targetNoteId !in linkedNoteIds) {
                    val sharedTitle = notesById[l.sourceNoteId]?.title ?: return@forEach
                    sharedNeighborsByNote.getOrPut(l.targetNoteId) { mutableListOf() }.add(sharedTitle)
                }
                if (l.targetNoteId in directNeighborSet && l.sourceNoteId !in linkedNoteIds) {
                    val sharedTitle = notesById[l.targetNoteId]?.title ?: return@forEach
                    sharedNeighborsByNote.getOrPut(l.sourceNoteId) { mutableListOf() }.add(sharedTitle)
                }
            }
        }

        allNotes.asSequence()
            .filter { it.id !in linkedNoteIds }
            .mapNotNull { cand ->
                var score = 0
                val reasons = mutableListOf<String>()

                val shared = sharedNeighborsByNote[cand.id]
                if (!shared.isNullOrEmpty()) {
                    score += 4 * shared.size
                    reasons.add("Lewat ${shared.first()}")
                }
                if (!currentNote.topicId.isNullOrBlank() && cand.topicId == currentNote.topicId) {
                    score += 5
                    reasons.add("Topik sama")
                } else if (
                    (!currentNote.subjectId.isNullOrBlank() && cand.subjectId == currentNote.subjectId) ||
                    (currentNote.subject.isNotBlank() && cand.subject.equals(currentNote.subject, ignoreCase = true))
                ) {
                    score += 3
                    reasons.add(cand.subject.ifBlank { "Mata kuliah sama" })
                }

                if (currentKeywords.isNotEmpty()) {
                    val candKeywords = extractKeywords("${cand.title} ${cand.snippet}")
                    val overlap = currentKeywords.intersect(candKeywords)
                    if (overlap.isNotEmpty()) {
                        score += overlap.size * 2
                        if (reasons.isEmpty()) {
                            reasons.add("Mirip: ${overlap.take(2).joinToString(", ")}")
                        }
                    }
                }

                if (score >= 2) {
                    SuggestedLinkCandidate(
                        note = cand,
                        reason = reasons.firstOrNull() ?: "Berkaitan",
                        suggestedRelation = inferSuggestedRelation(currentNote, cand),
                        score = score
                    )
                } else null
            }
            .sortedByDescending { it.score }
            .take(3)
            .toList()
    }

    val suggestionRelationOverrides = remember(currentNote.id) {
        mutableStateMapOf<String, NoteLinkRelationType>()
    }

    val candidateNotes = remember(allNotes.size, allNotes.toList(), linkedNoteIds, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allNotes.filter { n ->
            n.id !in linkedNoteIds && (
                q.isEmpty() ||
                    n.title.lowercase().contains(q) ||
                    n.subject.lowercase().contains(q)
                )
        }.take(24)
    }

    val isDark = LocalIsDarkTheme.current
    val invertedTextColor = if (isDark) Color.Black else Color.White

    Surface(
        color = LernspaceSurfaceCard,
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Slim Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Hub,
                        contentDescription = null,
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Second Brain",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LernspaceDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (outgoingLinks.isNotEmpty() || incomingLinks.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(0.5.dp, LernspaceBorder),
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clickable { onSynthesizeClusterWithAi() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = LernspaceDark,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Sintesis",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = LernspaceDark
                                )
                            }
                        }
                    }
                    IconButton(onClick = onToggleExpand, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                            contentDescription = if (isExpanded) "Perkecil Panel" else "Perbesar Panel",
                            tint = LernspaceTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup",
                            tint = LernspaceTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Minimal Underline Tab Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                listOf("Koneksi & Backlinks", "Peta Network").forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Column(
                        modifier = Modifier
                            .width(IntrinsicSize.Max)
                            .clickable { activeTab = idx }
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) LernspaceDark else LernspaceTextSecondary,
                            modifier = Modifier.padding(vertical = 7.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(if (selected) LernspaceDark else Color.Transparent)
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = LernspaceBorder)

            if (activeTab == 0) {
                // Tab 1: Flat Links & Backlinks + Quick Linker (Card-free)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    if (outgoingLinks.isNotEmpty()) {
                        item {
                            SectionHeaderLabel(text = "TERHUBUNG KE · ${outgoingLinks.size}")
                        }
                        itemsIndexed(outgoingLinks, key = { _, link -> link.id }) { index, link ->
                            val target = notesById[link.targetNoteId]
                            if (target != null) {
                                LinkedNoteRow(
                                    note = target,
                                    relation = NoteLinkRelationType.fromString(link.relationType),
                                    directionHint = "→",
                                    onOpen = { onOpenNote(target) },
                                    onSplit = {
                                        onClose()
                                        onOpenNoteInSplit(target)
                                    },
                                    onUnlink = { AcademicDatabaseManager.removeNoteLink(link.id) }
                                )
                                if (index < outgoingLinks.lastIndex) {
                                    HairlineRowDivider()
                                }
                            }
                        }
                    }

                    if (incomingLinks.isNotEmpty()) {
                        item {
                            SectionHeaderLabel(
                                text = "BACKLINKS · ${incomingLinks.size}",
                                topPadding = if (outgoingLinks.isNotEmpty()) 14.dp else 4.dp
                            )
                        }
                        itemsIndexed(incomingLinks, key = { _, link -> link.id }) { index, link ->
                            val source = notesById[link.sourceNoteId]
                            if (source != null) {
                                LinkedNoteRow(
                                    note = source,
                                    relation = NoteLinkRelationType.fromString(link.relationType),
                                    directionHint = "←",
                                    onOpen = { onOpenNote(source) },
                                    onSplit = {
                                        onClose()
                                        onOpenNoteInSplit(source)
                                    },
                                    onUnlink = { AcademicDatabaseManager.removeNoteLink(link.id) }
                                )
                                if (index < incomingLinks.lastIndex) {
                                    HairlineRowDivider()
                                }
                            }
                        }
                    }

                    if (suggestedLinks.isNotEmpty() && searchQuery.isBlank()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = 14.dp,
                                        end = 14.dp,
                                        top = if (outgoingLinks.isNotEmpty() || incomingLinks.isNotEmpty()) 14.dp else 4.dp,
                                        bottom = 4.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "SARAN TAUTAN",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.6.sp,
                                    color = LernspaceTextSecondary
                                )
                            }
                        }
                        itemsIndexed(suggestedLinks, key = { _, it -> "suggest_${it.note.id}" }) { index, suggestion ->
                            val cand = suggestion.note
                            val effectiveRelation = suggestionRelationOverrides[cand.id] ?: suggestion.suggestedRelation
                            val relTint = relationTintColor(effectiveRelation)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = cand.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LernspaceDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(relTint.copy(alpha = if (isDark) 0.16f else 0.09f))
                                                .clickable {
                                                    val entries = NoteLinkRelationType.entries
                                                    val nextIdx = (entries.indexOf(effectiveRelation) + 1) % entries.size
                                                    suggestionRelationOverrides[cand.id] = entries[nextIdx]
                                                }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = effectiveRelation.label,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = relTint
                                            )
                                        }
                                        Text(
                                            text = "· ${suggestion.reason}",
                                            fontSize = 10.5.sp,
                                            color = LernspaceTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(LernspaceSurfaceLow)
                                        .clickable {
                                            AcademicDatabaseManager.addNoteLink(
                                                sourceNoteId = currentNote.id,
                                                targetNoteId = cand.id,
                                                relationType = effectiveRelation
                                            )
                                            suggestionRelationOverrides.remove(cand.id)
                                        }
                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AddLink,
                                            contentDescription = null,
                                            tint = LernspaceDark,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Tautkan",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = LernspaceDark
                                        )
                                    }
                                }
                            }
                            if (index < suggestedLinks.lastIndex) {
                                HairlineRowDivider()
                            }
                        }
                    }

                    item {
                        SectionHeaderLabel(
                            text = "HUBUNGKAN NOTE LAIN",
                            topPadding = if (outgoingLinks.isNotEmpty() || incomingLinks.isNotEmpty() || (suggestedLinks.isNotEmpty() && searchQuery.isBlank())) 16.dp else 4.dp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NoteLinkRelationType.entries.forEach { rel ->
                                val isSel = selectedRelation == rel
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isSel) LernspaceDark else Color.Transparent,
                                    border = if (isSel) null else BorderStroke(0.5.dp, LernspaceBorder),
                                    modifier = Modifier.clickable { selectedRelation = rel }
                                ) {
                                    Text(
                                        text = rel.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSel) invertedTextColor else LernspaceTextSecondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(LernspaceSurfaceLow)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    cursorBrush = SolidColor(LernspaceDark),
                                    textStyle = TextStyle(fontSize = 12.5.sp, color = LernspaceDark),
                                    modifier = Modifier.weight(1f),
                                    decorationBox = { inner ->
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Cari judul atau mata kuliah...",
                                                fontSize = 12.5.sp,
                                                color = LernspaceTextSecondary
                                            )
                                        }
                                        inner()
                                    }
                                )
                                if (searchQuery.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Hapus pencarian",
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { searchQuery = "" }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }

                    if (candidateNotes.isEmpty()) {
                        item {
                            Text(
                                text = "Tidak ada note lain yang cocok.",
                                fontSize = 12.sp,
                                color = LernspaceTextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    } else {
                        itemsIndexed(candidateNotes, key = { _, it -> it.id }) { index, cand ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = cand.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LernspaceDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (cand.subject.isNotBlank()) {
                                        Text(
                                            text = cand.subject,
                                            fontSize = 11.sp,
                                            color = LernspaceTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(LernspaceSurfaceLow)
                                        .clickable {
                                            AcademicDatabaseManager.addNoteLink(
                                                sourceNoteId = currentNote.id,
                                                targetNoteId = cand.id,
                                                relationType = selectedRelation
                                            )
                                        }
                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AddLink,
                                            contentDescription = null,
                                            tint = LernspaceDark,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Hubungkan",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = LernspaceDark
                                        )
                                    }
                                }
                            }
                            if (index < candidateNotes.lastIndex) {
                                HairlineRowDivider()
                            }
                        }
                    }
                }
            } else {
                // Tab 2: Interactive Network Graph View
                SecondBrainGraphCanvas(
                    currentNote = currentNote,
                    allNotes = allNotes,
                    allLinks = allLinks,
                    onOpenNote = { n -> onOpenNote(n) },
                    onOpenNoteInSplit = { n ->
                        onClose()
                        onOpenNoteInSplit(n)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun SectionHeaderLabel(
    text: String,
    topPadding: androidx.compose.ui.unit.Dp = 4.dp
) {
    Text(
        text = text,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = LernspaceTextSecondary,
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = topPadding, bottom = 4.dp)
    )
}

@Composable
private fun HairlineRowDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = LernspaceBorder.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
private fun LinkedNoteRow(
    note: NoteUiModel,
    relation: NoteLinkRelationType,
    directionHint: String,
    onOpen: () -> Unit,
    onSplit: () -> Unit,
    onUnlink: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val relTint = relationTintColor(relation)
    val unlinkTint = if (isDark) Color(0xFFCF8A8A) else Color(0xFF9B4D4D)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = note.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = LernspaceDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(relTint.copy(alpha = if (isDark) 0.16f else 0.09f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$directionHint ${relation.label}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = relTint
                    )
                }
                if (note.subject.isNotBlank()) {
                    Text(
                        text = "· ${note.subject}",
                        fontSize = 10.5.sp,
                        color = LernspaceTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(onClick = onSplit, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Filled.VerticalSplit,
                    contentDescription = "Buka Split",
                    tint = LernspaceTextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
            IconButton(onClick = onOpen, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Buka Note",
                    tint = LernspaceDark,
                    modifier = Modifier.size(15.dp)
                )
            }
            IconButton(onClick = onUnlink, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Filled.LinkOff,
                    contentDescription = "Putus Koneksi",
                    tint = unlinkTint,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun SecondBrainGraphCanvas(
    currentNote: NoteUiModel,
    allNotes: List<NoteUiModel>,
    allLinks: List<NoteLinkEntity>,
    onOpenNote: (NoteUiModel) -> Unit,
    onOpenNoteInSplit: (NoteUiModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    var pan by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var selectedNodeId by remember { mutableStateOf<String?>(null) }

    val degreeMap = remember(allLinks.size, allLinks.toList()) {
        val map = HashMap<String, Int>()
        allLinks.forEach { l ->
            map[l.sourceNoteId] = (map[l.sourceNoteId] ?: 0) + 1
            map[l.targetNoteId] = (map[l.targetNoteId] ?: 0) + 1
        }
        map
    }

    val directNeighborIds = remember(allLinks.size, allLinks.toList(), currentNote.id) {
        buildSet {
            allLinks.forEach { l ->
                if (l.sourceNoteId == currentNote.id) add(l.targetNoteId)
                if (l.targetNoteId == currentNote.id) add(l.sourceNoteId)
            }
        }
    }

    val visibleNotes = remember(allNotes.size, allNotes.toList(), allLinks.size, allLinks.toList(), currentNote.id) {
        val connected = allNotes.filter { n -> n.id == currentNote.id || (degreeMap[n.id] ?: 0) > 0 }
        val orphans = allNotes.filter { n -> n.id != currentNote.id && (degreeMap[n.id] ?: 0) == 0 }.take(30)
        (connected + orphans).ifEmpty { listOf(currentNote) }
    }

    // Force-directed positions & velocities (Obsidian-style organic physics)
    val nodePos = remember { mutableStateMapOf<String, Offset>() }
    val nodeVel = remember { mutableStateMapOf<String, Offset>() }
    var draggedNodeId by remember { mutableStateOf<String?>(null) }
    var simTick by remember { mutableIntStateOf(0) }

    // Seed positions for any new nodes using golden-angle spiral
    LaunchedEffect(visibleNotes, currentNote.id) {
        val goldenAngle = 2.3999632
        visibleNotes.forEachIndexed { idx, n ->
            if (!nodePos.containsKey(n.id)) {
                if (n.id == currentNote.id) {
                    nodePos[n.id] = Offset.Zero
                } else {
                    val r = 95f + 38f * kotlin.math.sqrt((idx + 1).toDouble()).toFloat()
                    val a = idx * goldenAngle
                    nodePos[n.id] = Offset((r * cos(a)).toFloat(), (r * sin(a)).toFloat())
                }
                nodeVel[n.id] = Offset.Zero
            }
        }
    }

    // Run spring-repulsion simulation until settled (or while user drags a node)
    LaunchedEffect(visibleNotes, allLinks.size, allLinks.toList()) {
        val restLen = 120f
        val repulseStrength = 26000f
        val springK = 0.045f
        val centerGravity = 0.014f
        val damping = 0.78f
        var stepsRemaining = 140

        while (isActive) {
            if (stepsRemaining > 0 || draggedNodeId != null) {
                val ids = visibleNotes.map { it.id }
                val forces = HashMap<String, Offset>(ids.size)
                ids.forEach { forces[it] = Offset.Zero }

                // Pairwise repulsion
                for (i in 0 until ids.size) {
                    val idA = ids[i]
                    val pA = nodePos[idA] ?: Offset.Zero
                    for (j in i + 1 until ids.size) {
                        val idB = ids[j]
                        val pB = nodePos[idB] ?: Offset.Zero
                        val diff = pA - pB
                        val distSq = (diff.x * diff.x + diff.y * diff.y).coerceAtLeast(180f)
                        val dist = kotlin.math.sqrt(distSq)
                        val mag = repulseStrength / distSq
                        val f = Offset(diff.x / dist * mag, diff.y / dist * mag)
                        forces[idA] = (forces[idA] ?: Offset.Zero) + f
                        forces[idB] = (forces[idB] ?: Offset.Zero) - f
                    }
                }

                // Spring attraction along edges
                for (link in allLinks) {
                    val pA = nodePos[link.sourceNoteId] ?: continue
                    val pB = nodePos[link.targetNoteId] ?: continue
                    val diff = pB - pA
                    val dist = hypot(diff.x.toDouble(), diff.y.toDouble()).toFloat().coerceAtLeast(1f)
                    val disp = (dist - restLen) * springK
                    val f = Offset(diff.x / dist * disp, diff.y / dist * disp)
                    forces[link.sourceNoteId] = (forces[link.sourceNoteId] ?: Offset.Zero) + f
                    forces[link.targetNoteId] = (forces[link.targetNoteId] ?: Offset.Zero) - f
                }

                // Center gravity + integration
                var maxSpeed = 0f
                for (id in ids) {
                    if (id == draggedNodeId) {
                        nodeVel[id] = Offset.Zero
                        continue
                    }
                    val p = nodePos[id] ?: Offset.Zero
                    val grav = Offset(-p.x * centerGravity, -p.y * centerGravity)
                    val totalF = (forces[id] ?: Offset.Zero) + grav
                    val v = ((nodeVel[id] ?: Offset.Zero) + totalF) * damping
                    val speed = hypot(v.x.toDouble(), v.y.toDouble()).toFloat()
                    val clampedV = if (speed > 28f) Offset(v.x / speed * 28f, v.y / speed * 28f) else v
                    nodeVel[id] = clampedV
                    nodePos[id] = p + clampedV
                    if (speed > maxSpeed) maxSpeed = speed
                }

                if (draggedNodeId == null) {
                    stepsRemaining = if (maxSpeed < 0.15f) 0 else stepsRemaining - 1
                } else {
                    stepsRemaining = 60
                }
                simTick++
                delay(16L)
            } else {
                delay(80L)
            }
        }
    }

    val selectedNeighborIds = remember(selectedNodeId, allLinks.size, allLinks.toList()) {
        val sel = selectedNodeId ?: return@remember emptySet<String>()
        buildSet {
            add(sel)
            allLinks.forEach { l ->
                if (l.sourceNoteId == sel) add(l.targetNoteId)
                if (l.targetNoteId == sel) add(l.sourceNoteId)
            }
        }
    }

    val visibleById = remember(visibleNotes) { visibleNotes.associateBy { it.id } }
    val curZoom by rememberUpdatedState(zoom)
    val curPan by rememberUpdatedState(pan)
    val isDark = LocalIsDarkTheme.current
    val labelColor = LernspaceDark
    val bgColor = LernspaceSurface
    val activeNodeColor = LernspaceDark
    val selectedNodeColor = if (isDark) Color(0xFF8AB5AC) else Color(0xFF2F5E55)
    val focusedEdgeColor = LernspaceDark.copy(alpha = 0.8f)
    val mutedEdgeColor = Color(0xFF64748B).copy(alpha = 0.45f)
    val dimmedEdgeColor = Color(0xFF94A3B8).copy(alpha = 0.14f)

    Box(modifier = modifier.background(bgColor)) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .pointerInput(visibleNotes) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val center = Offset(size.width * 0.5f, size.height * 0.48f) + curPan
                        val hitNode = visibleNotes.firstOrNull { n ->
                            val pos = nodePos[n.id] ?: Offset.Zero
                            val screenPos = center + pos * curZoom
                            val deg = degreeMap[n.id] ?: 0
                            val r = (7f + minOf(9f, deg * 2.2f)) * curZoom + 22f
                            hypot((down.position.x - screenPos.x).toDouble(), (down.position.y - screenPos.y).toDouble()) <= r
                        }

                        if (hitNode != null) {
                            down.consume()
                            val startPos = down.position
                            var moved = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (ev.changes.count { it.pressed } >= 2) {
                                    draggedNodeId = null
                                    val zoomDelta = ev.calculateZoom()
                                    val panDelta = ev.calculatePan()
                                    zoom = (zoom * zoomDelta).coerceIn(0.35f, 2.8f)
                                    pan += panDelta
                                    ev.changes.forEach { it.consume() }
                                    continue
                                }
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    if (!moved) {
                                        if (selectedNodeId == hitNode.id && hitNode.id != currentNote.id) {
                                            onOpenNote(hitNode)
                                        } else {
                                            selectedNodeId = hitNode.id
                                        }
                                    }
                                    draggedNodeId = null
                                    break
                                }
                                val dist = hypot((ch.position.x - startPos.x).toDouble(), (ch.position.y - startPos.y).toDouble())
                                if (dist > 6.0) {
                                    moved = true
                                    draggedNodeId = hitNode.id
                                    selectedNodeId = hitNode.id
                                    val curCenter = Offset(size.width * 0.5f, size.height * 0.48f) + curPan
                                    nodePos[hitNode.id] = (ch.position - curCenter) / curZoom
                                }
                                ch.consume()
                            }
                        } else {
                            // Canvas pan / zoom / tap background
                            val startPos = down.position
                            var moved = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                val pressedCount = ev.changes.count { it.pressed }
                                if (pressedCount == 0) {
                                    if (!moved) {
                                        selectedNodeId = null
                                    }
                                    break
                                }
                                val zoomDelta = ev.calculateZoom()
                                val panDelta = ev.calculatePan()
                                if (zoomDelta != 1f || panDelta.getDistance() > 2f) {
                                    moved = true
                                    zoom = (zoom * zoomDelta).coerceIn(0.35f, 2.8f)
                                    pan += panDelta
                                }
                                ev.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
        ) {
            // Read simTick so Canvas redraws each physics step
            @Suppress("UNUSED_VARIABLE")
            val tick = simTick
            val center = Offset(size.width * 0.5f, size.height * 0.48f) + pan

            // 1. Draw crisp edges matching Learnspace light theme
            for (link in allLinks) {
                val rawA = nodePos[link.sourceNoteId] ?: continue
                val rawB = nodePos[link.targetNoteId] ?: continue
                val p1 = center + rawA * zoom
                val p2 = center + rawB * zoom
                val isFocused = selectedNodeId != null &&
                    (link.sourceNoteId == selectedNodeId || link.targetNoteId == selectedNodeId)
                val isDimmed = selectedNodeId != null && !isFocused

                val edgeColor = when {
                    isFocused -> focusedEdgeColor
                    isDimmed -> dimmedEdgeColor
                    else -> mutedEdgeColor
                }
                val strokeW = if (isFocused) 1.8.dp.toPx() else 1.1.dp.toPx()

                drawLine(color = edgeColor, start = p1, end = p2, strokeWidth = strokeW, cap = StrokeCap.Round)

                if (isFocused || zoom >= 0.95f) {
                    val ang = atan2((p2.y - p1.y).toDouble(), (p2.x - p1.x).toDouble())
                    val dstDeg = degreeMap[link.targetNoteId] ?: 0
                    val dstR = (5.5f + minOf(8.5f, dstDeg * 2.0f)).dp.toPx() * zoom.coerceAtLeast(0.7f)
                    val tip = Offset(
                        p2.x - (dstR + 3f) * cos(ang).toFloat(),
                        p2.y - (dstR + 3f) * sin(ang).toFloat()
                    )
                    val headLen = 6.dp.toPx()
                    val wing = 0.45
                    val arrowPath = Path().apply {
                        moveTo(tip.x, tip.y)
                        lineTo(tip.x - headLen * cos(ang - wing).toFloat(), tip.y - headLen * sin(ang - wing).toFloat())
                        moveTo(tip.x, tip.y)
                        lineTo(tip.x - headLen * cos(ang + wing).toFloat(), tip.y - headLen * sin(ang + wing).toFloat())
                    }
                    drawPath(arrowPath, color = edgeColor, style = DrawStroke(width = strokeW, cap = StrokeCap.Round))
                }
            }

            // 2. Draw clean dots + labels matching Learnspace theme
            for (n in visibleNotes) {
                val rawPos = nodePos[n.id] ?: Offset.Zero
                val p = center + rawPos * zoom
                val deg = degreeMap[n.id] ?: 0
                val isCurrent = n.id == currentNote.id
                val isSelected = n.id == selectedNodeId
                val isNeighbor = n.id in selectedNeighborIds
                val isDimmed = selectedNodeId != null && !isNeighbor

                val radius = (5.5f + minOf(8.5f, deg * 2.0f)).dp.toPx() * zoom.coerceIn(0.65f, 1.35f)

                if (isCurrent || isSelected) {
                    val glowColor = if (isCurrent) activeNodeColor else selectedNodeColor
                    drawCircle(
                        color = glowColor.copy(alpha = 0.16f),
                        radius = radius + 6.dp.toPx(),
                        center = p
                    )
                }

                val dotColor = when {
                    isCurrent -> activeNodeColor
                    isSelected -> selectedNodeColor
                    deg >= 2 -> labelColor
                    else -> Color(0xFF94A3B8)
                }.copy(alpha = if (isDimmed) 0.25f else 1f)

                drawCircle(color = dotColor, radius = radius, center = p)

                val showLabel = isCurrent || isSelected || isNeighbor || deg >= 2 || zoom >= 0.85f
                if (showLabel) {
                    val shortTitle = if (n.title.length > 20) n.title.take(18) + "…" else n.title
                    val labelAlpha = if (isDimmed) 0.25f else if (isSelected || isCurrent) 1f else 0.78f
                    val measured = textMeasurer.measure(
                        text = shortTitle,
                        style = TextStyle(
                            fontSize = 10.5.sp,
                            fontWeight = if (isCurrent || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = labelColor.copy(alpha = labelAlpha)
                        )
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(p.x - measured.size.width * 0.5f, p.y + radius + 4.dp.toPx())
                    )
                }
            }
        }
    }
}
