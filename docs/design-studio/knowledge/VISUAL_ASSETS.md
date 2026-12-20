# Visual Assets

When to load: choosing or briefing icons, illustrations, product screenshots, photography, app icons, charts, or any decoration on a page.

Sources read:
- Shopify app visual design (icons, illustrations, app icon spec): https://shopify.dev/docs/apps/design/visual-design.md
- Apple HIG Typography (SF Symbols weight matching) and Layout (background artwork): https://developer.apple.com/design/human-interface-guidelines/typography , https://developer.apple.com/design/human-interface-guidelines/layout
- Apple HIG Accessibility (shapes plus colour, captions): https://developer.apple.com/design/human-interface-guidelines/accessibility
- Spectrum Color system (two-tone, categorical colour): https://spectrum.adobe.com/page/color-system/
- Geist (icons for developer tools, materials): https://vercel.com/geist , https://vercel.com/geist/materials
- Marketing sites analysed: see DESIGN_REFERENCE_ANALYSIS.md

## Principles

### 1. Show the product when the product is the point
- What: Linear and Stripe put real UI (issues with status, priority and avatars; billing meters; fraud scores) where other sites put abstract art (observed on https://linear.app/ and https://stripe.com/ , Dec 2026).
- Apply: a cropped, real-data screenshot of the one feature the section talks about. Crop tight; annotate with 1-3 callouts at most.
- Mistake: a full-screen dashboard at 30% scale where nothing is readable.

### 2. Decoration must have a job
- Jobs: explain a concept, direct the eye to the CTA, carry brand recognition, or separate sections. If none applies, cut it.
- Mistake: floating gradient orbs, noise textures and glow behind headings "for depth".

### 3. One illustration style
- What: Shopify: keep one illustration style across the app to strengthen recognition.
- Apply: fix stroke width, corner radius, palette (2-3 colours from tokens), and perspective. Write them down.
- Mistake: mixing 3D renders, flat icons and stock photos on one page.

### 4. Icons support words
- What: Shopify: pair icons with text, especially to clarify an action's outcome; use icons consistently in lists or not at all ("partial icon use breaks alignment").
- Apply: one icon family; one stroke weight matched to the text weight (Apple notes SF Symbols match text weights so they align). Common sizes 16, 20, 24 px on a 4 px grid (Fluent adds 2/6/10 px spacing tokens to align icons: https://fluent2.microsoft.design/layout).
- Mistake: icon-only buttons without accessible names or tooltips.

### 5. Icons and shapes back up colour
- What: Apple: distinct shapes or icons alongside colour (check in circle vs X in octagon). Spectrum: two-tone pairs are not colour-vision safe and need a label.

### 6. Images scale, not stretch
- What: Apple: when aspect ratio changes, do not change the artwork's aspect ratio; scale to fill; wide or tall windows may need artwork that extends beyond the standard frame.
- Apply: CSS `object-fit: cover` with a defined focal point (`object-position`); provide art-directed crops for mobile via `<picture>`.

### 7. Text in images is a liability
- Apply: keep text as live HTML over images (translatable, accessible, crisp). If text must sit on a photo, add a scrim and check 4.5:1 at the worst pixel.

### 8. Charts are information, not ornament
- Apply: one message per chart, direct labels instead of legends where possible, categorical palette only when labels cannot carry meaning (Spectrum), 3:1 contrast for lines and marks (WCAG 1.4.11).
- Mistake: decorative "growth" charts with no axis.

## Practical specs
- App icon for Shopify apps: 1200 x 1200 px PNG/JPG, square, no rounded corners; artwork fills 10/16 (750 px) to 12/16 (900 px); keep a 1/16 (75 px) margin clear; avoid white or light grey backgrounds; limit text (Shopify visual design page).
- Raster formats: AVIF or WebP with JPEG fallback for photos; SVG for icons and simple illustration; PNG only for screenshots needing exact pixels. See PERFORMANCE.md.
- Always set `width` and `height` (or `aspect-ratio`) on images to avoid layout shift.
- Alt text: describe the purpose, not the pixels; empty `alt=""` for pure decoration.
- Screenshots: use realistic but fake data; no real customer names or personal data.

## Brief template for an illustration or hero visual
1. Job: what should the viewer understand or do after seeing it?
2. Placement and size at desktop and mobile.
3. Style rules: stroke, radius, palette tokens, perspective.
4. What must NOT appear (stock clichés, glow, unrelated 3D objects).
5. Reduced-motion version if animated.
6. Alt text.
