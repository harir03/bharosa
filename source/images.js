// Generates the deck's illustrations as PNGs (all drawn here, no outside images).
const sharp = require("sharp");
const fs = require("fs");
fs.mkdirSync("img", { recursive: true });

const INK = "#1C1240", PLUM = "#3B1F78", MARI = "#F5A524", MINT = "#12B886",
  LILAC = "#EEE8FB", MUTED = "#6B6385", RED = "#E5484D";
const F = "Inter, DejaVu Sans, sans-serif";

function esc(s) { return s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;"); }

// wrap text into lines by approx char width
function wrap(text, max) {
  const words = text.split(" "); const lines = []; let cur = "";
  for (const w of words) { if ((cur + " " + w).trim().length > max) { lines.push(cur.trim()); cur = w; } else cur += " " + w; }
  if (cur.trim()) lines.push(cur.trim()); return lines;
}
function textBlock(x, y, text, { size = 34, weight = 500, color = INK, max = 30, lh = 1.3, anchor = "start" } = {}) {
  return wrap(text, max).map((l, i) =>
    `<text x="${x}" y="${y + i * size * lh}" font-family="${F}" font-size="${size}" font-weight="${weight}" fill="${color}" text-anchor="${anchor}">${esc(l)}</text>`).join("");
}
function lines(text, max) { return wrap(text, max).length; }

// generic phone frame 900x1840, screen content drawn inside (x 50..850, y 50..1790)
function phone(content, { bg = "#FFFFFF" } = {}) {
  return `<svg xmlns="http://www.w3.org/2000/svg" width="980" height="1920" viewBox="0 0 980 1920">
  <defs>
    <filter id="sh" x="-20%" y="-10%" width="140%" height="130%"><feDropShadow dx="0" dy="24" stdDeviation="28" flood-color="#140A33" flood-opacity="0.35"/></filter>
    <clipPath id="scr"><rect x="70" y="70" width="840" height="1780" rx="78"/></clipPath>
  </defs>
  <rect x="40" y="40" width="900" height="1840" rx="108" fill="#15102A" filter="url(#sh)"/>
  <rect x="70" y="70" width="840" height="1780" rx="78" fill="${bg}"/>
  <g clip-path="url(#scr)">${content}</g>
  <circle cx="490" cy="118" r="17" fill="#15102A"/>
</svg>`;
}
function statusBar(dark = false, offline = true) {
  const c = dark ? "#FFFFFF" : INK;
  return `<text x="130" y="128" font-family="${F}" font-size="30" font-weight="600" fill="${c}">8:02</text>
  ${offline ? `<g transform="translate(640,96)"><rect width="210" height="46" rx="23" fill="${MARI}"/>
  <path d="M30 23 l26 -11 l-6 11 l6 11 z" fill="${INK}"/>
  <text x="128" y="32" font-family="${F}" font-size="24" font-weight="700" fill="${INK}" text-anchor="middle">OFFLINE</text></g>` : ""}`;
}
function header(title, sub) {
  return `<g transform="translate(110,190)">
   <circle cx="44" cy="44" r="44" fill="${PLUM}"/>
   <path d="M44 22 c-12 0 -20 8 -20 20 v8 c0 12 8 20 20 20 s20 -8 20 -20 v-8 c0 -12 -8 -20 -20 -20 z" fill="none" stroke="${MARI}" stroke-width="6"/>
   <path d="M44 70 v10" stroke="${MARI}" stroke-width="6" stroke-linecap="round"/>
   <text x="112" y="40" font-family="${F}" font-size="40" font-weight="800" fill="${INK}">${title}</text>
   <text x="112" y="80" font-family="${F}" font-size="26" font-weight="500" fill="${MUTED}">${sub}</text></g>`;
}
function userBubble(y, text, tag) {
  const n = lines(text, 26), h = 60 + n * 48 + (tag ? 40 : 0);
  return { h, svg: `<g transform="translate(250,${y})">
   <rect width="600" height="${h}" rx="40" fill="${PLUM}"/>
   ${tag ? `<text x="40" y="52" font-family="${F}" font-size="24" font-weight="700" fill="${MARI}">${tag}</text>` : ""}
   ${textBlock(40, tag ? 100 : 62, text, { size: 36, weight: 600, color: "#FFFFFF", max: 26 })}</g>` };
}
function step(y, state, text) {
  const col = state === "ok" ? MINT : state === "bad" ? RED : MARI;
  const icon = state === "ok"
    ? `<path d="M-12 0 l8 9 l16 -18" stroke="#fff" stroke-width="6" fill="none" stroke-linecap="round" stroke-linejoin="round"/>`
    : state === "bad" ? `<path d="M-9 -9 l18 18 M9 -9 l-18 18" stroke="#fff" stroke-width="6" stroke-linecap="round"/>`
    : `<circle r="7" fill="#fff"/>`;
  return `<g transform="translate(130,${y})"><circle cx="26" cy="0" r="26" fill="${col}"/><g transform="translate(26,0)">${icon}</g>
  <text x="76" y="11" font-family="${F}" font-size="32" font-weight="500" fill="${INK}">${esc(text)}</text></g>`;
}
function caption(y, text, h = 290) {
  return `<g transform="translate(110,${y})"><rect width="760" height="${h}" rx="40" fill="${LILAC}"/>
   ${textBlock(44, 82, text, { size: 44, weight: 700, color: INK, max: 26, lh: 1.25 })}</g>`;
}
function micBar(label = "Listening…") {
  return `<g transform="translate(0,1610)"><rect x="70" width="840" height="240" fill="#FFFFFF"/>
   <circle cx="490" cy="105" r="78" fill="${MARI}"/>
   <rect x="474" y="62" width="32" height="56" rx="16" fill="${INK}"/>
   <path d="M458 104 a32 32 0 0 0 64 0 M490 136 v18" stroke="${INK}" stroke-width="7" fill="none" stroke-linecap="round"/>
   ${[0,1,2,3,4].map(i => `<rect x="${150 + i * 34}" y="${105 - [18,34,52,30,20][i]/2}" width="16" height="${[18,34,52,30,20][i]}" rx="8" fill="${PLUM}" opacity="0.55"/>`).join("")}
   ${[0,1,2,3,4].map(i => `<rect x="${680 + i * 34}" y="${105 - [20,30,52,34,18][i]/2}" width="16" height="${[20,30,52,34,18][i]}" rx="8" fill="${PLUM}" opacity="0.55"/>`).join("")}
  </g>`;
}

// 1. Fix screen
function fixScreen() {
  const ub = userBubble(330, "My WhatsApp messages aren't coming", "YOU SAID (TELUGU)");
  let y = 330 + ub.h + 70;
  let s = `<text x="130" y="${y}" font-family="${F}" font-size="26" font-weight="700" fill="${MUTED}">CHECKING 5 LIKELY CAUSES</text>`;
  y += 70;
  const steps = [["ok", "Airplane / network mode"], ["ok", "Data saver"], ["ok", "Battery optimisation"],
    ["bad", "WhatsApp notifications: off"], ["ok", "Storage space"]];
  steps.forEach(([st, t]) => { s += step(y, st, t); y += 82; });
  y += 30;
  const counter = `<g transform="translate(110,${y + 290})"><rect width="760" height="78" rx="39" fill="${INK}"/>
    <circle cx="48" cy="39" r="14" fill="${MINT}"/>
    <text x="80" y="50" font-family="${F}" font-size="30" font-weight="700" fill="#FFFFFF">0 cloud calls  ·  5 checks  ·  1 fix</text></g>`;
  return phone(statusBar() + header("Bharosa", "Fix my phone") + ub.svg + s +
    caption(y, "Found it. WhatsApp notifications were off. I turned them on.", 260) + counter + micBar());
}
// 2. Do screen
function doScreen() {
  const ub = userBubble(330, "Remind me to take my BP tablet at 8 every night, and add my eye doctor on Friday", "YOU SAID (TELUGU)");
  let y = 330 + ub.h + 60;
  const card = (yy, title, sub, done) => `<g transform="translate(110,${yy})">
    <rect width="760" height="150" rx="34" fill="#FFFFFF" stroke="#E2DCF2" stroke-width="3"/>
    <rect x="30" y="30" width="90" height="90" rx="24" fill="${LILAC}"/>
    <text x="150" y="68" font-family="${F}" font-size="34" font-weight="700" fill="${INK}">${esc(title)}</text>
    <text x="150" y="112" font-family="${F}" font-size="28" font-weight="500" fill="${MUTED}">${esc(sub)}</text>
    <circle cx="700" cy="75" r="28" fill="${done ? MINT : MARI}"/>
    ${done ? `<path d="M686 75 l9 10 l17 -19" stroke="#fff" stroke-width="6" fill="none" stroke-linecap="round" stroke-linejoin="round"/>` : `<circle cx="700" cy="75" r="8" fill="#fff"/>`}
  </g>`;
  const clock = (yy) => `<g transform="translate(185,${yy + 75})"><circle r="28" fill="none" stroke="${PLUM}" stroke-width="6"/><path d="M0 -14 V0 l12 8" stroke="${PLUM}" stroke-width="6" fill="none" stroke-linecap="round"/></g>`;
  const cal = (yy) => `<g transform="translate(157,${yy + 50})"><rect width="56" height="52" rx="8" fill="none" stroke="${PLUM}" stroke-width="6"/><path d="M0 18 H56 M16 -6 V8 M40 -6 V8" stroke="${PLUM}" stroke-width="6" stroke-linecap="round"/></g>`;
  let s = card(y, "Alarm: BP tablet", "Every day, 8:00 PM", true) + clock(y); y += 180;
  s += card(y, "Eye doctor", "Friday, added to calendar", true) + cal(y); y += 210;
  return phone(statusBar() + header("Bharosa", "Do it for me") + ub.svg + s +
    caption(y, "Done. Your alarm is set for 8 PM every night, and Friday's visit is in your calendar.", 330) + micBar());
}
// 3. Confirm screen (safety)
function confirmScreen() {
  const ub = userBubble(330, "My phone says storage is full", "YOU SAID (HINDI)");
  let y = 330 + ub.h + 70;
  let s = step(y, "ok", "Found 1.4 GB of old forwarded videos") ; y += 110;
  s += `<g transform="translate(110,${y})"><rect width="760" height="560" rx="44" fill="${INK}"/>
   <text x="50" y="90" font-family="${F}" font-size="28" font-weight="700" fill="${MARI}">NEEDS YOUR YES</text>
   ${textBlock(50, 160, "Shall I delete these 23 old videos? Your photos stay safe.", { size: 44, weight: 700, color: "#FFFFFF", max: 24 })}
   <rect x="50" y="380" width="315" height="130" rx="65" fill="${MINT}"/>
   <text x="207" y="462" font-family="${F}" font-size="46" font-weight="800" fill="#fff" text-anchor="middle">Say “Yes”</text>
   <rect x="395" y="380" width="315" height="130" rx="65" fill="none" stroke="#fff" stroke-width="4"/>
   <text x="552" y="462" font-family="${F}" font-size="46" font-weight="800" fill="#fff" text-anchor="middle">“No”</text></g>`;
  y += 600;
  s += `<text x="490" y="${y + 20}" font-family="${F}" font-size="28" font-weight="600" fill="${MUTED}" text-anchor="middle">Anything I change can be undone</text>`;
  return phone(statusBar() + header("Bharosa", "Fix my phone") + ub.svg + s + micBar("Waiting for your answer"));
}

// 4. Built-in overlay on a home screen
function systemScreen() {
  let g = `<rect x="70" y="70" width="840" height="1780" fill="#2A1A5E"/>
   <rect x="70" y="70" width="840" height="1780" fill="url(#wall)"/>`;
  const apps = ["Phone", "Messages", "Camera", "Photos", "Clock", "Calendar", "Maps", "Settings"];
  apps.forEach((a, i) => {
    const x = 150 + (i % 4) * 190, y = 330 + Math.floor(i / 4) * 230;
    g += `<rect x="${x}" y="${y}" width="130" height="130" rx="36" fill="#FFFFFF" opacity="0.92"/>
     <text x="${x + 65}" y="${y + 175}" font-family="${F}" font-size="26" font-weight="600" fill="#FFFFFF" text-anchor="middle">${a}</text>`;
  });
  g += `<text x="490" y="250" font-family="${F}" font-size="96" font-weight="300" fill="#FFFFFF" text-anchor="middle">8:02</text>`;
  g += `<rect x="70" y="70" width="840" height="1780" fill="#0B0620" opacity="0.45"/>`;
  // bottom sheet
  g += `<g transform="translate(70,950)"><rect width="840" height="960" rx="70" fill="#FFFFFF"/>
    <rect x="370" y="26" width="100" height="10" rx="5" fill="#D7D2E6"/>
    <text x="70" y="120" font-family="${F}" font-size="26" font-weight="700" fill="${MUTED}">BUILT INTO THE PHONE  ·  OPENED FROM THE SIDE KEY</text>
    <circle cx="420" cy="300" r="110" fill="${MARI}"/>
    <rect x="396" y="236" width="48" height="84" rx="24" fill="${INK}"/>
    <path d="M372 300 a48 48 0 0 0 96 0 M420 348 v26" stroke="${INK}" stroke-width="10" fill="none" stroke-linecap="round"/>
    <circle cx="420" cy="300" r="150" fill="none" stroke="${MARI}" stroke-width="6" opacity="0.45"/>
    <circle cx="420" cy="300" r="190" fill="none" stroke="${MARI}" stroke-width="4" opacity="0.2"/>
    <text x="420" y="560" font-family="${F}" font-size="50" font-weight="800" fill="${INK}" text-anchor="middle">Bharosa is listening</text>
    <text x="420" y="625" font-family="${F}" font-size="34" font-weight="500" fill="${MUTED}" text-anchor="middle">Tell me what's wrong, in Telugu,</text>
    <text x="420" y="670" font-family="${F}" font-size="34" font-weight="500" fill="${MUTED}" text-anchor="middle">Hindi or English</text>
    <g transform="translate(130,730)"><rect width="580" height="76" rx="38" fill="${LILAC}"/>
     <text x="290" y="50" font-family="${F}" font-size="28" font-weight="700" fill="${PLUM}" text-anchor="middle">Works offline  ·  nothing leaves the phone</text></g>
  </g>`;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="980" height="1920" viewBox="0 0 980 1920">
  <defs>
    <filter id="sh" x="-20%" y="-10%" width="140%" height="130%"><feDropShadow dx="0" dy="24" stdDeviation="28" flood-color="#140A33" flood-opacity="0.35"/></filter>
    <clipPath id="scr"><rect x="70" y="70" width="840" height="1780" rx="78"/></clipPath>
    <radialGradient id="wall" cx="30%" cy="20%" r="90%"><stop offset="0" stop-color="#8B6FD1"/><stop offset="0.6" stop-color="#3B1F78"/><stop offset="1" stop-color="#1C1240"/></radialGradient>
  </defs>
  <rect x="40" y="40" width="900" height="1840" rx="108" fill="#15102A" filter="url(#sh)"/>
  <g clip-path="url(#scr)">${g}</g>
  <circle cx="490" cy="118" r="17" fill="#15102A"/>
</svg>`;
}

// Menu maze illustration: stacked settings screens, 1400x1000
function maze() {
  const screens = [
    ["Settings", ["Network & internet", "Connected devices", "Apps", "Notifications", "Battery"]],
    ["Apps", ["See all 64 apps", "Default apps", "Special app access", "App battery usage"]],
    ["WhatsApp", ["Storage & cache", "Mobile data", "Battery", "Notifications"]],
    ["Notifications", ["All WhatsApp notifications", "Message notifications", "Group notifications"]],
  ];
  let g = "";
  screens.forEach(([t, items], i) => {
    const x = 60 + i * 230, y = 40 + i * 120, w = 560, h = 760;
    const hl = [2, 0, 3, 0][i];
    g += `<g transform="translate(${x},${y})" filter="url(#sh)">
      <rect width="${w}" height="${h}" rx="44" fill="#FFFFFF"/>
      <text x="44" y="92" font-family="${F}" font-size="40" font-weight="800" fill="${INK}">${t}</text>
      ${items.map((it, j) => `<g transform="translate(28,${140 + j * 108})">
        <rect width="${w - 56}" height="88" rx="20" fill="${j === hl ? LILAC : "#F7F6FA"}" ${j === hl ? `stroke="${MARI}" stroke-width="5"` : ""}/>
        <text x="28" y="56" font-family="${F}" font-size="${it.length > 22 ? 26 : 30}" font-weight="${j === hl ? 700 : 500}" fill="${j === hl ? INK : MUTED}">${esc(it)}</text>
        ${i === 3 && j === 0 ? `<rect x="${w - 56 - 110}" y="24" width="80" height="40" rx="20" fill="#C9C3D9"/><circle cx="${w - 56 - 90}" cy="44" r="16" fill="#fff"/>` : ""}
      </g>`).join("")}
      <text x="${w - 50}" y="${h - 40}" font-family="${F}" font-size="30" font-weight="800" fill="${MARI}" text-anchor="end">${i + 1}</text>
    </g>`;
  });
  // question bubbles
  g += `<g transform="translate(1180,90)"><circle r="70" fill="${MARI}"/><text y="30" font-family="${F}" font-size="90" font-weight="800" fill="${INK}" text-anchor="middle">?</text></g>`;
  g += `<g transform="translate(1290,250)"><circle r="44" fill="${PLUM}"/><text y="20" font-family="${F}" font-size="58" font-weight="800" fill="#fff" text-anchor="middle">?</text></g>`;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="1400" height="1220" viewBox="0 0 1400 1220">
  <defs><filter id="sh" x="-20%" y="-20%" width="140%" height="140%"><feDropShadow dx="0" dy="14" stdDeviation="18" flood-color="#140A33" flood-opacity="0.22"/></filter></defs>${g}</svg>`;
}

// Title background: deep ink with soft glows and voice waves
function titleBg() {
  const W = 2667, H = 1500;
  let waves = "";
  for (let i = 0; i < 46; i++) {
    const h = 40 + 260 * Math.abs(Math.sin(i * 0.47) * Math.cos(i * 0.21));
    waves += `<rect x="${120 + i * 34}" y="${1240 - h / 2}" width="14" height="${h}" rx="7" fill="${MARI}" opacity="${0.10 + 0.12 * Math.abs(Math.sin(i * 0.3))}"/>`;
  }
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}">
  <defs>
   <radialGradient id="g1" cx="78%" cy="38%" r="55%"><stop offset="0" stop-color="#5A2FA8" stop-opacity="0.95"/><stop offset="1" stop-color="${INK}" stop-opacity="0"/></radialGradient>
   <radialGradient id="g2" cx="12%" cy="95%" r="45%"><stop offset="0" stop-color="${MARI}" stop-opacity="0.28"/><stop offset="1" stop-color="${INK}" stop-opacity="0"/></radialGradient>
  </defs>
  <rect width="${W}" height="${H}" fill="${INK}"/><rect width="${W}" height="${H}" fill="url(#g1)"/><rect width="${W}" height="${H}" fill="url(#g2)"/>
  ${waves}</svg>`;
}

// Small pattern for content-slide corner: none (keep clean). Persona avatar (abstract, warm)
function avatar() {
  return `<svg xmlns="http://www.w3.org/2000/svg" width="800" height="800" viewBox="0 0 800 800">
  <circle cx="400" cy="400" r="400" fill="${LILAC}"/>
  <clipPath id="c"><circle cx="400" cy="400" r="400"/></clipPath>
  <g clip-path="url(#c)">
   <path d="M120 820 C140 600 250 540 400 540 C550 540 660 600 680 820 Z" fill="${PLUM}"/>
   <path d="M260 560 C300 640 500 640 540 560 L560 600 C500 700 300 700 240 600 Z" fill="${MARI}"/>
   <rect x="360" y="440" width="80" height="120" rx="30" fill="#B9785A"/>
   <ellipse cx="400" cy="340" rx="140" ry="160" fill="#C98B6B"/>
   <path d="M255 330 C250 200 330 160 400 160 C470 160 552 200 545 330 C530 260 480 230 400 230 C320 230 270 260 255 330 Z" fill="#D9D6E0"/>
   <circle cx="400" cy="150" r="58" fill="#D9D6E0"/>
   <circle cx="345" cy="350" r="38" fill="none" stroke="${INK}" stroke-width="10"/>
   <circle cx="455" cy="350" r="38" fill="none" stroke="${INK}" stroke-width="10"/>
   <path d="M383 350 h34" stroke="${INK}" stroke-width="10"/>
   <path d="M360 420 q40 26 80 0" stroke="${INK}" stroke-width="9" fill="none" stroke-linecap="round"/>
   <circle cx="400" cy="270" r="9" fill="${RED}"/>
  </g></svg>`;
}

(async () => {
  const jobs = [["phone_fix", fixScreen()], ["phone_do", doScreen()], ["phone_confirm", confirmScreen()], ["phone_system", systemScreen()],
    ["maze", maze()], ["title_bg", titleBg()], ["avatar", avatar()]];
  for (const [n, svg] of jobs) {
    fs.writeFileSync(`img/${n}.svg`, svg);
    await sharp(Buffer.from(svg), { density: 96 }).png().toFile(`img/${n}.png`);
    console.log("wrote", n);
  }
})();
