# UI Studio knowledge base

A reusable UI/UX knowledge base for a product designer agent. Researched from official sources in December 2026; every number in the knowledge files sits next to the URL it came from, and anything not confirmed from a source is marked "(not verified from source; fetch failed)" or "studio rule of thumb".

## Layout
```
ui-studio/
  README.md                       this file
  knowledge/                      principles + numbers, 3-8 KB each
  references/design-system-teardowns/   8 system teardowns, about 2-3 KB each
  skills/<name>/SKILL.md          16 task playbooks, about 1.5 KB each
```

## How to use it
1. Pick the skill that matches the task (table below) and read its SKILL.md.
2. Load only the knowledge files that skill lists. Do not load everything.
3. Use teardowns when you need a second opinion on a number or a model to follow.
4. Finish every piece of work with visual-quality-control (and accessibility-audit for anything shipping).

## Which skill for which task

| Task | Skill |
|---|---|
| Starting something new, unclear brief | design-research |
| "We like this site", choosing a direction | reference-analysis, then creative-direction |
| Flows, page outline, navigation, forms | ux-architecture |
| Page feels busy or the CTA is missed | visual-hierarchy |
| Fonts, type scale, readability | typography-design |
| Palette, dark mode, contrast, status colours | colour-system-design |
| Reusable component spec | component-architecture |
| Building a system from scattered styles | design-system-creation |
| Mobile/desktop, breakpoints | responsive-design |
| States, feedback, loading, errors | interaction-design |
| Small polished moments (toggle, copy, like) | microinteractions |
| Icons, illustration, screenshots, charts | visual-graphics |
| "Is it accessible?" | accessibility-audit |
| Turning a design into code | frontend-implementation |
| Final review before handoff or launch | visual-quality-control |

## Knowledge files, when to load

| File | Load when |
|---|---|
| VISUAL_DESIGN.md | deciding look, emphasis, decoration; diagnosing "overwhelming" (has the causes and fixes table) |
| UX_PRINCIPLES.md | flows, IA, heuristics, Laws of UX; also has a "Why interfaces feel overwhelming" table for flow causes |
| TYPOGRAPHY.md | fonts, scales, line length and height |
| COLOUR_SYSTEMS.md | palettes, tokens, themes, contrast |
| LAYOUT_SYSTEMS.md | spacing scales, grids, section rhythm |
| INTERACTION_DESIGN.md | states, timing, motion, reduced motion |
| VISUAL_ASSETS.md | icons, imagery, illustration, charts |
| ACCESSIBILITY.md | WCAG 2.2 numbers and platform target sizes |
| RESPONSIVE_DESIGN.md | breakpoints, fluid type, touch, test matrix |
| PERFORMANCE.md | Core Web Vitals and design choices that affect them |
| DESIGN_QA.md | final checklist and report format |
| DESIGN_REFERENCE_ANALYSIS.md | method for analysing references; notes on Linear, Stripe, Vercel, Raycast, Apple, Notion |

## Teardowns
apple-hig, material-3, shopify-polaris, atlassian, fluent-2, adobe-spectrum, ibm-carbon, vercel-geist. Each covers philosophy, typography, spacing, colour, component architecture, interaction patterns, what is distinctive, what to learn. Pick the closest: Carbon or Atlassian for dense product UI, Polaris for admin-style apps, Geist for developer tools, Spectrum for creative tools, Apple and Material for native mobile, Fluent for cross-platform.

## House creative rules
- One focal point per viewport; one accent element.
- Decoration must have a job (explain, guide, brand, separate).
- No glassmorphism or gradients just for trend.
- Not every section is a rounded card.
- Respect prefers-reduced-motion; motion only explains change.
- Describe references as principles; never copy designs.

## Source gaps (known)
- m3.material.io needs JavaScript; Material type sizes are unverified (roles and colour tokens verified from Google's material-web docs).
- Polaris docs now redirect to shopify.dev; token values unverified, guidelines verified from shopify.dev app design pages.
- Atlassian colour page returned no content.
- WCAG quick reference was truncated past 2.4.4; 2.4.11, 2.4.13 and 2.5.8 were verified from their Understanding pages; 2.4.7, 2.5.5, 3.3.7, 3.3.8 are from memory and marked.
- Mobbin, Dribbble and Behance are sign-in gated; public marketing sites were analysed instead.

Keep edits small; re-read a file before changing it; add the source URL next to any new number.
