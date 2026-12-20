# Bharosa

Bharosa is a voice helper built into the phone for elders. They say what is wrong in their own language, and it fixes the phone for them, helps with tasks in other apps, and checks whether a message or a photo is a scam or made by AI. Built for the iQOO Builders Cup 2026.

## Round 2 links

| Link | Where |
| --- | --- |
| Prototype | https://bharosa-site.vercel.app/ |
| Demo video | The intro film on the website: https://bharosa-site.vercel.app/#film (file: [`website/public/video/bharosa-intro.mp4`](website/public/video/bharosa-intro.mp4)) |
| Team video | https://youtu.be/2_RyzmylsUk?si=N-WR4M4LUDC2onQw |
| Code | https://github.com/harir03/bharosa |
| Pitch deck | https://drive.google.com/drive/folders/1-Z1TAd3g6DOzpisdo-2RGNWwR8RBifuj?usp=sharing |

## What the app does (20 Dec 2026, `main`)

- **Talk to it:** one blue mic at the bottom. Say what is wrong in English, Hindi or Telugu (English is the default). Bharosa says what it found and asks before it changes anything; a spoken or tapped "no" always wins. Undo puts a change back for 30 minutes.
- **Fixes:** calls not ringing, an app's messages not coming, internet not working, text too small, screen too dark, phone full, Bluetooth earphones, Wi-Fi, mic or camera blocked for an app, auto-rotate, keyboard language, and more. Each fix is checked again after it is made.
- **Everyday tasks:** medicine reminders, a doctor's visit in the calendar, call family, a route, and tasks inside other apps done one step at a time, each step waiting for Do it. Bharosa never presses pay, send, delete, call or block, and stops on OTP, password, card and bank screens and on the lock screen.
- **Setup with a pointer:** a short setup picks the language and a voice, then a pointer shows the exact switch for each permission, and everything (speech, voices, the on-phone AI) downloads during setup.
- **Scam check and AI-or-not:** from Bharosa, the side key or the floating mic, Bharosa reads the message, photo or video on screen and says in plain words whether it looks like a scam or is likely made by AI.
- **Trusted people:** add a son, daughter or friend. From a scam or AI result, Bharosa can prepare a WhatsApp or SMS message to them with a picture of the screen (codes and numbers hidden); the person presses Send. When they reply, the answer shows over the app and is read aloud.
- **Over other apps:** the pointer's caption box (Again, Skip, Stop), the task bar, a numbered "what's on this screen" tour, the scam and AI sheets, and the floating mic, all in the same paper look.
- **Accessibility:** big text, reading the screen aloud, slower speech, and a choice of voice.
- **Cloud AI (labelled):** when no model file is on the phone and the "Cloud AI (uses internet)" switch is on (the default), Bharosa asks Google Gemini through its own endpoint on the website (`api/ai.mjs`; the key stays in Vercel). Turn the switch off in Settings and Bharosa itself sends nothing.

The look: warm paper, black ink, ruled lines, one blue for the mic and the main action. All screens: [`docs/img/ui/Bharosa_remake_UI_screens.pdf`](docs/img/ui/Bharosa_remake_UI_screens.pdf).

### How it fits together

![Architecture: the website on Vercel with the cloud AI endpoint, the Bharosa app, and Android underneath](docs/img/diagrams/architecture.png)

*The website hands out the APK and hosts `/api/ai`; the app hears, picks a tested fix, asks first and acts through Android; the orange path to the cloud models is used only when the Cloud AI switch is on.*

![User flow: fixing something, and checking a scam or AI picture with a trusted person](docs/img/diagrams/user-flow.png)

*One request: Bharosa says what it found, waits for a yes (no always wins), fixes, checks and speaks the result; a scam or AI check can end with a message you send to a trusted person, whose reply shows over the app.*

Sources: [`docs/img/diagrams/`](docs/img/diagrams/) (HTML and SVG, rebuilt with `build_diagrams.py`).

### Try it

Install the debug APK (`bharosa-main-20dec.apk`, Android 10 to 16). It is signed with the same debug key as the 20 Dec remake APK; uninstall any older prototype first. Then open Bharosa and follow setup.

### Build and test

- App: `android/` (Kotlin; `core/` is plain Kotlin with JVM tests, `app/` is the phone app with Compose screens). With the Android SDK: `cd android && gradle :core:test :app:assembleDebug :app:testDebugUnitTest`. Without the SDK, `gradle :appcheck:compileKotlin :composecheck:compileKotlin` checks that the app compiles, and `gradle :composecheck:previews` draws every screen to PNG. See [`android/README.md`](android/README.md).
- Checked on 20 Dec: 952 core tests and 70 app (Robolectric) tests pass, and the debug APK builds. Not yet run on a phone; Hindi and Telugu lines need a native speaker's check.
- Website: `website/` (Vite + React), deployed to Vercel with `api/ai.mjs`. `cd website && npm ci && npm run build`.

### Round 2 (history)

Shortlisted for Round 2 of the iQOO Builders Cup 2026, the prototype round; the five links were due on 20 Dec, 23:59 IST, and the Final is in Bengaluru on 26 and 27 Dec.

| Doc | What it holds |
| --- | --- |
| [`docs/DEADLINES.md`](docs/DEADLINES.md) | Every date, the five links, both scoring tables |
| [`docs/WIN_STRATEGY.md`](docs/WIN_STRATEGY.md) | How each criterion is won, the weak spots and what we do about each |
| [`docs/PLAN.md`](docs/PLAN.md) | The day-by-day build plan with checkpoints and a cut list |
| [`docs/FEATURE_CHECKLIST.md`](docs/FEATURE_CHECKLIST.md) | Every presented feature: tested, built (phone-only) or not built |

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
6. **Risk gate:** every change is read back first and goes ahead only on a spoken "haan", "avunu" or "yes", or a tapped Yes; anything else cancels. Bharosa never presses pay, send, delete or call itself: a message is only prepared, and the person presses Send.
7. **Executors:** the fix itself. First choice is a plain Android intent or settings page, then a direct settings write, and only as a last resort an accessibility tap.
8. **Check:** Bharosa reads the setting or the screen again to make sure the fix really worked, and says so if it didn't.
9. **Speak:** Android's text-to-speech tells the elder what was wrong and what it fixed. sherpa-onnx TTS is the backup if the phone has no voice for that language.
10. **Readout and log:** every step and its time in milliseconds shows live on screen and is saved to a file, so a judge can see exactly what happened.

## The open-source tools and what each one is for

Each tool below was checked for licence, network use and size in [`docs/OSS_REVIEW.md`](docs/OSS_REVIEW.md). Each has a GitHub issue where Hari decided whether we use it.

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
| 7 | Tasks in other apps: a bar shows each step with Do it, Skip and Stop (Speak when no step is waiting); Gemma 4 E2B or the cloud AI proposes the step, or the local route opens an app and searches in it with no model |
| 7 | A pointer and a dashed box show which control is about to be tapped, before the yes; in guided mode the person taps it |
| 8 | Re-read the page or the switch after each step |

## Implementation plan in simple steps (Round 2, done)

The full day-by-day plan with checkpoints is in [`docs/PLAN.md`](docs/PLAN.md). This is the same order, with the tool each step uses. After step 1 the app can always be submitted; each later step is an upgrade we can drop if it slips.

**Step 0, setup (16 Dec night)**
- Make the Android project (Kotlin, Compose) and pick the test phone. *(The app has INTERNET for the labelled cloud AI only since 20 Dec.)*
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
