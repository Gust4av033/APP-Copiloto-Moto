const GEOAPIFY_AUTOCOMPLETE_URL = "https://api.geoapify.com/v1/geocode/autocomplete";
const SAN_SALVADOR_PROXIMITY_BIAS = "proximity:-89.2182,13.6929";
const PROVIDER_ID = "geoapify_worker";
const ATTRIBUTION = "Powered by Geoapify · © OpenStreetMap contributors";
const MIN_QUERY_LENGTH = 3;
const MAX_QUERY_LENGTH = 160;
const DEFAULT_MAX_RESULTS = 8;
const DEFAULT_CACHE_TTL_SECONDS = 21600;
const DEFAULT_TIMEOUT_MS = 8000;
const DEFAULT_RATE_LIMIT_MAX = 30;
const DEFAULT_RATE_LIMIT_WINDOW_SECONDS = 60;
const DEFAULT_DAILY_GEOAPIFY_CALL_BUDGET = 2700;
const MAX_DAILY_GEOAPIFY_CALL_BUDGET = 3000;
const MAX_RATE_LIMIT_KEYS = 2048;

const rateLimitStore = new Map();

/**
 * Validates that a search query matches APP Copiloto Moto's bounds before hitting upstream.
 */
export function validateQuery(raw) {
  if (typeof raw !== "string") return null;
  const trimmed = raw.trim();
  if (trimmed.length < MIN_QUERY_LENGTH || trimmed.length > MAX_QUERY_LENGTH) return null;
  if (/[\p{Cc}]/u.test(trimmed)) return null;
  if (!/[\p{L}\p{N}]/u.test(trimmed)) return null;
  return trimmed;
}

function parseBoundedInt(raw, fallback, min, max) {
  const parsed = Number.parseInt(String(raw ?? ""), 10);
  if (!Number.isFinite(parsed)) return fallback;
  return Math.min(max, Math.max(min, parsed));
}

function jsonResponse(payload, status, extraHeaders = {}) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "X-Place-Search-Provider": PROVIDER_ID,
      "X-Place-Search-Attribution": ATTRIBUTION,
      "X-Content-Type-Options": "nosniff",
      "Cache-Control": status === 200 ? extraHeaders["Cache-Control"] ?? "no-store" : "no-store",
      ...extraHeaders,
    },
  });
}

function errorResponse(code, status, extraHeaders = {}) {
  return jsonResponse({ error: code }, status, { ...extraHeaders, "Cache-Control": "no-store" });
}

function checkRateLimit(clientKey, maxRequests, windowMs, nowMs) {
  if (rateLimitStore.size >= MAX_RATE_LIMIT_KEYS && !rateLimitStore.has(clientKey)) {
    const oldestKey = rateLimitStore.keys().next().value;
    if (oldestKey !== undefined) rateLimitStore.delete(oldestKey);
  }
  const cutoff = nowMs - windowMs;
  const existing = rateLimitStore.get(clientKey) || [];
  const recent = existing.filter((ts) => ts > cutoff);
  if (recent.length >= maxRequests) {
    const retryAfterSec = Math.max(1, Math.ceil((recent[0] + windowMs - nowMs) / 1000));
    rateLimitStore.set(clientKey, recent);
    return { allowed: false, retryAfterSec };
  }
  recent.push(nowMs);
  rateLimitStore.set(clientKey, recent);
  return { allowed: true, retryAfterSec: 0 };
}

async function consumeSharedDailyBudget(env) {
  const namespace = env.GEOAPIFY_DAILY_BUDGET;
  if (!namespace) throw new Error("daily_budget_binding_missing");

  const id = namespace.idFromName("geoapify-daily-budget");
  const stub = namespace.get(id);
  const response = await stub.fetch(new Request("https://budget.internal/consume", { method: "POST" }));
  if (response.status === 429) {
    return {
      allowed: false,
      retryAfterSec: Number.parseInt(response.headers.get("Retry-After") || "1", 10) || 1,
    };
  }
  if (!response.ok) throw new Error("daily_budget_unavailable");
  const decision = await response.json();
  if (decision?.allowed !== true) throw new Error("daily_budget_invalid_response");
  return decision;
}

export class GeoapifyDailyBudget {
  constructor(state, env) {
    this.state = state;
    this.env = env;
    state.storage.sql.exec(
      "CREATE TABLE IF NOT EXISTS daily_budget (id INTEGER PRIMARY KEY CHECK (id = 1), utc_day TEXT NOT NULL, used INTEGER NOT NULL)"
    );
  }

  async fetch(request) {
    const url = new URL(request.url);
    if (request.method !== "POST" || url.pathname !== "/consume") {
      return errorResponse("not_found", 404);
    }

    const dailyLimit = parseBoundedInt(
      this.env.DAILY_GEOAPIFY_CALL_BUDGET,
      DEFAULT_DAILY_GEOAPIFY_CALL_BUDGET,
      1,
      MAX_DAILY_GEOAPIFY_CALL_BUDGET
    );
    const now = new Date();
    const utcDay = now.toISOString().slice(0, 10);
    const row = this.state.storage.sql.exec(
      "SELECT utc_day, used FROM daily_budget WHERE id = 1"
    ).toArray()[0];
    const used = row?.utc_day === utcDay ? Number(row.used) : 0;
    if (used >= dailyLimit) {
      const nextUtcDay = Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate() + 1);
      const retryAfterSec = Math.max(1, Math.ceil((nextUtcDay - now.getTime()) / 1000));
      return errorResponse("daily_budget_exhausted", 429, {
        "Retry-After": String(retryAfterSec),
        "X-Place-Search-Error": "daily_budget_exhausted",
      });
    }

    this.state.storage.sql.exec(
      "INSERT INTO daily_budget (id, utc_day, used) VALUES (1, ?, ?) ON CONFLICT(id) DO UPDATE SET utc_day = excluded.utc_day, used = excluded.used",
      utcDay,
      used + 1
    );
    return jsonResponse({ allowed: true }, 200);
  }
}

export function resetRateLimitForTests() {
  rateLimitStore.clear();
}

/**
 * Maps Geoapify format=json results into the Nominatim jsonv2 array shape expected by Android.
 * Throws if upstream returned entries with malformed coordinates/names instead of faking empty.
 */
export function mapGeoapifyResults(payload, maxResults = DEFAULT_MAX_RESULTS) {
  if (!payload || typeof payload !== "object" || !Array.isArray(payload.results)) {
    throw new Error("invalid_upstream_response");
  }
  const rawList = payload.results;
  if (rawList.length === 0) return [];

  const mapped = [];
  for (const item of rawList) {
    if (!item || typeof item !== "object") continue;
    const lat = Number(item.lat);
    const lon = Number(item.lon);
    if (!Number.isFinite(lat) || lat < -90 || lat > 90) continue;
    if (!Number.isFinite(lon) || lon < -180 || lon > 180) continue;

    const fallbackDisplay = [item.address_line1, item.address_line2]
      .filter((v) => typeof v === "string" && v.trim().length > 0)
      .join(", ");
    const displayName = String(item.formatted || fallbackDisplay || "").trim();
    if (!displayName) continue;

    const name = String(item.name || item.address_line1 || displayName.split(",")[0] || "").trim();
    if (!name) continue;

    const countryCode = typeof item.country_code === "string"
      ? item.country_code.trim().toLowerCase()
      : "";

    mapped.push({
      name,
      display_name: displayName,
      lat: String(lat),
      lon: String(lon),
      address: {
        country_code: countryCode,
      },
    });
    if (mapped.length >= maxResults) break;
  }

  if (mapped.length === 0) {
    throw new Error("invalid_upstream_response");
  }
  return mapped;
}

function buildCacheRequest(countryCode, maxResults, normalizedQuery) {
  const keyUrl = new URL("https://place-search.internal/v1/search");
  keyUrl.searchParams.set("country", countryCode);
  keyUrl.searchParams.set("limit", String(maxResults));
  keyUrl.searchParams.set("q", normalizedQuery);
  return new Request(keyUrl.toString(), { method: "GET" });
}

export async function handleRequest(request, env = {}, ctx = {}, deps = {}) {
  const url = new URL(request.url);
  if (request.method !== "GET") {
    return errorResponse("method_not_allowed", 405, { Allow: "GET" });
  }
  if (url.pathname !== "/search") {
    return errorResponse("not_found", 404);
  }

  const query = validateQuery(url.searchParams.get("q"));
  if (!query) {
    return errorResponse("invalid_query", 400);
  }

  const apiKey = typeof env.GEOAPIFY_API_KEY === "string" ? env.GEOAPIFY_API_KEY.trim() : "";
  if (!apiKey) {
    return errorResponse("missing_api_key", 500);
  }

  const maxResults = parseBoundedInt(env.MAX_RESULTS, DEFAULT_MAX_RESULTS, 1, 8);
  const cacheTtlSeconds = parseBoundedInt(env.CACHE_TTL_SECONDS, DEFAULT_CACHE_TTL_SECONDS, 60, 86400);
  const timeoutMs = parseBoundedInt(env.UPSTREAM_TIMEOUT_MS, DEFAULT_TIMEOUT_MS, 1000, 15000);
  const rateLimitMax = parseBoundedInt(env.RATE_LIMIT_MAX_REQUESTS, DEFAULT_RATE_LIMIT_MAX, 1, 120);
  const rateLimitWindowSec = parseBoundedInt(env.RATE_LIMIT_WINDOW_SECONDS, DEFAULT_RATE_LIMIT_WINDOW_SECONDS, 10, 3600);
  const countryCode = String(env.ALLOWED_COUNTRY_CODE || "sv").trim().toLowerCase() || "sv";
  const nowFn = deps.now || Date.now;

  const clientIp = request.headers.get("CF-Connecting-IP") || "local";
  const quota = checkRateLimit(clientIp, rateLimitMax, rateLimitWindowSec * 1000, nowFn());
  if (!quota.allowed) {
    return errorResponse("rate_limited", 429, { "Retry-After": String(quota.retryAfterSec) });
  }

  const cache = deps.cache !== undefined
    ? deps.cache
    : (typeof caches !== "undefined" && caches.default ? caches.default : null);
  const normalizedQuery = query.replace(/\s+/g, " ").toLowerCase();
  const cacheRequest = buildCacheRequest(countryCode, maxResults, normalizedQuery);

  if (cache) {
    const cached = await cache.match(cacheRequest);
    if (cached && cached.status === 200) {
      return cached;
    }
  }

  let budget;
  try {
    budget = typeof deps.consumeDailyBudget === "function"
      ? await deps.consumeDailyBudget(env, nowFn())
      : await consumeSharedDailyBudget(env);
  } catch {
    return errorResponse("daily_budget_unavailable", 503, {
      "X-Place-Search-Error": "daily_budget_unavailable",
    });
  }
  if (!budget || typeof budget.allowed !== "boolean") {
    return errorResponse("daily_budget_unavailable", 503, {
      "X-Place-Search-Error": "daily_budget_unavailable",
    });
  }
  if (!budget.allowed) {
    return errorResponse("daily_budget_exhausted", 429, {
      "Retry-After": String(Math.max(1, budget.retryAfterSec || 1)),
      "X-Place-Search-Error": "daily_budget_exhausted",
    });
  }

  const upstreamUrl = new URL(GEOAPIFY_AUTOCOMPLETE_URL);
  upstreamUrl.searchParams.set("text", query);
  upstreamUrl.searchParams.set("lang", "es");
  upstreamUrl.searchParams.set("filter", `countrycode:${countryCode}`);
  upstreamUrl.searchParams.set("bias", SAN_SALVADOR_PROXIMITY_BIAS);
  upstreamUrl.searchParams.set("limit", String(maxResults));
  upstreamUrl.searchParams.set("format", "json");
  upstreamUrl.searchParams.set("apiKey", apiKey);

  const fetchImpl = deps.fetch || fetch;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);

  let upstreamResponse;
  try {
    upstreamResponse = await fetchImpl(upstreamUrl.toString(), {
      method: "GET",
      headers: { Accept: "application/json" },
      signal: controller.signal,
    });
  } catch (err) {
    if (err && err.name === "AbortError") {
      return errorResponse("upstream_timeout", 504);
    }
    return errorResponse("upstream_network_error", 502);
  } finally {
    clearTimeout(timer);
  }

  if (upstreamResponse.status === 429) {
    const retryAfter = upstreamResponse.headers.get("Retry-After");
    const extra = retryAfter && /^\d+$/.test(retryAfter.trim())
      ? { "Retry-After": retryAfter.trim() }
      : {};
    return errorResponse("rate_limited", 429, extra);
  }

  if (!upstreamResponse.ok) {
    return errorResponse("upstream_error", 502);
  }

  let parsedPayload;
  try {
    parsedPayload = await upstreamResponse.json();
  } catch {
    return errorResponse("invalid_upstream_response", 502);
  }

  let mapped;
  try {
    mapped = mapGeoapifyResults(parsedPayload, maxResults);
  } catch {
    return errorResponse("invalid_upstream_response", 502);
  }

  const response = jsonResponse(mapped, 200, {
    "Cache-Control": `public, max-age=${cacheTtlSeconds}`,
  });

  if (cache && response.status === 200) {
    const putPromise = cache.put(cacheRequest, response.clone());
    if (typeof ctx.waitUntil === "function") {
      ctx.waitUntil(putPromise);
    } else {
      await putPromise;
    }
  }

  return response;
}

export default {
  async fetch(request, env, ctx) {
    return handleRequest(request, env, ctx);
  },
};
