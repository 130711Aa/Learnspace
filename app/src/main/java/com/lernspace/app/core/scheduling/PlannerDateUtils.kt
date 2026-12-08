package com.lernspace.app.core.scheduling

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Pure JVM-safe date parsing, ISO LocalDate formatting, and overdue helpers (PRD Section 8.1, TASK-04, TASK-08, NFR-11).
 */
object PlannerDateUtils {

    private val isoDateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val legacyEnFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
    private val displayEnFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    private val monthMap: Map<String, Int> = mapOf(
        "jan" to 1, "january" to 1, "januari" to 1,
        "feb" to 2, "february" to 2, "februari" to 2,
        "mar" to 3, "march" to 3, "maret" to 3,
        "apr" to 4, "april" to 4,
        "may" to 5, "mei" to 5,
        "jun" to 6, "june" to 6, "juni" to 6,
        "jul" to 7, "july" to 7, "juli" to 7,
        "aug" to 8, "august" to 8, "agu" to 8, "agustus" to 8,
        "sep" to 9, "sept" to 9, "september" to 9,
        "oct" to 10, "october" to 10, "okt" to 10, "oktober" to 10,
        "nov" to 11, "november" to 11,
        "dec" to 12, "december" to 12, "des" to 12, "desember" to 12
    )

    fun toIsoDateString(date: LocalDate): String = date.format(isoDateFormatter)

    fun parseDueLocalDate(
        dueDate: String?,
        dueDayNumber: Int,
        referenceDate: LocalDate = LocalDate.now()
    ): LocalDate? {
        val raw = dueDate?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            // 1. ISO YYYY-MM-DD
            try {
                return LocalDate.parse(raw, isoDateFormatter)
            } catch (_: Exception) {}

            // 2. Relative keywords
            when (raw.lowercase(Locale.ENGLISH)) {
                "today", "hari ini" -> return referenceDate
                "tomorrow", "besok" -> return referenceDate.plusDays(1)
                "yesterday", "kemarin" -> return referenceDate.minusDays(1)
            }

            // 3. Legacy "MMM d, yyyy" (English)
            try {
                return LocalDate.parse(raw, legacyEnFormatter)
            } catch (_: Exception) {}

            // 4. "d MMM yyyy" with English or Indonesian month names
            val cleanTokens = raw.replace(",", " ").trim().split(Regex("\\s+"))
            if (cleanTokens.size == 3) {
                val dayFirst = cleanTokens[0].toIntOrNull()
                val monthFromSecond = monthMap[cleanTokens[1].lowercase(Locale.ENGLISH)]
                val yearThird = cleanTokens[2].toIntOrNull()
                if (dayFirst != null && monthFromSecond != null && yearThird != null) {
                    return safeLocalDate(yearThird, monthFromSecond, dayFirst)
                }

                val monthFromFirst = monthMap[cleanTokens[0].lowercase(Locale.ENGLISH)]
                val daySecond = cleanTokens[1].toIntOrNull()
                if (monthFromFirst != null && daySecond != null && yearThird != null) {
                    return safeLocalDate(yearThird, monthFromFirst, daySecond)
                }
            }
        }

        // 5. Fallback using dueDayNumber in referenceDate's month
        if (dueDayNumber in 1..31) {
            val ym = YearMonth.from(referenceDate)
            return ym.atDay(dueDayNumber.coerceAtMost(ym.lengthOfMonth()))
        }
        return null
    }

    private fun safeLocalDate(year: Int, month: Int, day: Int): LocalDate? {
        return try {
            val ym = YearMonth.of(year, month)
            ym.atDay(day.coerceIn(1, ym.lengthOfMonth()))
        } catch (_: Exception) {
            null
        }
    }

    fun formatDueDateDisplay(
        dueDate: String?,
        dueDayNumber: Int,
        referenceDate: LocalDate = LocalDate.now()
    ): String {
        val parsed = parseDueLocalDate(dueDate, dueDayNumber, referenceDate)
            ?: return dueDate?.takeIf { it.isNotBlank() } ?: "No Date"
        return when (parsed) {
            referenceDate -> "Today"
            referenceDate.plusDays(1) -> "Tomorrow"
            referenceDate.minusDays(1) -> "Yesterday"
            else -> parsed.format(displayEnFormatter)
        }
    }

    fun parseDueTime(dueTime: String?): LocalTime {
        val raw = dueTime?.trim().orEmpty()
        if (raw.isEmpty()) return LocalTime.of(23, 59)
        val parts = raw.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 23
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 59
        return LocalTime.of(h, m)
    }

    fun computeDueAtEpochMillis(
        dueDate: LocalDate,
        dueTime: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val time = parseDueTime(dueTime)
        return LocalDateTime.of(dueDate, time).atZone(zoneId).toInstant().toEpochMilli()
    }

    fun isTaskOverdue(
        dueDate: LocalDate?,
        dueTime: String,
        isCompleted: Boolean,
        status: String = "TODO",
        nowDate: LocalDate = LocalDate.now(),
        nowTime: LocalTime = LocalTime.now()
    ): Boolean {
        if (isCompleted || status.equals("COMPLETED", ignoreCase = true) || status.equals("CANCELLED", ignoreCase = true)) {
            return false
        }
        if (dueDate == null) return false
        if (dueDate.isBefore(nowDate)) return true
        if (dueDate == nowDate) {
            val parsedTime = parseDueTime(dueTime)
            return parsedTime.isBefore(nowTime)
        }
        return false
    }

    fun daysUntilDue(
        dueDate: LocalDate?,
        today: LocalDate = LocalDate.now()
    ): Long? {
        if (dueDate == null) return null
        return ChronoUnit.DAYS.between(today, dueDate)
    }

    fun isNearDue(
        dueDate: LocalDate?,
        isCompleted: Boolean,
        status: String = "TODO",
        today: LocalDate = LocalDate.now()
    ): Boolean {
        if (isCompleted || status.equals("COMPLETED", ignoreCase = true) || status.equals("CANCELLED", ignoreCase = true)) {
            return false
        }
        val days = daysUntilDue(dueDate, today) ?: return false
        return days in 0L..2L
    }
}

/**
 * Pure JVM-safe time-slot snapping, drag-to-reschedule math, and conflict detection (CAL-08, CAL-10).
 */
object ScheduleMathUtils {

    data class TimeBlockInterval(
        val id: String,
        val startMinutes: Int,
        val endMinutes: Int
    )

    fun parseTimeHHmm(timeStr: String): Int {
        val parts = timeStr.trim().split(":")
        val h = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 8
        val m = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
        return (h * 60 + m).coerceIn(0, 23 * 60 + 59)
    }

    fun formatTimeHHmm(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        val h = clamped / 60
        val m = clamped % 60
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun snapMinutes(
        rawMinutes: Int,
        stepMinutes: Int = 15,
        minMinutes: Int = 6 * 60,
        maxMinutes: Int = 23 * 60 + 45
    ): Int {
        val safeStep = stepMinutes.coerceAtLeast(1)
        val rounded = kotlin.math.round(rawMinutes.toDouble() / safeStep).toInt() * safeStep
        return rounded.coerceIn(minMinutes, maxMinutes.coerceAtLeast(minMinutes))
    }

    fun rescheduleTimeRange(
        originalStartMins: Int,
        originalEndMins: Int,
        deltaMinutes: Int,
        stepMinutes: Int = 15,
        minStartMins: Int = 6 * 60,
        maxEndMins: Int = 23 * 60 + 45
    ): Pair<Int, Int> {
        val safeDuration = (originalEndMins - originalStartMins).coerceAtLeast(stepMinutes)
        val maxAllowedStart = (maxEndMins - safeDuration).coerceAtLeast(minStartMins)
        val newStart = snapMinutes(
            rawMinutes = originalStartMins + deltaMinutes,
            stepMinutes = stepMinutes,
            minMinutes = minStartMins,
            maxMinutes = maxAllowedStart
        )
        val newEnd = (newStart + safeDuration).coerceAtMost(maxEndMins)
        return newStart to newEnd
    }

    fun resizeEndTime(
        startMins: Int,
        originalEndMins: Int,
        deltaMinutes: Int,
        stepMinutes: Int = 15,
        minDurationMins: Int = 15,
        maxEndMins: Int = 23 * 60 + 45
    ): Int {
        val minEnd = (startMins + minDurationMins).coerceAtMost(maxEndMins)
        return snapMinutes(
            rawMinutes = originalEndMins + deltaMinutes,
            stepMinutes = stepMinutes,
            minMinutes = minEnd,
            maxMinutes = maxEndMins
        )
    }

    fun hasOverlap(startA: Int, endA: Int, startB: Int, endB: Int): Boolean {
        return maxOf(startA, startB) < minOf(endA, endB)
    }

    fun findConflictingIds(
        targetId: String,
        targetStart: Int,
        targetEnd: Int,
        others: List<TimeBlockInterval>
    ): Set<String> {
        return others.asSequence()
            .filter { it.id != targetId && hasOverlap(targetStart, targetEnd, it.startMinutes, it.endMinutes) }
            .map { it.id }
            .toSet()
    }
}
