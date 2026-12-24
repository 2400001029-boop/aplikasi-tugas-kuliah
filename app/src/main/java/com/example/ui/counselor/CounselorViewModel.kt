package com.example.ui.counselor

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.StorageMediaHelper
import com.example.data.remote.unwrapFirestoreFailure
import com.example.data.repository.ChatRepository
import com.example.data.repository.EducationRepository
import com.example.data.repository.MoodWellnessRepository
import com.example.data.repository.ScheduleRepository
import com.example.data.repository.UserRepository
import com.example.domain.model.ChatRoom
import com.example.domain.model.CounselingSchedule
import com.example.domain.model.ScheduleStatus
import com.example.domain.model.SharedWellness
import com.example.domain.model.UiState
import com.example.domain.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CounselorViewModel(
    private val chatRepository: ChatRepository,
    private val scheduleRepository: ScheduleRepository,
    private val moodWellnessRepository: MoodWellnessRepository,
    private val educationRepository: EducationRepository,
    private val userRepository: UserRepository,
    private val storageHelper: StorageMediaHelper,
    private val counselorUid: String
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val chatRoomsState: StateFlow<UiState<List<ChatRoom>>> = chatRepository.observeAllChatRooms()
        .map { list -> if (list.isEmpty()) UiState.Empty else UiState.Success(list) }
        .catch { error ->
            val root = unwrapFirestoreFailure(error)
            Log.w(TAG, "Error observing counselor chats", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat daftar percakapan."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allSchedulesState: StateFlow<UiState<List<CounselingSchedule>>> =
        scheduleRepository.observeAllSchedules()
            .map { list -> if (list.isEmpty()) UiState.Empty else UiState.Success(list) }
            .catch { error ->
                val root = unwrapFirestoreFailure(error)
                Log.w(TAG, "Error observing counselor schedules", root)
                emit(UiState.Error(root.localizedMessage ?: "Gagal memuat jadwal konseling."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val sharedWellnessState: StateFlow<UiState<List<SharedWellness>>> =
        moodWellnessRepository.observeAllSharedWellness()
            .map { list -> if (list.isEmpty()) UiState.Empty else UiState.Success(list) }
            .catch { error ->
                val root = unwrapFirestoreFailure(error)
                Log.w(TAG, "Error observing shared wellness", root)
                emit(UiState.Error(root.localizedMessage ?: "Gagal memuat catatan yang dibagikan."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val studentsState: StateFlow<UiState<List<UserProfile>>> = userRepository.observeAllStudents()
        .map { list -> if (list.isEmpty()) UiState.Empty else UiState.Success(list) }
        .catch { error ->
            val root = unwrapFirestoreFailure(error)
            Log.w(TAG, "Error observing students", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat daftar konseli."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun updateScheduleStatus(scheduleId: String, status: ScheduleStatus, note: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            scheduleRepository.updateScheduleByCounselor(scheduleId, status, note)
                .onSuccess { _actionMessage.value = "Status jadwal diperbarui menjadi ${status.label}." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal memperbarui jadwal." }
            _isBusy.value = false
        }
    }

    fun acknowledgeSharedItem(shareId: String, feedback: String) {
        viewModelScope.launch {
            _isBusy.value = true
            moodWellnessRepository.acknowledgeSharedWellness(shareId, feedback)
                .onSuccess { _actionMessage.value = "Tanggapan konselor terkirim ke konseli." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Gagal mengirim tanggapan." }
            _isBusy.value = false
        }
    }

    fun assignGoalToStudent(studentId: String, title: String, description: String, category: String) {
        viewModelScope.launch {
            _isBusy.value = true
            moodWellnessRepository.addProgressItem(
                targetUserId = studentId,
                title = title,
                description = description,
                category = category,
                assignedByCounselor = true
            ).onSuccess {
                _actionMessage.value = "Target refleksi dikirim ke konseli."
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Gagal menambahkan target."
            }
            _isBusy.value = false
        }
    }

    fun publishEducationModule(
        context: Context,
        title: String,
        category: String,
        summary: String,
        content: String,
        mediaType: String,
        attachmentUri: Uri?,
        durationMinutes: Long,
        authorName: String,
        onPublished: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val uploaded = attachmentUri?.let {
                storageHelper.uploadMediaFile(
                    context = context,
                    uid = counselorUid,
                    folder = "education_modules",
                    uri = it,
                    fallbackName = "worksheet_${System.currentTimeMillis()}"
                )
            }
            educationRepository.publishModule(
                title = title,
                category = category,
                summary = summary,
                content = content,
                mediaType = mediaType,
                mediaUrl = uploaded?.downloadUrl,
                mediaName = uploaded?.fileName,
                durationMinutes = durationMinutes,
                authorName = authorName
            ).onSuccess {
                _actionMessage.value = "Materi edukasi baru berhasil dipublikasikan."
                onPublished()
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Gagal mempublikasikan materi."
            }
            _isBusy.value = false
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private companion object {
        const val TAG = "CounselorVM"
    }
}
