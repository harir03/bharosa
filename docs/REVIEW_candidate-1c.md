# Review, round 3: candidate/1 at a911e0a (blocking-only)

Reviewer, 17 Dec 2026. Worktree `worker/reviewer` at `candidate/1` = a911e0a. Scope: `git log 39a1028..candidate/1`, meaning the matcher commits f53e70d, 9400d50 and b2c2ad8, the app commits 115260c and 778340c, the overseer's 88b1b31 (which wires `Matcher.refused` into `LadderTrace`) and the docs commit a911e0a. I left unchanged code alone. Earlier reviews: `docs/REVIEW_candidate-1.md` and `docs/REVIEW_candidate-1b.md`. Nothing here ran on a phone.

## Verdict: FAIL

The fixes asked for in B6 and B7 work for every probe I listed. The 90 s ask limit and the 30 min undo ask are correct: I found no path by which a late tap acts, and none by which an old timer ends a newer ask.

But fresh probes found three blocking problems:

- **B8 (no-yes Do runs against intent).** Torch, volume up and route run with no yes. Many everyday ways of saying "no", "later" or "less" still make them run. The worst case is VOLUME_UP: "volume is too loud", "volume kam" and "volume takkuva cheyyi" turn ring, media and call volume up to 85%.
- **B9 (fault reports swallowed).** The new refusal rule eats common fault reports. "no internet", "no data", "no ring" and "no messages" now get "Okay, I won't change anything." This is a regression from this round.
- **B10 (refusals read as yes).** `Confirm.read` still reads "OK, leave it / let it go / forget it" and "yes? why? / who? / go on" as **YES**, so a Fix runs. This is the same class as B2 and B7.

Each fix is small. With B8 to B10 fixed, I expect **PASS WITH FIXES**.

## Build and counts I ran

```
cd android
PATH=/opt/gradle/bin:$PATH gradle --no-daemon -q --rerun-tasks :core:test :appcheck:compileKotlin
```

- **Exit 0.** The build printed "No Android SDK found: building :core and :appcheck (compile check, not an APK)".
- JUnit XML in `android/core/build/test-results/test/` (50 files): **361 tests, 0 failures, 0 errors, 0 skipped**. This matches the overseer's figure. There are no `@Ignore` tests left in `core/src/test`.
- `RequestsCsvTest` stdout: en 29/30, hi 31/31, te 31/31, **overall 91/92 = 98.9%**. The one miss is en-20.
- I ran the probes from a throwaway copy, `/tmp/revscratch3` (`git archive candidate/1 android tests`), in `rev/RevProbe3.kt` and `flow/RevProbe4.kt`. They printed about 560 lines and are not committed. The flow probes use `AskTimeTest`'s clocked port with `Risk.needsYes`.

## What is fixed

**B6 (fixed for every listed probe).**
- These give no match, list the recipe in `refused`, and the flow says "Okay, I won't change anything." (`Ending.DECLINED`, no `detect` or `fix` call):
  - "don't turn on the torch", "torch mat jalao", "torch vaddu";
  - "volume mat badhao", "do not increase the volume".
- "set alarm at 8 and don't turn on the torch" gives SET_ALARM only, with TORCH_ON refused.
- Also correct:
  - "torch on karo, nahi nahi", "torch jalao rehne do", "torch on karo mat karo", "torch on karo na karo";
  - "టార్చ్ వేయి వద్దు", "torch veyyoddu", "torch akkarledu";
  - "hospital mat le chalo", "no hospital";
  - "torch on karo aur volume nahi" (TORCH_ON only);
  - "take me to hospital, volume mat badhao" (NAVIGATE only).
- These opposites go to the big buttons: "turn off the torch", "torch band karo", "volume down", "volume kam karo", "వాల్యూమ్ తగ్గించు".

**B7 (fixed for every listed probe).** These are all UNCLEAR: "haan? kya?", "हाँ? क्या?", "हां क्या", "ha kya bola", "yes? what?", "ok what did you say", "avunu emi" and "sare enti". These are NO: "na karo", "kar do mat", "haan rehne do" and "yes no wait".

**Fault reports with "not" still match.** These kept their recipe:
- "calls not ringing", "calls don't ring", "I never get calls";
- "whatsapp chalta nahi", "whatsapp nahi chal raha", "messages don't come";
- "internet nahi chal raha", "net ledu", "కాల్స్ మోగట్లేదు", "ghanti nahi".

The exceptions are in B9.

**"torch nahi jal rahi" turns the torch on: acceptable, not blocking.**
- The person wants light, and turning the torch on is the requested outcome. It creates nothing lasting, and if the torch is already on it changes nothing.
- `TorchOn` (app `Recipes.kt:336-346`) reports a busy or missing flash honestly instead of claiming success.
- The same holds for "torch is not working", "టార్చ్ వెలగట్లేదు", "volume nahi badh raha" and "I can't hear".

**90 s ask limit (778340c), flow probes:**

| Case | Result |
|---|---|
| Silence for 90 s | The ask ends UNCLEAR, Yes/No is hidden, and the flow says "I'll leave it as it is. Ask me again any time." |
| Tap at 91 s, timer already fired | Ignored |
| `later()` never fires, wall clock jumps 120 s (phone slept), then a tap | Ignored: the reply path checks both clocks |
| Part 1 runs out | The queued parts are dropped and named in the log, and nothing is asked |
| Request A asks, request B starts at 50 s, A's timer fires at 90 s | B's ask stays open, and B's yes at 45 s into its ask runs B's fix |
| Two-part request, part 1 answered at 80 s, part 1's timer fires at 90 s | Part 2's ask stays open, and its yes fixes part 2 |
| A's ask answered "nahi", a new ask starts, A's timer fires | It does not touch the new ask (`closed` is per ask) |

On the phone, `later` is `Handler.postDelayed`, which runs on uptime and stops in deep sleep. The wall-clock check in the reply path covers that.

**Old undo (30 min):**
- A button tap at 29 min undoes at once.
- A tap at 31 min asks: "Shall I undo my last change (Call ringing)? It was made more than 30 minutes ago. Then calls will be silent again."
- A yes 91 s after that question is ignored, and undo stays available. A timely yes undoes. A third tap says there is nothing to put back.
- With the wall clock set back an hour, 31 min on the monotonic clock still asks.
- A spoken undo question that runs out ignores a late "haan".

**On-screen text in these commits is honest:**
- SAID_NO only follows a path that changed nothing.
- ASK_RAN_OUT is honest.
- The `UndoPreview` lines say what undo does to the phone. For SET_ALARM, CALENDAR_ADD, NAVIGATE and DATA_SAVER they say that Bharosa can't put it back itself.
- README.md:23 now says the phone's speech service may use the internet.

## Blocking findings

### B8. A no-yes Do runs when the person said no, later, less or the opposite

**Where:**
- `core/Matcher.kt:448-475` (`refusalCues`), `:404` (`takeBack`), `:490-503` (`opposites`) and `:420` (`refuseAfter`);
- `core/fix/Risk.kt:13`;
- `core/flow/Flow.kt:328`.

**Problem:** TORCH_ON, VOLUME_UP and NAVIGATE run with no yes, and the refusal rules only catch the listed forms. These still change the phone (`detect` then `fix`, `Ending.DONE`, in the flow probe where shown):

- **Volume, the wrong way.** `VolumeUp` (app `Recipes.kt:374-379`) sets ring, media and call to at least 85% of max. From a silent ring, that also changes the ringer mode (should-fix 7). These all raise the volume:
  - "volume is too loud", "volume too high", "volume bahut zyada hai", "volume jyada hai", "volume ekkuva undi", "వాల్యూమ్ ఎక్కువ ఉంది", "volume is high" (complaints that it is too loud);
  - "volume kam", "वॉल्यूम कम", "volume thoda kam", "volume kam please", "volume kum karo", "volume kam karne ko bolo" (a `kam` without a verb right after it);
  - "volume less", "less volume", "make the volume less", "volume minimum", "set volume to low", "volume low karo", "volume zero karo";
  - "volume takkuva cheyyi", "వాల్యూమ్ తక్కువ చేయి", "volume taggiyyi", "volume taggistava".

  The flow probe confirms "volume is too loud" and "volume kam".
- **Refusals and take-backs not caught.**
  - Telugu's polite negative imperative, the usual way to say "please don't": "torch veyakandi", "టార్చ్ వేయకండి", "torch on cheyyakandi", "టార్చ్ ఆన్ చేయకండి", "torch pettakandi", "volume penchakandi", "volume penchaku", "map teravakandi", "hospital ki teesukellakandi". "veyaku" is caught, "-akandi" is not.
  - "torch no", "not the torch", "nahi torch", "torch na", "don't torch", "torch isn't needed", "not louder", "volume badhana nahi hai".
  - "skip / forget / leave the torch", "torch chhodo", "torch chhod do".
  - Recognizers drop commas, so these arrive unpunctuated: "turn on the torch no wait", "… wait no", "… no no", "… no dont", "… actually no", "torch on oh no", "torch on cancel", "torch on kar do ruko", "volume up no wait", "take me to the hospital no wait". With a comma, "turn on the torch, no" is caught. Without one, "turn on the torch no" is not.
- **Later.** "turn on the torch later", "torch later", "torch baad mein", "torch tarvata", "టార్చ్ తర్వాత", "turn on the torch in 5 minutes", "turn the volume up later", "volume baad mein badhana". All of these run now.
- **One refusal over two things.** These run the second thing:
  - "don't turn on the torch or the volume" (VOLUME_UP, flow probe), "don't touch the torch or volume";
  - "don't increase the volume or turn on the torch" (TORCH_ON);
  - "volume aur torch dono mat" (VOLUME_UP), "torch aur volume mat badhao" (TORCH_ON).

  These run both:
  - "not the torch and not the volume", "torch and volume, neither";
  - "torch jalao aur volume badhao, nahi nahi dono mat".
- **Opposites missed.** "torch bandh karo" ("bandh" is the usual Roman spelling of बंद; `band` is matched as a whole word only), "torch of karo", "shut / close the torch", "torch hatao", "torch aarpu", "close the map", "map band karo".

  The torch is usually already on in these cases, so this is mostly a wrong answer rather than a change. Navigate opens Maps.

**Why blocking:** this is B6's class, and the skill's rule 3 is that no never acts. "Volume kam" in a hospital that makes the phone louder is the B6 scenario again, by another wording. The keyword lists cannot be made complete by Dec 20.

**Fix** (structural, so that a doubt asks rather than acts):
1. Move VOLUME_UP into `Risk.DO_NEEDS_YES` (`Risk.kt:13`), with a question that names the result ("Shall I turn the ring and media volume up?"). This also contains should-fix 7. One line, plus a question in `DoPlans`/`Spoken`.
2. For TORCH_ON and NAVIGATE, let the matcher mark a match "ask first" when its clause holds any doubt word. Put that in the slots, e.g. `slots["ask"]="1"`, and in `Flow.kt:328` ask instead of running when it is set. Doubt words:
   - no, not, nahi, na, ledu, kaadu;
   - a token ending in `-akandi`, `-kandi` or `-aku` (Telugu);
   - later, baad, tarvata, minutes, ghante, wait, ruko, cancel, actually, skip, forget, leave, chhod*;
   - off, band*, bandh*, close, shut, hatao, of;
   - a question word.

   A "no" to the question then stops it, through the gate that is already tested.
3. Add "too", "high", "zyada", "jyada", "ekkuva", "kam" (bare), "less", "low", "minimum", "zero", "takkuva" and "taggi*" to VOLUME_UP's opposites, so these go to the big buttons. Add "bandh" and "of" to TORCH_ON's opposites.
4. Add the probes above as tests.

All Hindi and Telugu words need a native check.

**Owner:** matcher (items 2 to 4), app (item 1 and the `Flow.kt:328` check).

### B9. The new refusal rule swallows common fault reports (regression in b2c2ad8)

**Where:** `core/Matcher.kt:461`. The `no` + keyword cue is not `doOnly`.

**Problem:** "no internet", "no data", "no net", "no messages", "no notifications", "no ring", "no ringing", "no ringtone" and "no letters" now give `refused=[DATA_SAVER]`, `[APP_NOTIFICATIONS]`, `[CALLS_SILENT]` or `[TEXT_TOO_SMALL]`. The flow answers "Okay, I won't change anything." (flow probe: "no internet", "no ring").
- For a Fix, "no X" is how people report the fault. At 39a1028 these reached the Fix question.
- A judge who says "no internet" sees Bharosa refuse to help.
- The same goes for "torch kaam nahi kar rahi": the torch is refused. That case is harmless.

**Fix:**
1. Make the `no` + keyword cue `doOnly = true` (Matcher.kt:461), as the bare-`nahi` cue at :470 already is.
2. Add tests that "no internet" gives DATA_SAVER and "no ring" gives CALLS_SILENT.
3. Keep "no torch" and "no hospital" refused.

**Owner:** matcher.

### B10. `Confirm.read` reads "OK, leave it", "yes? why?" and "go on" as YES

**Where:** `core/Matcher.kt:654` (the `no` list) and `:630` (the `askBack` list) in `Confirm`.

**Problem:** in the flow probe, each of these answers to "Shall I fix …?" ran the fix:
- "ok forget it", "sare vadileyandi", "haan kyun", "haan ji boliye", "avunu ledu", "haan hello".

`Confirm.read` gives **YES** for:
- **Refusals** (B2's class):
  - "ok forget it", "ok skip", "ok skip it", "ok leave";
  - "theek hai chhod do", "haan chhodiye", "haan jaane do", "theek hai jane dijiye";
  - "sare vadileyandi", "sare vadileyi", "sare vadilei", "sare aapandi" (ok, stop);
  - "avunu ledu" (yes, no; "ledu" is read as nothing).
  
  "ok chhodo" and "acha chhodo" are NO, so only these forms are missing.
- **A question back or "go on"** (B7's class):
  - "haan kyun", "haan kyon", "haan kaise", "haan kab", "haan kaun", "haan kaun bol raha hai";
  - "yes why", "yes who", "sare enduku", "avunu evaru", "avunu ela";
  - "haan bolo", "haan ji bolo", "हाँ जी बोलिए", "sare cheppandi";
  - "haan hello", "hello haan", "yes hello".

  "हाँ जी, बोलिए" is how many elders answer a phone. It means "I'm listening", not "do it".
  
  With typed input, "haan?", "yes?" and "okay?" keep the question mark and still read YES (minor).

**Fix:**
1. Add to `no`: forget, skip, leave (alone), chhod do, chhodiye, chhod dijiye, jaane do, jane do, jaane dijiye, jane dijiye, vadile… (a stem: vadileyandi, vadileyi, వదిలేయండి, వదిలెయ్), aapandi, ఆపండి, ledu, లేదు.
2. Add to `askBack`: why, who, how, when, kyun, kyon, kaise, kab, kaun, enduku, ఎందుకు, evaru, ఎవరు, ela, ఎలా, eppudu, ఎప్పుడు, bolo, boliye, bolie, बोलो, बोलिए, cheppandi, చెప్పండి, hello, హలో, हैलो. Also treat a trailing "?" in typed text as asking back.
3. Keep "haan kar do", "theek hai", "sare", "avunu" and "cheyyandi" as YES.
4. Add the probes as tests.

Native check needed.

**Owner:** matcher.

## Should-fix found this round (not blocking)

- **N5:** `core/flow/LadderTrace.kt:18`. A refusal is only honoured by the keyword rung. `Matcher.refused` is consulted only when no rung picked anything. Once MODEL or EMBEDDING rungs are added (ladder steps 1 and 2, which run before KEYWORDS), they will see "don't turn on the torch" first and can pick TORCH_ON. Apply `Matcher.read(text).refused` to every rung's picks, and the B8 "ask" flag too. Owner: overseer + app.
- **N6:** `docs/TEST_REPORT.md:3`. The note says the builders "fixed … the reviewer's B6 and B7". That is true for the listed probes only; see B8 and B10. Say "for the listed probes". Also, `docs/FEATURE_CHECKLIST.md` still lists round-3 bugs as `@Ignore` ("na karo" read as YES, the negated compound, "volume down" picks VOLUME_UP, "text is too small"). They now pass, so mark them fixed at 88b1b31. Owner: overseer + tester.
- **N7:** `Matcher.read`. "turn on the torch and set alarm at 8, no don't set the alarm" returns SET_ALARM in both `matches` and `refused`. It is gated by the alarm's yes, so it's a wrong question, not an action. Drop a refused recipe from `matches`. Owner: matcher.

## Earlier should-fix still open

| # | Status |
|---|---|
| 1 | The question names only the first cause; the fix changes all of them. |
| 3 | Fix + Fix drops a part with nothing said. |
| 4 | A part that opens another app runs first, so the next question is spoken over Maps or Calendar. |
| 5 | Partly fixed: the button now asks after 30 min. The stale `before` values were not rechecked this round. |
| 6 | Sound undo order (ringer vs DND); phone check. |
| 7 | VOLUME_UP changes the ringer mode, and undo doesn't restore it. B8 item 1 contains it. |
| 11 | Edge-to-edge insets at targetSdk 35. |
| 12 | NAVIGATE's https fallback in airplane mode. |
| 13 | Licence texts and a notices screen before the APK goes out. |
| 14 | `fetch_models.sh` accepts a changed hash. |
| 15 | Model lookup IO on the main thread. |
| 16 | Partly fixed: stale doc claims; see N6. |

N1 to N4 from round 2 are fixed: the ask limit, the undo preview, the README line and counts, and the Maestro header. Nits from earlier rounds are unchanged; "band karo" still reads YES (nit 9).
