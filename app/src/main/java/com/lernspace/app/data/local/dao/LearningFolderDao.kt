package com.lernspace.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.lernspace.app.data.local.entity.LearningFolderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LearningFolderDao {
    @Query("SELECT * FROM learning_folders ORDER BY sortOrder ASC, name ASC")
    fun getAllFolders(): Flow<List<LearningFolderEntity>>

    @Upsert
    suspend fun insertFolder(folder: LearningFolderEntity)

    @Upsert
    suspend fun insertFolders(folders: List<LearningFolderEntity>)

    @Query("UPDATE learning_folders SET parentFolderId = :newParentId, updatedAt = :updatedAt WHERE parentFolderId = :oldParentId")
    suspend fun reparentChildFolders(oldParentId: String, newParentId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE subjects SET folderId = :newFolderId, updatedAt = :updatedAt WHERE folderId = :oldFolderId")
    suspend fun reparentSubjectsInFolder(oldFolderId: String, newFolderId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE notes SET folderId = :newFolderId, updatedAt = :updatedAt WHERE folderId = :oldFolderId")
    suspend fun reparentNotesInFolder(oldFolderId: String, newFolderId: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM learning_folders WHERE id = :id")
    suspend fun deleteFolderById(id: String)
}
