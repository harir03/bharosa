# Bharosa project handbook

One place for the whole story: what Hari asked for, what was decided, what was built, every link, the tools and their licences, the AI skills used, how to build and run the app, and what is still open. Written 20 Dec 2026. Dates are IST. The running log of asks is `docs/SCRATCHPAD.md`; this file is the wider summary.

This repository is public, so this file holds no email address, phone number, password, key, token or private link.

## 1. What Bharosa is

An Android helper for older people who speak Telugu, Hindi or English. They say what is wrong ("WhatsApp messages aren't coming", "calls don't ring") and Bharosa finds the cause on the phone, says the fix, waits for a spoken or tapped yes, does it, and checks it worked. It runs on the phone; its one internet use is the labelled cloud AI (Hari's call, 20 Dec), which answers when no model file is on the phone, is on by default, can be turned off in Settings, and is never used by the scam check. Entry for the iQOO Builders Cup, India edition (Reskilll), Smart Living track.

## 2. How the work went (summary of the conversation)

| Date | Hari asked | What came of it |
|---|---|---|
| 15 Dec | Tech stack for an on-device elder helper on the iQOO 16 | `stack.md`: layers, models, what is proven and what is assumed |
| 16 Dec | Read the shortlist mail for deadlines; a judge-style win plan; the plan in the README | `docs/DEADLINES.md`, `docs/WIN_STRATEGY.md`, `docs/PLAN.md`; merged to `main` on his yes |
| 16 Dec | Find open-source parts for each layer and check licences | `docs/OSS_PICKS.md`, `docs/OSS_REVIEW.md`; one GitHub issue per decision (#2 to #12) |
| 16 Dec | Study past winners | Lessons: checkable claims, a demo that works without the model, real elders on camera |
| 17 Dec | "Start on bharosa ... test each and every part that we presented" | Kotlin app on `build/prototype-1`; every presented feature listed in `docs/FEATURE_CHECKLIST.md` |
| 17 Dec | Run the build as a factory: builders with role skills, a reviewer, a tester, an overseer | Role skills in `.claude/skills/`; review rounds in `docs/REVIEW_candidate-1*.md` |
| 17 Dec | Every commit authored as Hari | History rewritten; every commit since is authored and committed as Hari with a co-author line for Claude |
| 17 Dec | Build the APK on GitHub Actions | Workflow added; runs blocked by a billing lock on the GitHub account |
| 18 Dec | APK downloadable by the end of the day | APK built on the cloud computer without Google's servers (`tools/apk-nosdk`) |
| 18 Dec | Newest Android | Targets Android 16 (API 36) |
| 18 Dec | "Instead of qwen we will use gemma models" | Gemma 4 E2B (Apache-2.0) on LiteRT-LM; deck and docs changed |
| 18 Dec | Show which button to press where Bharosa can't press it | Guided mode: a ring, an arrow and a spoken step |
| 18 Dec | A website with the download and the test video; a new UI | Website in its own thread (`site/showcase`), app UI redone |
| 19 Dec | Continue where we left off | Slow-network check, deck says Gemma, `docs/DEMO_RUNBOOK.md` |
| 20 Dec | "Voice doesn't work" | Bharosa now says on screen why voice can't work (no recognizer, no language pack, no voice) and offers the phone's voice-typing screen |
| 20 Dec | Take the phone-control code from four reference apps, no names in the repo | Adapted from two MIT-licensed projects; their names appear only in `THIRD_PARTY_NOTICES.md`, which the licence requires |
| 20 Dec | Clean the history | Done on `build/prototype-1` (force-pushed, backup kept). `main` still has the old commits |
| 20 Dec | A cursor that moves to what to change | A white pointer glides to the control, then pulses |
| 20 Dec | Highlight things and explain them | "What is on this screen?" rings each control and says what it does |
| 20 Dec | Point the camera and say how something is done | Camera explain, using Gemma on the phone |
| 20 Dec | Languages downloaded inside the app | Languages screen and onboarding step; Android does the download |
| 20 Dec | Every permission asked in onboarding | 8-step onboarding, each step read aloud |
| 20 Dec | Blue blueprint UI using the UI design skills | Blueprint look in the app, matching the site |
| 20 Dec | An issue for "is what's on the screen a scam or fake" | Issue #17, not built |
| 20 Dec | A scratch pad, then this handbook | `docs/SCRATCHPAD.md`, this file |
| 20 Dec | When something looks impossible, find another route first | Standing rule. It got Gemma into the cloud APK through LiteRT-LM's C library |
| 20 Dec | Remake the app: more fixes and tasks, every way in, guide and onboarding, safety helpers, a new UI | `build/remake` (five parts merged, then `remake/route`): 11 more recipes, embedding rung, side-key sheet, widget, headset button, trusted people, reading aloud, activity list, onboarding controller, a Compose UI that is the Gradle build's launcher (the no-SDK APK keeps the old screen) |

Decisions along the way:
- Fix the phone first, everyday tasks second. No earlier winner repaired the phone itself.
- Every change waits for a yes. Only Undo, within 30 minutes, acts without one.
- Internet only for the labelled cloud AI (since 20 Dec; on by default, off in Settings, never for the scam check). Payments, OTPs, passwords and the lock screen are refused.
- Gemma 4 E2B replaces Qwen3. Keywords and big buttons always work without the model.
- Kev decision models dropped for Round 2: English only, no Android build.

## 3. What the app does now

The full list with the test status of each item is in `docs/FEATURE_CHECKLIST.md` (39 tested here, 75 built but checkable only on a phone, 11 not built, 20 claims or plans). In short:

- **Fixes, each after a yes:** calls not ringing, an app's messages not coming, messages late (battery page), internet not working (airplane mode, Data Saver, no network, slow 2G-only network), text too small, screen too dark, phone full; since the 20 Dec remake also Bluetooth earphones, Wi-Fi, mic or camera blocked for an app, auto-rotate, keyboard language.
- **Everyday tasks:** torch, alarm and daily medicine alarm, volume, doctor's visit in the calendar (read back), route to a place, "what time on Friday?" (asks only what's missing), two tasks in one sentence; since the remake also timer, reminder, open an app, call a family member (the dialer opens, the person presses call), today's calendar.
- **Checks (20 Dec):** share a message to have it scam-checked, a picture for AI labels, or ask "is this a scam?" about the screen behind the side key. Read on the phone; the model can only add a warning.
- **Helpers (remake):** trusted people (the message is prepared, the person presses Send), reading long text and WhatsApp/SMS messages aloud (off by default, never codes or bank alerts), stop by voice, hold to talk, listening chimes, today's activity with Undo.
- **Model ladder:** Gemma 4 E2B on the phone, an optional labelled cloud AI, an embedding rung (ONNX, not shipped in the APK yet), keywords, big buttons.
- **In other apps:** a task done one step at a time, a yes before every step. Gemma proposes the steps; with no model it opens an app and searches in it. Payment and bank apps are only opened.
- **Guided mode:** ring, gliding pointer and spoken step where Bharosa may not press.
- **Explain:** "what is on this screen?" walks the page; "what should I do here?" with the camera (needs the model).
- **Voice:** Telugu, Hindi and English, saved; problems said on screen; voice-typing fallback.
- **Setting up:** 8-step onboarding; Languages screen with downloads; Gemma model screen (get the file in the browser, then pick it). Since the remake the onboarding opens each page, points (never presses) at Allow and moves on when granted.
- **Ways in:** launcher, side key (a sheet that listens and reads the screen behind it), Quick Settings tile, floating mic with voice bars, home-screen widget with three shortcuts, headset button, Share and Share > Read aloud. Each opens the build's own main screen (`Entry.home`).
- **Two screens, one per build:** the Gradle build launches the new Compose UI (`app/src/compose`, black-and-white blueprint); the no-SDK APK still launches the old screen.
- **Look:** quiet blueprint (blue, white ink, cyan labels, drafting grid), big text, captions, a Details card with the live meter and the step readout.

## 4. Links

| What | Where |
|---|---|
| Code | https://github.com/harir03/bharosa (public) |
| App branch | `build/prototype-1` (all app work; nothing merges to `main` without Hari's yes) |
| Main branch | `main` (plan docs; PR #14 merged an earlier `build/prototype-1`) |
| Showcase website | https://bharosa-site.vercel.app (Vercel project `bharosa-site`, built from branch `site/showcase`, PR #15) |
| First demo site | https://bharosa-demo.vercel.app (from `web-demo/`) |
| APK | `bharosa-debug.apk` in the project files (`bharosa-build/`), served by the showcase site; `bharosa-debug-lite.apk` is the smaller keyword-only build |
| Pitch deck | `Bharosa_iQOO_Builders_Cup.pptx` and `.pdf` in the repo root; slide text in `Bharosa_slide_text.md` |
| Video sources | `video/source/` |
| Decision issues | #2 to #12 (one per open-source choice) |
| Scam-check idea | Issue #17 |
| Gemma model file | Hugging Face repo `litert-community/gemma-4-E2B-it-litert-lm` |

## 5. Tools and libraries

| Part | Tool | Licence | Status |
|---|---|---|---|
| Model | Gemma 4 E2B | Apache-2.0 | In use (file not in the APK) |
| Model runtime, laptop build | LiteRT-LM Kotlin library | Apache-2.0 | In use |
| Model runtime, cloud APK | LiteRT-LM C library (release v0.21.0) through JNA 5.19.1 | Apache-2.0 (JNA used under Apache-2.0) | In use, not yet run on a phone |
| Phone-control code | Adapted from two MIT projects | MIT, notices in `THIRD_PARTY_NOTICES.md` | In use |
| Accessibility starting point | One file from droidpilot | MIT | In use |
| Speech in and out | Android's own recognizer and TextToSpeech | Part of Android | In use |
| Offline speech (later) | sherpa-onnx with IndicConformer | Apache-2.0 / MIT | Planned, not in the cloud APK |
| llama.cpp, llama-bro, SmolChat | Earlier model plan | MIT / Apache-2.0 | Not used since 18 Dec |
| Sentence embeddings | Sentence-Embeddings-Android | Apache-2.0 | Planned (issue #8) |
| Shizuku API | Optional settings path | Apache-2.0 | Not used |
| Tests | kotlin.test on the JVM; Maestro flows; adb fault switches | Apache-2.0 | 534 JVM tests pass |
| Website | Vite, React, TypeScript on Vercel | MIT | Live |

Reference repositories are kept as shallow submodules under `third_party/` (see `.gitmodules`).

## 6. AI skills and plugins used

- **Factory role skills** in `.claude/skills/`: `bharosa-overseer`, `bharosa-builder-app`, `bharosa-builder-matcher`, `bharosa-builder-recipes`, `bharosa-builder-voice`, `bharosa-reviewer`, `bharosa-tester`. Builders work in parallel, the reviewer checks each round, the tester owns the checklist.
- **UI studio** (Hari's UI/UX knowledge base): knowledge files such as DESIGN_SYSTEM, COLOUR_SYSTEMS, TYPOGRAPHY, ACCESSIBILITY, INTERACTION_DESIGN, and skills such as creative-direction, colour-system-design, typography-design, microinteractions, accessibility-audit. Kept on the `site/showcase` branch under `docs/design-studio` with an `AGENTS.md`. Used for the website and for the app's blueprint look.
- **Claude plugin skill:** design critique, used to plan the app redesign.
- **Connected services:** GitHub (code, issues, PRs), Vercel (website), Gmail (reading the shortlist mail for the Round 2 rules).

## 7. Build and run

**Cloud route (no Android SDK, no Google Maven):** `tools/apk-nosdk/build.sh [keystore]`. It uses Ubuntu's aapt2, dx, zipalign and apksigner and Robolectric's Android jars from Maven Central, fetches the LiteRT-LM C library and JNA by checksum, and fails if the INTERNET permission is missing from the APK (the cloud AI needs it since 20 Dec). Keep using the same debug key, or updates won't install over the old app. The key is kept outside the repo.

**Laptop route (Gradle, the real build):** in `android/`, run `.\gradlew.bat :core:test :app:assembleDebug` (see `android/README.md`). This build includes the Kotlin Gemma engine.

**Check without an SDK:** in `android/`, `gradle :core:test :appcheck:compileKotlin` runs the JVM tests and compiles the app against Android 16.

**Emulator or phone** (details in `docs/DEMO_RUNBOOK.md`):
1. Android 16 emulator (Google APIs image) or a phone with USB debugging.
2. `adb install -r bharosa-debug.apk`, then grant the mic, calendar, Do Not Disturb and modify-settings permissions (the onboarding asks for each).
3. Turn on Bharosa's accessibility service in Settings > Accessibility. A sideloaded app first needs App info > menu > Allow restricted settings.
4. Voice on the emulator: Extended controls > Microphone > "Virtual microphone uses host audio input", and allow the mic in Windows privacy settings.
5. Gemma: menu > Gemma model > get the file in the browser, then pick it. Or `adb push` it as `android/README.md` says. The cloud APK's library is for arm64 phones only, so a PC emulator stays on keywords.
6. Record with `scrcpy --record demo.mp4`.

## 8. Round 2 submission

Five links, from the team lead's portal, by Sun 20 Dec, 23:59 IST (internal target 8 PM): prototype, demo video, team video (60 to 120 s), code repository, pitch deck. Scoring: technical merit 35, innovation 20, business 20, phone readiness 15, team video 10. Top 15 announced 22 Dec; final 26 to 27 Dec in Bengaluru.

## 9. Still open

- The app has never run on a screen. Everything marked phone-only in the checklist needs a run on the emulator or a phone, above all the native Gemma engine in the cloud APK.
- Demo video and team video: Hari records them.
- Team names on the slide and a contact address on the site.
- A native check of every Hindi and Telugu line marked "needs native check".
- `main` still carries the old commit history with the reference names (and since 20 Dec so does `build/prototype-1`, which now follows `main`); cleaning it needs a force-push to `main`, which waits for Hari's yes.
- Whether to make a GitHub release with the APK (a public post, so Hari decides).
- Issues #2 to #12 (tool decisions) are still open; #17 (scam check) is an idea for later.
- Another cup entry is also named Bharosa; the rename question is still with Hari.

## 10. Next steps

The goals left open when the work stopped on 20 Dec, with where each one's partial work is, are listed in `docs/SCRATCHPAD.md` under "Next steps": Hindi and English only, permissions first, Gemma inside the APK, the Hindi and English fallback picker (multilingual-e5-small), and bringing every doc, the deck, the site and both APKs up to date. The cloud fallback over the Gemini API is done on `main`.
