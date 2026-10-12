import { useEffect, useState } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { tokenRole } from "../../adminAuth";
import { adminApi, getToken } from "../../api";
import { AdminLogo } from "../../components/AdminShell";
import "../../admin-ui.css";

type StoreLink = { slug: string; tradeName: string; status: string };

export default function AdminStorePicker() {
  const navigate = useNavigate();
  const [stores, setStores] = useState<StoreLink[] | null>(null);
  const [error, setError] = useState("");

  useEffect(() => {
    if (!getToken()) {
      return;
    }
    adminApi
      .memberships()
      .then((response) => {
        if (response.data.length === 1) {
          navigate(`/admin/loja/${response.data[0].slug}`, { replace: true });
          return;
        }
        setStores(response.data);
      })
      .catch(() => {
        if (tokenRole() === "STORE_ADMIN") {
          setError("Não foi possível carregar as lojas.");
          return;
        }
        navigate("/admin", { replace: true });
      });
  }, [navigate]);

  if (!getToken()) {
    return <Navigate to="/admin/login" replace />;
  }
  if (error) {
    return (
      <div className="admin-app admin-login">
        <AdminLogo prominent />
        <p className="admin-alert admin-alert-error m-4">{error}</p>
      </div>
    );
  }
  if (!stores) {
    return (
      <div className="admin-app admin-login">
        <AdminLogo prominent />
        <p className="admin-empty loading-pulse">Carregando lojas...</p>
      </div>
    );
  }
  if (stores.length === 0) {
    return (
      <div className="admin-app admin-login">
        <AdminLogo prominent />
        <p className="admin-empty">Nenhuma loja vinculada a este usuário.</p>
      </div>
    );
  }

  return (
    <div className="admin-app min-h-screen">
      <main className="admin-content max-w-xl">
        <AdminLogo prominent />
        <h1 className="section-title mt-6 text-2xl">Escolha a loja</h1>
        <p className="mt-2 text-sm muted">Selecione o estabelecimento que você vai administrar nesta sessão.</p>
        <ul className="mt-6 space-y-3">
          {stores.map((store) => (
            <li key={store.slug}>
              <button
                type="button"
                className="card-surface w-full px-4 py-3 text-left"
                onClick={() => navigate(`/admin/loja/${store.slug}`)}
              >
                <span className="font-semibold">{store.tradeName}</span>
                <span className="mt-1 block text-sm muted">{store.slug}</span>
              </button>
            </li>
          ))}
        </ul>
      </main>
    </div>
  );
}
