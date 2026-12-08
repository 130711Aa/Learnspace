package com.lernspace.app.core.scheduling

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleMathUtilsTest {

    @Test
    fun snapMinutes_snapsToNearestStepAndClampsBounds() {
        assertEquals(8 * 60, ScheduleMathUtils.snapMinutes(8 * 60 + 7))
        assertEquals(8 * 60 + 15, ScheduleMathUtils.snapMinutes(8 * 60 + 8))
        assertEquals(6 * 60, ScheduleMathUtils.snapMinutes(4 * 60, minMinutes = 6 * 60, maxMinutes = 22 * 60))
        assertEquals(22 * 60, ScheduleMathUtils.snapMinutes(23 * 60, minMinutes = 6 * 60, maxMinutes = 22 * 60))
    }

    @Test
    fun rescheduleTimeRange_preservesDurationAndClamps() {
        val (newS, newE) = ScheduleMathUtils.rescheduleTimeRange(
            originalStartMins = 9 * 60,
            originalEndMins = 10 * 60 + 30,
            deltaMinutes = 22,
            stepMinutes = 15,
            minStartMins = 6 * 60,
            maxEndMins = 22 * 60
        )
        assertEquals(9 * 60 + 15, newS)
        assertEquals(10 * 60 + 45, newE)

        val (clampedS, clampedE) = ScheduleMathUtils.rescheduleTimeRange(
            originalStartMins = 20 * 60,
            originalEndMins = 21 * 60,
            deltaMinutes = 180,
            stepMinutes = 15,
            minStartMins = 6 * 60,
            maxEndMins = 22 * 60
        )
        assertEquals(21 * 60, clampedS)
        assertEquals(22 * 60, clampedE)
    }

    @Test
    fun resizeEndTime_enforcesMinDurationAndSnap() {
        val resized = ScheduleMathUtils.resizeEndTime(
            startMins = 10 * 60,
            originalEndMins = 11 * 60,
            deltaMinutes = 17,
            stepMinutes = 15,
            minDurationMins = 15,
            maxEndMins = 22 * 60
        )
        assertEquals(11 * 60 + 15, resized)

        val minClamped = ScheduleMathUtils.resizeEndTime(
            startMins = 10 * 60,
            originalEndMins = 10 * 60 + 30,
            deltaMinutes = -120,
            stepMinutes = 15,
            minDurationMins = 15,
            maxEndMins = 22 * 60
        )
        assertEquals(10 * 60 + 15, minClamped)
    }

    @Test
    fun overlapAndConflictDetection_handlesAdjacentAndOverlappingBlocks() {
        // Adjacent intervals [08:00-09:00] and [09:00-10:00] must NOT overlap
        assertFalse(ScheduleMathUtils.hasOverlap(8 * 60, 9 * 60, 9 * 60, 10 * 60))
        // Partial overlap [08:00-09:30] and [09:00-10:00]
        assertTrue(ScheduleMathUtils.hasOverlap(8 * 60, 9 * 60 + 30, 9 * 60, 10 * 60))

        val blocks = listOf(
            ScheduleMathUtils.TimeBlockInterval("a", 8 * 60, 9 * 60),
            ScheduleMathUtils.TimeBlockInterval("b", 8 * 60 + 30, 9 * 60 + 30),
            ScheduleMathUtils.TimeBlockInterval("c", 9 * 60 + 30, 10 * 60 + 30)
        )
        val conflictsForA = ScheduleMathUtils.findConflictingIds("a", 8 * 60, 9 * 60, blocks)
        assertEquals(setOf("b"), conflictsForA)
    }
}
