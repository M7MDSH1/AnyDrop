import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.anydrop.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.anydrop.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 25
        versionName = "2.5.1"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // Release signing from keystore.properties beside settings.gradle.kts (git-ignored: storeFile, storePassword,
    // keyAlias, keyPassword), so `gradlew assembleRelease` signs on its own. Without it, sign in Android Studio as before.
    val keystore = rootProject.file("keystore.properties")
    signingConfigs {
        if (keystore.exists()) create("release") {
            val p = Properties().apply { keystore.inputStream().use { load(it) } }
            storeFile = file(p.getProperty("storeFile"))
            storePassword = p.getProperty("storePassword")
            keyAlias = p.getProperty("keyAlias")
            keyPassword = p.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            if (keystore.exists()) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // The heavy native libs (ffmpeg, ffprobe, python, qjs) are bundled per-ABI.
    // Shipping all 4 ABIs quadruples the size (~200 MB). Split per-ABI so each user
    // installs ONLY the libs their phone needs. Real phones are arm64-v8a (and a few
    // old ones armeabi-v7a); x86/x86_64 are emulators only.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            // A universal APK (all included ABIs) is still produced for convenience.
            isUniversalApk = true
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.collection.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
    implementation(libs.media3.session)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.media3.transformer)
    implementation(libs.media3.effect)

    implementation(libs.coil.compose)
    implementation(libs.coil.video)

    implementation(libs.coroutines.core)
    implementation(libs.coroutines.android)

    implementation(libs.youtubedl.android)
    implementation(libs.youtubedl.ffmpeg)
    // To read yt-dlp's JSON with the library's own mapper (the library brings it at runtime).
    compileOnly(libs.jackson.databind)

    // Torrents (magnet links, .torrent files). The ABI splits above keep each APK to its own
    // native library; x86_64 is only for emulator builds.
    implementation(libs.libtorrent4j)
    implementation(libs.libtorrent4j.arm64)
    implementation(libs.libtorrent4j.arm)
    implementation(libs.libtorrent4j.emulator)

    testImplementation(libs.junit)
    // Real org.json implementation for JVM unit tests (Android's is a stub).
    testImplementation("org.json:json:20240303")
}
