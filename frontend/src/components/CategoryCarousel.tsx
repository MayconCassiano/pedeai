import { useEffect, useRef, type MutableRefObject, type RefObject } from "react";
import type { Product, PublicDiscount } from "../types";
import { productImageSrc } from "../productImage";
import { catalogPromoPrice, discountBadge, discountOfferText } from "../publicDiscounts";
import { STORE_CLOSED_MESSAGE } from "../storeOpen";
import ProductImage from "./ProductImage";

function money(v: number) {
  return Number(v).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

function clamp(value: number, min: number, max: number) {
  return Math.min(max, Math.max(min, value));
}

export function useDragScroll(onScroll: () => void) {
  const ref = useRef<HTMLDivElement>(null);
  const onScrollRef = useRef(onScroll);
  onScrollRef.current = onScroll;

  useEffect(() => {
    const el = ref.current;
    if (!el) {
      return;
    }
    let dragging = false;
    let moved = false;
    let startX = 0;
    let startScroll = 0;

    const onDown = (event: PointerEvent) => {
      if (event.pointerType === "touch") {
        return;
      }
      const target = event.target;
      if (target instanceof Element && target.closest("button, a, input, textarea, select, label")) {
        return;
      }
      dragging = true;
      moved = false;
      startX = event.clientX;
      startScroll = el.scrollLeft;
      el.classList.add("cursor-grabbing");
      el.setPointerCapture(event.pointerId);
    };
    const onMove = (event: PointerEvent) => {
      if (!dragging) {
        return;
      }
      const delta = event.clientX - startX;
      if (Math.abs(delta) > 6) {
        moved = true;
      }
      el.scrollLeft = startScroll - delta;
      onScrollRef.current();
    };
    const onUp = (event: PointerEvent) => {
      if (!dragging) {
        return;
      }
      dragging = false;
      el.classList.remove("cursor-grabbing");
      if (moved) {
        el.dataset.dragged = "1";
        window.setTimeout(() => {
          delete el.dataset.dragged;
        }, 80);
      }
      if (el.hasPointerCapture(event.pointerId)) {
        el.releasePointerCapture(event.pointerId);
      }
      onScrollRef.current();
    };

    el.addEventListener("pointerdown", onDown);
    el.addEventListener("pointermove", onMove);
    el.addEventListener("pointerup", onUp);
    el.addEventListener("pointercancel", onUp);
    return () => {
      el.removeEventListener("pointerdown", onDown);
      el.removeEventListener("pointermove", onMove);
      el.removeEventListener("pointerup", onUp);
      el.removeEventListener("pointercancel", onUp);
    };
  }, []);

  return ref;
}

function CarouselProgress({
  scroller,
  itemCount,
  syncRef,
}: {
  scroller: RefObject<HTMLDivElement>;
  itemCount: number;
  syncRef: MutableRefObject<() => void>;
}) {
  const rootRef = useRef<HTMLDivElement>(null);
  const thumbRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const el = scroller.current;
    const root = rootRef.current;
    const thumb = thumbRef.current;
    if (!el || !root || !thumb) {
      return;
    }

    let frame = 0;
    const metrics = () => {
      const maxScroll = Math.max(0, el.scrollWidth - el.clientWidth);
      const trackWidth = root.clientWidth;
      const visibleRatio = el.scrollWidth > 0 ? Math.min(1, el.clientWidth / el.scrollWidth) : 1;
      const thumbWidth = Math.min(trackWidth, Math.max(28, visibleRatio * trackWidth));
      return { maxScroll, trackWidth, thumbWidth };
    };

    const sync = () => {
      const maxScroll = Math.max(0, el.scrollWidth - el.clientWidth);
      const overflow = maxScroll > 1;
      root.hidden = !overflow;
      if (!overflow) {
        return;
      }
      const { trackWidth, thumbWidth } = metrics();
      const progress = maxScroll > 0 ? clamp(el.scrollLeft / maxScroll, 0, 1) : 0;
      const offset = progress * Math.max(0, trackWidth - thumbWidth);
      thumb.style.width = `${thumbWidth}px`;
      thumb.style.transform = `translate3d(${offset}px, 0, 0)`;
      root.setAttribute("aria-valuenow", String(Math.round(progress * 100)));
    };

    const syncSoon = () => {
      if (frame) {
        return;
      }
      frame = window.requestAnimationFrame(() => {
        frame = 0;
        sync();
      });
    };

    syncRef.current = sync;
    sync();

    const scrubTo = (clientX: number) => {
      const { maxScroll, trackWidth, thumbWidth } = metrics();
      if (maxScroll <= 1) {
        return;
      }
      const rect = root.getBoundingClientRect();
      const pointer = clamp(clientX - rect.left, 0, trackWidth);
      const usable = Math.max(1, trackWidth - thumbWidth);
      const progress = clamp((pointer - thumbWidth / 2) / usable, 0, 1);
      el.scrollLeft = progress * maxScroll;
      sync();
    };

    let scrubbing = false;
    const snap = el.style.scrollSnapType;

    const onBarDown = (event: PointerEvent) => {
      if (event.button !== 0 && event.pointerType === "mouse") {
        return;
      }
      event.preventDefault();
      event.stopPropagation();
      scrubbing = true;
      el.style.scrollSnapType = "none";
      root.classList.add("is-scrubbing");
      root.setPointerCapture(event.pointerId);
      scrubTo(event.clientX);
    };
    const onBarMove = (event: PointerEvent) => {
      if (!scrubbing) {
        return;
      }
      event.preventDefault();
      scrubTo(event.clientX);
    };
    const onBarUp = (event: PointerEvent) => {
      if (!scrubbing) {
        return;
      }
      scrubbing = false;
      el.style.scrollSnapType = snap;
      root.classList.remove("is-scrubbing");
      if (root.hasPointerCapture(event.pointerId)) {
        root.releasePointerCapture(event.pointerId);
      }
      sync();
    };
    const onBarWheel = (event: WheelEvent) => {
      const delta = Math.abs(event.deltaX) > Math.abs(event.deltaY) ? event.deltaX : event.deltaY;
      if (!delta) {
        return;
      }
      event.preventDefault();
      el.scrollLeft += delta;
      sync();
    };

    el.addEventListener("scroll", syncSoon, { passive: true });
    window.addEventListener("resize", syncSoon);
    root.addEventListener("pointerdown", onBarDown);
    root.addEventListener("pointermove", onBarMove);
    root.addEventListener("pointerup", onBarUp);
    root.addEventListener("pointercancel", onBarUp);
    root.addEventListener("wheel", onBarWheel, { passive: false });

    const resize = new ResizeObserver(syncSoon);
    resize.observe(el);
    for (const child of el.children) {
      resize.observe(child);
    }

    const onImage = () => syncSoon();
    const images = el.querySelectorAll("img");
    images.forEach((img) => {
      if (!img.complete) {
        img.addEventListener("load", onImage);
      }
    });

    return () => {
      syncRef.current = () => {};
      if (frame) {
        window.cancelAnimationFrame(frame);
      }
      el.style.scrollSnapType = snap;
      el.removeEventListener("scroll", syncSoon);
      window.removeEventListener("resize", syncSoon);
      root.removeEventListener("pointerdown", onBarDown);
      root.removeEventListener("pointermove", onBarMove);
      root.removeEventListener("pointerup", onBarUp);
      root.removeEventListener("pointercancel", onBarUp);
      root.removeEventListener("wheel", onBarWheel);
      resize.disconnect();
      images.forEach((img) => img.removeEventListener("load", onImage));
    };
  }, [itemCount, scroller, syncRef]);

  return (
    <div
      ref={rootRef}
      className="menu-carousel-progress"
      hidden
      role="slider"
      aria-label="Posição do carrossel"
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={0}
    >
      <div className="menu-carousel-progress-track">
        <div ref={thumbRef} className="menu-carousel-progress-thumb" />
      </div>
    </div>
  );
}

export function ProductPostCard({
  product,
  discount,
  unlocked,
  priority = false,
  purchaseEnabled = true,
  onOpen,
}: {
  product: Product;
  discount?: PublicDiscount | null;
  unlocked?: boolean;
  priority?: boolean;
  purchaseEnabled?: boolean;
  onOpen: () => void;
}) {
  const soldOut = !product.available;
  const blocked = soldOut || !purchaseEnabled;
  const promoPrice = catalogPromoPrice(Number(product.price), discount ?? null, Boolean(unlocked));
  const imageSrc = productImageSrc(product.imageUrl, "card");
  return (
    <article className={`product-carousel-card${soldOut ? " is-sold-out" : ""}`}>
      <div className="product-carousel-media">
        {imageSrc ? (
          <ProductImage
            src={imageSrc}
            alt={product.name}
            loading={priority ? "eager" : "lazy"}
            fetchPriority={priority ? "high" : "low"}
          />
        ) : (
          <div className="product-post-placeholder" aria-hidden>
            <span className="text-2xl text-ember/80">●</span>
            <span className="text-[10px] uppercase tracking-[0.18em]">Sem foto</span>
          </div>
        )}
        {soldOut && <span className="sold-out-badge">ESGOTADO</span>}
        {!soldOut && discount && (
          <span className={`promo-badge${unlocked ? " is-unlocked" : " is-locked"}`}>{discountBadge(discount)}</span>
        )}
      </div>
      <div className="product-carousel-body">
        <div className="product-carousel-info">
          <h3 className="product-carousel-name font-display text-[1.25rem] uppercase leading-none tracking-[0.06em] text-gold sm:text-[1.42rem]">
            {product.name}
          </h3>
          {product.description && (
            <p className="product-carousel-desc">{product.description}</p>
          )}
          <div className="min-w-0">
            {promoPrice != null ? (
              <>
                <p className="price-was">{money(Number(product.price))}</p>
                <p className="text-base font-bold leading-none text-gold sm:text-lg">{money(promoPrice)}</p>
              </>
            ) : (
              <p className="text-base font-bold leading-none text-gold sm:text-lg">{money(Number(product.price))}</p>
            )}
          </div>
        </div>
        <button
          type="button"
          className="product-carousel-add tap-feedback"
          aria-label={
            !purchaseEnabled ? STORE_CLOSED_MESSAGE : soldOut ? "Esgotado" : "Adicionar ao carrinho"
          }
          disabled={blocked}
          onPointerDown={(event) => {
            event.stopPropagation();
          }}
          onClick={(event) => {
            event.stopPropagation();
            if (!blocked) {
              onOpen();
            }
          }}
        >
          + ADICIONAR AO CARRINHO
        </button>
      </div>
    </article>
  );
}

export default function CategoryCarousel({
  id,
  name,
  products,
  showMore,
  onMore,
  onOpenProduct,
  discount,
  unlocked = false,
  eagerCount = 0,
  layout = "carousel",
  purchaseEnabled = true,
}: {
  id: number;
  name: string;
  products: Product[];
  showMore: boolean;
  onMore: () => void;
  onOpenProduct: (product: Product) => void;
  discount?: PublicDiscount | null;
  unlocked?: boolean;
  eagerCount?: number;
  layout?: "carousel" | "grid";
  purchaseEnabled?: boolean;
}) {
  const progressSync = useRef(() => {});
  const scroller = useDragScroll(() => progressSync.current());
  const isGrid = layout === "grid";

  function openProduct(product: Product) {
    onOpenProduct(product);
  }

  const cards = products.map((product, index) => (
    <ProductPostCard
      key={product.id}
      product={product}
      discount={discount}
      unlocked={unlocked}
      priority={index < eagerCount}
      purchaseEnabled={purchaseEnabled}
      onOpen={() => openProduct(product)}
    />
  ));

  return (
    <section id={`categoria-${id}`} className="min-w-0">
      <div className="mb-3 flex items-start justify-between gap-3">
        <div className="min-w-0">
          <h2 className="flex min-w-0 items-center gap-2 font-display text-[1.55rem] uppercase leading-none tracking-[0.06em] text-gold sm:text-[1.75rem]">
            <span className="text-base text-ember sm:text-lg" aria-hidden>
              ●
            </span>
            <span className="truncate">{name}</span>
            {discount && (
              <span className={`promo-badge shrink-0 !normal-case${unlocked ? " is-unlocked" : " is-locked"}`}>
                {discountBadge(discount)}
              </span>
            )}
          </h2>
          {discount && (
            <p className={`promo-hint${unlocked ? " is-unlocked" : ""}`}>{discountOfferText(discount)}</p>
          )}
        </div>
        {showMore && (
          <button
            type="button"
            className="tap-feedback min-h-11 shrink-0 text-xs font-semibold uppercase tracking-[0.12em] text-gold/90 hover:text-gold sm:text-sm"
            onClick={onMore}
          >
            Ver mais
          </button>
        )}
      </div>
      {isGrid ? (
        <div className="menu-product-grid" aria-label={`Produtos de ${name}`}>
          {cards}
        </div>
      ) : (
        <>
          <div
            ref={scroller}
            className="menu-carousel cursor-grab"
            aria-label={`Produtos de ${name}`}
          >
            {products.map((product, index) => (
              <div key={product.id} className="menu-carousel-item">
                <ProductPostCard
                  product={product}
                  discount={discount}
                  unlocked={unlocked}
                  priority={index < eagerCount}
                  purchaseEnabled={purchaseEnabled}
                  onOpen={() => openProduct(product)}
                />
              </div>
            ))}
          </div>
          <CarouselProgress scroller={scroller} itemCount={products.length} syncRef={progressSync} />
        </>
      )}
    </section>
  );
}
