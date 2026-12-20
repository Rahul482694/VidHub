import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// The release keystore is supplied by CI (GitHub secrets). When it isn't there,
// the release build simply stays unsigned, so a plain local build still works.
val keystorePath: String? = System.getenv("VIDHUB_KEYSTORE")

android {
    namespace = "com.rahul.vidhub"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.rahul.vidhub"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "v1.2"
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("VIDHUB_STORE_PASSWORD")
                keyAlias = System.getenv("VIDHUB_KEY_ALIAS")
                keyPassword = System.getenv("VIDHUB_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // A separate package so a debug build can never clash with the release
            // app already installed on a phone.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
            }
        }
        release {
            isMinifyEnabled = false
            // Phones only: dropping x86/x86_64 keeps the download around 40 MB.
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
            if (keystorePath != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // Compose + Material 3
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")

    // Local database for watch progress
    implementation("androidx.room:room-runtime:2.8.0")
    implementation("androidx.room:room-ktx:2.8.0")
    ksp("androidx.room:room-compiler:2.8.0")

    // Player. Every Media3 artifact is pinned to the same version (see the
    // resolution strategy at the bottom of this file) so nothing upgrades a piece of it.
    implementation("androidx.media3:media3-common:1.11.1")
    implementation("androidx.media3:media3-datasource:1.11.1")
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")

    // FFmpeg software decoders (DTS, TrueHD, AC3/E-AC3, FLAC, Opus, plus H.264/HEVC/VP9/AV1 video).
    // The first number must match the Media3 version above.
    implementation("io.github.anilbeesetti:nextlib-media3ext:1.11.1-0.19.0")

    // Thumbnails from video files
    implementation("io.coil-kt.coil3:coil-compose:3.2.0")
    implementation("io.coil-kt.coil3:coil-video:3.2.0")

    // Subtitle downloads (OpenSubtitles REST API)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}

// One Media3 version for the whole app: transitive dependencies (NextLib included)
// can never pull in a different media3-* build.
configurations.configureEach {
    resolutionStrategy {
        force(
            "androidx.media3:media3-common:1.11.1",
            "androidx.media3:media3-datasource:1.11.1",
            "androidx.media3:media3-decoder:1.11.1",
            "androidx.media3:media3-exoplayer:1.11.1",
            "androidx.media3:media3-exoplayer-dash:1.11.1",
            "androidx.media3:media3-exoplayer-hls:1.11.1",
            "androidx.media3:media3-extractor:1.11.1",
            "androidx.media3:media3-container:1.11.1",
            "androidx.media3:media3-ui:1.11.1"
        )
    }
}
