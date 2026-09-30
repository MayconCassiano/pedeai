import { describe, expect, it } from "vitest";
import { formatBRL } from "./money";
import {
  catalogPromoPrice,
  categoryDiscount,
  chooseAppliedDiscount,
  discountBadge,
  discountHeadline,
  discountOfferText,
  discountProgressText,
  eligibleAmount,
  meetsMinPurchase,
  orderDiscounts,
  promotionalUnitPrice,
  remainingToUnlock,
} from "./publicDiscounts";
import type { PublicDiscount } from "./types";

const category: PublicDiscount = {
  name: "10% Burgers",
  valueType: "PERCENT",
  value: 10,
  scope: "CATEGORY",
  categoryIds: [4],
  categoryNames: ["Burgers"],
  minOrderAmount: null,
};

const purchase: PublicDiscount = {
  name: "5 reais",
  valueType: "FIXED",
  value: 5,
  scope: "ORDER",
  categoryIds: [],
  categoryNames: [],
  minOrderAmount: null,
};

describe("public discounts", () => {
  it("finds the category discount and formats it without changing other categories", () => {
    expect(categoryDiscount([category, purchase], 4)).toEqual(category);
    expect(categoryDiscount([category, purchase], 6)).toBeNull();
    expect(discountBadge(category)).toBe("−10%");
    expect(promotionalUnitPrice(40, category)).toBeCloseTo(36);
  });

  it("keeps purchase discounts as a general promo", () => {
    expect(orderDiscounts([category, purchase])).toEqual([purchase]);
    expect(discountHeadline(purchase)).toBe(`5 reais · −${formatBRL(5)} na compra`);
  });

  it("compares the minimum to the eligible amount and toggles at R$ 50", () => {
    const withMin: PublicDiscount = { ...category, minOrderAmount: 50 };
    const burgers45 = [{ categoryId: 4, productAmount: 45 }];
    const burgers50 = [{ categoryId: 4, productAmount: 50 }];
    const burgers60 = [{ categoryId: 4, productAmount: 60 }];
    const mixBelow = [
      { categoryId: 4, productAmount: 45 },
      { categoryId: 6, productAmount: 20 },
    ];

    expect(eligibleAmount(withMin, mixBelow, 65)).toBe(45);
    expect(meetsMinPurchase(withMin, 45)).toBe(false);
    expect(meetsMinPurchase(withMin, 50)).toBe(true);
    expect(chooseAppliedDiscount([withMin], burgers45, 45).amount).toBe(0);
    expect(chooseAppliedDiscount([withMin], burgers50, 50)).toEqual({
      name: "10% Burgers",
      amount: 5,
    });
    expect(chooseAppliedDiscount([withMin], burgers60, 60).amount).toBe(6);
    expect(chooseAppliedDiscount([withMin], mixBelow, 65).amount).toBe(0);
  });

  it("applies a purchase discount only when the order eligible amount meets the minimum", () => {
    const withMin: PublicDiscount = { ...purchase, minOrderAmount: 50 };
    expect(chooseAppliedDiscount([withMin], [{ categoryId: 4, productAmount: 45 }], 45).amount).toBe(0);
    expect(chooseAppliedDiscount([withMin], [{ categoryId: 4, productAmount: 50 }], 50)).toEqual({
      name: "5 reais",
      amount: 5,
    });
  });

  it("describes the real benefit and the minimum without inventing values", () => {
    const categoryMin: PublicDiscount = { ...category, minOrderAmount: 50 };
    const purchaseMin: PublicDiscount = { ...purchase, minOrderAmount: 50 };
    expect(discountOfferText(categoryMin)).toBe(`Desconto de 10% em Burgers acima de ${formatBRL(50)}`);
    expect(discountOfferText(purchaseMin)).toBe(`Desconto de ${formatBRL(5)} em compras acima de ${formatBRL(50)}`);
    expect(discountOfferText(category)).toBe("Desconto de 10% em Burgers");
    expect(discountOfferText(purchase)).toBe(`Desconto de ${formatBRL(5)} na compra`);
  });

  it("tells how much is missing and unlocks the catalog price only at the minimum", () => {
    const withMin: PublicDiscount = { ...category, minOrderAmount: 50 };
    expect(remainingToUnlock(withMin, 0)).toBe(50);
    expect(discountProgressText(withMin, 25)).toBe(`Faltam ${formatBRL(25)} em Burgers para liberar`);
    expect(discountProgressText(withMin, 50)).toBe("Desconto liberado no pedido");
    expect(catalogPromoPrice(25, withMin, false)).toBeNull();
    expect(catalogPromoPrice(25, withMin, true)).toBeCloseTo(22.5);
    expect(catalogPromoPrice(25, category, false)).toBeCloseTo(22.5);
  });
});
