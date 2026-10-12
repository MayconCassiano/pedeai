import { adminUnauthorizedAction } from "./adminAuth";
import { xlsxBlobFromResponse } from "./historyClear";
import type { Catalog, PublicOrder, SalesDashboard, ServerOrderTotals, Store } from "./types";

const TOKEN_KEY = "hamburgueria.admin.token";

function applyAdminUnauthorized(path: string, status: number) {
  const action = adminUnauthorizedAction(status, path, window.location.pathname);
  if (action.clearToken) {
    setToken(null);
  }
  if (action.redirectToLogin) {
    window.location.replace("/admin/login");
  }
}

export function getToken() {
  return sessionStorage.getItem(TOKEN_KEY);
}

export function setToken(token: string | null) {
  if (token) {
    sessionStorage.setItem(TOKEN_KEY, token);
  } else {
    sessionStorage.removeItem(TOKEN_KEY);
  }
}

async function parseError(res: Response) {
  if (res.status === 502 || res.status === 503) {
    return "Serviço temporariamente indisponível. Tente novamente.";
  }
  const text = await res.text();
  try {
    const body = text ? JSON.parse(text) : {};
    const details = Array.isArray(body.details)
      ? body.details.filter((line: unknown) => typeof line === "string" && line.trim())
      : [];
    if (details.length > 0) {
      return details.join("\n");
    }
    if (typeof body.message === "string" && body.message.trim()) {
      return body.message;
    }
  } catch {
    /* not JSON */
  }
  const plain = text.trim();
  if (plain && !plain.startsWith("<")) {
    return plain;
  }
  return "Não foi possível conectar ao servidor.";
}

const API_BASE_URL = String(import.meta.env.VITE_API_URL || "").replace(/\/+$/, "");

function isAdminApiPath(path: string): boolean {
  return path.startsWith("/api/admin") || path.startsWith("/api/platform");
}

export function apiUrl(path: string): string {
  return `${API_BASE_URL}${path}`;
}

export function buildApiHeaders(
  path: string,
  options: { headers?: HeadersInit; idempotencyKey?: string } = {}
): Headers {
  const headers = new Headers(options.headers);
  headers.delete("Authorization");
  if (!headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (isAdminApiPath(path)) {
    const token = getToken();
    if (token) {
      headers.set("Authorization", `Bearer ${token}`);
    }
  }
  if (options.idempotencyKey) {
    headers.set("Idempotency-Key", options.idempotencyKey);
  }
  return headers;
}

export async function api<T>(
  path: string,
  options: RequestInit & { idempotencyKey?: string } = {}
): Promise<{ status: number; data: T }> {
  const { idempotencyKey, headers: inputHeaders, ...rest } = options;
  const headers = buildApiHeaders(path, { headers: inputHeaders, idempotencyKey });
  const res = await fetch(apiUrl(path), { ...rest, headers });
  if (!res.ok) {
    applyAdminUnauthorized(path, res.status);
    throw Object.assign(new Error(await parseError(res)), { status: res.status });
  }
  if (res.status === 204 || res.headers.get("content-length") === "0") {
    return { status: res.status, data: undefined as T };
  }
  const text = await res.text();
  try {
    const data = (text ? JSON.parse(text) : undefined) as T;
    return { status: res.status, data };
  } catch {
    throw new Error("Resposta inválida do servidor.");
  }
}

export function publicApiFor(slug?: string) {
  const base = slug ? `/api/public/stores/${encodeURIComponent(slug)}` : "/api/public";
  return {
    store: () => api<Store>(`${base}/store`),
    catalog: () => api<Catalog>(`${base}/catalog`),
    previewOrder: (body: unknown) =>
      api<ServerOrderTotals>(`${base}/order-preview`, {
        method: "POST",
        body: JSON.stringify(body),
      }),
    createOrder: (body: unknown, key: string) =>
      api<PublicOrder>(`${base}/orders`, {
        method: "POST",
        body: JSON.stringify(body),
        idempotencyKey: key,
      }),
    order: (orderDate: string, code: string) =>
      api<PublicOrder>(`${base}/orders/${orderDate}/${code}`),
  };
}

export const publicApi = publicApiFor();

export const authApi = {
  login: (email: string, password: string) =>
    api<{ token: string }>("/api/auth/login", {
      method: "POST",
      body: JSON.stringify({ email, password }),
    }),
};

export type AdminApi = ReturnType<typeof adminApiFor>;

export function adminApiFor(slug?: string): {
  categories: () => Promise<{ status: number; data: any[] }>;
  saveCategory: (body: unknown, id?: number) => Promise<{ status: number; data: any }>;
  deleteCategory: (id: number) => Promise<{ status: number; data: any }>;
  products: () => Promise<{ status: number; data: any[] }>;
  saveProduct: (body: unknown, id?: number) => Promise<{ status: number; data: any }>;
  patchProduct: (id: number, body: unknown) => Promise<{ status: number; data: any }>;
  deleteProduct: (id: number) => Promise<{ status: number; data: any }>;
  uploadImage: (id: number, file: File) => Promise<any>;
  extras: () => Promise<{ status: number; data: any[] }>;
  saveExtra: (body: unknown, id?: number) => Promise<{ status: number; data: any }>;
  deleteExtra: (id: number) => Promise<{ status: number; data: any }>;
  discounts: () => Promise<{ status: number; data: any[] }>;
  saveDiscount: (body: unknown, id?: number) => Promise<{ status: number; data: any }>;
  patchDiscountActive: (id: number, active: boolean) => Promise<{ status: number; data: any }>;
  deleteDiscount: (id: number) => Promise<{ status: number; data: any }>;
  settings: () => Promise<{ status: number; data: any }>;
  saveSettings: (body: unknown) => Promise<{ status: number; data: any }>;
  setStoreOpen: (open: boolean) => Promise<{ status: number; data: any }>;
  orders: () => Promise<{ status: number; data: any[] }>;
  order: (id: number) => Promise<{ status: number; data: any }>;
  patchStatus: (id: number, status: string) => Promise<{ status: number; data: any }>;
  patchPayment: (id: number, paid: boolean) => Promise<{ status: number; data: any }>;
  dashboard: (from: string, to: string) => Promise<{ status: number; data: SalesDashboard }>;
  historyPreview: (from: string, to: string) => Promise<{ status: number; data: { from: string; to: string; count: number } }>;
  historyExport: (from: string, to: string) => Promise<Blob>;
  historyClear: (from: string, to: string) => Promise<{ status: number; data: { deleted: number } }>;
  memberships: () => Promise<{ status: number; data: { slug: string; tradeName: string; status: string }[] }>;
  account: () => Promise<{ status: number; data: { email: string } }>;
  changeEmail: (email: string, currentPassword: string) => Promise<{ status: number; data: void }>;
  changePassword: (currentPassword: string, newPassword: string) => Promise<{ status: number; data: void }>;
} {
  const root = slug ? `/api/admin/stores/${encodeURIComponent(slug)}` : "/api/admin";
  return {
  categories: () => api<any[]>(`${root}/categories`),
  saveCategory: (body: unknown, id?: number) =>
    api(id ? `${root}/categories/${id}` : `${root}/categories`, {
      method: id ? "PUT" : "POST",
      body: JSON.stringify(body),
    }),
  deleteCategory: (id: number) => api(`${root}/categories/${id}`, { method: "DELETE" }),
  products: () => api<any[]>(`${root}/products`),
  saveProduct: (body: unknown, id?: number) =>
    api(id ? `${root}/products/${id}` : `${root}/products`, {
      method: id ? "PUT" : "POST",
      body: JSON.stringify(body),
    }),
  patchProduct: (id: number, body: unknown) =>
    api(`${root}/products/${id}`, { method: "PATCH", body: JSON.stringify(body) }),
  deleteProduct: (id: number) => api(`${root}/products/${id}`, { method: "DELETE" }),
  uploadImage: async (id: number, file: File) => {
    const headers = new Headers();
    const token = getToken();
    if (token) {
      headers.set("Authorization", `Bearer ${token}`);
    }
    const form = new FormData();
    form.append("file", file);
    const path = `${root}/products/${id}/image`;
    const res = await fetch(`${API_BASE_URL}${path}`, {
      method: "POST",
      headers,
      body: form,
    });
    if (!res.ok) {
      applyAdminUnauthorized(path, res.status);
      throw Object.assign(new Error(await parseError(res)), { status: res.status });
    }
    return res.json();
  },
  extras: () => api<any[]>(`${root}/extras`),
  saveExtra: (body: unknown, id?: number) =>
    api(id ? `${root}/extras/${id}` : `${root}/extras`, {
      method: id ? "PUT" : "POST",
      body: JSON.stringify(body),
    }),
  deleteExtra: (id: number) => api(`${root}/extras/${id}`, { method: "DELETE" }),
  discounts: () => api<any[]>(`${root}/discounts`),
  saveDiscount: (body: unknown, id?: number) =>
    api(id ? `${root}/discounts/${id}` : `${root}/discounts`, {
      method: id ? "PUT" : "POST",
      body: JSON.stringify(body),
    }),
  patchDiscountActive: (id: number, active: boolean) =>
    api(`${root}/discounts/${id}/active`, {
      method: "PATCH",
      body: JSON.stringify({ active }),
    }),
  deleteDiscount: (id: number) => api(`${root}/discounts/${id}`, { method: "DELETE" }),
  settings: () => api<any>(`${root}/settings`),
  saveSettings: (body: unknown) =>
    api(`${root}/settings`, { method: "PUT", body: JSON.stringify(body) }),
  setStoreOpen: (open: boolean) =>
    api<any>(`${root}/settings/open`, { method: "PATCH", body: JSON.stringify({ open }) }),
  orders: () => api<any[]>(`${root}/orders`),
  order: (id: number) => api<any>(`${root}/orders/${id}`),
  patchStatus: (id: number, status: string) =>
    api(`${root}/orders/${id}/status`, { method: "PATCH", body: JSON.stringify({ status }) }),
  patchPayment: (id: number, paid: boolean) =>
    api(`${root}/orders/${id}/payment`, { method: "PATCH", body: JSON.stringify({ paid }) }),
  dashboard: (from: string, to: string) =>
    api<SalesDashboard>(`${root}/dashboard?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`),
  historyPreview: (from: string, to: string) =>
    api<{ from: string; to: string; count: number }>(
      `${root}/history/preview?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`
    ),
  historyExport: (from: string, to: string) =>
    adminBlob(`${root}/history/export?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`),
  historyClear: (from: string, to: string) =>
    api<{ deleted: number }>(
      `${root}/history?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}&confirm=true`,
      { method: "DELETE" }
    ),
  memberships: () =>
    api<{ slug: string; tradeName: string; status: string }[]>("/api/admin/stores"),
  account: () => api<{ email: string }>("/api/admin/account"),
  changeEmail: (email: string, currentPassword: string) =>
    api<void>("/api/admin/account/email", {
      method: "PATCH",
      body: JSON.stringify({ email, currentPassword }),
    }),
  changePassword: (currentPassword: string, newPassword: string) =>
    api<void>("/api/admin/account/password", {
      method: "PATCH",
      body: JSON.stringify({ currentPassword, newPassword }),
    }),
  };
}

export const adminApi = adminApiFor();

export type PlatformStoreCreated = PlatformStore & {
  ownerEmail: string;
  inviteExpiresAt: string;
  inviteUrl: string;
  catalogUrl: string;
};

export type PlatformStore = {
  id: number;
  tradeName: string;
  slug: string;
  status: "ACTIVE" | "SUSPENDED";
  createdAt: string;
  legacy: boolean;
  adminCount: number;
};

export type PlatformOverview = {
  totalStores: number;
  activeStores: number;
  suspendedStores: number;
  legacyStores: number;
};

export type PlatformStorePage = {
  items: PlatformStore[];
  total: number;
  page: number;
  size: number;
  counts: PlatformOverview;
};

export type PlatformMember = {
  userId: number;
  email: string | null;
  role: string;
  enabled: boolean;
  linkedAt: string;
};

export const platformApi = {
  overview: () => api<PlatformOverview>("/api/platform/overview"),
  stores: (params: { q?: string; status?: string; page?: number; size?: number } = {}) => {
    const query = new URLSearchParams();
    if (params.q) {
      query.set("q", params.q);
    }
    if (params.status) {
      query.set("status", params.status);
    }
    query.set("page", String(params.page ?? 0));
    query.set("size", String(params.size ?? 20));
    return api<PlatformStorePage>(`/api/platform/stores?${query.toString()}`);
  },
  store: (id: number) => api<PlatformStore>(`/api/platform/stores/${id}`),
  createStore: (body: {
    tradeName: string;
    slug: string;
    whatsappE164: string;
    address: string;
    ownerEmail: string;
  }) => api<PlatformStoreCreated>("/api/platform/stores", { method: "POST", body: JSON.stringify(body) }),
  updateStore: (id: number, body: { tradeName: string; slug: string }) =>
    api<PlatformStore>(`/api/platform/stores/${id}`, { method: "PATCH", body: JSON.stringify(body) }),
  activateStore: (id: number) => api<PlatformStore>(`/api/platform/stores/${id}/activate`, { method: "POST" }),
  suspendStore: (id: number) => api<PlatformStore>(`/api/platform/stores/${id}/suspend`, { method: "POST" }),
  members: (id: number) => api<PlatformMember[]>(`/api/platform/stores/${id}/members`),
  addMember: (id: number, email: string) =>
    api<PlatformMember>(`/api/platform/stores/${id}/members`, {
      method: "POST",
      body: JSON.stringify({ email }),
    }),
  removeMember: (id: number, userId: number, confirmLastMembership = false) =>
    api<void>(
      `/api/platform/stores/${id}/members/${userId}?confirmLastMembership=${confirmLastMembership}`,
      { method: "DELETE" }
    ),
  invites: (id: number) => api<PlatformInvite[]>(`/api/platform/stores/${id}/invites`),
  createInvite: (id: number, email: string) =>
    api<PlatformInviteCreated>(`/api/platform/stores/${id}/invites`, {
      method: "POST",
      body: JSON.stringify({ email }),
    }),
  revokeInvite: (id: number, inviteId: number) =>
    api<void>(`/api/platform/stores/${id}/invites/${inviteId}`, { method: "DELETE" }),
};

export type PlatformInvite = {
  id: number;
  email: string;
  createdAt: string;
  expiresAt: string;
  usedAt: string | null;
  revokedAt: string | null;
  status: "PENDING" | "EXPIRED" | "USED" | "REVOKED" | "INVALID";
};

export type PlatformInviteCreated = PlatformInvite & { inviteUrl: string };

export type InviteValidation = {
  status: PlatformInvite["status"];
  email: string | null;
  storeName: string | null;
};

export const inviteApi = {
  validate: (token: string) =>
    api<InviteValidation>("/api/public/invites/validate", {
      method: "POST",
      body: JSON.stringify({ token }),
    }),
  accept: (token: string, password: string) =>
    api<{ email: string; storeSlug: string; createdAccount: boolean }>("/api/public/invites/accept", {
      method: "POST",
      body: JSON.stringify({ token, password }),
    }),
};

async function adminBlob(path: string): Promise<Blob> {
  const headers = new Headers();
  const token = getToken();
  if (token) {
    headers.set("Authorization", `Bearer ${token}`);
  }
  const res = await fetch(`${API_BASE_URL}${path}`, { headers });
  if (!res.ok) {
    applyAdminUnauthorized(path, res.status);
    throw Object.assign(new Error(await parseError(res)), { status: res.status });
  }
  const bytes = await res.arrayBuffer();
  return xlsxBlobFromResponse(res.headers.get("content-type"), bytes);
}
