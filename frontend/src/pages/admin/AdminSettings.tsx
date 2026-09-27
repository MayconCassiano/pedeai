import { FormEvent, useEffect, useState } from "react";
import { adminApi } from "../../api";
import { isValidBrazilWhatsApp, normalizeBrazilWhatsApp } from "../../whatsappE164";

export default function AdminSettings() {
  const [form, setForm] = useState<any>(null);
  const [ok, setOk] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    adminApi.settings().then((r) => setForm(r.data));
  }, []);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setOk("");
    setError("");
    const whatsappE164 = normalizeBrazilWhatsApp(form.whatsappE164);
    if (!isValidBrazilWhatsApp(whatsappE164)) {
      setError("Informe o WhatsApp com 55 + DDD + número. Exemplo: 558199981042");
      return;
    }
    try {
      const { data } = await adminApi.saveSettings({
        name: form.name,
        whatsappE164,
        address: form.address,
        deliveryEnabled: form.deliveryEnabled,
        pickupEnabled: form.pickupEnabled,
        deliveryFee: Number(form.deliveryFee),
        minOrderAmount: form.minOrderAmount === "" || form.minOrderAmount == null ? null : Number(form.minOrderAmount),
        hoursText: form.hoursText,
        instagramUrl: form.instagramUrl ?? "",
      });
      setForm(data);
      setOk("Salvo");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Não foi possível salvar as configurações");
    }
  }

  if (!form) {
    return <p className="muted">Carregando...</p>;
  }

  return (
    <form onSubmit={onSubmit} className="card-surface max-w-xl space-y-3 p-6">
      <h1 className="section-title">Configurações</h1>
      <input className="field-input" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
      <label className="block space-y-1 text-sm text-cream/90">
        WhatsApp
        <input
          className="field-input"
          maxLength={32}
          value={form.whatsappE164}
          onChange={(e) => setForm({ ...form, whatsappE164: e.target.value })}
          placeholder="558199981042"
        />
        <span className="block text-xs muted">Formato E.164, sem + e sem espaços. Brasil: 55 + DDD + número. Ex.: 558199981042</span>
      </label>
      <label className="block space-y-1 text-sm text-cream/90">
        Instagram
        <input
          className="field-input"
          value={form.instagramUrl ?? ""}
          onChange={(e) => setForm({ ...form, instagramUrl: e.target.value })}
          placeholder="https://instagram.com/seu-perfil"
        />
      </label>
      <label className="block space-y-1 text-sm text-cream/90">
        Endereço
        <textarea className="field-input" value={form.address ?? ""} onChange={(e) => setForm({ ...form, address: e.target.value })} />
      </label>
      <label className="flex gap-2 text-cream/90"><input type="checkbox" className="accent-ember" checked={form.pickupEnabled} onChange={(e) => setForm({ ...form, pickupEnabled: e.target.checked })} />Retirada</label>
      <label className="flex gap-2 text-cream/90"><input type="checkbox" className="accent-ember" checked={form.deliveryEnabled} onChange={(e) => setForm({ ...form, deliveryEnabled: e.target.checked })} />Entrega</label>
      <input className="field-input" value={form.deliveryFee} onChange={(e) => setForm({ ...form, deliveryFee: e.target.value })} placeholder="Taxa de entrega" />
      <input className="field-input" value={form.minOrderAmount ?? ""} onChange={(e) => setForm({ ...form, minOrderAmount: e.target.value })} placeholder="Pedido mínimo" />
      <input className="field-input" value={form.hoursText ?? ""} onChange={(e) => setForm({ ...form, hoursText: e.target.value })} placeholder="Horário" />
      {error && <p className="text-sm text-flame">{error}</p>}
      {ok && <p className="text-cheese">{ok}</p>}
      <button className="btn-primary">Salvar</button>
    </form>
  );
}
