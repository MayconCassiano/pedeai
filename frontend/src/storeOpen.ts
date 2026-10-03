import { useEffect } from "react";
import { publicApi } from "./api";
import type { Store } from "./types";

export const STORE_CLOSED_MESSAGE = "Estamos fechados no momento";
export const STORE_REFRESH_MS = 30_000;

export function isStoreOpen(store: { open?: boolean } | null | undefined): boolean {
  return store?.open !== false;
}

export function canShop(store: { open?: boolean } | null | undefined): boolean {
  return isStoreOpen(store);
}

export function usePublicStoreRefresh(onStore: (store: Store) => void, enabled = true) {
  useEffect(() => {
    if (!enabled) {
      return;
    }
    let cancelled = false;
    async function refresh() {
      try {
        const { data } = await publicApi.store();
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
  }, [enabled, onStore]);
}
