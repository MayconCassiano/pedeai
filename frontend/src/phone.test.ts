import { describe, expect, it } from "vitest";
import { sanitizePhoneInput } from "./phone";

describe("sanitizePhoneInput", () => {
  it("removes letters and keeps only digits", () => {
    expect(sanitizePhoneInput("11abc98888def7777")).toBe("11988887777");
  });

  it("removes spaces and punctuation", () => {
    expect(sanitizePhoneInput("(11) 98888-7777")).toBe("11988887777");
  });

  it("preserves a valid numeric phone", () => {
    expect(sanitizePhoneInput("11988887777")).toBe("11988887777");
  });

  it("respects the existing 32-digit limit", () => {
    expect(sanitizePhoneInput("1".repeat(40))).toHaveLength(32);
  });
});
