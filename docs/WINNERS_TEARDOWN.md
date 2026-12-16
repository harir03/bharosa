# Past winners teardown: what scored, and what Bharosa takes from it

Written 16 Dec 2026 for the iQOO Builders Cup prototype round (5 links due 20 Dec, 23:59 IST) and the Final (26 to 27 Dec, Bengaluru). Every repo below was cloned and read at its newest commit on 16 Dec; code paths are given so the GitHub scout and reviewer can check them. Placings come from the organisers' own recaps unless marked otherwise.

**Read this first: the five lessons that change what we build or show by 20 Dec**

1. **Make every claim checkable in one command.** Kavach (Bengaluru City Battle) shipped `scripts/verify-claims.sh` (31 claims, each measured from the checkout, exits non-zero if any is false) and `docs/EVALUATION.md`, which maps each rubric line to the file or command that proves it, plus a "what we did not build" table. Round 2 gives technical merit 35 points, and judges read the repo. Bharosa should ship the same: `docs/EVALUATION.md` against the Round 2 rubric (35/20/20/15/10) and a script that checks no INTERNET permission, the recipe count, and recipe-matching accuracy on a fixed corpus of Telugu, Hindi and English requests.
2. **The deterministic core must carry the whole demo; the model is an extra.** Kavach's LLM tier was switched off in its submitted build after a LiteRT-LM crash, and every number it quoted came from its rule engine. Vakyam (Final 1st runner-up) ships `LOCAL_LLM_ENABLED = false` today with a fixed `fallbackSentence()`. RightPosture (Pune winner, students) wrote "LLM may phrase cues only". Bharosa's keyword matcher plus Fix recipes is the product for Round 2; Qwen3 is shown as a layer that can fail without the demo failing. Every number in the deck should come from the matcher path unless the model path was measured.
3. **Real people on camera beat feature lists.** Vakyam's demo video and README lead with a bedside trial at Noble Hospital, Pune (ICU beds 27 and 29) and a home trial with a person with late-stage ALS. RightPosture is built on reference reps recorded by a physiotherapist. Bharosa's demo video should show two or three real older people (relatives) describing a real fault in their own words and Bharosa fixing it, with a measured count ("8 of 10 requests fixed on first try").
4. **Stage the demo the way Kavach did.** Airplane mode on and said aloud; phone mirrored so judges watch the phone, not hands; a "hard negative" (a legitimate bank call that stays green); a `DemoMode` that replays fixtures through the identical pipeline if the room is noisy; limits stated before anyone asks. Bharosa's hard negative: a request that should be refused or that must wait for a spoken yes ("delete my photos", "send money"), shown next to a fix that runs straight through.
5. **Known engineering traps, already paid for by others.** LiteRT-LM's GPU to CPU fallback is dead if `engine.initialize()` sits outside the try block (DailyFlow audit); LiteRT-LM 0.16.1 with kotlinx-coroutines 1.9 to 1.10 throws `NoSuchMethodError` on its own JNI thread after the first inference (Kavach); omitting `maxNumTokens` silently caps context at 4096 (DailyFlow); Gemma 4 E4B on the iQOO 15 GPU measured only 12 to 16 tok/s (DailyFlow). For the Final's NPU path, one public app runs llama.cpp's Hexagon backend on the iQOO 15 and shows the manifest and build lines needed (section 4).

Also important, though not a lesson from winners: **another Builders Cup entry is also called "Bharosa"** (github.com/lavishawasthi/Bharosa, Open Innovation track, an elder guardian for bills and payment messages, created 15 Dec) and a Smart Living entry, **Pakka**, also targets elders living alone (section 5). Worth deciding whether to keep the name before the deck and videos are made.

---

## 1. Who actually placed (organiser sources)

| Event | Track | Place | Team | Project | Public repo found |
|---|---|---|---|---|---|
| Grand Finale, Bengaluru, 9 to 11 Oct | Working professionals | Winner | The Alchemist | Speech therapy assistant for children with autism | Not found |
| Grand Finale | Working professionals | 1st runner-up | ZXRO 77 | On-device check that real-world processes happened in order (earlier Mira.ai) | Not found |
| Grand Finale | Working professionals | 2nd runner-up | Tokito | PCB design linked to the physical board by vision and AR; Qwen3 1.7B on the Hexagon NPU | Not found (github.com/NandiVardhan2007/Tokito is an unrelated app with the same name) |
| Grand Finale | Students | Winner | SKAY | Body movement as the controller for existing mobile games (₹4,00,000) | Not found |
| Grand Finale | Students | 1st runner-up | Chanakya | Eye-movement communication for ALS and cerebral palsy | **github.com/harshadd-ops/vakyam** (README claims "1st Runner-Up (Student Track), ₹2,00,000"; matches the recap) |
| Grand Finale | Students | 2nd runner-up | Maynards | Pools devices to run AI (earlier MeshAI) | Not found |
| Bengaluru City Battle, 29 to 30 Aug | Working professionals | Winner / 1st / 2nd | Tokoti / ZXRO 77 / Chai and Code | Tokito Companion / Mira.ai / PhoneOS AI | Not found |
| Bengaluru City Battle | Students | Winner / 1st / 2nd | Chole Bhature / Nexus / Smoke Test | SecondSense / Anchor / Kavach | **github.com/Atul-Chahar/KAVACH_IQOO** is very likely the placed Kavach (same idea, "Shortlisted for Bengaluru City Battle, 29 to 30 Aug" in its docs) but no source ties it to Team Smoke Test |
| Pune City Battle | Working professionals | Winner / 1st / 2nd | Chord Capital / Merge Conflicts / Knoxx | Jammify / Pune Tree Rakshak / DailyFlow | **github.com/Thejas775/IQOO-Hackathon** (package `com.knoxx.dailyflow`) |
| Pune City Battle | Students | Winner / 1st / 2nd | Redstring / Kensai / Chanakya | RightPosture / NoCapRX / Origo | **github.com/codinsayan/RightPosture_AWS** (says "Pune City Battle, HealthTech"), github.com/parthsarode0506/NoCapRX (matches the idea) |
| Chennai and Hyderabad City Battles | | | | | No organiser recap found; repos below say "Chennai City Battle" or "Bengaluru City Battle" but give no placing |

Sources: blogs.reskilll.com/iqoo-hackathon-2026-grand-finale-winners (10 Dec), community.iqoo.com/in/thread/169162 (Bengaluru recap), community.iqoo.com/in/thread/169968 (Pune recap). The finale recap lists Tokito as 2nd runner-up in its table but "third" in its text; both mean the same place.

What every placed project shares (the recap's own observation, not a stated rule): AI on the phone, mostly offline, for one named group of people.

## 2. Teardowns of placed repos

### Vakyam (Final, students, 1st runner-up), github.com/harshadd-ops/vakyam

- **What it is:** eye-gesture communication for people who can't speak. Six eye gestures from the front camera, an ambiguous keyboard (one gesture per letter), keywords expanded into a full English or Hinglish sentence, spoken aloud; optional live phone calls to a caregiver.
- **Language and runtime:** Java plus Kotlin, minSdk 26. Vision is ML Kit face detection plus vendored OpenCV 4.7 with template matching on mean-removed eye crops (`vision/EyeDetection.java`), a 1 euro filter and an IMU jerk breaker. LLM is Gemma 4 E2B through LiteRT-LM 0.17.1 (`AI/GemmaManager.kt`), GPU first, CPU second. Offline speech is Whisper base int8 through sherpa-onnx 1.13.8.
- **Fallback design (the bit that matters for us):** `fallbackSentence()` turns keywords into a fixed sentence with no model ("paani" to "Mujhe paani chahiye."). The model's output is thrown away if it is blank, leaks Devanagari, or just echoes the keywords. A thermal policy (`sensors/ThermalPolicy.kt`) moves FULL to BALANCED to POWER_SAVER on `getCurrentThermalStatus`, thermal headroom or battery temperature (41 / 44 °C), escalates at once and recovers one step at a time after 20 s; in POWER_SAVER the LLM is skipped. Today's build ships `LOCAL_LLM_ENABLED = false` (line 514) and uses cloud Gemini; the README says the finale core was offline Gemma.
- **Speed claims:** the README gives "1.36 s logged CPU latency in testing" for one Gemma 4 E2B sentence and no tokens-per-second figure; how it was measured isn't shown.
- **What the demo and deck stress:** two demo videos (3:35 and 4:51) plus a 32-second ICU bedside short; the cost of the alternative (IR eye trackers at ₹3.5 to 12 lakh); a "two-tier hardware" story where a ₹7,000 to 10,000 phone runs the no-model path; 404 passing unit tests stated as a number.
- **Licence:** **none.** The README says no root LICENSE exists. Ideas only, no code copying.
- **For Bharosa:** copy the pattern, not the code: output guards on the model (reject anything that isn't one of our recipe names), a thermal tier with hysteresis, the "works on a cheap phone without the model" story, and a real-user video.

### Kavach (Bengaluru City Battle, likely students 2nd runner-up), github.com/Atul-Chahar/KAVACH_IQOO

- **What it is:** live scam-call and scam-message warnings in Hindi, Hinglish and English, advisory only.
- **Language and runtime:** Kotlin, Compose, a pure-Kotlin `domain/` module (no android imports, 122 JVM tests). Detection is a deterministic engine over `data/tactic_lexicon.json`: 180 markers, 40 negative guards, HIGH_RISK needs the score over a threshold **and** several different tactic families firing, and signals decay with a 120 s half-life. Speech is Android's offline recogniser (hi-IN, en-IN). A Gemma tier through LiteRT-LM exists but is off (`TIER2_ENABLED = false`) because of the coroutines crash in lesson 5; model output is schema-checked by `VerdictSchema.parseOrNull` (`domain/VerdictSchema.kt:45`) so raw text never reaches the UI.
- **Clever Android detail:** an accessibility service that reads nothing (`canRetrieveWindowContent="false"`) only to keep the mic live during a call, and per-frame RMS plus `isClientSilenced` so "quiet room" and "we were muted" look different.
- **Proof built into the repo:** INTERNET removed with `tools:node="remove"` and a Gradle task `assertNoInternetPermission` wired into `check` (`app/build.gradle.kts:125`); `scripts/verify-claims.sh`; fixtures of 10 scam and 8 legitimate scripts with 10/10 and 0/8 results.
- **Rubric they mapped to (City Battles, as quoted in `docs/EVALUATION.md`):** end product quality 30, novelty and impact 20, creative phone use 15 (HackTracker), technical depth 15, Office Kit usage 10 (HackTracker), demo 10. They quote the rubric's tiebreaker: "a well-built simple product beats a broken complex one."
- **Demo runbook (`docs/DEMO_RUNBOOK.md`):** open with a local loss figure, not the app; play a scam script from a second phone and stay silent 15 s; then the legitimate call that stays green ("the moment that wins technical credibility"); architecture; limits unprompted; a Q&A table rehearsed aloud; a "if something breaks" table (switch to DemoMode, never say "it was working earlier").
- **Licence:** **Apache-2.0.** Reusable with the licence and a NOTICE kept.
- **Candidates for the GitHub scout and reviewer:** `scripts/verify-claims.sh` (structure), the `assertNoInternetPermission` task, the `tools:node="remove"` manifest line, the fixture-corpus test pattern (`FixtureCorpusTest`), the `docs/EVALUATION.md` and `docs/DEMO_RUNBOOK.md` layout. All Apache-2.0; small enough to adapt rather than vendor.

### DailyFlow (Pune City Battle, professionals, 2nd runner-up), github.com/Thejas775/IQOO-Hackathon

- **What it is:** a private memory layer that reads the screen and notifications, finds commitments and deadlines, and surfaces them.
- **Language and runtime:** Kotlin, Compose, Room, LiteRT-LM with **Gemma 4 E4B** on the GPU (`llm/InferenceEngine.kt`). Voice notes go straight into Gemma's audio encoder, no separate ASR. It also pulls in Supabase and OkHttp, and the manifest has INTERNET, so it is not a no-network app.
- **Measured on the iQOO 15 (5 Sep, `Mobile-App/docs/PROJECT_CONTEXT.md`):** best 15.9 tok/s, warm mean 12.3 tok/s on GPU, against Google's 22.1 tok/s for the same model on an S26 Ultra; they suspect the debug build.
- **Traps they documented (section 5 of that file):** the dead GPU to CPU fallback; `maxNumTokens` defaulting to 4096; LiteRT-LM issue #2056 (CPU vision backend crashes on the second image turn, so vision stays on GPU and the conversation resets after each run); Gemma 4 12B can't load on Android at all, so E4B is the ceiling; progress callbacks per 8 KB chunk caused about 390,000 UI emissions in one download; API keys in BuildConfig are readable from the APK.
- **Licence:** **none.** Ideas only.
- **For Bharosa:** if we ever use LiteRT-LM (our plan B, Gemma 4 E2B), wrap `Engine()` and `initialize()` together in the try, set `maxNumTokens`, and test on a release build before quoting speed.

### RightPosture (Pune City Battle, students, winner), github.com/codinsayan/RightPosture_AWS

- **What it is:** home physiotherapy coaching. A physiotherapist records 6 to 8 reference reps; the app derives the tolerance band per joint per phase from the physio's own variance, so no threshold is hand-picked.
- **Language and runtime:** Kotlin, Compose, MediaPipe pose landmarks, all on the phone; "LLM may phrase cues only", clinical direction and refusal stay deterministic; all constants in one `Params.kt`.
- **Licence:** **none.** Note the repo name says AWS and its last commits (to 4 Oct) are after the Pune event, so this checkout may include later work.
- **For Bharosa:** the "expert defines what correct looks like, the model only words it" pattern is the same as our recipes; say it that way on stage.

### NoCapRX (Pune City Battle, students, 1st runner-up, matched by idea), github.com/parthsarode0506/NoCapRX

- Flutter, a deterministic CPIC rule table for pharmacogenomics, Gemini API for explanations, Firebase. A cloud-heavy entry still placed at a City Battle, so cloud was not disqualifying there; Round 2 also allows cloud. No licence.

## 3. Other entries that show the field (placing not known)

| Repo | Event | Stack | Licence | Note |
|---|---|---|---|---|
| github.com/AJAYMYTH/IQOO-Hackathon-2026 (Repo Guardian) | Bengaluru City Battle | Kotlin, llama.cpp JNI, Qwen2.5-Coder 3B Q4_K_M | Apache-2.0 | Its 32 to 38 tok/s NPU figure sits in a presentation prompt, not a measured log; don't cite it |
| github.com/mukesh-dev-git/iqoo-hack26 (iQForge) | Chennai City Battle | Kotlin, llama.cpp, Hexagon, FastAPI laptop bridge | none | Its own README marks NPU inference "build verification pending" |
| github.com/kirubha-07/SOL_IQ (Point & Patch) | City Battles, developer tools | Kotlin; inference behind a `MockInferenceEngine` seam | MIT | Clean interface-plus-mock split; inference was mocked |
| github.com/ramtirathpooja197-commits/SAM | iQOO 15 hackathon | README only (PaddleOCR, Llama 3.2 3B) | none | No code |

Pattern: teams that wrote "NPU" on the badge often had not got it running. Judges can see that in HackTracker, so we claim only what we measured.

## 4. The NPU path for the Final, from code that runs on the iQOO 15

github.com/GraderGamer2/iqoo-15-personal-llm-inference-app (not a hackathon entry; Kotlin plus llama.cpp JNI; v0.5.3, 12 Dec) runs GGUF models on the iQOO 15 on CPU, Adreno OpenCL and the Hexagon NPU. What it shows:

- The manifest declares `<uses-native-library android:name="libcdsprpc.so" android:required="false"/>` and the same for `libOpenCL.so`. Its README says OriginOS must expose the public FastRPC driver for the NPU path.
- `native/build-android.sh` builds llama.cpp with the `arm64-android-snapdragon-release` CMake preset, `GGML_BACKEND_DL=ON`, KleidiAI on, OpenMP off, and keeps only the Hexagon `v81` skeleton (`libggml-htp-v81.so`) because the iQOO 15's chip (SM8850) needs only that one.
- It falls back to fewer NPU sessions, then to another backend, when the NPU fails to open or decode, and exposes NPU power profiles.
- **Licence: none**, so we follow upstream llama.cpp (MIT) with these settings rather than copy its scripts. **Not verified:** which Hexagon version the iQOO 16's chip needs, and whether OriginOS on the iQOO 16 exposes FastRPC to third-party apps. Test both on day one of the Final.

## 5. Rivals in this edition worth knowing

| Repo | Track | What it is | Why it matters to us |
|---|---|---|---|
| github.com/lavishawasthi/Bharosa | Open Innovation | "Digital independence, with someone you trust": on-device guardian that helps older users understand bills, messages and payment requests, brings in family only when the elder chooses | **Same name, same audience.** MIT licence, README only (15 Dec) |
| github.com/vishuweb/pakka | **Smart Living** (our track) | Hindi voice runs an elderly parent's AC, TV and fan; the phone listens for the AC's beep or reads its display to confirm each command landed | Same track, same users, and the same "prove it worked" idea as our detect-then-fix; our difference is fixing the phone itself |
| github.com/PhaNtoM-GHosT-11101/VANI-iQOO-Builders-Cup | Productivity | Hinglish voice agent with a no-LLM FastPath plus a local 2 to 4B LLM for the rest | Same two-speed design as our ladder; our edge is Fix recipes and Telugu |
| github.com/SANTHAN-KUMAR/meridian-builders-cup | Productivity | 30B MoE model on a 12 GB phone, 61 tools, airplane mode | The "biggest model" pitch; we answer with reliability numbers, not size |

## 6. What the GitHub scout and reviewer can pick up

| Item | From | Licence | How to use |
|---|---|---|---|
| `assertNoInternetPermission` Gradle task + `tools:node="remove"` on INTERNET | Kavach, `app/build.gradle.kts:125`, manifest line 13 | Apache-2.0 | Adapt into our build; keep the licence header and a NOTICE line |
| `scripts/verify-claims.sh` layout | Kavach | Apache-2.0 | Rewrite for our claims (recipes, corpus accuracy, permissions) |
| Fixture-corpus test pattern (positive and negative fixtures, one JVM test) | Kavach, `FixtureCorpusTest` | Apache-2.0 | Our corpus: real Telugu, Hindi, English requests to expected recipe, plus requests that must not trigger |
| `docs/EVALUATION.md` and `docs/DEMO_RUNBOOK.md` structure | Kavach | Apache-2.0 (docs in the repo) | Write our own against the Round 2 rubric |
| Model-output schema check | Kavach `VerdictSchema.parseOrNull` | Apache-2.0 | Our version: accept only `{recipe, slots}` naming a known recipe |
| Thermal tier with hysteresis; model output guards | Vakyam | **none** | Reimplement from the idea; don't copy |
| LiteRT-LM init and fallback fixes | DailyFlow docs | **none** | Reimplement from the description |
| llama.cpp Hexagon build settings | GraderGamer2 app | **none** (llama.cpp itself is MIT) | Use upstream llama.cpp with the same preset and flags |

## 7. Limits of this report

- Only the Grand Finale, Bengaluru and Pune recaps were found. Chennai and Hyderabad results were not found, so placed teams from those cities are missing.
- No public repo was found for The Alchemist, ZXRO 77, Tokito, SKAY, Maynards, SecondSense, Anchor or PhoneOS AI. LinkedIn posts could not be read.
- Kavach's link to Team Smoke Test is inferred from the idea and dates, not confirmed.
- Repos were read at their newest commit (shallow clones). Several changed after their event (Vakyam to 12 Dec, RightPosture to 4 Oct), so the submitted versions may differ.
- Nothing downloaded was built or run.
