import { FormEvent, useEffect, useState } from "react";
import { adminApi } from "../../api";

export default function AdminCategories() {
  const [rows, setRows] = useState<any[]>([]);
  const [name, setName] = useState("");
  const [editing, setEditing] = useState<number | null>(null);

  async function refresh() {
    setRows((await adminApi.categories()).data);
  }
  useEffect(() => {
    refresh();
  }, []);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    await adminApi.saveCategory({ name, sortOrder: 0, active: true }, editing ?? undefined);
    setName("");
    setEditing(null);
    refresh();
  }

  return (
    <div>
      <h1 className="section-title mb-4">Categorias</h1>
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
              <button className="text-flame hover:text-cheese" onClick={() => adminApi.deleteCategory(c.id).then(refresh)}>Excluir</button>
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}
