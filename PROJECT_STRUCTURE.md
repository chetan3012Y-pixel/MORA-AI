# MoraAI - Floating Anime AI Assistant
## Android Project Structure

```
MoraAI/
├── app/
│   ├── src/
│   │   └── main/
│   │       ├── AndroidManifest.xml
│   │       ├── java/com/mora/ai/
│   │       │   ├── MoraApplication.kt          # App entry point
│   │       │   ├── MainActivity.kt             # Permission setup UI
│   │       │   │
│   │       │   ├── services/
│   │       │   │   └── FloatingAssistantService.kt  # Core foreground service
│   │       │   │
│   │       │   ├── overlay/
│   │       │   │   ├── OverlayManager.kt        # WindowManager overlay controller
│   │       │   │   └── OverlayPermissionHelper.kt  # SYSTEM_ALERT_WINDOW helpers
│   │       │   │
│   │       │   ├── voice/
│   │       │   │   ├── SpeechRecognitionManager.kt  # STT via SpeechRecognizer
│   │       │   │   └── TextToSpeechManager.kt       # TTS via Android TTS
│   │       │   │
│   │       │   ├── ai/
│   │       │   │   ├── AIRepository.kt          # API call coordinator
│   │       │   │   ├── OpenAIClient.kt          # OpenAI REST client
│   │       │   │   └── GeminiClient.kt          # Gemini REST client
│   │       │   │
│   │       │   ├── animation/
│   │       │   │   ├── CharacterState.kt        # Emotion state enum
│   │       │   │   └── CharacterAnimator.kt     # Animation controller
│   │       │   │
│   │       │   ├── ui/
│   │       │   │   ├── FloatingView.kt          # Compose floating window
│   │       │   │   └── PermissionScreen.kt      # Permission request screen
│   │       │   │
│   │       │   └── viewmodel/
│   │       │       └── AssistantViewModel.kt    # MVVM brain
│   │       │
│   │       └── res/
│   │           ├── drawable/
│   │           │   └── (character PNG assets)
│   │           ├── raw/
│   │           │   └── (audio assets if needed)
│   │           └── values/
│   │               └── strings.xml
│   │
│   ├── build.gradle.kts
│   └── proguard-rules.pro
│
├── build.gradle.kts
├── gradle.properties
└── settings.gradle.kts
```
