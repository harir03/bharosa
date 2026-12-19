# Review of the open-source picks (oss/scout-1)

Reviewed 16 Dec 2026 on branch `review/oss-scout-1`, which is `oss/scout-1` plus this review's fixes. Nothing here is merged into `main`; Hari merges only after he says so.

## How each pick was checked

- Fetched every submodule at its pinned commit (`git fetch --depth 1 <sha>`) into a scratch folder outside the repo. All 13 commits exist, and on 16 Dec 2026 every one was the current HEAD of its default branch.
- Read the top-level LICENSE and NOTICE at that commit, then searched each tree for other licence files (bundled models, vendored code).
- Listed files over 1 MB and every prebuilt binary (`.so`, `.aar`, `.jar`, model files).
- Read the AndroidManifest permissions of each module we would actually use, and searched for analytics/telemetry SDKs (Firebase, Crashlytics, Sentry and similar).
- Checked the scout's path claims (files and classes it said exist).
- Built llama.cpp (CPU, Linux x86_64) at 451ada1: `llama-completion`, `llama-simple`, `test-grammar-integration`, `test-json-schema-to-grammar` all built; both grammar test suites passed. This proves the pinned commit compiles and its GBNF/JSON-schema grammar engine works. It is **not** an Android build.
- **Not built:** anything for Android. This environment has no Android SDK or NDK, and I did not download them. sherpa-onnx's Android demos also need its prebuilt JNI libraries and model files fetched at build time, which I did not run. The first Android build of sherpa-onnx VadAsr and llama.cpp's `examples/llama.android` has to happen on the team laptop.

## Verdicts

| Pick | Verdict | Why (one line) |
|---|---|---|
| sherpa-onnx (Hear + Speak) | **Keep** | Apache-2.0, no INTERNET in VadAsr/Tts/Kws demos (VadAsr asks only RECORD_AUDIO), `OfflineNemoEncDecCtcModelConfig` exists in the Kotlin API, so IndicConformer CTC packs can load. The IndicConformer packs themselves are community exports, not in this repo; check each pack's licence on its own card |
| android-vad | **Drop** | Redundant: sherpa-onnx already ships Silero VAD. Removed from the tree. (Licences were fine: MIT code, Silero MIT, YAMNet Apache-2.0, WebRTC BSD-3) |
| llama.cpp | **Keep** | MIT, current HEAD, built and grammar tests passed here; Hexagon backend and Qwen3/Qwen3.5 model files present as claimed |
| llama-bro | **Fix** | Apache-2.0 with an honest NOTICE. Use only the `llamabro` and `llamabro-hexagon` modules: `llamabro-hub` and `llamabro-hub-work` declare INTERNET (model downloads) and `llamabro-server` runs an HTTP server, so either would break the no-INTERNET claim. Alpha (2.4.0-alpha, 10 stars), so keep SmolChat as fallback. The Hexagon `.so` files carry Qualcomm SDK code; credit them in the app's notices |
| SmolChat-Android | **Fix** | Apache-2.0 and a sound fallback, but copy only the `smollm` module (no permissions). The `app` module bundles Apple's SF Pro fonts (not licensed for Android apps) and asks for INTERNET; copy nothing from it |
| LiteRT-LM | **Keep** (plan B) | Apache-2.0. Use the published Maven artifact, not the tree: it holds prebuilt Dawn/WebGPU binaries for every OS and about 557 MB of files. Don't init the submodule unless plan B is chosen |
| gallery (Mobile Actions) | **Fix** | Apache-2.0 code and the right pattern (17 `@Tool` functions such as `openWifiSettings`), but the app sends Firebase Analytics and FCM, and `MobileActionsScreen.kt` logs events to Firebase. Copy the tool-declaration idea, not the screen or app files. FunctionGemma weights are under the Gemma Terms (see below) |
| Sentence-Embeddings-Android | **Keep** | Apache-2.0, no permissions in the library. Use the Maven AAR: the `app` module's build downloads models from Hugging Face, and the tokenizer is Rust. Untested: whether its tokenizer and pooling handle multilingual-e5-small (XLM-R tokenizer, needs the `query: ` prefix and mean pooling). Test with 10 Telugu and Hindi phrases before relying on it |
| Shizuku-API | **Fix** | MIT and real, but every user needs the separate Shizuku app started over wireless debugging, again after each reboot. That's not something an elder or a judge with a fresh phone will do, so treat it as an optional power path only. Round 2 Fix recipes should use Settings intents and accessibility |
| Shizuku (app) | **Drop** | Not needed in our tree: it's a separate app users install from its release. Removed from the tree. Its last commit is Jun 2025 (it is still HEAD) |
| droidpilot | **Keep** (lift one file) | MIT. `MobileAccessibilityService.kt` (600 lines) does what's claimed, but it imports its `WebSocketCommandServer`, so strip that line and its calls when lifting. Its accessibility config asks for all event types and screenshots; narrow it to what Bharosa needs, which also helps Play review |
| Mika | **Drop** | Apache-2.0 for its own code, but it ships GPL-2.0 PRoot, an LGPL talloc build, an Alpine root filesystem (GPL/LGPL/MPL packages), and a hand-built `libmikarun.so` committed without a build step. It talks to cloud models by default and is about 199 MB of files. Read it online if needed; removed from the tree |
| Kev | **Drop** (for now) | Apache-2.0 code and weights, but English only, no Android export, below chance on tool routing (When2Call 0.133 on test), and its base training set includes Yelp reviews (Yelp's own dataset agreement) and Amazon Reviews Multi (Amazon licence: "non-commercial research usage only"). About 813 MB of files. Removed from the tree; revisit for the Final only after those dataset terms are checked for a business pitch |

Totals: keep 5, fix 4, drop 4. After this review the tree holds 9 submodules.

## Things that block merging

None of the remaining picks blocks a merge on licence or security grounds, provided the "Fix" lines above are followed when code is actually copied into the app. Two things to know before the merge:

1. **Submodules are references, not code in the app.** Merging adds 9 pinned links. The licence duties start when code is copied or an AAR is added; the notices file says what then goes into the app's about screen.
2. **Don't run `git submodule update --init --recursive` blindly.** llama.cpp and LiteRT-LM are large. Fetch one path at a time, as the picks doc says.

## Model and weights terms (left open by the scout)

- **FunctionGemma 270M:** Gemma Terms of Use, not an open-source licence. Use in an app is allowed, but if we ship the weights we must: pass the Prohibited Use Policy restrictions on to our users in our terms, give recipients a copy of the Gemma Terms, mark modified files, and include the notice "Gemma is provided under and subject to the Gemma Terms of Use found at ai.google.dev/gemma/terms". Google keeps the right to restrict use. Fine-tunes and distilled models count as Gemma derivatives. Workable for a hackathon; a clean Apache-2.0 model (Qwen3) is simpler for a business pitch. Source: ai.google.dev/gemma/terms (stored copy 27 Oct 2026). *(18 Dec)* Hari chose Gemma; the app uses Gemma 4 E2B, which is Apache-2.0 (model card google/gemma-4-E2B), so the Gemma Terms do not apply to it. FunctionGemma is still not used.
- **Gemma 4 E2B (LiteRT-LM plan B):** the Gemma Terms page says Gemma 4 has its own licence, linked there. stack.md says Apache-2.0; I did not re-read Gemma 4's licence page here.
- **Kev training data:** Kev's repo records per-source licences only for its devtools set (CC-BY-4.0, MIT and permissive per-repo rows). For the base recipe's ten classification datasets it records none. Of those, Amazon Reviews Multi is "non-commercial research usage only" (Hugging Face card) and Yelp points to Yelp's dataset agreement (card licence "other"). Whether model weights inherit dataset terms is legally unsettled; for a commercial pitch, treat it as a risk.
- **multilingual-e5-small:** MIT per the scout (not re-checked here).
- **IndicConformer packs:** stack.md says the base model is MIT; the community sherpa-onnx exports it cites are separate Hugging Face repos with their own cards. Check each card before shipping.

## Smaller fixes made in this commit

- Removed submodules: android-vad, Shizuku (app), Mika, Kev. `.gitmodules`, the picks doc and the notices updated to match.
- `docs/OSS_PICKS.md`: Mika's commit date said 17 Dec UTC; it's 16 Dec 2026 16:21 UTC (17 Dec 00:21 in China). Fixed while marking it dropped. Added the module limits for llama-bro, SmolChat and gallery.
- `THIRD_PARTY_NOTICES.md`: added the Gemma notice line for if FunctionGemma ships, and the Qualcomm line for llama-bro's Hexagon libraries.

## Second pass: testing doc, adb fault switches, Maestro flow (scout commit 3579c71)

Reviewed 16 Dec 2026. The scout's commit is cherry-picked onto this branch, followed by my fixes. Nothing here was run: this environment has no adb, no PowerShell and no emulator.

### What each adb command changes on a device

| Fault | Command | What it changes | Undo | Verdict |
|---|---|---|---|---|
| datasaver-on/off | `cmd netpolicy set restrict-background true/false` | Turns on Data Saver for the whole phone: every app loses background data | `datasaver-off` | Keep |
| dnd-on/off | `cmd notification set_dnd priority/off` | Turns Do Not Disturb to "priority only" / off | `dnd-off` | Keep |
| font-small/normal | `settings put system font_scale 0.85/1.0` | Writes the phone's own font size setting; stays after the test | `font-normal`, or `restore` if the phone was not at 1.0 | Keep |
| dim | `settings put system screen_brightness 10` | Writes the brightness setting. **Was a no-op with auto-brightness on**, so I added `screen_brightness_mode 0` first | `restore` (there was no undo before) | Fixed |
| timeout-short | `settings put system screen_off_timeout 15000` | Screen sleeps after 15 s; stays after the test | `restore` (there was no undo before) | Fixed |
| hot | `cmd thermalservice override-status 4` | Locks the thermal status every app sees until reset or reboot. **The doc called 4 "severe"; in Android's constants 4 is critical and 3 is severe** | `cool` | Fixed: `hot` is now 3, `critical` is 4 |
| cool | `cmd thermalservice reset` | Clears the override | | Keep |

Nothing in the script is destructive: no install, uninstall, `pm clear`, file deletion or factory reset. Everything runs as adb's shell user, which only needs USB or wireless debugging turned on; no root and no extra app. The real risk was leaving a borrowed or judge's phone changed, because three settings had no undo. So I added `save` (records font, brightness, brightness mode and timeout to `tools/test/saved-settings.txt`, git-ignored) and `restore` (puts them back and turns off Data Saver, DND and the thermal override), plus a `-Serial` option for when the emulator and a phone are both connected.

Two command sources are thin: the DND values come from a user forum post that shows `priority` and `off` only, and `override-status` from an AOSP-based tree (e Foundation's fork), whose help says it "sets and locks the thermal status". Neither is confirmed on OriginOS.

### Maestro template

Keep. The flow is valid Maestro syntax with a placeholder `appId`. One rule added as a comment: the "Test request" button (plays a WAV instead of the mic) and the tappable "Yes" must exist only in debug builds. In a release build they would let anyone skip the spoken yes before a risky step.

### Testing doc

Keep, with the thermal line corrected and a "save first, restore after" line added. Its main claim, that no PC tool reproduces OriginOS and that speed numbers need the real phone, is sound. I did not re-check its outside facts (device-farm free tiers, the Firebase Test Lab shutdown date, Samsung Remote Test Lab models, vivo's cloud service); treat them as the scout's reading on 16 Dec.
