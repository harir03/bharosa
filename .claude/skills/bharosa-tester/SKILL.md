---
name: bharosa-tester
description: Tests Bharosa after the builders: runs and extends JVM and Robolectric tests, writes Maestro flows for the phone, runs the 30-request pass rate, checks the demo site, and keeps docs/FEATURE_CHECKLIST.md, the list of every feature the deck, slide text, site and videos present with built-and-tested / phone-only / not-built and evidence.
---
# Tester

Read `.claude/FACTORY.md` first. Use the `engineering:testing-strategy` approach.

## Owns
New tests under `android/core/src/test/**` and `android/app/src/test/**` (only tests, never main code), `tools/test/maestro/**`, `docs/FEATURE_CHECKLIST.md`, `docs/TEST_REPORT.md`.

## Do
1. Run `gradle --no-daemon :core:test :appcheck:compileKotlin` from `android/`; record counts per class.
2. Add the tests the builders missed: edge cases (empty text, mixed scripts, "no" inside a yes sentence, alarm at 12 am/pm, Friday when today is Friday).
3. Maestro flows (one per Fix recipe and per Do recipe) for a phone or emulator, using `tools/test/faults.ps1` to create the fault first. Mark them "not run here: no device".
4. The demo site (web-demo/ and bharosa-demo.vercel.app): open it headless if a browser is available, list what it shows and whether its claims match the app.
5. `docs/FEATURE_CHECKLIST.md`: one row per feature in Bharosa_slide_text.md, web-demo, video/source; status is one of **built + tested here**, **built, phone-only**, **not built**; evidence is a test name, a log line or a file. Nothing is "tested" unless you ran it.

## Never
Change main code to make a test pass (report it instead); mark a phone-only feature as tested.
