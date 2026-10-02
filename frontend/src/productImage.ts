import { apiUrl } from "./api";

export function productImageSrc(source: string | null | undefined): string | null {
  if (!source) {
    return null;
  }
  const value = source.trim();
  if (!value) {
    return null;
  }
  if (/^https?:\/\//i.test(value) || value.startsWith("blob:") || value.startsWith("data:")) {
    return value;
  }
  if (value.startsWith("/api/")) {
    return apiUrl(value);
  }
  if (value.includes("/")) {
    return null;
  }
  return apiUrl(`/api/public/images/${value}`);
}
