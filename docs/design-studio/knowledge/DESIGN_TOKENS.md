# Bharosa design tokens

When to load: when picking a colour, size, space or radius on the showcase site. Source of truth: website/src/index.css (:root and .paper). Contrast ratios computed with the WCAG 2.x relative-luminance formula (https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum).

## Colour (dark blueprint, default)
| Token | Value | Use | Contrast on #0b3577 |
|---|---|---|---|
| --background | #0b3577 | page | |
| --foreground | #f3f7ff | headings, body strong | 10.9:1 |
| --muted-foreground | #c3d3ef | body, leads | 7.8:1 |
| --cyan | #8fd3ff | eyebrows, figure tags, links, dimension lines | 7.2:1 |
| --grey | #7f9bcc | not built and plan outlines only (non-text, needs 3:1) | 4.2:1 |
| --border | #3d66a6 | hairlines, frame borders | non-text |
| --primary | #ffffff | the one primary button | |
| --frame-bg | rgba(8,41,94,.6) | figure fill | |
| --grid-* | white at 3.5 to 9%, cyan dots at 40% | grid layer only | |

.paper switches to the light palette (#ffffff, ink #0b1b33, primary #1d5bd8) for the phone mock and the QR.

## Type
- Inter Variable for text; Noto Sans Telugu and Devanagari for Indic; JetBrains Mono Variable for .spec and numbers (tabular-nums).
- Scale in use: 12 (spec 11.5), 14, 16 body, 18 lead, 24 h3, 30 / 40 h2, 42 / 60 h1. Leads capped at 62ch.
- Weights: 400 and 600 only.

## Space and shape
- Tailwind 4 px base. Section padding py-20 (80 px) mobile, py-28 (112 px) from 640 px. Column max-w-6xl (72 rem) with px-5 / px-8.
- Radius 6 px (--radius 0.375rem); phone mock 42 px.
- Motion: 500 to 900 ms ease for draw-ins, once; 0.01 ms under reduced motion.
