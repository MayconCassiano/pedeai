import { useState } from "react";
import { canShareUrl, copyText, publicCatalogUrl, shareUrl } from "../catalogLink";

export function CatalogLinkPanel({ slug, open }: { slug: string; open?: boolean }) {
  const url = publicCatalogUrl(window.location.origin, slug);
  const [notice, setNotice] = useState("");
  const [error, setError] = useState("");
  if (!url) {
    return null;
  }
  const closed = open === false;
  return (
    <section className="admin-public-link max-w-xl space-y-3 p-6">
      <div className="flex flex-wrap items-center gap-2">
        <h2 className="section-title text-lg">Link público do cardápio</h2>
        <span className="admin-badge admin-badge-ok">Público</span>
      </div>
      <p className="text-sm muted">
        {closed
          ? "Os clientes só poderão fazer pedidos quando a loja estiver aberta e configurada para receber pedidos."
          : "Clientes acessam o cardápio por este endereço, sem criar conta. Pedidos só entram com a loja aberta."}
      </p>
      <p className="break-all text-sm">{url}</p>
      <div className="flex flex-wrap gap-2">
        <button className="btn-primary" type="button" onClick={() => void onCopy(url, setNotice, setError)}>
          Copiar link do cardápio
        </button>
        {canShareUrl() && (
          <button className="btn-secondary" type="button" onClick={() => void onShare(url, setNotice, setError)}>
            Compartilhar
          </button>
        )}
      </div>
      {notice && <p className="text-sm text-cheese">{notice}</p>}
      {error && <p className="text-sm text-flame">{error}</p>}
    </section>
  );
}

export function PrivateInviteLink({ url }: { url: string }) {
  const [notice, setNotice] = useState("");
  const [error, setError] = useState("");
  return (
    <div className="admin-private-link space-y-2 p-3 text-sm">
      <div className="flex flex-wrap items-center gap-2">
        <p className="font-semibold">Convite administrativo</p>
        <span className="admin-badge admin-badge-warn">Privado</span>
      </div>
      <p className="muted">
        Envie este link manualmente ao responsável. Não há envio automático de e-mail. Ele não será exibido de novo.
      </p>
      <p className="break-all">{url}</p>
      <button className="btn-primary" type="button" onClick={() => void onCopy(url, setNotice, setError)}>
        Copiar link do convite
      </button>
      {notice && <p className="text-cheese">{notice}</p>}
      {error && <p className="text-flame">{error}</p>}
    </div>
  );
}

async function onCopy(
  url: string,
  setNotice: (value: string) => void,
  setError: (value: string) => void
) {
  setError("");
  try {
    await copyText(url);
    setNotice("Link copiado.");
  } catch (err) {
    setNotice("");
    setError(err instanceof Error ? err.message : "Não foi possível copiar o link.");
  }
}

async function onShare(
  url: string,
  setNotice: (value: string) => void,
  setError: (value: string) => void
) {
  setError("");
  try {
    const result = await shareUrl(url, "Cardápio");
    setNotice(result === "shared" ? "Link compartilhado." : "");
  } catch (err) {
    setNotice("");
    setError(err instanceof Error ? err.message : "Não foi possível compartilhar o link.");
  }
}
