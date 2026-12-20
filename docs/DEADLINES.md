# Deadlines and rules: iQOO Builders Cup – India Edition

Checked 16 Dec 2026, 10:30 PM IST, from the organiser's mails (sender: iQOO Builders Cup, Reskilll) and the official site, iqoobuilderscup.reskilll.com. All times are IST. **Confirmed** means a mail or the site states it. **Not confirmed** means we couldn't find it written anywhere; ask the mentor.

## What is due, nearest first

| When (IST) | What | Who | Source |
|---|---|---|---|
| Now to 20 Dec | Build a working prototype. Each team gets USD 50 in AI credits and a mentor | Whole team | Shortlist mail, 16 Dec 2026 (7:54 PM); site |
| **20 Dec, 23:59** | **Team lead sends five links from the portal:** 1. the prototype, 2. a demo video, 3. a 60 to 120 second team video, 4. the code repository, 5. a pitch deck | Team lead | Shortlist mail, 16 Dec 2026 |
| 22 Dec | Top 15 teams announced; they go to the Grand Finale | Organisers | Shortlist mail; site |
| 26 Dec, morning | Finalists arrive in Bengaluru, check in, collect the iQOO 16 phones; the 30-hour clock starts | Whole team | Site timeline |
| 27 Dec | Build freeze, all 15 teams pitch live, winners announced the same day | Whole team | Site timeline |

The mail says: "If your team might make it, keep both days free" (26 and 27 Dec). Details for finalists come with the invitation.

### Our own internal deadline

Submit by **20 Dec, 8:00 PM IST**, not 23:59. Portals slow down in the last hour, and a video upload can fail. Have the five links ready in a text file by 6:00 PM.

## The five links, and what each one should be

| Link | What we send | Notes |
|---|---|---|
| Prototype | GitHub Release with the signed debug APK, plus the live web demo (bharosa-demo.vercel.app) as a second link inside the release notes | Format of the "prototype" link is **not confirmed**. An APK a judge can install is the strongest proof |
| Demo video | 2 to 3 min screen-plus-hands recording on a real Android phone, in airplane mode, showing a judge-style fault being found and fixed by voice | Length limit **not confirmed**; keep it under 3 min |
| Team video | 60 to 120 s, faces on camera, who we are and why Bharosa | Length is **confirmed** (60 to 120 s). It is the "Presentation" score (10 points) |
| Code repository | github.com/harir03/bharosa (public) | Repo rules for Round 2 **not confirmed** |
| Pitch deck | Updated `Bharosa_iQOO_Builders_Cup.pdf` with real numbers from the prototype | Replace the "[Team name]" placeholders first |

## Scoring

### Round 2, the prototype (this round)

| Criterion | Points |
|---|---|
| Technical merit and feasibility | 35 |
| Innovation | 20 |
| Business viability | 20 |
| Phone readiness | 15 |
| Presentation (team video) | 10 |

### The Final, 26 and 27 Dec (100 points, 60 of them on the phone)

| Criterion | Points |
|---|---|
| Working solution on the iQOO 16 | 30 |
| Use of AI and the phone | 20 |
| HackTracker performance and integrity | 10 |
| Innovation and track fit | 15 |
| Business viability | 15 |
| Pitch | 10 |

Round 1 (already passed) scored innovation, mobile relevance, feasibility and real-world impact at 25 each.

### How judging works (site)

- At least 2 evaluators score every entry; a re-review happens if they differ by 30% or more.
- Mentors don't score teams they mentored. Ties go to the higher technical score.
- At the Final, mentors score two rounds (26 and 27 Dec) with no elimination; a jury of industry leaders and iQOO picks the winners.

## Rules that change our plan

- **Any Android phone works for the prototype.** Only finalists build on the iQOO 16 (site FAQ). So Round 2 does not need the NPU; it needs a reliable app on whatever phone we have.
- **AI can run on the phone, in the cloud, or both**, as long as the phone is central (site FAQ). We stay fully offline on purpose, because it is our proof point, not because the rules demand it. *(20 Dec: Hari added a labelled cloud AI, on by default and off in Settings; offline now holds with it switched off.)*
- Work must be original and built during the Cup. Public AI tools and models and standard Android tooling are allowed. Teams bring their own laptop.
- Teams of 1 to 3. Prizes go to the whole team, shared equally. Prize pool INR 30 lakh, breakdown "will be announced later".
- **HackTracker** (Final only) records battery, heat, memory, CPU and GPU load, frame rate, phone features used and how AI agents behave, from phone handover to build freeze. Teams see no live data.

## Not confirmed: ask the mentor

1. Who is our team lead on the portal? Hari was invited to the team DietCode on 15 Dec, so the lead may be another member; only the lead can submit the five links.
2. What the "prototype" link should be: an APK, a web link, or either.
3. Any length or size limit on the demo video, and where videos must be hosted (YouTube unlisted, Drive).
4. Whether the repo must stay public and whether commits after 20 Dec 23:59 count against us.
5. Whether a laptop can mirror the loaner iQOO 16 on stage at the Final (scrcpy over USB).
6. Whether finalists can bring code written in Round 2 to the Final, or must start again (the "built during the Cup" rule suggests Round 2 code counts).
7. How the USD 50 in AI credits is given out and which providers it covers.
