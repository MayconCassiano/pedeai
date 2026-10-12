import { useEffect } from "react";
import { publicApiFor } from "./api";
import type { Store } from "./types";

export const STORE_CLOSED_MESSAGE = "Estamos fechados no momento";
export const STORE_REFRESH_MS = 30_000;

export function isStoreOpen(store: { open?: boolean } | null | undefined): boolean {
  return store?.open !== false;
}

export function canShop(store: { open?: boolean } | null | undefined): boolean {
  return isStoreOpen(store);
}

export function nextStoreOpen(store: { open?: boolean } | null | undefined): boolean {
  return !isStoreOpen(store);
}

export function withStoreOpen<T extends { open?: boolean }>(
  settings: T,
  open = isStoreOpen(settings)
): T & { open: boolean } {
  return { ...settings, open };
}

export function applyStoreOpenResponse<T extends { open?: boolean }>(
  current: T,
  data: { open?: boolean } | null | undefined
): T & { open: boolean } {
  if (!data || typeof data.open !== "boolean") {
    throw new Error("Não foi possível confirmar o status da loja");
  }
  return { ...current, ...data, open: data.open };
}

export function storeOpenFeedback(open: boolean): string {
  return open ? "Loja aberta" : "Loja fechada";
}

export function usePublicStoreRefresh(onStore: (store: Store) => void, enabled = true, slug?: string) {
  useEffect(() => {
    if (!enabled) {
      return;
    }
    let cancelled = false;
    async function refresh() {
      try {
        const { data } = await publicApiFor(slug).store();
        if (!cancelled) {
          onStore(data);
        }
      } catch {
        /* keep the last known store */
      }
    }
    const timer = window.setInterval(() => {
      void refresh();
    }, STORE_REFRESH_MS);
    const onVisible = () => {
      if (document.visibilityState === "visible") {
        void refresh();
      }
    };
    document.addEventListener("visibilitychange", onVisible);
    return () => {
      cancelled = true;
      window.clearInterval(timer);
      document.removeEventListener("visibilitychange", onVisible);
    };
  }, [enabled, onStore, slug]);
}
