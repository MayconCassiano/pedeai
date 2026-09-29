import { normalizeAdminEmail, validateAdminEmail } from "./adminEmail";

export const MIN_ADMIN_PASSWORD_LENGTH = 8;
export const MAX_ADMIN_PASSWORD_LENGTH = 72;

export { normalizeAdminEmail, validateAdminEmail };

export function validateCurrentPassword(raw: string): string | null {
  if (!(raw ?? "").length) {
    return "Informe a senha atual";
  }
  return null;
}

export function validateNewPassword(raw: string, confirmation: string): string | null {
  if (!(raw ?? "")) {
    return "Informe a nova senha";
  }
  if (raw.length < MIN_ADMIN_PASSWORD_LENGTH) {
    return `A nova senha deve ter pelo menos ${MIN_ADMIN_PASSWORD_LENGTH} caracteres`;
  }
  if (raw.length > MAX_ADMIN_PASSWORD_LENGTH) {
    return `A nova senha deve ter no máximo ${MAX_ADMIN_PASSWORD_LENGTH} caracteres`;
  }
  if (raw !== confirmation) {
    return "A confirmação não confere com a nova senha";
  }
  return null;
}

export function validateEmailChange(email: string, currentPassword: string, currentEmail?: string): string | null {
  const emailError = validateAdminEmail(email);
  if (emailError) {
    return emailError;
  }
  if (currentEmail && normalizeAdminEmail(email) === normalizeAdminEmail(currentEmail)) {
    return "Informe um e-mail diferente do atual";
  }
  return validateCurrentPassword(currentPassword);
}

export function validatePasswordChange(
  currentPassword: string,
  newPassword: string,
  confirmation: string
): string | null {
  const currentError = validateCurrentPassword(currentPassword);
  if (currentError) {
    return currentError;
  }
  return validateNewPassword(newPassword, confirmation);
}
