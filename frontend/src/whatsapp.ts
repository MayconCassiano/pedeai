export function shouldOpenWhatsApp(httpStatus: number): boolean {
  return httpStatus >= 200 && httpStatus < 300;
}

export function whatsappPhoneFromUrl(url: string | undefined | null): string {
  const match = (url ?? "").match(/wa\.me\/(\d+)/i);
  return match?.[1] ?? "";
}

export function buildWhatsAppUrl(phone: string, message: string): string {
  const digits = (phone ?? "").replace(/\D/g, "");
  return `https://wa.me/${digits}?text=${encodeURIComponent(message ?? "")}`;
}

export function resolveWhatsAppUrl(
  url: string | undefined | null,
  message?: string | null
): string {
  const phone = whatsappPhoneFromUrl(url);
  if (phone && message != null && message !== "") {
    return buildWhatsAppUrl(phone, message);
  }
  return url ?? "";
}

export function openWhatsAppIfSuccess(
  httpStatus: number,
  url: string | undefined | null,
  message?: string | null,
  target?: Window | null
): boolean {
  const finalUrl = shouldOpenWhatsApp(httpStatus) ? resolveWhatsAppUrl(url, message) : "";
  if (!finalUrl) {
    if (target && !target.closed) {
      target.close();
    }
    return false;
  }
  if (target && !target.closed) {
    target.location.href = finalUrl;
    return true;
  }
  window.open(finalUrl, "_blank");
  return true;
}
