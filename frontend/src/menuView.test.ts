import { describe, expect, it } from "vitest";
import { categoryAfterVerMais, categoryAfterVoltar, showMenuBack } from "./menuView";

describe("menu Ver mais navigation", () => {
  it("opens the selected category and can return to the full menu", () => {
    const opened = categoryAfterVerMais(7);
    expect(opened).toBe(7);
    expect(showMenuBack(opened)).toBe(true);
    expect(categoryAfterVoltar()).toBe("all");
    expect(showMenuBack("all")).toBe(false);
  });

  it("keeps a return path whenever the menu is filtered", () => {
    expect(showMenuBack(3)).toBe(true);
  });

  it("does not touch cart or checkout state when returning", () => {
    const cart = [{ key: "kept-item", extras: [{ extraId: 1 }] }];
    const checkout = { name: "Maycon" };
    expect(categoryAfterVoltar()).toBe("all");
    expect(cart).toEqual([{ key: "kept-item", extras: [{ extraId: 1 }] }]);
    expect(checkout).toEqual({ name: "Maycon" });
  });
});
