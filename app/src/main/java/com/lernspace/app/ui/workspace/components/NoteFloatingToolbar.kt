package com.lernspace.app.ui.workspace.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.data.local.EraserMode
import com.lernspace.app.ui.theme.AccentBlue
import com.lernspace.app.ui.theme.LernspaceBorder
import com.lernspace.app.ui.theme.LernspaceDark
import com.lernspace.app.ui.workspace.model.GeometricShapeType
import com.lernspace.app.ui.workspace.model.NoteTool
import com.lernspace.app.ui.workspace.model.PenBrushType
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotePrimaryToolsRow(
    activeTool: NoteTool,
    onSelectTool: (NoteTool) -> Unit,
    penColor: Color,
    highlighterColor: Color,
    onPickImage: () -> Unit,
    openConfigTool: NoteTool?,
    onToggleConfigTool: (NoteTool?) -> Unit,
    onBlueHeader: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. Lasso Tool
        ToolIconButton(
            icon = Icons.Filled.Gesture,
            label = "Lasso (Seleksi & Geser)",
            isSelected = activeTool == NoteTool.LASSO,
            activeColor = if (onBlueHeader) Color.White else LernspaceDark,
            selectedIconTint = if (onBlueHeader) Color(0xFF0284C7) else null,
            onBlueHeader = onBlueHeader,
            onClick = {
                onToggleConfigTool(null)
                onSelectTool(NoteTool.LASSO)
            }
        )

        // 2. Pen Tool
        ToolIconButton(
            icon = Icons.Filled.Edit,
            label = "Pen",
            isSelected = activeTool == NoteTool.PEN,
            activeColor = if (onBlueHeader) Color.White else penColor,
            inactiveColorBadge = penColor,
            selectedIconTint = if (onBlueHeader) penColor else null,
            onBlueHeader = onBlueHeader,
            isConfigOpen = openConfigTool == NoteTool.PEN,
            onClick = {
                if (activeTool == NoteTool.PEN) {
                    onToggleConfigTool(if (openConfigTool == NoteTool.PEN) null else NoteTool.PEN)
                } else {
                    onSelectTool(NoteTool.PEN)
                    onToggleConfigTool(null)
                }
            },
            onLongClick = {
                onSelectTool(NoteTool.PEN)
                onToggleConfigTool(NoteTool.PEN)
            }
        )

        // 3. Highlighter Tool
        ToolIconButton(
            icon = Icons.Filled.BorderColor,
            label = "Highlighter",
            isSelected = activeTool == NoteTool.HIGHLIGHTER,
            activeColor = if (onBlueHeader) Color.White else highlighterColor,
            inactiveColorBadge = highlighterColor,
            selectedIconTint = if (onBlueHeader) Color(0xFFD97706) else null,
            onBlueHeader = onBlueHeader,
            isConfigOpen = openConfigTool == NoteTool.HIGHLIGHTER,
            onClick = {
                if (activeTool == NoteTool.HIGHLIGHTER) {
                    onToggleConfigTool(if (openConfigTool == NoteTool.HIGHLIGHTER) null else NoteTool.HIGHLIGHTER)
                } else {
                    onSelectTool(NoteTool.HIGHLIGHTER)
                    onToggleConfigTool(null)
                }
            },
            onLongClick = {
                onSelectTool(NoteTool.HIGHLIGHTER)
                onToggleConfigTool(NoteTool.HIGHLIGHTER)
            }
        )

        // 4. Eraser Tool
        ToolIconButton(
            icon = Icons.Filled.AutoFixNormal,
            label = "Eraser",
            isSelected = activeTool == NoteTool.ERASER,
            activeColor = if (onBlueHeader) Color.White else LernspaceDark,
            selectedIconTint = if (onBlueHeader) Color(0xFFEC4899) else null,
            onBlueHeader = onBlueHeader,
            isConfigOpen = openConfigTool == NoteTool.ERASER,
            onClick = {
                if (activeTool == NoteTool.ERASER) {
                    onToggleConfigTool(if (openConfigTool == NoteTool.ERASER) null else NoteTool.ERASER)
                } else {
                    onSelectTool(NoteTool.ERASER)
                    onToggleConfigTool(null)
                }
            },
            onLongClick = {
                onSelectTool(NoteTool.ERASER)
                onToggleConfigTool(NoteTool.ERASER)
            }
        )

        // 5. Text Box Tool
        ToolIconButton(
            icon = Icons.Filled.TextFields,
            label = "Text Box",
            isSelected = activeTool == NoteTool.TEXT,
            activeColor = if (onBlueHeader) Color.White else LernspaceDark,
            selectedIconTint = if (onBlueHeader) Color(0xFF2563EB) else null,
            onBlueHeader = onBlueHeader,
            onClick = {
                onToggleConfigTool(null)
                onSelectTool(NoteTool.TEXT)
            }
        )

        // 6. Image Tool
        ToolIconButton(
            icon = Icons.Filled.Image,
            label = "Add Image",
            isSelected = activeTool == NoteTool.IMAGE,
            activeColor = if (onBlueHeader) Color.White else LernspaceDark,
            selectedIconTint = if (onBlueHeader) Color(0xFF10B981) else null,
            onBlueHeader = onBlueHeader,
            onClick = {
                onToggleConfigTool(null)
                onSelectTool(NoteTool.IMAGE)
                onPickImage()
            }
        )

        // 7. Shape Tool
        ToolIconButton(
            icon = Icons.Filled.Category,
            label = "Bentuk Geometri",
            isSelected = activeTool == NoteTool.SHAPE,
            activeColor = if (onBlueHeader) Color.White else LernspaceDark,
            selectedIconTint = if (onBlueHeader) Color(0xFF8B5CF6) else null,
            onBlueHeader = onBlueHeader,
            onClick = {
                onToggleConfigTool(null)
                onSelectTool(NoteTool.SHAPE)
            }
        )
    }
}

/**
 * GoodNotes-inspired Contextual Floating Pill Sub-Toolbar.
 */
@Composable
fun NoteContextualSubToolbar(
    activeTool: NoteTool,
    selectedShapeType: GeometricShapeType,
    onSelectShapeType: (GeometricShapeType) -> Unit,
    penColor: Color,
    onSelectPenColor: (Color) -> Unit,
    penThickness: Float,
    onSelectPenThickness: (Float) -> Unit,
    penBrushType: PenBrushType,
    onSelectPenBrushType: (PenBrushType) -> Unit,
    highlighterColor: Color,
    onSelectHighlighterColor: (Color) -> Unit,
    highlighterThickness: Float,
    onSelectHighlighterThickness: (Float) -> Unit,
    eraserRadius: Float,
    onSelectEraserRadius: (Float) -> Unit,
    eraserMode: EraserMode,
    onSelectEraserMode: (EraserMode) -> Unit,
    openConfigTool: NoteTool?,
    onToggleConfigTool: (NoteTool?) -> Unit,
    modifier: Modifier = Modifier
) {
    val penColorPresets = remember {
        listOf(
            Color(0xFF0F172A),
            Color(0xFF2563EB),
            Color(0xFFDC2626),
            Color(0xFF16A34A),
            Color(0xFF9333EA),
            Color(0xFFEA580C)
        )
    }
    val highlighterColorPresets = remember {
        listOf(
            Color(0xFFFDE047),
            Color(0xFF86EFAC),
            Color(0xFF7DD3FC),
            Color(0xFFF472B6),
            Color(0xFFFDBA74),
            Color(0xFFC084FC)
        )
    }

    val showContextualPill = activeTool == NoteTool.PEN ||
        activeTool == NoteTool.HIGHLIGHTER ||
        activeTool == NoteTool.ERASER ||
        activeTool == NoteTool.SHAPE

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showContextualPill) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color.White.copy(alpha = 0.97f),
                shadowElevation = 5.dp,
                border = BorderStroke(1.dp, Color(0xFFD8E4F8))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    when (activeTool) {
                        NoteTool.PEN -> {
                            // Pen Brush Variants (Fountain Pen Nib & Ballpoint Tip icons ala GoodNotes)
                            PenBrushType.values().forEach { brush ->
                                val isBrushSelected = penBrushType == brush
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isBrushSelected) Color(0xFFDCEBFF) else Color.Transparent,
                                    border = if (isBrushSelected) BorderStroke(1.dp, AccentBlue.copy(alpha = 0.45f)) else null,
                                    modifier = Modifier
                                        .size(width = 30.dp, height = 26.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectPenBrushType(brush) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        PenVariantNibIcon(
                                            brushType = brush,
                                            tint = if (isBrushSelected) Color(0xFF0F172A) else Color(0xFF64748B),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(14.dp)
                                    .background(Color(0xFFE2E8F0))
                            )

                            // 3 quick stroke-thickness line presets
                            val penPresets = listOf(2.5f to 1.5.dp, 5.5f to 2.5.dp, 10f to 4.5.dp)
                            penPresets.forEach { (size, strokeDp) ->
                                val isNear = kotlin.math.abs(penThickness - size) < 1.6f
                                Box(
                                    modifier = Modifier
                                        .size(width = 26.dp, height = 24.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isNear) Color(0xFFE2E8F0) else Color.Transparent)
                                        .clickable { onSelectPenThickness(size) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(14.dp)
                                            .height(strokeDp)
                                            .clip(CircleShape)
                                            .background(LernspaceDark)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(14.dp)
                                    .background(Color(0xFFE2E8F0))
                            )

                            // 5 quick color swatches
                            penColorPresets.take(5).forEach { color ->
                                val isSelected = penColor == color
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) color.copy(alpha = 0.18f) else Color.Transparent)
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) LernspaceDark else Color(0x22000000),
                                            shape = CircleShape
                                        )
                                        .clickable { onSelectPenColor(color) }
                                )
                            }

                            val isConfigOpen = openConfigTool == NoteTool.PEN
                            Surface(
                                shape = CircleShape,
                                color = if (isConfigOpen) AccentBlue.copy(alpha = 0.14f) else Color(0xFFF1F5F9),
                                border = BorderStroke(
                                    1.dp,
                                    if (isConfigOpen) AccentBlue else Color(0xFFE2E8F0)
                                ),
                                modifier = Modifier
                                    .height(22.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onToggleConfigTool(if (isConfigOpen) null else NoteTool.PEN)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${penThickness.roundToInt()}px",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isConfigOpen) AccentBlue else LernspaceDark
                                    )
                                }
                            }
                        }

                        NoteTool.HIGHLIGHTER -> {
                            val hiPresets = listOf(16f to 2.5.dp, 28f to 4.5.dp, 44f to 6.5.dp)
                            hiPresets.forEach { (size, strokeDp) ->
                                val isNear = kotlin.math.abs(highlighterThickness - size) < 6f
                                Box(
                                    modifier = Modifier
                                        .size(width = 26.dp, height = 24.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isNear) Color(0xFFE2E8F0) else Color.Transparent)
                                        .clickable { onSelectHighlighterThickness(size) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(14.dp)
                                            .height(strokeDp)
                                            .clip(CircleShape)
                                            .background(highlighterColor.copy(alpha = 0.85f))
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(14.dp)
                                    .background(Color(0xFFE2E8F0))
                            )

                            highlighterColorPresets.take(5).forEach { color ->
                                val isSelected = highlighterColor == color
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) LernspaceDark else Color(0x22000000),
                                            shape = CircleShape
                                        )
                                        .clickable { onSelectHighlighterColor(color) }
                                )
                            }

                            val isConfigOpen = openConfigTool == NoteTool.HIGHLIGHTER
                            Surface(
                                shape = CircleShape,
                                color = if (isConfigOpen) AccentBlue.copy(alpha = 0.14f) else Color(0xFFF1F5F9),
                                border = BorderStroke(
                                    1.dp,
                                    if (isConfigOpen) AccentBlue else Color(0xFFE2E8F0)
                                ),
                                modifier = Modifier
                                    .height(22.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onToggleConfigTool(if (isConfigOpen) null else NoteTool.HIGHLIGHTER)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${highlighterThickness.roundToInt()}px",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isConfigOpen) AccentBlue else LernspaceDark
                                    )
                                }
                            }
                        }

                        NoteTool.ERASER -> {
                            listOf(
                                Triple(EraserMode.PIXEL, "Pixel", Icons.Filled.AutoFixNormal),
                                Triple(EraserMode.STROKE, "Utuh", Icons.Filled.LayersClear)
                            ).forEach { (mode, label, modeIcon) ->
                                val isModeSelected = eraserMode == mode
                                val contentTint = if (isModeSelected) Color.White else Color(0xFF475569)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isModeSelected) LernspaceDark else Color(0xFFF1F5F9),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectEraserMode(mode) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = modeIcon,
                                            contentDescription = label,
                                            tint = contentTint,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = label,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = contentTint
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(14.dp)
                                    .background(Color(0xFFE2E8F0))
                            )

                            listOf(18f to 6.dp, 32f to 10.dp, 54f to 14.dp).forEach { (size, dotSize) ->
                                val isNear = kotlin.math.abs(eraserRadius - size) < 8f
                                Surface(
                                    shape = CircleShape,
                                    color = if (isNear) AccentBlue.copy(alpha = 0.15f) else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, if (isNear) AccentBlue else Color(0xFFE2E8F0)),
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .clickable { onSelectEraserRadius(size) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Box(
                                            modifier = Modifier
                                                .size(dotSize)
                                                .clip(CircleShape)
                                                .background(if (isNear) AccentBlue else Color(0xFF475569))
                                        )
                                    }
                                }
                            }

                            val isConfigOpen = openConfigTool == NoteTool.ERASER
                            Surface(
                                shape = CircleShape,
                                color = if (isConfigOpen) AccentBlue.copy(alpha = 0.14f) else Color(0xFFF1F5F9),
                                border = BorderStroke(
                                    1.dp,
                                    if (isConfigOpen) AccentBlue else Color(0xFFE2E8F0)
                                ),
                                modifier = Modifier
                                    .height(22.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        onToggleConfigTool(if (isConfigOpen) null else NoteTool.ERASER)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${eraserRadius.roundToInt()}px",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isConfigOpen) AccentBlue else LernspaceDark
                                    )
                                }
                            }
                        }

                        NoteTool.SHAPE -> {
                            GeometricShapeType.values().forEach { shape ->
                                val isSelected = selectedShapeType == shape
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) LernspaceDark else Color(0xFFF8FAFC),
                                    border = if (isSelected) null else BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectShapeType(shape) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = when (shape) {
                                                GeometricShapeType.LINE -> Icons.Filled.HorizontalRule
                                                GeometricShapeType.RECTANGLE -> Icons.Filled.CropSquare
                                                GeometricShapeType.CIRCLE -> Icons.Filled.RadioButtonUnchecked
                                                GeometricShapeType.TRIANGLE -> Icons.Filled.ChangeHistory
                                                GeometricShapeType.ARROW -> Icons.AutoMirrored.Filled.TrendingFlat
                                            },
                                            contentDescription = shape.label,
                                            tint = if (isSelected) Color.White else LernspaceDark,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = shape.label,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) Color.White else LernspaceDark
                                        )
                                    }
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            }
        }

        if (openConfigTool != null) {
            when (openConfigTool) {
                NoteTool.PEN -> {
                    ToolConfigCard(
                        title = "Pengaturan Pen",
                        icon = Icons.Filled.Edit,
                        iconTint = penColor,
                        colorPresets = penColorPresets,
                        selectedColor = penColor,
                        onSelectColor = onSelectPenColor,
                        thickness = penThickness,
                        minThickness = 1f,
                        maxThickness = 20f,
                        onSelectThickness = onSelectPenThickness,
                        presetSizes = listOf(2f, 4f, 7f, 12f, 18f),
                        isHighlighter = false,
                        penBrushType = penBrushType,
                        onSelectPenBrushType = onSelectPenBrushType,
                        onClose = { onToggleConfigTool(null) }
                    )
                }
                NoteTool.HIGHLIGHTER -> {
                    ToolConfigCard(
                        title = "Pengaturan Highlighter",
                        icon = Icons.Filled.BorderColor,
                        iconTint = Color(0xFFCA8A04),
                        colorPresets = highlighterColorPresets,
                        selectedColor = highlighterColor,
                        onSelectColor = onSelectHighlighterColor,
                        thickness = highlighterThickness,
                        minThickness = 10f,
                        maxThickness = 60f,
                        onSelectThickness = onSelectHighlighterThickness,
                        presetSizes = listOf(16f, 24f, 36f, 48f),
                        isHighlighter = true,
                        onClose = { onToggleConfigTool(null) }
                    )
                }
                NoteTool.ERASER -> {
                    EraserConfigCard(
                        eraserMode = eraserMode,
                        onSelectEraserMode = onSelectEraserMode,
                        eraserRadius = eraserRadius,
                        onSelectEraserRadius = onSelectEraserRadius,
                        onClose = { onToggleConfigTool(null) }
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun PenVariantNibIcon(
    brushType: PenBrushType,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeStyle = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round
        )

        if (brushType == PenBrushType.PRESSURE_PEN) {
            // Classic tilted Fountain Pen Nib (with slit & breather dot)
            val nibPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.22f, h * 0.80f) // nib tip bottom-left
                lineTo(w * 0.34f, h * 0.42f) // left shoulder
                lineTo(w * 0.62f, h * 0.18f) // collar top-left
                lineTo(w * 0.84f, h * 0.40f) // collar bottom-right
                lineTo(w * 0.60f, h * 0.68f) // right shoulder
                close()
            }
            drawPath(path = nibPath, color = tint, style = strokeStyle)
            // Nib slit from tip to breather hole
            drawLine(
                color = tint,
                start = Offset(w * 0.22f, h * 0.80f),
                end = Offset(w * 0.50f, h * 0.52f),
                strokeWidth = 1.3.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Breather hole
            drawCircle(
                color = tint,
                radius = 1.3.dp.toPx(),
                center = Offset(w * 0.52f, h * 0.50f)
            )
        } else {
            // Sleek Ballpoint / Fineliner Pen Tip
            val bodyPath = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.22f, h * 0.80f) // ballpoint tip
                lineTo(w * 0.42f, h * 0.44f) // cone left
                lineTo(w * 0.66f, h * 0.20f) // barrel top-left
                lineTo(w * 0.82f, h * 0.36f) // barrel bottom-right
                lineTo(w * 0.58f, h * 0.60f) // cone right
                close()
            }
            drawPath(path = bodyPath, color = tint, style = strokeStyle)
            // Collar ring separating cone and barrel
            drawLine(
                color = tint,
                start = Offset(w * 0.42f, h * 0.44f),
                end = Offset(w * 0.58f, h * 0.60f),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteFloatingToolbar(
    activeTool: NoteTool,
    onSelectTool: (NoteTool) -> Unit,
    selectedShapeType: GeometricShapeType = GeometricShapeType.RECTANGLE,
    onSelectShapeType: (GeometricShapeType) -> Unit = {},
    penColor: Color,
    onSelectPenColor: (Color) -> Unit,
    penThickness: Float,
    onSelectPenThickness: (Float) -> Unit,
    penBrushType: PenBrushType = PenBrushType.PRESSURE_PEN,
    onSelectPenBrushType: (PenBrushType) -> Unit = {},
    highlighterColor: Color,
    onSelectHighlighterColor: (Color) -> Unit,
    highlighterThickness: Float,
    onSelectHighlighterThickness: (Float) -> Unit,
    eraserRadius: Float = 30f,
    onSelectEraserRadius: (Float) -> Unit = {},
    eraserMode: EraserMode = EraserMode.PIXEL,
    onSelectEraserMode: (EraserMode) -> Unit = {},
    onPickImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Independent color presets for popovers
    val penColorPresets = remember {
        listOf(
            Color(0xFF0F172A), // Dark Slate / Black
            Color(0xFF2563EB), // Royal Blue
            Color(0xFFDC2626), // Crimson Red
            Color(0xFF16A34A), // Forest Green
            Color(0xFF9333EA), // Purple
            Color(0xFFEA580C)  // Amber / Orange
        )
    }

    val highlighterColorPresets = remember {
        listOf(
            Color(0xFFFDE047), // Soft Lemon Yellow
            Color(0xFF86EFAC), // Soft Sage Green
            Color(0xFF7DD3FC), // Soft Sky Blue
            Color(0xFFF472B6), // Soft Coral Pink
            Color(0xFFFDBA74), // Soft Peach Orange
            Color(0xFFC084FC)  // Soft Lavender Purple
        )
    }

    // Active tool configuration card state (opened via tap-again or long-press)
    var openConfigTool by remember { mutableStateOf<NoteTool?>(null) }

    val isHighlighter = activeTool == NoteTool.HIGHLIGHTER
    val activeThickness = if (isHighlighter) highlighterThickness else penThickness

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // ── Main Tools Capsule (Clean, Minimal, No redundant color chips) ──
        Surface(
            modifier = Modifier
                .shadow(elevation = 6.dp, shape = RoundedCornerShape(32.dp))
                .border(1.dp, LernspaceBorder, RoundedCornerShape(32.dp))
                .clip(RoundedCornerShape(32.dp)),
            color = Color.White.copy(alpha = 0.96f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // 1. Pen Tool (Circle background IS the active penColor!)
                ToolIconButton(
                    icon = Icons.Filled.Edit,
                    label = "Pen",
                    isSelected = activeTool == NoteTool.PEN,
                    activeColor = penColor,
                    inactiveColorBadge = penColor,
                    isConfigOpen = openConfigTool == NoteTool.PEN,
                    onClick = {
                        if (activeTool == NoteTool.PEN) {
                            openConfigTool = if (openConfigTool == NoteTool.PEN) null else NoteTool.PEN
                        } else {
                            onSelectTool(NoteTool.PEN)
                            openConfigTool = null
                        }
                    },
                    onLongClick = {
                        onSelectTool(NoteTool.PEN)
                        openConfigTool = NoteTool.PEN
                    }
                )

                // 2. Highlighter Tool (Circle background IS the active highlighterColor!)
                ToolIconButton(
                    icon = Icons.Filled.BorderColor,
                    label = "Highlighter",
                    isSelected = activeTool == NoteTool.HIGHLIGHTER,
                    activeColor = highlighterColor,
                    inactiveColorBadge = highlighterColor,
                    isConfigOpen = openConfigTool == NoteTool.HIGHLIGHTER,
                    onClick = {
                        if (activeTool == NoteTool.HIGHLIGHTER) {
                            openConfigTool = if (openConfigTool == NoteTool.HIGHLIGHTER) null else NoteTool.HIGHLIGHTER
                        } else {
                            onSelectTool(NoteTool.HIGHLIGHTER)
                            openConfigTool = null
                        }
                    },
                    onLongClick = {
                        onSelectTool(NoteTool.HIGHLIGHTER)
                        openConfigTool = NoteTool.HIGHLIGHTER
                    }
                )

                // 3. Eraser Tool
                ToolIconButton(
                    icon = Icons.Filled.AutoFixNormal,
                    label = "Eraser",
                    isSelected = activeTool == NoteTool.ERASER,
                    activeColor = LernspaceDark,
                    isConfigOpen = openConfigTool == NoteTool.ERASER,
                    onClick = {
                        if (activeTool == NoteTool.ERASER) {
                            openConfigTool = if (openConfigTool == NoteTool.ERASER) null else NoteTool.ERASER
                        } else {
                            onSelectTool(NoteTool.ERASER)
                            openConfigTool = null
                        }
                    },
                    onLongClick = {
                        onSelectTool(NoteTool.ERASER)
                        openConfigTool = NoteTool.ERASER
                    }
                )

                // 4. Shape Tool (Geometri)
                ToolIconButton(
                    icon = Icons.Filled.Category,
                    label = "Bentuk Geometri",
                    isSelected = activeTool == NoteTool.SHAPE,
                    activeColor = LernspaceDark,
                    onClick = {
                        openConfigTool = null
                        onSelectTool(NoteTool.SHAPE)
                    }
                )

                // 5. Lasso Tool (Seleksi & Pindahkan)
                ToolIconButton(
                    icon = Icons.Filled.Gesture,
                    label = "Lasso (Seleksi & Geser)",
                    isSelected = activeTool == NoteTool.LASSO,
                    activeColor = LernspaceDark,
                    onClick = {
                        openConfigTool = null
                        onSelectTool(NoteTool.LASSO)
                    }
                )

                // 6. Text Box Tool
                ToolIconButton(
                    icon = Icons.Filled.TextFields,
                    label = "Text Box",
                    isSelected = activeTool == NoteTool.TEXT,
                    activeColor = LernspaceDark,
                    onClick = {
                        openConfigTool = null
                        onSelectTool(NoteTool.TEXT)
                    }
                )

                // 7. Image Tool
                ToolIconButton(
                    icon = Icons.Filled.Image,
                    label = "Add Image",
                    isSelected = activeTool == NoteTool.IMAGE,
                    activeColor = LernspaceDark,
                    onClick = {
                        openConfigTool = null
                        onSelectTool(NoteTool.IMAGE)
                        onPickImage()
                    }
                )

                // Clean Divider before Thickness Badge (when Pen, Highlighter, or Eraser is active)
                if (activeTool == NoteTool.PEN || activeTool == NoteTool.HIGHLIGHTER || activeTool == NoteTool.ERASER) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(Color(0xFFE2E8F0))
                    )

                    // Minimal Thickness / Radius Badge (Tap to toggle px slider popover)
                    val targetTool = when (activeTool) {
                        NoteTool.HIGHLIGHTER -> NoteTool.HIGHLIGHTER
                        NoteTool.ERASER -> NoteTool.ERASER
                        else -> NoteTool.PEN
                    }
                    val isCurrentConfigOpen = openConfigTool == targetTool
                    val badgeText = when (activeTool) {
                        NoteTool.HIGHLIGHTER -> "${highlighterThickness.roundToInt()} px"
                        NoteTool.ERASER -> "${eraserRadius.roundToInt()} px"
                        else -> "${penThickness.roundToInt()} px"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCurrentConfigOpen) AccentBlue.copy(alpha = 0.12f) else Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, if (isCurrentConfigOpen) AccentBlue else Color(0xFFE2E8F0)),
                        modifier = Modifier.clickable {
                            openConfigTool = if (openConfigTool == targetTool) null else targetTool
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = badgeText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isCurrentConfigOpen) AccentBlue else LernspaceDark
                            )
                        }
                    }
                }
            }
        }

        // ── Tool Configuration Card (Opened via Tap-Again, Long-Press, or Thickness Pill) ──
        if (openConfigTool != null) {
            when (openConfigTool) {
                NoteTool.PEN -> {
                    ToolConfigCard(
                        title = "Pengaturan Pen",
                        icon = Icons.Filled.Edit,
                        iconTint = penColor,
                        colorPresets = penColorPresets,
                        selectedColor = penColor,
                        onSelectColor = onSelectPenColor,
                        thickness = penThickness,
                        minThickness = 1f,
                        maxThickness = 20f,
                        onSelectThickness = onSelectPenThickness,
                        presetSizes = listOf(2f, 4f, 7f, 12f, 18f),
                        isHighlighter = false,
                        penBrushType = penBrushType,
                        onSelectPenBrushType = onSelectPenBrushType,
                        onClose = { openConfigTool = null }
                    )
                }
                NoteTool.HIGHLIGHTER -> {
                    ToolConfigCard(
                        title = "Pengaturan Highlighter",
                        icon = Icons.Filled.BorderColor,
                        iconTint = Color(0xFFCA8A04),
                        colorPresets = highlighterColorPresets,
                        selectedColor = highlighterColor,
                        onSelectColor = onSelectHighlighterColor,
                        thickness = highlighterThickness,
                        minThickness = 10f,
                        maxThickness = 60f,
                        onSelectThickness = onSelectHighlighterThickness,
                        presetSizes = listOf(16f, 24f, 36f, 48f),
                        isHighlighter = true,
                        onClose = { openConfigTool = null }
                    )
                }
                NoteTool.ERASER -> {
                    EraserConfigCard(
                        eraserMode = eraserMode,
                        onSelectEraserMode = onSelectEraserMode,
                        eraserRadius = eraserRadius,
                        onSelectEraserRadius = onSelectEraserRadius,
                        onClose = { openConfigTool = null }
                    )
                }
                else -> Unit
            }
        }

        // ── Secondary Sub-Bar: Geometric Shape Picker (Visible when SHAPE tool is active) ──
        if (activeTool == NoteTool.SHAPE && openConfigTool == null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 5.dp,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GeometricShapeType.values().forEach { shape ->
                        val isSelected = selectedShapeType == shape
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) LernspaceDark else Color(0xFFF8FAFC),
                            border = if (isSelected) null else BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.clickable { onSelectShapeType(shape) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = when (shape) {
                                        GeometricShapeType.LINE -> Icons.Filled.HorizontalRule
                                        GeometricShapeType.RECTANGLE -> Icons.Filled.CropSquare
                                        GeometricShapeType.CIRCLE -> Icons.Filled.RadioButtonUnchecked
                                        GeometricShapeType.TRIANGLE -> Icons.Filled.ChangeHistory
                                        GeometricShapeType.ARROW -> Icons.AutoMirrored.Filled.TrendingFlat
                                    },
                                    contentDescription = shape.label,
                                    tint = if (isSelected) Color.White else LernspaceDark,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = shape.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else LernspaceDark
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dedicated Tool Configuration Popover Card
 * with live interactive thickness slider (in px) and color presets.
 */
@Composable
private fun ToolConfigCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    colorPresets: List<Color>,
    selectedColor: Color,
    onSelectColor: (Color) -> Unit,
    thickness: Float,
    minThickness: Float,
    maxThickness: Float,
    onSelectThickness: (Float) -> Unit,
    presetSizes: List<Float>,
    isHighlighter: Boolean,
    penBrushType: PenBrushType = PenBrushType.PRESSURE_PEN,
    onSelectPenBrushType: (PenBrushType) -> Unit = {},
    onClose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.widthIn(min = 340.dp, max = 390.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Icon + Title + Close Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color(0xFFF1F5F9),
                    modifier = Modifier
                        .size(24.dp)
                        .clickable(onClick = onClose)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Tutup",
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            if (!isHighlighter) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Tipe Pena",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF64748B)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PenBrushType.values().forEach { type ->
                            val isChosen = penBrushType == type
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isChosen) LernspaceDark else Color(0xFFF1F5F9),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectPenBrushType(type) }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = type.displayName,
                                        fontSize = 11.sp,
                                        fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isChosen) Color.White else Color(0xFF475569)
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)
            }

            // Section 1: Color Presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isHighlighter) "Pilih Warna Stabilo" else "Pilih Warna Tinta",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF64748B)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    colorPresets.forEach { color ->
                        val isChosen = selectedColor == color
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isChosen) 2.5.dp else 1.dp,
                                    color = if (isChosen) LernspaceDark else Color(0x33000000),
                                    shape = CircleShape
                                )
                                .clickable { onSelectColor(color) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isChosen) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(getContrastingIconColor(color))
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)

            // Section 2: Thickness Slider with Live Stroke Preview
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ketebalan Garis",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF64748B)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = AccentBlue.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = "${thickness.roundToInt()} px",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentBlue,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                // Live Visual Stroke Preview Box
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val midY = size.height / 2f
                        val startX = 24.dp.toPx()
                        val endX = size.width - 24.dp.toPx()
                        val strokePx = thickness.dp.toPx().coerceIn(2f, 32.dp.toPx())

                        if (isHighlighter) {
                            val rectHeight = strokePx.coerceAtLeast(10f)
                            drawRoundRect(
                                color = selectedColor.copy(alpha = 0.45f),
                                topLeft = Offset(startX, midY - rectHeight / 2f),
                                size = Size(endX - startX, rectHeight),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        } else {
                            drawLine(
                                color = selectedColor,
                                start = Offset(startX, midY),
                                end = Offset(endX, midY),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // Slider
                Slider(
                    value = thickness,
                    onValueChange = { onSelectThickness((it * 2).roundToInt() / 2f) },
                    valueRange = minThickness..maxThickness,
                    colors = SliderDefaults.colors(
                        thumbColor = LernspaceDark,
                        activeTrackColor = AccentBlue,
                        inactiveTrackColor = Color(0xFFE2E8F0)
                    ),
                    modifier = Modifier.fillMaxWidth().height(28.dp)
                )

                // Quick Size Presets Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    presetSizes.forEach { preset ->
                        val isSelected = (thickness - preset).let { kotlin.math.abs(it) < 0.8f }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) LernspaceDark else Color(0xFFF1F5F9),
                            modifier = Modifier.clickable { onSelectThickness(preset) }
                        ) {
                            Text(
                                text = "${preset.roundToInt()} px",
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else Color(0xFF475569),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean tool icon button whose circular background directly reflects
 * the ACTIVE COLOR when selected, eliminating redundant color chips!
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolIconButton(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    activeColor: Color = LernspaceDark,
    inactiveColorBadge: Color? = null,
    selectedIconTint: Color? = null,
    unselectedIconTint: Color? = null,
    onBlueHeader: Boolean = false,
    isConfigOpen: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val backgroundColor = when {
        isSelected -> activeColor
        else -> Color.Transparent
    }

    val iconColor = when {
        isSelected && selectedIconTint != null -> selectedIconTint
        isSelected && onBlueHeader -> Color(0xFF3462A2)
        isSelected -> getContrastingIconColor(activeColor)
        !isSelected && unselectedIconTint != null -> unselectedIconTint
        onBlueHeader -> Color.White.copy(alpha = 0.94f)
        else -> Color(0xFF475569)
    }

    val btnShape = if (onBlueHeader) RoundedCornerShape(10.dp) else CircleShape
    Surface(
        shape = btnShape,
        color = backgroundColor,
        shadowElevation = if (isSelected && onBlueHeader) 4.dp else 0.dp,
        border = if (isSelected && !onBlueHeader) {
            BorderStroke(1.5.dp, if (isConfigOpen) AccentBlue else Color(0x33000000))
        } else null,
        modifier = Modifier
            .size(36.dp)
            .clip(btnShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )

            // When inactive, show a tiny dot below the tool to indicate its configured color
            if (!isSelected && inactiveColorBadge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.5.dp)
                        .size(4.5.dp)
                        .background(inactiveColorBadge, CircleShape)
                        .border(0.5.dp, if (onBlueHeader) Color.White else Color(0x33000000), CircleShape)
                )
            }
        }
    }
}

/**
 * Computes high-contrast color (white or dark slate) depending on background luminance.
 */
private fun getContrastingIconColor(bgColor: Color): Color {
    val luminance = 0.299f * bgColor.red + 0.587f * bgColor.green + 0.114f * bgColor.blue
    return if (luminance > 0.52f) Color(0xFF0F172A) else Color.White
}

@Composable
private fun EraserConfigCard(
    eraserMode: EraserMode,
    onSelectEraserMode: (EraserMode) -> Unit,
    eraserRadius: Float,
    onSelectEraserRadius: (Float) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.widthIn(max = 330.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF1F5F9)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoFixNormal,
                            contentDescription = null,
                            tint = LernspaceDark,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "Pengaturan Penghapus",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Tutup",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // 1. Mode Penghapus (Segmented Control)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Mode Penghapusan",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF64748B)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF1F5F9))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val isPixel = eraserMode == EraserMode.PIXEL
                    Surface(
                        onClick = { onSelectEraserMode(EraserMode.PIXEL) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isPixel) Color.White else Color.Transparent,
                        shadowElevation = if (isPixel) 1.dp else 0.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Pixel (Bagian)",
                                fontSize = 12.sp,
                                fontWeight = if (isPixel) FontWeight.Bold else FontWeight.Medium,
                                color = if (isPixel) LernspaceDark else Color(0xFF64748B)
                            )
                        }
                    }

                    val isStroke = eraserMode == EraserMode.STROKE
                    Surface(
                        onClick = { onSelectEraserMode(EraserMode.STROKE) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isStroke) Color.White else Color.Transparent,
                        shadowElevation = if (isStroke) 1.dp else 0.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Goresan Utuh",
                                fontSize = 12.sp,
                                fontWeight = if (isStroke) FontWeight.Bold else FontWeight.Medium,
                                color = if (isStroke) LernspaceDark else Color(0xFF64748B)
                            )
                        }
                    }
                }

                Text(
                    text = if (eraserMode == EraserMode.PIXEL) {
                        "Memotong & menghapus hanya bagian goresan dalam radius lingkaran"
                    } else {
                        "Menghapus seluruh garis utuh yang tersentuh lingkaran penghapus"
                    },
                    fontSize = 10.sp,
                    color = Color(0xFF94A3B8),
                    lineHeight = 14.sp
                )
            }

            HorizontalDivider(color = Color(0xFFF1F5F9))

            // 2. Radius Ukuran Penghapus (px)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Radius Penghapus",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF64748B)
                    )
                    Text(
                        text = "${eraserRadius.roundToInt()} px",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = LernspaceDark
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Slider(
                        value = eraserRadius,
                        onValueChange = onSelectEraserRadius,
                        valueRange = 10f..100f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = LernspaceDark,
                            activeTrackColor = LernspaceDark,
                            inactiveTrackColor = Color(0xFFE2E8F0)
                        )
                    )

                    // Visual preview box
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFF8FAFC))
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val previewFraction = (eraserRadius - 10f) / 90f
                        val previewDiameter = 6.dp + (24.dp * previewFraction)
                        Box(
                            modifier = Modifier
                                .size(previewDiameter)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444).copy(alpha = 0.25f))
                                .border(1.dp, Color(0xFFEF4444), CircleShape)
                        )
                    }
                }

                // Quick Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        15f to "15px",
                        30f to "30px",
                        50f to "50px",
                        80f to "80px"
                    ).forEach { (size, label) ->
                        val isPresetSelected = eraserRadius.roundToInt() == size.roundToInt()
                        Surface(
                            onClick = { onSelectEraserRadius(size) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isPresetSelected) LernspaceDark else Color(0xFFF1F5F9),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isPresetSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isPresetSelected) Color.White else Color(0xFF475569)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
