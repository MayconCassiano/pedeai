import { FormEvent, useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { useCustomerScope } from "../customerScope";
import ProductImage from "../components/ProductImage";
import StoreStatusBadge from "../components/StoreStatusBadge";
import { productImageSrc } from "../productImage";
import { loadCart, saveCart } from "../cart";
import CategoryCarousel, { useDragScroll } from "../components/CategoryCarousel";
import { sortByDisplayOrder } from "../displayOrder";
import CustomerHeader from "../components/CustomerHeader";
import { canAddProductToCart } from "../catalogAvailability";
import { canShop, isStoreOpen, STORE_CLOSED_MESSAGE, usePublicStoreRefresh } from "../storeOpen";
import { showProductExtras } from "../extraCategory";
import { categoryAfterVoltar, menuProductLayout, showMenuBack } from "../menuView";
import { instagramHref, storeAddress } from "../storeContact";
import { formatBRL } from "../money";
import { buildOrderPreview, discountQuoteLines, mergeOrderPreview } from "../orderPreview";
import {
  categoryDiscount,
  discountBadge,
  discountOfferText,
  discountProgressText,
  eligibleAmount,
  meetsMinPurchase,
  orderDiscounts,
  catalogPromoPrice,
} from "../publicDiscounts";
import type { CartItem, Catalog, Extra, Product, PublicDiscount, Store } from "../types";
import { useServerOrderTotals } from "../useServerOrderTotals";

function money(v: number) {
  return Number(v).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

export default function HomePage() {
  const { slug, href, api } = useCustomerScope();
  const [store, setStore] = useState<Store | null>(null);
  const [catalog, setCatalog] = useState<Catalog | null>(null);
  const [error, setError] = useState("");
  const [categoryId, setCategoryId] = useState<number | "all">("all");
  const [activeProduct, setActiveProduct] = useState<Product | null>(null);
  const [addedFlash, setAddedFlash] = useState("");
  const [cartItems, setCartItems] = useState<CartItem[]>(() => loadCart(slug));

  useEffect(() => {
    setCartItems(loadCart(slug));
  }, [slug]);

  useEffect(() => {
    let cancelled = false;

    async function load() {
      let lastError: unknown;
      for (let attempt = 0; attempt < 5; attempt++) {
        try {
          const [s, c] = await Promise.all([api.store(), api.catalog()]);
          if (!cancelled) {
            setStore(s.data);
            setCatalog(c.data);
            setError("");
          }
          return;
        } catch (e) {
          lastError = e;
          await new Promise((resolve) => {
            window.setTimeout(resolve, 400 * (attempt + 1));
          });
        }
      }
      if (!cancelled) {
        setError(
          lastError instanceof Error ? lastError.message : "Não foi possível carregar o cardápio."
        );
      }
    }

    load();
    return () => {
      cancelled = true;
    };
  }, [api, slug]);

  usePublicStoreRefresh(setStore, Boolean(store), slug);

  const serverTotals = useServerOrderTotals(cartItems, "PICKUP", slug);
  const localCart = buildOrderPreview(cartItems, store, "PICKUP", catalog);
  const livePreview = mergeOrderPreview(localCart, serverTotals);
  const discounts = catalog?.discounts ?? [];
  const purchasePromos = orderDiscounts(discounts);
  const quoteLines = useMemo(() => discountQuoteLines(cartItems, catalog), [cartItems, catalog]);
  const cartSubtotal = localCart.subtotal;

  function discountView(discount: PublicDiscount) {
    const eligible = eligibleAmount(discount, quoteLines, cartSubtotal);
    return {
      eligible,
      unlocked: meetsMinPurchase(discount, eligible),
      offer: discountOfferText(discount),
      progress: discountProgressText(discount, eligible),
    };
  }
  const categories = useMemo(
    () => sortByDisplayOrder(catalog?.categories ?? []),
    [catalog?.categories]
  );
  const visibleSections = useMemo(() => {
    const withProducts = categories.filter((c) => c.products.length > 0);
    if (categoryId === "all") {
      return withProducts;
    }
    return withProducts.filter((c) => c.id === categoryId);
  }, [categories, categoryId]);

  function goToCategory(id: number | "all") {
    setCategoryId(id);
    window.requestAnimationFrame(() => {
      const target =
        id === "all" ? document.getElementById("cardapio") : document.getElementById(`categoria-${id}`);
      target?.scrollIntoView({ behavior: "smooth", block: "start" });
    });
  }

  const shoppingOpen = canShop(store);

  function addToCart(product: Product, extras: Extra[], notes: string, quantity: number) {
    if (!canAddProductToCart(product, store)) {
      return;
    }
    const items = loadCart(slug);
    const item: CartItem = {
      key: crypto.randomUUID(),
      productId: product.id,
      name: product.name,
      quantity: Math.max(1, quantity),
      notes,
      unitPrice: Number(product.price),
      extras: extras.map((e) => ({
        extraId: e.id,
        name: e.name,
        quantity: 1,
        unitPrice: Number(e.price),
      })),
    };
    items.push(item);
    saveCart(items, slug);
    setCartItems(items);
    setActiveProduct(null);
    setAddedFlash(product.name);
    window.setTimeout(() => setAddedFlash(""), 1800);
  }

  return (
    <div className="page-shell overflow-x-hidden">
      <CustomerHeader store={store} shoppingLocked={!shoppingOpen} />

      <section className="brand-hero">
        <img
          className="brand-hero-art"
          src="/assets/brand/art-banner-hero.webp"
          alt=""
        />
        <div className="mx-auto max-w-6xl px-4 pb-12 pt-6 sm:pb-14 sm:pt-12">
          <h1 className="max-w-xl font-display text-[2.15rem] leading-[0.95] tracking-normal text-cream sm:text-6xl">
            O hit para
            <span className="block text-gold">sua fome.</span>
          </h1>
          {store && (
            <div className="brand-hero-hours mt-3 flex flex-wrap gap-x-4 gap-y-1 text-[11px] text-cream/80 sm:mt-4 sm:text-sm">
              {store.hoursText && <span>{store.hoursText}</span>}
              {store.address && <span className="muted hidden sm:inline">{store.address}</span>}
              <span>
                {store.pickupEnabled ? "Retirada" : ""}
                {store.pickupEnabled && store.deliveryEnabled ? " · " : ""}
                {store.deliveryEnabled ? `Entrega ${money(Number(store.deliveryFee))}` : ""}
              </span>
            </div>
          )}
        </div>
        {store && <StoreStatusBadge open={isStoreOpen(store)} />}
      </section>

      {catalog && categories.length > 0 && (
        <CategoryNav
          categories={categories}
          categoryId={categoryId}
          discounts={discounts}
          onSelect={goToCategory}
        />
      )}

      {purchasePromos.length > 0 && (
        <div className="promo-banner">
          {purchasePromos.map((promo) => {
            const view = discountView(promo);
            return (
              <p key={promo.name} className={`promo-banner-card${view.unlocked ? " is-unlocked" : ""}`}>
                {view.offer}
                {view.progress && <span className="mt-0.5 block text-[11px] text-gold/90">{view.progress}</span>}
              </p>
            );
          })}
        </div>
      )}

      <main
        id="cardapio"
        className={`mx-auto max-w-6xl overflow-x-hidden px-4 py-5 sm:py-8${cartItems.length ? " pb-28" : ""}`}
      >
        {error && <p className="mb-4 text-flame">{error}</p>}
        {store && !shoppingOpen && (
          <p className="store-closed-banner" role="status">
            {STORE_CLOSED_MESSAGE}
          </p>
        )}

        {!catalog && !error && (
          <p className="loading-pulse muted py-8 text-center">Carregando cardápio…</p>
        )}

        {showMenuBack(categoryId) && (
          <div className="mb-4">
            <button
              type="button"
              className="step-back"
              onClick={() => {
                const previous = categoryId;
                setCategoryId(categoryAfterVoltar());
                if (typeof previous === "number") {
                  window.requestAnimationFrame(() => {
                    document.getElementById(`categoria-${previous}`)?.scrollIntoView({
                      behavior: "smooth",
                      block: "start",
                    });
                  });
                }
              }}
            >
              ← Voltar
            </button>
          </div>
        )}

        {addedFlash && (
          <div className="added-toast" role="status">
            <p className="min-w-0 text-sm font-medium text-cream">
              {addedFlash} adicionado ao pedido.
            </p>
            <Link to={href("/checkout")} className="shrink-0 text-xs font-semibold uppercase tracking-[0.12em] text-gold">
              Ver pedido
            </Link>
          </div>
        )}

        {catalog && visibleSections.length === 0 && !error && (
          <p className="muted py-12 text-center">Nenhum produto disponível no momento.</p>
        )}

        <div className="space-y-8 sm:space-y-10">
          {visibleSections.map((category, sectionIndex) => {
            const discount = categoryDiscount(discounts, category.id);
            const view = discount ? discountView(discount) : null;
            return (
              <CategoryCarousel
                key={category.id}
                id={category.id}
                name={category.name}
                products={category.products}
                showMore={categoryId === "all" && category.products.length > 2}
                onMore={() => setCategoryId(category.id)}
                onOpenProduct={setActiveProduct}
                discount={discount}
                unlocked={view?.unlocked ?? false}
                eagerCount={sectionIndex === 0 ? (categoryId === "all" ? 2 : 4) : 0}
                layout={menuProductLayout(categoryId)}
                purchaseEnabled={shoppingOpen}
              />
            );
          })}
        </div>

        <StoreFooter store={store} />
      </main>

      {activeProduct && (
        <ProductSheet
          product={activeProduct}
          discount={categoryDiscount(discounts, activeProduct.categoryId)}
          view={(() => {
            const discount = categoryDiscount(discounts, activeProduct.categoryId);
            return discount ? discountView(discount) : null;
          })()}
          onClose={() => setActiveProduct(null)}
          onConfirm={addToCart}
          purchaseEnabled={shoppingOpen}
        />
      )}

      {cartItems.length > 0 && (
        <div className="cart-totals-strip">
          <div className="mx-auto flex max-w-6xl items-end justify-between gap-3">
            <dl className="min-w-0 text-sm">
              <div className="flex gap-3 text-mist">
                <dt>Subtotal</dt>
                <dd>{formatBRL(livePreview.subtotal)}</dd>
              </div>
              {livePreview.discountAmount > 0 && (
                <div className="flex gap-3 text-gold">
                  <dt>{livePreview.discountName ? `Desconto · ${livePreview.discountName}` : "Desconto"}</dt>
                  <dd>-{formatBRL(livePreview.discountAmount)}</dd>
                </div>
              )}
              {livePreview.discountAmount <= 0 &&
                discounts
                  .map((discount) => discountView(discount))
                  .filter((view) => view.progress && !view.unlocked)
                  .slice(0, 1)
                  .map((view) => (
                    <p key={view.offer} className="mt-1 text-[11px] leading-snug text-mist">
                      {view.progress}
                    </p>
                  ))}
              <div className="flex gap-3 font-semibold text-cream">
                <dt>Total</dt>
                <dd>{formatBRL(livePreview.total)}</dd>
              </div>
            </dl>
            {shoppingOpen ? (
              <Link to={href("/checkout")} className="btn-primary min-h-11 shrink-0 !px-4 !py-2 text-sm">
                Ver pedido
              </Link>
            ) : (
              <p className="max-w-[10rem] text-right text-xs font-medium text-cream/90">{STORE_CLOSED_MESSAGE}</p>
            )}
          </div>
        </div>
      )}
    </div>
  );
}

function StoreFooter({ store }: { store: Store | null }) {
  const href = instagramHref(store?.instagramUrl);
  const address = storeAddress(store?.address);
  if (!href && !address) {
    return null;
  }
  return (
    <footer className="mt-12 border-t border-white/10 pt-8 text-center">
      {href && (
        <a
          href={href}
          target="_blank"
          rel="noreferrer"
          className="inline-flex items-center gap-2 text-sm font-medium text-cream hover:text-gold"
        >
          <svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden>
            <rect x="3" y="3" width="18" height="18" rx="5" />
            <circle cx="12" cy="12" r="4" />
            <circle cx="17.5" cy="6.5" r="0.8" fill="currentColor" stroke="none" />
          </svg>
          Instagram
        </a>
      )}
      {address && <p className="mt-3 whitespace-pre-line text-sm text-mist">{address}</p>}
    </footer>
  );
}

function CategoryNav({
  categories,
  categoryId,
  discounts,
  onSelect,
}: {
  categories: { id: number; name: string }[];
  categoryId: number | "all";
  discounts: PublicDiscount[];
  onSelect: (id: number | "all") => void;
}) {
  const scroller = useDragScroll(() => {});
  return (
    <nav className="category-nav" aria-label="Categorias do cardápio">
      <div ref={scroller} className="category-nav-scroller cursor-grab">
        <button
          type="button"
          className={`category-chip ${categoryId === "all" ? "category-chip-active" : ""}`}
          onClick={() => onSelect("all")}
        >
          Todos
        </button>
        {categories.map((cat) => {
          const promo = categoryDiscount(discounts, cat.id);
          return (
            <button
              type="button"
              key={cat.id}
              className={`category-chip ${categoryId === cat.id ? "category-chip-active" : ""}`}
              onClick={() => onSelect(cat.id)}
            >
              {cat.name}
              {promo && <span className="ml-2 promo-badge">{discountBadge(promo)}</span>}
            </button>
          );
        })}
      </div>
    </nav>
  );
}

function prefersReducedMotion() {
  return window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}

function ProductSheet({
  product,
  discount,
  view,
  onClose,
  onConfirm,
  purchaseEnabled = true,
}: {
  product: Product;
  discount?: ReturnType<typeof categoryDiscount>;
  view?: { unlocked: boolean; offer: string; progress: string | null } | null;
  onClose: () => void;
  onConfirm: (product: Product, extras: Extra[], notes: string, quantity: number) => void;
  purchaseEnabled?: boolean;
}) {
  const [notes, setNotes] = useState("");
  const [selected, setSelected] = useState<number[]>([]);
  const [quantity, setQuantity] = useState(1);
  const [closing, setClosing] = useState(false);
  const extras = product.extras;
  const exitTimer = useRef<number>();
  const sheetRef = useRef<HTMLDivElement>(null);

  useLayoutEffect(() => {
    const sheet = sheetRef.current;
    if (!sheet) {
      return;
    }
    const place = () => {
      const hours = document.querySelector(".brand-hero-hours");
      const hero = document.querySelector(".brand-hero");
      const top =
        hours instanceof HTMLElement
          ? hours.getBoundingClientRect().top
          : hero instanceof HTMLElement
            ? hero.getBoundingClientRect().bottom
            : 16;
      sheet.style.setProperty("--sheet-top", `${Math.max(16, top)}px`);
    };
    place();
    window.addEventListener("resize", place);
    window.addEventListener("scroll", place, { passive: true });
    return () => {
      window.removeEventListener("resize", place);
      window.removeEventListener("scroll", place);
    };
  }, []);

  useEffect(() => {
    return () => {
      if (exitTimer.current) {
        window.clearTimeout(exitTimer.current);
      }
    };
  }, []);

  function runAfterExit(action: () => void) {
    if (closing) {
      return;
    }
    if (prefersReducedMotion()) {
      action();
      return;
    }
    setClosing(true);
    exitTimer.current = window.setTimeout(action, 180);
  }

  function submit(e: FormEvent) {
    e.preventDefault();
    if (!purchaseEnabled || !canAddProductToCart(product)) {
      return;
    }
    runAfterExit(() =>
      onConfirm(
        product,
        extras.filter((ex) => selected.includes(ex.id)),
        notes,
        quantity
      )
    );
  }

  const sheetImageSrc = productImageSrc(product.imageUrl, "sheet");

  return (
    <div
      ref={sheetRef}
      className="product-sheet"
      role="dialog"
      aria-modal="true"
      aria-labelledby="product-sheet-title"
    >
      <button
        type="button"
        className={`product-sheet-backdrop ${closing ? "is-closing" : ""}`}
        aria-label="Fechar"
        onClick={() => runAfterExit(onClose)}
      />
      <form
        onSubmit={submit}
        className={`product-sheet-panel ${closing ? "is-closing" : ""}`}
      >
        <button
          type="button"
          className="product-sheet-close"
          aria-label="Fechar"
          onClick={() => runAfterExit(onClose)}
        >
          ×
        </button>

        <div className="product-sheet-body">
          <button
            type="button"
            className="step-back sticky top-0 z-[1] mb-2 bg-[#151515] py-1"
            onClick={() => runAfterExit(onClose)}
          >
            ← Voltar
          </button>
          <div className="product-sheet-media">
            {sheetImageSrc ? (
              <ProductImage src={sheetImageSrc} alt={product.name} loading="eager" fetchPriority="high" />
            ) : (
              <div className="product-post-placeholder">
                <span className="text-xl text-ember/80">●</span>
                <span className="text-[10px] uppercase tracking-[0.18em]">Sem foto</span>
              </div>
            )}
          </div>

          <h2 id="product-sheet-title" className="mt-3 font-display text-[1.55rem] uppercase leading-none tracking-[0.06em] text-gold sm:text-[1.75rem]">
            {product.name}
          </h2>
          {product.description && <p className="mt-1.5 text-sm leading-relaxed text-mist">{product.description}</p>}
          {(() => {
            const promoPrice = catalogPromoPrice(Number(product.price), discount ?? null, Boolean(view?.unlocked));
            return (
              <div className="mt-2">
                {discount && (
                  <span className={`promo-badge${view?.unlocked ? " is-unlocked" : " is-locked"}`}>
                    {discountBadge(discount)}
                  </span>
                )}
                {promoPrice != null ? (
                  <>
                    <p className="price-was mt-1">{money(Number(product.price))}</p>
                    <p className="text-lg font-bold text-gold sm:text-xl">{money(promoPrice)}</p>
                  </>
                ) : (
                  <p className="mt-1 text-lg font-bold text-gold sm:text-xl">{money(Number(product.price))}</p>
                )}
                {view && (
                  <p className={`promo-hint max-w-none${view.unlocked ? " is-unlocked" : ""}`}>
                    {view.offer}
                    {view.progress && <span className="mt-0.5 block">{view.progress}</span>}
                  </p>
                )}
              </div>
            );
          })()}

          {showProductExtras(product) && (
            <fieldset className="mt-3 space-y-1.5">
              <legend className="checkout-section-title">Adicionais</legend>
              {extras.map((ex) => (
                <label key={ex.id} className="extra-option">
                  <span className="flex min-w-0 items-center gap-2">
                    <input
                      type="checkbox"
                      className="accent-ember"
                      checked={selected.includes(ex.id)}
                      onChange={() =>
                        setSelected((cur) =>
                          cur.includes(ex.id) ? cur.filter((id) => id !== ex.id) : [...cur, ex.id]
                        )
                      }
                    />
                    {ex.name}
                  </span>
                  <span className="shrink-0 text-cheese">+{money(Number(ex.price))}</span>
                </label>
              ))}
            </fieldset>
          )}

          <div className="mt-3 grid gap-2.5">
            <div>
              <label className="mb-1.5 block text-sm text-cream/90">Quantidade</label>
              <div className="qty-stepper">
                <button
                  type="button"
                  aria-label="Diminuir quantidade"
                  onClick={() => setQuantity((current) => Math.max(1, current - 1))}
                >
                  −
                </button>
                <span className="min-w-6 text-center text-sm tabular-nums text-cream" aria-live="polite">
                  {quantity}
                </span>
                <button
                  type="button"
                  aria-label="Aumentar quantidade"
                  onClick={() => setQuantity((current) => current + 1)}
                >
                  +
                </button>
              </div>
            </div>
            <div>
              <label className="mb-1 block text-sm text-cream/90">Observação</label>
              <input
                className="field-input !py-2.5"
                placeholder="Ex.: sem cebola, ponto da carne..."
                value={notes}
                onChange={(e) => setNotes(e.target.value)}
              />
            </div>
          </div>
        </div>

        <div className="product-sheet-actions">
          {!purchaseEnabled && (
            <p className="w-full text-center text-sm font-medium text-cream" role="status">
              {STORE_CLOSED_MESSAGE}
            </p>
          )}
          <button type="submit" className="btn-primary min-h-11 flex-1 !py-2.5" disabled={!purchaseEnabled}>
            Adicionar ao pedido
          </button>
          <button type="button" className="btn-secondary min-h-11 flex-1" onClick={() => runAfterExit(onClose)}>
            Cancelar
          </button>
        </div>
      </form>
    </div>
  );
}
