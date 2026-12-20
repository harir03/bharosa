# Bharosa Android prototype (Round 2)

**Built, not yet run on a phone.** A small Kotlin app, Fix first. Since 20 Dec it has **INTERNET for the labelled cloud AI only** (Hari's call, "Add cloud, labelled"; see the comment at the top of `app/src/main/AndroidManifest.xml`): when no model file is on the phone and the Cloud AI switch is on (the default), model requests go to Bharosa's endpoint, which asks Google Gemini. It is named as cloud AI on the status line and the readout, can be turned off in Settings ("Cloud AI (uses internet)") or on the old screen's model page, and the scam check never uses it. With it off, Bharosa makes no network calls. The app uses the no-model rung of the fallback ladder in `../stack.md` (keyword matcher), so every demo path can work before any model is added. Speech in is sherpa-onnx on the phone when its model is pushed, otherwise the phone's own speech service, which may use the internet unless airplane mode is on; the screen says which, per request.

## What 0.1 is built to do (every row phone-only, untested)

| Recipe | Kind | Detect (public API) | Fix |
|---|---|---|---|
| Calls not ringing | Fix | `NotificationManager.getCurrentInterruptionFilter`, `AudioManager.getRingerMode`, ring volume | `setInterruptionFilter(ALL)`, `setRingerMode(NORMAL)`, ring volume to 70% (needs Do Not Disturb access once) |
| WhatsApp messages not coming | Fix | App installed, Do Not Disturb, battery optimisation for that app | Turns off DND, or opens that app's notification page; with Bharosa's accessibility service on it presses the switch itself and reads it back, otherwise it says which switch to press |
| Internet not working | Fix | Airplane mode, Data Saver, active network | Opens Data Saver or the Internet panel (Android has no public setter) |
| Text too small | Fix | `Settings.System.FONT_SCALE` | Writes 1.3 with "Modify system settings"; falls back to Display settings if the phone refuses |
| Screen too dark | Fix | Brightness, auto mode, screen timeout | Writes brightness 200 and timeout 60 s |
| Torch | Do | | `CameraManager.setTorchMode` |
| Alarm at a time | Do | Time read from the words ("ఉదయం 6", "शाम 7 बजे", "7:30 pm") | `AlarmClock.ACTION_SET_ALARM` |
| Louder | Do | | Ring, media and call volume to 85% |
| Calendar entry | Do | Day and title read from the words | `ACTION_INSERT` opens the calendar filled in; the person taps Save |
| Route to a place | Do | Place read from the words | Hands off to the maps app (`geo:`, then `google.navigation:`); that app needs its own offline maps in airplane mode |

Every Fix reads the fault first, says why in Telugu, Hindi or English, and waits for a spoken yes (avunu, sare, haan, yes) or a tap on Yes. "No" always wins over "yes". After a fix it checks again and reports whether the check passed. A spoken "undo" also asks a yes first; the Undo button is one tap.

The step readout on screen (and `files/steps.jsonl`) shows what was heard, which recipe was picked and by which ladder step, each check, each fix, and the time each stage took. Mirror it to a laptop with `scrcpy` for the big screen.

## Two screens: which build launches which (20 Dec remake)

- **Gradle build** (`:app:assembleDebug`, laptop): launches the new Compose UI, `app/src/compose` (`ui2/app/ComposeMainActivity`). The manifest overlay `app/src/compose/AndroidManifest.xml` (used by the debug and release build types) makes it the launcher, the side-key target and the Share target, and points Share > Read aloud at it. The old `MainActivity` stays declared, with no filters. Compose comes from Google's Maven, so this build needs the laptop.
- **No-SDK APK** (`tools/apk-nosdk/build.sh`): compiles `src/main` only, so it still launches the old `MainActivity`.
- Every way in (tile, floating mic, widget, assistant sheet, the accessibility service's way back) opens `Entry.home()`: the Compose screen when its class is in the APK, else `MainActivity`. `EntryRoutingTest` checks that each build has one launcher and one of each share target.
- Checks here, with no SDK: `gradle :core:test :appcheck:compileKotlin :composecheck:compileKotlin`. `:composecheck` type-checks the Compose UI against desktop Compose with small Android stubs (not an APK); `gradle :composecheck:previews` renders each screen to `composecheck/build/previews/*.png`.

## Build and install

The CI workflow is written to build a debug APK, run the core tests and fail if the APK asks for INTERNET, but GitHub's build is blocked by a billing lock (see the Windows section), so no CI APK exists yet.

A fallback APK is built on the cloud computer with `tools/apk-nosdk/build.sh` (Ubuntu's aapt2, dx, zipalign and apksigner, and android-all jars from Maven Central; no Android Studio, no Google download). It is the same Kotlin, but dexed with dx instead of d8, with resources linked against API 31, and with no sherpa `.so` files, so the phone's own speech recognizer listens. Since 19 Dec it also packs LiteRT-LM's C library (`liblitert-lm.so`, GitHub release v0.21.0) and JNA (`libjnidispatch.so`, Maven Central) under `lib/arm64-v8a`, so it runs Gemma through `app/model/NativeGemmaEngine.kt` on arm64 phones (about 24 MB instead of about 4 MB; no x86_64, so on the PC emulator it stays on keywords). It has not been run on a phone or an emulator. The Gradle build below stays the real one.

Locally, with Android Studio or the SDK installed:

```
cd android
./gradlew :core:test :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

First run on a phone: allow the microphone, then the app opens Do Not Disturb access and "Modify system settings" the first time a recipe needs them. Install a Telugu and a Hindi voice in the phone's text-to-speech settings, and a Telugu offline speech pack if the phone offers one.

## Not yet true (say so on stage until tested)

- Speech in: the sherpa-onnx (IndicConformer) code is in, but it only runs once the model files are pushed to the phone; English has no sherpa model. Otherwise the phone's speech service listens, and it may use the internet unless airplane mode is on. The screen and the step log say which engine heard each request.
- The model rung is Gemma 4 E2B on LiteRT-LM (`app/model/GemmaEngine.kt`, ladder step 1). The cloud fallback APK (`tools/apk-nosdk`) can't fetch that Kotlin library and runs the same model through LiteRT-LM's C API instead (`app/model/NativeGemmaEngine.kt`, JNA). The model file is not in the APK. On the phone: menu, Gemma model, Get the model in the browser (download the `.litertlm` file there), then Pick the downloaded file; Bharosa keeps the system picker's read grant and reads the file in place. Or, from the laptop: get `gemma-4-E2B-it.litertlm` (2.58 GB) from the Hugging Face repo litert-community/gemma-4-E2B-it-litert-lm on the laptop, then:

  ```
  adb shell mkdir -p /sdcard/Android/data/app.bharosa/files/models
  adb push gemma-4-E2B-it.litertlm /sdcard/Android/data/app.bharosa/files/models/
  ```

  Restart Bharosa. The log says "Model: Gemma 4 E2B ready (GPU)" or why it didn't load. Once the Gemma file is on the phone the model runs on the phone and the cloud AI is not asked (`ModelEngine.create`). The app's INTERNET permission is its own manifest line, for the cloud AI only.
- The accessibility service (`access/BharosaAccess.kt`) is built but untested on a phone. It only presses the WhatsApp notification switch, after the yes; its rules (no pay, send or delete labels, stop on lock, password, OTP and permission screens, stop on a touch, press only if the screen is unchanged) are JVM-tested in `core/access`. Data Saver is still pressed by the person. On Android 13+ a sideloaded APK needs App info, the three dots, "Allow restricted settings" before the service can be turned on.
- `FONT_SCALE` writes and brightness range vary by phone. Untested on OriginOS.
- The Telugu and Hindi lines were written by Claude and need a native speaker's read before the video.

## How this PR lines up with docs/PLAN.md on main

`docs/PLAN.md` (merged to main on 16 Dec) is the plan of record; the day-by-day table that used to be here is gone so there is one plan. This PR is PLAN.md's Phase 1 done early, with these differences to settle before merging:

| PLAN.md says | This PR does | Suggestion |
|---|---|---|
| Kotlin + Jetpack Compose | Plain Activity, views built in code, no dependencies | Keep plain for Round 2: fewer downloads, nothing to break; Compose adds nothing a judge sees |
| One JSON file per recipe | Recipes in Kotlin (`Recipes.kt`), words in `Matcher.kt` | Fine for Round 2; move to JSON only if the model path needs the list as data |
| Four Fix recipes: Do Not Disturb, silent, Data Saver, an app's notifications | Five: calls silent (Do Not Disturb and silent together), app notifications, Data Saver, text too small, screen dim | Covers PLAN.md's four plus two from stack.md 3a |
| App notifications fixed by an accessibility tap | Opens the app's notification page and says which switch to press | Accessibility tap waits for issue #10 (droidpilot) |
| Do recipes: alarm, calendar, route to hospital | Torch, alarm, volume up | Add calendar and route on day 2; keep torch and volume, they are easy wins |
| `tests/requests.csv`, 30 requests | Unit tests in `core/src/test` | Add the CSV and run it through `Matcher` in a test, so the pass rate in the deck comes from one command (WINNERS_TEARDOWN lesson 1) |

`review/oss-scout-1` also edits the root `.gitignore`; merging both gives a small conflict there that keeps both sets of lines.

## Building on a Windows laptop (GitHub's build is blocked by a billing lock)

1. Install Android Studio (it brings the Android SDK and a JDK; the build only needs JDK 17 or newer).
2. In Android Studio's SDK Manager, install Android SDK Platform 36 (Android 16) and Build-Tools 36. Bharosa targets API 36 with AGP 8.10.1; Android 17 (API 37) needs AGP 9.5, which changes how Kotlin is set up, so that move waits until a laptop build passes.
3. `git fetch origin` and check out the branch the overseer names (`build/prototype-1` once a candidate passes review), then open the `android` folder in Android Studio and let Gradle sync (it downloads the Android Gradle plugin and Gradle 8.14.3 the first time).
4. In a terminal in `android`: `.\gradlew.bat :core:test :app:assembleDebug` (needs `JAVA_HOME` pointing at Android Studio's `jbr` folder if no other JDK is installed).
5. Check the permissions: `aapt2 dump permissions app\build\outputs\apk\debug\app-debug.apk` (aapt2 is under the SDK's `build-tools\36.0.0`). INTERNET is expected (cloud AI only); CI fails on any permission not in its allow-list in `.github/workflows/android.yml`.
6. Phone: turn on USB debugging, plug in, `adb install -r app\build\outputs\apk\debug\app-debug.apk`.
7. Try each recipe once with `tools/test/faults.ps1` from `review/oss-scout-1` to switch faults on, and write the phone's model, chip and Android version in this README.

On the cloud computer `:core:test` (409 JVM tests, 0 skipped, 0 failures on 18 Dec, JDK 21, built for Java 17) and `:appcheck:compileKotlin` (a type check of the app's Kotlin against android-all API 36, not an APK) have run. The Robolectric tests in `app/src/test` have never run, and the Gradle APK has never been built; only the fallback APK from `tools/apk-nosdk/build.sh` exists.

## The five Round 2 links (due Sun 20 Dec, 23:59 IST)

The shortlist mail (Reskilll, 16 Dec) says the team lead sends these five links from the portal:

1. **Prototype:** the debug APK from CI (or a laptop build), with install steps.
2. **Demo video:** the real app doing the Fix and Do requests, outline below.
3. **Team video:** 60 to 120 seconds, outline below.
4. **Code repository:** this repo, with `android/` merged to main.
5. **Pitch deck:** outline below, built from the Round 1 slide text.

## Team video plan (one take, about 90 seconds, hard limit 120)

1. **0:00** Each teammate on camera, name and role (20 s).
2. **0:20** Why Bharosa: one line each on the elder in your family who calls you to fix their phone (20 s).
3. **0:40** The phone on the table in airplane mode. A teammate turns on silent, the elder says "ఫోన్ మోగట్లేదు", says "అవును" when asked, and someone calls the phone and it rings (35 s).
4. **1:15** What the four days built and what comes next, stated as plan, not claim (15 s).

Film in one take with no cuts. Time it before recording; anything past 2:00 gets cut from step 2 first.

## Demo video outline (one take, about 3 minutes, the real app)

1. **0:00** Settings: the "Cloud AI (uses internet)" switch turned off, so the judge sees that Bharosa's only internet use is that labelled cloud AI and that it is off; then airplane mode on for the rest of the take. (App info > Permissions does list internet: it is there for the cloud AI only.)
2. **0:20** Telugu: silent phone fixed with a spoken yes, then re-checked; the phone rings.
3. **1:00** Hindi: "व्हाट्सएप के मैसेज नहीं आ रहे" opens WhatsApp's notification page and says which switch to press.
4. **1:30** "అక్షరాలు చిన్నగా ఉన్నాయి" makes text bigger; "టార్చ్ వెయ్యి" turns on the torch; an alarm by voice.
5. **2:10** A request it doesn't understand: it says so and shows the big-button list.
6. **2:30** The step log and thermal readout on the laptop mirror.

Film the phone and the mirrored readout together (laptop beside the phone, one camera), with no cuts, so the judges see that nothing is staged.

## Pitch deck outline (about 8 slides)

1. Problem: elders depend on family to fix everyday phone faults.
2. Bharosa: a voice helper in Telugu, Hindi and English that checks, asks, fixes and re-checks.
3. Why offline: everything but the labelled cloud AI runs on the phone, and with the cloud AI switched off Bharosa makes 0 network calls; with the speech model on the phone (or airplane mode on), the voice stays on the phone too. The scam check never uses the cloud.
4. What works today: the five Fix and three Do recipes, with the demo video link.
5. How it works: matcher, Fix recipes through public Android APIs, spoken yes gate, step log.
6. Measured on the phone: speech accuracy, response time and heat, filled in only from real tests.
7. Next: on-device model, more recipes, the AppFunctions path into OriginOS, as plan.
8. Team.
