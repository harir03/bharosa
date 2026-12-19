---
name: ux-architecture
description: Structure flows, navigation and page content order. Use when planning a new flow, a page outline, onboarding, forms, or when users get lost.
---
# UX architecture

## Purpose
Decide what goes where and in what order before deciding how it looks.

## When to invoke
New flow or page; navigation changes; long pages; forms; any "users can't find X" report.

## Load
- knowledge/UX_PRINCIPLES.md
- knowledge/LAYOUT_SYSTEMS.md

## Steps
1. Write the primary task as a verb and object. One per screen.
2. List every piece of content and action; mark each must, should, could.
3. Order by importance; must items above the fold or first in the flow.
4. Move could items behind progressive disclosure (menu, tab, more link) or to the footer.
5. For long pages, pick section types (statement, proof, demo, detail, close) and cap the count.
6. Write labels in the user's words; verbs for actions, nouns for navigation.
7. Add empty, loading, error and success states for each step.
8. Walk the flow against the 10 heuristics.

## Common mistakes
- Equal weight for everything (no must/should/could).
- More than 2 hero CTAs (Hick's Law).
- Missing error and empty states.

## Quality bar
Every screen has one primary action; every step has all states; nav labels pass a "would a new user know?" test.

## How to test
Five-second test: show the outline or wireframe for 5 s; ask what the page is for and what to do next.
