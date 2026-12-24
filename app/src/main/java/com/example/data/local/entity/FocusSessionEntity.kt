package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ownerUid: String,
    val label: String,
    val mode: String, // "Pomodoro 25m", "Fokus Mendalam 45m", "Napas Tenang 5m"
    val durationMinutes: Int,
    val completedAt: Long = System.currentTimeMillis()
)
