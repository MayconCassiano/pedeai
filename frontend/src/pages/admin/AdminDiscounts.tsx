import { FormEvent, useEffect, useState } from "react";
import { useAdminApi } from "../../adminScope";
import {
  discountSaveBody,
  linkedCategoryId,
  todayIso,
  type DiscountScope,
  type DiscountValueType,
} from "../../discountForm";

const emptyForm = {
  id: 0,
  name: "",
  value: "",
  valueType: "PERCENT" as DiscountValueType,
  scope: "ORDER" as DiscountScope,
  active: true,
  startsOn: todayIso(),
  endsOn: "",
  minOrderAmount: "",
  categoryId: 0,
};

function formatBrl(value: number | string): string {
  const n = Number(value);
  if (!Number.isFinite(n)) {
    return "R$ 0,00";
  }
  return n.toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

function formatValue(row: { value: number; valueType: DiscountValueType }) {
  return row.valueType === "PERCENT" ? `${Number(row.value)}%` : formatBrl(row.value);
}

function scopeLabel(scope: DiscountScope) {
  return scope === "CATEGORY" ? "Categoria" : "Compra inteira";
}

export default function AdminDiscounts() {
  const adminApi = useAdminApi();
  const [rows, setRows] = useState<any[]>([]);
  const [categories, setCategories] = useState<any[]>([]);
  const [form, setForm] = useState(emptyForm);
  const [error, setError] = useState("");
  const editing = form.id > 0;

  async function refresh() {
    const results = await Promise.allSettled([adminApi.categories(), adminApi.discounts()]);
    if (results[0].status === "fulfilled") {
      const rows = results[0].value.data;
      setCategories(Array.isArray(rows) ? rows : []);
    }
    if (results[1].status === "fulfilled") {
      const rows = results[1].value.data;
      setRows(Array.isArray(rows) ? rows : []);
    }
    const failed = results.find((result) => result.status === "rejected");
    if (failed && failed.status === "rejected") {
      throw failed.reason;
    }
  }

  useEffect(() => {
    refresh().catch((e) => setError(e instanceof Error ? e.message : "Não foi possível carregar os descontos"));
  }, [adminApi]);

  function resetForm() {
    setForm({ ...emptyForm, startsOn: todayIso() });
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError("");
    if (form.scope === "CATEGORY" && form.categoryId <= 0) {
      setError("Selecione a categoria que receberá o desconto");
      return;
    }
    try {
      await adminApi.saveDiscount(discountSaveBody(form), form.id || undefined);
      resetForm();
      await refresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Não foi possível salvar o desconto");
    }
  }

  async function toggleActive(row: any) {
    setError("");
    try {
      await adminApi.patchDiscountActive(row.id, !row.active);
      await refresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Não foi possível atualizar o status");
    }
  }

  async function remove(id: number) {
    setError("");
    try {
      await adminApi.deleteDiscount(id);
      if (form.id === id) {
        resetForm();
      }
      await refresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Não foi possível excluir o desconto");
    }
  }

  function edit(row: any) {
    setForm({
      id: row.id,
      name: row.name,
      value: String(row.value ?? ""),
      valueType: row.valueType,
      scope: row.scope,
      active: row.active,
      startsOn: row.startsOn ?? todayIso(),
      endsOn: row.endsOn ?? "",
      minOrderAmount: row.minOrderAmount == null ? "" : String(row.minOrderAmount),
      categoryId: row.scope === "CATEGORY" ? linkedCategoryId(row) : 0,
    });
  }

  return (
    <div>
      <h1 className="section-title mb-4">Descontos</h1>
      <p className="mb-4 text-sm muted">
        Apenas um desconto é aplicado por pedido: o de maior economia. Em empate, vale o mais antigo.
      </p>
      {error && <p className="admin-alert admin-alert-error mb-3" role="alert">{error}</p>}
      <form onSubmit={onSubmit} className="card-surface mb-6 space-y-4 p-4">
        <div className="w-full max-w-xs">
          <label className="mb-1 block text-sm font-medium text-cream/90" htmlFor="discount-name">
            Nome
          </label>
          <input
            id="discount-name"
            className="field-input"
            required
            placeholder="Ex.: 10% no pedido"
            value={form.name}
            onChange={(e) => setForm({ ...form, name: e.target.value })}
          />
        </div>

        <div className="flex flex-wrap items-end gap-3">
          <div className="w-full max-w-[12rem]">
            <label className="mb-1 block text-sm font-medium text-cream/90" htmlFor="discount-type">
              Tipo do desconto
            </label>
            <select
              id="discount-type"
              className="field-input"
              value={form.valueType}
              onChange={(e) => setForm({ ...form, valueType: e.target.value as DiscountValueType })}
            >
              <option value="PERCENT">Percentual</option>
              <option value="FIXED">Valor fixo</option>
            </select>
          </div>
          <div className="w-full max-w-[10rem]">
            <label className="mb-1 block text-sm font-medium text-cream/90" htmlFor="discount-value">
              {form.valueType === "PERCENT" ? "Percentual (%)" : "Valor (R$)"}
            </label>
            <input
              id="discount-value"
              className="field-input"
              required
              inputMode="decimal"
              placeholder={form.valueType === "PERCENT" ? "10" : "5,00"}
              value={form.value}
              onChange={(e) => setForm({ ...form, value: e.target.value.replace(",", ".") })}
            />
          </div>
        </div>

        <div className="flex flex-wrap items-end gap-3">
          <div className="w-full max-w-xs">
            <label className="mb-1 block text-sm font-medium text-cream/90" htmlFor="discount-scope">
              Onde aplicar
            </label>
            <select
              id="discount-scope"
              className="field-input"
              value={form.scope}
              onChange={(e) => {
                const scope = e.target.value as DiscountScope;
                setForm({
                  ...form,
                  scope,
                  categoryId: scope === "CATEGORY" ? form.categoryId : 0,
                });
              }}
            >
              <option value="ORDER">Compra inteira</option>
              <option value="CATEGORY">Categoria</option>
            </select>
          </div>
          {form.scope === "CATEGORY" && (
            <div className="w-full max-w-xs">
              <label className="mb-1 block text-sm font-medium text-cream/90" htmlFor="discount-category">
                Categoria
              </label>
              <select
                id="discount-category"
                className="field-input"
                required
                value={form.categoryId || ""}
                onChange={(e) => setForm({ ...form, categoryId: Number(e.target.value) })}
              >
                <option value="">Selecione a categoria</option>
                {categories.map((category) => (
                  <option key={category.id} value={category.id}>
                    {category.name}
                  </option>
                ))}
              </select>
            </div>
          )}
        </div>

        <div className="flex flex-wrap items-end gap-3">
          <div className="w-full max-w-xs">
            <label className="mb-1 block text-sm font-medium text-cream/90" htmlFor="discount-start">
              Data inicial
            </label>
            <input
              id="discount-start"
              type="date"
              className="field-input"
              required
              value={form.startsOn}
              onChange={(e) => setForm({ ...form, startsOn: e.target.value })}
            />
          </div>
          <div className="w-full max-w-xs">
            <label className="mb-1 block text-sm font-medium text-cream/90" htmlFor="discount-end">
              Data final
            </label>
            <input
              id="discount-end"
              type="date"
              className="field-input"
              value={form.endsOn}
              onChange={(e) => setForm({ ...form, endsOn: e.target.value })}
            />
          </div>
          <div className="w-full max-w-[12rem]">
            <label className="mb-1 block text-sm font-medium text-cream/90" htmlFor="discount-min">
              Valor mínimo (R$)
            </label>
            <input
              id="discount-min"
              className="field-input"
              inputMode="decimal"
              placeholder="Opcional"
              value={form.minOrderAmount}
              onChange={(e) => setForm({ ...form, minOrderAmount: e.target.value.replace(",", ".") })}
            />
          </div>
          <label className="flex items-center gap-2 pb-2 text-sm text-cream/90">
            <input
              type="checkbox"
              checked={form.active}
              onChange={(e) => setForm({ ...form, active: e.target.checked })}
            />
            Ativo
          </label>
        </div>

        <div className="flex flex-wrap gap-2">
          <button className="btn-primary">{editing ? "Atualizar" : "Salvar"}</button>
          {editing && (
            <button type="button" className="admin-btn-ghost" onClick={resetForm}>
              Cancelar
            </button>
          )}
        </div>
      </form>

      <ul className="space-y-2">
        {rows.map((row) => (
          <li key={row.id} className="card-surface flex flex-wrap items-center justify-between gap-3 p-3">
            <span>
              <strong className="text-cream">{row.name}</strong>
              <span className="muted">
                {" "}
                · {formatValue(row)} · {scopeLabel(row.scope)}
                {row.categoryNames?.length ? ` · ${row.categoryNames.join(", ")}` : ""}
                {" · "}
                {row.active ? "Ativo" : "Inativo"}
                {row.startsOn ? ` · ${row.startsOn}` : ""}
                {row.endsOn ? ` a ${row.endsOn}` : ""}
              </span>
            </span>
            <span className="space-x-3 text-sm">
              <button className="text-cheese hover:text-ember" onClick={() => void toggleActive(row)}>
                {row.active ? "Desativar" : "Ativar"}
              </button>
              <button className="text-cheese hover:text-ember" onClick={() => edit(row)}>
                Editar
              </button>
              <button className="text-flame hover:text-cheese" onClick={() => void remove(row.id)}>
                Excluir
              </button>
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}
