package com.lernspace.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.lernspace.app.MainActivity
import com.lernspace.app.R
import com.lernspace.app.core.scheduling.ScheduleMathUtils
import com.lernspace.app.data.local.LernspaceDatabase
import com.lernspace.app.navigation.Screen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.util.Date
import java.util.Locale

private fun buildNewNotePendingIntent(context: Context, requestCode: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        action = LearnspaceStudyWidgetProvider.ACTION_WIDGET_NEW_NOTE
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

private fun buildOpenNotePendingIntent(context: Context, noteId: String, requestCode: Int): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).apply {
        action = ACTION_WIDGET_OPEN_NOTE
        putExtra(EXTRA_WIDGET_NOTE_ID, noteId)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

private fun buildOpenRoutePendingIntent(context: Context, route: String, requestCode: Int): PendingIntent {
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

const val ACTION_WIDGET_OPEN_NOTE = "com.lernspace.app.widget.ACTION_OPEN_NOTE"
const val EXTRA_WIDGET_NOTE_ID = "extra_widget_note_id"

/**
 * 1. Create a New Note Widget (2x2, Resizable)
 */
class LearnspaceCreateNoteWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            val maxHeightDp = appWidgetManager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            appWidgetManager.updateAppWidget(id, buildViews(context.applicationContext, maxHeightDp))
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val maxHeightDp = newOptions.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        appWidgetManager.updateAppWidget(appWidgetId, buildViews(context.applicationContext, maxHeightDp))
    }

    companion object {
        fun buildViews(context: Context, maxHeightDp: Int = 0): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_create_note)
            val title = if (maxHeightDp in 1..130) "Create a new note" else "Create a\nnew note"
            views.setTextViewText(R.id.widget_create_note_title, title)
            val pi = buildNewNotePendingIntent(context, 4100)
            views.setOnClickPendingIntent(R.id.widget_create_note_root, pi)
            views.setOnClickPendingIntent(R.id.widget_create_note_plus, pi)
            return views
        }
    }
}

/**
 * 2. Single Note Shortcut Widget (2x2, Resizable)
 */
class LearnspaceSingleNoteWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val views = buildViews(context.applicationContext)
                appWidgetIds.forEach { appWidgetManager.updateAppWidget(it, views) }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        suspend fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_single_note)
            val notes = try {
                LernspaceDatabase.getInstance(context).noteDao().getAllActiveNotes().firstOrNull() ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
            val latest = notes.sortedByDescending { it.updatedAt }.firstOrNull()
            if (latest != null) {
                views.setTextViewText(R.id.widget_single_note_title, latest.title.ifBlank { "Untitled Note" })
                views.setTextViewText(R.id.widget_single_note_sub, latest.subject.ifBlank { "Tap to open" })
                views.setOnClickPendingIntent(
                    R.id.widget_single_note_root,
                    buildOpenNotePendingIntent(context, latest.id, 4200)
                )
            } else {
                views.setTextViewText(R.id.widget_single_note_title, "Belum ada catatan")
                views.setTextViewText(R.id.widget_single_note_sub, "Tap untuk buat baru")
                views.setOnClickPendingIntent(
                    R.id.widget_single_note_root,
                    buildNewNotePendingIntent(context, 4201)
                )
            }
            return views
        }
    }
}

/**
 * 3. Recent Notes Widget (3x2, Resizable)
 */
class LearnspaceRecentNotesWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { id ->
                    val maxRows = computeMaxRows(appWidgetManager.getAppWidgetOptions(id))
                    val views = buildViews(context.applicationContext, maxRows)
                    appWidgetManager.updateAppWidget(id, views)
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
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val maxRows = computeMaxRows(newOptions)
                val views = buildViews(context.applicationContext, maxRows)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private fun computeMaxRows(options: Bundle?): Int {
            val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140) ?: 140
            return if (minH >= 200) 4 else 3
        }

        suspend fun buildViews(context: Context, maxRows: Int = 3): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_notes_list)
            val notes = try {
                LernspaceDatabase.getInstance(context).noteDao().getAllActiveNotes().firstOrNull() ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
            val sorted = notes.sortedByDescending { it.updatedAt }

            views.setTextViewText(R.id.widget_list_title, "Recent Notes")
            views.setTextViewText(R.id.widget_list_subtitle, "${sorted.size} catatan")
            views.setOnClickPendingIntent(R.id.widget_left_card, buildOpenRoutePendingIntent(context, Screen.Workspace.route, 4300))
            views.setOnClickPendingIntent(R.id.widget_list_plus, buildNewNotePendingIntent(context, 4301))

            bindNoteRows(context, views, sorted.take(maxRows), baseRequestCode = 4310)
            return views
        }
    }
}

/**
 * 4. Folder Widget (3x2, Resizable)
 */
class LearnspaceFolderWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { id ->
                    val maxRows = computeMaxRows(appWidgetManager.getAppWidgetOptions(id))
                    val views = buildViews(context.applicationContext, maxRows)
                    appWidgetManager.updateAppWidget(id, views)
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
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val maxRows = computeMaxRows(newOptions)
                val views = buildViews(context.applicationContext, maxRows)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private fun computeMaxRows(options: Bundle?): Int {
            val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140) ?: 140
            return if (minH >= 200) 4 else 3
        }

        suspend fun buildViews(context: Context, maxRows: Int = 3): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_notes_list)
            val db = LernspaceDatabase.getInstance(context)
            val folders = try {
                db.learningFolderDao().getAllFolders().firstOrNull() ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
            val notes = try {
                db.noteDao().getAllActiveNotes().firstOrNull() ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }

            val topFolder = folders.firstOrNull()
            val folderNotes = if (topFolder != null) {
                notes.filter { it.folderId == topFolder.id || it.subjectId == topFolder.subjectId }
                    .sortedByDescending { it.updatedAt }
            } else {
                val topSubject = notes.mapNotNull { it.subject.takeIf { s -> s.isNotBlank() } }.firstOrNull()
                if (topSubject != null) {
                    notes.filter { it.subject == topSubject }.sortedByDescending { it.updatedAt }
                } else {
                    notes.sortedByDescending { it.updatedAt }
                }
            }

            val folderTitle = topFolder?.name
                ?: folderNotes.firstOrNull()?.subject?.takeIf { it.isNotBlank() }
                ?: "Folder"

            views.setTextViewText(R.id.widget_list_title, folderTitle)
            views.setTextViewText(R.id.widget_list_subtitle, "${folderNotes.size} catatan")
            views.setOnClickPendingIntent(R.id.widget_left_card, buildOpenRoutePendingIntent(context, Screen.Workspace.route, 4400))
            views.setOnClickPendingIntent(R.id.widget_list_plus, buildNewNotePendingIntent(context, 4401))

            bindNoteRows(context, views, folderNotes.take(maxRows), baseRequestCode = 4410)
            return views
        }
    }
}

private fun bindNoteRows(
    context: Context,
    views: RemoteViews,
    items: List<com.lernspace.app.data.local.entity.NoteEntity>,
    baseRequestCode: Int
) {
    val rows = listOf(
        R.id.note_row_1 to R.id.note_title_1,
        R.id.note_row_2 to R.id.note_title_2,
        R.id.note_row_3 to R.id.note_title_3,
        R.id.note_row_4 to R.id.note_title_4
    )
    views.setViewVisibility(R.id.widget_list_empty, if (items.isEmpty()) View.VISIBLE else View.GONE)
    rows.forEachIndexed { idx, (rowId, titleId) ->
        val note = items.getOrNull(idx)
        if (note != null) {
            views.setViewVisibility(rowId, View.VISIBLE)
            views.setTextViewText(titleId, note.title.ifBlank { "Untitled Note" })
            views.setOnClickPendingIntent(
                rowId,
                buildOpenNotePendingIntent(context, note.id, baseRequestCode + idx)
            )
        } else {
            views.setViewVisibility(rowId, View.GONE)
        }
    }
}

/**
 * 5. Daily Timetable Widget (4x2, Resizable) with live active-class highlighting
 */
class LearnspaceDailyTimetableWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { id ->
                    val maxRows = computeMaxRows(appWidgetManager.getAppWidgetOptions(id))
                    val views = buildViews(context.applicationContext, maxRows)
                    appWidgetManager.updateAppWidget(id, views)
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
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val maxRows = computeMaxRows(newOptions)
                val views = buildViews(context.applicationContext, maxRows)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private fun computeMaxRows(options: Bundle?): Int {
            val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140) ?: 140
            return when {
                minH >= 240 -> 5
                minH >= 180 -> 4
                else -> 3
            }
        }

        suspend fun buildViews(context: Context, maxRows: Int = 3): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_daily_timetable)
            val dateLabel = SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date())
            views.setTextViewText(R.id.widget_tt_date, dateLabel)

            val todayDayOfWeek = LocalDate.now().dayOfWeek.value
            val nowTime = LocalTime.now()
            val nowMins = nowTime.hour * 60 + nowTime.minute

            val events = try {
                LernspaceDatabase.getInstance(context).calendarEventDao().getAllEvents().firstOrNull() ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }

            val todaysEvents = events.filter { ev ->
                !ev.isCompleted && ((ev.isWeeklyClass && ev.dayOfWeek == todayDayOfWeek) || (!ev.isWeeklyClass && ev.dayOffset == 0))
            }.sortedBy { ScheduleMathUtils.parseTimeHHmm(it.startTime) }
                .distinctBy { "${it.startTime}|${it.title}|${it.subjectName}" }

            var activeClassTitle: String? = null
            // Prioritize active or upcoming classes when list is longer than maxRows
            val visibleEvents = if (todaysEvents.size > maxRows) {
                val upcomingOrActive = todaysEvents.filter { ev ->
                    val endM = ScheduleMathUtils.parseTimeHHmm(ev.endTime.ifBlank { ev.startTime })
                    endM >= nowMins
                }
                if (upcomingOrActive.isNotEmpty()) upcomingOrActive.take(maxRows) else todaysEvents.takeLast(maxRows)
            } else {
                todaysEvents
            }

            val rowTriples = listOf(
                Triple(R.id.tt_row_1, R.id.tt_time_1, R.id.tt_title_1) to R.id.tt_badge_1,
                Triple(R.id.tt_row_2, R.id.tt_time_2, R.id.tt_title_2) to R.id.tt_badge_2,
                Triple(R.id.tt_row_3, R.id.tt_time_3, R.id.tt_title_3) to R.id.tt_badge_3,
                Triple(R.id.tt_row_4, R.id.tt_time_4, R.id.tt_title_4) to R.id.tt_badge_4,
                Triple(R.id.tt_row_5, R.id.tt_time_5, R.id.tt_title_5) to R.id.tt_badge_5
            )

            if (visibleEvents.isEmpty()) {
                views.setViewVisibility(R.id.widget_tt_empty, View.VISIBLE)
                views.setViewVisibility(R.id.widget_tt_list, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_tt_empty, View.GONE)
                views.setViewVisibility(R.id.widget_tt_list, View.VISIBLE)
            }

            rowTriples.forEachIndexed { idx, (ids, badgeId) ->
                val (rowId, timeId, titleId) = ids
                val ev = visibleEvents.getOrNull(idx)
                if (ev != null) {
                    views.setViewVisibility(rowId, View.VISIBLE)
                    val startM = ScheduleMathUtils.parseTimeHHmm(ev.startTime)
                    val endM = if (ev.endTime.isNotBlank()) ScheduleMathUtils.parseTimeHHmm(ev.endTime) else startM + 60
                    val isActiveNow = nowMins in startM until endM

                    val timeStr = if (ev.endTime.isNotBlank()) "${ev.startTime}-${ev.endTime}" else ev.startTime
                    val baseTitle = ev.subjectName?.takeIf { it.isNotBlank() && ev.isWeeklyClass } ?: ev.title
                    val roomSuffix = ev.locationOrRoom?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()

                    views.setTextViewText(timeId, timeStr)
                    views.setTextViewText(titleId, "$baseTitle$roomSuffix")
                    views.setInt(
                        rowId,
                        "setBackgroundResource",
                        if (isActiveNow) R.drawable.widget_active_class_bg else R.drawable.widget_pill_bg
                    )
                    views.setViewVisibility(badgeId, if (isActiveNow) View.VISIBLE else View.GONE)
                    if (isActiveNow) {
                        activeClassTitle = "Aktif: $baseTitle"
                    }
                } else {
                    views.setViewVisibility(rowId, View.GONE)
                }
            }

            val summaryText = activeClassTitle ?: if (visibleEvents.isEmpty()) "Kosong" else "${todaysEvents.size} Jadwal"
            views.setTextViewText(R.id.widget_tt_active_summary, summaryText)

            views.setOnClickPendingIntent(
                R.id.widget_timetable_root,
                buildOpenRoutePendingIntent(context, Screen.Planner.route, 4500)
            )
            val refreshIntent = Intent(context, LearnspaceStudyWidgetProvider::class.java).apply {
                action = LearnspaceStudyWidgetProvider.ACTION_REFRESH_WIDGET
            }
            val refreshPi = PendingIntent.getBroadcast(
                context,
                4501,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_tt_refresh, refreshPi)
            return views
        }
    }
}

internal suspend fun updateAllExtraWidgets(context: Context) {
    val manager = AppWidgetManager.getInstance(context)

    val createIds = manager.getAppWidgetIds(ComponentName(context, LearnspaceCreateNoteWidgetProvider::class.java))
    if (createIds.isNotEmpty()) {
        val views = LearnspaceCreateNoteWidgetProvider.buildViews(context)
        createIds.forEach { manager.updateAppWidget(it, views) }
    }

    val singleIds = manager.getAppWidgetIds(ComponentName(context, LearnspaceSingleNoteWidgetProvider::class.java))
    if (singleIds.isNotEmpty()) {
        val views = LearnspaceSingleNoteWidgetProvider.buildViews(context)
        singleIds.forEach { manager.updateAppWidget(it, views) }
    }

    val recentIds = manager.getAppWidgetIds(ComponentName(context, LearnspaceRecentNotesWidgetProvider::class.java))
    recentIds.forEach { id ->
        val minH = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140)
        val views = LearnspaceRecentNotesWidgetProvider.buildViews(context, if (minH >= 200) 4 else 3)
        manager.updateAppWidget(id, views)
    }

    val folderIds = manager.getAppWidgetIds(ComponentName(context, LearnspaceFolderWidgetProvider::class.java))
    folderIds.forEach { id ->
        val minH = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140)
        val views = LearnspaceFolderWidgetProvider.buildViews(context, if (minH >= 200) 4 else 3)
        manager.updateAppWidget(id, views)
    }

    val ttIds = manager.getAppWidgetIds(ComponentName(context, LearnspaceDailyTimetableWidgetProvider::class.java))
    ttIds.forEach { id ->
        val minH = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140)
        val maxRows = when {
            minH >= 240 -> 5
            minH >= 180 -> 4
            else -> 3
        }
        val views = LearnspaceDailyTimetableWidgetProvider.buildViews(context, maxRows)
        manager.updateAppWidget(id, views)
    }

    LearnspaceWeeklyCalendarWidgetProvider.updateAll(context)
}
