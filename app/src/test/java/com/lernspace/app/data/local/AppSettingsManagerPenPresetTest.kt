package com.lernspace.app.data.local

import androidx.compose.ui.graphics.Color
import com.lernspace.app.ui.workspace.model.PenBrushType
import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsManagerPenPresetTest {

    @Test
    fun fountainPenAndBallpoint_haveIndependentThicknessAndColor() {
        // Setup Fountain Pen preset
        AppSettingsManager.updatePenBrushType(PenBrushType.PRESSURE_PEN)
        AppSettingsManager.updatePenThickness(3.5f)
        AppSettingsManager.updatePenColor(Color(0xFF0F172A))

        assertEquals(3.5f, AppSettingsManager.penThickness, 0.001f)
        assertEquals(Color(0xFF0F172A), AppSettingsManager.penColor)

        // Switch to Ballpoint / Marker and customize it
        AppSettingsManager.updatePenBrushType(PenBrushType.MARKER)
        AppSettingsManager.updatePenThickness(9.5f)
        AppSettingsManager.updatePenColor(Color(0xFFDC2626))

        assertEquals(9.5f, AppSettingsManager.penThickness, 0.001f)
        assertEquals(Color(0xFFDC2626), AppSettingsManager.penColor)

        // Switching back to Fountain Pen must preserve its original 3.5f & dark color
        AppSettingsManager.updatePenBrushType(PenBrushType.PRESSURE_PEN)
        assertEquals(3.5f, AppSettingsManager.penThickness, 0.001f)
        assertEquals(Color(0xFF0F172A), AppSettingsManager.penColor)

        // Modifying Fountain Pen must not affect Ballpoint / Marker
        AppSettingsManager.updatePenThickness(6.0f)
        AppSettingsManager.updatePenColor(Color(0xFF2563EB))

        AppSettingsManager.updatePenBrushType(PenBrushType.MARKER)
        assertEquals(9.5f, AppSettingsManager.penThickness, 0.001f)
        assertEquals(Color(0xFFDC2626), AppSettingsManager.penColor)
    }
}
