import { createContext, useContext, useMemo } from "react";
import { Outlet, useParams } from "react-router-dom";
import { publicApiFor } from "./api";

type PublicClient = ReturnType<typeof publicApiFor>;

type CustomerScopeValue = {
  slug?: string;
  href: (path: string) => string;
  api: PublicClient;
};

const CustomerScopeContext = createContext<CustomerScopeValue | null>(null);

export function customerHref(slug: string | undefined, path: string) {
  const normalized = path.startsWith("/") ? path : `/${path}`;
  if (!slug) {
    return normalized;
  }
  return normalized === "/" ? `/loja/${slug}` : `/loja/${slug}${normalized}`;
}

export function orderCacheKey(slug: string | undefined, orderDate: string, code: string) {
  return slug
    ? `hamburgueria.order.${slug}.${orderDate}.${code}`
    : `hamburgueria.order.${orderDate}.${code}`;
}

export function CustomerScope() {
  const { slug } = useParams();
  const value = useMemo<CustomerScopeValue>(
    () => ({
      slug,
      href: (path: string) => customerHref(slug, path),
      api: publicApiFor(slug),
    }),
    [slug]
  );
  return (
    <CustomerScopeContext.Provider value={value}>
      <Outlet />
    </CustomerScopeContext.Provider>
  );
}

export function useCustomerScope(): CustomerScopeValue {
  return (
    useContext(CustomerScopeContext) ?? {
      href: (path: string) => customerHref(undefined, path),
      api: publicApiFor(),
    }
  );
}
