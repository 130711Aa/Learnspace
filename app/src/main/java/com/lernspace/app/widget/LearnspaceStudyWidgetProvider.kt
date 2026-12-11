package com.lernspace.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.lernspace.app.MainActivity
import com.lernspace.app.R
import com.lernspace.app.data.local.LernspaceDatabase
import com.lernspace.app.navigation.Screen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

class LearnspaceStudyWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val snapshot = WidgetUpdateHelper.loadSnapshot(context.applicationContext)
                appWidgetIds.forEach { widgetId ->
                    val maxHeightDp = appWidgetManager.getAppWidgetOptions(widgetId)
                        .getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
                    val views = WidgetUpdateHelper.buildRemoteViews(context.applicationContext, snapshot, maxHeightDp)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        val pendingResult = goAsync()
        val maxHeightDp = newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val snapshot = WidgetUpdateHelper.loadSnapshot(context.applicationContext)
                val views = WidgetUpdateHelper.buildRemoteViews(context.applicationContext, snapshot, maxHeightDp)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    WidgetUpdateHelper.updateAllWidgetsSync(context.applicationContext)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.lernspace.app.widget.ACTION_REFRESH_WIDGET"
        const val ACTION_WIDGET_OPEN_ROUTE = "com.lernspace.app.widget.ACTION_OPEN_ROUTE"
        const val ACTION_WIDGET_NEW_NOTE = "com.lernspace.app.widget.ACTION_NEW_NOTE"
        const val ACTION_WIDGET_START_FOCUS = "com.lernspace.app.widget.ACTION_START_FOCUS"
        const val EXTRA_WIDGET_ROUTE = "extra_widget_route"
    }
}

object WidgetUpdateHelper {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun requestRefresh(context: Context) {
        val appCtx = context.applicationContext
        scope.launch {
            updateAllWidgetsSync(appCtx)
        }
    }

    suspend fun updateAllWidgetsSync(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, LearnspaceStudyWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isNotEmpty()) {
            val snapshot = loadSnapshot(context)
            ids.forEach { id ->
                val maxHeightDp = manager.getAppWidgetOptions(id)
                    .getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
                val views = buildRemoteViews(context, snapshot, maxHeightDp)
                manager.updateAppWidget(id, views)
            }
        }
        updateAllExtraWidgets(context)
    }

    suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        return try {
            val db = LernspaceDatabase.getInstance(context)
            val now = System.currentTimeMillis()
            val todayDayOfWeek = LocalDate.now().dayOfWeek.value

            val cards = db.flashcardDao().getAllCards()
            val tasks = db.taskDao().getAllActiveTasks().firstOrNull() ?: emptyList()
            val notes = db.noteDao().getAllActiveNotes().firstOrNull() ?: emptyList()
            val events = db.calendarEventDao().getAllEvents().firstOrNull() ?: emptyList()

            WidgetSnapshot(
                dueFlashcardsCount = LearnspaceWidgetCalculator.countDueFlashcards(cards, now),
                pendingTasksCount = LearnspaceWidgetCalculator.countPendingTasks(tasks),
                activeNotesCount = notes.size,
                todaySchedule = LearnspaceWidgetCalculator.buildTodaySchedule(events, todayDayOfWeek, maxItems = 6)
            )
        } catch (_: Exception) {
            WidgetSnapshot(0, 0, 0, emptyList())
        }
    }

    fun buildRemoteViews(
        context: Context,
        snapshot: WidgetSnapshot,
        maxHeightDp: Int = 0
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_study_hub)

        val dateLabel = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
        views.setTextViewText(R.id.widget_date, dateLabel)
        views.setTextViewText(R.id.widget_cards_count, snapshot.dueFlashcardsCount.toString())
        views.setTextViewText(R.id.widget_tasks_count, snapshot.pendingTasksCount.toString())
        views.setTextViewText(R.id.widget_notes_count, snapshot.activeNotesCount.toString())

        val rowIds = listOf(
            Triple(R.id.widget_event_row_1, R.id.widget_event_time_1, R.id.widget_event_title_1),
            Triple(R.id.widget_event_row_2, R.id.widget_event_time_2, R.id.widget_event_title_2),
            Triple(R.id.widget_event_row_3, R.id.widget_event_time_3, R.id.widget_event_title_3),
            Triple(R.id.widget_event_row_4, R.id.widget_event_time_4, R.id.widget_event_title_4),
            Triple(R.id.widget_event_row_5, R.id.widget_event_time_5, R.id.widget_event_title_5),
            Triple(R.id.widget_event_row_6, R.id.widget_event_time_6, R.id.widget_event_title_6)
        )

        val maxVisibleRows = when {
            maxHeightDp == 0 -> 2
            maxHeightDp <= 295 -> 2
            maxHeightDp <= 330 -> 3
            maxHeightDp <= 365 -> 4
            maxHeightDp <= 400 -> 5
            else -> 6
        }

        if (snapshot.todaySchedule.isEmpty()) {
            views.setViewVisibility(R.id.widget_schedule_empty, View.VISIBLE)
            rowIds.forEach { (rowId, _, _) -> views.setViewVisibility(rowId, View.GONE) }
        } else {
            views.setViewVisibility(R.id.widget_schedule_empty, View.GONE)
            rowIds.forEachIndexed { index, (rowId, timeId, titleId) ->
                val item = if (index < maxVisibleRows) snapshot.todaySchedule.getOrNull(index) else null
                if (item != null) {
                    views.setViewVisibility(rowId, View.VISIBLE)
                    views.setTextViewText(timeId, item.time)
                    views.setTextViewText(titleId, item.title)
                } else {
                    views.setViewVisibility(rowId, View.GONE)
                }
            }
        }

        // Click intents
        views.setOnClickPendingIntent(
            R.id.widget_root,
            routePendingIntent(context, 100, Screen.Home.route)
        )
        views.setOnClickPendingIntent(
            R.id.widget_stat_cards,
            routePendingIntent(context, 101, Screen.Flashcards.route)
        )
        views.setOnClickPendingIntent(
            R.id.widget_stat_tasks,
            routePendingIntent(context, 102, Screen.Planner.route)
        )
        views.setOnClickPendingIntent(
            R.id.widget_stat_notes,
            routePendingIntent(context, 103, Screen.Workspace.route)
        )
        views.setOnClickPendingIntent(
            R.id.widget_schedule_container,
            routePendingIntent(context, 104, Screen.Planner.route)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_review,
            routePendingIntent(context, 105, Screen.Flashcards.route)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_new_note,
            actionPendingIntent(context, 106, LearnspaceStudyWidgetProvider.ACTION_WIDGET_NEW_NOTE)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_focus,
            actionPendingIntent(context, 107, LearnspaceStudyWidgetProvider.ACTION_WIDGET_START_FOCUS)
        )

        val refreshIntent = Intent(context, LearnspaceStudyWidgetProvider::class.java).apply {
            action = LearnspaceStudyWidgetProvider.ACTION_REFRESH_WIDGET
        }
        val refreshPendingIntent = PendingIntent.getBroadcast(
            context,
            108,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPendingIntent)

        return views
    }

    private fun routePendingIntent(context: Context, requestCode: Int, route: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = LearnspaceStudyWidgetProvider.ACTION_WIDGET_OPEN_ROUTE
            putExtra(LearnspaceStudyWidgetProvider.EXTRA_WIDGET_ROUTE, route)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionPendingIntent(context: Context, requestCode: Int, action: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
