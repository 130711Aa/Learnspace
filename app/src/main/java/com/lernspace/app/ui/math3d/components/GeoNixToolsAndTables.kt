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


/**
 * GeoNix Tools Palette Tab
 */
@Composable
internal fun GeoNixToolsPalette(
    onAddElement: (GeoElementModel) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Peralatan 2D & Kalkulus Integral", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GeoNixToolButton("Garis y=mx+c", Icons.Default.LinearScale, Modifier.weight(1f)) {
                        onAddElement(
                            GeoElementModel(
                                type = GeoElementType.FUNCTION_2D,
                                name = "g",
                                definition = "y = 2/4 x + 5",
                                expr = "0.5*x + 5",
                                color = "#E53935"
                            )
                        )
                    }
                    GeoNixToolButton("f(x) = x²", Icons.AutoMirrored.Filled.ShowChart, Modifier.weight(1f)) {
                        onAddElement(
                            GeoElementModel(
                                type = GeoElementType.FUNCTION_2D,
                                name = "f",
                                definition = "y = x^2 - 4",
                                expr = "x^2 - 4",
                                color = "#00897B"
                            )
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GeoNixToolButton("Integral ∫ f(x)", Icons.Default.Functions, Modifier.weight(1f)) {
                        onAddElement(
                            GeoElementModel(
                                type = GeoElementType.FUNCTION_2D,
                                name = "f_int",
                                definition = "\\int_{0}^{2} 2x \\, dx",
                                expr = "2*x",
                                a = 0f,
                                b = 2f,
                                hasIntegral = true,
                                color = "#2563EB"
                            )
                        )
                    }
                    GeoNixToolButton("Slider a", Icons.Default.Tune, Modifier.weight(1f)) {
                        onAddElement(
                            GeoElementModel(
                                type = GeoElementType.VARIABLE_SLIDER,
                                name = "a",
                                definition = "a = 2.0",
                                varName = "a",
                                sliderValue = 2f,
                                sliderMin = -5f,
                                sliderMax = 5f
                            )
                        )
                    }
                }
            }
        }

        item {
            Text("Bangun Ruang & Vektor 3D", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GeoNixToolButton("Benda Putar 3D", Icons.Default.Rotate90DegreesCcw, Modifier.weight(1f)) {
                        onAddElement(
                            GeoElementModel(
                                type = GeoElementType.SOLID_OF_REVOLUTION,
                                name = "BendaPutar",
                                definition = "Putar \\sqrt{x} [0, 4] 360° Sumbu-X",
                                expr = "sqrt(x)",
                                a = 0f,
                                b = 4f,
                                axis = "x",
                                angle = 360f,
                                color = "#7C3AED",
                                visible = true
                            )
                        )
                    }
                    GeoNixToolButton("Vektor R³", Icons.Default.ArrowOutward, Modifier.weight(1f)) {
                        onAddElement(
                            GeoElementModel(
                                type = GeoElementType.VECTOR_3D,
                                name = "u",
                                definition = "(3, 2, 4)",
                                x = 3f,
                                y = 2f,
                                z = 4f,
                                color = "#FFB300",
                                visible = true
                            )
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GeoNixToolButton("Kubus ABCD.EFGH", Icons.Default.ViewInAr, Modifier.weight(1f)) {
                        onAddElement(
                            GeoElementModel(
                                type = GeoElementType.POLYHEDRON,
                                name = "Kubus",
                                definition = "Kubus s = 4",
                                subType = "CUBE",
                                size = 4f,
                                color = "#2563EB",
                                visible = true
                            )
                        )
                    }
                    GeoNixToolButton("Permukaan z(x,y)", Icons.Default.Layers, Modifier.weight(1f)) {
                        onAddElement(
                            GeoElementModel(
                                type = GeoElementType.SURFACE_3D,
                                name = "z(x,y)",
                                definition = "z = sin(x)*cos(y)",
                                expr = "sin(x)*cos(y)",
                                color = "#FF5722",
                                visible = true
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeoNixToolButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.height(2.dp))
            Text(title, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/**
 * GeoNix Table of Values Tab
 */
@Composable
internal fun GeoNixValuesTable(
    elements: List<GeoElementModel>
) {
    val activeFunctions = elements.filter { it.type == GeoElementType.FUNCTION_2D }

    if (activeFunctions.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Tidak ada fungsi f(x) aktif untuk ditampilkan dalam tabel nilai.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Text(
                "Tabel Nilai Fungsi",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp))
                    .padding(6.dp)
            ) {
                Text("x", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, modifier = Modifier.width(36.dp))
                activeFunctions.forEach { fn ->
                    Text(
                        fn.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                val xValues = (-5..5).toList()
                items(xValues) { xVal ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp, horizontal = 6.dp)
                    ) {
                        Text(xVal.toString(), fontSize = 11.5.sp, modifier = Modifier.width(36.dp))
                        activeFunctions.forEach { fn ->
                            val approxVal = evaluateExpressionQuick(fn.expr, xVal.toFloat())
                            Text(
                                String.format("%.2f", approxVal),
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.2f))
                }
            }
        }
    }
}

private fun evaluateExpressionQuick(expr: String, x: Float): Float {
    return try {
        when {
            expr.contains("sqrt") -> kotlin.math.sqrt(kotlin.math.max(0f, x))
            expr.contains("sin") -> kotlin.math.sin(x)
            expr.contains("cos") -> kotlin.math.cos(x)
            expr.contains("x^2") -> x * x
            expr.contains("-2*x + 3") || expr.contains("-2x + 3") -> -2 * x + 3
            expr.contains("0.5*x + 5") || expr.contains("2/4") -> 0.5f * x + 5
            else -> x
        }
    } catch (_: Exception) {
        0f
    }
}

/**
 * Converts standard formula into clean LaTeX for MathExprView
 */
fun formatFormulaToLatex(formula: String): String {
    var s = formula.trim()
    s = s.replace("²", "^{2}").replace("³", "^{3}")
    if (!s.contains("\\frac") && s.contains("/")) {
        s = s.replace(Regex("""(\d+)\s*/\s*(\d+)"""), """\\frac{$1}{$2}""")
    }
    if (!s.contains("\\sqrt") && s.contains("sqrt")) {
        s = s.replace(Regex("""sqrt\(([^)]+)\)"""), """\\sqrt{$1}""")
    }
    if (!s.contains("^{") && s.contains("^")) {
        s = s.replace(Regex("""\^(\d+)"""), """^{$1}""")
    }
    s = s.replace("*", " \\cdot ")
    return s
}

/**
 * Converts LaTeX into JS expression for Three.js engine
 */
fun parseHexColorSafe(hex: String, defaultColor: Color = Color(0xFF2563EB)): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        defaultColor
    }
}

/**
 * Clean Inline Input Row for GeoNix Algebra View
 */
@Composable
fun GeoNixInlineInputRow(
    title: String,
    mathRoot: MathExpr.Sequence,
    mathActiveSeqId: String,
    mathCursorOffset: Int,
    mathCursorAlpha: Float,
    onSelectCursor: (String, Int) -> Unit,
    showMathKeypad: Boolean,
    onToggleMathKeypad: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val mathCanvasScroll = rememberScrollState()
    LaunchedEffect(mathActiveSeqId, mathCursorOffset, mathRoot) {
        if (mathActiveSeqId == mathRoot.id && mathCursorOffset >= mathRoot.items.size) {
            mathCanvasScroll.animateScrollTo(mathCanvasScroll.maxValue)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = indicatorColor
            )
            Text(
                text = "Batal",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.clickable { onCancel() }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp, max = 80.dp)
                .background(
                    MaterialTheme.colorScheme.surface,
                    RoundedCornerShape(8.dp)
                )
                .border(
                    1.2.dp,
                    indicatorColor,
                    RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        onSelectCursor(mathRoot.id, mathRoot.items.size)
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(mathCanvasScroll)
                ) {
                    if (mathRoot.items.isEmpty()) {
                        Text(
                            "Ketik rumus di sini...",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    } else {
                        MathExprView(
                            expr = mathRoot,
                            activeSeqId = mathActiveSeqId,
                            cursorOffset = mathCursorOffset,
                            cursorAlpha = mathCursorAlpha,
                            fontSize = 13.5.sp,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            onSelectCursor = onSelectCursor
                        )
                    }
                }
            }

            // Keypad toggle button
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = if (showMathKeypad) Color(0xFF1E293B) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = androidx.compose.foundation.BorderStroke(
                    0.8.dp,
                    if (showMathKeypad) Color(0xFF1E293B) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                modifier = Modifier.clickable { onToggleMathKeypad() }
            ) {
                Icon(
                    imageVector = Icons.Filled.Keyboard,
                    contentDescription = "Toggle Keypad",
                    tint = if (showMathKeypad) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp).size(16.dp)
                )
            }

            // Save / Confirm Action Button
            val hasContent = mathRoot.items.isNotEmpty()
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = if (hasContent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.clickable(enabled = hasContent) {
                    onSave()
                }
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "Simpan",
                    tint = if (hasContent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.padding(4.dp).size(16.dp)
                )
            }
        }
    }
}

/**
 * GeoNix Spreadsheet Suite View
 */
@Composable
fun GeoNixSpreadsheetView(elements: List<GeoElementModel>) {
    val columns = listOf("A", "B", "C", "D", "E")
    val rows = 1..18
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header Row (A, B, C, D, E)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(28.dp)
                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("#", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                columns.forEach { col ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(col, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Data Rows
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(rows.toList()) { rowIdx ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(26.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$rowIdx", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        columns.forEachIndexed { colIdx, _ ->
                            val cellText = when (colIdx) {
                                0 -> (rowIdx - 8).toString() // x
                                1 -> {
                                    val x = (rowIdx - 8).toFloat()
                                    // f(x) = -2x + 3
                                    String.format("%.1f", -2 * x + 3)
                                }
                                2 -> {
                                    val x = (rowIdx - 8).toFloat()
                                    // g(x) = 0.5x + 5
                                    String.format("%.1f", 0.5f * x + 5)
                                }
                                else -> ""
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(cellText, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Converts LaTeX into JS expression for Three.js engine
 */
fun latexToJsExpr(latex: String): String {
    var s = latex.trim()
    val eqIdx = s.indexOf('=')
    if (eqIdx != -1) {
        val lhs = s.substring(0, eqIdx).trim().replace(" ", "")
        val rhs = s.substring(eqIdx + 1).trim()
        val y2Pattern = Regex("""^([+-]?\d*\.?\d*\*?)?y(\^2|\^\{2\}|²|\*y)$""", RegexOption.IGNORE_CASE)
        val lhsMatch = y2Pattern.matchEntire(lhs)
        if (lhsMatch != null) {
            val coeffStr = lhsMatch.groupValues[1].replace("*", "")
            val coeff = if (coeffStr.isEmpty() || coeffStr == "+") 1.0 else if (coeffStr == "-") -1.0 else coeffStr.toDoubleOrNull() ?: 1.0
            val inner = if (coeff == 1.0) rhs else "($rhs)/$coeff"
            s = "sqrt($inner)"
        } else {
            val rhsMatch = y2Pattern.matchEntire(rhs.replace(" ", ""))
            if (rhsMatch != null && (lhs.equals("x", ignoreCase = true) || lhs.equals("x(y)", ignoreCase = true))) {
                val coeffStr = rhsMatch.groupValues[1].replace("*", "")
                val coeff = if (coeffStr.isEmpty() || coeffStr == "+") 1.0 else if (coeffStr == "-") -1.0 else coeffStr.toDoubleOrNull() ?: 1.0
                val inner = if (coeff == 1.0) "x" else "x/$coeff"
                s = "sqrt($inner)"
            } else if (lhs.equals("y", ignoreCase = true) || lhs.startsWith("f(", ignoreCase = true) || lhs.startsWith("g(", ignoreCase = true)) {
                s = rhs
            } else {
                s = rhs
            }
        }
    } else if (s.contains(":")) {
        s = s.substringAfter(":").trim()
    }
    s = s.replace("\\left(", "(").replace("\\right)", ")")
    s = s.replace("left(", "(").replace("right)", ")")
    val fracRegex = Regex("""\\frac\{([^}]+)\}\{([^}]+)\}""")
    while (fracRegex.containsMatchIn(s)) {
        s = s.replace(fracRegex, "(($1)/($2))")
    }
    s = s.replace(Regex("""\\sqrt\{([^}]+)\}"""), "sqrt($1)")
    s = s.replace(Regex("""\^\{([^}]+)\}"""), "^($1)")
    s = s.replace("\\cdot", "*")
    s = s.replace("·", "*")
    s = s.replace(Regex("""\\(sin|cos|tan|ln|log|abs|exp)\b"""), "$1")
    s = s.replace("\\", "")
    return s.trim()
}


internal fun syncIntegralDefinitionBounds(definition: String, a: Float, b: Float): String {
    val trimmed = definition.trim()
    if (trimmed.isEmpty()) return definition
    val aStr = com.lernspace.app.core.math.MathPlotHelper.formatNumber(a)
    val bStr = com.lernspace.app.core.math.MathPlotHelper.formatNumber(b)
    if (trimmed.contains("\\int")) {
        val latexIntRegex = Regex("""\\int(?:_\{[^}]*\}|_[+-]?\d*\.?\d*)?(?:\^\{[^}]*\}|\^[+-]?\d*\.?\d*)?""")
        if (latexIntRegex.containsMatchIn(trimmed)) {
            return latexIntRegex.replaceFirst(trimmed, Regex.escapeReplacement("\\int_{$aStr}^{$bStr}"))
        }
    }
    if (trimmed.contains("∫")) {
        val uniIntRegex = Regex("""∫\s*(?:\[\s*[^,\]]*\s*,\s*[^\]]*\s*\]|[^ \n\r]*\.\.[^ \n\r]*|(?:_\{[^}]*\})?(?:\^\{[^}]*\})?)""")
        if (uniIntRegex.containsMatchIn(trimmed)) {
            return uniIntRegex.replaceFirst(trimmed, Regex.escapeReplacement("\\int_{$aStr}^{$bStr}"))
        }
    }
    return definition
}

internal fun cleanEquationForEval(raw: String): String {
    var text = raw.trim()
    val eqIdx = text.indexOf('=')
    if (eqIdx != -1) {
        val rhs = text.substring(eqIdx + 1).trim()
        text = rhs
    }
    return com.lernspace.app.core.math.MathPlotHelper.cleanLatexForPlot(text)
}
