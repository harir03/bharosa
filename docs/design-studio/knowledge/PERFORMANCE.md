# Performance (as a design concern)

When to load: choosing hero media, fonts, animation techniques, or reviewing a page that feels slow or jumpy. Designers decide most of what makes a page heavy.

Sources read:
- web.dev, Web Vitals: https://web.dev/articles/vitals
- NN/g response times: https://www.nngroup.com/articles/response-times-3-important-limits/
- Laws of UX Doherty Threshold: https://lawsofux.com/doherty-threshold/
- Apple HIG Motion (frame rates for games): https://developer.apple.com/design/human-interface-guidelines/motion

## Targets

| Metric | Good | Source |
|---|---|---|
| LCP (Largest Contentful Paint), loading | within 2.5 s | web.dev |
| INP (Interaction to Next Paint), responsiveness | 200 ms or less | web.dev |
| CLS (Cumulative Layout Shift), visual stability | 0.1 or less | web.dev |
| Measure at | 75th percentile of page loads, mobile and desktop separately | web.dev |
| Feedback | within about 400 ms | Doherty |
| Perceived instant | 0.1 s | NN/g |

"Needs improvement" and "poor" bands are commonly cited as LCP over 4 s, INP over 500 ms, CLS over 0.25 (not verified from source; the web.dev page shows them only as graphics).

Studio budgets (rules of thumb, not from a source): hero image under 200 KB on mobile; total fonts under 100 KB; no more than 2 font families and 4 font files; JavaScript for a marketing page under 150 KB compressed.

## Design decisions that drive performance

### 1. The LCP element is usually your hero
- Apply: make the hero headline text (renders fast) or a single optimised image. Preload that image, serve AVIF/WebP, size it with `srcset`. Avoid hero video on mobile; use a poster image.
- Mistake: a 4 MB looping background video behind the headline.

### 2. Reserve space for everything that loads late
- Apply: `width`/`height` or `aspect-ratio` on images, embeds and ads; fixed-height slots for banners; skeletons the same size as the content.
- Mistake: a cookie bar or announcement bar that pushes the page down after load (CLS).

### 3. Fonts: fewer, variable, swapped
- Apply: one variable font file per family; subset to needed scripts; `font-display: swap` (or `optional` for non-brand text); a fallback with matched metrics (`size-adjust`, `ascent-override`) so swap does not shift layout.
- Mistake: 3 families x 4 weights x italics loaded on every page.

### 4. Animate cheap properties
- Apply: animate `transform` and `opacity`; avoid animating `width`, `height`, `top`, `left`, `box-shadow`, large `filter: blur()` and `backdrop-filter`. Glassmorphism (`backdrop-filter`) over scrolling content is costly on low-end phones, which is one more reason not to use it for trend.
- Mistake: scroll-linked JavaScript animations on every section.

### 5. Respond to input first
- Apply: keep interactions under 200 ms INP: show the pressed state immediately, defer heavy work, avoid long tasks on click. Optimistic updates for safe actions.

### 6. Design for the median phone, not your laptop
- Apply: test on a mid-range Android on throttled 4G. For Indian audiences, assume slower networks and cheaper devices; test 3G-like throttling too.

### 7. Less is faster
- Every decorative layer (blur, gradient mesh, particle canvas, Lottie) costs bytes and main-thread time. If decoration has no job (VISUAL_DESIGN.md), it also has no performance budget.

## Checklist before handoff
- Hero LCP element identified and optimised.
- All media has reserved dimensions.
- Font plan: families, weights, files, fallback.
- Motion uses transform/opacity only and has a reduced-motion version.
- Third-party embeds (chat, video, maps) load on interaction, not on page load.
- Lighthouse or PageSpeed run on mobile; record LCP, INP (field data if available), CLS.
