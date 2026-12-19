# Open-source picks for Bharosa (scout pass 1)

Written 16 Dec 2026 on branch `oss/scout-1`. **Reviewed the same day: see `docs/OSS_REVIEW.md` for the keep, fix or drop verdict on each pick.** Four picks were dropped and removed from `third_party/` (android-vad, the Shizuku app, Mika, Kev); their rows stay below, marked dropped, for the record. Every pick below is a git submodule under `third_party/`, pinned to the commit listed, so each upstream LICENSE file stays intact in its own repo. Nothing here is wired into an app yet (there is no app module on `main`). A reviewer checks this branch before anything merges.

How each pick was checked: licence read from the LICENSE file at the pinned commit (not the GitHub badge); stars and last push from the GitHub search API on 16 Dec 2026; Android fit from the repo's own README and source tree. **Not tested**: none of these was built or run on a phone in this pass.

Fetch them with:

```
git submodule update --init --depth 1 third_party/hear/sherpa-onnx   # or any one path
```

Fetch only what you need. llama.cpp and LiteRT-LM are large.

## Top picks per layer

| Layer | Pick | Licence (file read) | Pinned commit | Stars / last push | What it gives Bharosa |
|---|---|---|---|---|---|
| Hear + Speak | `third_party/hear/sherpa-onnx` (k2-fsa/sherpa-onnx) | Apache-2.0 | 543a4ad (16 Dec 2026) | 16.7k / 16 Dec 2026 | Kotlin API and ready Android demos: `android/SherpaOnnxVadAsr` (Silero VAD + offline ASR, the exact IndicConformer path in stack.md), `SherpaOnnxTts` and `SherpaOnnxTtsEngine` (Piper/VITS voices, can replace the system TTS), `SherpaOnnxKws` (keyword spotting). Use the prebuilt AAR from its releases; the submodule is the reference source |
| Hear (VAD only), **dropped in review** | `third_party/hear/android-vad` (removed) (gkonovalov/android-vad) | MIT | 1b006d0 (15 Jul 2025) | 512 / Jul 2025 | Small Kotlin library for Silero, WebRTC and Yamnet VAD. Use only if we want VAD separate from sherpa-onnx |
| Understand (engine) | `third_party/understand/llama.cpp` (ggml-org/llama.cpp) | MIT | 451ada1 (16 Dec 2026) | 139k / 16 Dec 2026 | GGUF engine with the Hexagon NPU backend (`ggml/include/ggml-hexagon.h`) and Qwen3/Qwen3.5 support (`src/models/qwen3.cpp`, `qwen35.cpp`); GBNF grammars force the `{recipe, slots}` JSON |
| Understand (Kotlin SDK) | `third_party/understand/llama-bro` (whyisitworking/llama-bro) | Apache-2.0 (+ NOTICE listing llama.cpp, MIT) | 5070496 (15 Dec 2026) | 10 / 15 Dec 2026 | Kotlin SDK over llama.cpp on Maven Central (`io.github.whyisitworking:llamabro:2.4.0-alpha`): Hexagon NPU module, grammar-constrained output into a Kotlin data class, tool calls with approval, on-device embeddings. Saves writing our own JNI. **Use only the `llamabro` and `llamabro-hexagon` modules**: `llamabro-hub`, `llamabro-hub-work` declare INTERNET and `llamabro-server` runs an HTTP server. **Risk:** 10 stars and an alpha version, so keep SmolChat as the fallback |
| Understand (fallback SDK) | `third_party/understand/SmolChat-Android` (shubham0204/SmolChat-Android) | Apache-2.0 | 76b947b (15 Dec 2026) | 939 / 15 Dec 2026 | Mature Kotlin + JNI wrapper for any GGUF on Android. Copy its `smollm` module if llama-bro fails. Copy nothing from its `app` module: it bundles Apple's SF Pro fonts and asks for INTERNET |
| Understand (engine, Gemma; plan A from 18 Dec) | `third_party/understand/LiteRT-LM` (google-ai-edge/LiteRT-LM) | Apache-2.0 | e03e442 (15 Dec 2026) | 7.1k / 16 Dec 2026 | Google's runtime for Gemma 4 E2B on GPU/NPU. On 18 Dec Hari chose Gemma over Qwen, so this is the engine the app uses (`android/app/.../model/GemmaEngine.kt`); llama.cpp is no longer planned for the model |
| Understand (recipe-as-tool pattern) | `third_party/understand/gallery` (google-ai-edge/gallery) | Apache-2.0 | a6fe779 (15 Dec 2026) | 25.8k / 16 Dec 2026 | Its "Mobile Actions" task (`Android/src/app/src/main/java/com/google/ai/edge/gallery/customtasks/mobileactions/`) declares phone actions as Kotlin `@Tool` functions (flashlight, Wi-Fi settings, calendar event, map, contact) and runs them from a 270M FunctionGemma model. This is the closest open code to Bharosa's "model picks one recipe and fills slots". The gallery app sends Firebase Analytics and FCM (`MobileActionsScreen.kt` logs events), so copy the pattern, not its screen or app files |
| Understand (no-LLM picker) | `third_party/understand/Sentence-Embeddings-Android` (shubham0204/Sentence-Embeddings-Android) | Apache-2.0 | 3945171 (28 Sep 2025) | 76 / Sep 2025 | ONNX sentence embeddings in Kotlin. Embed 5 to 10 example phrases per recipe once, then pick the nearest recipe for each transcript. Ships English models only; we'd add multilingual-e5-small (see models table) |
| Do (Fix without accessibility) | `third_party/do/Shizuku-API` (RikkaApps/Shizuku-API); the Shizuku app submodule was **dropped in review** (users install the app from its release) | MIT (API), Apache-2.0 (app) | 5ab1d6f (19 Nov 2026), b844bc4 (18 Jun 2025) | 36.9k (app) / Jun 2025 | Lets the app run shell-level system calls (the same rights as adb) at runtime. Several Fix recipes that stack.md routes through accessibility could become direct calls, for example Data Saver and battery-optimisation exemptions. Which `cmd` calls work on OriginOS is **not verified**. Needs the Shizuku app started once over wireless debugging |
| Do (accessibility executor) | `third_party/do/droidpilot` (youichi-uda/droidpilot) | MIT | 73e5b3f (6 Jun 2026) | 13 / Jun 2026 | One small `MobileAccessibilityService.kt` that reads the UI tree, finds elements by text/id and taps. Lift that file for the "tap the switch, then check the screen" steps; drop its WebSocket/MCP server |
| Do (reference agent), **dropped in review** | `third_party/do/Mika` (removed) (wangzan101/Mika) | Apache-2.0 (+ NOTICE) | 6e815e1 (16 Dec 2026 16:21 UTC) | 11.5k / 16 Dec 2026 | Full Android agent (no root) that operates apps on a hidden background screen and is the default digital assistant on long-press. Too big to vendor; read it for the default-assistant role, background virtual display and screen-check code. It sends prompts to a cloud model by default, which Bharosa must not do |
| Understand (research, Final), **dropped from the tree in review** | `third_party/research/kev` (removed) (jaredpalmer/kev) | Apache-2.0 | 3293aa8 (13 Dec 2026) | 10.8k / 13 Dec 2026 | Decision models that return probabilities, not text. Verdict below |

Tools used, not vendored: Genymobile/scrcpy (Apache-2.0, 158k stars) on the team laptop for screen mirroring.

## Reference apps added 17 Dec (patterns only, not vendored)

fundotinc/joyride (MIT, 2713c00), colonelpanic8/freefall (MIT, 605366c) and StarLight1212/open-skydive-mobile (MIT, 8f88bfc) are read for how they build the accessibility service, the overlay, the confirm step and the assistant entry point. kisara115522/Skydive-Mobile (MIT, 2a81232) is dropped: it controls a Mac. All four use the internet (OpenAI Skydive, a Codex gateway, or a Mac link), so none is added to `third_party/`. For the accessibility executor, open-skydive's `Pilot.java` is a closer fit than droidpilot, because it already confirms before acting and checks that the screen hasn't changed; the default on issue #10 would move to it, which is Hari's call. Details: [`docs/REFERENCES.md`](REFERENCES.md).

## Kev (the "no text output" model) verdict

Read from the repo's README and `docs/model-cards/kev-0.8b.md` at 3293aa8.

- **What it is:** Kev-0.8B is a LoRA adapter (rank 16, 11.3M parameters) plus a small "pointer head" on Qwen3.5-0.8B-Base. It reads a text and a list of options and returns a calibrated probability for each option in one prefill pass, with no generated text. Types: yes/no, multiple choice, rating. Licence Apache-2.0 for adapter, head and base.
- **Fit:** the shape is right for two jobs. Recipe picker = one multiple-choice question over the 20 recipes; risk gate = one yes/no ("did the user say yes?"). Probabilities give a clean "not sure, ask again" threshold.
- **Blocker 1, language:** the card lists English only and names "languages other than English" as out of scope. Hindi, Telugu and Hinglish transcripts would need fine-tuning, and how well that works is **unknown**.
- **Blocker 2, Android:** it ships as Python (PyTorch on CUDA, MLX on Mac). There is no GGUF, ONNX or LiteRT export. llama.cpp does support the Qwen3.5 base (`src/models/qwen35.cpp`), so a port is possible: merge the adapter, convert to GGUF, run each option as a branch off the shared prompt, read the hidden states and apply the two head projections in Kotlin. It also needs Kev's block-causal mask (options can't see each other). That is custom C++/Kotlin work, roughly a few days, and **untested**.
- **Accuracy at this size:** 0.697 on its locked "new sources" test; 0.586 on 14 held-out public datasets. The card says Kev-0.8B is below chance on tool-call routing (When2Call).
- **Fine-tuning:** the repo has a training loop (`kev/train.py`) and a coding-agent skill that runs it on Modal (paid GPU). We'd need a few hundred labelled transcripts per recipe set, in all three languages.
- **Training data:** the card lists 13 public datasets (banking77, BoolQ, AG News, MultiNLI, SST-5, Yelp reviews, TREC, DBpedia-14, Amazon reviews, IMDB, CommitPackFT, Aegis 2.0, CFPB complaints). Some of these have their own terms; each dataset's licence was **not checked** in this pass. Check before pitching Kev as part of a business.
- **Verdict:** not for Round 2 (20 Dec). For Round 2 the picker should be the keyword matcher plus either the embedding picker (no LLM, multilingual) or Qwen3 1.7B with a grammar. Keep Kev as a Final-round experiment only if a fine-tuned Kev-0.8B beats the embedding picker on our 30 real Telugu/Hindi requests.

## Models (weights, not code)

| Model | Use | Licence | Checked where |
|---|---|---|---|
| multilingual-e5-small (intfloat) | Embedding recipe picker | MIT; Hindi and Telugu in its language list | Hugging Face model card, stored copy 6 Dec 2026. ONNX folder size not checked |
| FunctionGemma 270M (Mobile Actions fine-tune) | Tiny function-calling picker, about 288 MB, 0.3 s first token on a Galaxy S25 Ultra CPU; 58% to 85% on Mobile Actions after fine-tuning | **Gemma Terms of Use**, not an open-source licence; English-only safety tests | huggingface.co/google/functiongemma-270m-it, stored copy 7 Dec 2026 |
| Qwen3 1.7B, Gemma 4 E2B, IndicConformer | As in stack.md | Apache-2.0, Apache-2.0, MIT | stack.md section 8 (not re-checked here) |
| Kev-0.8B | See verdict | Apache-2.0 | Kev model card |

## Left out, and why

| Repo | Why it's out |
|---|---|
| OHF-Voice/piper1-gpl | GPL-3.0 (Piper's maintained successor). Use Piper voices through sherpa-onnx instead; each voice has its own licence, check per voice |
| rhasspy/piper | MIT but archived since Aug 2025; sherpa-onnx already runs its voices |
| Picovoice/rhino (speech-to-intent) | SDK code is Apache-2.0, but it needs a Picovoice AccessKey from an account, and the engine and models are Picovoice's own. Clashes with "no internet permission" and with owning the stack |
| steve1316/uma-android-automation, steve1316/android-cv-automation-library, Verlintas/NovaBAIC, chr243/Verdroid, Wayne1145/yachiyo-claw | GPL-3.0 |
| Dinesh210805/aura-android-use, ManojDevarajulu/PocketAgent | AGPL-3.0 |
| llamatik/Llamatik | Code is MIT but its LICENSE-assets file makes logos and illustrations proprietary; nothing it adds over llama-bro |
| hawaiicoco/slotvox | MIT, but trained only on synthetic tones; no real speech models |
| udgamlabs/shruti | Apache-2.0 and small (about 30 MB, Hindi), but needs the Cactus engine. Worth a low-memory test later; not vendored |
| AI4Bharat/IndicXlit, indic_nlp_library | MIT, but Python only; nothing that runs on the phone |

## Gaps: nothing worth reusing found

- **Fix detection and Settings intents:** no maintained Kotlin library wraps them. The calls in stack.md section 3a are short; write them ourselves.
- **Meter (thermal, battery, per-stage ms):** `PowerManager.getCurrentThermalStatus()`, `BatteryManager` and timestamps are about 100 lines; no library needed.
- **Indic keyword matcher:** no on-device library fits. A synonym table per recipe (Latin, Devanagari, Telugu script) is the plan.

## Previous winners

Digging the earlier winners' repos is a separate task. stack.md already cites three iQOO 15 entries (Thejas775/IQOO-Hackathon, harshadd-ops/vakyam, Tokito); none was vendored here.
