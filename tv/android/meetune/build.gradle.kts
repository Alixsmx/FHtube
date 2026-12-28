// FHTune TV: YouTube Music for FHTube TV, an app of its own that is downloaded only if the viewer wants it (the logo's
// menu). It has no entry on the home screen and no sign-in: FHTube TV opens it and hands it the
// account in use (com.nuvio.tv.MainActivity). Its screens and player are the music section of Nuvio One, itself made
// from BitChord (both GPL-3.0: README.md), under their own package names, so what changes there can be taken over. YouTube
// itself is asked by the phone app's engine (../../tools/engine.init.gradle).
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// (its own version, as it changes less often than the app: x.y.z is versionCode x * 10000 + y * 100 + z)
val meetune = "1.7.1"

val keys = Properties().apply {
    val file = rootProject.file("../keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.nuvio.tv"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.fhtube.tv.fhtune"
        minSdk = 24
        targetSdk = 36
        versionName = meetune
        versionCode = meetune.split(".").map { it.toInt() }.let { it[0] * 10000 + it[1] * 100 + it[2] }
        // Services that ask for a key of the app's own: off without one
        for (key in listOf("GOOGLE_DRIVE_CLIENT_ID", "GOOGLE_DRIVE_CLIENT_SECRET", "LASTFM_API_KEY", "LASTFM_SECRET",
                "SPOTIFY_CLIENT_ID", "SPOTIFY_LINK_BASE_URL")) {
            buildConfigField("String", key, "\"\"")
        }
        // (opened by FHTube TV with its account; music as an app of its own is FH Music)
        buildConfigField("boolean", "STANDALONE", "false")
        // (the engine's script runner is built for ARM alone)
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    signingConfigs {
        create("release") {
            if (keys.containsKey("storeFile")) {
                storeFile = file(keys.getProperty("storeFile"))
                storePassword = keys.getProperty("storePassword")
                keyAlias = keys.getProperty("keyAlias")
                keyPassword = keys.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (keys.containsKey("storeFile")) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-engine.pro", "proguard-rules.pro")
        }
    }

    packaging {
        // (compressed: an APK to download)
        jniLibs { useLegacyPackaging = true }
        resources { excludes += listOf("META-INF/*.version", "META-INF/INDEX.LIST", "META-INF/DEPENDENCIES") }
    }

    lint { checkReleaseBuilds = false }
}

configurations.all {
    exclude(group = "org.conscrypt")
}

val media3 = "1.8.1"
val ktor = "3.1.1"
dependencies {
    implementation("app.fhtube.engine:youtubeapi:1")
    implementation("app.fhtube.engine:sharedutils:1")
    implementation("app.fhtube.engine:mediaserviceinterfaces:1")
    implementation("io.reactivex.rxjava3:rxjava:3.1.12")

    implementation("org.jetbrains.kotlin:kotlin-stdlib:2.3.0")
    implementation(platform("androidx.compose:compose-bom:2026.05.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.tv:tv-material:1.1.0-rc01")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.3.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-dash:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-datasource-okhttp:$media3")
    implementation("androidx.media3:media3-session:$media3")
    implementation("androidx.media3:media3-ui:$media3")

    implementation("io.ktor:ktor-client-okhttp:$ktor")
    implementation("io.ktor:ktor-client-content-negotiation:$ktor")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktor")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")
    // (the pages a phone opens: Party, setup and sharing)
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    implementation("com.google.zxing:core:3.5.3")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
}
