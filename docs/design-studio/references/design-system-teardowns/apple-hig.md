# Teardown: Apple Human Interface Guidelines

Sources read (Markdown versions of the HIG pages, Dec 2026): https://developer.apple.com/design/human-interface-guidelines/design-principles , .../layout , .../typography , .../accessibility , .../motion

## Philosophy
Eight principles (reintroduced June 8, 2026): Purpose ("Make something meaningful"), Agency ("Let people do things their own way"), Responsibility, Familiarity, Flexibility, Simplicity ("every element earning its place"; "Simplicity isn't minimalism"), Craft, Delight ("Don't mistake delight for decoration").

## Typography
- Platform defaults / minimums: iOS 17/11 pt, macOS 13/10, tvOS 29/23, visionOS 17/12, watchOS 16/12.
- iOS text styles at default Large size (size/leading pt): Large Title 34/41, Title 1 28/34, Title 2 22/28, Title 3 20/25, Headline 17/22 semibold, Body 17/22, Callout 16/21, Subhead 15/20, Footnote 13/18, Caption 1 12/16, Caption 2 11/13.
- Avoid Ultralight, Thin, Light weights; prefer Regular to Bold. Avoid tight leading for 3+ lines.
- Support Dynamic Type; aim for 200% enlargement (140% on watchOS).

## Spacing and layout
- Order by importance, top and leading side first; align to scan; indent for hierarchy.
- Size classes (compact/regular), not device type, decide layout. Respect safe areas.
- tvOS safe inset 60 pt top/bottom, 80 pt sides; visionOS button centres 60 pt apart.

## Colour
- Prefer system colours (they adapt to Increase Contrast and dark mode).
- Contrast reading from WCAG AA: up to 17 pt 4.5:1; 18 pt 3:1; bold 3:1. Check both appearances.
- Pair colour with shape or icon.

## Component architecture
- System components first; they carry motion, accessibility and adaptivity for free. Liquid Glass material separates controls from content; scroll edge effects instead of solid bars.

## Interaction patterns
- Targets: iOS 44x44 pt default, 28x28 minimum; macOS 28/20; tvOS 66/56; visionOS 60/28. Padding about 12 pt around bezeled, 24 pt around borderless controls.
- Motion: purposeful, brief, precise, cancellable; avoid motion on frequent interactions; with Reduce Motion, replace movement with fades and avoid animating blur and depth.
- Gestures always have a button alternative. Minimise auto-dismissing UI.

## What is distinctive
Platform-specific numbers for every device class, and principles that explicitly warn against decoration and gratuitous motion.

## What to learn
- Write your own default/minimum table for each platform you ship.
- Use "every element earns its place" as a review question.
- Treat reduced motion as a designed variant, not an off switch.
