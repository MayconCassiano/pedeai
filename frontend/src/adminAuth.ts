export const ADMIN_NOTICE_KEY = "hamburgueria.admin.notice";

export type AdminAuthRedirect = {
  clearToken: boolean;
  redirectToLogin: boolean;
};

export function adminUnauthorizedAction(
  status: number,
  requestPath: string,
  currentPath: string
): AdminAuthRedirect {
  if (status !== 401) {
    return { clearToken: false, redirectToLogin: false };
  }
  if (requestPath.startsWith("/api/auth/login")) {
    return { clearToken: false, redirectToLogin: false };
  }
  if (!requestPath.startsWith("/api/admin") && !requestPath.startsWith("/api/platform")) {
    return { clearToken: false, redirectToLogin: false };
  }
  const onLogin = currentPath === "/admin/login" || currentPath.startsWith("/admin/login?");
  return { clearToken: true, redirectToLogin: !onLogin };
}

export function tokenRole(
  token = typeof sessionStorage === "undefined" ? null : sessionStorage.getItem("hamburgueria.admin.token")
): string | null {
  if (!token) {
    return null;
  }
  try {
    const payload = token.split(".")[1];
    if (!payload) {
      return null;
    }
    const json = JSON.parse(atob(payload.replace(/-/g, "+").replace(/_/g, "/")));
    return typeof json.role === "string" ? json.role : null;
  } catch {
    return null;
  }
}

export function loginErrorMessage(status: number, fallback: string): string {
  if (status === 429) {
    return "Muitas tentativas. Aguarde um momento.";
  }
  if (status === 401) {
    return "Credenciais inválidas";
  }
  return fallback;
}

export function writeAdminNotice(message: string) {
  sessionStorage.setItem(ADMIN_NOTICE_KEY, message);
}

export function consumeAdminNotice(): string {
  const message = sessionStorage.getItem(ADMIN_NOTICE_KEY) ?? "";
  if (message) {
    sessionStorage.removeItem(ADMIN_NOTICE_KEY);
  }
  return message;
}
