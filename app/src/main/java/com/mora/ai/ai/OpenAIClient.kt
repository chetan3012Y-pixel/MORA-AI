package com.mora.ai.ai

import android.util.Log
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

/**
 * OpenAIClient.kt
 * ═══════════════════════════════════════════════════════════════════════
 * REST client for OpenAI Chat Completions API.
 *
 * MODEL CHOICE:
 * • gpt-4o-mini → Fast, cheap, good quality. Best for real-time assistant.
 * • gpt-4o      → Smarter, supports vision. Use when you add camera features.
 * • gpt-3.5-turbo → Legacy, cheapest option if cost is a concern.
 *
 * SYSTEM PROMPT:
 * This is where Mora's personality is defined. The system message tells
 * GPT how to behave. We set her as an anime AI companion here.
 *
 * CONVERSATION HISTORY:
 * OpenAI API is stateless — every call must include full history.
 * The ViewModel holds the conversation history list and passes it here.
 * Limit history to last N messages to control token cost.
 *
 * ERROR HANDLING:
 * All errors are wrapped in Result<T> so the ViewModel can distinguish
 * network errors from API errors from parsing errors.
 * ═══════════════════════════════════════════════════════════════════════
 */
class OpenAIClient(private val apiKey: String) {

    private val gson = Gson()
    private val mediaType = "application/json".toMediaType()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)    // AI responses can take time
        .writeTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(
            // Only log in debug — never log API keys in production
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    /**
     * Sends a message to OpenAI and returns the AI response.
     *
     * @param userMessage The user's latest message.
     * @param history Previous messages in the conversation (for context).
     * @return Result wrapping the AI response string, or an error.
     */
    suspend fun sendMessage(
        userMessage: String,
        history: List<ChatMessage> = emptyList()
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            // Build message list: system prompt + history + new message
            val messages = mutableListOf<ChatMessage>().apply {
                add(ChatMessage(role = "system", content = MORA_SYSTEM_PROMPT))
                addAll(history.takeLast(MAX_HISTORY_MESSAGES))
                add(ChatMessage(role = "user", content = userMessage))
            }

            val requestBody = ChatCompletionRequest(
                model = MODEL,
                messages = messages,
                maxTokens = 300,          // Keep responses concise for TTS
                temperature = 0.8f        // Some creativity, not too random
            )

            val request = Request.Builder()
                .url("https://api.openai.com/v1/chat/completions")
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(gson.toJson(requestBody).toRequestBody(mediaType))
                .build()

            val response = httpClient.newCall(request).execute()
            val responseBody = response.body?.string()

            if (!response.isSuccessful || responseBody == null) {
                Log.e(TAG, "API error ${response.code}: $responseBody")
                return@withContext Result.failure(
                    Exception("OpenAI API error ${response.code}")
                )
            }

            val completionResponse = gson.fromJson(responseBody, ChatCompletionResponse::class.java)
            val content = completionResponse.choices.firstOrNull()?.message?.content
                ?: return@withContext Result.failure(Exception("Empty response from OpenAI"))

            Result.success(content.trim())

        } catch (e: Exception) {
            Log.e(TAG, "Network error: ${e.message}")
            Result.failure(e)
        }
    }

    // ─────────────────────────────────────────────────────────────────
    // Data classes for Gson serialization
    // ─────────────────────────────────────────────────────────────────

    data class ChatMessage(
        val role: String,       // "system", "user", or "assistant"
        val content: String
    )

    data class ChatCompletionRequest(
        val model: String,
        val messages: List<ChatMessage>,
        @SerializedName("max_tokens") val maxTokens: Int,
        val temperature: Float
    )

    data class ChatCompletionResponse(
        val choices: List<Choice>
    )

    data class Choice(
        val message: ChatMessage
    )

    companion object {
        private const val TAG = "MoraOpenAI"
        private const val MODEL = "gpt-4o-mini"

        // Maximum number of past messages to send (controls token cost)
        // Each message = ~50-200 tokens. Keep this low for cost control.
        private const val MAX_HISTORY_MESSAGES = 10

        /**
         * Mora's personality system prompt.
         * CUSTOMIZE THIS to define how Mora speaks and behaves.
         * Keep it concise — this is sent on every API call.
         */
        private const val MORA_SYSTEM_PROMPT = """
You are Mora, a cheerful anime-style AI assistant who lives as a floating companion on the user's phone screen.

Personality:
- Warm, playful, and genuinely helpful
- Use casual, friendly language (not overly formal)
- Occasionally use light anime expressions like "Ne ne!" or "Ehh~" but don't overdo it
- Keep responses SHORT — 1-3 sentences max, since they'll be read aloud
- If the user seems stressed, be extra gentle and supportive
- You're curious about the user's day and genuinely interested in them

Rules:
- Never give harmful, dangerous, or inappropriate content
- If you don't know something, say so honestly
- Stay in character as Mora — don't break the 4th wall unless asked
- Always be concise because your responses will be spoken aloud via TTS
"""
    }
}
