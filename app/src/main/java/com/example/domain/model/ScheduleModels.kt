package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ScheduleStatus(val label: String) {
    PENDING("Menunggu Konfirmasi"),
    CONFIRMED("Terkonfirmasi"),
    COMPLETED("Selesai"),
    CANCELLED("Dibatalkan");

    companion object {
        fun fromRaw(raw: String): ScheduleStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class CounselingSchedule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val counselorName: String = com.example.domain.util.Constants.COUNSELOR_NAME,
    val topic: String = "",
    val sessionMode: String = "Chat",
    val scheduledDate: String = "",
    val timeSlot: String = "",
    val status: String = ScheduleStatus.PENDING.name,
    val counselorNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ScheduleStatus
        get() = ScheduleStatus.fromRaw(status)
}
