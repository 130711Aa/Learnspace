package com.lernspace.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import com.lernspace.app.MainActivity
import com.lernspace.app.R
import com.lernspace.app.core.scheduling.PlannerDateUtils
import com.lernspace.app.core.scheduling.ScheduleMathUtils
import com.lernspace.app.data.local.LernspaceDatabase
import com.lernspace.app.data.local.entity.CalendarEventEntity
import com.lernspace.app.data.local.entity.SubjectEntity
import com.lernspace.app.data.local.entity.TaskEntity
import com.lernspace.app.navigation.Screen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class WeeklyCalTone(
    @param:DrawableRes val pillDrawableRes: Int,
    @param:ColorRes val agendaLightTextColorRes: Int,
    @param:ColorRes val agendaDarkTextColorRes: Int
) {
    PURPLE(R.drawable.widget_cal_pill_purple, R.color.widget_cal_ag_purple, R.color.widget_cal_dark_ag_purple),
    PINK(R.drawable.widget_cal_pill_pink, R.color.widget_cal_ag_pink, R.color.widget_cal_dark_ag_pink),
    GREEN(R.drawable.widget_cal_pill_green, R.color.widget_cal_ag_green, R.color.widget_cal_dark_ag_green),
    AMBER(R.drawable.widget_cal_pill_amber, R.color.widget_cal_ag_amber, R.color.widget_cal_dark_ag_amber),
    RED(R.drawable.widget_cal_pill_red, R.color.widget_cal_ag_red, R.color.widget_cal_dark_ag_red),
    BLUE(R.drawable.widget_cal_pill_blue, R.color.widget_cal_ag_blue, R.color.widget_cal_dark_ag_blue),
    TEAL(R.drawable.widget_cal_pill_teal, R.color.widget_cal_ag_teal, R.color.widget_cal_dark_ag_teal),
    NEUTRAL(R.drawable.widget_cal_pill_neutral, R.color.widget_cal_ag_neutral, R.color.widget_cal_dark_ag_neutral)
}

data class WeeklyCalItem(
    val pillTime: String,
    val detailTime: String,
    val title: String,
    val sortMinutes: Int,
    val isAllDay: Boolean,
    val tone: WeeklyCalTone
)

class LearnspaceWeeklyCalendarWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val data = loadWidgetData(context.applicationContext)
                appWidgetIds.forEach { widgetId ->
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    val views = buildViews(context.applicationContext, widgetId, options, data)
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
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val data = loadWidgetData(context.applicationContext)
                val views = buildViews(context.applicationContext, appWidgetId, newOptions, data)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        appWidgetIds.forEach { id ->
            sp.remove("week_offset_$id")
            sp.remove("selected_day_$id")
        }
        sp.apply()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == LearnspaceStudyWidgetProvider.ACTION_REFRESH_WIDGET) {
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    updateAll(context.applicationContext)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        when (action) {
            ACTION_PREV_WEEK -> {
                val nextOffset = (sp.getInt("week_offset_$widgetId", 0) - 1).coerceIn(-52, 52)
                sp.edit().putInt("week_offset_$widgetId", nextOffset).remove("selected_day_$widgetId").apply()
                refreshSingle(context, widgetId)
            }
            ACTION_NEXT_WEEK -> {
                val nextOffset = (sp.getInt("week_offset_$widgetId", 0) + 1).coerceIn(-52, 52)
                sp.edit().putInt("week_offset_$widgetId", nextOffset).remove("selected_day_$widgetId").apply()
                refreshSingle(context, widgetId)
            }
            ACTION_TODAY -> {
                sp.edit().putInt("week_offset_$widgetId", 0).remove("selected_day_$widgetId").apply()
                refreshSingle(context, widgetId)
            }
            ACTION_SELECT_DAY -> {
                val clickedIso = intent.getStringExtra(EXTRA_DAY_ISO).orEmpty()
                val currentIso = sp.getString("selected_day_$widgetId", null)
                val todayIso = LocalDate.now().toString()
                val effectiveSelected = currentIso ?: todayIso
                if (clickedIso.isNotBlank() && clickedIso == effectiveSelected) {
                    val launchIntent = Intent(context, MainActivity::class.java).apply {
                        this.action = LearnspaceStudyWidgetProvider.ACTION_WIDGET_OPEN_ROUTE
                        putExtra(LearnspaceStudyWidgetProvider.EXTRA_WIDGET_ROUTE, Screen.Planner.route)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    context.startActivity(launchIntent)
                } else if (clickedIso.isNotBlank()) {
                    sp.edit().putString("selected_day_$widgetId", clickedIso).apply()
                    refreshSingle(context, widgetId)
                }
            }
        }
    }

    private fun refreshSingle(context: Context, widgetId: Int) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val options = manager.getAppWidgetOptions(widgetId)
                val data = loadWidgetData(context.applicationContext)
                val views = buildViews(context.applicationContext, widgetId, options, data)
                manager.updateAppWidget(widgetId, views)
            } finally {
                pendingResult.finish()
            }
        }
    }

    data class LoadedData(
        val events: List<CalendarEventEntity>,
        val tasks: List<TaskEntity>,
        val subjectsById: Map<String, SubjectEntity>,
        val subjectsByName: Map<String, SubjectEntity>,
        val weekStartsOnMonday: Boolean,
        val isDarkWidget: Boolean
    )

    companion object {
        private const val PREFS_NAME = "learnspace_weekly_cal_widget_prefs"
        private const val ACTION_PREV_WEEK = "com.lernspace.app.widget.WCAL_PREV_WEEK"
        private const val ACTION_NEXT_WEEK = "com.lernspace.app.widget.WCAL_NEXT_WEEK"
        private const val ACTION_TODAY = "com.lernspace.app.widget.WCAL_TODAY"
        private const val ACTION_SELECT_DAY = "com.lernspace.app.widget.WCAL_SELECT_DAY"
        private const val EXTRA_DAY_ISO = "extra_day_iso"

        private val COL_IDS = intArrayOf(
            R.id.wcal_col_0, R.id.wcal_col_1, R.id.wcal_col_2,
            R.id.wcal_col_3, R.id.wcal_col_4, R.id.wcal_col_5, R.id.wcal_col_6
        )
        private val DAY_NAME_IDS = intArrayOf(
            R.id.wcal_d0_name, R.id.wcal_d1_name, R.id.wcal_d2_name,
            R.id.wcal_d3_name, R.id.wcal_d4_name, R.id.wcal_d5_name, R.id.wcal_d6_name
        )
        private val DAY_NUM_IDS = intArrayOf(
            R.id.wcal_d0_num, R.id.wcal_d1_num, R.id.wcal_d2_num,
            R.id.wcal_d3_num, R.id.wcal_d4_num, R.id.wcal_d5_num, R.id.wcal_d6_num
        )
        private val MORE_IDS = intArrayOf(
            R.id.wcal_d0_more, R.id.wcal_d1_more, R.id.wcal_d2_more,
            R.id.wcal_d3_more, R.id.wcal_d4_more, R.id.wcal_d5_more, R.id.wcal_d6_more
        )
        private val PILL_CONTAINERS = arrayOf(
            intArrayOf(R.id.wcal_d0_p0, R.id.wcal_d0_p1, R.id.wcal_d0_p2, R.id.wcal_d0_p3, R.id.wcal_d0_p4, R.id.wcal_d0_p5),
            intArrayOf(R.id.wcal_d1_p0, R.id.wcal_d1_p1, R.id.wcal_d1_p2, R.id.wcal_d1_p3, R.id.wcal_d1_p4, R.id.wcal_d1_p5),
            intArrayOf(R.id.wcal_d2_p0, R.id.wcal_d2_p1, R.id.wcal_d2_p2, R.id.wcal_d2_p3, R.id.wcal_d2_p4, R.id.wcal_d2_p5),
            intArrayOf(R.id.wcal_d3_p0, R.id.wcal_d3_p1, R.id.wcal_d3_p2, R.id.wcal_d3_p3, R.id.wcal_d3_p4, R.id.wcal_d3_p5),
            intArrayOf(R.id.wcal_d4_p0, R.id.wcal_d4_p1, R.id.wcal_d4_p2, R.id.wcal_d4_p3, R.id.wcal_d4_p4, R.id.wcal_d4_p5),
            intArrayOf(R.id.wcal_d5_p0, R.id.wcal_d5_p1, R.id.wcal_d5_p2, R.id.wcal_d5_p3, R.id.wcal_d5_p4, R.id.wcal_d5_p5),
            intArrayOf(R.id.wcal_d6_p0, R.id.wcal_d6_p1, R.id.wcal_d6_p2, R.id.wcal_d6_p3, R.id.wcal_d6_p4, R.id.wcal_d6_p5)
        )
        private val PILL_TIMES = arrayOf(
            intArrayOf(R.id.wcal_d0_p0_time, R.id.wcal_d0_p1_time, R.id.wcal_d0_p2_time, R.id.wcal_d0_p3_time, R.id.wcal_d0_p4_time, R.id.wcal_d0_p5_time),
            intArrayOf(R.id.wcal_d1_p0_time, R.id.wcal_d1_p1_time, R.id.wcal_d1_p2_time, R.id.wcal_d1_p3_time, R.id.wcal_d1_p4_time, R.id.wcal_d1_p5_time),
            intArrayOf(R.id.wcal_d2_p0_time, R.id.wcal_d2_p1_time, R.id.wcal_d2_p2_time, R.id.wcal_d2_p3_time, R.id.wcal_d2_p4_time, R.id.wcal_d2_p5_time),
            intArrayOf(R.id.wcal_d3_p0_time, R.id.wcal_d3_p1_time, R.id.wcal_d3_p2_time, R.id.wcal_d3_p3_time, R.id.wcal_d3_p4_time, R.id.wcal_d3_p5_time),
            intArrayOf(R.id.wcal_d4_p0_time, R.id.wcal_d4_p1_time, R.id.wcal_d4_p2_time, R.id.wcal_d4_p3_time, R.id.wcal_d4_p4_time, R.id.wcal_d4_p5_time),
            intArrayOf(R.id.wcal_d5_p0_time, R.id.wcal_d5_p1_time, R.id.wcal_d5_p2_time, R.id.wcal_d5_p3_time, R.id.wcal_d5_p4_time, R.id.wcal_d5_p5_time),
            intArrayOf(R.id.wcal_d6_p0_time, R.id.wcal_d6_p1_time, R.id.wcal_d6_p2_time, R.id.wcal_d6_p3_time, R.id.wcal_d6_p4_time, R.id.wcal_d6_p5_time)
        )
        private val PILL_TITLES = arrayOf(
            intArrayOf(R.id.wcal_d0_p0_title, R.id.wcal_d0_p1_title, R.id.wcal_d0_p2_title, R.id.wcal_d0_p3_title, R.id.wcal_d0_p4_title, R.id.wcal_d0_p5_title),
            intArrayOf(R.id.wcal_d1_p0_title, R.id.wcal_d1_p1_title, R.id.wcal_d1_p2_title, R.id.wcal_d1_p3_title, R.id.wcal_d1_p4_title, R.id.wcal_d1_p5_title),
            intArrayOf(R.id.wcal_d2_p0_title, R.id.wcal_d2_p1_title, R.id.wcal_d2_p2_title, R.id.wcal_d2_p3_title, R.id.wcal_d2_p4_title, R.id.wcal_d2_p5_title),
            intArrayOf(R.id.wcal_d3_p0_title, R.id.wcal_d3_p1_title, R.id.wcal_d3_p2_title, R.id.wcal_d3_p3_title, R.id.wcal_d3_p4_title, R.id.wcal_d3_p5_title),
            intArrayOf(R.id.wcal_d4_p0_title, R.id.wcal_d4_p1_title, R.id.wcal_d4_p2_title, R.id.wcal_d4_p3_title, R.id.wcal_d4_p4_title, R.id.wcal_d4_p5_title),
            intArrayOf(R.id.wcal_d5_p0_title, R.id.wcal_d5_p1_title, R.id.wcal_d5_p2_title, R.id.wcal_d5_p3_title, R.id.wcal_d5_p4_title, R.id.wcal_d5_p5_title),
            intArrayOf(R.id.wcal_d6_p0_title, R.id.wcal_d6_p1_title, R.id.wcal_d6_p2_title, R.id.wcal_d6_p3_title, R.id.wcal_d6_p4_title, R.id.wcal_d6_p5_title)
        )
        private val AG_ROW_IDS = intArrayOf(
            R.id.wcal_ag_row_0, R.id.wcal_ag_row_1, R.id.wcal_ag_row_2, R.id.wcal_ag_row_3, R.id.wcal_ag_row_4
        )
        private val AG_TIME_IDS = intArrayOf(
            R.id.wcal_ag_time_0, R.id.wcal_ag_time_1, R.id.wcal_ag_time_2, R.id.wcal_ag_time_3, R.id.wcal_ag_time_4
        )
        private val AG_TITLE_IDS = intArrayOf(
            R.id.wcal_ag_title_0, R.id.wcal_ag_title_1, R.id.wcal_ag_title_2, R.id.wcal_ag_title_3, R.id.wcal_ag_title_4
        )

        suspend fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, LearnspaceWeeklyCalendarWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val data = loadWidgetData(context)
            ids.forEach { id ->
                val options = manager.getAppWidgetOptions(id)
                val views = buildViews(context, id, options, data)
                manager.updateAppWidget(id, views)
            }
        }

        suspend fun loadWidgetData(context: Context): LoadedData {
            val spSettings = try {
                context.getSharedPreferences("lernspace_settings", Context.MODE_PRIVATE)
            } catch (_: Exception) {
                null
            }
            val weekStartsOnMonday = spSettings?.getBoolean("week_starts_monday", true) ?: true
            val themeMode = spSettings?.getString("theme_mode", "SYSTEM") ?: "SYSTEM"
            val isDarkWidget = when (themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            }
            return try {
                val db = LernspaceDatabase.getInstance(context)
                val events = db.calendarEventDao().getAllEvents().firstOrNull() ?: emptyList()
                val tasks = db.taskDao().getAllActiveTasks().firstOrNull() ?: emptyList()
                val subjects = db.subjectDao().getAllActiveSubjects().firstOrNull() ?: emptyList()
                LoadedData(
                    events = events,
                    tasks = tasks,
                    subjectsById = subjects.associateBy { it.id },
                    subjectsByName = subjects.associateBy { it.name.trim().lowercase(Locale.ENGLISH) },
                    weekStartsOnMonday = weekStartsOnMonday,
                    isDarkWidget = isDarkWidget
                )
            } catch (_: Exception) {
                LoadedData(emptyList(), emptyList(), emptyMap(), emptyMap(), weekStartsOnMonday, isDarkWidget)
            }
        }

        fun buildViews(
            context: Context,
            widgetId: Int,
            options: Bundle?,
            data: LoadedData
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_weekly_calendar)
            val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val weekOffset = sp.getInt("week_offset_$widgetId", 0)

            val today = LocalDate.now()
            val firstDayOfWeek = if (data.weekStartsOnMonday) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
            val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
            val weekStart = currentWeekStart.plusWeeks(weekOffset.toLong())
            val weekDates = (0 until 7).map { weekStart.plusDays(it.toLong()) }

            // Header month label (e.g. "Dec 2026" or "Nov – Dec 2026")
            val endOfWeek = weekDates.last()
            val monthLabel = if (weekStart.month == endOfWeek.month) {
                "${weekStart.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${weekStart.year}"
            } else if (weekStart.year == endOfWeek.year) {
                "${weekStart.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} – ${endOfWeek.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${endOfWeek.year}"
            } else {
                "${weekStart.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${weekStart.year}"
            }
            views.setTextViewText(R.id.wcal_month_label, monthLabel)
            views.setViewVisibility(R.id.wcal_btn_today, if (weekOffset == 0) View.GONE else View.VISIBLE)

            // Determine responsive density based on widget height
            val maxH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0
            val minH = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 260) ?: 260
            val effectiveH = maxOf(minH, maxH)
            val maxPillsPerCol: Int
            val maxAgendaRows: Int
            when {
                effectiveH < 235 -> {
                    maxPillsPerCol = 3
                    maxAgendaRows = 0
                }
                effectiveH < 325 -> {
                    maxPillsPerCol = 4
                    maxAgendaRows = 3
                }
                effectiveH < 430 -> {
                    maxPillsPerCol = 4
                    maxAgendaRows = 5
                }
                else -> {
                    maxPillsPerCol = 6
                    maxAgendaRows = 5
                }
            }
            val showAgenda = maxAgendaRows > 0

            // Selected date within this displayed week
            val savedSelectedIso = sp.getString("selected_day_$widgetId", null)
            val parsedSelected = savedSelectedIso?.let {
                try { LocalDate.parse(it) } catch (_: Exception) { null }
            }
            val selectedDate = when {
                parsedSelected != null && parsedSelected in weekDates -> parsedSelected
                today in weekDates -> today
                else -> weekStart
            }

            val dayItemsMap = weekDates.associateWith { date ->
                collectItemsForDate(date, today, data)
            }

            val isDark = data.isDarkWidget
            val primaryTextColor = ContextCompat.getColor(
                context,
                if (isDark) R.color.widget_cal_dark_text_primary else R.color.widget_cal_text_primary
            )
            val secondaryTextColor = ContextCompat.getColor(
                context,
                if (isDark) R.color.widget_cal_dark_text_secondary else R.color.widget_cal_text_secondary
            )
            val todayAccentColor = ContextCompat.getColor(
                context,
                if (isDark) R.color.widget_cal_dark_today_accent else R.color.widget_cal_today_accent
            )

            // Apply theme explicitly so system night mode doesn't override user's Light/Dark preference
            views.setInt(
                R.id.widget_wcal_root,
                "setBackgroundResource",
                if (isDark) R.drawable.widget_cal_bg_dark else R.drawable.widget_cal_bg
            )
            val btnBgRes = if (isDark) R.drawable.widget_cal_pill_btn_dark else R.drawable.widget_cal_pill_btn
            views.setInt(R.id.wcal_btn_today, "setBackgroundResource", btnBgRes)
            views.setInt(R.id.wcal_btn_prev_week, "setBackgroundResource", btnBgRes)
            views.setInt(R.id.wcal_btn_next_week, "setBackgroundResource", btnBgRes)
            views.setInt(R.id.wcal_btn_refresh, "setBackgroundResource", btnBgRes)
            views.setInt(R.id.wcal_btn_refresh, "setColorFilter", secondaryTextColor)
            views.setTextColor(R.id.wcal_month_label, primaryTextColor)
            views.setTextColor(R.id.wcal_btn_today, todayAccentColor)
            views.setTextColor(R.id.wcal_btn_prev_week, primaryTextColor)
            views.setTextColor(R.id.wcal_btn_next_week, primaryTextColor)
            views.setTextColor(R.id.wcal_agenda_header, todayAccentColor)
            views.setTextColor(R.id.wcal_btn_open_planner, secondaryTextColor)
            views.setTextColor(R.id.wcal_agenda_empty, secondaryTextColor)

            weekDates.forEachIndexed { dayIdx, date ->
                val isToday = date == today
                val isSelected = showAgenda && date == selectedDate

                val dayShort = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).take(3)
                views.setTextViewText(DAY_NAME_IDS[dayIdx], dayShort)
                views.setTextViewText(DAY_NUM_IDS[dayIdx], date.dayOfMonth.toString())

                views.setTextColor(DAY_NAME_IDS[dayIdx], if (isToday) todayAccentColor else secondaryTextColor)
                views.setTextColor(DAY_NUM_IDS[dayIdx], if (isToday) todayAccentColor else primaryTextColor)
                views.setTextColor(MORE_IDS[dayIdx], secondaryTextColor)

                when {
                    isToday -> views.setInt(
                        COL_IDS[dayIdx],
                        "setBackgroundResource",
                        if (isDark) R.drawable.widget_cal_today_col_dark else R.drawable.widget_cal_today_col_bg
                    )
                    isSelected -> views.setInt(
                        COL_IDS[dayIdx],
                        "setBackgroundResource",
                        if (isDark) R.drawable.widget_cal_selected_col_dark else R.drawable.widget_cal_selected_col_bg
                    )
                    else -> views.setInt(COL_IDS[dayIdx], "setBackgroundResource", 0)
                }

                val items = dayItemsMap[date].orEmpty()
                for (p in 0 until 6) {
                    val item = if (p < maxPillsPerCol) items.getOrNull(p) else null
                    val containerId = PILL_CONTAINERS[dayIdx][p]
                    if (item != null) {
                        views.setViewVisibility(containerId, View.VISIBLE)
                        views.setInt(containerId, "setBackgroundResource", item.tone.pillDrawableRes)
                        views.setTextViewText(PILL_TIMES[dayIdx][p], item.pillTime)
                        views.setTextViewText(PILL_TITLES[dayIdx][p], item.title)
                    } else {
                        views.setViewVisibility(containerId, View.GONE)
                    }
                }

                val overflow = (items.size - maxPillsPerCol).coerceAtLeast(0)
                if (overflow > 0) {
                    views.setViewVisibility(MORE_IDS[dayIdx], View.VISIBLE)
                    views.setTextViewText(MORE_IDS[dayIdx], "+$overflow")
                } else {
                    views.setViewVisibility(MORE_IDS[dayIdx], View.GONE)
                }

                // Tapping a day column: select day in agenda (or open Planner if already selected / compact)
                if (showAgenda) {
                    val selectIntent = Intent(context, LearnspaceWeeklyCalendarWidgetProvider::class.java).apply {
                        action = ACTION_SELECT_DAY
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        putExtra(EXTRA_DAY_ISO, date.toString())
                    }
                    val selectPi = PendingIntent.getBroadcast(
                        context,
                        widgetId * 100 + 20 + dayIdx,
                        selectIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(COL_IDS[dayIdx], selectPi)
                } else {
                    views.setOnClickPendingIntent(
                        COL_IDS[dayIdx],
                        openPlannerPendingIntent(context, widgetId * 100 + 20 + dayIdx)
                    )
                }
            }

            // Bottom Agenda Section ("Today" or selected date)
            if (!showAgenda) {
                views.setViewVisibility(R.id.wcal_agenda_section, View.GONE)
            } else {
                views.setViewVisibility(R.id.wcal_agenda_section, View.VISIBLE)
                val headerLabel = when (selectedDate) {
                    today -> "Today"
                    today.plusDays(1) -> "Tomorrow"
                    today.minusDays(1) -> "Yesterday"
                    else -> "${selectedDate.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}, ${selectedDate.dayOfMonth} ${selectedDate.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)}"
                }
                views.setTextViewText(R.id.wcal_agenda_header, headerLabel)

                val selectedItems = dayItemsMap[selectedDate].orEmpty()
                if (selectedItems.isEmpty()) {
                    views.setViewVisibility(R.id.wcal_agenda_empty, View.VISIBLE)
                    AG_ROW_IDS.forEach { views.setViewVisibility(it, View.GONE) }
                } else {
                    views.setViewVisibility(R.id.wcal_agenda_empty, View.GONE)
                    for (r in 0 until 5) {
                        val agItem = if (r < maxAgendaRows) selectedItems.getOrNull(r) else null
                        if (agItem != null) {
                            views.setViewVisibility(AG_ROW_IDS[r], View.VISIBLE)
                            views.setTextViewText(AG_TIME_IDS[r], agItem.detailTime)
                            views.setTextColor(AG_TIME_IDS[r], secondaryTextColor)
                            views.setTextViewText(AG_TITLE_IDS[r], agItem.title)
                            views.setTextColor(
                                AG_TITLE_IDS[r],
                                ContextCompat.getColor(
                                    context,
                                    if (isDark) agItem.tone.agendaDarkTextColorRes else agItem.tone.agendaLightTextColorRes
                                )
                            )
                            views.setOnClickPendingIntent(
                                AG_ROW_IDS[r],
                                openPlannerPendingIntent(context, widgetId * 100 + 40 + r)
                            )
                        } else {
                            views.setViewVisibility(AG_ROW_IDS[r], View.GONE)
                        }
                    }
                }
            }

            // Navigation & Action PendingIntents
            views.setOnClickPendingIntent(
                R.id.wcal_btn_prev_week,
                broadcastPendingIntent(context, widgetId, ACTION_PREV_WEEK, widgetId * 100 + 1)
            )
            views.setOnClickPendingIntent(
                R.id.wcal_btn_next_week,
                broadcastPendingIntent(context, widgetId, ACTION_NEXT_WEEK, widgetId * 100 + 2)
            )
            views.setOnClickPendingIntent(
                R.id.wcal_btn_today,
                broadcastPendingIntent(context, widgetId, ACTION_TODAY, widgetId * 100 + 3)
            )
            val refreshIntent = Intent(context, LearnspaceWeeklyCalendarWidgetProvider::class.java).apply {
                action = LearnspaceStudyWidgetProvider.ACTION_REFRESH_WIDGET
            }
            views.setOnClickPendingIntent(
                R.id.wcal_btn_refresh,
                PendingIntent.getBroadcast(
                    context,
                    widgetId * 100 + 4,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            val plannerPi = openPlannerPendingIntent(context, widgetId * 100 + 5)
            views.setOnClickPendingIntent(R.id.wcal_btn_open_planner, plannerPi)
            views.setOnClickPendingIntent(R.id.wcal_month_label, plannerPi)
            views.setOnClickPendingIntent(R.id.widget_wcal_root, plannerPi)

            return views
        }

        private fun broadcastPendingIntent(
            context: Context,
            widgetId: Int,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, LearnspaceWeeklyCalendarWidgetProvider::class.java).apply {
                this.action = action
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun openPlannerPendingIntent(context: Context, requestCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = LearnspaceStudyWidgetProvider.ACTION_WIDGET_OPEN_ROUTE
                putExtra(LearnspaceStudyWidgetProvider.EXTRA_WIDGET_ROUTE, Screen.Planner.route)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun collectItemsForDate(
            date: LocalDate,
            today: LocalDate,
            data: LoadedData
        ): List<WeeklyCalItem> {
            val dow = date.dayOfWeek.value // 1=Mon..7=Sun
            val dayOffsetFromToday = ChronoUnit.DAYS.between(today, date).toInt()
            val result = mutableListOf<WeeklyCalItem>()

            // 1. Recurring weekly classes & dated planner items
            data.events.filter { ev ->
                !ev.isCompleted && (
                    (ev.isWeeklyClass && ev.dayOfWeek == dow) ||
                        (!ev.isWeeklyClass && ev.dayOffset == dayOffsetFromToday)
                    )
            }.distinctBy {
                "${it.startTime}|${it.endTime}|${it.title}|${it.subjectName}"
            }.forEach { ev ->
                val startStr = ev.startTime.trim()
                val endStr = ev.endTime.trim()
                val isAllDay = startStr.isBlank() || startStr.equals("All day", ignoreCase = true)
                val pillTime = when {
                    isAllDay -> "All day"
                    endStr.isNotBlank() -> "$startStr–$endStr"
                    else -> startStr
                }
                val title = buildString {
                    val main = ev.subjectName?.takeIf { it.isNotBlank() && ev.isWeeklyClass } ?: ev.title
                    append(main.ifBlank { "Jadwal" })
                    ev.locationOrRoom?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                }
                val sortMins = if (isAllDay) -1 else ScheduleMathUtils.parseTimeHHmm(startStr)
                val matchedSubject = ev.subjectId?.let { data.subjectsById[it] }
                    ?: ev.subjectName?.trim()?.lowercase(Locale.ENGLISH)?.let { data.subjectsByName[it] }
                val tone = resolveTone(
                    subject = matchedSubject,
                    eventType = ev.eventType,
                    priority = null
                )
                result.add(
                    WeeklyCalItem(
                        pillTime = pillTime,
                        detailTime = pillTime,
                        title = title,
                        sortMinutes = sortMins,
                        isAllDay = isAllDay,
                        tone = tone
                    )
                )
            }

            // 2. Active tasks due on this date
            data.tasks.filter { task ->
                task.archivedAt == null &&
                    task.status != "COMPLETED" &&
                    task.status != "CANCELLED"
            }.forEach { task ->
                val dueLocal = PlannerDateUtils.parseDueLocalDate(task.dueDate, task.dueDayNumber, today)
                if (dueLocal == date) {
                    val rawTime = task.dueTime.trim()
                    val isEndOfDay = rawTime.isBlank() || rawTime == "23:59"
                    val pillTime = if (isEndOfDay) "Due" else "Due $rawTime"
                    val detailTime = if (isEndOfDay) "All day" else rawTime
                    val sortMins = if (isEndOfDay) 23 * 60 + 59 else ScheduleMathUtils.parseTimeHHmm(rawTime)
                    val matchedSubject = task.subjectId?.let { data.subjectsById[it] }
                        ?: task.subjectName?.trim()?.lowercase(Locale.ENGLISH)?.let { data.subjectsByName[it] }
                    val tone = resolveTone(
                        subject = matchedSubject,
                        eventType = "ASSIGNMENT_DEADLINE",
                        priority = task.priority
                    )
                    result.add(
                        WeeklyCalItem(
                            pillTime = pillTime,
                            detailTime = detailTime,
                            title = task.title.ifBlank { "Tugas" },
                            sortMinutes = sortMins,
                            isAllDay = isEndOfDay,
                            tone = tone
                        )
                    )
                }
            }

            return result.sortedWith(
                compareBy<WeeklyCalItem> { it.sortMinutes }
                    .thenBy { it.title }
            )
        }

        private fun resolveTone(
            subject: SubjectEntity?,
            eventType: String,
            priority: String?
        ): WeeklyCalTone {
            val rawColor = subject?.colorArgb
            if (rawColor != null && rawColor != 0L) {
                // SubjectEntity stores either Compose sRGB Color.value.toLong() (lower 32 bits == 0)
                // or a 32-bit ARGB Int/Long (lower 32 bits != 0).
                val argbInt = if ((rawColor and 0xFFFFFFFFL) == 0L) {
                    androidx.compose.ui.graphics.Color(rawColor.toULong()).toArgb()
                } else {
                    rawColor.toInt()
                }
                if (argbInt != 0) {
                    return toneFromColorArgb(argbInt)
                }
            }
            if (priority == "HIGH") return WeeklyCalTone.RED
            return when (eventType.uppercase(Locale.ENGLISH)) {
                "EXAM" -> WeeklyCalTone.RED
                "LAB" -> WeeklyCalTone.GREEN
                "STUDY_SESSION", "HYBRID_SUGGESTION" -> WeeklyCalTone.TEAL
                "ASSIGNMENT_DEADLINE" -> WeeklyCalTone.PINK
                "LECTURE" -> WeeklyCalTone.PURPLE
                else -> WeeklyCalTone.BLUE
            }
        }

        private fun toneFromColorArgb(colorInt: Int): WeeklyCalTone {
            val hsv = FloatArray(3)
            Color.colorToHSV(colorInt, hsv)
            val hue = hsv[0]
            val sat = hsv[1]
            if (sat < 0.14f) return WeeklyCalTone.NEUTRAL
            return when {
                hue < 18f || hue >= 348f -> WeeklyCalTone.RED
                hue < 58f -> WeeklyCalTone.AMBER
                hue < 168f -> WeeklyCalTone.GREEN
                hue < 198f -> WeeklyCalTone.TEAL
                hue < 252f -> WeeklyCalTone.BLUE
                hue < 305f -> WeeklyCalTone.PURPLE
                else -> WeeklyCalTone.PINK
            }
        }
    }
}
