import { FormEvent, useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import {
  platformApi,
  type PlatformInvite,
  type PlatformMember,
  type PlatformStore,
} from "../../api";
import { CatalogLinkPanel, PrivateInviteLink } from "../../components/StoreLinks";

export default function PlatformStorePage() {
  const params = useParams();
  const id = Number(params.id);
  const [store, setStore] = useState<PlatformStore | null>(null);
  const [members, setMembers] = useState<PlatformMember[]>([]);
  const [invites, setInvites] = useState<PlatformInvite[]>([]);
  const [tradeName, setTradeName] = useState("");
  const [slug, setSlug] = useState("");
  const [email, setEmail] = useState("");
  const [inviteEmail, setInviteEmail] = useState("");
  const [createdInviteUrl, setCreatedInviteUrl] = useState("");
  const [error, setError] = useState("");
  const [ok, setOk] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [confirmSuspend, setConfirmSuspend] = useState(false);
  const [pendingLastUserId, setPendingLastUserId] = useState<number | null>(null);

  async function refresh() {
    const [storeRes, memberRes, inviteRes] = await Promise.all([
      platformApi.store(id),
      platformApi.members(id),
      platformApi.invites(id),
    ]);
    setStore(storeRes.data);
    setTradeName(storeRes.data.tradeName);
    setSlug(storeRes.data.slug);
    setMembers(memberRes.data);
    setInvites(inviteRes.data);
  }

  useEffect(() => {
    if (!Number.isFinite(id) || id <= 0) {
      setError("Loja não encontrada");
      setLoading(false);
      return;
    }
    refresh()
      .catch((err) => setError(err instanceof Error ? err.message : "Não foi possível carregar a loja"))
      .finally(() => setLoading(false));
  }, [id]);

  async function onSave(e: FormEvent) {
    e.preventDefault();
    setSaving(true);
    setError("");
    setOk("");
    try {
      const { data } = await platformApi.updateStore(id, { tradeName, slug });
      setStore(data);
      setOk("Dados atualizados.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Não foi possível salvar");
    } finally {
      setSaving(false);
    }
  }

  async function changeStatus(next: "ACTIVE" | "SUSPENDED") {
    setError("");
    setOk("");
    try {
      const { data } =
        next === "ACTIVE" ? await platformApi.activateStore(id) : await platformApi.suspendStore(id);
      setStore(data);
      setConfirmSuspend(false);
      setOk(next === "ACTIVE" ? "Loja reativada." : "Loja suspensa. O catálogo público deixa de aparecer.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Não foi possível alterar o status");
    }
  }

  async function onAddMember(e: FormEvent) {
    e.preventDefault();
    setError("");
    setOk("");
    try {
      await platformApi.addMember(id, email);
      setEmail("");
      await refresh();
      setOk("Vínculo criado.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Não foi possível vincular o usuário");
    }
  }

  async function onCreateInvite(e: FormEvent) {
    e.preventDefault();
    setError("");
    setOk("");
    setCreatedInviteUrl("");
    try {
      const { data } = await platformApi.createInvite(id, inviteEmail);
      setInviteEmail("");
      setCreatedInviteUrl(data.inviteUrl);
      await refresh();
      setOk("Convite criado. Copie o link agora.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Não foi possível criar o convite");
    }
  }

  async function onRevokeInvite(inviteId: number) {
    setError("");
    setOk("");
    try {
      await platformApi.revokeInvite(id, inviteId);
      await refresh();
      setOk("Convite revogado.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Não foi possível revogar o convite");
    }
  }

  async function onRemoveMember(userId: number, confirmLast = false) {
    setError("");
    setOk("");
    try {
      await platformApi.removeMember(id, userId, confirmLast);
      setPendingLastUserId(null);
      await refresh();
      setOk("Vínculo removido.");
    } catch (err) {
      const message = err instanceof Error ? err.message : "Não foi possível remover o vínculo";
      if (message.includes("último vínculo")) {
        setPendingLastUserId(userId);
      }
      setError(message);
    }
  }

  if (loading) {
    return <p className="loading-pulse muted">Carregando loja...</p>;
  }
  if (!store) {
    return (
      <div className="space-y-4">
        <p className="text-flame">{error || "Loja não encontrada"}</p>
        <Link className="text-ember" to="/admin/plataforma">
          Voltar
        </Link>
      </div>
    );
  }

  return (
    <div className="space-y-8">
      <div>
        <Link className="inline-flex min-h-11 items-center text-sm text-ember" to="/admin/plataforma">
          ← Estabelecimentos
        </Link>
        <h1 className="section-title mt-3">{store.tradeName}</h1>
        <p className="mt-2 text-sm muted">
          {store.slug}
          <span className={`admin-badge ml-2 ${store.status === "ACTIVE" ? "admin-badge-ok" : "admin-badge-warn"}`}>
            {store.status === "ACTIVE" ? "Ativa" : "Suspensa"}
          </span>
          {store.legacy ? <span className="admin-badge admin-badge-muted ml-2">legada</span> : null}
        </p>
      </div>

      {error && <p className="admin-alert admin-alert-error" role="alert">{error}</p>}
      {ok && <p className="admin-alert admin-alert-ok" role="status">{ok}</p>}

      <form onSubmit={onSave} className="card-surface max-w-xl space-y-3 p-6">
        <h2 className="section-title text-lg">Dados da loja</h2>
        <label className="block space-y-1 text-sm">
          Nome comercial
          <input className="field-input" value={tradeName} onChange={(e) => setTradeName(e.target.value)} />
        </label>
        <label className="block space-y-1 text-sm">
          Slug
          <input
            className="field-input"
            value={slug}
            onChange={(e) => setSlug(e.target.value)}
            disabled={store.legacy}
          />
        </label>
        {store.legacy && <p className="text-sm muted">O slug da loja legada permanece fixo para não quebrar as rotas atuais.</p>}
        <button className="btn-primary" disabled={saving}>
          {saving ? "Salvando..." : "Salvar"}
        </button>
      </form>

      <section className="card-surface max-w-xl space-y-3 p-6">
        <h2 className="section-title text-lg">Status</h2>
        <p className="text-sm muted">
          A suspensão esconde a loja do público e preserva pedidos, produtos, vínculos e imagens.
        </p>
        {store.status === "ACTIVE" ? (
          confirmSuspend ? (
            <div className="flex flex-wrap gap-2">
              <button className="admin-btn-danger" onClick={() => void changeStatus("SUSPENDED")}>
                Confirmar suspensão
              </button>
              <button className="admin-btn-ghost" onClick={() => setConfirmSuspend(false)}>
                Cancelar
              </button>
            </div>
          ) : (
            <button className="admin-btn-danger" onClick={() => setConfirmSuspend(true)}>
              Suspender
            </button>
          )
        ) : (
          <button className="btn-primary" onClick={() => void changeStatus("ACTIVE")}>
            Reativar
          </button>
        )}
      </section>

      <section className="card-surface max-w-xl space-y-3 p-6">
        <h2 className="section-title text-lg">Administradores da loja</h2>
        <p className="text-sm muted">
          Somente usuários já existentes com papel de lojista. Esta tela não cria contas, não redefine senha e não
          promove ninguém a administrador global.
        </p>
        {members.length === 0 && <p className="text-sm muted">Nenhum administrador vinculado.</p>}
        <ul className="space-y-2 text-sm">
          {members.map((member) => (
            <li key={member.userId} className="flex items-center justify-between gap-3">
              <span>
                {member.email ?? "Usuário"}
                {!member.enabled && <span className="ml-2 text-flame">inativo</span>}
              </span>
              {pendingLastUserId === member.userId ? (
                <button className="text-flame" onClick={() => void onRemoveMember(member.userId, true)}>
                  Confirmar último vínculo
                </button>
              ) : (
                <button className="text-flame" onClick={() => void onRemoveMember(member.userId)}>
                  Remover
                </button>
              )}
            </li>
          ))}
        </ul>
        <form onSubmit={onAddMember} className="space-y-3">
          <label className="block space-y-1 text-sm">
            E-mail do lojista
            <input className="field-input" type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
          </label>
          <button className="btn-primary">Vincular</button>
        </form>
      </section>

      <CatalogLinkPanel slug={store.slug} />

      <section className="card-surface max-w-xl space-y-3 p-6">
        <div className="flex flex-wrap items-center gap-2">
          <h2 className="section-title text-lg">Convites</h2>
          <span className="admin-badge admin-badge-warn">Privado</span>
        </div>
        <p className="text-sm muted">
          O responsável cria a própria senha. O link completo aparece só agora; copie e envie manualmente. Não há envio
          automático de e-mail.
        </p>
        <form onSubmit={onCreateInvite} className="space-y-3">
          <label className="block space-y-1 text-sm">
            E-mail do responsável
            <input
              className="field-input"
              type="email"
              value={inviteEmail}
              onChange={(e) => setInviteEmail(e.target.value)}
            />
          </label>
          <button className="btn-primary">Gerar convite</button>
        </form>
        {createdInviteUrl && <PrivateInviteLink url={createdInviteUrl} />}
        {invites.length === 0 && <p className="text-sm muted">Nenhum convite nesta loja.</p>}
        <ul className="space-y-2 text-sm">
          {invites.map((invite) => (
            <li key={invite.id} className="flex items-center justify-between gap-3">
              <span>
                {invite.email} · {inviteStatusLabel(invite.status)}
                <span className="ml-2 muted">expira {formatInstant(invite.expiresAt)}</span>
              </span>
              {invite.status === "PENDING" && (
                <button className="text-flame" onClick={() => void onRevokeInvite(invite.id)}>
                  Revogar
                </button>
              )}
            </li>
          ))}
        </ul>
      </section>
    </div>
  );
}

function inviteStatusLabel(status: PlatformInvite["status"]) {
  if (status === "PENDING") {
    return "pendente";
  }
  if (status === "EXPIRED") {
    return "expirado";
  }
  if (status === "USED") {
    return "utilizado";
  }
  if (status === "REVOKED") {
    return "revogado";
  }
  return "inválido";
}

function formatInstant(value: string) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleString("pt-BR");
}