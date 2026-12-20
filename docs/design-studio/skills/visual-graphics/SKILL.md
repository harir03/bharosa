---
name: visual-graphics
description: Choose, brief or make icons, illustrations, screenshots, charts and hero visuals that carry meaning. Use when a page needs imagery or when decoration feels noisy.
---
# Visual graphics

## Purpose
Every visual explains, guides, carries brand or separates; nothing is there only to fill space.

## When to invoke
Hero visuals, feature imagery, icon sets, charts, app icons; reviewing decorative noise.

## Load
- knowledge/VISUAL_ASSETS.md
- knowledge/VISUAL_DESIGN.md
- knowledge/PERFORMANCE.md

## Steps
1. For each visual slot, write its job in one line. No job, no visual.
2. Prefer a real, cropped product view when the product is the point.
3. Fix one style: stroke, radius, palette tokens, perspective.
4. One icon family and weight; icons paired with text.
5. Keep text live, not baked into images; scrim and 4.5:1 if text sits on photos.
6. Export efficiently: SVG for icons, AVIF/WebP for photos, sized with srcset and aspect-ratio.
7. Write alt text by purpose; `alt=""` for decoration.

## Common mistakes
- Trend decoration (glass, gradient blobs, glow) with no job.
- Full dashboards shrunk until unreadable.
- Mixed illustration styles.

## Quality bar
Each visual passes the "what is its job?" question; hero image within budget; no CLS from media.

## How to test
Remove each visual in turn; if the page loses nothing, leave it out.
