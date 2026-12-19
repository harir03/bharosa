# Typography

When to load: choosing fonts, building a type scale, setting body text, headings, labels, line length or line height, or fixing text that is hard to read.

Sources read:
- Apple HIG Typography: https://developer.apple.com/design/human-interface-guidelines/typography
- Carbon Typography and Type sets: https://www.carbondesignsystem.com/building-blocks/foundations/typography , https://www.carbondesignsystem.com/building-blocks/foundations/typography/type-sets
- Atlassian Typography: https://atlassian.design/foundations/typography
- Fluent 2 Typography: https://fluent2.microsoft.design/typography
- Spectrum Typography system: https://spectrum.adobe.com/foundations/typography/typography-system
- Geist Typography: https://vercel.com/geist/typography
- Baymard line length: https://baymard.com/blog/line-length-readability
- WCAG 2.2 1.4.8, 1.4.12, 1.4.4: https://www.w3.org/WAI/WCAG22/Understanding/visual-presentation.html , https://www.w3.org/WAI/WCAG22/quickref/

## Hard numbers

| Rule | Value | Source |
|---|---|---|
| Body line length | 50-75 characters (Baymard); the commonly quoted 45-75 range is a typographic convention I could not tie to one source | https://baymard.com/blog/line-length-readability |
| Line length ceiling (AAA) | 80 characters, 40 for CJK | WCAG 1.4.8 |
| Fatigue | Lines over about 100 characters tired users in Baymard testing | Baymard |
| Text spacing users can force (AA) | line height 1.5x, paragraph 2x, letter 0.12x, word 0.16x, with no loss of content | WCAG 1.4.12 |
| Resize | 200% without loss (AA) | WCAG 1.4.4 |
| iOS body | 17 pt default, 11 pt minimum | Apple HIG |
| macOS body | 13 pt default, 10 pt minimum | Apple HIG |
| Web body in systems | 14 px / 20 px (Carbon body-01, Fluent Body 1, Atlassian font.body); 16 px / 24 px for long reading (Carbon body-02, Atlassian font.body.large) | Carbon, Fluent, Atlassian |
| Web body line height | 150% for body and code; about 115-130% for headings, shrinking as size grows | Spectrum |
| CJK body line height | 170% | Spectrum |

## Reference scales (copy the structure, not the brand)

Apple iOS Dynamic Type at the default "Large" size (pt, size/leading): Large Title 34/41, Title 1 28/34, Title 2 22/28, Title 3 20/25, Headline 17/22 semibold, Body 17/22, Callout 16/21, Subhead 15/20, Footnote 13/18, Caption 1 12/16, Caption 2 11/13. Source: Apple HIG Typography.

Atlassian (px, size/line height): heading xxlarge 32/36, xlarge 28/32, large 24/28, medium 20/24, small 16/20, xsmall 14/20, xxsmall 12/16; body large 16/24, body 14/20, body small 12/16. Paragraph spacing: 16, 12, 8. Source: https://atlassian.design/foundations/typography

Carbon productive (px): body-01 14/20 (+0.16 px tracking), body-02 16/24, heading-01 14/20 semibold, heading-03 20/28, heading-05 32/40, heading-07 54/64 light; label-01 12/16 (+0.32 px). Carbon's scale formula with 12 px start: Xn = Xn-1 + {INT[(n-2)/4] + 1} x 2, giving 12, 14, 16, 18, 20, 24, 28, 32, 36, 42, 48, 54, 60, 68, 76, 84, 92. Source: Carbon type sets.

Spectrum: Major Second ratio 1.125 from a 14 px base: 10, 11, 12, 14, 16, 18, 20, 22, 25, 28, 32, 36, 40, 45, 51, 58, 65, 73. Source: Spectrum typography system.

Material 3 type roles: Display, Headline, Title, Body, Label, each in Large, Medium, Small (15 roles). Roles verified from https://github.com/material-components/material-web/blob/main/docs/theming/typography.md . Commonly cited sizes (Display L 57/64, Headline L 32/40, Title L 22/28, Body L 16/24, Body M 14/20, Label L 14/20, Label S 11/16) are (not verified from source; fetch failed, m3.material.io needs JavaScript).

## Principles

### 1. Few sizes, clear steps
- What: a page needs 4-6 sizes, not 12. Spectrum suggests pairing one size from each style (Heading M + Title M + Body M).
- Apply: pick body, small, and 2-3 heading levels from one scale; never invent an in-between size.
- Mistake: 15 px here, 15.5 px there, because a mock was eyeballed.

### 2. Weight carries hierarchy, sparingly
- What: Apple advises Regular, Medium, Semibold, Bold and avoiding Ultralight, Thin and Light, especially at small sizes. Atlassian: Regular for paragraphs, Medium in components, Bold sparingly. Spectrum caps most headings at ExtraBold and reserves Black for headings 18 px and up.
- Apply: two weights per family on a page is usually enough (Regular + Semibold).
- Mistake: thin display weights on a light grey background. Carbon does use Light for heading-06/07 at 42 px and up, which is the safe zone for light weights.

### 3. Sentence case, no shouting
- What: Fluent: use sentence case; avoid all caps to get attention, it is hard to read.
- Apply: headings, buttons and labels in sentence case. If you must use an uppercase eyebrow, keep it to one per section, 12-13 px, with added tracking (Carbon label-01 uses +0.32 px at 12 px).
- Mistake: uppercase mono eyebrow + uppercase tags + uppercase buttons in one card.

### 4. Measure the line
- What: 50-75 characters per line for body.
- Apply: `max-width: 65ch` on prose containers; let hero headlines wrap to 2-3 lines; use `text-wrap: balance` on headings where supported.
- Mistake: full-width paragraphs on a 1440 px screen (well over 150 characters).

### 5. Left-align long text
- What: Fluent: left-align LTR text, centre only small pieces of copy; do not right-align long LTR blocks. WCAG 1.4.8: do not justify.
- Apply: centre a 1-2 line hero; left-align everything longer.
- Mistake: centred three-paragraph sections.

### 6. Headings are structure, not style
- What: Atlassian: one h1 per page, descend in order, never skip levels; use heading styles, not bold body, to start sections.
- Apply: visual size and semantic level can differ, but the order must not skip.
- Mistake: h4 picked because "it looks right".

### 7. Use rem and support scaling
- What: Atlassian uses rem (1 rem = 16 px) so text follows user settings; Apple asks for Dynamic Type and at least 200% enlargement.
- Apply: font sizes in rem; containers grow with text; no fixed-height text boxes.
- Mistake: text clipped at 200% zoom because a card has `height: 120px`.

### 8. Mono is for code and figures
- What: Geist keeps mono for inline code and for labels that pair with larger text; Atlassian reserves the code style for code blocks.
- Apply: use tabular figures (`font-variant-numeric: tabular-nums`) for changing numbers instead of switching the whole UI to mono. Geist asks for tabular figures in label-13.
- Mistake: an all-mono "terminal aesthetic" for marketing copy.

### 9. Underline means link
- What: Spectrum and Shopify both reserve underline for links and warn that underlined headings read as links.
- Mistake: underlined headings for emphasis.

## Font choice checklist
- Large x-height and open apertures for UI text at 12-16 px.
- Full weight range you will use, plus italics if content needs them (Carbon: italics only for emphasis, titles of works, terms).
- Language coverage for every locale you ship (Spectrum's Adobe Clean lists Latin, Cyrillic, Greek, CJK, Thai, Arabic, Hebrew, Devanagari). For Indian products check Devanagari, Telugu, Tamil and others before committing.
- Variable font to cut requests (see PERFORMANCE.md).
- A system-font fallback with similar metrics to limit layout shift.
