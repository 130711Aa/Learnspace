package com.lernspace.app.core.scheduling

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class TimeInterval(
    val startEpochMillis: Long,
    val endEpochMillis: Long
)

data class StudySlotSuggestion(
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val durationMinutes: Int,
    val subjectId: String?,
    val topicId: String?,
    val reason: String,
    val isRecommended: Boolean = true
)

data class SchedulerRequest(
    val subjectId: String?,
    val topicId: String?,
    val targetDurationMinutes: Int = 60,
    val preferredSessionLengthMinutes: Int = 45,
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now().plusDays(7),
    val startHourOfDay: Int = 9,
    val endHourOfDay: Int = 21,
    val bufferMinutes: Int = 15,
    val allowedDaysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val maxSuggestions: Int = 5
)

/**
 * Deterministic Rule-Based Hybrid Study Scheduler (PRD Section 9)
 *
 * Rules:
 * 1. Never schedule in the past.
 * 2. Never overlap protected calendar events.
 * 3. Never overlap existing study sessions.
 * 4. Respect preferred study windows and buffers.
 * 5. Deterministic, transparent, and explainable suggestions.
 */
class HybridStudyScheduler(
    private val zoneId: ZoneId = ZoneId.systemDefault()
) {
    fun findAvailableSlots(
        request: SchedulerRequest,
        existingEvents: List<TimeInterval>,
        existingSessions: List<TimeInterval>,
        nowEpochMillis: Long = System.currentTimeMillis()
    ): List<StudySlotSuggestion> {
        if (request.endHourOfDay <= request.startHourOfDay || request.preferredSessionLengthMinutes <= 0) {
            return emptyList()
        }
        val occupiedBlocks = (existingEvents + existingSessions).sortedBy { it.startEpochMillis }
        val suggestions = mutableListOf<StudySlotSuggestion>()
        val maxResults = request.maxSuggestions.coerceAtLeast(1)

        var currentDate = request.startDate
        while (!currentDate.isAfter(request.endDate)) {
            if (currentDate.dayOfWeek.value !in request.allowedDaysOfWeek) {
                currentDate = currentDate.plusDays(1)
                continue
            }

            val windowStart = LocalDateTime.of(currentDate, LocalTime.of(request.startHourOfDay.coerceIn(0, 23), 0))
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()
            val endHourClamped = request.endHourOfDay.coerceIn(1, 24)
            val windowEnd = if (endHourClamped == 24) {
                LocalDateTime.of(currentDate.plusDays(1), LocalTime.MIDNIGHT).atZone(zoneId).toInstant().toEpochMilli()
            } else {
                LocalDateTime.of(currentDate, LocalTime.of(endHourClamped, 0)).atZone(zoneId).toInstant().toEpochMilli()
            }

            var candidateStart = maxOf(windowStart, nowEpochMillis + (15 * 60 * 1000L))
            val targetSlotDurationMillis = request.preferredSessionLengthMinutes * 60 * 1000L

            while (candidateStart + targetSlotDurationMillis <= windowEnd) {
                val candidateEnd = candidateStart + targetSlotDurationMillis

                // Check conflict with existing occupied blocks
                val conflict = occupiedBlocks.any { occupied ->
                    val bufferedStart = occupied.startEpochMillis - (request.bufferMinutes * 60 * 1000L)
                    val bufferedEnd = occupied.endEpochMillis + (request.bufferMinutes * 60 * 1000L)
                    maxOf(candidateStart, bufferedStart) < minOf(candidateEnd, bufferedEnd)
                }

                if (!conflict) {
                    val isFirstSlot = suggestions.isEmpty()
                    suggestions.add(
                        StudySlotSuggestion(
                            startEpochMillis = candidateStart,
                            endEpochMillis = candidateEnd,
                            durationMinutes = request.preferredSessionLengthMinutes,
                            subjectId = request.subjectId,
                            topicId = request.topicId,
                            reason = if (isFirstSlot) {
                                "Slot optimal tercepat sesuai jam luang (${request.bufferMinutes}m jeda)"
                            } else {
                                "Slot bebas bentrok (${request.bufferMinutes}m jeda)"
                            },
                            isRecommended = isFirstSlot
                        )
                    )
                    // Move past this suggested slot + buffer
                    candidateStart = candidateEnd + (request.bufferMinutes * 60 * 1000L)
                } else {
                    // Advance candidate start by 15 mins to search next candidate window accurately
                    candidateStart += 15 * 60 * 1000L
                }

                if (suggestions.size >= maxResults) break
            }

            if (suggestions.size >= maxResults) break
            currentDate = currentDate.plusDays(1)
        }

        return suggestions
    }
}

