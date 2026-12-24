package com.example.ui.tools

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PsychologyAlt
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.PrivacyShieldBanner
import com.example.ui.components.StatusPill
import com.example.ui.wellness.FocusTaskViewModel
import com.example.ui.wellness.FocusTimerTab
import com.example.ui.wellness.PreCounselingNotesTab
import com.example.ui.wellness.TaskBreakdownTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductivityToolsScreen(
    focusTaskViewModel: FocusTaskViewModel,
    studentName: String,
    initialTab: Int = 0,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    val tabs = listOf(
        "Focus Timer",
        "Task Breakdown",
        "Self-Discovery",
        "Pre-Counseling Notes",
        "Healthy Worksheet"
    )

    val actionMessage by focusTaskViewModel.actionMessage.collectAsStateWithLifecycle()
    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            onShowMessage(it)
            focusTaskViewModel.clearActionMessage()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, maxLines = 1) },
                    modifier = Modifier.testTag("tools_tab_$index")
                )
            }
        }

        when (selectedTab) {
            0 -> FocusTimerTab(viewModel = focusTaskViewModel)
            1 -> TaskBreakdownTab(viewModel = focusTaskViewModel)
            2 -> SelfDiscoveryTab(
                onCreatePreCounselingReflection = { summaryTitle, feelings, trigger ->
                    focusTaskViewModel.savePreCounselingNote(
                        title = summaryTitle,
                        feelings = feelings,
                        triggerContext = trigger,
                        questionsForCounselor = "Bagaimana langkah realistis mengurangi pemicu prokrastinasi ini?"
                    )
                    selectedTab = 3
                }
            )
            3 -> PreCounselingNotesTab(
                viewModel = focusTaskViewModel,
                studentName = studentName
            )
            4 -> HealthyLifestyleWorksheetTab()
        }
    }
}

private data class ProcrastinationTriggerProfile(
    val id: String,
    val title: String,
    val description: String,
    val strategy: String
)

private val TRIGGER_PROFILES = listOf(
    ProcrastinationTriggerProfile(
        id = "perfectionism",
        title = "Takut Salah & Perfeksionisme",
        description = "Menunda memulai karena ingin hasil langsung sempurna sejak draf pertama.",
        strategy = "Gunakan target 'Draf Awal Apa Adanya 15 Menit' di Task Breakdown tanpa mengedit kalimat."
    ),
    ProcrastinationTriggerProfile(
        id = "overwhelm",
        title = "Tugas Terasa Terlalu Besar",
        description = "Bingung harus mulai dari bagian mana sehingga otak memilih menghindar.",
        strategy = "Pecah satu bab/tugas menjadi langkah mikro berdurasi 10–20 menit lalu jalankan Focus Timer."
    ),
    ProcrastinationTriggerProfile(
        id = "exhaustion",
        title = "Kelelahan Emosional & Kurang Energi",
        description = "Tubuh lelah atau cemas sehingga sulit memusatkan perhatian.",
        strategy = "Ambil jeda napas 5 menit, lengkapi Healthy Worksheet, dan jadwalkan waktu tidur konsisten."
    ),
    ProcrastinationTriggerProfile(
        id = "distraction",
        title = "Lingkungan Penuh Distraksi Digital",
        description = "Sering terdorong membuka media sosial saat menemui bagian tugas yang membosankan.",
        strategy = "Aktifkan mode senyap dan gunakan aturan 5 menit untuk kembali ke satu blok Pomodoro."
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelfDiscoveryTab(
    onCreatePreCounselingReflection: (title: String, feelings: String, trigger: String) -> Unit
) {
    var selectedTriggerId by rememberSaveable { mutableStateOf(TRIGGER_PROFILES.first().id) }
    var energyDrainer by rememberSaveable { mutableStateOf("") }
    var smallStepPlan by rememberSaveable { mutableStateOf("") }
    var activeProfile by remember(selectedTriggerId) {
        mutableStateOf(TRIGGER_PROFILES.first { it.id == selectedTriggerId })
    }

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
                    text = "Refleksi Self-Discovery membantumu mengenali akar prokrastinasi akademik sebelum memulai tugas atau konseling."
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PsychologyAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Kenali Pemicu Penundaanmu",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Text(
                            text = "Pilih pola yang paling sering kamu rasakan saat menunda tugas kuliah:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TRIGGER_PROFILES.forEach { profile ->
                                FilterChip(
                                    selected = selectedTriggerId == profile.id,
                                    onClick = { selectedTriggerId = profile.id },
                                    label = { Text(profile.title) },
                                    modifier = Modifier.testTag("self_discovery_chip_${profile.id}")
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    label = "Pola Dominan",
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                                Text(
                                    text = activeProfile.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = activeProfile.description,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Strategi Rekomendasi: ${activeProfile.strategy}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        OutlinedTextField(
                            value = energyDrainer,
                            onValueChange = { energyDrainer = it },
                            label = { Text("Tugas atau situasi apa yang paling membuatmu menunda?") },
                            placeholder = { Text("Contoh: Revisi Bab 2 atau presentasi kelas") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = smallStepPlan,
                            onValueChange = { smallStepPlan = it },
                            label = { Text("Satu langkah 10 menit yang realistis hari ini") },
                            placeholder = { Text("Contoh: Buka file draf dan tulis 1 paragraf pengantar") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                onCreatePreCounselingReflection(
                                    "Refleksi Self-Discovery: ${activeProfile.title}",
                                    smallStepPlan.ifBlank { activeProfile.strategy },
                                    energyDrainer.ifBlank { activeProfile.description }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_self_discovery_note_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Simpan ke Catatan Pra-Konseling")
                        }
                    }
                }
            }
        }
    }
}

private data class WorksheetHabit(
    val id: String,
    val title: String,
    val benefit: String
)

private val HEALTHY_HABITS = listOf(
    WorksheetHabit("sleep", "Tidur cukup 7–8 jam semalam", "Memulihkan fungsi eksekutif otak untuk memulai tugas."),
    WorksheetHabit("hydration", "Minum minimal 6 gelas air putih", "Mencegah kelelahan kognitif saat membaca literatur kuliah."),
    WorksheetHabit("meal", "Makan bergizi tepat waktu", "Menjaga kestabilan energi dan suasana hati."),
    WorksheetHabit("movement", "Peregangan atau jalan santai 15 menit", "Menurunkan hormon stres dan ketegangan tubuh."),
    WorksheetHabit("screen_break", "Jeda layar bebas media sosial 30 menit", "Memberi ruang tenang agar pikiran tidak kewalahan.")
)

@Composable
private fun HealthyLifestyleWorksheetTab() {
    val checkedStates = remember { mutableStateMapOf<String, Boolean>() }
    var gratitudeNote by rememberSaveable { mutableStateOf("") }
    var savedReflection by rememberSaveable { mutableStateOf<String?>(null) }

    val completedCount = HEALTHY_HABITS.count { checkedStates[it.id] == true }
    val progress = completedCount.toFloat() / HEALTHY_HABITS.size.toFloat()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SelfImprovement,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Healthy Lifestyle Worksheet",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "Produktivitas sehat dimulai dari tubuh yang terawat. Centang kebiasaan baik yang sudah kamu lakukan hari ini ($completedCount/${HEALTHY_HABITS.size}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        )
                    }
                }
            }

            items(HEALTHY_HABITS.size, key = { HEALTHY_HABITS[it].id }) { idx ->
                val habit = HEALTHY_HABITS[idx]
                val isChecked = checkedStates[habit.id] == true
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { checkedStates[habit.id] = !isChecked }
                        .testTag("worksheet_habit_${habit.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isChecked) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checkedStates[habit.id] = it }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(habit.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = habit.benefit,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isChecked) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selesai",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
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
                        Text(
                            text = "Apresiasi Diri Hari Ini",
                            style = MaterialTheme.typography.titleSmall
                        )
                        OutlinedTextField(
                            value = gratitudeNote,
                            onValueChange = { gratitudeNote = it },
                            label = { Text("Satu hal kecil yang patut kamu syukuri atau apresiasi") },
                            placeholder = { Text("Contoh: Aku berhasil memulai tugas walau sempat cemas") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    savedReflection = gratitudeNote.trim()
                                    gratitudeNote = ""
                                },
                                enabled = gratitudeNote.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Simpan Refleksi")
                            }
                            OutlinedButton(
                                onClick = {
                                    checkedStates.clear()
                                    savedReflection = null
                                }
                            ) {
                                Text("Reset Hari")
                            }
                        }
                        if (!savedReflection.isNullOrBlank()) {
                            Text(
                                text = "Tercatat: \"$savedReflection\"",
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
