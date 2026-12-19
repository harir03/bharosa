# Teardown: IBM Carbon

Sources read: https://www.carbondesignsystem.com/ , .../building-blocks/foundations/2x-grid , .../spacing , .../typography , .../typography/type-sets , .../color , .../motion

## Philosophy
Open source system built on the IBM Design Language; working code, design tools and guidelines, "built by the community, for the community". Two moods everywhere: **productive** (efficient, for product) and **expressive** (dramatic, for marketing and editorial).

## Typography
- IBM Plex Sans, Serif, Mono. Light, Regular, SemiBold for digital; SemiBold "should not be used for long text"; italics only for emphasis and titles.
- Scale formula from 12 px: Xn = Xn-1 + {INT[(n-2)/4] + 1} x 2, giving 12, 14, 16, 18, 20, 24, 28, 32, 36, 42, 48, 54, 60, 68, 76, 84, 92.
- Type sets (px): body-01 14/20 (+0.16), body-02 16/24, body-compact-01 14/18, heading-01 14/20 600, heading-02 16/24 600, heading-03 20/28, heading-04 28/36, heading-05 32/40, heading-06 42/50 light, heading-07 54/64 light, label-01 12/16 (+0.32).
- Productive headings fixed; expressive headings responsive.

## Spacing and grid
- 8 px mini unit ("2x": sizes divide or multiply by two).
- Spacing tokens: 2, 4, 8, 12, 16, 24, 32, 40, 48, 64, 80, 96, 160. Avoid off-scale values.
- Breakpoints: sm 320 (4 cols), md 672 (8), lg 1056 (16), xlg 1312 (16), max 1584 (16); padding 16; gutter 32 when used; gutterless for related content.

## Colour
- Themes: White, Gray 10 (light); Gray 90, Gray 100 (dark). Blue is the action colour; grey dominant.
- Tokens element + role + state (`$text-secondary`, `$background-hover`); names constant across themes.
- Layering: light themes alternate White/Gray 10; dark themes step lighter per layer.
- States: hover half step, selected one step, active two steps; focus 2 px (Blue 60 light, White dark), 3:1.
- Contrast simplification: under 24 px 4.5:1, over 24 px 3:1.

## Motion
Durations 70, 110, 150, 240, 400, 700 ms; productive standard easing cubic-bezier(0.2, 0, 0.38, 0.9), expressive cubic-bezier(0.4, 0.14, 0.3, 1).

## What is distinctive
Mathematical rigour (grid, type formula, state step rules) and the productive/expressive split.

## What to learn
- Define state colours as step offsets, not new hexes.
- Separate product type from marketing type.
- Keep motion durations to a short named list.
