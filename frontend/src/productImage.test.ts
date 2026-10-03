import { describe, expect, it } from "vitest";
import { apiUrl } from "./api";
import {
  parseSupabasePublicImage,
  productImageFallbackSrc,
  productImageSrc,
  transformSupabaseImage,
} from "./productImage";

const remote =
  "https://jvdtgeinsozybbfcszso.supabase.co/storage/v1/object/public/product-images/products/a.png";

describe("productImageSrc", () => {
  it("keeps absolute and blob URLs", () => {
    expect(productImageSrc("https://abc.supabase.co/storage/v1/object/public/product-images/products/a.jpg")).toBe(
      "https://abc.supabase.co/storage/v1/object/public/product-images/products/a.jpg"
    );
    expect(productImageSrc("blob:http://localhost/preview")).toBe("blob:http://localhost/preview");
  });

  it("resolves legacy paths through the API base, never as a Vercel-only relative file", () => {
    expect(productImageSrc("/api/public/images/legacy.jpg")).toBe(apiUrl("/api/public/images/legacy.jpg"));
    expect(productImageSrc("legacy.jpg")).toBe(apiUrl("/api/public/images/legacy.jpg"));
  });

  it("does not treat object keys as site-relative paths", () => {
    expect(productImageSrc("products/abc.jpg")).toBeNull();
    expect(productImageSrc("")).toBeNull();
    expect(productImageSrc(null)).toBeNull();
  });

  it("keeps catalog Supabase URLs and prefixes legacy API paths", () => {
    expect(productImageSrc(remote)).toBe(remote);
    expect(productImageSrc("/api/public/images/a.png")).toBe(apiUrl("/api/public/images/a.png"));
  });

  it("rewrites Supabase public URLs to card and sheet transforms", () => {
    expect(productImageSrc(remote, "card")).toBe(
      "https://jvdtgeinsozybbfcszso.supabase.co/storage/v1/render/image/public/product-images/products/a.png?width=560&height=420&resize=cover&quality=85&format=webp"
    );
    expect(productImageSrc(remote, "sheet")).toBe(
      "https://jvdtgeinsozybbfcszso.supabase.co/storage/v1/render/image/public/product-images/products/a.png?width=900&quality=88&format=webp"
    );
  });

  it("does not stack transforms on an already rendered URL", () => {
    const rendered = productImageSrc(remote, "card");
    expect(productImageSrc(rendered, "sheet")).toBe(
      "https://jvdtgeinsozybbfcszso.supabase.co/storage/v1/render/image/public/product-images/products/a.png?width=900&quality=88&format=webp"
    );
  });

  it("does not transform blob, data, or backend proxy URLs", () => {
    expect(productImageSrc("blob:http://localhost/preview", "card")).toBe("blob:http://localhost/preview");
    expect(productImageSrc("/api/public/images/a.png", "card")).toBe(apiUrl("/api/public/images/a.png"));
  });
});

describe("parseSupabasePublicImage", () => {
  it("reads object and render URLs without query stacking", () => {
    expect(parseSupabasePublicImage(remote)).toEqual({
      origin: "https://jvdtgeinsozybbfcszso.supabase.co",
      bucket: "product-images",
      objectPath: "products/a.png",
    });
    expect(
      parseSupabasePublicImage(
        "https://abc.supabase.co/storage/v1/render/image/public/product-images/products/a.png?width=10"
      )
    ).toEqual({
      origin: "https://abc.supabase.co",
      bucket: "product-images",
      objectPath: "products/a.png",
    });
    expect(transformSupabaseImage("/api/public/images/a.png", "card")).toBeNull();
  });
});

describe("productImageFallbackSrc", () => {
  it("falls back from a Supabase public URL to the backend image proxy", () => {
    expect(
      productImageFallbackSrc(
        "https://abc.supabase.co/storage/v1/object/public/product-images/products/a.jpg"
      )
    ).toBe(apiUrl("/api/public/images/a.jpg"));
  });

  it("falls back from a transformed Supabase URL using the original object name", () => {
    expect(
      productImageFallbackSrc(
        "https://abc.supabase.co/storage/v1/render/image/public/product-images/products/a.jpg?width=560&format=webp"
      )
    ).toBe(apiUrl("/api/public/images/a.jpg"));
  });

  it("does not loop when the src is already the backend proxy", () => {
    expect(productImageFallbackSrc(apiUrl("/api/public/images/a.jpg"))).toBeNull();
    expect(productImageFallbackSrc("/api/public/images/a.jpg")).toBeNull();
  });
});
