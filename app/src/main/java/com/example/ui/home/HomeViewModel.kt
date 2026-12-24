package com.example.ui.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.unwrapFirestoreFailure
import com.example.data.repository.ChatRepository
import com.example.data.repository.FocusTaskRepository
import com.example.data.repository.MoodWellnessRepository
import com.example.data.repository.ScheduleRepository
import com.example.data.repository.UserRepository
import com.example.domain.model.CounselingSchedule
import com.example.domain.model.CounselorProfile
import com.example.domain.model.MoodEntry
import com.example.domain.model.ProgressItem
import com.example.domain.model.ScheduleStatus
import com.example.domain.model.UiState
import com.example.domain.model.UserProfile
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SelfCareChallenge(
    val id: String,
    val title: String,
    val durationLabel: String,
    val description: String,
    val completed: Boolean = false
)

class HomeViewModel(
    private val userRepository: UserRepository,
    private val scheduleRepository: ScheduleRepository,
    private val moodWellnessRepository: MoodWellnessRepository,
    private val focusTaskRepository: FocusTaskRepository,
    private val chatRepository: ChatRepository,
    private val currentUserId: String,
    firebaseUser: FirebaseUser?
) : ViewModel() {

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _selfCareChallenges = MutableStateFlow(
        listOf(
            SelfCareChallenge(
                id = "challenge_5min",
                title = "Aturan 5 Menit Mulai Tugas",
                durationLabel = "5 menit",
                description = "Buka dokumen tugas kuliahmu dan kerjakan 5 menit saja tanpa menuntut kesempurnaan."
            ),
            SelfCareChallenge(
                id = "challenge_breath",
                title = "Jeda Napas & Peregangan Leher",
                durationLabel = "3 menit",
                description = "Lepaskan ketegangan bahu sebelum membuka sesi Pomodoro."
            ),
            SelfCareChallenge(
                id = "challenge_phone",
                title = "Mode Senyap Notifikasi Sosial",
                durationLabel = "25 menit",
                description = "Jauhkan distraksi gawai selama satu blok fokus."
            ),
            SelfCareChallenge(
                id = "challenge_water",
                title = "Minum Air & Istirahat Mata",
                durationLabel = "2 menit",
                description = "Lihat objek jauh selama 20 detik untuk meredakan kelelahan layar."
            )
        )
    )
    val selfCareChallenges: StateFlow<List<SelfCareChallenge>> = _selfCareChallenges.asStateFlow()

    val userProfile: StateFlow<UserProfile?> = userRepository.observeUserProfile(currentUserId)
        .catch { error ->
            val root = unwrapFirestoreFailure(error)
            Log.w(TAG, "Error observing profile", root)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val primaryCounselor: StateFlow<CounselorProfile> = userRepository.observePrimaryCounselor()
        .catch { error ->
            val root = unwrapFirestoreFailure(error)
            Log.w(TAG, "Error observing counselor", root)
            emit(CounselorProfile())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CounselorProfile())

    val upcomingSchedule: StateFlow<CounselingSchedule?> = scheduleRepository.observeStudentSchedules(currentUserId)
        .map { list ->
            list.firstOrNull {
                it.statusEnum == ScheduleStatus.CONFIRMED || it.statusEnum == ScheduleStatus.PENDING
            }
        }
        .catch { error ->
            val root = unwrapFirestoreFailure(error)
            Log.w(TAG, "Error observing upcoming schedule", root)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val recentMood: StateFlow<MoodEntry?> = moodWellnessRepository.observePrivateMoods(currentUserId)
        .map { it.firstOrNull() }
        .catch { error ->
            val root = unwrapFirestoreFailure(error)
            Log.w(TAG, "Error observing recent mood", root)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val progressState: StateFlow<UiState<List<ProgressItem>>> = moodWellnessRepository.observeProgress(currentUserId)
        .map { items ->
            if (items.isEmpty()) UiState.Empty else UiState.Success(items)
        }
        .catch { error ->
            val root = unwrapFirestoreFailure(error)
            Log.w(TAG, "Error observing progress", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat progres konseling."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val totalFocusMinutes: StateFlow<Int> = focusTaskRepository.observeFocusSessions(currentUserId)
        .map { sessions -> sessions.sumOf { it.durationMinutes } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val completedTaskStepCount: StateFlow<Int> = focusTaskRepository.observeTasksWithSubTasks(currentUserId)
        .map { tasks -> tasks.sumOf { t -> t.subTasks.count { it.done } } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    // Counselor summary metrics
    val activeChatRoomsCount: StateFlow<Int> = chatRepository.observeAllChatRooms()
        .map { it.size }
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val pendingSchedulesCount: StateFlow<Int> = scheduleRepository.observeAllSchedules()
        .map { list -> list.count { it.statusEnum == ScheduleStatus.PENDING } }
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val sharedWellnessCount: StateFlow<Int> = moodWellnessRepository.observeAllSharedWellness()
        .map { it.size }
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    init {
        if (firebaseUser != null) {
            viewModelScope.launch {
                userRepository.ensureUserProfile(firebaseUser).onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Gagal menyinkronkan profil."
                }
            }
        }
    }

    fun toggleSelfCareChallenge(challengeId: String) {
        _selfCareChallenges.update { list ->
            list.map { item ->
                if (item.id == challengeId) item.copy(completed = !item.completed) else item
            }
        }
    }

    fun updateProfile(displayName: String, faculty: String, campusNim: String) {
        viewModelScope.launch {
            userRepository.updateProfileDetails(displayName, faculty, campusNim)
                .onSuccess { _actionMessage.value = "Profil mahasiswa diperbarui." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal memperbarui profil." }
        }
    }

    fun addSelfProgressGoal(title: String, description: String, category: String) {
        viewModelScope.launch {
            moodWellnessRepository.addProgressItem(
                targetUserId = currentUserId,
                title = title,
                description = description,
                category = category,
                assignedByCounselor = false
            ).onSuccess {
                _actionMessage.value = "Target anti-prokrastinasi baru ditambahkan."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Gagal menambahkan target."
            }
        }
    }

    fun updateProgress(progressId: String, percent: Int) {
        viewModelScope.launch {
            moodWellnessRepository.updateProgressPercent(currentUserId, progressId, percent)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal memperbarui progres." }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private companion object {
        const val TAG = "HomeViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
