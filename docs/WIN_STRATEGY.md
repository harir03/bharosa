# How Bharosa wins: a judge's-eye view

Written 16 Dec 2026, after the shortlist mail (about 100 teams in Round 2, 15 go to the Final). The scoring below is from the official site; see `docs/DEADLINES.md`.

## The honest starting point

- We have a strong idea, a deck, a concept video and a web demo. **We have no Android code yet**, and four days to change that.
- Round 2 judges mostly see our work through a video and a repo. Two evaluators each spend minutes, not hours, on us. Whatever is not obvious in the first 30 seconds of the demo video does not exist for them.
- Every Round 2 judge has seen many "voice assistant for elders" pitches. What none of them has seen working is **a phone that works out why it is broken and fixes itself, offline, in an Indian language.** That one moment is the product, the demo and the pitch. Everything else is support.

## Round 2, criterion by criterion

### Technical merit and feasibility (35): the round is won or lost here

What a judge looks for: does it really work, is it real engineering or a wrapper, could it ship.

What we do:
- A real APK, installable from a GitHub Release, built **without the INTERNET permission**. The demo video shows App info > Permissions with no network access, then the phone in airplane mode. *(20 Dec: no longer true; the app has INTERNET for the labelled cloud AI only, on by default, off in Settings, never used by the scam check.)* The video now shows the Cloud AI switch turned off, then airplane mode (docs/DEMO_RUNBOOK.md).
- Four Fix recipes that genuinely detect and fix through Android APIs: Do Not Disturb on, phone on silent, Data Saver on, an app's notifications off. Each shows *detect → fix → check* on the live readout.
- Three Do recipes through intents: daily medicine alarm, doctor's visit into the calendar, route to a hospital.
- The fallback ladder exists in code and the readout says which step answered (model or keyword matcher). That turns "the model might fail" from a weakness into a feature: it never breaks.
- A clean repo: a README that runs, an architecture diagram, a test file of 30+ real requests with the pass rate, and honest notes on what is not done.

What loses points: a demo that only works on the web demo; a cloud API call hidden behind "on-device"; claims of NPU speed we never measured.

### Innovation (20)

- Lead with **Fix, then Do**. Say it in the first 10 seconds of both videos: "Other phone agents tap through apps. Bharosa finds why the phone broke and repairs it."
- The *diagnosis* is the novelty, so show it: Bharosa says why ("Do Not Disturb was on, so calls were silenced") before it changes anything.
- The spoken "haan / avunu" before a risky step and an undo log are trust features, not extras. Show one on camera.

### Business viability (20): the easiest points to leave on the table

Most student teams skip this. We should not. One slide, three lines, every number with a source or marked as an estimate:
- **Who pays:** phone makers (a preloaded OriginOS feature for the elder and first-time-user segment), and telecoms or phone retailers whose support desks get these calls. The elder uses it free.
- **Why they pay:** fewer "my phone is broken" support calls and returns, and a reason for a family to buy the parent an iQOO. Size it from public numbers only: 149 million Indians aged 60+ in 2022 (UNFPA India Ageing Report 2023). Any support-cost figure we can't source goes on the slide as "estimate".
- **Why it is cheap to run:** fully on-device, so there are no cloud costs per user. That is a real cost argument, not just privacy.
- **Path:** prototype now → pilot with 50 elders through a senior-citizen association or a phone retailer → OEM licence. Do not claim talks with iQOO or vivo.

### Phone readiness (15)

- Runs on a mid-range Android phone we actually have, offline, with latency per stage on screen.
- A simple meter: 20 requests back to back, battery used and temperature before and after, written into the README with the phone model.
- First-run setup that a judge could follow: grant notification-policy access, WRITE_SETTINGS, and (only if needed) accessibility, each with one plain sentence of why.

### Presentation, the team video (10)

60 to 120 seconds. Faces, not slides. Structure: 10 s the problem in one person's words (ideally a real elder relative, with their permission), 20 s the fix moment clipped from the demo, 30 s who we are and what each of us built, 10 s the ask. Record it on 19 Dec night so 20 Dec stays free for fixes.

## The Final (if we are in the top 15): what to prepare now, not later

- **Working on the iQOO 16 (30):** our code must survive a new phone, new chip and OriginOS 7 screens in a 30-hour build. So: keep recipes data-driven (a JSON file per recipe, screen texts as data), and keep the keyword matcher path working with no model at all.
- **Use of AI and the phone (20):** this is where the NPU matters. Prepare the llama.cpp Hexagon and Qualcomm GenieX paths between 21 and 25 Dec on whatever Snapdragon phone we can borrow, so on 26 Dec it is a switch, not a research project.
- **HackTracker (10):** short model outputs (20 to 40 tokens), nothing running while the mic is closed, unload the model after 60 s idle. Our own step log in JSON so our numbers line up with theirs.
- **Pitch (10):** the judge breaks the phone (turns on DND, mutes it), hands it back, an elder-style request in Telugu or Hindi, the big screen shows the readout. Rehearse it ten times.

## Weak spots, and what we do about each

| Weak spot | Why it matters | What we do |
|---|---|---|
| **No Android code yet** | Technical merit is 35 of 100 | Day 1 builds the skeleton that works with no model and no voice (text box + keyword matcher + real fixes). Everything after that is an upgrade, so we always have something to submit |
| **Telugu speech recognition** | The 120M Telugu model scored 45% word error on field clips; the 600M one is about 659 MB and untested on real elders | Hindi and English are the primary demo languages for Round 2. Telugu ships with the 600M model if it loads in time, shown honestly with its measured accuracy on our own test set. The keyword matcher accepts Telugu script synonyms, so recognition errors on non-keyword words don't break the recipe |
| **NPU support on the iQOO 16 chip is unknown** | Matters for the Final, not Round 2 | Round 2 uses the CPU path (llama.cpp, same GGUF). No NPU numbers on any slide until measured. Prepare both NPU routes for the Final |
| **We may not have the right phone** | Round 2 allows any Android phone | Use any Android 12+ phone we have. Note its model and chip in the README next to every number |
| **Accessibility policy** | Google Play bans AI that acts through accessibility on its own; Android 17 Advanced Protection blocks it | Three of the four Round 2 Fix recipes need no accessibility at all (DND and ringer through NotificationManager and AudioManager; Data Saver detected through ConnectivityManager and fixed by opening its page). Accessibility is used only for the notification switch, from a fixed tested script, never free-form model taps. We say this out loud as a design choice |
| **Model picks the wrong recipe** | A wrong action on stage is fatal | The model only chooses from a fixed list and fills slots; anything risky needs a spoken yes; keyword matcher as a check and a fallback |
| **Demo failure on the day** | One crash costs more than any feature | Fallback ladder, a big-button list as the last step, a pre-recorded backup video, and the demo run in airplane mode so the network can't surprise us |
| **Four days, small team, other deadlines** | Scope creep kills hackathon entries | Strict order in `docs/PLAN.md`; anything not done by 19 Dec 6 PM is cut, not crammed |

## Decisions that matter most

1. **Ship the no-model path first.** A text box + keyword matcher + four real fixes by the end of 17 Dec. If everything else fails, this alone is a working, honest prototype.
2. **CPU model, not NPU, for Round 2.** NPU work starts only after 20 Dec, and only if we reach the Final.
3. **Hindi and English first, Telugu third.** Telugu is the heart of the story, but it must not sink the demo.
4. **The demo video is the product for this round.** Plan it as carefully as the code: the fix moment within 30 seconds, airplane mode on screen, the readout visible.
5. **Do the business slide properly.** It is 20 points in Round 2 and 15 at the Final, and most teams under-do it.
