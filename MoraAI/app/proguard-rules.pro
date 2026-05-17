# MoraAI ProGuard Rules
# ═══════════════════════════════════════════════════════════════════════

# Keep Gson data classes (used for API JSON serialization)
# Without this, Gson can't serialize/deserialize field names
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer

# Keep all API data classes (OpenAI/Gemini request/response models)
-keep class com.mora.ai.ai.** { *; }

# Keep Coroutines debug info
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }

# Coil
-keep class coil.** { *; }

# Keep Compose classes
-keep class androidx.compose.** { *; }
