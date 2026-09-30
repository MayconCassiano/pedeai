import { describe, expect, it } from "vitest";
import { isCartMorphState, morphVars, originFromRect } from "./cartMorph";

describe("cart morph", () => {
  it("reads the button origin without changing cart data", () => {
    const origin = originFromRect({ left: 314, top: 39, width: 60, height: 50 });
    expect(origin).toEqual({ x: 314, y: 39, w: 60, h: 50 });
  });

  it("scales the container from the cart button to the viewport", () => {
    const vars = morphVars({ x: 314, y: 39, w: 60, h: 50 }, 390, 844);
    expect(vars["--ox"]).toBe("314px");
    expect(vars["--oy"]).toBe("39px");
    expect(Number(vars["--sx"])).toBeCloseTo(60 / 390);
    expect(Number(vars["--sy"])).toBeCloseTo(50 / 844);
    expect(vars["--iw"]).toBe("60px");
    expect(vars["--ih"]).toBe("50px");
  });

  it("accepts only a valid cart morph navigation state", () => {
    expect(isCartMorphState({ cartMorph: { x: 1, y: 2, w: 60, h: 50 } })).toBe(true);
    expect(isCartMorphState({ cartMorph: { x: 1, y: 2, w: 0, h: 50 } })).toBe(false);
    expect(isCartMorphState({})).toBe(false);
    expect(isCartMorphState(null)).toBe(false);
  });
});
