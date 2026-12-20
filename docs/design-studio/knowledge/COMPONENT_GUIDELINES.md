# Bharosa site components

When to load: when adding or editing a block on the showcase site. All live in website/src/components/site/ and components/ui/.

| Component | File | Use | Rules |
|---|---|---|---|
| Section | common.tsx | every content sheet | eyebrow number + name, h2, optional lead; no wrapper card; class "sheet" for the hairline |
| SheetHead | common.tsx | section heading | one .spec eyebrow; h2 max-w-3xl; lead max 62ch |
| Figure | common.tsx | each SVG diagram | small FIG tag, .bp-frame, caption under it; diagrams draw in once |
| Box, Line, Label, Dim, Balloon | common.tsx | SVG pieces | Box kind maps to status; Dim only inside figures |
| Swatch, StatusTag, Legend | common.tsx | status | same four states everywhere, label words from content.ts STATUS_LABEL |
| Button | ui/button.tsx | actions | one default (white) per viewport; outline for secondary; text link for tertiary |
| Nav | Hero.tsx | top bar | logo, 7 anchors from lg, Code link, Get the app button |
| PhoneMock | Hero.tsx | hero illustration | .paper surface; captioned as an illustration, not a screenshot |
| DownloadSection | Rest.tsx | QR + APK | QR on white with quiet zone; never recolour or shrink below 176 px; SHA-256 under the button |
| Footer | Rest.tsx | title block | the only drawing title block on the page |

Do not add: panels behind sections, glass, gradients, new accent colours, extra uppercase labels, controls that do nothing.
