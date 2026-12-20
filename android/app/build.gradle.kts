// LiteRT-LM 0.20.1 and 0.21.0 ship Java 25 classes (class file version 69). The D8 inside
// AGP 8.10.1 stops at "Unsupported class file major version 69" in :app:mergeExtDexDebug, so
// this puts a newer R8/D8 on the build classpath. 8.13.25 dexes the LiteRT-LM jar (checked 20 Dec).
// Here, not in the root build file, so a machine without the SDK never resolves it.
buildscript {
    repositories { google() }
    dependencies { classpath("com.android.tools:r8:8.13.25") }
}

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.bharosa"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.bharosa"
        minSdk = 29          // Android 10: thermal status API, Settings panels
        targetSdk = 36
        versionCode = 1
        versionName = "0.1-round2"
        // Phones (arm64) and the x86_64 emulator only, to keep the APK small.
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }

    // sherpa-onnx native libraries come from tools/models/fetch_models.* into a
    // git-ignored folder, so the .so files are never committed by accident.
    sourceSets["main"].jniLibs.srcDir("../../tools/models/out/jniLibs")

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":core"))
    // Gemma 4 E2B on the phone (app/model/GemmaEngine.kt). Apache-2.0, Google's Maven.
    // latest.release as in Google's LiteRT-LM Android guide; newest GitHub tag on 18 Dec 2026 was v0.21.0.
    // Pin the version the laptop build resolves before the Final.
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")
    // JNA (Apache-2.0 / LGPL-2.1, Maven Central) for model/NativeGemmaEngine.kt, the C-API engine of the
    // no-SDK APK (tools/apk-nosdk). Compiled in here too; this build has no liblitert-lm.so, so it runs GemmaEngine.
    implementation("net.java.dev.jna:jna:5.19.1@aar")
    // ONNX Runtime (MIT, Maven Central) for the embedding rung, embed/OnnxEmbedder.kt. compileOnly: not in the
    // APK yet, so EmbedEngine reports "not available". Switch to implementation to ship it (about 36 MB for arm64-v8a).
    compileOnly("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")
    // Robolectric tests in app/src/test, run on a machine with the SDK: ./gradlew :app:testDebugUnitTest
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
}
