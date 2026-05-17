package com.mora.ai.animation

import org.junit.Assert.*
import org.junit.Test

/**
 * CharacterStateTest.kt
 * Pure JVM tests for CharacterState sealed class behaviour.
 */
class CharacterStateTest {

    @Test
    fun `Speaking state carries text`() {
        val state = CharacterState.Speaking("Hello, I am Mora!")
        assertEquals("Hello, I am Mora!", state.text)
    }

    @Test
    fun `Speaking states with same text are equal`() {
        assertEquals(
            CharacterState.Speaking("hi"),
            CharacterState.Speaking("hi")
        )
    }

    @Test
    fun `Speaking states with different text are not equal`() {
        assertNotEquals(
            CharacterState.Speaking("hello"),
            CharacterState.Speaking("goodbye")
        )
    }

    @Test
    fun `Idle is a singleton object`() {
        assertSame(CharacterState.Idle, CharacterState.Idle)
    }

    @Test
    fun `sleep timeout constant is positive`() {
        assertTrue(CharacterState.SLEEP_TIMEOUT_MS > 0L)
    }

    @Test
    fun `CharacterAnimator returns drawable for every state`() {
        // Verify no when branch throws MatchException for any state
        val animator = CharacterAnimator(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        val states = listOf(
            CharacterState.Idle,
            CharacterState.Happy,
            CharacterState.Thinking,
            CharacterState.Speaking("test"),
            CharacterState.Sleeping,
            CharacterState.Tapped
        )
        states.forEach { state ->
            val res = animator.getDrawableForState(state)
            assertTrue("Drawable resource for $state should be > 0", res > 0)
        }
    }
}
