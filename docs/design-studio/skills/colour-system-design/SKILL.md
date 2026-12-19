---
name: colour-system-design
description: Build or audit a colour token system with light and dark themes, states and status colours. Use when setting up a product palette or fixing contrast and colour misuse.
---
# Colour system design

## Purpose
A small, role-based palette where every token has one job and every pair passes contrast.

## When to invoke
New project; adding dark mode; "colours feel random"; contrast failures.

## Load
- knowledge/COLOUR_SYSTEMS.md
- knowledge/ACCESSIBILITY.md

## Steps
1. Choose one accent and a 10-12 step neutral ramp; generate steps to target contrast, not by eye.
2. Assign jobs per step (Geist-style: bg, hover, active, border, hover border, strong bg, secondary text, primary text).
3. Add status colours with fixed meanings (success, warning, danger, info), each with subtle and strong variants.
4. Name tokens by role (`text-secondary`, `bg-hover`), two layers: global values, alias roles.
5. Define states as step offsets (hover, active, selected) and a focus colour at 3:1.
6. Map a dark theme separately; lighter surfaces for elevation.
7. Test every text pair 4.5:1, every meaningful border or icon 3:1, in both themes.

## Common mistakes
- Opacity for secondary text.
- Status colours used for decoration or categories.
- Inverting light theme to make dark theme.

## Quality bar
Every token has a documented job; zero contrast failures; nothing relies on colour alone.

## How to test
Contrast-check the token pair table; view the UI in greyscale; switch theme and re-check.
