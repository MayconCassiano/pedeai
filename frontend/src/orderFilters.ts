export type OrderFilterInput = {
  from?: string;
  to?: string;
  status?: string;
  fulfillmentType?: string;
  paymentPaid?: "" | "true" | "false";
};

export type FilterableOrder = {
  orderDate?: string;
  status?: string;
  fulfillmentType?: string;
  paymentPaid?: boolean;
};

export function applyOrderFilters<T extends FilterableOrder>(orders: T[], filters: OrderFilterInput): T[] {
  return orders.filter((order) => {
    const date = order.orderDate ?? "";
    if (filters.from && date < filters.from) {
      return false;
    }
    if (filters.to && date > filters.to) {
      return false;
    }
    if (filters.status && order.status !== filters.status) {
      return false;
    }
    if (filters.fulfillmentType && order.fulfillmentType !== filters.fulfillmentType) {
      return false;
    }
    if (filters.paymentPaid === "true" && order.paymentPaid !== true) {
      return false;
    }
    if (filters.paymentPaid === "false" && order.paymentPaid !== false) {
      return false;
    }
    return true;
  });
}
