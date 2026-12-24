package com.example.ui.wellness

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.dao.TaskWithSubTasks
import com.example.data.local.entity.PreCounselingNoteEntity
import com.example.domain.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.PrivacyShieldBanner
import com.example.ui.components.StatusPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WellnessHubScreen(
    moodViewModel: MoodTrackerViewModel,
    focusTaskViewModel: FocusTaskViewModel,
    studentName: String,
    initialTab: Int = 0,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    val tabs = listOf("Mood", "Fokus", "Tugas", "Catatan")

    val focusActionMessage by focusTaskViewModel.actionMessage.collectAsStateWithLifecycle()
    LaunchedEffect(focusActionMessage) {
        focusActionMessage?.let {
            onShowMessage(it)
            focusTaskViewModel.clearActionMessage()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, maxLines = 1) },
                    modifier = Modifier.testTag("wellness_tab_$index")
                )
            }
        }

        when (selectedTab) {
            0 -> MoodTrackerScreen(
                viewModel = moodViewModel,
                studentName = studentName,
                onShowMessage = onShowMessage
            )
            1 -> FocusTimerTab(viewModel = focusTaskViewModel)
            2 -> TaskBreakdownTab(viewModel = focusTaskViewModel)
            3 -> PreCounselingNotesTab(
                viewModel = focusTaskViewModel,
                studentName = studentName
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTimerTab(viewModel: FocusTaskViewModel) {
    val timer by viewModel.timerState.collectAsStateWithLifecycle()
    val sessions by viewModel.focusSessions.collectAsStateWithLifecycle()

    val minutes = timer.remainingSeconds / 60
    val seconds = timer.remainingSeconds % 60
    val timeText = String.format(Locale.US, "%02d:%02d", minutes, seconds)
    val progress = if (timer.totalSeconds > 0) {
        timer.remainingSeconds.toFloat() / timer.totalSeconds.toFloat()
    } else 1f

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = MaterialTheme.colorScheme.primary
    val dateFmt = remember { SimpleDateFormat("dd MMM • HH:mm", Locale("id", "ID")) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                PrivacyShieldBanner(
                    text = "Focus Timer berjalan sepenuhnya offline di perangkat menggunakan Room Database."
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FocusTimerMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = timer.selectedMode == mode,
                                    onClick = { viewModel.selectTimerMode(mode) },
                                    label = { Text("${mode.label} (${mode.minutes}m)") }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier.size(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke
                                )
                                drawArc(
                                    color = activeColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * progress,
                                    useCenter = false,
                                    style = stroke
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = timer.selectedMode.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = timer.sessionLabel,
                            onValueChange = { viewModel.updateSessionLabel(it) },
                            label = { Text("Fokus saat ini") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.toggleTimer() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("focus_timer_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (timer.running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (timer.running) "Jeda" else "Mulai")
                            }
                            OutlinedButton(
                                onClick = { viewModel.resetTimer() },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Reset timer")
                            }
                            OutlinedButton(
                                onClick = { viewModel.completeSessionEarly() },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("focus_timer_save_button")
                            ) {
                                Text("Catat")
                            }
                        }
                    }
                }
            }

            item {
                Text("Riwayat Sesi Fokus (Offline)", style = MaterialTheme.typography.titleMedium)
            }

            if (sessions.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "Belum ada sesi fokus tercatat",
                        subtitle = "Selesaikan satu sesi Pomodoro atau Napas Sadar untuk melihat progres fokusmu."
                    )
                }
            } else {
                items(sessions, key = { it.id }) { session ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(session.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${session.mode} • ${session.durationMinutes} menit • ${dateFmt.format(Date(session.completedAt))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.deleteFocusSession(session.id) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus sesi")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskBreakdownTab(viewModel: FocusTaskViewModel) {
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Task Breakdown", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Pecah tugas akademik besar menjadi langkah kecil yang mudah dimulai (tersimpan offline).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("add_task_breakdown_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pecah Tugas")
                    }
                }
            }

            when (val state = tasksState) {
                is UiState.Loading -> item { LoadingStateView("Memuat daftar tugas...") }
                is UiState.Error -> Unit
                is UiState.Empty -> item {
                    EmptyStateView(
                        title = "Belum ada pemecahan tugas",
                        subtitle = "Pecah skripsi, makalah, atau persiapan UTS menjadi langkah 15 menit agar terasa lebih ringan.",
                        actionLabel = "Buat Task Breakdown",
                        onAction = { showCreateDialog = true }
                    )
                }
                is UiState.Success -> {
                    items(state.data, key = { it.task.id }) { item ->
                        TaskBreakdownCard(
                            item = item,
                            onToggleSubTask = { subId, done ->
                                viewModel.toggleSubTask(item, subId, done)
                            },
                            onDelete = { viewModel.deleteTask(item.task.id) }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateTaskBreakdownDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, cat, due, steps ->
                viewModel.createTaskBreakdown(title, cat, due, steps)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun TaskBreakdownCard(
    item: TaskWithSubTasks,
    onToggleSubTask: (Long, Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val total = item.subTasks.size.coerceAtLeast(1)
    val doneCount = item.subTasks.count { it.done }
    val pct = doneCount.toFloat() / total.toFloat()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.task.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${item.task.category} • Target: ${item.task.dueDateLabel} ($doneCount/$total langkah)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus tugas")
                }
            }

            LinearProgressIndicator(
                progress = { pct },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            )

            item.subTasks.forEach { sub ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = sub.done,
                        onCheckedChange = { onToggleSubTask(sub.id, it) }
                    )
                    Text(
                        text = "${sub.title} (${sub.estimatedMinutes}m)",
                        style = MaterialTheme.typography.bodyMedium,
                        textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (sub.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateTaskBreakdownDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, List<Pair<String, Int>>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Skripsi / Kuliah") }
    var dueDate by remember { mutableStateOf("Minggu Ini") }
    val steps = remember {
        mutableStateListOf(
            "Baca ulang instruksi & buat kerangka (15m)" to 15,
            "Kumpulkan 3 referensi utama (20m)" to 20,
            "Tulis draf awal tanpa mengedit (25m)" to 25
        )
    }
    var newStepText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pecah Tugas Besar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Tugas Besar") },
                    placeholder = { Text("Contoh: Bab 2 Tinjauan Pustaka") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("Target Waktu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Langkah Kecil:", style = MaterialTheme.typography.labelLarge)
                steps.forEachIndexed { idx, pair ->
                    Text(
                        text = "${idx + 1}. ${pair.first}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = newStepText,
                        onValueChange = { newStepText = it },
                        label = { Text("Tambah langkah") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            if (newStepText.isNotBlank()) {
                                steps.add(newStepText.trim() to 15)
                                newStepText = ""
                            }
                        }
                    ) { Text("+") }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, category, dueDate, steps.toList()) },
                enabled = title.isNotBlank() && steps.isNotEmpty()
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun PreCounselingNotesTab(
    viewModel: FocusTaskViewModel,
    studentName: String
) {
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingShareNote by remember { mutableStateOf<PreCounselingNoteEntity?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                PrivacyShieldBanner(
                    text = "Catatan Pra-Konseling disimpan 100% privat secara lokal di Room Database. Konselor tidak dapat melihatnya kecuali kamu menekan Bagikan ke Konselor."
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Catatan Pra-Konseling", style = MaterialTheme.typography.headlineSmall)
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("add_precounseling_note_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tulis Catatan")
                    }
                }
            }

            when (val state = notesState) {
                is UiState.Loading -> item { LoadingStateView("Memuat catatan pra-konseling...") }
                is UiState.Error -> Unit
                is UiState.Empty -> item {
                    EmptyStateView(
                        title = "Belum ada catatan pra-konseling",
                        subtitle = "Tuliskan poin pikiran, pemicu stres, atau pertanyaan yang ingin kamu bahas sebelum sesi dimulai.",
                        actionLabel = "Buat Catatan Pribadi",
                        onAction = { showCreateDialog = true }
                    )
                }
                is UiState.Success -> {
                    items(state.data, key = { it.id }) { note ->
                        PreCounselingNoteCard(
                            note = note,
                            onShareClick = { pendingShareNote = note },
                            onDelete = { viewModel.deleteNote(note.id) }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePreCounselingNoteDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, feelings, trigger, questions ->
                viewModel.savePreCounselingNote(title, feelings, trigger, questions)
                showCreateDialog = false
            }
        )
    }

    pendingShareNote?.let { note ->
        AlertDialog(
            onDismissRequest = { pendingShareNote = null },
            title = { Text("Bagikan Catatan ke Konselor?") },
            text = {
                Text(
                    "Catatan '${note.title}' saat ini tersimpan privat di perangkatmu. Jika kamu menekan Bagikan ke Konselor, ringkasan catatan ini akan dikirim ke ruang konseling agar konselor lebih siap membantumu."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.shareNoteWithCounselor(note, studentName)
                        pendingShareNote = null
                    },
                    modifier = Modifier.testTag("confirm_share_note_button")
                ) {
                    Text(stringResource(R.string.action_share_to_counselor))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingShareNote = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun PreCounselingNoteCard(
    note: PreCounselingNoteEntity,
    onShareClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    label = if (note.sharedWithCounselor) "Dibagikan" else "Privat (Lokal)",
                    containerColor = if (note.sharedWithCounselor) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            }

            if (note.feelings.isNotBlank()) {
                Text("Perasaan: ${note.feelings}", style = MaterialTheme.typography.bodyMedium)
            }
            if (note.triggerContext.isNotBlank()) {
                Text(
                    text = "Konteks/Pemicu: ${note.triggerContext}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (note.questionsForCounselor.isNotBlank()) {
                Text(
                    text = "Pertanyaan untuk Konselor: ${note.questionsForCounselor}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!note.sharedWithCounselor) {
                    OutlinedButton(
                        onClick = onShareClick,
                        modifier = Modifier.testTag("share_note_button_${note.id}")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_share_to_counselor))
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Terkirim ke Konselor",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus catatan")
                }
            }
        }
    }
}

@Composable
private fun CreatePreCounselingNoteDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var feelings by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("") }
    var questions by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catatan Pra-Konseling Pribadi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Topik Catatan") },
                    placeholder = { Text("Contoh: Persiapan sesi Jumat") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feelings,
                    onValueChange = { feelings = it },
                    label = { Text("Apa yang kamu rasakan?") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = trigger,
                    onValueChange = { trigger = it },
                    label = { Text("Pemicu atau Situasi") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = questions,
                    onValueChange = { questions = it },
                    label = { Text("Pertanyaan untuk Konselor") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, feelings, trigger, questions) },
                enabled = title.isNotBlank() || feelings.isNotBlank()
            ) { Text("Simpan Privat") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
