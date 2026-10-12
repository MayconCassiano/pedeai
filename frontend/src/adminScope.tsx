import { createContext, useContext, useMemo } from "react";
import { Outlet, useParams } from "react-router-dom";
import { adminApi, adminApiFor, type AdminApi } from "./api";

type AdminScopeValue = {
  slug?: string;
  api: AdminApi;
};

const AdminScopeContext = createContext<AdminScopeValue>({ api: adminApi });

export function AdminScope() {
  const { slug } = useParams();
  const value = useMemo<AdminScopeValue>(() => ({ slug, api: adminApiFor(slug) }), [slug]);
  return (
    <AdminScopeContext.Provider value={value}>
      <Outlet />
    </AdminScopeContext.Provider>
  );
}

export function useAdminScope() {
  return useContext(AdminScopeContext);
}

export function useAdminApi() {
  return useAdminScope().api;
}
