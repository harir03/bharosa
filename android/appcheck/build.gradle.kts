// Compile check and Robolectric tests for the Android app, on a machine with no
// Android SDK. It compiles ../app/src/main/java against Robolectric's android-all
// jar (AOSP framework classes, Apache-2.0, from Maven Central), so type errors in
// the app code show up here. It is NOT an APK build: resources, the manifest
// merger, dexing and signing still need the real SDK (Android Studio or CI).
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
}

val androidAll = "org.robolectric:android-all:15-robolectric-14663667-2" // API 35, matches compileSdk

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

sourceSets {
    main { kotlin.srcDir("../app/src/main/java") }
    test { kotlin.srcDir("../app/src/test/java") }
}

dependencies {
    implementation(project(":core"))
    compileOnly(androidAll)
    testImplementation(androidAll)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation(kotlin("test-junit"))
}

tasks.test {
    useJUnit()
    // Robolectric fetches its instrumented android-all jar from Maven Central on first run.
    systemProperty("robolectric.enabledSdks", "35")
    maxHeapSize = "2g"
}
