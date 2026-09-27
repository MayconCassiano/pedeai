import { describe, expect, it } from "vitest";
import { shouldOpenWhatsApp } from "./whatsapp";

describe("WhatsApp open rules", () => {
  it("opens only after 2xx", () => {
    expect(shouldOpenWhatsApp(200)).toBe(true);
    expect(shouldOpenWhatsApp(201)).toBe(true);
  });

  it("does not open on 4xx or 5xx", () => {
    expect(shouldOpenWhatsApp(400)).toBe(false);
    expect(shouldOpenWhatsApp(409)).toBe(false);
    expect(shouldOpenWhatsApp(500)).toBe(false);
    expect(shouldOpenWhatsApp(503)).toBe(false);
  });
});
