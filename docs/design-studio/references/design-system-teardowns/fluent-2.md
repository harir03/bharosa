# Teardown: Microsoft Fluent 2

Sources read: https://fluent2.microsoft.design/ (home page had little content), https://fluent2.microsoft.design/design-principles , https://fluent2.microsoft.design/typography , https://fluent2.microsoft.design/layout , https://fluent2.microsoft.design/color

## Philosophy
Four principles: Natural on every platform (adapt to the device, build on what people know); Built for focus (reduce clutter, do not get in the way); One for all, all for one (inclusive); Unmistakably Microsoft (shared signature elements).

## Typography
- Per-platform ramps in the native font: Segoe UI (web), Segoe UI Variable (Windows), SF Pro (iOS/macOS), Roboto (Android).
- Web ramp (px size/line height): Caption 2 10/14, Caption 1 12/16, Body 1 14/20, Subtitle 2 16/22, Subtitle 1 20/26, Title 3 24/32, Title 2 28/36, Title 1 32/40, Large Title 40/52, Display 68/92. Strong/Stronger variants add Semibold/Bold.
- Sentence case; avoid all caps ("difficult to read"). Left-align LTR, centre only small copy, never right-align long LTR blocks.
- Contrast 4.5:1 standard, 3:1 large (large = above 18.5 px bold or 24 px regular).

## Spacing and layout
- 4 px base. Ramp: 0, 2, 4, 6, 8, 10, 12, 16, 20, 24, 28, 32, 36, 40, 48, 52, 56 (2/6/10 exist to align icons).
- Size classes: 320-479, 480-639, 640-1023, 1024-1365, 1366-1919, 1920+.
- 12-column grids recommended; grid types: baseline, column, manuscript, modular.
- Space separates groups and reduces dividers; more surrounding space draws more focus.
- Leave room for 44x44 (iOS, web) and 48x48 (Android) targets.
- Five responsive techniques: reposition, resize, reflow, show/hide, re-architect.

## Colour
- Neutral palette = structure; shared palette = recognition (avatars, badges), used sparingly; semantic colours = meaning, never decoration; brand palette = identity on buttons, CTAs, selected states. Large brand surfaces "dilute a hierarchy".
- Global tokens (no context) -> alias tokens (context).
- States: darken rest -> hover -> selected; focus keeps colour, thickens stroke (Windows reverses: lightens).

## Component architecture
- Components per platform (React web, iOS, Android, Windows) sharing tokens; Figma plugins for focus order and contrast checking.

## Interaction patterns
Focus by stroke thickness; state by tonal shift.

## What is distinctive
Native-font ramps for every platform instead of one brand font everywhere, and an explicit warning against over-using brand colour.

## What to learn
- Keep brand colour to actions and selection.
- Separate global and alias tokens.
- Use space before dividers.
