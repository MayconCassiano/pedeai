import { FormEvent, useEffect, useState } from "react";
import { adminApi } from "../../api";

export default function AdminExtras() {
  const [rows, setRows] = useState<any[]>([]);
  const [form, setForm] = useState({ id: 0, name: "", price: "0", available: true, active: true });

  async function refresh() {
    setRows((await adminApi.extras()).data);
  }
  useEffect(() => {
    refresh();
  }, []);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    await adminApi.saveExtra(
      { name: form.name, price: Number(form.price), available: form.available, active: form.active },
      form.id || undefined
    );
    setForm({ id: 0, name: "", price: "0", available: true, active: true });
    refresh();
  }

  return (
    <div>
      <h1 className="section-title mb-4">Adicionais</h1>
      <form onSubmit={onSubmit} className="mb-6 flex flex-wrap gap-2">
        <input className="field-input max-w-xs" placeholder="Nome" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
        <input className="field-input max-w-[8rem]" placeholder="Preço" value={form.price} onChange={(e) => setForm({ ...form, price: e.target.value })} />
        <button className="btn-primary">Salvar</button>
      </form>
      <ul className="space-y-2">
        {rows.map((e) => (
          <li key={e.id} className="card-surface flex justify-between p-3">
            <span>{e.name} · {e.price}</span>
            <span className="space-x-3 text-sm">
              <button className="text-cheese hover:text-ember" onClick={() => setForm({ id: e.id, name: e.name, price: String(e.price), available: e.available, active: e.active })}>Editar</button>
              <button className="text-flame hover:text-cheese" onClick={() => adminApi.deleteExtra(e.id).then(refresh)}>Excluir</button>
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}
