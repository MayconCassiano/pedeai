export function shouldOpenWhatsApp(httpStatus: number): boolean {
  return httpStatus >= 200 && httpStatus < 300;
}

export function openWhatsAppIfSuccess(httpStatus: number, url: string | undefined | null): boolean {
  if (!shouldOpenWhatsApp(httpStatus) || !url) {
    return false;
  }
  window.open(url, "_blank");
  return true;
}
