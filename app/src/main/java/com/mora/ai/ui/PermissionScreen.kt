package com.mora.ai.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * PermissionScreen.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Full-screen UI shown in MainActivity when permissions are needed.
 *
 * PERMISSIONS REQUIRED:
 * 1. SYSTEM_ALERT_WINDOW (Overlay) — must go to Settings page
 * 2. RECORD_AUDIO (Microphone) — standard runtime permission
 *
 * UI FLOW:
 * 1. Show which permissions are missing
 * 2. User taps "Grant [permission]" button
 * 3. For overlay: redirect to Settings
 * 4. For microphone: system dialog appears
 * 5. When all granted: show "Start Mora" button
 * ═══════════════════════════════════════════════════════════════════════
 */
@Composable
fun PermissionScreen(
    hasOverlayPermission: Boolean,
    hasMicPermission: Boolean,
    onRequestOverlay: () -> Unit,
    onRequestMic: () -> Unit,
    onStartMora: () -> Unit
) {
    val allGranted = hasOverlayPermission && hasMicPermission

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // App name / hero section
        Text(
            text = "✦ Mora AI",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF7E57C2)
        )
        Text(
            text = "Your floating anime assistant",
            fontSize = 14.sp,
            color = Color.Gray,
            modifier = Modifier.padding(bottom = 40.dp)
        )

        if (!allGranted) {
            Text(
                text = "Mora needs a few permissions to wake up:",
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            // Overlay permission card
            PermissionCard(
                title = "Display Over Other Apps",
                description = "Lets Mora float above other apps as an overlay.",
                isGranted = hasOverlayPermission,
                buttonText = "Open Settings",
                onAction = onRequestOverlay
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Microphone permission card
            PermissionCard(
                title = "Microphone",
                description = "Required for push-to-talk voice input.",
                isGranted = hasMicPermission,
                buttonText = "Grant Access",
                onAction = onRequestMic
            )

        } else {
            // All permissions granted — show launch button
            Text(
                text = "All set! Mora is ready to float~",
                fontSize = 16.sp,
                color = Color(0xFF7E57C2),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 24.dp)
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onStartMora,
            enabled = allGranted,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF7E57C2),
                disabledContainerColor = Color(0xFFB39DDB)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(
                text = if (allGranted) "Start Mora ✦" else "Grant permissions above",
                fontSize = 16.sp
            )
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    isGranted: Boolean,
    buttonText: String,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isGranted) Color(0xFFE8F5E9) else Color(0xFFF5F5F5)
        ),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isGranted) "✓ " else "○ ",
                        fontSize = 14.sp,
                        color = if (isGranted) Color(0xFF4CAF50) else Color.Gray
                    )
                    Text(
                        text = title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
                Text(
                    text = description,
                    fontSize = 12.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(start = 18.dp, top = 2.dp)
                )
            }
            if (!isGranted) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(text = buttonText, fontSize = 12.sp)
                }
            }
        }
    }
}
