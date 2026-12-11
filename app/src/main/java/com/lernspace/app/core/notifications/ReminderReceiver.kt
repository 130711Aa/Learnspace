package com.lernspace.app.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.lernspace.app.MainActivity
import com.lernspace.app.R
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.local.LernspaceDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "Study Reminder"
        val targetType = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_TYPE)
        val targetId = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_ID)
        val action = intent.action

        val appCtx = context.applicationContext
        AppSettingsManager.init(appCtx)

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val notificationManager = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val reminderDao = LernspaceDatabase.getInstance(appCtx).reminderDao()
                val scheduler = ReminderScheduler(appCtx)
                val notifId = reminderId.hashCode()

                when (action) {
                    ReminderScheduler.ACTION_SNOOZE -> {
                        notificationManager.cancel(notifId)
                        val snoozeMins = intent.getIntExtra(ReminderScheduler.EXTRA_SNOOZE_MINUTES, 15).coerceAtLeast(1)
                        val now = System.currentTimeMillis()
                        val newTriggerAt = now + snoozeMins * 60_000L
                        val existing = reminderDao.getReminderById(reminderId)
                        if (existing != null) {
                            reminderDao.updateReminder(
                                existing.copy(
                                    status = "ACTIVE",
                                    triggerAt = newTriggerAt,
                                    snoozedUntil = newTriggerAt,
                                    updatedAt = now
                                )
                            )
                        }
                        scheduler.scheduleExact(
                            reminderId = reminderId,
                            triggerAtMillis = newTriggerAt,
                            title = existing?.title ?: title,
                            targetType = existing?.targetType ?: targetType,
                            targetId = existing?.targetId ?: targetId
                        )
                    }

                    ReminderScheduler.ACTION_DISMISS -> {
                        notificationManager.cancel(notifId)
                        reminderDao.updateStatus(reminderId, "DISMISSED", System.currentTimeMillis())
                    }

                    else -> {
                        if (!AppSettingsManager.remindersEnabled) {
                            reminderDao.updateStatus(reminderId, "CANCELLED", System.currentTimeMillis())
                            return@launch
                        }

                        // Respect quiet hours (REM-10) by deferring alarm to end of quiet hours
                        if (AppSettingsManager.quietHoursEnabled) {
                            val deferredMillis = computeQuietHoursDeferralMillis(
                                startHour = AppSettingsManager.quietHoursStartHour,
                                endHour = AppSettingsManager.quietHoursEndHour
                            )
                            if (deferredMillis != null) {
                                val existing = reminderDao.getReminderById(reminderId)
                                val now = System.currentTimeMillis()
                                if (existing != null) {
                                    reminderDao.updateReminder(
                                        existing.copy(
                                            status = "ACTIVE",
                                            triggerAt = deferredMillis,
                                            snoozedUntil = deferredMillis,
                                            updatedAt = now
                                        )
                                    )
                                }
                                scheduler.scheduleExact(
                                    reminderId = reminderId,
                                    triggerAtMillis = deferredMillis,
                                    title = existing?.title ?: title,
                                    targetType = existing?.targetType ?: targetType,
                                    targetId = existing?.targetId ?: targetId
                                )
                                return@launch
                            }
                        }

                        reminderDao.updateStatus(reminderId, "FIRED", System.currentTimeMillis())

                        if (!scheduler.hasNotificationPermission()) {
                            return@launch
                        }

                        createChannel(notificationManager)

                        val openAppIntent = Intent(appCtx, MainActivity::class.java).apply {
                            this.action = ReminderScheduler.ACTION_OPEN_REMINDER
                            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                            putExtra(ReminderScheduler.EXTRA_TARGET_TYPE, targetType)
                            putExtra(ReminderScheduler.EXTRA_TARGET_ID, targetId)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                        val openAppPendingIntent = PendingIntent.getActivity(
                            appCtx,
                            notifId,
                            openAppIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val snoozeIntent = Intent(appCtx, ReminderReceiver::class.java).apply {
                            this.action = ReminderScheduler.ACTION_SNOOZE
                            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                            putExtra(ReminderScheduler.EXTRA_TITLE, title)
                            putExtra(ReminderScheduler.EXTRA_TARGET_TYPE, targetType)
                            putExtra(ReminderScheduler.EXTRA_TARGET_ID, targetId)
                            putExtra(ReminderScheduler.EXTRA_SNOOZE_MINUTES, 15)
                        }
                        val snoozePendingIntent = PendingIntent.getBroadcast(
                            appCtx,
                            notifId * 31 + 1,
                            snoozeIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val dismissIntent = Intent(appCtx, ReminderReceiver::class.java).apply {
                            this.action = ReminderScheduler.ACTION_DISMISS
                            putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                        }
                        val dismissPendingIntent = PendingIntent.getBroadcast(
                            appCtx,
                            notifId * 31 + 2,
                            dismissIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )

                        val notification = NotificationCompat.Builder(appCtx, CHANNEL_ID)
                            .setSmallIcon(R.drawable.ic_launcher_foreground)
                            .setContentTitle("Learnspace Reminder")
                            .setContentText(title)
                            .setStyle(NotificationCompat.BigTextStyle().bigText(title))
                            .setPriority(NotificationCompat.PRIORITY_HIGH)
                            .setCategory(NotificationCompat.CATEGORY_REMINDER)
                            .setGroup(GROUP_KEY_REMINDERS)
                            .setAutoCancel(true)
                            .setContentIntent(openAppPendingIntent)
                            .addAction(0, "Snooze 15m", snoozePendingIntent)
                            .addAction(0, "Dismiss", dismissPendingIntent)
                            .build()

                        try {
                            notificationManager.notify(notifId, notification)
                        } catch (_: SecurityException) {
                            // Notification permission revoked at runtime
                        }

                        // Automatically schedule next week's occurrence for repeating weekly classes
                        if (targetType == "WEEKLY_CLASS" && AppSettingsManager.remindersEnabled) {
                            val existing = reminderDao.getReminderById(reminderId)
                            val nextWeekMillis = (existing?.triggerAt ?: System.currentTimeMillis()) + 7L * 24 * 60 * 60_000L
                            if (existing != null) {
                                reminderDao.updateReminder(
                                    existing.copy(
                                        status = "ACTIVE",
                                        triggerAt = nextWeekMillis,
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                            }
                            scheduler.scheduleExact(
                                reminderId = reminderId,
                                triggerAtMillis = nextWeekMillis,
                                title = existing?.title ?: title,
                                targetType = targetType,
                                targetId = targetId
                            )
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun computeQuietHoursDeferralMillis(startHour: Int, endHour: Int): Long? {
        if (startHour == endHour) return null
        val now = LocalDateTime.now()
        val currentHour = now.hour
        val inQuietHours = if (startHour > endHour) {
            currentHour >= startHour || currentHour < endHour
        } else {
            currentHour in startHour until endHour
        }
        if (!inQuietHours) return null

        val targetDate = if (startHour > endHour && currentHour >= startHour) {
            LocalDate.now().plusDays(1)
        } else {
            LocalDate.now()
        }
        val targetTime = LocalTime.of(endHour.coerceIn(0, 23), 0)
        return LocalDateTime.of(targetDate, targetTime).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun createChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Study & Deadline Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "High-priority alarms and notifications for scheduled study sessions and task deadlines"
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "lernspace_reminders_channel"
        const val GROUP_KEY_REMINDERS = "com.lernspace.app.REMINDERS_GROUP"
    }
}

