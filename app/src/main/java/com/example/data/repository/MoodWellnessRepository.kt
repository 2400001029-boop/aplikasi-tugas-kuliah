package com.example.data.repository

import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.MoodEntry
import com.example.domain.model.ProgressItem
import com.example.domain.model.SharedWellness
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MoodWellnessRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    fun observePrivateMoods(uid: String): Flow<List<MoodEntry>> {
        val path = "users/$uid/moods"
        return db.collection("users").document(uid).collection("moods")
            .snapshots()
            .map { snap ->
                snap.toObjects(MoodEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun logPrivateMood(
        moodLevel: Int,
        moodLabel: String,
        emotions: List<String>,
        journalNote: String,
        energyLevel: Int,
        sleepHours: Int
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("users").document(uid).collection("moods").document()
        return try {
            val cleanEmotions = emotions.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
            val payload = mapOf(
                "userId" to uid,
                "moodLevel" to moodLevel.coerceIn(1, 5).toLong(),
                "moodLabel" to moodLabel.trim().ifBlank { "Tenang" }.take(40),
                "emotions" to cleanEmotions,
                "journalNote" to journalNote.trim().take(2000),
                "energyLevel" to energyLevel.coerceIn(1, 5).toLong(),
                "sleepHours" to sleepHours.coerceIn(0, 24).toLong(),
                "sharedToCounselor" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun shareMoodWithCounselor(mood: MoodEntry, studentName: String): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val shareRef = db.collection("shared_wellness").document()
        val moodRef = db.collection("users").document(uid).collection("moods").document(mood.id)
        return try {
            val summaryText = buildString {
                append("Suasana hati: ${mood.moodLabel} (${mood.moodLevel}/5)")
                append(" • Energi: ${mood.energyLevel}/5 • Tidur: ${mood.sleepHours} jam")
                if (mood.journalNote.isNotBlank()) {
                    append("\nCatatan: ${mood.journalNote}")
                }
            }.take(3000)

            val sharePayload = mapOf(
                "studentId" to uid,
                "studentName" to studentName.trim().ifBlank { "Mahasiswa" }.take(100),
                "shareType" to "mood",
                "title" to "Mood Check-in: ${mood.moodLabel}".take(150),
                "summary" to summaryText,
                "moodLevel" to mood.moodLevel.coerceIn(0L, 5L),
                "emotions" to mood.emotions.take(6),
                "counselorAcknowledged" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            shareRef.set(sharePayload).await()
            if (mood.id.isNotBlank()) {
                moodRef.update(
                    mapOf(
                        "sharedToCounselor" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(shareRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, shareRef.path)
            Result.failure(e)
        }
    }

    fun observeSharedWellnessForStudent(uid: String): Flow<List<SharedWellness>> {
        val path = "shared_wellness"
        return db.collection(path)
            .whereEqualTo("studentId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(SharedWellness::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeAllSharedWellness(): Flow<List<SharedWellness>> {
        val uid = auth.currentUser?.uid
        val path = "shared_wellness"
        return db.collection(path)
            .snapshots()
            .map { snap ->
                snap.toObjects(SharedWellness::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun acknowledgeSharedWellness(shareId: String, feedback: String): Result<Unit> {
        val docRef = db.collection("shared_wellness").document(shareId)
        return try {
            requireUserId()
            val payload = mapOf(
                "counselorAcknowledged" to true,
                "counselorFeedback" to feedback.trim().ifBlank { "Catatan diterima oleh konselor." }.take(1000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeProgress(uid: String): Flow<List<ProgressItem>> {
        val path = "users/$uid/progress"
        return db.collection("users").document(uid).collection("progress")
            .snapshots()
            .map { snap ->
                snap.toObjects(ProgressItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun addProgressItem(
        targetUserId: String,
        title: String,
        description: String,
        category: String,
        assignedByCounselor: Boolean
    ): Result<Unit> {
        val docRef = db.collection("users").document(targetUserId).collection("progress").document()
        return try {
            requireUserId()
            require(title.trim().isNotEmpty()) { "Judul target tidak boleh kosong." }
            val payload = mapOf(
                "userId" to targetUserId,
                "title" to title.trim().take(150),
                "description" to description.trim().take(500),
                "category" to category.trim().ifBlank { "Keseharian" }.take(50),
                "progressPercent" to 0L,
                "completed" to false,
                "assignedByCounselor" to assignedByCounselor,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateProgressPercent(
        targetUserId: String,
        progressId: String,
        percent: Int
    ): Result<Unit> {
        val docRef = db.collection("users").document(targetUserId).collection("progress").document(progressId)
        return try {
            requireUserId()
            val bounded = percent.coerceIn(0, 100)
            docRef.update(
                mapOf(
                    "progressPercent" to bounded.toLong(),
                    "completed" to (bounded >= 100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }
}
