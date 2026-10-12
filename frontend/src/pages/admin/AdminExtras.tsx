import { FormEvent, useEffect, useMemo, useState } from "react";
import { useAdminApi } from "../../adminScope";
import { extraCategoryId } from "../../extraCategory";

const emptyForm = {
  id: 0,
  name: "",
  priceCents: 0,
  available: true,
  active: true,
  categoryId: 0,
};

function formatBrl(value: number | string): string {
  const n = Number(value);
  if (!Number.isFinite(n)) {
    return "R$ 0,00";
  }
  return n.toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

function formatAmountFromCents(cents: number): string {
  return (Math.max(0, cents) / 100).toLocaleString("pt-BR", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
}

function numberToCents(value: number): number {
  if (!Number.isFinite(value)) {
    return 0;
  }
  return Math.round(value * 100);
}

function digitsToCents(raw: string): number {
  const digits = raw.replace(/\D/g, "");
  if (!digits) {
    return 0;
  }
  return Number.parseInt(digits, 10);
}

export default function AdminExtras() {
  const adminApi = useAdminApi();
  const [rows, setRows] = useState<any[]>([]);
  const [categories, setCategories] = useState<any[]>([]);
  const [form, setForm] = useState(emptyForm);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const priceDisplay = useMemo(() => formatAmountFromCents(form.priceCents), [form.priceCents]);

  async function refresh() {
    const [extras, cats] = await Promise.all([adminApi.extras(), adminApi.categories()]);
    setRows(extras.data);
    setCategories(cats.data);
    setForm((current) =>
      current.categoryId || !cats.data[0] ? current : { ...current, categoryId: cats.data[0].id }
    );
  }
  useEffect(() => {
    refresh();
  }, [adminApi]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (saving) {
      return;
    }
    setError("");
    setSaving(true);
    try {
      await adminApi.saveExtra(
        {
          name: form.name,
          price: Number((form.priceCents / 100).toFixed(2)),
          available: form.available,
          active: form.active,
          categoryId: form.categoryId,
        },
        form.id || undefined
      );
      setForm({ ...emptyForm, categoryId: form.categoryId || categories[0]?.id || 0 });
      await refresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Não foi possível salvar o adicional");
    } finally {
      setSaving(false);
    }
  }

  return (
    <div>
      <h1 className="section-title mb-4">Adicionais</h1>
      {error && <p className="admin-alert admin-alert-error mb-3" role="alert">{error}</p>}
      <form onSubmit={onSubmit} className="mb-6 flex flex-wrap items-end gap-3">
        <div className="w-full max-w-xs">
          <label className="mb-1 block text-sm font-medium text-cream/90" htmlFor="extra-name">
            Nome do adicional
          </label>
          <input
            id="extra-name"
            className="field-input"
            placeholder="Ex.: +1 carne"
            value={form.name}
            onChange={(e) => setForm({ ...form, name: e.target.value })}
          />
        </div>
        <div className="w-full max-w-[12rem]">
          <label className="mb-1 block text-sm font-medium text-cream/90" htmlFor="extra-price">
            Valor em reais (R$)
          </label>
          <div className="relative">
            <span className="pointer-events-none absolute inset-y-0 left-3 flex items-center text-sm font-semibold text-cheese">
              R$
            </span>
            <input
              id="extra-price"
              className="field-input pl-11 font-semibold tracking-wide"
              inputMode="numeric"
              placeholder="0,00"
              value={priceDisplay}
              onChange={(e) => setForm({ ...form, priceCents: digitsToCents(e.target.value) })}
              onFocus={(e) => e.target.select()}
            />
          </div>
        </div>
        <div className="w-full max-w-xs">
          <label className="mb-1 block text-sm font-medium text-cream/90" htmlFor="extra-category">
            Categoria
          </label>
          <select
            id="extra-category"
            className="field-input"
            value={form.categoryId}
            onChange={(e) => setForm({ ...form, categoryId: Number(e.target.value) })}
          >
            {categories.map((category) => (
              <option key={category.id} value={category.id}>
                {category.name}
              </option>
            ))}
          </select>
        </div>
        <button className="btn-primary" disabled={saving}>
          {saving ? "Salvando..." : "Salvar"}
        </button>
      </form>
      <ul className="space-y-2">
        {rows.map((e) => (
          <li key={e.id} className="card-surface flex flex-wrap items-center justify-between gap-3 p-3">
            <span>
              {e.name} · {formatBrl(e.price)}
              {e.category?.name ? ` · ${e.category.name}` : ""}
            </span>
            <span className="space-x-3 text-sm">
              <button
                className="text-cheese hover:text-ember"
                onClick={() =>
                  setForm({
                    id: e.id,
                    name: e.name,
                    priceCents: numberToCents(Number(e.price)),
                    available: e.available,
                    active: e.active,
                    categoryId: extraCategoryId(e) ?? categories[0]?.id ?? 0,
                  })
                }
              >
                Editar
              </button>
              <button className="text-flame hover:text-cheese" onClick={() => adminApi.deleteExtra(e.id).then(refresh)}>
                Excluir
              </button>
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}
