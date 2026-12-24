package com.example.data.repository

import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.CounselingSchedule
import com.example.domain.model.ScheduleStatus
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

class ScheduleRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    fun observeStudentSchedules(uid: String): Flow<List<CounselingSchedule>> {
        val path = "schedules"
        return db.collection(path)
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(CounselingSchedule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeAllSchedules(): Flow<List<CounselingSchedule>> {
        val uid = auth.currentUser?.uid
        val path = "schedules"
        return db.collection(path)
            .snapshots()
            .map { snap ->
                snap.toObjects(CounselingSchedule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun createSchedule(
        studentName: String,
        counselorName: String,
        topic: String,
        sessionMode: String,
        scheduledDate: String,
        timeSlot: String
    ): Result<Unit> {
        val docRef = db.collection("schedules").document()
        return try {
            val uid = requireUserId()
            val cleanTopic = topic.trim().take(200)
            require(cleanTopic.length >= 3) { "Topik konseling minimal 3 karakter." }
            require(sessionMode in listOf("Chat", "Video Call", "Tatap Muka")) { "Mode sesi tidak valid." }
            require(scheduledDate.trim().length >= 4) { "Tanggal sesi harus dipilih." }
            require(timeSlot.trim().length >= 3) { "Slot waktu harus dipilih." }

            val payload = mapOf(
                "userId" to uid,
                "studentName" to studentName.trim().ifBlank { "Mahasiswa" }.take(100),
                "counselorName" to counselorName.trim().ifBlank { "Konselor Rilassati" }.take(100),
                "topic" to cleanTopic,
                "sessionMode" to sessionMode,
                "scheduledDate" to scheduledDate.trim().take(40),
                "timeSlot" to timeSlot.trim().take(30),
                "status" to ScheduleStatus.PENDING.name,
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

    suspend fun cancelScheduleByStudent(scheduleId: String): Result<Unit> {
        val docRef = db.collection("schedules").document(scheduleId)
        return try {
            requireUserId()
            require(scheduleId.isNotBlank()) { "ID jadwal tidak valid." }
            docRef.update(
                mapOf(
                    "status" to ScheduleStatus.CANCELLED.name,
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

    suspend fun updateScheduleByCounselor(
        scheduleId: String,
        newStatus: ScheduleStatus,
        counselorNote: String?
    ): Result<Unit> {
        val docRef = db.collection("schedules").document(scheduleId)
        return try {
            requireUserId()
            require(scheduleId.isNotBlank()) { "ID jadwal tidak valid." }
            val updates = mapOf(
                "status" to newStatus.name,
                "counselorNote" to counselorNote?.trim()?.take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }
}
