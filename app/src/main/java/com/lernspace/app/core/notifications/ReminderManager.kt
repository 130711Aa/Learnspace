package com.lernspace.app.core.notifications

import android.content.Context
import com.lernspace.app.core.scheduling.PlannerDateUtils
import com.lernspace.app.core.scheduling.ScheduleMathUtils
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.local.LernspaceDatabase
import com.lernspace.app.data.local.entity.ReminderEntity
import com.lernspace.app.data.repository.PlannerItemUi
import com.lernspace.app.data.repository.TaskUiModel
import com.lernspace.app.data.repository.WeeklyClassUi
import kotlinx.coroutines.flow.firstOrNull
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.UUID

/**
 * Central coordinator for persisting ReminderEntity rows in Room and projecting them
 * onto Android AlarmManager schedules (PRD Section 10, REM-01..REM-09).
 */
object ReminderManager {

    suspend fun reconcileAllActiveReminders(context: Context, database: LernspaceDatabase) {
        val activeReminders = database.reminderDao().getActiveReminders().firstOrNull() ?: emptyList()
        val scheduler = ReminderScheduler(context)
        val now = System.currentTimeMillis()

        if (!AppSettingsManager.remindersEnabled) {
            activeReminders.forEach { scheduler.cancel(it.id) }
            return
        }

        activeReminders.forEach { reminder ->
            if (reminder.triggerAt > now) {
                scheduler.scheduleExact(
                    reminderId = reminder.id,
                    triggerAtMillis = reminder.triggerAt,
                    title = reminder.title,
                    targetType = reminder.targetType,
                    targetId = reminder.targetId
                )
            } else {
                database.reminderDao().updateStatus(reminder.id, "FIRED", now)
            }
        }
    }

    suspend fun syncTaskReminder(
        context: Context,
        database: LernspaceDatabase,
        task: TaskUiModel
    ) {
        cancelRemindersForTarget(context, database, task.id)

        if (!AppSettingsManager.remindersEnabled ||
            !task.reminderEnabled ||
            task.isCompleted ||
            task.status.equals("COMPLETED", ignoreCase = true) ||
            task.status.equals("CANCELLED", ignoreCase = true)
        ) {
            return
        }

        val parsedDate = PlannerDateUtils.parseDueLocalDate(task.dueDate, task.dueDayNumber) ?: return
        val dueAt = PlannerDateUtils.computeDueAtEpochMillis(parsedDate, task.dueTime)
        val leadMinutes = (task.reminderLeadMinutes ?: AppSettingsManager.defaultReminderLeadMinutes).coerceIn(5, 1440)
        val triggerAt = dueAt - (leadMinutes * 60_000L)
        val now = System.currentTimeMillis()
        if (triggerAt <= now) return

        val reminderId = "task_${task.id}"
        val label = if (leadMinutes >= 60) {
            val hrs = leadMinutes / 60
            "${task.title} (deadline dalam $hrs jam)"
        } else {
            "${task.title} (deadline dalam $leadMinutes menit)"
        }

        val entity = ReminderEntity(
            id = reminderId,
            title = "Deadline: $label",
            type = "AUTOMATIC",
            targetType = "TASK",
            targetId = task.id,
            triggerAt = triggerAt,
            timeZoneId = ZoneId.systemDefault().id,
            status = "ACTIVE",
            ruleKey = "LEAD_${leadMinutes}M",
            notificationId = reminderId.hashCode(),
            updatedAt = now
        )
        database.reminderDao().insertReminder(entity)
        ReminderScheduler(context).scheduleExact(
            reminderId = reminderId,
            triggerAtMillis = triggerAt,
            title = entity.title,
            targetType = entity.targetType,
            targetId = entity.targetId
        )
    }

    suspend fun syncPlannerItemReminder(
        context: Context,
        database: LernspaceDatabase,
        item: PlannerItemUi
    ) {
        cancelRemindersForTarget(context, database, item.id)

        if (!AppSettingsManager.remindersEnabled || item.isCompleted || item.dayOffset < 0) {
            return
        }

        val sessionDate = LocalDate.now().plusDays(item.dayOffset.toLong())
        val startMins = ScheduleMathUtils.parseTimeHHmm(item.startTime)
        val sessionTime = LocalTime.of(startMins / 60, startMins % 60)
        val startMillis = LocalDateTime.of(sessionDate, sessionTime)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val leadMins = AppSettingsManager.defaultReminderLeadMinutes.coerceIn(5, 30)
        val triggerAt = startMillis - (leadMins * 60_000L)
        val now = System.currentTimeMillis()
        if (triggerAt <= now) return

        val reminderId = "planner_${item.id}"
        val title = "${item.title} (${item.startTime} - ${item.endTime})"
        val entity = ReminderEntity(
            id = reminderId,
            title = title,
            type = "SCHEDULE",
            targetType = "STUDY_SESSION",
            targetId = item.id,
            triggerAt = triggerAt,
            timeZoneId = ZoneId.systemDefault().id,
            status = "ACTIVE",
            ruleKey = "SESSION_${leadMins}M",
            notificationId = reminderId.hashCode(),
            updatedAt = now
        )
        database.reminderDao().insertReminder(entity)
        ReminderScheduler(context).scheduleExact(
            reminderId = reminderId,
            triggerAtMillis = triggerAt,
            title = entity.title,
            targetType = entity.targetType,
            targetId = entity.targetId
        )
    }

    suspend fun cancelRemindersForTarget(
        context: Context,
        database: LernspaceDatabase,
        targetId: String
    ) {
        val scheduler = ReminderScheduler(context)
        val active = database.reminderDao().getActiveRemindersForTarget(targetId)
        active.forEach { scheduler.cancel(it.id) }
        scheduler.cancel("task_$targetId")
        scheduler.cancel("planner_$targetId")
        scheduler.cancel("weekly_$targetId")
        database.reminderDao().cancelRemindersForTarget(targetId)
    }

    suspend fun syncAllWeeklyClasses(
        context: Context,
        database: LernspaceDatabase,
        classes: List<WeeklyClassUi>
    ) {
        classes.forEach { syncWeeklyClassReminder(context, database, it) }
    }

    suspend fun syncWeeklyClassReminder(
        context: Context,
        database: LernspaceDatabase,
        wClass: WeeklyClassUi
    ) {
        cancelRemindersForTarget(context, database, wClass.id)
        if (!AppSettingsManager.remindersEnabled) return

        val day = DayOfWeek.of(wClass.dayOfWeek.coerceIn(1, 7))
        val startMins = ScheduleMathUtils.parseTimeHHmm(wClass.startTime)
        val classTime = LocalTime.of((startMins / 60).coerceIn(0, 23), (startMins % 60).coerceIn(0, 59))
        val leadMins = AppSettingsManager.defaultReminderLeadMinutes.coerceIn(5, 60)

        val nowDateTime = LocalDateTime.now()
        var targetDate = nowDateTime.toLocalDate().with(TemporalAdjusters.nextOrSame(day))
        var triggerDateTime = LocalDateTime.of(targetDate, classTime).minusMinutes(leadMins.toLong())
        if (!triggerDateTime.isAfter(nowDateTime)) {
            targetDate = targetDate.plusWeeks(1)
            triggerDateTime = LocalDateTime.of(targetDate, classTime).minusMinutes(leadMins.toLong())
        }

        val triggerAt = triggerDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        val reminderId = "weekly_${wClass.id}"
        val roomSuffix = wClass.room?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
        val title = "Kelas $leadMins menit lagi: ${wClass.subjectName} (${wClass.startTime}$roomSuffix)"

        val entity = ReminderEntity(
            id = reminderId,
            title = title,
            type = "WEEKLY_CLASS",
            targetType = "WEEKLY_CLASS",
            targetId = wClass.id,
            triggerAt = triggerAt,
            timeZoneId = ZoneId.systemDefault().id,
            status = "ACTIVE",
            ruleKey = "CLASS_${leadMins}M",
            notificationId = reminderId.hashCode(),
            updatedAt = now
        )
        database.reminderDao().insertReminder(entity)
        ReminderScheduler(context).scheduleExact(
            reminderId = reminderId,
            triggerAtMillis = triggerAt,
            title = entity.title,
            targetType = entity.targetType,
            targetId = entity.targetId
        )
    }

    suspend fun scheduleManualReminder(
        context: Context,
        database: LernspaceDatabase,
        title: String,
        triggerAtMillis: Long,
        targetType: String = "NONE",
        targetId: String? = null
    ): String {
        val reminderId = "manual_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        val entity = ReminderEntity(
            id = reminderId,
            title = title,
            type = "MANUAL",
            targetType = targetType,
            targetId = targetId,
            triggerAt = triggerAtMillis,
            timeZoneId = ZoneId.systemDefault().id,
            status = "ACTIVE",
            notificationId = reminderId.hashCode(),
            createdAt = now,
            updatedAt = now
        )
        database.reminderDao().insertReminder(entity)
        if (triggerAtMillis > now && AppSettingsManager.remindersEnabled) {
            ReminderScheduler(context).scheduleExact(
                reminderId = reminderId,
                triggerAtMillis = triggerAtMillis,
                title = title,
                targetType = targetType,
                targetId = targetId
            )
        }
        return reminderId
    }
}
