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
| 20 Dec | Remove Telugu, keep Hindi and English | Not finished (Next steps 1) |
| 20 Dec | Bundle the model with the app; a cloud API fallback if it can't be bundled (Gemini) | Cloud fallback done on `main`; bundling not finished (Next steps 3) |
| 20 Dec | Permissions first in the walkthrough, then the main screen | Not checked (Next steps 2) |
| 20 Dec | Resolve the merge conflicts and merge everything | Done: `build/prototype-1` is inside `main` |
| 20 Dec | Stop and write down the goals | Done (Next steps below) |

## What the app does now (as of 20 Dec, 02:15 IST; the README on `main` describes the app as it is now)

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

## Next steps (goals started on 20 Dec and not finished)

Hari asked on 20 Dec to stop, merge, and write down where the work was heading. The merge is done: `build/prototype-1` is fully inside `main`. These are the goals that were left open, each with where its partial work sits.

1. **Hindi and English only.** Hari: "remove telugu and keep only for hindi and english". Not done: `main` still offers Telugu (and since 20 Dec writes Telugu in Devanagari letters for a Hindi voice). Partial work on branch `work/no-telugu` (one commit on the older app; the rest as a patch in the project files, `bharosa-build/no-telugu-uncommitted.patch`). It predates the remade app on `main`, so it has to be redone on `main`, not merged.
2. **Permissions first, then the main screen.** The walkthrough must get every permission done (any skipped one offered again at the end) before the screen where people ask for things. The remade setup on `main` uses a pointer for each permission; checking that it covers every permission the app uses was not finished.
3. **Gemma inside the APK.** Hari: "i download the app and i get all the features along with the model". The cloud computer can't reach Hugging Face, so the model (about 2.6 GB, size not re-checked) can only be packed on the laptop. Started on branch `work/bundle` (commit b656563): the model goes in as a stored native-library entry that the installer unpacks to a real file, so both engines read it by path from the first open, and `tools/apk-nosdk/check_zip.py` checks the entry. Unverified: whether a phone installs an APK above 2 GB, and the phone then holds the model twice (in the APK and unpacked). Still to do: the Gradle option for the laptop build, a test install, and the docs.
4. **Fast fallback for Hindi and English when Gemma doesn't load.** Kev is English only, so multilingual-e5-small (covers Hindi and English) is the better fit. Started on `work/bundle` (commit 7355d53): tokenizer, pooling and nearest-example picker in `:core`; wiring into the app and packing the e5 files is in `bharosa-build/bundle-uncommitted.patch`. Needs ONNX Runtime (on Maven Central) and the model files (Hugging Face, laptop only).
5. **Cloud fallback over the Gemini API.** Done on `main` by 20 Dec: the app asks Gemini through the site's endpoint (`api/ai.mjs`), the key stays in Vercel, and a Settings switch turns it off. The app now has the INTERNET permission for this alone.
6. **Every doc, the deck, the site and both APKs brought up to date** with the above (Telugu removed, cloud AI, internet permission). Partly done on `main` (README, site); this scratch pad's "What the app does now" and the feature checklist still describe the 20 Dec morning build; the README on `main` describes the app as it is.

## Log

- 20 Dec 00:40: voice problems on screen (d18a8ca); step-by-step tasks in other apps (fbca419); history of `build/prototype-1` cleaned of reference names and force-pushed; licence notices (b0ce59e); blueprint look (84e932e); issue #17; this file.
- 20 Dec 01:00: pointer that glides (91381a2), onboarding wizard and languages (0ad8e28), explain and camera (893d6b1), built side by side and merged (b388326), wired into the home screen (64834e9). 526 tests; checklist 26/62/12/20 = 120; APK rebuilt with the same key, still no internet permission.
- 20 Dec 02:15: Gemma in the cloud APK through LiteRT-LM's C library and JNA (e8d1024, 1228557, 1ec41a8, merged 5def556), Gemma model screen, file picked in place. APK now 24 MB (the keyword-only build kept as bharosa-debug-lite.apk). 534 tests. docs/PROJECT_HANDBOOK.md added. Not yet run on a phone.
- 22 Dec: stopped on Hari's word. `build/prototype-1` brought up to `main` (it was already merged in); unfinished work saved on branches `work/no-telugu` and `work/bundle` and as patches in the project files; Next steps written.
