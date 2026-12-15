/* Bharosa engineer's notebook: scroll-driven isometric build drawing, pen cursor, reveals. No libraries. */
(function () {
  "use strict";
  const NS = "http://www.w3.org/2000/svg";
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => Array.from(r.querySelectorAll(s));
  const clamp = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v));
  const ease = (t) => 1 - Math.pow(1 - t, 3);
  const reduced = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const el = (tag, attrs = {}, parent) => {
    const e = document.createElementNS(NS, tag);
    for (const k in attrs) e.setAttribute(k, attrs[k]);
    if (parent) parent.appendChild(e);
    return e;
  };
  const C30 = Math.cos(Math.PI / 6), S30 = 0.5;

  // ---------- isometric helpers ----------
  function projector(cx, cy) {
    return (x, y, z) => [cx + (x - y) * C30, cy + (x + y) * S30 - z];
  }
  const pt = (p) => p[0].toFixed(1) + " " + p[1].toFixed(1);
  // outline of a slab: top rhombus, then the three visible verticals, then the two visible bottom edges
  function slabPaths(P, x0, y0, W, D, z, h) {
    const T = (x, y) => P(x, y, z + h), B = (x, y) => P(x, y, z);
    const a = T(x0, y0), b = T(x0 + W, y0), c = T(x0 + W, y0 + D), d = T(x0, y0 + D);
    const bb = B(x0 + W, y0), bc = B(x0 + W, y0 + D), bd = B(x0, y0 + D);
    return {
      edge: `M${pt(a)}L${pt(b)}L${pt(c)}L${pt(d)}Z M${pt(d)}L${pt(bd)}L${pt(bc)}L${pt(bb)}L${pt(b)} M${pt(c)}L${pt(bc)}`,
      top: `M${pt(a)}L${pt(b)}L${pt(c)}L${pt(d)}Z`,
      right: `M${pt(b)}L${pt(c)}L${pt(bc)}L${pt(bb)}Z`,
      front: `M${pt(d)}L${pt(c)}L${pt(bc)}L${pt(bd)}Z`,
      anchor: P(x0 + W, y0, z + h / 2),
      plane: [C30, S30, -C30, S30, ...P(x0, y0, z + h)]
    };
  }
  function boxPaths(P, x0, y0, W, D, z, H) {
    // all 12 edges, for a wireframe guard box
    const p = (x, y, zz) => pt(P(x, y, zz));
    const X = x0 + W, Y = y0 + D, Z = z + H;
    return `M${p(x0, y0, Z)}L${p(X, y0, Z)}L${p(X, Y, Z)}L${p(x0, Y, Z)}Z` +
      `M${p(x0, Y, Z)}L${p(x0, Y, z)}L${p(X, Y, z)}L${p(X, y0, z)}L${p(X, y0, Z)}` +
      `M${p(X, Y, Z)}L${p(X, Y, z)}` +
      `M${p(x0, y0, Z)}L${p(x0, y0, z)}L${p(x0, Y, z)} M${p(x0, y0, z)}L${p(X, y0, z)}`;
  }

  function makePen(svg) {
    const g = el("g", { class: "svg-pen", opacity: 0 }, svg);
    el("circle", { class: "ring", r: 7 }, g);
    el("path", { class: "cross", d: "M-16 0H-9M9 0H16M0 -16V-9M0 9V16" }, g);
    const t = el("text", { x: 12, y: -10 }, g);
    return {
      at(x, y, show = true) {
        g.setAttribute("transform", `translate(${x.toFixed(1)} ${y.toFixed(1)})`);
        g.setAttribute("opacity", show ? 1 : 0);
        t.textContent = `${Math.round(x)}, ${Math.round(y)}`;
      },
      hide() { g.setAttribute("opacity", 0); }
    };
  }
  function prepDash(path) {
    const L = path.getTotalLength();
    path.style.strokeDasharray = L + " " + L;
    path.style.strokeDashoffset = L;
    return L;
  }

  // ---------- build sheet data ----------
  const LAYERS = [
    { k: "Voice in", sub: "mic · push to talk", fill: "#fbecc5", side: "#e9cf86", glyph: "🎙",
      one: "The user just talks, in their own language.",
      does: "The user presses the assistant side key and says one sentence in Telugu, Hindi or English. A big home-screen tile and a floating mic do the same. There is nothing to read or type.",
      helps: "People who can't read English menus, can't type comfortably, or have weak eyesight.",
      spec: "way in : default assistant (side key)\nalso   : home tile + floating mic\nlangs  : te-IN · hi-IN · en-IN\nto test: side key on OriginOS India",
      say: "“నా మెసేజ్‌లు రావడం లేదు”" },
    { k: "Speech to text", sub: "IndicConformer on the CPU", fill: "#d6ede4", side: "#9fcdb9", glyph: "≋",
      one: "The sentence becomes text on the phone itself.",
      does: "Silero VAD finds the speech, then AI4Bharat's IndicConformer, one small model per language, turns it into text on the phone's CPU. No audio is sent anywhere.",
      helps: "Villages and buildings with weak signal, and every case where the internet is the thing that's broken.",
      spec: "engine : IndicConformer int8, sherpa-onnx\nproven : Hindi 14.2% WER, 236 ms/sentence\nweak   : Telugu, test on real speakers\ncap    : 10 s per sentence, ~350 MB",
      say: "audio → “my messages aren't coming”" },
    { k: "Planner LLM", sub: "Qwen3 1.7B on the NPU", fill: "#cfe6f0", side: "#93c3d6", glyph: "◇",
      one: "A small language model works out what is wrong and what to do.",
      does: "Reads the sentence and returns only a recipe name and its details as JSON, about 20 to 40 tokens, from a fixed list. It never drives the phone freely.",
      helps: "Vague complaints like “messages aren't coming” get a real diagnosis: network, then notifications, then battery limits.",
      spec: "model  : Qwen3 1.7B Q4_0, llama.cpp\nchip   : Hexagon NPU, CPU fallback\nproven : 45.1 tok/s (8 Elite Gen 5)\nplan B : Gemma 4 E2B, LiteRT-LM GPU",
      say: "intent = fix.messages_not_arriving" },
    { k: "Tested recipes", sub: "10 fixes + 10 tasks", fill: "#e4e0f3", side: "#b7aedb", glyph: "☰",
      one: "The model chooses from steps we have already tested.",
      does: "Each recipe has checks before it starts, the exact steps, a check that it worked, and the steps to undo it.",
      helps: "Reliability. The phone is driven by known, tested paths, not by a model improvising taps.",
      spec: "recipe  : pre-check → steps → verify → undo\nv1 scope: 10 fixes, 10 everyday tasks\nformat  : versioned, per Android/OriginOS",
      say: "check network ✓ · notifications ✗ · battery ✗" },
    { k: "Act on the phone", sub: "intents first, a11y last", fill: "#d9ecd2", side: "#a6cf98", glyph: "☝",
      one: "Bharosa opens the right screen and does the taps itself.",
      does: "Runs each step with the most reliable tool first: intents and Settings panels, then settings writes, then other apps' AppFunctions, and the accessibility service only where no API exists, checking the screen after every tap.",
      helps: "The user never has to find a setting. It also adapts when a Settings screen moves after an update.",
      spec: "1 intents + Settings panels\n2 settings writes (adb grant)\n3 AppFunctions of other apps\n4 a11y taps, screen check each",
      say: "toggle “All WhatsApp notifications” → on" },
    { k: "Verify and speak", sub: "check, then speak", fill: "#f6dcd2", side: "#e0ab99", glyph: "✓",
      one: "It checks that the fix worked, then says so out loud.",
      does: "Reads the setting back, confirms the fix, and speaks every step and the result with captions. Every change goes into an undo log.",
      helps: "The user hears exactly what changed. Family can trust it, because one sentence puts everything back.",
      spec: "verify : read the setting back\nspeak  : Android TTS, te/hi voice\nbackup : Piper or Indic tiny TTS\nlog    : every change, undoable",
      say: "“అయిపోయింది. ఇప్పుడు మీ మెసేజ్‌లు వస్తాయి.”" },
    { k: "Built into the phone", sub: "recipes as AppFunctions", fill: "#d5ddd8", side: "#9fb1a8", glyph: "▣",
      one: "The base: every recipe is also an Android AppFunction, so the phone's own agent can call it.",
      does: "Today Bharosa is an app. Each recipe is also published as an AppFunction, the standard vivo's Blue Heart agent platform already accepts in China. So vivo could ship the recipe library as a system feature without rebuilding it.",
      helps: "Elders get it with the phone, with no app to find or set up. Google Play bars AI that acts through accessibility on its own, so the phone maker is the natural home.",
      spec: "today  : an app, installed by adb\nexposes: every recipe as an AppFunction\nproven : vivo takes AppFunctions (China)\nassumed: the same on India's iQOO 16",
      say: "0 cloud calls" },
    { k: "Safety gate", sub: "wraps every layer", guard: true,
      one: "A rule that sits around everything: risky steps wait for a spoken yes.",
      does: "Anything that sends, pays, deletes or could lose data stops and asks first. Nothing it reads, like contacts or messages, leaves the phone.",
      helps: "People who can't easily check what an app did on their behalf. Try the storage demo below to see the yes step.",
      spec: "needs yes: delete · send · pay · share\nprivacy  : no screen data leaves the phone\nundo     : one sentence",
      say: "“46 videos, 9.6 GB. Delete them? Say yes or no.”" }
  ];
  const FINAL = {
    k: "Assembled", one: "Every layer fits inside one phone and runs without the cloud.",
    does: "One sentence goes in at the top. It passes through every layer on the device and comes out as a fix the user can hear.",
    helps: "Scroll on to try it yourself on the mock phone.",
    spec: "in   : one spoken sentence\nout  : a verified fix, spoken aloud\ncloud: none (routes go to the Maps app)",
    say: "one sentence in → the fix comes out"
  };
  const STEPS = LAYERS.length + 1;

  // ---------- build sheet ----------
  const bsvg = $("#build-svg");
  const build = $("#sheet-build");
  let buildState = null;

  function initBuild() {
    if (!bsvg || !build) return;
    const P = projector(230, 362);
    const W = 230, D = 150, H = 16;
    const N = LAYERS.length - 1; // six slabs
    const GAP0 = 52, GAP1 = 40;
    // faint ground plane grid in isometric
    const ground = el("g", { opacity: 0.55 }, bsvg);
    for (let i = -40; i <= W + 40; i += 30) el("path", { d: `M${pt(P(i, -40, -26))}L${pt(P(i, D + 40, -26))}`, stroke: "#9cc293", "stroke-width": 0.8 }, ground);
    for (let j = -40; j <= D + 40; j += 30) el("path", { d: `M${pt(P(-40, j, -26))}L${pt(P(W + 40, j, -26))}`, stroke: "#9cc293", "stroke-width": 0.8 }, ground);

    const guardG = el("g", {}, bsvg);
    const slabsG = el("g", {}, bsvg);
    const labelsG = el("g", {}, bsvg);
    const flowG = el("g", {}, bsvg);
    const pen = makePen(bsvg);

    const zFor = (i, gap) => (N - 1 - i) * gap; // layer 0 on top
    const slabs = [];
    for (let i = 0; i < N; i++) {
      const L = LAYERS[i];
      const g = el("g", {}, slabsG);
      const right = el("path", { class: "iso-side", fill: L.side, opacity: 0 }, g);
      const front = el("path", { class: "iso-side", fill: L.side, opacity: 0, style: "filter:brightness(1.08)" }, g);
      const top = el("path", { class: "iso-top", fill: L.fill, opacity: 0 }, g);
      const plane = el("g", { opacity: 0 }, g);
      el("text", { x: 18, y: 42, style: "font:600 30px Inter,sans-serif", fill: "#12352b" }, plane).textContent = L.glyph;
      el("text", { x: 62, y: 38, class: "iso-lbl", style: "font-size:15px" }, plane).textContent = L.k;
      el("text", { x: 62, y: 56, class: "iso-sub" }, plane).textContent = "layer " + (i + 1);
      for (let r = 0; r < 4; r++) el("path", { d: `M${14 + r * 50} ${D - 22}h36`, stroke: "#12352b", "stroke-width": 1.4, opacity: 0.35 }, plane);
      const edge = el("path", { class: "iso-edge" }, g);
      const lead = el("path", { class: "iso-lead", opacity: 0 }, labelsG);
      const lbl = el("text", { class: "iso-lbl", opacity: 0 }, labelsG);
      const sub = el("text", { class: "iso-sub", opacity: 0 }, labelsG);
      lbl.textContent = (i + 1) + "  " + L.k;
      sub.textContent = L.sub;
      slabs.push({ g, right, front, top, plane, edge, lead, lbl, sub, len: 0 });
    }
    // guard
    const guard = el("path", { fill: "none", stroke: "#e8a317", "stroke-width": 2.2, "stroke-linejoin": "round" }, guardG);
    const guardFill = el("path", { fill: "#e8a317", opacity: 0 }, guardG);
    const gLead = el("path", { class: "iso-lead", opacity: 0 }, labelsG);
    const gLbl = el("text", { class: "iso-lbl", opacity: 0, fill: "#9a6a00" }, labelsG);
    gLbl.textContent = "8  Safety gate";
    const gSub = el("text", { class: "iso-sub", opacity: 0 }, labelsG);
    gSub.textContent = "spoken yes · undo · private";
    // flow: speech bubble in, packet, result out
    const bubbleIn = el("g", { opacity: 0 }, flowG);
    el("path", { d: "M0 0h188a10 10 0 0 1 10 10v22a10 10 0 0 1-10 10H40l-14 12 2-12H10A10 10 0 0 1 0 32V10A10 10 0 0 1 10 0z", fill: "#fff", stroke: "#12352b", "stroke-width": 1.5 }, bubbleIn);
    el("text", { x: 14, y: 27, style: "font:600 14px 'Noto Sans Telugu',Inter,sans-serif", fill: "#12352b" }, bubbleIn).textContent = "నా మెసేజ్‌లు రావడం లేదు";
    const bubbleOut = el("g", { opacity: 0 }, flowG);
    el("rect", { width: 190, height: 40, rx: 10, fill: "#0e7c6b", stroke: "#12352b", "stroke-width": 1.5 }, bubbleOut);
    el("text", { x: 14, y: 26, style: "font:700 14px Inter,sans-serif", fill: "#fff" }, bubbleOut).textContent = "✓ Fixed, and said aloud";
    const packet = el("circle", { class: "packet", r: 7, opacity: 0 }, flowG);
    const rail = el("path", { fill: "none", stroke: "#e8a317", "stroke-width": 2, "stroke-dasharray": "2 5", opacity: 0 }, flowG);
    const finalNote = el("text", { class: "iso-hand", opacity: 0 }, flowG);
    finalNote.textContent = "all of it fits in one phone ↓";

    function layout(gap) {
      for (let i = 0; i < N; i++) {
        const s = slabs[i], z = zFor(i, gap);
        const p = slabPaths(P, 0, 0, W, D, z, H);
        s.edge.setAttribute("d", p.edge);
        s.top.setAttribute("d", p.top);
        s.right.setAttribute("d", p.right);
        s.front.setAttribute("d", p.front);
        s.plane.setAttribute("transform", `matrix(${p.plane.map((v) => v.toFixed(3)).join(" ")})`);
        const [ax, ay] = p.anchor;
        const lx = 452, ly = ay + 4;
        s.lead.setAttribute("d", `M${ax.toFixed(1)} ${ay.toFixed(1)}L${lx - 8} ${ly.toFixed(1)}`);
        s.lbl.setAttribute("x", lx); s.lbl.setAttribute("y", ly);
        s.sub.setAttribute("x", lx); s.sub.setAttribute("y", ly + 15);
      }
      const topZ = zFor(0, gap) + H;
      const m = 16;
      guard.setAttribute("d", boxPaths(P, -m, -m, W + 2 * m, D + 2 * m, -12, topZ + 24));
      guardFill.setAttribute("d", slabPaths(P, -m, -m, W + 2 * m, D + 2 * m, -12, topZ + 24).top);
      const ga = P(-m, D + m, -12); // bottom-left corner of the guard box
      gLead.setAttribute("d", `M${ga[0].toFixed(1)} ${ga[1].toFixed(1)}L${(ga[0] - 24).toFixed(1)} ${(ga[1] + 34).toFixed(1)}`);
      gLbl.setAttribute("x", 4); gLbl.setAttribute("y", ga[1] + 50);
      gSub.setAttribute("x", 4); gSub.setAttribute("y", ga[1] + 65);
      const c0 = P(W / 2, D / 2, topZ + 40), c1 = P(W / 2, D / 2, -60);
      rail.setAttribute("d", `M${pt(c0)}L${pt(c1)}`);
      bubbleIn.setAttribute("transform", `translate(${(c0[0] - 30).toFixed(1)} ${(c0[1] - 78).toFixed(1)})`);
      bubbleOut.setAttribute("transform", `translate(${(c1[0] - 215).toFixed(1)} ${(c1[1] + 22).toFixed(1)})`);
      finalNote.setAttribute("x", 20); finalNote.setAttribute("y", 30);
      return { c0, c1 };
    }
    let rails = layout(GAP0);
    slabs.forEach((s) => (s.len = prepDash(s.edge)));
    const guardLen = prepDash(guard);

    // step buttons
    const stepsBox = $("#build-steps");
    const btns = [...LAYERS, FINAL].map((L, i) => {
      const b = document.createElement("button");
      b.type = "button";
      b.textContent = (i < LAYERS.length ? i + 1 + " " : "") + L.k;
      b.addEventListener("click", () => {
        const r = build.getBoundingClientRect();
        const span = build.offsetHeight - window.innerHeight;
        const y = window.scrollY + r.top + span * ((i + (i === STEPS - 1 ? 0.97 : 0.72)) / STEPS);
        window.scrollTo({ top: y, behavior: reduced ? "auto" : "smooth" });
      });
      stepsBox && stepsBox.appendChild(b);
      return b;
    });

    // side panel
    const panel = $("#build-panel");
    let shown = -1;
    function showPanel(i) {
      if (i === shown) return;
      shown = i;
      const L = i < LAYERS.length ? LAYERS[i] : FINAL;
      $("#bp-no").textContent = i < LAYERS.length ? `Layer ${i + 1} of ${LAYERS.length}` : "All layers";
      $("#bp-title").textContent = L.k;
      $("#bp-one").textContent = L.one;
      $("#bp-does").textContent = L.does;
      $("#bp-helps").textContent = L.helps;
      $("#bp-spec").textContent = L.spec;
      $("#bp-say").textContent = L.say;
      panel.classList.remove("swap"); void panel.offsetWidth; panel.classList.add("swap");
      btns.forEach((b, j) => { b.classList.toggle("on", j === i); b.classList.toggle("done", j < i); });
    }

    let lastGap = GAP0;
    function frame(p) {
      // p: 0..1 across the pinned section
      const s = p * STEPS;
      const active = Math.min(STEPS - 1, Math.floor(s));
      showPanel(active);
      let penSet = false;
      // final compress
      const fin = clamp(s - LAYERS.length);
      const gap = GAP0 + (GAP1 - GAP0) * ease(clamp(fin / 0.45));
      if (Math.abs(gap - lastGap) > 0.05) { rails = layout(gap); lastGap = gap; }
      for (let i = 0; i < N; i++) {
        const t = clamp(s - i);
        const o = slabs[i];
        const draw = clamp(t / 0.55);
        o.edge.style.opacity = t > 0 ? 1 : 0;
        o.edge.style.strokeDashoffset = (o.len * (1 - draw)).toFixed(1);
        const face = clamp((t - 0.42) / 0.25);
        o.top.setAttribute("opacity", face);
        o.right.setAttribute("opacity", face);
        o.front.setAttribute("opacity", face);
        o.plane.setAttribute("opacity", clamp((t - 0.58) / 0.2));
        const lab = clamp((t - 0.66) / 0.22);
        o.lead.setAttribute("opacity", lab);
        o.lbl.setAttribute("opacity", lab);
        o.sub.setAttribute("opacity", lab);
        if (!penSet && t > 0 && draw < 1) {
          const q = o.edge.getPointAtLength(o.len * draw);
          pen.at(q.x, q.y); penSet = true;
        }
      }
      // guard (layer 7)
      const tg = clamp(s - N);
      const gd = clamp(tg / 0.6);
      guard.style.opacity = tg > 0 ? 1 : 0;
      guard.style.strokeDashoffset = (guardLen * (1 - gd)).toFixed(1);
      guardFill.setAttribute("opacity", clamp((tg - 0.55) / 0.3) * 0.12);
      const gl = clamp((tg - 0.6) / 0.25);
      gLead.setAttribute("opacity", gl); gLbl.setAttribute("opacity", gl); gSub.setAttribute("opacity", gl);
      if (!penSet && tg > 0 && gd < 1) {
        const q = guard.getPointAtLength(guardLen * gd);
        pen.at(q.x, q.y); penSet = true;
      }
      // final flow
      const flow = clamp((fin - 0.35) / 0.55);
      bubbleIn.setAttribute("opacity", clamp((fin - 0.3) / 0.2));
      rail.setAttribute("opacity", clamp(fin / 0.3));
      finalNote.setAttribute("opacity", clamp((fin - 0.2) / 0.3));
      packet.setAttribute("opacity", flow > 0 && flow < 1 ? 1 : 0);
      if (flow > 0) {
        const { c0, c1 } = rails;
        packet.setAttribute("cx", c0[0] + (c1[0] - c0[0]) * flow);
        packet.setAttribute("cy", c0[1] + (c1[1] - c0[1]) * flow);
        if (!penSet && flow < 1) { pen.at(c0[0] + (c1[0] - c0[0]) * flow + 0.01, c0[1] + (c1[1] - c0[1]) * flow); penSet = true; }
      }
      bubbleOut.setAttribute("opacity", clamp((flow - 0.85) / 0.15));
      if (!penSet) pen.hide();
    }
    buildState = { frame };
  }

  function buildProgress() {
    const r = build.getBoundingClientRect();
    const span = build.offsetHeight - window.innerHeight;
    return clamp(-r.top / span);
  }
  function sizeBuild() {
    if (!build) return;
    const vh = window.innerHeight;
    build.style.height = Math.round(STEPS * vh * 0.85 + vh) + "px";
  }

  // ---------- cover drawing (plays once on load) ----------
  function initCover() {
    const svg = $("#cover-svg");
    if (!svg) return;
    const P = projector(250, 150);
    const W = 150, D = 270, H = 16;
    const paths = [];
    const add = (d, cls, extra = {}) => { const p = el("path", Object.assign({ d, class: cls }, extra), svg); paths.push(p); return p; };
    const s = slabPaths(P, 0, 0, W, D, 0, H);
    el("path", { d: s.right, fill: "#b9d7b0" }, svg).classList.add("cv-fill");
    el("path", { d: s.front, fill: "#cfe6c6" }, svg).classList.add("cv-fill");
    el("path", { d: s.top, fill: "#12352b" }, svg).classList.add("cv-fill");
    add(s.edge, "iso-edge");
    // screen inset and its content, drawn on the top plane
    const plane = el("g", { transform: `matrix(${s.plane.map((v) => v.toFixed(3)).join(" ")})` }, svg);
    plane.classList.add("cv-fill");
    el("rect", { x: 10, y: 14, width: W - 20, height: D - 40, rx: 10, fill: "#e9f3e4" }, plane);
    el("rect", { x: 22, y: 30, width: 90, height: 14, rx: 7, fill: "#e8a317" }, plane);
    el("rect", { x: 22, y: 54, width: 106, height: 10, rx: 5, fill: "#9cc293" }, plane);
    el("rect", { x: 22, y: 72, width: 80, height: 10, rx: 5, fill: "#9cc293" }, plane);
    for (let i = 0; i < 3; i++) {
      el("rect", { x: 22, y: 104 + i * 36, width: 106, height: 26, rx: 6, fill: "#fff", stroke: "#12352b", "stroke-width": 1 }, plane);
      el("circle", { cx: 112, cy: 117 + i * 36, r: 6, fill: i ? "#0e7c6b" : "#c0453b" }, plane);
    }
    el("circle", { cx: W / 2, cy: D - 13, r: 7, fill: "none", stroke: "#e9f3e4", "stroke-width": 2 }, plane);
    // dimension lines
    const d1a = P(W + 24, 0, 0), d1b = P(W + 24, D, 0);
    add(`M${pt(P(W + 6, 0, 0))}L${pt(P(W + 32, 0, 0))}M${pt(P(W + 6, D, 0))}L${pt(P(W + 32, D, 0))}M${pt(d1a)}L${pt(d1b)}`, "iso-dim");
    // speech bubble + arrow
    const bub = add("M232 26h160a12 12 0 0 1 12 12v30a12 12 0 0 1-12 12H282l-22 20 4-20h-32a12 12 0 0 1-12-12V38a12 12 0 0 1 12-12z", "iso-edge");
    bub.style.fill = "#fff";
    const bt = el("text", { x: 236, y: 60, style: "font:600 15px 'Noto Sans Telugu',Inter,sans-serif", fill: "#12352b" }, svg);
    bt.textContent = "నా మెసేజ్‌లు రావడం లేదు";
    bt.classList.add("cv-fill");
    add("M252 110 C 236 140, 222 152, 196 168", "iso-edge", { "marker-end": "" });
    const note = el("text", { x: 292, y: 118, class: "iso-hand" }, svg);
    note.textContent = "spoken, not typed";
    note.classList.add("cv-fill");
    const note2 = el("text", { x: 6, y: 440, class: "iso-hand" }, svg);
    note2.textContent = "fixed on the phone, offline ✓";
    note2.classList.add("cv-fill");

    const fills = $$(".cv-fill", svg);
    if (reduced) return;
    const lens = paths.map(prepDash);
    fills.forEach((f) => { f.style.opacity = 0; f.style.transition = "opacity .5s ease"; });
    const pen = makePen(svg);
    const total = lens.reduce((a, b) => a + b, 0);
    const dur = 2600;
    let t0 = null;
    function tick(ts) {
      if (t0 === null) t0 = ts;
      const k = clamp((ts - t0) / dur);
      let done = total * ease(k);
      for (let i = 0; i < paths.length; i++) {
        const take = Math.min(lens[i], Math.max(0, done));
        paths[i].style.strokeDashoffset = lens[i] - take;
        if (take > 0 && take < lens[i]) { const q = paths[i].getPointAtLength(take); pen.at(q.x, q.y); }
        done -= lens[i];
      }
      if (k > 0.35) fills.slice(0, 3).forEach((f) => (f.style.opacity = 1));
      if (k > 0.6) fills.forEach((f) => (f.style.opacity = 1));
      if (k < 1) requestAnimationFrame(tick); else pen.hide();
    }
    setTimeout(() => requestAnimationFrame(tick), 250);
  }

  // ---------- page pen cursor ----------
  function initPen() {
    const pc = $("#pen-cursor"), xy = $("#pen-xy");
    if (!pc || reduced || !window.matchMedia("(hover:hover) and (pointer:fine)").matches) return;
    let tx = 0, ty = 0, x = 0, y = 0, raf = 0;
    document.body.style.cursor = "crosshair";
    const loop = () => {
      x += (tx - x) * 0.18; y += (ty - y) * 0.18;
      pc.style.transform = `translate3d(${x.toFixed(1)}px,${y.toFixed(1)}px,0)`;
      xy.textContent = `x ${String(Math.round(tx)).padStart(3, "0")} · y ${String(Math.round(ty + window.scrollY)).padStart(4, "0")}`;
      raf = Math.abs(tx - x) + Math.abs(ty - y) > 0.3 ? requestAnimationFrame(loop) : 0;
    };
    window.addEventListener("mousemove", (e) => {
      tx = e.clientX; ty = e.clientY;
      if (!document.body.classList.contains("pen-on")) { x = tx; y = ty; document.body.classList.add("pen-on"); }
      const over = e.target.closest && e.target.closest(".phone,.panel,a,button,input,.build-panel");
      pc.style.opacity = over ? 0 : "";
      if (!raf) raf = requestAnimationFrame(loop);
    }, { passive: true });
    document.addEventListener("mouseleave", () => (pc.style.opacity = 0));
  }

  // ---------- reveals, nav, meter ----------
  function initReveals() {
    $$(".note-card, .safety-strip, .titleblock").forEach((n) => n.classList.add("rv"));
    if (!("IntersectionObserver" in window) || reduced) { $$(".rv").forEach((n) => n.classList.add("in")); $("#taps") && $("#taps").classList.add("on"); return; }
    const io = new IntersectionObserver((ents) => ents.forEach((e) => { if (e.isIntersecting) { e.target.classList.add("in"); io.unobserve(e.target); } }), { threshold: 0.15 });
    $$(".rv").forEach((n) => io.observe(n));
    const taps = $("#taps");
    if (taps) {
      $$("li", taps).forEach((li, i) => (li.style.transitionDelay = i * 0.12 + "s"));
      const io2 = new IntersectionObserver((ents) => ents.forEach((e) => { if (e.isIntersecting) { taps.classList.add("on"); io2.disconnect(); } }), { threshold: 0.4 });
      io2.observe(taps);
    }
  }
  const navLinks = $$(".dtop nav a");
  const meter = $("#scroll-meter");
  function onScroll() {
    const h = document.documentElement.scrollHeight - window.innerHeight;
    if (meter) meter.style.width = (100 * clamp(window.scrollY / h)).toFixed(2) + "%";
    let cur = null;
    navLinks.forEach((a) => {
      const t = $(a.getAttribute("href"));
      if (t && t.getBoundingClientRect().top < window.innerHeight * 0.4) cur = a;
    });
    navLinks.forEach((a) => a.classList.toggle("on", a === cur));
    if (buildState) buildState.frame(reduced ? 1 : buildProgress());
  }

  // keep the mock phone in view when a demo starts
  function initDemoFocus() {
    const phone = $("#phone");
    if (!phone) return;
    const focus = () => setTimeout(() => {
      const r = phone.getBoundingClientRect();
      const top = 70;
      if (r.top < top || r.bottom > window.innerHeight) {
        const y = window.scrollY + r.top - Math.max(top, (window.innerHeight - r.height) / 2);
        window.scrollTo({ top: y, behavior: reduced ? "auto" : "smooth" });
      }
    }, 60);
    document.addEventListener("click", (e) => { if (e.target.closest && e.target.closest(".chip")) focus(); });
    const ask = $("#ask");
    ask && ask.addEventListener("submit", focus);
  }

  // ---------- proof meter beside the mock phone: steps, seconds, cloud calls ----------
  function initProof() {
    const logEl = $("#log"), st = $("#pf-steps"), tm = $("#pf-time"), cl = $("#pf-cloud"), badge = $("#offline");
    if (!logEl || !st) return;
    let t0 = 0, lastAdd = 0, steps = 0, cloud = 0, timer = 0;
    const paint = (now) => {
      st.textContent = steps;
      tm.textContent = (t0 ? (now - t0) / 1000 : 0).toFixed(1) + " s";
      cl.textContent = cloud;
      cl.parentElement.classList.toggle("net", cloud > 0);
    };
    const tick = () => {
      const now = performance.now();
      if (now - lastAdd > 2500) { clearInterval(timer); timer = 0; paint(lastAdd); } else paint(now);
    };
    new MutationObserver((recs) => {
      if (recs.some((r) => r.removedNodes.length)) { t0 = 0; cloud = 0; }
      const rows = $$("div", logEl).filter((d) => !d.classList.contains("muted"));
      if (!rows.length) { t0 = lastAdd = steps = cloud = 0; clearInterval(timer); timer = 0; paint(0); return; }
      if (!t0) t0 = performance.now();
      steps = rows.filter((d) => /^\[/.test(d.textContent)).length;
      lastAdd = performance.now();
      if (!timer) timer = setInterval(tick, 100);
      paint(lastAdd);
    }).observe(logEl, { childList: true });
    if (badge) new MutationObserver(() => { if (badge.classList.contains("net")) { cloud = 1; paint(lastAdd || performance.now()); } }).observe(badge, { attributes: true, attributeFilter: ["class"] });
    paint(0);
  }

  // ---------- init ----------
  sizeBuild();
  initBuild();
  initCover();
  initPen();
  initReveals();
  initDemoFocus();
  initProof();
  let ticking = false;
  window.addEventListener("scroll", () => { if (!ticking) { ticking = true; requestAnimationFrame(() => { ticking = false; onScroll(); }); } }, { passive: true });
  window.addEventListener("resize", () => { sizeBuild(); onScroll(); });
  onScroll();
})();
