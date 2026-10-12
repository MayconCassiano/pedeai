import { useEffect, useMemo, useState } from "react";
import { publicApiFor } from "./api";
import type { CartItem, FulfillmentType, ServerOrderTotals } from "./types";

export function previewOrderBody(items: CartItem[], fulfillment: FulfillmentType) {
  return {
    fulfillmentType: fulfillment,
    items: items.map((item) => ({
      productId: item.productId,
      quantity: item.quantity,
      notes: item.notes,
      extras: item.extras.map((extra) => ({ extraId: extra.extraId, quantity: extra.quantity })),
    })),
  };
}

export function previewFingerprint(items: CartItem[], fulfillment: FulfillmentType): string {
  return JSON.stringify(previewOrderBody(items, fulfillment));
}

export function useServerOrderTotals(items: CartItem[], fulfillment: FulfillmentType, slug?: string) {
  const key = useMemo(() => previewFingerprint(items, fulfillment), [items, fulfillment]);
  const [resolved, setResolved] = useState<{ key: string; totals: ServerOrderTotals } | null>(null);

  useEffect(() => {
    if (items.length === 0) {
      setResolved(null);
      return;
    }
    let cancelled = false;
    publicApiFor(slug)
      .previewOrder(previewOrderBody(items, fulfillment))
      .then((response) => {
        if (!cancelled) {
          setResolved({ key, totals: response.data });
        }
      })
      .catch(() => {
        if (!cancelled) {
          setResolved((current) => (current?.key === key ? null : current));
        }
      });
    return () => {
      cancelled = true;
    };
  }, [key, items, fulfillment, slug]);

  return resolved?.key === key ? resolved.totals : null;
}
