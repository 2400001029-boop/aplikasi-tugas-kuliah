package com.example.data.repository

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.remote.authStateFlow
import com.example.domain.model.UserProfile
import com.example.domain.util.Constants
import com.example.domain.util.UserRole
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class AuthRepository(
    private val userRepository: UserRepository,
    private val auth: FirebaseAuth = Firebase.auth
) {
    fun observeAuthUser(): Flow<FirebaseUser?> = auth.authStateFlow()

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun resolveRole(profile: UserProfile): UserRole {
        return if (profile.role.equals(UserRole.KONSELOR.rawValue, ignoreCase = true) ||
            Constants.isCounselorEmail(profile.email)
        ) {
            UserRole.KONSELOR
        } else {
            UserRole.KONSELI
        }
    }

    suspend fun ensureProfileForUser(firebaseUser: FirebaseUser): Result<UserProfile> {
        return userRepository.ensureUserProfile(firebaseUser)
    }

    suspend fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager
    ): Result<UserProfile?> {
        val existingUser = auth.currentUser
        if (existingUser != null) {
            return userRepository.ensureUserProfile(existingUser).map { it }
        }
        val activity = context.findActivity() ?: return Result.success(null)
        val clientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return Result.success(null)
        }
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val user = authResult.user ?: return Result.success(null)
                userRepository.ensureUserProfile(user).map { it }
            } else {
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(null)
        }
    }

    suspend fun signInWithGoogle(
        context: Context,
        credentialManager: CredentialManager,
        expectedRole: UserRole
    ): Result<UserProfile> {
        val activity = context.findActivity()
            ?: return Result.failure(
                IllegalStateException("Konteks Activity tidak tersedia untuk membuka halaman masuk Google.")
            )
        val clientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return Result.failure(
                IllegalStateException("Konfigurasi Google Sign-In belum lengkap (default_web_client_id tidak ditemukan).")
            )
        }

        return try {
            val credential = requestGoogleCredential(
                activity = activity,
                credentialManager = credentialManager,
                clientId = clientId
            )

            if (credential !is CustomCredential || credential.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                return Result.failure(IllegalArgumentException("Tipe kredensial Google tidak sesuai."))
            }

            val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
            val authResult = auth.signInWithCredential(
                GoogleAuthProvider.getCredential(token, null)
            ).await()
            val firebaseUser = authResult.user
                ?: return Result.failure(IllegalStateException("Akun Firebase tidak ditemukan setelah login."))

            val isCounselor = Constants.isCounselorEmail(firebaseUser.email)
            if (expectedRole == UserRole.KONSELOR && !isCounselor) {
                signOut(credentialManager)
                return Result.failure(
                    IllegalAccessException(
                        "Akun (${firebaseUser.email ?: "-"}) tidak terdaftar sebagai Konselor ${Constants.COUNSELOR_NAME}. Gunakan tombol Masuk dengan Google untuk Mahasiswa."
                    )
                )
            }

            val profile = userRepository.ensureUserProfile(firebaseUser).getOrElse {
                val fallbackRole = if (isCounselor) UserRole.KONSELOR else UserRole.KONSELI
                UserProfile(
                    id = firebaseUser.uid,
                    userId = firebaseUser.uid,
                    displayName = firebaseUser.displayName?.takeIf { n -> n.isNotBlank() }
                        ?: firebaseUser.email?.substringBefore("@")
                        ?: "Mahasiswa",
                    email = firebaseUser.email ?: "",
                    photoUrl = firebaseUser.photoUrl?.toString(),
                    role = fallbackRole.rawValue
                )
            }

            Result.success(profile)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed (${e::class.java.simpleName}): ${e.message}", e)
            Result.failure(IllegalStateException(mapSignInError(e), e))
        }
    }

    private suspend fun requestGoogleCredential(
        activity: Activity,
        credentialManager: CredentialManager,
        clientId: String
    ): Credential {
        val primaryOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(primaryOption)
            .build()

        return try {
            credentialManager.getCredential(activity, primaryRequest).credential
        } catch (e: GetCredentialCancellationException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (primaryError: GetCredentialException) {
            Log.w(
                TAG,
                "Primary GetSignInWithGoogleOption failed (${primaryError::class.java.simpleName}: ${primaryError.message}), trying GetGoogleIdOption fallback",
                primaryError
            )
            val fallbackOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(fallbackOption)
                .build()
            try {
                credentialManager.getCredential(activity, fallbackRequest).credential
            } catch (fallbackError: GetCredentialCancellationException) {
                throw fallbackError
            } catch (fallbackError: CancellationException) {
                throw fallbackError
            } catch (fallbackError: Exception) {
                Log.e(
                    TAG,
                    "Fallback GetGoogleIdOption also failed (${fallbackError::class.java.simpleName}: ${fallbackError.message})",
                    fallbackError
                )
                throw primaryError
            }
        }
    }

    private fun mapSignInError(error: Throwable): String {
        val raw = error.message.orEmpty()
        return when (error) {
            is NoCredentialException ->
                "Tidak ada akun Google yang terhubung di perangkat/emulator ini. Pastikan Anda sudah login akun Google di Pengaturan perangkat dan coba lagi."
            is GetCredentialProviderConfigurationException,
            is GetCredentialUnsupportedException ->
                "Layanan Google Play / Credential Manager tidak tersedia atau perlu diperbarui di perangkat ini."
            is GetCredentialInterruptedException ->
                "Proses masuk Google terputus. Silakan tekan tombol Masuk dengan Google sekali lagi."
            is GoogleIdTokenParsingException ->
                "Token akun Google tidak valid. Silakan coba pilih akun Google lagi."
            is FirebaseNetworkException ->
                "Koneksi internet bermasalah. Periksa jaringan Anda lalu coba masuk kembali."
            is FirebaseAuthException ->
                "Autentikasi Firebase gagal (${error.errorCode}): ${error.localizedMessage ?: "silakan coba lagi."}"
            else -> when {
                raw.contains("16:") || raw.contains("reauth", ignoreCase = true) ->
                    "Sesi akun Google perlu verifikasi ulang di perangkat. Silakan coba lagi atau periksa akun Google di Pengaturan."
                raw.contains("10:") || raw.contains("DEVELOPER_ERROR", ignoreCase = true) ->
                    "Konfigurasi OAuth / SHA-1 Google Sign-In tidak cocok dengan aplikasi (${raw.take(80)})."
                raw.isNotBlank() -> raw
                else -> "Gagal masuk dengan akun Google. Silakan coba lagi."
            }
        }
    }

    suspend fun signOut(credentialManager: CredentialManager) {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    private companion object {
        const val TAG = "AuthRepository"
    }
}
