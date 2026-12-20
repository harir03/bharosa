# Bharosa

Bharosa is a voice helper built into the phone for elders. They say what is wrong in their own language, and it fixes the phone for them: a setting, a stuck app, a call or payment step. Built for the iQOO Builders Cup 2026.

Live demo site: https://bharosa-demo.vercel.app

## Where we are (16 Dec 2026)

Shortlisted for Round 2, the prototype round. The five links (prototype, demo video, 60 to 120 s team video, this repo, pitch deck) are due from the portal by **20 Dec, 23:59 IST**; the top 15 are announced on 22 Dec and build on the iQOO 16 at the Final in Bengaluru on 26 and 27 Dec.

| Doc | What it holds |
| --- | --- |
| [`docs/DEADLINES.md`](docs/DEADLINES.md) | Every date, the five links, both scoring tables, and what is still not confirmed |
| [`docs/WIN_STRATEGY.md`](docs/WIN_STRATEGY.md) | How each criterion is won, the weak spots and what we do about each |
| [`docs/PLAN.md`](docs/PLAN.md) | The day-by-day build plan with checkpoints and a cut list |

The build plan in simple steps, with the tool for each step, is under [Implementation plan](#implementation-plan-in-simple-steps) below.

### Build status (19 Dec 2026, branch `build/prototype-1`)

- **App:** Kotlin, Android 10 to 16 (target API 36). Since 20 Dec the app asks for INTERNET for one thing only: the labelled cloud AI (Google Gemini through Bharosa's own endpoint), which is on by default, is named as cloud AI that uses the internet on the status line, the readout and its Settings switch ("Cloud AI (uses internet)"), can be switched off there, and is never used by the scam check. 12 recipes (7 fixes, 5 everyday tasks). Every change asks a spoken or tapped yes first, and Undo puts a change back without asking for 30 minutes.
- **New since 18 Dec:** Gemma 4 E2B as the recipe picker (Apache-2.0, through LiteRT-LM; the cloud-built APK leaves it out and picks with keywords), guided mode (a yellow ring, an arrow and a spoken step where Bharosa may not press a button itself), a slow-network check, an elder-first look on the phone's own light or dark theme, voice problems said on screen, and tasks in other apps done step by step (each step waits for Do it).
- **Checked here:** 534 JVM tests pass, and the app sources compile against Android 16. [`docs/FEATURE_CHECKLIST.md`](docs/FEATURE_CHECKLIST.md) marks every presented feature as tested here (26), built but only checkable on a phone (62), not built (12) or a claim or plan (20).
- **Not yet:** the app has not been run on a phone or emulator, Hindi and Telugu lines need a native speaker's check, and the model has not been timed on a phone.

## How Bharosa works

![How one request moves through Bharosa, and which open-source tool does each step](docs/img/architecture.svg)

Everything in the picture runs on the phone. The one exception is the cloud AI: when it is on (the default) and no model is on the phone, what the model would have read goes to Bharosa's endpoint, which asks Google Gemini: the request words, the camera photo, and for step-by-step tasks and the screen tour the words on the other app's screen. With the Cloud AI switch off in Settings, Bharosa itself sends nothing; the keyword matcher, every fix and the on-phone Gemma model need no network, and the scam check never uses the cloud. Speech is heard on the phone by sherpa-onnx once its models are installed; until then, or for a language it has no model for, the phone's own speech service is used, which may use the internet unless airplane mode is on.

1. **Mic:** the elder taps one big button and speaks. Android's own `AudioRecord` records it.
2. **Hear:** Silero VAD (run by sherpa-onnx) notices when speech starts and stops, so the elder doesn't have to press anything again. Each request is capped at about 10 seconds.
3. **Speech to text:** IndicConformer (run by sherpa-onnx) turns Hindi, Telugu or English speech into text, offline.
4. **Recipe picker:** Bharosa never invents steps. It only picks one recipe from a fixed list of tested fixes, plus its details (for example which app). It tries four ways in order, and the readout shows which one answered:
   - a) Gemma 4 E2B through LiteRT-LM, allowed to answer only in a fixed JSON shape (the keywords still decide when the two disagree);
   - b) a small embedding model that finds the closest recipe by meaning;
   - c) a keyword matcher that knows the trigger words in all three scripts;
   - d) a list of big buttons the elder can tap.
5. **Heat check:** if the phone is too hot, Bharosa skips the model and goes straight to step b or c, so it never makes a hot phone worse.
6. **Risk gate:** anything that sends, pays, deletes or calls is read back first. It goes ahead only on a spoken "haan", "avunu" or "yes". Anything else cancels.
7. **Executors:** the fix itself. First choice is a plain Android intent or settings page, then a direct settings write, and only as a last resort an accessibility tap.
8. **Check:** Bharosa reads the setting or the screen again to make sure the fix really worked, and says so if it didn't.
9. **Speak:** Android's text-to-speech tells the elder what was wrong and what it fixed. sherpa-onnx TTS is the backup if the phone has no voice for that language.
10. **Readout and log:** every step and its time in milliseconds shows live on screen and is saved to a file, so a judge can see exactly what happened.

## The open-source tools and what each one is for

Each tool below was checked for licence, network use and size in [`docs/OSS_REVIEW.md`](docs/OSS_REVIEW.md). Each has a GitHub issue where Hari decides whether we use it. Nothing is merged into `main` until he says so.

| Step | Tool | What it does for Bharosa | Decision |
| --- | --- | --- | --- |
| 2, 3, 9 | sherpa-onnx (Apache-2.0) | Runs the speech detector, the speech-to-text model and the backup voice, all offline | [#2](https://github.com/harir03/bharosa/issues/2) |
| 4a | LiteRT-LM (Apache-2.0) | Runs Gemma 4 E2B on the phone's GPU (CPU if not), and limits its answer to our recipe JSON | [#6](https://github.com/harir03/bharosa/issues/6) |
| 4a | llama-bro, core modules only (Apache-2.0) | Kotlin wrapper for llama.cpp. Not used in the build since 18 Dec, when Gemma 4 E2B on LiteRT-LM replaced Qwen3 | [#4](https://github.com/harir03/bharosa/issues/4) |
| 4a | SmolChat's `smollm` module (Apache-2.0) | Backup llama.cpp wrapper. Not used in the build since 18 Dec | [#5](https://github.com/harir03/bharosa/issues/5) |
| 4a | Gemma 4 E2B (Apache-2.0, checked 18 Dec on its model card) | The model LiteRT-LM runs; `gemma-4-E2B-it.litertlm`, 2.58 GB, copied to the phone with adb | [#6](https://github.com/harir03/bharosa/issues/6) |
| 4 | Ideas from Google's gallery app (FunctionGemma) | Shows how a small model picks one action from a list; we copy the idea, not the app | [#7](https://github.com/harir03/bharosa/issues/7) |
| 4b | Sentence-Embeddings-Android + multilingual-e5-small | Picks a recipe by meaning without a language model | [#8](https://github.com/harir03/bharosa/issues/8) |
| 7 | Shizuku API (optional) | Lets some settings change without accessibility, but needs setup after each reboot | [#9](https://github.com/harir03/bharosa/issues/9) |
| 7, 8 | One file from droidpilot (MIT) | Starting point for the accessibility service that taps and reads the screen | [#10](https://github.com/harir03/bharosa/issues/10) |
| Testing | Emulator, adb fault switches, Maestro | Create each fault on demand and replay the fix on a PC before the phone | [#11](https://github.com/harir03/bharosa/issues/11) |
| Not used | Kev decision models | English only and no Android build yet; dropped for Round 2 | [#12](https://github.com/harir03/bharosa/issues/12) |

### Phone control

Bharosa's accessibility layer (pressing a Settings switch, guided mode, and doing a task in an app one step at a time) includes code adapted from open-source projects under the MIT licence; [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) names them, with their copyright and licence text.

| Step | What Bharosa does |
| --- | --- |
| Open | Pick Bharosa as the digital assistant, so the side key opens it; Quick Settings tile and floating mic |
| 6 | At the yes, read the screen again and act only on the same page; never tap pay, send, delete, install or sign in; stop on OTP, password or card screens |
| 7 | Click by the control's label; touch the screen only when the control has no click action; never on a locked phone, a permission dialog or a password field |
| 7 | Tasks in other apps: a bar shows each step with Speak, Do it, Move and Stop; Gemma 4 E2B proposes the step, or the local route opens an app and searches in it with no model |
| 7 | A pointer and a ring show which control is about to be tapped, before the yes |
| 8 | Re-read the page or the switch after each step |

## Implementation plan in simple steps

The full day-by-day plan with checkpoints is in [`docs/PLAN.md`](docs/PLAN.md). This is the same order, with the tool each step uses. After step 1 the app can always be submitted; each later step is an upgrade we can drop if it slips.

**Step 0, setup (16 Dec night)**
- Make the Android project (Kotlin, Compose, no INTERNET permission) and pick the test phone. *(20 Dec: INTERNET was added for the labelled cloud AI; see Build status.)*
- Write 30 test requests in Hindi, English and Telugu with the recipe each should pick.
- Set up the PC test kit: emulator, `tools/test/faults.ps1` to switch faults on and off, Maestro flows ([#11](https://github.com/harir03/bharosa/issues/11)).

**Step 1, the part that can't fail (17 Dec)**
- Home screen: big mic button, a text box, and the live readout.
- Recipes as JSON files, and the keyword matcher (ladder step c). No model yet.
- Four Fix recipes, each with detect, fix and check: Do Not Disturb, silent mode, Data Saver, one app's notifications.
- The accessibility service for the notifications fix, started from the droidpilot file ([#10](https://github.com/harir03/bharosa/issues/10)).
- Check: each fault, switched on with the adb script, is fixed from a typed request 10 times in a row.

**Step 2, voice in and out (18 Dec)**
- Add sherpa-onnx with Silero VAD and IndicConformer, Hindi first, then English, then Telugu if it holds up ([#2](https://github.com/harir03/bharosa/issues/2)).
- Android text-to-speech for replies.
- The risk gate with the spoken yes.
- Three Do recipes: medicine alarm, doctor's visit in the calendar, route to a hospital.
- Check: a spoken Hindi request is fixed and answered aloud in airplane mode.

**Step 3, the model and the ladder (19 Dec, until 6 PM)**
- Gemma 4 E2B on the GPU (CPU if not) through LiteRT-LM, answering only in recipe JSON ([#6](https://github.com/harir03/bharosa/issues/6)). Changed from Qwen3 on 18 Dec, Hari's choice; built on build/prototype-1, not yet run on a phone.
- Wire the ladder: model, then embeddings ([#8](https://github.com/harir03/bharosa/issues/8), optional), then keywords, then big buttons.
- Heat check that skips the model when the phone is hot.
- Run the 30 test requests through each picker and write the pass rates here.
- Check: pull the model file out and the app still works through the lower steps.

**Step 4, proof and submission (19 to 20 Dec)**
- Short tests with older relatives, the team video, and the demo video in airplane mode.
- Deck with real numbers, APK in a GitHub Release, the five links checked.
- Submit by 8 PM IST on 20 Dec.

NPU work (llama.cpp's Hexagon backend through llama-bro) waits for the Final; Round 2 allows any Android phone.

## What is in this repo

| Folder or file | What it holds |
| --- | --- |
| `docs/` | Deadlines, win strategy, the build plan, the open-source review and the architecture picture (`docs/img/`) |
| `stack.md` | The technical stack: on-device planner, recipes, fallbacks and the numbers behind each choice |
| `source/` | The script that builds the pitch deck (`build.js`, PptxGenJS) and its slide images |
| `Bharosa_iQOO_Builders_Cup.pptx` / `.pdf` | The exported pitch deck |
| `Bharosa_slide_text.md` | Every slide's text and speaker notes, for review |
| `android/` | The Bharosa Android app (Kotlin): `core/` logic with tests, `app/` the phone app |
| `website/` | The website, deployed to Vercel (with `api/` for the labelled cloud AI) |
| `web-demo/` | The first static demo site |
| `video/source/` | HTML scenes, render and music scripts for the 54 s concept demo |
| `video/source/v2/` | Source for the launch film v2 recut |

The rendered videos (`.mp4`) and generated music (`.wav`) are not committed because of their size. Re-render them from `video/source`.
