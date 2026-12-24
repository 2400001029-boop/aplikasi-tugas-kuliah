package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ChatRoom(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val lastMessage: String = "",
    val lastSenderRole: String = "konseli",
    val unreadByCounselor: Long = 0L,
    val unreadByStudent: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "konseli",
    val text: String = "",
    val mediaType: String = "text",
    val mediaUrl: String? = null,
    val mediaName: String? = null,
    val durationSec: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)
