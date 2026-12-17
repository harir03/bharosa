# Bharosa

Bharosa is a voice helper built into the phone for elders. They say what is wrong in their own language, and it fixes the phone for them: a setting, a stuck app, a call or payment step. Built for the iQOO Builders Cup 2026.

Live demo site: https://bharosa-demo.vercel.app

## Where we are (16 Dec 2026)

Shortlisted for Round 2, the prototype round. The five links (prototype, demo video, 60 to 120 s team video, this repo, pitch deck) are due from the portal by **20 Dec, 23:59 IST**; the top 15 are announced on 22 Dec and build on the iQOO 16 at the Final in Bengaluru on 26 and 27 Dec.

| Doc | What it holds |
| --- | --- |
| [`docs/DEADLINES.md`](docs/DEADLINES.md) | Every date, the five links, both scoring tables, and what is still not confirmed |
| [`docs/WIN_STRATEGY.md`](docs/WIN_STRATEGY.md) | How each criterion is won, the weak spots and what we do about each |
| [`docs/PLAN.md`](docs/PLAN.md) | The day-by-day build plan with checkpoints and a cut list |

### Build plan in short

1. **17 Dec, skeleton that can't fail:** app with mic button, text box and live readout; keyword matcher; four real Fix recipes (Do Not Disturb, silent mode, Data Saver, an app's notifications), each with detect, fix and check.
2. **18 Dec, voice:** sherpa-onnx Hindi and English (Telugu if the 600M model holds up), Android TTS, the spoken yes before risky steps, and three Do recipes (alarm, calendar, route).
3. **19 Dec, model and ladder:** Qwen3 1.7B on the CPU through llama.cpp, picking only from the fixed recipe list; fallback to the keyword matcher and a big-button list; heat check; pass rate on 30 real requests; battery and heat over 20 tasks.
4. **19 to 20 Dec, proof and submission:** short tests with older relatives, team video, demo video in airplane mode, deck with real numbers, APK in a GitHub Release, submitted by 8:00 PM IST on 20 Dec.

NPU work (Hexagon or GenieX) waits for the Final; Round 2 allows any Android phone.

## What is in this repo

| Folder or file | What it holds |
| --- | --- |
| `docs/` | Deadlines, win strategy and the build plan for the prototype round |
| `stack.md` | The technical stack: on-device planner, recipes, fallbacks and the numbers behind each choice |
| `source/` | The script that builds the pitch deck (`build.js`, PptxGenJS) and its slide images |
| `Bharosa_iQOO_Builders_Cup.pptx` / `.pdf` | The exported pitch deck |
| `Bharosa_slide_text.md` | Every slide's text and speaker notes, for review |
| `web-demo/` | The current demo site, deployed to Vercel |
| `web-demo-v1/`, `web-demo-v2/` | Earlier versions of the demo site, kept for reference |
| `video/source/` | HTML scenes, render and music scripts for the 54 s concept demo |
| `video/source/v2/` | Source for the launch film v2 recut |

The rendered videos (`.mp4`) and generated music (`.wav`) are not committed because of their size. Re-render them from `video/source`.
