export const ORDER_MONITOR_POLL_MS = 5000;
export const NEW_ORDER_SOUND = "/sounds/new-order.mp3";

export function orderIdsFrom(orders: { id?: unknown }[]): number[] {
  return orders.map((order) => Number(order.id)).filter((id) => Number.isFinite(id) && id > 0);
}

export function rememberNewOrders(
  knownIds: Set<number> | null,
  incomingIds: number[]
): { nextKnown: Set<number>; hasNew: boolean } {
  if (knownIds === null) {
    return { nextKnown: new Set(incomingIds), hasNew: false };
  }
  const nextKnown = new Set(knownIds);
  let hasNew = false;
  for (const id of incomingIds) {
    if (!nextKnown.has(id)) {
      nextKnown.add(id);
      hasNew = true;
    }
  }
  return { nextKnown, hasNew };
}
