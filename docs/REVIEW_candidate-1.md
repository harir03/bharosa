# Review: candidate/1

Reviewer, 17 Dec 2026, worktree `worker/reviewer` at `candidate/1` (22380f5). Scope: `git diff origin/review/oss-scout-1...candidate/1 -- android .claude tools tests THIRD_PARTY_NOTICES.md .gitignore .github` (122 files, +12,170 lines), plus the docs that make claims about it (`android/README.md`, `docs/TEST_REPORT.md`, `docs/FEATURE_CHECKLIST.md`). Nothing here ran on a phone. Every Android finding comes from reading the code against the platform's documented behaviour. Each one marked "phone check" needs a device to confirm.

## Verdict: FAIL

There are five blocking findings. Each one is a small change, and once all five are fixed the candidate becomes PASS WITH FIXES. Two of them are about whether the phone changes only when the person really means it (B1, B2). One is a Fix recipe that breaks itself on a real phone (B3). One is a claim the judges will read on screen that the code doesn't back up (B4). One stops the APK building on the Windows laptop (B5).

Counts: **5 blocking, 16 should-fix, 10 nits.**

## Build I ran

```
cd android
PATH=/opt/gradle/bin:$PATH gradle --no-daemon -q --rerun-tasks :core:test :appcheck:compileKotlin
```

- Output: `No Android SDK found: building :core and :appcheck (compile check, not an APK)`. **EXIT=0**, 38 s wall time.
- JUnit XML (`android/core/build/test-results/test/`, 33 files): **230 tests, 0 failures, 0 errors, 7 skipped**. The 7 skipped are the tester's `@Ignore("BUG: ...")` tests: `AlarmTimeEdgeTest` relativeTimeIsNotAClockHour, aCountBeforeTheTimeIsNotTheHour, twelveAtNightIsMidnight; `CalendarDayEdgeTest` todaySaidByThePersonIsToday; `ConfirmEdgeTest` romanNahinIsANo, notNowIsNotAYes, doNotDoItIsNotAYes. These are the known bugs the matcher builder is fixing.
- `:appcheck:compileKotlin` passed. It is a type check against android-all API 35. It does not build an APK, merge the manifest or run Robolectric.
- To test the suspected bugs I ran probes in a throwaway copy at `/tmp/revscratch` (not committed). Their results are quoted below.

## What holds up (checked, no finding)

- **Flow yes gate** (`core/flow/Flow.kt`):
  - every Fix, and SET_ALARM and CALENDAR_ADD (`Risk.kt`), goes through `ask()`;
  - NO, UNCLEAR, a crash and a dropped request never reach `fix()`;
  - `once{}` and `current === r && r.pick === p` stop a late or doubled reply from acting on another request or another compound part;
  - `begin()` hides Yes/No and stops listening for a pending ask before a new request starts;
  - a part waiting on `verifyDelayMs` is dropped if a new request comes in.
- **Silence never acts.** In `MainActivity.askYes`, a blank voice answer keeps Yes/No up and waits for a tap.
- **Verify on return** (`Flow.back()`) only calls `verify()`. Every `verify` in `Recipes.kt` only reads.
- **No INTERNET permission, no networking code.** The only `java.net` use is `URLEncoder`. `:core` and `:appcheck` depend only on the Kotlin stdlib.
- **The 7 copied sherpa-onnx files are byte-identical** to `sherpa-onnx/kotlin-api/*.kt` at the pinned 543a4ad. I checked with `git show 543a4ad:…` in `/tmp/sherpa-src/sherpa-onnx` and `cmp`.
- **`gradle-wrapper.jar`** (sha256 `7d3a4ac4…6172`) is byte-identical to the jar that `/opt/gradle` 8.14.3 generates. I couldn't compare it against the official checksum because downloads.gradle.org is blocked here.
- **Torch** correctly needs no CAMERA permission.
- **`SherpaSpeechIn` threading looks right.**
  - Mic and ASR work stay on their own threads.
  - `AudioRecord` is released in `finally`.
  - The model unloads when idle.
  - A crash during model load is detected with a marker file.
- **`StepLog` writes off the main thread.**
- **`data_extraction_rules.xml`** uses valid domains (`root`, `file`, `database`, `sharedpref`, `external`) with `path="."`. That schema is right for Android 12+.

## Blocking

**B1.** `android/core/src/main/kotlin/app/bharosa/core/flow/Parts.kt:66-79` (`UndoWords`), with `Flow.kt:202` and `Flow.kt:424-456`
- **Problem:** any utterance of 4 words or fewer that contains `undo`, `वापस`, `wapas` or `వెనక్కి` runs undo straight away, with no yes. Probe results, all `isUndo = true`:
  - "don't undo", "undo nahi", "वापस मत करो", "mat wapas karo", "venakki vaddu" (each one says *don't*);
  - "whatsapp वापस चालू करो" (the person wants WhatsApp turned back **on**; the matcher alone would pick APP_NOTIFICATIONS);
  - "ghar wapas le chalo" (navigate home);
  - "call venakki cheyyi" (call back);
  - "wapas aa gaya".

  Undo puts back the *faulty* state: DND on, silent, ring volume 0, small font. So a negated or unrelated sentence can silence the phone again with no question asked.
- **Fix:**
  1. Don't treat it as undo when `Confirm.read(text) == NO` or when `Matcher.match(text) != null`.
  2. For spoken undo, ask first ("Shall I put Do Not Disturb back on?") through the same `ask()` path. The on-screen Undo button can stay one tap.
  3. Add these phrases as tests.

  This also answers the overseer's question: undo without a yes is acceptable for the explicit button, not for speech.
- **Owner:** app (core/flow).

**B2.** `android/core/src/main/kotlin/app/bharosa/core/Matcher.kt:314-343` (`Confirm.read`)
- **Problem:** the known fix (do not do it / haan nahin / ok not now) is in flight. The same flaw shows up in phrases that are not in the tester's list yet. Probe results, all **YES**:
  - "do it later"
  - "theek hai baad mein"
  - "sare tarvata" (sare + later)
  - "haan lekin abhi nahin"
  - "ha ha ha" (laughter, read as yes because "ha" is a yes word)

  Agglutinated Telugu negatives are not in the no list: "చేయొద్దు" and "cheyyoddu" come back UNCLEAR. That is safe, but they should be NO.
- **Fix:** while fixing the known cases, add to the no list (or as phrase rules) later/baad mein/tarvata/abhi nahin/ippudu kaadu, and the -oddu/-vaddu suffix stems. Treat a repeated "ha ha" as UNCLEAR. Add every phrase above to `ConfirmEdgeTest`.
- **Owner:** matcher (extends the in-flight fix; not a separate bug).

**B3.** `android/app/src/main/AndroidManifest.xml:47-55` (no `android:configChanges`), with `Recipes.kt:264` (`Apply.display` writes `FONT_SCALE`) and `MainActivity.kt:127-131`
- **Problem:** writing `Settings.System.FONT_SCALE` changes the configuration. Android then destroys and recreates every activity that doesn't declare `fontScale` in `configChanges`. So the TEXT_TOO_SMALL fix restarts Bharosa in the middle of its own request:
  - `onDestroy` calls `voices.release()`, which shuts TTS down, so "Done. The letters are bigger now" is cut off;
  - the readout lines (`lines`) are lost;
  - the new Activity has a new `Flow` whose `undoable` is empty, so saying "undo" or tapping Undo replies "I have not changed anything" even though the font was changed;
  - callbacks already posted (`port.later`, voice-thread `line()`) still run against the destroyed Activity.

  Any other config change (dark mode, display size) does the same mid-request. Phone check, but this is documented framework behaviour.
- **Fix:** either
  - declare `android:configChanges="fontScale|density|uiMode|locale|layoutDirection|orientation|screenSize|smallestScreenSize|screenLayout|keyboard|keyboardHidden|navigation"` on MainActivity, and re-apply text sizes yourself, or call `recreate()` once `flow.busy` is false; or
  - move `Flow`, the voices and the readout lines into an Application-scoped holder.

  Also add `main.removeCallbacksAndMessages(null)` in `onDestroy` (see S10).
- **Owner:** app.

**B4.** `android/core/src/main/kotlin/app/bharosa/core/flow/Readout.kt:38` ("Cloud calls: 0"), `MainActivity.kt:252` ("· Offline"), `ui/FirstRun.kt:53` ("listens only after you tap the big button, and nothing leaves the phone"), `Contracts.kt:37-45`, with `Voice.kt:56-58`
- **Problem:** when sherpa can't serve a language, speech in falls back to `SpeechRecognizer.createSpeechRecognizer()`, the system (usually Google) recognizer. That always happens for English, which has no sherpa model, and for Telugu and Hindi until the models are pushed.
  - `EXTRA_PREFER_OFFLINE` is only a hint: on a phone that's online, the audio can go to Google's servers.
  - `Ear.onError` also retries the system recognizer when the on-device one lacks the language (`Voice.kt:73-76`), which is exactly the Telugu case.
  - Meanwhile the header shows "Cloud calls: 0" as a constant, the status line shows "Offline", and the first-run screen says nothing leaves the phone.
  - "Listens only after you tap the big button" is also false: `askYes` opens the mic by itself after every question.

  The judges read these lines on the mirror. Lesson 1 of WINNERS_TEARDOWN is checkable claims.
- **Fix:** derive the line from the engine actually used:
  - with Engine.ANDROID and not on-device, show "Voice in: system recognizer, may use the internet unless airplane mode is on";
  - keep "Cloud calls: 0" only as "Bharosa's own network calls: 0 (no INTERNET permission)";
  - correct the first-run text in all three languages (needs native check).

  A stricter option is to use only `createOnDeviceSpeechRecognizer` and fall back to the big buttons.
- **Owner:** app (Readout/FirstRun/MainActivity), with voice (Ear).

**B5.** `android/settings.gradle.kts:40-49`
- **Problem:** `sdk.dir` is read as raw text from `local.properties`. Android Studio on Windows writes it escaped, e.g. `sdk.dir=C\:\\Users\\…\\Sdk`, so `file(sdkDir).isDirectory` is false. Then `:app` is not included unless `ANDROID_HOME` is set, and `.\gradlew.bat :app:assembleDebug` fails with "project 'app' not found", in a Studio sync too. The laptop is the only APK path: android/README.md:59 says GitHub's build is blocked by billing. Not run on Windows; this conclusion comes from reading the code.
- **Fix:**

  ```kotlin
  java.util.Properties().apply { file("local.properties").takeIf { it.exists() }?.reader()?.use(::load) }.getProperty("sdk.dir")
  ```

  Also print which SDK path was used.
- **Owner:** overseer.

## Should-fix

1. `core/fix/Sound.kt:63-97` and `core/fix/Display.kt:76-95`, with `app/.../Recipes.kt:142-156, 302-313`
   - **Problem:** the question names only the first cause ("Do Not Disturb is on … Shall I turn it off?"), but the fix changes every cause: DND off, ringer to normal, ring volume to 70%; brightness *and* screen timeout. The fix also re-reads the phone and re-decides after the yes, so it may apply changes the person never heard about.
   - **Fix:** say every planned change in the question ("…and the ringer is on silent. Shall I turn both on?"), and apply exactly the plan that was read out. CalendarAdd already does this with `readBack`.
   - **Owner:** recipes.
2. `core/match/Slots.kt:197`, with `core/Matcher.kt:254-266`
   - **Problem:** in a compound sentence without a joining word, an evening word *anywhere* in the sentence adds 12 hours to the alarm, and the calendar part loses its own time. Probes:
     - "subah 7 baje alarm lagao shukravar ko doctor ka appointment raat 8 baje" gives SET_ALARM 19:00;
     - "ఉదయం 6 కి అలారం పెట్టు శుక్రవారం సాయంత్రం డాక్టర్ అపాయింట్మెంట్" gives 18:00;
     - "alarm at 6 tomorrow morning add my eye doctor on friday evening" gives 18:00.

     The read-back before the yes is the only safety net, and B2 weakens it.
   - **Fix:** take the part of day nearest the number (same clause window), and give each recipe the slots nearest its own keyword.
   - **Owner:** matcher.
3. `core/Matcher.kt:246-268`
   - **Problem:** with a Fix and a Do in one sentence, one part is silently dropped. Probe: "turn off dnd and set alarm at 8" gives only SET_ALARM. The tester saw the opposite case.
   - **Fix:** return the dropped part as a note, and have the flow say "I'll do the alarm now; ask me about Do Not Disturb next."
   - **Owner:** matcher + app.
4. `core/flow/Flow.kt:405-420`, with `MainActivity.kt:168-182`
   - **Problem:** compound parts run in spoken order. "route to the hospital and set an alarm at 8 pm" probes as NAVIGATE then SET_ALARM:
     - Maps comes to the front, and then the alarm question is spoken over it;
     - Android 11+ gives a background app silence from the mic (while-in-use rule), so the spoken yes can't be heard;
     - the Yes/No buttons are hidden behind Maps;
     - the request waits until the next request cancels it.

     The same happens after CALENDAR_ADD opens the calendar. Phone check.
   - **Fix:** run parts that open another app last, or wait for `back()` (onResume) before asking the next part.
   - **Owner:** app.
5. `core/flow/Flow.kt:488`, with `app/.../Recipes.kt:135,147,160-170` (and the same pattern in every recipe)
   - **Problem:** undo has no expiry. It restores values recorded when the fix ran, even hours later and even if the person changed the setting since. If a later CALLS_SILENT fix returns early on a missing permission (`Recipes.kt:146`), `before` still holds the earlier request's state while the flow marks this request undoable.
   - **Fix:** expire undo after about 10 minutes, only revert fields still at the value Bharosa set, and clear `before` when a fix returns early.
   - **Owner:** recipes + app.
6. `core/fix/Sound.kt:117-122`
   - **Problem:** undo restores volume, then ringer, then DND, but decides on DND from `now`, which it read before the ringer change. On builds where setting the ringer to SILENT also switches DND on (ZenModeHelper's ringer delegate), the end state can differ from `before`. Phone check.
   - **Fix:** re-read after each step, or apply DND last and read once more before it.
   - **Owner:** recipes.
7. `app/.../Recipes.kt:372-387` (VolumeUp)
   - **Problem:** VOLUME_UP needs no yes, but raising STREAM_RING from 0 makes Android switch the ringer from vibrate/silent to normal. "I can't hear the ringing" picks VOLUME_UP ("can t hear" weighs 2). Undo restores the volumes, not the ringer mode.
   - **Fix:** either leave STREAM_RING alone when ringer ≠ NORMAL and say so, or record and restore the ringer mode in undo.
   - **Owner:** recipes.
8. `app/.../MainActivity.kt:351-356, 281-285`
   - **Problem:** `setOnEditorActionListener` fires for a hardware Enter key on both key-down and key-up. That's what typing through scrcpy on stage sends. So `go()` runs twice: the second call is `heard("")`, which cancels the first request and ends in NOT_HEARD. A blank Go tap also cancels a pending yes.
   - **Fix:** act only on `actionId == IME_ACTION_GO` or `event?.action == KeyEvent.ACTION_DOWN`, and ignore blank text in `go()`.
   - **Owner:** app.
9. `app/.../Voice.kt:112-117, 127`
   - **Problem:** `onStop` isn't overridden, so an utterance flushed by `QUEUE_FLUSH` never calls back and its callback stays in `pending` (a leak, and a hang if two speakers ever overlap). `say()` before TTS init skips speech without a word, so the first line after launch can be silent.
   - **Fix:** override `onStop` to call `finish(id)`; queue `say` calls until init and log "TTS not ready".
   - **Owner:** voice.
10. `app/.../ui/StepLog.kt:14-20`, with `MainActivity.kt:127-131, 160`
    - **Problem:** `onDestroy` doesn't remove posted callbacks. The 1.5 s alarm verify (`port.later`) or a voice-thread `line()` arriving after `onDestroy` calls `log.append()` after `io.shutdown()`. That throws `RejectedExecutionException` on the main thread, which crashes the app. To trigger it, press Back within 1.5 s of an alarm, or hit B3.
    - **Fix:** `main.removeCallbacksAndMessages(null)` in `onDestroy`, and have `append` ignore calls once `io.isShutdown` (catch `RejectedExecutionException`).
    - **Owner:** app.
11. `app/build.gradle.kts:13` (targetSdk 35), with `MainActivity.kt:305-397`
    - **Problem:** on Android 15+ (the iQOO 16 ships Android 16), targetSdk 35 forces edge-to-edge. The title runs under the status bar and the last buttons under the gesture bar. No insets are handled.
    - **Fix:** apply `WindowInsets` padding to the root ScrollView, or `fitsSystemWindows = true`.
    - **Owner:** app.
12. `core/fix/DoPlans.kt:242`, with `app/.../recipes/Android.kt:216-220`
    - **Problem:** NAVIGATE hands off to Maps (`geo:`, then `google.navigation:`). Last of all it opens `https://www.google.com/maps/...` in a browser. Bharosa itself makes no network call, so "0 cloud calls" stays true for Bharosa. But the route only works if the maps app has the internet, and on the airplane-mode stage it shows no route (or a browser error page). The https fallback adds nothing offline.
    - **Fix:**
      - drop the https fallback, or keep it with a readout line "handed to <app>; that app may use the internet";
      - word the deck as "Bharosa makes 0 network calls";
      - in airplane mode, demo the route only with offline maps downloaded, or leave it out.
    - **Owner:** recipes + overseer (deck).
13. `THIRD_PARTY_NOTICES.md:17-40`
    - **Problem:** sending the APK as the Round 2 prototype link distributes sherpa-onnx code (Apache-2.0 §4(a): recipients must get a copy of the licence) and, with jniLibs, ONNX Runtime (MIT: keep the copyright notice). The repo has no copy of either licence text next to the copied files, and the app has no notices screen.
    - **Fix:** add `third_party_licenses/` (Apache-2.0 text, ONNX Runtime MIT notice, Silero MIT) and an "Open-source notices" button that shows them from assets, before the APK goes out.
    - **Owner:** overseer + app.
14. `tools/models/fetch_models.sh:97-106` (and `.ps1:91-95`)
    - **Problem:** when the GitHub API reports a different sha256 for the JNI archive, the script prints a WARNING and then *uses the API's value*, so a replaced asset is accepted. `silero_vad.onnx` is checked by size only. The Hugging Face models are fetched at whatever `main` points to on the day, with hashes from that same listing (trust on first use, not pinned).
    - **Fix:**
      - fail when the hash differs from `JNI_KNOWN_SHA` unless `FORCE=1`;
      - pin silero's sha256 after one fetch;
      - after the first `list`, commit the HF revision sha and file oids into the script.
    - **Owner:** voice.
15. `app/.../voice/SherpaSpeechIn.kt:99-108`, with `Voices.kt` `AutoSpeechIn`
    - **Problem:** `choice()`, `available` and `engineFor()` list the model folders and read the marker file on the main thread, from onCreate, onResume, the language buttons, every listen and every askYes. That's small IO, but it's in the tap-to-listen path.
    - **Fix:** cache the lookup and refresh it on onResume, on a background thread.
    - **Owner:** voice.
16. Claims in docs: `android/README.md:3,5-18,24,38,54,63,69` and `docs/TEST_REPORT.md:3,24,84`
    - **Problem:**
      - the README says "A small Kotlin app that really works" and "What works in 0.1", but nothing has run on a phone;
      - "Only the core tests have been run so far (10 tests…)" is stale (230 now);
      - "Day 2 swaps in IndicConformer" is stale (the code is in);
      - the Do table lacks calendar and route;
      - "CI builds a debug APK on every push" contradicts the billing lock at line 59;
      - the laptop steps say `git checkout round2-android`;
      - TEST_REPORT counts 196 tests at 8c4303b and says MainActivity has no ladder, undo or compound. Both are stale: 230 tests, and the wiring has since been merged (c7774cb, 8f529e8).
    - **Fix:**
      - retitle the README to "Built, not yet run on a phone";
      - mark each table row phone-only, untested;
      - update the counts and branch;
      - have the tester re-run the report on 22380f5;
      - wherever the deck quotes the request CSV figure (98.5%), say that the builders wrote those 68 rows themselves.
    - **Owner:** overseer + tester.

## Nits

1. `app/.../recipes/Android.kt:204`: `putExtra(EXTRA_DAYS, ArrayList(p.days))` resolves to the `Serializable` overload. It works after parcelling, but `putIntegerArrayListExtra` is the type AlarmClock documents. Owner: recipes.
2. `core/fix/DoPlans.kt:125-133`: alarm verify reports PASS when *any* alarm is due at that minute, so a pre-existing alarm at the same time reads as ours. Readout wording: "an alarm at that time is set". Owner: recipes.
3. `app/.../Voice.kt:128-131`: when no Telugu or Hindi voice is installed, the Indic text is spoken by the default (English) voice, which comes out garbled. Show the caption only and say so in the readout. Owner: voice.
4. `AndroidManifest.xml:40-50`: no `android:icon`. `screenOrientation="portrait"` is ignored on large screens at targetSdk 35 and gives a lint warning. Owner: app.
5. `.github/workflows/android.yml`: CI doesn't run `:app:testDebugUnitTest` or `:app:lint`, which hold the only Robolectric checks. Add both when CI is unblocked. Owner: overseer.
6. `android/gradle/wrapper/gradle-wrapper.properties`: add `distributionSha256Sum` for gradle-8.14.3-bin.zip. Owner: overseer.
7. Hindi and Telugu lines without a `needs native check` marker: about 158 lines, mostly in `Sound.kt`, `Network.kt`, `Display.kt`, `Common.kt`, `Flow.kt:529-544` and `Recipes.kt:91-98`. The tester's table in TEST_REPORT lists them, and FACTORY rule 8 asks for markers. Owners: each file's builder.
8. `app/.../Voice.kt:57`: `onDevice && Build.VERSION.SDK_INT >= 31` repeats a check `onDevice` already includes. Owner: voice.
9. `core/Matcher.kt:316`: "karo" is a yes word, so "band karo" reads YES. In context ("shall I turn it off?") that's arguably right, but it's worth a native speaker's check. Owner: matcher.
10. `core/fix/Display.kt:72`: with auto-brightness on, "screen too dark" reads "looks fine" and stops there. Offer the brightness page. Owner: recipes.
