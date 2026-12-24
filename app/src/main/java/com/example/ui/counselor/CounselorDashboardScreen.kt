package com.example.ui.counselor

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.EducationRepository
import com.example.domain.model.ChatRoom
import com.example.domain.model.CounselingSchedule
import com.example.domain.model.ScheduleStatus
import com.example.domain.model.SharedWellness
import com.example.domain.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.PrivacyShieldBanner
import com.example.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CounselorDashboardScreen(
    viewModel: CounselorViewModel,
    counselorName: String,
    onOpenStudentChat: (studentId: String, studentName: String) -> Unit,
    onShowMessage: (String) -> Unit,
    initialTab: Int = 0,
    onOpenChatbotDemo: (() -> Unit)? = null
) {
    val chatRoomsState by viewModel.chatRoomsState.collectAsStateWithLifecycle()
    val schedulesState by viewModel.allSchedulesState.collectAsStateWithLifecycle()
    val sharedState by viewModel.sharedWellnessState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    val tabs = listOf("Pesan", "Jadwal", "Dibagikan", "Edukasi")

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            onShowMessage(it)
            viewModel.clearActionMessage()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1) },
                    modifier = Modifier.testTag("counselor_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> CounselorChatsTab(
                state = chatRoomsState,
                onOpenChat = onOpenStudentChat,
                onOpenChatbotDemo = onOpenChatbotDemo
            )
            1 -> CounselorSchedulesTab(
                state = schedulesState,
                isBusy = isBusy,
                onUpdateStatus = { id, status, note ->
                    viewModel.updateScheduleStatus(id, status, note)
                }
            )
            2 -> CounselorSharedWellnessTab(
                state = sharedState,
                isBusy = isBusy,
                onAcknowledge = { shareId, feedback ->
                    viewModel.acknowledgeSharedItem(shareId, feedback)
                },
                onAssignGoal = { studentId, title, desc ->
                    viewModel.assignGoalToStudent(studentId, title, desc, "Rekomendasi Konselor")
                }
            )
            3 -> CounselorPublishEducationTab(
                viewModel = viewModel,
                counselorName = counselorName,
                isBusy = isBusy
            )
        }
    }
}

@Composable
private fun CounselorChatsTab(
    state: UiState<List<ChatRoom>>,
    onOpenChat: (String, String) -> Unit,
    onOpenChatbotDemo: (() -> Unit)? = null
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Ruang Percakapan Konseli", style = MaterialTheme.typography.headlineSmall)
            }
            if (onOpenChatbotDemo != null) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenChatbotDemo)
                            .testTag("counselor_open_chatbot_button"),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Uji Chatbot Konseling AI",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Coba langsung asisten chatbot otomatis yang menjawab konseli",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Button(onClick = onOpenChatbotDemo) {
                                Text("Buka")
                            }
                        }
                    }
                }
            }
            when (state) {
                is UiState.Loading -> item { LoadingStateView("Memuat daftar chat konseli...") }
                is UiState.Error -> item { ErrorStateView(state.message) }
                is UiState.Empty -> item {
                    EmptyStateView(
                        title = "Belum ada pesan dari konseli",
                        subtitle = "Saat mahasiswa mengirim pesan konseling, ruang chat dan balasan chatbot akan muncul di sini secara real-time."
                    )
                }
                is UiState.Success -> {
                    items(state.data, key = { it.id }) { room ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenChat(room.studentId, room.studentName) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(room.studentName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = room.lastMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (room.unreadByCounselor > 0) {
                                        StatusPill(
                                            label = "${room.unreadByCounselor} baru",
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Chat,
                                        contentDescription = "Buka chat konseli",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CounselorSchedulesTab(
    state: UiState<List<CounselingSchedule>>,
    isBusy: Boolean,
    onUpdateStatus: (String, ScheduleStatus, String?) -> Unit
) {
    var selectedScheduleForNote by remember { mutableStateOf<CounselingSchedule?>(null) }
    var targetStatus by remember { mutableStateOf(ScheduleStatus.CONFIRMED) }
    var noteText by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Kelola Jadwal Konseling", style = MaterialTheme.typography.headlineSmall)
            }
            when (state) {
                is UiState.Loading -> item { LoadingStateView("Memuat jadwal konseli...") }
                is UiState.Error -> item { ErrorStateView(state.message) }
                is UiState.Empty -> item {
                    EmptyStateView(
                        title = "Belum ada pengajuan jadwal",
                        subtitle = "Permintaan jadwal sesi dari mahasiswa akan tampil di daftar ini."
                    )
                }
                is UiState.Success -> {
                    items(state.data, key = { it.id }) { schedule ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(schedule.studentName, style = MaterialTheme.typography.titleMedium)
                                    StatusPill(
                                        label = schedule.statusEnum.label,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Text(schedule.topic, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${schedule.scheduledDate} • ${schedule.timeSlot} • ${schedule.sessionMode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (schedule.statusEnum == ScheduleStatus.PENDING) {
                                        Button(
                                            onClick = {
                                                selectedScheduleForNote = schedule
                                                targetStatus = ScheduleStatus.CONFIRMED
                                                noteText = "Jadwal terkonfirmasi. Sampai jumpa di sesi!"
                                            },
                                            enabled = !isBusy,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Konfirmasi")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onUpdateStatus(schedule.id, ScheduleStatus.CANCELLED, "Mohon pilih slot waktu lain.")
                                            },
                                            enabled = !isBusy
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Tolak")
                                        }
                                    } else if (schedule.statusEnum == ScheduleStatus.CONFIRMED) {
                                        Button(
                                            onClick = {
                                                selectedScheduleForNote = schedule
                                                targetStatus = ScheduleStatus.COMPLETED
                                                noteText = "Sesi selesai dengan baik."
                                            },
                                            enabled = !isBusy,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Tandai Selesai")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedScheduleForNote?.let { sched ->
        AlertDialog(
            onDismissRequest = { selectedScheduleForNote = null },
            title = { Text("Tambahkan Catatan untuk ${sched.studentName}") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Catatan Sesi / Tautan Pertemuan") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateStatus(sched.id, targetStatus, noteText)
                    selectedScheduleForNote = null
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { selectedScheduleForNote = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun CounselorSharedWellnessTab(
    state: UiState<List<SharedWellness>>,
    isBusy: Boolean,
    onAcknowledge: (String, String) -> Unit,
    onAssignGoal: (String, String, String) -> Unit
) {
    var activeItem by remember { mutableStateOf<SharedWellness?>(null) }
    var feedbackText by remember { mutableStateOf("") }
    var goalTargetItem by remember { mutableStateOf<SharedWellness?>(null) }
    var goalTitle by remember { mutableStateOf("") }
    var goalDesc by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PrivacyShieldBanner(
                    text = "Hanya catatan pra-konseling dan mood yang secara eksplisit dibagikan oleh konseli melalui tombol Bagikan ke Konselor yang muncul di sini."
                )
            }
            when (state) {
                is UiState.Loading -> item { LoadingStateView("Memuat catatan yang dibagikan...") }
                is UiState.Error -> item { ErrorStateView(state.message) }
                is UiState.Empty -> item {
                    EmptyStateView(
                        title = "Belum ada catatan yang dibagikan",
                        subtitle = "Privasi konseli terjaga. Catatan hanya tampil di sini jika konseli memilih membagikannya."
                    )
                }
                is UiState.Success -> {
                    items(state.data, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(item.studentName, style = MaterialTheme.typography.titleMedium)
                                    StatusPill(
                                        label = if (item.shareType == "mood") "Mood" else "Pra-Konseling",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(item.summary, style = MaterialTheme.typography.bodyMedium)

                                if (!item.counselorFeedback.isNullOrBlank()) {
                                    Text(
                                        text = "Tanggapanmu: ${item.counselorFeedback}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            activeItem = item
                                            feedbackText = item.counselorFeedback ?: ""
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(if (item.counselorAcknowledged) "Ubah Tanggapan" else "Beri Tanggapan")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            goalTargetItem = item
                                            goalTitle = ""
                                            goalDesc = ""
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Beri Target")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeItem?.let { item ->
        AlertDialog(
            onDismissRequest = { activeItem = null },
            title = { Text("Tanggapan untuk ${item.studentName}") },
            text = {
                OutlinedTextField(
                    value = feedbackText,
                    onValueChange = { feedbackText = it },
                    label = { Text("Pesan Empatik / Arahan Awal") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAcknowledge(item.id, feedbackText)
                    activeItem = null
                }) { Text("Kirim") }
            },
            dismissButton = {
                TextButton(onClick = { activeItem = null }) { Text("Batal") }
            }
        )
    }

    goalTargetItem?.let { item ->
        AlertDialog(
            onDismissRequest = { goalTargetItem = null },
            title = { Text("Target Pemulihan untuk ${item.studentName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = goalTitle,
                        onValueChange = { goalTitle = it },
                        label = { Text("Judul Target") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = goalDesc,
                        onValueChange = { goalDesc = it },
                        label = { Text("Instruksi Langkah") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAssignGoal(item.studentId, goalTitle, goalDesc)
                        goalTargetItem = null
                    },
                    enabled = goalTitle.isNotBlank()
                ) { Text("Kirim Target") }
            },
            dismissButton = {
                TextButton(onClick = { goalTargetItem = null }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CounselorPublishEducationTab(
    viewModel: CounselorViewModel,
    counselorName: String,
    isBusy: Boolean
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(EducationRepository.CATEGORIES.first()) }
    var summary by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var mediaType by remember { mutableStateOf("article") }
    var durationMin by remember { mutableStateOf("5") }
    var attachedUri by remember { mutableStateOf<Uri?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            attachedUri = uri
            mediaType = "pdf"
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Publikasikan Materi Edukasi", style = MaterialTheme.typography.headlineSmall)
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Judul Artikel / Worksheet") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Kategori", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EducationRepository.CATEGORIES.forEach { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                        Text("Tipe Media", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("article", "pdf", "audio", "video").forEach { type ->
                                FilterChip(
                                    selected = mediaType == type,
                                    onClick = { mediaType = type },
                                    label = { Text(type.uppercase()) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = durationMin,
                            onValueChange = { durationMin = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Estimasi Durasi (Menit)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = summary,
                            onValueChange = { summary = it },
                            label = { Text("Ringkasan Singkat") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = content,
                            onValueChange = { content = it },
                            label = { Text("Isi Materi Lengkap") },
                            minLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (attachedUri != null) "PDF Terlampir" else "Lampirkan Worksheet PDF (Opsional)")
                        }
                        Button(
                            onClick = {
                                viewModel.publishEducationModule(
                                    context = context,
                                    title = title,
                                    category = category,
                                    summary = summary,
                                    content = content,
                                    mediaType = mediaType,
                                    attachmentUri = attachedUri,
                                    durationMinutes = durationMin.toLongOrNull() ?: 5L,
                                    authorName = counselorName,
                                    onPublished = {
                                        title = ""
                                        summary = ""
                                        content = ""
                                        attachedUri = null
                                    }
                                )
                            },
                            enabled = !isBusy && title.length >= 3 && summary.length >= 5 && content.length >= 10,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(if (isBusy) "Mempublikasikan..." else "Publikasikan ke Mahasiswa")
                        }
                    }
                }
            }
        }
    }
}
