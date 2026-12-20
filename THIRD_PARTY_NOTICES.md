# Third-party notices

Bharosa includes the following open-source projects as git submodules under `third_party/`, each pinned to one commit. Each project's full licence text is in its own repository at that commit (the file named below). If code from one of them is copied into the Bharosa app, its licence file and copyright lines go with it, and Apache-2.0 projects' NOTICE files are reproduced in the app's about screen.

| Path | Project | Licence | Licence file | Copyright (as stated upstream) | Commit |
|---|---|---|---|---|---|
| third_party/hear/sherpa-onnx | https://github.com/k2-fsa/sherpa-onnx | Apache-2.0 | LICENSE | k2-fsa sherpa-onnx authors (no holder line in LICENSE) | 543a4ad07775f3bfc20ff17610848a23c19eba9f |
| third_party/understand/llama.cpp | https://github.com/ggml-org/llama.cpp | MIT | LICENSE, licenses/ | Copyright (c) 2023-2026 The ggml authors | 451ada150871b11dc8efd4c0111421797f6323ea |
| third_party/understand/llama-bro | https://github.com/whyisitworking/llama-bro | Apache-2.0 | LICENSE, NOTICE | Copyright the Llama Bro authors; bundles llama.cpp (MIT) and others listed in its NOTICE | 507049678417aad992818dd92072578b56d979d0 |
| third_party/understand/SmolChat-Android | https://github.com/shubham0204/SmolChat-Android | Apache-2.0 | LICENSE | Copyright 2024 Shubham Panchal | 76b947b302a1a6334a69002cc46a5efb6a2949d1 |
| third_party/understand/LiteRT-LM | https://github.com/google-ai-edge/LiteRT-LM | Apache-2.0 | LICENSE | Google LLC (no holder line in LICENSE) | e03e442471f13e8f2ccedd0e170bc7eb92ac5576 |
| third_party/understand/gallery | https://github.com/google-ai-edge/gallery | Apache-2.0 | LICENSE | Google LLC (no holder line in LICENSE) | a6fe7794f57ea673c9a3159e126a086ebfb2d590 |
| third_party/understand/Sentence-Embeddings-Android | https://github.com/shubham0204/Sentence-Embeddings-Android | Apache-2.0 | LICENSE | Copyright 2024 Shubham Panchal | 3945171c033e9369f340bed1b82aa118ac4f0dda |
| third_party/do/Shizuku-API | https://github.com/RikkaApps/Shizuku-API | MIT | LICENSE | Copyright (c) 2021 RikkaW | 5ab1d6f844ca6d24fff691bdaa3bc44c308ce1ca |
| third_party/do/droidpilot | https://github.com/youichi-uda/droidpilot | MIT | LICENSE | Copyright (c) 2026 youichi-uda | 73e5b3f69bd4ed2077b358c5121941430c199925 |

## Source files copied into the app

| App path | Copied from | Licence | Copyright (as stated in the file) | Commit |
|---|---|---|---|---|
| android/app/src/main/java/com/k2fsa/sherpa/onnx/OfflineRecognizer.kt | k2-fsa/sherpa-onnx `sherpa-onnx/kotlin-api/OfflineRecognizer.kt` | Apache-2.0 | no header in the file | 543a4ad07775f3bfc20ff17610848a23c19eba9f |
| android/app/src/main/java/com/k2fsa/sherpa/onnx/OfflineStream.kt | `sherpa-onnx/kotlin-api/OfflineStream.kt` | Apache-2.0 | no header in the file | same |
| android/app/src/main/java/com/k2fsa/sherpa/onnx/Vad.kt | `sherpa-onnx/kotlin-api/Vad.kt` | Apache-2.0 | Copyright (c) 2023 Xiaomi Corporation | same |
| android/app/src/main/java/com/k2fsa/sherpa/onnx/FeatureConfig.kt | `sherpa-onnx/kotlin-api/FeatureConfig.kt` | Apache-2.0 | no header in the file | same |
| android/app/src/main/java/com/k2fsa/sherpa/onnx/HomophoneReplacerConfig.kt | `sherpa-onnx/kotlin-api/HomophoneReplacerConfig.kt` | Apache-2.0 | no header in the file | same |
| android/app/src/main/java/com/k2fsa/sherpa/onnx/QnnConfig.kt | `sherpa-onnx/kotlin-api/QnnConfig.kt` | Apache-2.0 | no header in the file | same |
| android/app/src/main/java/com/k2fsa/sherpa/onnx/KaldiModelConfig.kt | `sherpa-onnx/kotlin-api/KaldiModelConfig.kt` | Apache-2.0 | no header in the file | same |

These seven files are byte-for-byte copies (not modified), the same set that upstream's `android/SherpaOnnxVadAsr` demo links. They are also identical at the v2.0.4 release tag (4d40f91, 9 Dec 2026), and `sherpa-onnx/jni` is unchanged between that tag and the pin, so they match the prebuilt v2.0.4 native libraries. The native code reads these classes' fields by name, so do not edit or rename them, and keep them out of R8 renaming if minify is turned on (`-keep class com.k2fsa.sherpa.onnx.** { *; }`). sherpa-onnx has no NOTICE file at this commit.

## Native libraries and models fetched on the laptop (not in this repository)

`tools/models/fetch_models.sh` / `.ps1` download these; none of them is committed.

| What | From | Licence | Checked where |
|---|---|---|---|
| `libsherpa-onnx-jni.so` and friends (jniLibs, v2.0.4) | sherpa-onnx GitHub release `v2.0.4`, `sherpa-onnx-v2.0.4-android.tar.bz2` | Apache-2.0 (sherpa-onnx) | release name read from upstream's `android.yaml` workflow at the pin |
| `libonnxruntime.so` (inside the same archive) | built by sherpa-onnx from Microsoft's ONNX Runtime | MIT, Copyright (c) Microsoft Corporation | ONNX Runtime's licence, not re-read here; credit it in the about screen if it ships |
| `silero_vad.onnx` | sherpa-onnx GitHub release `asr-models` (a copy of snakers4/silero-vad) | MIT (snakers4/silero-vad) | not re-checked here (GitHub release and repo pages not reachable from the cloud computer) |
| IndicConformer Hindi int8, Telugu 600M int8 | Hugging Face repos named in stack.md section 1 | each card's own licence; base model MIT per stack.md | the fetch script prints each card's licence line; Hugging Face is not reachable from the cloud computer, so not checked here |

## Bundled offline voices (Gradle task `prepareBundledVoices`, 20 Dec 2026)

`android/app/build.gradle.kts` downloads these by pinned URL and SHA-256 into `android/.voice-cache` (git-ignored) and packs them into every APK; nothing here is committed. Licence lines below are read from each archive's `MODEL_CARD` on 20 Dec 2026.

| What | From | Licence | APK path |
|---|---|---|---|
| sherpa-onnx v2.0.4 text-to-speech classes (`OfflineTts*`, `GeneratedAudio`, `GenerationConfig`, `TtsKt`), cut from the AAR | sherpa-onnx GitHub release `v2.0.4`, `sherpa-onnx-2.0.4.aar` (SHA-256 1a0408dd...0905efc) | Apache-2.0 (k2-fsa sherpa-onnx authors) | classes.dex |
| `libsherpa-onnx-jni.so` (arm64-v8a; x86_64 in debug) | same AAR, `jni/` | Apache-2.0; links espeak-ng (GPL-3.0-or-later) through piper-phonemize | lib/ |
| `libonnxruntime.so` (arm64-v8a; x86_64 in debug) | same AAR, `jni/` | MIT, Copyright (c) Microsoft Corporation | lib/ |
| espeak-ng-data (cut to the en, hi and te dictionaries) | inside each voice archive below (identical copies) | GPL-3.0-or-later (espeak-ng) | assets/voices/espeak-ng-data |
| Piper voice en_US amy, medium, int8 | sherpa-onnx release `tts-models`, `vits-piper-en_US-amy-medium-int8.tar.bz2` | model card: dataset from MycroftAI mimic3-voices, "License: See URL"; fine-tuned from the en_US lessac voice | assets/voices/en-f |
| Piper voice en_US ryan, medium, int8 | `vits-piper-en_US-ryan-medium-int8.tar.bz2` | CC BY-NC-SA 4.0 (RyanSpeech dataset, per model card) | assets/voices/en-m |
| Piper voice hi_IN priyamvada, medium, int8 | `vits-piper-hi_IN-priyamvada-medium-int8.tar.bz2` | CC BY-NC-SA 4.0 (per model card) | assets/voices/hi-f |
| Piper voice hi_IN pratham, medium, int8 | `vits-piper-hi_IN-pratham-medium-int8.tar.bz2` | CC BY-NC-SA 4.0 (per model card) | assets/voices/hi-m |

The Telugu voices in the app use the two Hindi models above with Telugu text rewritten into Devanagari letters (`core/voice/TeluguScript.kt`); no Telugu voice model is packed.

## Used by the Gradle build (18 Dec 2026)

| What | From | Licence | Checked |
|---|---|---|---|
| LiteRT-LM Android library, `com.google.ai.edge.litertlm:litertlm-android` 0.21.0 (in the APK: `liblitertlm_jni.so`) | Google's Maven (pinned to 0.21.0 in android/app/build.gradle.kts) | Apache-2.0, Google LLC | LICENSE in google-ai-edge/LiteRT-LM at da131a9, read 18 Dec 2026. Reproduce it in the about screen when the Gradle APK ships |
| Gemma 4 E2B instruction-tuned, `gemma-4-E2B-it.litertlm` (2.58 GB, not in the APK; copied to the phone with adb, or downloaded by the person in their browser and picked in the app's "Gemma model" screen) | Hugging Face litert-community/gemma-4-E2B-it-litert-lm (weights from google/gemma-4-E2B) | Apache-2.0 | model card google/gemma-4-E2B, read 18 Dec 2026. Apache-2.0 asks us to keep the licence text and any NOTICE with the weights and to mark changes; we ship the file unchanged |
| ONNX Runtime for Android, `com.microsoft.onnxruntime:onnxruntime-android:1.32.0` (embedding rung, `embed/OnnxEmbedder.kt`). **compileOnly**: not in any APK yet; shipping it adds `libonnxruntime.so`, about 36 MB for arm64-v8a | Maven Central | MIT, Microsoft Corporation (the AAR carries no licence file; MIT per its POM and microsoft/onnxruntime) | POM read 20 Dec 2026. Reproduce the MIT notice in the about screen if it ships |

## The new Compose UI (Gradle build only, 20 Dec 2026)

`android/app/src/compose` (package `app.bharosa.ui2`) is compiled only by the Gradle build. The no-SDK APK (`tools/apk-nosdk`) does not include any of this.

| What | From | Licence | Copyright | Checked |
|---|---|---|---|---|
| Jetpack Compose UI, Foundation, Animation and Runtime 1.11.4 (`androidx.compose.ui:ui`, `androidx.compose.foundation:foundation`) | Google's Maven | Apache-2.0 | The Android Open Source Project | *(20 Dec, SDK)* Version read from the APK's `META-INF/*.version` files after `:app:assembleDebug`. 1.12+ needs compileSdk 37 (see build.gradle.kts) |
| Material 3 1.4.0 (`androidx.compose.material3:material3`), with material-ripple 1.8.1 | Google's Maven | Apache-2.0 | The Android Open Source Project | Same way (APK `META-INF`) |
| activity-compose 1.10.1, lifecycle-viewmodel-compose 2.10.0, navigation-compose 2.9.8 (and the rest of AndroidX they bring: core 1.16.0, savedstate 1.4.0, window 1.5.0, emoji2 1.4.0 and others, each named with its version in the APK's `META-INF/*.version`) | Google's Maven | Apache-2.0 | The Android Open Source Project | Same way (APK `META-INF`) |
| Compose compiler plugin 2.4.21 (`org.jetbrains.kotlin.plugin.compose`) | Maven Central / Gradle plugin portal | Apache-2.0 | JetBrains s.r.o. | Present on Maven Central (checked) |
| Compose Icons, Lucide for Android 2.2.1 (`com.composables:icons-lucide-android`): Lucide icons as vector drawables | Maven Central | MIT (the POM), Composable Horizons | The licence file itself was not read here | The icons inside are Lucide's (next row) |
| Lucide icons | https://lucide.dev (via the AAR above) | ISC. Icons that came from Feather are MIT | Copyright (c) 2026 Lucide Icons and Contributors. Feather icons: Copyright (c) 2013-present Cole Bemis | LICENSE read from the npm package `lucide-static` 1.94.0. The same text ships in the app as `assets/licences/Lucide-ISC.txt` |
| Inter Tight (Bold, ExtraBold), as `res/font/inter_tight_*.ttf` | Google Fonts repository, `ofl/intertight/InterTight[wght].ttf` (raw.githubusercontent.com/google/fonts, main, 20 Dec 2026; SHA-256 b81b73dcb64df3c230cabade7df6c5773bf863233f24c9ee51087519f1f88b6f) | SIL Open Font License 1.1 | Copyright 2022 The Inter Project Authors (https://github.com/rsms/inter-tight) | Static instances at weight 700 and 800 made from the variable font with fontTools `varLib.instancer` (no other change). The licence declares no Reserved Font Name. The OFL text ships in the app as `assets/licences/InterTight-OFL-1.1.txt`. Not sold on their own |
| Inter (Regular, Medium, SemiBold), as `res/font/inter_*.ttf` | Google Fonts repository, `ofl/inter/Inter[opsz,wght].ttf` (same place and day; SHA-256 29160a80ff49ddcab2c97711247e08b1fab27a484a329ce8b813d820dc559031) | SIL Open Font License 1.1 | Copyright 2020 The Inter Project Authors (https://github.com/rsms/inter) | Static instances at weight 400, 500 and 600, optical size 14, made the same way. No Reserved Font Name. OFL text: `assets/licences/Inter-OFL-1.1.txt` |
| JetBrains Mono (Medium), as `res/font/jetbrains_mono_medium.ttf` | Google Fonts repository, `ofl/jetbrainsmono/JetBrainsMono[wght].ttf` (same place and day; SHA-256 48715a42ec242c21e9f02692891e147d022299a52e48d5e413e1a942193ffeda) | SIL Open Font License 1.1 | Copyright 2020 The JetBrains Mono Project Authors (https://github.com/JetBrains/JetBrainsMono) | Static instance at weight 500, made the same way. No Reserved Font Name. OFL text: `assets/licences/JetBrainsMono-OFL-1.1.txt` |

Checked but not used: Compose Unstyled (`com.composables:composeunstyled` 2.11.0, MIT). It needs Compose 1.12 or newer, and its sources could not be compiled or looked at on a screen here. Material 3 already has the switch, the buttons and the menu the screens need.

Tools only, not in the app: `android/composecheck` compiles the screens against JetBrains Compose for desktop 1.5.12 and Skiko 0.7.85.4 (Apache-2.0, Maven Central) and renders PNG previews.

## Other libraries in the Gradle APK (checked 20 Dec 2026 with the Android SDK)

Pulled in by the libraries above, not chosen one by one. Read from `./gradlew :app:dependencies --configuration debugRuntimeClasspath`, checked against the classes and native libraries in the debug APK (`apkanalyzer dex packages`, `unzip -l`), and the licence read from each artifact's POM (Guava's from its parent POM) and, for LiteRT, the AAR's own `LICENSE`.

| What | Version | Brought in by | Licence | In the APK as |
|---|---|---|---|---|
| LiteRT (`com.google.ai.edge.litert:litert-api`, `litert-gpu`, `litert-ynnpack`) | 2.5.0 | LiteRT-LM | Apache-2.0, Google LLC; the AARs' `LICENSE` also carries Caffe's BSD notice | `liblitert_jni.so` (litert-api), `libLiteRtClGlAccelerator.so` (litert-gpu), `libLiteRt.so` (litert-ynnpack), and `com.google.ai.edge.litert` / `org.tensorflow.lite` classes |
| Guava (`com.google.guava:guava`), with `failureaccess` 1.0.3 and the empty `listenablefuture` | 33.5.0-android | LiteRT | Apache-2.0, The Guava Authors | `com.google.common`, `com.google.thirdparty` classes |
| Gson (`com.google.code.gson:gson`) | 2.14.0 | LiteRT-LM | Apache-2.0, Google Inc. | `com.google.gson` classes |
| Kotlin standard library and kotlin-reflect | 2.4.21 and 2.4.0 | Kotlin; kotlin-reflect by LiteRT-LM | Apache-2.0, JetBrains s.r.o. and Kotlin contributors | `kotlin`, `kotlin.reflect.full`/`.jvm` classes |
| kotlinx-coroutines (`core`, `android`, `guava`) | 1.11.0 | AndroidX and LiteRT | Apache-2.0, JetBrains s.r.o. and contributors | `kotlinx.coroutines` classes |
| kotlinx-serialization-core | 1.7.3 | AndroidX savedstate (navigation) | Apache-2.0, JetBrains s.r.o. and contributors | `kotlinx.serialization` classes |
| Annotations: error_prone_annotations 2.48.0, j2objc-annotations 3.1, JetBrains annotations 23.0.0, JSpecify 1.0.0 | as named | Guava, Gson, Kotlin | Apache-2.0 | annotation classes only |
| JNA (`net.java.dev.jna:jna@aar`) | 5.19.1 | Bharosa (see the no-SDK table below) | Apache-2.0 (chosen of Apache-2.0 / LGPL-2.1) | `libjnidispatch.so`, `com.sun.jna` classes |
| AndroidX graphics-path | 1.0.1 | Compose | Apache-2.0 | `libandroidx.graphics.path.so` |

Not in the APK: ONNX Runtime (compileOnly), sherpa-onnx's native libraries (only when `tools/models/out/jniLibs` was fetched before the build).

Before an APK leaves the team: the Apache-2.0 text and these lists are not yet in the app (`assets/licences` holds Geist OFL and Lucide ISC only). LiteRT and LiteRT-LM each ship a `THIRD_PARTY_NOTICE.txt` (about 2 MB) inside their AARs for the components they bundle; Apache-2.0 asks for NOTICE-type text to go with the binaries, so add those files and an Apache-2.0 licence to `assets/licences` or an about screen. That bundled list (read 20 Dec in litert-api 2.5.0) names, besides permissive licences, Eigen (MPL-2.0), J2ObjC/OpenJDK files (GPL-2.0 with the Classpath exception) and a "Google Runtime Environment" entry printed with the GPL-2.0 text. Which of those are linked into the Android `.so` files was not checked here; the reviewer should settle it against the "nothing GPL" rule.

## Native libraries in the no-SDK APK (tools/apk-nosdk/build.sh, 19 Dec 2026)

`build.sh` downloads these into `tools/apk-nosdk/build/native/` (git-ignored), checks each by SHA-256, and packs the two `.so` files under `lib/arm64-v8a/` of the APK. None of them is committed. `app/model/NativeGemmaEngine.kt` and `LiteRtLm.kt` call them; no source code from either project is copied into the app (the C function names and signatures are taken from LiteRT-LM's published headers).

| What | From | Licence | Copyright | Checked |
|---|---|---|---|---|
| `liblitert-lm.so` (LiteRT-LM C API 1.2.0, android_arm64) | GitHub release `v0.21.0` of google-ai-edge/LiteRT-LM, `litert_lm_c_api-1.2.0.zip` (SHA-256 798d425d…03b7; the `.so` d2b3a551…a11b) | Apache-2.0 | Google LLC (the zip's `LICENSE` has no holder line of its own) | `LICENSE` and `include/*.h` in the zip, read 19 Dec 2026. The library bundles other open-source components; the zip's `licenses/` folder holds their licence files (`licenses/oss_licenses_index.txt`, about 200 entries, among them Abseil, TensorFlow, XNNPACK, BoringSSL, zlib, Zstandard and Rust crates). `build.sh` keeps that folder in `build/native/licenses/`. Reproduce LiteRT-LM's `LICENSE` and those files in the about screen before this APK ships beyond testing |
| `libjnidispatch.so` (arm64-v8a) and the Java classes (`classes.jar`) of JNA 5.19.1 | Maven Central `net.java.dev.jna:jna:5.19.1@aar` (SHA-256 b57125cb…24ed; SHA-1 matches Maven Central's `.sha1`) | Apache-2.0 OR LGPL-2.1-or-later; Bharosa uses it under **Apache-2.0** | JNA authors, Timothy Wall et al. (no holder line in the AAR's `META-INF/LICENSE`) | `META-INF/LICENSE`, `META-INF/AL2.0` in the AAR, read 19 Dec 2026. Licence text: https://www.apache.org/licenses/LICENSE-2.0; project: https://github.com/java-native-access/jna |

The Gradle build also takes JNA (`net.java.dev.jna:jna:5.19.1@aar`, same licence) so `NativeGemmaEngine.kt` compiles there; that build has no `liblitert-lm.so` and runs `GemmaEngine` instead.

Model weights have their own licences and are not in this repository; see docs/OSS_PICKS.md. FunctionGemma is under the Gemma Terms of Use, not an open-source licence. If its weights ship in the app, the app's notices must include: "Gemma is provided under and subject to the Gemma Terms of Use found at ai.google.dev/gemma/terms", users must get a copy of those terms, and our terms must pass on Google's Prohibited Use Policy.

If llama-bro's `llamabro-hexagon` module ships, its NPU libraries (libggml-htp-v*.so) contain code from Qualcomm's Hexagon SDK, Copyright Qualcomm Technologies, Inc.; reproduce llama-bro's NOTICE in the about screen.

Dropped in review (16 Dec 2026, see docs/OSS_REVIEW.md) and no longer in this repository: gkonovalov/android-vad, RikkaApps/Shizuku (the app), wangzan101/Mika, jaredpalmer/kev.

## Code adapted into the app (MIT)

These Bharosa files contain code adapted (translated to Kotlin where needed, renamed and changed) from the projects below. The MIT licence asks that the copyright notice and the permission notice stay with the code, so both are reproduced here.

| App path | Adapted from | Licence | Copyright | Commit |
|---|---|---|---|---|
| android/app/src/main/java/app/bharosa/access/TouchPath.kt | https://github.com/fundotinc/joyride `kernel/service/src/inc/fun/joyride/skydive/SkydiveGesture.kt` | MIT | Copyright (c) 2026 Thomas Dimson and contributors | 27703b048144f9b1b42c33e188bd7b03239a4fcb |
| android/app/src/main/java/app/bharosa/access/FieldWriter.kt | same repo, `SkydiveEditor.kt` | MIT | same | same |
| android/app/src/main/java/app/bharosa/access/WindowRules.kt | same repo, `SkydiveWindows.kt` (`target()`, `navigationAllowed`, the system panel check) | MIT | same | same |
| android/core/src/main/kotlin/app/bharosa/core/access/CursorIdle.kt | same repo, `CursorIdle.kt` (the idle rocking; reduced-motion switch added) | MIT | same | same |
| android/core/src/main/kotlin/app/bharosa/core/access/InkMarks.kt | same repo, `InkMarks.kt` (caption expiry and overlap rules) | MIT | same | same |
| android/app/src/main/java/app/bharosa/access/Overlay.kt | same repo, `SkydiveBubble.kt`, `SkydiveAnnouncement.kt`, `SkydiveOverlays.kt` (the caption bubble's fill, hairline, shadow and corner rule; marks layered under the pointer in one untouchable window) | MIT | same | same |
| android/core/src/main/kotlin/app/bharosa/core/drive/StepPage.kt | https://github.com/StarLight1212/open-skydive-mobile `android/src/org/opensky/Pilot.java` (`Frame`, `sameDecisionPage`) | MIT | Copyright (c) 2026 StarLight1212 | 1dabf65dc62a9d686dec75c1aa9be7a801e71554 |
| android/core/src/main/kotlin/app/bharosa/core/drive/StepPlanner.kt | same file (`decide`, the local route in `fast`, the step and no-progress limits) | MIT | same | same |
| android/app/src/main/java/app/bharosa/access/StepRunner.kt | same file (the confirm bar, `plan`, `later`, `listen`, `result`) | MIT | same | same |
| android/core/src/main/kotlin/app/bharosa/core/read/Reader.kt | https://github.com/StarLight1212/open-skydive-mobile `android/src/org/opensky/TextReader.java` (the part list with back and next, the speed steps, the ticket that ignores a cut-off part's "done", going back to the start when finished) | MIT | Copyright (c) 2026 StarLight1212 | 1dabf65dc62a9d686dec75c1aa9be7a801e71554 |
| android/app/src/main/java/app/bharosa/read/TextReader.kt | same file (`speak`, `complete`, `stop` on TextToSpeech) | MIT | same | same |
| android/app/src/main/java/app/bharosa/notify/MessageReader.kt | https://github.com/colonelpanic8/freefall `android/app/src/main/java/io/github/colonelpanic8/freefall/notifications/FreefallNotificationListener.kt` (`extractTitleAndText`, `extractMessagingLines`: the conversation title, the newest message and its sender; skipping group summaries and Bharosa's own notifications) | MIT | Copyright (c) 2026 Ivan Malison | 307976d87f968b4bf3e6aa1940c431041d6465f7 |
| android/core/src/main/kotlin/app/bharosa/core/entry/VoiceBars.kt | https://github.com/fundotinc/joyride `kernel/service/src/inc/fun/joyride/skydive/VoiceBars.kt` (the critically damped bar springs) | MIT | Copyright (c) 2026 Thomas Dimson and contributors | 27703b048144f9b1b42c33e188bd7b03239a4fcb |
| android/app/src/main/java/app/bharosa/entry/BharosaWidget.kt | same repo, `app/src/main/java/inc/fun/joyride/StartWidget.kt` (`views`, `refresh`, `requestPin`) | MIT | same | same |
| android/core/src/main/kotlin/app/bharosa/core/entry/Headset.kt | https://github.com/colonelpanic8/freefall `android/app/src/main/java/io/github/colonelpanic8/freefall/assistant/HeadsetRequest.kt` (`choose`, the masked address match) | MIT | Copyright (c) 2026 Ivan Malison | 307976d87f968b4bf3e6aa1940c431041d6465f7 |
| android/app/src/main/java/app/bharosa/assist/BharosaAssist.kt | same repo, `assistant/FreefallVoiceInteractionService.kt` and `assistant/FreefallVoiceInteractionSessionService.kt` | MIT | same | same |
| android/app/src/main/java/app/bharosa/assist/BharosaRecognition.kt | same repo, `assistant/FreefallRecognitionService.kt` (the recognition service the assistant role requires) | MIT | same | same |
| android/app/src/main/java/app/bharosa/assist/BharosaSession.kt | same repo, `assistant/FreefallVoiceInteractionSession.kt` (the session's show and hide) | MIT | same | same |
| android/app/src/main/java/app/bharosa/assist/Sheet.kt | same file (`AssistantCard`: the dimmed backdrop that closes the sheet, the card at the bottom, the system bar insets) | MIT | same | same |
| android/app/src/main/res/xml/voice_interaction_service.xml | same repo, `android/app/src/main/res/xml/voice_interaction_service.xml` | MIT | same | same |
| android/app/src/main/java/app/bharosa/entry/HeadsetButton.kt | same repo, `assistant/HeadsetRequest.kt` (`select`: setting and clearing the communication device) | MIT | same | same |

These projects use the same MIT licence text:

```
MIT License

Copyright (c) 2026 Thomas Dimson and contributors
Copyright (c) 2026 StarLight1212
Copyright (c) 2026 Ivan Malison

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

Not adapted: their network code (they send the screen or the request online), their model calls, their app lists and their user interface text. Bharosa's own checks (core/access/Guard.kt), app list (core/drive/AppBook.kt), prompt (core/drive/StepPrompt.kt) and all spoken lines are Bharosa's.

## README diagrams (docs/img/diagrams, 20 Dec 2026)

Drawn with the diagram-design skill. Its scripts (self_check.py, verify_geometry.py, export_svg.py) were run from a local clone and are not in this repository.

| Repo path | Adapted from | Licence | Copyright | Commit |
|---|---|---|---|---|
| docs/img/diagrams/build_diagrams.py and the HTML/SVG it writes (page template, arrow markers, node box with type tag, masked arrow labels, legend strip) | https://github.com/cathrynlavery/diagram-design `skills/diagram-design/assets/template-dark.html`, `example-architecture-dark.html`, `references/primitives-core.md` | MIT | Copyright (c) 2025 Cathryn Lavery | 95425ddeaa260935288e498ac36f1a8a7cbd90e6 |

The PNGs were drawn from the SVGs with resvg and the Geist and Geist Mono fonts (SIL Open Font License 1.1, Vercel); neither the renderer nor the fonts are in this repository. The HTML and SVG ask Google Fonts for the same families.

```
MIT License

Copyright (c) 2025 Cathryn Lavery

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```
