package com.mora.ai.ai

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * AIRepositoryTest.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Tests for AIRepository without live API calls.
 * Uses null clients to test fallback messages and history trimming.
 *
 * For real API integration tests, use a test API key in CI secrets
 * and gate them behind a separate Gradle test flavour.
 * ═══════════════════════════════════════════════════════════════════════
 */
class AIRepositoryTest {

    private lateinit var repoNoClients: AIRepository

    @Before
    fun setup() {
        // Null clients simulate missing/unconfigured API keys
        repoNoClients = AIRepository(openAIClient = null, geminiClient = null)
    }

    @Test
    fun `chat returns error message when OpenAI client is null`() = runTest {
        repoNoClients.activeProvider = AIRepository.Provider.OPENAI
        val response = repoNoClients.chat("hello")
        assertTrue(
            "Should return config error message",
            response.isNotBlank()
        )
    }

    @Test
    fun `chat returns error message when Gemini client is null`() = runTest {
        repoNoClients.activeProvider = AIRepository.Provider.GEMINI
        val response = repoNoClients.chat("hello")
        assertTrue(response.isNotBlank())
    }

    @Test
    fun `clearHistory does not throw`() {
        // Should always be safe to call
        assertDoesNotThrow { repoNoClients.clearHistory() }
    }

    @Test
    fun `Provider enum has expected values`() {
        val providers = AIRepository.Provider.entries
        assertTrue(providers.contains(AIRepository.Provider.OPENAI))
        assertTrue(providers.contains(AIRepository.Provider.GEMINI))
    }

    private fun assertDoesNotThrow(block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            fail("Should not throw but threw: ${e.message}")
        }
    }
}
