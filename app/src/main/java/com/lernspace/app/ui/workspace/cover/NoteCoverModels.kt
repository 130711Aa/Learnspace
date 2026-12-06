package com.lernspace.app.ui.workspace.cover

import androidx.compose.ui.graphics.Color

enum class CoverStyle(val displayName: String) {
    NONE("Tanpa Cover"),
    MINIMAL_SPINE("Minimal Spine"),
    BAUHAUS_GEO("Bauhaus Geo"),
    ACADEMIC_GRID("Academic Grid"),
    GRADIENT_WAVE("Gradient Wave"),
    BOTANICAL_LINE("Botanical Line"),
    CLASSIC_SPINE("Classic Leather"),
    CUSTOM_IMAGE("Custom Galeri");

    companion object {
        fun fromString(raw: String?): CoverStyle {
            if (raw.isNullOrBlank()) return NONE
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
        }

        val selectablePresets: List<CoverStyle>
            get() = listOf(
                MINIMAL_SPINE,
                BAUHAUS_GEO,
                ACADEMIC_GRID,
                GRADIENT_WAVE,
                BOTANICAL_LINE,
                CLASSIC_SPINE,
                NONE
            )
    }
}

object CoverPalette {
    val swatches: List<Long> = listOf(
        0xFF18181B, // Zinc 900 (Monochrome Dark)
        0xFF2563EB, // Cobalt Blue
        0xFF0D9488, // Teal
        0xFF7C3AED, // Violet
        0xFFD97706, // Warm Amber
        0xFFDC2626, // Crimson
        0xFF059669, // Emerald
        0xFFDB2777, // Rose
        0xFF475569, // Slate
        0xFF78350F  // Espresso Leather
    )

    fun resolveColor(colorArgb: Long?, fallback: Color): Color {
        return if (colorArgb != null) Color(colorArgb.toInt()) else fallback
    }
}
