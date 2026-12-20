// Bharosa cloud AI (20 Dec, Hari chose "Add cloud, labelled").
//
// The Android app sends the same prompt it would give the on-phone model;
// this function asks Google Gemini with the GEMINI_API_KEY kept in Vercel
// (production only) and returns the model's text. The key never leaves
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
  const key = process.env.GEMINI_API_KEY;
  if (!key) return res.status(503).json({ error: "cloud AI not set up" });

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
  for (const model of MODELS) {
    if (Date.now() - t0 > TOTAL_MS) break;
    for (const variant of [body, withoutExtras(body)]) {
      let r;
      try { r = await ask(model, variant, key); } catch (e) { last = { status: 504, msg: "timeout" }; break; }
      if (r.status === 200) {
        const text = (r.data?.candidates?.[0]?.content?.parts || []).map((p) => p.text || "").join("").trim();
        if (!text) { last = { status: 502, msg: "empty reply" }; break; }
        return res.status(200).json({ text, model, ms: Date.now() - t0 });
      }
      last = { status: r.status, msg: r.data?.error?.message || "error" };
      if (r.status !== 400) break;          // 400: retry once without schema/thinking fields
    }
    if (last) tried.push(`${model} ${last.status}: ${String(last.msg).slice(0, 80)}`);
    // A wrong key (401/403) won't get better with another model; anything else (404, 429, 5xx, timeout) tries the next one.
    if (last && (last.status === 401 || last.status === 403)) break;
  }
  return res.status(502).json({ error: `cloud AI failed (${last?.status}): ${String(last?.msg).slice(0, 200)}`, tried });
}

/** Older model names reject thinkingConfig or responseJsonSchema; ask again with the plain JSON mode. */
function withoutExtras(body) {
  const g = { ...body.generationConfig };
  delete g.thinkingConfig;
  delete g.responseJsonSchema;
  return { ...body, generationConfig: g };
}
