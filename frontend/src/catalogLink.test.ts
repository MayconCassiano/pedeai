import { describe, expect, it } from "vitest";
import { canShareUrl, publicCatalogUrl } from "./catalogLink";

describe("public catalog link", () => {
  it("builds /loja/{slug} from the application origin", () => {
    expect(publicCatalogUrl("http://127.0.0.1:5173", "joao-burger")).toBe(
      "http://127.0.0.1:5173/loja/joao-burger"
    );
    expect(publicCatalogUrl("http://127.0.0.1:5173/", "joao-burger")).toBe(
      "http://127.0.0.1:5173/loja/joao-burger"
    );
  });

  it("rejects an empty origin or an invalid slug", () => {
    expect(publicCatalogUrl("", "joao-burger")).toBeNull();
    expect(publicCatalogUrl("http://127.0.0.1:5173", "")).toBeNull();
    expect(publicCatalogUrl("http://127.0.0.1:5173", "Joao Burger")).toBeNull();
    expect(publicCatalogUrl("http://127.0.0.1:5173", "../admin")).toBeNull();
  });

  it("does not treat the catalog path as an admin invite", () => {
    const url = publicCatalogUrl("https://pedeai.example", "joao-burger");
    expect(url).not.toContain("convite");
    expect(url).not.toContain("token");
  });

  it("hides share when the browser has no share API", () => {
    expect(canShareUrl()).toBe(false);
  });
});
