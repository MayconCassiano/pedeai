export function instagramHref(value: string | null | undefined): string | null {
  const raw = value?.trim() ?? "";
  if (!raw || !/^https?:\/\//i.test(raw)) {
    return null;
  }
  return raw;
}

export function storeAddress(value: string | null | undefined): string | null {
  const raw = value?.trim() ?? "";
  return raw ? raw : null;
}
