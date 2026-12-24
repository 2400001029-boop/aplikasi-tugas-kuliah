package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class MoodEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val moodLevel: Long = 3L,
    val moodLabel: String = "Cukup Tenang",
    val emotions: List<String> = emptyList(),
    val journalNote: String = "",
    val energyLevel: Long = 3L,
    val sleepHours: Long = 7L,
    val sharedToCounselor: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedWellness(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val shareType: String = "mood",
    val title: String = "",
    val summary: String = "",
    val moodLevel: Long? = null,
    val emotions: List<String>? = null,
    val counselorAcknowledged: Boolean = false,
    val counselorFeedback: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProgressItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Keseharian",
    val progressPercent: Long = 0L,
    val completed: Boolean = false,
    val assignedByCounselor: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
