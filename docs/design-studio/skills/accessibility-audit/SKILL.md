---
name: accessibility-audit
description: Audit a design or build against WCAG 2.2 AA plus platform target sizes, and report issues with fixes. Use before handoff, before release, or when asked if something is accessible.
---
# Accessibility audit

## Purpose
Find and rank barriers with the exact criterion and a concrete fix.

## When to invoke
Before handoff or release; after a redesign; on request.

## Load
- knowledge/ACCESSIBILITY.md
- knowledge/DESIGN_QA.md

## Steps
1. Scope: pages, states, themes, widths.
2. Contrast: text 4.5:1 (large 3:1), UI and meaningful graphics 3:1, in all themes and states.
3. Keyboard: tab order, visible focus, focus not hidden by sticky UI (2.4.11), no traps.
4. Targets: at least 24 x 24 CSS px (2.5.8) or spaced; flag under 44 on touch.
5. Reflow and resize: 320 px wide, 200% zoom, 1.4.12 text spacing.
6. Structure: headings, landmarks, labels, alt text, button vs link.
7. Motion: reduced motion respected; nothing flashes over 3 per second; autoplay over 5 s pausable.
8. Colour alone: errors, charts, status.
9. Report each issue: SC number, level, where, impact, fix.

## Common mistakes
- Checking only light mode or default state.
- Automated scan only (catches a minority of issues).
- Reporting without a fix.

## Quality bar
Zero A/AA failures on the main task; every issue has SC, location and fix.

## How to test
Re-run steps 2-8 on fixed items; complete the main task with keyboard only and with a screen reader.
