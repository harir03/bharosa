# Design QA: the new Compose screens (remake), 20 Dec

Scope: every screen and state in `android/app/src/compose/java/app/bharosa/ui2`, in Telugu, Hindi and
English, at 1.0x and 1.3x text, against look 2 (black page, white ink, faint blueprint grid, Geist Sans
and Geist Mono labels, one white primary button, mic in the middle of the bottom bar) and the needs of
older people. Method: the design-studio skills accessibility-audit, visual-quality-control,
interaction-design and ux-architecture; every frame rendered with `gradle :composecheck:previews`
(desktop Compose + Skia) and looked at; contrast computed from the theme's colours (WCAG formula);
semantics read in code. Renders: `/mnt/project-files/bharosa-remake/ui-previews/` (44 frames and
`00-all-screens.png`).

## Contrast (computed, WCAG 2.2)

| Pair | Ratio | Need |
|---|---|---|
| Text #EDEDED on page #000 | 17.9 | 4.5 |
| Muted #A1A1A1 on page / card #0A0A0A / raised #111 | 8.1 / 7.7 / 7.3 | 4.5 |
| Black on the white primary button | 21.0 | 4.5 |
| Disabled button text (Muted on #111) | 7.3 | (exempt, still passes) |
| Green / Amber / Red text on page | 9.3 / 11.7 / 7.2 | 4.5 |
| Green on the Yes fill, Red on the No fill | 8.4 / 6.6 | 4.5 |
| English helper under No (was 80 % red, 15 sp) | 4.6 -> 5.4 (90 %, 16 sp) | 4.5 |
| Control edge (secondary buttons, language choices, language pill, off switch): was #333 | 1.7 -> 3.7 (#666, `Ink.Edge`) | 3.0 (1.4.11) |
| Card hairline #262626 | 1.4 | decoration only, not a control edge |

All text passes AA. The one failure was 1.4.11: the outline of secondary buttons was the only thing
that showed they were buttons, at 1.7:1. Fixed with `Ink.Edge`; cards keep the faint hairline, so the
look stays quiet.

## Findings and fixes

P1 = an older person gets stuck or misled; P2 = harder than it should be; P3 = polish.

| # | Sev | Where | Finding | Fix |
|---|---|---|---|---|
| 1 | P1 | Setup, permissions, accessibility guide | The picture steps showed "1. 1. Find…": core already numbers them and the panel numbered again | Panel shows the lines as given (`Setup.kt`); test `GuideLabelsTest` |
| 2 | P1 | Setup, permissions while a guide shows | Two buttons both said "Skip" (one skips this permission, one leaves the whole step) | Bottom one now says "Do the rest later" (`SKIP_REST`) |
| 3 | P1 | Setup guide | Bharosa says "tap 'వదిలేయండి'" / "'छोड़ें'" but the button said "వదిలేయ్" / "छोड़ो" | Guide's Again/Skip use PlanWords' labels, the same words it speaks; test added |
| 4 | P1 | Result sheet (scam / AI) | Taps on the dimmed area went through to Home behind it; TalkBack could still walk the screen behind | Scrim takes taps (does nothing, so a sheet is never closed by accident); screen behind is hidden from TalkBack; sheet has a pane title and its verdict is a polite live region |
| 5 | P1 | Home top bar, Hindi + cloud AI at 1.3x | "CLOUD AI · USES INTERNET" squeezed "Bharosa" to nothing | `TopBar` is a small layout: when title and chip don't fit side by side the chip moves under the title |
| 6 | P1 | Setup downloads, a failed item | Label was "!", button said "Download"; no failed look | Red-tinted row, "Try again" with a retry icon; label "Didn't finish" only when there is no note (the note already says it) |
| 7 | P2 | Telugu / Hindi labels (eyebrows, "FIRST" tag, Readout labels, status chips) | Geist Mono has no Telugu/Devanagari: the fallback came out with mono-wide word gaps, and letter spacing split clusters ("మొ ద ట"); 14 sp | `labelStyle()`: Latin keeps mono uppercase; other scripts get Geist Sans 16 sp, no tracking |
| 8 | P2 | Settings | Cloud AI and the two switches sat flat while the rows around were cards; icons out of line by 12 dp | `SwitchRow` is the same card as `RowCard` |
| 9 | P2 | Speaking / reading aloud | Nothing showed that Bharosa was talking or that the mic would stop it | `UiStore.speaking` (set by `Session.tell` and read-aloud, cleared on finish, hush, stop); Home shows a speaker + "Bharosa is speaking" over the line, and under the mic "Tap to stop me and speak" |
| 10 | P2 | What I did, empty | One grey sentence on a black page | Quiet card: history icon, "Nothing yet…", "Press the mic and say it…" |
| 11 | P2 | Trusted people, empty | Only the Add button | Card: "No one yet. Add your son, daughter or a friend you trust." |
| 12 | P2 | Permissions while a guide shows | The guided permission also stayed in the list with its own Show me | Listed once (in the panel) |
| 13 | P2 | Bottom bar at 1.3x, English | "Settings" broke mid-word ("Setting / s") | Tab labels stop growing at 1.15x (icons and screen text still scale) |
| 14 | P2 | Secondary text | bodyMedium 17 sp; "You can also say yes or no" was secondary | Secondary 18 sp (line 26); the say-yes line is body (20 sp); Latin mono labels 13 -> 14 sp (statuses like DONE / 62 % live there) |
| 15 | P2 | TalkBack | Status chip and language pill read their text and their description; avatar initial read; Details / Ways to open had no expanded state; progress lines silent; feed rows, permission and download titles read in pieces | `clearAndSetSemantics` on chip and pill; avatar decorative; expand/collapse actions; `progressSemantics`; merged rows |
| 16 | P3 | Ask, 1.3x | Undo icon centred on a two-line note | Top-aligned |
| 17 | P3 | Guide panel / Show me | Chevron before the button text (not in look 2) | Removed; panel edge uses `Ink.Edge` |
| 18 | P3 | Language menu | Current language only marked for TalkBack | Tick beside it |
| 19 | P3 | Downloads, running with no percent | Label "…" | Empty (the note says what is happening) |

Checked and fine: touch targets (mic 120 dp, tabs 72 dp tall, every button, row, icon action, back and
menu item 64 dp or more); one white primary per screen (Settings and Trusted have none, by design; the
guide's button is the only white one while it shows); headings on titles and sections; focus order top
to bottom, bar last, sheet alone when open; live regions on what was heard, the cause, the done line,
hints and the verdict; nothing says "safe".

## English by default

A fresh install opens in English (Hari, 20 Dec: everything in English). `VoiceHelp.startTag` now
returns the saved choice, else English (it used to follow the phone's language, else Telugu), so the
language step has English ticked and Telugu and Hindi stay one tap away. Followed by `Session`,
`MainActivity`, `Entry.lang`, `MessageReader.lang`, `UiStore.lang`, `LocalLang` and the setup adapter's
first value. Frame 26 shows the fresh install. Test: `VoiceHelpTest.startLanguageIsTheSavedChoiceElseEnglish`.
Note for Hari: a phone set to Hindi or Telugu now also starts in English; say if it should follow
the phone's language instead.

## New preview frames (18-43)

English: home, done, all tasks, what I did, trusted, scam result, ask at 1.3x. Hindi: ask, scam result,
downloads, home with cloud AI at 1.3x, Settings at 1.3x, all tasks at 1.3x. Telugu at 1.3x:
permissions, scam result, trusted. States: What I did empty, trusted empty, download failed,
permissions mid-guide (accessibility, back without the switch on) in Telugu and English, stop while
speaking, reading aloud, Settings whole page (bottom half) in Telugu and English, fresh-install
language step. Tall frames are taller scenes (`Frame_.height`), so a long screen shows whole.

## Still needs a phone

- Real Telugu/Devanagari rendering with the phone's own fonts (previews use Noto via desktop fallback).
- TalkBack walk-through: reading order, the sheet trapping focus, expand/collapse announcements,
  live-region noise while partial words stream in.
- The `speaking` flag against real TTS: a cut-off line does not call back, so it relies on hush/stop and
  the reader's state; check it never sticks on after an error.
- Font scale 1.5x-2x (Android 14+ non-linear scaling) and display size Large.
- Gesture navigation insets, the halo of the mic against the system bar, haptics on press.
- Material 3 1.5 on the phone vs desktop 1.5.12 here: switch and dropdown look.

## Not changed (for Hari)

- The step tag ("STEP 2 OF 5") and sheet tag ("FROM SCREEN") stay English mono labels in every
  language, as in look 2; TalkBack reads them in English too.
- Trusted people rows keep move/remove on their own line (roomy for Telugu relations, but tall).
- New lines in Hindi and Telugu (`TAP_TO_INTERRUPT`, `SPEAKING`, `SKIP_REST`, `NOT_FINISHED`,
  `TRY_AGAIN`, `NO_TRUSTED_YET`) are marked "needs native check".

## After the merge to main (20 Dec, paper look, draft 3 and draft 4)

Rendered all 54 app frames (`gradle :composecheck:previews`) and the 16 over-other-apps frames
(`OverlayCardsTest`) and compared them with `Bharosa_UI_draft_3.png` and `Bharosa_UI_draft_4_overlays.png`.
Renders: `/mnt/project-files/bharosa-remake/ui-previews-main/` and `ui-previews-overlays/`.

| # | Sev | Where | Finding | Fix |
|---|---|---|---|---|
| 20 | P2 | Bottom bar, every tab screen | Icons sat at different heights ("HOME" one line, "ALL / TASKS" two); "SETTINGS" touched the side rule; Latin "HOME" sat at the tab's left edge | Tabs share one height with the icon at the same top (`Mic.kt`); Latin tab labels 13 sp; `CapsText` centres a centred label in its box (`Kit.kt`) |
| 21 | P2 | Setup permissions, a dialog step (calendar, mic...) | "Android will ask; Tap 'Allow'." | "When Android asks, tap 'Allow'." (`PlanWords.kt`); test `dialogStepsReadAsOneSentenceInEnglish` |
| 22 | P2 | Ask at 1.3x (English) | The long capital question pushed No below the fold | Headlines stop growing past 1.15x (`Headline`), like Android 14's scaling of large text |
| 23 | P2 | Setup downloads | Disabled "Continue when done" was a 45 % black fill: read as the live button | Disabled buttons are paper, faint edge, muted words |
| 24 | P3 | Voice step | "USE THIS / VOICE" left-aligned beside a centred "PLAY" | Half-width buttons centre their words, also when wrapped |
| 25 | P3 | Scam result (app) | Reasons began in lower case ("it threatens you...") | First letter capital, as the overlay cards do |
| 26 | P3 | AI-or-not result (app) | "Don't click or reply" under a photo verdict | Photo/recording: "Not sure? Ask someone you trust." (`ScreenWords.NOT_SURE_ONLY`, hi/te need native check) |
| 27 | P3 | Home while Bharosa speaks | "TAP TO STOP ME AND / SPEAK" wrapped left-aligned | Centred |

Overlay cards match draft 4 (caption box, Again/Skip/Stop, numbered tour, scam/AI/send/reply sheets,
floating mic); Close and every button have 48 dp hit areas. Left as is: in Hindi and Telugu the
trusted person's Latin name in a mono button keeps mono spacing beside the Indic words (P3).
