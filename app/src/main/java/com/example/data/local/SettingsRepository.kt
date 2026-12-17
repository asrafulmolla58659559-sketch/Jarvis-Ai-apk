package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AssistantLanguage
import com.example.domain.model.JarvisSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ASSISTANT_ACTIVE = booleanPreferencesKey("assistant_active")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val CONTINUOUS_CONVERSATION = booleanPreferencesKey("continuous_conversation")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val SCREEN_CONTEXT_ALLOWED = booleanPreferencesKey("screen_context_allowed")
        val CONFIRM_BEFORE_ACTIONS = booleanPreferencesKey("confirm_before_actions")
    }

    val settings: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        val langCode = prefs[Keys.PREFERRED_LANGUAGE] ?: AssistantLanguage.AUTO.code
        val lang = AssistantLanguage.entries.firstOrNull { it.code == langCode } ?: AssistantLanguage.AUTO
        JarvisSettings(
            assistantActive = prefs[Keys.ASSISTANT_ACTIVE] ?: true,
            preferredLanguage = lang,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            continuousConversation = prefs[Keys.CONTINUOUS_CONVERSATION] ?: false,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            screenContextAllowed = prefs[Keys.SCREEN_CONTEXT_ALLOWED] ?: false,
            confirmBeforeActions = prefs[Keys.CONFIRM_BEFORE_ACTIONS] ?: true
        )
    }

    suspend fun setAssistantActive(active: Boolean) {
        context.jarvisDataStore.edit { it[Keys.ASSISTANT_ACTIVE] = active }
    }

    suspend fun setPreferredLanguage(language: AssistantLanguage) {
        context.jarvisDataStore.edit { it[Keys.PREFERRED_LANGUAGE] = language.code }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setContinuousConversation(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.CONTINUOUS_CONVERSATION] = enabled }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setScreenContextAllowed(allowed: Boolean) {
        context.jarvisDataStore.edit { it[Keys.SCREEN_CONTEXT_ALLOWED] = allowed }
    }

    suspend fun setConfirmBeforeActions(confirm: Boolean) {
        context.jarvisDataStore.edit { it[Keys.CONFIRM_BEFORE_ACTIONS] = confirm }
    }
}
