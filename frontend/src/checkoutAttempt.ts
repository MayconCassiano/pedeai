const ATTEMPT_KEY = "hamburgueria.checkout.attempt";

export type CheckoutAttempt = { v: 2; key: string; fingerprint: string };

export function readAttempt(): CheckoutAttempt | null {
  const raw = sessionStorage.getItem(ATTEMPT_KEY);
  if (!raw) {
    return null;
  }
  try {
    const parsed = JSON.parse(raw) as Partial<CheckoutAttempt>;
    if (parsed?.v === 2 && parsed.key && parsed.fingerprint) {
      return { v: 2, key: parsed.key, fingerprint: parsed.fingerprint };
    }
  } catch {
    /* ignore */
  }
  return null;
}

export function clearCheckoutAttempt() {
  sessionStorage.removeItem(ATTEMPT_KEY);
}

/** Same cart fingerprint reuses the key (network retry). Cart change creates a new key. */
export function resolveCheckoutAttemptKey(fingerprint: string): string {
  const existing = readAttempt();
  if (existing && existing.fingerprint === fingerprint) {
    return existing.key;
  }
  const key = crypto.randomUUID();
  sessionStorage.setItem(ATTEMPT_KEY, JSON.stringify({ v: 2, key, fingerprint } satisfies CheckoutAttempt));
  return key;
}
