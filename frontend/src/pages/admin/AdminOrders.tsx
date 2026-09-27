import { useEffect, useRef, useState } from "react";
import { adminApi } from "../../api";

const NEW_ORDER_SOUND = "/sounds/new-order.mp3";
const POLL_MS = 5000;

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
  const [orders, setOrders] = useState<any[]>([]);
  const [detail, setDetail] = useState<any | null>(null);
  const [error, setError] = useState("");
  const [updating, setUpdating] = useState(false);
  const [updatingPayment, setUpdatingPayment] = useState(false);
  const [soundOn, setSoundOn] = useState(false);
  const knownIds = useRef<Set<number> | null>(null);
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const refreshSeq = useRef(0);
  const detailRef = useRef<HTMLDivElement | null>(null);
  const [detailDock, setDetailDock] = useState(0);
  const [summaryOpen, setSummaryOpen] = useState(true);

  function orderAudio() {
    if (!audioRef.current) {
      audioRef.current = new Audio(NEW_ORDER_SOUND);
    }
    return audioRef.current;
  }

  function notifyNewOrder() {
    const audio = orderAudio();
    audio.currentTime = 0;
    void audio.play().then(() => {
      setSoundOn(true);
    }).catch(() => {
      /* autoplay blocked until the admin enables sound */
    });
  }

  async function enableSound() {
    const audio = orderAudio();
    try {
      audio.muted = true;
      await audio.play();
      audio.pause();
      audio.currentTime = 0;
      audio.muted = false;
      setSoundOn(true);
    } catch {
      setSoundOn(false);
    }
  }

  async function refresh() {
    const seq = ++refreshSeq.current;
    const { data } = await adminApi.orders();
    if (seq !== refreshSeq.current) {
      return;
    }
    const ids = data.map((order) => Number(order.id));
    if (knownIds.current === null) {
      knownIds.current = new Set(ids);
    } else {
      let hasNew = false;
      for (const id of ids) {
        if (!knownIds.current.has(id)) {
          knownIds.current.add(id);
          hasNew = true;
        }
      }
      if (hasNew) {
        notifyNewOrder();
      }
    }
    setOrders(data);
  }

  useEffect(() => {
    let cancelled = false;
    const timer = window.setInterval(() => {
      refresh().catch((e: unknown) => {
        if (!cancelled) {
          setError(e instanceof Error ? e.message : "Não foi possível atualizar os pedidos");
        }
      });
    }, POLL_MS);
    refresh().catch((e: unknown) => {
      if (!cancelled) {
        setError(e instanceof Error ? e.message : "Não foi possível carregar os pedidos");
      }
    });
    return () => {
      cancelled = true;
      window.clearInterval(timer);
    };
  }, []);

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
        <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
          <h1 className="section-title">Pedidos</h1>
          <button
            type="button"
            className={`rounded-lg border px-3 py-1.5 text-sm ${
              soundOn
                ? "border-gold/40 text-gold"
                : "border-white/10 text-cream/80 hover:border-gold/30 hover:text-cream"
            }`}
            onClick={() => {
              void enableSound();
            }}
          >
            {soundOn ? "🔔 Som ativado" : "🔔 Ativar som"}
          </button>
        </div>
        {error && <p className="mb-3 text-flame">{error}</p>}
        <ul className="space-y-2">
          {orders.map((o) => (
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
          <p className="price-tag mt-3">
            Total {Number(detail.total).toLocaleString("pt-BR", { style: "currency", currency: "BRL" })}
          </p>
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
