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
