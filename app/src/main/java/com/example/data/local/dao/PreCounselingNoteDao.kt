package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.PreCounselingNoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PreCounselingNoteDao {
    @Query("SELECT * FROM pre_counseling_notes WHERE ownerUid = :uid ORDER BY updatedAt DESC")
    fun observeNotes(uid: String): Flow<List<PreCounselingNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: PreCounselingNoteEntity): Long

    @Update
    suspend fun updateNote(note: PreCounselingNoteEntity)

    @Query("UPDATE pre_counseling_notes SET sharedWithCounselor = 1, sharedDocId = :sharedDocId, updatedAt = :updatedAt WHERE id = :noteId AND ownerUid = :uid")
    suspend fun markShared(noteId: Long, uid: String, sharedDocId: String, updatedAt: Long)

    @Query("DELETE FROM pre_counseling_notes WHERE id = :noteId AND ownerUid = :uid")
    suspend fun deleteNote(noteId: Long, uid: String)
}
