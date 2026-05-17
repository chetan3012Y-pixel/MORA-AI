package com.mora.ai.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * OverlayManager.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Manages the floating overlay window using Android's WindowManager.
 *
 * ARCHITECTURE NOTES:
 * WindowManager overlays require special setup to use Jetpack Compose:
 * 1. ComposeView needs a LifecycleOwner (we create a fake one)
 * 2. ComposeView needs a ViewModelStoreOwner (we provide one)
 * 3. ComposeView needs a SavedStateRegistryOwner
 * Without these three, Compose crashes with "no lifecycle owner found".
 *
 * WINDOW TYPES:
 * • TYPE_APPLICATION_OVERLAY — the correct modern type (API 26+)
 * • Never use TYPE_PHONE or TYPE_SYSTEM_ALERT — deprecated and blocked
 *
 * TOUCH HANDLING:
 * • FLAG_NOT_FOCUSABLE — window doesn't steal keyboard focus
 * • FLAG_NOT_TOUCH_MODAL — touches outside the window pass through
 * • FLAG_LAYOUT_NO_LIMITS — allows window to go to screen edges
 *   Without NOT_TOUCH_MODAL, taps on the underlying app won't register!
 *
 * DRAGGING:
 * We intercept ACTION_DOWN, ACTION_MOVE on the view and update
 * WindowManager.LayoutParams.x/y to move the window.
 * ═══════════════════════════════════════════════════════════════════════
 */
class OverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: View? = null

    // Track drag position
    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f

    // Lifecycle owner needed for Compose inside a non-Activity View
    private val lifecycleOwner = OverlayLifecycleOwner()

    /**
     * Creates the floating overlay window with a Compose UI content.
     *
     * @param content Composable lambda — the visual content of the floating window.
     *                Receives a lambda to dismiss itself.
     */
    fun showOverlay(content: @Composable (onDismiss: () -> Unit) -> Unit) {
        if (overlayView != null) return  // Already showing

        // Start the fake lifecycle so Compose can observe state
        lifecycleOwner.start()

        // Build initial layout params for the overlay window
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // NOT_FOCUSABLE: don't intercept keyboard
            // NOT_TOUCH_MODAL: pass through touches outside our view
            // LAYOUT_NO_LIMITS: can go off-screen edges
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT  // Supports transparency in our Compose view
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100   // Initial X position from left edge
            y = 300   // Initial Y position from top edge
        }

        // Create Compose host view with proper lifecycle/viewmodel owners
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setContent {
                content { dismissOverlay() }
            }
        }

        // Attach drag-to-move touch listener
        composeView.setOnTouchListener { _, event ->
            handleDragTouch(event, params, composeView)
        }

        overlayView = composeView
        windowManager.addView(composeView, params)
    }

    /**
     * Removes the overlay from the screen entirely.
     * Safe to call even if overlay isn't currently shown.
     */
    fun dismissOverlay() {
        overlayView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (e: IllegalArgumentException) {
                // View was already removed — safe to ignore
            }
        }
        overlayView = null
        lifecycleOwner.stop()
    }

    /**
     * Updates the overlay window parameters (e.g., size, flags).
     * Call this to toggle between minimized/maximized states.
     */
    fun updateOverlayParams(updateBlock: WindowManager.LayoutParams.() -> Unit) {
        val view = overlayView ?: return
        val params = view.layoutParams as? WindowManager.LayoutParams ?: return
        params.updateBlock()
        try {
            windowManager.updateViewLayout(view, params)
        } catch (e: IllegalArgumentException) {
            // View was detached — ignore
        }
    }

    /** @return true if the overlay is currently visible */
    fun isShowing(): Boolean = overlayView != null

    // ─────────────────────────────────────────────────────────────────
    // Drag Handling
    // ─────────────────────────────────────────────────────────────────

    /**
     * Handles touch events to enable drag-to-move on the floating window.
     *
     * Returns false for simple taps (so clicks pass through to Compose),
     * returns true for drag motions (consuming the event).
     *
     * TRICK: We track the delta between initial touch position and
     * current position, then apply that delta to the window's x/y.
     */
    private fun handleDragTouch(
        event: MotionEvent,
        params: WindowManager.LayoutParams,
        view: View
    ): Boolean {
        return when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                initialX = params.x
                initialY = params.y
                initialTouchX = event.rawX
                initialTouchY = event.rawY
                false  // Don't consume — let Compose handle taps
            }
            MotionEvent.ACTION_MOVE -> {
                val deltaX = (event.rawX - initialTouchX).toInt()
                val deltaY = (event.rawY - initialTouchY).toInt()

                // Only start dragging if moved more than 10px (prevents accidental drags)
                if (Math.abs(deltaX) > 10 || Math.abs(deltaY) > 10) {
                    params.x = initialX + deltaX
                    params.y = initialY + deltaY
                    try {
                        windowManager.updateViewLayout(view, params)
                    } catch (e: IllegalArgumentException) { /* view removed */ }
                    true  // Consume drag events
                } else {
                    false
                }
            }
            else -> false
        }
    }

    // ─────────────────────────────────────────────────────────────────
    // Fake Lifecycle Owner for ComposeView outside of Activity/Fragment
    // ─────────────────────────────────────────────────────────────────

    /**
     * ComposeView REQUIRES a LifecycleOwner to function.
     * Since our overlay runs inside a Service (no Activity), we
     * create a minimal fake lifecycle owner that we control manually.
     *
     * IMPORTANT: Always call start() before showing the view and
     * stop() + destroy() when dismissing, or you'll leak observers.
     */
    private class OverlayLifecycleOwner :
        LifecycleOwner,
        ViewModelStoreOwner,
        SavedStateRegistryOwner {

        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateRegistryController = SavedStateRegistryController.create(this)
        override val viewModelStore = ViewModelStore()
        override val lifecycle: Lifecycle = lifecycleRegistry
        override val savedStateRegistry: SavedStateRegistry =
            savedStateRegistryController.savedStateRegistry

        fun start() {
            savedStateRegistryController.performAttach()
            savedStateRegistryController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun stop() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            viewModelStore.clear()
        }
    }
}
