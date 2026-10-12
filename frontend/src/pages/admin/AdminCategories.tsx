import { FormEvent, useEffect, useMemo, useState } from "react";
import { useAdminApi } from "../../adminScope";
import { displayNumber, nextDisplayOrder, sortByDisplayOrder } from "../../displayOrder";

type CategoryRow = {
  id: number;
  name: string;
  sortOrder?: number;
  active?: boolean;
};

export default function AdminCategories() {
  const adminApi = useAdminApi();
  const [rows, setRows] = useState<CategoryRow[]>([]);
  const [name, setName] = useState("");
  const [sortOrder, setSortOrder] = useState(1);
  const [editing, setEditing] = useState<number | null>(null);
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  const orderedRows = useMemo(() => sortByDisplayOrder(rows), [rows]);

  async function refresh() {
    setRows((await adminApi.categories()).data);
  }
  useEffect(() => {
    refresh().catch((e) => setError(e instanceof Error ? e.message : "Não foi possível carregar as categorias"));
  }, [adminApi]);

  useEffect(() => {
    if (editing == null) {
      setSortOrder(nextDisplayOrder(rows));
    }
  }, [rows, editing]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError("");
    const order = Number(sortOrder);
    if (!Number.isFinite(order) || order < 1) {
      setError("Informe a ordem de exibição a partir de 1.");
      return;
    }
    setSaving(true);
    try {
      const current = rows.find((row) => row.id === editing);
      await adminApi.saveCategory(
        {
          name,
          sortOrder: Math.round(order),
          active: current?.active ?? true,
        },
        editing ?? undefined
      );
      setName("");
      setEditing(null);
      await refresh();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Não foi possível salvar a categoria");
    } finally {
      setSaving(false);
    }
  }

  async function remove(id: number) {
    setError("");
    try {
      await adminApi.deleteCategory(id);
      if (editing === id) {
        setEditing(null);
        setName("");
      }
      await refresh();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Não foi possível excluir a categoria");
    }
  }

  return (
    <div>
      <h1 className="section-title mb-4">Categorias</h1>
      {error && <p className="admin-alert admin-alert-error mb-3" role="alert">{error}</p>}
      <form onSubmit={onSubmit} className="mb-6 flex flex-wrap items-end gap-2">
        <label className="block">
          <span className="mb-1 block text-sm font-medium text-cream/90">Nome</span>
          <input
            className="field-input w-full max-w-xs"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Nome"
          />
        </label>
        <label className="block">
          <span className="mb-1 block text-sm font-medium text-cream/90">Ordem de exibição</span>
          <input
            className="field-input w-full max-w-28"
            type="number"
            min={1}
            step={1}
            value={sortOrder}
            onChange={(e) => setSortOrder(Number(e.target.value))}
          />
        </label>
        <button className="btn-primary" disabled={saving}>
          {saving ? "Salvando..." : editing ? "Salvar ordem" : "Salvar"}
        </button>
      </form>
      <ul className="space-y-2">
        {orderedRows.map((c, index) => (
          <li key={c.id} className="card-surface flex flex-wrap items-center justify-between gap-3 p-3">
            <span>
              <span className="mr-2 text-sm font-semibold text-gold">{displayNumber(index)}.</span>
              {c.name}
            </span>
            <span className="space-x-3 text-sm">
              <button
                className="text-cheese hover:text-ember"
                onClick={() => {
                  setEditing(c.id);
                  setName(c.name);
                  setSortOrder(Math.max(1, Number(c.sortOrder) || 1));
                }}
              >
                Editar
              </button>
              <button className="text-flame hover:text-cheese" onClick={() => void remove(c.id)}>
                Excluir
              </button>
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}
