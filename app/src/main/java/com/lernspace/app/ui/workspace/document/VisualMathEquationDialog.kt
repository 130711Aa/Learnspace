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


// ── MAIN DIALOG ───────────────────────────────────────────────────────────────
@Composable
fun VisualMathEquationDialog(
    initialEquation: String = "",
    onDismiss: () -> Unit,
    onInsertEquation: (latex: String) -> Unit
) {
    // Equation tree state (root is a MathSequence)
    var root by remember { mutableStateOf(latexToMathExpr(initialEquation)) }

    // Active focused sequence and character/item offset within that sequence
    var activeSeqId by remember { mutableStateOf(root.id) }
    var cursorOffset by remember { mutableIntStateOf(root.items.size) }

    // Undo / Redo history stacks
    val undoStack = remember { mutableStateListOf<EditorSnapshot>() }
    val redoStack = remember { mutableStateListOf<EditorSnapshot>() }

    fun saveSnapshot() {
        if (undoStack.size >= 50) {
            undoStack.removeAt(0)
        }
        undoStack.add(EditorSnapshot(root, activeSeqId, cursorOffset))
        redoStack.clear()
    }

    fun handleUndo() {
        if (undoStack.isEmpty()) return
        val previous = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(EditorSnapshot(root, activeSeqId, cursorOffset))
        root = previous.root
        if (findSequence(previous.root, previous.activeSeqId) != null) {
            activeSeqId = previous.activeSeqId
            cursorOffset = previous.cursorOffset
        } else {
            activeSeqId = previous.root.id
            cursorOffset = previous.root.items.size
        }
    }

    fun handleRedo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(EditorSnapshot(root, activeSeqId, cursorOffset))
        root = next.root
        if (findSequence(next.root, next.activeSeqId) != null) {
            activeSeqId = next.activeSeqId
            cursorOffset = next.cursorOffset
        } else {
            activeSeqId = next.root.id
            cursorOffset = next.root.items.size
        }
    }

    // Current active keyboard tab (0=123, 1=f(x), 2=abc, 3=αβγ)
    var keyboardTab by remember { mutableIntStateOf(0) }

    // Hardware keyboard focus requester
    val focusRequester = remember { FocusRequester() }

    // Blinking cursor animation
    val infiniteTransition = rememberInfiniteTransition(label = "cursorAnim")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )

    // ── SMART INPUT & STRUCTURE EXPANSION (GEOGEBRA RETEX CONTROLLER) ──

    fun insertText(char: String) {
        saveSnapshot()
        if (char == "/" || char == " / ") {
            // Intercept fraction
            val currentSeq = findSequence(root, activeSeqId) ?: return
            val items = currentSeq.items.toMutableList()

            if (cursorOffset > 0) {
                val lastIdx = cursorOffset - 1
                val lastItem = items[lastIdx]

                if (lastItem is MathExpr.Parens) {
                    val numSeq = lastItem.body
                    val frac = MathExpr.Fraction(num = numSeq, den = MathExpr.Sequence(emptyList()))
                    items[lastIdx] = frac
                    root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
                    activeSeqId = frac.den.id
                    cursorOffset = 0
                    return
                }

                // Scan backward for alphanumeric token (e.g. 2x, 15, x)
                var startIdx = lastIdx
                while (startIdx >= 0) {
                    val itm = items[startIdx]
                    if (itm is MathExpr.Atom && itm.text.all { it.isLetterOrDigit() || it == '.' }) {
                        startIdx--
                    } else {
                        break
                    }
                }
                val stolenStart = startIdx + 1
                if (stolenStart <= lastIdx) {
                    val stolenList = items.subList(stolenStart, lastIdx + 1).toList()
                    val numSeq = MathExpr.Sequence(stolenList)
                    val frac = MathExpr.Fraction(num = numSeq, den = MathExpr.Sequence(emptyList()))
                    val newItems = items.toMutableList()
                    for (k in lastIdx downTo stolenStart) {
                        newItems.removeAt(k)
                    }
                    newItems.add(stolenStart, frac)
                    root = replaceSequence(root, activeSeqId, currentSeq.copy(items = newItems)) as MathExpr.Sequence
                    activeSeqId = frac.den.id
                    cursorOffset = 0
                    return
                }
            }

            val frac = MathExpr.Fraction(num = MathExpr.Sequence(emptyList()), den = MathExpr.Sequence(emptyList()))
            items.add(cursorOffset, frac)
            root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
            activeSeqId = frac.num.id
            cursorOffset = 0
            return
        }

        if (char == "^") {
            // Intercept power
            val currentSeq = findSequence(root, activeSeqId) ?: return
            val items = currentSeq.items.toMutableList()

            if (cursorOffset > 0) {
                val lastIdx = cursorOffset - 1
                val lastItem = items[lastIdx]
                val pow = MathExpr.Power(base = lastItem, exp = MathExpr.Sequence(emptyList()))
                items[lastIdx] = pow
                root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
                activeSeqId = pow.exp.id
                cursorOffset = 0
                return
            }

            val pow = MathExpr.Power(base = MathExpr.Sequence(emptyList()), exp = MathExpr.Sequence(emptyList()))
            items.add(cursorOffset, pow)
            root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
            activeSeqId = pow.exp.id
            cursorOffset = 0
            return
        }

        // Regular character input: add Atom at cursorOffset
        val currentSeq = findSequence(root, activeSeqId) ?: return
        val items = currentSeq.items.toMutableList()

        val newAtom = MathExpr.Atom(char)
        items.add(cursorOffset, newAtom)
        root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
        cursorOffset++
    }

    fun interceptPowerSquare() {
        saveSnapshot()
        val currentSeq = findSequence(root, activeSeqId) ?: return
        val items = currentSeq.items.toMutableList()

        if (cursorOffset > 0) {
            val lastIdx = cursorOffset - 1
            val lastItem = items[lastIdx]
            val pow = MathExpr.Power(base = lastItem, exp = MathExpr.Sequence(listOf(MathExpr.Atom("2"))))
            items[lastIdx] = pow
            root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
            cursorOffset = lastIdx + 1
            return
        }

        val pow = MathExpr.Power(base = MathExpr.Atom("x"), exp = MathExpr.Sequence(listOf(MathExpr.Atom("2"))))
        items.add(cursorOffset, pow)
        root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
        cursorOffset = 1
    }

    fun insertFunctionWithParens(funcName: String) {
        saveSnapshot()
        val currentSeq = findSequence(root, activeSeqId) ?: return
        val items = currentSeq.items.toMutableList()
        val fnAtom = MathExpr.Atom(funcName)
        val parens = MathExpr.Parens(body = MathExpr.Sequence(emptyList()))
        items.add(cursorOffset, fnAtom)
        items.add(cursorOffset + 1, parens)
        root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
        activeSeqId = parens.body.id
        cursorOffset = 0
    }

    fun insertDerivativeWithParens() {
        saveSnapshot()
        val currentSeq = findSequence(root, activeSeqId) ?: return
        val items = currentSeq.items.toMutableList()
        val ddx = MathExpr.Fraction(
            num = MathExpr.Sequence(listOf(MathExpr.Atom("d"))),
            den = MathExpr.Sequence(listOf(MathExpr.Atom("d"), MathExpr.Atom("x")))
        )
        val parens = MathExpr.Parens(body = MathExpr.Sequence(emptyList()))
        items.add(cursorOffset, ddx)
        items.add(cursorOffset + 1, parens)
        root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
        activeSeqId = parens.body.id
        cursorOffset = 0
    }

    fun insertStructure(builder: () -> MathExpr) {
        saveSnapshot()
        val template = builder()
        if (template is MathExpr.Fraction) {
            insertText("/")
            return
        }
        if (template is MathExpr.Power) {
            insertText("^")
            return
        }

        val currentSeq = findSequence(root, activeSeqId) ?: return
        val items = currentSeq.items.toMutableList()

        when (template) {
            is MathExpr.Root -> {
                items.add(cursorOffset, template)
                root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
                activeSeqId = template.degree?.id ?: template.radicand.id
                cursorOffset = 0
            }
            is MathExpr.Parens -> {
                items.add(cursorOffset, template)
                root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
                activeSeqId = template.body.id
                cursorOffset = 0
            }
            is MathExpr.Integral -> {
                items.add(cursorOffset, template)
                root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
                activeSeqId = if (template.upper.items.isEmpty()) template.upper.id else template.integrand.id
                cursorOffset = 0
            }
            else -> {
                items.add(cursorOffset, template)
                root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
                cursorOffset++
            }
        }
    }

    // ── RECURSIVE GEOGEBRA-STYLE NAVIGATION ──

    fun handleNavLeft() {
        val currentSeq = findSequence(root, activeSeqId) ?: return
        if (cursorOffset > 0) {
            val prevItem = currentSeq.items[cursorOffset - 1]
            when (prevItem) {
                is MathExpr.Fraction -> {
                    activeSeqId = prevItem.den.id
                    cursorOffset = prevItem.den.items.size
                }
                is MathExpr.Power -> {
                    activeSeqId = prevItem.exp.id
                    cursorOffset = prevItem.exp.items.size
                }
                is MathExpr.Root -> {
                    activeSeqId = prevItem.radicand.id
                    cursorOffset = prevItem.radicand.items.size
                }
                is MathExpr.Integral -> {
                    activeSeqId = prevItem.variable.id
                    cursorOffset = prevItem.variable.items.size
                }
                is MathExpr.Parens -> {
                    activeSeqId = prevItem.body.id
                    cursorOffset = prevItem.body.items.size
                }
                else -> {
                    cursorOffset--
                }
            }
        } else {
            // At beginning of sequence, climb up out of container
            val info = findContainerInfo(root, activeSeqId)
            if (info != null) {
                when (info.container) {
                    is MathExpr.Power -> {
                        activeSeqId = info.parentSeq.id
                        cursorOffset = info.indexInParentSeq
                    }
                    is MathExpr.Fraction -> {
                        if (activeSeqId == info.container.den.id) {
                            activeSeqId = info.container.num.id
                            cursorOffset = info.container.num.items.size
                        } else {
                            activeSeqId = info.parentSeq.id
                            cursorOffset = info.indexInParentSeq
                        }
                    }
                    is MathExpr.Integral -> {
                        if (activeSeqId == info.container.variable.id) {
                            activeSeqId = info.container.integrand.id
                            cursorOffset = info.container.integrand.items.size
                        } else if (activeSeqId == info.container.integrand.id) {
                            activeSeqId = info.container.lower.id
                            cursorOffset = info.container.lower.items.size
                        } else if (activeSeqId == info.container.lower.id) {
                            activeSeqId = info.container.upper.id
                            cursorOffset = info.container.upper.items.size
                        } else {
                            activeSeqId = info.parentSeq.id
                            cursorOffset = info.indexInParentSeq
                        }
                    }
                    is MathExpr.Root -> {
                        if (info.container.degree != null && activeSeqId == info.container.radicand.id) {
                            activeSeqId = info.container.degree.id
                            cursorOffset = info.container.degree.items.size
                        } else {
                            activeSeqId = info.parentSeq.id
                            cursorOffset = info.indexInParentSeq
                        }
                    }
                    is MathExpr.Parens -> {
                        activeSeqId = info.parentSeq.id
                        cursorOffset = info.indexInParentSeq
                    }
                    else -> {
                        activeSeqId = info.parentSeq.id
                        cursorOffset = info.indexInParentSeq
                    }
                }
            }
        }
    }

    fun handleNavRight() {
        val currentSeq = findSequence(root, activeSeqId) ?: return
        if (cursorOffset < currentSeq.items.size) {
            val nextItem = currentSeq.items[cursorOffset]
            when (nextItem) {
                is MathExpr.Fraction -> {
                    activeSeqId = nextItem.num.id
                    cursorOffset = 0
                }
                is MathExpr.Power -> {
                    activeSeqId = nextItem.exp.id
                    cursorOffset = 0
                }
                is MathExpr.Root -> {
                    activeSeqId = (nextItem.degree ?: nextItem.radicand).id
                    cursorOffset = 0
                }
                is MathExpr.Integral -> {
                    activeSeqId = nextItem.upper.id
                    cursorOffset = 0
                }
                is MathExpr.Parens -> {
                    activeSeqId = nextItem.body.id
                    cursorOffset = 0
                }
                else -> {
                    cursorOffset++
                }
            }
        } else {
            // At end of sequence, climb up out of container to the right
            val info = findContainerInfo(root, activeSeqId)
            if (info != null) {
                when (info.container) {
                    is MathExpr.Power -> {
                        activeSeqId = info.parentSeq.id
                        cursorOffset = info.indexInParentSeq + 1
                    }
                    is MathExpr.Fraction -> {
                        if (activeSeqId == info.container.num.id) {
                            activeSeqId = info.container.den.id
                            cursorOffset = 0
                        } else {
                            activeSeqId = info.parentSeq.id
                            cursorOffset = info.indexInParentSeq + 1
                        }
                    }
                    is MathExpr.Integral -> {
                        if (activeSeqId == info.container.upper.id) {
                            activeSeqId = info.container.lower.id
                            cursorOffset = 0
                        } else if (activeSeqId == info.container.lower.id) {
                            activeSeqId = info.container.integrand.id
                            cursorOffset = 0
                        } else if (activeSeqId == info.container.integrand.id) {
                            activeSeqId = info.container.variable.id
                            cursorOffset = 0
                        } else {
                            activeSeqId = info.parentSeq.id
                            cursorOffset = info.indexInParentSeq + 1
                        }
                    }
                    is MathExpr.Root -> {
                        if (info.container.degree != null && activeSeqId == info.container.degree.id) {
                            activeSeqId = info.container.radicand.id
                            cursorOffset = 0
                        } else {
                            activeSeqId = info.parentSeq.id
                            cursorOffset = info.indexInParentSeq + 1
                        }
                    }
                    is MathExpr.Parens -> {
                        activeSeqId = info.parentSeq.id
                        cursorOffset = info.indexInParentSeq + 1
                    }
                    else -> {
                        activeSeqId = info.parentSeq.id
                        cursorOffset = info.indexInParentSeq + 1
                    }
                }
            }
        }
    }

    fun handleNavDown() {
        val info = findContainerInfo(root, activeSeqId)
        if (info != null) {
            when (info.container) {
                is MathExpr.Power -> {
                    // GeoGebra moveOutOfSuperSubScript: drop down out of exponent to baseline!
                    activeSeqId = info.parentSeq.id
                    cursorOffset = info.indexInParentSeq + 1
                    return
                }
                is MathExpr.Fraction -> {
                    if (activeSeqId == info.container.num.id) {
                        activeSeqId = info.container.den.id
                        cursorOffset = cursorOffset.coerceAtMost(info.container.den.items.size)
                        return
                    }
                }
                is MathExpr.Integral -> {
                    if (activeSeqId == info.container.upper.id) {
                        activeSeqId = info.container.lower.id
                        cursorOffset = 0
                        return
                    }
                }
                else -> {}
            }
        }
        handleNavRight()
    }

    fun handleNavUp() {
        val info = findContainerInfo(root, activeSeqId)
        if (info != null) {
            when (info.container) {
                is MathExpr.Fraction -> {
                    if (activeSeqId == info.container.den.id) {
                        activeSeqId = info.container.num.id
                        cursorOffset = cursorOffset.coerceAtMost(info.container.num.items.size)
                        return
                    }
                }
                is MathExpr.Integral -> {
                    if (activeSeqId == info.container.lower.id) {
                        activeSeqId = info.container.upper.id
                        cursorOffset = 0
                        return
                    }
                }
                else -> {}
            }
        }
        handleNavLeft()
    }

    fun handleBackspace() {
        saveSnapshot()
        val currentSeq = findSequence(root, activeSeqId) ?: return
        if (cursorOffset > 0) {
            val items = currentSeq.items.toMutableList()
            val item = items[cursorOffset - 1]
            if (item is MathExpr.Atom) {
                items.removeAt(cursorOffset - 1)
                root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
                cursorOffset--
            } else if (item is MathExpr.Power) {
                if (item.exp.items.isEmpty()) {
                    items[cursorOffset - 1] = item.base
                    root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
                } else {
                    activeSeqId = item.exp.id
                    cursorOffset = item.exp.items.size
                }
            } else if (item is MathExpr.Fraction) {
                activeSeqId = item.den.id
                cursorOffset = item.den.items.size
            } else {
                items.removeAt(cursorOffset - 1)
                root = replaceSequence(root, activeSeqId, currentSeq.copy(items = items)) as MathExpr.Sequence
                cursorOffset--
            }
        } else {
            // At offset 0: dissolve structure if empty
            val info = findContainerInfo(root, activeSeqId)
            if (info != null) {
                when (info.container) {
                    is MathExpr.Fraction -> {
                        if (activeSeqId == info.container.den.id && info.container.den.items.isEmpty()) {
                            // Dissolve fraction, restore numerator to parent sequence
                            val pItems = info.parentSeq.items.toMutableList()
                            pItems.removeAt(info.indexInParentSeq)
                            pItems.addAll(info.indexInParentSeq, info.container.num.items)
                            root = replaceSequence(root, info.parentSeq.id, info.parentSeq.copy(items = pItems)) as MathExpr.Sequence
                            activeSeqId = info.parentSeq.id
                            cursorOffset = info.indexInParentSeq + info.container.num.items.size
                        } else if (activeSeqId == info.container.num.id && info.container.num.items.isEmpty()) {
                            activeSeqId = info.parentSeq.id
                            cursorOffset = info.indexInParentSeq
                        }
                    }
                    is MathExpr.Power -> {
                        if (activeSeqId == info.container.exp.id && info.container.exp.items.isEmpty()) {
                            // Dissolve power, restore base to parent sequence
                            val pItems = info.parentSeq.items.toMutableList()
                            pItems[info.indexInParentSeq] = info.container.base
                            root = replaceSequence(root, info.parentSeq.id, info.parentSeq.copy(items = pItems)) as MathExpr.Sequence
                            activeSeqId = info.parentSeq.id
                            cursorOffset = info.indexInParentSeq + 1
                        }
                    }
                    is MathExpr.Root -> {
                        if (activeSeqId == info.container.radicand.id && info.container.radicand.items.isEmpty()) {
                            val pItems = info.parentSeq.items.toMutableList()
                            pItems.removeAt(info.indexInParentSeq)
                            root = replaceSequence(root, info.parentSeq.id, info.parentSeq.copy(items = pItems)) as MathExpr.Sequence
                            activeSeqId = info.parentSeq.id
                            cursorOffset = info.indexInParentSeq
                        }
                    }
                    is MathExpr.Parens -> {
                        if (activeSeqId == info.container.body.id && info.container.body.items.isEmpty()) {
                            val pItems = info.parentSeq.items.toMutableList()
                            pItems.removeAt(info.indexInParentSeq)
                            root = replaceSequence(root, info.parentSeq.id, info.parentSeq.copy(items = pItems)) as MathExpr.Sequence
                            activeSeqId = info.parentSeq.id
                            cursorOffset = info.indexInParentSeq
                        }
                    }
                    else -> {}
                }
            }
        }
    }

    fun handleClear() {
        saveSnapshot()
        val newRoot = MathExpr.Sequence(emptyList())
        root = newRoot
        activeSeqId = newRoot.id
        cursorOffset = 0
    }

    val currentLatex = root.toLatex().trim()

    // Auto-focus on hardware keyboard listener
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = LernspaceSurfaceCard,
            border = BorderStroke(1.dp, LernspaceBorder),
            shadowElevation = 16.dp,
            modifier = Modifier
                .widthIn(min = 540.dp, max = 680.dp)
                .fillMaxHeight(0.92f)
                .padding(12.dp)
                .focusRequester(focusRequester)
                .focusable()
                .onKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        if (keyEvent.isCtrlPressed) {
                            when (keyEvent.key) {
                                Key.Z -> {
                                    if (keyEvent.isShiftPressed) handleRedo() else handleUndo()
                                    return@onKeyEvent true
                                }
                                Key.Y -> {
                                    handleRedo()
                                    return@onKeyEvent true
                                }
                            }
                        }
                        when (keyEvent.key) {
                            Key.Slash, Key.NumPadDivide -> {
                                insertText("/")
                                true
                            }
                            Key.DirectionLeft -> {
                                handleNavLeft()
                                true
                            }
                            Key.DirectionRight -> {
                                handleNavRight()
                                true
                            }
                            Key.DirectionDown -> {
                                handleNavDown()
                                true
                            }
                            Key.DirectionUp -> {
                                handleNavUp()
                                true
                            }
                            Key.Backspace -> {
                                handleBackspace()
                                true
                            }
                            Key.Enter, Key.NumPadEnter -> {
                                if (currentLatex.isNotBlank()) {
                                    onInsertEquation(currentLatex)
                                    onDismiss()
                                }
                                true
                            }
                            else -> {
                                val code = keyEvent.utf16CodePoint
                                if (code > 0) {
                                    val c = code.toChar()
                                    when (c) {
                                        '/' -> { insertText("/"); true }
                                        '^' -> { insertText("^"); true }
                                        else -> if (!c.isISOControl()) {
                                            insertText(c.toString())
                                            true
                                        } else false
                                    }
                                } else false
                            }
                        }
                    } else false
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // ── HEADER ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = LernspaceSurfaceLow,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Functions, null, tint = LernspaceDark, modifier = Modifier.size(18.dp))
                            }
                        }
                        Column {
                            Text("Editor Rumus Matematika", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LernspaceDark)
                            Text("Gaya kalkulator GeoNix visual", fontSize = 11.sp, color = LernspaceTextSecondary)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { handleUndo() },
                            enabled = undoStack.isNotEmpty(),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Text(
                                "↶",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (undoStack.isNotEmpty()) LernspaceDark else Color.LightGray
                            )
                        }
                        IconButton(
                            onClick = { handleRedo() },
                            enabled = redoStack.isNotEmpty(),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Text(
                                "↷",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (redoStack.isNotEmpty()) LernspaceDark else Color.LightGray
                            )
                        }
                        Spacer(Modifier.width(2.dp))
                        TextButton(onClick = { handleClear() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
                            Text("Hapus", color = Color(0xFFEF4444), fontSize = 13.sp)
                        }
                        TextButton(onClick = onDismiss, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("Batal", color = LernspaceTextSecondary, fontSize = 13.sp)
                        }
                        Button(
                            onClick = {
                                if (currentLatex.isNotBlank()) {
                                    onInsertEquation(currentLatex)
                                    onDismiss()
                                }
                            },
                            enabled = currentLatex.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("Sisipkan", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }

                // ── FORMULA DISPLAY STAGE (CLEAN MATH RENDERING) ──
                val canvasScrollState = rememberScrollState()

                LaunchedEffect(activeSeqId, cursorOffset, root) {
                    if (activeSeqId == root.id && cursorOffset >= root.items.size) {
                        canvasScrollState.animateScrollTo(canvasScrollState.maxValue)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LernspaceSurfaceLow,
                    border = BorderStroke(1.5.dp, LernspaceBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 110.dp, max = 160.dp)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            // Clicking empty canvas space focuses the end of the root sequence
                            activeSeqId = root.id
                            cursorOffset = root.items.size
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.horizontalScroll(canvasScrollState)
                        ) {
                            MathExprView(
                                expr = root,
                                activeSeqId = activeSeqId,
                                cursorOffset = cursorOffset,
                                cursorAlpha = cursorAlpha,
                                fontSize = 24.sp,
                                onSelectCursor = { seqId, offset ->
                                    activeSeqId = seqId
                                    cursorOffset = offset
                                }
                            )
                        }
                    }
                }

                // ── KEYBOARD TAB SELECTOR ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("123", "f(x)", "abc", "αβγ").forEachIndexed { idx, label ->
                        val isSelected = keyboardTab == idx
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) LernspaceSurfaceCard else LernspaceSurfaceLow,
                            border = BorderStroke(1.dp, if (isSelected) LernspaceDark else LernspaceBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clickable { keyboardTab = idx }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) LernspaceDark else LernspaceTextSecondary
                                )
                            }
                        }
                    }
                }

                // ── DOCKED GEOGEBRA MATH KEYBOARD ──
                Box(modifier = Modifier.weight(1f)) {
                    when (keyboardTab) {
                        0 -> GeoGebraKeypad123(
                            onChar = { insertText(it) },
                            onStructure = { insertStructure(it) },
                            onFraction = { insertText("/") },
                            onPower = { insertText("^") },
                            onPowerSquare = { interceptPowerSquare() },
                            onBackspace = { handleBackspace() },
                            onNavLeft = { handleNavLeft() },
                            onNavRight = { handleNavRight() },
                            onEnter = {
                                if (currentLatex.isNotBlank()) {
                                    onInsertEquation(currentLatex)
                                    onDismiss()
                                }
                            }
                        )
                        1 -> GeoGebraKeypadFunctions(
                            onChar = { insertText(it) },
                            onFunction = { insertFunctionWithParens(it) },
                            onDerivative = { insertDerivativeWithParens() },
                            onStructure = { insertStructure(it) },
                            onFraction = { insertText("/") },
                            onBackspace = { handleBackspace() },
                            onNavLeft = { handleNavLeft() },
                            onNavRight = { handleNavRight() },
                            onEnter = {
                                if (currentLatex.isNotBlank()) {
                                    onInsertEquation(currentLatex)
                                    onDismiss()
                                }
                            }
                        )
                        2 -> GeoGebraKeypadAbc(
                            onChar = { insertText(it) },
                            onBackspace = { handleBackspace() },
                            onNavLeft = { handleNavLeft() },
                            onNavRight = { handleNavRight() },
                            onEnter = {
                                if (currentLatex.isNotBlank()) {
                                    onInsertEquation(currentLatex)
                                    onDismiss()
                                }
                            }
                        )
                        else -> GeoGebraKeypadGreek(
                            onChar = { insertText(it) },
                            onBackspace = { handleBackspace() },
                            onNavLeft = { handleNavLeft() },
                            onNavRight = { handleNavRight() },
                            onEnter = {
                                if (currentLatex.isNotBlank()) {
                                    onInsertEquation(currentLatex)
                                    onDismiss()
                                }
                            }
                        )
                    }
                }

                // ── LATEX CODE FOOTER PREVIEW ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (currentLatex.isBlank()) "Kode LaTeX: (kosong)" else "LaTeX: $$ $currentLatex $$",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = LernspaceTextSecondary.copy(alpha = 0.8f),
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
