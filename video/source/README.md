# Bharosa concept video: how to rebuild

- bharosa.html: every scene, drawn in HTML/CSS; render(v) draws the frame at video time v (seconds).
- render.mjs: node render.mjs <startFrame> <endFrame> out.mp4 (30 fps; 0-1635 is the full 54.5 s). Needs `npm i @sparticuz/chromium puppeteer-core` and ffmpeg.
- music2.py: makes music2.wav (all music and UI sounds are synthesised here, no third-party audio).
- Mux: ffmpeg -i video.mp4 -i music2.wav -filter:a loudnorm=I=-14:TP=-1.5 -c:v copy -c:a aac out.mp4
- The retro opening is drawn, not archive footage. Everything on screen is a mock-up; the app is not built yet.
