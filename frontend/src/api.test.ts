import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { adminApi, adminApiFor, buildApiHeaders, inviteApi, platformApi, publicApi, publicApiFor, setToken } from "./api";
import { resolveCheckoutAttemptKey } from "./checkoutAttempt";

function jsonResponse(body: unknown = { ok: true }, status = 200) {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: new Headers({ "content-type": "application/json" }),
    text: async () => JSON.stringify(body),
    json: async () => body,
  };
}

describe("API request headers", () => {
  const store = new Map<string, string>();
  const fetchMock = vi.fn();

  beforeEach(() => {
    store.clear();
    fetchMock.mockReset();
    fetchMock.mockResolvedValue(jsonResponse());
    vi.stubGlobal("sessionStorage", {
      getItem: (k: string) => store.get(k) ?? null,
      setItem: (k: string, v: string) => {
        store.set(k, v);
      },
      removeItem: (k: string) => {
        store.delete(k);
      },
    });
    vi.stubGlobal("crypto", { randomUUID: () => "11111111-1111-4111-8111-111111111111" });
    vi.stubGlobal("fetch", fetchMock);
    vi.stubGlobal("window", {
      location: { pathname: "/", replace: vi.fn() },
    });
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  function lastHeaders(): Headers {
    const init = fetchMock.mock.calls.at(-1)?.[1] as RequestInit;
    return new Headers(init.headers);
  }

  it("sends Idempotency-Key on POST /api/public/orders", async () => {
    await publicApi.createOrder({ items: [] }, "a1b2c3d4-e5f6-7890-abcd-ef1234567890");
    expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/public\/orders$/);
    expect(lastHeaders().get("Idempotency-Key")).toBe("a1b2c3d4-e5f6-7890-abcd-ef1234567890");
    expect(lastHeaders().get("Content-Type")).toBe("application/json");
  });

  it("reuses the same Idempotency-Key on retry of the same attempt", async () => {
    const first = resolveCheckoutAttemptKey('[{"productId":1}]');
    await publicApi.createOrder({ items: [] }, first);
    const second = resolveCheckoutAttemptKey('[{"productId":1}]');
    await publicApi.createOrder({ items: [] }, second);
    expect(second).toBe(first);
    expect(new Headers(fetchMock.mock.calls[0][1].headers).get("Idempotency-Key")).toBe(first);
    expect(new Headers(fetchMock.mock.calls[1][1].headers).get("Idempotency-Key")).toBe(first);
  });

  it("uses a new Idempotency-Key after the cart changes", async () => {
    const first = resolveCheckoutAttemptKey('[{"productId":1}]');
    vi.stubGlobal("crypto", { randomUUID: () => "22222222-2222-4222-8222-222222222222" });
    const second = resolveCheckoutAttemptKey('[{"productId":2}]');
    await publicApi.createOrder({ items: [] }, first);
    await publicApi.createOrder({ items: [] }, second);
    expect(second).not.toBe(first);
    expect(new Headers(fetchMock.mock.calls[0][1].headers).get("Idempotency-Key")).toBe(first);
    expect(new Headers(fetchMock.mock.calls[1][1].headers).get("Idempotency-Key")).toBe(second);
  });

  it("does not send Authorization on the public order POST even if an admin JWT exists", async () => {
    setToken("header.payload.signature");
    await publicApi.createOrder({ items: [] }, "retry-safe-key");
    expect(lastHeaders().get("Authorization")).toBeNull();
    expect(lastHeaders().has("Authorization")).toBe(false);
  });

  it("calls the store slug routes without sending a store id or admin JWT", async () => {
    setToken("header.payload.signature");
    const scoped = publicApiFor("joaoburger");
    await scoped.catalog();
    await scoped.store();
    expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/public\/stores\/joaoburger\/catalog$/);
    expect(fetchMock.mock.calls[1][0]).toMatch(/\/api\/public\/stores\/joaoburger\/store$/);
    expect(lastHeaders().get("Authorization")).toBeNull();
  });

  it("does not send Authorization on other public routes", async () => {
    setToken("header.payload.signature");
    await publicApi.catalog();
    expect(lastHeaders().get("Authorization")).toBeNull();
  });

  it("uses store admin routes for a selected slug and keeps the legacy admin client", async () => {
    setToken("header.payload.signature");
    await adminApiFor("joao").products();
    expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/admin\/stores\/joao\/products$/);
    expect(lastHeaders().get("Authorization")).toBe("Bearer header.payload.signature");
    await adminApi.products();
    expect(fetchMock.mock.calls[1][0]).toMatch(/\/api\/admin\/products$/);
  });

  it("does not send Authorization on public invite validate or accept", async () => {
    setToken("header.payload.signature");
    await inviteApi.validate("invite-token");
    await inviteApi.accept("invite-token", "senhaForte1");
    expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/public\/invites\/validate$/);
    expect(fetchMock.mock.calls[1][0]).toMatch(/\/api\/public\/invites\/accept$/);
    expect(new Headers(fetchMock.mock.calls[0][1].headers).get("Authorization")).toBeNull();
    expect(new Headers(fetchMock.mock.calls[1][1].headers).get("Authorization")).toBeNull();
    expect(fetchMock.mock.calls[1][1]).toEqual(
      expect.objectContaining({
        body: JSON.stringify({ token: "invite-token", password: "senhaForte1" }),
      })
    );
  });

  it("sends Authorization Bearer JWT when creating a platform invite", async () => {
    setToken("header.payload.signature");
    await platformApi.createInvite(9, "loja@exemplo.com");
    expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/platform\/stores\/9\/invites$/);
    expect(lastHeaders().get("Authorization")).toBe("Bearer header.payload.signature");
    expect(fetchMock.mock.calls[0][1]).toEqual(
      expect.objectContaining({
        method: "POST",
        body: JSON.stringify({ email: "loja@exemplo.com" }),
      })
    );
  });

  it("sends Authorization Bearer JWT on platform requests", async () => {
    setToken("header.payload.signature");
    await platformApi.stores({ q: "joao" });
    expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/platform\/stores\?/);
    expect(lastHeaders().get("Authorization")).toBe("Bearer header.payload.signature");
  });

  it("sends Authorization Bearer JWT on authenticated admin requests", async () => {
    setToken("header.payload.signature");
    await adminApi.orders();
    expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/admin\/orders$/);
    expect(lastHeaders().get("Authorization")).toBe("Bearer header.payload.signature");
  });

  it("patches store open with the admin JWT and OpenPatch body", async () => {
    setToken("header.payload.signature");
    fetchMock.mockResolvedValue(jsonResponse({ open: false }));
    await adminApi.setStoreOpen(false);
    expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/admin\/settings\/open$/);
    const init = fetchMock.mock.calls[0][1] as RequestInit;
    expect(init.method).toBe("PATCH");
    expect(init.body).toBe(JSON.stringify({ open: false }));
    expect(lastHeaders().get("Authorization")).toBe("Bearer header.payload.signature");
    expect(lastHeaders().get("Content-Type")).toBe("application/json");
  });

  it("keeps the previous open state when PATCH /settings/open fails", async () => {
    setToken("header.payload.signature");
    fetchMock.mockResolvedValue(jsonResponse({ message: "Informe o status da loja" }, 400));
    await expect(adminApi.setStoreOpen(true)).rejects.toThrow("Informe o status da loja");
  });

  it("does not put a JWT or Supabase service role in VITE_ environment variables", () => {
    const viteKeys = Object.keys(import.meta.env).filter((key) => key.startsWith("VITE_"));
    expect(viteKeys.join(",")).not.toMatch(/SERVICE_ROLE|SUPABASE_SERVICE/i);
    for (const key of viteKeys) {
      expect(key.toLowerCase()).not.toMatch(/jwt|token|secret|password|service.role/);
      expect(String(import.meta.env[key] ?? "")).not.toMatch(/eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+/);
    }
  });

  it("never attaches Authorization when building public order headers", () => {
    setToken("header.payload.signature");
    const headers = buildApiHeaders("/api/public/orders", { idempotencyKey: "abc" });
    expect(headers.get("Idempotency-Key")).toBe("abc");
    expect(headers.get("Authorization")).toBeNull();
  });
});
