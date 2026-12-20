# Recording the Round 2 demo video

For the laptop (or Hari's phone) on 19 and 20 Dec. The Round 2 demo-video link is due on the portal with the other four by **20 Dec, 23:59 IST** (our own target is 8 PM). Nothing here has been run yet: the cloud computer has no emulator or phone.

## 1. Set up once

1. Use the newest commit on `build/prototype-1` (see `git log -1`). Either build with Gradle on the laptop (`android/README.md`), which includes the Gemma engine, or install the cloud-built APK from the project files (`bharosa-build/bharosa-debug.apk`, 20 Dec, which carries LiteRT-LM's C library for arm64 phones and runs Gemma once the model file is picked, not yet run on a phone; `bharosa-build/bharosa-debug-lite.apk` is keywords only).
2. Use an Android 16 emulator (API 36, Google APIs image) or a real phone with USB debugging on, then:
   ```
   adb install -r bharosa-debug.apk
   adb shell pm grant app.bharosa android.permission.RECORD_AUDIO
   adb shell pm grant app.bharosa android.permission.READ_CALENDAR
   adb shell cmd notification allow_dnd app.bharosa
   adb shell appops set app.bharosa WRITE_SETTINGS allow
   ```
3. Guided mode and the switch presses need Bharosa's accessibility service. On a phone, turn it on in Settings > Accessibility (a sideloaded app first needs App info > three dots > Allow restricted settings). On the emulator, adb can turn it on, but the first command **replaces** any other enabled services:
   ```
   adb shell settings put secure enabled_accessibility_services app.bharosa/app.bharosa.access.BharosaAccess
   adb shell settings put secure accessibility_enabled 1
   ```
4. Voice on the emulator: in Extended controls > Microphone, turn on "Virtual microphone uses host audio input" (off by default, and then Bharosa hears nothing), and allow the emulator in Windows' microphone privacy settings. Use a Google Play or Google APIs image, which has speech recognition. The "Voice check" line in the Details card says what will work.
5. For the Gemma model, either open the menu, Gemma model, get the file in the browser and pick it (Gradle build or the cloud APK), or push it as `android/README.md` says. Without it, the status line reads "keyword matcher (no model loaded)", and that is fine to show.
6. Run `.\tools\test\faults.ps1 save` before the first fault and `.\tools\test\faults.ps1 restore` at the end.
7. The cloud AI is on by default (it answers when no Gemma file is on the phone, over the internet, labelled as cloud AI). For the offline shots, turn it off in Settings first (shot 1).

## 2. Shot list (about 3 minutes)

Record with `scrcpy --record demo.mp4` (mirrors to the laptop too), or `adb shell screenrecord --time-limit 180 /sdcard/demo.mp4` and then `adb pull /sdcard/demo.mp4`. Typed requests are more reliable than voice on an emulator: Maestro and the emulator keyboard can type English and Roman Hindi only, so say the Telugu lines on a real phone.

| # | Show | Set up | Say or type | Proves (Round 2 scoring) |
|---|---|---|---|---|
| 1 | Settings, the "Cloud AI (uses internet)" switch turned off, then Home | Turn the switch off on camera, then airplane mode on (`adb shell cmd connectivity airplane-mode enable`) and Wi-Fi off | none | the app's internet permission is only for that labelled cloud AI (App info lists it), and it is off: everything after this runs on the phone. Don't show "Bharosa network calls: 0" with the cloud on: it is only true with the switch off |
| 2 | Calls silent, fixed after a yes | `faults.ps1 dnd-on` | "calls are not ringing", then Yes | Fix, yes before acting |
| 3 | Undo | right after 2 | tap Undo | every change can be undone |
| 4 | Text too small, fixed | `faults.ps1 font-small` | "letters are too small", then Yes | Fix through settings writes |
| 5 | Data Saver, guided mode | airplane mode off, `faults.ps1 datasaver-on`, accessibility service on | "internet is not working", then Yes | the yellow ring and arrow on the switch, the spoken step, then "Done" and the check |
| 6 | One sentence, two tasks | none | "remind me to take my BP tablet at 8 every night and add my eye doctor on Friday" | Do, compound request, "What time on Friday?" only if the time is missing |
| 7 | A No is respected | `faults.ps1 dnd-on` | "calls are not ringing", then No | nothing changes without a yes |
| 8 | Hot phone skips the model | `faults.ps1 hot`, then `faults.ps1 cool` | any request | fallback ladder (readout shows the keyword rung) |
| 9 | Dark mode | system dark theme on | none | the new look follows the phone |
| 10 | A task in another app, step by step | accessibility service on, YouTube installed | "open YouTube and search bhajans", then Do it on each step | the bar, the ring on the button, a yes before every tap; works without the model |

Keep each take short and leave the step readout in view, so judges can read each step and its time in milliseconds.

## 3. Not checked

- The slow-network check (2G-only) on an emulator: `adb emu network speed gsm` slows the emulator's link, but whether Android's bandwidth estimate drops with it is not known. Leave it out of the video unless it works on the day.
- The accessibility-service adb lines on a real phone: OriginOS may refuse them or turn the service off again. Use Settings there.
- `screenrecord` caps a recording at 3 minutes. scrcpy has no such cap.
