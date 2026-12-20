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
    // Compose compiler for the new UI in src/compose (same version as Kotlin, settings.gradle.kts).
    id("org.jetbrains.kotlin.plugin.compose")
}

val robolectricDir = providers.gradleProperty("robolectricDir").orNull

android {
    namespace = "app.bharosa"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.bharosa"
        minSdk = 29          // Android 10: thermal status API, Settings panels
        targetSdk = 36
        versionCode = 1
        versionName = "0.1-round2"
        // ABIs are set per build type below (debug: phones and the x86_64 emulator; release: phones only).
    }

    // sherpa-onnx native libraries come from tools/models/fetch_models.* into a
    // git-ignored folder, so the .so files are never committed by accident.
    sourceSets["main"].jniLibs.srcDir("../../tools/models/out/jniLibs")

    // The new Compose UI (package app.bharosa.ui2) lives in its own folder so the no-SDK APK
    // script (tools/apk-nosdk), which compiles src/main only and has no Compose, is unaffected.
    sourceSets["main"].java.srcDir("src/compose/java")
    sourceSets["main"].res.srcDir("src/compose/res")          // Inter Tight, Inter, JetBrains Mono (OFL-1.1); light theme
    sourceSets["main"].assets.srcDir("src/compose/assets")    // the fonts' licence text
    // src/main has one manifest per source set, so the overlay that makes the Compose screen the
    // launcher sits in the build types' source sets (both point at the same file); the merger
    // lays it over src/main/AndroidManifest.xml.
    sourceSets["debug"].manifest.srcFile("src/compose/AndroidManifest.xml")
    sourceSets["release"].manifest.srcFile("src/compose/AndroidManifest.xml")

    buildFeatures { compose = true }

    buildTypes {
        debug {
            // Phones (arm64) and the x86_64 emulator.
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
        }
        release {
            // Phones only: x86_64 (about 30 MB of LiteRT libraries) serves only the emulator (review N5, 20 Dec).
            ndk { abiFilters += listOf("arm64-v8a") }
            // R8 (minify) and resource shrinking stay off on purpose. JNA, LiteRT-LM's JNI classes,
            // app.bharosa.model.LiteRtLm and sherpa-onnx's com.k2fsa.sherpa.onnx.** are reached from
            // native code by name and need keep rules, and whether a shrunk build still loads them
            // can only be checked on a phone. Turn on with those rules, then test on a phone (N5, open).
            isMinifyEnabled = false
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        // Offline Robolectric for a machine that cannot download the instrumented android-all jar or the
        // native runtime (both large files on Maven Central): pass -ProbolectricDir=<folder holding
        // android-all-16-robolectric-13921718-2.jar>. Robolectric then instruments that jar itself and
        // uses its legacy SQLite. Without the property the tests download what they need as usual.
        robolectricDir?.let { dir ->
            unitTests.all {
                it.systemProperty("robolectric.offline", "true")
                it.systemProperty("robolectric.dependency.dir", dir)
                it.systemProperty("robolectric.usePreinstrumentedJars", "false")
                it.systemProperty("robolectric.sqliteMode", "LEGACY")
            }
        }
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

    // The new UI (src/compose). All Apache-2.0, Google's Maven. Newest stable lines whose AAR metadata
    // allows compileSdk 36 and AGP 8.10 (checked 20 Dec 2026 with the SDK installed): Compose UI 1.12+,
    // material3 1.5, lifecycle 2.11, navigation 2.10 and core 1.19 all need compileSdk 37 and AGP 9.1,
    // and :app:checkDebugAarMetadata fails on them. Move up together with AGP 9.1 and compileSdk 37.
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui:1.11.4")
    implementation("androidx.compose.foundation:foundation:1.11.4")
    implementation("androidx.compose.material3:material3:1.4.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.navigation:navigation-compose:2.9.8")
    // Lucide icons as Android vector drawables (Maven Central). Wrapper MIT, icons ISC.
    implementation("com.composables:icons-lucide-android:2.2.1")
    // Robolectric tests in app/src/test, run on a machine with the SDK: ./gradlew :app:testDebugUnitTest
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
}

// See testOptions: offline runs skip the native runtime jar, which only native SQLite and graphics need.
if (robolectricDir != null) {
    configurations.matching { it.name.endsWith("UnitTestRuntimeClasspath") }.configureEach {
        exclude(group = "org.robolectric", module = "nativeruntime-dist-compat")
    }
}
