package com.lernspace.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "learning_folders")
data class LearningFolderEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val parentFolderId: String? = null,
    val subjectId: String? = null,
    val colorArgb: Long? = null,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
