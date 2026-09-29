import { describe, expect, it } from "vitest";
import {
  ADMIN_EMAIL_INVALID,
  ADMIN_EMAIL_TOO_LONG,
  isValidAdminEmail,
  normalizeAdminEmail,
  validateAdminEmail,
} from "./adminEmail";

const VALID = [
  "admin@gmail.com",
  "nome.sobrenome@gmail.com",
  "usuario@empresa.com.br",
  "admin@hamburgueria.local",
  "usuario+teste@gmail.com",
  "usuario@sub.empresa.com.br",
  "  Admin@Gmail.COM ",
];

const INVALID = [
  "admin",
  "admin@",
  "@gmail.com",
  "admin@gmail",
  "admin@.com",
  "admin@gmail.",
  "admin..teste@gmail.com",
  ".admin@gmail.com",
  "admin.@gmail.com",
  "admin @gmail.com",
  "admin@gmail .com",
  "admin@ gmail.com",
];

describe("admin email validation", () => {
  it("accepts common e-mails", () => {
    for (const email of VALID) {
      expect(isValidAdminEmail(email), email).toBe(true);
      expect(validateAdminEmail(email), email).toBeNull();
    }
  });

  it("rejects invalid e-mails", () => {
    for (const email of INVALID) {
      expect(isValidAdminEmail(email), email).toBe(false);
      expect(validateAdminEmail(email), email).toBe(ADMIN_EMAIL_INVALID);
    }
  });

  it("trims edges and lowercases", () => {
    expect(normalizeAdminEmail("  Nome.Sobrenome@Empresa.COM.BR ")).toBe("nome.sobrenome@empresa.com.br");
  });

  it("rejects a too-long e-mail", () => {
    const tooLong = `${"a".repeat(250)}@x.com`;
    expect(tooLong.length).toBeGreaterThan(255);
    expect(validateAdminEmail(tooLong)).toBe(ADMIN_EMAIL_TOO_LONG);
  });
});
