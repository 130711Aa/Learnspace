package com.lernspace.app.ui.workspace.redpen

import com.lernspace.app.data.local.AppLanguage

data class RedPenParsedResult(
    val overallVerdict: RedPenOverallVerdict,
    val summary: String,
    val annotations: List<RedPenAnnotation>,
    val defaultActiveLineNumber: Int?
)

/**
 * Pure Kotlin parser for Socratic Red Pen JSON responses (no Android org.json dependency
 * so it runs identically in Android runtime and plain JVM unit tests).
 */
object RedPenAiAnalyzer {

    fun parseResponse(
        rawJson: String,
        clusteredLines: List<RedPenClusteredLine>,
        language: AppLanguage = AppLanguage.INDONESIAN
    ): Result<RedPenParsedResult> {
        if (clusteredLines.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tidak ada baris untuk dipetakan."))
        }

        val cleaned = extractJsonObject(rawJson)
            ?: return Result.failure(IllegalStateException("Respons Red Pen tidak memuat JSON valid."))

        return try {
            val root = SimpleJsonReader(cleaned).parseValue() as? Map<*, *>
                ?: return Result.failure(IllegalStateException("Root JSON Red Pen bukan objek."))

            val verdict = parseVerdict(firstString(root, "overallVerdict", "overall_verdict", "verdict"))
            val summary = firstString(root, "summary", "overallSummary", "overall_summary")

            val lineByNumber = clusteredLines.associateBy { it.lineNumber }
            val maxLine = clusteredLines.size
            val deduped = LinkedHashMap<Int, RedPenLineFeedback>()

            val linesList = firstList(root, "lines", "steps", "results")
            if (linesList != null) {
                for (entry in linesList) {
                    val obj = entry as? Map<*, *> ?: continue
                    val lineNum = parseLineNumber(
                        firstValue(obj, "lineNumber", "line_number", "line", "step", "id")
                    ) ?: continue
                    if (lineNum !in 1..maxLine || !lineByNumber.containsKey(lineNum)) continue

                    val readText = firstString(obj, "readText", "read_text", "expression", "text")
                        .replace(Regex("""\s*\n+\s*"""), " · ")
                        .trim()
                    val severity = parseSeverity(firstString(obj, "severity", "status"))
                    val rawShortLabel = firstString(obj, "shortLabel", "short_label", "label")
                    val shortLabel = localizeShortLabel(rawShortLabel, severity, language)
                    val socraticHint = firstString(obj, "socraticHint", "socratic_hint", "hint", "feedback")
                    val deeperHint = firstString(obj, "deeperHint", "deeper_hint")
                    val conceptTag = firstString(obj, "conceptTag", "concept_tag", "concept")

                    val feedback = RedPenLineFeedback(
                        lineNumber = lineNum,
                        severity = severity,
                        shortLabel = shortLabel,
                        socraticHint = socraticHint.ifBlank { shortLabel },
                        deeperHint = deeperHint,
                        conceptTag = conceptTag,
                        readText = readText
                    )

                    val existing = deduped[lineNum]
                    if (existing == null || severityRank(feedback.severity) > severityRank(existing.severity)) {
                        deduped[lineNum] = feedback
                    }
                }
            }

            // When AI declares ALL_CORRECT with no errors/warnings, ensure every clustered line has a clean CORRECT badge
            val hasAnyIssue = deduped.values.any {
                it.severity == RedPenSeverity.ERROR || it.severity == RedPenSeverity.WARNING
            }
            if (verdict == RedPenOverallVerdict.ALL_CORRECT && !hasAnyIssue) {
                val validLabel = defaultLabelFor(RedPenSeverity.CORRECT, language)
                val validHint = if (language == AppLanguage.ENGLISH) {
                    "This step is mathematically valid."
                } else {
                    "Langkah ini sudah benar secara matematis."
                }
                for (line in clusteredLines) {
                    if (!deduped.containsKey(line.lineNumber)) {
                        deduped[line.lineNumber] = RedPenLineFeedback(
                            lineNumber = line.lineNumber,
                            severity = RedPenSeverity.CORRECT,
                            shortLabel = validLabel,
                            socraticHint = validHint
                        )
                    }
                }
            }

            val annotations = deduped.values
                .sortedBy { it.lineNumber }
                .mapNotNull { fb ->
                    lineByNumber[fb.lineNumber]?.let { line ->
                        RedPenAnnotation(line = line, feedback = fb)
                    }
                }

            val defaultActive = annotations.firstOrNull { it.feedback.severity == RedPenSeverity.ERROR }?.line?.lineNumber
                ?: annotations.firstOrNull { it.feedback.severity == RedPenSeverity.WARNING }?.line?.lineNumber

            val hasErrors = annotations.any { it.feedback.severity == RedPenSeverity.ERROR }
            val hasWarnings = annotations.any { it.feedback.severity == RedPenSeverity.WARNING }
            val resolvedVerdict = when {
                hasErrors -> RedPenOverallVerdict.NEEDS_FIX
                hasWarnings && verdict == RedPenOverallVerdict.ALL_CORRECT -> RedPenOverallVerdict.INCOMPLETE
                annotations.isNotEmpty() && !hasWarnings && verdict != RedPenOverallVerdict.INCOMPLETE ->
                    RedPenOverallVerdict.ALL_CORRECT
                else -> verdict
            }

            Result.success(
                RedPenParsedResult(
                    overallVerdict = resolvedVerdict,
                    summary = summary,
                    annotations = annotations,
                    defaultActiveLineNumber = defaultActive
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Gagal membaca analisis Red Pen: ${e.message}", e))
        }
    }

    private fun firstValue(map: Map<*, *>, vararg keys: String): Any? {
        for (k in keys) {
            val v = map[k]
            if (v != null) return v
        }
        return null
    }

    private fun firstString(map: Map<*, *>, vararg keys: String): String {
        for (k in keys) {
            val v = map[k] as? String
            if (!v.isNullOrBlank()) return v.trim()
        }
        return ""
    }

    private fun firstList(map: Map<*, *>, vararg keys: String): List<*>? {
        for (k in keys) {
            val v = map[k] as? List<*>
            if (v != null) return v
        }
        return null
    }

    private fun extractJsonObject(raw: String): String? {
        var text = raw.trim()
        if (text.startsWith("```")) {
            val firstNewline = text.indexOf('\n')
            if (firstNewline != -1) {
                text = text.substring(firstNewline + 1)
            }
            val closingFence = text.lastIndexOf("```")
            if (closingFence != -1) {
                text = text.substring(0, closingFence)
            }
            text = text.trim()
        }
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return text.substring(start, end + 1)
    }

    private fun parseLineNumber(rawValue: Any?): Int? {
        return when (rawValue) {
            is Number -> rawValue.toInt().takeIf { it > 0 }
            is String -> {
                val digits = Regex("""\d+""").find(rawValue.trim())?.value
                digits?.toIntOrNull()?.takeIf { it > 0 }
            }
            else -> null
        }
    }

    private fun parseVerdict(raw: String): RedPenOverallVerdict {
        return when (raw.trim().uppercase()) {
            "ALL_CORRECT", "CORRECT" -> RedPenOverallVerdict.ALL_CORRECT
            "NEEDS_FIX", "ERROR", "INCORRECT" -> RedPenOverallVerdict.NEEDS_FIX
            "INCOMPLETE", "PARTIAL" -> RedPenOverallVerdict.INCOMPLETE
            "UNCLEAR" -> RedPenOverallVerdict.UNCLEAR
            else -> RedPenOverallVerdict.NEEDS_FIX
        }
    }

    private fun parseSeverity(raw: String): RedPenSeverity {
        return when (raw.trim().uppercase()) {
            "ERROR", "WRONG", "INCORRECT" -> RedPenSeverity.ERROR
            "WARNING", "WARN", "PROPAGATED", "CHECK" -> RedPenSeverity.WARNING
            "CORRECT", "OK", "VALID", "GIVEN", "INFO", "NEUTRAL", "SETUP", "STEP" -> RedPenSeverity.CORRECT
            else -> RedPenSeverity.CORRECT
        }
    }

    private fun severityRank(severity: RedPenSeverity): Int = when (severity) {
        RedPenSeverity.ERROR -> 3
        RedPenSeverity.WARNING -> 2
        RedPenSeverity.CORRECT -> 1
    }

    private fun localizeShortLabel(
        rawLabel: String,
        severity: RedPenSeverity,
        language: AppLanguage
    ): String {
        if (rawLabel.isBlank()) return defaultLabelFor(severity, language)
        if (language == AppLanguage.ENGLISH) {
            return when (rawLabel.lowercase()) {
                "perlu dicek", "perlu diperbaiki" -> "Needs check"
                "perhatikan baris ini" -> "Check this line"
                "langkah benar", "langkah valid" -> "Valid step"
                else -> rawLabel
            }
        }
        return when (rawLabel.lowercase()) {
            "needs check" -> "Perlu dicek"
            "check this line" -> "Perhatikan baris ini"
            "valid step" -> "Langkah benar"
            else -> rawLabel
        }
    }

    private fun defaultLabelFor(severity: RedPenSeverity, language: AppLanguage): String {
        return if (language == AppLanguage.ENGLISH) {
            when (severity) {
                RedPenSeverity.ERROR -> "Needs check"
                RedPenSeverity.WARNING -> "Check this line"
                RedPenSeverity.CORRECT -> "Valid step"
            }
        } else {
            when (severity) {
                RedPenSeverity.ERROR -> "Perlu dicek"
                RedPenSeverity.WARNING -> "Perhatikan baris ini"
                RedPenSeverity.CORRECT -> "Langkah benar"
            }
        }
    }

    /**
     * Minimal RFC-8259 JSON parser in pure Kotlin.
     */
    private class SimpleJsonReader(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) throw IllegalStateException("Unexpected end of JSON")
            return when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalStateException("Unexpected char '$ch' at $pos")
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWhitespace()
                if (pos >= src.length || src[pos] != '"') {
                    throw IllegalStateException("Expected key at $pos")
                }
                val key = parseString()
                skipWhitespace()
                if (pos >= src.length || src[pos] != ':') {
                    throw IllegalStateException("Expected ':' at $pos")
                }
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                    continue
                }
                if (pos < src.length && src[pos] == '}') {
                    pos++
                    return map
                }
                throw IllegalStateException("Expected ',' or '}' at $pos")
            }
            throw IllegalStateException("Unterminated object")
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                    continue
                }
                if (pos < src.length && src[pos] == ']') {
                    pos++
                    return list
                }
                throw IllegalStateException("Expected ',' or ']' at $pos")
            }
            throw IllegalStateException("Unterminated array")
        }

        private fun parseString(): String {
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalStateException("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) throw IllegalStateException("Bad unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalStateException("Unterminated string")
        }

        private fun parseBoolean(): Boolean {
            return if (src.startsWith("true", pos)) {
                pos += 4
                true
            } else if (src.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw IllegalStateException("Invalid boolean at $pos")
            }
        }

        private fun parseNull(): Any? {
            if (src.startsWith("null", pos)) {
                pos += 4
                return null
            }
            throw IllegalStateException("Invalid null at $pos")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            while (pos < src.length && src[pos] in '0'..'9') pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
