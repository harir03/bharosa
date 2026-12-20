---
name: visual-quality-control
description: Final visual review of a design or build for hierarchy, spacing, type, colour, states and creative rules, with a ranked fix list. Use before any handoff or launch, or when asked "is this good?"
---
# Visual quality control

## Purpose
Catch what makes a page look busy, inconsistent or unfinished, and rank fixes.

## When to invoke
Before handoff, before launch, after big changes, or when a page "feels off".

## Load
- knowledge/DESIGN_QA.md
- knowledge/VISUAL_DESIGN.md
- knowledge/TYPOGRAPHY.md

## Steps
1. View at 1440, 768, 375; light and dark.
2. Blur test and greyscale test per viewport.
3. Count: accent elements per viewport (target 1), font sizes per page (4-6), off-scale spacing values (target 0), border/card nesting levels (target 1).
4. Check creative rules: decoration has a job, no trend glass or gradients, not every section a card, reduced motion.
5. Check states for every interactive element.
6. Run the DESIGN_QA.md checklist; rank P0, P1, P2.
7. Report with screenshots and one fix per issue.

## Common mistakes
- Subjective notes ("make it pop") with no fix.
- Reviewing one width only.
- Ignoring empty, error and loading states.

## Quality bar
No P0 or P1 open; counts within target; report lists fix, location and owner.

## How to test
A second reviewer runs the same checklist on the fixed version and finds no P0/P1.
