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

export function visibleTopProducts<T>(products: T[], expanded: boolean, limit = TOP_PRODUCTS_PREVIEW): T[] {
  if (expanded || products.length <= limit) {
    return products;
  }
  return products.slice(0, limit);
}
