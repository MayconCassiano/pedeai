export const ADMIN_EMAIL_MAX_LENGTH = 255;
export const ADMIN_EMAIL_INVALID = "Digite um e-mail válido.";
export const ADMIN_EMAIL_TOO_LONG = "E-mail muito longo";

const LOCAL_CHARS = /^[a-z0-9._%+-]+$/;
const DOMAIN_LABEL = /^[a-z0-9]+(?:-[a-z0-9]+)*$/;

export function normalizeAdminEmail(raw: string): string {
  return (raw ?? "").trim().toLowerCase();
}

export function isValidAdminEmail(raw: string): boolean {
  const email = normalizeAdminEmail(raw);
  return email.length <= ADMIN_EMAIL_MAX_LENGTH && isNormalizedAdminEmail(email);
}

export function validateAdminEmail(raw: string): string | null {
  const email = normalizeAdminEmail(raw);
  if (email.length > ADMIN_EMAIL_MAX_LENGTH) {
    return ADMIN_EMAIL_TOO_LONG;
  }
  if (!isNormalizedAdminEmail(email)) {
    return ADMIN_EMAIL_INVALID;
  }
  return null;
}

function isNormalizedAdminEmail(email: string): boolean {
  if (!email) {
    return false;
  }
  const at = email.indexOf("@");
  if (at <= 0 || at !== email.lastIndexOf("@") || at === email.length - 1) {
    return false;
  }
  return isLocalPartValid(email.slice(0, at)) && isDomainValid(email.slice(at + 1));
}

function isLocalPartValid(local: string): boolean {
  if (!local || local.length > 64) {
    return false;
  }
  if (local.startsWith(".") || local.endsWith(".") || local.includes("..")) {
    return false;
  }
  return LOCAL_CHARS.test(local);
}

function isDomainValid(domain: string): boolean {
  if (!domain || !domain.includes(".") || domain.startsWith(".") || domain.endsWith(".") || domain.includes("..")) {
    return false;
  }
  const labels = domain.split(".");
  if (labels.length < 2) {
    return false;
  }
  for (const label of labels) {
    if (!label || label.length > 63 || !DOMAIN_LABEL.test(label)) {
      return false;
    }
  }
  return labels[labels.length - 1].length >= 2;
}
