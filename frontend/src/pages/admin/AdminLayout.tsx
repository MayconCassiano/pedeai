import { Navigate, NavLink, Outlet } from "react-router-dom";
import { getToken, setToken } from "../../api";

export default function AdminLayout() {
  if (!getToken()) {
    return <Navigate to="/admin/login" replace />;
  }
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
          <nav className="flex flex-wrap gap-2">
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
            <NavLink to="/admin/configuracoes" className={link}>
              Configurações
            </NavLink>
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
