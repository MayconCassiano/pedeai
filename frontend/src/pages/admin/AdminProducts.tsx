import { FormEvent, ReactNode, useEffect, useMemo, useState } from "react";
import { useAdminApi } from "../../adminScope";
import ProductImage from "../../components/ProductImage";
import { extrasForCategory } from "../../extraCategory";
import { nextDisplayOrder, normalizeDisplayOrder } from "../../displayOrder";
import { productImageSrc } from "../../productImage";

type ProductForm = {
  id: number;
  categoryId: number;
  name: string;
  description: string;
  priceCents: number;
  sortOrder: number;
  extraIds: number[];
  imagePath: string | null;
  imageUrl: string | null;
};

const MAX_IMAGE_BYTES = 8 * 1024 * 1024;

const emptyForm = (categoryId = 0): ProductForm => ({
  id: 0,
  categoryId,
  name: "",
  description: "",
  priceCents: 0,
  sortOrder: 1,
  extraIds: [],
  imagePath: null,
  imageUrl: null,
});

function formatBrlFromCents(cents: number): string {
  return (Math.max(0, cents) / 100).toLocaleString("pt-BR", {
    style: "currency",
    currency: "BRL",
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

function FieldLabel({ children }: { children: ReactNode }) {
  return <label className="mb-1 block text-sm font-medium text-cream/90">{children}</label>;
}

function SectionTitle({ children }: { children: ReactNode }) {
  return (
    <h2 className="md:col-span-2 mb-1 mt-2 border-b border-white/10 pb-2 text-sm font-semibold uppercase tracking-[0.14em] text-ember">
      {children}
    </h2>
  );
}

export default function AdminProducts() {
  const adminApi = useAdminApi();
  const [products, setProducts] = useState<any[]>([]);
  const [categories, setCategories] = useState<any[]>([]);
  const [extras, setExtras] = useState<any[]>([]);
  const [form, setForm] = useState<ProductForm>(emptyForm());
  const [pendingImage, setPendingImage] = useState<File | null>(null);
  const [pendingPreview, setPendingPreview] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  const editing = form.id > 0;
  const priceDisplay = useMemo(() => formatBrlFromCents(form.priceCents), [form.priceCents]);
  const compatibleExtras = useMemo(
    () => extrasForCategory(extras, form.categoryId),
    [extras, form.categoryId]
  );

  async function refresh() {
    const [p, c, e] = await Promise.all([adminApi.products(), adminApi.categories(), adminApi.extras()]);
    setProducts(p.data);
    setCategories(c.data);
    setExtras(e.data);
    setForm((f) => (f.categoryId || !c.data[0] ? f : { ...f, categoryId: c.data[0].id }));
  }

  useEffect(() => {
    refresh().catch((e) => setError(e.message));
  }, [adminApi]);

  useEffect(() => {
    if (editing) {
      return;
    }
    const siblings = products.filter((product) => Number(product.categoryId) === Number(form.categoryId));
    setForm((current) => ({ ...current, sortOrder: nextDisplayOrder(siblings) }));
  }, [editing, form.categoryId, products]);

  useEffect(() => {
    return () => {
      if (pendingPreview) {
        URL.revokeObjectURL(pendingPreview);
      }
    };
  }, [pendingPreview]);

  function resetForm(categoryId?: number) {
    if (pendingPreview) {
      URL.revokeObjectURL(pendingPreview);
    }
    setPendingImage(null);
    setPendingPreview(null);
    setForm(emptyForm(categoryId ?? categories[0]?.id ?? 0));
    setFieldErrors({});
  }

  function validate(): boolean {
    const next: Record<string, string> = {};
    if (!form.name.trim()) {
      next.name = "Informe o nome do produto.";
    }
    if (!form.categoryId) {
      next.categoryId = "Selecione uma categoria.";
    }
    if (form.priceCents <= 0) {
      next.price = "Informe um preço válido.";
    }
    if (!Number.isFinite(form.sortOrder) || form.sortOrder < 1) {
      next.sortOrder = "Informe a ordem de exibição a partir de 1.";
    }
    if (pendingImage) {
      const okType = ["image/jpeg", "image/png", "image/webp"].includes(pendingImage.type);
      if (!okType) {
        next.image = "Selecione uma imagem válida.";
      } else if (pendingImage.size > MAX_IMAGE_BYTES) {
        next.image = "A imagem deve ter no máximo 8 MB.";
      }
    }
    setFieldErrors(next);
    return Object.keys(next).length === 0;
  }

  function startEdit(p: any) {
    if (pendingPreview) {
      URL.revokeObjectURL(pendingPreview);
    }
    setPendingImage(null);
    setPendingPreview(null);
    setError("");
    setSuccess("");
    setFieldErrors({});
    setForm({
      id: p.id,
      categoryId: p.categoryId,
      name: p.name ?? "",
      description: p.description ?? "",
      priceCents: numberToCents(Number(p.price)),
      sortOrder: normalizeDisplayOrder(p.sortOrder),
      extraIds: p.extraIds || [],
      imagePath: p.imagePath ?? null,
      imageUrl: p.imageUrl ?? null,
    });
  }

  function onPickImage(file: File | null) {
    if (pendingPreview) {
      URL.revokeObjectURL(pendingPreview);
    }
    if (!file) {
      setPendingImage(null);
      setPendingPreview(null);
      return;
    }
    if (!["image/jpeg", "image/png", "image/webp"].includes(file.type)) {
      setFieldErrors((prev) => ({ ...prev, image: "Selecione uma imagem válida." }));
      return;
    }
    if (file.size > MAX_IMAGE_BYTES) {
      setPendingImage(null);
      setPendingPreview(null);
      setFieldErrors((prev) => ({ ...prev, image: "A imagem deve ter no máximo 8 MB." }));
      return;
    }
    setFieldErrors((prev) => {
      const { image: _ignored, ...rest } = prev;
      return rest;
    });
    setPendingImage(file);
    setPendingPreview(URL.createObjectURL(file));
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError("");
    setSuccess("");
    if (!validate()) {
      setError("Revise os campos destacados.");
      return;
    }
    setSaving(true);
    try {
      const payload = {
        categoryId: Number(form.categoryId),
        name: form.name.trim(),
        description: form.description.trim(),
        price: Number((form.priceCents / 100).toFixed(2)),
        sortOrder: normalizeDisplayOrder(form.sortOrder),
        extraIds: form.extraIds,
      };
      const { data } = await adminApi.saveProduct(payload, form.id || undefined);
      const saved = data as { id?: number } | undefined;
      const savedId = saved?.id ?? form.id;
      if (pendingImage && savedId) {
        try {
          await adminApi.uploadImage(savedId, pendingImage);
        } catch (imageError) {
          setForm((current) => ({ ...current, id: Number(savedId) }));
          const reason = imageError instanceof Error ? imageError.message : "Falha ao enviar a imagem.";
          throw new Error(`${reason} O produto foi salvo; envie a imagem novamente.`);
        }
      }
      setSuccess(editing ? "Alterações salvas com sucesso." : "Produto criado com sucesso.");
      resetForm(form.categoryId);
      await refresh();
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : "Não foi possível salvar o produto.");
    } finally {
      setSaving(false);
    }
  }

  const previewSrc = pendingPreview || productImageSrc(form.imageUrl || form.imagePath, "card");

  return (
    <div>
      <h1 className="section-title mb-4">Produtos</h1>

      <form onSubmit={onSubmit} className="card-surface mb-8 grid gap-3 p-4 md:grid-cols-2 md:p-6">
        <div className="md:col-span-2">
          <h2 className="text-lg font-semibold text-cream">
            {editing ? "Editar produto" : "Criar produto"}
          </h2>
          <p className="mt-1 text-sm muted">
            Preencha as informações abaixo. O preço é formatado automaticamente em reais.
          </p>
        </div>

        <SectionTitle>Informações do produto</SectionTitle>

        <div>
          <FieldLabel>Nome</FieldLabel>
          <input
            className="field-input"
            placeholder="Digite o nome do produto"
            value={form.name}
            onChange={(e) => setForm({ ...form, name: e.target.value })}
          />
          {fieldErrors.name && <p className="mt-1 text-sm text-flame">{fieldErrors.name}</p>}
        </div>

        <div>
          <FieldLabel>Categoria</FieldLabel>
          <select
            className="field-input"
            value={form.categoryId || ""}
            onChange={(e) => {
              const categoryId = Number(e.target.value);
              const allowed = extrasForCategory(extras, categoryId).map((extra) => extra.id);
              setForm({
                ...form,
                categoryId,
                extraIds: form.extraIds.filter((id) => allowed.includes(id)),
              });
            }}
          >
            <option value="" disabled>
              Selecione uma categoria
            </option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
          {fieldErrors.categoryId && <p className="mt-1 text-sm text-flame">{fieldErrors.categoryId}</p>}
        </div>

        <div className="md:col-span-2">
          <FieldLabel>Descrição</FieldLabel>
          <textarea
            className="field-input min-h-[88px]"
            placeholder="Descreva o produto e seus ingredientes"
            value={form.description}
            onChange={(e) => setForm({ ...form, description: e.target.value })}
          />
        </div>

        <div>
          <FieldLabel>Ordem de exibição</FieldLabel>
          <input
            className="field-input"
            type="number"
            min={1}
            step={1}
            placeholder="Informe a ordem no cardápio (ex.: 1)"
            value={form.sortOrder}
            onChange={(e) => setForm({ ...form, sortOrder: Number(e.target.value) })}
          />
          {fieldErrors.sortOrder && <p className="mt-1 text-sm text-flame">{fieldErrors.sortOrder}</p>}
        </div>

        <SectionTitle>Preço</SectionTitle>

        <div className="md:col-span-2 max-w-sm">
          <FieldLabel>Preço do produto</FieldLabel>
          <input
            className="field-input font-semibold tracking-wide text-cheese"
            inputMode="numeric"
            placeholder="R$ 0,00"
            value={priceDisplay}
            onChange={(e) => setForm({ ...form, priceCents: digitsToCents(e.target.value) })}
            onFocus={(e) => e.target.select()}
          />
          <p className="mt-1 text-xs muted">Digite só números. Ex.: 2990 vira R$ 29,90.</p>
          {fieldErrors.price && <p className="mt-1 text-sm text-flame">{fieldErrors.price}</p>}
        </div>

        <SectionTitle>Imagem</SectionTitle>

        <div className="md:col-span-2">
          <FieldLabel>Imagem do produto</FieldLabel>
          <div className="flex flex-wrap items-center gap-4">
            {previewSrc ? (
              <ProductImage
                src={previewSrc}
                alt="Prévia do produto"
                className="h-24 w-24 rounded-xl object-cover ring-1 ring-white/15"
              />
            ) : (
              <div className="flex h-24 w-24 items-center justify-center rounded-xl border border-dashed border-white/20 bg-ink text-center text-xs muted">
                Sem imagem
              </div>
            )}
            <div className="space-y-2">
              <label className="btn-secondary cursor-pointer">
                Selecionar imagem
                <input
                  type="file"
                  className="hidden"
                  accept="image/jpeg,image/png,image/webp"
                  onChange={(e) => onPickImage(e.target.files?.[0] ?? null)}
                />
              </label>
              {pendingImage && (
                <p className="text-sm text-cream/85">Arquivo selecionado: {pendingImage.name}</p>
              )}
              {!pendingImage && form.imagePath && (
                <p className="text-sm muted">Imagem atual do produto. Selecione outra para substituir.</p>
              )}
              {!editing && !pendingImage && (
                <p className="text-sm muted">Opcional: a imagem será enviada ao criar o produto.</p>
              )}
            </div>
          </div>
          {fieldErrors.image && <p className="mt-1 text-sm text-flame">{fieldErrors.image}</p>}
        </div>

        <div className="md:col-span-2 text-sm text-cream/90">
          <FieldLabel>Adicionais permitidos</FieldLabel>
          <p className="mb-2 text-xs muted">
            Deixe vazio para permitir todos os adicionais ativos desta categoria.
          </p>
          <div className="flex flex-wrap gap-3">
            {compatibleExtras.map((ex) => (
              <label key={ex.id} className="inline-flex items-center gap-1">
                <input
                  type="checkbox"
                  className="accent-ember"
                  checked={form.extraIds.includes(ex.id)}
                  onChange={() =>
                    setForm({
                      ...form,
                      extraIds: form.extraIds.includes(ex.id)
                        ? form.extraIds.filter((id) => id !== ex.id)
                        : [...form.extraIds, ex.id],
                    })
                  }
                />
                {ex.name}
              </label>
            ))}
          </div>
        </div>

        {(error || success) && (
          <div className="md:col-span-2">
            {error && <p className="admin-alert admin-alert-error" role="alert">{error}</p>}
            {success && <p className="admin-alert admin-alert-ok" role="status">{success}</p>}
          </div>
        )}

        <div className="md:col-span-2 flex flex-wrap gap-3 pt-2">
          <button type="submit" className="btn-primary" disabled={saving}>
            {saving ? "Salvando…" : editing ? "Salvar alterações" : "Criar produto"}
          </button>
          <button
            type="button"
            className="btn-secondary"
            disabled={saving}
            onClick={() => {
              resetForm(form.categoryId);
              setError("");
              setSuccess("");
            }}
          >
            Cancelar
          </button>
        </div>
      </form>

      <ul className="space-y-3">
        {products.map((p) => {
          const listImageSrc = productImageSrc(p.imageUrl || p.imagePath, "card");
          return (
          <li key={p.id} className="card-surface flex flex-wrap items-center justify-between gap-2 p-3">
            <span className="flex min-w-0 items-center gap-3">
              {listImageSrc ? (
                <ProductImage
                  src={listImageSrc}
                  alt=""
                  className="h-14 w-14 shrink-0 rounded-lg object-cover ring-1 ring-white/10"
                />
              ) : null}
              <span>
                {p.name} · {formatBrlFromCents(numberToCents(Number(p.price)))} ·{" "}
                {p.available ? "disponível" : "esgotado"}
              </span>
            </span>
            <span className="space-x-2 text-sm">
              <button type="button" className="text-cheese hover:text-ember" onClick={() => startEdit(p)}>
                Editar
              </button>
              <button
                type="button"
                className="text-flame hover:text-cheese"
                onClick={() => adminApi.deleteProduct(p.id).then(refresh)}
              >
                Excluir
              </button>
            </span>
          </li>
          );
        })}
      </ul>
    </div>
  );
}
