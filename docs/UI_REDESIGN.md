# App UI redesign

## Paper (20 Dec)

Hari approved "draft 3" (`/mnt/project-files/bharosa-remake/Bharosa_UI_draft_3.png`): the Compose UI (`app/src/compose/.../ui2`) now uses the new website's paper look instead of black "look 2". Only the look changed; features, flows, words, TalkBack labels and tests are the same.

- Paper #f1efe9 with a faint dot every 18 dp and two ruled side lines; ink #121211; rules rgba(18,18,17,.16). Bharosa blue #1d55e0 fills only the mic and a screen's one main action (Ask Ravi, Download everything, Open the setting, Done); setup's Next and Start are ink, as the draft. Small blue marks: "[01]" numbers, "+" box corners, the tab you are on, the chosen voice, READY. Green #1f7a3a is Yes, red #c4321f No and scams, amber #8a5a00 a warning.
- Type: Inter Tight ExtraBold capitals for headlines (Latin only; Telugu and Hindi stay in the phone's font, bold, with 1.4 line height so their marks are not cut), Inter for words, JetBrains Mono capitals for labels, button words and tab names. Capitals are drawn only: TalkBack reads the words as written.
- Kit: header with the blue tick mark and a right-hand cell behind a rule (ink while listening), a tick-mark ruler under it; ruled rows with a square arrow cell; square buttons with an arrow cell; boxes with blue "+" corners; segmented choices (language in Settings, speaking speed) with the chosen cell ink; verdict boxes outlined in red or amber with a capital headline; a stat strip (asked, changed, no change) on What I did; bottom bar Home, All tasks | blue round mic (ink with a paper square while listening) | What I did, Settings.
- Outside the screen: light paper theme with dark status and navigation icons (`res/values/paper.xml`); the pointer overlay draws a blue dashed box with "+" corners, an ink pointer with a white edge and a paper caption box with a blue mono label (reduced motion as before); assistant sheet, widget and floating mic are paper and blue.
- Contrast on paper: ink 16.3:1, muted #4d4a44 7.7:1, labels #6b675f 4.9:1 (the website's #8a857b is 3.2:1 and is not used for text), blue 5.3:1, red 4.8:1, green 4.7:1, amber 5.2:1; white on blue 6.1:1, on green 5.4:1; control edges are ink.
- Fonts: static instances of Google Fonts' variable Inter Tight, Inter and JetBrains Mono (OFL-1.1), see THIRD_PARTY_NOTICES.md; Geist removed. Previews: `/mnt/project-files/bharosa-remake/ui-previews-paper/`.

Not like the draft: the status words keep their tones (Waiting for yes and Cloud AI are amber, not blue); tab names are mono capitals at 14 sp and do not grow with the phone's text size (a tab is 68 dp, "SETTINGS" 67 dp); the header's right cell is empty on Tasks, What I did and Settings (no "TODAY"); voices keep both Play and Use this voice; the pointer overlay, sheet and widget are not in the previews (phone only).

## Bold dark (20 Dec)

Hari picked "bold dark" for the app (and a dark launch page for the site). Changed in `ui/Kit.kt`, `MainActivity.buildHome`, `res/values` and the launcher icon; the first-run and language screens take the new look through `Kit`.

- Night #07080d behind every screen with a soft cyan glow at the top and a violet one low down (`NightGlow`, replaces the blueprint grid).
- One accent, electric cyan #5be1ff (dark ink on it, about 12:1). Cards are raised #12151e with a hairline edge and 24 dp corners; buttons have 20 dp corners.
- The mic is a 216 dp cyan-to-violet orb at the top of the home screen, with two glow rings that breathe slowly (2.4 s). The caption sits under it as a speech bubble labelled BHAROSA, then Yes and No, typing, and the tiles.
- Problem tiles carry a small dot: cyan for a fix to the phone, violet for an everyday task. The words still say what each does.
- Step readout in mint on black; launcher icon is the mic on the same orb.
- Kept: every size rule (text 20 sp and up, buttons 64 dp and up, Yes and No 104 dp green and red), TalkBack labels, the order of Yes and No under the caption.

Not checked: never seen on a screen (no emulator or SDK on the cloud box). Checked only by `:appcheck:compileKotlin` and `:core:test`.

## Blueprint redesign (18 Dec)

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
