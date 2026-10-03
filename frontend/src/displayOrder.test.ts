import { describe, expect, it } from "vitest";
import {
  compareDisplayOrder,
  displayNumber,
  nextDisplayOrder,
  normalizeDisplayOrder,
  sortByDisplayOrder,
} from "./displayOrder";

describe("displayNumber", () => {
  it("starts at 1 and follows the visible list", () => {
    expect([0, 1, 2].map(displayNumber)).toEqual([1, 2, 3]);
    expect(displayNumber(0)).toBe(1);
  });
});

describe("normalizeDisplayOrder", () => {
  it("never returns below 1", () => {
    expect(normalizeDisplayOrder(0)).toBe(1);
    expect(normalizeDisplayOrder(-2)).toBe(1);
    expect(normalizeDisplayOrder(undefined)).toBe(1);
    expect(normalizeDisplayOrder(4.6)).toBe(5);
  });
});

describe("category display order", () => {
  it("suggests the next order starting from 1", () => {
    expect(nextDisplayOrder([])).toBe(1);
    expect(nextDisplayOrder([{ sortOrder: 0 }])).toBe(1);
    expect(nextDisplayOrder([{ sortOrder: 1 }, { sortOrder: 3 }])).toBe(4);
  });

  it("sorts by configured order then id without inventing ranks", () => {
    const rows = [
      { id: 8, sortOrder: 2, name: "Bebidas" },
      { id: 2, sortOrder: 1, name: "Burgers" },
      { id: 5, sortOrder: 2, name: "Sobremesas" },
    ];
    expect(sortByDisplayOrder(rows).map((row) => row.id)).toEqual([2, 5, 8]);
    expect(compareDisplayOrder({ id: 1, sortOrder: 1 }, { id: 2, sortOrder: 1 })).toBeLessThan(0);
  });

  it("keeps API order when sortOrder is absent", () => {
    const rows = [
      { id: 9, name: "B" },
      { id: 3, name: "A" },
    ];
    expect(sortByDisplayOrder(rows)).toEqual(rows);
  });
});
