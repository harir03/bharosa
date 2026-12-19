# Reference apps: what Bharosa borrows from four Android voice agents

Checked 17 Dec 2026 by the build thread, after Hari shared a list of Android voice and accessibility agents. Every repo below was cloned and its licence file and code read at the commit named. Nothing here is vendored: we copy patterns, and if we ever copy code we add its MIT notice to `THIRD_PARTY_NOTICES.md`.

Bharosa's position does not change: an on-device voice helper for elders that fixes the phone, offline, with no INTERNET permission, picking only from tested recipes, and asking a yes before every change.

## The four repos, checked

| Repo | Commit (date) | Licence (file read) | Stars / forks (17 Dec) | What it really is | Network |
|---|---|---|---|---|---|
| [fundotinc/joyride](https://github.com/fundotinc/joyride) | 2713c00 (17 Dec 2026) | MIT | 156 / 20 | Kotlin port of OpenAI Skydive for Android 13+ (minSdk 33). Accessibility service taps and types, draws a cursor and ink over apps, Quick Settings tile, home widget | Needs a ChatGPT sign-in; streams screen and mic to OpenAI. INTERNET permission |
| [colonelpanic8/freefall](https://github.com/colonelpanic8/freefall) | 605366c (17 Dec 2026) | MIT | 171 / 43 | Rust desktop client plus a Kotlin/Compose Android app for Skydive. Android acts through Shizuku (adb-level), not accessibility. Has a digital-assistant service, headset trigger and talk-over detection | Needs a Codex account; WebRTC to an undocumented OpenAI service (its README says so). INTERNET permission |
| [StarLight1212/open-skydive-mobile](https://github.com/StarLight1212/open-skydive-mobile) | 8f88bfc (17 Dec 2026) | MIT | 6 / 0 | Not a Skydive port: a Mandarin voice assistant for blind and low-vision users. Its `Pilot.java` accessibility service proposes one action, reads it back and waits for "确认执行" (confirm) | Guided tasks go through a paired gateway that runs the Codex CLI online. Local player and app launch work offline. INTERNET permission |
| [kisara115522/Skydive-Mobile](https://github.com/kisara115522/Skydive-Mobile) | 2a81232 (16 Dec 2026) | MIT | 3 / 0 | Remote desktop: the phone views and clicks a Mac that runs Skydive (mostly Swift) | Wi-Fi or Tailscale to the Mac |

Corrections to the list Hari was sent: joyride had 156 stars, not 113, on 17 Dec. open-skydive-mobile is for blind users and Mandarin, not a general Skydive port. Skydive-Mobile has nothing that runs on the phone by itself, so we drop it.

None of the four can be used as they are: three send the screen and voice to OpenAI, and the fourth needs a Mac. What we take is how they built the phone side.

## What to use, layer by layer

| Bharosa layer | What we have now | Pattern to follow | From (file) | Why |
|---|---|---|---|---|
| **Open Bharosa** (side key) | Launcher icon only (checklist: not built) | A `VoiceInteractionService` with `supportsAssist` and `supportsLaunchVoiceAssistFromKeyguard`, plus the `RecognitionService` it requires, so the elder can pick Bharosa as the phone's digital assistant | freefall `res/xml/voice_interaction_service.xml`, `assistant/FreefallVoiceInteractionService.kt`, `AssistantActivity.kt` | Long-pressing the side or home button opens Bharosa, even from the lock screen. The person picks it in Settings, Default apps, Digital assistant. Whether OriginOS lets the side key open a non-Jovi assistant is not checked yet |
| **Open Bharosa** (tile and widget) | Not built | A 14-line `TileService` that unlocks first, then opens the app; a one-button home widget | joyride `StartTile.kt`, `StartWidget.kt` | One big target on the home screen or in Quick Settings |
| **Hear** | sherpa-onnx VAD + IndicConformer (keep) | Talk-over detection: while Bharosa is speaking, 10 loud mic frames in a row (RMS 900 with headphones, 1800 on the speaker, 180 ms grace) stop the voice and start listening | freefall `skydive/BargeInDetector.kt` (98 lines, with a unit test) | The elder can say "nahi" in the middle of a read-back instead of waiting for it to end |
| **Hear** (wake word) | None | Not for Round 2. Freefall's wake word runs sherpa-onnx KWS with an English-only model (`sherpa-onnx-kws-zipformer-gigaspeech-3.3M`), on desktop only | freefall `src/wake/` | No Hindi or Telugu model, and always listening drains the battery |
| **Understand** | Recipe picker ladder (keep) | Nothing to borrow: all three send the request to an OpenAI model | none | Our ladder stays offline and only picks tested recipes |
| **Risk gate** | Every recipe asks a yes; `Confirm.read` whitelist (keep) | At the yes, read the screen again. Act only if it is the same page, the same app and the same button in the same place; otherwise cancel and say "the screen changed" | open-skydive `Pilot.java` lines 285-300 (`sameDecisionPage`, bounds compare) | Stops a tap landing on the wrong thing if a pop-up appears while the elder is answering |
| **Risk gate** (words) | Recipe-level `Risk` | Two word lists. Never tap a button whose label means pay, send, delete, buy, install, sign in or transfer (in English, Hindi and Telugu). Stop reading entirely when the screen shows an OTP, card number, UPI PIN or payment password | open-skydive `Pilot.java` `RISK` and `PRIVATE` (lines 30-31) | A hard floor under the recipes. Recipes may still tap a switch they name, such as "Allow notifications" in Settings; the list blocks everything else |
| **Do** (accessibility) | Opens the Settings page; the elder taps (checklist: not built) | An accessibility service that finds the switch by its text or view id, climbs up to 3 parents to the clickable node, and calls `ACTION_CLICK`. Use coordinate gestures only when there is no node | open-skydive `Pilot.java` `Frame.add` (lines 110-130); joyride `SkydiveGesture.kt` for the gesture fallback | Node clicks survive font-size and layout changes, which matters because Bharosa itself may make the text bigger |
| **Do** (where not to act) | n/a | Do nothing when the phone is locked or the screen is off. Never act in the permission dialog, the package installer or a password field (input types 0x81, 0x91, 0xe1, 0x12). Ask only for the event types and flags the recipes need | joyride `SkydiveWindows.kt` (`target()`, `navigationAllowed`), `SkydiveEditor.sensitive`, `res/xml/accessibility.xml` | Keeps the service narrow, which also helps a Play review later |
| **Do** (stop) | Stop button on the app screen | If the elder touches the screen during a fix, stop at once. End a session after a few minutes with no answer | joyride `SkydiveWindows.onAccessibilityEvent` (`TYPE_TOUCH_INTERACTION_START`), `SkydiveForeground.kt` (10-minute end) | The elder is always in charge |
| **Show** | The app screen and step log | A see-through layer of type `TYPE_ACCESSIBILITY_OVERLAY` with `FLAG_NOT_TOUCHABLE`: a pointer shows which switch Bharosa is about to tap, and a top pill says "Bharosa is fixing Wi-Fi". No "draw over other apps" permission needed | joyride `SkydiveOverlays.kt`, `SkydivePointer.kt` | The elder and the judge can see where the tap will land before saying yes |
| **Show** (control bar) | n/a | A small bar with big Speak, Do it and Stop buttons, where Do it stays greyed out until a step is waiting | open-skydive `Pilot.java` lines 70-76 | Gives a tap-only way to answer the yes, for an elder who doesn't want to speak |
| **Check** | Reads the setting again (keep) | After a tap, treat "the phone accepted it" as not done yet; re-read the switch (`isChecked`) and say so only if it changed | open-skydive `Pilot.java` `result()` | Same idea as our Check step, now for taps as well |
| **First run** | `FirstRun.kt` | Explain "Allow restricted settings": on Android 13 and later, an APK installed from a file cannot get accessibility until the person opens App info, taps the ⋮ menu and allows it. Joyride shows a short video of this | joyride `res/values/strings.xml` (`access_help`), `res/raw/allow_restricted_settings.mp4` | Our demo APK is installed from a file, so the demo phone needs this step before the video is shot. Not yet tried on OriginOS |

## What we do not take

- OpenAI sign-in, screen streaming over WebRTC, and the online gateway: all three break the offline promise.
- Freefall's Shizuku virtual display: heavy setup that has to be redone after each reboot (issue #9 is still open).
- Skydive-Mobile: it controls a Mac, not the phone.
- The "Skydive" name: these are unofficial clients of an OpenAI product, and freefall targets an undocumented service. Bharosa is not "Skydive for elders" in the pitch.

## Effect on the earlier picks

- droidpilot (issue #10) was the starting file for the accessibility service. open-skydive's `Pilot.java` is a closer fit, because it already waits for a confirm and checks that the screen hasn't changed. Suggested default: write our own service from the open-skydive pattern, use joyride's guard rails, and keep droidpilot only as a reference. This changes the default on #10, which is still Hari's to decide.
- Nothing else in `docs/OSS_PICKS.md` changes.

## Order to build, if Hari says go

1. Accessibility service with node clicks, the guard rails and the same-screen check. This is the biggest gap: it closes 6 "not built" rows in the checklist.
2. Overlay pointer and status pill.
3. Digital-assistant service and Quick Settings tile.
4. Talk-over detection.
5. The restricted-settings step in First run.

Each of these runs only on a phone, so here they get JVM tests for their logic (same-screen check, word lists, talk-over counter) and stay "built, phone-only" until a phone run.
