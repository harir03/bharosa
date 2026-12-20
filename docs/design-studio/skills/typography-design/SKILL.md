---
name: typography-design
description: Choose fonts and build or audit a type scale, line lengths and text styles. Use when setting up a new design, or when text looks cramped, shouty or hard to read.
---
# Typography design

## Purpose
Readable text and clear levels with as few styles as possible.

## When to invoke
New project setup; text readability complaints; more than 6 sizes on a page.

## Load
- knowledge/TYPOGRAPHY.md
- knowledge/ACCESSIBILITY.md

## Steps
1. Pick a family with good x-height, the weights you need and the scripts you ship.
2. Choose a scale (e.g. Spectrum 1.125 ratio from 14 px, or Carbon/Atlassian steps). Pick body (16 px marketing, 14-16 px product), small, and 2-3 headings.
3. Set line height: body about 1.5; headings about 1.15-1.3, tighter as they grow.
4. Cap prose at about 65ch (50-75 characters).
5. Sentence case; mono only for code and figures; tabular numbers where values change.
6. Define tokens in rem; test 200% zoom and WCAG 1.4.12 spacing.

## Common mistakes
- Light weights at small sizes.
- Uppercase mono labels everywhere.
- Full-width paragraphs on wide screens.
- Heading levels picked for looks, skipping levels.

## Quality bar
4-6 sizes per page, all on the scale; body passes 4.5:1; no line over 80 characters.

## How to test
Count distinct font sizes in the CSS of one page; measure a long line in characters; zoom to 200%.
