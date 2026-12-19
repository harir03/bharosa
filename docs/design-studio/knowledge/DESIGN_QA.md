# Design QA

When to load: before handing off a design, before shipping a build, or when asked "is this good?" Use it as the final gate. Pair with ACCESSIBILITY.md for the a11y part.

Sources: this file compiles checks from the other knowledge files; each number links to its original source there. Key sources: WCAG 2.2 (https://www.w3.org/WAI/WCAG22/quickref/), NN/g heuristics (https://www.nngroup.com/articles/ten-usability-heuristics/), web.dev Vitals (https://web.dev/articles/vitals), Spectrum attention hierarchy (https://spectrum.adobe.com/foundations/attention-hierarchy).

## How to run QA
1. Look at the page at 1440, 768 and 375 px wide, in light and dark if both exist.
2. Run the checklist below. Mark each item Pass, Fail, or N/A, with a screenshot or note for each Fail.
3. Rank fails: P0 blocks release (broken task, a11y A/AA fail, data loss), P1 visibly wrong (hierarchy, spacing off-scale, missing states), P2 polish.
4. Fix P0 and P1, re-run only the failed items, then do one full pass.

## Checklist

### Hierarchy and focus
- [ ] One clear focal point per viewport (squint/blur test names one thing).
- [ ] At most one primary (accent) button per view; others secondary or text.
- [ ] 4-6 text sizes on the page, all from the type scale.
- [ ] Headings in order, one h1.

### Spacing and layout
- [ ] Every spacing value is on the scale (inspect 10 random gaps).
- [ ] Gaps inside groups smaller than gaps between groups.
- [ ] Density constant within the page.
- [ ] One alignment edge per section; long text left-aligned.
- [ ] Body lines 50-75 characters; no line over 80.
- [ ] No card nested in a card; borders drawn once.

### Colour
- [ ] Text 4.5:1 (large 3:1); UI boundaries and icons that carry meaning 3:1; in all themes and states.
- [ ] Accent used only for primary action, selection and links.
- [ ] Status colours used only for status.
- [ ] Nothing communicated by colour alone.

### Interaction
- [ ] Every control has default, hover, focus-visible, pressed, disabled, loading (and error where relevant).
- [ ] Feedback within about 400 ms; progress for waits over 1 s.
- [ ] Destructive actions have undo or a specific confirmation.
- [ ] Motion only for state change or one hero moment; durations mostly 70-400 ms; reduced-motion respected.
- [ ] No autoplay over 5 s without pause; nothing flashes over 3 times per second.

### Accessibility
- [ ] Keyboard can reach and operate everything; focus visible and not hidden under sticky UI.
- [ ] Targets at least 24 x 24 CSS px (studio target 44).
- [ ] Works at 320 px wide and 200% zoom without sideways scrolling.
- [ ] Images have purposeful alt; decorative images `alt=""`.
- [ ] Form fields have visible labels; errors in text next to the field.

### Content
- [ ] Headline says the outcome in plain words; under about 10 words for a hero (studio rule of thumb).
- [ ] Buttons are verb + object, sentence case.
- [ ] No jargon, no all-caps paragraphs, no lorem ipsum, no real personal data in screenshots.
- [ ] Empty, loading, error and success states written.

### Responsive and performance
- [ ] Mobile reading order matches importance.
- [ ] No hover-only information.
- [ ] Media has reserved dimensions (no layout shift); hero optimised for LCP within 2.5 s.
- [ ] Safe areas respected for fixed bars.

### Creative rules
- [ ] No glassmorphism or gradient without a stated job.
- [ ] Not every section is a rounded card.
- [ ] Every decoration has a job (explain, guide, brand, separate).
- [ ] Icons from one family, one weight, used consistently.

## Heuristic pass (5 minutes)
Walk the main task once against NN/g's 10 heuristics (see UX_PRINCIPLES.md). Write one line per heuristic: OK or the problem.

## Report format
```
Page: <name>  Widths tested: 1440 / 768 / 375  Themes: light, dark
P0: <issue> | where | fix
P1: ...
P2: ...
Passed: <count>/<total>
```
