const CART_KEY = "hamburgueria.cart";

import type { CartItem } from "./types";

export function loadCart(): CartItem[] {
  const raw = localStorage.getItem(CART_KEY);
  if (!raw) {
    return [];
  }
  try {
    return JSON.parse(raw) as CartItem[];
  } catch {
    return [];
  }
}

export function saveCart(items: CartItem[]) {
  localStorage.setItem(CART_KEY, JSON.stringify(items));
}

export function clearCart() {
  localStorage.removeItem(CART_KEY);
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
