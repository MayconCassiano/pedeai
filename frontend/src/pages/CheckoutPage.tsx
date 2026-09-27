import { FormEvent, useEffect, useMemo, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { publicApi } from "../api";
import { cartFingerprint, clearCart, loadCart } from "../cart";
import { clearCheckoutAttempt, readAttempt, resolveCheckoutAttemptKey } from "../checkoutAttempt";
import { clearCheckoutDraft, readCheckoutDraft, writeCheckoutDraft } from "../checkoutDraft";
import CustomerHeader from "../components/CustomerHeader";
import StepBack from "../components/StepBack";
import { formatBRL } from "../money";
import { buildOrderPreview } from "../orderPreview";
import { formatBrazilMobileMask, isValidBrazilMobile, PHONE_PLACEHOLDER, toBrazilE164 } from "../phone";
import type { Catalog, FulfillmentType, PaymentMethod, Store } from "../types";
import { openWhatsAppIfSuccess } from "../whatsapp";

export default function CheckoutPage() {
  const navigate = useNavigate();
  const [items] = useState(() => loadCart());
  const fingerprint = useMemo(() => cartFingerprint(items), [items]);
  const [store, setStore] = useState<Store | null>(null);
  const [catalog, setCatalog] = useState<Catalog | null>(null);
  const draft = useMemo(() => readCheckoutDraft(), []);
  const [name, setName] = useState(draft?.name ?? "");
  const [phone, setPhone] = useState(() => formatBrazilMobileMask(draft?.phone ?? ""));
  const [type, setType] = useState<FulfillmentType>(draft?.type ?? "PICKUP");
  const [payment, setPayment] = useState<PaymentMethod>(draft?.payment ?? "PIX");
  const [street, setStreet] = useState(draft?.street ?? "");
  const [number, setNumber] = useState(draft?.number ?? "");
  const [complement, setComplement] = useState(draft?.complement ?? "");
  const [neighborhood, setNeighborhood] = useState(draft?.neighborhood ?? "");
  const [city, setCity] = useState(draft?.city ?? "");
  const [error, setError] = useState("");
  const [sending, setSending] = useState(false);
  const submittingRef = useRef(false);

  useEffect(() => {
    publicApi.store().then((r) => {
      setStore(r.data);
      setType((current) => {
        if (current === "PICKUP" && !r.data.pickupEnabled && r.data.deliveryEnabled) {
          return "DELIVERY";
        }
        if (current === "DELIVERY" && !r.data.deliveryEnabled && r.data.pickupEnabled) {
          return "PICKUP";
        }
        return current;
      });
    });
    publicApi.catalog().then((r) => setCatalog(r.data)).catch(() => undefined);
  }, []);

  useEffect(() => {
    writeCheckoutDraft({ name, phone, type, payment, street, number, complement, neighborhood, city });
  }, [name, phone, type, payment, street, number, complement, neighborhood, city]);

  const preview = useMemo(
    () => buildOrderPreview(items, store, type, catalog),
    [items, store, type, catalog]
  );

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submittingRef.current || sending) {
      return;
    }
    setError("");
    if (!isValidBrazilMobile(phone)) {
      setError("Informe um celular com DDD e 9 dígitos. Exemplo: (81) 99998-1042");
      return;
    }
    const before = readAttempt();
    const key = resolveCheckoutAttemptKey(fingerprint);
    console.info("[CHECKOUT] submit", {
      idempotencyKey: key,
      fingerprint,
      reusedOpenAttempt: before?.key === key,
    });
    submittingRef.current = true;
    setSending(true);
    const body = {
      customerName: name,
      customerPhone: toBrazilE164(phone),
      fulfillmentType: type,
      paymentMethod: payment,
      address:
        type === "DELIVERY"
          ? { street, number, complement, neighborhood, city }
          : null,
      items: items.map((i) => ({
        productId: i.productId,
        quantity: i.quantity,
        notes: i.notes,
        extras: i.extras.map((ex) => ({ extraId: ex.extraId, quantity: ex.quantity })),
      })),
    };
    try {
      const { status, data } = await publicApi.createOrder(body, key);
      console.info("[CHECKOUT] response", {
        status,
        orderCode: data.orderCode,
        orderDate: data.orderDate,
        route: `/pedido/${data.orderDate}/${data.orderCode}`,
      });
      clearCheckoutAttempt();
      clearCheckoutDraft();
      console.info("[CHECKOUT] attempt cleared", { remaining: readAttempt() });
      clearCart();
      sessionStorage.setItem(
        `hamburgueria.order.${data.orderDate}.${data.orderCode}`,
        JSON.stringify(data)
      );
      openWhatsAppIfSuccess(status, data.whatsappUrl, data.message);
      navigate(`/pedido/${data.orderDate}/${data.orderCode}`);
    } catch (err: unknown) {
      // Keep the same attempt key so a network/timeout retry can replay safely.
      setError(err instanceof Error ? err.message : "Não foi possível enviar o pedido");
    } finally {
      submittingRef.current = false;
      setSending(false);
    }
  }

  if (items.length === 0) {
    return (
      <div className="page-shell">
        <CustomerHeader store={store} />
        <div className="mx-auto max-w-3xl px-4 pt-4">
          <StepBack to="/carrinho" />
        </div>
        <p className="muted p-8">Carrinho vazio.</p>
      </div>
    );
  }

  return (
    <div className="page-shell">
      <CustomerHeader store={store} />
      <main className="mx-auto max-w-3xl px-4 pb-7 pt-4 sm:pb-10">
        <StepBack to="/carrinho" />
        <h1 className="page-title mt-4 text-center">Revisão do pedido</h1>
        <p className="mt-3 text-center text-sm muted">
          A forma de pagamento é só uma informação para a hamburgueria. O site não processa pagamentos.
        </p>

        <section className="card-surface mt-6 p-4 text-cream/90 sm:p-5">
          <h2 className="checkout-section-title">Seu pedido</h2>
          <ul className="mt-4 space-y-3">
            {preview.lines.map((line) => (
              <li key={line.key} className="border-b border-white/5 pb-3 last:border-0 last:pb-0">
                <p className="font-semibold text-cream">{line.name}</p>
                <div className="mt-1 flex items-baseline justify-between gap-3 text-sm">
                  <span className="text-mist">{line.quantity}x</span>
                  <span className="tabular-nums text-cream">{formatBRL(line.productAmount)}</span>
                </div>
                {line.extras.map((extra) => (
                  <div key={extra.extraId} className="mt-1 flex items-baseline justify-between gap-3 text-sm">
                    <span className="muted">
                      {extra.name}
                      {extra.quantity > 1 ? ` ×${extra.quantity}` : ""}
                    </span>
                    <span className="tabular-nums text-cream">{formatBRL(extra.amount)}</span>
                  </div>
                ))}
              </li>
            ))}
          </ul>
          <dl className="order-summary-totals">
            <div>
              <dt>Subtotal</dt>
              <dd>{formatBRL(preview.subtotal)}</dd>
            </div>
            {preview.showFreight && (
              <div>
                <dt>Frete</dt>
                <dd>{formatBRL(preview.deliveryFee)}</dd>
              </div>
            )}
            <div className="order-summary-total">
              <dt>Total</dt>
              <dd>{formatBRL(preview.total)}</dd>
            </div>
          </dl>
        </section>

        <form onSubmit={onSubmit} className="card-surface mt-6 space-y-5 p-5 sm:p-6">
          <section className="checkout-section">
            <h2 className="checkout-section-title">Dados do cliente</h2>
            <div className="space-y-3">
              <div>
                <label className="mb-1 block text-sm text-cream/90">Nome</label>
                <input
                  className="field-input"
                  required
                  placeholder="Como devemos chamar você"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                />
              </div>
              <div>
                <label className="mb-1 block text-sm text-cream/90">Telefone</label>
                <input
                  className="field-input"
                  required
                  type="tel"
                  inputMode="numeric"
                  autoComplete="tel"
                  maxLength={16}
                  placeholder={PHONE_PLACEHOLDER}
                  value={phone}
                  onChange={(e) => setPhone(formatBrazilMobileMask(e.target.value))}
                />
              </div>
            </div>
          </section>

          <section className="checkout-section">
            <h2 className="checkout-section-title">Entrega</h2>
            <div
              className={`segmented ${store?.pickupEnabled && store?.deliveryEnabled ? "grid-cols-2" : "grid-cols-1"}`}
            >
              {store?.pickupEnabled && (
                <label className={`segmented-btn ${type === "PICKUP" ? "segmented-btn-active" : ""}`}>
                  <input
                    type="radio"
                    className="sr-only"
                    checked={type === "PICKUP"}
                    onChange={() => setType("PICKUP")}
                  />
                  Retirada
                </label>
              )}
              {store?.deliveryEnabled && (
                <label className={`segmented-btn ${type === "DELIVERY" ? "segmented-btn-active" : ""}`}>
                  <input
                    type="radio"
                    className="sr-only"
                    checked={type === "DELIVERY"}
                    onChange={() => setType("DELIVERY")}
                  />
                  Entrega
                </label>
              )}
            </div>
          </section>

          {type === "DELIVERY" && (
            <section className="checkout-section">
              <h2 className="checkout-section-title">Endereço</h2>
              <div className="grid gap-3 md:grid-cols-2">
                <input className="field-input" required placeholder="Rua" value={street} onChange={(e) => setStreet(e.target.value)} />
                <input className="field-input" required placeholder="Número" value={number} onChange={(e) => setNumber(e.target.value)} />
                <input className="field-input" placeholder="Complemento" value={complement} onChange={(e) => setComplement(e.target.value)} />
                <input className="field-input" required placeholder="Bairro" value={neighborhood} onChange={(e) => setNeighborhood(e.target.value)} />
                <input className="field-input md:col-span-2" required placeholder="Cidade" value={city} onChange={(e) => setCity(e.target.value)} />
              </div>
            </section>
          )}

          <section className="checkout-section">
            <h2 className="checkout-section-title">Pagamento</h2>
            <p className="text-xs muted">Informe apenas a intenção. Nenhum pagamento é processado neste site.</p>
            <div className="mt-3 grid grid-cols-3 gap-2">
              {(["PIX", "DINHEIRO", "CARTAO"] as PaymentMethod[]).map((m) => (
                <label
                  key={m}
                  className={`segmented-btn border border-white/10 ${payment === m ? "segmented-btn-active" : ""}`}
                >
                  <input
                    type="radio"
                    className="sr-only"
                    checked={payment === m}
                    onChange={() => setPayment(m)}
                  />
                  {m === "CARTAO" ? "Cartão" : m === "DINHEIRO" ? "Dinheiro" : "PIX"}
                </label>
              ))}
            </div>
          </section>

          {error && <p className="whitespace-pre-line text-flame">{error}</p>}
          <button disabled={sending} className="btn-primary w-full !py-3 text-base">
            {sending ? "Enviando..." : "Confirmar pedido"}
          </button>
        </form>
      </main>
    </div>
  );
}
