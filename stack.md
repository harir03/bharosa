# Bharosa on the iQOO 16: tech stack and integration architecture

Written 15 Dec 2026 for the iQOO Builders Cup (Smart Living track). Updated 15 Dec, 9 PM IST to match the winners research in the project doc ("Winners, prior art and the iQOO stack"): Fix recipes lead, proof the judges can see, a fallback ladder so the demo never breaks, last edition's iQOO 15 numbers, and Qualcomm GenieX as an NPU path. Section 0 lists what changed. Updated 16 Dec with the Round 2 rules from the shortlist mail (section 6). Every number has a source. **Proven** means a public page shows it measured or documented. **Assumed** means it is our plan or an extrapolation that nobody has shown yet, so test it on the phone before saying it on stage.

## The one-line version

Bharosa is a normal Android app (Kotlin) that runs fully offline and leads with **Fix** (repairing the phone itself, which no earlier entry did): Indic speech in on the CPU, a small language model on the Snapdragon NPU that only *picks and fills* a tested recipe, deterministic executors that do the steps through Android's own APIs (accessibility only as a last resort), a spoken yes before anything risky, and Indic speech out. Its recipes are also exposed as Android AppFunctions, which is the door vivo's own system agent already uses for third-party tools in China. That is the "built into the phone" story.

## 0. What the winners research changed in the stack

| Finding (research doc) | What it changes here |
|---|---|
| Lead with Fix, not Do: Sahayak, Kairo, AASRA, PhoneOS AI and Genie already do voice-driven app tasks; none repairs the phone | Section 3a: ten Fix recipes are built first, each with an Android API to *detect* the fault and one to *fix* it. Do recipes come second |
| Pitch it as part of OriginOS, not a Play Store app | Unchanged: AppFunctions plus default-assistant role (sections 3 and 5). Stated plainly as the pitch, not the prototype |
| Let the judge break it and speak; RIFT's big-screen readout | New section 6a: live step readout, mirrored to the big screen, and an APK with no internet permission that a judge can check |
| Recipes first, model second; Vakyam's 0 ms fixed fallback | New section 2a: a four-step fallback ladder, including a no-model keyword matcher, and a heat check that drops to it |
| Real elders and real numbers; Tokito about 60 tok/s on the iQOO 15 | Section 2 adds last edition's iQOO 15 numbers; the test plan adds sessions with older relatives before 20 Dec |

## Layers: what runs where

| # | Layer | What we use | Runs on | Proven or assumed |
|---|---|---|---|---|
| 1 | Way in | Bharosa as the phone's default digital assistant (long-press side key), plus a big home-screen tile and a floating mic | App process | Android role API is proven; whether OriginOS India lets the side key go to a non-Jovi/Gemini assistant is **assumed** |
| 2 | Hear | Silero VAD, then AI4Bharat IndicConformer (one int8 model per language) through sherpa-onnx; English through NeMo fast-conformer | CPU, 2 to 4 threads | **Proven** on Android (several community packs) |
| 3 | Understand | Small LLM turns the transcript into `{recipe, slots}` JSON from a fixed list. Qwen3 1.7B Q4_0 GGUF on the Hexagon NPU via llama.cpp or Qualcomm GenieX, or Gemma 4 E2B via LiteRT-LM on the GPU. A keyword matcher with no model is the last fallback (section 2a) | NPU (or GPU, CPU) | Speed **proven** on last year's chips, including the iQOO 15 (team-reported); on the iQOO 16 chip **assumed** |
| 4 | Check | Rule-based risk gate: send, pay, delete, call, share are "risky"; Bharosa reads the action back and waits for a spoken "haan / avunu / yes" | CPU | Our design |
| 5 | Do | Tested recipes run by executors, in this order: Android intents and Settings panels, then settings writes (WRITE_SETTINGS / WRITE_SECURE_SETTINGS granted by adb), then AppFunctions of other apps, then AccessibilityService taps with a screen check after each step | App process | APIs **proven**; recipe library is ours to build |
| 6 | Speak | Android TextToSpeech with an installed Telugu/Hindi voice; fallback Piper or Indic tiny TTS through sherpa-onnx | CPU | **Proven** models exist; which voices OriginOS India ships is **assumed** |
| 7 | Built in | Each recipe also published as an AppFunction (Android 16+) so a system agent such as vivo's Blue Heart Small V can call it | App process | vivo's platform accepting AppFunctions is **proven for China**; for India **assumed** |
| 8 | Measure | Our own on-screen meter (latency per stage, battery drop, temperature, RAM) beside iQOO's HackTracker logs | App process | HackTracker fields **proven** from the rules page |
| 9 | Show | Live step readout (each check, each fix, ms per stage), mirrored to the stage screen; app built without the INTERNET permission | App process, laptop for mirroring | Permission model **proven** Android; mirroring allowed at the finale **assumed** |

## 1. Hearing Telugu and Hindi on the phone

- **IndicConformer, per language, int8, sherpa-onnx.** AI4Bharat's 120M-parameter Conformer, CTC head only, MIT licence. Community packs ship all 22 scheduled languages at about 140 to 198 MB each and load with sherpa-onnx's `OfflineRecognizer` / `OfflineNemoEncDecCtcModelConfig` on Android. Source: huggingface.co/parismitaglobalsolutions/indicconformer-sherpa-onnx; huggingface.co/mobilebytesensei/betterflow-indicconformer-ctc.
- **Hindi accuracy (proven, small test):** 14.2% word error on 25 FLEURS clips with the all-int8 file; 12.7% with the MatMul-only int8 file (198 MB). Source: huggingface.co/ngiftsun/indicconformer-hi-int8-sherpa.
- **Telugu accuracy is the weak spot.** The 120M Telugu export scored 45% word error on real Vaani field clips and its makers say not to use it without more testing (betterflow card above). The 600M multilingual model, split per language (about 659 MB int8), scored 11.5% on synthetic Telugu dialogues and loads in about 1.4 s on a Galaxy S25. Source: huggingface.co/Gowtham-Docglasses-AI/indic-conformer-600m-sherpa-onnx-int8. **Decision:** use the 600M Telugu file for the demo and test it with real elderly speakers before claiming a number.
- **Memory grows with how long someone talks.** Peak RAM is about 285 MB for a 5 s utterance, 350 MB for 10 s, 986 MB for 60 s (betterflow card). **Cap each utterance at about 10 s.**
- **Speed (proven):** one Hindi sentence decoded in 236 ms on a OnePlus CPU, 5 to 20 times faster than real time. Source: huggingface.co/datasets/Mr66/itantra-packs.
- **Smaller option:** Udgam Labs' Shruti (Hindi and a Telugu variant, about 30 MB, Apache-2.0) runs a 7 s sentence in about 1 s with 80 MB peak on a 2021 phone, but needs the Cactus engine. Source: github.com/udgamlabs/shruti. Worth a test as the low-memory path.
- Hinglish note: IndicConformer writes English words in Devanagari, so the recipe matcher has to accept "alarm" as "अलार्म".

## 2. The model that understands

The model never drives the phone freely. It reads the transcript and returns a recipe name and slots, about 20 to 40 output tokens. That keeps the answer under about a second, keeps heat down, and keeps Bharosa inside Google Play's rule that bans an AI from planning and acting through accessibility on its own (see section 4).

| Option | File | Measured speed | Where measured | Notes |
|---|---|---|---|---|
| **Qwen3 1.7B, Q4_0 GGUF, llama.cpp Hexagon backend** | 1.06 GB | 45.1 tok/s decode, 2,514 tok/s prefill | POCO F8 Ultra, Snapdragon 8 Elite Gen 5, Nov 2026 (pocketpal.dev/leaderboard/engines, xebench) | Same GGUF also runs on CPU (35.6 tok/s), so there is a fallback with no rebuild |
| Qwen3 1.7B, W4A16, Qualcomm GENIE-X (QAIRT) | per-chip bundle | 27.9 to 42.8 tok/s | xebench; huggingface.co/qualcomm/Qwen3-1.7B | Bundle is compiled per chip; needs QAIRT 2.50+ |
| **Gemma 4 E2B, LiteRT-LM, GPU** | 2.58 GB | 52 tok/s decode, 3,808 prefill, 0.3 s to first token, 676 MB peak CPU RAM | Galaxy S26 Ultra (developers.google.com/edge/litert-lm/models/gemma-4) | Google's own build; 140+ languages; also takes audio |
| Gemma 4 E2B, LiteRT-LM, NPU | 2.31 GB | about 29 to 31 tok/s on SM8650 | community build with an SM8850 file (huggingface.co/Fertroll10/gemma-4-E2B-it-litert-lm-npu) | Not an official Google bundle |
| Qwen3 1.7B on the iQOO 15's NPU (Tokito) | not stated | about 60 tok/s | iQOO 15, Snapdragon 8 Elite Gen 5, finale Oct 2026 (Tokito's LinkedIn post, read through a public index) | **Team-reported**, not independently measured |
| Gemma 4 E4B, LiteRT-LM, GPU (DailyFlow) | not stated | 12 to 16 tok/s | iQOO 15 (github.com/Thejas775/IQOO-Hackathon) | Bigger E4B model; E2B should be faster |
| Gemma 4 E2B, CPU (Vakyam) | not stated | 1.36 s per full sentence | iQOO 15 (github.com/harshadd-ops/vakyam) | Shows CPU-only is usable for short outputs |
| Any GGUF (Gemma 4, Qwen3.5) through Qualcomm GenieX | same GGUF | not published | Qualcomm developer blog, Jul 2026: Android Maven package, NPU by default (formerly NexaSDK) | MeshAI's docs call it the supported NPU path now that NNAPI is deprecated from Android 15 |

- **Pick (changed 18 Dec, Hari's choice):** Gemma 4 E2B through LiteRT-LM, GPU first and CPU if the GPU fails, as the planner. It is the smallest Gemma 4 model (2.3B effective parameters, `gemma-4-E2B-it.litertlm`, 2.58 GB), Apache-2.0, lists 140+ languages, and LiteRT-LM can force its answer into our JSON schema. Google's model card gives 52 decode tok/s and 676 MB peak CPU memory on a Galaxy S26 Ultra GPU (not reproduced by us). FunctionGemma 270M is smaller but English-only and under the Gemma Terms, so it is not used. Qwen3 is no longer planned. Telugu quality is **not verified**: test on 30 real Telugu and Hindi requests.
- **The iQOO 16 chip is new.** It uses Snapdragon 8 Elite Extreme Gen 6. No public LLM numbers exist for it yet, so last year's 8 Elite Gen 5 numbers are our floor (**assumed**). Vendor NPU bundles (LiteRT-LM, GENIE-X QAIRT) are compiled for one chip and failed on a near neighbour in a public bug report (github.com/qualcomm/ai-hub-models/issues/221), so a bundle for the new chip may not exist at the finale. The llama.cpp GGUF path avoids per-chip files, though its Hexagon backend still has to support the new NPU version (**assumed**). Always ship the CPU fallback.
- **Heat:** an 8B model on the iQOO 15 dropped from 11.8 to 5.3 tok/s as it went from 34.6 to 47.5 °C (MeshAI, earlier research). Short JSON answers from a 1.7B model avoid that.
- **Second NPU route:** Qualcomm GenieX takes the same Qwen3 GGUF file and runs it on the NPU from a Maven package, so if llama.cpp's Hexagon backend doesn't support the iQOO 16's NPU, switching costs a dependency, not a new model file. Whether GenieX supports the 8 Elite Extreme Gen 6 on day one is **assumed**. Don't use NNAPI; it is deprecated from Android 15.
- Load the model when the mic opens, unload after about 60 s idle.

## 2a. Fallback ladder: the demo works even if the model doesn't

Winners kept a path that could not fail (Vakyam's fixed sentence at 0 ms when the phone was hot; SecondSense's model ladder). Bharosa's ladder, tried in order:

1. Gemma 4 E2B on LiteRT-LM (GPU, then CPU; the NPU backend for the Final).
2. The same GGUF on the CPU (35.6 tok/s on last year's chip; no new file).
3. **No model:** a keyword and synonym matcher over the transcript for the 20 recipes ("notification / नोटिफिकेशन / నోటిఫికేషన్", "alarm / अलार्म", "data", "storage"). Runs in about 0 ms, and the recipe still asks its spoken yes.
4. A big-button list of the 20 recipes the user can tap, read aloud.

- **Heat check:** read `PowerManager.getCurrentThermalStatus()` (Android 10+) before each request; at `THERMAL_STATUS_SEVERE` or above, skip straight to step 3 and say so on the readout. `getThermalHeadroom()` (Android 11+) can warn earlier.
- Pick the step at runtime and show which one answered on the readout, so a judge sees that nothing was faked.

## 3a. Fix recipes first: detect, then fix

Each Fix recipe reads the fault through a public API where one exists, so Bharosa can say *why* before it touches anything. Fix actions follow the executor order in section 3. All APIs below are standard Android; which screens OriginOS 7 shows for the fix steps is **assumed** until we hold the phone.

| Fault the user describes | Detect with | Fix with |
|---|---|---|
| "Messages from one app aren't coming" | Accessibility read of the app's notification page, opened with `Settings.ACTION_APP_NOTIFICATION_SETTINGS` + `EXTRA_APP_PACKAGE` (no public API reads another app's notification switch) | Tap the switch on that page; check it reads on |
| App stops in the background | `PowerManager.isIgnoringBatteryOptimizations(pkg)` | Open `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`; OriginOS has its own background-app manager, so expect an extra accessibility step |
| Data saver on | `ConnectivityManager.getRestrictBackgroundStatus()` (reports Data Saver as it applies to Bharosa) | No public setter: open the Data Saver page and tap |
| Do Not Disturb hiding calls and messages | `NotificationManager.getCurrentInterruptionFilter()` | `setInterruptionFilter(INTERRUPTION_FILTER_ALL)` after the user grants notification-policy access once |
| Phone on silent | `AudioManager.getRingerMode()` | `setRingerMode(RINGER_MODE_NORMAL)` (needs the same policy access when leaving DND) |
| Airplane mode or mobile data off | `Settings.Global.AIRPLANE_MODE_ON`; `TelephonyManager` data state | Open the Internet panel (`Settings.Panel.ACTION_INTERNET_CONNECTIVITY`) and tap; apps can't flip airplane mode directly |
| Storage full | `StatFs` on the data partition | Open storage settings; any delete waits for a spoken yes |
| Text too small | `Settings.System.FONT_SCALE` | Write it with `WRITE_SETTINGS` (user grant) |
| Screen too dim or sleeps too fast | `SCREEN_BRIGHTNESS`, `SCREEN_OFF_TIMEOUT` | Write with `WRITE_SETTINGS` |
| Wi-Fi off | `WifiManager.isWifiEnabled()` | Open the Wi-Fi panel (`Settings.Panel.ACTION_WIFI`) and tap; direct toggling is blocked for apps since Android 10 |

- **Demo caution:** the stage demo runs in airplane mode to prove nothing goes to the cloud, so the fault a judge creates must be notifications, data saver, DND or silent mode, not "data won't connect", which the airplane mode itself would cause.

## 3. Doing the task: executors in order of preference

1. **Intents and Settings panels** (no special permission): set alarm (`AlarmClock.ACTION_SET_ALARM`), add a calendar event (`CalendarContract` insert), start navigation (geo / Maps intent), open the exact Settings page (`Settings.ACTION_*`). These are reliable and judges can see them happen.
2. **Settings writes** for "fix my phone" recipes: `WRITE_SETTINGS` (user grants it in-app) for font size, brightness, screen timeout; `WRITE_SECURE_SETTINGS` granted once with `adb shell pm grant <package> android.permission.WRITE_SECURE_SETTINGS` for things like turning on an accessibility service or location mode. Fine for the finale phone, which we install by adb anyway.
3. **AppFunctions** (Android 16+): call functions other apps expose, and expose Bharosa's own recipes. Source: Android Developers blog on AppFunctions (earlier research).
4. **AccessibilityService** only where no API exists (for example a WhatsApp video call to a named contact). Each step checks the screen before the next tap and stops on a mismatch. Sideloaded apps need "Allow restricted settings" in App info before accessibility can be turned on (Android 13+, Google help page). On the finale phone we can switch the service on over adb instead: `adb shell settings put secure enabled_accessibility_services <package>/<service class>`, then `adb shell settings put secure accessibility_enabled 1`.

## 4. Rules that shape the design

- **Google Play:** an AI that plans and acts through the Accessibility API on its own is banned unless the app is a real accessibility tool; a general voice assistant does not qualify; fixed rule-based scripts are allowed (Play policy page, earlier research). Bharosa's LLM only picks a tested recipe, which is the allowed shape.
- **Android 17 Advanced Protection** turns off accessibility for apps that are not accessibility tools; Android 16 lets banking and payment screens hide from such apps (Android Authority and Android Developers blog, earlier research). Bharosa never acts inside banking apps; it opens them and stops.
- Every risky step waits for a spoken yes. That is both a safety rule and a demo moment.

## 5. "Built into the phone", honestly

- **Proven (China):** vivo runs the Blue Heart Intelligent Open Platform, which takes Skills, Agents and Tools from outside developers and hands them to Blue Heart Small V (standard and Pro mode), global search and Small V suggestions. Tools can be vivo intents, web services, MCP servers or Google AppFunctions, and its docs call AppFunction the recommended path for Android 17 and later, for both China and export phones. Source: aitools.vivo.com.cn/docs (Blue Heart Intelligent Open Platform guide, section 5.2.1). vivo also opens on-device AI kits (JoviKit, GPTKit, VCAP model acceleration) on developers.vivo.com, China only as far as we can see.
- **Assumed (India):** that iQOO 16 phones in India will run an agent that calls third-party AppFunctions. India's OriginOS uses Gemini for its assistant (Gizmochina, OriginOS 6), and Gemini's phone-control preview is US and Korea only (earlier research).
- **What we claim on stage:** "Bharosa works as an app today. Every recipe is also an AppFunction, the same standard vivo's own agent platform already accepts, so vivo could ship Bharosa's recipe library as a system feature without rebuilding it." Do not claim that iQOO has agreed to anything.
- A true system app needs vivo's platform signing keys, which outside teams cannot get. Not a realistic route for the hackathon.

## 6. How the finale measures performance, battery and heat

- **Proven (Builders Cup rules page):** iQOO's HackTracker app logs battery, heat, memory, CPU and GPU load, frame rate, which phone features you used and the AI agent's steps, from phone handover to code freeze. It does not read content. Repos are locked and checked against the logs. Final scoring: working on the iQOO 16 30, AI plus phone use 20, HackTracker 10, innovation and track fit 15, business 15, pitch 10.
- **Proven (site and shortlist mail, checked 16 Dec):** Round 2 (prototype, 16 to 20 Dec) is scored differently: technical merit and feasibility 35, innovation 20, business viability 20, phone readiness 15, presentation (team video) 10. Any Android phone works for the prototype; only finalists build on the iQOO 16, collected at check-in on 26 Dec. AI may run on the phone, in the cloud or both, as long as the phone is central. So the NPU path matters for the Final, not for Round 2. See `docs/DEADLINES.md`.
- **What we do about it:**
  - Budget per request: hear under 1 s, understand under 1 s, act 1 to 5 s, about 2 to 3 W while active (**assumed**, measure it).
  - NPU for the model and CPU for speech, so they do not fight; nothing runs when the mic is closed.
  - Our own "meter" screen shows each stage's time, battery used per 10 tasks and phone temperature. Judges trust a number they can see on the phone in their hand.
  - Run 20 tasks back to back before the demo and keep the log, so we can quote "20 tasks, X% battery, peak Y °C" from our own phone.

## 6a. Proof the judges can see

- *(20 Dec: superseded. Hari chose "Add cloud, labelled": the APK has INTERNET for the labelled cloud AI only, on by default, off in Settings, never used by the scam check. The judge check is now the switched-off Cloud AI in Settings plus airplane mode.)* **No internet permission at all.** Build the APK without `android.permission.INTERNET`. Android then blocks every network socket from Bharosa, so "nothing goes to the cloud" is a fact a judge can check in App info > Permissions, not a claim. Models are copied onto the phone with `adb push`. A map route is handed to the Maps app by an intent; Maps uses the internet, Bharosa doesn't.
- **Live readout.** A panel shows each step as it happens: what Bharosa heard, the recipe picked and by which ladder step, each check ("Data Saver: off", "WhatsApp notifications: off"), each fix, and ms per stage. This is the RIFT pattern: the judge acts, the big screen shows what the phone understood.
- **Big screen.** Mirror the phone with scrcpy (open source, over USB) from a team laptop, or the phone's own screen cast. Whether the finale lets a laptop connect to the loaner phone is **not verified**; ask the organisers in Round 2.
- **Step log.** Write every agent step to a local JSON log with timestamps, so our numbers line up with HackTracker's agent-step log and the repo check.

## 7. Memory budget on a 12 to 16 GB phone (assumed from the numbers above)

| Part | RAM while active |
|---|---|
| Speech in (10 s cap) | about 350 MB, about 700 to 900 MB with the 600M Telugu file (**assumed**) |
| Planner model | about 1.1 to 1.5 GB (Qwen3 1.7B Q4_0) or about 0.7 to 1.7 GB (Gemma 4 E2B, by backend) |
| Speech out | about 50 to 150 MB |
| Total | about 2 to 3 GB, loaded only while Bharosa is listening |

## 8. Licences to watch

- IndicConformer: MIT. Qwen3: Apache-2.0. Gemma 4: Apache-2.0 (Google's LiteRT-LM page).
- Meta MMS-TTS voices are non-commercial (CC-BY-NC-4.0), so avoid them if we pitch a business. Piper Telugu voices (Padmavathi, Venkatesh) are listed as CC BY 4.0 (github.com/nickotmazgin/fluentvoice-pro docs/VOICE_LICENSES.md, not checked at the source). Indic tiny TTS Telugu is CC-BY-4.0 (huggingface.co/Maximilian228/Geode-TTS-Indic).

## What to test first on a Snapdragon phone (before the finale)

1. Gemma 4 E2B on 30 real Telugu/Hindi requests: right recipe picked?
2. 600M Telugu ASR with two elderly speakers: word error and load time.
3. 20 tasks back to back: battery and temperature.
4. Whether OriginOS lets Bharosa be the default assistant on the side key.
5. The fallback ladder: force each step (kill the NPU path, block the model file, heat the phone) and check the demo still finishes.
6. Three to five older relatives or neighbours try five Fix and five Do requests before 20 Dec; record what they said, what worked and what didn't, and put the result in the Round 2 video. Promise this only if the team can do it.
7. Ask the organisers whether a laptop can mirror the loaner phone on stage.
