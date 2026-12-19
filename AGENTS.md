# Notes for agents working in this repo

## Design work on the showcase site (website/)
- The showcase site is website/ (Vite + React + Tailwind 4), deployed by Vercel project bharosa-site from the site/* branches. main does not deploy it.
- Before any visual change, read docs/design-studio/README.md, then only the files it points to for your task. Always read knowledge/DESIGN_SYSTEM.md and knowledge/DESIGN_TOKENS.md first; they hold the product's own rules ("Quiet blueprint": no panels, grid fades under text, one primary button per view).
- Skills live in docs/design-studio/skills/<name>/SKILL.md. Load one when its "When to invoke" matches; don't load the whole folder.
- Project decisions: docs/design-studio/project/ (UX_AUDIT, CREATIVE_DIRECTION, DESIGN_QA_REPORT).
- Facts on the site (tests, checklist numbers, model name, APK link and SHA-256) come from website/src/content.ts and the build branch's docs. Never change a number for looks.
- Check the rendered page in a browser at 1440 and 390 px before calling a design done.

## Commits
- Author and commit as Hari (Hari Reddy, 181319543+harir03@users.noreply.github.com) and keep a "Co-Authored-By: Claude" line.
