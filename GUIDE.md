# MoraAI — Complete Developer Guide
## Floating Anime AI Assistant for Android

---

## 1. QUICK START

### Prerequisites
- Android Studio Hedgehog (2023.1.1) or newer
- JDK 17 (bundled with Android Studio)
- Android device running Android 10+ (API 29+)
- OpenAI API key **or** Google Gemini API key (Gemini has a free tier)

### Setup Steps

```bash
# 1. Clone / open project in Android Studio

# 2. Create local.properties in project root (copy from template)
cp local.properties.template local.properties

# 3. Add your API key to local.properties:
echo "OPENAI_API_KEY=sk-your-key-here" >> local.properties
# OR for free Gemini:
echo "GEMINI_API_KEY=your-gemini-key" >> local.properties

# 4. Add placeholder drawables for other states (copy mora_idle.xml five times)
# cp mora_idle.xml mora_happy.xml
# cp mora_idle.xml mora_thinking.xml
# etc.

# 5. Connect Android device with USB Debugging enabled
# 6. Run app from Android Studio (Shift+F10)
```

---

## 2. FILE-BY-FILE EXPLANATION

### `MoraApplication.kt`
**What it does:** Runs before everything. Creates the notification channel.
**Why it matters:** On Android 8+, you MUST create a notification channel before
posting any notification. Foreground services require a notification. If this
channel doesn't exist, `startForeground()` throws `ForegroundServiceNotificationException`.

---

### `MainActivity.kt`
**What it does:** The launcher screen. Checks/requests permissions, then starts the service.
**Key concept:** After all permissions are granted, it calls `startForegroundService()`
and could call `finish()` — because the overlay IS the app. The Activity is just
the permission gateway.

**Permission flow:**
```
onCreate()
  → setContent { PermissionScreen }
  
onResume() [called every time app comes to foreground]
  → refreshPermissionStates()
    → Settings.canDrawOverlays()     // For overlay
    → checkSelfPermission(RECORD_AUDIO)  // For mic
  → Updates Compose state → UI re-renders
```

---

### `FloatingAssistantService.kt`
**What it does:** The persistent background component that keeps the overlay alive.
**Why LifecycleService?** Regular `Service` has no lifecycle. `LifecycleService`
gives lifecycle-aware components (like LiveData collectors) proper STARTED/STOPPED
events. Our overlay ComposeView needs a lifecycle owner — this service provides it.

**Critical timing:**
```
onStartCommand() called
    ↓
startForeground() ← MUST happen within 5 seconds on Android 8+
    ↓
overlayManager.showOverlay()
    ↓
Service runs indefinitely
    ↓
User taps ✕ → stopSelf() → onDestroy() → overlay removed
```

**START_STICKY:** If the system kills the service due to memory pressure,
Android will restart it with a null Intent. This brings Mora back after
the system kills her.

---

### `OverlayManager.kt`
**What it does:** Creates and manages the WindowManager overlay window.
**The hardest part of this whole project.**

**Why ComposeView needs fake lifecycle owners:**
When you use ComposeView inside a Service (not an Activity), there's no
LifecycleOwner, ViewModelStoreOwner, or SavedStateRegistryOwner in the
view tree. Compose REQUIRES these. We create `OverlayLifecycleOwner` which
implements all three interfaces and manually controls the lifecycle events.

**Window flags explained:**
```kotlin
FLAG_NOT_FOCUSABLE    // Window doesn't steal soft keyboard focus
                      // Without this: typing in other apps opens keyboard for Mora
FLAG_NOT_TOUCH_MODAL  // Touches outside our view pass through to underlying apps
                      // Without this: tapping YouTube behind Mora pauses it wrong
FLAG_LAYOUT_NO_LIMITS // Window can extend beyond screen edges
                      // Needed for dragging to screen corners
```

**Drag implementation:**
```
ACTION_DOWN → record initial window.x, window.y and touch.rawX, touch.rawY
ACTION_MOVE → delta = current.rawX - initial.rawX
           → params.x = initialWindowX + delta
           → windowManager.updateViewLayout() to apply
```
We only start dragging after >10px movement to prevent drag triggering on taps.

---

### `AssistantViewModel.kt`
**What it does:** The MVVM brain. Coordinates all components.

**Full interaction lifecycle:**
```
startListening() called
    ↓
SpeechRecognitionManager.startListening()
    ↓
onResult(transcript)
    ↓
characterState → Thinking
    ↓
AIRepository.chat(transcript) [suspend, runs in IO dispatcher]
    ↓
OpenAIClient.sendMessage() or GeminiClient.sendMessage()
    ↓
Response received
    ↓
characterState → Speaking(response)
    ↓
TextToSpeechManager.speak(response)
    ↓
onSpeakingFinished callback
    ↓
characterState → Happy → (1 second delay) → Idle
    ↓
Sleep timer reset
```

**Sleep timer:** After 60 seconds of no interaction, character enters
`Sleeping` state (semi-transparent, idle animation). Any tap or voice
wakes her up. This reduces visual noise and saves GPU rendering.

---

### `SpeechRecognitionManager.kt`
**What it does:** Wraps `SpeechRecognizer` for speech-to-text.

**Common issues:**
1. **Must create on main thread** — SpeechRecognizer uses a Looper internally
2. **ERROR_RECOGNIZER_BUSY (8)** — previous session still active, call `cancel()` first
3. **ERROR_INSUFFICIENT_PERMISSIONS (9)** — RECORD_AUDIO not granted at runtime
4. **Emulator doesn't work well** — Google TTS/STT needs real device for reliability

---

### `TextToSpeechManager.kt`
**What it does:** Wraps Android TTS for text-to-speech output.

**Initialization is async:**
```kotlin
tts = TextToSpeech(context) { status ->
    // This callback fires on main thread when engine is ready
    // You CANNOT call speak() before this fires
}
```

**UtteranceProgressListener:** Fires `onStart()` and `onDone()` per utterance.
We use this to trigger character animation state changes:
- `onStart` → CharacterState.Speaking
- `onDone` → CharacterState.Happy → Idle

---

### `AIRepository.kt`
**What it does:** Abstracts which AI provider is active.

**Why a repository?** The ViewModel shouldn't know if it's talking to OpenAI
or Gemini. If you want to switch providers, change one line in AIRepository.
If you add a local model (Llama), you add one class and one `when` branch.

**Conversation history:**
OpenAI's API is completely stateless. Every call sends the full conversation.
We maintain `openAIHistory: MutableList<ChatMessage>` and pass it each time.
`MAX_HISTORY_SIZE = 20` prevents runaway token costs on long conversations.

---

### `CharacterAnimator.kt` + `CharacterState.kt`
**What it does:** State machine for character emotions.

**Adding a new emotion:**
1. Add `object NewEmotion : CharacterState()` to CharacterState.kt
2. Add `R.drawable.mora_newemotion` to CharacterAnimator.getDrawableForState()
3. Trigger it: `_characterState.value = CharacterState.NewEmotion`

**For GIF animations:** Place `.gif` files in `res/drawable/`.
Coil's GifDecoder handles them automatically when loaded via AsyncImage.

---

## 3. COMMON ANDROID OVERLAY ISSUES & SOLUTIONS

### Issue 1: "Unable to add window — permission denied"
```
android.view.WindowManager$BadTokenException: Unable to add window android.view.ViewRootImpl
Permission denied for window type 2038
```
**Cause:** `SYSTEM_ALERT_WINDOW` not granted.
**Fix:** `Settings.canDrawOverlays()` before calling `windowManager.addView()`.
Add a guard in `showOverlay()` — we already do this.

---

### Issue 2: ComposeView crashes with "No lifecycle owner found"
```
java.lang.IllegalStateException: CompositionLocal LocalLifecycleOwner not present
```
**Cause:** ComposeView inside a Service has no LifecycleOwner.
**Fix:** The `OverlayLifecycleOwner` class in `OverlayManager.kt` solves this.
Must call `setViewTreeLifecycleOwner()`, `setViewTreeViewModelStoreOwner()`,
and `setViewTreeSavedStateRegistryOwner()` BEFORE `setContent {}`.

---

### Issue 3: Overlay doesn't receive touch events
**Cause:** Window type flags are wrong.
**Fix:**
```kotlin
FLAG_NOT_TOUCH_MODAL  // MUST be set — passes touches through to underlying app
```
If you add `FLAG_NOT_TOUCHABLE`, your entire overlay becomes non-interactive.

---

### Issue 4: Soft keyboard opens when tapping talk button
**Cause:** Window is focusable (default).
**Fix:** `FLAG_NOT_FOCUSABLE` must be set. But this means EditText in overlay
won't work — you'd need to temporarily remove and re-add the window with
different flags when you need keyboard input.

---

### Issue 5: Overlay disappears when device rotates
**Cause:** WindowManager LayoutParams uses pixel coordinates, but screen width/height swap.
**Fix:** Store position as percentage of screen width and recalculate on config change.
Or set `configChanges` in manifest. For a floating overlay service, listen to
`Configuration.orientation` changes and reposition the overlay.

---

## 4. BATTERY OPTIMIZATION PROBLEMS & SOLUTIONS

### Problem: Service killed on battery saver
Android's Doze mode and Battery Saver aggressively kill background services.
Even foreground services can be affected on aggressive OEM implementations
(Xiaomi MIUI, Huawei EMUI, OnePlus OxygenOS).

### Solutions:

**1. Request battery optimization exemption (best approach):**
```kotlin
// In settings or on first run:
val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
    data = Uri.parse("package:${context.packageName}")
}
context.startActivity(intent)
```
Requires `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission in manifest.
**Note:** Google Play has restrictions on using this in apps distributed on Play Store.
Check Play Policy before using for public releases.

**2. Reduce wake locks and work:**
- Don't use `PARTIAL_WAKE_LOCK` unless absolutely necessary
- SpeechRecognizer uses mic only during active sessions (not continuously)
- Sleep mode reduces rendering work

**3. OEM-specific workarounds:**
Different manufacturers have different battery optimization UIs:
- Xiaomi: Settings → Apps → Manage apps → [app] → Battery saver → No restrictions
- Huawei: Settings → Battery → App launch → Manual manage
- Samsung: Settings → Apps → [app] → Battery → Unrestricted

**4. Use WorkManager for deferred tasks:**
Memory system, sync operations, and non-real-time AI calls should use
`WorkManager` which is battery-aware and survives Doze mode.

---

## 5. ANDROID BACKGROUND SERVICE LIMITATIONS

### Android 8.0+ (API 26+) Background Execution Limits
- Background services are killed within ~1 minute of app going background
- Solution: Use FOREGROUND service (what we do) or JobScheduler/WorkManager

### Android 12+ (API 31+) Foreground Service Launch Restrictions
- Cannot start a foreground service from background (when app is not visible)
  with a few exceptions (high-priority FCM notification, user interaction)
- Our app starts the service from MainActivity (user interaction) — this is allowed

### Android 14+ (API 34+) Foreground Service Types
- Must specify `android:foregroundServiceType` in manifest
- Must have corresponding permission (`FOREGROUND_SERVICE_MICROPHONE`, etc.)
- We use `specialUse` which requires Play Store justification

### SpeechRecognizer Limitations
- Requires network by default (Google's cloud recognition)
- Offline recognition: enable with `EXTRA_PREFER_OFFLINE = true` (less accurate)
- Maximum 60 seconds of continuous listening per session
- Cannot run multiple recognizers simultaneously

---

## 6. TESTING ON ANDROID DEVICE

### Enable Developer Options
```
Settings → About Phone → Tap "Build Number" 7 times
Settings → Developer Options → Enable USB Debugging
```

### ADB Commands for Debugging

```bash
# Check if service is running
adb shell dumpsys activity services com.mora.ai

# Check overlay permission
adb shell appops get com.mora.ai SYSTEM_ALERT_WINDOW

# Grant overlay permission via ADB (for testing, not production)
adb shell appops set com.mora.ai SYSTEM_ALERT_WINDOW allow

# Grant microphone via ADB
adb shell pm grant com.mora.ai android.permission.RECORD_AUDIO

# Watch logs in real time (filter to our app)
adb logcat -s MoraService MoraSTT MoraTTS MoraAI MoraOpenAI MoraGemini

# Kill and restart service
adb shell am stopservice com.mora.ai/.services.FloatingAssistantService
adb shell am startforegroundservice com.mora.ai/.services.FloatingAssistantService

# Dump window manager info (shows our overlay)
adb shell dumpsys window windows | grep -i mora
```

### Testing Checklist
- [ ] App installs without errors
- [ ] Permission screen shows both overlay + mic cards
- [ ] Tapping "Open Settings" for overlay goes to correct Settings page
- [ ] After granting overlay, onResume() detects it (no app restart needed)
- [ ] Service starts and notification appears in status bar
- [ ] Floating window appears on screen
- [ ] Window is draggable
- [ ] Minimize button shrinks to small circle
- [ ] Tap circle expands back to full view
- [ ] Tap TALK button → listening starts (button turns red)
- [ ] Speak → partial transcript appears
- [ ] Release → character goes to Thinking state
- [ ] AI response appears in speech bubble
- [ ] TTS speaks the response
- [ ] Character goes Happy then back to Idle
- [ ] After 60s inactivity → Sleeping state (semi-transparent)
- [ ] Tap character → wakes up
- [ ] Tap ✕ → overlay closes, service stops, notification gone

---

## 7. FUTURE EXPANSION GUIDE

### Live2D Avatar
Replace `CharacterAnimator.getDrawableForState()` with Live2D motion triggers.
Use the Live2D Cubism SDK for Android. Architecture is ready — only the
animator class changes.

### Wake Word
Use Picovoice Porcupine or Snowboy:
```kotlin
// Porcupine example:
val porcupine = Porcupine.Builder()
    .setAccessKey("your-key")
    .setKeyword(BuiltInKeyword.HEY_SIRI)  // customize
    .build(context)
```
Run in background thread, trigger `startListening()` on detection.

### Memory System
Add Room database to persist conversations:
```kotlin
@Entity data class ConversationMessage(
    @PrimaryKey val id: Long = 0,
    val role: String,
    val content: String,
    val timestamp: Long
)
```
Load recent messages in AIRepository on startup.

### Local AI Model
Add Llama.cpp Android port (llama.cpp JNI bindings) or Google MediaPipe LLM.
Add `Provider.LOCAL` to `AIRepository.Provider` enum and implement.

### Emotion Engine
Analyze AI response sentiment before TTS:
```kotlin
val emotion = EmotionAnalyzer.analyze(aiResponse)
_characterState.value = when (emotion) {
    Emotion.JOY -> CharacterState.Happy
    Emotion.CURIOUS -> CharacterState.Thinking
    else -> CharacterState.Speaking(aiResponse)
}
```
