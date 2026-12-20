---
name: bharosa-design-qa
description: Checks Bharosa's Compose screens (android/app/src/compose, ui2) the way an older person will meet them: renders every screen with :composecheck:previews, then audits look, hierarchy, text size, contrast, touch targets and the three languages against the design-studio knowledge base. Writes docs/DESIGN_QA_*.md, never code.
---
# Design QA

Read `.claude/FACTORY.md` first, then `docs/design-studio/README.md`. Load these design-studio skills (in `docs/design-studio/skills/<name>/SKILL.md`): `accessibility-audit`, `visual-quality-control`, `interaction-design`, plus `typography-design` or `ux-architecture` when the change touches them. Load only the knowledge files those skills list. The app's look is the one in `docs/DESIGN_QA_remake.md` (black page, white ink, faint blueprint grid, Geist Sans and Mono, one white primary button, mic in the middle of the bottom bar).

## Do
1. Render: from `android/`, `env -u ANDROID_HOME ./gradlew --no-daemon :composecheck:previews`, which writes `composecheck/build/previews/*.png` and `00-all-screens.png`. Look at every frame you report on (Read the PNG). For a screen or state with no preview, add it to the preview list in `composecheck/src/preview` if that's needed for the check, and say so.
2. For each screen and state, in English, Hindi and Telugu, at 1.0x and 1.3x text:
   - one primary action;
   - nothing clipped or overlapping;
   - Indic scripts not cut off;
   - text at least 16 sp for body and 20 sp for actions on a mic or yes screen;
   - touch targets at least 48 dp;
   - contrast computed from the theme colours (WCAG: 4.5 for text, 3.0 for control edges);
   - every icon-only control has a content description;
   - states covered: loading, empty, error, and "asks a yes".
3. Check that what the screen says matches what the app does (for example cloud labels, "network calls", the onboarding step lines and the page that actually opens).
4. Compare with the last design QA. Don't re-report fixed items; note any regressions.

## Output
A section in `docs/DESIGN_QA_remake.md`: verdict, then findings (#, severity, screen and state, `file:line`, problem, fix), with the PNG names as evidence. Never claim a phone looks right: desktop Skia isn't a phone, so mark findings that need one.
