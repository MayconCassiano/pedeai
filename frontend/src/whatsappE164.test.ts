import { describe, expect, it } from "vitest";
import { isValidBrazilWhatsApp, normalizeBrazilWhatsApp, whatsappDigits } from "./whatsappE164";

describe("whatsappE164", () => {
  it("normalizes store WhatsApp to 55 + DDD + number", () => {
    expect(normalizeBrazilWhatsApp("8199981042")).toBe("558199981042");
    expect(normalizeBrazilWhatsApp("558199981042")).toBe("558199981042");
    expect(normalizeBrazilWhatsApp("+55 81 99981-042")).toBe("558199981042");
    expect(whatsappDigits("+55 81 99981-042")).toBe("558199981042");
    expect(isValidBrazilWhatsApp("558199981042")).toBe(true);
    expect(isValidBrazilWhatsApp("8199981042")).toBe(true);
  });

  it("rejects numbers that cannot become a Brazilian E.164 value", () => {
    expect(isValidBrazilWhatsApp("123")).toBe(false);
    expect(whatsappDigits("8199981042")).toBe("8199981042");
  });
});
