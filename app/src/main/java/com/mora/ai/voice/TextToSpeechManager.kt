package com.mora.ai.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.UUID

/**
 * TextToSpeechManager.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Wraps Android's TextToSpeech engine with coroutine-friendly callbacks.
 *
 * INITIALIZATION:
 * TTS is async — the engine isn't ready until onInit() fires.
 * We use a callback-based pattern: initialize() → onReady lambda.
 *
 * ANDROID TTS NOTES:
 * • Default engine varies by device (Google TTS, Samsung TTS, etc.)
 * • Locale must be set after init — doing it before crashes silently
 * • utteranceId is required for UtteranceProgressListener callbacks
 * • On some devices, language availability returns LANG_MISSING_DATA
 *   — user needs to install language pack from Settings > TTS settings
 *
 * VOLUME / PITCH:
 * • Speech rate: 1.0 = normal, 0.5 = slow, 1.5 = fast
 * • Pitch: 1.0 = normal, 2.0 = high-pitched (anime-ish)
 * • Adjust for character personality
 * ═══════════════════════════════════════════════════════════════════════
 */
class TextToSpeechManager(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var isReady = false

    // Listener for speaking state changes (used to drive character animation)
    var onSpeakingStarted: ((utteranceId: String) -> Unit)? = null
    var onSpeakingFinished: ((utteranceId: String) -> Unit)? = null
    var onSpeakingError: ((utteranceId: String) -> Unit)? = null

    /**
     * Initializes the TTS engine asynchronously.
     * @param onReady Called when TTS is initialized and ready to speak.
     * @param onError Called if TTS initialization fails.
     */
    fun initialize(onReady: () -> Unit, onError: (String) -> Unit = {}) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                configureTTS()
                isReady = true
                onReady()
            } else {
                Log.e(TAG, "TTS initialization failed with status: $status")
                onError("TTS initialization failed. Check if a TTS engine is installed.")
            }
        }
    }

    /**
     * Configure voice parameters after TTS engine is ready.
     * Language, pitch, and speed are set here.
     */
    private fun configureTTS() {
        val ttsEngine = tts ?: return

        // Set language — use device default if target locale not available
        val result = ttsEngine.setLanguage(Locale.US)
        if (result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w(TAG, "Language not supported — falling back to default")
            ttsEngine.setLanguage(Locale.getDefault())
        }

        // Slightly higher pitch = more anime-like voice character
        ttsEngine.setPitch(1.1f)

        // Slightly slower rate for clarity
        ttsEngine.setSpeechRate(0.95f)

        // Register progress listener to drive character animations
        ttsEngine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) {
                onSpeakingStarted?.invoke(utteranceId)
            }

            override fun onDone(utteranceId: String) {
                onSpeakingFinished?.invoke(utteranceId)
            }

            @Deprecated("Deprecated in API 21, still needed for compatibility")
            override fun onError(utteranceId: String) {
                onSpeakingError?.invoke(utteranceId)
            }

            // API 21+ error callback with error code
            override fun onError(utteranceId: String, errorCode: Int) {
                Log.e(TAG, "TTS error $errorCode for utterance: $utteranceId")
                onSpeakingError?.invoke(utteranceId)
            }
        })
    }

    /**
     * Speaks the given text aloud.
     * @param text The text to be spoken by the TTS engine.
     * @param queueMode QUEUE_FLUSH (interrupt current) or QUEUE_ADD (queue after current)
     * @return The utteranceId for tracking, or null if not ready.
     */
    fun speak(
        text: String,
        queueMode: Int = TextToSpeech.QUEUE_FLUSH
    ): String? {
        if (!isReady || tts == null) {
            Log.w(TAG, "TTS not ready — cannot speak: $text")
            return null
        }

        val utteranceId = UUID.randomUUID().toString()

        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
        }

        val result = tts?.speak(text, queueMode, params, utteranceId)

        return if (result == TextToSpeech.SUCCESS) utteranceId else null
    }

    /**
     * Immediately stops any current speech.
     */
    fun stop() {
        tts?.stop()
    }

    /**
     * @return true if TTS is currently speaking
     */
    fun isSpeaking(): Boolean = tts?.isSpeaking == true

    /**
     * MUST be called when the service/activity is destroyed.
     * Failing to call this leaks the TTS engine connection.
     */
    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }

    companion object {
        private const val TAG = "MoraTTS"
    }
}
