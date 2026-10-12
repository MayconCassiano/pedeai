import { useEffect, useMemo, useState } from "react";
import { useAdminApi } from "../../adminScope";
import PeriodFilter from "../../components/PeriodFilter";
import { visibleTopProducts } from "../../historyClear";
import { formatBRL } from "../../money";
import { resolvePeriod, type PeriodPreset } from "../../period";
import type { SalesDashboard } from "../../types";

function formatDay(iso: string) {
  const [, month, day] = iso.split("-");
  return `${day}/${month}`;
}

export default function AdminDashboard() {
  const adminApi = useAdminApi();
  const today = useMemo(() => new Date(), []);
  const initial = resolvePeriod("today", today);
  const [preset, setPreset] = useState<PeriodPreset>("today");
  const [from, setFrom] = useState(initial.from);
  const [to, setTo] = useState(initial.to);
  const [data, setData] = useState<SalesDashboard | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [expanded, setExpanded] = useState(false);

  function applyPreset(next: PeriodPreset) {
    const range = resolvePeriod(next, today, { from, to });
    setPreset(next);
    setFrom(range.from);
    setTo(range.to);
    setExpanded(false);
  }

  function applyCustom(next: { from: string; to: string }) {
    const range = resolvePeriod("custom", today, next);
    setPreset("custom");
    setFrom(range.from);
    setTo(range.to);
  }

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    adminApi
      .dashboard(from, to)
      .then((res) => {
        if (!cancelled) {
          setError("");
          setData(res.data);
        }
      })
      .catch((e) => {
        if (!cancelled) {
          setError(e instanceof Error ? e.message : "Não foi possível carregar o dashboard");
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [adminApi, from, to]);

  const maxSale = Math.max(0, ...(data?.dailySales.map((day) => Number(day.amount)) ?? []));
  const products = data?.topProducts ?? [];
  const visible = visibleTopProducts(products, expanded);

  return (
    <div className="space-y-8">
      <div>
        <h1 className="section-title">Dashboard</h1>
        <p className="mt-2 text-sm muted">Indicadores apenas de pedidos concluídos no período.</p>
      </div>

      {error && <p className="admin-alert admin-alert-error" role="alert">{error}</p>}
      {loading && !data && <div className="grid gap-3 sm:grid-cols-3"><div className="admin-skeleton" /><div className="admin-skeleton" /><div className="admin-skeleton" /></div>}

      <div className="grid gap-3 sm:grid-cols-3">
        <article className="card-surface p-4">
          <p className="text-xs uppercase tracking-[0.16em] text-mist">Total de pedidos</p>
          <p className="mt-2 font-display text-4xl text-cream">{data?.totalOrders ?? 0}</p>
        </article>
        <article className="card-surface p-4">
          <p className="text-xs uppercase tracking-[0.16em] text-mist">Valor recebido</p>
          <p className="mt-2 font-display text-4xl text-gold">{formatBRL(Number(data?.receivedAmount ?? 0))}</p>
        </article>
        <article className="card-surface p-4">
          <p className="text-xs uppercase tracking-[0.16em] text-mist">Ticket médio</p>
          <p className="mt-2 font-display text-4xl text-cream">{formatBRL(Number(data?.averageTicket ?? 0))}</p>
        </article>
      </div>

      <section className="card-surface space-y-4 p-4">
        <h2 className="text-sm font-semibold uppercase tracking-[0.14em] text-gold">Período</h2>
        <PeriodFilter preset={preset} from={from} to={to} onPreset={applyPreset} onCustom={applyCustom} />
      </section>

      <section className="card-surface space-y-4 p-4">
        <h2 className="text-sm font-semibold uppercase tracking-[0.14em] text-gold">Vendas</h2>
        {!data || data.dailySales.length === 0 ? (
          <p className="text-sm muted">Nenhuma venda concluída no período.</p>
        ) : (
          <div className="flex min-h-[12rem] items-end gap-2 overflow-x-auto pb-2">
            {data.dailySales.map((day) => {
              const amount = Number(day.amount);
              const height = maxSale > 0 ? Math.max(8, (amount / maxSale) * 140) : 8;
              return (
                <div key={day.date} className="flex min-w-[2.4rem] flex-1 flex-col items-center gap-2">
                  <span className="text-[10px] text-gold">{formatBRL(amount)}</span>
                  <div
                    className="w-full rounded-t-md bg-ember/80"
                    style={{ height }}
                    title={`${day.date}: ${formatBRL(amount)}`}
                  />
                  <span className="text-[10px] text-mist">{formatDay(day.date)}</span>
                </div>
              );
            })}
          </div>
        )}
      </section>

      <section className="card-surface space-y-4 p-4">
        <h2 className="text-sm font-semibold uppercase tracking-[0.14em] text-gold">Produtos mais vendidos</h2>
        {products.length === 0 ? (
          <p className="text-sm muted">Nenhuma venda concluída no período.</p>
        ) : (
          <>
            <ol className="space-y-2">
              {visible.map((product, index) => (
                <li key={product.productName} className="flex items-baseline justify-between gap-3 text-sm">
                  <span className="text-cream">
                    {index + 1}. {product.productName}
                  </span>
                  <span className="muted">{product.quantity} vendidos</span>
                </li>
              ))}
            </ol>
            {products.length > visible.length && (
              <button type="button" className="btn-secondary text-xs" onClick={() => setExpanded(true)}>
                Ver todos
              </button>
            )}
          </>
        )}
      </section>
    </div>
  );
}
