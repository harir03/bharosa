# Scratch pad: what Hari asked, what was done, what was added

A running log, newest at the bottom of each section. Updated with every build commit from 20 Dec on. Dates are IST. The day-by-day detail is in `git log` on `build/prototype-1`; this file is the summary.

## What Hari asked for (in his words, shortened)

| Date | Ask | Status |
|---|---|---|
| 16 Dec | Read the mail for deadlines; a judge-style win plan; plan in the README | Done (docs/DEADLINES.md, WIN_STRATEGY.md, PLAN.md; merged to main on his yes) |
| 16 Dec | Find reusable open-source parts per layer, check licences | Done (docs/OSS_PICKS.md, OSS_REVIEW.md; issues #2-#12 for his decisions) |
| 17 Dec | "Start on bharosa ... test each and every part that we presented" | Done: Kotlin app on `build/prototype-1`, every presented feature in docs/FEATURE_CHECKLIST.md |
| 17 Dec | Run it as a factory: builders with role skills, a reviewer, a tester, an overseer | Done (.claude/skills/, review rounds in docs/REVIEW_candidate-1*.md) |
| 17 Dec | "Add me as doing the commits ... remember it for future" | Done: every commit authored and committed as Hari, with a Co-Authored-By: Claude line; history rewritten 17 Dec |
| 17 Dec | Accept the Android SDK licence and build the APK on GitHub Actions | Workflow added; every run blocked by a billing lock on Hari's GitHub account |
| 18 Dec | Continue the implementation, APK downloadable by today end | Done: cloud APK built without Google's servers (tools/apk-nosdk), in the project files |
| 18 Dec | Latest Android, test on his PC, record a video | Android 16 target done; the emulator run and video wait on the laptop |
| 18 Dec | "Instead of qwen we will use gemma models" | Done: Gemma 4 E2B (Apache-2.0) on LiteRT-LM; deck and docs updated |
| 18 Dec | Show which button to press where accessibility can't press it | Done: guided mode (ring, arrow, spoken step) |
| 18 Dec | A website with a QR to download the app and the test video; major UI change | Website: separate thread (live at bharosa-site.vercel.app). App UI: done, then redone in blueprint on 20 Dec |
| 19 Dec | Continue where we left off | Done: slow-network check, deck says Gemma, demo runbook |
| 20 Dec | "Voice doesn't work" | Fixed: Bharosa now says why (no recognizer, no language pack, no voice) instead of a dead mic |
| 20 Dec | Take the phone-control blocks from the reference apps, no names in the repo | Done: adapted from two MIT projects, names only in THIRD_PARTY_NOTICES.md (the licence needs them) |
| 20 Dec | Clean the history | Done for `build/prototype-1` (force-pushed; backup bundle in the project files). `main` still has the old commits through PR #14 |
| 20 Dec | A cursor that moves to what to change, like the reference apps | Done (91381a2): a white pointer glides to the control, then pulses |
| 20 Dec | Highlight things and explain them ("this is that") | Done (893d6b1): "what is on this screen?" rings each control and says what it does |
| 20 Dec | Point the camera and it says how something is done | Done (893d6b1), works only with the Gemma model on the phone (laptop build) |
| 20 Dec | Languages downloaded with the app or inside the app | Done (0ad8e28): Menu → Languages and an onboarding step ask Android to download each one (Bharosa itself has no internet permission) |
| 20 Dec | Onboarding asks for every permission | Done (0ad8e28): 8 steps, each read aloud |
| 20 Dec | UI in the blue blueprint style, using the UI design skills | Done (84e932e): the site's quiet blueprint in the app |
| 20 Dec | An issue for "is what's on the screen a scam or fake" | Done: issue #17 (not built) |
| 20 Dec | This scratch pad | Done (this file) |
| 20 Dec | Pack the conversation, links, plugins and setup in one doc in git | Done: docs/PROJECT_HANDBOOK.md |
| 20 Dec | When something looks impossible, find another route before saying so | Standing rule for the build |

## What the app does now (built; most of it checkable only on a phone)

Fixes, each after a yes:
- Calls not ringing (silent, Do Not Disturb, ring volume).
- WhatsApp (or another app's) messages not coming: notifications switch pressed for the person, or guided.
- Messages come late: the app's battery page, guided to Unrestricted.
- Internet not working: airplane mode, Data Saver, no network, connected without internet, a very slow (2G-only) mobile network; guided to the switch.
- Text too small, screen too dark.
- Phone full: old videos to the bin.

Everyday tasks, each after a yes:
- Torch, alarm (also a daily medicine alarm), volume up, doctor's visit in the calendar (read back afterwards), route to a place.
- "What time on Friday?": asks only what is missing.
- Two tasks in one sentence.

Doing things in other apps:
- A task in an app, one step at a time: a bar with Speak, Do it, Move and Stop; a yes before every step; never pay, send, delete, install or sign in; stops on password, OTP and card screens; payment and bank apps only opened. Gemma proposes the steps; with no model, it opens an app and searches in it.
- Guided mode: a ring, an arrow and a spoken step where Bharosa may not press.

Talking and listening:
- Telugu, Hindi and English; the language follows the phone and is remembered.
- Voice problems said on screen; the phone's voice-typing screen as a fallback; typed answers count as answers.

Explaining:
- "What is on this screen?": a pointer glides to each control, a ring marks it, Bharosa says what it does.
- "What should I do here?" with the camera: Gemma reads the photo and says the steps (model needed).

Setting up: an 8-step onboarding (language, mic, calendar, Do Not Disturb, modify settings, accessibility, languages, Start) and a Languages screen with downloads.

Ways in: launcher, side key (as the digital assistant), Quick Settings tile, floating mic over other apps.

Safety: no internet permission; every change asks a yes; Undo within 30 minutes; never acts on a locked phone, permission dialogs or password screens.

Look: quiet blueprint (blue, white ink, cyan labels, drafting grid), big text and buttons, captions for everything spoken, a Details card with the live meter (time per step, battery, temperature, RAM) and the step readout.

Model: Gemma 4 E2B through LiteRT-LM on the GPU, CPU if not. The laptop build uses the Kotlin library; the cloud APK now carries LiteRT-LM's C library (arm64) and runs it once the person picks the model file (menu, Gemma model). Keywords and big buttons always work without it.

## Log

- 20 Dec 00:40: voice problems on screen (d18a8ca); step-by-step tasks in other apps (fbca419); history of `build/prototype-1` cleaned of reference names and force-pushed; licence notices (b0ce59e); blueprint look (84e932e); issue #17; this file.
- 20 Dec 01:00: pointer that glides (91381a2), onboarding wizard and languages (0ad8e28), explain and camera (893d6b1), built side by side and merged (b388326), wired into the home screen (64834e9). 526 tests; checklist 26/62/12/20 = 120; APK rebuilt with the same key, still no internet permission.
- 20 Dec 02:15: Gemma in the cloud APK through LiteRT-LM's C library and JNA (e8d1024, 1228557, 1ec41a8, merged 5def556), Gemma model screen, file picked in place. APK now 24 MB (the keyword-only build kept as bharosa-debug-lite.apk). 534 tests. docs/PROJECT_HANDBOOK.md added. Not yet run on a phone.
