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
| O7 | Low | entry/BharosaWidget.kt:43, ui/AskTile.kt:21 | The widget's mic and the tile's (API 34+) PendingIntents are equal by `filterEquals` (same component, request code 0, no action); FLAG_UPDATE_CURRENT makes one overwrite the other's extras, so the readout's "from" can say tile for a widget tap. Nothing else differs. | Give each its own action (as `Entry.task` does). |
| O8 | Low | access/BharosaAccess.kt:414 | When the app to check can't be launched, the service presses Back on Bharosa. On Android 10 and 11, Back on the root activity finishes it: Session is destroyed (model closed) and the verdict is dropped (`act.isDestroyed`), then `backToBharosa` makes a new screen. | Don't press Back while Bharosa is in front: when there is no launch intent, check the words remembered at the mic tap (`runWords`). |
| O9 | Low | ui/ActivityFeed.kt:39 | Each refresh starts its own thread; two refreshes can finish out of order and the older list replaces the newer one. | One single-thread executor, or drop results older than the last asked for. |
| O10 | Low | notify/MessageReader.kt:98, 116 | If TextToSpeech fails to start, it is never tried again (messages are dropped until the service rebinds); if one `speak` fails, the queue waits for the next notification. | Null `tts` on a failed init; call `pump()` after a failed speak. |
| O11 | Low | embed/EmbedEngine.kt (rung used from Flow.heard) | The embedding rung runs ONNX inference inside `Flow.heard`, on the main thread. Off today (ONNX Runtime is compileOnly). | Run the ladder off the main thread before it ships. |
| O12 | Low | trusted/AskTrusted.kt:167; setup/SetupRunner.kt:75 | Up to 8 MB written to MediaStore on the main thread when asking with a photo; DownloadManager queried on the main thread every second during setup. Short jank only. | Move to a worker thread when convenient. |
| O13 | Low | ui2/app/Session.kt:259 | A text shared to "Read aloud with Bharosa" is not kept as `lastText`, so "read this" afterwards reads the screen instead (the old screen keeps it). | Set `lastText` in the SharedText branch. |
| O14 | Low | ui2/app/Session.kt:227 `onIntent` | Dead code (the screen uses `handle`); it reads `MainActivity.EXTRA_LISTEN` without the token rules of Entry.read. | Delete it. |
| O15 | Low | ui2/app/Session.kt:942 + AppRoot | Setup run again from Settings then finished: back stack becomes Home, Settings, Home, so Back from Home goes to Settings. | Navigate to Home with `popUpTo(Routes.HOME) { inclusive = false }` when leaving setup. |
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
