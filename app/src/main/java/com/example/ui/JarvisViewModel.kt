package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiRepository
import com.example.ai.ConversationTurn
import com.example.ai.PlaceholderAiRepository
import com.example.data.local.ActionLogEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatRepository
import com.example.data.local.JarvisDatabase
import com.example.data.local.SettingsRepository
import com.example.device.AppControlManager
import com.example.device.NetworkMonitor
import com.example.domain.model.AssistantAction
import com.example.domain.model.AssistantLanguage
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.JarvisSettings
import com.example.domain.model.OrbState
import com.example.domain.model.PendingConfirmation
import com.example.domain.model.RiskLevel
import com.example.domain.model.ScreenSnapshot
import com.example.domain.model.ScrollDirection
import com.example.service.AccessibilityBridge
import com.example.service.ActionResult
import com.example.service.ScreenCaptureRepository
import com.example.service.ScreenCaptureService
import com.example.voice.VoiceController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class JarvisUiState(
    val settings: JarvisSettings = JarvisSettings(),
    val messages: List<ChatMessageEntity> = emptyList(),
    val actionLogs: List<ActionLogEntity> = emptyList(),
    val orbState: OrbState = OrbState.IDLE,
    val isThinking: Boolean = false,
    val isListening: Boolean = false,
    val isWakeStandby: Boolean = false,
    val isSpeaking: Boolean = false,
    val voiceRmsLevel: Float = 0f,
    val partialTranscript: String = "",
    val voiceError: String? = null,
    val isOnline: Boolean = true,
    val isAccessibilityConnected: Boolean = false,
    val isScreenMonitoringActive: Boolean = false,
    val screenSnapshot: ScreenSnapshot? = null,
    val isProjectionActive: Boolean = false,
    val latestScreenshot: Bitmap? = null,
    val captureError: String? = null,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val pendingConfirmation: PendingConfirmation? = null,
    val statusBannerMessage: String? = null
)

class JarvisViewModel @JvmOverloads constructor(
    application: Application,
    private val aiRepository: AiRepository = PlaceholderAiRepository()
) : AndroidViewModel(application) {

    private val database = JarvisDatabase.getInstance(application)
    private val chatRepository = ChatRepository(database.jarvisDao())
    private val settingsRepository = SettingsRepository(application)
    private val appControlManager = AppControlManager(application)
    private val networkMonitor = NetworkMonitor(application)

    private val voiceController = VoiceController(application) { recognizedText ->
        submitCommand(recognizedText)
    }

    private val _isThinking = MutableStateFlow(false)
    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    private val _requestScreenCaptureEvent = MutableStateFlow(false)
    val requestScreenCaptureEvent: StateFlow<Boolean> = _requestScreenCaptureEvent.asStateFlow()

    private var activeCommandJob: Job? = null

    private val baseStateFlow = combine(
        settingsRepository.settings,
        chatRepository.messages,
        chatRepository.actionLogs,
        networkMonitor.isOnline,
        _isThinking
    ) { settings, messages, logs, online, thinking ->
        BaseState(settings, messages, logs, online, thinking)
    }

    private val voiceStateFlow = combine(
        combine(
            voiceController.isListening,
            voiceController.isWakeStandby,
            voiceController.isSpeaking,
            voiceController.rmsLevel
        ) { listening, standby, speaking, rms ->
            VoiceFlags(listening, standby, speaking, rms)
        },
        voiceController.partialTranscript,
        voiceController.voiceError
    ) { flags, partial, error ->
        VoiceState(
            isListening = flags.isListening,
            isWakeStandby = flags.isWakeStandby,
            isSpeaking = flags.isSpeaking,
            rmsLevel = flags.rmsLevel,
            partialTranscript = partial,
            voiceError = error
        )
    }

    private val screenStateFlow = combine(
        combine(
            AccessibilityBridge.isConnected,
            AccessibilityBridge.isScreenMonitoringActive,
            AccessibilityBridge.screenSnapshot
        ) { connected, monitoring, snapshot ->
            Triple(connected, monitoring, snapshot)
        },
        ScreenCaptureRepository.isProjectionActive,
        ScreenCaptureRepository.latestScreenshot,
        ScreenCaptureRepository.captureError
    ) { acc, projectionActive, screenshot, captureErr ->
        ScreenState(
            isAccessibilityConnected = acc.first,
            isScreenMonitoringActive = acc.second,
            screenSnapshot = acc.third,
            isProjectionActive = projectionActive,
            latestScreenshot = screenshot,
            captureError = captureErr
        )
    }

    val uiState: StateFlow<JarvisUiState> = combine(
        combine(baseStateFlow, voiceStateFlow, screenStateFlow) { base, voice, screen ->
            Triple(base, voice, screen)
        },
        _installedApps,
        _pendingConfirmation,
        _statusBannerMessage
    ) { core, apps, pending, statusMsg ->
        val base = core.first
        val voice = core.second
        val screen = core.third

        val orbState = when {
            !base.settings.assistantActive -> OrbState.STOPPED
            voice.isListening -> OrbState.LISTENING
            base.isThinking -> OrbState.THINKING
            voice.isSpeaking -> OrbState.SPEAKING
            voice.isWakeStandby -> OrbState.WAKE_WORD_STANDBY
            else -> OrbState.IDLE
        }

        JarvisUiState(
            settings = base.settings,
            messages = base.messages,
            actionLogs = base.logs,
            orbState = orbState,
            isThinking = base.isThinking,
            isListening = voice.isListening,
            isWakeStandby = voice.isWakeStandby,
            isSpeaking = voice.isSpeaking,
            voiceRmsLevel = voice.rmsLevel,
            partialTranscript = voice.partialTranscript,
            voiceError = voice.voiceError,
            isOnline = base.isOnline,
            isAccessibilityConnected = screen.isAccessibilityConnected,
            isScreenMonitoringActive = screen.isScreenMonitoringActive,
            screenSnapshot = screen.screenSnapshot,
            isProjectionActive = screen.isProjectionActive,
            latestScreenshot = screen.latestScreenshot,
            captureError = screen.captureError,
            installedApps = apps,
            pendingConfirmation = pending,
            statusBannerMessage = statusMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = JarvisUiState()
    )

    init {
        refreshInstalledApps()
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                voiceController.updateLanguage(settings.preferredLanguage)
                voiceController.updateContinuousMode(settings.continuousConversation)
                AccessibilityBridge.setMonitoringAllowed(
                    settings.assistantActive && settings.screenContextAllowed
                )
            }
        }
    }

    fun submitCommand(rawInput: String) {
        val text = rawInput.trim()
        if (text.isBlank()) return

        if (!uiState.value.settings.assistantActive) {
            _statusBannerMessage.value = "JARVIS is currently stopped. Tap Start Assistant to resume."
            return
        }

        activeCommandJob?.cancel()
        activeCommandJob = viewModelScope.launch {
            val currentSettings = uiState.value.settings
            val historyTurns = uiState.value.messages.takeLast(8).map {
                ConversationTurn(
                    isUser = it.isUser,
                    text = it.text,
                    language = AssistantLanguage.entries.firstOrNull { l -> l.code == it.languageCode }
                        ?: AssistantLanguage.AUTO
                )
            }

            chatRepository.addMessage(
                isUser = true,
                text = text,
                languageCode = currentSettings.preferredLanguage.code
            )

            _isThinking.value = true
            try {
                val snapshot = if (currentSettings.screenContextAllowed && uiState.value.isAccessibilityConnected) {
                    AccessibilityBridge.refreshSnapshot() ?: uiState.value.screenSnapshot
                } else null

                val result = aiRepository.processCommand(
                    userMessage = text,
                    preferredLanguage = currentSettings.preferredLanguage,
                    history = historyTurns,
                    screenSnapshot = snapshot,
                    isOnline = uiState.value.isOnline
                )

                if (result.isSensitiveBlocked) {
                    chatRepository.logAction(
                        actionType = "SECURITY_BLOCK",
                        detail = "Blocked unconfirmed payment/credential request",
                        status = "BLOCKED"
                    )
                }

                val actionTag = describeAction(result.action)
                chatRepository.addMessage(
                    isUser = false,
                    text = result.replyText,
                    languageCode = result.detectedLanguage.code,
                    actionLabel = actionTag,
                    isSampleResponse = result.isSampleResponse
                )

                if (currentSettings.ttsEnabled) {
                    voiceController.speak(result.replyText, result.detectedLanguage)
                }

                if (result.action != AssistantAction.None) {
                    handleAction(
                        action = result.action,
                        requiresConfirmation = result.requiresConfirmation || currentSettings.confirmBeforeActions,
                        reason = result.confirmationReason ?: "Execute device action: $actionTag",
                        expectedPackage = snapshot?.packageName
                    )
                }
            } catch (e: Exception) {
                chatRepository.addMessage(
                    isUser = false,
                    text = "Error processing command: ${e.localizedMessage ?: "Unknown failure"}",
                    languageCode = currentSettings.preferredLanguage.code
                )
            } finally {
                _isThinking.value = false
            }
        }
    }

    private suspend fun handleAction(
        action: AssistantAction,
        requiresConfirmation: Boolean,
        reason: String,
        expectedPackage: String?
    ) {
        if (requiresConfirmation && action !is AssistantAction.ReadScreen && action !is AssistantAction.ListInstalledApps) {
            _pendingConfirmation.value = PendingConfirmation(
                id = UUID.randomUUID().toString(),
                title = "Confirm JARVIS Action",
                description = reason,
                targetPackage = expectedPackage,
                action = action,
                riskLevel = if (action is AssistantAction.CaptureScreen || action is AssistantAction.TapElement) {
                    RiskLevel.SENSITIVE
                } else {
                    RiskLevel.STANDARD
                }
            )
            chatRepository.logAction(
                actionType = describeAction(action) ?: "ACTION",
                detail = reason,
                status = "AWAITING_CONFIRMATION"
            )
        } else {
            executeActionNow(action)
        }
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            executeActionNow(pending.action)
        }
    }

    fun cancelPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            chatRepository.logAction(
                actionType = describeAction(pending.action) ?: "ACTION",
                detail = "User declined: ${pending.description}",
                status = "DECLINED"
            )
            _statusBannerMessage.value = "Action cancelled by user."
        }
    }

    private suspend fun executeActionNow(action: AssistantAction) {
        val outcome: ActionResult = when (action) {
            is AssistantAction.OpenApp -> appControlManager.launchAppByQuery(action.appQuery)
            is AssistantAction.SearchInApp -> {
                if (action.appQuery == null && uiState.value.isAccessibilityConnected) {
                    val accResult = AccessibilityBridge.inputSearchText(action.searchQuery, null)
                    if (accResult is ActionResult.Success) accResult
                    else appControlManager.searchInApp(null, action.searchQuery)
                } else {
                    appControlManager.searchInApp(action.appQuery, action.searchQuery)
                }
            }
            is AssistantAction.TapElement -> {
                if (!uiState.value.settings.screenContextAllowed) {
                    ActionResult.Failure("Enable Screen Context permission before tapping screen elements.")
                } else {
                    AccessibilityBridge.tapElement(action.targetText, action.expectedPackage)
                }
            }
            is AssistantAction.ScrollScreen -> AccessibilityBridge.scrollScreen(action.direction)
            AssistantAction.NavigateBack -> AccessibilityBridge.navigateBack()
            AssistantAction.NavigateHome -> AccessibilityBridge.navigateHome()
            AssistantAction.ReadScreen -> {
                if (!uiState.value.isAccessibilityConnected) {
                    ActionResult.Failure("Enable JARVIS Accessibility Service in Security settings first.")
                } else if (!uiState.value.settings.screenContextAllowed) {
                    ActionResult.Failure("Enable Screen Context permission in Screen & Apps first.")
                } else {
                    val snap = AccessibilityBridge.refreshSnapshot()
                    if (snap != null) ActionResult.Success("Read ${snap.visibleTexts.size} text items from ${snap.appName}.")
                    else ActionResult.Failure("No active window snapshot available.")
                }
            }
            AssistantAction.CaptureScreen -> {
                _requestScreenCaptureEvent.value = true
                ActionResult.Success("Prompted OS MediaProjection permission for screen capture.")
            }
            AssistantAction.ListInstalledApps -> {
                refreshInstalledApps()
                ActionResult.Success("Found ${uiState.value.installedApps.size} installed launcher apps.")
            }
            AssistantAction.None -> ActionResult.Success("No device action required.")
        }

        val statusLabel = if (outcome is ActionResult.Success) "EXECUTED" else "FAILED"
        val detail = when (outcome) {
            is ActionResult.Success -> outcome.message
            is ActionResult.Failure -> outcome.reason
        }
        chatRepository.logAction(
            actionType = describeAction(action) ?: "DEVICE_ACTION",
            detail = detail,
            status = statusLabel
        )
        _statusBannerMessage.value = detail
    }

    fun analyzeLatestScreenshot() {
        val state = uiState.value
        if (!state.settings.screenContextAllowed) {
            _statusBannerMessage.value = "Enable Screen Context permission before running AI Vision."
            return
        }
        if (state.latestScreenshot == null && state.screenSnapshot == null) {
            _statusBannerMessage.value = "Capture a screen frame or enable Accessibility reader first."
            return
        }
        viewModelScope.launch {
            _isThinking.value = true
            try {
                val result = aiRepository.analyzeScreen(
                    bitmap = state.latestScreenshot,
                    screenSnapshot = state.screenSnapshot,
                    prompt = "Analyze the active screen",
                    preferredLanguage = state.settings.preferredLanguage,
                    isOnline = state.isOnline
                )
                chatRepository.addMessage(
                    isUser = false,
                    text = result.replyText,
                    languageCode = result.detectedLanguage.code,
                    actionLabel = "AI_VISION",
                    isSampleResponse = result.isSampleResponse
                )
                if (state.settings.ttsEnabled) {
                    voiceController.speak(result.replyText, result.detectedLanguage)
                }
                _statusBannerMessage.value = "Screen Vision analysis added to Command Hub."
            } finally {
                _isThinking.value = false
            }
        }
    }

    fun consumeScreenCaptureEvent() {
        _requestScreenCaptureEvent.value = false
    }

    fun requestScreenCaptureWithConsent() {
        _pendingConfirmation.value = PendingConfirmation(
            id = UUID.randomUUID().toString(),
            title = "Screen Capture Permission",
            description = "Allow JARVIS AI to capture one frame of your display via Android MediaProjection? Passwords/OTPs are never read by Accessibility.",
            targetPackage = null,
            action = AssistantAction.CaptureScreen,
            riskLevel = RiskLevel.SENSITIVE
        )
    }

    fun onMediaProjectionDenied() {
        ScreenCaptureRepository.setCaptureError("Screen capture permission denied by user.")
        viewModelScope.launch {
            chatRepository.logAction("MEDIA_PROJECTION", "User cancelled OS screen capture prompt", "DENIED")
        }
    }

    fun toggleVoiceListening() {
        val state = uiState.value
        if (!state.settings.assistantActive) {
            _statusBannerMessage.value = "Start Assistant first before using microphone."
            return
        }
        if (state.isListening) {
            voiceController.stopListeningOnly()
        } else {
            voiceController.startDirectListening(state.settings.preferredLanguage)
        }
    }

    fun toggleAssistantActive() {
        viewModelScope.launch {
            val next = !uiState.value.settings.assistantActive
            settingsRepository.setAssistantActive(next)
            if (!next) {
                triggerEmergencyStop()
            } else {
                _statusBannerMessage.value = "JARVIS AI Assistant activated."
            }
        }
    }

    fun triggerEmergencyStop() {
        activeCommandJob?.cancel()
        _isThinking.value = false
        _pendingConfirmation.value = null
        voiceController.emergencyStopAll()
        try {
            getApplication<Application>().startService(
                ScreenCaptureService.createStopIntent(getApplication())
            )
        } catch (_: Exception) {
        }
        ScreenCaptureRepository.setProjectionActive(false)
        AccessibilityBridge.setMonitoringAllowed(false)

        viewModelScope.launch {
            settingsRepository.setWakeWordEnabled(false)
            settingsRepository.setContinuousConversation(false)
            settingsRepository.setScreenContextAllowed(false)
            settingsRepository.setAssistantActive(false)
            chatRepository.logAction(
                actionType = "EMERGENCY_STOP",
                detail = "Halted microphone, wake-word, TTS, screen monitoring, and active actions.",
                status = "STOPPED"
            )
            _statusBannerMessage.value = "EMERGENCY STOP: All voice, screen, and automation halted."
        }
    }

    fun setLanguage(language: AssistantLanguage) {
        viewModelScope.launch {
            settingsRepository.setPreferredLanguage(language)
        }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setTtsEnabled(enabled)
            if (!enabled) voiceController.emergencyStopAll()
        }
    }

    fun setContinuousConversation(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setContinuousConversation(enabled)
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setWakeWordEnabled(enabled)
            voiceController.setWakeWordMode(enabled)
        }
    }

    fun setScreenContextAllowed(allowed: Boolean) {
        viewModelScope.launch {
            settingsRepository.setScreenContextAllowed(allowed)
            AccessibilityBridge.setMonitoringAllowed(allowed && uiState.value.settings.assistantActive)
            chatRepository.logAction(
                actionType = "SCREEN_CONSENT",
                detail = if (allowed) "User enabled Accessibility screen context" else "User disabled screen context",
                status = if (allowed) "ALLOWED" else "REVOKED"
            )
        }
    }

    fun setConfirmBeforeActions(confirm: Boolean) {
        viewModelScope.launch {
            settingsRepository.setConfirmBeforeActions(confirm)
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                appControlManager.listInstalledApps()
            }
            _installedApps.value = apps
        }
    }

    fun launchInstalledApp(app: InstalledAppInfo) {
        viewModelScope.launch {
            handleAction(
                action = AssistantAction.OpenApp(app.label),
                requiresConfirmation = uiState.value.settings.confirmBeforeActions,
                reason = "Open ${app.label} (${app.packageName})",
                expectedPackage = null
            )
        }
    }

    fun searchInsideApp(app: InstalledAppInfo?, query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            handleAction(
                action = AssistantAction.SearchInApp(app?.label, query),
                requiresConfirmation = uiState.value.settings.confirmBeforeActions,
                reason = "Search \"$query\"${app?.let { " in ${it.label}" } ?: ""}",
                expectedPackage = null
            )
        }
    }

    fun testScroll(direction: ScrollDirection) {
        viewModelScope.launch {
            executeActionNow(AssistantAction.ScrollScreen(direction))
        }
    }

    fun testTapElement(label: String, expectedPackage: String?) {
        viewModelScope.launch {
            handleAction(
                action = AssistantAction.TapElement(label, expectedPackage),
                requiresConfirmation = true,
                reason = "Tap \"$label\" on ${expectedPackage ?: "active window"}",
                expectedPackage = expectedPackage
            )
        }
    }

    fun refreshAccessibilitySnapshot() {
        val snap = AccessibilityBridge.refreshSnapshot()
        _statusBannerMessage.value = if (snap != null) {
            "Scanned ${snap.appName}: ${snap.elements.size} UI elements (${snap.redactedFieldCount} sensitive redacted)."
        } else {
            "Enable Accessibility Service and Screen Context to scan active windows."
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            chatRepository.clearAllHistory()
            _statusBannerMessage.value = "Conversation and security audit logs cleared."
        }
    }

    fun dismissBanner() {
        _statusBannerMessage.value = null
    }

    override fun onCleared() {
        voiceController.release()
        networkMonitor.release()
        super.onCleared()
    }

    private fun describeAction(action: AssistantAction): String? = when (action) {
        is AssistantAction.OpenApp -> "OPEN_APP"
        is AssistantAction.SearchInApp -> "SEARCH_APP"
        is AssistantAction.TapElement -> "TAP_UI"
        is AssistantAction.ScrollScreen -> "SCROLL_${action.direction.name}"
        AssistantAction.ReadScreen -> "READ_SCREEN"
        AssistantAction.CaptureScreen -> "CAPTURE_SCREEN"
        AssistantAction.NavigateBack -> "NAV_BACK"
        AssistantAction.NavigateHome -> "NAV_HOME"
        AssistantAction.ListInstalledApps -> "LIST_APPS"
        AssistantAction.None -> null
    }

    private data class BaseState(
        val settings: JarvisSettings,
        val messages: List<ChatMessageEntity>,
        val logs: List<ActionLogEntity>,
        val isOnline: Boolean,
        val isThinking: Boolean
    )

    private data class VoiceFlags(
        val isListening: Boolean,
        val isWakeStandby: Boolean,
        val isSpeaking: Boolean,
        val rmsLevel: Float
    )

    private data class VoiceState(
        val isListening: Boolean,
        val isWakeStandby: Boolean,
        val isSpeaking: Boolean,
        val rmsLevel: Float,
        val partialTranscript: String,
        val voiceError: String?
    )

    private data class ScreenState(
        val isAccessibilityConnected: Boolean,
        val isScreenMonitoringActive: Boolean,
        val screenSnapshot: ScreenSnapshot?,
        val isProjectionActive: Boolean,
        val latestScreenshot: Bitmap?,
        val captureError: String?
    )
}
