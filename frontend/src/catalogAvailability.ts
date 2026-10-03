import { isStoreOpen } from "./storeOpen";

export function canAddProductToCart(
  product: { available: boolean },
  store?: { open?: boolean } | null
): boolean {
  return product.available && isStoreOpen(store);
}
