type StoreStatusBadgeProps = {
  open: boolean;
};

export default function StoreStatusBadge({ open }: StoreStatusBadgeProps) {
  return (
    <div
      className={`store-status-badge${open ? " is-open" : " is-closed"}`}
      role="status"
      aria-live="polite"
      aria-label={open ? "Loja aberta" : "Loja fechada"}
    >
      <span className="store-status-dot" aria-hidden="true" />
      <span className="store-status-label">{open ? "ABERTO" : "FECHADO"}</span>
    </div>
  );
}
