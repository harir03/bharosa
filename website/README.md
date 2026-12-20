# Bharosa showcase site

The judge-facing website for Bharosa (iQOO Builders Cup 2026, Round 2). Vite + React + Tailwind 4, with components from
[shadcn/ui](https://github.com/shadcn-ui/ui) (MIT) in `src/components/ui/` and [Magic UI](https://github.com/magicuidesign/magicui)
(MIT) in `src/components/magicui/`, copied from their registries (buttons made pill-shaped on 20 Dec).

Design (20 Dec, dark launch page): near-black, white ink, iPhone frames for the app screens (`src/components/site/Phone.tsx`), one figure per claim. The diagrams in `src/components/site/Diagrams.tsx` are hand-drawn inline SVG
(labelled arrows, a shared grid, `role="img"` with a text label) and draw in as they scroll into view. Solid blue means built
and tested, dashed blue means built but needs a phone, grey means not built, dotted grey means a plan. The loading screen is
inline in `index.html`, so it shows before the app's script loads; `src/main.tsx` removes it once the fonts are ready.
The download section comes straight after the opening screen.

```
cd website
npm install
npm run dev     # local
npm run build   # dist/
```

## Things to swap before submission

| What | Where |
| --- | --- |
| Emulator test video | `TEST_VIDEO_URL` in `src/content.ts`: a YouTube link, or a path like `/video/test.mp4` under `public/` |
| Team names, roles, contact | `TEAM` in `src/content.ts` (still placeholders, as on slide 14 of the deck) |
| Checklist numbers | `CHECKLIST` in `src/content.ts` (from `docs/FEATURE_CHECKLIST.md` on `build/prototype-1`) |
| The APK | Not committed. Put `bharosa-debug.apk` in `public/` before `npm run build`, or set `VITE_APK_URL` (for example a GitHub Release asset). The download card shows its size and SHA-256 when the file is there. |

The QR code is drawn in the browser from the page's own address (`<origin>/#download`), so it works on any domain.

Vercel project `bharosa-site` builds from the repo root with `cd website && npm run build` and output `website/dist`, so branches without this folder are skipped cleanly. Its ignored build step builds only branches named `site/*`. Project settings, not `vercel.json`, are what Vercel reads, because `vercel.json` here is not at the repo root.
