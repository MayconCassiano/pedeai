import { describe, expect, it } from "vitest";
import { adminUnauthorizedAction, loginErrorMessage } from "./adminAuth";

describe("admin 401 logout", () => {
  it("clears JWT and redirects on admin API 401", () => {
    expect(adminUnauthorizedAction(401, "/api/admin/orders", "/admin")).toEqual({
      clearToken: true,
      redirectToLogin: true,
    });
  });

  it("does not loop when already on login", () => {
    expect(adminUnauthorizedAction(401, "/api/admin/settings", "/admin/login")).toEqual({
      clearToken: true,
      redirectToLogin: false,
    });
  });

  it("does not treat failed login as a session expiry", () => {
    expect(adminUnauthorizedAction(401, "/api/auth/login", "/admin/login")).toEqual({
      clearToken: false,
      redirectToLogin: false,
    });
  });

  it("ignores public 401 and non-401 errors", () => {
    expect(adminUnauthorizedAction(401, "/api/public/store", "/")).toEqual({
      clearToken: false,
      redirectToLogin: false,
    });
    expect(adminUnauthorizedAction(403, "/api/admin/orders", "/admin")).toEqual({
      clearToken: false,
      redirectToLogin: false,
    });
    expect(adminUnauthorizedAction(401, "/api/platform/stores", "/admin/plataforma")).toEqual({
      clearToken: true,
      redirectToLogin: true,
    });
  });

  it("uses generic login messages", () => {
    expect(loginErrorMessage(401, "Falha")).toBe("Credenciais inválidas");
    expect(loginErrorMessage(429, "Falha")).toBe("Muitas tentativas. Aguarde um momento.");
    expect(loginErrorMessage(500, "Falha")).toBe("Falha");
  });
});
