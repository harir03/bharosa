# App UI redesign (18 Dec)

Hari asked for a major UI change "using the UI design skills and pre made components instead of making altogether new ones". This note is the critique of the old screen, what changed, and what is still open.

## What was wrong with the old home screen

| Finding | Severity | Change |
|---|---|---|
| A black monospace block of test numbers (thermal, battery, timings, RAM) sat at the very top; the mic was the fifth thing on the screen | High | Mic, caption and Yes/No come first. The numbers and the step readout moved into a **Details** card at the end (open by default for the demo, remembered when closed; also in the toolbar menu) |
| Yes and No sat under the typing row, away from the question | High | Yes and No sit right under the caption, 104 dp tall, green and red |
| Every label in three languages at once (`తెలుగు · हिंदी · English`) tripled the text | Medium | The chosen language large, English under it smaller (for a helper or a judge); English only when English is chosen. The first-run screen keeps all three, because no language is chosen yet |
| `setBackgroundColor` on buttons removed the ripple, the rounded shape and the pressed and disabled states | Medium | Rounded buttons with a ripple and pressed state (ui/Kit.kt), filled, tonal or outlined, never under 64 dp |
| Colours hard-coded; no dark mode; no Material You | Medium | Theme `Theme.DeviceDefault.DayNight`; colours from the phone's own Material You palette on Android 12+ (system_accent1 / system_neutral), a teal palette below that |
| Ten problem buttons as one long list | Low | A two-column grid of 96 dp tiles |
| "Reset meter" at 12 sp; an emoji in the mic label | Low | 15 sp outlined button inside Details; the mic uses Android's own mic icon |
| Language buttons gave no sign of which was chosen | Low | Segmented choice: the chosen one filled and ticked, with a spoken description |

Kept: big text (caption 26 sp, buttons 19 to 28 sp), every action still asks a yes (only Undo acts without one, as before), the caption is a polite live region so TalkBack reads it, headings are marked as headings.

## Ready-made components, and why not Material Components or Compose

The screen is built only from Android's own widgets: `Toolbar`, `GridLayout`, `ScrollView`, `EditText`, `Button` with `RippleDrawable`, and the platform `DayNight` theme with the system's dynamic colours. Material Components for Android and Jetpack Compose (Material 3) are the usual ready-made kits, but both are served from Google's Maven, which the cloud build here cannot reach (403), and the APK in `/mnt/project-files/bharosa-build/` is built without it. `ui/Kit.kt` uses the same Material 3 colour roles (primary, on-primary, container, surface, outline), so swapping its buttons for `MaterialButton` or Compose `Button` on the laptop build is a one-file change.

## Not checked

- Never seen on a screen: not on an emulator, not on a phone. The laptop session should take screenshots in light and dark mode and with the largest font size.
- Hindi and Telugu words in `ui/UiWords.kt` need a native speaker's check.
- A WCAG contrast check on the phone's dynamic colours: the teal fallback passes (white on teal about 6.6:1, the green Yes about 5.1:1, the red No about 5.6:1), but dynamic palettes differ by wallpaper.
