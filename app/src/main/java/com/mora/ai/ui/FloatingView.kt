package com.mora.ai.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.request.ImageRequest
import com.mora.ai.animation.CharacterState
import com.mora.ai.viewmodel.AssistantViewModel
import com.mora.ai.viewmodel.ChatMessage

// ─────────────────────────────────────────────────────────────────────
// MoraAI Floating Overlay UI  (Complete Implementation)
//
// Features:
//  • Real hold-to-talk via pointerInput / detectTapGestures(onPress)
//  • Text-input mode toggle (keyboard vs voice)
//  • Scrollable chat history with user + Mora bubbles
//  • Animated listening pulse ring on avatar
//  • Thinking shimmer glow
//  • Minimised circular bubble with pulse
//  • Settings ⚙ + close ✕ + minimise ─ in top bar
// ─────────────────────────────────────────────────────────────────────

@Composable
fun FloatingAssistantView(
    viewModel: AssistantViewModel,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val characterState  by viewModel.characterState.collectAsState()
    val isListening     by viewModel.isListening.collectAsState()
    val isLoading       by viewModel.isLoading.collectAsState()
    val isMinimized     by viewModel.isMinimized.collectAsState()
    val errorMessage    by viewModel.errorMessage.collectAsState()
    val chatHistory     by viewModel.chatHistory.collectAsState()
    val partialTranscript by viewModel.partialTranscript.collectAsState()

    val characterAlpha by animateFloatAsState(
        targetValue = viewModel.characterAnimator.getAlphaForState(characterState),
        animationSpec = tween(600),
        label = "alpha"
    )

    if (isMinimized) {
        MinimizedBubble(
            drawableRes  = viewModel.characterAnimator.getDrawableForState(characterState),
            isListening  = isListening,
            onExpand     = { viewModel.toggleMinimize() }
        )
    } else {
        ExpandedPanel(
            characterState    = characterState,
            characterAlpha    = characterAlpha,
            drawableRes       = viewModel.characterAnimator.getDrawableForState(characterState),
            chatHistory       = chatHistory,
            partialTranscript = partialTranscript,
            isListening       = isListening,
            isLoading         = isLoading,
            errorMessage      = errorMessage,
            onCharacterTap    = { viewModel.onCharacterTapped() },
            onMinimize        = { viewModel.toggleMinimize() },
            onDismiss         = onDismiss,
            onOpenSettings    = onOpenSettings,
            onListenStart     = { viewModel.startListening() },
            onListenStop      = { viewModel.stopListening() },
            onSendText        = { viewModel.sendTextMessage(it) },
            onClearError      = { viewModel.clearError() }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────
// Minimised Bubble
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun MinimizedBubble(
    drawableRes: Int,
    isListening: Boolean,
    onExpand: () -> Unit
) {
    val context = LocalContext.current
    val imageLoader = rememberGifImageLoader(context)

    // Pulsing ring when actively listening in minimised mode
    val pulseScale by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 1f,
        targetValue  = if (isListening) 1.3f else 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulseScale"
    )

    Box(contentAlignment = Alignment.Center) {
        if (isListening) {
            Box(
                Modifier
                    .size(72.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(Color(0x55E53935))
            )
        }
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Color(0xF4FFFFFF))
                .border(2.dp, Color(0xFFCE93D8), CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onExpand
                ),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(drawableRes).crossfade(true).build(),
                imageLoader = imageLoader,
                contentDescription = "Mora — tap to expand",
                modifier = Modifier.size(50.dp)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────
// Expanded Panel
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun ExpandedPanel(
    characterState: CharacterState,
    characterAlpha: Float,
    drawableRes: Int,
    chatHistory: List<ChatMessage>,
    partialTranscript: String,
    isListening: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onCharacterTap: () -> Unit,
    onMinimize: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onListenStart: () -> Unit,
    onListenStop: () -> Unit,
    onSendText: (String) -> Unit,
    onClearError: () -> Unit
) {
    var showTextInput by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .width(240.dp)
            .wrapContentHeight()
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xF6FFFFFF))
            .border(1.5.dp, Color(0xFFCE93D8), RoundedCornerShape(24.dp)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar ── close / title / settings / minimise
        TopBar(onDismiss = onDismiss, onMinimize = onMinimize, onOpenSettings = onOpenSettings)

        // Avatar with glow rings
        AvatarSection(
            drawableRes    = drawableRes,
            characterAlpha = characterAlpha,
            isListening    = isListening,
            isLoading      = isLoading,
            characterState = characterState,
            onTap          = onCharacterTap
        )

        // Status label (Thinking… / Listening…)
        StatusLabel(isListening = isListening, isLoading = isLoading)

        // Scrollable chat bubbles
        if (chatHistory.isNotEmpty() || partialTranscript.isNotBlank()) {
            ChatHistoryPanel(
                messages          = chatHistory,
                partialTranscript = partialTranscript,
                isListening       = isListening
            )
        }

        // Error banner
        AnimatedVisibility(visible = errorMessage != null) {
            errorMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x22E53935))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onClearError() }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "⚠ $msg  (tap to dismiss)",
                        fontSize = 10.sp,
                        color = Color(0xFFB71C1C),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Input row — voice or text
        if (showTextInput) {
            TextInputRow(
                onSend            = { txt -> onSendText(txt); showTextInput = false },
                onSwitchToVoice   = { showTextInput = false }
            )
        } else {
            VoiceInputRow(
                isListening     = isListening,
                isLoading       = isLoading,
                onListenStart   = onListenStart,
                onListenStop    = onListenStop,
                onSwitchToText  = { showTextInput = true }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────
// Top Bar
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun TopBar(onDismiss: () -> Unit, onMinimize: () -> Unit, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BarButton("✕", onClick = onDismiss)
        Text("✦ Mora", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF7E57C2))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            BarButton("⚙", onClick = onOpenSettings)
            BarButton("─", onClick = onMinimize)
        }
    }
}

@Composable
private fun BarButton(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = 15.sp,
        color = Color(0xFFBDBDBD),
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(4.dp)
    )
}

// ─────────────────────────────────────────────────────────────────────
// Avatar with animated glow rings
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun AvatarSection(
    drawableRes: Int,
    characterAlpha: Float,
    isListening: Boolean,
    isLoading: Boolean,
    characterState: CharacterState,
    onTap: () -> Unit
) {
    val context = LocalContext.current
    val imageLoader = rememberGifImageLoader(context)

    // Listening pulse
    val listenAlpha by rememberInfiniteTransition(label = "la").animateFloat(
        initialValue  = 0.25f,
        targetValue   = if (isListening) 0.75f else 0.25f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label         = "listenAlpha"
    )

    // Thinking shimmer
    val thinkAlpha by rememberInfiniteTransition(label = "ta").animateFloat(
        initialValue  = 0.1f,
        targetValue   = if (isLoading) 0.45f else 0.1f,
        animationSpec = infiniteRepeatable(tween(400), RepeatMode.Reverse),
        label         = "thinkAlpha"
    )

    Box(
        modifier = Modifier
            .size(128.dp)
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        // Listening red ring
        if (isListening) {
            Box(
                Modifier
                    .fillMaxSize()
                    .alpha(listenAlpha)
                    .clip(CircleShape)
                    .background(Color(0xFFE53935))
            )
        }
        // Thinking amber shimmer
        if (isLoading) {
            Box(
                Modifier
                    .fillMaxSize()
                    .alpha(thinkAlpha)
                    .clip(CircleShape)
                    .background(Color(0xFFFFB74D))
            )
        }

        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(drawableRes)
                .crossfade(true)
                .build(),
            imageLoader = imageLoader,
            contentDescription = "Mora — ${characterState::class.simpleName}",
            modifier = Modifier
                .size(110.dp)
                .alpha(characterAlpha)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onTap() })
                }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────
// Status label
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun StatusLabel(isListening: Boolean, isLoading: Boolean) {
    val dots by rememberInfiniteTransition(label = "dots").animateFloat(
        initialValue  = 0f,
        targetValue   = 3f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Restart),
        label         = "dotVal"
    )
    val dotStr = ".".repeat((dots.toInt() % 4))

    AnimatedVisibility(
        visible = isListening || isLoading,
        enter   = fadeIn(),
        exit    = fadeOut()
    ) {
        Text(
            text = when {
                isListening -> "Listening$dotStr"
                isLoading   -> "Thinking$dotStr"
                else        -> ""
            },
            fontSize  = 11.sp,
            color     = if (isListening) Color(0xFFE53935) else Color(0xFF7E57C2),
            fontStyle = FontStyle.Italic,
            modifier  = Modifier.padding(bottom = 4.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────
// Chat History Panel
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun ChatHistoryPanel(
    messages: List<ChatMessage>,
    partialTranscript: String,
    isListening: Boolean
) {
    val listState = rememberLazyListState()

    // Auto-scroll to newest message
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    LazyColumn(
        state   = listState,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 200.dp)
            .padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(messages, key = { it.id }) { msg ->
            AnimatedVisibility(
                visible = true,
                enter   = fadeIn() + scaleIn(initialScale = 0.92f),
                exit    = fadeOut() + scaleOut()
            ) {
                if (msg.isUser) UserBubble(msg.text) else MoraBubble(msg.text)
            }
        }

        // Partial transcript while user is speaking
        if (isListening && partialTranscript.isNotBlank()) {
            item {
                Text(
                    text     = "\"$partialTranscript…\"",
                    fontSize = 11.sp,
                    color    = Color(0xFF9E9E9E),
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End,
                    maxLines  = 2,
                    overflow  = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 180.dp)
                .clip(RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp))
                .background(Color(0xFF7E57C2))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(text, fontSize = 11.sp, color = Color.White, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun MoraBubble(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 180.dp)
                .clip(RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                .background(Color(0xFFF3E5F5))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(text, fontSize = 11.sp, color = Color(0xFF4A148C), lineHeight = 15.sp)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────
// Voice Input Row  (Hold-to-Talk)
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun VoiceInputRow(
    isListening: Boolean,
    isLoading: Boolean,
    onListenStart: () -> Unit,
    onListenStop: () -> Unit,
    onSwitchToText: () -> Unit
) {
    val btnColor by animateColorAsState(
        targetValue = when {
            isLoading   -> Color(0xFFB39DDB)
            isListening -> Color(0xFFE53935)
            else        -> Color(0xFF7E57C2)
        },
        animationSpec = tween(300),
        label = "btnColor"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Switch to text input
        Text(
            text  = "⌨",
            fontSize = 20.sp,
            color    = Color(0xFFB0BEC5),
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSwitchToText
                )
                .padding(4.dp)
        )

        // ── HOLD-TO-TALK ──────────────────────────────────────────
        // pointerInput + detectTapGestures(onPress) is the correct
        // Compose pattern for press-down / release detection.
        // onPress { ... tryAwaitRelease() ... } suspends between the
        // two events so we get exact finger-down / finger-up times.
        Box(
            modifier = Modifier
                .height(42.dp)
                .width(130.dp)
                .clip(RoundedCornerShape(21.dp))
                .background(btnColor)
                .pointerInput(isLoading) {
                    if (!isLoading) {
                        detectTapGestures(
                            onPress = {
                                onListenStart()
                                tryAwaitRelease()   // suspends here until finger lifts
                                onListenStop()
                            }
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when {
                    isLoading   -> "Thinking…"
                    isListening -> "● Release"
                    else        -> "Hold to Talk"
                },
                fontSize   = 12.sp,
                fontWeight = FontWeight.Medium,
                color      = Color.White
            )
        }

        // Right-side spacer (keeps button centred)
        Spacer(Modifier.width(28.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────
// Text Input Row
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun TextInputRow(
    onSend: (String) -> Unit,
    onSwitchToVoice: () -> Unit
) {
    var text by remember { mutableStateOf("") }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Switch back to voice
        Text(
            text  = "🎤",
            fontSize = 18.sp,
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSwitchToVoice
                )
                .padding(4.dp)
        )

        // Text field
        BasicTextField(
            value         = text,
            onValueChange = { text = it },
            textStyle     = TextStyle(fontSize = 12.sp, color = Color(0xFF212121)),
            cursorBrush   = SolidColor(Color(0xFF7E57C2)),
            singleLine    = true,
            modifier      = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFFF0EEF8))
                .padding(horizontal = 10.dp, vertical = 9.dp),
            decorationBox = { inner ->
                if (text.isEmpty()) {
                    Text("Type a message…", fontSize = 12.sp, color = Color(0xFFBDBDBD))
                }
                inner()
            }
        )

        // Send button
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (text.isNotBlank()) Color(0xFF7E57C2) else Color(0xFFE0E0E0))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    val trimmed = text.trim()
                    if (trimmed.isNotBlank()) {
                        onSend(trimmed)
                        text = ""
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text("↑", fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────
// Helpers
// ─────────────────────────────────────────────────────────────────────

@Composable
private fun rememberGifImageLoader(context: android.content.Context): ImageLoader {
    return remember {
        ImageLoader.Builder(context)
            .components { add(GifDecoder.Factory()) }
            .build()
    }
}
