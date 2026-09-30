export const CART_MORPH_MS = 560;

export type CartMorphOrigin = {
  x: number;
  y: number;
  w: number;
  h: number;
};

export type CartMorphState = {
  cartMorph: CartMorphOrigin;
};

export function prefersReducedMotion(): boolean {
  return typeof window !== "undefined" && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}

export function originFromRect(rect: Pick<DOMRect, "left" | "top" | "width" | "height">): CartMorphOrigin {
  return {
    x: rect.left,
    y: rect.top,
    w: rect.width,
    h: rect.height,
  };
}

export function isCartMorphState(state: unknown): state is CartMorphState {
  if (!state || typeof state !== "object") {
    return false;
  }
  const origin = (state as CartMorphState).cartMorph;
  return Boolean(
    origin &&
      Number.isFinite(origin.x) &&
      Number.isFinite(origin.y) &&
      Number.isFinite(origin.w) &&
      Number.isFinite(origin.h) &&
      origin.w > 0 &&
      origin.h > 0
  );
}

export function morphVars(origin: CartMorphOrigin, viewportWidth: number, viewportHeight: number) {
  const vw = Math.max(1, viewportWidth);
  const vh = Math.max(1, viewportHeight);
  return {
    "--ox": `${origin.x}px`,
    "--oy": `${origin.y}px`,
    "--sx": `${origin.w / vw}`,
    "--sy": `${origin.h / vh}`,
    "--ix": `${origin.x}px`,
    "--iy": `${origin.y}px`,
    "--iw": `${origin.w}px`,
    "--ih": `${origin.h}px`,
  };
}
