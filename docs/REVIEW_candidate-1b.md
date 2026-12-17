# Re-review: candidate/1 (fixes since 22380f5)

Reviewer, 17 Dec 2026. Worktree `worker/reviewer` at `candidate/1` = 01b4722. Scope: `git log 22380f5..candidate/1` (15 commits) and `git diff 22380f5..candidate/1` (34 files, +1,415 / −138). The earlier review is `docs/REVIEW_candidate-1.md`. Nothing here ran on a phone. Findings marked "phone check" come from reading the code against the platform's documented behaviour.

## Verdict: FAIL

B1 to B5 are fixed, and the fixes open no new hole in the yes gate. But re-running the probes found two more ways a "no" or an unclear answer can act. Both were already there at 22380f5 and I missed them the first time:

- **B6:** a sentence that says *don't* still runs a Do that needs no yes.
- **B7:** a reply that asks "what?" next to "haan" is read as YES.

They are in the same class as B1 and B2, so for consistency they block too. Each is a small matcher change. Once both are fixed, the candidate is **PASS WITH FIXES**.

Counts: **2 new blocking** (B6, B7), **4 new should-fix** (N1 to N4), **7 new nits**. Of the earlier 16 should-fix, 4 are fixed, 2 partly fixed and 10 still open.

## Build I ran

```
cd android
PATH=/opt/gradle/bin:$PATH gradle --no-daemon -q --rerun-tasks :core:test :appcheck:compileKotlin
```

- Output: `No Android SDK found: building :core and :appcheck (compile check, not an APK)`. **EXIT=0**, 40 s.
- JUnit XML in `android/core/build/test-results/test/` (40 files): **271 tests, 0 failures, 0 errors, 0 skipped.** This matches the overseer's figure.
- The 7 `@Ignore("BUG")` tests from the first review are now un-ignored and pass.
- `:appcheck:compileKotlin` passed. It is a type check against android-all 35. No APK was built, no manifest was merged and no Robolectric test ran.
- Probes: I ran them from a throwaway copy at `/tmp/revscratch2` (`git archive candidate/1 android tests`), in test files `RevProbe.kt` and `RevProbe2.kt`. They are not committed. Results are quoted below.

## B1 to B5

| # | Status | Evidence |
|---|---|---|
| B1 spoken undo with no yes | **fixed** | See below. |
| B2 Confirm reads deferral or laughter as YES | **fixed** | See below. |
| B3 FONT_SCALE recreates the Activity mid-request | **fixed in code, phone check** | See below. |
| B4 "Cloud calls: 0", "Offline" and "nothing leaves the phone" on screen | **fixed on screen; docs partly** | See below. |
| B5 `sdk.dir` read as raw text | **fixed** | See below. |

**B1 (fixed).**
- All 9 of my earlier probes now give `isUndo = false`. The 21 plain forms in three languages still give true (`SpokenUndoTest`).
- `Flow.askUndo` (Flow.kt:435) names the change and goes through the same `gate()` as a fix.
- Flow probes on the gate:
  - **Stale undo question, then a new request** (torch): the old ask is dropped (`stopAsking`, CANCELLED). A late "yes" delivered to the old callback does nothing. `canUndo` stays true.
  - **Undo question pending, then the Undo button is tapped:** the question is cancelled and the button's undo runs once. A late "yes" does nothing.
  - **"ha ha ha", or "no", in answer to the undo question:** nothing is undone and undo stays available.
  - **"undo" said in answer to a fix question:** UNCLEAR, nothing changes.
  - **"undo" right after a torch request:** it asks about the Torch, not an older Do Not Disturb change. `undoable` follows the last request that ran a fix.
- No new hole. Two weaker points remain: a question left pending never expires (N1), and the question doesn't say what will happen (N2).

**B2 (fixed).** Results of the earlier probes:
- **NO:** "do it later", "theek hai baad mein", "sare tarvata", "haan lekin abhi nahin", "sare kaani ippudu kaadu", "cheyyoddu", "చేయొద్దు", "pettoddu", "పెట్టొద్దు".
- **UNCLEAR:** "ha ha ha", "haha", "हा हा", "हाहा", "హహహ".
- **The laughter rule leaves real yeses alone.** These all stay YES: "haan", "ha", "हाँ", "हां", "हा", "haan haan", "हाँ हाँ", "हां हां", "ha haan", "haan ha", "han han", "ha karo", "ha ji", "ha bhai", "avunu avunu", "sare sare".
- The one false UNCLEAR is "ha ha karo do" / "हा हा करो". That errs on the safe side (nit 1).

**B3 (fixed in code, phone check).**
- `configChanges` now includes `fontScale|density|uiMode|…` (AndroidManifest.xml:54).
- `onConfigurationChanged` (MainActivity.kt:130) rebuilds the views. It keeps the caption, the typed text and whether Yes/No is showing. `Flow`, `awaiting`, the voices and `lines` live on the Activity, so they survive.
- If a yes is pending during the rebuild, the new Yes/No buttons call `deliver()`, which reads the same `awaiting`. A listen that is already running delivers to that same field. Nothing acts twice, and nothing acts without a yes.
- `onDestroy` now:
  - sets `destroyed`;
  - calls `removeCallbacksAndMessages(null)`;
  - clears `awaiting`.
- `later`, `say`, `askYes`, `line` and the listen callback all check `destroyed`.
- Not covered: `fontWeightAdjustment` (the bold-text setting, API 31+) is missing from `configChanges` (nit 6). Bharosa never writes it.

**B4 (fixed on screen; docs partly).**
- The header now reads `VoiceClaims.NETWORK` = "Bharosa network calls: 0".
- The status line comes from the engine actually chosen: "phone's speech service (Android), may use the internet unless airplane mode is on", or "on this phone (sherpa-onnx), audio stays on the phone". It ends "No INTERNET permission".
- The HEARD step and the mic-for-a-yes note name the engine that heard.
- The first-run text now says the mic also opens by itself, and that the speech service may use the internet. Hindi and Telugu are marked `needs native check`.
- `AutoSpeechIn` has no sherpa-to-Android fallback inside a listen, so `engineKind` is the engine that really heard.
- The same claims are still in docs and in the Maestro flows (N3, N4).

**B5 (fixed).** `settings.gradle.kts:41-43` loads `local.properties` with `java.util.Properties`, so `C\:\\Users\\…` unescapes correctly. Not run on Windows. It still doesn't print which SDK path it used (nit 7).

## Should-fix touched by these commits

| # | Status | Evidence |
|---|---|---|
| 2 part-of-day word anywhere | **fixed** | See below. |
| 3 Fix beside a Do dropped | **partly** | See below. |
| 8 double Enter, blank Go | **fixed** | See below. |
| 9 TTS init and `onStop` | **fixed (phone check)** | See below. |
| 10 log after `onDestroy` | **fixed** | See below. |
| 16 stale claims in docs | **partly** | See below. |

**S2 (fixed).** Re-ran the three probes:
- "subah 7 baje alarm lagao shukravar ko doctor ka appointment raat 8 baje" gives SET_ALARM 07:00 and CALENDAR_ADD FRIDAY 20:00.
- The Telugu sentence gives 06:00.
- "alarm at 6 tomorrow morning add my eye doctor on friday evening" gives 06:00.
- Also correct: "12 at night" is 00:00, "in 10 minutes" gives `inMinutes=10`, and "6 30 pm" is 18:30.

**S3 (partly).**
- A Fix beside a Do now returns both, Do first. Each part keeps its own ask:
  - "turn off dnd and set alarm at 8": alarm yes, then DND asked; a "no" leaves DND alone.
  - "torch on and calls not ringing": torch, then a DND yes.
  - **No Fix part ever acts without a yes.** Every Fix goes through `ask()`, because `Risk.needsYes` is true for every FIX.
- Still open:
  - **Two Fixes in one sentence still drop one, and nothing is said.** "wifi not working and phone is silent" gives CALLS_SILENT only. The "note the dropped part" half of the fix wasn't done.
  - **The Fix now runs after Dos that open another app.** "route to the hospital and turn off dnd" gives NAVIGATE then CALLS_SILENT. So should-fix 4 (a question spoken over Maps or Calendar, the mic possibly blocked in the background, Yes/No hidden) now covers Fix parts too. That's still safe, because nothing acts without the yes, but the part will usually stall.
  - **A negated Fix clause is now asked.** "set alarm at 8, don't turn off dnd" asks "shall I turn it off?". It's gated, so not a hole, but see B6.

**S8 (fixed).** `TypedInput.sends` sends a hardware Enter once, on key down; TextView's key-up call arrives as ACTION_UP and is ignored. A blank box or blank Go returns early and no longer cancels a pending yes.

**S9 (fixed, phone check).**
- `onStop` and `onError(id, code)` now call `finish()`.
- Lines said before TTS init are queued and spoken with QUEUE_ADD once it is ready.
- Init state is changed only on the main thread.
- `shutdown` clears `pending`.
- A flushed utterance now calls back, but `Flow.speak` ignores that when `current !== r`, so a stale request can't move forward.

**S10 (fixed).** `removeCallbacksAndMessages(null)` runs in `onDestroy`. `StepLog.append` returns when `isShutdown` and catches `RejectedExecutionException`.

**S16 (partly).** Fixed:
- android/README.md: "Built, not yet run on a phone"; rows marked phone-only; calendar and route rows added; the CI line and the branch line corrected.
- TEST_REPORT has an update note.
- TEST_REPORT:66 and FEATURE_CHECKLIST:34 note that the CSV rows were written by the builders.

Still stale: see N3 and N4.

## New findings

### Blocking

**B6.** `android/core/src/main/kotlin/app/bharosa/core/Matcher.kt:181` (`match`), with `:249` (`matchAll`), `:278` (`combine`) and `core/fix/Risk.kt:13`
- **Problem:** the matcher ignores negation, and TORCH_ON, VOLUME_UP and NAVIGATE run with no yes. So a sentence that says *don't* does the thing at once. Probe results:
  - "don't turn on the torch", "torch mat jalao" and "torch vaddu" give TORCH_ON;
  - "volume mat badhao" and "do not increase the volume" give VOLUME_UP;
  - "set alarm at 8 and don't turn on the torch" gives SET_ALARM + TORCH_ON;
  - "set alarm at 8 and do not change the volume" gives SET_ALARM + VOLUME_UP.

  VOLUME_UP raises STREAM_RING. Coming from 0, that also switches a silent or vibrate phone to a normal ring (should-fix 7). So "volume mat badhao" in a hospital makes the phone ring loudly. It breaks the skill's rule 3 ("no never acts"). A judge testing a refusal on stage would see it at once.
  - For Fix and yes-gated Do parts it is only a wrong question. "set alarm at 6, no need to turn off dnd" asks to turn DND off, and "don't set an alarm" starts SET_ALARM.
  - This was already true at 22380f5; the Fix+Do rule (cfddab4) widens it to Fix clauses.
- **Fix:**
  1. Per clause, drop a **Do** match when the clause holds a refusal word: don't / do not / never / no need, मत / mat / nahi chahiye / ज़रूरत नहीं, వద్దు / vaddu / -oddu / -vaddu endings, అక్కర్లేదు.
  2. Drop a **Fix** clause only for a refusal of the action ("don't turn off", "mat band karo"). Leave alone the "not" that describes a fault ("calls not ringing", "nahi aa rahe", "రావట్లేదు").
  3. Reuse `Confirm`'s `no` list and `noEndings` for the refusal words, but not "not" or "nahi" on their own.
  4. When every clause is dropped, say "Okay, I won't" and do nothing.
  5. Add the probes above as tests, and keep "calls not ringing" a CALLS_SILENT test.
- **Owner:** matcher.

**B7.** `android/core/src/main/kotlin/app/bharosa/core/Matcher.kt:429-443` (`Confirm.read`)
- **Problem:** a reply that asks the question back is read as **YES** when it contains a yes word. Probe results, all YES:
  - "haan? kya?" and "हाँ? क्या?" (recognizers drop the "?", so it arrives as "हां क्या");
  - "ha kya bola";
  - "yes? what?";
  - "ok what did you say";
  - "avunu emi";
  - "sare enti".

  Among elders, "हाँ?" and "ఆ?" usually mean "pardon?", and these users are the ones who mishear. So an unclear answer acts. This is B2's class, and it was already there at 22380f5.
- **Fix:**
  1. Before the yes check, return UNCLEAR when a token or phrase asks the question back: what, sorry, pardon, repeat, again, kya, क्या, kya bola, क्या बोला, phir se bolo, samjha nahi (already NO through nahi), emi, ఏమి, emiti, ఏమిటి, enti, ఏంటి, malli cheppu, మళ్ళీ చెప్పు.
  2. Keep "haan kar do" and "theek hai" as YES.
  3. Add the probes as tests.
  4. The Hindi and Telugu words need a native check.
- **Owner:** matcher.

### Should-fix

**N1.** `core/flow/Flow.kt:321` (`gate`), with `MainActivity.kt:209` (`askYes`)
- **Problem:** a pending ask, whether a fix question or the new undo question, never expires. Silence keeps Yes/No on screen until the next request. If the elder walks away, a tap much later by someone else runs the fix, or puts back DND, silent or a small font, on a phone whose state may have changed since.
- **Fix:** end the ask as UNCLEAR after about 60 to 120 s, via `port.later`, guarded by `current === r`. Hide Yes/No and say nothing changed.
- **Owner:** app (core/flow).

**N2.** `core/flow/Flow.kt:600` (`undoQuestion`)
- **Problem:** the question says "Shall I undo my last change (Call ringing) and put it back the way it was?". It doesn't say what "the way it was" means: calls silent again, Do Not Disturb on, small letters. The person agrees without knowing the effect.
- **Fix:** have each recipe's undo give a one-line preview ("Calls will be silent again"), and read that out. Needs a native check.
- **Owner:** app + recipes.

**N3.** Claims in docs: `README.md:23`, `docs/FEATURE_CHECKLIST.md:29,122`, `android/README.md:71`, `docs/TEST_REPORT.md:83`
- **Problem:**
  - The top-level README still says "nothing the elder says leaves the phone". That's false whenever the phone's speech service hears, which is always the case for English.
  - FEATURE_CHECKLIST:122 still says "the header always says 'Cloud calls: 0'" and cites `ReadoutMeterTest.headerAlwaysSaysZeroCloudCalls`. Both the header and the test name have changed.
  - android/README:71 says 260 tests; the candidate has 271.
  - TEST_REPORT:83 says "A Fix and a Do in one sentence give only the Fix". cfddab4 changed that.
  - `tests/requests.csv` gained 13 rows, so the "67/68 = 98.5%" figure in TEST_REPORT:63 and FEATURE_CHECKLIST:34 is stale.
- **Fix:**
  - word README.md:23 like android/README.md:3 and :107;
  - update FEATURE_CHECKLIST rows 29 and 122;
  - re-run the tester's report on this candidate and quote the new CSV figure.
- **Owner:** overseer + tester.

**N4.** `tools/test/maestro/_start.yaml:14` and `fix_calls_dnd.yaml:27`
- **Problem:** both assert `"Cloud calls: 0.*"`. Every flow runs `_start`, so **every Maestro flow fails at its first assert** once there is a phone. Any flow that says "undo" now also needs a Yes step.
- **Fix:** assert `"Bharosa network calls: 0.*"`, and add the Yes tap after a spoken undo.
- **Owner:** tester.

### Nits

1. `Matcher.kt` (`laughSyllables`): "ha ha karo do" / "हा हा करो" (an emphatic yes) reads UNCLEAR. Several cases also read UNCLEAR: Telugu "హా", "ఆ", "aa" and "haa" (colloquial yeses), and "ledu" (no). All of these err on the safe side. Needs a native check. Owner: matcher.
2. `core/flow/Parts.kt:89`: "se", "phir" and "fir" are filler, so "wapas se karo" (Hindi for "do it again") is read as undo. It's gated by the yes now. Drop "se". Owner: app.
3. `Matcher.kt`: "message my daughter" picks APP_NOTIFICATIONS, and so "set alarm at 8 and message my daughter" now adds a WhatsApp/DND question nobody asked for. It's gated. Need a fault word ("not coming", "nahi aa rahe") before picking it. Owner: matcher.
4. `Matcher.kt`: "remind me friday at 9 doctor and alarm 6 am" gives two SET_ALARMs (09:00 and 06:00), and the calendar entry is lost. Each alarm is still read back before its yes. Owner: matcher.
5. `core/Contracts.kt:45,54` and `core/flow/Meter.kt:38`: every log line still carries `"cloudCalls":0`, the wording B4 took off the header. Rename it to `bharosaNetworkCalls`, or note in the log schema that it counts Bharosa's own calls only. Owner: app.
6. `AndroidManifest.xml:54`: `fontWeightAdjustment` isn't listed, so turning on bold text mid-request still recreates the Activity. Bharosa never writes it. Owner: app.
7. `settings.gradle.kts:44-46`: print the SDK path that was found, as asked in B5. Owner: overseer.

## Earlier should-fix still open

| # | What | Note |
|---|---|---|
| 1 | The question names only the first cause; the fix changes all of them | Unchanged |
| 3 | Fix+Fix drops a part with nothing said | Partly fixed (see above) |
| 4 | Parts that open another app run first, so the next question is spoken over Maps or Calendar | Now covers Fix parts too |
| 5 | Undo has no expiry and restores stale values | Spoken undo now asks and names the change. Button undo, no expiry and the early-return `before` are unchanged |
| 6 | Sound undo order (ringer vs DND) | Unchanged, phone check |
| 7 | VOLUME_UP switches the ringer mode and undo doesn't restore it | Unchanged, worse with B6 |
| 11 | Edge-to-edge insets at targetSdk 35 | Unchanged |
| 12 | NAVIGATE's https fallback in airplane mode | Unchanged |
| 13 | Licence texts and notices screen before the APK goes out | Unchanged |
| 14 | `fetch_models.sh` accepts a changed hash | Unchanged |
| 15 | Model lookup IO on the main thread | Unchanged |
| 16 | Stale doc claims | Partly fixed (N3) |

The 10 nits from the first review are untouched, except nit 9 ("band karo" reads YES), which is still true.
