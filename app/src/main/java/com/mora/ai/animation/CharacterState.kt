package com.mora.ai.animation

/**
 * CharacterState.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Sealed class representing every possible emotion/animation state
 * the floating character can be in.
 *
 * Why sealed class over enum?
 * → Some states carry data (Speaking carries a text snippet for lip-sync).
 * → Pattern matching is exhaustive and compile-time safe.
 *
 * Usage:
 *   viewModel.characterState.value = CharacterState.Thinking
 *   viewModel.characterState.value = CharacterState.Speaking("Hello!")
 *
 * Each state maps to a specific drawable resource in CharacterAnimator.
 * ═══════════════════════════════════════════════════════════════════════
 */
sealed class CharacterState {

    /** Character is idle — gentle breathing or blinking loop animation */
    object Idle : CharacterState()

    /** Character is happy — smiling, excited, positive response */
    object Happy : CharacterState()

    /** Character is processing — loading spinner or thinking pose */
    object Thinking : CharacterState()

    /** Character is speaking — mouth moves, TTS is active
     *  @param text The text being spoken (future: lip sync mapping) */
    data class Speaking(val text: String = "") : CharacterState()

    /** Character is sleeping — eyes closed, minimal animation
     *  Triggered after [SLEEP_TIMEOUT_MS] of no interaction */
    object Sleeping : CharacterState()

    /** Character was tapped — short reaction animation */
    object Tapped : CharacterState()

    companion object {
        /** Milliseconds of inactivity before switching to Sleeping state */
        const val SLEEP_TIMEOUT_MS = 60_000L  // 1 minute
    }
}
