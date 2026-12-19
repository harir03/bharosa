# Bharosa design system (showcase site)

When to load: before changing anything visual on the Bharosa showcase site (website/ on the site/* branches of harir03/bharosa).

## Philosophy
- Personality: an engineer's drawing of a careful helper. Trustworthy, exact, calm, warm toward elders.
- Audience: hackathon judges who skim; a few elders' families who install the APK.
- Goals, in order: read the promise in 5 s; trust the numbers; install from the QR; understand the pipeline.
- Direction: "Quiet blueprint" (see project/CREATIVE_DIRECTION.md).

## Rules
1. Text never sits on full-strength grid. The grid is a fixed layer masked to about 22% under the 72 rem column (index.css, body::before).
2. No section is a card. Sections are open, 80 to 112 px vertical padding, one 10% white hairline between them (.sheet + .sheet).
3. Frames (.bp-frame: corner marks, faint border, darker fill) only for figures and a few repeated items.
4. One white primary button per viewport. Everything else is outline, ghost or a link.
5. Mono uppercase (.spec) only for one eyebrow per section, figure tags and data labels. Never for sentences.
6. White surfaces only where the real thing is white: the phone mock and the QR (class .paper).
7. Motion: diagrams draw in once on scroll; hero fades in once; nothing loops forever; all of it off under prefers-reduced-motion.
8. Status is shown the same way everywhere: solid = built and tested, dashed = built, needs a phone, dim = not built, dotted dim = plan or target (Swatch, StatusTag, diagram boxes).

See DESIGN_TOKENS.md and COMPONENT_GUIDELINES.md.
