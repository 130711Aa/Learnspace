package com.lernspace.app.ui.handbook

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.core.handbook.FormulaEntry
import com.lernspace.app.core.handbook.HandbookBlock
import com.lernspace.app.core.handbook.HandbookCategory
import com.lernspace.app.core.handbook.HandbookRepository
import com.lernspace.app.core.handbook.HandbookSection
import com.lernspace.app.core.handbook.PeriodicTableData
import com.lernspace.app.core.i18n.l10n
import com.lernspace.app.ui.theme.LocalIsDarkTheme
import com.lernspace.app.ui.theme.LernspaceBorder
import com.lernspace.app.ui.theme.LernspaceSurface
import com.lernspace.app.ui.theme.LernspaceSurfaceCard
import com.lernspace.app.ui.theme.LernspaceSurfaceLow
import com.lernspace.app.ui.theme.LernspaceTextPrimary
import com.lernspace.app.ui.theme.LernspaceTextSecondary

/**
 * Shared responsive Handbook browser used inside both FloatingHandbookWindow (in-note PiP)
 * and HandbookScreen (standalone Navigation Rail tab).
 */
@Composable
fun HandbookBrowserContent(
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(HandbookCategory.CHEMISTRY) }
    var searchQuery by remember { mutableStateOf("") }
    var isPeriodicTableExpanded by remember { mutableStateOf(true) }
    val collapsedSectionIds = remember { mutableStateMapOf<String, Boolean>() }

    val trimmedQuery = searchQuery.trim()
    val isSearching = trimmedQuery.isNotEmpty()

    val visibleSections = remember(selectedCategory, trimmedQuery) {
        if (isSearching) {
            HandbookRepository.searchAll(trimmedQuery)
        } else {
            HandbookRepository.sectionsFor(selectedCategory)
        }
    }

    val matchingElementsCount = remember(trimmedQuery) {
        if (isSearching) PeriodicTableData.search(trimmedQuery).size else 118
    }

    val showPeriodicTable = (!isSearching && selectedCategory == HandbookCategory.CHEMISTRY) ||
        (isSearching && matchingElementsCount > 0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LernspaceSurface)
            .padding(horizontal = if (isCompact) 12.dp else 20.dp, vertical = if (isCompact) 10.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Instant Search Bar
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (isCompact) 9.dp else 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search Handbook",
                    tint = LernspaceTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = l10n(
                                "Search formulas, ions, elements, enzymes, trig, symbols...",
                                "Cari rumus, ion, unsur, enzim, trigono, simbol..."
                            ),
                            fontSize = if (isCompact) 12.5.sp else 13.5.sp,
                            color = LernspaceTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = if (isCompact) 13.sp else 14.sp,
                            color = LernspaceTextPrimary,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(LernspaceTextPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear Search",
                        tint = LernspaceTextSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .clickable { searchQuery = "" }
                    )
                }
            }
        }

        // 2. Category Chip Strip
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(HandbookCategory.entries) { category ->
                val isSelected = !isSearching && selectedCategory == category
                val accent = Color(category.accentColorHex)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSelected) accent else LernspaceSurfaceCard,
                    border = BorderStroke(1.dp, if (isSelected) accent else LernspaceBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            searchQuery = ""
                            selectedCategory = category
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = if (isCompact) 11.dp else 14.dp,
                            vertical = if (isCompact) 6.dp else 8.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) Color.White else accent)
                        )
                        val categoryLabel = when (category) {
                            HandbookCategory.CHEMISTRY -> l10n("Chemistry", "Kimia")
                            HandbookCategory.MATHEMATICS -> l10n("Mathematics", "Matematika")
                            HandbookCategory.PHYSICS -> l10n("Physics", "Fisika")
                            HandbookCategory.BIOLOGY -> l10n("Biology", "Biologi")
                            HandbookCategory.SOCIAL_STUDIES -> l10n("Social Studies", "IPS")
                            HandbookCategory.SYMBOLS -> l10n("Symbols", "Simbol")
                        }
                        Text(
                            text = categoryLabel,
                            fontSize = if (isCompact) 12.sp else 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else LernspaceTextPrimary
                        )
                    }
                }
            }
        }

        // 3. Scrollable Content Area
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            if (showPeriodicTable) {
                item(key = "periodic_table_card") {
                    PeriodicTableSectionCard(
                        isCompact = isCompact,
                        isExpanded = isPeriodicTableExpanded || isSearching,
                        externalSearchQuery = trimmedQuery,
                        matchCount = matchingElementsCount,
                        onToggleExpand = { isPeriodicTableExpanded = !isPeriodicTableExpanded }
                    )
                }
            }

            items(visibleSections, key = { it.id }) { section ->
                val isExpanded = !(collapsedSectionIds[section.id] ?: false) || isSearching
                HandbookSectionCard(
                    section = section,
                    isCompact = isCompact,
                    isExpanded = isExpanded,
                    showCategoryBadge = isSearching,
                    onToggleExpand = {
                        collapsedSectionIds[section.id] = isExpanded
                    }
                )
            }

            if (visibleSections.isEmpty() && !showPeriodicTable) {
                item(key = "empty_state") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = LernspaceSurfaceCard,
                        border = BorderStroke(1.dp, LernspaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = l10n("No matching references found", "Referensi tidak ditemukan"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LernspaceTextPrimary
                            )
                            Text(
                                text = l10n(
                                    "Try searching another keyword such as \"sin\", \"Fe\", \"debit\", or \"enzyme\".",
                                    "Coba kata kunci lain seperti \"sin\", \"Fe\", \"debit\", atau \"enzyme\"."
                                ),
                                fontSize = 12.sp,
                                color = LernspaceTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodicTableSectionCard(
    isCompact: Boolean,
    isExpanded: Boolean,
    externalSearchQuery: String,
    matchCount: Int,
    onToggleExpand: () -> Unit
) {
    val accent = Color(HandbookCategory.CHEMISTRY.accentColorHex)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = LernspaceSurfaceCard,
        border = BorderStroke(1.dp, LernspaceBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(28.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accent)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = l10n("Interactive Periodic Table", "Tabel Periodik Interaktif"),
                            fontSize = if (isCompact) 14.sp else 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceTextPrimary
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = if (externalSearchQuery.isNotEmpty()) {
                                    "$matchCount " + l10n("match", "cocok")
                                } else {
                                    l10n("118 Elements", "118 Unsur")
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = l10n(
                            "Tap any element for atomic mass, configuration & summary",
                            "Ketuk unsur untuk massa atom, konfigurasi elektron & ringkasan"
                        ),
                        fontSize = 11.5.sp,
                        color = LernspaceTextSecondary
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse Periodic Table" else "Expand Periodic Table",
                    tint = LernspaceTextSecondary
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    HorizontalDivider(color = LernspaceBorder, thickness = 1.dp)
                    PeriodicTableView(
                        isCompact = isCompact,
                        externalSearchQuery = externalSearchQuery,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HandbookSectionCard(
    section: HandbookSection,
    isCompact: Boolean,
    isExpanded: Boolean,
    showCategoryBadge: Boolean,
    onToggleExpand: () -> Unit
) {
    val accent = Color(section.category.accentColorHex)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = LernspaceSurfaceCard,
        border = BorderStroke(1.dp, LernspaceBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accent)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = section.title,
                            fontSize = if (isCompact) 13.5.sp else 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceTextPrimary,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (showCategoryBadge) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accent.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = section.category.title,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (section.subtitle.isNotBlank()) {
                        Text(
                            text = section.subtitle,
                            fontSize = 11.5.sp,
                            color = LernspaceTextSecondary
                        )
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse Section" else "Expand Section",
                    tint = LernspaceTextSecondary
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = LernspaceBorder, thickness = 1.dp)
                    section.blocks.forEach { block ->
                        when (block) {
                            is HandbookBlock.FormulaList -> FormulaListView(
                                items = block.items,
                                accent = accent,
                                isCompact = isCompact
                            )
                            is HandbookBlock.DataTable -> ReferenceDataTable(
                                headers = block.headers,
                                rows = block.rows,
                                columnWeights = block.columnWeights,
                                isCompact = isCompact
                            )
                            is HandbookBlock.KeyValueList -> KeyValueListView(
                                items = block.items,
                                accent = accent,
                                isCompact = isCompact
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormulaListView(
    items: List<FormulaEntry>,
    accent: Color,
    isCompact: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { entry ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = LernspaceSurface,
                border = BorderStroke(1.dp, LernspaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = entry.label,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LernspaceTextSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = accent.copy(alpha = 0.10f)
                    ) {
                        Text(
                            text = entry.formula,
                            fontSize = if (isCompact) 13.sp else 14.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = LernspaceTextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (entry.note.isNotBlank()) {
                        Text(
                            text = entry.note,
                            fontSize = 11.sp,
                            color = LernspaceTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReferenceDataTable(
    headers: List<String>,
    rows: List<List<String>>,
    columnWeights: List<Float>?,
    isCompact: Boolean
) {
    val isDark = LocalIsDarkTheme.current
    val altRowBg = if (isDark) Color(0xFF18181B) else Color(0xFFF8FAFC)

    val weights = if (columnWeights != null && columnWeights.size == headers.size) {
        columnWeights
    } else {
        List(headers.size) { 1f }
    }

    val minTableWidth = (headers.size * if (isCompact) 105 else 135).dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, LernspaceBorder, RoundedCornerShape(10.dp))
            .horizontalScroll(rememberScrollState())
    ) {
        Column(modifier = Modifier.width(maxOf(minTableWidth, if (isCompact) 420.dp else 640.dp))) {
            // Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LernspaceSurfaceLow)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                headers.forEachIndexed { idx, header ->
                    Text(
                        text = header,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceTextPrimary,
                        modifier = Modifier
                            .weight(weights[idx])
                            .padding(end = 6.dp)
                    )
                }
            }
            HorizontalDivider(color = LernspaceBorder, thickness = 1.dp)

            // Data Rows
            rows.forEachIndexed { rIdx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (rIdx % 2 == 1) altRowBg else LernspaceSurfaceCard)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEachIndexed { cIdx, cell ->
                        Text(
                            text = cell,
                            fontSize = if (isCompact) 11.5.sp else 12.5.sp,
                            fontWeight = if (cIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (cIdx == 0) LernspaceTextPrimary else LernspaceTextSecondary,
                            modifier = Modifier
                                .weight(weights.getOrElse(cIdx) { 1f })
                                .padding(end = 6.dp)
                        )
                    }
                }
                if (rIdx < rows.lastIndex) {
                    HorizontalDivider(color = LernspaceBorder.copy(alpha = 0.55f), thickness = 0.6.dp)
                }
            }
        }
    }
}

@Composable
private fun KeyValueListView(
    items: List<Pair<String, String>>,
    accent: Color,
    isCompact: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        items.forEach { (key, value) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(LernspaceSurface)
                    .border(1.dp, LernspaceBorder, RoundedCornerShape(9.dp))
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = key,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = value,
                    fontSize = if (isCompact) 12.sp else 12.5.sp,
                    lineHeight = 17.sp,
                    color = LernspaceTextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
