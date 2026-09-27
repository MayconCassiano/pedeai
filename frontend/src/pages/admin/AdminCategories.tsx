import { FormEvent, useEffect, useState } from "react";
import { adminApi } from "../../api";

export default function AdminCategories() {
  const [rows, setRows] = useState<any[]>([]);
  const [name, setName] = useState("");
  const [editing, setEditing] = useState<number | null>(null);
  const [error, setError] = useState("");

  async function refresh() {
    setRows((await adminApi.categories()).data);
  }
  useEffect(() => {
    refresh().catch((e) => setError(e instanceof Error ? e.message : "Não foi possível carregar as categorias"));
  }, []);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setError("");
    try {
      await adminApi.saveCategory({ name, sortOrder: 0, active: true }, editing ?? undefined);
      setName("");
      setEditing(null);
      await refresh();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Não foi possível salvar a categoria");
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
      {error && <p className="mb-3 text-sm text-flame">{error}</p>}
      <form onSubmit={onSubmit} className="mb-6 flex flex-wrap gap-2">
        <input className="field-input max-w-xs" value={name} onChange={(e) => setName(e.target.value)} placeholder="Nome" />
        <button className="btn-primary">Salvar</button>
      </form>
      <ul className="space-y-2">
        {rows.map((c) => (
          <li key={c.id} className="card-surface flex justify-between p-3">
            <span>{c.name}</span>
            <span className="space-x-3 text-sm">
              <button className="text-cheese hover:text-ember" onClick={() => { setEditing(c.id); setName(c.name); }}>Editar</button>
              <button className="text-flame hover:text-cheese" onClick={() => void remove(c.id)}>Excluir</button>
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}
