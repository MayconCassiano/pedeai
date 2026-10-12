import { FormEvent, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { authApi, adminApi, setToken } from "../../api";
import { validateAdminEmail } from "../../adminAccount";
import { consumeAdminNotice, loginErrorMessage, tokenRole } from "../../adminAuth";
import { isPlatformAdminPath, safeAdminNext } from "../../adminPaths";
import { AdminLogo } from "../../components/AdminShell";
import "../../admin-ui.css";

export default function AdminLogin() {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const requestedNext = safeAdminNext(params.get("next"));
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [sending, setSending] = useState(false);
  const [notice, setNotice] = useState(() => consumeAdminNotice());

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (sending) {
      return;
    }
    setError("");
    setNotice("");
    const emailError = validateAdminEmail(email);
    if (emailError) {
      setError(emailError);
      return;
    }
    setSending(true);
    try {
      const { data } = await authApi.login(email, password);
      setToken(data.token);
      const role = tokenRole(data.token);
      if (role === "PLATFORM_ADMIN") {
        navigate(requestedNext && isPlatformAdminPath(requestedNext) ? requestedNext : "/admin/plataforma");
        return;
      }
      if (requestedNext && isPlatformAdminPath(requestedNext)) {
        navigate(requestedNext);
        return;
      }
      if (role === "STORE_ADMIN") {
        try {
          const stores = await adminApi.memberships();
          if (stores.data.length === 1) {
            navigate(`/admin/loja/${stores.data[0].slug}`);
          } else {
            navigate("/admin/lojas");
          }
        } catch {
          navigate("/admin/lojas");
        }
        return;
      }
      navigate("/admin");
    } catch (err) {
      const status = err && typeof err === "object" && "status" in err ? Number(err.status) : 0;
      setError(loginErrorMessage(status, err instanceof Error ? err.message : "Falha no login"));
    } finally {
      setSending(false);
    }
  }

  return (
    <div className="admin-app admin-login">
      <div className="admin-login-aside">
        <h1 className="admin-login-logo">
          <AdminLogo prominent />
        </h1>
        <p>Gestão da plataforma e das lojas, com pedidos, cardápio e configurações no mesmo painel.</p>
      </div>
      <form onSubmit={onSubmit} className="card-surface w-full max-w-sm space-y-4 p-6">
        <h2 className="section-title text-xl">Acesso administrativo</h2>
        <p className="text-sm muted">Use o e-mail e a senha da sua conta. Não é necessário criar conta de cliente.</p>
        <label className="block space-y-1 text-sm text-cream/90">
          E-mail
          <input
            className="field-input"
            type="email"
            autoComplete="username"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
          />
        </label>
        <label className="block space-y-1 text-sm text-cream/90">
          Senha
          <input
            type="password"
            className="field-input"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </label>
        {notice && <p className="admin-alert admin-alert-ok" role="status">{notice}</p>}
        {error && <p className="admin-alert admin-alert-error" role="alert">{error}</p>}
        <button className="btn-primary w-full" disabled={sending}>
          {sending ? "Entrando..." : "Entrar"}
        </button>
      </form>
    </div>
  );
}
