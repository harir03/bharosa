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
| Design QA | `skills/bharosa-design-qa` | `docs/DESIGN_QA_*.md` only (never code) | reads the candidate |

Flow: builders work in parallel, each in its own clone or worktree. The overseer merges their branches into a candidate. The reviewer, the tester and design QA check the candidate. Only what passes is merged. Nothing is ever merged into `main`; that is Hari's call.

**The remake (since 20 Dec):** the live branch is `build/remake` (not `build/prototype-1`). Workers branch off it as `remake/<role>` (for example `remake/sfix`, `remake/stest`). Other sessions push to `build/remake` too, so the overseer runs `git fetch origin build/remake` and merges before every push, and never force-pushes.

**Loading a skill:** a worker reads `.claude/skills/<name>/SKILL.md` from its own clone of `build/remake`. The Skill tool may serve an older copy from another branch.

## Rules every worker follows

1. Build and test before every commit, from `android/`: `./gradlew --no-daemon :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` (with `--max-workers=2` when other workers build on the same machine). Commit only when green. `:app:lintDebug` must report 0 errors. Small commits, clear messages. No SDK? See "Cloud environment" below for the fallback checks.
2. Network: the app's only network use is the cloud AI that Hari chose on 20 Dec ("Add cloud, labelled"; see the comment at the top of `app/src/main/AndroidManifest.xml`). It is labelled on screen, can be turned off, and never runs for the scam check. Any new code that sends anything off the phone is a blocking review finding unless it goes through that labelled path. No analytics, no Firebase, no other networking dependency. Counters and claims shown to the person ("network calls", "nothing leaves the phone") must be true with the cloud on.
3. New third-party code only from the keep list in `docs/OSS_REVIEW.md`, at the pinned commit, with its licence noted in `THIRD_PARTY_NOTICES.md`. Nothing GPL. Ask the overseer before adding any dependency.
4. Never claim something works unless a command you ran shows it. Code that only a phone can test is labelled "phone-only, untested" in a comment and in your report.
5. Where an open decision issue (#2 to #12) matters, follow the default that issue proposes and say so in the commit message.
6. Stay inside the files your role owns. If you need a change elsewhere, say so in your report instead of making it.
7. Do not push, merge, open PRs or comment on GitHub; the overseer does that. Do not install anything system-wide.
8. Text the app speaks is in English, Hindi and Telugu. Mark new Hindi and Telugu lines `// needs native check`.

## Cloud environment (since 20 Dec)

Cloud sessions run on Hari's personal environment **bharosa**. It allows `dl.google.com` (Android SDK and Google's Maven) and `gcp.mirrors.maven.org` (Maven Central redirects Robolectric's jars there). Its setup script installs the SDK at `/opt/android-sdk` and writes the git-ignored `android/local.properties`. If neither exists, `export ANDROID_HOME=/home/user/android-sdk` or `/opt/android-sdk`.

What can be checked in the cloud:
- `:core:test` (JVM), including `RequestsCsvTest`, the request pass rate (181 rows in `tests/requests.csv`).
- `:app:testDebugUnitTest` (Robolectric, SDK 36). UI tests turn cloud AI off in setup (`CloudEngine.setEnabled(app, false)`); no test may use the internet.
- `:app:lintDebug` and `:app:assembleDebug`. Inspect the APK with `$ANDROID_HOME/build-tools/36.0.0/aapt2 dump badging|xmltree` and `$ANDROID_HOME/cmdline-tools/latest/bin/apkanalyzer`.
- Screens: `env -u ANDROID_HOME ./gradlew :composecheck:previews` renders every ui2 screen to `android/composecheck/build/previews/*.png` (desktop Compose and Skia; with no SDK the build includes `:composecheck` and `:appcheck`).

What cannot: there is no KVM, so no emulator, no Maestro run and no real phone. Anything that needs one is labelled "phone-only, untested".

Versions are pinned to compileSdk 36 and AGP 8.10.1. Compose UI 1.12+, material3 1.5+, lifecycle 2.11+, navigation 2.10+ and core 1.19+ need compileSdk 37 and AGP 9.1, and `checkDebugAarMetadata` fails on them. Don't bump one without the others.
