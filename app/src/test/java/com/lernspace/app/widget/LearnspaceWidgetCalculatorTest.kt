package com.lernspace.app.widget

import com.lernspace.app.data.local.entity.CalendarEventEntity
import com.lernspace.app.data.local.entity.FlashcardEntity
import com.lernspace.app.data.local.entity.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class LearnspaceWidgetCalculatorTest {

    @Test
    fun `countDueFlashcards counts only cards at or before now`() {
        val now = 1_000_000L
        val cards = listOf(
            FlashcardEntity(id = "1", deckId = "d1", front = "A", back = "1", nextReviewAt = 900_000L),
            FlashcardEntity(id = "2", deckId = "d1", front = "B", back = "2", nextReviewAt = 1_000_000L),
            FlashcardEntity(id = "3", deckId = "d1", front = "C", back = "3", nextReviewAt = 1_500_000L)
        )
        assertEquals(2, LearnspaceWidgetCalculator.countDueFlashcards(cards, now))
    }

    @Test
    fun `countPendingTasks excludes completed cancelled and archived tasks`() {
        val tasks = listOf(
            TaskEntity(id = "1", title = "Active TODO", status = "TODO"),
            TaskEntity(id = "2", title = "Active In Progress", status = "IN_PROGRESS"),
            TaskEntity(id = "3", title = "Done", status = "COMPLETED"),
            TaskEntity(id = "4", title = "Cancelled", status = "CANCELLED"),
            TaskEntity(id = "5", title = "Archived", status = "TODO", archivedAt = 12345L)
        )
        assertEquals(2, LearnspaceWidgetCalculator.countPendingTasks(tasks))
    }

    @Test
    fun `buildTodaySchedule filters sorts deduplicates and limits items`() {
        val events = listOf(
            CalendarEventEntity(
                id = "e1",
                title = "Physics Lecture",
                subjectName = "Physics",
                startTime = "13:00",
                dayOfWeek = 1,
                isWeeklyClass = true,
                locationOrRoom = "R.301"
            ),
            CalendarEventEntity(
                id = "e2",
                title = "Calculus",
                subjectName = "Calculus II",
                startTime = "08:30",
                dayOfWeek = 1,
                isWeeklyClass = true,
                locationOrRoom = "Lab A"
            ),
            CalendarEventEntity(
                id = "e3",
                title = "Tuesday Class",
                subjectName = "Chemistry",
                startTime = "07:00",
                dayOfWeek = 2,
                isWeeklyClass = true
            ),
            CalendarEventEntity(
                id = "e4",
                title = "Study Session",
                startTime = "10:00",
                dayOffset = 0,
                isWeeklyClass = false
            ),
            CalendarEventEntity(
                id = "e5",
                title = "Completed Task",
                startTime = "09:00",
                dayOffset = 0,
                isWeeklyClass = false,
                isCompleted = true
            ),
            CalendarEventEntity(
                id = "e6",
                title = "Evening Review",
                startTime = "19:00",
                dayOffset = 0,
                isWeeklyClass = false
            )
        )

        val rows = LearnspaceWidgetCalculator.buildTodaySchedule(events, todayDayOfWeek = 1, maxItems = 3)
        assertEquals(3, rows.size)
        assertEquals("08:30", rows[0].time)
        assertEquals("Calculus II • Lab A", rows[0].title)
        assertEquals("10:00", rows[1].time)
        assertEquals("Study Session", rows[1].title)
        assertEquals("13:00", rows[2].time)
        assertEquals("Physics • R.301", rows[2].title)
    }
}
