# Bharosa launch film v2 (54.5 s)

- Late copy changes: edit the COPY object at the top of p_js.txt (integration line, captions, tagline), then run `python3 build.py`.
- Render: `PAGE=v2.html node render.mjs <startFrame> <endFrame> out.mp4` (30 fps, 1635 frames). Needs npm puppeteer-core and @sparticuz/chromium.
- Snapshot one moment: `PAGE=v2.html node snap.mjs 46.6`.
- Mux: concat the parts, then add music3.wav with loudnorm I=-14.
- Shot list: SHOTS table in p_js.txt.
