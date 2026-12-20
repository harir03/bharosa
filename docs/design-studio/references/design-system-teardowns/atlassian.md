# Teardown: Atlassian Design System

Sources read: https://atlassian.design/ , https://atlassian.design/foundations/typography , https://atlassian.design/foundations/spacing , https://atlassian.design/foundations/grid . The colour page (https://atlassian.design/foundations/color-new) returned no content.

## Philosophy
"Better teamwork by design": one unified design language so every app feels cohesive and familiar. Typography principles: optimise for readability, create visual harmony, contextualise for different users.

## Typography
- Families: Atlassian Sans and Atlassian Mono for product; Charlie Sans for brand/marketing.
- Headings (bold, px size/line height): xxlarge 32/36, xlarge 28/32, large 24/28, medium 20/24, small 16/20, xsmall 14/20, xxsmall 12/16.
- Body (regular): large 16/24 (paragraph spacing 16), default 14/20 (12), small 12/16 (8). Metric styles 28/32, 24/28, 16/20. Code 12/20.
- rem units (1 rem = 16 px). One h1, no skipped levels. Regular for paragraphs, Medium in components, Bold sparingly. XXL/XL for marketing, XL/L for page titles, M for modals.

## Spacing
- 8 px base (`space.100`). Scale: 0, 2, 4, 6, 8, 12, 16, 20, 24, 32, 40, 48, 64, 80. Negative tokens -2 to -32 (prefer the Bleed primitive).
- Bands: 0-8 compact UI; 12-24 buttons and card internals; 32-80 page layout.

## Grid
- 320-479: 2 cols, 12 px gutter, 16 margin; 480-1023: 6 cols, 12/16; 1024+: 12 cols, 16 gutter, 32 margin.

## Colour
- Design-token based, semantic names (e.g. `elevation.surface.overlay`, `elevation.surface.hovered` seen on the home page). Full colour rules not verified from source; fetch failed.

## Component architecture
- Primitives (Stack, Bleed, text and heading components) plus tokens; Figma text styles mirror code tokens.

## Interaction patterns
Not covered by pages read.

## What is distinctive
Token names that read like sentences (`font.heading.medium`, `space.150`) and paragraph spacing built into body tokens.

## What to learn
- Name spacing tokens by multiplier of the base (100 = 8 px) so 150, 250 slot in later.
- Ship paragraph spacing with each body size.
- Assign heading sizes to contexts (marketing vs page title vs modal) in the docs.
