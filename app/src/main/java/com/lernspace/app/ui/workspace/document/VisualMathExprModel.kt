package com.lernspace.app.ui.workspace.document

import java.util.UUID

// ── MATH EXPRESSION TREE (GEOGEBRA RETEX SEQUENCE MODEL) ─────────────────────
/**
 * Immutable tree-based math expression model based on GeoGebra's RetEX engine.
 * A MathSequence is a horizontal sequence of math items (Atoms or nested structures).
 * The editor's cursor is represented as (activeSeqId, cursorOffset), enabling
 * seamless intra-word and intra-formula navigation without artificial placeholder blocks.
 */
sealed class MathExpr {
    abstract val id: String

    /** Leaf visual atom: variable, digit, operator, symbol */
    data class Atom(val text: String, override val id: String = UUID.randomUUID().toString()) : MathExpr()

    /** Sequence of math items — if empty, renders as a GeoGebra-style placeholder slot */
    data class Sequence(
        val items: List<MathExpr> = emptyList(),
        override val id: String = UUID.randomUUID().toString()
    ) : MathExpr()

    /** a/b */
    data class Fraction(
        val num: Sequence,
        val den: Sequence,
        override val id: String = UUID.randomUUID().toString()
    ) : MathExpr()

    /** base^exp */
    data class Power(
        val base: MathExpr,
        val exp: Sequence,
        override val id: String = UUID.randomUUID().toString()
    ) : MathExpr()

    /** base_{sub} */
    data class Subscript(
        val base: MathExpr,
        val sub: Sequence,
        override val id: String = UUID.randomUUID().toString()
    ) : MathExpr()

    /** base_{sub}^{exp} */
    data class SubSup(
        val base: MathExpr,
        val sub: Sequence,
        val exp: Sequence,
        override val id: String = UUID.randomUUID().toString()
    ) : MathExpr()

    /** √[deg]{rad} */
    data class Root(
        val degree: Sequence?,
        val radicand: Sequence,
        override val id: String = UUID.randomUUID().toString()
    ) : MathExpr()

    /** ∫_{lower}^{upper} integrand d var */
    data class Integral(
        val lower: Sequence,
        val upper: Sequence,
        val integrand: Sequence,
        val variable: Sequence,
        val isDefinite: Boolean = true,
        override val id: String = UUID.randomUUID().toString()
    ) : MathExpr()

    /** ∑_{lower}^{upper} body */
    data class Summation(
        val lower: Sequence,
        val upper: Sequence,
        val body: Sequence,
        override val id: String = UUID.randomUUID().toString()
    ) : MathExpr()

    /** lim_{var → target} body */
    data class Limit(
        val variable: Sequence,
        val target: Sequence,
        val body: Sequence,
        override val id: String = UUID.randomUUID().toString()
    ) : MathExpr()

    /** (body) with delimiters */
    data class Parens(
        val body: Sequence,
        val left: String = "(",
        val right: String = ")",
        override val id: String = UUID.randomUUID().toString()
    ) : MathExpr()
}

// ── LATEX SERIALIZER ─────────────────────────────────────────────────────────
fun MathExpr.toLatex(): String = when (this) {
    is MathExpr.Atom -> {
        if (text in LatexMathCodec.KNOWN_MATH_FUNCTIONS) "\\$text "
        else text
    }
    is MathExpr.Sequence -> items.joinToString("") { it.toLatex() }
    is MathExpr.Fraction -> "\\frac{${num.toLatex()}}{${den.toLatex()}}"
    is MathExpr.Power -> "${base.toLatex()}^{${exp.toLatex()}}"
    is MathExpr.Subscript -> "${base.toLatex()}_{${sub.toLatex()}}"
    is MathExpr.SubSup -> "${base.toLatex()}_{${sub.toLatex()}}^{${exp.toLatex()}}"
    is MathExpr.Root -> if (degree != null) "\\sqrt[${degree.toLatex()}]{${radicand.toLatex()}}" else "\\sqrt{${radicand.toLatex()}}"
    is MathExpr.Integral -> {
        val low = lower.toLatex().trim()
        val up = upper.toLatex().trim()
        val bounds = when {
            low.isNotEmpty() && up.isNotEmpty() -> "_{$low}^{$up}"
            low.isNotEmpty() -> "_{$low}"
            up.isNotEmpty() -> "^{$up}"
            else -> ""
        }
        val varStr = variable.toLatex().trim()
        val diff = if (varStr.isNotEmpty()) " \\, d$varStr" else ""
        "\\int$bounds ${integrand.toLatex()}$diff"
    }
    is MathExpr.Summation -> "\\sum_{${lower.toLatex()}}^{${upper.toLatex()}} ${body.toLatex()}"
    is MathExpr.Limit -> "\\lim_{${variable.toLatex()} \\to ${target.toLatex()}} ${body.toLatex()}"
    is MathExpr.Parens -> {
        when {
            left == "(" && right == ")" -> "\\left( ${body.toLatex()} \\right)"
            left == "[" && right == "]" -> "\\left[ ${body.toLatex()} \\right]"
            left == "{" && right == "}" -> "\\left\\{ ${body.toLatex()} \\right\\}"
            left == "|" && right == "|" -> "\\left| ${body.toLatex()} \\right|"
            else -> "\\left$left ${body.toLatex()} \\right$right"
        }
    }
}

// ── TREE MANIPULATION HELPERS ────────────────────────────────────────────────
fun replaceSequence(tree: MathExpr, targetSeqId: String, newSeq: MathExpr.Sequence): MathExpr {
    return when (tree) {
        is MathExpr.Sequence -> {
            if (tree.id == targetSeqId) newSeq
            else tree.copy(items = tree.items.map { replaceSequence(it, targetSeqId, newSeq) })
        }
        is MathExpr.Atom -> tree
        is MathExpr.Fraction -> MathExpr.Fraction(
            num = replaceSequence(tree.num, targetSeqId, newSeq) as MathExpr.Sequence,
            den = replaceSequence(tree.den, targetSeqId, newSeq) as MathExpr.Sequence,
            id = tree.id
        )
        is MathExpr.Power -> MathExpr.Power(
            base = replaceSequence(tree.base, targetSeqId, newSeq),
            exp = replaceSequence(tree.exp, targetSeqId, newSeq) as MathExpr.Sequence,
            id = tree.id
        )
        is MathExpr.Subscript -> MathExpr.Subscript(
            base = replaceSequence(tree.base, targetSeqId, newSeq),
            sub = replaceSequence(tree.sub, targetSeqId, newSeq) as MathExpr.Sequence,
            id = tree.id
        )
        is MathExpr.SubSup -> MathExpr.SubSup(
            base = replaceSequence(tree.base, targetSeqId, newSeq),
            sub = replaceSequence(tree.sub, targetSeqId, newSeq) as MathExpr.Sequence,
            exp = replaceSequence(tree.exp, targetSeqId, newSeq) as MathExpr.Sequence,
            id = tree.id
        )
        is MathExpr.Root -> MathExpr.Root(
            degree = tree.degree?.let { replaceSequence(it, targetSeqId, newSeq) as MathExpr.Sequence },
            radicand = replaceSequence(tree.radicand, targetSeqId, newSeq) as MathExpr.Sequence,
            id = tree.id
        )
        is MathExpr.Integral -> MathExpr.Integral(
            lower = replaceSequence(tree.lower, targetSeqId, newSeq) as MathExpr.Sequence,
            upper = replaceSequence(tree.upper, targetSeqId, newSeq) as MathExpr.Sequence,
            integrand = replaceSequence(tree.integrand, targetSeqId, newSeq) as MathExpr.Sequence,
            variable = replaceSequence(tree.variable, targetSeqId, newSeq) as MathExpr.Sequence,
            id = tree.id,
            isDefinite = tree.isDefinite
        )
        is MathExpr.Summation -> MathExpr.Summation(
            lower = replaceSequence(tree.lower, targetSeqId, newSeq) as MathExpr.Sequence,
            upper = replaceSequence(tree.upper, targetSeqId, newSeq) as MathExpr.Sequence,
            body = replaceSequence(tree.body, targetSeqId, newSeq) as MathExpr.Sequence,
            id = tree.id
        )
        is MathExpr.Limit -> MathExpr.Limit(
            variable = replaceSequence(tree.variable, targetSeqId, newSeq) as MathExpr.Sequence,
            target = replaceSequence(tree.target, targetSeqId, newSeq) as MathExpr.Sequence,
            body = replaceSequence(tree.body, targetSeqId, newSeq) as MathExpr.Sequence,
            id = tree.id
        )
        is MathExpr.Parens -> MathExpr.Parens(
            body = replaceSequence(tree.body, targetSeqId, newSeq) as MathExpr.Sequence,
            left = tree.left, right = tree.right, id = tree.id
        )
    }
}

fun findSequence(tree: MathExpr, seqId: String): MathExpr.Sequence? {
    if (tree is MathExpr.Sequence) {
        if (tree.id == seqId) return tree
        for (item in tree.items) {
            findSequence(item, seqId)?.let { return it }
        }
    }
    return when (tree) {
        is MathExpr.Fraction -> findSequence(tree.num, seqId) ?: findSequence(tree.den, seqId)
        is MathExpr.Power -> findSequence(tree.base, seqId) ?: findSequence(tree.exp, seqId)
        is MathExpr.Subscript -> findSequence(tree.base, seqId) ?: findSequence(tree.sub, seqId)
        is MathExpr.SubSup -> findSequence(tree.base, seqId) ?: findSequence(tree.sub, seqId) ?: findSequence(tree.exp, seqId)
        is MathExpr.Root -> (tree.degree?.let { findSequence(it, seqId) }) ?: findSequence(tree.radicand, seqId)
        is MathExpr.Integral -> findSequence(tree.upper, seqId) ?: findSequence(tree.lower, seqId) ?:
                findSequence(tree.integrand, seqId) ?: findSequence(tree.variable, seqId)
        is MathExpr.Summation -> findSequence(tree.upper, seqId) ?: findSequence(tree.lower, seqId) ?: findSequence(tree.body, seqId)
        is MathExpr.Limit -> findSequence(tree.variable, seqId) ?: findSequence(tree.target, seqId) ?: findSequence(tree.body, seqId)
        is MathExpr.Parens -> findSequence(tree.body, seqId)
        else -> null
    }
}

data class ContainerInfo(
    val container: MathExpr,
    val parentSeq: MathExpr.Sequence,
    val indexInParentSeq: Int
)

fun findContainerInfo(tree: MathExpr, childSeqId: String): ContainerInfo? {
    fun search(seq: MathExpr.Sequence): ContainerInfo? {
        seq.items.forEachIndexed { idx, item ->
            when (item) {
                is MathExpr.Fraction -> {
                    if (item.num.id == childSeqId || item.den.id == childSeqId) {
                        return ContainerInfo(item, seq, idx)
                    }
                    search(item.num)?.let { return it }
                    search(item.den)?.let { return it }
                }
                is MathExpr.Power -> {
                    if (item.exp.id == childSeqId) {
                        return ContainerInfo(item, seq, idx)
                    }
                    if (item.base is MathExpr.Sequence) {
                        if (item.base.id == childSeqId) return ContainerInfo(item, seq, idx)
                        search(item.base)?.let { return it }
                    }
                    search(item.exp)?.let { return it }
                }
                is MathExpr.Subscript -> {
                    if (item.sub.id == childSeqId) return ContainerInfo(item, seq, idx)
                    if (item.base is MathExpr.Sequence) {
                        if (item.base.id == childSeqId) return ContainerInfo(item, seq, idx)
                        search(item.base)?.let { return it }
                    }
                    search(item.sub)?.let { return it }
                }
                is MathExpr.SubSup -> {
                    if (item.sub.id == childSeqId || item.exp.id == childSeqId) return ContainerInfo(item, seq, idx)
                    if (item.base is MathExpr.Sequence) {
                        if (item.base.id == childSeqId) return ContainerInfo(item, seq, idx)
                        search(item.base)?.let { return it }
                    }
                    search(item.sub)?.let { return it }
                    search(item.exp)?.let { return it }
                }
                is MathExpr.Root -> {
                    if ((item.degree != null && item.degree.id == childSeqId) || item.radicand.id == childSeqId) {
                        return ContainerInfo(item, seq, idx)
                    }
                    item.degree?.let { search(it) }?.let { return it }
                    search(item.radicand)?.let { return it }
                }
                is MathExpr.Integral -> {
                    if (item.upper.id == childSeqId || item.lower.id == childSeqId ||
                        item.integrand.id == childSeqId || item.variable.id == childSeqId
                    ) {
                        return ContainerInfo(item, seq, idx)
                    }
                    search(item.upper)?.let { return it }
                    search(item.lower)?.let { return it }
                    search(item.integrand)?.let { return it }
                    search(item.variable)?.let { return it }
                }
                is MathExpr.Summation -> {
                    if (item.upper.id == childSeqId || item.lower.id == childSeqId || item.body.id == childSeqId) {
                        return ContainerInfo(item, seq, idx)
                    }
                    search(item.upper)?.let { return it }
                    search(item.lower)?.let { return it }
                    search(item.body)?.let { return it }
                }
                is MathExpr.Limit -> {
                    if (item.variable.id == childSeqId || item.target.id == childSeqId || item.body.id == childSeqId) {
                        return ContainerInfo(item, seq, idx)
                    }
                    search(item.variable)?.let { return it }
                    search(item.target)?.let { return it }
                    search(item.body)?.let { return it }
                }
                is MathExpr.Parens -> {
                    if (item.body.id == childSeqId) {
                        return ContainerInfo(item, seq, idx)
                    }
                    search(item.body)?.let { return it }
                }
                is MathExpr.Sequence -> {
                    if (item.id == childSeqId) {
                        return ContainerInfo(item, seq, idx)
                    }
                    search(item)?.let { return it }
                }
                else -> {}
            }
        }
        return null
    }

    return if (tree is MathExpr.Sequence) search(tree) else null
}

// ── LATEX TO MATHEXPR PARSER ─────────────────────────────────────────────────
fun normalizeLatexForCodec(raw: String): String {
    var text = raw.trim().removeSurrounding("$$", "$$").removeSurrounding("$", "$").trim()
    if (text.isBlank()) return ""

    // 0. Hilangkan perkalian eksplisit untuk perkalian implisit alami: 2*x -> 2x, a*x -> ax
    text = com.lernspace.app.core.math.MathPlotHelper.denormalizeImplicitMultiplication(text)

    // 1. Normalisasi varian unicode integral ∫ ke command LaTeX \int
    // Pola kurung siku: ∫[a, b] f(x) dx atau ∫[a,b] f(x) dx
    val bracketRegex = Regex("""∫\s*\[\s*([^,\]]+)\s*,\s*([^\]]+)\s*\]""")
    text = bracketRegex.replace(text) { m ->
        "\\int_{${m.groupValues[1].trim()}}^{${m.groupValues[2].trim()}} "
    }

    // Pola range: ∫ a..b f(x) dx
    val rangeRegex = Regex("""∫\s*([^\s\.]+)\s*\.\.\s*([^\s]+)""")
    text = rangeRegex.replace(text) { m ->
        "\\int_{${m.groupValues[1].trim()}}^{${m.groupValues[2].trim()}} "
    }

    // Pola sub / sup dengan simbol unicode: ∫_{a}^{b} atau ∫_a^b
    text = text.replace(Regex("""∫\s*_"""), "\\int_")
    text = text.replace(Regex("""∫\s*\^"""), "\\int^")

    // Pola integral tanpa batas: ∫ f(x) dx
    text = text.replace("∫", "\\int ")

    // 2. Normalisasi kalkulus / operator lain jika memakai simbol unicode
    text = text.replace(Regex("""∑\s*_"""), "\\sum_")
    text = text.replace(Regex("""∑\s*\^"""), "\\sum^")
    text = text.replace("∑", "\\sum ")

    text = text.replace(Regex("""∏\s*_"""), "\\prod_")
    text = text.replace(Regex("""∏\s*\^"""), "\\prod^")
    text = text.replace("∏", "\\prod ")

    text = text.replace("√", "\\sqrt ")

    return text.trim()
}

fun latexToMathExpr(latex: String): MathExpr.Sequence {
    val clean = normalizeLatexForCodec(latex)
    if (clean.isBlank()) return MathExpr.Sequence()
    return try {
        val parsed = LatexMathCodec.parse(clean)
        ensureSequence(convertCodecNodeToExpr(parsed))
    } catch (_: Exception) {
        MathExpr.Sequence(clean.map { MathExpr.Atom(it.toString()) })
    }
}

fun ensureSequence(expr: MathExpr): MathExpr.Sequence = when (expr) {
    is MathExpr.Sequence -> expr
    else -> MathExpr.Sequence(listOf(expr))
}

fun unwrapSingleAtom(expr: MathExpr): MathExpr {
    if (expr is MathExpr.Sequence && expr.items.size == 1) {
        return expr.items.first()
    }
    return expr
}

private fun sanitizeIntegrandItems(items: List<MathExpr>): List<MathExpr> {
    val result = mutableListOf<MathExpr>()
    for (i in items.indices) {
        val current = items[i]
        if (current is MathExpr.Atom && (current.text == "*" || current.text == "·")) {
            val prev = items.getOrNull(i - 1)
            val next = items.getOrNull(i + 1)
            val isPrevOperand = prev is MathExpr.Atom && (prev.text.all { it.isDigit() } || prev.text.all { it.isLetter() })
            val isNextOperand = next is MathExpr.Atom && next.text.all { it.isLetter() }
            if (isPrevOperand && isNextOperand) {
                continue // Lewati tanda bintang perkalian implisit
            }
        }
        result.add(current)
    }
    return result
}

fun extractIntegralBodyAndVar(bodySeq: MathExpr.Sequence): Pair<MathExpr.Sequence, MathExpr.Sequence> {
    val cleanItems = bodySeq.items.dropLastWhile { it is MathExpr.Atom && (it.text.isBlank() || it.text == ",") }
    if (cleanItems.isEmpty()) return MathExpr.Sequence() to MathExpr.Sequence(listOf(MathExpr.Atom("x")))

    val last = cleanItems.last()
    if (last is MathExpr.Atom && last.text.startsWith("d") && last.text.length > 1) {
        val varChar = last.text.substring(1)
        val rest = cleanItems.dropLast(1).filterNot { it is MathExpr.Atom && (it.text.isBlank() || it.text == ",") }
        return MathExpr.Sequence(sanitizeIntegrandItems(rest)) to MathExpr.Sequence(listOf(MathExpr.Atom(varChar)))
    }
    if (cleanItems.size >= 2) {
        val secondLast = cleanItems[cleanItems.size - 2]
        if (secondLast is MathExpr.Atom && secondLast.text.trim() == "d" && last is MathExpr.Atom && last.text.length == 1 && last.text.first().isLetter()) {
            val rest = cleanItems.dropLast(2).filterNot { it is MathExpr.Atom && (it.text.isBlank() || it.text == ",") }
            return MathExpr.Sequence(sanitizeIntegrandItems(rest)) to MathExpr.Sequence(listOf(last))
        }
    }
    return MathExpr.Sequence(sanitizeIntegrandItems(cleanItems)) to MathExpr.Sequence(listOf(MathExpr.Atom("x")))
}

private fun convertCodecNodeToExpr(node: LatexMathCodec.MathNode): MathExpr = when (node) {
    is LatexMathCodec.MathNode.Text -> {
        if (node.text in LatexMathCodec.KNOWN_MATH_FUNCTIONS) {
            MathExpr.Sequence(listOf(MathExpr.Atom(node.text)))
        } else {
            MathExpr.Sequence(node.text.map { MathExpr.Atom(it.toString()) })
        }
    }
    is LatexMathCodec.MathNode.Fraction -> MathExpr.Fraction(
        num = ensureSequence(convertCodecNodeToExpr(node.num)),
        den = ensureSequence(convertCodecNodeToExpr(node.den))
    )
    is LatexMathCodec.MathNode.Sup -> MathExpr.Power(
        base = unwrapSingleAtom(convertCodecNodeToExpr(node.base)),
        exp = ensureSequence(convertCodecNodeToExpr(node.sup))
    )
    is LatexMathCodec.MathNode.Sub -> MathExpr.Subscript(
        base = unwrapSingleAtom(convertCodecNodeToExpr(node.base)),
        sub = ensureSequence(convertCodecNodeToExpr(node.sub))
    )
    is LatexMathCodec.MathNode.SubSup -> MathExpr.SubSup(
        base = unwrapSingleAtom(convertCodecNodeToExpr(node.base)),
        sub = ensureSequence(convertCodecNodeToExpr(node.sub)),
        exp = ensureSequence(convertCodecNodeToExpr(node.sup))
    )
    is LatexMathCodec.MathNode.Radical -> MathExpr.Root(
        degree = node.deg?.let { ensureSequence(convertCodecNodeToExpr(it)) },
        radicand = ensureSequence(convertCodecNodeToExpr(node.rad))
    )
    is LatexMathCodec.MathNode.Nary -> {
        if (node.symbol in setOf("∫", "∬", "∭", "∮") || node.symbol.contains("int")) {
            val bodySeq = ensureSequence(convertCodecNodeToExpr(node.body))
            val (integrandSeq, varSeq) = extractIntegralBodyAndVar(bodySeq)
            MathExpr.Integral(
                lower = ensureSequence(node.sub?.let { convertCodecNodeToExpr(it) } ?: MathExpr.Sequence()),
                upper = ensureSequence(node.sup?.let { convertCodecNodeToExpr(it) } ?: MathExpr.Sequence()),
                integrand = integrandSeq,
                variable = varSeq
            )
        } else {
            MathExpr.Summation(
                lower = ensureSequence(node.sub?.let { convertCodecNodeToExpr(it) } ?: MathExpr.Sequence()),
                upper = ensureSequence(node.sup?.let { convertCodecNodeToExpr(it) } ?: MathExpr.Sequence()),
                body = ensureSequence(convertCodecNodeToExpr(node.body))
            )
        }
    }
    is LatexMathCodec.MathNode.Delimited -> MathExpr.Parens(
        body = ensureSequence(convertCodecNodeToExpr(node.body)),
        left = node.left,
        right = node.right
    )
    is LatexMathCodec.MathNode.Lim -> MathExpr.Limit(
        variable = ensureSequence(convertCodecNodeToExpr(node.target)),
        target = MathExpr.Sequence(),
        body = ensureSequence(convertCodecNodeToExpr(node.body))
    )
    is LatexMathCodec.MathNode.Group -> {
        val flattened = node.children.flatMap { child ->
            val expr = convertCodecNodeToExpr(child)
            if (expr is MathExpr.Sequence) expr.items else listOf(expr)
        }
        MathExpr.Sequence(flattened)
    }
    else -> MathExpr.Sequence(node.toString().map { MathExpr.Atom(it.toString()) })
}

// ── SNAPSHOT FOR UNDO / REDO HISTORY ─────────────────────────────────────────
data class EditorSnapshot(
    val root: MathExpr.Sequence,
    val activeSeqId: String,
    val cursorOffset: Int
)

