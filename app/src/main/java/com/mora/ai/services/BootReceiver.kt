package com.mora.ai.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.mora.ai.overlay.OverlayPermissionHelper

/**
 * BootReceiver.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Receives BOOT_COMPLETED broadcast and restarts FloatingAssistantService
 * so Mora automatically reappears after the device is rebooted.
 *
 * REQUIREMENTS:
 * 1. RECEIVE_BOOT_COMPLETED permission in AndroidManifest.xml
 * 2. BroadcastReceiver registered with BOOT_COMPLETED intent-filter
 * 3. Only starts service if SYSTEM_ALERT_WINDOW was previously granted
 *    (no point starting overlay service without overlay permission)
 *
 * ANDROID 10+ NOTE:
 * Starting background services directly from BroadcastReceiver is
 * restricted. We must use startForegroundService(), and the service
 * must call startForeground() within 5 seconds.
 *
 * ANDROID 12+ NOTE:
 * Apps targeting API 31+ cannot start activities from BroadcastReceiver
 * in most cases. Foreground services from boot receivers are still
 * allowed with the BOOT_COMPLETED permission.
 * ═══════════════════════════════════════════════════════════════════════
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != "android.intent.action.QUICKBOOT_POWERON") {
            return  // Ignore other broadcasts
        }

        Log.d(TAG, "Boot completed — checking if Mora should auto-start")

        // Only restart if overlay permission is already granted.
        // We cannot prompt the user for permissions from a BroadcastReceiver.
        if (!OverlayPermissionHelper.hasOverlayPermission(context)) {
            Log.w(TAG, "Overlay permission not granted — skipping auto-start")
            return
        }

        // Check user preference: did they want auto-start on boot?
        val prefs = context.getSharedPreferences("mora_settings", Context.MODE_PRIVATE)
        val autoStart = prefs.getBoolean(PREF_AUTO_START_ON_BOOT, true)
        if (!autoStart) {
            Log.d(TAG, "Auto-start disabled by user preference")
            return
        }

        Log.d(TAG, "Starting FloatingAssistantService after boot")
        val serviceIntent = Intent(context, FloatingAssistantService::class.java)
        context.startForegroundService(serviceIntent)
    }

    companion object {
        private const val TAG = "MoraBootReceiver"
        const val PREF_AUTO_START_ON_BOOT = "auto_start_on_boot"
    }
}
