import { useEffect, useState, type ReactNode } from "react";
import { Navigate, Outlet } from "react-router-dom";
import { useAdminScope } from "../../adminScope";
import AdminShell, { type AdminNavItem } from "../../components/AdminShell";
import { getToken } from "../../api";
import { tokenRole } from "../../adminAuth";
import { AdminOrderMonitorProvider, useAdminOrderMonitor } from "./AdminOrderMonitor";
import "../../admin-ui.css";

export default function AdminLayout() {
  const { slug } = useAdminScope();
  if (!getToken()) {
    return <Navigate to="/admin/login" replace />;
  }
  const role = tokenRole();
  if (role === "PLATFORM_ADMIN") {
    return <Navigate to="/admin/plataforma" replace />;
  }
  if (role === "STORE_ADMIN" && !slug) {
    return <Navigate to="/admin/lojas" replace />;
  }
  return (
    <StoreMembershipGate>
      <AdminOrderMonitorProvider>
        <AdminChrome />
      </AdminOrderMonitorProvider>
    </StoreMembershipGate>
  );
}

function StoreMembershipGate({ children }: { children: ReactNode }) {
  const { slug, api } = useAdminScope();
  const [allowed, setAllowed] = useState<boolean | null>(slug ? null : true);

  useEffect(() => {
    if (!slug) {
      setAllowed(true);
      return;
    }
    let cancelled = false;
    api
      .memberships()
      .then((response) => {
        if (!cancelled) {
          setAllowed(response.data.some((store) => store.slug === slug));
        }
      })
      .catch(() => {
        if (!cancelled) {
          setAllowed(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [api, slug]);

  if (allowed == null) {
    return (
      <div className="admin-app">
        <p className="admin-empty loading-pulse">Carregando loja...</p>
      </div>
    );
  }
  if (!allowed) {
    return (
      <div className="admin-app">
        <p className="admin-empty">Loja não encontrada</p>
      </div>
    );
  }
  return children;
}

function AdminChrome() {
  const { slug } = useAdminScope();
  const base = slug ? `/admin/loja/${slug}` : "/admin";
  const { soundOn, enableSound, disableSound } = useAdminOrderMonitor();
  const items: AdminNavItem[] = [
    { to: base, end: true, label: "Pedidos", icon: "orders", group: "Operação" },
    { to: `${base}/dashboard`, label: "Dashboard", icon: "chart", group: "Operação" },
    { to: `${base}/categorias`, label: "Categorias", icon: "layers", group: "Cardápio" },
    { to: `${base}/produtos`, label: "Produtos", icon: "box", group: "Cardápio" },
    { to: `${base}/disponibilidade`, label: "Disponibilidade", icon: "clock", group: "Cardápio" },
    { to: `${base}/adicionais`, label: "Adicionais", icon: "tag", group: "Cardápio" },
    { to: `${base}/descontos`, label: "Descontos", icon: "percent", group: "Cardápio" },
    { to: `${base}/configuracoes`, label: "Configurações", icon: "settings", group: "Loja" },
  ];
  return (
    <AdminShell
      brand="PedeAí Loja"
      title="Painel do estabelecimento"
      items={items}
      actions={
        <button
          type="button"
          className="admin-icon-btn"
          aria-pressed={soundOn}
          onClick={() => {
            if (soundOn) {
              disableSound();
            } else {
              void enableSound();
            }
          }}
        >
          {soundOn ? "Som ligado" : "Som"}
        </button>
      }
    >
      <Outlet />
    </AdminShell>
  );
}