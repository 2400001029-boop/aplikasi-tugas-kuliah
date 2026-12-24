package com.example.ui.wellness

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.unwrapFirestoreFailure
import com.example.data.repository.MoodWellnessRepository
import com.example.domain.model.MoodEntry
import com.example.domain.model.SharedWellness
import com.example.domain.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MoodTrackerViewModel(
    private val repository: MoodWellnessRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val moodsState: StateFlow<UiState<List<MoodEntry>>> = repository.observePrivateMoods(currentUserId)
        .map { list -> if (list.isEmpty()) UiState.Empty else UiState.Success(list) }
        .catch { error ->
            val root = unwrapFirestoreFailure(error)
            Log.w(TAG, "Error observing moods", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat riwayat suasana hati."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val sharedHistoryState: StateFlow<UiState<List<SharedWellness>>> =
        repository.observeSharedWellnessForStudent(currentUserId)
            .map { list -> if (list.isEmpty()) UiState.Empty else UiState.Success(list) }
            .catch { error ->
                val root = unwrapFirestoreFailure(error)
                Log.w(TAG, "Error observing shared wellness", root)
                emit(UiState.Error(root.localizedMessage ?: "Gagal memuat riwayat berbagi."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun saveMood(
        moodLevel: Int,
        moodLabel: String,
        emotions: List<String>,
        journalNote: String,
        energyLevel: Int,
        sleepHours: Int,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.logPrivateMood(
                moodLevel = moodLevel,
                moodLabel = moodLabel,
                emotions = emotions,
                journalNote = journalNote,
                energyLevel = energyLevel,
                sleepHours = sleepHours
            ).onSuccess {
                _actionMessage.value = "Mood harian tersimpan secara privat."
                onSaved()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Gagal menyimpan catatan mood."
            }
            _isSaving.value = false
        }
    }

    fun shareMoodToCounselor(mood: MoodEntry, studentName: String) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.shareMoodWithCounselor(mood, studentName)
                .onSuccess {
                    _actionMessage.value = "Catatan mood berhasil dibagikan ke Konselor."
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Gagal membagikan ke Konselor."
                }
            _isSaving.value = false
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private companion object {
        const val TAG = "MoodTrackerVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
