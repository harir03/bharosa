# Bharosa test report

## Tester round 6 (2026-12-20): first run with the Android SDK, `remake/stest` on `build/remake` `ca45487`

Scope: until today the cloud computer had no Android SDK, so the app was only compile-checked (`:appcheck`, `:composecheck`) and the Robolectric tests in `android/app/src/test` had never run. `ca45487` made `:app:assembleDebug` pass. This round runs `:core:test` and, for the first time, `:app:testDebugUnitTest`, and adds Robolectric tests for app code that had none. No device, no emulator (no KVM): nothing here ran on a phone, and Robolectric's shadows are not a phone.

**Commands** (from `android/`, `ANDROID_HOME` = SDK with platform 36 and build-tools 36): `./gradlew --no-daemon --max-workers=2 :core:test`, then `./gradlew --no-daemon --max-workers=2 :app:testDebugUnitTest --continue`. Robolectric 4.18.1 on its Android 15 (sdk 35) and Android 10 (sdk 29) jars.

Network: Robolectric's `nativeruntime-dist-compat` and `android-all-instrumented` jars are on Maven Central, which redirects them to `gcp.mirrors.maven.org`; the proxy refused that host (403) on the first try, so `:app:testDebugUnitTest` failed before any test. The environment's allowed hosts now include `gcp.mirrors.maven.org` (approved 20 Dec), after which the jars downloaded.

### Results

| Suite | Before this round | After |
|---|---|---|
| `:core:test` (JVM) | 878 tests, 0 failures, 4 skipped (134 classes), never changed this round | same: 878 / 0 / 4 skipped |
| `:app:testDebugUnitTest` (Robolectric), first run | 16 tests, **1 failure** (5 classes) | **36 tests, 0 failures** (9 classes) |

The 4 skipped core tests are the product questions already listed (round 5: postal PIN codes, unsaved numbers; VoiceChoiceEdgeTest: 2).

Per class, Robolectric:

| Class | Tests | Failures | Note |
|---|---|---|---|
| ServicesTest | 1 | 0 | existing |
| recipes.IntentsTest | 4 | 0 | existing |
| recipes.SoundRecipeTest | 3 | 0 | existing |
| ui.UiTest | 5 | 0 | existing; 1 failed before the test-side fix below |
| voice.VoicesTest | 3 | 0 | existing |
| setup.PermissionPagesTest | 8 | 0 | new |
| setup.PermissionPagesAndroid10Test | 1 | 0 | new, sdk 29 |
| EntryTest | 7 | 0 | new |
| trusted.StoresTest | 4 | 0 | new |

**Pass rate** (`tests/requests.csv`, printed by `RequestsCsvTest` in `:core:test`, keyword rung through `pickAll`): en 54/55, hi 63/63, te 63/63, **overall 180/181 = 99.4%**. The one miss is still en-20 ("I am not getting any sound when my daughter phones me", expected CALLS_SILENT, got nothing). Same caveats as before: every row was written by Claude, not elders; Hindi and Telugu need a native check.

### Failure in the first run

`UiTest.typedRequestRunsTheFlowAndWritesTheLog` (UiTest.kt:94): the Yes row was GONE (`expected:<0> but was:<8>`) after typing "torch" and Go. Cause: cloud AI is on by default since 20 Dec (`CloudEngine.enabled` defaults to true), so the old screen picked the cloud engine; `hear()` posted the sentence to the cloud endpoint and showed "One moment…" for up to 12 s (`CloudAi.WAIT_MS`), and the test looked for the Yes before any reply. The proxy log of that run shows the refused connection to the endpoint's host. The test predates the cloud default. **Fixed in the test**: `UiTest.clean()` turns cloud AI off (`CloudEngine.setEnabled(app, false)`), so the test checks the on-phone flow and makes no network call. Main code unchanged.

### Main-code bug for the fixer (not changed here)

| # | Where | What | Evidence | Suggested fix |
|---|---|---|---|---|
| S6-1 | core/src/main/kotlin/app/bharosa/core/flow/Readout.kt:44 (`append(VoiceClaims.NETWORK)`), called from app/src/main/java/app/bharosa/MainActivity.kt:696; core/.../Contracts.kt:45 and core/.../flow/Meter.kt:43 | The old screen's header always says "Bharosa network calls: 0", and every step-log line has `"cloudCalls":0`, even with cloud AI on (the default) and the sentence posted to Gemini. Readout.kt:30 and Contracts.kt:36 still say the app has no INTERNET permission; it has (AndroidManifest.xml:17, merged debug manifest line 27). The Compose screen counts its cloud requests (ui2/app/Session.kt `netCalls`), so this is the old screen (the launcher of the no-SDK APK) and the log. | The first-run UiTest screen showed "Bharosa network calls: 0" next to "Cloud AI ON: model requests go over the internet to Gemini"; the step log's INFO line had `"cloudCalls":0`. | Give `Readout.header` the count of Bharosa's own requests (as Session does) and write it into `Step.cloudCalls`/the meter line; say "network calls: N (cloud AI)" when cloud AI is on; fix the two comments. `ReadoutMeterTest.headerAlwaysSaysZeroBharosaNetworkCalls` and `StepJsonEdgeTest.cloudCallsIsAlwaysZero` would need to change with it. |

Feature checklist: 'No INTERNET permission' and '0 cloud calls' moved from built + tested here to not built (docs/FEATURE_CHECKLIST.md).

### New Robolectric tests (only tests)

- **PermissionPagesTest** (setup/PhoneProbe.kt, touched in `ca45487`): the accessibility step opens `ACTION_ACCESSIBILITY_SETTINGS`, never the system-only details page, with `:settings:fragment_args_key` = `app.bharosa/app.bharosa.access.BharosaAccess` and the same key inside the `:settings:show_fragment_args` bundle; without details, and as the fallback, the plain list with no extras. Every Settings-page step's page and data URI; dialog steps have no page and fall back to App info; battery's fallback order. MessageReader is found as the notification listener and its own detail page is opened with its component. Nothing read as granted on a fresh install; each grant read from its own place (runtime permissions, DND policy access, overlay, battery, the enabled-services list); another package whose name starts with `app.bharosa` is not Bharosa's service. `PermissionPages.open` returns null when nothing resolves and otherwise the first page that opens.
- **PermissionPagesAndroid10Test** (sdk 29, minSdk): no notifications step, and the listener page is the list (the detail page is Android 11+).
- **EntryTest** (Entry.kt): the Gradle build opens the Compose screen; words and screen from the assistant sheet come back only with the process token, a forged intent's words and screen are dropped and its "assistant" is not believed; shortcut ids and actions; blank and 2000-character words (cut to 500); `clear()` takes every extra off; a private or OTP screen is never pictured; the saved language, else English.
- **StoresTest**: TrustedStore keeps people and their order across instances; ContactPick turns a picked row into a person (relation from the name, SMS when WhatsApp is not installed, the number as the name when there is none, null for no digits or no row); FamilyBook cleans numbers and looks them up in any case; calls only open the dialer (`ACTION_DIAL`), the timer carries its length.

Robolectric limits met: it answers `Settings.System.canWrite` with true and has no switch for it, so WRITE_SETTINGS is not checked; whether Settings honours the highlight extras is phone-only.

### Not run here

Maestro flows (no device, no KVM for an emulator); `:app:lint`; the demo site (not in scope this round). `:appcheck` and `:composecheck` were not re-run (no main code changed).

## 20 Dec APK (`remake/apktest` on `build/remake` `ca45487`), first real-SDK test pass

Android SDK 36 / build-tools 36.0.0 present, no emulator (no KVM). Everything below was run here; nothing ran on a phone.

### Commands and results
- `gradle :core:test :app:assembleDebug :app:testDebugUnitTest -ProbolectricDir=<dir>`: passes. core 878 tests (4 skipped), app Robolectric 22 tests, 0 failures.
- `-ProbolectricDir` (new, test-only, in `app/build.gradle.kts`): this machine's proxy refuses the redirect Maven Central uses for its large files, so the instrumented `android-all` jar and `nativeruntime-dist-compat` cannot be downloaded. With the property, Robolectric runs offline from a folder holding `android-all-16-robolectric-13921718-2.jar` (already in the Gradle cache), instruments it itself, uses legacy SQLite, and the native-runtime jar is left off the test classpath. Without the property (a laptop with normal internet) nothing changes. `:app:lintDebug` also resolves the test classpath, so it needs the same property here.
- `:app:lintDebug`: 6 errors before, **0 errors** after; 88 warnings and 1 hint remain (list below).

### Robolectric: first run ever of app/src/test
- 16 existing tests: 15 passed at once. `UiTest.typedRequestRunsTheFlowAndWritesTheLog` failed: cloud AI is on by default since 20 Dec, so the typed "torch" request went to the cloud engine (and tried the network) instead of the keyword path, and the yes row never showed. **Outdated test**, updated to the intended behaviour: the UI tests turn cloud AI off in `@Before`, as the model screen would, and no unit test uses the internet.
- All tests moved from `sdk = [35]` to `[36]` (the target SDK, and the only runtime available offline here).
- New `SmokeTest` (6 tests, all pass): ComposeMainActivity reaches RESUMED on first run and after it, with a side-key ASSIST intent and with shared text; MainActivity resumes; BharosaAccess and MessageReader services create and destroy without a crash. Robolectric has no TTS engine, mic or system binding, so this proves start-up only.

### Lint errors fixed (main code)
| Where | Problem | Fix |
|---|---|---|
| access/FieldWriter.kt | `ACTION_IME_ENTER` is API 30; minSdk is 29, so on Android 10 a search-box fill would crash with NoSuchFieldError (**real bug**) | press it only on API 30+; on Android 10 the text is filled and the person presses search |
| voice/SherpaSpeechIn.kt | AudioRecord opened without a permission check | check RECORD_AUDIO first; the caller already logs and answers "nothing recorded" |
| src/compose/AndroidManifest.xml | overlay's MainActivity element had no `exported` (merged value was already true) | states `android:exported="true"` |
| ui2/app/ComposeMainActivity.kt | RestrictedApi on `super.dispatchKeyEvent` (androidx.core marks it library-internal) | false alarm for an override; suppressed with a note |

### Lint warnings left (not fixed, judged harmless or by design)
UseKtx 42, DrawAllocation 8 (overlay/bubble/sheet `onDraw`; small objects, worth tidying), GradleDependency 7 (newer androidx needs compileSdk 37 / AGP 9.1, see build file), Recycle 6 (all are Kotlin `?.use {}` or a started animator; lint false alarms), ObsoleteSdkInt 6, UnusedAttribute 4 (widget and accessibility attributes for API 30/31, ignored on 29), DiscouragedApi 3 + LockedOrientationActivity 2 (portrait lock is deliberate; `getIdentifier` in the widget), UnusedResources 2 (colors `blueprint`, `cyan`), SelectedPhotoAccess 1 (Android 14 partial photo access not handled; READ_MEDIA_VIDEO only counts old videos), DataExtractionRules 1 (allowBackup is false, so moot), BatteryLife 1 (REQUEST_IGNORE_BATTERY_OPTIMIZATIONS: a Play Store policy question, fine for a sideloaded APK), ExifInterface 1, ApplySharedPref 1, WrongCommentType 1 (vendored speech code), UseCompoundDrawables 1, ModifierParameter 1, AutoboxingStateCreation 1.
Lint cannot read the LiteRT-LM classes (Java 25 class files, "Unsupported class file major version 69"); it skips them, not an error.

### APK audit (`app-debug.apk`, 94.3 MB, debug-signed)
- `aapt2 dump badging`: package app.bharosa 0.1-round2, **minSdk 29, targetSdk 36**, exactly **one launcher**: `app.bharosa.ui2.app.ComposeMainActivity`.
- Merged manifest: ASSIST, VOICE_COMMAND and both SEND filters (text/plain, image/*) are on ComposeMainActivity; the ReadAloud alias targets it; MainActivity is exported with no filters (reachable by name only; its extras need Bharosa's token).
- Every activity, alias target, service, receiver and provider (11) has its class in the dex (dexdump over 28 dex files, 22,340 classes), as do the voice-interaction session and recognition services named in `voice_interaction_service.xml` and the three androidx startup initializers.
- Exported components and their guards: MessageReader BIND_NOTIFICATION_LISTENER_SERVICE, AskTile BIND_QUICK_SETTINGS_TILE, BharosaAssist and BharosaSessionService BIND_VOICE_INTERACTION, BharosaAccess BIND_ACCESSIBILITY_SERVICE, profile receiver DUMP. Without a permission: the widget receiver (only the protected APPWIDGET_UPDATE broadcast) and BharosaRecognition (a RecognitionService must be open to other apps; it only forwards to the phone's own recognizer, and Android checks the caller's RECORD_AUDIO).
- Permissions: 18 declared plus androidx's own DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION; INTERNET is present (cloud AI, labelled).
- Fonts: Geist regular, medium, semibold and mono in res/font; licence texts in assets/licences. Lucide: all 32 icons the UI names (looked up by name) exist; the library ships all 3,330 drawables (0.8 MB).
- Size (compressed): dex 39.2 MB (debug, not minified: Compose about 10k classes, Kotlin 4.6k, Bharosa 1.5k), lib/x86_64 29.6 MB, lib/arm64-v8a 23.3 MB, Lucide 0.8 MB, resources 0.7 MB, fonts 0.25 MB. Native libraries are LiteRT-LM (`liblitertlm_jni`, `libLiteRt`, `libLiteRtClGlAccelerator`, `liblitert_jni`), JNA `libjnidispatch` and androidx graphics path. **x86_64 is only for the emulator**: dropping it from a phone build saves about 30 MB; R8 with resource shrinking would cut most of the dex and unused Lucide drawables. No sherpa-onnx `.so` is in this APK (they come from the git-ignored models fetch), so on-phone sherpa speech reports "not available" in this build.

### Open (not fixed here)
- `:app:testDebugUnitTest` without `-ProbolectricDir` cannot download two large jars on this machine (proxy); on a normal laptop it should work as before.
- Phone-only and untested: everything the smoke test cannot reach (TTS, mic, accessibility actions, notification reading, assistant sheet, widget, tile).

## Tester round 5 (2026-12-20), `remake/ttest` on `build/remake` `ba8854e`

Scope: everything added since `edefbba` (the new fixes and tasks, trusted people, read aloud, the reader, side key / headset / shortcuts, onboarding plan and downloads, the screen check, core/ui). Run on the cloud computer: no device, no Android SDK, Google's Maven blocked. Nothing here ran on a phone.

**Command** (from `android/`): `/opt/gradle/bin/gradle -q --rerun-tasks :core:test :appcheck:compileKotlin :composecheck:compileKotlin`, then `:composecheck:previews` (18 preview renders). Exit 0.

**Result: 816 tests, 0 failures, 2 skipped (128 classes).** Before this round: 775 tests, 0 failures, 0 skipped (124 classes). The 41 new tests are in `core/src/test/.../qa/Round5*Test.kt`. The 2 skipped are product decisions (below), not bugs.

`tests/requests.csv` now has 181 rows (was 160) and is checked with `pickAll`, the path the app's Flow uses (it used `pick` for single requests, which hid bug R5-1): en 54/55, hi 63/63, te 63/63, overall 180/181 = 99.4% (the miss is still en-20). Every recipe added since `edefbba` has an English, Hindi (script and Roman) and Telugu (script and Roman) row. Rows were written by the tester, not native speakers: needs a native check.

### Bugs found and fixed (each has a test that failed before the fix)

| # | Bug | Fix | Test |
|---|---|---|---|
| R5-1 | Every reminder ("remind me to pay the bill at 5", "yaad dilana", "గుర్తు చేయి") gave two requests through `pickAll`: a REMINDER and a plain SET_ALARM, so two clocks would be set (each after its own yes). | `MoreWords.sameRequest`, a one-line hook in `Matcher.readClauses`: REMINDER and SET_ALARM in one clause are one request. | `Round5MatcherEdgeTest.aReminderIsOneRequestNotAnAlarmToo`, `RequestsCsvTest` |
| R5-2 | "Remind me at 12 pm to take my bag", "set a reminder at 4 pm for gas booking" lost what to remind of and became a bare alarm. | `reminderWhat` reads the words after "to/for/about" when the time comes first. | `reminderWhatAfterTheTime` |
| R5-3 | Timer lengths: "2 and a half minutes" gave 30 seconds, "one and a half hours" 30 minutes, "1 hour and a half" 1 hour; "dedh ghanta" gave no length. | `timerSeconds` counts the whole number before "and a half", a half after the unit, and dedh/dhai/okatinnara/rendunnara. | `timerHalvesAndBoundaries` |
| R5-4 | "Don't call my son", "never call my son" started the ringer fix (CALLS_SILENT) instead of being refused; "phone mat karo", "call cheyyaku" were not refused. | Negation words may lead or follow the call word (`callLead`, `callVerbs`); "call" and "dial" are action verbs for "don't"/"never" (Matcher.actionVerbs, additive). | `dontCallIsARefusalNotTheRingerFix` |
| R5-5 | "Don't open WhatsApp", "WhatsApp mat kholo" started the WhatsApp notification fix. | Negation words are allowed beside "open <app>", so OPEN_APP is found and then refused. | `dontOpenAnAppIsARefusalNotTheNotificationFix` |
| R5-6 | Telugu stems that change before -ki: "మా కూతురికి ఫోన్ చేయి" called a contact named "కూతురి"; same for తమ్ముడికి, మనవడికి, kuthuriki. | Stems added to the relation words. | `relationWordsInEveryForm` |
| R5-7 | Trusted people: Roman Telugu endings ("ammayiki pampu", "kodukuki adugu", "kuthurini"), కూతురికి and English plurals named no relation, so the draft went to the first person on the list (or the sentence was not an ask at all). | `Relation.inText` takes those endings; stems added. | `Round5TrustedReadTest.relationWordsWithEndings`, `theRightPersonIsPickedNotTheFirst` |
| R5-8 | "Don't ask my son", "beta se mat poocho", "adagaku" opened a WhatsApp draft; "don't read this" read the screen aloud. | New `core/match/Negation.saysDont`, used by `TrustedAsk.isAsk` and `ReadWords.isReadAsk`. | `aNegatedAskPreparesNothing`, `aNegatedReadAskReadsNothing` |
| R5-9 | Codes passed on to family or read aloud: a code that ends a sentence ("Your OTP is 482913."), codes in Devanagari or Telugu digits, and codes split by a space or dash ("123-456", "12 34 56"; "G-482913" when read aloud) were not hidden; a bare code in Indic digits was read aloud. | One code pattern (`\p{Nd}`, a full stop after the code allowed, split codes) in `TrustedMessage.quote` and `ReadAloud.hideCodes`/`isCodeOrPassword`. | `codesInEveryScriptAndShapeAreHiddenInTheMessageToFamily`, `...NeverReadAloud` |
| R5-10 | Side-key path: a screen showing an OTP, PIN or card label (but no password box) kept its screenshot for the model, unlike the accessibility path (Guard) and against the screen check's own rule. | `ScreenRead.pictureOk` (false when Guard sees such a label); `Entry.keepScreen` drops the picture. The words are still checked for a scam. | `aScreenShowingAnOtpIsCheckedForAScamButNeverPictured` |
| R5-11 | Downloads: a slow Gemma download that was still moving was failed as "took too long" after 3 hours from its start. | `SetupItems.progress` restarts the time limit when the download moves forward (SetupRunner passes the time). | `aDownloadStillMovingIsNotTimedOut` |

### Open product decisions (tests kept with `@Ignore` and the reason)

- **Postal PIN codes and parcel numbers** in a WhatsApp/SMS message ("Come to 500032 Hyderabad") have the shape of a one-time code, so read-aloud skips the whole message. Safe default. `aPostalPinCodeMessageIsRead`.
- **Unsaved numbers**: a message whose sender shows as "+91 98765 43210" is skipped by read-aloud (the digits look like a code, reason CODE_OR_PASSWORD). Safe default, wrong reason. `aMessageFromAnUnsavedNumberIsRead`.

Also noted, not changed: "screen ruk gayi" (stopped) contains the "still" word "ruk", so ROTATE_STUCK reads it as "keep the screen still"; the plan is read back before any change. A Gemma download that does time out keeps running in Android's DownloadManager and "Try again" starts a second one (app code, phone-only). "Set a timer for 5 minutes, stop asking me" gives nothing, because "stop" is the timer's opposite word anywhere in the sentence.

### Checked and found sound

Onboarding with grants out of order (passed over without a word, Back skips granted steps, a grant while on the intro moves on without bringing Bharosa back), setup retry and late finishes, the step log with empty, cut-off, non-JSON and wrong-type lines and Telugu/emoji text, stop words inside real requests, "no" inside a yes, hold to talk, the trusted list's JSON and same-number rule, 12 am / 12 pm / midnight reminders, 0 and 25-hour timers, PIN codes, years and bare numbers in requests, mixed-script messages with links.

### Per-class counts (this run)

| Class | Tests | Failures | Skipped |
|---|---|---|---|
| CompoundTest | 12 | 0 | 0 |
| ConfirmAskBackTest | 4 | 0 | 0 |
| ConfirmNegationTest | 6 | 0 | 0 |
| ConfirmPlainYesTest | 2 | 0 | 0 |
| ConfirmStaysStrictTest | 1 | 0 | 0 |
| ConfirmTest | 3 | 0 | 0 |
| ConfirmWhitelistTest | 5 | 0 | 0 |
| DaySlotsTest | 1 | 0 | 0 |
| LadderTest | 9 | 0 | 0 |
| MakeCallTest | 2 | 0 | 0 |
| MatcherTest | 7 | 0 | 0 |
| MoreWordsTest | 9 | 0 | 0 |
| PartOfDayTest | 5 | 0 | 0 |
| RefusalTest | 7 | 0 | 0 |
| RequestsCsvTest | 2 | 0 | 0 |
| Round4RefusalTest | 8 | 0 | 0 |
| SlotsTest | 6 | 0 | 0 |
| StepTest | 1 | 0 | 0 |
| TimeAndDaySlotsTest | 3 | 0 | 0 |
| access.AppNotifTapTest | 2 | 0 | 0 |
| access.BubbleTest | 3 | 0 | 0 |
| access.CursorIdleTest | 3 | 0 | 0 |
| access.CursorPathTest | 11 | 0 | 0 |
| access.FinderLooseTest | 4 | 0 | 0 |
| access.FinderTest | 8 | 0 | 0 |
| access.GuardTest | 8 | 0 | 0 |
| access.GuideJobTest | 10 | 0 | 0 |
| access.InkMarksTest | 3 | 0 | 0 |
| access.MarkShapesTest | 3 | 0 | 0 |
| access.TapJobTest | 9 | 0 | 0 |
| check.AiCheckTest | 4 | 0 | 0 |
| check.ScamCheckTest | 6 | 0 | 0 |
| check.ScreenVerdictTest | 7 | 0 | 0 |
| drive.StepPageTest | 4 | 0 | 0 |
| drive.StepPlannerTest | 10 | 0 | 0 |
| embed.EmbeddingTest | 8 | 0 | 0 |
| embed.WordPieceTest | 3 | 0 | 0 |
| entry.AssistScreenTest | 6 | 0 | 0 |
| entry.HeadsetKeysTest | 4 | 0 | 0 |
| entry.HeadsetRouteTest | 4 | 0 | 0 |
| entry.RecognizerPickTest | 5 | 0 | 0 |
| entry.ScreenAiTest | 2 | 0 | 0 |
| entry.ShortcutTest | 3 | 0 | 0 |
| entry.ShotPromptTest | 1 | 0 | 0 |
| entry.VoiceBarsTest | 5 | 0 | 0 |
| entry.VoiceLevelTest | 3 | 0 | 0 |
| explain.CameraPromptTest | 1 | 0 | 0 |
| explain.ExplainTourTest | 9 | 0 | 0 |
| explain.ExplainWordsTest | 3 | 0 | 0 |
| fix.AppBatteryTest | 6 | 0 | 0 |
| fix.AppNotifTest | 9 | 0 | 0 |
| fix.DisplayTest | 4 | 0 | 0 |
| fix.DoPlansTest | 24 | 0 | 0 |
| fix.FollowUpTest | 6 | 0 | 0 |
| fix.NetworkTest | 11 | 0 | 0 |
| fix.NewFixesTest | 14 | 0 | 0 |
| fix.NewTasksTest | 8 | 0 | 0 |
| fix.SoundTest | 13 | 0 | 0 |
| fix.StorageTest | 10 | 0 | 0 |
| flow.ActivityLogTest | 8 | 0 | 0 |
| flow.ActivityLogWordsTest | 3 | 0 | 0 |
| flow.AskTimeTest | 23 | 0 | 0 |
| flow.BigButtonsTest | 2 | 0 | 0 |
| flow.CompoundFlowTest | 8 | 0 | 0 |
| flow.FlowStopTest | 3 | 0 | 0 |
| flow.FlowTest | 24 | 0 | 0 |
| flow.FollowUpFlowTest | 11 | 0 | 0 |
| flow.FreeAnswerTest | 7 | 0 | 0 |
| flow.LadderInFlowTest | 4 | 0 | 0 |
| flow.ManifestTest | 4 | 0 | 0 |
| flow.OnboardingTest | 9 | 0 | 0 |
| flow.RamReadoutTest | 2 | 0 | 0 |
| flow.ReadoutMeterTest | 6 | 0 | 0 |
| flow.RefusedWiringTest | 3 | 0 | 0 |
| flow.SpokenUndoTest | 11 | 0 | 0 |
| flow.TypedInputTest | 4 | 0 | 0 |
| flow.UndoFlowTest | 10 | 0 | 0 |
| flow.VerifyPolicyTest | 2 | 0 | 0 |
| flow.VerifyTimingTest | 5 | 0 | 0 |
| flow.VoiceClaimsTest | 7 | 0 | 0 |
| model.CloudAiTest | 3 | 0 | 0 |
| model.GemmaTest | 8 | 0 | 0 |
| model.LiteRtTest | 8 | 0 | 0 |
| model.TokenRateTest | 4 | 0 | 0 |
| notify.ReadAloudTest | 11 | 0 | 0 |
| qa.AlarmTimeEdgeTest | 7 | 0 | 0 |
| qa.ButtonsAndRiskTest | 7 | 0 | 0 |
| qa.CalendarDayEdgeTest | 7 | 0 | 0 |
| qa.CompoundEdgeTest | 8 | 0 | 0 |
| qa.ConfirmEdgeTest | 8 | 0 | 0 |
| qa.EmptyAndMixedTextTest | 8 | 0 | 0 |
| qa.MaestroFlowTextTest | 5 | 0 | 0 |
| qa.NoActionWithoutYesTest | 5 | 0 | 0 |
| qa.Round3CompoundTest | 9 | 0 | 0 |
| qa.Round3ConfirmTest | 8 | 0 | 0 |
| qa.Round3DayTest | 7 | 0 | 0 |
| qa.Round3TimeTest | 11 | 0 | 0 |
| qa.Round3TypedInputTest | 5 | 0 | 0 |
| qa.Round3UndoTest | 11 | 0 | 0 |
| qa.Round5ConfirmTest | 2 | 0 | 0 |
| qa.Round5MatcherEdgeTest | 15 | 0 | 0 |
| qa.Round5SetupScreenLogTest | 14 | 0 | 0 |
| qa.Round5TrustedReadTest | 10 | 0 | 2 |
| qa.StepJsonEdgeTest | 4 | 0 | 0 |
| read.ChunkerTest | 3 | 0 | 0 |
| read.ReadWordsTest | 1 | 0 | 0 |
| read.ReaderStateTest | 7 | 0 | 0 |
| setup.OnboardingGuideWaitsForThePageTest | 2 | 0 | 0 |
| setup.OnboardingPlanTest | 16 | 0 | 0 |
| setup.PermissionGuidesTest | 11 | 0 | 0 |
| setup.SetupItemsTest | 8 | 0 | 0 |
| trusted.TrustedTest | 11 | 0 | 0 |
| ui.AskFactsTest | 1 | 0 | 0 |
| ui.CheckVerdictTest | 3 | 0 | 0 |
| ui.ComposeWiringTest | 3 | 0 | 0 |
| ui.EntryRoutingTest | 4 | 0 | 0 |
| ui.HomeStatusTest | 4 | 0 | 0 |
| ui.ScreenVerdictSheetTest | 3 | 0 | 0 |
| ui.ScreenWordsTest | 3 | 0 | 0 |
| ui.TaskDetailsTest | 3 | 0 | 0 |
| ui.TrustedAskTest | 2 | 0 | 0 |
| voice.EarconTest | 2 | 0 | 0 |
| voice.HoldToTalkTest | 7 | 0 | 0 |
| voice.LanguagePackTest | 2 | 0 | 0 |
| voice.ListeningTest | 8 | 0 | 0 |
| voice.ModelLayoutTest | 13 | 0 | 0 |
| voice.StopWordsTest | 3 | 0 | 0 |
| voice.VoiceHelpTest | 5 | 0 | 0 |



> **Overseer update, 2026-12-18:** `:core:test` gives **534 tests, 0 skipped, 0 failures** (at commit time; 409 after the accessibility work) on `build/prototype-1` (27 for the accessibility tap rules in `core/access`, 10 for phone full in `StorageTest`, 17 for asking only what is missing in `FollowUpTest` and `FollowUpFlowTest`, 6 for late messages in `AppBatteryTest`, 5 for the floating mic and RAM line, 3 for the calendar read-back, 8 for checking the Gemma model's answer in `GemmaTest`, 10 for guided mode in `GuideJobTest`, 4 for the slow mobile network in `NetworkTest`, 5 for voice problems in `VoiceHelpTest`, 14 for doing a task in another app step by step in `StepPlannerTest` and `StepPageTest`, 11 for the gliding pointer in `CursorPathTest`, 9 for the onboarding in `OnboardingTest`, 2 for language packs in `LanguagePackTest`, 13 for explaining the screen and the camera in `ExplainTest`, 8 for the native Gemma engine's messages and model file in `LiteRtTest`), and `:appcheck:compileKotlin` passes against android-all 16 (API 36) with the accessibility service, the side key, the Quick Settings tile and the phone-full recipe and the Gemma 4 E2B engine (compiled against stand-ins for LiteRT-LM, which is on Google's blocked Maven) and the redesigned home and first-run screens (ui/Kit.kt, docs/UI_REDESIGN.md) in. The cloud APK leaves the Gemma engine out and picks with keywords. A debug APK was built with `tools/apk-nosdk/build.sh` (dx and Ubuntu's aapt2, signed, no INTERNET permission); it has not been installed or run anywhere.
>
> **Overseer update, 2026-12-17 (after this report):** the matcher and app builders fixed all 13 round-3 bugs and the reviewer's B6 to B10 (docs/REVIEW_candidate-1c.md, -1d.md: PASS WITH FIXES). Every recipe now waits for a yes, and a yes is a whitelist. On `build/prototype-1` at the commit that carries this note, `:core:test` gives **382 tests, 0 skipped, 0 failures**, and `tests/requests.csv` gives 91/92 (98.9%; the miss is en-20). The bug list below is the record of what this round found, not what is open now.


Tester, round 3, run on the cloud computer on **2026-12-17**, branch `worker/tester` at `candidate/1` = `01b4722` plus the tester's round-3 commits (tests and Maestro flows only; no main code changed). Nothing here ran on a phone. Round 2 (`8c4303b`, 196 tests, 7 bugs) is in git history at `22380f5`.

## What this environment can and cannot run

- **Can:** the pure-Kotlin module `:core` with its JUnit tests, and `:appcheck`, which compiles the app's Kotlin sources against the Robolectric android-all jar (a compile check only).
- **Cannot:** there is no Android SDK, and Google's Maven (`dl.google.com`) is refused by the network here (403 again in this run). So there is **no APK, no emulator, no Robolectric run** (the tests in `android/app/src/test/` did not run), **no Maestro run**, no merged manifest and no `aapt` check.

## Command

```
cd android
PATH=/opt/gradle/bin:$PATH gradle --no-daemon -q --rerun-tasks :core:test :appcheck:compileKotlin
```

Gradle printed `No Android SDK found: building :core and :appcheck (compile check, not an APK)`. Exit code 0; `:appcheck:compileKotlin` passed.

## Result: 324 tests, 0 failures, 0 errors, 14 skipped

Counts from `android/core/build/test-results/test/*.xml`. On `01b4722` before the tester's round-3 tests the same command gave 271 tests, 0 failures, 0 skipped. The 14 skipped are the tester's round-3 `@Ignore("BUG: ...")` tests; each one failed when run with its `@Ignore` removed (checked in this run). 105 tests are under `app.bharosa.core.qa` (the tester's).

| Class | Tests | Failures | Errors | Skipped |
|---|---|---|---|---|
| app.bharosa.core.CompoundTest | 12 | 0 | 0 | 0 |
| app.bharosa.core.ConfirmNegationTest | 6 | 0 | 0 | 0 |
| app.bharosa.core.ConfirmStaysStrictTest | 1 | 0 | 0 | 0 |
| app.bharosa.core.ConfirmTest | 3 | 0 | 0 | 0 |
| app.bharosa.core.DaySlotsTest | 1 | 0 | 0 | 0 |
| app.bharosa.core.LadderTest | 9 | 0 | 0 | 0 |
| app.bharosa.core.MakeCallTest | 2 | 0 | 0 | 0 |
| app.bharosa.core.MatcherTest | 7 | 0 | 0 | 0 |
| app.bharosa.core.PartOfDayTest | 5 | 0 | 0 | 0 |
| app.bharosa.core.RequestsCsvTest | 2 | 0 | 0 | 0 |
| app.bharosa.core.SlotsTest | 6 | 0 | 0 | 0 |
| app.bharosa.core.StepTest | 1 | 0 | 0 | 0 |
| app.bharosa.core.TimeAndDaySlotsTest | 3 | 0 | 0 | 0 |
| app.bharosa.core.fix.AppNotifTest | 9 | 0 | 0 | 0 |
| app.bharosa.core.fix.DisplayTest | 4 | 0 | 0 | 0 |
| app.bharosa.core.fix.DoPlansTest | 20 | 0 | 0 | 0 |
| app.bharosa.core.fix.NetworkTest | 7 | 0 | 0 | 0 |
| app.bharosa.core.fix.SoundTest | 13 | 0 | 0 | 0 |
| app.bharosa.core.flow.BigButtonsTest | 2 | 0 | 0 | 0 |
| app.bharosa.core.flow.CompoundFlowTest | 8 | 0 | 0 | 0 |
| app.bharosa.core.flow.FlowTest | 24 | 0 | 0 | 0 |
| app.bharosa.core.flow.LadderInFlowTest | 4 | 0 | 0 | 0 |
| app.bharosa.core.flow.ManifestTest | 4 | 0 | 0 | 0 |
| app.bharosa.core.flow.ReadoutMeterTest | 6 | 0 | 0 | 0 |
| app.bharosa.core.flow.SpokenUndoTest | 11 | 0 | 0 | 0 |
| app.bharosa.core.flow.TypedInputTest | 4 | 0 | 0 | 0 |
| app.bharosa.core.flow.UndoFlowTest | 10 | 0 | 0 | 0 |
| app.bharosa.core.flow.VerifyPolicyTest | 2 | 0 | 0 | 0 |
| app.bharosa.core.flow.VerifyTimingTest | 5 | 0 | 0 | 0 |
| app.bharosa.core.flow.VoiceClaimsTest | 7 | 0 | 0 | 0 |
| app.bharosa.core.qa.AlarmTimeEdgeTest | 7 | 0 | 0 | 0 |
| app.bharosa.core.qa.ButtonsAndRiskTest | 7 | 0 | 0 | 0 |
| app.bharosa.core.qa.CalendarDayEdgeTest | 7 | 0 | 0 | 0 |
| app.bharosa.core.qa.CompoundEdgeTest | 8 | 0 | 0 | 0 |
| app.bharosa.core.qa.ConfirmEdgeTest | 8 | 0 | 0 | 0 |
| app.bharosa.core.qa.EmptyAndMixedTextTest | 8 | 0 | 0 | 0 |
| app.bharosa.core.qa.MaestroFlowTextTest | 5 | 0 | 0 | 0 |
| app.bharosa.core.qa.Round3CompoundTest | 9 | 0 | 0 | 4 |
| app.bharosa.core.qa.Round3ConfirmTest | 8 | 0 | 0 | 2 |
| app.bharosa.core.qa.Round3DayTest | 7 | 0 | 0 | 2 |
| app.bharosa.core.qa.Round3TimeTest | 11 | 0 | 0 | 4 |
| app.bharosa.core.qa.Round3TypedInputTest | 5 | 0 | 0 | 0 |
| app.bharosa.core.qa.Round3UndoTest | 11 | 0 | 0 | 2 |
| app.bharosa.core.qa.StepJsonEdgeTest | 4 | 0 | 0 | 0 |
| app.bharosa.core.voice.ListeningTest | 8 | 0 | 0 | 0 |
| app.bharosa.core.voice.ModelLayoutTest | 13 | 0 | 0 | 0 |
| **Total** | **324** | **0** | **0** | **14** |

### Request CSV (keyword rung only), from `RequestsCsvTest`

```
en: 25/26 = 96.2%
hi: 27/27 = 100.0%
te: 28/28 = 100.0%
overall: 80/81 = 98.8%
```

The one miss is still en-20, "I am not getting any sound when my daughter phones me" (expects CALLS_SILENT, gets no match). The 81 rows were written by the builders, not by elders or native speakers: a regression check, not an accuracy figure.

## Fixed since round 2 (re-tested)

All 7 round-2 bugs are fixed: their tests run un-ignored and pass (`ConfirmEdgeTest`, `AlarmTimeEdgeTest`, `CalendarDayEdgeTest`): "do not do it", "haan nahin" and "ok, not now" are NO; 12 at night is 00:00; "2 tablets at 8 pm" is 20:00; "in 10 minutes" is `inMinutes=10` with no hour; "today" is TODAY. The reviewer's blocking findings that the JVM can see are covered too:

| Fix | Checked by (all passing) |
|---|---|
| B1 spoken undo asks a yes; negated or unrelated sentences never undo (049065a) | SpokenUndoTest, Round3UndoTest: negated undo in 3 languages never asks; a new request drops the undo question and a late yes to it is ignored; "undo" said as the answer to a fix question changes nothing; a declined request keeps the earlier undo; a compound is undone last part first |
| B2 Telugu -oddu / -vaddu endings are NO, laughter is UNCLEAR (c7a85e3) | ConfirmNegationTest, Round3ConfirmTest |
| B4 honest privacy lines: header "Bharosa network calls: 0" | VoiceClaimsTest, ReadoutMeterTest, Maestro flows updated (below) |
| Should-fix 2: part-of-day word binds to the nearest number (078087e) | PartOfDayTest, Round3TimeTest (raat/subah/sham/సాయంత్రం/ఉదయం/పొద్దున, "subah 7 ... raat 8" both right) |
| Should-fix 3: a Fix beside a Do gives both, Do first (cfddab4) | CompoundTest, Round3CompoundTest (8 sentences in 3 languages; through the flow each part has its own yes) |
| Should-fix 8: typed box, Enter key down/up sends once, blank Go keeps a pending yes | TypedInputTest, Round3TypedInputTest |

B3 and B5 and should-fix 9/10 are in app code that only a phone runs (MainActivity, Voice.kt, settings.gradle.kts); `:appcheck:compileKotlin` compiles them, nothing more.

## Bugs found in round 3 (tests marked `@Ignore("BUG: ...")`)

| # | Input → what it gives | Severity | Test |
|---|---|---|---|
| 1 | "na karo", "ना करो", "ऐसा ना करो" (don't do it) → **YES**: "karo"/"करो" is a yes word and "na" before the verb is not read as a no | **high**: a fix runs after the person said not to | Round3ConfirmTest.naBeforeTheVerbIsNo |
| 2 | "volume down", "turn the volume down", "volume kam karo", "వాల్యూమ్ తగ్గించు" → VOLUME_UP (no yes asked, phone gets louder); "turn off the torch", "torch off", "torch band karo" → TORCH_ON | **high**: the opposite of the request runs with no question | Round3CompoundTest.downAndOffAreNotUpAndOn |
| 3 | "set an alarm at 7 and don't turn on the torch", "alarm 6 baje lagao, torch mat jalana", "alarm lagao aur torch nahi" → SET_ALARM + TORCH_ON; the torch is switched on | medium | Round3CompoundTest.aNegatedClauseIsNotARequest, negatedTorchNeverRunsInTheFlow |
| 4 | "alarm at 7 p.m.", "alarm 7 p m" → 07:00 (dots become spaces, so "p" "m" is not "pm"); Android's English recognizer writes "p.m." | medium (the yes question says the time) | Round3TimeTest.dottedPmIsEvening |
| 5 | "दोपहर 2 बजे" → 02:00, not 14:00: "दोपहर" is read as the number "दो" (prefix rule for Indic number words) | medium | Round3TimeTest.devanagariAfternoonIsPm |
| 6 | "undo the alarm" → SET_ALARM; "undo the volume", "put the volume back" → VOLUME_UP (runs with no yes) | medium | Round3UndoTest.undoNamingTheChangeIsNotThatChange |
| 7 | "आज नहीं कल डॉक्टर", "not today, tomorrow doctor" → day TODAY; "eye doctor kal nahi parso", "రేపు కాదు ఎల్లుండి డాక్టర్" → TOMORROW (first day word wins, even when corrected) | medium (the yes question names the day) | Round3DayTest.aNegatedDayIsNotTheDay |
| 8 | "raat 4 baje alarm" → 16:00, "raat 5 baje dawai" → 17:00 (night adds 12 to 4-11) | low | Round3TimeTest.earlyNightHoursAreNotAfternoon |
| 9 | "text is too small", "the text is too small", "letters too small", "screen text too small" → no match (only the joined phrases "text small", "letters small" are listed) | low (big-button list) | Round3CompoundTest.plainTextTooSmallIsTheTextFix |
| 10 | "ओके", "ఓకే", "thik hai", "haanji", "हाँजी", "kar dijiye", "कर दीजिए", "అలాగే", "చేసేయండి", "yeah", "sure" → UNCLEAR | low (safe side; the person must ask again) | Round3ConfirmTest.commonPoliteYesIsYes |
| 11 | "ఈరోజుకి డాక్టర్ అపాయింట్మెంట్", "ఇవాళే డాక్టర్" → no day (Telugu suffix on "today"; DoPlans then defaults to tomorrow and says so) | low | Round3DayTest.teluguTodayWithASuffixIsToday |
| 12 | "do ghante baad yaad dilao" → no `inMinutes` (Roman "do" = 2 is left out); the alarm asks for a time | low | Round3TimeTest.romanDoBeforeAUnitIsTwo |
| 13 | "undo karo na", "वापस करो ना" → not an undo ("na" after the verb is polite, not in FILLER); big-button list | low | Round3UndoTest.politeNaAfterUndoIsUndo |

All inputs were written by the tester, not native speakers. Main code was not changed.

Behaviour recorded by passing tests, not counted as bugs:

- An alarm has no day slot: "wake me tomorrow at 6" / "kal subah 6 baje utha dena" set 06:00 and the clock app rings at the next 06:00 (Round3DayTest.alarmIgnoresTomorrow). Said at 05:00, it rings today.
- "undo, then set alarm at 7" and "undo and turn on torch" run only the recipe; the undo is dropped without a word.
- "no problem, go ahead" is still NO (safe side).
- "alarm 2 capsules" gives 02:00 ("capsule" is not a count noun or a medicine word).

## Maestro flows: written, NOT RUN (no device)

17 files in `tools/test/maestro/`. Round 3 changes: `_start.yaml` and `fix_calls_dnd.yaml` waited for the old header "Cloud calls: 0.*" and now wait for "Bharosa network calls: 0.*"; new `undo_spoken.yaml` (fix DND, type "undo", the question "Shall I undo my last change (Call ringing) ...?" shows, No keeps the fix, a second "undo" + Yes puts DND back) and `undo_button.yaml` (one tap, no question); `compound_slide9.yaml` is no longer marked expected-to-fail, since the screen now runs the Ladder with every request. `MaestroFlowTextTest` (5 tests, passing) now also checks captions that contain a regex and the shared `_start.yaml`: the stale header got past it before because regex captions were skipped. With the old header put back, the new check fails (`_start.yaml: no code line starts "Cloud calls: 0"`), checked in this run. How to run the flows: `tools/test/README.md`.

## Static checks

The manifest, `java.net` and network-library rows were re-run on `01b4722`. The dependency and sherpa-onnx rows are from round 2; `git diff 22380f5..01b4722` shows no change to any `build.gradle.kts`, the copied sherpa-onnx files, `THIRD_PARTY_NOTICES.md` or `DoPlans.kt`.

| Check | Result |
|---|---|
| `android.permission.INTERNET` in any manifest | none (`android/app/src/main/AndroidManifest.xml` asks RECORD_AUDIO, ACCESS_NOTIFICATION_POLICY, MODIFY_AUDIO_SETTINGS, ACCESS_NETWORK_STATE, SET_ALARM, WRITE_SETTINGS) |
| `java.net` | only `java.net.URLEncoder` in `core/fix/DoPlans.kt:236` (string encoding, no network) |
| HttpURLConnection, okhttp, Socket, Firebase, gms, retrofit, ktor | none in `android/` |
| Dependencies | `:core` and `:appcheck` runtime classpath: kotlin-stdlib 2.1.20 + annotations 13.0. `app/build.gradle.kts` depends on `:core` plus test libraries. The real `:app` classpath and merged manifest need AGP and were not checked. |
| Caveat | `Route` falls back last to `https://www.google.com/maps/search/...` (`DoPlans.kt:242`), opened in another app. Bharosa itself still opens no socket. |
| Copied sherpa-onnx code (`com/k2fsa/sherpa/onnx/**`) | all 7 files listed in `THIRD_PARTY_NOTICES.md`; byte-identical to upstream sherpa-onnx at commit 543a4ad (fetched from raw.githubusercontent.com; the submodule is not checked out here) |
| Other third-party files not in the notices | `android/gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` (Gradle, Apache-2.0) |

### "needs native check" markers on Hindi and Telugu strings

316 source lines in `android/core/src/main` and `android/app/src/main` (sherpa-onnx copies left out) carry Devanagari or Telugu text; 105 have a `needs native check` marker on the same line. Unmarked lines per file (Matcher.kt and Slots.kt rely on block and file-header markers):

| File | Lines with Indic text | Unmarked |
|---|---|---|
| `app/.../MainActivity.kt` | 6 | 4 |
| `app/.../Recipes.kt` | 19 | 11 |
| `app/.../Voice.kt` | 2 | 2 |
| `app/.../ui/FirstRun.kt` | 14 | 1 |
| `core/Matcher.kt` | 56 | 56 |
| `core/fix/AppNotif.kt` | 10 | 2 |
| `core/fix/Common.kt` | 10 | 6 |
| `core/fix/Display.kt` | 11 | 11 |
| `core/fix/DoPlans.kt` | 23 | 3 |
| `core/fix/Network.kt` | 16 | 9 |
| `core/fix/Sound.kt` | 11 | 9 |
| `core/fix/Spoken.kt` | 14 | 11 |
| `core/flow/Flow.kt` | 24 | 8 |
| `core/flow/Parts.kt` | 31 | 17 |
| `core/flow/VoiceClaims.kt` | 8 | 0 |
| `core/match/Slots.kt` | 61 | 61 |

No native speaker has checked any of these.

## Demo site (headless Chromium, round 2, not re-run)

puppeteer-core 26.2.0 and @sparticuz/chromium 158.0.1, installed in `/tmp/tester_browser` (not in the repo). Each folder was served with `python3 -m http.server` on localhost. Screenshots: `docs/img/site/`.

| Copy | HTTP | Load | Console errors / warnings | Page errors | Failed requests |
|---|---|---|---|---|---|
| `web-demo/` (current) | 200 | 2531 ms | 0 / 0 | 0 | 0 |
| `web-demo-v1/` | 200 | 2210 ms | 0 / 0 | 0 | 0 |
| `web-demo-v2/` | 200 | 2667 ms | 0 / 0 | 0 | 0 |

External requests: Google Fonts only. `app.js` is identical (md5) in all three folders; v1 and v2 lack the step, time and cloud counters (`#pf-steps`, `#pf-time`, `#pf-cloud`), with no errors.

Scenes of the current site, run to the end:

| Scene | Final caption | Steps | Shown time | Cloud calls |
|---|---|---|---|---|
| msgs | "Done. I fixed two settings. Your messages will come now." | 15 | 20.3 s | 0 |
| data | "Done. Your internet is working again." | 10 | 14.6 s | 0 |
| storage, yes | "Done. Your phone now has about 14 GB free." | 12 | 18.0 s | 0 |
| storage, no | "Okay, I won't delete them. 4.7 GB is free now." | 11 | 15.1 s | 0 |
| alarm (no yes asked) | "Done. Every night at 8, the phone will ring and remind you." | 8 | 10.2 s | 0 |
| calendar (no yes asked) | "Done. It's on your calendar." | 8 | 13.0 s | 0 |
| route | "Directions are on. In 200 metres, turn left." | 8 | 11.1 s | **1** ("Internet for live map only") |
| msgs, Telugu | Telugu caption | 15 | 21.5 s | 0 |

Undo worked in every scene ("undo: phone restored to how it was before ✓"). The typed box ran "my internet is not working" (data scene) and ran only the alarm for the Hindi and English compound sentences; "my phone is not ringing", "calls are silent, do not disturb", "text is too small", "turn on the torch", "screen is too dark", "నా ఫోన్ మోగట్లేదు" and "hello" all gave "This prototype can't do that one yet". Minor site bug: the recipe-name field keeps the last recipe after reset.

The site shows things the app does not do (accessibility taps, battery "Unrestricted", turning airplane mode and Data Saver off itself, deleting videos, reading the calendar back, live directions, undo by one sentence, "20 recipes", alarm and calendar with no yes; v1 says speech runs on the NPU). Each is a row in `docs/FEATURE_CHECKLIST.md`.

**Live site** https://bharosa-demo.vercel.app: up (fetched with the WebFetch tool; `curl` was refused by the network proxy here). Title, the six section headings ("01 The problem" … "06 For the judges"), the hero line and the quotes match `web-demo/index.html`; `/app.js` has the same first line and the same six scenario keys. **Not byte-compared**: the fetch tool returns processed text, not bytes.

## Not done here

- No APK, emulator, Robolectric, Maestro or phone run; every "phone-only" row in `docs/FEATURE_CHECKLIST.md` is untested.
- No merged-manifest or `aapt` check of the real `:app`.
- Demo site not re-run in round 3 (the site did not change in `22380f5..01b4722`); live site matched by content in round 2, not byte for byte.
- No native-speaker review of Hindi or Telugu.
- Spoken answers ("hmm", silence, laughter on the mic) and the recognizer's real spelling of times ("7 p.m.") can only be checked on a phone.
