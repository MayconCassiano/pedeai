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

export function productImageFallbackSrc(src: string | null | undefined): string | null {
  if (!src) {
    return null;
  }
  const value = src.trim();
  const publicObject = value.match(/\/storage\/v1\/object\/public\/[^/]+\/(.+)$/i);
  if (!publicObject?.[1]) {
    return null;
  }
  const objectPath = publicObject[1].split("?")[0];
  const filename = objectPath.includes("/") ? objectPath.slice(objectPath.lastIndexOf("/") + 1) : objectPath;
  if (!filename || filename.includes("..")) {
    return null;
  }
  const fallback = apiUrl(`/api/public/images/${filename}`);
  return fallback === value ? null : fallback;
}
