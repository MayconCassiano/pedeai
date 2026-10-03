import { describe, expect, it } from "vitest";
import {
  buildWhatsAppUrl,
  openWhatsAppIfSuccess,
  resolveWhatsAppUrl,
  shouldOpenWhatsApp,
  whatsappPhoneFromUrl,
} from "./whatsapp";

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

  it("sends a reserved tab to WhatsApp after 2xx", () => {
    const target = {
      closed: false,
      location: { href: "about:blank" },
      close() {
        this.closed = true;
      },
    };
    expect(
      openWhatsAppIfSuccess(201, "https://wa.me/558199981042?text=Oi", "Oi", target as unknown as Window)
    ).toBe(true);
    expect(target.closed).toBe(false);
    expect(target.location.href).toBe(buildWhatsAppUrl("558199981042", "Oi"));
  });

  it("closes a reserved tab when the order response has no WhatsApp url", () => {
    const target = {
      closed: false,
      location: { href: "about:blank" },
      close() {
        this.closed = true;
      },
    };
    expect(openWhatsAppIfSuccess(201, "", "Pedido recebido.", target as unknown as Window)).toBe(false);
    expect(target.closed).toBe(true);
  });
});

describe("WhatsApp URL encoding", () => {
  const message = [
    "NOVO PEDIDO — Burg Test Hamburgueria",
    "PEDIDO #0008",
    "27/09/2026 às 15:44",
    "José da Conceição",
    "ITENS DO PEDIDO",
    "Forma de pagamento: CARTÃO",
    "á ã ç é",
  ].join("\n");

  it("encodes the full UTF-8 message once with encodeURIComponent", () => {
    const url = buildWhatsAppUrl("558199981042", message);
    expect(url.startsWith("https://wa.me/558199981042?text=")).toBe(true);
    expect(url).not.toContain("https://wa.me/8199981042");
    expect(url).not.toContain("+");
    expect(url).not.toContain("%EF%BF%BD");
    expect(url).not.toContain("%F0%9F");
    expect(url).toContain(encodeURIComponent("á"));
    expect(url).toContain(encodeURIComponent("ã"));
    expect(url).toContain(encodeURIComponent("ç"));
    expect(url).toContain(encodeURIComponent("é"));
    const encoded = url.slice(url.indexOf("text=") + 5);
    expect(decodeURIComponent(encoded)).toBe(message);
    expect(encoded).toBe(encodeURIComponent(message));
    expect(encoded.includes(encodeURIComponent(encoded))).toBe(false);
  });

  it("rebuilds from the raw message instead of re-encoding the stored URL", () => {
    const stored = "https://wa.me/558199981042?text=Pedido%200001";
    const rebuilt = resolveWhatsAppUrl(stored, message);
    expect(rebuilt).toBe(buildWhatsAppUrl("558199981042", message));
    expect(rebuilt).not.toBe(stored);
    expect(whatsappPhoneFromUrl(stored)).toBe("558199981042");
  });
});
