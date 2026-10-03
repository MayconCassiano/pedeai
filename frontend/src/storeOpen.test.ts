import { describe, expect, it } from "vitest";
import { canShop, isStoreOpen, STORE_CLOSED_MESSAGE } from "./storeOpen";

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
