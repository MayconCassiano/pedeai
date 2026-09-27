const SOUND_KEY = "hamburgueria.admin.orderSoundEnabled";

export const ORDER_SOUND_DEFAULT = true;

export function readOrderSoundEnabled(): boolean {
  try {
    const raw = localStorage.getItem(SOUND_KEY);
    if (raw === null) {
      return ORDER_SOUND_DEFAULT;
    }
    if (raw === "false") {
      return false;
    }
    if (raw === "true") {
      return true;
    }
    return ORDER_SOUND_DEFAULT;
  } catch {
    return ORDER_SOUND_DEFAULT;
  }
}

export function writeOrderSoundEnabled(enabled: boolean): void {
  try {
    localStorage.setItem(SOUND_KEY, enabled ? "true" : "false");
  } catch {
    /* ignore quota / private mode */
  }
}
