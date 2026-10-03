import { describe, expect, it } from "vitest";
import {
  applyStoreOpenResponse,
  canShop,
  isStoreOpen,
  nextStoreOpen,
  storeOpenFeedback,
  STORE_CLOSED_MESSAGE,
  withStoreOpen,
} from "./storeOpen";

describe("store open state", () => {
  it("treats a missing store as open until the backend answers", () => {
    expect(isStoreOpen(null)).toBe(true);
    expect(isStoreOpen(undefined)).toBe(true);
    expect(isStoreOpen({ open: true })).toBe(true);
  });

  it("blocks shopping when the backend says the store is closed", () => {
    expect(isStoreOpen({ open: false })).toBe(false);
    expect(canShop({ open: false })).toBe(false);
    expect(STORE_CLOSED_MESSAGE).toBe("Estamos fechados no momento");
  });

  it("keeps the exact closed copy for the public UI", () => {
    expect(STORE_CLOSED_MESSAGE).toBe("Estamos fechados no momento");
  });
});

describe("admin store open toggle", () => {
  const settings = {
    name: "Hamburgueria",
    whatsappE164: "558199981042",
    open: true,
  };

  it("loads the current store flag from settings and treats a missing flag as open", () => {
    expect(withStoreOpen({ name: "Hamburgueria", open: false }).open).toBe(false);
    expect(withStoreOpen({ name: "Hamburgueria" }).open).toBe(true);
    expect(isStoreOpen(withStoreOpen({ name: "Hamburgueria" }))).toBe(true);
  });

  it("sends the opposite of the current open state", () => {
    expect(nextStoreOpen({ open: true })).toBe(false);
    expect(nextStoreOpen({ open: false })).toBe(true);
    expect(nextStoreOpen({})).toBe(false);
  });

  it("updates the UI only after a successful response with a boolean open flag", () => {
    const updated = applyStoreOpenResponse(settings, { name: "Hamburgueria", open: false });
    expect(updated.open).toBe(false);
    expect(updated.whatsappE164).toBe("558199981042");
    expect(storeOpenFeedback(updated.open)).toBe("Loja fechada");
    expect(storeOpenFeedback(true)).toBe("Loja aberta");
  });

  it("keeps the previous state when the response is invalid", () => {
    expect(() => applyStoreOpenResponse(settings, { name: "Hamburgueria" })).toThrow(
      "Não foi possível confirmar o status da loja"
    );
    expect(() => applyStoreOpenResponse(settings, null)).toThrow(
      "Não foi possível confirmar o status da loja"
    );
    expect(settings.open).toBe(true);
  });
});
