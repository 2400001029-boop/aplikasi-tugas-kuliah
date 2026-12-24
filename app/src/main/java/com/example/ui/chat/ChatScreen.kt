package com.example.ui.chat

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.ChatMessage
import com.example.domain.model.UiState
import com.example.domain.util.Constants
import com.example.domain.util.WhatsAppNavigator
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.WhatsAppCounselorButton
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

private val STARTER_CHAT_PROMPTS = listOf(
    "Aku sering menunda mengerjakan skripsi",
    "Bantu pecah tugasku hari ini jadi langkah kecil",
    "Aku cemas & takut hasilnya tidak sempurna",
    "Beri teknik fokus belajar 25 menit"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    currentUserId: String,
    studentName: String,
    senderName: String,
    isCounselorView: Boolean = false,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val isBotResponding by viewModel.isBotResponding.collectAsStateWithLifecycle()
    val streamingBotReply by viewModel.streamingBotReply.collectAsStateWithLifecycle()
    val botError by viewModel.botError.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var messageText by remember { mutableStateOf("") }
    var showAttachMenu by remember { mutableStateOf(false) }

    // Voice note recording state
    var isRecording by remember { mutableStateOf(false) }
    var recordingStartMs by remember { mutableLongStateOf(0L) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordedFile by remember { mutableStateOf<File?>(null) }

    // Active audio player
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    val listState = rememberLazyListState()

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            onShowMessage(it)
            viewModel.clearActionMessage()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingStartMs = System.currentTimeMillis()
            while (isRecording) {
                recordingSeconds = (System.currentTimeMillis() - recordingStartMs) / 1000L
                delay(500L)
            }
        } else {
            recordingSeconds = 0L
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                activeRecorder?.release()
                mediaPlayer?.release()
            } catch (_: Exception) {
            }
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: ""
            val type = if (mime.startsWith("video/")) "video" else "image"
            viewModel.sendMediaFromUri(
                context = context,
                uri = uri,
                mediaType = type,
                fallbackName = if (type == "video") "video_konseling.mp4" else "gambar_konseling.jpg",
                caption = messageText.trim(),
                studentName = studentName,
                senderName = senderName
            )
            messageText = ""
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.sendMediaFromUri(
                context = context,
                uri = uri,
                mediaType = "pdf",
                fallbackName = "worksheet_konseling.pdf",
                caption = messageText.trim(),
                studentName = studentName,
                senderName = senderName
            )
            messageText = ""
        }
    }

    fun startVoiceRecording() {
        try {
            val outFile = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            activeRecorder = recorder
            recordedFile = outFile
            isRecording = true
        } catch (_: Exception) {
            onShowMessage("Mikrofon tidak tersedia di perangkat/emulator ini.")
            isRecording = false
        }
    }

    fun stopAndSendVoiceRecording() {
        try {
            activeRecorder?.stop()
            activeRecorder?.release()
            activeRecorder = null
            val duration = recordingSeconds.coerceAtLeast(1L)
            isRecording = false
            recordedFile?.let { file ->
                if (file.exists() && file.length() > 0L) {
                    viewModel.sendVoiceNote(
                        audioFile = file,
                        durationSec = duration,
                        studentName = studentName,
                        senderName = senderName
                    )
                }
            }
        } catch (_: Exception) {
            isRecording = false
            activeRecorder?.release()
            activeRecorder = null
            onShowMessage("Gagal menyelesaikan rekaman suara.")
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            onShowMessage("Izin mikrofon diperlukan untuk merekam pesan suara.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
    ) {
        // Header Card
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isCounselorView) {
                    AsyncImage(
                        model = R.drawable.img_counselor_avatar,
                        contentDescription = stringResource(R.string.cd_counselor_avatar),
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = Constants.BOT_NAME,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCounselorView) studentName else "Chatbot Konseling Rilassati",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = when {
                            isCounselorView -> "Ruang konseling privat dengan konseli"
                            isBotResponding -> "Sedang mengetik jawaban..."
                            else -> "Asisten AI Anti-Prokrastinasi • Aktif 24 Jam"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isBotResponding) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                if (!isCounselorView) {
                    WhatsAppCounselorButton(
                        label = "Salsa Putri",
                        outlined = true,
                        testTag = "chat_whatsapp_button"
                    )
                }
            }
        }

        // Messages area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (val state = messagesState) {
                is UiState.Loading -> LoadingStateView("Memuat percakapan konseling...")
                is UiState.Error -> ErrorStateView(state.message)
                is UiState.Empty -> {
                    if (isCounselorView) {
                        EmptyStateView(
                            title = "Belum ada pesan dari konseli",
                            subtitle = "Pesan konseli dan balasan chatbot akan tampil di ruang ini."
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Psychology,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Hai $studentName, ada tugas yang bikin berat?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Chatbot Rilassati siap menemanimu mengurai rasa malas, cemas, atau buntu saat kuliah. Pilih topik cepat atau tulis ceritamu di bawah.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                STARTER_CHAT_PROMPTS.forEachIndexed { idx, prompt ->
                                    SuggestionChip(
                                        onClick = {
                                            viewModel.sendTextMessage(
                                                studentName = studentName,
                                                senderName = senderName,
                                                text = prompt
                                            )
                                        },
                                        enabled = !isSending && !isBotResponding,
                                        label = { Text(prompt) },
                                        modifier = Modifier.testTag("chat_starter_chip_$idx")
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = { WhatsAppNavigator.openCounselorWhatsApp(context) },
                                modifier = Modifier.testTag("chat_empty_whatsapp_button")
                            ) {
                                Text("Atau Konsultasi Langsung dengan Salsa Putri")
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    val items = state.data
                    val streamingPreview = streamingBotReply
                    val showBotBubble = !isCounselorView && isBotResponding
                    val totalItems = items.size + if (showBotBubble) 1 else 0

                    LaunchedEffect(items.size, showBotBubble, streamingPreview?.length ?: 0) {
                        if (totalItems > 0) {
                            listState.animateScrollToItem(totalItems - 1)
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(items, key = { it.id }) { msg ->
                            val isMine = if (isCounselorView) {
                                msg.senderRole == "konselor"
                            } else {
                                msg.senderRole == "konseli"
                            }
                            ChatMessageBubble(
                                message = msg,
                                isMine = isMine,
                                isPlayingVoice = playingMessageId == msg.id,
                                onToggleVoice = {
                                    val url = msg.mediaUrl
                                    if (playingMessageId == msg.id) {
                                        mediaPlayer?.stop()
                                        mediaPlayer?.release()
                                        mediaPlayer = null
                                        playingMessageId = null
                                    } else if (!url.isNullOrBlank()) {
                                        try {
                                            mediaPlayer?.release()
                                            val mp = MediaPlayer().apply {
                                                setDataSource(context, Uri.parse(url))
                                                setOnPreparedListener { start() }
                                                setOnCompletionListener {
                                                    playingMessageId = null
                                                }
                                                prepareAsync()
                                            }
                                            mediaPlayer = mp
                                            playingMessageId = msg.id
                                        } catch (_: Exception) {
                                            onShowMessage("Tidak dapat memutar pesan suara ini.")
                                        }
                                    }
                                },
                                onOpenAttachment = { url ->
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        onShowMessage("Tidak ada aplikasi untuk membuka lampiran ini.")
                                    }
                                }
                            )
                        }

                        if (showBotBubble) {
                            item(key = "streaming_bot_reply") {
                                StreamingBotBubble(text = streamingPreview.orEmpty())
                            }
                        }
                    }
                }
            }
        }

        // Real-time bot error banner with retry
        if (!isCounselorView && !botError.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_bot_error_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = botError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { viewModel.retryLastBotReply() },
                        modifier = Modifier.testTag("chat_retry_bot_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Coba lagi",
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Coba Lagi")
                    }
                }
            }
        }

        // Quick-reply chips strip for student when messages already exist
        if (!isCounselorView && messagesState is UiState.Success && !isBotResponding) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                STARTER_CHAT_PROMPTS.forEachIndexed { idx, prompt ->
                    AssistChip(
                        onClick = {
                            viewModel.sendTextMessage(
                                studentName = studentName,
                                senderName = senderName,
                                text = prompt
                            )
                        },
                        enabled = !isSending,
                        label = { Text(prompt, maxLines = 1) },
                        modifier = Modifier.testTag("chat_quick_chip_$idx")
                    )
                }
            }
        }

        // Voice recording status bar
        if (isRecording) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Merekam pesan suara... ${recordingSeconds} dtk",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    IconButton(
                        onClick = { stopAndSendVoiceRecording() },
                        modifier = Modifier.testTag("stop_voice_recording_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = "Hentikan dan kirim pesan suara",
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Composer bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box {
                    IconButton(
                        onClick = { showAttachMenu = true },
                        modifier = Modifier.testTag("chat_attach_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AttachFile,
                            contentDescription = "Lampirkan media"
                        )
                    }
                    DropdownMenu(
                        expanded = showAttachMenu,
                        onDismissRequest = { showAttachMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Gambar atau Video") },
                            leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                            onClick = {
                                showAttachMenu = false
                                mediaPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Dokumen PDF Worksheet") },
                            leadingIcon = { Icon(Icons.Filled.Description, contentDescription = null) },
                            onClick = {
                                showAttachMenu = false
                                pdfPickerLauncher.launch(arrayOf("application/pdf"))
                            }
                        )
                    }
                }

                IconButton(
                    onClick = {
                        if (isRecording) {
                            stopAndSendVoiceRecording()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                startVoiceRecording()
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    modifier = Modifier.testTag("chat_voice_button")
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = "Rekam pesan suara",
                        tint = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    placeholder = {
                        Text(
                            if (isCounselorView) "Tulis balasan untuk konseli..."
                            else "Tanya chatbot Rilassati di sini..."
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                IconButton(
                    onClick = {
                        viewModel.sendTextMessage(
                            studentName = studentName,
                            senderName = senderName,
                            text = messageText
                        )
                        messageText = ""
                    },
                    enabled = !isSending && messageText.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (messageText.isNotBlank() && !isSending) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .testTag("chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Kirim pesan",
                        tint = if (messageText.isNotBlank() && !isSending) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamingBotBubble(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_streaming_bot_bubble"),
        horizontalArrangement = Arrangement.Start
    ) {
        Card(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = Constants.BOT_NAME,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (text.isBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Sedang menyusun jawaban terbaik untukmu...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    isPlayingVoice: Boolean,
    onToggleVoice: () -> Unit,
    onOpenAttachment: (String) -> Unit
) {
    val formatter = remember { SimpleDateFormat("HH:mm", Locale("id", "ID")) }
    val timeText = message.createdAt?.toDate()?.let { formatter.format(it) } ?: "Baru saja"
    val isBot = message.senderRole == "assistant"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Card(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = when {
                    isMine -> MaterialTheme.colorScheme.primaryContainer
                    isBot -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    else -> MaterialTheme.colorScheme.surface
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isBot) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                when (message.mediaType) {
                    "image" -> {
                        if (!message.mediaUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = message.mediaUrl,
                                contentDescription = message.mediaName ?: "Lampiran gambar",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { onOpenAttachment(message.mediaUrl) },
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    "voice" -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onToggleVoice)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlayingVoice) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = "Putar pesan suara",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = Icons.Filled.AudioFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Pesan Suara (${message.durationSec ?: 0} dtk)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                    "pdf", "video" -> {
                        val url = message.mediaUrl ?: ""
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = url.isNotBlank()) { onOpenAttachment(url) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (message.mediaType == "video") Icons.Filled.VideoFile else Icons.Filled.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = message.mediaName ?: "Lampiran ${message.mediaType.uppercase()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}
