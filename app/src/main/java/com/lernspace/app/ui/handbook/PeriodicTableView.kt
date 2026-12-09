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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.core.handbook.ElementCategory
import com.lernspace.app.core.handbook.PeriodicElement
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
 * Interactive 118-element Periodic Table with family filter chips, search highlighting,
 * and an inline interactive Element Detail Card with Prev/Next atomic number stepping.
 */
@Composable
fun PeriodicTableView(
    isCompact: Boolean,
    externalSearchQuery: String = "",
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    var localSearchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ElementCategory?>(null) }
    var selectedElement by remember { mutableStateOf<PeriodicElement?>(null) }

    val effectiveQuery = (if (externalSearchQuery.isNotBlank()) externalSearchQuery else localSearchQuery).trim()

    val matchingIds = remember(effectiveQuery, selectedCategory) {
        val searchMatches = if (effectiveQuery.isNotEmpty()) {
            PeriodicTableData.search(effectiveQuery).map { it.atomicNumber }.toSet()
        } else {
            null
        }
        PeriodicTableData.elements
            .filter { el ->
                val catOk = selectedCategory == null || el.category == selectedCategory
                val queryOk = searchMatches == null || el.atomicNumber in searchMatches
                catOk && queryOk
            }
            .map { it.atomicNumber }
            .toSet()
    }

    // Auto-select single exact match when user searches by atomic number or exact symbol
    LaunchedEffect(effectiveQuery) {
        if (effectiveQuery.isNotEmpty()) {
            val exact = PeriodicTableData.elements.firstOrNull {
                it.atomicNumber.toString() == effectiveQuery ||
                    it.symbol.equals(effectiveQuery, ignoreCase = true) ||
                    it.name.equals(effectiveQuery, ignoreCase = true)
            }
            if (exact != null) {
                selectedElement = exact
            }
        }
    }

    val elementGridLookup = remember {
        PeriodicTableData.elements.associateBy { it.gridRow to it.gridCol }
    }

    val tileW: Dp = if (isCompact) 48.dp else 58.dp
    val tileH: Dp = if (isCompact) 54.dp else 64.dp
    val tileGap: Dp = if (isCompact) 3.dp else 4.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Optional local search bar when no external search is driving it
        if (externalSearchQuery.isBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = LernspaceSurfaceLow,
                border = BorderStroke(1.dp, LernspaceBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = LernspaceTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (localSearchQuery.isEmpty()) {
                            Text(
                                text = l10n(
                                    "Find element by name, symbol (Fe), or number (79)...",
                                    "Cari unsur berdasar nama, simbol (Fe), atau nomor (79)..."
                                ),
                                fontSize = 12.sp,
                                color = LernspaceTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = localSearchQuery,
                            onValueChange = { localSearchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 12.5.sp,
                                color = LernspaceTextPrimary,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(LernspaceTextPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (localSearchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear element search",
                            tint = LernspaceTextSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .clickable { localSearchQuery = "" }
                        )
                    }
                }
            }
        }

        // Category Legend / Filter Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            item {
                val isAllSelected = selectedCategory == null
                CategoryFilterChip(
                    label = l10n("All (118)", "Semua (118)"),
                    dotColor = null,
                    isSelected = isAllSelected,
                    onClick = { selectedCategory = null }
                )
            }
            items(ElementCategory.entries) { cat ->
                CategoryFilterChip(
                    label = cat.label,
                    dotColor = Color(cat.accentHex),
                    isSelected = selectedCategory == cat,
                    onClick = {
                        selectedCategory = if (selectedCategory == cat) null else cat
                    }
                )
            }
        }

        // Interactive Element Detail Card (opens when an element is tapped)
        AnimatedVisibility(
            visible = selectedElement != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            selectedElement?.let { el ->
                ElementDetailCard(
                    element = el,
                    isDark = isDark,
                    onPrevious = {
                        PeriodicTableData.byAtomicNumber[el.atomicNumber - 1]?.let {
                            selectedElement = it
                        }
                    },
                    onNext = {
                        PeriodicTableData.byAtomicNumber[el.atomicNumber + 1]?.let {
                            selectedElement = it
                        }
                    },
                    onClose = { selectedElement = null }
                )
            }
        }

        // Horizontally scrollable 18-Column Periodic Table Grid
        val horizontalScroll = rememberScrollState()
        val isFiltering = selectedCategory != null || effectiveQuery.isNotEmpty()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(horizontalScroll)
                .padding(bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(tileGap)
        ) {
            // Group Numbers Header (1..18)
            Row(
                horizontalArrangement = Arrangement.spacedBy(tileGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(22.dp))
                for (col in 1..18) {
                    Text(
                        text = col.toString(),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LernspaceTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(tileW)
                    )
                }
            }

            // Periods 1..7
            for (row in 1..7) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(tileGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.toString(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LernspaceTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(22.dp)
                    )
                    for (col in 1..18) {
                        val el = elementGridLookup[row to col]
                        when {
                            el != null -> {
                                val isMatch = !isFiltering || el.atomicNumber in matchingIds
                                PeriodicElementTile(
                                    element = el,
                                    isDark = isDark,
                                    isSelected = selectedElement?.atomicNumber == el.atomicNumber,
                                    isDimmed = !isMatch,
                                    isCompact = isCompact,
                                    width = tileW,
                                    height = tileH,
                                    onClick = {
                                        selectedElement = if (selectedElement?.atomicNumber == el.atomicNumber) null else el
                                    }
                                )
                            }
                            row == 6 && col == 3 -> SeriesPlaceholderTile(
                                label = "57–71",
                                subLabel = "La–Lu",
                                accentColor = Color(ElementCategory.LANTHANIDE.accentHex),
                                isDark = isDark,
                                width = tileW,
                                height = tileH,
                                onClick = {
                                    selectedCategory = if (selectedCategory == ElementCategory.LANTHANIDE) null else ElementCategory.LANTHANIDE
                                }
                            )
                            row == 7 && col == 3 -> SeriesPlaceholderTile(
                                label = "89–103",
                                subLabel = "Ac–Lr",
                                accentColor = Color(ElementCategory.ACTINIDE.accentHex),
                                isDark = isDark,
                                width = tileW,
                                height = tileH,
                                onClick = {
                                    selectedCategory = if (selectedCategory == ElementCategory.ACTINIDE) null else ElementCategory.ACTINIDE
                                }
                            )
                            else -> Spacer(modifier = Modifier.size(tileW, tileH))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Lanthanide (row 9) & Actinide (row 10) Rows
            listOf(9 to "La", 10 to "Ac").forEach { (row, rowLabel) ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(tileGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = rowLabel,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LernspaceTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(22.dp)
                    )
                    for (col in 1..18) {
                        val el = elementGridLookup[row to col]
                        if (el != null) {
                            val isMatch = !isFiltering || el.atomicNumber in matchingIds
                            PeriodicElementTile(
                                element = el,
                                isDark = isDark,
                                isSelected = selectedElement?.atomicNumber == el.atomicNumber,
                                isDimmed = !isMatch,
                                isCompact = isCompact,
                                width = tileW,
                                height = tileH,
                                onClick = {
                                    selectedElement = if (selectedElement?.atomicNumber == el.atomicNumber) null else el
                                }
                            )
                        } else {
                            Spacer(modifier = Modifier.size(tileW, tileH))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterChip(
    label: String,
    dotColor: Color?,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (isSelected) {
        dotColor?.copy(alpha = 0.18f) ?: LernspaceTextPrimary.copy(alpha = 0.12f)
    } else {
        LernspaceSurfaceLow
    }
    val border = if (isSelected) {
        dotColor ?: LernspaceTextPrimary
    } else {
        LernspaceBorder
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = LernspaceTextPrimary
            )
        }
    }
}

@Composable
private fun PeriodicElementTile(
    element: PeriodicElement,
    isDark: Boolean,
    isSelected: Boolean,
    isDimmed: Boolean,
    isCompact: Boolean,
    width: Dp,
    height: Dp,
    onClick: () -> Unit
) {
    val bgColor = Color(if (isDark) element.category.darkBgHex else element.category.lightBgHex)
    val accentColor = Color(element.category.accentHex)

    Surface(
        shape = RoundedCornerShape(7.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) accentColor else accentColor.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .size(width, height)
            .alpha(if (isDimmed) 0.22f else 1f)
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 3.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = element.atomicNumber.toString(),
                fontSize = if (isCompact) 8.5.sp else 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
                modifier = Modifier.align(Alignment.Start)
            )
            Text(
                text = element.symbol,
                fontSize = if (isCompact) 14.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = LernspaceTextPrimary
            )
            Text(
                text = element.name,
                fontSize = if (isCompact) 7.5.sp else 8.sp,
                color = LernspaceTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SeriesPlaceholderTile(
    label: String,
    subLabel: String,
    accentColor: Color,
    isDark: Boolean,
    width: Dp,
    height: Dp,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (isDark) accentColor.copy(alpha = 0.12f) else accentColor.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
        modifier = Modifier
            .size(width, height)
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(2.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = subLabel,
                fontSize = 8.sp,
                color = LernspaceTextSecondary
            )
        }
    }
}

@Composable
private fun ElementDetailCard(
    element: PeriodicElement,
    isDark: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val accentColor = Color(element.category.accentHex)
    val badgeBg = Color(if (isDark) element.category.darkBgHex else element.category.lightBgHex)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = LernspaceSurfaceCard,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Large Element Tile Badge
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeBg,
                    border = BorderStroke(1.5.dp, accentColor),
                    modifier = Modifier.size(66.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = element.atomicNumber.toString(),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Text(
                            text = element.symbol,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = LernspaceTextPrimary
                        )
                        Text(
                            text = element.atomicMass,
                            fontSize = 8.5.sp,
                            color = LernspaceTextSecondary,
                            maxLines = 1
                        )
                    }
                }

                // Title + Pills
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = element.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceTextPrimary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = element.category.label,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, LernspaceBorder)
                        ) {
                            Text(
                                text = element.standardState,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = LernspaceTextSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Prev / Next / Close controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = LernspaceSurfaceLow,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(enabled = element.atomicNumber > 1, onClick = onPrevious)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.ChevronLeft,
                                contentDescription = "Previous Element",
                                tint = if (element.atomicNumber > 1) LernspaceTextPrimary else LernspaceTextSecondary.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = LernspaceSurfaceLow,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(enabled = element.atomicNumber < 118, onClick = onNext)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = "Next Element",
                                tint = if (element.atomicNumber < 118) LernspaceTextPrimary else LernspaceTextSecondary.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = LernspaceSurfaceLow,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClose)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close Element Details",
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Key Properties Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(LernspaceSurface)
                    .border(1.dp, LernspaceBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ElementPropCell(l10n("Group", "Gol."), element.group?.toString() ?: "f-block")
                ElementPropCell(l10n("Period", "Periode"), element.period.toString())
                ElementPropCell(l10n("Block", "Blok"), "${element.block}-block")
                ElementPropCell("EN", element.electronegativity)
                ElementPropCell(l10n("Mass", "Massa"), element.atomicMass)
            }

            // Electron Configuration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = l10n("Electron Config:", "Konfigurasi Elektron:"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LernspaceTextSecondary
                )
                Text(
                    text = element.electronConfig,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = LernspaceTextPrimary
                )
            }

            // Summary
            Text(
                text = element.summary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = LernspaceTextSecondary
            )
        }
    }
}

@Composable
private fun ElementPropCell(
    label: String,
    value: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = LernspaceTextSecondary
        )
        Text(
            text = value,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = LernspaceTextPrimary
        )
    }
}
