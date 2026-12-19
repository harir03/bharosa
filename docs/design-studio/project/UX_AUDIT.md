# UX audit: Bharosa showcase site (bharosa-site.vercel.app)

Audited 19 Dec 2026 on the live site (commit 031b6c6, white glass panels) and the version before it (05b135c, no panels), at 1440 px and 390 px wide, in the project's cloud browser. Users: Round 2 judges of the iQOO Builders Cup. They skim on a laptop, often from the portal link, and want to know in under a minute what Bharosa does, whether it is real (tests, APK), and how to install it. A few will scan the QR with an Android phone.

Strengths to keep: a clear hero promise; honest status language (built and tested, needs a phone, not built, plan); real numbers (472 tests, 23/56/12/20, 103/104); a working QR and APK download with SHA-256; diagrams that explain the pipeline; a distinct blueprint identity.

Knowledge used: knowledge/VISUAL_DESIGN.md ("Why interfaces feel overwhelming"), UX_PRINCIPLES.md, TYPOGRAPHY.md, ACCESSIBILITY.md.

| # | Screen | Problem | Why it matters | Impact | Fix | Priority | Type |
|---|---|---|---|---|---|---|---|
| 1 | Whole page | Grid lines plus a dot on every 16 px crossing sit right under body text | High-frequency texture behind text lowers legibility (this is what led to the glass panels) | Judges read slower, page feels noisy | Move the grid to a fixed layer; full strength in the margins, about 22% under the reading column | P0 | Visual |
| 2 | Whole page | White glass panel around every section (031b6c6) | Every section becomes a rounded card; big white slabs fight the blue identity; Hari dislikes it | Heavy, generic look | Remove panels; separate sections with space and one hairline | P0 | Visual |
| 3 | Every heading | Mono uppercase spaced labels everywhere: eyebrow, "Sheet 0X of 08", "NTS", FIG tags, drawing code, A to D callouts | Many small competing focal points; all-caps mono is slow to read (Fluent: avoid all caps) | Visual noise | Keep one small eyebrow per section and figure tags; drop sheet counters, NTS, nav drawing code, callouts; tighter tracking | P1 | Visual |
| 4 | Every heading and figure | Dimension rule under each heading, corner marks plus a full border plus a dashed header rule on each figure | Several frames per block; borders doing work that space should do | Clutter | Drop heading rules and figure header rules; lighter frame border, corner marks kept | P1 | Visual |
| 5 | Hero | Three buttons, a boxed stats band, a phone with four leader-line callouts, a legend, a caption and a bouncing arrow | More than one high-attention element (Spectrum attention hierarchy); endless motion | First view feels crowded | One primary and one secondary button; Code moves to nav; stats on one hairline; no callouts; static arrow | P1 | Visual and UX |
| 6 | Load | 1.2 s minimum loading screen before content | Delays the answer (Doherty threshold, NN/g 1 s limit) | Feels slow | 0.5 s minimum | P2 | UX |
| 7 | Background | Seven faint drafting drawings across the page | Decoration behind text on smaller screens | Minor noise | Fainter (9%), hidden below 1024 px | P2 | Visual |
| 8 | Body copy | Muted text #b4c8ec | Passes (6.9:1) but reads dim at small sizes on blue | Fatigue | #c3d3ef (7.8:1 on #0b3577) | P2 | Accessibility |
| 9 | Sections 03 and 05 | Long paragraphs beside diagrams; many items in the built list | Dense, but every line is a checked fact | Long scroll | Left as is for Round 2 (facts must stay); revisit copy length after submission | P3 | Content |
| 10 | Team, video | Placeholders "[Team name]", video slot | Looks unfinished to judges | Trust | Hari fills in content.ts | P1 | Content (not design) |

Not changed on purpose: all numbers, APK link and SHA-256, QR, section order, the status legend, the diagrams' content.
