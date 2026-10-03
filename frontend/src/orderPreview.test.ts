import { describe, expect, it } from "vitest";
import { formatBRL } from "./money";
import {
  applyServerTotals,
  mergeOrderPreview,
  buildOrderPreview,
  lineAmount,
  previewDeliveryFee,
  shouldShowFreight,
} from "./orderPreview";
import type { CartItem, Catalog, Store } from "./types";

const store: Store = {
  name: "BURG TEST",
  address: "Rua A",
  deliveryEnabled: true,
  pickupEnabled: true,
  deliveryFee: 10,
  minOrderAmount: null,
  hoursText: "",
  instagramUrl: null,
  open: true,
};

const catalog: Catalog = {
  extras: [
    { id: 9, name: "Bacon", price: 5 },
    { id: 10, name: "Cheddar", price: 3 },
  ],
  categories: [
    {
      id: 1,
      name: "Burgers",
      products: [
        {
          id: 1,
          categoryId: 1,
          name: "Classic Burger",
          description: "",
          price: 29.9,
          imageUrl: null,
          available: true,
          extras: [],
        },
        {
          id: 2,
          categoryId: 1,
          name: "burg1",
          description: "",
          price: 20,
          imageUrl: null,
          available: true,
          extras: [],
        },
      ],
    },
  ],
};

function item(partial: Partial<CartItem> & Pick<CartItem, "productId" | "name" | "quantity">): CartItem {
  return {
    key: partial.key ?? `k-${partial.productId}`,
    notes: "",
    extras: [],
    ...partial,
  };
}

describe("formatBRL", () => {
  it("formats Brazilian currency", () => {
    expect(formatBRL(29.9)).toBe("R$ 29,90");
    expect(formatBRL(59.8)).toBe("R$ 59,80");
    expect(formatBRL(1250)).toBe("R$ 1.250,00");
  });
});

describe("order preview", () => {
  it("totals a single product", () => {
    const preview = buildOrderPreview(
      [item({ productId: 1, name: "Classic Burger", quantity: 1 })],
      store,
      "PICKUP",
      catalog
    );
    expect(preview.lines[0].amount).toBeCloseTo(29.9);
    expect(preview.subtotal).toBeCloseTo(29.9);
    expect(preview.showFreight).toBe(false);
    expect(preview.deliveryFee).toBe(0);
    expect(preview.total).toBeCloseTo(29.9);
  });

  it("totals several products by quantity", () => {
    const preview = buildOrderPreview(
      [
        item({ productId: 1, name: "Classic Burger", quantity: 2 }),
        item({ productId: 2, name: "burg1", quantity: 1 }),
      ],
      store,
      "PICKUP",
      catalog
    );
    expect(preview.lines[0].amount).toBeCloseTo(59.8);
    expect(preview.lines[1].amount).toBeCloseTo(20);
    expect(preview.subtotal).toBeCloseTo(79.8);
    expect(preview.total).toBeCloseTo(79.8);
  });

  it("adds extras into the subtotal without multiplying them by product qty", () => {
    const withExtra = item({
      productId: 1,
      name: "Classic Burger",
      quantity: 2,
      extras: [{ extraId: 9, name: "Bacon", quantity: 1 }],
    });
    expect(lineAmount(withExtra, catalog)).toBeCloseTo(64.8);
    const preview = buildOrderPreview([withExtra], store, "PICKUP", catalog);
    expect(preview.lines[0].productAmount).toBeCloseTo(59.8);
    expect(preview.lines[0].extrasAmount).toBeCloseTo(5);
    expect(preview.lines[0].amount).toBeCloseTo(64.8);
    expect(preview.subtotal).toBeCloseTo(64.8);
  });

  it("keeps item price separate from each extra price", () => {
    const withExtras = item({
      productId: 1,
      name: "Classic Burger",
      quantity: 1,
      extras: [
        { extraId: 9, name: "Bacon", quantity: 1 },
        { extraId: 10, name: "Cheddar", quantity: 2 },
      ],
    });
    const preview = buildOrderPreview([withExtras], store, "PICKUP", catalog);
    expect(preview.lines[0].productAmount).toBeCloseTo(29.9);
    expect(preview.lines[0].extras).toEqual([
      { extraId: 9, name: "Bacon", quantity: 1, amount: 5 },
      { extraId: 10, name: "Cheddar", quantity: 2, amount: 6 },
    ]);
    expect(preview.lines[0].extrasAmount).toBeCloseTo(11);
    expect(preview.subtotal).toBeCloseTo(40.9);
    expect(preview.total).toBeCloseTo(40.9);
  });

  it("shows store delivery fee only for delivery when delivery is enabled", () => {
    const items = [item({ productId: 2, name: "burg1", quantity: 1 })];
    const delivery = buildOrderPreview(items, store, "DELIVERY", catalog);
    expect(delivery.showFreight).toBe(true);
    expect(delivery.deliveryFee).toBe(10);
    expect(delivery.total).toBeCloseTo(30);
    expect(previewDeliveryFee(store, "DELIVERY")).toBe(10);
  });

  it("hides freight when delivery is disabled in the store", () => {
    const closed: Store = { ...store, deliveryEnabled: false };
    expect(shouldShowFreight(closed, "DELIVERY")).toBe(false);
    const preview = buildOrderPreview(
      [item({ productId: 2, name: "burg1", quantity: 1 })],
      closed,
      "DELIVERY",
      catalog
    );
    expect(preview.showFreight).toBe(false);
    expect(preview.deliveryFee).toBe(0);
    expect(preview.total).toBeCloseTo(20);
  });

  it("hides freight and uses 0.00 for pickup", () => {
    const preview = buildOrderPreview(
      [item({ productId: 2, name: "burg1", quantity: 1 })],
      store,
      "PICKUP",
      catalog
    );
    expect(preview.showFreight).toBe(false);
    expect(preview.deliveryFee).toBe(0);
    expect(preview.total).toBeCloseTo(20);
  });

  it("updates after quantity change, removal and extra change", () => {
    const classic = item({ productId: 1, name: "Classic Burger", quantity: 1 });
    const burg1 = item({ productId: 2, name: "burg1", quantity: 1 });
    expect(buildOrderPreview([classic, burg1], store, "PICKUP", catalog).subtotal).toBeCloseTo(49.9);

    const moreClassic = { ...classic, quantity: 3 };
    expect(buildOrderPreview([moreClassic, burg1], store, "PICKUP", catalog).subtotal).toBeCloseTo(109.7);
    expect(buildOrderPreview([moreClassic], store, "PICKUP", catalog).subtotal).toBeCloseTo(89.7);

    const withExtras = {
      ...moreClassic,
      extras: [
        { extraId: 9, name: "Bacon", quantity: 1 },
        { extraId: 10, name: "Cheddar", quantity: 2 },
      ],
    };
    expect(buildOrderPreview([withExtras], store, "PICKUP", catalog).subtotal).toBeCloseTo(100.7);
  });

  it("uses catalog prices over stale stored prices", () => {
    const stale = item({
      productId: 1,
      name: "Classic Burger",
      quantity: 1,
      unitPrice: 10,
    });
    expect(lineAmount(stale, catalog)).toBeCloseTo(29.9);
  });

  it("applies catalog discount locally and lets the backend overwrite confirmed totals", () => {
    const local = buildOrderPreview(
      [item({ productId: 2, name: "burg1", quantity: 1 })],
      store,
      "DELIVERY",
      catalog
    );
    expect(local.discountAmount).toBe(0);
    expect(local.total).toBeCloseTo(30);
    const merged = applyServerTotals(local, {
      subtotal: 20,
      discountName: "Promo",
      discountAmount: 5,
      deliveryFee: 10,
      total: 25,
    });
    expect(merged.subtotal).toBe(20);
    expect(merged.discountName).toBe("Promo");
    expect(merged.discountAmount).toBe(5);
    expect(merged.deliveryFee).toBe(10);
    expect(merged.total).toBe(25);
  });

  it("keeps the local preview when the server totals are all zeros", () => {
    const local = buildOrderPreview(
      [item({ productId: 2, name: "burg1", quantity: 1 })],
      store,
      "DELIVERY",
      catalog
    );
    expect(local.subtotal).toBeGreaterThan(0);
    const merged = mergeOrderPreview(local, {
      subtotal: 0,
      discountAmount: 0,
      deliveryFee: 0,
      total: 0,
    });
    expect(merged).toEqual(local);
    expect(mergeOrderPreview(local, null)).toEqual(local);
  });

  it("shows and hides a R$ 50 minimum as the eligible subtotal crosses the threshold", () => {
    const withMin: Catalog = {
      ...catalog,
      discounts: [
        {
          name: "teste 10%",
          valueType: "PERCENT",
          value: 10,
          scope: "CATEGORY",
          categoryIds: [1],
          categoryNames: ["Burgers"],
          minOrderAmount: 50,
        },
      ],
    };
    const below = buildOrderPreview(
      [item({ productId: 2, name: "burg1", quantity: 2 })],
      store,
      "PICKUP",
      withMin
    );
    expect(below.subtotal).toBeCloseTo(40);
    expect(below.discountAmount).toBe(0);
    expect(below.total).toBeCloseTo(40);

    const exact = buildOrderPreview(
      [item({ productId: 2, name: "burg1", quantity: 3 })],
      store,
      "PICKUP",
      withMin
    );
    expect(exact.subtotal).toBeCloseTo(60);
    expect(exact.discountName).toBe("teste 10%");
    expect(exact.discountAmount).toBeCloseTo(6);
    expect(exact.total).toBeCloseTo(54);

    const justUnder = buildOrderPreview(
      [
        item({ productId: 1, name: "Classic Burger", quantity: 1 }),
        item({ productId: 2, name: "burg1", quantity: 1 }),
      ],
      store,
      "PICKUP",
      withMin
    );
    expect(justUnder.subtotal).toBeCloseTo(49.9);
    expect(justUnder.discountAmount).toBe(0);

    const atMin = buildOrderPreview(
      [item({ productId: 2, name: "burg1", quantity: 1 })],
      store,
      "PICKUP",
      {
        ...withMin,
        categories: [
          {
            id: 1,
            name: "Burgers",
            products: [{ ...catalog.categories[0].products[1], price: 50 }],
          },
        ],
      }
    );
    expect(atMin.subtotal).toBeCloseTo(50);
    expect(atMin.discountAmount).toBeCloseTo(5);
    expect(atMin.total).toBeCloseTo(45);
  });
});
