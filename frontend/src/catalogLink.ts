const SLUG = /^[a-z0-9]+(?:-[a-z0-9]+)*$/;

export function publicCatalogUrl(origin: string, slug: string): string | null {
  const base = origin.trim().replace(/\/+$/, "");
  const safeSlug = slug.trim();
  if (!base || !SLUG.test(safeSlug)) {
    return null;
  }
  return `${base}/loja/${safeSlug}`;
}

export function canShareUrl(): boolean {
  return typeof navigator !== "undefined" && typeof navigator.share === "function";
}

export async function copyText(value: string): Promise<void> {
  if (typeof navigator === "undefined" || !navigator.clipboard?.writeText) {
    throw new Error("Não foi possível copiar o link neste navegador.");
  }
  try {
    await navigator.clipboard.writeText(value);
  } catch {
    throw new Error("Não foi possível copiar o link neste navegador.");
  }
}

export async function shareUrl(url: string, title: string): Promise<"shared" | "cancelled"> {
  if (!canShareUrl()) {
    throw new Error("Compartilhar não está disponível neste navegador.");
  }
  try {
    await navigator.share({ title, url });
    return "shared";
  } catch (err) {
    if (err instanceof DOMException && err.name === "AbortError") {
      return "cancelled";
    }
    throw new Error("Não foi possível compartilhar o link.");
  }
}
