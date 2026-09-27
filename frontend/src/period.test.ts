import { describe, expect, it } from "vitest";
import { resolvePeriod } from "./period";

const today = new Date(2026, 8, 27);

describe("resolvePeriod", () => {
  it("resolve hoje, ontem e janelas móveis", () => {
    expect(resolvePeriod("today", today)).toEqual({ from: "2026-09-27", to: "2026-09-27" });
    expect(resolvePeriod("yesterday", today)).toEqual({ from: "2026-09-26", to: "2026-09-26" });
    expect(resolvePeriod("last7", today)).toEqual({ from: "2026-09-21", to: "2026-09-27" });
    expect(resolvePeriod("last30", today)).toEqual({ from: "2026-08-29", to: "2026-09-27" });
  });

  it("resolve este mês e o mês anterior", () => {
    expect(resolvePeriod("thisMonth", today)).toEqual({ from: "2026-09-01", to: "2026-09-27" });
    expect(resolvePeriod("lastMonth", today)).toEqual({ from: "2026-08-01", to: "2026-08-31" });
  });

  it("usa o intervalo personalizado e corrige datas invertidas", () => {
    expect(resolvePeriod("custom", today, { from: "2026-03-01", to: "2026-03-10" })).toEqual({
      from: "2026-03-01",
      to: "2026-03-10",
    });
    expect(resolvePeriod("custom", today, { from: "2026-03-10", to: "2026-03-01" })).toEqual({
      from: "2026-03-01",
      to: "2026-03-10",
    });
  });
});
