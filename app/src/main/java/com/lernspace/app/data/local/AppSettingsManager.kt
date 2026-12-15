package com.lernspace.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.lernspace.app.ui.workspace.model.ConnectorEndpoint
import com.lernspace.app.ui.workspace.model.ConnectorLineType
import com.lernspace.app.ui.workspace.model.GeometricShapeType
import com.lernspace.app.ui.workspace.model.LassoMode
import com.lernspace.app.ui.workspace.model.NoteTool
import com.lernspace.app.ui.workspace.model.PaperColor
import com.lernspace.app.ui.workspace.model.PaperStyle
import com.lernspace.app.ui.workspace.model.PenBrushType
import com.lernspace.app.ui.workspace.model.PenStrokeStyle

enum class Handedness(val title: String, val description: String) {
    RIGHT_HANDED("Tangan Kanan (Right-Handed)", "Navigasi rail di sisi kiri, area layar bebas untuk tangan kanan"),
    LEFT_HANDED("Kidal (Left-Handed)", "Navigasi rail dipindah ke sisi kanan agar pergelangan tangan kiri tidak menyenggol menu")
}

enum class ShapeSnapSensitivity(val title: String, val thresholdMs: Long, val description: String) {
    FAST("Cepat (180ms)", 180L, "Sangat responsif, langsung mengunci bentuk geometri sesaat setelah berhenti menggores"),
    NORMAL("Standar (260ms)", 260L, "Seimbang dan nyaman untuk menulis serta menggambar sehari-hari (Rekomendasi)"),
    RELAXED("Rileks (400ms)", 400L, "Memerlukan jeda tahan lebih lama, mencegah salah deteksi saat berpikir di atas kanvas"),
    OFF("Nonaktif (Mati)", Long.MAX_VALUE, "Coretan bebas murni tanpa auto-shape locking")
}

enum class AppThemeMode(val title: String, val description: String) {
    SYSTEM("Mengikuti Sistem", "Menyesuaikan otomatis dengan tema gelap/terang sistem tablet Anda"),
    LIGHT("Mode Terang", "Tampilan bersih cerah bernuansa kertas akademik"),
    DARK("Mode Gelap", "Tampilan gelap elegan yang nyaman untuk belajar di ruangan redup")
}

enum class TouchInputMode(val title: String, val description: String) {
    STYLUS_ONLY(
        "Hanya Stylus (Rekomendasi)",
        "Goresan hanya direspon oleh pena stylus. Sentuhan 1 & 2 jari untuk menggeser & zoom (Palm Rejection aktif penuh)"
    ),
    FINGER_AND_STYLUS(
        "Sentuhan Tangan & Stylus",
        "1 sentuhan jari atau stylus untuk coret-coret catatan, 2 jari untuk menggeser (pan) dan zoom kanvas"
    )
}

enum class EraserMode(val title: String, val description: String) {
    PIXEL("Pixel / Bagian", "Menghapus hanya bagian goresan di dalam radius lingkaran penghapus"),
    STROKE("Goresan Utuh", "Menghapus seluruh goresan yang tersentuh lingkaran penghapus")
}

enum class WorkspaceSortOrder(val label: String) {
    RECENT("Terbaru"),
    TITLE_ASC("Judul A-Z")
}

enum class AppLanguage(
    val code: String,
    val nativeTitle: String,
    val subtitleEn: String,
    val subtitleId: String
) {
    ENGLISH("en", "English", "English interface", "Antarmuka bahasa Inggris"),
    INDONESIAN("id", "Bahasa Indonesia", "Indonesian interface", "Antarmuka bahasa Indonesia")
}

enum class CanvasGestureAction(val labelEn: String, val labelId: String) {
    NONE("Off", "Nonaktif"),
    UNDO("Undo", "Undo"),
    REDO("Redo", "Redo"),
    SWITCH_PEN_ERASER("Pen / Eraser", "Pena / Penghapus"),
    TOGGLE_HIGHLIGHTER("Pen / Highlighter", "Pena / Highlighter"),
    SELECT_LASSO("Lasso", "Lasso"),
    RESET_ZOOM("Reset Zoom", "Reset Zoom"),
    TOGGLE_RULER("Ruler", "Penggaris"),
    TOGGLE_DARK_PAPER("Dark Paper", "Kertas Gelap")
}

/**
 * Single source of truth for user preferences on the tablet.
 * Persists instantaneously to Android SharedPreferences and provides reactive Compose states.
 */
object AppSettingsManager {
    private const val PREFS_NAME = "lernspace_settings"
    private const val KEY_HANDEDNESS = "handedness"
    private const val KEY_SHAPE_SENSITIVITY = "shape_sensitivity"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_APP_LANGUAGE = "app_language"
    private const val KEY_DEFAULT_PAPER = "default_paper"
    private const val KEY_DEFAULT_PAPER_COLOR = "default_paper_color"
    private const val KEY_TOUCH_INPUT_MODE = "touch_input_mode"
    private const val KEY_ERASER_RADIUS = "eraser_radius"
    private const val KEY_ERASER_MODE = "eraser_mode"
    private const val KEY_AUTO_SELECT_PEN_AFTER_ERASE = "auto_select_pen_after_erase"
    private const val KEY_LASSO_MODE = "lasso_mode"
    private const val KEY_SCRIBBLE_TO_ERASE = "scribble_to_erase"
    private const val KEY_AUTO_MATH_NOTES = "auto_math_notes_enabled"

    // Note Tool Presets persistence
    private const val KEY_ACTIVE_TOOL = "active_note_tool"
    private const val KEY_PEN_COLOR = "pen_color"
    private const val KEY_PEN_THICKNESS = "pen_thickness"
    private const val KEY_FOUNTAIN_PEN_COLOR = "fountain_pen_color"
    private const val KEY_FOUNTAIN_PEN_THICKNESS = "fountain_pen_thickness"
    private const val KEY_BALLPOINT_PEN_COLOR = "ballpoint_pen_color"
    private const val KEY_BALLPOINT_PEN_THICKNESS = "ballpoint_pen_thickness"
    private const val KEY_PEN_BRUSH_TYPE = "pen_brush_type"
    private const val KEY_PEN_STROKE_STYLE = "pen_stroke_style"
    private const val KEY_PEN_TIP_SHARPNESS = "pen_tip_sharpness"
    private const val KEY_PEN_PRESSURE_SENSITIVITY = "pen_pressure_sensitivity"
    private const val KEY_PEN_TIP_FLATNESS = "pen_tip_flatness"
    private const val KEY_PEN_STABILIZATION = "pen_stabilization"
    private const val KEY_HIGHLIGHTER_COLOR = "highlighter_color"
    private const val KEY_HIGHLIGHTER_THICKNESS = "highlighter_thickness"
    private const val KEY_SELECTED_SHAPE_TYPE = "selected_shape_type"
    private const val KEY_PINNED_NOTE_IDS = "pinned_note_ids"
    private const val KEY_WORKSPACE_SORT_ORDER = "workspace_sort_order"

    // Planner, Reminders & Availability Window persistence
    private const val KEY_REMINDERS_ENABLED = "reminders_enabled"
    private const val KEY_DEFAULT_REMINDER_LEAD_MINS = "default_reminder_lead_mins"
    private const val KEY_QUIET_HOURS_ENABLED = "quiet_hours_enabled"
    private const val KEY_QUIET_HOURS_START = "quiet_hours_start_hour"
    private const val KEY_QUIET_HOURS_END = "quiet_hours_end_hour"
    private const val KEY_WEEK_STARTS_MONDAY = "week_starts_monday"
    private const val KEY_AVAIL_START_HOUR = "availability_start_hour"
    private const val KEY_AVAIL_END_HOUR = "availability_end_hour"
    private const val KEY_AVAIL_DAYS = "availability_days"
    private const val KEY_SCHEDULER_BUFFER_MINS = "scheduler_buffer_mins"
    private const val KEY_ASKED_NOTIF_PERM = "asked_notification_permission"
    private const val KEY_GESTURE_TWO_FINGER_TAP = "gesture_two_finger_tap"
    private const val KEY_GESTURE_THREE_FINGER_TAP = "gesture_three_finger_tap"
    private const val KEY_GESTURE_DOUBLE_TAP = "gesture_double_tap"

    val DEFAULT_PEN_COLOR = Color(0xFF0F172A)
    val DEFAULT_HIGHLIGHTER_COLOR = Color(0xFFFDE047)

    var handedness by mutableStateOf(Handedness.RIGHT_HANDED)
    var shapeSensitivity by mutableStateOf(ShapeSnapSensitivity.NORMAL)
    var themeMode by mutableStateOf(AppThemeMode.SYSTEM)
    var appLanguage by mutableStateOf(AppLanguage.ENGLISH)
    var defaultPaperStyle by mutableStateOf(PaperStyle.RULED)
    var defaultPaperColor by mutableStateOf(PaperColor.SOFT_WHITE)
    var touchInputMode by mutableStateOf(TouchInputMode.STYLUS_ONLY)
    var eraserRadius by mutableFloatStateOf(30f)
    var eraserMode by mutableStateOf(EraserMode.PIXEL)
    var autoSelectPenAfterErase by mutableStateOf(false)
    var lassoMode by mutableStateOf(LassoMode.FREEHAND)
    var isScribbleToEraseEnabled by mutableStateOf(true)
    var isAutoMathNotesEnabled by mutableStateOf(true)

    // Reactive states for Note Tool presets
    var activeTool by mutableStateOf(NoteTool.PEN)
    var fountainPenColor by mutableStateOf(DEFAULT_PEN_COLOR)
    var fountainPenThickness by mutableFloatStateOf(4f)
    var ballpointPenColor by mutableStateOf(DEFAULT_PEN_COLOR)
    var ballpointPenThickness by mutableFloatStateOf(4f)
    var penBrushType by mutableStateOf(PenBrushType.PRESSURE_PEN)
    var penStrokeStyle by mutableStateOf(PenStrokeStyle.SOLID)
    var penTipSharpness by mutableFloatStateOf(0.50f)
    var penPressureSensitivity by mutableFloatStateOf(0.50f)
    var penTipFlatness by mutableFloatStateOf(0.33f)
    var penStabilization by mutableFloatStateOf(0.15f)

    val penColor: Color
        get() = when (penBrushType) {
            PenBrushType.PRESSURE_PEN -> fountainPenColor
            PenBrushType.MARKER -> ballpointPenColor
        }

    val penThickness: Float
        get() = when (penBrushType) {
            PenBrushType.PRESSURE_PEN -> fountainPenThickness
            PenBrushType.MARKER -> ballpointPenThickness
        }
    var highlighterColor by mutableStateOf(DEFAULT_HIGHLIGHTER_COLOR)
    var highlighterThickness by mutableFloatStateOf(24f)
    var selectedShapeType by mutableStateOf(GeometricShapeType.RECTANGLE)
    var connectorLineType by mutableStateOf(ConnectorLineType.CURVED)
    var connectorStartEndpoint by mutableStateOf(ConnectorEndpoint.NONE)
    var connectorEndEndpoint by mutableStateOf(ConnectorEndpoint.ARROW)
    var pinnedNoteIds by mutableStateOf<Set<String>>(emptySet())
    var workspaceSortOrder by mutableStateOf(WorkspaceSortOrder.RECENT)

    // Reactive states for Planner, Reminders & Availability Windows
    var remindersEnabled by mutableStateOf(true)
    var defaultReminderLeadMinutes by mutableIntStateOf(60)
    var quietHoursEnabled by mutableStateOf(false)
    var quietHoursStartHour by mutableIntStateOf(22)
    var quietHoursEndHour by mutableIntStateOf(7)
    var weekStartsOnMonday by mutableStateOf(true)
    var availabilityStartHour by mutableIntStateOf(8)
    var availabilityEndHour by mutableIntStateOf(21)
    var availabilityDays by mutableStateOf(setOf(1, 2, 3, 4, 5, 6, 7))
    var schedulerBufferMinutes by mutableIntStateOf(15)
    var hasAskedNotificationPermission by mutableStateOf(false)
    var twoFingerTapAction by mutableStateOf(CanvasGestureAction.UNDO)
        private set
    var threeFingerTapAction by mutableStateOf(CanvasGestureAction.REDO)
        private set
    var doubleTapAction by mutableStateOf(CanvasGestureAction.RESET_ZOOM)
        private set

    val isFingerDrawingEnabled: Boolean
        get() = touchInputMode == TouchInputMode.FINGER_AND_STYLUS

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        handedness = try {
            Handedness.valueOf(sp.getString(KEY_HANDEDNESS, Handedness.RIGHT_HANDED.name) ?: Handedness.RIGHT_HANDED.name)
        } catch (e: Exception) {
            Handedness.RIGHT_HANDED
        }

        shapeSensitivity = try {
            ShapeSnapSensitivity.valueOf(sp.getString(KEY_SHAPE_SENSITIVITY, ShapeSnapSensitivity.NORMAL.name) ?: ShapeSnapSensitivity.NORMAL.name)
        } catch (e: Exception) {
            ShapeSnapSensitivity.NORMAL
        }

        themeMode = try {
            AppThemeMode.valueOf(sp.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name)
        } catch (e: Exception) {
            AppThemeMode.SYSTEM
        }

        appLanguage = try {
            AppLanguage.valueOf(sp.getString(KEY_APP_LANGUAGE, AppLanguage.ENGLISH.name) ?: AppLanguage.ENGLISH.name)
        } catch (e: Exception) {
            AppLanguage.ENGLISH
        }

        val savedPaper = sp.getString(KEY_DEFAULT_PAPER, PaperStyle.RULED.name) ?: PaperStyle.RULED.name
        defaultPaperStyle = if (savedPaper == "WARM_CREAM") {
            PaperStyle.RULED
        } else {
            try {
                PaperStyle.valueOf(savedPaper)
            } catch (e: Exception) {
                PaperStyle.RULED
            }
        }
        defaultPaperColor = try {
            val defaultColorName = if (savedPaper == "WARM_CREAM") PaperColor.WARM_CREAM.name else PaperColor.SOFT_WHITE.name
            PaperColor.valueOf(sp.getString(KEY_DEFAULT_PAPER_COLOR, defaultColorName) ?: defaultColorName)
        } catch (e: Exception) {
            PaperColor.SOFT_WHITE
        }

        touchInputMode = try {
            TouchInputMode.valueOf(sp.getString(KEY_TOUCH_INPUT_MODE, TouchInputMode.STYLUS_ONLY.name) ?: TouchInputMode.STYLUS_ONLY.name)
        } catch (e: Exception) {
            TouchInputMode.STYLUS_ONLY
        }

        eraserRadius = sp.getFloat(KEY_ERASER_RADIUS, 30f)

        eraserMode = try {
            EraserMode.valueOf(sp.getString(KEY_ERASER_MODE, EraserMode.PIXEL.name) ?: EraserMode.PIXEL.name)
        } catch (e: Exception) {
            EraserMode.PIXEL
        }

        autoSelectPenAfterErase = sp.getBoolean(KEY_AUTO_SELECT_PEN_AFTER_ERASE, false)
        lassoMode = try {
            LassoMode.valueOf(sp.getString(KEY_LASSO_MODE, LassoMode.FREEHAND.name) ?: LassoMode.FREEHAND.name)
        } catch (e: Exception) {
            LassoMode.FREEHAND
        }

        isScribbleToEraseEnabled = sp.getBoolean(KEY_SCRIBBLE_TO_ERASE, true)
        isAutoMathNotesEnabled = sp.getBoolean(KEY_AUTO_MATH_NOTES, true)

        activeTool = try {
            val toolName = sp.getString(KEY_ACTIVE_TOOL, NoteTool.PEN.name) ?: NoteTool.PEN.name
            val tool = NoteTool.valueOf(toolName)
            if (tool == NoteTool.IMAGE || tool == NoteTool.TEXT || tool == NoteTool.STICKY_NOTE) NoteTool.PEN else tool
        } catch (e: Exception) {
            NoteTool.PEN
        }

        val legacyPenColor = try {
            Color(sp.getInt(KEY_PEN_COLOR, DEFAULT_PEN_COLOR.toArgb()))
        } catch (e: Exception) {
            DEFAULT_PEN_COLOR
        }
        val legacyPenThickness = sp.getFloat(KEY_PEN_THICKNESS, 4f)

        fountainPenColor = try {
            Color(sp.getInt(KEY_FOUNTAIN_PEN_COLOR, legacyPenColor.toArgb()))
        } catch (e: Exception) {
            legacyPenColor
        }
        fountainPenThickness = sp.getFloat(KEY_FOUNTAIN_PEN_THICKNESS, legacyPenThickness)

        ballpointPenColor = try {
            Color(sp.getInt(KEY_BALLPOINT_PEN_COLOR, legacyPenColor.toArgb()))
        } catch (e: Exception) {
            legacyPenColor
        }
        ballpointPenThickness = sp.getFloat(KEY_BALLPOINT_PEN_THICKNESS, legacyPenThickness)

        penBrushType = try {
            PenBrushType.valueOf(sp.getString(KEY_PEN_BRUSH_TYPE, PenBrushType.PRESSURE_PEN.name) ?: PenBrushType.PRESSURE_PEN.name)
        } catch (e: Exception) {
            PenBrushType.PRESSURE_PEN
        }
        penStrokeStyle = try {
            PenStrokeStyle.valueOf(sp.getString(KEY_PEN_STROKE_STYLE, PenStrokeStyle.SOLID.name) ?: PenStrokeStyle.SOLID.name)
        } catch (e: Exception) {
            PenStrokeStyle.SOLID
        }
        penTipSharpness = sp.getFloat(KEY_PEN_TIP_SHARPNESS, 0.50f).coerceIn(0f, 1f)
        penPressureSensitivity = sp.getFloat(KEY_PEN_PRESSURE_SENSITIVITY, 0.50f).coerceIn(0f, 1f)
        penTipFlatness = sp.getFloat(KEY_PEN_TIP_FLATNESS, 0.33f).coerceIn(0f, 1f)
        penStabilization = sp.getFloat(KEY_PEN_STABILIZATION, 0.15f).coerceIn(0f, 1f)

        highlighterColor = try {
            val argb = sp.getInt(KEY_HIGHLIGHTER_COLOR, DEFAULT_HIGHLIGHTER_COLOR.toArgb())
            Color(argb)
        } catch (e: Exception) {
            DEFAULT_HIGHLIGHTER_COLOR
        }

        highlighterThickness = sp.getFloat(KEY_HIGHLIGHTER_THICKNESS, 24f)

        selectedShapeType = try {
            val shapeName = sp.getString(KEY_SELECTED_SHAPE_TYPE, GeometricShapeType.RECTANGLE.name) ?: GeometricShapeType.RECTANGLE.name
            GeometricShapeType.valueOf(shapeName)
        } catch (e: Exception) {
            GeometricShapeType.RECTANGLE
        }

        pinnedNoteIds = sp.getStringSet(KEY_PINNED_NOTE_IDS, emptySet())?.toSet() ?: emptySet()
        workspaceSortOrder = try {
            val sortName = sp.getString(KEY_WORKSPACE_SORT_ORDER, WorkspaceSortOrder.RECENT.name) ?: WorkspaceSortOrder.RECENT.name
            WorkspaceSortOrder.valueOf(sortName)
        } catch (e: Exception) {
            WorkspaceSortOrder.RECENT
        }

        remindersEnabled = sp.getBoolean(KEY_REMINDERS_ENABLED, true)
        defaultReminderLeadMinutes = sp.getInt(KEY_DEFAULT_REMINDER_LEAD_MINS, 60).coerceIn(5, 1440)
        quietHoursEnabled = sp.getBoolean(KEY_QUIET_HOURS_ENABLED, false)
        quietHoursStartHour = sp.getInt(KEY_QUIET_HOURS_START, 22).coerceIn(0, 23)
        quietHoursEndHour = sp.getInt(KEY_QUIET_HOURS_END, 7).coerceIn(0, 23)
        weekStartsOnMonday = sp.getBoolean(KEY_WEEK_STARTS_MONDAY, true)
        availabilityStartHour = sp.getInt(KEY_AVAIL_START_HOUR, 8).coerceIn(5, 22)
        availabilityEndHour = sp.getInt(KEY_AVAIL_END_HOUR, 21).coerceIn(6, 23)
        if (availabilityEndHour <= availabilityStartHour) {
            availabilityEndHour = (availabilityStartHour + 2).coerceAtMost(23)
        }
        val rawDays = sp.getString(KEY_AVAIL_DAYS, "1,2,3,4,5,6,7").orEmpty()
        availabilityDays = rawDays.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
            .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }
        schedulerBufferMinutes = sp.getInt(KEY_SCHEDULER_BUFFER_MINS, 15).coerceIn(0, 60)
        hasAskedNotificationPermission = sp.getBoolean(KEY_ASKED_NOTIF_PERM, false)
        twoFingerTapAction = loadGestureAction(sp, KEY_GESTURE_TWO_FINGER_TAP, CanvasGestureAction.UNDO)
        threeFingerTapAction = loadGestureAction(sp, KEY_GESTURE_THREE_FINGER_TAP, CanvasGestureAction.REDO)
        doubleTapAction = loadGestureAction(sp, KEY_GESTURE_DOUBLE_TAP, CanvasGestureAction.RESET_ZOOM)
    }

    private fun loadGestureAction(
        sp: SharedPreferences,
        key: String,
        fallback: CanvasGestureAction
    ): CanvasGestureAction {
        val raw = sp.getString(key, fallback.name) ?: fallback.name
        return runCatching { CanvasGestureAction.valueOf(raw) }.getOrDefault(fallback)
    }

    fun ensureSafeActiveTool() {
        if (activeTool == NoteTool.IMAGE || activeTool == NoteTool.TEXT || activeTool == NoteTool.STICKY_NOTE) {
            activeTool = NoteTool.PEN
        }
    }

    fun updateActiveTool(value: NoteTool) {
        activeTool = value
        if (value != NoteTool.IMAGE && value != NoteTool.TEXT && value != NoteTool.STICKY_NOTE) {
            prefs?.edit()?.putString(KEY_ACTIVE_TOOL, value.name)?.apply()
        }
    }

    fun updatePenColor(value: Color) {
        when (penBrushType) {
            PenBrushType.PRESSURE_PEN -> {
                fountainPenColor = value
                prefs?.edit()?.putInt(KEY_FOUNTAIN_PEN_COLOR, value.toArgb())?.apply()
            }
            PenBrushType.MARKER -> {
                ballpointPenColor = value
                prefs?.edit()?.putInt(KEY_BALLPOINT_PEN_COLOR, value.toArgb())?.apply()
            }
        }
    }

    fun updatePenThickness(value: Float) {
        when (penBrushType) {
            PenBrushType.PRESSURE_PEN -> {
                fountainPenThickness = value
                prefs?.edit()?.putFloat(KEY_FOUNTAIN_PEN_THICKNESS, value)?.apply()
            }
            PenBrushType.MARKER -> {
                ballpointPenThickness = value
                prefs?.edit()?.putFloat(KEY_BALLPOINT_PEN_THICKNESS, value)?.apply()
            }
        }
    }

    fun updatePenBrushType(value: PenBrushType) {
        penBrushType = value
        prefs?.edit()?.putString(KEY_PEN_BRUSH_TYPE, value.name)?.apply()
    }

    fun updatePenStrokeStyle(value: PenStrokeStyle) {
        penStrokeStyle = value
        prefs?.edit()?.putString(KEY_PEN_STROKE_STYLE, value.name)?.apply()
    }

    fun updatePenTipSharpness(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        penTipSharpness = clamped
        prefs?.edit()?.putFloat(KEY_PEN_TIP_SHARPNESS, clamped)?.apply()
    }

    fun updatePenPressureSensitivity(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        penPressureSensitivity = clamped
        prefs?.edit()?.putFloat(KEY_PEN_PRESSURE_SENSITIVITY, clamped)?.apply()
    }

    fun updatePenTipFlatness(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        penTipFlatness = clamped
        prefs?.edit()?.putFloat(KEY_PEN_TIP_FLATNESS, clamped)?.apply()
    }

    fun updatePenStabilization(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        penStabilization = clamped
        prefs?.edit()?.putFloat(KEY_PEN_STABILIZATION, clamped)?.apply()
    }

    fun updateHighlighterColor(value: Color) {
        highlighterColor = value
        prefs?.edit()?.putInt(KEY_HIGHLIGHTER_COLOR, value.toArgb())?.apply()
    }

    fun updateHighlighterThickness(value: Float) {
        highlighterThickness = value
        prefs?.edit()?.putFloat(KEY_HIGHLIGHTER_THICKNESS, value)?.apply()
    }

    fun updateSelectedShapeType(value: GeometricShapeType) {
        selectedShapeType = value
        prefs?.edit()?.putString(KEY_SELECTED_SHAPE_TYPE, value.name)?.apply()
    }

    fun updateConnectorLineType(value: ConnectorLineType) {
        connectorLineType = value
    }

    fun updateConnectorStartEndpoint(value: ConnectorEndpoint) {
        connectorStartEndpoint = value
    }

    fun updateConnectorEndEndpoint(value: ConnectorEndpoint) {
        connectorEndEndpoint = value
    }

    fun swapConnectorEndpoints() {
        val tmp = connectorStartEndpoint
        connectorStartEndpoint = connectorEndEndpoint
        connectorEndEndpoint = tmp
    }

    fun updateHandedness(value: Handedness) {
        handedness = value
        prefs?.edit()?.putString(KEY_HANDEDNESS, value.name)?.apply()
    }

    fun updateShapeSensitivity(value: ShapeSnapSensitivity) {
        shapeSensitivity = value
        prefs?.edit()?.putString(KEY_SHAPE_SENSITIVITY, value.name)?.apply()
    }

    fun updateThemeMode(value: AppThemeMode) {
        themeMode = value
        prefs?.edit()?.putString(KEY_THEME_MODE, value.name)?.apply()
    }

    fun updateAppLanguage(value: AppLanguage) {
        appLanguage = value
        prefs?.edit()?.putString(KEY_APP_LANGUAGE, value.name)?.apply()
    }

    fun updateDefaultPaperStyle(value: PaperStyle) {
        defaultPaperStyle = value
        prefs?.edit()?.putString(KEY_DEFAULT_PAPER, value.name)?.apply()
    }

    fun updateDefaultPaperColor(value: PaperColor) {
        defaultPaperColor = value
        prefs?.edit()?.putString(KEY_DEFAULT_PAPER_COLOR, value.name)?.apply()
    }

    fun updateTouchInputMode(value: TouchInputMode) {
        touchInputMode = value
        prefs?.edit()?.putString(KEY_TOUCH_INPUT_MODE, value.name)?.apply()
    }

    fun updateEraserRadius(value: Float) {
        eraserRadius = value
        prefs?.edit()?.putFloat(KEY_ERASER_RADIUS, value)?.apply()
    }

    fun updateEraserMode(value: EraserMode) {
        eraserMode = value
        prefs?.edit()?.putString(KEY_ERASER_MODE, value.name)?.apply()
    }

    fun updateAutoSelectPenAfterErase(enabled: Boolean) {
        autoSelectPenAfterErase = enabled
        prefs?.edit()?.putBoolean(KEY_AUTO_SELECT_PEN_AFTER_ERASE, enabled)?.apply()
    }

    fun updateLassoMode(mode: LassoMode) {
        lassoMode = mode
        prefs?.edit()?.putString(KEY_LASSO_MODE, mode.name)?.apply()
    }

    fun updateScribbleToErase(enabled: Boolean) {
        isScribbleToEraseEnabled = enabled
        prefs?.edit()?.putBoolean(KEY_SCRIBBLE_TO_ERASE, enabled)?.apply()
    }

    fun updateAutoMathNotes(enabled: Boolean) {
        isAutoMathNotesEnabled = enabled
        prefs?.edit()?.putBoolean(KEY_AUTO_MATH_NOTES, enabled)?.apply()
    }

    fun togglePinNote(noteId: String) {
        val next = if (pinnedNoteIds.contains(noteId)) {
            pinnedNoteIds - noteId
        } else {
            pinnedNoteIds + noteId
        }
        pinnedNoteIds = next
        prefs?.edit()?.putStringSet(KEY_PINNED_NOTE_IDS, next)?.apply()
    }

    fun updateWorkspaceSortOrder(order: WorkspaceSortOrder) {
        workspaceSortOrder = order
        prefs?.edit()?.putString(KEY_WORKSPACE_SORT_ORDER, order.name)?.apply()
    }

    fun updateRemindersEnabled(enabled: Boolean) {
        remindersEnabled = enabled
        prefs?.edit()?.putBoolean(KEY_REMINDERS_ENABLED, enabled)?.apply()
    }

    fun updateDefaultReminderLeadMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(5, 1440)
        defaultReminderLeadMinutes = clamped
        prefs?.edit()?.putInt(KEY_DEFAULT_REMINDER_LEAD_MINS, clamped)?.apply()
    }

    fun updateQuietHours(enabled: Boolean, startHour: Int = quietHoursStartHour, endHour: Int = quietHoursEndHour) {
        quietHoursEnabled = enabled
        quietHoursStartHour = startHour.coerceIn(0, 23)
        quietHoursEndHour = endHour.coerceIn(0, 23)
        prefs?.edit()
            ?.putBoolean(KEY_QUIET_HOURS_ENABLED, enabled)
            ?.putInt(KEY_QUIET_HOURS_START, quietHoursStartHour)
            ?.putInt(KEY_QUIET_HOURS_END, quietHoursEndHour)
            ?.apply()
    }

    fun updateWeekStartsOnMonday(mondayFirst: Boolean) {
        weekStartsOnMonday = mondayFirst
        prefs?.edit()?.putBoolean(KEY_WEEK_STARTS_MONDAY, mondayFirst)?.apply()
    }

    fun updateAvailabilityWindow(startHour: Int, endHour: Int, days: Set<Int> = availabilityDays) {
        val safeStart = startHour.coerceIn(5, 22)
        val safeEnd = endHour.coerceIn(safeStart + 1, 23)
        val safeDays = days.filter { it in 1..7 }.toSet().ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }
        availabilityStartHour = safeStart
        availabilityEndHour = safeEnd
        availabilityDays = safeDays
        prefs?.edit()
            ?.putInt(KEY_AVAIL_START_HOUR, safeStart)
            ?.putInt(KEY_AVAIL_END_HOUR, safeEnd)
            ?.putString(KEY_AVAIL_DAYS, safeDays.sorted().joinToString(","))
            ?.apply()
    }

    fun updateSchedulerBufferMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(0, 60)
        schedulerBufferMinutes = clamped
        prefs?.edit()?.putInt(KEY_SCHEDULER_BUFFER_MINS, clamped)?.apply()
    }

    fun markNotificationPermissionAsked() {
        hasAskedNotificationPermission = true
        prefs?.edit()?.putBoolean(KEY_ASKED_NOTIF_PERM, true)?.apply()
    }

    fun updateTwoFingerTapAction(action: CanvasGestureAction) {
        twoFingerTapAction = action
        prefs?.edit()?.putString(KEY_GESTURE_TWO_FINGER_TAP, action.name)?.apply()
    }

    fun updateThreeFingerTapAction(action: CanvasGestureAction) {
        threeFingerTapAction = action
        prefs?.edit()?.putString(KEY_GESTURE_THREE_FINGER_TAP, action.name)?.apply()
    }

    fun updateDoubleTapAction(action: CanvasGestureAction) {
        doubleTapAction = action
        prefs?.edit()?.putString(KEY_GESTURE_DOUBLE_TAP, action.name)?.apply()
    }

    fun resetCanvasGestures() {
        updateTwoFingerTapAction(CanvasGestureAction.UNDO)
        updateThreeFingerTapAction(CanvasGestureAction.REDO)
        updateDoubleTapAction(CanvasGestureAction.RESET_ZOOM)
    }
}

