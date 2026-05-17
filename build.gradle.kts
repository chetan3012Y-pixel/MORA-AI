// Root build.gradle.kts
// Defines plugin versions used across all modules.
// Using version catalog pattern for maintainability.

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
