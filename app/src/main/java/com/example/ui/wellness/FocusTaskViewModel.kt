package com.example.ui.wellness

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.dao.TaskWithSubTasks
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.PreCounselingNoteEntity
import com.example.data.repository.FocusTaskRepository
import com.example.data.repository.PreCounselingNoteRepository
import com.example.domain.model.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FocusTimerMode(val label: String, val minutes: Int) {
    POMODORO("Pomodoro Tenang", 25),
    DEEP_STUDY("Fokus Skripsi", 45),
    BREATHING("Napas Sadar", 5)
}

data class FocusTimerUiState(
    val selectedMode: FocusTimerMode = FocusTimerMode.POMODORO,
    val totalSeconds: Int = FocusTimerMode.POMODORO.minutes * 60,
    val remainingSeconds: Int = FocusTimerMode.POMODORO.minutes * 60,
    val running: Boolean = false,
    val sessionLabel: String = "Menyusun kerangka tugas"
)

class FocusTaskViewModel(
    private val focusTaskRepository: FocusTaskRepository,
    private val preCounselingNoteRepository: PreCounselingNoteRepository,
    private val currentUserId: String
) : ViewModel() {

    private var timerJob: Job? = null

    private val _timerState = MutableStateFlow(FocusTimerUiState())
    val timerState: StateFlow<FocusTimerUiState> = _timerState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val focusSessions: StateFlow<List<FocusSessionEntity>> =
        focusTaskRepository.observeFocusSessions(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val tasksState: StateFlow<UiState<List<TaskWithSubTasks>>> =
        focusTaskRepository.observeTasksWithSubTasks(currentUserId)
            .map { list -> if (list.isEmpty()) UiState.Empty else UiState.Success(list) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notesState: StateFlow<UiState<List<PreCounselingNoteEntity>>> =
        preCounselingNoteRepository.observePrivateNotes(currentUserId)
            .map { list -> if (list.isEmpty()) UiState.Empty else UiState.Success(list) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun selectTimerMode(mode: FocusTimerMode) {
        timerJob?.cancel()
        val total = mode.minutes * 60
        _timerState.value = _timerState.value.copy(
            selectedMode = mode,
            totalSeconds = total,
            remainingSeconds = total,
            running = false
        )
    }

    fun updateSessionLabel(label: String) {
        _timerState.value = _timerState.value.copy(sessionLabel = label.take(80))
    }

    fun toggleTimer() {
        val current = _timerState.value
        if (current.running) {
            timerJob?.cancel()
            _timerState.value = current.copy(running = false)
        } else {
            _timerState.value = current.copy(running = true)
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (_timerState.value.remainingSeconds > 0 && _timerState.value.running) {
                    delay(1000L)
                    val next = _timerState.value.remainingSeconds - 1
                    _timerState.value = _timerState.value.copy(remainingSeconds = next)
                }
                if (_timerState.value.remainingSeconds <= 0) {
                    val finished = _timerState.value
                    _timerState.value = finished.copy(
                        running = false,
                        remainingSeconds = finished.totalSeconds
                    )
                    focusTaskRepository.saveCompletedFocusSession(
                        uid = currentUserId,
                        label = finished.sessionLabel,
                        mode = finished.selectedMode.label,
                        durationMinutes = finished.selectedMode.minutes
                    )
                    _actionMessage.value = "Sesi ${finished.selectedMode.label} selesai dan tersimpan lokal!"
                }
            }
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        val current = _timerState.value
        _timerState.value = current.copy(
            running = false,
            remainingSeconds = current.totalSeconds
        )
    }

    fun completeSessionEarly() {
        val current = _timerState.value
        val elapsedMinutes = ((current.totalSeconds - current.remainingSeconds) / 60).coerceAtLeast(1)
        timerJob?.cancel()
        _timerState.value = current.copy(running = false, remainingSeconds = current.totalSeconds)
        viewModelScope.launch {
            focusTaskRepository.saveCompletedFocusSession(
                uid = currentUserId,
                label = current.sessionLabel,
                mode = current.selectedMode.label,
                durationMinutes = elapsedMinutes
            )
            _actionMessage.value = "Sesi fokus ($elapsedMinutes menit) dicatat ke Room."
        }
    }

    fun deleteFocusSession(id: Long) {
        viewModelScope.launch {
            focusTaskRepository.deleteFocusSession(id, currentUserId)
        }
    }

    fun createTaskBreakdown(
        title: String,
        category: String,
        dueDateLabel: String,
        steps: List<Pair<String, Int>>
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            focusTaskRepository.createTaskBreakdown(currentUserId, title, category, dueDateLabel, steps)
            _actionMessage.value = "Tugas dipecah menjadi langkah kecil dan disimpan offline."
        }
    }

    fun toggleSubTask(taskWithSubTasks: TaskWithSubTasks, subTaskId: Long, done: Boolean) {
        viewModelScope.launch {
            focusTaskRepository.toggleSubTask(currentUserId, taskWithSubTasks, subTaskId, done)
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            focusTaskRepository.deleteTask(taskId, currentUserId)
        }
    }

    fun savePreCounselingNote(
        title: String,
        feelings: String,
        triggerContext: String,
        questionsForCounselor: String
    ) {
        if (title.isBlank() && feelings.isBlank()) return
        viewModelScope.launch {
            preCounselingNoteRepository.saveNote(
                uid = currentUserId,
                title = title,
                feelings = feelings,
                triggerContext = triggerContext,
                questionsForCounselor = questionsForCounselor
            )
            _actionMessage.value = "Catatan pra-konseling tersimpan privat di perangkat."
        }
    }

    fun shareNoteWithCounselor(note: PreCounselingNoteEntity, studentName: String) {
        viewModelScope.launch {
            preCounselingNoteRepository.sharePrivateNoteWithCounselor(note, studentName)
                .onSuccess {
                    _actionMessage.value = "Catatan pra-konseling berhasil dibagikan ke Konselor."
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Gagal membagikan catatan."
                }
        }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch {
            preCounselingNoteRepository.deleteNote(noteId, currentUserId)
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}
