package com.lernspace.app.widget

import com.lernspace.app.data.local.entity.CalendarEventEntity
import com.lernspace.app.data.local.entity.FlashcardEntity
import com.lernspace.app.data.local.entity.TaskEntity

data class WidgetScheduleRow(
    val time: String,
    val title: String
)

data class WidgetSnapshot(
    val dueFlashcardsCount: Int,
    val pendingTasksCount: Int,
    val activeNotesCount: Int,
    val todaySchedule: List<WidgetScheduleRow>
)

object LearnspaceWidgetCalculator {

    fun countDueFlashcards(cards: List<FlashcardEntity>, nowMillis: Long): Int {
        return cards.count { it.nextReviewAt <= nowMillis }
    }

    fun countPendingTasks(tasks: List<TaskEntity>): Int {
        return tasks.count { task ->
            task.archivedAt == null &&
                task.status != "COMPLETED" &&
                task.status != "CANCELLED"
        }
    }

    fun buildTodaySchedule(
        events: List<CalendarEventEntity>,
        todayDayOfWeek: Int,
        maxItems: Int = 6
    ): List<WidgetScheduleRow> {
        val todaysEvents = events.filter { event ->
            if (event.isCompleted) return@filter false
            if (event.isWeeklyClass) {
                event.dayOfWeek == todayDayOfWeek
            } else {
                event.dayOffset == 0
            }
        }.sortedBy { it.startTime }

        return todaysEvents
            .distinctBy { "${it.startTime}|${it.title}|${it.subjectName}" }
            .take(maxItems)
            .map { event ->
                val baseTitle = event.subjectName?.takeIf { it.isNotBlank() && event.isWeeklyClass }
                    ?: event.title
                val roomSuffix = event.locationOrRoom?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
                WidgetScheduleRow(
                    time = event.startTime.ifBlank { "--:--" },
                    title = "$baseTitle$roomSuffix"
                )
            }
    }
}
