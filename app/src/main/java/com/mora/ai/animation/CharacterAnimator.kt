package com.mora.ai.animation

import android.content.Context
import androidx.annotation.DrawableRes
import com.mora.ai.R

/**
 * CharacterAnimator.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Maps [CharacterState] to drawable resource IDs.
 *
 * HOW TO ADD YOUR OWN CHARACTER ASSETS:
 * 1. Add PNG/GIF files to res/drawable/
 *    Naming convention: mora_state_idle.gif, mora_state_happy.png, etc.
 * 2. Update the [getDrawableForState] function below with your resource IDs.
 * 3. For GIF support, Coil is already configured with GIF decoder in build.gradle.
 *
 * LIVE2D FUTURE EXPANSION:
 * When upgrading to Live2D, replace [getDrawableForState] with Live2D
 * motion triggers. The rest of the system stays the same — only this
 * class changes. That's the benefit of the state machine pattern.
 *
 * ANIMATION TIMING:
 * The Tapped state has a short duration — after [TAPPED_ANIM_DURATION_MS]
 * it auto-returns to [CharacterState.Idle]. This is managed in ViewModel.
 * ═══════════════════════════════════════════════════════════════════════
 */
class CharacterAnimator(private val context: Context) {

    /**
     * Returns the drawable resource ID for a given character state.
     * These must exist in res/drawable/. Placeholder resource IDs
     * point to a default until you add real assets.
     *
     * For GIF files: Coil's AsyncImage handles them automatically
     * when the coil-gif dependency is present.
     */
    @DrawableRes
    fun getDrawableForState(state: CharacterState): Int {
        return when (state) {
            is CharacterState.Idle     -> R.drawable.mora_idle
            is CharacterState.Happy    -> R.drawable.mora_happy
            is CharacterState.Thinking -> R.drawable.mora_thinking
            is CharacterState.Speaking -> R.drawable.mora_speaking
            is CharacterState.Sleeping -> R.drawable.mora_sleeping
            is CharacterState.Tapped   -> R.drawable.mora_tapped
        }
    }

    /**
     * Returns whether the current state should loop its animation.
     * Loop: idle, sleeping, speaking (until stopped)
     * One-shot: happy, tapped (then return to idle)
     */
    fun isLooping(state: CharacterState): Boolean {
        return when (state) {
            is CharacterState.Idle,
            is CharacterState.Sleeping,
            is CharacterState.Speaking -> true
            else -> false
        }
    }

    /**
     * Alpha transparency for each state.
     * Sleeping state goes semi-transparent to be less intrusive.
     */
    fun getAlphaForState(state: CharacterState): Float {
        return when (state) {
            is CharacterState.Sleeping -> 0.4f
            else -> 1.0f
        }
    }

    companion object {
        /** Duration of the tapped reaction before reverting to Idle */
        const val TAPPED_ANIM_DURATION_MS = 800L
    }
}
