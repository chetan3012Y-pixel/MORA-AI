package com.mora.ai.animation

/**
 * EmotionEngine.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Maps AI response text to a [CharacterState] based on keyword detection.
 *
 * This is a lightweight rule-based approach. No ML model required.
 * For richer emotion detection, run the AI response through a sentiment
 * classification prompt before displaying.
 *
 * USAGE in AssistantViewModel:
 *   val emotion = EmotionEngine.detectEmotion(aiResponse)
 *   _characterState.value = CharacterState.Speaking(aiResponse)
 *   // After TTS finishes:
 *   _characterState.value = emotion  // transition to detected emotion
 *
 * UPGRADE PATH — Prompt-based classification:
 *   val emotionPrompt = "Classify this text as ONE of: happy, thinking,
 *     neutral. Reply only with the word. Text: \"$response\""
 *   val label = aiRepository.classify(emotionPrompt)  // fast, cheap call
 * ═══════════════════════════════════════════════════════════════════════
 */
object EmotionEngine {

    /**
     * Detects the dominant emotion from an AI response string.
     * Returns the [CharacterState] the character should transition to
     * AFTER speaking the response.
     */
    fun detectEmotion(text: String): CharacterState {
        val lower = text.lowercase()

        return when {
            // Happy / positive signals
            lower.containsAny(
                "haha", "hehe", "yay", "great", "wonderful", "amazing",
                "love", "happy", "excited", "fun", "awesome", "sure!"
            ) -> CharacterState.Happy

            // Thinking / uncertain signals
            lower.containsAny(
                "hmm", "let me think", "i think", "perhaps", "maybe",
                "i'm not sure", "interesting", "actually", "well,"
            ) -> CharacterState.Thinking

            // Default: return to idle after speaking
            else -> CharacterState.Idle
        }
    }

    /**
     * Extension helper — returns true if string contains any of the keywords.
     */
    private fun String.containsAny(vararg keywords: String): Boolean {
        return keywords.any { this.contains(it) }
    }
}
