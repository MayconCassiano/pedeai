import { Fragment, useEffect, useId, useRef, useState, type ReactNode, type TransitionEvent } from "react";
import { NavLink } from "react-router-dom";
import { setToken } from "../api";
import "../admin-ui.css";

export type AdminNavItem = {
  to: string;
  label: string;
  end?: boolean;
  group?: string;
  icon: "home" | "orders" | "chart" | "box" | "tag" | "layers" | "percent" | "clock" | "settings";
};

export function AdminLogo({
  prominent = false,
  labelled = true,
  className = "",
}: {
  prominent?: boolean;
  labelled?: boolean;
  className?: string;
}) {
  return (
    <img
      className={`${prominent ? "admin-logo admin-logo-login" : "admin-logo"} ${className}`.trim()}
      src="/assets/brand/logo-pedeai.webp"
      alt={labelled ? "PedeAí" : ""}
    />
  );
}

type Props = {
  brand: string;
  title: string;
  items: AdminNavItem[];
  actions?: ReactNode;
  children: ReactNode;
};

const ICONS: Record<AdminNavItem["icon"], ReactNode> = {
  home: (
    <path d="M4 10.5 12 4l8 6.5V20a1 1 0 0 1-1 1h-5v-6H10v6H5a1 1 0 0 1-1-1z" />
  ),
  orders: (
    <path d="M6 4h12v3H6zm0 5h12v11H6zm3 3h6" />
  ),
  chart: (
    <path d="M5 19V9m7 10V5m7 14v-7" />
  ),
  box: (
    <path d="M4 8 12 4l8 4-8 4-8-4zm0 0v8l8 4 8-4V8" />
  ),
  tag: (
    <path d="M4 12 12 4h7v7l-8 8-7-7zm11-5.5a1 1 0 1 1 0 2 1 1 0 0 1 0-2z" />
  ),
  layers: (
    <path d="M4 8 12 4l8 4-8 4-8-4zm0 4 8 4 8-4m-16 4 8 4 8-4" />
  ),
  percent: (
    <path d="M6 18 18 6M8 8h.01M16 16h.01" />
  ),
  clock: (
    <path d="M12 7v5l3 2m6-2a9 9 0 1 1-18 0 9 9 0 0 1 18 0z" />
  ),
  settings: (
    <path d="M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zm7.4-3a7.6 7.6 0 0 0-.1-1.2l2-1.5-2-3.5-2.3.7a7.7 7.7 0 0 0-2-1.2L14.4 2h-4.8L9 5.3a7.7 7.7 0 0 0-2 1.2l-2.3-.7-2 3.5 2 1.5a7.6 7.6 0 0 0 0 2.4l-2 1.5 2 3.5 2.3-.7a7.7 7.7 0 0 0 2 1.2L9.6 22h4.8L15 18.7a7.7 7.7 0 0 0 2-1.2l2.3.7 2-3.5-2-1.5c.1-.4.1-.8.1-1.2z" />
  ),
};

function logout() {
  setToken(null);
  window.location.href = "/admin/login";
}

function MenuIcon() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true">
      <path d="M4 7h16M4 12h16M4 17h16" />
    </svg>
  );
}

function CloseIcon() {
  return (
    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true">
      <path d="M6 6l12 12M18 6 6 18" />
    </svg>
  );
}

export default function AdminShell({ brand, title, items, actions, children }: Props) {
  const [open, setOpen] = useState(false);
  const [present, setPresent] = useState(false);
  const drawerId = useId();
  const menuRef = useRef<HTMLButtonElement>(null);
  const closeRef = useRef<HTMLButtonElement>(null);
  const openRef = useRef(false);
  const closingRef = useRef(false);
  const closeTimer = useRef<number | null>(null);
  const openFrame = useRef<number | null>(null);

  function clearCloseTimer() {
    if (closeTimer.current != null) {
      window.clearTimeout(closeTimer.current);
      closeTimer.current = null;
    }
  }

  function finishClose() {
    if (!closingRef.current) {
      return;
    }
    closingRef.current = false;
    clearCloseTimer();
    setPresent(false);
    menuRef.current?.focus();
  }

  function cancelOpenFrame() {
    if (openFrame.current != null) {
      window.cancelAnimationFrame(openFrame.current);
      openFrame.current = null;
    }
  }

  function showDrawer() {
    closingRef.current = false;
    clearCloseTimer();
    cancelOpenFrame();
    setPresent(true);
    openFrame.current = window.requestAnimationFrame(() => {
      openFrame.current = window.requestAnimationFrame(() => {
        openFrame.current = null;
        setOpen(true);
      });
    });
  }

  function hideDrawer() {
    cancelOpenFrame();
    if (!present) {
      setOpen(false);
      return;
    }
    closingRef.current = true;
    openRef.current = false;
    setOpen(false);
    clearCloseTimer();
    const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    closeTimer.current = window.setTimeout(finishClose, reduceMotion ? 0 : 180);
  }

  useEffect(() => {
    if (!present) {
      return;
    }
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        hideDrawer();
        return;
      }
      if (event.key !== "Tab") {
        return;
      }
      const root = document.getElementById(drawerId);
      if (!root) {
        return;
      }
      const items = [...root.querySelectorAll<HTMLElement>("a[href], button:not([disabled])")].filter(
        (el) => !el.hasAttribute("disabled") && el.tabIndex !== -1
      );
      if (items.length === 0) {
        return;
      }
      const index = items.indexOf(document.activeElement as HTMLElement);
      event.preventDefault();
      const nextIndex = event.shiftKey
        ? index <= 0
          ? items.length - 1
          : index - 1
        : index === -1 || index >= items.length - 1
          ? 0
          : index + 1;
      items[nextIndex].focus();
    };
    window.addEventListener("keydown", onKey);
    return () => {
      document.body.style.overflow = previousOverflow;
      window.removeEventListener("keydown", onKey);
    };
  }, [present]);

  useEffect(() => {
    openRef.current = open;
    if (open) {
      closeRef.current?.focus();
    }
  }, [open]);

  useEffect(
    () => () => {
      clearCloseTimer();
      cancelOpenFrame();
    },
    []
  );

  function onPanelTransitionEnd(event: TransitionEvent<HTMLDivElement>) {
    if (event.target !== event.currentTarget || event.propertyName !== "transform" || !closingRef.current) {
      return;
    }
    finishClose();
  }

  return (
    <div className="admin-app">
      <a className="admin-skip" href="#admin-conteudo">
        Ir para o conteúdo
      </a>
      <div className="admin-shell">
        <aside className="admin-sidebar" aria-label="Navegação administrativa">
          <div className="admin-sidebar-brand">
            <AdminLogo labelled={false} />
            <span className="admin-brand-caption">{brand}</span>
          </div>
          <NavList items={items} onNavigate={hideDrawer} />
        </aside>
        <div className="admin-main">
          <header className="admin-topbar">
            <div className="admin-topbar-title flex min-w-0 items-center gap-3">
              <button
                ref={menuRef}
                type="button"
                className="admin-menu-btn"
                aria-expanded={open}
                aria-controls={drawerId}
                aria-label={open ? "Fechar menu" : "Abrir menu"}
                onClick={() => (open ? hideDrawer() : showDrawer())}
              >
                <MenuIcon />
              </button>
              <AdminLogo labelled={false} className="admin-topbar-logo" />
              <div className="admin-topbar-copy">
                <p className="admin-topbar-heading">{title}</p>
              </div>
            </div>
            <div className="admin-topbar-actions flex flex-wrap items-center justify-end gap-2">
              {actions}
              <button type="button" className="admin-icon-btn" onClick={logout}>
                Sair
              </button>
            </div>
          </header>
          <main id="admin-conteudo" className="admin-content">{children}</main>
        </div>
      </div>
      {present && (
        <div
          className={`admin-drawer${open ? " is-open" : ""}`}
          id={drawerId}
          role="dialog"
          aria-modal="true"
          aria-label="Menu de navegação"
        >
          <button tabIndex={-1} className="admin-drawer-backdrop" aria-label="Fechar menu" onClick={hideDrawer} />
          <div className="admin-drawer-panel" onTransitionEnd={onPanelTransitionEnd}>
            <div className="admin-sidebar-brand">
              <AdminLogo labelled={false} />
              <span className="admin-brand-caption">{brand}</span>
              <button
                ref={closeRef}
                type="button"
                className="admin-drawer-close"
                aria-label="Fechar menu"
                onClick={hideDrawer}
              >
                <CloseIcon />
              </button>
            </div>
            <NavList items={items} onNavigate={hideDrawer} />
          </div>
        </div>
      )}
    </div>
  );
}

function NavList({ items, onNavigate }: { items: AdminNavItem[]; onNavigate: () => void }) {
  return (
    <nav className="admin-sidebar-nav">
      {items.map((item, index) => {
        const showGroup = Boolean(item.group && item.group !== items[index - 1]?.group);
        return (
          <Fragment key={item.to + item.label}>
            {showGroup ? <p className="admin-nav-group">{item.group}</p> : null}
            <NavLink
              to={item.to}
              end={item.end}
              className={({ isActive }) => `admin-nav-link${isActive ? " is-active" : ""}`}
              onClick={onNavigate}
            >
              <svg className="admin-nav-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8">
                {ICONS[item.icon]}
              </svg>
              {item.label}
            </NavLink>
          </Fragment>
        );
      })}
    </nav>
  );
}
