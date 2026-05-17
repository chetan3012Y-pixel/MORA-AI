package com.mora.ai.ai

import android.util.Log

/**
 * AIRepository.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Repository layer that abstracts which AI provider is active.
 *
 * DESIGN PATTERN: Repository Pattern
 * The ViewModel only knows about AIRepository, not the specific clients.
 * This makes it trivial to:
 * • Switch providers (OpenAI → Gemini) without changing ViewModel
 * • Add new providers (local Llama, Claude, etc.) in future
 * • Mock the repository for unit tests
 *
 * CONVERSATION HISTORY:
 * The repository maintains message history so the AI has context.
 * History is stored in memory — lost when service is killed.
 * For persistent memory: save to Room database (future feature).
 *
 * PROVIDER SELECTION:
 * Controlled by [activeProvider]. In future, expose this setting
 * in the UI so the user can choose their preferred AI.
 * ═══════════════════════════════════════════════════════════════════════
 */
class AIRepository(
    private val openAIClient: OpenAIClient?,
    private val geminiClient: GeminiClient?
) {

    enum class Provider { OPENAI, GEMINI }

    // Currently active provider — change to GEMINI if using Google API
    var activeProvider: Provider = if (openAIClient != null) Provider.OPENAI else Provider.GEMINI

    // In-memory conversation history for context
    private val openAIHistory = mutableListOf<OpenAIClient.ChatMessage>()
    private val geminiHistory = mutableListOf<GeminiClient.GeminiMessage>()

    /**
     * Sends a message to the active AI provider and returns the response.
     * Automatically maintains conversation history for context.
     *
     * @param userInput The raw text from speech recognition or typed input.
     * @return The AI's response text, or an error message to speak aloud.
     */
    suspend fun chat(userInput: String): String {
        Log.d(TAG, "Sending to $activeProvider: $userInput")

        return when (activeProvider) {
            Provider.OPENAI -> chatWithOpenAI(userInput)
            Provider.GEMINI -> chatWithGemini(userInput)
        }
    }

    private suspend fun chatWithOpenAI(userInput: String): String {
        val client = openAIClient ?: return "OpenAI is not configured."

        val result = client.sendMessage(
            userMessage = userInput,
            history = openAIHistory.toList()
        )

        return result.fold(
            onSuccess = { response ->
                // Add to history for next call
                openAIHistory.add(OpenAIClient.ChatMessage(role = "user", content = userInput))
                openAIHistory.add(OpenAIClient.ChatMessage(role = "assistant", content = response))
                trimHistory()
                response
            },
            onFailure = { error ->
                Log.e(TAG, "OpenAI error: ${error.message}")
                when {
                    error.message?.contains("401") == true ->
                        "Hmm, there's an issue with the API key. Check the settings!"
                    error.message?.contains("429") == true ->
                        "I'm getting too many requests — please wait a moment!"
                    else ->
                        "Sorry, I couldn't connect to my brain right now. Try again?"
                }
            }
        )
    }

    private suspend fun chatWithGemini(userInput: String): String {
        val client = geminiClient ?: return "Gemini is not configured."

        val result = client.sendMessage(
            userMessage = userInput,
            history = geminiHistory.toList()
        )

        return result.fold(
            onSuccess = { response ->
                geminiHistory.add(GeminiClient.GeminiMessage(role = "user", text = userInput))
                geminiHistory.add(GeminiClient.GeminiMessage(role = "model", text = response))
                response
            },
            onFailure = { error ->
                Log.e(TAG, "Gemini error: ${error.message}")
                "Sorry, I'm having trouble connecting right now!"
            }
        )
    }

    /** Keeps history under [MAX_HISTORY_SIZE] to control memory/token usage */
    private fun trimHistory() {
        if (openAIHistory.size > MAX_HISTORY_SIZE) {
            openAIHistory.removeAt(0)
            openAIHistory.removeAt(0)  // Remove in pairs (user + assistant)
        }
    }

    /** Clears all conversation history — new conversation starts fresh */
    fun clearHistory() {
        openAIHistory.clear()
        geminiHistory.clear()
        Log.d(TAG, "Conversation history cleared")
    }

    companion object {
        private const val TAG = "MoraAI"
        private const val MAX_HISTORY_SIZE = 20  // Max messages to retain
    }
}
