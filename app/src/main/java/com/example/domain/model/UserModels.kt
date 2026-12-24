package com.example.domain.model

import androidx.annotation.Keep
import com.example.domain.util.Constants
import com.example.domain.util.UserRole
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val faculty: String? = null,
    val campusNim: String? = null,
    val role: String = UserRole.KONSELI.rawValue,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedRole: UserRole
        get() = if (role.equals(UserRole.KONSELOR.rawValue, ignoreCase = true) || Constants.isCounselorEmail(email)) {
            UserRole.KONSELOR
        } else {
            UserRole.KONSELI
        }

    val isCounselorAccount: Boolean
        get() = resolvedRole == UserRole.KONSELOR

    companion object {
        const val COUNSELOR_PRIMARY_EMAIL = Constants.COUNSELOR_EMAIL
    }
}

@Keep
@IgnoreExtraProperties
data class CounselorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = Constants.COUNSELOR_NAME,
    val title: String = Constants.COUNSELOR_FULL_TITLE,
    val specialization: String = Constants.COUNSELOR_SPECIALIZATION,
    val whatsappNumber: String = Constants.COUNSELOR_WA_NUMBER,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
