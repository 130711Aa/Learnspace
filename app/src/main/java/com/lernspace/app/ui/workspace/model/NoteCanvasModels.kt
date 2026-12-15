package com.lernspace.app.ui.workspace.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.ink.strokes.Stroke
import com.lernspace.app.ui.workspace.document.DocxDocumentCodec
import java.util.UUID

enum class NoteTool {
    PEN,
    HIGHLIGHTER,
    ERASER,
    SHAPE,
    LASSO,
    TEXT,
    STICKY_NOTE,
    IMAGE
}

enum class LassoMode(val label: String) {
    FREEHAND("Freehand"),
    RECTANGULAR("Rectangular")
}

enum class GeometricShapeType(val label: String) {
    LINE("Garis Lurus"),
    RECTANGLE("Kotak / Persegi"),
    CIRCLE("Lingkaran / Oval"),
    TRIANGLE("Segitiga"),
    ARROW("Konektor / Panah")
}

enum class ConnectorLineType(val label: String) {
    STRAIGHT("Lurus"),
    ELBOW("Siku"),
    CURVED("Lengkung")
}

enum class ConnectorEndpoint(val label: String) {
    NONE("Garis"),
    ARROW("Panah"),
    DOT("Titik")
}

data class ShapeAnchorPoint(
    val position: androidx.compose.ui.geometry.Offset,
    val normal: androidx.compose.ui.geometry.Offset,
    val targetStroke: Stroke? = null,
    val targetTextBoxId: String? = null,
    val targetImageId: String? = null,
    val anchorIndex: Int = 0
)

data class ConnectorBinding(
    val connectorStroke: Stroke,
    val lineType: ConnectorLineType,
    val startEndpoint: ConnectorEndpoint,
    val endEndpoint: ConnectorEndpoint,
    val startAnchor: ShapeAnchorPoint?,
    val endAnchor: ShapeAnchorPoint?,
    val startFreePoint: androidx.compose.ui.geometry.Offset,
    val endFreePoint: androidx.compose.ui.geometry.Offset
)

enum class PenBrushType(val displayName: String) {
    PRESSURE_PEN("Fountain Pen"),
    MARKER("Ball Pen")
}

enum class PenStrokeStyle(val label: String) {
    SOLID("Solid"),
    DASHED("Dashed"),
    DOTTED("Dotted")
}

enum class PaperStyle(val displayName: String) {
    RULED("Ruled Lines"),
    GRID("Math Grid"),
    DOTTED("Dot Grid"),
    CORNELL("Cornell Notes"),
    BLANK("Blank Paper")
}

enum class PaperColor(val displayName: String) {
    SOFT_WHITE("Soft White"),
    WARM_CREAM("Warm Cream")
}

enum class PaperSize(val displayName: String, val portraitWidth: Float, val portraitHeight: Float) {
    A4("A4", 1800f, 2545f),
    A5("A5", 1480f, 2093f),
    B5("B5", 1600f, 2268f),
    LETTER("Letter", 1850f, 2394f);

    companion object {
        fun fromString(raw: String?): PaperSize =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: A4
    }
}

enum class PaperOrientation(val displayName: String) {
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape");

    companion object {
        fun fromString(raw: String?): PaperOrientation =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PORTRAIT
    }
}

/**
 * Fundamental canvas medium type chosen strictly at creation time and immutable afterwards.
 */
enum class NoteCanvasType(val title: String, val description: String) {
    PAGED_NOTE("Buku Berhalaman", "Halaman berurutan dengan template garis tetap (Page 1 of N)"),
    PDF_DOCUMENT("Dokumen PDF", "Anotasi & coret-coret langsung di atas file PDF yang diimpor"),
    INFINITE_SCRATCHPAD("Scratchpad Bebas", "Papan kanvas tak terbatas untuk coretan cepat & mind mapping"),
    DOC_DOCUMENT("Dokumen Teks (.doc)", "Dokumen ketik native dengan toolbar lengkap ala Google Docs / Word")
}

object CanvasConstants {
    const val PAGE_WIDTH = 1800f
    const val PAGE_HEIGHT = 2545f // Standard ISO 216 A4 ratio: 1800 * 1.414 ≈ 2545f
    const val PAGE_GAP = 64f

    // Standard Ruled Paper Metrics (exact 1:1 synchronization between Compose & PdfRenderer)
    const val RULED_MARGIN_X = 140f
    const val RULED_FIRST_LINE_Y = 160f
    const val RULED_LINE_SPACING = 60f

    // Standard Grid Paper Metrics
    const val GRID_SPACING = 60f

    // Standard Dot Paper Metrics
    const val DOT_SPACING = 60f
}

enum class TextBoxAlign { LEFT, CENTER, RIGHT }

data class TextBoxElement(
    val id: String = UUID.randomUUID().toString(),
    var x: Float,
    var y: Float,
    var width: Float = 260f,  // width in world px
    var height: Float = 110f, // height in world px
    var text: String = "",
    var isSelected: Boolean = true,
    var fontSize: Float = 28f,
    var colorArgb: Int? = null,
    var isBold: Boolean = false,
    var isItalic: Boolean = false,
    var textAlign: TextBoxAlign = TextBoxAlign.LEFT,
    var hasBackground: Boolean = false,
    var stickyColorArgb: Int? = null,
    var rotationDegrees: Float = 0f,
    var zIndex: Float = 3f
)

data class ImageElement(
    val id: String = UUID.randomUUID().toString(),
    var x: Float,
    var y: Float,
    val bitmap: ImageBitmap,
    var width: Float = 260f,
    var height: Float = 200f,
    var isSelected: Boolean = true,
    var isLocked: Boolean = false,
    var rotationDegrees: Float = 0f,
    var zIndex: Float = 2f
)

enum class InteractiveModuleType(val displayName: String) {
    GRAPH_SLIDER("Grafik Fungsi Interaktif"),
    EMBEDDED_LINK("Embedded Link / Video")
}

data class InteractiveModuleElement(
    val id: String = UUID.randomUUID().toString(),
    var x: Float,
    var y: Float,
    var width: Float = 640f,
    var height: Float = 560f,
    val moduleType: InteractiveModuleType = InteractiveModuleType.GRAPH_SLIDER,
    var equation: String = "y = mx + c",
    var title: String = "",
    var subtitle: String = "",
    var parameters: Map<String, Float> = mapOf("m" to 1f, "c" to 0f),
    var isSelected: Boolean = false,
    var isLocked: Boolean = false
)

/**
 * Isolated content per page in a paged note or PDF document.
 */
data class NotePageData(
    val id: String = UUID.randomUUID().toString(),
    var pageIndex: Int,
    val strokes: MutableList<Stroke> = mutableListOf(),
    val textBoxes: MutableList<TextBoxElement> = mutableListOf(),
    val imageElements: MutableList<ImageElement> = mutableListOf(),
    val interactiveModules: MutableList<InteractiveModuleElement> = mutableListOf(),
    val connectorBindings: MutableList<ConnectorBinding> = mutableListOf(),
    val strokeAudioTimestamps: MutableMap<Int, Long> = mutableMapOf(),
    var isBookmarked: Boolean = false,
    var label: String = ""
)

data class NoteUiModel(
    val id: String = UUID.randomUUID().toString(),
    var title: String,
    var subject: String,
    val date: String,
    var snippet: String,
    var subjectId: String? = null,
    var topicId: String? = null,
    var topicName: String? = null,
    var folderId: String? = null,
    var isScratchpad: Boolean = false,
    val canvasType: NoteCanvasType = if (isScratchpad) NoteCanvasType.INFINITE_SCRATCHPAD else NoteCanvasType.PAGED_NOTE,
    var paperStyle: PaperStyle = PaperStyle.RULED,
    var paperColor: PaperColor = PaperColor.SOFT_WHITE,
    var paperSize: PaperSize = PaperSize.A4,
    var paperOrientation: PaperOrientation = PaperOrientation.PORTRAIT,
    var paperLineSpacing: Float = CanvasConstants.RULED_LINE_SPACING,
    var isDarkPaper: Boolean = false,
    var sortOrder: Int = 0,
    var coverStyle: String = "NONE",
    var coverColorArgb: Long? = null,
    var pdfUri: String? = null,
    var pdfTotalPages: Int = 1,
    var lastOpenedPageIndex: Int = 0,
    val pages: MutableList<NotePageData> = mutableListOf(NotePageData(pageIndex = 0)),
    var documentContent: String = "",
    var isContentLoaded: Boolean = true
) {
    val resolvedPageWidth: Float
        get() = if (paperOrientation == PaperOrientation.LANDSCAPE) paperSize.portraitHeight else paperSize.portraitWidth
    val resolvedPageHeight: Float
        get() = if (paperOrientation == PaperOrientation.LANDSCAPE) paperSize.portraitWidth else paperSize.portraitHeight

    val displaySnippet: String
        get() {
            val raw = if (canvasType == NoteCanvasType.DOC_DOCUMENT) {
                documentContent.ifBlank { snippet }
            } else {
                snippet
            }
            val clean = if (raw.contains('<') || raw.contains("<!--LSPAGE")) {
                DocxDocumentCodec.exportToPlainText(raw)
            } else {
                raw
            }.replace("\n", " ").trim()
            return if (clean.isNotBlank()) {
                clean.take(120) + (if (clean.length > 120) "..." else "")
            } else if (canvasType == NoteCanvasType.DOC_DOCUMENT) {
                "Dokumen Teks Kosong..."
            } else {
                "Catatan kosong..."
            }
        }
}
