import { FormEvent, useState } from "react";
import { useNavigate } from "react-router-dom";
import { authApi, setToken } from "../../api";

export default function AdminLogin() {
  const navigate = useNavigate();
  const [email, setEmail] = useState("admin@hamburgueria.local");
  const [password, setPassword] = useState("admin123");
  const [error, setError] = useState("");

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    try {
      const { data } = await authApi.login(email, password);
      setToken(data.token);
      navigate("/admin");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Falha no login");
    }
  }

  return (
    <div className="page-shell flex min-h-screen items-center justify-center px-4">
      <form onSubmit={onSubmit} className="card-surface w-full max-w-sm space-y-4 p-6">
        <h1 className="section-title text-xl">Área administrativa</h1>
        <input className="field-input" value={email} onChange={(e) => setEmail(e.target.value)} />
        <input
          type="password"
          className="field-input"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
        {error && <p className="text-flame">{error}</p>}
        <button className="btn-primary w-full">Entrar</button>
      </form>
    </div>
  );
}
