import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

// Persetujuan online (Supabase): isi sinau-online.properties di akar repo. Kosong = tanpa gerbang izin.
val online = Properties().apply {
    rootProject.file("sinau-online.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun quoted(v: String?): String = "\"" + (v ?: "").trim().replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    namespace = "id.sinau"
    compileSdk = 35
    defaultConfig {
        applicationId = "id.sinau"
        minSdk = 26
        targetSdk = 35
        versionCode = 15
        versionName = "1.4.1"
        buildConfigField("String", "SUPABASE_URL", quoted(online.getProperty("SUPABASE_URL")))
        buildConfigField("String", "SUPABASE_KEY", quoted(online.getProperty("SUPABASE_ANON_KEY")))
        // Nomor build GitHub Actions (build-N di Releases) untuk pemberitahuan update; 0 = build lokal.
        buildConfigField("int", "BUILD_NUMBER", (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0).toString())
        buildConfigField("String", "REPO", "\"Galang6sa/reven-eth\"")
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    // Ekstraksi teks PDF materi untuk AI (berjalan di HP)
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
}
