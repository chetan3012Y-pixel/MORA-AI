package com.mora.ai.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * SpeechRecognitionManager.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Manages Android's on-device speech recognition.
 *
 * ANDROID SPEECHRECOGNIZER NOTES:
 * • SpeechRecognizer MUST be created on the main thread
 * • One SpeechRecognizer instance per app — don't create multiple
 * • Call startListening() only after previous session is done
 * • RECORD_AUDIO permission must be granted at runtime before use
 * • On emulator: Google Speech Service may not work — test on real device
 *
 * PUSH-TO-TALK vs ALWAYS-ON:
 * • Push-to-Talk: User holds button → startListening() → releases → stopListening()
 * • Always-On (wake word): Continuously restart after each session ends.
 *   This drains battery — use wake word library (Picovoice Porcupine) instead.
 *
 * ERROR CODES:
 * • ERROR_NO_MATCH (7): Speech detected but not recognized
 * • ERROR_SPEECH_TIMEOUT (6): No speech input detected
 * • ERROR_RECOGNIZER_BUSY (8): Previous session still active
 * • ERROR_INSUFFICIENT_PERMISSIONS (9): No RECORD_AUDIO permission
 * ═══════════════════════════════════════════════════════════════════════
 */
class SpeechRecognitionManager(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null

    // Callbacks for the UI/ViewModel
    var onPartialResult: ((String) -> Unit)? = null
    var onResult: ((String) -> Unit)? = null
    var onError: ((Int, String) -> Unit)? = null
    var onListeningStarted: (() -> Unit)? = null
    var onListeningEnded: (() -> Unit)? = null

    private var isListening = false

    /**
     * Initialize SpeechRecognizer. MUST be called on main thread.
     * Call this once when the service starts.
     */
    fun initialize() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Log.e(TAG, "Speech recognition not available on this device")
            onError?.invoke(-1, "Speech recognition not available")
            return
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(recognitionListener)
        }
        Log.d(TAG, "SpeechRecognizer initialized")
    }

    /**
     * Starts listening for speech input.
     * Call this on push-to-talk button press.
     *
     * The recognizer will automatically stop after silence is detected,
     * or you can call stopListening() manually.
     */
    fun startListening() {
        if (isListening) {
            Log.w(TAG, "Already listening — stopping first")
            stopListening()
            return
        }

        val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            // Use online recognition (better accuracy, requires internet)
            // Switch to EXTRA_PREFER_OFFLINE for privacy-sensitive use
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            // Show partial results as user speaks
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            // Language of speech
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            // Max number of recognition results to return (take the best = index 0)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // Prompt shown in Google's recognition UI (if using Dialog mode)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Listening...")
            // Wait up to 5 seconds for speech to start
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
        }

        try {
            speechRecognizer?.startListening(recognizerIntent)
            isListening = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start listening: ${e.message}")
            isListening = false
            onError?.invoke(-1, "Failed to start speech recognition")
        }
    }

    /**
     * Manually stops listening.
     * Call this on push-to-talk button release.
     * The recognizer will finalize and return the best result via onResult.
     */
    fun stopListening() {
        speechRecognizer?.stopListening()
        isListening = false
    }

    /**
     * Cancels current listening session without returning results.
     */
    fun cancelListening() {
        speechRecognizer?.cancel()
        isListening = false
    }

    /** @return true if currently in a listening session */
    fun isListening(): Boolean = isListening

    /**
     * MUST call this when the service is destroyed.
     * SpeechRecognizer holds native resources — must be explicitly destroyed.
     */
    fun destroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        isListening = false
    }

    // ─────────────────────────────────────────────────────────────────
    // RecognitionListener — all callbacks happen on main thread
    // ─────────────────────────────────────────────────────────────────

    private val recognitionListener = object : RecognitionListener {

        override fun onReadyForSpeech(params: Bundle?) {
            Log.d(TAG, "Ready for speech")
            onListeningStarted?.invoke()
        }

        override fun onBeginningOfSpeech() {
            Log.d(TAG, "Speech started")
        }

        override fun onRmsChanged(rmsdB: Float) {
            // Volume level changed — use for audio visualizer in future
            // rmsdB range: typically -2.0 to 10.0 dB
        }

        override fun onBufferReceived(buffer: ByteArray?) {
            // Raw audio buffer — use for custom processing in future
        }

        override fun onEndOfSpeech() {
            Log.d(TAG, "Speech ended — waiting for result")
            isListening = false
            onListeningEnded?.invoke()
        }

        override fun onError(error: Int) {
            isListening = false
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                SpeechRecognizer.ERROR_CLIENT -> "Client side error"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "No RECORD_AUDIO permission"
                SpeechRecognizer.ERROR_NETWORK -> "Network error"
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                SpeechRecognizer.ERROR_NO_MATCH -> "No speech matched"
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy"
                SpeechRecognizer.ERROR_SERVER -> "Server error"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input"
                else -> "Unknown error: $error"
            }
            Log.e(TAG, "Speech error: $message")
            onError?.invoke(error, message)
        }

        override fun onResults(results: Bundle?) {
            isListening = false
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            if (!matches.isNullOrEmpty()) {
                val bestResult = matches[0]
                Log.d(TAG, "Final result: $bestResult")
                onResult?.invoke(bestResult)
            } else {
                onError?.invoke(SpeechRecognizer.ERROR_NO_MATCH, "No recognition results")
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
            if (!partial.isNullOrBlank()) {
                Log.d(TAG, "Partial: $partial")
                onPartialResult?.invoke(partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {
            // Reserved for future use by Google
        }
    }

    companion object {
        private const val TAG = "MoraSTT"
    }
}
