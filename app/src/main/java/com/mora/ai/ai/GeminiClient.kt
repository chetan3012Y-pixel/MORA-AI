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
import java.util.concurrent.TimeUnit

/**
 * GeminiClient.kt
 * ═══════════════════════════════════════════════════════════════════════
 * REST client for Google Gemini API (gemini-1.5-flash).
 *
 * GEMINI VS OPENAI:
 * • Gemini Flash is fast and cheap — comparable to gpt-4o-mini
 * • API structure differs: "contents" array instead of "messages"
 * • System prompt goes in "system_instruction" field
 * • Role names: "user" and "model" (not "assistant")
 * • API key goes in URL query param, not Authorization header
 *
 * GET YOUR FREE API KEY:
 * https://aistudio.google.com/app/apikey
 * 15 RPM free tier is enough for personal use.
 * ═══════════════════════════════════════════════════════════════════════
 */
class GeminiClient(private val apiKey: String) {

    private val gson = Gson()
    private val mediaType = "application/json".toMediaType()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    /**
     * Sends a message to Gemini and returns the AI response.
     */
    suspend fun sendMessage(
        userMessage: String,
        history: List<GeminiMessage> = emptyList()
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val contents = mutableListOf<GeminiContent>().apply {
                // Add conversation history
                addAll(history.takeLast(10).map { msg ->
                    GeminiContent(
                        role = msg.role,
                        parts = listOf(GeminiPart(text = msg.text))
                    )
                })
                // Add the new user message
                add(GeminiContent(
                    role = "user",
                    parts = listOf(GeminiPart(text = userMessage))
                ))
            }

            val requestBody = GeminiRequest(
                systemInstruction = GeminiContent(
                    role = "user",
                    parts = listOf(GeminiPart(text = MORA_SYSTEM_PROMPT))
                ),
                contents = contents,
                generationConfig = GenerationConfig(
                    maxOutputTokens = 300,
                    temperature = 0.8f
                )
            )

            val url = "$BASE_URL?key=$apiKey"

            val request = Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .post(gson.toJson(requestBody).toRequestBody(mediaType))
                .build()

            val response = httpClient.newCall(request).execute()
            val responseBody = response.body?.string()

            if (!response.isSuccessful || responseBody == null) {
                Log.e(TAG, "Gemini API error ${response.code}: $responseBody")
                return@withContext Result.failure(
                    Exception("Gemini API error ${response.code}")
                )
            }

            val geminiResponse = gson.fromJson(responseBody, GeminiResponse::class.java)
            val text = geminiResponse.candidates
                ?.firstOrNull()
                ?.content
                ?.parts
                ?.firstOrNull()
                ?.text
                ?: return@withContext Result.failure(Exception("Empty Gemini response"))

            Result.success(text.trim())

        } catch (e: Exception) {
            Log.e(TAG, "Gemini error: ${e.message}")
            Result.failure(e)
        }
    }

    // ─────────────────────────────────────────────────────────────────
    // Gemini API data structures
    // ─────────────────────────────────────────────────────────────────

    data class GeminiMessage(val role: String, val text: String)  // "user" or "model"

    data class GeminiRequest(
        @SerializedName("system_instruction") val systemInstruction: GeminiContent,
        val contents: List<GeminiContent>,
        @SerializedName("generationConfig") val generationConfig: GenerationConfig
    )

    data class GeminiContent(
        val role: String,
        val parts: List<GeminiPart>
    )

    data class GeminiPart(val text: String)

    data class GenerationConfig(
        @SerializedName("maxOutputTokens") val maxOutputTokens: Int,
        val temperature: Float
    )

    data class GeminiResponse(
        val candidates: List<GeminiCandidate>?
    )

    data class GeminiCandidate(
        val content: GeminiContent?
    )

    companion object {
        private const val TAG = "MoraGemini"
        private const val BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent"

        private const val MORA_SYSTEM_PROMPT = """
You are Mora, a cheerful anime-style AI assistant. Be warm, playful, and helpful.
Keep responses SHORT (1-3 sentences) — they will be spoken aloud via text-to-speech.
Use casual, friendly language. Occasionally use light anime expressions but don't overdo it.
Never give harmful content. Be concise.
"""
    }
}
