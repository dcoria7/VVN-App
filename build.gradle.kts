// Raíz: solo declara los plugins para que las versiones se resuelvan una vez.
// Nada se aplica aquí; cada módulo aplica lo que necesita.
plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.skie) apply false
}
