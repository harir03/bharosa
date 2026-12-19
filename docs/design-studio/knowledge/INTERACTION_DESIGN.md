# Interaction Design

When to load: designing states (hover, focus, pressed, loading, error), feedback, motion, transitions, gestures, or microinteractions.

Sources read:
- Apple HIG Motion: https://developer.apple.com/design/human-interface-guidelines/motion
- Apple HIG Accessibility (reduce motion, gestures, controls): https://developer.apple.com/design/human-interface-guidelines/accessibility
- Carbon Motion: https://www.carbondesignsystem.com/building-blocks/foundations/motion
- Carbon Color (state colours): https://www.carbondesignsystem.com/building-blocks/foundations/color
- Fluent 2 Color (state behaviour): https://fluent2.microsoft.design/color
- MDN prefers-reduced-motion: https://developer.mozilla.org/en-US/docs/Web/CSS/@media/prefers-reduced-motion
- WCAG 2.2 quick reference (2.2.2, 2.3.1, 2.3.3): https://www.w3.org/WAI/WCAG22/quickref/
- NN/g response times: https://www.nngroup.com/articles/response-times-3-important-limits/
- Laws of UX Doherty Threshold: https://lawsofux.com/doherty-threshold/

## Timing numbers

| Item | Value | Source |
|---|---|---|
| Feels instant | 0.1 s | NN/g |
| Flow of thought kept | 1 s | NN/g |
| Attention limit; show progress and estimate beyond | 10 s | NN/g |
| Feedback target | within about 400 ms | Doherty Threshold |
| Micro (button, toggle) | 70 ms (`duration-fast-01`) | Carbon |
| Micro (fade) | 110 ms (`fast-02`) | Carbon |
| Small expand, short move | 150 ms (`moderate-01`) | Carbon |
| Expansion, toast | 240 ms (`moderate-02`) | Carbon |
| Large expansion, important notification | 400 ms (`slow-01`) | Carbon |
| Background dimming | 700 ms (`slow-02`) | Carbon |
| Productive standard easing | cubic-bezier(0.2, 0, 0.38, 0.9) | Carbon |
| Productive entrance / exit | cubic-bezier(0, 0, 0.38, 0.9) / (0.2, 0, 1, 0.9) | Carbon |
| Expressive standard | cubic-bezier(0.4, 0.14, 0.3, 1) | Carbon |
| Auto-moving content needs pause/stop/hide | if it starts automatically and lasts over 5 s (A) | WCAG 2.2.2 |
| Flashing | no more than 3 flashes in any 1 s (A) | WCAG 2.3.1 |
| Motion from interaction can be disabled | AAA | WCAG 2.3.3 |
| Avoid sustained oscillation near | 0.2 Hz (visionOS) | Apple Motion |

Carbon splits motion into **productive** (subtle, efficient: buttons, dropdowns, tables) and **expressive** (vibrant, visible: page open, primary action, system alert). Most UI should be productive.

## Principles

### 1. Motion explains change, nothing else
- What: Apple: "Don't add motion for the sake of adding motion." Gratuitous animation distracts and can cause discomfort.
- Apply: animate only (a) where something came from or went to, (b) state changes, (c) feedback for an action. One expressive hero moment per page at most.
- Mistake: every section fading up on scroll.

### 2. Brief, precise, cancellable
- What: Apple: aim for brevity and precision; avoid motion on frequent interactions; "Let people cancel motion" and never make them wait for it.
- Apply: 100-250 ms for most UI transitions; input stays live during animation.
- Mistake: a 600 ms page transition that blocks clicks.

### 3. Motion is optional
- What: Apple: make motion optional and never the only way to convey information; with Reduce Motion on, cut automatic and repetitive animation, zoom, scale and peripheral motion; replace x/y/z transitions with fades; avoid animating blurs and depth.
- Apply in CSS:
```css
@media (prefers-reduced-motion: reduce) {
  *, *::before, *::after {
    animation-duration: 0.01ms !important;
    animation-iteration-count: 1 !important;
    transition-duration: 0.01ms !important;
    scroll-behavior: auto !important;
  }
}
```
  Better: design the reduced version deliberately (MDN's example swaps a scaling pulse for an opacity dissolve). Keep essential feedback (focus ring, pressed state) visible without motion.
- Mistake: parallax and auto-playing video that ignore the setting.

### 4. Every interactive element has all its states
- States: default, hover (pointer only), focus-visible, pressed/active, selected, disabled, loading, error. Carbon: hover = half step, selected = one step, active = two steps; focus is usually a 2 px border (Blue 60 light / White dark). Fluent: rest -> hover -> selected darkens; focus keeps colour and thickens stroke.
- Mistake: designing only default and hover, then shipping no focus ring.

### 5. Feedback within 400 ms
- Apply: pressed state on pointer-down; optimistic UI for safe actions; skeleton for content that takes over about 1 s; progress bar with estimate for jobs approaching 10 s. Doherty: progress bars make waits tolerable even when imprecise.
- Mistake: a spinner that appears after 2 s of nothing.

### 6. Follow the gesture
- What: Apple: motion should match gestures and expectations; a view revealed by sliding down should not dismiss sideways. Offer a button alternative to every gesture; avoid custom multi-finger gestures.
- Mistake: swipe-only delete.

### 7. Prefer undo to confirm
- Apply: for reversible actions, act immediately and show an undo toast (Carbon toast timing: 240 ms in). Confirm only irreversible actions, naming the object. Apple Assistive Access even asks for double confirmation on hard-to-recover actions.
- Mistake: "Are you sure?" on every action, which trains people to click through.

### 8. Avoid timeouts on UI
- What: Apple: minimise time-boxed elements that auto-dismiss; prefer explicit dismissal.
- Apply: toasts with actions stay until dismissed or at least long enough to read; never auto-dismiss errors.

### 9. Autoplay is opt-in
- Apple: do not autoplay audio or video without controls. WCAG 2.2.2: anything moving over 5 s needs pause, stop or hide.

## Loading pattern ladder
- Under 100 ms: nothing.
- 100 ms to 1 s: pressed state, subtle inline spinner on the control.
- 1 to 10 s: skeleton or progress with label ("Uploading 3 of 8").
- Over 10 s: progress with estimate, let the user leave and notify on completion.
