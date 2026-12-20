# Review: the remake (build/remake, edefbba..ba8854e, android/)

Reviewer: treview worker, 20 Dec. Scope: `git diff edefbba..HEAD -- android` (app/src/main, app/src/compose,
core/src/main, build files, both manifests). Order: correctness first, then crashes on a real phone, then edge cases.

**Verdict: PASS WITH FIXES.** Nine findings fixed on `remake/treview` (below, with commits). The open findings
are edge cases or design questions; none blocks a demo.

Check, before and after the fixes (cloud computer, no Android SDK, so compile checks and JVM tests only):

```
cd android && /opt/gradle/bin/gradle -q :core:test :appcheck:compileKotlin :composecheck:compileKotlin
```

Green before (775 tests) and after (780 tests, 0 failures, 0 errors; 5 new). Every Android-side
fix below is phone-only and untested: it compiles against android-all and the Compose stubs, nothing more.

Later, the fixer worker (20 Dec, remake/sfix, with the Android SDK) fixed O7, O9, O10, O13, O14 and O15 (rows moved to
the Fixed table): `:core:test` 892 tests, 0 failures; `:app:assembleDebug` and `:composecheck:compileKotlin` green; the
new Robolectric tests (EntryTest, MessageReaderTest, AppRootNavTest) pass under `:app:testDebugUnitTest` (27 tests, 1
failure: `UiTest.typedRequestRunsTheFlowAndWritesTheLog`, the Yes card not shown, which fails the same way on
build/remake ca45487 before these fixes). Those fixes are still phone-only, untested on a phone.

## Fixed

| # | Severity | Where | Problem | Fix |
|---|---|---|---|---|
| F1 | High | app/model/GemmaEngine.kt (ask, askWith, askImage, load, close) | The engine had no lock. access/ScreenCheck.kt:134 asks the text and the image questions at once from a 2-thread pool, while the screen's model thread may also ask, and `switchEngine`/`destroy` close the engine on the model thread. Two conversations at once on one LiteRT-LM engine is not documented as allowed, and a close during an ask frees the native engine under it: a native crash that no `catch (Throwable)` stops. | One lock round every call into the engine, as NativeGemmaEngine already has. A closed engine now answers null instead of crashing. Commit 13d9021. |
| F2 | Medium-high | app/src/main/AndroidManifest.xml:34 and :44 | `READ_CONTACTS` declared twice (two merged branches each added it). The manifest merger reports a duplicated element; the laptop build may stop at processDebugMainManifest. | Second line removed. Core test `ManifestPermissionsTest` fails on any permission declared twice in either manifest. Commit 72eb8ab. |
| F3 | Medium | ui2/app/Session.kt `readPhoto` / `showResult` | A picked or shared picture (read up to 24 MB) went through `AiCheck.check` on the main thread (a Latin-1 copy plus about 30 searches of the whole file) and was then decoded at full size on the main thread for the sheet. A 50 MP photo decodes to about 200 MB: out of memory, or "Canvas: trying to draw too large bitmap" when Compose draws it (over about 100 MB), which crashes the app. The old screen ran the check off the main thread. | The check and the decode run on the reading thread; the picture is decoded with `inSampleSize` from new core `ui/PreviewSize` (at most 1440 px on the long side). JVM test `PreviewSizeTest`. Commits 098bbc7, f68a7a1. |
| F4 | Medium | app/setup/SetupRunner.kt `pollGemma` | Only a live SetupRunner (setup's downloads step) moved the finished Gemma download (`.part`) into place. Leaving setup, or the app, while the 2.5 GB file was still downloading left it as `.part` for good: the model never loaded unless setup was run again. | `SetupRunner.adoptFinishedGemma(ctx)` moves a finished download into place; the new screen calls it in `resumed()` when no guide runs (`GuidedSetup.idle`) and then loads the model as setup would. The rename is shared with `pollGemma` (`place`). Commits 098bbc7, f68a7a1. |
| F5 | Medium | ui2/app/Adapters.kt `TrustedAdapter.onPicked`; MainActivity `onTrustedPicked` | After "ask someone else" opened the contact picker, the picked person was looked up with `indexOfFirst { … }.coerceAtLeast(0)`. On a full list (10 people) `TrustedList.add` does not take them, the lookup gives -1, and index 0 asked the *first* person instead of the one picked: the WhatsApp message opened to the wrong person. | New core `TrustedList.indexOf(p)` (same-number rule); the person picked is asked, with index -1 when the list did not take them. JVM test in `TrustedTest`. Commit d3047fc. |
| F6 | Medium | ui2/app (no headset wiring) | The old screen starts and stops listening from a headset button (entry/HeadsetButton, Entry.kt's comment promises it for "Bharosa's main screen"); the Compose screen, now the launcher, had none of it. | Session owns a HeadsetButton (on in `resumed`, off in `paused`/`destroy`), ComposeMainActivity forwards `dispatchKeyEvent`. A press while a yes is awaited listens for it again (as MainActivity); a second press ends listening and keeps what was heard, like the new mic's tap. Commit f68a7a1. |
| F7 | Low-medium | ui2/app/EntryIntents.kt:49; MainActivity `onShared` | `Intent.EXTRA_TEXT` is a CharSequence; `getStringExtra` returns null for styled text (Bundle logs a ClassCastException), so a share from such an app did nothing. | `getCharSequenceExtra(...)?.toString()`. Commit d3047fc. |
| F8 | Low-medium | ui2/app/AppRoot.kt | `BackHandler(enabled = s.result != null)` was composed before the NavHost. Back goes to the enabled handler composed last, so on any tab but Home, Back popped the tab and left the scam/AI result sheet over the next screen. | The BackHandler moved after the NavHost. Commit f68a7a1. |
| F9 | Low | ui2/app/Session.kt init | The UiStore lives in a ViewModel and outlives a Session. If the activity is made again (a config change not in `configChanges`, or a finish and relaunch with the process alive) while Bharosa was asking, the new Session showed the old Yes/No card with nothing waiting: taps did nothing. | A new Session starts with no question and an idle phase (a Done card stays). Commit f68a7a1. |
| O7 | Low | entry/BharosaWidget.kt:43, ui/AskTile.kt:21 | The widget's mic and the tile's (API 34+) PendingIntents are equal by `filterEquals` (same component, request code 0, no action); FLAG_UPDATE_CURRENT makes one overwrite the other's extras, so the readout's "from" can say tile for a widget tap. Nothing else differs. | Each way in gets its own Intent action (new core `entry/EntryActions`, which also names the shortcut actions `Entry.task` had); the screen reads only the extras. JVM test `EntryActionsTest`, Robolectric `EntryTest`. Commit 50eb01a. |
| O9 | Low | ui/ActivityFeed.kt:39 | Each refresh starts its own thread; two refreshes can finish out of order and the older list replaces the newer one. | New core `flow/Latest`: each load takes a ticket and only the newest ticket's rows reach the screen. JVM test `LatestTest` (out-of-order threads). Commit 5afa429. |
| O10 | Low | notify/MessageReader.kt:98, 116 | If TextToSpeech fails to start, it is never tried again (messages are dropped until the service rebinds); if one `speak` fails, the queue waits for the next notification. | A TextToSpeech whose start-up failed is shut down and forgotten (the next message makes a new one; a late answer from a replaced engine is ignored); a failed `speak` goes on to the next line. Robolectric `MessageReaderTest`. Commit 7b21237. |
| O13 | Low | ui2/app/Session.kt:259 | A text shared to "Read aloud with Bharosa" is not kept as `lastText`, so "read this" afterwards reads the screen instead (the old screen keeps it). | The SharedText branch keeps the text as `lastText`. No unit test (Session needs the whole activity). Commit 93db83d. |
| O14 | Low | ui2/app/Session.kt:227 `onIntent` | Dead code (the screen uses `handle`); it reads `MainActivity.EXTRA_LISTEN` without the token rules of Entry.read. | Deleted. Commit 93db83d. |
| O15 | Low | ui2/app/Session.kt:942 + AppRoot | Setup run again from Settings then finished: back stack becomes Home, Settings, Home, so Back from Home goes to Settings. | AppRoot's navigation is `NavHostController.goTo`: leaving setup pops back to the Home already on the stack (then the tab asked for); on the first run setup is replaced as before. Robolectric `AppRootNavTest`. Commit 5ced82d. |

## Open (not changed)

Edge cases and questions for Hari or the owning worker. `file:line` is on `remake/treview` HEAD.

| # | Severity | Where | Problem | Suggested fix |
|---|---|---|---|---|
| O1 | Medium (phone) | access/ScreenCheck.kt:134-145 | With F1 the text and image questions now run one after the other inside one 12 s deadline; on a slow phone the second (usually the image) times out and the verdict is the checklist alone. Correct, but slower than the code's comment suggests. | Ask the image first when the screen has no words, or give each ask its own deadline. |
| O2 | Medium (phone) | ui2/app/Session.kt:94, 836 (and MainActivity) | Each new Session (activity made again) creates and loads a new model while the old Session closes its own on its own thread: for a moment two Gemma engines (each the size of the model file) are in memory, which may get the app killed on a 6 GB phone. Same in MainActivity. | Keep one engine per process (ModelEngine.shared with a reference count, or in the Application). |
| O3 | Low-medium | ui2/app/Session.kt:339 `micStart` → `hush()` | Barge-in while Bharosa says its "Shall I…?" line: `voices.output.stop()` runs the line's `then`, which is the Flow's `askYes`; that starts the yes listener and replaces the listen the press just started. What the person says becomes the yes/no answer (safe: unclear never acts), the request's closing chime is never played, and the card jumps to the question. | Decide the product rule: a press during the question line means "answer now" (start the yes listener directly) or "new request" (`flow.stop` first). |
| O4 | Low | voice/SpeechIn.kt:42 (sherpa has no `finish`) | With the offline sherpa engine, letting go after a hold and the Stop tap do nothing: listening goes on until silence or its time limit. Documented in SpeechIn, but the UI shows a Stop square that does not stop. | Give SherpaSpeechIn a `finish()` that ends the recording loop and decodes what it has. |
| O5 | Low (phone) | entry/HeadsetButton.kt:93 `MicRoute.begin` | `setCommunicationDevice` to a Bluetooth headset is meant for calls (SCO); it may pause the person's music and is not documented as steering SpeechRecognizer's input. | Check on a phone; else route only for sherpa's AudioRecord (`setPreferredDevice`). |
| O6 | Low (phone) | assist/BharosaRecognition.kt:26 | The pass-through recognizer records under Bharosa's identity while Bharosa is in the background; Android 11+ may give it silence (while-in-use mic rule), which would break other apps' voice typing once Bharosa is the assistant. | Test with Gboard voice typing on Android 12+; if silent, say so in setup. |
| O8 | Low | access/BharosaAccess.kt:414 | When the app to check can't be launched, the service presses Back on Bharosa. On Android 10 and 11, Back on the root activity finishes it: Session is destroyed (model closed) and the verdict is dropped (`act.isDestroyed`), then `backToBharosa` makes a new screen. | Don't press Back while Bharosa is in front: when there is no launch intent, check the words remembered at the mic tap (`runWords`). |
| O11 | Low | embed/EmbedEngine.kt (rung used from Flow.heard) | The embedding rung runs ONNX inference inside `Flow.heard`, on the main thread. Off today (ONNX Runtime is compileOnly). | Run the ladder off the main thread before it ships. |
| O12 | Low | trusted/AskTrusted.kt:167; setup/SetupRunner.kt:75 | Up to 8 MB written to MediaStore on the main thread when asking with a photo; DownloadManager queried on the main thread every second during setup. Short jank only. | Move to a worker thread when convenient. |
| O16 | Low | assist/BharosaSession.kt:106, 149 | A SherpaSpeechIn (two executors) is made and released on every listen just to ask which engine fits; and a tap on Open within the 500 ms screen wait after speech starts Bharosa twice. | Ask the choice without building the engine; ignore handOver once one is pending. |

## Checked, no problem found

- Manifests: every exported component has the right bind permission (accessibility, notification listener, tile,
  voice interaction); the recognition service is exported without one, as Android requires for the role. The Compose
  overlay removes the old screen's filters and re-points the ReadAloud alias after its target (core EntryRoutingTest).
- API levels: calls above minSdk 29 are guarded (takeScreenshot 30, communication devices 31, sensor toggles 31,
  on-device recognizer 31/33, model download 34, requestAddTileService 33, startActivityAndCollapse(PendingIntent) 34,
  BLE device types 31/33).
- Lifecycle: TextToSpeech, SpeechRecognizer, MediaSession, AudioTrack, StopBus registrations, SettingsHint and the
  onboarding poller are all released in destroy/onHide/onUnbind; callbacks after destroy check `destroyed`.
- Flow: every spoken continuation checks `current === r`, so `stop()` and barge-in can't make a stopped request act.
- Intent extras: heard words and screen text need the process token (Entry.read); a widget shortcut never answers a
  waiting yes; `Entry.clear` and `action = null` stop a rotation from running a request twice.
- Compose: no action is called during composition; LaunchedEffect keys are the state they read; Compose state is
  written on the main thread (recognizer callbacks and adapters post to main).

Untested here, phone-only: everything under app/ (no Android SDK on the cloud computer; appcheck and composecheck
compile only). Hindi and Telugu lines added by this review: none.

## Voice step ("Choose your voice", `git diff e55c356..6e6dce1 -- android`)

Reviewed 20 Dec by the review worker. Verdict: **PASS WITH FIXES** (fixes committed on remake/vreview).
Check after the fixes: `gradle -q :core:test :appcheck:compileKotlin :composecheck:compileKotlin` exit 0, 847 JVM tests
(compile only for app code; nothing here ran on a phone).
V6, V9 and V10 fixed later by the fixer worker on remake/sfix (rows moved to the Fixed table).

### Fixed

| # | Severity | Where | Problem | Fix |
|---|---|---|---|---|
| V1 | Medium | app/voice/SpokenVoice.kt `apply` | Each TextToSpeech's voice list is cached from its first line (Mouth, the guide, MessageReader). A voice installed later (Get voice, or the downloads step) and then chosen is missing from that cached list, so `usable` returned null and Bharosa kept speaking in the usual voice until the app was restarted. Also `getVoices()` (a large Binder call) ran on the first line even when nothing was chosen. | No list read when no voice is chosen for the language; when the chosen name is not in the cached list, the list is read again once. |
| V2 | Medium | ui2/screens/Voice.kt `VoiceChoices`, Session | The store outlives the screen (ViewModel). If the screen is made again while on the voice step or page (low memory on the install page, "Don't keep activities"), the new Session has `voiceOpened = false` and `voiceFromSaved()` puts the state back to LOADING: the step stayed on "Looking for voices…" and Play did nothing. | `UiActions.enterVoice()` (default no-op) called when the voice UI is shown; Session reads the voices if it has not yet. |
| V3 | Low | ui2/app/VoiceAdapter.kt `play`/`ended` | Every sample used the id "voice-sample"; `t.stop()` before a new sample makes the engine call onStop for the old one later, which cleared the new sample's "playing" mark. | A new id per sample; only the current sample's end clears the mark. |
| V4 | Low | ui2/app/VoiceAdapter.kt `pace` | With no voice chosen, the speed sample was said in Voice 1, which Bharosa does not speak in. | The sample uses the chosen voice, or the phone's usual voice. |
| V6 | Low | VoiceAdapter.kt:61-62, 113 | `ACTION_INSTALL_TTS_DATA` is implicit: with two speech engines it can open the other engine's page (or a chooser) rather than the one Bharosa speaks with. No crash: `canGet` checks `resolveActivity` and `getVoice` catches ActivityNotFound/Security. Package visibility on Android 11+ is fine (the TTS_SERVICE `<queries>` entry makes engine packages visible). | Get voice goes to the default engine's page when that engine has one, else any app's (new core `VoiceChoice.getVoice`). JVM test `VoiceChoiceReviewTest`. Commit c118d1f. |
| V9 | Low | Voice.kt:136 `voiceSummary` | Until the voice page has been opened, the Settings row shows only the speed when a voice is chosen (the options list is empty, so "Voice 2" can't be named). | The row says "Your chosen voice" (new `VoiceWords.YOUR_CHOICE`, Hindi and Telugu need native check) until the list is read, through core `VoiceChoice.summary`. JVM test `VoiceChoiceReviewTest`. Commit c118d1f. |
| V10 | Low | VoiceAdapter.kt `state` | Every change (each Play, stop, end) calls `state()`, which repeats `resolveActivity`, a prefs read and, in the no-list case, `isLanguageAvailable`. Small main-thread cost only. | Where Get voice goes is worked out once per refresh (and when the engine is made). Commit c118d1f. |

### Open

| # | Severity | Where | Problem | Suggested fix |
|---|---|---|---|---|
| V5 | Medium (privacy, for Hari) | core/voice/VoiceChoice.kt `options`; SpokenVoice | Voices that need internet are offered (last, marked "Needs internet"). If one is chosen, every line Bharosa says goes to the speech engine's server, including messages read aloud (MessageReader) and screen text (TextReader). The note says it needs internet but not that the words leave the phone. | Either leave network voices out, or say "Your words go online to be spoken" on them and never use one for messages read aloud. Product call; the tests expect them listed. |
| V7 | Low | SpokenVoice.kt `apply` | If the chosen voice was removed from the phone, V1's re-read runs on every line (one Binder call each). Speech still works (usual voice). | Remember a miss per engine for a short while, or drop the saved name when the voice step sees it is gone. |
| V8 | Low | SpokenVoice.kt:29, Session `voiceFromSaved` | The "voice" SharedPreferences are read on the main thread, and on every line Bharosa says (in-memory after the first load; the first load is a tiny file). StrictMode would flag the first read. | Fine to keep; or cache `saved()` and refresh it on `save()`. |

### Checked, no problem found

- One TextToSpeech for the voice step (VoiceAdapter), made lazily on the main thread when the step or page shows;
  the init callback posts to main and checks `shut`; `destroy()` (from Session.destroy) shuts it and clears listeners;
  a failed engine is shut down and made again on `refresh()` (back from the install page).
- `getVoices()` is only called after init answered SUCCESS (VoiceAdapter), and in Mouth/guide/reader only after their
  own ready checks; null voices, null locales and engine exceptions are caught (empty list, usual voice).
- `setVoice` failure: ignored, and `setLanguage` has already set the language's usual voice, so speech never goes
  silent because of the choice; a missing language still returns LANG_MISSING_DATA to the caller as before.
- The chosen voice and speed are read on every line in Mouth, BharosaAccess, MessageReader and TextReader, so a change
  or a language switch applies from the next line; engines that start later get it on their first line.
- Compose: no action during composition; the effect stops a playing sample when the step or page is left; the list is
  read again on resume after Get voice; Setup's step order uses `entries`, and VOICE is never persisted by ordinal.
- Saved choice: one local SharedPreferences line, escaped; bad input decodes to the defaults. Nothing new leaves the
  phone except as V5. Hindi and Telugu lines are marked "needs native check"; this review added none.

## First SDK build: APK, lint, ca45487

Reviewed 20 Dec by the review worker (remake/sreview), the first review with the Android SDK on the cloud computer
(platform 36, build-tools 36.0.0). Scope: commit ca45487, the debug APK built from build/remake HEAD (ca45487),
`:app:lintDebug`, and the open findings above against current code.

**Verdict: PASS WITH FIXES.** ca45487 is correct and changes no behaviour a phone would see on Android 12 and older;
on Android 13+ it opens the same page as before (see below). But the APK has one crash on Android 10 that lint now
shows (N1), the accessibility step says the wrong thing on Android 13+ (N2), `:app:lint` is red (N3), and the
"no INTERNET" claims and CI gate no longer match the APK (N4). None blocks a demo on an Android 13+ phone.

Checks run here:

```
cd android && ./gradlew --no-daemon --max-workers=2 :core:test
  BUILD SUCCESSFUL: 878 tests, 0 failures, 0 errors, 4 skipped
./gradlew --no-daemon --max-workers=2 -I <init script: android.lint.ignoreTestSources = true> :app:lintDebug
  Lint found errors: 6 errors, 88 warnings, 1 hint (app/src/main + app/src/compose; test sources not analysed)
aapt2 dump badging / xmltree, apkanalyzer apk summary / download-size / dex packages, unzip -lv on the APK
  bharosa-remake-debug.apk, 94,256,259 bytes, SHA-256 01869ee066fef9c8732c75e57972610db064e356c385b2d7ac59ebf79c03a4d3
```

Plain `:app:lintDebug` stops before lint here: `generateDebugUnitTestLintModel` needs Robolectric's
`nativeruntime-dist-compat-1.0.20.jar`, which Maven Central redirects to gcp.mirrors.maven.org, a host this computer
may not reach. Hence the init script; on the laptop plain `./gradlew :app:lint` analyses the tests too.
Nothing was run on a phone; everything marked phone-only stays untested.

### ca45487

- **Compose pins.** The APK's META-INF versions confirm what resolved: compose ui/foundation 1.11.4, material3 1.4.0,
  lifecycle 2.10.0, lifecycle-viewmodel-compose 2.10.0, navigation-compose 2.9.8, activity-compose 1.10.1,
  androidx.core 1.16.0, kotlinx-coroutines 1.11.0. No API the screens use is missing (the build compiles). The
  composecheck previews render with JetBrains Compose for desktop 1.5.12, so the real 1.11 / Material 3 1.4 look is
  first seen on a phone.
- **`onRequestPermissionsResult(…, Array<String>, …)`** matches ComponentActivity's Kotlin declaration. Correct.
- **Accessibility page.** The commit is right that `Settings.ACTION_ACCESSIBILITY_DETAILS_SETTINGS` is not public:
  `javap` on platforms/android-36/android.jar lists only `ACTION_ACCESSIBILITY_SETTINGS`, and
  `Manifest.permission` has no `OPEN_ACCESSIBILITY_DETAILS_SETTINGS` (it compiled before only because android-all
  holds hidden APIs). On a phone the old intent threw SecurityException, which `PermissionPages.open` caught before
  falling back to `ACTION_ACCESSIBILITY_SETTINGS`. So the page that opens on Android 13+ is the same list as before;
  the commit adds the AOSP highlight extras (`:settings:fragment_args_key` and the `:settings:show_fragment_args`
  bundle, keyed by the service's flattened ComponentName, which is the key AOSP gives each service row). Phones whose
  Settings ignore the extras just show the list. Phone-only, untested; the KDoc should say so (FACTORY rule 4).
- **What is now untrue.** The core plan still treats Android 13+ as "Bharosa's own page" (N2): the picture guide, the
  spoken line and the hint over Settings tell the person to turn on "Use Bharosa" at the top of the next page, which
  is the list. The KDocs at OnboardingPlan.kt:14 and :128, OnboardingController.kt:44-45 and the message at
  OnboardingPlanTest.kt:36 say the same. docs/FEATURE_CHECKLIST.md makes no such claim (rows 228 and 229 only say
  "opens each page").

### The APK

| | |
|---|---|
| Package | app.bharosa 0.1-round2 (versionCode 1), minSdk 29, targetSdk 36, compileSdk 36 |
| Flags | debuggable=true (debug build), allowBackup=false, dataExtractionRules excludes root, file, database, sharedpref and external from cloud backup and device transfer (aapt2 compiled it, so the "not checked by aapt" note in data_extraction_rules.xml can go), extractNativeLibs=false |
| Permissions (19) | INTERNET, RECORD_AUDIO, ACCESS_NOTIFICATION_POLICY, MODIFY_AUDIO_SETTINGS, ACCESS_NETWORK_STATE, READ_MEDIA_VIDEO, READ_EXTERNAL_STORAGE (max 32), READ_CALENDAR, SET_ALARM, ACCESS_WIFI_STATE, BLUETOOTH_CONNECT, BLUETOOTH (max 30), READ_CONTACTS (once), VIBRATE, WRITE_SETTINGS, POST_NOTIFICATIONS, SYSTEM_ALERT_WINDOW, REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, and androidx's signature-level DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION. All come from src/main; no library added one |
| Exported | ComposeMainActivity (MAIN/LAUNCHER, ASSIST, VOICE_COMMAND, SEND text/plain and image/*), the ReadAloud alias (SEND text/plain, now on ComposeMainActivity), MainActivity (no filters, security O6), MessageReader (BIND_NOTIFICATION_LISTENER_SERVICE), AskTile (BIND_QUICK_SETTINGS_TILE), BharosaAssist and BharosaSessionService (BIND_VOICE_INTERACTION), BharosaAccess (BIND_ACCESSIBILITY_SERVICE), BharosaRecognition (no permission, as the assistant role needs), BharosaWidget (APPWIDGET_UPDATE, no permission: any app can make it redraw, nothing more; updateAppWidget is wrapped), androidx ProfileInstallReceiver (DUMP). InitializationProvider is not exported |
| Queries | RecognitionService, TTS_SERVICE, MAIN/LAUNCHER, RECOGNIZE_SPEECH, IMAGE_CAPTURE; packages com.whatsapp, com.whatsapp.w4b, com.phonepe.app, com.google.android.youtube, org.telegram.messenger, com.google.android.apps.maps |
| From LiteRT | about 30 `uses-native-library` vendor NPU and OpenCL libraries and `uses-feature android.hardware.npu`, all required=false, so no phone is excluded |

**INTERNET claims** (Hari's "Add cloud, labelled"). They hold in code: CloudEngine is the only networking code
(HttpURLConnection to the https endpoint in core CloudAi; no OkHttp, sockets or other java.net use in app or core);
it is named "cloud AI, uses the internet" on the status line, the model screen and the readout, and counted
(`netCalls`); the model screen turns it off (`CloudEngine.setEnabled`, Session.kt:832, MainActivity.kt:452); the scam
check skips the model when it is the cloud (Session.kt:687, MainActivity.kt:817; ScreenCheck.kt:71, :85-86, and every
caller passes `allowCloudImage = false`). Two things to know: it is on by default (CloudEngine.kt `enabled` defaults
to true), and step tasks and the screen tour still send other apps' screen words to it (security O1, still open:
StepRunner.kt:90, ExplainRunner.kt:67). The docs and CI that say "no INTERNET" are N4.

**Native libraries per ABI** (stored uncompressed, page-aligned):

| ABI | libLiteRt | libLiteRtClGlAccelerator | liblitertlm_jni | liblitert_jni | libjnidispatch (JNA) | libandroidx.graphics.path | Total |
|---|---|---|---|---|---|---|---|
| arm64-v8a | 8.66 MB | 4.22 MB | 10.01 MB | 0.24 MB | 0.18 MB | 0.01 MB | 23.31 MB |
| x86_64 | 12.94 MB | 5.15 MB | 11.17 MB | 0.24 MB | 0.13 MB | 0.01 MB | 29.64 MB |

No sherpa-onnx or ONNX Runtime library is in this APK (tools/models/out/jniLibs was not fetched here; ONNX Runtime
is compileOnly). SherpaSpeechIn catches the UnsatisfiedLinkError, so the offline recognizer reports "not available"
and Android's recognizer is used.

**What makes it 94 MB** (`unzip -lv`, uncompressed bytes; apkanalyzer download size 37.8 MB):

| Part | Size | Note |
|---|---|---|
| lib/ | 52.95 MB (56%) | x86_64 alone is 29.64 MB and only serves the emulator |
| classes*.dex (28 files) | 39.15 MB (42%) | debug, no R8, stored uncompressed. Defined code by apkanalyzer: androidx 12.45 MB (Compose 9.75), kotlin 3.09 (kotlin-reflect 1.84), Guava 1.57, app.bharosa 1.47 (core 0.70, ui2 0.40), kotlinx 0.81, Gson 0.16, JNA 0.14 |
| res/ | 2.78 MB (1.06 compressed) | 1,699 Lucide vector drawables (all of them, no resource shrinking), Geist fonts 0.53 MB |
| resources.arsc, META-INF, manifest, assets | 0.83 MB | assets/licences holds Geist OFL and Lucide ISC only |

**Licences in the APK.** Everything is Apache-2.0, MIT, ISC or OFL-1.1; nothing GPL. JNA ships both META-INF/AL2.0
and META-INF/LGPL2.1; Bharosa uses it under Apache-2.0, as the notices say. Not in THIRD_PARTY_NOTICES.md but in the
APK (all Apache-2.0, from the debugRuntimeClasspath): LiteRT 2.5.0 (`litert-api`, `litert-gpu`, `litert-ynnpack`:
libLiteRt.so, libLiteRtClGlAccelerator.so, liblitert_jni.so), Guava 33.5.0-android with failureaccess, Gson 2.14.0,
kotlin-reflect 2.4.0, kotlinx-coroutines 1.11.0, kotlinx-serialization, error_prone and j2objc annotations (N7).

### Lint (`:app:lintDebug`, app module, test sources not analysed)

6 errors, 88 warnings, 1 hint. Errors: NewApi 1, RestrictedApi 3, IntentFilterExportedReceiver 1, MissingPermission 1.
Warnings: UseKtx 42, DrawAllocation 8, GradleDependency 7, Recycle 6, ObsoleteSdkInt 6, UnusedAttribute 4,
DiscouragedApi 3, LockedOrientationActivity 2, UnusedResources 2, and one each of WrongCommentType, ApplySharedPref,
ExifInterface, BatteryLife, SelectedPhotoAccess, ModifierParameter, DataExtractionRules, UseCompoundDrawables. Hint:
AutoboxingStateCreation 1.

Triage: NewApi is a real crash (N1). RestrictedApi and IntentFilterExportedReceiver are false positives in effect but
fail the build (N3). MissingPermission (SherpaSpeechIn.kt:187, `AudioRecord` without a permission check) is handled:
an unpermitted AudioRecord comes back uninitialised, which the code checks, and the caller catches. The six Recycle
warnings are false positives (every cursor and stream is in Kotlin's `use {}`). BatteryLife (PhoneProbe.kt:108) is a
Play Store policy question, not a bug. SelectedPhotoAccess: on Android 14+ "Select photos and videos" leaves
READ_MEDIA_VIDEO denied, and PHONE_FULL then reports it can't read videos, which is graceful. UnusedAttribute is the
widget and screenshot attributes on API 29-30, which the system ignores there. The rest is style or performance noise.

### Findings

| # | Severity | Where | Problem | Suggested fix |
|---|---|---|---|---|
| N6 | Low (privacy) | android/README.md:93 (prototype = the debug APK) | The APK that would go to judges or testers is debuggable: anyone with adb can `run-as app.bharosa` and read files/steps.jsonl and the shared prefs (trusted people, voice choice, cloud switch). allowBackup=false does not cover run-as. | Give anyone outside the team a release-signed (non-debuggable) build. |

### Fixed on build/remake (lint clean)

N1 and N3 were fixed directly on `build/remake`: by 8c6940e and, in parallel, c54a7fa from another session (the merge kept c54a7fa's version). `ACTION_IME_ENTER` now runs only on API 30+; the overlay manifest says exported; RestrictedApi on `dispatchKeyEvent` is suppressed with a reason; `SherpaSpeechIn.record` checks RECORD_AUDIO. `:app:lintDebug` gives 0 errors.

| # | Severity | Where | Problem |
|---|---|---|---|
| N1 | Medium-high (crash, Android 10) | app/access/FieldWriter.kt:41 | `AccessibilityAction.ACTION_IME_ENTER` is API 30; minSdk is 29 and the call is not guarded. On Android 10 a step task that searches ("open X and search Y", StepRunner.kt:157 `submit = true`) throws NoSuchFieldError. It is an Error and nothing on that path catches it, so the accessibility service, and with it the whole app process, crashes. The earlier "API levels guarded" check missed it; lint found it. |
| N3 | Medium (process) | app/src/compose/AndroidManifest.xml:22; ui2/app/ComposeMainActivity.kt:47; FieldWriter.kt:41 | `:app:lint` fails (abortOnError), so FACTORY rule 1's laptop check (`… :app:assembleDebug :app:lint`) is red for every worker. Besides N1: the overlay's `<activity android:name="app.bharosa.MainActivity">` has no `android:exported` (the merged manifest has true from src/main, but lint reads the overlay alone), and overriding `dispatchKeyEvent` is flagged RestrictedApi 3 times (androidx's ComponentActivity marks its override library-only; overriding an Activity method from an app is fine). |

### Fixed (remake/r2app)

Fixed 20 Dec by the app builder on `remake/r2app` (with the Android SDK). Checks, after each commit:
`./gradlew --no-daemon --max-workers=2 :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` green;
`:core:test` 911 tests, 0 failures, 4 skipped; `:app:testDebugUnitTest` 49 tests, 0 failures; lint 0 errors
(90 warnings, 1 hint). Setup previews (`:composecheck:previews`) render the same five picture lines as before.
Phone-only, untested: the count on a phone with the cloud AI on, and whether Settings lights up Bharosa's row.

| # | Severity | Where | Problem | Fix |
|---|---|---|---|---|
| S6-1 | Medium (claims) | core/flow/Readout.kt:44, VoiceClaims.NETWORK; core/Contracts.kt:45; core/flow/Meter.kt:43; MainActivity.kt:696 (from docs/TEST_REPORT.md) | The old screen's header always said "Bharosa network calls: 0" and every steps.jsonl line had `"cloudCalls":0`, with the cloud AI on (the default) and sentences posted to Gemini. Readout.kt:30 and Contracts.kt:36 said the app has no INTERNET permission. | New core `flow/NetCalls`, counted by CloudEngine for every request it opens (so step tasks, the screen tour, the camera and setup's check count too, not only the flow's model read). The header says "Bharosa network calls: N" with "(cloud AI on)" or "(cloud AI now off)"; Flow stamps each Step with `FlowPort.cloudCalls()` (the total so far); MeterSample carries the calls its request made; Session's `netCalls` uses the same counter. Comments fixed. Tests: `ReadoutMeterTest.headerSaysBharosasRealNetworkCalls`, `StepJsonEdgeTest.cloudCallsIsWhatTheLineCarries`, new FlowTest, VoiceClaimsTest and Robolectric UiTest cases for a non-zero count. Commit 1762a68. |
| N2 | Medium | core/setup/OnboardingPlan.kt, PlanWords.kt | On Android 13+ the accessibility step skipped "Find Bharosa" and "Tap Bharosa" and said "turn on 'Use Bharosa' at the top" of a page that is the list. | Every version gets the list's pictures, spoken line and hint (existing en/hi/te lines). `DETAILS_SDK` is now `RESTRICTED_SDK`, used only for the restricted-settings help; `PlanCmd.Open.detailsPage` is now `highlight`, asked for on every version. KDocs at OnboardingPlan and OnboardingController fixed. Tests: OnboardingPlanTest expects five pictures on 13+ and checks Android 10 to 16 never say "at the top"; GuideLabelsTest, PermissionPagesTest, composecheck updated. Commit deee377. |
| N8 | Low | setup/PhoneProbe.kt `PermissionPages.accessibility` | The highlight extras are an undocumented AOSP Settings convention and the KDoc didn't say phone-only, untested. | KDoc says the extras are not in the SDK, are keyed by the service's flattened ComponentName, may be ignored by a maker's Settings, and are phone-only, untested. Still to check on the OriginOS phone and a Pixel. Commit c727f24. |

### Fixed (docs and release worker, remake/r2docs, 20 Dec)

Check after the fixes: `./gradlew --no-daemon --max-workers=2 :core:test :app:lintDebug :app:assembleDebug` BUILD
SUCCESSFUL: 905 core tests, 0 failures, 0 errors, 4 skipped; lint 0 errors, 91 warnings, 1 hint. Behaviour and the
cloud default are unchanged (Hari's call).

| # | Severity | Where | Problem | Fix |
|---|---|---|---|---|
| N4 | Medium (claims, CI) | .github/workflows/android.yml; README.md; android/README.md; docs/DEMO_RUNBOOK.md; docs/FEATURE_CHECKLIST.md; explain/CameraExplain.kt | CI failed any APK with INTERNET; docs and the demo said Bharosa has no INTERNET permission; CameraExplain said nothing leaves the phone. | CI allows exactly the 19 permissions of a fresh `:app:assembleDebug` (aapt2 dump permissions) and fails on any other, and fails on networking code outside model/CloudEngine.kt (both checks run here, also against a planted CAMERA permission and a planted socket). Docs say "INTERNET only for the labelled cloud AI; on by default; off in Settings; never for the scam check" (README, android/README, PROJECT_HANDBOOK, tools/models/README; dated notes in PLAN, stack.md, WIN_STRATEGY, DEADLINES); the demo shows the Cloud AI switch turned off, then airplane mode; checklist camera and screen-tour rows say what goes to the cloud; CameraExplain KDoc corrected. Commit 647e0b1. **Still open** (other owners): the KDocs and notes at model/GemmaEngine.kt:25, model/PickedModel.kt:13, ui/LanguageCard.kt:28, Voice.kt:31, MainActivity.kt:432 and the step-log note at MainActivity.kt:508 ("Bharosa itself has no internet permission"); core VoiceClaims.NETWORK ("Bharosa network calls: 0", shown with the cloud on); FACTORY rule 2 and the reviewer skill already updated in 36fd056; the deck, slide text and site (not edited here). |
| N5 | Low-medium (size) | app/build.gradle.kts | Release would ship x86_64 and unshrunk dex: 94 MB. | **Partly.** Release builds are arm64-v8a only; debug keeps x86_64 for the emulator. Unsigned release APK 56,436,977 bytes (lib/ 23.31 MB, arm64-v8a only; download size 22.7 MB) against debug 94,370,370 bytes (lib/ 52.95 MB, both ABIs; download 37.8 MB). Commit 8a6ea21. **R8 and resource shrinking left open**: JNA, LiteRT-LM's JNI classes, app.bharosa.model.LiteRtLm and sherpa-onnx need keep rules that only a phone can check (noted in the file). |
| N7 | Low (licences) | THIRD_PARTY_NOTICES.md; composecheck/build.gradle.kts:4-6 | Stale Compose versions; transitive libraries in the APK not listed. | Versions from the APK's META-INF (Compose 1.11.4, material3 1.4.0, lifecycle 2.10.0, navigation 2.9.8, activity-compose 1.10.1); LiteRT-LM pinned 0.21.0; new table of every other library in the APK with version, source and licence (LiteRT 2.5.0 and its three native libraries, Guava 33.5.0-android, Gson 2.14.0, kotlin-reflect 2.4.0, kotlinx-coroutines 1.11.0, kotlinx-serialization-core 1.7.3, annotations, JNA, graphics-path; all Apache-2.0 by POM or AAR LICENSE). Commit 1638351. **Still open**: no Apache-2.0 text or LiteRT NOTICE ships in the app yet; LiteRT's bundled THIRD_PARTY_NOTICE.txt lists Eigen (MPL-2.0), J2ObjC/OpenJDK (GPL-2.0 with Classpath exception) and a "Google Runtime Environment" entry printed with GPL-2.0 text; whether any is in the Android `.so` files is for the reviewer to settle. |

### Earlier open findings, against current code (build/remake ca45487)

Fixed since: **V7**. Commit 816185e re-reads a TextToSpeech's voice list at most once per engine and chosen name
(`relooked`, SpokenVoice.kt:29, :53), so a removed voice no longer costs a Binder call on every line.

Still open, and still right as written. The code each one names has not changed since 18ea0b5 / 39057cf except
where a new line is given:

- O1: ScreenCheck.kt:134-146.
- O2: Session.kt:94, :862-865.
- O3.
- O4: SpeechIn.kt:42.
- O5.
- O6.
- O7: BharosaWidget.kt:42, AskTile.kt:21; both still request code 0 with no action.
- O8: BharosaAccess.kt:414.
- O9: ActivityFeed.kt:39.
- O10: MessageReader.kt:105, :125.
- O11.
- O12: AskTrusted.kt:169-188, SetupRunner.kt:72-80.
- O13: Session.kt:271-274. The SharedText read-aloud branch still never sets `lastText`; only `onShared` (:672) does.
- O14: Session.kt:238. `onIntent` has no callers.
- O15: AppRoot.kt:65. `popUpTo(SETUP)` then navigate to Home leaves Home, Settings, Home.
- O16: BharosaSession.kt:106, :135.
- V5.
- V6: VoiceAdapter.kt:61.
- V8.
- V9: Voice.kt:139.
- V10: VoiceAdapter.kt:65-83.

None of them is wrong. Security O1-O7 in docs/SECURITY_REVIEW_remake.md are also unchanged; the duplicate READ_CONTACTS
in their O6 is fixed (the APK declares it once); the rest of O6 stands.

Hindi and Telugu lines added by this review: none. Code changed by this review: none.

## Main after the merges: over-other-apps (5a3048a) and merges 92586d2, d87d142, 88d74a5

Reviewer: swarm/mreview, 20 Dec, from main 88d74a5. Scope: `git show 5a3048a` (check sheet, trusted reply, task bar,
numbered tour, floating mic, assistant sheet in the paper look), the app merge 92586d2 (build/remake + overlays), the
website merge d87d142, the tidy 88d74a5, `website/` and `api/ai.mjs`. Product rules checked against the code; security
findings are in docs/SECURITY_REVIEW_remake.md (section "Over other apps, after the merge into main").

**Verdict: PASS WITH FIXES.** Four fixes on `swarm/mreview` (not pushed, not merged). Check after the fixes, from
`android/` with the SDK:

```
gradle -q --offline :core:test :app:assembleDebug :app:testDebugUnitTest :app:lintDebug -ProbolectricDir=/home/claude/robolectric-jars
```

Green: `:core:test` 936 tests, 0 failures, 4 skipped (931 before, 5 new); `:app:testDebugUnitTest` 57 tests, 0 failures
(3 new); `:app:lintDebug` 0 errors, 95 warnings, 1 hint (it was **10 errors** on 88d74a5: M1). APK: 19 permissions, the
CI allow-list unchanged. Website: `npm ci && npm run build` green (one >500 kB chunk warning); `node --check api/ai.mjs`
ok. Every Android-side fix is phone-only, untested on a phone: Robolectric and JVM tests only.

### Fixed (swarm/mreview)

| # | Severity | Where | Problem | Fix |
|---|---|---|---|---|
| M1 | High (crash, Android 10) | app/access/PaperPaint.kt `OverWindow.screen` (was :238), StepRunner.kt `screenRect` (was :299) | `WindowManager.maximumWindowMetrics` is API 30, minSdk is 29. `screen()` caught only RuntimeException; on Android 10 the call is a NoSuchMethodError (an Error), so the first check sheet, caption box or task bar shown by the accessibility service takes the service and the app down. StepRunner's copy (older, from before 5a3048a) does the same on every step press or scroll. Lint said so (10 NewApi errors, `:app:lintDebug` red on main). | New `screenBounds(ctx)` (display real size before API 30); the inset reads are version-guarded with the system dimens on Android 10. Robolectric `OverlayViewsTest.window_sizes_work_on_android_10` (sdk 29). Commit 572695f. |
| M2 | High (safety) | core/trusted/TrustedReply.kt `fromAsked`; notify/MessageReader.kt `replyFromAsked` | The trusted person's answer over the app could be faked: a notification from **any** app counted, and one word of the saved name was enough. "Ravi" from Telegram or Instagram, a "Kumar Sir" on WhatsApp, or any app posting a notification titled with the name showed as "Ravi Kumar replied", with a SAFE strip on "safe hai, pay kar do". (Also a contact saved only as "Mom" or "Beta" could never match.) | The ask records the app it opened (`AskRecord.via`: WhatsApp, or the default SMS app); only that app's notifications count; the sender must be the whole saved name (any word order) or the number's last ten digits; WhatsApp "~name" profiles never count; an older record with no `via` matches nothing. JVM tests `TrustedReplyTest.another_sender_or_app_is_not_the_answer` and updated cases. Commit 0591e15. |
| M3 | Medium-high (safety) | app/access/BharosaAccess.kt, PaperPaint.kt `OverWindow.show`, Overlay.kt, MicBubble.kt | Accessibility windows draw over the lock screen. The check sheet (with "Send Ravi this screen?" and its Yes), a trusted person's reply (their words), the task bar with Do it, the guide's caption and the floating mic all stayed up when the phone locked; only the reply checked the lock, and only when it arrived. | Windows refuse to show while locked or dark (`ScreenLock.lockedOrDark`); on screen off the service takes everything down and stops the task, tour, guide and screen check; the mic comes back on unlock or screen on with no lock. Robolectric `no_window_over_a_locked_phone_or_a_dark_screen`. The receiver path is phone-only. Commit 312e566. |
| M4 | Medium (safety, tap-jacking by layout) | app/access/PaperPaint.kt `PaperCardView`; core/overlay/HitAges.kt | Cards change under the finger: the task bar turns Speak into **Do it** in the same place when a step arrives and jumps between the top and bottom; the check sheet turns "Ask Ravi" into "Send Ravi this screen?" with Yes; a sheet rises over an app being tapped. A tap meant for the old button became the yes. | A button that just appeared, moved or changed its words ignores a touch for 500 ms (`HitAges`, screen position included); buttons that stay put keep their age. A screen reader's click is unchanged. JVM `HitAgesTest` (4), Robolectric `a_button_that_just_appeared_under_the_finger_is_not_pressed`. Commit 312e566. |
| M5 | Low | api/ai.mjs | A body that is a string but not JSON threw in `JSON.parse`: an uncaught 500 (function crash log) instead of a 4xx. | Answers 400 "body is not JSON". Checked with a local call (400, 405, 403 as expected). Commit e9f7208. |

### Open (not changed)

| # | Severity | Where | Problem | Suggested fix |
|---|---|---|---|---|
| M6 | Low | core/trusted/TrustedReply.kt | Residual: a SMS from an alphanumeric sender ID spelled exactly like the saved contact name, or two contacts with the same display name, still match. Needs the exact full name and the SMS app the ask opened, within 30 min. | Accept, or for SMS asks require the number (sender digits) only. |
| M7 | Low (UX) | PaperCardView (M4) | The 500 ms settle also applies when a card first appears, so a very quick tap on the assistant sheet's Close or mic right as it opens is ignored once. | Tune on a phone (300 to 500 ms). |
| M8 | Info (merge) | tools/test/maestro/_start.yaml | The app merge 92586d2 kept main's version (language, then 6 Skip/Next, then Start), not build/remake's (first-run intro). The remake's launcher runs the guided setup, so main's looks right, but neither was run here (no emulator); `_start.yaml` still expects "Bharosa network calls: 0", which reads "N (cloud AI on)" with the cloud on. | Run the Maestro flows on a phone or emulator and update the network-calls line. |
| M9 | Info | git history | The reference projects' names appear in old commit messages (for example 7f94292). The tree is clean: `git grep` finds them only in THIRD_PARTY_NOTICES.md. | Leave history as is (rewriting main needs a force push). |

### Merges checked

- **92586d2 (app)**: the tree equals build/remake + remake/overlays (730840b) except `tools/test/maestro/_start.yaml` (M8). No
  conflict markers; manifests, Gradle files and THIRD_PARTY_NOTICES.md as on build/remake.
- **d87d142 (website)**: `website/` and `api/` on main are byte-for-byte the site/remake tree; nothing else changed.
  `website/vercel.json` is as live; no keys in the tree or the built `dist/` (searched for Google, OpenAI, GitHub keys,
  private keys); the Gemini key is read only from `process.env` in `api/ai.mjs`.
- **88d74a5 (tidy)**: only `web-demo-v1/`, `web-demo-v2/` and README lines removed; nothing in code or workflows points at
  them (two historical rows in docs/TEST_REPORT.md and docs/FEATURE_CHECKLIST.md mention them as old copies).
- **Reference names**: `git grep -i` for the four reference projects' names and owners over the tree finds only
  THIRD_PARTY_NOTICES.md.
