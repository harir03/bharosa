pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
    // Versions live here, not in the root build file, so a machine without the
    // Android SDK (and without Google's Maven) only resolves the Kotlin plugin.
    plugins {
        id("com.android.application") version "8.10.1"
        id("org.jetbrains.kotlin.android") version "2.4.21"
        id("org.jetbrains.kotlin.jvm") version "2.4.21"
        // Compose compiler for the new UI (app/src/compose); always the same version as Kotlin.
        id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}
rootProject.name = "bharosa"
include(":core")

// The Android app needs the Android SDK. On a machine without it (a plain JVM box
// or a cloud runner) only :core is built and tested, so the matcher and recipe
// logic can still be checked in seconds.
// local.properties is a Java properties file: Android Studio on Windows writes
// sdk.dir=C\:\\Users\\..., so it must be read with Properties, not as raw text.
val sdkFromProps = file("local.properties").takeIf { it.exists() }?.let { f ->
    java.util.Properties().apply { f.inputStream().use { load(it) } }.getProperty("sdk.dir")
}
val sdkDir = listOfNotNull(sdkFromProps, System.getenv("ANDROID_HOME"), System.getenv("ANDROID_SDK_ROOT"))
    .firstOrNull { file(it).isDirectory }
if (sdkDir != null) {
    include(":app")
} else {
    // No SDK: check the app's Kotlin against android-all instead (see appcheck/build.gradle.kts).
    println("No Android SDK found: building :core and :appcheck (compile check, not an APK)")
    include(":appcheck")
    // The Compose UI (app/src/compose) against desktop Compose from Maven Central (see composecheck/build.gradle.kts).
    include(":composecheck")
}
