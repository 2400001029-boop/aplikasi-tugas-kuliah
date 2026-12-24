package com.example.ui.schedule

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.CounselingSchedule
import com.example.domain.model.ScheduleStatus
import com.example.domain.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.StatusPill
import com.example.ui.components.WhatsAppCounselorButton
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ScheduleScreen(
    viewModel: ScheduleViewModel,
    studentName: String,
    counselorName: String,
    onShowMessage: (String) -> Unit
) {
    val schedulesState by viewModel.schedulesState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            onShowMessage(it)
            viewModel.clearActionMessage()
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_schedule_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Ajukan jadwal konseling")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Penjadwalan Konseling",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Ajukan sesi konsultasi privat bersama $counselorName atau hubungi cepat via WhatsApp.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    WhatsAppCounselorButton(
                        label = "Tanya Ketersediaan via WhatsApp",
                        outlined = true,
                        testTag = "schedule_whatsapp_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                when (val state = schedulesState) {
                    is UiState.Loading -> item { LoadingStateView("Memuat jadwal konseling...") }
                    is UiState.Error -> item { ErrorStateView(state.message) }
                    is UiState.Empty -> item {
                        EmptyStateView(
                            title = "Belum ada jadwal sesi konseling",
                            subtitle = "Ketuk tombol + di kanan bawah untuk mengajukan sesi konsultasi sesuai waktu luangmu.",
                            actionLabel = "Ajukan Jadwal Sekarang",
                            onAction = { showCreateDialog = true }
                        )
                    }
                    is UiState.Success -> {
                        items(state.data, key = { it.id }) { item ->
                            ScheduleCard(
                                item = item,
                                onCancel = { viewModel.cancelSchedule(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        BookScheduleDialog(
            isSubmitting = isSubmitting,
            onDismiss = { showCreateDialog = false },
            onSubmit = { topic, mode, date, time ->
                viewModel.bookSchedule(
                    studentName = studentName,
                    counselorName = counselorName,
                    topic = topic,
                    sessionMode = mode,
                    scheduledDate = date,
                    timeSlot = time,
                    onSuccess = { showCreateDialog = false }
                )
            }
        )
    }
}

@Composable
private fun ScheduleCard(
    item: CounselingSchedule,
    onCancel: () -> Unit
) {
    val (bgColor, fgColor) = when (item.statusEnum) {
        ScheduleStatus.CONFIRMED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        ScheduleStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        ScheduleStatus.COMPLETED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        ScheduleStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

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
                StatusPill(
                    label = item.statusEnum.label,
                    containerColor = bgColor,
                    contentColor = fgColor
                )
                Text(
                    text = item.sessionMode,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = item.topic,
                style = MaterialTheme.typography.titleMedium
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.height(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = item.scheduledDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        modifier = Modifier.height(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = item.timeSlot,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!item.counselorNote.isNullOrBlank()) {
                Text(
                    text = "Catatan Konselor: ${item.counselorNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (item.statusEnum == ScheduleStatus.PENDING || item.statusEnum == ScheduleStatus.CONFIRMED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Batalkan")
                    }
                    WhatsAppCounselorButton(
                        label = "WhatsApp",
                        prefillMessage = "Halo Kak ${com.example.domain.util.Constants.COUNSELOR_NAME}, saya ingin konfirmasi jadwal konseling topik '${item.topic}' pada ${item.scheduledDate} ${item.timeSlot}.",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookScheduleDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String) -> Unit
) {
    val upcomingDates = remember {
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
        (1..5).map { offset ->
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }.let { fmt.format(it.time) }
        }
    }
    val timeSlots = listOf("09:00 WIB", "11:00 WIB", "13:30 WIB", "15:30 WIB")
    val modes = listOf("Chat", "Video Call", "Tatap Muka")

    var topic by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(modes.first()) }
    var selectedDate by remember { mutableStateOf(upcomingDates.first()) }
    var selectedTime by remember { mutableStateOf(timeSlots.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajukan Sesi Konseling") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("Topik atau Keluhan Utama") },
                    placeholder = { Text("Contoh: Kecemasan menjelang seminar proposal") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_topic_input")
                )

                Text("Mode Konseling", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    modes.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode) }
                        )
                    }
                }

                Text("Pilih Tanggal", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    upcomingDates.forEach { date ->
                        FilterChip(
                            selected = selectedDate == date,
                            onClick = { selectedDate = date },
                            label = { Text(date) }
                        )
                    }
                }

                Text("Pilih Jam", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    timeSlots.forEach { slot ->
                        FilterChip(
                            selected = selectedTime == slot,
                            onClick = { selectedTime = slot },
                            label = { Text(slot) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(topic, selectedMode, selectedDate, selectedTime) },
                enabled = !isSubmitting && topic.trim().length >= 3,
                modifier = Modifier.testTag("submit_schedule_button")
            ) {
                Text(if (isSubmitting) "Mengirim..." else "Ajukan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
