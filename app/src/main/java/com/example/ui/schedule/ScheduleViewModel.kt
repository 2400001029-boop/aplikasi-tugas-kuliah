package com.example.ui.schedule

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.unwrapFirestoreFailure
import com.example.data.repository.ScheduleRepository
import com.example.domain.model.CounselingSchedule
import com.example.domain.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ScheduleViewModel(
    private val scheduleRepository: ScheduleRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val schedulesState: StateFlow<UiState<List<CounselingSchedule>>> =
        scheduleRepository.observeStudentSchedules(currentUserId)
            .map { list -> if (list.isEmpty()) UiState.Empty else UiState.Success(list) }
            .catch { error ->
                val root = unwrapFirestoreFailure(error)
                Log.w(TAG, "Error observing schedules", root)
                emit(UiState.Error(root.localizedMessage ?: "Gagal memuat jadwal konseling."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun bookSchedule(
        studentName: String,
        counselorName: String,
        topic: String,
        sessionMode: String,
        scheduledDate: String,
        timeSlot: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            scheduleRepository.createSchedule(
                studentName = studentName,
                counselorName = counselorName,
                topic = topic,
                sessionMode = sessionMode,
                scheduledDate = scheduledDate,
                timeSlot = timeSlot
            ).onSuccess {
                _actionMessage.value = "Permintaan jadwal konseling berhasil dikirim."
                onSuccess()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Gagal membuat jadwal."
            }
            _isSubmitting.value = false
        }
    }

    fun cancelSchedule(scheduleId: String) {
        viewModelScope.launch {
            scheduleRepository.cancelScheduleByStudent(scheduleId)
                .onSuccess { _actionMessage.value = "Jadwal konseling dibatalkan." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal membatalkan jadwal." }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private companion object {
        const val TAG = "ScheduleViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
