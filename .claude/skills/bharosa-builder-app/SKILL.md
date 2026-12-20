---
name: bharosa-builder-app
description: Builds Bharosa's app shell in android/app: the Compose home screen (src/compose, ui2) and the older view screen (MainActivity), big mic button, typed request box, live readout panel with per-stage times, a true network-call counter, heat and battery, the request flow heard → picked → detect → ask → yes → fix → verify → speak, the first-run permission screen, and the JSON step log.
---
# Builder: app screen and flow

Read `.claude/FACTORY.md` first. Contracts: `Step`, `Stage`, `Rung`, `Pick` in `core/.../Contracts.kt`; `Recipe` in `app/.../Recipes.kt`.

## Owns
`app/.../MainActivity.kt`, anything under `app/.../ui/`, `app/src/compose/**` (ui2) and `core/.../flow/`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/**`, and tests under `app/src/test/java/app/bharosa/ui/` and `app/src/test/java/app/bharosa/ui2/`.

## Build
- Put the flow in a small class that does not need an Activity, so JVM tests can drive it: put it in `core/.../flow/` as pure Kotlin behind a small port interface the Activity implements, and test it in `core/src/test`: given heard text it records `Step`s for each stage with times, runs the recipe's detect, asks for a yes when `needsYes`, runs fix, then `verify`, and says the result. "No" or unclear does nothing.
- Readout: every `Step` on screen and appended to `files/steps.jsonl` with `Step.toJsonLine()`. Show a header with the real number of cloud calls (the cloud AI is the only network use, FACTORY rule 2), heat (`PowerManager.currentThermalStatus`), battery % and the last request's total time.
- Meter: battery and thermal sampled per request and written to the log (for the 20-task run).
- First-run screen listing each permission with one plain sentence of why (microphone, Do Not Disturb access, Modify system settings).
- New UI is Compose in `app/src/compose/java/app/bharosa/ui2` (versions pinned, FACTORY "Cloud environment"); the older view screen stays for the no-SDK APK. No new dependencies without the overseer.
- Manifest: INTERNET only for the labelled cloud AI (FACTORY rule 2). Keep `allowBackup=false`.
- Test both sides: a JVM test in `core` for each decision, and a Robolectric test in `app/src/test` for intents, extras and API guards (`@Config(sdk = [29])` and `[36]`). Run `:app:lintDebug` before committing.
- Screens: render with `:composecheck:previews` (FACTORY) and look at the frames you changed.

## Never
Edit Recipes.kt, Voice.kt or core matcher files; add a dependency; claim a screen looks right without a phone screenshot.
