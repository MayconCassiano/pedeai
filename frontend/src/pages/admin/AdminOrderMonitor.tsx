import { createContext, ReactNode, useCallback, useContext, useEffect, useRef, useState } from "react";
import { useAdminApi } from "../../adminScope";
import {
  NEW_ORDER_SOUND,
  ORDER_MONITOR_POLL_MS,
  orderIdsFrom,
  rememberNewOrders,
} from "../../orderMonitor";
import { readOrderSoundEnabled, writeOrderSoundEnabled } from "../../orderSound";

type AdminOrderMonitorValue = {
  orders: any[];
  loaded: boolean;
  error: string;
  soundOn: boolean;
  refresh: () => Promise<void>;
  enableSound: () => Promise<void>;
  disableSound: () => void;
};

const AdminOrderMonitorContext = createContext<AdminOrderMonitorValue | null>(null);

export function AdminOrderMonitorProvider({ children }: { children: ReactNode }) {
  const adminApi = useAdminApi();
  const [orders, setOrders] = useState<any[]>([]);
  const [loaded, setLoaded] = useState(false);
  const [error, setError] = useState("");
  const [soundOn, setSoundOn] = useState(() => readOrderSoundEnabled());
  const knownIds = useRef<Set<number> | null>(null);
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const refreshSeq = useRef(0);

  function persistSound(enabled: boolean) {
    writeOrderSoundEnabled(enabled);
    setSoundOn(enabled);
  }

  function orderAudio() {
    if (!audioRef.current) {
      audioRef.current = new Audio(NEW_ORDER_SOUND);
    }
    return audioRef.current;
  }

  function notifyNewOrder() {
    if (!readOrderSoundEnabled()) {
      return;
    }
    const audio = orderAudio();
    audio.currentTime = 0;
    void audio
      .play()
      .then(() => {
        persistSound(true);
      })
      .catch(() => {
        /* autoplay blocked until the admin enables sound */
      });
  }

  const refresh = useCallback(async () => {
    const seq = ++refreshSeq.current;
    const { data } = await adminApi.orders();
    if (seq !== refreshSeq.current) {
      return;
    }
    const { nextKnown, hasNew } = rememberNewOrders(knownIds.current, orderIdsFrom(data));
    knownIds.current = nextKnown;
    if (hasNew) {
      notifyNewOrder();
    }
    setOrders(data);
    setError("");
    setLoaded(true);
  }, [adminApi]);

  async function enableSound() {
    const audio = orderAudio();
    try {
      audio.muted = true;
      await audio.play();
      audio.pause();
      audio.currentTime = 0;
      audio.muted = false;
      persistSound(true);
    } catch {
      persistSound(false);
    }
  }

  function disableSound() {
    const audio = audioRef.current;
    if (audio) {
      audio.pause();
      audio.currentTime = 0;
    }
    persistSound(false);
  }

  useEffect(() => {
    let cancelled = false;
    const timer = window.setInterval(() => {
      refresh().catch((e: unknown) => {
        if (!cancelled) {
          setLoaded(true);
          setError(e instanceof Error ? e.message : "Não foi possível atualizar os pedidos");
        }
      });
    }, ORDER_MONITOR_POLL_MS);
    refresh().catch((e: unknown) => {
      if (!cancelled) {
        setLoaded(true);
        setError(e instanceof Error ? e.message : "Não foi possível carregar os pedidos");
      }
    });
    return () => {
      cancelled = true;
      window.clearInterval(timer);
    };
  }, [refresh]);

  return (
    <AdminOrderMonitorContext.Provider
      value={{ orders, loaded, error, soundOn, refresh, enableSound, disableSound }}
    >
      {children}
    </AdminOrderMonitorContext.Provider>
  );
}

export function useAdminOrderMonitor(): AdminOrderMonitorValue {
  const value = useContext(AdminOrderMonitorContext);
  if (!value) {
    throw new Error("useAdminOrderMonitor must be used inside AdminOrderMonitorProvider");
  }
  return value;
}
