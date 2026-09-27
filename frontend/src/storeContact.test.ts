import { describe, expect, it } from "vitest";
import { instagramHref, storeAddress } from "./storeContact";

describe("store contact", () => {
  it("uses the configured Instagram URL exactly", () => {
    expect(instagramHref("https://instagram.com/burgtest")).toBe("https://instagram.com/burgtest");
    expect(instagramHref("  http://instagram.com/burgtest  ")).toBe("http://instagram.com/burgtest");
  });

  it("does not invent an Instagram link", () => {
    expect(instagramHref("")).toBeNull();
    expect(instagramHref(null)).toBeNull();
    expect(instagramHref("javascript:alert(1)")).toBeNull();
  });

  it("uses the configured address exactly", () => {
    expect(storeAddress("Rua Nova, 50 - Centro")).toBe("Rua Nova, 50 - Centro");
    expect(storeAddress("   ")).toBeNull();
  });
});
