# Teardown: Material Design 3 (Google)

Source status: https://m3.material.io/ renders only with JavaScript; every page I tried returned "This website requires JavaScript". I used official Google sources that did load:
- material-web docs, color: https://github.com/material-components/material-web/blob/main/docs/theming/color.md
- material-web docs, typography: https://github.com/material-components/material-web/blob/main/docs/theming/typography.md
- material-web docs, elevation: https://github.com/material-components/material-web/blob/main/docs/components/elevation.md
- Android colour guide (M3): https://developer.android.com/design/ui/mobile/guides/styles/color
- Google accessibility help, touch targets: https://support.google.com/accessibility/android/answer/7101858

## Philosophy
Personal, adaptive, expressive: colour can come from the user (dynamic colour from wallpaper since Android 12, API 31), and everything is expressed as roles and tokens.

## Typography
- Five roles, each in Large, Medium, Small: Display, Headline, Title, Body, Label (15 styles). Tokens like `--md-sys-typescale-body-medium-size`.
- Commonly cited values: Display Large 57/64, Headline Large 32/40, Title Large 22/28, Body Large 16/24, Body Medium 14/20, Label Large 14/20, Label Small 11/16 (not verified from source; fetch failed).

## Spacing
- 4 dp / 8 dp grid is the usual reading (not verified from source; fetch failed).
- Touch targets 48x48 dp, separated by 8 dp or more (Google accessibility help, verified).

## Colour
- Roles describe use, not hue ("on-primary rather than on-blue").
- Source colour -> five key colours (primary, secondary, tertiary, neutral, neutral variant) -> tonal palettes in HCT (hue 0-360, chroma up to about 120, tone = luminance).
- Every role has an `on-` pair with accessible contrast; container/on-container pairs.
- Surface family: surface, surface-dim, surface-bright, surface-container-lowest, -low, -container, -high, -highest; outline, outline-variant.
- Provide a static fallback scheme; otherwise the baseline purple is used.

## Component architecture
- Web components (`md-*`) themed only through `--md-sys-*` tokens. Elevation level 0-5 via `--md-elevation-level`; M3 expresses elevation largely through surface tone (surface-container steps) rather than shadow alone (role names verified; tone-to-level mapping not verified, fetch failed).

## Interaction patterns
State layers (hover, focus, pressed overlays) and motion tokens exist (not verified from source; fetch failed).

## What is distinctive
Algorithmic colour (HCT, dynamic colour) and a fully role-based token vocabulary.

## What to learn
- Name colours by role with an `on-` partner for every fill.
- Use tonal surface steps for depth in dark mode instead of heavy shadows.
- Always ship a static fallback palette.
