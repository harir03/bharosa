# Build plan: Bharosa prototype, 16 to 20 Dec 2026

Goal for this round: a real Android app that a judge can install, which hears an elder's request, works out why the phone is misbehaving, fixes it and says so, fully offline. The stack is in `stack.md`; the deadlines are in `docs/DEADLINES.md`; why this order is in `docs/WIN_STRATEGY.md`.

**Hard deadline:** five links sent from the portal by 20 Dec, 23:59 IST. **Our deadline:** submitted by 20 Dec, 8:00 PM IST.

## Rule for the whole plan

Every phase ends with something that runs. The app is always submittable after Phase 1; each later phase is an upgrade that we can drop if it slips. Anything not working by **19 Dec, 6:00 PM IST** is cut from Round 2 and moved to the Final list.

## Phase 0: setup (16 Dec night, about 2 hours)

- [ ] Confirm on the portal who the team lead is and that the team (1 to 3 people) is complete.
- [ ] Pick the test phone: any Android 12+ phone we have, ideally a Snapdragon one. Write its model, chip and Android version in the README.
- [ ] Create `android/` with a Kotlin + Jetpack Compose project, `minSdk 29`, **no INTERNET permission** in the manifest. *(20 Dec: no longer true; the app has INTERNET for the labelled cloud AI only, on by default, off in Settings, never used by the scam check.)*
- [ ] Split the work if there are 2 or 3 of us: one on app + recipes, one on voice + model, one on videos, deck and test sessions.
- [ ] Write the first 30 test requests (10 Hindi, 10 English, 10 Telugu), in the words an elder would use, into `tests/requests.csv` with the expected recipe.

## Phase 1: the skeleton that can't fail (17 Dec)

Target: by 17 Dec night, typing a request fixes the phone.

- [ ] Home screen: one big mic button, a text box under it (the typed path is also the fallback), and the **live readout** panel below.
- [ ] Recipe format: one JSON file per recipe (`id`, trigger words in Hindi / English / Telugu script, `risky`, steps). The app loads them at start.
- [ ] **Keyword matcher** (ladder step 3): normalises text, matches synonyms in all three scripts ("notification / नोटिफिकेशन / నోటిఫికేషన్"), returns `{recipe, slots}`.
- [ ] Four **Fix** recipes, each with detect → fix → check, all shown on the readout:
  - [ ] Do Not Disturb on: `NotificationManager.getCurrentInterruptionFilter()` → `setInterruptionFilter(INTERRUPTION_FILTER_ALL)` (needs notification-policy access, asked once).
  - [ ] Phone on silent: `AudioManager.getRingerMode()` → `setRingerMode(RINGER_MODE_NORMAL)`.
  - [ ] Data Saver on: `ConnectivityManager.getRestrictBackgroundStatus()` → open the Data Saver page and guide or tap.
  - [ ] An app's notifications off: open `ACTION_APP_NOTIFICATION_SETTINGS` for that package, then a fixed accessibility step taps the switch and checks it. No public API reads another app's switch, so the check is a screen read.
- [ ] Step log: every step written to a local JSON file with timestamps.
- [ ] First-run setup screen: each permission with one plain sentence of why.

**Check at end of day:** the four faults, created by hand, are each found and fixed from a typed request, 10 times in a row without a crash.

## Phase 2: voice in and out, and the spoken yes (18 Dec)

- [ ] Silero VAD + IndicConformer through sherpa-onnx: Hindi int8 first (about 140 to 198 MB), then English. Cap each utterance at about 10 s.
- [ ] Android `TextToSpeech` for replies; check which Hindi and Telugu voices the test phone has.
- [ ] **Risk gate:** recipes marked `risky` read the action back and wait for "haan / avunu / yes"; anything else cancels.
- [ ] Telugu: try the 600M model split (about 659 MB). If it loads and recognises our 10 Telugu requests acceptably, keep it; if not, Telugu goes typed-only for Round 2 and we say so.
- [ ] Three **Do** recipes through intents: daily medicine alarm (`AlarmClock.ACTION_SET_ALARM`), doctor's visit (`CalendarContract` insert), route to a hospital (geo intent to Maps). The alarm one exercises the spoken yes.

**Check at end of day:** spoken Hindi request → fix → spoken reply, in airplane mode, with time per stage on the readout.

## Phase 3: the model, and the ladder (19 Dec, until 6:00 PM)

- [x] Gemma 4 E2B (`gemma-4-E2B-it.litertlm`, 2.58 GB) through LiteRT-LM, GPU then CPU (changed from Qwen3 on 18 Dec, Hari's choice). The model only returns `{recipe, slots, confidence}` JSON from the fixed list, forced by LiteRT-LM's JSON response format; the keywords decide when the two disagree. Built, not yet run on a phone.
- [ ] Fallback ladder wired in code: model → keyword matcher → big-button list. The readout shows which step answered.
- [ ] Heat check: `PowerManager.getCurrentThermalStatus()`; at SEVERE or above, skip the model and say so.
- [ ] Run `tests/requests.csv` through both the model and the matcher; record the pass rate of each in the README.
- [ ] Meter screen: 20 requests back to back, battery used and temperature, logged.

NPU (Hexagon or GenieX) is **not** in Round 2. It moves to the Final list.

## Phase 4: proof, videos and submission (19 Dec evening to 20 Dec)

19 Dec evening:
- [ ] Short test with 2 or 3 older relatives or neighbours, with their permission: five Fix and five Do requests each. Note what they said, what worked and what didn't.
- [ ] Record the team video (60 to 120 s, faces on camera).

20 Dec:
- [ ] Record the demo video on the real phone in airplane mode: the Cloud AI switch turned off in Settings (20 Dec: the app has INTERNET for that labelled cloud AI only), a fault created by hand, a spoken request, the readout, the fix, the spoken yes on a risky step. The fix moment within the first 30 s.
- [ ] Update the deck: real numbers (latency per stage, pass rate, battery per 20 tasks, test phone), the business slide, team names in place of the placeholders.
- [ ] GitHub Release with the APK, release notes with install steps and the permissions to grant.
- [ ] README: how to build, how to install, what works, what doesn't yet, every number with its phone.
- [ ] By 6:00 PM: the five links in one text file, each opened in a private browser window to check it loads.
- [ ] By 8:00 PM: team lead submits on the portal.

## If we reach the Final (22 Dec announcement; build 26 and 27 Dec)

Prepare 21 to 25 Dec so that 26 Dec is a port, not research:
- [ ] NPU path: llama.cpp Hexagon backend and Qualcomm GenieX, tested on the newest Snapdragon phone we can borrow.
- [ ] More Fix recipes from `stack.md` section 3a (battery optimisation, storage full with a spoken yes before deleting, text size, brightness, Wi-Fi panel).
- [ ] AppFunctions: publish each recipe as an AppFunction (Android 16+), for the "built into OriginOS" pitch.
- [ ] Default-assistant role: test whether OriginOS lets Bharosa open from the side key.
- [ ] scrcpy mirroring set up on the laptop; ask the organisers whether it is allowed on stage.
- [ ] Rehearse the judge-breaks-the-phone demo ten times; keep a backup video.

## Cut list (in order, if time runs out)

1. Telugu speech (keep Telugu typed and in the matcher).
2. The model (the keyword matcher alone still shows the real product).
3. The accessibility-based notification recipe (keep the three API-only fixes).
4. The calendar and navigation Do recipes (keep the alarm).

Never cut: the four-step readout, the no-internet APK, the demo video, the business slide.
