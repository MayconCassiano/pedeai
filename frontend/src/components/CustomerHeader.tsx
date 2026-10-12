import type { MouseEvent } from "react";
import { Link, NavLink, useLocation, useNavigate } from "react-router-dom";
import { loadCart } from "../cart";
import { originFromRect, prefersReducedMotion } from "../cartMorph";
import { useCustomerScope } from "../customerScope";
import type { Store } from "../types";

export default function CustomerHeader({
  store: _store,
  shoppingLocked = false,
}: {
  store?: Store | null;
  shoppingLocked?: boolean;
}) {
  const { slug, href } = useCustomerScope();
  const home = href("/");
  const checkout = href("/checkout");
  const count = loadCart(slug).reduce((sum, item) => sum + item.quantity, 0);
  const location = useLocation();
  const navigate = useNavigate();

  function openCheckout(event: MouseEvent<HTMLAnchorElement>) {
    if (shoppingLocked) {
      event.preventDefault();
      return;
    }
    if (location.pathname === checkout) {
      event.preventDefault();
      return;
    }
    if (prefersReducedMotion()) {
      return;
    }
    event.preventDefault();
    navigate(checkout, {
      state: { cartMorph: originFromRect(event.currentTarget.getBoundingClientRect()) },
    });
  }

  return (
    <header className="brand-header sticky top-0 z-20 backdrop-blur">
      <div className="mx-auto flex h-[8rem] max-w-6xl items-center justify-between gap-3 px-4 sm:h-[10rem]">
        <Link to={home} className="tap-feedback min-w-0 shrink-0" aria-label="PedeAí">
          <img
            src="/assets/brand/logo.webp"
            alt="PedeAí"
            className="brand-logo"
            width={376}
            height={160}
          />
        </Link>
        <nav className="flex items-center gap-2 sm:gap-3">
          <NavLink
            to={home}
            end
            className={({ isActive }) =>
              `hidden rounded-full px-3 py-1.5 text-xs font-semibold uppercase tracking-[0.14em] sm:inline ${
                isActive ? "text-gold" : "text-mist hover:text-cream"
              }`
            }
          >
            Cardápio
          </NavLink>
          <Link
            to={shoppingLocked ? home : checkout}
            onClick={openCheckout}
            aria-disabled={shoppingLocked}
            className={`header-cart tap-feedback relative grid h-[50px] w-[60px] place-items-center rounded-full ${
              shoppingLocked ? "cursor-not-allowed text-gold/45" : "text-gold hover:bg-white/5"
            }`}
            aria-label={
              shoppingLocked
                ? "Estamos fechados no momento"
                : count > 0
                  ? `Pedido com ${count} ${count === 1 ? "item" : "itens"}`
                  : "Ver pedido"
            }
          >
            <svg viewBox="0 0 24 24" className="h-[40px] w-[60px]" fill="none" stroke="currentColor" strokeWidth="1.7">
              <path d="M6 7h15l-1.4 8.2a2 2 0 0 1-2 1.6H9.2a2 2 0 0 1-2-1.6L6 7Z" />
              <path d="M6 7 5 4H2" />
              <circle cx="10" cy="20" r="1.2" fill="currentColor" stroke="none" />
              <circle cx="17" cy="20" r="1.2" fill="currentColor" stroke="none" />
            </svg>
            {count > 0 && (
              <span key={count} className="cart-badge">
                {count}
              </span>
            )}
          </Link>
        </nav>
      </div>
    </header>
  );
}
