package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class EducationModule(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "Kecemasan",
    val summary: String = "",
    val content: String = "",
    val mediaType: String = "article",
    val mediaUrl: String? = null,
    val mediaName: String? = null,
    val durationMinutes: Long = 5L,
    val authorName: String = "Konselor Rilassati",
    val authorId: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
