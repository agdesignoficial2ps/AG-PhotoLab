plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val agAiBackendUrl = providers.gradleProperty("AG_AI_BACKEND_URL").orNull.orEmpty()

android {
    namespace = "com.agdesign.agphotolab"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.agdesign.agphotolab"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.7.0"
        ndk { abiFilters += listOf("arm64-v8a") }
        buildConfigField("String", "AI_BACKEND_URL", "\"${agAiBackendUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("com.google.mlkit:segmentation-selfie:16.0.0-beta6")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
