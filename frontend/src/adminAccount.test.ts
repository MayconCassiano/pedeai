import { describe, expect, it } from "vitest";
import {
  normalizeAdminEmail,
  validateAdminEmail,
  validateCurrentPassword,
  validateEmailChange,
  validateNewPassword,
  validatePasswordChange,
} from "./adminAccount";

describe("admin account validations", () => {
  it("normalizes e-mail", () => {
    expect(normalizeAdminEmail("  Admin@Shop.COM ")).toBe("admin@shop.com");
  });

  it("rejects invalid e-mails", () => {
    expect(validateAdminEmail("")).toBe("Digite um e-mail válido.");
    expect(validateAdminEmail("sem-arroba")).toBe("Digite um e-mail válido.");
    expect(validateAdminEmail("admin@gmail")).toBe("Digite um e-mail válido.");
    expect(validateAdminEmail("a".repeat(250) + "@x.com")).toBe("E-mail muito longo");
    expect(validateAdminEmail("dono@loja.com")).toBeNull();
    expect(validateAdminEmail("admin@hamburgueria.local")).toBeNull();
  });

  it("requires current password for e-mail change", () => {
    expect(validateEmailChange("novo@loja.com", "")).toBe("Informe a senha atual");
    expect(validateEmailChange("dono@loja.com", "secret", "dono@loja.com")).toBe(
      "Informe um e-mail diferente do atual"
    );
    expect(validateEmailChange("novo@loja.com", "secret", "dono@loja.com")).toBeNull();
  });

  it("validates new password and confirmation", () => {
    expect(validateNewPassword("", "")).toBe("Informe a nova senha");
    expect(validateNewPassword("123", "123")).toBe("A nova senha deve ter pelo menos 8 caracteres");
    expect(validateNewPassword("novasenha", "outra")).toBe("A confirmação não confere com a nova senha");
    expect(validateNewPassword("novasenha", "novasenha")).toBeNull();
    expect(validatePasswordChange("", "novasenha", "novasenha")).toBe("Informe a senha atual");
    expect(validateCurrentPassword("atual")).toBeNull();
  });
});
