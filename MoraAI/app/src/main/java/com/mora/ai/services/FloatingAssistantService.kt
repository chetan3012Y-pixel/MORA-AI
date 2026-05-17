package com.mora.ai.services

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.mora.ai.MainActivity
import com.mora.ai.MoraApplication
import com.mora.ai.R
import com.mora.ai.overlay.OverlayManager
import com.mora.ai.overlay.OverlayPermissionHelper
import com.mora.ai.ui.FloatingAssistantView
import com.mora.ai.viewmodel.AssistantViewModel

/**
 * FloatingAssistantService.kt
 * ═══════════════════════════════════════════════════════════════════════
 * The core Android Service that keeps Mora alive in the background.
 *
 * WHY A FOREGROUND SERVICE?
 * Background services are killed aggressively by Android's battery
 * optimizer (Doze mode, App Standby, Background Restrictions).
 * Foreground services survive because they show a persistent notification,
 * making their presence known to the user.
 *
 * WHY LifecycleService?
 * Normal Service has no lifecycle awareness. LifecycleService (from
 * androidx.lifecycle:lifecycle-service) gives us STARTED/STOPPED events
 * that we can observe, making it compatible with LiveData/Flow collectors.
 *
 * ANDROID 14 NOTE:
 * On API 34+, foregroundServiceType must be specified in the manifest.
 * We use "specialUse" which requires a justification in Play Store.
 * If your primary feature is "microphone always on", use "microphone" instead.
 *
 * SERVICE LIFECYCLE:
 * 1. startForeground() called immediately in onStartCommand
 * 2. OverlayManager.showOverlay() creates the floating window
 * 3. AssistantViewModel is instantiated (owns TTS, STT, AI)
 * 4. Service stays alive until stopSelf() or system kills it
 * 5. onDestroy() cleans up overlay and releases resources
 * ═══════════════════════════════════════════════════════════════════════
 */
class FloatingAssistantService : LifecycleService(), ViewModelStoreOwner {

    private lateinit var overlayManager: OverlayManager
    private lateinit var viewModel: AssistantViewModel

    // ViewModelStore needed since Service isn't an Activity
    // We create our own store so ViewModel survives within the service lifetime
    override val viewModelStore = ViewModelStore()

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Service created")

        // Step 1: Promote to foreground IMMEDIATELY.
        // On Android 8+, you have ~5 seconds after startService() to call
        // startForeground() or the system kills you with ANR-like behavior.
        startForeground(
            MoraApplication.NOTIFICATION_ID_OVERLAY,
            buildForegroundNotification()
        )

        // Step 2: Initialize overlay manager
        overlayManager = OverlayManager(applicationContext)

        // Step 3: Create ViewModel with application context
        viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[AssistantViewModel::class.java]

        // Step 4: Show the floating window if permission is granted
        if (OverlayPermissionHelper.hasOverlayPermission(this)) {
            showFloatingWindow()
        } else {
            Log.e(TAG, "No overlay permission — service cannot show UI")
            // The user hasn't granted SYSTEM_ALERT_WINDOW yet.
            // MainActivity should have handled this, but just in case:
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        // Handle actions sent to the service via Intent extras
        when (intent?.action) {
            ACTION_SHOW -> overlayManager.showOverlay { onDismiss ->
                FloatingAssistantView(viewModel = viewModel, onDismiss = onDismiss)
            }
            ACTION_HIDE -> overlayManager.dismissOverlay()
            ACTION_STOP -> stopSelf()
        }

        // START_STICKY: if service is killed, restart it with null intent
        // This ensures Mora comes back after memory pressure
        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null  // Not a bound service
    }

    override fun onDestroy() {
        Log.d(TAG, "Service destroyed — cleaning up")
        overlayManager.dismissOverlay()
        viewModelStore.clear()  // Releases ViewModel and all its resources
        super.onDestroy()
    }

    // ─────────────────────────────────────────────────────────────────
    // Overlay
    // ─────────────────────────────────────────────────────────────────

    private fun showFloatingWindow() {
        overlayManager.showOverlay { onDismiss ->
            FloatingAssistantView(
                viewModel = viewModel,
                onDismiss = {
                    onDismiss()
                    stopSelf()
                },
                onOpenSettings = {
                    // Launch SettingsActivity from the overlay
                    val intent = Intent(applicationContext, com.mora.ai.SettingsActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(intent)
                }
            )
        }
    }

    // ─────────────────────────────────────────────────────────────────
    // Foreground Notification
    // ─────────────────────────────────────────────────────────────────

    /**
     * Builds the persistent notification required for foreground service.
     *
     * DESIGN GUIDELINES:
     * • Keep it minimal and unobtrusive (IMPORTANCE_LOW = no sound/vibration)
     * • Include a "Stop" action so user can dismiss without opening app
     * • Tapping notification returns user to MainActivity
     */
    private fun buildForegroundNotification(): Notification {
        // Tapping notification opens MainActivity
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // "Stop" action in notification
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingAssistantService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, MoraApplication.CHANNEL_ID_OVERLAY)
            .setContentTitle("Mora is active")
            .setContentText("Floating assistant is running")
            .setSmallIcon(R.drawable.ic_notification)  // 24dp white icon required
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)           // Cannot be dismissed by swipe
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val TAG = "MoraService"

        const val ACTION_SHOW = "com.mora.ai.action.SHOW"
        const val ACTION_HIDE = "com.mora.ai.action.HIDE"
        const val ACTION_STOP = "com.mora.ai.action.STOP"
    }
}
