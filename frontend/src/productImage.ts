import { apiUrl } from "./api";

export type ProductImageVariant = "card" | "sheet" | "original";

const SUPABASE_OBJECT = /^(https?:\/\/[^/]+)\/storage\/v1\/object\/public\/([^/?#]+)\/([^?#]+)/i;
const SUPABASE_RENDER = /^(https?:\/\/[^/]+)\/storage\/v1\/render\/image\/public\/([^/?#]+)\/([^?#]+)/i;

type SupabasePublicImage = {
  origin: string;
  bucket: string;
  objectPath: string;
};

const CARD_TRANSFORM = {
  width: 560,
  height: 420,
  resize: "cover",
  quality: 85,
  format: "webp",
} as const;

const SHEET_TRANSFORM = {
  width: 900,
  quality: 88,
  format: "webp",
} as const;

export function parseSupabasePublicImage(source: string | null | undefined): SupabasePublicImage | null {
  if (!source) {
    return null;
  }
  const value = source.trim();
  const render = value.match(SUPABASE_RENDER);
  if (render) {
    return { origin: render[1], bucket: render[2], objectPath: decodeURIComponent(render[3]) };
  }
  const object = value.match(SUPABASE_OBJECT);
  if (object) {
    return { origin: object[1], bucket: object[2], objectPath: decodeURIComponent(object[3]) };
  }
  return null;
}

export function transformSupabaseImage(
  source: string | null | undefined,
  variant: Exclude<ProductImageVariant, "original">
): string | null {
  const parsed = parseSupabasePublicImage(source);
  if (!parsed) {
    return null;
  }
  const spec = variant === "card" ? CARD_TRANSFORM : SHEET_TRANSFORM;
  const params = new URLSearchParams();
  params.set("width", String(spec.width));
  if ("height" in spec && spec.height) {
    params.set("height", String(spec.height));
    params.set("resize", spec.resize);
  }
  params.set("quality", String(spec.quality));
  params.set("format", spec.format);
  return `${parsed.origin}/storage/v1/render/image/public/${parsed.bucket}/${parsed.objectPath}?${params.toString()}`;
}

export function productImageSrc(
  source: string | null | undefined,
  variant: ProductImageVariant = "original"
): string | null {
  const resolved = resolveProductImageSrc(source);
  if (!resolved) {
    return null;
  }
  if (variant === "original") {
    return resolved;
  }
  return transformSupabaseImage(resolved, variant) ?? resolved;
}

function resolveProductImageSrc(source: string | null | undefined): string | null {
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
  const parsed = parseSupabasePublicImage(src);
  if (!parsed) {
    return null;
  }
  const filename = parsed.objectPath.includes("/")
    ? parsed.objectPath.slice(parsed.objectPath.lastIndexOf("/") + 1)
    : parsed.objectPath;
  if (!filename || filename.includes("..")) {
    return null;
  }
  const fallback = apiUrl(`/api/public/images/${filename}`);
  return fallback === src.trim() ? null : fallback;
}
