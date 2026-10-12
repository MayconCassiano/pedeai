import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";

describe("admin design system isolation", () => {
  const css = readFileSync(new URL("./admin-ui.css", import.meta.url), "utf8");

  it("scopes tokens and overrides under .admin-app only", () => {
    expect(css).toContain(".admin-app {");
    expect(css).toContain(".admin-app .btn-primary");
    expect(css).toContain(".admin-app .section-title");
    expect(css).toContain(".admin-app .card-surface");
    expect(css).not.toMatch(/(^|\n)\.btn-primary\s*\{/);
    expect(css).not.toMatch(/(^|\n)\.section-title\s*\{/);
    expect(css).toContain("prefers-reduced-motion");
    expect(css).toContain("--admin-duration: 180ms");
    expect(css).toContain("--admin-bg: #000000");
    expect(css).toContain("--admin-bg-elevated: #111111");
    expect(css).toContain("--admin-surface: #171717");
    expect(css).toContain("--admin-selected: #252525");
    expect(css).toContain("--admin-border: #303030");
    expect(css).toContain("color-scheme: dark");
    expect(css).not.toContain("transition: all");
    expect(css).not.toContain("#3b82f6");
    expect(css).toContain("border-radius: 0 var(--admin-sidebar-radius) var(--admin-sidebar-radius) 0");
  });

  it("keeps the admin wordmark off the public catalog stylesheet", () => {
    const catalog = readFileSync(new URL("./index.css", import.meta.url), "utf8");
    const header = readFileSync(new URL("./components/CustomerHeader.tsx", import.meta.url), "utf8");
    const login = readFileSync(new URL("./pages/admin/AdminLogin.tsx", import.meta.url), "utf8");
    const shell = readFileSync(new URL("./components/AdminShell.tsx", import.meta.url), "utf8");
    expect(catalog).not.toContain("logo-pedeai.webp");
    expect(header).not.toContain("logo-pedeai.webp");
    expect(header).toContain("/assets/brand/logo.webp");
    expect(login).toContain("<AdminLogo");
    expect(shell).toContain("/assets/brand/logo-pedeai.webp");
  });
});
