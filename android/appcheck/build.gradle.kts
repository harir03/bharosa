// Compile check for the Android app, on a machine with no Android SDK.
// It compiles ../app/src/main/java against Robolectric's android-all jar (AOSP
// framework classes, Apache-2.0, from Maven Central), so type errors in the app
// code show up here. It is NOT an APK build: resources, the manifest merger,
// dexing and signing still need the real SDK (Android Studio on Hari's laptop).
//
// Robolectric tests (app/src/test) do not run here: Robolectric needs
// androidx.test:monitor, which is only on Google's Maven (dl.google.com),
// blocked from this machine. They run on the laptop through :app:testDebugUnitTest.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

sourceSets {
    // src/stubs: compile-only LiteRT-LM shapes for model/GemmaEngine.kt (Google's Maven is blocked here).
    main { kotlin.srcDir("../app/src/main/java"); kotlin.srcDir("src/stubs/kotlin") }
}

val onnxAar: Configuration by configurations.creating { isTransitive = false }
val onnxClasses by tasks.registering(Copy::class) {
    from({ zipTree(onnxAar.singleFile) }) { include("classes.jar") }
    into(layout.buildDirectory.dir("onnx"))
}

dependencies {
    onnxAar("com.microsoft.onnxruntime:onnxruntime-android:1.32.0@aar")
    implementation(project(":core"))
    compileOnly("org.robolectric:android-all:16-robolectric-13921718-2") // API 36 (Android 16), matches compileSdk
    // JNA for model/NativeGemmaEngine.kt (LiteRT-LM's C API). Maven Central; the same classes as the Android AAR.
    compileOnly("net.java.dev.jna:jna:5.19.1")
    // ONNX Runtime for embed/OnnxEmbedder.kt (the embedding rung), compile-only as in the app build.
    // Maven Central ships it as an AAR, which a JVM compile can't read, so its classes.jar is unpacked first.
    compileOnly(files(layout.buildDirectory.file("onnx/classes.jar")).builtBy(onnxClasses))
}
