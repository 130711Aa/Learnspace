package com.lernspace.app.core.scheduling

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class HybridStudySchedulerTest {

    private val zone = ZoneId.of("UTC")
    private val scheduler = HybridStudyScheduler(zone)

    @Test
    fun findAvailableSlots_avoidsPastAndOccupiedBlocksWithBuffer() {
        val day = LocalDate.of(2026, 12, 8) // Tuesday (ISO 2)
        val nowMillis = LocalDateTime.of(day, LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli()

        // Existing event from 09:00 to 11:00
        val eventStart = LocalDateTime.of(day, LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli()
        val eventEnd = LocalDateTime.of(day, LocalTime.of(11, 0)).atZone(zone).toInstant().toEpochMilli()

        // Existing study session from 12:30 to 13:30
        val sessionStart = LocalDateTime.of(day, LocalTime.of(12, 30)).atZone(zone).toInstant().toEpochMilli()
        val sessionEnd = LocalDateTime.of(day, LocalTime.of(13, 30)).atZone(zone).toInstant().toEpochMilli()

        val request = SchedulerRequest(
            subjectId = "sub1",
            topicId = "top1",
            preferredSessionLengthMinutes = 60,
            startDate = day,
            endDate = day,
            startHourOfDay = 8,
            endHourOfDay = 16,
            bufferMinutes = 15,
            allowedDaysOfWeek = setOf(2),
            maxSuggestions = 5
        )

        val slots = scheduler.findAvailableSlots(
            request = request,
            existingEvents = listOf(TimeInterval(eventStart, eventEnd)),
            existingSessions = listOf(TimeInterval(sessionStart, sessionEnd)),
            nowEpochMillis = nowMillis
        )

        assertTrue(slots.isNotEmpty())
        val firstStart = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(slots.first().startEpochMillis), zone)
        // First valid slot after 11:00 + 15m buffer = 11:15 (ends 12:15, leaving 15m buffer before 12:30!)
        assertEquals(LocalTime.of(11, 15), firstStart.toLocalTime())

        // Every slot must be >= nowMillis + 15m and must not violate buffer around event or session
        slots.forEach { slot ->
            assertTrue(slot.startEpochMillis >= nowMillis + 15 * 60_000L)
            assertTrue(slot.endEpochMillis <= LocalDateTime.of(day, LocalTime.of(16, 0)).atZone(zone).toInstant().toEpochMilli())
        }
    }

    @Test
    fun findAvailableSlots_respectsAllowedDaysOfWeek() {
        val tuesday = LocalDate.of(2026, 12, 8) // ISO 2
        val thursday = LocalDate.of(2026, 12, 10) // ISO 4
        val nowMillis = LocalDateTime.of(tuesday, LocalTime.of(7, 0)).atZone(zone).toInstant().toEpochMilli()

        val request = SchedulerRequest(
            subjectId = null,
            topicId = null,
            preferredSessionLengthMinutes = 45,
            startDate = tuesday,
            endDate = thursday,
            startHourOfDay = 9,
            endHourOfDay = 12,
            bufferMinutes = 15,
            allowedDaysOfWeek = setOf(4), // Only Thursday allowed
            maxSuggestions = 2
        )

        val slots = scheduler.findAvailableSlots(request, emptyList(), emptyList(), nowMillis)
        assertEquals(2, slots.size)
        slots.forEach { slot ->
            val date = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(slot.startEpochMillis), zone).toLocalDate()
            assertEquals(thursday, date)
        }
    }
}
