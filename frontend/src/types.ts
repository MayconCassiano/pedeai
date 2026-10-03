export type PaymentMethod = "PIX" | "DINHEIRO" | "CARTAO";
export type FulfillmentType = "DELIVERY" | "PICKUP";

export type Store = {
  name: string;
  address: string;
  deliveryEnabled: boolean;
  pickupEnabled: boolean;
  deliveryFee: number;
  minOrderAmount: number | null;
  hoursText: string;
  instagramUrl: string | null;
  open: boolean;
};

export type PublicDiscount = {
  name: string;
  valueType: "PERCENT" | "FIXED";
  value: number;
  scope: "CATEGORY" | "ORDER";
  categoryIds: number[];
  categoryNames: string[];
  minOrderAmount: number | null;
};

export type Extra = { id: number; name: string; price: number };

export type Product = {
  id: number;
  categoryId: number;
  name: string;
  description: string;
  price: number;
  imageUrl: string | null;
  available: boolean;
  extras: Extra[];
};

export type Catalog = {
  categories: { id: number; name: string; sortOrder?: number; products: Product[] }[];
  extras: Extra[];
  discounts?: PublicDiscount[];
};

export type CartExtra = {
  extraId: number;
  name: string;
  quantity: number;
  unitPrice?: number;
};

export type CartItem = {
  key: string;
  productId: number;
  name: string;
  quantity: number;
  notes: string;
  extras: CartExtra[];
  unitPrice?: number;
};

export type PublicOrder = {
  orderCode: string;
  orderDate: string;
  status: string;
  subtotal: number;
  discountName?: string | null;
  discountAmount?: number;
  deliveryFee: number;
  total: number;
  whatsappUrl: string;
  message: string;
};

export type ServerOrderTotals = {
  subtotal: number;
  discountName?: string | null;
  discountAmount: number;
  deliveryFee: number;
  total: number;
};

export type DailySale = {
  date: string;
  amount: number;
};

export type ProductSold = {
  productName: string;
  quantity: number;
};

export type SalesDashboard = {
  from: string;
  to: string;
  totalOrders: number;
  receivedAmount: number;
  averageTicket: number;
  dailySales: DailySale[];
  topProducts: ProductSold[];
};
