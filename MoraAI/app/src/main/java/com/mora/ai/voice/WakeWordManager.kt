package com.mora.ai.voice

import android.content.Context
import android.util.Log

/**
 * WakeWordManager.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Architecture placeholder for wake-word detection.
 *
 * CURRENT STATE: Placeholder with documented integration path.
 * Push-to-talk (SpeechRecognitionManager) works without this.
 *
 * ── HOW TO ACTIVATE WAKE WORD ──────────────────────────────────────
 *
 * RECOMMENDED LIBRARY: Picovoice Porcupine
 * Website: https://picovoice.ai/
 * Free tier: 3 months free, personal use
 * On-device: Runs 100% offline — no audio sent to servers
 *
 * STEP 1: Add dependency to app/build.gradle.kts:
 *   implementation("ai.picovoice:porcupine-android:3.0.1")
 *
 * STEP 2: Get a free AccessKey from https://console.picovoice.ai/
 *
 * STEP 3: Replace this placeholder with real Porcupine code:
 *
 * ```kotlin
 * private var porcupine: Porcupine? = null
 *
 * fun start() {
 *     porcupine = Porcupine.Builder()
 *         .setAccessKey("YOUR_PICOVOICE_KEY")
 *         .setKeyword(Porcupine.BuiltInKeyword.HEY_SIRI) // or custom
 *         .build(context)
 *
 *     // Run detection in a background thread
 *     thread {
 *         val recorder = AudioRecord(...)
 *         recorder.startRecording()
 *         val pcm = ShortArray(porcupine!!.frameLength)
 *         while (isRunning) {
 *             recorder.read(pcm, 0, pcm.size)
 *             val keywordIndex = porcupine!!.process(pcm)
 *             if (keywordIndex >= 0) {
 *                 onWakeWordDetected?.invoke()
 *             }
 *         }
 *     }
 * }
 * ```
 *
 * STEP 4: Wire it in AssistantViewModel:
 * ```kotlin
 * wakeWordManager.onWakeWordDetected = { startListening() }
 * wakeWordManager.start()
 * ```
 *
 * BATTERY NOTE:
 * Porcupine uses ~1–2% CPU for continuous listening.
 * It is far more efficient than running SpeechRecognizer continuously.
 * Always stop it in onCleared() to release resources.
 *
 * ALTERNATIVE: Snowboy (deprecated but still works), Vosk (open-source)
 * ═══════════════════════════════════════════════════════════════════════
 */
class WakeWordManager(private val context: Context) {

    /** Called when the wake word is detected — trigger STT from here */
    var onWakeWordDetected: (() -> Unit)? = null

    private var isRunning = false

    /**
     * Start wake word detection.
     * Currently a no-op placeholder — see integration guide above.
     */
    fun start() {
        if (isRunning) return
        Log.d(TAG, "WakeWordManager: placeholder — integrate Porcupine to enable")
        isRunning = true
        // TODO: Replace with Porcupine.Builder().build(context) and audio loop
    }

    /**
     * Stop wake word detection and release audio resources.
     * MUST be called when service is destroyed.
     */
    fun stop() {
        isRunning = false
        Log.d(TAG, "WakeWordManager stopped")
        // TODO: porcupine?.delete(); recorder?.stop()
    }

    companion object {
        private const val TAG = "MoraWakeWord"
    }
}
