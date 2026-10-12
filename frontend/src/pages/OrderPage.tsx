import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import CustomerHeader from "../components/CustomerHeader";
import { orderCacheKey, useCustomerScope } from "../customerScope";
import StepBack from "../components/StepBack";
import type { PublicOrder } from "../types";
import { resolveWhatsAppUrl } from "../whatsapp";

function money(v: number) {
  return Number(v).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

function matches(order: PublicOrder, orderDate: string, code: string) {
  return order.orderDate === orderDate && order.orderCode === code;
}

export default function OrderPage() {
  const { orderDate, code } = useParams();
  const { slug, href, api } = useCustomerScope();
  const home = href("/");
  const [order, setOrder] = useState<PublicOrder | null>(null);
  const [error, setError] = useState("");

  useEffect(() => {
    setError("");
    if (!orderDate || !code) {
      return;
    }
    const key = orderCacheKey(slug, orderDate, code);
    const cachedRaw = sessionStorage.getItem(key);
    let hasMatch = false;
    if (cachedRaw) {
      try {
        const parsed = JSON.parse(cachedRaw) as PublicOrder;
        if (matches(parsed, orderDate, code)) {
          hasMatch = true;
          setOrder(parsed);
        }
      } catch {
        /* ignore invalid cache */
      }
    }
    if (!hasMatch) {
      setOrder(null);
    }
    let cancelled = false;
    api
      .order(orderDate, code)
      .then((r) => {
        if (cancelled) {
          return;
        }
        if (!matches(r.data, orderDate, code)) {
          if (!hasMatch) {
            setError("Pedido não encontrado");
          }
          return;
        }
        setOrder(r.data);
        sessionStorage.setItem(key, JSON.stringify(r.data));
      })
      .catch((e) => {
        if (cancelled || hasMatch) {
          return;
        }
        setError(e instanceof Error ? e.message : "Pedido não encontrado");
      });
    return () => {
      cancelled = true;
    };
  }, [orderDate, code, slug, api]);

  const visible = order && orderDate && code && matches(order, orderDate, code) ? order : null;

  return (
    <div className="page-shell">
      <CustomerHeader />
      <main className="mx-auto max-w-3xl px-4 pb-7 pt-4 sm:pb-10">
        <StepBack to={home} />
        <h1 className="page-title mt-4 text-center">Pedido {code}</h1>
        {error && (
          <p className="feedback-error mt-4" role="alert">
            {error}
          </p>
        )}
        {!visible && !error && <p className="loading-pulse mt-8 text-center text-sm muted">Carregando pedido…</p>}
        {visible && (
          <div className="card-surface mt-6 space-y-4 p-5 sm:p-6">
            <div className="rounded-2xl border border-ember/30 bg-ember/10 px-4 py-3">
              <p className="text-sm font-semibold uppercase tracking-wide text-ember">Confirmado</p>
              <p className="mt-1 text-cream/90">
                Data: <span className="font-bold text-cream">{visible.orderDate}</span>
              </p>
              <p className="text-cream/90">
                Código: <span className="font-bold text-cream">{visible.orderCode}</span>
              </p>
              <p className="text-sm muted">Status: {visible.status}</p>
            </div>

            <div className="space-y-1 text-sm">
              <p className="muted">Subtotal: {money(Number(visible.subtotal))}</p>
              {Number(visible.discountAmount) > 0 && (
                <p className="muted">
                  Desconto{visible.discountName ? ` · ${visible.discountName}` : ""}: -
                  {money(Number(visible.discountAmount))}
                </p>
              )}
              <p className="muted">Taxa: {money(Number(visible.deliveryFee))}</p>
              <p className="price-tag !text-2xl">Total: {money(Number(visible.total))}</p>
            </div>

            <div>
              <p className="checkout-section-title mb-2">Resumo</p>
              <pre className="whitespace-pre-wrap rounded-xl border border-white/10 bg-ink p-4 text-sm leading-relaxed text-cream/85">
                {visible.message}
              </pre>
            </div>

            <a
              className="btn-whatsapp min-h-11 w-full !py-3 text-center text-base"
              href={resolveWhatsAppUrl(visible.whatsappUrl, visible.message)}
              target="_blank"
              rel="noreferrer"
            >
              Abrir WhatsApp novamente
            </a>
          </div>
        )}
        <Link to={home} className="mt-6 inline-flex min-h-11 items-center font-medium text-cheese hover:text-ember">
          Voltar ao cardápio
        </Link>
      </main>
    </div>
  );
}
