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
  return path.startsWith("/api/admin");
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

export const publicApi = {
  store: () => api<Store>("/api/public/store"),
  catalog: () => api<Catalog>("/api/public/catalog"),
  previewOrder: (body: unknown) =>
    api<ServerOrderTotals>("/api/public/order-preview", {
      method: "POST",
      body: JSON.stringify(body),
    }),
  createOrder: (body: unknown, key: string) =>
    api<PublicOrder>("/api/public/orders", {
      method: "POST",
      body: JSON.stringify(body),
      idempotencyKey: key,
    }),
  order: (orderDate: string, code: string) =>
    api<PublicOrder>(`/api/public/orders/${orderDate}/${code}`),
};

export const authApi = {
  login: (email: string, password: string) =>
    api<{ token: string }>("/api/auth/login", {
      method: "POST",
      body: JSON.stringify({ email, password }),
    }),
};

export const adminApi = {
  categories: () => api<any[]>("/api/admin/categories"),
  saveCategory: (body: unknown, id?: number) =>
    api(id ? `/api/admin/categories/${id}` : "/api/admin/categories", {
      method: id ? "PUT" : "POST",
      body: JSON.stringify(body),
    }),
  deleteCategory: (id: number) => api(`/api/admin/categories/${id}`, { method: "DELETE" }),
  products: () => api<any[]>("/api/admin/products"),
  saveProduct: (body: unknown, id?: number) =>
    api(id ? `/api/admin/products/${id}` : "/api/admin/products", {
      method: id ? "PUT" : "POST",
      body: JSON.stringify(body),
    }),
  patchProduct: (id: number, body: unknown) =>
    api(`/api/admin/products/${id}`, { method: "PATCH", body: JSON.stringify(body) }),
  deleteProduct: (id: number) => api(`/api/admin/products/${id}`, { method: "DELETE" }),
  uploadImage: async (id: number, file: File) => {
    const headers = new Headers();
    const token = getToken();
    if (token) {
      headers.set("Authorization", `Bearer ${token}`);
    }
    const form = new FormData();
    form.append("file", file);
    const res = await fetch(`${API_BASE_URL}/api/admin/products/${id}/image`, {
      method: "POST",
      headers,
      body: form,
    });
    if (!res.ok) {
      applyAdminUnauthorized(`/api/admin/products/${id}/image`, res.status);
      throw Object.assign(new Error(await parseError(res)), { status: res.status });
    }
    return res.json();
  },
  extras: () => api<any[]>("/api/admin/extras"),
  saveExtra: (body: unknown, id?: number) =>
    api(id ? `/api/admin/extras/${id}` : "/api/admin/extras", {
      method: id ? "PUT" : "POST",
      body: JSON.stringify(body),
    }),
  deleteExtra: (id: number) => api(`/api/admin/extras/${id}`, { method: "DELETE" }),
  discounts: () => api<any[]>("/api/admin/discounts"),
  saveDiscount: (body: unknown, id?: number) =>
    api(id ? `/api/admin/discounts/${id}` : "/api/admin/discounts", {
      method: id ? "PUT" : "POST",
      body: JSON.stringify(body),
    }),
  patchDiscountActive: (id: number, active: boolean) =>
    api(`/api/admin/discounts/${id}/active`, {
      method: "PATCH",
      body: JSON.stringify({ active }),
    }),
  deleteDiscount: (id: number) => api(`/api/admin/discounts/${id}`, { method: "DELETE" }),
  settings: () => api<any>("/api/admin/settings"),
  saveSettings: (body: unknown) =>
    api("/api/admin/settings", { method: "PUT", body: JSON.stringify(body) }),
  setStoreOpen: (open: boolean) =>
    api<any>("/api/admin/settings/open", { method: "PATCH", body: JSON.stringify({ open }) }),
  orders: () => api<any[]>("/api/admin/orders"),
  order: (id: number) => api<any>(`/api/admin/orders/${id}`),
  patchStatus: (id: number, status: string) =>
    api(`/api/admin/orders/${id}/status`, { method: "PATCH", body: JSON.stringify({ status }) }),
  patchPayment: (id: number, paid: boolean) =>
    api(`/api/admin/orders/${id}/payment`, { method: "PATCH", body: JSON.stringify({ paid }) }),
  dashboard: (from: string, to: string) =>
    api<SalesDashboard>(`/api/admin/dashboard?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`),
  historyPreview: (from: string, to: string) =>
    api<{ from: string; to: string; count: number }>(
      `/api/admin/history/preview?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`
    ),
  historyExport: (from: string, to: string) =>
    adminBlob(`/api/admin/history/export?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`),
  historyClear: (from: string, to: string) =>
    api<{ deleted: number }>(
      `/api/admin/history?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}&confirm=true`,
      { method: "DELETE" }
    ),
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
