package com.example.domain.model

enum class AssistantLanguage(
    val code: String,
    val label: String,
    val nativeLabel: String,
    val localeTag: String
) {
    AUTO("auto", "Auto", "Auto", "en-IN"),
    ENGLISH("en", "English", "EN", "en-IN"),
    HINDI("hi", "Hindi", "हिन्दी", "hi-IN"),
    BENGALI("bn", "Bengali", "বাংলা", "bn-IN")
}

enum class OrbState {
    IDLE,
    WAKE_WORD_STANDBY,
    LISTENING,
    THINKING,
    SPEAKING,
    STOPPED
}

enum class ScrollDirection {
    DOWN,
    UP
}

enum class RiskLevel {
    STANDARD,
    SENSITIVE
}

sealed interface AssistantAction {
    data class OpenApp(val appQuery: String) : AssistantAction
    data class SearchInApp(val appQuery: String?, val searchQuery: String) : AssistantAction
    data class TapElement(val targetText: String, val expectedPackage: String? = null) : AssistantAction
    data class ScrollScreen(val direction: ScrollDirection) : AssistantAction
    data object ReadScreen : AssistantAction
    data object CaptureScreen : AssistantAction
    data object NavigateBack : AssistantAction
    data object NavigateHome : AssistantAction
    data object ListInstalledApps : AssistantAction
    data object None : AssistantAction
}

data class PendingConfirmation(
    val id: String,
    val title: String,
    val description: String,
    val targetPackage: String?,
    val action: AssistantAction,
    val riskLevel: RiskLevel
)

data class UiElementNode(
    val id: String,
    val text: String,
    val contentDescription: String,
    val className: String,
    val isClickable: Boolean,
    val isScrollable: Boolean,
    val isEditable: Boolean,
    val boundsCenterX: Int,
    val boundsCenterY: Int
) {
    val displayLabel: String
        get() = text.ifBlank { contentDescription }.ifBlank { className.substringAfterLast('.') }
}

data class ScreenSnapshot(
    val packageName: String,
    val appName: String,
    val timestamp: Long,
    val visibleTexts: List<String>,
    val elements: List<UiElementNode>,
    val redactedFieldCount: Int
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)

data class JarvisSettings(
    val assistantActive: Boolean = true,
    val preferredLanguage: AssistantLanguage = AssistantLanguage.AUTO,
    val ttsEnabled: Boolean = true,
    val continuousConversation: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val screenContextAllowed: Boolean = false,
    val confirmBeforeActions: Boolean = true
)
