# Layout Systems

When to load: setting up spacing scales, grids, page widths, section rhythm, or deciding how content is grouped on a page.

Sources read:
- Carbon 2x Grid: https://www.carbondesignsystem.com/building-blocks/foundations/2x-grid
- Carbon Spacing: https://www.carbondesignsystem.com/building-blocks/foundations/spacing
- Atlassian Spacing: https://atlassian.design/foundations/spacing
- Atlassian Grid: https://atlassian.design/foundations/grid
- Fluent 2 Layout: https://fluent2.microsoft.design/layout
- Apple HIG Layout: https://developer.apple.com/design/human-interface-guidelines/layout
- Shopify app layout guidelines: https://shopify.dev/docs/apps/design-guidelines/layout
- Spectrum Spacing: https://spectrum.adobe.com/page/spacing/

## Spacing scales compared

| System | Base | Scale (px) |
|---|---|---|
| Carbon | 8 px mini unit ("2x") | 2, 4, 8, 12, 16, 24, 32, 40, 48, 64, 80, 96, 160 (`$spacing-01` to `-13`) |
| Atlassian | 8 px (`space.100`) | 0, 2, 4, 6, 8, 12, 16, 20, 24, 32, 40, 48, 64, 80 |
| Fluent 2 | 4 px | 0, 2, 4, 6, 8, 10, 12, 16, 20, 24, 28, 32, 36, 40, 48, 52, 56 (2, 6, 10 exist to align icons) |
| Shopify admin | 4 px grid | via `stack` component |

Atlassian usage bands: 0-8 px for compact UI (icon-to-text gaps, badge and input padding), 12-24 px for buttons and items inside cards, 32-80 px for page-level layout. Carbon: tokens do not change with screen size, but you may step down or up at breakpoints (e.g. `$spacing-05` at 1440 px, `$spacing-03` at 768 px).

## Grids compared

Carbon 2x Grid (columns / column px / padding / margin):
- Small 320 px: 4 cols / 80 / 16 / 0
- Medium 672 px: 8 / 80 / 16 / 16
- Large 1056 px: 16 / 64 / 16 / 16
- X-Large 1312 px: 16 / 80 / 16 / 16
- Max 1584 px: 16 / 96 / 16 / 24
- Gutter, when used: 32 px total. "For closely related content, consider a gutterless grid."

Atlassian main-content grid:
- 320-479 px: 2 cols, 12 px gutters, 16 px margins
- 480-1023 px: 6 cols, 12 / 16
- 1024 px and up: 12 cols, 16 px gutters, 32 px margins

Fluent 2 size classes: small 320-479, medium 480-639, large 640-1023, x-large 1024-1365, xx-large 1366-1919, xxx-large 1920+. Fluent recommends 12 columns because it divides into halves, thirds, fourths and sixths, and lists four grid types: baseline, column, manuscript (one text column, wide margins), modular.

Apple: decide layout by size class (compact or regular), not device type or orientation; respect safe areas; tvOS insets 60 pt top/bottom and 80 pt sides. visionOS: button centres at least 60 pt apart.

## Principles

### 1. One spacing scale, no magic numbers
- What: Carbon: avoid deviating from the scale "whenever possible".
- Apply: define 8-10 tokens and use only those. Review any value not on the scale.
- Mistake: 13 px, 17 px, 22 px from eyeballed mocks.

### 2. Inside smaller than between
- What: proximity groups (Spectrum: "Every spacing decision carries meaning"; closer elements are more associated).
- Apply: rule of three steps: element gap (4-8), group gap (16-24), section gap (48-96).
- Mistake: card padding equal to the gap between cards, so cards visually merge.

### 3. Keep density constant within a page
- What: Shopify: use looser spacing for low density and tighter for high density, but "Don't change density within a single page."
- Mistake: a roomy hero followed by a cramped feature grid and a roomy footer.

### 4. Choose a reading column
- Apply: prose at about 65 characters (see TYPOGRAPHY.md); marketing content container about 1120-1280 px; full-bleed only for visuals. (Container widths are a studio rule of thumb; Carbon's 1312 and 1584 px breakpoints are a sourced reference.)
- Mistake: text stretching across a 1920 px screen.

### 5. Containers only when they add meaning
- What: Shopify: most admin content sits in cards and paragraphs should not sit on the grey app background; that is for dense admin UIs. Fluent: space separates groups, reducing dividers.
- Apply: in product UIs, use cards for distinct units. On marketing pages, default to open sections; use cards only for repeated, comparable items.
- Mistake: every marketing section wrapped in a rounded, bordered, shadowed card.

### 6. Align to one edge
- What: Apple: "Align elements to make them easier to scan, and use indentation to convey hierarchy." People read indented items as subordinate.
- Apply: one left edge for headings, text and buttons in a section; indent only to show nesting.
- Mistake: centred heading, left-aligned body, right-aligned button.

### 7. Progressive disclosure
- What: Apple: too much content and too many choices make information harder to find; use disclosure, menus or nested views.
- Apply: show the 20% used 80% of the time (Pareto: https://lawsofux.com/pareto-principle/), put the rest one click away.

### 8. Keep functionality across sizes
- What: Apple: do not change functionality based on space; change how much is visible (tab bar becomes sidebar).
- Mistake: features that exist only on desktop.

## Section rhythm for long pages
- Alternate section types: statement (text only), proof (logos, numbers, quotes), demonstration (product visual), detail (grid of 3-6 items), close (single CTA).
- Keep vertical padding the same for all sections of the same type so the scroll feels regular.
- Cap a marketing home page at about 6-9 content sections before the footer (studio rule of thumb; Linear, Notion and Raycast sit around 8-11 including nav and footer, see DESIGN_REFERENCE_ANALYSIS.md).
- Grids: 3 columns for features (2 on tablet, 1 on mobile). Shopify: dashboards in 2 or 3 equal columns; settings as a thin left column (title + description) and a wider right column (form).
