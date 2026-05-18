package com.mora.ai.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mora.ai.BuildConfig
import com.mora.ai.ai.AIRepository
import com.mora.ai.ai.GeminiClient
import com.mora.ai.ai.OpenAIClient
import com.mora.ai.animation.CharacterAnimator
import com.mora.ai.animation.CharacterState
import com.mora.ai.voice.SpeechRecognitionManager
import com.mora.ai.voice.TextToSpeechManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Represents a single message in the conversation history shown in the overlay UI.
 * @param id Unique ID for Compose list key — prevents recomposition flicker.
 * @param isUser true = right-aligned purple bubble; false = left-aligned Mora bubble.
 */
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean
)

/**
 * AssistantViewModel.kt
 * ═══════════════════════════════════════════════════════════════════════
 * The central MVVM ViewModel that coordinates:
 * • Voice input (SpeechRecognitionManager)
 * • AI processing (AIRepository)
 * • Voice output (TextToSpeechManager)
 * • Character animation states (CharacterState)
 * • UI state (loading, transcript, response)
 *
 * FLOW OF ONE INTERACTION:
 * 1. User presses talk button → startListening()
 * 2. STT captures speech → onResult() fires
 * 3. _characterState → Thinking
 * 4. AIRepository.chat(transcript) called
 * 5. Response received → _characterState → Speaking
 * 6. TTS speaks response
 * 7. TTS done → _characterState → Happy then → Idle
 * 8. Sleep timer resets
 *
 * WHY AndroidViewModel?
 * Needs Application context to instantiate TTS, STT, and AI clients.
 * The ViewModel survives config changes (rotation), so we init once.
 * ═══════════════════════════════════════════════════════════════════════
 */
class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    // ─────────────────────────────────────────────────────────────────
    // State Flows (observed by Compose UI)
    // ─────────────────────────────────────────────────────────────────

    private val _characterState = MutableStateFlow<CharacterState>(CharacterState.Idle)
    val characterState: StateFlow<CharacterState> = _characterState.asStateFlow()

    /** What the user just said (shown in speech bubble) */
    private val _userTranscript = MutableStateFlow("")
    val userTranscript: StateFlow<String> = _userTranscript.asStateFlow()

    /** Current partial transcript (shown while listening) */
    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    /** Mora's last response */
    private val _assistantResponse = MutableStateFlow("")
    val assistantResponse: StateFlow<String> = _assistantResponse.asStateFlow()

    /** True while waiting for AI response */
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /** True while actively listening to microphone */
    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    /** Error messages to display to user */
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    /** Scrollable conversation history shown in the overlay chat panel */
    private val _chatHistory = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatHistory: StateFlow<List<ChatMessage>> = _chatHistory.asStateFlow()

    /** Whether the overlay is minimized */
    private val _isMinimized = MutableStateFlow(false)
    val isMinimized: StateFlow<Boolean> = _isMinimized.asStateFlow()

    // ─────────────────────────────────────────────────────────────────
    // Core components
    // ─────────────────────────────────────────────────────────────────

    val characterAnimator = CharacterAnimator(application)

    private val speechManager = SpeechRecognitionManager(application)
    private val ttsManager = TextToSpeechManager(application)

    private val prefs =
    application.getSharedPreferences("mora_settings", Application.MODE_PRIVATE)

    private val geminiKey =
    prefs.getString("gemini_api_key", "") ?: ""

    private val openAiKey =
    prefs.getString("openai_api_key", "") ?: ""

    private val aiRepository = AIRepository(
    openAIClient =
        if (openAiKey.isNotBlank())
            OpenAIClient(openAiKey)
        else null,

    geminiClient =
        if (geminiKey.isNotBlank())
            GeminiClient(geminiKey)
        else null
)

    // Sleep timer job — cancelled on any interaction
    private var sleepTimerJob: Job? = null

    // ─────────────────────────────────────────────────────────────────
    // Initialization
    // ─────────────────────────────────────────────────────────────────

    init {
        initializeTTS()
        initializeSTT()
        resetSleepTimer()
    }

    private fun initializeTTS() {
        ttsManager.initialize(
            onReady = {
                Log.d(TAG, "TTS ready")
            },
            onError = { error ->
                Log.e(TAG, "TTS init error: $error")
                _errorMessage.value = error
            }
        )

        ttsManager.onSpeakingStarted = { _ ->
            _characterState.value = CharacterState.Speaking(_assistantResponse.value)
        }

        ttsManager.onSpeakingFinished = { _ ->
            viewModelScope.launch {
                // Use EmotionEngine to pick the post-speech state
                val nextState = com.mora.ai.animation.EmotionEngine
                    .detectEmotion(_assistantResponse.value)
                _characterState.value = nextState
                if (nextState != CharacterState.Idle) {
                    delay(1200)
                    _characterState.value = CharacterState.Idle
                }
            }
        }
    }

    private fun initializeSTT() {
        speechManager.initialize()

        speechManager.onListeningStarted = {
            _isListening.value = true
            _characterState.value = CharacterState.Idle  // Ear perked
            _partialTranscript.value = ""
        }

        speechManager.onListeningEnded = {
            _isListening.value = false
        }

        speechManager.onPartialResult = { partial ->
            _partialTranscript.value = partial
        }

        speechManager.onResult = { transcript ->
            _userTranscript.value = transcript
            _partialTranscript.value = ""
            onSpeechResult(transcript)
        }

        speechManager.onError = { errorCode, message ->
            _isListening.value = false
            _isLoading.value = false
            _characterState.value = CharacterState.Idle

            // Don't show error for "no match" — it's common and not alarming
            if (errorCode != android.speech.SpeechRecognizer.ERROR_NO_MATCH &&
                errorCode != android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                _errorMessage.value = message
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────
    // Public Actions (called from UI)
    // ─────────────────────────────────────────────────────────────────

    /** Called when push-to-talk button is pressed */
    fun startListening() {
        if (_isLoading.value) return  // Don't interrupt while AI is thinking
        ttsManager.stop()              // Stop any current speech
        resetSleepTimer()
        speechManager.startListening()
        _errorMessage.value = null
    }

    /** Called when push-to-talk button is released */
    fun stopListening() {
        speechManager.stopListening()
    }

    /** Called when character is tapped */
    fun onCharacterTapped() {
        resetSleepTimer()
        viewModelScope.launch {
            _characterState.value = CharacterState.Tapped
            delay(CharacterAnimator.TAPPED_ANIM_DURATION_MS)
            if (_characterState.value == CharacterState.Tapped) {
                _characterState.value = CharacterState.Idle
            }
        }
    }

    /** Toggle between minimized and full overlay */
    fun toggleMinimize() {
        _isMinimized.value = !_isMinimized.value
        resetSleepTimer()
    }

    /** Clear error message after it's been shown */
    fun clearError() {
        _errorMessage.value = null
    }

    /** Manually send a text message (for typed input) */
    fun sendTextMessage(text: String) {
        if (text.isBlank()) return
        _userTranscript.value = text
        onSpeechResult(text)
    }

    // ─────────────────────────────────────────────────────────────────
    // Internal Processing
    // ─────────────────────────────────────────────────────────────────

    /**
     * Core interaction pipeline:
     * User speech → AI → TTS
     */
    private fun onSpeechResult(transcript: String) {
        viewModelScope.launch {
            resetSleepTimer()

            // Append user message to visible chat history
            _chatHistory.value = _chatHistory.value +
                    ChatMessage(text = transcript, isUser = true)

            _isLoading.value = true
            _characterState.value = CharacterState.Thinking

            val response = aiRepository.chat(transcript)

            // Append Mora response to chat history
            _chatHistory.value = _chatHistory.value +
                    ChatMessage(text = response, isUser = false)

            _assistantResponse.value = response
            _isLoading.value = false

            // Speak the response — TTS callbacks handle state transitions
            ttsManager.speak(response)
        }
    }

    /**
     * Sleep timer: after [CharacterState.SLEEP_TIMEOUT_MS] of inactivity,
     * character enters sleeping state (less battery, less visual noise).
     */
    private fun resetSleepTimer() {
        sleepTimerJob?.cancel()
        if (_characterState.value == CharacterState.Sleeping) {
            _characterState.value = CharacterState.Idle
        }
        sleepTimerJob = viewModelScope.launch {
            delay(CharacterState.SLEEP_TIMEOUT_MS)
            if (!_isListening.value && !_isLoading.value) {
                _characterState.value = CharacterState.Sleeping
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────
    // Lifecycle
    // ─────────────────────────────────────────────────────────────────

    override fun onCleared() {
        super.onCleared()
        sleepTimerJob?.cancel()
        speechManager.destroy()
        ttsManager.shutdown()
        Log.d(TAG, "ViewModel cleared — resources released")
    }

    companion object {
        private const val TAG = "MoraViewModel"
    }
}
