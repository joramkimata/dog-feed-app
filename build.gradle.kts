plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
// AGP 9 compiles Kotlin built-in; org.jetbrains.kotlin.android must NOT be applied.
