export const PLATFORM_BASE_PATH = "/admin/plataforma";
export const ADMIN_LOGIN_PATH = "/admin/login";

export function isPlatformAdminPath(pathname: string): boolean {
  return pathname === PLATFORM_BASE_PATH || pathname.startsWith(`${PLATFORM_BASE_PATH}/`);
}

export function isLegacyStoreAdminPath(pathname: string): boolean {
  if (isPlatformAdminPath(pathname) || pathname === ADMIN_LOGIN_PATH || pathname.startsWith(`${ADMIN_LOGIN_PATH}?`)) {
    return false;
  }
  if (pathname === "/admin/lojas") {
    return false;
  }
  return pathname === "/admin" || pathname.startsWith("/admin/");
}

export function safeAdminNext(raw: string | null | undefined): string | null {
  if (!raw) {
    return null;
  }
  const next = raw.trim();
  if (!next.startsWith("/admin") || next.startsWith("//") || next.includes("://")) {
    return null;
  }
  return next;
}

export function loginPathFor(pathname: string): string {
  if (isPlatformAdminPath(pathname)) {
    return `${ADMIN_LOGIN_PATH}?next=${encodeURIComponent(pathname)}`;
  }
  return ADMIN_LOGIN_PATH;
}
