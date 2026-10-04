import { describe, expect, it } from "vitest";
import { canConfirmDelete, canDeleteHistory, visibleTopProducts, xlsxBlobFromResponse } from "./historyClear";

describe("historyClear", () => {
  it("só libera a confirmação final depois do XLSX", () => {
    expect(canConfirmDelete({ xlsxGenerated: false })).toBe(false);
    expect(canConfirmDelete({ xlsxGenerated: true })).toBe(true);
  });

  it("só exclui após relatório e confirmação", () => {
    expect(
      canDeleteHistory({ previewed: true, count: 2, xlsxGenerated: false, confirmed: true })
    ).toBe(false);
    expect(
      canDeleteHistory({ previewed: true, count: 2, xlsxGenerated: true, confirmed: false })
    ).toBe(false);
    expect(
      canDeleteHistory({ previewed: true, count: 2, xlsxGenerated: true, confirmed: true })
    ).toBe(true);
  });

  it("só aceita bytes XLSX reais no download", () => {
    const zip = new Uint8Array([0x50, 0x4b, 0x03, 0x04]).buffer;
    expect(xlsxBlobFromResponse("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", zip).size).toBe(4);
    expect(() => xlsxBlobFromResponse("application/json", zip)).toThrow();
    expect(() => xlsxBlobFromResponse("text/plain", zip)).toThrow();
    expect(() => xlsxBlobFromResponse("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new ArrayBuffer(0))).toThrow();
    expect(() =>
      xlsxBlobFromResponse(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        new TextEncoder().encode("{}").buffer
      )
    ).toThrow();
  });

  it("mostra os principais produtos e libera o restante sob demanda", () => {
    const names = Array.from({ length: 10 }, (_, i) => `P${i + 1}`);
    expect(visibleTopProducts(names, false)).toEqual(names.slice(0, 8));
    expect(visibleTopProducts(names, true)).toEqual(names);
  });
});
