import { FormEvent, useEffect, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { MIN_ADMIN_PASSWORD_LENGTH, validateNewPassword } from "../../adminAccount";
import { inviteApi, type InviteValidation } from "../../api";
import { AdminLogo } from "../../components/AdminShell";
import "../../admin-ui.css";

export default function InviteAcceptPage() {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [token] = useState(() => params.get("token") ?? "");
  const [validation, setValidation] = useState<InviteValidation | null>(null);
  const [password, setPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [done, setDone] = useState<"created" | "linked" | null>(null);

  useEffect(() => {
    if (params.get("token")) {
      navigate("/convite/aceitar", { replace: true });
    }
  }, [navigate, params]);

  useEffect(() => {
    if (!token) {
      setValidation({ status: "INVALID", email: null, storeName: null });
      setLoading(false);
      return;
    }
    inviteApi
      .validate(token)
      .then((response) => setValidation(response.data))
      .catch(() => setValidation({ status: "INVALID", email: null, storeName: null }))
      .finally(() => setLoading(false));
  }, [token]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (saving || !token) {
      return;
    }
    const passwordError = validateNewPassword(password, confirmation);
    if (passwordError) {
      setError(passwordError);
      return;
    }
    setSaving(true);
    setError("");
    try {
      const { data } = await inviteApi.accept(token, password);
      setDone(data.createdAccount ? "created" : "linked");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Não foi possível aceitar o convite.");
    } finally {
      setSaving(false);
    }
  }

  if (loading) {
    return (
      <div className="admin-app admin-login">
        <AdminLogo prominent />
        <p className="muted">Validando convite...</p>
      </div>
    );
  }

  return (
    <div className="admin-app admin-login">
      <AdminLogo prominent />
      <div className="card-surface w-full max-w-sm space-y-4 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.14em] text-mist">Acesso da loja</p>
        <h1 className="section-title text-xl">Convite da loja</h1>
        {done ? (
          <>
            <p>
              {done === "created"
                ? "Conta criada. Entre no painel com o e-mail do convite."
                : "Acesso vinculado. Entre no painel com a senha da sua conta."}
            </p>
            <Link className="btn-primary inline-flex" to="/admin/login">
              Entrar
            </Link>
          </>
        ) : validation?.status !== "PENDING" ? (
          <p className="admin-alert admin-alert-error" role="alert">{statusMessage(validation?.status)}</p>
        ) : (
          <form onSubmit={onSubmit} className="space-y-3">
            <p className="text-sm muted">
              {validation.storeName ? `${validation.storeName} · ` : ""}
              {validation.email}
            </p>
            <label className="block space-y-1 text-sm">
              E-mail
              <input className="field-input" value={validation.email ?? ""} readOnly />
            </label>
            <label className="block space-y-1 text-sm">
              Senha
              <input
                className="field-input"
                type="password"
                autoComplete="new-password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                minLength={MIN_ADMIN_PASSWORD_LENGTH}
              />
            </label>
            <label className="block space-y-1 text-sm">
              Confirmar senha
              <input
                className="field-input"
                type="password"
                autoComplete="new-password"
                value={confirmation}
                onChange={(e) => setConfirmation(e.target.value)}
              />
            </label>
            {error && <p className="admin-alert admin-alert-error" role="alert">{error}</p>}
            <button className="btn-primary w-full" disabled={saving}>
              {saving ? "Salvando..." : "Criar acesso"}
            </button>
          </form>
        )}
      </div>
    </div>
  );
}

function statusMessage(status?: InviteValidation["status"]) {
  if (status === "EXPIRED") {
    return "Este convite expirou.";
  }
  if (status === "USED") {
    return "Este convite já foi utilizado.";
  }
  if (status === "REVOKED") {
    return "Este convite foi revogado.";
  }
  return "Convite inválido.";
}