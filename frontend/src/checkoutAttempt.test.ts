import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  clearCheckoutAttempt,
  readAttempt,
  resolveCheckoutAttemptKey,
} from "./checkoutAttempt";

describe("checkout Idempotency-Key attempt", () => {
  const store = new Map<string, string>();

  beforeEach(() => {
    store.clear();
    vi.stubGlobal("sessionStorage", {
      getItem: (k: string) => store.get(k) ?? null,
      setItem: (k: string, v: string) => {
        store.set(k, v);
      },
      removeItem: (k: string) => {
        store.delete(k);
      },
    });
    vi.stubGlobal("crypto", {
      randomUUID: () => "key-generated-once",
    });
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("reuses the same key for the same cart fingerprint (retry)", () => {
    const first = resolveCheckoutAttemptKey('[{"productId":1}]');
    const second = resolveCheckoutAttemptKey('[{"productId":1}]');
    expect(first).toBe("key-generated-once");
    expect(second).toBe(first);
    expect(readAttempt()?.fingerprint).toBe('[{"productId":1}]');
  });

  it("creates a new key when the cart fingerprint changes", () => {
    const first = resolveCheckoutAttemptKey('[{"productId":1}]');
    vi.stubGlobal("crypto", { randomUUID: () => "key-after-cart-edit" });
    const second = resolveCheckoutAttemptKey('[{"productId":2}]');
    expect(first).toBe("key-generated-once");
    expect(second).toBe("key-after-cart-edit");
    expect(second).not.toBe(first);
  });

  it("after success clear, next independent order gets a new key even with same cart", () => {
    const first = resolveCheckoutAttemptKey('[{"productId":1}]');
    clearCheckoutAttempt();
    expect(readAttempt()).toBeNull();
    vi.stubGlobal("crypto", { randomUUID: () => "key-for-junior" });
    const second = resolveCheckoutAttemptKey('[{"productId":1}]');
    expect(first).toBe("key-generated-once");
    expect(second).toBe("key-for-junior");
    expect(second).not.toBe(first);
  });

  it("ignores an old attempt saved before v2, so a finished order key is not reused", () => {
    sessionStorage.setItem(
      "hamburgueria.checkout.attempt",
      JSON.stringify({ key: "cd2d19ad-lucas", fingerprint: '[{"productId":1}]' })
    );
    const next = resolveCheckoutAttemptKey('[{"productId":1}]');
    expect(next).toBe("key-generated-once");
    expect(next).not.toBe("cd2d19ad-lucas");
    expect(readAttempt()?.v).toBe(2);
  });
});
