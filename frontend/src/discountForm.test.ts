import { describe, expect, it } from "vitest";
import { discountSaveBody, linkedCategoryId, todayIso } from "./discountForm";

const base = {
  name: "Promo",
  value: "10",
  valueType: "PERCENT" as const,
  active: true,
  startsOn: "2026-09-29",
  endsOn: "",
  minOrderAmount: "",
};

describe("discount form", () => {
  it("sends the selected category when applying by category", () => {
    expect(
      discountSaveBody({
        ...base,
        scope: "CATEGORY",
        categoryId: 7,
      }).categoryIds
    ).toEqual([7]);
  });

  it("omits categories when applying to the whole purchase", () => {
    expect(
      discountSaveBody({
        ...base,
        scope: "ORDER",
        categoryId: 7,
      }).categoryIds
    ).toEqual([]);
  });

  it("uses the local calendar date instead of UTC", () => {
    expect(todayIso(new Date(2026, 8, 29, 21, 30))).toBe("2026-09-29");
  });

  it("reloads the linked category when editing", () => {
    expect(linkedCategoryId({ categoryIds: [12] })).toBe(12);
    expect(linkedCategoryId({ categoryIds: ["12"] })).toBe(12);
    expect(linkedCategoryId({ categoryIds: [] })).toBe(0);
  });
});
