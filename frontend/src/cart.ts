const CART_KEY = "hamburgueria.cart";

import type { CartItem } from "./types";

function cartStorageKey(slug?: string | null) {
  return slug ? `${CART_KEY}.${slug}` : CART_KEY;
}

export function loadCart(slug?: string | null): CartItem[] {
  const raw = localStorage.getItem(cartStorageKey(slug));
  if (!raw) {
    return [];
  }
  try {
    return JSON.parse(raw) as CartItem[];
  } catch {
    return [];
  }
}

export function saveCart(items: CartItem[], slug?: string | null) {
  localStorage.setItem(cartStorageKey(slug), JSON.stringify(items));
}

export function clearCart(slug?: string | null) {
  localStorage.removeItem(cartStorageKey(slug));
}

export function cartFingerprint(items: CartItem[]) {
  return JSON.stringify(
    items.map((i) => ({
      productId: i.productId,
      quantity: i.quantity,
      notes: i.notes,
      extras: i.extras.map((e) => ({ extraId: e.extraId, quantity: e.quantity })),
    }))
  );
}
