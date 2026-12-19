# Review, round 4: candidate/1 at cc0796d (confirm round)

Reviewer, 17 Dec 2026. Worktree `worker/reviewer` at `candidate/1` = cc0796d. Scope: `git log 849b496..candidate/1`:
- efc47fe: `Confirm.read` is a whitelist;
- ce05d8e: every recipe needs a yes, with `DoAsk` questions;
- 9604fd0: matcher lists, B9 and N7;
- cc0796d: the overseer's app test, comment and checklist row.

The previous review is `docs/REVIEW_candidate-1c.md`. Nothing here ran on a phone.

## Verdict: PASS WITH FIXES

No blocking findings. The bar was: can any input change the phone without a plain yes from the person, either a spoken YES or a tapped Yes? I found no such path. The one exception is the designed one, the Undo button within 30 minutes, which I judge acceptable below.

## Build and counts

```
cd android
PATH=/opt/gradle/bin:$PATH gradle --no-daemon -q --rerun-tasks :core:test :appcheck:compileKotlin
```

- The build exited 0 and printed "No Android SDK found: building :core and :appcheck (compile check, not an APK)".
- The JUnit XML (53 files) shows **380 tests, 0 failures, 0 errors, 0 skipped**, the same as the overseer's figure. There are no `@Ignore` tests in `core/src/test`.
- `RequestsCsvTest`: overall **91/92 = 98.9%**, unchanged.
- I ran the probes from a fresh throwaway copy, `/tmp/revscratch4` (`git archive candidate/1`). They include the round-3 probes (`rev/RevProbe3.kt`, `flow/RevProbe4.kt`) unchanged, plus the new `flow/RevProbe5.kt` and `rev/RevProbe6.kt`. None are committed. The flow probes use the clocked fake port with the real `Risk.needsYes` and `Ladder.keywordsOnly()`.

## B8 to B10 status

**B8: fixed, structurally.**
- `Risk.needsYes` is `true` for all 10 RecipeIds (probe). `RecipeBridge.needsYes` defaults to true for a missing recipe, and no `Recipe` overrides `needsYes`.
- Torch, volume and route now ask a question that names the result:
  - "Shall I turn the torch on?"
  - "Shall I turn the ring, media and call volume up to loud? If the phone is on silent, this takes it off silent."
  - "Shall I open the way to the nearest hospital in Maps?"
- Every round-3 B8 wording that still matches (about 70 in RevProbe3) now stops at that question: "turn on the torch later", "volume badhana nahi hai", "don't turn on the torch or the volume" and the rest.
- These go to the big buttons: "volume kam", "volume is too loud", "volume takkuva cheyyi", "torch bandh karo", "close the map".
- These are refused: "torch veyakandi", "turn on the torch no wait", "torch no", "torch on kar do ruko" and the other unpunctuated take-backs.
- "volume kam hai", "volume is low" and "I can't hear" still ask for volume up, which is correct.

**B9: fixed.** "no internet" asks for DATA_SAVER, and "no ring" asks for CALLS_SILENT. "no torch" and "no hospital" stay refused.

**B10: fixed.**
- Every B10 probe is NO or UNCLEAR, and none ran a fix in the flow probe: "ok forget it", "sare vadileyandi", "haan kyun", "haan ji boliye", "avunu ledu", "haan hello", "हाँ जी, बोलिए", and typed "haan?" or "yes?".
- In a wider set of 134 answers that must not read YES, **none read YES**. The set covers deferrals ("haan ek minute", "haan kal karna", "yes tomorrow"), doubts ("pata nahi", "theliyadu", "maybe"), opposites ("haan kam karo", "haan band karo", "yes lower", "sare taggiyyi"), "bas", "ask my son", laughter and mixed yes/no.

**N7: fixed.** "turn on the torch and set alarm at 8, no don't set the alarm" asks only for the torch.

## Every path in core/flow (probe RevProbe5 plus reading Flow.kt)

| Path | Result |
|---|---|
| `heard` → `run` (45 inputs, 1 to 3 parts each) | No fix before an answer. "nahi", "haan kyun", 90 s of silence and a late tap after the wall clock jumped 91 s each changed nothing (FLOW-BAD = 0). A yes to each question fixes exactly the parts asked. |
| Compound parts | Each part asks its own question in turn. Part 1's timer never closes part 2's ask (P2). If part 1 runs out, the later parts are dropped (P3). |
| `tapped(id)` for each of the 10 RecipeIds | Each asks first. A No changes nothing. |
| Spoken undo ("undo", "wapas karo", "వెనక్కి") | Always asks. With nothing to undo it says so. "ok forget it" to the undo question keeps the change. A late yes is ignored (P7). |
| Undo button, under 30 min | One tap undoes, with no question. A second tap does nothing. A tap during another request's open ask drops that request, and the dropped ask's late Yes is ignored. A tap after a request that was answered No undoes nothing. |
| Undo button, over 30 min | Asks first. A late yes is ignored. The age is checked on both clocks (P4, P6). |
| Verify on return (`left()`/`back()`) | Only calls verify, once, and adds no fix. |
| Timeout | `runOut` ends the part as UNCLEAR, drops the queue, and nothing is fixed (P1, P3, P3b). |
| Detects (app `Recipes.kt`) | Detects for TorchOn, VolumeUp and Navigate only build a Check. Navigate's "Opening the way…" line is replaced by `DoAsk`'s question (`Flow.kt:334`). |

The `!port.needsYes` branch at `Flow.kt:330` can now be reached only by test ports.

## Is the whitelist too strict? Usability, not blocking

All the yeses in the brief read **YES**: haan, haan ji, theek hai, kar do, avunu, sare, cheyyandi, ok, yes, yes please and haan karo na. Of 96 plain yeses I tried, 76 read YES, as did the Devanagari and Telugu-script forms (हाँ, हाँ जी, ठीक है, हाँ कर दो, అవును, సరే, సరేనండి, చేయండి, అలాగే, ఓకే అండి).

These read UNCLEAR (see should-fix N8):
- Answers that echo the verb, which are natural replies to the new Do questions: "jala do", "haan jala do", "badha do", "khol do", "veyyandi", "వేయండి", "penchandi", "పెంచండి", "teravandi", "turn it on", "yes turn it on", "open it".
- Other forms: "kardo" and "haan kardo" (joined), "చెయ్యి" ("చేయి" passes), "హా", "haa", "అవునవును", "chalega", "sahi hai", "kar lo", "ho jaaye", "haan bhai", "haan beta", "of course", "absolutely", "yup", "go", "correct", "proceed".

UNCLEAR ends the request with "I'll leave it as it is. Ask me again when you're ready." (`Flow.kt:390`). It does not ask again, although the `Confirm` kdoc says "asked again" (`Matcher.kt:699`). So a missed yes costs the whole request, not just one question.

## One-tap Undo without a yes: acceptable

It only puts back Bharosa's own change from the last 30 minutes, using values it remembered. A re-fix needs a yes again. The risk is overwriting a setting the person changed by hand since then (should-fix 5), and that risk is small within 30 minutes.

## Blocking findings

None.

## Should-fix (open)

- **N8** (new): add the echo-verb yeses and the forms above to `Confirm`'s whitelist (`Matcher.kt:706`, `:732`); NO still wins. Consider re-asking once on UNCLEAR within the 90 s instead of ending (`Flow.kt:390`). Fix the kdoc at `Matcher.kt:699`. Native check needed. Owner: matcher, plus app for the re-ask.
- **N9** (new, now only a wrong question): matcher misses that still ask:
  - "volume badhana nahi hai" asks for volume up;
  - "torch aur volume mat badhao" asks for the torch, "don't turn on the torch or the volume" asks for volume, and "torch jalao aur volume badhao, nahi nahi dono mat" asks for both;
  - "torch on, cancel that", "leave the torch" and "torch later" ask for the torch;
  - state questions ("is the torch on", "where is the hospital", "I came back from the hospital") ask to act;
  - "volume slow karo", "torch nikalo" and "torch teeseyi" ask for the opposite.

  Owner: matcher. Low priority.
- **N10** (new): stale text:
  - `app/.../Recipes.kt:70` still says only Fix plus alarm and calendar need a yes;
  - `docs/FEATURE_CHECKLIST.md:68` still says "every FIX + SET_ALARM + CALENDAR_ADD" and lists the "na karo" bug as `@Ignore`d.

  Owner: overseer and tester.
- **N5:** downgraded. Non-keyword rungs could still skip `refused`, but every pick now asks.
- **N6:** partly open; see N10.
- **Earlier should-fixes still open:** 1, 3 ("calls not ringing and screen is dim" still asks only CALLS_SILENT), 4, 5, 6, 7 (the question now names the silent change; undo of the ringer mode was not rechecked), 11, 12, 13, 14, 15 and 16.
