package com.lernspace.app.ui.workspace.document

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lernspace.app.ui.theme.*
import java.util.UUID


// ── RECURSIVE VISUAL RENDERER (GEOGEBRA MATH ENGINE) ─────────────────────────
@Composable
fun MathExprView(
    expr: MathExpr,
    activeSeqId: String,
    cursorOffset: Int,
    cursorAlpha: Float,
    fontSize: TextUnit = 24.sp,
    textColor: Color = LernspaceDark,
    onSelectCursor: (seqId: String, offset: Int) -> Unit
) {
    val fracFs = (fontSize.value * 0.82f).coerceAtLeast(16f).sp
    val scriptFs = (fontSize.value * 0.70f).coerceAtLeast(13f).sp
    val tinyFs = (fontSize.value * 0.58f).coerceAtLeast(12f).sp

    when (expr) {
        is MathExpr.Sequence -> {
            MathSequenceView(
                seq = expr,
                activeSeqId = activeSeqId,
                cursorOffset = cursorOffset,
                cursorAlpha = cursorAlpha,
                fontSize = fontSize,
                textColor = textColor,
                onSelectCursor = onSelectCursor
            )
        }
        is MathExpr.Atom -> {
            AtomView(expr = expr, fontSize = fontSize, textColor = textColor)
        }
        is MathExpr.Fraction -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .defaultMinSize(minWidth = 28.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                // Numerator
                Box(
                    modifier = Modifier.padding(bottom = 3.dp, start = 4.dp, end = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MathSequenceView(expr.num, activeSeqId, cursorOffset, cursorAlpha, fracFs, textColor, onSelectCursor)
                }
                // Fraction horizontal line
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minWidth = 28.dp)
                        .height(2.dp)
                        .background(textColor)
                )
                // Denominator
                Box(
                    modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MathSequenceView(expr.den, activeSeqId, cursorOffset, cursorAlpha, fracFs, textColor, onSelectCursor)
                }
            }
        }
        is MathExpr.Power -> {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.padding(horizontal = 1.dp)
            ) {
                // Base
                MathExprView(expr.base, activeSeqId, cursorOffset, cursorAlpha, fontSize, textColor, onSelectCursor)

                // Exponent
                Box(
                    modifier = Modifier
                        .align(Alignment.Top)
                        .offset(y = -(fontSize.value * 0.10f).dp)
                        .padding(start = 1.dp),
                    contentAlignment = Alignment.TopStart
                ) {
                    MathSequenceView(expr.exp, activeSeqId, cursorOffset, cursorAlpha, scriptFs, textColor, onSelectCursor)
                }
            }
        }
        is MathExpr.Subscript -> {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.padding(horizontal = 1.dp)
            ) {
                MathExprView(expr.base, activeSeqId, cursorOffset, cursorAlpha, fontSize, textColor, onSelectCursor)
                Box(
                    modifier = Modifier
                        .offset(y = (fontSize.value * 0.22f).dp)
                        .padding(start = 1.dp)
                ) {
                    MathSequenceView(expr.sub, activeSeqId, cursorOffset, cursorAlpha, scriptFs, textColor, onSelectCursor)
                }
            }
        }
        is MathExpr.SubSup -> {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.padding(horizontal = 1.dp)
            ) {
                MathExprView(expr.base, activeSeqId, cursorOffset, cursorAlpha, fontSize, textColor, onSelectCursor)
                Column(
                    horizontalAlignment = Alignment.Start,
                    modifier = Modifier.padding(start = 1.dp)
                ) {
                    Box(modifier = Modifier.offset(y = -(fontSize.value * 0.10f).dp)) {
                        MathSequenceView(expr.exp, activeSeqId, cursorOffset, cursorAlpha, scriptFs, textColor, onSelectCursor)
                    }
                    Box(modifier = Modifier.offset(y = (fontSize.value * 0.18f).dp)) {
                        MathSequenceView(expr.sub, activeSeqId, cursorOffset, cursorAlpha, scriptFs, textColor, onSelectCursor)
                    }
                }
            }
        }
        is MathExpr.Integral -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                val hasBounds = expr.isDefinite || expr.lower.items.isNotEmpty() || expr.upper.items.isNotEmpty() ||
                        activeSeqId == expr.lower.id || activeSeqId == expr.upper.id
                if (hasBounds) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(modifier = Modifier.padding(bottom = 2.dp), contentAlignment = Alignment.Center) {
                            MathSequenceView(expr.upper, activeSeqId, cursorOffset, cursorAlpha, tinyFs, textColor, onSelectCursor)
                        }
                        Text(
                            "∫",
                            fontSize = (fontSize.value * 2.2f).sp,
                            fontWeight = FontWeight.Normal,
                            fontFamily = FontFamily.Serif,
                            color = textColor,
                            textAlign = TextAlign.Center
                        )
                        Box(modifier = Modifier.padding(top = 2.dp), contentAlignment = Alignment.Center) {
                            MathSequenceView(expr.lower, activeSeqId, cursorOffset, cursorAlpha, tinyFs, textColor, onSelectCursor)
                        }
                    }
                } else {
                    Text(
                        "∫",
                        fontSize = (fontSize.value * 2.2f).sp,
                        fontWeight = FontWeight.Normal,
                        fontFamily = FontFamily.Serif,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )
                }
                MathSequenceView(expr.integrand, activeSeqId, cursorOffset, cursorAlpha, fontSize, textColor, onSelectCursor)
                Spacer(Modifier.width(4.dp))
                Text(
                    "d",
                    fontSize = fontSize,
                    fontStyle = FontStyle.Italic,
                    fontFamily = FontFamily.Serif,
                    color = textColor
                )
                MathSequenceView(expr.variable, activeSeqId, cursorOffset, cursorAlpha, fontSize, textColor, onSelectCursor)
            }
        }
        is MathExpr.Root -> {
            val radicalColor = textColor.copy(alpha = 0.9f)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                if (expr.degree != null) {
                    Box(modifier = Modifier.offset(x = 6.dp, y = -(fontSize.value * 0.35f).dp)) {
                        MathSequenceView(expr.degree, activeSeqId, cursorOffset, cursorAlpha, tinyFs, textColor, onSelectCursor)
                    }
                }
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.drawBehind {
                            val strokeW = 1.8.dp.toPx()
                            val armW = fontSize.value.dp.toPx() * 0.35f
                            val diagW = fontSize.value.dp.toPx() * 0.7f
                            drawLine(
                                color = radicalColor,
                                start = Offset(strokeW, size.height * 0.58f),
                                end = Offset(armW, size.height - strokeW),
                                strokeWidth = strokeW
                            )
                            drawLine(
                                color = radicalColor,
                                start = Offset(armW, size.height - strokeW),
                                end = Offset(diagW, strokeW),
                                strokeWidth = strokeW
                            )
                            drawLine(
                                color = radicalColor,
                                start = Offset(diagW, strokeW),
                                end = Offset(size.width, strokeW),
                                strokeWidth = strokeW
                            )
                        }
                    ) {
                        Spacer(Modifier.width(fontSize.value.dp * 0.75f))
                        Box(modifier = Modifier.padding(top = 5.dp, end = 3.dp, bottom = 2.dp)) {
                            MathSequenceView(expr.radicand, activeSeqId, cursorOffset, cursorAlpha, fontSize, textColor, onSelectCursor)
                        }
                    }
                }
            }
        }
        is MathExpr.Summation -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MathSequenceView(expr.upper, activeSeqId, cursorOffset, cursorAlpha, tinyFs, textColor, onSelectCursor)
                    Text("∑", fontSize = (fontSize.value * 1.6f).sp, color = textColor, textAlign = TextAlign.Center)
                    MathSequenceView(expr.lower, activeSeqId, cursorOffset, cursorAlpha, tinyFs, textColor, onSelectCursor)
                }
                MathSequenceView(expr.body, activeSeqId, cursorOffset, cursorAlpha, fontSize, textColor, onSelectCursor)
            }
        }
        is MathExpr.Limit -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("lim", fontSize = fontSize, fontWeight = FontWeight.SemiBold, color = textColor)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        MathSequenceView(expr.variable, activeSeqId, cursorOffset, cursorAlpha, tinyFs, textColor, onSelectCursor)
                        Text("→", fontSize = tinyFs, color = textColor)
                        MathSequenceView(expr.target, activeSeqId, cursorOffset, cursorAlpha, tinyFs, textColor, onSelectCursor)
                    }
                }
                MathSequenceView(expr.body, activeSeqId, cursorOffset, cursorAlpha, fontSize, textColor, onSelectCursor)
            }
        }
        is MathExpr.Parens -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(expr.left, fontSize = (fontSize.value * 1.4f).sp, fontWeight = FontWeight.Light, color = textColor)
                MathSequenceView(expr.body, activeSeqId, cursorOffset, cursorAlpha, fontSize, textColor, onSelectCursor)
                Text(expr.right, fontSize = (fontSize.value * 1.4f).sp, fontWeight = FontWeight.Light, color = textColor)
            }
        }
    }
}

// ── HORIZONTAL SEQUENCE COMPOSABLE WITH INTER-CHARACTER BLINKING CURSOR ──────
@Composable
fun MathSequenceView(
    seq: MathExpr.Sequence,
    activeSeqId: String,
    cursorOffset: Int,
    cursorAlpha: Float,
    fontSize: TextUnit,
    textColor: Color = LernspaceDark,
    onSelectCursor: (seqId: String, offset: Int) -> Unit
) {
    val isActive = seq.id == activeSeqId

    if (seq.items.isEmpty()) {
        // Empty placeholder block
        MathEmptySlot(
            isActive = isActive,
            cursorAlpha = cursorAlpha,
            size = fontSize.value.dp,
            cursorColor = textColor,
            onClick = { onSelectCursor(seq.id, 0) }
        )
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                onSelectCursor(seq.id, seq.items.size)
            }
        ) {
            seq.items.forEachIndexed { index, item ->
                // Blinking cursor before item
                if (isActive && cursorOffset == index) {
                    BlinkingCursor(cursorAlpha = cursorAlpha, fontSize = fontSize, color = textColor)
                }

                Box(
                    modifier = Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        onSelectCursor(seq.id, index + 1)
                    }
                ) {
                    MathExprView(
                        expr = item,
                        activeSeqId = activeSeqId,
                        cursorOffset = cursorOffset,
                        cursorAlpha = cursorAlpha,
                        fontSize = fontSize,
                        textColor = textColor,
                        onSelectCursor = onSelectCursor
                    )
                }
            }

            // Blinking cursor after last item
            if (isActive && cursorOffset >= seq.items.size) {
                BlinkingCursor(cursorAlpha = cursorAlpha, fontSize = fontSize, color = textColor)
            }
        }
    }
}

// ── CLEAN TYPOGRAPHY ATOM VIEW (NO ARTIFICIAL BACKGROUND/BORDERS) ─────────────
@Composable
fun AtomView(expr: MathExpr.Atom, fontSize: TextUnit, textColor: Color = LernspaceDark) {
    val text = expr.text
    val isSingleLetter = text.length == 1 && text.first().isLetter()
    val isBinaryOp = text in setOf("+", "-", "×", "÷", "=", "≠", "<", ">", "≤", "≥", "≈", "·", "→")
    val hPad = if (isBinaryOp) 3.dp else 0.dp
    Box(modifier = Modifier.padding(horizontal = hPad)) {
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = FontWeight.Normal,
            fontFamily = FontFamily.Serif,
            fontStyle = if (isSingleLetter) FontStyle.Italic else FontStyle.Normal,
            color = textColor
        )
    }
}

// ── BLINKING CURSOR BAR ───────────────────────────────────────────────────────
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BlinkingCursor(cursorAlpha: Float, fontSize: TextUnit, color: Color = LernspaceDark) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    LaunchedEffect(bringIntoViewRequester) {
        bringIntoViewRequester.bringIntoView()
    }
    Box(
        modifier = Modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .width(2.dp)
            .height((fontSize.value * 1.05f).dp)
            .background(color.copy(alpha = cursorAlpha))
    )
}

// ── GEOGEBRA-STYLE EMPTY PLACEHOLDER SLOT (NEUTRAL SHADING) ───────────────────
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MathEmptySlot(
    isActive: Boolean,
    cursorAlpha: Float,
    size: Dp,
    cursorColor: Color = LernspaceDark,
    onClick: () -> Unit
) {
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    if (isActive) {
        LaunchedEffect(bringIntoViewRequester) {
            bringIntoViewRequester.bringIntoView()
        }
    }
    val slotBg = if (isActive) Color(0xFFDBEAFE) else Color(0xFFF3F4F6)
    val slotBorder = if (isActive) Color(0xFF2563EB) else Color(0xFF9CA3AF).copy(alpha = 0.7f)

    val slotW = (size.value * 0.95f).dp.coerceIn(18.dp, 28.dp)
    val slotH = (size.value * 1.15f).dp.coerceIn(20.dp, 30.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .then(if (isActive) Modifier.bringIntoViewRequester(bringIntoViewRequester) else Modifier)
            .width(slotW)
            .height(slotH)
            .clip(RoundedCornerShape(3.dp))
            .background(slotBg)
            .border(width = if (isActive) 1.5.dp else 0.dp, color = slotBorder, shape = RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
    ) {
        if (isActive) {
            Box(
                modifier = Modifier
                    .width(1.8.dp)
                    .height(slotH * 0.7f)
                    .background(cursorColor.copy(alpha = cursorAlpha))
            )
        }
    }
}

// ── REUSABLE KEYBOARD KEY ─────────────────────────────────────────────────────
@Composable
fun GeoGebraKey(
    text: String,
    modifier: Modifier = Modifier,
    isSpecial: Boolean = false,
    isAction: Boolean = false,
    isNav: Boolean = false,
    isPrimary: Boolean = false,
    onClick: () -> Unit
) {
    val bgColor = when {
        isPrimary -> AccentBlue
        isAction -> Color(0xFFEF4444).copy(alpha = 0.12f)
        isSpecial || isNav -> LernspaceSurfaceLow
        else -> LernspaceSurfaceCard
    }
    val contentColor = when {
        isPrimary -> Color.White
        isAction -> Color(0xFFEF4444)
        else -> LernspaceDark
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, if (isPrimary) AccentBlue else LernspaceBorder),
        shadowElevation = if (isSpecial || isNav || isPrimary) 0.dp else 1.dp,
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                fontSize = if (text.length > 3) 12.sp else 15.sp,
                fontWeight = if (isSpecial || isNav || isAction || isPrimary) FontWeight.Bold else FontWeight.SemiBold,
                fontFamily = if (text.length == 1 && text.first().isLetter()) FontFamily.Serif else FontFamily.Default,
                fontStyle = if (text.length == 1 && text.first().isLetter()) FontStyle.Italic else FontStyle.Normal,
                color = contentColor,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ── KEYPAD TAB 123 (GEOGEBRA 2-ZONE KEYBOARD) ────────────────────────────────
@Composable
fun GeoGebraKeypad123(
    onChar: (String) -> Unit,
    onStructure: (() -> MathExpr) -> Unit,
    onFraction: () -> Unit,
    onPower: () -> Unit,
    onPowerSquare: () -> Unit,
    onBackspace: () -> Unit,
    onNavLeft: () -> Unit,
    onNavRight: () -> Unit,
    onEnter: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Row 1: x, y, z, π | spacer 0.2 | 7, 8, 9, ×, ÷
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            GeoGebraKey("x", Modifier.weight(1f), isSpecial = true) { onChar("x") }
            GeoGebraKey("y", Modifier.weight(1f), isSpecial = true) { onChar("y") }
            GeoGebraKey("z", Modifier.weight(1f), isSpecial = true) { onChar("z") }
            GeoGebraKey("π", Modifier.weight(1f), isSpecial = true) { onChar("π") }
            Spacer(Modifier.weight(0.2f))
            GeoGebraKey("7", Modifier.weight(1f)) { onChar("7") }
            GeoGebraKey("8", Modifier.weight(1f)) { onChar("8") }
            GeoGebraKey("9", Modifier.weight(1f)) { onChar("9") }
            GeoGebraKey("×", Modifier.weight(1f), isSpecial = true) { onChar("·") }
            GeoGebraKey("÷", Modifier.weight(1f), isSpecial = true) { onFraction() }
        }

        // Row 2: x², xⁿ, √x, e | spacer 0.2 | 4, 5, 6, +, -
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            GeoGebraKey("x²", Modifier.weight(1f), isSpecial = true) { onPowerSquare() }
            GeoGebraKey("xⁿ", Modifier.weight(1f), isSpecial = true) { onPower() }
            GeoGebraKey("√x", Modifier.weight(1f), isSpecial = true) {
                onStructure { MathExpr.Root(null, MathExpr.Sequence()) }
            }
            GeoGebraKey("e", Modifier.weight(1f), isSpecial = true) { onChar("e") }
            Spacer(Modifier.weight(0.2f))
            GeoGebraKey("4", Modifier.weight(1f)) { onChar("4") }
            GeoGebraKey("5", Modifier.weight(1f)) { onChar("5") }
            GeoGebraKey("6", Modifier.weight(1f)) { onChar("6") }
            GeoGebraKey("+", Modifier.weight(1f), isSpecial = true) { onChar("+") }
            GeoGebraKey("-", Modifier.weight(1f), isSpecial = true) { onChar("-") }
        }

        // Row 3: <, >, ≤, ≥ | spacer 0.2 | 1, 2, 3, =, ⌫
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            GeoGebraKey("<", Modifier.weight(1f), isSpecial = true) { onChar("<") }
            GeoGebraKey(">", Modifier.weight(1f), isSpecial = true) { onChar(">") }
            GeoGebraKey("≤", Modifier.weight(1f), isSpecial = true) { onChar("≤") }
            GeoGebraKey("≥", Modifier.weight(1f), isSpecial = true) { onChar("≥") }
            Spacer(Modifier.weight(0.2f))
            GeoGebraKey("1", Modifier.weight(1f)) { onChar("1") }
            GeoGebraKey("2", Modifier.weight(1f)) { onChar("2") }
            GeoGebraKey("3", Modifier.weight(1f)) { onChar("3") }
            GeoGebraKey("=", Modifier.weight(1f), isSpecial = true) { onChar("=") }
            GeoGebraKey("⌫", Modifier.weight(1f), isNav = true) { onBackspace() }
        }

        // Row 4: (, ), |x|, , | spacer 0.2 | 0, ., ◀, ▶, ↵
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            GeoGebraKey("(", Modifier.weight(1f), isSpecial = true) { onChar("(") }
            GeoGebraKey(")", Modifier.weight(1f), isSpecial = true) { onChar(")") }
            GeoGebraKey("|x|", Modifier.weight(1f), isSpecial = true) {
                onStructure { MathExpr.Parens(MathExpr.Sequence(), "|", "|") }
            }
            GeoGebraKey(",", Modifier.weight(1f), isSpecial = true) { onChar(",") }
            Spacer(Modifier.weight(0.2f))
            GeoGebraKey("0", Modifier.weight(1f)) { onChar("0") }
            GeoGebraKey(".", Modifier.weight(1f)) { onChar(".") }
            GeoGebraKey("◀", Modifier.weight(1f), isNav = true) { onNavLeft() }
            GeoGebraKey("▶", Modifier.weight(1f), isNav = true) { onNavRight() }
            GeoGebraKey("↵", Modifier.weight(1f), isPrimary = true) { onEnter() }
        }
    }
}

// ── KEYPAD TAB f(x) (FUNCTIONS & CALCULUS) ───────────────────────────────────
@Composable
fun GeoGebraKeypadFunctions(
    onChar: (String) -> Unit,
    onFunction: (String) -> Unit,
    onDerivative: () -> Unit,
    onStructure: (() -> MathExpr) -> Unit,
    onFraction: () -> Unit,
    onBackspace: () -> Unit,
    onNavLeft: () -> Unit,
    onNavRight: () -> Unit,
    onEnter: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Row 1: sin, cos, tan, ln, log | spacer 0.2 | 7, 8, 9, ⌫
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            GeoGebraKey("sin", Modifier.weight(1f), isSpecial = true) { onFunction("sin") }
            GeoGebraKey("cos", Modifier.weight(1f), isSpecial = true) { onFunction("cos") }
            GeoGebraKey("tan", Modifier.weight(1f), isSpecial = true) { onFunction("tan") }
            GeoGebraKey("ln", Modifier.weight(1f), isSpecial = true) { onFunction("ln") }
            GeoGebraKey("log", Modifier.weight(1f), isSpecial = true) { onFunction("log") }
            Spacer(Modifier.weight(0.2f))
            GeoGebraKey("7", Modifier.weight(1f)) { onChar("7") }
            GeoGebraKey("8", Modifier.weight(1f)) { onChar("8") }
            GeoGebraKey("9", Modifier.weight(1f)) { onChar("9") }
            GeoGebraKey("⌫", Modifier.weight(1f), isNav = true) { onBackspace() }
        }

        // Row 2: sin⁻¹, cos⁻¹, tan⁻¹, eˣ, 10ˣ | spacer 0.2 | 4, 5, 6, ×
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            GeoGebraKey("sin⁻¹", Modifier.weight(1f), isSpecial = true) { onFunction("arcsin") }
            GeoGebraKey("cos⁻¹", Modifier.weight(1f), isSpecial = true) { onFunction("arccos") }
            GeoGebraKey("tan⁻¹", Modifier.weight(1f), isSpecial = true) { onFunction("arctan") }
            GeoGebraKey("eˣ", Modifier.weight(1f), isSpecial = true) {
                onStructure { MathExpr.Power(MathExpr.Atom("e"), MathExpr.Sequence()) }
            }
            GeoGebraKey("10ˣ", Modifier.weight(1f), isSpecial = true) {
                onStructure { MathExpr.Power(MathExpr.Atom("10"), MathExpr.Sequence()) }
            }
            Spacer(Modifier.weight(0.2f))
            GeoGebraKey("4", Modifier.weight(1f)) { onChar("4") }
            GeoGebraKey("5", Modifier.weight(1f)) { onChar("5") }
            GeoGebraKey("6", Modifier.weight(1f)) { onChar("6") }
            GeoGebraKey("×", Modifier.weight(1f), isSpecial = true) { onChar("·") }
        }

        // Row 3: ∫ₐᵇ, ∫, d/dx, ∑, lim | spacer 0.2 | 1, 2, 3, -
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            GeoGebraKey("∫ₐᵇ", Modifier.weight(1f), isSpecial = true) {
                onStructure { MathExpr.Integral(MathExpr.Sequence(), MathExpr.Sequence(), MathExpr.Sequence(), MathExpr.Sequence(listOf(MathExpr.Atom("x"))), isDefinite = true) }
            }
            GeoGebraKey("∫", Modifier.weight(1f), isSpecial = true) {
                onStructure { MathExpr.Integral(MathExpr.Sequence(), MathExpr.Sequence(), MathExpr.Sequence(), MathExpr.Sequence(listOf(MathExpr.Atom("x"))), isDefinite = false) }
            }
            GeoGebraKey("d/dx", Modifier.weight(1f), isSpecial = true) {
                onDerivative()
            }
            GeoGebraKey("∑", Modifier.weight(1f), isSpecial = true) {
                onStructure { MathExpr.Summation(MathExpr.Sequence(), MathExpr.Sequence(), MathExpr.Sequence()) }
            }
            GeoGebraKey("lim", Modifier.weight(1f), isSpecial = true) {
                onStructure { MathExpr.Limit(MathExpr.Sequence(listOf(MathExpr.Atom("x"))), MathExpr.Sequence(), MathExpr.Sequence()) }
            }
            Spacer(Modifier.weight(0.2f))
            GeoGebraKey("1", Modifier.weight(1f)) { onChar("1") }
            GeoGebraKey("2", Modifier.weight(1f)) { onChar("2") }
            GeoGebraKey("3", Modifier.weight(1f)) { onChar("3") }
            GeoGebraKey("-", Modifier.weight(1f), isSpecial = true) { onChar("-") }
        }

        // Row 4: ≠, ≈, ∞, →, xₙ | spacer 0.2 | 0, ., ◀, ▶, ↵
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            GeoGebraKey("≠", Modifier.weight(1f), isSpecial = true) { onChar("≠") }
            GeoGebraKey("≈", Modifier.weight(1f), isSpecial = true) { onChar("≈") }
            GeoGebraKey("∞", Modifier.weight(1f), isSpecial = true) { onChar("∞") }
            GeoGebraKey("→", Modifier.weight(1f), isSpecial = true) { onChar("→") }
            GeoGebraKey("xₙ", Modifier.weight(1f), isSpecial = true) {
                onStructure { MathExpr.Subscript(MathExpr.Atom("x"), MathExpr.Sequence()) }
            }
            Spacer(Modifier.weight(0.2f))
            GeoGebraKey("0", Modifier.weight(1f)) { onChar("0") }
            GeoGebraKey("◀", Modifier.weight(1f), isNav = true) { onNavLeft() }
            GeoGebraKey("▶", Modifier.weight(1f), isNav = true) { onNavRight() }
            GeoGebraKey("↵", Modifier.weight(1f), isPrimary = true) { onEnter() }
        }
    }
}

// ── KEYPAD TAB abc (ALPHABET KEYBOARD) ───────────────────────────────────────
@Composable
fun GeoGebraKeypadAbc(
    onChar: (String) -> Unit,
    onBackspace: () -> Unit,
    onNavLeft: () -> Unit,
    onNavRight: () -> Unit,
    onEnter: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // QWERTY Row 1: q w e r t y u i o p
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p").forEach { letter ->
                GeoGebraKey(letter, Modifier.weight(1f)) { onChar(letter) }
            }
        }

        // QWERTY Row 2: a s d f g h j k l ⌫
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            listOf("a", "s", "d", "f", "g", "h", "j", "k", "l").forEach { letter ->
                GeoGebraKey(letter, Modifier.weight(1f)) { onChar(letter) }
            }
            GeoGebraKey("⌫", Modifier.weight(1.2f), isNav = true) { onBackspace() }
        }

        // QWERTY Row 3: z x c v b n m , ◀ ▶
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            listOf("z", "x", "c", "v", "b", "n", "m", ",").forEach { letter ->
                GeoGebraKey(letter, Modifier.weight(1f)) { onChar(letter) }
            }
            GeoGebraKey("◀", Modifier.weight(1.1f), isNav = true) { onNavLeft() }
            GeoGebraKey("▶", Modifier.weight(1.1f), isNav = true) { onNavRight() }
        }

        // QWERTY Row 4: Space bar, =, ↵
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            GeoGebraKey("spasi", Modifier.weight(4.5f), isSpecial = true) { onChar(" ") }
            GeoGebraKey("=", Modifier.weight(1.5f), isSpecial = true) { onChar(" = ") }
            GeoGebraKey("↵", Modifier.weight(2f), isPrimary = true) { onEnter() }
        }
    }
}

// ── KEYPAD TAB αβγ (GREEK SYMBOLS) ───────────────────────────────────────────
@Composable
fun GeoGebraKeypadGreek(
    onChar: (String) -> Unit,
    onBackspace: () -> Unit,
    onNavLeft: () -> Unit,
    onNavRight: () -> Unit,
    onEnter: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Row 1
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            listOf("α" to "\\alpha ", "β" to "\\beta ", "γ" to "\\gamma ", "δ" to "\\delta ", "ε" to "\\epsilon ", "θ" to "\\theta ").forEach { (sym, lat) ->
                GeoGebraKey(sym, Modifier.weight(1f), isSpecial = true) { onChar(lat) }
            }
            GeoGebraKey("⌫", Modifier.weight(1.2f), isNav = true) { onBackspace() }
        }

        // Row 2
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            listOf("λ" to "\\lambda ", "μ" to "\\mu ", "π" to "\\pi ", "ρ" to "\\rho ", "σ" to "\\sigma ", "τ" to "\\tau ").forEach { (sym, lat) ->
                GeoGebraKey(sym, Modifier.weight(1f), isSpecial = true) { onChar(lat) }
            }
            GeoGebraKey("◀", Modifier.weight(1.2f), isNav = true) { onNavLeft() }
        }

        // Row 3
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            listOf("φ" to "\\phi ", "ψ" to "\\psi ", "ω" to "\\omega ", "Δ" to "\\Delta ", "Ω" to "\\Omega ", "Γ" to "\\Gamma ").forEach { (sym, lat) ->
                GeoGebraKey(sym, Modifier.weight(1f), isSpecial = true) { onChar(lat) }
            }
            GeoGebraKey("▶", Modifier.weight(1.2f), isNav = true) { onNavRight() }
        }

        // Row 4
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            listOf("∞" to "\\infty ", "∂" to "\\partial ", "∇" to "\\nabla ", "±" to "\\pm ", "·" to "\\cdot ").forEach { (sym, lat) ->
                GeoGebraKey(sym, Modifier.weight(1f), isSpecial = true) { onChar(lat) }
            }
            GeoGebraKey("↵", Modifier.weight(2f), isPrimary = true) { onEnter() }
        }
    }
}

// ── GeoNix Keypad Composables ──
@Composable
fun GeoNixKeypad123(
    onChar: (String) -> Unit,
    onStructure: (() -> MathExpr) -> Unit,
    onFraction: () -> Unit,
    onPower: () -> Unit,
    onPowerSquare: () -> Unit,
    onBackspace: () -> Unit,
    onNavLeft: () -> Unit,
    onNavRight: () -> Unit,
    onEnter: () -> Unit
) = GeoGebraKeypad123(onChar, onStructure, onFraction, onPower, onPowerSquare, onBackspace, onNavLeft, onNavRight, onEnter)

@Composable
fun GeoNixKeypadFunctions(
    onChar: (String) -> Unit,
    onFunction: (String) -> Unit,
    onDerivative: () -> Unit,
    onStructure: (() -> MathExpr) -> Unit,
    onFraction: () -> Unit,
    onBackspace: () -> Unit,
    onNavLeft: () -> Unit,
    onNavRight: () -> Unit,
    onEnter: () -> Unit
) = GeoGebraKeypadFunctions(onChar, onFunction, onDerivative, onStructure, onFraction, onBackspace, onNavLeft, onNavRight, onEnter)

@Composable
fun GeoNixKeypadAbc(
    onChar: (String) -> Unit,
    onBackspace: () -> Unit,
    onNavLeft: () -> Unit,
    onNavRight: () -> Unit,
    onEnter: () -> Unit
) = GeoGebraKeypadAbc(onChar, onBackspace, onNavLeft, onNavRight, onEnter)

@Composable
fun GeoNixKeypadGreek(
    onChar: (String) -> Unit,
    onBackspace: () -> Unit,
    onNavLeft: () -> Unit,
    onNavRight: () -> Unit,
    onEnter: () -> Unit
) = GeoGebraKeypadGreek(onChar, onBackspace, onNavLeft, onNavRight, onEnter)
