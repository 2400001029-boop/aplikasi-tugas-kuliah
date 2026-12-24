package com.example.ui.relaxation

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.domain.model.EducationModule
import com.example.domain.model.UiState
import com.example.domain.util.Constants
import com.example.domain.util.UserRole
import com.example.domain.util.WhatsAppNavigator
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LoadingStateView
import com.example.ui.components.PrivacyShieldBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.WhatsAppCounselorButton
import com.example.ui.counselor.CounselorDashboardScreen
import com.example.ui.counselor.CounselorViewModel
import com.example.ui.education.EducationViewModel
import com.example.ui.schedule.ScheduleScreen
import com.example.ui.schedule.ScheduleViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelaxationScheduleScreen(
    userRole: UserRole,
    scheduleViewModel: ScheduleViewModel,
    educationViewModel: EducationViewModel,
    counselorViewModel: CounselorViewModel?,
    studentName: String,
    counselorName: String,
    initialTab: Int = 0,
    onOpenStudentChat: (String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    val tabs = listOf(
        "Jadwal",
        "Audio & Video",
        "Ruang Curhat",
        "Konselor & Darurat"
    )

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
                    modifier = Modifier.testTag("relax_tab_$index")
                )
            }
        }

        when (selectedTab) {
            0 -> {
                if (userRole == UserRole.KONSELOR && counselorViewModel != null) {
                    CounselorDashboardScreen(
                        viewModel = counselorViewModel,
                        counselorName = counselorName,
                        onOpenStudentChat = onOpenStudentChat,
                        onShowMessage = onShowMessage,
                        initialTab = 1
                    )
                } else {
                    ScheduleScreen(
                        viewModel = scheduleViewModel,
                        studentName = studentName,
                        counselorName = counselorName,
                        onShowMessage = onShowMessage
                    )
                }
            }
            1 -> MediaRelaxationTab(
                educationViewModel = educationViewModel,
                onShowMessage = onShowMessage
            )
            2 -> EphemeralVentSpaceTab(onShowMessage = onShowMessage)
            3 -> CounselorProfileAndEmergencyTab(
                counselorName = counselorName
            )
        }
    }
}

@Composable
private fun MediaRelaxationTab(
    educationViewModel: EducationViewModel,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val modulesState by educationViewModel.modulesState.collectAsStateWithLifecycle()

    // Guided 4-7-8 breathing exercise (always works offline)
    var breathingRunning by remember { mutableStateOf(false) }
    var breathPhase by remember { mutableStateOf("Tarik Napas") }
    var breathSeconds by remember { mutableIntStateOf(4) }

    LaunchedEffect(breathingRunning) {
        if (breathingRunning) {
            val sequence = listOf(
                "Tarik Napas Perlahan" to 4,
                "Tahan Sejenak" to 7,
                "Hembuskan Tenang" to 8
            )
            while (breathingRunning) {
                for ((label, duration) in sequence) {
                    if (!breathingRunning) break
                    breathPhase = label
                    for (sec in duration downTo 1) {
                        if (!breathingRunning) break
                        breathSeconds = sec
                        delay(1000L)
                    }
                }
            }
        } else {
            breathPhase = "Siap Relaksasi 4-7-8"
            breathSeconds = 4
        }
    }

    // Media3 ExoPlayer instance for Audio Meditasi & Video Edukasi URLs
    var activeModule by remember { mutableStateOf<EducationModule?>(null) }
    var isPlayingMedia by remember { mutableStateOf(false) }
    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                isPlayingMedia = isPlaying
            }

            override fun onPlayerError(error: PlaybackException) {
                isPlayingMedia = false
                onShowMessage("Media tidak dapat diputar saat ini. Periksa koneksi internetmu.")
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    fun playMediaModule(module: EducationModule) {
        val url = module.mediaUrl
        if (url.isNullOrBlank()) {
            onShowMessage("Memandu sesi teks & napas: '${module.title}'")
            activeModule = module
            return
        }
        activeModule = module
        exoPlayer.setMediaItem(MediaItem.fromUri(url))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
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
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                text = "Latihan Napas 4-7-8 (Offline)",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = if (breathingRunning) {
                                "$breathPhase • $breathSeconds detik"
                            } else {
                                "Turunkan kecemasan akademik dalam 2 menit sebelum mulai belajar."
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Button(
                            onClick = { breathingRunning = !breathingRunning },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("breathing_478_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (breathingRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (breathingRunning) "Hentikan Latihan" else "Mulai Napas 4-7-8")
                        }
                    }
                }
            }

            activeModule?.let { module ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Pemutar Media3: ${module.title}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (!module.mediaUrl.isNullOrBlank() && module.mediaType == "video") {
                                AndroidView(
                                    factory = { ctx ->
                                        PlayerView(ctx).apply {
                                            player = exoPlayer
                                            useController = true
                                        }
                                    },
                                    update = { it.player = exoPlayer },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(MaterialTheme.shapes.medium)
                                )
                            } else if (!module.mediaUrl.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            if (isPlayingMedia) exoPlayer.pause() else exoPlayer.play()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingMedia) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = null
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isPlayingMedia) "Jeda Audio" else "Putar Audio")
                                    }
                                    OutlinedButton(onClick = {
                                        exoPlayer.stop()
                                        activeModule = null
                                    }) {
                                        Text("Tutup")
                                    }
                                }
                            } else {
                                Text(
                                    text = module.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(onClick = { activeModule = null }) {
                                    Text("Tutup Panduan")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Audio Meditasi & Video Edukasi",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            when (val state = modulesState) {
                is UiState.Loading -> item { LoadingStateView("Memuat audio & video relaksasi...") }
                is UiState.Error -> Unit
                is UiState.Empty -> item {
                    EmptyStateView(
                        title = "Belum ada audio atau video relaksasi",
                        subtitle = "Gunakan latihan napas 4-7-8 di atas untuk menenangkan pikiran."
                    )
                }
                is UiState.Success -> {
                    val mediaModules = state.data.filter {
                        it.mediaType == "audio" || it.mediaType == "video"
                    }.ifEmpty { state.data }

                    items(mediaModules, key = { it.id }) { module ->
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
                                        label = "${module.mediaType.uppercase()} • ${module.durationMinutes} mnt",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Icon(
                                        imageVector = if (module.mediaType == "video") Icons.Filled.VideoLibrary else Icons.Filled.AudioFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(module.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = module.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { playMediaModule(module) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (!module.mediaUrl.isNullOrBlank()) "Putar dengan Media3" else "Baca Panduan")
                                    }
                                    if (!module.mediaUrl.isNullOrBlank()) {
                                        OutlinedButton(onClick = {
                                            try {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(module.mediaUrl))
                                                )
                                            } catch (_: Exception) {
                                                onShowMessage("Tidak dapat membuka tautan media eksternal.")
                                            }
                                        }) {
                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Buka eksternal")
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
}

@Composable
private fun EphemeralVentSpaceTab(
    onShowMessage: (String) -> Unit
) {
    // Strictly in-memory ephemeral list — NEVER written to Room or Firestore.
    var draftText by remember { mutableStateOf("") }
    val ephemeralNotes = remember { mutableStateListOf<String>() }

    DisposableEffect(Unit) {
        onDispose {
            draftText = ""
            ephemeralNotes.clear()
        }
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
                    text = "Ruang Curhat Pribadi bersifat sementara (ephemeral). Tulisan di sini TIDAK disimpan ke database lokal maupun cloud dan otomatis terhapus saat kamu meninggalkan halaman atau menekan Hapus."
                )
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Tumpahkan Pikiranmu Tanpa Beban",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            label = { Text("Apa yang sedang mengganjal sekarang?") },
                            placeholder = { Text("Tulis bebas tanpa takut dinilai atau disimpan...") },
                            minLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ephemeral_curhat_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    ephemeralNotes.add(0, draftText.trim())
                                    draftText = ""
                                },
                                enabled = draftText.isNotBlank(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ephemeral_curhat_release_button")
                            ) {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ekspresikan")
                            }
                            OutlinedButton(
                                onClick = {
                                    draftText = ""
                                    ephemeralNotes.clear()
                                    onShowMessage("Semua curhatan sementara telah dilepaskan dan dihapus dari memori.")
                                },
                                enabled = draftText.isNotBlank() || ephemeralNotes.isNotEmpty(),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("ephemeral_curhat_burn_button")
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hapus")
                            }
                        }
                    }
                }
            }

            if (ephemeralNotes.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "Ruang curhat bersih & aman",
                        subtitle = "Tulisan yang kamu ekspresikan hanya bertahan selama sesi ini berlangsung."
                    )
                }
            } else {
                items(ephemeralNotes.size) { idx ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = ephemeralNotes[idx],
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CounselorProfileAndEmergencyTab(
    counselorName: String
) {
    val context = LocalContext.current

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AsyncImage(
                                model = R.drawable.img_counselor_avatar,
                                contentDescription = stringResource(R.string.cd_counselor_avatar),
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = counselorName.ifBlank { Constants.COUNSELOR_NAME },
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = Constants.COUNSELOR_FULL_TITLE,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "WA Resmi: ${Constants.COUNSELOR_WA_DISPLAY}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        Text(
                            text = Constants.COUNSELOR_BIO,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Fokus Pendampingan",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = Constants.COUNSELOR_SPECIALIZATION,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "Jam Layanan: ${Constants.COUNSELOR_OFFICE_HOURS}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        WhatsAppCounselorButton(
                            label = "Hubungi ${Constants.COUNSELOR_NAME} via WhatsApp",
                            testTag = "profile_whatsapp_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Bantuan Krisis & Emergency Call",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Jika kamu mengalami distress berat atau membutuhkan dukungan segera di luar jam layanan reguler, hubungi layanan darurat nasional atau kontak WhatsApp prioritas konselor.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(
                            onClick = { WhatsAppNavigator.openEmergencyCall(context) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("emergency_call_button")
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Panggilan Darurat (${Constants.EMERGENCY_HOTLINE_LABEL})")
                        }
                        OutlinedButton(
                            onClick = {
                                WhatsAppNavigator.openCounselorWhatsApp(
                                    context,
                                    "DARURAT: Halo Kak ${Constants.COUNSELOR_NAME}, saya mahasiswa Rilassati sangat membutuhkan bantuan konseling segera."
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("emergency_whatsapp_button")
                        ) {
                            Text("WhatsApp Darurat ke ${Constants.COUNSELOR_NAME}")
                        }
                    }
                }
            }
        }
    }
}
