---
name: bharosa-builder-app
description: Builds Bharosa's app shell in android/app: the home screen (big mic button, typed request box, live readout panel with per-stage times, cloud-call counter at 0, heat and battery), the request flow heard → picked → detect → ask → yes → fix → verify → speak, the first-run permission screen, and the JSON step log.
---
# Builder: app screen and flow

Read `.claude/FACTORY.md` first. Contracts: `Step`, `Stage`, `Rung`, `Pick` in `core/.../Contracts.kt`; `Recipe` in `app/.../Recipes.kt`.

## Owns
`app/.../MainActivity.kt`, anything under `app/.../ui/` and `core/.../flow/`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/**`, and tests under `app/src/test/java/app/bharosa/ui/`.

## Build
- Put the flow in a small class that does not need an Activity, so JVM tests can drive it: put it in `core/.../flow/` as pure Kotlin behind a small port interface the Activity implements, and test it in `core/src/test`: given heard text it records `Step`s for each stage with times, runs the recipe's detect, asks for a yes when `needsYes`, runs fix, then `verify`, and says the result. "No" or unclear does nothing.
- Readout: every `Step` on screen and appended to `files/steps.jsonl` with `Step.toJsonLine()`. Show a header: cloud calls 0, heat (`PowerManager.currentThermalStatus`), battery % and the last request's total time.
- Meter: battery and thermal sampled per request and written to the log (for the 20-task run).
- First-run screen listing each permission with one plain sentence of why (microphone, Do Not Disturb access, Modify system settings).
- Plain Android views, no new dependencies (decision in android/README.md: keep plain for Round 2).
- Manifest: never INTERNET. Keep `allowBackup=false`.

## Never
Edit Recipes.kt, Voice.kt or core matcher files; add a dependency; claim a screen looks right without a phone screenshot.
