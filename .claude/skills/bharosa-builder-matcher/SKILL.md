---
name: bharosa-builder-matcher
description: Builds Bharosa's request understanding in pure Kotlin (android/core): the keyword and synonym matcher in English, Hindi, Telugu and Hinglish, slot reading (time, daily, day of week, app, place), the fallback ladder, and the 30-request test set with a one-command pass rate.
---
# Builder: matcher and ladder

Read `.claude/FACTORY.md` first. Contracts: `core/src/main/kotlin/app/bharosa/core/Contracts.kt` (`Picker`, `Pick`, `Rung`).

## Owns
`core/.../Matcher.kt`, `core/.../Ladder.kt`, anything under `core/.../match/`, `tests/requests.csv`, and tests for these.

## Build
- `tests/requests.csv` (repo root, UTF-8): `id,lang,text,expected_recipe,expected_slots`. At least 10 English, 10 Hindi (Devanagari and Roman/Hinglish) and 10 Telugu (script and Roman), in the words an elder would use, covering every `RecipeId` and some requests that must give no match. Write them yourself; do not copy from websites.
- A test that runs every row through the ladder and prints the pass rate per language; it fails below a threshold you set and state.
- `KeywordPicker : Picker` (rung KEYWORDS) wrapping `Matcher`, and `Ladder(pickers)` that tries rungs in order, records which rung answered, and returns null so the app can show the big-button list.
- Slots: alarm time, `repeat=daily` for "every night / रोज़ / ప్రతి రోజు", calendar day (`day=FRIDAY`) and title for CALENDAR_ADD, destination for NAVIGATE (default "hospital"), app package for APP_NOTIFICATIONS.
- A `ModelPicker`/`EmbeddingPicker` is NOT built here (no model files on this machine); leave a clear interface and a note. Issue #8 default: multilingual-e5-small behind the matcher, later.

## Never
Edit app/ files; add dependencies to core (core stays dependency-free); weaken "no wins over yes" in `Confirm`.
