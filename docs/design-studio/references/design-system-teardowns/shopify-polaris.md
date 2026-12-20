# Teardown: Shopify Polaris

Source status: https://polaris.shopify.com/ and polaris-react.shopify.com now redirect to https://shopify.dev/docs/api/polaris ("Shopify's unified UI framework built on web components"). Token pages (space, font) redirect there too, so token values could not be read. I read:
- https://shopify.dev/docs/api/polaris
- App visual design: https://shopify.dev/docs/apps/design/visual-design.md
- App layout: https://shopify.dev/docs/apps/design-guidelines/layout

## Philosophy
Apps should feel native to the Shopify admin: consistency with admin patterns over app branding. Branding is expressed "lightly, mainly through imagery and illustration".

## Typography
- Use the Text component. Current page title is the largest heading. Headings distinct via bold, size or both; never underline headings; never use colour alone for heading hierarchy.
- Token values (font sizes, line heights) not verified from source; fetch redirected.

## Spacing and layout
- Admin uses a 4 px spacing grid; use the `stack` component.
- Loose spacing for low density, tight for high density; "Don't change density within a single page."
- Single column by default; dashboards at `large` width in 2-3 equal columns; settings pattern = thin left column (title, description) + wide right column (form).
- Content sits in cards/sections; no paragraphs directly on the grey background.

## Colour
- Most text neutral (black or dark grey). Green = positive/complete (not for attention); yellow = paused/non-urgent; orange = in progress/needs attention (strongest non-blocking); red = blocked/error only.
- Do not use status colours to distinguish categories; use neutral chips.
- Text contrast at least 4.5:1.

## Component architecture
- Web components with slots (`page`, `aside`, `section` with `heading` property, `grid`, `table`, Index table pattern).
- Cards with interactive elements: at most one primary action. Tables: at most one severity signal per row; row actions as tertiary/icon buttons or a menu, no primary buttons.

## Interaction patterns
- Icons paired with text; consistent icon use in repeated elements.

## What is distinctive
Unusually strict, merchant-centred semantics for status colours, and explicit density rules.

## What to learn
- Write a status-colour contract and forbid decorative use.
- One primary action per card; one severity signal per row.
- Keep density constant per page.
- App icon spec: 1200x1200 px, artwork in 750-900 px, 75 px clear margin.
