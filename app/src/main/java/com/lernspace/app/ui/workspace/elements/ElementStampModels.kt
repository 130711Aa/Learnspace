package com.lernspace.app.ui.workspace.elements

import androidx.ink.strokes.Stroke
import com.lernspace.app.ui.workspace.model.ImageElement
import com.lernspace.app.ui.workspace.model.TextBoxElement

enum class ElementCategory(val label: String) {
    ALL("Semua"),
    CUSTOM("Simpanan"),
    MATH("Matematika"),
    DIAGRAM("Diagram")
}

data class SavedElementStamp(
    val id: String,
    val name: String,
    val category: String,
    val createdAt: Long,
    val width: Float,
    val height: Float,
    val strokes: List<Stroke>,
    val textBoxes: List<TextBoxElement>,
    val images: List<ImageElement>,
    val thumbnailPath: String? = null,
    val isBuiltIn: Boolean = false
) {
    val itemCount: Int
        get() = strokes.size + textBoxes.size + images.size
}
