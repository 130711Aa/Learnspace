package com.lernspace.app.ui.math3d.components

import kotlin.math.roundToInt

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.core.math3d.GeoElementModel
import com.lernspace.app.core.math3d.GeoElementType
import com.lernspace.app.ui.workspace.document.MathExpr
import com.lernspace.app.ui.workspace.document.MathExprView
import com.lernspace.app.ui.workspace.document.latexToMathExpr


enum class GeoNixTab(val label: String) {
    ALGEBRA("Algebra"),
    TOOLS("Tools"),
    TABLE("Table"),
    SPREADSHEET("Spreadsheet")
}

@Composable
fun GeoNixAlgebraView(
    elements: List<GeoElementModel>,
    is3DMode: Boolean,
    onElementToggleVisibility: (String) -> Unit,
    onElementDelete: (String) -> Unit,
    onElementDuplicate: (GeoElementModel) -> Unit,
    onElementColorChange: (String, String) -> Unit,
    onElementVariableChange: (String, Float) -> Unit,
    onElementPropertyChange: (String, (GeoElementModel) -> GeoElementModel) -> Unit,
    onAddElement: (GeoElementModel) -> Unit,
    onCameraPreset: (String) -> Unit,
    onSelect3DMode: () -> Unit,
    // Math RetEX Input State (Mirroring FloatingGraphWindow)
    mathRoot: MathExpr.Sequence,
    mathActiveSeqId: String,
    mathCursorOffset: Int,
    mathCursorAlpha: Float,
    onSelectCursor: (String, Int) -> Unit,
    showMathKeypad: Boolean,
    onToggleMathKeypad: () -> Unit,
    editingElement: GeoElementModel?,
    onStartEdit: (GeoElementModel) -> Unit,
    onCancelEdit: () -> Unit,
    onSaveEquation: () -> Unit,
    onSelectPreset: (String) -> Unit,
    onConvertToSolidOfRevolution: (GeoElementModel) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(GeoNixTab.ALGEBRA) }

    // In 2D mode, filter so only 2D ordinary graph functions & sliders appear in sidebar
    val displayElements = elements.filter {
        is3DMode || it.type == GeoElementType.FUNCTION_2D || it.type == GeoElementType.VARIABLE_SLIDER
    }

    Surface(
        modifier = modifier.fillMaxHeight(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 3.dp
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // ==========================================
            // 1. Far Left Vertical Tab Rail
            // ==========================================
            Surface(
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GeoNixRailTabItem(
                        icon = Icons.Default.Calculate,
                        label = "Algebra",
                        isSelected = selectedTab == GeoNixTab.ALGEBRA,
                        onClick = { selectedTab = GeoNixTab.ALGEBRA }
                    )

                    GeoNixRailTabItem(
                        icon = Icons.Default.Category,
                        label = "Tools",
                        isSelected = selectedTab == GeoNixTab.TOOLS,
                        onClick = { selectedTab = GeoNixTab.TOOLS }
                    )

                    GeoNixRailTabItem(
                        icon = Icons.Default.TableChart,
                        label = "Table",
                        isSelected = selectedTab == GeoNixTab.TABLE,
                        onClick = { selectedTab = GeoNixTab.TABLE }
                    )

                    GeoNixRailTabItem(
                        icon = Icons.Default.GridOn,
                        label = "Spreadsheet",
                        isSelected = selectedTab == GeoNixTab.SPREADSHEET,
                        onClick = { selectedTab = GeoNixTab.SPREADSHEET }
                    )

                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // ==========================================
            // 2. Active Tab Content
            // ==========================================
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                when (selectedTab) {
                    GeoNixTab.ALGEBRA -> {
                        var isAddingNew by remember { mutableStateOf(false) }
                        if (editingElement != null) {
                            isAddingNew = false
                        }

                        // ── Scrollable Equations List with Inline Editing & GeoNix "+ Input..." ──
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp)
                        ) {
                            items(displayElements, key = { it.id }) { elem ->
                                if (editingElement?.id == elem.id) {
                                    GeoNixInlineInputRow(
                                        title = "Edit: ${elem.name}",
                                        mathRoot = mathRoot,
                                        mathActiveSeqId = mathActiveSeqId,
                                        mathCursorOffset = mathCursorOffset,
                                        mathCursorAlpha = mathCursorAlpha,
                                        onSelectCursor = onSelectCursor,
                                        showMathKeypad = showMathKeypad,
                                        onToggleMathKeypad = onToggleMathKeypad,
                                        onSave = {
                                            onSaveEquation()
                                        },
                                        onCancel = {
                                            onCancelEdit()
                                        },
                                        indicatorColor = parseHexColorSafe(elem.color)
                                    )
                                } else {
                                    GeoNixEquationItemRow(
                                        element = elem,
                                        isEditing = false,
                                        mathRoot = mathRoot,
                                        mathActiveSeqId = mathActiveSeqId,
                                        mathCursorOffset = mathCursorOffset,
                                        mathCursorAlpha = mathCursorAlpha,
                                        onSelectCursor = onSelectCursor,
                                        onSaveEquation = onSaveEquation,
                                        onToggleVisibility = { onElementToggleVisibility(elem.id) },
                                        onStartEdit = {
                                            isAddingNew = false
                                            onStartEdit(elem)
                                        },
                                        onDelete = { onElementDelete(elem.id) },
                                        onDuplicate = { onElementDuplicate(elem) },
                                        onColorChange = { colorHex -> onElementColorChange(elem.id, colorHex) },
                                        onVariableChange = { newVal -> onElementVariableChange(elem.varName, newVal) },
                                        onPropertyChange = { updater -> onElementPropertyChange(elem.id, updater) },
                                        onConvertToSolidOfRevolution = onConvertToSolidOfRevolution
                                    )
                                }
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f),
                                    thickness = 0.8.dp
                                )
                            }

                            // Bottom Slot: Active New Input OR Clean "+ Input..." row
                            if (isAddingNew && editingElement == null) {
                                item(key = "active_add_input") {
                                    GeoNixInlineInputRow(
                                        title = "Input Baru",
                                        mathRoot = mathRoot,
                                        mathActiveSeqId = mathActiveSeqId,
                                        mathCursorOffset = mathCursorOffset,
                                        mathCursorAlpha = mathCursorAlpha,
                                        onSelectCursor = onSelectCursor,
                                        showMathKeypad = showMathKeypad,
                                        onToggleMathKeypad = onToggleMathKeypad,
                                        onSave = {
                                            onSaveEquation()
                                            isAddingNew = false
                                        },
                                        onCancel = {
                                            isAddingNew = false
                                            onCancelEdit()
                                        },
                                        indicatorColor = MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else {
                                item(key = "plus_input_button") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                isAddingNew = true
                                                onCancelEdit()
                                                if (!showMathKeypad) onToggleMathKeypad()
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = "Tambah Input",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Input...",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                            fontWeight = FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }

                    GeoNixTab.TOOLS -> {
                        GeoNixToolsPalette(
                            onAddElement = { elem ->
                                if (elem.type in listOf(
                                        GeoElementType.SOLID_OF_REVOLUTION,
                                        GeoElementType.SURFACE_3D,
                                        GeoElementType.VECTOR_3D,
                                        GeoElementType.PLANE_3D,
                                        GeoElementType.POLYHEDRON
                                    )
                                ) {
                                    onSelect3DMode()
                                }
                                onAddElement(elem)
                                selectedTab = GeoNixTab.ALGEBRA
                            }
                        )
                    }

                    GeoNixTab.TABLE -> {
                        GeoNixValuesTable(elements = elements)
                    }

                    GeoNixTab.SPREADSHEET -> {
                        GeoNixSpreadsheetView(elements = elements)
                    }
                }
            }
        }
    }
}

/**
 * Rail Tab Button Item
 */
@Composable
private fun GeoNixRailTabItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(
                    if (isSelected) activeColor.copy(alpha = 0.15f) else Color.Transparent,
                    RoundedCornerShape(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (isSelected) activeColor else inactiveColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 8.5.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) activeColor else inactiveColor
        )
    }
}
