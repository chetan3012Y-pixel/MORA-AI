package com.mora.ai.animation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * EmotionEngineTest.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Unit tests for EmotionEngine keyword detection.
 * Run with: ./gradlew :app:test
 * These are pure JVM tests — no Android device needed.
 * ═══════════════════════════════════════════════════════════════════════
 */
class EmotionEngineTest {

    @Test
    fun `happy keywords return Happy state`() {
        val happyPhrases = listOf(
            "That's amazing news!",
            "Haha, that's funny!",
            "I love that idea!",
            "Yay, let's do it!",
            "Awesome job on that!"
        )
        happyPhrases.forEach { phrase ->
            val result = EmotionEngine.detectEmotion(phrase)
            assertTrue(
                "Expected Happy for: \"$phrase\" but got $result",
                result is CharacterState.Happy
            )
        }
    }

    @Test
    fun `thinking keywords return Thinking state`() {
        val thinkingPhrases = listOf(
            "Hmm, let me consider that.",
            "I think there might be a solution.",
            "Well, perhaps we could try another way.",
            "Actually, that's an interesting point."
        )
        thinkingPhrases.forEach { phrase ->
            val result = EmotionEngine.detectEmotion(phrase)
            assertTrue(
                "Expected Thinking for: \"$phrase\" but got $result",
                result is CharacterState.Thinking
            )
        }
    }

    @Test
    fun `neutral text returns Idle state`() {
        val neutralPhrases = listOf(
            "The weather is 25 degrees today.",
            "Your meeting is at 3 PM.",
            "Here is the information you requested."
        )
        neutralPhrases.forEach { phrase ->
            val result = EmotionEngine.detectEmotion(phrase)
            assertEquals(
                "Expected Idle for: \"$phrase\"",
                CharacterState.Idle,
                result
            )
        }
    }

    @Test
    fun `empty string returns Idle`() {
        assertEquals(CharacterState.Idle, EmotionEngine.detectEmotion(""))
    }

    @Test
    fun `detection is case insensitive`() {
        assertEquals(CharacterState.Happy, EmotionEngine.detectEmotion("HAHA THAT IS GREAT"))
        assertEquals(CharacterState.Thinking, EmotionEngine.detectEmotion("HMM LET ME THINK"))
    }
}
