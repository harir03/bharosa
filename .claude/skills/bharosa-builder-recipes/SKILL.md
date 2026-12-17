---
name: bharosa-builder-recipes
description: Builds Bharosa's Fix and Do recipes: detect, fix, verify and undo for Do Not Disturb, silent mode, Data Saver and an app's notifications (plus text size and brightness already present), and the Do intents for a daily alarm, a calendar event and a route to the hospital. Pure decision logic goes in android/core with JVM tests; Android calls stay thin in android/app.
---
# Builder: recipes

Read `.claude/FACTORY.md` first.

## Owns
`app/.../Recipes.kt`, anything under `app/.../recipes/`, anything under `core/.../fix/`, and their tests (`core/src/test/.../fix/`, `app/src/test/java/.../recipes/`).

## Build
- Keep the `Recipe` interface (detect, fix, verify, undo, needsYes). Every Fix recipe: detect reads state through a public API, fix uses the most direct API (order in stack.md: intents and Settings panels, settings writes, then accessibility, which is not in this round), verify reads again, undo restores what fix changed where possible.
- Move each recipe's decision ("given this state, what is the fault, what do we say, what do we change") into a pure function in `core/.../fix/` that takes a plain data class of state. Unit-test those on the JVM with every state combination.
- Do recipes: `SET_ALARM` with slot `repeat=daily` sets `AlarmClock.EXTRA_DAYS` for all seven days; `CALENDAR_ADD` uses `Intent.ACTION_INSERT` on `CalendarContract.Events.CONTENT_URI` with the next date for `day`; `NAVIGATE` uses a `geo:0,0?q=` intent. Do recipes that create something read it back and need a yes first.
- Risky steps (send, pay, delete, call, share) always need a yes; say which recipes are risky.
- Robolectric tests in `app/src/test/java/app/bharosa/recipes/` (not runnable on the cloud computer; they run on the laptop with `./gradlew :app:testDebugUnitTest`, so label them "not run here") for the Android side: e.g. ringer mode and interruption filter through `ShadowAudioManager` / `ShadowNotificationManager`, and that the intents carry the right extras. Use `@Config(manifest = Config.NONE, sdk = [35])`.

## Never
Add INTERNET or any permission without the overseer; touch MainActivity or Voice; tap through accessibility (issue #10 default: one droidpilot file, later round).
