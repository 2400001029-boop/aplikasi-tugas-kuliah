package com.example.data.repository

import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.ChatMessage
import com.example.domain.model.ChatRoom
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

class ChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    fun observeOwnChatRoom(studentId: String): Flow<ChatRoom?> {
        val path = "chats/$studentId"
        return db.collection("chats").document(studentId)
            .snapshots()
            .map { snap ->
                snap.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                }
                throw error
            }
    }

    fun observeAllChatRooms(): Flow<List<ChatRoom>> {
        val uid = auth.currentUser?.uid
        val path = "chats"
        return db.collection("chats")
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeMessages(studentId: String): Flow<List<ChatMessage>> {
        val uid = auth.currentUser?.uid
        val path = "chats/$studentId/messages"
        return db.collection("chats").document(studentId)
            .collection("messages")
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 2, 0) }
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun sendMessage(
        studentId: String,
        studentName: String,
        senderName: String,
        senderRole: String,
        text: String,
        mediaType: String = "text",
        mediaUrl: String? = null,
        mediaName: String? = null,
        durationSec: Long? = null
    ): Result<Unit> {
        val roomRef = db.collection("chats").document(studentId)
        val msgRef = roomRef.collection("messages").document()
        return try {
            val uid = requireUserId()
            require(studentId.isNotBlank()) { "ID Konseli tidak valid." }
            require(
                senderRole == "konseli" || senderRole == "konselor" || senderRole == "assistant"
            ) { "Peran pengirim tidak valid." }
            val trimmedText = text.trim().take(6000)
            require(trimmedText.isNotEmpty() || !mediaUrl.isNullOrBlank()) {
                "Pesan atau lampiran tidak boleh kosong."
            }

            val messagePayload = mapOf(
                "studentId" to studentId,
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "Pengguna" }.take(100),
                "senderRole" to senderRole,
                "text" to trimmedText,
                "mediaType" to mediaType,
                "mediaUrl" to mediaUrl?.take(1000),
                "mediaName" to mediaName?.take(200),
                "durationSec" to durationSec?.coerceIn(0L, 3600L),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val previewMessage = when {
                trimmedText.isNotEmpty() -> trimmedText.take(120)
                mediaType == "voice" -> "[Pesan Suara]"
                mediaType == "image" -> "[Gambar]"
                mediaType == "video" -> "[Video]"
                mediaType == "pdf" -> "[Dokumen PDF]"
                else -> "[Lampiran]"
            }

            val roomSnap = roomRef.get().await()
            if (!roomSnap.exists()) {
                val roomCreatePayload = mapOf(
                    "studentId" to studentId,
                    "studentName" to studentName.trim().ifBlank { "Mahasiswa" }.take(100),
                    "lastMessage" to previewMessage,
                    "lastSenderRole" to senderRole,
                    "unreadByCounselor" to if (senderRole == "konseli") 1L else 0L,
                    "unreadByStudent" to if (senderRole == "konselor") 1L else 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                roomRef.set(roomCreatePayload).await()
            } else {
                val currentUnreadCounselor = (roomSnap.getLong("unreadByCounselor") ?: 0L)
                val currentUnreadStudent = (roomSnap.getLong("unreadByStudent") ?: 0L)
                val roomUpdatePayload = mapOf(
                    "studentName" to studentName.trim().ifBlank { "Mahasiswa" }.take(100),
                    "lastMessage" to previewMessage,
                    "lastSenderRole" to senderRole,
                    "unreadByCounselor" to when (senderRole) {
                        "konseli" -> currentUnreadCounselor + 1L
                        "konselor" -> 0L
                        else -> currentUnreadCounselor
                    },
                    "unreadByStudent" to when (senderRole) {
                        "konselor" -> currentUnreadStudent + 1L
                        else -> 0L
                    },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                roomRef.update(roomUpdatePayload).await()
            }

            msgRef.set(messagePayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun markRoomRead(studentId: String, readerRole: String): Result<Unit> {
        val roomRef = db.collection("chats").document(studentId)
        return try {
            requireUserId()
            val snap = roomRef.get().await()
            if (snap.exists()) {
                val field = if (readerRole == "konselor") "unreadByCounselor" else "unreadByStudent"
                roomRef.update(
                    mapOf(
                        field to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }
}
