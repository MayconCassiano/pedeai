import { describe, expect, it } from "vitest";
import { extraCategoryId, extrasForCategory, showProductExtras } from "./extraCategory";

const burgerExtra = { id: 1, name: "Carne", categoryId: 10 };
const drinkExtra = { id: 2, name: "Gelo", category: { id: 20 } };

describe("extra categories", () => {
  it("keeps burger extras off drinks and drink extras off burgers", () => {
    const extras = [burgerExtra, drinkExtra];
    expect(extrasForCategory(extras, 10).map((item) => item.name)).toEqual(["Carne"]);
    expect(extrasForCategory(extras, 20).map((item) => item.name)).toEqual(["Gelo"]);
    expect(extraCategoryId(burgerExtra)).toBe(10);
    expect(extraCategoryId(drinkExtra)).toBe(20);
  });

  it("shows only extras compatible with the product category", () => {
    expect(extrasForCategory([burgerExtra, drinkExtra], 10)).toEqual([burgerExtra]);
  });

  it("hides the extras section when the product has no compatible extras", () => {
    expect(showProductExtras({ extras: [] })).toBe(false);
    expect(showProductExtras({ extras: [burgerExtra] })).toBe(true);
  });
});
