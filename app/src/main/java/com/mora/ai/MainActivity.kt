package com.mora.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import com.mora.ai.overlay.OverlayPermissionHelper
import com.mora.ai.services.FloatingAssistantService
import com.mora.ai.ui.PermissionScreen

/**
 * MainActivity.kt
 * ═══════════════════════════════════════════════════════════════════════
 * The launcher Activity. Its sole job is:
 * 1. Check and request all required permissions.
 * 2. Once all permissions are granted, start FloatingAssistantService.
 * 3. Optionally finish itself (the floating overlay is the real UI).
 *
 * PERMISSION STRATEGY:
 * • RECORD_AUDIO: Standard runtime permission — use ActivityResultContracts
 * • SYSTEM_ALERT_WINDOW: Special permission — must send user to Settings
 *   (cannot use requestPermissions() — it silently fails for this permission)
 *
 * WHAT HAPPENS AFTER LAUNCH:
 * MainActivity calls startForegroundService() → FloatingAssistantService starts
 * → Overlay appears → Activity can finish() to remove from recents.
 * The service keeps running independently.
 *
 * onResume() re-checks permissions because the user may have returned
 * from the Settings page after granting overlay permission.
 * ═══════════════════════════════════════════════════════════════════════
 */
class MainActivity : ComponentActivity() {

    // State tracked in Compose — updated on every onResume
    private var hasOverlayPermission by mutableStateOf(false)
    private var hasMicPermission by mutableStateOf(false)

    // Modern permission request API (replaces onRequestPermissionsResult)
    private val requestMicPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasMicPermission = isGranted
        if (!isGranted) {
            // User denied — they can still enable it in Settings later
            // App will handle this gracefully (just no voice input)
        }
    }

    // Handles return from overlay Settings page
    private val requestOverlayPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        // IMPORTANT: result code is always RESULT_CANCELED even if user granted!
        // Always re-check Settings.canDrawOverlays() here.
        hasOverlayPermission = OverlayPermissionHelper.hasOverlayPermission(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            // Re-read permission states in composable
            val overlayGranted by remember { derivedStateOf { hasOverlayPermission } }
            val micGranted by remember { derivedStateOf { hasMicPermission } }

            PermissionScreen(
                hasOverlayPermission = overlayGranted,
                hasMicPermission = micGranted,
                onRequestOverlay = { requestOverlayPermission() },
                onRequestMic = { requestMicPermission.launch(Manifest.permission.RECORD_AUDIO) },
                onStartMora = { launchAssistantService() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh permission states every time we come to foreground.
        // This catches grants that happened in Settings while app was paused.
        refreshPermissionStates()
    }

    private fun refreshPermissionStates() {
        hasOverlayPermission = OverlayPermissionHelper.hasOverlayPermission(this)
        hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestOverlayPermission() {
        OverlayPermissionHelper.requestOverlayPermission(
            activity = this,
            requestCode = OverlayPermissionHelper.REQUEST_CODE
        )
    }

    /**
     * Starts the FloatingAssistantService as a foreground service.
     *
     * startForegroundService() vs startService():
     * • API 26+ requires startForegroundService() for services that will
     *   call startForeground(). Using startService() won't work reliably.
     * • The service MUST call startForeground() within 5 seconds or crash.
     *
     * After launching, we can finish() this activity since the overlay
     * is the actual UI. The service keeps running independently.
     */
    private fun launchAssistantService() {
        val serviceIntent = Intent(this, FloatingAssistantService::class.java)
        startForegroundService(serviceIntent)

        // Optionally close MainActivity after launching the overlay
        // Comment this out during development for easier debugging
        // finish()
    }

    @Deprecated("Needed for overlay permission result before API 31 result contracts")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == OverlayPermissionHelper.REQUEST_CODE) {
            // This fires when user returns from Settings.
            // resultCode is always RESULT_CANCELED — check permission directly.
            hasOverlayPermission = OverlayPermissionHelper.hasOverlayPermission(this)
        }
    }
}
