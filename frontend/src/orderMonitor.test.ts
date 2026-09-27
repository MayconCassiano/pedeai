import { describe, expect, it } from "vitest";
import { NEW_ORDER_SOUND, ORDER_MONITOR_POLL_MS, orderIdsFrom, rememberNewOrders } from "./orderMonitor";

describe("admin order monitor", () => {
  it("polls every 5 seconds and keeps the existing sound file", () => {
    expect(ORDER_MONITOR_POLL_MS).toBe(5000);
    expect(NEW_ORDER_SOUND).toBe("/sounds/new-order.mp3");
  });

  it("does not notify on the first snapshot", () => {
    const first = rememberNewOrders(null, [1, 2]);
    expect(first.hasNew).toBe(false);
    expect([...first.nextKnown]).toEqual([1, 2]);
  });

  it("notifies once when a new order appears", () => {
    const seeded = rememberNewOrders(null, [1, 2]).nextKnown;
    const next = rememberNewOrders(seeded, [1, 2, 3]);
    expect(next.hasNew).toBe(true);
    expect(next.nextKnown.has(3)).toBe(true);
  });

  it("does not notify the same order twice", () => {
    const afterFirstNew = rememberNewOrders(new Set([1, 2]), [1, 2, 3]).nextKnown;
    const again = rememberNewOrders(afterFirstNew, [1, 2, 3]);
    expect(again.hasNew).toBe(false);
  });

  it("reads only valid order ids", () => {
    expect(orderIdsFrom([{ id: 10 }, { id: "11" }, { id: "x" }, { id: 0 }])).toEqual([10, 11]);
  });
});
