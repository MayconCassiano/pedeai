import { useEffect, useLayoutEffect, useRef, useState, type ReactNode } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { CART_MORPH_MS, isCartMorphState, morphVars, prefersReducedMotion } from "../cartMorph";

export default function CartMorph({ children }: { children: ReactNode }) {
  const location = useLocation();
  const navigate = useNavigate();
  const origin = isCartMorphState(location.state) ? location.state.cartMorph : null;
  const [active, setActive] = useState(() => Boolean(origin) && !prefersReducedMotion());
  const rootRef = useRef<HTMLDivElement>(null);

  useLayoutEffect(() => {
    if (!active || !origin || !rootRef.current) {
      return;
    }
    const vars = morphVars(origin, window.innerWidth, window.innerHeight);
    for (const [name, value] of Object.entries(vars)) {
      rootRef.current.style.setProperty(name, value);
    }
  }, [active, origin]);

  useEffect(() => {
    if (!active) {
      return;
    }
    const timer = window.setTimeout(() => {
      setActive(false);
      navigate(".", { replace: true, state: {} });
    }, CART_MORPH_MS + 40);
    return () => window.clearTimeout(timer);
  }, [active, navigate]);

  return (
    <div ref={rootRef} className={active ? "cart-morph is-active" : undefined}>
      {active && <div className="cart-morph-shell" aria-hidden />}
      {active && (
        <div className="cart-morph-icon" aria-hidden>
          <svg viewBox="0 0 24 24" className="h-[40px] w-[60px]" fill="none" stroke="currentColor" strokeWidth="1.7">
            <path d="M6 7h15l-1.4 8.2a2 2 0 0 1-2 1.6H9.2a2 2 0 0 1-2-1.6L6 7Z" />
            <path d="M6 7 5 4H2" />
            <circle cx="10" cy="20" r="1.2" fill="currentColor" stroke="none" />
            <circle cx="17" cy="20" r="1.2" fill="currentColor" stroke="none" />
          </svg>
        </div>
      )}
      <div className={active ? "cart-morph-content" : undefined}>{children}</div>
    </div>
  );
}
