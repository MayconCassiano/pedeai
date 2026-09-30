import { Navigate, NavLink, Outlet } from "react-router-dom";
import { getToken, setToken } from "../../api";
import { AdminOrderMonitorProvider, useAdminOrderMonitor } from "./AdminOrderMonitor";

export default function AdminLayout() {
  if (!getToken()) {
    return <Navigate to="/admin/login" replace />;
  }
  return (
    <AdminOrderMonitorProvider>
      <AdminChrome />
    </AdminOrderMonitorProvider>
  );
}

function AdminChrome() {
  const { soundOn, enableSound, disableSound } = useAdminOrderMonitor();
  const link = ({ isActive }: { isActive: boolean }) =>
    `rounded-lg px-3 py-1.5 text-sm transition ${
      isActive ? "bg-ember text-white" : "text-mist hover:bg-coal hover:text-cream"
    }`;
  return (
    <div className="page-shell min-h-screen">
      <header className="site-header">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-4 py-4">
          <strong className="text-cream">
            <span className="text-ember">●</span> Admin
          </strong>
          <nav className="flex flex-wrap items-center gap-2">
            <NavLink to="/admin/dashboard" className={link}>
              Dashboard
            </NavLink>
            <NavLink to="/admin" end className={link}>
              Pedidos
            </NavLink>
            <NavLink to="/admin/categorias" className={link}>
              Categorias
            </NavLink>
            <NavLink to="/admin/produtos" className={link}>
              Cadastrar produtos
            </NavLink>
            <NavLink to="/admin/disponibilidade" className={link}>
              Disponibilidade
            </NavLink>
            <NavLink to="/admin/adicionais" className={link}>
              Adicionais
            </NavLink>
            <NavLink to="/admin/descontos" className={link}>
              Descontos
            </NavLink>
            <NavLink to="/admin/configuracoes" className={link}>
              Configurações
            </NavLink>
            <button
              type="button"
              className={`rounded-lg border px-3 py-1.5 text-sm ${
                soundOn
                  ? "border-gold/40 text-gold"
                  : "border-white/10 text-cream/80 hover:border-gold/30 hover:text-cream"
              }`}
              onClick={() => {
                if (soundOn) {
                  disableSound();
                } else {
                  void enableSound();
                }
              }}
            >
              {soundOn ? "🔔 Som ativado" : "🔔 Ativar som"}
            </button>
            <button
              className="rounded-lg px-3 py-1.5 text-sm text-cheese/90 hover:text-cheese"
              onClick={() => {
                setToken(null);
                window.location.href = "/admin/login";
              }}
            >
              Sair
            </button>
          </nav>
        </div>
      </header>
      <main className="mx-auto max-w-6xl px-4 py-8 text-cream">
        <Outlet />
      </main>
    </div>
  );
}
