package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import com.example.domain.model.AssistantLanguage
import com.example.service.VoiceSessionService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class VoiceController(
    private val context: Context,
    private val onCommandRecognized: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isWakeStandby = MutableStateFlow(false)
    val isWakeStandby: StateFlow<Boolean> = _isWakeStandby.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private var wakeModeActive = false
    private var continuousModeActive = false
    private var currentLanguage: AssistantLanguage = AssistantLanguage.AUTO
    private var hasPermissionProvider: () -> Boolean = {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        mainHandler.post {
                            if (continuousModeActive && !_isListening.value) {
                                startDirectListening(currentLanguage)
                            } else if (wakeModeActive && !_isListening.value) {
                                startWakeWordCycle()
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
            }
        }
    }

    fun updateLanguage(language: AssistantLanguage) {
        currentLanguage = language
    }

    fun updateContinuousMode(enabled: Boolean) {
        continuousModeActive = enabled
    }

    fun setWakeWordMode(enabled: Boolean) {
        wakeModeActive = enabled
        if (enabled) {
            if (!hasPermissionProvider()) {
                _voiceError.value = "Microphone permission required for 'Hey JARVIS' wake word."
                wakeModeActive = false
                _isWakeStandby.value = false
                return
            }
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _voiceError.value = "Speech recognition service is unavailable on this device."
                wakeModeActive = false
                _isWakeStandby.value = false
                return
            }
            safeStartVoiceForegroundService()
            _isWakeStandby.value = true
            startWakeWordCycle()
        } else {
            _isWakeStandby.value = false
            if (!_isListening.value) {
                VoiceSessionService.stop(context)
            }
        }
    }

    fun startDirectListening(language: AssistantLanguage = currentLanguage) {
        currentLanguage = language
        _voiceError.value = null
        if (!hasPermissionProvider()) {
            _voiceError.value = "Microphone permission is required for voice commands."
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _voiceError.value = "Speech recognition is not available on this device/emulator."
            return
        }
        mainHandler.post {
            safeStartVoiceForegroundService()
            _isWakeStandby.value = false
            beginRecognition(isWakeAttempt = false)
        }
    }

    private fun startWakeWordCycle() {
        if (!wakeModeActive || _isSpeaking.value) return
        mainHandler.postDelayed({
            if (wakeModeActive && !_isListening.value && !_isSpeaking.value) {
                _isWakeStandby.value = true
                beginRecognition(isWakeAttempt = true)
            }
        }, 400L)
    }

    private fun beginRecognition(isWakeAttempt: Boolean) {
        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = !isWakeAttempt
                    _voiceError.value = null
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _rmsLevel.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _rmsLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _rmsLevel.value = 0f
                    _partialTranscript.value = ""
                    if (isWakeAttempt && wakeModeActive &&
                        (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                    ) {
                        startWakeWordCycle()
                    } else if (!isWakeAttempt) {
                        _voiceError.value = mapSpeechError(error)
                        if (wakeModeActive) startWakeWordCycle()
                    }
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _rmsLevel.value = 0f
                    _partialTranscript.value = ""
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (spoken.isBlank()) {
                        if (wakeModeActive) startWakeWordCycle()
                        return
                    }

                    if (isWakeAttempt) {
                        val afterWake = extractCommandAfterWakeWord(spoken)
                        if (afterWake != null) {
                            if (afterWake.isBlank()) {
                                speak("Yes, I am listening.", AssistantLanguage.ENGLISH)
                                startDirectListening(currentLanguage)
                            } else {
                                onCommandRecognized(afterWake)
                            }
                        } else if (wakeModeActive) {
                            startWakeWordCycle()
                        }
                    } else {
                        onCommandRecognized(spoken)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (!isWakeAttempt) {
                        _partialTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguage.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            _isWakeStandby.value = false
            _voiceError.value = e.localizedMessage ?: "Failed to start voice recognition."
        }
    }

    fun speak(text: String, language: AssistantLanguage) {
        if (!ttsReady) return
        val cleanText = text
            .replace(Regex("\\[Sample AI[^\\]]*\\]\\s*"), "")
            .trim()
        if (cleanText.isBlank()) return

        val locale = when (language) {
            AssistantLanguage.HINDI -> Locale.forLanguageTag("hi-IN")
            AssistantLanguage.BENGALI -> Locale.forLanguageTag("bn-IN")
            else -> Locale.forLanguageTag("en-IN")
        }
        tts?.language = locale
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopListeningOnly() {
        mainHandler.post {
            _isListening.value = false
            _rmsLevel.value = 0f
            _partialTranscript.value = ""
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            if (!wakeModeActive) {
                VoiceSessionService.stop(context)
            }
        }
    }

    fun emergencyStopAll() {
        wakeModeActive = false
        continuousModeActive = false
        mainHandler.post {
            _isListening.value = false
            _isWakeStandby.value = false
            _isSpeaking.value = false
            _rmsLevel.value = 0f
            _partialTranscript.value = ""
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
            speechRecognizer = null
            tts?.stop()
            VoiceSessionService.stop(context)
        }
    }

    fun release() {
        emergencyStopAll()
        tts?.shutdown()
        tts = null
    }

    private fun extractCommandAfterWakeWord(spoken: String): String? {
        val lower = spoken.lowercase()
        val wakePhrases = listOf("hey jarvis", "ok jarvis", "jarvis", "হে জার্ভিস", "জার্ভিস", "हे जार्विस", "जार्विस")
        for (phrase in wakePhrases) {
            val idx = lower.indexOf(phrase)
            if (idx >= 0) {
                return spoken.substring(idx + phrase.length).trim(' ', ',', '.', '!', '?')
            }
        }
        return null
    }

    private fun safeStartVoiceForegroundService() {
        try {
            VoiceSessionService.start(context)
        } catch (_: Exception) {
            // Avoid crashing if foreground service start is restricted in background
        }
    }

    private fun mapSpeechError(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Network unavailable for cloud speech recognition."
        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic to try again."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission not granted."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy."
        else -> "Voice recognition unavailable (code $code)."
    }
}
