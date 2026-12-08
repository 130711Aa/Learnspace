package com.lernspace.app.core.scheduling

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PlannerDateUtilsTest {

    private val refDate = LocalDate.of(2026, 12, 8)

    @Test
    fun parseDueLocalDate_parsesIsoAndRelativeAndLegacyFormats() {
        assertEquals(LocalDate.of(2026, 12, 15), PlannerDateUtils.parseDueLocalDate("2026-12-15", 1, refDate))
        assertEquals(refDate, PlannerDateUtils.parseDueLocalDate("Today", 1, refDate))
        assertEquals(refDate.plusDays(1), PlannerDateUtils.parseDueLocalDate("Tomorrow", 1, refDate))
        assertEquals(LocalDate.of(2026, 11, 12), PlannerDateUtils.parseDueLocalDate("Nov 12, 2026", 12, refDate))
        assertEquals(LocalDate.of(2026, 8, 20), PlannerDateUtils.parseDueLocalDate("20 Agu 2026", 20, refDate))
        assertEquals(LocalDate.of(2026, 12, 25), PlannerDateUtils.parseDueLocalDate("", 25, refDate))
        assertNull(PlannerDateUtils.parseDueLocalDate("", 0, refDate))
    }

    @Test
    fun isTaskOverdue_respectsDateTimeAndStatus() {
        val nowTime = LocalTime.of(14, 0)

        // Past date -> overdue if not completed/cancelled
        assertTrue(
            PlannerDateUtils.isTaskOverdue(
                dueDate = LocalDate.of(2026, 12, 7),
                dueTime = "23:59",
                isCompleted = false,
                status = "TODO",
                nowDate = refDate,
                nowTime = nowTime
            )
        )

        // Today, past time -> overdue
        assertTrue(
            PlannerDateUtils.isTaskOverdue(
                dueDate = refDate,
                dueTime = "13:30",
                isCompleted = false,
                status = "IN_PROGRESS",
                nowDate = refDate,
                nowTime = nowTime
            )
        )

        // Today, future time -> not overdue
        assertFalse(
            PlannerDateUtils.isTaskOverdue(
                dueDate = refDate,
                dueTime = "23:59",
                isCompleted = false,
                status = "TODO",
                nowDate = refDate,
                nowTime = nowTime
            )
        )

        // Completed or cancelled -> never overdue even if past date
        assertFalse(
            PlannerDateUtils.isTaskOverdue(
                dueDate = LocalDate.of(2026, 12, 1),
                dueTime = "08:00",
                isCompleted = true,
                status = "COMPLETED",
                nowDate = refDate,
                nowTime = nowTime
            )
        )
        assertFalse(
            PlannerDateUtils.isTaskOverdue(
                dueDate = LocalDate.of(2026, 12, 1),
                dueTime = "08:00",
                isCompleted = false,
                status = "CANCELLED",
                nowDate = refDate,
                nowTime = nowTime
            )
        )
    }

    @Test
    fun formatDueDateDisplay_and_isNearDue_behaveCorrectly() {
        assertEquals("Today", PlannerDateUtils.formatDueDateDisplay("2026-12-08", 8, refDate))
        assertEquals("Tomorrow", PlannerDateUtils.formatDueDateDisplay("2026-12-09", 9, refDate))
        assertEquals("15 Dec 2026", PlannerDateUtils.formatDueDateDisplay("2026-12-15", 15, refDate))

        assertTrue(PlannerDateUtils.isNearDue(refDate, isCompleted = false, status = "TODO", today = refDate))
        assertTrue(PlannerDateUtils.isNearDue(refDate.plusDays(2), isCompleted = false, status = "TODO", today = refDate))
        assertFalse(PlannerDateUtils.isNearDue(refDate.plusDays(3), isCompleted = false, status = "TODO", today = refDate))
        assertFalse(PlannerDateUtils.isNearDue(refDate.minusDays(1), isCompleted = false, status = "TODO", today = refDate))
    }
}
