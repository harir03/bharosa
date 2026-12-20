# Bharosa test report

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
