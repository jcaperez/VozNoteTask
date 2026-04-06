plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.voznote.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.voznote.app"
        minSdk = 31
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Read secrets from local.properties (not committed to VCS)
        val localPropsFile = rootProject.file("local.properties")
        val localProps = if (localPropsFile.exists()) {
            localPropsFile.reader().use { reader ->
                @Suppress("UNCHECKED_CAST")
                val props = hashMapOf<String, String>()
                reader.forEachLine { line ->
                    if (line.contains("=") && !line.startsWith("#")) {
                        val (k, v) = line.split("=", limit = 2)
                        props[k.trim()] = v.trim()
                    }
                }
                props
            }
        } else emptyMap()

        buildConfigField("String", "GOOGLE_CLIENT_ID",
            "\"${localProps["google.client.id"] ?: ""}\"")
        buildConfigField("String", "GOOGLE_CLIENT_SECRET",
            "\"${localProps["google.client.secret"] ?: ""}\"")

    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        buildConfig = true
    }
}

dependencies {
    // AndroidX Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)

    // Lifecycle
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)

    // Navigation
    implementation(libs.navigation.compose)

    // Hilt DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Room DB
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // WorkManager
    implementation(libs.work.runtime.ktx)
    implementation(libs.hilt.work)
    ksp(libs.hilt.work.compiler)

    // Networking (para fases futuras: Claude API, Whisper API)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Media3 (reproduccion de audio)
    implementation(libs.media3.exoplayer)

    // Google Auth (Credential Manager)
    implementation(libs.credentials)
    implementation(libs.credentials.play.services)
    implementation(libs.google.id)

    // Google Location
    implementation(libs.play.services.location)

    // Google Sign-In (OAuth with scopes)
    implementation(libs.play.services.auth)

    // Encrypted SharedPreferences
    implementation(libs.security.crypto)

    // Android Auto (Car App Library)
    implementation(libs.car.app)
    implementation(libs.car.app.projected)
}
