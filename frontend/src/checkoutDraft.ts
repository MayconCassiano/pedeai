import type { FulfillmentType, PaymentMethod } from "./types";

const DRAFT_KEY = "hamburgueria.checkout.draft";

export type CheckoutDraft = {
  name: string;
  phone: string;
  type: FulfillmentType;
  payment: PaymentMethod;
  street: string;
  number: string;
  complement: string;
  neighborhood: string;
  city: string;
};

export function previousCheckoutStep(pathname: string): string | null {
  if (pathname === "/checkout") {
    return "/carrinho";
  }
  if (pathname === "/carrinho") {
    return "/";
  }
  return null;
}

export function readCheckoutDraft(): CheckoutDraft | null {
  const raw = sessionStorage.getItem(DRAFT_KEY);
  if (!raw) {
    return null;
  }
  try {
    const parsed = JSON.parse(raw) as Partial<CheckoutDraft>;
    if (!parsed || typeof parsed !== "object") {
      return null;
    }
    return {
      name: parsed.name ?? "",
      phone: parsed.phone ?? "",
      type: parsed.type === "DELIVERY" ? "DELIVERY" : "PICKUP",
      payment: parsed.payment === "DINHEIRO" || parsed.payment === "CARTAO" ? parsed.payment : "PIX",
      street: parsed.street ?? "",
      number: parsed.number ?? "",
      complement: parsed.complement ?? "",
      neighborhood: parsed.neighborhood ?? "",
      city: parsed.city ?? "",
    };
  } catch {
    return null;
  }
}

export function writeCheckoutDraft(draft: CheckoutDraft) {
  sessionStorage.setItem(DRAFT_KEY, JSON.stringify(draft));
}

export function clearCheckoutDraft() {
  sessionStorage.removeItem(DRAFT_KEY);
}
