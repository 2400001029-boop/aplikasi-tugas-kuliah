package com.example.ui.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.AuthRepository
import com.example.domain.model.UserProfile
import com.example.domain.util.Constants
import com.example.domain.util.UserRole
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

sealed interface AuthUiState {
    data object Loading : AuthUiState
    data object Unauthenticated : AuthUiState
    data class Authenticated(
        val firebaseUser: FirebaseUser,
        val profile: UserProfile,
        val role: UserRole
    ) : AuthUiState
    data class Error(val message: String) : AuthUiState
}

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthUiState>(
        if (authRepository.currentUser() == null) AuthUiState.Unauthenticated else AuthUiState.Loading
    )
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private var autoSignInJob: Job? = null
    private var pendingExpectedRole: UserRole? = null

    init {
        viewModelScope.launch {
            authRepository.observeAuthUser().collectLatest { user ->
                if (user == null) {
                    _authState.value = AuthUiState.Unauthenticated
                } else {
                    val isCounselor = Constants.isCounselorEmail(user.email)
                    if (pendingExpectedRole == UserRole.KONSELOR && !isCounselor) {
                        // Wait for performGoogleSignIn to reject non-counselor account cleanly.
                        return@collectLatest
                    }
                    val profile = authRepository.ensureProfileForUser(user).getOrElse {
                        val fallbackRole = if (isCounselor) UserRole.KONSELOR else UserRole.KONSELI
                        UserProfile(
                            id = user.uid,
                            userId = user.uid,
                            displayName = user.displayName?.takeIf { n -> n.isNotBlank() }
                                ?: user.email?.substringBefore("@")
                                ?: "Mahasiswa",
                            email = user.email ?: "",
                            photoUrl = user.photoUrl?.toString(),
                            role = fallbackRole.rawValue
                        )
                    }
                    val resolvedRole = authRepository.resolveRole(profile)
                    _authState.value = AuthUiState.Authenticated(
                        firebaseUser = user,
                        profile = profile,
                        role = resolvedRole
                    )
                }
            }
        }
    }

    fun attemptAutoSignIn(context: Context, credentialManager: CredentialManager) {
        if (_isSubmitting.value || autoSignInJob?.isActive == true) return
        autoSignInJob = viewModelScope.launch {
            delay(800L)
            if (!_isSubmitting.value) {
                authRepository.attemptAutoSignIn(context, credentialManager)
            }
        }
    }

    fun signInAsStudent(context: Context, credentialManager: CredentialManager) {
        performGoogleSignIn(context, credentialManager, UserRole.KONSELI)
    }

    fun signInAsCounselor(context: Context, credentialManager: CredentialManager) {
        performGoogleSignIn(context, credentialManager, UserRole.KONSELOR)
    }

    private fun performGoogleSignIn(
        context: Context,
        credentialManager: CredentialManager,
        expectedRole: UserRole
    ) {
        if (_isSubmitting.value) return
        autoSignInJob?.cancel()
        autoSignInJob = null
        pendingExpectedRole = expectedRole

        viewModelScope.launch {
            _isSubmitting.value = true
            _feedbackMessage.value = null
            try {
                val result = authRepository.signInWithGoogle(context, credentialManager, expectedRole)
                result.onFailure { error ->
                    _feedbackMessage.value = if (error is GetCredentialCancellationException) {
                        "Masuk dengan Google dibatalkan. Silakan tekan tombol lagi jika ingin melanjutkan."
                    } else {
                        error.localizedMessage
                            ?: "Gagal masuk dengan akun Google. Silakan coba lagi."
                    }
                }
            } finally {
                pendingExpectedRole = null
                _isSubmitting.value = false
            }
        }
    }

    fun signOut(credentialManager: CredentialManager) {
        autoSignInJob?.cancel()
        autoSignInJob = null
        viewModelScope.launch {
            authRepository.signOut(credentialManager)
            _authState.value = AuthUiState.Unauthenticated
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }
}
