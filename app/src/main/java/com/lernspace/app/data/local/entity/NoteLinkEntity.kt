package com.lernspace.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

enum class NoteLinkRelationType(val label: String) {
    RELATED("Berkaitan"),
    PREREQUISITE("Prasyarat"),
    BUILDS_ON("Lanjutan"),
    EXAMPLE_OF("Contoh");

    companion object {
        fun fromString(raw: String?): NoteLinkRelationType =
            entries.firstOrNull { it.name == raw } ?: RELATED
    }
}

@Entity(
    tableName = "note_links",
    indices = [
        Index("sourceNoteId"),
        Index("targetNoteId"),
        Index(value = ["sourceNoteId", "targetNoteId"], unique = true)
    ],
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceNoteId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["targetNoteId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class NoteLinkEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val sourceNoteId: String,
    val targetNoteId: String,
    val relationType: String = NoteLinkRelationType.RELATED.name,
    val createdAt: Long = System.currentTimeMillis()
)
