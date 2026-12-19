# Teardown: Adobe Spectrum (Spectrum 2)

Sources read: https://spectrum.adobe.com/ , https://spectrum.adobe.com/foundations/attention-hierarchy , https://spectrum.adobe.com/foundations/typography/typography-system , https://spectrum.adobe.com/page/typography/ , https://spectrum.adobe.com/page/spacing/ , https://spectrum.adobe.com/page/color-system/

## Philosophy
One connected system across Adobe products. Core Spectrum 2 concept: **attention hierarchy**, typographic hierarchy extended to all UI. Manage signal to noise: "High attention elements should be used sparingly and selectively"; "only one element or group of elements should have high attention on a page." Contrast and elevation are high-attention tools.

## Typography
- Adobe Clean Spectrum VF (variable) on all platforms; renders about a size smaller than SF Pro, Segoe or Roboto at the same px.
- Major Second scale (ratio 1.125) from 14 px base: 10, 11, 12, 14, 16, 18, 20, 22, 25, 28, 32, 36, 40, 45, 51, 58, 65, 73.
- Line height: web headings about 115-130% (shrinking with size, even px values); body and code 150%; CJK body 170%.
- ExtraBold is the heaviest for most uses; Black only for headings 18 px+. Underline only for links. Start with one t-shirt size per style (Heading M + Title M + Body M).

## Spacing
- Principles: relational, proportional, perceptual. Negative space creates calm; less of it raises cognitive load. Layout spacing and component spacing scale at different rates. Numeric scale not on the page read (not verified from source).

## Colour
- 15 hues x 16 steps (100-1600), generated in Leonardo to target contrast ratios (1.06:1 to 19.5:1).
- Background layers (gray-75, 100, 200) for hierarchy; colour backgrounds sparingly.
- Do not create colours; do not modify tokens with colour functions (no `lighten()`); do not use colour alone; two-tone pairs need labels.

## Component architecture
- Docs tied to source: component pages have live playgrounds connected to the repositories (React and Web Components in beta).

## Interaction patterns
- Accent colour reserved for the most timely action; a selected nav item should not use accent if it competes with the primary action.

## What is distinctive
Attention hierarchy as a named, system-wide rule, and contrast-generated colour scales.

## What to learn
- Run an "attention budget" on every screen: one high-attention element.
- Generate colour ramps from target contrast, not from eyeballed lightness.
- Use a modular type ratio and stick to it.
