import { describe, expect, it } from "vitest";
import { applyOrderFilters } from "./orderFilters";

const orders = [
  { id: 1, orderDate: "2026-03-10", status: "CONCLUIDO", fulfillmentType: "PICKUP", paymentPaid: true },
  { id: 2, orderDate: "2026-03-10", status: "CANCELADO", fulfillmentType: "PICKUP", paymentPaid: false },
  { id: 3, orderDate: "2026-03-11", status: "RECEBIDO", fulfillmentType: "DELIVERY", paymentPaid: false },
  { id: 4, orderDate: "2026-03-12", status: "CONCLUIDO", fulfillmentType: "DELIVERY", paymentPaid: true },
];

describe("applyOrderFilters", () => {
  it("combina período, status, atendimento e pagamento", () => {
    const filtered = applyOrderFilters(orders, {
      from: "2026-03-10",
      to: "2026-03-11",
      status: "CONCLUIDO",
      fulfillmentType: "PICKUP",
      paymentPaid: "true",
    });
    expect(filtered.map((order) => order.id)).toEqual([1]);
  });

  it("filtra não pagos sem alterar os demais campos", () => {
    expect(applyOrderFilters(orders, { paymentPaid: "false" }).map((order) => order.id)).toEqual([2, 3]);
  });
});
