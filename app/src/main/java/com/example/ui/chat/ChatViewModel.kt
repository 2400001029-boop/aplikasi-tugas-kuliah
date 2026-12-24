package com.example.ui.chat

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.CounselingChatbotService
import com.example.data.remote.StorageMediaHelper
import com.example.data.remote.unwrapFirestoreFailure
import com.example.data.repository.ChatRepository
import com.example.domain.model.ChatMessage
import com.example.domain.model.ChatRoom
import com.example.domain.model.UiState
import com.example.domain.util.Constants
import com.example.domain.util.UserRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val storageHelper: StorageMediaHelper,
    private val currentUserId: String,
    private val studentIdForRoom: String,
    private val viewerRole: String,
    private val chatbotService: CounselingChatbotService = CounselingChatbotService()
) : ViewModel() {

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _isBotResponding = MutableStateFlow(false)
    val isBotResponding: StateFlow<Boolean> = _isBotResponding.asStateFlow()

    private val _streamingBotReply = MutableStateFlow<String?>(null)
    val streamingBotReply: StateFlow<String?> = _streamingBotReply.asStateFlow()

    private val _botError = MutableStateFlow<String?>(null)
    val botError: StateFlow<String?> = _botError.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private var botJob: Job? = null
    private var lastRetryPrompt: String? = null
    private var lastRetryStudentName: String = "Mahasiswa"
    private var lastRetryImageBase64: String? = null

    val chatRoom: StateFlow<ChatRoom?> = chatRepository.observeOwnChatRoom(studentIdForRoom)
        .catch { error ->
            val root = unwrapFirestoreFailure(error)
            Log.w(TAG, "Error observing chat room", root)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = chatRepository.observeMessages(studentIdForRoom)
        .map { list -> if (list.isEmpty()) UiState.Empty else UiState.Success(list) }
        .catch { error ->
            val root = unwrapFirestoreFailure(error)
            Log.w(TAG, "Error observing messages", root)
            emit(UiState.Error(root.localizedMessage ?: "Gagal memuat percakapan."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    init {
        viewModelScope.launch {
            chatRepository.markRoomRead(studentIdForRoom, viewerRole)
        }
    }

    fun sendTextMessage(studentName: String, senderName: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            _isSending.value = true
            _botError.value = null
            val sendResult = chatRepository.sendMessage(
                studentId = studentIdForRoom,
                studentName = studentName,
                senderName = senderName,
                senderRole = viewerRole,
                text = trimmed,
                mediaType = "text"
            )
            _isSending.value = false

            sendResult
                .onSuccess {
                    if (viewerRole == UserRole.KONSELI.rawValue) {
                        requestBotReply(
                            studentName = studentName,
                            userPrompt = trimmed,
                            imageBase64 = null
                        )
                    }
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Pesan gagal terkirim."
                }
        }
    }

    fun sendMediaFromUri(
        context: Context,
        uri: Uri,
        mediaType: String,
        fallbackName: String,
        caption: String,
        studentName: String,
        senderName: String
    ) {
        viewModelScope.launch {
            _isSending.value = true
            _botError.value = null
            val imageBase64 = if (viewerRole == UserRole.KONSELI.rawValue && mediaType == "image") {
                CounselingChatbotService.encodeImageForPrompt(context, uri)
            } else null

            val upload = storageHelper.uploadMediaFile(
                context = context,
                uid = currentUserId,
                folder = "chat_$studentIdForRoom",
                uri = uri,
                fallbackName = fallbackName
            )
            val sendResult = chatRepository.sendMessage(
                studentId = studentIdForRoom,
                studentName = studentName,
                senderName = senderName,
                senderRole = viewerRole,
                text = caption,
                mediaType = mediaType,
                mediaUrl = upload.downloadUrl,
                mediaName = upload.fileName
            )
            _isSending.value = false

            sendResult
                .onSuccess {
                    if (!upload.uploadedToCloud) {
                        _actionMessage.value = "Lampiran terkirim (mode tautan lokal; aktifkan Firebase Storage di Konsol untuk sinkronisasi cloud)."
                    }
                    if (viewerRole == UserRole.KONSELI.rawValue) {
                        val mediaPrompt = buildString {
                            if (caption.isNotBlank()) {
                                append(caption)
                            } else {
                                when (mediaType) {
                                    "image" -> append("Saya mengirim gambar terkait tugas atau kondisi saya saat ini. Tolong bantu tanggapi atau pecah langkahnya.")
                                    "pdf" -> append("Saya melampirkan dokumen worksheet PDF (${upload.fileName}). Tolong pandu saya bagaimana cara mulai mengerjakannya tanpa menunda.")
                                    "video" -> append("Saya melampirkan video (${upload.fileName}). Tolong beri dukungan dan langkah praktis untuk tetap tenang dan fokus.")
                                    else -> append("Saya mengirim lampiran (${upload.fileName}).")
                                }
                            }
                        }
                        requestBotReply(
                            studentName = studentName,
                            userPrompt = mediaPrompt,
                            imageBase64 = imageBase64
                        )
                    }
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Gagal mengirim lampiran."
                }
        }
    }

    fun sendVoiceNote(
        audioFile: File,
        durationSec: Long,
        studentName: String,
        senderName: String
    ) {
        viewModelScope.launch {
            _isSending.value = true
            _botError.value = null
            val upload = storageHelper.uploadLocalFile(
                uid = currentUserId,
                folder = "voice_$studentIdForRoom",
                file = audioFile
            )
            val sendResult = chatRepository.sendMessage(
                studentId = studentIdForRoom,
                studentName = studentName,
                senderName = senderName,
                senderRole = viewerRole,
                text = "Pesan suara (${durationSec} dtk)",
                mediaType = "voice",
                mediaUrl = upload.downloadUrl,
                mediaName = upload.fileName,
                durationSec = durationSec
            )
            _isSending.value = false

            sendResult
                .onSuccess {
                    if (viewerRole == UserRole.KONSELI.rawValue) {
                        requestBotReply(
                            studentName = studentName,
                            userPrompt = "Saya baru saja mengirim rekaman pesan suara berdurasi ${durationSec} detik. Karena kamu adalah asisten teks, ajak saya menuliskan inti perasaan atau tugas yang sedang saya tunda agar kamu bisa langsung membantu, atau ingatkan saya bisa menghubungi Konselor ${Constants.COUNSELOR_NAME} via WhatsApp.",
                            imageBase64 = null
                        )
                    }
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Gagal mengirim pesan suara."
                }
        }
    }

    fun retryLastBotReply() {
        val prompt = lastRetryPrompt ?: return
        requestBotReply(
            studentName = lastRetryStudentName,
            userPrompt = prompt,
            imageBase64 = lastRetryImageBase64
        )
    }

    fun dismissBotError() {
        _botError.value = null
    }

    private fun requestBotReply(
        studentName: String,
        userPrompt: String,
        imageBase64: String?
    ) {
        botJob?.cancel()
        lastRetryPrompt = userPrompt
        lastRetryStudentName = studentName
        lastRetryImageBase64 = imageBase64

        val history = (messagesState.value as? UiState.Success)?.data.orEmpty()

        botJob = viewModelScope.launch {
            _isBotResponding.value = true
            _streamingBotReply.value = ""
            _botError.value = null

            try {
                var finalReply = ""
                chatbotService.streamReply(
                    studentName = studentName,
                    history = history,
                    userPrompt = userPrompt,
                    imageBase64 = imageBase64
                ).collect { partial ->
                    finalReply = partial
                    _streamingBotReply.value = partial
                }

                if (finalReply.isBlank()) {
                    _botError.value = "Chatbot tidak menerima respons. Silakan tekan Coba Lagi."
                } else {
                    chatRepository.sendMessage(
                        studentId = studentIdForRoom,
                        studentName = studentName,
                        senderName = Constants.BOT_NAME,
                        senderRole = "assistant",
                        text = finalReply,
                        mediaType = "text"
                    ).onFailure { err ->
                        _botError.value = err.localizedMessage
                            ?: "Balasan chatbot muncul tetapi gagal disimpan ke riwayat."
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chatbot streaming timed out", e)
                _botError.value = "Waktu tunggu respons chatbot habis. Periksa koneksi lalu tekan Coba Lagi."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chatbot streaming failed", e)
                _botError.value = e.localizedMessage
                    ?: "Chatbot gagal menjawab saat ini. Silakan tekan Coba Lagi."
            } finally {
                _streamingBotReply.value = null
                _isBotResponding.value = false
            }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private companion object {
        const val TAG = "ChatViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
