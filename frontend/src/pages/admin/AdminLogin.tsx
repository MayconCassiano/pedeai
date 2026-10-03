import { FormEvent, useState } from "react";
import { useNavigate } from "react-router-dom";
import { authApi, setToken } from "../../api";
import { validateAdminEmail } from "../../adminAccount";
import { consumeAdminNotice, loginErrorMessage } from "../../adminAuth";

export default function AdminLogin() {
  const navigate = useNavigate();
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
      navigate("/admin");
    } catch (err) {
      const status = err && typeof err === "object" && "status" in err ? Number(err.status) : 0;
      setError(loginErrorMessage(status, err instanceof Error ? err.message : "Falha no login"));
    } finally {
      setSending(false);
    }
  }

  return (
    <div className="page-shell flex min-h-screen items-center justify-center px-4">
      <form onSubmit={onSubmit} className="card-surface w-full max-w-sm space-y-4 p-6">
        <h1 className="section-title text-xl">Área administrativa</h1>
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
        {notice && <p className="text-cheese">{notice}</p>}
        {error && <p className="text-flame">{error}</p>}
        <button className="btn-primary w-full" disabled={sending}>
          {sending ? "Entrando..." : "Entrar"}
        </button>
      </form>
    </div>
  );
}
