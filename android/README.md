# Bharosa Android prototype (Round 2)

A small Kotlin app that really works, Fix first. Version 0.1 runs fully on the phone, has **no INTERNET permission**, and uses the no-model rung of the fallback ladder in `../stack.md` (keyword matcher), so every demo path works before any model is added.

## What works in 0.1

| Recipe | Kind | Detect (public API) | Fix |
|---|---|---|---|
| Calls not ringing | Fix | `NotificationManager.getCurrentInterruptionFilter`, `AudioManager.getRingerMode`, ring volume | `setInterruptionFilter(ALL)`, `setRingerMode(NORMAL)`, ring volume to 70% (needs Do Not Disturb access once) |
| WhatsApp messages not coming | Fix | App installed, Do Not Disturb, battery optimisation for that app | Turns off DND, or opens that app's notification page and says which switch to press |
| Internet not working | Fix | Airplane mode, Data Saver, active network | Opens Data Saver or the Internet panel (Android has no public setter) |
| Text too small | Fix | `Settings.System.FONT_SCALE` | Writes 1.3 with "Modify system settings"; falls back to Display settings if the phone refuses |
| Screen too dark | Fix | Brightness, auto mode, screen timeout | Writes brightness 200 and timeout 60 s |
| Torch | Do | | `CameraManager.setTorchMode` |
| Alarm at a time | Do | Time read from the words ("ఉదయం 6", "शाम 7 बजे", "7:30 pm") | `AlarmClock.ACTION_SET_ALARM` |
| Louder | Do | | Ring, media and call volume to 85% |

Every Fix reads the fault first, says why in Telugu, Hindi or English, and waits for a spoken yes (avunu, sare, haan, yes) or a tap on Yes. "No" always wins over "yes". After a fix it checks again and reports whether the check passed.

The step readout on screen (and `files/steps.jsonl`) shows what was heard, which recipe was picked and by which ladder step, each check, each fix, and the time each stage took. Mirror it to a laptop with `scrcpy` for the big screen.

## Build and install

CI builds a debug APK on every push to this folder (Actions tab, artifact `bharosa-debug-apk`), runs the matcher tests, and fails if the APK ever asks for INTERNET.

Locally, with Android Studio or the SDK installed:

```
cd android
./gradlew :core:test :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

First run on a phone: allow the microphone, then the app opens Do Not Disturb access and "Modify system settings" the first time a recipe needs them. Install a Telugu and a Hindi voice in the phone's text-to-speech settings, and a Telugu offline speech pack if the phone offers one.

## Not yet true (say so on stage until tested)

- Speech in uses Android's own recognizer. Bharosa has no internet, but whether the system recognizer runs offline for Telugu depends on the phone. Day 2 swaps in IndicConformer through sherpa-onnx.
- No language model yet. Day 3 adds Qwen3 1.7B through llama.cpp as ladder steps 1 and 2.
- No accessibility service yet, so the WhatsApp notification switch and Data Saver switch are pressed by the person on the page Bharosa opens.
- `FONT_SCALE` writes and brightness range vary by phone. Untested on OriginOS.
- The Telugu and Hindi lines were written by Claude and need a native speaker's read before the video.

## Four-day plan (16 to 20 Dec)

| Day | Build | Proof at the end of the day |
|---|---|---|
| Wed 16 | 0.1 in this PR: 5 Fix and 3 Do recipes, keyword matcher, spoken yes, readout, log, CI APK | CI green, APK installed on a real Android phone, each recipe tried once |
| Thu 17 | Speech in: IndicConformer (Hindi int8, Telugu 600M int8) through sherpa-onnx, model files pushed with `adb push` (too big for the APK). Add 2 Do recipes: calendar reminder, call a saved contact (risky, spoken yes) | Same 10 requests by voice in airplane mode; write down speech time per request |
| Fri 18 | Qwen3 1.7B Q4_0 through llama.cpp (CPU first, NPU if time) returns `{recipe, slots}` JSON from the fixed list; ladder picks model, then keywords; heat check skips the model at SEVERE | 30 written Telugu and Hindi requests: how many the model gets right vs the keyword matcher |
| Sat 19 | Fix what failed. Two or three older relatives try 5 Fix and 5 Do requests, if the team can arrange it. Record the team video | Video recorded, README updated with real numbers |
| Sun 20 | Buffer. Submit repo, video and deck as the portal asks | Submitted |

## Team video plan (one take, about 3 minutes, the real app)

1. **0:00** Each teammate on camera, name and role (15 s).
2. **0:15** The phone on the table: airplane mode on, App info showing Bharosa has no internet permission.
3. **0:35** A teammate breaks the phone on camera: turns on Do Not Disturb and silent. An elder (or teammate) says in Telugu "ఫోన్ మోగట్లేదు". The readout on the laptop mirror shows the checks, Bharosa asks, the person says "అవును", and the re-check passes. Someone calls the phone and it rings.
4. **1:20** Hindi: "व्हाट्सएप के मैसेज नहीं आ रहे" opens WhatsApp's notification page and says which switch to press.
5. **1:50** "అక్షరాలు చిన్నగా ఉన్నాయి" makes the text bigger; "టార్చ్ వెయ్యి" turns on the torch.
6. **2:15** A request it doesn't understand: it says so and shows the big-button list instead of guessing.
7. **2:35** What's next: speech and model numbers measured on the phone, and the AppFunctions path into OriginOS, stated as a plan, not a claim.

Film the phone and the mirrored readout together (laptop beside the phone, one camera), with no cuts, so the judges see that nothing is staged.
