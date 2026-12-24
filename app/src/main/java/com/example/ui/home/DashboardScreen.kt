package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.ProgressItem
import com.example.domain.model.ScheduleStatus
import com.example.domain.model.UiState
import com.example.domain.util.Constants
import com.example.domain.util.UserRole
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ErrorStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.StatusPill
import com.example.ui.components.WhatsAppCounselorButton
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    viewModel: HomeViewModel,
    userRole: UserRole,
    onNavigateToKonseling: () -> Unit,
    onNavigateToFocusTimer: () -> Unit,
    onOpenMoodTracker: () -> Unit,
    onOpenEducation: () -> Unit,
    onNavigateToSchedule: () -> Unit,
    onSignOut: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val counselor by viewModel.primaryCounselor.collectAsStateWithLifecycle()
    val upcomingSchedule by viewModel.upcomingSchedule.collectAsStateWithLifecycle()
    val recentMood by viewModel.recentMood.collectAsStateWithLifecycle()
    val progressState by viewModel.progressState.collectAsStateWithLifecycle()
    val totalFocusMinutes by viewModel.totalFocusMinutes.collectAsStateWithLifecycle()
    val completedSteps by viewModel.completedTaskStepCount.collectAsStateWithLifecycle()
    val challenges by viewModel.selfCareChallenges.collectAsStateWithLifecycle()
    val activeChatRoomsCount by viewModel.activeChatRoomsCount.collectAsStateWithLifecycle()
    val pendingSchedulesCount by viewModel.pendingSchedulesCount.collectAsStateWithLifecycle()
    val sharedWellnessCount by viewModel.sharedWellnessCount.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var showProfileDialog by remember { mutableStateOf(false) }
    var showAddGoalDialog by remember { mutableStateOf(false) }
    var showSelfCareDialog by remember { mutableStateOf(false) }

    val completedChallengeCount = challenges.count { it.completed }
    val isCounselor = userRole == UserRole.KONSELOR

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
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val firstName = if (isCounselor) {
                            Constants.COUNSELOR_NAME
                        } else {
                            userProfile?.displayName?.substringBefore(" ") ?: "Teman"
                        }
                        Text(
                            text = "Halo, $firstName",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = if (isCounselor) {
                                "${Constants.COUNSELOR_FULL_TITLE} • Aktif"
                            } else {
                                userProfile?.faculty?.takeIf { it.isNotBlank() }
                                    ?: "Mahasiswa • Anti-Prokrastinasi Akademik"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { showProfileDialog = true },
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Ubah profil"
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.action_sign_out)
                            )
                        }
                    }
                }
            }

            if (isCounselor) {
                item {
                    CounselorOverviewCard(
                        activeChats = activeChatRoomsCount,
                        pendingSchedules = pendingSchedulesCount,
                        sharedNotes = sharedWellnessCount,
                        onOpenChats = onNavigateToKonseling,
                        onOpenSchedules = onNavigateToSchedule,
                        onOpenEducation = onOpenEducation
                    )
                }
            } else {
                item {
                    AntiProcrastinationHeroCard(
                        totalFocusMinutes = totalFocusMinutes,
                        completedSteps = completedSteps,
                        completedChallenges = completedChallengeCount,
                        totalChallenges = challenges.size,
                        recentMoodLabel = recentMood?.moodLabel
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            icon = Icons.Filled.Timer,
                            title = "Focus Timer",
                            subtitle = "Pomodoro anti-tunda",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            onClick = onNavigateToFocusTimer,
                            testTag = "dashboard_focus_shortcut",
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            icon = Icons.Filled.Favorite,
                            title = "Mood Tracker",
                            subtitle = recentMood?.moodLabel ?: "Check-in harian",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = onOpenMoodTracker,
                            testTag = "dashboard_mood_shortcut",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickActionTile(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "Edukasi Kuliah",
                            subtitle = "Atasi prokrastinasi",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            onClick = onOpenEducation,
                            testTag = "dashboard_education_shortcut",
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionTile(
                            icon = Icons.Filled.Spa,
                            title = "Self-Care Challenge",
                            subtitle = "$completedChallengeCount/${challenges.size} selesai hari ini",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            onClick = { showSelfCareDialog = true },
                            testTag = "dashboard_selfcare_shortcut",
                            modifier = Modifier.weight(1f)
                        )
                    }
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
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = R.drawable.img_counselor_avatar,
                                    contentDescription = stringResource(R.string.cd_counselor_avatar),
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = counselor.displayName.ifBlank { Constants.COUNSELOR_NAME },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = counselor.title.ifBlank { Constants.COUNSELOR_FULL_TITLE },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = counselor.specialization.ifBlank { Constants.COUNSELOR_SPECIALIZATION },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onNavigateToKonseling,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_open_chat_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Chat,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Chat Sekarang")
                                }
                                WhatsAppCounselorButton(
                                    label = "WhatsApp",
                                    outlined = true,
                                    testTag = "dashboard_whatsapp_button",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                upcomingSchedule?.let { schedule ->
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onNavigateToSchedule),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Sesi Konseling Berikutnya",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    StatusPill(
                                        label = schedule.statusEnum.label,
                                        containerColor = if (schedule.statusEnum == ScheduleStatus.CONFIRMED) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        },
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = schedule.topic,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${schedule.scheduledDate} • ${schedule.timeSlot} (${schedule.sessionMode})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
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
                                text = "Progres Anti-Prokrastinasi",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        OutlinedButton(
                            onClick = { showAddGoalDialog = true },
                            modifier = Modifier.testTag("add_progress_goal_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tambah")
                        }
                    }
                }

                when (val state = progressState) {
                    is UiState.Loading -> item { LoadingStateView("Memuat progres anti-prokrastinasi...") }
                    is UiState.Error -> item { ErrorStateView(state.message) }
                    is UiState.Empty -> item {
                        EmptyStateView(
                            title = "Belum ada target anti-prokrastinasi",
                            subtitle = "Buat langkah kecil seperti menyicil bab skripsi 15 menit per hari atau tidur teratur.",
                            actionLabel = "Buat Target Pertama",
                            onAction = { showAddGoalDialog = true }
                        )
                    }
                    is UiState.Success -> {
                        items(state.data.size, key = { idx -> state.data[idx].id }) { idx ->
                            val item = state.data[idx]
                            ProgressItemCard(
                                item = item,
                                onProgressChange = { newPct -> viewModel.updateProgress(item.id, newPct) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        ProfileEditDialog(
            initialName = userProfile?.displayName ?: "",
            initialFaculty = userProfile?.faculty ?: "",
            initialNim = userProfile?.campusNim ?: "",
            onDismiss = { showProfileDialog = false },
            onSave = { name, faculty, nim ->
                viewModel.updateProfile(name, faculty, nim)
                showProfileDialog = false
            }
        )
    }

    if (showAddGoalDialog) {
        AddProgressGoalDialog(
            onDismiss = { showAddGoalDialog = false },
            onAdd = { title, desc, cat ->
                viewModel.addSelfProgressGoal(title, desc, cat)
                showAddGoalDialog = false
            }
        )
    }

    if (showSelfCareDialog) {
        SelfCareChallengeDialog(
            challenges = challenges,
            onToggle = { viewModel.toggleSelfCareChallenge(it) },
            onDismiss = { showSelfCareDialog = false }
        )
    }
}

@Composable
private fun CounselorOverviewCard(
    activeChats: Int,
    pendingSchedules: Int,
    sharedNotes: Int,
    onOpenChats: () -> Unit,
    onOpenSchedules: () -> Unit,
    onOpenEducation: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Panel Ringkasan Konselor",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = "Pantau percakapan mahasiswa, permintaan jadwal baru, serta catatan mood atau pra-konseling yang dibagikan secara sukarela.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricPillCard(
                        value = activeChats.toString(),
                        label = "Room Chat",
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillCard(
                        value = pendingSchedules.toString(),
                        label = "Jadwal Baru",
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillCard(
                        value = sharedNotes.toString(),
                        label = "Dibagikan",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionTile(
                icon = Icons.AutoMirrored.Filled.Chat,
                title = "Daftar Chat Konseli",
                subtitle = "$activeChats percakapan aktif",
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                onClick = onOpenChats,
                testTag = "counselor_quick_chats",
                modifier = Modifier.weight(1f)
            )
            QuickActionTile(
                icon = Icons.Filled.CalendarMonth,
                title = "Kelola Jadwal",
                subtitle = "$pendingSchedules menunggu konfirmasi",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                onClick = onOpenSchedules,
                testTag = "counselor_quick_schedules",
                modifier = Modifier.weight(1f)
            )
        }

        QuickActionTile(
            icon = Icons.AutoMirrored.Filled.MenuBook,
            title = "Publikasi Materi Edukasi & Worksheet",
            subtitle = "Tambah artikel, audio meditasi, atau panduan anti-prokrastinasi",
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            onClick = onOpenEducation,
            testTag = "counselor_quick_education",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun MetricPillCard(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AntiProcrastinationHeroCard(
    totalFocusMinutes: Int,
    completedSteps: Int,
    completedChallenges: Int,
    totalChallenges: Int,
    recentMoodLabel: String?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_hero_banner,
                contentDescription = stringResource(R.string.cd_hero_banner),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.10f),
                                Color.Black.copy(alpha = 0.65f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Progres Anti-Prokrastinasi",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Text(
                    text = "$totalFocusMinutes mnt fokus • $completedSteps langkah tugas selesai • $completedChallenges/$totalChallenges self-care",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.94f)
                )
                if (!recentMoodLabel.isNullOrBlank()) {
                    Text(
                        text = "Suasana hati terakhir: $recentMoodLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = containerColor.copy(alpha = 0.72f),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProgressItemCard(
    item: ProgressItem,
    onProgressChange: (Int) -> Unit
) {
    var sliderVal by remember(item.id, item.progressPercent) {
        mutableFloatStateOf(item.progressPercent.toFloat())
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    label = if (item.assignedByCounselor) "Arahan ${Constants.COUNSELOR_NAME}" else item.category,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LinearProgressIndicator(
                progress = { (sliderVal / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Slider(
                    value = sliderVal,
                    onValueChange = { sliderVal = it },
                    onValueChangeFinished = { onProgressChange(sliderVal.roundToInt()) },
                    valueRange = 0f..100f,
                    steps = 9,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${sliderVal.roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun SelfCareChallengeDialog(
    challenges: List<SelfCareChallenge>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Self-Care Challenge Hari Ini") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Langkah kecil merawat energi fisik dan mental agar lebih mudah memulai tugas kuliah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                challenges.forEach { challenge ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (challenge.completed) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(challenge.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = challenge.completed,
                                onCheckedChange = { onToggle(challenge.id) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${challenge.title} (${challenge.durationLabel})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = challenge.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (challenge.completed) {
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
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Selesai") }
        }
    )
}

@Composable
private fun ProfileEditDialog(
    initialName: String,
    initialFaculty: String,
    initialNim: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var faculty by remember { mutableStateOf(initialFaculty) }
    var nim by remember { mutableStateOf(initialNim) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Profil Pengguna") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Lengkap") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = faculty,
                    onValueChange = { faculty = it },
                    label = { Text("Fakultas / Program Studi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nim,
                    onValueChange = { nim = it },
                    label = { Text("NIM (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, faculty, nim) }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun AddProgressGoalDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Anti-Prokrastinasi") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Target Anti-Prokrastinasi Baru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Target") },
                    placeholder = { Text("Contoh: Cicil Bab 2 selama 20 menit") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Langkah Singkat") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(title, description, category) },
                enabled = title.isNotBlank()
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
