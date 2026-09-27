import type { CartItem, Catalog, FulfillmentType, Store } from "./types";

export type OrderPreviewExtra = {
  extraId: number;
  name: string;
  quantity: number;
  amount: number;
};

export type OrderPreviewLine = {
  key: string;
  name: string;
  quantity: number;
  extrasLabel: string;
  extras: OrderPreviewExtra[];
  productAmount: number;
  extrasAmount: number;
  amount: number;
};

export type OrderPreview = {
  lines: OrderPreviewLine[];
  subtotal: number;
  deliveryFee: number;
  showFreight: boolean;
  total: number;
};

function asMoney(value: unknown): number {
  const n = Number(value);
  return Number.isFinite(n) ? n : 0;
}

function productUnitPrice(item: CartItem, catalog: Catalog | null | undefined): number {
  if (catalog) {
    for (const category of catalog.categories) {
      const product = category.products.find((p) => p.id === item.productId);
      if (product) {
        return asMoney(product.price);
      }
    }
  }
  return asMoney(item.unitPrice);
}

function extraUnitPrice(
  extraId: number,
  stored: number | undefined,
  catalog: Catalog | null | undefined
): number {
  if (catalog) {
    const fromCatalog = catalog.extras.find((extra) => extra.id === extraId);
    if (fromCatalog) {
      return asMoney(fromCatalog.price);
    }
    for (const category of catalog.categories) {
      for (const product of category.products) {
        const extra = product.extras.find((item) => item.id === extraId);
        if (extra) {
          return asMoney(extra.price);
        }
      }
    }
  }
  return asMoney(stored);
}

export function extraLineAmount(
  extra: CartItem["extras"][number],
  catalog?: Catalog | null
): number {
  return extraUnitPrice(extra.extraId, extra.unitPrice, catalog) * Math.max(1, extra.quantity);
}

export function productLineAmount(item: CartItem, catalog?: Catalog | null): number {
  return productUnitPrice(item, catalog) * Math.max(1, item.quantity);
}

export function lineAmount(item: CartItem, catalog?: Catalog | null): number {
  return productLineAmount(item, catalog) + extrasTotal(item, catalog);
}

function extrasTotal(item: CartItem, catalog?: Catalog | null): number {
  return item.extras.reduce((sum, extra) => sum + extraLineAmount(extra, catalog), 0);
}

function previewExtras(item: CartItem, catalog?: Catalog | null): OrderPreviewExtra[] {
  return item.extras.map((extra) => ({
    extraId: extra.extraId,
    name: extra.name,
    quantity: extra.quantity,
    amount: extraLineAmount(extra, catalog),
  }));
}

export function shouldShowFreight(store: Store | null | undefined, fulfillment: FulfillmentType): boolean {
  return Boolean(store?.deliveryEnabled) && fulfillment === "DELIVERY";
}

export function previewDeliveryFee(store: Store | null | undefined, fulfillment: FulfillmentType): number {
  if (!shouldShowFreight(store, fulfillment)) {
    return 0;
  }
  return asMoney(store?.deliveryFee);
}

export function buildOrderPreview(
  items: CartItem[],
  store: Store | null | undefined,
  fulfillment: FulfillmentType,
  catalog?: Catalog | null
): OrderPreview {
  const lines = items.map((item) => {
    const extras = previewExtras(item, catalog);
    const extrasAmount = extras.reduce((sum, extra) => sum + extra.amount, 0);
    const productAmount = productLineAmount(item, catalog);
    return {
      key: item.key,
      name: item.name,
      quantity: item.quantity,
      extrasLabel: extras.map((extra) => extra.name).join(", "),
      extras,
      productAmount,
      extrasAmount,
      amount: productAmount + extrasAmount,
    };
  });
  const subtotal = lines.reduce((sum, line) => sum + line.amount, 0);
  const showFreight = shouldShowFreight(store, fulfillment);
  const deliveryFee = previewDeliveryFee(store, fulfillment);
  return {
    lines,
    subtotal,
    deliveryFee,
    showFreight,
    total: subtotal + deliveryFee,
  };
}
