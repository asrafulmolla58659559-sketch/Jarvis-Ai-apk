package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PhonelinkSetup
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PhonelinkSetup
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.service.ScreenCaptureService
import com.example.ui.components.ActionConfirmationDialog
import com.example.ui.components.JarvisTopHudBar
import com.example.ui.screens.CommandHubScreen
import com.example.ui.screens.ScreenAppsScreen
import com.example.ui.screens.SecuritySettingsScreen

const val ROUTE_COMMAND_HUB = "command_hub"
const val ROUTE_SCREEN_APPS = "screen_apps"
const val ROUTE_SECURITY = "security"

@Composable
fun JarvisApp(
    viewModel: JarvisViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val captureEvent by viewModel.requestScreenCaptureEvent.collectAsStateWithLifecycle()

    var currentRoute by rememberSaveable { mutableStateOf(ROUTE_COMMAND_HUB) }
    val snackbarHostState = remember { SnackbarHostState() }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            viewModel.toggleVoiceListening()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = ScreenCaptureService.createStartIntent(
                context = context,
                resultCode = result.resultCode,
                data = result.data!!
            )
            ContextCompat.startForegroundService(context, serviceIntent)
        } else {
            viewModel.onMediaProjectionDenied()
        }
    }

    LaunchedEffect(captureEvent) {
        if (captureEvent) {
            viewModel.consumeScreenCaptureEvent()
            val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            mediaProjectionLauncher.launch(manager.createScreenCaptureIntent())
        }
    }

    LaunchedEffect(uiState.statusBannerMessage) {
        val msg = uiState.statusBannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    if (currentRoute != ROUTE_COMMAND_HUB) {
        BackHandler {
            currentRoute = ROUTE_COMMAND_HUB
        }
    }

    uiState.pendingConfirmation?.let { pending ->
        ActionConfirmationDialog(
            pending = pending,
            onConfirm = { viewModel.confirmPendingAction() },
            onCancel = { viewModel.cancelPendingAction() }
        )
    }

    val openAccessibilitySettings = {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                JarvisTopHudBar(
                    assistantActive = uiState.settings.assistantActive,
                    isMicActive = uiState.isListening || uiState.isWakeStandby,
                    isScreenMonitoringActive = uiState.isScreenMonitoringActive,
                    isProjectionActive = uiState.isProjectionActive,
                    isOnline = uiState.isOnline,
                    onEmergencyStop = { viewModel.triggerEmergencyStop() }
                )
            },
            bottomBar = {
                if (isCompact) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        NavigationBarItem(
                            selected = currentRoute == ROUTE_COMMAND_HUB,
                            onClick = { currentRoute = ROUTE_COMMAND_HUB },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == ROUTE_COMMAND_HUB) Icons.Filled.GraphicEq else Icons.Outlined.GraphicEq,
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_command)) },
                            modifier = Modifier.testTag("nav_command_hub")
                        )
                        NavigationBarItem(
                            selected = currentRoute == ROUTE_SCREEN_APPS,
                            onClick = { currentRoute = ROUTE_SCREEN_APPS },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == ROUTE_SCREEN_APPS) Icons.Filled.PhonelinkSetup else Icons.Outlined.PhonelinkSetup,
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_screen)) },
                            modifier = Modifier.testTag("nav_screen_apps")
                        )
                        NavigationBarItem(
                            selected = currentRoute == ROUTE_SECURITY,
                            onClick = { currentRoute = ROUTE_SECURITY },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == ROUTE_SECURITY) Icons.Filled.Security else Icons.Outlined.Security,
                                    contentDescription = null
                                )
                            },
                            label = { Text(stringResource(R.string.nav_security)) },
                            modifier = Modifier.testTag("nav_security")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (!isCompact) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationRailItem(
                            selected = currentRoute == ROUTE_COMMAND_HUB,
                            onClick = { currentRoute = ROUTE_COMMAND_HUB },
                            icon = { Icon(Icons.Filled.GraphicEq, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_command)) },
                            modifier = Modifier.testTag("rail_command_hub")
                        )
                        NavigationRailItem(
                            selected = currentRoute == ROUTE_SCREEN_APPS,
                            onClick = { currentRoute = ROUTE_SCREEN_APPS },
                            icon = { Icon(Icons.Filled.PhonelinkSetup, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_screen)) },
                            modifier = Modifier.testTag("rail_screen_apps")
                        )
                        NavigationRailItem(
                            selected = currentRoute == ROUTE_SECURITY,
                            onClick = { currentRoute = ROUTE_SECURITY },
                            icon = { Icon(Icons.Filled.Security, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_security)) },
                            modifier = Modifier.testTag("rail_security")
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentRoute) {
                        ROUTE_COMMAND_HUB -> CommandHubScreen(
                            uiState = uiState,
                            onSubmitCommand = { viewModel.submitCommand(it) },
                            onToggleVoice = {
                                if (!hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.toggleVoiceListening()
                                }
                            },
                            onToggleAssistant = { viewModel.toggleAssistantActive() },
                            onSelectLanguage = { viewModel.setLanguage(it) },
                            onToggleContinuous = { viewModel.setContinuousConversation(it) }
                        )

                        ROUTE_SCREEN_APPS -> ScreenAppsScreen(
                            uiState = uiState,
                            onToggleScreenContext = { viewModel.setScreenContextAllowed(it) },
                            onOpenAccessibilitySettings = openAccessibilitySettings,
                            onRefreshSnapshot = { viewModel.refreshAccessibilitySnapshot() },
                            onTestScroll = { viewModel.testScroll(it) },
                            onTestTapElement = { label, pkg -> viewModel.testTapElement(label, pkg) },
                            onRequestScreenCapture = { viewModel.requestScreenCaptureWithConsent() },
                            onAnalyzeScreenshot = { viewModel.analyzeLatestScreenshot() },
                            onRefreshApps = { viewModel.refreshInstalledApps() },
                            onLaunchApp = { viewModel.launchInstalledApp(it) },
                            onSearchInApp = { app, q -> viewModel.searchInsideApp(app, q) }
                        )

                        ROUTE_SECURITY -> SecuritySettingsScreen(
                            uiState = uiState,
                            hasMicPermission = hasMicPermission,
                            hasNotificationPermission = hasNotifPermission,
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onOpenAccessibilitySettings = openAccessibilitySettings,
                            onToggleWakeWord = { enabled ->
                                if (enabled && !hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    viewModel.setWakeWordEnabled(enabled)
                                }
                            },
                            onToggleContinuous = { viewModel.setContinuousConversation(it) },
                            onToggleTts = { viewModel.setTtsEnabled(it) },
                            onToggleConfirmActions = { viewModel.setConfirmBeforeActions(it) },
                            onClearHistory = { viewModel.clearHistory() }
                        )
                    }
                }
            }
        }
    }
}
