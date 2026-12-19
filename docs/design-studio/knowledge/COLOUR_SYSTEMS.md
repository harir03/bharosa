# Colour Systems

When to load: building a palette, naming colour tokens, setting up light and dark themes, choosing status colours, or checking contrast.

Sources read:
- WCAG 2.2 quick reference (1.4.1, 1.4.3, 1.4.6, 1.4.11): https://www.w3.org/WAI/WCAG22/quickref/
- Apple HIG Accessibility (contrast table): https://developer.apple.com/design/human-interface-guidelines/accessibility
- Carbon Color: https://www.carbondesignsystem.com/building-blocks/foundations/color
- Geist Colors: https://vercel.com/geist/colors
- Spectrum Color system: https://spectrum.adobe.com/page/color-system/
- Fluent 2 Color: https://fluent2.microsoft.design/color
- Material colour roles (material-web docs): https://github.com/material-components/material-web/blob/main/docs/theming/color.md
- Android colour guide (M3): https://developer.android.com/design/ui/mobile/guides/styles/color
- Shopify app visual design: https://shopify.dev/docs/apps/design/visual-design.md

## Contrast numbers

| Requirement | Value | Level | Source |
|---|---|---|---|
| Normal text | 4.5:1 | AA (1.4.3) | WCAG |
| Large text (18 pt, or 14 pt bold; about 24 px / 18.66 px bold) | 3:1 | AA | WCAG |
| Enhanced text | 7:1 normal, 4.5:1 large | AAA (1.4.6) | WCAG |
| UI components and meaningful graphics vs adjacent colour | 3:1 | AA (1.4.11) | WCAG |
| Colour as only signal | Not allowed | A (1.4.1) | WCAG |
| Apple's AA reading | Up to 17 pt: 4.5:1; 18 pt+: 3:1; bold any size: 3:1 | guidance | Apple HIG |
| Carbon's simplification | below 24 px: 4.5:1; above 24 px: 3:1; focus states 3:1 | guidance | Carbon |
| Fluent's large text | above 18.5 px bold or 24 px regular | guidance | Fluent typography |

Note: Apple's "bold any size: 3:1" row is looser than WCAG, which only relaxes bold text at 14 pt and up. Use WCAG when they differ. Disabled controls are exempt from WCAG contrast (Carbon states this), but still make them readable.

## How the big systems structure colour

- **Role, not hue.** Android/M3: "Color roles refer to the color's use, rather than the color's hue. For example, on-primary rather than on-blue." Carbon tokens follow element + role + state (`$text-secondary`, `$background-hover`). Atlassian tokens read like `color.background.brand.bold` (structure from atlassian.design token names; the colour page itself did not load, so treat details as not verified).
- **Pairs.** M3 roles come in pairs: every role has an `on-` colour with accessible contrast (`primary` / `on-primary`, `primary-container` / `on-primary-container`). Surface roles: surface, surface-dim, surface-bright, surface-container-lowest, -low, -container, -high, -highest, plus outline and outline-variant (material-web color.md).
- **Two token layers.** Fluent: global tokens carry no context; alias tokens add context, so people pick by meaning, not hex. Carbon: token names stay the same across themes while values change.
- **Neutral first.** Carbon: blue is the primary action colour, other colours used sparingly, neutral grey dominant. Fluent: neutrals form the structure; brand colour on buttons, CTAs and selected states only, because large brand surfaces "dilute a hierarchy".
- **Step scales with jobs.** Geist uses 10 steps per hue (100-1000): 100 default component background, 200 hover background, 300 active background, 400 default border, 500 hover border, 600 active border, 700 high-contrast background, 800 hover high-contrast, 900 secondary text and icons, 1000 primary text and icons. Spectrum uses 16 steps (100-1600) across 15 hues, generated to target contrast ratios (1.06:1 to 19.5:1) with its Leonardo tool.
- **State by steps.** Carbon: hover = half step, selected = one full step, active = two full steps (lighter in dark ranges, darker in light ranges). Fluent: components darken from rest to hover to selected; focus keeps colour and thickens the stroke.
- **Layering for depth.** Carbon light themes alternate White and Gray 10 layers; dark themes step lighter from the background (Gray 100 -> 90 -> 80 -> 70). Do not put components darker than the background in dark themes.

## Principles

### 1. Start with 1 accent + neutrals + 4 status colours
- Apply: brand/accent for primary actions and selection; a 10-12 step neutral ramp for everything else; success, warning, danger, info each with a subtle background and a strong foreground.
- Mistake: a 7-colour brand palette used decoratively across sections.

### 2. Status colours mean status only
- What: Shopify: green = positive or complete (not to attract attention), yellow = paused or non-urgent, orange = in progress or needs attention, red = blocked or error only; do not use status colours to tell categories apart. Fluent: semantic colours "should always convey important information", never decoration.
- Mistake: red "Sale" banners next to red error states.

### 3. Never colour alone
- Apply: pair colour with an icon, label or shape (Apple's example: green circle with a check vs red octagon with an X). Red-green and blue-orange are hard pairs for colour-blind users (Apple HIG).
- Mistake: chart lines told apart only by hue; required fields shown only in red.

### 4. Design dark mode as its own theme
- Apply: re-map tokens, do not invert. Reduce saturation of large accent areas; elevate with lighter surfaces, not shadows. Fluent notes shared colours shift saturation and brightness in dark mode to reduce eye strain. Spectrum notes a slightly thinner weight may read better in dark mode. Check contrast in both themes (Apple).
- Mistake: pure #000 background with pure #fff body text and saturated brand blue links that vibrate.

### 5. Do not compute colours ad hoc
- What: Spectrum: do not modify tokens with colour functions (rejects `lighten($blue-300, 15%)`); use defined steps.
- Mistake: `opacity: 0.6` on text to make it secondary, which breaks contrast on images and coloured backgrounds. Geist: default to solid gray; use alpha only where the background must show through (overlays, shadows).

### 6. Gradients and glows need a job
- Apply: a gradient can signal a brand moment or a direction; it should never sit behind body text. Test text contrast at the worst point of the gradient.
- Mistake: gradient text for every heading.

## Minimal token set to start a project
```
--color-bg, --color-bg-subtle
--color-surface, --color-surface-raised, --color-overlay
--color-border, --color-border-strong
--color-text, --color-text-secondary, --color-text-disabled, --color-text-on-accent
--color-accent, --color-accent-hover, --color-accent-active, --color-accent-subtle
--color-success | warning | danger | info  (+ -subtle, -text)
--color-focus
```
Test each text/background pair at 4.5:1 and each border/icon that carries meaning at 3:1, in light and dark.
