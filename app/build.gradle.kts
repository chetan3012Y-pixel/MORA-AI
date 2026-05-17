// app/build.gradle.kts
// App module build script.
// Configures Android SDK targets, Kotlin, Compose, and all runtime dependencies.

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.mora.ai"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mora.ai"
        minSdk = 29          // Android 10 minimum as specified
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // API keys injected at build time from local.properties
        // In local.properties add: OPENAI_API_KEY=sk-...
        // NEVER commit local.properties to git
        buildConfigField(
            "String",
            "OPENAI_API_KEY",
            "\"${project.findProperty("OPENAI_API_KEY") ?: ""}\""
        )
        buildConfigField(
            "String",
            "GEMINI_API_KEY",
            "\"${project.findProperty("GEMINI_API_KEY") ?: ""}\""
        )
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isDebuggable = true
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true  // Needed for API key BuildConfig fields
    }

    // Packaging options to avoid duplicate file conflicts
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("com.google.android.material:material:1.12.0")
    // Core Android KTX
    implementation(libs.androidx.core.ktx)

    // Lifecycle: ViewModel + Service lifecycle awareness
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.service)

    // Jetpack Compose BOM (ensures compatible versions)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.runtime.livedata)
    implementation(libs.androidx.activity.compose)

    // Kotlin Coroutines for async AI calls + voice
    implementation(libs.kotlinx.coroutines.android)

    // OkHttp for OpenAI/Gemini REST API calls
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)  // Logs API requests in debug

    // Gson for JSON parsing of API responses
    implementation(libs.gson)

    // Coil for loading PNG/GIF character animations
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)  // GIF support for animated character

    // Debug tools
    debugImplementation(libs.compose.ui.tooling)

    // Unit tests (run on JVM — no device needed)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("androidx.test:core:1.6.1")

    // Instrumented tests (run on device/emulator)
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
