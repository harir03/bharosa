# Design QA report: "Quiet blueprint" preview (site/calm, ac1e34c)

Checked 19 Dec 2026 in the project's cloud browser on the Vercel preview of site/calm, at 1440x900 and 500x900 (the browser's smallest width; 390 px not tested).

## Tested
- Hero, Download, How it works and Safety sections render with no panels; grid full in the margins, about a quarter under the text column.
- QR shows on white with its frame at 500 px; Download APK button and SHA-256 present; QR value is the page's own origin + /#download (code unchanged from the live site).
- All numbers unchanged: 472 tests, 103/104, 23/56/12/20, Gemma 4 E2B, APK 3.3 MB, SHA-256 63f92b63...26de.
- Text contrast on #0b3577 (WCAG formula): headings #f3f7ff 10.9:1, body #c3d3ef 7.8:1, cyan labels #8fd3ff 7.2:1.
- Build: `npm run build` passes (tsc + vite).

## Not tested
- Keyboard focus order and focus rings (unchanged code, not re-checked).
- 390 px phones, tablets, wide desktop above 1440.
- Real phone scan of the QR on the preview (the preview needs a Vercel share link).
- Performance numbers (no Lighthouse here).

## Ratings (1 to 10, honest)
| Category | Before (panels) | After | Note |
|---|---|---|---|
| Visual hierarchy | 6 | 8 | one primary button, fewer labels |
| Typography | 7 | 8 | less mono caps; leads capped at 62ch |
| Composition | 6 | 8 | open sections, hairline rhythm |
| Colour | 5 | 8 | one blue field, white only where real |
| Consistency | 6 | 8 | one section template |
| Interaction | 7 | 7 | unchanged; bounce removed |
| Usability | 7 | 8 | faster load (0.5 s) |
| Accessibility | 7 | 8 | contrast up; focus not re-tested |
| Responsive | 7 | 8 | 1440 and 500 checked only |
| Overall polish | 6 | 8 | |

## Remaining
- Placeholders: team names, contact email, test video (content.ts).
- Long copy in How it works and What's built could be trimmed after Round 2.
- Not on the live site until Hari says yes.
