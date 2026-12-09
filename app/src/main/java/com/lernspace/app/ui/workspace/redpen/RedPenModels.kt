package com.lernspace.app.ui.workspace.redpen

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.ink.strokes.Stroke
import com.lernspace.app.ui.workspace.model.TextBoxElement
import java.util.UUID

enum class RedPenSeverity {
    CORRECT,
    WARNING,
    ERROR
}

enum class RedPenOverallVerdict {
    ALL_CORRECT,
    NEEDS_FIX,
    INCOMPLETE,
    UNCLEAR
}

data class RedPenClusteredLine(
    val lineNumber: Int,
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float,
    val strokes: List<Stroke>,
    val textBoxes: List<TextBoxElement> = emptyList()
) {
    val bounds: Rect
        get() = Rect(minX, minY, maxX, maxY)
}

data class RedPenLineFeedback(
    val lineNumber: Int,
    val severity: RedPenSeverity,
    val shortLabel: String,
    val socraticHint: String,
    val deeperHint: String = "",
    val conceptTag: String = "",
    val readText: String = ""
)

data class RedPenAnnotation(
    val line: RedPenClusteredLine,
    val feedback: RedPenLineFeedback
)

data class RedPenSession(
    val id: String = UUID.randomUUID().toString(),
    val pageIndex: Int,
    val selectionBounds: Rect,
    val overallVerdict: RedPenOverallVerdict,
    val summary: String,
    val annotations: List<RedPenAnnotation>,
    val activeLineNumber: Int?,
    val snapshotBitmapForMimo: Bitmap? = null,
    val isRevealingDeeperHint: Boolean = false,
    val hasUncheckedEdits: Boolean = false,
    val initialInkSignature: String = ""
)
