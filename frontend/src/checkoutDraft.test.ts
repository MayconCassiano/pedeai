import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import {
  clearCheckoutDraft,
  previousCheckoutStep,
  readCheckoutDraft,
  writeCheckoutDraft,
} from "./checkoutDraft";

describe("checkout steps", () => {
  it("goes from checkout back to the menu", () => {
    expect(previousCheckoutStep("/checkout")).toBe("/");
  });

  it("treats the old cart route as a return to the menu", () => {
    expect(previousCheckoutStep("/carrinho")).toBe("/");
  });

  it("does not add a back step on the menu", () => {
    expect(previousCheckoutStep("/")).toBeNull();
  });
});

describe("checkout draft", () => {
  const store = new Map<string, string>();

  beforeEach(() => {
    store.clear();
    vi.stubGlobal("sessionStorage", {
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

  it("keeps the form when leaving and returning", () => {
    writeCheckoutDraft({
      name: "Maycon",
      phone: "11988887777",
      type: "DELIVERY",
      payment: "PIX",
      street: "Rua A",
      number: "10",
      complement: "ap 2",
      neighborhood: "Centro",
      city: "Recife",
    });
    expect(readCheckoutDraft()).toMatchObject({
      name: "Maycon",
      phone: "11988887777",
      type: "DELIVERY",
      street: "Rua A",
    });
    clearCheckoutDraft();
    expect(readCheckoutDraft()).toBeNull();
  });
});
