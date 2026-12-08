package com.lernspace.app.ui.workspace.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * Live Markdown + LaTeX [VisualTransformation] for [androidx.compose.foundation.text.BasicTextField].
 * Keeps raw Markdown/LaTeX in the backing string while rendering headings, bullets, blockquotes,
 * bold/italic, inline code, and LaTeX symbols cleanly during editing with valid bidirectional offset mapping.
 */
class MarkdownLatexVisualTransformation(
    val baseFontSize: TextUnit,
    val textColor: Color,
    val accentColor: Color,
    val isDarkSurface: Boolean
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        return transformMarkdownLatex(
            src = text.text,
            baseFontSize = baseFontSize,
            textColor = textColor,
            accentColor = accentColor,
            isDarkSurface = isDarkSurface
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MarkdownLatexVisualTransformation) return false
        return baseFontSize == other.baseFontSize &&
            textColor == other.textColor &&
            accentColor == other.accentColor &&
            isDarkSurface == other.isDarkSurface
    }

    override fun hashCode(): Int {
        var result = baseFontSize.hashCode()
        result = 31 * result + textColor.hashCode()
        result = 31 * result + accentColor.hashCode()
        result = 31 * result + isDarkSurface.hashCode()
        return result
    }
}

internal fun transformMarkdownLatex(
    src: String,
    baseFontSize: TextUnit,
    textColor: Color,
    accentColor: Color,
    isDarkSurface: Boolean
): TransformedText {
    if (src.isEmpty()) {
        return TransformedText(AnnotatedString(""), OffsetMapping.Identity)
    }

    val builder = AnnotatedString.Builder()
    val origToTrans = IntArray(src.length + 1)
    val transToOrigList = ArrayList<Int>(src.length + 1)
    val codeBg = if (isDarkSurface) Color(0xFF334155) else Color(0xFFE2E8F0)

    fun emitLiteral(start: Int, end: Int, style: SpanStyle? = null) {
        if (start >= end) return
        val baseTrans = builder.length
        if (style != null) builder.pushStyle(style)
        builder.append(src, start, end)
        if (style != null) builder.pop()
        val len = end - start
        for (k in 0 until len) {
            origToTrans[start + k] = baseTrans + k
            transToOrigList.add(start + k)
        }
    }

    fun emitHidden(start: Int, end: Int) {
        val pos = builder.length
        for (p in start until end) {
            origToTrans[p] = pos
        }
    }

    fun emitReplaced(start: Int, end: Int, render: (AnnotatedString.Builder) -> Unit) {
        if (start >= end) return
        val transStart = builder.length
        render(builder)
        val transEnd = builder.length
        val origLen = end - start
        val transLen = transEnd - transStart
        if (transLen <= 0) {
            for (p in start until end) {
                origToTrans[p] = transStart
            }
            return
        }
        for (k in 0 until origLen) {
            origToTrans[start + k] = transStart + ((k.toLong() * transLen) / origLen).toInt().coerceIn(0, transLen)
        }
        for (q in 0 until transLen) {
            transToOrigList.add(start + ((q.toLong() * origLen) / transLen).toInt().coerceIn(0, origLen))
        }
    }

    fun findNextClosingSingleStar(start: Int, end: Int): Int {
        var idx = start
        while (idx < end) {
            if (src[idx] == '*') {
                val isDouble = (idx + 1 < end && src[idx + 1] == '*') || (idx > start && src[idx - 1] == '*')
                if (!isDouble) return idx
            }
            idx++
        }
        return -1
    }

    fun findClosingSingleDollar(start: Int, end: Int): Int {
        var idx = start
        while (idx < end) {
            if (src[idx] == '$' && (idx == start || src[idx - 1] != '\\')) {
                val isDouble = (idx + 1 < end && src[idx + 1] == '$')
                if (!isDouble) return idx
            }
            idx++
        }
        return -1
    }

    fun emitInline(start: Int, end: Int, allowStyles: Boolean = true) {
        var i = start
        var plainStart = start

        fun flushPlain(upTo: Int) {
            if (upTo > plainStart) {
                emitLiteral(plainStart, upTo)
            }
        }

        while (i < end) {
            // 1. Inline block math $$...$$
            if (src.startsWith("$$", i) && (i == start || src[i - 1] != '\\')) {
                val closeIdx = src.indexOf("$$", i + 2)
                if (closeIdx != -1 && closeIdx + 2 <= end && closeIdx > i + 2) {
                    val expr = src.substring(i + 2, closeIdx)
                    if (expr.isNotBlank()) {
                        flushPlain(i)
                        emitReplaced(i, closeIdx + 2) { b ->
                            LatexMathFormatter.appendLatexMath(b, expr, baseFontSize, accentColor)
                        }
                        i = closeIdx + 2
                        plainStart = i
                        continue
                    }
                }
            }

            // 2. Inline math $...$
            if (src[i] == '$' && !src.startsWith("$$", i) && (i == start || src[i - 1] != '\\')) {
                val closeIdx = findClosingSingleDollar(i + 1, end)
                if (closeIdx != -1 && closeIdx > i + 1) {
                    val expr = src.substring(i + 1, closeIdx)
                    if (expr.isNotBlank()) {
                        flushPlain(i)
                        emitReplaced(i, closeIdx + 1) { b ->
                            LatexMathFormatter.appendLatexMath(b, expr, baseFontSize, accentColor)
                        }
                        i = closeIdx + 1
                        plainStart = i
                        continue
                    }
                }
            }

            if (allowStyles) {
                // 3. Bold **...** or __...__
                if ((src.startsWith("**", i) || src.startsWith("__", i))) {
                    val delim = src.substring(i, i + 2)
                    val closeIdx = src.indexOf(delim, i + 2)
                    if (closeIdx != -1 && closeIdx + 2 <= end && closeIdx > i + 2) {
                        flushPlain(i)
                        emitHidden(i, i + 2)
                        builder.pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                        emitInline(i + 2, closeIdx, allowStyles = false)
                        builder.pop()
                        emitHidden(closeIdx, closeIdx + 2)
                        i = closeIdx + 2
                        plainStart = i
                        continue
                    }
                }

                // 4. Italic *...*
                if (src[i] == '*' && !src.startsWith("**", i) && i + 1 < end && !src[i + 1].isWhitespace()) {
                    val closeIdx = findNextClosingSingleStar(i + 1, end)
                    if (closeIdx != -1 && closeIdx > i + 1) {
                        flushPlain(i)
                        emitHidden(i, i + 1)
                        builder.pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                        emitInline(i + 1, closeIdx, allowStyles = false)
                        builder.pop()
                        emitHidden(closeIdx, closeIdx + 1)
                        i = closeIdx + 1
                        plainStart = i
                        continue
                    }
                }

                // 5. Inline code `...`
                if (src[i] == '`') {
                    val closeIdx = src.indexOf('`', i + 1)
                    if (closeIdx != -1 && closeIdx < end && closeIdx > i + 1) {
                        flushPlain(i)
                        emitHidden(i, i + 1)
                        emitLiteral(
                            i + 1,
                            closeIdx,
                            SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)
                        )
                        emitHidden(closeIdx, closeIdx + 1)
                        i = closeIdx + 1
                        plainStart = i
                        continue
                    }
                }
            }

            i++
        }
        flushPlain(end)
    }

    var inDisplayMath = false
    var lineStart = 0
    while (lineStart <= src.length) {
        val nlIdx = src.indexOf('\n', lineStart)
        val lineEnd = if (nlIdx == -1) src.length else nlIdx
        val lineText = src.substring(lineStart, lineEnd)
        val trimmed = lineText.trim()

        if (trimmed == "$$") {
            inDisplayMath = !inDisplayMath
            emitHidden(lineStart, lineEnd)
        } else if (inDisplayMath) {
            if (lineEnd > lineStart) {
                emitReplaced(lineStart, lineEnd) { b ->
                    LatexMathFormatter.appendLatexMath(b, lineText, baseFontSize, accentColor)
                }
            }
        } else if (trimmed == "---" || trimmed == "___" || trimmed == "***") {
            emitReplaced(lineStart, lineEnd) { b ->
                b.pushStyle(SpanStyle(color = textColor.copy(alpha = 0.35f)))
                b.append("──────────")
                b.pop()
            }
        } else {
            var bodyStart = lineStart
            var headingStyle: SpanStyle? = null
            var blockquoteStyle: SpanStyle? = null

            // Check Heading (# .. ####)
            if (lineText.startsWith("#")) {
                var hashes = 0
                while (hashes < lineText.length && lineText[hashes] == '#') hashes++
                if (hashes in 1..4 && hashes < lineText.length && lineText[hashes].isWhitespace()) {
                    var spaceEnd = hashes
                    while (spaceEnd < lineText.length && lineText[spaceEnd].isWhitespace()) spaceEnd++
                    emitHidden(lineStart, lineStart + spaceEnd)
                    bodyStart = lineStart + spaceEnd
                    val factor = when (hashes) {
                        1 -> 1.30f
                        2 -> 1.20f
                        3 -> 1.12f
                        else -> 1.06f
                    }
                    val scaledSize = if (baseFontSize != TextUnit.Unspecified) {
                        (baseFontSize.value * factor).sp
                    } else {
                        TextUnit.Unspecified
                    }
                    headingStyle = SpanStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = scaledSize
                    )
                }
            } else {
                // Check bullet (- or * followed by space)
                var ws = 0
                while (ws < lineText.length && (lineText[ws] == ' ' || lineText[ws] == '\t')) ws++
                if (ws + 1 < lineText.length &&
                    (lineText[ws] == '-' || lineText[ws] == '*') &&
                    lineText[ws + 1] == ' '
                ) {
                    if (ws > 0) emitLiteral(lineStart, lineStart + ws)
                    emitReplaced(lineStart + ws, lineStart + ws + 2) { b ->
                        b.pushStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold))
                        b.append("• ")
                        b.pop()
                    }
                    bodyStart = lineStart + ws + 2
                } else if (lineText.startsWith(">")) {
                    val prefixLen = if (lineText.length >= 2 && lineText[1] == ' ') 2 else 1
                    emitReplaced(lineStart, lineStart + prefixLen) { b ->
                        b.pushStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold))
                        b.append("│ ")
                        b.pop()
                    }
                    bodyStart = lineStart + prefixLen
                    blockquoteStyle = SpanStyle(
                        fontStyle = FontStyle.Italic,
                        color = textColor.copy(alpha = 0.82f)
                    )
                }
            }

            val lineStyle = headingStyle ?: blockquoteStyle
            if (lineStyle != null) builder.pushStyle(lineStyle)
            emitInline(bodyStart, lineEnd)
            if (lineStyle != null) builder.pop()
        }

        if (nlIdx == -1) break
        emitLiteral(nlIdx, nlIdx + 1)
        lineStart = nlIdx + 1
    }

    val finalTransLen = builder.length
    origToTrans[src.length] = finalTransLen
    transToOrigList.add(src.length)
    val transToOrig = transToOrigList.toIntArray()

    val mapping = object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int {
            return origToTrans[offset.coerceIn(0, src.length)].coerceIn(0, finalTransLen)
        }

        override fun transformedToOriginal(offset: Int): Int {
            return transToOrig[offset.coerceIn(0, finalTransLen)].coerceIn(0, src.length)
        }
    }

    return TransformedText(builder.toAnnotatedString(), mapping)
}
