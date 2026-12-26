// FHTube TV for Android TV and Google TV
pluginManagement {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/") // the same files, without Maven Central's limit on shared networks
        mavenCentral()
        gradlePluginPortal()
    }
    plugins {
        id("com.android.application") version "9.4.1"
        // FHTune's (../meetune); :app has no Kotlin
        id("org.jetbrains.kotlin.plugin.compose") version "2.3.0"
        id("org.jetbrains.kotlin.plugin.serialization") version "2.3.0"
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/") // the same files, without Maven Central's limit on shared networks
        mavenCentral()
        // The phone app's YouTube engine for FHTune (../tools/engine.init.gradle), and a library of its that is only on jitpack
        maven("../build/engine") { content { includeGroup("app.fhtube.engine") } }
        maven("https://jitpack.io") { content { includeGroupByRegex("com\\.github\\..*") } }
    }
}

rootProject.name = "meetube"
include(":app", ":meetune")
