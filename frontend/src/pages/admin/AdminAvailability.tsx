import { useEffect, useState } from "react";
import { useAdminApi } from "../../adminScope";

type ProductRow = {
  id: number;
  name: string;
  available: boolean;
};

export default function AdminAvailability() {
  const adminApi = useAdminApi();
  const [products, setProducts] = useState<ProductRow[]>([]);
  const [error, setError] = useState("");

  async function refresh() {
    const { data } = await adminApi.products();
    setProducts(data as ProductRow[]);
  }

  useEffect(() => {
    refresh().catch((e) => setError(e instanceof Error ? e.message : "Não foi possível carregar os produtos"));
  }, [adminApi]);

  async function toggle(product: ProductRow) {
    setError("");
    const available = !product.available;
    setProducts((rows) => rows.map((row) => (row.id === product.id ? { ...row, available } : row)));
    try {
      await adminApi.patchProduct(product.id, { available });
    } catch (e) {
      setProducts((rows) =>
        rows.map((row) => (row.id === product.id ? { ...row, available: product.available } : row))
      );
      setError(e instanceof Error ? e.message : "Não foi possível salvar a disponibilidade");
    }
  }

  return (
    <div className="space-y-4">
      <h1 className="section-title">Disponibilidade</h1>
      <p className="text-sm muted">Marcado significa disponível no cardápio. Desmarcado fica esgotado.</p>
      {error && <p className="admin-alert admin-alert-error" role="alert">{error}</p>}
      <ul className="space-y-3">
        {products.map((product) => (
          <li key={product.id} className="card-surface flex flex-wrap items-center justify-between gap-3 p-3">
            <span className="font-medium text-cream">{product.name}</span>
            <label className="inline-flex items-center gap-2 text-sm text-cream/90">
              <input
                type="checkbox"
                className="accent-ember"
                checked={product.available}
                onChange={() => toggle(product)}
              />
              {product.available ? "Disponível" : "Esgotado"}
            </label>
          </li>
        ))}
      </ul>
    </div>
  );
}
