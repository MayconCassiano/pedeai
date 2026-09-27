import { describe, expect, it } from "vitest";
import {
  formatBrazilMobileMask,
  isValidBrazilMobile,
  localMobileDigits,
  PHONE_PLACEHOLDER,
  sanitizePhoneInput,
  toBrazilE164,
} from "./phone";

describe("checkout phone mask", () => {
  it("starts with the Recife visual placeholder", () => {
    expect(PHONE_PLACEHOLDER).toBe("(81) ____-____");
    expect(formatBrazilMobileMask("")).toBe("");
  });

  it("formats as the customer types 81999981042", () => {
    expect(formatBrazilMobileMask("8")).toBe("(8");
    expect(formatBrazilMobileMask("81")).toBe("(81");
    expect(formatBrazilMobileMask("819")).toBe("(81) 9");
    expect(formatBrazilMobileMask("8199998")).toBe("(81) 99998");
    expect(formatBrazilMobileMask("81999981042")).toBe("(81) 99998-1042");
  });

  it("keeps formatting when editing or deleting digits", () => {
    expect(formatBrazilMobileMask("(81) 99998-1042")).toBe("(81) 99998-1042");
    expect(formatBrazilMobileMask("(81) 99998-104")).toBe("(81) 99998-104");
    expect(formatBrazilMobileMask("(81) 99998-")).toBe("(81) 99998");
  });

  it("sends only the normalized E.164 value", () => {
    expect(toBrazilE164("81999981042")).toBe("5581999981042");
    expect(toBrazilE164("(81) 99998-1042")).toBe("5581999981042");
    expect(toBrazilE164("+55 81 99998-1042")).toBe("5581999981042");
    expect(toBrazilE164("5581999981042")).toBe("5581999981042");
    expect(localMobileDigits("5581999981042")).toBe("81999981042");
    expect(isValidBrazilMobile("(81) 99998-1042")).toBe(true);
    expect(isValidBrazilMobile("8199981042")).toBe(false);
  });
});

describe("sanitizePhoneInput", () => {
  it("strips letters and punctuation", () => {
    expect(sanitizePhoneInput("11abc98888def7777")).toBe("11988887777");
  });

  it("strips mask characters", () => {
    expect(sanitizePhoneInput("(11) 98888-7777")).toBe("11988887777");
  });

  it("preserves a valid numeric phone", () => {
    expect(sanitizePhoneInput("11988887777")).toBe("11988887777");
  });

  it("caps length", () => {
    expect(sanitizePhoneInput("1".repeat(40))).toHaveLength(32);
  });
});
