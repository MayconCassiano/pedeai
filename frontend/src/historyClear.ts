export type HistoryClearState = {
  previewed: boolean;
  count: number;
  xlsxGenerated: boolean;
  confirmed: boolean;
};

export function canGenerateReport(state: Pick<HistoryClearState, "previewed" | "count">): boolean {
  return state.previewed && state.count >= 0;
}

export function canConfirmDelete(state: Pick<HistoryClearState, "xlsxGenerated">): boolean {
  return state.xlsxGenerated;
}

export function canDeleteHistory(state: HistoryClearState): boolean {
  return state.previewed && state.xlsxGenerated && state.confirmed && state.count > 0;
}

export const TOP_PRODUCTS_PREVIEW = 8;

export const XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

export function xlsxBlobFromResponse(contentType: string | null, bytes: ArrayBuffer): Blob {
  const type = contentType ?? "";
  if (type.includes("application/json") || type.startsWith("text/")) {
    throw new Error("Não foi possível gerar o relatório");
  }
  if (bytes.byteLength < 4) {
    throw new Error("Relatório vazio. Tente novamente.");
  }
  const signature = new Uint8Array(bytes, 0, 2);
  if (signature[0] !== 0x50 || signature[1] !== 0x4b) {
    throw new Error("Não foi possível gerar o relatório");
  }
  return new Blob([bytes], { type: XLSX_MIME });
}

export function visibleTopProducts<T>(products: T[], expanded: boolean, limit = TOP_PRODUCTS_PREVIEW): T[] {
  if (expanded || products.length <= limit) {
    return products;
  }
  return products.slice(0, limit);
}
