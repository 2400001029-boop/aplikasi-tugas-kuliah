package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.RuangTenangDatabase
import com.example.data.remote.StorageMediaHelper
import com.example.data.repository.AuthRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.EducationRepository
import com.example.data.repository.FocusTaskRepository
import com.example.data.repository.MoodWellnessRepository
import com.example.data.repository.PreCounselingNoteRepository
import com.example.data.repository.ScheduleRepository
import com.example.data.repository.UserRepository
import com.example.domain.model.UserProfile
import com.example.domain.util.Constants
import com.example.domain.util.UserRole
import com.example.ui.auth.AuthUiState
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.LoginScreen
import com.example.ui.chat.ChatScreen
import com.example.ui.chat.ChatViewModel
import com.example.ui.components.LoadingStateView
import com.example.ui.counselor.CounselorDashboardScreen
import com.example.ui.counselor.CounselorViewModel
import com.example.ui.education.EducationScreen
import com.example.ui.education.EducationViewModel
import com.example.ui.home.DashboardScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.relaxation.RelaxationScheduleScreen
import com.example.ui.schedule.ScheduleViewModel
import com.example.ui.tools.ProductivityToolsScreen
import com.example.ui.wellness.FocusTaskViewModel
import com.example.ui.wellness.MoodTrackerScreen
import com.example.ui.wellness.MoodTrackerViewModel
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object NavRoutes {
    const val BERANDA = "beranda"
    const val KONSELING = "konseling"
    const val TOOLS = "tools"
    const val RELAX_SCHEDULE = "relax_schedule"
    const val MOOD_TRACKER = "mood_tracker"
    const val EDUCATION = "education"
}

private data class MainNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun MainNavigation() {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val authViewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AuthViewModel(AuthRepository(UserRepository(db)))
            }
        }
    )

    val authState by authViewModel.authState.collectAsStateWithLifecycle()

    when (val state = authState) {
        is AuthUiState.Loading -> LoadingStateView("Menyiapkan ruang konseling...")
        is AuthUiState.Unauthenticated,
        is AuthUiState.Error -> LoginScreen(viewModel = authViewModel)
        is AuthUiState.Authenticated -> {
            key(state.firebaseUser.uid) {
                AuthenticatedMainShell(
                    firebaseUser = state.firebaseUser,
                    initialProfile = state.profile,
                    initialRole = state.role,
                    onSignOut = { authViewModel.signOut(credentialManager) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedMainShell(
    firebaseUser: FirebaseUser,
    initialProfile: UserProfile,
    initialRole: UserRole,
    onSignOut: () -> Unit
) {
    val uid = firebaseUser.uid
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()

    val showMessage: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
    }

    val homeViewModel: HomeViewModel = viewModel(
        key = "home_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                val roomDb = RuangTenangDatabase.getInstance(app)
                HomeViewModel(
                    userRepository = UserRepository(db),
                    scheduleRepository = ScheduleRepository(db),
                    moodWellnessRepository = MoodWellnessRepository(db),
                    focusTaskRepository = FocusTaskRepository(
                        roomDb.focusSessionDao(),
                        roomDb.taskBreakdownDao()
                    ),
                    chatRepository = ChatRepository(db),
                    currentUserId = uid,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val scheduleViewModel: ScheduleViewModel = viewModel(
        key = "schedule_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ScheduleViewModel(ScheduleRepository(db), uid)
            }
        }
    )

    val moodViewModel: MoodTrackerViewModel = viewModel(
        key = "mood_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MoodTrackerViewModel(MoodWellnessRepository(db), uid)
            }
        }
    )

    val focusTaskViewModel: FocusTaskViewModel = viewModel(
        key = "focus_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                val roomDb = RuangTenangDatabase.getInstance(app)
                FocusTaskViewModel(
                    focusTaskRepository = FocusTaskRepository(
                        roomDb.focusSessionDao(),
                        roomDb.taskBreakdownDao()
                    ),
                    preCounselingNoteRepository = PreCounselingNoteRepository(
                        roomDb.preCounselingNoteDao(),
                        db
                    ),
                    currentUserId = uid
                )
            }
        }
    )

    val educationViewModel: EducationViewModel = viewModel(
        key = "education_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                EducationViewModel(EducationRepository(db))
            }
        }
    )

    val userProfile by homeViewModel.userProfile.collectAsStateWithLifecycle()
    val counselorProfile by homeViewModel.primaryCounselor.collectAsStateWithLifecycle()

    val activeProfile = userProfile ?: initialProfile
    val activeRole = activeProfile.resolvedRole
    val studentDisplayName = activeProfile.displayName.takeIf { it.isNotBlank() }
        ?: firebaseUser.displayName?.takeIf { it.isNotBlank() }
        ?: firebaseUser.email?.substringBefore("@")
        ?: "Mahasiswa"
    val counselorDisplayName = counselorProfile.displayName.ifBlank { Constants.COUNSELOR_NAME }

    val counselorViewModel: CounselorViewModel? = if (activeRole == UserRole.KONSELOR) {
        viewModel(
            key = "counselor_$uid",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    CounselorViewModel(
                        chatRepository = ChatRepository(db),
                        scheduleRepository = ScheduleRepository(db),
                        moodWellnessRepository = MoodWellnessRepository(db),
                        educationRepository = EducationRepository(db),
                        userRepository = UserRepository(db),
                        storageHelper = StorageMediaHelper(),
                        counselorUid = uid
                    )
                }
            }
        )
    } else null

    var toolsInitialTab by remember { mutableIntStateOf(0) }
    var relaxInitialTab by remember { mutableIntStateOf(0) }
    var activeCounselorChatTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var openCounselorChatbotDemo by remember { mutableStateOf(false) }

    val mainTabs = remember {
        listOf(
            MainNavTab(NavRoutes.BERANDA, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_beranda"),
            MainNavTab(NavRoutes.KONSELING, R.string.nav_chat, Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat, "nav_konseling"),
            MainNavTab(NavRoutes.TOOLS, R.string.nav_tools, Icons.Filled.Build, Icons.Outlined.Build, "nav_tools"),
            MainNavTab(NavRoutes.RELAX_SCHEDULE, R.string.nav_relax, Icons.Filled.Spa, Icons.Outlined.Spa, "nav_relaksasi")
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = activeCounselorChatTarget == null &&
        !openCounselorChatbotDemo &&
        currentRoute in mainTabs.map { it.route }

    fun navigateTopTab(route: String) {
        activeCounselorChatTarget = null
        openCounselorChatbotDemo = false
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail && showBottomBar) {
                    NavigationBar {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail && showBottomBar) {
                    NavigationRail {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = NavRoutes.BERANDA,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(NavRoutes.BERANDA) {
                        DashboardScreen(
                            viewModel = homeViewModel,
                            userRole = activeRole,
                            onNavigateToKonseling = { navigateTopTab(NavRoutes.KONSELING) },
                            onNavigateToFocusTimer = {
                                toolsInitialTab = 0
                                navigateTopTab(NavRoutes.TOOLS)
                            },
                            onOpenMoodTracker = {
                                navController.navigate(NavRoutes.MOOD_TRACKER) { launchSingleTop = true }
                            },
                            onOpenEducation = {
                                navController.navigate(NavRoutes.EDUCATION) { launchSingleTop = true }
                            },
                            onNavigateToSchedule = {
                                relaxInitialTab = 0
                                navigateTopTab(NavRoutes.RELAX_SCHEDULE)
                            },
                            onSignOut = onSignOut,
                            onShowMessage = showMessage
                        )
                    }

                    composable(NavRoutes.KONSELING) {
                        if (activeRole == UserRole.KONSELOR && counselorViewModel != null) {
                            val chatTarget = activeCounselorChatTarget
                            if (openCounselorChatbotDemo) {
                                BackHandler { openCounselorChatbotDemo = false }
                                val demoChatVm: ChatViewModel = viewModel(
                                    key = "counselor_chatbot_demo_$uid",
                                    factory = viewModelFactory {
                                        initializer {
                                            val app = checkNotNull(this[APPLICATION_KEY])
                                            val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                            ChatViewModel(
                                                chatRepository = ChatRepository(db),
                                                storageHelper = StorageMediaHelper(),
                                                currentUserId = uid,
                                                studentIdForRoom = uid,
                                                viewerRole = UserRole.KONSELI.rawValue
                                            )
                                        }
                                    }
                                )
                                Scaffold(
                                    topBar = {
                                        TopAppBar(
                                            title = { Text("Simulasi Chatbot Konseling") },
                                            navigationIcon = {
                                                IconButton(onClick = { openCounselorChatbotDemo = false }) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = "Kembali ke daftar percakapan"
                                                    )
                                                }
                                            }
                                        )
                                    }
                                ) { chatPadding ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(chatPadding)
                                    ) {
                                        ChatScreen(
                                            viewModel = demoChatVm,
                                            currentUserId = uid,
                                            studentName = counselorDisplayName,
                                            senderName = counselorDisplayName,
                                            isCounselorView = false,
                                            onShowMessage = showMessage
                                        )
                                    }
                                }
                            } else if (chatTarget != null) {
                                BackHandler { activeCounselorChatTarget = null }
                                val (targetStudentId, targetStudentName) = chatTarget
                                val counselorChatVm: ChatViewModel = viewModel(
                                    key = "counselor_chat_${uid}_$targetStudentId",
                                    factory = viewModelFactory {
                                        initializer {
                                            val app = checkNotNull(this[APPLICATION_KEY])
                                            val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                            ChatViewModel(
                                                chatRepository = ChatRepository(db),
                                                storageHelper = StorageMediaHelper(),
                                                currentUserId = uid,
                                                studentIdForRoom = targetStudentId,
                                                viewerRole = UserRole.KONSELOR.rawValue
                                            )
                                        }
                                    }
                                )
                                Scaffold(
                                    topBar = {
                                        TopAppBar(
                                            title = { Text("Konseling: $targetStudentName") },
                                            navigationIcon = {
                                                IconButton(onClick = { activeCounselorChatTarget = null }) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                        contentDescription = "Kembali ke daftar percakapan"
                                                    )
                                                }
                                            }
                                        )
                                    }
                                ) { chatPadding ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(chatPadding)
                                    ) {
                                        ChatScreen(
                                            viewModel = counselorChatVm,
                                            currentUserId = uid,
                                            studentName = targetStudentName,
                                            senderName = counselorDisplayName,
                                            isCounselorView = true,
                                            onShowMessage = showMessage
                                        )
                                    }
                                }
                            } else {
                                CounselorDashboardScreen(
                                    viewModel = counselorViewModel,
                                    counselorName = counselorDisplayName,
                                    onOpenStudentChat = { sId, sName ->
                                        activeCounselorChatTarget = sId to sName
                                    },
                                    onShowMessage = showMessage,
                                    initialTab = 0,
                                    onOpenChatbotDemo = { openCounselorChatbotDemo = true }
                                )
                            }
                        } else {
                            val studentChatVm: ChatViewModel = viewModel(
                                key = "chat_student_$uid",
                                factory = viewModelFactory {
                                    initializer {
                                        val app = checkNotNull(this[APPLICATION_KEY])
                                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                        ChatViewModel(
                                            chatRepository = ChatRepository(db),
                                            storageHelper = StorageMediaHelper(),
                                            currentUserId = uid,
                                            studentIdForRoom = uid,
                                            viewerRole = UserRole.KONSELI.rawValue
                                        )
                                    }
                                }
                            )
                            ChatScreen(
                                viewModel = studentChatVm,
                                currentUserId = uid,
                                studentName = studentDisplayName,
                                senderName = studentDisplayName,
                                isCounselorView = false,
                                onShowMessage = showMessage
                            )
                        }
                    }

                    composable(NavRoutes.TOOLS) {
                        ProductivityToolsScreen(
                            focusTaskViewModel = focusTaskViewModel,
                            studentName = studentDisplayName,
                            initialTab = toolsInitialTab,
                            onShowMessage = showMessage
                        )
                    }

                    composable(NavRoutes.RELAX_SCHEDULE) {
                        RelaxationScheduleScreen(
                            userRole = activeRole,
                            scheduleViewModel = scheduleViewModel,
                            educationViewModel = educationViewModel,
                            counselorViewModel = counselorViewModel,
                            studentName = studentDisplayName,
                            counselorName = counselorDisplayName,
                            initialTab = relaxInitialTab,
                            onOpenStudentChat = { sId, sName ->
                                activeCounselorChatTarget = sId to sName
                                navigateTopTab(NavRoutes.KONSELING)
                            },
                            onShowMessage = showMessage
                        )
                    }

                    composable(NavRoutes.MOOD_TRACKER) {
                        BackHandler { navController.popBackStack() }
                        Scaffold(
                            topBar = {
                                TopAppBar(
                                    title = { Text("Mood Tracker Pribadi") },
                                    navigationIcon = {
                                        IconButton(onClick = { navController.popBackStack() }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Kembali ke Beranda"
                                            )
                                        }
                                    }
                                )
                            }
                        ) { moodPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(moodPadding)
                            ) {
                                MoodTrackerScreen(
                                    viewModel = moodViewModel,
                                    studentName = studentDisplayName,
                                    onShowMessage = showMessage
                                )
                            }
                        }
                    }

                    composable(NavRoutes.EDUCATION) {
                        BackHandler { navController.popBackStack() }
                        Scaffold(
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Text(
                                            if (activeRole == UserRole.KONSELOR) "Kelola Edukasi"
                                            else "Edukasi Anti-Prokrastinasi"
                                        )
                                    },
                                    navigationIcon = {
                                        IconButton(onClick = { navController.popBackStack() }) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Kembali ke Beranda"
                                            )
                                        }
                                    }
                                )
                            }
                        ) { eduPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(eduPadding)
                            ) {
                                if (activeRole == UserRole.KONSELOR && counselorViewModel != null) {
                                    CounselorDashboardScreen(
                                        viewModel = counselorViewModel,
                                        counselorName = counselorDisplayName,
                                        onOpenStudentChat = { sId, sName ->
                                            activeCounselorChatTarget = sId to sName
                                            navigateTopTab(NavRoutes.KONSELING)
                                        },
                                        onShowMessage = showMessage,
                                        initialTab = 3
                                    )
                                } else {
                                    EducationScreen(
                                        viewModel = educationViewModel,
                                        onShowMessage = showMessage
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
