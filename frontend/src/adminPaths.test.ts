import { describe, expect, it } from "vitest";
import {
  isLegacyStoreAdminPath,
  isPlatformAdminPath,
  loginPathFor,
  safeAdminNext,
} from "./adminPaths";

describe("admin path separation", () => {
  it("treats /admin/plataforma as the SaaS owner surface, not the store panel", () => {
    expect(isPlatformAdminPath("/admin/plataforma")).toBe(true);
    expect(isPlatformAdminPath("/admin/plataforma/lojas/2")).toBe(true);
    expect(isPlatformAdminPath("/admin")).toBe(false);
    expect(isPlatformAdminPath("/admin/dashboard")).toBe(false);
    expect(isPlatformAdminPath("/admin/loja/burger-convite")).toBe(false);
    expect(isLegacyStoreAdminPath("/admin/plataforma")).toBe(false);
    expect(isLegacyStoreAdminPath("/admin/plataforma/lojas/2")).toBe(false);
    expect(isLegacyStoreAdminPath("/admin")).toBe(true);
    expect(isLegacyStoreAdminPath("/admin/loja/hamburgueria")).toBe(true);
  });

  it("keeps unauthenticated platform visits on a login next= that does not drop the owner URL", () => {
    expect(loginPathFor("/admin/plataforma")).toBe("/admin/login?next=%2Fadmin%2Fplataforma");
    expect(safeAdminNext("/admin/plataforma")).toBe("/admin/plataforma");
    expect(safeAdminNext("/admin/plataforma/lojas/9")).toBe("/admin/plataforma/lojas/9");
    expect(safeAdminNext("https://evil.example/admin")).toBeNull();
    expect(safeAdminNext("//evil/admin")).toBeNull();
    expect(safeAdminNext("/loja/x")).toBeNull();
  });
});