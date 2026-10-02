import { describe, expect, it } from "vitest";
import { apiUrl } from "./api";
import { productImageFallbackSrc, productImageSrc } from "./productImage";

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
    const remote =
      "https://jvdtgeinsozybbfcszso.supabase.co/storage/v1/object/public/product-images/products/a.png";
    expect(productImageSrc(remote)).toBe(remote);
    expect(productImageSrc("/api/public/images/a.png")).toBe(apiUrl("/api/public/images/a.png"));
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

  it("does not loop when the src is already the backend proxy", () => {
    expect(productImageFallbackSrc(apiUrl("/api/public/images/a.jpg"))).toBeNull();
    expect(productImageFallbackSrc("/api/public/images/a.jpg")).toBeNull();
  });
});
