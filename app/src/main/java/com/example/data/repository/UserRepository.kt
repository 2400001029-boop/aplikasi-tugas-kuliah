package com.example.data.repository

import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.CounselorProfile
import com.example.domain.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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

class UserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    fun observeUserProfile(uid: String): Flow<UserProfile?> {
        val path = "users/$uid"
        return db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.GET, path)
                }
                throw error
            }
    }

    fun observeAllStudents(): Flow<List<UserProfile>> {
        val uid = auth.currentUser?.uid
        val path = "users"
        return db.collection("users")
            .whereEqualTo("role", "konseli")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.displayName.lowercase() }
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observePrimaryCounselor(): Flow<CounselorProfile> {
        val uid = auth.currentUser?.uid
        val path = "counselors"
        return db.collection("counselors")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(CounselorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .firstOrNull() ?: CounselorProfile()
            }
            .catch { error ->
                if (error !is CancellationException && auth.currentUser?.uid == uid) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun ensureUserProfile(firebaseUser: FirebaseUser): Result<UserProfile> {
        val uid = firebaseUser.uid
        val docRef = db.collection("users").document(uid)
        return try {
            val snapshot = docRef.get().await()
            val isPrimaryCounselorEmail = firebaseUser.email
                ?.equals(UserProfile.COUNSELOR_PRIMARY_EMAIL, ignoreCase = true) == true
            val resolvedRole = if (isPrimaryCounselorEmail) "konselor" else "konseli"
            val displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.email?.substringBefore("@")
                ?: "Mahasiswa"

            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(100),
                    "email" to (firebaseUser.email ?: "").take(150),
                    "photoUrl" to firebaseUser.photoUrl?.toString()?.take(500),
                    "role" to resolvedRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                if (isPrimaryCounselorEmail) {
                    ensureDefaultCounselorProfile(uid, displayName)
                }
            } else if (isPrimaryCounselorEmail) {
                val existingRole = snapshot.getString("role")
                if (existingRole != "konselor") {
                    docRef.update(
                        mapOf(
                            "role" to "konselor",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                ensureDefaultCounselorProfile(uid, displayName)
            }

            val updatedSnap = docRef.get().await()
            val profile = updatedSnap.toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserProfile(
                id = uid,
                userId = uid,
                displayName = displayName,
                email = firebaseUser.email ?: "",
                role = resolvedRole
            )
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun ensureDefaultCounselorProfile(uid: String, displayName: String) {
        val counselorRef = db.collection("counselors").document(uid)
        val snap = counselorRef.get().await()
        if (!snap.exists()) {
            val payload = mapOf(
                "userId" to uid,
                "displayName" to com.example.domain.util.Constants.COUNSELOR_NAME,
                "title" to com.example.domain.util.Constants.COUNSELOR_FULL_TITLE,
                "specialization" to com.example.domain.util.Constants.COUNSELOR_SPECIALIZATION,
                "whatsappNumber" to com.example.domain.util.Constants.COUNSELOR_WA_NUMBER,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            counselorRef.set(payload).await()
        }
    }

    suspend fun updateProfileDetails(
        displayName: String,
        faculty: String?,
        campusNim: String?
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Nama lengkap tidak boleh kosong." }
            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!faculty.isNullOrBlank()) updates["faculty"] = faculty.trim().take(100)
            if (!campusNim.isNullOrBlank()) updates["campusNim"] = campusNim.trim().take(40)
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
