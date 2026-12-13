package com.lernspace.app.data.local.dao

import androidx.room.*
import com.lernspace.app.data.local.entity.NoteLinkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteLinkDao {
    @Query("SELECT * FROM note_links ORDER BY createdAt DESC")
    fun getAllLinks(): Flow<List<NoteLinkEntity>>

    @Query("SELECT * FROM note_links ORDER BY createdAt DESC")
    suspend fun getAllLinksOnce(): List<NoteLinkEntity>

    @Query("SELECT * FROM note_links WHERE sourceNoteId = :noteId OR targetNoteId = :noteId ORDER BY createdAt DESC")
    suspend fun getLinksForNote(noteId: String): List<NoteLinkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLink(link: NoteLinkEntity)

    @Query("DELETE FROM note_links WHERE id = :linkId")
    suspend fun deleteLinkById(linkId: String)

    @Query("DELETE FROM note_links WHERE sourceNoteId = :sourceId AND targetNoteId = :targetId")
    suspend fun deleteLinkBetween(sourceId: String, targetId: String)
}
