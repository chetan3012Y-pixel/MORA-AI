package com.mora.ai.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * OverlayPermissionHelper.kt
 * ═══════════════════════════════════════════════════════════════════════
 * SYSTEM_ALERT_WINDOW (overlay) permission is "special" on Android.
 *
 * WHY IT'S DIFFERENT from normal permissions:
 * • You CANNOT use requestPermissions() for SYSTEM_ALERT_WINDOW.
 * • The user must be sent to the Settings screen manually.
 * • On Android 11+, the permission can be auto-granted for debug builds
 *   if declared in manifest with android:protectionLevel="signature".
 * • On Android 10 (API 29) target, it requires the Settings deep link.
 *
 * FLOW:
 * 1. Check if permission is granted via Settings.canDrawOverlays()
 * 2. If not, launch Settings.ACTION_MANAGE_OVERLAY_PERMISSION intent
 * 3. User manually toggles the switch
 * 4. onActivityResult / onResume detects the grant
 * ═══════════════════════════════════════════════════════════════════════
 */
object OverlayPermissionHelper {

    /**
     * Returns true if the app currently has SYSTEM_ALERT_WINDOW permission.
     * This is the correct check — do NOT use checkSelfPermission() for this.
     */
    fun hasOverlayPermission(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    /**
     * Launches the system Settings page where the user can toggle the
     * "Display over other apps" permission for this app.
     *
     * @param activity The current activity (needed for startActivityForResult)
     * @param requestCode The result code to receive in onActivityResult
     *
     * IMPORTANT: After the user grants/denies and presses back,
     * you receive a callback in onActivityResult. Always re-check
     * hasOverlayPermission() in that callback — the result code
     * is always RESULT_CANCELED regardless of what the user did.
     */
    fun requestOverlayPermission(activity: Activity, requestCode: Int = REQUEST_CODE) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${activity.packageName}")
        )
        activity.startActivityForResult(intent, requestCode)
    }

    /**
     * Same as above but for contexts that aren't Activities.
     * Adds FLAG_ACTIVITY_NEW_TASK since we're not in an Activity stack.
     */
    fun requestOverlayPermissionFromContext(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    const val REQUEST_CODE = 1001
}
