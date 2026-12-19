---
name: component-architecture
description: Define components with clear anatomy, variants, states, tokens and accessibility. Use when building or reviewing a reusable component or a component library.
---
# Component architecture

## Purpose
Components that are consistent, themeable and complete, so pages are assembled, not redrawn.

## When to invoke
Creating a new component; a component has drifted into many one-off versions; handoff to code.

## Load
- knowledge/INTERACTION_DESIGN.md
- knowledge/ACCESSIBILITY.md
- knowledge/LAYOUT_SYSTEMS.md

## Steps
1. Check whether an existing component (or platform control) already does it.
2. Write anatomy: named parts (container, label, icon, helper text).
3. Define variants by purpose (primary, secondary, tertiary; not "blue", "grey").
4. Define sizes on the spacing scale; minimum target 24 x 24 CSS px, studio default 44.
5. Define all states: default, hover, focus-visible, pressed, selected, disabled, loading, error.
6. Bind every visual value to a token; no hex or px literals.
7. Write accessibility: role, name, keyboard behaviour, focus order, screen-reader text.
8. Document do and do not, with one usage rule (e.g. at most one primary per card).

## Common mistakes
- Variants named by colour.
- Missing focus and loading states.
- Props for every edge case instead of composition (slots).

## Quality bar
Every state designed; every value tokenised; keyboard and screen reader behaviour written.

## How to test
Render the state matrix (variants x sizes x states) on one page in both themes; tab through it.
