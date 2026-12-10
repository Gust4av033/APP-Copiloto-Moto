import test from "node:test";
import assert from "node:assert/strict";
import { GeoapifyDailyBudget, handleRequest, resetRateLimitForTests } from "../src/index.js";

function createMemoryCache() {
  const store = new Map();
  return {
    store,
    async match(req) {
      const hit = store.get(req.url);
      return hit ? hit.clone() : undefined;
    },
    async put(req, res) {
      store.set(req.url, res.clone());
    },
  };
}

function createBudgetBinding(limit = 100000) {
  let used = 0;
  const stub = {
    async fetch(request) {
      assert.equal(request.method, "POST");
      assert.equal(new URL(request.url).pathname, "/consume");
      if (used >= limit) {
        return new Response(JSON.stringify({ error: "daily_budget_exhausted" }), {
          status: 429,
          headers: { "Retry-After": "120", "Content-Type": "application/json" },
        });
      }
      used++;
      return new Response(JSON.stringify({ allowed: true }), { status: 200 });
    },
  };
  return {
    namespace: {
      idFromName(name) {
        assert.equal(name, "geoapify-daily-budget");
        return name;
      },
      get(id) {
        assert.equal(id, "geoapify-daily-budget");
        return stub;
      },
    },
    get used() {
      return used;
    },
  };
}

const baseEnv = {
  GEOAPIFY_API_KEY: "test-secret-never-logged",
  ALLOWED_COUNTRY_CODE: "sv",
  MAX_RESULTS: "8",
  CACHE_TTL_SECONDS: "3600",
  UPSTREAM_TIMEOUT_MS: "2000",
  RATE_LIMIT_MAX_REQUESTS: "30",
  RATE_LIMIT_WINDOW_SECONDS: "60",
  GEOAPIFY_DAILY_BUDGET: createBudgetBinding().namespace,
  DAILY_GEOAPIFY_CALL_BUDGET: "2700",
};

test("valid query maps Geoapify results, enforces sv/es, strips arbitrary params, and caches 200", async () => {
  resetRateLimitForTests();
  const cache = createMemoryCache();
  let upstreamCalls = 0;
  let capturedUrl = null;

  const mockFetch = async (url) => {
    upstreamCalls++;
    capturedUrl = new URL(url);
    return new Response(
      JSON.stringify({
        results: [
          {
            name: "Universidad de El Salvador",
            formatted: "Universidad de El Salvador, Final Avenida Mártires 30 de Julio, San Salvador, El Salvador",
            lat: 13.7159,
            lon: -89.2033,
            country_code: "sv",
          },
          {
            address_line1: "Facultad de Ingeniería",
            address_line2: "San Salvador, El Salvador",
            lat: 13.719,
            lon: -89.201,
            country_code: "sv",
          },
        ],
      }),
      { status: 200, headers: { "Content-Type": "application/json" } }
    );
  };

  const req = new Request(
    "https://worker.example/search?q=%20Universidad%20de%20El%20Salva%20&lat=99&lon=-99&upstream=https://evil.test&apiKey=client"
  );
  const res = await handleRequest(req, baseEnv, {}, { fetch: mockFetch, cache });
  assert.equal(res.status, 200);
  assert.equal(res.headers.get("X-Place-Search-Provider"), "geoapify_worker");
  assert.equal(
    res.headers.get("X-Place-Search-Attribution"),
    "Powered by Geoapify · © OpenStreetMap contributors"
  );

  const body = await res.json();
  assert.equal(body.length, 2);
  assert.deepEqual(body[0], {
    name: "Universidad de El Salvador",
    display_name: "Universidad de El Salvador, Final Avenida Mártires 30 de Julio, San Salvador, El Salvador",
    lat: "13.7159",
    lon: "-89.2033",
    address: { country_code: "sv" },
  });
  assert.equal(body[1].name, "Facultad de Ingeniería");

  assert.equal(capturedUrl.origin + capturedUrl.pathname, "https://api.geoapify.com/v1/geocode/autocomplete");
  assert.equal(capturedUrl.searchParams.get("text"), "Universidad de El Salva");
  assert.equal(capturedUrl.searchParams.get("lang"), "es");
  assert.equal(capturedUrl.searchParams.get("filter"), "countrycode:sv");
  assert.equal(capturedUrl.searchParams.get("format"), "json");
  assert.equal(capturedUrl.searchParams.get("apiKey"), "test-secret-never-logged");
  assert.equal(capturedUrl.searchParams.get("lat"), null);
  assert.equal(capturedUrl.searchParams.get("lon"), null);
  assert.equal(capturedUrl.searchParams.get("upstream"), null);

  // Second request with normalized whitespace/casing hits cache without calling upstream.
  const cachedRes = await handleRequest(
    new Request("https://worker.example/search?q=universidad%20de%20el%20salva"),
    baseEnv,
    {},
    { fetch: mockFetch, cache }
  );
  assert.equal(cachedRes.status, 200);
  assert.equal(upstreamCalls, 1);
});

test("genuine empty results return 200 [] while malformed results return 502 and are never cached", async () => {
  resetRateLimitForTests();
  const cache = createMemoryCache();

  const emptyRes = await handleRequest(
    new Request("https://worker.example/search?q=SIST%20Soporte"),
    baseEnv,
    {},
    {
      fetch: async () => new Response(JSON.stringify({ results: [] }), { status: 200 }),
      cache,
    }
  );
  assert.equal(emptyRes.status, 200);
  assert.deepEqual(await emptyRes.json(), []);

  const badItemsCache = createMemoryCache();
  let calls = 0;
  const badRes = await handleRequest(
    new Request("https://worker.example/search?q=lugar%20malo"),
    baseEnv,
    {},
    {
      fetch: async () => {
        calls++;
        return new Response(
          JSON.stringify({ results: [{ name: "Malo", formatted: "Malo", lat: 999, lon: -89 }] }),
          { status: 200 }
        );
      },
      cache: badItemsCache,
    }
  );
  assert.equal(badRes.status, 502);
  assert.equal(badItemsCache.store.size, 0);
  assert.equal(calls, 1);
});

test("rejects short/invalid queries, wrong path, and non-GET without calling upstream", async () => {
  resetRateLimitForTests();
  let calls = 0;
  const mockFetch = async () => {
    calls++;
    return new Response("{}", { status: 200 });
  };

  assert.equal(
    (await handleRequest(new Request("https://worker.example/search?q=ab"), baseEnv, {}, { fetch: mockFetch, cache: null })).status,
    400
  );
  assert.equal(
    (await handleRequest(new Request("https://worker.example/search?q=abc%00"), baseEnv, {}, { fetch: mockFetch, cache: null })).status,
    400
  );
  assert.equal(
    (await handleRequest(new Request("https://worker.example/other?q=walmart"), baseEnv, {}, { fetch: mockFetch, cache: null })).status,
    404
  );
  assert.equal(
    (await handleRequest(new Request("https://worker.example/search?q=walmart", { method: "POST" }), baseEnv, {}, { fetch: mockFetch, cache: null })).status,
    405
  );
  assert.equal(calls, 0);
});

test("maps 429, timeout, invalid JSON, and upstream 500 to errors without caching", async () => {
  resetRateLimitForTests();
  const cache = createMemoryCache();

  const rateLimited = await handleRequest(
    new Request("https://worker.example/search?q=walmart"),
    baseEnv,
    {},
    {
      fetch: async () => new Response("limit", { status: 429, headers: { "Retry-After": "12" } }),
      cache,
    }
  );
  assert.equal(rateLimited.status, 429);
  assert.equal(rateLimited.headers.get("Retry-After"), "12");

  const timedOut = await handleRequest(
    new Request("https://worker.example/search?q=walmart"),
    baseEnv,
    {},
    {
      fetch: async () => {
        const err = new Error("aborted");
        err.name = "AbortError";
        throw err;
      },
      cache,
    }
  );
  assert.equal(timedOut.status, 504);

  const invalidJson = await handleRequest(
    new Request("https://worker.example/search?q=walmart"),
    baseEnv,
    {},
    {
      fetch: async () => new Response("not-json", { status: 200 }),
      cache,
    }
  );
  assert.equal(invalidJson.status, 502);

  const upstreamError = await handleRequest(
    new Request("https://worker.example/search?q=walmart"),
    baseEnv,
    {},
    {
      fetch: async () => new Response("err", { status: 500 }),
      cache,
    }
  );
  assert.equal(upstreamError.status, 502);
  assert.equal(cache.store.size, 0);
});

test("enforces per-IP quota and requires GEOAPIFY_API_KEY", async () => {
  resetRateLimitForTests();
  const missingKey = await handleRequest(
    new Request("https://worker.example/search?q=walmart"),
    { ...baseEnv, GEOAPIFY_API_KEY: "" },
    {},
    { fetch: async () => new Response("{}", { status: 200 }), cache: null }
  );
  assert.equal(missingKey.status, 500);

  const limitedEnv = { ...baseEnv, RATE_LIMIT_MAX_REQUESTS: "2", RATE_LIMIT_WINDOW_SECONDS: "60" };
  const okFetch = async () => new Response(JSON.stringify({ results: [] }), { status: 200 });
  const r1 = await handleRequest(
    new Request("https://worker.example/search?q=uno", { headers: { "CF-Connecting-IP": "198.51.100.1" } }),
    limitedEnv,
    {},
    { fetch: okFetch, cache: null }
  );
  const r2 = await handleRequest(
    new Request("https://worker.example/search?q=dos", { headers: { "CF-Connecting-IP": "198.51.100.1" } }),
    limitedEnv,
    {},
    { fetch: okFetch, cache: null }
  );
  const r3 = await handleRequest(
    new Request("https://worker.example/search?q=tres", { headers: { "CF-Connecting-IP": "198.51.100.1" } }),
    limitedEnv,
    {},
    { fetch: okFetch, cache: null }
  );
  assert.equal(r1.status, 200);
  assert.equal(r2.status, 200);
  assert.equal(r3.status, 429);
});

test("shared daily budget counts cache misses across IPs and never counts cache hits", async () => {
  resetRateLimitForTests();
  const cache = createMemoryCache();
  const budget = createBudgetBinding(1);
  const env = { ...baseEnv, GEOAPIFY_DAILY_BUDGET: budget.namespace };
  let upstreamCalls = 0;
  const deps = {
    cache,
    fetch: async () => {
      upstreamCalls++;
      return new Response(JSON.stringify({ results: [] }), { status: 200 });
    },
  };

  const first = await handleRequest(
    new Request("https://worker.example/search?q=Universidad", {
      headers: { "CF-Connecting-IP": "198.51.100.10" },
    }),
    env,
    {},
    deps
  );
  assert.equal(first.status, 200);
  assert.equal(budget.used, 1);

  // A separate request/IP stands in for another process; the shared cache hit spends no budget.
  const cached = await handleRequest(
    new Request("https://worker.example/search?q=%20universidad%20", {
      headers: { "CF-Connecting-IP": "198.51.100.11" },
    }),
    env,
    {},
    deps
  );
  assert.equal(cached.status, 200);
  assert.equal(budget.used, 1);
  assert.equal(upstreamCalls, 1);

  const exhausted = await handleRequest(
    new Request("https://worker.example/search?q=Walmart", {
      headers: { "CF-Connecting-IP": "198.51.100.11" },
    }),
    env,
    {},
    deps
  );
  assert.equal(exhausted.status, 429);
  assert.equal(exhausted.headers.get("X-Place-Search-Error"), "daily_budget_exhausted");
  assert.equal(exhausted.headers.get("Retry-After"), "120");
  assert.deepEqual(await exhausted.json(), { error: "daily_budget_exhausted" });
  assert.equal(budget.used, 1);
  assert.equal(upstreamCalls, 1);
});

test("missing shared budget binding fails closed without calling Geoapify", async () => {
  resetRateLimitForTests();
  const env = { ...baseEnv };
  delete env.GEOAPIFY_DAILY_BUDGET;
  let upstreamCalls = 0;
  const response = await handleRequest(
    new Request("https://worker.example/search?q=Walmart"),
    env,
    {},
    {
      cache: null,
      fetch: async () => {
        upstreamCalls++;
        return new Response(JSON.stringify({ results: [] }), { status: 200 });
      },
    }
  );
  assert.equal(response.status, 503);
  assert.deepEqual(await response.json(), { error: "daily_budget_unavailable" });
  assert.equal(upstreamCalls, 0);
});

test("SQLite-backed Durable Object enforces its single shared daily counter", async () => {
  let row = null;
  const state = {
    storage: {
      sql: {
        exec(statement, ...bindings) {
          if (statement.startsWith("SELECT")) {
            return { toArray: () => (row ? [{ ...row }] : []) };
          }
          if (statement.startsWith("INSERT")) {
            row = { id: 1, utc_day: bindings[0], used: bindings[1] };
          }
          return { toArray: () => [] };
        },
      },
    },
  };
  const budget = new GeoapifyDailyBudget(state, { DAILY_GEOAPIFY_CALL_BUDGET: "1" });

  const first = await budget.fetch(new Request("https://budget.internal/consume", { method: "POST" }));
  const second = await budget.fetch(new Request("https://budget.internal/consume", { method: "POST" }));

  assert.equal(first.status, 200);
  assert.equal(second.status, 429);
  assert.equal(second.headers.get("X-Place-Search-Error"), "daily_budget_exhausted");
  assert.ok(Number(second.headers.get("Retry-After")) > 0);
  assert.equal(row.used, 1);
});
