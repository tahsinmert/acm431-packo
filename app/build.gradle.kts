import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Sunucu adresi. Varsayılan 10.0.2.2, emülatörden bilgisayarın kendisi demektir.
// Gerçek telefonda local.properties dosyasına packo.apiUrl=http://<bilgisayar-ip>:8080 yazın.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val apiBaseUrl: String = providers.gradleProperty("packo.apiUrl").orNull
    ?: localProperties.getProperty("packo.apiUrl")
    ?: "http://10.0.2.2:8080"

android {
    namespace = "com.kargoroo.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.kargoroo.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    // Android'deki org.json birim testlerinde çalışmaz, gerçek kütüphaneyi ekliyoruz.
    testImplementation("org.json:json:20240303")
}
