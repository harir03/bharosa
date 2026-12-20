# Visual Design

When to load: any time you are deciding how a screen or page looks (hierarchy, emphasis, spacing, decoration), or when a design "feels busy" and you need to say why.

Sources read for this file:
- Apple HIG, Design principles: https://developer.apple.com/design/human-interface-guidelines/design-principles
- Apple HIG, Layout: https://developer.apple.com/design/human-interface-guidelines/layout
- Adobe Spectrum, Attention hierarchy: https://spectrum.adobe.com/foundations/attention-hierarchy
- Adobe Spectrum, Spacing: https://spectrum.adobe.com/page/spacing/
- Fluent 2, Layout: https://fluent2.microsoft.design/layout
- Laws of UX, Von Restorff, Aesthetic-usability: https://lawsofux.com/von-restorff-effect/ , https://lawsofux.com/aesthetic-usability-effect/
- NN/g heuristic 8, Aesthetic and minimalist design: https://www.nngroup.com/articles/ten-usability-heuristics/

## Core principles

Each principle: what it is, how to apply it, the common mistake.

### 1. One focal point per view
- What: only one element or group should carry high attention on a page. Spectrum states this rule directly ("only one element or group of elements should have high attention on a page") at https://spectrum.adobe.com/foundations/attention-hierarchy
- Apply: pick the single action or message the screen exists for. Give it the accent colour, the heaviest weight or the largest size. Everything else steps down.
- Mistake: accent colour on the selected nav item AND the primary button AND a promo badge. Spectrum's own example says an accented nav item competes with the sidebar's add button.

### 2. Hierarchy from size, weight, colour, position (in that order of cost)
- What: people read top to bottom and leading to trailing, so importance maps to position first (Apple Layout, "Order content by relative importance").
- Apply: before adding colour or boxes, try moving the item up, making it bigger, or making secondary text a lighter neutral. Spectrum's typography page says to use size, weight and colour together: https://spectrum.adobe.com/foundations/typography/typography-system
- Mistake: everything bold. When all text is semibold, nothing is.

### 3. Space groups things; lines are a last resort
- What: proximity reads as relationship (https://lawsofux.com/law-of-proximity/). Fluent: "Space separates groups, reducing the need for dividers" (https://fluent2.microsoft.design/layout).
- Apply: use a small gap inside a group (8-12 px) and a clearly larger gap between groups (24-48 px); these steps exist in the Atlassian and Carbon spacing scales (see LAYOUT_SYSTEMS.md). Remove a divider and check if the grouping still reads; if it does, keep it removed.
- Mistake: equal spacing everywhere, then adding borders to fix the grouping that spacing should have done.

### 4. Negative space is a feature
- What: Spectrum: open areas create calm and focus; less negative space creates clutter and raises cognitive load (https://spectrum.adobe.com/page/spacing/).
- Apply: on marketing pages, give each section roughly 64-128 px vertical padding on desktop (studio rule of thumb, not from a cited source) and let one idea occupy it.
- Mistake: filling empty space with decorative blobs, icons or stats because it "looks empty".

### 5. Distinctness needs restraint
- What: the item that differs is remembered (Von Restorff), but "too many highlighted elements can compete with each other, and a standout element may be mistaken for an ad" (https://lawsofux.com/von-restorff-effect/).
- Apply: one highlighted pricing tier, one "new" pill, one accent CTA per viewport.
- Mistake: badges on every card.

### 6. Every element earns its place
- What: Apple Simplicity: "removes the unnecessary, with every element earning its place"; "Simplicity isn't minimalism." NN/g heuristic 8: remove irrelevant or rarely needed information.
- Apply: for each element ask "what would the user lose if this were gone?" If the answer is "nothing", delete it.
- Mistake: confusing minimalism (removing useful labels) with simplicity.

### 7. Beauty raises tolerance, it does not fix usability
- What: attractive designs are judged easier to use, and "attractive visuals can hide usability problems" in testing (https://lawsofux.com/aesthetic-usability-effect/).
- Apply: polish last; test the ugly version first so problems are visible.
- Mistake: reading positive test feedback on a beautiful prototype as proof the flow works.

### 8. Controls look different from content
- What: Apple Layout, "Differentiate controls from content."
- Apply: buttons have a shape or fill; content does not. Text links are underlined or clearly coloured.
- Mistake: card-shaped content blocks that look clickable but are not, or clickable text that looks like body copy.

## Creative rules (house rules for this studio)
- Decoration must have a purpose: it explains, guides the eye, or carries brand. If it does none of these, remove it. Apple: "Don't mistake delight for decoration."
- No glassmorphism, blur panels or gradients just because they are in fashion. Use translucency only where content genuinely sits beneath a control.
- Not every section is a rounded card. Use cards for repeated, comparable items (products, plans, posts). Plain sections on the page background are the default.
- Shadows signal elevation (something floats above something else). A flat card in a flat list needs no shadow.
- Respect prefers-reduced-motion (see INTERACTION_DESIGN.md).
- Real product screenshots beat abstract illustration when the product is the point (see DESIGN_REFERENCE_ANALYSIS.md: Linear, Stripe).

## Why interfaces feel overwhelming

| Cause | What you see | Fix |
|---|---|---|
| Too many competing focal points | Three accent buttons, two badges, a coloured banner above the fold | Pick one primary action per viewport; demote others to secondary or text links |
| Uniform emphasis | Every heading the same size, every label bold | Use 3-4 clear text levels; body regular weight, only headings heavy |
| Decoration competing with content | Gradient blobs, glow, noise texture behind text | Remove or move decoration away from reading areas; check text contrast |
| Dense uppercase / mono labels | Eyebrows, tags and stats in all-caps monospace | Sentence case (Fluent: avoid all caps, it is hard to read: https://fluent2.microsoft.design/typography); keep mono for code and numbers only |
| Too many borders and frames | Card inside card inside bordered section | One container level; separate with space; Geist: "Draw each border once" (https://vercel.com/geist/colors) |
| Motion everywhere | Every element fades and slides on scroll, looping backgrounds | Animate only state changes and one hero moment; honour reduced motion |
| Long scroll with no rhythm | 15 sections of identical layout and spacing | Vary section type (full-bleed visual, text-only, grid), keep a consistent vertical rhythm, cut sections |
| Too many options | 4 CTAs in hero, mega menu with 40 links | Hick's Law: fewer choices, highlight the recommended one (https://lawsofux.com/hicks-law/) |
| Low contrast "subtle" text | Grey-on-grey body text | Body text at least 4.5:1 (WCAG 1.4.3) |
| Mixed alignment | Centred hero, left-aligned cards, right-aligned stats | One alignment axis per section; left-align long text |
| Icon soup | Icons on every bullet, heading and button | Icons only where they speed recognition; Shopify: use icons consistently or not at all (https://shopify.dev/docs/apps/design/visual-design.md) |

## Quick checks
- Squint test: blur your eyes (or apply a 4-8 px blur). Can you still name the single most important thing? If two things tie, demote one.
- Grey-scale test: remove colour. Does hierarchy survive? If not, it relied on colour alone.
- Delete test: remove one decoration per section. Did anything get worse?
