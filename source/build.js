const pptxgen = require("pptxgenjs");
const sharp = require("sharp");
const React = require("react");
const ReactDOMServer = require("react-dom/server");
const fa = require("react-icons/fa");
const { applyTheme } = require("/mnt/skills/public/pptx/scripts/apply_theme.js");

const THEME = {
  name: "Bharosa",
  headFontFace: "Calibri",
  bodyFontFace: "Calibri",
  colors: {
    dk1: "1C1240", lt1: "FFFFFF", dk2: "3B1F78", lt2: "EEE8FB",
    accent1: "F5A524", accent2: "3B1F78", accent3: "12B886", accent4: "6B6385",
    accent5: "E5484D", accent6: "8B6FD1", hlink: "3B1F78", folHlink: "6B6385",
  },
};
const HEX = THEME.colors;
const OUT = process.argv[2] || "Bharosa_iQOO_Builders_Cup.pptx";

async function icon(Comp, color, px = 256) {
  const svg = ReactDOMServer.renderToStaticMarkup(React.createElement(Comp, { color: "#" + color, size: px }));
  const buf = await sharp(Buffer.from(svg)).resize(px, px).png().toBuffer();
  return "image/png;base64," + buf.toString("base64");
}

(async () => {
  const pres = new pptxgen();
  pres.layout = "LAYOUT_WIDE"; // 13.333 x 7.5
  pres.theme = { headFontFace: THEME.headFontFace, bodyFontFace: THEME.bodyFontFace };
  pres.title = "Bharosa: the phone that fixes itself when an elder asks";
  pres.author = "[Team name]";
  const C = pres.SchemeColor;
  const W = 13.333;

  // ---------- Layouts ----------
  pres.defineSlideMaster({
    title: "Title dark",
    background: { path: "img/title_bg.png" },
    objects: [
      { placeholder: { options: { name: "title", type: "title", x: 0.7, y: 2.05, w: 7.2, h: 1.3, fontSize: 66, bold: true, color: C.background1, valign: "bottom", align: "left", margin: 0 }, text: "" } },
    ],
  });
  const footer = { text: { text: "Bharosa  ·  Smart Living track  ·  iQOO Builders Cup 2026", options: { x: 0.6, y: 7.0, w: 8, h: 0.3, fontSize: 10, color: C.accent4, margin: 0 } } };
  pres.defineSlideMaster({
    title: "Title only",
    background: { color: C.background1 },
    objects: [
      { placeholder: { options: { name: "title", type: "title", x: 0.6, y: 0.4, w: 12.1, h: 0.95, fontSize: 32, bold: true, color: C.text1, valign: "top", align: "left", margin: 0 }, text: "" } },
      footer,
    ],
    slideNumber: { x: 12.2, y: 7.0, w: 0.5, h: 0.3, fontSize: 10, color: C.accent4, align: "right" },
  });
  pres.defineSlideMaster({
    title: "Title only dark",
    background: { color: C.text1 },
    objects: [
      { placeholder: { options: { name: "title", type: "title", x: 0.6, y: 0.4, w: 12.1, h: 0.95, fontSize: 32, bold: true, color: C.background1, valign: "top", align: "left", margin: 0 }, text: "" } },
      { text: { text: "Bharosa  ·  Smart Living track  ·  iQOO Builders Cup 2026", options: { x: 0.6, y: 7.0, w: 8, h: 0.3, fontSize: 10, color: C.accent6, margin: 0 } } },
    ],
    slideNumber: { x: 12.2, y: 7.0, w: 0.5, h: 0.3, fontSize: 10, color: C.accent6, align: "right" },
  });

  // ---------- helpers ----------
  let objN = 0;
  const T = (slide, text, o) => slide.addText(text, Object.assign({ isTextBox: true, margin: 0, fontSize: 15, color: C.text1, valign: "top", objectName: "text" + (++objN) }, o));
  const card = (slide, x, y, w, h, fill = C.background2, extra = {}) =>
    slide.addShape(pres.shapes.ROUNDED_RECTANGLE, Object.assign({ x, y, w, h, rectRadius: 0.18, fill: { color: fill }, line: { type: "none" }, objectName: "card" + (++objN) }, extra));
  const shadow = () => ({ type: "outer", blur: 12, offset: 4, angle: 90, color: "1C1240", opacity: 0.14 });
  const iconDot = async (slide, x, y, d, Comp, bg = C.accent1, fg = HEX.dk1) => {
    slide.addShape(pres.shapes.OVAL, { x, y, w: d, h: d, fill: { color: bg }, line: { type: "none" }, objectName: "icon-bg" + (++objN) });
    const p = d * 0.26;
    slide.addImage({ data: await icon(Comp, fg), x: x + p, y: y + p, w: d - 2 * p, h: d - 2 * p, altText: "", objectName: "icon" + objN });
  };
  const phoneImg = (slide, name, x, y, h, rotate = 0, alt = "") =>
    slide.addImage({ path: `img/${name}.png`, x, y, h, w: h * 980 / 1920, rotate, altText: alt, objectName: name + (++objN) });
  const pill = (slide, text, x, y, w, fill, color) => {
    slide.addShape(pres.shapes.ROUNDED_RECTANGLE, { x, y, w, h: 0.44, rectRadius: 0.22, fill: { color: fill }, line: { type: "none" }, objectName: "pill" + (++objN) });
    T(slide, text, { x, y, w, h: 0.44, fontSize: 13, bold: true, color, align: "center", valign: "middle" });
  };

  // ===== Section: Idea =====
  pres.addSection({ title: "The idea" });

  // 1. Title
  {
    const s = pres.addSlide({ masterName: "Title dark", sectionTitle: "The idea" });
    T(s, "iQOO BUILDERS CUP – INDIA EDITION  ·  SMART LIVING TRACK", { x: 0.7, y: 1.45, w: 7.4, h: 0.35, fontSize: 13, bold: true, color: C.accent1, charSpacing: 1 });
    s.addText("Bharosa", { placeholder: "title" });
    T(s, "The phone that fixes itself when an elder asks. Offline, in Telugu, Hindi or English.", { x: 0.7, y: 3.5, w: 7.2, h: 1.0, fontSize: 24, color: C.background2 });
    pill(s, "Fixes the phone itself", 0.7, 4.75, 2.4, C.accent1, C.text1);
    pill(s, "Works in airplane mode", 3.22, 4.75, 2.55, C.text2, C.background1);
    pill(s, "Built for OriginOS", 5.89, 4.75, 2.25, C.text2, C.background1);
    T(s, "Team [Team name]  ·  [Member 1], [Member 2], [Member 3]", { x: 0.7, y: 6.35, w: 7.5, h: 0.35, fontSize: 14, color: C.accent6 });
    phoneImg(s, "phone_system", 8.7, 1.15, 5.5, -6, "Concept screen: Bharosa opened from the assistant button over the home screen");
    phoneImg(s, "phone_fix", 9.75, 0.7, 5.95, 4, "Concept screen: Bharosa finds and fixes switched-off WhatsApp notifications with zero cloud calls");
    s.addNotes("Bharosa means trust. It is a voice agent built into the phone for elders and first-time smartphone users. They say what is wrong in Telugu, Hindi or English, and the phone works out why and fixes itself, with no internet. It also handles everyday tasks. Screens shown are concept designs, not photos of a real device.");
  }

  // 2. Problem
  {
    const s = pres.addSlide({ masterName: "Title only", sectionTitle: "The idea" });
    s.addText("A small phone problem shouldn't mean waiting for family", { placeholder: "title" });
    card(s, 0.6, 1.6, 6.5, 1.45, C.text1);
    T(s, "149 million", { x: 0.95, y: 1.75, w: 3.2, h: 0.7, fontSize: 40, bold: true, color: C.accent1 });
    T(s, "Indians aged 60 and over in 2022", { x: 0.95, y: 2.45, w: 3.0, h: 0.45, fontSize: 14, color: C.background2 });
    T(s, "347 million", { x: 4.1, y: 1.75, w: 2.9, h: 0.7, fontSize: 40, bold: true, color: C.background1 });
    T(s, "projected by 2050 (20.8% of India)", { x: 4.1, y: 2.45, w: 2.9, h: 0.45, fontSize: 14, color: C.background2 });
    const rows = [
      [fa.FaLayerGroup, "The fix is buried", "When messages stop or data won't connect, the fix is a setting several screens deep, in English menus."],
      [fa.FaTasks, "Daily tasks take many apps", "A medicine alarm, a doctor's appointment or the route to a hospital means several apps and steps."],
      [fa.FaBook, "Help pages only explain", "Help pages and chatbots say where to tap, mostly in English, and need the internet, which is often what's broken."],
    ];
    let y = 3.35;
    for (const [ic, h, b] of rows) {
      await iconDot(s, 0.6, y, 0.62, ic, C.background2, HEX.dk2);
      T(s, h, { x: 1.45, y: y - 0.02, w: 5.6, h: 0.35, fontSize: 17, bold: true });
      T(s, b, { x: 1.45, y: y + 0.36, w: 5.6, h: 0.62, fontSize: 14, color: C.accent4 });
      y += 1.12;
    }
    T(s, "Source: UNFPA India Ageing Report 2023.", { x: 0.6, y: 6.68, w: 6.5, h: 0.25, fontSize: 10, color: C.accent4, italic: true });
    s.addImage({ path: "img/maze.png", x: 7.55, y: 1.55, w: 5.2, h: 5.2 * 1220 / 1400, altText: "Four stacked settings screens, from Settings to Apps to WhatsApp to Notifications", objectName: "maze" });
    T(s, "One fix, four screens deep: Settings › Apps › WhatsApp › Notifications", { x: 7.75, y: 6.3, w: 4.9, h: 0.4, fontSize: 12, italic: true, color: C.accent4, align: "center" });
    s.addNotes("The 149 million and 347 million figures are from UNFPA's India Ageing Report 2023. Everything else on this slide describes the everyday problem.");
  }

  // 3. User
  {
    const s = pres.addSlide({ masterName: "Title only", sectionTitle: "The idea" });
    s.addText("Built for one person: the elder holding their first smartphone", { placeholder: "title" });
    card(s, 0.6, 1.6, 4.1, 5.15, C.background2);
    s.addImage({ path: "img/avatar.png", x: 1.65, y: 1.9, w: 2.0, h: 2.0, altText: "Illustration of an older woman with glasses", objectName: "avatar" });
    T(s, "Lakshmi, 67", { x: 0.95, y: 4.1, w: 3.4, h: 0.45, fontSize: 22, bold: true, align: "center" });
    T(s, "ILLUSTRATIVE PERSONA", { x: 0.95, y: 4.55, w: 3.4, h: 0.3, fontSize: 11, bold: true, color: C.accent4, align: "center", charSpacing: 1 });
    T(s, "Retired teacher in Vijayawada. Speaks Telugu, reads little English. Her son lives in Bengaluru and fixes her phone on video calls.", { x: 0.95, y: 4.95, w: 3.4, h: 1.5, fontSize: 14, color: C.text1 });
    T(s, "Three moments in her week", { x: 5.1, y: 1.6, w: 7.5, h: 0.4, fontSize: 17, bold: true, color: C.accent4 });
    const moments = [
      ["MONDAY", "“My WhatsApp messages stopped coming.”", "She waits for her son's call to find the switch that turned off."],
      ["EVERY NIGHT", "“Did I take my BP tablet?”", "She has no reminder, because setting a repeating alarm in English menus is hard."],
      ["FRIDAY", "“When is my eye doctor?”", "The appointment is on a paper slip, not on the phone."],
    ];
    let y = 2.15;
    for (const [d, q, b] of moments) {
      card(s, 5.1, y, 7.6, 1.38, C.background1, { line: { color: C.background2, width: 1.5 }, shadow: shadow() });
      T(s, d, { x: 5.45, y: y + 0.2, w: 1.7, h: 0.3, fontSize: 12, bold: true, color: C.accent1, charSpacing: 1 });
      T(s, q, { x: 7.2, y: y + 0.16, w: 5.3, h: 0.45, fontSize: 18, bold: true, color: C.text2 });
      T(s, b, { x: 7.2, y: y + 0.66, w: 5.3, h: 0.6, fontSize: 14, color: C.accent4 });
      y += 1.58;
    }
    s.addNotes("Lakshmi is an illustrative persona, not a real user. The same need applies to first-time users in small towns and anyone who cannot read English menus.");
  }

  // 4. Solution: Fix first
  {
    const s = pres.addSlide({ masterName: "Title only", sectionTitle: "The idea" });
    s.addText("Fix first: it repairs the phone itself, then does daily tasks", { placeholder: "title" });
    T(s, "Last edition's phone agents tapped through apps or changed a setting the user named. Bharosa works out why the phone broke, and fixes it.", { x: 0.6, y: 1.45, w: 8.4, h: 0.75, fontSize: 16, color: C.accent4 });
    // Fix card (dark, large)
    card(s, 0.6, 2.4, 5.1, 3.0, C.text1);
    await iconDot(s, 0.9, 2.65, 0.7, fa.FaTools, C.accent1, HEX.dk1);
    T(s, "FIX  ·  THE CORE JOB", { x: 1.75, y: 2.68, w: 3.6, h: 0.3, fontSize: 13, bold: true, color: C.accent1, charSpacing: 2 });
    T(s, "Finds why it broke and fixes it", { x: 1.75, y: 2.98, w: 3.8, h: 0.4, fontSize: 18, bold: true, color: C.background1 });
    const fixes = ["Messages stopped: notifications, battery optimisation, data saver", "No internet: airplane mode, mobile data, network mode", "Can't hear calls: volume, Do Not Disturb", "Phone full: finds old videos, asks before deleting"];
    T(s, fixes.map((t, i) => ({ text: t, options: { bullet: true, breakLine: i < fixes.length - 1 } })), { x: 0.9, y: 3.6, w: 4.65, h: 1.7, fontSize: 14, color: C.background2, paraSpaceAfter: 5 });
    // Do card (light, smaller)
    card(s, 5.9, 2.4, 3.0, 3.0, C.background2);
    await iconDot(s, 6.15, 2.65, 0.6, fa.FaTasks, C.text2, HEX.accent1);
    T(s, "DO  ·  SECOND", { x: 6.9, y: 2.72, w: 1.9, h: 0.3, fontSize: 13, bold: true, color: C.accent1, charSpacing: 2 });
    T(s, "Everyday tasks", { x: 6.15, y: 3.35, w: 2.6, h: 0.4, fontSize: 18, bold: true });
    const dos = ["Daily medicine alarm", "Doctor's visit in the calendar", "Route to the hospital"];
    T(s, dos.map((t, i) => ({ text: t, options: { bullet: true, breakLine: i < dos.length - 1 } })), { x: 6.15, y: 3.85, w: 2.6, h: 1.4, fontSize: 14, paraSpaceAfter: 5 });
    card(s, 0.6, 5.65, 8.3, 1.05, C.background2);
    const safe = [[fa.FaMicrophone, "Spoken yes before it sends, pays or deletes"], [fa.FaUndo, "Every change can be undone"], [fa.FaWifi, "Works with no internet"]];
    let sx = 0.85;
    for (const [ic, t] of safe) {
      await iconDot(s, sx, 5.88, 0.58, ic, C.text2, HEX.accent1);
      T(s, t, { x: sx + 0.72, y: 5.85, w: 1.9, h: 0.65, fontSize: 13, bold: true, valign: "middle" });
      sx += 2.72;
    }
    phoneImg(s, "phone_confirm", 9.55, 1.4, 5.45, 0, "Concept screen: Bharosa asks for a spoken yes before deleting old videos");
    s.addNotes("Fix is the core job. Voice agents that tap through apps already exist (Sahayak, PhoneOS AI, Kairo), and none of last edition's entries diagnosed and repaired the phone itself. Do mode is second: alarms, calendar and routes. Anything that sends, pays, deletes or could lose data waits for a spoken yes, and every change is logged so it can be undone.");
  }

  // 5. Where it lives
  {
    const s = pres.addSlide({ masterName: "Title only", sectionTitle: "The idea" });
    s.addText("Where it lives: on the phone, ready to build into OriginOS", { placeholder: "title" });
    phoneImg(s, "phone_system", 0.6, 1.5, 5.25, 0, "Concept screen: Bharosa opens as a built-in panel over the home screen");
    const cols = [
      ["THE PITCH", "Recipes vivo's own agent can call", C.text1, [
        "Every recipe is also published as an Android AppFunction",
        "vivo's Blue Heart agent platform already accepts AppFunctions in China",
        "So vivo could ship the recipe library as a system feature, without a rebuild",
        "Opened from the side key as the default assistant",
      ]],
      ["WORKS TODAY", "A normal Android app, fully offline", C.background2, [
        "Set as the phone's default digital assistant, plus a home-screen tile",
        "Intents and Settings panels for alarms, calendar, maps and fixes",
        "Secure-settings permission granted once over adb on the demo phone",
        "Accessibility taps only where no Android API exists",
      ]],
    ];
    let x = 3.6;
    for (const [tag, h, fill, items] of cols) {
      const dark = fill === C.text1;
      card(s, x, 1.55, 4.45, 3.45, fill);
      T(s, tag, { x: x + 0.3, y: 1.75, w: 3.9, h: 0.3, fontSize: 12, bold: true, color: C.accent1, charSpacing: 1 });
      T(s, h, { x: x + 0.3, y: 2.05, w: 3.9, h: 0.4, fontSize: 18, bold: true, color: dark ? C.background1 : C.text1 });
      T(s, items.map((t, i) => ({ text: t, options: { bullet: true, breakLine: i < items.length - 1 } })), { x: x + 0.3, y: 2.6, w: 3.9, h: 2.3, fontSize: 13, color: dark ? C.background2 : C.text1, paraSpaceAfter: 6 });
      x += 4.7;
    }
    card(s, 3.6, 5.2, 9.15, 1.55, C.background1, { line: { color: C.background2, width: 1.5 } });
    await iconDot(s, 3.85, 5.42, 0.55, fa.FaQuestion, C.accent1, HEX.dk1);
    T(s, "Why not the Play Store?", { x: 4.6, y: 5.35, w: 7.9, h: 0.35, fontSize: 15, bold: true });
    T(s, "Google Play does not allow an AI that plans and acts through accessibility on its own. Bharosa's model only picks a tested recipe, the shape Play allows, and built-in access through AppFunctions avoids the problem altogether. Untested: side-key access and AppFunction support in India's OriginOS.", { x: 4.6, y: 5.7, w: 7.95, h: 1.0, fontSize: 12, color: C.accent4 });
    s.addNotes("What we say on stage: Bharosa works as an app today. Every recipe is also an AppFunction, the same standard vivo's own agent platform already accepts, so vivo could ship Bharosa's recipe library as a system feature without rebuilding it. We do not claim that iQOO or vivo has agreed to anything. Proven: vivo's Blue Heart Intelligent Open Platform takes outside tools, including Google AppFunctions, for Blue Heart Small V in China, and its docs call AppFunction the recommended path for Android 17 and later. Assumed: that iQOO 16 phones in India run an agent that calls third-party AppFunctions (India's OriginOS uses Gemini for its assistant), and that OriginOS India lets the side key open a non-Jovi, non-Gemini assistant. A true system app would need vivo's platform signing keys, which outside teams cannot get. On the demo phone, WRITE_SECURE_SETTINGS is granted over adb, and a sideloaded app needs 'Allow restricted settings' before accessibility can be turned on.");
  }

  // ===== Section: How it works =====
  pres.addSection({ title: "How it works" });

  // 6. Pipeline
  {
    const s = pres.addSlide({ masterName: "Title only", sectionTitle: "How it works" });
    s.addText("How it works: listen, plan, act, check and speak, all on the phone", { placeholder: "title" });
    card(s, 0.6, 1.55, 12.15, 3.4, C.background2);
    T(s, "ON THE PHONE  ·  NOTHING LEAVES THE DEVICE", { x: 0.9, y: 1.72, w: 6, h: 0.3, fontSize: 12, bold: true, color: C.text2, charSpacing: 1 });
    const steps = [
      [fa.FaMicrophone, "1  Listen", "IndicConformer speech recognition for Telugu and Hindi, on the CPU"],
      [fa.FaBrain, "2  Plan", "Gemma 4 E2B on the phone turns the request into a tested recipe and its details"],
      [fa.FaHandPointer, "3  Act", "Intents and settings first; where it may not press, it points at the button and says the step"],
      [fa.FaShieldAlt, "4  Check", "Reads the setting or screen again to confirm; asks a spoken yes for risky steps; logs undo"],
      [fa.FaVolumeUp, "5  Speak", "Text to speech and large captions narrate every step"],
    ];
    const bw = 2.15, gap = 0.235;
    let x = 0.9;
    steps.forEach(([ic, h, b], i) => {
      card(s, x, 2.2, bw, 2.5, C.background1, { shadow: shadow() });
      T(s, h, { x: x + 0.2, y: 3.05, w: bw - 0.4, h: 0.4, fontSize: 17, bold: true });
      T(s, b, { x: x + 0.2, y: 3.45, w: bw - 0.35, h: 1.35, fontSize: 13, color: C.accent4 });
      if (i < steps.length - 1) s.addShape(pres.shapes.LINE, { x: x + bw + 0.02, y: 3.0, w: gap - 0.04, h: 0, line: { color: C.accent1, width: 2.5, endArrowType: "triangle" }, objectName: "arrow" + i });
      x += bw + gap;
    });
    x = 0.9;
    for (const [ic] of steps) { await iconDot(s, x + 0.2, 2.4, 0.55, ic, C.text2, HEX.accent1); x += bw + gap; }
    const low = [
      [fa.FaBook, "Recipes first, model second", "The model only picks one of 20 tested recipes and fills its details, about 20 to 40 tokens. It never drives the phone freely."],
      [fa.FaFileAlt, "Screen read as text", "When it has to tap, the accessibility tree gives labels and buttons as text, far lighter than screenshots for a vision model."],
      [fa.FaSyncAlt, "Re-plan on surprise", "If a screen is not what the recipe expects, Bharosa finds buttons by label and plans again, or stops and says so."],
    ];
    x = 0.6;
    for (const [ic, h, b] of low) {
      await iconDot(s, x, 5.45, 0.5, ic, C.accent1, HEX.dk1);
      T(s, h, { x: x + 0.65, y: 5.42, w: 3.3, h: 0.35, fontSize: 15, bold: true });
      T(s, b, { x: x + 0.65, y: 5.78, w: 3.3, h: 1.0, fontSize: 12, color: C.accent4 });
      x += 4.1;
    }
    s.addNotes("Recipes come first and the model second. The model reads the transcript and returns a recipe name and slots as JSON from a fixed list, about 20 to 40 output tokens. That keeps answers fast, keeps heat down and keeps Bharosa inside Google Play's rule against AI that plans and acts through accessibility on its own. Executors then run the recipe in this order: Android intents and Settings panels, settings writes, AppFunctions of other apps, and accessibility taps only where no API exists, with a screen check after each tap. Where Bharosa may not press a button, it rings it in yellow, draws an arrow to it and says the step aloud, then checks the screen changed (guided mode).");
  }

  // 7. Stack and integration architecture
  {
    const s = pres.addSlide({ masterName: "Title only", sectionTitle: "How it works" });
    s.addText("Tech stack and how it plugs into the phone", { placeholder: "title" });
    const layers = [
      ["Way in", C.background2, [["Side key*", "Bharosa as default digital assistant"], ["Home-screen tile", "Big, one tap"], ["Floating mic", "Always in reach"]]],
      ["Hear and speak", C.background2, [["Speech in", "Silero VAD, then IndicConformer via sherpa-onnx, on the CPU"], ["Telugu model*", "600M file; quality with elders untested"], ["Speech out", "Android TTS in Telugu and Hindi; Piper fallback"]]],
      ["Understand", C.text1, [["Planner", "Gemma 4 E2B, LiteRT-LM, GPU then CPU"], ["Plan B", "Keyword matcher, then big buttons"], ["Output", "Recipe name and slots as JSON, 20 to 40 tokens"]]],
      ["Check and do", C.background2, [["Risk gate", "Spoken yes for send, pay, delete, call, share"], ["1  Intents", "Alarm, calendar, maps, Settings panels"], ["2  Settings writes", "Secure settings, granted over adb"], ["3  AppFunctions", "Other apps' functions"], ["4  Accessibility", "Presses, or shows you where"]]],
      ["Built in and measured", C.background2, [["AppFunctions out", "Every recipe callable by vivo's agent*"], ["On-screen meter", "Time per stage, battery, °C, RAM"], ["HackTracker", "iQOO's own logs, side by side"]]],
      ["iQOO 16 hardware", C.background2, [["Snapdragon 8 Elite Extreme Gen 6*", "GPU for the model, CPU for speech, no public LLM numbers yet"], ["Memory", "About 2 to 3 GB, only while listening"]]],
    ];
    const y0 = 1.42, rh = 0.8, rg = 0.08, lx = 0.6, lw = 2.2, cx0 = 2.95, cw = 9.8;
    layers.forEach(([label, fill, chips], r) => {
      const y = y0 + r * (rh + rg);
      const dark = fill === C.text1;
      card(s, lx, y, lw, rh, dark ? C.accent1 : C.text2);
      T(s, label, { x: lx + 0.18, y, w: lw - 0.25, h: rh, fontSize: 13, bold: true, color: dark ? C.text1 : C.background1, valign: "middle" });
      const n = chips.length, g = 0.1, w = (cw - g * (n - 1)) / n;
      chips.forEach(([h, b], i) => {
        const x = cx0 + i * (w + g);
        card(s, x, y, w, rh, fill);
        T(s, h, { x: x + 0.15, y: y + 0.07, w: w - 0.25, h: 0.28, fontSize: 12, bold: true, color: dark ? C.accent1 : C.text1 });
        T(s, b, { x: x + 0.15, y: y + 0.35, w: w - 0.25, h: 0.42, fontSize: 10.5, color: dark ? C.background2 : C.accent4 });
      });
    });
    T(s, "* Assumed or untested: side-key access and AppFunction support in India's OriginOS, Telugu speech quality, and model speed on the iQOO 16 chip.", { x: 0.6, y: 6.7, w: 12.1, h: 0.26, fontSize: 10, italic: true, color: C.accent4 });
    s.addNotes("Bharosa is a normal Kotlin Android app that runs fully offline. Proven: the Android assistant role API, IndicConformer running on Android through sherpa-onnx (Hindi: 14.2% word error on a small FLEURS test, one sentence decoded in 236 ms on a phone CPU), the Android intents, settings and AppFunctions APIs, and Gemma 4 E2B (Apache-2.0) running through LiteRT-LM on phone GPUs in Google's own published numbers; we have not run it on a phone ourselves yet. Assumed or untested: whether OriginOS India lets the side key open Bharosa; Telugu accuracy (the 120M Telugu model scored 45% word error on field clips, so we use the 600M file and will test it with elderly speakers before quoting a number); and speed on the iQOO 16's new chip. LiteRT-LM tries the GPU first and falls back to the CPU with the same model file, and if no model loads, the keyword matcher still picks the recipe. Utterances are capped at about 10 seconds to keep speech memory near 350 MB.");
  }

  // 8. Performance
  {
    const s = pres.addSlide({ masterName: "Title only", sectionTitle: "How it works" });
    s.addText("On-device performance: reference numbers and our targets", { placeholder: "title" });
    card(s, 0.6, 1.55, 6.1, 3.8, C.background2);
    T(s, "PUBLIC NUMBERS ON LAST YEAR'S SNAPDRAGON CHIP", { x: 0.9, y: 1.75, w: 5.6, h: 0.3, fontSize: 12, bold: true, color: C.text2, charSpacing: 1 });
    const ref = [
      ["Speech in", "IndicConformer, Hindi, phone CPU", "236 ms a sentence"],
      ["Planner", "Gemma 4 E2B on the GPU", "52 tokens/s"],
      ["Plan B", "Keyword matcher, no model", "always ships"],
      ["Heat", "8B model on the iQOO 15, 34.6 → 47.5 °C", "11.8 → 5.3 tokens/s"],
    ];
    let y = 2.2;
    for (const [t, m, v] of ref) {
      T(s, t, { x: 0.9, y, w: 1.4, h: 0.6, fontSize: 15, bold: true, valign: "middle" });
      T(s, m, { x: 2.3, y, w: 2.5, h: 0.6, fontSize: 12, color: C.accent4, valign: "middle" });
      T(s, v, { x: 4.8, y, w: 1.75, h: 0.6, fontSize: 14, bold: true, color: C.text2, align: "right", valign: "middle" });
      y += 0.72;
    }
    T(s, "Small models with short answers stay fast; big ones slow as the phone heats.", { x: 0.9, y: 4.95, w: 5.6, h: 0.35, fontSize: 12, italic: true, color: C.accent4 });
    const tg = [["0", "cloud calls, every request"], ["< 1 s", "to hear the request"], ["< 1 s", "to pick the recipe"], ["1 to 5 s", "to carry it out"]];
    tg.forEach(([n, l], i) => {
      const x = 6.95 + (i % 2) * 2.95, yy = 1.55 + Math.floor(i / 2) * 1.95;
      card(s, x, yy, 2.8, 1.8, i === 0 ? C.text1 : C.background1, i === 0 ? {} : { line: { color: C.background2, width: 1.5 } });
      T(s, n, { x: x + 0.25, y: yy + 0.2, w: 2.4, h: 0.8, fontSize: 38, bold: true, color: i === 0 ? C.accent1 : C.text2 });
      T(s, l, { x: x + 0.25, y: yy + 1.0, w: 2.4, h: 0.6, fontSize: 13, color: i === 0 ? C.background2 : C.accent4 });
    });
    T(s, "OUR TARGETS ON THE iQOO 16, NOT RESULTS YET", { x: 6.95, y: 5.45, w: 5.8, h: 0.3, fontSize: 11, bold: true, color: C.accent1, charSpacing: 1 });
    card(s, 0.6, 5.55, 6.1, 1.2, C.text1);
    const keep = ["Model loads when the mic opens and unloads after 60 s idle", "GPU for the model, CPU for speech; nothing runs with the mic closed", "We run 20 tasks back to back and show the battery and peak heat"];
    T(s, keep.map((t, i) => ({ text: t, options: { bullet: true, breakLine: i < keep.length - 1 } })), { x: 0.85, y: 5.62, w: 5.7, h: 1.08, fontSize: 12, color: C.background1, paraSpaceAfter: 2, valign: "middle" });
    T(s, "Our meter on the phone shows each stage's time, battery and temperature, beside HackTracker.", { x: 6.95, y: 5.8, w: 5.8, h: 0.6, fontSize: 13, color: C.accent4 });
    s.addNotes("60 of the 100 finale points depend on how Bharosa runs on the iQOO 16: working on the phone 30, AI and phone use 20, HackTracker 10. Sources for the left-hand numbers: IndicConformer Hindi decode of 236 ms on a OnePlus CPU (community pack); Gemma 4 E2B at 52 tokens per second and 0.3 s to first token on the GPU of a Galaxy S26 Ultra (Google's LiteRT-LM page); MeshAI's 8B model slowing from 11.8 to 5.3 tokens per second as an iQOO 15 heated from 34.6 to 47.5 °C. The iQOO 16 uses the newer Snapdragon 8 Elite Extreme Gen 6, which has no public LLM numbers yet, so these are our floor, not a claim. The four numbers on the right are targets. Before the demo we will run 20 tasks back to back and quote the battery and peak temperature from our own log.");
  }

  // 9. Demo
  {
    const s = pres.addSlide({ masterName: "Title only", sectionTitle: "How it works" });
    s.addText("The demo: a judge breaks the phone, Bharosa fixes it offline", { placeholder: "title" });
    phoneImg(s, "phone_fix", 0.6, 1.5, 5.1, 0, "Concept screen of the Fix demo");
    phoneImg(s, "phone_do", 10.13, 1.5, 5.1, 0, "Concept screen of the Do demo");
    const acts = [
      ["ACT 1  ·  FIX", "A judge breaks it", ["Airplane mode on for the whole demo", "A judge picks a fault: notifications off, data saver, Do Not Disturb or volume muted", "They say what's wrong, in their own words", "Bharosa checks the likely causes aloud and fixes the right one", "Target: under a minute"]],
      ["ACT 2  ·  DO", "One Telugu sentence", ["A judge says in Telugu: “Remind me to take my BP tablet at 8 every night and add my eye doctor on Friday”", "Bharosa sets a daily 8 PM alarm", "It adds Friday's appointment to the calendar", "It reads both back for a yes"]],
    ];
    let x = 3.4;
    for (const [tag, h, items] of acts) {
      card(s, x, 1.5, 3.2, 4.4, C.background2);
      T(s, tag, { x: x + 0.25, y: 1.7, w: 2.8, h: 0.3, fontSize: 12, bold: true, color: C.accent1, charSpacing: 1 });
      T(s, h, { x: x + 0.25, y: 2.0, w: 2.8, h: 0.4, fontSize: 18, bold: true });
      T(s, items.map((t, i) => ({ text: t, options: { bullet: { type: "number" }, breakLine: i < items.length - 1 } })), { x: x + 0.25, y: 2.55, w: 2.75, h: 3.25, fontSize: 13, paraSpaceAfter: 6 });
      x += 3.38;
    }
    card(s, 3.4, 6.08, 6.58, 0.68, C.text1);
    T(s, "Big screen: each step, a live timer, cloud calls 0, tokens/s and phone temperature.", { x: 3.6, y: 6.08, w: 6.2, h: 0.68, fontSize: 13, bold: true, color: C.background1, valign: "middle" });
    s.addNotes("The judge breaks the phone, so the audience knows nothing is staged. A big screen beside the stage mirrors the step log: what Bharosa detected, what it changed, the time taken, a cloud-call counter that stays at zero, the model speed and the phone temperature. HackTracker records battery and heat independently. 'Under a minute' is our target, not a measured result yet. The demo uses test accounts and sample data only.");
  }

  // 10. Why on-device (dark)
  {
    const s = pres.addSlide({ masterName: "Title only dark", sectionTitle: "How it works" });
    s.addText("Why it has to run on the phone", { placeholder: "title" });
    const cols = [
      [fa.FaWifi, "It works when the internet is the problem", "Data saver, airplane mode or the wrong network is often the fault. Speech, planning and voice all run offline."],
      [fa.FaLock, "Private screens stay private", "Bharosa reads screens with contacts and messages on them. None of it is uploaded, and it never acts inside banking apps."],
      [fa.FaMobileAlt, "Repair needs the phone's own settings", "It works through the phone's own settings, assistant role and apps. A website or a chatbot cannot."],
    ];
    let x = 0.6;
    for (const [ic, h, b] of cols) {
      card(s, x, 1.6, 3.85, 3.4, C.text2);
      await iconDot(s, x + 0.35, 1.9, 0.85, ic, C.accent1, HEX.dk1);
      T(s, h, { x: x + 0.35, y: 2.95, w: 3.2, h: 0.75, fontSize: 19, bold: true, color: C.background1 });
      T(s, b, { x: x + 0.35, y: 3.75, w: 3.2, h: 1.15, fontSize: 14, color: C.background2 });
      x += 4.15;
    }
    T(s, "Why not just Gemini?", { x: 0.6, y: 5.35, w: 6, h: 0.4, fontSize: 17, bold: true, color: C.accent1 });
    T(s, "Gemini's new app automation on Pixel 10 and Galaxy S26 relies on the cloud, drives apps for you, and is a preview in the US and Korea only. Bharosa runs with no internet, speaks Telugu and Hindi, and repairs the phone itself.", { x: 0.6, y: 5.8, w: 12.1, h: 0.95, fontSize: 15, color: C.background1 });
    s.addNotes("These three reasons are why the phone is central, as the track asks. On 'why not Gemini': Google added UI automation for Gemini on the Galaxy S26 and Pixel 10 in February 2026. Our difference is offline use, Telugu and Hindi voice, and repairing the phone itself rather than only driving apps. Android 16 already hides sensitive screens such as banking from accessibility services, and Bharosa never acts on them.");
  }

  // ===== Section: Why it wins =====
  pres.addSection({ title: "Why it matters" });

  // 11. What's new
  {
    const s = pres.addSlide({ masterName: "Title only", sectionTitle: "Why it matters" });
    s.addText("What's new: it diagnoses and repairs the phone, offline", { placeholder: "title" });
    const hdr = ["", "Help pages and chatbots", "General phone agents", "Elder helpers", "Bharosa"];
    const sub = ["", "", "e.g. Gemini, Sahayak, PhoneOS AI", "e.g. Kairo, AASRA", ""];
    const rows = [
      ["Does the task itself", "No", "Yes", "Some", "Yes"],
      ["Works out why it broke and fixes it", "Explains", "Not the focus", "Changes a setting you name", "Yes, core job"],
      ["Works with no internet", "No", "Mostly no", "Varies", "Yes"],
      ["Voice in Telugu and Hindi", "Some", "Varies", "Some", "Yes"],
      ["Built into the phone", "No", "Gemini only", "No", "Ready, as AppFunctions"],
      ["Spoken yes for risky steps, undo", "Not needed", "Varies", "Varies", "Yes"],
    ];
    const cell = (t, r, c) => ({
      text: r === 0 && sub[c] ? [{ text: t, options: { breakLine: true } }, { text: sub[c], options: { fontSize: 10, bold: false } }] : t,
      options: {
        bold: r === 0 || c === 0 || c === 4, fontSize: r === 0 ? 13 : 14,
        color: r === 0 ? (c === 4 ? C.text1 : C.background1) : c === 4 ? C.text1 : c === 0 ? C.text1 : C.accent4,
        fill: { color: r === 0 ? (c === 4 ? C.accent1 : C.text1) : c === 4 ? C.background2 : (r % 2 ? C.background1 : "F7F6FA") },
        align: c === 0 ? "left" : "center", valign: "middle", margin: [0.04, 0.08, 0.04, 0.12],
      },
    });
    const data = [hdr, ...rows].map((r, ri) => r.map((t, ci) => cell(t, ri, ci)));
    s.addTable(data, { x: 0.6, y: 1.5, w: 12.15, colW: [3.3, 2.05, 2.5, 2.3, 2.0], rowH: [0.7, 0.52, 0.52, 0.52, 0.52, 0.52, 0.52], border: { type: "solid", pt: 0.75, color: "E2DCF2" }, objectName: "comparison" });
    T(s, "Our assessment of typical tools in each group, from public write-ups.", { x: 0.6, y: 5.45, w: 8, h: 0.3, fontSize: 11, italic: true, color: C.accent4 });
    card(s, 0.6, 5.85, 12.15, 0.9, C.background2);
    await iconDot(s, 0.8, 6.02, 0.55, fa.FaLightbulb, C.accent1, HEX.dk1);
    T(s, "Last edition, PhoneOS AI drove apps through intents and Kairo changed settings an elder named. Bharosa asks why the phone broke, checks the likely causes, and fixes the right one.", { x: 1.55, y: 5.85, w: 11.0, h: 0.9, fontSize: 14, valign: "middle" });
    s.addNotes("The comparison is our own assessment of typical tools in each group, based on public write-ups, not a test of each product. PhoneOS AI placed third in Bengaluru last edition; Kairo and AASRA did not place. Sahayak is from Google DeepMind Bangalore, at about 2.3 seconds per step.");
  }

  // 12. Impact and business
  {
    const s = pres.addSlide({ masterName: "Title only", sectionTitle: "Why it matters" });
    s.addText("Impact: independence for elders, fewer service visits for iQOO", { placeholder: "title" });
    const who = [
      [fa.FaUserAlt, "Elders", "Fix small phone problems and handle daily tasks without waiting for family or visiting a service centre."],
      [fa.FaUsers, "Families", "Fewer “can you fix my phone” calls, and a parent who keeps their medicine reminders and appointments."],
      [fa.FaBuilding, "iQOO and vivo", "Each fix is a support call or service-centre visit avoided, and a reason families buy the same phone for their parents."],
    ];
    let y = 1.6;
    for (const [ic, h, b] of who) {
      card(s, 0.6, y, 6.6, 1.5, C.background2);
      await iconDot(s, 0.85, y + 0.3, 0.8, ic, C.text2, HEX.accent1);
      T(s, h, { x: 1.95, y: y + 0.22, w: 5.0, h: 0.4, fontSize: 18, bold: true });
      T(s, b, { x: 1.95, y: y + 0.62, w: 5.0, h: 0.8, fontSize: 14, color: C.accent4 });
      y += 1.72;
    }
    card(s, 7.6, 1.6, 5.15, 4.94, C.text1);
    T(s, "HOW IT CREATES VALUE", { x: 7.95, y: 1.85, w: 4.5, h: 0.3, fontSize: 12, bold: true, color: C.accent1, charSpacing: 1 });
    T(s, [
      { text: "A system feature that sets the phone apart", options: { bold: true, color: C.background1, breakLine: true } },
      { text: "For India's 149 million people over 60 and the families who buy their phones.", options: { color: C.background2, breakLine: true } },
      { text: " ", options: { fontSize: 8, breakLine: true } },
      { text: "Lower support costs", options: { bold: true, color: C.background1, breakLine: true } },
      { text: "Common problems fixed on the phone, before a call or a visit.", options: { color: C.background2, breakLine: true } },
      { text: " ", options: { fontSize: 8, breakLine: true } },
      { text: "Licence the agent and recipes", options: { bold: true, color: C.background1, breakLine: true } },
      { text: "For other models and support apps, for example a fee per active device.", options: { color: C.background2 } },
    ], { x: 7.95, y: 2.25, w: 4.5, h: 2.9, fontSize: 15 });
    T(s, "Our hypothesis. We plan to try it with a few elders in Round 2 and track fixes without help and time to fix.", { x: 7.95, y: 5.35, w: 4.5, h: 0.9, fontSize: 13, italic: true, color: C.accent6 });
    s.addNotes("The value to iQOO and vivo is a hypothesis, not validated. Ship it as a system feature, or license the agent and recipe library. Testing with elders before 20 December is planned only if the team can arrange it.");
  }

  // 13. Feasibility and risks
  {
    const s = pres.addSlide({ masterName: "Title only", sectionTitle: "Why it matters" });
    s.addText("Feasibility: a narrow first version, tuned on the iQOO 16", { placeholder: "title" });
    const stages = [
      ["16 to 20 Dec", "Round 2 prototype", "5 fixes and 5 tasks end to end. Test Gemma 4 E2B on 30 Telugu and Hindi requests, and Telugu speech with elderly speakers."],
      ["26 to 27 Dec", "Finale build", "Tune to the iQOO 16 and its Settings screens. 10 fixes and 10 tasks, 20-task battery and heat run, big-screen readout."],
      ["After the Cup", "Toward OriginOS", "Offer the recipe library to vivo as AppFunctions. Add Tamil, Kannada and Marathi. Pilot with senior groups."],
    ];
    s.addShape(pres.shapes.LINE, { x: 0.9, y: 2.0, w: 11.6, h: 0, line: { color: C.accent1, width: 3 }, objectName: "timeline" });
    let x = 0.6;
    stages.forEach(([d, h, b], i) => {
      s.addShape(pres.shapes.OVAL, { x: x + 0.15, y: 1.82, w: 0.36, h: 0.36, fill: { color: i === 0 ? C.accent1 : C.text2 }, line: { color: C.background1, width: 3 }, objectName: "dot" + i });
      T(s, d.toUpperCase(), { x, y: 2.35, w: 3.8, h: 0.3, fontSize: 12, bold: true, color: C.accent1 });
      T(s, h, { x, y: 2.65, w: 3.8, h: 0.4, fontSize: 18, bold: true });
      T(s, b, { x, y: 3.05, w: 3.8, h: 0.95, fontSize: 13, color: C.accent4 });
      x += 4.15;
    });
    T(s, "Risks we plan for", { x: 0.6, y: 4.2, w: 6, h: 0.4, fontSize: 17, bold: true });
    const risks = [
      [fa.FaLanguage, "Telugu speech is untested", "Use the 600M Telugu model and test it with elders before quoting a number."],
      [fa.FaMicrochip, "The iQOO 16 chip is new", "LiteRT-LM falls back from GPU to CPU, and the keyword matcher always ships."],
      [fa.FaStore, "Play and Android rules", "The model only picks tested recipes; adb grants on the demo phone."],
      [fa.FaExclamationTriangle, "A wrong step", "Screen checked after each tap, and a spoken yes before risky ones."],
    ];
    x = 0.6;
    for (const [ic, h, b] of risks) {
      card(s, x, 4.7, 2.92, 2.0, C.background2);
      await iconDot(s, x + 0.22, 4.9, 0.5, ic, C.text2, HEX.accent1);
      T(s, h, { x: x + 0.85, y: 4.88, w: 1.95, h: 0.6, fontSize: 13, bold: true, valign: "middle" });
      T(s, b, { x: x + 0.22, y: 5.6, w: 2.55, h: 1.0, fontSize: 12, color: C.accent4 });
      x += 3.077;
    }
    s.addNotes("Version one is deliberately narrow: ten phone problems and ten everyday tasks, each a tested recipe. Risks: Telugu speech accuracy is unproven (the small Telugu model scored 45% word error on field clips); the iQOO 16 chip has no public LLM numbers, so the model runs on the GPU with a CPU fallback and the keyword matcher behind it; Google Play bans AI that acts through accessibility on its own, Android 17 Advanced Protection switches such apps off, and Android 16 lets banking screens hide from them, so Bharosa opens banking apps and stops. A sideloaded app needs 'Allow restricted settings' before accessibility can be turned on. The finale phone is handed over only at check-in, so tuning to its screens is planned for the 30-hour build.");
  }

  // 14. Team (dark)
  {
    const s = pres.addSlide({ masterName: "Title only dark", sectionTitle: "Why it matters" });
    s.addText("The team", { placeholder: "title" });
    for (let i = 0; i < 3; i++) {
      const x = 0.6 + i * 4.15;
      card(s, x, 1.6, 3.85, 2.6, C.text2);
      await iconDot(s, x + 0.35, 1.9, 0.8, fa.FaUserAlt, C.accent1, HEX.dk1);
      T(s, `[Member ${i + 1} name]`, { x: x + 0.35, y: 2.9, w: 3.2, h: 0.4, fontSize: 19, bold: true, color: C.background1 });
      T(s, i === 0 ? "[Role, e.g. Team lead and Android]" : i === 1 ? "[Role, e.g. On-device AI]" : "[Role, e.g. Speech and design]", { x: x + 0.35, y: 3.3, w: 3.2, h: 0.35, fontSize: 14, color: C.accent1 });
      T(s, "[College or company, one line on skills]", { x: x + 0.35, y: 3.68, w: 3.2, h: 0.4, fontSize: 13, color: C.background2 });
    }
    T(s, "Bharosa means trust.", { x: 0.6, y: 4.75, w: 12, h: 0.75, fontSize: 40, bold: true, color: C.accent1 });
    T(s, "Say what's wrong, in your own language, and the phone fixes itself.", { x: 0.6, y: 5.5, w: 12, h: 0.5, fontSize: 22, color: C.background1 });
    T(s, "[Team name]  ·  [Contact email]", { x: 0.6, y: 6.25, w: 8, h: 0.35, fontSize: 14, color: C.accent6 });
    s.addNotes("Fill in team names, roles and contact before uploading.");
  }

  await pres.writeFile({ fileName: OUT });
  await applyTheme(OUT, THEME);
  console.log("wrote", OUT);
})();
