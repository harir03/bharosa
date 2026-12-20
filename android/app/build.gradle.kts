import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject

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
val bundledVoicesOut = layout.buildDirectory.dir("generated/bundledVoices")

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

    // sherpa-onnx native libraries (speech in and the bundled voices) and the voice files come from
    // the task prepareBundledVoices at the end of this file: pinned downloads, checked by SHA-256,
    // cached in android/.voice-cache (git-ignored). Nothing large is committed.
    sourceSets["main"].jniLibs.srcDir(bundledVoicesOut.map { it.dir("jniLibs") })
    sourceSets["main"].assets.srcDir(bundledVoicesOut.map { it.dir("assets") })
    // Voice models load faster when they stay uncompressed in the APK (they barely compress anyway).
    androidResources { noCompress += "onnx" }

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
    // sherpa-onnx's text-to-speech classes (com.k2fsa.sherpa.onnx.OfflineTts and its configs), cut from
    // the pinned v2.0.4 AAR by prepareBundledVoices. Speech-in classes stay as copied sources in src/main.
    implementation(files(bundledVoicesOut.map { it.file("libs/sherpa-onnx-tts.jar") }).builtBy("prepareBundledVoices"))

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

// ---- Bundled offline voices (voice/BundledVoices.kt, voice/BundledTts.kt) ----
// Everything is pinned by URL and SHA-256 and downloaded once into android/.voice-cache (git-ignored),
// so git stays small and every build carries the voices. Licences: THIRD_PARTY_NOTICES.md.
abstract class PrepareBundledVoices @Inject constructor(
    private val archives: ArchiveOperations,
    private val fs: FileSystemOperations,
) : DefaultTask() {
    /** "file name|url|sha256" */
    @get:Input abstract val pins: ListProperty<String>
    /** asset folder under assets/voices -> archive file name */
    @get:Input abstract val voices: MapProperty<String, String>
    @get:Input abstract val aarName: Property<String>
    @get:Input abstract val abis: ListProperty<String>
    @get:Input abstract val espeakDicts: ListProperty<String>
    @get:Internal abstract val cacheDir: DirectoryProperty
    @get:OutputDirectory abstract val outDir: DirectoryProperty

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(1 shl 16)
            while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun fetch(name: String, url: String, sha: String): File {
        val dest = cacheDir.get().asFile.resolve(name)
        if (dest.isFile && sha256(dest) == sha) return dest
        dest.parentFile.mkdirs()
        val tmp = File(dest.path + ".part")
        logger.lifecycle("Downloading $url")
        val conn = URI(url).toURL().openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 30_000; conn.readTimeout = 120_000
        conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it, 1 shl 16) } }
        val got = sha256(tmp)
        if (got != sha) { tmp.delete(); throw GradleException("SHA-256 mismatch for $name: got $got, expected $sha") }
        dest.delete(); tmp.renameTo(dest)
        return dest
    }

    @TaskAction fun run() {
        val files = pins.get().associate { line ->
            val (name, url, sha) = line.split("|")
            name to fetch(name, url, sha)
        }
        val out = outDir.get().asFile
        fs.delete { delete(out) }
        val assets = out.resolve("assets/voices")
        // Voice models: model.onnx + tokens.txt per folder.
        for ((dir, archive) in voices.get()) {
            val tree = archives.tarTree(archives.bzip2(files.getValue(archive)))
            fs.copy {
                from(tree) { include("*/*.onnx", "*/tokens.txt") }
                eachFile { path = if (name.endsWith(".onnx")) "model.onnx" else "tokens.txt" }
                includeEmptyDirs = false
                into(assets.resolve(dir))
            }
        }
        // One shared espeak-ng-data (identical in every voice archive), dictionaries cut to the ones used.
        val keep = espeakDicts.get().map { it + "_dict" }.toSet()
        val first = files.getValue(voices.get().values.first())
        fs.copy {
            from(archives.tarTree(archives.bzip2(first))) {
                include("*/espeak-ng-data/**")
                exclude { !it.isDirectory && it.name.endsWith("_dict") && it.name !in keep }
            }
            eachFile { relativePath = RelativePath(true, *relativePath.segments.drop(1).toTypedArray()) }
            includeEmptyDirs = false
            into(assets)
        }
        // Native libraries from the AAR: the JNI bridge and the ONNX Runtime it links against.
        val aar = files.getValue(aarName.get())
        fs.copy {
            from(archives.zipTree(aar)) {
                abis.get().forEach { abi -> include("jni/$abi/libsherpa-onnx-jni.so", "jni/$abi/libonnxruntime.so") }
            }
            eachFile { relativePath = RelativePath(true, *relativePath.segments.drop(1).toTypedArray()) }
            includeEmptyDirs = false
            into(out.resolve("jniLibs"))
        }
        // The text-to-speech classes only (the speech-in classes are copied sources in src/main).
        val jarOut = out.resolve("libs/sherpa-onnx-tts.jar")
        jarOut.parentFile.mkdirs()
        ZipFile(aar).use { z ->
            val classes = z.getEntry("classes.jar") ?: throw GradleException("classes.jar missing in ${aar.name}")
            ZipInputStream(z.getInputStream(classes)).use { zin ->
                ZipOutputStream(jarOut.outputStream()).use { zout ->
                    val want = Regex("^com/k2fsa/sherpa/onnx/(OfflineTts|GeneratedAudio|GenerationConfig|TtsKt)[^/]*\\.class$")
                    var e = zin.nextEntry
                    var n = 0
                    while (e != null) {
                        if (want.matches(e.name)) {
                            zout.putNextEntry(ZipEntry(e.name)); zin.copyTo(zout); zout.closeEntry(); n++
                        }
                        e = zin.nextEntry
                    }
                    if (n == 0) throw GradleException("no text-to-speech classes found in ${aar.name}")
                }
            }
        }
    }
}

val prepareBundledVoices = tasks.register<PrepareBundledVoices>("prepareBundledVoices") {
    val gh = "https://github.com/k2-fsa/sherpa-onnx/releases/download"
    aarName.set("sherpa-onnx-2.0.4.aar")
    pins.set(listOf(
        // sherpa-onnx v2.0.4 (Apache-2.0): same release as the speech-in sources in src/main.
        "sherpa-onnx-2.0.4.aar|$gh/v2.0.4/sherpa-onnx-2.0.4.aar|1a0408dd0b315e20c2f7a340476c56e5581e923f44e0dc38e9f7750640905efc",
        // Piper voices exported for sherpa-onnx (int8). Each voice has its own licence: see THIRD_PARTY_NOTICES.md.
        "vits-piper-en_US-amy-medium-int8.tar.bz2|$gh/tts-models/vits-piper-en_US-amy-medium-int8.tar.bz2|bd23c0aa629eb3719448582f45ede49e8fa6a679061fed5eab16a6a6fd8e7e82",
        "vits-piper-en_US-ryan-medium-int8.tar.bz2|$gh/tts-models/vits-piper-en_US-ryan-medium-int8.tar.bz2|376eb489d42e98cb49f0e13a633e8d88580bd247ed8aacc298a733210404f771",
        "vits-piper-hi_IN-priyamvada-medium-int8.tar.bz2|$gh/tts-models/vits-piper-hi_IN-priyamvada-medium-int8.tar.bz2|2997c7bbc211e524af83dfdffe7712942f10bd76c079a526af2e09d1f36a92f2",
        "vits-piper-hi_IN-pratham-medium-int8.tar.bz2|$gh/tts-models/vits-piper-hi_IN-pratham-medium-int8.tar.bz2|20f568c56207c13b9a0d9478aec8b7d1449122e618aeebc7211f6abc942b58b7",
    ))
    // Folder names match voice/BundledVoices.kt. Telugu voices reuse the Hindi models.
    voices.set(linkedMapOf(
        "en-f" to "vits-piper-en_US-amy-medium-int8.tar.bz2",
        "en-m" to "vits-piper-en_US-ryan-medium-int8.tar.bz2",
        "hi-f" to "vits-piper-hi_IN-priyamvada-medium-int8.tar.bz2",
        "hi-m" to "vits-piper-hi_IN-pratham-medium-int8.tar.bz2",
    ))
    abis.set(listOf("arm64-v8a", "x86_64"))   // release keeps arm64-v8a only (abiFilters above)
    espeakDicts.set(listOf("en", "hi", "te"))
    cacheDir.set(rootProject.layout.projectDirectory.dir(".voice-cache"))
    outDir.set(bundledVoicesOut)
}
// Every task that reads assets or native libraries from the source sets needs the generated folder first.
tasks.configureEach {
    if (name != "prepareBundledVoices" &&
        (name.contains("Assets") || name.contains("JniLib") || name.startsWith("lint") || name.contains("Lint"))
    ) dependsOn(prepareBundledVoices)
}
