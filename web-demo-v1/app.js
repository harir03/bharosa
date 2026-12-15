/* Bharosa interactive prototype. Everything runs in the browser; no backend, no keys. */
(function () {
  "use strict";

  // ---------- helpers ----------
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => Array.from(r.querySelectorAll(s));
  const esc = (t) => String(t).replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
  const CANCEL = { cancelled: true };
  let runTok = 0;
  const sleep = (ms, tok) => new Promise((res, rej) => setTimeout(() => (tok !== undefined && tok !== runTok ? rej(CANCEL) : res()), ms));

  let lang = "en";
  const LOCALE = { en: "en-IN", hi: "hi-IN", te: "te-IN" };

  function nextFriday() {
    const d = new Date();
    let add = (5 - d.getDay() + 7) % 7;
    if (add === 0) add = 7;
    d.setDate(d.getDate() + add);
    return d;
  }
  const FRI = nextFriday();
  const fmtDay = (d) => d.toLocaleDateString("en-IN", { weekday: "short", day: "numeric", month: "short" });
  function clockNow() {
    const d = new Date();
    const h = d.getHours() % 12 || 12;
    return h + ":" + String(d.getMinutes()).padStart(2, "0");
  }

  // ---------- phone state ----------
  const fresh = () => ({
    airplane: false, mobileData: true, dataSaver: false,
    waNotif: true, waBattery: "opt",
    used: 96.2, temp: 0.4, fwd: 0, fwdCount: 0,
    alarms: [{ t: "6:30", ap: "AM", label: "Morning walk", days: "Every day", on: true }],
    events: [], banner: null, nav: false, draft: {}
  });
  let S = fresh();
  let snapshot = null;
  let currentScreen = "home";

  const TOTAL = 128;
  const pct = () => Math.round((S.used / TOTAL) * 100);
  const freeGB = () => (TOTAL - S.used).toFixed(1);

  // ---------- small UI builders ----------
  const appbar = (title, back = true) => `<div class="appbar">${back ? '<span class="back">←</span>' : ""}<span>${esc(title)}</span></div>`;
  const tg = (on) => `<span class="tg ${on ? "on" : ""}"></span>`;
  const row = (id, icon, title, sub, right = "", subCls = "") =>
    `<div class="row" data-id="${id}">${icon ? `<span class="ri">${icon}</span>` : ""}<div class="rt"><b>${esc(title)}</b>${sub ? `<small class="${subCls}">${esc(sub)}</small>` : ""}</div>${right}</div>`;

  const SCREENS = {
    home() {
      const banner = S.banner
        ? `<div class="banner"><i>W</i><div><b>${esc(S.banner.from)}</b><small>${esc(S.banner.text)}</small></div></div>`
        : "";
      const apps = [
        ["app-phone", "Phone", "📞", "#2e7d32"], ["app-whatsapp", "WhatsApp", "💬", "#25a85a"],
        ["app-camera", "Camera", "📷", "#37474f"], ["app-gallery", "Gallery", "🖼️", "#8e44ad"],
        ["app-clock", "Clock", "⏰", "#1565c0"], ["app-calendar", "Calendar", "📅", "#e65100"],
        ["app-maps", "Maps", "📍", "#00897b"], ["app-settings", "Settings", "⚙️", "#546e7a"]
      ].map(([id, n, e, c]) => `<div class="app" data-id="${id}"><i style="background:${c}">${e}</i>${n}</div>`).join("");
      return { cls: "home", dark: true, html: `${banner}<div class="clock"><b>${clockNow()}</b><span>${fmtDay(new Date())}</span></div><div class="apps">${apps}</div>` };
    },
    settings() {
      return {
        html: appbar("Settings", false) + `<div class="list">` +
          row("row-network", "📶", "Network & internet", S.airplane ? "Airplane mode is on" : "Mobile data, Data Saver") +
          row("row-apps", "▦", "Apps", "Recent apps, default apps") +
          row("row-notifs", "🔔", "Notifications", "History, conversations") +
          row("row-battery", "🔋", "Battery", "76%") +
          row("row-storage", "💾", "Storage", pct() + "% used · " + freeGB() + " GB free") +
          row("row-access", "♿", "Accessibility", "Bharosa is on") + `</div>`
      };
    },
    network() {
      return {
        html: appbar("Network & internet") + `<div class="list">` +
          row("row-sim", "📡", "SIMs", S.airplane ? "Off in airplane mode" : "Jio · 4G") +
          row("row-mobiledata", "⇅", "Mobile data", S.airplane ? "Unavailable" : S.mobileData ? "On" : "Off", tg(S.mobileData && !S.airplane)) +
          row("row-airplane", "✈️", "Airplane mode", S.airplane ? "On" : "Off", tg(S.airplane), S.airplane ? "bad" : "") +
          row("row-datasaver", "◐", "Data Saver", S.dataSaver ? "On: apps can't use data in the background" : "Off", "", S.dataSaver ? "bad" : "") +
          row("row-hotspot", "📶", "Hotspot & tethering", "Off") + `</div>`
      };
    },
    datasaver() {
      return {
        html: appbar("Data Saver") + `<div class="list">` +
          row("row-ds", "", "Use Data Saver", "", tg(S.dataSaver)) +
          `<p style="padding:8px 22px;color:#6b7280;font-size:13.5px">Data Saver stops most apps from using mobile data in the background. Messages and updates may not arrive until you open the app.</p></div>`
      };
    },
    apps() {
      return {
        html: appbar("Apps") + `<div class="sub-h">Recently opened apps</div><div class="list">` +
          row("ap-whatsapp", "💬", "WhatsApp", "2 min ago") + row("ap-youtube", "▶️", "YouTube", "1 hr ago") +
          row("ap-clock", "⏰", "Clock", "Yesterday") + row("ap-calendar", "📅", "Calendar", "2 days ago") + `</div>`
      };
    },
    appinfo() {
      const bat = { unres: ["Unrestricted", "good"], opt: ["Optimised", ""], res: ["Restricted", "bad"] }[S.waBattery];
      return {
        html: appbar("App info") +
          `<div style="text-align:center;padding:4px 0 12px"><div style="width:62px;height:62px;border-radius:18px;background:#25a85a;margin:0 auto 8px;display:grid;place-items:center;font-size:30px">💬</div><b style="font-size:19px">WhatsApp</b></div><div class="list">` +
          row("row-wa-notif", "🔔", "Notifications", S.waNotif ? "On" : "Off: no message alerts", "", S.waNotif ? "good" : "bad") +
          row("row-wa-perm", "🔐", "Permissions", "Camera, contacts, microphone") +
          row("row-wa-storage", "💾", "Storage & cache", "1.8 GB used") +
          row("row-wa-battery", "🔋", "App battery usage", bat[0], "", bat[1]) + `</div>`
      };
    },
    wanotif() {
      const dim = S.waNotif ? "" : ' style="opacity:.45"';
      return {
        html: appbar("Notifications") + `<div class="list">` +
          row("row-wa-all", "", "All WhatsApp notifications", "", tg(S.waNotif)) +
          `<div${dim}>` + row("row-wa-msg", "", "Message notifications", "Sound, pop on screen", tg(S.waNotif)) +
          row("row-wa-grp", "", "Group notifications", "Sound", tg(S.waNotif)) + `</div></div>`
      };
    },
    wabattery() {
      const r = (id, k, t, s) => row(id, "", t, s, "", "").replace('<div class="rt">', `<span class="radio ${S.waBattery === k ? "on" : ""}"></span><div class="rt">`);
      return {
        html: appbar("App battery usage") + `<div class="list">` +
          r("opt-unres", "unres", "Unrestricted", "Allow use in the background without limits") +
          r("opt-opt", "opt", "Optimised", "Limit based on your usage") +
          r("opt-res", "res", "Restricted", "Stop background use. Notifications may be late") + `</div>`
      };
    },
    storage() {
      const p = pct();
      return {
        html: appbar("Storage") +
          `<div data-id="st-total" class="row" style="display:block;margin:0 10px"><div class="sbig">${S.used.toFixed(1)} GB <small>used of ${TOTAL} GB</small></div>` +
          `<div class="sbar"><i class="${p < 92 ? "ok" : ""}" style="width:${p}%"></i></div></div><div class="list">` +
          row("row-st-videos", "🎞️", "Videos", (31.4 + S.fwd).toFixed(1) + " GB" + (S.fwd ? " · includes WhatsApp forwards" : "")) +
          row("row-st-images", "🖼️", "Images", "22.0 GB") +
          row("row-st-apps", "▦", "Apps", "38.0 GB") +
          row("row-st-temp", "🧹", "Temporary files", S.temp.toFixed(1) + " GB") +
          row("row-st-sys", "⚙️", "System", "14.0 GB") + `</div>`
      };
    },
    cleanup() {
      return {
        html: appbar("Free up space") + `<div class="sub-h">Suggestions</div><div class="list">` +
          row("row-cl-temp", "🧹", "Temporary files (app cache)", S.temp > 0.5 ? S.temp.toFixed(1) + " GB · safe to clear" : "Cleared", "", S.temp > 0.5 ? "" : "good") +
          row("row-cl-fwd", "🎞️", "WhatsApp forwarded videos", S.fwd ? S.fwdCount + " videos · " + S.fwd.toFixed(1) + " GB" : "Deleted", "", S.fwd ? "" : "good") +
          row("row-cl-photos", "🖼️", "Photos and chats", "Kept. Bharosa never deletes these on its own", "", "good") + `</div>`
      };
    },
    clock_edit() {
      const d = S.draft;
      const days = ["S", "M", "T", "W", "T", "F", "S"].map((x) => `<span class="${d.daily ? "on" : ""}">${x}</span>`).join("");
      return {
        html: appbar("Add alarm") +
          `<div class="bigtime">${d.time || "--:--"}<small>${d.ap || ""}</small></div><div class="days">${days}</div>` +
          `<div class="formcard"><div class="field" data-id="fld-label"><small>Label</small><b>${esc(d.label || "")}</b></div>` +
          `<div class="field"><small>Sound</small><b>Default (loud)</b></div><div class="field"><small>Speak the label when it rings</small><b>On</b></div></div>` +
          `<div class="savebtn" data-id="btn-save">Save</div>`
      };
    },
    clock_list() {
      const list = S.alarms.map((a, i) => `<div class="alarm ${a.isNew ? "new" : ""}" data-id="${a.isNew ? "alarm-new" : "alarm-" + i}"><div><b>${a.t}</b> ${a.ap}<small>${esc(a.label)} · ${a.days}</small></div>${tg(a.on)}</div>`).join("");
      return { html: appbar("Alarms", false) + list };
    },
    cal_new() {
      const d = S.draft;
      return {
        html: appbar("New event") + `<div class="formcard">` +
          `<div class="field" data-id="fld-title"><small>Title</small><b>${esc(d.title || "")}</b></div>` +
          `<div class="field" data-id="fld-date"><small>Date</small><b>${d.date || ""}</b></div>` +
          `<div class="field" data-id="fld-time"><small>Time</small><b>${d.time || ""}</b></div>` +
          `<div class="field" data-id="fld-remind"><small>Reminder</small><b>${d.remind || ""}</b></div></div>` +
          `<div class="savebtn" data-id="btn-save">Save</div>`
      };
    },
    cal_day() {
      const ev = S.events[S.events.length - 1];
      let hours = "";
      for (let h = 9; h <= 14; h++) {
        const lbl = (h % 12 || 12) + (h < 12 ? " AM" : " PM");
        const slot = ev && h === 11 ? `<div class="ev" data-id="ev-new" style="position:relative;margin:0"><b>${esc(ev.title)}</b><small>11:00 AM to 12:00 PM · reminder 1 hr before</small></div>` : "";
        hours += `<div class="hour" style="${slot ? "height:auto;min-height:46px;padding-bottom:4px" : ""}"><span class="h">${lbl}</span><div class="slot">${slot}</div></div>`;
      }
      return { html: appbar(fmtDay(FRI), false) + `<div class="daygrid">${hours}</div>` };
    },
    maps() {
      const nav = S.nav ? `<div class="navbar">↰ Turn left in 200 m<small>Then straight for 2.2 km</small></div>` : "";
      return {
        html: `<div class="map"><svg viewBox="0 0 336 520" preserveAspectRatio="xMidYMid slice">
          <rect width="336" height="520" fill="#e8eee6"/>
          <rect x="190" y="60" width="120" height="90" rx="10" fill="#cfe6c4"/>
          <path d="M-10 330 C 80 300, 140 380, 350 340" stroke="#aed4f0" stroke-width="22" fill="none"/>
          <g stroke="#fff" stroke-width="12" fill="none" stroke-linecap="round">
            <path d="M40 -10 V530"/><path d="M160 -10 V530"/><path d="M280 -10 V530"/>
            <path d="M-10 110 H350"/><path d="M-10 230 H350"/><path d="M-10 430 H350"/>
          </g>
          <path d="M160 450 V230 H280 V110" stroke="#1a73e8" stroke-width="7" fill="none" stroke-linecap="round" stroke-linejoin="round"/>
          <circle cx="160" cy="450" r="11" fill="#1a73e8" stroke="#fff" stroke-width="4"/>
          <g transform="translate(280 96)"><path d="M0 14 L-12 -6 A14 14 0 1 1 12 -6 Z" fill="#d93025"/><text x="0" y="-2" text-anchor="middle" font-size="13" font-weight="700" fill="#fff" font-family="Inter,sans-serif">H</text></g>
        </svg>${nav}
        <div class="mapcard"><b>Sunrise Hospital (sample)</b><small>2.4 km · about 9 min · open 24 hours</small><div class="go" data-id="btn-go">${S.nav ? "Directions on" : "Start"}</div></div></div>`
      };
    }
  };

  // ---------- render ----------
  const view = $("#view");
  const statusbar = $("#statusbar");
  function renderStatus(dark) {
    const net = S.airplane ? "<span>✈</span>" : `<span>${S.dataSaver ? "◐ " : ""}4G ▂▄▆</span>`;
    statusbar.className = "statusbar" + (dark ? " dark" : "");
    statusbar.innerHTML = `<span>${clockNow()}</span><span class="ic">${net}<span>76% ▮</span></span>`;
  }
  function render(name, hl) {
    const changed = name !== currentScreen;
    const prevScroll = view.firstElementChild ? view.firstElementChild.scrollTop : 0;
    currentScreen = name;
    const out = SCREENS[name]();
    view.innerHTML = `<div class="scr ${out.cls || ""} ${changed ? "" : "noanim"}" style="overflow-y:auto">${out.html}</div>`;
    const scr = view.firstElementChild;
    if (!changed) scr.scrollTop = prevScroll;
    renderStatus(!!out.dark || name === "maps");
    if (hl) {
      const el = $(`[data-id="${hl}"]`, view);
      if (el) {
        el.classList.add("hl");
        const top = el.offsetTop, h = el.offsetHeight;
        if (top + h > scr.scrollTop + scr.clientHeight - 10) scr.scrollTop = top - 60;
      }
    }
  }
  function tapAt(hl) {
    const el = $(`[data-id="${hl}"]`, view);
    if (!el) return;
    const sr = $(".screen").getBoundingClientRect();
    const er = (el.querySelector(".tg,.radio,.go") || el.querySelector("i") || el).getBoundingClientRect();
    const dot = document.createElement("div");
    dot.className = "tap";
    dot.style.left = er.left - sr.left + er.width / 2 + "px";
    dot.style.top = er.top - sr.top + er.height / 2 + "px";
    $(".screen").appendChild(dot);
    setTimeout(() => dot.remove(), 800);
  }

  // ---------- agent panel ----------
  const caption = $("#caption"), you = $("#you"), orb = $("#orb"), agentState = $("#agent-state");
  const UI = {
    you: { en: "You said", hi: "आपने कहा", te: "మీరు చెప్పింది" },
    yes: { en: "Yes", hi: "हाँ", te: "అవును" },
    no: { en: "No", hi: "नहीं", te: "వద్దు" },
    idle: { en: "Tap a problem or a task to begin.", hi: "शुरू करने के लिए कोई समस्या या काम चुनिए।", te: "మొదలుపెట్టడానికి ఒక సమస్య లేదా పనిని ఎంచుకోండి." },
    unknown: {
      en: "This prototype can't do that one yet. Try one of the listed problems or tasks.",
      hi: "यह काम इस प्रोटोटाइप में अभी नहीं है। दी गई समस्याओं या कामों में से कोई चुनिए।",
      te: "ఈ పని ఈ ప్రోటోటైప్‌లో ఇంకా లేదు. ఇచ్చిన సమస్యలు లేదా పనుల్లో ఒకటి ఎంచుకోండి."
    }
  };
  function setState(st) {
    agentState.textContent = st;
    orb.className = "orb" + (st === "speaking" ? " talk" : st === "listening" ? " listen" : "");
  }

  // ---------- speech out ----------
  const ttsBox = $("#tts");
  let voices = [];
  function loadVoices() { voices = "speechSynthesis" in window ? speechSynthesis.getVoices() : []; }
  if ("speechSynthesis" in window) { loadVoices(); speechSynthesis.onvoiceschanged = loadVoices; }
  const voiceFor = (l) => voices.find((v) => v.lang && v.lang.replace("_", "-").toLowerCase().startsWith(l + "-in")) || voices.find((v) => v.lang && v.lang.toLowerCase().startsWith(l));
  function speak(text, tok) {
    const minWait = Math.max(1700, text.length * 52);
    if (!ttsBox.checked || !("speechSynthesis" in window)) return sleep(minWait, tok);
    const v = voiceFor(lang);
    if (!v) return sleep(minWait, tok);
    return new Promise((res, rej) => {
      speechSynthesis.cancel();
      const u = new SpeechSynthesisUtterance(text);
      u.voice = v; u.lang = v.lang; u.rate = 0.95;
      let done = false;
      const finish = () => { if (done) return; done = true; tok !== runTok ? rej(CANCEL) : res(); };
      u.onend = finish; u.onerror = finish;
      speechSynthesis.speak(u);
      setTimeout(finish, minWait + 9000);
    });
  }
  ttsBox.addEventListener("change", () => {
    const hint = $("#ask-hint");
    if (ttsBox.checked && "speechSynthesis" in window) {
      loadVoices();
      const missing = ["te", "hi", "en"].filter((l) => !voiceFor(l));
      if (missing.length) {
        const names = { te: "Telugu", hi: "Hindi", en: "English" };
        hint.textContent = "This browser has no " + missing.map((m) => names[m]).join(" or ") + " voice, so those captions stay silent. The app uses Android's own text to speech.";
        hint.className = "hint warn";
      }
    } else { hint.textContent = "Works in Telugu, Hindi or English."; hint.className = "hint"; }
  });

  // ---------- trace ----------
  const logEl = $("#log"), pipe = $("#pipe"), planBox = $("#plan"), planList = $("#plan-list");
  function log(line) {
    if (logEl.querySelector(".muted")) logEl.innerHTML = "";
    const d = document.createElement("div");
    let cls = "";
    if (/✓/.test(line)) cls = "ok"; else if (/✗|risk/.test(line)) cls = "warn"; else if (/^(intent|recipe|plan|asr|a11y)/.test(line.trim())) cls = "k";
    d.className = cls;
    const t = new Date();
    d.textContent = (line.startsWith("  ") ? "         " : `[${String(t.getMinutes()).padStart(2, "0")}:${String(t.getSeconds()).padStart(2, "0")}.${String(t.getMilliseconds()).padStart(3, "0").slice(0, 1)}] `) + line.trim();
    logEl.appendChild(d);
    logEl.scrollTop = logEl.scrollHeight;
  }
  function pipeAt(k) {
    let passed = true;
    $$("li", pipe).forEach((li) => {
      li.classList.remove("on", "done");
      if (li.dataset.k === k) { li.classList.add("on"); passed = false; }
      else if (passed && k) li.classList.add("done");
    });
    if (k === "all") $$("li", pipe).forEach((li) => li.classList.add("done"));
  }
  function planAt(i) {
    $$("li", planList).forEach((li, j) => { li.className = j < i ? "ok" : j === i ? "cur" : ""; });
  }
  function setNet(on) {
    const b = $("#offline");
    b.textContent = on ? "Internet for live map only" : "Offline · on-device";
    b.className = "badge-off" + (on ? " net" : "");
  }

  // ---------- scenarios ----------
  const L = (en, hi, te) => ({ en, hi, te });
  const SC = {
    msgs: {
      group: "fix", e: "💬",
      say: L("My WhatsApp messages aren't coming", "मेरे WhatsApp मैसेज नहीं आ रहे हैं", "నా WhatsApp మెసేజ్‌లు రావడం లేదు"),
      recipe: "fix.messages_not_arriving",
      plan: ["Check network: airplane mode, mobile data", "Check WhatsApp notification permission", "Check WhatsApp battery limit", "Fix what is off", "Verify and tell the user"],
      setup() { S.waNotif = false; S.waBattery = "res"; },
      steps: [
        { s: "home", hl: "app-settings", plan: 0, say: L("Let's see why messages aren't coming. First, the internet.", "चलिए देखते हैं कि मैसेज क्यों नहीं आ रहे। पहले इंटरनेट जाँचते हैं।", "మెసేజ్‌లు ఎందుకు రావడం లేదో చూస్తాను. ముందు ఇంటర్నెట్ చూస్తాను."), log: ["intent → android.settings.WIRELESS_SETTINGS"] },
        { s: "network", hl: "row-airplane", say: L("The internet is fine. Airplane mode is off and data is on.", "इंटरनेट ठीक है। एयरप्लेन मोड बंद है और डेटा चालू है।", "ఇంటర్నెట్ బాగానే ఉంది. ఎయిర్‌ప్లేన్ మోడ్ ఆఫ్‌లో ఉంది, డేటా ఆన్‌లో ఉంది."), log: ['a11y.read("Airplane mode") = off ✓', 'a11y.read("Mobile data") = on ✓'] },
        { s: "appinfo", hl: "row-wa-notif", plan: 1, say: L("Found it. WhatsApp notifications are turned off.", "मिल गया। WhatsApp की नोटिफिकेशन बंद हैं।", "దొరికింది. WhatsApp నోటిఫికేషన్లు ఆఫ్‌లో ఉన్నాయి."), log: ["intent → android.settings.APPLICATION_DETAILS_SETTINGS", "  data=package:com.whatsapp", 'a11y.read("Notifications") = "Off" ✗'] },
        { s: "wanotif", hl: "row-wa-all", plan: 3, act: () => { S.waNotif = true; }, say: L("Turning them on.", "इन्हें चालू कर रहे हैं।", "వాటిని ఆన్ చేస్తున్నాను."), log: ["intent → android.settings.APP_NOTIFICATION_SETTINGS", 'a11y.find(text="All WhatsApp notifications").toggle() → on'] },
        { s: "appinfo", hl: "row-wa-battery", plan: 2, say: L("Battery saving is also stopping WhatsApp in the background.", "बैटरी सेवर भी WhatsApp को बैकग्राउंड में रोक रहा है।", "బ్యాటరీ సేవర్ కూడా WhatsApp‌ని బ్యాక్‌గ్రౌండ్‌లో ఆపుతోంది."), log: ['a11y.read("App battery usage") = "Restricted" ✗'] },
        { s: "wabattery", hl: "opt-unres", plan: 3, act: () => { S.waBattery = "unres"; }, say: L("Setting it to Unrestricted, so messages arrive on time.", "इसे Unrestricted कर रहे हैं, ताकि मैसेज समय पर आएँ।", "మెసేజ్‌లు సమయానికి రావాలని దీన్ని Unrestricted చేస్తున్నాను."), log: ['a11y.find(text="Unrestricted").click() ✓'] },
        { s: "home", plan: 4, pipe: "verify", act: () => { S.banner = { from: "Lakshmi (sample)", text: "Amma, did you reach home?" }; }, say: L("Done. I fixed two settings. Your messages will come now.", "हो गया। दो सेटिंग ठीक कर दीं। अब आपके मैसेज आएँगे।", "అయిపోయింది. రెండు సెట్టింగ్‌లు సరిచేశాను. ఇప్పుడు మీ మెసేజ్‌లు వస్తాయి."), log: ["verify: notifications_enabled(com.whatsapp) = true ✓", "verify: background_restricted = false ✓", "undo log: 2 changes saved"] }
      ]
    },
    data: {
      group: "fix", e: "📶",
      say: L("My internet is not working", "मेरा इंटरनेट नहीं चल रहा", "నా ఇంటర్నెట్ పనిచేయడం లేదు"),
      recipe: "fix.no_internet",
      plan: ["Check airplane mode", "Check mobile data", "Check Data Saver", "Fix what is off", "Verify the connection"],
      setup() { S.airplane = true; S.dataSaver = true; },
      steps: [
        { s: "home", hl: "app-settings", plan: 0, say: L("Let me check the network.", "चलिए नेटवर्क देखते हैं।", "నెట్‌వర్క్ చూస్తాను."), log: ["intent → android.settings.WIRELESS_SETTINGS"] },
        { s: "network", hl: "row-airplane", say: L("Airplane mode is on. That stops the internet and calls.", "एयरप्लेन मोड चालू है। इससे इंटरनेट और कॉल बंद हो जाते हैं।", "ఎయిర్‌ప్లేన్ మోడ్ ఆన్‌లో ఉంది. దీని వల్ల ఇంటర్నెట్, కాల్స్ ఆగిపోతాయి."), log: ['a11y.read("Airplane mode") = on ✗'] },
        { s: "network", hl: "row-airplane", plan: 3, act: () => { S.airplane = false; }, say: L("Turning it off.", "इसे बंद कर रहे हैं।", "దాన్ని ఆఫ్ చేస్తున్నాను."), log: ['a11y.find(text="Airplane mode").toggle() → off ✓'] },
        { s: "network", hl: "row-datasaver", plan: 2, say: L("Data Saver is also on. It stops apps from using data.", "डेटा सेवर भी चालू है। यह ऐप्स का डेटा रोकता है।", "డేటా సేవర్ కూడా ఆన్‌లో ఉంది. ఇది యాప్‌లకు డేటా ఆపుతుంది."), log: ['a11y.read("Data Saver") = on ✗'] },
        { s: "datasaver", hl: "row-ds", plan: 3, act: () => { S.dataSaver = false; }, say: L("Turning Data Saver off.", "डेटा सेवर बंद कर रहे हैं।", "డేటా సేవర్ ఆఫ్ చేస్తున్నాను."), log: ['a11y.find(text="Use Data Saver").toggle() → off ✓'] },
        { s: "home", plan: 4, pipe: "verify", say: L("Done. Your internet is working again.", "हो गया। इंटरनेट फिर से चल रहा है।", "అయిపోయింది. ఇంటర్నెట్ మళ్ళీ పనిచేస్తోంది."), log: ["verify: ConnectivityManager → mobile 4G connected ✓", "undo log: 2 changes saved"] }
      ]
    },
    storage: {
      group: "fix", e: "💾",
      say: L("The phone says storage is full", "फ़ोन बोल रहा है स्टोरेज फुल है", "ఫోన్ స్టోరేజ్ నిండిపోయిందని చూపిస్తోంది"),
      recipe: "fix.storage_full",
      plan: ["Read storage usage", "Clear temporary files (safe)", "Find large items that can go", "Ask before deleting anything", "Verify free space"],
      setup() { S.used = 125.4; S.temp = 2.1; S.fwd = 9.6; S.fwdCount = 46; },
      steps: [
        { s: "home", hl: "app-settings", plan: 0, say: L("Let me look at your storage.", "चलिए आपका स्टोरेज देखते हैं।", "మీ స్టోరేజ్ చూస్తాను."), log: ["intent → android.settings.INTERNAL_STORAGE_SETTINGS"] },
        { s: "storage", hl: "st-total", say: L("Your storage is almost full: 98% is used.", "आपका स्टोरेज लगभग भर गया है: 98% इस्तेमाल हो चुका है।", "మీ స్టోరేజ్ దాదాపు నిండిపోయింది: 98% వాడేశారు."), log: ["a11y.read(storage) = 125.4 of 128 GB (98%) ✗"] },
        { s: "cleanup", hl: "row-cl-temp", plan: 1, act: () => { S.used -= 2.1; S.temp = 0.0; }, say: L("Clearing 2.1 GB of temporary files. Nothing of yours is deleted.", "2.1 GB की अस्थायी फ़ाइलें साफ़ कर रहे हैं। आपका कुछ भी डिलीट नहीं होगा।", "2.1 GB తాత్కాలిక ఫైల్స్ క్లియర్ చేస్తున్నాను. మీది ఏదీ డిలీట్ అవ్వదు."), log: ['a11y.find(text="Temporary files").click() → Clear', "freed 2.1 GB ✓"] },
        {
          s: "cleanup", hl: "row-cl-fwd", plan: 2,
          say: L("There are 46 forwarded videos in WhatsApp, 9.6 GB. Shall I delete them? Say yes or no.", "WhatsApp में 46 फॉरवर्ड किए गए वीडियो हैं, 9.6 GB। क्या इन्हें डिलीट करें? हाँ या ना बोलिए।", "WhatsApp‌లో 46 ఫార్వర్డ్ చేసిన వీడియోలు ఉన్నాయి, 9.6 GB. వాటిని డిలీట్ చేయాలా? అవును లేదా వద్దు అని చెప్పండి."),
          log: ["found: 46 forwarded videos, 9.6 GB", "risk: deletes user data → waiting for a spoken yes"],
          confirm: {
            yes: [
              { s: "cleanup", hl: "row-cl-fwd", plan: 3, act: () => { S.used -= 9.6; S.fwd = 0; }, say: L("Deleting the 46 videos. Your photos and chats stay.", "46 वीडियो डिलीट कर रहे हैं। फ़ोटो और चैट वैसे ही रहेंगे।", "46 వీడియోలు డిలీట్ చేస్తున్నాను. ఫోటోలు, చాట్స్ అలాగే ఉంటాయి."), log: ["user said yes ✓", "a11y: select 46 items → Delete"] },
              { s: "storage", hl: "st-total", plan: 4, pipe: "verify", say: L("Done. Your phone now has about 14 GB free.", "हो गया। अब फ़ोन में करीब 14 GB जगह खाली है।", "అయిపోయింది. ఇప్పుడు ఫోన్‌లో దాదాపు 14 GB ఖాళీ ఉంది."), log: ["verify: 14.3 GB free ✓"] }
            ],
            no: [
              { s: "storage", hl: "st-total", plan: 4, pipe: "verify", say: L("Okay, I won't delete them. 4.7 GB is free now.", "ठीक है, डिलीट नहीं करेंगे। अभी 4.7 GB खाली है।", "సరే, డిలీట్ చేయను. ఇప్పుడు 4.7 GB ఖాళీ ఉంది."), log: ["user said no → nothing deleted ✓", "verify: 4.7 GB free"] }
            ]
          }
        }
      ]
    },
    alarm: {
      group: "do", e: "💊",
      say: L("Remind me to take my BP tablet at 8 every night", "हर रात 8 बजे BP की गोली की याद दिलाना", "ప్రతి రాత్రి 8 గంటలకు BP టాబ్లెట్ వేసుకోమని గుర్తు చేయి"),
      label: L("BP tablet", "BP की गोली", "BP టాబ్లెట్"),
      recipe: "do.daily_medicine_alarm",
      plan: ['Understand: daily, 8:00 PM, label "BP tablet"', "Create the alarm in the Clock app", "Verify the alarm is on"],
      steps: [
        { s: "home", hl: "app-clock", plan: 0, say: L("Setting a daily alarm at 8 at night for your BP tablet.", "हर रात 8 बजे BP की गोली का अलार्म लगा रहे हैं।", "ప్రతి రాత్రి 8 గంటలకు BP టాబ్లెట్ అలారం పెడుతున్నాను."), log: ["slots: time=20:00 repeat=daily label=BP tablet"] },
        { s: "clock_edit", hl: "fld-label", plan: 1, pre: () => { S.draft = { time: "8:00", ap: "PM", daily: true, label: "" }; }, type: { fld: "fld-label", key: "label", src: "label" }, say: L("8 PM, every day, with the name BP tablet.", "रात 8 बजे, हर दिन, नाम: BP की गोली।", "రాత్రి 8 గంటలు, ప్రతి రోజు, పేరు: BP టాబ్లెట్."), log: ["intent → android.intent.action.SET_ALARM", "  EXTRA_HOUR=20 EXTRA_MINUTES=0", "  EXTRA_DAYS=[SUN..SAT] EXTRA_MESSAGE=BP tablet"] },
        { s: "clock_edit", hl: "btn-save", act: () => { S.alarms.push({ t: "8:00", ap: "PM", label: S.draft.label, days: "Every day", on: true, isNew: true }); }, log: ['a11y.find(text="Save").click()'] },
        { s: "clock_list", hl: "alarm-new", plan: 2, pipe: "verify", say: L("Done. Every night at 8, the phone will ring and remind you.", "हो गया। हर रात 8 बजे फ़ोन बजेगा और याद दिलाएगा।", "అయిపోయింది. ప్రతి రాత్రి 8 గంటలకు ఫోన్ మోగి గుర్తు చేస్తుంది."), log: ["verify: alarm 20:00 daily, enabled ✓", "undo log: 1 alarm added"] }
      ]
    },
    calendar: {
      group: "do", e: "🩺",
      say: L("Add my eye doctor appointment on Friday at 11", "शुक्रवार 11 बजे आँखों के डॉक्टर का अपॉइंटमेंट जोड़ दो", "శుక్రవారం 11 గంటలకు కంటి డాక్టర్ అపాయింట్‌మెంట్ పెట్టు"),
      label: L("Eye doctor", "आँखों के डॉक्टर", "కంటి డాక్టర్"),
      recipe: "do.add_appointment",
      plan: ["Understand: eye doctor, this Friday, 11:00 AM", "Create the event with a reminder 1 hour before", "Verify the event is saved"],
      steps: [
        { s: "home", hl: "app-calendar", plan: 0, say: L("Adding the eye doctor appointment to your calendar.", "आपके कैलेंडर में आँखों के डॉक्टर का अपॉइंटमेंट जोड़ रहे हैं।", "మీ క్యాలెండర్‌లో కంటి డాక్టర్ అపాయింట్‌మెంట్ పెడుతున్నాను."), log: () => [`slots: title=Eye doctor date=${fmtDay(FRI)} time=11:00`] },
        { s: "cal_new", hl: "fld-title", plan: 1, pre: () => { S.draft = { title: "", date: fmtDay(FRI), time: "11:00 AM to 12:00 PM", remind: "1 hour before" }; }, type: { fld: "fld-title", key: "title", src: "label" }, say: L("Friday, 11 in the morning, with a reminder one hour before.", "शुक्रवार, सुबह 11 बजे, एक घंटे पहले रिमाइंडर के साथ।", "శుక్రవారం, ఉదయం 11 గంటలకు, ఒక గంట ముందు రిమైండర్‌తో."), log: ["intent → Intent.ACTION_INSERT (CalendarContract.Events)", "  BEGIN_TIME=Fri 11:00 END_TIME=12:00", "  Reminders.MINUTES=60"] },
        { s: "cal_new", hl: "btn-save", act: () => { S.events.push({ title: S.draft.title }); }, log: ['a11y.find(text="Save").click()'] },
        { s: "cal_day", hl: "ev-new", plan: 2, pipe: "verify", say: L("Done. It's on your calendar.", "हो गया। कैलेंडर में जुड़ गया।", "అయిపోయింది. క్యాలెండర్‌లో పెట్టాను."), log: ["verify: event found in CalendarContract ✓", "undo log: 1 event added"] }
      ]
    },
    route: {
      group: "do", e: "🏥",
      say: L("Show me the way to the hospital", "अस्पताल का रास्ता दिखाओ", "హాస్పిటల్‌కి దారి చూపించు"),
      recipe: "do.route_to_place",
      plan: ["Find the nearest hospital (live map needs internet)", "Show the route", "Start voice directions"],
      net: true,
      steps: [
        { s: "home", hl: "app-maps", plan: 0, say: L("Looking for the nearest hospital. Only this step uses the internet.", "पास का अस्पताल ढूँढ रहे हैं। सिर्फ़ इस काम के लिए इंटरनेट लगेगा।", "దగ్గర్లోని హాస్పిటల్ వెతుకుతున్నాను. ఈ ఒక్క పనికే ఇంటర్నెట్ కావాలి."), log: ["note: live directions use the internet, only for this task"] },
        { s: "maps", plan: 1, say: L("Sunrise Hospital is 2.4 km away, about 9 minutes.", "सनराइज़ अस्पताल 2.4 किमी दूर है, करीब 9 मिनट।", "సన్‌రైజ్ హాస్పిటల్ 2.4 కి.మీ దూరంలో ఉంది, దాదాపు 9 నిమిషాలు."), log: ["intent → geo:0,0?q=hospital", "nearest: Sunrise Hospital (sample), 2.4 km"] },
        { s: "maps", hl: "btn-go", plan: 2, act: () => { S.nav = true; }, say: L("Starting directions now.", "अब रास्ता बताना शुरू कर रहे हैं।", "ఇప్పుడు దారి చెప్పడం మొదలుపెడుతున్నాను."), log: ['a11y.find(text="Start").click() ✓'] },
        { s: "maps", plan: 3, pipe: "verify", say: L("Directions are on. In 200 metres, turn left.", "रास्ता शुरू हो गया। 200 मीटर बाद बाएँ मुड़िए।", "దారి మొదలైంది. 200 మీటర్ల తర్వాత ఎడమకు తిరగండి."), log: ["verify: navigation running ✓"] }
      ]
    }
  };

  const KEYS = {
    msgs: ["message", "whatsapp", "notification", "मैसेज", "मेसेज", "संदेश", "नोटिफिकेशन", "మెసేజ్", "సందేశ", "నోటిఫికేషన్"],
    data: ["internet", "data", "network", "wifi", "signal", "net", "इंटरनेट", "नेट", "डेटा", "नेटवर्क", "ఇంటర్నెట్", "నెట్", "డేటా"],
    storage: ["storage", "full", "space", "memory", "स्टोरेज", "मेमोरी", "जगह", "फुल", "స్టోరేజ్", "మెమరీ", "నిండ", "ఖాళీ"],
    alarm: ["alarm", "remind", "tablet", "medicine", "pill", "अलार्म", "गोली", "दवा", "याद", "అలారం", "టాబ్లెట్", "మందు", "గుర్తు"],
    calendar: ["doctor", "appointment", "calendar", "meeting", "डॉक्टर", "डाक्टर", "अपॉइंटमेंट", "कैलेंडर", "డాక్టర్", "అపాయింట్", "క్యాలెండర్"],
    route: ["hospital", "route", "direction", "map", "way to", "navigate", "अस्पताल", "हॉस्पिटल", "रास्ता", "मैप", "హాస్పిటల్", "ఆసుపత్రి", "దారి", "మ్యాప్"]
  };
  function match(text) {
    const t = text.toLowerCase();
    let best = null, bestN = 0;
    for (const k of Object.keys(KEYS)) {
      const n = KEYS[k].filter((w) => t.includes(w)).length;
      if (n > bestN) { best = k; bestN = n; }
    }
    return best;
  }
  function detectLang(text) {
    if (/[ఀ-౿]/.test(text)) return "te";
    if (/[ऀ-ॿ]/.test(text)) return "hi";
    return null;
  }

  // ---------- runner ----------
  async function typeInto(fld, key, text, tok) {
    const el = $(`[data-id="${fld}"] b`, view);
    for (let i = 1; i <= text.length; i++) {
      S.draft[key] = text.slice(0, i);
      if (el) { el.textContent = S.draft[key]; el.classList.add("typing"); }
      await sleep(70, tok);
    }
    if (el) el.classList.remove("typing");
  }

  async function runSteps(sc, steps, tok) {
    for (const st of steps) {
      if (st.pre) st.pre();
      render(st.s, st.hl);
      pipeAt(st.pipe || "act");
      if (st.plan !== undefined) planAt(st.plan);
      const lines = typeof st.log === "function" ? st.log() : st.log || [];
      lines.forEach(log);
      let talk = Promise.resolve();
      if (st.say) {
        const text = st.say[lang];
        caption.textContent = text;
        setState("speaking");
        talk = speak(text, tok);
      } else setState("working");
      if (st.type) {
        await sleep(500, tok);
        await typeInto(st.type.fld, st.type.key, sc[st.type.src][lang], tok);
      }
      if (st.hl) {
        await sleep(st.act ? 900 : 700, tok);
        if (st.act || /^app-|btn-/.test(st.hl)) tapAt(st.hl);
      }
      if (st.act) {
        await sleep(250, tok);
        st.act();
        render(st.s, null);
      }
      await talk;
      if (!st.say) await sleep(700, tok);
      if (st.confirm) {
        setState("waiting for your yes");
        const ans = await askConfirm(tok);
        await runSteps(sc, st.confirm[ans ? "yes" : "no"], tok);
      }
      await sleep(250, tok);
    }
  }

  function askConfirm(tok) {
    const box = $("#confirm");
    $("#yes").textContent = UI.yes[lang];
    $("#no").textContent = UI.no[lang];
    box.hidden = false;
    return new Promise((res, rej) => {
      const done = (v) => { box.hidden = true; $("#yes").onclick = $("#no").onclick = null; clearInterval(iv); res(v); };
      $("#yes").onclick = () => done(true);
      $("#no").onclick = () => done(false);
      const iv = setInterval(() => { if (tok !== runTok) { clearInterval(iv); box.hidden = true; rej(CANCEL); } }, 200);
    });
  }

  async function run(key, spoken) {
    const tok = ++runTok;
    if ("speechSynthesis" in window) speechSynthesis.cancel();
    const sc = SC[key];
    $$(".chip").forEach((c) => c.classList.toggle("active", c.dataset.k === key));
    $("#undo").hidden = true;
    $("#confirm").hidden = true;
    S = fresh();
    if (sc.setup) sc.setup();
    snapshot = JSON.parse(JSON.stringify(S));
    currentScreen = "";
    render("home");
    logEl.innerHTML = "";
    planBox.hidden = true;
    setNet(false);
    $("#recipe-name").textContent = "tested fix or task";
    const said = spoken || sc.say[lang];
    you.innerHTML = `${UI.you[lang]}: <q>${esc(said)}</q>`;
    caption.textContent = "…";
    try {
      setState("listening");
      pipeAt("asr");
      log(`asr: "${said}" (${LOCALE[lang]})`);
      await sleep(900, tok);
      setState("thinking");
      pipeAt("plan");
      log("plan: on-device planner picks a recipe");
      await sleep(1000, tok);
      pipeAt("recipe");
      $("#recipe-name").textContent = sc.recipe;
      log("recipe: " + sc.recipe);
      planList.innerHTML = sc.plan.map((p) => `<li>${esc(p)}</li>`).join("");
      planBox.hidden = false;
      if (sc.net) setNet(true);
      await sleep(700, tok);
      await runSteps(sc, sc.steps, tok);
      pipeAt("all");
      $$("li", planList).forEach((li) => (li.className = "ok"));
      setState("done");
      $("#undo").hidden = false;
    } catch (e) {
      if (e !== CANCEL) throw e;
    }
  }

  // ---------- controls ----------
  function buildChips() {
    ["fix", "do"].forEach((g) => {
      $("#chips-" + g).innerHTML = Object.entries(SC)
        .filter(([, v]) => v.group === g)
        .map(([k, v]) => `<button class="chip" data-k="${k}"><span class="e">${v.e}</span><span>${esc(v.say[lang])}</span></button>`)
        .join("");
    });
    $$(".chip").forEach((c) => c.addEventListener("click", () => run(c.dataset.k)));
  }
  function setLang(l) {
    lang = l;
    $$("#lang button").forEach((b) => b.classList.toggle("on", b.dataset.lang === l));
    buildChips();
    if (!runTok || agentState.textContent === "listening") caption.textContent = UI.idle[lang];
  }
  $$("#lang button").forEach((b) => b.addEventListener("click", () => setLang(b.dataset.lang)));

  $("#ask").addEventListener("submit", (e) => {
    e.preventDefault();
    const text = $("#ask-in").value.trim();
    if (!text) return;
    const dl = detectLang(text);
    if (dl && dl !== lang) setLang(dl);
    const k = match(text);
    if (k) { run(k, text); return; }
    runTok++;
    you.innerHTML = `${UI.you[lang]}: <q>${esc(text)}</q>`;
    caption.textContent = UI.unknown[lang];
    setState("listening");
    log(`asr: "${text}" → no tested recipe matched`);
  });

  // browser speech input (the real app uses on-device recognition)
  const SR = window.SpeechRecognition || window.webkitSpeechRecognition;
  const mic = $("#mic");
  if (!SR) mic.style.display = "none";
  else {
    let rec = null;
    mic.addEventListener("click", () => {
      if (rec) { rec.stop(); return; }
      rec = new SR();
      rec.lang = LOCALE[lang];
      rec.interimResults = false;
      rec.onresult = (ev) => {
        $("#ask-in").value = ev.results[0][0].transcript;
        $("#ask").requestSubmit();
      };
      rec.onend = () => { mic.classList.remove("rec"); rec = null; };
      rec.onerror = () => { $("#ask-hint").textContent = "The browser couldn't use the microphone. You can type instead."; };
      mic.classList.add("rec");
      $("#ask-hint").textContent = "Listening… (this web demo uses your browser's speech service; the app uses on-device recognition)";
      rec.start();
    });
  }

  $("#reset").addEventListener("click", () => {
    runTok++;
    if ("speechSynthesis" in window) speechSynthesis.cancel();
    S = fresh();
    currentScreen = "";
    render("home");
    you.innerHTML = "";
    caption.textContent = UI.idle[lang];
    setState("listening");
    logEl.innerHTML = '<div class="muted">Waiting for a request…</div>';
    planBox.hidden = true;
    pipeAt(null);
    setNet(false);
    $("#confirm").hidden = true;
    $("#undo").hidden = true;
    $$(".chip").forEach((c) => c.classList.remove("active"));
  });

  $("#undo").addEventListener("click", () => {
    if (!snapshot) return;
    S = JSON.parse(JSON.stringify(snapshot));
    S.banner = null;
    currentScreen = "";
    render("home");
    log("undo: phone restored to how it was before ✓");
    caption.textContent = { en: "I put everything back the way it was.", hi: "सब कुछ पहले जैसा कर दिया।", te: "అన్నీ ముందు ఉన్నట్టే చేశాను." }[lang];
    $("#undo").hidden = true;
  });

  // ---------- init ----------
  buildChips();
  render("home");
  setState("listening");
  setInterval(() => renderStatus(statusbar.classList.contains("dark")), 30000);
})();
