package com.example.data.repository

import com.example.data.local.dao.PreCounselingNoteDao
import com.example.data.local.entity.PreCounselingNoteEntity
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class PreCounselingNoteRepository(
    private val noteDao: PreCounselingNoteDao,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    fun observePrivateNotes(uid: String): Flow<List<PreCounselingNoteEntity>> =
        noteDao.observeNotes(uid)

    suspend fun saveNote(
        uid: String,
        title: String,
        feelings: String,
        triggerContext: String,
        questionsForCounselor: String
    ) {
        val now = System.currentTimeMillis()
        noteDao.insertNote(
            PreCounselingNoteEntity(
                ownerUid = uid,
                title = title.trim().ifBlank { "Refleksi Pra-Konseling" },
                feelings = feelings.trim(),
                triggerContext = triggerContext.trim(),
                questionsForCounselor = questionsForCounselor.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteNote(noteId: Long, uid: String) {
        noteDao.deleteNote(noteId, uid)
    }

    suspend fun sharePrivateNoteWithCounselor(
        note: PreCounselingNoteEntity,
        studentName: String
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu."))
        val shareRef = db.collection("shared_wellness").document()
        return try {
            val formattedSummary = buildString {
                if (note.feelings.isNotBlank()) {
                    append("Perasaan saat ini: ${note.feelings}\n")
                }
                if (note.triggerContext.isNotBlank()) {
                    append("Konteks / Pemicu: ${note.triggerContext}\n")
                }
                if (note.questionsForCounselor.isNotBlank()) {
                    append("Pertanyaan untuk Konselor: ${note.questionsForCounselor}")
                }
            }.trim().ifBlank { note.title }.take(3000)

            val payload = mapOf(
                "studentId" to uid,
                "studentName" to studentName.trim().ifBlank { "Mahasiswa" }.take(100),
                "shareType" to "pre_counseling_note",
                "title" to note.title.trim().take(150),
                "summary" to formattedSummary,
                "counselorAcknowledged" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            shareRef.set(payload).await()
            noteDao.markShared(
                noteId = note.id,
                uid = uid,
                sharedDocId = shareRef.id,
                updatedAt = System.currentTimeMillis()
            )
            Result.success(shareRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, shareRef.path)
            Result.failure(e)
        }
    }
}
