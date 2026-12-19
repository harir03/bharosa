# Responsive Design

When to load: defining breakpoints, adapting a layout from desktop to mobile (or the reverse), fluid type and spacing, or testing across screen sizes.

Sources read:
- Fluent 2 Layout (size classes, responsive techniques): https://fluent2.microsoft.design/layout
- Carbon 2x Grid (breakpoints): https://www.carbondesignsystem.com/building-blocks/foundations/2x-grid
- Atlassian Grid: https://atlassian.design/foundations/grid
- Apple HIG Layout (size classes, adaptability): https://developer.apple.com/design/human-interface-guidelines/layout
- WCAG 2.2 1.4.10 Reflow, 1.4.4 Resize: https://www.w3.org/WAI/WCAG22/quickref/
- Carbon Typography (expressive headings are responsive): https://www.carbondesignsystem.com/building-blocks/foundations/typography

## Breakpoints in the wild (px)

| System | Breakpoints |
|---|---|
| Carbon | 320 (sm, 4 cols), 672 (md, 8), 1056 (lg, 16), 1312 (xlg, 16), 1584 (max, 16) |
| Atlassian | 320, 480, 768, 1024, 1440, 1768 (2 / 6 / 6 / 12 / 12 / 12 cols) |
| Fluent 2 | 320, 480, 640, 1024, 1366, 1920 |

Studio default (a blend, not from one source): 360 (base, mobile first), 640, 768, 1024, 1280, 1536. Always also test 320 because WCAG 1.4.10 requires content to work at 320 CSS px wide.

## Principles

### 1. Mobile first, content first
- Apply: write the single-column order first; it becomes the DOM order and the reading order for screen readers. Then add columns as width allows.
- Mistake: designing desktop, then "stacking" it so the visual order on mobile is wrong (image above heading, CTA at the bottom of a long card).

### 2. Break on content, not devices
- What: Apple: decide by size class (available space), not device type or orientation. Fluent: its ranges are "foundational ranges, not targets for every device".
- Apply: add a breakpoint where the line length passes about 75 characters or where cards get narrower than their content.
- Mistake: breakpoints named "iPhone" and "iPad".

### 3. Same features, different amounts visible
- What: Apple: keep functionality the same as size classes change; change the amount visible (tab bar to sidebar, overflow menu items exposed).
- Mistake: hiding the pricing table on mobile.

### 4. Use the five techniques
- Fluent lists: reposition, resize, reflow, show/hide, re-architect. Pick the lightest one that works. Re-architect (e.g. table to card list) only when the lighter ones fail.

### 5. Fluid type and space, clamped
- Apply: `font-size: clamp(2rem, 1.2rem + 3vw, 3.5rem)` for display headings; body stays fixed in rem (16-18 px) so user settings apply. Carbon makes expressive headings responsive and keeps productive headings fixed, which is the same split: marketing scales, product UI stays put.
- Spacing: step down one scale step for section padding at small widths (Carbon allows moving a step at breakpoints).
- Mistake: `font-size: 4vw` with no clamp, which ignores zoom and becomes tiny on phones.

### 6. Touch changes the rules
- Apply: no hover-only affordances (`@media (hover: hover)` for hover effects); targets 44-48 px (Apple 44 pt, Android 48 dp); primary actions in thumb reach on long mobile forms (sticky bottom bar).
- Mistake: tooltips as the only way to read a label.

### 7. Images and media adapt
- Apply: `srcset`/`sizes` for resolution; `<picture>` for art direction; `aspect-ratio` on containers; video posters sized for mobile.
- Apple: do not change artwork aspect ratio; scale to fill and expect very wide or tall windows.

### 8. Respect safe areas and system UI
- Apply: `env(safe-area-inset-*)` for notches and home indicators on fixed bars; `100dvh` instead of `100vh` for full-height mobile sections.
- Mistake: a sticky CTA hidden under the iOS home indicator.

### 9. Container queries for components
- Apply: components that live in sidebars and main columns (cards, media objects) should respond to their container width (`@container`), not the viewport.

## Test matrix
- Widths: 320, 375/390, 768, 1024, 1280, 1440, 1920.
- Zoom: 200% at 1280 wide (should behave like a 640 layout).
- Orientation: phone landscape (short height; check sticky headers and modals).
- Text: OS large text / Dynamic Type largest; WCAG 1.4.12 spacing bookmarklet.
- Input: touch only, keyboard only, mouse.
