# Testing Bharosa on a Windows PC, and how close each option gets to the iQOO 16

Written 16 Dec 2026 on branch `oss/scout-1`. Nothing here was installed or run in this pass; every claim names where it was read. "Not checked" means exactly that.

## The short answer

- **Nothing on a PC reproduces an iQOO 16 running OriginOS.** I found no OriginOS emulator image or skin, and no public device farm that lists the iQOO 16. A stock Android emulator runs Google's own Settings app, so OriginOS's settings screens, its background-app manager and its accessibility quirks will not show up there.
- **What a PC does well:** the "brain" (speech recognition on recorded Telugu/Hindi WAV files, the recipe picker, the risk gate), the detection APIs, the stock-Android Fix recipes, the Do intents, the fallback ladder and the readout UI.
- **What only a real vivo/iQOO phone can verify:** the OriginOS-specific Fix steps, accessibility taps on OriginOS screens, the side-key assistant, and every speed, heat and battery number. The phone for the Final is handed out on 26 Dec; for Round 2 any Android phone counts (docs/DEADLINES.md), but a vivo or iQOO phone on OriginOS 6 or 7 is the only way to test OriginOS before then.

## 1. The phone on the PC: emulators

| Option | Licence / cost | Windows | How close to the iQOO 16 | Source |
|---|---|---|---|---|
| **Android Studio emulator, Google APIs x86_64 image, Android 15/16** (recommended) | Free; part of the Android SDK under Google's SDK licence (not open source) | Yes | Stock Android, not OriginOS. Real accessibility service, real Settings panels, real DND/ringer/WRITE_SETTINGS. Android 11+ Google APIs images translate ARM app code in-process, so an arm64-only build still runs, but build an x86_64 ABI as well for speed (sherpa-onnx and llama.cpp both build for x86_64) | android-developers.googleblog.com, "Run ARM apps on the Android Emulator" (Mar 2020) |
| Windows Subsystem for Android | Dead | No longer | Support ended 5 Mar 2025 | Windows Central, quoting Microsoft's docs |
| Genymotion Desktop | Proprietary; licence terms not checked | Yes | Stock-style Android images, no OriginOS. Not checked further: no reason to pick it over the free official emulator | – |

Emulator controls that matter for Bharosa (developer.android.com, "Extended controls", stored copy 15 Dec 2026):

- **Microphone:** "Enable Host Microphone Access" is off by default. With it on, the emulator hears the PC's microphone.
- **Battery:** charge level, charger, health (including "Overheated") and status can be set by hand.
- **Voice Assist:** sends the assistant key, so the "Bharosa as default assistant" path can be triggered.
- No CPU-temperature or thermal-status control is listed there. Use the shell command in section 4 instead.

**Speed on the emulator means nothing for the phone.** It measures the PC's CPU, and the emulator has no Hexagon NPU. Use the emulator for "does it work", never for "how fast".

## 2. Real Snapdragon or vivo hardware from the PC

| Service | Cost | What you get | vivo / iQOO / OriginOS? | Source |
|---|---|---|---|---|
| **Qualcomm AI Hub** (model speed on real Snapdragon phones) | Free ("currently completely free to use") | Upload a model (ONNX, TFLite, or Qualcomm's own format); it runs on a hosted real Snapdragon device and returns latency and memory. Run `qai-hub list-devices` to see which chips are there | Snapdragon chips, not OriginOS. LLMs "may fail out of the box" and models over 2 GB may fail to compile. Good fit for the speech model and a small picker; check whether the 8 Elite Gen 5 / iQOO 16 chip is listed | workbench.aihub.qualcomm.com FAQ, stored copy 26 Oct 2026. Python client and recipes: github.com/qualcomm/ai-hub-models (BSD-3-Clause, 1.3k stars, active 16 Dec 2026) |
| **Qualcomm Device Cloud (QDC)** | Free; minutes allocated per user, more on request | Interactive and automated sessions on real Qualcomm reference devices (QRD, MTP); adb over SSH port forwarding for mobile devices | Qualcomm reference phones, not OriginOS. Which mobile chips are listed was not checked | qdc.qualcomm.com/support/faq |
| **Samsung Remote Test Lab** | Free sign-up | Real Galaxy phones over the web, including the Galaxy S26 series | No vivo. Chips per model, adb and APK install were not stated on the pages read | developer.samsung.com/remote-test-lab (stored copy 16 Dec 2026); Samsung dev news, 26 Mar 2026 |
| TestMu AI (formerly LambdaTest) real devices | Free plan: 5 sessions a month, 2 minutes each | Real phones in a browser | Older vivo only: Y22, Y20g, V20, T1 5G (Android 11 to 14). No iQOO | testmuai.com device list |
| BrowserStack App Automate | Paid | Real phones | No vivo or iQOO listed | browserstack.com device list |
| vivo's own cloud real-device service (China) | Free, per a developer comparison post | Remote real vivo phones with log collection; **no remote adb** | Likely the closest thing to a real vivo phone with OriginOS, but this is the China OriginOS build, not India's. iQOO 16 availability, sign-up rules for non-China developers and its address were **not checked** | v2ex.com/t/1079145 (comparison of Chinese OEM device clouds) |
| Firebase Test Lab | Spark plan: 5 physical + 10 virtual test runs a day | Automated Espresso/Robo runs on real devices | Being shut down on 30 Sep 2027; device list not checked | firebase.google.com/docs/test-lab/usage-quotas-pricing |

**Suggestion:** for model speed use Qualcomm AI Hub (free, real Snapdragon NPU numbers); for OriginOS behaviour, borrow any recent vivo or iQOO phone on OriginOS 6 or 7 for a day.

## 3. Which recipes the emulator can and can't verify

| Recipe or part | Emulator | Needs a real vivo/iQOO phone | Why |
|---|---|---|---|
| Do Not Disturb, silent mode, font size, brightness, screen timeout | Yes | Recheck once | Public Android APIs; the same calls work on stock Android |
| Alarm, calendar event, maps navigation (intents) | Yes (Google APIs image has these apps) | Recheck once | OriginOS ships its own clock and calendar apps, which may handle the intents differently |
| Data Saver detection | Yes | Fix step: yes | Detection is a public API; the fix taps a Settings page, and OriginOS lays that page out differently |
| App notifications off ("messages from one app aren't coming") | Logic only | **Yes** | The fix is an accessibility tap on the app's notification page, which is OriginOS's own screen |
| App stops in the background (battery optimisation) | Logic only | **Yes** | OriginOS has its own background-app manager; stack.md expects an extra accessibility step there |
| Wi-Fi and Internet panels | Yes | Recheck once | Settings panels are standard, OriginOS may style them |
| WhatsApp call by voice | No | **Yes** | Needs WhatsApp signed in and the accessibility steps on a real screen |
| Bharosa as default assistant on the side key | Partly (Voice Assist key) | **Yes** | Whether OriginOS India lets the side key go to a non-Jovi/Gemini assistant is an open question in stack.md |
| AppFunctions exposure to vivo's agent | No | **Yes** (and possibly China builds only) | stack.md section 5 |
| Speed, battery, heat, NPU | No | **Yes** (iQOO 16 at the Final) | Emulator measures the PC; AI Hub gives chip numbers for the model alone |
| Fallback ladder when hot | Yes, with the thermal override below | Recheck on the phone | The override fakes the status the app reads |
| Telugu/Hindi speech recognition accuracy | Yes, on recorded WAV files | Test with elderly speakers on the phone mic | Same model files run on Windows through sherpa-onnx |

## 4. Making faults and heat on purpose (adb, emulator or phone)

`tools/test/faults.ps1` wraps these for Windows PowerShell. None was run in this pass; test each on the emulator first. Run `.\faults.ps1 save` before the first fault and `.\faults.ps1 restore` after, so a borrowed phone goes back the way it came (brightness, font and timeout are written into the phone's own settings and stay after the test).

| Fault | Command | Source |
|---|---|---|
| Data Saver on / off | `adb shell cmd netpolicy set restrict-background true` / `false` | developer.android.com, "Optimize network data usage" |
| Do Not Disturb on / off | `adb shell cmd notification set_dnd priority` / `off` | forum.mudita.com, "How to: Do not disturb with ADB" |
| Font size, brightness, screen timeout | `adb shell settings put system font_scale 0.85`, `... screen_brightness 10`, `... screen_off_timeout 15000` | Standard `settings` keys named in stack.md section 3a |
| Phone hot (for the fallback ladder) | `adb shell cmd thermalservice override-status 3` (3 = severe; 4 = critical; never 5 or 6, which mean emergency and shutdown), then `adb shell cmd thermalservice reset`. The override locks the reported status until reset or a reboot, so other apps see it too | `override-status` and `reset` appear in the thermal service's shell commands in an AOSP-based tree (e Foundation's android_frameworks_base commit fd769f99); availability on OriginOS **not checked** |
| Phone on silent | No ADB command confirmed. Set it in the emulator or phone by hand, or let Bharosa's own debug screen call `AudioManager.setRingerMode` | – |

## 5. Test frameworks

| Tool | Licence (file read) | Windows | Use in Bharosa | Source |
|---|---|---|---|---|
| **Robolectric** | MIT | Yes (runs in Gradle on the JVM) | Fast unit tests with no emulator: recipe matcher, risk gate, keyword table, ladder logic, detection code with shadowed system services | github.com/robolectric/robolectric, LICENSE at 3198f56 (15 Dec 2026), 6.1k stars |
| **Espresso + UI Automator** (AndroidX Test) | Apache-2.0 | Yes | Instrumented tests on the emulator. UI Automator reaches outside the app, so it can check that a Settings page really opened and a switch really changed | github.com/android/android-test; samples in github.com/android/testing-samples (Apache-2.0) |
| **Maestro** | Apache-2.0 | Yes (has a PowerShell installer, `installLocally.ps1`) | End-to-end flows in YAML on emulator or phone; drives the app through the accessibility layer. Template in `tools/test/maestro/` | github.com/mobile-dev-inc/Maestro, LICENSE at 7c7f4bc (14 Dec 2026), 16.7k stars |
| uiautomator2 (Python) | MIT | Yes | Optional: Python scripts that drive the phone, handy for the 20-tasks-back-to-back battery run | github.com/openatx/uiautomator2, 8.6k stars |
| Appium | Apache-2.0 | Yes | Not needed; heavier than Maestro for the same job | github.com/appium/appium |
| **scrcpy** | Apache-2.0 | Yes | Mirror and control the emulator or phone on the PC; the stage mirroring in stack.md | github.com/Genymobile/scrcpy |

## 6. Feeding recorded Telugu and Hindi audio in

Three ways, best first:

1. **Run the same speech model on Windows directly.** sherpa-onnx (already on this branch) runs on Windows with the same IndicConformer files the app will load. Decode a folder of WAV files and score word error on the PC in seconds. This tests the model, not the phone mic.
2. **A debug audio source in the app.** A hidden "play a WAV instead of the mic" switch in a debug build feeds the exact app pipeline (VAD, speech recognition, picker, readout) on the emulator, repeatably. This is ours to write; about 50 lines.
3. **The emulator's mic.** Turn on "Enable Host Microphone Access", then play the WAV into it. On Windows that needs a virtual audio cable app to route playback into the recording device; none was checked in this pass, and it is the least repeatable route.

Then, on the real phone, test with elderly speakers talking into the phone's own mic. No PC route replaces that.

## Not found

- An OriginOS system image, skin or emulator from vivo or anyone else.
- Any public device farm listing the iQOO 16 or any iQOO model.
- A way to emulate the Hexagon NPU on a PC.
