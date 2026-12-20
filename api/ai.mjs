// Bharosa cloud AI (20 Dec, Hari chose "Add cloud, labelled").
//
// The Android app sends the same prompt it would give the on-phone model;
// this function asks OpenRouter (if OPENROUTER_API_KEY is set) and then Google Gemini with the
// key(s) kept in Vercel (GEMINI_API_KEY and optional extra keys, see readKeys; production only)
// and returns the model's text. A key never leaves
// Vercel and is never in the APK.
//
// Guards, because the URL is public: an app header, size caps on every
// field, a token cap, and a small per-IP rate limit (per warm instance).
// Nothing is stored or logged beyond Vercel's own request log line.

// Busy (503), rate-limited (429) or slow models hand over to the next one, so one model's
// load spike doesn't make the app go quiet (20 Dec: gemini-flash-latest answered 503 "high demand").
// 20 Dec 23:25: Google retired gemini-2.0-flash and its 404 names gemini-3.8-flash as the current one, so that goes first.
const MODELS = [...new Set([process.env.GEMINI_MODEL, "gemini-3.8-flash", "gemini-2.5-flash", "gemini-flash-latest", "gemini-2.5-flash-lite", "gemini-2.0-flash"].filter(Boolean))];
const TRY_MS = 8_000;
// 20 Dec 23:40: gemini-3.8-flash timed out at 8 s on every live try. Gemini 3 models ignore
// thinkingBudget and think by default, so they get thinkingLevel "minimal" and 10 s (the app waits 12 s).
const TRY_MS_G3 = 10_000;
const isG3 = (m) => /^gemini-3/.test(m);
const TOTAL_MS = 24_000;
const APP_HEADER = "x-bharosa-app";
const APP_VALUE = "bharosa-android-1";
const MAX_SYSTEM = 8000;
const MAX_USER = 8000;
const MAX_SCHEMA = 4000;
const MAX_IMAGE_B64 = 2_000_000; // about 1.5 MB of JPEG
const MAX_TOKENS = 512;
const PER_MINUTE = 30;

// 21 Dec: key rotation (Hari: "Build rotation"). Keys come from GEMINI_API_KEY, then
// GEMINI_API_KEYS (comma-separated), then GEMINI_API_KEY_2 ... GEMINI_API_KEY_9. When a key
// answers quota or rate limit (429) or is refused (401/403, or a 400 about the key), the same model
// is asked with the next key. A key that hit its quota for a model is skipped for that model for
// a minute. Keys are never logged or returned; `tried` names them only as key 1, key 2 and so on.
// A value pasted into Vercel can carry quotes, "NAME=" in front, or two keys on separate lines; each
// variable is split on commas, spaces and line breaks and cleaned, so only plain keys are sent.
function cleanKeys(v) {
  return String(v || "")
    .split(/[\s,;]+/)
    .map((k) => k.replace(/^[A-Z0-9_]+=/, "").replace(/^["'\u201c\u2018`]+|["'\u201d\u2019`]+$/g, "").trim())
    .filter((k) => k && /^[\x21-\x7e]+$/.test(k));
}
function readKeys(env = process.env) {
  const list = [...cleanKeys(env.GEMINI_API_KEY), ...cleanKeys(env.GEMINI_API_KEYS)];
  for (let i = 2; i <= 9; i++) list.push(...cleanKeys(env[`GEMINI_API_KEY_${i}`]));
  return [...new Set(list)];
}
const COOL_MS = 60_000;
const cooling = new Map(); // `${keyIndex}|${model}` -> until (ms)
const keyProblem = (status, msg) => status === 401 || status === 403 || (status === 400 && /api[ _-]?key/i.test(msg));
function scrub(msg, keys) {
  let m = String(msg || "");
  for (const k of keys) if (k) m = m.split(k).join("[key]");
  return m.replace(/AIza[0-9A-Za-z_-]{20,}/g, "[key]").replace(/sk-or-[0-9A-Za-z_-]{10,}/g, "[key]");
}

// 21 Dec: OpenRouter first (Hari has an OpenRouter key with credit, "sk-or-v1..."). Set
// OPENROUTER_API_KEY in Vercel; OPENROUTER_MODEL can name another model. If OpenRouter is
// missing, out of credit, slow or fails, the Gemini keys above are asked as before.
const OPENROUTER_URL = "https://openrouter.ai/api/v1/chat/completions";
const OPENROUTER_MODELS = [...new Set([process.env.OPENROUTER_MODEL, "google/gemini-3.8-flash"].filter(Boolean))];
const OR_TRY_MS = 9_000;

async function askOpenRouter(model, { system, user, image, schema, maxTokens }, key, plain) {
  const content = image
    ? [{ type: "text", text: user }, { type: "image_url", image_url: { url: `data:image/jpeg;base64,${image}` } }]
    : user;
  const body = {
    model,
    messages: [...(system ? [{ role: "system", content: system }] : []), { role: "user", content }],
    max_tokens: maxTokens,
    temperature: 0.2,
  };
  if (!plain) {
    body.reasoning = { effort: "minimal", exclude: true };
    if (schema) body.response_format = { type: "json_schema", json_schema: { name: "answer", strict: false, schema } };
  } else if (schema) {
    body.response_format = { type: "json_object" };
  }
  const r = await fetch(OPENROUTER_URL, {
    method: "POST",
    headers: {
      "content-type": "application/json",
      authorization: `Bearer ${key}`,
      "HTTP-Referer": "https://bharosa-site.vercel.app",
      "X-Title": "Bharosa",
    },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(OR_TRY_MS),
  });
  const data = await r.json().catch(() => ({}));
  const c = data?.choices?.[0]?.message?.content;
  const text = (Array.isArray(c) ? c.map((p) => p?.text || "").join("") : String(c || "")).trim();
  return { status: r.status, text, msg: data?.error?.message || (r.status === 200 && !text ? "empty reply" : "error") };
}

const hits = new Map();
function limited(ip) {
  const now = Date.now();
  const recent = (hits.get(ip) || []).filter((t) => now - t < 60_000);
  recent.push(now);
  hits.set(ip, recent);
  if (hits.size > 5000) hits.clear();
  return recent.length > PER_MINUTE;
}

async function ask(model, body, key) {
  if (isG3(model) && body.generationConfig?.thinkingConfig)
    body = { ...body, generationConfig: { ...body.generationConfig, thinkingConfig: { thinkingLevel: "minimal" } } };
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;
  const r = await fetch(url, {
    method: "POST",
    headers: { "content-type": "application/json", "x-goog-api-key": key },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(isG3(model) ? TRY_MS_G3 : TRY_MS),
  });
  const data = await r.json().catch(() => ({}));
  return { status: r.status, data };
}

export default async function handler(req, res) {
  res.setHeader("cache-control", "no-store");
  if (req.method !== "POST") return res.status(405).json({ error: "POST only" });
  if (req.headers[APP_HEADER] !== APP_VALUE) return res.status(403).json({ error: "not the Bharosa app" });
  const ip = String(req.headers["x-forwarded-for"] || "").split(",")[0].trim() || "unknown";
  if (limited(ip)) return res.status(429).json({ error: "too many requests" });
  const keys = readKeys();
  if (!keys.length && !String(process.env.OPENROUTER_API_KEY || "").trim()) return res.status(503).json({ error: "cloud AI not set up" });

  let b;
  try { b = typeof req.body === "string" ? JSON.parse(req.body || "{}") : req.body || {}; }
  catch { return res.status(400).json({ error: "body is not JSON" }); }   // review 20 Dec: was an uncaught 500
  const system = String(b.system || "");
  const user = String(b.user || "");
  const schema = b.schema ? String(b.schema) : "";
  const image = b.image ? String(b.image) : "";
  const maxTokens = Math.max(16, Math.min(MAX_TOKENS, Number(b.maxTokens) || 256));
  if (!user || system.length > MAX_SYSTEM || user.length > MAX_USER || schema.length > MAX_SCHEMA || image.length > MAX_IMAGE_B64)
    return res.status(413).json({ error: "request too large or empty" });

  const parts = [{ text: user }];
  if (image) parts.push({ inline_data: { mime_type: "image/jpeg", data: image } });
  const generationConfig = { maxOutputTokens: maxTokens, temperature: 0.2, thinkingConfig: { thinkingBudget: 0 } };
  let parsedSchema = null;
  if (schema) {
    try { parsedSchema = JSON.parse(schema); } catch { return res.status(400).json({ error: "schema is not JSON" }); }
    generationConfig.responseMimeType = "application/json";
    generationConfig.responseJsonSchema = parsedSchema;
  }
  const body = {
    systemInstruction: system ? { parts: [{ text: system }] } : undefined,
    contents: [{ role: "user", parts }],
    generationConfig,
  };

  const t0 = Date.now();
  let last = null;
  const tried = [];
  const keysAll = [...keys, process.env.OPENROUTER_API_KEY || ""];

  const orKey = String(process.env.OPENROUTER_API_KEY || "").trim();
  if (orKey) {
    for (const model of OPENROUTER_MODELS) {
      let r = null;
      for (const plain of [false, true]) {
        try { r = await askOpenRouter(model, { system, user, image, schema: parsedSchema, maxTokens }, orKey, plain); }
        catch (e) { r = { status: 504, text: "", msg: "timeout" }; break; }
        if (r.status === 200 && r.text) return res.status(200).json({ text: r.text, model: `openrouter:${model}`, ms: Date.now() - t0 });
        if (r.status !== 400) break;        // 400: ask once more without reasoning and schema fields
      }
      tried.push(`openrouter ${model} ${r.status}: ${scrub(r.msg, keysAll).slice(0, 80)}`);
      if (r.status === 401 || r.status === 402 || r.status === 403 || r.status === 504) break; // key, credit or time: go to Gemini
    }
  }
  const badKeys = new Set(); // refused keys, skipped for the rest of this request
  models: for (const model of MODELS) {
    for (let ki = 0; ki < keys.length; ki++) {
      if (Date.now() - t0 > TOTAL_MS) break models;
      if (badKeys.has(ki)) continue;
      const coolKey = `${ki}|${model}`;
      if ((cooling.get(coolKey) || 0) > Date.now()) { tried.push(`${model} key ${ki + 1}: skipped, quota hit in the last minute`); continue; }
      let next = "model"; // after this key: "key" = same model with the next key, "model" = next model
      last = null;
      for (const variant of [body, withoutExtras(body)]) {
        let r;
        try { r = await ask(model, variant, keys[ki]); }
        catch (e) {
          // An abort is our time limit; anything else (a key Node can't send as a header, a network error) is this key's problem.
          last = e?.name === "TimeoutError" || e?.name === "AbortError" ? { status: 504, msg: "timeout" } : { status: 401, msg: `request failed: ${scrub(e?.message || e?.name || "error", keysAll).slice(0, 60)}` };
          break;
        }
        if (r.status === 200) {
          const text = (r.data?.candidates?.[0]?.content?.parts || []).map((p) => p.text || "").join("").trim();
          if (!text) { last = { status: 502, msg: "empty reply" }; break; }
          return res.status(200).json({ text, model, ms: Date.now() - t0 });
        }
        last = { status: r.status, msg: scrub(r.data?.error?.message || "error", keysAll) };
        if (keyProblem(r.status, last.msg)) break;
        if (r.status !== 400) break;          // 400: retry once without schema/thinking fields
      }
      if (!last) continue;
      tried.push(`${model} key ${ki + 1} ${last.status}: ${String(last.msg).slice(0, 80)}`);
      if (last.status === 429) { cooling.set(coolKey, Date.now() + COOL_MS); next = "key"; }
      else if (keyProblem(last.status, last.msg)) { badKeys.add(ki); next = "key"; }
      // 404 (model gone), 5xx, timeout or empty reply: the model is the problem, so move to the next model.
      if (next === "model") continue models;
    }
    if (badKeys.size === keys.length) break; // every key refused: another model won't help
  }
  if (cooling.size > 500) cooling.clear();
  if (!last) last = keys.length ? { status: 429, msg: "every key hit its quota in the last minute" } : { status: 502, msg: "OpenRouter failed and no Gemini key is set" };
  return res.status(502).json({ error: `cloud AI failed (${last.status}): ${String(last.msg).slice(0, 200)}`, tried });
}

/** Older model names reject thinkingConfig or responseJsonSchema; ask again with the plain JSON mode. */
function withoutExtras(body) {
  const g = { ...body.generationConfig };
  delete g.thinkingConfig;
  delete g.responseJsonSchema;
  return { ...body, generationConfig: g };
}
