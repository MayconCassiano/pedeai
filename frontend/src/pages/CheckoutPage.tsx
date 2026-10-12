import { FormEvent, useEffect, useMemo, useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { buildOrderPreview, mergeOrderPreview } from "../orderPreview";
import { useServerOrderTotals } from "../useServerOrderTotals";
import { cartFingerprint, clearCart, loadCart, saveCart } from "../cart";
import { clearCheckoutAttempt, readAttempt, resolveCheckoutAttemptKey } from "../checkoutAttempt";
import { clearCheckoutDraft, readCheckoutDraft, writeCheckoutDraft } from "../checkoutDraft";
import { orderCacheKey, useCustomerScope } from "../customerScope";
import CartMorph from "../components/CartMorph";
import CustomerHeader from "../components/CustomerHeader";
import StepBack from "../components/StepBack";
import { formatBRL } from "../money";
import { formatBrazilMobileMask, isValidBrazilMobile, PHONE_PLACEHOLDER, toBrazilE164 } from "../phone";
import type { CartItem, Catalog, FulfillmentType, PaymentMethod, Store } from "../types";
import { canShop, STORE_CLOSED_MESSAGE, usePublicStoreRefresh } from "../storeOpen";
import { openWhatsAppIfSuccess } from "../whatsapp";

export default function CheckoutPage() {
  const navigate = useNavigate();
  const { slug, href, api } = useCustomerScope();
  const [items, setItems] = useState<CartItem[]>(() => loadCart(slug));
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
  const serverTotals = useServerOrderTotals(items, type, slug);
  const submittingRef = useRef(false);
  const backTo = href("/");

  useEffect(() => {
    setItems(loadCart(slug));
  }, [slug]);

  useEffect(() => {
    api.store().then((r) => {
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
    api.catalog().then((r) => setCatalog(r.data)).catch(() => undefined);
  }, [api]);

  usePublicStoreRefresh(setStore, Boolean(store), slug);
  const shoppingOpen = canShop(store);

  useEffect(() => {
    writeCheckoutDraft({ name, phone, type, payment, street, number, complement, neighborhood, city });
  }, [name, phone, type, payment, street, number, complement, neighborhood, city]);

  const localPreview = useMemo(
    () => buildOrderPreview(items, store, type, catalog),
    [items, store, type, catalog]
  );
  const preview = mergeOrderPreview(localPreview, serverTotals);

  function updateItems(next: CartItem[]) {
    saveCart(next, slug);
    setItems(next);
  }

  function setQuantity(key: string, quantity: number) {
    updateItems(
      items.map((item) => (item.key === key ? { ...item, quantity: Math.max(1, quantity) } : item))
    );
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submittingRef.current || sending || items.length === 0 || !shoppingOpen) {
      if (!shoppingOpen) {
        setError(STORE_CLOSED_MESSAGE);
      }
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
    const whatsappTab = window.open("about:blank", "hamburgueria-whatsapp");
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
      const { status, data } = await api.createOrder(body, key);
      console.info("[CHECKOUT] response", {
        status,
        orderCode: data.orderCode,
        orderDate: data.orderDate,
        route: `/pedido/${data.orderDate}/${data.orderCode}`,
      });
      clearCheckoutAttempt();
      clearCheckoutDraft();
      console.info("[CHECKOUT] attempt cleared", { remaining: readAttempt() });
      clearCart(slug);
      sessionStorage.setItem(orderCacheKey(slug, data.orderDate, data.orderCode), JSON.stringify(data));
      openWhatsAppIfSuccess(status, data.whatsappUrl, data.message, whatsappTab);
      navigate(href(`/pedido/${data.orderDate}/${data.orderCode}`));
    } catch (err: unknown) {
      if (whatsappTab && !whatsappTab.closed) {
        whatsappTab.close();
      }
      // Keep the same attempt key so a network/timeout retry can replay safely.
      setError(err instanceof Error ? err.message : "Não foi possível enviar o pedido");
    } finally {
      submittingRef.current = false;
      setSending(false);
    }
  }

  if (items.length === 0) {
    return (
      <CartMorph>
      <div className="page-shell">
        <CustomerHeader store={store} shoppingLocked={!shoppingOpen} />
        <main className="mx-auto max-w-3xl px-4 pb-7 pt-4 sm:pb-10">
          <StepBack to={backTo} />
          <h1 className="page-title mt-4 text-center">Seu pedido</h1>
          <p className="mt-3 text-center text-sm muted">Nenhum item ainda.</p>
          <div className="card-surface mt-8 p-8 text-center">
            <p className="muted">Seu carrinho está vazio.</p>
            <Link to={backTo} className="btn-primary mt-5 inline-flex min-h-11">
              Ver cardápio
            </Link>
          </div>
        </main>
      </div>
      </CartMorph>
    );
  }

  return (
    <CartMorph>
    <div className="page-shell">
      <CustomerHeader store={store} shoppingLocked={!shoppingOpen} />
      <main className="mx-auto max-w-3xl px-4 pb-7 pt-4 sm:pb-10">
        <StepBack to={backTo} />
        <h1 className="page-title mt-4 text-center">Revisão do pedido</h1>
        <p className="mt-3 text-center text-sm muted">
          Confira os itens, preencha seus dados e confirme. A forma de pagamento é só uma informação
          para a hamburgueria. O site não processa pagamentos.
        </p>
        {!shoppingOpen && (
          <p className="store-closed-banner mt-4" role="status">
            {STORE_CLOSED_MESSAGE}
          </p>
        )}

        <section className="card-surface mt-6 p-4 text-cream/90 sm:p-5">
          <div className="flex items-center justify-between gap-3">
            <h2 className="checkout-section-title">Seu pedido</h2>
            <Link to={backTo} className="text-xs font-semibold uppercase tracking-[0.12em] text-gold/90 hover:text-gold">
              Adicionar itens
            </Link>
          </div>
          <ul className="mt-4 space-y-4">
            {items.map((item) => {
              const line = preview.lines.find((entry) => entry.key === item.key);
              if (!line) {
                return null;
              }
              return (
                <li key={item.key} className="checkout-line">
                  <div className="min-w-0">
                    <p className="font-semibold text-cream">{line.name}</p>
                    {item.extras.length > 0 && (
                      <p className="mt-1 text-sm text-mist">
                        Adicionais: {item.extras.map((e) => `${e.name}${e.quantity > 1 ? ` ×${e.quantity}` : ""}`).join(", ")}
                      </p>
                    )}
                    {item.notes && <p className="mt-1 text-sm text-cream/80">Obs: {item.notes}</p>}
                    <div className="mt-2 space-y-1 text-sm">
                      <div className="flex items-baseline justify-between gap-3">
                        <span className="text-mist">Produto</span>
                        <span className="tabular-nums text-cream">{formatBRL(line.productAmount)}</span>
                      </div>
                      {line.extras.map((extra) => (
                        <div key={extra.extraId} className="flex items-baseline justify-between gap-3">
                          <span className="muted">
                            {extra.name}
                            {extra.quantity > 1 ? ` ×${extra.quantity}` : ""}
                          </span>
                          <span className="tabular-nums text-cream">{formatBRL(extra.amount)}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                  <div className="mt-3 flex items-center justify-between gap-3">
                    <div className="qty-stepper">
                      <button
                        type="button"
                        aria-label="Diminuir quantidade"
                        onClick={() => setQuantity(item.key, item.quantity - 1)}
                      >
                        −
                      </button>
                      <span className="min-w-6 text-center text-sm tabular-nums text-cream" aria-live="polite">
                        {item.quantity}
                      </span>
                      <button
                        type="button"
                        aria-label="Aumentar quantidade"
                        onClick={() => setQuantity(item.key, item.quantity + 1)}
                      >
                        +
                      </button>
                    </div>
                    <button
                      type="button"
                      className="min-h-11 text-sm font-medium text-flame hover:text-gold"
                      onClick={() => updateItems(items.filter((entry) => entry.key !== item.key))}
                    >
                      Remover
                    </button>
                  </div>
                </li>
              );
            })}
          </ul>
          <dl className="order-summary-totals">
            <div>
              <dt>Subtotal</dt>
              <dd>{formatBRL(preview.subtotal)}</dd>
            </div>
            {preview.discountAmount > 0 && (
              <div>
                <dt>{preview.discountName ? `Desconto · ${preview.discountName}` : "Desconto"}</dt>
                <dd>-{formatBRL(preview.discountAmount)}</dd>
              </div>
            )}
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

        <form id="checkout-form" onSubmit={onSubmit} className="card-surface mt-6 space-y-5 p-5 sm:p-6">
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
            {!store && <p className="loading-pulse text-sm muted">Carregando opções…</p>}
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
            <section className="checkout-section checkout-section-enter">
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

          {error && (
            <p className="feedback-error whitespace-pre-line" role="alert">
              {error}
            </p>
          )}
        </form>

        <div className="checkout-sticky-bar">
          <div className="min-w-0">
            <p className="text-[11px] uppercase tracking-[0.14em] text-mist">Total</p>
            <p className="text-lg font-bold tabular-nums text-gold">{formatBRL(preview.total)}</p>
          </div>
          {shoppingOpen ? (
            <button
              type="submit"
              form="checkout-form"
              disabled={sending}
              className="btn-primary min-h-11 min-w-[10.5rem] !py-3 text-base"
            >
              {sending ? "Enviando..." : "Confirmar pedido"}
            </button>
          ) : (
            <p className="max-w-[12rem] text-right text-sm font-medium text-cream" role="status">
              {STORE_CLOSED_MESSAGE}
            </p>
          )}
        </div>
      </main>
    </div>
    </CartMorph>
  );
}
