export type DiscountScope = "CATEGORY" | "ORDER";
export type DiscountValueType = "PERCENT" | "FIXED";

export type DiscountFormValues = {
  name: string;
  value: string;
  valueType: DiscountValueType;
  scope: DiscountScope;
  active: boolean;
  startsOn: string;
  endsOn: string;
  minOrderAmount: string;
  categoryId: number;
};

export function todayIso(now: Date = new Date()): string {
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, "0");
  const day = String(now.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export function linkedCategoryId(row: { categoryIds?: unknown }): number {
  if (!Array.isArray(row.categoryIds) || row.categoryIds.length === 0) {
    return 0;
  }
  const first = Number(row.categoryIds[0]);
  return Number.isFinite(first) && first > 0 ? first : 0;
}

export function discountSaveBody(form: DiscountFormValues) {
  return {
    name: form.name.trim(),
    value: Number(form.value),
    valueType: form.valueType,
    scope: form.scope,
    active: form.active,
    startsOn: form.startsOn,
    endsOn: form.endsOn || null,
    minOrderAmount: form.minOrderAmount === "" ? null : Number(form.minOrderAmount),
    categoryIds: form.scope === "CATEGORY" && form.categoryId > 0 ? [form.categoryId] : [],
  };
}
