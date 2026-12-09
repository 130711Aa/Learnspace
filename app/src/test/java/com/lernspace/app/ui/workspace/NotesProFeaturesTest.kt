package com.lernspace.app.ui.workspace

import androidx.compose.ui.geometry.Offset
import com.lernspace.app.ui.workspace.model.LassoMode
import com.lernspace.app.ui.workspace.model.NotePageData
import com.lernspace.app.ui.workspace.model.TextBoxElement
import com.lernspace.app.ui.workspace.shape.ShapeRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotesProFeaturesTest {

    @Test
    fun rotatePointRotates90And180DegreesAccurately() {
        val pivot = Offset(100f, 100f)
        val point = Offset(150f, 100f)

        val rotated90 = ShapeRecognizer.rotatePoint(point, (Math.PI / 2.0).toFloat(), pivot)
        assertEquals(100f, rotated90.x, 0.01f)
        assertEquals(150f, rotated90.y, 0.01f)

        val rotated180 = ShapeRecognizer.rotatePoint(point, Math.PI.toFloat(), pivot)
        assertEquals(50f, rotated180.x, 0.01f)
        assertEquals(100f, rotated180.y, 0.01f)
    }

    @Test
    fun lassoModeSupportsFreehandAndRectangular() {
        assertEquals(2, LassoMode.entries.size)
        assertEquals(LassoMode.FREEHAND, LassoMode.valueOf("FREEHAND"))
        assertEquals(LassoMode.RECTANGULAR, LassoMode.valueOf("RECTANGULAR"))
    }

    @Test
    fun stickyNoteAndAudioTimestampModelsStoreExpectedData() {
        val regularBox = TextBoxElement(x = 10f, y = 20f)
        assertNull(regularBox.stickyColorArgb)

        val stickyBox = TextBoxElement(x = 10f, y = 20f, stickyColorArgb = 0xFFFEF08A.toInt())
        assertEquals(0xFFFEF08A.toInt(), stickyBox.stickyColorArgb)

        val page = NotePageData(pageIndex = 0)
        page.strokeAudioTimestamps[0] = 12500L
        assertEquals(12500L, page.strokeAudioTimestamps[0])
    }
}
