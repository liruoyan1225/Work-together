package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AuthSession
import com.example.data.AuthSessionState
import com.example.data.AuthSessionStore
import com.example.data.FocusTimerPreferencesStore
import com.example.data.WorkTogetherRepository
import com.example.data.local.WorkTogetherDatabase
import com.example.domain.auth.LocalDevOtpAdapter
import com.example.domain.logic.InviteCodeManager
import com.example.ui.DataLoadState
import com.example.ui.MainTab
import com.example.ui.WorkTogetherViewModel
import com.example.ui.screens.DeskScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.InkMuted
import com.example.ui.theme.TomatoRed
import com.example.ui.theme.TomatoSoft
import com.example.ui.theme.WorkTogetherTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var deepLinkInviteCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkInviteCode = extractInviteCode(intent)

        setContent {
            WorkTogetherTheme {
                WorkTogetherAppRoot(
                    deepLinkInviteCode = deepLinkInviteCode,
                    onConsumeDeepLinkCode = { deepLinkInviteCode = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractInviteCode(intent)?.let { deepLinkInviteCode = it }
    }

    private fun extractInviteCode(intent: Intent?): String? {
        val data = intent?.data ?: return null
        val codeParam = data.getQueryParameter("code") ?: data.toString()
        val normalized = InviteCodeManager.normalizeInputCode(codeParam)
        return normalized.takeIf { InviteCodeManager.isValidFormat(it) }
    }
}

@Composable
fun WorkTogetherAppRoot(
    deepLinkInviteCode: String?,
    onConsumeDeepLinkCode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authStore = remember(context) { AuthSessionStore(context.applicationContext) }
    val otpAdapter = remember { LocalDevOtpAdapter() }
    val sessionState by authStore.sessionStateFlow.collectAsStateWithLifecycle(
        initialValue = AuthSessionState.Loading
    )

    when (val state = sessionState) {
        is AuthSessionState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CreamBackground),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = TomatoRed)
            }
        }
        is AuthSessionState.SignedOut -> {
            LoginScreen(
                otpAdapter = otpAdapter,
                onVerifiedLogin = { channel, contact ->
                    scope.launch {
                        authStore.signIn(channel, contact)
                    }
                }
            )
        }
        is AuthSessionState.SignedIn -> {
            val session = state.session
            key(session.uid) {
                AuthenticatedWorkTogetherShell(
                    session = session,
                    deepLinkInviteCode = deepLinkInviteCode,
                    onConsumeDeepLinkCode = onConsumeDeepLinkCode,
                    onSignOut = {
                        scope.launch { authStore.signOut() }
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedWorkTogetherShell(
    session: AuthSession,
    deepLinkInviteCode: String?,
    onConsumeDeepLinkCode: () -> Unit,
    onSignOut: () -> Unit
) {
    val currentUserId = session.uid
    val viewModel: WorkTogetherViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = WorkTogetherDatabase.getInstance(app.applicationContext)
                WorkTogetherViewModel(
                    repository = WorkTogetherRepository(db),
                    timerStore = FocusTimerPreferencesStore(app.applicationContext),
                    currentUserId = currentUserId,
                    fallbackDisplayName = session.defaultDisplayName,
                    initialBoundPhone = session.boundPhone,
                    initialBoundEmail = session.boundEmail
                )
            }
        }
    )

    // Reconcile timestamp-anchored focus timer immediately when returning from lock screen/background
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(deepLinkInviteCode) {
        if (!deepLinkInviteCode.isNullOrBlank()) {
            viewModel.setPendingInviteFromDeepLink(deepLinkInviteCode)
            onConsumeDeepLinkCode()
        }
    }

    val profileLoad by viewModel.profileState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val homeSummary by viewModel.homeSummary.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val timerSnapshot by viewModel.timerSnapshot.collectAsStateWithLifecycle()
    val deskUiState by viewModel.deskUiState.collectAsStateWithLifecycle()
    val pendingInviteCode by viewModel.pendingInviteCode.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    when (val pLoad = profileLoad) {
        is DataLoadState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CreamBackground),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = TomatoRed)
            }
        }
        is DataLoadState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CreamBackground)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pLoad.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TomatoRed
                )
            }
        }
        is DataLoadState.Ready -> {
            val profile = pLoad.data
            if (profile != null && !profile.onboardingCompleted) {
                OnboardingScreen(
                    initialProfile = profile,
                    initialInviteCode = pendingInviteCode,
                    onComplete = { name, preset, uri, goal, subjects, createDesk, joinCode ->
                        viewModel.completeOnboarding(
                            displayName = name,
                            avatarPreset = preset,
                            avatarLocalUri = uri,
                            dailyGoalMinutes = goal,
                            subjects = subjects,
                            createDesk = createDesk,
                            joinCode = joinCode
                        )
                    }
                )
            } else {
                BackHandler(enabled = selectedTab != MainTab.HOME) {
                    viewModel.selectTab(MainTab.HOME)
                }

                Scaffold(
                    containerColor = CreamBackground,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar(
                            containerColor = CardSurface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            MainTab.entries.forEach { tab ->
                                val isSelected = selectedTab == tab
                                val icon = when (tab) {
                                    MainTab.HOME -> if (isSelected) Icons.Filled.Home else Icons.Outlined.Home
                                    MainTab.FOCUS -> if (isSelected) Icons.Filled.Timer else Icons.Outlined.Timer
                                    MainTab.DESK -> if (isSelected) Icons.Filled.Groups else Icons.Outlined.Groups
                                    MainTab.PROFILE -> if (isSelected) Icons.Filled.Person else Icons.Outlined.Person
                                }
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { Icon(imageVector = icon, contentDescription = tab.labelZh) },
                                    label = { Text(tab.labelZh, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = TomatoRed,
                                        selectedTextColor = TomatoRed,
                                        indicatorColor = TomatoSoft,
                                        unselectedIconColor = InkMuted,
                                        unselectedTextColor = InkMuted
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        when (selectedTab) {
                            MainTab.HOME -> HomeScreen(
                                profile = profile,
                                summary = homeSummary,
                                onAddTask = viewModel::addTask,
                                onUpdateTask = viewModel::updateTask,
                                onToggleTask = viewModel::toggleTaskCompleted,
                                onDeleteTask = viewModel::deleteTask,
                                onStartFocusForTask = viewModel::startFocusForTask,
                                onQuickStartFocus = { viewModel.selectTab(MainTab.FOCUS) }
                            )
                            MainTab.FOCUS -> FocusScreen(
                                profile = profile,
                                todayTasks = homeSummary.todayTasks,
                                timerState = timerState,
                                snapshot = timerSnapshot,
                                onUpdateConfig = viewModel::updateTimerConfig,
                                onSelectTaskOrSubject = viewModel::selectFocusTaskOrSubject,
                                onStart = viewModel::startFocus,
                                onPause = viewModel::pauseFocus,
                                onResume = viewModel::resumeFocus,
                                onEnterBreak = viewModel::enterBreak,
                                onSkipBreak = viewModel::skipBreak,
                                onComplete = { viewModel.completeFocusSession(abandoned = false) },
                                onAbandon = { viewModel.completeFocusSession(abandoned = true) }
                            )
                            MainTab.DESK -> DeskScreen(
                                currentUserId = currentUserId,
                                deskUiState = deskUiState,
                                pendingInviteCode = pendingInviteCode,
                                onClearPendingInviteCode = viewModel::clearPendingInviteCode,
                                onCreateDesk = viewModel::createDesk,
                                onJoinDesk = viewModel::joinDesk,
                                onRefreshInvite = viewModel::refreshInviteCode,
                                onUnpairDesk = viewModel::unpairDesk,
                                onPokePartner = viewModel::pokePartner,
                                onToggleReaction = viewModel::toggleReaction,
                                onShowMessage = viewModel::showMessage
                            )
                            MainTab.PROFILE -> ProfileScreen(
                                profile = profile,
                                loginIdentityLabel = "${session.channel.labelZh} · ${session.contact}",
                                desk = deskUiState.desk,
                                onSaveNicknameAndAvatar = { name, preset, uri, clearUri ->
                                    viewModel.updateProfileSettings(
                                        displayName = name,
                                        avatarPreset = preset,
                                        avatarLocalUri = uri,
                                        clearAvatarLocalUri = clearUri
                                    )
                                },
                                onSaveDailyGoal = { goal ->
                                    viewModel.updateProfileSettings(dailyGoalMinutes = goal)
                                },
                                onSaveSubjects = { list ->
                                    viewModel.updateProfileSettings(subjects = list)
                                },
                                onSavePrivacy = { level ->
                                    viewModel.updateProfileSettings(privacyLevel = level)
                                },
                                onSaveReminder = { enabled, hour, minute ->
                                    viewModel.updateProfileSettings(
                                        reminderEnabled = enabled,
                                        reminderHour = hour,
                                        reminderMinute = minute
                                    )
                                },
                                onSendBindingOtp = viewModel::sendBindingOtp,
                                onVerifyAndBindContact = viewModel::verifyAndBindContact,
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}
