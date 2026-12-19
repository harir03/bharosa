# Bharosa build factory

Hari asked (17 Dec) for the build to run like a factory: separate workers with their own skills, one reviewer, one tester, and one overseer who looks at all of them.

| Role | Skill file | Owns (may edit) | Branch |
|---|---|---|---|
| Overseer | `skills/bharosa-overseer` | `android/settings.gradle.kts`, `android/*/build.gradle.kts`, `core/.../Contracts.kt`, `.claude/`, merges | `build/prototype-1` |
| Builder: matcher | `skills/bharosa-builder-matcher` | `core/.../Matcher.kt`, `core/.../Ladder.kt`, `core/.../match/**`, `tests/requests.csv`, matcher tests | `worker/matcher` |
| Builder: recipes | `skills/bharosa-builder-recipes` | `app/.../Recipes.kt`, `app/.../recipes/**`, `core/.../fix/**`, recipe tests | `worker/recipes` |
| Builder: app screen | `skills/bharosa-builder-app` | `app/.../MainActivity.kt`, `app/.../ui/**`, `core/.../flow/**`, `AndroidManifest.xml`, `res/**` | `worker/app` |
| Builder: voice | `skills/bharosa-builder-voice` | `app/.../Voice.kt`, `app/.../voice/**`, `tools/models/**` | `worker/voice` |
| Reviewer | `skills/bharosa-reviewer` | `docs/REVIEW_*.md` only (never code) | reads every worker branch |
| Tester | `skills/bharosa-tester` | `android/*/src/test/**` it adds, `tools/test/maestro/**`, `docs/FEATURE_CHECKLIST.md` | `worker/tester` |

Flow: builders work in parallel, each in its own git worktree. The overseer merges their branches into a candidate. The reviewer and the tester check the candidate. Only what both pass is merged into `build/prototype-1`. Nothing is ever merged into `main`; that is Hari's call.

## Rules every worker follows

1. Build and test before every commit, from `android/`: `gradle --no-daemon :core:test :appcheck:compileKotlin` (on a machine with the Android SDK: `./gradlew :core:test :app:testDebugUnitTest :app:assembleDebug :app:lint`). Commit only when green. Small commits, clear messages.
2. The app never asks for `android.permission.INTERNET`, directly or through a dependency. No dependency that pulls in networking, analytics or Firebase.
3. New third-party code only from the keep list in `docs/OSS_REVIEW.md`, at the pinned commit, with its licence noted in `THIRD_PARTY_NOTICES.md`. Nothing GPL. Ask the overseer before adding any dependency.
4. Never claim something works unless a command you ran shows it. Code that only a phone can test is labelled "phone-only, untested" in a comment and in your report.
5. Where an open decision issue (#2 to #12) matters, follow the default that issue proposes and say so in the commit message.
6. Stay inside the files your role owns. If you need a change elsewhere, say so in your report instead of making it.
7. Do not push, merge, open PRs or comment on GitHub; the overseer does that. Do not install anything system-wide.
8. Text the app speaks is in English, Hindi and Telugu. Mark new Hindi and Telugu lines `// needs native check`.

## Why there is no APK from the cloud computer

The cloud computer that runs the factory cannot reach Google's download site (dl.google.com), so neither the Android Gradle plugin nor the Android SDK can be downloaded there, and the SDK licence has to be accepted by Hari anyway. `android/appcheck` compiles the app's Kotlin against Robolectric's `android-all` jar (AOSP, Apache-2.0, Maven Central), which catches type errors. Robolectric itself cannot run here (it needs `androidx.test:monitor`, only on Google's Maven), so: put every decision in pure Kotlin in `android/core` and test it on the JVM here; keep Android calls thin; write Robolectric tests in `app/src/test/java` for the laptop (`./gradlew :app:testDebugUnitTest`) and label them not run here. The APK itself is built on Hari's laptop (steps in `android/README.md`).
