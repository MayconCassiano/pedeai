import { useEffect, useMemo, useRef, useState } from "react";
import { adminApi } from "../../api";
import PeriodFilter from "../../components/PeriodFilter";
import { canConfirmDelete, canDeleteHistory } from "../../historyClear";
import { applyOrderFilters } from "../../orderFilters";
import { resolvePeriod, type PeriodPreset } from "../../period";
import { useAdminOrderMonitor } from "./AdminOrderMonitor";

const ALL_STATUSES = ["RECEBIDO", "EM_PREPARO", "PRONTO", "SAIU_ENTREGA", "CONCLUIDO", "CANCELADO"] as const;

type Status = (typeof ALL_STATUSES)[number];

// Mirrors OrderService.ALLOWED_TRANSITIONS; the backend is the authority.
const ALLOWED_TRANSITIONS: Record<Status, Status[]> = {
  RECEBIDO: ["EM_PREPARO", "CANCELADO"],
  EM_PREPARO: ["PRONTO", "CANCELADO"],
  PRONTO: ["SAIU_ENTREGA", "CONCLUIDO", "CANCELADO"],
  SAIU_ENTREGA: ["CONCLUIDO", "CANCELADO"],
  CONCLUIDO: [],
  CANCELADO: [],
};

function nextStatuses(current: Status | undefined, delivery: boolean): Status[] {
  if (!current) {
    return [];
  }
  return (ALLOWED_TRANSITIONS[current] ?? []).filter((s) => {
    if (s === "SAIU_ENTREGA") {
      return delivery;
    }
    if (s === "CONCLUIDO" && current === "PRONTO") {
      return !delivery;
    }
    return true;
  });
}

// CANCELADO is not a step: it is a separate terminal action.
const DELIVERY_STEPS: Status[] = ["RECEBIDO", "EM_PREPARO", "PRONTO", "SAIU_ENTREGA", "CONCLUIDO"];
const PICKUP_STEPS: Status[] = ["RECEBIDO", "EM_PREPARO", "PRONTO", "CONCLUIDO"];

const STEP_LABELS: Record<Status, string> = {
  RECEBIDO: "Recebido",
  EM_PREPARO: "Em preparo",
  PRONTO: "Pronto",
  SAIU_ENTREGA: "Saiu entrega",
  CONCLUIDO: "Concluído",
  CANCELADO: "Cancelado",
};

function statusTone(status: string): "red" | "yellow" | "green" {
  if (status === "CANCELADO") {
    return "red";
  }
  if (status === "RECEBIDO" || status === "EM_PREPARO") {
    return "yellow";
  }
  return "green";
}

function downloadBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 2000);
}

function statusLabelClass(status: string): string {
  const tone = statusTone(status);
  if (tone === "red") {
    return "rounded px-1.5 py-0.5 text-xs font-semibold bg-red-600/90 text-white";
  }
  if (tone === "yellow") {
    return "rounded px-1.5 py-0.5 text-xs font-semibold bg-amber-500/90 text-ink";
  }
  return "rounded px-1.5 py-0.5 text-xs font-semibold bg-emerald-600/90 text-white";
}

function StatusProgress({
  steps,
  current,
  nextStep,
  cancelled,
  busy,
  onAdvance,
}: {
  steps: Status[];
  current: Status;
  nextStep?: Status;
  cancelled: boolean;
  busy: boolean;
  onAdvance: (status: Status) => void;
}) {
  const lastIndex = steps.length - 1;
  const currentIndex = cancelled ? -1 : steps.indexOf(current);
  const finished = !cancelled && currentIndex === lastIndex;
  const fillRatio = cancelled || currentIndex < 0 ? 0 : finished ? 1 : currentIndex / lastIndex;
  const inset = `${50 / steps.length}%`;

  return (
    <div className="-mx-1 overflow-x-auto px-3 py-5">
      <div
        className={`relative ${steps.length > 4 ? "min-w-[22rem]" : "min-w-[17rem]"}`}
        role="list"
        aria-label="Andamento do pedido"
      >
        <div
          className="pointer-events-none absolute top-[13px] h-0.5 overflow-hidden rounded-full bg-white/10 sm:top-[17px]"
          style={{ left: inset, right: inset }}
        >
          <div
            className={`h-full rounded-full transition-[width] duration-300 ${
              cancelled ? "bg-white/10" : "bg-emerald-500/80"
            }`}
            style={{ width: `${fillRatio * 100}%` }}
          />
        </div>
        <ol className="relative flex items-start">
          {steps.map((step, i) => {
            const done = currentIndex >= 0 && (i < currentIndex || finished);
            const isCurrent = i === currentIndex && !finished;
            const isNext = !cancelled && step === nextStep;
            const circleBase =
              "grid h-7 w-7 shrink-0 place-items-center rounded-full border text-[11px] font-bold transition sm:h-9 sm:w-9 sm:text-sm";
            const circleTone = done
              ? "border-emerald-400/70 bg-emerald-600 text-white"
              : isCurrent
                ? "border-amber-300 bg-amber-500 text-ink ring-2 ring-amber-200/55 shadow-glow"
                : isNext
                  ? "border-amber-400/70 bg-ink text-amber-200 hover:border-amber-300 hover:bg-amber-500/15"
                  : "border-white/10 bg-[#161616] text-mist/40";
            const labelTone = done
              ? "text-emerald-200/90"
              : isCurrent
                ? "text-amber-200"
                : isNext
                  ? "text-amber-200/85"
                  : "text-mist/50";
            const mark = done ? "✓" : isCurrent ? "●" : "○";
            const node = (
              <>
                <span className={`${circleBase} ${circleTone}`}>{mark}</span>
                <span
                  className={`mt-1.5 max-w-[4.6rem] text-center text-[9px] uppercase leading-tight tracking-[0.04em] sm:max-w-none sm:text-[11px] sm:tracking-[0.08em] ${labelTone} ${
                    isCurrent ? "font-bold" : "font-semibold"
                  }`}
                >
                  {STEP_LABELS[step]}
                </span>
                {isNext && (
                  <span className="mt-0.5 text-[9px] font-semibold uppercase tracking-[0.08em] text-amber-300/80">
                    Avançar
                  </span>
                )}
              </>
            );

            return (
              <li key={step} className="flex min-w-0 flex-1 flex-col items-center px-0.5" role="listitem">
                {isNext ? (
                  <button
                    type="button"
                    disabled={busy}
                    aria-label={`Avançar para ${STEP_LABELS[step]}`}
                    className="flex flex-col items-center disabled:cursor-not-allowed disabled:opacity-60"
                    onClick={() => onAdvance(step)}
                  >
                    {node}
                  </button>
                ) : (
                  <div
                    className="flex flex-col items-center"
                    aria-current={isCurrent ? "step" : undefined}
                  >
                    {node}
                  </div>
                )}
              </li>
            );
          })}
        </ol>
      </div>
    </div>
  );
}

export default function AdminOrders() {
  const { orders, error: monitorError, refresh } = useAdminOrderMonitor();
  const [detail, setDetail] = useState<any | null>(null);
  const [error, setError] = useState("");
  const [updating, setUpdating] = useState(false);
  const [updatingPayment, setUpdatingPayment] = useState(false);
  const detailRef = useRef<HTMLDivElement | null>(null);
  const [detailDock, setDetailDock] = useState(0);
  const [summaryOpen, setSummaryOpen] = useState(true);
  const [listPeriod, setListPeriod] = useState<"all" | PeriodPreset>("all");
  const today = useMemo(() => new Date(), []);
  const defaultRange = resolvePeriod("last30", today);
  const [listFrom, setListFrom] = useState(defaultRange.from);
  const [listTo, setListTo] = useState(defaultRange.to);
  const [statusFilter, setStatusFilter] = useState("");
  const [fulfillmentFilter, setFulfillmentFilter] = useState("");
  const [paidFilter, setPaidFilter] = useState<"" | "true" | "false">("");
  const [clearPreset, setClearPreset] = useState<PeriodPreset>("last30");
  const [clearFrom, setClearFrom] = useState(defaultRange.from);
  const [clearTo, setClearTo] = useState(defaultRange.to);
  const [clearCount, setClearCount] = useState<number | null>(null);
  const [xlsxGenerated, setXlsxGenerated] = useState(false);
  const [confirmed, setConfirmed] = useState(false);
  const [clearBusy, setClearBusy] = useState(false);

  useEffect(() => {
    setSummaryOpen(true);
  }, [detail?.id]);

  useEffect(() => {
    const el = detailRef.current;
    if (!detail || !el) {
      setDetailDock(0);
      return;
    }
    const measure = () => {
      const mobile = window.matchMedia("(max-width: 1023px)").matches;
      if (!mobile) {
        setDetailDock(0);
        return;
      }
      if (!summaryOpen) {
        const tab = el.querySelector<HTMLElement>("[data-summary-tab]");
        setDetailDock(tab ? tab.getBoundingClientRect().height : 52);
        return;
      }
      setDetailDock(el.getBoundingClientRect().height);
    };
    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(el);
    window.addEventListener("resize", measure);
    return () => {
      observer.disconnect();
      window.removeEventListener("resize", measure);
    };
  }, [detail, summaryOpen]);

  const listRange = listPeriod === "all" ? { from: "", to: "" } : resolvePeriod(listPeriod, today, { from: listFrom, to: listTo });
  const visibleOrders = applyOrderFilters(orders, {
    from: listRange.from,
    to: listRange.to,
    status: statusFilter,
    fulfillmentType: fulfillmentFilter,
    paymentPaid: paidFilter,
  });

  function resetClear() {
    setClearCount(null);
    setXlsxGenerated(false);
    setConfirmed(false);
  }

  async function previewClear() {
    setError("");
    setClearBusy(true);
    try {
      const { data } = await adminApi.historyPreview(clearFrom, clearTo);
      setClearCount(data.count);
      setXlsxGenerated(false);
      setConfirmed(false);
    } catch (e: unknown) {
      setError(e instanceof Error ? e.message : "Não foi possível consultar o histórico");
    } finally {
      setClearBusy(false);
    }
  }

  async function exportClear() {
    setError("");
    setClearBusy(true);
    try {
      const blob = await adminApi.historyExport(clearFrom, clearTo);
      downloadBlob(blob, `historico-pedidos-${clearFrom}-${clearTo}.xlsx`);
      setXlsxGenerated(true);
    } catch (e: unknown) {
      setXlsxGenerated(false);
      setConfirmed(false);
      setError(e instanceof Error ? e.message : "Não foi possível gerar o relatório");
    } finally {
      setClearBusy(false);
    }
  }

  async function confirmClear() {
    if (
      !canDeleteHistory({
        previewed: clearCount !== null,
        count: clearCount ?? 0,
        xlsxGenerated,
        confirmed,
      })
    ) {
      return;
    }
    setError("");
    setClearBusy(true);
    try {
      await adminApi.historyClear(clearFrom, clearTo);
      resetClear();
      setDetail(null);
      await refresh();
    } catch (e: unknown) {
      setError(e instanceof Error ? e.message : "Não foi possível limpar o histórico");
    } finally {
      setClearBusy(false);
    }
  }

  const isDelivery = detail?.fulfillmentType === "DELIVERY";
  const steps = isDelivery ? DELIVERY_STEPS : PICKUP_STEPS;
  const allowedNext = nextStatuses(detail?.status, isDelivery);
  const stepIndex = detail ? steps.indexOf(detail.status) : -1;
  const candidate = stepIndex >= 0 ? steps[stepIndex + 1] : undefined;
  // Only the next sequential step, and only if the backend also allows it.
  const nextStep = candidate && allowedNext.includes(candidate) ? candidate : undefined;
  const canCancel = allowedNext.includes("CANCELADO");

  async function changeStatus(next: Status) {
    if (!detail?.id || updating || detail.status === next) {
      return;
    }
    const allowed = nextStatuses(detail.status, detail.fulfillmentType === "DELIVERY");
    if (!allowed.includes(next)) {
      return;
    }
    // The bar only ever asks for the immediate next step, or a discrete cancel.
    if (next !== "CANCELADO" && next !== nextStep) {
      return;
    }
    setError("");
    setUpdating(true);
    try {
      const { data } = await adminApi.patchStatus(detail.id, next);
      setDetail(data);
      await refresh();
    } catch (e: unknown) {
      setError(e instanceof Error ? e.message : "Não foi possível alterar o status");
    } finally {
      setUpdating(false);
    }
  }

  async function changePayment(paid: boolean) {
    if (!detail?.id || updatingPayment || detail.paymentPaid === paid) {
      return;
    }
    setError("");
    setUpdatingPayment(true);
    try {
      const { data } = await adminApi.patchPayment(detail.id, paid);
      setDetail(data);
      await refresh();
    } catch (e: unknown) {
      setError(e instanceof Error ? e.message : "Não foi possível atualizar o pagamento");
    } finally {
      setUpdatingPayment(false);
    }
  }

  return (
    <div className="grid gap-6 lg:grid-cols-2">
      <div>
        <h1 className="section-title mb-4">Pedidos</h1>
        {(error || monitorError) && <p className="mb-3 text-flame">{error || monitorError}</p>}
        <div className="mb-4 grid gap-2 sm:grid-cols-2">
          <label className="text-xs text-mist">
            Período
            <select
              className="field-input mt-1 py-2 text-sm"
              value={listPeriod}
              onChange={(e) => {
                const next = e.target.value as "all" | PeriodPreset;
                setListPeriod(next);
                if (next !== "all") {
                  const range = resolvePeriod(next, today, { from: listFrom, to: listTo });
                  setListFrom(range.from);
                  setListTo(range.to);
                }
              }}
            >
              <option value="all">Todos</option>
              <option value="today">Hoje</option>
              <option value="yesterday">Ontem</option>
              <option value="last7">Últimos 7 dias</option>
              <option value="last30">Últimos 30 dias</option>
              <option value="thisMonth">Este mês</option>
              <option value="lastMonth">Mês anterior</option>
              <option value="custom">Personalizado</option>
            </select>
          </label>
          <label className="text-xs text-mist">
            Status
            <select
              className="field-input mt-1 py-2 text-sm"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
            >
              <option value="">Todos</option>
              {ALL_STATUSES.map((status) => (
                <option key={status} value={status}>
                  {STEP_LABELS[status]}
                </option>
              ))}
            </select>
          </label>
          <label className="text-xs text-mist">
            Atendimento
            <select
              className="field-input mt-1 py-2 text-sm"
              value={fulfillmentFilter}
              onChange={(e) => setFulfillmentFilter(e.target.value)}
            >
              <option value="">Todos</option>
              <option value="DELIVERY">Entrega</option>
              <option value="PICKUP">Retirada</option>
            </select>
          </label>
          <label className="text-xs text-mist">
            Pagamento
            <select
              className="field-input mt-1 py-2 text-sm"
              value={paidFilter}
              onChange={(e) => setPaidFilter(e.target.value as "" | "true" | "false")}
            >
              <option value="">Todos</option>
              <option value="true">Pago</option>
              <option value="false">Não pago</option>
            </select>
          </label>
        </div>
        {listPeriod === "custom" && (
          <div className="mb-4 grid gap-2 sm:grid-cols-2">
            <input
              type="date"
              className="field-input py-2 text-sm"
              value={listFrom}
              onChange={(e) => setListFrom(e.target.value)}
            />
            <input
              type="date"
              className="field-input py-2 text-sm"
              value={listTo}
              onChange={(e) => setListTo(e.target.value)}
            />
          </div>
        )}
        <div className="card-surface mb-4 space-y-3 p-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-sm font-semibold text-cream">Limpar histórico</h2>
            <button type="button" className="btn-secondary text-xs" disabled={clearBusy} onClick={() => void previewClear()}>
              Limpar histórico
            </button>
          </div>
          <PeriodFilter
            preset={clearPreset}
            from={clearFrom}
            to={clearTo}
            onPreset={(next) => {
              const range = resolvePeriod(next, today, { from: clearFrom, to: clearTo });
              setClearPreset(next);
              setClearFrom(range.from);
              setClearTo(range.to);
              resetClear();
            }}
            onCustom={(next) => {
              const range = resolvePeriod("custom", today, next);
              setClearPreset("custom");
              setClearFrom(range.from);
              setClearTo(range.to);
              resetClear();
            }}
          />
          {clearCount !== null && (
            <p className="text-sm text-cream">
              {clearCount} pedido{clearCount === 1 ? "" : "s"} concluído(s) ou cancelado(s) serão excluídos.
            </p>
          )}
          {clearCount !== null && (
            <div className="flex flex-wrap items-center gap-3">
              <button type="button" className="btn-secondary text-xs" disabled={clearBusy} onClick={() => void exportClear()}>
                Gerar relatório
              </button>
              {canConfirmDelete({ xlsxGenerated }) && (
                <label className="inline-flex items-center gap-2 text-sm text-cream">
                  <input
                    type="checkbox"
                    className="accent-ember"
                    checked={confirmed}
                    onChange={(e) => setConfirmed(e.target.checked)}
                  />
                  Confirmar exclusão
                </label>
              )}
              {canDeleteHistory({
                previewed: clearCount !== null,
                count: clearCount ?? 0,
                xlsxGenerated,
                confirmed,
              }) && (
                <button type="button" className="btn-primary text-xs" disabled={clearBusy} onClick={() => void confirmClear()}>
                  Excluir pedidos
                </button>
              )}
            </div>
          )}
        </div>
        <ul className="space-y-2">
          {visibleOrders.map((o) => (
            <li key={o.id}>
              <button
                className="card-surface w-full p-3 text-left transition hover:border-ember/50"
                onClick={() =>
                  adminApi
                    .order(o.id)
                    .then((r) => {
                      setError("");
                      setSummaryOpen(true);
                      setDetail(r.data);
                    })
                    .catch((e) => setError(e.message))
                }
              >
                <span className="font-semibold text-cream">
                  {o.orderDate} · {o.publicCode}
                </span>
                <span className="muted"> · </span>
                <span className={statusLabelClass(o.status)}>{o.status}</span>
                {o.paymentPaid && <span className="ml-2 rounded px-1.5 py-0.5 text-xs font-semibold bg-emerald-600/90 text-white">PAGO</span>}
                <span className="muted"> · {o.customerName}</span>
              </button>
            </li>
          ))}
        </ul>
        {detailDock > 0 && <div className="lg:hidden" style={{ height: detailDock }} aria-hidden />}
      </div>
      {detail && (
        <div
          ref={detailRef}
          className={`card-surface p-6 max-lg:fixed max-lg:inset-x-0 max-lg:bottom-0 max-lg:z-30 max-lg:rounded-b-none max-lg:border-x-0 max-lg:border-t max-lg:border-white/15 max-lg:bg-[#141414] max-lg:pt-0 max-lg:shadow-[0_-12px_28px_rgba(0,0,0,0.5)] max-lg:pb-[max(1.5rem,env(safe-area-inset-bottom))] max-lg:transition-transform max-lg:duration-300 max-lg:ease-out ${
            summaryOpen
              ? "max-lg:max-h-[min(58vh,32rem)] max-lg:translate-y-0 max-lg:overflow-x-hidden max-lg:overflow-y-auto"
              : "max-lg:max-h-none max-lg:translate-y-[calc(100%-3rem-max(1.5rem,env(safe-area-inset-bottom,0px)))] max-lg:overflow-hidden"
          }`}
        >
          <div
            data-summary-tab
            className="mb-3 hidden h-12 shrink-0 items-center justify-between max-lg:flex"
          >
            {summaryOpen ? (
              <>
                <span className="text-xs font-semibold uppercase tracking-[0.14em] text-mist">Resumo</span>
                <button
                  type="button"
                  aria-label="Fechar resumo"
                  className="grid h-8 w-8 place-items-center rounded-lg text-lg leading-none text-mist transition hover:bg-white/5 hover:text-cream"
                  onClick={() => setSummaryOpen(false)}
                >
                  ×
                </button>
              </>
            ) : (
              <button
                type="button"
                className="h-full w-full text-left text-sm font-semibold text-gold"
                onClick={() => setSummaryOpen(true)}
              >
                Ver resumo
              </button>
            )}
          </div>
          <h2 className="text-xl font-semibold text-cream">
            {detail.orderDate} · {detail.publicCode}
          </h2>
          <p className="mt-1 text-sm muted">
            {detail.customerName} · {detail.customerPhone}
          </p>
          <p className="mt-1 text-sm text-cream/85">
            Status atual: <span className={statusLabelClass(detail.status)}>{detail.status}</span>
            {detail.paymentPaid && (
              <span className="ml-2 rounded px-1.5 py-0.5 text-xs font-semibold bg-emerald-600/90 text-white">PAGO</span>
            )}
            <span className="muted"> · {detail.fulfillmentType}</span>
          </p>
          <p className="text-sm text-cream/85">Intenção de pagamento: {detail.paymentMethod}</p>
          <ul className="mt-3 text-sm text-cream/90">
            {detail.items?.map((i: any, idx: number) => (
              <li key={idx}>
                {i.quantity}x {i.productName}
                {i.extras?.length ? ` + ${i.extras.map((e: any) => e.name).join(", ")}` : ""}
              </li>
            ))}
          </ul>
          <div className="mt-3 space-y-1 text-sm">
            {detail.subtotal != null && (
              <p className="muted">
                Subtotal {Number(detail.subtotal).toLocaleString("pt-BR", { style: "currency", currency: "BRL" })}
              </p>
            )}
            {Number(detail.discountAmount) > 0 && (
              <p className="muted">
                Desconto{detail.discountName ? ` · ${detail.discountName}` : ""} -
                {Number(detail.discountAmount).toLocaleString("pt-BR", { style: "currency", currency: "BRL" })}
              </p>
            )}
            {detail.deliveryFee != null && Number(detail.deliveryFee) > 0 && (
              <p className="muted">
                Frete {Number(detail.deliveryFee).toLocaleString("pt-BR", { style: "currency", currency: "BRL" })}
              </p>
            )}
            <p className="price-tag">
              Total {Number(detail.total).toLocaleString("pt-BR", { style: "currency", currency: "BRL" })}
            </p>
          </div>
          <div className="mt-5 rounded-xl border border-white/10 bg-ink/60 p-3 sm:p-4">
            <StatusProgress
              steps={steps}
              current={detail.status}
              nextStep={nextStep}
              cancelled={detail.status === "CANCELADO"}
              busy={updating}
              onAdvance={changeStatus}
            />
            <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-white/10 pt-3">
              {detail.status === "CANCELADO" ? (
                <span className="rounded-lg border border-red-500/50 bg-red-950/70 px-3 py-1.5 text-xs font-bold uppercase tracking-[0.12em] text-red-200">
                  Cancelado
                </span>
              ) : detail.status === "CONCLUIDO" ? (
                <span className="text-sm text-emerald-200/85">Pedido concluído.</span>
              ) : (
                <span className="text-xs muted">
                  {nextStep ? `Próxima etapa: ${STEP_LABELS[nextStep]}` : "Nenhuma etapa restante."}
                </span>
              )}
              {canCancel && (
                <button
                  type="button"
                  disabled={updating}
                  className="text-xs font-semibold text-red-300/80 underline-offset-4 transition hover:text-red-200 hover:underline disabled:cursor-not-allowed disabled:opacity-60"
                  onClick={() => changeStatus("CANCELADO")}
                >
                  Cancelar pedido
                </button>
              )}
            </div>
          </div>
          <div className="mt-3">
            <button
              type="button"
              disabled={updatingPayment}
              className={
                detail.paymentPaid
                  ? "rounded-lg border border-emerald-300 bg-emerald-600 px-2 py-1 text-xs font-semibold text-white ring-2 ring-emerald-200/50 disabled:cursor-not-allowed disabled:opacity-60"
                  : "rounded-lg border border-emerald-500/50 bg-emerald-950/70 px-2 py-1 text-xs font-semibold text-emerald-100 hover:border-emerald-300 disabled:cursor-not-allowed disabled:opacity-60"
              }
              onClick={() => changePayment(!detail.paymentPaid)}
            >
              {detail.paymentPaid ? "PAGO" : "Marcar como PAGO"}
            </button>
          </div>
          {updating && <p className="mt-2 text-sm muted">Atualizando status…</p>}
          {updatingPayment && <p className="mt-2 text-sm muted">Atualizando pagamento…</p>}
        </div>
      )}
    </div>
  );
}
