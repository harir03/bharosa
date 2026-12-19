# tools/test

- `faults.ps1`: switches common faults on and off over adb (Data Saver, DND, font size, brightness, screen timeout, thermal override). Run `save` first and `restore` after. Not run yet.
- `maestro/`: one Maestro flow per Fix and Do recipe, plus the slide-9 compound request, a "no" refusal, an unclear request, and spoken and button undo. **None has run: the cloud computer has no Android SDK, emulator or phone.** Written by the tester on 17 Dec 2026 against candidate/1; updated for 01b4722 (header "Bharosa network calls: 0", spoken undo asks a yes) and for the new home screen on 19 Dec (English labels after tapping English; the numbers line is in the Details card, so flows scroll to it). Guided mode changes some captions when the accessibility service is on; the flows assume it is off.

See docs/TESTING_TOOLS.md for what each tool can and can't tell you, and which recipes need a real vivo or iQOO phone.

## Running the Maestro flows (laptop, with a phone or emulator)

1. Build and install the debug APK (steps in `android/README.md`), app id `app.bharosa`.
2. Install Maestro (https://maestro.mobile.dev) and check `adb devices` shows one device.
3. Grant once, so the fixes can run instead of opening permission pages:
   ```
   adb shell pm grant app.bharosa android.permission.RECORD_AUDIO
   adb shell cmd notification allow_dnd app.bharosa
   adb shell appops set app.bharosa WRITE_SETTINGS allow
   ```
4. For each flow: run the "Before" lines in its header (usually `.\tools\test\faults.ps1 save` and one fault), then
   `maestro test tools/test/maestro/<flow>.yaml`, then the "Check, before restore" lines, then `.\tools\test\faults.ps1 restore`.
   Run one flow at a time: the faults are global settings.

| Flow | Recipe | Fault set up by | Notes |
|---|---|---|---|
| fix_calls_dnd | CALLS_SILENT | `faults.ps1 dnd-on` | |
| fix_calls_silent_mode | CALLS_SILENT | by hand (ringer to silent) | faults.ps1 has no ringer switch |
| fix_data_saver | DATA_SAVER | `faults.ps1 datasaver-on` | opens the page; the person flips the switch |
| fix_whatsapp_notifications | APP_NOTIFICATIONS | by hand (WhatsApp notifications off) | needs WhatsApp; an emulator usually has none |
| fix_text_too_small | TEXT_TOO_SMALL | `faults.ps1 font-small` | |
| fix_screen_dim | SCREEN_DIM | `faults.ps1 dim` | |
| do_daily_alarm | SET_ALARM | none | needs a clock app |
| do_calendar_friday | CALENDAR_ADD | none | needs a calendar app; Friday on a Friday = next week |
| do_route_hospital | NAVIGATE | none | needs a maps app |
| do_torch | TORCH_ON | none | emulator: "This phone has no torch." |
| do_volume | VOLUME_UP | volume down by hand | |
| compound_slide9 | SET_ALARM + CALENDAR_ADD | none | the app runs the Ladder with every request since 01b4722; not yet run |
| refusal_no | CALLS_SILENT, answered No | `faults.ps1 dnd-on` | DND must still be on afterwards |
| unclear_request | none (big-button list) | none | spoken "hmm" answer is a manual check |
| undo_spoken | CALLS_SILENT, then typed "undo" twice | `faults.ps1 dnd-on` | first undo answered No (DND stays off), second Yes (DND back on) |
| undo_button | CALLS_SILENT, then the Undo button | `faults.ps1 dnd-on` | one tap, no question; DND back on afterwards |

## Known limits of these flows

- **Typing only ASCII.** Maestro's `inputText` cannot type Telugu or Devanagari on Android, so the flows type English or Roman Hindi/Telugu. Telugu-script and spoken requests (the stage demo) are a manual check with the microphone.
- **The Yes button stands in for the spoken yes.** The flows tap "అవును · हाँ · Yes"; the spoken yes and an unclear spoken answer need the microphone.
- **No stable ids yet.** The flows find views by their text: the request box by its hint "Or type what's wrong", the buttons "Go", "English", "అవును · हाँ · Yes", "వద్దు · नहीं · No", and the caption by the exact line Bharosa says. The app should add resource ids or contentDescriptions for: the request box, Go, Speak, Yes, No, the caption, the step readout and the header. Until then a wording change breaks a flow.
- `MaestroFlowTextTest` (android/core, runs on the JVM) checks that every typed request picks the flow's recipe and that every caption a flow waits for is a line the code can say, so wording drift is caught without a phone.
