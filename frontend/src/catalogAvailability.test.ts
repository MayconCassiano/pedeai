import { describe, expect, it } from "vitest";
import { canAddProductToCart } from "./catalogAvailability";

describe("catalog availability", () => {
  it("allows adding an available product", () => {
    expect(canAddProductToCart({ available: true })).toBe(true);
    expect(canAddProductToCart({ available: true }, { open: true })).toBe(true);
  });

  it("blocks adding an unavailable product", () => {
    expect(canAddProductToCart({ available: false })).toBe(false);
  });

  it("blocks adding when the store is closed even if the product is available", () => {
    expect(canAddProductToCart({ available: true }, { open: false })).toBe(false);
  });
});
