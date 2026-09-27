import { useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { loadCart, saveCart } from "../cart";
import CustomerHeader from "../components/CustomerHeader";
import StepBack from "../components/StepBack";
import type { CartItem } from "../types";

export default function CartPage() {
  const [items, setItems] = useState<CartItem[]>(loadCart());
  const count = useMemo(() => items.reduce((sum, i) => sum + i.quantity, 0), [items]);

  function update(next: CartItem[]) {
    saveCart(next);
    setItems(next);
  }

  function setQuantity(key: string, quantity: number) {
    update(
      items.map((item) =>
        item.key === key ? { ...item, quantity: Math.max(1, quantity) } : item
      )
    );
  }

  return (
    <div className="page-shell">
      <CustomerHeader />
      <main className="mx-auto max-w-3xl px-4 pb-7 pt-4 sm:pb-10">
        <StepBack to="/" />
        <h1 className="page-title mt-4 text-center">Seu pedido</h1>
        <p className="mt-3 text-center text-sm muted">
          {count === 0 ? "Nenhum item ainda." : `${count} ${count === 1 ? "item" : "itens"} no carrinho.`}
        </p>

        {items.length === 0 && (
          <div className="card-surface mt-8 p-8 text-center">
            <p className="muted">Seu carrinho está vazio.</p>
            <Link to="/" className="btn-primary mt-5 inline-flex">
              Ver cardápio
            </Link>
          </div>
        )}

        <ul className="mt-7 space-y-4">
          {items.map((item) => (
            <li key={item.key} className="card-surface p-4 sm:p-5">
              <div className="flex flex-col gap-4">
                <div className="min-w-0">
                  <p className="font-display text-2xl uppercase tracking-[0.06em] text-gold">{item.name}</p>
                  {item.extras.length > 0 && (
                    <p className="mt-1 text-sm text-mist">
                      Adicionais: {item.extras.map((e) => `${e.name} x${e.quantity}`).join(", ")}
                    </p>
                  )}
                  {item.notes && <p className="mt-1 text-sm text-cream/80">Obs: {item.notes}</p>}
                </div>
                <div className="flex items-center justify-between gap-3">
                  <div className="qty-stepper">
                    <button
                      type="button"
                      aria-label="Diminuir quantidade"
                      onClick={() => setQuantity(item.key, item.quantity - 1)}
                    >
                      −
                    </button>
                    <label className="sr-only" htmlFor={`qty-${item.key}`}>
                      Quantidade
                    </label>
                    <input
                      id={`qty-${item.key}`}
                      type="number"
                      min={1}
                      className="w-8 border-0 bg-transparent text-center text-sm text-cream outline-none"
                      value={item.quantity}
                      onChange={(e) => setQuantity(item.key, Number(e.target.value))}
                    />
                    <button
                      type="button"
                      aria-label="Aumentar quantidade"
                      onClick={() => setQuantity(item.key, item.quantity + 1)}
                    >
                      +
                    </button>
                  </div>
                  <button
                    type="button"
                    className="text-sm font-medium text-flame hover:text-gold"
                    onClick={() => update(items.filter((i) => i.key !== item.key))}
                  >
                    Remover
                  </button>
                </div>
              </div>
            </li>
          ))}
        </ul>

        {items.length > 0 && (
          <div className="mt-8 flex flex-col gap-3 sm:flex-row-reverse">
            <Link to="/checkout" className="btn-primary flex-1 !py-3 text-center text-base">
              Continuar para o pedido
            </Link>
            <Link to="/" className="btn-secondary flex-1 text-center">
              Adicionar mais itens
            </Link>
          </div>
        )}
      </main>
    </div>
  );
}
