---
name: responsive-design
description: Adapt layouts, type and media across screen sizes and inputs. Use when designing mobile and desktop versions, defining breakpoints, or fixing layouts that break at some width.
---
# Responsive design

## Purpose
One design that works from 320 px to wide desktop with the same features and a sensible reading order.

## When to invoke
Any new page; breakpoint planning; bug reports at specific widths; zoom or reflow failures.

## Load
- knowledge/RESPONSIVE_DESIGN.md
- knowledge/LAYOUT_SYSTEMS.md
- knowledge/ACCESSIBILITY.md

## Steps
1. Write the single-column order first (it is the DOM and screen-reader order).
2. Add breakpoints where content breaks (line length over about 75 characters, cards too narrow), not per device.
3. Choose the lightest technique per section: reposition, resize, reflow, show/hide, re-architect.
4. Clamp display type with `clamp()`; keep body in rem.
5. Plan media: `srcset`, art-directed crops, `aspect-ratio`.
6. Handle touch: no hover-only content, 44-48 px targets, safe areas, `100dvh`.
7. Use container queries for components that live in different column widths.

## Common mistakes
- Desktop first, then stacking in the wrong order.
- Removing features on mobile.
- Unclamped `vw` type.

## Quality bar
Works at 320 px with no sideways scroll, at 200% zoom, in landscape phone, with keyboard and touch.

## How to test
Run the test matrix in RESPONSIVE_DESIGN.md and screenshot each width.
