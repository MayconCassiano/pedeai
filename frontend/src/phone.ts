export function sanitizePhoneInput(raw: string, maxDigits = 32) {
  return raw.replace(/\D/g, "").slice(0, maxDigits);
}
