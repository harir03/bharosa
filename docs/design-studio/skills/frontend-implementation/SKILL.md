---
name: frontend-implementation
description: Turn a design into production HTML/CSS/JS that keeps the tokens, states, accessibility and performance of the design. Use when building or reviewing a front-end implementation of a design.
---
# Front-end implementation

## Purpose
Ship code that matches the design and keeps its quality under real conditions.

## When to invoke
Building a page or component from a design; reviewing a pull request for design fidelity.

## Load
- knowledge/RESPONSIVE_DESIGN.md
- knowledge/ACCESSIBILITY.md
- knowledge/PERFORMANCE.md
- knowledge/INTERACTION_DESIGN.md

## Steps
1. Define tokens as CSS custom properties (colour roles, spacing, type, radii, motion); no literals in components.
2. Semantic HTML first: landmarks, headings in order, `button` vs `a`, labelled inputs.
3. Mobile-first CSS; clamp display type; rem for text; container queries for components.
4. Implement all states including `:focus-visible`, disabled, loading, error.
5. Motion with transform/opacity; a `prefers-reduced-motion` block.
6. Media: width/height or aspect-ratio, srcset, lazy-load below the fold, preload the LCP image.
7. Fonts: variable, subset, `font-display: swap`, metric-matched fallback.
8. Measure: Lighthouse mobile, keyboard pass, 320 px and 200% zoom.

## Common mistakes
- `outline: none` without a replacement.
- Divs with click handlers.
- Layout shift from late images or banners.
- Hard-coded colours that break dark mode.

## Quality bar
LCP within 2.5 s, CLS 0.1 or less, INP 200 ms or less (web.dev); zero AA failures; tokens only.

## How to test
Lighthouse mobile; axe or similar plus a manual keyboard pass; visual diff against the design at 375, 768, 1440.
