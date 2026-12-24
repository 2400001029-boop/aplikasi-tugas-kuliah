package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pre_counseling_notes")
data class PreCounselingNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUid: String,
    val title: String,
    val feelings: String,
    val triggerContext: String,
    val questionsForCounselor: String,
    val sharedWithCounselor: Boolean = false,
    val sharedDocId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
