---
name: interaction-design
description: Design how the interface responds: states, feedback, loading, errors, transitions and gestures. Use when specifying behaviour for a flow or component, or when an interface feels unresponsive or confusing.
---
# Interaction design

## Purpose
Every action gets a quick, clear response and every state is designed.

## When to invoke
Specifying a flow or component behaviour; "did it work?" complaints; designing loading and error handling.

## Load
- knowledge/INTERACTION_DESIGN.md
- knowledge/UX_PRINCIPLES.md

## Steps
1. List every user action on the screen.
2. For each, define the immediate response (under 100 ms), the result, and the failure case.
3. Apply the loading ladder: nothing under 100 ms, inline under 1 s, skeleton or progress 1-10 s, progress with estimate beyond.
4. Choose undo over confirm for reversible actions; specific confirmation for irreversible ones.
5. Define transitions only where they explain change; 100-250 ms, productive easing.
6. Add gesture alternatives (buttons) and keyboard paths.
7. Write reduced-motion behaviour.

## Common mistakes
- Spinners with no label for long waits.
- Confirm dialogs on everything.
- Animations that block input.

## Quality bar
Feedback within about 400 ms everywhere; every action has success and failure designed; INP 200 ms or less in build.

## How to test
Throttle network to slow 3G and click through; note any moment without feedback.
