# Accessibility

When to load: every design review, every component spec, and before shipping any page. Load with DESIGN_QA.md for audits.

Sources read:
- WCAG 2.2 quick reference: https://www.w3.org/WAI/WCAG22/quickref/
- WCAG 2.2 Understanding 2.5.8 Target Size (Minimum): https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html
- WCAG 2.2 Understanding 2.4.11 Focus Not Obscured (Minimum): https://www.w3.org/WAI/WCAG22/Understanding/focus-not-obscured-minimum.html
- WCAG 2.2 Understanding 2.4.13 Focus Appearance: https://www.w3.org/WAI/WCAG22/Understanding/focus-appearance.html
- WCAG 2.2 Understanding 1.4.8 Visual Presentation: https://www.w3.org/WAI/WCAG22/Understanding/visual-presentation.html
- Apple HIG Accessibility: https://developer.apple.com/design/human-interface-guidelines/accessibility
- Google Android accessibility help, touch target size: https://support.google.com/accessibility/android/answer/7101858
- MDN prefers-reduced-motion: https://developer.mozilla.org/en-US/docs/Web/CSS/@media/prefers-reduced-motion

## WCAG 2.2 numbers to remember

| SC | Name | Level | Requirement |
|---|---|---|---|
| 1.4.1 | Use of Color | A | Colour is not the only visual means of conveying information |
| 1.4.3 | Contrast (Minimum) | AA | 4.5:1 text; 3:1 large text (18 pt, or 14 pt bold) |
| 1.4.6 | Contrast (Enhanced) | AAA | 7:1 text; 4.5:1 large |
| 1.4.4 | Resize Text | AA | up to 200% without loss of content or function |
| 1.4.10 | Reflow | AA | works at 320 CSS px wide (vertical scroll) or 256 CSS px tall, no 2D scrolling except maps, tables etc. |
| 1.4.11 | Non-text Contrast | AA | UI component boundaries, states and meaningful graphics 3:1 against adjacent colours |
| 1.4.12 | Text Spacing | AA | no loss when line height 1.5x, paragraph 2x, letter 0.12x, word 0.16x |
| 1.4.8 | Visual Presentation | AAA | width max 80 chars (40 CJK), not justified, line spacing 1.5, paragraph spacing 1.5x line spacing |
| 2.2.2 | Pause, Stop, Hide | A | auto-starting motion lasting over 5 s needs pause/stop/hide |
| 2.3.1 | Three Flashes | A | nothing flashes more than 3 times in any 1 s |
| 2.3.3 | Animation from Interactions | AAA | motion triggered by interaction can be disabled |
| 2.4.11 | Focus Not Obscured (Minimum) | AA | focused component is not entirely hidden by author content (sticky headers, cookie bars, chat widgets) |
| 2.4.12 | Focus Not Obscured (Enhanced) | AAA | no part of the focused component is hidden |
| 2.4.13 | Focus Appearance | AAA | focus indicator area at least a 2 CSS px perimeter of the component, 3:1 change between focused and unfocused pixels |
| 2.5.8 | Target Size (Minimum) | AA | 24 x 24 CSS px, except spacing (24 px circles do not overlap), equivalent control, inline in text, user-agent default, essential |
| 2.4.7, 2.5.5, 3.3.7, 3.3.8 | Focus Visible (AA), Target Size Enhanced (AAA, 44 x 44 CSS px), Redundant Entry (A), Accessible Authentication Minimum (AA) | | (not verified from source; quick-reference fetch was truncated; values from memory of WCAG 2.2) |

## Platform target sizes

| Platform | Default | Minimum | Source |
|---|---|---|---|
| iOS / iPadOS | 44 x 44 pt | 28 x 28 pt | Apple HIG Accessibility |
| macOS | 28 x 28 pt | 20 x 20 pt | Apple |
| tvOS | 66 x 66 pt | 56 x 56 pt | Apple |
| visionOS | 60 x 60 pt | 28 x 28 pt | Apple |
| watchOS | 44 x 44 pt | 28 x 28 pt | Apple |
| Android | 48 x 48 dp, 8 dp apart | | Google accessibility help |
| Web (AA floor) | 24 x 24 CSS px | | WCAG 2.5.8 |

Apple spacing advice: about 12 pt padding around bezeled controls, about 24 pt around borderless ones.

Studio default for web: 44 x 44 px for primary touch targets, never below 24 x 24 px.

## Principles

### 1. Contrast in every theme
- Apply: check every text/background pair in light and dark; check hover and disabled states; check text over images at the worst pixel.
- Mistake: passing in light mode only.

### 2. Visible, unobscured focus
- Apply: `:focus-visible` ring of at least 2 px, 3:1 against both the component and the background (offset ring works on any surface). Add `scroll-padding-top` equal to any sticky header height so focused items are not hidden (2.4.11).
- Mistake: `outline: none` with no replacement.

### 3. Semantic structure first
- Apply: one h1; headings in order; landmarks (`header`, `nav`, `main`, `footer`); buttons for actions, links for navigation; labels tied to inputs; lists as lists.
- Mistake: clickable `div`s.

### 4. Never colour alone; never motion alone
- Apply: errors get text + icon; charts get labels or patterns; state changes visible without animation. Respect `prefers-reduced-motion`.

### 5. Scale and reflow
- Apply: rem units; layouts that stack at 320 px; no fixed heights on text containers; test at 200% zoom and with WCAG 1.4.12 spacing.
- Mistake: horizontal scroll at 320 px because of a fixed-width hero image or long unbroken URL.

### 6. Alternatives for every input method
- Apply: keyboard path for everything (Apple: support Full Keyboard Access; do not override system shortcuts); a button alternative to every gesture; captions and transcripts for media; no time limits on reading.

### 7. Plain language and forgiving forms
- Apply: errors in words, next to the field, with a fix; do not make people re-enter data in the same flow; allow paste into password and code fields.

## Fast audit (10 minutes)
1. Tab through the page: is focus always visible and never under a sticky bar?
2. Zoom to 200% and narrow to 320 px: anything clipped or scrolling sideways?
3. Run a contrast checker on body, secondary text, buttons, links, placeholders, borders of inputs.
4. Turn on reduced motion (OS setting): does motion stop or soften?
5. Screen reader pass on the main task: headings list makes sense, buttons have names, images have alt.
6. Measure the smallest target: at least 24 x 24 px, ideally 44.
