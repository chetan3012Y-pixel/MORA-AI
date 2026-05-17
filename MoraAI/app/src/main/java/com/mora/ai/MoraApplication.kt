package com.mora.ai

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

/**
 * MoraApplication.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Custom Application class — runs before any Activity or Service starts.
 *
 * Responsibilities:
 * 1. Create the notification channel required for the foreground service.
 *    Without this channel, startForeground() crashes on Android 8+.
 * 2. Global app-level initialization (future: crash reporting, analytics).
 *
 * Registered in AndroidManifest.xml via android:name=".MoraApplication"
 * ═══════════════════════════════════════════════════════════════════════
 */
class MoraApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    /**
     * Android 8.0 (API 26) requires notification channels before posting
     * any notification. The foreground service MUST post a notification,
     * so we create the channel here — before the service ever starts.
     */
    private fun createNotificationChannels() {
        val channel = NotificationChannel(
            CHANNEL_ID_OVERLAY,
            "Mora Assistant",
            NotificationManager.IMPORTANCE_LOW  // LOW = no sound, appears in shade
        ).apply {
            description = "Keeps Mora floating assistant active"
            setShowBadge(false)          // Don't show badge on app icon
            enableVibration(false)       // No vibration for persistent notification
        }

        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    companion object {
        // Channel ID must match what FloatingAssistantService uses
        const val CHANNEL_ID_OVERLAY = "mora_overlay_channel"
        const val NOTIFICATION_ID_OVERLAY = 1001
    }
}
