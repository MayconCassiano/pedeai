import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { readOrderSoundEnabled, writeOrderSoundEnabled } from "./orderSound";

describe("order sound preference", () => {
  const store = new Map<string, string>();

  beforeEach(() => {
    store.clear();
    vi.stubGlobal("localStorage", {
      getItem: (key: string) => store.get(key) ?? null,
      setItem: (key: string, value: string) => {
        store.set(key, value);
      },
      removeItem: (key: string) => {
        store.delete(key);
      },
    });
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("starts enabled when there is no saved preference", () => {
    expect(readOrderSoundEnabled()).toBe(true);
  });

  it("keeps the saved value after leaving and returning to Pedidos", () => {
    writeOrderSoundEnabled(true);
    expect(readOrderSoundEnabled()).toBe(true);
    writeOrderSoundEnabled(false);
    expect(readOrderSoundEnabled()).toBe(false);
    expect(readOrderSoundEnabled()).toBe(false);
  });

  it("treats an invalid stored value as enabled", () => {
    store.set("hamburgueria.admin.orderSoundEnabled", "maybe");
    expect(readOrderSoundEnabled()).toBe(true);
  });

  it("respects a manual disable until it is enabled again", () => {
    writeOrderSoundEnabled(false);
    expect(readOrderSoundEnabled()).toBe(false);
    writeOrderSoundEnabled(true);
    expect(readOrderSoundEnabled()).toBe(true);
  });
});
