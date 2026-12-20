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
        // Its own package id: this variant installs next to the Media3 VidHub instead of
        // replacing it.
        applicationId = "com.rahul.vidhub.mpv"
        minSdk = 26
        targetSdk = 36
        versionCode = 6
        versionName = "v1.5"
    }

    packaging {
        jniLibs {
            // yt-dlp's bundled Python and ffmpeg binaries must exist as real files on disk.
            useLegacyPackaging = true
        }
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
            // A separate package so a debug build can never clash with the release app.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
            }
        }
        release {
            isMinifyEnabled = false
            // Phones only: libmpv, FFmpeg and yt-dlp's Python are huge per ABI.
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

    // Playback engine: libmpv. This is Jellyfin's repackaging of the mpv-android JNI
    // library: static MPVLib API, libmpv.so + FFmpeg for arm64-v8a, armeabi-v7a, x86, x86_64.
    // (io.github.abdallahmehiz:mpv-android-lib 0.2.2 exposes a different, instance-based
    // is.xyz.mpv.MPV API, so it does not match the calls in mpv/MpvEngine.kt.)
    implementation("dev.jdtech.mpv:libmpv:0.1.4")

    // yt-dlp for streaming from YouTube and ~1000 other sites (GPL-3.0), plus its FFmpeg build
    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")

    // Thumbnails from video files
    implementation("io.coil-kt.coil3:coil-compose:3.2.0")
    implementation("io.coil-kt.coil3:coil-video:3.2.0")

    // Subtitle downloads (OpenSubtitles REST API)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
