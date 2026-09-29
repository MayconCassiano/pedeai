import { FormEvent, useEffect, useMemo, useRef, useState } from "react";
import { publicApi } from "../api";
import { loadCart, saveCart } from "../cart";
import CategoryCarousel from "../components/CategoryCarousel";
import CustomerHeader from "../components/CustomerHeader";
import { canAddProductToCart } from "../catalogAvailability";
import { showProductExtras } from "../extraCategory";
import { categoryAfterVoltar, showMenuBack } from "../menuView";
import { instagramHref, storeAddress } from "../storeContact";
import type { CartItem, Catalog, Extra, Product, Store } from "../types";

function money(v: number) {
  return Number(v).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

export default function HomePage() {
  const [store, setStore] = useState<Store | null>(null);
  const [catalog, setCatalog] = useState<Catalog | null>(null);
  const [error, setError] = useState("");
  const [categoryId, setCategoryId] = useState<number | "all">("all");
  const [activeProduct, setActiveProduct] = useState<Product | null>(null);
  const [addedFlash, setAddedFlash] = useState("");
  const [, setTick] = useState(0);

  useEffect(() => {
    let cancelled = false;

    async function load() {
      let lastError: unknown;
      for (let attempt = 0; attempt < 5; attempt++) {
        try {
          const [s, c] = await Promise.all([publicApi.store(), publicApi.catalog()]);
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
  }, []);

  const categories = catalog?.categories ?? [];
  const visibleSections = useMemo(() => {
    const withProducts = categories.filter((c) => c.products.length > 0);
    if (categoryId === "all") {
      return withProducts;
    }
    return withProducts.filter((c) => c.id === categoryId);
  }, [categories, categoryId]);

  function addToCart(product: Product, extras: Extra[], notes: string, quantity: number) {
    if (!canAddProductToCart(product)) {
      return;
    }
    const items = loadCart();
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
    saveCart(items);
    setTick((n) => n + 1);
    setActiveProduct(null);
    setAddedFlash(product.name);
    window.setTimeout(() => setAddedFlash(""), 1800);
  }

  return (
    <div className="page-shell overflow-x-hidden">
      <CustomerHeader store={store} />

      <section className="brand-hero">
        <img
          className="brand-hero-art"
          src="/assets/brand/art-banner-hero.png"
          alt=""
        />
        <div className="mx-auto max-w-6xl px-4 pb-4 pt-6 sm:pb-7 sm:pt-12">
          <h1 className="max-w-xl font-display text-[2.15rem] leading-[0.95] tracking-normal text-cream sm:text-6xl">
            O hit para
            <span className="block text-gold">sua fome.</span>
          </h1>
          {store && (
            <div className="mt-3 flex flex-wrap gap-x-4 gap-y-1 text-[11px] text-cream/80 sm:mt-4 sm:text-sm">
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

        {catalog && categories.length > 0 && (
          <div className="sticky top-[8rem] z-30 border-t border-white/10 bg-transparent sm:static sm:border-0 sm:bg-transparent sm:backdrop-blur-none">
            <div className="mx-auto flex max-w-6xl gap-2 overflow-x-auto px-4 py-2.5 sm:flex-wrap sm:overflow-visible sm:px-4 sm:pb-4">
              <button
                type="button"
                className={`category-chip ${categoryId === "all" ? "category-chip-active" : ""}`}
                onClick={() => setCategoryId("all")}
              >
                Todos
              </button>
              {categories.map((cat) => (
                <button
                  type="button"
                  key={cat.id}
                  className={`category-chip ${categoryId === cat.id ? "category-chip-active" : ""}`}
                  onClick={() => {
                    setCategoryId(cat.id);
                    window.requestAnimationFrame(() => {
                      document.getElementById(`categoria-${cat.id}`)?.scrollIntoView({
                        behavior: "smooth",
                        block: "start",
                      });
                    });
                  }}
                >
                  {cat.name}
                </button>
              ))}
            </div>
          </div>
        )}
      </section>

      <main className="mx-auto max-w-6xl overflow-x-hidden px-4 py-5 sm:py-8">
        {error && <p className="mb-4 text-flame">{error}</p>}

        {!catalog && !error && <p className="muted py-8 text-center">Carregando cardápio…</p>}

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
          <div className="mb-4 rounded-xl border border-gold/30 bg-gold/10 px-4 py-3 text-sm font-medium text-cream">
            {addedFlash} adicionado ao carrinho.
          </div>
        )}

        {catalog && visibleSections.length === 0 && !error && (
          <p className="muted py-12 text-center">Nenhum produto disponível no momento.</p>
        )}

        <div className="space-y-8 sm:space-y-10">
          {visibleSections.map((category) => (
            <CategoryCarousel
              key={category.id}
              id={category.id}
              name={category.name}
              products={category.products}
              showMore={categoryId === "all" && category.products.length > 2}
              onMore={() => setCategoryId(category.id)}
              onOpenProduct={setActiveProduct}
            />
          ))}
        </div>

        <StoreFooter store={store} />
      </main>

      {activeProduct && (
        <ProductSheet
          product={activeProduct}
          onClose={() => setActiveProduct(null)}
          onConfirm={addToCart}
        />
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

function prefersReducedMotion() {
  return window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}

function ProductSheet({
  product,
  onClose,
  onConfirm,
}: {
  product: Product;
  onClose: () => void;
  onConfirm: (product: Product, extras: Extra[], notes: string, quantity: number) => void;
}) {
  const [notes, setNotes] = useState("");
  const [selected, setSelected] = useState<number[]>([]);
  const [quantity, setQuantity] = useState(1);
  const [closing, setClosing] = useState(false);
  const extras = product.extras;
  const exitTimer = useRef<number>();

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
    if (!canAddProductToCart(product)) {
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

  return (
    <div className="product-sheet" role="dialog" aria-modal="true" aria-labelledby="product-sheet-title">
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
            {product.imageUrl ? (
              <img src={product.imageUrl} alt={product.name} />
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
          <p className="mt-2 text-lg font-bold text-gold sm:text-xl">{money(Number(product.price))}</p>

          {showProductExtras(product) && (
            <fieldset className="mt-3 space-y-1.5">
              <legend className="checkout-section-title">Adicionais</legend>
              {extras.map((ex) => (
                <label key={ex.id} className="flex items-center justify-between gap-3 rounded-xl border border-white/10 bg-ink px-3 py-2 text-sm text-cream/90">
                  <span className="flex items-center gap-2">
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
                  <span className="text-cheese">+{money(Number(ex.price))}</span>
                </label>
              ))}
            </fieldset>
          )}

          <div className="mt-3 grid gap-2.5 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-sm text-cream/90">Quantidade</label>
              <input
                type="number"
                min={1}
                className="field-input !py-2.5"
                value={quantity}
                onChange={(e) => setQuantity(Math.max(1, Number(e.target.value) || 1))}
              />
            </div>
            <div className="sm:col-span-2">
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
          <button type="submit" className="btn-primary flex-1 !py-2.5">
            Adicionar ao carrinho
          </button>
          <button type="button" className="btn-secondary flex-1" onClick={() => runAfterExit(onClose)}>
            Cancelar
          </button>
        </div>
      </form>
    </div>
  );
}
