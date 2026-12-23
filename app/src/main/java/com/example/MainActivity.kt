package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AudioAndMediaController
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.ui.components.JubaAuthScreen
import com.example.ui.components.JubaTopBar
import com.example.ui.screens.CompassScreen
import com.example.ui.screens.IntegrationsArchitectureOverlay
import com.example.ui.screens.JubaCoachOverlay
import com.example.ui.screens.PrioritiesScreen
import com.example.ui.screens.SosScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.screens.WheelScreen
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.JubaOsTheme
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextMuted
import com.example.ui.viewmodel.JubaOsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

enum class JubaDestination(
    val route: String,
    val labelAr: String,
    val subtitleAr: String,
    val icon: ImageVector
) {
    TODAY("today", "اليوم", "إيقاع يومي • التركيز والتدفق", Icons.Filled.Today),
    WHEEL("wheel", "العجلة", "تقييم تلقائي • الرفاه والثروة", Icons.Filled.DonutLarge),
    PRIORITIES("priorities", "الأولويات", "GTD • أيزنهاور • COM-B", Icons.Filled.FilterList),
    COMPASS("compass", "البوصلة", "90 يوماً • OKRs • الرؤية", Icons.Filled.Explore),
    SOS("sos", "طوارئ", "هدوء فوري • هاوكنز • ACT", Icons.Filled.HealthAndSafety)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (MANDATORY): Configure Firebase App Check with launch intent before UI/ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            JubaOsTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        JubaAuthScreen(onAuthSuccess = { /* AuthStateListener updates automatically */ })
    } else {
        key(user.uid) {
            JubaOsShell(
                currentUserId = user.uid,
                displayName = user.displayName,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun JubaOsShell(
    currentUserId: String,
    displayName: String?,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: JubaOsViewModel = viewModel(
        key = currentUserId,
        factory = JubaOsViewModel.provideFactory(currentUserId, displayName)
    )

    val audioController = remember(context) { AudioAndMediaController(context) }
    DisposableEffect(audioController) {
        onDispose { audioController.release() }
    }

    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val prayerData by viewModel.prayerData.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val generalAiState by viewModel.generalAiState.collectAsStateWithLifecycle()
    val compassAiState by viewModel.compassAiState.collectAsStateWithLifecycle()
    val visionImageState by viewModel.visionImageState.collectAsStateWithLifecycle()
    val storyboardState by viewModel.storyboardState.collectAsStateWithLifecycle()
    val coachRole by viewModel.coachRole.collectAsStateWithLifecycle()
    val coachMessages by viewModel.coachMessages.collectAsStateWithLifecycle()
    val coachStreaming by viewModel.coachStreaming.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(JubaDestination.TODAY) }
    var showCoachOverlay by remember { mutableStateOf(false) }
    var showIntegrationsOverlay by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // Back press on secondary tabs returns cleanly to Today
    BackHandler(enabled = currentTab != JubaDestination.TODAY && !showCoachOverlay && !showIntegrationsOverlay) {
        currentTab = JubaDestination.TODAY
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyDeep)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = NavySurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        JubaDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentTab == dest,
                                onClick = { currentTab = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.labelAr) },
                                label = { Text(dest.labelAr) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CyanElectric,
                                    selectedTextColor = CyanElectric,
                                    indicatorColor = CyanElectric.copy(alpha = 0.16f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("nav_rail_${dest.route}")
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = NavyDeep,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        JubaTopBar(
                            subtitleAr = currentTab.subtitleAr,
                            onOpenCoach = { showCoachOverlay = true },
                            onOpenSystemMap = { showIntegrationsOverlay = true }
                        )
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = NavySurface,
                                tonalElevation = 0.dp
                            ) {
                                JubaDestination.entries.forEach { dest ->
                                    NavigationBarItem(
                                        selected = currentTab == dest,
                                        onClick = { currentTab = dest },
                                        icon = { Icon(dest.icon, contentDescription = dest.labelAr) },
                                        label = { Text(dest.labelAr) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = CyanElectric,
                                            selectedTextColor = CyanElectric,
                                            indicatorColor = CyanElectric.copy(alpha = 0.16f),
                                            unselectedIconColor = TextMuted,
                                            unselectedTextColor = TextMuted
                                        ),
                                        modifier = Modifier.testTag("nav_bar_${dest.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 720.dp)
                        ) {
                            when (currentTab) {
                                JubaDestination.TODAY -> TodayScreen(
                                    data = dashboard,
                                    prayerData = prayerData,
                                    timerState = timerState,
                                    aiState = generalAiState,
                                    audioController = audioController,
                                    viewModel = viewModel,
                                    onJumpToSos = { currentTab = JubaDestination.SOS }
                                )

                                JubaDestination.WHEEL -> WheelScreen(
                                    data = dashboard,
                                    aiState = generalAiState,
                                    audioController = audioController,
                                    viewModel = viewModel
                                )

                                JubaDestination.PRIORITIES -> PrioritiesScreen(
                                    data = dashboard,
                                    aiState = generalAiState,
                                    audioController = audioController,
                                    viewModel = viewModel
                                )

                                JubaDestination.COMPASS -> CompassScreen(
                                    data = dashboard,
                                    compassAiState = compassAiState,
                                    visionImageState = visionImageState,
                                    storyboardState = storyboardState,
                                    audioController = audioController,
                                    viewModel = viewModel
                                )

                                JubaDestination.SOS -> SosScreen(
                                    data = dashboard,
                                    aiState = generalAiState,
                                    audioController = audioController,
                                    viewModel = viewModel,
                                    onOpenVoiceCoach = { showCoachOverlay = true }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showCoachOverlay) {
            JubaCoachOverlay(
                role = coachRole,
                messages = coachMessages,
                streaming = coachStreaming,
                audioController = audioController,
                viewModel = viewModel,
                onClose = { showCoachOverlay = false }
            )
        }

        if (showIntegrationsOverlay) {
            IntegrationsArchitectureOverlay(
                userEmail = userEmail,
                onSignOut = {
                    showIntegrationsOverlay = false
                    audioController.release()
                    signOutUser(credentialManager, scope)
                },
                onClose = { showIntegrationsOverlay = false }
            )
        }
    }
}
