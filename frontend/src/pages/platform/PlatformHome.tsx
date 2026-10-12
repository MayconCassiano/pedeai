import { FormEvent, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { validateAdminEmail } from "../../adminAccount";
import { platformApi, type PlatformOverview, type PlatformStore, type PlatformStoreCreated } from "../../api";
import { CatalogLinkPanel, PrivateInviteLink } from "../../components/StoreLinks";

const emptyForm = { tradeName: "", slug: "", whatsappE164: "", address: "", ownerEmail: "" };

export default function PlatformHome() {
  const [overview, setOverview] = useState<PlatformOverview | null>(null);
  const [stores, setStores] = useState<PlatformStore[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [query, setQuery] = useState("");
  const [appliedQuery, setAppliedQuery] = useState("");
  const [status, setStatus] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [form, setForm] = useState(emptyForm);
  const [saving, setSaving] = useState(false);
  const [created, setCreated] = useState<PlatformStoreCreated | null>(null);

  async function load(nextPage = page, nextQuery = appliedQuery, nextStatus = status) {
    setLoading(true);
    try {
      const { data } = await platformApi.stores({
        q: nextQuery || undefined,
        status: nextStatus || undefined,
        page: nextPage,
      });
      setStores(data.items);
      setTotal(data.total);
      setPage(data.page);
      setOverview(data.counts);
      setError("");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Não foi possível carregar as lojas");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load(0, appliedQuery, status).catch(() => undefined);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [appliedQuery, status]);

  async function onSearch(e: FormEvent) {
    e.preventDefault();
    setAppliedQuery(query.trim());
  }

  async function onCreate(e: FormEvent) {
    e.preventDefault();
    if (saving) {
      return;
    }
    const emailError = validateAdminEmail(form.ownerEmail);
    if (emailError) {
      setError(emailError);
      return;
    }
    setError("");
    setSaving(true);
    setCreated(null);
    try {
      const { data } = await platformApi.createStore(form);
      setForm(emptyForm);
      setCreated(data);
      await load(0, appliedQuery, status);
    } catch (err) {
      setCreated(null);
      setError(err instanceof Error ? err.message : "Não foi possível cadastrar a loja");
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="space-y-8">
      <div>
        <h1 className="section-title">Estabelecimentos</h1>
        <p className="mt-2 text-sm muted">Cadastro e status das lojas da plataforma. Sem planos ou cobrança nesta etapa.</p>
      </div>

      {overview && (
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <Stat label="Total" value={overview.totalStores} />
          <Stat label="Ativas" value={overview.activeStores} />
          <Stat label="Suspensas" value={overview.suspendedStores} />
          <Stat label="Legada" value={overview.legacyStores} />
        </div>
      )}

      {error && <p className="admin-alert admin-alert-error" role="alert">{error}</p>}
      {created && (
        <div className="max-w-xl space-y-3">
          <p className="admin-alert admin-alert-ok" role="status">
            Loja {created.tradeName} cadastrada. O convite de {created.ownerEmail} precisa ser enviado manualmente.
          </p>
          {created.inviteUrl ? <PrivateInviteLink url={created.inviteUrl} /> : null}
          <CatalogLinkPanel slug={created.slug} open={false} />
        </div>
      )}

      <form onSubmit={onSearch} className="grid gap-3 sm:flex sm:flex-wrap sm:items-end">
        <label className="block min-w-0 space-y-1 text-sm sm:min-w-[14rem] sm:flex-1">
          Buscar por nome ou slug
          <input
            className="field-input w-full"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="joao ou João Burger"
          />
        </label>
        <label className="block w-full space-y-1 text-sm sm:w-44">
          Status
          <select className="field-input" value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="">Todos</option>
            <option value="ACTIVE">Ativas</option>
            <option value="SUSPENDED">Suspensas</option>
          </select>
        </label>
        <button className="btn-secondary w-full sm:w-auto">Buscar</button>
      </form>

      <section className="card-surface overflow-hidden p-0">
        {loading && <div className="space-y-2 p-4"><div className="admin-skeleton" /><div className="admin-skeleton" /></div>}
        {!loading && stores.length === 0 && (
          <p className="admin-empty">Nenhum estabelecimento encontrado. Cadastre a primeira loja ao lado.</p>
        )}
        {!loading && stores.length > 0 && (
          <>
          <ul className="divide-y divide-white/10 sm:hidden">
            {stores.map((store) => (
              <li key={store.id} className="space-y-3 p-4">
                <div className="flex items-start justify-between gap-3">
                  <div className="min-w-0">
                    <p className="truncate font-semibold leading-tight">{store.tradeName}</p>
                    <p className="mt-0.5 truncate text-sm muted">{store.slug}</p>
                  </div>
                  <Link
                    className="btn-primary shrink-0 px-4"
                    to={`/admin/plataforma/lojas/${store.id}`}
                  >
                    Abrir
                  </Link>
                </div>
                <StoreBadges store={store} className="flex flex-wrap items-center gap-1.5" />
                <p className="text-sm muted">
                  Criada em <span className="text-[var(--admin-text)]">{formatDate(store.createdAt)}</span>
                  <span aria-hidden="true"> · </span>
                  <span className="text-[var(--admin-text)]">{store.adminCount}</span>{" "}
                  {store.adminCount === 1 ? "admin" : "admins"}
                </p>
              </li>
            ))}
          </ul>
          <div className="admin-table-wrap hidden sm:block">
          <table className="min-w-[36rem] text-left text-sm">
            <thead className="text-mist">
              <tr>
                <th className="px-4 py-3 font-medium">Nome</th>
                <th className="px-4 py-3 font-medium">Slug</th>
                <th className="px-4 py-3 text-center font-medium">Status</th>
                <th className="px-4 py-3 font-medium">Criada em</th>
                <th className="px-4 py-3 font-medium">Admins</th>
                <th className="px-4 py-3 font-medium"></th>
              </tr>
            </thead>
            <tbody>
              {stores.map((store) => (
                <tr key={store.id} className="border-t border-white/10">
                  <td className="px-4 py-3">
                    {store.tradeName}
                  </td>
                  <td className="px-4 py-3">{store.slug}</td>
                  <td className="px-4 py-3">
                    <StoreBadges store={store} className="flex flex-col items-center justify-center gap-1" />
                  </td>
                  <td className="px-4 py-3">{formatDate(store.createdAt)}</td>
                  <td className="px-4 py-3">{store.adminCount}</td>
                  <td className="px-4 py-3 text-right">
                    <Link className="inline-flex min-h-11 items-center text-ember hover:text-cream" to={`/admin/plataforma/lojas/${store.id}`}>
                      Abrir
                    </Link>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          </div>
          </>
        )}
        {total > 20 && (
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-white/10 px-4 py-3 text-sm">
            <span className="muted">
              {page * 20 + 1}–{Math.min((page + 1) * 20, total)} de {total}
            </span>
            <div className="flex gap-2">
              <button className="btn-secondary" disabled={page === 0} onClick={() => void load(page - 1)}>
                Anterior
              </button>
              <button className="btn-secondary" disabled={(page + 1) * 20 >= total} onClick={() => void load(page + 1)}>
                Próxima
              </button>
            </div>
          </div>
        )}
      </section>

      <form onSubmit={onCreate} className="card-surface max-w-xl space-y-3 p-6">
        <h2 className="section-title text-lg">Cadastrar loja</h2>
        <p className="text-sm muted">
          A loja nasce ativa, fechada para pedidos, com retirada habilitada e sem catálogo. O e-mail do responsável gera
          o convite do painel. Esse convite não é enviado por e-mail.
        </p>
        <label className="block space-y-1 text-sm">
          Nome comercial *
          <input
            className="field-input"
            value={form.tradeName}
            onChange={(e) => setForm({ ...form, tradeName: e.target.value })}
          />
        </label>
        <label className="block space-y-1 text-sm">
          Slug *
          <input
            className="field-input"
            value={form.slug}
            onChange={(e) => setForm({ ...form, slug: e.target.value })}
            placeholder="joao-burger"
          />
        </label>
        <label className="block space-y-1 text-sm">
          WhatsApp *
          <input
            className="field-input"
            value={form.whatsappE164}
            onChange={(e) => setForm({ ...form, whatsappE164: e.target.value })}
            placeholder="558199981042"
          />
        </label>
        <label className="block space-y-1 text-sm">
          Endereço *
          <input
            className="field-input"
            value={form.address}
            onChange={(e) => setForm({ ...form, address: e.target.value })}
          />
        </label>
        <label className="block space-y-1 text-sm">
          E-mail do responsável *
          <input
            className="field-input"
            type="email"
            autoComplete="off"
            required
            value={form.ownerEmail}
            onChange={(e) => setForm({ ...form, ownerEmail: e.target.value })}
            placeholder="responsavel@loja.com"
          />
        </label>
        <button className="btn-primary" disabled={saving}>
          {saving ? "Cadastrando..." : "Cadastrar"}
        </button>
      </form>
    </div>
  );
}

function StoreBadges({ store, className }: { store: PlatformStore; className: string }) {
  return (
    <div className={className}>
      <span className={`admin-badge ${store.status === "ACTIVE" ? "admin-badge-ok" : "admin-badge-warn"}`}>
        {store.status === "ACTIVE" ? "Ativa" : "Suspensa"}
      </span>
      {store.legacy && <span className="admin-badge admin-badge-muted">legada</span>}
    </div>
  );
}

function Stat({ label, value }: { label: string; value: number }) {
  return (
    <div className="card-surface p-4">
      <p className="text-xs uppercase tracking-[0.14em] text-mist">{label}</p>
      <p className="mt-2 text-2xl font-semibold">{value}</p>
    </div>
  );
}

function formatDate(value: string) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleDateString("pt-BR");
}