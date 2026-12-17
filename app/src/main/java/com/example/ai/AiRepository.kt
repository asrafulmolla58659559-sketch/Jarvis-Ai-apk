package com.example.ai

import android.graphics.Bitmap
import com.example.domain.model.AssistantAction
import com.example.domain.model.AssistantLanguage
import com.example.domain.model.ScreenSnapshot

data class ConversationTurn(
    val isUser: Boolean,
    val text: String,
    val language: AssistantLanguage
)

data class JarvisBrainResult(
    val replyText: String,
    val detectedLanguage: AssistantLanguage,
    val action: AssistantAction = AssistantAction.None,
    val requiresConfirmation: Boolean = false,
    val confirmationReason: String? = null,
    val isSensitiveBlocked: Boolean = false,
    val isSampleResponse: Boolean = true
)

/**
 * Single repository boundary for all AI reasoning and multimodal screen vision calls.
 * When Firebase AI Logic is enabled, a FirebaseAiRepository implementation can replace
 * PlaceholderAiRepository without changing ViewModels or UI layers.
 */
interface AiRepository {
    suspend fun processCommand(
        userMessage: String,
        preferredLanguage: AssistantLanguage,
        history: List<ConversationTurn>,
        screenSnapshot: ScreenSnapshot?,
        isOnline: Boolean
    ): JarvisBrainResult

    suspend fun analyzeScreen(
        bitmap: Bitmap?,
        screenSnapshot: ScreenSnapshot?,
        prompt: String,
        preferredLanguage: AssistantLanguage,
        isOnline: Boolean
    ): JarvisBrainResult
}
