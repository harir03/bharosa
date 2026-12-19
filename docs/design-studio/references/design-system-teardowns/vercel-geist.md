# Teardown: Vercel Geist

Sources read: https://vercel.com/geist , https://vercel.com/geist/typography , https://vercel.com/geist/colors , https://vercel.com/geist/materials , plus the marketing home page https://vercel.com/ (see DESIGN_REFERENCE_ANALYSIS.md). The grid page (/geist/grid) was not fetched.

## Philosophy
Consistency for developer-facing web products; "a high contrast, accessible color system"; the grid is "a core part of the Vercel aesthetic".

## Typography
- Geist Sans, Geist Mono (also Serif and Pixel).
- Tailwind-style classes grouped by job, not by size alone: `text-heading-{72..14}`, `text-label-{20..12}` (single line, generous line height, pairs with icons), `text-copy-{24..13}` (multi-line), `text-button-{16,14,12}` (only inside buttons). Number appears to be the px size (inference; the page gives no px values).
- label-14 is the most common (menus); copy-14 the most common paragraph; label-13 uses tabular figures; mono variants pair with larger text and inline code.

## Colour
- 10 scales (backgrounds, gray, gray-alpha, blue, red, amber, green, teal, purple, pink); 10 steps each (100-1000); P3 colours where supported.
- Step jobs: 100 component bg, 200 hover bg, 300 active bg, 400 border, 500 hover border, 600 active border, 700 high-contrast bg, 800 hover high-contrast bg, 900 secondary text/icons, 1000 primary text/icons.
- Two page backgrounds: Background 1 default, Background 2 sparingly.
- Solid gray by default; gray-alpha only where the background must show through. "Draw each border once." Shadows translucent.

## Materials
- On page: base and small radius 6 px; medium and large 12 px.
- Floating: tooltip 6 px (only floating element with a stem), menu 12 px, modal 12 px, fullscreen 16 px; shadow grows with lift.

## Component architecture
React components (`@vercel/geistcn`), icons in a separate package; components documented at /geist/<name>.

## Interaction patterns
Hover and active expressed by the next colour step (100 -> 200 -> 300), not by new colours.

## What is distinctive
Every colour step has a named job, and type classes are named by purpose (label vs copy vs button).

## What to learn
- Give each step of a colour ramp one job and document it.
- Separate single-line label type from multi-line copy type.
- Limit radii to a few values tied to elevation.
