import { FormEvent, useEffect, useState } from "react";
import { setToken } from "../../api";
import { useAdminApi, useAdminScope } from "../../adminScope";
import { validateEmailChange, validatePasswordChange } from "../../adminAccount";
import { writeAdminNotice } from "../../adminAuth";
import { isValidBrazilWhatsApp, normalizeBrazilWhatsApp } from "../../whatsappE164";
import {
  applyStoreOpenResponse,
  isStoreOpen,
  nextStoreOpen,
  storeOpenFeedback,
  withStoreOpen,
} from "../../storeOpen";
import { CatalogLinkPanel } from "../../components/StoreLinks";

function logoutAfterCredentialChange(notice: string) {
  writeAdminNotice(notice);
  setToken(null);
  window.location.replace("/admin/login");
}

export default function AdminSettings() {
  const adminApi = useAdminApi();
  const { slug } = useAdminScope();
  const [form, setForm] = useState<any>(null);
  const [ok, setOk] = useState("");
  const [error, setError] = useState("");
  const [accountEmail, setAccountEmail] = useState("");
  const [emailForm, setEmailForm] = useState({ email: "", currentPassword: "" });
  const [passwordForm, setPasswordForm] = useState({
    currentPassword: "",
    newPassword: "",
    confirmation: "",
  });
  const [emailError, setEmailError] = useState("");
  const [passwordError, setPasswordError] = useState("");
  const [savingEmail, setSavingEmail] = useState(false);
  const [savingPassword, setSavingPassword] = useState(false);
  const [savingOpen, setSavingOpen] = useState(false);
  const [openFeedback, setOpenFeedback] = useState("");
  const [openError, setOpenError] = useState("");

  useEffect(() => {
    adminApi
      .settings()
      .then((r) => setForm(withStoreOpen(r.data)))
      .catch((err) => {
        setError(err instanceof Error ? err.message : "Não foi possível carregar as configurações");
      });
    if (slug) {
      return;
    }
    adminApi.account().then((r) => {
      setAccountEmail(r.data.email);
      setEmailForm((current) => ({ ...current, email: r.data.email }));
    });
  }, [adminApi, slug]);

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
      setForm(withStoreOpen(data));
      setOk("Salvo");
    } catch (e) {
      setError(e instanceof Error ? e.message : "Não foi possível salvar as configurações");
    }
  }

  async function onChangeEmail(e: FormEvent) {
    e.preventDefault();
    setEmailError("");
    const validation = validateEmailChange(emailForm.email, emailForm.currentPassword, accountEmail);
    if (validation) {
      setEmailError(validation);
      return;
    }
    setSavingEmail(true);
    try {
      await adminApi.changeEmail(emailForm.email, emailForm.currentPassword);
      logoutAfterCredentialChange("E-mail atualizado. Entre novamente.");
    } catch (err) {
      setEmailError(err instanceof Error ? err.message : "Não foi possível alterar o e-mail");
      setSavingEmail(false);
    }
  }

  async function onChangePassword(e: FormEvent) {
    e.preventDefault();
    setPasswordError("");
    const validation = validatePasswordChange(
      passwordForm.currentPassword,
      passwordForm.newPassword,
      passwordForm.confirmation
    );
    if (validation) {
      setPasswordError(validation);
      return;
    }
    setSavingPassword(true);
    try {
      await adminApi.changePassword(passwordForm.currentPassword, passwordForm.newPassword);
      logoutAfterCredentialChange("Senha atualizada. Entre novamente.");
    } catch (err) {
      setPasswordError(err instanceof Error ? err.message : "Não foi possível alterar a senha");
      setSavingPassword(false);
    }
  }

  async function onToggleOpen() {
    if (savingOpen || form == null) {
      return;
    }
    const previous = form;
    const next = nextStoreOpen(form);
    setSavingOpen(true);
    setOpenError("");
    setOpenFeedback("Salvando...");
    try {
      const { data } = await adminApi.setStoreOpen(next);
      const updated = applyStoreOpenResponse(previous, data);
      setForm(updated);
      setOpenFeedback(storeOpenFeedback(updated.open));
    } catch (err) {
      setForm(previous);
      setOpenFeedback("");
      setOpenError(err instanceof Error ? err.message : "Não foi possível atualizar o status da loja");
    } finally {
      setSavingOpen(false);
    }
  }

  if (!form) {
    return <p className={error ? "text-sm text-flame" : "muted"}>{error || "Carregando..."}</p>;
  }

  const storeOpen = isStoreOpen(form);

  return (
    <div className="space-y-6">
      <section className="card-surface max-w-xl space-y-3 p-6">
        <h2 className="section-title text-lg">Status da loja</h2>
        <p className="text-sm muted">
          Controle manual. A loja {storeOpen ? "está aceitando pedidos" : "não está aceitando pedidos"}.
        </p>
        <div className="flex items-center justify-between gap-4">
          <p className="font-semibold uppercase tracking-[0.12em] text-cream">
            {storeOpen ? "LOJA ABERTA" : "LOJA FECHADA"}
          </p>
          <button
            type="button"
            role="switch"
            aria-checked={storeOpen}
            aria-label={storeOpen ? "Loja aberta" : "Loja fechada"}
            disabled={savingOpen}
            onClick={() => void onToggleOpen()}
            className="admin-switch"
          >
            <span className="admin-switch-thumb" />
          </button>
        </div>
        {savingOpen && <p className="text-sm muted">Salvando...</p>}
        {openFeedback && !savingOpen && <p className="admin-alert admin-alert-ok" role="status">{openFeedback}</p>}
        {openError && <p className="admin-alert admin-alert-error" role="alert">{openError}</p>}
      </section>
      {slug && <CatalogLinkPanel slug={slug} open={storeOpen} />}
      <form onSubmit={onSubmit} className="card-surface max-w-xl space-y-3 p-6">
        <h1 className="section-title">Configurações</h1>
        <label className="block space-y-1 text-sm text-cream/90">
          Nome da loja
          <input className="field-input" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
        </label>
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
        <label className="block space-y-1 text-sm text-cream/90">
          Taxa de entrega (R$)
          <input
            className="field-input"
            inputMode="decimal"
            value={form.deliveryFee}
            onChange={(e) => setForm({ ...form, deliveryFee: e.target.value })}
            placeholder="Ex.: 8,00"
          />
          <span className="block text-xs muted">Valor em reais cobrado quando o pedido for para entrega.</span>
        </label>
        <label className="block space-y-1 text-sm text-cream/90">
          Pedido mínimo (R$)
          <input
            className="field-input"
            inputMode="decimal"
            value={form.minOrderAmount ?? ""}
            onChange={(e) => setForm({ ...form, minOrderAmount: e.target.value })}
            placeholder="Ex.: 0"
          />
          <span className="block text-xs muted">Valor mínimo do pedido. Use 0 se não houver mínimo.</span>
        </label>
        <label className="block space-y-1 text-sm text-cream/90">
          Horário de funcionamento
          <input
            className="field-input"
            value={form.hoursText ?? ""}
            onChange={(e) => setForm({ ...form, hoursText: e.target.value })}
            placeholder="Ex.: Ter–Dom 18h–23h"
          />
        </label>
        {error && <p className="admin-alert admin-alert-error" role="alert">{error}</p>}
        {ok && <p className="admin-alert admin-alert-ok" role="status">{ok}</p>}
        <button className="btn-primary">Salvar</button>
      </form>
      {!slug && (
      <>
      <form onSubmit={onChangeEmail} className="card-surface max-w-xl space-y-3 p-6">
        <h2 className="section-title text-lg">Segurança</h2>
        <p className="text-sm muted">Altere o e-mail de acesso. A senha atual é obrigatória.</p>
        <label className="block space-y-1 text-sm text-cream/90">
          E-mail / login
          <input
            className="field-input"
            type="email"
            autoComplete="username"
            value={emailForm.email}
            onChange={(e) => setEmailForm({ ...emailForm, email: e.target.value })}
          />
        </label>
        <label className="block space-y-1 text-sm text-cream/90">
          Senha atual
          <input
            className="field-input"
            type="password"
            autoComplete="current-password"
            value={emailForm.currentPassword}
            onChange={(e) => setEmailForm({ ...emailForm, currentPassword: e.target.value })}
          />
        </label>
        {emailError && <p className="admin-alert admin-alert-error" role="alert">{emailError}</p>}
        <button className="btn-primary" disabled={savingEmail}>
          {savingEmail ? "Salvando..." : "Atualizar e-mail"}
        </button>
      </form>
      <form onSubmit={onChangePassword} className="card-surface max-w-xl space-y-3 p-6">
        <h2 className="section-title text-lg">Alterar senha</h2>
        <label className="block space-y-1 text-sm text-cream/90">
          Senha atual
          <input
            className="field-input"
            type="password"
            autoComplete="current-password"
            value={passwordForm.currentPassword}
            onChange={(e) => setPasswordForm({ ...passwordForm, currentPassword: e.target.value })}
          />
        </label>
        <label className="block space-y-1 text-sm text-cream/90">
          Nova senha
          <input
            className="field-input"
            type="password"
            autoComplete="new-password"
            value={passwordForm.newPassword}
            onChange={(e) => setPasswordForm({ ...passwordForm, newPassword: e.target.value })}
          />
        </label>
        <label className="block space-y-1 text-sm text-cream/90">
          Confirmar nova senha
          <input
            className="field-input"
            type="password"
            autoComplete="new-password"
            value={passwordForm.confirmation}
            onChange={(e) => setPasswordForm({ ...passwordForm, confirmation: e.target.value })}
          />
        </label>
        {passwordError && <p className="admin-alert admin-alert-error" role="alert">{passwordError}</p>}
        <button className="btn-primary" disabled={savingPassword}>
          {savingPassword ? "Salvando..." : "Atualizar senha"}
        </button>
      </form>
      </>
      )}
    </div>
  );
}
