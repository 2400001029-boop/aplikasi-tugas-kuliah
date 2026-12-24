package com.example.ui.wellness

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.MoodEntry
import com.example.domain.model.SharedWellness
import com.example.domain.model.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.PrivacyShieldBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.MoodCalm
import com.example.ui.theme.MoodGood
import com.example.ui.theme.MoodGreat
import com.example.ui.theme.MoodLow
import com.example.ui.theme.MoodTired
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

private data class MoodOption(val level: Int, val label: String, val color: Color)

private val MOOD_OPTIONS = listOf(
    MoodOption(1, "Berat", MoodLow),
    MoodOption(2, "Lelah", MoodTired),
    MoodOption(3, "Cukup Tenang", MoodCalm),
    MoodOption(4, "Baik", MoodGood),
    MoodOption(5, "Sangat Tenang", MoodGreat)
)

private val EMOTION_TAGS = listOf(
    "Cemas", "Lelah", "Kewalahan", "Tenang", "Bersyukur", "Fokus", "Sedih", "Berharap"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoodTrackerScreen(
    viewModel: MoodTrackerViewModel,
    studentName: String,
    onShowMessage: (String) -> Unit
) {
    val moodsState by viewModel.moodsState.collectAsStateWithLifecycle()
    val sharedState by viewModel.sharedHistoryState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var selectedMood by remember { mutableStateOf(MOOD_OPTIONS[2]) }
    var selectedEmotions by remember { mutableStateOf(setOf("Tenang")) }
    var energySlider by remember { mutableFloatStateOf(3f) }
    var sleepHours by remember { mutableIntStateOf(7) }
    var journalNote by remember { mutableStateOf("") }
    var pendingShareMood by remember { mutableStateOf<MoodEntry?>(null) }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            onShowMessage(it)
            viewModel.clearActionMessage()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                PrivacyShieldBanner(
                    text = "Mood & jurnal harianmu bersifat 100% privat dan hanya bisa diakses oleh akunmu, kecuali jika kamu menekan tombol Bagikan ke Konselor."
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Bagaimana suasana hatimu saat ini?",
                            style = MaterialTheme.typography.titleMedium
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MOOD_OPTIONS.forEach { option ->
                                val selected = selectedMood.level == option.level
                                Surface(
                                    onClick = { selectedMood = option },
                                    shape = MaterialTheme.shapes.small,
                                    color = if (selected) option.color.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) option.color else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.testTag("mood_option_${option.level}")
                                ) {
                                    Text(
                                        text = "${option.level}. ${option.label}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        Text("Emosi yang terasa (maks. 6)", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EMOTION_TAGS.forEach { tag ->
                                val isSelected = tag in selectedEmotions
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedEmotions = if (isSelected) {
                                            selectedEmotions - tag
                                        } else if (selectedEmotions.size < 6) {
                                            selectedEmotions + tag
                                        } else selectedEmotions
                                    },
                                    label = { Text(tag) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tingkat Energi: ${energySlider.roundToInt()}/5",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "Tidur: $sleepHours jam",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        Slider(
                            value = energySlider,
                            onValueChange = { energySlider = it },
                            valueRange = 1f..5f,
                            steps = 3
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Durasi Tidur Semalam:", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { if (sleepHours > 0) sleepHours-- }) { Text("-") }
                            Text("$sleepHours jam", style = MaterialTheme.typography.titleSmall)
                            OutlinedButton(onClick = { if (sleepHours < 16) sleepHours++ }) { Text("+") }
                        }

                        OutlinedTextField(
                            value = journalNote,
                            onValueChange = { journalNote = it },
                            label = { Text("Catatan Refleksi Pribadi (Opsional)") },
                            placeholder = { Text("Apa yang memengaruhi perasaanmu hari ini?") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mood_journal_input")
                        )

                        Button(
                            onClick = {
                                viewModel.saveMood(
                                    moodLevel = selectedMood.level,
                                    moodLabel = selectedMood.label,
                                    emotions = selectedEmotions.toList(),
                                    journalNote = journalNote,
                                    energyLevel = energySlider.roundToInt(),
                                    sleepHours = sleepHours,
                                    onSaved = { journalNote = "" }
                                )
                            },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_mood_button")
                        ) {
                            Text(if (isSaving) "Menyimpan..." else "Simpan Mood Privat")
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Riwayat Mood Pribadi",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            when (val state = moodsState) {
                is UiState.Loading -> item { LoadingStateView("Memuat riwayat mood...") }
                is UiState.Error -> item { ErrorStateView(state.message) }
                is UiState.Empty -> item {
                    EmptyStateView(
                        title = "Belum ada catatan mood",
                        subtitle = "Catat perasaan pertamamu di atas untuk mulai memantau pola emosimu."
                    )
                }
                is UiState.Success -> {
                    items(state.data, key = { it.id }) { entry ->
                        MoodEntryCard(
                            entry = entry,
                            onShareClick = { pendingShareMood = entry }
                        )
                    }
                }
            }

            if (sharedState is UiState.Success) {
                val sharedList = (sharedState as UiState.Success<List<SharedWellness>>).data
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tanggapan Konselor pada Catatan Dibagikan",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(sharedList, key = { "shared_${it.id}" }) { shared ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(shared.title, style = MaterialTheme.typography.titleSmall)
                                StatusPill(
                                    label = if (shared.counselorAcknowledged) "Dibaca Konselor" else "Terkirim",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (!shared.counselorFeedback.isNullOrBlank()) {
                                Text(
                                    text = "Konselor: ${shared.counselorFeedback}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingShareMood?.let { moodToShare ->
        AlertDialog(
            onDismissRequest = { pendingShareMood = null },
            title = { Text("Bagikan Catatan Mood ke Konselor?") },
            text = {
                Text(
                    "Secara default catatan mood hanya bisa dilihat olehmu. Jika kamu melanjutkan, salinan ringkasan mood (${moodToShare.moodLabel}) dan catatan ini akan dikirim ke Konselor untuk mendukung sesi konselingmu."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.shareMoodToCounselor(moodToShare, studentName)
                        pendingShareMood = null
                    },
                    modifier = Modifier.testTag("confirm_share_mood_button")
                ) {
                    Text(stringResource(R.string.action_share_to_counselor))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingShareMood = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun MoodEntryCard(
    entry: MoodEntry,
    onShareClick: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID")) }
    val dateStr = entry.createdAt?.toDate()?.let { formatter.format(it) } ?: "Baru saja"
    val moodColor = MOOD_OPTIONS.firstOrNull { it.level.toLong() == entry.moodLevel }?.color ?: MoodCalm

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
                StatusPill(
                    label = "${entry.moodLabel} (${entry.moodLevel}/5)",
                    containerColor = moodColor.copy(alpha = 0.2f),
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (entry.emotions.isNotEmpty()) {
                Text(
                    text = "Emosi: ${entry.emotions.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = "Energi ${entry.energyLevel}/5 • Tidur ${entry.sleepHours} jam",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (entry.journalNote.isNotBlank()) {
                Text(
                    text = entry.journalNote,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (entry.sharedToCounselor) {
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
                        text = "Sudah dibagikan ke Konselor",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onShareClick,
                    modifier = Modifier.testTag("share_mood_button_${entry.id}")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_share_to_counselor))
                }
            }
        }
    }
}
