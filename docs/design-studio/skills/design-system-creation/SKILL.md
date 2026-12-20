---
name: design-system-creation
description: Create a small, documented design system (tokens, type, colour, spacing, core components, rules) for a product. Use when a product has no system or several inconsistent ones.
---
# Design system creation

## Purpose
One source of truth that makes the next screen faster and more consistent than the last.

## When to invoke
New product; second or third screen built with copied styles; before scaling a team.

## Load
- knowledge/TYPOGRAPHY.md
- knowledge/COLOUR_SYSTEMS.md
- knowledge/LAYOUT_SYSTEMS.md
- references/design-system-teardowns/ (read 2 teardowns closest to the product: Carbon or Atlassian for dense product UI, Geist or Spectrum for developer or creative tools)

## Steps
1. Audit what exists: list every colour, size, radius, shadow and spacing value in use.
2. Collapse to tokens: one spacing scale (4 or 8 px base), 4-6 type styles, role-based colours, 2-3 radii, 2-3 elevations.
3. Name tokens in two layers: global values, alias roles.
4. Build the core 8 components: button, link, input, select, checkbox/radio, card, modal, toast. Each with full states.
5. Write rules, not just specs: one primary per view, status colours only for status, density constant per page.
6. Document each token and component with do/do not and accessibility notes.
7. Version it; changes go through review.

## Common mistakes
- Starting with 40 components and no tokens.
- Copying a big system's whole scale when the product needs a third of it.
- No usage rules, so components get misused.

## Quality bar
Every value on screens maps to a token; core components pass DESIGN_QA.md.

## How to test
Rebuild one existing screen only with system parts; list anything you had to invent; that list is the backlog.
