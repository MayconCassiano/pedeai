import { Link, Navigate, Outlet, useLocation } from "react-router-dom";
import { tokenRole } from "../../adminAuth";
import { loginPathFor } from "../../adminPaths";
import AdminShell, { AdminLogo } from "../../components/AdminShell";
import { getToken } from "../../api";
import "../../admin-ui.css";

export default function PlatformLayout() {
  const location = useLocation();
  if (!getToken()) {
    return <Navigate to={loginPathFor(location.pathname)} replace />;
  }
  if (tokenRole() !== "PLATFORM_ADMIN") {
    return (
      <div className="admin-app admin-login">
        <AdminLogo prominent />
        <section className="card-surface w-full max-w-lg space-y-3 p-6">
          <h1 className="section-title">Painel do proprietário</h1>
          <p>Este painel é exclusivo do proprietário da plataforma.</p>
          <p className="muted text-sm">Uma conta de loja ou o administrador legado não acessa esta área.</p>
          <Link className="btn-secondary" to="/admin">Voltar ao painel da loja</Link>
        </section>
      </div>
    );
  }
  return (
    <AdminShell
      brand="PedeAí Plataforma"
      title="Proprietário do SaaS"
      items={[{ to: "/admin/plataforma", end: true, label: "Estabelecimentos", icon: "home" }]}
    >
      <Outlet />
    </AdminShell>
  );
}