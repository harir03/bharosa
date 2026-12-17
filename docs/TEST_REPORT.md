# Bharosa test report

Tester, run on the cloud computer on **2026-12-17 10:47 UTC**, branch `worker/tester` (based on `candidate/1` at `8c4303b`, all four builders merged, plus the tester's own test commits). Nothing here ran on a phone.

> **Update, 17 Dec (app builder, review should-fix 16).** The counts and the `MainActivity` note below are from `8c4303b` and are stale. On `worker/app` (after the review B1/B3/B4 fixes, on top of `candidate/1` at `86e3bce`) the same command gives **260 tests, 0 failures, 0 errors, 0 skipped** (the 7 `@Ignore` bugs were fixed and un-ignored by the matcher builder before `86e3bce`). `MainActivity` now runs the Ladder, compound requests, spoken and button undo, and sherpa-onnx speech in when its model is present (merged in `c7774cb`, `8f529e8`). The header now reads "Bharosa network calls: 0", so `tools/test/maestro/_start.yaml` and `fix_calls_dnd.yaml` (which wait for "Cloud calls: 0") need updating, and a spoken undo now asks a yes first. The tester should re-run this report on the next candidate.

## What this environment can and cannot run

- **Can:** the pure-Kotlin module `:core` with its JUnit tests, and `:appcheck`, which compiles the app's Kotlin sources against the Robolectric android-all jar (a compile check only).
- **Cannot:** there is no Android SDK, and Google's Maven (`dl.google.com`) is blocked by the network here (403 during this run). So there is **no APK, no emulator, no Robolectric run** (the app tests in `android/app/src/test/` — `ServicesTest`, `UiTest`, `SoundRecipeTest`, `IntentsTest`, `VoicesTest` — did not run), **no Maestro run**, no merged manifest and no `aapt` check.

## Command

```
cd android
PATH=/opt/gradle/bin:$PATH gradle --no-daemon -q --rerun-tasks :core:test :appcheck:compileKotlin
```

Gradle 8.14.3, Kotlin 2.0.21 (Gradle's embedded). Gradle printed `No Android SDK found: building :core and :appcheck (compile check, not an APK)`. Exit code 0; `:appcheck:compileKotlin` passed.

## Result: 196 tests, 0 failures, 0 errors, 7 skipped

Counts from `android/core/build/test-results/test/*.xml`. Before the tester's tests the suite had 144 tests, all passing (same command, same day). The 7 skipped are the tester's `@Ignore("BUG: ...")` tests below; each failed when run without `@Ignore`.

| Class | Tests | Failures | Errors | Skipped |
|---|---|---|---|---|
| app.bharosa.core.CompoundTest | 9 | 0 | 0 | 0 |
| app.bharosa.core.ConfirmStaysStrictTest | 1 | 0 | 0 | 0 |
| app.bharosa.core.ConfirmTest | 3 | 0 | 0 | 0 |
| app.bharosa.core.LadderTest | 9 | 0 | 0 | 0 |
| app.bharosa.core.MakeCallTest | 2 | 0 | 0 | 0 |
| app.bharosa.core.MatcherTest | 7 | 0 | 0 | 0 |
| app.bharosa.core.RequestsCsvTest | 2 | 0 | 0 | 0 |
| app.bharosa.core.SlotsTest | 6 | 0 | 0 | 0 |
| app.bharosa.core.StepTest | 1 | 0 | 0 | 0 |
| app.bharosa.core.fix.AppNotifTest | 9 | 0 | 0 | 0 |
| app.bharosa.core.fix.DisplayTest | 4 | 0 | 0 | 0 |
| app.bharosa.core.fix.DoPlansTest | 20 | 0 | 0 | 0 |
| app.bharosa.core.fix.NetworkTest | 7 | 0 | 0 | 0 |
| app.bharosa.core.fix.SoundTest | 13 | 0 | 0 | 0 |
| app.bharosa.core.flow.FlowTest | 24 | 0 | 0 | 0 |
| app.bharosa.core.flow.ReadoutMeterTest | 6 | 0 | 0 | 0 |
| app.bharosa.core.qa.AlarmTimeEdgeTest | 7 | 0 | 0 | 3 |
| app.bharosa.core.qa.ButtonsAndRiskTest | 7 | 0 | 0 | 0 |
| app.bharosa.core.qa.CalendarDayEdgeTest | 7 | 0 | 0 | 1 |
| app.bharosa.core.qa.CompoundEdgeTest | 8 | 0 | 0 | 0 |
| app.bharosa.core.qa.ConfirmEdgeTest | 8 | 0 | 0 | 3 |
| app.bharosa.core.qa.EmptyAndMixedTextTest | 8 | 0 | 0 | 0 |
| app.bharosa.core.qa.MaestroFlowTextTest | 3 | 0 | 0 | 0 |
| app.bharosa.core.qa.StepJsonEdgeTest | 4 | 0 | 0 | 0 |
| app.bharosa.core.voice.ListeningTest | 8 | 0 | 0 | 0 |
| app.bharosa.core.voice.ModelLayoutTest | 13 | 0 | 0 | 0 |
| **Total** | **196** | **0** | **0** | **7** |

The 52 tests under `app.bharosa.core.qa` are the tester's (`android/core/src/test/kotlin/app/bharosa/core/qa/`). They test the main code only through its public API; no main code was changed.

### Request CSV (keyword rung only), from `RequestsCsvTest`

```
en: 20/21 = 95.2%
hi: 23/23 = 100.0%
te: 24/24 = 100.0%
overall: 67/68 = 98.5%
```

The one miss is en-20, "I am not getting any sound when my daughter phones me", which expects CALLS_SILENT and gets no match. The 68 rows were written by the builders, not by elders or native speakers, so this is a regression check, not an accuracy figure.

## Bugs found (tests marked `@Ignore("BUG: ...")`)

| # | What happens | Where | Test |
|---|---|---|---|
| 1 | `Confirm.read("do not do it")` and `"please do not do it"` return **YES**: "do it" is a yes phrase and "not" is not a no word. Bharosa would change settings after the person said not to. **Most serious.** | `android/core/src/main/kotlin/app/bharosa/core/Matcher.kt:315-319` (yes list), `:320-324` (no list) | `ConfirmEdgeTest.doNotDoItIsNotAYes` |
| 2 | `"haan nahin"` and `"theek hai, nahin"` return **YES**: the common Roman spelling "nahin" is not a no word. | `Matcher.kt:320-324` | `ConfirmEdgeTest.romanNahinIsANo` |
| 3 | `"ok, not now"` and `"okay, later"` return **YES**. | `Matcher.kt:320-324` | `ConfirmEdgeTest.notNowIsNotAYes` |
| 4 | "12 at night", "रात 12 बजे", "రాత్రి 12 గంటలకు" give **12:00 (noon)**, not 00:00. | `android/core/src/main/kotlin/app/bharosa/core/match/Slots.kt:197-198` | `AlarmTimeEdgeTest.twelveAtNightIsMidnight` |
| 5 | "remind me to take 2 tablets at 8 pm" gives **14:00**: the first 1-2 digit number is taken as the hour. | `Slots.kt:180-182` | `AlarmTimeEdgeTest.aCountBeforeTheTimeIsNotTheHour` |
| 6 | "remind me in 10 minutes" gives an alarm at **10:00**. | `Slots.kt:180-182` | `AlarmTimeEdgeTest.relativeTimeIsNotAClockHour` |
| 7 | "doctor appointment today at 5 pm" is booked for **tomorrow**: the matcher never fills day=TODAY/TOMORROW, though `Event` accepts TODAY. | `Slots.kt:79-83`; `android/core/src/main/kotlin/app/bharosa/core/fix/DoPlans.kt:185` | `CalendarDayEdgeTest.todaySaidByThePersonIsToday` |

Behaviour that is recorded by passing tests and is not a bug, but the overseer should know:

- "no problem, go ahead" reads as NO (the safe side) — `ConfirmEdgeTest`.
- A Fix and a Do in one sentence give only the Fix; the Do is dropped with nothing said ("calls are not ringing and set an alarm at 6" → CALLS_SILENT only) — `CompoundEdgeTest`.
- "cant" without an apostrophe is not recognised ("I cant read, the text is too small" → no match; the same with "can't" → TEXT_TOO_SMALL). Found while writing the Maestro text-size flow.
- (Stale, see the update at the top.) `candidate/1` `MainActivity.kt` builds `Flow(port, MatcherPicker::pick)`: no Ladder, no compound request, no undo button or spoken undo, and speech in is `Ear` (Android SpeechRecognizer), not the sherpa-onnx recognizer. The app builder is wiring these in parallel; re-test after that merge.

## Maestro flows: written, NOT RUN (no device)

15 files in `tools/test/maestro/` (`_start.yaml` plus one per Fix and Do recipe, `compound_slide9.yaml`, `refusal_no.yaml`, `unclear_request.yaml`). Each starts with `# NOT RUN HERE: NO DEVICE.` `MaestroFlowTextTest` (JVM, passing) checks that every flow's typed request picks the expected recipe through `Matcher.matchAll`, and that every caption a flow waits for matches a string in the code. `compound_slide9.yaml` is expected to fail on `candidate/1` (no compound on screen). The old template `fix_dnd.yaml` had the wrong appId (`in.bharosa.app`) and a button that does not exist; it was removed. How to run them: `tools/test/README.md`.

## Static checks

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

236 source lines carry Devanagari or Telugu text; 78 of them have a `needs native check` marker on the same line. Unmarked lines per file (some are covered by a block or file-header marker, as noted):

| File | Unmarked lines |
|---|---|
| `app/.../MainActivity.kt` | 3 (305, 322, 324) |
| `app/.../Recipes.kt` | 11 (91-98, 331, 339, 386) |
| `app/.../Voice.kt` | 2 (22, 23: language labels) |
| `app/.../ui/FirstRun.kt` | 1 (51) |
| `core/Matcher.kt` | 23, plus 21 under a nearby block marker |
| `core/fix/AppNotif.kt` | 2 (86, 87) |
| `core/fix/Common.kt` | 6 (45, 46, 50, 51, 55, 56) |
| `core/fix/Display.kt` | 11 (49-51, 60, 64, 65, 85, 87-89, 105) |
| `core/fix/DoPlans.kt` | 3 (80, 248, 249) |
| `core/fix/Network.kt` | 9 (88, 89, 91, 92, 94, 95, 99, 100, 105) |
| `core/fix/Sound.kt` | 9 (83, 84, 86, 87, 92, 93, 95, 96, 99) |
| `core/fix/Spoken.kt` | 4 (31, 35, 37, 38), plus 7 under a block marker |
| `core/flow/Flow.kt` | 7 (334, 335, 339, 340, 342, 345, 346) |
| `core/match/Slots.kt` | 39, under a file-header marker only |

No native speaker has checked any of these.

## Demo site (headless Chromium)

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

- No APK, emulator, Robolectric, Maestro or phone run; every "phone-only" row in the checklist is untested.
- No merged-manifest or `aapt` check of the real `:app`.
- Live site matched by content, not byte for byte.
- No native-speaker review of Hindi or Telugu.
- Spoken unclear answers ("hmm", silence) can only be tested by hand on a phone.
