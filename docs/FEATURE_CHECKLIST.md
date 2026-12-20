# Bharosa feature checklist

Written by the tester on 17 Dec 2026 against `candidate/1` (commit 8c4303b), updated the same day for `candidate/1` at `01b4722` (round 3; rows marked *(01b4722)* changed). One row per feature or claim in `Bharosa_slide_text.md` (slides 1 to 14), the demo site (`web-demo/`, which is what https://bharosa-demo.vercel.app serves) and the video sources (`video/source/bharosa.html`, `video/source/v2/p_js.txt` SHOTS and COPY), deduplicated: a feature shown in several places is one row, listed under the first slide that shows it.

Status, exactly one per row:

- **built + tested here**: code exists and a test or static check that the tester ran on the cloud computer covers it.
- **built, phone-only (untested)**: code exists but needs a phone or emulator; nothing here ran it. Pure-Kotlin parts may be tested; the row says which.
- **not built**: presented as a feature, no code for it in `android/`.
- **claim/plan only**: a target, plan, estimate, external fact or business claim, not a feature of the code.

There is no Android SDK, no emulator and no phone here, and Google's Maven is blocked (403 again on 17 Dec, round 3), so no APK was built and no Robolectric or Maestro test ran. *(20 Dec, Android SDK)* The cloud computer now has the SDK: `:app:assembleDebug` builds and the Robolectric tests in `android/app/src/test` ran for the first time (36 tests, 0 failures after one test-side fix; rows marked *(20 Dec, SDK)*). Robolectric is not a phone, so no row moved to tested because of it; Maestro still not run (no device, no KVM). Test counts and the exact command are in `docs/TEST_REPORT.md`.

Rows that say *Plan:* (added 17 Dec by the overseer) name the pattern that would close them. A plan note does not change a row's status. On 18 Dec six rows moved from not built to phone-only (marked *(18 Dec)*): the accessibility service that presses the WhatsApp notification switch. Later on 18 Dec five more moved: phone full (two rows), the side key, the Quick Settings tile (phone-only) and asking only what is missing (tested here), then the battery step for late messages, the floating mic, RAM on the meter, the calendar read-back and the assistant-role row (phone-only). Then the Gemma 4 E2B rung: two rows to phone-only, one new row tested here (21 / 50 / 16 / 20 = 107 before). Then guided mode: two new rows, one phone-only and one tested here. Before them: 20 / 41 / 26 / 20. A fallback APK now exists (`tools/apk-nosdk/build.sh`), but nothing has run it on a phone. Commit hashes in this file are from before the 17 Dec history rewrite (all commits now authored as Hari), so they no longer exist on GitHub; the backup bundle keeps them.

## Totals

| Status | Rows |
|---|---|
| **built + tested here** | 37 |
| **built, phone-only (untested)** | 76 |
| **not built** | 13 |
| **claim/plan only** | 20 |
| Total | 146 |

20 Dec, first run with the Android SDK: two rows moved from built + tested here to not built ('No INTERNET permission' and '0 cloud calls': the app has had INTERNET for the cloud AI since 20 Dec and cloud AI is on by default). The table said 75 phone-only and 145 in all before this; counting the rows gives 76 and 146, so it now gives the counted numbers. Before: 39 / 76 / 11 / 20 = 146 (counted).

20 Dec remake (`build/remake` and `remake/route`): 25 rows added in the section "20 Dec remake" below (13 built + tested here, 12 built, phone-only; the widget, assistant sheet, headset and voice bars stay in the slide 5 rows); the tokens/s row moved from not built to built, phone-only. Before: 26 / 62 / 12 / 20 = 120.

Round 3 (01b4722) against round 2 (8c4303b): one row added (spoken undo flow logic, built + tested here); three rows moved from not built to built, phone-only (undo on the screen, compound request on the screen, the video's "one word undoes it"). Before: 19 / 32 / 35 / 20 = 106.


## Slide 1: title

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| No INTERNET permission: Bharosa cannot open a network socket | S1 'Works in airplane mode', S8 '0 cloud calls', S9, site 'Offline' card, video | **not built** | *(20 Dec, SDK)* No longer true: since 20 Dec the app asks for android.permission.INTERNET for the cloud AI (android/app/src/main/AndroidManifest.xml:17; also in the merged debug manifest, `app/build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml:27`), model/CloudEngine.kt opens an HttpURLConnection, and cloud AI is on by default (CloudEngine.enabled). In the first Robolectric run, UiTest's typed 'torch' was posted to the cloud endpoint until the test turned cloud AI off. Before, 17 Dec: Static check run 17 Dec: android/app/src/main/AndroidManifest.xml has no android.permission.INTERNET; grep of android/ for java.net (only URLEncoder, a string encoder), HttpURLConnection, okhttp, Socket, Firebase, gms, retrofit, ktor, volley: no hits; :core and :appcheck runtime classpath is kotlin-stdlib + annotations only. The real :app merged manifest needs the SDK (aapt) and was not checked. |
| Works in airplane mode, end to end on a phone | S1, S9 'Airplane mode on for the whole demo', video | **built, phone-only (untested)** | *(20 Dec, SDK)* The app now has network code: the cloud AI (row above, on by default), so airplane mode only holds as a demo with cloud AI off or with the model rung failing over to the keyword matcher. *(01b4722)* No network code in the app (row above). Speech in is sherpa-onnx when its model is on the phone, else Android's SpeechRecognizer (MainActivity.kt:119 `voices.input.choice(lang)`), which may use the internet unless airplane mode is on; the screen now says which (VoiceClaims, VoiceClaimsTest). Not run on a phone. |
| Fixes the phone itself: 5 Fix decisions (detect, plan, verify) as pure Kotlin | S1, S4, S11, site, video | **built + tested here** | SoundTest (13), NetworkTest (7), DisplayTest (4), AppNotifTest (9), all pass |
| Fixes applied to a real phone (Settings writes, DND, ringer, volume, Settings pages) | S1, S4, S9 | **built, phone-only (untested)** | app/.../Recipes.kt, recipes/Android.kt compile in :appcheck; *(20 Dec, SDK)* Robolectric ran here: SoundRecipeTest 3 (DND and ringer fixed, verified, undone through the shadows), IntentsTest 4, all pass; Robolectric's shadows are not a phone. Maestro flows tools/test/maestro/fix_*.yaml not run (no device) |
| Built for OriginOS | S1, S5, video 'Built into OriginOS. No app to find.' | **claim/plan only** | Normal sideloaded Android app; nothing OriginOS-specific in the code |
| Requests understood in Telugu, Hindi and English (keyword matcher, script and Roman) | S1, S7, S10, S11, site, video | **built + tested here** | *(01b4722)* RequestsCsvTest on tests/requests.csv: en 25/26, hi 27/27, te 28/28, overall 80/81 (98.8%), rows written by the builders, not native speakers; MatcherTest, SlotsTest, EmptyAndMixedTextTest.mixedScriptsInOneSentence. BUGS (Round3CompoundTest, @Ignore): 'volume down' / 'volume kam karo' / 'వాల్యూమ్ తగ్గించు' pick VOLUME_UP and 'turn off the torch' picks TORCH_ON; 'text is too small' gives no match |
| Spoken lines in Telugu, Hindi and English | S1, S6, site, video | **built, phone-only (untested)** | Tri/Words lines in core/fix/*.kt and Flow.kt exist for every recipe (DoPlansTest checks they are non-blank); TTS voice per language needs a phone; *(01b4722)* 211 of 316 Hindi/Telugu source lines carry no on-line 'needs native check' (Matcher.kt and Slots.kt rely on block and file-header markers; TEST_REPORT.md) |

## Slide 2: problem

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| 149 million Indians 60+ (2022), 347 million by 2050 (UNFPA India Ageing Report 2023) | S2, S12, site | **claim/plan only** | Source figures; not checked by the tester |
| Fix buried 4 to 8 screens deep in English menus | S2, site '8 screens', video 'five screens deep' | **claim/plan only** | Problem statement; the three sources give different screen counts (4, 8, 5) |

## Slide 3: persona

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| 'My WhatsApp messages stopped coming' handled | S3, S9, site, video | **built, phone-only (untested)** | APP_NOTIFICATIONS: matcher picks it (MatcherTest.appSlot, package com.whatsapp); Android cannot read another app's notification switch, so Bharosa opens WhatsApp's notification page and the person flips it (AppNotif.kt decide, AppNotifTest); maestro fix_whatsapp_notifications.yaml not run |
| 'Did I take my BP tablet?' → repeating alarm every night | S3, S4, S9, site, video | **built, phone-only (untested)** | SET_ALARM daily: Alarm.plan gives 7 days + label (DoPlansTest.dailyAlarmHasAllSevenDaysAndLabel, SlotsTest.alarmLabelAndRepeat); time slots tested (Round3TimeTest: counts, raat/subah/సాయంత్రం, 12 at night, relative times). *(01b4722)* BUGS (Round3TimeTest, @Ignore): 'alarm at 7 p.m.' gives 07:00; 'दोपहर 2 बजे' gives 02:00; 'raat 4 baje' gives 16:00. AlarmClock intent phone-only; maestro do_daily_alarm.yaml not run |
| 'When is my eye doctor?' Friday → calendar | S3, S4, S9, site, video | **built, phone-only (untested)** | CALENDAR_ADD: Event.plan date rule tested (DoPlansTest, CalendarDayEdgeTest: Friday on a Friday = next week); *(01b4722)* today/tomorrow/kal/రేపు now read (Round3DayTest); BUG: a corrected day is booked ('आज नहीं कल डॉक्टर' → TODAY, Round3DayTest.aNegatedDayIsNotTheDay, @Ignore). Opens the calendar's new-event page, the person taps Save; *(18 Dec)* on return Bharosa reads CalendarContract.Instances (optional READ_CALENDAR) and logs Verify PASS or FAIL |

## Slide 4: Fix first, then Do

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| Messages stopped: app notifications off | S4, S9, site | **built, phone-only (untested)** | See slide 3 row; opens the page, does not flip the switch itself |
| Messages stopped: battery optimisation fixed | S4, site ('Unrestricted' tapped) | **built, phone-only (untested)** | *(18 Dec)* MESSAGES_LATE ('WhatsApp messages come late', in three languages): reads PowerManager.isIgnoringBatteryOptimizations, after the yes opens the app's own page and says to tap Unrestricted; the person taps it (Bharosa does not press it yet). Verify reads it back (AppBatteryTest 6). *(18 Dec, later)* With the accessibility service on, guided mode points at 'App battery usage', then 'Allow background usage', then 'Unrestricted' and speaks each step (rows below) |
| Guided mode: shows which button to press where Bharosa can't or may not press it | Hari's ask, 18 Dec | **built, phone-only (untested)** | *(18 Dec)* access/BharosaAccess.kt + Overlay.kt: a pulsing yellow ring and an arrow on the control, the step captioned and spoken (TextToSpeech in the service, in the chosen language), 'Done' and back to Bharosa when the screen shows the change; Bharosa's verify then reads the setting. Used by late messages (battery), Data Saver and airplane mode, and by the notification switch when the tap job stops. Needs the accessibility service on; without it the step is only spoken. Not run on a phone; Settings labels on OriginOS assumed |
| Elder-first home screen on the phone's own theme (light/dark, Material You colours), Yes/No under the question, mic first, details tucked away | Hari's ask, 18 Dec | **built, phone-only (untested)** | *(18 Dec)* ui/Kit.kt (Material 3 colour roles from the phone's dynamic colours on Android 12+, teal fallback below; rounded buttons with ripple, 64 dp minimum), ui/UiWords.kt, MainActivity.buildHome, FirstRun.view, res/values/themes.xml (Theme.DeviceDefault.DayNight). Material Components / Compose not used: Google's Maven is blocked in the cloud build; see docs/UI_REDESIGN.md. Never seen on a screen |
| Does a task in another app step by step (open an app, search, tap, scroll, back), each step shown on a bar and done only after Do it or a spoken yes | Hari's ask, 19 Dec | **built, phone-only (untested)** | *(19 Dec)* access/StepRunner.kt (bar with Speak, Do it, Move, Stop; reads the page again before each press; node click, touch only as fallback), TouchPath.kt, FieldWriter.kt, WindowRules.kt. With Gemma 4 E2B on the phone (laptop build), any task in a named app; without it, only "open X" and "open X and search Y". Payment, bank and store apps are only opened. Needs the accessibility service on. Not run on a phone |
| Step rules: numbered page with pay/send/delete left unnumbered, private pages stop, same page between yes and press, no-progress stop, 30 steps, 5 minutes, model reply parsed strictly, local open-and-search route | Hari's ask, 19 Dec | **built + tested here** | *(19 Dec)* core/drive (StepPage, StepPlanner, StepPrompt, AppBook), StepPlannerTest 10, StepPageTest 4 |
| A pointer that glides to the control to press, then pulses there (jumps when the phone asks for less motion) | Hari's ask, 20 Dec | **built, phone-only (untested)** | *(20 Dec)* access/Overlay.kt: white arrow, 450 ms ease-out glide, 420 ms pulse, blueprint pill. Used by guided mode, step-by-step tasks and explain. Not run on a phone |
| Onboarding asks every permission in order: language, mic, calendar, Do Not Disturb, modify settings, accessibility, languages, Start; each step read aloud | Hari's ask, 20 Dec | **built, phone-only (untested)** | *(20 Dec)* ui/FirstRun.kt (8 steps, keeps its place when the language changes, Skip on every step), Menu → Permissions opens it again. *(20 Dec, SDK)* Robolectric PermissionPagesTest 8 + PermissionPagesAndroid10Test 1 ran: each step's page and fallbacks, the accessibility list with Settings' highlight extras for Bharosa's row (ca45487), grants read from each place, Android 10 without the notifications step. Whether Settings honours the highlight extras is phone-only. Not run on a phone |
| Languages screen: which of Telugu, Hindi and English can listen and speak on this phone, with a Download button that asks Android to fetch the speech pack or voice | Hari's ask, 20 Dec | **built, phone-only (untested)** | *(20 Dec)* ui/LanguageCard.kt, Menu → Languages and the onboarding's Languages step. Android does the download (Bharosa's own INTERNET permission is for the labelled cloud AI only, not for these downloads). Speech-pack download needs Android 13+; voices use the voice app's own install screen |
| "What is on this screen?": Bharosa rings each control on the page in turn and says what it is for | Hari's ask, 20 Dec | **built, phone-only (untested)** | *(20 Dec, docs worker)* With no Gemma file and the cloud AI on (the default), the page's words go to the labelled cloud AI to write the tour (security O1). *(20 Dec)* access/ExplainRunner.kt; Gemma writes the tour when it is on the phone, a plain reading of the page's labels otherwise. Needs the accessibility service. Not run on a phone |
| "What should I do here?" with the camera: photo of a machine, form or screen, Gemma says the steps aloud | Hari's ask, 20 Dec | **built, phone-only (untested)** | *(20 Dec, docs worker)* With no Gemma file and the cloud AI on (the default), the downscaled photo goes to the labelled cloud AI over the internet (CloudEngine.askImage); with Gemma on the phone or the cloud AI off it stays on the phone. *(20 Dec)* explain/CameraExplain.kt: the phone's camera app takes the photo, Gemma 4 E2B reads it on the phone, the photo is deleted. Needs the model file (laptop build); the cloud APK says the model is needed |
| Pointer path, onboarding order and skips, language-pack states, explain words and tour parsing | Hari's ask, 20 Dec | **built + tested here** | *(20 Dec)* CursorPathTest 11, OnboardingTest 9, LanguagePackTest 2, ExplainTest 13 |
| Voice problems said on screen (no recognizer, refused mic, no language pack, needs internet, no audio, no voice for the language) | Hari, 19 Dec: "Voice doesn't work" | **built + tested here** | *(19 Dec)* core/voice/VoiceHelp.kt (VoiceHelpTest 5); shown under the caption and spoken where the phone can; the reading itself is phone-only |
| Guided mode rules: steps in order, furthest step on screen wins, never points at pay/send/delete or a doubled label, stops on lock, OTP and password screens | Hari's ask, 18 Dec | **built + tested here** | *(18 Dec)* core/access/GuideJob.kt, GuideJobTest (10 tests) on built Settings screens |
| Messages stopped / no internet: Data Saver | S4, S9, site | **built, phone-only (untested)** | DATA_SAVER: detected (NetworkTest); no public setter, so Bharosa opens the Data Saver page and says which switch; maestro fix_data_saver.yaml not run |
| No internet: airplane mode | S4, site (site turns it off itself) | **built, phone-only (untested)** | Detected first (Network.kt causes, NetworkTest); Bharosa opens the airplane page, the person turns it off. On stage the phone is in airplane mode for the whole demo, so 'internet not working' will name airplane mode first |
| No internet: mobile data off | S4, site | **built, phone-only (untested)** | NO_NETWORK cause opens the internet panel (Network.kt, NetworkTest); no switch flipped by Bharosa |
| No internet: wrong network mode | S4 | **built, phone-only (untested)** | *(19 Dec)* Network.kt SLOW_NETWORK: mobile data validated but Android's bandwidth estimate under 500 kbps (2G or early 3G in AOSP's default estimates) asks to open the mobile network page and guides 'Preferred network type' → the recommended 5G/4G option. Android gives apps no network-type reading without READ_PHONE_STATE, so this is a speed hint, not the setting itself. Decisions tested (NetworkTest, 4 new); the reading and the page are phone-only; OriginOS labels assumed |
| Can't hear calls: DND, silent, vibrate, ring volume 0 | S4, S9, video | **built + tested here** | Decision and undo: SoundTest.everyCombinationFixesToPass, undoOrderIsVolumeRingerFilter; applying it is phone-only (separate row, slide 1) |
| Phone full: finds old videos, asks before deleting | S4 (concept screen), site 'storage full' scene, video 'Delete 240 old videos' | **built, phone-only (untested)** | *(18 Dec)* PHONE_FULL: StatFs free space and a MediaStore count of videos older than a year, not favourites (Storage.kt, StorageTest 10). After the yes it moves them to the bin with MediaStore.createTrashRequest, so Android asks again in its own dialog and the bin keeps them about 30 days; it never deletes. Android 10 or no old videos: opens the storage page. Not run on a phone |
| Doctor's visit in the calendar | S4, S9 | **built, phone-only (untested)** | See slide 3 row |
| Route to the hospital | S4, site, video | **built, phone-only (untested)** | NAVIGATE: Route.plan → geo: URI, then google.navigation:, then an https maps search (DoPlansTest.routeDefaultsToHospital, hospitalWordsInEveryScriptBecomeHospital); opens a maps app; asks a yes first, like every recipe (Risk, review B8) |
| Spoken yes before risky steps (risk gate) | S4, S6, S7, S11, S13, site, video | **built + tested here** | Risk.needsYes: every recipe, Fix and Do (review B8; DoPlansTest.whichRecipesNeedAYes, ButtonsAndRiskTest.everyFixNeedsAYes, noUnclearAndSilenceNeverFixAnyRecipeThatNeedsAYes, FlowTest.noNeverFixes). No recipe sends, pays, deletes, calls or shares in version one. *(01b4722)* The round-2 bugs ('do not do it', 'ok, not now', 'haan nahin' read as YES) are fixed and ConfirmEdgeTest passes un-ignored; Round3ConfirmTest adds mixed, deferred, laughing and Telugu joined-don't answers. Round-3 bug 'na karo' read as YES is fixed (Round3ConfirmTest.naBeforeTheVerbIsNo passes). Since round 4 a yes is a whitelist: any unknown word reads UNCLEAR (ConfirmWhitelistTest) |
| 'No' wins when the answer mixes yes and no | S4, S9, video ('If she says no, it stops') | **built + tested here** | ConfirmTest.noWinsOverYes, ConfirmEdgeTest.noInsideAYesSentenceWins, LadderTest.noStillWinsOverYesInMixedAnswers |
| Undo decisions (what to put back) for sound and display | S4, S6, S11 | **built + tested here** | SoundTest.undoOrderIsVolumeRingerFilter, undoWhenNothingChangedIsEmpty; DisplayTest.fontVerifyAndUndo |
| Spoken undo asks a yes first; Undo button is one tap (flow logic) | S4, S6, S11, site, video | **built + tested here** | *(01b4722)* SpokenUndoTest (11), UndoFlowTest (10), Round3UndoTest (9 passing): negated undo never asks, a new request drops the undo question, a late yes is ignored, a fix yes never counts for undo, a compound is undone last part first. BUGS (@Ignore): 'undo the alarm' runs SET_ALARM, 'put the volume back' runs VOLUME_UP; 'undo karo na' is not an undo |
| Undo implemented per recipe | S4 'Every change can be undone' | **built, phone-only (untested)** | Recipe.undo in Recipes.kt for CALLS_SILENT, APP_NOTIFICATIONS (DND only), TEXT_TOO_SMALL, SCREEN_DIM, TORCH_ON, VOLUME_UP; SET_ALARM undo opens the alarm list for the person; DATA_SAVER, CALENDAR_ADD, NAVIGATE have none. So 'every change' is not true for the alarm or the calendar |
| Undo reachable from the screen or by saying 'undo' | S4, site 'Undo what Bharosa changed', video 'If she says undo' | **built, phone-only (untested)** | *(01b4722)* MainActivity.kt has the button '↩ వెనక్కి · वापस · Undo' (flow.undo) and spoken undo goes through Flow (port.undo → RecipeBridge); maestro undo_spoken.yaml and undo_button.yaml written, not run (no device) |
| Every change logged (files/steps.jsonl) | S4 notes, S9 | **built + tested here** | Step.toJsonLine and MeterSample.toJsonLine (StepTest, StepJsonEdgeTest round-trip incl. emoji and control chars, ReadoutMeterTest.meterSampleJsonLine); writing the file (ui/StepLog.kt) is phone-only |

## Slide 5: where it lives

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| Every recipe published as an Android AppFunction | S5, S6, S7, S11, site, video | **not built** | No AppFunction code anywhere in android/ (grep 'AppFunction': no hits) |
| vivo Blue Heart accepts AppFunctions in China | S5, site | **claim/plan only** | External fact from the deck notes; not checked by the tester |
| Opened from the side key as the default digital assistant | S5, S7, site, video 'She holds the side key' | **built, phone-only (untested)** | *(18 Dec)* MainActivity answers ACTION_ASSIST and VOICE_COMMAND and starts listening (listenIfAsked). Not checked: whether Android lets it be picked as the Digital assistant app without a VoiceInteractionService, and whether the iQOO side key sends ACTION_ASSIST. *(20 Dec, remake)* Now a real assistant: assist/BharosaAssist + BharosaSession (VoiceInteractionService, session, and the recognition service the role needs, which passes requests on to the phone's recognizer). Holding the side key opens a black sheet that listens at once and reads the screen behind it for the scam and AI-label checks (core/entry, EntryTest, ShortcutTest, ScreenAiTest, RecognizerPickTest). Not on the lock screen |
| Home-screen tile | S5, S7, site | **built, phone-only (untested)** | *(18 Dec)* Quick Settings tile 'Ask Bharosa' (ui/AskTile.kt) opens Bharosa listening; no home-screen widget yet. *(20 Dec, remake)* Home-screen widget added (entry/BharosaWidget.kt): big mic plus Calls not ringing, Torch, Is this a scam? shortcuts (sentences tested in ShortcutTest). A headset button starts and stops listening while Bharosa is in front (HeadsetKeysTest, HeadsetRouteTest) |
| Floating mic | S7, site | **built, phone-only (untested)** | *(18 Dec)* access/MicBubble.kt: a round mic over other apps, shown by the accessibility service (no draw-over-apps permission). Tap opens Bharosa listening, drag moves it to the nearer side, hold hides it; hidden while Bharosa presses a switch (rules in core/access/Bubble.kt, BubbleTest 3). Needs the optional accessibility service on. *(20 Dec, remake)* Shows five bars that move with the voice while Bharosa listens (core/entry/VoiceBars, VoiceBarsTest, VoiceLevelTest) |
| Intents and Settings panels for alarms, calendar, maps and fixes | S5, S6, S7, site | **built, phone-only (untested)** | recipes/Android.kt Intents (alarm, event, route, Settings pages); *(20 Dec, SDK)* IntentsTest 4 ran on Robolectric (alarm days and label, calendar times, geo route, Data Saver page) and StoresTest checks the dial and timer intents; that a phone's apps accept them is phone-only |
| Secure-settings permission granted once over adb (WRITE_SECURE_SETTINGS) | S5, S7, site | **not built** | Manifest asks WRITE_SETTINGS and ACCESS_NOTIFICATION_POLICY only; no code writes Settings.Secure/Global |
| Accessibility taps where no API exists | S5, S6, S7, S13, site (every scene taps through a11y), video | **built, phone-only (untested)** | *(18 Dec)* BharosaAccess (app/access) presses one Settings switch after the yes, for APP_NOTIFICATIONS only; Data Saver and battery still need the person. Rules JVM-tested in core/access (GuardTest, FinderTest, TapJobTest, AppNotifTapTest). Not run on a phone |
| Play policy argument (model only picks a tested recipe) | S5, S6, site | **claim/plan only** | Policy reasoning; the model is not built |

## Slide 6: listen, plan, act, check, speak

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| IndicConformer speech recognition via sherpa-onnx on the CPU, Silero VAD | S6, S7, S8, site | **built, phone-only (untested)** | voice/SherpaSpeechIn.kt + 7 copied sherpa-onnx Kotlin files; models and .so fetched on the laptop (tools/models); pure parts tested (ListeningTest 8, ModelLayoutTest 13). *(01b4722)* MainActivity picks the engine per language with `voices.input.choice(lang)`: sherpa-onnx when its model is on the phone, else Android's recognizer; not run on a phone |
| Small model on the NPU turns the request into a recipe and slots | S6, S7, S8, S13, site, video | **built, phone-only (untested)** | *(18 Dec)* Gemma 4 E2B on LiteRT-LM, GPU then CPU (app/model/GemmaEngine.kt), ladder rung 1 (core/model/Gemma.kt ModelPicker). Never run: the 2.58 GB model file is pushed by adb, and the cloud APK leaves the engine out (LiteRT-LM is on Google's Maven, blocked here). NPU path not built (Final) |
| Model answer is checked before use: known recipe only, allowed slots only, keywords decide on a clash | S7, S13 | **built + tested here** | *(18 Dec)* GemmaTest (8 tests): bad JSON, NONE, low confidence, a 'don't', two requests, disagreement with keywords, links or long text in a slot |
| Recipes first, model second: fallback ladder (model → embedding → keywords → big buttons) | S6, S13, site | **built + tested here** | Ladder + KeywordPicker: LadderTest (9) incl. crashingRungFallsThrough, firstRungThatAnswersWinsInLadderOrder; only the keyword rung exists. *(01b4722)* MainActivity builds `Flow(port, Ladder.keywordsOnly()) { hot() }` (MainActivity.kt:103) |
| Hot phone skips the model rung | site 'When the phone reports severe heat' | **built + tested here** | LadderTest.hotPhoneSkipsTheModel; *(01b4722)* the screen passes hot() = THERMAL_STATUS_SEVERE or above (MainActivity.kt:145); *(18 Dec)* it now skips the Gemma rung |
| Model picks one of 20 tested recipes | S6, S13, site, video '10 phone fixes and 10 everyday tasks' | **claim/plan only** | 10 recipes exist (5 Fix, 5 Do: RecipeId); 20 is the finale plan. *(20 Dec, remake)* 23 recipes in RecipeId now (13 Fix, 10 Do); the model's pick among them is phone-only |
| Check: re-read the setting after a fix | S6, S13, site | **built + tested here** | verify() decisions: SoundTest.verifyFailNamesWhatIsLeft, DisplayTest, NetworkTest, AppNotifTest, DoPlansTest.alarmVerify; FlowTest covers VERIFY_FAILED; the real re-read is phone-only |
| Screen read as text through the accessibility tree | S6, site | **built, phone-only (untested)** | *(18 Dec)* Snapshot.kt copies the active Settings window into core Screen (only the Settings apps send events, res/xml/bharosa_access.xml); Guard and Finder read it, tested on built screens in TapJobTest. Not run on a phone |
| Re-plan on surprise (find buttons by label) | S6, site v1 | **built, phone-only (untested)** | *(18 Dec)* Finder finds the switch by label, never by position, climbs up to 3 parents to the clickable row, refuses two matching rows and pay/send/delete labels (FinderTest). One switch only, no multi-step re-plan |
| Speak: Android TTS plus large captions | S6, S7, site, video | **built, phone-only (untested)** | Voice.kt Mouth (TextToSpeech) and the 26 sp caption card (24 sp before 18 Dec) in MainActivity.kt; *(20 Dec, SDK)* Robolectric VoicesTest 3 ran (recognizer choice and model folders, not TTS); UiTest answers TextToSpeech's init as a phone with no engine (captions only). Speech itself is phone-only |
| Piper or Indic tiny TTS fallback | S7, site | **not built** | grep 'Piper': no hits |

## Slide 7: tech stack

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| Telugu 600M IndicConformer model | S7, S13, site | **built, phone-only (untested)** | tools/models fetch scripts download it on the laptop; quality with elders untested (deck says so) |
| Qwen3 1.7B Q4_0 via llama.cpp on the Hexagon NPU | S7, S8, site, video | **not built** | *(18 Dec)* Dropped: Hari chose Gemma models instead of Qwen. *(19 Dec)* The deck (pptx and PDF), slide text and deck builder now say Gemma 4 E2B; the web demo and the video still say Qwen3 |
| Plan B: Gemma 4 E2B on LiteRT-LM (GPU) | S7, S8, site | **built, phone-only (untested)** | *(18 Dec)* Now plan A (see the row above); GPU first, CPU if the GPU fails |
| Planner output: recipe name and slots as JSON, 20 to 40 tokens | S6, S7, site | **built, phone-only (untested)** | *(19 Dec, built in ab7acd9)* GemmaPrompt asks for `{recipe, slots, confidence}` JSON with a JSON schema for constrained decoding and a 64-token cap; GemmaReply parses and checks it (GemmaTest 8). The model itself runs only on a phone with the model file |
| Executor order: intents, settings writes, AppFunctions, accessibility | S6, S7, site | **built, phone-only (untested)** | Only steps 1 (intents/Settings pages) and 2 (WRITE_SETTINGS, notification policy, AudioManager) exist; 3 and 4 not built |
| On-screen meter: time per stage | S7, S8, S9, site | **built + tested here** | Step.ms on every stage and the Total line (FlowTest), Readout.line/millis/header (ReadoutMeterTest) |
| On-screen meter: battery and °C per request, 20-task run summary | S7, S8, site | **built, phone-only (untested)** | ui/PhoneMeter.kt reads BatteryManager and THERMAL status (phone-only); Meter totals tested (ReadoutMeterTest.meterTotalsATwentyTaskRun, thermalNamesFollowPowerManager) |
| On-screen meter: RAM | S7 | **built, phone-only (untested)** | *(18 Dec)* Header adds 'RAM: Bharosa N MB, phone X of Y GB free' (Debug.getMemoryInfo PSS, ActivityManager.MemoryInfo), read every 2 s; the line is tested (RamReadoutTest 2), the reading is phone-only |
| HackTracker side by side | S7, S8, S9, site | **not built** | iQOO's own tool; nothing in the app or tools/ reads or aligns it |
| About 2 to 3 GB memory, only while listening | S7, site | **claim/plan only** | Estimate; not measured |
| iQOO 16 / Snapdragon 8 Elite Extreme Gen 6 facts | S7, S8 | **claim/plan only** | Hardware facts from the deck; not checked |

## Slide 8: performance

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| 0 cloud calls, every request (readout and log) | S8, S9, site counter, video | **not built** | *(20 Dec, SDK)* Holds only with cloud AI off, and it is on by default. The old screen (MainActivity, the launcher of the no-SDK APK) shows 'Bharosa network calls: 0' next to 'Cloud AI ON' (seen in the first Robolectric run of UiTest), because core/flow/Readout.header always appends VoiceClaims.NETWORK; every step-log line has "cloudCalls":0 (Step default, Meter.kt:43) even when the cloud answered. The Compose screen counts cloud requests (ui2/app/Session.kt netCalls). The tests below check a fixed string. Before, *(01b4722)* The header now says 'Bharosa network calls: 0' (VoiceClaims.NETWORK; ReadoutMeterTest.headerAlwaysSaysZeroBharosaNetworkCalls, VoiceClaimsTest.headerCountsOnlyBharosasOwnCalls) and Step.cloudCalls is always 0 (StepJsonEdgeTest.cloudCallsIsAlwaysZero); true because there is no INTERNET permission. It no longer claims the phone's speech service: with Android's recognizer the audio may leave the phone unless airplane mode is on. The deck and site still say '0 cloud calls'. Caveat: NAVIGATE's last fallback is an https maps search opened in another app, and the site's route scene shows 'Cloud calls 1' |
| Reference numbers: 236 ms Hindi decode, 45 tok/s Qwen3 NPU, 52 tok/s Gemma GPU, 34.6→47.5 °C | S8, S7 notes, site | **claim/plan only** | Public third-party figures; not reproduced here |
| Targets: < 1 s to hear, < 1 s to pick, 1 to 5 s to act | S8, site | **claim/plan only** | Targets; nothing measured on a phone. The keyword rung alone picks in milliseconds on the JVM (not a phone figure) |
| Model loads when the mic opens and unloads after 60 s idle | S8 | **built, phone-only (untested)** | Only the speech model: SherpaSpeechIn idleUnloadMs = 5 * 60_000 (5 min, not 60 s) at SherpaSpeechIn.kt:63; no LLM exists |
| 20 tasks back to back, battery and peak heat | S8, S13, site | **built, phone-only (untested)** | Meter summary is tested (ReadoutMeterTest); the run itself needs a phone |

## Slide 9: the demo

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| Judge breaks it: notifications off, Data Saver, DND, volume muted | S9, site | **built, phone-only (untested)** | Faults via tools/test/faults.ps1 (not run); recipes as above; ring volume 0 is CALLS_SILENT, media volume is VOLUME_UP |
| Judge says it in their own words | S9, site | **built + tested here** | RequestsCsvTest 80/81 on the builders' own requests (not judges' or elders' words); EmptyAndMixedTextTest |
| Bharosa checks the likely causes aloud and fixes the right one | S9, S11, video | **built, phone-only (untested)** | CALLS_SILENT orders DND, silent, vibrate, volume 0 and speaks the first (Sound.say); DATA_SAVER orders airplane, Data Saver, no network; detect line is spoken before the yes (FlowTest.yesPathFixesVerifiesAndSpeaks) |
| Target: under a minute | S9 | **claim/plan only** | Target |
| Compound request parsed: daily 8 PM alarm + Friday eye doctor from one sentence (Telugu, Hindi, English) | S9, site finale text, video | **built + tested here** | CompoundTest (12), CompoundEdgeTest (8), Round3CompoundTest (5 passing) incl. Roman Telugu, mixed script, and *(01b4722)* a Fix beside a Do (both, Do first); LadderTest.pickAllGivesTheCompound. BUG: a negated clause still runs ('set an alarm at 7 and don't turn on the torch' turns the torch on, Round3CompoundTest, @Ignore) |
| Compound request carried out on the screen (both read back for a yes) | S9, video | **built, phone-only (untested)** | *(01b4722)* The screen runs Flow with the Ladder, every request in the sentence, each with its own yes; the flow side is tested (IntegrationFlowTest, Round3CompoundTest.fixAndDoRunInTheFlowWithTwoYeses); maestro compound_slide9.yaml not run (no device) |
| Each read-back asks for a yes (alarm, calendar) | S9 | **built + tested here** | Alarm.ask, Event.ask (DoPlansTest.eyeDoctorOnFriday, CalendarDayEdgeTest.readBackNamesTheFullDateSoAWrongWeekIsCaught, AlarmTimeEdgeTest.spokenReadBackAroundMidnightAndNoon) |
| Video: asks only what is missing ('What time on Friday?') | video v1 and v2 | **built + tested here** | *(18 Dec)* FollowUp.kt: an alarm or calendar entry with no time asks for the time alone ('What time on Friday?'), keeps the day and title, then asks the usual yes with the full read-back; 'no' ends it, silence runs out, asked once (FollowUpTest 6, FollowUpFlowTest 11). *(19 Dec)* An answer typed in the request box now answers the question instead of starting a new request, and the slide 9 sentence through the real keyword picker asks the time only for Friday's visit. On the screen it is phone-only |
| Big screen: each step readout | S9, site | **built + tested here** | Readout.line (ReadoutMeterTest.readoutLineShowsTimeStageTextAndDuration), every stage recorded (FlowTest) |
| Big screen: live timer | S9, site | **built, phone-only (untested)** | Flow.elapsedMs tested (FlowTest, lines 316-320); the 100 ms ticker is in MainActivity (phone-only) |
| Big screen: tokens/s | S9, site | **built, phone-only (untested)** | *(18 Dec)* Status line now names the model when it is loaded and the HEARD step gives the model's reply time in ms. *(20 Dec, remake)* The readout gives output tokens per second, labelled an estimate where counted from the text (core/model TokenRate, TokenRateTest 4); the model reply is phone-only |
| Big screen: phone temperature | S9, site | **built, phone-only (untested)** | PhoneMeter battery temperature and thermal status (phone-only); header text tested |
| Mirror to a laptop / big screen | S9, site | **claim/plan only** | External tool; permission at the finale not confirmed (site says so) |

## Slide 10: why on the phone

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| Speech, planning and voice all run offline | S10, site, video | **built, phone-only (untested)** | Speech: phone-only (see S6); planning today is the keyword matcher (tested); voice out is Android TTS (phone-only); no model |
| Reads screens with contacts and messages, none uploaded; never acts inside banking apps | S10, S13 | **claim/plan only** | Bharosa reads no screens in version one; no banking check exists |
| Works through the phone's assistant role | S10 | **built, phone-only (untested)** | *(18 Dec)* Same as the side-key row: MainActivity answers ACTION_ASSIST and VOICE_COMMAND. Whether OriginOS lists Bharosa as a digital assistant without a VoiceInteractionService is not checked. *(20 Dec, remake)* It now has one (see the side-key row) |

## Slide 11: comparison

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| 'Built into the phone: Ready, as AppFunctions' | S11 | **not built** | No AppFunctions (see slide 5) |
| Comparison cell 'Spoken yes for risky steps, undo: Yes' (yes part) | S11 | **built + tested here** | Yes gate tested (slide 4 rows). *(01b4722)* The undo part is the slide 4 rows: flow logic built + tested here, on the screen built, phone-only |
| Competitor assessments (Gemini, Sahayak, PhoneOS AI, Kairo, AASRA) | S10, S11, site | **claim/plan only** | Team's assessment from public write-ups |

## Slide 12: impact

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| Fewer support calls, licensing, system feature for iQOO | S12, site | **claim/plan only** | Hypothesis (deck says so) |
| Try it with a few elders in Round 2 | S12, S13 | **claim/plan only** | Planned; no trial data in the repo |

## Slide 13: feasibility

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| Round 2: 5 fixes and 5 tasks end to end | S13 | **built, phone-only (untested)** | 10 recipes exist and compile; none has run on a phone |
| Test Qwen3 and Gemma on 30 Telugu and Hindi requests | S13, site | **not built** | *(18 Dec)* Gemma only now; needs the phone with the model file. tests/requests.csv (81 rows) runs the keyword rung only |
| Telugu speech tested with elderly speakers | S7, S13, site | **not built** | Not done (no recordings or results in the repo) |
| Finale: 10 fixes, 10 tasks, tuned to iQOO 16 Settings screens | S13 | **claim/plan only** | Plan |
| After the cup: Tamil, Kannada, Marathi; pilots | S13 | **claim/plan only** | Plan |
| Screen checked after each tap | S13 | **built, phone-only (untested)** | *(18 Dec)* TapJob checks the screen is unchanged before the press and reads the switch back after it, never presses twice (TapJobTest); verify says PASS only on the read-back (AppNotifTapTest). Not run on a phone |

## Slide 14: team

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| Team names, roles, contact | S14, S1 | **claim/plan only** | Still placeholders ([Member 1 name], [Team name], [Contact email]) in Bharosa_slide_text.md |

## 20 Dec remake (not on slides)

Hari's asks of 20 Dec, built on `build/remake` (five parts merged) and `remake/route`. Logic rows list the JVM tests that ran here (`gradle :core:test`); the Android side compiles here (`:appcheck:compileKotlin`, `:composecheck:compileKotlin`) but has not run on a phone.

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| Six more fixes (Bluetooth earphones, Wi-Fi, mic or camera blocked for an app, auto-rotate, keyboard language) and five more tasks (timer, reminder, open an app, call a family member, today's calendar): words, slots, decisions | Hari's ask, 20 Dec | **built + tested here** | core/match/MoreWords.kt, core/fix (Radio, Privacy, Rotate, Keyboard, Tasks): NewFixesTest 14, NewTasksTest 8, MoreWordsTest 9, rows in tests/requests.csv |
| Those eleven carried out on the phone after the yes; calling opens the dialer with the number, the person presses call | Hari's ask, 20 Dec | **built, phone-only (untested)** | Recipes.kt, recipes/Phone.kt (Intents, Settings panels, permission pages) |
| Embedding rung of the ladder: picker, examples per recipe, WordPiece tokenizer | Hari's ask, 20 Dec | **built + tested here** | core/embed: EmbeddingTest 11 |
| Embedding rung on the phone (ONNX Runtime) | Hari's ask, 20 Dec | **built, phone-only (untested)** | embed/OnnxEmbedder.kt; the runtime is compileOnly, so the APK reports "not available" until it is shipped (about 36 MB) |
| Scam checklist, AI-label check of a picture, screen-check verdict (the model can only add a warning) | Hari's ask, 20 Dec | **built + tested here** | core/check: ScamCheckTest 6, AiCheckTest 4, ScreenVerdictTest 7; CheckVerdictTest 3 |
| Share to Bharosa (message scam-checked, picture checked for AI labels) and "is this a scam?" on the screen behind the side key, with one screenshot for Gemma | Hari's ask, 20 Dec | **built, phone-only (untested)** | MainActivity.onShared, Session.onShared, assist/BharosaSession screen read; read in memory, nothing sent |
| Free-form answers from the model, parsed strictly | Hari's ask, 20 Dec | **built + tested here** | FreeAnswerTest 7 |
| Cloud AI, labelled on the status line and model screen, can be turned off, never used by the scam check | Hari's choice, 20 Dec | **built, phone-only (untested)** | model/CloudEngine.kt; pure parts in CloudAiTest 3; the only use of INTERNET |
| Reading aloud: long text in parts with back, next, pause and speeds; messages read without codes, passwords or bank alerts | Hari's ask, 20 Dec | **built + tested here** | core/read (ReaderTest 11), core/notify (ReadAloudTest 11) |
| Share > "Read aloud with Bharosa" and reading WhatsApp and SMS messages aloud (off by default, needs notification access) | Hari's ask, 20 Dec | **built, phone-only (untested)** | read/TextReader, notify/MessageReader, the ReadAloud activity-alias |
| Trusted people: who to ask by voice and the message to them | Hari's ask, 20 Dec | **built + tested here** | core/trusted: TrustedTest 11; TrustedAskTest 2 |
| Trusted people on the phone: picked from contacts, WhatsApp or SMS message prepared, the person presses Send | Hari's ask, 20 Dec | **built, phone-only (untested)** | trusted/AskTrusted.kt and the contact picker |
| Recordings: share a voice note, call recording or video; Bharosa says it can't tell AI from the sound, scam-checks words that came with it, reads AI labels in the file; "is this recording real?" by voice | Hari's ask, 20 Dec | **built + tested here** (rules); sheet and share phone-only | core/check/RecordingCheck (RecordingCheckTest 8), EntryRoutingTest |
| Send the recording itself to a trusted person (WhatsApp, else MMS, else the share menu; 64 MB limit with a spoken reason; private cache copy deleted after 30 min) | Hari's ask, 20 Dec | **built, phone-only (untested)** | trusted/AskTrusted, AskFileProvider, SharedMedia; core AskFiles (AskFilesTest 4) |
| Screen check's screenshot attached for a trusted person, only from screens with no code, card, account or password; kept 15 min | Hari's ask, 20 Dec | **built, phone-only (untested)** | access/ScreenCheck; core trusted/ScreenPicture |
| Stop words in three languages, Flow.stop, hold-to-talk timing, listening chimes | Hari's ask, 20 Dec | **built + tested here** | StopHoldEarconTest 12, MicGestureTest 3 |
| Stop by voice, hold to talk, chimes and a gentle buzz on silent, live words and voice level while listening | Hari's ask, 20 Dec | **built, phone-only (untested)** | voice/StopBus, voice/HoldToTalkTouch, voice/Earcons, voice/LiveSpeech |
| Today's activity read from the step log, with Undo | Hari's ask, 20 Dec | **built + tested here** | flow/ActivityLogTest 11, ui/ActivityLogTest 4; Undo goes through the Flow |
| Activity list on the screen, Undo tapped there | Hari's ask, 20 Dec | **built, phone-only (untested)** | StepLogFeed (Compose) and the old screen's list |
| Onboarding plan (accessibility first, then each permission with the cursor on the exact control), permission-dialog guides, setup items with progress | Hari's ask, 20 Dec | **built + tested here** | OnboardingPlanTest 16, PermissionGuidesTest 13, SetupItemsTest 8 |
| Onboarding on the phone: opens each page, points (never presses) at Allow, speaks the step, moves on when granted; downloads languages, voices and the Gemma file through the phone's own services | Hari's ask, 20 Dec | **built, phone-only (untested)** | setup/OnboardingController, access guide |
| Marks over any app: target frame, arrow, caption bubble; pointer rocks while it waits (off with reduced motion) | Hari's ask, 20 Dec | **built + tested here** | core/access/Marks.kt: MarksTest 9 |
| Those marks drawn in black and white over other apps | Hari's ask, 20 Dec | **built, phone-only (untested)** | access/Overlay.kt |
| New screens' words and logic: status chip, ask facts, task details, screen words, check verdicts | Hari's ask, 20 Dec | **built + tested here** | HomeStatusTest 4, ScreenWordsTest 3, TaskDetailsTest 2, AskFactsTest 1 |
| New Compose UI (Geist, black-and-white blueprint) type-checks and renders | Hari's ask, 20 Dec | **built + tested here** | `:composecheck:compileKotlin` (desktop Compose with Android stubs) and `:composecheck:previews` (17 PNGs) ran here; not an APK |
| Compose UI as the Gradle build's launcher, over the same Flow, voices and recipes | Hari's ask, 20 Dec | **built, phone-only (untested)** | ui2/app/ComposeMainActivity + Session, manifest overlay app/src/compose/AndroidManifest.xml; the no-SDK APK keeps the old screen |
| Choose your voice at onboarding: the phone's voices for the language as Voice 1, Voice 2… with Play and Use this voice, Slower / Normal / Faster, Get voice when none is installed; Settings > Voice changes it; the choice is used wherever Bharosa speaks | Hari's ask, 20 Dec | **built, phone-only (untested)** | *(20 Dec, remake/voice)* core/voice/VoiceChoice + VoiceWords (VoiceChoiceTest 16: ranking, no gender guessing, pace steps, saved-choice codec, 3 languages; VoiceChoiceEdgeTest 31 run here, 29 pass + 2 ignored product questions: duplicates, locale variants and 3-letter codes, chosen voice kept on the list, per-language choice, 0-9 digits); app/voice/SpokenVoice applied in Mouth, BharosaAccess, MessageReader, TextReader; ui2 setup step 2 of 6 and screens/Voice.kt (previews 44-48). Listing and playing the phone's voices not run on a phone |
| One main screen per build: one launcher, one side-key target, one "Check" and one "Read aloud" text share, one picture share | remake/route, 20 Dec | **built + tested here** | EntryRoutingTest 4 (lays the overlay over src/main the way the merger does), ComposeWiringTest 3 |
| Every way in (tile, floating mic, widget mic and shortcuts, assistant sheet, the accessibility service's way back) opens that build's main screen; the Compose screen takes the same extras and Share intents | remake/route, 20 Dec | **built, phone-only (untested)** | Entry.home / Entry.open, ui2/app/EntryIntents.kt. *(20 Dec, SDK)* EntryTest 7 ran on Robolectric: the Gradle build opens the Compose screen; words from the sheet are read back only with the process token (a forged intent's words and screen are dropped); unknown shortcut ids, blank and 2000-character words; clear() takes every extra off; a private or OTP screen is never pictured. Until Session takes an EntryRequest itself, words said in the sheet and widget shortcuts open listening, and Share > Read aloud falls back to the scam check |

## Demo site only (web-demo/ = bharosa-demo.vercel.app)

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| Site 'messages' scene flips WhatsApp notifications and battery 'Unrestricted' itself through accessibility | site | **built, phone-only (untested)** | *(18 Dec)* The notification switch is pressed by the accessibility service after the yes (rows above); *(18 Dec, later)* the battery Unrestricted step is guided (ring and spoken step), the person taps it |
| Site 'internet' scene turns airplane mode and Data Saver off itself | site | **not built** | The app cannot switch either (no public setter); it opens the page |
| Alarm and calendar wait for a spoken yes (the site runs both with no yes) | site alarm and calendar scenes | **built + tested here** | The app is stricter than the site: both wait for a yes (Risk, DoPlansTest.whichRecipesNeedAYes); the site differs from the app here |
| Site calendar: 'event found in CalendarContract', reminder 1 hour before | site | **built, phone-only (untested)** | *(18 Dec)* Event.verify reads CalendarContract.Instances within a minute of the start when the optional READ_CALENDAR is granted (first-run screen; read-only): PASS 'event found in CalendarContract', FAIL 'not saved yet' (DoPlansTest 3 new). No reminder: the new-event page takes none, and adding one would need WRITE_CALENDAR, which Bharosa does not ask for |
| Site route: nearest hospital named, directions started | site | **not built** | The app hands a geo: query to a maps app; it does not read the result |
| Big-button list read aloud when nothing is understood | site 'big-button list of the 20 recipes read aloud' | **built, phone-only (untested)** | 10 buttons drawn from Recipes.labels (ButtonsAndRiskTest.everyRecipeHasABigButtonLabelAndARecipe, everyTappedRecipeRunsAndFixesOnlyAfterAYesWhereNeeded); the list is not read aloud, only 'please tap your problem below' is spoken |
| Each fix reads the fault through a public Android API first | site | **built, phone-only (untested)** | detect() per recipe (Recipes.kt, recipes/Android.kt Read); decisions tested; reads phone-only |
| Site typed box handles ringer, text size, torch, screen dim | site | **not built** | Site's own matcher knows 6 scenes; typed 'my phone is not ringing', 'text is too small', 'turn on the torch', 'screen is too dark' all gave 'This prototype can't do that one yet' (headless run 17 Dec). The app handles all four |
| Site v1: 'Speech and planning run on the Snapdragon NPU' | site v1 (web-demo-v1/) | **claim/plan only** | Contradicts the deck (speech on the CPU) and the code; v1 is an old copy |
| First-run permissions screen (mic, DND access, modify settings) | app only (not on slides) | **built, phone-only (untested)** | ui/FirstRun.kt; *(20 Dec, SDK)* Robolectric UiTest.firstRunStepsThroughPermissionsAndStartOpensHome ran: it steps through all six permission titles with Skip/Next and Start opens home. Not run on a phone |

## Video sources only (video/source/bharosa.html, v2/p_js.txt)

| Feature | Where presented | Status | Evidence |
|---|---|---|---|
| 'Then it opens Settings and fixes it itself' (taps the switch) | video v1 and v2 (toggle shot) | **built, phone-only (untested)** | *(18 Dec)* Opens the page, shows a ring round the switch for 0.9 s (Overlay.kt, takes no touches), presses it, returns to Bharosa. Not run on a phone |
| 'Fixed offline, in seconds. One word undoes it.' | video | **built, phone-only (untested)** | *(01b4722)* Spoken undo is built, but it is the word and then a yes (review B1), not one word; the Undo button is one tap (slide 4 rows). Not run on a phone |
| Delete 240 old videos after a spoken yes; 'No, not now' → nothing deleted | video v1 | **built, phone-only (untested)** | *(18 Dec)* PHONE_FULL (slide 4 row) moves them to the bin after the yes and Android's own dialog, rather than deleting; StorageTest checks the spoken line ('240 videos older than a year, 9.0 GB'). 'No, not now' is NO (ConfirmEdgeTest) |
| Confirms aloud in Telugu what it did | video | **built, phone-only (untested)** | Alarm.done / Event.guide Telugu lines (needs native check); TTS phone-only |
| 'Speech recognised on the phone. Nothing is uploaded.' | video | **built, phone-only (untested)** | See slide 6 IndicConformer row. *(01b4722)* True only when the sherpa-onnx model for that language is on the phone; otherwise Android's recognizer listens and may upload unless airplane mode is on, and the app's own first-run screen now says so (VoiceClaims.MIC_WHY) |

S = slide in `Bharosa_slide_text.md`; site = web-demo/ (current); video = video/source.

