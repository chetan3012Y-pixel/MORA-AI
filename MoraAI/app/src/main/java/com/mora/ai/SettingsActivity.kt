package com.mora.ai

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mora.ai.services.FloatingAssistantService
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * SettingsActivity.kt
 * ═══════════════════════════════════════════════════════════════════════
 * In-app settings screen. Accessible via the ⚙ button in the overlay.
 *
 * Settings stored in SharedPreferences (encrypted in production via
 * EncryptedSharedPreferences from Jetpack Security — add that library
 * when going to production to protect API keys at rest).
 *
 * Settings available:
 * • AI Provider selection (OpenAI / Gemini)
 * • API key override (so user can enter their own key at runtime)
 * • TTS speech rate
 * • TTS pitch
 * • Character size (small / medium / large)
 * • Sleep timeout duration
 * • Clear conversation history
 * ═══════════════════════════════════════════════════════════════════════
 */
class SettingsActivity : ComponentActivity() {

    private lateinit var prefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        setContent {
            MaterialTheme {
                SettingsScreen(
                    prefs     = prefs,
                    onClose   = { finish() },
                    onClearHistory = { clearHistory() }
                )
            }
        }
    }

    private fun clearHistory() {
        val stopIntent = Intent(this, FloatingAssistantService::class.java).apply {
            action = FloatingAssistantService.ACTION_STOP
        }
        startService(stopIntent)
        val startIntent = Intent(this, FloatingAssistantService::class.java)
        startForegroundService(startIntent)
    }

    companion object {
        const val PREFS_NAME           = "mora_settings"
        const val KEY_AI_PROVIDER      = "ai_provider"         // "openai" | "gemini"
        const val KEY_OPENAI_KEY       = "openai_api_key"
        const val KEY_GEMINI_KEY       = "gemini_api_key"
        const val KEY_TTS_RATE         = "tts_rate"            // Float 0.5–2.0
        const val KEY_TTS_PITCH        = "tts_pitch"           // Float 0.5–2.0
        const val KEY_CHAR_SIZE        = "char_size"           // "small"|"medium"|"large"
        const val KEY_SLEEP_TIMEOUT    = "sleep_timeout_sec"   // Int seconds
        const val KEY_WAKE_WORD_ENABLED = "wake_word_enabled"  // Boolean

        /** Read the saved API provider preference */
        fun getProvider(context: Context): String {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_AI_PROVIDER, "openai") ?: "openai"
        }

        /** Read user-entered API key (overrides BuildConfig key if set) */
        fun getOpenAIKey(context: Context, fallback: String): String {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_OPENAI_KEY, fallback)?.takeIf { it.isNotBlank() } ?: fallback
        }

        fun getGeminiKey(context: Context, fallback: String): String {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_GEMINI_KEY, fallback)?.takeIf { it.isNotBlank() } ?: fallback
        }

        fun getTtsRate(context: Context): Float {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getFloat(KEY_TTS_RATE, 0.95f)
        }

        fun getTtsPitch(context: Context): Float {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getFloat(KEY_TTS_PITCH, 1.1f)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────
// Settings Compose UI
// ─────────────────────────────────────────────────────────────────────

@Composable
fun SettingsScreen(
    prefs: SharedPreferences,
    onClose: () -> Unit,
    onClearHistory: () -> Unit
) {
    // Read current values
    var provider      by remember { mutableStateOf(prefs.getString(SettingsActivity.KEY_AI_PROVIDER, "openai") ?: "openai") }
    var openAiKey     by remember { mutableStateOf(prefs.getString(SettingsActivity.KEY_OPENAI_KEY, "") ?: "") }
    var geminiKey     by remember { mutableStateOf(prefs.getString(SettingsActivity.KEY_GEMINI_KEY, "") ?: "") }
    var ttsRate       by remember { mutableFloatStateOf(prefs.getFloat(SettingsActivity.KEY_TTS_RATE, 0.95f)) }
    var ttsPitch      by remember { mutableFloatStateOf(prefs.getFloat(SettingsActivity.KEY_TTS_PITCH, 1.1f)) }
    var charSize      by remember { mutableStateOf(prefs.getString(SettingsActivity.KEY_CHAR_SIZE, "medium") ?: "medium") }
    var sleepTimeout  by remember { mutableIntStateOf(prefs.getInt(SettingsActivity.KEY_SLEEP_TIMEOUT, 60)) }
    var showClearDialog by remember { mutableStateOf(false) }

    fun save() {
        prefs.edit()
            .putString(SettingsActivity.KEY_AI_PROVIDER,   provider)
            .putString(SettingsActivity.KEY_OPENAI_KEY,    openAiKey)
            .putString(SettingsActivity.KEY_GEMINI_KEY,    geminiKey)
            .putFloat(SettingsActivity.KEY_TTS_RATE,       ttsRate)
            .putFloat(SettingsActivity.KEY_TTS_PITCH,      ttsPitch)
            .putString(SettingsActivity.KEY_CHAR_SIZE,     charSize)
            .putInt(SettingsActivity.KEY_SLEEP_TIMEOUT,    sleepTimeout)
            .apply()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFAF8FF))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("⚙ Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7E57C2))
            TextButton(onClick = { save(); onClose() }) {
                Text("Save & Close", color = Color(0xFF7E57C2))
            }
        }

        HorizontalDivider(color = Color(0xFFE0E0E0))

        // ── AI Provider ──────────────────────────────────────────────
        SettingsSection(title = "AI Provider") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProviderChip(label = "OpenAI",  selected = provider == "openai",  onClick = { provider = "openai" })
                ProviderChip(label = "Gemini",  selected = provider == "gemini",  onClick = { provider = "gemini" })
            }
        }

        // ── API Keys ─────────────────────────────────────────────────
        SettingsSection(title = "API Keys") {
            Text(
                "Keys are stored locally on your device only.",
                fontSize = 11.sp, color = Color.Gray,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            ApiKeyField(
                label       = "OpenAI API Key",
                value       = openAiKey,
                placeholder = "sk-proj-...",
                onValueChange = { openAiKey = it }
            )
            Spacer(Modifier.height(8.dp))
            ApiKeyField(
                label       = "Gemini API Key",
                value       = geminiKey,
                placeholder = "AIza...",
                onValueChange = { geminiKey = it }
            )
        }

        // ── Voice ────────────────────────────────────────────────────
        SettingsSection(title = "Voice") {
            SliderRow(
                label    = "Speech Rate",
                value    = ttsRate,
                range    = 0.5f..2.0f,
                display  = { "%.2fx".format(it) },
                onChange = { ttsRate = it }
            )
            Spacer(Modifier.height(8.dp))
            SliderRow(
                label    = "Pitch",
                value    = ttsPitch,
                range    = 0.5f..2.0f,
                display  = { "%.2fx".format(it) },
                onChange = { ttsPitch = it }
            )
        }

        // ── Character ────────────────────────────────────────────────
        SettingsSection(title = "Character") {
            Text("Avatar Size", fontSize = 13.sp, color = Color(0xFF616161))
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("small", "medium", "large").forEach { size ->
                    ProviderChip(
                        label    = size.replaceFirstChar { it.uppercase() },
                        selected = charSize == size,
                        onClick  = { charSize = size }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            SliderRow(
                label    = "Sleep after (seconds)",
                value    = sleepTimeout.toFloat(),
                range    = 10f..300f,
                display  = { "${it.toInt()}s" },
                onChange = { sleepTimeout = it.toInt() }
            )
        }

        // ── Danger Zone ──────────────────────────────────────────────
        SettingsSection(title = "Conversation") {
            OutlinedButton(
                onClick = { showClearDialog = true },
                colors  = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE53935)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Clear Conversation History")
            }
        }
    }

    // Confirm dialog for clearing history
    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title   = { Text("Clear History?") },
            text    = { Text("This will restart the assistant and erase the current conversation.") },
            confirmButton = {
                TextButton(onClick = { showClearDialog = false; onClearHistory() }) {
                    Text("Clear", color = Color(0xFFE53935))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF7E57C2))
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
private fun ProviderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) Color(0xFF7E57C2) else Color(0xFFF0EDF8))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text      = label,
            fontSize  = 13.sp,
            color     = if (selected) Color.White else Color(0xFF7E57C2),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun ApiKeyField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    var showKey by remember { mutableStateOf(false) }

    Column {
        Text(label, fontSize = 12.sp, color = Color(0xFF757575))
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFF5F5F5))
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value         = value,
                onValueChange = onValueChange,
                textStyle     = TextStyle(fontSize = 12.sp, color = Color(0xFF212121)),
                cursorBrush   = SolidColor(Color(0xFF7E57C2)),
                singleLine    = true,
                visualTransformation = if (showKey) VisualTransformation.None
                                       else PasswordVisualTransformation(),
                modifier      = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(placeholder, fontSize = 12.sp, color = Color(0xFFBDBDBD))
                    }
                    inner()
                }
            )
            Text(
                text = if (showKey) "Hide" else "Show",
                fontSize = 11.sp,
                color    = Color(0xFF7E57C2),
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showKey = !showKey }
                    .padding(start = 6.dp)
            )
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: (Float) -> String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 12.sp, color = Color(0xFF757575))
            Text(display(value), fontSize = 12.sp, color = Color(0xFF7E57C2), fontWeight = FontWeight.Medium)
        }
        Slider(
            value    = value,
            onValueChange = onChange,
            valueRange = range,
            colors   = SliderDefaults.colors(
                thumbColor       = Color(0xFF7E57C2),
                activeTrackColor = Color(0xFF7E57C2)
            )
        )
    }
}
