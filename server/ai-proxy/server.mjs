import crypto from "node:crypto";
import http from "node:http";

const PORT = Number(process.env.PORT || 8080);
const HOST = process.env.HOST || "127.0.0.1";

function parseModelList(rawValue, fallbackList) {
  const items = String(rawValue || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
  return items.length > 0 ? items : fallbackList;
}

function envPositiveInt(name, fallback) {
  const value = Number(process.env[name]);
  return Number.isFinite(value) && value > 0 ? Math.trunc(value) : fallback;
}

const GROQ_BASE_URL = (process.env.GROQ_BASE_URL || "https://api.groq.com/openai/v1").replace(/\/+$/, "");
const GROQ_API_KEY = (process.env.GROQ_API_KEY || "").trim();
const GROQ_VISION_MODELS = parseModelList(
  process.env.GROQ_VISION_MODELS || process.env.GROQ_VISION_MODEL,
  ["qwen/qwen3.8-27b"],
);
const GROQ_TEXT_MODELS = parseModelList(
  process.env.GROQ_TEXT_MODELS || process.env.GROQ_TEXT_MODEL,
  ["openai/gpt-oss-120b", "qwen/qwen3.8-27b"],
);
const GROQ_WHISPER_MODEL = (process.env.GROQ_WHISPER_MODEL || "whisper-large-v3-turbo").trim();
const GROQ_MAX_TOKENS = Number(process.env.GROQ_MAX_TOKENS || 3072);
const GROQ_TEXT_REASONING_EFFORT = (process.env.GROQ_TEXT_REASONING_EFFORT || "low").trim();
const OCR_TIMEOUT_MS = Number(process.env.OCR_TIMEOUT_MS || 15000);
const TEXT_TIMEOUT_MS = Number(process.env.TEXT_TIMEOUT_MS || 12000);

const NVIDIA_BASE_URL = (process.env.NVIDIA_BASE_URL || "https://integrate.api.nvidia.com/v1").replace(/\/+$/, "");
const NVIDIA_API_KEY = (process.env.NVIDIA_API_KEY || "").trim();
const NVIDIA_TEXT_MODELS = parseModelList(
  process.env.NVIDIA_TEXT_MODELS || process.env.NVIDIA_TEXT_MODEL,
  ["nvidia/nemotron-3.5-super-vl-120b-a12b", "nvidia/nemotron-3-ultra-550b-a55b"],
);
const NVIDIA_VISION_MODELS = parseModelList(
  process.env.NVIDIA_VISION_MODELS || process.env.NVIDIA_VISION_MODEL,
  ["nvidia/nemotron-3.5-super-vl-120b-a12b"],
);

const SAMBANOVA_BASE_URL = (process.env.SAMBANOVA_BASE_URL || "https://api.sambanova.ai/v1").replace(/\/+$/, "");
const SAMBANOVA_API_KEY = (process.env.SAMBANOVA_API_KEY || "").trim();
const SAMBANOVA_TEXT_MODELS = parseModelList(
  process.env.SAMBANOVA_TEXT_MODELS || process.env.SAMBANOVA_TEXT_MODEL,
  ["Meta-Llama-3.3-70B-Instruct"],
);

const GEMINI_API_KEY = (process.env.GEMINI_API_KEY || "").trim();
const GEMINI_TEXT_MODELS = parseModelList(
  process.env.GEMINI_TEXT_MODELS || process.env.GEMINI_TEXT_MODEL,
  ["gemini-3.5-flash-lite", "gemini-3.6-flash"],
);
const GEMINI_VISION_MODELS = parseModelList(
  process.env.GEMINI_VISION_MODELS || process.env.GEMINI_VISION_MODEL,
  ["gemini-3.5-flash-lite", "gemini-3.6-flash"],
);
// ── Supabase Auth + AI wallet ───────────────────────────────────────────────
// These defaults point at the Learnspace Supabase project; override with env vars.
const SUPABASE_URL = (process.env.SUPABASE_URL || "https://bcmpfokmuegoomcnpxis.supabase.co").replace(/\/+$/, "");
const SUPABASE_ANON_KEY = (process.env.SUPABASE_ANON_KEY || "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImJjbXBmb2ttdWVnb29tY25weGlzIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTQ4OTczNTIsImV4cCI6MjExMDQ3MzM1Mn0.wKvG5K90z3l7JY02u5AvAnx_SENfEjuBQk69pkU7HOA").trim();
const AI_REQUIRE_AUTH = String(process.env.AI_REQUIRE_AUTH ?? "1").trim() !== "0";
const AI_TEXT_CREDIT_COST = envPositiveInt("AI_TEXT_CREDIT_COST", 1);
const AI_AUDIO_CREDIT_COST = envPositiveInt("AI_AUDIO_CREDIT_COST", 1);

const COOLDOWN_429_MS = Number(process.env.COOLDOWN_429_MS || 60_000);
const COOLDOWN_5XX_MS = Number(process.env.COOLDOWN_5XX_MS || 60_000);
const COOLDOWN_UNAVAILABLE_MS = Number(process.env.COOLDOWN_UNAVAILABLE_MS || 600_000);
const providerCooldowns = new Map(); // providerName -> cooldownUntilMs

function parseRetryAfterMs(retryAfterHeader) {
  if (!retryAfterHeader) return null;
  const seconds = Number(retryAfterHeader);
  if (Number.isFinite(seconds) && seconds > 0) {
    return Math.min(Math.max(seconds * 1000, 5_000), 300_000);
  }
  const dateMs = Date.parse(retryAfterHeader);
  if (Number.isFinite(dateMs)) {
    const diff = dateMs - Date.now();
    if (diff > 0) return Math.min(Math.max(diff, 5_000), 300_000);
  }
  return null;
}

function setProviderCooldown(providerName, status, retryAfterHeader = null) {
  let durationMs = 0;
  if (status === 429) {
    durationMs = parseRetryAfterMs(retryAfterHeader) ?? COOLDOWN_429_MS;
  } else if (status === 402 || status === 404) {
    durationMs = COOLDOWN_UNAVAILABLE_MS;
  } else if (status >= 500 || status === 408) {
    durationMs = COOLDOWN_5XX_MS;
  }
  if (durationMs > 0) {
    providerCooldowns.set(providerName, Date.now() + durationMs);
  }
}

function getCooldownRemainingMs(providerName) {
  const until = providerCooldowns.get(providerName);
  if (!until) return 0;
  const remaining = until - Date.now();
  if (remaining <= 0) {
    providerCooldowns.delete(providerName);
    return 0;
  }
  return remaining;
}

function orderCandidatesByCooldown(candidates) {
  const ready = [];
  const cooling = [];
  for (const c of candidates) {
    const remaining = getCooldownRemainingMs(c.name);
    if (remaining === 0) {
      ready.push(c);
    } else {
      cooling.push({ candidate: c, remaining });
    }
  }
  if (ready.length > 0) return ready;
  cooling.sort((a, b) => a.remaining - b.remaining);
  return cooling.map((x) => x.candidate);
}

const RATE_LIMIT_WINDOW_MS = Number(process.env.RATE_LIMIT_WINDOW_MS || 60_000);
const RATE_LIMIT_MAX_REQUESTS = Number(process.env.RATE_LIMIT_MAX_REQUESTS || 60);
const RATE_LIMIT_MAX_CLIENTS = 2000;
const rateLimitBuckets = new Map(); // clientIp -> { count, windowStart }

function getClientIp(req) {
  const xff = req.headers["x-forwarded-for"];
  if (typeof xff === "string" && xff.trim()) {
    return xff.split(",")[0].trim();
  }
  return req.socket?.remoteAddress || "unknown";
}

function checkRateLimit(req) {
  if (RATE_LIMIT_MAX_REQUESTS <= 0 || RATE_LIMIT_WINDOW_MS <= 0) {
    return { allowed: true, retryAfterSec: 0 };
  }
  const now = Date.now();
  const ip = getClientIp(req);

  if (rateLimitBuckets.size >= RATE_LIMIT_MAX_CLIENTS) {
    for (const [k, bucket] of rateLimitBuckets.entries()) {
      if (now - bucket.windowStart >= RATE_LIMIT_WINDOW_MS) {
        rateLimitBuckets.delete(k);
      }
    }
    if (rateLimitBuckets.size >= RATE_LIMIT_MAX_CLIENTS) {
      const oldestKey = rateLimitBuckets.keys().next().value;
      if (oldestKey !== undefined) rateLimitBuckets.delete(oldestKey);
    }
  }

  let bucket = rateLimitBuckets.get(ip);
  if (!bucket || now - bucket.windowStart >= RATE_LIMIT_WINDOW_MS) {
    bucket = { count: 1, windowStart: now };
    rateLimitBuckets.set(ip, bucket);
    return { allowed: true, retryAfterSec: 0 };
  }

  bucket.count += 1;
  if (bucket.count > RATE_LIMIT_MAX_REQUESTS) {
    const retryAfterSec = Math.max(1, Math.ceil((bucket.windowStart + RATE_LIMIT_WINDOW_MS - now) / 1000));
    return { allowed: false, retryAfterSec };
  }
  return { allowed: true, retryAfterSec: 0 };
}

// SHA-256 LRU Cache for Vision OCR transcriptions
const OCR_CACHE_MAX_ENTRIES = 200;
const OCR_CACHE_TTL_MS = 6 * 60 * 60 * 1000; // 6 hours
const ocrCache = new Map(); // sha256 -> { text, expiresAt }

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Expose-Headers": "X-AI-Text-Provider, X-AI-Vision-Provider",
};

class UpstreamHttpError extends Error {
  constructor(status, rawBody, message) {
    super(message || `Upstream HTTP ${status}`);
    this.status = status;
    this.rawBody = rawBody;
  }
}

function getGroqReasoningEffort(model, isOcr) {
  if (isOcr) {
    if (/qwen/i.test(model)) return "none";
    if (/gpt-oss/i.test(model)) return "low";
    return null;
  }
  if (/gpt-oss/i.test(model)) {
    return GROQ_TEXT_REASONING_EFFORT || null;
  }
  if (/qwen/i.test(model)) {
    return GROQ_TEXT_REASONING_EFFORT || "none";
  }
  return null;
}

function stripThinkTags(text) {
  return String(text || "").replace(/<think>[\s\S]*?<\/think>/gi, "").trim();
}

async function fetchWithConnectTimeout(url, options, timeoutMs) {
  const controller = new AbortController();
  const timer = setTimeout(
    () => controller.abort(new Error(`Upstream connect timeout after ${timeoutMs}ms`)),
    timeoutMs,
  );
  try {
    const response = await fetch(url, { ...options, signal: controller.signal });
    clearTimeout(timer);
    return { response, clearTimer: () => clearTimeout(timer) };
  } catch (err) {
    clearTimeout(timer);
    throw err;
  }
}

function sendJson(res, status, obj, extraHeaders = {}) {
  res.writeHead(status, {
    ...CORS_HEADERS,
    ...extraHeaders,
    "Content-Type": "application/json; charset=utf-8",
  });
  res.end(JSON.stringify(obj));
}

function readJsonBody(req, maxBytes = 25 * 1024 * 1024) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let total = 0;
    req.on("data", (chunk) => {
      total += chunk.length;
      if (total > maxBytes) {
        reject(new Error("Payload too large"));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on("end", () => {
      try {
        const text = Buffer.concat(chunks).toString("utf8");
        resolve(JSON.parse(text));
      } catch {
        reject(new Error("Invalid JSON request body"));
      }
    });
    req.on("error", reject);
  });
}

// ── Supabase Auth + wallet helpers ─────────────────────────────────────────

class HttpApiError extends Error {
  constructor(status, code, message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

const authCache = new Map(); // sha256(access token) -> { userId, email, expiresAt }

function toCountOrNull(value) {
  if (value === null || value === undefined || value === "") return null;
  const n = Number(value);
  if (!Number.isFinite(n) || n < 0) return null;
  return Math.trunc(n);
}

function normalizeUsage(inputTokens, outputTokens, totalTokens) {
  const i = toCountOrNull(inputTokens);
  const o = toCountOrNull(outputTokens);
  const t = toCountOrNull(totalTokens);
  if (i === null && o === null && t === null) return null;
  return {
    inputTokens: i,
    outputTokens: o,
    totalTokens: t ?? ((i ?? 0) + (o ?? 0)),
  };
}

function normalizeOpenAiUsage(raw) {
  if (!raw || typeof raw !== "object") return null;
  return normalizeUsage(raw.prompt_tokens, raw.completion_tokens, raw.total_tokens);
}

function normalizeGeminiUsage(raw) {
  if (!raw || typeof raw !== "object") return null;
  return normalizeUsage(raw.promptTokenCount, raw.candidatesTokenCount, raw.totalTokenCount);
}

function sumNullableNumbers(values) {
  const nums = values.filter((v) => typeof v === "number" && Number.isFinite(v));
  if (nums.length === 0) return null;
  return nums.reduce((a, b) => a + b, 0);
}

function sumUsages(usages) {
  const arr = (usages || []).filter(Boolean);
  if (arr.length === 0) return null;
  const input = sumNullableNumbers(arr.map((u) => u.inputTokens));
  const output = sumNullableNumbers(arr.map((u) => u.outputTokens));
  let total = sumNullableNumbers(arr.map((u) => u.totalTokens));
  if (total === null && (input !== null || output !== null)) total = (input ?? 0) + (output ?? 0);
  return normalizeUsage(input, output, total);
}

function tokenCacheKey(token) {
  return crypto.createHash("sha256").update(token).digest("hex");
}

async function authenticateSupabaseRequest(req) {
  if (!AI_REQUIRE_AUTH) return null;
  const header = String(req.headers["authorization"] || "").trim();
  const token = header.replace(/^Bearer\s+/i, "").trim();
  if (!token || token === SUPABASE_ANON_KEY) {
    throw new HttpApiError(
      401,
      "login_required",
      "Login Learnspace diperlukan untuk memakai AI. Gratis 10 kredit untuk akun baru.",
    );
  }

  const cacheKey = tokenCacheKey(token);
  const cached = authCache.get(cacheKey);
  if (cached && cached.expiresAt > Date.now()) {
    return { userId: cached.userId, email: cached.email, token };
  }

  let response;
  try {
    response = await fetch(`${SUPABASE_URL}/auth/v1/user`, {
      method: "GET",
      headers: {
        apikey: SUPABASE_ANON_KEY,
        Authorization: `Bearer ${token}`,
      },
      signal: AbortSignal.timeout(8_000),
    });
  } catch (err) {
    console.warn(`[AUTH] verify network error: ${err instanceof Error ? err.message : String(err)}`);
    throw new HttpApiError(502, "auth_unavailable", "Tidak bisa memverifikasi sesi akun. Coba lagi.");
  }

  if (!response.ok) {
    throw new HttpApiError(
      401,
      "invalid_session",
      "Sesi akun tidak valid atau sudah kedaluwarsa. Silakan masuk lagi.",
    );
  }
  const user = await response.json();
  if (!user?.id) {
    throw new HttpApiError(401, "invalid_session", "Sesi akun tidak valid. Silakan masuk lagi.");
  }
  if (authCache.size > 1000) authCache.clear();
  authCache.set(cacheKey, {
    userId: user.id,
    email: typeof user.email === "string" ? user.email : null,
    expiresAt: Date.now() + 60_000,
  });
  return { userId: user.id, email: typeof user.email === "string" ? user.email : null, token };
}

async function supabaseRpc(name, payload, accessToken) {
  let response;
  try {
    response = await fetch(`${SUPABASE_URL}/rest/v1/rpc/${encodeURIComponent(name)}`, {
      method: "POST",
      headers: {
        apikey: SUPABASE_ANON_KEY,
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json; charset=utf-8",
      },
      body: JSON.stringify(payload),
      signal: AbortSignal.timeout(12_000),
    });
  } catch (err) {
    console.warn(`[WALLET] rpc=${name} network error: ${err instanceof Error ? err.message : String(err)}`);
    throw new HttpApiError(502, "wallet_unavailable", "Layanan kredit tidak bisa dihubungi. Coba lagi.");
  }

  const rawText = await response.text();
  let data = null;
  try {
    data = rawText ? JSON.parse(rawText) : null;
  } catch {
    // keep null; the message below still contains the raw response
  }
  if (response.ok) return data;

  const message = String(data?.message || data?.error_description || data?.hint || rawText || "");
  if (message.includes("insufficient_credits")) {
    throw new HttpApiError(
      402,
      "insufficient_credits",
      "Kredit AI kamu habis. Tunggu reset Senin 00:00 WIB atau top up kredit.",
    );
  }
  if (message.includes("not_authenticated")) {
    throw new HttpApiError(401, "login_required", "Login Learnspace diperlukan untuk memakai AI.");
  }
  if (message.includes("Could not find the function") || data?.code === "PGRST202") {
    console.error(`[WALLET] RPC ${name} not found. Jalankan migration ai_wallet_usage.`);
    throw new HttpApiError(500, "wallet_not_ready", "Wallet AI belum siap di server. Hubungi admin.");
  }
  console.warn(`[WALLET] rpc=${name} status=${response.status} msg=${message.slice(0, 240)}`);
  throw new HttpApiError(502, "wallet_error", "Gagal memproses kredit AI. Coba lagi.");
}

function sendHttpApiError(res, error) {
  if (error instanceof HttpApiError) {
    return sendJson(res, error.status, { error: { message: error.message, code: error.code } });
  }
  const msg = error instanceof Error ? error.message : "Terjadi kesalahan pada server.";
  return sendJson(res, 502, { error: { message: msg } });
}

function featureFromBody(body) {
  for (const key of ["feature", "task", "clientFeature"]) {
    const value = body?.[key];
    if (typeof value === "string" && value.trim()) return value.trim().slice(0, 80);
  }
  return "ai_text";
}

async function recordCompletedUsage({
  authUser,
  requestId,
  result,
  ocrUsage,
  startedAt,
}) {
  if (!authUser || !requestId) return;
  const textUsage = result?.usage || null;
  const totalUsage = sumUsages([ocrUsage?.usage, textUsage]);
  const providerUsage = {
    text: {
      provider: result?.provider || null,
      model: result?.model || null,
      raw: result?.rawUsage ?? null,
    },
    ocr: ocrUsage?.rawUsages || [],
  };
  try {
    await supabaseRpc(
      "complete_ai_usage",
      {
        p_request_id: requestId,
        p_provider: result?.provider || null,
        p_model: result?.model || null,
        p_input_tokens: totalUsage?.inputTokens ?? null,
        p_output_tokens: totalUsage?.outputTokens ?? null,
        p_total_tokens: totalUsage?.totalTokens ?? null,
        p_provider_usage: providerUsage,
        p_duration_ms: Math.max(0, Date.now() - startedAt),
      },
      authUser.token,
    );
  } catch (err) {
    console.warn(`[WALLET] complete failed req=${requestId}: ${err instanceof Error ? err.message : String(err)}`);
  }
}

async function refundReservation(authUser, requestId, reason) {
  if (!authUser || !requestId) return;
  try {
    await supabaseRpc(
      "refund_ai_credit",
      {
        p_request_id: requestId,
        p_reason: String(reason || "request failed").slice(0, 1000),
      },
      authUser.token,
    );
  } catch (err) {
    console.warn(`[WALLET] refund failed req=${requestId}: ${err instanceof Error ? err.message : String(err)}`);
  }
}

function hasImageParts(payload) {
  const contents = Array.isArray(payload?.contents) ? payload.contents : [];
  for (const item of contents) {
    const parts = Array.isArray(item?.parts) ? item.parts : [];
    for (const part of parts) {
      if (part?.inline_data || part?.inlineData) {
        return true;
      }
    }
  }
  return false;
}

function extractTextFromParts(parts) {
  if (!Array.isArray(parts)) return "";
  return parts
    .map((p) => (typeof p?.text === "string" ? p.text : ""))
    .filter(Boolean)
    .join("\n");
}

function getCachedOcr(hash) {
  const entry = ocrCache.get(hash);
  if (!entry) return null;
  if (Date.now() > entry.expiresAt) {
    ocrCache.delete(hash);
    return null;
  }
  ocrCache.delete(hash);
  ocrCache.set(hash, entry);
  return entry.text;
}

function setCachedOcr(hash, text) {
  if (ocrCache.has(hash)) {
    ocrCache.delete(hash);
  }
  while (ocrCache.size >= OCR_CACHE_MAX_ENTRIES) {
    const oldestKey = ocrCache.keys().next().value;
    if (oldestKey === undefined) break;
    ocrCache.delete(oldestKey);
  }
  ocrCache.set(hash, {
    text,
    expiresAt: Date.now() + OCR_CACHE_TTL_MS,
  });
}

const OCR_INSTRUCTION =
  "Transkripsikan seluruh isi gambar/tulisan tangan/dokumen ini secara faktual, lengkap, dan terstruktur tanpa menyelesaikan soal atau menambah komentar. " +
  "Tuliskan semua rumus matematika dalam LaTeX ($...$ atau $$...$$), pertahankan struktur tabel/jadwal, dan jelaskan diagram/grafik secara singkat jika ada.";

async function ocrImageWithOpenAiCompatible(baseUrl, apiKey, model, mime, base64Data, isGroq = false) {
  const reasoningEffort = isGroq ? getGroqReasoningEffort(model, true) : null;
  const buildBody = (withExtras) => {
    const reqBody = {
      model,
      stream: false,
      temperature: 0.0,
      max_tokens: isGroq ? 800 : 2048,
      messages: [
        { role: "system", content: OCR_INSTRUCTION },
        {
          role: "user",
          content: [
            {
              type: "image_url",
              image_url: { url: `data:${mime};base64,${base64Data}` },
            },
            {
              type: "text",
              text: "Baca dan transkripsikan seluruh konten pada gambar ini dengan akurat.",
            },
          ],
        },
      ],
    };
    if (withExtras && reasoningEffort) {
      reqBody.reasoning_effort = reasoningEffort;
    }
    return reqBody;
  };

  const url = `${baseUrl}/chat/completions`;
  let upstream = await fetch(url, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Authorization: `Bearer ${apiKey}`,
    },
    body: JSON.stringify(buildBody(true)),
    signal: AbortSignal.timeout(OCR_TIMEOUT_MS),
  });

  if (!upstream.ok && upstream.status === 400 && reasoningEffort) {
    upstream = await fetch(url, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${apiKey}`,
      },
      body: JSON.stringify(buildBody(false)),
      signal: AbortSignal.timeout(OCR_TIMEOUT_MS),
    });
  }

  if (!upstream.ok) {
    const errText = await upstream.text();
    let apiMsg = `Vision OCR HTTP ${upstream.status}`;
    try {
      const parsed = JSON.parse(errText);
      if (parsed?.error?.message) apiMsg = parsed.error.message;
    } catch {
      // keep fallback
    }
    throw new UpstreamHttpError(upstream.status, errText, apiMsg);
  }

  const root = await upstream.json();
  const msg0 = root?.choices?.[0]?.message;
  const rawContent = typeof msg0?.content === "string" ? msg0.content : "";
  const rawReasoning = typeof msg0?.reasoning_content === "string" ? msg0.reasoning_content : "";
  return {
    text: stripThinkTags(rawContent) || stripThinkTags(rawReasoning),
    usage: normalizeOpenAiUsage(root?.usage),
    rawUsage: root?.usage ?? null,
  };
}

async function ocrImageWithGemini(mime, base64Data, model) {
  const upstreamUrl = `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`;

  const buildOcrPayload = (withThinkingBudget) => ({
    system_instruction: {
      parts: [{ text: OCR_INSTRUCTION }],
    },
    contents: [
      {
        role: "user",
        parts: [
          {
            inline_data: {
              mime_type: mime,
              data: base64Data,
            },
          },
          {
            text: "Baca dan transkripsikan seluruh konten pada gambar ini dengan akurat.",
          },
        ],
      },
    ],
    generationConfig: {
      temperature: 0.0,
      maxOutputTokens: 2048,
      ...(withThinkingBudget ? { thinkingConfig: { thinkingBudget: 0 } } : {}),
    },
  });

  let upstream = await fetch(upstreamUrl, {
    method: "POST",
    headers: {
      "Content-Type": "application/json; charset=UTF-8",
      "x-goog-api-key": GEMINI_API_KEY,
    },
    body: JSON.stringify(buildOcrPayload(true)),
    signal: AbortSignal.timeout(OCR_TIMEOUT_MS),
  });

  if (!upstream.ok && upstream.status === 400) {
    upstream = await fetch(upstreamUrl, {
      method: "POST",
      headers: {
        "Content-Type": "application/json; charset=UTF-8",
        "x-goog-api-key": GEMINI_API_KEY,
      },
      body: JSON.stringify(buildOcrPayload(false)),
      signal: AbortSignal.timeout(OCR_TIMEOUT_MS),
    });
  }

  if (!upstream.ok) {
    const errText = await upstream.text();
    let apiMsg = `Gemini OCR HTTP ${upstream.status}`;
    try {
      const parsed = JSON.parse(errText);
      if (parsed?.error?.message) apiMsg = parsed.error.message;
    } catch {
      // keep fallback
    }
    throw new UpstreamHttpError(upstream.status, errText, apiMsg);
  }

  const root = await upstream.json();
  const partsArr = root?.candidates?.[0]?.content?.parts || [];
  const text = partsArr
    .filter((p) => !p?.thought && typeof p?.text === "string")
    .map((p) => p.text)
    .join("\n")
    .trim();
  return {
    text,
    usage: normalizeGeminiUsage(root?.usageMetadata),
    rawUsage: root?.usageMetadata ?? null,
  };
}

async function ocrImageCached(inlineData, requestedModel) {
  const mime = inlineData?.mime_type || inlineData?.mimeType || "image/jpeg";
  const base64Data = String(inlineData?.data || "").trim();
  if (!base64Data) return { text: "", provider: "none" };

  const hash = crypto.createHash("sha256").update(mime).update(":").update(base64Data).digest("hex");
  const cached = getCachedOcr(hash);
  if (cached !== null) {
    return { text: cached, provider: "ocr-cache", usage: null, rawUsage: null };
  }

  const providers = [];
  if (GEMINI_API_KEY) {
    for (const model of GEMINI_VISION_MODELS) {
      providers.push({
        name: `gemini:${model}`,
        run: () => ocrImageWithGemini(mime, base64Data, model),
      });
    }
  }
  if (GROQ_API_KEY) {
    for (const model of GROQ_VISION_MODELS) {
      providers.push({
        name: `groq:${model}`,
        run: () => ocrImageWithOpenAiCompatible(GROQ_BASE_URL, GROQ_API_KEY, model, mime, base64Data, true),
      });
    }
  }
  if (NVIDIA_API_KEY) {
    for (const model of NVIDIA_VISION_MODELS) {
      providers.push({
        name: `nvidia:${model}`,
        run: () => ocrImageWithOpenAiCompatible(NVIDIA_BASE_URL, NVIDIA_API_KEY, model, mime, base64Data, false),
      });
    }
  }

  if (providers.length === 0) {
    throw new UpstreamHttpError(
      503,
      JSON.stringify({ error: { message: "Belum ada provider Vision (GROQ_API_KEY / NVIDIA_API_KEY / GEMINI_API_KEY) yang diatur di server." } }),
      "No Vision provider configured",
    );
  }

function isOcrRefusal(text) {
  const trimmed = String(text || "").trim();
  if (!trimmed) return true;
  if (trimmed.length > 260) return false;
  return /^(i'?m sorry|sorry,?\s+i|i cannot|i can't|i am unable|as an ai|unable to assist|cannot help with that)/i.test(
    trimmed,
  );
}

  let lastErr = null;
  for (const p of orderCandidatesByCooldown(providers)) {
    try {
      const result = await p.run();
      const extracted = typeof result === "string" ? result : String(result?.text || "");
      if (extracted && !isOcrRefusal(extracted)) {
        setCachedOcr(hash, extracted);
        return {
          text: extracted,
          provider: p.name,
          usage: typeof result === "object" ? result?.usage ?? null : null,
          rawUsage: typeof result === "object" ? result?.rawUsage ?? null : null,
        };
      }
      console.warn(`[OCR] provider=${p.name} returned empty or refusal text: ${String(extracted || "").slice(0, 80)}`);
    } catch (err) {
      lastErr = err;
      const status = err instanceof UpstreamHttpError ? err.status : 502;
      setProviderCooldown(p.name, status);
      console.warn(`[OCR] provider=${p.name} failed status=${status}: ${err instanceof Error ? err.message : String(err)}`);
    }
  }

  if (lastErr) throw lastErr;
  return { text: "(Gambar kosong atau tidak terbaca)", provider: "none", usage: null, rawUsage: null };
}

async function rewritePayloadWithOcr(payload, requestedModel) {
  const contents = Array.isArray(payload?.contents) ? payload.contents : [];
  const usedProviders = new Set();
  const ocrUsages = [];
  const ocrRawUsages = [];

  const newContents = await Promise.all(
    contents.map(async (item) => {
      const parts = Array.isArray(item?.parts) ? item.parts : [];
      const newParts = await Promise.all(
        parts.map(async (part) => {
          const inline = part?.inline_data || part?.inlineData;
          if (inline?.data) {
            const ocrResult = await ocrImageCached(inline, requestedModel);
            const { text: ocrText, provider } = ocrResult;
            if (provider && provider !== "none") {
              usedProviders.add(provider);
            }
            if (provider && provider !== "none" && provider !== "ocr-cache") {
              if (ocrResult.usage) ocrUsages.push(ocrResult.usage);
              ocrRawUsages.push({ provider, usage: ocrResult.rawUsage ?? null });
            }
            return {
              text: `[Konten gambar/tulisan tangan yang terbaca]:\n${ocrText}`,
            };
          }
          return part;
        }),
      );
      return { ...item, parts: newParts };
    }),
  );

  return {
    payload: {
      ...payload,
      contents: newContents,
    },
    visionProvider: Array.from(usedProviders).join(","),
    ocrUsage: {
      usage: sumUsages(ocrUsages),
      rawUsages: ocrRawUsages,
    },
  };
}

function geminiToOpenAiMessages(payload, includeImages = false) {
  const messages = [];
  const sysText = extractTextFromParts(payload?.system_instruction?.parts);
  if (sysText.trim()) {
    messages.push({ role: "system", content: sysText.trim() });
  }

  const contents = Array.isArray(payload?.contents) ? payload.contents : [];
  for (const item of contents) {
    const role = item?.role === "model" ? "assistant" : "user";
    const parts = Array.isArray(item?.parts) ? item.parts : [];

    if (!includeImages) {
      const text = extractTextFromParts(parts).trim();
      if (text) messages.push({ role, content: text });
      continue;
    }

    const contentParts = [];
    for (const part of parts) {
      if (typeof part?.text === "string" && part.text.trim()) {
        contentParts.push({ type: "text", text: part.text });
      }
      const inline = part?.inline_data || part?.inlineData;
      if (inline?.data) {
        const mime = inline.mime_type || inline.mimeType || "image/jpeg";
        contentParts.push({
          type: "image_url",
          image_url: { url: `data:${mime};base64,${inline.data}` },
        });
      }
    }
    if (contentParts.length === 1 && contentParts[0].type === "text") {
      messages.push({ role, content: contentParts[0].text });
    } else if (contentParts.length > 0) {
      messages.push({ role, content: contentParts });
    }
  }

  return messages;
}

async function tryOpenAiCompatible({
  res,
  baseUrl,
  apiKey,
  model,
  stream,
  payload,
  allowThinkingFlag = false,
  isGroq = false,
  providerName = "",
  visionProvider = "",
}) {
  const genConfig = payload?.generationConfig || {};
  const messages = geminiToOpenAiMessages(payload, false);
  const wantJson = genConfig.responseMimeType === "application/json";
  const requestedMax = typeof genConfig.maxOutputTokens === "number" ? genConfig.maxOutputTokens : 4096;
  const maxTokens = isGroq ? Math.min(requestedMax, GROQ_MAX_TOKENS) : requestedMax;
  const reasoningEffort = isGroq ? getGroqReasoningEffort(model, false) : null;
  const hasExtras = allowThinkingFlag || wantJson || Boolean(reasoningEffort) || stream;

  const extraHeaders = {
    ...(providerName ? { "X-AI-Text-Provider": providerName } : {}),
    ...(visionProvider ? { "X-AI-Vision-Provider": visionProvider } : {}),
  };

  const buildBody = (withExtras) => {
    const reqBody = {
      model,
      messages,
      stream: Boolean(stream),
      temperature: typeof genConfig.temperature === "number" ? genConfig.temperature : 0.2,
      max_tokens: maxTokens,
    };
    if (withExtras) {
      if (allowThinkingFlag) {
        reqBody.enable_thinking = false;
      }
      if (reasoningEffort) {
        reqBody.reasoning_effort = reasoningEffort;
      }
      if (wantJson) {
        reqBody.response_format = { type: "json_object" };
      }
      if (stream) {
        reqBody.stream_options = { include_usage: true };
      }
    }
    return reqBody;
  };

  const url = `${baseUrl}/chat/completions`;
  const headers = {
    "Content-Type": "application/json",
    Authorization: `Bearer ${apiKey}`,
  };

  let upstream;
  if (stream) {
    ({ response: upstream } = await fetchWithConnectTimeout(
      url,
      { method: "POST", headers, body: JSON.stringify(buildBody(true)) },
      TEXT_TIMEOUT_MS,
    ));
    if (!upstream.ok && upstream.status === 400 && hasExtras) {
      ({ response: upstream } = await fetchWithConnectTimeout(
        url,
        { method: "POST", headers, body: JSON.stringify(buildBody(false)) },
        TEXT_TIMEOUT_MS,
      ));
    }
  } else {
    upstream = await fetch(url, {
      method: "POST",
      headers,
      body: JSON.stringify(buildBody(true)),
      signal: AbortSignal.timeout(TEXT_TIMEOUT_MS),
    });
    if (!upstream.ok && upstream.status === 400 && hasExtras) {
      upstream = await fetch(url, {
        method: "POST",
        headers,
        body: JSON.stringify(buildBody(false)),
        signal: AbortSignal.timeout(TEXT_TIMEOUT_MS),
      });
    }
  }

  if (!upstream.ok) {
    const errText = await upstream.text();
    return {
      ok: false,
      status: upstream.status,
      retryAfter: upstream.headers.get("retry-after"),
      errText: errText || JSON.stringify({ error: { message: `Upstream HTTP ${upstream.status}` } }),
    };
  }

  if (stream) {
    const reader = upstream.body?.getReader();
    if (!reader) {
      return {
        ok: false,
        status: 502,
        errText: JSON.stringify({ error: { message: "Upstream stream body unavailable" } }),
      };
    }

    const decoder = new TextDecoder();
    let buffer = "";
    let headersSent = false;
    let sentDone = false;
    let streamUsage = null;
    let streamRawUsage = null;

    const ensureStreamHeaders = () => {
      if (!headersSent) {
        res.writeHead(200, {
          ...CORS_HEADERS,
          ...extraHeaders,
          "Content-Type": "text/event-stream; charset=utf-8",
          "Cache-Control": "no-cache",
          "X-Accel-Buffering": "no",
          Connection: "keep-alive",
        });
        headersSent = true;
      }
    };

    try {
      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true });

        const lines = buffer.split("\n");
        buffer = lines.pop() ?? "";

        for (const rawLine of lines) {
          const line = rawLine.trim();
          if (!line.startsWith("data:")) continue;
          const dataStr = line.slice(5).trim();
          if (!dataStr) continue;
          if (dataStr === "[DONE]") {
            if (headersSent && !sentDone) {
              res.write("data: [DONE]\n\n");
              sentDone = true;
            }
            continue;
          }
          try {
            const parsed = JSON.parse(dataStr);
            if (parsed?.usage && typeof parsed.usage === "object") {
              streamRawUsage = parsed.usage;
              streamUsage = normalizeOpenAiUsage(parsed.usage);
            }
            const delta = parsed?.choices?.[0]?.delta;
            const textPiece = typeof delta?.content === "string" ? delta.content : "";
            if (textPiece) {
              ensureStreamHeaders();
              const geminiChunk = {
                candidates: [
                  {
                    content: {
                      parts: [{ text: textPiece }],
                      role: "model",
                    },
                  },
                ],
              };
              res.write(`data: ${JSON.stringify(geminiChunk)}\n\n`);
            }
          } catch {
            // Ignore partial SSE chunk
          }
        }
      }
    } catch (err) {
      if (headersSent) {
        if (!sentDone) {
          res.write("data: [DONE]\n\n");
        }
        res.end();
        return { ok: true, provider: providerName, model, usage: streamUsage, rawUsage: streamRawUsage };
      }
      throw err;
    }

    if (!headersSent) {
      return {
        ok: false,
        status: 502,
        errText: JSON.stringify({ error: { message: "Upstream stream returned empty content" } }),
      };
    }

    if (!sentDone) {
      res.write("data: [DONE]\n\n");
    }
    res.end();
    return { ok: true, provider: providerName, model, usage: streamUsage, rawUsage: streamRawUsage };
  }

  const upstreamJson = await upstream.json();
  const choice0 = upstreamJson?.choices?.[0];
  const rawContent = typeof choice0?.message?.content === "string" ? choice0.message.content : "";
  const rawReasoning = typeof choice0?.message?.reasoning_content === "string" ? choice0.message.reasoning_content : "";
  const contentText = stripThinkTags(rawContent) || stripThinkTags(rawReasoning);
  if (!contentText) {
    return {
      ok: false,
      status: 502,
      errText: JSON.stringify({ error: { message: "Upstream returned empty content" } }),
    };
  }
  const geminiResponse = {
    candidates: [
      {
        content: {
          parts: [{ text: contentText }],
          role: "model",
        },
        finishReason: "STOP",
      },
    ],
  };
  sendJson(res, 200, geminiResponse, extraHeaders);
  return {
    ok: true,
    provider: providerName,
    model,
    usage: normalizeOpenAiUsage(upstreamJson?.usage),
    rawUsage: upstreamJson?.usage ?? null,
  };
}

async function tryGeminiText({ res, model, stream, payload, providerName = "", visionProvider = "" }) {
  const action = stream ? "streamGenerateContent?alt=sse" : "generateContent";
  const upstreamUrl = `https://generativelanguage.googleapis.com/v1beta/models/${model}:${action}`;
  const headers = {
    "Content-Type": "application/json; charset=UTF-8",
    "x-goog-api-key": GEMINI_API_KEY,
    ...(stream ? { Accept: "text/event-stream" } : {}),
  };

  const extraHeaders = {
    ...(providerName ? { "X-AI-Text-Provider": providerName } : {}),
    ...(visionProvider ? { "X-AI-Vision-Provider": visionProvider } : {}),
  };

  let upstream;
  if (stream) {
    ({ response: upstream } = await fetchWithConnectTimeout(
      upstreamUrl,
      { method: "POST", headers, body: JSON.stringify(payload) },
      TEXT_TIMEOUT_MS,
    ));
  } else {
    upstream = await fetch(upstreamUrl, {
      method: "POST",
      headers,
      body: JSON.stringify(payload),
      signal: AbortSignal.timeout(TEXT_TIMEOUT_MS),
    });
  }

  if (!upstream.ok) {
    const errText = await upstream.text();
    return {
      ok: false,
      status: upstream.status,
      retryAfter: upstream.headers.get("retry-after"),
      errText: errText || JSON.stringify({ error: { message: `Gemini HTTP ${upstream.status}` } }),
    };
  }

  if (stream) {
    const reader = upstream.body?.getReader();
    if (!reader) {
      return {
        ok: false,
        status: 502,
        errText: JSON.stringify({ error: { message: "Empty Gemini stream body" } }),
      };
    }
    res.writeHead(200, {
      ...CORS_HEADERS,
      ...extraHeaders,
      "Content-Type": "text/event-stream; charset=utf-8",
      "Cache-Control": "no-cache",
      Connection: "keep-alive",
    });
    const decoder = new TextDecoder();
    let sseBuffer = "";
    let streamUsage = null;
    let streamRawUsage = null;
    const inspectSseLine = (rawLine) => {
      const line = String(rawLine || "").trim();
      if (!line.startsWith("data:")) return;
      const dataStr = line.slice(5).trim();
      if (!dataStr || dataStr === "[DONE]") return;
      try {
        const parsed = JSON.parse(dataStr);
        if (parsed?.usageMetadata && typeof parsed.usageMetadata === "object") {
          streamRawUsage = parsed.usageMetadata;
          streamUsage = normalizeGeminiUsage(parsed.usageMetadata);
        }
      } catch {
        // Ignore partial/non-JSON SSE frames
      }
    };
    try {
      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        if (value) {
          const textChunk = decoder.decode(value, { stream: true });
          res.write(textChunk);
          sseBuffer += textChunk;
          const lines = sseBuffer.split("\n");
          sseBuffer = lines.pop() ?? "";
          for (const line of lines) inspectSseLine(line);
        }
      }
      if (sseBuffer.trim()) inspectSseLine(sseBuffer);
    } finally {
      reader.releaseLock();
      res.end();
    }
    return { ok: true, provider: providerName, model, usage: streamUsage, rawUsage: streamRawUsage };
  }

  const rawText = await upstream.text();
  let parsedRoot = null;
  try {
    parsedRoot = JSON.parse(rawText);
  } catch {
    // keep raw text as-is
  }
  const geminiRawUsage = parsedRoot?.usageMetadata ?? null;
  res.writeHead(200, {
    ...CORS_HEADERS,
    ...extraHeaders,
    "Content-Type": upstream.headers.get("Content-Type") || "application/json; charset=utf-8",
  });
  res.end(rawText);
  return {
    ok: true,
    provider: providerName,
    model,
    usage: normalizeGeminiUsage(geminiRawUsage),
    rawUsage: geminiRawUsage,
  };
}

function buildTextCandidates() {
  const candidates = [];
  if (GROQ_API_KEY) {
    for (const model of GROQ_TEXT_MODELS) {
      candidates.push({
        name: `groq:${model}`,
        kind: "openai",
        baseUrl: GROQ_BASE_URL,
        apiKey: GROQ_API_KEY,
        model,
        allowThinkingFlag: false,
        isGroq: true,
      });
    }
  }
  if (NVIDIA_API_KEY) {
    for (const model of NVIDIA_TEXT_MODELS) {
      candidates.push({
        name: `nvidia:${model}`,
        kind: "openai",
        baseUrl: NVIDIA_BASE_URL,
        apiKey: NVIDIA_API_KEY,
        model,
        allowThinkingFlag: false,
        isGroq: false,
      });
    }
  }
  if (SAMBANOVA_API_KEY) {
    for (const model of SAMBANOVA_TEXT_MODELS) {
      candidates.push({
        name: `sambanova:${model}`,
        kind: "openai",
        baseUrl: SAMBANOVA_BASE_URL,
        apiKey: SAMBANOVA_API_KEY,
        model,
        allowThinkingFlag: false,
        isGroq: false,
      });
    }
  }
  if (GEMINI_API_KEY) {
    for (const model of GEMINI_TEXT_MODELS) {
      candidates.push({
        name: `gemini:${model}`,
        kind: "gemini",
        model,
      });
    }
  }
  return candidates;
}

async function handleTextWithFallback({ res, stream, payload, visionProvider = "", startedAt = Date.now() }) {
  const candidates = buildTextCandidates();

  if (candidates.length === 0) {
    sendJson(res, 500, {
      error: { message: "No AI text provider configured (GROQ_API_KEY, SAMBANOVA_API_KEY, or GEMINI_API_KEY)." },
    });
    return { ok: false, status: 500, errText: "No AI text provider configured." };
  }

  let lastFailure = null;
  for (const cfg of orderCandidatesByCooldown(candidates)) {
    try {
      const result =
        cfg.kind === "gemini"
          ? await tryGeminiText({
              res,
              model: cfg.model,
              stream,
              payload,
              providerName: cfg.name,
              visionProvider,
            })
          : await tryOpenAiCompatible({
              res,
              baseUrl: cfg.baseUrl,
              apiKey: cfg.apiKey,
              model: cfg.model,
              stream,
              payload,
              allowThinkingFlag: cfg.allowThinkingFlag,
              isGroq: cfg.isGroq,
              providerName: cfg.name,
              visionProvider,
            });
      if (result.ok) {
        console.log(
          `[AI] ok stream=${stream} text=${cfg.name} vision=${visionProvider || "none"} ms=${Date.now() - startedAt}`,
        );
        return result;
      }
      lastFailure = result;
      setProviderCooldown(cfg.name, result.status, result.retryAfter);
      console.warn(
        `[AI] provider=${cfg.name} failed status=${result.status} msg=${String(result.errText || "").slice(0, 200)}`,
      );
    } catch (err) {
      const msg = err instanceof Error ? err.message : "Upstream request failed";
      setProviderCooldown(cfg.name, 502);
      lastFailure = {
        status: 502,
        errText: JSON.stringify({ error: { message: msg } }),
      };
      console.warn(`[AI] provider=${cfg.name} failed status=502 msg=${msg.slice(0, 200)}`);
    }
  }

  res.writeHead(lastFailure?.status || 502, {
    ...CORS_HEADERS,
    "Content-Type": "application/json; charset=utf-8",
  });
  res.end(lastFailure?.errText || JSON.stringify({ error: { message: "All AI providers failed." } }));
  return lastFailure || { ok: false, status: 502, errText: "All AI providers failed." };
}

const server = http.createServer(async (req, res) => {
  if (req.method === "OPTIONS") {
    res.writeHead(204, CORS_HEADERS);
    res.end();
    return;
  }

  const reqPath = (req.url || "/").split("?")[0];

  if (req.method === "GET" && reqPath === "/health") {
    const textChain = buildTextCandidates().map((c) => c.name);
    const visionChain = [];
    if (GEMINI_API_KEY) {
      for (const model of GEMINI_VISION_MODELS) visionChain.push(`gemini:${model}`);
    }
    if (GROQ_API_KEY) {
      for (const model of GROQ_VISION_MODELS) visionChain.push(`groq:${model}`);
    }
    if (NVIDIA_API_KEY) {
      for (const model of NVIDIA_VISION_MODELS) visionChain.push(`nvidia:${model}`);
    }

    const activeCooldowns = {};
    for (const name of [...textChain, ...visionChain]) {
      const remMs = getCooldownRemainingMs(name);
      if (remMs > 0) activeCooldowns[name] = Math.ceil(remMs / 1000);
    }

    return sendJson(res, 200, {
      status: "ok",
      textMode: textChain.length > 0 ? textChain.join(" -> ") : "unconfigured",
      visionMode: visionChain.length > 0 ? `ocr-cached(${visionChain.join(" -> ")})` : "unconfigured",
      ocrCacheSize: ocrCache.size,
      cooldownsSec: activeCooldowns,
    });
  }

  if (req.method === "POST" && reqPath === "/v1/audio/transcriptions") {
    const rateLimit = checkRateLimit(req);
    if (!rateLimit.allowed) {
      return sendJson(
        res,
        429,
        { error: { message: "Too many AI requests. Please slow down and try again shortly." } },
        { "Retry-After": String(rateLimit.retryAfterSec) },
      );
    }
    if (!GROQ_API_KEY) {
      return sendJson(res, 503, { error: { message: "Groq API key not configured for audio transcription." } });
    }
    let authUser;
    try {
      authUser = await authenticateSupabaseRequest(req);
    } catch (err) {
      return sendHttpApiError(res, err);
    }
    let body;
    try {
      body = await readJsonBody(req);
    } catch (err) {
      return sendJson(res, 400, { error: { message: err.message } });
    }
    const audioBase64 = String(body?.audioBase64 || "").trim();
    if (!audioBase64) {
      return sendJson(res, 400, { error: { message: "Missing audioBase64." } });
    }
    const mimeType = String(body?.mimeType || "audio/mp4").trim();
    const fileName = String(body?.fileName || "lecture.m4a").trim();
    const language = String(body?.language || "").trim();
    const startedAt = Date.now();

    let requestId = null;
    if (authUser) {
      requestId = crypto.randomUUID();
      try {
        await supabaseRpc(
          "reserve_ai_credit",
          {
            p_request_id: requestId,
            p_endpoint: "audio",
            p_feature: "audio_transcription",
            p_credits: AI_AUDIO_CREDIT_COST,
          },
          authUser.token,
        );
      } catch (err) {
        return sendHttpApiError(res, err);
      }
    }

    try {
      const audioBuf = Buffer.from(audioBase64, "base64");
      const form = new FormData();
      form.append("file", new Blob([audioBuf], { type: mimeType }), fileName);
      form.append("model", GROQ_WHISPER_MODEL);
      form.append("response_format", "verbose_json");
      if (language) {
        form.append("language", language);
      }
      const upstream = await fetch(`${GROQ_BASE_URL}/audio/transcriptions`, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${GROQ_API_KEY}`,
        },
        body: form,
        signal: AbortSignal.timeout(120_000),
      });
      const rawText = await upstream.text();
      if (!upstream.ok) {
        await refundReservation(authUser, requestId, `audio upstream HTTP ${upstream.status}`);
        return sendJson(res, upstream.status, { error: { message: rawText || "Groq Whisper error" } });
      }
      const parsed = JSON.parse(rawText);
      const segments = Array.isArray(parsed?.segments)
        ? parsed.segments.map((s) => ({
            startMs: Math.round(Number(s?.start || 0) * 1000),
            endMs: Math.round(Number(s?.end || 0) * 1000),
            text: String(s?.text || "").trim(),
          })).filter((s) => s.text.length > 0)
        : [];

      if (authUser && requestId) {
        try {
          await supabaseRpc(
            "complete_ai_usage",
            {
              p_request_id: requestId,
              p_provider: `groq:${GROQ_WHISPER_MODEL}`,
              p_model: GROQ_WHISPER_MODEL,
              p_input_tokens: null,
              p_output_tokens: null,
              p_total_tokens: null,
              p_provider_usage: {
                audio_seconds: Number.isFinite(Number(parsed?.duration)) ? Number(parsed.duration) : null,
                language: String(parsed?.language || language || ""),
                segment_count: segments.length,
              },
              p_duration_ms: Math.max(0, Date.now() - startedAt),
            },
            authUser.token,
          );
        } catch (err) {
          console.warn(`[WALLET] complete audio failed req=${requestId}: ${err instanceof Error ? err.message : String(err)}`);
        }
      }

      return sendJson(res, 200, {
        text: String(parsed?.text || "").trim(),
        language: String(parsed?.language || language || ""),
        durationMs: Math.round(Number(parsed?.duration || 0) * 1000),
        segments,
      });
    } catch (err) {
      await refundReservation(authUser, requestId, `audio_error: ${err instanceof Error ? err.message : String(err)}`);
      const msg = err instanceof Error ? err.message : "Audio transcription failed.";
      return sendJson(res, 502, { error: { message: msg } });
    }
  }

  if (req.method !== "POST" || (reqPath !== "/v1/ai" && reqPath !== "/")) {
    return sendJson(res, 404, { error: { message: "Not found." } });
  }

  const rateLimit = checkRateLimit(req);
  if (!rateLimit.allowed) {
    return sendJson(
      res,
      429,
      { error: { message: "Too many AI requests. Please slow down and try again shortly." } },
      { "Retry-After": String(rateLimit.retryAfterSec) },
    );
  }

  let authUser;
  try {
    authUser = await authenticateSupabaseRequest(req);
  } catch (err) {
    return sendHttpApiError(res, err);
  }

  let body;
  try {
    body = await readJsonBody(req);
  } catch (err) {
    return sendJson(res, 400, { error: { message: err.message } });
  }

  const requestedModel = typeof body?.model === "string" ? body.model.trim() : "gemini-3.5-flash-lite";
  const isStream = body?.stream === true;
  const payload = body?.payload;

  if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
    return sendJson(res, 400, { error: { message: "Missing or invalid 'payload' object." } });
  }

  const startedAt = Date.now();
  const feature = featureFromBody(body);
  let requestId = null;
  if (authUser) {
    requestId = crypto.randomUUID();
    try {
      await supabaseRpc(
        "reserve_ai_credit",
        {
          p_request_id: requestId,
          p_endpoint: "text",
          p_feature: feature,
          p_credits: AI_TEXT_CREDIT_COST,
        },
        authUser.token,
      );
    } catch (err) {
      return sendHttpApiError(res, err);
    }
  }

  try {
    let finalPayload = payload;
    let visionProvider = "";
    let ocrUsage = null;
    if (hasImageParts(payload)) {
      const rewritten = await rewritePayloadWithOcr(payload, requestedModel);
      finalPayload = rewritten.payload;
      visionProvider = rewritten.visionProvider;
      ocrUsage = rewritten.ocrUsage;
    }

    const result = await handleTextWithFallback({
      res,
      stream: isStream,
      payload: finalPayload,
      visionProvider,
      startedAt,
    });
    if (result?.ok) {
      await recordCompletedUsage({ authUser, requestId, result, ocrUsage, startedAt });
    } else {
      await refundReservation(
        authUser,
        requestId,
        `provider_failed: ${String(result?.errText || result?.status || "unknown").slice(0, 300)}`,
      );
    }
    return;
  } catch (err) {
    await refundReservation(
      authUser,
      requestId,
      `proxy_error: ${err instanceof Error ? err.message : String(err)}`,
    );
    if (err instanceof UpstreamHttpError) {
      res.writeHead(err.status, {
        ...CORS_HEADERS,
        "Content-Type": "application/json; charset=utf-8",
      });
      res.end(err.rawBody || JSON.stringify({ error: { message: err.message } }));
      return;
    }
    const msg = err instanceof Error ? err.message : "Proxy internal error.";
    return sendJson(res, 502, { error: { message: msg } });
  }
});

server.listen(PORT, HOST, () => {
  console.log(`Learnspace AI Proxy listening on http://${HOST}:${PORT}`);
});
