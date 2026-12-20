// Compiles :core and :app Kotlin for build.sh (an APK without Android Studio
// or Google's Maven). Java 8 bytecode with lambdas as classes, because the dx
// dexer from Ubuntu's archive cannot desugar invokedynamic the way d8 does.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
plugins { id("org.jetbrains.kotlin.jvm") }
java { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_1_8)
        freeCompilerArgs.addAll("-Xlambdas=class", "-Xsam-conversions=class", "-Xstring-concat=inline")
    }
}
// GemmaEngine needs LiteRT-LM's Kotlin AAR from Google's Maven, which this machine can't reach. This APK runs
// NativeGemmaEngine instead: LiteRT-LM's C library from its GitHub release, called through JNA (build.sh adds both).
// OnnxEmbedder (the embedding rung) needs ONNX Runtime, which this APK does not carry: EmbedEngine reports "not available".
sourceSets { main { kotlin.srcDirs("../../android/core/src/main/kotlin", "../../android/app/src/main/java"); kotlin.exclude("**/model/GemmaEngine.kt", "**/embed/OnnxEmbedder.kt") } }
dependencies {
    compileOnly("org.robolectric:android-all:16-robolectric-13921718-2") // API 36 classes, Maven Central
    compileOnly("net.java.dev.jna:jna:5.19.1") // to compile against; build.sh dexes the Android AAR's classes.jar of the same version
}
val runtimeJars by tasks.registering(Copy::class) { from(configurations.runtimeClasspath); into(layout.buildDirectory.dir("rt")) }
