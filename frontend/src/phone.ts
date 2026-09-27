export const PHONE_PLACEHOLDER = "(81) ____-____";

export function sanitizePhoneInput(raw: string, maxDigits = 32) {
  return (raw ?? "").replace(/\D/g, "").slice(0, maxDigits);
}

export function localMobileDigits(raw: string): string {
  let digits = sanitizePhoneInput(raw);
  if (digits.startsWith("55") && digits.length >= 12) {
    digits = digits.slice(2);
  }
  return digits.slice(0, 11);
}

export function formatBrazilMobileMask(raw: string): string {
  const digits = localMobileDigits(raw);
  if (!digits) {
    return "";
  }
  const ddd = digits.slice(0, 2);
  const subscriber = digits.slice(2);
  if (digits.length <= 2) {
    return `(${ddd}`;
  }
  if (subscriber.length <= 5) {
    return `(${ddd}) ${subscriber}`;
  }
  return `(${ddd}) ${subscriber.slice(0, 5)}-${subscriber.slice(5)}`;
}

export function toBrazilE164(raw: string): string {
  const local = localMobileDigits(raw);
  if (!local) {
    return "";
  }
  if (local.length === 10 || local.length === 11) {
    return `55${local}`;
  }
  return local.startsWith("55") ? local : `55${local}`;
}

export function isValidBrazilMobile(raw: string): boolean {
  return /^55\d{11}$/.test(toBrazilE164(raw));
}
