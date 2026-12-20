---
name: microinteractions
description: Design small single-purpose interactions (toggle, like, copy, add to cart, inline validation) with trigger, rules, feedback and loops. Use when polishing a component's feel.
---
# Microinteractions

## Purpose
Make small moments clear and satisfying without slowing anyone down.

## When to invoke
Polishing a component; a frequent action feels dead or unclear; designing a success moment (peak-end).

## Load
- knowledge/INTERACTION_DESIGN.md
- knowledge/ACCESSIBILITY.md

## Steps
1. Name the trigger (user action or system event).
2. Define the rule (what happens, what cannot happen).
3. Define feedback: visual change of the control itself first (pressed, checked, copied), then optional motion.
4. Pick a duration from a short list (e.g. Carbon 70, 110, 150, 240 ms) and productive easing.
5. Define loops and modes: what happens on repeat, on error, offline.
6. Write the reduced-motion version (state change without movement).
7. Write screen-reader feedback (live region text, e.g. "Copied").

## Common mistakes
- Celebration animation on a frequent action (Apple: avoid motion on frequent interactions).
- Feedback only through motion or colour.
- Over 400 ms for a micro response.

## Quality bar
Understandable with motion off and with a screen reader; never delays the next action.

## How to test
Repeat the action 20 times quickly; it should never feel slow or block. Repeat with reduced motion and a screen reader.
