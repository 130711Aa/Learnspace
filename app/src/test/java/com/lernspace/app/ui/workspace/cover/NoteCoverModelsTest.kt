package com.lernspace.app.ui.workspace.cover

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteCoverModelsTest {

    @Test
    fun `fromString resolves known styles case-insensitively and falls back to NONE`() {
        assertEquals(CoverStyle.BAUHAUS_GEO, CoverStyle.fromString("bauhaus_geo"))
        assertEquals(CoverStyle.NONE, CoverStyle.fromString("NONE"))
        assertEquals(CoverStyle.CUSTOM_IMAGE, CoverStyle.fromString("CUSTOM_IMAGE"))
        assertEquals(CoverStyle.NONE, CoverStyle.fromString(null))
        assertEquals(CoverStyle.NONE, CoverStyle.fromString("UNKNOWN_STYLE"))
    }

    @Test
    fun `selectablePresets contains expected presets and excludes CUSTOM_IMAGE`() {
        val presets = CoverStyle.selectablePresets
        assertTrue(presets.contains(CoverStyle.MINIMAL_SPINE))
        assertTrue(presets.contains(CoverStyle.NONE))
        assertTrue(!presets.contains(CoverStyle.CUSTOM_IMAGE))
    }

    @Test
    fun `resolveColor uses custom argb when provided and fallback when null`() {
        val fallback = Color(0xFF2563EB)
        assertEquals(fallback, CoverPalette.resolveColor(null, fallback))
        assertEquals(Color(0xFF18181B), CoverPalette.resolveColor(0xFF18181B, fallback))
    }
}
