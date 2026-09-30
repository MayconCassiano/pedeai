import { formatBRL } from "./money";
import type { PublicDiscount } from "./types";

export function orderDiscounts(discounts: PublicDiscount[] | null | undefined): PublicDiscount[] {
  return (discounts ?? []).filter((discount) => discount.scope === "ORDER");
}

export function categoryDiscount(
  discounts: PublicDiscount[] | null | undefined,
  categoryId: number
): PublicDiscount | null {
  return (
    (discounts ?? []).find(
      (discount) =>
        discount.scope === "CATEGORY" &&
        Array.isArray(discount.categoryIds) &&
        discount.categoryIds.some((id) => Number(id) === categoryId)
    ) ?? null
  );
}

export function discountBadge(discount: PublicDiscount): string {
  if (discount.valueType === "PERCENT") {
    return `−${Number(discount.value)}%`;
  }
  return `−${formatBRL(Number(discount.value))}`;
}

export function discountHeadline(discount: PublicDiscount): string {
  const amount = discountBadge(discount);
  if (discount.scope === "ORDER") {
    return `${discount.name} · ${amount} na compra`;
  }
  const category = discount.categoryNames?.filter(Boolean).join(", ");
  return category ? `${discount.name} · ${amount} em ${category}` : `${discount.name} · ${amount}`;
}

export function promotionalUnitPrice(price: number, discount: PublicDiscount | null): number | null {
  if (!discount || discount.valueType !== "PERCENT") {
    return null;
  }
  const next = Number(price) * (1 - Number(discount.value) / 100);
  return Number.isFinite(next) ? Math.max(0, next) : null;
}

export function minOrderAmount(discount: PublicDiscount): number | null {
  const min = discount.minOrderAmount;
  if (min == null || Number(min) <= 0) {
    return null;
  }
  return money2(Number(min));
}

export function remainingToUnlock(discount: PublicDiscount, eligible: number): number | null {
  const min = minOrderAmount(discount);
  if (min == null) {
    return null;
  }
  return Math.max(0, money2(min - money2(eligible)));
}

export function discountBenefitText(discount: PublicDiscount): string {
  if (discount.valueType === "PERCENT") {
    return `${Number(discount.value)}%`;
  }
  return formatBRL(Number(discount.value));
}

export function discountOfferText(discount: PublicDiscount): string {
  const benefit = `Desconto de ${discountBenefitText(discount)}`;
  const min = minOrderAmount(discount);
  if (discount.scope === "ORDER") {
    return min ? `${benefit} em compras acima de ${formatBRL(min)}` : `${benefit} na compra`;
  }
  const category = discount.categoryNames?.filter(Boolean).join(", ");
  const where = category ? `em ${category}` : "na categoria";
  return min ? `${benefit} ${where} acima de ${formatBRL(min)}` : `${benefit} ${where}`;
}

export function discountProgressText(discount: PublicDiscount, eligible: number): string | null {
  const remaining = remainingToUnlock(discount, eligible);
  if (remaining == null) {
    return null;
  }
  if (remaining <= 0) {
    return "Desconto liberado no pedido";
  }
  if (discount.scope === "CATEGORY") {
    const category = discount.categoryNames?.filter(Boolean).join(", ");
    return category
      ? `Faltam ${formatBRL(remaining)} em ${category} para liberar`
      : `Faltam ${formatBRL(remaining)} para liberar`;
  }
  return `Faltam ${formatBRL(remaining)} para liberar`;
}

export function catalogPromoPrice(
  price: number,
  discount: PublicDiscount | null,
  unlocked: boolean
): number | null {
  if (!discount || (minOrderAmount(discount) != null && !unlocked)) {
    return null;
  }
  return promotionalUnitPrice(price, discount);
}

export type DiscountQuoteLine = {
  categoryId: number | null;
  productAmount: number;
};

export type AppliedPublicDiscount = {
  name: string | null;
  amount: number;
};

function money2(value: number): number {
  return Math.round((Number(value) + Number.EPSILON) * 100) / 100;
}

export function eligibleAmount(
  discount: PublicDiscount,
  lines: DiscountQuoteLine[],
  subtotal: number
): number {
  if (discount.scope === "ORDER") {
    return money2(subtotal);
  }
  const ids = new Set((discount.categoryIds ?? []).map(Number));
  if (ids.size === 0) {
    return 0;
  }
  return money2(
    lines.reduce((sum, line) => {
      if (line.categoryId != null && ids.has(Number(line.categoryId))) {
        return sum + Number(line.productAmount || 0);
      }
      return sum;
    }, 0)
  );
}

export function meetsMinPurchase(discount: PublicDiscount, eligible: number): boolean {
  const min = discount.minOrderAmount;
  if (min == null || Number(min) <= 0) {
    return true;
  }
  return money2(eligible) >= money2(Number(min));
}

export function computeDiscountAmount(discount: PublicDiscount, eligible: number): number {
  const base = money2(eligible);
  if (base <= 0) {
    return 0;
  }
  const raw =
    discount.valueType === "PERCENT"
      ? money2((base * Number(discount.value)) / 100)
      : money2(Number(discount.value));
  if (raw <= 0) {
    return 0;
  }
  return Math.min(raw, base);
}

export function chooseAppliedDiscount(
  discounts: PublicDiscount[] | null | undefined,
  lines: DiscountQuoteLine[],
  subtotal: number
): AppliedPublicDiscount {
  let best: AppliedPublicDiscount = { name: null, amount: 0 };
  for (const discount of discounts ?? []) {
    const eligible = eligibleAmount(discount, lines, subtotal);
    if (!meetsMinPurchase(discount, eligible)) {
      continue;
    }
    const amount = computeDiscountAmount(discount, eligible);
    if (amount <= 0) {
      continue;
    }
    if (amount > best.amount) {
      best = { name: discount.name, amount };
    }
  }
  return best;
}
