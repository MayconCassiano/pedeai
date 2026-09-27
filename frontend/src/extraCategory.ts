export type ExtraCategoryRef = {
  id?: number;
  categoryId?: number;
  category?: { id?: number } | null;
};

export function extraCategoryId(extra: ExtraCategoryRef | null | undefined): number | undefined {
  if (!extra) {
    return undefined;
  }
  if (typeof extra.categoryId === "number") {
    return extra.categoryId;
  }
  if (typeof extra.category?.id === "number") {
    return extra.category.id;
  }
  return undefined;
}

export function extrasForCategory<T extends ExtraCategoryRef>(
  extras: T[] | null | undefined,
  categoryId: number | null | undefined
): T[] {
  if (!extras || extras.length === 0 || categoryId == null) {
    return [];
  }
  return extras.filter((extra) => extraCategoryId(extra) === categoryId);
}

export function showProductExtras(product: { extras?: unknown[] } | null | undefined): boolean {
  return (product?.extras?.length ?? 0) > 0;
}
