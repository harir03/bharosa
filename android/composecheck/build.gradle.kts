// Compile check (and desktop previews) for the Compose UI in ../app/src/compose/java, on a
// machine with no Android SDK and no Google Maven (dl.google.com is blocked here).
//
// It compiles the new UI against JetBrains Compose for desktop 1.5.12 (composeDesktop below), a release
// whose whole dependency tree is on Maven Central. The phone build (android/app, Gradle +
// AGP) uses AndroidX Compose 1.11.4 / Material 3 1.4.0; the common Compose and Material 3 API
// used in ui2 is the same in both, so type errors show up here. The few Android-only calls
// (activity-compose, navigation-compose, ViewModel, painterResource(id), Font(resId), R)
// are compiled against small stubs in src/stubs with the same signatures. NOT an APK.
//
//   gradle :composecheck:compileKotlin      type-check app + ui2
//   gradle :composecheck:previews           render every ui2 screen to build/previews/*.png (and 00-all-screens.png)
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
}

java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

val composeDesktop = "1.5.12"

val onnxAar: Configuration by configurations.creating { isTransitive = false }
val onnxClasses by tasks.registering(Copy::class) {
    from({ zipTree(onnxAar.singleFile) }) { include("classes.jar") }
    into(layout.buildDirectory.dir("onnx"))
}

sourceSets {
    main {
        kotlin.srcDir("../app/src/main/java")
        kotlin.srcDir("../app/src/compose/java")
        kotlin.srcDir("../appcheck/src/stubs/kotlin")
        kotlin.srcDir("src/stubs/kotlin")
    }
    create("preview") {
        kotlin.srcDir("src/preview/kotlin")
        compileClasspath += sourceSets["main"].output + sourceSets["main"].compileClasspath
        runtimeClasspath += sourceSets["main"].output + sourceSets["main"].runtimeClasspath + sourceSets["main"].compileClasspath
    }
}

dependencies {
    implementation(project(":core"))
    compileOnly("org.robolectric:android-all:16-robolectric-13921718-2")
    compileOnly("net.java.dev.jna:jna:5.19.1")
    onnxAar("com.microsoft.onnxruntime:onnxruntime-android:1.32.0@aar")
    compileOnly(files(layout.buildDirectory.file("onnx/classes.jar")).builtBy(onnxClasses))
    implementation("org.jetbrains.compose.runtime:runtime-desktop:$composeDesktop")
    implementation("org.jetbrains.compose.foundation:foundation-desktop:$composeDesktop")
    implementation("org.jetbrains.compose.material3:material3-desktop:$composeDesktop")
    implementation("org.jetbrains.compose.ui:ui-desktop:$composeDesktop")
    "previewImplementation"("org.jetbrains.skiko:skiko-awt-runtime-linux-x64:0.7.85.4")
}

// The Lucide drawables the app uses (vector XML inside the AAR), read by the preview renderer.
val lucide by configurations.creating { isTransitive = false }
dependencies { lucide("com.composables:icons-lucide-android:2.2.1@aar") }

tasks.register<JavaExec>("previews") {
    description = "Renders the ui2 screens to build/previews/*.png with desktop Compose (Skia)."
    classpath = sourceSets["preview"].runtimeClasspath
    mainClass.set("RenderKt")
    workingDir = layout.projectDirectory.asFile
    jvmArgs("-Djava.awt.headless=true")
    doFirst { systemProperty("lucide.aar", lucide.singleFile.absolutePath) }
    (project.findProperty("only") as String?)?.let { args(it.split(",")) }
}
