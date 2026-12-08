package com.lernspace.app.core.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.local.LernspaceDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Reconciles and reschedules all pending active reminders after device reboot,
 * timezone/time changes, or app updates (PRD Section 10 / REM-09).
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val appCtx = context.applicationContext
            AppSettingsManager.init(appCtx)
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val database = LernspaceDatabase.getInstance(appCtx)
                    ReminderManager.reconcileAllActiveReminders(appCtx, database)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}

